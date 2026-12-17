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

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Frostbound, boss of the Frostbound keep (Floor 2 of the Deep): a colossus of the garrison, a knight with a
 * glaive who stood guard over the anchor chain when the chains were cut and the cold of the open sky came in. The
 * ice took him where he stood.
 *
 * <p><b>Arrival.</b> The party crosses the frozen lake of the Anchor Chamber to the block of ice on the far quay.
 * When one of them comes near, the ice cracks from inside, bursts, and he steps out onto the lake.
 *
 * <p><b>The watch (100 to 60 %).</b> Glaive Sweep: a wide arc in front of him (yellow "!", parry it, roll through or
 * get out of reach). Icicle Rain: shadows grow on the floor, then the icicles fall into them. Rime Breath: a cone
 * of cold (red "!!", get out of it) that leaves walls of ice behind; the walls block, and they break under a few
 * blows. Stomp: a blow of his foot round him, and cracks run out through the floor (jump them).
 *
 * <p><b>The thaw (60 to 30 %).</b> His armour of ice bursts off him: he is faster, every wall falls, the breath's
 * walls melt sooner.
 *
 * <p><b>The floes (from 30 %).</b> He drives the glaive into the lake and it breaks along its seams: floes between
 * channels of black water. He no longer walks; he leaps from floe to floe after the party. His breath freezes the
 * water it crosses into bridges, and his Stomp breaks them again. Whoever falls in is set back on the nearest floe,
 * with a blow that costs a share of the health bar ({@link BossHits#fixed}).
 *
 * <p><b>The lake breaks (2026-12-17, Robb after his and Nicki's run: Floor 2 felt like Floor 1, "nicht wirklich
 * die Arena kaputt gemacht", "null schwer").</b> Every Stomp and every landing leaves a crater in the ice and his
 * cracks tear the lake open along their lines. Whoever keeps their distance gets his leap from the first stage on,
 * not only on the floes. He comes faster all through.
 *
 * <p><b>The end.</b> He goes down on one knee, and he freezes, and the lake freezes over again with him.
 *
 * <p>The arena's blocks belong to the run: the tomb, the seams and their mending are acts asked of it
 * ({@link DeepArena#act}). What the fight itself raises and takes away again (the walls of ice, the bridges, the ice
 * round him at the end) the script sets, inside the arena only. Spawned outside a run he fights with the glaive,
 * the breath (without walls) and the icicles alone.
 */
public final class FrostboundScript implements BossScript {

    public static final String ID = "dungeon_frostbound";
    static final String BODY = "mob_f2_frostbound";
    static final String SHOTS = "mob_f2_icicle";
    private static final String NAME = "&b&lThe Frostbound";
    /** The name on his card and notes for German clients (AetherionDungeons floors.yml {@code german}). */
    private static final String NAME_DE = "&b&lDer Frostgebundene";

    /* ---- numbers of the fight, per stage {the watch, the thaw, the floes}; strengths are BossHits powers ---- */
    private static final int[] BREATH = {26, 20, 15};

    private static final int[] SWEEP_COOLDOWN = {95, 75, 65};
    private static final int[] SWEEP_WINDUP = {24, 19, 17};
    private static final int SWEEP_SWING = 8;
    private static final int SWEEP_REST = 18;
    private static final double SWEEP_REACH = 7.0;
    private static final double SWEEP_RADIUS = 7.6;
    private static final double SWEEP_HALF = 110.0;
    private static final double SWEEP_POWER = 36;

    private static final int[] RAIN_COOLDOWN = {200, 160, 130};
    private static final int RAIN_TELL = 34;
    private static final int RAIN_FALL = 7;
    private static final int RAIN_END = RAIN_TELL + 16;
    private static final int[] RAIN_PER_FIGHTER = {3, 3, 4};
    private static final int[] RAIN_LOOSE = {2, 3, 5};
    private static final int RAIN_MOST = 16;
    private static final double RAIN_RADIUS = 1.7;
    private static final double RAIN_HEIGHT = 13.0;
    private static final double RAIN_POWER = 38;

    private static final int[] BREATH_COOLDOWN = {240, 190, 160};
    private static final int BREATH_DRAW = 26;
    private static final int BREATH_BLOW = 30;
    private static final int BREATH_PULSE = 10;
    private static final double BREATH_REACH = 12.0;
    private static final double BREATH_RADIUS = 11.0;
    private static final double BREATH_HALF = 32.0;
    private static final double BREATH_POWER = 9;
    private static final int BREATH_SLOW = 50;

    /** How long the breath's walls stand per stage (0: it leaves none). */
    private static final int[] WALL_STAND = {600, 320, 0};
    private static final int[] WALLS = {3, 2, 0};
    private static final int WALL_HITS = 4;
    private static final int WALL_HALF = 2;
    private static final int WALL_HEIGHT = 3;
    private static final int WALL_MOST = 9;
    private static final int BRIDGE_STAND = 240;

    private static final int[] STOMP_COOLDOWN = {130, 100, 85};
    private static final int[] STOMP_WINDUP = {22, 18, 16};
    private static final double STOMP_REACH = 6.0;
    private static final double STOMP_RADIUS = 4.5;
    private static final double STOMP_POWER = 32;
    private static final int[] CRACKS = {3, 4, 5};
    private static final double CRACK_LENGTH = 13.0;
    private static final double CRACK_HALF = 0.9;
    private static final int CRACK_DELAY = 14;
    private static final double CRACK_POWER = 26;
    private static final double STOMP_BREAKS = 6.0;

    private static final int LEAP_COOLDOWN = 110;
    /** Before the floes he leaps only after whoever keeps this far away. */
    private static final double LEAP_FAR = 11.0;
    private static final double LEAP_CRATER = 3.2;
    private static final double STOMP_CRATER = 2.8;
    private static final int LEAP_CROUCH = 16;
    private static final int LEAP_FLIGHT = 18;
    private static final double LEAP_WHEN = 9.0;
    private static final double LEAP_HEIGHT = 6.0;
    private static final double LEAP_RADIUS = 4.2;
    private static final double LEAP_POWER = 34;

    private static final int ARRIVE_WAIT = 600;
    private static final double ARRIVE_NEAR = 15.0;
    private static final int ARRIVE_CRACKS = 50;
    private static final int ARRIVE_SHAKE = 26;
    private static final int ARRIVE_WALK = 56;
    private static final int ARRIVE_STAND = 40;

    private static final int BURST_AT = 20;
    private static final int BURST_TICKS = 90;
    private static final double BURST_RADIUS = 5.0;
    private static final double BURST_POWER = 26;

    private static final int BREAK_IMPACT = 22;
    private static final int BREAK_FIRST = 30;
    private static final int BREAK_EVERY = 9;

    private static final int DEATH_KNEEL = 16;
    private static final int DEATH_FREEZE = 44;
    private static final int DEATH_GATE = 128;
    private static final int DEATH_TICKS = 180;
    private static final double MOUND_CLEAR = 6.0;

    /** What a fall into the black water costs: this share of the health bar, whatever is worn. */
    private static final double FALL_SHARE = 0.12;
    /** Above the floor by this much a player is in the air: a crack passes under. */
    private static final double JUMPED = 0.42;

    private static final Color ICE = Color.fromRGB(0x9FD8FF);
    private static final Color RIME = Color.fromRGB(0xEAF7FF);
    private static final Color DEEP = Color.fromRGB(0x3A6EA5);
    private static final Beats.Look LOOK = new Beats.Look(ICE, RIME, DEEP,
            Fx.Bit.SHARD, Fx.Bit.MOTE, Fx.Mark.CRACK, null, 1f, null, 1f, null, 1f, null, 1f);

    /* ---- sounds: stand-ins from the pack until the Frostbound's own are recorded (docs/dungeons/SOUNDS.md) ---- */
    private static final String S_STEP = "boss.troll.stomp";
    private static final String S_ROAR = "boss.troll.arrive";
    private static final String S_CRACK = "exile.saint.shatter";
    private static final String S_TOMB = "helios.seismic_boom";
    private static final String S_TELL = "boss.telegraph";
    private static final String S_SWEEP = "boss.warden.cyclone";
    private static final String S_RAISE = "helios.seismic_whine";
    private static final String S_ICICLE = "exile.saint.shatter";
    private static final String S_INHALE = "exile.nihil.inhale";
    private static final String S_BREATH = "exile.nihil.breath";
    private static final String S_WALL = "exile.unbroken.fault";
    private static final String S_WALL_HIT = "exile.saint.shatter";
    private static final String S_STOMP = "exile.sun.slam";
    private static final String S_CRACKS = "exile.unbroken.fault";
    private static final String S_LEAP = "combat.dash";
    private static final String S_LAND = "exile.unbroken.hammer";
    private static final String S_TURN = "boss.phase_turn";
    private static final String S_BURST = "exile.saint.shatter";
    private static final String S_IMPALE = "helios.seismic_boom";
    private static final String S_SPLASH = "exile.shade_hit";
    private static final String S_DEATH = "exile.saint.death";
    private static final String S_FREEZE = "exile.vial_form";

    private enum Move { NONE, SWEEP, RAIN, BREATH, STOMP, LEAP }

    /** A wall of ice the breath left: its cells, the blows it took, the tick it melts (0: never by itself). */
    private static final class Wall {
        final List<Block> cells = new ArrayList<>();
        final Location middle;
        int hits;
        int until;

        Wall(Location middle) {
            this.middle = middle;
        }
    }

    private final BossInstance instance;
    private final Beats beats = new Beats(LOOK);
    private final Set<UUID> struck = new HashSet<>();
    private final Set<String> cued = new HashSet<>();

    private DeepArena arena;
    private BossBody body;
    private boolean bound;
    private double floorY;
    private int clock;

    private int arriveTick = -1;
    private int crackFrom = -1;
    private Location arriveFrom;
    private Location arriveTo;
    private int burstTick = -1;
    private boolean burst;
    private int breakTick = -1;
    private boolean broken;
    private int deathTick = -1;
    private Location deathAt;

    private Move move = Move.NONE;
    private int moveTick;
    private int breath = 60;
    private int sweepCd = 40;
    private int rainCd = 140;
    private int breathCd = 200;
    private int stompCd = 90;
    private int leapCd = 60;
    private boolean reeling;

    private Vector facing = new Vector(0, 0, 1);
    private BossTells.Tell tell;
    private final List<Location> drops = new ArrayList<>();
    private final List<ItemDisplay> icicles = new ArrayList<>();
    private final List<Vector> cracks = new ArrayList<>();
    private Location stompAt;
    private Location leapFrom;
    private Location leapTo;

    private final List<Wall> walls = new ArrayList<>();
    private final Map<Block, Wall> wallCells = new HashMap<>();
    private final Map<Block, Integer> bridges = new LinkedHashMap<>();
    private final List<Block> mound = new ArrayList<>();
    private Listener blows;

    public FrostboundScript(BossInstance instance) {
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
        boolean inIce = arriving || (arriveTick >= 0 && (crackFrom < 0 || arriveTick - crackFrom <= ARRIVE_CRACKS));
        if (inIce) {
            // in the ice he is the tomb's own figure (a prop of the room): his body comes when the ice breaks
            BossBody.conceal(entity);
        } else {
            body = BossBody.dress(instance.getPlugin(), entity, BODY);
            if (burst && body != null) {
                body.hide("rime", true);
            }
        }
        if (!fresh) {
            return;
        }
        floorY = stand != null ? stand.getY() : entity.getLocation().getY();
        List<Player> fighters = arena.fighters();
        int party = arena.partySize(fighters.isEmpty() ? null : fighters.get(0));
        instance.applyCustomScale(party, 1.0 + DeepArena.PARTY_HEALTH * (party - 1),
                1.0 + DeepArena.PARTY_DAMAGE * (party - 1));
        if (arena.real()) {
            blows = new Blows();
            Bukkit.getPluginManager().registerEvents(blows, instance.getPlugin());
        }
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
        if (deathTick >= 0) {
            return tickDeath();
        }
        LivingEntity entity = instance.getEntity();
        if (entity == null || !entity.isValid() || arena == null) {
            return false;
        }
        tickIce();
        if (clock % 4 == 0) {
            catchFallen(entity);
        }
        if (arriveTick >= 0) {
            tickArrival(entity);
            return false;
        }
        if (!burst && stage() >= 1) {
            beginBurst(entity);
        }
        if (burstTick >= 0) {
            tickBurst(entity);
            return false;
        }
        if (!broken && stage() >= 2) {
            beginBreak(entity);
        }
        if (breakTick >= 0) {
            tickBreak(entity);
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
                case SWEEP -> tickSweep(entity);
                case RAIN -> tickRain(entity);
                case BREATH -> tickBreath(entity);
                case STOMP -> tickStomp(entity);
                case LEAP -> tickLeap(entity);
                default -> endMove(entity);
            }
            return false;
        }
        if (stage() >= 2) {
            // on the floes he does not walk: he turns to whoever is nearest and leaps when they are far
            List<Player> fighters = arena.fighters();
            if (!fighters.isEmpty()) {
                face(entity, nearest(fighters, entity.getLocation()).getLocation());
            }
        } else if (entity instanceof Mob mob && !mob.hasAI()) {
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
        burstTick = -1;
        breakTick = -1;
        deathAt = entity != null ? entity.getLocation().clone() : instance.getSpawnLocation().clone();
        if (entity != null && entity.isValid()) {
            hold(entity);
            entity.setInvulnerable(true);
        }
        for (Wall wall : new ArrayList<>(walls)) {
            breakWall(wall, false);
        }
        Vfx.own(deathAt, S_DEATH, 2.5f, 0.7f);
        pose(null, 0);
        pose("stagger", DEATH_KNEEL);
        return true;
    }

    @Override
    public boolean isDying() {
        return deathTick >= 0;
    }

    @Override
    public boolean blocksDamage() {
        return arriveTick >= 0 || burstTick >= 0 || breakTick >= 0;
    }

    @Override
    public boolean isArriving() {
        return arriveTick >= 0;
    }

    @Override
    public void abort() {
        clearFight();
        for (Wall wall : new ArrayList<>(walls)) {
            breakWall(wall, false);
        }
        arriveTick = -1;
        burstTick = -1;
        breakTick = -1;
        deathTick = -1;
        stopListening();
        dropBody();
    }

    /* ================================================================== arrival */

    private void beginArrival(LivingEntity entity, Location stand) {
        arriveTick = 0;
        crackFrom = -1;
        arriveTo = stand;
        arriveFrom = arena.mark("boss_from");
        arriveFrom.setYaw(stand.getYaw());
        hold(entity);
        entity.setInvulnerable(true);
        instance.runInternalTeleport(() -> entity.teleport(arriveFrom));
    }

    private void tickArrival(LivingEntity entity) {
        int t = arriveTick++;
        if (crackFrom < 0) {
            // the tomb waits for somebody to come across the ice (or breaks at the latest after half a minute)
            boolean near = false;
            for (Player player : arena.fighters()) {
                near |= flat(player.getLocation(), arriveFrom) <= ARRIVE_NEAR;
            }
            if (near || t >= ARRIVE_WAIT) {
                crackFrom = t;
                cue("tomb", "&bThe ice cracks &7· from inside", "&bDas Eis knackt &7· von innen");
            }
            return;
        }
        int c = t - crackFrom;
        if (c < ARRIVE_CRACKS && c % 10 == 0) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            Location on = arriveFrom.clone().add(rng.nextDouble(-3.0, 3.0), 1.0 + rng.nextDouble(5.0),
                    -2.5 - rng.nextDouble(1.0));
            Vfx.own(on, S_CRACK, 1.2f + c * 0.02f, 0.5f + c * 0.012f);
            Fx.burst(on, Fx.Bit.SHARD, RIME, 6 + c / 6, 0.22, 0.4, 18);
            Fx.crack(floor(arriveFrom).add(0, 0.08, -3.0), ICE, 1.2 + c * 0.05, 40);
        }
        if (c == ARRIVE_CRACKS) {
            arena.act("tomb_break", 0);
            body = BossBody.dress(instance.getPlugin(), entity, BODY);
            pose("stagger", ARRIVE_SHAKE);
            Vfx.own(arriveFrom, S_TOMB, 2.5f, 0.6f);
            Location heart = arriveFrom.clone().add(0, 3.0, 0);
            beats.blast(heart, 4.0, RIME);
            Fx.burst(heart, Fx.Bit.SHARD, RIME, 36, 0.5, 0.7, 30);
            Fx.shock(floor(arriveFrom).add(0, 0.08, 0), ICE, 0.5, 9.0, 16);
        }
        int walk = c - ARRIVE_CRACKS - ARRIVE_SHAKE;
        if (walk >= 0 && walk < ARRIVE_WALK) {
            double share = (walk + 1) / (double) ARRIVE_WALK;
            Location at = arriveFrom.clone().add(arriveTo.clone().subtract(arriveFrom).toVector().multiply(share));
            at.setYaw(arriveTo.getYaw());
            instance.runInternalTeleport(() -> entity.teleport(at));
            if (walk % 14 == 0) {
                step(at);
            }
        }
        if (walk == ARRIVE_WALK) {
            roar(entity, 34);
            card();
        }
        if (walk >= ARRIVE_WALK + ARRIVE_STAND) {
            arriveTick = -1;
            entity.setInvulnerable(false);
            free(entity);
        }
    }

    private void card() {
        Title.Times times = Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2400), Duration.ofMillis(900));
        for (Player player : arena.fighters()) {
            String epithet = AetherServices.german(player) ? "Die letzte Wache" : "The Last Watch";
            HudStage.title(player, Title.title(TextUtil.component(name(player)), TextUtil.component("&7" + epithet), times));
        }
    }

    private static String name(Player player) {
        return AetherServices.german(player) ? NAME_DE : NAME;
    }

    /* ================================================================== choosing */

    /** 0 the watch, 1 the thaw (from 60 %), 2 the floes (from 30 %). */
    private int stage() {
        BossPhase phase = instance.getCurrentPhase();
        if (phase == null) {
            return 0;
        }
        double at = phase.getHealthPercent();
        return at <= 30 ? 2 : at <= 60 ? 1 : 0;
    }

    private void cool() {
        sweepCd = Math.max(0, sweepCd - 1);
        rainCd = Math.max(0, rainCd - 1);
        breathCd = Math.max(0, breathCd - 1);
        stompCd = Math.max(0, stompCd - 1);
        leapCd = Math.max(0, leapCd - 1);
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
        Move next = Move.NONE;
        if (leapCd == 0 && (s >= 2 ? gap > LEAP_WHEN : gap > LEAP_FAR)) {
            // on the floes he leaps after the party; before them after whoever keeps away (a revolver from afar)
            next = Move.LEAP;
        } else {
            List<Move> ready = new ArrayList<>();
            if (rainCd == 0) {
                ready.add(Move.RAIN);
            }
            if (breathCd == 0 && gap <= BREATH_REACH) {
                ready.add(Move.BREATH);
            }
            if (stompCd == 0 && gap <= STOMP_REACH) {
                ready.add(Move.STOMP);
            }
            if (sweepCd == 0 && gap <= SWEEP_REACH) {
                ready.add(Move.SWEEP);
            }
            if (ready.isEmpty()) {
                return;
            }
            next = ready.get(ThreadLocalRandom.current().nextInt(ready.size()));
        }
        move = next;
        moveTick = 0;
        struck.clear();
        hold(entity);
        switch (next) {
            case SWEEP -> beginSweep(entity, nearest);
            case RAIN -> beginRain(entity, fighters);
            case BREATH -> beginBreath(entity, nearest);
            case STOMP -> beginStomp(entity, nearest);
            case LEAP -> beginLeap(entity, fighters);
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
        dropIcicles();
        cracks.clear();
        free(entity);
    }

    /* ================================================================== Glaive Sweep */

    private void beginSweep(LivingEntity entity, Player target) {
        sweepCd = SWEEP_COOLDOWN[stage()];
        face(entity, target.getLocation());
        int windup = SWEEP_WINDUP[stage()];
        pose("sweep", windup + SWEEP_SWING + 6);
        tell = instance.guard().parryTell(windup + 1);
        Vfx.own(entity.getLocation(), S_TELL, 1.6f, 0.9f);
        cue("sweep", "&bGlaive Sweep &7· parry it, roll through or get out of reach",
                "&bGlefenhieb &7· pariere, roll durch oder raus aus der Reichweite");
    }

    private void tickSweep(LivingEntity entity) {
        int windup = SWEEP_WINDUP[stage()];
        Location feet = entity.getLocation();
        if (moveTick < windup) {
            if (moveTick % 2 == 0) {
                beats.cone(floor(feet), facing, SWEEP_RADIUS, SWEEP_HALF, ICE, windup - moveTick <= 8);
            }
            return;
        }
        if (moveTick == windup) {
            Vfx.own(feet, S_SWEEP, 2.2f, 0.8f);
            // a forehand: from his right, where the glaive was cocked, across his front to his left
            beats.cut(floor(feet).add(0, 1.2, 0), facing, SWEEP_RADIUS, -SWEEP_HALF, SWEEP_HALF, SWEEP_SWING, ICE);
        }
        if (moveTick < windup + SWEEP_SWING) {
            double share = (moveTick - windup) / (double) SWEEP_SWING;
            double angle = -SWEEP_HALF + share * 2 * SWEEP_HALF;
            double step = 2 * SWEEP_HALF / SWEEP_SWING;
            double power = Fury.power(instance, instance.scaleDamage(SWEEP_POWER));
            for (Player player : arena.fighters()) {
                if (struck.contains(player.getUniqueId())) {
                    continue;
                }
                Location l = player.getLocation();
                double gap = flat(l, feet);
                if (gap > SWEEP_RADIUS || gap < 0.2 || Math.abs(bearing(feet, l) - angle) > step * 0.75 + 6
                        || l.getY() - floorY > 4.0) {
                    continue;
                }
                struck.add(player.getUniqueId());
                BossHits.hurt(player, entity, power);
                instance.guard().parriedBy(player);
                if (!Parries.avoided(player)) {
                    beats.wound(player, 1.6);
                    Vector side = new Vector(-facing.getZ(), 0, facing.getX());
                    player.setVelocity(side.multiply(angle >= 0 ? -0.7 : 0.7).add(facing.clone().multiply(0.3))
                            .setY(0.3));
                }
            }
            // the glaive goes through a wall of ice in its arc
            for (Wall wall : new ArrayList<>(walls)) {
                double gap = flat(wall.middle, feet);
                if (gap <= SWEEP_RADIUS + 1.0 && Math.abs(bearing(feet, wall.middle) - angle) <= step + 12) {
                    breakWall(wall, true);
                }
            }
            return;
        }
        if (moveTick == windup + SWEEP_SWING) {
            Openings.open(entity, 24);
        }
        if (moveTick >= windup + SWEEP_SWING + SWEEP_REST) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /* ================================================================== Icicle Rain */

    private void beginRain(LivingEntity entity, List<Player> fighters) {
        rainCd = RAIN_COOLDOWN[stage()];
        drops.clear();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int each = RAIN_PER_FIGHTER[stage()];
        for (Player player : fighters) {
            drops.add(floor(player.getLocation()));
            for (int i = 1; i < each && drops.size() < RAIN_MOST; i++) {
                double a = rng.nextDouble(Math.PI * 2);
                double r = 2.2 + rng.nextDouble(1.8);
                drops.add(floor(player.getLocation().add(Math.cos(a) * r, 0, Math.sin(a) * r)));
            }
        }
        Location at = entity.getLocation();
        for (int i = 0; i < RAIN_LOOSE[stage()] && drops.size() < RAIN_MOST; i++) {
            double a = rng.nextDouble(Math.PI * 2);
            double r = 3.0 + rng.nextDouble(7.0);
            drops.add(floor(at.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r)));
        }
        pose("raise", RAIN_TELL);
        tell = instance.guard().rollTell(RAIN_TELL + 1);
        Vfx.own(at, S_RAISE, 2.0f, 1.2f);
        cue("rain", "&bIcicle Rain &7· out of the shadows", "&bEisregen &7· raus aus den Schatten");
    }

    private void tickRain(LivingEntity entity) {
        if (moveTick < RAIN_TELL && moveTick % 2 == 0) {
            for (Location drop : drops) {
                beats.ground(drop, RAIN_RADIUS, DEEP, RAIN_TELL - moveTick <= 8);
            }
        }
        if (moveTick == RAIN_TELL - RAIN_FALL - 1) {
            ItemStack shard = BossBodies.part(SHOTS, "shot");
            ItemStack item = shard != null ? shard : new ItemStack(Material.PACKED_ICE);
            float scale = shard != null ? 1.0f : 0.6f;
            for (Location drop : drops) {
                Location high = drop.clone().add(0, RAIN_HEIGHT, 0);
                high.setYaw(ThreadLocalRandom.current().nextFloat() * 360f);
                high.setPitch(0f);
                icicles.add(high.getWorld().spawn(high, ItemDisplay.class, d -> {
                    d.setItemStack(item);
                    d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    d.setPersistent(false);
                    d.setShadowRadius(0f);
                    d.setViewRange(1.6f);
                    d.setTransformation(new Transformation(new Vector3f(0f, 0f, 0f), new Quaternionf(),
                            new Vector3f(scale, scale, scale), new Quaternionf()));
                }));
            }
        }
        if (moveTick == RAIN_TELL - RAIN_FALL) {
            for (int i = 0; i < icicles.size() && i < drops.size(); i++) {
                ItemDisplay icicle = icicles.get(i);
                if (icicle.isValid()) {
                    Location down = drops.get(i).clone();
                    down.setYaw(icicle.getLocation().getYaw());
                    icicle.setTeleportDuration(RAIN_FALL);
                    icicle.teleport(down);
                }
            }
        }
        if (moveTick == RAIN_TELL) {
            double power = Fury.power(instance, instance.scaleDamage(RAIN_POWER));
            int n = 0;
            for (Location drop : drops) {
                if (n++ % 3 == 0) {
                    Vfx.own(drop, S_ICICLE, 1.6f, 0.8f + ThreadLocalRandom.current().nextFloat() * 0.4f);
                }
                Fx.burst(drop.clone().add(0, 0.3, 0), Fx.Bit.SHARD, RIME, 10, 0.3, 0.45, 20);
                Fx.crack(drop.clone().add(0, 0.06, 0), ICE, RAIN_RADIUS, 40);
                for (Player player : arena.fighters()) {
                    if (flat(player.getLocation(), drop) > RAIN_RADIUS
                            || Math.abs(player.getLocation().getY() - floorY) > 3.0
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
        if (moveTick == RAIN_TELL + 2) {
            dropIcicles();
        }
        if (moveTick >= RAIN_END) {
            pose(null, 0);
            endMove(entity);
        }
    }

    private void dropIcicles() {
        for (ItemDisplay icicle : icicles) {
            icicle.remove();
        }
        icicles.clear();
    }

    /* ================================================================== Rime Breath */

    private void beginBreath(LivingEntity entity, Player target) {
        breathCd = BREATH_COOLDOWN[stage()];
        face(entity, target.getLocation());
        pose("breath", BREATH_DRAW + BREATH_BLOW);
        tell = instance.guard().rollTell(BREATH_DRAW + 1);
        Vfx.own(entity.getLocation(), S_INHALE, 2.0f, 0.7f);
        cue("breath", "&bRime Breath &7· out of the cone; its walls break under your blows",
                "&bRaureifatem &7· raus aus dem Kegel; seine Wände brechen unter deinen Schlägen");
    }

    private void tickBreath(LivingEntity entity) {
        Location feet = entity.getLocation();
        if (moveTick < BREATH_DRAW) {
            if (moveTick % 2 == 0) {
                beats.cone(floor(feet), facing, BREATH_RADIUS, BREATH_HALF, ICE, BREATH_DRAW - moveTick <= 8);
            }
            return;
        }
        int blow = moveTick - BREATH_DRAW;
        if (blow == 0) {
            Vfx.own(feet, S_BREATH, 2.5f, 0.8f);
        }
        if (blow < BREATH_BLOW) {
            Location mouth = body != null && body.alive() ? body.point("mouth") : null;
            if (mouth == null) {
                mouth = entity.getEyeLocation();
            }
            if (blow % 2 == 0) {
                Fx.fling(mouth, Fx.Bit.MOTE, RIME, 8, facing.clone().setY(-0.18), 0.3, 0.75, 0.0, 0.55, 18);
                Fx.fling(mouth, Fx.Bit.SHARD, ICE, 3, facing.clone().setY(-0.25), 0.25, 0.6, 0.02, 0.35, 16);
            }
            if (blow % BREATH_PULSE == 0) {
                double power = Fury.power(instance, instance.scaleDamage(BREATH_POWER));
                for (Player player : arena.fighters()) {
                    Location l = player.getLocation();
                    if (flat(l, feet) > BREATH_RADIUS || Math.abs(bearing(feet, l)) > BREATH_HALF
                            || l.getY() - floorY > 4.0) {
                        continue;
                    }
                    BossHits.peril(player, entity, power);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, BREATH_SLOW, 1, false, false,
                            true));
                    if (!Parries.avoided(player)) {
                        beats.wound(player, 0.9);
                    }
                }
            }
            if (blow == 6 && stage() >= 2) {
                freezeCone(feet);
            }
            return;
        }
        if (blow == BREATH_BLOW) {
            raiseWalls(entity, WALLS[stage()]);
        }
        if (blow >= BREATH_BLOW + 10) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /** Walls of ice across the breath's way, at its far end: one ahead and the rest to both sides of it. */
    private void raiseWalls(LivingEntity entity, int count) {
        if (count <= 0 || !arena.real()) {
            return;
        }
        Location feet = floor(entity.getLocation());
        double[] angles = count >= 3 ? new double[] {0, -30, 30} : count == 2 ? new double[] {-18, 18}
                : new double[] {0};
        int raised = 0;
        for (double a : angles) {
            if (walls.size() >= WALL_MOST) {
                breakWall(walls.get(0), false);
            }
            double rad = Math.toRadians(a);
            Vector dir = facing.clone().multiply(Math.cos(rad))
                    .add(new Vector(facing.getZ(), 0, -facing.getX()).multiply(Math.sin(rad)));
            double out = a == 0 ? 8.5 : 7.5;
            Location middle = feet.clone().add(dir.clone().multiply(out));
            Wall wall = wallAt(entity, middle, new Vector(-dir.getZ(), 0, dir.getX()));
            if (wall != null) {
                int stand = WALL_STAND[stage()];
                wall.until = stand > 0 ? clock + stand : 0;
                walls.add(wall);
                raised++;
            }
        }
        if (raised > 0) {
            Vfx.own(feet.clone().add(facing.clone().multiply(8)), S_WALL, 2.2f, 0.9f);
        }
    }

    /** Lays one wall of ice along {@code side} through {@code middle}; null when too little of it fits. */
    private Wall wallAt(LivingEntity entity, Location middle, Vector side) {
        World world = middle.getWorld();
        int fy = (int) Math.floor(floorY);
        Wall wall = new Wall(middle);
        List<Player> fighters = arena.fighters();
        for (int k = -WALL_HALF; k <= WALL_HALF; k++) {
            int x = (int) Math.floor(middle.getX() + side.getX() * k);
            int z = (int) Math.floor(middle.getZ() + side.getZ() * k);
            if (!standable(world, x, z) || near(entity.getLocation(), x, z, 2.5)) {
                continue;
            }
            boolean taken = false;
            for (Player player : fighters) {
                taken |= near(player.getLocation(), x, z, 1.1);
            }
            if (taken) {
                continue;
            }
            for (int h = 0; h < WALL_HEIGHT; h++) {
                Block cell = world.getBlockAt(x, fy + h, z);
                if (!cell.getType().isAir() || wallCells.containsKey(cell)) {
                    break;
                }
                cell.setType(Material.PACKED_ICE, false);
                wall.cells.add(cell);
                wallCells.put(cell, wall);
            }
        }
        if (wall.cells.size() < 6) {
            for (Block cell : wall.cells) {
                wallCells.remove(cell);
                cell.setType(Material.AIR, false);
            }
            return null;
        }
        Fx.fountain(middle.clone().add(0, 0.2, 0), Fx.Bit.SHARD, RIME, 10, 0.32, 0.45, 20);
        return wall;
    }

    private void breakWall(Wall wall, boolean loud) {
        if (!walls.remove(wall)) {
            return;
        }
        for (Block cell : wall.cells) {
            wallCells.remove(cell);
            if (cell.getType() == Material.PACKED_ICE) {
                cell.setType(Material.AIR, false);
            }
        }
        if (loud) {
            Vfx.own(wall.middle, S_WALL_HIT, 1.8f, 0.7f);
            Fx.burst(wall.middle.clone().add(0, 1.2, 0), Fx.Bit.SHARD, RIME, 16, 0.36, 0.5, 22);
        }
    }

    /** The water of the channels that the breath crosses freezes into bridges (the floes only). */
    private void freezeCone(Location feet) {
        if (!arena.real()) {
            return;
        }
        World world = feet.getWorld();
        int fy = (int) Math.floor(floorY) - 1;
        int r = (int) Math.ceil(BREATH_RADIUS);
        int frozen = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                Location at = new Location(world, Math.floor(feet.getX()) + dx + 0.5, floorY,
                        Math.floor(feet.getZ()) + dz + 0.5);
                if (flat(at, feet) > BREATH_RADIUS || Math.abs(bearing(feet, at)) > BREATH_HALF + 4) {
                    continue;
                }
                Block cell = world.getBlockAt(at.getBlockX(), fy, at.getBlockZ());
                if (cell.getType() == Material.WATER && !bridges.containsKey(cell)) {
                    cell.setType(Material.PACKED_ICE, false);
                    bridges.put(cell, clock + BRIDGE_STAND);
                    frozen++;
                }
            }
        }
        if (frozen > 0) {
            Vfx.own(feet.clone().add(facing.clone().multiply(6)), S_WALL, 1.6f, 1.4f);
        }
    }

    private void thaw(Block cell) {
        bridges.remove(cell);
        if (cell.getType() == Material.PACKED_ICE) {
            cell.setType(Material.WATER, false);
        }
    }

    /** Walls melt and bridges thaw when their time is up. */
    private void tickIce() {
        if (clock % 10 != 0) {
            return;
        }
        for (Wall wall : new ArrayList<>(walls)) {
            if (wall.until > 0 && clock >= wall.until) {
                breakWall(wall, true);
            }
        }
        for (Iterator<Map.Entry<Block, Integer>> it = bridges.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Block, Integer> entry = it.next();
            if (clock >= entry.getValue()) {
                Block cell = entry.getKey();
                it.remove();
                if (cell.getType() == Material.PACKED_ICE) {
                    cell.setType(Material.WATER, false);
                }
            }
        }
    }

    /* ================================================================== Stomp */

    private void beginStomp(LivingEntity entity, Player target) {
        stompCd = STOMP_COOLDOWN[stage()];
        face(entity, target.getLocation());
        int windup = STOMP_WINDUP[stage()];
        pose("stomp", windup + 10);
        tell = instance.guard().rollTell(windup + 1);
        stompAt = floor(entity.getLocation());
        Vfx.own(stompAt, S_TELL, 1.6f, 0.6f);
        cue("stomp", "&bStomp &7· away from him, then jump the cracks",
                "&bStampfen &7· weg von ihm, dann über die Risse springen");
    }

    private void tickStomp(LivingEntity entity) {
        int windup = STOMP_WINDUP[stage()];
        if (moveTick < windup) {
            if (moveTick % 2 == 0) {
                beats.ground(stompAt, STOMP_RADIUS, DEEP, windup - moveTick <= 8);
            }
            return;
        }
        if (moveTick == windup) {
            beats.landing(stompAt, STOMP_RADIUS + 0.5, ICE);
            Vfx.own(stompAt, S_STOMP, 2.5f, 0.8f);
            double power = Fury.power(instance, instance.scaleDamage(STOMP_POWER));
            for (Player player : arena.fighters()) {
                if (flat(player.getLocation(), stompAt) > STOMP_RADIUS || player.getLocation().getY() - floorY > 3.0) {
                    continue;
                }
                BossHits.peril(player, entity, power);
                if (!Parries.avoided(player)) {
                    beats.wound(player, 1.4);
                    shove(player, stompAt, 0.8, 0.35);
                }
            }
            breakNear(stompAt, STOMP_BREAKS);
            Rubble.crater(instance.getPlugin(), arena, stompAt, STOMP_CRATER, floorY, Rubble.ICE, 14);
            cracks.clear();
            int n = CRACKS[stage()];
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            double first = Math.atan2(facing.getZ(), facing.getX());
            for (int i = 0; i < n; i++) {
                double a = first + i * (Math.PI * 2 / n) + rng.nextDouble(-0.25, 0.25);
                cracks.add(new Vector(Math.cos(a), 0, Math.sin(a)));
            }
            struck.clear();
            Openings.open(entity, 30);
            return;
        }
        int after = moveTick - windup;
        if (after < CRACK_DELAY) {
            if (after % 2 == 0) {
                for (Vector dir : cracks) {
                    beats.lane(stompAt, dir, CRACK_LENGTH, CRACK_HALF, DEEP, CRACK_DELAY - after <= 6);
                }
            }
            return;
        }
        if (after == CRACK_DELAY) {
            Vfx.own(stompAt, S_CRACKS, 2.4f, 0.9f);
            double power = Fury.power(instance, instance.scaleDamage(CRACK_POWER));
            for (Vector dir : cracks) {
                Location end = stompAt.clone().add(dir.clone().multiply(CRACK_LENGTH));
                for (double d = 2.0; d <= CRACK_LENGTH; d += 2.6) {
                    Location on = stompAt.clone().add(dir.clone().multiply(d)).add(0, 0.06, 0);
                    Fx.crack(on, ICE, 1.3, 50);
                    Fx.fountain(on, Fx.Bit.SHARD, RIME, 4, 0.34, 0.4, 18);
                    // the crack tears the lake open along its line
                    Rubble.crater(instance.getPlugin(), arena, on, 1.1, floorY, Rubble.ICE, 2);
                }
                for (Player player : arena.fighters()) {
                    Location l = player.getLocation();
                    if (fromLine(l, stompAt, end) > CRACK_HALF + 0.3 || struck.contains(player.getUniqueId())) {
                        continue;
                    }
                    struck.add(player.getUniqueId());
                    if (l.getY() - floorY >= JUMPED) {
                        continue;
                    }
                    BossHits.peril(player, entity, power);
                    if (!Parries.avoided(player)) {
                        beats.wound(player, 1.2);
                    }
                }
                for (Wall wall : new ArrayList<>(walls)) {
                    if (fromLine(wall.middle, stompAt, end) <= 1.6) {
                        breakWall(wall, true);
                    }
                }
            }
            return;
        }
        if (after >= CRACK_DELAY + 10) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /** Walls and bridges this near a blow of his break. */
    private void breakNear(Location at, double radius) {
        for (Wall wall : new ArrayList<>(walls)) {
            if (flat(wall.middle, at) <= radius) {
                breakWall(wall, true);
            }
        }
        boolean any = false;
        for (Block cell : new ArrayList<>(bridges.keySet())) {
            Location c = cell.getLocation().add(0.5, 0, 0.5);
            if (flat(c, at) <= radius) {
                thaw(cell);
                any = true;
            }
        }
        if (any) {
            Vfx.own(at, S_CRACK, 1.6f, 0.6f);
        }
    }

    /* ================================================================== the leap (the floes) */

    private void beginLeap(LivingEntity entity, List<Player> fighters) {
        leapCd = LEAP_COOLDOWN;
        // after the one with the most of the party round them
        Player goal = fighters.get(0);
        int best = -1;
        for (Player player : fighters) {
            int near = 0;
            for (Player other : fighters) {
                if (flat(player.getLocation(), other.getLocation()) <= 6.0) {
                    near++;
                }
            }
            if (near > best) {
                best = near;
                goal = player;
            }
        }
        leapFrom = entity.getLocation().clone();
        leapTo = landing(goal.getLocation(), leapFrom);
        if (leapTo == null) {
            endMove(entity);
            return;
        }
        face(entity, leapTo);
        pose("glaiveleap", LEAP_CROUCH + LEAP_FLIGHT + 8);
        tell = instance.guard().rollTell(LEAP_CROUCH + LEAP_FLIGHT);
        Vfx.own(leapFrom, S_TELL, 1.6f, 0.7f);
        cue("leap", "&bHe leaps after you &7· out of where he lands",
                "&bEr springt dir nach &7· raus aus seinem Landeplatz");
    }

    private void tickLeap(LivingEntity entity) {
        if (moveTick < LEAP_CROUCH + LEAP_FLIGHT && moveTick % 2 == 0) {
            beats.ground(leapTo, LEAP_RADIUS, DEEP, LEAP_CROUCH + LEAP_FLIGHT - moveTick <= 8);
        }
        if (moveTick < LEAP_CROUCH) {
            return;
        }
        int f = moveTick - LEAP_CROUCH;
        if (f == 0) {
            Vfx.own(leapFrom, S_LEAP, 2.0f, 0.6f);
            Fx.burst(floor(leapFrom).add(0, 0.2, 0), Fx.Bit.SHARD, RIME, 12, 0.3, 0.45, 20);
        }
        if (f < LEAP_FLIGHT) {
            double share = (f + 1) / (double) LEAP_FLIGHT;
            Location at = leapFrom.clone().add(leapTo.clone().subtract(leapFrom).toVector().multiply(share));
            at.add(0, 4 * share * (1 - share) * LEAP_HEIGHT, 0);
            at.setYaw((float) Math.toDegrees(Math.atan2(-facing.getX(), facing.getZ())));
            instance.runInternalTeleport(() -> entity.teleport(at));
            return;
        }
        if (f == LEAP_FLIGHT) {
            beats.landing(leapTo, LEAP_RADIUS + 0.4, ICE);
            Vfx.own(leapTo, S_LAND, 2.5f, 0.8f);
            double power = Fury.power(instance, instance.scaleDamage(LEAP_POWER));
            for (Player player : arena.fighters()) {
                if (flat(player.getLocation(), leapTo) > LEAP_RADIUS || player.getLocation().getY() - floorY > 3.0) {
                    continue;
                }
                BossHits.peril(player, entity, power);
                if (!Parries.avoided(player)) {
                    beats.wound(player, 1.4);
                    shove(player, leapTo, 0.9, 0.35);
                }
            }
            breakNear(leapTo, LEAP_RADIUS + 1.0);
            Rubble.crater(instance.getPlugin(), arena, leapTo, LEAP_CRATER, floorY, Rubble.ICE, 18);
            Openings.open(entity, 26);
        }
        if (f >= LEAP_FLIGHT + 14) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /** Where he lands near {@code goal}: a cell of whole floor two to five blocks short of it, on his side. */
    private Location landing(Location goal, Location from) {
        World world = goal.getWorld();
        Vector back = from.toVector().subtract(goal.toVector()).setY(0);
        if (back.lengthSquared() < 1.0E-4) {
            back = new Vector(1, 0, 0);
        }
        back.normalize();
        for (double out = 3.0; out <= 6.0; out += 1.0) {
            for (int turn = 0; turn < 12; turn++) {
                double a = Math.toRadians((turn % 2 == 0 ? 1 : -1) * (turn / 2) * 25.0);
                Vector dir = new Vector(back.getX() * Math.cos(a) - back.getZ() * Math.sin(a), 0,
                        back.getX() * Math.sin(a) + back.getZ() * Math.cos(a));
                int x = (int) Math.floor(goal.getX() + dir.getX() * out);
                int z = (int) Math.floor(goal.getZ() + dir.getZ() * out);
                if (wholeFloor(world, x, z)) {
                    return new Location(world, x + 0.5, floorY, z + 0.5);
                }
            }
        }
        return null;
    }

    /* ================================================================== the thaw: his armour bursts (60 %) */

    private void beginBurst(LivingEntity entity) {
        burst = true;
        burstTick = 0;
        if (move != Move.NONE) {
            endMove(entity);
        }
        hold(entity);
        pose(null, 0);
        pose("stagger", BURST_AT);
        Vfx.own(entity.getLocation(), S_TURN, 2.5f, 0.8f);
    }

    private void tickBurst(LivingEntity entity) {
        int t = burstTick++;
        if (t == BURST_AT) {
            pose("burst", 30);
            Location heart = entity.getLocation().add(0, 3.0, 0);
            Vfx.own(heart, S_BURST, 2.5f, 0.6f);
            if (body != null) {
                body.shed("rime", 26);
            }
            beats.turning(heart, 4.0, RIME);
            Fx.burst(heart, Fx.Bit.SHARD, RIME, 40, 0.55, 0.7, 30);
            double power = Fury.power(instance, instance.scaleDamage(BURST_POWER));
            for (Player player : arena.fighters()) {
                if (flat(player.getLocation(), entity.getLocation()) > BURST_RADIUS) {
                    continue;
                }
                BossHits.peril(player, entity, power);
                shove(player, entity.getLocation(), 1.0, 0.4);
            }
            // every wall of ice falls with his armour
            int n = 0;
            for (Wall wall : new ArrayList<>(walls)) {
                breakWall(wall, n++ < 4);
            }
            cue("thaw", "&bHis armour of ice bursts &7· he is faster now",
                    "&bSein Eispanzer birst &7· er ist jetzt schneller");
        }
        if (t == BURST_AT + 30) {
            roar(entity, 36);
        }
        if (t >= BURST_TICKS) {
            burstTick = -1;
            breath = 16;
            pose(null, 0);
            free(entity);
        }
    }

    /* ================================================================== the floes: the lake breaks (30 %) */

    private void beginBreak(LivingEntity entity) {
        broken = true;
        breakTick = 0;
        if (move != Move.NONE) {
            endMove(entity);
        }
        hold(entity);
        pose(null, 0);
        pose("impale", BREAK_IMPACT + 30);
        Vfx.own(entity.getLocation(), S_TELL, 2.0f, 0.5f);
    }

    private void tickBreak(LivingEntity entity) {
        int t = breakTick++;
        int seams = arena.marks("seam").size();
        if (t == BREAK_IMPACT) {
            Location at = floor(entity.getLocation());
            Vfx.own(at, S_IMPALE, 2.5f, 0.7f);
            beats.landing(at, 5.0, ICE);
            Fx.crack(at.clone().add(0, 0.06, 0), DEEP, 8.0, 80);
            cue("floes", "&bThe lake breaks &7· from floe to floe; whoever falls in is set back",
                    "&bDer See bricht &7· von Scholle zu Scholle; wer hineinfällt, wird zurückgesetzt");
        }
        int i = (t - BREAK_FIRST) / BREAK_EVERY;
        if (t >= BREAK_FIRST && (t - BREAK_FIRST) % BREAK_EVERY == 0 && i < seams) {
            Location at = arena.act("floe_break", i);
            if (at != null) {
                Fx.crack(at.clone().add(0, 0.06, 0), DEEP, 3.5, 60);
                Fx.fountain(at.clone().add(0, 0.2, 0), Fx.Bit.SHARD, RIME, 14, 0.4, 0.5, 22);
            }
        }
        int done = BREAK_FIRST + seams * BREAK_EVERY;
        if (t == done + 4) {
            // if the ice went from under him, he stands on the nearest floe
            setBack(entity);
            roar(entity, 34);
        }
        if (t >= done + 40) {
            breakTick = -1;
            breath = 20;
            leapCd = 20;
            pose(null, 0);
            free(entity);
        }
    }

    /* ================================================================== the black water */

    /** Whoever went into the water is set back on the nearest floe, at a price. */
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
                Vfx.own(player.getLocation(), S_SPLASH, 1.4f, 0.7f);
            }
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
        for (int r = 1; r <= 10; r++) {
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

    /** A cell a body can stand on: solid floor under it (no water, no wall), room over it. */
    private boolean wholeFloor(World world, int x, int z) {
        int fy = (int) Math.floor(floorY);
        Block under = world.getBlockAt(x, fy - 1, z);
        if (!under.getType().isSolid() || wallCells.containsKey(under)) {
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

    /** A cell a wall of ice may stand in: whole floor under it. */
    private boolean standable(World world, int x, int z) {
        int fy = (int) Math.floor(floorY);
        Block under = world.getBlockAt(x, fy - 1, z);
        return under.getType().isSolid() && !wallCells.containsKey(under);
    }

    /* ================================================================== the end */

    private boolean tickDeath() {
        int t = deathTick++;
        LivingEntity entity = instance.getEntity();
        Location at = entity != null && entity.isValid() ? entity.getLocation() : deathAt;
        if (t == DEATH_KNEEL) {
            // down on one knee, the glaive across it, and the cold takes him
            pose("glaivekneel", 120);
        }
        if (t == DEATH_FREEZE) {
            Vfx.own(at, S_FREEZE, 2.0f, 0.6f);
            mendLake();
        }
        if (t > DEATH_FREEZE && t <= DEATH_FREEZE + 64 && (t - DEATH_FREEZE) % 16 == 0) {
            freezeOver(at, (t - DEATH_FREEZE) / 16 - 1);
            Fx.rise(at.clone().add(0, 1.0, 0), Fx.Bit.MOTE, RIME, 12, 1.6, 0.4, 40);
        }
        if (t == DEATH_GATE && arena != null) {
            arena.act("gate_open", 0);
        }
        if (t == DEATH_GATE + 12) {
            beats.ending(at.clone().add(0, 2.4, 0), 3.0, 2);
        }
        if (t >= DEATH_TICKS) {
            stopListening();
            dropBody();
            return true;
        }
        return false;
    }

    /** The lake freezes over again: every broken seam is mended, every bridge stays. */
    private void mendLake() {
        bridges.clear();
        if (arena == null) {
            return;
        }
        int seams = arena.marks("seam").size();
        for (int i = 0; i < seams; i++) {
            arena.act("floe_mend", i);
        }
    }

    /** One course of the ice that closes over him where he kneels (course 0 the lowest). */
    private void freezeOver(Location at, int course) {
        if (arena == null || !arena.real() || course < 0 || course > 3) {
            return;
        }
        Location gate = arena.mark("gate");
        if (gate != null && flat(gate, at) < MOUND_CLEAR) {
            return;
        }
        World world = at.getWorld();
        int fy = (int) Math.floor(floorY);
        int cx = at.getBlockX();
        int cz = at.getBlockZ();
        int reach = course >= 3 ? 0 : 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                Block cell = world.getBlockAt(cx + dx, fy + course, cz + dz);
                if (cell.getType().isAir()) {
                    cell.setType(course == 3 || (dx == 0 && dz == 0) ? Material.BLUE_ICE : Material.PACKED_ICE, false);
                    mound.add(cell);
                }
            }
        }
        Vfx.own(at, S_CRACK, 1.4f, 1.2f + course * 0.1f);
    }

    /* ================================================================== blows on the walls */

    /** Players break walls of ice with their blows: a swing that lands on a wall's block counts one. */
    private final class Blows implements Listener {

        private final Map<UUID, Integer> last = new HashMap<>();

        @EventHandler(priority = EventPriority.MONITOR)
        public void onSwing(PlayerAnimationEvent event) {
            if (event.getAnimationType() != PlayerAnimationType.ARM_SWING || walls.isEmpty()) {
                return;
            }
            Player player = event.getPlayer();
            LivingEntity entity = instance.getEntity();
            if (entity == null || player.getWorld() != entity.getWorld()) {
                return;
            }
            Integer before = last.get(player.getUniqueId());
            if (before != null && clock - before < 5) {
                return;
            }
            RayTraceResult hit = player.rayTraceBlocks(4.8);
            Block block = hit == null ? null : hit.getHitBlock();
            Wall wall = block == null ? null : wallCells.get(block);
            if (wall == null) {
                return;
            }
            last.put(player.getUniqueId(), clock);
            wall.hits++;
            Location on = hit.getHitPosition().toLocation(block.getWorld());
            Vfx.own(on, S_WALL_HIT, 0.9f, 1.2f + 0.12f * wall.hits);
            Fx.burst(on, Fx.Bit.SHARD, RIME, 5, 0.22, 0.32, 14);
            if (wall.hits >= WALL_HITS) {
                breakWall(wall, true);
            }
        }
    }

    private void stopListening() {
        if (blows != null) {
            HandlerList.unregisterAll(blows);
            blows = null;
        }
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
        Vfx.own(at, S_STEP, 1.6f, 0.7f);
        Fx.shock(floor(at).add(0, 0.08, 0), ICE, 0.3, 1.8, 8);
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

    /** Walks again after a move; on the floes he never walks (he leaps). */
    private void free(LivingEntity entity) {
        if (entity.isValid() && entity instanceof Mob mob && !instance.guard().broken() && stage() < 2) {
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

    private Location floor(Location at) {
        Location out = at.clone();
        out.setY(floorY);
        return out;
    }

    private static boolean near(Location at, int x, int z, double reach) {
        double dx = at.getX() - (x + 0.5);
        double dz = at.getZ() - (z + 0.5);
        return dx * dx + dz * dz <= reach * reach;
    }

    private static double flat(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Degrees {@code to} lies to the left of where it faces (negative: to the right), seen from {@code from}. */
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

    /** Everything a move had standing: tells, icicles, cracks. The walls and the broken lake stay. */
    private void clearFight() {
        beats.clear();
        if (tell != null) {
            tell.remove();
            tell = null;
        }
        dropIcicles();
        cracks.clear();
        drops.clear();
        move = Move.NONE;
    }
}
