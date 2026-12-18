package de.aetherion.dungeons.run.mob;

import de.aetherion.core.api.Vfx;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * How the Deep's monsters move between their moves (Robb 2026-12-18: "die Gegner ein bisschen geiler machen", less
 * stiff, a bit smarter). The vanilla carrier only takes its swing; where it stands is ours:
 * <ul>
 *   <li>melee kinds fan out round their target instead of queueing in a line, step in with a short readable rush
 *       and now and then step back after a blow;</li>
 *   <li>the pack circles, darts in for a bite and peels off again;</li>
 *   <li>ranged kinds and casters keep their distance, strafe, back off when crowded and hop away from a blade;
 *       casters keep a friend between themselves and the target;</li>
 *   <li>a hit on one alarms its room: who stands near turns on the attacker;</li>
 *   <li>a badly hurt monster falls back to its friends once; nobody stands stuck for long.</li>
 * </ul>
 * Every number is {@code tactics.*} in floors.yml. No new monsters, no new damage: blows and moves stay as they are.
 */
public final class Tactics {

    /** The numbers of floors.yml {@code tactics}. */
    public record Spec(boolean on, int think, double engage, double disengage, double slotRadius, double slotSpread,
                       double backstepChance, int backstepTicks,
                       double rushMin, double rushMax, int rushWindup, double rushPush, double rushLift, int rushCooldown,
                       double rushChance,
                       double packOrbit, int packOrbitMin, int packOrbitMax, int packDart, int packRetreat,
                       double packSpeed,
                       double rangedNear, double rangedFar, double rangedKeep, int strafeTicks, double rangedSpeed,
                       double casterNear, double casterFar, double casterKeep, double casterBehind,
                       int dodgeCooldown, double dodgePush, double dodgeLift,
                       double alarmRadius, int alarmTicks, double regroupShare, int regroupTicks,
                       int stuckTicks, double stuckPush, double stuckLift) {

        public static Spec read(ConfigurationSection root) {
            return new Spec(root.getBoolean("tactics.enabled"), Math.max(1, root.getInt("tactics.think-ticks")),
                    root.getDouble("tactics.engage-range"), root.getDouble("tactics.disengage-range"),
                    root.getDouble("tactics.slot-radius"), root.getDouble("tactics.slot-spread-degrees"),
                    root.getDouble("tactics.backstep.chance"), root.getInt("tactics.backstep.ticks"),
                    root.getDouble("tactics.rush.min-range"), root.getDouble("tactics.rush.max-range"),
                    root.getInt("tactics.rush.windup"), root.getDouble("tactics.rush.push"),
                    root.getDouble("tactics.rush.lift"), root.getInt("tactics.rush.cooldown"),
                    root.getDouble("tactics.rush.chance"),
                    root.getDouble("tactics.pack.orbit"), root.getInt("tactics.pack.orbit-min-ticks"),
                    root.getInt("tactics.pack.orbit-max-ticks"), root.getInt("tactics.pack.dart-ticks"),
                    root.getInt("tactics.pack.retreat-ticks"), root.getDouble("tactics.pack.speed"),
                    root.getDouble("tactics.ranged.near"), root.getDouble("tactics.ranged.far"),
                    root.getDouble("tactics.ranged.keep"), root.getInt("tactics.ranged.strafe-ticks"),
                    root.getDouble("tactics.ranged.speed"),
                    root.getDouble("tactics.caster.near"), root.getDouble("tactics.caster.far"),
                    root.getDouble("tactics.caster.keep"), root.getDouble("tactics.caster.behind"),
                    root.getInt("tactics.dodge.cooldown"), root.getDouble("tactics.dodge.push"),
                    root.getDouble("tactics.dodge.lift"),
                    root.getDouble("tactics.alarm.radius"), root.getInt("tactics.alarm.ticks"),
                    root.getDouble("tactics.regroup.health-share"), root.getInt("tactics.regroup.ticks"),
                    root.getInt("tactics.stuck.ticks"), root.getDouble("tactics.stuck.push"),
                    root.getDouble("tactics.stuck.lift"));
        }
    }

    /** Moves that already throw the monster at its target: such kinds need no rush of their own. */
    private static final Set<String> DASHES = Set.of("lunge", "pack_leap", "rush_burst", "hook_drag");

    private final MoveKit kit;
    private final Spec spec;

    public Tactics(MoveKit kit) {
        this.kit = kit;
        this.spec = kit.table.tactics;
    }

    /** At spawn: the carrier no longer picks its own target or wanders off; the run decides both. */
    public static void tame(org.bukkit.entity.Mob mob) {
        try {
            var goals = Bukkit.getMobGoals();
            goals.removeAllGoals(mob, com.destroystokyo.paper.entity.ai.GoalType.TARGET);
            for (var goal : new ArrayList<>(goals.getAllGoals(mob))) {
                String key = goal.getKey().getNamespacedKey().getKey();
                if (key.contains("stroll") || key.contains("panic") || key.contains("avoid") || key.contains("merge")
                        || key.contains("wake_up") || key.contains("look_around") || key.contains("follow_owner")
                        || key.contains("sit") || key.contains("beg") || key.contains("restrict_sun")
                        || key.contains("flee_sun")) {
                    goals.removeGoal(mob, goal);
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // goal keys differ between versions: a carrier that keeps a goal still fights
        }
    }

    // ------------------------------------------------------------------ who to go for

    /** The player a monster goes for: its alarm while that lasts, the pack the weakest near, else the nearest. */
    public Player choose(Monster self, List<Player> living, int age) {
        if (self.alarm != null && age < self.alarmUntil && living.contains(self.alarm)
                && self.alarm.getWorld() == self.mob.getWorld()) {
            return self.alarm;
        }
        self.alarm = null;
        Location at = self.mob.getLocation();
        Player nearest = null;
        double nearestSq = Double.MAX_VALUE;
        Player weakest = null;
        double weakestShare = 2.0;
        for (Player player : living) {
            if (player.getWorld() != at.getWorld()) {
                continue;
            }
            double sq = player.getLocation().distanceSquared(at);
            if (sq < nearestSq) {
                nearestSq = sq;
                nearest = player;
            }
            var max = player.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
            double share = max == null || max.getValue() <= 0 ? 1.0 : player.getHealth() / max.getValue();
            if (sq <= 100.0 && share < weakestShare) {
                weakestShare = share;
                weakest = player;
            }
        }
        if (self.kind.role() == MonsterKind.Role.PACK && weakest != null) {
            return weakest;
        }
        return nearest;
    }

    /** A player hit {@code self}: its room turns on them, and a light monster hops off a blade. */
    public void hurt(Monster self, Entity attacker, List<Monster> all, int age) {
        if (!spec.on() || !(attacker instanceof Player player)) {
            return;
        }
        Location at = self.mob.getLocation();
        double radiusSq = spec.alarmRadius() * spec.alarmRadius();
        for (Monster other : all) {
            if (other.thing || other.room != self.room || !other.alive()) {
                continue;
            }
            if (other == self || other.mob.getLocation().distanceSquared(at) <= radiusSq) {
                other.alarm = player;
                other.alarmUntil = age + spec.alarmTicks();
            }
        }
        MonsterKind.Role role = self.kind.role();
        boolean light = role == MonsterKind.Role.RANGED || role == MonsterKind.Role.CASTER
                || role == MonsterKind.Role.PACK;
        if (light && self.action == null && age >= self.dodgeAt && self.mob.isOnGround()
                && MoveKit.flatSq(player.getLocation(), at) <= 3.5 * 3.5) {
            self.dodgeAt = age + spec.dodgeCooldown();
            Vector away = MoveKit.flat(player.getLocation(), at);
            // back and a little aside, so it is not the same line every time
            Vector side = new Vector(-away.getZ(), 0, away.getX()).multiply(ThreadLocalRandom.current().nextBoolean() ? 0.45 : -0.45);
            Vector push = away.add(side).normalize().multiply(spec.dodgePush());
            self.mob.setVelocity(push.setY(spec.dodgeLift()));
            kit.sounds.at(at, "leap");
            if (role == MonsterKind.Role.PACK) {
                self.mode = Mode.RETREAT;
                self.modeUntil = age + spec.packRetreat();
            }
        }
    }

    /** The monster's plain blow landed. */
    public void struck(Monster self, int age) {
        if (!spec.on()) {
            return;
        }
        MonsterKind.Role role = self.kind.role();
        if (role == MonsterKind.Role.PACK) {
            self.mode = Mode.RETREAT;
            self.modeUntil = age + spec.packRetreat();
        } else if (role == MonsterKind.Role.GRUNT && ThreadLocalRandom.current().nextDouble() < spec.backstepChance()) {
            self.mode = Mode.BACKSTEP;
            self.modeUntil = age + spec.backstepTicks();
        }
    }

    // ------------------------------------------------------------------ where to stand

    enum Mode { NONE, ORBIT, DART, RETREAT, BACKSTEP, REGROUP }

    /** Every tick for a monster that is not in a move; thinks every {@code think-ticks}. */
    public void steer(Monster self, List<Monster> all, int age) {
        Player target = self.target;
        if (!spec.on()) {
            if (self.mob.getTarget() != target) {
                self.mob.setTarget(target);
            }
            return;
        }
        if (target == null) {
            self.mob.setTarget(null);
            return;
        }
        if ((age + self.stagger) % spec.think() != 0) {
            return;
        }
        Location at = self.mob.getLocation();
        Location to = target.getLocation();
        double d = Math.sqrt(MoveKit.flatSq(at, to));
        unstick(self, at, to, d, age);
        if (self.mode == Mode.REGROUP || (self.mode == Mode.NONE && !self.regrouped && self.share() <= spec.regroupShare()
                && self.kind.role() != MonsterKind.Role.BRUTE && !self.kind.warden())) {
            if (regroup(self, all, at, age)) {
                return;
            }
        }
        switch (self.kind.role()) {
            case PACK -> pack(self, all, target, at, to, d, age);
            case RANGED -> keep(self, all, target, at, to, d, spec.rangedNear(), spec.rangedFar(), spec.rangedKeep(), false, age);
            case CASTER -> keep(self, all, target, at, to, d, spec.casterNear(), spec.casterFar(), spec.casterKeep(), true, age);
            default -> melee(self, all, target, at, to, d, age);
        }
    }

    private void melee(Monster self, List<Monster> all, Player target, Location at, Location to, double d, int age) {
        if (self.mode == Mode.BACKSTEP && age < self.modeUntil) {
            walk(self, to.clone().add(MoveKit.flat(to, at).multiply(spec.engage() + 1.8)), 1.1);
            return;
        }
        self.mode = Mode.NONE;
        boolean engaged = self.mob.getTarget() == target;
        if (d <= spec.engage() || (engaged && d <= spec.disengage())) {
            engage(self, target);
            return;
        }
        if (rush(self, target, at, to, d, age)) {
            return;
        }
        // fan out: each one heads for its own place round the target instead of all queueing on one line
        Location slot = slot(self, all, target, to);
        if (slot == null || d < spec.slotRadius() + 0.8) {
            engage(self, target);
            return;
        }
        walk(self, slot, 1.0);
    }

    private void pack(Monster self, List<Monster> all, Player target, Location at, Location to, double d, int age) {
        if (self.mode == Mode.NONE || (self.mode != Mode.DART && age >= self.modeUntil)) {
            if (self.mode == Mode.ORBIT) {
                self.mode = Mode.DART;
                self.modeUntil = age + spec.packDart();
            } else {
                self.mode = Mode.ORBIT;
                ThreadLocalRandom random = ThreadLocalRandom.current();
                self.modeUntil = age + random.nextInt(spec.packOrbitMin(), Math.max(spec.packOrbitMin() + 1, spec.packOrbitMax()));
                self.orbit = random.nextBoolean() ? 1 : -1;
            }
        }
        if (self.mode == Mode.DART && age >= self.modeUntil) {
            self.mode = Mode.RETREAT;
            self.modeUntil = age + spec.packRetreat();
        }
        switch (self.mode) {
            case DART -> engage(self, target);
            case RETREAT -> walk(self, to.clone().add(MoveKit.flat(to, at).multiply(spec.packOrbit() + 1.5)), spec.packSpeed());
            default -> walk(self, around(to, at, spec.packOrbit(), self.orbit * 50.0), spec.packSpeed());
        }
    }

    /**
     * Ranged kinds and casters: stay between {@code near} and {@code far}, strafe while there, back off when crowded
     * (and fight back when there is nowhere to go); a caster stands behind a friend.
     */
    private void keep(Monster self, List<Monster> all, Player target, Location at, Location to, double d, double near,
                      double far, double keep, boolean behindFriend, int age) {
        self.mode = Mode.NONE;
        if (age >= self.strafeFlip) {
            self.orbit = self.orbit >= 0 ? -1 : 1;
            self.strafeFlip = age + spec.strafeTicks() + ThreadLocalRandom.current().nextInt(Math.max(1, spec.strafeTicks() / 2));
        }
        boolean sees = self.mob.hasLineOfSight(target);
        if (d < near) {
            if (self.stuck >= spec.stuckTicks() / 2) {
                engage(self, target);   // cornered: it fights
                return;
            }
            walk(self, to.clone().add(MoveKit.flat(to, at).multiply(keep)), spec.rangedSpeed());
            return;
        }
        if (d > far || !sees) {
            Location spot = behindFriend ? behind(self, all, to) : null;
            walk(self, spot != null ? spot : around(to, at, Math.min(d - 1.0, keep), self.orbit * 25.0), 1.0);
            return;
        }
        Location spot = behindFriend ? behind(self, all, to) : null;
        walk(self, spot != null ? spot : around(to, at, keep, self.orbit * 35.0), 0.9);
    }

    /** Badly hurt: back to the nearest friend of its room, once. Returns false when nobody is there to go to. */
    private boolean regroup(Monster self, List<Monster> all, Location at, int age) {
        if (self.mode != Mode.REGROUP) {
            Monster friend = null;
            double best = Double.MAX_VALUE;
            for (Monster other : all) {
                if (other == self || other.thing || other.room != self.room || !other.alive()) {
                    continue;
                }
                double sq = other.mob.getLocation().distanceSquared(at);
                if (sq > 25.0 && sq < best) {
                    best = sq;
                    friend = other;
                }
            }
            self.regrouped = true;
            if (friend == null) {
                return false;
            }
            self.mode = Mode.REGROUP;
            self.modeUntil = age + spec.regroupTicks();
            self.friend = friend;
        }
        if (age >= self.modeUntil || self.friend == null || !self.friend.alive()
                || self.friend.mob.getLocation().distanceSquared(at) <= 6.0) {
            self.mode = Mode.NONE;
            self.friend = null;
            return false;
        }
        walk(self, self.friend.mob.getLocation(), 1.15);
        return true;
    }

    /** A short, readable step-in: it stops, crouches with a tell, then throws itself the last metres. */
    private boolean rush(Monster self, Player target, Location at, Location to, double d, int age) {
        if (age < self.rushAt || d < spec.rushMin() || d > spec.rushMax() || !self.mob.isOnGround()
                || Math.abs(to.getY() - at.getY()) > 1.5) {
            return false;
        }
        for (String move : self.kind.moves()) {
            if (DASHES.contains(move)) {
                return false;
            }
        }
        self.rushAt = age + spec.rushCooldown();
        if (ThreadLocalRandom.current().nextDouble() >= spec.rushChance() || !self.mob.hasLineOfSight(target)) {
            return false;
        }
        self.mob.setTarget(null);
        kit.hold(self, true);
        Vector dir = MoveKit.flat(at, to);
        self.mob.setRotation(MoveKit.yaw(dir), 0f);
        Location ground = at.clone().add(0, 0.1, 0);
        Vfx.streak(ground, ground.clone().add(dir.clone().multiply(Math.min(d, spec.rushMax()))), Vfx.BLOOD, 0.35,
                spec.rushWindup());
        int windup = Math.max(1, spec.rushWindup());
        self.action = new Move.Action() {
            int t;

            @Override
            public boolean tick() {
                t++;
                if (t < windup) {
                    return true;
                }
                // aim again at the moment it goes: a player who stepped aside is still where it looks
                Vector now = MoveKit.flat(self.mob.getLocation(), target.getLocation());
                self.mob.setVelocity(now.multiply(spec.rushPush()).setY(spec.rushLift()));
                kit.sounds.at(self.mob.getLocation(), "leap");
                return false;
            }
        };
        return true;
    }

    private void unstick(Monster self, Location at, Location to, double d, int age) {
        boolean still = self.lastSpot != null && self.lastSpot.getWorld() == at.getWorld()
                && self.lastSpot.distanceSquared(at) < 0.04;
        self.stuck = still && d > spec.engage() ? self.stuck + spec.think() : 0;
        self.lastSpot = at.clone();
        if (self.stuck >= spec.stuckTicks() && self.mob.isOnGround() && age >= self.rushAt) {
            self.stuck = 0;
            Vector dir = MoveKit.flat(at, to);
            Vector side = new Vector(-dir.getZ(), 0, dir.getX()).multiply(ThreadLocalRandom.current().nextBoolean() ? 0.6 : -0.6);
            self.mob.setVelocity(dir.add(side).normalize().multiply(spec.stuckPush()).setY(spec.stuckLift()));
            self.mob.getPathfinder().stopPathfinding();
        }
    }

    // ------------------------------------------------------------------ shapes

    private void engage(Monster self, Player target) {
        if (self.mob.getTarget() != target) {
            self.mob.setTarget(target);
        }
    }

    private void walk(Monster self, Location spot, double speed) {
        if (self.mob.getTarget() != null) {
            self.mob.setTarget(null);
        }
        if (!self.mob.getPathfinder().moveTo(spot, speed)) {
            // nowhere to go from here: it fights instead of standing
            self.mob.setTarget(self.target);
        }
    }

    /** The spot {@code radius} from {@code centre}, on the side of {@code from}, turned by {@code degrees}. */
    static Location around(Location centre, Location from, double radius, double degrees) {
        double bearing = Math.atan2(from.getZ() - centre.getZ(), from.getX() - centre.getX()) + Math.toRadians(degrees);
        return centre.clone().add(Math.cos(bearing) * radius, 0, Math.sin(bearing) * radius);
    }

    /**
     * The fanned-out places round a target for {@code n} melee monsters standing at {@code bearings} (radians from the
     * target): spread evenly by {@code spreadDeg} (never more than a full circle) round their mean side, each one
     * given the place nearest the order it already stands in. Returns the bearing per monster.
     */
    static double[] fan(double[] bearings, double spreadDeg) {
        int n = bearings.length;
        double[] out = new double[n];
        if (n == 0) {
            return out;
        }
        double sx = 0;
        double sz = 0;
        for (double b : bearings) {
            sx += Math.cos(b);
            sz += Math.sin(b);
        }
        double mean = Math.atan2(sz, sx);
        double step = Math.toRadians(Math.min(spreadDeg, 360.0 / n));
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, Comparator.comparingDouble(i -> wrap(bearings[i] - mean)));
        for (int rank = 0; rank < n; rank++) {
            out[order[rank]] = mean + (rank - (n - 1) / 2.0) * step;
        }
        return out;
    }

    private static double wrap(double angle) {
        return Math.atan2(Math.sin(angle), Math.cos(angle));
    }

    private Location slot(Monster self, List<Monster> all, Player target, Location to) {
        List<Monster> mates = new ArrayList<>();
        for (Monster other : all) {
            MonsterKind.Role role = other.kind.role();
            if (!other.thing && other.alive() && other.target == target && role != MonsterKind.Role.RANGED
                    && role != MonsterKind.Role.CASTER && role != MonsterKind.Role.PACK) {
                mates.add(other);
            }
        }
        if (mates.size() < 2 || !mates.contains(self)) {
            return null;
        }
        double[] bearings = new double[mates.size()];
        for (int i = 0; i < bearings.length; i++) {
            Location m = mates.get(i).mob.getLocation();
            bearings[i] = Math.atan2(m.getZ() - to.getZ(), m.getX() - to.getX());
        }
        double mine = fan(bearings, spec.slotSpread())[mates.indexOf(self)];
        return to.clone().add(Math.cos(mine) * spec.slotRadius(), 0, Math.sin(mine) * spec.slotRadius());
    }

    /** For a caster: a spot behind the friend nearest to it, seen from the target. */
    private Location behind(Monster self, List<Monster> all, Location to) {
        Monster best = null;
        double bestSq = 100.0;
        Location at = self.mob.getLocation();
        for (Monster other : all) {
            MonsterKind.Role role = other.kind.role();
            if (other == self || other.thing || !other.alive() || other.room != self.room
                    || role == MonsterKind.Role.CASTER || role == MonsterKind.Role.RANGED) {
                continue;
            }
            double sq = other.mob.getLocation().distanceSquared(at);
            if (sq < bestSq) {
                bestSq = sq;
                best = other;
            }
        }
        if (best == null) {
            return null;
        }
        Location friend = best.mob.getLocation();
        return friend.clone().add(MoveKit.flat(to, friend).multiply(spec.casterBehind()));
    }
}
