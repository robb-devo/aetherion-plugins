package de.aetherion.items.hud;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Undercroft's map is its inside, one block a pixel (Robb 2026-12-18: "soll gern vom inneren des dungeon hubs sein"). */
class MiniMapDeepHallTest {

    private static MiniMap load() throws Exception {
        try (InputStream in = MiniMapDeepHallTest.class.getResourceAsStream("/minimaps.json")) {
            return MiniMap.load(in, null);
        }
    }

    @Test
    void theUndercroftHasItsOwnFloorPlan() throws Exception {
        MiniMap map = load();
        MiniMap.Sheet hall = map.sheet("deep_hall");
        assertNotNull(hall, "minimaps.json has the Undercroft");
        assertEquals("deep_undercroft", hall.world());
        assertEquals(1, hall.scale(), "one block a pixel");
        // where the stair comes down (the arrival mark 29.5 / 44.5) the floor is painted
        Location arrival = new Location(null, 29.5, 65, 44.5);
        assertTrue(map.painted(hall, arrival));
        List<MiniMap.Tile> tiles = map.tiles(hall, 29.5, 44.5, 30);
        assertFalse(tiles.isEmpty());
        // one block a pixel: walking 8 blocks moves the picture one whole tile
        List<MiniMap.Tile> moved = map.tiles(hall, 29.5, 36.5, 30);
        assertEquals(tiles.get(0).y() + 8, moved.stream().filter(t -> t.glyph() == tiles.get(0).glyph())
                .findFirst().orElseThrow().y());
    }

    @Test
    void theOtherSheetsKeepTheirScale() throws Exception {
        MiniMap map = load();
        assertEquals(2, map.sheet("main_nw").scale());
        assertEquals(2, map.sheet("mine_top").scale());
    }
}
