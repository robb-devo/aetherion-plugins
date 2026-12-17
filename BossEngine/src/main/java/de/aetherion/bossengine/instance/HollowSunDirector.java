package de.aetherion.bossengine.instance;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.bossengine.body.BossBlocks;
import de.aetherion.bossengine.combat.Aim;
import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.combat.BossTells;
import de.aetherion.bossengine.combat.Openings;
import de.aetherion.bossengine.combat.Parries;
import de.aetherion.bossengine.model.BossPhase;
import de.aetherion.bossengine.util.AttributeUtil;
import de.aetherion.bossengine.util.TextUtil;

import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Hollow Sun: a star that fell into the Bloodstone forge and now wears its war-plate.
 * The body is an invisible wither skeleton, so only the armor shows, floating around a spinning
 * star core. It carries a display-built mace whose head is a caged star.
 *
 * Main Sequence walks and fights like a knight: lance, mace, starcall, corona.
 * Red Giant swells, floats, and turns the platform into the fight: flare beams, lava prominences.
 * Collapse is dense and heavy: gravity wells, space folds, dark meteors, and a last-light nova.
 * The Collapse transition is the signature: swell overhead, implode to a black star, silence, Starfall.
 *
 * Tell language, identical in every phase:
 * gold / flare-red / violet ground = something lands here, get out. White strobe = it fires now.
 * Green = opening, hit him now. Chevrons show which way a beam will travel.
 */
final class HollowSunDirector {

    private static final String ID = "hollow_sun";
    /** The set of his models in {@link BossBlocks}. */
    private static final String SET = "sun";

    private static final Color GOLD = Color.fromRGB(255, 196, 64);
    private static final Color SOLAR = Color.fromRGB(255, 236, 160);
    private static final Color HOT = Color.fromRGB(255, 255, 255);
    private static final Color EMBER = Color.fromRGB(255, 122, 32);
    private static final Color FLARE = Color.fromRGB(255, 64, 24);
    private static final Color CRIMSON = Color.fromRGB(205, 18, 40);
    private static final Color VIOLET = Color.fromRGB(150, 70, 255);
    private static final Color VOID = Color.fromRGB(70, 22, 120);
    private static final Color PHOTON = Color.fromRGB(236, 226, 255);
    private static final Color OPENING = Color.fromRGB(110, 255, 140);
    private static final Color SOOT = Color.fromRGB(70, 58, 56);

    private static final int INTRO_TICKS = 62;
    private static final int INTRO_IMPACT = 34;
    private static final int DEATH_TICKS = 186;
    private static final int NOVA_FADE = 140;
    private static final int NOVA_HUSH = 152;
    private static final int NOVA_BLAST = 158;
    private static final int NOVA_REMNANT = 172;
    private static final int NOVA_CALM = 182;
    private static final int[] NOVA_RING_SEGS = {24, 18, 18};
    private static final double[] NOVA_RING_SCALE = {1.0, 0.56, 0.56};
    private static final double[] NOVA_RING_LIFT = {0.0, 0.42, -0.42};
    private static final Material[] NOVA_SHELL_MATS = {
            Material.WHITE_STAINED_GLASS, Material.YELLOW_STAINED_GLASS,
            Material.ORANGE_STAINED_GLASS, Material.PURPLE_STAINED_GLASS};
    private static final Color[] NOVA_SHELL_TINT = {HOT, SOLAR, EMBER, VIOLET};
    private static final double[] NOVA_SHELL_REACH = {0.4, 0.62, 0.88, 1.25};
    private static final int[] NOVA_SHELL_TICKS = {9, 12, 15, 19};
    private static final int IGNITION_BASE = 100;
    private static final int STARFALL_BASE = 240;
    private static final int STARFALL_COLLAPSE = 80;
    private static final int STARFALL_IMPACT = 170;
    private static final double CORONA_R = 5.0;
    private static final double SIGIL_R = 3.2;
    private static final double WELL_PULL_R = 9.0;
    private static final double WELL_CORE_R = 2.3;
    private static final int CROWN_RAYS = 8;

    private enum Form { MAIN, GIANT, COLLAPSE }

    private enum Move { NONE, SWIPE, LANCE, SLAM, STARCALL, CORONA, FLARE, PROMINENCE, WELL, FOLD, NOVA, BROKEN }

    /** Parried mace swings until the guard breaks and the plates fall. */
    private static final int POSTURE = 3;
    private static final int BROKEN_TICKS = 110;
    private static final double BROKEN_TAKEN = 1.3;
    private static final float TELL_SIZE = 2.6f;

    private enum Cinematic { NONE, IGNITION, STARFALL, HOLD }

    private final BossInstance instance;

    /* Every non-rig display. Cleared as one list so nothing can leak. */
    private final List<Display> fx = new ArrayList<>();
    /** Which piece each display shows, so a change of matter finds the piece's own look. */
    private final Map<UUID, String> pieces = new HashMap<>();
    private final List<Meteor> meteors = new ArrayList<>();
    private final List<Arc> arcs = new ArrayList<>();
    private final List<Lance> lances = new ArrayList<>();
    private final List<Shockwave> waves = new ArrayList<>();
    private final List<Afterglow> afterglows = new ArrayList<>();
    private final List<Shard> shards = new ArrayList<>();
    private final List<Display> windupLances = new ArrayList<>();
    private final List<Display> flareBeams = new ArrayList<>();
    private final List<Husk> husks = new ArrayList<>();
    private final Map<Long, Scorch> scorches = new HashMap<>();
    private final Map<String, Long> hitGate = new HashMap<>();
    private final Set<String> beats = new HashSet<>();
    private final Set<UUID> whooshHeard = new HashSet<>();
    private final EnumSet<Move> taught = EnumSet.noneOf(Move.class);
    private Well well;

    /* Arena, measured once from the spawn point. */
    private Location center;
    private double floorY;
    private double arenaRadius = 16.0;
    private double skyRise = 16.0;

    /* Rig. */
    private Display coreA;
    private Display coreB;
    private Display shell;
    private Display maceShaft;
    private Display maceHead;
    private Display maceStar;
    private final List<Display> crown = new ArrayList<>();
    private Form visualForm = Form.MAIN;
    private Form silhouette;
    private float spin;
    private double coreBoost;
    private double coreKick;
    private double rigScale = 1.0;
    private int crownShown = CROWN_RAYS;
    private boolean maceShown = true;
    private Location coreOverride;
    private boolean maceHeld;
    private Location maceGrip;
    private Vector maceDir = new Vector(0, -1, 0);
    /** The floating war-plate around the core (replaces the old vanilla armor). */
    private HollowArmor armor;
    /** 0..1, both arms up: the slam wind-up, casting. Eases back down by itself. */
    private double raise;

    /* The combat kit: tells, parried swings, the broken guard. */
    private BossTells tells;
    /** Every blow in the fights' one effect language (the kit the Borderlands bosses draw with). */
    private final de.aetherion.bossengine.instance.rite.Beats blows = new de.aetherion.bossengine.instance.rite.Beats(de.aetherion.bossengine.instance.rite.Beats.SUN);
    private BossTells.Tell tell;
    private int posture;
    private long postureAt;
    private int swingsLeft;
    private int swingSide = 1;
    private boolean chained;

    /* Body. */
    private float bodyYaw;
    private float bodyPitch;
    private double hover;
    private double hoverGoal;
    private double walked;
    private boolean folded;
    private double foldBase = -1;

    /* Encounter state. */
    private long clock;
    private boolean introDone;
    private int introTick = -1;
    private boolean openingMove = true;
    private Move move = Move.NONE;
    private int actionTick;
    private UUID moveTarget;
    private Vector aim = new Vector(0, 0, 1);
    private int breath;
    private int swipeCd;
    private int lanceCd;
    private int slamCd;
    private int starcallCd;
    private int coronaCd;
    private int flareCd;
    private int prominenceCd;
    private int wellCd;
    private int foldCd;
    private int novaCd;
    private int exposedTicks;
    private double exposedMul = 1.0;

    /* Per-move scratch. */
    private int windup;
    private double lanceLen;
    private double[] laneOffsets = {0.0};
    private double flareAngle;
    private double flarePrev;
    private int flareSpin = 1;
    private int prominenceCount;
    private Location wellSpot;
    private Location foldSigil;
    private Location foldFrom;
    private int foldChain;
    private int novaStage;
    private int novaTick;
    private double novaDamage;
    private double novaNeed;
    private Display novaShell;
    private long lastNovaFeedback;

    /* Cinematics. */
    private Cinematic cinematic = Cinematic.NONE;
    private int beatFloor;
    private Location cinStart;
    private int deathTick = -1;
    private Location deathFocus;
    private Display introStar;
    private Location introPrev;
    private final ItemStack[] deathArmor = new ItemStack[4];
    /* Supernova: purely visual. Nothing here touches a player. Every display is also in fx. */
    private final List<Display> deathNovaShells = new ArrayList<>();
    private final List<Display> deathNovaRings = new ArrayList<>();
    private final List<Display> deathNovaRays = new ArrayList<>();
    private final List<Vector3f> deathNovaRayReach = new ArrayList<>();
    private final List<Ejecta> deathNovaEjecta = new ArrayList<>();
    private final Display[] deathNovaBeams = new Display[2];
    private Display deathNovaSeed;
    private Quaternionf deathNovaTilt = new Quaternionf();
    private float deathNovaSpin;
    private Location deathNovaFocus;

    HollowSunDirector(BossInstance instance) {
        this.instance = instance;
    }

    // ------------------------------------------------------------------ BossInstance hooks

    boolean isMine() {
        return instance.getTemplate() != null && ID.equalsIgnoreCase(instance.getTemplate().getId());
    }

    boolean isDying() {
        return deathTick >= 0;
    }

    /** The director drives the body at all times. Vanilla AI never walks, targets, or punches. */
    boolean holdsBody() {
        return isMine();
    }

    /** Arrival cinematic, and while folded into a point, there is nothing to hit. */
    boolean blocksDamage() {
        return isMine() && (introTick >= 0 || folded);
    }

    double scaleIncoming(double amount) {
        if (!isMine() || exposedTicks <= 0) {
            return amount;
        }
        return amount * (move == Move.BROKEN ? Math.max(exposedMul, BROKEN_TAKEN) : exposedMul);
    }

    void onDamaged(double amount) {
        if (!isMine() || amount <= 0) {
            return;
        }
        coreKick = Math.min(0.2, coreKick + 0.07);
        if (move == Move.NOVA && novaStage == 1) {
            novaDamage += amount;
            novaFeedback();
        }
    }

    void onBind() {
        if (!isMine()) {
            return;
        }
        LivingEntity entity = instance.getEntity();
        if (entity == null) {
            return;
        }
        clearCombatFx();
        clearRig();
        if (center == null) {
            measureArena();
        }
        if (tells == null) {
            tells = new BossTells(instance.getKeys(), instance.getInstanceId(), arenaRadius + 24.0);
        }
        keepHidden(entity, true);
        entity.setGravity(false);
        if (entity instanceof Mob mob) {
            mob.setAI(false);
            mob.setAware(false);
        }
        restoreScale(entity);
        bodyYaw = entity.getLocation().getYaw();
        bodyPitch = 0.0f;
        move = Move.NONE;
        actionTick = 0;
        cinematic = Cinematic.NONE;
        deathTick = -1;
        folded = false;
        exposedTicks = 0;
        silhouette = null;
        if (!introDone) {
            beginIntro(entity);
            return;
        }
        Form form = form();
        hover = form == Form.GIANT ? 1.2 : 0.0;
        hoverGoal = hover;
        refreshSilhouette(entity, form);
        spawnRig(entity);
        resetCooldowns();
    }

    void abort() {
        sky.clear();
        skyForm = null;
        clearCombatFx();
        clearRig();
        clearHusks();
        revertAllScorch();
        stopWhoosh();
        LivingEntity entity = instance.getEntity();
        if (isMine() && entity != null && entity.isValid()) {
            restoreScale(entity);
        }
        if (introStar != null && introStar.isValid()) {
            introStar.remove();
        }
        introStar = null;
        clearDeathNova();
        deathNovaFocus = null;
        deathTick = -1;
        move = Move.NONE;
        cinematic = Cinematic.NONE;
        folded = false;
    }

    boolean beginDeath() {
        if (!isMine() || isDying()) {
            return false;
        }
        LivingEntity entity = instance.getEntity();
        if (entity != null) {
            de.aetherion.core.api.Vfx.own(entity.getLocation(), "exile.sun.death", 4.0f, 1.0f);
        }
        Location at = entity != null && entity.isValid()
                ? entity.getLocation().clone()
                : (center != null ? center.clone() : instance.getSpawnLocation());
        if (at.getWorld() == null) {
            return false;
        }
        clearCombatFx();
        stopWhoosh();
        if (armor != null && armor.collapsed()) {
            armor.reassemble();
        }
        introTick = -1;
        cinematic = Cinematic.NONE;
        exposedTicks = 0;
        coreBoost = 0.0;
        crownShown = CROWN_RAYS;
        maceShown = true;
        if (entity != null && entity.isValid()) {
            restoreScale(entity);
            entity.setInvulnerable(true);
            entity.setGravity(false);
            entity.setVelocity(new Vector(0, 0, 0));
            entity.setCustomNameVisible(false);
            if (entity instanceof Mob mob) {
                mob.setAI(false);
                mob.setAware(false);
            }
            EntityEquipment eq = entity.getEquipment();
            if (eq != null) {
                deathArmor[0] = copy(eq.getHelmet());
                deathArmor[1] = copy(eq.getChestplate());
                deathArmor[2] = copy(eq.getLeggings());
                deathArmor[3] = copy(eq.getBoots());
            }
            if (coreA == null || !coreA.isValid()) {
                spawnRig(entity);
            }
        }
        deathFocus = at;
        deathTick = 0;
        World world = at.getWorld();
        world.playSound(at, Sound.BLOCK_BEACON_DEACTIVATE, 1.3f, 0.6f);
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.0f, 0.5f);
        world.playSound(at, Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f, 0.5f);
        shout("&6&lThe Hollow Sun&7: &f…up. &eTake me back up.");
        return true;
    }

    /**
     * @return true when the death cinematic finished and the body should be removed
     */
    /**
     * The sky over the Knight's Fall belongs to the fight: a low red sun while he stands, a sky that burns when he
     * swells, midnight when he collapses, and the world's own hour again once the star is gone.
     */
    private final de.aetherion.bossengine.fx.FightSky sky = new de.aetherion.bossengine.fx.FightSky();
    private Form skyForm;
    private static final long SKY_FALL = 12_700L;
    private static final long SKY_BURN = 13_050L;
    private static final long SKY_DARK = 18_000L;

    private void tickSky(Form form) {
        if (form != skyForm) {
            skyForm = form;
            sky.to(form == Form.COLLAPSE ? SKY_DARK : form == Form.GIANT ? SKY_BURN : SKY_FALL, 70);
        }
        sky.tick(center != null ? center : instance.getSpawnLocation());
    }

    boolean tick() {
        if (!isMine()) {
            return false;
        }
        blows.tick();
        if (isDying()) {
            if (skyForm != null) {
                skyForm = null;
                sky.home(160);
            }
            sky.tick(center != null ? center : instance.getSpawnLocation());
            return tickDeath();
        }
        LivingEntity entity = instance.getEntity();
        if (entity == null || !entity.isValid()) {
            return false;
        }
        clock++;
        tickSky(form());
        if (center == null) {
            measureArena();
        }
        if (entity.hasGravity()) {
            entity.setGravity(false);
        }
        tickScorches();
        if (introTick >= 0) {
            tickIntro(entity);
            tickHazards(entity);
            return false;
        }
        if (instance.isTransitioning()) {
            tickHazards(entity);
            return false;
        }
        Form form = form();
        refreshSilhouette(entity, form);
        keepHidden(entity, false);
        tickCooldowns();
        tickHazards(entity);
        if (posture > 0 && clock - postureAt > 500) {
            // A guard left alone mends, one parry's worth every 25 seconds.
            posture--;
            postureAt = clock;
        }
        if (tell != null) {
            tell.move(overHelm(entity));
        }
        if (tells != null) {
            tells.tick();
        }
        if (move != Move.NONE) {
            tickMove(entity, form);
        } else {
            maybeStartMove(entity, form);
            if (move == Move.NONE) {
                locomote(entity, form);
            }
        }
        ambient(entity, form);
        syncRig(entity);
        return false;
    }

    void beginTransition(BossPhase next) {
        if (!isMine() || next == null) {
            return;
        }
        LivingEntity entity = instance.getEntity();
        cancelMove(entity);
        fizzleHazards();
        exposedTicks = 0;
        beats.clear();
        beatFloor = 0;
        cinStart = entity != null && entity.isValid() ? entity.getLocation().clone() : center.clone();
        String id = next.getId();
        if ("collapse".equalsIgnoreCase(id)) {
            cinematic = Cinematic.STARFALL;
        } else if ("red_giant".equalsIgnoreCase(id)) {
            cinematic = Cinematic.IGNITION;
        } else {
            cinematic = Cinematic.HOLD;
        }
        if (entity == null || !entity.isValid()) {
            return;
        }
        entity.setGravity(false);
        World world = entity.getWorld();
        Location at = entity.getLocation();
        if (cinematic == Cinematic.IGNITION) {
            world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.2f, 0.6f);
            world.playSound(at, Sound.BLOCK_FIRE_AMBIENT, 1.4f, 0.5f);
            shout("&c&lThe Hollow Sun&7: &fFeel that? &cI am getting bigger.");
        } else if (cinematic == Cinematic.STARFALL) {
            world.playSound(at, Sound.BLOCK_BEACON_DEACTIVATE, 1.2f, 0.6f);
            world.playSound(at, Sound.ENTITY_WARDEN_HEARTBEAT, 1.4f, 0.6f);
            shout("&c&lThe Hollow Sun&7: &fNo — not like this — &4I am going out —");
        }
    }

    void tickTransition(int tick, int duration) {
        if (!isMine()) {
            return;
        }
        LivingEntity entity = instance.getEntity();
        if (entity == null || !entity.isValid()) {
            return;
        }
        if (cinematic == Cinematic.NONE) {
            // Body was rebuilt mid-transition: resume without replaying beats already past.
            beginTransition(instance.getPendingPhase());
            int base = cinematic == Cinematic.STARFALL ? STARFALL_BASE : IGNITION_BASE;
            beatFloor = scaled(tick, duration, base) + 1;
        }
        switch (cinematic) {
            case IGNITION -> tickIgnition(entity, scaled(tick, duration, IGNITION_BASE));
            case STARFALL -> tickStarfall(entity, scaled(tick, duration, STARFALL_BASE));
            default -> syncRig(entity);
        }
    }

    void finishTransition() {
        if (!isMine()) {
            return;
        }
        stopWhoosh();
        Cinematic done = cinematic;
        cinematic = Cinematic.NONE;
        coreOverride = null;
        coreBoost = 0.0;
        maceHeld = false;
        crownShown = CROWN_RAYS;
        maceShown = true;
        bodyPitch = 0.0f;
        LivingEntity entity = instance.getEntity();
        if (done == Cinematic.IGNITION) {
            hover = 1.2;
            hoverGoal = 1.2;
            flareCd = 60;
            prominenceCd = 150;
            starcallCd = 210;
            lanceCd = 100;
            coronaCd = 160;
            swipeCd = 20;
            breath = 20;
        } else if (done == Cinematic.STARFALL) {
            hover = 0.0;
            hoverGoal = 0.0;
            wellCd = 40;
            foldCd = 110;
            slamCd = 70;
            starcallCd = 220;
            lanceCd = 150;
            coronaCd = 9999;
            novaCd = 0;
            breath = 24;
            if (entity != null && entity.isValid() && center != null) {
                Location stand = entity.getLocation().clone();
                stand.setY(floorY);
                teleportBody(entity, stand);
            }
        }
        if (entity != null && entity.isValid()) {
            entity.setRotation(bodyYaw, 0.0f);
        }
    }

    // ------------------------------------------------------------------ arena

    private void measureArena() {
        Location spawn = instance.getSpawnLocation();
        World world = spawn.getWorld();
        if (world == null) {
            return;
        }
        Double floor = floorAt(world, spawn.getX(), spawn.getZ(), spawn.getY());
        floorY = floor == null ? spawn.getY() : floor;
        center = new Location(world, spawn.getX(), floorY, spawn.getZ());
        List<Double> edges = new ArrayList<>();
        int open = 0;
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2 / 24;
            double edge = -1;
            for (double r = 1.5; r <= 32.0; r += 0.75) {
                double x = center.getX() + Math.cos(a) * r;
                double z = center.getZ() + Math.sin(a) * r;
                Double y = floorAt(world, x, z, floorY);
                if (y == null || Math.abs(y - floorY) > 2.6) {
                    edge = r - 0.75;
                    break;
                }
            }
            if (edge < 0) {
                open++;
            } else {
                edges.add(edge);
            }
        }
        if (open >= 17 || edges.isEmpty()) {
            arenaRadius = 16.0;
        } else {
            edges.sort(Double::compare);
            arenaRadius = clamp(edges.get(edges.size() / 4), 6.0, 26.0);
        }
        int top = -1;
        for (int dy = 3; dy <= 40; dy++) {
            if (!world.getBlockAt(center.getBlockX(), (int) Math.floor(floorY) + dy, center.getBlockZ()).isPassable()) {
                top = dy;
                break;
            }
        }
        skyRise = top < 0 ? 20.0 : clamp(top - 5.0, 6.0, 20.0);
    }

    // ------------------------------------------------------------------ intro

    private void beginIntro(LivingEntity entity) {
        introTick = 0;
        coreBoost = 0.0;
        crownShown = 0;
        maceShown = false;
        visualForm = Form.MAIN;
        entity.setCustomNameVisible(false);
        EntityEquipment eq = entity.getEquipment();
        if (eq != null) {
            eq.setHelmet(null);
            eq.setChestplate(null);
            eq.setLeggings(null);
            eq.setBoots(null);
            eq.setItemInMainHand(null);
            eq.setItemInOffHand(null);
        }
        if (center != null) {
            Location stand = center.clone();
            stand.setYaw(bodyYaw);
            teleportBody(entity, stand);
        }
    }

    /*
     * Arrival: a star streaks in from the sky, the whoosh cuts on impact, and the armor
     * assembles itself around the core piece by piece: boots, legs, chest, helm, crown, mace.
     */
    private void tickIntro(LivingEntity entity) {
        introTick++;
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        Location land = center.clone();
        Vector from = new Vector(0.55, 1.0, 0.35).normalize();
        Location sky = land.clone().add(from.clone().multiply(34.0));
        if (introTick == 1) {
            startWhoosh(land, 1.0f, 0.75f);
            world.playSound(land, Sound.BLOCK_BEACON_ACTIVATE, 1.4f, 0.5f);
            introStar = spawnBlock(sky, "star", Material.SHROOMLIGHT.createBlockData(), GOLD, 1);
            introPrev = sky.clone();
        }
        if (introTick <= INTRO_IMPACT) {
            double p = introTick / (double) INTRO_IMPACT;
            Location at = lerp(sky, land.clone().add(0, 1.2, 0), Math.pow(p, 2.2));
            if (introStar != null && introStar.isValid()) {
                introStar.teleport(flat(at));
                ease(introStar, centered(new Quaternionf().rotateY(introTick * 0.5f).rotateX(0.6f), 1.2f), 1);
            }
            streak(world, introPrev, at, SOLAR, true);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FLAME, 4, Math.max(0.2, 0.2), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FIREWORK, 2, Math.max(0.3, 0.3), null);
            introPrev = at.clone();
            if (introTick % 2 == 0) {
                ring(world, land.clone().add(0, 0.12, 0), 0.8 + 4.2 * (1.0 - p), GOLD, 1.2f);
            }
            if (introTick == INTRO_IMPACT - 8) {
                world.playSound(land, Sound.ENTITY_WITHER_SHOOT, 1.0f, 0.5f);
            }
        }
        if (introTick == INTRO_IMPACT) {
            stopWhoosh();
            if (introStar != null && introStar.isValid()) {
                introStar.remove();
            }
            introStar = null;
            Location mid = land.clone().add(0, 0.6, 0);
            de.aetherion.bossengine.fx.ShapeFx.puff(mid, Particle.FLASH, 1, Math.max(0, 0), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(mid, Particle.EXPLOSION_EMITTER, 1, Math.max(0, 0), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(mid, Particle.LAVA, 8, Math.max(1.2, 1.2), null);
            floorBurst(world, land, 24, 1.6);
            burst(world, mid, Particle.END_ROD, 14, 0.45);
            world.playSound(land, Sound.ENTITY_GENERIC_EXPLODE, 1.8f, 0.55f);
            world.playSound(land, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.6f, 0.6f);
            world.playSound(land, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 0.7f);
            waves.add(new Shockwave(land.clone(), 0.8, 0.8, arenaRadius + 1.0, GOLD, 0.0, 0));
            blows.arrival(land, 4.0);
            crater(land, 2.6, Material.MAGMA_BLOCK, Material.BLACKSTONE, 90);
            afterglows.add(new Afterglow(Afterglow.SMOKE, land.clone(), null, 50));
            for (Player player : fighters()) {
                Vector push = player.getLocation().toVector().subtract(land.toVector()).setY(0);
                double d = push.length();
                if (d < 5.0 && d > 0.01) {
                    player.setVelocity(push.normalize().multiply(0.75).setY(0.38));
                }
            }
            spawnCore(entity);
            spawnArmor(entity, false);
            coreBoost = 0.6;
        }
        if (introTick > INTRO_IMPACT) {
            coreBoost *= 0.9;
            int[] at = {38, 42, 46, 50};
            for (int i = 0; i < at.length; i++) {
                if (introTick == at[i]) {
                    if (armor != null) {
                        armor.show(HollowArmor.Group.values()[i], corePos(entity));
                    }
                    double y = entity.getHeight() * (0.1 + 0.28 * i);
                    Location piece = entity.getLocation().clone().add(0, y, 0);
                    de.aetherion.bossengine.fx.ShapeFx.puff(piece, Particle.ELECTRIC_SPARK, 14, Math.max(0.35, 0.35), null);
                    de.aetherion.bossengine.fx.ShapeFx.puff(piece, Particle.FLAME, 6, Math.max(0.3, 0.3), null);
                    world.playSound(piece, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.2f, 0.6f + i * 0.08f);
                    world.playSound(piece, Sound.BLOCK_ANVIL_PLACE, 0.35f, 1.4f + i * 0.1f);
                }
            }
            if (introTick == 53) {
                spawnCrown(entity);
                crownShown = 0;
            }
            if (introTick >= 53 && introTick < 53 + CROWN_RAYS) {
                crownShown = introTick - 52;
                world.playSound(entity.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 0.9f + crownShown * 0.12f);
            }
            if (introTick == 58) {
                spawnMace(entity);
                maceShown = true;
                world.playSound(entity.getLocation(), Sound.ITEM_MACE_SMASH_AIR, 1.1f, 0.6f);
                de.aetherion.bossengine.fx.ShapeFx.puff(corePos(entity), Particle.ELECTRIC_SPARK, 20, Math.max(0.6, 0.6), null);
            }
            syncRig(entity);
        }
        if (introTick >= INTRO_TICKS) {
            introTick = -1;
            introDone = true;
            crownShown = CROWN_RAYS;
            maceShown = true;
            silhouette = Form.MAIN;
            entity.setCustomNameVisible(instance.getTemplate().getOptions().isCustomNameVisible());
            world.playSound(land, Sound.BLOCK_BELL_RESONATE, 1.0f, 0.7f);
            world.playSound(land, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 1.0f, 0.6f);
            titleNear("&6&lTHE HOLLOW SUN", "&7A star fell. It wears the forge home.");
            shout("&6&lThe Hollow Sun&7: &fI fell for a thousand years. &eYou will not keep me down here.");
            resetCooldowns();
            breath = 24;
        }
    }

    // ------------------------------------------------------------------ core loop

    private void resetCooldowns() {
        swipeCd = 20;
        lanceCd = 60;
        slamCd = 70;
        starcallCd = 150;
        coronaCd = 160;
        flareCd = 80;
        prominenceCd = 120;
        wellCd = 60;
        foldCd = 90;
        novaCd = 0;
        breath = 30;
    }

    private void tickCooldowns() {
        swipeCd = Math.max(0, swipeCd - 1);
        lanceCd = Math.max(0, lanceCd - 1);
        slamCd = Math.max(0, slamCd - 1);
        starcallCd = Math.max(0, starcallCd - 1);
        coronaCd = Math.max(0, coronaCd - 1);
        flareCd = Math.max(0, flareCd - 1);
        prominenceCd = Math.max(0, prominenceCd - 1);
        wellCd = Math.max(0, wellCd - 1);
        foldCd = Math.max(0, foldCd - 1);
        novaCd = Math.max(0, novaCd - 1);
        if (move == Move.NONE && breath > 0) {
            breath--;
        }
        if (exposedTicks > 0) {
            exposedTicks--;
        }
        coreKick *= 0.82;
        if (move == Move.NONE) {
            coreBoost *= 0.9;
        }
    }

    private int breathFor(Form form) {
        return switch (form) {
            case MAIN -> 24;
            case GIANT -> 16;
            // the Collapse barely draws breath between blows (Robb 2026-12-17: "in seiner dritten Phase aggressiver")
            case COLLAPSE -> 5;
        };
    }

    private void maybeStartMove(LivingEntity entity, Form form) {
        if (breath > 0) {
            return;
        }
        List<Player> fighters = fighters();
        if (fighters.isEmpty()) {
            return;
        }
        Location at = entity.getLocation();
        Player near = nearest(at, fighters);
        double nd = near == null ? 99.0 : horizontal(near.getLocation(), at);
        int crowd = 0;
        for (Player player : fighters) {
            if (horizontal(player.getLocation(), at) <= 4.6) {
                crowd++;
            }
        }
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (openingMove) {
            openingMove = false;
            beginLance(entity, fighters);
            return;
        }
        switch (form) {
            case MAIN -> {
                if (crowd >= 2 && coronaCd <= 0) {
                    beginCorona(entity);
                } else if (nd <= 3.6 && swipeCd <= 0 && roll < 50) {
                    beginSwipe(entity, near);
                } else if (nd <= 6.2 && slamCd <= 0 && roll < 70) {
                    beginSlam(entity, near);
                } else if (nd <= 3.2 && coronaCd <= 0 && roll < 30) {
                    beginCorona(entity);
                } else if (starcallCd <= 0 && roll < 45) {
                    beginStarcall(entity, fighters);
                } else if (lanceCd <= 0 && (nd > 5.0 || roll < 40)) {
                    beginLance(entity, fighters);
                } else if (nd <= 3.6 && swipeCd <= 0) {
                    beginSwipe(entity, near);
                }
            }
            case GIANT -> {
                Player far = farthest(at, fighters, 40.0);
                double fd = far == null ? 0.0 : horizontal(far.getLocation(), at);
                if (foldCd <= 0 && fd > 9.0) {
                    // the Red Giant does not wait for you to come back: he folds onto whoever keeps away
                    beginFold(entity, fighters);
                } else if (flareCd <= 0 && roll < 35) {
                    beginFlare(entity);
                } else if (crowd >= 2 && coronaCd <= 0) {
                    beginCorona(entity);
                } else if (prominenceCd <= 0 && roll < 50) {
                    beginProminence(entity, fighters);
                } else if (starcallCd <= 0 && roll < 45) {
                    beginStarcall(entity, fighters);
                } else if (nd <= 3.8 && swipeCd <= 0 && roll < 60) {
                    beginSwipe(entity, near);
                } else if (lanceCd <= 0) {
                    beginLance(entity, fighters);
                } else if (nd <= 3.8 && swipeCd <= 0) {
                    beginSwipe(entity, near);
                }
            }
            case COLLAPSE -> {
                if (novaCd <= 0 && instance.healthPercent() <= 15.0) {
                    beginNova(entity);
                } else if (well == null && wellCd <= 0 && roll < 40) {
                    beginWell(entity, fighters);
                } else if (foldCd <= 0 && (nd > 6.0 || roll < 35)) {
                    beginFold(entity, fighters);
                } else if (nd <= 6.2 && slamCd <= 0 && roll < 80) {
                    beginSlam(entity, near);
                } else if (starcallCd <= 0 && roll < 55) {
                    beginStarcall(entity, fighters);
                } else if (lanceCd <= 0) {
                    beginLance(entity, fighters);
                } else if (nd <= 3.6 && swipeCd <= 0) {
                    beginSwipe(entity, near);
                }
            }
        }
        if (move == Move.NONE) {
            // nothing came up on the dice: he still never stands about while a blow is ready
            pressOn(entity, form, fighters, near, nd);
        }
    }

    /**
     * The fallback after the dice: the closest ready blow for the distance. Up close the mace, at middle range the
     * slam, far away the lance, the stars or (Red Giant, Collapse) the fold. Robb 2026-12-11: he often looked
     * "zero aggressive", walking while every move was ready but the roll said no.
     */
    private void pressOn(LivingEntity entity, Form form, List<Player> fighters, Player near, double nd) {
        if (near == null) {
            return;
        }
        if (nd <= 3.8 && swipeCd <= 0) {
            beginSwipe(entity, near);
        } else if (nd <= 6.2 && slamCd <= 0) {
            beginSlam(entity, near);
        } else if (form != Form.MAIN && foldCd <= 0 && nd > 7.0) {
            beginFold(entity, fighters);
        } else if (nd > 5.0 && lanceCd <= 0) {
            beginLance(entity, fighters);
        } else if (nd > 5.0 && starcallCd <= 0) {
            beginStarcall(entity, fighters);
        }
    }

    private void tickMove(LivingEntity entity, Form form) {
        if (form == Form.GIANT && move != Move.FLARE) {
            settleHover(entity);
        }
        switch (move) {
            case SWIPE -> tickSwipe(entity, form);
            case LANCE -> tickLance(entity, form);
            case SLAM -> tickSlam(entity, form);
            case STARCALL -> tickStarcall(entity, form);
            case CORONA -> tickCorona(entity, form);
            case FLARE -> tickFlare(entity);
            case PROMINENCE -> tickProminence(entity);
            case WELL -> tickWellCast(entity);
            case FOLD -> tickFold(entity, form);
            case NOVA -> tickNova(entity);
            case BROKEN -> tickBroken(entity);
            default -> endMove();
        }
    }

    private void start(Move next, Player target) {
        if (next != null && instance.getEntity() != null) {
            switch (next) {
                case NOVA, STARCALL -> de.aetherion.core.api.Vfx.own(instance.getEntity().getLocation(), "exile.sun.nova", 3.0f, 1.0f);
                case SWIPE, SLAM -> de.aetherion.core.api.Vfx.own(instance.getEntity().getLocation(), "exile.sun.slam", 3.0f, 1.0f);
                default -> {
                }
            }
        }
        move = next;
        actionTick = 0;
        moveTarget = target == null ? null : target.getUniqueId();
        LivingEntity caster = instance.getEntity();
        if (caster != null && next != Move.SWIPE && next != Move.BROKEN && next != Move.NONE) {
            // a cast draws breath: the star pulls light in before it speaks
            blows.gather(corePos(caster), 3.2, 12, tellColor(form()));
        }
    }

    private void endMove() {
        if (tell != null) {
            tell.remove();
            tell = null;
        }
        move = Move.NONE;
        actionTick = 0;
        maceHeld = false;
        coreOverride = null;
        bodyPitch = 0.0f;
        for (Display rod : windupLances) {
            discard(rod);
        }
        windupLances.clear();
        breath = breathFor(form());
    }

    /** Transition or death interrupts: nothing half-drawn survives, and fold never leaves him tiny. */
    private void cancelMove(LivingEntity entity) {
        if (entity != null && entity.isValid()) {
            restoreScale(entity);
        }
        if (tells != null) {
            tells.clear();
        }
        tell = null;
        swingsLeft = 0;
        if (move == Move.BROKEN) {
            maceShown = true;
            if (armor != null) {
                armor.reassemble();
            }
        }
        folded = false;
        rigScale = 1.0;
        for (Display beam : flareBeams) {
            discard(beam);
        }
        flareBeams.clear();
        discard(novaShell);
        novaShell = null;
        novaStage = 0;
        move = Move.NONE;
        actionTick = 0;
        maceHeld = false;
        coreOverride = null;
        bodyPitch = 0.0f;
        for (Display rod : windupLances) {
            discard(rod);
        }
        windupLances.clear();
    }

    private Player target() {
        if (moveTarget == null) {
            return null;
        }
        Player player = Bukkit.getPlayer(moveTarget);
        return vulnerable(player) && center != null && player.getWorld().equals(center.getWorld()) ? player : null;
    }

    private void teach(Move which, String title, String sub) {
        if (taught.add(which)) {
            titleNear(title, sub);
        } else {
            actionBar(sub);
        }
    }

    private Form form() {
        BossPhase phase = instance.getCurrentPhase();
        String id = phase == null ? "" : phase.getId();
        if ("collapse".equalsIgnoreCase(id)) {
            return Form.COLLAPSE;
        }
        if ("red_giant".equalsIgnoreCase(id)) {
            return Form.GIANT;
        }
        return Form.MAIN;
    }

    private double power(double main, double giant, double collapse) {
        return switch (form()) {
            case MAIN -> main;
            case GIANT -> giant;
            case COLLAPSE -> collapse;
        };
    }

    /**
     * Every phase hits harder than the one before (Robb 2026-12-11: "mit jeder Phase deutlich aggressiver, das ist
     * das Exile, T3-Bosse sollen scheppern"): the Red Giant a fifth harder, the Collapse two fifths. Gear still
     * decides how many of them you live through ({@link BossHits#fiercer}).
     */
    private double fury(double power) {
        return BossHits.fiercer(power, switch (form()) {
            case MAIN -> 1.0;
            case GIANT -> 1.2;
            case COLLAPSE -> 1.5;
        });
    }

    /** Cooldowns per phase; every Collapse cooldown is a quarter shorter again (Robb 2026-12-17). */
    private int cd(int main, int giant, int collapse) {
        return switch (form()) {
            case MAIN -> main;
            case GIANT -> giant;
            case COLLAPSE -> (int) Math.round(collapse * 0.75);
        };
    }

    private Color tellColor(Form form) {
        return switch (form) {
            case MAIN -> GOLD;
            case GIANT -> FLARE;
            case COLLAPSE -> VIOLET;
        };
    }

    private void expose(int ticks, double mul) {
        exposedTicks = Math.max(exposedTicks, ticks);
        exposedMul = mul;
        // The combat kit's opening too: charged hits land its bonus while he is spent.
        Openings.open(instance.getEntity(), ticks);
        actionBar("&a✦ OPENING &8| &fhe is spent — hit him now");
        if (center != null && center.getWorld() != null) {
            LivingEntity entity = instance.getEntity();
            Location at = entity != null && entity.isValid() ? entity.getLocation() : center;
            center.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.1f, 1.8f);
            center.getWorld().playSound(at, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 1.6f);
        }
    }

    // ------------------------------------------------------------------ locomotion

    private void locomote(LivingEntity entity, Form form) {
        List<Player> fighters = fighters();
        Player target = nearest(entity.getLocation(), fighters);
        Location pos = entity.getLocation();
        if (target == null) {
            if (form == Form.GIANT) {
                settleHover(entity);
            }
            return;
        }
        Vector to = target.getLocation().toVector().subtract(pos.toVector()).setY(0);
        double dist = to.length();
        face(entity, to, form == Form.COLLAPSE ? 7.0f : 10.0f);
        if (form == Form.GIANT) {
            Location next = pos.clone();
            if (dist > 3.2) {
                next.add(to.clone().normalize().multiply(Math.min(0.15, dist - 3.2)));
            }
            clampBody(next, 1.0, pos);
            Double floor = floorAt(pos.getWorld(), next.getX(), next.getZ(), floorY + 1.0);
            double base = floor == null ? floorY : floor;
            hover = approach(hover, hoverGoal, 0.06);
            double wanted = base + hover + Math.sin(clock * 0.12) * 0.08;
            next.setY(approach(pos.getY(), wanted, 0.14));
            next.setYaw(bodyYaw);
            teleportBody(entity, next);
            return;
        }
        if (dist <= 2.3) {
            entity.setRotation(bodyYaw, bodyPitch);
            return;
        }
        double speed = form == Form.COLLAPSE ? 0.2 : 0.17;
        Vector step = to.clone().normalize().multiply(Math.min(speed, dist - 2.2));
        Location next = stepTo(entity, pos, step);
        if (next == null) {
            next = stepTo(entity, pos, new Vector(step.getX(), 0, 0));
        }
        if (next == null) {
            next = stepTo(entity, pos, new Vector(0, 0, step.getZ()));
        }
        if (next == null) {
            entity.setRotation(bodyYaw, bodyPitch);
            return;
        }
        next.setYaw(bodyYaw);
        teleportBody(entity, next);
        walked += step.length();
        double stride = form == Form.COLLAPSE ? 1.6 : 1.25;
        if (walked >= stride) {
            walked = 0;
            footfall(entity, form);
        }
    }

    private Location stepTo(LivingEntity entity, Location pos, Vector step) {
        Location next = pos.clone().add(step);
        clampBody(next, 1.2, pos);
        World world = pos.getWorld();
        Double floor = floorAt(world, next.getX(), next.getZ(), pos.getY());
        if (floor == null || floor - pos.getY() > 1.1 || pos.getY() - floor > 2.2) {
            return null;
        }
        int head = (int) Math.ceil(entity.getHeight());
        for (int dy = 2; dy < head; dy++) {
            if (!world.getBlockAt(next.getBlockX(), (int) Math.floor(floor) + dy, next.getBlockZ()).isPassable()) {
                return null;
            }
        }
        next.setY(approach(pos.getY(), floor, 0.4));
        return next;
    }

    private void settleHover(LivingEntity entity) {
        Location pos = entity.getLocation();
        Double floor = floorAt(pos.getWorld(), pos.getX(), pos.getZ(), floorY + 1.0);
        double base = floor == null ? floorY : floor;
        hover = approach(hover, hoverGoal, 0.08);
        double wanted = base + hover + Math.sin(clock * 0.12) * 0.08;
        if (Math.abs(pos.getY() - wanted) < 0.01 && Math.abs(pos.getYaw() - bodyYaw) < 0.5) {
            return;
        }
        Location next = pos.clone();
        next.setY(approach(pos.getY(), wanted, 0.16));
        next.setYaw(bodyYaw);
        teleportBody(entity, next);
    }

    private void glideTo(LivingEntity entity, Location goal, double speed, double lift) {
        Location pos = entity.getLocation();
        Vector to = goal.toVector().subtract(pos.toVector()).setY(0);
        Location next = pos.clone();
        double d = to.length();
        if (d > 0.02) {
            next.add(to.normalize().multiply(Math.min(speed, d)));
        }
        Double floor = floorAt(pos.getWorld(), next.getX(), next.getZ(), floorY + 1.0);
        double base = floor == null ? floorY : floor;
        hover = approach(hover, lift, 0.12);
        next.setY(approach(pos.getY(), base + hover, 0.2));
        next.setYaw(bodyYaw);
        next.setPitch(bodyPitch);
        teleportBody(entity, next);
    }

    private void face(LivingEntity entity, Vector dir, float maxDeg) {
        if (dir == null || dir.lengthSquared() < 1.0E-4) {
            return;
        }
        float wanted = yawOf(dir);
        float delta = wrapDeg(wanted - bodyYaw);
        delta = Math.max(-maxDeg, Math.min(maxDeg, delta));
        bodyYaw = wrapDeg(bodyYaw + delta);
        entity.setRotation(bodyYaw, bodyPitch);
    }

    private void footfall(LivingEntity entity, Form form) {
        Location feet = entity.getLocation();
        World world = feet.getWorld();
        if (form == Form.COLLAPSE) {
            world.playSound(feet, Sound.ENTITY_WARDEN_STEP, 0.9f, 0.55f);
            world.playSound(feet, Sound.BLOCK_NETHERITE_BLOCK_STEP, 0.8f, 0.5f);
            ring(world, feet.clone().add(0, 0.1, 0), 1.4, VIOLET, 0.9f);
            de.aetherion.bossengine.fx.ShapeFx.puff(feet, Particle.REVERSE_PORTAL, 6, Math.max(0.4, 0.4), null);
        } else {
            world.playSound(feet, Sound.BLOCK_NETHERITE_BLOCK_STEP, 0.75f, 0.65f);
            de.aetherion.bossengine.fx.ShapeFx.puff(feet.clone().add(0, 0.05, 0), Particle.SMALL_FLAME, 3, Math.max(0.25, 0.25), null);
        }
    }

    // ------------------------------------------------------------------ SWIPE

    /**
     * A mace swing, the parry lesson of this fight: a yellow "!" over the helm, F on the white
     * beat. A knight's chain: in the Main Sequence one or two swings, in the Collapse two or three,
     * forehand then backhand, and any follow-up may be held a beat longer than the arm says. The
     * mark turns white when the swing really comes, not when it looks like it will.
     */
    private void beginSwipe(LivingEntity entity, Player target) {
        start(Move.SWIPE, target);
        Form form = form();
        aim = flatDir(entity.getLocation(), target.getLocation(), fwd());
        windup = form == Form.COLLAPSE ? 9 : form == Form.GIANT ? 10 : 11;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        swingsLeft = switch (form) {
            case MAIN -> r.nextInt(2);
            case GIANT -> r.nextInt(2);
            case COLLAPSE -> 1 + r.nextInt(2);
        };
        swingSide = 1;
        chained = false;
        maceHeld = true;
        tell = tells.parry(overHelm(entity), windup + 1, TELL_SIZE);
        entity.getWorld().playSound(entity.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.8f, 0.8f);
    }

    private void tickSwipe(LivingEntity entity, Form form) {
        actionTick++;
        Location feet = entity.getLocation();
        double h = entity.getHeight();
        Player target = target();
        if (target != null && actionTick < windup - 3) {
            aim = steer(aim, flatDir(feet, target.getLocation(), aim), 0.25);
        }
        face(entity, aim, 14.0f);
        Vector f = aim.clone();
        Vector r = right(f).multiply(swingSide);
        if (actionTick <= windup) {
            double p = actionTick / (double) windup;
            maceGrip = feet.clone().add(r.clone().multiply(1.0)).add(f.clone().multiply(-0.3 * p)).add(0, h * 0.5 + 0.2 * p, 0);
            maceDir = blend(new Vector(0, -1, 0), r.clone().multiply(0.75).add(f.clone().multiply(-0.55)).add(new Vector(0, 0.25, 0)), easeInOut(p));
            boolean hot = actionTick >= windup - 2;
            if (actionTick % 3 == 1 || hot) {
                arcTell(feet, f, 3.9, 72.0, hot ? HOT : tellColor(form));
                blows.cone(feet, f, 3.9, 72.0, tellColor(form), hot);
            }
            if (actionTick == windup) {
                feet.getWorld().playSound(feet, Sound.ITEM_MACE_SMASH_AIR, 1.0f, 0.8f);
            }
            return;
        }
        if (actionTick == windup + 1) {
            maceGrip = feet.clone().add(f.clone().multiply(1.2)).add(0, h * 0.45, 0);
            maceDir = r.clone().multiply(-0.8).add(f.clone().multiply(0.6)).normalize();
            sweepArc(feet.clone().add(0, h * 0.42, 0), f, 3.4, tellColor(form));
            blows.cut(feet.clone().add(0, h * 0.42, 0), f, 3.7, -78.0 * swingSide, 78.0 * swingSide, 4, tellColor(form));
            World world = feet.getWorld();
            world.playSound(feet, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.1f, 0.55f);
            world.playSound(feet, Sound.ITEM_MACE_SMASH_AIR, 1.0f, 1.3f);
            world.playSound(feet, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.9f, 0.6f);
            // Follow-ups of a chain hit a little lighter: the chain is the threat, not each link.
            double power = power(30, 34, 38) * (chained ? 0.85 : 1.0);
            for (Player player : fighters()) {
                if (!inCone(feet, f, player.getLocation(), 3.9, 72.0)
                        || Math.abs(player.getLocation().getY() - feet.getY()) > 2.8) {
                    continue;
                }
                BossHits.hurt(player, entity, fury(power));
                blows.wound(player, 1.8);
                if (Parries.parried(player)) {
                    parried(entity, player);
                } else if (!Parries.avoided(player)) {
                    player.setVelocity(f.clone().multiply(0.65).add(r.clone().multiply(-0.3)).setY(0.32));
                }
            }
            return;
        }
        if (actionTick < windup + 8 || swingsLeft <= 0 && actionTick < windup + 11) {
            maceDir = steer(maceDir, new Vector(0, -1, 0), 0.2);
            return;
        }
        if (swingsLeft > 0 && move == Move.SWIPE) {
            // Next link: the other side, sometimes held a beat longer than the arm promises.
            swingsLeft--;
            chained = true;
            swingSide = -swingSide;
            actionTick = 0;
            int base = form == Form.COLLAPSE ? 9 : form == Form.GIANT ? 10 : 11;
            windup = ThreadLocalRandom.current().nextInt(3) == 0 ? base + 7 : base;
            tell = tells.parry(overHelm(entity), windup + 1, TELL_SIZE);
            feet.getWorld().playSound(feet, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.8f, 0.95f);
            return;
        }
        endMove();
        swipeCd = cd(30, 24, 16);
    }

    /** Where the "!" / "!!" hangs: over the helm. */
    private Location overHelm(LivingEntity entity) {
        return entity.getLocation().add(0, entity.getHeight() * 1.45 + 0.6, 0);
    }

    /**
     * A swing was parried: the mace is thrown back, the plates ring. Three of these and the guard
     * breaks ({@link #tickBroken}).
     */
    private void parried(LivingEntity entity, Player by) {
        posture++;
        postureAt = clock;
        coreKick = 0.2;
        maceDir = steer(maceDir, new Vector(0, 1, 0), 0.6);
        World world = entity.getWorld();
        Location chest = corePos(entity);
        blows.blast(chest.clone().add(maceDir.clone().multiply(1.2)), 1.2, HOT);
        world.playSound(chest, Sound.BLOCK_ANVIL_LAND, 1.2f, 0.7f);
        world.playSound(chest, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.4f, 0.5f);
        if (posture >= POSTURE) {
            beginBroken(entity);
        } else if (posture == 1) {
            actionBar("&eParried. &7The plates ring. &fThree in a row and his guard breaks.");
        }
    }

    /* ------------------------------------------------------------------ the broken guard */

    /**
     * Three parried swings: the guard breaks. Every plate drops to the floor, the mace falls, the
     * star hangs bare in the air. Hits on it are worth more and charged hits get the combat kit's
     * opening bonus, until the plates fly home.
     */
    private void beginBroken(LivingEntity entity) {
        cancelMove(entity);
        posture = 0;
        start(Move.BROKEN, null);
        maceShown = false;
        if (armor != null) {
            armor.collapse(floorY);
        }
        coreOverride = entity.getLocation().add(0, 0.9, 0);
        expose(BROKEN_TICKS, BROKEN_TAKEN);
        Openings.open(entity, BROKEN_TICKS);
        tells.finisher(corePos(entity));
        World world = entity.getWorld();
        Location chest = corePos(entity);
        blows.blast(chest, 2.8);
        blows.pulse(ground(entity.getLocation()), 0.6, 5.0, 10);
        blows.sign(chest.clone().add(0, 1.6, 0), 1.3, 30, HOT);
        world.playSound(chest, Sound.ITEM_SHIELD_BREAK, 1.6f, 0.5f);
        world.playSound(chest, Sound.BLOCK_NETHERITE_BLOCK_FALL, 1.4f, 0.6f);
        world.playSound(chest, Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 1.2f);
        actionBar("&6&lGUARD BROKEN &7· the plates are down, the star is bare: &ffinish it");
    }

    private void tickBroken(LivingEntity entity) {
        actionTick++;
        if (actionTick % 16 == 0 && actionTick < BROKEN_TICKS) {
            entity.getWorld().playSound(corePos(entity), Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f, 0.7f);
        }
        if (actionTick == BROKEN_TICKS) {
            if (armor != null) {
                armor.reassemble();
            }
            coreOverride = null;
            entity.getWorld().playSound(entity.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.4f, 0.6f);
            entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, 0.8f);
        }
        if (actionTick == BROKEN_TICKS + 8) {
            maceShown = true;
        }
        if (actionTick >= BROKEN_TICKS + 20) {
            endMove();
        }
    }

    // ------------------------------------------------------------------ SOLAR LANCE

    private void beginLance(LivingEntity entity, List<Player> fighters) {
        Player target = farthest(entity.getLocation(), fighters, 22.0);
        if (target == null) {
            target = nearest(entity.getLocation(), fighters);
        }
        if (target == null) {
            return;
        }
        Form form = form();
        start(Move.LANCE, target);
        windup = switch (form) {
            case MAIN -> 34;
            case GIANT -> 28;
            case COLLAPSE -> 21;
        };
        aim = flatDir(entity.getLocation(), target.getLocation(), fwd());
        tell = tells.roll(overHelm(entity), windup + 3, TELL_SIZE);
        laneOffsets = form == Form.COLLAPSE ? new double[]{0.0, -22.0, 22.0} : new double[]{0.0};
        lanceLen = form == Form.GIANT ? 20.0 : form == Form.COLLAPSE ? 17.0 : 18.0;
        // the lance reaches whoever it was thrown at, also a gunner standing far back
        lanceLen = Math.min(arenaRadius + 16.0, Math.max(lanceLen, horizontal(target.getLocation(), entity.getLocation()) + 4.0));
        maceHeld = false;
        for (Display rod : windupLances) {
            discard(rod);
        }
        windupLances.clear();
        Location core = corePos(entity);
        for (int i = 0; i < laneOffsets.length; i++) {
            windupLances.add(spawnBlock(core, "lance", Material.END_ROD.createBlockData(), tellColor(form), 2));
        }
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, 0.8f);
        world.playSound(entity.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.6f);
        teach(Move.LANCE, form == Form.COLLAPSE ? "&5TRI-LANCE" : "&6SOLAR LANCE",
                "&7The lit lane is the thrust. Step off it.");
    }

    private void tickLance(LivingEntity entity, Form form) {
        actionTick++;
        Location feet = entity.getLocation();
        World world = feet.getWorld();
        Player target = target();
        int w = windup;
        if (actionTick <= w) {
            double p = actionTick / (double) w;
            // the lane follows you, then holds still for the last beats (from the Red Giant on a little longer):
            // that is the moment to step off
            if (target != null && p < (form == Form.MAIN ? 0.64 : 0.7)) {
                Location ahead = Aim.lead(target, w - actionTick, form == Form.MAIN ? 0.3 : 0.55);
                aim = steer(aim, flatDir(feet, ahead, aim), form == Form.MAIN ? 0.18 : 0.26);
            }
            face(entity, aim, 10.0f);
            int remaining = w - actionTick;
            Location from = ground(feet);
            coreBoost = 0.25 * p;
            Color edge = tellColor(form);
            for (int i = 0; i < laneOffsets.length; i++) {
                Vector dir = rotateY(aim, Math.toRadians(laneOffsets[i]));
                drawLane(from, dir, lanceLen, 1.0, p, actionTick, remaining, edge);
                blows.lane(from, dir, lanceLen, 1.0, edge, remaining <= 8);
                Display rod = i < windupLances.size() ? windupLances.get(i) : null;
                if (rod == null || !rod.isValid()) {
                    continue;
                }
                double side = (i == 0 ? 0 : (i == 1 ? -1 : 1)) * 0.9;
                Location hold = feet.clone().add(0, entity.getHeight() * 0.95 + 0.25 * p, 0)
                        .add(right(aim).multiply(side)).add(dir.clone().multiply(-0.4));
                rod.teleport(flat(hold));
                Vector3f axis = new Vector3f((float) dir.getX(), -0.06f, (float) dir.getZ()).normalize();
                ease(rod, rod(axis, -1.6f, (float) (1.4 + 1.8 * p), 1.7f), 2);
                if (remaining == 8) {
                    setBlock(rod, Material.WHITE_STAINED_GLASS, null);
                }
                if (actionTick % 2 == 0) {
                    Location tip = hold.clone().add(dir.clone().multiply(1.6 + 1.8 * p));
                    converge(world, tip, 1.4, form == Form.COLLAPSE ? Particle.REVERSE_PORTAL : Particle.END_ROD, 3);
                }
            }
            fuse(feet, remaining);
            if (actionTick % 6 == 0) {
                world.playSound(feet, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.6f, 0.7f + (float) p);
            }
            if (actionTick % 4 == 1) {
                actionBar(remaining <= 8
                        ? "&f&l⚠ NOW &8| &fget off the lane!"
                        : "&6☀ SOLAR LANCE &8| &fstep off the lit lane &8| " + meter(remaining, w, "&6"));
            }
            if (actionTick == w) {
                world.playSound(feet, Sound.ITEM_TRIDENT_THROW, 1.3f, 0.6f);
                world.playSound(feet, Sound.ENTITY_BLAZE_SHOOT, 1.0f, 0.7f);
            }
            return;
        }
        if (actionTick == w + 1) {
            Location from = ground(feet).add(0, 1.15, 0);
            double power = power(44, 50, 52);
            for (int i = 0; i < laneOffsets.length; i++) {
                Vector dir = rotateY(aim, Math.toRadians(laneOffsets[i]));
                Display rod = i < windupLances.size() ? windupLances.get(i) : null;
                if (rod != null && rod.isValid()) {
                    rod.setTeleportDuration(1);
                }
                lances.add(new Lance(from.clone(), dir, lanceLen, 2.3, i * 3, rod, power, tellColor(form)));
            }
            windupLances.clear();
            coreBoost = -0.1;
            de.aetherion.bossengine.fx.ShapeFx.puff(corePos(entity), Particle.FLASH, 1, Math.max(0, 0), null);
            return;
        }
        if (actionTick >= w + 14) {
            endMove();
            lanceCd = cd(130, 100, 80);
        }
    }

    private void tickLances(LivingEntity entity) {
        Iterator<Lance> it = lances.iterator();
        while (it.hasNext()) {
            Lance lance = it.next();
            World world = lance.origin.getWorld();
            if (world == null) {
                discard(lance.rod);
                it.remove();
                continue;
            }
            if (lance.delay > 0) {
                lance.delay--;
                if (lance.delay == 0) {
                    world.playSound(lance.origin, Sound.ITEM_TRIDENT_THROW, 1.0f, 0.8f);
                }
                poseLance(lance);
                continue;
            }
            double prev = lance.traveled;
            lance.traveled = Math.min(lance.length, lance.traveled + lance.speed);
            Location a = lance.origin.clone().add(lance.dir.clone().multiply(prev));
            Location b = lance.origin.clone().add(lance.dir.clone().multiply(lance.traveled));
            poseLance(lance);
            streak(world, a, b, lance.color, false);
            blows.ribbon(a, b, 1.0, lance.color);
            if (lance.traveled > 0.5 && ((int) (lance.traveled * 2)) % 3 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(b, Particle.FLAME, 2, Math.max(0.1, 0.1), null);
            }
            for (Player player : fighters()) {
                if (lance.struck.contains(player.getUniqueId())) {
                    continue;
                }
                if (segmentDistance(player.getLocation().add(0, 0.9, 0), a, b) > 1.3) {
                    continue;
                }
                lance.struck.add(player.getUniqueId());
                BossHits.peril(player, entity, fury(lance.power));
                blows.wound(player, 2.2);
                player.setVelocity(lance.dir.clone().multiply(1.0).setY(0.35));
            }
            if (lance.traveled >= lance.length) {
                de.aetherion.bossengine.fx.ShapeFx.puff(b, Particle.FLASH, 1, Math.max(0, 0), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(b, Particle.ELECTRIC_SPARK, 18, Math.max(0.4, 0.4), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(b, Particle.FIREWORK, 10, Math.max(0.2, 0.2), null);
                world.playSound(b, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 0.6f);
                world.playSound(b, Sound.BLOCK_BASALT_BREAK, 0.9f, 0.7f);
                blows.blast(b, 1.5, lance.color);
                afterglows.add(new Afterglow(Afterglow.SCORCH, lance.origin.clone().subtract(0, 1.1, 0),
                        b.clone().subtract(0, 1.1, 0), 26));
                discard(lance.rod);
                it.remove();
            }
        }
    }

    private void poseLance(Lance lance) {
        if (lance.rod == null || !lance.rod.isValid()) {
            return;
        }
        Location tip = lance.origin.clone().add(lance.dir.clone().multiply(lance.traveled));
        lance.rod.teleport(flat(tip));
        Vector3f axis = new Vector3f((float) lance.dir.getX(), 0f, (float) lance.dir.getZ()).normalize();
        ease(lance.rod, rod(axis, -2.8f, 3.0f, 1.8f), 1);
    }

    // ------------------------------------------------------------------ GRAVITY MACE

    private void beginSlam(LivingEntity entity, Player target) {
        start(Move.SLAM, target);
        aim = flatDir(entity.getLocation(), target.getLocation(), fwd());
        windup = form() == Form.COLLAPSE ? 18 : form() == Form.GIANT ? 21 : 24;
        maceHeld = true;
        tell = tells.roll(overHelm(entity), windup + 1, TELL_SIZE);
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.55f);
        world.playSound(entity.getLocation(), Sound.BLOCK_NETHERITE_BLOCK_STEP, 0.8f, 0.5f);
        teach(Move.SLAM, "&6GRAVITY MACE", "&7Leave the lit cone before it lands.");
    }

    private void tickSlam(LivingEntity entity, Form form) {
        actionTick++;
        Location feet = entity.getLocation();
        double h = entity.getHeight();
        int w = windup;
        Player target = target();
        if (actionTick <= w) {
            double p = actionTick / (double) w;
            if (target != null && actionTick < w - 7) {
                aim = steer(aim, flatDir(feet, Aim.lead(target, w - actionTick, 0.4), aim), 0.26);
            }
            face(entity, aim, 12.0f);
            Vector f = aim.clone();
            Vector r = right(f);
            double lift = easeInOut(p);
            raise = Math.max(raise, lift * 0.6);
            maceGrip = feet.clone().add(0, h * (0.55 + 0.5 * lift), 0)
                    .add(r.clone().multiply(0.5 - 0.3 * lift)).add(f.clone().multiply(-0.25 * lift));
            maceDir = blend(new Vector(0, -1, 0), f.clone().multiply(-0.5).add(new Vector(0, 0.87, 0)), lift);
            bodyPitch = (float) (-12.0 * lift);
            int remaining = w - actionTick;
            if (actionTick % 2 == 0 || remaining <= 6) {
                coneTell(feet, f, 6.2, 56.0, p, remaining <= 6 && remaining % 2 == 0 ? HOT : tellColor(form));
                blows.cone(feet, f, 6.2, 56.0, tellColor(form), remaining <= 6);
            }
            fuse(feet, remaining);
            if (actionTick % 5 == 0) {
                feet.getWorld().playSound(feet, Sound.BLOCK_NETHERITE_BLOCK_STEP, 0.5f, 0.5f + (float) p * 0.5f);
            }
            if (actionTick % 4 == 1) {
                actionBar("&6⬇ GRAVITY MACE &8| &fleave the cone &8| " + meter(remaining, w, "&6"));
            }
            if (remaining == 3) {
                feet.getWorld().playSound(feet, Sound.ITEM_MACE_SMASH_AIR, 1.2f, 0.6f);
            }
            coreBoost = 0.15 * p;
            return;
        }
        if (actionTick == w + 1) {
            Vector f = aim.clone();
            Location impact = ground(feet.clone().add(f.clone().multiply(3.0)));
            maceGrip = feet.clone().add(f.clone().multiply(1.6)).add(0, 1.2, 0);
            maceDir = f.clone().multiply(0.55).add(new Vector(0, -0.84, 0)).normalize();
            bodyPitch = 18.0f;
            blows.chop(feet.clone().add(0, h * 0.6, 0), f, 4.2, 4);
            slamImpact(entity, feet, impact, f, form);
            return;
        }
        if (actionTick < w + 10) {
            return;
        }
        if (actionTick < w + 20) {
            double t = (actionTick - (w + 10)) / 10.0;
            Location idleGrip = idleMaceGrip(entity);
            maceGrip = lerp(maceGrip, idleGrip, 0.25 + t * 0.3);
            maceDir = steer(maceDir, idleMaceDir(), 0.2);
            bodyPitch = (float) (18.0 * (1.0 - t));
            return;
        }
        endMove();
        slamCd = cd(90, 80, 60);
    }

    private void slamImpact(LivingEntity entity, Location feet, Location impact, Vector f, Form form) {
        World world = impact.getWorld();
        blows.landing(impact, 4.4, form == Form.COLLAPSE ? VIOLET : EMBER);
        blows.shed(impact.clone().add(0, 0.3, 0), 2.2, 10);
        world.playSound(impact, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.5f, 0.7f);
        world.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.6f);
        world.playSound(impact, Sound.BLOCK_ANVIL_LAND, 0.5f, 0.5f);
        de.aetherion.bossengine.fx.ShapeFx.puff(impact.clone().add(0, 0.3, 0), Particle.EXPLOSION, 1, Math.max(0, 0), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(impact.clone().add(0, 0.4, 0), Particle.FLASH, 1, Math.max(0, 0), null);
        floorBurst(world, impact, 18, 1.2);
        de.aetherion.bossengine.fx.ShapeFx.puff(impact, Particle.LAVA, 6, Math.max(0.6, 0.6), null);
        List<Player> viewers = viewers(impact);
        Color crack = form == Form.COLLAPSE ? VIOLET : EMBER;
        Material hot = form == Form.COLLAPSE ? Material.CRYING_OBSIDIAN : Material.MAGMA_BLOCK;
        for (int i = -2; i <= 2; i++) {
            Vector ray = rotateY(f, Math.toRadians(i * 20.0 + ThreadLocalRandom.current().nextDouble(-6, 6)));
            double len = 2.5 + ThreadLocalRandom.current().nextDouble(1.8);
            Location end = impact.clone().add(ray.clone().multiply(len));
            line(world, impact.clone().add(0, 0.12, 0), end.clone().add(0, 0.12, 0), crack, 1.1f, 0.3);
            afterglows.add(new Afterglow(Afterglow.CRACK, impact.clone(), end, 30));
            for (double d = 0.6; d <= len; d += 1.0) {
                paintSurface(impact.clone().add(ray.clone().multiply(d)), d < 1.8 ? hot : Material.BLACKSTONE, 60, viewers);
            }
        }
        double power = power(44, 48, 50);
        for (Player player : fighters()) {
            if (!inCone(feet, f, player.getLocation(), 6.4, 58.0)
                    || Math.abs(player.getLocation().getY() - feet.getY()) > 3.0) {
                continue;
            }
            BossHits.peril(player, entity, fury(power));
            blows.wound(player, 2.0);
            if (!Parries.avoided(player)) {
                player.setVelocity(f.clone().multiply(0.7).setY(0.62));
            }
        }
        if (form == Form.COLLAPSE) {
            waves.add(new Shockwave(impact.clone(), 0.6, 0.45, 9.5, VIOLET, 30.0, 0));
            teachWave();
        }
    }

    // ------------------------------------------------------------------ STARCALL

    private void beginStarcall(LivingEntity entity, List<Player> fighters) {
        Form form = form();
        start(Move.STARCALL, null);
        maceHeld = true;
        int count = switch (form) {
            case MAIN -> 3;
            case GIANT -> 6;
            case COLLAPSE -> 9;
        };
        count += Math.min(3, Math.max(0, fighters.size() - 1));
        int spacing = form == Form.MAIN ? 9 : form == Form.GIANT ? 7 : 4;
        int fall = form == Form.MAIN ? 36 : form == Form.GIANT ? 30 : 26;
        for (int i = 0; i < count; i++) {
            Meteor meteor = new Meteor(8 + i * spacing, fall, form == Form.COLLAPSE, form == Form.GIANT && i % 2 == 1, i);
            // the ring follows its player until these last ticks, then holds: leave it now (Robb 2026-12-11: the
            // meteors often missed, they landed where you stood almost two seconds before)
            meteor.commit = form == Form.MAIN ? 18 : form == Form.GIANT ? 15 : 12;
            meteor.share = form == Form.MAIN ? 0.35 : form == Form.GIANT ? 0.6 : 0.75;
            meteors.add(meteor);
        }
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.1f, 0.6f);
        world.playSound(entity.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.35f, 0.5f);
        world.playSound(entity.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 0.8f, 0.7f);
        teach(Move.STARCALL, form == Form.COLLAPSE ? "&5DARK STARCALL" : "&6STARCALL",
                "&7Leave the rings before they close.");
    }

    private void tickStarcall(LivingEntity entity, Form form) {
        actionTick++;
        Location feet = entity.getLocation();
        double h = entity.getHeight();
        double p = Math.min(1.0, actionTick / 10.0);
        maceGrip = feet.clone().add(0, h * (0.6 + 0.55 * easeInOut(p)), 0).add(right(fwd()).multiply(0.45));
        maceDir = blend(new Vector(0, -1, 0), new Vector(0, 1, 0), easeInOut(p));
        Location head = maceGrip.clone().add(maceDir.clone().multiply(1.75));
        if (actionTick % 2 == 0) {
            de.aetherion.bossengine.fx.ShapeFx.puff(head, form == Form.COLLAPSE ? Particle.REVERSE_PORTAL : Particle.END_ROD, 0, Math.max(0, 0), null);
        }
        coreBoost = 0.15 + 0.1 * Math.sin(actionTick * 0.5);
        Player near = nearest(feet, fighters());
        if (near != null) {
            face(entity, near.getLocation().toVector().subtract(feet.toVector()).setY(0), 6.0f);
        }
        if (actionTick >= 26) {
            endMove();
            starcallCd = cd(220, 170, 120);
        }
    }

    private void tickMeteors(LivingEntity entity) {
        Iterator<Meteor> it = meteors.iterator();
        while (it.hasNext()) {
            Meteor m = it.next();
            m.age++;
            if (!m.locked) {
                if (m.age < m.delay) {
                    continue;
                }
                if (!lockMeteor(m)) {
                    it.remove();
                    continue;
                }
                continue;
            }
            World world = m.ground.getWorld();
            double p = m.age / (double) m.fall;
            int remaining = m.fall - m.age;
            if (remaining > m.commit) {
                aimMeteor(m, remaining);
            } else if (remaining == m.commit) {
                world.playSound(m.ground, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 0.7f, m.dark ? 0.6f : 0.9f);
            }
            Color edge = m.dark ? VIOLET : tellColor(form());
            if (m.age % 2 == 0 || remaining <= 6) {
                Color c = remaining <= 6 && remaining % 2 == 0 ? HOT : edge;
                blows.ground(m.ground, m.radius, edge, remaining <= 6);
                ring(world, m.ground.clone().add(0, 0.14, 0), Math.max(0.2, m.radius * (1.0 - p)), c, 0.8f);
            }
            if (remaining == 8 || remaining == 4 || remaining == 1) {
                world.playSound(m.ground, Sound.BLOCK_NOTE_BLOCK_HAT, 0.5f, remaining <= 1 ? 1.9f : 1.4f);
            }
            if (p >= 0.3) {
                if (m.rock == null) {
                    m.rock = spawnBlock(m.sky, "meteor", (m.dark ? Material.CRYING_OBSIDIAN : Material.MAGMA_BLOCK).createBlockData(),
                            m.dark ? PHOTON : EMBER, 1);
                    m.crust = spawnBlock(m.sky, "crust", (m.dark ? Material.BLACK_CONCRETE : Material.BLACKSTONE).createBlockData(), null, 1);
                    m.prev = m.sky.clone();
                }
                double q = (p - 0.3) / 0.7;
                Location at = lerp(m.sky, m.ground.clone().add(0, 0.6, 0), q * q);
                float turn = m.age * 0.35f;
                place(m.rock, at, centered(new Quaternionf().rotateY(turn).rotateX(turn * 0.7f), 1.3f), 1);
                place(m.crust, at, centered(new Quaternionf().rotateZ(turn * 0.8f).rotateY(0.6f), 1.0f), 1);
                if (m.dark) {
                    de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.SOUL_FIRE_FLAME, 3, Math.max(0.25, 0.25), null);
                    de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.REVERSE_PORTAL, 4, Math.max(0.3, 0.3), null);
                } else {
                    de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FLAME, 3, Math.max(0.25, 0.25), null);
                    if (m.age % 3 == 0) {
                        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.LAVA, 1, Math.max(0.2, 0.2), null);
                    }
                }
                de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.LARGE_SMOKE, 1, Math.max(0.2, 0.2), null);
                if (m.age % 3 == 0) {
                    line(world, at, m.ground.clone().add(0, 0.2, 0), m.dark ? VOID : SOOT, 0.6f, 1.6);
                }
                blows.ribbon(m.prev, at, 0.9, m.dark ? VIOLET : EMBER);
                m.prev = at;
            }
            if (m.age >= m.fall) {
                meteorImpact(entity, m);
                discard(m.rock);
                discard(m.crust);
                it.remove();
            }
        }
    }

    private boolean lockMeteor(Meteor m) {
        List<Player> fighters = fighters();
        Location spot;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (fighters.isEmpty()) {
            if (center == null) {
                return false;
            }
            double a = random.nextDouble(Math.PI * 2);
            double r = random.nextDouble(arenaRadius * 0.8);
            spot = center.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
        } else {
            Player mark = fighters.get(m.index % fighters.size());
            m.target = mark.getUniqueId();
            // a scatter star (Red Giant) cuts him off: it leads more than his whole walk
            spot = Aim.lead(mark, m.fall, m.scatter ? 1.25 : m.share);
        }
        clampToReach(spot, 1.0);
        m.ground = ground(spot);
        Vector out = m.ground.toVector().subtract(center.toVector()).setY(0);
        if (out.lengthSquared() < 1.0) {
            double a = random.nextDouble(Math.PI * 2);
            out = new Vector(Math.cos(a), 0, Math.sin(a));
        }
        out.normalize();
        m.lift = out.multiply(9.0).add(new Vector(0, 24.0, 0));
        m.sky = m.ground.clone().add(m.lift);
        m.locked = true;
        m.age = 0;
        m.ground.getWorld().playSound(m.ground, Sound.BLOCK_BEACON_POWER_SELECT, 0.45f, m.dark ? 0.5f : 1.3f);
        return true;
    }

    /** Moves a meteor's ring to where its player is going, while it still follows him. */
    private void aimMeteor(Meteor m, int remaining) {
        Player mark = m.target == null ? null : Bukkit.getPlayer(m.target);
        if (!vulnerable(mark) || center == null || mark.getWorld() != center.getWorld()) {
            return;
        }
        Location spot = Aim.lead(mark, remaining, m.scatter ? 1.25 : m.share);
        clampToReach(spot, 1.0);
        m.ground = ground(spot);
        m.sky = m.ground.clone().add(m.lift);
    }

    private void meteorImpact(LivingEntity entity, Meteor m) {
        World world = m.ground.getWorld();
        Location at = m.ground.clone().add(0, 0.3, 0);
        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FLASH, 1, Math.max(0, 0), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.EXPLOSION, 2, Math.max(0.4, 0.4), null);
        floorBurst(world, m.ground, 30, 1.0);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.1f, 0.8f);
        world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 0.6f);
        world.playSound(at, Sound.BLOCK_BASALT_BREAK, 1.0f, 0.6f);
        if (m.dark) {
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.REVERSE_PORTAL, 40, Math.max(1.2, 1.2), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at.clone().add(0, 0.4, 0), Particle.SONIC_BOOM, 1, Math.max(0, 0), null);
            afterglows.add(new Afterglow(Afterglow.VOID_PULL, m.ground.clone(), null, 18));
        } else {
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.LAVA, 12, Math.max(0.8, 0.8), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FLAME, 20, Math.max(1.0, 1.0), null);
        }
        crater(m.ground, 1.3, m.dark ? Material.CRYING_OBSIDIAN : Material.MAGMA_BLOCK, Material.BLACKSTONE, 70);
        afterglows.add(new Afterglow(Afterglow.SMOKE, m.ground.clone(), null, 28));
        double power = m.dark ? 46 : power(40, 44, 46);
        double r2 = (m.radius + 0.2) * (m.radius + 0.2);
        for (Player player : fighters()) {
            Location pl = player.getLocation();
            if (horizontalSq(pl, m.ground) > r2 || Math.abs(pl.getY() - m.ground.getY()) > 2.5) {
                continue;
            }
            BossHits.peril(player, entity, fury(power));
            blows.wound(player, 1.8);
            Vector out = pl.toVector().subtract(m.ground.toVector()).setY(0);
            if (out.lengthSquared() < 0.01) {
                out = new Vector(0.01, 0, 0);
            }
            player.setVelocity(out.normalize().multiply(0.7).setY(0.5));
        }
    }

    // ------------------------------------------------------------------ CORONA

    private void beginCorona(LivingEntity entity) {
        start(Move.CORONA, null);
        windup = form() == Form.GIANT ? 22 : 26;
        maceHeld = false;
        tell = tells.roll(overHelm(entity), windup + 1, TELL_SIZE);
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.BLOCK_FIRE_AMBIENT, 1.2f, 0.6f);
        world.playSound(entity.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.9f, 0.5f);
        teach(Move.CORONA, "&eCORONA", "&7Back out of the ring. Then punish.");
    }

    private void tickCorona(LivingEntity entity, Form form) {
        actionTick++;
        Location feet = entity.getLocation();
        World world = feet.getWorld();
        int w = windup;
        if (actionTick <= w) {
            double p = actionTick / (double) w;
            int remaining = w - actionTick;
            coreBoost = 0.55 * p;
            raise = Math.max(raise, p);
            Color c = remaining <= 6 && remaining % 2 == 0 ? HOT : tellColor(form);
            blows.ground(ground(feet), CORONA_R, tellColor(form), remaining <= 6);
            double start = Math.toRadians(bodyYaw + 90.0);
            if (actionTick % 2 == 0 || remaining <= 6) {
                ringArc(feet, CORONA_R, start, 0.0, p, new Particle.DustOptions(c, 1.3f), 0.12);
            }
            if (actionTick % 4 == 0) {
                ringArc(feet, CORONA_R, start, p, 1.0, new Particle.DustOptions(SOOT, 0.7f), 0.12);
            }
            if (actionTick % 3 == 0) {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (int i = 0; i < 3; i++) {
                    double a = random.nextDouble(Math.PI * 2);
                    double r = random.nextDouble(CORONA_R);
                    de.aetherion.bossengine.fx.ShapeFx.puff(feet.clone().add(Math.cos(a) * r, 0.1, Math.sin(a) * r), Particle.FLAME, 0, Math.max(0, 0), null);
                }
            }
            if (actionTick % 5 == 0) {
                world.playSound(feet, Sound.BLOCK_BEACON_AMBIENT, 0.9f, 0.6f + (float) p);
            }
            fuse(feet, remaining);
            if (actionTick % 4 == 1) {
                actionBar("&e✹ CORONA &8| &fback out of the ring &8| " + meter(remaining, w, "&e"));
            }
            return;
        }
        if (actionTick == w + 1) {
            Location core = corePos(entity);
            blows.blast(core, 2.4, tellColor(form));
            blows.pulse(ground(feet), 0.8, CORONA_R + 1.2, 10, tellColor(form));
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.FLASH, 1, Math.max(0, 0), null);
            burst(world, core, Particle.FLAME, 36, 0.35);
            burst(world, core, Particle.END_ROD, 20, 0.3);
            world.playSound(core, Sound.ENTITY_BLAZE_SHOOT, 1.3f, 0.5f);
            world.playSound(core, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.4f);
            world.playSound(core, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.1f, 0.8f);
            waves.add(new Shockwave(ground(feet), 0.8, 0.9, CORONA_R + 1.2, tellColor(form), 0.0, 0));
            double power = power(36, 40, 40);
            for (Player player : fighters()) {
                Location pl = player.getLocation();
                if (horizontal(pl, feet) > CORONA_R + 0.3 || Math.abs(pl.getY() - feet.getY()) > 3.5) {
                    continue;
                }
                BossHits.peril(player, entity, fury(power));
                blows.wound(player, 1.8);
                Vector out = pl.toVector().subtract(feet.toVector()).setY(0);
                if (out.lengthSquared() < 0.01) {
                    out = fwd();
                }
                player.setVelocity(out.normalize().multiply(1.25).setY(0.45));
                if (form == Form.GIANT) {
                    player.setFireTicks(Math.max(player.getFireTicks(), 40));
                }
            }
            coreBoost = -0.3;
            expose(36, 1.25);
            return;
        }
        if (actionTick >= w + 12) {
            endMove();
            coronaCd = cd(200, 160, 140);
        }
    }

    // ------------------------------------------------------------------ SOLAR FLARE (Red Giant)

    private void beginFlare(LivingEntity entity) {
        start(Move.FLARE, null);
        flareAngle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        flarePrev = flareAngle;
        flareSpin = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
        hoverGoal = 3.4;
        maceHeld = false;
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 0.5f);
        world.playSound(entity.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.1f, 0.6f);
        teach(Move.FLARE, "&cSOLAR FLARE", "&7Run ahead of the beams — or jump them.");
    }

    /*
     * Two beams sweep the platform like clock hands. Thin = tell, thick and bright = live.
     * Chevrons show travel. Mid-sweep the beams stop, strobe white, and reverse.
     * The beam is 0.9 tall: a clean jump clears it.
     */
    private void tickFlare(LivingEntity entity) {
        actionTick++;
        int t = actionTick;
        World world = entity.getWorld();
        double reach = arenaRadius + 0.6;
        glideTo(entity, center, t <= 22 ? 0.35 : 0.5, t < 152 ? 3.4 : 1.2);
        coreBoost = Math.min(0.45, coreBoost + 0.02);
        Vector beamDir = new Vector(Math.cos(flareAngle), 0, Math.sin(flareAngle));
        face(entity, beamDir, 20.0f);
        Location base = center.clone().add(0, 0.05, 0);
        if (t == 24) {
        blows.seal(base, 1.0, 7.0, 26, FLARE);
            for (int k = 0; k < 2; k++) {
                flareBeams.add(spawnBlock(base, "beam", Material.ORANGE_STAINED_GLASS.createBlockData(), FLARE, 2));
            }
        }
        if (t >= 24 && t < 50) {
            double grow = Math.min(1.0, (t - 24) / 18.0);
            for (int k = 0; k < flareBeams.size(); k++) {
                poseBeam(flareBeams.get(k), base, flareAngle + k * Math.PI, 0.8, (reach - 0.8) * grow, 0.2f, 0.16f);
            }
            if (t % 2 == 0) {
                for (int k = 0; k < 2; k++) {
                    double a = flareAngle + k * Math.PI;
                    beamGuide(world, a, reach, flareSpin, FLARE);
                }
            }
            if (t % 4 == 0) {
                actionBar("&c☀ SOLAR FLARE &8| &frun with the light, or jump it &8| " + meter(50 - t, 26, "&c"));
            }
            fuse(center, 50 - t);
            return;
        }
        if (t == 50) {
        blows.blast(corePos(entity), 2.2, FLARE);
        blows.pulse(base, 0.8, 6.0, 9, FLARE);
            for (Display beam : flareBeams) {
                if (beam.isValid()) {
                    setBlock(beam, Material.SHROOMLIGHT, null);
                }
            }
            de.aetherion.bossengine.fx.ShapeFx.puff(corePos(entity), Particle.FLASH, 1, Math.max(0, 0), null);
            world.playSound(center, Sound.BLOCK_BEACON_POWER_SELECT, 1.3f, 0.5f);
            world.playSound(center, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.5f);
            world.playSound(center, Sound.ITEM_FIRECHARGE_USE, 1.2f, 0.6f);
        }
        if (t >= 50 && t < 152) {
            int u = t - 50;
            double speed;
            if (u < 30) {
                speed = 1.2 + 1.8 * (u / 30.0);
            } else if (u < 42) {
                speed = 3.0;
            } else if (u < 52) {
                speed = 3.0 * (1.0 - (u - 42) / 10.0);
            } else if (u < 62) {
                speed = 0.0;
            } else if (u < 82) {
                speed = 3.0 * ((u - 62) / 20.0);
            } else if (u < 92) {
                speed = 3.0;
            } else {
                speed = 3.0 * Math.max(0.0, 1.0 - (u - 92) / 10.0);
            }
            boolean pausing = u >= 52 && u < 62;
            if (u == 52) {
                flareSpin = -flareSpin;
                world.playSound(center, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.2f, 1.4f);
                world.playSound(center, Sound.BLOCK_NOTE_BLOCK_BELL, 1.1f, 0.8f);
                actionBar("&f&l⟲ REVERSING &8| &fthe beams turn back");
            }
            flarePrev = flareAngle;
            flareAngle += flareSpin * Math.toRadians(speed);
            for (int k = 0; k < flareBeams.size(); k++) {
                Display beam = flareBeams.get(k);
                poseBeam(beam, base, flareAngle + k * Math.PI, 0.8, reach - 0.8, 0.9f, 0.55f);
            }
            if (pausing && u % 2 == 0) {
                for (int k = 0; k < 2; k++) {
                    beamGuide(world, flareAngle + k * Math.PI, reach, flareSpin, HOT);
                }
            }
            if (t % 2 == 0) {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                Location core = corePos(entity);
                for (int k = 0; k < 2; k++) {
                    double a = flareAngle + k * Math.PI;
                    for (int i = 0; i < 4; i++) {
                        double r = 1.0 + random.nextDouble(reach - 1.0);
                        de.aetherion.bossengine.fx.ShapeFx.puff(center.clone().add(Math.cos(a) * r, 0.95, Math.sin(a) * r), Particle.FLAME, 1, Math.max(0.05, 0.05), null);
                    }
                    line(world, core, center.clone().add(Math.cos(a) * 1.2, 0.3, Math.sin(a) * 1.2), SOLAR, 0.9f, 0.5);
                }
            }
            if (t % 10 == 0) {
                world.playSound(center, Sound.BLOCK_FIRE_AMBIENT, 1.2f, 0.7f);
            }
            flareHits(entity, reach);
            return;
        }
        if (t >= 152 && t < 170) {
            double shrink = 1.0 - (t - 152) / 18.0;
            for (int k = 0; k < flareBeams.size(); k++) {
                poseBeam(flareBeams.get(k), base, flareAngle + k * Math.PI, 0.8, Math.max(0.05, (reach - 0.8) * shrink), 0.9f, 0.55f);
            }
            hoverGoal = 1.2;
            return;
        }
        for (Display beam : flareBeams) {
            discard(beam);
        }
        flareBeams.clear();
        coreBoost = -0.25;
        world.playSound(entity.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 1.1f, 0.6f);
        expose(50, 1.25);
        endMove();
        flareCd = 300;
        hoverGoal = 1.2;
    }

    private void flareHits(LivingEntity entity, double reach) {
        for (Player player : fighters()) {
            Location pl = player.getLocation();
            if (pl.getY() - floorY > 0.95) {
                continue;
            }
            double dx = pl.getX() - center.getX();
            double dz = pl.getZ() - center.getZ();
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < 0.9 || r > reach + 0.6) {
                continue;
            }
            double pa = Math.atan2(dz, dx);
            double halfW = 0.6 / r;
            for (int k = 0; k < 2; k++) {
                if (!angleWithin(pa, flarePrev + k * Math.PI, flareAngle + k * Math.PI, halfW)) {
                    continue;
                }
                if (!gate("flare", player, 16)) {
                    break;
                }
                BossHits.peril(player, entity, fury(38));
                blows.wound(player, 2.0);
                Vector tangent = new Vector(-Math.sin(pa), 0, Math.cos(pa)).multiply(flareSpin * 0.8);
                player.setVelocity(tangent.setY(0.45));
                player.setFireTicks(Math.max(player.getFireTicks(), 40));
                break;
            }
        }
    }

    private void beamGuide(World world, double angle, double reach, int spin, Color color) {
        Particle.DustOptions dust = new Particle.DustOptions(color, 0.9f);
        for (double r = 1.0; r <= reach; r += 0.8) {
            de.aetherion.bossengine.fx.ShapeFx.puff(center.clone().add(Math.cos(angle) * r, 0.12, Math.sin(angle) * r), Particle.DUST, 1, Math.max(0, 0), dust);
        }
        Vector along = new Vector(Math.cos(angle), 0, Math.sin(angle));
        Vector travel = new Vector(-Math.sin(angle), 0, Math.cos(angle)).multiply(spin);
        Particle.DustOptions chevron = new Particle.DustOptions(color, 1.2f);
        for (double r = 4.0; r < reach; r += 4.0) {
            Location tip = center.clone().add(along.clone().multiply(r)).add(travel.clone().multiply(0.9)).add(0, 0.14, 0);
            for (int s = -1; s <= 1; s += 2) {
                for (double d = 0.0; d <= 0.7; d += 0.23) {
                    Location p = tip.clone().subtract(travel.clone().multiply(d)).add(along.clone().multiply(s * d));
                    de.aetherion.bossengine.fx.ShapeFx.puff(p, Particle.DUST, 1, Math.max(0, 0), chevron);
                }
            }
        }
    }

    private void poseBeam(Display beam, Location base, double angle, double r0, double len, float height, float width) {
        if (beam == null || !beam.isValid()) {
            return;
        }
        beam.teleport(flat(base));
        Quaternionf rot = new Quaternionf().rotationY((float) -angle);
        Vector3f offset = rot.transform(new Vector3f((float) r0, 0f, -width / 2f));
        ease(beam, new Transformation(offset, rot, new Vector3f((float) len, height, width), new Quaternionf()), 2);
    }

    // ------------------------------------------------------------------ PROMINENCE (Red Giant)

    private void beginProminence(LivingEntity entity, List<Player> fighters) {
        start(Move.PROMINENCE, null);
        hoverGoal = 2.2;
        prominenceCount = 4 + Math.min(2, Math.max(0, fighters.size() - 1));
        for (int i = 0; i < prominenceCount; i++) {
            arcs.add(new Arc(i * 7, i));
        }
        World world = entity.getWorld();
        world.playSound(center, Sound.BLOCK_LAVA_AMBIENT, 1.5f, 0.6f);
        world.playSound(entity.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.9f, 0.5f);
        teach(Move.PROMINENCE, "&cPROMINENCE", "&7The lava throws where the line points.");
    }

    private void tickProminence(LivingEntity entity) {
        actionTick++;
        Player near = nearest(entity.getLocation(), fighters());
        if (near != null) {
            face(entity, near.getLocation().toVector().subtract(entity.getLocation().toVector()).setY(0), 6.0f);
        }
        coreBoost = 0.2 + 0.12 * Math.sin(actionTick * 0.45);
        if (actionTick >= prominenceCount * 7 + 36) {
            endMove();
            prominenceCd = 190;
            hoverGoal = 1.2;
        }
    }

    private void tickArcs(LivingEntity entity) {
        Iterator<Arc> it = arcs.iterator();
        while (it.hasNext()) {
            Arc arc = it.next();
            arc.age++;
            if (!arc.locked) {
                if (arc.age < arc.delay) {
                    continue;
                }
                if (!lockArc(arc)) {
                    it.remove();
                }
                continue;
            }
            World world = arc.to.getWorld();
            int total = arc.tell + arc.flight;
            double p = arc.age / (double) total;
            int remaining = total - arc.age;
            if (remaining > 14) {
                aimArc(arc, remaining);
            }
            if (arc.age % 2 == 0 || remaining <= 6) {
                Color c = remaining <= 6 && remaining % 2 == 0 ? HOT : FLARE;
                blows.ground(arc.to, arc.radius, FLARE, remaining <= 6);
                ring(world, arc.to.clone().add(0, 0.14, 0), Math.max(0.2, arc.radius * (1.0 - p)), c, 0.8f);
            }
            if (arc.age <= arc.tell) {
                if (arc.age % 3 == 0) {
                    line(world, arc.from.clone().add(0, 0.7, 0), arc.to.clone().add(0, 0.12, 0), EMBER, 0.8f, 0.8);
                }
                if (arc.age % 2 == 0) {
                    de.aetherion.bossengine.fx.ShapeFx.puff(arc.from, Particle.LAVA, 2, Math.max(0.4, 0.4), null);
                    de.aetherion.bossengine.fx.ShapeFx.puff(arc.from.clone().add(0, 0.3, 0), Particle.FLAME, 0, Math.max(0, 0), null);
                }
                if (arc.age % 5 == 0) {
                    world.playSound(arc.from, Sound.BLOCK_LAVA_POP, 1.2f, 0.7f);
                }
                if (arc.age == arc.tell) {
                blows.blast(arc.from, 1.2, FLARE);
                    arc.blob = spawnBlock(arc.from, "blob", Material.MAGMA_BLOCK.createBlockData(), EMBER, 1);
                    world.playSound(arc.from, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.6f);
                    world.playSound(arc.from, Sound.ITEM_BUCKET_EMPTY_LAVA, 1.2f, 0.7f);
                    de.aetherion.bossengine.fx.ShapeFx.puff(arc.from, Particle.LAVA, 10, Math.max(0.5, 0.5), null);
                    coreKick = 0.2;
                }
                continue;
            }
            double q = (arc.age - arc.tell) / (double) arc.flight;
            Location at = lerp(arc.from, arc.to, q).add(0, Math.sin(q * Math.PI) * arc.apex, 0);
            if (arc.blob != null) {
                place(arc.blob, at, centered(new Quaternionf().rotateY(arc.age * 0.4f).rotateX(arc.age * 0.3f), 1.0f), 1);
            }
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FLAME, 3, Math.max(0.15, 0.15), null);
            if (arc.age % 2 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FALLING_LAVA, 1, Math.max(0.1, 0.1), null);
            }
            if (arc.age >= total) {
                arcImpact(entity, arc);
                discard(arc.blob);
                it.remove();
            }
        }
    }

    private boolean lockArc(Arc arc) {
        if (center == null) {
            return false;
        }
        List<Player> fighters = fighters();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location spot;
        if (fighters.isEmpty()) {
            double a = random.nextDouble(Math.PI * 2);
            spot = center.clone().add(Math.cos(a) * arenaRadius * 0.5, 0, Math.sin(a) * arenaRadius * 0.5);
        } else {
            Player mark = fighters.get(arc.index % fighters.size());
            arc.target = mark.getUniqueId();
            spot = Aim.lead(mark, arc.tell + arc.flight, 0.5);
        }
        clampToReach(spot, 1.2);
        arc.to = ground(spot);
        double landA = Math.atan2(arc.to.getZ() - center.getZ(), arc.to.getX() - center.getX());
        double edgeA = landA + Math.PI + random.nextDouble(-0.9, 0.9);
        arc.from = center.clone().add(Math.cos(edgeA) * (arenaRadius + 0.8), -0.6, Math.sin(edgeA) * (arenaRadius + 0.8));
        arc.apex = 6.5 + arc.from.distance(arc.to) * 0.12;
        arc.locked = true;
        arc.age = 0;
        arc.from.getWorld().playSound(arc.from, Sound.BLOCK_LAVA_AMBIENT, 1.4f, 0.8f);
        return true;
    }

    /** The lava's landing ring follows its player until the throw has 14 ticks left. */
    private void aimArc(Arc arc, int remaining) {
        Player mark = arc.target == null ? null : Bukkit.getPlayer(arc.target);
        if (!vulnerable(mark) || center == null || mark.getWorld() != center.getWorld()) {
            return;
        }
        Location spot = Aim.lead(mark, remaining, 0.5);
        clampToReach(spot, 1.2);
        arc.to = ground(spot);
    }

    private void arcImpact(LivingEntity entity, Arc arc) {
        World world = arc.to.getWorld();
        Location at = arc.to.clone().add(0, 0.3, 0);
        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.LAVA, 18, Math.max(0.8, 0.8), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FLAME, 24, Math.max(1.1, 1.1), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.EXPLOSION, 1, Math.max(0, 0), null);
        world.playSound(at, Sound.BLOCK_LAVA_EXTINGUISH, 1.2f, 0.7f);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.2f);
        ring(world, at.clone().add(0, -0.15, 0), arc.radius, FLARE, 1.4f);
        crater(arc.to, 1.3, Material.MAGMA_BLOCK, Material.MAGMA_BLOCK, 70);
        double r2 = (arc.radius + 0.2) * (arc.radius + 0.2);
        for (Player player : fighters()) {
            Location pl = player.getLocation();
            if (horizontalSq(pl, arc.to) > r2 || Math.abs(pl.getY() - arc.to.getY()) > 2.5) {
                continue;
            }
            BossHits.peril(player, entity, fury(36));
            blows.wound(player, 1.8);
            player.setFireTicks(Math.max(player.getFireTicks(), 60));
            Vector out = pl.toVector().subtract(arc.to.toVector()).setY(0);
            if (out.lengthSquared() < 0.01) {
                out = new Vector(0.01, 0, 0);
            }
            player.setVelocity(out.normalize().multiply(0.6).setY(0.45));
        }
    }

    // ------------------------------------------------------------------ EVENT HORIZON (Collapse)

    private void beginWell(LivingEntity entity, List<Player> fighters) {
        Player target = fighters.get(ThreadLocalRandom.current().nextInt(fighters.size()));
        start(Move.WELL, target);
        Location spot = target.getLocation().clone();
        Vector in = center.toVector().subtract(spot.toVector()).setY(0);
        if (in.lengthSquared() > 1.0) {
            spot.add(in.normalize().multiply(1.5));
        }
        clampToReach(spot, 3.0);
        wellSpot = ground(spot);
        maceHeld = true;
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.BLOCK_END_PORTAL_FRAME_FILL, 1.2f, 0.5f);
        world.playSound(entity.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.1f, 0.6f);
        teach(Move.WELL, "&5EVENT HORIZON", "&7Walk away from the dark. Never into the red.");
    }

    private void tickWellCast(LivingEntity entity) {
        actionTick++;
        Location feet = entity.getLocation();
        Vector to = wellSpot.toVector().subtract(feet.toVector()).setY(0);
        face(entity, to, 12.0f);
        double h = entity.getHeight();
        maceGrip = feet.clone().add(0, h * 0.7, 0).add(right(fwd()).multiply(0.5));
        Vector point = to.lengthSquared() > 0.01 ? to.clone().normalize().setY(0.35).normalize() : fwd();
        maceDir = steer(maceDir, point, 0.3);
        coreBoost = -0.15;
        if (actionTick == 8 && well == null) {
            well = new Well(wellSpot.clone());
            World world = wellSpot.getWorld();
            well.core = spawnBlock(wellSpot.clone().add(0, 1.3, 0), "well", Material.BLACK_CONCRETE.createBlockData(), PHOTON, 2);
            for (int i = 0; i < 10; i++) {
                Material m = i % 3 == 0 ? Material.AMETHYST_BLOCK : Material.PURPLE_STAINED_GLASS;
                well.disk.add(spawnBlock(wellSpot.clone().add(0, 1.3, 0), "disk", m.createBlockData(), null, 2));
            }
            world.playSound(wellSpot, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 0.5f);
            world.playSound(wellSpot, Sound.ENTITY_WARDEN_HEARTBEAT, 1.3f, 0.6f);
        }
        if (actionTick >= 18) {
            endMove();
            wellCd = 260;
        }
    }

    private void tickWell(LivingEntity entity) {
        if (well == null) {
            return;
        }
        Well w = well;
        w.age++;
        World world = w.center.getWorld();
        Location heart = w.center.clone().add(0, 1.3, 0);
        double grown = Math.min(1.0, w.age / 30.0);
        w.spin += w.age < 30 ? 0.08 : 0.14;
        double closing = w.age >= 130 ? Math.max(0.0, 1.0 - (w.age - 130) / 10.0) : 1.0;
        place(w.core, heart, centered(new Quaternionf().rotateY(w.spin).rotateX(0.5f), (float) (1.1 * easeInOut(grown) * closing + 0.02)), 2);
        double diskR = (1.9 + (1.0 - grown) * 3.2) * closing;
        for (int i = 0; i < w.disk.size(); i++) {
            double a = w.spin + i * Math.PI * 2 / w.disk.size();
            Location at = heart.clone().add(Math.cos(a) * diskR, Math.sin(a) * 0.35, Math.sin(a) * diskR);
            place(w.disk.get(i), at, centered(new Quaternionf().rotateY((float) a).rotateX(0.7f), (float) (0.3 * closing + 0.01)), 2);
        }
        if (w.age % 3 == 0 && w.age < 132) {
            ring(world, w.center.clone().add(0, 0.12, 0), WELL_PULL_R, VOID, 0.8f);
            blows.ground(w.center, WELL_CORE_R, CRIMSON, false);
            if (w.age % 12 == 0) {
                blows.gather(heart, WELL_PULL_R * 0.6, 12, VIOLET);
            }
            Particle.DustOptions arm = new Particle.DustOptions(VIOLET, 0.9f);
            for (int k = 0; k < 3; k++) {
                for (double r = WELL_PULL_R; r > WELL_CORE_R; r -= 0.7) {
                    double a = -w.spin + k * Math.PI * 2 / 3 + (WELL_PULL_R - r) * 0.35;
                    de.aetherion.bossengine.fx.ShapeFx.puff(w.center.clone().add(Math.cos(a) * r, 0.13, Math.sin(a) * r), Particle.DUST, 1, Math.max(0, 0), arm);
                }
            }
        }
        if (w.age >= 30 && w.age < 130) {
            if (w.age % 2 == 0) {
                converge(world, heart, 4.5, Particle.REVERSE_PORTAL, 6);
            }
            if (w.age % 16 == 0) {
                world.playSound(w.center, Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f, 0.55f);
            }
            if (w.age % 4 == 0) {
                for (Player player : fighters()) {
                    if (horizontal(player.getLocation(), w.center) <= WELL_PULL_R + 1.0) {
                        ActionBarLane.show(player, de.aetherion.bossengine.util.BossBarsDe.component(player, "&5● EVENT HORIZON &8| &fwalk away from the dark"));
                    }
                }
            }
            for (Player player : fighters()) {
                Location pl = player.getLocation();
                double d = horizontal(pl, w.center);
                if (d > WELL_PULL_R || Math.abs(pl.getY() - w.center.getY()) > 4.0) {
                    continue;
                }
                Vector pull = w.center.toVector().subtract(pl.toVector()).setY(0);
                if (pull.lengthSquared() > 0.01) {
                    pull.normalize().multiply(0.012 + (1.0 - d / WELL_PULL_R) * 0.045);
                    player.setVelocity(player.getVelocity().multiply(0.93).add(pull));
                }
                if (d <= WELL_CORE_R && gate("well", player, 16)) {
                    BossHits.peril(player, entity, fury(34));
                    blows.wound(player, 1.6);
                    de.aetherion.bossengine.fx.ShapeFx.puff(pl.clone().add(0, 1, 0), Particle.SONIC_BOOM, 1, Math.max(0, 0), null);
                }
            }
        }
        if (w.age == 140) {
        blows.blast(heart, 3.0, VIOLET);
        blows.pulse(w.center, 0.6, WELL_PULL_R, 12, VIOLET);
            de.aetherion.bossengine.fx.ShapeFx.puff(heart, Particle.FLASH, 1, Math.max(0, 0), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(heart, Particle.SONIC_BOOM, 1, Math.max(0, 0), null);
            burst(world, heart, Particle.PORTAL, 30, 0.9);
            world.playSound(heart, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8f, 1.5f);
            world.playSound(heart, Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 0.7f);
            for (Player player : fighters()) {
                Location pl = player.getLocation();
                double d = horizontal(pl, w.center);
                if (d > 7.0 || Math.abs(pl.getY() - w.center.getY()) > 4.0) {
                    continue;
                }
                Vector out = pl.toVector().subtract(w.center.toVector()).setY(0);
                if (out.lengthSquared() < 0.01) {
                    out = new Vector(0.01, 0, 0);
                }
                player.setVelocity(out.normalize().multiply(0.9).setY(0.35));
            }
            retireWell();
        }
    }

    private void retireWell() {
        if (well == null) {
            return;
        }
        discard(well.core);
        for (Display piece : well.disk) {
            discard(piece);
        }
        well = null;
    }

    // ------------------------------------------------------------------ FOLD (Collapse)

    private void beginFold(LivingEntity entity, List<Player> fighters) {
        Player target = farthest(entity.getLocation(), fighters, 22.0);
        if (target == null) {
            target = fighters.get(ThreadLocalRandom.current().nextInt(fighters.size()));
        }
        start(Move.FOLD, target);
        foldBase = AttributeUtil.getBase(entity, AttributeUtil.scale(), instance.getTemplate().getAttributes().getScale());
        // the Collapse folds twice in a row, three times near the end; the Red Giant once, to reach a far player
        foldChain = form() != Form.COLLAPSE ? 0 : instance.healthPercent() <= 20.0 ? 2 : 1;
        startFold(entity);
        teach(Move.FOLD, "&5FOLD", "&7The violet sigil is where he lands. Leave it.");
    }

    private void startFold(LivingEntity entity) {
        actionTick = 0;
        foldSigil = null;
        foldFrom = entity.getLocation().clone();
        maceHeld = false;
        entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.0f, 1.4f);
        entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_PORTAL_AMBIENT, 0.6f, 1.8f);
    }

    /*
     * He shrinks into a point (real entity scale), the sigil tracks the target then plants,
     * he unfolds on the sigil and slams. The sigil follows (and leads) its player for 17 ticks, then holds:
     * 13 ticks to get out. The landing sends a ring out that must be jumped.
     */
    private void tickFold(LivingEntity entity, Form form) {
        actionTick++;
        World world = entity.getWorld();
        Player target = target();
        if (actionTick <= 17 && target != null) {
            Location spot = Aim.lead(target, 30 - actionTick, form == Form.COLLAPSE ? 0.6 : 0.45);
            clampToReach(spot, 1.5);
            foldSigil = ground(spot);
        }
        if (foldSigil == null) {
            foldSigil = ground(entity.getLocation());
        }
        double scale = foldBase > 0 ? foldBase : 1.4;
        if (actionTick <= 8) {
            double p = easeInOut(actionTick / 8.0);
            double now = scale * (1.0 - 0.95 * p);
            AttributeUtil.setBase(entity, AttributeUtil.scale(), now);
            rigScale = now / scale;
            folded = actionTick >= 5;
            converge(world, corePos(entity), 1.6, Particle.REVERSE_PORTAL, 5);
        }
        if (actionTick == 9) {
            folded = true;
            world.playSound(foldFrom, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f);
            de.aetherion.bossengine.fx.ShapeFx.puff(foldFrom.clone().add(0, 1.2, 0), Particle.REVERSE_PORTAL, 30, Math.max(0.2, 0.2), null);
            afterglows.add(new Afterglow(Afterglow.VOID_MOTE, foldFrom.clone().add(0, 1.4, 0), null, 14));
        }
        if (actionTick <= 30) {
            int remaining = 30 - actionTick;
            boolean hot = remaining <= 6;
            Color edge = hot && remaining % 2 == 0 ? HOT : VIOLET;
            if (actionTick % 2 == 0 || hot) {
                Location base = foldSigil.clone().add(0, 0.12, 0);
                blows.ground(foldSigil, SIGIL_R, VIOLET, hot);
                double inner = actionTick <= 17 ? SIGIL_R : Math.max(0.3, SIGIL_R * remaining / 13.0);
                ring(world, base, inner, CRIMSON, 0.9f);
                Particle.DustOptions spoke = new Particle.DustOptions(edge, 0.8f);
                for (int k = 0; k < 6; k++) {
                    double a = k * Math.PI / 3 + clock * 0.05;
                    for (double r = 0.6; r < SIGIL_R; r += 0.5) {
                        de.aetherion.bossengine.fx.ShapeFx.puff(base.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r), Particle.DUST, 1, Math.max(0, 0), spoke);
                    }
                }
            }
            fuse(foldSigil, remaining);
            if (actionTick % 4 == 1) {
                actionBar(actionTick <= 17
                        ? "&5◈ FOLD &8| &fthe sigil is following you"
                        : "&5◈ FOLD &8| &fleave the sigil, then jump the ring &8| " + meter(remaining, 13, "&5"));
            }
        }
        if (actionTick == 22) {
            Location arrive = foldSigil.clone();
            Vector look = target != null ? target.getLocation().toVector().subtract(arrive.toVector()).setY(0) : fwd();
            if (look.lengthSquared() > 0.01) {
                bodyYaw = yawOf(look);
            }
            arrive.setYaw(bodyYaw);
            teleportBody(entity, arrive);
        }
        if (actionTick >= 22 && actionTick <= 30) {
            double p = easeInOut((actionTick - 22) / 8.0);
            double now = scale * (0.05 + 0.95 * p);
            AttributeUtil.setBase(entity, AttributeUtil.scale(), now);
            rigScale = now / scale;
            folded = actionTick < 27;
            converge(world, foldSigil.clone().add(0, 1.2, 0), 2.4, Particle.REVERSE_PORTAL, 6);
            if (actionTick == 22) {
                world.playSound(foldSigil, Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 0.6f);
            }
        }
        if (actionTick == 30) {
            AttributeUtil.setBase(entity, AttributeUtil.scale(), scale);
            rigScale = 1.0;
            folded = false;
            Location at = foldSigil.clone().add(0, 0.4, 0);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.SONIC_BOOM, 1, Math.max(0, 0), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.EXPLOSION, 1, Math.max(0, 0), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FLASH, 1, Math.max(0, 0), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.PORTAL, 50, Math.max(1.4, 1.4), null);
            floorBurst(world, foldSigil, 30, 1.2);
            world.playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8f, 0.9f);
            world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.3f, 0.6f);
            // the landing throws a ring out past the sigil: stepping just outside is not enough, jump it
            Shockwave ring = new Shockwave(foldSigil.clone(), SIGIL_R - 0.2, 0.55, SIGIL_R + 4.0, VIOLET, 30.0, 0);
            waves.add(ring);
            teachWave();
            crater(foldSigil, 1.6, Material.CRYING_OBSIDIAN, Material.BLACKSTONE, 60);
            maceHeld = true;
            Vector f = fwd();
            maceGrip = foldSigil.clone().add(f.clone().multiply(1.3)).add(0, 1.1, 0);
            maceDir = f.clone().multiply(0.5).add(new Vector(0, -0.86, 0)).normalize();
            double r2 = (SIGIL_R + 0.2) * (SIGIL_R + 0.2);
            for (Player player : fighters()) {
                Location pl = player.getLocation();
                if (horizontalSq(pl, foldSigil) > r2 || Math.abs(pl.getY() - foldSigil.getY()) > 3.0) {
                    continue;
                }
                BossHits.peril(player, entity, fury(46));
                ring.struck.add(player.getUniqueId());
                blows.wound(player, 2.2);
                Vector out = pl.toVector().subtract(foldSigil.toVector()).setY(0);
                if (out.lengthSquared() < 0.01) {
                    out = f.clone();
                }
                player.setVelocity(out.normalize().multiply(0.6).setY(0.7));
            }
            return;
        }
        if (actionTick < (foldChain > 0 ? 38 : 40)) {
            return;
        }
        List<Player> fighters = fighters();
        if (foldChain > 0 && !fighters.isEmpty()) {
            foldChain--;
            Player next = fighters.get(ThreadLocalRandom.current().nextInt(fighters.size()));
            moveTarget = next.getUniqueId();
            startFold(entity);
            return;
        }
        endMove();
        foldCd = cd(200, 200, 100);
        // he lands swinging: the mace is up, the first swing comes right away
        swipeCd = 0;
        breath = 2;
    }

    // ------------------------------------------------------------------ LAST LIGHT (Collapse ≤15%)

    private void beginNova(LivingEntity entity) {
        start(Move.NOVA, null);
        novaStage = 0;
        novaTick = 0;
        novaDamage = 0.0;
        novaNeed = Math.max(1.0, instance.getCombatMaxHealth() * 0.04);
        maceHeld = false;
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.4f, 0.5f);
        world.playSound(entity.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.6f, 1.6f);
        shout("&f&lThe Hollow Sun&7: &fIf I go dark, &lI take the sky with me.");
        titleNear("&f&lLAST LIGHT", "&aBreak the core before it ignites!");
        taught.add(Move.NOVA);
    }

    /*
     * Stage 0 walks to center. Stage 1 charges for 7s with the core over his head and every hit
     * counts toward cracking it. Stage 2 = cracked: he kneels, takes +50%. Stage 3 = it went nova.
     */
    private void tickNova(LivingEntity entity) {
        actionTick++;
        novaTick++;
        World world = entity.getWorld();
        Location feet = entity.getLocation();
        double h = entity.getHeight();
        switch (novaStage) {
            case 0 -> {
                Vector to = center.toVector().subtract(feet.toVector()).setY(0);
                if (to.lengthSquared() > 0.04) {
                    face(entity, to, 12.0f);
                    Location next = feet.clone().add(to.clone().normalize().multiply(Math.min(0.45, to.length())));
                    next.setY(floorY);
                    next.setYaw(bodyYaw);
                    teleportBody(entity, next);
                    de.aetherion.bossengine.fx.ShapeFx.puff(feet.clone().add(0, 0.2, 0), Particle.REVERSE_PORTAL, 3, Math.max(0.3, 0.3), null);
                }
                if (novaTick >= 18) {
                    novaStage = 1;
                    novaTick = 0;
                    novaShell = spawnBlock(corePos(entity), "novashell", Material.WHITE_STAINED_GLASS.createBlockData(), HOT, 2);
                    world.playSound(feet, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.3f, 0.5f);
                }
            }
            case 1 -> {
                int charge = 140;
                double p = novaTick / (double) charge;
                Location over = feet.clone().add(0, h + 1.6, 0);
                coreOverride = over;
                coreBoost = 1.4 * p;
                bodyPitch = (float) (-35.0 * Math.min(1.0, novaTick / 20.0));
                double integrity = Math.max(0.0, 1.0 - novaDamage / novaNeed);
                float shellSize = (float) (1.2 + 2.2 * p);
                place(novaShell, over, centered(new Quaternionf().rotateY(clock * 0.07f).rotateX(0.4f), shellSize), 2);
                if (novaTick % 2 == 0) {
                    ringArc(over.clone().subtract(0, 0.2, 0), shellSize * 0.9, 0.0, 0.0, integrity,
                            new Particle.DustOptions(OPENING, 1.2f), 0.0);
                    converge(world, over, 5.0, Particle.END_ROD, 4);
                }
                if (novaTick % 4 == 0) {
                    ring(world, feet.clone().add(0, 0.12, 0), 2.4, OPENING, 1.0f);
                    int secs = (int) Math.ceil((charge - novaTick) / 20.0);
                    actionBar("&f☀ LAST LIGHT &8| &aBREAK THE CORE &8| " + meter((int) Math.ceil(integrity * 100), 100, "&a")
                            + " &8| &f" + secs + "s");
                }
                int beat = (int) Math.round(20 - 15 * p);
                if (novaTick % Math.max(4, beat) == 0) {
                    world.playSound(feet, Sound.ENTITY_WARDEN_HEARTBEAT, 1.3f, 0.6f + (float) p * 0.4f);
                }
                if (novaDamage >= novaNeed) {
                    novaBreak(entity, over);
                    novaStage = 2;
                    novaTick = 0;
                } else if (novaTick >= charge) {
                    novaDetonate(entity, over);
                    novaStage = 3;
                    novaTick = 0;
                }
            }
            case 2 -> {
                coreOverride = null;
                coreBoost = -0.2 + 0.08 * Math.sin(novaTick * 0.8);
                bodyPitch = 40.0f;
                entity.setRotation(bodyYaw, bodyPitch);
                if (novaTick % 4 == 0) {
                    ring(world, feet.clone().add(0, 0.12, 0), 1.6, OPENING, 1.2f);
                    de.aetherion.bossengine.fx.ShapeFx.puff(corePos(entity), Particle.ELECTRIC_SPARK, 4, Math.max(0.3, 0.3), null);
                }
                if (novaTick >= 90) {
                    endMove();
                    novaCd = 900;
                }
            }
            default -> {
                coreOverride = null;
                bodyPitch = 0.0f;
                if (novaTick == 16) {
                    discard(novaShell);
                    novaShell = null;
                }
                if (novaTick >= 34) {
                    discard(novaShell);
                    novaShell = null;
                    endMove();
                    novaCd = 900;
                }
            }
        }
    }

    private void novaFeedback() {
        if (clock - lastNovaFeedback < 3) {
            return;
        }
        lastNovaFeedback = clock;
        LivingEntity entity = instance.getEntity();
        if (entity == null || !entity.isValid() || coreOverride == null) {
            return;
        }
        World world = entity.getWorld();
        double lost = Math.min(1.0, novaDamage / novaNeed);
        de.aetherion.bossengine.fx.ShapeFx.puff(coreOverride, Particle.ELECTRIC_SPARK, 10, Math.max(0.4, 0.4), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(coreOverride, Particle.CRIT, 6, Math.max(0.4, 0.4), null);
        world.playSound(coreOverride, Sound.BLOCK_AMETHYST_BLOCK_HIT, 1.1f, 0.8f + (float) lost * 1.1f);
        world.playSound(coreOverride, Sound.BLOCK_GLASS_HIT, 0.8f, 0.6f + (float) lost);
    }

    private void novaBreak(LivingEntity entity, Location over) {
        World world = entity.getWorld();
        blows.blast(over, 3.4, HOT);
        blows.sign(over.clone().add(0, 2.0, 0), 1.6, 34, HOT);
        discard(novaShell);
        novaShell = null;
        de.aetherion.bossengine.fx.ShapeFx.puff(over, Particle.FLASH, 1, Math.max(0, 0), null);
        world.playSound(over, Sound.BLOCK_GLASS_BREAK, 1.4f, 0.6f);
        world.playSound(over, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.2f, 0.6f);
        world.playSound(over, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.6f, 1.6f);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 12; i++) {
            Material m = i % 2 == 0 ? Material.WHITE_STAINED_GLASS : Material.BLACK_STAINED_GLASS;
            Display piece = spawnBlock(over, "shard", m.createBlockData(), null, 1);
            Vector v = new Vector(random.nextDouble(-1, 1), random.nextDouble(0.2, 1.0), random.nextDouble(-1, 1)).normalize().multiply(0.45);
            shards.add(new Shard(piece, over.clone(), v, 30));
        }
        titleNear("&a&lCORE FRACTURED", "&7He is open — hit him!");
        shout("&5&lThe Hollow Sun&7: &7…you cracked a star.");
        expose(90, 1.5);
    }

    private void novaDetonate(LivingEntity entity, Location over) {
        World world = entity.getWorld();
        blows.blast(over, 7.0, CRIMSON);
        blows.pulse(ground(entity.getLocation()), 1.0, arenaRadius + 4.0, 16, CRIMSON);
        de.aetherion.bossengine.fx.ShapeFx.puff(over, Particle.FLASH, 3, Math.max(0.5, 0.5), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(over, Particle.EXPLOSION_EMITTER, 2, Math.max(0.6, 0.6), null);
        burst(world, over, Particle.END_ROD, 60, 0.9);
        world.playSound(over, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.5f);
        world.playSound(over, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.6f, 0.5f);
        world.playSound(over, Sound.ITEM_TOTEM_USE, 0.8f, 0.6f);
        float grown = (float) ((arenaRadius + 8.0) * 2.0);
        if (novaShell != null && novaShell.isValid()) {
            novaShell.setInterpolationDelay(0);
            novaShell.setInterpolationDuration(12);
            novaShell.setTransformation(centered(new Quaternionf(), grown));
        }
        for (Player player : fighters()) {
            de.aetherion.bossengine.fx.ShapeFx.puff(player.getEyeLocation().add(player.getLocation().getDirection()), Particle.FLASH, 1, Math.max(0, 0), null);
            BossHits.crush(player, entity, 100);
            Vector out = player.getLocation().toVector().subtract(over.toVector()).setY(0);
            if (out.lengthSquared() < 0.01) {
                out = new Vector(0.01, 0, 0);
            }
            player.setVelocity(out.normalize().multiply(0.9).setY(0.5));
            HudStage.title(player, de.aetherion.bossengine.util.BossTitlesDe.title(player, "&f&lNOVA", "&7Crack the core faster next time.", titleTimes()));
        }
        coreBoost = -0.3;
    }

    // ------------------------------------------------------------------ hazards

    private void tickHazards(LivingEntity entity) {
        tickMeteors(entity);
        tickArcs(entity);
        tickLances(entity);
        tickWaves(entity);
        tickWell(entity);
        tickAfterglows();
        tickShards();
    }

    private void tickWaves(LivingEntity entity) {
        Iterator<Shockwave> it = waves.iterator();
        while (it.hasNext()) {
            Shockwave wave = it.next();
            if (wave.delay > 0) {
                wave.delay--;
                continue;
            }
            World world = wave.center.getWorld();
            if (world == null) {
                it.remove();
                continue;
            }
            wave.radius += wave.speed;
            Location base = wave.center.clone().add(0, 0.25, 0);
            ring(world, base, wave.radius, wave.color, 1.4f);
            if (wave.power > 0) {
                ring(world, base.clone().add(0, 0.3, 0), wave.radius, HOT, 0.7f);
                BlockData floor = floorData(wave.center);
                int points = Math.max(8, (int) (wave.radius * 2.0));
                for (int i = 0; i < points; i += 3) {
                    double a = Math.PI * 2 * i / points;
                    de.aetherion.bossengine.fx.ShapeFx.puff(base.clone().add(Math.cos(a) * wave.radius, 0, Math.sin(a) * wave.radius), Particle.BLOCK, 1, Math.max(0.1, 0.1), floor);
                }
                for (Player player : fighters()) {
                    if (wave.struck.contains(player.getUniqueId())) {
                        continue;
                    }
                    Location pl = player.getLocation();
                    double r = horizontal(pl, wave.center);
                    if (Math.abs(r - wave.radius) > 0.75 || pl.getY() - wave.center.getY() > 0.6
                            || wave.center.getY() - pl.getY() > 2.0) {
                        continue;
                    }
                    wave.struck.add(player.getUniqueId());
                    BossHits.peril(player, entity, fury(wave.power));
                    blows.wound(player, 1.6);
                    Vector out = pl.toVector().subtract(wave.center.toVector()).setY(0);
                    if (out.lengthSquared() < 0.01) {
                        out = new Vector(0.01, 0, 0);
                    }
                    player.setVelocity(out.normalize().multiply(0.6).setY(0.45));
                }
            }
            if (wave.radius >= wave.maxRadius) {
                it.remove();
            }
        }
    }

    private void teachWave() {
        if (taught.add(Move.NONE)) {
            actionBar("&5◯ SHOCKWAVE &8| &fJUMP the ring as it passes");
        }
    }

    private void tickAfterglows() {
        Iterator<Afterglow> it = afterglows.iterator();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        while (it.hasNext()) {
            Afterglow glow = it.next();
            glow.life--;
            World world = glow.at.getWorld();
            if (world == null || glow.life <= 0) {
                it.remove();
                continue;
            }
            switch (glow.kind) {
                case Afterglow.SMOKE -> {
                    if (glow.life % 2 == 0) {
                        de.aetherion.bossengine.fx.ShapeFx.puff(glow.at.clone().add(0, 0.3, 0), Particle.CAMPFIRE_COSY_SMOKE, 1, Math.max(0.3, 0.3), null);
                        de.aetherion.bossengine.fx.ShapeFx.puff(glow.at.clone().add(0, 0.1, 0), Particle.SMALL_FLAME, 1, Math.max(0.5, 0.5), null);
                    }
                }
                case Afterglow.SCORCH, Afterglow.CRACK -> {
                    if (glow.life % 3 == 0 && glow.to != null) {
                        double t = random.nextDouble();
                        Location p = lerp(glow.at, glow.to, t).add(0, 0.15, 0);
                        de.aetherion.bossengine.fx.ShapeFx.puff(p, Particle.SMALL_FLAME, 1, Math.max(0.1, 0.1), null);
                        de.aetherion.bossengine.fx.ShapeFx.puff(p, Particle.SMOKE, 1, Math.max(0.1, 0.1), null);
                        if (glow.kind == Afterglow.CRACK) {
                            de.aetherion.bossengine.fx.ShapeFx.puff(p, Particle.DUST, 1, Math.max(0.05, 0.05), new Particle.DustOptions(EMBER, 0.8f));
                        }
                    }
                }
                case Afterglow.VOID_PULL -> {
                    converge(world, glow.at.clone().add(0, 0.6, 0), 3.0, Particle.REVERSE_PORTAL, 4);
                    for (Player player : fighters()) {
                        Location pl = player.getLocation();
                        double d = horizontal(pl, glow.at);
                        if (d > 6.0 || d < 0.6) {
                            continue;
                        }
                        Vector pull = glow.at.toVector().subtract(pl.toVector()).setY(0).normalize().multiply(0.04);
                        player.setVelocity(player.getVelocity().multiply(0.93).add(pull));
                    }
                }
                case Afterglow.VOID_MOTE -> {
                    de.aetherion.bossengine.fx.ShapeFx.puff(glow.at, Particle.DUST, 2, Math.max(0.05, 0.05), new Particle.DustOptions(VIOLET, 1.0f));
                    de.aetherion.bossengine.fx.ShapeFx.puff(glow.at, Particle.REVERSE_PORTAL, 1, Math.max(0.1, 0.1), null);
                }
                default -> {
                }
            }
        }
    }

    private void tickShards() {
        Iterator<Shard> it = shards.iterator();
        while (it.hasNext()) {
            Shard shard = it.next();
            shard.life--;
            if (shard.life <= 0 || shard.display == null || !shard.display.isValid()) {
                discard(shard.display);
                it.remove();
                continue;
            }
            shard.pos.add(shard.vel);
            shard.vel.setY(shard.vel.getY() - 0.035);
            shard.vel.multiply(0.96);
            float turn = shard.life * 0.4f;
            float size = 0.28f * Math.min(1.0f, shard.life / 10.0f);
            place(shard.display, shard.pos, centered(new Quaternionf().rotateY(turn).rotateX(turn * 0.8f), size), 1);
        }
    }

    /** Transition interrupts: pending threats fizzle into smoke instead of landing mid-cinematic. */
    private void fizzleHazards() {
        for (Meteor m : meteors) {
            if (m.locked && m.ground != null && m.ground.getWorld() != null) {
                de.aetherion.bossengine.fx.ShapeFx.puff(m.ground.clone().add(0, 0.3, 0), Particle.LARGE_SMOKE, 6, Math.max(0.6, 0.6), null);
            }
            discard(m.rock);
            discard(m.crust);
        }
        meteors.clear();
        for (Arc arc : arcs) {
            discard(arc.blob);
        }
        arcs.clear();
        for (Lance lance : lances) {
            discard(lance.rod);
        }
        lances.clear();
        if (well != null && well.center.getWorld() != null) {
            de.aetherion.bossengine.fx.ShapeFx.puff(well.center.clone().add(0, 1.3, 0), Particle.REVERSE_PORTAL, 30, Math.max(0.4, 0.4), null);
        }
        retireWell();
    }

    // ------------------------------------------------------------------ IGNITION (Main Sequence → Red Giant)

    private void tickIgnition(LivingEntity entity, int t) {
        World world = entity.getWorld();
        Location base = cinStart.clone();
        Double floor = floorAt(world, base.getX(), base.getZ(), floorY + 1.0);
        double fy = floor == null ? floorY : floor;
        double lift = t < 20 ? 0.6 * easeInOut(t / 20.0) : t < 70 ? 0.6 : 0.6 + 0.6 * easeInOut(Math.min(1.0, (t - 70) / 20.0));
        Location hold = base.clone();
        hold.setY(fy + lift);
        Player near = nearest(hold, fighters());
        if (near != null) {
            face(entity, near.getLocation().toVector().subtract(hold.toVector()).setY(0), 4.0f);
        }
        hold.setYaw(bodyYaw);
        teleportBody(entity, hold);
        Location feet = hold;
        if (t < 20) {
            coreBoost = (t / 3) % 2 == 0 ? 0.12 : -0.08;
            if (beat(t, 6) || beat(t, 13)) {
                world.playSound(feet, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.1f, t < 10 ? 0.8f : 1.0f);
            }
        } else if (t < 90) {
            coreBoost = 1.0 * easeInOut(Math.min(1.0, (t - 20) / 50.0));
            if (t % 2 == 0) {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (int i = 0; i < 3; i++) {
                    double a = random.nextDouble(Math.PI * 2);
                    double r = 1.2 + random.nextDouble(1.2);
                    de.aetherion.bossengine.fx.ShapeFx.puff(feet.clone().add(Math.cos(a) * r, 0.1, Math.sin(a) * r), Particle.FLAME, 0, Math.max(0, 0), null);
                }
            }
            if (t % 5 == 0) {
                eruptEdge(world);
            }
            double fill = Math.min(1.0, (t - 20) / 60.0);
            int remaining = 90 - t;
            Color c = remaining <= 10 && remaining % 2 == 0 ? HOT : (fill < 0.5 ? EMBER : FLARE);
            if (t % 2 == 0 || remaining <= 10) {
                ringArc(feet, 6.5, Math.toRadians(bodyYaw + 90), 0.0, fill, new Particle.DustOptions(c, 1.3f), 0.12 - lift);
            }
            fuse(feet, remaining);
            if (t % 4 == 0) {
                actionBar("&c✹ IGNITION &8| &fget out of the ring &8| " + meter(remaining, 70, "&c"));
            }
            if (t % 10 == 0) {
                world.playSound(feet, Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f, 0.6f + (t - 20) * 0.006f);
            }
            if (beat(t, 45)) {
                visualForm = Form.GIANT;
                applyRigMaterials(Form.GIANT);
                dress(entity, Form.GIANT);
                silhouette = Form.GIANT;
                de.aetherion.bossengine.fx.ShapeFx.puff(corePos(entity), Particle.FLASH, 1, Math.max(0, 0), null);
                world.playSound(feet, Sound.ITEM_FIRECHARGE_USE, 1.3f, 0.5f);
            }
        }
        if (beat(t, 90)) {
            Location core = corePos(entity);
            blows.arrival(ground(feet), 5.0);
            blows.blast(core, 3.0);
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.FLASH, 1, Math.max(0, 0), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.EXPLOSION_EMITTER, 1, Math.max(0, 0), null);
            burst(world, core, Particle.FLAME, 50, 0.45);
            world.playSound(core, Sound.ENTITY_GENERIC_EXPLODE, 1.4f, 0.6f);
            world.playSound(core, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.3f, 0.6f);
            world.playSound(core, Sound.ENTITY_BLAZE_SHOOT, 1.3f, 0.5f);
            Location ground = ground(feet);
            waves.add(new Shockwave(ground, 1.0, 0.9, 7.5, FLARE, 0.0, 0));
            for (Player player : fighters()) {
                Location pl = player.getLocation();
                if (horizontal(pl, feet) > 6.5 || Math.abs(pl.getY() - ground.getY()) > 4.0) {
                    continue;
                }
                BossHits.peril(player, entity, fury(34));
                Vector out = pl.toVector().subtract(feet.toVector()).setY(0);
                if (out.lengthSquared() < 0.01) {
                    out = new Vector(0.01, 0, 0);
                }
                player.setVelocity(out.normalize().multiply(1.2).setY(0.5));
                player.setFireTicks(Math.max(player.getFireTicks(), 40));
            }
            titleNear("&c&lRED GIANT", "&7It swells. It does not stop swelling.");
        }
        if (t > 90) {
            coreBoost *= 0.85;
            if (t % 2 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(corePos(entity), Particle.FALLING_LAVA, 2, Math.max(0.5, 0.5), null);
            }
        }
        syncRig(entity);
    }

    private void eruptEdge(World world) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double a = random.nextDouble(Math.PI * 2);
        Location edge = center.clone().add(Math.cos(a) * (arenaRadius + 1.0), -0.5, Math.sin(a) * (arenaRadius + 1.0));
        de.aetherion.bossengine.fx.ShapeFx.puff(edge, Particle.LAVA, 6, Math.max(0.4, 0.4), null);
        for (int i = 0; i < 6; i++) {
            de.aetherion.bossengine.fx.ShapeFx.puff(edge.clone().add(0, i * 0.5, 0), Particle.FLAME, 1, Math.max(0.1, 0.1), null);
        }
        world.playSound(edge, Sound.BLOCK_LAVA_POP, 1.3f, 0.6f);
    }

    // ------------------------------------------------------------------ STARFALL (Red Giant → Collapse)

    /*
     * 0-24 glide to center · 24-60 rise and swell into a red sun overhead · 60-80 unstable ·
     * 80 COLLAPSE to a black star, then true silence · 104 one bell · 108-170 the red disc and the fall ·
     * 170 impact, crater, three jumpable rings · 190+ he stands up, crown and mace re-form.
     */
    private void tickStarfall(LivingEntity entity, int t) {
        World world = entity.getWorld();
        double skyY = floorY + skyRise;
        double impactR = clamp(arenaRadius * 0.42, 4.5, 8.5);
        Location body;
        if (t <= 24) {
            double p = easeInOut(t / 24.0);
            body = lerp(cinStart, center.clone().add(0, 2.5, 0), p);
        } else if (t <= 60) {
            double p = easeInOut((t - 24) / 36.0);
            body = center.clone().add(0, 2.5 + (skyY - floorY - 2.5) * p, 0);
        } else if (t < 120) {
            double jitter = t >= 60 && t < STARFALL_COLLAPSE ? 0.12 : 0.0;
            ThreadLocalRandom random = ThreadLocalRandom.current();
            body = center.clone().add(random.nextDouble(-jitter, jitter + 1.0E-6), skyY - floorY + Math.sin(t * 0.1) * 0.15,
                    random.nextDouble(-jitter, jitter + 1.0E-6));
        } else if (t < STARFALL_IMPACT) {
            double u = (t - 120) / (double) (STARFALL_IMPACT - 120);
            body = center.clone().add(0, (skyY - floorY) * (1.0 - u * u * u), 0);
        } else {
            body = center.clone();
        }
        Player near = nearest(center, fighters());
        if (near != null) {
            face(entity, near.getLocation().toVector().subtract(center.toVector()).setY(0), 3.0f);
        }
        if (t >= STARFALL_IMPACT && t < 200) {
            bodyPitch = (float) (55.0 * (1.0 - (t - STARFALL_IMPACT) / 30.0));
        } else if (t < STARFALL_IMPACT) {
            bodyPitch = 0.0f;
        }
        body.setYaw(bodyYaw);
        body.setPitch(bodyPitch);
        teleportBody(entity, body);

        // swell, heartbeat, instability
        if (t >= 24 && t < STARFALL_COLLAPSE) {
            coreBoost = 3.0 * easeInOut(Math.min(1.0, (t - 24) / 36.0));
            int beat = (int) Math.round(18 - 12 * Math.min(1.0, (t - 24) / 56.0));
            if (t % Math.max(5, beat) == 0) {
                world.playSound(center, Sound.ENTITY_WARDEN_HEARTBEAT, 1.6f, 0.55f);
            }
            if (t % 6 == 0) {
                eruptEdge(world);
            }
        }
        if (beat(t, 24)) {
            world.playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 1.4f, 0.5f);
        }
        if (beat(t, 40)) {
            titleNear("", "&cThe star is failing.");
        }
        if (t >= 60 && t < STARFALL_COLLAPSE) {
            coreBoost += ThreadLocalRandom.current().nextDouble(-0.25, 0.25);
            if (shell != null && shell.isValid()) {
                setBlock(shell, t % 4 < 2 ? Material.WHITE_STAINED_GLASS : Material.RED_STAINED_GLASS, null);
            }
            if (t % 4 == 0) {
                world.playSound(center, Sound.BLOCK_BASALT_BREAK, 1.2f, 0.5f);
                world.playSound(corePos(entity), Sound.BLOCK_FIRE_EXTINGUISH, 0.9f, 0.5f);
            }
            for (Player player : fighters()) {
                Vector pull = center.toVector().subtract(player.getLocation().toVector()).setY(0);
                if (pull.lengthSquared() > 1.0) {
                    player.setVelocity(player.getVelocity().multiply(0.95).add(pull.normalize().multiply(0.03)));
                }
            }
        }
        if (beat(t, STARFALL_COLLAPSE)) {
            Location core = corePos(entity);
            coreBoost = 0.0;
            visualForm = Form.COLLAPSE;
            applyRigMaterials(Form.COLLAPSE);
            crownShown = 0;
            maceShown = false;
            if (coreA != null && coreA.isValid()) {
                coreA.setInterpolationDuration(3);
            }
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.FLASH, 2, Math.max(0.3, 0.3), null);
            for (int i = 0; i < 60; i++) {
                Vector dir = randomUnit();
                Location from = core.clone().add(dir.clone().multiply(5.0));
                de.aetherion.bossengine.fx.ShapeFx.puff(from, Particle.END_ROD, 0, Math.max(-dir.getX(), -dir.getZ()), null);
            }
            ringForce(world, core, 3.0, HOT, 1.8f);
            world.playSound(core, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.6f, 0.5f);
            world.playSound(core, Sound.BLOCK_BEACON_DEACTIVATE, 1.6f, 0.5f);
            world.playSound(core, Sound.BLOCK_END_PORTAL_SPAWN, 0.5f, 1.8f);
        }
        if (t > STARFALL_COLLAPSE && t < STARFALL_IMPACT && t % 2 == 0) {
            Location core = corePos(entity);
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI / 5 + t * 0.08;
                de.aetherion.bossengine.fx.ShapeFx.puff(core.clone().add(Math.cos(a) * 1.1, Math.sin(a * 2) * 0.12, Math.sin(a) * 1.1), Particle.END_ROD, 1, Math.max(0, 0), null);
            }
        }
        if (beat(t, 104)) {
            world.playSound(center, Sound.BLOCK_BELL_USE, 1.6f, 0.5f);
            world.playSound(center, Sound.BLOCK_BELL_RESONATE, 1.0f, 0.5f);
            shout("&8…the light goes out.");
        }
        if (beat(t, 108)) {
            titleNear("&4&l☄ STARFALL", "&fLeave the red. &7Then jump the rings.");
        }
        if (t >= 108 && t < STARFALL_IMPACT) {
            int remaining = STARFALL_IMPACT - t;
            boolean hot = remaining <= 10;
            Location disc = center.clone().add(0, 0.12, 0);
            if (t % 2 == 0 || hot) {
                Color c = hot && remaining % 2 == 0 ? HOT : CRIMSON;
                ring(world, disc, impactR, c, 1.6f);
                double phase = (t * 0.04) % 1.0;
                ring(world, disc, Math.max(0.4, impactR * (1.0 - phase)), c, 1.0f);
                ring(world, disc, Math.max(0.4, impactR * (1.0 - (phase + 0.5) % 1.0)), c, 1.0f);
            }
            fuse(center, remaining);
            if (t % 4 == 0) {
                actionBar(hot
                        ? "&f&l⚠ IMPACT &8| &fOUT OF THE RED!"
                        : "&4☄ STARFALL &8| &fget out of the red &8| " + meter(remaining, 62, "&4"));
            }
        }
        if (beat(t, 118)) {
            startWhoosh(center, 1.3f, 0.6f);
        }
        if (t >= 120 && t < STARFALL_IMPACT) {
            Location core = corePos(entity);
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.SOUL_FIRE_FLAME, 6, Math.max(0.4, 0.4), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(core.clone().add(0, 0.8, 0), Particle.LARGE_SMOKE, 3, Math.max(0.4, 0.4), null);
            lineForce(world, core, core.clone().add(0, 4.0, 0), PHOTON, 1.2f, 0.35);
            lineForce(world, core.clone().add(0.35, 0, 0), core.clone().add(0.35, 3.0, 0), VIOLET, 1.0f, 0.45);
            lineForce(world, core.clone().add(-0.35, 0, 0), core.clone().add(-0.35, 3.0, 0), VIOLET, 1.0f, 0.45);
            if (beat(t, 158)) {
                world.playSound(center, Sound.ENTITY_WITHER_SHOOT, 1.4f, 0.5f);
            }
        }
        if (beat(t, STARFALL_IMPACT)) {
            starfallImpact(entity, impactR);
        }
        if (t > STARFALL_IMPACT) {
            if (t % 3 == 0) {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                double a = random.nextDouble(Math.PI * 2);
                double r = random.nextDouble(impactR);
                de.aetherion.bossengine.fx.ShapeFx.puff(center.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), Particle.REVERSE_PORTAL, 3, Math.max(0.2, 0.2), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(center.clone().add(Math.cos(a) * r, 1.5, Math.sin(a) * r), Particle.WHITE_ASH, 2, Math.max(0.5, 0.5), null);
            }
            if (beat(t, 190)) {
                titleNear("&5&lCOLLAPSE", "&7What is left of me is heavier than light.");
                shout("&5&lThe Hollow Sun&7: &fWhat is left of me is heavier than light.");
                world.playSound(center, Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 0.5f);
            }
            if (t >= 196 && t < 196 + CROWN_RAYS * 3) {
                int shown = (t - 196) / 3 + 1;
                if (shown != crownShown) {
                    crownShown = shown;
                    world.playSound(entity.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 0.6f + shown * 0.1f);
                }
            }
            if (beat(t, 222)) {
                maceShown = true;
                world.playSound(entity.getLocation(), Sound.ITEM_MACE_SMASH_AIR, 1.2f, 0.5f);
                de.aetherion.bossengine.fx.ShapeFx.puff(idleMaceGrip(entity), Particle.REVERSE_PORTAL, 30, Math.max(0.4, 0.4), null);
            }
        }
        syncRig(entity);
    }

    private void starfallImpact(LivingEntity entity, double impactR) {
        stopWhoosh();
        blows.landing(center, impactR, VIOLET);
        blows.turning(center.clone().add(0, 2.0, 0), 4.0, VIOLET);
        World world = center.getWorld();
        Location mid = center.clone().add(0, 0.5, 0);
        de.aetherion.bossengine.fx.ShapeFx.puff(mid, Particle.FLASH, 3, Math.max(1.0, 1.0), null);
        for (int i = 0; i < 3; i++) {
            double a = i * Math.PI * 2 / 3;
            de.aetherion.bossengine.fx.ShapeFx.puff(mid.clone().add(Math.cos(a) * 2.0, 0, Math.sin(a) * 2.0), Particle.EXPLOSION_EMITTER, 1, Math.max(0, 0), null);
        }
        de.aetherion.bossengine.fx.ShapeFx.puff(mid, Particle.SONIC_BOOM, 1, Math.max(0, 0), null);
        floorBurst(world, center, 80, impactR * 0.4);
        de.aetherion.bossengine.fx.ShapeFx.puff(mid, Particle.LAVA, 40, Math.max(impactR * 0.4, impactR * 0.4), null);
        burst(world, mid, Particle.END_ROD, 40, 0.8);
        burst(world, mid, Particle.SOUL_FIRE_FLAME, 40, 0.6);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.5f);
        world.playSound(center, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2.0f, 0.5f);
        world.playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.5f, 0.6f);
        world.playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.6f);
        world.playSound(center, Sound.BLOCK_ANVIL_LAND, 0.8f, 0.5f);
        starCrater(impactR);
        dress(entity, Form.COLLAPSE);
        silhouette = Form.COLLAPSE;
        for (Player player : fighters()) {
            Location pl = player.getLocation();
            double r = horizontal(pl, center);
            Vector out = pl.toVector().subtract(center.toVector()).setY(0);
            if (out.lengthSquared() < 0.01) {
                out = new Vector(0.01, 0, 0);
            }
            if (r <= impactR && Math.abs(pl.getY() - floorY) < 6.0) {
                BossHits.crush(player, entity, 90);
                player.setVelocity(out.normalize().multiply(0.9).setY(1.05));
                HudStage.title(player, de.aetherion.bossengine.util.BossTitlesDe.title(player, "&4CRUSHED", "&7Starfall: leave the red disc.", titleTimes()));
            } else {
                player.setVelocity(player.getVelocity().add(new Vector(0, 0.28, 0)));
            }
        }
        double maxR = arenaRadius + 2.0;
        for (int i = 0; i < 3; i++) {
            waves.add(new Shockwave(center.clone(), 1.0, 0.5, maxR, VIOLET, 30.0, i * 14));
        }
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7 + 0.3;
            afterglows.add(new Afterglow(Afterglow.SMOKE, center.clone().add(Math.cos(a) * impactR * 0.8, 0, Math.sin(a) * impactR * 0.8), null, 70));
        }
    }

    // ------------------------------------------------------------------ death: return to the sky

    private boolean tickDeath() {
        deathTick++;
        clock++;
        LivingEntity entity = instance.getEntity();
        World world = deathFocus.getWorld();
        if (world == null) {
            abort();
            return true;
        }
        tickScorches();
        tickShards();
        tickAfterglows();
        double h = entity != null && entity.isValid() ? entity.getHeight() : 3.3;
        Location chest = deathFocus.clone().add(0, h * 0.6, 0);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (deathTick < 40) {
            double t = deathTick / 40.0;
            if (entity != null && entity.isValid()) {
                Location shake = deathFocus.clone().add(random.nextDouble(-0.05, 0.05) * t, 0, random.nextDouble(-0.05, 0.05) * t);
                shake.setYaw(bodyYaw);
                teleportBody(entity, shake);
            }
            coreBoost = (deathTick % 4 < 2 ? 0.15 : -0.1) * (1.0 + t);
            int leaks = 1 + (int) (t * 4);
            for (int i = 0; i < leaks; i++) {
                Vector dir = randomUnit();
                de.aetherion.bossengine.fx.ShapeFx.puff(chest.clone().add(dir.clone().multiply(0.4)), Particle.END_ROD, 0, Math.max(dir.getX(), dir.getZ()), null);
            }
            if (deathTick % 8 == 0) {
                world.playSound(chest, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, 0.6f + (float) t * 0.8f);
            }
            if (deathTick == 20) {
            blows.ending(chest, 2.0, 0);
                world.playSound(chest, Sound.BLOCK_BEACON_POWER_SELECT, 1.2f, 0.6f);
            }
            if (entity != null && entity.isValid()) {
                syncRig(entity);
            }
            return false;
        }
        if (deathTick == 40) {
        blows.ending(chest, 2.4, 1);
            de.aetherion.bossengine.fx.ShapeFx.puff(chest, Particle.FLASH, 1, Math.max(0, 0), null);
            burst(world, chest, Particle.END_ROD, 16, 0.5);
            world.playSound(chest, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 1.3f);
            world.playSound(chest, Sound.BLOCK_GLASS_BREAK, 1.0f, 0.5f);
            world.playSound(chest, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.3f, 0.5f);
            if (entity != null && entity.isValid()) {
                EntityEquipment eq = entity.getEquipment();
                if (eq != null) {
                    eq.setHelmet(null);
                    eq.setChestplate(null);
                    eq.setLeggings(null);
                    eq.setBoots(null);
                }
            }
            spawnHusks();
            if (armor != null) {
                armor.collapse(deathFocus.getY());
            }
            for (Display ray : crown) {
                if (ray != null && ray.isValid()) {
                    Vector v = randomUnit().multiply(0.3).setY(0.35);
                    fx.add(ray);
                    shards.add(new Shard(ray, ray.getLocation().clone(), v, 26));
                }
            }
            crown.clear();
            dropMace();
            coreOverride = chest.clone();
            visualForm = Form.MAIN;
            applyDeathMaterials();
            coreBoost = 0.2;
        }
        tickHusks();
        if (deathTick < 72) {
            coreBoost *= 0.92;
            coreOverride = chest.clone().add(0, Math.sin(deathTick * 0.15) * 0.08, 0);
            if (deathTick == 46 || deathTick == 58 || deathTick == 70) {
            blows.ending(chest, 2.0, (deathTick - 34) / 12);
            blows.gather(chest, 5.0, 10, HOT);
                world.playSound(chest, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.5f);
            }
            if (deathTick % 5 == 0) {
                world.playSound(chest, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 1.2f);
            }
        } else if (deathTick < 140) {
            double u = easeInOut((deathTick - 72) / 68.0);
            double ascend = Math.min(26.0, skyRise + 6.0);
            coreOverride = chest.clone().add(0, ascend * u, 0);
            rigScale = 1.0 - 0.65 * u;
            de.aetherion.bossengine.fx.ShapeFx.puff(coreOverride, Particle.END_ROD, 2, Math.max(0.1, 0.1), null);
            if (deathTick % 2 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(coreOverride, Particle.FIREWORK, 1, Math.max(0.15, 0.15), null);
            }
            if ((deathTick - 72) % 5 == 0) {
                float pitch = 0.6f + (deathTick - 72) / 68.0f * 1.4f;
                world.playSound(coreOverride, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.2f, pitch);
            }
        } else if (deathTick < NOVA_HUSH) {
            fadeStar(world, chest);
        } else if (deathTick < NOVA_BLAST) {
            hushStar(world, chest);
        } else if (deathTick < DEATH_TICKS) {
            tickSupernova(world, deathTick - NOVA_BLAST);
            if (deathTick == NOVA_REMNANT) {
                for (Husk husk : husks) {
                    if (husk.stand != null && husk.stand.isValid()) {
                        de.aetherion.bossengine.fx.ShapeFx.puff(husk.stand.getLocation().add(0, 1.0, 0), Particle.SMOKE, 8, Math.max(0.2, 0.2), null);
                    }
                }
                clearHusks();
                if (armor != null) {
                    armor.remove();
                }
            }
        }
        if (deathTick < DEATH_TICKS) {
            if (entity != null && entity.isValid()) {
                syncRig(entity);
            }
            return false;
        }
        if (entity != null && entity.isValid()) {
            entity.remove();
        }
        clearCombatFx();
        clearRig();
        clearHusks();
        clearDeathNova();
        revertAllScorch();
        rigScale = 1.0;
        return true;
    }

    // ------------------------------------------------------------------ death: supernova (visual only)

    /*
     * 140-151 the last light: the rise song winds down, the star cools white → gold → ember → crimson and inhales.
     * 152-157 true silence: every sound cut, a black pinpoint where the sun was, the whole blast staged unseen.
     * 158 detonation · 158-171 shells, SN-1987A ring hourglass, light spikes, polar jets, burning ejecta,
     * the shock sweeps the arena floor · 172-181 pulsar remnant sweeps its beams through a violet nebula,
     * stardust ash falls · 182 the pulsar winks out · 182-185 calm.
     * Nothing here damages, pushes, or otherwise touches a player.
     */
    private void fadeStar(World world, Location chest) {
        int t = deathTick - NOVA_FADE;
        double f = t / (double) (NOVA_HUSH - NOVA_FADE - 1);
        Location focus = novaApex(chest);
        deathNovaFocus = focus;
        coreOverride = focus.clone();
        coreBoost = 0.0;
        boolean flicker = t >= 4 && t % (t >= 8 ? 2 : 3) == 0;
        rigScale = (0.35 - 0.23 * easeInOut(f)) * (flicker ? 0.62 : 1.0);
        switch (t) {
            case 0 -> {
                stopWhoosh();
                setBlock(shell, Material.YELLOW_STAINED_GLASS, GOLD);
                skySound(focus, Sound.BLOCK_BEACON_DEACTIVATE, 1.2f, 0.7f);
                skySound(focus, Sound.BLOCK_CONDUIT_DEACTIVATE, 1.0f, 0.6f);
                skySound(focus, Sound.ENTITY_WARDEN_HEARTBEAT, 1.4f, 0.5f);
            }
            case 4 -> {
                setBlock(coreB, Material.SHROOMLIGHT, null);
                setBlock(shell, Material.ORANGE_STAINED_GLASS, EMBER);
            }
            case 7 -> skySound(focus, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.42f);
            case 8 -> {
                setBlock(coreA, Material.OCHRE_FROGLIGHT, null);
                setBlock(coreB, Material.MAGMA_BLOCK, null);
                setBlock(shell, Material.RED_STAINED_GLASS, CRIMSON);
            }
            default -> {
            }
        }
        if (t == 1 || t == 5 || t == 9) {
            float step = (t - 1) / 8.0f;
            skySound(focus, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.9f - step * 0.6f, 1.9f - step * 1.1f);
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int inhale = 2 + t / 3;
        for (int i = 0; i < inhale; i++) {
            Vector dir = randomUnit();
            double r = 4.5 + random.nextDouble(3.5);
            Location from = focus.clone().add(dir.clone().multiply(r));
            de.aetherion.bossengine.fx.ShapeFx.puff(from, Particle.END_ROD, 0, Math.max(-dir.getX(), -dir.getZ()), null);
        }
        if (t % 2 == 0) {
            ringForce(world, focus, 0.4 + 2.6 * (1.0 - f), f < 0.5 ? EMBER : CRIMSON, 0.9f);
        }
        if (t % 3 == 0) {
            de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.DUST, 3, Math.max(0.12, 0.12), new Particle.DustOptions(f < 0.5 ? GOLD : CRIMSON, 1.1f));
        }
    }

    private void hushStar(World world, Location chest) {
        int t = deathTick - NOVA_HUSH;
        Location focus = deathNovaFocus != null ? deathNovaFocus : novaApex(chest);
        if (t == 0) {
            for (Player player : viewers(focus)) {
                player.stopAllSounds();
            }
            clearRig();
            rigScale = 0.01;
            coreOverride = null;
            stageSupernova(focus);
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location at = focus.clone();
        if (t >= 3) {
            at.add(random.nextDouble(-0.06, 0.06), random.nextDouble(-0.06, 0.06), random.nextDouble(-0.06, 0.06));
        }
        float size = t < 5 ? 0.24f : 0.05f;
        place(deathNovaSeed, at, centered(new Quaternionf().rotateY(t * 0.9f).rotateX(0.6f), size), 1);
        if (t == 4) {
            tiltedRing(world, focus, deathNovaTilt, 3.6, 0.0, 40, new Particle.DustOptions(PHOTON, 0.7f));
        }
        if (t == 5) {
            tiltedRing(world, focus, deathNovaTilt, 1.2, 0.0, 20, new Particle.DustOptions(HOT, 0.9f));
        }
    }

    /** Spawned invisible during the silence so every piece interpolates from the first frame of the blast. */
    private void stageSupernova(Location focus) {
        clearDeathNova();
        deathNovaFocus = focus.clone();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        deathNovaTilt = new Quaternionf().rotateY((float) random.nextDouble(Math.PI * 2)).rotateX(0.28f);
        deathNovaSpin = 0.0f;
        deathNovaSeed = spawnBlock(focus, "seed", Material.BLACK_CONCRETE.createBlockData(), VOID, 1);

        for (int i = 0; i < 2; i++) {
            deathNovaShells.add(spawnBlock(focus, "dshell", Material.PEARLESCENT_FROGLIGHT.createBlockData(), null, 0));
        }
        for (Material mat : NOVA_SHELL_MATS) {
            for (int k = 0; k < 2; k++) {
                deathNovaShells.add(spawnBlock(focus, "dshell", mat.createBlockData(), null, 0));
            }
        }

        for (int ring = 0; ring < NOVA_RING_SEGS.length; ring++) {
            Material mat = ring == 0 ? Material.PEARLESCENT_FROGLIGHT : Material.PURPLE_STAINED_GLASS;
            Color glow = ring == 0 ? SOLAR : VIOLET;
            for (int seg = 0; seg < NOVA_RING_SEGS[ring]; seg++) {
                deathNovaRings.add(spawnBlock(focus, "dring", mat.createBlockData(), glow, 0));
            }
        }

        double height = Math.max(6.0, focus.getY() - floorY);
        double reach = height + 4.0;
        int spikes = 16;
        for (int i = 0; i < spikes; i++) {
            double y = 1.0 - 2.0 * (i + 0.5) / spikes;
            double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double a = i * 2.39996 + random.nextDouble(0.4);
            double len = reach * random.nextDouble(0.45, 0.85);
            if (y < 0) {
                len = Math.min(len, (height - 3.0) / -y);
            }
            deathNovaRayReach.add(new Vector3f((float) (Math.cos(a) * r), (float) y, (float) (Math.sin(a) * r)).mul((float) len));
            deathNovaRays.add(spawnBlock(focus, "dray", Material.PEARLESCENT_FROGLIGHT.createBlockData(), HOT, 0));
        }
        deathNovaRayReach.add(deathNovaTilt.transform(new Vector3f(0, 1, 0)).mul((float) (reach * 1.6)));
        deathNovaRays.add(spawnBlock(focus, "dray", Material.WHITE_STAINED_GLASS.createBlockData(), PHOTON, 0));
        deathNovaRayReach.add(deathNovaTilt.transform(new Vector3f(0, -1, 0)).mul((float) (height * 0.6)));
        deathNovaRays.add(spawnBlock(focus, "dray", Material.WHITE_STAINED_GLASS.createBlockData(), PHOTON, 0));

        for (int i = 0; i < 2; i++) {
            deathNovaBeams[i] = spawnBlock(focus, "dbeam", Material.WHITE_STAINED_GLASS.createBlockData(), PHOTON, 0);
        }

        Material[] rock = {Material.MAGMA_BLOCK, Material.SHROOMLIGHT, Material.OCHRE_FROGLIGHT,
                Material.CRYING_OBSIDIAN, Material.PEARLESCENT_FROGLIGHT};
        Color[] heat = {EMBER, GOLD, SOLAR, VIOLET, HOT};
        for (int i = 0; i < 24; i++) {
            int kind = i % rock.length;
            Display chunk = spawnBlock(focus, "chunk", rock[kind].createBlockData(), heat[kind], 1);
            Vector vel = randomUnit().multiply(random.nextDouble(1.5, 2.4));
            deathNovaEjecta.add(new Ejecta(chunk, focus.clone(), vel, heat[kind],
                    (float) random.nextDouble(0.5, 1.0), random.nextInt(16, 27)));
        }
    }

    private void tickSupernova(World world, int age) {
        Location focus = deathNovaFocus;
        if (focus == null) {
            return;
        }
        double height = Math.max(6.0, focus.getY() - floorY);
        double reach = height + 4.0;
        int remnant = NOVA_REMNANT - NOVA_BLAST;
        int calm = NOVA_CALM - NOVA_BLAST;
        if (age == 0) {
            detonate(world, focus);
        }
        if (age < calm) {
            tickNovaShells(world, focus, reach, age);
            tickNovaRings(reach, age, remnant, calm);
            tickNovaRays(age);
            tickNovaEjecta(world);
        }
        if (age > 0 && age < remnant) {
            double r = reach * 1.3 * easeOutQuart((age + 1) / (double) remnant);
            tiltedRing(world, focus, deathNovaTilt, r, 0.0, 64, new Particle.DustOptions(age % 2 == 0 ? HOT : SOLAR, 1.6f));
            if (age % 2 == 0) {
                Particle.DustOptions violet = new Particle.DustOptions(VIOLET, 1.3f);
                tiltedRing(world, focus, deathNovaTilt, r * NOVA_RING_SCALE[1], r * NOVA_RING_LIFT[1], 36, violet);
                tiltedRing(world, focus, deathNovaTilt, r * NOVA_RING_SCALE[2], r * NOVA_RING_LIFT[2], 36, violet);
                double cloud = 1.0 + r * 0.4;
                de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.FIREWORK, 30, Math.max(cloud, cloud), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.END_ROD, 16, Math.max(cloud, cloud), null);
            }
            if (age == 2) {
                de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.FLASH, 4, Math.max(3.0, 3.0), null);
                skySound(focus, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE_FAR, 1.6f, 0.7f);
                skySound(focus, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.4f, 0.5f);
            }
            if (age == 3) {
                titleNear("&f&l✦ SUPERNOVA ✦", "&6The Hollow Sun &7is back in the sky");
            }
            if (age == 4) {
                shout("&6&lThe Hollow Sun &fwent supernova. &7The sky took it back.");
            }
            if (age == 5) {
                skySound(focus, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.4f, 0.55f);
            }
            if (age == 10) {
                skySound(focus, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.9f, 0.45f);
            }
            if (age >= 5) {
                sweepFloor(world, (age - 5) / (double) (remnant - 6));
            }
        }
        if (age >= remnant && age < calm) {
            tickPulsar(world, focus, (age - remnant) / (double) (calm - remnant - 1), age - remnant);
            stardust(world, 14);
        }
        if (age == calm) {
            de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.END_ROD, 12, Math.max(0.1, 0.1), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.FIREWORK, 6, Math.max(0.1, 0.1), null);
            skySound(focus, Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.4f);
            skySound(focus, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 0.5f);
            clearDeathNova();
        }
        if (age == calm + 1) {
            Location ground = deathFocus != null ? deathFocus : focus;
            world.playSound(ground, Sound.BLOCK_BELL_RESONATE, 0.7f, 1.3f);
            shout("&8…and the sky is quiet again.");
        }
        if (age > calm) {
            stardust(world, Math.max(1, 8 - (age - calm) * 2));
        }
    }

    private void detonate(World world, Location focus) {
        place(deathNovaSeed, focus, centered(new Quaternionf(), 0.001f), 0);
        de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.FLASH, 8, Math.max(1.5, 1.5), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.EXPLOSION_EMITTER, 4, Math.max(1.0, 1.0), null);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            Vector3f p = deathNovaTilt.transform(new Vector3f((float) (Math.cos(a) * 2.5), 0, (float) (Math.sin(a) * 2.5)));
            de.aetherion.bossengine.fx.ShapeFx.puff(focus.clone().add(p.x, p.y, p.z), Particle.SONIC_BOOM, 1, Math.max(0, 0), null);
        }
        burst(world, focus, Particle.END_ROD, 140, 1.7);
        burst(world, focus, Particle.FIREWORK, 90, 1.3);
        burst(world, focus, Particle.FLAME, 70, 1.0);
        burst(world, focus, Particle.SOUL_FIRE_FLAME, 40, 0.8);
        burst(world, focus, Particle.ELECTRIC_SPARK, 40, 1.2);
        de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.DUST, 80, Math.max(2.0, 2.0), new Particle.DustOptions(HOT, 2.4f));
        de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.DUST, 60, Math.max(3.0, 3.0), new Particle.DustOptions(SOLAR, 2.0f));
        de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.DUST, 50, Math.max(4.0, 4.0), new Particle.DustOptions(VIOLET, 1.8f));
        tiltedRing(world, focus, deathNovaTilt, 4.0, 0.0, 48, new Particle.DustOptions(HOT, 2.0f));
        for (Player player : viewers(focus)) {
            Location eye = player.getEyeLocation();
            Location glare = eye.add(eye.getDirection().multiply(1.2));
            de.aetherion.core.api.Vfx.only(player, () -> de.aetherion.core.api.Vfx.burst(glare, Color.WHITE, 2.6, 5));
        }
        skySound(focus, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.5f);
        skySound(focus, Sound.ENTITY_GENERIC_EXPLODE, 1.6f, 0.8f);
        skySound(focus, Sound.ENTITY_WARDEN_SONIC_BOOM, 2.0f, 0.5f);
        skySound(focus, Sound.ITEM_TRIDENT_THUNDER, 1.6f, 0.6f);
        skySound(focus, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.4f, 0.5f);
        skySound(focus, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.4f, 0.6f);
        skySound(focus, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST_FAR, 1.6f, 0.6f);
        skySound(focus, Sound.BLOCK_BEACON_ACTIVATE, 1.4f, 1.8f);
        skySound(focus, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.5f, 0.5f);
        skySound(focus, Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.2f);
        skySound(focus, Sound.ITEM_TOTEM_USE, 0.9f, 0.6f);
    }

    /* Indices 0-1: the white-hot core flash. Then two cubes per shell layer, crossed so the pair reads round. */
    private void tickNovaShells(World world, Location focus, double reach, int age) {
        for (int i = 0; i < 2 && i < deathNovaShells.size(); i++) {
            Display flash = deathNovaShells.get(i);
            if (flash == null || !flash.isValid()) {
                continue;
            }
            if (age >= 5) {
                discard(flash);
                continue;
            }
            if (age == 3) {
                setBlock(flash, Material.WHITE_STAINED_GLASS, null);
            }
            float size = age < 2 ? 6.5f : 11.0f;
            Quaternionf rot = i == 0 ? new Quaternionf().rotateY(age * 0.2f)
                    : new Quaternionf().rotateY(0.785f - age * 0.2f).rotateX(0.615f).rotateZ(0.785f);
            place(flash, focus, centered(rot, size), 2);
        }
        for (int layer = 0; layer < NOVA_SHELL_MATS.length; layer++) {
            int ticks = NOVA_SHELL_TICKS[layer];
            double max = reach * NOVA_SHELL_REACH[layer];
            for (int k = 0; k < 2; k++) {
                int index = 2 + layer * 2 + k;
                if (index >= deathNovaShells.size()) {
                    continue;
                }
                Display layerShell = deathNovaShells.get(index);
                if (layerShell == null || !layerShell.isValid()) {
                    continue;
                }
                if (age > ticks) {
                    if (k == 0) {
                        dissolve(world, focus, max, NOVA_SHELL_TINT[layer]);
                    }
                    discard(layerShell);
                    continue;
                }
                double r = max * easeOutQuart((age + 1) / (double) ticks);
                float turn = age * 0.03f * (layer + 1);
                Quaternionf rot = k == 0 ? new Quaternionf().rotateY(turn).rotateX(0.615f).rotateZ(0.785f)
                        : new Quaternionf().rotateY(0.4f - turn * 0.7f);
                place(layerShell, focus, centered(rot, (float) (r * 2.0)), 2);
            }
        }
    }

    /* Equatorial ring plus the two coaxial outer rings: an hourglass that expands, cools, and thins to nothing. */
    private void tickNovaRings(double reach, int age, int remnant, int calm) {
        double peak = reach * 1.3;
        double radius;
        float thick;
        float width;
        if (age < remnant) {
            double u = easeOutQuart((age + 1) / (double) remnant);
            radius = peak * u;
            thick = (float) (0.9 - 0.6 * u);
            width = (float) (1.4 + 2.0 * u);
        } else {
            double u = Math.min(1.0, (age - remnant + 1) / (double) (calm - remnant));
            radius = peak + reach * 0.25 * u;
            thick = (float) Math.max(0.01, 0.3 * (1.0 - u));
            width = (float) (3.4 - 2.4 * u);
        }
        int index = 0;
        for (int ring = 0; ring < NOVA_RING_SEGS.length; ring++) {
            int segs = NOVA_RING_SEGS[ring];
            double r = radius * NOVA_RING_SCALE[ring];
            double lift = radius * NOVA_RING_LIFT[ring];
            float w = ring == 0 ? width : width * 0.6f;
            for (int seg = 0; seg < segs; seg++, index++) {
                if (index >= deathNovaRings.size()) {
                    return;
                }
                Display piece = deathNovaRings.get(index);
                if (piece == null || !piece.isValid()) {
                    continue;
                }
                if (ring == 0 && age == 6) {
                    setBlock(piece, Material.OCHRE_FROGLIGHT, GOLD);
                } else if (ring == 0 && age == remnant) {
                    setBlock(piece, Material.ORANGE_STAINED_GLASS, EMBER);
                }
                place(piece, deathNovaFocus, novaSegment(seg, segs, r, lift, thick, w), 2);
            }
        }
    }

    /* Sixteen light spikes and two polar jets: they lance out, stretch, and thin to threads. */
    private void tickNovaRays(int age) {
        int spikes = deathNovaRays.size() - 2;
        for (int i = 0; i < deathNovaRays.size() && i < deathNovaRayReach.size(); i++) {
            Display ray = deathNovaRays.get(i);
            if (ray == null || !ray.isValid()) {
                continue;
            }
            boolean jet = i >= spikes;
            int life = jet ? 14 : 10;
            if (age > life) {
                discard(ray);
                continue;
            }
            Vector3f full = deathNovaRayReach.get(i);
            float max = full.length();
            float len;
            float width;
            if (age < 3) {
                len = max * (0.55f + 0.225f * age);
                width = jet ? 1.6f : 0.9f;
            } else {
                float p = (age - 2) / (float) (life - 2);
                len = max * (1.0f + 0.4f * p);
                width = Math.max(0.01f, (jet ? 1.6f : 0.9f) * (1.0f - p));
            }
            place(ray, deathNovaFocus, rod(full, 0.2f, len, width), 2);
        }
    }

    private void tickNovaEjecta(World world) {
        Iterator<Ejecta> it = deathNovaEjecta.iterator();
        while (it.hasNext()) {
            Ejecta chunk = it.next();
            chunk.life--;
            if (chunk.life <= 0 || chunk.display == null || !chunk.display.isValid() || chunk.pos.getY() < floorY + 3.0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(chunk.pos, Particle.END_ROD, 4, Math.max(0.1, 0.1), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(chunk.pos, Particle.SMOKE, 3, Math.max(0.1, 0.1), null);
                discard(chunk.display);
                it.remove();
                continue;
            }
            Location prev = chunk.pos.clone();
            chunk.pos.add(chunk.vel);
            chunk.vel.multiply(0.9);
            chunk.vel.setY(chunk.vel.getY() - 0.012);
            float turn = chunk.life * 0.5f;
            float size = chunk.size * Math.min(1.0f, chunk.life / 8.0f);
            place(chunk.display, chunk.pos, centered(new Quaternionf().rotateY(turn).rotateX(turn * 0.7f), size), 1);
            streak(world, prev, chunk.pos, chunk.color, true);
        }
    }

    /* The neutron-star remnant: a spinning white point sweeping two beams, spinning down while its chime fades. */
    private void tickPulsar(World world, Location focus, double p, int t) {
        if (t == 0) {
            setBlock(deathNovaSeed, Material.PEARLESCENT_FROGLIGHT, HOT);
            de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.FLASH, 1, Math.max(0, 0), null);
            skySound(focus, Sound.BLOCK_BEACON_AMBIENT, 1.2f, 0.6f);
        }
        deathNovaSpin += (float) (0.9 - 0.6 * p);
        float core = (float) ((t % 2 == 0 ? 0.42 : 0.3) * (1.0 - 0.6 * p));
        place(deathNovaSeed, focus, centered(new Quaternionf().rotateY(deathNovaSpin * 1.7f).rotateX(0.6f), core), 1);
        double tilt = 0.5;
        Vector3f axis = deathNovaTilt.transform(new Vector3f(
                (float) (Math.sin(tilt) * Math.cos(deathNovaSpin)), (float) Math.cos(tilt), (float) (Math.sin(tilt) * Math.sin(deathNovaSpin))));
        float len = (float) (18.0 * (1.0 - 0.5 * p));
        float width = (float) (0.18 * (1.0 - p) + 0.02);
        place(deathNovaBeams[0], focus, rod(axis, 0.3f, len, width), 1);
        place(deathNovaBeams[1], focus, rod(new Vector3f(axis).negate(), 0.3f, len, width), 1);
        if (t % 3 == 0) {
            skySound(focus, Sound.BLOCK_NOTE_BLOCK_CHIME, (float) (0.8 * (1.0 - p) + 0.15), (float) (2.0 - 0.3 * p));
        }
        if (t % 2 == 0) {
            double spread = 6.0 + 4.0 * p;
            de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.DUST, 20, Math.max(spread, spread), new Particle.DustOptions(VIOLET, 1.6f));
            de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.DUST, 14, Math.max(spread, spread), new Particle.DustOptions(CRIMSON, 1.4f));
            de.aetherion.bossengine.fx.ShapeFx.puff(focus, Particle.DUST, 10, Math.max(spread * 0.5, spread * 0.5), new Particle.DustOptions(SOLAR, 1.2f));
        }
        de.aetherion.bossengine.fx.ShapeFx.puff(focus.clone().add(axis.x * len, axis.y * len, axis.z * len), Particle.END_ROD, 1, Math.max(0, 0), null);
    }

    /** The shockwave reaching the Bloodstone: a ring of light washing out across the floor. Visual only. */
    private void sweepFloor(World world, double g) {
        Location mid = center != null ? center : deathFocus;
        if (mid == null) {
            return;
        }
        double r = 1.0 + (arenaRadius + 6.0) * easeOut(g);
        Location floor = mid.clone();
        floor.setY(floorY + 0.15);
        ringForce(world, floor, r, g < 0.5 ? HOT : SOLAR, 1.4f);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 20; i++) {
            double a = random.nextDouble(Math.PI * 2);
            Location at = floor.clone().add(Math.cos(a) * r, 0.1, Math.sin(a) * r);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.WHITE_ASH, 2, Math.max(0.2, 0.2), null);
            if (i % 4 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.END_ROD, 0, Math.max(0, 0), null);
            }
        }
    }

    private void stardust(World world, int count) {
        Location mid = center != null ? center : deathFocus;
        if (mid == null) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble(Math.PI * 2);
            double r = Math.sqrt(random.nextDouble()) * (arenaRadius + 4.0);
            Location at = mid.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            at.setY(floorY + random.nextDouble(6.0, 16.0));
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.WHITE_ASH, 2, Math.max(0.5, 0.5), null);
            if (i % 5 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.END_ROD, 0, Math.max(0, 0), null);
            }
        }
    }

    private static void dissolve(World world, Location focus, double radius, Color color) {
        if (de.aetherion.core.api.Vfx.burst(focus, color, Math.max(1.5, radius * 2.2), 14)) {
            de.aetherion.core.api.Vfx.motes(focus, color, 6, radius * 0.6, new Vector(0, 1.6, 0), 30);
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.6f);
        for (int i = 0; i < 48; i++) {
            Vector dir = randomUnit();
            Location at = focus.clone().add(dir.clone().multiply(radius));
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.FIREWORK, 0, Math.max(dir.getX(), dir.getZ()), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.DUST, 1, Math.max(0.3, 0.3), dust);
        }
    }

    private Location novaApex(Location chest) {
        return chest.clone().add(0, Math.min(26.0, skyRise + 6.0), 0);
    }

    /** One tangential slab of a ring lying in {@link #deathNovaTilt}, anchored at the nova focus. */
    private Transformation novaSegment(int seg, int segs, double radius, double lift, float thick, float width) {
        double a = Math.PI * 2 * seg / segs;
        float len = (float) (Math.PI * 2 * radius / segs * 1.1) + 0.05f;
        Quaternionf rot = new Quaternionf(deathNovaTilt).rotateY((float) -(a + Math.PI / 2));
        Vector3f mid = deathNovaTilt.transform(new Vector3f((float) (Math.cos(a) * radius), (float) lift, (float) (Math.sin(a) * radius)));
        Vector3f offset = rot.transform(new Vector3f(-len / 2f, -thick / 2f, -width / 2f)).add(mid);
        return new Transformation(offset, rot, new Vector3f(len, thick, width), new Quaternionf());
    }

    private static void tiltedRing(World world, Location at, Quaternionf plane, double radius, double lift, int points,
                                   Particle.DustOptions dust) {
        if (de.aetherion.core.api.Vfx.holdPlane(at.clone().add(plane.transform(new Vector3f(0, (float) lift, 0)).x, plane.transform(new Vector3f(0, (float) lift, 0)).y,
                plane.transform(new Vector3f(0, (float) lift, 0)).z), dust.getColor(), radius, plane)) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            Vector3f p = plane.transform(new Vector3f((float) (Math.cos(a) * radius), (float) lift, (float) (Math.sin(a) * radius)));
            de.aetherion.bossengine.fx.ShapeFx.puff(at.clone().add(p.x, p.y, p.z), Particle.DUST, 1, Math.max(0, 0), dust);
        }
    }

    /** Played beside each viewer, from the star's direction: the apex is too high for world sounds to carry. */
    private void skySound(Location from, Sound sound, float volume, float pitch) {
        for (Player player : viewers(from)) {
            Location ear = player.getEyeLocation();
            Vector to = from.toVector().subtract(ear.toVector());
            double d = to.length();
            Location at = d > 6.0 ? ear.add(to.multiply(6.0 / d)) : from;
            player.playSound(at, sound, volume, pitch);
        }
    }

    private void clearDeathNova() {
        for (Display display : deathNovaShells) {
            discard(display);
        }
        for (Display display : deathNovaRings) {
            discard(display);
        }
        for (Display display : deathNovaRays) {
            discard(display);
        }
        for (Ejecta chunk : deathNovaEjecta) {
            discard(chunk.display);
        }
        for (int i = 0; i < deathNovaBeams.length; i++) {
            discard(deathNovaBeams[i]);
            deathNovaBeams[i] = null;
        }
        discard(deathNovaSeed);
        deathNovaSeed = null;
        deathNovaShells.clear();
        deathNovaRings.clear();
        deathNovaRays.clear();
        deathNovaRayReach.clear();
        deathNovaEjecta.clear();
    }

    private void spawnHusks() {
        clearHusks();
        if (armor != null) {
            return;     // the war-plate is his own modelled rig and falls itself (armor.collapse): no armour stands
        }
        World world = deathFocus.getWorld();
        double scale = foldBase > 0 ? foldBase : instance.getTemplate().getAttributes().getScale();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 4; i++) {
            ItemStack piece = deathArmor[i];
            if (piece == null || piece.getType().isAir()) {
                continue;
            }
            Location at = deathFocus.clone();
            at.setYaw(bodyYaw);
            ArmorStand stand = world.spawn(at, ArmorStand.class, s -> {
                s.setInvisible(true);
                s.setMarker(true);
                s.setGravity(false);
                s.setBasePlate(false);
                s.setPersistent(false);
                s.setSilent(true);
                s.setInvulnerable(true);
                instance.getKeys().tagBeamFx(s, instance.getInstanceId());
            });
            AttributeUtil.setBase(stand, AttributeUtil.scale(), scale);
            EntityEquipment eq = stand.getEquipment();
            switch (i) {
                case 0 -> eq.setHelmet(piece);
                case 1 -> eq.setChestplate(piece);
                case 2 -> eq.setLeggings(piece);
                default -> eq.setBoots(piece);
            }
            double a = Math.toRadians(bodyYaw) + i * Math.PI / 2 + random.nextDouble(-0.4, 0.4);
            Vector v = new Vector(Math.cos(a) * 0.14, 0.28 - i * 0.04, Math.sin(a) * 0.14);
            // Marker stands report no height; use the unscaled stand height so each piece lands on the floor.
            double drop = 1.975 * scale * (0.78 - i * 0.24);
            husks.add(new Husk(stand, at.clone(), v, i, drop));
        }
    }

    private void tickHusks() {
        World world = deathFocus.getWorld();
        for (Husk husk : husks) {
            if (husk.stand == null || !husk.stand.isValid() || husk.landed) {
                continue;
            }
            husk.age++;
            husk.pos.add(husk.vel);
            husk.vel.setY(husk.vel.getY() - 0.045);
            double floor = deathFocus.getY() - husk.drop;
            if (husk.pos.getY() <= floor && husk.vel.getY() < 0) {
                husk.pos.setY(floor);
                husk.landed = true;
                world.playSound(husk.pos, Sound.BLOCK_NETHERITE_BLOCK_FALL, 1.1f, 0.6f);
                world.playSound(husk.pos, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.8f, 0.5f);
                de.aetherion.bossengine.fx.ShapeFx.puff(husk.pos.clone().add(0, husk.drop, 0), Particle.SMOKE, 6, Math.max(0.2, 0.2), null);
            }
            husk.stand.teleport(husk.pos);
            double tumble = husk.age * 0.22;
            switch (husk.slot) {
                case 0 -> husk.stand.setHeadPose(new EulerAngle(tumble, tumble * 0.4, husk.landed ? 1.2 : tumble * 0.7));
                case 1 -> husk.stand.setBodyPose(new EulerAngle(Math.min(1.4, tumble * 0.5), 0, 0));
                default -> {
                    husk.stand.setLeftLegPose(new EulerAngle(Math.min(1.2, tumble * 0.4), 0, -Math.min(0.5, tumble * 0.2)));
                    husk.stand.setRightLegPose(new EulerAngle(-Math.min(1.2, tumble * 0.4), 0, Math.min(0.5, tumble * 0.2)));
                }
            }
        }
    }

    private void clearHusks() {
        for (Husk husk : husks) {
            if (husk.stand != null && husk.stand.isValid()) {
                husk.stand.remove();
            }
        }
        husks.clear();
    }

    private void dropMace() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (Display part : new Display[]{maceShaft, maceHead, maceStar}) {
            if (part != null && part.isValid()) {
                Vector v = new Vector(random.nextDouble(-0.15, 0.15), 0.25, random.nextDouble(-0.15, 0.15));
                fx.add(part);
                shards.add(new Shard(part, part.getLocation().clone(), v, 34));
            }
        }
        maceShaft = null;
        maceHead = null;
        maceStar = null;
    }

    // ------------------------------------------------------------------ rig

    private void spawnRig(LivingEntity entity) {
        spawnCore(entity);
        spawnArmor(entity, true);
        spawnCrown(entity);
        spawnMace(entity);
        crownShown = CROWN_RAYS;
        maceShown = true;
    }

    private void spawnCore(LivingEntity entity) {
        discardRig(coreA);
        discardRig(coreB);
        discardRig(shell);
        Location at = corePos(entity);
        coreA = spawnRigBlock(at, "core_a", Material.OCHRE_FROGLIGHT.createBlockData());
        coreB = spawnRigBlock(at, "core_b", Material.SHROOMLIGHT.createBlockData());
        shell = spawnRigBlock(at, "shell", Material.ORANGE_STAINED_GLASS.createBlockData());
        applyRigMaterials(visualForm);
    }

    private void spawnCrown(LivingEntity entity) {
        for (Display ray : crown) {
            discardRig(ray);
        }
        crown.clear();
        Location at = entity.getLocation().clone().add(0, entity.getHeight(), 0);
        for (int i = 0; i < CROWN_RAYS; i++) {
            crown.add(spawnRigBlock(at, "ray", Material.END_ROD.createBlockData()));
        }
        applyRigMaterials(visualForm);
    }

    private void spawnMace(LivingEntity entity) {
        discardRig(maceShaft);
        discardRig(maceHead);
        discardRig(maceStar);
        Location at = idleMaceGrip(entity);
        maceShaft = spawnRigBlock(at, "mace_shaft", Material.POLISHED_BASALT.createBlockData());
        maceHead = spawnRigBlock(at, "mace_head", Material.GILDED_BLACKSTONE.createBlockData());
        maceStar = spawnRigBlock(at, "mace_star", Material.SHROOMLIGHT.createBlockData());
        applyRigMaterials(visualForm);
    }

    private void applyRigMaterials(Form form) {
        Material a;
        Material b;
        Material glass;
        Material ray;
        Material star;
        Color glow;
        switch (form) {
            case GIANT -> {
                a = Material.SHROOMLIGHT;
                b = Material.MAGMA_BLOCK;
                glass = Material.RED_STAINED_GLASS;
                ray = Material.END_ROD;
                star = Material.MAGMA_BLOCK;
                glow = FLARE;
            }
            case COLLAPSE -> {
                a = Material.BLACK_CONCRETE;
                b = Material.CRYING_OBSIDIAN;
                glass = Material.PURPLE_STAINED_GLASS;
                ray = Material.AMETHYST_CLUSTER;
                star = Material.BLACK_CONCRETE;
                glow = PHOTON;
            }
            default -> {
                a = Material.OCHRE_FROGLIGHT;
                b = Material.SHROOMLIGHT;
                glass = Material.ORANGE_STAINED_GLASS;
                ray = Material.END_ROD;
                star = Material.SHROOMLIGHT;
                glow = GOLD;
            }
        }
        if (armor != null) {
            // Snug and gold-trimmed; pushed apart round a swollen star with molten seams; crushed in and trembling.
            switch (form) {
                case GIANT -> armor.metal(Material.GILDED_BLACKSTONE, Material.MAGMA_BLOCK, Material.SHROOMLIGHT, FLARE, 1.22f, 0f);
                case COLLAPSE -> armor.metal(Material.OBSIDIAN, Material.AMETHYST_BLOCK, Material.CRYING_OBSIDIAN, VIOLET, 0.9f, 0.012f);
                default -> armor.metal(Material.POLISHED_BLACKSTONE, Material.GOLD_BLOCK, Material.SHROOMLIGHT, GOLD, 1f, 0f);
            }
        }
        setBlock(coreA, a, form == Form.COLLAPSE ? PHOTON : null);
        setBlock(coreB, b, null);
        setBlock(shell, glass, glow);
        for (Display r : crown) {
            setBlock(r, ray, null);
        }
        setBlock(maceStar, star, glow);
    }

    private void applyDeathMaterials() {
        setBlock(coreA, Material.PEARLESCENT_FROGLIGHT, null);
        setBlock(coreB, Material.OCHRE_FROGLIGHT, null);
        setBlock(shell, Material.WHITE_STAINED_GLASS, SOLAR);
    }

    /** Another look of a piece (the star's forms, a beam that fires). The colour was the outline once: unused. */
    private void setBlock(Display display, Material material, Color glow) {
        if (display == null || !display.isValid()) {
            return;
        }
        BossBlocks.show(display, SET, pieces.get(display.getUniqueId()), material);
    }

    private void syncRig(LivingEntity entity) {
        Form form = visualForm;
        Location feet = entity.getLocation();
        double h = entity.getHeight();
        spin += switch (form) {
            case MAIN -> 0.09f;
            case GIANT -> 0.05f;
            case COLLAPSE -> 0.16f;
        };
        Location corePos = coreOverride != null ? coreOverride : feet.clone().add(0, h * 0.6, 0);
        double base = switch (form) {
            case MAIN -> 0.5;
            case GIANT -> 0.95;
            case COLLAPSE -> 0.42;
        };
        double pulse = switch (form) {
            case MAIN -> 0.04 * Math.sin(clock * 0.18);
            case GIANT -> 0.07 * Math.sin(clock * 0.1);
            case COLLAPSE -> 0.05 * Math.sin(clock * 0.5) - (clock % 23 == 0 ? 0.1 : 0.0);
        };
        double shellRatio = form == Form.COLLAPSE ? 1.35 : 1.55;
        float s = (float) Math.max(0.02, (base + coreBoost + coreKick + pulse) * rigScale);
        place(coreA, corePos, centered(new Quaternionf().rotateY(spin).rotateX(0.62f), s), 2);
        place(coreB, corePos, centered(new Quaternionf().rotateY(-spin * 1.3f).rotateZ(0.785f).rotateX(0.615f), s * 0.9f), 2);
        place(shell, corePos, centered(new Quaternionf().rotateY(spin * 0.4f).rotateX(0.3f), (float) (s * shellRatio)), 2);

        Location crownPos = feet.clone().add(0, h * 1.18, 0);
        double tilt = form == Form.COLLAPSE ? 0.95 : 0.35;
        float rayLen = (float) ((form == Form.GIANT ? 0.8 : 0.55) * rigScale);
        for (int i = 0; i < crown.size(); i++) {
            double a = spin * 0.3 + i * Math.PI * 2 / crown.size();
            Vector3f dir = new Vector3f((float) (Math.cos(a) * Math.cos(tilt)), (float) Math.sin(tilt), (float) (Math.sin(a) * Math.cos(tilt)));
            float shown = i < crownShown ? 1.0f : 0.0f;
            place(crown.get(i), crownPos, rod(dir, (float) (0.28 * rigScale), Math.max(0.001f, rayLen * shown),
                    (float) (1.2 * rigScale * shown + 0.001)), 2);
        }

        Location grip = maceHeld && maceGrip != null ? maceGrip : idleMaceGrip(entity);
        Vector dir = maceHeld ? maceDir : idleMaceDir();
        if (dir.lengthSquared() < 1.0E-4) {
            dir = new Vector(0, -1, 0);
        }
        dir = dir.clone().normalize();
        float ms = (float) (rigScale * (maceShown ? 1.0 : 0.0) + 0.001);
        Vector3f axis = new Vector3f((float) dir.getX(), (float) dir.getY(), (float) dir.getZ());
        place(maceShaft, grip, rod(axis, -0.4f * ms, 2.0f * ms, 0.16f * ms), 2);
        Location head = grip.clone().add(dir.clone().multiply(1.75 * ms));
        Quaternionf along = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), axis);
        place(maceHead, head, centered(along, 0.6f * ms), 2);
        place(maceStar, head, centered(new Quaternionf().rotateY(spin * 2.0f).rotateX(0.6f), 0.36f * ms), 2);

        if (armor != null) {
            Location body = feet.clone();
            body.setYaw(bodyYaw);
            armor.tick(body, h, rigScale, bodyPitch, maceShown ? grip : null, raise);
            raise *= 0.88;
        }
    }

    /** The war-plate: dressed at once, or hidden until the arrival puts it on group by group. */
    private void spawnArmor(LivingEntity entity, boolean dressed) {
        if (armor == null) {
            armor = new HollowArmor(instance.getKeys(), instance.getInstanceId());
        }
        armor.spawn(corePos(entity), dressed);
        applyRigMaterials(visualForm);
    }

    private Location idleMaceGrip(LivingEntity entity) {
        Vector f = fwd();
        return entity.getLocation().clone().add(right(f).multiply(1.05)).add(f.clone().multiply(0.15))
                .add(0, entity.getHeight() * 0.42 + Math.sin(clock * 0.1) * 0.08, 0);
    }

    private Vector idleMaceDir() {
        return fwd().multiply(0.25).add(new Vector(Math.sin(clock * 0.05) * 0.08, -1, 0)).normalize();
    }

    private Location corePos(LivingEntity entity) {
        if (coreOverride != null) {
            return coreOverride.clone();
        }
        return entity.getLocation().clone().add(0, entity.getHeight() * 0.6, 0);
    }

    private void clearRig() {
        if (armor != null) {
            armor.remove();
        }
        discardRig(coreA);
        discardRig(coreB);
        discardRig(shell);
        discardRig(maceShaft);
        discardRig(maceHead);
        discardRig(maceStar);
        coreA = null;
        coreB = null;
        shell = null;
        maceShaft = null;
        maceHead = null;
        maceStar = null;
        for (Display ray : crown) {
            discardRig(ray);
        }
        crown.clear();
    }

    private void refreshSilhouette(LivingEntity entity, Form form) {
        if (silhouette == form) {
            return;
        }
        silhouette = form;
        visualForm = form;
        dress(entity, form);
        applyRigMaterials(form);
    }

    /** The war-plate is the display rig ({@link HollowArmor}); the body itself wears nothing. */
    private void dress(LivingEntity entity, Form form) {
        EntityEquipment eq = entity.getEquipment();
        if (eq != null) {
            eq.setHelmet(null);
            eq.setChestplate(null);
            eq.setLeggings(null);
            eq.setBoots(null);
            eq.setItemInMainHand(null);
            eq.setItemInOffHand(null);
            eq.setItemInMainHandDropChance(0.0f);
            eq.setItemInOffHandDropChance(0.0f);
        }
    }

    private void keepHidden(LivingEntity entity, boolean force) {
        if (!force && clock % 100 != 0) {
            return;
        }
        if (force || !entity.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            entity.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false, false));
        }
    }

    private void restoreScale(LivingEntity entity) {
        if (foldBase > 0) {
            AttributeUtil.setBase(entity, AttributeUtil.scale(), foldBase);
        }
        rigScale = 1.0;
        folded = false;
    }

    private void ambient(LivingEntity entity, Form form) {
        World world = entity.getWorld();
        Location core = corePos(entity);
        switch (form) {
            case MAIN -> {
                if (clock % 5 == 0) {
                    de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.SMALL_FLAME, 1, Math.max(0.3, 0.3), null);
                }
                if (clock % 13 == 0) {
                    de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.ELECTRIC_SPARK, 2, Math.max(0.25, 0.25), null);
                }
            }
            case GIANT -> {
                if (clock % 3 == 0) {
                    de.aetherion.bossengine.fx.ShapeFx.puff(core.clone().subtract(0, 0.5, 0), Particle.DRIPPING_LAVA, 1, Math.max(0.4, 0.4), null);
                }
                if (clock % 40 == 0) {
                    world.playSound(core, Sound.BLOCK_BEACON_AMBIENT, 0.7f, 0.5f);
                }
                if (clock % 6 == 0) {
                    de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.FLAME, 1, Math.max(0.6, 0.6), null);
                }
            }
            case COLLAPSE -> {
                if (clock % 4 == 0) {
                    converge(world, core, 1.5, Particle.REVERSE_PORTAL, 2);
                }
                if (clock % 60 == 0) {
                    world.playSound(core, Sound.ENTITY_WARDEN_HEARTBEAT, 0.8f, 0.5f);
                }
            }
        }
        if (exposedTicks > 0 && clock % 4 == 0) {
            ring(world, entity.getLocation().clone().add(0, 0.1, 0), 1.3, OPENING, 1.0f);
            de.aetherion.bossengine.fx.ShapeFx.puff(core, Particle.DUST, 3, Math.max(0.4, 0.4), new Particle.DustOptions(OPENING, 1.0f));
        }
    }

    // ------------------------------------------------------------------ scorched floor (client-side only)

    private void crater(Location center, double radius, Material hot, Material rim, int life) {
    blows.landing(center, radius + 0.7, hot == Material.CRYING_OBSIDIAN ? VIOLET : EMBER);
    blows.shed(center.clone().add(0, 0.3, 0), radius, 6);
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        List<Player> viewers = viewers(center);
        int r = (int) Math.ceil(radius);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius) {
                    continue;
                }
                if (d > radius * 0.6 && random.nextInt(3) == 0) {
                    continue;
                }
                Material m = d <= radius * 0.5 ? hot : rim;
                paintSurface(center.clone().add(dx, 0, dz), m, life + random.nextInt(20), viewers);
            }
        }
    }

    /** Starfall crater: molten heart, crying-obsidian cracks radiating out, and it cools from the rim inward. */
    private void starCrater(double radius) {
        World world = center.getWorld();
        List<Player> viewers = viewers(center);
        int r = (int) Math.ceil(radius);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double[] rays = new double[7];
        for (int i = 0; i < rays.length; i++) {
            rays[i] = i * Math.PI * 2 / rays.length + random.nextDouble(-0.25, 0.25);
        }
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius) {
                    continue;
                }
                double a = Math.atan2(dz, dx);
                boolean crack = false;
                for (double ray : rays) {
                    if (Math.abs(wrap(a - ray)) * Math.max(1.0, d) < 0.7) {
                        crack = true;
                        break;
                    }
                }
                Material m;
                if (d < 2.0) {
                    m = Material.MAGMA_BLOCK;
                } else if (crack) {
                    m = d < radius * 0.6 ? Material.CRYING_OBSIDIAN : Material.MAGMA_BLOCK;
                } else {
                    int roll = random.nextInt(100);
                    if (roll < 55) {
                        m = Material.BLACKSTONE;
                    } else if (roll < 75) {
                        m = Material.BASALT;
                    } else {
                        continue;
                    }
                }
                int life = 110 + (int) ((1.0 - d / radius) * 70);
                paintSurface(center.clone().add(dx, 0, dz), m, life, viewers);
            }
        }
        if (world != null) {
            world.playSound(center, Sound.BLOCK_DEEPSLATE_BREAK, 1.4f, 0.5f);
        }
    }

    private void paintSurface(Location at, Material material, int life, List<Player> viewers) {
        World world = at.getWorld();
        if (world == null) {
            return;
        }
        Double floor = floorAt(world, at.getX(), at.getZ(), at.getY() + 0.5);
        if (floor == null) {
            return;
        }
        int bx = at.getBlockX();
        int bz = at.getBlockZ();
        int by = (int) Math.ceil(floor - 1.0E-3) - 1;
        Block block = world.getBlockAt(bx, by, bz);
        if (!block.getType().isOccluding() || block.getType() == Material.BEDROCK) {
            return;
        }
        long key = (((long) bx & 0x3FFFFFFL) << 38) | (((long) bz & 0x3FFFFFFL) << 12) | ((long) by & 0xFFFL);
        Scorch scorch = scorches.get(key);
        if (scorch == null) {
            scorch = new Scorch(block.getLocation(), clock + life);
            scorches.put(key, scorch);
        } else {
            scorch.revertAt = Math.max(scorch.revertAt, clock + life);
        }
        BlockData data = material.createBlockData();
        for (Player player : viewers) {
            player.sendBlockChange(scorch.loc, data);
        }
    }

    private void tickScorches() {
        if (scorches.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<Long, Scorch>> it = scorches.entrySet().iterator();
        List<Player> viewers = null;
        while (it.hasNext()) {
            Scorch scorch = it.next().getValue();
            if (scorch.revertAt > clock) {
                continue;
            }
            if (viewers == null) {
                viewers = viewers(scorch.loc);
            }
            BlockData real = scorch.loc.getBlock().getBlockData();
            for (Player player : viewers) {
                player.sendBlockChange(scorch.loc, real);
            }
            it.remove();
        }
    }

    private void revertAllScorch() {
        for (Scorch scorch : scorches.values()) {
            World world = scorch.loc.getWorld();
            if (world == null) {
                continue;
            }
            BlockData real = scorch.loc.getBlock().getBlockData();
            for (Player player : world.getPlayers()) {
                if (player.getLocation().distanceSquared(scorch.loc) <= 128 * 128) {
                    player.sendBlockChange(scorch.loc, real);
                }
            }
        }
        scorches.clear();
    }

    private List<Player> viewers(Location at) {
        List<Player> out = new ArrayList<>();
        if (at == null || at.getWorld() == null) {
            return out;
        }
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= 96 * 96) {
                out.add(player);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ tells & fx

    private void drawLane(Location from, Vector dir, double length, double halfWidth, double fill, int tick, int remaining, Color color) {
        World world = from.getWorld();
        Vector unit = dir.clone().setY(0);
        if (world == null || unit.lengthSquared() < 0.01) {
            return;
        }
        unit.normalize();
        boolean hot = remaining <= 8;
        if (!hot && tick % 2 != 0) {
            return;
        }
        Vector side = new Vector(-unit.getZ(), 0, unit.getX());
        Location base = from.clone().add(0, 0.12, 0);
        if (de.aetherion.core.api.Vfx.active()) {
            // the lane as light: two edge lines, a cap, a solar spine filling toward the end
            String key = instance.getInstanceId() + "|lane|" + Math.round(from.getX()) + "," + Math.round(from.getZ()) + "|"
                    + Math.round(unit.getX() * 10) + "," + Math.round(unit.getZ() * 10);
            Color edgeColor = hot && remaining % 2 == 0 ? HOT : color;
            Vector off = side.clone().multiply(halfWidth);
            Location end = base.clone().add(unit.clone().multiply(length));
            de.aetherion.core.api.Vfx.line(key + "L", base.clone().add(off), end.clone().add(off), edgeColor, hot ? 0.24 : 0.16);
            de.aetherion.core.api.Vfx.line(key + "R", base.clone().subtract(off), end.clone().subtract(off), edgeColor, hot ? 0.24 : 0.16);
            de.aetherion.core.api.Vfx.line(key + "C", end.clone().subtract(off), end.clone().add(off), edgeColor, hot ? 0.24 : 0.16);
            double reach = Math.max(0.0, Math.min(1.0, fill)) * length;
            if (reach > 0.3) {
                de.aetherion.core.api.Vfx.line(key + "S", base, base.clone().add(unit.clone().multiply(reach)), SOLAR, 0.34);
            }
            return;
        }
        Particle.DustOptions edge = new Particle.DustOptions(hot && remaining % 2 == 0 ? HOT : color, hot ? 1.25f : 1.0f);
        Particle.DustOptions spine = new Particle.DustOptions(SOLAR, 0.8f);
        for (double d = 0.0; d <= length; d += 0.7) {
            Location on = base.clone().add(unit.clone().multiply(d));
            de.aetherion.bossengine.fx.ShapeFx.puff(on.clone().add(side.clone().multiply(halfWidth)), Particle.DUST, 1, Math.max(0, 0), edge);
            de.aetherion.bossengine.fx.ShapeFx.puff(on.clone().subtract(side.clone().multiply(halfWidth)), Particle.DUST, 1, Math.max(0, 0), edge);
        }
        Location cap = base.clone().add(unit.clone().multiply(length));
        for (double s = -halfWidth; s <= halfWidth + 1.0E-4; s += 0.4) {
            de.aetherion.bossengine.fx.ShapeFx.puff(cap.clone().add(side.clone().multiply(s)), Particle.DUST, 1, Math.max(0, 0), edge);
        }
        double reach = Math.max(0.0, Math.min(1.0, fill)) * length;
        for (double d = 0.0; d <= reach; d += 0.5) {
            de.aetherion.bossengine.fx.ShapeFx.puff(base.clone().add(unit.clone().multiply(d)), Particle.DUST, 1, Math.max(0, 0), spine);
        }
    }

    private void coneTell(Location feet, Vector f, double radius, double halfDeg, double fill, Color color) {
        World world = feet.getWorld();
        Location base = feet.clone().add(0, 0.12, 0);
        Particle.DustOptions edge = new Particle.DustOptions(color, 1.1f);
        double half = Math.toRadians(halfDeg);
        for (int s = -1; s <= 1 && !de.aetherion.bossengine.instance.rite.Fx.ready(); s += 2) {
            Vector ray = rotateY(f, half * s);
            for (double d = 0.8; d <= radius; d += 0.6) {
                de.aetherion.bossengine.fx.ShapeFx.puff(base.clone().add(ray.clone().multiply(d)), Particle.DUST, 1, Math.max(0, 0), edge);
            }
        }
        if (!de.aetherion.bossengine.instance.rite.Fx.ready()) {
            arcDust(world, base, f, radius, half, edge, 0.5);
        }
        arcDust(world, base, f, Math.max(0.8, radius * fill), half, new Particle.DustOptions(SOLAR, 0.8f), 0.6);
    }

    private void arcTell(Location feet, Vector f, double radius, double halfDeg, Color color) {
        World world = feet.getWorld();
        Location base = feet.clone().add(0, 0.12, 0);
        Particle.DustOptions edge = new Particle.DustOptions(color, 1.0f);
        double half = Math.toRadians(halfDeg);
        if (de.aetherion.bossengine.instance.rite.Fx.ready()) {
            return;     // the kit's ribbons draw this arc (Beats.cone at the call)
        }
        arcDust(world, base, f, radius, half, edge, 0.5);
        for (int s = -1; s <= 1; s += 2) {
            Vector ray = rotateY(f, half * s);
            for (double d = 1.0; d <= radius; d += 0.7) {
                de.aetherion.bossengine.fx.ShapeFx.puff(base.clone().add(ray.clone().multiply(d)), Particle.DUST, 1, Math.max(0, 0), edge);
            }
        }
    }

    private static void arcDust(World world, Location base, Vector f, double radius, double half, Particle.DustOptions dust, double spacing) {
        double step = spacing / Math.max(0.5, radius);
        for (double a = -half; a <= half + 1.0E-4; a += step) {
            Vector ray = rotateY(f, a);
            de.aetherion.bossengine.fx.ShapeFx.puff(base.clone().add(ray.multiply(radius)), Particle.DUST, 1, Math.max(0, 0), dust);
        }
    }

    private void sweepArc(Location chest, Vector f, double radius, Color color) {
        World world = chest.getWorld();
        if (de.aetherion.core.api.Vfx.active()) {
            // the sweep reads as one burning crescent in front of him, renewed while it is held
            if (org.bukkit.Bukkit.getCurrentTick() % 4 == 0) {
                de.aetherion.core.api.Vfx.slash(chest.clone().add(f.clone().normalize().multiply(radius * 0.55)), color, radius * 1.7, 0f);
            }
            return;
        }
        Particle.DustOptions edge = new Particle.DustOptions(color, 1.2f);
        Particle.DustOptions core = new Particle.DustOptions(HOT, 0.6f);
        for (int deg = 80; deg >= -80; deg -= 10) {
            Vector ray = rotateY(f, Math.toRadians(deg));
            Location point = chest.clone().add(ray.clone().multiply(radius));
            de.aetherion.bossengine.fx.ShapeFx.puff(point, Particle.DUST, 1, Math.max(0, 0), edge);
            de.aetherion.bossengine.fx.ShapeFx.puff(chest.clone().add(ray.multiply(radius - 0.25)), Particle.DUST, 1, Math.max(0, 0), core);
            if (deg % 30 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(point, Particle.SWEEP_ATTACK, 1, Math.max(0, 0), null);
                de.aetherion.bossengine.fx.ShapeFx.puff(point, Particle.FLAME, 1, Math.max(0.05, 0.05), null);
            }
        }
    }

    private void fuse(Location at, int remaining) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        if (remaining == 12 || remaining == 8 || remaining == 5 || remaining == 3 || remaining == 1) {
            at.getWorld().playSound(at, Sound.BLOCK_NOTE_BLOCK_HAT, 0.85f, remaining <= 3 ? 1.9f : 1.4f);
        }
    }

    private static void ring(World world, Location center, double radius, Color color, float size) {
        if (de.aetherion.bossengine.fx.ShapeFx.ring(center, color, radius)) {
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        int points = Math.max(10, (int) Math.ceil(Math.PI * 2 * radius / 0.5));
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            de.aetherion.bossengine.fx.ShapeFx.puff(center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), Particle.DUST, 1, Math.max(0, 0), dust);
        }
    }

    private static void ringForce(World world, Location center, double radius, Color color, float size) {
        if (de.aetherion.bossengine.fx.ShapeFx.ring(center, color, radius)) {
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        int points = Math.max(10, (int) Math.ceil(Math.PI * 2 * radius / 0.4));
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            de.aetherion.bossengine.fx.ShapeFx.puff(center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), Particle.DUST, 1, Math.max(0, 0), dust);
        }
    }

    private static void ringArc(Location center, double radius, double angle0, double from, double to,
                                Particle.DustOptions dust, double y) {
        if (to > from && de.aetherion.bossengine.fx.ShapeFx.ring(center.clone().add(0, y, 0), dust.getColor(), radius)) {
            return;
        }
        World world = center.getWorld();
        if (world == null || to <= from) {
            return;
        }
        int points = Math.max(8, (int) Math.ceil(Math.PI * 2 * radius / 0.55));
        int first = (int) Math.floor(points * Math.max(0.0, from));
        int last = (int) Math.ceil(points * Math.min(1.0, to));
        for (int i = first; i < last; i++) {
            double a = angle0 + Math.PI * 2 * i / points;
            de.aetherion.bossengine.fx.ShapeFx.puff(center.clone().add(Math.cos(a) * radius, y, Math.sin(a) * radius), Particle.DUST, 1, Math.max(0, 0), dust);
        }
    }

    private static void line(World world, Location a, Location b, Color color, float size, double step) {
        if (de.aetherion.core.api.Vfx.line("hs|" + Math.round(a.getX() * 2) + "," + Math.round(a.getY() * 2) + "," + Math.round(a.getZ() * 2) + "|" + Math.round(b.getX() * 2) + "," + Math.round(b.getY() * 2) + "," + Math.round(b.getZ() * 2) + "|" + color.asRGB(), a, b, color, Math.max(0.12, size * 0.14))) {
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        double len = a.distance(b);
        if (len < 0.05) {
            return;
        }
        for (double d = 0.0; d <= len; d += step) {
            de.aetherion.bossengine.fx.ShapeFx.puff(lerp(a, b, d / len), Particle.DUST, 1, Math.max(0, 0), dust);
        }
    }

    private static void lineForce(World world, Location a, Location b, Color color, float size, double step) {
        if (de.aetherion.core.api.Vfx.line("hs|" + Math.round(a.getX() * 2) + "," + Math.round(a.getY() * 2) + "," + Math.round(a.getZ() * 2) + "|" + Math.round(b.getX() * 2) + "," + Math.round(b.getY() * 2) + "," + Math.round(b.getZ() * 2) + "|" + color.asRGB(), a, b, color, Math.max(0.12, size * 0.14))) {
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        double len = a.distance(b);
        if (len < 0.05) {
            return;
        }
        for (double d = 0.0; d <= len; d += step) {
            de.aetherion.bossengine.fx.ShapeFx.puff(lerp(a, b, d / len), Particle.DUST, 1, Math.max(0, 0), dust);
        }
    }

    /** White-hot core with a colored sheath: the look of anything moving at star speed. */
    private static void streak(World world, Location a, Location b, Color color, boolean force) {
        if (a != null && b != null && a.getWorld() == b.getWorld() && de.aetherion.core.api.Vfx.line("hs|" + Math.round(a.getX() * 2) + "," + Math.round(a.getY() * 2) + "," + Math.round(a.getZ() * 2) + "|" + Math.round(b.getX() * 2) + "," + Math.round(b.getY() * 2) + "," + Math.round(b.getZ() * 2) + "|" + color.asRGB(), a, b, color, 0.42)) {
            de.aetherion.core.api.Vfx.line("hs|" + Math.round(a.getX() * 2) + "," + Math.round(a.getY() * 2) + "," + Math.round(a.getZ() * 2) + "|" + Math.round(b.getX() * 2) + "," + Math.round(b.getY() * 2) + "," + Math.round(b.getZ() * 2) + "|" + color.asRGB() + ":core", a, b, HOT, 0.16);
            return;
        }
        if (a == null || b == null || a.getWorld() != b.getWorld()) {
            return;
        }
        Particle.DustOptions core = new Particle.DustOptions(HOT, 0.8f);
        Particle.DustOptions sheath = new Particle.DustOptions(color, 1.4f);
        double len = a.distance(b);
        int index = 0;
        for (double d = 0.0; d <= len; d += 0.3, index++) {
            Location p = lerp(a, b, len < 0.01 ? 0 : d / len);
            de.aetherion.bossengine.fx.ShapeFx.puff(p, Particle.DUST, 1, Math.max(0, 0), core);
            if (index % 2 == 0) {
                de.aetherion.bossengine.fx.ShapeFx.puff(p, Particle.DUST, 1, Math.max(0.08, 0.08), sheath);
            }
        }
    }

    private static void burst(World world, Location at, Particle particle, int count, double speed) {
        for (int i = 0; i < count; i++) {
            Vector dir = randomUnit();
            de.aetherion.bossengine.fx.ShapeFx.puff(at, particle, 0, Math.max(dir.getX(), dir.getZ()), null);
        }
    }

    private static void converge(World world, Location at, double radius, Particle particle, int count) {
        if (de.aetherion.core.api.Vfx.active()) {
            if (java.util.concurrent.ThreadLocalRandom.current().nextInt(5) == 0) {
                de.aetherion.core.api.Vfx.orb(at, null, de.aetherion.bossengine.fx.ShapeFx.tint(particle), Math.max(0.6, radius * 0.45), 8);
            }
            return;
        }
        for (int i = 0; i < count; i++) {
            Vector dir = randomUnit();
            Location from = at.clone().add(dir.clone().multiply(radius));
            de.aetherion.bossengine.fx.ShapeFx.puff(from, particle, 0, Math.max(-dir.getX(), -dir.getZ()), null);
        }
    }

    private static void floorBurst(World world, Location at, int count, double spread) {
        if (de.aetherion.core.api.Vfx.chips(at.clone().add(0, 0.3, 0), floorData(at), Math.max(3, Math.min(10, count / 4)), Math.max(0.8, spread * 1.4))) {
            return;
        }
        BlockData data = floorData(at);
        de.aetherion.bossengine.fx.ShapeFx.puff(at.clone().add(0, 0.3, 0), Particle.BLOCK, count, Math.max(spread, spread), data);
    }

    private static BlockData floorData(Location at) {
        Block below = at.clone().subtract(0, 0.5, 0).getBlock();
        Material type = below.getType();
        return type.isSolid() ? below.getBlockData() : Material.BLACKSTONE.createBlockData();
    }

    private void startWhoosh(Location at, float volume, float pitch) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        for (Player player : viewers(at)) {
            player.playSound(at, Sound.ITEM_ELYTRA_FLYING, volume, pitch);
            whooshHeard.add(player.getUniqueId());
        }
    }

    private void stopWhoosh() {
        for (UUID id : whooshHeard) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.stopSound(Sound.ITEM_ELYTRA_FLYING);
            }
        }
        whooshHeard.clear();
    }

    // ------------------------------------------------------------------ displays

    /**
     * One piece of the fight as its own model ({@link BossBlocks}, set {@code sun}). {@code glow} used to be the
     * game's outline; nothing here carries one any more (it shows through the floor), every piece is fully lit.
     */
    private Display spawnBlock(Location at, String piece, BlockData data, Color glow, int teleportTicks) {
        Display display = BossBlocks.spawn(at.getWorld(), flat(at), SET, piece, data, spawned -> {
            spawned.setBrightness(new Display.Brightness(15, 15));
            spawned.setTeleportDuration(teleportTicks);
            spawned.setInterpolationDuration(2);
            spawned.setTransformation(centered(new Quaternionf(), 0.001f));
            spawned.setBillboard(Display.Billboard.FIXED);
            spawned.setViewRange(2.0f);
            spawned.setShadowRadius(0.0f);
            spawned.setPersistent(false);
            spawned.setGravity(false);
            instance.getKeys().tagBeamFx(spawned, instance.getInstanceId());
        });
        if (piece != null) {
            pieces.put(display.getUniqueId(), piece);
        }
        fx.add(display);
        return display;
    }

    private Display spawnRigBlock(Location at, String piece, BlockData data) {
        Display display = BossBlocks.spawn(at.getWorld(), flat(at), SET, piece, data, spawned -> {
            spawned.setBrightness(new Display.Brightness(15, 15));
            spawned.setTeleportDuration(2);
            spawned.setInterpolationDuration(2);
            spawned.setTransformation(centered(new Quaternionf(), 0.001f));
            spawned.setBillboard(Display.Billboard.FIXED);
            spawned.setViewRange(2.0f);
            spawned.setShadowRadius(0.0f);
            spawned.setPersistent(false);
            spawned.setGravity(false);
            instance.getKeys().tagBeamFx(spawned, instance.getInstanceId());
        });
        pieces.put(display.getUniqueId(), piece);
        return display;
    }

    private static void place(Display display, Location at, Transformation transformation, int ticks) {
        if (display == null || !display.isValid() || at == null) {
            return;
        }
        display.teleport(flat(at));
        ease(display, transformation, ticks);
    }

    private static void ease(Display display, Transformation transformation, int ticks) {
        if (display == null || !display.isValid()) {
            return;
        }
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(transformation);
    }

    private void discard(Display display) {
        if (display == null) {
            return;
        }
        if (display.isValid()) {
            display.remove();
        }
        fx.remove(display);
    }

    private static void discardRig(Display display) {
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    private void clearCombatFx() {
    blows.clear();
        LivingEntity entity = instance.getEntity();
        cancelMove(entity);
        for (Display display : fx) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        fx.clear();
        pieces.clear();
        meteors.clear();
        arcs.clear();
        lances.clear();
        waves.clear();
        afterglows.clear();
        shards.clear();
        windupLances.clear();
        flareBeams.clear();
        well = null;
        hitGate.clear();
        coreBoost = 0.0;
        coreOverride = null;
        deathNovaShells.clear();
        deathNovaRings.clear();
        deathNovaRays.clear();
        deathNovaRayReach.clear();
        deathNovaEjecta.clear();
        deathNovaBeams[0] = null;
        deathNovaBeams[1] = null;
        deathNovaSeed = null;
        deathNovaFocus = null;
    }

    private static Transformation centered(Quaternionf rotation, float size) {
        Vector3f offset = rotation.transform(new Vector3f(-size / 2f, -size / 2f, -size / 2f));
        return new Transformation(offset, new Quaternionf(rotation), new Vector3f(size, size, size), new Quaternionf());
    }

    /** A block stretched along {@code dir}, starting {@code start} blocks from the anchor. */
    private static Transformation rod(Vector3f dir, float start, float length, float width) {
        Vector3f axis = new Vector3f(dir);
        if (axis.lengthSquared() < 1.0E-6f) {
            axis.set(0, 1, 0);
        }
        axis.normalize();
        Quaternionf rotation = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), axis);
        Vector3f offset = rotation.transform(new Vector3f(-width / 2f, start, -width / 2f));
        return new Transformation(offset, rotation, new Vector3f(width, length, width), new Quaternionf());
    }

    // ------------------------------------------------------------------ helpers

    private boolean beat(int t, int at) {
        if (t < at || at < beatFloor) {
            return false;
        }
        return beats.add(cinematic.name() + at);
    }

    private static int scaled(int tick, int duration, int base) {
        return (int) Math.round(tick * (double) base / Math.max(1, duration));
    }

    private boolean gate(String kind, Player player, int ticks) {
        String key = kind + player.getUniqueId();
        Long next = hitGate.get(key);
        if (next != null && next > clock) {
            return false;
        }
        hitGate.put(key, clock + ticks);
        return true;
    }

    private List<Player> fighters() {
        List<Player> out = new ArrayList<>();
        if (center == null || center.getWorld() == null) {
            return out;
        }
        double r = arenaRadius + 16.0;
        double r2 = r * r;
        for (Player player : center.getWorld().getPlayers()) {
            if (!vulnerable(player)) {
                continue;
            }
            Location at = player.getLocation();
            if (Math.abs(at.getY() - floorY) > 26.0 || horizontalSq(at, center) > r2) {
                continue;
            }
            out.add(player);
        }
        return out;
    }

    private static Player nearest(Location from, List<Player> players) {
        Player best = null;
        double bestDist = Double.MAX_VALUE;
        for (Player player : players) {
            double d = horizontalSq(player.getLocation(), from);
            if (d < bestDist) {
                bestDist = d;
                best = player;
            }
        }
        return best;
    }

    private static Player farthest(Location from, List<Player> players, double cap) {
        Player best = null;
        double bestDist = -1;
        double cap2 = cap * cap;
        for (Player player : players) {
            double d = horizontalSq(player.getLocation(), from);
            if (d <= cap2 && d > bestDist) {
                bestDist = d;
                best = player;
            }
        }
        return best;
    }

    private static boolean vulnerable(Player player) {
        return player != null
                && player.isValid()
                && !player.isDead()
                && player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR;
    }

    private void shout(String message) {
        Location origin = center != null ? center : instance.getSpawnLocation();
        if (origin == null || origin.getWorld() == null) {
            return;
        }
        for (Player player : origin.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(origin) < 72 * 72) {
                de.aetherion.bossengine.util.BossSay.said(player, message);
            }
        }
    }

    private void titleNear(String main, String sub) {
        Location origin = center != null ? center : instance.getSpawnLocation();
        if (origin == null || origin.getWorld() == null) {
            return;
        }
        Title.Times times = titleTimes();
        for (Player player : origin.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(origin) <= 56 * 56) {
                // German clients read the German line (BossTitlesDe).
                HudStage.title(player, de.aetherion.bossengine.util.BossTitlesDe.title(player, main, sub, times));
            }
        }
    }

    private void actionBar(String message) {
        if (center == null || center.getWorld() == null) {
            return;
        }
        double r = arenaRadius + 18.0;
        for (Player player : center.getWorld().getPlayers()) {
            if (horizontalSq(player.getLocation(), center) <= r * r) {
                ActionBarLane.show(player, de.aetherion.bossengine.util.BossBarsDe.component(player, message));
            }
        }
    }

    private static Title.Times titleTimes() {
        return Title.Times.times(Duration.ofMillis(120), Duration.ofMillis(1100), Duration.ofMillis(300));
    }

    private static String meter(int left, int total, String color) {
        int cells = 10;
        int lit = (int) Math.ceil(cells * Math.max(0, left) / (double) Math.max(1, total));
        StringBuilder out = new StringBuilder(color);
        for (int i = 0; i < cells; i++) {
            if (i == lit) {
                out.append("&8");
            }
            out.append('■');
        }
        return out.toString();
    }

    private void teleportBody(LivingEntity entity, Location to) {
        instance.runInternalTeleport(() -> {
            if (entity.isValid()) {
                entity.teleport(to);
            }
        });
    }

    private Vector fwd() {
        double rad = Math.toRadians(bodyYaw);
        return new Vector(-Math.sin(rad), 0, Math.cos(rad));
    }

    private static Vector right(Vector f) {
        return new Vector(-f.getZ(), 0, f.getX());
    }

    private static Vector flatDir(Location from, Location to, Vector fallback) {
        Vector dir = to.toVector().subtract(from.toVector()).setY(0);
        if (dir.lengthSquared() < 0.01) {
            return fallback.clone().setY(0).normalize();
        }
        return dir.normalize();
    }

    private static Vector steer(Vector current, Vector wanted, double rate) {
        Vector out = current.clone().multiply(1.0 - rate).add(wanted.clone().multiply(rate));
        if (out.lengthSquared() < 1.0E-4) {
            return wanted.clone();
        }
        return out.normalize();
    }

    private static Vector blend(Vector a, Vector b, double t) {
        Vector out = a.clone().multiply(1.0 - t).add(b.clone().multiply(t));
        if (out.lengthSquared() < 1.0E-4) {
            return b.clone().normalize();
        }
        return out.normalize();
    }

    private static Vector rotateY(Vector v, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vector(v.getX() * cos - v.getZ() * sin, v.getY(), v.getX() * sin + v.getZ() * cos);
    }

    private static Vector randomUnit() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double z = random.nextDouble(-1.0, 1.0);
        double a = random.nextDouble(Math.PI * 2);
        double r = Math.sqrt(1.0 - z * z);
        return new Vector(r * Math.cos(a), z, r * Math.sin(a));
    }

    private static boolean inCone(Location origin, Vector dir, Location point, double radius, double halfDeg) {
        Vector to = point.toVector().subtract(origin.toVector()).setY(0);
        double len = to.length();
        if (len > radius) {
            return false;
        }
        if (len < 0.8) {
            return true;
        }
        return to.multiply(1.0 / len).dot(dir) >= Math.cos(Math.toRadians(halfDeg));
    }

    private static boolean angleWithin(double angle, double from, double to, double pad) {
        double d = wrap(angle - from);
        double sweep = to - from;
        if (sweep >= 0) {
            return d >= -pad && d <= sweep + pad;
        }
        return d <= pad && d >= sweep - pad;
    }

    private static double wrap(double radians) {
        double r = radians % (Math.PI * 2);
        if (r > Math.PI) {
            r -= Math.PI * 2;
        } else if (r <= -Math.PI) {
            r += Math.PI * 2;
        }
        return r;
    }

    private static float wrapDeg(float deg) {
        float d = deg % 360.0f;
        if (d > 180.0f) {
            d -= 360.0f;
        } else if (d <= -180.0f) {
            d += 360.0f;
        }
        return d;
    }

    private static float yawOf(Vector dir) {
        return (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
    }

    private static double segmentDistance(Location p, Location a, Location b) {
        Vector ab = b.toVector().subtract(a.toVector());
        Vector ap = p.toVector().subtract(a.toVector());
        double len2 = ab.lengthSquared();
        double t = len2 < 1.0E-6 ? 0.0 : Math.max(0.0, Math.min(1.0, ap.dot(ab) / len2));
        return a.toVector().add(ab.multiply(t)).distance(p.toVector());
    }

    private void clampToArena(Location loc, double margin) {
        if (center == null) {
            return;
        }
        double dx = loc.getX() - center.getX();
        double dz = loc.getZ() - center.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        double max = Math.max(1.0, arenaRadius - margin);
        if (d > max && d > 0.01) {
            loc.setX(center.getX() + dx / d * max);
            loc.setZ(center.getZ() + dz / d * max);
        }
    }

    /**
     * A spot aimed at a player (stars, lava, the well, the fold). The arena ring is measured short (a quarter of the
     * ways out end there, the rest of the floor goes on), so a ring clamped to it landed in front of a player who
     * stood back with a gun instead of on him (Robb 2026-12-17: "geht mit seinen Attacken nicht ganz auf
     * Spieler"). It may now lie anywhere a fighter can stand, as long as there is floor under it.
     */
    private void clampToReach(Location loc, double margin) {
        if (center == null) {
            return;
        }
        double dx = loc.getX() - center.getX();
        double dz = loc.getZ() - center.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        double reach = Math.max(1.0, arenaRadius + 16.0 - margin);
        if (d > reach && d > 0.01) {
            loc.setX(center.getX() + dx / d * reach);
            loc.setZ(center.getZ() + dz / d * reach);
            d = reach;
        }
        if (d > arenaRadius - margin && floorAt(loc.getWorld(), loc.getX(), loc.getZ(), loc.getY() + 0.5) == null) {
            clampToArena(loc, margin);
        }
    }

    /** The body's own steps: inside the ring, and once past it (a fold onto a far player) never farther out. */
    private void clampBody(Location next, double margin, Location from) {
        if (center == null) {
            return;
        }
        double dx = from.getX() - center.getX();
        double dz = from.getZ() - center.getZ();
        double max = Math.max(Math.max(1.0, arenaRadius - margin), Math.sqrt(dx * dx + dz * dz));
        double nx = next.getX() - center.getX();
        double nz = next.getZ() - center.getZ();
        double d = Math.sqrt(nx * nx + nz * nz);
        if (d > max && d > 0.01) {
            next.setX(center.getX() + nx / d * max);
            next.setZ(center.getZ() + nz / d * max);
        }
    }

    private Location ground(Location loc) {
        Location at = loc.clone();
        Double floor = floorAt(at.getWorld(), at.getX(), at.getZ(), at.getY() + 0.5);
        at.setY(floor == null ? floorY : floor);
        at.setPitch(0);
        return at;
    }

    /** Standing surface near {@code nearY}, or null over lava, void, or when the column is walled. */
    private static Double floorAt(World world, double x, double z, double nearY) {
        if (world == null) {
            return null;
        }
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int start = (int) Math.floor(nearY) + 2;
        int min = Math.max(world.getMinHeight() + 1, start - 6);
        for (int y = start; y >= min; y--) {
            Block feet = world.getBlockAt(bx, y, bz);
            if (feet.isLiquid()) {
                continue;
            }
            Block below = world.getBlockAt(bx, y - 1, bz);
            if (!below.getType().isSolid() || below.isLiquid()) {
                continue;
            }
            if (!feet.isPassable() || !world.getBlockAt(bx, y + 1, bz).isPassable()) {
                continue;
            }
            double top = below.getBoundingBox().getMaxY();
            return top > y - 1 && top <= y ? top : (double) y;
        }
        return null;
    }

    private static Location flat(Location at) {
        Location out = at.clone();
        out.setYaw(0.0f);
        out.setPitch(0.0f);
        return out;
    }

    private static Location lerp(Location a, Location b, double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        return a.clone().add((b.getX() - a.getX()) * t, (b.getY() - a.getY()) * t, (b.getZ() - a.getZ()) * t);
    }

    private static double horizontal(Location a, Location b) {
        return Math.sqrt(horizontalSq(a, b));
    }

    private static double horizontalSq(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private static double approach(double from, double to, double step) {
        if (Math.abs(to - from) <= step) {
            return to;
        }
        return from + Math.signum(to - from) * step;
    }

    private static double easeInOut(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double easeOut(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        return 1.0 - (1.0 - t) * (1.0 - t);
    }

    private static double easeOutQuart(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        double inv = 1.0 - t;
        return 1.0 - inv * inv * inv * inv;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static ItemStack copy(ItemStack stack) {
        return stack == null ? null : stack.clone();
    }

    // ------------------------------------------------------------------ hazard records

    private static final class Meteor {
        private final int delay;
        private final int fall;
        private final boolean dark;
        private final boolean scatter;
        private final int index;
        private final double radius = 2.8;
        /** The last ticks before impact in which the ring no longer follows its player. */
        private int commit = 18;
        /** How much of its player's walk the ring leads (0 = where he stands). */
        private double share = 0.35;
        private UUID target;
        private Vector lift = new Vector(0, 24.0, 0);
        private boolean locked;
        private int age;
        private Location ground;
        private Location sky;
        private Location prev;
        private Display rock;
        private Display crust;

        private Meteor(int delay, int fall, boolean dark, boolean scatter, int index) {
            this.delay = delay;
            this.fall = fall;
            this.dark = dark;
            this.scatter = scatter;
            this.index = index;
        }
    }

    private static final class Arc {
        private final int delay;
        private final int index;
        private final int tell = 26;
        private final int flight = 20;
        private final double radius = 2.3;
        private UUID target;
        private boolean locked;
        private int age;
        private Location from;
        private Location to;
        private double apex;
        private Display blob;

        private Arc(int delay, int index) {
            this.delay = delay;
            this.index = index;
        }
    }

    private static final class Lance {
        private final Location origin;
        private final Vector dir;
        private final double length;
        private final double speed;
        private final Display rod;
        private final double power;
        private final Color color;
        private final Set<UUID> struck = new HashSet<>();
        private int delay;
        private double traveled;

        private Lance(Location origin, Vector dir, double length, double speed, int delay, Display rod, double power, Color color) {
            this.origin = origin;
            this.dir = dir;
            this.length = length;
            this.speed = speed;
            this.delay = delay;
            this.rod = rod;
            this.power = power;
            this.color = color;
        }
    }

    private static final class Shockwave {
        private final Location center;
        private final double speed;
        private final double maxRadius;
        private final Color color;
        private final double power;
        private final Set<UUID> struck = new HashSet<>();
        private double radius;
        private int delay;

        private Shockwave(Location center, double radius, double speed, double maxRadius, Color color, double power, int delay) {
            this.center = center;
            this.radius = radius;
            this.speed = speed;
            this.maxRadius = maxRadius;
            this.color = color;
            this.power = power;
            this.delay = delay;
        }
    }

    private static final class Well {
        private final Location center;
        private final List<Display> disk = new ArrayList<>();
        private Display core;
        private int age;
        private float spin;

        private Well(Location center) {
            this.center = center;
        }
    }

    private static final class Afterglow {
        private static final int SMOKE = 0;
        private static final int SCORCH = 1;
        private static final int CRACK = 2;
        private static final int VOID_PULL = 3;
        private static final int VOID_MOTE = 4;

        private final int kind;
        private final Location at;
        private final Location to;
        private int life;

        private Afterglow(int kind, Location at, Location to, int life) {
            this.kind = kind;
            this.at = at;
            this.to = to;
            this.life = life;
        }
    }

    private static final class Shard {
        private final Display display;
        private final Location pos;
        private final Vector vel;
        private int life;

        private Shard(Display display, Location pos, Vector vel, int life) {
            this.display = display;
            this.pos = pos;
            this.vel = vel;
            this.life = life;
        }
    }

    private static final class Ejecta {
        private final Display display;
        private final Location pos;
        private final Vector vel;
        private final Color color;
        private final float size;
        private int life;

        private Ejecta(Display display, Location pos, Vector vel, Color color, float size, int life) {
            this.display = display;
            this.pos = pos;
            this.vel = vel;
            this.color = color;
            this.size = size;
            this.life = life;
        }
    }

    private static final class Husk {
        private final ArmorStand stand;
        private final Location pos;
        private final Vector vel;
        private final int slot;
        private final double drop;
        private int age;
        private boolean landed;

        private Husk(ArmorStand stand, Location pos, Vector vel, int slot, double drop) {
            this.stand = stand;
            this.pos = pos;
            this.vel = vel;
            this.slot = slot;
            this.drop = drop;
        }
    }

    private static final class Scorch {
        private final Location loc;
        private long revertAt;

        private Scorch(Location loc, long revertAt) {
            this.loc = loc;
            this.revertAt = revertAt;
        }
    }
}
