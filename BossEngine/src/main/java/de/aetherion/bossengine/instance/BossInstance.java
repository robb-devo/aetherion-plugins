package de.aetherion.bossengine.instance;

import de.aetherion.bossengine.api.SpawnCause;
import de.aetherion.core.AetherKeys;
import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.event.BossPhaseChangeEvent;
import de.aetherion.bossengine.model.BossAttributes;
import de.aetherion.bossengine.model.BossEquipment;
import de.aetherion.bossengine.model.BossOptions;
import de.aetherion.bossengine.model.BossPhase;
import de.aetherion.bossengine.model.BossTemplate;
import de.aetherion.bossengine.model.LeashAction;
import de.aetherion.bossengine.model.PhaseTransition;
import de.aetherion.bossengine.model.SpawnCondition;
import de.aetherion.bossengine.model.TransitionShape;
import de.aetherion.bossengine.skill.AbstractBossSkill;
import de.aetherion.bossengine.skill.SkillTrigger;
import de.aetherion.bossengine.util.AttributeUtil;
import de.aetherion.bossengine.util.BossKeys;
import de.aetherion.bossengine.util.SkeletonUtil;
import de.aetherion.bossengine.util.TextUtil;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Squid;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/**
 * Live encounter. Bound 1:1 to a tagged {@link LivingEntity}.
 * Combat HP is stored here because vanilla max-health is capped at 1024.
 */
public class BossInstance {

    private final UUID instanceId = UUID.randomUUID();
    private final JavaPlugin plugin;
    private final BossKeys keys;
    private final BossTemplate template;
    private final Location spawnLocation;
    private final SpawnCause spawnCause;
    private final String spawnerId;
    private final SpawnCondition conditions;
    private final DamageTracker damageTracker = new DamageTracker();
    private final List<LivingEntity> minions = new ArrayList<>();
    private final List<BoilingZone> boilingZones = new ArrayList<>();
    private final DragonDirector dragonDirector = new DragonDirector(this);
    private final SparkyDirector sparkyDirector = new SparkyDirector(this);
    private final FrostboundDirector frostboundDirector = new FrostboundDirector(this);
    private final PathwardenDirector pathwardenDirector = new PathwardenDirector(this);
    private final AshesEliteDirector eliteDirector = new AshesEliteDirector(this);
    private final AshenSheathDirector ashenSheathDirector = new AshenSheathDirector(this);
    private int ashenParries;
    private final HollowSunDirector hollowSunDirector = new HollowSunDirector(this);
    /** Parry / roll / guard break for every boss without a combat director of its own. */
    private final de.aetherion.bossengine.combat.BossGuard guard = new de.aetherion.bossengine.combat.BossGuard(this);
    private de.aetherion.bossengine.combat.BossTells.Tell slamTell;
    private final AshenSovereignDirector sovereignDirector = new AshenSovereignDirector(this);
    private final SignatureDirector signatureDirector = new SignatureDirector(this);
    private final RiteDirector riteDirector = new RiteDirector(this);
    private final SandboxDirector sandboxDirector = new SandboxDirector(this);
    private final de.aetherion.bossengine.instance.saint.HangingSaintDirector saintDirector =
            new de.aetherion.bossengine.instance.saint.HangingSaintDirector(this);
    private final de.aetherion.bossengine.instance.eggquelizer.EggquelizerDirector eggDirector =
            new de.aetherion.bossengine.instance.eggquelizer.EggquelizerDirector(this);
    private final de.aetherion.bossengine.instance.worldeater.UnbrokenDirector unbrokenDirector =
            new de.aetherion.bossengine.instance.worldeater.UnbrokenDirector(this);
    private final de.aetherion.bossengine.instance.worldeater.WorldEaterDirector worldEaterDirector =
            new de.aetherion.bossengine.instance.worldeater.WorldEaterDirector(this);
    private final TransitionSpectacles spectacles = new TransitionSpectacles(this);
    /** Fully scripted encounter body (see {@link BossScript}); null for classic YAML bosses. */
    private final BossScript script;
    private final Map<AbstractBossSkill, Long> lastCastTick = new IdentityHashMap<>();
    private final Set<String> announced = new HashSet<>();

    private LivingEntity entity;
    private BossPhase currentPhase;
    private BossPhase pendingPhase;
    private BossState state = BossState.SPAWNING;
    private long ticksAlive;
    private int transitionTick = -1;
    private PhaseTransition runningTransition;
    private int phaseArmorTicks;
    private int internalTeleportDepth;
    private Location phaseReturnFrom;
    private Location lastSeenLocation;
    private boolean leashPulling;
    private double combatMaxHealth;
    private double combatHealth;
    private double raidHealthMul = 1.0;
    private double raidDamageMul = 1.0;
    private int raidPlayers = 1;
    private boolean slamArmed;
    private boolean slamAirborne;
    private int slamTicks;
    private double slamRadius;
    private double slamDamage;
    private int overheatTicks;
    private boolean lightningStormActive;
    private double lightningStormRadius = 22.0;
    private double lightningStormDamage = 8.0;
    private boolean blackHoleActive;
    private double blackHoleRadius = 22.0;
    private double blackHoleKillRadius = 2.15;
    private final AtomicBoolean lootPaid = new AtomicBoolean(false);
    private Location hazardFocus;
    private int missingBodyTicks;
    private long suppressBodyRestoreUntilMs;
    private boolean bodyUnloaded;
    /** Wall-clock of last real combat damage. Idle regen starts after {@link #IDLE_REGEN_AFTER_MS}. */
    private long lastDamagedAtMs = System.currentTimeMillis();
    private static final long IDLE_REGEN_AFTER_MS = 30_000L;
    /** ~0.5% of max HP per second while idle. */
    private static final double IDLE_REGEN_PER_TICK = 0.005 / 20.0;
    private static final ThreadLocal<BossInstance> STORM_BOLT_SOURCE = new ThreadLocal<>();
    private static final ThreadLocal<Double> STORM_BOLT_DAMAGE = new ThreadLocal<>();

    public BossInstance(
            JavaPlugin plugin,
            BossKeys keys,
            BossTemplate template,
            Location spawnLocation,
            SpawnCause spawnCause,
            String spawnerId,
            SpawnCondition conditions
    ) {
        this.plugin = plugin;
        this.keys = keys;
        this.template = template;
        this.spawnLocation = spawnLocation.clone();
        this.spawnCause = spawnCause;
        this.spawnerId = spawnerId;
        this.conditions = conditions == null ? template.getConditions() : conditions;
        this.combatMaxHealth = Math.max(1, template.getAttributes().getMaxHealth());
        this.combatHealth = combatMaxHealth;
        this.script = BossScripts.create(this);
    }

    /** The scripted body driving this encounter, or null. */
    public BossScript script() {
        return script;
    }

    /**
     * Explicit scaling for scripted encounters that size themselves (party size, config curves).
     * Resets combat HP to the new maximum, so call it before the fight starts.
     */
    public void applyCustomScale(int players, double healthMul, double damageMul) {
        this.raidPlayers = Math.max(1, players);
        this.raidHealthMul = Math.max(0.05, healthMul);
        this.raidDamageMul = Math.max(0.05, damageMul);
        this.combatMaxHealth = Math.max(1.0, template.getAttributes().getMaxHealth() * raidHealthMul);
        this.combatHealth = combatMaxHealth;
        syncVanillaHealth();
    }

    /** Admin/testing: set combat HP to a percentage without crossing phase gates on the way. */
    public void setCombatHealthPercent(double percent) {
        double p = Math.max(0.1, Math.min(100.0, percent));
        this.combatHealth = Math.max(1.0, combatMaxHealth * p / 100.0);
        syncVanillaHealth();
        template.phaseForHealth(p).ifPresent(this::forcePhase);
    }

    public UUID getInstanceId() {
        return instanceId;
    }

    public boolean tryAnnounce(String key) {
        if (key == null || key.isBlank()) {
            return true;
        }
        return announced.add(key);
    }

    public boolean tryGlobalSpawnAnnounce() {
        if (plugin instanceof de.aetherion.bossengine.BossEngine engine) {
            return engine.getBossManager().tryGlobalSpawnAnnounce(template.getId());
        }
        return tryAnnounce("spawn-dialog");
    }

    public JavaPlugin getPlugin() {
        return plugin;
    }

    public BossKeys getKeys() {
        return keys;
    }

    public BossTemplate getTemplate() {
        return template;
    }

    public Location getSpawnLocation() {
        return spawnLocation.clone();
    }

    public Location hazardFocus(boolean recapture) {
        if (recapture || hazardFocus == null || hazardFocus.getWorld() == null) {
            if (entity != null && entity.isValid()) {
                hazardFocus = entity.getLocation().clone();
            } else {
                hazardFocus = spawnLocation.clone();
            }
        }
        return hazardFocus.clone();
    }

    public Location hazardFocus() {
        return hazardFocus(false);
    }

    public SpawnCause getSpawnCause() {
        return spawnCause;
    }

    public String getSpawnerId() {
        return spawnerId;
    }

    public SpawnCondition getConditions() {
        return conditions;
    }

    public DamageTracker getDamageTracker() {
        return damageTracker;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    public double getCombatHealth() {
        return combatHealth;
    }

    public double getCombatMaxHealth() {
        return combatMaxHealth;
    }

    public int getRaidPlayers() {
        return raidPlayers;
    }

    public void applyRaidScale(int players) {
        int extra = Math.min(8, Math.max(0, players - 1));
        this.raidPlayers = Math.max(1, extra + 1);
        this.raidHealthMul = 1.0 + (0.35d * extra);
        this.raidDamageMul = 1.0 + (0.10d * extra);
        this.combatMaxHealth = Math.max(1.0, template.getAttributes().getMaxHealth() * raidHealthMul);
        this.combatHealth = combatMaxHealth;
    }

    public double scaleDamage(double base) {
        return base * raidDamageMul;
    }

    public double scaleHealth(double base) {
        return base * raidHealthMul;
    }

    public void bindEntity(LivingEntity entity) {
        this.entity = entity;
        this.state = BossState.ALIVE;
        try {
            applyVisuals(template.getDisplayName());
            applySlimeSize();
            applyAttributes(template.getAttributes(), true);
            applyEquipment(template.getEquipment());
            applyOptions(template.getOptions());
            SkeletonUtil.prepareBoss(entity);
            if (entity instanceof org.bukkit.entity.PiglinAbstract piglin) {
                piglin.setImmuneToZombification(true);
            }
            if (entity instanceof Zombie zombie) {
                zombie.setShouldBurnInDay(false);
            }
            if (entity instanceof org.bukkit.entity.Wither wither) {
                wither.setInvulnerabilityTicks(0);
            }
            template.phaseForHealth(100).ifPresent(this::forcePhase);
            syncVanillaHealth();
            dragonDirector.onBind();
            frostboundDirector.onBind();
            pathwardenDirector.onBind(true);
            eliteDirector.onBind();
            ashenSheathDirector.onBind();
            hollowSunDirector.onBind();
            sovereignDirector.onBind();
            sandboxDirector.onBind();
            saintDirector.onBind();
            eggDirector.onBind();
            unbrokenDirector.onBind();
            worldEaterDirector.onBind();
            riteDirector.onBind(true);
            if (script != null) {
                script.onBind();
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Boss '" + template.getId() + "' failed to apply stats", exception);
        }
    }

    /**
     * Same encounter, new body. Keeps combat HP, phase, and damage. Does not fire spawn skills.
     */
    public void rebindBody(LivingEntity entity) {
        this.entity = entity;
        this.state = BossState.ALIVE;
        try {
            applyVisuals(currentPhase != null && currentPhase.getDisplayName() != null
                    ? currentPhase.getDisplayName()
                    : template.getDisplayName());
            applySlimeSize();
            applyAttributes(activeAttributes(), false);
            applyEquipment(template.getEquipment());
            applyOptions(template.getOptions());
            SkeletonUtil.prepareBoss(entity);
            if (entity instanceof org.bukkit.entity.PiglinAbstract piglin) {
                piglin.setImmuneToZombification(true);
            }
            if (entity instanceof Zombie zombie) {
                zombie.setShouldBurnInDay(false);
            }
            if (entity instanceof org.bukkit.entity.Wither wither) {
                wither.setInvulnerabilityTicks(0);
            }
            if (currentPhase != null) {
                forcePhase(currentPhase);
            }
            syncVanillaHealth();
            dragonDirector.onBind();
            frostboundDirector.onBind();
            pathwardenDirector.onBind(false);
            eliteDirector.onBind();
            ashenSheathDirector.onBind();
            hollowSunDirector.onBind();
            sovereignDirector.onBind();
            sandboxDirector.onBind();
            saintDirector.onBind();
            eggDirector.onBind();
            unbrokenDirector.onBind();
            worldEaterDirector.onBind();
            riteDirector.onBind(false);
            if (script != null) {
                script.onBind();
            }
            // Soft-arena bosses stay where they were — never blink home on rebind.
            if (script == null && !refusesHardArenaSnap() && !saintDirector.isMine() && !eggDirector.isMine() && !ownsWorldEaterBody()) {
                snapToArena();
            }
            clearBodyUnloaded();
            clearMissingBodyTicks();
            if (isTransitioning() || phaseArmorTicks > 0) {
                entity.setInvulnerable(true);
                if (runningTransition != null && runningTransition.isFreezeAi() && entity instanceof Mob mob) {
                    mob.setAI(false);
                }
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Boss '" + template.getId() + "' failed to restore its body", exception);
        }
    }

    public void reapplyCombatStats() {
        if (!isAlive()) {
            return;
        }
        applyAttributes(activeAttributes(), false);
        applyVisuals(currentPhase != null && currentPhase.getDisplayName() != null
                ? currentPhase.getDisplayName()
                : template.getDisplayName());
        SkeletonUtil.prepareBoss(entity);
        if (entity instanceof org.bukkit.entity.PiglinAbstract piglin) {
            piglin.setImmuneToZombification(true);
        }
        if (entity instanceof org.bukkit.entity.Wither wither) {
            wither.setInvulnerabilityTicks(0);
        }
        if (entity instanceof Zombie zombie) {
            zombie.setShouldBurnInDay(false);
        }
        syncVanillaHealth();
    }

    public BossPhase getCurrentPhase() {
        return currentPhase;
    }

    public BossPhase getPendingPhase() {
        return pendingPhase;
    }

    /** Milliseconds since this boss last took damage (since it rose, when nobody has hit it yet). */
    public long millisSinceDamaged() {
        return System.currentTimeMillis() - lastDamagedAtMs;
    }

    public BossState getState() {
        return state;
    }

    public void setState(BossState state) {
        this.state = state;
    }

    public boolean isAlive() {
        return state == BossState.ALIVE
                && entity != null
                && entity.isValid()
                && !entity.isDead();
    }

    /**
     * True while this encounter still owns its spawn slot.
     * Unloaded chunks make {@link #isAlive()} false even though the boss is not dead.
     */
    public boolean occupiesSpawnSlot() {
        return state == BossState.ALIVE;
    }

    public boolean hasLivingBody() {
        return entity != null && entity.isValid() && !entity.isDead();
    }

    /** World Eater only: where the Bonus Chest generates once it has eaten itself, else null. */
    public Location getWorldEaterChestSpot() {
        return worldEaterDirector.chestSpot();
    }

    /** The Unbroken and the World Eater fly their own bodies: no snaps, leashes or unsticking. */
    private boolean ownsWorldEaterBody() {
        return unbrokenDirector.isMine() || worldEaterDirector.isMine();
    }

    /** Hanging Saint only: floor center of her built stage (loot music box lands there), else null. */
    public Location getSaintStageCenter() {
        return saintDirector.stageCenter();
    }

    public boolean isCinematicDying() {
        return state == BossState.ALIVE && (dragonDirector.isDying() || sparkyDirector.isDying()
                || frostboundDirector.isDying() || pathwardenDirector.isDying()
                || eliteDirector.isDying()
                || ashenSheathDirector.isDying()
                || hollowSunDirector.isDying()
                || sovereignDirector.isDying()
                || signatureDirector.isDying()
                || saintDirector.isDying()
                || eggDirector.isDying()
                || unbrokenDirector.isDying()
                || worldEaterDirector.isDying()
                || (script != null && script.isDying()));
    }

    public void abortCinematic() {
        dragonDirector.abortDeath();
        sparkyDirector.abort();
        frostboundDirector.abort();
        pathwardenDirector.abort();
        eliteDirector.abort();
        ashenSheathDirector.abort();
        hollowSunDirector.abort();
        guard.clear();
        sovereignDirector.abort();
        signatureDirector.abort();
        sandboxDirector.abort();
        saintDirector.abort();
        eggDirector.abort();
        unbrokenDirector.abort();
        worldEaterDirector.abort();
        de.aetherion.bossengine.instance.rite.RiteKit.drop(this);
        if (script != null) {
            script.abort();
        }
    }

    public boolean isEncounterActive() {
        return isAlive() || isCinematicDying();
    }

    public double getAttackDamage() {
        return activeAttributes().getAttackDamage() * raidDamageMul;
    }

    public boolean markLootPaid() {
        return lootPaid.compareAndSet(false, true);
    }

    /** The reach of the blast the running phase change ends with, or 0 when none runs (a kit lays its tell by it). */
    public double pendingBlastRadius() {
        PhaseTransition running = runningTransition;
        return running == null || !isTransitioning() ? 0.0 : running.getExplodeRadius();
    }

    public void addMinion(LivingEntity minion) {
        minions.add(minion);
    }

    public List<LivingEntity> getMinions() {
        return minions;
    }

    public void cleanupInvalidMinions() {
        minions.removeIf(minion -> minion == null || !minion.isValid() || minion.isDead());
    }

    public void despawnMinions() {
        for (LivingEntity minion : minions) {
            if (minion != null && minion.isValid()) {
                minion.remove();
            }
        }
        minions.clear();
        clearBoilingZones();
        lightningStormActive = false;
        blackHoleActive = false;
        spectacles.finish();
        ashenSheathDirector.abort();
        hollowSunDirector.abort();
        guard.clear();
        sovereignDirector.abort();
        eliteDirector.clearFx();
        de.aetherion.bossengine.skill.t2.T2Mechanics.clearInstanceProps(this);
        saintDirector.clear();
        eggDirector.clear();
        unbrokenDirector.clear();
        worldEaterDirector.clear();
        if (script != null) {
            script.abort();
        }
    }

    public void despawnMinions(List<UUID> ids) {
        Iterator<LivingEntity> iterator = minions.iterator();
        while (iterator.hasNext()) {
            LivingEntity minion = iterator.next();
            if (minion != null && ids.contains(minion.getUniqueId())) {
                if (minion.isValid()) {
                    minion.remove();
                }
                iterator.remove();
            }
        }
    }

    public long getTicksAlive() {
        return ticksAlive;
    }

    public boolean isTransitioning() {
        return transitionTick >= 0 && pendingPhase != null;
    }

    /** True while a rite boss is still making its entrance (it cannot be hurt yet, and its bar waits empty). */
    public boolean isArriving() {
        return riteDirector.isArriving() || pathwardenDirector.isArriving();
    }

    public boolean isDamageBlocked() {
        return isTransitioning()
                || phaseArmorTicks > 0
                || dragonDirector.isDying()
                || sparkyDirector.isDying()
                || frostboundDirector.isDying()
                || pathwardenDirector.isDying()
                || eliteDirector.isDying()
                || ashenSheathDirector.isDying()
                || hollowSunDirector.isDying()
                || hollowSunDirector.blocksDamage()
                || sovereignDirector.isDying()
                || sovereignDirector.blocksDamage()
                || signatureDirector.isDying()
                || saintDirector.blocksDamage()
                || eggDirector.blocksDamage()
                || unbrokenDirector.blocksDamage()
                || worldEaterDirector.blocksDamage()
                || sandboxDirector.blocksDamage()
                || (script != null && (script.isDying() || script.blocksDamage()))
                || riteDirector.isArriving()
                || pathwardenDirector.isArriving()
                || de.aetherion.bossengine.skill.t2.T2Mechanics.isBurrowing(this);
    }

    public SandboxDirector sandbox() {
        return sandboxDirector;
    }

    public de.aetherion.bossengine.instance.worldeater.WorldEaterDirector worldEater() {
        return worldEaterDirector;
    }

    public de.aetherion.bossengine.combat.BossGuard guard() {
        return guard;
    }

    /** Hollow Sun, the Sovereign and Nihil run the parry / roll kit in their own directors. */
    public boolean ownsCombatKit() {
        return hollowSunDirector.isMine() || sovereignDirector.isMine() || worldEaterDirector.isMine();
    }

    public boolean isInternalTeleport() {
        return internalTeleportDepth > 0;
    }

    public void runInternalTeleport(Runnable action) {
        if (action == null) {
            return;
        }
        // Hollow Lurker: hard ban on plugin teleports. Any caller is a no-op.
        if (isHollowLurker()) {
            return;
        }
        internalTeleportDepth++;
        try {
            action.run();
        } finally {
            internalTeleportDepth--;
        }
    }

    /**
     * True when vanilla just deleted the body but the encounter is still in progress.
     */
    public boolean shouldIgnoreVanillaDeath() {
        if (isCinematicDying()) {
            return true;
        }
        return isTransitioning() || phaseArmorTicks > 0 || combatHealth > 1.0;
    }

    public boolean startDeathCinematic() {
        if (isCinematicDying()) {
            return true;
        }
        de.aetherion.bossengine.skill.t2.T2Mechanics.clearInstanceProps(this);
        if (script != null && script.beginDeath()) {
            return true;
        }
        if (dragonDirector.beginDeath() || sparkyDirector.beginDeath()
                || frostboundDirector.beginDeath() || pathwardenDirector.beginDeath()
                || eliteDirector.beginDeath()
                || ashenSheathDirector.beginDeath()
                || hollowSunDirector.beginDeath()
                || sovereignDirector.beginDeath()
                || saintDirector.beginDeath()
                || eggDirector.beginDeath()
                || unbrokenDirector.beginDeath()
                || worldEaterDirector.beginDeath()
                || signatureDirector.beginDeath()) {
            return true;
        }
        return signatureDirector.beginFallbackDeath();
    }

    /**
     * Applies MMO/vanilla damage to the combat HP pool.
     * Caps at the next phase so a oneshot cannot skip the frenzy animation.
     *
     * @return {@code true} if the boss should die from this hit
     */
    public boolean absorbDamage(double amount) {
        if (!isAlive() || amount <= 0) {
            return false;
        }
        if (isDamageBlocked()) {
            return false;
        }
        amount = guard.scaleIncoming(amount);
        amount = hollowSunDirector.scaleIncoming(amount);
        hollowSunDirector.onDamaged(amount);
        amount = sovereignDirector.scaleIncoming(amount);
        sovereignDirector.onDamaged(amount);
        amount = unbrokenDirector.scaleIncoming(amount);
        unbrokenDirector.onDamaged(amount);
        amount = worldEaterDirector.scaleIncoming(amount);
        worldEaterDirector.onDamaged(amount);
        lastDamagedAtMs = System.currentTimeMillis();

        BossPhase next = nextSequentialPhase();
        if (next != null) {
            double gate = combatMaxHealth * (next.getHealthPercent() / 100.0);
            if (combatHealth - amount <= gate) {
                combatHealth = Math.max(1, gate - Math.max(1.0, combatMaxHealth * 0.002));
                syncVanillaHealth();
                if (script != null) {
                    // The script stages its own interlude; the engine only moves the phase.
                    forcePhase(next);
                    return false;
                }
                PhaseTransition transition = resolveTransition(next);
                if (transition.isEnabled()) {
                    beginTransition(next);
                } else {
                    completePhase(next);
                }
                return false;
            }
        }

        combatHealth = Math.max(0, combatHealth - amount);
        if (combatHealth <= 0) {
            combatHealth = 1;
            syncVanillaHealth();
            startDeathCinematic();
            return false;
        }
        syncVanillaHealth();
        checkPhase();
        return false;
    }

    public void syncVanillaHealth() {
        if (entity == null || !entity.isValid() || entity.isDead()) {
            return;
        }
        if (combatHealth <= 0) {
            return;
        }
        double vanillaMax = Math.max(1, AttributeUtil.vanillaMaxHealth(entity));
        double visual = Math.max(1.0, vanillaMax * (combatHealth / Math.max(1.0, combatMaxHealth)));
        visual = Math.min(vanillaMax, visual);
        try {
            if (Math.abs(entity.getHealth() - visual) > 0.05) {
                entity.setHealth(visual);
            }
        } catch (IllegalArgumentException ignored) {
            // another plugin changed max-health underneath us
        }
    }

    /**
     * @return {@code true} when a death cinematic finished and loot should be paid
     */
    public boolean tick() {
        guard.tick();
        if (script != null) {
            return tickScripted();
        }
        if (dragonDirector.isDying()) {
            ticksAlive++;
            tickDragon();
            return dragonDirector.tickDeath();
        }
        if (sparkyDirector.isDying()) {
            ticksAlive++;
            return sparkyDirector.tick();
        }
        if (frostboundDirector.isDying()) {
            ticksAlive++;
            return frostboundDirector.tick();
        }
        if (pathwardenDirector.isDying()) {
            ticksAlive++;
            return pathwardenDirector.tick();
        }
        if (eliteDirector.isDying()) {
            ticksAlive++;
            return eliteDirector.tick();
        }
        if (ashenSheathDirector.isDying()) {
            ticksAlive++;
            return ashenSheathDirector.tick();
        }
        if (hollowSunDirector.isDying()) {
            ticksAlive++;
            return hollowSunDirector.tick();
        }
        if (sovereignDirector.isDying()) {
            ticksAlive++;
            return sovereignDirector.tick();
        }
        if (signatureDirector.isDying()) {
            ticksAlive++;
            return signatureDirector.tick();
        }
        if (saintDirector.isDying()) {
            ticksAlive++;
            return saintDirector.tick();
        }
        if (eggDirector.isDying()) {
            ticksAlive++;
            return eggDirector.tick();
        }
        if (unbrokenDirector.isDying()) {
            ticksAlive++;
            return unbrokenDirector.tick();
        }
        if (worldEaterDirector.isDying()) {
            ticksAlive++;
            return worldEaterDirector.tick();
        }
        if (!isAlive()) {
            return false;
        }
        ticksAlive++;
        tickPhaseArmor();
        polishEntityState();
        rememberBodyLocation();
        if (entity != null && entity.getFireTicks() > 0) {
            entity.setFireTicks(0);
        }
        unstickIfNeeded();
        frostboundDirector.tick();
        pathwardenDirector.tick();
        eliteDirector.tick();
        ashenSheathDirector.tick();
        hollowSunDirector.tick();
        sovereignDirector.tick();
        sandboxDirector.tick();
        saintDirector.tick();
        eggDirector.tick();
        unbrokenDirector.tick();
        worldEaterDirector.tick();
        riteDirector.tick();
        if (ticksAlive == 20 || ticksAlive == 100) {
            SkeletonUtil.prepareBoss(entity);
            if (entity instanceof org.bukkit.entity.PiglinAbstract piglin) {
                piglin.setImmuneToZombification(true);
            }
        }
        if (isTransitioning()) {
            if (entity == null || !entity.isValid()) {
                return false;
            }
            tickTransition();
            keepInWater();
            tickLightningStorm();
            tickBlackHole();
            enforceLeash();
            return false;
        }
        if (!frostboundDirector.reflecting()) {
            tickSlam();
        }
        tickWaterChase();
        keepInWater();
        tickBoilingZones();
        tickDragon();
        tickLightningStorm();
        tickBlackHole();
        tickOverheat();
        tickIdleRegen();
        de.aetherion.bossengine.skill.t2.T2Mechanics.tickBurrow(this);
        checkPhase();
        tickTimerSkills();
        enforceLeash();
        return false;
    }

    /** Scripted bodies: the engine keeps HP, phases and bookkeeping; the script does everything else. */
    private boolean tickScripted() {
        if (script.isDying()) {
            ticksAlive++;
            return script.tick();
        }
        if (!isAlive()) {
            return false;
        }
        ticksAlive++;
        if (phaseArmorTicks > 0) {
            phaseArmorTicks--;
        }
        rememberBodyLocation();
        if (entity != null && entity.getFireTicks() > 0) {
            entity.setFireTicks(0);
        }
        boolean finished = script.tick();
        if (!finished && !script.isDying()) {
            checkPhase();
        }
        return finished;
    }

    private void tickIdleRegen() {
        if (ownsWorldEaterBody()) {
            return;
        }
        if (isCinematicDying() || isTransitioning() || isDamageBlocked()) {
            return;
        }
        if (combatHealth >= combatMaxHealth - 0.01) {
            return;
        }
        if (System.currentTimeMillis() - lastDamagedAtMs < IDLE_REGEN_AFTER_MS) {
            return;
        }
        healCombat(combatMaxHealth * IDLE_REGEN_PER_TICK);
    }

    public void armSlam(double radius, double damage) {
        if (entity == null) {
            return;
        }
        this.slamArmed = true;
        this.slamAirborne = !entity.isOnGround();
        this.slamTicks = 0;
        this.slamRadius = Math.max(1.5, radius);
        this.slamDamage = Math.max(1.0, scaleDamage(damage));
        drawSlamTelegraph(entity.getLocation());
        entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.85f, 0.45f);
        // Red: a slam can't be parried, roll out of the ring. It lands when he does (about a second).
        slamTell = guard.rollTell(22);
    }

    public boolean isSlamPending() {
        return slamArmed;
    }

    public void armOverheat(int ticks) {
        this.overheatTicks = Math.max(this.overheatTicks, Math.max(1, ticks));
    }

    public boolean isOverheated() {
        return overheatTicks > 0;
    }

    private void tickOverheat() {
        if (overheatTicks <= 0) {
            return;
        }
        overheatTicks--;
        de.aetherion.bossengine.skill.t2.T2Mechanics.tickFireTrail(this);
    }

    public void checkPhase() {
        if (!isAlive() || isTransitioning()) {
            return;
        }

        double percent = healthPercent();
        BossPhase next = template.phaseForHealth(percent).orElse(null);

        if (next == null || (currentPhase != null && currentPhase.getId().equals(next.getId()))) {
            return;
        }
        if (currentPhase != null && next.getHealthPercent() > currentPhase.getHealthPercent()) {
            return;
        }

        BossPhaseChangeEvent event = new BossPhaseChangeEvent(this, currentPhase, next);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        if (script != null) {
            forcePhase(next);
            return;
        }

        if (resolveTransition(next).isEnabled()) {
            beginTransition(next);
            return;
        }

        completePhase(next);
    }

    private BossPhase nextSequentialPhase() {
        List<BossPhase> phases = template.getPhases();
        if (phases == null || phases.isEmpty()) {
            return null;
        }
        double currentThreshold = currentPhase == null ? Double.POSITIVE_INFINITY : currentPhase.getHealthPercent();
        BossPhase next = null;
        for (BossPhase phase : phases) {
            if (phase.getHealthPercent() >= currentThreshold) {
                continue;
            }
            if (next == null || phase.getHealthPercent() > next.getHealthPercent()) {
                next = phase;
            }
        }
        return next;
    }

    private void beginTransition(BossPhase next) {
        if (isTransitioning() && pendingPhase != null && pendingPhase.getId().equals(next.getId())) {
            return;
        }
        pendingPhase = next;
        transitionTick = 0;
        runningTransition = resolveTransition(next);
        PhaseTransition transition = runningTransition;
        capturePhaseReturn();
        if (template != null && "sparky".equalsIgnoreCase(template.getId())) {
            de.aetherion.bossengine.skill.t2.T2Mechanics.clearPropsOfKind(this, "blast_core");
        }
        if (entity != null) {
            if (transition.isInvulnerable()) {
                entity.setInvulnerable(true);
            }
            if (transition.isFreezeAi() && entity instanceof Mob mob) {
                mob.setAI(false);
            }
            if (saintDirector.ownsTransition() || eggDirector.ownsTransition()
                    || unbrokenDirector.ownsTransition() || worldEaterDirector.ownsTransition()) {
                // Hanging Saint, Eggquelizer, the Unbroken and the World Eater stage their own transitions.
                return;
            }
            if (hollowSunDirector.isMine()) {
                hollowSunDirector.beginTransition(next);
            } else if (sovereignDirector.isMine()) {
                sovereignDirector.beginTransition(next);
            } else if (ashenSheathDirector.isAshen()) {
                // Cherry wood and leaves only. A bad shape must not play the shredder beacon.
                if (transition.getShape() == TransitionShape.CHERRY_TORNADO) {
                    entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_CHERRY_LEAVES_BREAK, 1.15f, 0.55f);
                    entity.getWorld().playSound(entity.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.7f, 1.45f);
                    entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_CHERRY_WOOD_STEP, 0.8f, 0.6f);
                } else {
                    entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_CHERRY_WOOD_STEP, 1.0f, 0.6f);
                    entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_CHERRY_LEAVES_BREAK, 1.05f, 0.7f);
                    entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 0.55f);
                }
            } else if (transition.getShape() == TransitionShape.HOVER_STORM) {
                // Walk phase keeps gravity/AI feel; lift starts once he reaches center.
                de.aetherion.bossengine.body.BossBody.glow(entity, true);
                entity.setFallDistance(0);
                if (entity instanceof Mob mob) {
                    mob.setAI(false);
                    mob.setAware(false);
                }
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_HOGLIN_ANGRY, 1.1f, 0.55f);
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, 1.1f, 0.55f);
                de.aetherion.bossengine.fx.CombatTheatrics.transitionStart(this, entity.getLocation());
            } else if (transition.getShape() == TransitionShape.INK_SPIN) {
                entity.setVelocity(new Vector(0, 0, 0));
                entity.setFallDistance(0);
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_SQUID_SQUIRT, 1.35f, 0.45f);
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.7f, 0.7f);
                de.aetherion.bossengine.fx.ShapeFx.puff(entity.getLocation(), Particle.SQUID_INK, 40, Math.max(1.1, 1.1), null);
            } else if (transition.getShape() == TransitionShape.FIRE_SPIRAL) {
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.9f, 0.7f);
                entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 0.6f);
            } else if (transition.getShape() == TransitionShape.LIGHTNING_STORM) {
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.85f, 0.5f);
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.18f, 1.15f);
            } else if (transition.getShape() == TransitionShape.BLACK_HOLE) {
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 0.45f);
                entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.7f, 0.55f);
            } else if (transition.getShape() == TransitionShape.VOID_TORNADO) {
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ENDERMAN_STARE, 1.2f, 0.55f);
                entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_PORTAL_TRIGGER, 0.85f, 0.6f);
            } else if (transition.getShape() == TransitionShape.BEAM_SPIN) {
                entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.15f, 0.55f);
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 0.7f);
            } else if (!de.aetherion.bossengine.fx.CombatTheatrics.transitionStart(this, entity.getLocation())) {
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.85f, 0.55f);
            }
        }
    }

    private void tickTransition() {
        PhaseTransition transition = runningTransition;
        if (transition == null) {
            transition = resolveTransition(pendingPhase);
            runningTransition = transition;
        }
        if (!transition.isEnabled()) {
            completePhase(pendingPhase);
            return;
        }
        transitionTick++;
        double progress = (double) transitionTick / Math.max(1, transition.getDurationTicks());
        if (saintDirector.ownsTransition() || eggDirector.ownsTransition()
                || unbrokenDirector.ownsTransition() || worldEaterDirector.ownsTransition()) {
            // Choreography runs inside the director's tick(); only the timer lives here.
        } else if (hollowSunDirector.isMine()) {
            // The director flies the body for the whole transition; no phase-return snap.
            hollowSunDirector.tickTransition(transitionTick, transition.getDurationTicks());
        } else if (sovereignDirector.isMine()) {
            sovereignDirector.tickTransition(transitionTick, transition.getDurationTicks());
        } else if (transition.getShape() == TransitionShape.HOVER_STORM) {
            tickHoverStorm(transition, progress);
            if (entity != null && de.aetherion.bossengine.instance.rite.RiteKit.owns(this)) {
                de.aetherion.bossengine.fx.CombatTheatrics.transitionPulse(this, entity.getLocation(), transitionTick, transition.getDurationTicks());
            }
        } else if (transition.getShape() == TransitionShape.INK_SPIN) {
            tickInkSpin(transition, progress);
        } else if (transition.getShape() == TransitionShape.FIRE_SPIRAL) {
            tickPhaseReturn(progress);
            dragonDirector.tickFireSpiral(transition, transitionTick, transition.getDurationTicks());
        } else if (transition.getShape() == TransitionShape.LIGHTNING_STORM) {
            tickPhaseReturn(progress);
            dragonDirector.tickLightningCharge(transition, transitionTick, transition.getDurationTicks());
        } else if (transition.getShape() == TransitionShape.BLACK_HOLE) {
            tickPhaseReturn(progress);
            dragonDirector.tickBlackHole(transition, transitionTick, transition.getDurationTicks());
        } else if (ashenSheathDirector.isAshen()) {
            // Ashen Sheath never falls through to the crystal beams or the portal tornado.
            tickPhaseReturn(progress);
            if (transition.getShape() == TransitionShape.CHERRY_TORNADO) {
                ashenSheathDirector.tickCherryTornado(hazardFocus(transitionTick <= 1), transitionTick, transition.getDurationTicks());
            } else {
                ashenSheathDirector.tickPetalDraw(hazardFocus(transitionTick <= 1), transitionTick, transition.getDurationTicks());
            }
        } else if (transition.getShape() == TransitionShape.VOID_TORNADO) {
            tickPhaseReturn(progress);
            spectacles.tickVoidTornado(transition, transitionTick, transition.getDurationTicks());
        } else if (transition.getShape() == TransitionShape.BEAM_SPIN) {
            tickPhaseReturn(progress);
            spectacles.tickBeamSpin(transition, transitionTick, transition.getDurationTicks());
        } else {
            tickPhaseReturn(progress);
            if (!de.aetherion.bossengine.instance.rite.RiteKit.owns(this)) {
                drawTransition(transition, progress);
            }
            if (entity != null) {
                de.aetherion.bossengine.fx.CombatTheatrics.transitionPulse(this, entity.getLocation(), transitionTick, transition.getDurationTicks());
            }
        }
        if (transitionTick >= transition.getDurationTicks()) {
            if (transition.getShape() == TransitionShape.HOVER_STORM) {
                finishHoverStorm(transition);
            }
            if (entity != null) {
                de.aetherion.bossengine.fx.CombatTheatrics.transitionEnd(this, entity.getLocation());
            }
            spectacles.finish();
            ashenSheathDirector.clearLeafTornado();
            hollowSunDirector.finishTransition();
            sovereignDirector.finishTransition();
            explodeTransition(transition);
            completePhase(pendingPhase);
        }
    }

    private void completePhase(BossPhase phase) {
        PhaseTransition finished = runningTransition;
        if (entity != null) {
            entity.setInvulnerable(true);
            if (!(entity instanceof org.bukkit.entity.EnderDragon)) {
                entity.setGravity(true);
            }
            de.aetherion.bossengine.body.BossBody.glow(entity, template.getOptions().isGlowing());
            if (entity instanceof Mob mob) {
                mob.setAI(true);
            }
            if (isTransitioning()) {
                if (finished == null || !finished.isExplode()) {
                    if (!(entity instanceof org.bukkit.entity.EnderDragon) && !hollowSunDirector.isMine() && !sovereignDirector.isMine() && !ownsWorldEaterBody()) {
                        entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1.2f, 0.55f);
                    }
                }
            }
        }
        pendingPhase = null;
        transitionTick = -1;
        runningTransition = null;
        phaseReturnFrom = null;
        phaseArmorTicks = 20;
        forcePhase(phase);
        firePhaseSkills();
    }

    private PhaseTransition resolveTransition(BossPhase phase) {
        if (phase == null) {
            return PhaseTransition.none();
        }
        PhaseTransition configured = phase.getTransition();
        if (configured != null && configured.isEnabled()) {
            return configured;
        }
        if (phase.getHealthPercent() < 99.9) {
            return PhaseTransition.guard();
        }
        return PhaseTransition.none();
    }

    private void tickPhaseArmor() {
        if (phaseArmorTicks <= 0) {
            return;
        }
        phaseArmorTicks--;
        if (phaseArmorTicks == 0 && entity != null && entity.isValid() && !isTransitioning()) {
            entity.setInvulnerable(false);
        }
    }

    private void firePhaseSkills() {
        if (currentPhase != null && currentPhase.getHealthPercent() >= 100.0) {
            return;
        }
        if (plugin instanceof de.aetherion.bossengine.BossEngine engine) {
            engine.getBossManager().getSkillManager().execute(this, SkillTrigger.ON_PHASE);
        }
    }

    private void drawTransition(PhaseTransition transition, double progress) {
        if (entity == null) {
            return;
        }
        double radius = transition.getStartRadius()
                + (transition.getEndRadius() - transition.getStartRadius()) * Math.min(1.0, progress);
        if (transition.getShape() == TransitionShape.SPHERE) {
            drawSphere(transition, radius);
            return;
        }
        drawCircle(transition, radius);
    }

    private void drawCircle(PhaseTransition transition, double radius) {
        Location center = entity.getLocation().clone().add(0, transition.getHeight(), 0);
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int points = transition.getPoints();
        Particle particle = transition.getParticle();
        Particle extra = transition.getExtraParticle();
        if (de.aetherion.bossengine.fx.ShapeFx.ring(center, particle, radius)) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2 * i) / points;
            double x = center.getX() + Math.cos(angle) * radius;
            double z = center.getZ() + Math.sin(angle) * radius;
            de.aetherion.core.api.Vfx.puff(new org.bukkit.Location(world, x, center.getY(), z), particle, 2, 0.05);
            if (extra != null) {
                de.aetherion.core.api.Vfx.puff(new org.bukkit.Location(world, x, center.getY() + 0.35, z), extra, 1, 0.0);
            }
        }
    }

    private void drawSphere(PhaseTransition transition, double radius) {
        Location center = entity.getLocation().clone().add(0, entity.getHeight() * 0.5, 0);
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int points = transition.getPoints();
        Particle particle = transition.getParticle();
        Particle extra = transition.getExtraParticle();
        // A sphere of light: an orb at the core and a ring held round the waist, not a cloud of dots.
        if (de.aetherion.bossengine.fx.ShapeFx.ring(entity.getLocation().add(0, 0.1, 0), particle, radius)) {
            if (transitionTick % 6 == 0) {
                de.aetherion.core.api.Vfx.orb(center, null, de.aetherion.bossengine.fx.ShapeFx.tint(particle), radius * 1.4, 8);
            }
            return;
        }
        double phi = Math.PI * (3.0 - Math.sqrt(5.0));
        int last = Math.max(2, points);
        for (int i = 0; i < last; i++) {
            double y = 1.0 - (i / (double) (last - 1)) * 2.0;
            double ring = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double theta = phi * i;
            double x = center.getX() + Math.cos(theta) * ring * radius;
            double py = center.getY() + y * radius;
            double z = center.getZ() + Math.sin(theta) * ring * radius;
            de.aetherion.core.api.Vfx.puff(new org.bukkit.Location(world, x, py, z), particle, 2, 0.0);
            if (extra != null) {
                de.aetherion.core.api.Vfx.puff(new org.bukkit.Location(world, x, py, z), extra, 1, 0.0);
            }
        }
    }

    private void explodeTransition(PhaseTransition transition) {
        if (entity == null || transition == null || !transition.isExplode()) {
            return;
        }
        Location center = entity.getLocation().clone().add(0, entity.getHeight() * 0.5, 0);
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        boolean blossoms = transition.getShape() == TransitionShape.CHERRY_TORNADO;
        de.aetherion.bossengine.instance.rite.RiteKit kit = de.aetherion.bossengine.instance.rite.RiteKit.of(this);
        boolean quiet = kit != null;
        if (kit != null) {
            kit.transitionBlast(entity.getLocation(), transition.getExplodeRadius());
        } else {
            world.playSound(center, blossoms ? Sound.ITEM_TRIDENT_THUNDER : Sound.ENTITY_GENERIC_EXPLODE, 1.05f, blossoms ? 1.35f : 0.7f);
            world.playSound(center, blossoms ? Sound.BLOCK_CHERRY_LEAVES_BREAK : Sound.BLOCK_ANVIL_LAND, 1.15f, blossoms ? 0.5f : 0.65f);
            world.playSound(center, blossoms ? Sound.ENTITY_PLAYER_ATTACK_SWEEP : Sound.ITEM_FIRECHARGE_USE, 1.2f, blossoms ? 0.45f : 0.55f);
            if (de.aetherion.core.api.Vfx.burst(center, blossoms ? org.bukkit.Color.fromRGB(0xFFB7D9) : org.bukkit.Color.fromRGB(0xFFC070), 4.2, 12)) {
                if (!quiet && !blossoms) {
                    de.aetherion.core.api.Vfx.wave(entity.getLocation().add(0, 0.05, 0), org.bukkit.Color.fromRGB(0xFF7A2A), transition.getExplodeRadius(), 14);
                }
                if (blossoms) {
                    de.aetherion.bossengine.fx.ShapeFx.puff(center, Particle.CHERRY_LEAVES, 30, Math.max(1.3, 1.3), null);
                }
            } else {
                de.aetherion.bossengine.fx.ShapeFx.puff(center, Particle.EXPLOSION_EMITTER, 1, Math.max(0, 0), null);
            }
            if (de.aetherion.core.api.Vfx.active()) {
                // drawn above
            } else if (blossoms) {
                de.aetherion.bossengine.fx.ShapeFx.puff(center, Particle.CHERRY_LEAVES, 80, Math.max(1.3, 1.3), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(center.clone().add(0, 1.6, 0), Particle.CHERRY_LEAVES, 36, Math.max(0.6, 0.6), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(center, Particle.FLASH, 1, Math.max(0, 0), null);
            } else if (!quiet) {
                de.aetherion.bossengine.fx.ShapeFx.puff(center, Particle.FLAME, 90, Math.max(1.1, 1.1), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(center, Particle.LAVA, 28, Math.max(0.9, 0.9), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(center, Particle.ELECTRIC_SPARK, 40, Math.max(1.4, 1.4), null);
            }
        }

        double radius = transition.getExplodeRadius();
        if (!quiet) {
            drawShockwaveRing(center, radius, transition.getParticle());
        }
        double damage = scaleDamage(transition.getExplodeDamage());
        double knockback = transition.getExplodeKnockback();
        double radiusSq = radius * radius;
        for (Player player : world.getPlayers()) {
            if (!isVulnerablePlayer(player)) {
                continue;
            }
            if (player.getLocation().distanceSquared(center) > radiusSq) {
                continue;
            }
            if (damage > 0) {
                BossHits.peril(player, entity, damage);
            }
            if (knockback <= 0) {
                continue;
            }
            Vector away = player.getLocation().toVector().subtract(center.toVector());
            if (away.lengthSquared() < 0.0001) {
                away = new Vector(0, 0.45, 0);
            } else {
                away.normalize().multiply(knockback);
                away.setY(Math.max(0.35, away.getY()));
            }
            player.setVelocity(player.getVelocity().add(away));
        }
    }

    private void tickHoverStorm(PhaseTransition transition, double progress) {
        if (entity == null || spawnLocation == null) {
            return;
        }
        World world = spawnLocation.getWorld();
        if (world == null) {
            return;
        }

        Location center = standLocation(spawnLocation.clone());
        double hover = Math.max(3.5, transition.getHoverHeight());
        double distSq = horizontalDistanceSquared(entity.getLocation(), center);
        boolean atCenter = distSq <= 2.8 * 2.8;
        boolean walking = progress < 0.38 && !atCenter;

        if (walking) {
            Vector to = center.toVector().subtract(entity.getLocation().toVector());
            to.setY(0);
            if (to.lengthSquared() > 0.01) {
                // Fast charge to mid — readable run, not a blink.
                Vector step = to.normalize().multiply(0.52);
                step.setY(Math.max(-0.1, Math.min(0.28, center.getY() - entity.getLocation().getY())));
                entity.setGravity(true);
                entity.setVelocity(step);
            }
            Location feet = entity.getLocation();
            de.aetherion.bossengine.instance.rite.RiteKit walker = de.aetherion.bossengine.instance.rite.RiteKit.of(this);
            if (walker != null) {
                walker.bodyHold("spread", 16);
                walker.stormWalk(feet, transitionTick);
            } else if (de.aetherion.core.api.Vfx.active()) {
                if (transitionTick % 3 == 0) {
                    de.aetherion.core.api.Vfx.wave(feet.clone().add(0, 0.05, 0), de.aetherion.bossengine.fx.ShapeFx.PALE, 1.2, 8);
                }
            } else {
                de.aetherion.bossengine.fx.ShapeFx.puff(feet, Particle.CLOUD, 4, Math.max(0.25, 0.25), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(feet.clone().add(0, 0.4, 0), Particle.CRIT, 3, Math.max(0.2, 0.2), null);
            }
            if (transitionTick % 8 == 0) {
                world.playSound(feet, Sound.ENTITY_PIGLIN_BRUTE_AMBIENT, 0.7f, 0.55f);
            }
            return;
        }

        boolean slamming = progress >= 0.82;
        Location dest = center.clone();
        if (entity != null) {
            dest.setYaw(entity.getLocation().getYaw());
        }

        if (!slamming) {
            if (entity.hasGravity()) {
                entity.setGravity(false);
                world.playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.9f, 0.7f);
            }
            double riseProgress = Math.min(1.0, Math.max(0.0, (progress - 0.38) / 0.12));
            if (atCenter && progress < 0.38) {
                riseProgress = Math.min(1.0, transitionTick / 12.0);
            }
            double bob = Math.sin(progress * Math.PI * 8.0) * 0.65 * riseProgress;
            dest.add(0, hover * riseProgress + bob, 0);
            entity.setVelocity(new Vector(0, 0, 0));
            Location hoverDest = dest.clone();
            runInternalTeleport(() -> entity.teleport(hoverDest));
            entity.setFallDistance(0);

            Location aura = dest.clone().add(0, entity.getHeight() * 0.55, 0);
            if (!de.aetherion.bossengine.instance.rite.RiteKit.owns(this)) {
                if (de.aetherion.core.api.Vfx.active()) {
                    // storm halo: the ground ring under him stays lit, arcs crackle off his body
                    de.aetherion.bossengine.fx.ShapeFx.ring(center.clone().add(0, 0.1, 0), de.aetherion.bossengine.fx.ShapeFx.SOUL, Math.max(2.0, transition.getUnderRadius()));
                    if (transitionTick % 6 == 0) {
                        java.util.concurrent.ThreadLocalRandom rng = java.util.concurrent.ThreadLocalRandom.current();
                        de.aetherion.core.api.Vfx.bolt(aura, aura.clone().add(rng.nextDouble(-2.2, 2.2), rng.nextDouble(-1.6, 1.0), rng.nextDouble(-2.2, 2.2)),
                                de.aetherion.bossengine.fx.ShapeFx.SPARK, 5);
                    }
                } else {
                    de.aetherion.bossengine.fx.ShapeFx.puff(aura, Particle.ELECTRIC_SPARK, 10, Math.max(0.55, 0.55), null);
                    de.aetherion.bossengine.fx.ShapeFx.puff(aura, Particle.END_ROD, 3, Math.max(0.35, 0.35), null);
                    de.aetherion.bossengine.fx.ShapeFx.puff(dest.clone().add(0, 0.2, 0), Particle.SOUL_FIRE_FLAME, 4, Math.max(0.4, 0.4), null);
                }
            }

            int hoverStart = Math.max(1, (int) Math.round(transition.getDurationTicks() * 0.38));
            int hoverEnd = Math.max(hoverStart + 8, (int) Math.round(transition.getDurationTicks() * 0.82));
            int bolts = Math.max(2, transition.getLightningCount());
            for (int i = 1; i <= bolts; i++) {
                int strikeTick = hoverStart + Math.max(4, (hoverEnd - hoverStart) * i / (bolts + 1));
                if (transitionTick == strikeTick) {
                    strikeHoverLightning(dest);
                }
            }
            if (transitionTick % 10 == 0) {
                damagePlayersUnder(transition);
            }
            return;
        }

        double slamProgress = Math.min(1.0, (progress - 0.82) / 0.18);
        double eased = slamProgress * slamProgress;
        dest.add(0, Math.max(0.05, hover * (1.0 - eased)), 0);
        Location slamDest = dest;
        runInternalTeleport(() -> entity.teleport(slamDest));
        entity.setVelocity(new Vector(0, -1.9, 0));
        entity.setFallDistance(0);
        if (!de.aetherion.core.api.Vfx.active()) {
            de.aetherion.bossengine.fx.ShapeFx.puff(dest, Particle.CLOUD, 8, Math.max(0.45, 0.45), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(dest, Particle.CRIT, 6, Math.max(0.3, 0.3), null);
        }
        if (slamProgress > 0.7) {
            world.playSound(dest, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.55f, 0.45f);
        }
    }

    private Location hoverAnchor() {
        // Storm always resolves on the arena center after the run-in.
        Location base = standLocation(spawnLocation.clone());
        if (entity != null) {
            base.setYaw(entity.getLocation().getYaw());
            base.setPitch(0);
        }
        return base;
    }

    private void strikeHoverLightning(Location dest) {
        World world = dest.getWorld();
        if (world == null) {
            return;
        }
        Location bolt = dest.clone().add(0, entity.getHeight() * 0.2, 0);
        de.aetherion.bossengine.instance.rite.RiteKit kit = de.aetherion.bossengine.instance.rite.RiteKit.of(this);
        if (kit != null) {
            kit.stormStrike(bolt);
            entity.setFireTicks(0);
            return;
        }
        world.strikeLightningEffect(bolt);
        world.playSound(bolt, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.15f, 0.85f);
        world.playSound(bolt, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.05f, 0.7f);
        if (de.aetherion.core.api.Vfx.burst(bolt.clone().add(0, 1.0, 0), de.aetherion.bossengine.fx.ShapeFx.SPARK, 3.0, 10)) {
            de.aetherion.core.api.Vfx.wave(dest.clone().add(0, 0.05, 0), de.aetherion.bossengine.fx.ShapeFx.SOUL, 3.0, 12);
        } else {
            de.aetherion.bossengine.fx.ShapeFx.puff(bolt, Particle.FLASH, 1, Math.max(0, 0), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(bolt, Particle.ELECTRIC_SPARK, 28, Math.max(0.7, 0.7), null);
        }
        de.aetherion.bossengine.body.BossBody.glow(entity, true);
        entity.setFireTicks(0);
    }

    private void damagePlayersUnder(PhaseTransition transition) {
        if (entity == null) {
            return;
        }
        World world = entity.getWorld();
        double radius = transition.getUnderRadius();
        double radiusSq = radius * radius;
        double damage = scaleDamage(transition.getUnderDamage());
        if (damage <= 0) {
            return;
        }
        Location origin = entity.getLocation();
        for (Player player : world.getPlayers()) {
            if (!isVulnerablePlayer(player)) {
                continue;
            }
            Location at = player.getLocation();
            double dx = at.getX() - origin.getX();
            double dz = at.getZ() - origin.getZ();
            if (dx * dx + dz * dz > radiusSq) {
                continue;
            }
            if (at.getY() > origin.getY() + 0.4) {
                continue;
            }
            BossHits.peril(player, entity, damage);
        }
    }

    private void finishHoverStorm(PhaseTransition transition) {
        if (entity == null || spawnLocation == null) {
            return;
        }
        entity.setGravity(true);
        Location land = hoverAnchor();
        runInternalTeleport(() -> entity.teleport(land));
        entity.setVelocity(new Vector(0, 0, 0));
        entity.setFallDistance(0);
        de.aetherion.bossengine.body.BossBody.glow(entity, template.getOptions().isGlowing());
        entity.getWorld().playSound(land, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.55f);
        entity.getWorld().playSound(land, Sound.BLOCK_ANVIL_LAND, 1.35f, 0.55f);
        if (transition != null && de.aetherion.core.api.Vfx.burst(land.clone().add(0, 0.8, 0), de.aetherion.bossengine.fx.ShapeFx.PALE, 3.6, 12)) {
            de.aetherion.core.api.Vfx.wave(land.clone().add(0, 0.05, 0), de.aetherion.bossengine.fx.ShapeFx.PALE, Math.max(3.5, transition.getUnderRadius() + 1.0), 14);
            de.aetherion.core.api.Vfx.chips(land, land.clone().add(0, -1, 0).getBlock().getBlockData(), 10, 1.6);
        } else if (transition != null) {
            de.aetherion.bossengine.fx.ShapeFx.puff(land.clone().add(0, 0.4, 0), Particle.EXPLOSION_EMITTER, 1, Math.max(0, 0), null);
        }
    }

    private void tickSlam() {
        if (!slamArmed || entity == null) {
            return;
        }
        slamTicks++;
        if (slamTicks % 4 == 0) {
            drawSlamTelegraph(entity.getLocation());
        }
        if (!slamAirborne) {
            if (!entity.isOnGround()) {
                slamAirborne = true;
            } else if (slamTicks == 6) {
                Vector nudge = entity.getVelocity().clone();
                nudge.setY(Math.max(0.72, nudge.getY() + 0.55));
                entity.setVelocity(nudge);
                entity.setFallDistance(0);
            } else if (slamTicks >= 24) {
                performSlam();
            }
            return;
        }
        if (entity.isOnGround()) {
            performSlam();
        } else if (slamTicks >= 70) {
            performSlam();
        }
    }

    private void performSlam() {
        slamArmed = false;
        slamAirborne = false;
        slamTicks = 0;
        if (entity == null || !entity.isValid()) {
            return;
        }
        entity.setFallDistance(0);
        if (slamTell != null) {
            slamTell.landIn(0);
            slamTell = null;
        }
        Location center = entity.getLocation();
        World world = center.getWorld();
        if (world == null) {
            return;
        }

        de.aetherion.bossengine.instance.rite.RiteKit kit = de.aetherion.bossengine.instance.rite.RiteKit.of(this);
        if (kit != null) {
            kit.bodyMove("slam", 14);
            kit.slam(center, slamRadius);
        } else {
            de.aetherion.bossengine.fx.CombatTheatrics.slam(this, center);
        }
        double radiusSq = slamRadius * slamRadius;
        for (Player player : world.getPlayers()) {
            if (!isVulnerablePlayer(player)) {
                continue;
            }
            if (player.getLocation().distanceSquared(center) > radiusSq) {
                continue;
            }
            BossHits.peril(player, entity, slamDamage);
            Vector away = player.getLocation().toVector().subtract(center.toVector());
            if (away.lengthSquared() < 0.0001) {
                away = new Vector(0, 0.45, 0);
            } else {
                away.normalize().multiply(0.55);
                away.setY(Math.max(0.32, away.getY()));
            }
            player.setVelocity(player.getVelocity().add(away));
        }
    }

    /** Last tick a display telegraph went down (the particle rim is redrawn every call). */
    private long vfxTelegraphTick = Long.MIN_VALUE;

    private void drawSlamTelegraph(Location center) {
        if (center == null || center.getWorld() == null || slamRadius <= 0) {
            return;
        }
        de.aetherion.bossengine.instance.rite.RiteKit kit = de.aetherion.bossengine.instance.rite.RiteKit.of(this);
        if (kit != null) {
            kit.slamTell(center, slamRadius);
            return;
        }
        long nowTick = org.bukkit.Bukkit.getCurrentTick();
        if (nowTick - vfxTelegraphTick >= 16) {
            vfxTelegraphTick = nowTick;
            de.aetherion.core.api.Vfx.telegraph(center, slamRadius, 16, org.bukkit.Color.fromRGB(0xFF3B2F));
            de.aetherion.core.api.Vfx.sound(center, de.aetherion.core.api.Vfx.BOSS_TELEGRAPH,
                    org.bukkit.SoundCategory.MASTER, 1.0f, 1.0f);
        }
        World world = center.getWorld();
        if (de.aetherion.core.api.Vfx.active()) {
            return;
        }
        int points = Math.max(20, (int) (slamRadius * 8));
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2 * i) / points;
            Location rim = center.clone().add(Math.cos(angle) * slamRadius, 0.12, Math.sin(angle) * slamRadius);
            de.aetherion.bossengine.fx.ShapeFx.puff(rim, Particle.CRIT, 1, Math.max(0, 0), null);
            if (i % 3 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(rim, Particle.SMOKE, 1, Math.max(0, 0), null);
            }
        }
    }

    private void drawShockwaveRing(Location center, double radius, Particle particle) {
        World world = center.getWorld();
        if (world == null || radius <= 0) {
            return;
        }
        de.aetherion.core.api.Vfx.ring(center, org.bukkit.Color.fromRGB(0xFFB15A), radius, 12);
        de.aetherion.core.api.Vfx.sound(center, de.aetherion.core.api.Vfx.BOSS_IMPACT,
                org.bukkit.SoundCategory.MASTER, 1.2f, 1.0f);
        if (de.aetherion.core.api.Vfx.wave(center.clone().add(0, 0.05, 0), de.aetherion.bossengine.fx.ShapeFx.tint(particle == null ? Particle.CLOUD : particle), radius, 14)) {
            return;
        }
        Particle ring = particle == null ? Particle.CLOUD : particle;
        int rings = 5;
        for (int r = 1; r <= rings; r++) {
            double rad = radius * (r / (double) rings);
            int points = Math.max(18, (int) (rad * 5.5));
            for (int i = 0; i < points; i++) {
                double angle = (Math.PI * 2 * i) / points;
                double x = center.getX() + Math.cos(angle) * rad;
                double z = center.getZ() + Math.sin(angle) * rad;
                double y = center.getY() + 0.12;
                de.aetherion.core.api.Vfx.puff(new org.bukkit.Location(world, x, y, z), ring, 1, 0.0);
                de.aetherion.core.api.Vfx.puff(new org.bukkit.Location(world, x, y + 0.2, z), Particle.ELECTRIC_SPARK, 1, 0.0);
                if (r == rings) {
                    de.aetherion.core.api.Vfx.puff(new org.bukkit.Location(world, x, y, z), Particle.CLOUD, 1, 0.0);
                }
            }
        }
    }

    private boolean isVulnerablePlayer(Player player) {
        return player != null
                && player.isValid()
                && !player.isDead()
                && player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR;
    }

    public boolean isCombatTarget(Player player) {
        return isVulnerablePlayer(player);
    }

    public void launchInk(
            Vector direction,
            double speed,
            double damage,
            int blindTicks,
            int slowTicks,
            int poisonTicks
    ) {
        if (entity == null || !entity.isValid() || direction == null || direction.lengthSquared() < 0.0001) {
            return;
        }
        Vector velocity = direction.clone().normalize().multiply(Math.max(0.4, speed));
        Snowball blob = entity.launchProjectile(Snowball.class, velocity);
        blob.setShooter(entity);
        blob.setGravity(true);
        blob.setItem(new ItemStack(Material.INK_SAC));
        blob.getPersistentDataContainer().set(keys.inkDamageKey(), PersistentDataType.DOUBLE, Math.max(1.0, scaleDamage(damage)));
        blob.getPersistentDataContainer().set(keys.inkBlindKey(), PersistentDataType.INTEGER, Math.max(0, blindTicks));
        blob.getPersistentDataContainer().set(keys.inkSlowKey(), PersistentDataType.INTEGER, Math.max(0, slowTicks));
        blob.getPersistentDataContainer().set(keys.inkPoisonKey(), PersistentDataType.INTEGER, Math.max(0, poisonTicks));

        Location from = entity.getEyeLocation();
        World world = from.getWorld();
        if (world != null) {
            world.playSound(from, Sound.ENTITY_SQUID_SQUIRT, 0.85f, 0.85f);
            de.aetherion.bossengine.fx.ShapeFx.puff(from, Particle.SQUID_INK, 5, Math.max(0.12, 0.12), null);
        }
    }

    public void spawnBoilingClusters(int amount, double radius, double spread, double percentPerSecond) {
        boilingZones.clear();
        Location origin = spawnLocation.clone();
        World world = origin.getWorld();
        if (world == null) {
            return;
        }
        world.playSound(origin, Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.4f, 0.55f);
        world.playSound(origin, Sound.ENTITY_GENERIC_SPLASH, 1.1f, 0.6f);
        for (int i = 0; i < amount; i++) {
            Location spot = findBoilingSpot(origin, spread, i, amount);
            boilingZones.add(new BoilingZone(spot, radius, percentPerSecond));
            de.aetherion.bossengine.fx.ShapeFx.puff(spot, Particle.SPLASH, 18, Math.max(0.6, 0.6), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(spot, Particle.BUBBLE_COLUMN_UP, 12, Math.max(0.4, 0.4), null);
        }
    }

    public void clearBoilingZones() {
        boilingZones.clear();
    }

    private void tickInkSpin(PhaseTransition transition, double progress) {
        if (entity == null || spawnLocation == null) {
            return;
        }
        Location hold = blendTowardSpawn(progress, 0.35);
        if (hold == null) {
            hold = spawnLocation.clone();
        }
        hold.setYaw((entity.getLocation().getYaw() + 11f) % 360f);
        hold.setPitch(12f);
        Location inkHold = hold;
        runInternalTeleport(() -> entity.teleport(inkHold));
        entity.setVelocity(new Vector(0, 0, 0));
        entity.setFallDistance(0);

        World world = hold.getWorld();
        if (world != null) {
            de.aetherion.bossengine.fx.ShapeFx.puff(hold.clone().add(0, entity.getHeight() * 0.45, 0), Particle.SQUID_INK, 8, Math.max(0.7, 0.7), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(hold, Particle.BUBBLE, 6, Math.max(0.8, 0.8), null);
        }

        int interval = Math.max(2, transition.getLightningCount() > 0 ? transition.getLightningCount() : 4);
        if (transitionTick % interval != 0) {
            return;
        }
        int bursts = Math.max(3, transition.getPoints() / 8);
        double damage = transition.getUnderDamage() > 0 ? transition.getUnderDamage() : 14.0;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Player nearest = nearestVulnerablePlayer(32);
        for (int i = 0; i < bursts; i++) {
            Vector direction;
            if (i == 0 && nearest != null) {
                direction = nearest.getEyeLocation().toVector().subtract(entity.getEyeLocation().toVector());
            } else {
                direction = new Vector(
                        random.nextDouble(-1.0, 1.0),
                        random.nextDouble(-0.5, 0.12),
                        random.nextDouble(-1.0, 1.0)
                );
            }
            if (direction.lengthSquared() < 0.01) {
                continue;
            }
            launchInk(direction, 1.12, damage, 45, 55, 50);
        }
    }

    private void tickWaterChase() {
        if (!(entity instanceof Squid) || entity instanceof Mob mob && !mob.hasAI()) {
            return;
        }
        Player target = nearestVulnerablePlayer(28);
        if (target == null) {
            return;
        }
        if (entity instanceof Mob mob) {
            mob.setTarget(target);
        }
        Vector to = target.getLocation().toVector().subtract(entity.getLocation().toVector());
        if (to.lengthSquared() < 0.04) {
            return;
        }
        to.normalize().multiply(0.16);
        Location probe = entity.getLocation().clone().add(0, to.getY(), 0);
        if (!isWaterBlock(probe) && !isWaterBlock(probe.clone().add(0, -0.4, 0))) {
            to.setY(0);
            if (to.lengthSquared() < 0.0001) {
                return;
            }
            to.normalize().multiply(0.16);
        } else {
            to.setY(to.getY() * 0.35);
        }
        entity.setVelocity(entity.getVelocity().multiply(0.4).add(to));
        Location look = entity.getLocation();
        look.setDirection(to);
        entity.setRotation(look.getYaw(), look.getPitch());
    }

    private void keepInWater() {
        if (!(entity instanceof Squid) || spawnLocation == null) {
            return;
        }
        Location loc = entity.getLocation();
        if (isWaterBlock(loc) || isWaterBlock(loc.clone().add(0, -0.5, 0))) {
            if (!isWaterBlock(loc.clone().add(0, 0.7, 0)) && entity.getVelocity().getY() > 0.04) {
                entity.setVelocity(entity.getVelocity().setY(Math.min(0.02, entity.getVelocity().getY())));
            }
            return;
        }
        Location water = findWaterNear(loc);
        if (water == null) {
            water = findWaterNear(spawnLocation);
        }
        if (water == null) {
            water = spawnLocation.clone();
        }
        entity.teleport(water);
        entity.setVelocity(new Vector(0, -0.05, 0));
        entity.setFallDistance(0);
    }

    private Location findWaterNear(Location origin) {
        World world = origin.getWorld();
        if (world == null) {
            return null;
        }
        int ox = origin.getBlockX();
        int oy = origin.getBlockY();
        int oz = origin.getBlockZ();
        for (int r = 0; r <= 6; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    for (int dy = 3; dy >= -4; dy--) {
                        Block block = world.getBlockAt(ox + dx, oy + dy, oz + dz);
                        if (isWaterMaterial(block.getType()) && isWaterMaterial(block.getRelative(0, 1, 0).getType())) {
                            return block.getLocation().add(0.5, 0.4, 0.5);
                        }
                    }
                }
            }
        }
        return null;
    }

    private boolean isWaterBlock(Location location) {
        return location != null && location.getWorld() != null && isWaterMaterial(location.getBlock().getType());
    }

    private boolean isWaterMaterial(Material type) {
        return type == Material.WATER
                || type == Material.BUBBLE_COLUMN
                || type == Material.KELP
                || type == Material.KELP_PLANT
                || type == Material.SEAGRASS
                || type == Material.TALL_SEAGRASS;
    }

    private void tickDragon() {
        dragonDirector.tick();
    }

    public static boolean stormBoltActive() {
        return STORM_BOLT_SOURCE.get() != null;
    }

    public static BossInstance stormBoltSource() {
        return STORM_BOLT_SOURCE.get();
    }

    public static Double stormBoltDamage() {
        return STORM_BOLT_DAMAGE.get();
    }

    public void strikeStormBolt(Location loc, double damage) {
        if (loc == null || loc.getWorld() == null) {
            return;
        }
        World world = loc.getWorld();
        Location strike = loc.clone();
        double power = Math.max(2.0, scaleDamage(damage));
        STORM_BOLT_SOURCE.set(this);
        STORM_BOLT_DAMAGE.set(power);
        LightningStrike bolt;
        try {
            bolt = world.strikeLightningEffect(strike);
            bolt.setSilent(true);
            keys.tagStormBolt(bolt);
        } finally {
            STORM_BOLT_SOURCE.remove();
            STORM_BOLT_DAMAGE.remove();
        }
        world.playSound(strike, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 1.55f, 1.25f);
        world.playSound(strike, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.WEATHER, 0.45f, 1.05f);
        double hitSq = 3.5 * 3.5;
        for (Player player : world.getPlayers()) {
            if (!isVulnerablePlayer(player)) {
                continue;
            }
            if (player.getLocation().distanceSquared(strike) > hitSq) {
                continue;
            }
            BossHits.peril(player, entity, power);
        }
    }

    public void startLightningStorm(double radius, double damage) {
        this.lightningStormActive = true;
        this.lightningStormRadius = Math.max(8.0, radius);
        this.lightningStormDamage = Math.max(2.0, damage);
        if (hazardFocus == null) {
            hazardFocus(true);
        }
    }

    public void startBlackHole(double radius, double killRadius) {
        this.blackHoleActive = true;
        this.blackHoleRadius = Math.max(8.0, radius);
        this.blackHoleKillRadius = Math.max(1.4, killRadius);
        if (hazardFocus == null) {
            hazardFocus(true);
        }
    }

    public void healCombat(double amount) {
        if (!isAlive() || amount <= 0) {
            return;
        }
        combatHealth = Math.min(combatMaxHealth, combatHealth + amount);
        syncVanillaHealth();
    }

    private void tickLightningStorm() {
        Location origin = hazardFocus();
        if (!lightningStormActive || origin == null || origin.getWorld() == null) {
            return;
        }
        if (ticksAlive % 14 != 0) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int bolts = 2;
        for (int i = 0; i < bolts; i++) {
            double dist = random.nextDouble() * lightningStormRadius;
            double yaw = random.nextDouble() * Math.PI * 2;
            Location bolt = origin.clone().add(Math.cos(yaw) * dist, 0.2, Math.sin(yaw) * dist);
            strikeStormBolt(bolt, lightningStormDamage);
        }
    }

    private void tickBlackHole() {
        Location origin = hazardFocus();
        if (!blackHoleActive || origin == null || origin.getWorld() == null) {
            return;
        }
        World world = origin.getWorld();
        Location core = origin.clone().add(0, 1.15, 0);
        if (ticksAlive % 2 == 0) {
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.SQUID_INK, 6, Math.max(0.45, 0.45), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.PORTAL, 10, Math.max(0.7, 0.7), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.REVERSE_PORTAL, 4, Math.max(0.25, 0.25), null);
        }
        if (ticksAlive % 16 == 0) {
            world.playSound(core, Sound.BLOCK_PORTAL_AMBIENT, 0.28f, 0.4f);
        }
        double radiusSq = blackHoleRadius * blackHoleRadius;
        double killSq = blackHoleKillRadius * blackHoleKillRadius;
        for (Player player : world.getPlayers()) {
            if (!isVulnerablePlayer(player)) {
                continue;
            }
            double distSq = player.getLocation().distanceSquared(core);
            if (distSq > radiusSq) {
                continue;
            }
            if (distSq <= killSq) {
                double stolen = Math.max(1.0, player.getHealth());
                player.getPersistentDataContainer().set(AetherKeys.NO_SET_SAVE, PersistentDataType.BYTE, (byte) 1);
                player.getPersistentDataContainer().set(AetherKeys.TRUE_DAMAGE, PersistentDataType.BYTE, (byte) 1);
                try {
                    player.setHealth(0);
                } finally {
                    player.getPersistentDataContainer().remove(AetherKeys.NO_SET_SAVE);
                    player.getPersistentDataContainer().remove(AetherKeys.TRUE_DAMAGE);
                }
                healCombat(stolen);
                world.playSound(core, Sound.ENTITY_ENDERMAN_DEATH, 0.7f, 0.5f);
                de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.FLASH, 1, Math.max(0, 0), null);
                continue;
            }
            Vector pull = core.toVector().subtract(player.getLocation().toVector());
            double dist = Math.sqrt(distSq);
            pull.normalize().multiply(0.012 + (1.0 - dist / blackHoleRadius) * 0.042);
            player.setVelocity(player.getVelocity().multiply(0.93).add(pull));
        }
    }

    private void tickBoilingZones() {
        if (boilingZones.isEmpty()) {
            return;
        }
        for (BoilingZone zone : boilingZones) {
            zone.tick(ticksAlive, this::isVulnerablePlayer, entity);
        }
    }

    private Location findBoilingSpot(Location origin, double spread, int index, int total) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double angle = (Math.PI * 2 * index) / Math.max(1, total) + random.nextDouble(-0.35, 0.35);
        double dist = spread * (0.45 + random.nextDouble() * 0.55);
        Location candidate = origin.clone().add(Math.cos(angle) * dist, 0, Math.sin(angle) * dist);
        World world = candidate.getWorld();
        if (world == null) {
            return origin.clone();
        }
        for (int dy = 3; dy >= -4; dy--) {
            Block block = world.getBlockAt(candidate.getBlockX(), candidate.getBlockY() + dy, candidate.getBlockZ());
            if (block.isLiquid()) {
                return block.getLocation().add(0.5, 0.35, 0.5);
            }
        }
        return candidate.add(0.5, 0.2, 0.5);
    }

    private Player nearestVulnerablePlayer(double range) {
        if (entity == null) {
            return null;
        }
        Player nearest = null;
        double best = range * range;
        for (Player player : entity.getWorld().getPlayers()) {
            if (!isVulnerablePlayer(player)) {
                continue;
            }
            double distance = player.getLocation().distanceSquared(entity.getLocation());
            if (distance < best) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    private static final class BoilingZone {
        private final Location center;
        private final double radius;
        private final double percentPerSecond;

        private BoilingZone(Location center, double radius, double percentPerSecond) {
            this.center = center.clone();
            this.radius = radius;
            this.percentPerSecond = percentPerSecond;
        }

        private void tick(long ticksAlive, java.util.function.Predicate<Player> vulnerable, LivingEntity source) {
            World world = center.getWorld();
            if (world == null) {
                return;
            }
            double bob = 0.18 + Math.sin((ticksAlive + center.getBlockX()) * 0.35) * 0.12;
            Location vis = center.clone().add(0, bob, 0);
            de.aetherion.bossengine.fx.ShapeFx.puff(vis, Particle.BUBBLE_COLUMN_UP, 6, Math.max(radius * 0.35, radius * 0.35), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(vis, Particle.BUBBLE, 5, Math.max(radius * 0.4, radius * 0.4), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(vis, Particle.SPLASH, 3, Math.max(radius * 0.45, radius * 0.45), null);
            if (ticksAlive % 8 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(vis, Particle.CLOUD, 2, Math.max(radius * 0.3, radius * 0.3), null);
            }
            if (ticksAlive % 25 == 0) {
                world.playSound(center, Sound.BLOCK_BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.55f, 0.85f);
            }
            if (ticksAlive % 10 != 0) {
                return;
            }
            double radiusSq = radius * radius;
            for (Player player : world.getPlayers()) {
                if (!vulnerable.test(player)) {
                    continue;
                }
                if (player.getLocation().distanceSquared(center) > radiusSq) {
                    continue;
                }
                double max = Math.max(1.0, player.getMaxHealth());
                double amount = Math.max(1.0, max * (percentPerSecond / 100.0) * 0.5);
                player.getPersistentDataContainer().set(AetherKeys.TRUE_DAMAGE, PersistentDataType.BYTE, (byte) 1);
                try {
                    player.damage(amount, source);
                } finally {
                    player.getPersistentDataContainer().remove(AetherKeys.TRUE_DAMAGE);
                }
                de.aetherion.bossengine.fx.ShapeFx.puff(player.getLocation().add(0, 1, 0), Particle.DAMAGE_INDICATOR, 3, Math.max(0.2, 0.2), null);
            }
        }
    }

    public void forcePhase(BossPhase phase) {
        this.currentPhase = phase;
        if (phase.getDisplayName() != null && !phase.getDisplayName().isBlank()) {
            applyVisuals(phase.getDisplayName());
        }
        if (phase.getAttributes() != null) {
            applyAttributes(template.getAttributes().overlay(phase.getAttributes()), false);
        }
    }

    public double healthPercent() {
        if (combatMaxHealth <= 0) {
            return 0;
        }
        return (combatHealth / combatMaxHealth) * 100.0;
    }

    public boolean canCast(AbstractBossSkill skill) {
        Long last = lastCastTick.get(skill);
        if (last == null) {
            return true;
        }
        int wait = Math.max(skill.getCooldownTicks(), skill.getIntervalTicks());
        de.aetherion.bossengine.instance.rite.RiteKit kit = de.aetherion.bossengine.instance.rite.RiteKit.peek(this);
        if (kit != null) {
            wait = (int) Math.round(wait * kit.pace());
        }
        return ticksAlive - last >= wait;
    }

    public void markCast(AbstractBossSkill skill) {
        lastCastTick.put(skill, ticksAlive);
    }

    public String replacePlaceholders(String message) {
        if (message == null) {
            return "";
        }
        String health = String.valueOf((int) Math.ceil(combatHealth));
        String max = String.valueOf((int) Math.ceil(combatMaxHealth));
        String phaseName = currentPhase == null ? "-" : TextUtil.plain(currentPhase.getDisplayName());
        return message
                .replace("{boss}", TextUtil.plain(template.getDisplayName()))
                .replace("{health}", health)
                .replace("{max-health}", max)
                .replace("{phase}", phaseName)
                .replace("{percent}", String.valueOf((int) Math.round(healthPercent())));
    }

    public void applyAttributes(BossAttributes attributes) {
        applyAttributes(attributes, false);
    }

    public void applyAttributes(BossAttributes attributes, boolean resetCombatHealth) {
        if (entity == null || attributes == null) {
            return;
        }
        if (attributes.getMaxHealth() > 0) {
            combatMaxHealth = attributes.getMaxHealth() * raidHealthMul;
            if (resetCombatHealth || combatHealth <= 0) {
                combatHealth = combatMaxHealth;
            } else if (combatHealth > combatMaxHealth) {
                combatHealth = combatMaxHealth;
            }
        }
        AttributeUtil.setBase(entity, AttributeUtil.maxHealth(), combatMaxHealth);
        AttributeUtil.setBase(entity, AttributeUtil.movementSpeed(), attributes.getMovementSpeed());
        AttributeUtil.setBase(entity, AttributeUtil.attackDamage(), attributes.getAttackDamage() * raidDamageMul);
        AttributeUtil.setBase(entity, AttributeUtil.followRange(), attributes.getFollowRange());
        AttributeUtil.setBase(entity, AttributeUtil.knockbackResistance(), attributes.getKnockbackResistance());
        applyScale(attributes.getScale());
        syncVanillaHealth();
    }

    private BossAttributes activeAttributes() {
        if (currentPhase != null && currentPhase.getAttributes() != null) {
            return template.getAttributes().overlay(currentPhase.getAttributes());
        }
        return template.getAttributes();
    }

    private void applyVisuals(String displayName) {
        if (entity == null) {
            return;
        }
        entity.customName(TextUtil.component(displayName));
        entity.setCustomNameVisible(template.getOptions().isCustomNameVisible());
    }

    private void applyEquipment(BossEquipment equipment) {
        if (entity == null || equipment == null) {
            return;
        }
        EntityEquipment slots = entity.getEquipment();
        if (slots == null) {
            return;
        }
        setSlot(slots::setHelmet, slots::setHelmetDropChance, equipment.getHelmet(), equipment.getDropChance(), equipment.getLeatherColor());
        setSlot(slots::setChestplate, slots::setChestplateDropChance, equipment.getChestplate(), equipment.getDropChance(), equipment.getLeatherColor());
        setSlot(slots::setLeggings, slots::setLeggingsDropChance, equipment.getLeggings(), equipment.getDropChance(), equipment.getLeatherColor());
        setSlot(slots::setBoots, slots::setBootsDropChance, equipment.getBoots(), equipment.getDropChance(), equipment.getLeatherColor());
        setSlot(slots::setItemInMainHand, slots::setItemInMainHandDropChance, equipment.getMainHand(), equipment.getDropChance(), null);
        setSlot(slots::setItemInOffHand, slots::setItemInOffHandDropChance, equipment.getOffHand(), equipment.getDropChance(), null);
    }

    private void polishEntityState() {
        if (entity == null || !entity.isValid()) {
            return;
        }
        if (entity instanceof org.bukkit.entity.Wither wither && wither.getInvulnerabilityTicks() > 0) {
            wither.setInvulnerabilityTicks(0);
        }
        if ((frostboundDirector.reflecting() || ashenSheathDirector.holdsBody()) && entity instanceof Mob mob) {
            mob.setAI(false);
            mob.setAware(false);
            return;
        }
        if (hollowSunDirector.holdsBody()) {
            if (entity instanceof Mob mob) {
                mob.setAI(false);
                mob.setAware(false);
            }
            if (!isTransitioning() && phaseArmorTicks <= 0 && !hollowSunDirector.isDying() && entity.isInvulnerable()) {
                entity.setInvulnerable(false);
            }
            return;
        }
        if (sovereignDirector.holdsBody()) {
            // Wings only animate with AI on; awareness off keeps vanilla from steering.
            if (entity instanceof Mob mob) {
                mob.setAware(false);
            }
            if (!isTransitioning() && phaseArmorTicks <= 0 && !sovereignDirector.isDying()
                    && !sovereignDirector.blocksDamage() && entity.isInvulnerable()) {
                entity.setInvulnerable(false);
            }
            return;
        }
        if (saintDirector.ownsBody() || eggDirector.ownsBody()) {
            if (entity instanceof Mob mob) {
                mob.setAI(false);
                mob.setAware(false);
            }
            // Must stay collidable: projectiles otherwise pass through the invisible hitbox.
            if (!entity.isCollidable()) {
                entity.setCollidable(true);
            }
            // Phase transitions set invulnerable=true; these directors own the body and used to
            // early-return without clearing it — bosses stayed immune forever after the first gate.
            boolean armored = isTransitioning()
                    || phaseArmorTicks > 0
                    || (saintDirector.ownsBody() && saintDirector.blocksDamage())
                    || (eggDirector.ownsBody() && eggDirector.blocksDamage());
            if (!armored && entity.isInvulnerable()) {
                entity.setInvulnerable(false);
            }
            return;
        }
        if (unbrokenDirector.ownsBody() || worldEaterDirector.ownsBody()) {
            if (entity instanceof Mob mob) {
                mob.setAI(false);
                mob.setAware(false);
            }
            // Must stay collidable: arrows/projectiles otherwise pass through the
            // invisible hitbox while melee still registers. AI-off + zero velocity
            // already keeps them from shoving players around.
            if (!entity.isCollidable()) {
                entity.setCollidable(true);
            }
            return;
        }
        boolean locked = isTransitioning()
                || saintDirector.ownsBody()
                || de.aetherion.bossengine.skill.t2.T2Mechanics.isBurrowing(this)
                || frostboundDirector.isDying()
                || pathwardenDirector.isDying()
                || eliteDirector.isDying()
                || ashenSheathDirector.isDying()
                || sparkyDirector.isDying()
                || signatureDirector.isDying()
                || dragonDirector.isDying();
        if (!locked && phaseArmorTicks <= 0) {
            if (entity.isInvulnerable()) {
                entity.setInvulnerable(false);
            }
            // a boss in a modelled body stays unseen underneath it for good
            if (entity.isInvisible() && !de.aetherion.bossengine.body.BossBody.unseen(entity)) {
                entity.setInvisible(false);
            }
            if (!entity.isCollidable()) {
                entity.setCollidable(true);
            }
            de.aetherion.bossengine.body.BossBody.glow(entity, template.getOptions().isGlowing());
            if (entity instanceof Mob mob) {
                mob.setAI(true);
                mob.setAware(true);
                if (ticksAlive % 20 == 0) {
                    retargetNearest(mob);
                }
                if (template != null && "lobby_cleaner".equalsIgnoreCase(template.getId())) {
                    nudgeLobbyCleaner(mob);
                }
            }
        }
    }

    private void nudgeLobbyCleaner(Mob mob) {
        if (mob == null || !mob.isValid() || isTransitioning() || isSlamPending()) {
            return;
        }
        // Scaled Endermen pathfind poorly — keep him drifting toward the fight.
        Player target = mob.getTarget() instanceof Player player && isVulnerablePlayer(player)
                ? player
                : null;
        if (target == null) {
            retargetNearest(mob);
            target = mob.getTarget() instanceof Player player && isVulnerablePlayer(player) ? player : null;
        }
        if (target == null) {
            return;
        }
        double distSq = target.getLocation().distanceSquared(mob.getLocation());
        if (distSq < 3.5 * 3.5 || distSq > 42 * 42) {
            return;
        }
        if (ticksAlive % 6 != 0) {
            return;
        }
        Vector to = target.getLocation().toVector().subtract(mob.getLocation().toVector());
        to.setY(0);
        if (to.lengthSquared() < 0.01) {
            return;
        }
        Vector step = to.normalize().multiply(0.42);
        step.setY(Math.max(0.02, Math.min(0.18, mob.getVelocity().getY())));
        mob.setVelocity(step);
        mob.setFallDistance(0);
    }

    private void retargetNearest(Mob mob) {
        if (mob == null || !mob.isValid()) {
            return;
        }
        if (mob.getTarget() instanceof Player current && isVulnerablePlayer(current)
                && current.getWorld().equals(mob.getWorld())
                && current.getLocation().distanceSquared(mob.getLocation()) <= 48 * 48) {
            return;
        }
        Player best = null;
        double bestDist = 48 * 48;
        for (Player player : mob.getWorld().getPlayers()) {
            if (!isVulnerablePlayer(player)) {
                continue;
            }
            double dist = player.getLocation().distanceSquared(mob.getLocation());
            if (dist < bestDist) {
                bestDist = dist;
                best = player;
            }
        }
        if (best != null) {
            mob.setTarget(best);
        }
    }

    private void applyOptions(BossOptions options) {
        if (entity == null) {
            return;
        }
        de.aetherion.bossengine.body.BossBody.glow(entity, options.isGlowing());
        entity.setSilent(options.isSilent());
        entity.setPersistent(options.isPersistent());
        entity.setRemoveWhenFarAway(options.isRemoveWhenFarAway());
        entity.setCanPickupItems(!options.isPreventItemPickup());
        if (entity instanceof Mob mob) {
            mob.setAware(true);
        }
        if (options.getInvulnerableSpawnTicks() > 0) {
            entity.setInvulnerable(true);
            plugin.getServer().getScheduler().runTaskLater(
                    plugin,
                    () -> {
                        if (entity != null && entity.isValid() && !isTransitioning()) {
                            entity.setInvulnerable(false);
                        }
                    },
                    options.getInvulnerableSpawnTicks()
            );
        }
    }

    private void tickTimerSkills() {
        // SkillManager drives execution; this only tracks lifetime.
    }

    private void enforceLeash() {
        if (entity instanceof org.bukkit.entity.EnderDragon) {
            return;
        }
        if (isHollowLurker()) {
            // Cave boss: zero leash, zero pulls, zero ports.
            return;
        }
        if (saintDirector.isMine() || eggDirector.isMine() || sovereignDirector.isMine()) {
            // Stage fight: the director owns the body; leash would yank the hitbox off the boards.
            return;
        }
        if (ownsWorldEaterBody()) {
            // The body is only a hitbox riding the director's animation.
            return;
        }
        if (isTransitioning()) {
            return;
        }
        double radius = conditions.getLeashRadius();
        if (radius <= 0 || entity == null) {
            return;
        }
        if (!entity.getWorld().equals(spawnLocation.getWorld())) {
            handleLeashBreak();
            return;
        }
        double distSq = horizontalDistanceSquared(entity.getLocation(), spawnLocation);
        double outer = radius * radius;
        double inner = radius * 0.88;
        if (leashPulling) {
            if (distSq <= inner * inner) {
                leashPulling = false;
                return;
            }
            softPullToArena(radius * 0.92);
            return;
        }
        if (distSq > outer) {
            leashPulling = true;
            handleLeashBreak();
        }
    }

    /**
     * These bosses must never blink home (cave walls / bridge falls used to
     * call {@link #snapToArena()} and look identical to a leash warp).
     */
    /** Vanilla body contact must not hit: every hit from this boss comes from a telegraphed move. */
    public boolean suppressesContactHits() {
        return sovereignDirector.isMine();
    }

    private boolean refusesHardArenaSnap() {
        if (template == null) {
            return false;
        }
        String id = template.getId();
        return "hollow_lurker".equalsIgnoreCase(id) || "bridge_troll".equalsIgnoreCase(id);
    }

    private boolean isHollowLurker() {
        return template != null && "hollow_lurker".equalsIgnoreCase(template.getId());
    }

    private void handleLeashBreak() {
        if (isHollowLurker()) {
            return;
        }
        if (conditions.getLeashAction() == LeashAction.TELEPORT) {
            // Velocity pull only — hard ring teleports felt like warps.
            softPullToArena(conditions.getLeashRadius() * 0.92);
            return;
        }
        state = BossState.DESPAWNING;
    }

    private void rememberBodyLocation() {
        if (entity == null || !entity.isValid() || entity.isDead()) {
            return;
        }
        lastSeenLocation = entity.getLocation().clone();
    }

    public Location getLastSeenLocation() {
        if (lastSeenLocation != null) {
            return lastSeenLocation.clone();
        }
        if (entity != null && entity.isValid()) {
            return entity.getLocation().clone();
        }
        return spawnLocation == null ? null : spawnLocation.clone();
    }

    public void markBodyUnloaded() {
        bodyUnloaded = true;
        if (entity != null) {
            lastSeenLocation = entity.getLocation().clone();
        }
        // Hold long enough that leave/rejoin can reload the same body before any replacement.
        suppressBodyRestore(8_000L);
    }

    public boolean isBodyUnloaded() {
        return bodyUnloaded;
    }

    public void clearBodyUnloaded() {
        bodyUnloaded = false;
        missingBodyTicks = 0;
    }

    public void suppressBodyRestore(long millis) {
        suppressBodyRestoreUntilMs = Math.max(suppressBodyRestoreUntilMs, System.currentTimeMillis() + Math.max(0L, millis));
    }

    public boolean isBodyRestoreSuppressed() {
        return System.currentTimeMillis() < suppressBodyRestoreUntilMs;
    }

    public int noteMissingBodyTick() {
        return ++missingBodyTicks;
    }

    public void clearMissingBodyTicks() {
        missingBodyTicks = 0;
    }

    /**
     * Escape suffocation/void without resetting the fight to spawn.
     * Hollow Lurker: never teleport — only a tiny velocity shove.
     */
    public void unstickFromHazard() {
        if (entity == null || !entity.isValid()) {
            return;
        }
        entity.setFallDistance(0);
        if (isHollowLurker()) {
            Vector bump = entity.getVelocity().clone();
            bump.setY(Math.max(0.42, bump.getY()));
            // Slight random horizontal so he does not stay forever in the same wall cell.
            bump.setX(bump.getX() + (Math.random() - 0.5) * 0.2);
            bump.setZ(bump.getZ() + (Math.random() - 0.5) * 0.2);
            entity.setVelocity(bump);
            return;
        }
        entity.setVelocity(new Vector(0, 0.35, 0));
        Location escape = findOpenNear(entity.getLocation(), 5);
        if (escape != null) {
            Location dest = escape;
            runInternalTeleport(() -> entity.teleport(dest));
            return;
        }
        if (refusesHardArenaSnap()) {
            softPullToArena(Math.max(4.0, Math.max(1.0, conditions.getLeashRadius()) * 0.5));
            return;
        }
        // Direct home snap — do not recurse through snapToArena().
        Location dest = standLocation(spawnLocation.clone());
        dest.setYaw(entity.getLocation().getYaw());
        dest.setPitch(0);
        Location home = dest;
        runInternalTeleport(() -> entity.teleport(home));
        entity.setVelocity(new Vector(0, 0, 0));
        entity.setFallDistance(0);
    }

    /**
     * No blink — shove the boss back toward the ring with velocity.
     */
    private void softPullToArena(double edgeRadius) {
        if (entity == null || !entity.isValid() || spawnLocation.getWorld() == null) {
            return;
        }
        Location here = entity.getLocation();
        Vector offset = here.toVector().subtract(spawnLocation.toVector());
        offset.setY(0);
        double dist = offset.length();
        if (dist < 0.05) {
            return;
        }
        // Soft leash never snaps — even if far. Walk him back.
        double strength = dist > edgeRadius * 1.35 ? 0.55 : 0.38;
        Vector pull = offset.multiply(-1.0).normalize().multiply(strength);
        pull.setY(Math.max(-0.05, Math.min(0.15, entity.getVelocity().getY())));
        entity.setVelocity(pull);
        entity.setFallDistance(0);
    }

    private void capturePhaseReturn() {
        if (entity == null || !entity.isValid() || entity instanceof org.bukkit.entity.EnderDragon) {
            phaseReturnFrom = null;
            return;
        }
        phaseReturnFrom = entity.getLocation().clone();
    }

    private void tickPhaseReturn(double progress) {
        if (entity == null || !entity.isValid()) {
            return;
        }
        // Dragons settle toward spawn for the spectacle. Everyone else holds
        // the fight position — yanking to center looked like a hard teleport.
        if (entity instanceof org.bukkit.entity.EnderDragon) {
            Location dest = blendTowardSpawn(progress, 1.0);
            if (dest == null) {
                return;
            }
            dest.setYaw(entity.getLocation().getYaw());
            dest.setPitch(0);
            Location move = dest;
            runInternalTeleport(() -> entity.teleport(move));
            entity.setVelocity(new Vector(0, 0, 0));
            entity.setFallDistance(0);
            return;
        }
        if (phaseReturnFrom == null) {
            return;
        }
        // Cave/bridge bosses: freeze in place — never blink-hold.
        if (refusesHardArenaSnap()) {
            entity.setVelocity(new Vector(0, 0, 0));
            entity.setFallDistance(0);
            return;
        }
        Location hold = phaseReturnFrom.clone();
        hold.setYaw(entity.getLocation().getYaw());
        hold.setPitch(0);
        runInternalTeleport(() -> entity.teleport(hold));
        entity.setVelocity(new Vector(0, 0, 0));
        entity.setFallDistance(0);
    }

    private Location blendTowardSpawn(double progress, double settleBy) {
        if (entity == null || spawnLocation.getWorld() == null) {
            return null;
        }
        Location target = standLocation(spawnLocation.clone());
        if (phaseReturnFrom == null || settleBy <= 0) {
            return target.clone();
        }
        double t = Math.min(1.0, Math.max(0.0, progress / settleBy));
        t = t * t * (3.0 - 2.0 * t);
        Location from = phaseReturnFrom;
        Location dest = from.clone();
        dest.setX(from.getX() + (target.getX() - from.getX()) * t);
        dest.setY(from.getY() + (target.getY() - from.getY()) * t);
        dest.setZ(from.getZ() + (target.getZ() - from.getZ()) * t);
        dest.setWorld(target.getWorld());
        return dest;
    }

    private static double horizontalDistanceSquared(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    public void snapToArena() {
        if (entity == null || !entity.isValid() || spawnLocation.getWorld() == null) {
            return;
        }
        if (isHollowLurker()) {
            // Absolute no-port for the cave boss.
            entity.setFallDistance(0);
            return;
        }
        if (refusesHardArenaSnap()) {
            unstickFromHazard();
            return;
        }
        Location dest = standLocation(spawnLocation.clone());
        dest.setYaw(entity.getLocation().getYaw());
        dest.setPitch(0);
        runInternalTeleport(() -> entity.teleport(dest));
        entity.setVelocity(new Vector(0, 0, 0));
        entity.setFallDistance(0);
        if (entity instanceof Mob mob && mob.getTarget() == null) {
            mob.setTarget(null);
        }
    }

    private Location standLocation(Location origin) {
        Location dest = origin.clone();
        if (columnFits(dest)) {
            return dest;
        }
        for (int i = 1; i <= 8; i++) {
            Location up = dest.clone().add(0, i, 0);
            if (columnFits(up)) {
                return up;
            }
        }
        for (int radius = 1; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }
                    Location candidate = dest.clone().add(dx, 0, dz);
                    if (columnFits(candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return dest;
    }

    private boolean columnFits(Location feet) {
        if (feet == null || feet.getWorld() == null || entity == null) {
            return false;
        }
        World world = feet.getWorld();
        if (feet.getBlock().getType().isSolid()) {
            return false;
        }
        double height = Math.max(1.8, entity.getHeight());
        int top = (int) Math.floor(feet.getY() + height - 0.05);
        int x = feet.getBlockX();
        int z = feet.getBlockZ();
        for (int y = feet.getBlockY(); y <= top; y++) {
            if (world.getBlockAt(x, y, z).getType().isSolid()) {
                return false;
            }
        }
        return true;
    }

    private void applySlimeSize() {
        if (entity instanceof org.bukkit.entity.MagmaCube cube) {
            // Size drives the real collision box; keep Sparky wide enough to hit from mid-range.
            // World Eater's hitbox rides the skull — a bit wider so bows can actually land.
            int size;
            if ("sparky".equalsIgnoreCase(template.getId())) {
                size = Math.max(7, (int) Math.round(template.getAttributes().getScale() * 2.4));
            } else if ("world_eater".equalsIgnoreCase(template.getId())) {
                size = Math.max(8, (int) Math.round(template.getAttributes().getScale() * 4.0));
            } else {
                size = Math.max(6, (int) Math.round(template.getAttributes().getScale() * 2.8));
            }
            cube.setSize(size);
        } else if (entity instanceof org.bukkit.entity.Slime slime) {
            slime.setSize(Math.max(5, (int) Math.round(template.getAttributes().getScale() * 2.4)));
        }
    }

    private void applyScale(double wanted) {
        if (entity == null || wanted <= 0) {
            return;
        }
        AttributeUtil.setBase(entity, AttributeUtil.scale(), wanted);
        if (columnFits(entity.getLocation())) {
            return;
        }
        AttributeUtil.setBase(entity, AttributeUtil.scale(), 1.0);
        if (!columnFits(entity.getLocation())) {
            return;
        }
        double best = 1.0;
        double low = 1.0;
        double high = wanted;
        for (int i = 0; i < 8; i++) {
            double mid = (low + high) / 2.0;
            AttributeUtil.setBase(entity, AttributeUtil.scale(), mid);
            if (columnFits(entity.getLocation())) {
                best = mid;
                low = mid;
            } else {
                high = mid;
            }
        }
        AttributeUtil.setBase(entity, AttributeUtil.scale(), best);
    }

    private void unstickIfNeeded() {
        if (entity == null || !entity.isValid() || sovereignDirector.holdsBody() || saintDirector.ownsBody()
                || eggDirector.ownsBody() || unbrokenDirector.ownsBody() || worldEaterDirector.ownsBody()) {
            return;
        }
        if (isHollowLurker()) {
            // Never teleport out of walls — velocity bump only when packed in solid.
            Block feet = entity.getLocation().getBlock();
            Block head = entity.getEyeLocation().getBlock();
            if (feet.getType().isSolid() || head.getType().isSolid()) {
                unstickFromHazard();
            }
            return;
        }
        Block feet = entity.getLocation().getBlock();
        Block head = entity.getEyeLocation().getBlock();
        if (feet.getType().isSolid() || head.getType().isSolid()) {
            unstickFromHazard();
        }
    }

    private Location findOpenNear(Location from, int radius) {
        if (from == null || from.getWorld() == null) {
            return null;
        }
        World world = from.getWorld();
        int r = Math.max(1, radius);
        Location best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dy = 0; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    Location probe = from.clone().add(dx, dy, dz);
                    Block ground = probe.getBlock();
                    Block above = ground.getRelative(0, 1, 0);
                    Block below = ground.getRelative(0, -1, 0);
                    if (ground.getType().isSolid() || above.getType().isSolid()) {
                        continue;
                    }
                    if (!below.getType().isSolid() && !below.isLiquid()) {
                        continue;
                    }
                    double dist = probe.distanceSquared(from);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = standLocation(probe);
                    }
                }
            }
        }
        return best;
    }

    public void killFromHearth() {
        if (frostboundDirector.isDying()) {
            return;
        }
        combatHealth = 1;
        if (frostboundDirector.beginDeath()) {
            syncVanillaHealth();
            return;
        }
        combatHealth = 0;
        syncVanillaHealth();
    }

    public boolean clickFrostHearth(Player player, org.bukkit.entity.Entity clicked) {
        return frostboundDirector.click(player, clicked);
    }

    public boolean frostReflects() {
        return frostboundDirector.reflecting();
    }

    void resetAshenParries() {
        ashenParries = 0;
    }

    int ashenParries() {
        return ashenParries;
    }

    public boolean ashenAwaitsStrike() {
        return ashenSheathDirector.parrying();
    }

    public boolean tryAshenParry(Player striker) {
        if (!ashenSheathDirector.tryParry(striker)) {
            return false;
        }
        ashenParries++;
        return true;
    }

    public void reflectFrost(Player player, double incoming) {
        frostboundDirector.reflect(player, incoming);
    }

    public void hearthArrived(org.bukkit.entity.Entity projectile) {
        frostboundDirector.hearthArrived(projectile);
    }

    private interface ItemSetter {
        void set(ItemStack item);
    }

    private interface ChanceSetter {
        void set(float chance);
    }

    private void setSlot(ItemSetter itemSetter, ChanceSetter chanceSetter, Material material, float dropChance, Color leatherColor) {
        if (material == null || material.isAir()) {
            itemSetter.set(null);
            chanceSetter.set(0);
            return;
        }
        ItemStack stack = new ItemStack(material);
        if (leatherColor != null && stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(leatherColor);
            stack.setItemMeta(meta);
        }
        itemSetter.set(stack);
        chanceSetter.set(dropChance);
    }
}
