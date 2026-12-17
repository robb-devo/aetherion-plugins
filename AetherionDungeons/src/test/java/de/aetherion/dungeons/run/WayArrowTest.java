package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The arrow on the mission card (2026-12-17): eighths clockwise from where the player looks. Minecraft's yaw is 0 to
 * the south (+z) and grows turning right (90 west, 180 north, 270 east).
 */
class WayArrowTest {

    @Test
    void theArrowTurnsWithTheView() {
        // looking south
        assertEquals("↑", Run.arrow(0f, 0, 10));
        assertEquals("→", Run.arrow(0f, -10, 0));
        assertEquals("←", Run.arrow(0f, 10, 0));
        assertEquals("↓", Run.arrow(0f, 0, -10));
        assertEquals("↗", Run.arrow(0f, -10, 10));
        assertEquals("↖", Run.arrow(0f, 10, 10));
        // looking north, west, east: the same spot south of the player
        assertEquals("↓", Run.arrow(180f, 0, 10));
        assertEquals("←", Run.arrow(90f, 0, 10));
        assertEquals("→", Run.arrow(-90f, 0, 10));
        assertEquals("→", Run.arrow(270f, 0, 10));
        // yaw past a full turn and a little off the eighth still round to the nearest
        assertEquals("↑", Run.arrow(360f + 20f, 0, 10));
        assertEquals("↗", Run.arrow(-20f, -10, 10));
    }
}
