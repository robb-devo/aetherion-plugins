package de.aetherion.bossengine.instance.rite;

import de.aetherion.core.api.Vfx;
import de.aetherion.items.hud.WeaponVfx;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

import java.util.function.Supplier;

/**
 * The effect language of the boss fights: the kit the boss weapons draw with (Items' {@code WeaponVfx}: wakes of a
 * swing, cuts, rings over a surface, cracks, seals that stay and turn, comets that ride a projectile, pieces that
 * are thrown), opened to the bosses themselves. Robb on the weapons: "völlig crazy"; on the bosses' own moves:
 * "wirken alt". So a boss now cuts, lands and marks its ground in the same shapes its weapon does.
 *
 * <p>BossEngine also runs where AetherionItems does not (the hub). Nothing here touches an Items class unless that
 * plugin is enabled: every call goes through {@link Kit}, which the JVM only loads on first use behind
 * {@link #ready()}. Without it a ring falls back to Core's own and the rest draws nothing.
 */
public final class Fx {

    /** A round mark (Items {@code WeaponVfx.Seal}, by name). */
    public enum Mark {
        SHOCK, CRACK, PARITY, VERDICT, SWIRL, POP, RING, WAVE
    }

    /** A small piece that is thrown about (Items {@code WeaponVfx.Piece}, by name). */
    public enum Bit {
        COIN, SHARD, SPORE, EMBER, MOTE, HEART, SPARK, POP
    }

    static final Vector UP = new Vector(0, 1, 0);
    private static Boolean items;

    private Fx() {
    }

    /** True where the weapon effect kit can draw. */
    public static boolean ready() {
        Boolean known = items;
        if (known == null) {
            known = Bukkit.getPluginManager().isPluginEnabled("AetherionItems");
            items = known;
        }
        try {
            return known && Kit.ready();
        } catch (LinkageError missing) {
            items = false;
            return false;
        }
    }

    /* ------------------------------------------------------------------ swings and cuts */

    /** The wake of a swing about {@code pivot}: degrees from {@code forward} toward {@code up}. */
    public static void sweep(Location pivot, Vector forward, Vector up, Color color, double radius, double fromDeg,
                             double toDeg, int ticks) {
        if (ready()) {
            Kit.sweep(pivot, forward, up, color, radius, fromDeg, toDeg, ticks);
        }
    }

    /** A level swing round a body: from {@code fromDeg} to {@code toDeg} to its left (counter-clockwise from above). */
    public static void sweepFlat(Location pivot, double yawRad, Color color, double radius, double fromDeg, double toDeg,
                                 int ticks) {
        Vector forward = new Vector(-Math.sin(yawRad), 0, Math.cos(yawRad));
        Vector left = new Vector(Math.cos(yawRad), 0, Math.sin(yawRad));
        sweep(pivot, forward, left, color, radius, fromDeg, toDeg, ticks);
    }

    /** A swing from overhead down in front of a body (an overhead blow). */
    public static void sweepDown(Location pivot, double yawRad, Color color, double radius, int ticks) {
        Vector forward = new Vector(-Math.sin(yawRad), 0, Math.cos(yawRad));
        sweep(pivot, forward, UP, color, radius, 110, -20, ticks);
    }

    public static void gash(Location at, Color color, double length, float rollDeg, int ticks) {
        if (ready()) {
            Kit.gash(at, color, length, rollDeg, ticks);
        }
    }

    /* ------------------------------------------------------------------ rings, seals, cracks */

    /** A ring running over the floor. */
    public static void shock(Location centre, Color color, double from, double to, int ticks) {
        shock(centre, UP, color, from, to, ticks);
    }

    public static void shock(Location centre, Vector normal, Color color, double from, double to, int ticks) {
        if (ready()) {
            Kit.shock(centre, normal, color, from, to, ticks);
        } else {
            Vfx.wave(centre, color, to, ticks);
        }
    }

    /** A round mark run from one radius to another on the floor. */
    public static void seal(Location centre, Mark mark, Color color, double from, double to, int ticks) {
        seal(centre, UP, mark, color, from, to, ticks);
    }

    public static void seal(Location centre, Vector normal, Mark mark, Color color, double from, double to, int ticks) {
        if (ready()) {
            Kit.seal(centre, normal, mark, color, from, to, ticks);
        } else {
            Vfx.ring(centre, color, to, ticks);
        }
    }

    public static void crack(Location ground, Color color, double radius, int ticks) {
        if (ready()) {
            Kit.crack(ground, color, radius, ticks);
        }
    }

    /** A mark that faces every viewer: pops in, holds, shrinks away. */
    public static void stamp(Location at, Mark mark, Color color, double radius, int ticks) {
        if (ready()) {
            Kit.stamp(at, mark, color, radius, ticks);
        }
    }

    /** A mark that stays over a foe and runs down like a clock. */
    public static void mark(Entity target, double height, Mark mark, Color color, double radius, int ticks) {
        if (ready() && target != null) {
            Kit.mark(target, height, mark, color, radius, ticks);
        }
    }

    /* ------------------------------------------------------------------ trails and comets */

    /** One length of a ribbon behind something that moves. */
    public static void trail(Location from, Location to, Color color, double width, int ticks) {
        if (ready() && from != null && to != null && from.getWorld() == to.getWorld()) {
            Kit.trail(from, to, color, width, ticks);
        }
    }

    /** A comet riding an entity; never null. */
    public static Tail comet(Entity vehicle, Vector heading, Color color, double length, double width) {
        return new Tail(ready() && vehicle != null ? Kit.comet(vehicle, heading, color, length, width) : null);
    }

    /** See {@link #comet}. */
    public static final class Tail {
        private final Object comet;

        private Tail(Object comet) {
            this.comet = comet;
        }

        public void aim(Vector heading) {
            if (comet != null) {
                Kit.aim(comet, heading);
            }
        }

        public void end() {
            if (comet != null) {
                Kit.end(comet);
            }
        }
    }

    /* ------------------------------------------------------------------ pieces */

    public static void fling(Location at, Bit bit, Color color, int count, Vector dir, double cone, double speed,
                             double gravity, double size, int ticks) {
        if (ready()) {
            Kit.fling(at, bit, color, count, dir, cone, speed, gravity, size, ticks);
        }
    }

    /** Pieces that burst out of a point in every direction and fall. */
    public static void burst(Location at, Bit bit, Color color, int count, double speed, double size, int ticks) {
        fling(at, bit, color, count, UP, 1.0, speed, 0.03, size, ticks);
    }

    /** Pieces thrown up out of the floor like a fountain. */
    public static void fountain(Location at, Bit bit, Color color, int count, double speed, double size, int ticks) {
        fling(at, bit, color, count, UP, 0.35, speed, 0.045, size, ticks);
    }

    public static void home(Location at, Supplier<Location> home, Bit bit, Color color, int count, double size, int ticks) {
        if (ready()) {
            Kit.home(at, home, bit, color, count, size, ticks);
        }
    }

    public static void converge(Location core, Bit bit, Color color, int count, double radius, double size, int ticks) {
        if (ready()) {
            Kit.converge(core, bit, color, count, radius, size, ticks);
        }
    }

    public static void drift(Location at, Bit bit, Color color, int count, double spread, Vector drift, double size,
                             int ticks) {
        if (ready()) {
            Kit.drift(at, bit, color, count, spread, drift, size, ticks);
        }
    }

    /** Pieces that rise slowly from a spot (embers off a fire, motes off a pool). */
    public static void rise(Location at, Bit bit, Color color, int count, double spread, double size, int ticks) {
        drift(at, bit, color, count, spread, new Vector(0, 0.045, 0), size, ticks);
    }

    /* ------------------------------------------------------------------ marks that stay */

    /** A round mark on the floor that stays and is driven tick by tick; never null. */
    public static Ring disc(Location centre, Mark mark, Color color, double radius) {
        return disc(centre, UP, mark, color, radius, 0.0);
    }

    public static Ring disc(Location centre, Vector normal, Mark mark, Color color, double radius, double lift) {
        return new Ring(ready() ? Kit.disc(centre, normal, mark, color, radius, lift) : null);
    }

    /** See {@link #disc}. It goes by itself ten seconds after it was made; a longer mark is made again. */
    public static final class Ring {
        private final Object disc;

        private Ring(Object disc) {
            this.disc = disc;
        }

        /** Glides to a radius and a turn (radians); opacity 128..255. */
        public void pose(double radius, double angle, int opacity, int ticks) {
            if (disc != null) {
                Kit.pose(disc, radius, angle, opacity, ticks);
            }
        }

        /** Sets radius, turn and opacity (30..255) at once. */
        public void step(double radius, double angle, int opacity) {
            if (disc != null) {
                Kit.step(disc, radius, angle, opacity);
            }
        }

        public void move(Location centre) {
            if (disc != null) {
                Kit.move(disc, centre);
            }
        }

        public void tint(Color color) {
            if (disc != null) {
                Kit.tint(disc, color);
            }
        }

        public void end() {
            if (disc != null) {
                Kit.end(disc);
            }
        }
    }

    /**
     * The ground a blow will land on, in the fight's one language: a rim in the boss's colour with a slow swirl
     * inside it while the blow winds up, the whole of it white for the last beat ("white means move"), gone with the
     * blow. Flat on the floor and never an outline, so it is not seen through the ground.
     */
    public static final class Zone {
        private final Ring rim;
        private final Ring fill;
        private final double radius;
        private Location centre;
        private int age;
        private boolean white;

        Zone(Location centre, double radius, Color color) {
            this.centre = centre.clone();
            this.radius = radius;
            this.fill = disc(centre, UP, Mark.SWIRL, color, radius * 0.2, 0.0);
            this.rim = disc(centre, UP, Mark.RING, color, radius * 0.2, 0.03);
            fill.pose(radius * 0.96, 0.6, 150, 6);
            rim.pose(radius, 0, 255, 6);
        }

        /** Once a tick while the blow winds up: the swirl turns. */
        public void tick() {
            age++;
            if (age > 6 && age % 4 == 0) {
                fill.pose(radius * 0.96, 0.6 + age * 0.09, white ? 255 : 150, 4);
            }
        }

        public void move(Location to) {
            centre = to.clone();
            rim.move(to);
            fill.move(to);
        }

        /** The last beat before the blow: white, and a hand wider. */
        public void flash() {
            if (white) {
                return;
            }
            white = true;
            rim.tint(Color.WHITE);
            fill.tint(Color.WHITE);
            rim.pose(radius * 1.04, 0, 255, 3);
            fill.pose(radius * 0.98, 0.6 + age * 0.09, 255, 3);
        }

        public Location centre() {
            return centre.clone();
        }

        public double radius() {
            return radius;
        }

        public void end() {
            rim.end();
            fill.end();
        }
    }

    public static Zone zone(Location centre, double radius, Color color) {
        return new Zone(centre, radius, color);
    }

    /* ------------------------------------------------------------------ the only place that names an Items class */

    private static final class Kit {

        static boolean ready() {
            return WeaponVfx.ready();
        }

        static void sweep(Location pivot, Vector forward, Vector up, Color color, double radius, double from, double to,
                          int ticks) {
            WeaponVfx.sweep(pivot, forward, up, color, radius, from, to, ticks);
        }

        static void gash(Location at, Color color, double length, float roll, int ticks) {
            WeaponVfx.gash(at, color, length, roll, ticks);
        }

        static void shock(Location centre, Vector normal, Color color, double from, double to, int ticks) {
            WeaponVfx.shock(centre, normal, color, from, to, ticks);
        }

        static void seal(Location centre, Vector normal, Mark mark, Color color, double from, double to, int ticks) {
            WeaponVfx.seal(centre, normal, WeaponVfx.Seal.valueOf(mark.name()), color, from, to, ticks);
        }

        static void crack(Location ground, Color color, double radius, int ticks) {
            WeaponVfx.crack(ground, color, radius, ticks);
        }

        static void stamp(Location at, Mark mark, Color color, double radius, int ticks) {
            WeaponVfx.stamp(at, WeaponVfx.Seal.valueOf(mark.name()), color, radius, ticks);
        }

        static void mark(Entity target, double height, Mark mark, Color color, double radius, int ticks) {
            WeaponVfx.mark(target, height, WeaponVfx.Seal.valueOf(mark.name()), color, radius, ticks);
        }

        static void trail(Location from, Location to, Color color, double width, int ticks) {
            WeaponVfx.trail(from, to, color, width, ticks);
        }

        static Object comet(Entity vehicle, Vector heading, Color color, double length, double width) {
            return WeaponVfx.comet(vehicle, heading, color, length, width);
        }

        static void aim(Object comet, Vector heading) {
            ((WeaponVfx.Comet) comet).aim(heading);
        }

        static void end(Object handle) {
            if (handle instanceof WeaponVfx.Comet comet) {
                comet.end();
            } else if (handle instanceof WeaponVfx.Disc disc) {
                disc.end();
            }
        }

        static void fling(Location at, Bit bit, Color color, int count, Vector dir, double cone, double speed,
                          double gravity, double size, int ticks) {
            WeaponVfx.fling(at, WeaponVfx.Piece.valueOf(bit.name()), color, count, dir, cone, speed, gravity, size, ticks);
        }

        static void home(Location at, Supplier<Location> home, Bit bit, Color color, int count, double size, int ticks) {
            WeaponVfx.home(at, home, WeaponVfx.Piece.valueOf(bit.name()), color, count, size, ticks);
        }

        static void converge(Location core, Bit bit, Color color, int count, double radius, double size, int ticks) {
            WeaponVfx.converge(core, WeaponVfx.Piece.valueOf(bit.name()), color, count, radius, size, ticks);
        }

        static void drift(Location at, Bit bit, Color color, int count, double spread, Vector drift, double size,
                          int ticks) {
            WeaponVfx.drift(at, WeaponVfx.Piece.valueOf(bit.name()), color, count, spread, drift, size, ticks);
        }

        static Object disc(Location centre, Vector normal, Mark mark, Color color, double radius, double lift) {
            return WeaponVfx.disc(centre, normal, WeaponVfx.Seal.valueOf(mark.name()), color, radius, lift);
        }

        static void pose(Object disc, double radius, double angle, int opacity, int ticks) {
            ((WeaponVfx.Disc) disc).pose(radius, angle, opacity, ticks);
        }

        static void step(Object disc, double radius, double angle, int opacity) {
            ((WeaponVfx.Disc) disc).step(radius, angle, opacity);
        }

        static void move(Object disc, Location centre) {
            ((WeaponVfx.Disc) disc).move(centre);
        }

        static void tint(Object disc, Color color) {
            ((WeaponVfx.Disc) disc).tint(color);
        }
    }
}
