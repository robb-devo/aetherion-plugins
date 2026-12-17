package de.aetherion.core.world.scene;

import java.util.Arrays;

/**
 * The clock of the island's scenes (round islelife, 2026-12-17): every scene's state is a pure function of the
 * world's full time (its day number and the time of day), computed and never accumulated. A scene that becomes
 * watched shows the right state at once, a restart changes nothing, nothing is saved.
 *
 * <p>A scene runs on a cycle of {@code days} whole days (the trade cog: one; the shipwright's boat: six); its
 * cycle tick is {@code floorMod(fullTime - shift, days * 24000)}, so tick 0 is 06:00 of the cycle's first day.
 *
 * <p>Pure maths, no server: see SceneClockTest.
 */
public final class SceneClock {

    public static final int DAY = 24000;

    private SceneClock() {
    }

    /** The tick of a cycle of {@code days} days (at least one) at this full time, shifted by {@code shift} ticks. */
    public static int cycleTick(long fullTime, int days, long shift) {
        long cycle = (long) Math.max(1, days) * DAY;
        return (int) Math.floorMod(fullTime - shift, cycle);
    }

    /** The tick of the day (0 = 06:00) at this full time. */
    public static int dayTick(long fullTime) {
        return (int) Math.floorMod(fullTime, (long) DAY);
    }

    /** {@code [from, to)} on a ring of {@code size} ticks; from > to wraps past the ring's end, from == to is empty. */
    public static boolean within(int tick, int from, int to, int size) {
        int t = Math.floorMod(tick, size);
        if (from == to) {
            return false;
        }
        return from < to ? t >= from && t < to : t >= from || t < to;
    }

    /** Whether a tick in {@code (from, to]} of a ring was passed going from {@code from} to {@code to} (forward, wrapping). */
    public static boolean passed(int at, int from, int to, int size) {
        if (from == to) {
            return false;
        }
        int a = Math.floorMod(at, size);
        return from < to ? a > from && a <= to : a > from || a <= to;
    }

    /** The shortest turn from angle {@code a} to angle {@code b} in degrees, -180..180. */
    public static double turn(double a, double b) {
        double d = Math.floorMod((long) Math.floor((b - a) * 1000.0), 360_000L) / 1000.0;
        return d > 180.0 ? d - 360.0 : d;
    }

    /** An angle brought into -180..180. */
    public static double wrap(double deg) {
        double d = Math.floorMod((long) Math.floor(deg * 1000.0), 360_000L) / 1000.0;
        return d >= 180.0 ? d - 360.0 : d;
    }

    /* ------------------------------------------------------------------------------------------------ windows */

    /** A set of windows {@code [from, to)} on the ring of a cycle; an empty set means always. */
    public static final class Windows {
        public static final Windows ALWAYS = new Windows(new int[0], DAY);
        private final int[] spans;        // from, to, from, to, ...
        private final int size;

        public Windows(int[] spans, int size) {
            this.spans = spans.clone();
            this.size = Math.max(1, size);
        }

        public boolean always() {
            return spans.length == 0;
        }

        public boolean contains(int tick) {
            if (spans.length == 0) {
                return true;
            }
            for (int i = 0; i + 1 < spans.length; i += 2) {
                if (within(tick, spans[i], spans[i + 1], size)) {
                    return true;
                }
            }
            return false;
        }

        public int[] spans() {
            return spans.clone();
        }

        @Override
        public String toString() {
            return Arrays.toString(spans);
        }
    }

    /* ------------------------------------------------------------------------------------------------ steps */

    /**
     * A value that holds from one tick of the cycle to the next given one: {@code [t0, v0], [t1, v1] ...} with the
     * ticks ascending. Before the first tick the last value holds (it was set in the cycle before). A model's look
     * (0: not there), a block's state, a lamp's light.
     */
    public static final class Steps<T> {
        private final int[] ticks;
        private final T[] values;

        public Steps(int[] ticks, T[] values) {
            if (ticks.length != values.length || ticks.length == 0) {
                throw new IllegalArgumentException("steps need one value per tick, at least one");
            }
            for (int i = 1; i < ticks.length; i++) {
                if (ticks[i] < ticks[i - 1]) {
                    throw new IllegalArgumentException("step ticks must ascend: " + Arrays.toString(ticks));
                }
            }
            this.ticks = ticks.clone();
            this.values = values.clone();
        }

        /** The index of the step that holds at this cycle tick (the last one before the first tick). */
        public int index(int tick) {
            int lo = 0;
            int hi = ticks.length - 1;
            if (tick < ticks[0]) {
                return ticks.length - 1;
            }
            while (lo < hi) {
                int mid = (lo + hi + 1) >>> 1;
                if (ticks[mid] <= tick) {
                    lo = mid;
                } else {
                    hi = mid - 1;
                }
            }
            return lo;
        }

        public T at(int tick) {
            return values[index(tick)];
        }

        public T value(int index) {
            return values[index];
        }

        public int size() {
            return ticks.length;
        }

        public boolean constant() {
            for (T v : values) {
                if (!java.util.Objects.equals(v, values[0])) {
                    return false;
                }
            }
            return true;
        }
    }

    /* ------------------------------------------------------------------------------------------------ poses */

    /** Where a rig stands: its origin's x y z and the way it faces (yaw as a player's: 0 south, 90 west) and leans. */
    public record Pose(double x, double y, double z, float yaw, float pitch) {

        /** Whether two poses are the same to the eye (a hundredth of a block, a tenth of a degree). */
        public boolean near(Pose o) {
            return o != null && Math.abs(x - o.x) < 0.01 && Math.abs(y - o.y) < 0.01 && Math.abs(z - o.z) < 0.01
                    && Math.abs(turn(yaw, o.yaw)) < 0.1 && Math.abs(pitch - o.pitch) < 0.1;
        }
    }

    /**
     * A rig's way over its cycle: keyframes {@code t x y z yaw pitch} with the ticks ascending, laid by the generator
     * densely enough that a straight line between two of them is the curve (scenes.py samples its curves every few
     * blocks). Between keys the pose is interpolated (the yaw the short way round); before the first key and after
     * the last the rig holds the end pose.
     */
    public static final class Track {
        public static final int STRIDE = 6;
        private final float[] keys;

        public Track(float[] keys) {
            if (keys.length < STRIDE || keys.length % STRIDE != 0) {
                throw new IllegalArgumentException("a track needs whole keys of " + STRIDE + " numbers");
            }
            for (int i = STRIDE; i < keys.length; i += STRIDE) {
                if (keys[i] < keys[i - STRIDE]) {
                    throw new IllegalArgumentException("track ticks must ascend at key " + i / STRIDE);
                }
            }
            this.keys = keys.clone();
        }

        public int size() {
            return keys.length / STRIDE;
        }

        public int first() {
            return (int) keys[0];
        }

        public int last() {
            return (int) keys[keys.length - STRIDE];
        }

        public Pose pose(double tick) {
            int n = size();
            if (n == 1 || tick <= keys[0]) {
                return key(0);
            }
            if (tick >= keys[(n - 1) * STRIDE]) {
                return key(n - 1);
            }
            int lo = 0;
            int hi = n - 1;
            while (hi - lo > 1) {
                int mid = (lo + hi) >>> 1;
                if (keys[mid * STRIDE] <= tick) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            int a = lo * STRIDE;
            int b = hi * STRIDE;
            double span = keys[b] - keys[a];
            double f = span <= 0 ? 1.0 : (tick - keys[a]) / span;
            double yaw = keys[a + 4] + turn(keys[a + 4], keys[b + 4]) * f;
            return new Pose(lerp(keys[a + 1], keys[b + 1], f), lerp(keys[a + 2], keys[b + 2], f),
                    lerp(keys[a + 3], keys[b + 3], f), (float) wrap(yaw), (float) lerp(keys[a + 5], keys[b + 5], f));
        }

        private Pose key(int i) {
            int a = i * STRIDE;
            return new Pose(keys[a + 1], keys[a + 2], keys[a + 3], (float) wrap(keys[a + 4]), keys[a + 5]);
        }

        private static double lerp(double a, double b, double f) {
            return a + (b - a) * f;
        }
    }

    /**
     * A rig that leans to and fro (a bell's swing, a hull in the swell): {@code deg} either way over a period of
     * {@code period} ticks, while {@code hours} say so; added to the track's pitch.
     */
    public record Rock(float deg, int period, Windows hours) {
        public float at(int tick) {
            if (period <= 0 || deg == 0f || !hours.contains(tick)) {
                return 0f;
            }
            return (float) (deg * Math.sin(2.0 * Math.PI * Math.floorMod(tick, period) / period));
        }
    }
}
