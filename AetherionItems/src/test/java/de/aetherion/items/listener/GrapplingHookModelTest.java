package de.aetherion.items.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.aetherion.items.item.BossWeaponLook;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The grappling hook shows three models of the set "hook" that BossEngine's forge builds: its head and its line in
 * the world, and the hook itself in the hand. The numbers are written in three places (the forge's code list, the
 * pack's override list, this plugin), so this holds them together: a number that drifts would show a wrong model
 * or none.
 */
class GrapplingHookModelTest {

    private static JsonObject json(String path) throws Exception {
        Path file = Path.of(path);
        if (!Files.exists(file)) {
            file = Path.of("AetherionItems").resolve(path);
        }
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void theHeadAndTheLineAreTheForgesModels() throws Exception {
        JsonObject codes = json("../BossEngine/tools/bossforge/prop_codes.json");
        assertEquals(codes.get("hook/head").getAsInt(), GrapplingHookListener.HEAD_MODEL);
        assertEquals(codes.get("hook/line").getAsInt(), GrapplingHookListener.LINE_MODEL);
        assertEquals("MUSIC_DISC_RELIC", GrapplingHookListener.MODEL_ITEM.name());
        assertTrue(row(json("tools/gui_icons.json"), "music_disc_relic", GrapplingHookListener.HEAD_MODEL)
                .endsWith("prop/hook/head"));
        assertTrue(row(json("tools/gui_icons.json"), "music_disc_relic", GrapplingHookListener.LINE_MODEL)
                .endsWith("prop/hook/line"));
    }

    @Test
    void theHookInTheHandIsItsOwnModelOnTheRod() throws Exception {
        int code = BossWeaponLook.model("grappling_hook");
        assertTrue(code > 0 && code < 9100, "below the model that shows nothing");
        assertTrue(row(json("tools/gui_icons.json"), "fishing_rod", code).endsWith("prop/hook/item"));
    }

    private static String row(JsonObject icons, String material, int code) {
        JsonArray rows = icons.getAsJsonArray(material);
        for (JsonElement e : rows) {
            JsonArray row = e.getAsJsonArray();
            if (row.get(0).getAsInt() == code) {
                return row.get(1).getAsString();
            }
        }
        throw new AssertionError(material + " has no row " + code);
    }
}
