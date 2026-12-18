package de.aetherion.quests.isle;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One player's day at the notice board: the job held (one at a time), how far it is, and the jobs done today. The
 * turn of the day clears it all: what was taken yesterday is off the board with yesterday's jobs (pre-beta, no old
 * data is carried over). Pure, so the rules are tested; {@link BoardJobs} keeps one per player and saves it.
 *
 * <p>One job at a time, so the HUD stays clean: a held job has its card top right like a quest, and three cards of
 * one board next to a quest's and the errands' would bury the quest; the three jobs are also small enough to be done
 * one after the other in an evening.
 */
public final class BoardLedger {

    /** Why a job could not be taken. */
    public enum Refusal {
        /** Not one of today's three. */
        NOT_TODAY,
        /** Done today already: each of today's jobs once a day. */
        DONE_TODAY,
        /** Another job is held (one at a time). */
        HOLDING
    }

    private LocalDate day;
    private String held;
    private int count;
    private long lead;
    private String quest;
    private final Set<String> done = new LinkedHashSet<>();

    public BoardLedger(LocalDate day) {
        this.day = day;
    }

    /**
     * The turn of the day: a ledger of another day starts over. True when something was dropped by it (a held job, or
     * jobs done), so the player can be told.
     */
    public boolean rollTo(LocalDate today) {
        if (today == null || today.equals(day)) {
            return false;
        }
        boolean had = held != null || !done.isEmpty();
        day = today;
        held = null;
        count = 0;
        lead = 0L;
        quest = null;
        done.clear();
        return had;
    }

    /** Null when {@code id} may be taken now, else why not. */
    public Refusal check(String id, Collection<String> today) {
        if (id == null || today == null || !today.contains(id)) {
            return Refusal.NOT_TODAY;
        }
        if (done.contains(id)) {
            return Refusal.DONE_TODAY;
        }
        if (held != null && !held.equals(id)) {
            return Refusal.HOLDING;
        }
        return null;
    }

    /**
     * Takes {@code id} (a job held already stays as it is). {@code questNow}: the quest held at this moment, for the
     * lead ({@link ErrandTrack}: what was taken up last leads the arrows).
     */
    public Refusal take(String id, Collection<String> today, long now, String questNow) {
        Refusal refusal = check(id, today);
        if (refusal != null) {
            return refusal;
        }
        if (!id.equals(held)) {
            held = id;
            count = 0;
        }
        lead = now;
        quest = questNow;
        return null;
    }

    /** Lets the held job go: it is open again today, its progress is gone. */
    public String drop() {
        String was = held;
        held = null;
        count = 0;
        lead = 0L;
        quest = null;
        return was;
    }

    /** Counts {@code n} more for the held job (kills, things made), at most {@code cap}. The new count. */
    public int add(int n, int cap) {
        if (held == null || n <= 0) {
            return count;
        }
        count = Math.min(Math.max(cap, 0), count + n);
        return count;
    }

    /** The held job is done: it goes on today's done list. Its id, or null when none was held. */
    public String complete() {
        String was = held;
        if (was != null) {
            done.add(was);
        }
        held = null;
        count = 0;
        lead = 0L;
        quest = null;
        return was;
    }

    /** The held job takes the lead again (asked about at the board). */
    public void lead(long now, String questNow) {
        if (held != null) {
            lead = now;
            quest = questNow;
        }
    }

    public LocalDate day() {
        return day;
    }

    public String held() {
        return held;
    }

    public int count() {
        return count;
    }

    public long leadSince() {
        return lead;
    }

    public String questThen() {
        return quest;
    }

    public boolean done(String id) {
        return done.contains(id);
    }

    public Set<String> doneToday() {
        return Set.copyOf(done);
    }

    /** Nothing held and nothing done: no need to keep the ledger. */
    public boolean blank() {
        return held == null && done.isEmpty();
    }

    // ------------------------------------------------------------------ the file (board-jobs.yml)

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("day", day == null ? null : day.toString());
        if (held != null) {
            out.put("held", held);
            out.put("count", count);
            out.put("lead", lead);
            if (quest != null) {
                out.put("quest", quest);
            }
        }
        if (!done.isEmpty()) {
            out.put("done", new ArrayList<>(done));
        }
        return out;
    }

    /** Reads a saved ledger; a ledger of another day than {@code today} comes back blank. */
    public static BoardLedger fromMap(Map<?, ?> map, LocalDate today) {
        BoardLedger ledger = new BoardLedger(today);
        if (map == null) {
            return ledger;
        }
        Object rawDay = map.get("day");
        LocalDate saved;
        try {
            saved = rawDay == null ? null : LocalDate.parse(String.valueOf(rawDay));
        } catch (java.time.format.DateTimeParseException ex) {
            saved = null;
        }
        if (saved == null || !saved.equals(today)) {
            return ledger;
        }
        Object held = map.get("held");
        if (held != null && !String.valueOf(held).isBlank()) {
            ledger.held = String.valueOf(held);
            ledger.count = map.get("count") instanceof Number n ? Math.max(0, n.intValue()) : 0;
            ledger.lead = map.get("lead") instanceof Number n ? n.longValue() : 0L;
            Object quest = map.get("quest");
            ledger.quest = quest == null ? null : String.valueOf(quest);
        }
        if (map.get("done") instanceof List<?> list) {
            for (Object o : list) {
                if (o != null) {
                    ledger.done.add(String.valueOf(o));
                }
            }
        }
        return ledger;
    }
}
