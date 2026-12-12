package de.aetherion.core.world;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The turning props: the phase follows the tick, every step is the same short turn, and the way round is right. */
class PropSpinTest {

    /** What the display does to a model point with this right rotation, before scale and yaw (flip undone). */
    private static Vector3f turned(Quaternionf right, Vector3f model) {
        // the item display draws the model half round about y; the right rotation carries the flip that undoes it
        Vector3f drawn = new Quaternionf().rotateY((float) Math.PI).transform(new Vector3f(model));
        return right.transform(drawn);
    }

    @Test
    void glideIsTheTimeOfOneStep() {
        assertEquals(50, PropSpin.glideTicks(18.0));
        assertEquals(25, PropSpin.glideTicks(36.0));
        assertEquals(25, PropSpin.glideTicks(-36.0));
        assertEquals(0, PropSpin.glideTicks(0.0));
    }

    @Test
    void angleFollowsTheTickAndRepeatsAfterTwoTurns() {
        int glide = PropSpin.glideTicks(18.0);
        for (long tick = 0; tick < 4000; tick += 50) {
            // 18 deg/s = 0.9 deg per tick; on a step's first tick the angle is exactly tick * 0.9 mod 720
            assertEquals((tick * 0.9) % 720.0, PropSpin.angle(PropSpin.stepAt(tick, glide)), 1.0e-3);
        }
        assertEquals(PropSpin.angle(3), PropSpin.angle(PropSpin.stepAt(199, glide)));
        assertEquals(0f, PropSpin.angle(16));
        assertEquals(PropSpin.angle(5), PropSpin.angle(5 + 16 * 1000L));
    }

    @Test
    void everyStepIsTheSameShortTurn() {
        for (double speed : new double[] {18.0, -36.0}) {
            for (long k = 0; k < 40; k++) {
                Quaternionf a = PropSpin.right(PropSpin.angle(k), speed);
                Quaternionf b = PropSpin.right(PropSpin.angle(k + 1), speed);
                float dot = a.dot(b);
                assertTrue(dot > 0f, "step " + k + " would swing back");
                assertEquals(PropSpin.STEP, Math.toDegrees(2.0 * Math.acos(Math.min(1f, dot))), 0.05);
                assertTrue(!a.equals(b));
            }
        }
    }

    @Test
    void sailsTurnClockwiseSeenFromTheFront() {
        // seen from the model's +z: x to the right, y up; clockwise carries the top arm to the right
        Vector3f top = turned(PropSpin.right(45f, 18.0), new Vector3f(0f, 1f, 0f));
        assertTrue(top.x > 0.5f && top.y > 0.5f, top.toString());
        assertEquals(0f, top.z, 1.0e-5);
        Vector3f other = turned(PropSpin.right(45f, -18.0), new Vector3f(0f, 1f, 0f));
        assertTrue(other.x < -0.5f && other.y > 0.5f, other.toString());
        // angle 0 is the standing prop: the plain flip
        Vector3f still = turned(PropSpin.right(0f, 18.0), new Vector3f(0.3f, 1f, 0.2f));
        assertEquals(0.3f, still.x, 1.0e-5);
        assertEquals(1f, still.y, 1.0e-5);
        assertEquals(0.2f, still.z, 1.0e-5);
    }

    @Test
    void theHubStaysWhereItIs() {
        for (long k = 0; k < 16; k++) {
            Vector3f hub = turned(PropSpin.right(PropSpin.angle(k), 36.0), new Vector3f());
            assertEquals(0f, hub.length(), 1.0e-6);
            Vector3f axle = turned(PropSpin.right(PropSpin.angle(k), 36.0), new Vector3f(0f, 0f, 0.4f));
            assertEquals(0.4f, axle.z, 1.0e-5);
        }
    }
}
