package de.aetherion.items.casino;

import com.google.gson.JsonObject;

import de.aetherion.items.world.IslandFile;

import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lucky Vince's machines from the island's island.json (round islewalk): what the {@code casino} section places and
 * what it refuses, read from the sample island.json (island/island-casino-fauna.json).
 */
class IslandCasinoTest {

    static JsonObject sample() throws IOException {
        try (InputStream in = IslandCasinoTest.class.getResourceAsStream("/island/island-casino-fauna.json")) {
            return IslandFile.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void theGoodSpotsComeInTheFilesOrder() throws IOException {
        IslandCasino.Parsed parsed = IslandCasino.parse(sample());
        List<IslandCasino.Spot> spots = parsed.spots();
        assertEquals(List.of("slots_1", "slots_2", "roulette_1"), spots.stream().map(IslandCasino.Spot::id).toList());
        IslandCasino.Spot first = spots.get(0);
        assertEquals(IslandCasino.Kind.SLOTS, first.kind());
        assertEquals(30, first.x());
        assertEquals(78, first.y());
        assertEquals(-128, first.z());
        assertEquals(BlockFace.SOUTH, first.facing());
        // the kind is read in any case, the roulette's facing too
        assertEquals(IslandCasino.Kind.SLOTS, spots.get(1).kind());
        assertEquals(IslandCasino.Kind.ROULETTE, spots.get(2).kind());
        assertEquals(BlockFace.WEST, spots.get(2).facing());
        // every piece carries the spot behind the island prefix, so a restart finds it again
        assertEquals("island:roulette_1", spots.get(2).machineId());
    }

    @Test
    void everyBadEntryIsRefusedWithAReason() throws IOException {
        List<String> problems = IslandCasino.parse(sample()).problems();
        assertEquals(7, problems.size(), String.join("\n", problems));
        assertTrue(problems.get(0).contains("'slots_1'") && problems.get(0).contains("twice"));
        assertTrue(problems.get(1).contains("'dice_1'") && problems.get(1).contains("kind"));
        assertTrue(problems.get(2).contains("'slots_3'") && problems.get(2).contains("cell"));
        assertTrue(problems.get(3).contains("'slots_4'") && problems.get(3).contains("facing"));
        assertTrue(problems.get(4).contains("'slots_5'") && problems.get(4).contains("30 78 -128"));
        assertTrue(problems.get(5).contains("id"));
        assertTrue(problems.get(6).contains("not an object"));
    }

    @Test
    void noFileOrNoSectionMeansNothingToDo() {
        assertTrue(IslandCasino.parse(null).spots().isEmpty());
        assertTrue(IslandCasino.parse(null).problems().isEmpty());
        JsonObject empty = IslandFile.parse("{\"version\": 1, \"boards\": []}");
        assertTrue(IslandCasino.parse(empty).spots().isEmpty());
        assertTrue(IslandCasino.parse(empty).problems().isEmpty());
        JsonObject wrong = IslandFile.parse("{\"casino\": {\"id\": \"slots_1\"}}");
        assertEquals(1, IslandCasino.parse(wrong).problems().size());
    }

    @Test
    void aPieceAwayFromItsCellIsAnOldPlacesPiece() {
        // the slot machine's lever (0.53 out of the middle), its topper and sign (up to 2.4 up) belong to the cell
        assertFalse(IslandCasino.away(0.53, 0.98, 0.0));
        assertFalse(IslandCasino.away(0.0, 2.42, 0.05));
        assertFalse(IslandCasino.away(0.0, 0.0, 0.0));
        // the file moved the spot: the pieces at the old place go when their chunk loads
        assertTrue(IslandCasino.away(4.0, 0.0, 0.0));
        assertTrue(IslandCasino.away(0.0, 6.0, 0.0));
        assertTrue(IslandCasino.away(0.0, -3.0, 0.0));
    }

    @Test
    void facingNamesTheFourSidesOnly() {
        assertEquals(BlockFace.NORTH, IslandCasino.facing("North"));
        assertEquals(BlockFace.EAST, IslandCasino.facing("east"));
        assertNull(IslandCasino.facing("up"));
        assertNull(IslandCasino.facing(null));
    }
}
