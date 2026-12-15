package de.aetherion.quests.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 2026-12-15: after a player wipe every backend lost the arriving character's quest file on the first visit, because
 * the empty sheet of the wipe stayed in RAM. Miss Ledger then sent the player to Temper again, over and over.
 */
class PlayerQuestStorageTest {

    private static final String ARRIVED = "quests:\n  stable_first_mount:\n    starter: true\n"
            + "  strand_ledger_closed:\n    starter: true\n";

    @TempDir
    File folder;

    @Test
    void theFileAnArrivingCharacterBringsWinsAfterAWipe() throws Exception {
        UUID id = UUID.randomUUID();
        PlayerQuestStorage storage = new PlayerQuestStorage(null, folder);
        storage.markStarterKit(id, "old_character");
        storage.wipePlayer(id);
        Files.writeString(new File(folder, "players/" + id + ".yml").toPath(), ARRIVED);

        assertTrue(storage.hasStarterKit(id, "stable_first_mount"));
        assertTrue(storage.hasStarterKit(id, "strand_ledger_closed"));
        assertFalse(storage.hasStarterKit(id, "old_character"));

        storage.markStarterKit(id, "strand_stash_seen");
        storage.unload(id);
        assertTrue(new PlayerQuestStorage(null, folder).hasStarterKit(id, "stable_first_mount"));
    }

    @Test
    void discardTakesTheFileOverUnsavedRam() throws Exception {
        UUID id = UUID.randomUUID();
        PlayerQuestStorage storage = new PlayerQuestStorage(null, folder);
        storage.markStarterKit(id, "stale");
        Files.writeString(new File(folder, "players/" + id + ".yml").toPath(), ARRIVED);
        storage.discard(id);

        assertTrue(storage.hasStarterKit(id, "strand_ledger_closed"));
        assertFalse(storage.hasStarterKit(id, "stale"));
        storage.flush();
        assertTrue(Files.readString(new File(folder, "players/" + id + ".yml").toPath()).contains("strand_ledger_closed"));
    }

    @Test
    void aWipeStillEmptiesTheFile() throws Exception {
        UUID id = UUID.randomUUID();
        PlayerQuestStorage storage = new PlayerQuestStorage(null, folder);
        storage.markStarterKit(id, "old_character");
        storage.unload(id);
        storage.wipePlayer(id);
        assertFalse(storage.hasStarterKit(id, "old_character"));
        assertFalse(Files.readString(new File(folder, "players/" + id + ".yml").toPath()).contains("old_character"));
    }
}
