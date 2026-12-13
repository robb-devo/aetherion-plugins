package de.aetherion.foraging;

/**
 * Fell vocabulary. Since 2026-11-27 a fell is a number of hits on the trunk (see {@link FellAim}); the gold spot
 * on the trunk replaces the old Perfect ring. Before that (A-51) a fell was aimed: the cutter looked where the tree
 * should fall. The bar up top reads {@code Fall  ➜ lane clear · on the gold ring · hit again  ✦N}; {@code ✦N} is
 * the running streak of clean fells. The Perfect ring's size is counted in steps (the old window cells),
 * so every skill, mark and streak bonus that widened the window now widens the ring.
 */
final class ForagingStrike {

    /** Streak that widens the Perfect ring by one step — same number as fishing's hot water. */
    static final int HOT_STREAK = 5;
    /** Best Foraging skill level that permanently widens the Perfect ring by one step. */
    static final int WIDE_WINDOW_LEVEL = 50;
    private static final int MAX_ZONE = 8;

    private ForagingStrike() {
    }

    static int zoneSize(int configured) {
        return Math.max(3, Math.min(MAX_ZONE, configured));
    }

    /**
     * The same line for the focus element under the crosshair, whose bar draws the notches itself:
     * {@code Fällen  3/5 · schlag weiter auf den Stamm}.
     */
    static String notchLine(boolean de, int hits, int needed, boolean glow, int streak) {
        return "§2" + (de ? "Fällen" : "Fell") + "  " + notchWords(de, hits, needed, glow, streak);
    }

    private static String notchWords(boolean de, int hits, int needed, boolean glow, int streak) {
        StringBuilder out = new StringBuilder();
        out.append("§f").append(hits).append("§8/§7").append(needed).append(" §8· ");
        if (glow) {
            out.append(de ? "§6✦ triff die leuchtende Stelle: zählt doppelt" : "§6✦ hit the glowing spot: counts twice");
        } else if (hits >= needed - 1) {
            out.append(de ? "§fnoch ein Schlag!" : "§fone more hit!");
        } else {
            out.append(de ? "§eschlag weiter auf den Stamm" : "§ekeep hitting the trunk");
        }
        out.append(streakTag(streak));
        return out.toString();
    }

    /** Look-ahead: an axe on a living trunk, before the first hit. */
    static String previewTitle(boolean de, int streak) {
        return "§2" + (de ? "Fällen" : "Fell") + "  §aREADY §8· §e"
                + (de ? "auf den Stamm schlagen, bis er fällt" : "hit the trunk until it falls")
                + streakTag(streak);
    }

    /** Same tree, but it is still resting for this player. */
    static String coolingTitle(boolean de, long secondsLeft) {
        long sec = Math.max(1L, secondsLeft);
        return "§2" + (de ? "Fällen" : "Fell") + "  §c" + sec + "s §8· §7" + (de ? "andere Bäume sind frei" : "other trees free");
    }

    static String streakTag(int streak) {
        if (streak < 2) {
            return "";
        }
        return (streak >= HOT_STREAK ? "  §6✦" : "  §e✦") + streak;
    }
}
