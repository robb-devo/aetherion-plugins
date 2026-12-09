package de.aetherion.items.world;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The catcher's arithmetic: what a kill is worth, and that the taught order names exactly the four rite bosses. */
class SpiritCatcherTest {

    @Test
    void harderMonstersFillTheCatcherFaster() {
        assertEquals(1, SpiritCatcher.worth(WildlifeLooks.TIER_NORMAL));
        assertEquals(2, SpiritCatcher.worth(WildlifeLooks.TIER_STURDY));
        assertEquals(4, SpiritCatcher.worth(WildlifeLooks.TIER_BRUTE));
    }

    @Test
    void aVialTakesAFewMinutesOfTheFirstField() {
        // fifteen plain kills at most; with the restless ones about thirteen
        assertEquals(15, SpiritCatcher.VIAL);
        double perKill = 1.0 + SpiritCatcher.RESTLESS;
        assertTrue(SpiritCatcher.VIAL / perKill > 12.0 && SpiritCatcher.VIAL / perKill < 15.0);
    }

    @Test
    void theOrderNamesTheFourRiteBosses() {
        Set<String> pool = new HashSet<>();
        for (BorderlandsRiteService.SpiritBoss boss : BorderlandsRiteService.T1) {
            pool.add(boss.id());
        }
        assertEquals(pool, new HashSet<>(SpiritCatcher.ORDER));
        assertEquals(4, SpiritCatcher.ORDER.size());
        assertEquals("bridge_troll", SpiritCatcher.ORDER.get(0), "the first rite is the Bridge Troll");
        for (String id : SpiritCatcher.ORDER) {
            assertTrue(BorderlandsRiteService.isRiteBoss(id));
        }
    }
}
