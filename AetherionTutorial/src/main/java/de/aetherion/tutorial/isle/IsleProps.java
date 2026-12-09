package de.aetherion.tutorial.isle;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.Txt;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The isle's bench and telescope props do something (Robb, 2026-12-01: "benches must be sittable like in the hub,
 * the binocular usable, maybe one coin for thirty seconds, for fun").
 *
 * <p>The props come from the world's own {@code decor.json} (Core WorldDecor shows them; tools/isle writes them with
 * a {@code kind}). A bench gets two click boxes, one per seat, like the hub's benches (same model): click and you sit,
 * looking the way the bench looks; sneak to stand up. A telescope gets one click box: one coin (free where there are
 * no coins), and for thirty seconds you have a spyglass in your hand: hold right-click to look. Sneaking, walking off
 * or the time ends it; the spyglass goes and whatever was in your hand is back. A spyglass hand-over that a crash
 * interrupted is undone on the next join (the item that was in the hand waits in the player's data).
 */
final class IsleProps implements Listener {

    private static final String TAG = "ae_isle_prop";
    private static final String SEAT_TAG = "ae_isle_seat";
    private static final int BENCH = 8304;
    private static final int TELESCOPE = 8305;
    /** the hub bench model: seat boards 7 px up, two seats 0.47 left and right of the middle */
    private static final double SINK = 0.09;
    private static final double SEAT_Y = 7.0 / 16.0 - SINK;
    private static final double SEAT_X = 0.47;
    private static final double SEAT_Z = 0.03;
    private static final int LOOK_TICKS = 20 * 30;
    private static final long LOOK_PRICE = 1L;

    private final TutorialPlugin plugin;
    private final Isle isle;
    private final NamespacedKey lensKey;
    private final NamespacedKey heldKey;
    private final List<Prop> props = new ArrayList<>();
    private final Map<UUID, ArmorStand> seats = new HashMap<>();
    private final Map<UUID, Location> exits = new HashMap<>();
    /** players at a telescope: until which tick, and where it stands */
    private final Map<UUID, Long> looking = new HashMap<>();
    private final Map<UUID, Location> lookingAt = new HashMap<>();

    private record Prop(boolean bench, Location at, float yaw, double scale, Interaction[] hit) {
    }

    IsleProps(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
        this.lensKey = new NamespacedKey(plugin, "isle_lens");
        this.heldKey = new NamespacedKey(plugin, "isle_lens_held");
        load();
    }

    private void load() {
        World world = isle.world();
        for (Entity e : world.getEntities()) {
            if (e.getScoreboardTags().contains(TAG) || e.getScoreboardTags().contains(SEAT_TAG)) {
                e.remove();
            }
        }
        File file = new File(world.getWorldFolder(), "decor.json");
        if (!file.isFile()) {
            return;
        }
        try {
            JsonElement root = JsonParser.parseString(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            Iterable<JsonElement> list = root.isJsonArray() ? root.getAsJsonArray()
                    : root.getAsJsonObject().has("props") ? root.getAsJsonObject().getAsJsonArray("props") : List.of();
            for (JsonElement element : list) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject o = element.getAsJsonObject();
                int cmd = o.has("cmd") ? o.get("cmd").getAsInt() : 0;
                String item = o.has("item") ? o.get("item").getAsString() : "";
                if (!item.endsWith("armadillo_scute") || (cmd != BENCH && cmd != TELESCOPE)) {
                    continue;
                }
                Location at = new Location(world, num(o, "x"), num(o, "y"), num(o, "z"));
                double scale = o.has("scale") ? o.get("scale").getAsDouble() : 1.0;
                props.add(new Prop(cmd == BENCH, at, (float) num(o, "yaw"), scale, new Interaction[cmd == BENCH ? 2 : 1]));
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("Benches and telescopes: decor.json could not be read: " + ex);
        }
        plugin.getLogger().info("Morningbell props: " + props.stream().filter(Prop::bench).count() + " benches, "
                + props.stream().filter(p -> !p.bench()).count() + " telescopes to use.");
    }

    private static double num(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsDouble() : 0.0;
    }

    private static Quaternionf face(float yaw) {
        return new Quaternionf().rotateY((float) Math.toRadians(-yaw));
    }

    private static Location seat(Prop p, int i) {
        Vector3f local = new Vector3f((float) ((i == 0 ? -SEAT_X : SEAT_X) * p.scale()), 0, (float) (SEAT_Z * p.scale()))
                .rotate(face(p.yaw()));
        Location l = p.at().clone().add(local.x, SEAT_Y * p.scale(), local.z);
        l.setYaw(p.yaw());
        l.setPitch(0f);
        return l;
    }

    /**
     * Where birds sit at the first bench on the way down from {@code top} to {@code foot} (the Bell Steps' balcony
     * bench): its two seats and two spots on the paving in front of it. Empty when no bench stands by that way.
     */
    List<Location> firstBenchPerches(Location top, Location foot) {
        double dx = foot.getX() - top.getX();
        double dz = foot.getZ() - top.getZ();
        double len2 = Math.max(1.0, dx * dx + dz * dz);
        Prop best = null;
        double bestAlong = Double.MAX_VALUE;
        for (Prop p : props) {
            if (!p.bench() || p.at().getWorld() != top.getWorld()) {
                continue;
            }
            double px = p.at().getX() - top.getX();
            double pz = p.at().getZ() - top.getZ();
            double along = (px * dx + pz * dz) / len2;
            double side = Math.abs(px * dz - pz * dx) / Math.sqrt(len2);
            if (along < -0.05 || along > 1.05 || side > 8.0) {
                continue;
            }
            if (along < bestAlong) {
                bestAlong = along;
                best = p;
            }
        }
        List<Location> out = new ArrayList<>();
        if (best == null) {
            return out;
        }
        out.add(seat(best, 0));
        out.add(seat(best, 1));
        // in front of the bench (it looks along its yaw), on the paving
        double yaw = Math.toRadians(best.yaw());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double rx = Math.cos(yaw);
        double rz = Math.sin(yaw);
        for (double r : new double[] {-0.55, 0.7}) {
            Location ground = best.at().clone().add(fx * 1.0 + rx * r, 0, fz * 1.0 + rz * r);
            ground.setY(Math.floor(best.at().getY() + 0.05));
            out.add(ground);
        }
        return out;
    }

    /** Twice a second: the click boxes of props in loaded chunks are there; a telescope's time runs out. */
    void tick() {
        for (Prop p : props) {
            World w = p.at().getWorld();
            if (!w.isChunkLoaded(p.at().getBlockX() >> 4, p.at().getBlockZ() >> 4)) {
                continue;
            }
            for (int i = 0; i < p.hit().length; i++) {
                if (p.hit()[i] != null && p.hit()[i].isValid()) {
                    continue;
                }
                Location foot = p.bench() ? seat(p, i) : p.at().clone();
                foot.setY(p.at().getY());
                boolean bench = p.bench();
                p.hit()[i] = w.spawn(foot, Interaction.class, d -> {
                    d.setPersistent(false);
                    d.addScoreboardTag(TAG);
                    d.setInteractionWidth(bench ? 0.94f : 1.1f);
                    d.setInteractionHeight(bench ? 1.0f : 1.7f);
                    d.setResponsive(true);
                });
            }
        }
        long now = Bukkit.getCurrentTick();
        for (Map.Entry<UUID, Long> e : new ArrayList<>(looking.entrySet())) {
            Player player = Bukkit.getPlayer(e.getKey());
            Location at = lookingAt.get(e.getKey());
            boolean away = player != null && (at == null || at.getWorld() != player.getWorld()
                    || at.distanceSquared(player.getLocation()) > 3.5 * 3.5);
            if (player == null || now >= e.getValue() || away) {
                if (player != null) {
                    stand(player);
                } else {
                    looking.remove(e.getKey());
                    lookingAt.remove(e.getKey());
                }
            }
        }
    }

    // ------------------------------------------------------------------ clicks

    private boolean click(Player player, Entity clicked) {
        if (!(clicked instanceof Interaction) || !clicked.getScoreboardTags().contains(TAG)) {
            return false;
        }
        for (Prop p : props) {
            for (int i = 0; i < p.hit().length; i++) {
                if (!clicked.equals(p.hit()[i])) {
                    continue;
                }
                if (p.bench()) {
                    Vector3f front = new Vector3f(0, 0, 0.85f).rotate(face(p.yaw()));
                    Location exit = p.at().clone().add(front.x, 0, front.z);
                    if (!sit(player, seat(p, i), exit)) {
                        sit(player, seat(p, 1 - i), exit);
                    }
                } else {
                    look(player, p);
                }
                return true;
            }
        }
        return true;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        if (event.getHand() == EquipmentSlot.HAND && click(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        if (click(event.getPlayer(), event.getAttacked())) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ sitting

    /** false when somebody already sits there */
    private boolean sit(Player player, Location at, Location exit) {
        if (player.isInsideVehicle() || player.getGameMode() == GameMode.SPECTATOR || player.isSneaking()) {
            return true;
        }
        for (ArmorStand s : seats.values()) {
            if (s.isValid() && s.getLocation().distanceSquared(at) < 0.09) {
                return false;
            }
        }
        ArmorStand seat = at.getWorld().spawn(at, ArmorStand.class, s -> {
            s.setPersistent(false);
            s.addScoreboardTag(SEAT_TAG);
            s.setInvisible(true);
            s.setMarker(true);
            s.setSmall(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setSilent(true);
        });
        player.setRotation(at.getYaw(), 6f);
        seat.addPassenger(player);
        seats.put(player.getUniqueId(), seat);
        exits.put(player.getUniqueId(), exit);
        player.playSound(at, Sound.BLOCK_WOOD_STEP, 0.5f, 0.8f);
        return true;
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getDismounted() instanceof ArmorStand s) || !s.getScoreboardTags().contains(SEAT_TAG)) {
            return;
        }
        if (event.getEntity() instanceof Player p) {
            seats.remove(p.getUniqueId());
            Location out = exits.remove(p.getUniqueId());
            if (p.isSneaking()) {
                Location up = out != null ? out.clone() : s.getLocation().add(0, 0.7, 0);
                up.setYaw(p.getLocation().getYaw());
                up.setPitch(p.getLocation().getPitch());
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (p.isOnline()) {
                        p.teleport(up);
                    }
                });
            }
        }
        Bukkit.getScheduler().runTask(plugin, s::remove);
    }

    // ------------------------------------------------------------------ the telescope

    private void look(Player player, Prop p) {
        if (looking.containsKey(player.getUniqueId()) || player.isInsideVehicle()) {
            return;
        }
        CoinAccess coins = AetherServices.coins();
        if (coins != null) {
            boolean paid;
            try {
                paid = coins.take(player, LOOK_PRICE);
            } catch (RuntimeException ex) {
                paid = true;
            }
            if (!paid) {
                Txt.actionBar(player, Txt.t(player, "§7The telescope wants §6one coin §7for thirty seconds",
                        "§7Das Fernrohr will §6eine Münze §7für dreißig Sekunden"));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.5f, 0.7f);
                return;
            }
        }
        giveLens(player);
        // the click box goes for this player while they look: holding right-click must reach the spyglass
        for (Interaction hit : p.hit()) {
            if (hit != null && hit.isValid()) {
                player.hideEntity(plugin, hit);
            }
        }
        looking.put(player.getUniqueId(), (long) Bukkit.getCurrentTick() + LOOK_TICKS);
        lookingAt.put(player.getUniqueId(), p.at().clone());
        player.playSound(player.getLocation(), Sound.ITEM_SPYGLASS_USE, SoundCategory.PLAYERS, 0.8f, 1.0f);
        Txt.actionBar(player, Txt.t(player, "§fHold right-click §7to look · thirty seconds · §fsneak §7to stop",
                "§fRechtsklick halten §7zum Schauen · dreißig Sekunden · §fSchleichen §7beendet es"));
    }

    private ItemStack lens() {
        ItemStack glass = new ItemStack(Material.SPYGLASS);
        ItemMeta meta = glass.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(lensKey, PersistentDataType.BYTE, (byte) 1);
            glass.setItemMeta(meta);
        }
        return glass;
    }

    private boolean isLens(ItemStack item) {
        return item != null && item.getType() == Material.SPYGLASS && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(lensKey, PersistentDataType.BYTE);
    }

    /** The spyglass goes into the hand; what was there waits in the player's data until it comes back. */
    private void giveLens(Player player) {
        PlayerInventory inventory = player.getInventory();
        int slot = inventory.getHeldItemSlot();
        ItemStack held = inventory.getItem(slot);
        if (held != null && !held.getType().isAir()) {
            player.getPersistentDataContainer().set(heldKey, PersistentDataType.BYTE_ARRAY, held.serializeAsBytes());
        }
        inventory.setItem(slot, lens());
    }

    /** The spyglass goes, the hand gets back what it held. */
    private void takeLens(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getSize(); i++) {
            if (isLens(inventory.getItem(i))) {
                inventory.setItem(i, null);
            }
        }
        if (isLens(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
        byte[] bytes = player.getPersistentDataContainer().get(heldKey, PersistentDataType.BYTE_ARRAY);
        if (bytes == null) {
            return;
        }
        player.getPersistentDataContainer().remove(heldKey);
        try {
            ItemStack back = ItemStack.deserializeBytes(bytes);
            int slot = inventory.getHeldItemSlot();
            ItemStack now = inventory.getItem(slot);
            if (now == null || now.getType().isAir()) {
                inventory.setItem(slot, back);
            } else {
                inventory.addItem(back).values()
                        .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Telescope: the item " + player.getName() + " held could not be given back: " + ex);
        }
    }

    /** Ends a look at the telescope: the spyglass goes, the hand gets its item back. */
    private void stand(Player player) {
        looking.remove(player.getUniqueId());
        lookingAt.remove(player.getUniqueId());
        takeLens(player);
        for (Prop p : props) {
            if (!p.bench()) {
                for (Interaction hit : p.hit()) {
                    if (hit != null && hit.isValid()) {
                        player.showEntity(plugin, hit);
                    }
                }
            }
        }
        player.playSound(player.getLocation(), Sound.ITEM_SPYGLASS_STOP_USING, SoundCategory.PLAYERS, 0.6f, 1.0f);
    }

    @EventHandler
    public void onSneak(org.bukkit.event.player.PlayerToggleSneakEvent event) {
        if (event.isSneaking() && looking.containsKey(event.getPlayer().getUniqueId())) {
            stand(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (isLens(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(InventoryClickEvent event) {
        boolean hotbarLens = event.getHotbarButton() >= 0
                && isLens(event.getWhoClicked().getInventory().getItem(event.getHotbarButton()));
        if (isLens(event.getCurrentItem()) || isLens(event.getCursor()) || hotbarLens) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (isLens(event.getMainHandItem()) || isLens(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onScroll(PlayerItemHeldEvent event) {
        if (looking.containsKey(event.getPlayer().getUniqueId())) {
            // the spyglass stays in the hand while the time runs
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(this::isLens);
        looking.remove(event.getEntity().getUniqueId());
        lookingAt.remove(event.getEntity().getUniqueId());
        takeLens(event.getEntity());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // a look that a crash or a server stop cut short: the hand gets its item back
        Player player = event.getPlayer();
        if (player.getPersistentDataContainer().has(heldKey, PersistentDataType.BYTE_ARRAY)
                || hasLens(player)) {
            takeLens(player);
        }
    }

    private boolean hasLens(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isLens(item)) {
                return true;
            }
        }
        return false;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        lookingAt.remove(player.getUniqueId());
        if (looking.remove(player.getUniqueId()) != null) {
            takeLens(player);
        }
        exits.remove(player.getUniqueId());
        ArmorStand s = seats.remove(player.getUniqueId());
        if (s != null && s.isValid()) {
            s.remove();
        }
    }

    void clear() {
        for (UUID id : new ArrayList<>(looking.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                takeLens(player);
            }
        }
        looking.clear();
        lookingAt.clear();
        seats.values().forEach(s -> {
            if (s.isValid()) {
                s.remove();
            }
        });
        seats.clear();
        exits.clear();
        for (Prop p : props) {
            for (Interaction hit : p.hit()) {
                if (hit != null && hit.isValid()) {
                    hit.remove();
                }
            }
        }
    }
}
