package de.aetherion.items.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ExileRiftsHealthTest {

    @Test
    void coreHealthStaysUnderTheGamesLimit() {
        // core-health 2200 with the roll's top of +10% was 2420 and made setHealth throw (live log, mmo-c, 2026-12-11)
        assertTrue(ExileRifts.capHealth(2200 * 1.1) <= 2048.0);
        assertEquals(480.0, ExileRifts.capHealth(480.0), 1.0e-9);
    }
}
