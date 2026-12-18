package de.aetherion.core.world.scene;

/**
 * A street lamp lights and goes out over a few seconds (round islewalk; Robb, 2026-12-18: "die laternen, die an und
 * aus gehen. kann das iwie smooth sein? nich einfach an-aus. wäre cool."): its light block steps through the levels
 * and its model through three looks together, unlit, dim (the glass half lit: the dim twins of
 * AetherionItems/tools/fade_props.py) and lit.
 *
 * <p>The glow the eye sees grows evenly with time. The client draws light level {@code l} at the brightness
 * {@code f / (4 - 3f)}, {@code f = l / 15} (its light texture), so the level follows the inverse of that curve,
 * {@code max * 4g / (1 + 3g)} for the glow {@code g}: it passes the faint levels quickly and takes its time over the
 * bright ones, where each step shows. Going out is the same way back. A lamp turned round half way (a lamplighter
 * puts out what the clock just lit) goes on from the glow it has, never from the far end.
 *
 * <p>Pure maths, no server: see LampFadeTest.
 */
public final class LampFade {

    public static final int UNLIT = 0;
    public static final int DIM = 1;
    public static final int LIT = 2;

    /** The dim twins: the lamp whose unlit model is 9500 + i has its dim twin at 9660 + i, for i below 20. */
    static final int UNLIT_FIRST = 9500;
    static final int DIM_FIRST = 9660;
    static final int DIM_COUNT = 20;

    private LampFade() {
    }

    /** The dim twin of the lamp with this unlit model; 0 when it has none (it fades by its light alone). */
    public static int dim(int unlit) {
        return unlit >= UNLIT_FIRST && unlit < UNLIT_FIRST + DIM_COUNT ? unlit - UNLIT_FIRST + DIM_FIRST : 0;
    }

    /** How far a fade is at this tick, 0 to 1. */
    public static double progress(long start, int ticks, long now) {
        if (ticks <= 0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, (now - start) / (double) ticks));
    }

    /** The glow at this tick of a fade that began at {@code start}: rising from 0 when it lights, falling to 0 when it goes out. */
    public static double glow(boolean on, long start, int ticks, long now) {
        double p = progress(start, ticks, now);
        return on ? p : 1.0 - p;
    }

    /** The tick a fade must have begun at to be at this glow now (a fade that takes over from a lamp mid-way). */
    public static long startFor(boolean on, double glow, int ticks, long now) {
        double g = Math.max(0.0, Math.min(1.0, glow));
        return now - Math.round((on ? g : 1.0 - g) * ticks);
    }

    /** The light level for a glow, on a lamp whose full light is {@code max}. */
    public static int level(double glow, int max) {
        double g = Math.max(0.0, Math.min(1.0, glow));
        return (int) Math.round(max * 4.0 * g / (1.0 + 3.0 * g));
    }

    /** The glow a light level shows (the client's curve): the inverse of {@link #level}. */
    public static double glowOf(int level, int max) {
        if (max <= 0) {
            return level > 0 ? 1.0 : 0.0;
        }
        double f = Math.max(0.0, Math.min(1.0, level / (double) max));
        return f / (4.0 - 3.0 * f);
    }

    /** The look at a light level: unlit below a quarter of the full light, dim below seven tenths, lit from there. */
    public static int look(int level, int max) {
        if (max <= 0) {
            return level > 0 ? LIT : UNLIT;
        }
        if (level * 4 < max) {
            return UNLIT;
        }
        return level * 10 < max * 7 ? DIM : LIT;
    }
}
