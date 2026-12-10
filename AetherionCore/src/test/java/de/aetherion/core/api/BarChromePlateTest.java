package de.aetherion.core.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A boss plate is painted by the bar's title. The run in front of the words must add up to nothing (else the words
 * leave the middle of the screen), and every piece must sit where the pack art expects it: the two plate glyphs 34 px
 * left of the bar, the health strips edge to edge from the bar's left end.
 */
class BarChromePlateTest {

    private static final int HALF_BAR = 91;
    private static final int BAR_W = 182;
    private static final int CAP = 34;

    /** One glyph of the run and the bar pixel its left edge is on. */
    private record Stamp(char glyph, int x, String color) {
    }

    @AfterEach
    void on() {
        BarChrome.enabled(true);
    }

    @Test
    void theRunInFrontOfTheWordsAddsUpToNothing() {
        String words = "§6§lBridge Troll §8• §f480§8/§f480";
        for (BarChrome.Plate plate : BarChrome.Plate.values()) {
            for (double health : new double[] {0.0, 0.004, 0.25, 0.5, 0.77, 1.0}) {
                for (double lag : new double[] {0.0, health, Math.min(1.0, health + 0.2)}) {
                    String title = BarChrome.plate(plate, words, health, lag, plate.rgb(false), 0.5, 0.25);
                    assertNotNull(title);
                    assertTrue(title.endsWith("§r" + words));
                    assertEquals(start(words), walk(title, words, new ArrayList<>()),
                            plate + " at " + health + " lag " + lag);
                }
            }
        }
    }

    @Test
    void trackFillAndFrameSitOnTheBar() {
        String words = "Hollow Lurker";
        BarChrome.Plate plate = BarChrome.Plate.LURKER;
        String title = BarChrome.plate(plate, words, 0.5, 0.75, plate.rgb(true), 0.5);
        List<Stamp> stamps = new ArrayList<>();
        walk(title, words, stamps);

        assertEquals(plate.under, stamps.get(0).glyph());
        assertEquals(-CAP, stamps.get(0).x());
        // the pale part first (what the last hit took), the health over it, then the frame over both
        int at = 1;
        at = strip(stamps, at, (int) Math.round(0.75 * BAR_W), "f4f0e6");
        at = strip(stamps, at, (int) Math.round(0.5 * BAR_W), String.format("%06x", plate.rgb(true)));
        assertEquals(plate.over, stamps.get(at).glyph());
        assertEquals(-CAP, stamps.get(at).x());
        // the phase marker straddles its threshold
        assertEquals(0xE96A, stamps.get(at + 1).glyph());
        assertEquals((int) Math.round(0.5 * BAR_W) - 2, stamps.get(at + 1).x());
        assertEquals(at + 2, stamps.size());
    }

    @Test
    void theTitlesTheBossBarWritesHaveAKnownWidth() {
        // name, health and the mark of a turning fight, bold and plain: without a width there is no plate at all
        for (String words : new String[] {"§6§lBridge Troll §8• §f480§8/§f480 §e✦", "§8§lHollow Lurker §8• §f12§8/§f900",
                "§6§lMcNugget §8• §f1§8/§f640", "§6§lSkuldugery §8• §f700§8/§f700 §e✦",
                "§4§lPathwarden §8• §f52000§8/§f52000"}) {
            assertNotNull(BarChrome.plate(BarChrome.Plate.TROLL, words, 0.5, 0.6, 0xFFFFFF, 0.5), words);
        }
    }

    @Test
    void anEmptyPlateStillHangs() {
        String title = BarChrome.plate(BarChrome.Plate.WARDEN, "Pathwarden", 0.0, 0.0, 0xFFFFFF);
        List<Stamp> stamps = new ArrayList<>();
        walk(title, "Pathwarden", stamps);
        assertEquals(2, stamps.size());
        assertEquals(BarChrome.Plate.WARDEN.under, stamps.get(0).glyph());
        assertEquals(BarChrome.Plate.WARDEN.over, stamps.get(1).glyph());
    }

    @Test
    void noPlateWithoutThePackOrForWordsOfUnknownWidth() {
        assertNull(BarChrome.plate(BarChrome.Plate.TROLL, "Bridge Troll ", 1.0, 1.0, 0xFFFFFF));
        assertNull(BarChrome.plate(null, "Bridge Troll", 1.0, 1.0, 0xFFFFFF));
        BarChrome.enabled(false);
        assertNull(BarChrome.plate(BarChrome.Plate.TROLL, "Bridge Troll", 1.0, 1.0, 0xFFFFFF));
    }

    @Test
    void everyPlateGlyphCountsAsChromeAndAsPlate() {
        for (BarChrome.Plate plate : BarChrome.Plate.values()) {
            assertTrue(BarChrome.plateGlyph(plate.under) && BarChrome.chromeGlyph(plate.under));
            assertTrue(BarChrome.plateGlyph(plate.over) && BarChrome.chromeGlyph(plate.over));
        }
        for (BarChrome.Family family : BarChrome.Family.values()) {
            if (family.frame >= 0) {
                assertTrue(!BarChrome.plateGlyph(0xE900 + family.frame));
            }
        }
        for (BarChrome.Icon icon : BarChrome.Icon.values()) {
            assertTrue(!BarChrome.plateGlyph(icon.glyph), icon.name());
        }
    }

    private static int start(String words) {
        return HALF_BAR - TextWidth.legacy(words) / 2;
    }

    /** Strips of {@code px} in sum, edge to edge from the bar's left end, all in {@code color}; the next index. */
    private static int strip(List<Stamp> stamps, int at, int px, String color) {
        int x = 0;
        while (at < stamps.size() && stamps.get(at).glyph() >= 0xE958 && stamps.get(at).glyph() <= 0xE95F
                && x < px) {
            Stamp stamp = stamps.get(at);
            assertEquals(x, stamp.x());
            assertEquals(color, stamp.color());
            x += 1 << (stamp.glyph() - 0xE958);
            at++;
        }
        assertEquals(px, x);
        return at;
    }

    /** Follows the pen through the run in front of {@code words}; returns where it ends up. */
    private static int walk(String title, String words, List<Stamp> stamps) {
        String run = title.substring(0, title.length() - words.length() - 2);
        int pen = start(words);
        String color = "ffffff";
        for (int i = 0; i < run.length(); i++) {
            char c = run.charAt(i);
            if (c == '§') {
                char code = run.charAt(++i);
                if (code == 'x') {
                    StringBuilder hex = new StringBuilder(6);
                    for (int digit = 0; digit < 6; digit++) {
                        i += 2;
                        hex.append(run.charAt(i));
                    }
                    color = hex.toString();
                } else {
                    assertEquals('f', code);
                    color = "ffffff";
                }
            } else if (c >= 0xE980 && c <= 0xE988) {
                pen -= 1 << (c - 0xE980);
            } else if (c >= 0xE990 && c <= 0xE998) {
                pen += 1 << (c - 0xE990);
            } else if ((c >= 0xE960 && c <= 0xE969) || (c >= 0xE96B && c <= 0xE978)) {
                stamps.add(new Stamp(c, pen, color));
                pen += CAP + BAR_W + CAP + 1;
            } else if (c >= 0xE958 && c <= 0xE95F) {
                stamps.add(new Stamp(c, pen, color));
                pen += (1 << (c - 0xE958)) + 1;
            } else if (c == 0xE96A) {
                stamps.add(new Stamp(c, pen, color));
                pen += 4;
            } else {
                throw new AssertionError("not a plate glyph: " + Integer.toHexString(c));
            }
        }
        return pen;
    }
}
