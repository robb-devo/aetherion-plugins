package de.aetherion.items.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Hollow's tubes flicker like a failing office light: mostly on, now and then a stutter, rarely dead. */
class HollowLifeTest {

    private static final int[][] LAMPS = {{-348, -100}, {-336, -79}, {-318, -86}, {-294, -76}, {-285, -81}};

    @Test
    void mostlyOnSometimesOutNeverStuck() {
        int on = 0;
        int off = 0;
        int total = 0;
        for (int[] lamp : LAMPS) {
            int run = 0;
            int longestDark = 0;
            for (long tick = 0; tick < 20L * 60 * 30; tick += 2) {
                HollowLife.Tube tube = HollowLife.state(lamp[0], lamp[1], tick);
                total++;
                if (tube == HollowLife.Tube.ON) {
                    on++;
                    run = 0;
                } else {
                    if (tube == HollowLife.Tube.OFF) {
                        off++;
                    }
                    run += 2;
                    longestDark = Math.max(longestDark, run);
                }
            }
            // a dead window and a stutter right after it are the longest dark: a few dead windows in a row at most
            assertTrue(longestDark <= 4 * HollowLife.WINDOW + 10, "dark too long: " + longestDark);
        }
        double onShare = on / (double) total;
        double offShare = off / (double) total;
        assertTrue(onShare > 0.75 && onShare < 0.97, "on " + onShare);
        assertTrue(offShare > 0.02 && offShare < 0.2, "off " + offShare);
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
