package de.aetherion.items.combat.system;

import de.aetherion.core.AetherEntities;
import de.aetherion.core.api.AetherServices;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.util.QuestProgressHook;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared player combat kit: stamina, dash, roll, parry / guard, melee cadence, hit feedback.
 * <p>
 * Binding map (vanilla client, no mod; see combat-system.yml):
 * <ul>
 *   <li>F (swap hands) with a weapon = parry / guard. Sneak + F swaps hands as usual.</li>
 *   <li>Sprinting, tap Sneak = dash.</li>
 *   <li>Hold Sneak + Jump = roll (i-frames; no movement = backstep).</li>
 *   <li>Full-charge swing = heavy; jump-crit = aerial heavy; three timed hits on one target = finisher;
 *       hit right after a parry = riposte.</li>
 * </ul>
 * Composes with {@code DamageListener}: the Aetherion DAMAGE stamp stays, cadence only scales it afterwards.
 * Bosses keep their own AI; the kit never pauses or knocks back a boss entity.
 */
public final class CombatSystem {

    /** How long after the last hit dealt or taken a player still counts as fighting. */
    static final int COMBAT_WINDOW = 200;

    private static volatile CombatSystem instance;

    private final AetherionItems plugin;
    private final ItemManager items;
    private final ActiveEquipmentStats stats;
    private final Map<UUID, CombatState> states = new ConcurrentHashMap<>();
    private final NamespacedKey samuraiOwned = new NamespacedKey("samuraiboss", "owned");

    private volatile CombatConfig config;
    private final HitFeedback feedback;
    private final Mobility mobility;
    private final Guard guard;
    private final MeleeCadence cadence;
    private final WeaponTempo tempo;
    private final CombatTutorial tutorial;
    private final TrainingDummy dummies;
    private BukkitTask task;

    private CombatSystem(AetherionItems plugin) {
        this.plugin = plugin;
        this.items = plugin.getItemManager();
        this.stats = new ActiveEquipmentStats(items);
        this.config = CombatConfig.load(plugin);
        this.feedback = new HitFeedback(this);
        this.mobility = new Mobility(this);
        this.guard = new Guard(this);
        this.cadence = new MeleeCadence(this);
        this.tempo = new WeaponTempo(this);
        this.tutorial = new CombatTutorial(this);
        this.dummies = new TrainingDummy(this);
    }

    /** Called from {@code AetherionItems#onEnable} after DamageListener and HealthListener are registered. */
    public static void enable(AetherionItems plugin) {
        if (instance != null) {
            disable();
        }
        CombatSystem system = new CombatSystem(plugin);
        plugin.getServer().getPluginManager().registerEvents(new CombatListener(system), plugin);
        CombatCommand.register(plugin, system);
        system.guard.repairLoaded();
        system.task = plugin.getServer().getScheduler().runTaskTimer(plugin, system::tick, 1L, 1L);
        instance = system;
    }

    public static void disable() {
        CombatSystem system = instance;
        instance = null;
        if (system == null) {
            return;
        }
        if (system.task != null) {
            system.task.cancel();
        }
        CombatCommand.unregister(system.plugin);
        for (Player player : Bukkit.getOnlinePlayers()) {
            system.tempo.clear(player);
        }
        system.dummies.removeAll();
        system.guard.releaseAll();
        system.feedback.releaseAll();
        system.states.clear();
    }

    public static CombatSystem get() {
        return instance;
    }

    /* =========================================================
     * HUD (read by combat.StaminaHud through PlayerHud)
     * ========================================================= */

    /** Gauge snapshot for the HUD, or null when the gauge is hidden (kit off, full and idle). */
    public static Gauge gauge(Player player) {
        CombatSystem system = instance;
        if (system == null || player == null) {
            return null;
        }
        CombatConfig cfg = system.config;
        if (!system.active(player)) {
            return null;
        }
        CombatState state = system.states.get(player.getUniqueId());
        if (state == null) {
            return null;
        }
        long tick = Bukkit.getCurrentTick();
        boolean full = state.stamina >= cfg.staminaMax - 0.01;
        boolean fighting = state.inCombat(tick, COMBAT_WINDOW);
        if (full && !fighting && tick - state.fullSinceTick > cfg.hideAfterFull && tick >= state.denyUntil) {
            return null;
        }
        return new Gauge(state.stamina / cfg.staminaMax, tick < state.denyUntil, state.exhausted(tick),
                state.guarding(tick), state.perfectParry(tick), tick - state.lastSpendTick < 4, (tick / 4) % 2 == 0);
    }

    /** pulse: a move was paid for in the last few ticks (the bar flashes). blink: phase for the winded flash. */
    public record Gauge(double fraction, boolean denied, boolean exhausted, boolean guarding, boolean perfect,
                        boolean pulse, boolean blink) {
    }

    /* =========================================================
     * SWING RING (read by the HUD: hud.HudSlots#swing)
     * ========================================================= */

    /** What the ring round the crosshair looks like right now. */
    public enum SwingLook {
        /** The arc fills with the charge. */
        CHARGING,
        /** The swing counts in full. */
        READY,
        /** It has just turned ready: the ring is thick for a moment. */
        LIT,
        /** A clean hit just landed. */
        CLEAN,
        /** A swing came too early. */
        EARLY
    }

    /** {@code eighths} 0..8 of the arc; {@code words} a short line under the ring, or null. */
    public record Swing(int eighths, SwingLook look, String words) {
    }

    private static final int EARLY_WORDS = 6;

    /**
     * The swing ring for the HUD, or null while it is not shown: only in a fight (ten seconds after the last hit
     * dealt or taken) or while a lesson asked for it ({@link #showSwingRing}), and only with a melee weapon in hand.
     * Nothing about the rules changes; the ring only shows the charge the cadence already reads.
     */
    public static Swing swing(Player player) {
        CombatSystem system = instance;
        if (system == null || player == null) {
            return null;
        }
        CombatConfig cfg = system.config;
        if (!cfg.melee || !cfg.swingRing || !system.active(player)) {
            return null;
        }
        CombatState state = system.states.get(player.getUniqueId());
        if (state == null) {
            return null;
        }
        long tick = Bukkit.getCurrentTick();
        if (!system.meleeInHand(player) || !system.realWeapon(player.getInventory().getItemInMainHand())
                || (!state.inCombat(tick, COMBAT_WINDOW) && tick >= state.ringShowUntil && !system.foeNear(player, state, tick))) {
            state.ringReady = false;
            return null;
        }
        float charge = player.getAttackCooldown();
        boolean ready = charge >= cfg.timedCharge;
        if (ready && !state.ringReady) {
            state.ringReadyTick = tick;
        }
        state.ringReady = ready;
        String words = tick < state.ringWordsUntil ? t(player, "§cToo early", "§cZu früh") : null;
        if (tick < state.ringEarlyUntil) {
            return new Swing(8, SwingLook.EARLY, words);
        }
        if (tick < state.ringCleanUntil) {
            return new Swing(8, SwingLook.CLEAN, null);
        }
        if (ready) {
            return new Swing(8, tick - state.ringReadyTick < 4 ? SwingLook.LIT : SwingLook.READY, words);
        }
        int eighths = (int) Math.floor(charge / cfg.timedCharge * 8.0);
        return new Swing(Math.max(0, Math.min(7, eighths)), SwingLook.CHARGING, words);
    }

    /**
     * A monster stands within nine blocks: the ring comes up before the first blow, on every server (Robb 2026-12-04:
     * "den combat kreis gibts scheinbar nur auf mmo-t?" The ring only came up ten seconds after a hit, so outside the
     * lesson it was rarely seen when it matters, at the first swing). Looked up every ten ticks per player.
     */
    private boolean foeNear(Player player, CombatState state, long tick) {
        if (tick - state.foeCheckedTick >= 10 || tick < state.foeCheckedTick) {
            state.foeCheckedTick = tick;
            boolean near = false;
            for (org.bukkit.entity.Entity entity : player.getNearbyEntities(9.0, 5.0, 9.0)) {
                if (entity instanceof org.bukkit.entity.Monster monster && !monster.isDead() && monster.hasAI()
                        && !monster.isInvisible()) {
                    near = true;
                    break;
                }
            }
            state.foeNear = near;
        }
        return state.foeNear;
    }

    /** A lesson wants the ring up for {@code ticks} although nobody has been hit yet (Hilde's drill on Morningbell). */
    public static void showSwingRing(Player player, int ticks) {
        CombatSystem system = instance;
        if (system != null && player != null && system.active(player)) {
            system.state(player).ringShowUntil = Bukkit.getCurrentTick() + Math.max(1, ticks);
        }
    }

    /**
     * A weapon in the plain sense, for the swing ring (Robb 2026-12-05: "der kampfkreis sollte nur für wirkliche
     * waffen sein. aktuell hat die simple axe das auch"): one of our items only when it carries Damage (a felling
     * axe, a pickaxe or a hoe carries Fortune and Spread instead); a vanilla item only when it is a sword, a mace or
     * a trident. The cadence itself is not touched: a tool still swings as before, just without the ring.
     */
    boolean realWeapon(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        if (items.isAetherionItem(stack)) {
            return items.getStat(stack, ItemCapability.DAMAGE) > 0.0;
        }
        Material type = stack.getType();
        return type.name().endsWith("_SWORD") || type == Material.MACE || type == Material.TRIDENT;
    }

    /** A melee weapon the cadence drives is in the main hand. */
    boolean meleeInHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!isWeapon(hand) || isRangedOrWand(hand)) {
            return false;
        }
        Material type = hand.getType();
        return type != Material.BOW && type != Material.CROSSBOW && !config.exempt(items.getItemId(hand));
    }

    /** A hit stood (MeleeCadence#commit): the ring answers, red for a swing that came too early, gold for a clean one. */
    void ringHit(Player player, CombatState state, boolean timed, long tick) {
        if (!config.swingRing) {
            if (timed) {
                feedback.clean(player);
            }
            return;
        }
        if (timed) {
            state.ringCleanUntil = tick + 4;
            state.ringEarlyUntil = 0L;
            feedback.clean(player);
            return;
        }
        if (!stamped(player)) {
            return;
        }
        state.ringEarlyUntil = tick + 8;
        // the words only the first few times; after that the red ring says it
        NamespacedKey key = new NamespacedKey(plugin, "combat_early_words");
        Integer said = player.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        int count = said == null ? 0 : said;
        if (count < EARLY_WORDS) {
            player.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, count + 1);
            state.ringWordsUntil = tick + 30;
        }
    }

    /* =========================================================
     * ONBOARDING DRILL (Quests lesson_combat, Sergeant Vex)
     * ========================================================= */

    /** Vex's drill quest; a clean move is reported only while it runs. */
    static final String DRILL_QUEST = "lesson_combat";
    /** USE targets the drill counts (mirrored in Quests {@code tutorial.CombatTeach}). */
    static final String DRILL_PARRY = "COMBAT_PARRY";
    static final String DRILL_DODGE = "COMBAT_DODGE";
    static final String DRILL_FINISHER = "COMBAT_FINISHER";
    static final String DRILL_DASH = "COMBAT_DASH";

    /** True while the kit runs ({@code enabled} in combat-system.yml). Quests falls back to its gear check otherwise. */
    public static boolean running() {
        CombatSystem system = instance;
        return system != null && system.config.enabled;
    }

    /**
     * Puts this player's training golem up beside them for the drill, replacing an old one. False when the kit
     * is off, the golem cap is reached, there is no open ground, or a protection plugin refused the spawn.
     */
    public static boolean drillGolem(Player player) {
        CombatSystem system = instance;
        return system != null && player != null && player.isOnline() && system.dummies.spawnNear(player);
    }

    /**
     * The training golem for a lesson that takes one thing at a time (the tutorial isle, 2026-12-01): it stands at
     * {@code at} (null = beside the player, as in {@link #drillGolem(Player)}) and does only what {@code mode} says:
     * {@code "idle"} = it stands still and takes hits, {@code "jab"} = only the jab that is parried, {@code "slam"} =
     * only the slam that is rolled through, anything else = the pattern from combat-system.yml.
     */
    public static boolean drillGolem(Player player, org.bukkit.Location at, String mode) {
        CombatSystem system = instance;
        if (system == null || player == null || !player.isOnline()) {
            return false;
        }
        boolean up = at == null ? system.dummies.spawnNear(player) : system.dummies.spawnAt(player, at);
        if (up) {
            system.dummies.mode(player, mode);
        }
        return up;
    }

    /**
     * As {@link #drillGolem(Player, org.bukkit.Location, String)}, drawn as a straw dummy on a post when
     * {@code puppet} (Hilde's lesson, 2026-12-04): the same jab and slam, the same rules, another look.
     */
    public static boolean drillGolem(Player player, org.bukkit.Location at, String mode, boolean puppet) {
        CombatSystem system = instance;
        if (system == null || player == null || !player.isOnline()) {
            return false;
        }
        boolean up = at == null ? system.dummies.spawnNear(player) : system.dummies.spawnAt(player, at, puppet);
        if (up) {
            system.dummies.mode(player, mode);
        }
        return up;
    }

    /** What this player's standing training golem does from now on (see {@link #drillGolem(Player, org.bukkit.Location, String)}). */
    public static boolean drillMode(Player player, String mode) {
        CombatSystem system = instance;
        return system != null && player != null && system.dummies.mode(player, mode);
    }

    /** True while this player's training golem stands within {@code range} blocks of them. */
    public static boolean hasGolem(Player player, double range) {
        CombatSystem system = instance;
        return system != null && player != null && system.dummies.hasNear(player, range);
    }

    /** Removes this player's training golem (drill passed). */
    public static void clearGolem(Player player) {
        CombatSystem system = instance;
        if (system != null && player != null) {
            system.dummies.clear(player);
        }
    }

    /** A clean move for Vex's drill: one quest lookup per clean move, a USE note only while the quest runs. */
    void drill(Player player, String target) {
        if (player != null && QuestProgressHook.isQuestActive(player, DRILL_QUEST)) {
            QuestProgressHook.noteUsed(player, target);
        }
    }

    /* =========================================================
     * SHARED STATE
     * ========================================================= */

    CombatConfig config() {
        return config;
    }

    AetherionItems plugin() {
        return plugin;
    }

    ItemManager items() {
        return items;
    }

    HitFeedback feedback() {
        return feedback;
    }

    Mobility mobility() {
        return mobility;
    }

    Guard guard() {
        return guard;
    }

    MeleeCadence cadence() {
        return cadence;
    }

    WeaponTempo tempo() {
        return tempo;
    }

    CombatTutorial tutorial() {
        return tutorial;
    }

    TrainingDummy dummies() {
        return dummies;
    }

    CombatState state(Player player) {
        return states.computeIfAbsent(player.getUniqueId(), id -> {
            CombatState fresh = new CombatState(id, config.staminaMax);
            fresh.fullSinceTick = Long.MIN_VALUE / 4;
            return fresh;
        });
    }

    CombatState peek(Player player) {
        return player == null ? null : states.get(player.getUniqueId());
    }

    void forget(UUID playerId) {
        states.remove(playerId);
        guard.forget(playerId);
    }

    /** Re-reads combat-system.yml. Running windows keep their old numbers until they end. */
    void reload() {
        config = CombatConfig.load(plugin);
        for (CombatState state : states.values()) {
            state.stamina = Math.min(state.stamina, config.staminaMax);
        }
    }

    /* =========================================================
     * RULES
     * ========================================================= */

    /** Kit is on for this player at all: enabled, survival / adventure, world not disabled. */
    boolean active(Player player) {
        CombatConfig cfg = config;
        if (!cfg.enabled || player == null) {
            return false;
        }
        GameMode mode = player.getGameMode();
        return (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE) && !cfg.worldDisabled(player.getWorld().getName());
    }

    /** Whether the kit may act for this player right now (mode, world, mount, flight, weapon in hand). */
    boolean eligible(Player player) {
        return eligibleBody(player) && armed(player);
    }

    /** True with a weapon in the main hand, or when the kit does not ask for one ({@code require-weapon}). */
    boolean armed(Player player) {
        return !config.requireWeapon || isWeapon(player.getInventory().getItemInMainHand());
    }

    /**
     * The kit would act but the main hand holds no weapon (a pickaxe, the Journal, nothing). Dash, roll and parry
     * need a weapon on purpose (no rolling off a ledge while mining), but nothing said so: on 2026-12-06 Ben spent
     * five minutes at Hilde's roll and Theo asked why a dash only works "with a weapon in the hand". Said on the
     * line over the hotbar, only where a dodge makes sense (a fight, a foe close by, a lesson that asked for the
     * ring), at most every eight seconds.
     */
    void unarmed(Player player) {
        if (!config.enabled || !eligibleBody(player) || armed(player)) {
            return;
        }
        CombatState state = state(player);
        long tick = Bukkit.getCurrentTick();
        if (tick < state.unarmedSaidUntil) {
            return;
        }
        if (!state.inCombat(tick, COMBAT_WINDOW) && tick >= state.ringShowUntil && !foeNear(player, state, tick)) {
            return;
        }
        state.unarmedSaidUntil = tick + 160;
        de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                t(player, "Dodge, roll and parry need a weapon in your hand",
                        "Dash, Rolle und Parade gehen nur mit einer Waffe in der Hand"),
                net.kyori.adventure.text.format.TextColor.color(0xFFC94A)), 70);
    }

    /** Public face of {@link #armed}: the tutorial's drill asks before it counts a move. */
    public static boolean holdsWeapon(Player player) {
        CombatSystem system = instance;
        return system == null || player == null || system.armed(player);
    }

    /** Everything {@link #eligible} asks except the weapon. */
    boolean eligibleBody(Player player) {
        CombatConfig cfg = config;
        if (!active(player) || !player.isOnline() || player.isDead()) {
            return false;
        }
        if (player.isInsideVehicle() || player.isGliding() || player.isFlying() || player.isSwimming()
                || player.isRiptiding() || player.isSleeping()) {
            return false;
        }
        // Scripted movement (Blossom Blade's dash, boss cinematics) turns gravity off or roots with heavy
        // slowness; the kit stays out of the way until it ends.
        if (!player.hasGravity()) {
            return false;
        }
        PotionEffect slow = player.getPotionEffect(PotionEffectType.SLOWNESS);
        return slow == null || slow.getAmplifier() < 2;
    }

    boolean isWeapon(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        Material type = stack.getType();
        String name = type.name();
        if (name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL") || name.endsWith("_HOE") || type == Material.FISHING_ROD) {
            return false;
        }
        if (name.endsWith("_AXE")) {
            // an axe is a weapon only when it is made to fight: a felling axe (Burr's, the Foraging axes, a plain
            // vanilla one) is a tool, and dodge, roll and parry stay with weapons (Robb 2026-12-13: "man kann auch
            // dodgen mit ner Holzfäller-Axt")
            return items.isAetherionItem(stack) && !gatheringTool(items.getProfile(stack));
        }
        if (name.endsWith("_SWORD") || type == Material.MACE || type == Material.TRIDENT
                || type == Material.BOW || type == Material.CROSSBOW) {
            return true;
        }
        if (!items.isAetherionItem(stack)) {
            return false;
        }
        if (gatheringTool(items.getProfile(stack))) {
            return false;
        }
        return items.isShortbow(stack) || items.isLongbow(stack) || items.isWand(stack) || items.isCustomCrossbow(stack)
                || items.getStat(stack, ItemCapability.DAMAGE) > 0.0;
    }

    /**
     * A tool for gathering (its profile mines, fells, harvests or fishes and has no Damage): never a weapon, whatever
     * it is made of. The same reading as the anvil's yellow ring for tools (BoosterSocketMenu#tintFor).
     */
    static boolean gatheringTool(de.aetherion.items.model.ItemProfile profile) {
        if (profile == null || profile.hasCapability(ItemCapability.DAMAGE)) {
            return false;
        }
        return profile.hasCapability(ItemCapability.MINING_POWER) || profile.hasCapability(ItemCapability.FORTUNE)
                || profile.hasCapability(ItemCapability.HARVEST_SPREAD) || profile.hasCapability(ItemCapability.FISHING_SPEED)
                || profile.hasCapability(ItemCapability.FISHING_CATCH);
    }

    /** Ranged and wand items keep their own fire logic; melee cadence leaves them alone. */
    boolean isRangedOrWand(ItemStack stack) {
        return stack != null && (items.isShortbow(stack) || items.isLongbow(stack) || items.isCustomCrossbow(stack)
                || items.isWand(stack) || de.aetherion.items.gun.GunLook.isGun(items, stack));
    }

    String heldItemId(Player player) {
        return items.getItemId(player.getInventory().getItemInMainHand());
    }

    /** True when DamageListener stamped the swing (the player carries Aetherion DAMAGE). */
    boolean stamped(Player player) {
        return stats.getStat(player, ItemCapability.DAMAGE) > 0.0;
    }

    double maxHealth(Player player) {
        var attribute = player.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
        return attribute == null ? 20.0 : Math.max(1.0, attribute.getValue());
    }

    /** Bosses, boss parts and system entities: the kit never stuns, pauses, reflects at or knocks them back. */
    boolean protectedEntity(Entity entity) {
        if (entity == null) {
            return true;
        }
        if (AetherEntities.isBoss(entity) || AetherEntities.isBossMinion(entity) || samuraiHitbox(entity)) {
            return true;
        }
        Entity root = AetherEntities.root(entity);
        return AetherEntities.isPet(root) || AetherEntities.isSetMinion(root) || AetherEntities.isQuestNpc(root)
                || AetherEntities.isDungeonNpc(root) || AetherEntities.isFishingEncounter(root)
                || root.hasMetadata("NPC") || root.isInvulnerable();
    }

    /** Boss-tier target for bonus scaling and parry rules (boss, boss minion, Samurai hitbox). */
    boolean bossTier(Entity entity) {
        return entity != null && (AetherEntities.isBoss(entity) || AetherEntities.isBossMinion(entity) || samuraiHitbox(entity));
    }

    /** BossEngine marks a boss open (metadata, tick until) after its big moves; see opening-mult. */
    boolean bossOpening(Entity entity) {
        Entity root = AetherEntities.root(entity);
        for (org.bukkit.metadata.MetadataValue value : root.getMetadata("aetherion_opening")) {
            if (value.asLong() > Bukkit.getCurrentTick()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The tooltip's tempo line ({@code ⚡ Tempo: Fast (1.6/s)}) for a melee item the weapon tempo drives, or null
     * when the system is off or the item keeps its own swing speed.
     */
    public static String tempoLine(ItemStack item, String itemId) {
        CombatSystem system = instance;
        if (system == null || item == null || itemId == null || itemId.isBlank()) {
            return null;
        }
        double speed = system.tempo.speedOf(item, itemId);
        if (Double.isNaN(speed)) {
            return null;
        }
        String word = speed >= 1.9 ? "Very fast" : speed >= 1.5 ? "Fast" : speed >= 1.1 ? "Medium"
                : speed >= 0.85 ? "Slow" : "Very slow";
        return "§7⚡ Tempo: §f" + word + " §8(" + String.format(Locale.US, "%.1f", speed) + "/s)";
    }

    boolean samuraiHitbox(Entity entity) {
        if (entity == null) {
            return false;
        }
        String owned = entity.getPersistentDataContainer().get(samuraiOwned, PersistentDataType.STRING);
        return owned != null;
    }

    /** Horizontal unit vector the player faces, from yaw (safe when looking straight up or down). */
    static Vector facing(Player player) {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        return new Vector(-Math.sin(yaw), 0.0, Math.cos(yaw));
    }

    static String t(Player player, String en, String de) {
        return german(player) ? de : en;
    }

    static boolean german(Player player) {
        return player != null && AetherServices.german(player);
    }

    /* =========================================================
     * TICK
     * ========================================================= */

    private void tick() {
        long tick = Bukkit.getCurrentTick();
        CombatConfig cfg = config;
        Iterator<CombatState> it = states.values().iterator();
        while (it.hasNext()) {
            CombatState state = it.next();
            Player player = Bukkit.getPlayer(state.id);
            if (player == null || !player.isOnline()) {
                it.remove();
                guard.forget(state.id);
                continue;
            }
            regen(state, cfg, tick);
            guard.tick(player, state, tick);
            mobility.tick(player, state, tick);
        }
        if (tick % 2 == 0) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                tempo.refresh(player);
            }
        }
        guard.tickStaggers(tick);
        feedback.tick(tick);
        dummies.tick(tick);
    }

    private static void regen(CombatState state, CombatConfig cfg, long tick) {
        if (state.stamina >= cfg.staminaMax) {
            return;
        }
        if (state.exhausted(tick) || state.guarding(tick) || tick - state.lastSpendTick < cfg.regenDelay) {
            return;
        }
        state.stamina = Math.min(cfg.staminaMax, state.stamina + cfg.regenPerTick);
        if (state.stamina >= cfg.staminaMax) {
            state.fullSinceTick = tick;
        }
    }

    /**
     * Pays for a move. Over-committing is allowed once: any stamina left buys the move, landing at 0 = winded.
     * Returns false (and pulses the gauge) when winded or empty.
     */
    boolean spend(Player player, CombatState state, double cost, long tick) {
        CombatConfig cfg = config;
        if (state.exhausted(tick) || state.stamina <= 0.5) {
            deny(player, state, tick);
            return false;
        }
        state.stamina = Math.max(0.0, state.stamina - cost);
        state.lastSpendTick = tick;
        if (state.stamina <= 0.0) {
            state.exhaustedUntil = tick + cfg.exhaustedTicks;
            feedback.winded(player, cfg.exhaustedTicks);
        }
        return true;
    }

    void refund(CombatState state, double amount) {
        if (amount > 0) {
            state.stamina = Math.min(config.staminaMax, state.stamina + amount);
        }
    }

    /** An entity hurt this player (MONITOR): combat flag, and the knockback guard for rolls. */
    void hurt(Player player, long tick) {
        if (!active(player)) {
            return;
        }
        markCombat(player, tick);
        state(player).lastHurtTick = tick;
    }

    void deny(Player player, CombatState state, long tick) {
        boolean fresh = tick >= state.denyUntil;
        state.denyUntil = tick + 10;
        if (fresh) {
            feedback.deny(player);
        }
    }

    void markCombat(Player player, long tick) {
        if (!active(player)) {
            return;
        }
        CombatState state = state(player);
        boolean first = !state.inCombat(tick, COMBAT_WINDOW);
        state.lastCombatTick = tick;
        if (first) {
            tutorial.maybeShow(player);
        }
    }
}
