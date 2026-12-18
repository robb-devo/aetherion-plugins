package de.aetherion.quests.isle;

import java.time.Duration;

/**
 * The words of the notice board's menu ({@link NoticeBoards}), pure so the tests read them: a job's state for this
 * player, its rows on the board and on its slip.
 */
final class BoardMenu {

    /** Where a job of today's three stands for one player. */
    enum State {
        /** Up for taking (or blocked by another held job: the slip says so). */
        OPEN,
        /** The player holds it. */
        HELD,
        /** Done today. */
        DONE
    }

    private BoardMenu() {
    }

    static State state(BoardJob job, BoardLedger ledger) {
        if (ledger == null || job == null) {
            return State.OPEN;
        }
        if (ledger.done(job.id())) {
            return State.DONE;
        }
        return job.id().equals(ledger.held()) ? State.HELD : State.OPEN;
    }

    /** "✔ Fresh Cod", "▸ Fresh Cod", "Fresh Cod". */
    static String titleRow(BoardJob job, State state) {
        return switch (state) {
            case DONE -> "✔ " + job.title();
            case HELD -> "▸ " + job.title();
            default -> job.title();
        };
    }

    /**
     * What the job asks, with the player's count while it is held ({@code have} &lt; 0: not held) and what it pays:
     * "Bring 6 Fresh Cod · 75 coins", "Defeat 6 Wall Crawlers (2/6) · 110 coins", "Find The Veil · 70 coins".
     */
    static String askRow(BoardJob job, int have) {
        String count = have >= 0 && job.kind() != BoardJob.Kind.FIND
                ? " (" + Math.min(have, job.amount()) + "/" + job.amount() + ")" : "";
        String verb = switch (job.kind()) {
            case GATHER -> "Bring ";
            case KILL -> "Defeat ";
            case DELIVER -> "Deliver ";
            case CRAFT -> "Make ";
            case FIND -> "Find ";
        };
        return verb + job.asks() + count + " · " + job.coins() + " coins";
    }

    /** Where the job ends: "Hand in at the board", "Hand over to Fenna", "Done on the spot". */
    static String endsRow(BoardJob job, String npcName) {
        return switch (job.kind()) {
            case GATHER -> "Hand in at the board";
            case KILL, CRAFT -> "Report back at the board";
            case DELIVER -> "Hand over to " + (npcName == null || npcName.isBlank() ? job.npc() : npcName);
            case FIND -> "Done on the spot";
        };
    }

    /** "80 coins · 40 EXP" (no EXP part when it pays none). */
    static String pays(BoardJob job) {
        return job.coins() + " coins" + (job.exp() > 0 ? " · " + job.exp() + " EXP" : "");
    }

    /** "New jobs in 5h 12m" / "New jobs in 40m" until the turn of the day. */
    static String untilNext(Duration left) {
        long seconds = left == null ? 0L : Math.max(0L, left.toSeconds());
        long minutes = Math.max(1L, (seconds + 59L) / 60L);
        long h = minutes / 60;
        long m = minutes % 60;
        return "New jobs at dawn, in " + (h > 0 ? h + "h " + m + "m" : m + "m");
    }

    /** What the slip says when a take is refused. */
    static String refusal(BoardLedger.Refusal refusal) {
        return switch (refusal) {
            case NOT_TODAY -> "That one came down with yesterday's jobs.";
            case DONE_TODAY -> "You did that one today already.";
            case HOLDING -> "One job at a time: finish or drop yours first.";
        };
    }
}
