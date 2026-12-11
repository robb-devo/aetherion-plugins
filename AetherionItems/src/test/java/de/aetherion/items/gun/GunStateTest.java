package de.aetherion.items.gun;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The trigger's gate (live bug 2026-12-11: a fresh gun swallowed every pull until its holder dropped an item). */
class GunStateTest {

    private static GunState held() {
        GunState s = new GunState(6);
        s.active = true;
        return s;
    }

    @Test
    void aFreshGunFiresAtAnyTick() {
        for (long tick : new long[] {0L, 1L, 20L, 72_000L, 50_000_000L}) {
            assertFalse(held().triggerBlocked(tick), "tick " + tick);
        }
    }

    @Test
    void aDropSwallowsOnlyItsOwnSwing() {
        GunState s = held();
        s.lastDrop = 500L;
        assertTrue(s.triggerBlocked(500L));
        assertTrue(s.triggerBlocked(501L));
        assertFalse(s.triggerBlocked(502L));
    }

    @Test
    void oneClickCountsOnceAndAPutAwayGunNever() {
        GunState s = held();
        s.lastTrigger = 900L;
        assertTrue(s.triggerBlocked(900L));
        assertFalse(s.triggerBlocked(901L));
        s.active = false;
        assertTrue(s.triggerBlocked(950L));
    }

    @Test
    void neverIsLongAgoWithoutOverflow() {
        assertTrue(0L - GunState.NEVER > 100_000L);
    }
}
