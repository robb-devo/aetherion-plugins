package de.aetherion.fishing.isle;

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
 * Spawns and runs the Fishing Eldervale cast. Placements live in {@code isle-cast.yml}. Every NPC is a
 * person-shaped FancyNpcs body ({@link FancyBody}, {@code ae_lake_<role>}) in its own painted skin; no
 * villagers (without FancyNpcs nobody is placed). Bodies are packet NPCs placed again on every start;
 * the nameplates are NOT persistent — they come back whenever their chunk loads, so restarts and
 * reloads never stack duplicates. Right-click opens the NPC's board; walking past gets you a line.
 */
public final class LakeCast implements Listener {

    /** FancyNpcs name prefix of the cast's bodies: {@code ae_lake_<role id>}. */
    private static final String BODY_PREFIX = "ae_lake_";
    private static final int TURN_RANGE = 7;
    private static final double BARK_RANGE = 4.5d;
    private static final long BARK_COOLDOWN_MS = 5L * 60_000L;

    /** A standing NPC: its FancyNpcs body, the nameplate over it (null while its chunk is unloaded), Quests badge or not. */
    private record Spawned(String body, UUID hologram, boolean badge) {
    }

    private final FishIsle isle;
    private final NamespacedKey npcKey;
    private final NamespacedKey anchorKey;
    private final File file;
    private final Map<LakeRole, Location> placed = new EnumMap<>(LakeRole.class);
    private final Map<LakeRole, Spawned> live = new EnumMap<>(LakeRole.class);
    private final Map<String, Long> barked = new ConcurrentHashMap<>();
    private final Map<UUID, Long> clickCool = new ConcurrentHashMap<>();
    private final TalkDesk harbourDesk;
    private final Map<LakeRole, TalkDesk> desks = new EnumMap<>(LakeRole.class);
    /** The isle layout the saved spots belong to ({@code fish-waters-gates.layout}); a new one puts everyone on their preset. */
    private String layout = "";
    private boolean routed;
    private boolean warnedNoFancy;
    private BukkitTask task;

    LakeCast(FishIsle isle) {
        this.isle = isle;
        this.npcKey = new NamespacedKey(isle.plugin(), "lake_npc");
        this.anchorKey = new NamespacedKey(isle.plugin(), "lake_npc_anchor");
        this.file = new File(isle.plugin().getDataFolder(), "isle-cast.yml");
        this.harbourDesk = harbourDesk();
        load();
    }

    /**
     * Maren at the Harbourmaster's Hall: the lake's front desk in the talk bubble — the waters,
     * heat and streaks, shoal and bells, who's who; her angler card stays one chip away.
     */
    private TalkDesk harbourDesk() {
        LakeRole maren = LakeRole.HARBOURMASTER;
        return new TalkDesk(isle.plugin(), "fish_isle_harbourmaster", maren.display(), maren.color(), "fishmonger",
                () -> liveLocation(maren), () -> liveHologram(maren),
                player -> LakeLesson.t(player, "Back on the water, {player}? Every water here keeps its own fish.",
                        "Wieder am Wasser, {player}? Jedes Gewässer hier hat seine eigenen Fische."),
                List.of(
                        TalkDesk.Topic.of("The waters?", net.kyori.adventure.text.format.NamedTextColor.AQUA,
                                "Where do I fish?",
                                "Thirteen named waters: the cove, the reeds, the piers' water, the crag pools, the Deep and the Eye.",
                                "Each opens at a Fishing level, at its gate. Below that, nothing bites there for you.")
                                .de("Die Gewässer?", "Wo angle ich?",
                                        "Dreizehn benannte Gewässer: die Bucht, das Schilf, das Wasser an den Stegen, die Felsbecken, die Tiefe und das Auge.",
                                        "Jedes öffnet bei einem Fishing-Level, an seinem Tor. Vorher beißt dort nichts für dich."),
                        TalkDesk.Topic.of("Heat & streaks?", net.kyori.adventure.text.format.NamedTextColor.GOLD,
                                "What's this heat?",
                                "Clean catches warm the water: Warm, Hot, Boiling, Whirlpool.",
                                "Hotter water, rarer fish. One miss and it's cold again.")
                                .de("Hitze & Serien?", "Was ist diese Hitze?",
                                        "Saubere Fänge wärmen das Wasser: Warm, Heiß, Kochend, Strudel.",
                                        "Heißeres Wasser, seltenere Fische. Ein Fehler, und es ist wieder kalt."),
                        TalkDesk.Topic.of("Shoal & bells?", net.kyori.adventure.text.format.NamedTextColor.YELLOW,
                                "What are the bells for?",
                                "Water boiling with leaping fish? That's the shoal. Cast inside — it moves on.",
                                "Bells mean a Silver Run, or the Eldermaw. When it's the Eldermaw, everyone pulls.")
                                .de("Schwarm & Glocken?", "Wofür sind die Glocken?",
                                        "Kocht das Wasser vor springenden Fischen? Das ist der Schwarm. Wirf mitten hinein.",
                                        "Glocken heißen: ein Silver Run oder der Eldermaw. Beim Eldermaw ziehen alle mit."),
                        TalkDesk.Topic.of("Who's who?", net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE,
                                "Who else is here?",
                                "§eTilly§f turns fish into bait, §dOdile§f keeps the Log, §6Hesk§f at the Smoke House takes cod and trophies.",
                                "§3Old Finn§f watches the reeds from the west mole; §9Brannoc§f keeps the Long Pier's gate.")
                                .de("Wer ist wer?", "Wer ist noch hier?",
                                        "§eTilly§f macht Köder, §dOdile§f führt das Buch, §6Hesk§f in der Räucherei nimmt Kabeljau und Trophäen.",
                                        "§3Old Finn§f wacht vom Westdamm über das Schilf; §9Brannoc§f hütet das Tor zum Langen Steg.")
                ),
                "Isle book…", player -> isle.menus().openJournal(player),
                "Tight lines, love.")
                .german("Inselbuch…", "Petri Heil, Schatz.");
    }

    /** Where the NPC actually stands right now (its FancyNpcs body), else its placed spot. */
    private Location liveLocation(LakeRole role) {
        Spawned spawned = live.get(role);
        Location body = spawned == null ? null : FancyBody.location(spawned.body());
        return body != null ? body : location(role);
    }

    private Entity liveHologram(LakeRole role) {
        Spawned spawned = live.get(role);
        return spawned == null || spawned.hologram() == null ? null : Bukkit.getEntity(spawned.hologram());
    }

    void start() {
        settle();
        purgeStrays();
        ensureAll();
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 40L, 10L);
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        harbourDesk.shutdown();
        for (TalkDesk desk : desks.values()) {
            desk.shutdown();
        }
        for (LakeRole role : LakeRole.values()) {
            despawn(role);
        }
    }

    // ------------------------------------------------------------------ placement

    /**
     * The isle was rebuilt (2026-12-12: Skywater replaced the bought isle): when {@code fish-waters-gates.layout} differs
     * from the layout the saved spots belong to, every NPC goes to the preset of the new isle (the old spots stood on the
     * old isle). Someone with a preset and no spot yet (the Pier Warden, the Smoker) is placed there too.
     */
    private void settle() {
        String wanted = isle.plugin().getConfig().getString("fish-waters-gates.layout", "");
        boolean moved = !wanted.isBlank() && !wanted.equals(layout);
        if (moved) {
            for (LakeRole role : LakeRole.values()) {
                despawn(role);
            }
            placed.clear();
            layout = wanted;
        }
        int added = 0;
        for (LakeRole role : LakeRole.values()) {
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
            isle.plugin().getLogger().info("Fishing Isle cast: " + (moved ? "layout " + wanted + ", everyone on their preset"
                    : added + " new on their preset") + ".");
        }
    }

    public boolean isPlaced(LakeRole role) {
        return placed.containsKey(role);
    }

    public int placedCount() {
        return placed.size();
    }

    public Location location(LakeRole role) {
        Location at = placed.get(role);
        return at == null ? null : at.clone();
    }

    /** Configured preset spot for {@code role} (config {@code isle-cast.presets.<role>}). */
    public Location preset(LakeRole role) {
        return LakeWorld.location(isle.plugin().getConfig().getConfigurationSection("isle-cast.presets." + role.id()));
    }

    /** Placed spot, else preset — where the wayfinder points for this NPC. */
    public Location whereabouts(LakeRole role) {
        Location at = location(role);
        return at != null ? at : preset(role);
    }

    public String place(LakeRole role, Location at) {
        if (at == null || at.getWorld() == null) {
            return "§cNo location for " + role.display() + ".";
        }
        despawn(role);
        placed.put(role, at.clone());
        save();
        ensure(role);
        return "§a" + role.display() + " §7placed at §f" + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + "§7.";
    }

    public String placePreset(LakeRole role) {
        Location preset = preset(role);
        if (preset == null) {
            return "§cNo preset for " + role.display() + " (isle-cast.presets." + role.id() + ").";
        }
        return place(role, preset);
    }

    public String remove(LakeRole role) {
        despawn(role);
        boolean had = placed.remove(role) != null;
        save();
        return had ? "§e" + role.display() + " §7removed." : "§7" + role.display() + " was not placed.";
    }

    // ------------------------------------------------------------------ anchors

    public ItemStack anchor(LakeRole role) {
        ItemStack item = new ItemStack(role.icon());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(role.color() + role.display() + " §8(" + role.title() + ")");
            meta.setLore(List.of(
                    "§7DEV · Fishing Isle NPC anchor.",
                    "§7" + role.role(),
                    "",
                    "§eRight-click a block §7to place here.",
                    "§eSneak + right-click §7removes them.",
                    "§8Presets: DEV → Fishing Island → NPC Cast"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(anchorKey, PersistentDataType.STRING, role.id());
            item.setItemMeta(meta);
        }
        return item;
    }

    private LakeRole anchorRole(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return LakeRole.byId(item.getItemMeta().getPersistentDataContainer().get(anchorKey, PersistentDataType.STRING));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnchor(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        LakeRole role = anchorRole(player.getInventory().getItemInMainHand());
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

    private static String bodyName(LakeRole role) {
        return BODY_PREFIX + role.id();
    }

    private static LakeRole roleOfBody(String name) {
        if (name == null || !name.startsWith(BODY_PREFIX)) {
            return null;
        }
        return LakeRole.byId(name.substring(BODY_PREFIX.length()));
    }

    private void ensureAll() {
        for (LakeRole role : placed.keySet()) {
            ensure(role);
        }
    }

    private boolean alive(LakeRole role) {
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
    private void ensure(LakeRole role) {
        Location at = placed.get(role);
        if (at == null || at.getWorld() == null) {
            return;
        }
        if (!FancyBody.available()) {
            // no villager stand-ins: without FancyNpcs the cast is simply not placed
            // (start() runs before FancyNpcs may have enabled: warn from the tick on)
            if (!warnedNoFancy && task != null) {
                warnedNoFancy = true;
                isle.plugin().getLogger().warning("FancyNpcs missing: the Fishing Isle cast is not placed (no villager stand-ins).");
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
            boolean badge = QuestBadge.claim("fish_isle_" + role.id(), role.display(), role.color(), role.icon(),
                    () -> liveLocation(role));
            live.put(role, new Spawned(name, null, badge));
        }
        plate(role, at);
    }

    /** The nameplate over the body; non-persistent, so it comes back on chunk load. */
    private void plate(LakeRole role, Location at) {
        Spawned spawned = live.get(role);
        if (spawned == null || liveHologram(role) instanceof TextDisplay standing && standing.isValid()) {
            return;
        }
        if (!at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return;
        }
        TextDisplay hologram = at.getWorld().spawn(at.clone().add(0, 2.35, 0), TextDisplay.class, text -> {
            text.text(LakeText.legacy(role.color() + "§l" + role.display() + "\n§7" + role.title()
                    + "\n§e▸ §7" + role.role()));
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

    private void despawn(LakeRole role) {
        Spawned spawned = live.remove(role);
        if (spawned == null) {
            return;
        }
        QuestBadge.release("fish_isle_" + role.id());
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
        for (Map.Entry<LakeRole, Location> entry : placed.entrySet()) {
            Location at = entry.getValue();
            if (at.getWorld() != null && at.getWorld().equals(chunk.getWorld())
                    && (at.getBlockX() >> 4) == chunk.getX() && (at.getBlockZ() >> 4) == chunk.getZ()) {
                LakeRole role = entry.getKey();
                Bukkit.getScheduler().runTask(isle.plugin(), () -> ensure(role));
            }
        }
    }

    /** Clicks on the cast's bodies come here (once FancyNpcs is up; it may enable after Fishing). */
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

    private void handleClick(Player player, LakeRole role) {
        if (player == null || role == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long cool = clickCool.get(player.getUniqueId());
        if (cool != null && cool > now) {
            return;
        }
        clickCool.put(player.getUniqueId(), now + 400L);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.NEUTRAL, 0.7f, 1.1f);
        // First visit: Maren runs the isle lesson; the rest of the cast send you back to her.
        if (role == LakeRole.HARBOURMASTER && isle.lesson().onTeacher(player)) {
            return;
        }
        if (role != LakeRole.HARBOURMASTER && isle.lesson().deferring(player)) {
            say(player, role, LakeLesson.t(player,
                    "Maren's lesson first, love — the card under the compass shows the way. Then come see me.",
                    "Erst Marens Lektion — die Karte unter dem Kompass zeigt den Weg. Dann komm zu mir."));
            return;
        }
        // The strand's hand-ins (the Smoker's deliveries, Maren's last word) come before the desk.
        if (isle.strand().onClick(player, role)) {
            return;
        }
        // Maren talks first (bubble + chips); the isle's book sits behind "Isle book…".
        if (deskFor(role).click(player)) {
            return;
        }
        isle.menus().open(player, role);
    }

    /** Lesson click pre-check on Maren's bubble (see {@link TalkDesk#busy}). */
    boolean teacherBusy(Player player) {
        return harbourDesk.busy(player);
    }

    /** A scripted lesson beat in Maren's bubble. False when it can't open (classic chat, too far). */
    boolean teacherScript(Player player, List<String> lines, List<de.aetherion.core.api.TalkAccess.Reply> replies) {
        return harbourDesk.script(player, lines, replies);
    }


    /**
     * Every other NPC talks in the bubble too (Robb 2026-12-04: no chat dialog, never straight into a menu): one of their
     * own lines, then their board one chip away and goodbye.
     */
    private TalkDesk deskFor(LakeRole role) {
        if (role == LakeRole.HARBOURMASTER) {
            return harbourDesk;
        }
        return desks.computeIfAbsent(role, r -> new TalkDesk(isle.plugin(), "fish_isle_" + r.id(), r.display(), r.color(), "isle_hand",
                () -> liveLocation(r), () -> liveHologram(r),
                player -> r.barks(player).get(ThreadLocalRandom.current().nextInt(r.barks(player).size())),
                List.of(), "Board…", (player -> isle.menus().open(player, r)),
                "See you around.").german("Brett…", "Bis dann."));
    }

    /** A line from this NPC: in their bubble when the player stands near, else one chat line. */
    void say(Player player, LakeRole role, String line) {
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
        harbourDesk.tick();
        for (TalkDesk desk : desks.values()) {
            desk.tick();
        }
        if (Bukkit.getCurrentTick() % 100 < 10) {
            ensureAll();
        }
        // FancyNpcs turns the bodies to nearby players itself; here they only bark.
        Map<LakeRole, Location> standing = new EnumMap<>(LakeRole.class);
        for (LakeRole role : live.keySet()) {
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
            if (!LakeWorld.onIsle(player)) {
                continue;
            }
            for (Map.Entry<LakeRole, Location> entry : standing.entrySet()) {
                Location at = entry.getValue();
                if (!at.getWorld().equals(player.getWorld())) {
                    continue;
                }
                double distance = at.distance(player.getLocation());
                if (distance <= BARK_RANGE && !isle.casting(player)) {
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
            LakeRole role = LakeRole.byId(key);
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
