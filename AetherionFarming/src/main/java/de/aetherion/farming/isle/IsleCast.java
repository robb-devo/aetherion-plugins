package de.aetherion.farming.isle;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.npc.FancyBody;
import de.aetherion.core.npc.FancyNpcFacade;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Spawns and runs the Eldervale cast. Placements live in {@code isle-cast.yml}. Every NPC is a
 * person-shaped FancyNpcs body ({@link FancyBody}, {@code ae_farm_<role>}) in its own painted skin; no
 * villagers (without FancyNpcs nobody is placed). Bodies are packet NPCs placed again on every start;
 * the nameplates are NOT persistent — they come back whenever their chunk loads, so restarts and
 * reloads never stack duplicates. Right-click opens the NPC's board; walking past gets you a line.
 */
public final class IsleCast implements Listener {

    /** FancyNpcs name prefix of the cast's bodies: {@code ae_farm_<role id>}. */
    private static final String BODY_PREFIX = "ae_farm_";
    private static final int TURN_RANGE = 7;
    private static final double BARK_RANGE = 4.5d;
    private static final long BARK_COOLDOWN_MS = 5L * 60_000L;

    /** A standing NPC: its FancyNpcs body, the nameplate over it (null while its chunk is unloaded), Quests badge or not. */
    private record Spawned(String body, UUID hologram, boolean badge) {
    }

    private final FarmIsle isle;
    private final NamespacedKey npcKey;
    private final NamespacedKey anchorKey;
    private final File file;
    private final Map<IsleRole, Location> placed = new EnumMap<>(IsleRole.class);
    private final Map<IsleRole, Spawned> live = new EnumMap<>(IsleRole.class);
    private final Map<String, Long> barked = new ConcurrentHashMap<>();
    private final Map<UUID, Long> clickCool = new ConcurrentHashMap<>();
    private final TalkDesk wardenDesk;
    private final Map<IsleRole, TalkDesk> desks = new EnumMap<>(IsleRole.class);
    private boolean routed;
    private boolean warnedNoFancy;
    /** The isle layout the saved spots belong to ({@code isle-cast.layout}); a new one puts everyone on their preset. */
    private String layout = "";
    private BukkitTask task;

    IsleCast(FarmIsle isle) {
        this.isle = isle;
        this.npcKey = new NamespacedKey(isle.plugin(), "isle_npc");
        this.anchorKey = new NamespacedKey(isle.plugin(), "isle_npc_anchor");
        this.file = new File(isle.plugin().getDataFolder(), "isle-cast.yml");
        this.wardenDesk = wardenDesk();
        load();
    }

    /**
     * Elsie at the Harvest Hall: the isle's front desk in the talk bubble — what the isle is, the
     * shining crops, where to sell and eat, how to get home; her full board stays one chip away.
     */
    private TalkDesk wardenDesk() {
        IsleRole warden = IsleRole.WARDEN;
        return new TalkDesk(isle.plugin(), "farm_isle_warden", warden.display(), warden.color(), "isle_hand",
                () -> liveLocation(warden), () -> liveHologram(warden),
                player -> FieldLesson.t(player, "Back on the rows, {player}? Ask away — or go catch the shine.",
                        "Wieder auf den Feldern, {player}? Frag ruhig — oder schnapp dir den Glanz."),
                List.of(
                        TalkDesk.Topic.of("What is this place?", net.kyori.adventure.text.format.NamedTextColor.GREEN,
                                "What's on the isle?",
                                "Brightwater Steps: four terraces up the stream, each with its own crops. Farming 5, 12, 20 and 30 open them.",
                                "Every place names itself when you walk in. Find them all for 2,500 coins and a title. Arrow's on the nearest new one.")
                                .de("Was ist das hier?", "Was gibt's auf der Insel?",
                                        "Brightwater Steps: vier Terrassen den Bach hinauf, jede mit eigener Ernte. Farming 5, 12, 20 und 30 öffnen sie.",
                                        "Jeder Ort sagt dir seinen Namen, wenn du hineinläufst. Alle gefunden: 2.500 Coins und ein Titel. Der Pfeil zeigt aufs nächste neue.")
                                .then(this::pointAtUnknownPlot),
                        TalkDesk.Topic.of("Shining crops?", net.kyori.adventure.text.format.NamedTextColor.GOLD,
                                "Why do some crops shine?",
                                "While you harvest, a ripe crop near you shines gold. Harvest it before it fades: extra crop, extra EXP.",
                                "Catch three, ten, twenty without missing one — every step adds crop Fortune.")
                                .de("Glänzende Pflanzen?", "Warum glänzen manche Pflanzen?",
                                        "Beim Ernten glänzt eine reife Pflanze in deiner Nähe golden. Ernte sie, bevor es verblasst.",
                                        "Das gibt extra Ernte und extra EXP. Drei, zehn, zwanzig ohne Fehler: jede Stufe mehr Fortune."),
                        TalkDesk.Topic.of("Shops & pantry?", net.kyori.adventure.text.format.NamedTextColor.GOLD,
                                "Where do I sell and eat?",
                                "§6Hattie§f's orders pay better than the trader. §eBram§f bakes crops into farming food.",
                                "§bGus§f keeps your Crop Mastery ledger. That one pays forever.")
                                .de("Läden & Vorrat?", "Wo verkauf ich, wo ess ich?",
                                        "§6Hattie§fs Aufträge zahlen besser als der Händler. §eBram§f backt aus Ernte Farming-Essen.",
                                        "§bGus§f führt dein Buch der Ernte-Meisterschaft. Das zahlt für immer."),
                        TalkDesk.Topic.of("How do I leave?", net.kyori.adventure.text.format.NamedTextColor.AQUA,
                                "How do I get home?",
                                "§e/capital§f takes you back to town.",
                                "The fields will keep. They're patient. Unlike the crows.")
                                .de("Wie komm ich weg?", "Wie komm ich nach Hause?",
                                        "§e/capital§f bringt dich zurück in die Stadt.",
                                        "Die Felder laufen nicht weg. Die sind geduldig. Anders als die Krähen.")
                ),
                "Board…", player -> isle.menus().openWarden(player),
                "Mind the crows. They mind you.")
                .german("Brett…", "Pass auf die Krähen auf. Die passen auf dich auf.");
    }

    private void pointAtUnknownPlot(Player player) {
        IslePlots.Plot next = isle.menus().nearestUnknown(player, isle.profiles().of(player));
        if (next != null) {
            isle.compass().guide(player, "an undiscovered area", next.center(player.getWorld()));
        }
    }

    /** Where the NPC actually stands right now (its FancyNpcs body), else its placed spot. */
    private Location liveLocation(IsleRole role) {
        Spawned spawned = live.get(role);
        Location body = spawned == null ? null : FancyBody.location(spawned.body());
        return body != null ? body : location(role);
    }

    private Entity liveHologram(IsleRole role) {
        Spawned spawned = live.get(role);
        return spawned == null || spawned.hologram() == null ? null : Bukkit.getEntity(spawned.hologram());
    }

    void start() {
        purgeStrays();
        settle();
        ensureAll();
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 40L, 10L);
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        wardenDesk.shutdown();
        for (TalkDesk desk : desks.values()) {
            desk.shutdown();
        }
        for (IsleRole role : IsleRole.values()) {
            despawn(role);
        }
    }

    // ------------------------------------------------------------------ placement

    /**
     * The isle was rebuilt (2026-12-12: Brightwater Steps replaced Eldervale): when {@code isle-cast.layout} differs
     * from the layout the saved spots belong to, every NPC goes to the preset of the new isle (the old spots stood on
     * the old isle). Someone with a preset and no spot yet (the miller, the cellar keeper) is placed there too.
     */
    private void settle() {
        String wanted = isle.plugin().getConfig().getString("isle-cast.layout", "");
        boolean moved = !wanted.isBlank() && !wanted.equals(layout);
        if (moved) {
            placed.clear();
            layout = wanted;
        }
        int added = 0;
        for (IsleRole role : IsleRole.values()) {
            if (!placed.containsKey(role)) {
                Location preset = preset(role);
                if (preset != null) {
                    placed.put(role, preset);
                    added++;
                }
            }
        }
        if (moved || added > 0) {
            save();
            isle.plugin().getLogger().info("Farming Isle cast: " + (moved ? "layout " + wanted + ", everyone on their preset"
                    : added + " new on their preset") + ".");
        }
    }

    public boolean isPlaced(IsleRole role) {
        return placed.containsKey(role);
    }

    public int placedCount() {
        return placed.size();
    }

    public Location location(IsleRole role) {
        Location at = placed.get(role);
        return at == null ? null : at.clone();
    }

    /** Configured preset spot for {@code role} (config {@code isle-cast.presets.<role>}). */
    public Location preset(IsleRole role) {
        ConfigurationSection section = isle.plugin().getConfig().getConfigurationSection("isle-cast.presets." + role.id());
        if (section == null) {
            return null;
        }
        World world = Bukkit.getWorld(section.getString("world", "world"));
        if (world == null) {
            return null;
        }
        return new Location(world, section.getDouble("x"), section.getDouble("y"), section.getDouble("z"),
                (float) section.getDouble("yaw", 0.0d), 0.0f);
    }

    /** Placed spot, else preset — where the wayfinder should point for this NPC. */
    public Location whereabouts(IsleRole role) {
        Location at = location(role);
        return at != null ? at : preset(role);
    }

    public String place(IsleRole role, Location at) {
        if (at == null || at.getWorld() == null) {
            return "§cNo location for " + role.display() + ".";
        }
        despawn(role);
        placed.put(role, at.clone());
        save();
        ensure(role);
        return "§a" + role.display() + " §7placed at §f" + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + "§7.";
    }

    public String placePreset(IsleRole role) {
        Location preset = preset(role);
        if (preset == null) {
            return "§cNo preset for " + role.display() + " (isle-cast.presets." + role.id() + ").";
        }
        return place(role, preset);
    }

    public String remove(IsleRole role) {
        despawn(role);
        boolean had = placed.remove(role) != null;
        save();
        return had ? "§e" + role.display() + " §7removed." : "§7" + role.display() + " was not placed.";
    }

    // ------------------------------------------------------------------ anchors

    public ItemStack anchor(IsleRole role) {
        ItemStack item = new ItemStack(role.icon());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(role.color() + role.display() + " §8(" + role.title() + ")");
            meta.setLore(List.of(
                    "§7DEV · Farming Isle NPC anchor.",
                    "§7" + role.role(),
                    "",
                    "§eRight-click a block §7to place here.",
                    "§eSneak + right-click §7removes them.",
                    "§8Presets: DEV → Farming Island → NPCs"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(anchorKey, PersistentDataType.STRING, role.id());
            item.setItemMeta(meta);
        }
        return item;
    }

    private IsleRole anchorRole(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return IsleRole.byId(item.getItemMeta().getPersistentDataContainer().get(anchorKey, PersistentDataType.STRING));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnchor(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        IsleRole role = anchorRole(player.getInventory().getItemInMainHand());
        if (role == null || event.getClickedBlock() == null) {
            return;
        }
        event.setCancelled(true);
        if (!player.hasPermission("aetherion.dev") && !player.isOp()) {
            return;
        }
        if (player.isSneaking()) {
            player.sendMessage(remove(role));
            return;
        }
        Block clicked = event.getClickedBlock();
        Location at = clicked.getRelative(BlockFace.UP).getLocation().add(0.5, 0.0, 0.5);
        at.setYaw(player.getLocation().getYaw() + 180.0f);
        player.sendMessage(place(role, at));
        player.playSound(at, Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 1.1f);
    }

    // ------------------------------------------------------------------ bodies

    private static String bodyName(IsleRole role) {
        return BODY_PREFIX + role.id();
    }

    private static IsleRole roleOfBody(String name) {
        if (name == null || !name.startsWith(BODY_PREFIX)) {
            return null;
        }
        return IsleRole.byId(name.substring(BODY_PREFIX.length()));
    }

    private void ensureAll() {
        for (IsleRole role : placed.keySet()) {
            ensure(role);
        }
    }

    private boolean alive(IsleRole role) {
        Spawned spawned = live.get(role);
        if (spawned == null) {
            return false;
        }
        if (FancyBody.exists(spawned.body())) {
            return true;
        }
        // FancyBody queues the body while FancyNpcs is still loading its NPCs: that counts as standing
        try {
            Object manager = FancyNpcFacade.manager();
            return manager == null || !FancyNpcFacade.isManagerLoaded(manager);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Puts the NPC's body up wherever its spot is known (a packet NPC needs no loaded chunk) and its nameplate
     * once the chunk is loaded.
     */
    private void ensure(IsleRole role) {
        Location at = placed.get(role);
        if (at == null || at.getWorld() == null) {
            return;
        }
        if (!FancyBody.available()) {
            // no villager stand-ins: without FancyNpcs the cast is simply not placed
            // (start() runs before FancyNpcs may have enabled: warn from the tick on)
            if (!warnedNoFancy && task != null) {
                warnedNoFancy = true;
                isle.plugin().getLogger().warning("FancyNpcs missing: the Farming Isle cast is not placed (no villager stand-ins).");
            }
            return;
        }
        routeClicks();
        if (!alive(role)) {
            despawn(role);
            String name = bodyName(role);
            FancyBody.Spec spec = new FancyBody.Spec(isle.plugin(), name, at)
                    .skin(role.castId(), role.slim())
                    .hand(new ItemStack(role.icon()))
                    .turnToPlayer(true, TURN_RANGE)
                    .visibility(48);
            if (!FancyBody.spawn(spec)) {
                return;
            }
            // Quests draws the badge every NPC wears (capsule, icon, name) right over the head: the hologram stays empty.
            boolean badge = QuestBadge.claim("farm_isle_" + role.id(), role.display(), role.color(), role.icon(),
                    () -> liveLocation(role));
            live.put(role, new Spawned(name, null, badge));
        }
        plate(role, at);
    }

    /** The nameplate over the body; non-persistent, so it comes back on chunk load. */
    private void plate(IsleRole role, Location at) {
        Spawned spawned = live.get(role);
        if (spawned == null || liveHologram(role) instanceof TextDisplay standing && standing.isValid()) {
            return;
        }
        if (!at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return;
        }
        TextDisplay hologram = at.getWorld().spawn(at.clone().add(0, 2.35, 0), TextDisplay.class, text -> {
            text.text(IsleText.legacy(role.color() + "§l" + role.display() + "\n§7" + role.title()
                    + (role.flavorOnly() ? "" : "\n§e▸ §7" + role.role())));
            text.setBillboard(Display.Billboard.CENTER);
            text.setAlignment(TextDisplay.TextAlignment.CENTER);
            text.setShadowed(true);
            text.setSeeThrough(false);
            text.setDefaultBackground(false);
            text.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            text.setViewRange(0.35f);
            text.setPersistent(false);
            text.getPersistentDataContainer().set(npcKey, PersistentDataType.STRING, role.id());
        });
        if (spawned.badge()) {
            hologram.text(Component.empty());
        }
        live.put(role, new Spawned(spawned.body(), hologram.getUniqueId(), spawned.badge()));
    }

    private void despawn(IsleRole role) {
        Spawned spawned = live.remove(role);
        if (spawned == null) {
            return;
        }
        QuestBadge.release("farm_isle_" + role.id());
        if (spawned.hologram() != null) {
            Entity hologram = Bukkit.getEntity(spawned.hologram());
            if (hologram != null) {
                hologram.remove();
            }
        }
        FancyBody.remove(spawned.body());
    }

    /** Leftover tagged entities (nameplates; villager bodies of older builds) and leftover FancyNpcs bodies. */
    private void purgeStrays() {
        FancyBody.removeAll(BODY_PREFIX);
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(npcKey, PersistentDataType.STRING)) {
                    entity.remove();
                }
            }
        }
        live.clear();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        for (Map.Entry<IsleRole, Location> entry : placed.entrySet()) {
            Location at = entry.getValue();
            if (at.getWorld() != null && at.getWorld().equals(chunk.getWorld())
                    && (at.getBlockX() >> 4) == chunk.getX() && (at.getBlockZ() >> 4) == chunk.getZ()) {
                IsleRole role = entry.getKey();
                Bukkit.getScheduler().runTask(isle.plugin(), () -> ensure(role));
            }
        }
    }

    /** Clicks on the cast's bodies come here (once FancyNpcs is up; it may enable after Farming). */
    private void routeClicks() {
        if (routed || !FancyBody.available()) {
            return;
        }
        FancyBody.onClick(isle.plugin(), BODY_PREFIX, (player, name, left) -> {
            // right-click talks, as before; a punch does nothing
            if (!left) {
                handleClick(player, roleOfBody(name));
            }
        });
        routed = true;
    }

    private void handleClick(Player player, IsleRole role) {
        if (player == null || role == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long cool = clickCool.get(player.getUniqueId());
        if (cool != null && cool > now) {
            return;
        }
        clickCool.put(player.getUniqueId(), now + 400L);
        talk(player, role);
    }

    private void talk(Player player, IsleRole role) {
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.NEUTRAL, 0.7f, 1.1f);
        if (role.flavorOnly()) {
            if (!deskFor(role).click(player)) {
                List<String> barks = role.barks(player);
                say(player, role, barks.get(ThreadLocalRandom.current().nextInt(barks.size())));
            }
            return;
        }
        // First visit: Elsie runs the isle lesson; the rest of the cast send you back to her.
        if (role == IsleRole.WARDEN && isle.lesson().onTeacher(player)) {
            return;
        }
        if (role != IsleRole.WARDEN && isle.lesson().deferring(player)) {
            say(player, role, FieldLesson.t(player,
                    "Elsie's lesson first — the bar up top shows the way. Then come see me.",
                    "Erst Elsies Lektion — die Leiste oben zeigt den Weg. Dann komm zu mir."));
            return;
        }
        // the strand's hand-ins on the isle (Bram's wheat, Gus's Prize Crop): handed in or asked for first
        if (isle.deliveries().onClick(player, role)) {
            return;
        }
        // The Warden talks first (bubble + chips); her board sits behind "Board…".
        if (deskFor(role).click(player)) {
            return;
        }
        isle.menus().open(player, role);
    }

    /** Lesson click pre-check on Elsie's bubble (see {@link TalkDesk#busy}). */
    boolean teacherBusy(Player player) {
        return wardenDesk.busy(player);
    }

    /** A scripted lesson beat in Elsie's bubble. False when it can't open (classic chat, too far). */
    boolean teacherScript(Player player, List<String> lines, List<de.aetherion.core.api.TalkAccess.Reply> replies) {
        return wardenDesk.script(player, lines, replies);
    }


    /**
     * Every other NPC talks in the bubble too (Robb 2026-12-04: no chat dialog, never straight into a menu): one of their
     * own lines, then their board one chip away and goodbye.
     */
    private TalkDesk deskFor(IsleRole role) {
        if (role == IsleRole.WARDEN) {
            return wardenDesk;
        }
        return desks.computeIfAbsent(role, r -> new TalkDesk(isle.plugin(), "farm_isle_" + r.id(), r.display(), r.color(), "isle_hand",
                () -> liveLocation(r), () -> liveHologram(r),
                player -> r.barks(player).get(ThreadLocalRandom.current().nextInt(r.barks(player).size())),
                List.of(), (r.flavorOnly() ? null : "Board…"), (r.flavorOnly() ? null : player -> isle.menus().open(player, r)),
                "See you around.").german("Brett…", "Bis dann."));
    }

    /** A line from this NPC: in their bubble when the player stands near, else one chat line. */
    void say(Player player, IsleRole role, String line) {
        if (player == null) {
            return;
        }
        Location at = liveLocation(role);
        boolean near = at != null && at.getWorld() != null && at.getWorld().equals(player.getWorld())
                && at.distanceSquared(player.getLocation()) < 8.0d * 8.0d;
        if (near && deskFor(role).sayLine(player, line)) {
            return;
        }
        Spoken.line(player, role.color() + role.shortName() + " §8» §f" + line);
    }

    private void tick() {
        wardenDesk.tick();
        for (TalkDesk desk : desks.values()) {
            desk.tick();
        }
        if (Bukkit.getCurrentTick() % 100 < 10) {
            ensureAll();
        }
        // FancyNpcs turns the bodies to nearby players itself; here they only bark.
        Map<IsleRole, Location> standing = new EnumMap<>(IsleRole.class);
        for (IsleRole role : live.keySet()) {
            Location at = liveLocation(role);
            if (at != null && at.getWorld() != null) {
                standing.put(role, at);
            }
        }
        if (standing.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!IsleWorld.onIsle(isle.plugin(), player)) {
                continue;
            }
            for (Map.Entry<IsleRole, Location> entry : standing.entrySet()) {
                Location at = entry.getValue();
                if (!at.getWorld().equals(player.getWorld())) {
                    continue;
                }
                double distance = at.distance(player.getLocation());
                if (distance <= BARK_RANGE) {
                    String key = player.getUniqueId() + ":" + entry.getKey().id();
                    Long last = barked.get(key);
                    if (last == null || now - last > BARK_COOLDOWN_MS) {
                        barked.put(key, now);
                        List<String> barks = entry.getKey().barks(player);
                        if (!isle.lesson().deferring(player)) {
                            // a bubble over their head, never chat
                            deskFor(entry.getKey()).bark(player, barks.get(ThreadLocalRandom.current().nextInt(barks.size())));
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ persistence

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        layout = config.getString("layout", "");
        ConfigurationSection roles = config.getConfigurationSection("roles");
        if (roles == null) {
            return;
        }
        for (String key : roles.getKeys(false)) {
            IsleRole role = IsleRole.byId(key);
            ConfigurationSection section = roles.getConfigurationSection(key);
            if (role == null || section == null) {
                continue;
            }
            World world = Bukkit.getWorld(section.getString("world", "world"));
            if (world == null) {
                continue;
            }
            placed.put(role, new Location(world, section.getDouble("x"), section.getDouble("y"), section.getDouble("z"),
                    (float) section.getDouble("yaw", 0.0d), 0.0f));
        }
    }

    private void save() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("layout", layout);
        placed.forEach((role, at) -> {
            String path = "roles." + role.id();
            config.set(path + ".world", at.getWorld() == null ? "world" : at.getWorld().getName());
            config.set(path + ".x", at.getX());
            config.set(path + ".y", at.getY());
            config.set(path + ".z", at.getZ());
            config.set(path + ".yaw", at.getYaw());
        });
        try {
            if (!isle.plugin().getDataFolder().exists()) {
                isle.plugin().getDataFolder().mkdirs();
            }
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException exception) {
            isle.plugin().getLogger().warning("Could not save isle-cast.yml: " + exception.getMessage());
        }
    }
}
