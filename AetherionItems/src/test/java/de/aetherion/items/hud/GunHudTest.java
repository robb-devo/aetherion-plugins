package de.aetherion.items.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Every glyph of the Lullbreaker's sights is in the carrier font, with its picture, in the order GunHud counts. */
class GunHudTest {

    private static Path file(String path) {
        Path file = Path.of(path);
        return Files.exists(file) ? file : Path.of("AetherionItems").resolve(path);
    }

    @Test
    void theCarrierFontHoldsTheSights() throws Exception {
        JsonObject font = JsonParser.parseString(Files.readString(
                file("resourcepack/assets/aetherion/font/carrier.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Map<Integer, String> files = new HashMap<>();
        for (JsonElement provider : font.getAsJsonArray("providers")) {
            JsonObject p = provider.getAsJsonObject();
            if (!p.has("file")) {
                continue;
            }
            for (JsonElement row : p.getAsJsonArray("chars")) {
                String chars = row.getAsString();
                if (chars.length() == 1) {
                    files.put((int) chars.charAt(0), p.get("file").getAsString());
                }
            }
        }
        String[] names = {"gun_hip", "gun_aim_0", "gun_aim_1", "gun_aim_2", "gun_aim_3", "gun_aim_4", "gun_aim_5",
                "gun_cyl", "gun_rounds_1", "gun_rounds_2", "gun_rounds_3", "gun_rounds_4", "gun_rounds_5", "gun_rounds_6",
                "gun_hit", "gun_bullet", "gun_bullet_spent"};
        assertEquals(0xEA50 + names.length - 1, GunHud.LAST);
        for (int i = 0; i < names.length; i++) {
            assertEquals("aetherion:font/carrier/" + names[i] + ".png", files.get(0xEA50 + i), names[i]);
            assertTrue(Files.exists(file("resourcepack/assets/aetherion/textures/font/carrier/" + names[i] + ".png")),
                    names[i]);
        }
    }
}
