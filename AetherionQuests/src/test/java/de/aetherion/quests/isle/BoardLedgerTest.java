package de.aetherion.quests.isle;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One player's day at the board: one job at a time, each once a day, the turn clears it (round islewalk). */
class BoardLedgerTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);
    private static final List<String> TODAY = List.of("fresh_cod", "the_veil", "crawlers");

    @Test
    void oneJobAtATimeAndEachOnceADay() {
        BoardLedger ledger = new BoardLedger(DAY);
        assertEquals(BoardLedger.Refusal.NOT_TODAY, ledger.take("bread", TODAY, 1L, null));
        assertNull(ledger.take("fresh_cod", TODAY, 1L, null));
        assertEquals("fresh_cod", ledger.held());
        assertEquals(BoardLedger.Refusal.HOLDING, ledger.take("the_veil", TODAY, 2L, null));
        // taking the held one again keeps its count
        ledger.add(2, 6);
        assertNull(ledger.take("fresh_cod", TODAY, 3L, "first_shift"));
        assertEquals(2, ledger.count());
        assertEquals("first_shift", ledger.questThen());
        assertEquals("fresh_cod", ledger.complete());
        assertTrue(ledger.done("fresh_cod"));
        assertNull(ledger.held());
        assertEquals(BoardLedger.Refusal.DONE_TODAY, ledger.take("fresh_cod", TODAY, 4L, null));
        assertNull(ledger.take("the_veil", TODAY, 5L, null));
    }

    @Test
    void theCountStopsAtTheAmountAndADropStartsOver() {
        BoardLedger ledger = new BoardLedger(DAY);
        assertEquals(0, ledger.add(3, 6));
        ledger.take("crawlers", TODAY, 1L, null);
        assertEquals(3, ledger.add(3, 6));
        assertEquals(6, ledger.add(9, 6));
        assertEquals("crawlers", ledger.drop());
        assertNull(ledger.held());
        assertFalse(ledger.done("crawlers"));
        assertNull(ledger.take("crawlers", TODAY, 2L, null));
        assertEquals(0, ledger.count());
    }

    @Test
    void theTurnOfTheDayClearsItAll() {
        BoardLedger ledger = new BoardLedger(DAY);
        assertFalse(ledger.rollTo(DAY));
        ledger.take("fresh_cod", TODAY, 1L, null);
        ledger.complete();
        ledger.take("the_veil", TODAY, 2L, null);
        assertTrue(ledger.rollTo(DAY.plusDays(1)));
        assertNull(ledger.held());
        assertTrue(ledger.doneToday().isEmpty());
        assertTrue(ledger.blank());
        assertFalse(ledger.rollTo(DAY.plusDays(2)), "nothing to tell about a blank day");
    }

    @Test
    void itIsSavedForTheDayOnly() {
        BoardLedger ledger = new BoardLedger(DAY);
        ledger.take("fresh_cod", TODAY, 1L, null);
        ledger.complete();
        ledger.take("crawlers", TODAY, 77L, "first_shift");
        ledger.add(4, 6);
        Map<String, Object> saved = ledger.toMap();
        BoardLedger back = BoardLedger.fromMap(saved, DAY);
        assertEquals("crawlers", back.held());
        assertEquals(4, back.count());
        assertEquals(77L, back.leadSince());
        assertEquals("first_shift", back.questThen());
        assertTrue(back.done("fresh_cod"));
        assertTrue(BoardLedger.fromMap(saved, DAY.plusDays(1)).blank());
        assertTrue(BoardLedger.fromMap(Map.of("day", "not a day", "held", "x"), DAY).blank());
        assertTrue(BoardLedger.fromMap(null, DAY).blank());
    }

    @Test
    void theMenuReadsTheLedger() {
        BoardLedger ledger = new BoardLedger(DAY);
        List<BoardJob> jobs = BoardJob.parse("""
                p:
                  fresh_cod: {kind: gather, title: Fresh Cod, hook: H, info: I, done: D, item: COD, amount: 6, pays: {coins: 75}}
                  the_veil: {kind: find, title: Behind the Veil, hook: H, info: I, done: D, place: {name: The Veil, x: 0, y: 0, z: 0}, pays: {coins: 70}}
                """);
        BoardJob cod = jobs.get(0);
        BoardJob veil = jobs.get(1);
        assertEquals(BoardMenu.State.OPEN, BoardMenu.state(cod, ledger));
        ledger.take("fresh_cod", TODAY, 1L, null);
        assertEquals(BoardMenu.State.HELD, BoardMenu.state(cod, ledger));
        assertEquals("▸ Fresh Cod", BoardMenu.titleRow(cod, BoardMenu.State.HELD));
        ledger.complete();
        assertEquals(BoardMenu.State.DONE, BoardMenu.state(cod, ledger));
        assertEquals("✔ Fresh Cod", BoardMenu.titleRow(cod, BoardMenu.State.DONE));
        assertEquals("Find The Veil · 70 coins", BoardMenu.askRow(veil, 0));
    }
}
