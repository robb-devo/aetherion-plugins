package de.aetherion.bossengine.instance.deep;

import de.aetherion.bossengine.body.BossBodies;
import de.aetherion.bossengine.body.BossBody;
import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.combat.BossTells;
import de.aetherion.bossengine.combat.Fury;
import de.aetherion.bossengine.combat.Openings;
import de.aetherion.bossengine.combat.Parries;
import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.bossengine.instance.BossScript;
import de.aetherion.bossengine.instance.rite.Beats;
import de.aetherion.bossengine.instance.rite.Fx;
import de.aetherion.bossengine.model.BossPhase;
import de.aetherion.bossengine.util.BossSay;
import de.aetherion.bossengine.util.TextUtil;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.HudStage;
import de.aetherion.core.api.Vfx;

import net.kyori.adventure.title.Title;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Ashen Sovereign, boss of the Throne of Ashes (Floor 3 of the Deep, the Deep's last): the king of the court that
 * burned. He sat on at the island's root while his court knelt round him and the fire took them all, and the ash kept
 * his shape. Under the ash an ember still burns.
 *
 * <p><b>Arrival.</b> The court of ash kneels in its ranks along the hall, the figure on the throne sits with its head
 * bowed. When one of the party comes up the hall, it lifts its head, pushes itself up on the throne's arms and stands;
 * the throne falls to cinders behind it; it comes down the dais with the greatsword of state in its fist.
 *
 * <p><b>The court (100 to 66 %).</b> Greatsword Arcs: a forehand round his front and a backhand back (yellow "!" each,
 * parry both, roll through or step out of reach). Decree: he raises his hand and names everyone; a seal hangs over
 * each of them and their circle follows them for a while, then stays, then a pillar of embers comes down in it.
 * Ember Lances: lines of fire run across the throne's platform from its edges (drawn first). Cinder Rain: shadows grow
 * on the floor, then burning cinders fall into them out of the dark. Ash Ring: he drives the sword into the floor and
 * a ring of fire closes on him from far out; it has a gap: stand in it as it passes (or roll through).
 *
 * <p><b>The broken court (66 to 33 %).</b> He drives the sword into the platform and the outer ring of the hall breaks
 * away into the void: 97 across becomes 65 (the warning runs four seconds). The Decree names the platform's four
 * places too; two Ash Rings follow each other.
 *
 * <p><b>The ember (from 33 %).</b> The inner ring breaks away: what stands is the throne's platform and the two
 * causeways. Then the ash bursts off him and he burns down to his ember core: no sword any more, faster, Ember Claws
 * in place of the arcs, more of everything else. Whoever falls into the void is set back on the nearest whole floor
 * with a blow that costs a share of the health bar ({@link BossHits#fixed}), never out of the fight.
 *
 * <p><b>The end.</b> He goes down on one knee and bows his head until the crown falls; it rolls to the feet of the one
 * nearest. The ember goes out and the ash settles into the shape of a man kneeling. The vault's gate opens.
 *
 * <p>The arena's blocks belong to the run: the throne's fall and the rings' break are acts asked of it
 * ({@link DeepArena#act}). Spawned outside a run he fights without the throne and the rings, and his lances run from
 * his feet through the players.
 */
public final class SovereignScript implements BossScript {

    public static final String ID = "dungeon_sovereign";
    static final String BODY = "mob_f3_sovereign";
    static final String SHOTS = "mob_f3_cinder";
    private static final String NAME = "&6&lThe Ashen Sovereign";
    /** The name on his card and notes for German clients (AetherionDungeons floors.yml {@code german}). */
    private static final String NAME_DE = "&6&lDer Aschene Herrscher";

    /* ---- the hall (f3_small.f3_throne): half sides of the squares about the platform's middle, in blocks ---- */
    private static final double PLATFORM_HALF = 20.5;
    /** The inner ring lies between the platform and this, the outer ring between this and the walls. */
    private static final double RING2_HALF = 32.5;
    private static final double RING1_HALF = 45.5;
    /** The causeways cross both rings north and south of the platform; they stand to the end. */
    private static final double CAUSEWAY_HALF = 2.5;

    /* ---- numbers of the fight, per stage {the court, the broken court, the ember}; strengths are BossHits powers ---- */
    private static final int[] BREATH = {36, 30, 22};

    private static final int[] ARC_COOLDOWN = {110, 90, 0};
    private static final int[] ARC_WINDUP = {24, 20, 20};
    /** Where in the clip "arcs" the windup ends and each swing runs (sovereign_moves.py, ARC_*). */
    private static final double ARC_FROM = 0.5;
    private static final double ARC_ONE = 0.62;
    private static final double ARC_BACK = 0.72;
    private static final double ARC_TWO = 0.84;
    private static final int ARC_REST = 12;
    private static final double ARC_REACH = 7.5;
    private static final double ARC_RADIUS = 7.4;
    private static final double ARC_HALF = 125.0;
    private static final double ARC_POWER = 40;

    private static final int[] CLAW_COOLDOWN = {0, 0, 64};
    private static final int CLAW_WINDUP = 14;
    private static final int CLAW_STRIKE = 10;
    private static final double CLAW_REACH = 5.5;
    private static final double CLAW_RADIUS = 6.0;
    private static final double CLAW_HALF = 75.0;
    private static final double CLAW_POWER = 34;

    private static final int[] DECREE_COOLDOWN = {260, 220, 180};
    private static final int[] DECREE_TELL = {44, 40, 34};
    /** Share of the tell the circle follows the one it names; then it stays where it is. */
    private static final double DECREE_FOLLOW = 0.55;
    private static final boolean[] DECREE_PLACES = {false, true, true};
    private static final int[] DECREE_EXTRA = {0, 0, 1};
    private static final double DECREE_RADIUS = 2.4;
    private static final double DECREE_POWER = 36;

    private static final int[] LANCE_COOLDOWN = {300, 240, 200};
    private static final int[] LANCE_TELL = {40, 36, 30};
    private static final int[] LANCES = {3, 4, 6};
    private static final int LANCE_BURN = 8;
    private static final double LANCE_LENGTH = 40.0;
    private static final double LANCE_FREE = 20.0;
    private static final double LANCE_HALF = 1.3;
    private static final double LANCE_POWER = 38;

    private static final int[] RAIN_COOLDOWN = {340, 280, 220};
    private static final int RAIN_TELL = 36;
    private static final int RAIN_FALL = 8;
    private static final int RAIN_END = RAIN_TELL + 16;
    private static final int[] RAIN_PER_FIGHTER = {2, 3, 4};
    private static final int[] RAIN_LOOSE = {3, 4, 6};
    private static final int RAIN_MOST = 18;
    private static final double RAIN_RADIUS = 1.9;
    private static final double RAIN_HEIGHT = 15.0;
    private static final double RAIN_POWER = 40;

    private static final int[] ASH_COOLDOWN = {360, 300, 240};
    private static final int[] ASH_WINDUP = {30, 28, 22};
    private static final int[] ASH_TICKS = {46, 42, 34};
    private static final int[] ASH_RINGS = {1, 2, 2};
    /** A second ring starts this many ticks after the one before. */
    private static final int ASH_STAGGER = 20;
    private static final double ASH_FROM = 17.0;
    /** It closes to his feet: nobody stands nearer than that to him, so hugging him is no way out. */
    private static final double ASH_TO = 1.0;
    private static final double[] ASH_GAP = {28.0, 25.0, 22.0};
    private static final double ASH_BAND = 0.9;
    private static final double ASH_POWER = 34;

    /* ---- the rings break (66 %, 33 %) and the ember (33 %) ---- */
    private static final int RING_CLIP = 56;
    private static final int RING_IMPACT = 28;
    private static final int RING_WARN = 80;
    private static final int RING_FALL = 64;
    private static final int KINDLE_TICKS = 80;
    private static final int KINDLE_BURST = 12;
    private static final double KINDLE_RADIUS = 6.0;
    private static final double KINDLE_POWER = 30;

    /* ---- the arrival ---- */
    private static final int ARRIVE_WAIT = 600;
    private static final double ARRIVE_NEAR = 22.0;
    private static final int ARRIVE_RISE = 70;
    private static final int ARRIVE_THRONE = 54;
    private static final int ARRIVE_WALK = 64;
    private static final int ARRIVE_STAND = 36;
    /** How far he goes down a tier of the dais in a tick. */
    private static final double ARRIVE_STEP = 0.25;

    /* ---- the end ---- */
    private static final int DEATH_KNEEL = 6;
    private static final int DEATH_CLIP = 120;
    private static final int CROWN_LOOSE = 86;
    private static final int CROWN_DROP = 8;
    private static final int CROWN_ROLL = 36;
    /** The crown's rim, 9.2 body px of 2.2/32 blocks: how high its axis lies when it is on its side. */
    private static final double CROWN_RADIUS = 0.64;
    /** How far before his knee it lands, and the most it rolls (more would turn it past half a turn a step). */
    private static final double CROWN_AHEAD = 2.2;
    private static final double CROWN_FARTHEST = 12.0;
    /** How far his head is bowed when it goes (the "crownfall" clip two thirds through: chest, neck and lean). */
    private static final double CROWN_BOW = 70.0;
    private static final int DEATH_ASH = 150;
    private static final int DEATH_GATE = 170;
    private static final int DEATH_TICKS = 230;
    /** The crown is shown at the body's scale (0.5 x his size 2.2), the remains as drawn for them. */
    private static final float CROWN_SCALE = 1.1f;
    private static final float REMAINS_SCALE = 1.9f;
    /** The remains' foot is 22 px under its model's middle (BODIES_F3.md). */
    private static final double REMAINS_FOOT = 22.0 / 16.0 * REMAINS_SCALE;

    /** What a fall into the void costs: this share of the health bar, whatever is worn. */
    private static final double FALL_SHARE = 0.12;
    private static final int SET_BACK_REACH = 30;

    private static final Color EMBER = Color.fromRGB(0xFF7A1E);
    private static final Color GOLD = Color.fromRGB(0xFFC860);
    private static final Color HOT = Color.fromRGB(0xFFF0C0);
    private static final Color CRIMSON = Color.fromRGB(0xB3261E);
    private static final Color ASH = Color.fromRGB(0x8C847A);
    private static final Beats.Look LOOK = new Beats.Look(EMBER, HOT, CRIMSON,
            Fx.Bit.EMBER, Fx.Bit.SPARK, Fx.Mark.VERDICT, null, 1f, null, 1f, null, 1f, null, 1f);
    private static final Quaternionf HALF_TURN = new Quaternionf().rotateY((float) Math.PI);

    /* ---- sounds: stand-ins from the pack until the Sovereign's own are recorded (docs/dungeons/SOUNDS.md) ---- */
    private static final String S_STEP = "boss.troll.stomp";
    private static final String S_ROAR = "boss.troll.arrive";
    private static final String S_RISE = "exile.sun.rite";
    private static final String S_THRONE = "helios.seismic_boom";
    private static final String S_TELL = "boss.telegraph";
    private static final String S_ARC = "boss.warden.swords";
    private static final String S_DECREE = "weapon.judgment_toll";
    private static final String S_PILLAR = "weapon.judgment_verdict";
    private static final String S_LANCE_DRAW = "helios.lance_charge";
    private static final String S_LANCE = "weapon.judgment_beam";
    private static final String S_SUMMON = "boss.skull.inferno";
    private static final String S_CINDER = "exile.sun.slam";
    private static final String S_PLANT = "exile.unbroken.hammer";
    private static final String S_ASH_RING = "exile.sun.nova";
    private static final String S_RUMBLE = "mine.cave_rumble";
    private static final String S_RING = "helios.seismic_boom";
    private static final String S_TURN = "boss.phase_turn";
    private static final String S_SHED = "exile.saint.shatter";
    private static final String S_KINDLE = "helios.supernova";
    private static final String S_CLAW = "combat.heavy";
    private static final String S_FALL = "exile.shade_hit";
    private static final String S_DEATH = "exile.sun.death";
    private static final String S_CROWN = "exile.aetherion.bell";
    private static final String S_ASH = "exile.vial_form";

    private enum Move { NONE, ARCS, CLAWS, DECREE, LANCES, RAIN, ASH }

    private final BossInstance instance;
    private final Beats beats = new Beats(LOOK);
    private final Set<UUID> struck = new HashSet<>();
    private final Set<String> cued = new HashSet<>();

    private DeepArena arena;
    private BossBody body;
    private boolean bound;
    private double floorY;
    private Location mid;
    private int clock;

    private int arriveTick = -1;
    private int riseFrom = -1;
    private Location arriveFrom;
    private Location arriveTo;
    private double walkY;

    /** 1 the outer ring, 2 the inner: the ring breaking now (0: none). */
    private int breaking;
    private int ringTick = -1;
    private boolean outerGone;
    private boolean innerGone;
    private int kindleTick = -1;
    private boolean kindled;
    private int deathTick = -1;
    private Location deathAt;

    private Move move = Move.NONE;
    private int moveTick;
    /** The stage the move was chosen in: its numbers hold to its end. */
    private int moveStage;
    private int moveLength;
    private int breath = 60;
    private int arcCd = 30;
    private int clawCd = 20;
    private int decreeCd = 120;
    private int lanceCd = 200;
    private int rainCd = 260;
    private int ashCd = 300;
    private boolean reeling;

    private Vector facing = new Vector(0, 0, 1);
    private BossTells.Tell tell;
    private final List<Location> spots = new ArrayList<>();
    private final List<UUID> named = new ArrayList<>();
    private final List<ItemDisplay> cinders = new ArrayList<>();
    private final List<Location> laneFrom = new ArrayList<>();
    private final List<Vector> laneDir = new ArrayList<>();
    private final List<Double> laneLength = new ArrayList<>();
    private Location ashAt;
    private final List<Double> ashGaps = new ArrayList<>();
    private final List<Set<UUID>> ashStruck = new ArrayList<>();

    private ItemDisplay crown;
    private ItemDisplay remains;
    private int crownTick = -1;
    private Location crownFrom;
    private Vector crownWay;
    private float crownYaw;
    private double crownRoll;

    public SovereignScript(BossInstance instance) {
        this.instance = instance;
    }

    /* ================================================================== the engine's hooks */

    @Override
    public void onBind() {
        LivingEntity entity = instance.getEntity();
        if (entity == null) {
            return;
        }
        boolean fresh = !bound;
        bound = true;
        arena = DeepArena.of(entity.getWorld());
        Location stand = arena.mark("boss");
        boolean arriving = fresh && stand != null && arena.mark("boss_from") != null;
        dropBody();
        body = BossBody.dress(instance.getPlugin(), entity, BODY);
        if (kindled) {
            showEmber(false);
        }
        if (!fresh) {
            if (arriveTick >= 0 && riseFrom < 0) {
                pose("enthroned", ARRIVE_WAIT + 200);
            }
            return;
        }
        floorY = stand != null ? stand.getY() : entity.getLocation().getY();
        mid = arena.mark("platform");
        List<Player> fighters = arena.fighters();
        int party = arena.partySize(fighters.isEmpty() ? null : fighters.get(0));
        instance.applyCustomScale(party, 1.0 + DeepArena.PARTY_HEALTH * (party - 1),
                1.0 + DeepArena.PARTY_DAMAGE * (party - 1));
        if (arriving) {
            beginArrival(entity, stand);
        } else {
            roar(entity, 30);
            card();
        }
    }

    @Override
    public boolean tick() {
        clock++;
        beats.tick();
        tickBody();
        tickCrown();
        if (deathTick >= 0) {
            return tickDeath();
        }
        LivingEntity entity = instance.getEntity();
        if (entity == null || !entity.isValid() || arena == null) {
            return false;
        }
        if (clock % 4 == 0) {
            catchFallen(entity);
        }
        if (arriveTick >= 0) {
            tickArrival(entity);
            return false;
        }
        if (ringTick < 0 && kindleTick < 0) {
            if (!outerGone && stage() >= 1) {
                beginRingBreak(entity, 1);
            } else if (outerGone && !innerGone && stage() >= 2) {
                beginRingBreak(entity, 2);
            }
        }
        if (ringTick >= 0) {
            tickRingBreak(entity);
            return false;
        }
        if (kindleTick >= 0) {
            tickKindle(entity);
            return false;
        }
        cool();
        if (instance.guard().broken()) {
            if (move != Move.NONE) {
                endMove(entity);
            }
            if (!reeling) {
                reeling = true;
                pose("stagger", 20);
            }
            return false;
        }
        if (reeling) {
            reeling = false;
            pose(null, 0);
        }
        if (move != Move.NONE) {
            moveTick++;
            switch (move) {
                case ARCS -> tickArcs(entity);
                case CLAWS -> tickClaws(entity);
                case DECREE -> tickDecree(entity);
                case LANCES -> tickLances(entity);
                case RAIN -> tickRain(entity);
                case ASH -> tickAsh(entity);
                default -> endMove(entity);
            }
            return false;
        }
        if (entity instanceof Mob mob && !mob.hasAI()) {
            mob.setAI(true);
        }
        if (breath > 0) {
            breath--;
            return false;
        }
        choose(entity);
        return false;
    }

    @Override
    public boolean beginDeath() {
        if (deathTick >= 0) {
            return true;
        }
        LivingEntity entity = instance.getEntity();
        clearFight();
        deathTick = 0;
        arriveTick = -1;
        ringTick = -1;
        kindleTick = -1;
        breaking = 0;
        deathAt = entity != null ? entity.getLocation().clone() : instance.getSpawnLocation().clone();
        if (entity != null && entity.isValid()) {
            hold(entity);
            entity.setInvulnerable(true);
        }
        Vfx.own(deathAt, S_DEATH, 2.5f, 0.7f);
        pose(null, 0);
        pose("stagger", DEATH_KNEEL + 2);
        return true;
    }

    @Override
    public boolean isDying() {
        return deathTick >= 0;
    }

    @Override
    public boolean blocksDamage() {
        return arriveTick >= 0 || ringTick >= 0 || kindleTick >= 0;
    }

    @Override
    public boolean isArriving() {
        return arriveTick >= 0;
    }

    @Override
    public void abort() {
        clearFight();
        arriveTick = -1;
        ringTick = -1;
        kindleTick = -1;
        deathTick = -1;
        breaking = 0;
        dropBody();
        dropLeft();
    }

    /* ================================================================== arrival: the figure on the throne */

    private void beginArrival(LivingEntity entity, Location stand) {
        arriveTick = 0;
        riseFrom = -1;
        arriveTo = stand;
        arriveFrom = arena.mark("boss_from");
        arriveFrom.setYaw(stand.getYaw());
        hold(entity);
        entity.setInvulnerable(true);
        instance.runInternalTeleport(() -> entity.teleport(arriveFrom));
        pose("enthroned", ARRIVE_WAIT + 200);
    }

    private void tickArrival(LivingEntity entity) {
        int t = arriveTick++;
        if (riseFrom < 0) {
            // he sits until somebody comes up the hall (or at the latest after half a minute)
            boolean near = false;
            for (Player player : arena.fighters()) {
                near |= flat(player.getLocation(), arriveFrom) <= ARRIVE_NEAR;
            }
            if (t % 20 == 0) {
                Fx.rise(arriveFrom.clone().add(0, 4.0, 0), Fx.Bit.EMBER, EMBER, 3, 1.2, 0.3, 40);
            }
            if (near || t >= ARRIVE_WAIT) {
                riseFrom = t;
                pose("arise", ARRIVE_RISE);
                Vfx.own(arriveFrom, S_RISE, 2.0f, 0.6f);
                cue("throne", "&6The figure on the throne lifts its head",
                        "&6Die Gestalt auf dem Thron hebt den Kopf");
            }
            return;
        }
        int r = t - riseFrom;
        if (r == ARRIVE_THRONE) {
            // as he straightens, the throne behind him falls to cinders
            Location throne = arena.mark("throne");
            Location at = throne != null ? throne : arriveFrom;
            arena.act("throne_fall", 0);
            Vfx.own(at, S_THRONE, 2.5f, 0.7f);
            Fx.burst(at.clone().add(0, 1.6, 0), Fx.Bit.EMBER, EMBER, 30, 0.45, 0.6, 30);
            Fx.burst(at.clone().add(0, 1.2, 0), Fx.Bit.MOTE, ASH, 24, 0.35, 0.7, 40);
            Fx.rise(at.clone().add(0, 0.4, 0), Fx.Bit.EMBER, GOLD, 14, 1.6, 0.4, 50);
        }
        int walk = r - ARRIVE_RISE;
        if (walk == 0) {
            walkY = arriveFrom.getY();
        }
        if (walk >= 0 && walk < ARRIVE_WALK) {
            // down the dais to where he fights, a tier at a time
            double share = (walk + 1) / (double) ARRIVE_WALK;
            Location at = arriveFrom.clone().add(arriveTo.clone().subtract(arriveFrom).toVector().multiply(share));
            Location probe = at.clone();
            probe.setY(arriveFrom.getY() + 0.5);
            double ground = groundAt(probe).getY();
            walkY = ground < walkY ? Math.max(ground, walkY - ARRIVE_STEP) : Math.min(ground, walkY + ARRIVE_STEP);
            at.setY(walkY);
            at.setYaw(arriveTo.getYaw());
            instance.runInternalTeleport(() -> entity.teleport(at));
            if (walk % 16 == 0) {
                step(at);
            }
        }
        if (walk == ARRIVE_WALK) {
            roar(entity, 34);
            beats.arrival(floor(entity.getLocation()), 4.0);
            card();
        }
        if (walk >= ARRIVE_WALK + ARRIVE_STAND) {
            arriveTick = -1;
            entity.setInvulnerable(false);
            free(entity);
        }
    }

    private void card() {
        Title.Times times = Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2600), Duration.ofMillis(900));
        for (Player player : arena.fighters()) {
            String epithet = AetherServices.german(player) ? "Asche des letzten Hofes" : "Ash of the Last Court";
            HudStage.title(player, Title.title(TextUtil.component(name(player)), TextUtil.component("&7" + epithet), times));
        }
    }

    private static String name(Player player) {
        return AetherServices.german(player) ? NAME_DE : NAME;
    }

    /* ================================================================== choosing */

    /** 0 the court, 1 the broken court (from 66 %), 2 the ember (from 33 %). */
    private int stage() {
        BossPhase phase = instance.getCurrentPhase();
        if (phase == null) {
            return 0;
        }
        double at = phase.getHealthPercent();
        return at <= 33 ? 2 : at <= 66 ? 1 : 0;
    }

    private void cool() {
        arcCd = Math.max(0, arcCd - 1);
        clawCd = Math.max(0, clawCd - 1);
        decreeCd = Math.max(0, decreeCd - 1);
        lanceCd = Math.max(0, lanceCd - 1);
        rainCd = Math.max(0, rainCd - 1);
        ashCd = Math.max(0, ashCd - 1);
    }

    private void choose(LivingEntity entity) {
        List<Player> fighters = arena.fighters();
        if (fighters.isEmpty()) {
            return;
        }
        Location at = entity.getLocation();
        Player nearest = nearest(fighters, at);
        double gap = flat(nearest.getLocation(), at);
        int s = stage();
        List<Move> ready = new ArrayList<>();
        if (!kindled && arcCd == 0 && gap <= ARC_REACH) {
            ready.add(Move.ARCS);
        }
        if (kindled && clawCd == 0 && gap <= CLAW_REACH) {
            ready.add(Move.CLAWS);
        }
        if (decreeCd == 0) {
            ready.add(Move.DECREE);
        }
        if (lanceCd == 0) {
            ready.add(Move.LANCES);
        }
        if (rainCd == 0) {
            ready.add(Move.RAIN);
        }
        if (ashCd == 0 && gap <= ASH_FROM - 4.0) {
            ready.add(Move.ASH);
        }
        if (ready.isEmpty()) {
            return;
        }
        // a blow of his own hand first when somebody stands in reach of it
        Move next = ready.contains(Move.ARCS) && ThreadLocalRandom.current().nextDouble() < 0.5 ? Move.ARCS
                : ready.contains(Move.CLAWS) && ThreadLocalRandom.current().nextDouble() < 0.5 ? Move.CLAWS
                : ready.get(ThreadLocalRandom.current().nextInt(ready.size()));
        move = next;
        moveTick = 0;
        moveStage = s;
        struck.clear();
        hold(entity);
        switch (next) {
            case ARCS -> beginArcs(entity, nearest, s);
            case CLAWS -> beginClaws(entity, nearest);
            case DECREE -> beginDecree(entity, nearest, fighters, s);
            case LANCES -> beginLances(entity, fighters, s);
            case RAIN -> beginRain(entity, fighters, s);
            case ASH -> beginAsh(entity, nearest, s);
            default -> endMove(entity);
        }
    }

    private void endMove(LivingEntity entity) {
        move = Move.NONE;
        moveTick = 0;
        breath = BREATH[stage()];
        if (tell != null) {
            tell.remove();
            tell = null;
        }
        dropCinders();
        free(entity);
    }

    /* ================================================================== Greatsword Arcs */

    private void beginArcs(LivingEntity entity, Player target, int s) {
        arcCd = ARC_COOLDOWN[s];
        face(entity, target.getLocation());
        int windup = ARC_WINDUP[s];
        moveLength = (int) Math.round(windup / ARC_FROM);
        pose("arcs", moveLength);
        tell = instance.guard().parryTell(windup + 1);
        Vfx.own(entity.getLocation(), S_TELL, 1.6f, 0.8f);
        cue("arcs", "&6Greatsword Arcs &7· parry both, roll through, or step out of reach",
                "&6Großschwert-Bögen &7· pariere beide, roll durch oder geh aus der Reichweite");
    }

    private void tickArcs(LivingEntity entity) {
        int windup = ARC_WINDUP[moveStage];
        int one = (int) Math.round(moveLength * ARC_ONE);
        int back = (int) Math.round(moveLength * ARC_BACK);
        int two = (int) Math.round(moveLength * ARC_TWO);
        Location feet = entity.getLocation();
        if (moveTick < windup) {
            if (moveTick % 2 == 0) {
                beats.cone(floor(feet), facing, ARC_RADIUS, ARC_HALF, EMBER, windup - moveTick <= 8);
            }
            return;
        }
        if (moveTick == windup) {
            Vfx.own(feet, S_ARC, 2.2f, 0.7f);
            // the forehand: from his right, where the sword was cocked, round his front to his left
            beats.cut(floor(feet).add(0, 1.2, 0), facing, ARC_RADIUS, -ARC_HALF, ARC_HALF, one - windup, EMBER);
        }
        if (moveTick < one) {
            swing(entity, feet, -ARC_HALF, ARC_HALF, moveTick - windup, one - windup);
            return;
        }
        if (moveTick == one) {
            struck.clear();
            if (tell != null) {
                tell.remove();
            }
            tell = instance.guard().parryTell(back - one + 1);
        }
        if (moveTick < back) {
            beats.cone(floor(feet), facing, ARC_RADIUS, ARC_HALF, EMBER, true);
            return;
        }
        if (moveTick == back) {
            Vfx.own(feet, S_ARC, 2.2f, 0.9f);
            // the backhand: back round his front to his right
            beats.cut(floor(feet).add(0, 1.2, 0), facing, ARC_RADIUS, ARC_HALF, -ARC_HALF, two - back, EMBER);
        }
        if (moveTick < two) {
            swing(entity, feet, ARC_HALF, -ARC_HALF, moveTick - back, two - back);
            return;
        }
        if (moveTick == two) {
            Openings.open(entity, 26);
        }
        if (moveTick >= moveLength + ARC_REST) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /** One tick of a cut round him from {@code from} to {@code to} degrees (left positive) over {@code ticks}. */
    private void swing(LivingEntity entity, Location feet, double from, double to, int tick, int ticks) {
        int n = Math.max(1, ticks);
        double angle = from + (to - from) * (tick + 0.5) / n;
        double step = Math.abs(to - from) / n;
        double power = Fury.power(instance, instance.scaleDamage(ARC_POWER));
        for (Player player : arena.fighters()) {
            if (struck.contains(player.getUniqueId())) {
                continue;
            }
            Location l = player.getLocation();
            double gap = flat(l, feet);
            if (gap > ARC_RADIUS || gap < 0.2 || Math.abs(bearing(feet, l) - angle) > step * 0.75 + 6
                    || Math.abs(l.getY() - feet.getY()) > 4.0) {
                continue;
            }
            struck.add(player.getUniqueId());
            BossHits.hurt(player, entity, power);
            instance.guard().parriedBy(player);
            if (!Parries.avoided(player)) {
                beats.wound(player, 1.6);
                Vector side = new Vector(-facing.getZ(), 0, facing.getX());
                player.setVelocity(side.multiply(to > from ? -0.7 : 0.7).add(facing.clone().multiply(0.3)).setY(0.3));
            }
        }
    }

    /* ================================================================== Ember Claws (the ember) */

    private void beginClaws(LivingEntity entity, Player target) {
        clawCd = CLAW_COOLDOWN[2];
        face(entity, target.getLocation());
        pose("windup", CLAW_WINDUP);
        tell = instance.guard().parryTell(CLAW_WINDUP + 1);
        Vfx.own(entity.getLocation(), S_TELL, 1.6f, 1.0f);
        cue("claws", "&6Ember Claws &7· parry them or roll away", "&6Glutklauen &7· pariere oder roll weg");
    }

    private void tickClaws(LivingEntity entity) {
        Location feet = entity.getLocation();
        if (moveTick < CLAW_WINDUP) {
            if (moveTick % 2 == 0) {
                beats.cone(floor(feet), facing, CLAW_RADIUS, CLAW_HALF, EMBER, CLAW_WINDUP - moveTick <= 6);
            }
            return;
        }
        if (moveTick == CLAW_WINDUP) {
            pose("strike", CLAW_STRIKE);
            Vfx.own(feet, S_CLAW, 2.0f, 0.8f);
            beats.chop(floor(feet).add(0, 1.4, 0), facing, CLAW_RADIUS, 6);
            double power = Fury.power(instance, instance.scaleDamage(CLAW_POWER));
            for (Player player : arena.fighters()) {
                Location l = player.getLocation();
                double gap = flat(l, feet);
                if (gap > CLAW_RADIUS || Math.abs(bearing(feet, l)) > CLAW_HALF
                        || Math.abs(l.getY() - feet.getY()) > 4.0) {
                    continue;
                }
                BossHits.hurt(player, entity, power);
                instance.guard().parriedBy(player);
                if (!Parries.avoided(player)) {
                    beats.wound(player, 1.3);
                    shove(player, feet, 0.6, 0.3);
                }
            }
            Fx.fling(feet.clone().add(0, 2.0, 0), Fx.Bit.EMBER, EMBER, 10, facing, 0.5, 0.6, 0.02, 0.4, 16);
            Openings.open(entity, 20);
        }
        if (moveTick >= CLAW_WINDUP + CLAW_STRIKE + 8) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /* ================================================================== Decree */

    private void beginDecree(LivingEntity entity, Player nearest, List<Player> fighters, int s) {
        decreeCd = DECREE_COOLDOWN[s];
        spots.clear();
        named.clear();
        for (Player player : fighters) {
            named.add(player.getUniqueId());
            spots.add(groundAt(player.getLocation()));
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (Player player : fighters) {
            for (int i = 0; i < DECREE_EXTRA[s]; i++) {
                double a = rng.nextDouble(Math.PI * 2);
                double r = 3.0 + rng.nextDouble(2.5);
                spots.add(groundAt(player.getLocation().add(Math.cos(a) * r, 0, Math.sin(a) * r)));
            }
        }
        if (DECREE_PLACES[s]) {
            for (Location place : arena.marks("decree")) {
                spots.add(floor(place));
            }
        }
        face(entity, nearest.getLocation());
        int t = DECREE_TELL[s];
        pose("decree", (int) Math.round(t / 0.72));
        tell = instance.guard().rollTell(t + 1);
        Vfx.own(entity.getLocation(), S_DECREE, 2.2f, 0.7f);
        cue("decree", "&6Decree &7· he names you: out of your circle before it comes down",
                "&6Dekret &7· er nennt dich: raus aus deinem Kreis, bevor es niedergeht");
    }

    private void tickDecree(LivingEntity entity) {
        int t = DECREE_TELL[moveStage];
        if (moveTick < t) {
            boolean follow = moveTick < t * DECREE_FOLLOW;
            for (int i = 0; i < named.size(); i++) {
                Player player = org.bukkit.Bukkit.getPlayer(named.get(i));
                if (player == null || !player.isValid() || player.getWorld() != entity.getWorld()) {
                    continue;
                }
                if (follow) {
                    spots.set(i, groundAt(player.getLocation()));
                }
                if (moveTick % 6 == 0) {
                    Fx.stamp(player.getLocation().add(0, 2.8, 0), Fx.Mark.VERDICT, GOLD, 0.8, 8);
                }
            }
            if (moveTick % 2 == 0) {
                for (Location spot : spots) {
                    beats.ground(spot, DECREE_RADIUS, follow ? GOLD : EMBER, t - moveTick <= 8);
                }
            }
            return;
        }
        if (moveTick == t) {
            double power = Fury.power(instance, instance.scaleDamage(DECREE_POWER));
            int n = 0;
            for (Location spot : spots) {
                if (n++ % 2 == 0) {
                    Vfx.own(spot, S_PILLAR, 1.8f, 0.8f + ThreadLocalRandom.current().nextFloat() * 0.3f);
                }
                Location base = spot.clone().add(0, 0.1, 0);
                Fx.fountain(base, Fx.Bit.EMBER, EMBER, 22, 0.6, 0.5, 26);
                Fx.fountain(base, Fx.Bit.SPARK, HOT, 10, 0.75, 0.32, 18);
                Fx.shock(base, GOLD, 0.3, DECREE_RADIUS + 0.6, 12);
                Fx.crack(base, EMBER, DECREE_RADIUS, 50);
                for (Player player : arena.fighters()) {
                    Location l = player.getLocation();
                    if (flat(l, spot) > DECREE_RADIUS || Math.abs(l.getY() - spot.getY()) > 2.5
                            || !struck.add(player.getUniqueId())) {
                        continue;
                    }
                    BossHits.peril(player, entity, power);
                    if (!Parries.avoided(player)) {
                        beats.wound(player, 1.2);
                    }
                }
            }
        }
        if (moveTick >= t + 14) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /* ================================================================== Ember Lances */

    private void beginLances(LivingEntity entity, List<Player> fighters, int s) {
        lanceCd = LANCE_COOLDOWN[s];
        laneFrom.clear();
        laneDir.clear();
        laneLength.clear();
        List<Location> marks = new ArrayList<>(arena.marks("lance"));
        if (!marks.isEmpty()) {
            // across the throne's platform from its edges
            Collections.shuffle(marks);
            for (int i = 0; i < Math.min(LANCES[s], marks.size()); i++) {
                Location from = marks.get(i);
                double yaw = Math.toRadians(from.getYaw());
                laneFrom.add(floor(from));
                laneDir.add(new Vector(-Math.sin(yaw), 0, Math.cos(yaw)));
                laneLength.add(LANCE_LENGTH);
            }
        } else {
            // outside a run: from his feet through each of them
            Location feet = floor(entity.getLocation());
            for (int i = 0; i < Math.min(LANCES[s], fighters.size()); i++) {
                Vector way = fighters.get(i).getLocation().toVector().subtract(feet.toVector()).setY(0);
                if (way.lengthSquared() < 1.0E-4) {
                    continue;
                }
                laneFrom.add(feet.clone());
                laneDir.add(way.normalize());
                laneLength.add(LANCE_FREE);
            }
        }
        if (laneFrom.isEmpty()) {
            endMove(entity);
            return;
        }
        int t = LANCE_TELL[s];
        pose("summon", (int) Math.round(t / 0.88));
        tell = instance.guard().rollTell(t + 1);
        Vfx.own(entity.getLocation(), S_LANCE_DRAW, 2.2f, 0.8f);
        cue("lances", "&6Ember Lances &7· off the burning lines", "&6Glutlanzen &7· runter von den glühenden Linien");
    }

    private void tickLances(LivingEntity entity) {
        int t = LANCE_TELL[moveStage];
        if (moveTick < t) {
            if (moveTick % 2 == 0) {
                for (int i = 0; i < laneFrom.size(); i++) {
                    beats.lane(laneFrom.get(i), laneDir.get(i), laneLength.get(i), LANCE_HALF, EMBER, t - moveTick <= 8);
                }
            }
            return;
        }
        if (moveTick == t) {
            Vfx.own(entity.getLocation(), S_LANCE, 2.5f, 0.8f);
            for (int i = 0; i < laneFrom.size(); i++) {
                Location a = laneFrom.get(i).clone().add(0, 1.0, 0);
                Location b = a.clone().add(laneDir.get(i).clone().multiply(laneLength.get(i)));
                beats.lance(a, b, 1.1);
                for (double d = 2.0; d < laneLength.get(i); d += 4.0) {
                    Location on = laneFrom.get(i).clone().add(laneDir.get(i).clone().multiply(d)).add(0, 0.1, 0);
                    Fx.fountain(on, Fx.Bit.EMBER, EMBER, 3, 0.4, 0.4, 16);
                }
            }
        }
        if (moveTick >= t && moveTick < t + LANCE_BURN) {
            double power = Fury.power(instance, instance.scaleDamage(LANCE_POWER));
            for (int i = 0; i < laneFrom.size(); i++) {
                Location a = laneFrom.get(i);
                Location b = a.clone().add(laneDir.get(i).clone().multiply(laneLength.get(i)));
                for (Player player : arena.fighters()) {
                    Location l = player.getLocation();
                    if (struck.contains(player.getUniqueId()) || fromLine(l, a, b) > LANCE_HALF + 0.3
                            || Math.abs(l.getY() - a.getY()) > 2.5) {
                        continue;
                    }
                    struck.add(player.getUniqueId());
                    BossHits.peril(player, entity, power);
                    if (!Parries.avoided(player)) {
                        beats.wound(player, 1.2);
                    }
                }
            }
            return;
        }
        if (moveTick >= t + LANCE_BURN + 8) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /* ================================================================== Cinder Rain */

    private void beginRain(LivingEntity entity, List<Player> fighters, int s) {
        rainCd = RAIN_COOLDOWN[s];
        spots.clear();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int each = RAIN_PER_FIGHTER[s];
        for (Player player : fighters) {
            spots.add(groundAt(player.getLocation()));
            for (int i = 1; i < each && spots.size() < RAIN_MOST; i++) {
                double a = rng.nextDouble(Math.PI * 2);
                double r = 2.4 + rng.nextDouble(2.0);
                spots.add(groundAt(player.getLocation().add(Math.cos(a) * r, 0, Math.sin(a) * r)));
            }
        }
        Location at = entity.getLocation();
        for (int i = 0; i < RAIN_LOOSE[s] && spots.size() < RAIN_MOST; i++) {
            double a = rng.nextDouble(Math.PI * 2);
            double r = 3.0 + rng.nextDouble(8.0);
            spots.add(groundAt(at.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r)));
        }
        pose("summon", (int) Math.round(RAIN_TELL / 0.88));
        tell = instance.guard().rollTell(RAIN_TELL + 1);
        Vfx.own(at, S_SUMMON, 2.0f, 0.8f);
        cue("rain", "&6Cinder Rain &7· out of the shadows", "&6Ascheregen &7· raus aus den Schatten");
    }

    private void tickRain(LivingEntity entity) {
        if (moveTick < RAIN_TELL && moveTick % 2 == 0) {
            for (Location spot : spots) {
                beats.ground(spot, RAIN_RADIUS, CRIMSON, RAIN_TELL - moveTick <= 8);
            }
        }
        if (moveTick == RAIN_TELL - RAIN_FALL - 1) {
            ItemStack cinder = BossBodies.part(SHOTS, "shot");
            ItemStack item = cinder != null ? cinder : new ItemStack(Material.MAGMA_CREAM);
            float scale = cinder != null ? 1.0f : 0.8f;
            for (Location spot : spots) {
                Location high = spot.clone().add(0, RAIN_HEIGHT, 0);
                high.setYaw(ThreadLocalRandom.current().nextFloat() * 360f);
                high.setPitch(0f);
                cinders.add(high.getWorld().spawn(high, ItemDisplay.class, d -> {
                    d.setItemStack(item);
                    d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    d.setPersistent(false);
                    d.setShadowRadius(0f);
                    d.setViewRange(1.6f);
                    d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
                    d.setTransformation(new Transformation(new Vector3f(0f, 0f, 0f), new Quaternionf(),
                            new Vector3f(scale, scale, scale), new Quaternionf()));
                }));
            }
        }
        if (moveTick == RAIN_TELL - RAIN_FALL) {
            for (int i = 0; i < cinders.size() && i < spots.size(); i++) {
                ItemDisplay cinder = cinders.get(i);
                if (cinder.isValid()) {
                    Location down = spots.get(i).clone().add(0, 0.4, 0);
                    down.setYaw(cinder.getLocation().getYaw());
                    cinder.setTeleportDuration(RAIN_FALL);
                    cinder.teleport(down);
                }
            }
        }
        if (moveTick == RAIN_TELL) {
            double power = Fury.power(instance, instance.scaleDamage(RAIN_POWER));
            int n = 0;
            for (Location spot : spots) {
                if (n++ % 3 == 0) {
                    Vfx.own(spot, S_CINDER, 1.6f, 0.9f + ThreadLocalRandom.current().nextFloat() * 0.3f);
                }
                Fx.burst(spot.clone().add(0, 0.3, 0), Fx.Bit.EMBER, EMBER, 12, 0.32, 0.45, 22);
                Fx.crack(spot.clone().add(0, 0.06, 0), EMBER, RAIN_RADIUS, 40);
                for (Player player : arena.fighters()) {
                    if (flat(player.getLocation(), spot) > RAIN_RADIUS
                            || Math.abs(player.getLocation().getY() - spot.getY()) > 3.0
                            || !struck.add(player.getUniqueId())) {
                        continue;
                    }
                    BossHits.peril(player, entity, power);
                    if (!Parries.avoided(player)) {
                        beats.wound(player, 1.2);
                    }
                }
            }
        }
        if (moveTick == RAIN_TELL + 3) {
            dropCinders();
        }
        if (moveTick >= RAIN_END) {
            pose(null, 0);
            endMove(entity);
        }
    }

    private void dropCinders() {
        for (ItemDisplay cinder : cinders) {
            cinder.remove();
        }
        cinders.clear();
    }

    /* ================================================================== Ash Ring */

    private void beginAsh(LivingEntity entity, Player nearest, int s) {
        ashCd = ASH_COOLDOWN[s];
        face(entity, nearest.getLocation());
        ashAt = floor(entity.getLocation());
        ashGaps.clear();
        ashStruck.clear();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double gap = rng.nextDouble(360.0);
        for (int i = 0; i < ASH_RINGS[s]; i++) {
            ashGaps.add(gap);
            ashStruck.add(new HashSet<>());
            gap = (gap + 120.0 + rng.nextDouble(120.0)) % 360.0;
        }
        int windup = ASH_WINDUP[s];
        moveLength = windup + (ASH_RINGS[s] - 1) * ASH_STAGGER + ASH_TICKS[s];
        if (kindled) {
            pose("slam", windup + 8);
        } else {
            pose("plant", (int) Math.round(windup / 0.5));
        }
        tell = instance.guard().rollTell(windup + 1);
        Vfx.own(entity.getLocation(), S_TELL, 1.8f, 0.6f);
        cue("ash", "&6Ash Ring &7· the ring closes on him: stand in its gap",
                "&6Aschering &7· der Ring zieht sich um ihn zusammen: stell dich in seine Lücke");
    }

    private void tickAsh(LivingEntity entity) {
        int s = moveStage;
        int windup = ASH_WINDUP[s];
        if (moveTick < windup) {
            // where the first ring will start, and its gap, while he winds up
            if (moveTick % 4 == 0) {
                drawRing(ashAt, ASH_FROM, ashGaps.get(0), ASH_GAP[s], windup - moveTick <= 8 ? GOLD : CRIMSON);
            }
            return;
        }
        if (moveTick == windup) {
            Vfx.own(ashAt, S_PLANT, 2.4f, 0.7f);
            beats.landing(ashAt, 3.0, EMBER);
            Fx.crack(ashAt.clone().add(0, 0.06, 0), EMBER, 4.0, 60);
        }
        double power = Fury.power(instance, instance.scaleDamage(ASH_POWER));
        for (int i = 0; i < ashGaps.size(); i++) {
            int start = windup + i * ASH_STAGGER;
            int age = moveTick - start;
            if (age < 0 || age > ASH_TICKS[s]) {
                continue;
            }
            if (age == 0) {
                Vfx.own(ashAt, S_ASH_RING, 2.2f, 0.8f + i * 0.15f);
            }
            double r = ASH_FROM - (ASH_FROM - ASH_TO) * age / (double) ASH_TICKS[s];
            if (age % 3 == 0) {
                drawRing(ashAt, r, ashGaps.get(i), ASH_GAP[s], EMBER);
            }
            for (Player player : arena.fighters()) {
                Location l = player.getLocation();
                double d = flat(l, ashAt);
                if (Math.abs(d - r) > ASH_BAND || Math.abs(l.getY() - ashAt.getY()) > 2.5
                        || inGap(ashAt, l, ashGaps.get(i), ASH_GAP[s]) || !ashStruck.get(i).add(player.getUniqueId())) {
                    continue;
                }
                BossHits.peril(player, entity, power);
                if (!Parries.avoided(player)) {
                    beats.wound(player, 1.2);
                }
            }
        }
        if (moveTick >= moveLength + 10) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /** The ring of fire at radius {@code r} round {@code at}, its gap at {@code gapDeg} (world degrees) left open. */
    private void drawRing(Location at, double r, double gapDeg, double gapHalf, Color color) {
        int segments = Math.max(8, Math.min(20, (int) Math.round(r * 1.2)));
        double step = 360.0 / segments;
        Location base = at.clone().add(0, 0.15, 0);
        for (int k = 0; k < segments; k++) {
            double a0 = k * step;
            double a1 = a0 + step;
            if (angleGap((a0 + a1) / 2.0, gapDeg) <= gapHalf + step * 0.5) {
                continue;
            }
            Fx.trail(onCircle(base, r, a0), onCircle(base, r, a1), color, 0.55, 5);
        }
        for (double side : new double[] {-gapHalf, gapHalf}) {
            Fx.fountain(onCircle(base, r, gapDeg + side), Fx.Bit.SPARK, HOT, 2, 0.35, 0.3, 10);
        }
    }

    private static Location onCircle(Location centre, double r, double deg) {
        double a = Math.toRadians(deg);
        return centre.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
    }

    private static boolean inGap(Location centre, Location at, double gapDeg, double gapHalf) {
        double deg = Math.toDegrees(Math.atan2(at.getZ() - centre.getZ(), at.getX() - centre.getX()));
        return angleGap(deg, gapDeg) <= gapHalf;
    }

    private static double angleGap(double a, double b) {
        double d = ((a - b) % 360.0 + 540.0) % 360.0 - 180.0;
        return Math.abs(d);
    }

    /* ================================================================== the rings break (66 %, 33 %) */

    private void beginRingBreak(LivingEntity entity, int ring) {
        if (move != Move.NONE) {
            endMove(entity);
        }
        clearFight();
        hold(entity);
        breaking = ring;
        ringTick = 0;
        facing = ahead(entity.getLocation().getYaw());
        pose(null, 0);
        pose("plant", RING_CLIP);
        Vfx.own(entity.getLocation(), S_TURN, 2.5f, 0.7f);
    }

    private void tickRingBreak(LivingEntity entity) {
        int t = ringTick++;
        boolean outer = breaking == 1;
        if (t == RING_IMPACT) {
            Location at = floor(entity.getLocation()).add(facing.clone().multiply(2.4));
            Vfx.own(at, S_PLANT, 2.5f, 0.6f);
            beats.landing(at, 5.0, EMBER);
            Fx.crack(at.clone().add(0, 0.06, 0), EMBER, 7.0, 80);
            if (outer) {
                cue("ring1", "&6The outer ring breaks away &7· inward, or onto the causeways",
                        "&6Der äußere Ring bricht weg &7· nach innen oder auf die Stege");
            } else {
                cue("ring2", "&6The inner ring breaks away &7· onto the throne's platform or the causeways",
                        "&6Der innere Ring bricht weg &7· auf die Plattform des Throns oder die Stege");
            }
        }
        int warn = t - RING_IMPACT;
        if (warn >= 0 && warn < RING_WARN && mid != null && arena.real()) {
            double inner = outer ? RING2_HALF : PLATFORM_HALF;
            double outerHalf = outer ? RING1_HALF : RING2_HALF;
            if (warn % 4 == 0) {
                drawSquare(inner, RING_WARN - warn <= 20 ? HOT : EMBER);
            }
            if (warn % 10 == 0) {
                ThreadLocalRandom rng = ThreadLocalRandom.current();
                for (int i = 0; i < 3; i++) {
                    Location on = onBand(rng, inner, outerHalf);
                    Fx.crack(on.clone().add(0, 0.06, 0), EMBER, 2.4, 50);
                    Fx.rise(on.clone().add(0, 0.2, 0), Fx.Bit.EMBER, EMBER, 6, 1.4, 0.35, 34);
                    if (i == 0) {
                        Vfx.own(on, S_RUMBLE, 2.0f, 0.6f + warn * 0.004f);
                    }
                }
            }
        }
        if (warn == RING_WARN) {
            Location at = arena.act("ring", breaking);
            Vfx.own(at != null ? at : entity.getLocation(), S_RING, 2.8f, outer ? 0.6f : 0.75f);
            if (outer) {
                outerGone = true;
            } else {
                innerGone = true;
            }
        }
        if (warn >= RING_WARN + RING_FALL) {
            breaking = 0;
            ringTick = -1;
            setBack(entity);
            pose(null, 0);
            if (!outer) {
                beginKindle(entity);
                return;
            }
            roar(entity, 34);
            breath = 16;
            free(entity);
        }
    }

    /** The line a ring parts along, half side {@code half} about the platform's middle (the causeways go on). */
    private void drawSquare(double half, Color color) {
        double y = floorY + 0.15;
        double[] corners = {-half, half};
        double seg = 6.0;
        for (int side = 0; side < 4; side++) {
            for (double u = -half; u < half; u += seg) {
                double v = Math.min(half, u + seg);
                boolean ns = side < 2;
                double fixed = corners[side % 2];
                if (ns && Math.abs(u + seg / 2) < CAUSEWAY_HALF + seg / 2 && Math.abs(u) < seg) {
                    // the causeway crosses here: the line breaks either side of it
                    Location a1 = point(u, fixed, true, y);
                    Location b1 = point(-CAUSEWAY_HALF, fixed, true, y);
                    Location a2 = point(CAUSEWAY_HALF, fixed, true, y);
                    Location b2 = point(v, fixed, true, y);
                    if (u < -CAUSEWAY_HALF) {
                        Fx.trail(a1, b1, color, 0.5, 5);
                    }
                    if (v > CAUSEWAY_HALF) {
                        Fx.trail(a2, b2, color, 0.5, 5);
                    }
                    continue;
                }
                Fx.trail(point(u, fixed, ns, y), point(v, fixed, ns, y), color, 0.5, 5);
            }
        }
    }

    /** A point on the square about the platform's middle: {@code along} on a north or south side, else west/east. */
    private Location point(double along, double fixed, boolean northSouth, double y) {
        return northSouth ? new Location(mid.getWorld(), mid.getX() + along, y, mid.getZ() + fixed)
                : new Location(mid.getWorld(), mid.getX() + fixed, y, mid.getZ() + along);
    }

    /** A random spot on the band between two squares, not on a causeway. */
    private Location onBand(ThreadLocalRandom rng, double inner, double outer) {
        for (int tries = 0; tries < 12; tries++) {
            double x = rng.nextDouble(-outer, outer);
            double z = rng.nextDouble(-outer, outer);
            double d = Math.max(Math.abs(x), Math.abs(z));
            if (d > inner + 0.5 && d < outer - 0.5 && Math.abs(x) > CAUSEWAY_HALF) {
                return new Location(mid.getWorld(), mid.getX() + x, floorY, mid.getZ() + z);
            }
        }
        return new Location(mid.getWorld(), mid.getX() + inner + 2.0, floorY, mid.getZ());
    }

    /** True for a cell on the ring that is breaking now (it is going: nobody is set back onto it). */
    private boolean onBreakingRing(int x, int z) {
        if (breaking == 0 || mid == null) {
            return false;
        }
        double dx = x + 0.5 - mid.getX();
        double dz = z + 0.5 - mid.getZ();
        double d = Math.max(Math.abs(dx), Math.abs(dz));
        double inner = breaking == 1 ? RING2_HALF : PLATFORM_HALF;
        double outer = breaking == 1 ? RING1_HALF : RING2_HALF;
        return d > inner && d < outer && Math.abs(dx) > CAUSEWAY_HALF;
    }

    /* ================================================================== the ember (after the inner ring) */

    private void beginKindle(LivingEntity entity) {
        kindleTick = 0;
        hold(entity);
        pose("kindle", KINDLE_TICKS);
        Vfx.own(entity.getLocation(), S_TURN, 2.5f, 0.6f);
    }

    private void tickKindle(LivingEntity entity) {
        int t = kindleTick++;
        Location heart = entity.getLocation().add(0, 4.0, 0);
        if (t < KINDLE_BURST && t % 3 == 0) {
            beats.gather(heart, 3.0, 8, EMBER);
        }
        if (t == KINDLE_BURST) {
            kindled = true;
            Vfx.own(heart, S_KINDLE, 2.8f, 0.7f);
            Vfx.own(heart, S_SHED, 2.2f, 0.6f);
            showEmber(true);
            beats.turning(heart, 4.0, EMBER);
            Fx.burst(heart, Fx.Bit.MOTE, ASH, 40, 0.5, 0.8, 40);
            Fx.burst(heart, Fx.Bit.EMBER, EMBER, 36, 0.6, 0.6, 30);
            double power = Fury.power(instance, instance.scaleDamage(KINDLE_POWER));
            for (Player player : arena.fighters()) {
                if (flat(player.getLocation(), entity.getLocation()) > KINDLE_RADIUS) {
                    continue;
                }
                BossHits.peril(player, entity, power);
                shove(player, entity.getLocation(), 1.0, 0.4);
            }
            cue("kindle", "&6He burns down to his ember core &7· faster now, no sword, the claws",
                    "&6Er brennt bis auf seinen Glutkern herunter &7· jetzt schneller, ohne Schwert, die Klauen");
        }
        if (t == KINDLE_BURST + 34) {
            roar(entity, 36);
        }
        if (t >= KINDLE_TICKS) {
            kindleTick = -1;
            breath = 14;
            clawCd = 10;
            pose(null, 0);
            free(entity);
        }
    }

    /**
     * The ash bursts off him: the sword, the cape, the mantle and the pauldrons fall round him ({@code shed}, when
     * {@code shedding}), the rest of the ash and the coals of his eyes go, the ember core shows. The crown stays.
     */
    private void showEmber(boolean shedding) {
        if (body == null || !body.alive()) {
            return;
        }
        if (shedding) {
            body.shed("sword", 18);
            for (String piece : List.of("ash_cape", "ash_mantle", "ash_pauldron_l", "ash_pauldron_r")) {
                body.shed(piece, 14 + ThreadLocalRandom.current().nextInt(10));
            }
        } else {
            body.hide("sword", true);
        }
        body.hide("ash", true);
        body.hide("glare", true);
        body.hide("core", false);
    }

    /* ================================================================== the void */

    /** Whoever fell into the void is set back on the nearest whole floor, at a price; he is set back too. */
    private void catchFallen(LivingEntity entity) {
        if (!arena.real()) {
            return;
        }
        for (Player player : arena.fighters()) {
            if (player.getLocation().getY() >= floorY - 0.7) {
                continue;
            }
            if (setBack(player)) {
                BossHits.fixed(player, entity, FALL_SHARE);
                Vfx.own(player.getLocation(), S_FALL, 1.4f, 0.7f);
            }
        }
        if (arriveTick < 0 && entity.getLocation().getY() < floorY - 0.7) {
            setBack(entity);
        }
    }

    private boolean setBack(LivingEntity who) {
        Location at = who.getLocation();
        if (at.getY() >= floorY - 0.7 || !arena.real()) {
            return false;
        }
        World world = at.getWorld();
        int cx = at.getBlockX();
        int cz = at.getBlockZ();
        for (int r = 1; r <= SET_BACK_REACH; r++) {
            Location best = null;
            double bestGap = Double.MAX_VALUE;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r || !wholeFloor(world, cx + dx, cz + dz)) {
                        continue;
                    }
                    double gap = dx * dx + dz * dz;
                    if (gap < bestGap) {
                        bestGap = gap;
                        best = new Location(world, cx + dx + 0.5, floorY, cz + dz + 0.5, at.getYaw(), at.getPitch());
                    }
                }
            }
            if (best != null) {
                Location to = best;
                who.setVelocity(new Vector());
                who.setFallDistance(0f);
                if (who instanceof Player) {
                    who.teleport(to);
                } else {
                    instance.runInternalTeleport(() -> who.teleport(to));
                }
                return true;
            }
        }
        return false;
    }

    /** A cell a body can stand on: solid floor under it, room over it, not on a ring that is breaking. */
    private boolean wholeFloor(World world, int x, int z) {
        if (onBreakingRing(x, z)) {
            return false;
        }
        int fy = (int) Math.floor(floorY);
        Block under = world.getBlockAt(x, fy - 1, z);
        if (!under.getType().isSolid()) {
            return false;
        }
        for (int h = 0; h < 3; h++) {
            Block cell = world.getBlockAt(x, fy + h, z);
            if (cell.getType().isSolid() || cell.isLiquid()) {
                return false;
            }
        }
        return true;
    }

    /* ================================================================== the end */

    private boolean tickDeath() {
        int t = deathTick++;
        LivingEntity entity = instance.getEntity();
        Location at = entity != null && entity.isValid() ? entity.getLocation() : deathAt;
        if (t == DEATH_KNEEL) {
            // down on one knee, and the head goes down until the crown falls
            pose("crownfall", DEATH_CLIP);
        }
        if (t == CROWN_LOOSE) {
            looseCrown(at);
        }
        if (t > DEATH_KNEEL && t < DEATH_ASH && t % 12 == 0) {
            Fx.rise(at.clone().add(0, 2.0, 0), Fx.Bit.EMBER, EMBER, 6, 1.4, 0.35, 40);
        }
        if (t == DEATH_ASH) {
            // the ember goes out: what kneels there now is ash
            Vfx.own(at, S_ASH, 2.2f, 0.6f);
            standRemains(at);
            Fx.burst(at.clone().add(0, 2.4, 0), Fx.Bit.MOTE, ASH, 30, 0.3, 0.7, 40);
            dropBody();
        }
        if (t == DEATH_GATE && arena != null) {
            arena.act("gate_open", 0);
        }
        if (t == DEATH_GATE + 12) {
            beats.ending(at.clone().add(0, 2.4, 0), 3.0, 2);
        }
        if (t >= DEATH_TICKS) {
            dropBody();
            if (arena == null || !arena.real()) {
                // outside a run nothing of him is left lying about; inside one the run's world goes with the run
                dropLeft();
            }
            return true;
        }
        return false;
    }

    /** The crown leaves his head, falls before him and rolls toward the one nearest, as far as the floor goes. */
    private void looseCrown(Location at) {
        ItemStack item = BossBodies.part(BODY, "crown");
        if (item == null || body == null || !body.alive() || at.getWorld() == null) {
            return;
        }
        Location from = body.point("crown");
        body.hide("crown", true);
        float yaw = at.getYaw();
        World world = at.getWorld();
        Location spot = new Location(world, from.getX(), from.getY(), from.getZ(), 0f, 0f);
        crown = world.spawn(spot, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setPersistent(false);
            d.setShadowRadius(0f);
            d.setViewRange(1.6f);
            // as it sits on his bowed head: tipped forward
            d.setTransformationMatrix(new Matrix4f().rotateY((float) Math.toRadians(-yaw))
                    .rotateX((float) Math.toRadians(CROWN_BOW)).rotate(HALF_TURN).scale(CROWN_SCALE));
        });
        // it lands before him, on its side, where there is floor (he may kneel at the edge of the void)
        Vector ahead = ahead(yaw);
        crownFrom = floor(at).add(0, CROWN_RADIUS, 0);
        for (double a = CROWN_AHEAD; a > 0.0; a -= 0.4) {
            Location landing = floor(at).add(ahead.clone().multiply(a));
            if (wholeFloor(world, landing.getBlockX(), landing.getBlockZ())) {
                crownFrom = landing.add(0, CROWN_RADIUS, 0);
                break;
            }
        }
        List<Player> fighters = arena == null ? List.of() : arena.fighters();
        Location goal = fighters.isEmpty() ? crownFrom.clone().add(ahead.clone().multiply(5.0))
                : nearest(fighters, crownFrom).getLocation();
        Vector way = goal.toVector().subtract(crownFrom.toVector()).setY(0);
        double length = way.length();
        crownWay = length < 1.0E-3 ? ahead : way.multiply(1.0 / length);
        crownYaw = (float) Math.toDegrees(Math.atan2(-crownWay.getX(), crownWay.getZ()));
        // it stops short of their feet, and before the floor ends (a broken ring, the side of a causeway)
        crownRoll = 0.0;
        double want = Math.min(CROWN_FARTHEST, Math.max(0.0, length - 1.6));
        for (double s = 0.5; s <= want; s += 0.5) {
            Location step = crownFrom.clone().add(crownWay.clone().multiply(s));
            if (!wholeFloor(world, step.getBlockX(), step.getBlockZ())) {
                break;
            }
            crownRoll = s;
        }
        crownTick = 0;
    }

    /** The crown on its way: it drops, lands on its side, rolls slower and slower and rocks to rest. */
    private void tickCrown() {
        if (crown == null || crownTick < 0) {
            return;
        }
        if (!crown.isValid()) {
            crownTick = -1;
            return;
        }
        int t = crownTick++;
        if (t == 1) {
            // a tick after it is there, so the client sees it fall
            crown.setTeleportDuration(CROWN_DROP);
            crown.teleport(crownFrom);
            crown.setInterpolationDelay(0);
            crown.setInterpolationDuration(CROWN_DROP);
            crown.setTransformationMatrix(crownPose(crownYaw, -90f, 0f));
        }
        int roll = t - 1 - CROWN_DROP;
        if (roll == 0) {
            Vfx.own(crownFrom, S_CROWN, 1.8f, 0.6f);
            Fx.burst(crownFrom, Fx.Bit.EMBER, GOLD, 8, 0.25, 0.3, 16);
        }
        if (roll > 0 && roll <= CROWN_ROLL && roll % 2 == 0) {
            double u = roll / (double) CROWN_ROLL;
            double gone = crownRoll * (1.0 - (1.0 - u) * (1.0 - u));
            crown.setTeleportDuration(2);
            crown.teleport(crownFrom.clone().add(crownWay.clone().multiply(gone)));
            crown.setInterpolationDelay(0);
            crown.setInterpolationDuration(2);
            crown.setTransformationMatrix(crownPose(crownYaw, -90f, spinFor(gone)));
        }
        if (roll == CROWN_ROLL + 2) {
            // it rocks back once and lies still
            Vfx.own(crown.getLocation(), S_CROWN, 1.2f, 0.9f);
            crown.setInterpolationDelay(0);
            crown.setInterpolationDuration(8);
            crown.setTransformationMatrix(crownPose(crownYaw, -90f, spinFor(crownRoll) - 9f));
            crownTick = -1;
        }
    }

    /** How far the crown has turned about its own axis after rolling {@code rolled} blocks on its rim. */
    private static float spinFor(double rolled) {
        return (float) Math.toDegrees(rolled / CROWN_RADIUS);
    }

    /**
     * The crown turned to {@code yaw}, tipped by {@code tip} degrees about the way it faces (-90: on its side, its
     * axis across the way, so a growing {@code spin} rolls it forward) and turned about its own axis.
     */
    private static Matrix4f crownPose(float yaw, float tip, float spin) {
        return new Matrix4f().rotateY((float) Math.toRadians(-yaw)).rotateZ((float) Math.toRadians(tip))
                .rotateY((float) Math.toRadians(spin)).rotate(HALF_TURN).scale(CROWN_SCALE);
    }

    /** The ash settles where he knelt: the kneeling king of ash, a thing of its own. */
    private void standRemains(Location at) {
        ItemStack item = BossBodies.part(BODY, "remains");
        if (item == null || at == null || at.getWorld() == null) {
            return;
        }
        float yaw = at.getYaw();
        Location spot = new Location(at.getWorld(), at.getX(), floorY + REMAINS_FOOT, at.getZ(), 0f, 0f);
        remains = spot.getWorld().spawn(spot, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setPersistent(false);
            d.setShadowRadius(0f);
            d.setViewRange(2.0f);
            d.setTransformationMatrix(new Matrix4f().rotateY((float) Math.toRadians(-yaw)).rotate(HALF_TURN)
                    .scale(REMAINS_SCALE));
        });
    }

    private void dropLeft() {
        if (crown != null) {
            crown.remove();
            crown = null;
        }
        if (remains != null) {
            remains.remove();
            remains = null;
        }
        crownTick = -1;
    }

    /* ================================================================== helpers */

    private void tickBody() {
        if (body == null) {
            return;
        }
        LivingEntity entity = instance.getEntity();
        if (entity != null && entity.isValid()) {
            body.face(entity.getLocation().getYaw());
        }
        body.tick();
    }

    private void pose(String clip, int ticks) {
        if (body == null || !body.alive()) {
            return;
        }
        if (clip == null) {
            body.release();
        } else {
            body.play(clip, Math.max(2, ticks));
        }
    }

    private void dropBody() {
        if (body != null) {
            body.remove();
            body = null;
        }
    }

    private void roar(LivingEntity entity, int ticks) {
        pose("roar", ticks);
        Vfx.own(entity.getLocation(), S_ROAR, 2.5f, 0.6f);
    }

    private void step(Location at) {
        Vfx.own(at, S_STEP, 1.6f, 0.6f);
        Fx.shock(floor(at).add(0, 0.08, 0), EMBER, 0.3, 1.8, 8);
    }

    private void cue(String which, String en, String de) {
        if (!cued.add(which)) {
            return;
        }
        for (Player player : arena.fighters()) {
            BossSay.note(player, name(player), en, de);
        }
    }

    /** Stands still for a move: its own legs do nothing until {@link #free}. */
    private void hold(LivingEntity entity) {
        entity.setVelocity(new Vector());
        if (entity instanceof Mob mob) {
            mob.setAI(false);
        }
    }

    private void free(LivingEntity entity) {
        if (entity.isValid() && entity instanceof Mob mob && !instance.guard().broken()) {
            mob.setAI(true);
        }
    }

    private void face(LivingEntity entity, Location to) {
        Location at = entity.getLocation();
        Vector way = to.toVector().subtract(at.toVector()).setY(0);
        if (way.lengthSquared() < 1.0E-4) {
            way = at.getDirection().setY(0);
        }
        if (way.lengthSquared() < 1.0E-4) {
            way = new Vector(0, 0, 1);
        }
        facing = way.normalize();
        entity.setRotation((float) Math.toDegrees(Math.atan2(-facing.getX(), facing.getZ())), 0f);
    }

    /** The flat way a yaw faces. */
    private static Vector ahead(float yaw) {
        return new Vector(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
    }

    private Location floor(Location at) {
        Location out = at.clone();
        out.setY(floorY);
        return out;
    }

    /** Where somebody stands: the top of the block under them (the dais, a step), else the hall's floor. */
    private Location groundAt(Location at) {
        Location out = at.clone();
        World world = at.getWorld();
        if (world == null) {
            out.setY(floorY);
            return out;
        }
        int y = (int) Math.floor(at.getY() + 0.01);
        for (int k = 0; k < 6; k++) {
            if (world.getBlockAt(at.getBlockX(), y - 1 - k, at.getBlockZ()).getType().isSolid()) {
                out.setY(y - k);
                return out;
            }
        }
        out.setY(floorY);
        return out;
    }

    private static double flat(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Degrees {@code to} lies to the left of where he faces (negative: to the right), seen from {@code from}. */
    private double bearing(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double ahead = dx * facing.getX() + dz * facing.getZ();
        double left = dx * facing.getZ() - dz * facing.getX();
        return Math.toDegrees(Math.atan2(left, ahead));
    }

    /** Flat distance of a point to the stretch between two ends. */
    private static double fromLine(Location p, Location a, Location b) {
        double abx = b.getX() - a.getX();
        double abz = b.getZ() - a.getZ();
        double len = abx * abx + abz * abz;
        double t = len < 1.0E-6 ? 0 : ((p.getX() - a.getX()) * abx + (p.getZ() - a.getZ()) * abz) / len;
        t = Math.max(0, Math.min(1, t));
        double dx = p.getX() - (a.getX() + abx * t);
        double dz = p.getZ() - (a.getZ() + abz * t);
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static Player nearest(List<Player> players, Location at) {
        Player best = players.get(0);
        double gap = Double.MAX_VALUE;
        for (Player player : players) {
            double d = flat(player.getLocation(), at);
            if (d < gap) {
                gap = d;
                best = player;
            }
        }
        return best;
    }

    private static void shove(Player player, Location from, double push, double lift) {
        Vector away = player.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (away.lengthSquared() < 1.0E-4) {
            away = new Vector(0, 0, 1);
        }
        player.setVelocity(away.normalize().multiply(push).setY(lift));
    }

    /** Everything a move had standing: tells, cinders, the circles. The broken rings stay broken. */
    private void clearFight() {
        beats.clear();
        if (tell != null) {
            tell.remove();
            tell = null;
        }
        dropCinders();
        spots.clear();
        named.clear();
        move = Move.NONE;
    }
}
