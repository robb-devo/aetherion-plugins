package de.aetherion.items.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class MissionWayTest {

    private static String text(List<HudText.Run> runs) {
        StringBuilder out = new StringBuilder();
        for (HudText.Run run : runs) {
            out.append(run.text());
        }
        return out.toString();
    }

    @Test
    void lessonBarArrowMovesOut() {
        List<HudText.Run> runs = List.of(
                new HudText.Run("Morningbell", 1, false),
                new HudText.Run(" · ", 2, false),
                new HudText.Run("Talk to Hilde", 3, false),
                new HudText.Run(" · ", 2, false),
                new HudText.Run("↗ ", 4, false),
                new HudText.Run("42m", 5, false));
        HudSlots.Way way = HudSlots.way(runs);
        assertEquals(1, way.direction());
        assertEquals("42m", way.metres());
        assertEquals("Morningbell · Talk to Hilde", text(way.rest()));
    }

    @Test
    void questBarBulletGoesWithTheArrow() {
        // the quest card and the next step write "Title • ↗ 42m": no lone bullet left behind (2026-12-18)
        HudSlots.Way way = HudSlots.way(List.of(new HudText.Run("Talk to Sergeant Vex", 1, false),
                new HudText.Run(" • ", 2, false), new HudText.Run("↗ ", 4, false), new HudText.Run("120m", 5, false)));
        assertEquals(1, way.direction());
        assertEquals("120m", way.metres());
        assertEquals("Talk to Sergeant Vex", text(way.rest()));
    }

    @Test
    void everyArrowHasItsEighth() {
        String arrows = "↑↗→↘↓↙←↖";
        for (int i = 0; i < 8; i++) {
            HudSlots.Way way = HudSlots.way(List.of(new HudText.Run("Go " + arrows.charAt(i) + " 7m", 0, false)));
            assertEquals(i, way.direction());
            assertEquals("7m", way.metres());
            assertEquals("Go", text(way.rest()));
        }
    }

    @Test
    void arrowWithoutMetresIsText() {
        List<HudText.Run> runs = List.of(new HudText.Run("Harbour → Market", 0, false));
        HudSlots.Way way = HudSlots.way(runs);
        assertEquals(-1, way.direction());
        assertEquals("Harbour → Market", text(way.rest()));
    }
}
