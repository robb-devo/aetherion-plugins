package de.aetherion.items.rank;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Builder (Robb 19.12.): a permanent special rank anyone can be given from the Dev Menu (own game mode + Content Kit). */
class BuilderRankTest {

    @Test
    void builderIsAPermanentCosmeticNotAnXpRank() {
        assertTrue(RankBadgeService.isPermanentExtra("builder"));
        assertTrue(RankBadgeService.isPermanentExtra("Builder"));
        assertFalse(RankBadgeService.xpManagedGroups().contains("builder"));
        assertEquals(92, RankBadgeService.rankWeight("builder"));
    }

    @Test
    void anyPlayerCanWearIt() {
        UUID someone = UUID.fromString("00000000-0000-0000-0000-000000000042");
        assertEquals("builder", RankBadgeService.storedDisplayGroup(someone, "builder"));
    }

    @Test
    void hasATextFallbackAndAPackBadge() {
        assertTrue(RankBadgeService.dyePrefixStatic("builder").contains("Builder"));
        assertEquals("§f" + (char) 0xEA16 + " ", RankGlyphs.cosmetic("builder"));
    }
}
