package de.aetherion.items.world;

import de.aetherion.core.AetherEntities;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BossSpawnAccess;
import de.aetherion.core.api.HudTop;
import de.aetherion.items.core.ItemKeys;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Borderlands combat rite: rare spirit vials from hostiles → light-gray powder altar → T1 boss.
 */
public final class BorderlandsRiteService implements Listener {

    public static final String QUEST_ID = "border_rites";
    /** T1 rite vials — surface tiers only. Crypt has its own T2 vials. */
    public static final double DROP_CHANCE_T1 = 0.05;
    public static final double DROP_CHANCE_T2 = 0.10;
    public static final double DROP_CHANCE_T3 = 0.15;
    public static final double DROP_CHANCE_CRYPT = 0.10;
    /** @deprecated use tier chances */
    public static final double DROP_CHANCE = DROP_CHANCE_T1;
    public static final int RITUAL_SECONDS = 10;

    /** Standing coords reported by player; powder is under / at this spot. */
    public static final double ALTAR_X = 228.5;
    public static final double ALTAR_Y = 67.0;
    public static final double ALTAR_Z = 98.5;
    public static final String ALTAR_WORLD = "world";
    public static final double ALTAR_REACH = 3.5;
    public static final double RITE_NPC_SAFE_RADIUS = 20.0;
    /** Clear / no-spawn bubble around an active rite boss. */
    public static final double BOSS_CLEAR_RADIUS = 18.0;

    /** Rite / tutorial vial pool — only these four land bosses. */
    public static final List<SpiritBoss> T1 = List.of(
            new SpiritBoss("hollow_lurker", "Hollow Lurker", Color.fromRGB(90, 40, 50)),
            new SpiritBoss("mcnugget", "McNugget", Color.fromRGB(180, 90, 40)),
            new SpiritBoss("bridge_troll", "Bridge Troll", Color.fromRGB(70, 90, 60)),
            new SpiritBoss("skuldugery", "Skuldugery", Color.fromRGB(120, 50, 40))
    );

    /** Colosseum / Crypt T2 pool — starts with Pathwarden. */
    public static final List<SpiritBoss> T2 = List.of(
            new SpiritBoss("pathwarden", "Pathwarden", Color.fromRGB(160, 40, 40))
    );

    /** Alias — Pathwarden / Squidward / others are never in this pool. */
    public static final List<SpiritBoss> RITE_POOL = T1;

    private final JavaPlugin plugin;
    private final MobZoneService mobZones;
    private final Map<UUID, Long> ritualBusyUntil = new ConcurrentHashMap<>();
    /** Active boss arenas: no T1–T3 spawn / walk-in while the boss lives. */
    private final List<BossBubble> activeBossBubbles = new CopyOnWriteArrayList<>();
    private volatile double riteNpcX = 251.5;
    private volatile double riteNpcY = 65.0;
    private volatile double riteNpcZ = 173.5;
    private volatile String riteNpcWorld = ALTAR_WORLD;

    private static volatile BorderlandsRiteService instance;

    /**
     * Caller → the boss entity their rite raised (V13, strand design B3). BossInstance keeps no caller, so the
     * rite remembers it here; a dead or vanished boss drops out on the next look.
     */
    private static final Map<UUID, UUID> CALLER_BOSS = new ConcurrentHashMap<>();

    /** True while the boss this player called at the altar still stands (it heals while they're away). */
    public static boolean callerBossAlive(UUID caller) {
        if (caller == null) {
            return false;
        }
        UUID bossId = CALLER_BOSS.get(caller);
        if (bossId == null) {
            return false;
        }
        Entity boss = Bukkit.getEntity(bossId);
        if (boss == null || boss.isDead() || !boss.isValid()) {
            CALLER_BOSS.remove(caller, bossId);
            return false;
        }
        return true;
    }

    /** Vials owed to callers who were offline when their abandoned boss left (handed over when they join). */
    private static final Map<UUID, List<ItemStack>> OWED = new ConcurrentHashMap<>();

    /**
     * An abandoned boss left (BossEngine: nobody within 48 blocks and no damage for three minutes): the caller gets
     * the vial back. {@code bodyId} is the boss's entity, {@code templateId} its kind; the Colosseum's Pathwarden
     * goes back to whoever called it last.
     */
    public static void bossLeft(UUID bodyId, String templateId) {
        if (templateId == null) {
            return;
        }
        UUID caller = null;
        ItemStack vial;
        if (isCryptBoss(templateId)) {
            caller = ColosseumEscortService.lastCaller();
            vial = createCryptSpirit(templateId);
        } else {
            for (Map.Entry<UUID, UUID> entry : CALLER_BOSS.entrySet()) {
                if (entry.getValue().equals(bodyId)) {
                    caller = entry.getKey();
                    CALLER_BOSS.remove(entry.getKey(), bodyId);
                    break;
                }
            }
            vial = createSpirit(templateId);
        }
        if (caller == null || vial == null) {
            return;
        }
        Player player = Bukkit.getPlayer(caller);
        if (player == null) {
            OWED.computeIfAbsent(caller, id -> new CopyOnWriteArrayList<>()).add(vial);
            return;
        }
        handBack(player, vial);
    }

    private static void handBack(Player player, ItemStack vial) {
        de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(vial).values());
        Component title = Component.text(t(player, "Your boss left", "Dein Boss ist gegangen"), NamedTextColor.GOLD);
        Component row = Component.text(t(player, "Nobody fought it. The vial is back in your bag.",
                "Niemand hat gekämpft. Die Phiole liegt wieder in deiner Tasche."), NamedTextColor.GRAY);
        if (!de.aetherion.core.api.HudNotes.show(player, BarChrome.Icon.SIGIL, title, NamedTextColor.GOLD, List.of(row), 160)) {
            ActionBarLane.show(player, title.append(Component.text(" · ", NamedTextColor.DARK_GRAY)).append(row), 100, 5);
        }
    }

    @EventHandler
    public void onJoinOwed(org.bukkit.event.player.PlayerJoinEvent event) {
        List<ItemStack> owed = OWED.remove(event.getPlayer().getUniqueId());
        if (owed == null) {
            return;
        }
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                owed.forEach(vial -> handBack(player, vial));
            }
        }, 100L);
    }

    public BorderlandsRiteService(JavaPlugin plugin, MobZoneService mobZones) {
        this.plugin = plugin;
        this.mobZones = mobZones;
        instance = this;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        // The altar's mark is our own light pillar: no beacon, no particle column, no glowing outline.
        plugin.getServer().getScheduler().runTaskLater(plugin, this::cleanupAltarBeaconBlocks, 40L);
        plugin.getServer().getScheduler().runTaskLater(plugin, this::scrubOrphanAltarOutlines, 60L);
        plugin.getServer().getScheduler().runTask(plugin, BorderlandsRiteService::purgeOutlineTeams);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickAltarBeams, 40L, 20L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::refreshRiteNpcCenter, 80L, 1200L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickBossBubbles, 40L, 40L);
        refreshRiteNpcCenter();
    }

    public static boolean isMobSafeZone(Location location) {
        BorderlandsRiteService service = instance;
        if (service == null || location == null || location.getWorld() == null) {
            return false;
        }
        return service.inMobSafeZone(location) || service.inActiveBossBubble(location)
                || BorderlandsGround.inCinderCamp(location);
    }

    /** The Rite Warden's ring as {x, z, radius} when this spot lies in it, else null. */
    public static double[] riteRing(Location location) {
        BorderlandsRiteService service = instance;
        if (service == null || location == null || !service.inMobSafeZone(location)) {
            return null;
        }
        return new double[]{service.riteNpcX, service.riteNpcZ, RITE_NPC_SAFE_RADIUS};
    }

    /** True while a boss fight holds this spot (its arena is cleared, not walked out of). */
    public static boolean inBossBubble(Location location) {
        BorderlandsRiteService service = instance;
        return service != null && location != null && location.getWorld() != null
                && service.inActiveBossBubble(location);
    }

    private boolean inMobSafeZone(Location location) {
        if (location.getWorld() == null) {
            return false;
        }
        if (!location.getWorld().getName().equalsIgnoreCase(riteNpcWorld)) {
            return false;
        }
        double dx = location.getX() - riteNpcX;
        double dy = location.getY() - riteNpcY;
        double dz = location.getZ() - riteNpcZ;
        return dx * dx + dy * dy + dz * dz <= RITE_NPC_SAFE_RADIUS * RITE_NPC_SAFE_RADIUS;
    }

    private boolean inActiveBossBubble(Location location) {
        if (location.getWorld() == null || activeBossBubbles.isEmpty()) {
            return false;
        }
        double r2 = BOSS_CLEAR_RADIUS * BOSS_CLEAR_RADIUS;
        for (BossBubble bubble : activeBossBubbles) {
            Location at = bubble.center;
            if (at.getWorld() == null || !at.getWorld().equals(location.getWorld())) {
                continue;
            }
            if (location.distanceSquared(at) <= r2) {
                return true;
            }
        }
        return false;
    }

    private void tickBossBubbles() {
        if (activeBossBubbles.isEmpty()) {
            return;
        }
        for (BossBubble bubble : activeBossBubbles) {
            Location at = bubble.center;
            if (at.getWorld() == null) {
                activeBossBubbles.remove(bubble);
                continue;
            }
            Entity boss = bubble.bossId == null ? null : Bukkit.getEntity(bubble.bossId);
            if (boss == null || !boss.isValid() || boss.isDead()) {
                // Boss may not be chunk-loaded — give a grace window, then drop.
                if (System.currentTimeMillis() > bubble.keepUntilMs) {
                    activeBossBubbles.remove(bubble);
                }
                continue;
            }
            bubble.keepUntilMs = System.currentTimeMillis() + 15_000L;
            // Sweep T1–T3 that wander back in.
            clearTrashMobs(at, BOSS_CLEAR_RADIUS);
        }
    }

    private void refreshRiteNpcCenter() {
        try {
            org.bukkit.plugin.Plugin quests = Bukkit.getPluginManager().getPlugin("AetherionQuests");
            if (quests == null || !quests.isEnabled()) {
                return;
            }
            java.io.File file = new java.io.File(quests.getDataFolder(), "npcs.yml");
            if (!file.exists()) {
                return;
            }
            org.bukkit.configuration.file.YamlConfiguration yaml =
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
            org.bukkit.configuration.ConfigurationSection section =
                    yaml.getConfigurationSection("npcs.rite_keeper");
            if (section == null) {
                return;
            }
            riteNpcWorld = section.getString("world", ALTAR_WORLD);
            riteNpcX = section.getDouble("x", riteNpcX);
            riteNpcY = section.getDouble("y", riteNpcY);
            riteNpcZ = section.getDouble("z", riteNpcZ);
        } catch (Throwable ignored) {
        }
    }


    /**
     * Remove leftover buried beacon/iron/magenta glass from earlier iterations.
     * Altar surface stays light-gray concrete powder (world build untouched after this).
     */
    private void cleanupAltarBeaconBlocks() {
        World world = Bukkit.getWorld(ALTAR_WORLD);
        if (world == null) {
            return;
        }
        int x = (int) Math.floor(ALTAR_X);
        int y = (int) Math.floor(ALTAR_Y);
        int z = (int) Math.floor(ALTAR_Z);

        Block surface = world.getBlockAt(x, y, z);
        if (surface.getType() == Material.BEACON
                || surface.getType().name().contains("GLASS")
                || surface.getType() == Material.AIR) {
            surface.setType(Material.LIGHT_GRAY_CONCRETE_POWDER, false);
        }

        Block under = world.getBlockAt(x, y - 1, z);
        if (under.getType() == Material.BEACON) {
            under.setType(Material.STONE, false);
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block base = world.getBlockAt(x + dx, y - 2, z + dz);
                if (base.getType() == Material.IRON_BLOCK) {
                    base.setType(Material.STONE, false);
                }
            }
        }
    }

    /** The altar's mark from afar: our own column of light (Core {@code LightPillar}), never a particle. */
    private de.aetherion.core.api.LightPillar altarPillar;
    private static final double PILLAR_SEEN = 48.0;
    private static final double PILLAR_WIDTH = 1.8;
    private static final double PILLAR_HEIGHT = 24.0;

    /**
     * Once a second: whoever is within 48 blocks of the altar sees its column of light; while a rite runs it is
     * gone (the rite draws its own world there). Only on a server whose Borderlands zone covers the altar.
     */
    private void tickAltarBeams() {
        World world = Bukkit.getWorld(ALTAR_WORLD);
        if (world == null || mobZones == null || !mobZones.borderlandsCovers(ALTAR_WORLD, ALTAR_X, ALTAR_Z)) {
            dropAltarPillar();
            return;
        }
        if (altarPillar != null && !altarPillar.alive()) {
            altarPillar = null;
        }
        Location base = new Location(world, ALTAR_X, ALTAR_Y + 1.05, ALTAR_Z);
        boolean rite = ritualActiveNearAltar();
        for (Player player : world.getPlayers()) {
            boolean sees = !rite && player.getLocation().distanceSquared(base) <= PILLAR_SEEN * PILLAR_SEEN;
            if (sees) {
                if (altarPillar == null) {
                    altarPillar = de.aetherion.core.api.LightPillar.at(plugin, base, PILLAR_WIDTH, PILLAR_HEIGHT);
                    if (altarPillar == null) {
                        return;         // the altar's chunk is not loaded: nobody is near enough to miss it
                    }
                }
                altarPillar.show(player);
            } else if (altarPillar != null) {
                altarPillar.hide(player);
            }
        }
        if (altarPillar != null) {
            altarPillar.tick();
            if (altarPillar.unseen()) {
                dropAltarPillar();
            }
        }
    }

    private void dropAltarPillar() {
        if (altarPillar != null) {
            altarPillar.remove();
            altarPillar = null;
        }
    }


    private static final String OUTLINE_TAG = "aetherion_altar_outline";
    private static final String OUTLINE_TEAM_PREFIX = "ae_altar_";

    /** One-shot: kill leftover outline entities / scoreboard teams from older builds. */
    private void scrubOrphanAltarOutlines() {
        World world = Bukkit.getWorld(ALTAR_WORLD);
        if (world != null) {
            for (Entity entity : world.getEntities()) {
                if (entity.getScoreboardTags().contains(OUTLINE_TAG)) {
                    entity.remove();
                }
            }
        }
        purgeOutlineTeams();
    }

    /**
     * Paper stores entity members as {@code $uuid}. Plain-UUID remove/hasEntry
     * never matched, so altar color cycling left hundreds of thousands of
     * stale members in {@code scoreboard.dat} and join packets blew past the limit.
     */
    public static void purgeOutlineTeams() {
        if (Bukkit.getScoreboardManager() == null) {
            return;
        }
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team team : board.getTeams()) {
            if (!team.getName().startsWith(OUTLINE_TEAM_PREFIX)) {
                continue;
            }
            for (String entry : List.copyOf(team.getEntries())) {
                team.removeEntry(entry);
            }
            try {
                team.unregister();
            } catch (Throwable ignored) {
            }
        }
    }

    private boolean ritualActiveNearAltar() {
        long now = System.currentTimeMillis();
        for (Long until : ritualBusyUntil.values()) {
            if (until != null && until > now) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onNaturalNearRiteNpc(CreatureSpawnEvent event) {
        if (!(event.getEntity() instanceof Monster) && !(event.getEntity() instanceof org.bukkit.entity.Animals)) {
            return;
        }
        // Never block BossEngine / system bosses (McNugget is a CHICKEN).
        if (de.aetherion.core.AetherEntities.isBoss(event.getEntity())
                || de.aetherion.core.AetherEntities.isSystemOwned(event.getEntity())) {
            return;
        }
        CreatureSpawnEvent.SpawnReason reason = event.getSpawnReason();
        if (reason != CreatureSpawnEvent.SpawnReason.NATURAL
                && reason != CreatureSpawnEvent.SpawnReason.DEFAULT
                && reason != CreatureSpawnEvent.SpawnReason.CUSTOM) {
            return;
        }
        // CUSTOM boss spawns are tagged a tick later — allow CUSTOM at the altar always.
        if (reason == CreatureSpawnEvent.SpawnReason.CUSTOM && isAltarNearby(event.getLocation())) {
            return;
        }
        if (isMobSafeZone(event.getLocation())) {
            event.setCancelled(true);
        }
    }

    private boolean isAltarNearby(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        if (!at.getWorld().getName().equalsIgnoreCase(ALTAR_WORLD)) {
            return false;
        }
        double dx = at.getX() - ALTAR_X;
        double dy = at.getY() - ALTAR_Y;
        double dz = at.getZ() - ALTAR_Z;
        return dx * dx + dy * dy + dz * dz <= 64.0; // 8m
    }

    // Vials no longer drop by luck: the Rite Warden's spirit catcher fills with every kill (SpiritCatcher).

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrinkSpirit(PlayerItemConsumeEvent event) {
        ItemStack item = event.getItem();
        if (!isSpirit(item) && !isCryptSpirit(item)) {
            return;
        }
        event.setCancelled(true);
        say(event.getPlayer(), "This vial is for the altar, not for drinking.",
                "Die Phiole gehört an den Altar, nicht in den Mund.", NamedTextColor.RED);
    }

    /** Block the drink wind-up in open air; altar / Colosseum pad clicks stay usable. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTryDrinkSpirit(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR) {
            return;
        }
        ItemStack hand = event.getPlayer().getInventory().getItemInMainHand();
        if (!isSpirit(hand) && !isCryptSpirit(hand)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAltarUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        Material type = block.getType();
        if (type != Material.LIGHT_GRAY_CONCRETE_POWDER) {
            return;
        }
        ItemStack hand = event.getPlayer().getInventory().getItemInMainHand();
        if (isCryptSpirit(hand)) {
            say(event.getPlayer(), "This vial belongs in the Colosseum: the Proctor shows you the mark in the ring.",
                    "Diese Phiole gehört ins Colosseum: der Proctor zeigt dir die Marke im Ring.", NamedTextColor.GOLD);
            return;
        }
        if (!isSpirit(hand)) {
            return;
        }
        if (!isAltarBlock(block)) {
            say(event.getPlayer(), "Wrong powder. The rite needs the altar under the beam.",
                    "Falsches Pulver. Der Ritus braucht den Altar unter dem Lichtstrahl.", NamedTextColor.RED);
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        Long busy = ritualBusyUntil.get(player.getUniqueId());
        if (busy != null && busy > System.currentTimeMillis()) {
            say(player, "The rite is already running.", "Der Ritus läuft schon.", NamedTextColor.RED);
            return;
        }
        String bossId = spiritBossId(hand);
        SpiritBoss boss = byId(bossId);
        if (boss == null) {
            say(player, "This vial holds no spirit.", "In dieser Phiole steckt kein Geist.", NamedTextColor.RED);
            return;
        }
        // V13: one waiting boss per caller, and never a second copy of a boss that already stands; the spirit stays.
        if (callerBossAlive(player.getUniqueId())) {
            ActionBarLane.show(player, Component.text(t(player,
                    "Your boss is still waiting here. Keep the spirit for later.",
                    "Dein Boss wartet hier noch. Heb dir den Spirit für später auf."), NamedTextColor.GOLD));
            return;
        }
        BossSpawnAccess bosses = AetherServices.bosses();
        if (bosses != null && bosses.alive(boss.id())) {
            ActionBarLane.show(player, Component.text(t(player,
                    "That one is already out here. Keep the spirit for later.",
                    "Der ist schon hier draußen. Heb dir den Spirit für später auf."), NamedTextColor.GOLD));
            return;
        }
        hand.setAmount(hand.getAmount() - 1);
        startRitual(player, boss, block.getLocation().add(0.5, 1.0, 0.5));
    }

    private void startRitual(Player player, SpiritBoss boss, Location spawnAt) {
        ritualBusyUntil.put(player.getUniqueId(), System.currentTimeMillis() + (RITUAL_SECONDS + 2) * 1000L);
        // Clear trash mobs as soon as the vial is placed — fight focus starts here.
        clearTrashMobs(spawnAt, BOSS_CLEAR_RADIUS);
        // Each boss has its own rite, staged by the boss's own kit (BossEngine) out of the props of its fight; it
        // runs the bossbar's ten seconds and the boss's arrival takes the set over where the rite leaves it.
        BossSpawnAccess stager = AetherServices.bosses();
        Runnable stopRite = stager == null ? null : stager.prelude(boss.id(), spawnAt, RITUAL_SECONDS * 20);
        player.playSound(player.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 0.7f, 0.6f);
        // "Border Rites" is paid on the kill, not here (Quests BossKillCredit): the Warden says "beat it once".

        ActionBarLane.show(player, Component.text(t(player,
                "Yellow ! parry, red !! roll.",
                "Gelbes ! parieren, rotes !! ausweichen."), NamedTextColor.YELLOW), 120, 5);

        BossBar bar = BossBar.bossBar(
                BarChrome.component(BarChrome.Family.BOSS, BarChrome.Icon.SIGIL,
                        Component.text("Ritus · " + boss.display(), NamedTextColor.RED, TextDecoration.BOLD)),
                1.0f,
                BossBar.Color.RED,
                BossBar.Overlay.PROGRESS
        );
        // Everyone in the Borderlands sees the countdown, not only the caller (playtest 3, R-52).
        Set<UUID> viewers = new HashSet<>();
        syncViewers(bar, viewers, player, spawnAt.getWorld());
        announceToOthers(player, boss, spawnAt.getWorld());

        final int[] left = {RITUAL_SECONDS};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!player.isOnline()) {
                hideAll(bar, viewers);
                if (stopRite != null) {
                    stopRite.run();
                }
                ritualBusyUntil.remove(player.getUniqueId());
                task.cancel();
                return;
            }
            if (left[0] <= 0) {
                hideAll(bar, viewers);
                task.cancel();
                spawnBoss(player, boss, spawnAt);
                return;
            }
            syncViewers(bar, viewers, player, spawnAt.getWorld());
            float progress = left[0] / (float) RITUAL_SECONDS;
            bar.progress(Math.max(0f, Math.min(1f, progress)));
            bar.name(Component.text(
                    "Ritus · " + boss.display() + " · " + left[0] + "s",
                    NamedTextColor.RED,
                    TextDecoration.BOLD
            ));
            left[0]--;
        }, 0L, 20L);
    }

    /** Shows the bar to the caller and to everyone standing in the Borderlands; drops those who walked out. */
    private void syncViewers(BossBar bar, Set<UUID> viewers, Player caller, World world) {
        if (world == null) {
            return;
        }
        for (Player other : world.getPlayers()) {
            boolean in = other.equals(caller)
                    || (mobZones != null && mobZones.containsBorderlands(other.getLocation()));
            if (in && viewers.add(other.getUniqueId())) {
                HudTop.show(other, bar, HudTop.Tier.BOSS);
            } else if (!in && viewers.remove(other.getUniqueId())) {
                HudTop.hide(other, bar);
            }
        }
    }

    private static void hideAll(BossBar bar, Set<UUID> viewers) {
        for (UUID id : viewers) {
            Player viewer = Bukkit.getPlayer(id);
            if (viewer != null) {
                HudTop.hide(viewer, bar);
            }
        }
        viewers.clear();
    }

    /** One note for everyone else in the Borderlands: who calls which boss, so nobody walks into it blind. */
    private void announceToOthers(Player caller, SpiritBoss boss, World world) {
        if (world == null || mobZones == null) {
            return;
        }
        for (Player other : world.getPlayers()) {
            if (other.equals(caller) || !mobZones.containsBorderlands(other.getLocation())) {
                continue;
            }
            Component title = Component.text(t(other, "Rite at the altar", "Ritus am Altar"), NamedTextColor.RED);
            Component row = Component.text(t(other,
                    caller.getName() + " calls " + boss.display() + ".",
                    caller.getName() + " ruft " + boss.display() + "."), NamedTextColor.GRAY);
            if (!de.aetherion.core.api.HudNotes.show(other, BarChrome.Icon.SIGIL, title, NamedTextColor.RED,
                    List.of(row), 120)) {
                ActionBarLane.show(other, title.append(Component.text(" · ", NamedTextColor.DARK_GRAY)).append(row), 80);
            }
        }
    }

    /** One line under the crosshair, in the player's language (never the chat). */
    private static void say(Player player, String en, String de, NamedTextColor colour) {
        ActionBarLane.show(player, Component.text(t(player, en, de), colour), 80, 5);
    }

    private static String t(Player player, String en, String de) {
        de.aetherion.core.api.LangAccess lang = AetherServices.lang();
        try {
            return lang != null && lang.german(player) ? de : en;
        } catch (RuntimeException ex) {
            return en;
        }
    }

    private void spawnBoss(Player player, SpiritBoss boss, Location at) {
        BossSpawnAccess bosses = AetherServices.bosses();
        if (bosses == null) {
            say(player, "The rite fizzles. Your spirit is back in your bag.",
                    "Der Ritus verpufft. Dein Geist liegt wieder in der Tasche.", NamedTextColor.RED);
            de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(createSpirit(boss)).values());
            ritualBusyUntil.remove(player.getUniqueId());
            return;
        }
        clearTrashMobs(at, BOSS_CLEAR_RADIUS);
        boolean ok = bosses.spawn(boss.id(), at, player);
        if (!ok) {
            ok = bosses.spawnSandbox(boss.id(), at, player);
        }
        if (ok) {
            // the boss's own arrival takes it from here
            // Next tick: latch onto the spawned boss entity and hold the clear bubble.
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                UUID raised = openBossBubble(at);
                if (raised != null) {
                    CALLER_BOSS.put(player.getUniqueId(), raised);
                }
            });
        } else {
            say(player, "The rite fails: too much is awake out here. Your spirit is back in your bag.",
                    "Der Ritus scheitert: hier draußen ist schon zu viel wach. Dein Geist liegt wieder in der Tasche.",
                    NamedTextColor.RED);
            de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(createSpirit(boss)).values());
        }
        ritualBusyUntil.remove(player.getUniqueId());
    }

    private UUID openBossBubble(Location at) {
        if (at == null || at.getWorld() == null) {
            return null;
        }
        clearTrashMobs(at, BOSS_CLEAR_RADIUS);
        UUID bossId = findNearbyBossId(at);
        activeBossBubbles.add(new BossBubble(
                at.clone(),
                bossId,
                System.currentTimeMillis() + 20_000L
        ));
        return bossId;
    }

    private static UUID findNearbyBossId(Location at) {
        World world = at.getWorld();
        if (world == null) {
            return null;
        }
        LivingEntity best = null;
        double bestDist = 36.0;
        for (Entity entity : world.getNearbyEntities(at, 6, 6, 6)) {
            if (!(entity instanceof LivingEntity living) || living instanceof Player) {
                continue;
            }
            if (!AetherEntities.isBoss(living) && !AetherEntities.isSystemOwned(living)) {
                continue;
            }
            // Prefer actual bosses over minions.
            double dist = living.getLocation().distanceSquared(at);
            if (AetherEntities.isBoss(living)) {
                dist -= 1000;
            }
            if (dist < bestDist) {
                bestDist = dist;
                best = living;
            }
        }
        return best == null ? null : best.getUniqueId();
    }

    /** Despawn Borderlands T1–T3 trash (not bosses / pets / T4 crypt). */
    private void clearTrashMobs(Location center, double radius) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        double r2 = radius * radius;
        for (Entity entity : world.getNearbyEntities(center, radius + 1, radius + 1, radius + 1)) {
            if (!(entity instanceof LivingEntity living) || living instanceof Player) {
                continue;
            }
            if (AetherEntities.isSystemOwned(living) || AetherEntities.isBoss(living)) {
                continue;
            }
            if (living.getLocation().distanceSquared(center) > r2) {
                continue;
            }
            byte tier = WildlifeLooks.tierOf(living);
            boolean zoneMob = living.getPersistentDataContainer()
                    .has(ItemKeys.zoneSpawn(), PersistentDataType.STRING);
            // Clear T1/T2/T3 and untagged hostiles in the bubble — leave crypt T4 alone.
            if (tier == WildlifeLooks.TIER_CRYPT) {
                continue;
            }
            if (tier == WildlifeLooks.TIER_NORMAL
                    || tier == WildlifeLooks.TIER_STURDY
                    || tier == WildlifeLooks.TIER_BRUTE
                    || (zoneMob && living instanceof Monster)) {
                living.remove();
            }
        }
    }

    private static final class BossBubble {
        private final Location center;
        private final UUID bossId;
        private long keepUntilMs;

        private BossBubble(Location center, UUID bossId, long keepUntilMs) {
            this.center = center;
            this.bossId = bossId;
            this.keepUntilMs = keepUntilMs;
        }
    }

    public static ItemStack createSpirit(SpiritBoss boss) {
        if (boss == null || !isRiteBoss(boss.id())) {
            return null;
        }
        ItemStack item = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§c§lBorderlands Spirit §8· §f" + boss.display());
            meta.setLore(List.of(
                    "§7Coagulated from Borderlands hostiles.",
                    "§7Boss: §c" + boss.display(),
                    "",
                    "§eRight-click §7the light-gray powder altar",
                    "§7under the magenta beam to begin the rite.",
                    "§8Not drinkable. Not for sale."
            ));
            meta.setColor(boss.color());
            try {
                meta.setBasePotionType(PotionType.WATER);
            } catch (Throwable ignored) {
            }
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.borderlandsSpirit(), PersistentDataType.BYTE, (byte) 1);
            meta.getPersistentDataContainer().set(
                    ItemKeys.borderlandsSpiritBoss(),
                    PersistentDataType.STRING,
                    boss.id()
            );
            meta.setMaxStackSize(64);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack createCryptSpirit(SpiritBoss boss) {
        if (boss == null || !isCryptBoss(boss.id())) {
            return null;
        }
        ItemStack item = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6§lCrypt Spirit §8· §f" + boss.display());
            meta.setLore(List.of(
                    "§7Drawn from the Crypt's stronger dead.",
                    "§7Boss: §6" + boss.display(),
                    "",
                    "§eFirst time: §7show the §6Proctor §7at the Colosseum.",
                    "§eAfter: §7right-click the §eglowing mark §7in the ring.",
                    "§8Not drinkable. Not for sale."
            ));
            meta.setColor(boss.color());
            try {
                meta.setBasePotionType(PotionType.WATER);
            } catch (Throwable ignored) {
            }
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.cryptSpirit(), PersistentDataType.BYTE, (byte) 1);
            meta.getPersistentDataContainer().set(
                    ItemKeys.borderlandsSpiritBoss(),
                    PersistentDataType.STRING,
                    boss.id()
            );
            meta.setMaxStackSize(64);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack createSpirit(String bossId) {
        SpiritBoss boss = byId(bossId);
        return boss == null ? null : createSpirit(boss);
    }

    public static ItemStack createCryptSpirit(String bossId) {
        SpiritBoss boss = byCryptId(bossId);
        return boss == null ? null : createCryptSpirit(boss);
    }

    public static boolean isSpirit(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer()
                .has(ItemKeys.borderlandsSpirit(), PersistentDataType.BYTE)
                && !isCryptSpirit(item);
    }

    public static boolean isCryptSpirit(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer()
                .has(ItemKeys.cryptSpirit(), PersistentDataType.BYTE);
    }

    public static boolean playerHoldsCryptSpirit(Player player) {
        if (player == null) {
            return false;
        }
        return isCryptSpirit(player.getInventory().getItemInMainHand())
                || isCryptSpirit(player.getInventory().getItemInOffHand());
    }

    public static ItemStack findCryptSpirit(Player player) {
        if (player == null) {
            return null;
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        if (isCryptSpirit(main)) {
            return main;
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        return isCryptSpirit(off) ? off : null;
    }

    public static String spiritBossId(ItemStack item) {
        if (!isSpirit(item) && !isCryptSpirit(item)) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(
                ItemKeys.borderlandsSpiritBoss(),
                PersistentDataType.STRING
        );
    }

    private boolean isAltarBlock(Block block) {
        if (block.getWorld() == null || !ALTAR_WORLD.equalsIgnoreCase(block.getWorld().getName())) {
            return false;
        }
        double dx = (block.getX() + 0.5) - ALTAR_X;
        double dy = (block.getY() + 0.5) - ALTAR_Y;
        double dz = (block.getZ() + 0.5) - ALTAR_Z;
        return dx * dx + dy * dy + dz * dz <= ALTAR_REACH * ALTAR_REACH;
    }

    private static SpiritBoss byId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        // Explicit deny — never treat Pathwarden / Squidward as T1 rite vials.
        if (id.equalsIgnoreCase("pathwarden") || id.equalsIgnoreCase("squidward")) {
            return null;
        }
        for (SpiritBoss boss : RITE_POOL) {
            if (boss.id().equalsIgnoreCase(id)) {
                return boss;
            }
        }
        return null;
    }

    private static SpiritBoss byCryptId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        for (SpiritBoss boss : T2) {
            if (boss.id().equalsIgnoreCase(id)) {
                return boss;
            }
        }
        return null;
    }

    /** The rite boss with this id, or null (the Crypt's and anything else is none). */
    public static SpiritBoss spiritBoss(String id) {
        return byId(id);
    }

    public static boolean isRiteBoss(String id) {
        return byId(id) != null;
    }

    public static boolean isCryptBoss(String id) {
        return byCryptId(id) != null;
    }

    public record SpiritBoss(String id, String display, Color color) {
    }
}
