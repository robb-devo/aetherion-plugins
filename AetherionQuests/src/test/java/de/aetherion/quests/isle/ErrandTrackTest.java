package de.aetherion.quests.isle;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The island errands as tracked quests: which lead wins, and what a card says (round islelife). */
class ErrandTrackTest {

    /** Six pixels a character: close enough to the vanilla font for the layout's rules. */
    private static final ToIntFunction<String> WIDTH = s -> s.replaceAll("§.", "").length() * 6;

    private static ErrandTrack.Open open(String id, long lead, String quest) {
        return new ErrandTrack.Open(id, lead, quest);
    }

    @Test
    void nothingHeldNothingLeads() {
        assertNull(ErrandTrack.leader(List.of(), null));
        assertNull(ErrandTrack.leader(null, "first_shift"));
    }

    @Test
    void anErrandWithoutAQuestLeads() {
        assertEquals("swarm_season", ErrandTrack.leader(List.of(open("swarm_season", 100, null)), null));
        assertEquals("swarm_season", ErrandTrack.leader(List.of(open("swarm_season", 100, null)), " "));
    }

    @Test
    void anErrandTakenUpWhileTheQuestWasHeldLeadsOverIt() {
        assertEquals("swarm_season",
                ErrandTrack.leader(List.of(open("swarm_season", 100, "first_shift")), "first_shift"));
        assertEquals("swarm_season",
                ErrandTrack.leader(List.of(open("swarm_season", 100, "First_Shift")), "first_shift"));
    }

    @Test
    void aQuestTakenUpAfterTheErrandLeads() {
        // the errand was accepted with no quest held; now a quest is held: it came later and leads
        assertNull(ErrandTrack.leader(List.of(open("swarm_season", 100, null)), "first_shift"));
        // the quest held now is another than the one held when the errand took the lead
        assertNull(ErrandTrack.leader(List.of(open("swarm_season", 100, "first_shift")), "lesson_boost"));
    }

    @Test
    void theNewestErrandLeadsAndHandsBackWhenDone() {
        List<ErrandTrack.Open> held = new ArrayList<>();
        held.add(open("swarm_season", 100, "first_shift"));
        held.add(open("gull_thief", 200, "first_shift"));
        assertEquals("gull_thief", ErrandTrack.leader(held, "first_shift"));
        // the gull thief is done: the swarm (taken up after the quest as well) leads again
        held.remove(1);
        assertEquals("swarm_season", ErrandTrack.leader(held, "first_shift"));
        // the swarm is done too: back to the tracked quest
        held.clear();
        assertNull(ErrandTrack.leader(held, "first_shift"));
    }

    @Test
    void aQuestBetweenTwoErrandsTakesTheLeadWhenTheNewerIsDone() {
        // swarm accepted with no quest, then the quest, then the gull thief while the quest was held
        List<ErrandTrack.Open> held = new ArrayList<>();
        held.add(open("swarm_season", 100, null));
        held.add(open("gull_thief", 300, "first_shift"));
        assertEquals("gull_thief", ErrandTrack.leader(held, "first_shift"));
        held.remove(1);
        assertNull(ErrandTrack.leader(held, "first_shift"));
        // the quest is finished and nothing else is held: the swarm leads again
        assertEquals("swarm_season", ErrandTrack.leader(held, null));
    }

    @Test
    void askingAboutAnErrandTakesTheLeadBack() {
        List<ErrandTrack.Open> held = new ArrayList<>();
        held.add(open("swarm_season", 100, null));
        assertNull(ErrandTrack.leader(held, "first_shift"));
        // "About that errand…" with the quest held: the errand took the lead at 500 with that quest
        held.set(0, open("swarm_season", 500, "first_shift"));
        assertEquals("swarm_season", ErrandTrack.leader(held, "first_shift"));
    }

    @Test
    void aTieIsDecidedTheSameWayEveryTime() {
        List<ErrandTrack.Open> held = List.of(open("swarm_season", 100, null), open("gull_thief", 100, null));
        assertEquals("gull_thief", ErrandTrack.leader(held, null));
        assertEquals("gull_thief", ErrandTrack.leader(List.of(held.get(1), held.get(0)), null));
    }

    @Test
    void hintsAreLaidIntoRowsThatFit() {
        // the whole hint takes three rows of 21 characters: its first sentence fits in two
        List<String> rows = ErrandTrack.rows("Start at the Fish Hall. Gulls never skip lunch.", 128, 2, WIDTH);
        assertEquals(List.of("Start at the Fish", "Hall."), rows);
        // wide enough: all of it
        assertEquals(List.of("Start at the Fish Hall. Gulls", "never skip lunch."),
                ErrandTrack.rows("Start at the Fish Hall. Gulls never skip lunch.", 180, 2, WIDTH));
        for (String row : ErrandTrack.rows("The second is the tall one, south-east of here.", 128, 2, WIDTH)) {
            assertTrue(WIDTH.applyAsInt(row) <= 128, row);
        }
    }

    @Test
    void aLongHintKeepsItsFirstSentenceOrIsCut() {
        String hint = "The tallest tree stands south-west of the house. Look up at its crown from here.";
        // its first sentence fits in three rows of 21 characters
        assertEquals(List.of("The tallest tree", "stands south-west of", "the house."), ErrandTrack.rows(hint, 128, 3, WIDTH));
        // in two it is cut, with an ellipsis that still fits
        List<String> rows = ErrandTrack.rows(hint, 128, 2, WIDTH);
        assertEquals(2, rows.size());
        assertEquals("The tallest tree", rows.get(0));
        assertTrue(rows.get(1).endsWith("\u2026"), rows.get(1));
        assertTrue(WIDTH.applyAsInt(rows.get(1)) <= 128, rows.get(1));
        List<String> one = ErrandTrack.rows(hint, 128, 1, WIDTH);
        assertEquals(1, one.size());
        assertTrue(one.get(0).endsWith("\u2026"), one.get(0));
        assertTrue(WIDTH.applyAsInt(one.get(0)) <= 128, one.get(0));
        assertTrue(ErrandTrack.rows("", 128, 2, WIDTH).isEmpty());
        assertTrue(ErrandTrack.rows(hint, 128, 0, WIDTH).isEmpty());
    }

    @Test
    void shortHintsStayWholeLongOnesKeepTheirFirstSentence() {
        assertEquals("Start at the Fish Hall.", ErrandTrack.shortHint("Start at the Fish Hall.", 40));
        assertEquals("Start at the Fish Hall.", ErrandTrack.shortHint("Start at the Fish Hall. Gulls never skip lunch.", 30));
        String cut = ErrandTrack.shortHint("A hint without any sentence end that goes on and on and on", 20);
        assertTrue(cut.endsWith("\u2026"), cut);
        assertTrue(cut.length() <= 21, cut);
        assertEquals("", ErrandTrack.shortHint(null, 10));
    }

    @Test
    void theHeadDropsTheWordWhenItWouldNotFit() {
        assertEquals("§6Errand §8· §fSwarm Season §71/3", ErrandTrack.head("Errand", "Swarm Season", 1, 3, null, 200, WIDTH));
        assertEquals("§fOdds Mulligan's Long Shot §70/1 §8· §c1:05",
                ErrandTrack.head("Errand", "Odds Mulligan's Long Shot", 0, 1, "1:05", 128, WIDTH));
        assertEquals("§fSwarm Season §73/3", ErrandTrack.head("Errand", "Swarm Season", 7, 3, null, 200, null)
                .replace("§6Errand §8· ", ""));
    }

    @Test
    void theCardShowsTheHintOrTheWayBackAndTheLeadsWay() {
        String head = "§fSwarm Season §71/3";
        String active = ErrandTrack.card(head, List.of("The hive yard,", "north-west."), false, "Back to Hettie.", " §8· §e↗ §742m");
        assertEquals("§fSwarm Season §71/3 §8¦ §7The hive yard, §8¦ §7north-west. §8· §e↗ §742m", active);
        String ready = ErrandTrack.card(head, List.of("ignored"), true, "Back to Hettie.", "");
        assertEquals("§fSwarm Season §71/3 §8¦ §aBack to Hettie.", ready);
        assertFalse(ready.contains("ignored"));
    }

    @Test
    void arrowsPointTheWayTheyShould() {
        // facing south (yaw 0): ahead is +z, east (+x) is to the left
        assertEquals("\u2191", ErrandTrack.arrow(0f, 0, 10));
        assertEquals("\u2190", ErrandTrack.arrow(0f, 10, 0));
        assertEquals("\u2192", ErrandTrack.arrow(0f, -10, 0));
        assertEquals("\u2193", ErrandTrack.arrow(0f, 0, -10));
        // facing west (yaw 90): ahead is -x
        assertEquals("\u2191", ErrandTrack.arrow(90f, -10, 0));
    }

    @Test
    void clockAndStrip() {
        assertEquals("1:05", ErrandTrack.clock(65));
        assertEquals("45s", ErrandTrack.clock(45));
        assertEquals("0s", ErrandTrack.clock(-3));
        assertEquals(0.0f, ErrandTrack.progress(0, 3, false));
        assertEquals(2 / 3f, ErrandTrack.progress(2, 3, false), 1e-6);
        assertEquals(1.0f, ErrandTrack.progress(2, 3, true));
        assertEquals(0.0f, ErrandTrack.progress(0, 0, false));
    }
}
