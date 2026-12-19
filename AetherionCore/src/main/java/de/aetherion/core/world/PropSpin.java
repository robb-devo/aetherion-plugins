package de.aetherion.core.world;

import org.joml.Quaternionf;

import java.util.Map;

/**
 * World props that turn (2026-12-12): the mills' sails and the water wheels. The model stands still and is centred
 * on its hub; {@link WorldDecor} turns the display about the model's own front axis (z).
 *
 * <p>Round islewalk (Robb, 2026-12-18: "das wasserrad und windmühle, auf jedem server, laufen immer so paar sekunden
 * smooth, dann stocken sie kurz"): until then every 45 degree step was sent when a 5-tick check first saw it begin,
 * up to 4 ticks late, as a glide over the rest of the step. Each glide ended where the next had not yet been sent,
 * so the client held the pose for those ticks: a halt every 2.5 s on the mill, every 1.25 s on the wheel.
 *
 * <p>Now a glide never ends. Every {@link #every} ticks the display is sent the pose the prop has {@link #lead}
 * ticks from now, with an interpolation of exactly {@code lead} ticks and no delay. The client glides from the pose
 * it draws to that target, so each glide begins where the last one is, and the next glide always arrives before
 * this one ends: at two thirds of the way, when the drawn pose is exactly the pose of the moment. That holds the
 * turn at one steady speed, with no halt and no jump; a packet up to {@code lead - every} ticks late changes the
 * speed for a moment, it does not stop the prop. The client slerps the short way, so a glide must stay under half
 * a turn: {@link #every} keeps each step near {@link #STEP} degrees and {@link #MAX_SPEED} caps the speed, so a
 * glide runs at most 72 degrees, and two glides that reach the client in the same tick at most 120.
 *
 * <p>The phase is a function of the server tick: nothing is saved, and every update at any tick agrees with every
 * other (an extra one changes nothing). Pure maths, no server: see PropSpinTest.
 */
public final class PropSpin {

    /** About how far a prop turns between two glides, in degrees. */
    public static final float STEP = 36f;
    /** WorldDecor looks at its turning props this often (ticks); {@link #every} is a whole number of these. */
    public static final int SCAN = 5;
    /** Glides are never sent further apart than this (ticks): a newly seen prop catches its phase within it. */
    public static final int MAX_EVERY = 40;
    /** The fastest a prop may turn (degrees per second): then a glide is sent every scan and runs 7 ticks. */
    public static final double MAX_SPEED = 144.0;
    /** A display gets its first glide this many ticks after it was spawned, never with its spawn. */
    public static final int SETTLE = 2;

    /** cmd of the prop's model -> degrees per second, clockwise seen from the prop's front; below zero = the other way. */
    public static final Map<Integer, Double> DEFAULTS = Map.of(
            8484, 18.0,     // mill sails: a turn in 20 s
            8485, 36.0,     // water wheel: a turn in 10 s
            9629, -27.0);   // the Hollow's rings round the seed (2026-12-19, Robb: "die Prop kann sich bewegen")

    private PropSpin() {
    }

    /** The speed a prop turns at: the configured one, held to {@link #MAX_SPEED} either way. */
    public static double speed(double degPerSecond) {
        return Math.max(-MAX_SPEED, Math.min(MAX_SPEED, degPerSecond));
    }

    /**
     * Ticks between two glides at this speed: a whole number of {@link #SCAN}s that turns about {@link #STEP}
     * degrees, from one scan up to {@link #MAX_EVERY}; 0 for a prop that stands still. Mill sails 18 deg/s: 40;
     * water wheel 36 deg/s: 20.
     */
    public static int every(double degPerSecond) {
        double perTick = Math.abs(speed(degPerSecond)) / 20.0;
        if (perTick < 1.0e-6) {
            return 0;
        }
        long scans = Math.round(STEP / (perTick * SCAN));
        return (int) Math.max(1L, Math.min(MAX_EVERY / SCAN, scans)) * SCAN;
    }

    /** How far ahead each glide aims, and so how long it runs: one and a half times {@code every}. */
    public static int lead(int every) {
        return every + every / 2;
    }

    /** The angle of the prop at this server tick in degrees, 0 to under 720 (a quaternion comes round after 720). */
    public static float angleAt(long tick, double degPerSecond) {
        double perTick = Math.abs(speed(degPerSecond)) / 20.0;
        return (float) floorMod(tick * perTick, 720.0);
    }

    private static double floorMod(double a, double m) {
        double r = a % m;
        return r < 0 ? r + m : r;
    }

    /**
     * The display's right rotation for this angle: the model turned about its own z, after the half turn about y
     * every item display needs ({@code rotationZ * rotateY(PI)}). Clockwise seen from the prop's front (+z of the
     * model) when {@code degPerSecond} is above zero.
     */
    public static Quaternionf right(float angleDeg, double degPerSecond) {
        float rad = (float) Math.toRadians(degPerSecond < 0 ? angleDeg : -angleDeg);
        return new Quaternionf().rotationZ(rad).rotateY((float) Math.PI);
    }
}
