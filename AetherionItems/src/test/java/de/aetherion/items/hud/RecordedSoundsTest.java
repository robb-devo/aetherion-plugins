package de.aetherion.items.hud;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Robb's sound rule (2026-12-09, again 2026-12-13): never synthesize sounds. Every event of ours names either a
 * recording of the game or one of the few real recordings we ship (Robb's rubber duck, his hub music).
 */
class RecordedSoundsTest {

    private static final Path PACK = Path.of("resourcepack", "assets", "aetherion");
    /** Real recordings of our own: Robb's rubber duck and his track "Hall of Realms". */
    private static final Set<String> OWN_RECORDINGS = Set.of(
            "aetherion:hub/squeeze", "aetherion:hub/squeeze_double", "aetherion:hub/hall_of_realms");

    /** The files of sounds_lullvane.json: the ElevenLabs recordings (gen_lull_sounds.py, Robb 2026-12-13). */
    private static Set<String> elevenLabs() throws IOException {
        JsonObject events = JsonParser.parseString(
                Files.readString(PACK.resolve("sounds_lullvane.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Set<String> names = new java.util.HashSet<>();
        for (String event : events.keySet()) {
            for (JsonElement sound : events.getAsJsonObject(event).getAsJsonArray("sounds")) {
                String name = sound.getAsJsonObject().get("name").getAsString();
                assertTrue(Files.exists(PACK.resolve("sounds").resolve(name.substring("aetherion:".length()) + ".ogg")),
                        event + " names a file the pack does not have: " + name);
                names.add(name);
            }
        }
        return names;
    }

    @Test
    void everyEventIsARecording() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String name : new String[] {"sounds.json", "sounds_hub.json", "sounds_mob.json", "sounds_ui.json",
                "sounds_gun.json"}) {
            JsonObject events = JsonParser.parseString(Files.readString(PACK.resolve(name), StandardCharsets.UTF_8))
                    .getAsJsonObject();
            for (String event : events.keySet()) {
                for (JsonElement sound : events.getAsJsonObject(event).getAsJsonArray("sounds")) {
                    JsonObject entry = sound.getAsJsonObject();
                    String file = entry.get("name").getAsString();
                    boolean game = file.startsWith("minecraft:");
                    if (!game && !OWN_RECORDINGS.contains(file) && !elevenLabs().contains(file)) {
                        bad.add(name + " " + event + " -> " + file);
                    }
                }
            }
        }
        assertTrue(bad.isEmpty(), "events that name a file of ours that is no recording: " + bad);
    }

    @Test
    void noSynthesizedFileIsLeft() throws IOException {
        List<String> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(PACK.resolve("sounds"))) {
            walk.filter(Files::isRegularFile).forEach(p -> files.add(
                    "aetherion:" + PACK.resolve("sounds").relativize(p).toString().replace('\\', '/').replace(".ogg", "")));
        }
        files.removeAll(OWN_RECORDINGS);
        files.removeAll(elevenLabs());
        assertTrue(files.isEmpty(), "sound files that are not one of our recordings: " + files);
    }
}
