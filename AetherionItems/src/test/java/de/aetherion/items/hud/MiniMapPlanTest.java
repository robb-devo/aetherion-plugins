package de.aetherion.items.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.core.api.HudMap;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * A plan in the compass (the Deep's rooms, 2026-12-17): laid out of plain squares on the plan's own pixel grid, never
 * past the ring, the player's pixel in the middle, paths under rooms under marks.
 */
class MiniMapPlanTest {

    private static final int CENTRE = HudPen.RADAR_W / 2;

    private static HudMap.Plan plan(HudMap.Box... boxes) {
        return new HudMap.Plan(4, List.of(boxes));
    }

    @Test
    void aRoomTheSizeOfTheWindowFillsItWithinTheRing() {
        // a 51-block arena round the player: 13 px across at 4 blocks a pixel
        List<MiniMap.Swatch> out = MiniMap.plan(plan(new HudMap.Box(-25, -25, 26, 26, HudMap.Paint.BOSS)), 0.5, 0.5,
                CENTRE);
        assertFalse(out.isEmpty());
        boolean[][] covered = new boolean[64][64];
        for (MiniMap.Swatch swatch : out) {
            assertTrue(swatch.size() >= 1 && swatch.size() <= MiniMap.SWATCH_SIZES);
            assertEquals(MiniMap.swatch(HudMap.Paint.BOSS, swatch.size()), swatch.glyph());
            for (int y = swatch.y(); y < swatch.y() + swatch.size(); y++) {
                for (int x = swatch.x(); x < swatch.x() + swatch.size(); x++) {
                    // never past the ring: every pixel within 30.9 px of the middle
                    double far = Math.hypot(Math.max(Math.abs(x - CENTRE), Math.abs(x + 1 - CENTRE)),
                            Math.max(Math.abs(y - CENTRE), Math.abs(y + 1 - CENTRE)));
                    assertTrue(far <= 30.9, "a swatch pokes out past the ring: " + swatch);
                    covered[y][x] = true;
                }
            }
        }
        // the room's whole box (px -7..6 round the player's pixel) is drawn: no holes
        for (int y = CENTRE - 7; y < CENTRE + 6; y++) {
            for (int x = CENTRE - 7; x < CENTRE + 6; x++) {
                assertTrue(covered[y][x], "a hole at " + x + "," + y);
            }
        }
    }

    @Test
    void theGridIsThePlansSoARoomKeepsItsSizeWhileThePlayerWalks() {
        HudMap.Box room = new HudMap.Box(40, 0, 65, 25, HudMap.Paint.OPEN);
        int first = area(MiniMap.plan(plan(room), 20.0, 10.0, CENTRE));
        for (double step = 0.25; step < 8.0; step += 0.25) {
            assertEquals(first, area(MiniMap.plan(plan(room), 20.0 + step, 10.0 + step / 2, CENTRE)),
                    "the room grew or shrank at step " + step);
        }
    }

    @Test
    void farRoomsAreLeftOutAndATinyMarkStaysVisible() {
        assertTrue(MiniMap.plan(plan(new HudMap.Box(400, 400, 451, 451, HudMap.Paint.DARK)), 0.5, 0.5, CENTRE).isEmpty());
        List<MiniMap.Swatch> mark = MiniMap.plan(plan(new HudMap.Box(10, 10, 10.5, 10.5, HudMap.Paint.MARK)), 0.5, 0.5,
                CENTRE);
        assertEquals(1, mark.size());
        assertEquals(2, mark.get(0).size(), "a mark is never under two pixels");
    }

    @Test
    void pathsGoUnderRoomsAndMarksOverThem() {
        List<MiniMap.Swatch> out = MiniMap.plan(plan(
                new HudMap.Box(-2, -2, 2, 2, HudMap.Paint.MARK),
                new HudMap.Box(-12, -12, 13, 13, HudMap.Paint.CLEARED),
                new HudMap.Box(12, -2, 30, 2, HudMap.Paint.PATH)), 0.5, 0.5, CENTRE);
        int last = -1;
        for (MiniMap.Swatch swatch : out) {
            assertTrue(swatch.layer() >= last, "drawn out of layer order");
            last = swatch.layer();
        }
        assertEquals(0, out.get(0).layer());
        assertEquals(2, out.get(out.size() - 1).layer());
    }

    @Test
    void aBigPlanStopsAtTheCap() {
        List<HudMap.Box> many = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            many.add(new HudMap.Box(-60 + (i % 20) * 6, -60 + (i / 20) * 6, -59 + (i % 20) * 6, -59 + (i / 20) * 6,
                    HudMap.Paint.MARK));
        }
        assertTrue(MiniMap.plan(new HudMap.Plan(4, many), 0.5, 0.5, CENTRE).size() <= 220);
    }

    private static int area(List<MiniMap.Swatch> out) {
        boolean[][] covered = new boolean[64][64];
        int n = 0;
        for (MiniMap.Swatch swatch : out) {
            for (int y = swatch.y(); y < swatch.y() + swatch.size(); y++) {
                for (int x = swatch.x(); x < swatch.x() + swatch.size(); x++) {
                    if (!covered[y][x]) {
                        covered[y][x] = true;
                        n++;
                    }
                }
            }
        }
        return n;
    }
}
