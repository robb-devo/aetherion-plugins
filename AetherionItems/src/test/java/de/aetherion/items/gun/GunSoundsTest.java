package de.aetherion.items.gun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;

/**
 * The gun's voice is recorded sounds of the game (Robb: never synthesized ones), named by events of our own:
 * every event the plugin plays is in sounds_gun.json, every entry there names a game sound event, and the pack
 * build takes the file along.
 */
class GunSoundsTest {

    private static Path file(String path) {
        Path file = Path.of(path);
        return Files.exists(file) ? file : Path.of("AetherionItems").resolve(path);
    }

    private static JsonObject events() throws IOException {
        return JsonParser.parseString(Files.readString(file("resourcepack/assets/aetherion/sounds_gun.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void everyEventThePluginPlaysIsInThePack() throws IOException {
        JsonObject events = events();
        for (String event : GunSounds.ALL) {
            assertNotNull(events.get(event), event);
        }
        assertEquals(new HashSet<>(GunSounds.ALL), events.keySet(), "no event in the file that nothing plays");
    }

    @Test
    void everyEventIsARecordedGameSound() throws IOException {
        JsonObject events = events();
        for (String event : events.keySet()) {
            assertTrue(event.startsWith("gun."), event);
            for (JsonElement sound : events.getAsJsonObject(event).getAsJsonArray("sounds")) {
                JsonObject entry = sound.getAsJsonObject();
                assertEquals("event", entry.get("type").getAsString(), event + " must name a sound event, not a file");
                assertTrue(entry.get("name").getAsString().startsWith("minecraft:"), event + " must name a game sound");
            }
        }
        assertFalse(Files.exists(file("resourcepack/assets/aetherion/sounds/gun")), "no sound files of our own yet");
    }

    @Test
    void thePackBuildTakesTheFileAlong() throws IOException {
        assertTrue(Files.readString(file("tools/build_served_pack.py"), StandardCharsets.UTF_8).contains("'sounds_gun.json'"));
    }
}
