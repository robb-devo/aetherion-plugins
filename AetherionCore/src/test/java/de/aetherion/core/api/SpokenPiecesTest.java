package de.aetherion.core.api;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The caption plate tells a long line in pieces (Robb 2026-12-13: it stopped a word before a sentence's end and said
 * the last word after a pause). A piece is a whole line, whole sentences, or an even part of one long sentence.
 */
class SpokenPiecesTest {

    private static final int LEAD = Spoken.lead("Captain Wim");

    @Test
    void aLineThatFitsTheTwoRowsStaysWhole() {
        // 88 characters: the old 84-character cut left "lands." for a piece of its own
        String line = "Good. But straw forgives. The old graveyard down the lane: put four of the dead to rest.";
        assertTrue(line.length() > 84);
        assertEquals(List.of(line), Spoken.pieces(line, LEAD));
    }

    @Test
    void longerLinesAreCutBetweenSentences() {
        String line = "Good. But straw forgives everything you do to it. The old graveyard down the lane to the "
                + "lighthouse: put four of the dead back to rest. Then come back to me and we will see.";
        List<String> pieces = Spoken.pieces(line, LEAD);
        assertTrue(pieces.size() >= 2, pieces.toString());
        for (String piece : pieces) {
            assertTrue(Spoken.fits(piece, LEAD), piece);
            char last = piece.charAt(piece.length() - 1);
            assertTrue(last == '.' || last == '!' || last == '?', "a piece ends a sentence: " + piece);
        }
        assertEquals(line, String.join(" ", pieces));
    }

    @Test
    void oneVeryLongSentenceIsCutIntoEvenParts() {
        String line = "Through the gate by the old mill, over the bridge with the broken rail, past the well where the "
                + "children throw their pennies, along the hedge that smells of rain, and down the long stair to the "
                + "harbour where the ferry waits for you with its red bell ringing.";
        List<String> pieces = Spoken.pieces(line, LEAD);
        assertTrue(pieces.size() >= 2, pieces.toString());
        int shortest = Integer.MAX_VALUE;
        int longest = 0;
        for (String piece : pieces) {
            assertTrue(Spoken.fits(piece, LEAD), piece);
            assertTrue(piece.contains(" "), "never a lone word: " + piece);
            shortest = Math.min(shortest, Spoken.width(piece));
            longest = Math.max(longest, Spoken.width(piece));
        }
        assertTrue(shortest * 2 >= longest, "parts are even: " + pieces);
        assertEquals(line, String.join(" ", pieces));
    }

    @Test
    void aShortLineIsOnePiece() {
        assertEquals(List.of("Fog on the crossing."), Spoken.pieces("Fog on the crossing.", LEAD));
    }

    @Test
    void sentencesEndOnTheirMark() {
        assertEquals(List.of("One.", "Two!", "Three?", "Four"), Spoken.sentences("One. Two! Three? Four"));
        assertEquals(List.of("v1.2 is out."), Spoken.sentences("v1.2 is out."));
    }
}
