package de.aetherion.items.stash;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The waiting pages: forty stacks a spread, left page first, the spine free, and a click finds its stack again. */
class StashMenuSlotsTest {

    @Test
    void fortyStacksASpreadOffTheSpine() {
        Set<Integer> used = new HashSet<>();
        for (int k = 0; k < 40; k++) {
            int slot = StashMenu.waitingSlot(k);
            assertTrue(slot >= 0 && slot < 45, "slot " + slot);
            assertTrue(slot % 9 != 4, "spine " + slot);
            assertTrue(used.add(slot), "twice " + slot);
            assertEquals(k < 20, slot % 9 < 4, "left page first: " + k);
        }
        assertEquals(40, used.size());
    }

    @Test
    void aClickFindsItsStack() {
        for (int page = 0; page < 3; page++) {
            for (int k = 0; k < 40; k++) {
                assertEquals(page * 40 + k, StashMenu.waitingIndex(page, StashMenu.waitingSlot(k)));
            }
        }
        assertEquals(-1, StashMenu.waitingIndex(0, 4));
        assertEquals(-1, StashMenu.waitingIndex(0, 45));
        assertEquals(-1, StashMenu.waitingIndex(0, -1));
    }
}
