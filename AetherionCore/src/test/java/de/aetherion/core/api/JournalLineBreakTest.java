package de.aetherion.core.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How a Journal line that is too long for its page breaks into two (docs/journal/STRUCTURE.md, long names). */
class JournalLineBreakTest {

    private static final int LEFT = 54;
    private static final int RIGHT = 49;

    @Test
    void aLineThatFitsStaysOne() {
        assertNull(JournalPage.twoLines("Werkbank", LEFT));
        assertNull(JournalPage.twoLines("Dialoge", RIGHT));
    }

    @Test
    void wordsBreakAtTheSpaceFirst() {
        assertArrayEquals(new String[] {"Ground", "arrows"}, JournalPage.twoLines("Ground arrows", LEFT));
        assertArrayEquals(new String[] {"Auction", "House"}, JournalPage.twoLines("Auction House", RIGHT));
    }

    @Test
    void aWordWithAHyphenOfItsOwnBreaksThere() {
        assertArrayEquals(new String[] {"Insel-", "Menü"}, JournalPage.twoLines("Insel-Menü", RIGHT));
    }

    @Test
    void aNamedBreakWins() {
        JournalPage.breaks("Weg|weiser", "Boden|pfeile", "Haupt|insel");
        assertArrayEquals(new String[] {"Weg-", "weiser"}, JournalPage.twoLines("Wegweiser", RIGHT));
        assertArrayEquals(new String[] {"Boden-", "pfeile"}, JournalPage.twoLines("Bodenpfeile", LEFT));
        assertArrayEquals(new String[] {"Haupt-", "insel"}, JournalPage.twoLines("Hauptinsel", RIGHT));
    }

    @Test
    void aLongWordDividesWhereASyllableStarts() {
        // never one letter torn off ("Gespräch-" / "e: Ruhig"), never between the letters of "ch"
        String[] talk = JournalPage.twoLines("Gespräche: Ruhig", LEFT);
        assertNotNull(talk);
        assertEquals("Gesprä-", talk[0]);
        assertTrue(talk[1].startsWith("che"), talk[1]);
        String[] long1 = JournalPage.twoLines("Sturmrufergrossschwert", LEFT);
        assertNotNull(long1);
        assertTrue(long1[0].endsWith("-"), long1[0]);
        char first = Character.toLowerCase(long1[1].charAt(0));
        assertTrue("aeiouyäöü".indexOf(first) < 0, "the second line starts a syllable: " + long1[1]);
        assertTrue(TextWidth.legacy(long1[0]) <= LEFT, long1[0]);
    }
}
