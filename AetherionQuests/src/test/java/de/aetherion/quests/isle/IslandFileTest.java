package de.aetherion.quests.isle;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The main island's island.json as Quests reads it: boards and hidden chests (round islewalk). */
class IslandFileTest {

    /** The generator's shape (a cut of the real file: one board, three chests, the sections Quests skips). */
    private static final String SAMPLE = """
            {"version": 1,
             "boards": [{"id": "lullvane", "name": "Lullvane Notice Board", "pool": "lullvane",
                         "at": [68.5, 79.0, -188.4375], "yaw": 0.0, "w": 1.575, "h": 1.0}],
             "casino": {"spots": []},
             "fauna": [{"id": "x"}],
             "chests": [
               {"id": "empty_house", "cell": [-22, 78, -90], "kind": "COMMON", "facing": "north"},
               {"id": "smokehouse", "cell": [-88, 67, -365], "kind": "COMMON", "facing": "north"},
               {"id": "hill_shed", "cell": [81, 100, 122], "kind": "UNCOMMON", "facing": "north"}
             ]}
            """;

    @Test
    void readsTheBoardsAndTheChests() {
        IslandFile island = IslandFile.parse(SAMPLE);
        assertEquals(1, island.boards().size());
        IslandFile.Board board = island.boards().get(0);
        assertEquals("lullvane", board.id());
        assertEquals("Lullvane Notice Board", board.name());
        assertEquals("lullvane", board.pool());
        assertEquals(-188.4375, board.z(), 1e-9);
        assertEquals(1.575, board.w(), 1e-9);
        assertEquals(1.0, board.h(), 1e-9);
        assertEquals(3, island.chests().size());
        IslandFile.Chest shed = island.chests().get(2);
        assertEquals("main_hill_shed", shed.spot());
        assertEquals(81, shed.x());
        assertEquals(100, shed.y());
        assertEquals("UNCOMMON", shed.kind());
        assertEquals("north", shed.facing());
        assertTrue(island.problems().isEmpty(), island.problems().toString());
    }

    @Test
    void aBadEntryIsLeftOutAloneAndSaidWhy() {
        IslandFile island = IslandFile.parse("""
                {"chests": [
                  {"id": "ok", "cell": [1, 2, 3], "kind": "rare", "facing": "EAST"},
                  {"id": "twin", "cell": [1, 2, 3]},
                  {"id": "ok", "cell": [4, 5, 6]},
                  {"id": "No Good!", "cell": [7, 8, 9]},
                  {"id": "nowhere"},
                  {"id": "odd", "cell": [9, 9, 9], "kind": "SHINY", "facing": "up"},
                  42
                ], "boards": {"not": "a list"}}
                """);
        assertEquals(2, island.chests().size());
        assertEquals("RARE", island.chests().get(0).kind());
        assertEquals("east", island.chests().get(0).facing());
        assertEquals("COMMON", island.chests().get(1).kind());
        assertEquals("south", island.chests().get(1).facing());
        assertTrue(island.boards().isEmpty());
        assertEquals(8, island.problems().size(), island.problems().toString());
    }

    @Test
    void noFileOrNoSectionIsNothingToDo() throws Exception {
        assertTrue(IslandFile.parse(null).isEmpty());
        assertTrue(IslandFile.parse("{\"version\": 1}").isEmpty());
        assertFalse(IslandFile.parse("[1, 2]").problems().isEmpty());
        assertFalse(IslandFile.parse("{oops").problems().isEmpty());
        File dir = Files.createTempDirectory("isle").toFile();
        assertTrue(IslandFile.read(dir).isEmpty());
        Files.writeString(Path.of(dir.getPath(), IslandFile.NAME), SAMPLE);
        assertEquals(3, IslandFile.read(dir).chests().size());
    }

    @Test
    void theRealGeneratorOutputReadsCleanWhenItIsHere() throws Exception {
        // the generator's own sample, outside the repository: read when present (the helper's machine)
        Path real = Path.of(System.getProperty("island.json", "/nonexistent/island.json"));
        if (!Files.isRegularFile(real)) {
            return;
        }
        IslandFile island = IslandFile.parse(Files.readString(real));
        assertTrue(island.problems().isEmpty(), island.problems().toString());
        assertEquals(15, island.chests().size());
        assertEquals(1, island.boards().size());
    }
}
