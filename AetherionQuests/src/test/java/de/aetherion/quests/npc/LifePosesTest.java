package de.aetherion.quests.npc;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Where a sleeper lies and a sitter sits (LifePoses), the lamp a lamplighter's work leaves lit or out (LifePlan), and
 * the routine's range and walkers (LifeDirector).
 */
class LifePosesTest {

    private static final double EPS = 1.0E-6;

    /** The client lays a sleeper's head from its feet toward (-cos, sin) of its body yaw: the bed's head end. */
    @Test
    void aSleeperLiesAlongItsBed() {
        // a bed whose foot is south of its head (yaw 0 points from the head to the foot)
        LifePlan.Spot north = new LifePlan.Spot(10.5, 64.56, 20.5, 0f);
        double[] p = LifePoses.lying(north);
        assertEquals(10.5, p[0], EPS);
        assertEquals(21.5, p[2], EPS, "the feet a block toward the foot end");
        assertEquals(64.56 + LifePoses.LIE, p[1], EPS, "on the mattress, as Minecraft lays a sleeper");
        double[] head = LifePoses.headward((float) p[3]);
        assertEquals(0.0, head[0], EPS);
        assertEquals(-1.0, head[1], EPS, "the head toward the bed's head, north");
        double[] top = {p[0] + head[0] * 1.875, p[2] + head[1] * 1.875};
        assertTrue(Math.abs(top[1] - 19.625) < EPS, "the head's top lies inside the bed");

        // every way round: the feet on the foot side, the head on the head side, the body's middle near the bed's
        for (float yaw : new float[] {-180f, -135f, -90f, -45f, 0f, 45f, 90f, 135f, 180f}) {
            LifePlan.Spot bed = new LifePlan.Spot(0.5, 70.0, 0.5, yaw);
            double[] q = LifePoses.lying(bed);
            double fx = -Math.sin(Math.toRadians(yaw));
            double fz = Math.cos(Math.toRadians(yaw));
            assertEquals(1.0, (q[0] - 0.5) * fx + (q[2] - 0.5) * fz, EPS, "feet toward the foot at yaw " + yaw);
            double[] h = LifePoses.headward((float) q[3]);
            assertEquals(-1.0, h[0] * fx + h[1] * fz, EPS, "head toward the head at yaw " + yaw);
            double mid = (q[0] + h[0] * 0.9375 - 0.5) * fx + (q[2] + h[1] * 0.9375 - 0.5) * fz;
            assertTrue(Math.abs(mid) < 0.1, "the body's middle on the bed's middle at yaw " + yaw);
            assertTrue(q[3] >= -180.0 && q[3] <= 180.0);
        }
    }

    /** npc-life.sleep-pose: sit: on the long side of the bed toward its standing spot, facing out. */
    @Test
    void theEdgeOfTheBed() {
        LifePlan.Spot bed = new LifePlan.Spot(0.5, 64.56, 0.5, 0f);
        double[] right = LifePoses.edge(bed, null);
        assertEquals(64.56, right[1], EPS, "on the mattress");
        assertEquals(0.35, Math.abs(right[0] - 0.5), EPS, "on a long side");
        assertEquals(0.5, right[2], EPS);
        // it faces out, away from the bed's middle
        double ox = right[0] - 0.5;
        double fx = -Math.sin(Math.toRadians(right[3]));
        assertTrue(ox * fx > 0, "facing out");
        // the standing spot west of the bed: that side
        double[] west = LifePoses.edge(bed, new LifePlan.Point(-1.0, 64.0, 0.5));
        assertTrue(west[0] < 0.5);
        double[] east = LifePoses.edge(bed, new LifePlan.Point(2.0, 64.0, 0.5));
        assertTrue(east[0] > 0.5);
    }

    @Test
    void aLampIsLitOrOutAsThePostSays() {
        assertTrue(LifePlan.lampLit(Boolean.TRUE, 23000), "lamp_on true lights it, dawn or not");
        assertFalse(LifePlan.lampLit(Boolean.FALSE, 13000), "lamp_on false puts it out, dusk or not");
        // a version 1 plan: by the hour
        assertTrue(LifePlan.lampLit(null, 12500), "lit by evening");
        assertFalse(LifePlan.lampLit(null, 23000), "out by dawn");
        assertFalse(LifePlan.lampLit(null, 1500));
        assertTrue(LifePlan.lampLit(null, 2000), "the dawn round ends at 2000");
    }

    @Test
    void rangeAndWalkers() {
        YamlConfiguration none = new YamlConfiguration();
        assertEquals(96.0, LifeDirector.rangeOf(none), EPS, "the NPCs' view distance");
        assertEquals(12, LifeDirector.walkersOf(none));
        YamlConfiguration far = new YamlConfiguration();
        far.set("npc-life.routine-range", 500);
        far.set("npc-life.routine-walkers", 0);
        assertEquals(128.0, LifeDirector.rangeOf(far), EPS);
        assertEquals(1, LifeDirector.walkersOf(far));
        YamlConfiguration near = new YamlConfiguration();
        near.set("npc-life.routine-range", 4);
        near.set("npc-life.routine-walkers", 99);
        assertEquals(16.0, LifeDirector.rangeOf(near), EPS);
        assertEquals(32, LifeDirector.walkersOf(near));
        YamlConfiguration old = new YamlConfiguration();
        old.set("npc-life.routine-range", 48);
        assertEquals(48.0, LifeDirector.rangeOf(old), EPS, "a live config's own value stays");
    }
}
