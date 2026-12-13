package de.aetherion.items.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.core.api.HudStage;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Nothing on a popup is cut any more (Robb 2026-12-13: "zeigen nicht alles an"): Core wraps a scroll's rows the way
 * the HUD does and turns the page when they are more than the paper holds; a note turns its pages while it stays.
 */
class ScrollPagesTest {

    private static final List<String> TEXTS = List.of(
            "Wild pets are caught with a Catch Sphere. A miss rolls back to you.",
            "Journal › Charakter › Pets: deine Pets und das Aetherlex, jede Art und wo sie lebt.",
            "+250 Coins  ·  +120 XP  ·  Kupfer-Spitzhacke",
            "Donaudampfschifffahrtsgesellschaftskapitänsmützenhalterungsschraube und noch mehr",
            "Short.");

    @Test
    void coreWrapsTheScrollLikeTheHud() {
        for (String text : TEXTS) {
            assertEquals(ScreenArt.wrapLines(text, ScreenArt.SCROLL_TEXT_MAX, false), HudStage.scrollWrap(text), text);
        }
    }

    @Test
    void aPageOfWrappedLinesIsDrawnWhole() {
        // what Core hands the HUD as a page is already wrapped: the HUD writes every line as it is, nothing cut
        List<String> page = new ArrayList<>();
        for (String text : TEXTS) {
            page.addAll(HudStage.scrollWrap(text));
        }
        List<String> first = page.subList(0, HudStage.SCROLL_MAX_LINES);
        ScreenArt.ScrollLines written = ScreenArt.scrollLines(new HudStage.Scroll("H", "Title", first, "", 0, 200));
        assertEquals(first, written.lines());
    }

    @Test
    void aNoteTurnsItsPagesWhileItStays() {
        List<Integer> lines = List.of(1, 2, 3, 4, 5, 6, 7);
        assertEquals(List.of(1, 2, 3), HudSlots.page(lines, 3, 0.0));
        assertEquals(List.of(1, 2, 3), HudSlots.page(lines, 3, 0.3));
        assertEquals(List.of(4, 5, 6), HudSlots.page(lines, 3, 0.4));
        assertEquals(List.of(7), HudSlots.page(lines, 3, 0.99));
        assertEquals(List.of(7), HudSlots.page(lines, 3, 1.0));
        assertEquals(List.of(1, 2), HudSlots.page(List.of(1, 2), 3, 0.5));
        assertTrue(HudSlots.page(List.<Integer>of(), 3, 0.5).isEmpty());
    }
}
