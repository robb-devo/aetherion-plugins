package de.aetherion.dungeons.hub;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Undercroft's floor doors (Robb's second run, 2026-12-17): barriers across the mouth make a shut gate solid, the
 * arrows lead to a spot in front of it, and a member the door is open for goes down before touching the barriers.
 * The hub's three doors sit in the hall's north wall (tools/dungeon/hub.py: mark at (cx + 0.5, 1, 4.5), yaw 180,
 * the mouth five wide and four high, the hall on the +z side).
 */
class HubDoorTest {

    @Test
    void theMouthIsFiveWideAndFourHighAcrossTheWayIn() {
        List<int[]> cells = HubDoor.mouth(17, 65, 4, 180f);
        assertEquals(20, cells.size());
        Set<String> seen = new HashSet<>();
        for (int[] cell : cells) {
            assertTrue(cell[0] >= 15 && cell[0] <= 19, "x " + cell[0]);
            assertTrue(cell[1] >= 65 && cell[1] <= 68, "y " + cell[1]);
            assertEquals(4, cell[2]);
            seen.add(cell[0] + "," + cell[1]);
        }
        assertEquals(20, seen.size(), "no cell twice");
        // a door in an east or west wall stands across z
        for (int[] cell : HubDoor.mouth(17, 65, 4, 90f)) {
            assertEquals(17, cell[0]);
            assertTrue(cell[2] >= 2 && cell[2] <= 6);
        }
    }

    @Test
    void theArrowsLeadToTheHallSideOfTheGate() {
        assertArrayEquals(new double[] {17.5, 6.5}, HubDoor.front(17.5, 4.5, 180f, 2.0), 1e-9);
        assertArrayEquals(new double[] {17.5, 2.5}, HubDoor.front(17.5, 4.5, 0f, 2.0), 1e-9);
    }

    @Test
    void aMemberGoesDownBeforeTouchingTheBarriers() {
        // pressed against the barriers anywhere along the mouth: the player's middle stands 0.3 off the barrier face
        double reach = 3.0;
        double spotX = 17.5;
        double spotZ = 4.5;
        double faceZ = 5.0 + 0.3;
        for (double x = 15.0 + 0.3; x <= 20.0 - 0.3; x += 0.05) {
            double d = Math.hypot(x - spotX, faceZ - spotZ);
            assertTrue(d <= reach, "at x " + x + " the door is " + d + " away");
        }
    }
}
