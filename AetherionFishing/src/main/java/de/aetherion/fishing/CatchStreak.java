package de.aetherion.fishing;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Clean catches in a row. A miss breaks it (unless Streak Saver in the Fishing tree spares it); two idle minutes
 * let it cool off quietly.
 * Same rules as the fell streak in AetherionForaging so the loops read as one family.
 */
final class CatchStreak {

    static final long IDLE_MS = 120_000L;

    private final Map<UUID, Entry> streaks = new ConcurrentHashMap<>();

    int current(UUID playerId) {
        Entry entry = playerId == null ? null : streaks.get(playerId);
        if (entry == null) {
            return 0;
        }
        if (System.currentTimeMillis() - entry.lastMillis > IDLE_MS) {
            streaks.remove(playerId, entry);
            return 0;
        }
        return entry.count;
    }

    /** Count one success; returns the new streak. */
    int bump(UUID playerId) {
        if (playerId == null) {
            return 0;
        }
        int next = current(playerId) + 1;
        Entry before = streaks.get(playerId);
        int spared = before == null || next == 1 ? 0 : before.spared;
        streaks.put(playerId, new Entry(next, System.currentTimeMillis(), spared));
        return next;
    }

    /**
     * Streak Saver: lets a running streak survive this miss while it has spared fewer than {@code allowed} misses.
     * True when the streak stays.
     */
    boolean spare(UUID playerId, int allowed) {
        if (playerId == null || allowed <= 0 || current(playerId) <= 0) {
            return false;
        }
        Entry entry = streaks.get(playerId);
        if (entry == null || entry.spared >= allowed) {
            return false;
        }
        streaks.put(playerId, new Entry(entry.count, System.currentTimeMillis(), entry.spared + 1));
        return true;
    }

    /** Misses the running streak may still survive with {@code allowed} Streak Saver misses. */
    int spareLeft(UUID playerId, int allowed) {
        Entry entry = playerId == null ? null : streaks.get(playerId);
        return entry == null ? Math.max(0, allowed) : Math.max(0, allowed - entry.spared);
    }

    /** Break the streak; returns what was lost (0 when there was none). */
    int reset(UUID playerId) {
        int lost = current(playerId);
        if (playerId != null) {
            streaks.remove(playerId);
        }
        return lost;
    }

    void clear(UUID playerId) {
        if (playerId != null) {
            streaks.remove(playerId);
        }
    }

    void clearAll() {
        streaks.clear();
    }

    /** {@code spared}: misses this streak survived through Streak Saver. */
    private record Entry(int count, long lastMillis, int spared) {
    }
}
