package de.aetherion.items.hud;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * The effect kit of the boss weapons: what a weapon does in the air, drawn in our own display language and never
 * with a particle. It rides on {@link DisplayVfx} (same font, same cap, same clean-up) and adds the shapes a weapon
 * needs that a boss telegraph does not: the wake of a swing that turns through its arc in the plane of the swing,
 * a cut that opens across a body, an impact ring on any surface, cracks in the floor, a comet that rides a
 * projectile, and pieces (coins, splinters, spores, embers) that are thrown, fall, rise or fly home.
 *
 * <p>How things fade here: the game glides a text display's opacity between two values as signed bytes, so a
 * glide from the bright half (128..255) into the dim half (below 128) runs the wrong way round and flickers. So
 * every glide stays in the bright half ({@link #HALF}), and the last of a fade is set in steps with no glide
 * ({@link #step}); most shapes also thin or shrink as they go, which carries the fade.
 *
 * <p>The art is {@code AetherionItems/tools/gen_weapon_fx_art.py} (glyphs E520 and up). Everything is tinted by the
 * caller, full bright, never saved, and gone after at most ten seconds. Every call is a no-op while the renderer
 * is not up, so a weapon never has to ask.
 */
public final class WeaponVfx {

    /** A small piece that is thrown about. */
    public enum Piece {
        COIN(''), SHARD(''), SPORE(''), EMBER(''), MOTE(''), HEART(''),
        SPARK(''), POP('');

        final char glyph;

        Piece(char glyph) {
            this.glyph = glyph;
        }
    }

    /** A round mark: {@code reach} is the radius of its art in blocks at scale 1. */
    public enum Seal {
        SHOCK('', 0.28f), CRACK('', 0.37f), PARITY('', 0.29f), VERDICT('', 0.36f),
        SWIRL('', 0.39f), POP('', 0.33f), RING('', 0.37f), WAVE('', 0.36f);

        final char glyph;
        final float reach;

        Seal(char glyph, float reach) {
            this.glyph = glyph;
            this.reach = reach;
        }
    }

    private static final char CLEAVE = '';
    private static final char CLEAVE_BACK = '';
    private static final char GASH = '';
    private static final char STREAK = '';
    private static final char BEAM = '';
    /** The cleave's cutting edge, in blocks from its pivot at scale 1, and how far its head leads the glyph's x axis. */
    static final float CLEAVE_REACH = 0.376f;
    static final float CLEAVE_LEAD = 75f;
    private static final float GASH_LENGTH = 3.2f;
    private static final float BEAM_LENGTH = 12.8f;
    private static final float STREAK_LENGTH = 6.4f;
    /** Where the comet's head sits on the streak glyph, from its centre, as a share of the glyph's length. */
    private static final float STREAK_HEAD = (476f - 256f) / 512f;
    private static final float GLYPH = DisplayVfx.GLYPH;
    private static final float CENTRE_Y = DisplayVfx.CENTRE_Y;
    private static final Vector3f UP = new Vector3f(0, 1, 0);
    /** The dimmest a display may glide to; see the class comment. */
    private static final byte HALF = (byte) 128;
    private static final byte FULL = (byte) 255;
    /** The dim steps a fade ends on, set without a glide. */
    private static final byte DIM = (byte) 78;

    private static DisplayVfx host;

    private WeaponVfx() {
    }

    /** The renderer the kit draws through; {@code null} switches the kit off (plugin disable). */
    public static void install(DisplayVfx renderer) {
        host = renderer;
    }

    public static boolean ready() {
        return host != null;
    }

    /** One line for the start-up log: the kit is in place and how many glyphs of the pack font it draws with. */
    public static String proof() {
        return "Weapon effects: " + (ready() ? "kit ready" : "no renderer") + ", " + glyphs().chars().distinct().count()
                + " glyphs of the font aetherion:vfx, the six boss weapons draw no particles";
    }

    /** Every glyph the kit draws (the pack font must hold them all; WeaponVfxTest checks). */
    static String glyphs() {
        StringBuilder all = new StringBuilder().append(CLEAVE).append(CLEAVE_BACK).append(GASH).append(STREAK).append(BEAM);
        for (Piece piece : Piece.values()) {
            all.append(piece.glyph);
        }
        for (Seal seal : Seal.values()) {
            all.append(seal.glyph);
        }
        return all.toString();
    }

    /* ------------------------------------------------------------------------------------------ swings and cuts */

    /**
     * The wake of a swing. The blade turns about {@code pivot} in the plane of {@code forward} and {@code up},
     * {@code radius} blocks out; angles are degrees from {@code forward} toward {@code up}. The bright head of the
     * wake runs from {@code fromDeg} to {@code toDeg} in {@code ticks} ticks, then the wake thins out and is gone.
     */
    public static void sweep(Location pivot, Vector forward, Vector up, Color color, double radius,
                             double fromDeg, double toDeg, int ticks) {
        DisplayVfx h = host;
        if (h == null || pivot == null || pivot.getWorld() == null) {
            return;
        }
        Vector3f f = unit(forward, new Vector3f(0, 0, 1));
        Vector3f u = new Vector3f((float) up.getX(), (float) up.getY(), (float) up.getZ());
        u.sub(new Vector3f(f).mul(u.dot(f)));
        if (u.lengthSquared() < 1.0e-6f) {
            u = Math.abs(f.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(UP).sub(new Vector3f(f).mul(f.y));
        }
        u.normalize();
        int life = Math.max(2, Math.min(20, ticks));
        float turn = toDeg >= fromDeg ? 1f : -1f;
        float k = (float) Math.max(0.3, radius) / CLEAVE_REACH;
        Vector3f fwd = f;
        Vector3f upv = u;
        TextDisplay front = h.spawn(pivot, CLEAVE, color, Display.Billboard.FIXED,
                cleaveAt(fwd, upv, turn, (float) fromDeg, k * 0.8f, false), 2.0f);
        TextDisplay back = h.spawn(pivot, CLEAVE_BACK, color, Display.Billboard.FIXED,
                cleaveAt(fwd, upv, turn, (float) fromDeg, k * 0.8f, true), 2.0f);
        if (front == null || back == null) {
            h.kill(front);
            h.kill(back);
            return;
        }
        // one step a tick: a turn is only exact when the centre is put back on the pivot at every step
        for (int t = 1; t <= life + 3; t++) {
            int step = t;
            h.later(t, () -> {
                float p = Math.min(1f, step / (float) life);
                float eased = 1f - (1f - p) * (1f - p);
                float head = (float) (fromDeg + (toDeg - fromDeg) * eased) + (step > life ? turn * 4f * (step - life) : 0f);
                float size = k * (0.8f + 0.2f * p);
                int over = step - life;
                if (over >= 3) {
                    step(front, cleaveAt(fwd, upv, turn, head, size, false), DIM);
                    step(back, cleaveAt(fwd, upv, turn, head, size, true), DIM);
                    return;
                }
                byte opacity = over == 1 ? (byte) 196 : over == 2 ? HALF : FULL;
                pose(front, cleaveAt(fwd, upv, turn, head, size, false), opacity, 1);
                pose(back, cleaveAt(fwd, upv, turn, head, size, true), opacity, 1);
            });
        }
        h.later(life + 4, () -> {
            h.kill(front);
            h.kill(back);
        });
    }

    static Transformation cleaveAt(Vector3f f, Vector3f u, float turn, float headDeg, float scale, boolean back) {
        double phi = Math.toRadians(headDeg - turn * CLEAVE_LEAD);
        float c = (float) Math.cos(phi);
        float s = (float) Math.sin(phi);
        Vector3f x = new Vector3f(f).mul(c).add(new Vector3f(u).mul(s));
        Vector3f y = new Vector3f(f).mul(-s).add(new Vector3f(u).mul(c)).mul(turn);
        if (back) {
            x.negate();
        }
        return plane(frame(x, y), new Vector3f(), scale, scale);
    }

    /**
     * A cut across a body: a lens that snaps open along its line, glows, closes and is gone. It faces every viewer;
     * {@code rollDeg} turns the line of the cut (0 lies level).
     */
    public static void gash(Location at, Color color, double length, float rollDeg, int ticks) {
        DisplayVfx h = host;
        if (h == null || at == null || at.getWorld() == null) {
            return;
        }
        int life = Math.max(5, Math.min(30, ticks));
        float sx = (float) Math.max(0.3, length) / GASH_LENGTH;
        Quaternionf roll = new Quaternionf().rotateZ((float) Math.toRadians(rollDeg));
        TextDisplay d = h.spawn(at, GASH, color, Display.Billboard.CENTER, rolled(roll, sx * 0.15f, sx * 1.2f), 2.0f);
        if (d == null) {
            return;
        }
        h.later(1, () -> pose(d, rolled(roll, sx, sx), FULL, 2));
        h.later(life - 4, () -> pose(d, rolled(roll, sx * 1.1f, sx * 0.16f), HALF, 3));
        h.later(life - 1, () -> step(d, rolled(roll, sx * 1.12f, sx * 0.1f), DIM));
        h.later(life, () -> h.kill(d));
    }

    /* ------------------------------------------------------------------------------------------ impacts */

    /**
     * A ring running over a surface: from {@code from} to {@code to} blocks radius in {@code ticks} ticks, in the
     * plane that faces {@code normal} (straight up for a floor). Drawn on both sides unless it lies on a floor.
     */
    public static void shock(Location centre, Vector normal, Color color, double from, double to, int ticks) {
        seal(centre, normal, Seal.SHOCK, color, from, to, ticks);
    }

    /** Any round mark run from one radius to another in the plane facing {@code normal}; it fades over its last half. */
    public static void seal(Location centre, Vector normal, Seal seal, Color color, double from, double to, int ticks) {
        DisplayVfx h = host;
        if (h == null || centre == null || centre.getWorld() == null) {
            return;
        }
        int life = Math.max(4, Math.min(100, ticks));
        Vector3f n = unit(normal, new Vector3f(UP));
        // lying on a floor nobody sees it from below: one side is enough
        boolean floor = n.y > 0.9f && centre.isChunkLoaded()
                && centre.clone().subtract(0, 0.3, 0).getBlock().getType().isSolid();
        float spin = (float) (ThreadLocalRandom.current().nextDouble() * Math.PI * 2);
        float a = (float) Math.max(0.05, from) / seal.reach;
        float b = (float) Math.max(0.05, to) / seal.reach;
        Vector3f lift = new Vector3f(n).mul(0.04f);
        for (int side = 0; side < (floor ? 1 : 2); side++) {
            Quaternionf q = facing(side == 0 ? n : new Vector3f(n).negate(), spin);
            TextDisplay d = h.spawn(centre, seal.glyph, color, Display.Billboard.FIXED, plane(q, lift, a, a), 2.0f);
            if (d == null) {
                return;
            }
            // fast out of the middle, slower and fading toward the rim
            int half = Math.max(1, life / 2);
            float midScale = a + (b - a) * 0.62f;
            float last = midScale + (b - midScale) * 0.94f;
            h.later(1, () -> pose(d, plane(q, lift, midScale, midScale), FULL, half));
            h.later(1 + half, () -> pose(d, plane(q, lift, last, last), HALF, Math.max(1, life - half - 2)));
            h.later(life - 1, () -> step(d, plane(q, lift, b, b), DIM));
            h.later(life, () -> h.kill(d));
        }
    }

    /** Cracks on the floor under a heavy landing: they snap open, stay, and fade over their last ten ticks. */
    public static void crack(Location ground, Color color, double radius, int ticks) {
        crack(ground, null, color, radius, ticks);
    }

    /** Cracks on any surface: {@code normal} looks out of it (straight up for a floor). */
    public static void crack(Location at, Vector normal, Color color, double radius, int ticks) {
        DisplayVfx h = host;
        if (h == null || at == null || at.getWorld() == null) {
            return;
        }
        int life = Math.max(12, Math.min(120, ticks));
        float s = (float) Math.max(0.3, radius) / Seal.CRACK.reach;
        Vector3f n = unit(normal, new Vector3f(UP));
        Quaternionf q = facing(n, (float) (ThreadLocalRandom.current().nextDouble() * Math.PI * 2));
        Vector3f lift = new Vector3f(n).mul(0.03f);
        TextDisplay d = h.spawn(at, Seal.CRACK.glyph, color, Display.Billboard.FIXED, plane(q, lift, s * 0.35f, s * 0.35f), 2.0f);
        if (d == null) {
            return;
        }
        h.later(1, () -> pose(d, plane(q, lift, s, s), FULL, 2));
        h.later(life - 10, () -> pose(d, plane(q, lift, s * 1.03f, s * 1.03f), HALF, 7));
        h.later(life - 3, () -> step(d, plane(q, lift, s * 1.03f, s * 1.03f), DIM));
        h.later(life - 1, () -> step(d, plane(q, lift, s * 1.03f, s * 1.03f), (byte) 42));
        h.later(life, () -> h.kill(d));
    }

    /**
     * A mark that faces every viewer (over a foe's head, on a chest): pops in a little too big, settles, holds and
     * shrinks away.
     */
    public static void stamp(Location at, Seal seal, Color color, double radius, int ticks) {
        DisplayVfx h = host;
        if (h == null || at == null || at.getWorld() == null) {
            return;
        }
        int life = Math.max(6, Math.min(100, ticks));
        float s = (float) Math.max(0.1, radius) / seal.reach;
        Quaternionf none = new Quaternionf();
        TextDisplay d = h.spawn(at, seal.glyph, color, Display.Billboard.CENTER, rolled(none, s * 0.3f, s * 0.3f), 2.0f);
        if (d == null) {
            return;
        }
        h.later(1, () -> pose(d, rolled(none, s * 1.18f, s * 1.18f), FULL, 2));
        h.later(3, () -> pose(d, rolled(none, s, s), FULL, 2));
        h.later(life - 3, () -> pose(d, rolled(none, s * 0.2f, s * 0.2f), HALF, 3));
        h.later(life, () -> h.kill(d));
    }

    /**
     * A mark that stays with a foe: it hangs {@code height} blocks over the foe's feet, faces every viewer, follows
     * the foe for {@code ticks} ticks and runs down like a clock (it shrinks to a third while its time runs out).
     */
    public static void mark(Entity target, double height, Seal seal, Color color, double radius, int ticks) {
        DisplayVfx h = host;
        if (h == null || target == null || !target.isValid()) {
            return;
        }
        int life = Math.max(6, Math.min(100, ticks));
        float s = (float) Math.max(0.1, radius) / seal.reach;
        Quaternionf none = new Quaternionf();
        TextDisplay d = h.spawn(target.getLocation().add(0, height, 0), seal.glyph, color, Display.Billboard.CENTER,
                rolled(none, s * 0.3f, s * 0.3f), 2.0f);
        if (d == null) {
            return;
        }
        d.setTeleportDuration(2);
        h.later(1, () -> pose(d, rolled(none, s * 1.18f, s * 1.18f), FULL, 2));
        h.later(3, () -> pose(d, rolled(none, s * 0.35f, s * 0.35f), FULL, Math.max(1, life - 3)));
        for (int t = 2; t < life; t += 2) {
            h.later(t, () -> {
                if (d.isValid() && target.isValid() && target.getWorld() == d.getWorld()) {
                    d.teleport(target.getLocation().add(0, height, 0));
                }
            });
        }
        h.later(life, () -> h.kill(d));
    }

    /* ------------------------------------------------------------------------------------------ trails */

    /**
     * One length of a ribbon behind something that moves: full width at once, thinning to nothing over
     * {@code ticks} ticks. Lengths drawn tick after tick from the last spot to the new one make the ribbon.
     */
    public static void trail(Location from, Location to, Color color, double width, int ticks) {
        DisplayVfx h = host;
        if (h == null || from == null || to == null || from.getWorld() == null || from.getWorld() != to.getWorld()) {
            return;
        }
        Vector3f path = new Vector3f((float) (to.getX() - from.getX()), (float) (to.getY() - from.getY()),
                (float) (to.getZ() - from.getZ()));
        float dist = path.length();
        if (dist < 0.05f || dist > 64f) {
            return;
        }
        int life = Math.max(3, Math.min(40, ticks));
        Vector3f d = new Vector3f(path).normalize();
        Vector3f mid = new Vector3f(path).mul(0.5f);
        // a little longer than the gap, so two lengths overlap and the ribbon has no seam
        float sx = (dist + (float) width * 0.5f) / BEAM_LENGTH;
        float sy = (float) Math.max(0.04, width) / GLYPH * 1.6f;
        for (Vector3f n : around(d)) {
            Quaternionf q = DisplayVfx.basis(d, n);
            TextDisplay b = h.spawn(from, BEAM, color, Display.Billboard.FIXED, plane(q, mid, sx, sy), 1.5f);
            if (b == null) {
                return;
            }
            h.later(1, () -> pose(b, plane(q, mid, sx, sy * 0.06f), HALF, life - 1));
            h.later(life, () -> h.kill(b));
        }
    }

    /**
     * A comet that rides an entity (an arrow, a thrown axe): its head sits on the entity, its tail lies behind it
     * along the way it flies. The rider is carried by the client, so it never lags behind. Call {@link Comet#aim}
     * when the heading changes and {@link Comet#end} when the flight is over.
     */
    public static Comet comet(Entity vehicle, Vector heading, Color color, double length, double width) {
        DisplayVfx h = host;
        Comet comet = new Comet(vehicle, (float) Math.max(0.5, length), (float) Math.max(0.05, width));
        if (h == null || vehicle == null || !vehicle.isValid()) {
            return comet;
        }
        Vector3f d = unit(heading, new Vector3f(0, 0, 1));
        Vector3f[] normals = around(d);
        for (Vector3f n : normals) {
            TextDisplay s = h.spawn(vehicle.getLocation(), STREAK, color, Display.Billboard.FIXED,
                    comet.at(d, n, 0.25f), 2.5f);
            if (s == null) {
                break;
            }
            comet.planes.add(s);
            try {
                vehicle.addPassenger(s);
            } catch (Throwable ignored) {
                // it stays where it was drawn and ends with the flight
            }
        }
        h.later(1, () -> comet.grow(d));
        return comet;
    }

    /** See {@link #comet}. Safe to use when nothing could be drawn. */
    public static final class Comet {
        private final Entity vehicle;
        private final float length;
        private final float width;
        private final List<TextDisplay> planes = new ArrayList<>(4);
        private boolean ended;

        private Comet(Entity vehicle, float length, float width) {
            this.vehicle = vehicle;
            this.length = length;
            this.width = width;
        }

        private Transformation at(Vector3f d, Vector3f n, float grown) {
            float sx = length * grown / (STREAK_LENGTH * (0.5f + STREAK_HEAD));
            float sy = width / (GLYPH * 0.8f);
            Quaternionf q = DisplayVfx.basis(d, n);
            // the head on the rider's spot: a rider sits on top of what it rides, so come down by that height
            Vector3f centre = new Vector3f(d).mul(-STREAK_HEAD * STREAK_LENGTH * sx);
            centre.y -= vehicle == null ? 0f : (float) vehicle.getHeight() * 0.5f;
            return plane(q, centre, sx, sy);
        }

        private void grow(Vector3f d) {
            Vector3f[] normals = around(d);
            for (int i = 0; i < planes.size(); i++) {
                pose(planes.get(i), at(d, normals[i], 1f), FULL, 3);
            }
        }

        /** Turn the tail to lie behind the new heading. */
        public void aim(Vector heading) {
            if (ended || planes.isEmpty() || heading == null || heading.lengthSquared() < 1.0e-6) {
                return;
            }
            Vector3f d = unit(heading, new Vector3f(0, 0, 1));
            Vector3f[] normals = around(d);
            for (int i = 0; i < planes.size(); i++) {
                pose(planes.get(i), at(d, normals[i], 1f), FULL, 1);
            }
        }

        /** The flight is over: the tail runs out in three ticks. */
        public void end() {
            if (ended) {
                return;
            }
            ended = true;
            DisplayVfx h = host;
            for (TextDisplay s : planes) {
                if (!s.isValid()) {
                    continue;
                }
                if (h == null) {
                    s.remove();
                    continue;
                }
                Transformation now = s.getTransformation();
                pose(s, new Transformation(now.getTranslation(), now.getLeftRotation(),
                        new Vector3f(now.getScale().x * 0.2f, now.getScale().y * 0.2f, 1f), now.getRightRotation()), HALF, 3);
                h.later(3, () -> h.kill(s));
            }
            planes.clear();
        }
    }

    /* ------------------------------------------------------------------------------------------ pieces */

    /**
     * Pieces thrown from a point: {@code count} of them leave along {@code dir} (spread by {@code cone}, 0 a straight
     * line, 1 any way at all) at {@code speed} blocks a tick, are pulled down by {@code gravity} blocks a tick
     * squared (negative lets them rise), tumble, shrink and are gone after {@code ticks} ticks.
     */
    public static void fling(Location at, Piece piece, Color color, int count, Vector dir, double cone, double speed,
                             double gravity, double size, int ticks) {
        DisplayVfx h = host;
        if (h == null || at == null || at.getWorld() == null) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int life = Math.max(4, Math.min(59, ticks));
        int leg = Math.max(1, life / 3);
        Vector3f d = unit(dir, new Vector3f(UP));
        for (int i = 0; i < Math.min(14, count); i++) {
            Vector3f v = new Vector3f(d).mul((float) (1.0 - cone))
                    .add(new Vector3f((float) rng.nextGaussian(), (float) rng.nextGaussian(), (float) rng.nextGaussian())
                            .mul((float) cone * 0.7f));
            if (v.lengthSquared() < 1.0e-5f) {
                v.set(d);
            }
            v.normalize().mul((float) (speed * (0.6 + rng.nextDouble() * 0.8)));
            float s = (float) (size * (0.75 + rng.nextDouble() * 0.5)) / GLYPH;
            float roll = (float) (rng.nextDouble() * Math.PI * 2);
            float spin = (float) ((rng.nextBoolean() ? 1 : -1) * (1.2 + rng.nextDouble() * 1.6));
            TextDisplay p = h.spawn(at, piece.glyph, color, Display.Billboard.CENTER,
                    rolled(new Quaternionf().rotateZ(roll), s * 0.6f, s * 0.6f), 1.5f);
            if (p == null) {
                return;
            }
            p.setTeleportDuration(leg);
            Vector3f vel = v;
            for (int k = 1; k <= 3; k++) {
                int tick = 1 + (k - 1) * leg;
                float t = k * leg;
                Location to = at.clone().add(vel.x * t, vel.y * t - 0.5 * gravity * t * t, vel.z * t);
                float turn = roll + spin * k;
                float shrink = k == 3 ? 0.25f : 1f - 0.2f * k;
                byte opacity = k == 3 ? HALF : FULL;
                h.later(tick, () -> {
                    if (!p.isValid()) {
                        return;
                    }
                    p.teleport(to);
                    pose(p, rolled(new Quaternionf().rotateZ(turn), s * shrink, s * shrink), opacity, leg);
                });
            }
            h.later(1 + 3L * leg, () -> h.kill(p));
        }
    }

    /**
     * Pieces that spill from a point and then fly home: they scatter for four ticks, then every one glides to
     * wherever {@code home} is at that moment and is gone on arrival ({@code ticks} ticks in all).
     */
    public static void home(Location at, Supplier<Location> home, Piece piece, Color color, int count, double size,
                            int ticks) {
        DisplayVfx h = host;
        if (h == null || at == null || at.getWorld() == null || home == null) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int life = Math.max(8, Math.min(59, ticks));
        for (int i = 0; i < Math.min(12, count); i++) {
            float s = (float) (size * (0.8 + rng.nextDouble() * 0.4)) / GLYPH;
            float roll = (float) (rng.nextDouble() * Math.PI * 2);
            TextDisplay p = h.spawn(at, piece.glyph, color, Display.Billboard.CENTER,
                    rolled(new Quaternionf().rotateZ(roll), s * 0.4f, s * 0.4f), 2.0f);
            if (p == null) {
                return;
            }
            int wait = i % 3;
            p.setTeleportDuration(4);
            Location out = at.clone().add(rng.nextGaussian() * 0.45, 0.35 + rng.nextDouble() * 0.6, rng.nextGaussian() * 0.45);
            h.later(1 + wait, () -> {
                if (p.isValid()) {
                    p.teleport(out);
                    pose(p, rolled(new Quaternionf().rotateZ(roll + 1.4f), s, s), FULL, 4);
                }
            });
            int flight = Math.max(3, life - 6 - wait);
            h.later(6 + wait, () -> {
                Location to = home.get();
                if (!p.isValid() || to == null || to.getWorld() != p.getWorld()) {
                    h.kill(p);
                    return;
                }
                p.setTeleportDuration(flight);
                // the duration has to reach the client before the move does: one tick apart
                h.later(1, () -> {
                    if (p.isValid()) {
                        p.teleport(to);
                        pose(p, rolled(new Quaternionf().rotateZ(roll + 4.2f), s * 0.55f, s * 0.55f), FULL, flight);
                    }
                });
                h.later(1 + flight, () -> h.kill(p));
            });
        }
    }

    /** Pieces drawn in from a shell of {@code radius} blocks to its middle, shrinking as they fall in. */
    public static void converge(Location core, Piece piece, Color color, int count, double radius, double size, int ticks) {
        DisplayVfx h = host;
        if (h == null || core == null || core.getWorld() == null) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int life = Math.max(3, Math.min(59, ticks));
        for (int i = 0; i < Math.min(12, count); i++) {
            Vector3f off = new Vector3f((float) rng.nextGaussian(), (float) rng.nextGaussian() * 0.6f, (float) rng.nextGaussian());
            if (off.lengthSquared() < 1.0e-4f) {
                off.set(1, 0, 0);
            }
            off.normalize().mul((float) (radius * (0.7 + rng.nextDouble() * 0.5)));
            Location from = core.clone().add(off.x, off.y, off.z);
            float s = (float) (size * (0.8 + rng.nextDouble() * 0.5)) / GLYPH;
            TextDisplay p = h.spawn(from, piece.glyph, color, Display.Billboard.CENTER, rolled(new Quaternionf(), s, s), 1.5f);
            if (p == null) {
                return;
            }
            p.setTeleportDuration(life);
            h.later(1, () -> {
                if (p.isValid()) {
                    p.teleport(core);
                    pose(p, rolled(new Quaternionf().rotateZ(2.5f), s * 0.2f, s * 0.2f), FULL, life);
                }
            });
            h.later(1 + life, () -> h.kill(p));
        }
    }

    /**
     * Pieces that drift: each starts within {@code spread} blocks of {@code at}, wanders along {@code drift} (up for
     * spores and hearts, down for falling dust) and fades over its last third.
     */
    public static void drift(Location at, Piece piece, Color color, int count, double spread, Vector drift, double size,
                             int ticks) {
        DisplayVfx h = host;
        if (h == null || at == null || at.getWorld() == null) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int life = Math.max(6, Math.min(59, ticks));
        Vector way = drift == null ? new Vector(0, 0.6, 0) : drift;
        for (int i = 0; i < Math.min(12, count); i++) {
            Location from = at.clone().add(rng.nextGaussian() * spread, rng.nextGaussian() * spread * 0.6, rng.nextGaussian() * spread);
            float s = (float) (size * (0.7 + rng.nextDouble() * 0.6)) / GLYPH;
            float roll = (float) (rng.nextDouble() * 0.8 - 0.4);
            TextDisplay p = h.spawn(from, piece.glyph, color, Display.Billboard.CENTER,
                    rolled(new Quaternionf().rotateZ(roll), s * 0.3f, s * 0.3f), 1.5f);
            if (p == null) {
                return;
            }
            p.setTeleportDuration(life - 1);
            Location to = from.clone().add(way.clone().multiply(0.7 + rng.nextDouble() * 0.6))
                    .add(rng.nextGaussian() * spread * 0.4, 0, rng.nextGaussian() * spread * 0.4);
            int fadeAt = life - Math.max(2, life / 3);
            h.later(1, () -> {
                if (p.isValid()) {
                    p.teleport(to);
                    pose(p, rolled(new Quaternionf().rotateZ(-roll), s, s), FULL, Math.max(1, fadeAt - 1));
                }
            });
            h.later(fadeAt, () -> pose(p, rolled(new Quaternionf().rotateZ(-roll), s * 0.35f, s * 0.35f), HALF, life - fadeAt));
            h.later(life, () -> h.kill(p));
        }
    }

    /* ------------------------------------------------------------------------------------------ held marks */

    /**
     * A round mark that stays and is driven tick by tick (a swirl that winds in, a seal that turns): lies in the
     * plane facing {@code normal}, seen alike from both sides. {@link Disc#pose} moves it, {@link Disc#end} takes
     * it away; it also goes by itself ten seconds after it was made.
     */
    public static Disc disc(Location centre, Vector normal, Seal seal, Color color, double radius) {
        return disc(centre, normal, seal, color, radius, 0.0);
    }

    /**
     * {@link #disc(Location, Vector, Seal, Color, double)} for a mark that lies on another one: {@code lift} blocks
     * toward the viewer on either side, so two layers in one plane do not flicker through each other.
     */
    public static Disc disc(Location centre, Vector normal, Seal seal, Color color, double radius, double lift) {
        DisplayVfx h = host;
        Disc disc = new Disc(seal, unit(normal, new Vector3f(UP)), (float) lift);
        if (h == null || centre == null || centre.getWorld() == null) {
            return disc;
        }
        for (int side = 0; side < 2; side++) {
            TextDisplay d = h.spawn(centre, seal.glyph, color, Display.Billboard.FIXED,
                    disc.at(side, (float) radius * 0.2f, 0f), 3.0f);
            if (d == null) {
                break;
            }
            d.setTeleportDuration(1);
            disc.sides.add(d);
        }
        return disc;
    }

    /** See {@link #disc}. Safe to use when nothing could be drawn. */
    public static final class Disc {
        private final Seal seal;
        private final Vector3f normal;
        private final float lift;
        private final List<TextDisplay> sides = new ArrayList<>(2);

        private Disc(Seal seal, Vector3f normal, float lift) {
            this.seal = seal;
            this.normal = normal;
            this.lift = lift;
        }

        private Transformation at(int side, float radius, float angle) {
            float s = Math.max(0.02f, radius) / seal.reach;
            // each side shows the same picture turning the same way to whoever looks at it
            Vector3f front = side == 0 ? normal : new Vector3f(normal).negate();
            Quaternionf q = facing(front, 0f).rotateZ(angle);
            return plane(q, new Vector3f(front).mul(lift), s, s);
        }

        /**
         * Glides to a radius in blocks and a turn in radians (growing turns it counter-clockwise for the viewer).
         * Opacity 128..255: a glide cannot go dimmer (see the class comment); {@link #step} can.
         */
        public void pose(double radius, double angle, int opacity, int ticks) {
            for (int i = 0; i < sides.size(); i++) {
                WeaponVfx.pose(sides.get(i), at(i, (float) radius, (float) angle),
                        (byte) Math.max(128, Math.min(255, opacity)), Math.max(1, ticks));
            }
        }

        /** Sets radius, turn and opacity (30..255) at once, with no glide: the dim end of a fade. */
        public void step(double radius, double angle, int opacity) {
            for (int i = 0; i < sides.size(); i++) {
                WeaponVfx.step(sides.get(i), at(i, (float) radius, (float) angle), (byte) Math.max(30, Math.min(255, opacity)));
            }
        }

        public void move(Location centre) {
            for (TextDisplay d : sides) {
                if (d.isValid() && centre != null && centre.getWorld() == d.getWorld()) {
                    d.teleport(centre);
                }
            }
        }

        public void tint(Color color) {
            for (TextDisplay d : sides) {
                if (d.isValid()) {
                    d.text(d.text().color(net.kyori.adventure.text.format.TextColor.color(color.asRGB())));
                }
            }
        }

        public void end() {
            DisplayVfx h = host;
            for (TextDisplay d : sides) {
                if (h != null) {
                    h.kill(d);
                } else if (d.isValid()) {
                    d.remove();
                }
            }
            sides.clear();
        }
    }

    /* ------------------------------------------------------------------------------------------ plumbing */

    private static void pose(TextDisplay d, Transformation to, byte opacity, int ticks) {
        if (d == null || !d.isValid()) {
            return;
        }
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(1, ticks));
        d.setTransformation(to);
        if (d.getTextOpacity() != opacity) {
            d.setTextOpacity(opacity);
        }
    }

    /** Sets a pose and an opacity at once, with no glide. */
    private static void step(TextDisplay d, Transformation to, byte opacity) {
        if (d == null || !d.isValid()) {
            return;
        }
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(0);
        d.setTransformation(to);
        d.setTextOpacity(opacity);
    }

    /** A glyph whose x and y axes are given, its centre at {@code centre} from the entity. */
    private static Transformation plane(Quaternionf q, Vector3f centre, float sx, float sy) {
        Vector3f lift = q.transform(new Vector3f(0, CENTRE_Y * sy, 0));
        return new Transformation(new Vector3f(centre).sub(lift), q, new Vector3f(sx, sy, 1f), new Quaternionf());
    }

    /** A glyph that faces the viewer (billboard), turned by {@code roll} about the line of sight, centred on the entity. */
    private static Transformation rolled(Quaternionf roll, float sx, float sy) {
        return plane(roll, new Vector3f(), sx, sy);
    }

    private static Quaternionf frame(Vector3f x, Vector3f y) {
        Vector3f z = new Vector3f(x).cross(y);
        return new Quaternionf().setFromNormalized(new Matrix3f(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z));
    }

    /** The plane whose front looks along {@code n}, turned {@code spin} radians about it. */
    static Quaternionf facing(Vector3f n, float spin) {
        Vector3f side = Math.abs(n.y) > 0.92f ? new Vector3f(1, 0, 0) : new Vector3f(UP);
        Vector3f x = new Vector3f(side).cross(n).normalize();
        Vector3f y = new Vector3f(n).cross(x);
        Quaternionf q = new Quaternionf().setFromNormalized(new Matrix3f(x.x, x.y, x.z, y.x, y.y, y.z, n.x, n.y, n.z));
        return spin == 0f ? q : q.rotateZ(spin);
    }

    /** Two crossed planes along {@code d}, each front and back, so a flat length reads from anywhere. */
    private static Vector3f[] around(Vector3f d) {
        Vector3f side = Math.abs(d.y) > 0.92f ? new Vector3f(1, 0, 0) : new Vector3f(UP);
        Vector3f n1 = new Vector3f(d).cross(side).normalize();
        Vector3f n2 = new Vector3f(d).cross(n1).normalize();
        return new Vector3f[] {n1, new Vector3f(n1).negate(), n2, new Vector3f(n2).negate()};
    }

    private static Vector3f unit(Vector v, Vector3f fallback) {
        if (v == null || v.lengthSquared() < 1.0e-8) {
            return fallback;
        }
        Vector3f out = new Vector3f((float) v.getX(), (float) v.getY(), (float) v.getZ());
        return out.normalize();
    }
}
