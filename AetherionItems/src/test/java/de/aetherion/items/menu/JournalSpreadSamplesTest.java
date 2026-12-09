package de.aetherion.items.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.JournalPage.Chapter;
import de.aetherion.core.api.JournalPage.Ink;
import de.aetherion.core.api.JournalPage.Look;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The journal's spreads as the book lays them out since 2026-12-09: seven ribbons, a label too long for a line in
 * two lines. With -Djournal.spreads=<file> the titles are written for tools/render_title.py.
 */
class JournalSpreadSamplesTest {

    private static Map<Chapter, Look> ribbons(Chapter active) {
        Map<Chapter, Look> ribbons = new EnumMap<>(Chapter.class);
        for (Chapter c : Chapter.values()) {
            ribbons.put(c, c == active ? Look.ACTIVE : Look.OPEN);
        }
        return ribbons;
    }

    private static String sample(String name, Chapter chapter, String label, int strong, List<JournalPage.Line> lines) {
        Component title = JournalPage.title(JournalPage.theme(chapter), label, ribbons(chapter), strong, -1, lines);
        StringBuilder layout = new StringBuilder();
        for (int row = 0; row < 6; row++) {
            StringBuilder word = new StringBuilder(".........");
            for (JournalPage.Line line : lines) {
                if (line.row() == row) {
                    word.setCharAt(line.right() ? 5 : 0, 'P');
                }
            }
            layout.append(row == 0 ? "" : "/").append(row == 5 ? "B........" : word);
        }
        return name + " 6 " + layout + "\t" + GsonComponentSerializer.gson().serialize(title);
    }

    @Test
    void sevenRibbonsSideBySide() {
        Set<Integer> columns = new HashSet<>();
        int ribbons = 0;
        for (Chapter chapter : Chapter.values()) {
            int column = JournalPage.column(chapter);
            if (column >= 0) {
                ribbons++;
                assertTrue(columns.add(column), "one ribbon per column");
                assertEquals(chapter, JournalPage.spread(chapter), "a ribbon's chapter is its own spread");
            } else {
                assertTrue(JournalPage.column(JournalPage.spread(chapter)) >= 0, "a merged chapter has a spread with a ribbon");
            }
        }
        assertEquals(7, ribbons);
        assertEquals(8, JournalPage.column(Chapter.SETTINGS), "Settings hangs alone at the right end");
    }

    @Test
    void longLabelsBreakInsteadOfBeingCut() {
        String json = GsonComponentSerializer.gson().serialize(JournalPage.title(JournalPage.theme(Chapter.TODAY),
                "Journal · Heute", ribbons(Chapter.TODAY), -1, -1,
                List.of(new JournalPage.Line(1, false, "Kalles Schacht", Ink.INK))));
        assertTrue(json.contains("jrn_hi_1") && json.contains("jrn_lo_1"), "two lines");
        assertTrue(json.contains("\"Kalles\"") && json.contains("\"Schacht\""), "nothing lost");
        assertFalse(json.contains(".."), "nothing cut");
    }

    @Test
    void samples() throws IOException {
        String out = System.getProperty("journal.spreads");
        if (out == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(sample("heute", Chapter.TODAY, "Journal · Heute", 9, List.of(
                new JournalPage.Line(1, false, "Ottos zweiter Auftrag", Ink.INK),
                new JournalPage.Line(2, false, "2 Abgaben bereit", Ink.AMBER),
                new JournalPage.Line(3, false, "Level 14", Ink.INK),
                new JournalPage.Line(4, false, "Bergbau: Kalles Schacht", Ink.AMBER),
                new JournalPage.Line(1, true, "Teleports", Ink.INK),
                new JournalPage.Line(2, true, "Skills", Ink.INK),
                new JournalPage.Line(3, true, "Rezepte", Ink.INK),
                new JournalPage.Line(4, true, "Lager", Ink.INK))));
        lines.add(sample("charakter", Chapter.CHARACTER, "Journal · Charakter", -1, List.of(
                new JournalPage.Line(1, false, "Werte", Ink.INK),
                new JournalPage.Line(2, false, "Skills", Ink.INK),
                new JournalPage.Line(3, false, "Pets", Ink.INK),
                new JournalPage.Line(1, true, "Lager", Ink.INK),
                new JournalPage.Line(2, true, "Loadouts", Ink.INK),
                new JournalPage.Line(3, true, "Aetherlex", Ink.INK))));
        lines.add(sample("reise", Chapter.JOURNEY, "Journal · Reise", 9, List.of(
                new JournalPage.Line(1, false, "Ottos zweiter Auftrag", Ink.INK),
                new JournalPage.Line(2, false, "Das Erbe der Tiefe", Ink.INK),
                new JournalPage.Line(3, false, "Kalles Schacht", Ink.AMBER),
                new JournalPage.Line(1, true, "Codex", Ink.INK),
                new JournalPage.Line(2, true, "Meilensteine", Ink.AMBER),
                new JournalPage.Line(3, true, "Gespräche", Ink.INK),
                new JournalPage.Line(4, true, "Wegweiser", Ink.INK))));
        lines.add(sample("werkstatt", Chapter.WORKSHOP, "Journal · Werkstatt", -1, List.of(
                new JournalPage.Line(1, false, "Werkbank", Ink.INK),
                new JournalPage.Line(2, false, "Rezepte", Ink.INK),
                new JournalPage.Line(3, false, "Amboss", Ink.AMBER),
                new JournalPage.Line(1, true, "Shop", Ink.INK),
                new JournalPage.Line(2, true, "Basar", Ink.INK),
                new JournalPage.Line(3, true, "Auktionshaus", Ink.FADED))));
        Files.write(Path.of(out), lines, StandardCharsets.UTF_8);
    }
}
