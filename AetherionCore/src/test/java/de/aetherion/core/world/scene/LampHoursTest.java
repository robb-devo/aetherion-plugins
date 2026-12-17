package de.aetherion.core.world.scene;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Street lamps: their hours by the clock, a lamplighter's word until the lamp's own next hour. */
class LampHoursTest {

    private static final int ON = 12_600;      // 18:36
    private static final int OFF = 23_400;     // 05:24

    private static long at(long day, int tick) {
        return day * SceneClock.DAY + tick;
    }

    @Test
    void burnsFromDuskOverMidnightToDawn() {
        assertFalse(LampHours.clock(at(9, 6_000), ON, OFF));
        assertFalse(LampHours.clock(at(9, 12_599), ON, OFF));
        assertTrue(LampHours.clock(at(9, 12_600), ON, OFF));
        assertTrue(LampHours.clock(at(9, 18_000), ON, OFF));
        assertFalse(LampHours.clock(at(9, 23_400), ON, OFF));
        // hours that wrap the clock's 06:00 (a lamp put out after 06:00)
        assertTrue(LampHours.clock(at(9, 300), 12_000, 600));
        assertFalse(LampHours.clock(at(9, 700), 12_000, 600));
    }

    @Test
    void nextHourIsTheLampsOwnNextOnOrOff() {
        assertEquals(at(4, ON), LampHours.nextHour(at(4, 12_000), ON, OFF));
        assertEquals(at(4, OFF), LampHours.nextHour(at(4, ON), ON, OFF));
        assertEquals(at(5, ON), LampHours.nextHour(at(4, OFF), ON, OFF));
        assertEquals(at(5, ON), LampHours.nextHour(at(4, 23_999), ON, OFF));
    }

    @Test
    void aLamplightersWordHoldsUntilTheLampsHour() {
        long lit = at(7, 12_300);                                       // lit 300 ticks early
        assertTrue(LampHours.lit(at(7, 12_300), ON, OFF, true, lit));
        assertTrue(LampHours.lit(at(7, 12_599), ON, OFF, true, lit));
        assertTrue(LampHours.lit(at(7, 12_600), ON, OFF, true, lit));    // the clock agrees from its hour on
        assertFalse(LampHours.lit(at(7, 12_299), ON, OFF, true, lit));   // before the word: the clock
        // put out at 04:30, before its hour: dark until 05:24 and then by the clock (still dark by day)
        long out = at(7, 22_500);
        assertFalse(LampHours.lit(at(7, 22_600), ON, OFF, false, out));
        assertFalse(LampHours.lit(at(8, 1_000), ON, OFF, false, out));
        // nobody came: the lamp lights itself at its hour
        assertTrue(LampHours.lit(at(8, ON), ON, OFF, false, out));
        // a word that the lamp's hour has run past rules no longer
        assertTrue(LampHours.lit(at(9, 13_000), ON, OFF, false, at(8, 12_000)));
        // no word
        assertTrue(LampHours.lit(at(9, 13_000), ON, OFF, false, -1));
    }
}
