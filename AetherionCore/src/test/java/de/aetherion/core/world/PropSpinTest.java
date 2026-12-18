package de.aetherion.core.world;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The turning props (round islewalk): the schedule WorldDecor sends, played through a model of the 1.21.1 client's
 * display interpolation, turns at one steady speed with no halt and no jump; the way round is right.
 */
class PropSpinTest {

    private static final double MILL = 18.0;
    private static final double WHEEL = 36.0;

    /** What the display does to a model point with this right rotation, before scale and yaw (flip undone). */
    private static Vector3f turned(Quaternionf right, Vector3f model) {
        // the item display draws the model half round about y; the right rotation carries the flip that undoes it
        Vector3f drawn = new Quaternionf().rotateY((float) Math.PI).transform(new Vector3f(model));
        return right.transform(drawn);
    }

    /** The angle a right rotation shows, in degrees the way the prop turns (the flip taken off). */
    private static double angleOf(Quaternionf right, double speed) {
        Quaternionf z = new Quaternionf(right).mul(new Quaternionf().rotationY((float) -Math.PI));
        double a = Math.toDegrees(2.0 * Math.atan2(z.z, z.w));
        return speed < 0 ? a : -a;
    }

    private static double wrap180(double d) {
        double r = ((d % 360.0) + 540.0) % 360.0 - 180.0;
        return r == -180.0 ? 180.0 : r;
    }

    /**
     * The client's side of an item display, as net.minecraft.world.entity.Display does it in 1.21.1: a data packet
     * sets flags that the display's next tick reads. The delay (always sent, the server forces it) restarts the
     * clock; a new transformation starts a glide from the pose last drawn ({@code lastProgress}, set by the renderer)
     * to the new one, over the interpolation duration, the short way (JOML's slerp). A display without a state yet
     * takes the transformation as it is.
     */
    private static final class Client {
        Quaternionf from;
        Quaternionf to;
        long start;
        int duration;
        float lastProgress;
        Quaternionf dataRight;
        int dataDuration;
        boolean restart;
        boolean newPose;

        void packet(Quaternionf right, int interpolation) {
            dataRight = new Quaternionf(right);
            dataDuration = interpolation;
            restart = true;
            newPose = true;
        }

        void tick(long tick) {
            if (restart) {
                restart = false;
                start = tick;
                duration = dataDuration;
            }
            if (newPose) {
                newPose = false;
                if (duration != 0 && to != null) {
                    from = new Quaternionf(from).slerp(to, lastProgress);
                } else {
                    from = new Quaternionf(dataRight);
                }
                to = new Quaternionf(dataRight);
            }
        }

        Quaternionf draw(long tick, float partial) {
            float progress = duration <= 0 ? 1f
                    : Math.max(0f, Math.min(1f, (tick - start + partial) / (float) duration));
            lastProgress = progress;
            return new Quaternionf(from).slerp(to, progress);
        }
    }

    /**
     * Two frames a tick, never on a tick's edge (a client's frames are not in step with its ticks). The client starts
     * a glide at its tick from the pose of the last frame, so the time from that frame to the tick (a quarter tick
     * here) is not turned: the first frame of each glide turns half as far as the others, and the glide in between
     * runs that much faster. Vanilla's way, at any frame rate; it averages out to the prop's own speed.
     */
    private static final float[] FRAMES = {0.25f, 0.75f};

    /** One glide as the server sends it: the tick, the target and the interpolation (WorldDecor.turn). */
    private record Glide(long tick, Quaternionf right, int duration) {
    }

    /** WorldDecor's schedule for a display spawned at {@code born}: scans every SCAN ticks, a glide when due. */
    private static List<Glide> schedule(double speed, long born, long until) {
        List<Glide> out = new ArrayList<>();
        int every = PropSpin.every(speed);
        int lead = PropSpin.lead(every);
        long next = born + PropSpin.SETTLE;
        long scan = (born / PropSpin.SCAN + 1) * PropSpin.SCAN;
        for (long t = scan; t <= until; t += PropSpin.SCAN) {
            if (t >= next) {
                out.add(new Glide(t, PropSpin.right(PropSpin.angleAt(t + lead, speed), speed), lead));
                next = t + every;
            }
        }
        return out;
    }

    /**
     * Plays the glides through the client, each read at the tick the latency function gives it (never before the
     * one sent earlier: one connection), two frames a tick; returns the angle drawn at each frame, from the first
     * frame after {@code from}. The display was spawned standing in its pose at {@code born}, read at {@code born + 2}.
     */
    private static List<Double> play(double speed, long born, List<Glide> glides, java.util.function.LongUnaryOperator
            arrival, long from, long until, boolean newcomer) {
        Client c = new Client();
        Deque<long[]> inbox = new ArrayDeque<>();
        long last = Long.MIN_VALUE;
        for (int i = 0; i < glides.size(); i++) {
            long at = Math.max(last, arrival.applyAsLong(glides.get(i).tick()));
            inbox.add(new long[] {at, i});
            last = at;
        }
        if (!newcomer) {
            c.packet(PropSpin.right(PropSpin.angleAt(born, speed), speed), 0);
            c.tick(born + 2);
        }
        List<Double> drawn = new ArrayList<>();
        for (long t = born + 2; t <= until; t++) {
            while (!inbox.isEmpty() && inbox.peek()[0] <= t) {
                Glide g = glides.get((int) inbox.poll()[1]);
                c.packet(g.right(), g.duration());
            }
            c.tick(t);
            if (c.to == null) {
                continue;
            }
            for (float partial : FRAMES) {
                Quaternionf q = c.draw(t, partial);
                if (t >= from) {
                    drawn.add(angleOf(q, speed));
                }
            }
        }
        return drawn;
    }

    @Test
    void glidesComeEveryStepAndRunHalfAgainAsLong() {
        assertEquals(40, PropSpin.every(MILL));
        assertEquals(60, PropSpin.lead(40));
        assertEquals(20, PropSpin.every(WHEEL));
        assertEquals(30, PropSpin.lead(20));
        assertEquals(20, PropSpin.every(-WHEEL));
        assertEquals(0, PropSpin.every(0.0));
        for (double speed = 0.5; speed <= 400.0; speed += 0.5) {
            int every = PropSpin.every(speed);
            int lead = PropSpin.lead(every);
            assertEquals(0, every % PropSpin.SCAN, "a whole number of scans");
            assertTrue(every >= PropSpin.SCAN && every <= PropSpin.MAX_EVERY);
            assertTrue(lead > every, "the next glide comes before this one ends");
            double perTick = Math.abs(PropSpin.speed(speed)) / 20.0;
            assertTrue(perTick * lead <= 72.0 + 1.0e-6, speed + " deg/s: a glide of " + perTick * lead);
            assertTrue(perTick * (lead + every) < 180.0, "two glides read together still go the short way");
        }
    }

    @Test
    void angleFollowsTheTickAndRepeatsAfterTwoTurns() {
        for (long tick = 0; tick < 4000; tick += 7) {
            assertEquals((tick * 0.9) % 720.0, PropSpin.angleAt(tick, MILL), 1.0e-3);
            assertEquals((tick * 1.8) % 720.0, PropSpin.angleAt(tick, -WHEEL), 1.0e-3);
        }
        assertEquals(0f, PropSpin.angleAt(800, MILL), 1.0e-4);
        // a server that has run for weeks: the angle is still exact to a hundredth of a degree
        long late = 20L * 3600 * 24 * 30 + 13;
        assertEquals((late * 0.9) % 720.0, PropSpin.angleAt(late, MILL), 1.0e-2);
    }

    /**
     * The heart of it: on time, the client turns at one speed. Each glide's first frame turns half a frame's way (see
     * FRAMES), every other frame the same; no frame halts or jumps; over each glide the angle is exactly the prop's.
     */
    @Test
    void theClientTurnsAtOneSpeedWithNoHaltAndNoJump() {
        for (double speed : new double[] {MILL, WHEEL, -WHEEL, 7.5, 90.0, PropSpin.MAX_SPEED}) {
            for (long born : new long[] {0, 3, 1234, 77_777}) {
                long until = born + 2000;
                List<Glide> glides = schedule(speed, born, until);
                int latency = 3;
                int every = PropSpin.every(speed);
                // the display stood still from its spawn to its first glide; each glide takes two thirds of what is
                // left of that off (PropSpin: the next comes at 2/3), so by the tenth the drawn pose is the moment's
                long settled = glides.get(10).tick() + latency;
                List<Double> drawn = play(speed, born, glides, t -> t + latency, settled, until, false);
                double perFrame = Math.abs(speed) / 20.0 / FRAMES.length;
                double rate = perFrame * every / (every - 0.25);      // a quarter tick a glide is not turned
                int halves = 0;
                for (int i = 1; i < drawn.size(); i++) {
                    double step = wrap180(drawn.get(i) - drawn.get(i - 1));
                    String at = speed + " deg/s, born " + born + ", frame " + i + ": " + step;
                    if (i % (every * FRAMES.length) == 0) {
                        // a glide's first frame (frame 0 is a glide's first)
                        assertEquals(rate / 2, step, 2.0e-3 + 0.01 * perFrame, at);
                        halves++;
                    } else {
                        assertEquals(rate, step, 2.0e-3 + 0.01 * perFrame, at);
                    }
                    assertTrue(step > 0.45 * perFrame && step < 1.1 * perFrame, at);
                }
                assertTrue(halves >= 5);
                // whole glides: exactly the prop's speed; and in phase with the server (latency apart)
                int frames = every * FRAMES.length;
                for (int g = 0; g + frames < drawn.size(); g += frames) {
                    double turned = 0;
                    for (int i = g + 1; i <= g + frames; i++) {
                        turned += wrap180(drawn.get(i) - drawn.get(i - 1));
                    }
                    assertEquals(perFrame * frames, turned, 1.0e-3 * perFrame * frames, "glide at frame " + g);
                }
                double want = PropSpin.angleAt(settled - latency, speed) + perFrame * FRAMES[0] * FRAMES.length;
                assertEquals(0.0, wrap180(drawn.get(0) - want), Math.abs(speed) / 20.0, "in phase");
            }
        }
    }

    @Test
    void fromItsFirstGlideTheDisplayNeverHaltsNorTurnsBack() {
        for (double speed : new double[] {MILL, WHEEL}) {
            long born = 501;
            List<Glide> glides = schedule(speed, born, born + 1500);
            List<Double> drawn = play(speed, born, glides, t -> t + 2, glides.get(0).tick() + 3, born + 1500, false);
            double perFrame = speed / 40.0;
            for (int i = 1; i < drawn.size(); i++) {
                double step = wrap180(drawn.get(i) - drawn.get(i - 1));
                assertTrue(step > 0.45 * perFrame && step < 1.3 * perFrame, speed + ": frame " + i + " turns " + step);
            }
        }
    }

    /** Packets late by up to the slack between glides (lead - every) change the speed a little; they never stop it. */
    @Test
    void lateAndBunchedPacketsNeverStopOrReverseIt() {
        Random random = new Random(42);
        for (double speed : new double[] {MILL, WHEEL, -WHEEL}) {
            int slack = PropSpin.lead(PropSpin.every(speed)) - PropSpin.every(speed);
            long born = 10;
            long until = born + 20 * 60 * 5;
            List<Glide> glides = schedule(speed, born, until);
            // recorded from when the first glide has surely come (before it the display stands as it was spawned)
            List<Double> drawn = play(speed, born, glides, t -> t + 2 + random.nextInt(slack - 1), glides.get(0).tick()
                    + slack + 1, until, false);
            double perFrame = Math.abs(speed) / 40.0;
            double total = 0;
            for (int i = 1; i < drawn.size(); i++) {
                double step = wrap180(drawn.get(i) - drawn.get(i - 1));
                assertTrue(step > 0.0, speed + ": halted or turned back at frame " + i + " (" + step + ")");
                assertTrue(step < 2.5 * perFrame, speed + ": jumped at frame " + i + " (" + step + ")");
                total += step;
            }
            // over five minutes the mean speed is the prop's own
            assertEquals(perFrame, total / (drawn.size() - 1), 0.02 * perFrame);
        }
        // two glides read in the same client tick (a stall on the way): still the short way forward
        List<Glide> glides = schedule(WHEEL, 0, 600);
        List<Double> drawn = play(WHEEL, 0, glides, t -> t < 200 ? t + 2 : Math.max(t + 2, 260), glides.get(0).tick() + 3,
                600, false);
        for (int i = 1; i < drawn.size(); i++) {
            assertTrue(wrap180(drawn.get(i) - drawn.get(i - 1)) >= 0.0, "bunched: turned back at frame " + i);
        }
    }

    /** A player who comes into range gets the display with its last target as a still pose: it catches up forward. */
    @Test
    void aNewcomerSeesItCatchUpWithoutTurningBack() {
        for (double speed : new double[] {MILL, WHEEL}) {
            long born = 0;
            List<Glide> all = schedule(speed, born, 3000);
            int k = 9;
            // the newcomer's first packet is the spawn: the data of glide k as a still pose, read at its tick + 1
            List<Glide> seen = new ArrayList<>();
            seen.add(new Glide(all.get(k).tick() + 7, all.get(k).right(), 0));
            seen.addAll(all.subList(k + 1, all.size()));
            List<Double> drawn = play(speed, born, seen, t -> t + 1, seen.get(1).tick() + 1, 3000, true);
            double perFrame = speed / 40.0;
            for (int i = 1; i < drawn.size(); i++) {
                double step = wrap180(drawn.get(i) - drawn.get(i - 1));
                assertTrue(step > 0.0 && step < 1.05 * perFrame, speed + ": frame " + i + " turns " + step);
            }
            // within five glides it turns at full speed again: each whole glide the prop's own angle
            int frames = PropSpin.every(speed) * FRAMES.length;
            for (int g = 5 * frames; g + frames < drawn.size(); g += frames) {
                double turned = 0;
                for (int i = g + 1; i <= g + frames; i++) {
                    turned += wrap180(drawn.get(i) - drawn.get(i - 1));
                }
                assertEquals(perFrame * frames, turned, 0.01 * perFrame * frames, speed + ": glide at frame " + g);
            }
        }
    }

    @Test
    void sailsTurnClockwiseSeenFromTheFront() {
        // seen from the model's +z: x to the right, y up; clockwise carries the top arm to the right
        Vector3f top = turned(PropSpin.right(45f, MILL), new Vector3f(0f, 1f, 0f));
        assertTrue(top.x > 0.5f && top.y > 0.5f, top.toString());
        assertEquals(0f, top.z, 1.0e-5);
        Vector3f other = turned(PropSpin.right(45f, -MILL), new Vector3f(0f, 1f, 0f));
        assertTrue(other.x < -0.5f && other.y > 0.5f, other.toString());
        // angle 0 is the standing prop: the plain flip
        Vector3f still = turned(PropSpin.right(0f, MILL), new Vector3f(0.3f, 1f, 0.2f));
        assertEquals(0.3f, still.x, 1.0e-5);
        assertEquals(1f, still.y, 1.0e-5);
        assertEquals(0.2f, still.z, 1.0e-5);
    }

    @Test
    void theHubStaysWhereItIs() {
        for (long tick = 0; tick < 400; tick += 13) {
            Quaternionf r = PropSpin.right(PropSpin.angleAt(tick, WHEEL), WHEEL);
            assertEquals(0f, turned(r, new Vector3f()).length(), 1.0e-6);
            assertEquals(0.4f, turned(r, new Vector3f(0f, 0f, 0.4f)).z, 1.0e-5);
        }
    }
}
