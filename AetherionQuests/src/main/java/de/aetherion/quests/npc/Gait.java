package de.aetherion.quests.npc;

/**
 * How the island's people walk (round islewalk, 2026-12-18, Robb: "eventuell, können wir auch machen, das einzelne
 * körperteile von den npcs sich wirklich bewegen? also, arme und beine wirklich smooth bewegen? nich wie stumpfe npcs?").
 * <p>
 * A FancyNpcs NPC is a player on the client. Each step is a teleport of the NPC (FancyNpcs' move: one
 * ClientboundTeleportEntityPacket and one ClientboundRotateHeadPacket); a 1.21.1 client glides a remote player to it
 * over three ticks, swings its arms and legs by how far it moved each tick (LivingEntity#calculateEntityAnimation) and
 * turns its body toward where it moves (more than 0.05 blocks a tick). So the limbs move as smoothly as the steps are
 * even, and the body turns as the way turns. This class makes the steps even: a steady pace along the way, corners
 * passed without slowing (the distance carries over the corner), a few ticks to get going and to come to a stop, the
 * head turned into a corner before the body gets there (it looks where it goes) and never faster than a head turns,
 * and a glance at a player it passes. Pure maths, no Bukkit: {@code GaitTest}.
 * <p>
 * Two helpers for the director: {@link #approach} (the last step onto a post comes along the way the post faces, so
 * the body stands square to its work and does not stay twisted fifty degrees off the head) and {@link #pivot} (a
 * person turning far on the spot shuffles a little: half a step back and in again, which the client turns the body
 * with).
 */
final class Gait {

    /** Ticks from a standstill to the walking pace, and from the pace to a stop. */
    static final double EASE_TICKS = 8.0;
    /** The slowest a walker moves while it walks (the first and the last step are steps, not a creep). */
    static final double MIN_SPEED = 0.03;
    /** How far ahead along its way a walker looks: it turns its head into a corner before it reaches it. */
    static final double LOOK_AHEAD = 1.1;
    /** The fastest its facing turns while it walks, degrees a tick (a head turned at a calm pace). */
    static final float TURN_RATE = 15f;
    /** The most a walker's head turns off its way toward someone it passes. */
    static final float GLANCE_MAX = 45f;
    /**
     * How far a pivot on the spot moves the feet at most: at the pivot's even pace (out and in over five 2-tick steps)
     * 0.06 blocks a tick, above the 0.05 at which the client turns a remote player's body toward its motion.
     */
    static final double PIVOT = 0.3;
    /** A turn on the spot wider than this is made with a pivot. */
    static final float PIVOT_ABOVE = 60f;

    private final double[] xs;
    private final double[] ys;
    private final double[] zs;
    private final double[] cum;
    private final double length;
    private final double cruise;
    private double s;
    private double v;
    private float yaw;
    private int seg;

    /**
     * @param pts    the way, its start first ({x, y, z} each)
     * @param cruise the walking pace, blocks a tick
     * @param yaw    the way it faces at the start
     */
    Gait(double[][] pts, double cruise, float yaw) {
        int n = pts.length;
        xs = new double[n];
        ys = new double[n];
        zs = new double[n];
        cum = new double[n];
        for (int i = 0; i < n; i++) {
            xs[i] = pts[i][0];
            ys[i] = pts[i][1];
            zs[i] = pts[i][2];
            if (i > 0) {
                cum[i] = cum[i - 1] + Math.hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]);
            }
        }
        this.length = n == 0 ? 0.0 : cum[n - 1];
        this.cruise = Math.max(MIN_SPEED, cruise);
        this.yaw = yaw;
    }

    double length() {
        return length;
    }

    double travelled() {
        return s;
    }

    double speed() {
        return v;
    }

    float yaw() {
        return yaw;
    }

    boolean done() {
        return s >= length - 1e-9;
    }

    /** The point it walks toward now: index into the way without its start (way[0] is the first point after it). */
    int leg() {
        return seg;
    }

    /** The pace the gait wants at distance {@code at} along the way: eased in from the start, eased out to the stop. */
    double paceAt(double at) {
        double accel = cruise / EASE_TICKS;
        double up = Math.sqrt(MIN_SPEED * MIN_SPEED + 2.0 * accel * Math.max(0.0, at));
        double down = Math.sqrt(MIN_SPEED * MIN_SPEED + 2.0 * accel * Math.max(0.0, length - at));
        return Math.min(cruise, Math.min(up, down));
    }

    /**
     * Walks {@code ticks} ticks on: {x, y, z, yaw} where it is then. {@code glance} turns its head toward someone (degrees
     * off its way, at most {@link #GLANCE_MAX}); 0 looks where it goes.
     */
    double[] step(int ticks, float glance) {
        for (int t = 0; t < ticks && !done(); t++) {
            v = paceAt(s);
            s = Math.min(length, s + v);
        }
        if (done()) {
            v = 0.0;
        }
        while (seg < cum.length - 2 && cum[seg + 1] <= s) {
            seg++;
        }
        double[] here = at(s);
        double[] ahead = at(Math.min(length, s + LOOK_AHEAD));
        double dx = ahead[0] - here[0];
        double dz = ahead[2] - here[2];
        if (dx * dx + dz * dz < 1e-6 && cum.length > 1) {
            int last = cum.length - 1;
            dx = xs[last] - xs[last - 1];
            dz = zs[last] - zs[last - 1];
        }
        if (dx * dx + dz * dz > 1e-9) {
            float heading = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float g = Math.max(-GLANCE_MAX, Math.min(GLANCE_MAX, glance));
            yaw = turnToward(yaw, heading + g, TURN_RATE * Math.max(1, ticks));
        }
        return new double[] {here[0], here[1], here[2], yaw};
    }

    /** The point at distance {@code at} along the way. */
    double[] at(double at) {
        int n = cum.length;
        if (n == 0) {
            return new double[] {0, 0, 0};
        }
        if (n == 1 || at <= 0.0) {
            return new double[] {xs[0], ys[0], zs[0]};
        }
        int i = 1;
        while (i < n - 1 && cum[i] < at) {
            i++;
        }
        double span = cum[i] - cum[i - 1];
        double f = span <= 1e-9 ? 1.0 : Math.max(0.0, Math.min(1.0, (at - cum[i - 1]) / span));
        return new double[] {xs[i - 1] + (xs[i] - xs[i - 1]) * f, ys[i - 1] + (ys[i] - ys[i - 1]) * f,
                zs[i - 1] + (zs[i] - zs[i - 1]) * f};
    }

    /* ------------------------------------------------------------------ helpers */

    /** {@code from} turned toward {@code to} by at most {@code most} degrees, the short way round. */
    static float turnToward(float from, float to, float most) {
        float d = wrap(to - from);
        if (Math.abs(d) <= most) {
            return wrap(from + d);
        }
        return wrap(from + Math.signum(d) * most);
    }

    static float wrap(float deg) {
        float d = deg % 360f;
        if (d >= 180f) {
            d -= 360f;
        }
        if (d < -180f) {
            d += 360f;
        }
        return d;
    }

    /** Degrees between a direction of travel and a facing (0..180). */
    static float apart(double dx, double dz, float facing) {
        float heading = (float) Math.toDegrees(Math.atan2(-dx, dz));
        return Math.abs(wrap(heading - facing));
    }

    /**
     * The point the last step onto a post should start from, {@code back} blocks behind the post against the way it
     * faces, or null when the way already comes in along it (within {@code slack} degrees): the walker then steps onto
     * its post facing its work, its body square to it.
     */
    static double[] approach(double[] before, double[] post, float facing, double back, float slack) {
        double dx = post[0] - before[0];
        double dz = post[2] - before[2];
        if (dx * dx + dz * dz < 1e-6 || apart(dx, dz, facing) <= slack) {
            return null;
        }
        double r = Math.toRadians(facing);
        return new double[] {post[0] + Math.sin(r) * back, post[1], post[2] - Math.cos(r) * back};
    }

    /**
     * Where the feet are during a pivot, as a share of {@link #PIVOT} along the new facing: half a step back and in
     * again ({@code t} from 0 to 1; 0 at both ends).
     */
    static double pivot(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return -(1.0 - Math.abs(2.0 * c - 1.0));
    }
}
