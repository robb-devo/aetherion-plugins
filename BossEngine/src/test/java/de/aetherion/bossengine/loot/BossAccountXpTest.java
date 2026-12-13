package de.aetherion.bossengine.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BossAccountXpTest {

    @Test
    void firstKillStaysBetween250And500() {
        for (int legacy : new int[] {0, 1000, 9000, 22000, 28000, 52000, 1_000_000}) {
            int first = BossAccountXp.firstKill(legacy);
            assertTrue(first >= 250 && first <= 500, legacy + " -> " + first);
            assertEquals(0, first % 10);
        }
    }

    @Test
    void biggerBossPaysMore() {
        assertEquals(250, BossAccountXp.firstKill(0));
        assertEquals(370, BossAccountXp.firstKill(22000));
        assertEquals(500, BossAccountXp.firstKill(52000));
    }

    @Test
    void repeatIsAFifthOfTheFirst() {
        assertEquals(50, BossAccountXp.repeatKill(0));
        assertEquals(74, BossAccountXp.repeatKill(22000));
        assertEquals(100, BossAccountXp.repeatKill(52000));
        assertTrue(BossAccountXp.REPEAT_MAX < BossAccountXp.FIRST_MIN);
    }
}
