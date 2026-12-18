package de.aetherion.dungeons.run.mob;

import de.aetherion.dungeons.config.Tune;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The tactics' numbers in the jar and the fan-out round a target. */
class TacticsTest {

    private static final FloorTable TABLE = new FloorTable(Tune.defaults(TacticsTest.class.getClassLoader()).floors());

    @Test
    void theJarsNumbersAreReadAndSane() {
        Tactics.Spec spec = TABLE.tactics;
        assertTrue(spec.on());
        assertTrue(spec.engage() > 0 && spec.disengage() > spec.engage());
        assertTrue(spec.rangedNear() < spec.rangedKeep() && spec.rangedKeep() < spec.rangedFar());
        assertTrue(spec.casterNear() < spec.casterKeep() && spec.casterKeep() < spec.casterFar());
        assertTrue(spec.packOrbitMin() < spec.packOrbitMax());
        // ranged kinds stand where their own moves reach
        assertTrue(TABLE.move("hook_drag").inRange(spec.rangedKeep()));
        assertTrue(TABLE.move("icicle").inRange(spec.rangedKeep()));
        assertTrue(TABLE.move("ember_lance").inRange(spec.rangedKeep()));
        // the pack circles inside its leap
        assertTrue(TABLE.move("pack_leap").inRange(spec.packOrbit()));
    }

    @Test
    void meleeMonstersOnOneLineFanOutAndKeepTheirOrder() {
        // three standing almost on one line west of the target
        double[] in = {Math.PI - 0.05, Math.PI, Math.PI + 0.05};
        double[] out = Tactics.fan(in, 65);
        double step = Math.toRadians(65);
        assertEquals(step, wrap(out[1] - out[0]), 1e-9);
        assertEquals(step, wrap(out[2] - out[1]), 1e-9);
        assertEquals(Math.PI, Math.abs(wrap(out[1])), 1e-6);
    }

    @Test
    void manyMonstersNeverMoreThanACircle() {
        double[] in = new double[8];
        double[] out = Tactics.fan(in, 65);
        assertEquals(Math.toRadians(45), out[1] - out[0], 1e-9);
    }

    private static double wrap(double a) {
        return Math.atan2(Math.sin(a), Math.cos(a));
    }
}
