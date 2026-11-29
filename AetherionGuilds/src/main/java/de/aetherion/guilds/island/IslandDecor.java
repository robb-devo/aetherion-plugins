package de.aetherion.guilds.island;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.guilds.structure.StructureService;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Light;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Island decorations (2026-11-29, Robb: "custom props with a preview" instead of a pack of vanilla lanterns). The
 * Dock Marks shop sells them as items that look like the prop itself (pack models, gen_isle_props.py); the
 * broker's prizes at the Grand Hub add three that are never sold. Right-click a block on your island with one to
 * set it down (it turns to face you), sneak + right-click it to pick it up again. Some do something: the bench
 * seats two, the bell rings, the wheel spins, the telescope spots things, the lamps really light up (a light block
 * in the prop's cell), the flag waves, the globe and the little airship turn.
 *
 * <p>Saved in the island's own file (section {@code decor}, one line per prop). Shown like the island border:
 * display entities, never saved, built while someone is on the island and taken down a minute after the last one
 * left; a prop whose chunk was unloaded comes back with it. At most {@value #MAX_PER_ISLAND} per island.
 */
public final class IslandDecor implements Listener {

    public static final String TAG = "aeg_decor";
    public static final int MAX_PER_ISLAND = 48;
    private static final long IDLE_MS = 60_000L;
    private static final double SINK = 0.09;

    /** What a prop does when somebody clicks it (without sneaking). */
    public enum Use {
        NONE,
        SIT,
        RING,
        SPIN,
        LOOK
    }

    /** A moving part on a prop: its model, where its centre sits (blocks, from the prop's model centre), its scale. */
    record Part(int code, float x, float y, float z, float scale) {
    }

    /**
     * One kind of decoration. {@code light} is the level of the light block it leaves ({@code lightUp} cells above
     * its own; 0 = none). {@code width}/{@code height} are its click box.
     */
    public record Kind(String id, String name, String blurb, int code, int price, boolean exclusive, float width,
                       float height, int light, int lightUp, Use use, List<Part> parts) {
    }

    private static final float AIRSHIP_MODEL = 0.2f;

    public static final List<Kind> KINDS = List.of(
            new Kind("lamp_post", "Harbour Lamp", "A tall lamp with a glass lantern. It really lights the night.",
                    IsleModels.LAMP_POST, 6, false, 0.5f, 2.0f, 15, 1, Use.NONE, List.of()),
            new Kind("stone_lantern", "Stone Lantern", "A garden lantern of stone, glowing softly.",
                    IsleModels.STONE_LANTERN, 4, false, 0.8f, 1.2f, 13, 0, Use.NONE, List.of()),
            new Kind("paper_lantern", "Paper Lantern", "Floats over its spot and drifts a little.",
                    IsleModels.PAPER_LANTERN, 3, false, 0.6f, 1.6f, 12, 1, Use.NONE, List.of()),
            new Kind("bench", "Harbour Bench", "Seats two. Right-click to sit, sneak to stand up.",
                    IsleModels.BENCH, 6, false, 1.6f, 0.9f, 0, 0, Use.SIT, List.of()),
            new Kind("telescope", "Telescope", "Right-click to look out over the sea.",
                    IsleModels.TELESCOPE, 8, false, 0.8f, 1.3f, 0, 0, Use.LOOK, List.of()),
            new Kind("bell_post", "Ship's Bell", "A bell on a post. Right-click to ring it.",
                    IsleModels.BELL_POST, 6, false, 0.7f, 2.0f, 0, 0, Use.RING,
                    List.of(new Part(IsleModels.BELL, 0f, 0.875f, 0.25f, 1f))),
            new Kind("anchor", "Anchor", "An old ship's anchor with its rope.",
                    IsleModels.ANCHOR, 5, false, 1.0f, 1.9f, 0, 0, Use.NONE, List.of()),
            new Kind("crates", "Cargo Crates", "Crates stacked for the next ship.",
                    IsleModels.CRATES, 3, false, 1.4f, 1.3f, 0, 0, Use.NONE, List.of()),
            new Kind("net_barrel", "Fisher's Barrel", "A barrel with a net and the day's catch.",
                    IsleModels.NET_BARREL, 3, false, 0.9f, 1.0f, 0, 0, Use.NONE, List.of()),
            new Kind("bollard", "Mooring Post", "A cast-iron bollard with a rope round it.",
                    IsleModels.BOLLARD, 2, false, 0.7f, 0.9f, 0, 0, Use.NONE, List.of()),
            new Kind("planter", "Flower Box", "Poppies, cornflowers and daisies in a wooden box.",
                    IsleModels.PLANTER, 2, false, 1.0f, 0.8f, 0, 0, Use.NONE, List.of()),
            new Kind("wheel", "Ship's Wheel", "Right-click to give it a spin.",
                    IsleModels.WHEEL_STAND, 7, false, 0.8f, 1.6f, 0, 0, Use.SPIN,
                    List.of(new Part(IsleModels.WHEEL, 0f, 0.625f, 0.225f, 1f))),
            new Kind("flag", "Island Flag", "Your island's flag on a tall pole. It waves.",
                    IsleModels.FLAG_POLE, 5, false, 0.5f, 2.0f, 0, 0, Use.NONE,
                    List.of(new Part(IsleModels.FLAG, 0f, 1.125f, 0f, 1f))),
            new Kind("buoy", "Channel Buoy", "Red and white, with a lamp on top.",
                    IsleModels.BUOY, 4, false, 0.9f, 1.1f, 10, 0, Use.NONE, List.of()),
            // the broker's prizes at the Grand Hub (never sold)
            new Kind("globe", "Brass Globe", "The broker's own globe. It turns slowly.",
                    IsleModels.GLOBE_STAND, 0, true, 0.8f, 1.2f, 0, 0, Use.SPIN,
                    List.of(new Part(IsleModels.GLOBE, 0f, 0.21875f, 0f, 1f))),
            new Kind("golden_anchor", "Golden Anchor", "Solid gold. The broker's thanks for a lot of cargo.",
                    IsleModels.GOLDEN_ANCHOR, 0, true, 1.0f, 1.9f, 0, 0, Use.NONE, List.of()),
            new Kind("airship_model", "Airship Model", "Your airship, small, floating over its stand.",
                    IsleModels.MODEL_STAND, 0, true, 0.8f, 1.5f, 0, 0, Use.NONE,
                    List.of(new Part(IsleModels.ENVELOPE_WHITE, 0f, 0.78f, 0f, AIRSHIP_MODEL),
                            new Part(IsleModels.GONDOLA, 0f, 0.78f, 0f, AIRSHIP_MODEL),
                            new Part(IsleModels.PROPELLER, 0f, 0.78f, 0f, AIRSHIP_MODEL))));

    public static Kind kind(String id) {
        if (id == null) {
            return null;
        }
        for (Kind kind : KINDS) {
            if (kind.id().equalsIgnoreCase(id)) {
                return kind;
            }
        }
        return null;
    }

    /** The props the shop sells, in shop order. */
    public static List<Kind> forSale() {
        List<Kind> out = new ArrayList<>();
        for (Kind kind : KINDS) {
            if (!kind.exclusive()) {
                out.add(kind);
            }
        }
        return out;
    }

    /** One placed prop and what shows it right now. */
    private static final class Placed {
        final Kind kind;
        final int x;
        final int y;
        final int z;
        final float yaw;
        ItemDisplay body;
        final List<ItemDisplay> parts = new ArrayList<>();
        Interaction hit;
        float spin;
        int spinLeft;
        int swing;

        Placed(Kind kind, int x, int y, int z, float yaw) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
        }

        boolean shown() {
            return body != null && body.isValid();
        }

        String line() {
            return kind.id() + ";" + x + ";" + y + ";" + z + ";" + Math.round(yaw);
        }
    }

    private final JavaPlugin plugin;
    private final HostService hosts;
    private final StructureService structures;
    private final IslandFiles files;
    private final NamespacedKey key;
    private final Map<String, List<Placed>> byHost = new HashMap<>();
    private final Map<String, Long> lastSeen = new HashMap<>();
    private final Map<UUID, Placed> byEntity = new HashMap<>();
    private final Map<UUID, ArmorStand> seats = new HashMap<>();
    private java.util.function.Function<IslandHost, String> paintOf = host -> "white";
    private boolean dirty;
    private long clock;

    public IslandDecor(JavaPlugin plugin, HostService hosts, StructureService structures, IslandFiles files) {
        this.plugin = plugin;
        this.hosts = hosts;
        this.structures = structures;
        this.files = files;
        this.key = new NamespacedKey(plugin, "decor");
        load();
    }

    /** The airship model on its stand wears the island's airship paint. */
    public void attachPaint(java.util.function.Function<IslandHost, String> paintOf) {
        if (paintOf != null) {
            this.paintOf = paintOf;
        }
    }

    // ------------------------------------------------------------------------------------------------
    // items
    // ------------------------------------------------------------------------------------------------

    /** The bag item of a decoration: the prop's own model, its name, how to set it down. */
    public ItemStack item(Kind kind, int amount) {
        ItemStack item = IsleModels.item(kind.code());
        item.setAmount(Math.max(1, Math.min(64, amount)));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName((kind.exclusive() ? "§6✦ " : "§e") + kind.name());
            List<String> lore = new ArrayList<>();
            lore.add("§7" + kind.blurb());
            lore.add("");
            lore.add("§8Island decoration" + (kind.exclusive() ? " · a prize from the broker" : ""));
            lore.add("§e▶ Right-click a block on your island");
            lore.add("§8Sneak + right-click it to pick it up");
            meta.setLore(lore);
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, kind.id());
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack item(String id) {
        Kind kind = kind(id);
        return kind == null ? null : item(kind, 1);
    }

    public Kind kindOf(ItemStack item) {
        if (item == null || item.getType() != IsleModels.BASE || !item.hasItemMeta()) {
            return null;
        }
        return kind(item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING));
    }

    // ------------------------------------------------------------------------------------------------
    // setting down, picking up
    // ------------------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        ItemStack hand = event.getItem();
        Kind kind = kindOf(hand);
        if (kind == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        BlockFace face = event.getBlockFace();
        if (face == BlockFace.DOWN) {
            ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .deserialize("§7Click the top of a block to set it down"));
            return;
        }
        Block cell = event.getClickedBlock().getRelative(face);
        if (place(player, kind, cell)) {
            if (player.getGameMode() != GameMode.CREATIVE) {
                hand.setAmount(hand.getAmount() - 1);
            }
        }
    }

    private boolean place(Player player, Kind kind, Block cell) {
        IslandHost host = hosts.at(cell.getLocation());
        if (host == null || !hosts.exists(host)) {
            player.sendMessage("§7Decorations go on your island.");
            return false;
        }
        if (!hosts.canPlace(player, host)) {
            player.sendMessage(hosts.rankHint(host, "set down decorations"));
            return false;
        }
        if (!hosts.inBuildZone(host, cell.getX(), cell.getZ())) {
            player.sendMessage("§7That's beyond your land. Buy more at your Hub.");
            return false;
        }
        boolean free = cell.getType().isAir() || cell.getType() == Material.LIGHT || cell.isReplaceable() && !cell.isLiquid();
        if (!free || cell.isLiquid() || !cell.getRelative(BlockFace.DOWN).getType().isSolid()) {
            player.sendMessage("§7It needs a free spot on solid ground.");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.9f);
            return false;
        }
        if (structures.at(cell.getWorld(), cell.getX(), cell.getY(), cell.getZ()) != null
                || structures.at(cell.getWorld(), cell.getX(), cell.getY() - 1, cell.getZ()) != null) {
            player.sendMessage("§7Not on a building. Pick a spot beside it.");
            return false;
        }
        List<Placed> list = byHost.computeIfAbsent(host.key(), k -> new ArrayList<>());
        for (Placed other : list) {
            if (other.x == cell.getX() && other.z == cell.getZ() && Math.abs(other.y - cell.getY()) < 2) {
                player.sendMessage("§7Something already stands there.");
                return false;
            }
        }
        if (list.size() >= MAX_PER_ISLAND) {
            player.sendMessage("§7Your island has " + MAX_PER_ISLAND + " decorations: pick one up first.");
            return false;
        }
        // it faces you, in steps of 45 degrees
        float yaw = Math.round((player.getLocation().getYaw() + 180f) / 45f) * 45f;
        Placed placed = new Placed(kind, cell.getX(), cell.getY(), cell.getZ(), yaw);
        // flowers and grass in the spot go (with physics, so a tall plant's other half goes too)
        if (!cell.getType().isAir() && cell.getType() != Material.LIGHT) {
            cell.setType(Material.AIR, true);
        }
        list.add(placed);
        dirty = true;
        lightOn(cell.getWorld(), placed);
        show(host, placed, true);
        lastSeen.put(host.key(), System.currentTimeMillis());
        cell.getWorld().playSound(cell.getLocation().add(0.5, 0.5, 0.5), Sound.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 0.9f, 1.0f);
        cell.getWorld().playSound(cell.getLocation().add(0.5, 0.5, 0.5), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS,
                0.5f, 1.4f);
        ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .deserialize("§a✔ " + kind.name() + " §7set down §8· §7sneak + right-click to pick it up"));
        return true;
    }

    private void pickUp(Player player, IslandHost host, Placed placed) {
        if (!hosts.canPlace(player, host)) {
            player.sendMessage(hosts.rankHint(host, "pick up decorations"));
            return;
        }
        List<Placed> list = byHost.get(host.key());
        if (list == null || !list.remove(placed)) {
            return;
        }
        dirty = true;
        hide(placed);
        World world = hosts.world(host);
        if (world != null) {
            lightOff(world, placed);
            world.playSound(new Location(world, placed.x + 0.5, placed.y + 0.5, placed.z + 0.5), Sound.ENTITY_ITEM_PICKUP,
                    SoundCategory.BLOCKS, 0.8f, 1.0f);
        }
        ItemStack back = item(placed.kind, 1);
        player.getInventory().addItem(back).values()
                .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
        ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .deserialize("§e" + placed.kind.name() + " §7back in your bag"));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEntityEvent event) {
        Placed placed = byEntity.get(event.getRightClicked().getUniqueId());
        if (placed == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        IslandHost host = hosts.at(event.getRightClicked().getLocation());
        if (host == null) {
            return;
        }
        if (player.isSneaking()) {
            pickUp(player, host, placed);
            return;
        }
        use(player, host, placed);
    }

    /** A left click on a prop's click box: no fight, no "you can't hit that here". */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHit(EntityDamageByEntityEvent event) {
        if (byEntity.containsKey(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** Nobody builds a block into a prop. */
    @EventHandler(ignoreCancelled = true)
    public void onBlock(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        IslandHost host = hosts.at(block.getLocation());
        if (host == null) {
            return;
        }
        for (Placed placed : byHost.getOrDefault(host.key(), List.of())) {
            if (placed.x == block.getX() && placed.z == block.getZ()
                    && block.getY() >= placed.y && block.getY() <= placed.y + Math.max(0, (int) Math.ceil(placed.kind.height()) - 1)) {
                event.setCancelled(true);
                ActionBarLane.show(event.getPlayer(), net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                        .legacySection().deserialize("§7" + placed.kind.name() + " stands there §8· sneak + right-click it to move it"));
                return;
            }
        }
    }

    // ------------------------------------------------------------------------------------------------
    // what props do
    // ------------------------------------------------------------------------------------------------

    private static final String[] SIGHTS = {
            "A gull, judging you.", "The broker's airship, far out. Probably late.", "Somebody else's island. Smaller.",
            "Clouds. Lots of them.", "Your own Dock. It looks busy from up here.", "A whale-shaped cloud. Or a whale.",
            "Nothing. The sea keeps its secrets.", "The mainland. Somewhere."};

    private void use(Player player, IslandHost host, Placed placed) {
        World world = player.getWorld();
        Location centre = new Location(world, placed.x + 0.5, placed.y + 0.8, placed.z + 0.5);
        switch (placed.kind.use()) {
            case SIT -> sit(player, placed);
            case RING -> {
                placed.swing = 24;
                world.playSound(centre.clone().add(0, 1.0, 0), Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 1.0f, 1.25f);
                world.playSound(centre.clone().add(0, 1.0, 0), Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 0.4f, 1.4f);
            }
            case SPIN -> {
                placed.spinLeft = 36;
                world.playSound(centre, Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, SoundCategory.BLOCKS, 0.7f, 0.7f);
            }
            case LOOK -> {
                player.playSound(centre, Sound.ITEM_SPYGLASS_USE, SoundCategory.PLAYERS, 1.0f, 1.0f);
                ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                        .deserialize("§b🔭 §f" + SIGHTS[ThreadLocalRandom.current().nextInt(SIGHTS.length)]));
            }
            default -> {
                if (hosts.canPlace(player, host)) {
                    ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                            .legacySection().deserialize("§7Sneak + right-click to pick it up"));
                }
            }
        }
    }

    private void sit(Player player, Placed placed) {
        if (player.isInsideVehicle() || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Quaternionf turn = IsleModels.face(placed.yaw);
        Location base = new Location(player.getWorld(), placed.x + 0.5, placed.y, placed.z + 0.5);
        Location best = null;
        for (float side : new float[]{-0.47f, 0.47f}) {
            Vector3f local = new Vector3f(side, 0f, 0.03f).rotate(turn);
            Location seat = base.clone().add(local.x, 7.0 / 16.0 - SINK, local.z);
            boolean taken = false;
            for (ArmorStand stand : seats.values()) {
                if (stand.isValid() && stand.getLocation().distanceSquared(seat) < 0.09) {
                    taken = true;
                }
            }
            if (!taken && (best == null || seat.distanceSquared(player.getLocation()) < best.distanceSquared(player.getLocation()))) {
                best = seat;
            }
        }
        if (best == null) {
            return;
        }
        best.setYaw(placed.yaw);
        Location at = best;
        ArmorStand seat = player.getWorld().spawn(at, ArmorStand.class, s -> {
            s.setPersistent(false);
            s.addScoreboardTag(TAG);
            s.setInvisible(true);
            s.setMarker(true);
            s.setSmall(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setSilent(true);
        });
        player.setRotation(placed.yaw, 6f);
        seat.addPassenger(player);
        seats.put(player.getUniqueId(), seat);
        player.playSound(at, Sound.BLOCK_WOOD_STEP, 0.5f, 0.8f);
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (event.getDismounted() instanceof ArmorStand stand && stand.getScoreboardTags().contains(TAG)) {
            if (event.getEntity() instanceof Player player) {
                seats.remove(player.getUniqueId());
                if (player.isSneaking()) {
                    Location up = stand.getLocation().add(0, 0.6, 0);
                    up.setYaw(player.getLocation().getYaw());
                    up.setPitch(player.getLocation().getPitch());
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (player.isOnline()) {
                            player.teleport(up);
                        }
                    });
                }
            }
            Bukkit.getScheduler().runTask(plugin, stand::remove);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        ArmorStand stand = seats.remove(event.getPlayer().getUniqueId());
        if (stand != null && stand.isValid()) {
            stand.remove();
        }
    }

    // ------------------------------------------------------------------------------------------------
    // light
    // ------------------------------------------------------------------------------------------------

    private void lightOn(World world, Placed placed) {
        if (placed.kind.light() <= 0) {
            return;
        }
        Block block = world.getBlockAt(placed.x, placed.y + placed.kind.lightUp(), placed.z);
        if (!block.getType().isAir() && block.getType() != Material.LIGHT) {
            return;
        }
        block.setType(Material.LIGHT, false);
        if (block.getBlockData() instanceof Light light) {
            light.setLevel(Math.max(1, Math.min(15, placed.kind.light())));
            block.setBlockData(light, false);
        }
    }

    private void lightOff(World world, Placed placed) {
        if (placed.kind.light() <= 0) {
            return;
        }
        Block block = world.getBlockAt(placed.x, placed.y + placed.kind.lightUp(), placed.z);
        if (block.getType() == Material.LIGHT) {
            block.setType(Material.AIR, false);
        }
    }

    // ------------------------------------------------------------------------------------------------
    // showing: like the island border, while somebody is on the island
    // ------------------------------------------------------------------------------------------------

    /** Every two seconds: props for every island somebody is on, taken down a minute after the last one left. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            IslandHost host = hosts.at(player.getLocation());
            if (host == null || !hosts.exists(host)) {
                continue;
            }
            List<Placed> list = byHost.get(host.key());
            if (list == null || list.isEmpty()) {
                continue;
            }
            lastSeen.put(host.key(), now);
            for (Placed placed : list) {
                if (!placed.shown()) {
                    show(host, placed, false);
                }
            }
        }
        for (Iterator<Map.Entry<String, Long>> it = lastSeen.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Long> entry = it.next();
            if (now - entry.getValue() > IDLE_MS) {
                for (Placed placed : byHost.getOrDefault(entry.getKey(), List.of())) {
                    hide(placed);
                }
                it.remove();
            }
        }
        if (++clock % 30 == 0) {
            saveIfDirty();
        }
    }

    /** Every five ticks: what moves (flags, globes, the little airship, lanterns, wheels, bells). */
    public void animate() {
        long ticks = Bukkit.getCurrentTick();
        for (Map.Entry<String, Long> entry : lastSeen.entrySet()) {
            for (Placed placed : byHost.getOrDefault(entry.getKey(), List.of())) {
                if (!placed.shown()) {
                    continue;
                }
                switch (placed.kind.id()) {
                    case "flag" -> {
                        if (ticks % 10 == 0) {
                            float sway = (float) Math.toRadians(14 * Math.sin(ticks * 0.035 + placed.x));
                            posePart(placed, 0, new Quaternionf().rotateY(sway), 10);
                        }
                    }
                    case "globe" -> {
                        placed.spin += placed.spinLeft > 0 ? 0.5f : 0.06f;
                        placed.spinLeft = Math.max(0, placed.spinLeft - 5);
                        posePart(placed, 0, new Quaternionf().rotateY(placed.spin), 5);
                    }
                    case "wheel" -> {
                        if (placed.spinLeft > 0) {
                            placed.spin += 0.18f * placed.spinLeft / 12f;
                            placed.spinLeft = Math.max(0, placed.spinLeft - 5);
                            posePart(placed, 0, new Quaternionf().rotateZ(placed.spin), 5);
                        }
                    }
                    case "bell_post" -> {
                        if (placed.swing > 0) {
                            float angle = (float) Math.toRadians(22 * Math.sin(placed.swing * 0.9) * placed.swing / 24.0);
                            swingBell(placed, angle);
                            placed.swing = Math.max(0, placed.swing - 5);
                            if (placed.swing == 0) {
                                swingBell(placed, 0f);
                            }
                        }
                    }
                    case "airship_model" -> {
                        if (ticks % 10 == 0) {
                            placed.spin += 1.1f;
                            float bob = (float) (0.04 * Math.sin(ticks * 0.05 + placed.z));
                            Quaternionf face = IsleModels.face(placed.yaw);
                            for (int i = 0; i < placed.parts.size(); i++) {
                                Part part = placed.kind.parts().get(i);
                                Quaternionf turn = part.code() == IsleModels.PROPELLER
                                        ? new Quaternionf(face).rotateX(placed.spin) : face;
                                pose(placed.parts.get(i), partTranslation(placed.kind, i, face).add(0f, bob, 0f), turn,
                                        part.scale(), 10);
                            }
                        }
                    }
                    case "paper_lantern" -> {
                        if (ticks % 20 == 0) {
                            float bob = (float) (0.08 * Math.sin(ticks * 0.04 + placed.x));
                            pose(placed.body, new Vector3f(0f, 1.3f + bob, 0f),
                                    new Quaternionf().rotateY((float) (ticks * 0.004 + placed.z)), 1.3f, 20);
                        }
                    }
                    default -> {
                    }
                }
            }
        }
    }

    private void swingBell(Placed placed, float angle) {
        if (placed.parts.isEmpty()) {
            return;
        }
        Quaternionf face = IsleModels.face(placed.yaw);
        // the bell hangs from its top (8, 16, 8): swing about that point, not its middle
        Vector3f hinge = new Vector3f(0f, 0.5f, 0f);
        Quaternionf swing = new Quaternionf().rotateX(angle);
        Vector3f shift = new Vector3f(hinge).sub(new Vector3f(hinge).rotate(swing)).rotate(face);
        Vector3f translation = partTranslation(placed.kind, 0, face).add(shift);
        pose(placed.parts.get(0), translation, new Quaternionf(face).mul(swing), 1f, 5);
    }

    /** Turns moving part {@code index} by {@code local} (about its own centre) on top of the prop's facing. */
    private void posePart(Placed placed, int index, Quaternionf local, int ticks) {
        if (index >= placed.parts.size()) {
            return;
        }
        Part part = placed.kind.parts().get(index);
        Quaternionf face = IsleModels.face(placed.yaw);
        pose(placed.parts.get(index), partTranslation(placed.kind, index, face), new Quaternionf(face).mul(local),
                part.scale(), ticks);
    }

    /** Where the propeller of the airship model turns, in blocks from the ship's model centre (unscaled). */
    private static final Vector3f PROP_HUB = new Vector3f((-11.4f - 8f) / 16f, (-9f - 8f) / 16f, 0f);

    /** The translation of moving part {@code index} on a prop turned by {@code face}, from the display's foot. */
    private static Vector3f partTranslation(Kind kind, int index, Quaternionf face) {
        Part part = kind.parts().get(index);
        Vector3f offset = new Vector3f(part.x(), part.y(), part.z());
        if (part.code() == IsleModels.PROPELLER) {
            offset.add(new Vector3f(PROP_HUB).mul(part.scale()));
        }
        return offset.rotate(face).add(0f, 0.5f, 0f);
    }

    private static void pose(ItemDisplay display, Vector3f translation, Quaternionf rotation, float scale, int ticks) {
        if (display == null || !display.isValid()) {
            return;
        }
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(new Transformation(translation, rotation, new Vector3f(scale, scale, scale),
                IsleModels.flip()));
    }

    private void show(IslandHost host, Placed placed, boolean grow) {
        World world = hosts.world(host);
        if (world == null || !world.isChunkLoaded(placed.x >> 4, placed.z >> 4)) {
            return;
        }
        hide(placed);
        Location base = new Location(world, placed.x + 0.5, placed.y, placed.z + 0.5);
        Quaternionf face = IsleModels.face(placed.yaw);
        float lift = placed.kind.id().equals("paper_lantern") ? 1.3f : 0.5f;
        float scale = placed.kind.id().equals("paper_lantern") ? 1.3f : 1f;
        placed.body = spawnModel(world, base, placed.kind.code(), new Vector3f(0f, lift, 0f), face, grow ? 0.01f : scale,
                false);
        byEntity.put(placed.body.getUniqueId(), placed);
        for (int i = 0; i < placed.kind.parts().size(); i++) {
            Part part = placed.kind.parts().get(i);
            int code = part.code();
            if (code == IsleModels.ENVELOPE_WHITE) {
                code = IsleModels.envelope(paintOf.apply(host));
            }
            ItemDisplay display = spawnModel(world, base, code, partTranslation(placed.kind, i, face), new Quaternionf(face),
                    grow ? 0.01f : part.scale(), false);
            placed.parts.add(display);
            byEntity.put(display.getUniqueId(), placed);
        }
        placed.hit = world.spawn(base, Interaction.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setInteractionWidth(placed.kind.width());
            d.setInteractionHeight(placed.kind.height());
            d.setResponsive(true);
        });
        byEntity.put(placed.hit.getUniqueId(), placed);
        if (grow) {
            // a new prop grows out of its spot
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                pose(placed.body, new Vector3f(0f, lift, 0f), face, scale, 6);
                for (int i = 0; i < placed.parts.size(); i++) {
                    Part part = placed.kind.parts().get(i);
                    ItemDisplay display = placed.parts.get(i);
                    if (display.isValid()) {
                        Transformation now = display.getTransformation();
                        pose(display, now.getTranslation(), now.getLeftRotation(), part.scale(), 6);
                    }
                }
            }, 2L);
        }
    }

    private ItemDisplay spawnModel(World world, Location base, int code, Vector3f translation, Quaternionf rotation, float scale,
                                   boolean privateView) {
        return world.spawn(base, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            if (privateView) {
                d.setVisibleByDefault(false);
            }
            d.setItemStack(IsleModels.item(code));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setViewRange(1.2f);
            d.setShadowRadius(0f);
            d.setTransformation(new Transformation(translation, rotation, new Vector3f(scale, scale, scale), IsleModels.flip()));
        });
    }

    private void hide(Placed placed) {
        if (placed.body != null) {
            byEntity.remove(placed.body.getUniqueId());
            if (placed.body.isValid()) {
                placed.body.remove();
            }
            placed.body = null;
        }
        for (ItemDisplay part : placed.parts) {
            byEntity.remove(part.getUniqueId());
            if (part.isValid()) {
                part.remove();
            }
        }
        placed.parts.clear();
        if (placed.hit != null) {
            byEntity.remove(placed.hit.getUniqueId());
            if (placed.hit.isValid()) {
                placed.hit.remove();
            }
            placed.hit = null;
        }
    }

    /** Shutdown: nothing stays standing (the saves keep the props). */
    public void clear() {
        for (List<Placed> list : byHost.values()) {
            for (Placed placed : list) {
                hide(placed);
            }
        }
        for (ArmorStand stand : seats.values()) {
            if (stand.isValid()) {
                stand.eject();
                stand.remove();
            }
        }
        seats.clear();
        lastSeen.clear();
        saveIfDirty();
    }

    /** The island is gone (wiped): its props go with it, light blocks included. */
    public void forget(IslandHost host) {
        List<Placed> list = byHost.remove(host.key());
        lastSeen.remove(host.key());
        if (list == null) {
            return;
        }
        World world = hosts.world(host);
        for (Placed placed : list) {
            hide(placed);
            if (world != null) {
                lightOff(world, placed);
            }
        }
    }

    /** How many props stand on this island. */
    public int count(IslandHost host) {
        return byHost.getOrDefault(host.key(), List.of()).size();
    }

    // ------------------------------------------------------------------------------------------------
    // the staff test rig (/island admin puppet <player> decor|useprop): what the player's own clicks would do
    // ------------------------------------------------------------------------------------------------

    public String puppetGive(Player player, String id) {
        Kind kind = kind(id);
        if (kind == null) {
            return "unknown decor " + id;
        }
        player.getInventory().addItem(item(kind, 1));
        return "gave " + kind.id();
    }

    public String puppetPlace(Player player, String id) {
        Kind kind = kind(id);
        if (kind == null) {
            return "unknown decor " + id;
        }
        Block target = player.getTargetBlockExact(12);
        if (target == null) {
            return "looks at nothing";
        }
        Block cell = target.getRelative(BlockFace.UP);
        return place(player, kind, cell) ? "placed " + kind.id() + " at " + cell.getX() + " " + cell.getY() + " " + cell.getZ()
                : "refused at " + cell.getX() + " " + cell.getY() + " " + cell.getZ();
    }

    /** Uses (or with {@code sneak} picks up) the prop nearest to where the player looks, within six blocks. */
    public String puppetUse(Player player, boolean sneak) {
        IslandHost host = hosts.at(player.getLocation());
        if (host == null) {
            return "not on an island";
        }
        Placed best = null;
        double bestScore = Double.MAX_VALUE;
        org.bukkit.util.Vector eye = player.getEyeLocation().toVector();
        org.bukkit.util.Vector look = player.getEyeLocation().getDirection();
        for (Placed placed : byHost.getOrDefault(host.key(), List.of())) {
            org.bukkit.util.Vector to = new org.bukkit.util.Vector(placed.x + 0.5, placed.y + 0.8, placed.z + 0.5).subtract(eye);
            double dist = to.length();
            if (dist > 6.0) {
                continue;
            }
            double score = dist * (1.5 - look.dot(to.normalize()));
            if (score < bestScore) {
                bestScore = score;
                best = placed;
            }
        }
        if (best == null) {
            return "no prop near";
        }
        if (sneak) {
            pickUp(player, host, best);
            return "picked up " + best.kind.id();
        }
        use(player, host, best);
        return "used " + best.kind.id();
    }

    // ------------------------------------------------------------------------------------------------
    // the shop's preview: the prop, life size, in front of you (only you see it), turning once
    // ------------------------------------------------------------------------------------------------

    public void preview(Player player, Kind kind, String priceLine) {
        Location eye = player.getLocation();
        org.bukkit.util.Vector ahead = eye.getDirection().setY(0);
        if (ahead.lengthSquared() < 1.0e-4) {
            ahead = new org.bukkit.util.Vector(0, 0, 1);
        }
        ahead.normalize().multiply(2.6);
        Location base = eye.clone().add(ahead);
        base.setY(Math.floor(eye.getY()));
        base.setYaw(0f);
        base.setPitch(0f);
        World world = player.getWorld();
        float facing = eye.getYaw() + 180f;
        List<Entity> shown = new ArrayList<>();
        Quaternionf face = IsleModels.face(facing);
        float lift = kind.id().equals("paper_lantern") ? 1.3f : 0.5f;
        ItemDisplay body = spawnModel(world, base, kind.code(), new Vector3f(0f, lift, 0f), face, 0.01f, true);
        shown.add(body);
        List<ItemDisplay> parts = new ArrayList<>();
        for (int i = 0; i < kind.parts().size(); i++) {
            ItemDisplay display = spawnModel(world, base, kind.parts().get(i).code(), partTranslation(kind, i, face), face,
                    0.01f, true);
            parts.add(display);
            shown.add(display);
        }
        TextDisplay label = world.spawn(base.clone().add(0, Math.max(1.2, kind.height()) + 0.6, 0), TextDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.addScoreboardTag(TAG);
            d.setBillboard(Display.Billboard.CENTER);
            d.text(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .deserialize("§e" + kind.name() + "\n" + priceLine));
            d.setBackgroundColor(org.bukkit.Color.fromARGB(150, 16, 16, 24));
        });
        shown.add(label);
        for (Entity entity : shown) {
            entity.setVisibleByDefault(false);
            player.showEntity(plugin, entity);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.3f);
        float scale = kind.id().equals("paper_lantern") ? 1.3f : 1f;
        new org.bukkit.scheduler.BukkitRunnable() {
            int t;

            @Override
            public void run() {
                t += 5;
                if (t > 140 || !player.isOnline() || player.getWorld() != world) {
                    shown.forEach(Entity::remove);
                    cancel();
                    return;
                }
                float turn = (float) Math.toRadians(-facing) + (float) (t / 140.0 * Math.PI * 2);
                Quaternionf q = new Quaternionf().rotateY(turn);
                float s = t >= 130 ? 0.01f : 1f;
                pose(body, new Vector3f(0f, lift, 0f), q, s * scale, 5);
                for (int i = 0; i < parts.size(); i++) {
                    pose(parts.get(i), partTranslation(kind, i, q), q, s * kind.parts().get(i).scale(), 5);
                }
            }
        }.runTaskTimer(plugin, 2L, 5L);
    }

    // ------------------------------------------------------------------------------------------------
    // saving (into the island's own file, section "decor")
    // ------------------------------------------------------------------------------------------------

    private void load() {
        int count = 0;
        for (String hostKey : files.keys()) {
            YamlConfiguration doc = files.doc(hostKey);
            List<String> lines = doc.getStringList("decor.props");
            if (lines.isEmpty()) {
                continue;
            }
            List<Placed> list = new ArrayList<>();
            for (String line : lines) {
                String[] parts = line.split(";");
                Kind kind = parts.length < 5 ? null : kind(parts[0]);
                if (kind == null) {
                    continue;
                }
                try {
                    list.add(new Placed(kind, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                            Integer.parseInt(parts[3]), Float.parseFloat(parts[4])));
                } catch (NumberFormatException ignored) {
                    // a broken line is skipped, the rest of the island's props stay
                }
            }
            if (!list.isEmpty()) {
                byHost.put(hostKey, list);
                count += list.size();
            }
        }
        if (count > 0) {
            plugin.getLogger().info("Island decorations: " + count + " on " + byHost.size() + " islands.");
        }
    }

    public void saveIfDirty() {
        if (!dirty) {
            return;
        }
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, List<Placed>> entry : byHost.entrySet()) {
            List<String> lines = new ArrayList<>();
            for (Placed placed : entry.getValue()) {
                lines.add(placed.line());
            }
            out.put(entry.getKey(), lines);
        }
        for (Map.Entry<String, List<String>> entry : out.entrySet()) {
            IslandHost host = IslandHost.parse(entry.getKey());
            if (host == null || !hosts.exists(host)) {
                continue;
            }
            files.replace(entry.getKey(), "decor").set("props", entry.getValue());
        }
        files.flush();
        dirty = false;
    }

    /** For the shop: the price line of a prop. */
    public static String price(Kind kind) {
        return kind.exclusive() ? "§6A prize from the broker" : "§b" + kind.price() + " Dock Marks";
    }

    public static String describe(Kind kind) {
        return kind.name().toLowerCase(Locale.ROOT);
    }
}
