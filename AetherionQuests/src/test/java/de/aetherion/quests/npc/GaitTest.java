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
        assertEquals(23.0, g.length(), 1e-9);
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
        // out and in again over the five 2-tick steps of a turn: fast enough for the client to turn the body (more
        // than 0.05 blocks a tick on the average), never a jump
        int steps = 5;
        double path = 0.0;
        double prev = 0.0;
        for (int i = 1; i <= steps; i++) {
            double now = Gait.PIVOT * Gait.pivot(i / (double) steps);
            assertTrue(Math.abs(now - prev) <= Gait.PIVOT, "pivot jumped");
            path += Math.abs(now - prev);
            prev = now;
        }
        assertTrue(path / (steps * TICKS) > 0.04, "too slow to turn the body: " + path / (steps * TICKS));
    }

    @Test
    void theWalkSwingsTheLimbs() {
        // the client's limb swing is min(4 x blocks a tick, 1): a calm walk shows a clear stride
        assertTrue(Math.min(1.0, 4.0 * LifeDirector.WALK) >= 0.4);
        assertTrue(LifeDirector.WALK <= 0.13, "a stroll, not a run");
    }
}
