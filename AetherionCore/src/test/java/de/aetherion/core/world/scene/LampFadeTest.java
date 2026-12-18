package de.aetherion.core.world.scene;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A lamp's fade (round islewalk): light and look ramp together, evenly to the eye, both ways, never backwards. */
class LampFadeTest {

    private static final int IN = 60;
    private static final int OUT = 80;

    /** The brightness the client draws a light level at (LightTexture: f / (4 - 3f)), the eye's measure here. */
    private static double seen(int level) {
        double f = level / 15.0;
        return f / (4.0 - 3.0 * f);
    }

    @Test
    void lightingClimbsEveryLevelOnceAndEndsFull() {
        int last = 0;
        int changes = 0;
        for (long t = 1000; t <= 1000 + IN; t++) {
            int level = LampFade.level(LampFade.glow(true, 1000, IN, t), 15);
            assertTrue(level >= last, "never darker while it lights (tick " + t + ")");
            assertTrue(level - last <= 4, "no leap of light (tick " + t + ": " + last + " -> " + level + ")");
            changes += level != last ? 1 : 0;
            last = level;
        }
        assertEquals(15, last);
        assertTrue(changes <= 15, "at most one block change a level: " + changes);
        assertEquals(0, LampFade.level(LampFade.glow(true, 1000, IN, 1000), 15));
        assertEquals(15, LampFade.level(LampFade.glow(true, 1000, IN, 5000), 15));
    }

    @Test
    void theGlowTheEyeSeesGrowsEvenly() {
        // the brightness drawn follows the time: never more than one level's step from the straight line
        for (long t = 0; t <= IN; t++) {
            double want = t / (double) IN;
            int level = LampFade.level(LampFade.glow(true, 0, IN, t), 15);
            double step = Math.max(seen(Math.min(15, level + 1)) - seen(level), seen(level) - seen(Math.max(0, level - 1)));
            assertEquals(want, seen(level), step, "tick " + t);
        }
        // and the inverse holds level by level
        for (int level = 0; level <= 15; level++) {
            assertEquals(level, LampFade.level(LampFade.glowOf(level, 15), 15));
        }
    }

    @Test
    void goingOutIsTheWayBack() {
        int last = 15;
        for (long t = 0; t <= OUT; t++) {
            int level = LampFade.level(LampFade.glow(false, 0, OUT, t), 15);
            assertTrue(level <= last, "never brighter while it goes out (tick " + t + ")");
            last = level;
        }
        assertEquals(0, last);
        for (long t = 0; t <= 40; t++) {
            assertEquals(LampFade.glow(true, 0, 40, t), LampFade.glow(false, 0, 40, 40 - t), 1.0e-12);
        }
    }

    @Test
    void lookFollowsTheLightUnlitDimLit() {
        int last = LampFade.UNLIT;
        for (int level = 0; level <= 15; level++) {
            int look = LampFade.look(level, 15);
            assertTrue(look >= last, "the looks come in order");
            last = look;
        }
        assertEquals(LampFade.UNLIT, LampFade.look(0, 15));
        assertEquals(LampFade.UNLIT, LampFade.look(3, 15));
        assertEquals(LampFade.DIM, LampFade.look(4, 15));
        assertEquals(LampFade.DIM, LampFade.look(10, 15));
        assertEquals(LampFade.LIT, LampFade.look(11, 15));
        assertEquals(LampFade.LIT, LampFade.look(15, 15));
        // a lamp whose light cannot fade switches its look with it
        assertEquals(LampFade.LIT, LampFade.look(1, 0));
        assertEquals(LampFade.UNLIT, LampFade.look(0, 0));
        // while it lights: unlit, then dim for a good while, then lit; each look shown once
        int changes = 0;
        last = LampFade.UNLIT;
        int dimTicks = 0;
        for (long t = 0; t <= IN; t++) {
            int look = LampFade.look(LampFade.level(LampFade.glow(true, 0, IN, t), 15), 15);
            changes += look != last ? 1 : 0;
            dimTicks += look == LampFade.DIM ? 1 : 0;
            last = look;
        }
        assertEquals(2, changes, "two model changes a fade");
        assertTrue(dimTicks >= IN / 4, "the half-lit glass shows for a while: " + dimTicks + " ticks");
    }

    @Test
    void aFadeTurnedRoundGoesOnFromWhereItIs() {
        for (long at = 0; at <= IN; at += 3) {
            double glow = LampFade.glow(true, 0, IN, at);
            long start = LampFade.startFor(false, glow, OUT, at);
            assertEquals(glow, LampFade.glow(false, start, OUT, at), 1.0 / OUT + 1.0e-9, "turned at " + at);
            int before = LampFade.level(glow, 15);
            int after = LampFade.level(LampFade.glow(false, start, OUT, at + 1), 15);
            assertTrue(after <= before && before - after <= 2, "no jump when it turns round at " + at);
        }
        // from a lamp that stands lit or dark, the start is the fade's own
        assertEquals(500, LampFade.startFor(true, 0.0, IN, 500));
        assertEquals(500, LampFade.startFor(false, 1.0, OUT, 500));
        assertEquals(500 - IN, LampFade.startFor(true, 1.0, IN, 500));
    }

    @Test
    void dimTwinsFollowTheUnlitCodes() {
        assertEquals(9660, LampFade.dim(9500));
        assertEquals(9665, LampFade.dim(9505));
        assertEquals(9679, LampFade.dim(9519));
        assertEquals(0, LampFade.dim(9520), "the lighthouse's lamp fades by its light alone");
        assertEquals(0, LampFade.dim(0));
        assertEquals(0, LampFade.dim(8406));
    }
}
