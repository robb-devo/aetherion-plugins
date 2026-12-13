package de.aetherion.items.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The mobs' voices are recorded sounds of the game, never files of ours (Robb 2026-12-09: no synthesized voices):
 * every entry of sounds_mob.json points at a game sound event, and every event a body plays is in that file.
 */
class MobVoicesTest {

    private static JsonObject voices() throws IOException {
        Path file = Path.of("resourcepack", "assets", "aetherion", "sounds_mob.json");
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void everyVoiceIsARecordedGameSound() throws IOException {
        JsonObject events = voices();
        assertFalse(events.keySet().isEmpty());
        for (String event : events.keySet()) {
            for (JsonElement sound : events.getAsJsonObject(event).getAsJsonArray("sounds")) {
                JsonObject entry = sound.getAsJsonObject();
                assertEquals("event", entry.get("type").getAsString(), event + " must name a sound event, not a file");
                assertTrue(entry.get("name").getAsString().startsWith("minecraft:"), event + " must name a game sound");
            }
        }
        // files of our own are only the ElevenLabs recordings (Robb 2026-12-13), each named by sounds_lullvane.json
        Path own = Path.of("resourcepack", "assets", "aetherion", "sounds", "mob");
        if (Files.exists(own)) {
            String listed = Files.readString(Path.of("resourcepack", "assets", "aetherion", "sounds_lullvane.json"),
                    StandardCharsets.UTF_8);
            try (java.util.stream.Stream<Path> files = Files.walk(own)) {
                files.filter(Files::isRegularFile).forEach(file -> {
                    String name = "aetherion:mob/" + own.relativize(file).toString().replace('\\', '/').replace(".ogg", "");
                    assertTrue(listed.contains('"' + name + '"'), name + " is not a listed recording");
                });
            }
        }
    }

    @Test
    void everyBodyHasItsWholeVoice() throws IOException {
        JsonObject events = voices();
        for (BipedBody.Style style : new BipedBody.Style[] {BipedBody.TROLL, BipedBody.KOBOLD}) {
            String stem = style.voice().substring("aetherion:".length());
            for (String what : new String[] {"spawn", "idle", "attack", "hurt", "death"}) {
                assertNotNull(events.get(stem + "." + what), stem + "." + what);
            }
        }
        // only the Kobold leaves alive
        assertNotNull(events.get("mob.kobold.gone"));
        assertNotNull(events.get("mob.rat.squeak"));
        assertNotNull(events.get("mob.rat.scurry"));
    }

    @Test
    void theSackHoldsWhatTheVeinPays() {
        assertEquals(Material.IRON_INGOT, KoboldListener.loot(Material.DEEPSLATE_IRON_ORE));
        assertEquals(Material.COAL, KoboldListener.loot(Material.COAL_ORE));
        assertEquals(Material.EMERALD, KoboldListener.loot(Material.DEEPSLATE_EMERALD_ORE));
        assertNull(KoboldListener.loot(Material.STONE));
        assertNull(KoboldListener.loot(null));
        assertTrue(KoboldListener.sack(Material.EMERALD) < KoboldListener.sack(Material.COAL));
    }
}
