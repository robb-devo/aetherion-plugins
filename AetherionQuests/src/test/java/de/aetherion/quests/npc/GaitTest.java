package de.aetherion.quests.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The island people's walk (round islewalk): even steps, no jumps, a head that turns as a head turns. */
class GaitTest {

    private static final double PACE = LifeDirector.WALK;
    private static final int TICKS = (int) LifeDirector.PERIOD;

    /** Ten blocks east, a right-angled corner, eight blocks south, a second corner, five blocks east. */
    private static Gait zigzag() {
        return new Gait(new double[][] {{0.5, 65, 0.5}, {10.5, 65, 0.5}, {10.5, 65, 8.5}, {15.5, 65, 8.5}}, PACE, -90f);
    }

    @Test
    void stepsAreEvenAndNeverJump() {
        Gait g = zigzag();
        double[] last = {0.5, 65, 0.5};
        double lastS = 0.0;
        int steps = 0;
        double easeEnds = Gait.EASE_TICKS * PACE;            // the ease covers less than this much way at either end
        while (!g.done() && steps < 1000) {
            double[] p = g.step(TICKS, 0f);
            double moved = Math.hypot(p[0] - last[0], p[2] - last[2]);
            double along = g.travelled() - lastS;
            assertTrue(moved <= PACE * TICKS + 1e-9, "a step of " + moved + " blocks is a jump");
            assertTrue(along <= PACE * TICKS + 1e-9, "faster than the pace: " + along);
            if (lastS > easeEnds && g.travelled() < g.length() - easeEnds - PACE * TICKS) {
                // cruising: every step the same length along the way, over the corners too
                assertEquals(PACE * TICKS, along, 1e-9, "uneven step at " + lastS);
            }
            last = p;
            lastS = g.travelled();
            steps++;
        }
        assertTrue(g.done());
        assertEquals(15.5, last[0], 1e-9);
        assertEquals(8.5, last[2], 1e-9);
        // the two right-angled corners are walked round: a little shorter than the 23 blocks of their points
        assertTrue(g.length() < 23.0 && g.length() > 22.6, "the way's length " + g.length());
    }

    @Test
    void easesInAndOut() {
        Gait g = zigzag();
        double prev = 0.0;
        double first = -1.0;
        for (int i = 0; i < 4; i++) {
            g.step(TICKS, 0f);
            if (first < 0) {
                first = g.speed();
            }
            assertTrue(g.speed() >= prev - 1e-12, "slowed down while setting off");
            prev = g.speed();
        }
        assertTrue(first < PACE, "no ease from a standstill");
        assertTrue(first >= Gait.MIN_SPEED, "a creep, not a step");
        // the last metres: the pace falls toward the stop
        while (g.length() - g.travelled() > 2.0) {
            g.step(TICKS, 0f);
        }
        double before = g.speed();
        boolean slower = false;
        while (!g.done()) {
            g.step(TICKS, 0f);
            if (!g.done()) {
                assertTrue(g.speed() <= before + 1e-12, "sped up while stopping");
                slower |= g.speed() < before - 1e-12;
                before = g.speed();
            }
        }
        assertTrue(slower, "no ease into the stop");
    }

    @Test
    void theHeadTurnsAsAHeadTurns() {
        Gait g = zigzag();
        float yaw = -90f;
        boolean turnedEarly = false;
        while (!g.done()) {
            double[] p = g.step(TICKS, 0f);
            float now = (float) p[3];
            float d = Math.abs(Gait.wrap(now - yaw));
            assertTrue(d <= Gait.TURN_RATE * TICKS + 1e-3, "the facing jumped " + d + " degrees");
            if (p[0] < 10.5 - 0.05 && Math.abs(Gait.wrap(now + 90f)) > 1f) {
                turnedEarly = true; // still on the first leg, already turning into the corner
            }
            yaw = now;
        }
        assertTrue(turnedEarly, "the head did not look into the corner before the body reached it");
        assertEquals(-90f, yaw, 1e-3f, "it should end facing along its last leg");
    }

    @Test
    void aGlanceStaysWithinANeck() {
        Gait g = new Gait(new double[][] {{0.5, 65, 0.5}, {30.5, 65, 0.5}}, PACE, -90f);
        for (int i = 0; i < 40; i++) {
            g.step(TICKS, 120f);
        }
        assertEquals(-90f + Gait.GLANCE_MAX, g.yaw(), 1e-3f);
        for (int i = 0; i < 20; i++) {
            g.step(TICKS, 0f);
        }
        assertEquals(-90f, g.yaw(), 1e-3f, "back to the way after the glance");
    }

    @Test
    void theLegFollowsTheWay() {
        Gait g = zigzag();
        int leg = 0;
        while (!g.done()) {
            g.step(TICKS, 0f);
            assertTrue(g.leg() >= leg && g.leg() <= 2, "leg went back or past the way");
            leg = g.leg();
        }
        assertEquals(2, leg);
    }

    @Test
    void cornersAreWalkedRoundNotCut() {
        java.util.List<double[]> way = new java.util.ArrayList<>();
        java.util.List<Integer> legs = new java.util.ArrayList<>();
        double[][] pts = {{0.5, 65, 0.5}, {10.5, 65, 0.5}, {10.5, 65, 8.5}, {10.7, 65, 9.5}};
        Gait.round(pts, way, legs);
        assertEquals(0.5, way.get(0)[0], 1e-12);
        assertEquals(10.7, way.get(way.size() - 1)[0], 1e-12, "the way ends on its last point");
        for (double[] p : way) {
            // never further inside the corner (10.5, 0.5) than 0.16 blocks: the way's clearance holds
            double off = Math.hypot(p[0] - 10.5, p[2] - 0.5);
            if (off < Gait.ROUND) {
                assertTrue(p[0] <= 10.5 + 1e-9 && p[2] >= 0.5 - 1e-9 && 10.5 - p[0] + p[2] - 0.5 >= 0.0);
                assertTrue(Math.abs((10.5 - p[0]) - (p[2] - 0.5)) <= 0.45 && off >= 0.15, "cut too deep: " + off);
            }
        }
        // the slight bend at (10.5, 8.5) (11 degrees) is rounded, a straight point would be kept
        int bend = 0;
        for (double[] p : way) {
            bend += Math.abs(p[2] - 8.5) < 0.6 && Math.abs(p[0] - 10.5) < 0.3 ? 1 : 0;
        }
        assertTrue(bend > 1);
        // the legs: the points of the way as given, walked toward in turn
        int last = 0;
        for (int leg : legs) {
            assertTrue(leg >= last && leg <= 2, "the leg went back: " + legs);
            last = leg;
        }
        assertEquals(2, last);
    }

    @Test
    void theLastStepComesAlongThePostsFacing() {
        // a post at (5.5, 9.5) facing south (yaw 0): a way coming in from the west needs a step from the north
        double[] p = Gait.approach(new double[] {0.5, 65, 9.5}, new double[] {5.5, 65, 9.5}, 0f, 0.9, 35f);
        assertNotNull(p);
        assertEquals(5.5, p[0], 1e-9);
        assertEquals(8.6, p[2], 1e-9);
        // coming from the north already: nothing to add
        assertNull(Gait.approach(new double[] {5.5, 65, 2.5}, new double[] {5.5, 65, 9.5}, 0f, 0.9, 35f));
    }

    @Test
    void aPivotIsAShuffleOnTheSpot() {
        assertEquals(0.0, Gait.pivot(0.0), 1e-12);
        assertEquals(0.0, Gait.pivot(1.0), 1e-12);
        assertEquals(-1.0, Gait.pivot(0.5), 1e-12);
        // out and in again over the turn's 2-tick steps (always an even number): every step the same share, fast
        // enough each tick for the client to turn the body (more than 0.05 blocks a tick), never a jump
        for (int asked : new int[] {1, 5, 6, 9, 12}) {
            int steps = Gait.pivotSteps(asked);
            assertEquals(0, steps % 2, "an odd pivot stands still halfway");
            assertTrue(steps >= Gait.PIVOT_STEPS && steps >= asked);
            double prev = 0.0;
            for (int i = 1; i <= steps; i++) {
                double now = Gait.PIVOT * Gait.pivot(i / (double) steps);
                double rate = Math.abs(now - prev) / TICKS;
                if (steps == Gait.PIVOT_STEPS) {
                    assertTrue(rate > 0.05, "too slow to turn the body: " + rate + " at step " + i);
                }
                assertTrue(Math.abs(now - prev) <= Gait.PIVOT / 2, "pivot jumped");
                prev = now;
            }
            assertEquals(0.0, prev, 1e-12, "the pivot ends off its spot");
        }
    }

    /**
     * What a 1.21.1 client makes of the steps: every teleport (one each {@link LifeDirector#PERIOD} ticks) is glided to
     * over three ticks (LivingEntity#lerpTo with 3 steps, as ClientPacketListener#handleTeleportEntity asks), and the
     * limb swing of a remote player eases toward min(4 x blocks moved that tick, 1) by 0.4 a tick
     * (LivingEntity#calculateEntityAnimation, WalkAnimationState#update). Its legs swing by that, its stride's
     * frequency by the sum of it.
     */
    private static final class Client {
        double x;
        double z;
        double tx;
        double tz;
        int lerp;
        double limbs;

        Client(double x, double z) {
            this.x = x;
            this.z = z;
            this.tx = x;
            this.tz = z;
        }

        void teleport(double nx, double nz) {
            tx = nx;
            tz = nz;
            lerp = 3;
        }

        /** One client tick: blocks moved. */
        double tick() {
            double ox = x;
            double oz = z;
            if (lerp > 0) {
                x += (tx - x) / lerp;
                z += (tz - z) / lerp;
                lerp--;
            }
            double moved = Math.hypot(x - ox, z - oz);
            limbs += (Math.min(1.0, moved * 4.0) - limbs) * 0.4;
            return moved;
        }
    }

    @Test
    void theClientSeesASteadyStride() {
        Gait g = zigzag();
        Client c = new Client(0.5, 0.5);
        java.util.List<Double> limbs = new java.util.ArrayList<>();
        java.util.List<Double> moved = new java.util.ArrayList<>();
        int tick = 0;
        while (tick < 2000 && (!g.done() || tick % TICKS != 0 || limbs.size() < 2 || limbs.get(limbs.size() - 1) > 0.01)) {
            if (tick % TICKS == 0 && !g.done()) {
                double[] p = g.step(TICKS, 0f);
                c.teleport(p[0], p[2]);
            }
            moved.add(c.tick());
            limbs.add(c.limbs);
            tick++;
        }
        int n = limbs.size();
        double stride = Math.min(1.0, 4.0 * PACE);
        double most = 0.0;
        for (int i = 1; i < n; i++) {
            double jerk = Math.abs(limbs.get(i) - limbs.get(i - 1));
            most = Math.max(most, jerk);
            // setting off: the swing grows by at most a seventh of the stride a tick; the stop is a step, the client's
            // easing settles the legs over the next few ticks (a player who stops drops from a full stride)
            assertTrue(jerk <= (i < 40 ? stride / 7.0 : 0.12), "the limbs jerked by " + jerk + " at tick " + i);
        }
        int still = n - 1;
        while (still > 0 && moved.get(still - 1) == 0.0) {
            still--;
        }
        assertTrue(limbs.get(Math.min(n - 1, still + 6)) <= 0.05, "the legs swung on for more than six ticks");
        // cruising (past the ease, before the stop): a steady stride, and fast enough each tick for the client to turn
        // the body along the way (more than 0.05 blocks a tick)
        // round the corners too (Gait.round: walked round, the stride dips by about a twentieth there; a
        // right angle walked onto its point and off again dipped the stride by a fifth)
        int walked = (int) Math.ceil(g.length() / PACE);
        for (int i = 25; i < walked - 25; i++) {
            assertEquals(stride, limbs.get(i), 0.06 * stride, "an uneven stride at tick " + i);
            assertTrue(moved.get(i) > 0.05, "too slow to turn the body at tick " + i + ": " + moved.get(i));
        }
        // and it comes to rest: the legs stop with the feet
        assertTrue(limbs.get(n - 1) <= 0.01, "the legs kept swinging after the stop");
        assertTrue(most > 0.0, "the legs never moved");
    }

    @Test
    void theWalkSwingsTheLimbs() {
        // the client's limb swing is min(4 x blocks a tick, 1): a calm walk shows a clear stride
        assertTrue(Math.min(1.0, 4.0 * LifeDirector.WALK) >= 0.4);
        assertTrue(LifeDirector.WALK <= 0.13, "a stroll, not a run");
    }
}
