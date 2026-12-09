package de.aetherion.items.listener;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * The thrown Bridged Axe is the modelled axe now, and its pose in the air is computed, not seen. The model
 * (BossEngine/tools/bossforge/weapons.py) stands upright, its head up (+y) and its cutting edge to its own -x; an
 * item display shows a model turned half round about the vertical. The display itself looks along the throw (+z).
 */
class BridgedAxePoseTest {

    private static final Quaternionf SHOWN = new Quaternionf().rotateY((float) Math.PI);
    private static final Vector3f EDGE = new Vector3f(-1, 0, 0);
    private static final Vector3f HEAD = new Vector3f(0, 1, 0);

    private static Vector3f inTheAir(Vector3f ofTheModel, double spin, double tilt) {
        Transformation t = BridgedAxeListener.axeTransform(spin, tilt);
        Vector3f v = SHOWN.transform(new Vector3f(ofTheModel));
        return t.getLeftRotation().transform(v);
    }

    private static void assertNear(Vector3f want, Vector3f got, String what) {
        assertTrue(want.distance(got) < 1.0e-4f, what + ": wanted " + want + ", got " + got);
    }

    @Test
    void uprightTheEdgeLooksAlongTheThrow() {
        assertNear(new Vector3f(0, 0, 1), inTheAir(EDGE, 0, 0), "edge");
        assertNear(new Vector3f(0, 1, 0), inTheAir(HEAD, 0, 0), "head");
    }

    @Test
    void itTumblesForwardEdgeFirst() {
        // a quarter turn on, the head has tipped forward and the edge points down: the edge leads the turn
        assertNear(new Vector3f(0, 0, 1), inTheAir(HEAD, Math.PI / 2, 0), "head after a quarter turn");
        assertNear(new Vector3f(0, -1, 0), inTheAir(EDGE, Math.PI / 2, 0), "edge after a quarter turn");
    }

    @Test
    void lodgedTheEdgeIsInTheWoodAndTheShaftHangsBack() {
        Vector3f edge = inTheAir(EDGE, BridgedAxeListener.LODGE_LEAN, 0);
        Vector3f shaft = inTheAir(HEAD, BridgedAxeListener.LODGE_LEAN, 0).negate();
        assertTrue(edge.z > 0.5f && edge.y < -0.5f, "the edge points forward and down into what it hit: " + edge);
        assertTrue(shaft.z < -0.5f && shaft.y < -0.5f, "the shaft points back and down toward the thrower: " + shaft);
        assertTrue(Math.abs(edge.x) < 1.0e-4f, "and nothing leans sideways");
    }
}
