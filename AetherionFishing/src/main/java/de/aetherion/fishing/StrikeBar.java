package de.aetherion.fishing;

/**
 * The reel track's rules: {@link #SIZE} cells, a green window, the gold spot in its middle, the streak's {@code ✦N}
 * tag. The focus element draws it (FishingHud); the words live there, in both languages.
 */
final class StrikeBar {

    static final int SIZE = 21;
    /** Streak that earns "hot water": one extra lure fish and one extra green cell. */
    static final int HOT_STREAK = 5;
    /** Share of the strike budget after which the bar reads "slipping" (shared with the fell bar). */
    static final double SLIP_SHARE = 0.72d;
    private static final int MAX_ZONE = 8;

    private StrikeBar() {
    }

    static int zoneSize(double catchStat) {
        return Math.max(3, Math.min(MAX_ZONE, 3 + (int) Math.floor(catchStat / 28.0d)));
    }

    /** Hot-water streak widens the window by one cell (still capped). */
    static int zoneSize(double catchStat, int streak) {
        int base = zoneSize(catchStat);
        return streak >= HOT_STREAK ? Math.min(MAX_ZONE + 1, base + 1) : base;
    }

    static int randomZoneStart(int zoneSize, java.util.Random random) {
        int max = SIZE - zoneSize - 1;
        if (max <= 1) {
            return 1;
        }
        return 1 + random.nextInt(max);
    }

    static boolean inZone(int marker, int zoneStart, int zoneSize) {
        return marker >= zoneStart && marker < zoneStart + zoneSize;
    }

    /** Single gold cell at the heart of the window. */
    static int perfectCell(int zoneStart, int zoneSize) {
        return zoneStart + Math.max(0, zoneSize) / 2;
    }

    /** First gold cell when the perfect spot is {@code width} cells wide (always inside the window). */
    static int perfectStart(int zoneStart, int zoneSize, int width) {
        int w = Math.max(1, Math.min(width, zoneSize));
        int start = perfectCell(zoneStart, zoneSize) - (w - 1) / 2;
        return Math.max(zoneStart, Math.min(start, zoneStart + zoneSize - w));
    }

    static boolean onPerfect(int marker, int zoneStart, int zoneSize, int width) {
        int start = perfectStart(zoneStart, zoneSize, width);
        return marker >= start && marker < start + Math.max(1, Math.min(width, zoneSize));
    }

    static String streakTag(int streak) {
        if (streak < 2) {
            return "";
        }
        return (streak >= HOT_STREAK ? "  §6✦" : "  §e✦") + streak;
    }

    static double strikeProgress(int marker) {
        if (SIZE <= 1) {
            return 0.0d;
        }
        return Math.max(0.0d, Math.min(1.0d, marker / (double) (SIZE - 1)));
    }
}
