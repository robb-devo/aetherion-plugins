package de.aetherion.quests.ui;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestLogTest {

    @Test
    void everyQuestLivesInOneSection() {
        Set<String> seen = new HashSet<>();
        Set<String> sections = new HashSet<>();
        for (QuestLog.Section section : QuestLog.SECTIONS) {
            assertTrue(sections.add(section.id()), "section twice: " + section.id());
            for (String id : section.quests()) {
                assertTrue(seen.add(id), "quest in two sections: " + id);
            }
        }
        // the front page holds the "now" line and nine sections (four left under it, five right)
        assertEquals(9, QuestLog.SECTIONS.size());
    }

    @Test
    void sectionOfFallsBackToLullvane() {
        assertEquals("exile", QuestLog.sectionOf("lullaby_seed").id());
        assertEquals("mining", QuestLog.sectionOf("first_shift").id());
        assertEquals("lullvane", QuestLog.sectionOf("some_editor_quest").id());
    }

    @Test
    void areaNamesWhereAQuestWaits() {
        // the HUD card and the Journal's "Where:" for a quest of another place (2026-12-18)
        assertEquals("the Exile", QuestLog.area(null, "lullaby_captain"));
        assertEquals("the main island", QuestLog.area(null, "first_shift"));
        assertEquals("the Borderlands", QuestLog.area(null, "border_rites"));
        assertEquals("Lullvane", QuestLog.area(null, "some_editor_quest"));
    }

    @Test
    void shortTitleDropsTheLessonWord() {
        assertEquals("Steel", QuestLog.shortTitle("Lesson: Steel"));
        assertEquals("Pantry Run", QuestLog.shortTitle("Pantry Run"));
    }

    @Test
    void wrapKeepsColourAndWidth() {
        List<String> lines = QuestLog.wrap("§8Hollis Frost at the Frostpine Lodge wants one Compressed Oak, Birch, and Spruce.");
        assertTrue(lines.size() >= 2);
        for (String line : lines) {
            assertTrue(line.startsWith("§8"), line);
            assertTrue(line.replaceAll("§.", "").length() <= 36, line);
        }
    }
}
