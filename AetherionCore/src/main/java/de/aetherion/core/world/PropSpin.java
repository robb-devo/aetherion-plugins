package de.aetherion.core.world;

import org.joml.Quaternionf;

import java.util.Map;

/**
 * World props that turn (2026-12-12): the mill's sails and the water wheel of Brightwater Steps. The model stands
 * still and is centred on its hub; {@link WorldDecor} turns the display about the model's own front axis (z).
 *
 * <p>A turn is sent as long glides, one step at a time: the client slerps the short way between two poses, so a
 * step stays well under half a turn, and a pose is only sent when its step begins (a pose sent again makes the
 * 1.21.1 client replay its last glide). The angle counts up to two full turns before it repeats, because a
 * quaternion only comes round after 720 degrees. The phase is a function of the server tick: nothing is saved.
 *
 * <p>Pure maths, no server: see PropSpinTest.
 */
public final class PropSpin {

    /** The step of one glide in degrees. */
    public static final float STEP = 45f;

    /** cmd of the prop's model -> degrees per second, clockwise seen from the prop's front; below zero = the other way. */
    public static final Map<Integer, Double> DEFAULTS = Map.of(
            8484, 18.0,     // mill sails: a turn in 20 s
            8485, 36.0);    // water wheel: a turn in 10 s

    private PropSpin() {
    }

    /** Ticks one step of {@link #STEP} degrees takes at this speed (at least 1); 0 for a prop that stands still. */
    public static int glideTicks(double degPerSecond) {
        double perTick = Math.abs(degPerSecond) / 20.0;
        if (perTick < 1.0e-6) {
            return 0;
        }
        return Math.max(1, (int) Math.round(STEP / perTick));
    }

    /** The step the prop is in at this tick: step k runs from tick k * glide to (k + 1) * glide. */
    public static long stepAt(long tick, int glideTicks) {
        return Math.floorDiv(tick, (long) glideTicks);
    }

    /** The angle at the start of step k in degrees, 0 to under 720. */
    public static float angle(long step) {
        return (float) (Math.floorMod(step * (long) STEP, 720L));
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
