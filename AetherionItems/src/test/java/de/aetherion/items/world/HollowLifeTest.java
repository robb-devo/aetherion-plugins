package de.aetherion.items.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Hollow's tubes never settle (Robb 2026-12-19: "wirklich immer flackern. Nich so langsam"). */
class HollowLifeTest {

    private static final int[][] LAMPS = {{-348, -100}, {-336, -79}, {-318, -86}, {-294, -76}, {-285, -81}};

    @Test
    void alwaysFlickeringNeverStuck() {
        int on = 0;
        int off = 0;
        int total = 0;
        for (int[] lamp : LAMPS) {
            int lit = 0;
            int dark = 0;
            int longestLit = 0;
            int longestDark = 0;
            for (long tick = 0; tick < 20L * 60 * 30; tick += 2) {
                HollowLife.Tube tube = HollowLife.state(lamp[0], lamp[1], tick);
                total++;
                if (tube == HollowLife.Tube.ON) {
                    on++;
                    lit += 2;
                    dark = 0;
                } else {
                    if (tube == HollowLife.Tube.OFF) {
                        off++;
                    }
                    dark += 2;
                    lit = 0;
                }
                longestLit = Math.max(longestLit, lit);
                longestDark = Math.max(longestDark, dark);
            }
            // never steady for two seconds, never dark for three
            assertTrue(longestLit < 40, "steady too long: " + longestLit);
            assertTrue(longestDark < 60, "dark too long: " + longestDark);
        }
        double onShare = on / (double) total;
        double offShare = off / (double) total;
        assertTrue(onShare > 0.35 && onShare < 0.65, "on " + onShare);
        assertTrue(offShare > 0.2 && offShare < 0.45, "off " + offShare);
    }

    @Test
    void sameForEveryoneAtTheSameTick() {
        for (long tick = 0; tick < 4000; tick += 2) {
            assertEquals(HollowLife.state(-294, -76, tick), HollowLife.state(-294, -76, tick));
        }
    }

    @Test
    void lampsDoNotFlickerInStep() {
        int differ = 0;
        for (long tick = 0; tick < 20L * 60 * 10; tick += 2) {
            if (HollowLife.state(-294, -76, tick) != HollowLife.state(-285, -81, tick)) {
                differ++;
            }
        }
        assertTrue(differ > 50, "two lamps flicker together: " + differ);
    }
}
