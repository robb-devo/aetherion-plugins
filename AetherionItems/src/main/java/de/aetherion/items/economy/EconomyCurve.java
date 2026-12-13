package de.aetherion.items.economy;

/**
 * Documented coin curve for Aetherion (Skyblock-feel).
 *
 * <p>Listed values live in {@code economy.yml}. This class is the formula source of truth
 * used when generating that table and as a safety-net for new compressed resources.
 *
 * <pre>
 * compressed = round(unit × 128 × 1.4)
 * compacted  = round(compressed × 128 × 1.5)
 * refined    = round(compacted × 4)          // millstone crops
 * crafted    = round(ingredientSum × craftMargin(tier))
 * </pre>
 *
 * <p>Compact chain is one language everywhere (Craft, Pocket Forge, Quarry, Lore, Economy):
 * {@code 128 raw → 1 compressed}, {@code 128 compressed → 1 compacted}.
 * Craft→Trader compacted margin is therefore ~1.5× ingredients, not 3×.
 */
public final class EconomyCurve {

    public static final double COMPRESS_MULT = 1.4d;
    public static final double COMPACT_MULT = 1.5d;
    public static final double REFINE_MULT = 4.0d;
    /** 2×64 raw per Compressed — same ratio again for Compacted. */
    public static final int STACK_RAW = 128;
    public static final int RAW_PER_COMPRESSED = STACK_RAW;
    public static final int COMPRESSED_PER_COMPACTED = STACK_RAW;

    public static final double MARGIN_BOOSTER = 1.35d;

    public static final long DEFAULT_QUARRY = 450L;
    public static final long QUARRY_SHARD = 180L;
    public static final long QUARRY_CORE = 1_400L;
    public static final long QUARRY_COMPRESSOR = 450L;
    public static final long QUARRY_COMPACTOR = 1_400L;

    private EconomyCurve() {
    }

    public static long compressed(long unitValue) {
        long raw = Math.max(1L, unitValue) * STACK_RAW;
        return Math.max(raw + 1L, Math.round(raw * COMPRESS_MULT));
    }

    public static long compacted(long compressedValue) {
        long packed = Math.max(1L, compressedValue) * STACK_RAW;
        return Math.max(packed + 1L, Math.round(packed * COMPACT_MULT));
    }

    public static long refined(long compactedValue) {
        return Math.max(compactedValue + 1L, Math.round(compactedValue * REFINE_MULT));
    }
}
