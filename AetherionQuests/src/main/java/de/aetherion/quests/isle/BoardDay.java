package de.aetherion.quests.isle;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The notice board's day and its three jobs (round islewalk; Robb, 2026-12-18: "öffnet das echt iwie jeden tag 3
 * aufträge, von random iwie 10-20?"). Pure, so the draw and the turn of the day are tested.
 *
 * <p>The day turns at 06:00 in Berlin, not at midnight: players play late into the night, and a job taken at half
 * past eleven should still be today's job at one. Summer time moves nothing: the turn is at 06:00 on the wall clock.
 *
 * <p>The draw is the same for everyone and needs no file: the pool is dealt like a deck, one deck per cycle of
 * {@code pool / 3} days, three jobs a day, so no job comes back before every other job of the pool was up. The three
 * of a day are of three kinds where the deck allows it ("von allem"), and the first day of a cycle never repeats a
 * job of the day before. The deck is shuffled from the cycle's number and the pool's salt only.
 */
public final class BoardDay {

    public static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    public static final LocalTime TURN = LocalTime.of(6, 0);
    public static final int PER_DAY = 3;

    private BoardDay() {
    }

    /** The board day at {@code now}: before 06:00 Berlin it is still the day before. */
    public static LocalDate dayOf(Instant now) {
        LocalDateTime local = LocalDateTime.ofInstant(now, ZONE);
        return local.toLocalTime().isBefore(TURN) ? local.toLocalDate().minusDays(1) : local.toLocalDate();
    }

    /** When board day {@code day} begins (its 06:00 in Berlin). */
    public static Instant turnOf(LocalDate day) {
        return day.atTime(TURN).atZone(ZONE).toInstant();
    }

    /** The next turn of the day after {@code now}. */
    public static Instant nextTurn(Instant now) {
        return turnOf(dayOf(now).plusDays(1));
    }

    /** The ids of the day's jobs ({@link #PER_DAY}, all different; fewer only when the pool is that small). */
    public static List<String> draw(Collection<BoardJob> pool, LocalDate day, String salt) {
        List<BoardJob> cards = new ArrayList<>(pool == null ? List.of() : pool);
        cards.sort(Comparator.comparing(BoardJob::id));
        if (cards.size() <= PER_DAY) {
            List<String> all = new ArrayList<>();
            for (BoardJob job : cards) {
                all.add(job.id());
            }
            return all;
        }
        int days = cards.size() / PER_DAY;
        long epoch = day.toEpochDay();
        long cycle = Math.floorDiv(epoch, days);
        int slot = (int) Math.floorMod(epoch, (long) days);
        List<List<BoardJob>> dealt = deal(cards, cycle, days, salt);
        List<String> out = new ArrayList<>();
        for (BoardJob job : dealt.get(slot)) {
            out.add(job.id());
        }
        return out;
    }

    /**
     * One cycle's days. The last day is dealt first, from the deck's bottom (so it depends on the cycle's own deck
     * only); the first day keeps clear of the last day of the cycle before; the days between take the deck in order.
     */
    static List<List<BoardJob>> deal(List<BoardJob> cards, long cycle, int days, String salt) {
        List<BoardJob> deck = deck(cards, cycle, salt);
        List<BoardJob> last = pick(reversed(deck), Set.of());
        List<BoardJob> rest = new ArrayList<>(deck);
        rest.removeAll(last);
        Set<String> before = ids(pick(reversed(deck(cards, cycle - 1, salt)), Set.of()));
        List<List<BoardJob>> out = new ArrayList<>();
        for (int d = 0; d < days - 1; d++) {
            List<BoardJob> today = pick(rest, d == 0 ? before : Set.of());
            rest.removeAll(today);
            out.add(today);
        }
        out.add(last);
        return out;
    }

    private static List<BoardJob> deck(List<BoardJob> cards, long cycle, String salt) {
        List<BoardJob> deck = new ArrayList<>(cards);
        long seed = cycle * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L ^ (salt == null ? 0 : salt.hashCode());
        Collections.shuffle(deck, new Random(seed));
        return deck;
    }

    /**
     * Three from the top of {@code cards}: first of three kinds and not in {@code avoid}, then any kind not in
     * {@code avoid}, then whatever is left.
     */
    static List<BoardJob> pick(List<BoardJob> cards, Set<String> avoid) {
        List<BoardJob> out = new ArrayList<>();
        Set<BoardJob.Kind> kinds = new HashSet<>();
        for (BoardJob job : cards) {
            if (out.size() < PER_DAY && !avoid.contains(job.id()) && kinds.add(job.kind())) {
                out.add(job);
            }
        }
        for (BoardJob job : cards) {
            if (out.size() < PER_DAY && !avoid.contains(job.id()) && !out.contains(job)) {
                out.add(job);
            }
        }
        for (BoardJob job : cards) {
            if (out.size() < PER_DAY && !out.contains(job)) {
                out.add(job);
            }
        }
        return out;
    }

    private static List<BoardJob> reversed(List<BoardJob> list) {
        List<BoardJob> out = new ArrayList<>(list);
        Collections.reverse(out);
        return out;
    }

    private static Set<String> ids(List<BoardJob> jobs) {
        Set<String> out = new HashSet<>();
        for (BoardJob job : jobs) {
            out.add(job.id());
        }
        return out;
    }
}
