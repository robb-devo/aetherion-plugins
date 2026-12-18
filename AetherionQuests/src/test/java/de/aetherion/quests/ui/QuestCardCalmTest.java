package de.aetherion.quests.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** In the Deep the quest card folds (the Undercroft) or goes away (a run), Robb 2026-12-18. */
class QuestCardCalmTest {

    private static final List<String> HIDE = List.of("deep", "aedun_*");
    private static final List<String> FOLD = List.of("deep_undercroft");

    @Test
    void runWorldsHideTheCard() {
        assertEquals(QuestProgressDisplay.Calm.HIDE, QuestProgressDisplay.calm("aedun_f2_7", HIDE, FOLD));
        assertEquals(QuestProgressDisplay.Calm.HIDE, QuestProgressDisplay.calm("deep", HIDE, FOLD));
    }

    @Test
    void theUndercroftFoldsIt() {
        assertEquals(QuestProgressDisplay.Calm.FOLD, QuestProgressDisplay.calm("deep_undercroft", HIDE, FOLD));
    }

    @Test
    void everywhereElseAsBefore() {
        assertEquals(QuestProgressDisplay.Calm.NORMAL, QuestProgressDisplay.calm("world", HIDE, FOLD));
        assertEquals(QuestProgressDisplay.Calm.NORMAL, QuestProgressDisplay.calm("lullveins", HIDE, FOLD));
        assertEquals(QuestProgressDisplay.Calm.NORMAL, QuestProgressDisplay.calm("deepish", HIDE, FOLD));
    }
}
