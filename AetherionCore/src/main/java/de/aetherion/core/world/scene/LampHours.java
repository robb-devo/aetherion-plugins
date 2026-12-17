package de.aetherion.core.world.scene;

/**
 * When a street lamp burns (round islelife, event 4): from its hour {@code on} (dusk, when its lamplighter has come
 * by) to its hour {@code off} (dawn), on the day's ring. A lamplighter may light or put it out a little earlier
 * ({@link de.aetherion.core.api.SceneAccess#lamp}); that holds until the lamp's next own hour, from which the clock
 * rules again: a lamp nobody lit by its hour lights itself, the town is never dark for want of a lamplighter.
 *
 * <p>Pure maths, no server: see LampHoursTest.
 */
public final class LampHours {

    private LampHours() {
    }

    /** Whether the clock alone says the lamp burns at this full time. */
    public static boolean clock(long fullTime, int on, int off) {
        return SceneClock.within(SceneClock.dayTick(fullTime), on, off, SceneClock.DAY);
    }

    /**
     * The first full time after {@code from} at which the lamp's own hour comes round (its {@code on} or its
     * {@code off}), so the clock rules again.
     */
    public static long nextHour(long from, int on, int off) {
        long day = Math.floorDiv(from, (long) SceneClock.DAY) * SceneClock.DAY;
        long best = Long.MAX_VALUE;
        for (int k = 0; k <= 1; k++) {
            for (int h : new int[] {on, off}) {
                long t = day + (long) k * SceneClock.DAY + Math.floorMod(h, SceneClock.DAY);
                if (t > from && t < best) {
                    best = t;
                }
            }
        }
        return best;
    }

    /**
     * Whether the lamp burns now: a lamplighter's word ({@code told}, given at {@code toldAt}; {@code toldAt} < 0:
     * none) until the lamp's next own hour after it, then the clock.
     */
    public static boolean lit(long now, int on, int off, boolean told, long toldAt) {
        if (toldAt >= 0 && now >= toldAt && now < nextHour(toldAt, on, off)) {
            return told;
        }
        return clock(now, on, off);
    }
}
