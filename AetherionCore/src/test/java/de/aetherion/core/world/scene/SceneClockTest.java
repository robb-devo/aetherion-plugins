package de.aetherion.core.world.scene;

import de.aetherion.core.world.scene.SceneClock.Pose;
import de.aetherion.core.world.scene.SceneClock.Rock;
import de.aetherion.core.world.scene.SceneClock.Steps;
import de.aetherion.core.world.scene.SceneClock.Track;
import de.aetherion.core.world.scene.SceneClock.Windows;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The scenes' clock: state at any tick from the full time alone, day wraps, the six-day boat, tracks and windows. */
class SceneClockTest {

    @Test
    void cycleTickIsTheFullTimeOnTheCycle() {
        assertEquals(0, SceneClock.cycleTick(0, 1, 0));
        assertEquals(1000, SceneClock.cycleTick(24_000L * 37 + 1000, 1, 0));
        // the shipwright's boat: six days, the same tick every six days, a new day every 24000
        int days = 6;
        assertEquals(3 * 24_000 + 500, SceneClock.cycleTick(24_000L * (6 * 11 + 3) + 500, days, 0));
        assertEquals(SceneClock.cycleTick(123_456L, days, 0), SceneClock.cycleTick(123_456L + 6 * 24_000L * 5, days, 0));
        // a shift moves the cycle's start; the time before it (and below zero) wraps backwards
        assertEquals(6 * 24_000 - 100, SceneClock.cycleTick(0, days, 100));
        assertEquals(23_900, SceneClock.cycleTick(-100, 1, 0));
        assertEquals(0, SceneClock.cycleTick(5, 0, 5));          // no days is one day
    }

    @Test
    void dayTickWrapsAtMidnightOfTheClock() {
        assertEquals(0, SceneClock.dayTick(24_000));
        assertEquals(18_000, SceneClock.dayTick(24_000L * 1000 + 18_000));
        assertEquals(23_999, SceneClock.dayTick(-1));
    }

    @Test
    void windowsWrapPastTheRingsEnd() {
        assertTrue(SceneClock.within(13_000, 12_500, 23_500, SceneClock.DAY));
        assertFalse(SceneClock.within(23_500, 12_500, 23_500, SceneClock.DAY));   // to is not in
        assertTrue(SceneClock.within(23_000, 22_000, 1_000, SceneClock.DAY));     // over the day's end
        assertTrue(SceneClock.within(500, 22_000, 1_000, SceneClock.DAY));
        assertFalse(SceneClock.within(1_000, 22_000, 1_000, SceneClock.DAY));
        assertFalse(SceneClock.within(5, 7, 7, SceneClock.DAY));                  // empty
        assertTrue(SceneClock.within(24_000 + 13_000, 12_500, 23_500, SceneClock.DAY));
        Windows w = new Windows(new int[] {1_000, 2_000, 20_000, 3_00}, SceneClock.DAY);
        assertTrue(w.contains(1_500));
        assertTrue(w.contains(23_000));
        assertTrue(w.contains(100));
        assertFalse(w.contains(5_000));
        assertTrue(Windows.ALWAYS.contains(17));
    }

    @Test
    void passedCountsEachMomentOnceGoingForward() {
        int size = SceneClock.DAY;
        assertTrue(SceneClock.passed(1_000, 997, 1_000, size));
        assertFalse(SceneClock.passed(997, 997, 1_000, size));              // from is not in: it was rung before
        assertTrue(SceneClock.passed(0, 23_998, 1, size));                  // over the day's end
        assertTrue(SceneClock.passed(23_999, 23_998, 1, size));
        assertFalse(SceneClock.passed(5, 23_998, 1, size));
        // every tick of a day is passed exactly once by runs of three ticks
        int hits = 0;
        for (int t = 0; t < size; t += 3) {
            hits += SceneClock.passed(6_000, t, (t + 3) % size, size) ? 1 : 0;
        }
        assertEquals(1, hits);
    }

    @Test
    void turnsGoTheShortWay() {
        assertEquals(20.0, SceneClock.turn(170, -170), 1e-6);
        assertEquals(-20.0, SceneClock.turn(-170, 170), 1e-6);
        assertEquals(90.0, SceneClock.turn(0, 90), 1e-6);
        assertEquals(-179.0, SceneClock.wrap(181), 1e-6);
        assertEquals(0.0, SceneClock.wrap(720), 1e-6);
    }

    @Test
    void stepsHoldUntilTheNextAndWrapToTheLast() {
        Steps<Integer> s = new Steps<>(new int[] {1_000, 6_500, 8_000}, new Integer[] {1, 2, 0});
        assertEquals(0, s.at(500));             // before the first step the last one holds (set the day before)
        assertEquals(1, s.at(1_000));
        assertEquals(1, s.at(6_499));
        assertEquals(2, s.at(6_500));
        assertEquals(0, s.at(23_999));
        assertEquals(2, s.index(23_999));
        assertFalse(s.constant());
        assertThrows(IllegalArgumentException.class, () -> new Steps<>(new int[] {5, 1}, new Integer[] {1, 2}));
    }

    @Test
    void fiveDayBoatGrowsADayAtATime() {
        // the slip's boat: keel, ribs, planks, deck, paint (days 1..5), launched on day 6
        int d = SceneClock.DAY;
        Steps<String> stage = new Steps<>(new int[] {0, d, 2 * d, 3 * d, 4 * d, 5 * d + 1_500},
                new String[] {"keel", "ribs", "planks", "deck", "paint", "launched"});
        String[] seen = new String[7];
        for (int day = 0; day < 7; day++) {
            long full = 24_000L * (6 * 40 + day) + 500;                  // half an hour after six of that day
            seen[day] = stage.at(SceneClock.cycleTick(full, 6, 0));
        }
        assertEquals("keel", seen[0]);
        assertEquals("paint", seen[4]);
        assertEquals("paint", seen[5]);                                // the sixth morning before the launch
        assertEquals("keel", seen[6]);                                 // and a new keel the week after
        assertEquals("launched", stage.at(SceneClock.cycleTick(24_000L * 5 + 2_000, 6, 0)));
    }

    @Test
    void trackInterpolatesAndHoldsItsEnds() {
        Track t = new Track(new float[] {
                1_000, 0, 63, 0, 170, 0,
                1_100, 10, 63, 0, -170, 0,
                1_300, 10, 63, 20, -170, 4});
        Pose a = t.pose(0);
        assertEquals(0.0, a.x(), 1e-6);
        assertEquals(170f, a.yaw(), 1e-4);
        Pose mid = t.pose(1_050);
        assertEquals(5.0, mid.x(), 1e-6);
        assertEquals(180f, Math.abs(mid.yaw()), 1e-3);                 // the short way, through 180
        Pose b = t.pose(1_200);
        assertEquals(10.0, b.z(), 1e-6);
        assertEquals(2f, b.pitch(), 1e-6);
        Pose end = t.pose(9_999);
        assertEquals(20.0, end.z(), 1e-6);
        assertTrue(end.near(new Pose(10.001, 63, 20.004, -170.05f, 4f)));
        assertFalse(end.near(new Pose(10.1, 63, 20, -170, 4)));
        assertEquals(1_000, t.first());
        assertEquals(1_300, t.last());
        assertThrows(IllegalArgumentException.class, () -> new Track(new float[] {5, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0}));
    }

    @Test
    void sampledPathStaysOnItsCurve() {
        // scenes.py samples curves every few blocks; a straight line between keys is then near the curve
        int n = 24;
        float[] keys = new float[n * Track.STRIDE];
        for (int i = 0; i < n; i++) {
            double a = Math.PI / 2 * i / (n - 1);                         // a quarter circle of radius 12
            keys[i * 6] = i * 40;
            keys[i * 6 + 1] = (float) (12 * Math.cos(a));
            keys[i * 6 + 2] = 63;
            keys[i * 6 + 3] = (float) (12 * Math.sin(a));
            keys[i * 6 + 4] = (float) Math.toDegrees(a);
        }
        Track t = new Track(keys);
        for (int tick = 0; tick <= 40 * (n - 1); tick += 7) {
            Pose p = t.pose(tick);
            assertEquals(12.0, Math.hypot(p.x(), p.z()), 0.05);
        }
    }

    @Test
    void rockSwingsOnlyInItsHours() {
        Rock r = new Rock(10f, 40, new Windows(new int[] {6_000, 6_200}, SceneClock.DAY));
        assertEquals(0f, r.at(5_990), 1e-6);
        assertEquals(10f, r.at(6_010), 1e-4);                          // a quarter period in: full swing
        assertEquals(0f, r.at(6_020), 1e-4);
        assertEquals(-10f, r.at(6_030), 1e-4);
        assertEquals(0f, r.at(6_210), 1e-6);
    }
}
