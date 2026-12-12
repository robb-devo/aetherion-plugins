package de.aetherion.items.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.core.api.HudStage;

import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * The scroll's words (2026-12-12; Robb: the cards were cut off): every row wraps to the paper, the paper holds five
 * lines, the hint goes before words do, and what cannot fit is cut once, on "..", never wider than the paper.
 */
class ScrollLayoutTest {

    private static HudStage.Scroll scroll(List<String> rows, String hint) {
        return new HudStage.Scroll("HEADER", "Title", rows, hint, 0, 200);
    }

    private static void fits(ScreenArt.ScrollLines written) {
        for (String line : written.lines()) {
            assertTrue(HudPen.textWidth(line, false) <= HudStage.SCROLL_TEXT_PX, "too wide: " + line);
        }
        assertTrue(written.lines().size() <= HudStage.SCROLL_MAX_LINES);
    }

    @Test
    void shortRowsStayAsTheyAre() {
        ScreenArt.ScrollLines out = ScreenArt.scrollLines(scroll(List.of("+250 Coins  ·  +120 Mining XP",
                "Next: Brann at the Deep Forge"), "Sneak to close"));
        fits(out);
        assertEquals(List.of("+250 Coins  ·  +120 Mining XP", "Next: Brann at the Deep Forge", "Sneak to close"),
                out.lines());
        assertEquals(2, out.hint());
    }

    @Test
    void longRowsWrapInsteadOfBeingCut() {
        String next = "Next: the Rite Warden at the powder altar, past the three burnt carts and the old gate";
        ScreenArt.ScrollLines out = ScreenArt.scrollLines(scroll(List.of("Right-click a surface: latch and pull.",
                "Sneak lets go.", next), "Sneak to close"));
        fits(out);
        String all = String.join(" ", out.lines());
        assertTrue(all.contains("Sneak lets go."));
        assertTrue(all.contains("the old gate"), "the sentence arrives whole: " + out.lines());
        assertFalse(all.contains(".."), "nothing is cut: " + out.lines());
    }

    @Test
    void hintGoesFirstWhenThePaperIsFull() {
        List<String> rows = List.of("one two three four five six seven eight nine ten eleven twelve thirteen fourteen",
                "fifteen sixteen seventeen eighteen nineteen twenty twentyone twentytwo twentythree twentyfour");
        ScreenArt.ScrollLines out = ScreenArt.scrollLines(scroll(rows, "Sneak to close"));
        fits(out);
        assertEquals(-1, out.hint(), "no room: the hint is not written when the words need the paper");
    }

    @Test
    void whatCannotFitIsCutOnceOnTheLastLine() {
        StringBuilder long_ = new StringBuilder();
        for (int i = 0; i < 80; i++) {
            long_.append("word").append(i).append(' ');
        }
        ScreenArt.ScrollLines out = ScreenArt.scrollLines(scroll(List.of(long_.toString()), "Sneak to close"));
        fits(out);
        assertEquals(HudStage.SCROLL_MAX_LINES, out.lines().size());
        assertTrue(out.lines().get(out.lines().size() - 1).endsWith(".."));
        for (String line : out.lines().subList(0, out.lines().size() - 1)) {
            assertFalse(line.endsWith(".."));
        }
    }

    @Test
    void aWordWiderThanThePaperIsBrokenNotLost() {
        String giant = "Donaudampfschifffahrtsgesellschaftskapitaensmuetzenabzeichenhersteller"
                + "Donaudampfschifffahrtsgesellschaftskapitaensmuetze";
        ScreenArt.ScrollLines out = ScreenArt.scrollLines(scroll(List.of(giant), ""));
        fits(out);
        assertEquals(giant, String.join("", out.lines()));
    }

    @Test
    void aLongTitleTakesTwoLinesOrWritesPlain() {
        HudStage.Scroll scroll = new HudStage.Scroll("Quest abgeschlossen", "Die Diamant-Spitzhacke, vollständig geschmiedet",
                List.of("+250 Münzen"), "", 0, 200);
        ScreenArt.ScrollLines out = ScreenArt.scrollLines(scroll);
        assertEquals(2, out.title().size(), out.title().toString());
        for (String line : out.title()) {
            assertTrue(HudPen.textWidth(line, out.bold()) <= HudStage.SCROLL_TEXT_PX);
        }
        assertEquals("Die Diamant-Spitzhacke, vollständig geschmiedet", String.join(" ", out.title()));
        ScreenArt.ScrollLines short_ = ScreenArt.scrollLines(new HudStage.Scroll("H", "Otto's First Order", List.of(), "", 0, 200));
        assertEquals(List.of("Otto's First Order"), short_.title());
        assertTrue(short_.bold());
    }

    @Test
    void aSeparatorNeverEndsALine() {
        String rewards = "+250 Münzen  ·  +120 Bergbau-EXP  ·  Diamant-Spitzhacke  ·  Kupferbarren  ·  Eisenbarren";
        for (String line : ScreenArt.wrapLines(rewards, 150, false)) {
            assertFalse(line.endsWith("·"), line);
            assertFalse(line.startsWith("·"), line);
        }
    }

    @Test
    void germanStrandStatusLinesFit() {
        // the longest "Als Nächstes" a card hands over today
        ScreenArt.ScrollLines out = ScreenArt.scrollLines(scroll(List.of("Als Nächstes: der Rite Warden am Pulver-Altar"),
                "Schleichen oder Linksklick: schließen"));
        fits(out);
        assertFalse(String.join(" ", out.lines()).contains(".."));
        assertTrue(out.hint() >= 0 || out.lines().size() == HudStage.SCROLL_MAX_LINES);
    }
}
