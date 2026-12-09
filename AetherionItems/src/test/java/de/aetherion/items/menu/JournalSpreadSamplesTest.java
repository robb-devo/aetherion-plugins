package de.aetherion.items.menu;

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
import java.util.List;
import java.util.Map;

/** Writes the journal's chapter spreads for tools/render_title.py when -Djournal.spreads=<file> is set. */
class JournalSpreadSamplesTest {

    @Test
    void samples() throws IOException {
        String out = System.getProperty("journal.spreads");
        if (out == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        Map<Chapter, Look> ribbons = new EnumMap<>(Chapter.class);
        for (Chapter c : Chapter.values()) {
            ribbons.put(c, c == Chapter.TODAY ? Look.ACTIVE : c == Chapter.CODEX ? Look.NEW : Look.OPEN);
        }
        Component today = JournalPage.title(JournalPage.theme(Chapter.TODAY), "Journal · Today", ribbons, 9, -1, List.of(
                new JournalPage.Line(1, false, "Otto's order", Ink.INK),
                new JournalPage.Line(2, false, "Turn in 2", Ink.AMBER),
                new JournalPage.Line(3, false, "Level 14", Ink.INK),
                new JournalPage.Line(4, false, "Mining road", Ink.AMBER),
                new JournalPage.Line(1, true, "Teleports", Ink.INK),
                new JournalPage.Line(2, true, "Skills", Ink.INK),
                new JournalPage.Line(3, true, "Recipes", Ink.INK),
                new JournalPage.Line(4, true, "Storage", Ink.INK)));
        lines.add("today 6 P...PP.../P...P..../P...P..../P...P..../P...P..../B........\t"
                + GsonComponentSerializer.gson().serialize(today));
        Files.write(Path.of(out), lines, StandardCharsets.UTF_8);
    }
}
