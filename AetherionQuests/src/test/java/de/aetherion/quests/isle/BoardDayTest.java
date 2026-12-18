package de.aetherion.quests.isle;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The board's day (turns 06:00 Berlin, summer time included) and its draw (round islewalk). */
class BoardDayTest {

    private static Instant berlin(int y, int mo, int d, int h, int mi) {
        return ZonedDateTime.of(y, mo, d, h, mi, 0, 0, BoardDay.ZONE).toInstant();
    }

    private static List<BoardJob> realPool() throws Exception {
        String text = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/board/jobs.yml"));
        return List.copyOf(BoardJob.pool(BoardJob.parse(text), "lullvane").values());
    }

    @Test
    void theDayTurnsAtSixInWinter() {
        assertEquals(LocalDate.of(2026, 12, 17), BoardDay.dayOf(berlin(2026, 12, 18, 5, 59)));
        assertEquals(LocalDate.of(2026, 12, 18), BoardDay.dayOf(berlin(2026, 12, 18, 6, 0)));
        assertEquals(LocalDate.of(2026, 12, 18), BoardDay.dayOf(berlin(2026, 12, 18, 23, 59)));
        assertEquals(LocalDate.of(2026, 12, 18), BoardDay.dayOf(berlin(2026, 12, 19, 1, 0)));
        // 06:00 CET is 05:00 UTC
        assertEquals(Instant.parse("2026-12-18T05:00:00Z"), BoardDay.turnOf(LocalDate.of(2026, 12, 18)));
    }

    @Test
    void theDayTurnsAtSixInSummerAndOverTheClockChanges() {
        // 06:00 CEST is 04:00 UTC
        assertEquals(Instant.parse("2026-07-01T04:00:00Z"), BoardDay.turnOf(LocalDate.of(2026, 7, 1)));
        assertEquals(LocalDate.of(2026, 6, 30), BoardDay.dayOf(Instant.parse("2026-07-01T03:59:00Z")));
        assertEquals(LocalDate.of(2026, 7, 1), BoardDay.dayOf(Instant.parse("2026-07-01T04:00:00Z")));
        // spring forward (29 March 2026, 02:00 -> 03:00): the turn is still 06:00 on the wall, 04:00 UTC
        assertEquals(Instant.parse("2026-03-29T04:00:00Z"), BoardDay.turnOf(LocalDate.of(2026, 3, 29)));
        assertEquals(LocalDate.of(2026, 3, 28), BoardDay.dayOf(Instant.parse("2026-03-29T03:30:00Z")));
        // fall back (25 October 2026): 06:00 CET is 05:00 UTC; 04:30 UTC is 05:30 CET, still the day before
        assertEquals(Instant.parse("2026-10-25T05:00:00Z"), BoardDay.turnOf(LocalDate.of(2026, 10, 25)));
        assertEquals(LocalDate.of(2026, 10, 24), BoardDay.dayOf(Instant.parse("2026-10-25T04:30:00Z")));
        // the night of the change is 23 hours long, the next one 25
        assertEquals(Instant.parse("2026-03-29T04:00:00Z"), BoardDay.nextTurn(berlin(2026, 3, 28, 12, 0)));
        assertEquals(Instant.parse("2026-10-25T05:00:00Z"), BoardDay.nextTurn(berlin(2026, 10, 24, 12, 0)));
    }

    @Test
    void theDrawIsTheSameForEveryoneAndThreeDifferentJobs() throws Exception {
        List<BoardJob> pool = realPool();
        List<BoardJob> shuffled = new ArrayList<>(pool);
        java.util.Collections.reverse(shuffled);
        for (int i = 0; i < 400; i++) {
            LocalDate day = LocalDate.of(2026, 1, 1).plusDays(i);
            List<String> drawn = BoardDay.draw(pool, day, "lullvane");
            assertEquals(3, drawn.size(), day.toString());
            assertEquals(3, new HashSet<>(drawn).size(), day + ": " + drawn);
            // the file's order and a second call change nothing
            assertEquals(drawn, BoardDay.draw(shuffled, day, "lullvane"));
            assertEquals(drawn, BoardDay.draw(pool, day, "lullvane"));
        }
    }

    @Test
    void noJobComesBackBeforeTheWholePoolWasUpAndNeverTwoDaysRunning() throws Exception {
        List<BoardJob> pool = realPool();
        Map<String, BoardJob> byId = BoardJob.pool(pool, "lullvane");
        int days = pool.size() / BoardDay.PER_DAY;
        List<String> yesterday = List.of();
        int threeKinds = 0;
        for (int i = 0; i < 365; i++) {
            LocalDate day = LocalDate.of(2026, 1, 1).plusDays(i);
            List<String> today = BoardDay.draw(pool, day, "lullvane");
            for (String id : today) {
                assertFalse(yesterday.contains(id), day + ": " + id + " was up yesterday too");
            }
            Set<BoardJob.Kind> kinds = new HashSet<>();
            for (String id : today) {
                kinds.add(byId.get(id).kind());
            }
            if (kinds.size() == 3) {
                threeKinds++;
            }
            yesterday = today;
        }
        assertTrue(threeKinds >= 300, "three kinds a day on most days, got " + threeKinds);
        // one cycle deals every job of the dealt part once
        long first = Math.floorDiv(LocalDate.of(2026, 3, 1).toEpochDay(), days) * days;
        Set<String> seen = new HashSet<>();
        for (int d = 0; d < days; d++) {
            for (String id : BoardDay.draw(pool, LocalDate.ofEpochDay(first + d), "lullvane")) {
                assertTrue(seen.add(id), id + " twice in one cycle");
            }
        }
        assertEquals(days * BoardDay.PER_DAY, seen.size());
    }

    @Test
    void aSmallPoolGivesWhatItHas() throws Exception {
        List<BoardJob> two = realPool().subList(0, 2);
        assertEquals(2, BoardDay.draw(two, LocalDate.of(2026, 12, 18), "x").size());
        assertTrue(BoardDay.draw(List.of(), LocalDate.of(2026, 12, 18), "x").isEmpty());
    }
}
