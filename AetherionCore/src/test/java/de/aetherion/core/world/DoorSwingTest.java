package de.aetherion.core.world;

import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The swinging doors' poses agree with the block models door_props.py writes: the display's leaf stands where the
 * block's leaf stands, shut and open, for both hinges and every facing.
 */
class DoorSwingTest {

    private static final float EPS = 1.0e-3f;

    /** Where a leaf-space point (px, hinge at x 0 for the left leaf, x 16 for the right) ends up in the block. */
    private static Vector3f at(int facingY, boolean right, boolean open, float lx, float lz) {
        Transformation t = DoorSwing.pose(facingY, right, open);
        float pivot = right ? 14.5f : 1.5f;
        // the leaf model's middle is its hinge axis; the right rotation only undoes the display's own half turn
        Vector3f p = new Vector3f((lx - pivot) / 16f, 0f, (lz - 1.5f) / 16f);
        return t.getLeftRotation().transform(p).add(t.getTranslation());
    }

    private static void near(float x, float z, Vector3f v) {
        assertEquals(x, v.x * 16f, 16f * EPS, "x");
        assertEquals(z, v.z * 16f, 16f * EPS, "z");
    }

    @Test
    void eastLeftShutLiesOnTheWestFaceAndOpensToTheNorth() {
        // block model: shut leaf space (x, z) -> (3 - z, x); open left = leaf space
        near(3f, 16f, at(0, false, false, 16f, 0f));
        near(0f, 0f, at(0, false, false, 0f, 3f));
        near(16f, 0f, at(0, false, true, 16f, 0f));
        near(0f, 3f, at(0, false, true, 0f, 3f));
    }

    @Test
    void eastRightShutLiesOnTheWestFaceAndOpensToTheSouth() {
        // right leaf space is mirrored (hinge at x 16); open right = (16 - x, 16 - z)
        near(3f, 0f, at(0, true, false, 0f, 0f));
        near(0f, 16f, at(0, true, false, 16f, 3f));
        near(16f, 16f, at(0, true, true, 0f, 0f));
        near(0f, 13f, at(0, true, true, 16f, 3f));
    }

    @Test
    void facingTurnsTheDoorClockwiseLikeTheBlockstate() {
        // y 90: (x, z) -> (16 - z, x)
        near(0f, 3f, at(90, false, false, 16f, 0f));
        near(16f, 16f, at(90, false, true, 16f, 0f));
        // y 180 and 270
        near(13f, 0f, at(180, false, false, 16f, 0f));
        near(16f, 13f, at(270, false, false, 16f, 0f));
    }
}
