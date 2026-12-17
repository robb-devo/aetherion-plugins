package de.aetherion.items.world;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A crab does not walk up walls (Robb 2026-12-17): the Wall Crawler scrambles up a step at most. */
class CrawlerGripTest {

    private static final double RISE = CrawlerGrip.MAX_RISE;

    @Test
    void onTheGroundItStaysDownAtAHighWallOnly() {
        assertEquals(CrawlerGrip.Hold.STAY, CrawlerGrip.decide(true, true, 0.0, true, false, RISE));
        // a step of one block, or walking without touching a wall: as it likes
        assertEquals(CrawlerGrip.Hold.NONE, CrawlerGrip.decide(true, true, 0.0, false, false, RISE));
        assertEquals(CrawlerGrip.Hold.NONE, CrawlerGrip.decide(true, false, 0.0, false, false, RISE));
    }

    @Test
    void offTheGroundItScramblesUpAStepAndSlidesOffAnythingHigher() {
        assertEquals(CrawlerGrip.Hold.NONE, CrawlerGrip.decide(false, true, 0.6, false, false, RISE));
        assertEquals(CrawlerGrip.Hold.SLIDE, CrawlerGrip.decide(false, true, RISE + 0.05, false, false, RISE));
        assertEquals(CrawlerGrip.Hold.SLIDE, CrawlerGrip.decide(false, true, 0.2, true, false, RISE));
        // once sliding it slides till it is down, even when it no longer touches the wall
        assertEquals(CrawlerGrip.Hold.SLIDE, CrawlerGrip.decide(false, false, 0.4, false, true, RISE));
        // a leap away from any wall is its own
        assertEquals(CrawlerGrip.Hold.NONE, CrawlerGrip.decide(false, false, 1.1, false, false, RISE));
    }

    @Test
    void onlyTheClimbersAreHeld() {
        assertTrue(CrawlerGrip.climber(EntityType.SPIDER));
        assertTrue(CrawlerGrip.climber(EntityType.CAVE_SPIDER));
        assertFalse(CrawlerGrip.climber(EntityType.ZOMBIE));
        assertTrue(CrawlerGrip.SLIDE < 0.0);
        assertTrue(RISE >= 1.0 && RISE < 2.0, "a block, never two");
    }
}
