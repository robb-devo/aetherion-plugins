package de.aetherion.dungeons.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Recorded sounds only: every event of config.yml names a sound the pack has. */
class SoundsTest {

    @Test
    void everySoundOfTheConfigIsARecordedSoundOfThePack() throws IOException {
        Map<String, String> ids = new Sounds(Tune.defaults(getClass().getClassLoader())).ids();
        assertTrue(ids.size() >= 40, "the Deep has its events: " + ids.size());
        Path list = Path.of("..", "AetherionItems", "resourcepack", "assets", "aetherion", "sounds_lullvane.json");
        assumeTrue(Files.isRegularFile(list), "the pack's sound list is not in this checkout");
        JsonObject pack = JsonParser.parseString(Files.readString(list)).getAsJsonObject();
        for (Map.Entry<String, String> entry : ids.entrySet()) {
            assertFalse(entry.getValue().startsWith("minecraft:") || entry.getValue().contains(":"),
                    entry.getKey() + " must name one of our own sounds, not a vanilla one");
            assertTrue(pack.has(entry.getValue()), "sounds." + entry.getKey() + ": " + entry.getValue()
                    + " is not in sounds_lullvane.json");
        }
    }
}
