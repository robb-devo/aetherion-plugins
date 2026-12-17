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
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Sentinel, boss of the Warden's Prison (Floor 1 of the Deep): the prison's last door, walking. A jailer of
 * riveted iron with a cell door for a chest and a key as long as a man.
 *
 * <p><b>Arrival.</b> The Counting Hall is empty. The lamps go out a row at a time towards the far gate, the gate
 * lifts, it steps out of the dark with only its keyhole lit, the gate drops behind it and the rows light again.
 *
 * <p><b>The count (100 to 50 %).</b> Key Slam: the key comes down in front of it (yellow "!", parry or step out)
 * and a ring runs outward along the floor (jump it). Chain Sweep: the chain on its left arm goes low through half
 * the hall around it (red "!!", jump it or be out of reach). Lockdown: the lines in the floor are drawn, then bars
 * shoot up along them and stand for a while. Roll Call: it reads a name and Shackled climb out of the floor grates.
 *
 * <p><b>Lockdown (from 50 %).</b> It tears cages down from the vault: each crashes where its shadow falls and stays
 * as cover. Half the lamp rows stay dark. Everything comes faster.
 *
 * <p><b>The hall breaks (2026-12-17, Robb after his and Nicki's run: the Sentinel was "lächerlich", nobody broke the
 * arena, and with a revolver from afar no boss knew what to do).</b> Every Key Slam leaves a crater of rubble and
 * breaks the pillars beside it. Whoever keeps their distance gets the Ramming Charge: it lowers its head, a lane
 * burns on the floor, and it runs the lane through everything, pillars included, until it crashes into a wall
 * and tears a piece out of it, where it stands dazed for a moment.
 *
 * <p><b>The end.</b> It sinks to its knees and the cell door in its chest swings open. The light behind the bars
 * goes out. The cell is empty.
 *
 * <p>The arena's blocks and props belong to the run; every change to them is an act asked of it
 * ({@link DeepArena#act}). Spawned outside a run it fights with the key and the chain alone.
 */
public final class SentinelScript implements BossScript {

    public static final String ID = "dungeon_sentinel";
    static final String BODY = "mob_f1_sentinel";
    private static final String NAME = "&7&lThe Sentinel";
    /** The name on his card and notes for German clients (AetherionDungeons floors.yml {@code german}). */
    private static final String NAME_DE = "&7&lDer Wächter";

    /* ---- numbers of the fight (strengths are BossHits powers, not hit points) ---- */
    private static final int[] BREATH = {24, 16};

    private static final int[] SLAM_COOLDOWN = {105, 75};
    private static final int[] SLAM_WINDUP = {24, 20};
    private static final double SLAM_RANGE = 9.0;
    private static final double SLAM_AHEAD = 2.6;
    private static final double SLAM_RADIUS = 3.6;
    private static final double SLAM_POWER = 44;
    private static final double RING_POWER = 22;
    private static final double RING_SPEED = 0.55;
    private static final double RING_END = 14.0;
    private static final int SLAM_STUCK = 30;
    private static final double PILLAR_REACH = 7.0;
    private static final double PILLAR_RADIUS = 2.8;
    private static final double PILLAR_POWER = 22;

    private static final int[] SWEEP_COOLDOWN = {130, 100};
    private static final int SWEEP_TICKS = 36;
    private static final int SWEEP_FROM = 22;
    private static final int SWEEP_TO = 28;
    private static final double SWEEP_RANGE = 6.5;
    private static final double SWEEP_RADIUS = 7.0;
    private static final double SWEEP_HALF = 100.0;
    private static final double SWEEP_POWER = 30;
    private static final float CHAIN_SCALE = 1.5f;

    private static final int[] LOCK_COOLDOWN = {320, 240};
    private static final int[] LOCK_WINDUP = {34, 28};
    private static final int[] LOCK_LINES = {3, 4};
    private static final int[] LOCK_STAND = {110, 140};
    private static final double LOCK_NEAR = 3.2;
    private static final double LOCK_HALF = 0.95;
    private static final double LOCK_CLEAR = 1.8;
    private static final double LOCK_POWER = 30;

    private static final int[] ROLL_COOLDOWN = {480, 380};
    private static final int ROLL_READ = 30;
    private static final int ROLL_TICKS = 50;

    private static final int CAGE_COOLDOWN = 340;

    /* Ramming Charge: against whoever keeps away (farther than CHARGE_WHEN) */
    private static final int[] CHARGE_COOLDOWN = {170, 120};
    private static final int[] CHARGE_WINDUP = {22, 18};
    private static final double CHARGE_WHEN = 9.5;
    private static final double CHARGE_SPEED = 1.15;
    private static final double CHARGE_MAX = 38.0;
    private static final double CHARGE_HALF = 1.6;
    private static final double CHARGE_POWER = 52;
    private static final double CHARGE_CRASH_POWER = 36;
    private static final double CHARGE_CRASH_RADIUS = 3.4;
    private static final int CHARGE_DAZE = 34;
    private static final double SLAM_CRATER = 2.6;
    private static final int CAGE_TELL = 30;
    private static final int CAGE_TICKS = 44;
    private static final int CAGES_AT_TURN = 4;
    private static final double CAGE_RADIUS = 2.0;
    private static final double CAGE_POWER = 40;

    private static final int ARRIVE_GATE = 56;
    private static final int ARRIVE_WALK = 90;
    private static final int ARRIVE_STAND = 160;
    private static final int ARRIVE_END = 204;
    private static final int TURN_TICKS = 110;
    private static final int DEATH_TICKS = 170;

    /** Above the floor by this much a player is in the air: a ring or the chain passes under. */
    private static final double JUMPED = 0.42;

    private static final Color IRON = Color.fromRGB(0xC9B27A);
    private static final Color RUST = Color.fromRGB(0xD0562E);
    private static final Beats.Look LOOK = new Beats.Look(IRON, Color.fromRGB(0xFFF3D6), RUST,
            Fx.Bit.SHARD, Fx.Bit.SPARK, Fx.Mark.SHOCK, null, 1f, null, 1f, null, 1f, null, 1f);

    /* ---- sounds: stand-ins from the pack until the Sentinel's own are recorded (docs/dungeons/SOUNDS.md) ---- */
    private static final String S_STEP = "boss.troll.stomp";
    private static final String S_ROAR = "boss.troll.arrive";
    private static final String S_TELL = "boss.telegraph";
    private static final String S_SLAM = "boss.warden.smash";
    private static final String S_RING = "boss.impact";
    private static final String S_CHAIN_OUT = "hook.shoot";
    private static final String S_CHAIN = "boss.warden.cyclone";
    private static final String S_BARS = "boss.warden.verdict";
    private static final String S_READ = "tut.bell_toll";
    private static final String S_TURN = "boss.phase_turn";
    private static final String S_TEAR = "hook.pull";
    private static final String S_DEATH = "boss.warden.death";
    private static final String S_HINGE = "mine.shaft_gate";
    private static final String S_EMPTY = "exile.shade_death";

    private enum Move { NONE, SLAM, SWEEP, LOCKDOWN, ROLLCALL, CAGES, CHARGE }

    private final BossInstance instance;
    private final Beats beats = new Beats(LOOK);
    private final Set<UUID> struck = new HashSet<>();
    private final Set<Move> cued = new HashSet<>();

    private DeepArena arena;
    private BossBody body;
    private boolean bound;
    private double floorY;

    private int arriveTick = -1;
    private Location arriveFrom;
    private Location arriveTo;
    private int turnTick = -1;
    private boolean turned;
    private int deathTick = -1;
    private Location deathAt;

    private Move move = Move.NONE;
    private int moveTick;
    private int breath = 60;
    private int slamCd = 60;
    private int sweepCd = 120;
    private int lockCd = 200;
    private int rollCd = 320;
    private int cageCd = 160;
    private int chargeCd = 80;
    private boolean reeling;
    private Vector chargeWay;
    private Location chargeFrom;
    private double chargeRun;
    private int chargeCrash = -1;

    private Location slamAt;
    private Vector facing = new Vector(0, 0, 1);
    private BossTells.Tell tell;
    private Fx.Ring ring;
    private double ringRadius = -1;
    private final List<ItemDisplay> chain = new ArrayList<>();

    private final List<Integer> lockLines = new ArrayList<>();
    private final List<Integer> barsUp = new ArrayList<>();
    private int barsDownIn = -1;
    private final List<Integer> rollGrates = new ArrayList<>();
    private final List<Integer> cageFalls = new ArrayList<>();
    private boolean[] cageDown = new boolean[0];
    private boolean[] pillarDown = new boolean[0];
    private final Set<Integer> darkRows = new HashSet<>();

    public SentinelScript(BossInstance instance) {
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
        dropBody();
        body = BossBody.dress(instance.getPlugin(), entity, BODY);
        if (!fresh) {
            return;
        }
        cageDown = new boolean[arena.marks("cage").size()];
        pillarDown = new boolean[arena.marks("pillar").size()];
        Location stand = arena.mark("boss");
        floorY = stand != null ? stand.getY() : entity.getLocation().getY();
        List<Player> fighters = arena.fighters();
        int party = arena.partySize(fighters.isEmpty() ? null : fighters.get(0));
        instance.applyCustomScale(party, 1.0 + DeepArena.PARTY_HEALTH * (party - 1),
                1.0 + DeepArena.PARTY_DAMAGE * (party - 1));
        if (stand != null && arena.mark("boss_from") != null) {
            beginArrival(entity, stand);
        } else {
            roar(entity, 30);
            card();
        }
    }

    @Override
    public boolean tick() {
        beats.tick();
        tickBody();
        if (deathTick >= 0) {
            return tickDeath();
        }
        LivingEntity entity = instance.getEntity();
        if (entity == null || !entity.isValid() || arena == null) {
            return false;
        }
        tickBars();
        if (arriveTick >= 0) {
            tickArrival(entity);
            return false;
        }
        if (!turned && late()) {
            beginTurn(entity);
        }
        if (turnTick >= 0) {
            tickTurn(entity);
            return false;
        }
        tickRing(entity);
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
                case SLAM -> tickSlam(entity);
                case SWEEP -> tickSweep(entity);
                case LOCKDOWN -> tickLockdown(entity);
                case ROLLCALL -> tickRollCall(entity);
                case CAGES -> tickCages(entity);
                case CHARGE -> tickCharge(entity);
                default -> endMove(entity);
            }
            return false;
        }
        // between moves it walks by itself; a broken guard or an interlude may have left its legs switched off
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
        turnTick = -1;
        deathAt = entity != null ? entity.getLocation().clone() : instance.getSpawnLocation().clone();
        if (entity != null && entity.isValid()) {
            hold(entity);
            entity.setInvulnerable(true);
        }
        for (int row : new ArrayList<>(darkRows)) {
            lamps(row, true);
        }
        Vfx.own(deathAt, S_DEATH, 2.5f, 0.8f);
        pose(null, 0);
        pose("stagger", 16);
        return true;
    }

    @Override
    public boolean isDying() {
        return deathTick >= 0;
    }

    @Override
    public boolean blocksDamage() {
        return arriveTick >= 0 || turnTick >= 0;
    }

    @Override
    public boolean isArriving() {
        return arriveTick >= 0;
    }

    @Override
    public void abort() {
        clearFight();
        if (arena != null) {
            for (int row : new ArrayList<>(darkRows)) {
                lamps(row, true);
            }
        }
        arriveTick = -1;
        turnTick = -1;
        deathTick = -1;
        dropBody();
    }

    /* ================================================================== arrival */

    private void beginArrival(LivingEntity entity, Location stand) {
        arriveTick = 0;
        arriveTo = stand;
        arriveFrom = arena.mark("boss_from");
        arriveFrom.setYaw(stand.getYaw());
        hold(entity);
        entity.setInvulnerable(true);
        instance.runInternalTeleport(() -> entity.teleport(arriveFrom));
    }

    private void tickArrival(LivingEntity entity) {
        int t = arriveTick++;
        int rows = arena.marks("lamp_row").size();
        // the lamps go out a row at a time, from the party's end of the hall to the gate
        if (t >= 6 && t < ARRIVE_GATE && rows > 0 && (t - 6) % 7 == 0) {
            int row = (t - 6) / 7;
            if (row < rows) {
                lamps(row, false);
            }
        }
        if (t == ARRIVE_GATE) {
            arena.act("gate_open", 0);
        }
        if (t >= ARRIVE_WALK && t < ARRIVE_STAND) {
            double share = (t - ARRIVE_WALK + 1) / (double) (ARRIVE_STAND - ARRIVE_WALK);
            Location at = arriveFrom.clone().add(arriveTo.clone().subtract(arriveFrom).toVector().multiply(share));
            at.setYaw(arriveTo.getYaw());
            instance.runInternalTeleport(() -> entity.teleport(at));
            if ((t - ARRIVE_WALK) % 14 == 0) {
                step(at);
            }
        }
        if (t == ARRIVE_STAND) {
            arena.act("gate_shut", 0);
            roar(entity, 34);
            card();
        }
        // the rows light again, from the one behind it back to the party
        if (t >= ARRIVE_STAND && rows > 0 && (t - ARRIVE_STAND) % 5 == 0) {
            int row = rows - 1 - (t - ARRIVE_STAND) / 5;
            if (row >= 0) {
                lamps(row, true);
            }
        }
        if (t >= ARRIVE_END) {
            arriveTick = -1;
            for (int row : new ArrayList<>(darkRows)) {
                lamps(row, true);
            }
            entity.setInvulnerable(false);
            free(entity);
        }
    }

    private void card() {
        Title.Times times = Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2400), Duration.ofMillis(900));
        for (Player player : arena.fighters()) {
            String epithet = AetherServices.german(player) ? "Die letzte Tür" : "The Last Door";
            HudStage.title(player, Title.title(TextUtil.component(name(player)), TextUtil.component("&7" + epithet), times));
        }
    }

    private static String name(Player player) {
        return AetherServices.german(player) ? NAME_DE : NAME;
    }

    /* ================================================================== choosing */

    private boolean late() {
        BossPhase phase = instance.getCurrentPhase();
        return phase != null && phase.getHealthPercent() < 100;
    }

    private int stage() {
        return late() ? 1 : 0;
    }

    private void cool() {
        slamCd = Math.max(0, slamCd - 1);
        sweepCd = Math.max(0, sweepCd - 1);
        lockCd = Math.max(0, lockCd - 1);
        rollCd = Math.max(0, rollCd - 1);
        cageCd = Math.max(0, cageCd - 1);
        chargeCd = Math.max(0, chargeCd - 1);
    }

    private void choose(LivingEntity entity) {
        List<Player> fighters = arena.fighters();
        if (fighters.isEmpty()) {
            return;
        }
        Location at = entity.getLocation();
        Player nearest = nearest(fighters, at);
        double gap = flat(nearest.getLocation(), at);
        Player farthest = farthest(fighters, at);
        if (chargeCd == 0 && arena.real() && flat(farthest.getLocation(), at) > CHARGE_WHEN
                && (gap > CHARGE_WHEN || ThreadLocalRandom.current().nextDouble() < 0.6)) {
            // whoever shoots from afar is run down first
            move = Move.CHARGE;
            moveTick = 0;
            struck.clear();
            hold(entity);
            beginCharge(entity, gap > CHARGE_WHEN ? nearest : farthest);
            return;
        }
        List<Move> ready = new ArrayList<>();
        if (late() && cageCd == 0 && cagesLeft() > 0) {
            ready.add(Move.CAGES);
        }
        if (rollCd == 0 && !arena.marks("grate").isEmpty()) {
            ready.add(Move.ROLLCALL);
        }
        if (lockCd == 0 && !pickLines(entity, fighters).isEmpty()) {
            ready.add(Move.LOCKDOWN);
        }
        if (sweepCd == 0 && gap <= SWEEP_RANGE) {
            ready.add(Move.SWEEP);
        }
        if (slamCd == 0 && gap <= SLAM_RANGE) {
            ready.add(Move.SLAM);
        }
        if (ready.isEmpty()) {
            return;
        }
        Move next = ready.get(ThreadLocalRandom.current().nextInt(ready.size()));
        move = next;
        moveTick = 0;
        struck.clear();
        hold(entity);
        switch (next) {
            case SLAM -> beginSlam(entity, nearest);
            case SWEEP -> beginSweep(entity, nearest);
            case LOCKDOWN -> beginLockdown(entity, fighters);
            case ROLLCALL -> beginRollCall(entity, fighters);
            case CAGES -> beginCages(entity, fighters, 1 + (fighters.size() > 2 ? 1 : 0));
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
        dropChain();
        free(entity);
    }

    /* ================================================================== Key Slam */

    private void beginSlam(LivingEntity entity, Player target) {
        slamCd = SLAM_COOLDOWN[stage()];
        face(entity, target.getLocation());
        slamAt = floor(entity.getLocation().add(facing.clone().multiply(SLAM_AHEAD)));
        int windup = SLAM_WINDUP[stage()];
        pose("windup", windup - 6);
        tell = instance.guard().parryTell(windup + 1);
        Vfx.own(entity.getLocation(), S_TELL, 1.6f, 0.8f);
    }

    private void tickSlam(LivingEntity entity) {
        int windup = SLAM_WINDUP[stage()];
        int left = windup - moveTick;
        if (left > 0) {
            if (moveTick % 2 == 0) {
                beats.ground(slamAt, SLAM_RADIUS, IRON, left <= 8);
            }
            if (left == 6) {
                pose("slam", 12);
            }
            return;
        }
        if (left == 0) {
            beats.landing(slamAt, SLAM_RADIUS + 0.6);
            Vfx.own(slamAt, S_SLAM, 2.5f, 0.9f);
            double power = Fury.power(instance, instance.scaleDamage(SLAM_POWER));
            for (Player player : arena.fighters()) {
                if (flat(player.getLocation(), slamAt) > SLAM_RADIUS || player.getLocation().getY() - floorY > 3.0) {
                    continue;
                }
                BossHits.hurt(player, entity, power);
                instance.guard().parriedBy(player);
                if (!Parries.avoided(player)) {
                    beats.wound(player, 1.6);
                    shove(player, slamAt, 0.7, 0.32);
                }
            }
            ringRadius = SLAM_RADIUS;
            if (ring != null) {
                ring.end();
            }
            ring = Fx.disc(slamAt.clone().add(0, 0.1, 0), Fx.Mark.RING, IRON, ringRadius);
            struck.clear();
            Rubble.crater(instance.getPlugin(), arena, slamAt, SLAM_CRATER + stage() * 0.6, floorY, Rubble.PRISON, 14);
            breakPillars(entity, slamAt, PILLAR_REACH);
            Openings.open(entity, SLAM_STUCK);
            return;
        }
        if (-left >= SLAM_STUCK) {
            pose(null, 0);
            endMove(entity);
        }
    }

    /** The ring the slam sends along the floor: it runs under whoever is in the air when it passes. */
    private void tickRing(LivingEntity entity) {
        if (ringRadius < 0 || slamAt == null) {
            return;
        }
        ringRadius += RING_SPEED;
        if (ringRadius > RING_END) {
            ringRadius = -1;
            if (ring != null) {
                ring.end();
                ring = null;
            }
            return;
        }
        if (ring != null) {
            int fade = (int) Math.max(128, 255 - (ringRadius / RING_END) * 110);
            ring.pose(ringRadius, 0, fade, 2);
        }
        if (((int) (ringRadius / RING_SPEED)) % 5 == 0) {
            Vfx.own(slamAt, S_RING, 0.9f, 1.5f);
        }
        double power = Fury.power(instance, instance.scaleDamage(RING_POWER));
        for (Player player : arena.fighters()) {
            if (struck.contains(player.getUniqueId())) {
                continue;
            }
            double off = Math.abs(flat(player.getLocation(), slamAt) - ringRadius);
            if (off > 0.6) {
                continue;
            }
            struck.add(player.getUniqueId());
            if (player.getLocation().getY() - floorY >= JUMPED) {
                continue;
            }
            BossHits.peril(player, entity, power);
            if (!Parries.avoided(player)) {
                beats.wound(player, 1.2);
            }
        }
    }

    private void breakPillars(LivingEntity entity, Location near, double reach) {
        List<Location> pillars = arena.marks("pillar");
        for (int i = 0; i < pillars.size() && i < pillarDown.length; i++) {
            // the mark is a corner cell of the 2 x 2 foot; the act answers with the pillar's middle
            if (pillarDown[i] || flat(pillars.get(i), near) > reach) {
                continue;
            }
            Location middle = arena.act("pillar_break", i);
            if (middle == null) {
                continue;
            }
            pillarDown[i] = true;
            beats.blast(middle.clone().add(0, 2.0, 0), 2.4, RUST);
            double power = Fury.power(instance, instance.scaleDamage(PILLAR_POWER));
            for (Player player : arena.fighters()) {
                if (flat(player.getLocation(), middle) <= PILLAR_RADIUS) {
                    BossHits.peril(player, entity, power);
                }
            }
        }
    }

    /* ================================================================== Ramming Charge */

    private void beginCharge(LivingEntity entity, Player target) {
        chargeCd = CHARGE_COOLDOWN[stage()];
        face(entity, target.getLocation());
        chargeWay = facing.clone();
        chargeFrom = floor(entity.getLocation());
        chargeRun = 0;
        chargeCrash = -1;
        int windup = CHARGE_WINDUP[stage()];
        pose("roar", windup);
        tell = instance.guard().rollTell(windup + 1);
        Vfx.own(entity.getLocation(), S_ROAR, 2.5f, 0.6f);
        cue(Move.CHARGE, "&6Ramming Charge &7· out of its lane", "&6Sturmangriff &7· raus aus seiner Bahn");
    }

    private void tickCharge(LivingEntity entity) {
        int windup = CHARGE_WINDUP[stage()];
        if (moveTick < windup) {
            if (moveTick % 2 == 0) {
                beats.lane(chargeFrom, chargeWay, Math.min(CHARGE_MAX, lane(chargeFrom)), CHARGE_HALF, RUST,
                        windup - moveTick <= 8);
            }
            return;
        }
        if (chargeCrash >= 0) {
            if (moveTick - chargeCrash >= CHARGE_DAZE) {
                pose(null, 0);
                endMove(entity);
            }
            return;
        }
        if (moveTick == windup) {
            pose("windup", 60);
        }
        Location at = entity.getLocation();
        Location next = at.clone().add(chargeWay.clone().multiply(CHARGE_SPEED));
        next.setYaw((float) Math.toDegrees(Math.atan2(-chargeWay.getX(), chargeWay.getZ())));
        next.setPitch(0f);
        boolean wall = blocked(next) || chargeRun + CHARGE_SPEED > CHARGE_MAX;
        if (!wall) {
            instance.runInternalTeleport(() -> entity.teleport(next));
            chargeRun += CHARGE_SPEED;
            if (((int) (chargeRun / CHARGE_SPEED)) % 3 == 0) {
                step(next);
            }
            double power = Fury.power(instance, instance.scaleDamage(CHARGE_POWER));
            for (Player player : arena.fighters()) {
                if (struck.contains(player.getUniqueId()) || flat(player.getLocation(), next) > CHARGE_HALF + 0.6
                        || player.getLocation().getY() - floorY > 3.0) {
                    continue;
                }
                struck.add(player.getUniqueId());
                BossHits.peril(player, entity, power);
                if (!Parries.avoided(player)) {
                    beats.wound(player, 1.8);
                    Vector side = new Vector(-chargeWay.getZ(), 0, chargeWay.getX());
                    Vector off = player.getLocation().toVector().subtract(next.toVector());
                    player.setVelocity(side.multiply(off.dot(side) >= 0 ? 1.1 : -1.1)
                            .add(chargeWay.clone().multiply(0.6)).setY(0.55));
                }
            }
            breakPillars(entity, next, 2.6);
            return;
        }
        // the crash: a piece out of the wall, a crater at its feet, a blow round it, and it stands dazed
        chargeCrash = moveTick;
        Location front = floor(at);
        beats.landing(front, CHARGE_CRASH_RADIUS + 0.4, RUST);
        Vfx.own(front, S_SLAM, 3.0f, 0.7f);
        Rubble.bite(instance.getPlugin(), arena, front, chargeWay, floorY, 4, 5, 2, 22);
        Rubble.crater(instance.getPlugin(), arena, front.clone().add(chargeWay.clone().multiply(0.8)), 2.4, floorY,
                Rubble.PRISON, 10);
        breakPillars(entity, front, 4.0);
        double power = Fury.power(instance, instance.scaleDamage(CHARGE_CRASH_POWER));
        for (Player player : arena.fighters()) {
            if (flat(player.getLocation(), front) <= CHARGE_CRASH_RADIUS) {
                BossHits.peril(player, entity, power);
                shove(player, front, 0.8, 0.35);
            }
        }
        pose("stagger", CHARGE_DAZE);
        Openings.open(entity, CHARGE_DAZE);
    }

    /** True when the body cannot go on to {@code at}: a solid block at its knees or chest. */
    private boolean blocked(Location at) {
        for (double up : new double[] {0.6, 1.6, 2.6}) {
            Location probe = at.clone();
            probe.setY(floorY + up);
            if (probe.getBlock().getType().isSolid()) {
                return true;
            }
        }
        // a step off the floor's edge: it stops at the brink
        Location under = at.clone();
        under.setY(floorY - 0.5);
        return !under.getBlock().getType().isSolid();
    }

    /** How far the lane runs from {@code from} before a wall (for the tell). */
    private double lane(Location from) {
        double run = 0;
        Location at = from.clone();
        while (run < CHARGE_MAX) {
            at.add(chargeWay.clone().multiply(CHARGE_SPEED));
            if (blocked(at)) {
                break;
            }
            run += CHARGE_SPEED;
        }
        return Math.max(2.0, run + 1.0);
    }

    /* ================================================================== Chain Sweep */

    private void beginSweep(LivingEntity entity, Player target) {
        sweepCd = SWEEP_COOLDOWN[stage()];
        face(entity, target.getLocation());
        pose("chainsweep", SWEEP_TICKS);
        tell = instance.guard().rollTell(SWEEP_FROM + 3);
        Vfx.own(entity.getLocation(), S_CHAIN_OUT, 1.8f, 0.6f);
        cue(Move.SWEEP, "&6Chain Sweep &7· jump it or get out of reach", "&6Kettenhieb &7· spring drüber oder raus aus der Reichweite");
    }

    private void tickSweep(LivingEntity entity) {
        Location feet = entity.getLocation();
        if (moveTick < SWEEP_FROM) {
            if (moveTick % 2 == 0) {
                beats.cone(floor(feet), facing, SWEEP_RADIUS, SWEEP_HALF, RUST, SWEEP_FROM - moveTick <= 8);
            }
            if (moveTick >= 10) {
                chain(entity, SWEEP_HALF + 18);
            }
            return;
        }
        if (moveTick <= SWEEP_TO) {
            double share = (moveTick - SWEEP_FROM) / (double) (SWEEP_TO - SWEEP_FROM);
            double angle = SWEEP_HALF - share * 2 * SWEEP_HALF;
            chain(entity, angle);
            if (moveTick == SWEEP_FROM) {
                Vfx.own(feet, S_CHAIN, 2.0f, 1.2f);
                beats.cut(floor(feet).add(0, 0.3, 0), facing, SWEEP_RADIUS, SWEEP_HALF, -SWEEP_HALF,
                        SWEEP_TO - SWEEP_FROM, RUST);
            }
            double step = 2 * SWEEP_HALF / (SWEEP_TO - SWEEP_FROM);
            double power = Fury.power(instance, instance.scaleDamage(SWEEP_POWER));
            for (Player player : arena.fighters()) {
                if (struck.contains(player.getUniqueId())) {
                    continue;
                }
                Location l = player.getLocation();
                double gap = flat(l, feet);
                if (gap > SWEEP_RADIUS || gap < 0.2 || Math.abs(bearing(feet, l) - angle) > step * 0.75 + 4) {
                    continue;
                }
                struck.add(player.getUniqueId());
                if (l.getY() - floorY >= JUMPED) {
                    continue;
                }
                BossHits.peril(player, entity, power);
                if (!Parries.avoided(player)) {
                    beats.wound(player, 1.4);
                    Vector side = new Vector(-facing.getZ(), 0, facing.getX());
                    player.setVelocity(side.multiply(0.8).setY(0.3));
                }
            }
            return;
        }
        if (moveTick == SWEEP_TO + 2) {
            dropChain();
        }
        if (moveTick >= SWEEP_TICKS) {
            endMove(entity);
        }
    }

    /** The chain on its left arm, lying {@code degrees} to the left of where it faces (negative: to the right). */
    private void chain(LivingEntity entity, double degrees) {
        ItemStack link = BossBodies.part("mob_f1_chain", "chain");
        if (link == null) {
            return;
        }
        Location hand = body != null && body.alive() ? body.point("chain_l") : null;
        Location from = entity.getLocation();
        from.setY(floorY + 0.35);
        from.setYaw(0);
        from.setPitch(0);
        double start = hand == null ? 1.4 : Math.min(2.0, flat(hand, from));
        double rad = Math.toRadians(degrees);
        // left of the facing is (z, 0, -x) of it
        Vector dir = facing.clone().multiply(Math.cos(rad))
                .add(new Vector(facing.getZ(), 0, -facing.getX()).multiply(Math.sin(rad)));
        // the model is two blocks of links at scale 1: lengths of about three blocks keep the links their shape
        double length = SWEEP_RADIUS - start;
        int pieces = Math.max(1, (int) Math.round(length / (2 * CHAIN_SCALE)));
        double each = length / pieces;
        Quaternionf turn = new Quaternionf().rotateY((float) Math.atan2(dir.getX(), dir.getZ()));
        for (int i = 0; i < pieces; i++) {
            Vector mid = dir.clone().multiply(start + each * (i + 0.5));
            Transformation pose = new Transformation(new Vector3f((float) mid.getX(), 0f, (float) mid.getZ()),
                    turn, new Vector3f(CHAIN_SCALE, CHAIN_SCALE, (float) (each / 2.0)), new Quaternionf());
            if (i < chain.size() && chain.get(i).isValid()) {
                ItemDisplay piece = chain.get(i);
                piece.setInterpolationDelay(0);
                piece.setInterpolationDuration(2);
                piece.setTransformation(pose);
                continue;
            }
            ItemDisplay piece = from.getWorld().spawn(from, ItemDisplay.class, display -> {
                display.setItemStack(link);
                display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                display.setPersistent(false);
                display.setTransformation(pose);
                display.setViewRange(1.4f);
                display.setShadowRadius(0f);
            });
            if (i < chain.size()) {
                chain.set(i, piece);
            } else {
                chain.add(piece);
            }
        }
    }

    private void dropChain() {
        for (ItemDisplay piece : chain) {
            piece.remove();
        }
        chain.clear();
    }

    /* ================================================================== Lockdown */

    /** The lines of the floor worth locking: the ones with somebody near, never one it stands on itself. */
    private List<Integer> pickLines(LivingEntity entity, List<Player> fighters) {
        List<Location> ends = arena.marks("lane");
        List<int[]> scored = new ArrayList<>();
        for (int i = 0; i + 1 < ends.size(); i += 2) {
            int line = i / 2;
            if (barsUp.contains(line) || fromLine(entity.getLocation(), ends.get(i), ends.get(i + 1)) < LOCK_CLEAR) {
                continue;
            }
            double best = Double.MAX_VALUE;
            for (Player player : fighters) {
                best = Math.min(best, fromLine(player.getLocation(), ends.get(i), ends.get(i + 1)));
            }
            if (best <= LOCK_NEAR) {
                scored.add(new int[] {line, (int) Math.round(best * 100)});
            }
        }
        scored.sort(Comparator.comparingInt(a -> a[1]));
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < scored.size() && i < LOCK_LINES[stage()]; i++) {
            out.add(scored.get(i)[0]);
        }
        return out;
    }

    private void beginLockdown(LivingEntity entity, List<Player> fighters) {
        lockCd = LOCK_COOLDOWN[stage()];
        lockLines.clear();
        lockLines.addAll(pickLines(entity, fighters));
        if (lockLines.isEmpty()) {
            endMove(entity);
            return;
        }
        int windup = LOCK_WINDUP[stage()];
        pose("roar", windup);
        tell = instance.guard().rollTell(windup + 1);
        Vfx.own(entity.getLocation(), S_TELL, 1.8f, 0.6f);
        cue(Move.LOCKDOWN, "&6Lockdown &7· off the lines in the floor", "&6Einschluss &7· runter von den Linien im Boden");
    }

    private void tickLockdown(LivingEntity entity) {
        int windup = LOCK_WINDUP[stage()];
        List<Location> ends = arena.marks("lane");
        if (moveTick < windup) {
            if (moveTick % 2 == 0) {
                for (int line : lockLines) {
                    Location a = ends.get(line * 2);
                    Location b = ends.get(line * 2 + 1);
                    Vector along = b.toVector().subtract(a.toVector());
                    beats.lane(floor(a), along, along.length(), LOCK_HALF, RUST, windup - moveTick <= 8);
                }
            }
            return;
        }
        if (moveTick == windup) {
            double power = Fury.power(instance, instance.scaleDamage(LOCK_POWER));
            Vfx.own(entity.getLocation(), S_BARS, 2.5f, 0.8f);
            for (int line : lockLines) {
                Location a = ends.get(line * 2);
                Location b = ends.get(line * 2 + 1);
                for (Player player : arena.fighters()) {
                    Location l = player.getLocation();
                    if (fromLine(l, a, b) > LOCK_HALF || !struck.add(player.getUniqueId())) {
                        continue;
                    }
                    BossHits.peril(player, entity, power);
                    // off the line to the side the player already leans to, so no bar comes up through anybody
                    Vector along = b.toVector().subtract(a.toVector()).setY(0).normalize();
                    Vector side = new Vector(-along.getZ(), 0, along.getX());
                    double lean = l.toVector().subtract(a.toVector()).dot(side);
                    player.setVelocity(side.multiply(lean >= 0 ? 0.55 : -0.55).setY(0.28));
                    if (!Parries.avoided(player)) {
                        beats.wound(player, 1.4);
                    }
                }
            }
            return;
        }
        if (moveTick == windup + 3) {
            // the bars come a breath after the blow: whoever stood on a line is off it by now
            for (int line : lockLines) {
                if (arena.act("bars_up", line) != null) {
                    barsUp.add(line);
                }
            }
            barsDownIn = LOCK_STAND[stage()];
        }
        if (moveTick >= windup + 12) {
            endMove(entity);
        }
    }

    private void tickBars() {
        if (barsDownIn < 0) {
            return;
        }
        if (--barsDownIn <= 0) {
            dropBars();
        }
    }

    private void dropBars() {
        for (int line : barsUp) {
            arena.act("bars_down", line);
        }
        barsUp.clear();
        barsDownIn = -1;
    }

    /* ================================================================== Roll Call */

    private void beginRollCall(LivingEntity entity, List<Player> fighters) {
        rollCd = ROLL_COOLDOWN[stage()];
        Location at = entity.getLocation();
        List<Location> grates = arena.marks("grate");
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < grates.size(); i++) {
            if (flat(grates.get(i), at) >= 4.0) {
                order.add(i);
            }
        }
        // the grates nearest to the party first: the called come up where the living stand
        order.sort(Comparator.comparingDouble(i -> {
            double best = Double.MAX_VALUE;
            for (Player player : fighters) {
                best = Math.min(best, flat(player.getLocation(), grates.get(i)));
            }
            return best;
        }));
        int count = Math.min(order.size(), 2 + (fighters.size() >= 3 ? 1 : 0) + stage());
        rollGrates.clear();
        rollGrates.addAll(order.subList(0, count));
        pose("rollcall", ROLL_READ);
        Vfx.own(at, S_READ, 2.0f, 0.7f);
        Player called = fighters.get(ThreadLocalRandom.current().nextInt(fighters.size()));
        for (Player player : fighters) {
            BossSay.said(player, NAME + "&7: &fPrisoner " + called.getName() + ". &7Step forward.",
                    NAME_DE + "&7: &fGefangener " + called.getName() + ". &7Vortreten.");
        }
    }

    private void tickRollCall(LivingEntity entity) {
        if (moveTick == ROLL_READ) {
            pose(null, 0);
            roar(entity, ROLL_TICKS - ROLL_READ);
            for (int grate : rollGrates) {
                arena.act("roll_call", grate);
            }
        }
        if (moveTick >= ROLL_TICKS) {
            endMove(entity);
        }
    }

    /* ================================================================== cages */

    private int cagesLeft() {
        int left = 0;
        for (boolean down : cageDown) {
            if (!down) {
                left++;
            }
        }
        return left;
    }

    /** The floor under a cage: where its shadow lies and where it will stand. */
    private Location under(int cage) {
        Location hook = arena.marks("cage").get(cage).clone();
        hook.setY(floorY);
        return hook;
    }

    private void pickCages(List<Player> fighters, int count) {
        cageFalls.clear();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < cageDown.length; i++) {
            if (!cageDown[i]) {
                order.add(i);
            }
        }
        order.sort(Comparator.comparingDouble(i -> {
            double best = Double.MAX_VALUE;
            for (Player player : fighters) {
                best = Math.min(best, flat(player.getLocation(), under(i)));
            }
            return best;
        }));
        cageFalls.addAll(order.subList(0, Math.min(count, order.size())));
    }

    private void beginCages(LivingEntity entity, List<Player> fighters, int count) {
        cageCd = CAGE_COOLDOWN;
        pickCages(fighters, count);
        if (cageFalls.isEmpty()) {
            endMove(entity);
            return;
        }
        pose("cross", CAGE_TELL + 6);
        tell = instance.guard().rollTell(CAGE_TELL + 1);
        Vfx.own(entity.getLocation(), S_TEAR, 2.0f, 0.6f);
        cue(Move.CAGES, "&6Cages &7· out of their shadows", "&6Käfige &7· raus aus ihren Schatten");
    }

    private void tickCages(LivingEntity entity) {
        if (moveTick < CAGE_TELL) {
            shadows(CAGE_TELL - moveTick);
            return;
        }
        if (moveTick == CAGE_TELL) {
            dropCages(entity);
        }
        if (moveTick >= CAGE_TICKS) {
            endMove(entity);
        }
    }

    private void shadows(int left) {
        if (left % 2 != 0) {
            return;
        }
        for (int cage : cageFalls) {
            beats.ground(under(cage), CAGE_RADIUS, RUST, left <= 8);
        }
    }

    private void dropCages(LivingEntity entity) {
        double power = Fury.power(instance, instance.scaleDamage(CAGE_POWER));
        for (int cage : cageFalls) {
            if (cage >= cageDown.length || cageDown[cage]) {
                continue;
            }
            cageDown[cage] = true;
            Location rest = arena.act("cage_drop", cage);
            Location at = under(cage);
            beats.landing(at, CAGE_RADIUS + 0.4, RUST);
            if (rest == null) {
                continue;
            }
            for (Player player : arena.fighters()) {
                if (flat(player.getLocation(), at) > CAGE_RADIUS) {
                    continue;
                }
                BossHits.crush(player, entity, power);
                shove(player, at, 0.75, 0.3);
            }
        }
        cageFalls.clear();
    }

    /* ================================================================== the turn at half health */

    private void beginTurn(LivingEntity entity) {
        turned = true;
        turnTick = 0;
        if (move != Move.NONE) {
            endMove(entity);
        }
        ringRadius = -1;
        if (ring != null) {
            ring.end();
            ring = null;
        }
        dropBars();
        hold(entity);
        pose(null, 0);
        pose("stagger", 24);
        Vfx.own(entity.getLocation(), S_TURN, 2.5f, 0.8f);
        cageCd = 160;
    }

    private void tickTurn(LivingEntity entity) {
        int t = turnTick++;
        if (t == 24) {
            pose(null, 0);
            roar(entity, 40);
            beats.turning(entity.getLocation().add(0, 2.4, 0), 4.0, RUST);
            // every second row goes dark and stays dark
            int rows = arena.marks("lamp_row").size();
            for (int row = 1; row < rows; row += 2) {
                lamps(row, false);
            }
            pickCages(arena.fighters(), CAGES_AT_TURN);
            Vfx.own(entity.getLocation(), S_TEAR, 2.5f, 0.5f);
            cue(Move.CAGES, "&6Cages &7· out of their shadows", "&6Käfige &7· raus aus ihren Schatten");
        }
        if (t > 24 && t < 24 + CAGE_TELL + 10) {
            shadows(24 + CAGE_TELL + 10 - t);
        }
        if (t == 24 + CAGE_TELL + 10) {
            pose("cross", 20);
            dropCages(entity);
        }
        if (t >= TURN_TICKS) {
            turnTick = -1;
            breath = 20;
            pose(null, 0);
            free(entity);
        }
    }

    /* ================================================================== the end */

    private boolean tickDeath() {
        int t = deathTick++;
        LivingEntity entity = instance.getEntity();
        Location at = entity != null && entity.isValid() ? entity.getLocation() : deathAt;
        if (t == 16) {
            // down on its knees; the door in its chest swings open over the second half of the clip
            pose("dooropen", 70);
        }
        if (t == 54) {
            Location hinge = body != null && body.alive() ? body.point("door_hinge") : null;
            Vfx.own(hinge != null ? hinge : at, S_HINGE, 1.8f, 1.6f);
        }
        if (t == 92) {
            // the light behind the bars goes out: nobody is in the cell
            if (body != null) {
                body.hide("heart", true);
            }
            Vfx.own(at, S_EMPTY, 1.6f, 0.6f);
        }
        if (t == 112 && body != null) {
            body.hide("eye", true);
            body.shed("key", 14);
        }
        if (t == 120 && arena != null) {
            arena.act("gate_open", 0);
        }
        if (t == 146 && body != null && body.alive()) {
            body.shatter(18);
            beats.ending(at.clone().add(0, 1.6, 0), 3.0, 2);
        }
        if (t >= DEATH_TICKS) {
            dropBody();
            return true;
        }
        return false;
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
        Vfx.own(entity.getLocation(), S_ROAR, 2.5f, 0.7f);
    }

    private void step(Location at) {
        Vfx.own(at, S_STEP, 1.6f, 0.8f);
        Fx.shock(floor(at).add(0, 0.08, 0), IRON, 0.3, 1.6, 8);
    }

    private void lamps(int row, boolean on) {
        if (on ? darkRows.remove(row) : darkRows.add(row)) {
            arena.act(on ? "lamp_row_on" : "lamp_row_off", row);
        }
    }

    private void cue(Move which, String en, String de) {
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

    private Location floor(Location at) {
        Location out = at.clone();
        out.setY(floorY);
        return out;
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

    private static Player farthest(List<Player> players, Location at) {
        Player best = players.get(0);
        double gap = -1;
        for (Player player : players) {
            double d = flat(player.getLocation(), at);
            if (d > gap) {
                gap = d;
                best = player;
            }
        }
        return best;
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

    /** Everything a move had standing: tells, the ring, the chain, the bars. The lamps and cages stay. */
    private void clearFight() {
        beats.clear();
        if (tell != null) {
            tell.remove();
            tell = null;
        }
        if (ring != null) {
            ring.end();
            ring = null;
        }
        ringRadius = -1;
        dropChain();
        if (arena != null) {
            dropBars();
        }
        move = Move.NONE;
    }

}
