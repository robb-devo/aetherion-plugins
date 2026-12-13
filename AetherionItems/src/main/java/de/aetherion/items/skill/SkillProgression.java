package de.aetherion.items.skill;

import de.aetherion.items.model.Rarity;

public final class SkillProgression {

    /** A-61 (E-4): skills run to 150 on one even curve (was 100, with walls at 50 and 75). */
    public static final int MAX_LEVEL = 150;
    /** Six rarities Common→Mythic spaced evenly across 1–150 (Mythic at 150). */
    public static final int RARITY_EVERY = 30;
    /**
     * Effect curve (base bonuses stay flat; this scales them).
     * A-61: one even slope, no bend at 50 or 75. Every level counts the same, every 10th level is a step
     * ({@link #PER_TEN_LEVELS}), every 30th adds the rarity step on top. The end stays where it was
     * (~6.47× at 150, was ~6.48× at 100), so max power doesn't move; the road to it is longer and even:
     * ~1.31× @10 · ~1.79× @25 · ~2.75× @50 · ~3.65× @75 · ~4.61× @100 · ~5.51× @125 · ~6.47× @150.
     */
    public static final double PER_LEVEL = 0.028d;
    public static final double PER_TEN_LEVELS = 0.06d;
    public static final double PER_RARITY = 0.08d;

    private SkillProgression() {
    }

    public static int clampLevel(int level) {
        return Math.max(1, Math.min(MAX_LEVEL, level));
    }

    public static int rarityTier(int level) {
        int clamped = clampLevel(level);
        if (clamped < RARITY_EVERY) {
            return 0;
        }
        return Math.min(5, clamped / RARITY_EVERY);
    }

    public static Rarity rarity(int level) {
        return switch (rarityTier(level)) {
            case 1 -> Rarity.UNCOMMON;
            case 2 -> Rarity.RARE;
            case 3 -> Rarity.EPIC;
            case 4 -> Rarity.LEGENDARY;
            case 5 -> Rarity.MYTHIC;
            default -> Rarity.COMMON;
        };
    }

    public static double effectMultiplier(int level) {
        int clamped = clampLevel(level);
        return 1.0d
                + ((clamped - 1) * PER_LEVEL)
                + ((clamped / 10) * PER_TEN_LEVELS)
                + (rarityTier(clamped) * PER_RARITY);
    }

    /**
     * XP to reach {@code level + 1}. A-61 (E-4): one smooth curve, each level a little dearer than the one before,
     * no wall at 50 or 75. 40 XP at 1→2, ~1,530 at 50, ~5,030 at 100, ~10,400 at 149→150.
     * Totals: ~30k to 50, ~184k to 100, ~562k to 150 (was ~35k to 50 and ~347k to the old cap 100).
     */
    public static int xpToNext(int level) {
        if (level >= MAX_LEVEL) {
            return 0;
        }
        int current = clampLevel(level);
        return 30 + (10 * current) + ((2 * current * current) / 5);
    }

    public static long spentXp(int level) {
        int clamped = clampLevel(level);
        long total = 0L;
        for (int current = 1; current < clamped; current++) {
            total += xpToNext(current);
        }
        return total;
    }

    public static boolean isMax(int level) {
        return clampLevel(level) >= MAX_LEVEL;
    }

    /** Level that unlocks the next rarity, or {@code -1} at Mythic. */
    public static int nextRarityLevel(int level) {
        int tier = rarityTier(level);
        if (tier >= 5) {
            return -1;
        }
        return Math.min(MAX_LEVEL, (tier + 1) * RARITY_EVERY);
    }

    /** 0–1 fill of the current level. */
    public static double levelFill(int level, int xp) {
        if (isMax(level)) {
            return 1.0d;
        }
        int needed = xpToNext(level);
        if (needed <= 0) {
            return 1.0d;
        }
        return Math.max(0.0d, Math.min(1.0d, xp / (double) needed));
    }

    /** Rarity name for copy: {@code LEGENDARY} → {@code Legendary}. */
    public static String rarityName(Rarity rarity) {
        if (rarity == null) {
            return "Common";
        }
        String raw = rarity.name().toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    /** Compact 10-cell bar for action bars / lore: {@code ▮▮▮▮▯▯▯▯▯▯}. */
    public static String miniBar(double fill, String onColor) {
        int filled = (int) Math.floor(Math.max(0.0d, Math.min(1.0d, fill)) * 10.0d);
        return onColor + "▮".repeat(filled) + "§8" + "▮".repeat(10 - filled);
    }
}
