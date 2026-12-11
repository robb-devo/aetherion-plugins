package de.aetherion.items.gun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Lullbreaker's four models have their numbers in three places: the forge's table
 * (BossEngine/tools/bossforge/gun.py, GUNS), the pack's override list (tools/gui_icons.json, which the forge writes)
 * and the plugin ({@link GunLook}). This holds them together: a number that drifts shows a wrong gun or none.
 */
class GunModelTest {

    private static final Pattern ROW = Pattern.compile("^\\s*\"([a-z_]+)\":\\s*(\\d+),", Pattern.MULTILINE);

    private static Path file(String path) {
        Path file = Path.of(path);
        return Files.exists(file) ? file : Path.of("AetherionItems").resolve(path);
    }

    private static String forge() throws Exception {
        return Files.readString(file("../BossEngine/tools/bossforge/gun.py"), StandardCharsets.UTF_8);
    }

    private static Map<String, Integer> forgeTable() throws Exception {
        String gun = forge();
        int start = gun.indexOf("GUNS = {");
        int end = gun.indexOf("\n}", start);
        assertTrue(start >= 0 && end > start, "gun.py has its GUNS table");
        Map<String, Integer> rows = new LinkedHashMap<>();
        Matcher m = ROW.matcher(gun.substring(start, end));
        while (m.find()) {
            rows.put(m.group(1), Integer.parseInt(m.group(2)));
        }
        return rows;
    }

    @Test
    void thePluginHasTheForgesNumbers() throws Exception {
        Map<String, Integer> table = forgeTable();
        assertEquals(4, table.size(), "hip, aim, open, shell");
        assertEquals(GunLook.Variant.HIP.model, table.get("lullbreaker"));
        assertEquals(GunLook.Variant.AIM.model, table.get("lullbreaker_aim"));
        assertEquals(GunLook.Variant.OPEN.model, table.get("lullbreaker_open"));
        assertEquals(GunLook.SHELL, table.get("lullbreaker_shell"));
        for (int code : table.values()) {
            assertTrue(code > 9017 && code < 9100, "after the Exile's weapons, below the model that shows nothing: " + code);
        }
    }

    @Test
    void theForgeBuildsOnThePluginsMaterial() throws Exception {
        assertTrue(forge().contains("GUN_MATERIAL = \"" + GunLook.MATERIAL.name().toLowerCase(Locale.ROOT) + "\""));
    }

    @Test
    void thePackShowsEveryModelOnTheItem() throws Exception {
        JsonObject icons = JsonParser.parseString(Files.readString(file("tools/gui_icons.json"), StandardCharsets.UTF_8))
                .getAsJsonObject();
        JsonArray rows = icons.getAsJsonArray(GunLook.MATERIAL.name().toLowerCase(Locale.ROOT));
        Path pack = file("resourcepack/assets/aetherion");
        for (Map.Entry<String, Integer> e : forgeTable().entrySet()) {
            String model = null;
            for (JsonElement row : rows) {
                if (row.getAsJsonArray().get(0).getAsInt() == e.getValue()) {
                    model = row.getAsJsonArray().get(1).getAsString();
                }
            }
            assertEquals("aetherion:item/weapon/" + e.getKey(), model, e.getKey());
            assertTrue(Files.exists(pack.resolve("models/item/weapon/" + e.getKey() + ".json")), e.getKey() + " model");
            assertTrue(Files.exists(pack.resolve("textures/item/weapon/" + e.getKey() + ".png")), e.getKey() + " picture");
        }
    }

    /** The eye looks straight down the sight tube: the aim model stands unturned in the middle of the view. */
    @Test
    void theAimModelStandsOnTheCrosshair() throws Exception {
        JsonObject model = JsonParser.parseString(Files.readString(
                file("resourcepack/assets/aetherion/models/item/weapon/lullbreaker_aim.json"), StandardCharsets.UTF_8))
                .getAsJsonObject();
        JsonObject first = model.getAsJsonObject("display").getAsJsonObject("firstperson_righthand");
        // the game puts a first-person item 0.56 blocks right of the eye: the pose takes exactly that back
        assertEquals(-0.56 * 16.0, first.getAsJsonArray("translation").get(0).getAsDouble(), 0.011);
        JsonArray rotation = first.getAsJsonArray("rotation");
        // the barrels (model +z) must look away from the eye: half a turn about y, written as x and z by 180 or as y
        double x = Math.abs(rotation.get(0).getAsDouble());
        double y = Math.abs(rotation.get(1).getAsDouble());
        double z = Math.abs(rotation.get(2).getAsDouble());
        assertTrue((x == 180.0 && y == 0.0 && z == 180.0) || (x == 0.0 && y == 180.0 && z == 0.0),
                "half a turn about y and nothing else: " + rotation);
        boolean lens = false;
        for (JsonElement element : model.getAsJsonArray("elements")) {
            lens |= element.toString().contains("lens");
        }
        assertFalse(lens);
        // the open tube has two elements fewer than the gun at the hip (its two lenses)
        JsonObject hip = JsonParser.parseString(Files.readString(
                file("resourcepack/assets/aetherion/models/item/weapon/lullbreaker.json"), StandardCharsets.UTF_8))
                .getAsJsonObject();
        assertEquals(hip.getAsJsonArray("elements").size() - 2, model.getAsJsonArray("elements").size());
    }
}
