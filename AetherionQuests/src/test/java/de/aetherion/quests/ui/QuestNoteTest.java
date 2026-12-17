package de.aetherion.quests.ui;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestNoteTest {

    @Test
    void blankRowsAreLeftOutAndColoursRead() {
        var rows = QuestNote.components(Arrays.asList("§cNeed Level §f5§c.", "", null, "  ", "§8Requires: §7Lv §f5"));
        assertEquals(2, rows.size());
        assertEquals("Need Level 5.", PlainTextComponentSerializer.plainText().serialize(rows.get(0)));
        assertEquals("Requires: Lv 5", PlainTextComponentSerializer.plainText().serialize(rows.get(1)));
        assertTrue(QuestNote.components(null).isEmpty());
    }

    @Test
    void longerNotesStayLonger() {
        assertEquals(160, QuestNote.ticksFor(160, 1));
        assertEquals(240, QuestNote.ticksFor(160, 3));
        assertEquals(20, QuestNote.ticksFor(0, 0));
    }
}
