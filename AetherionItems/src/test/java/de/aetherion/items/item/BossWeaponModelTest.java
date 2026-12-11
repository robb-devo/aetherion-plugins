package de.aetherion.items.item;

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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every boss weapon with a model of its own (the Borderlands' six and the Exile's ten) has its number written in
 * three places: the forge's table (BossEngine/tools/bossforge/weapons.py, WEAPONS), the pack's override list
 * (tools/gui_icons.json, which the forge writes) and this plugin ({@link BossWeaponLook}). This holds them together
 * and checks that the model and its picture are in the pack: a number that drifts shows a wrong model or none.
 */
class BossWeaponModelTest {

    /** {@code "id": ("material", code, scale)} rows of the forge's WEAPONS table. */
    private static final Pattern ROW = Pattern.compile("^\\s*\"([a-z_]+)\":\\s*\\(\"([a-z_]+)\",\\s*(\\d+),", Pattern.MULTILINE);

    private static final Set<String> EXILE = Set.of("meteor_mace", "stormcaller_maul", "seraphine_needle",
            "vesper_bell", "helios_solstice", "cataclysm_rod", "cyclone_rod", "echo_blade", "worldbite",
            "world_splitter");

    private static Path file(String path) {
        Path file = Path.of(path);
        return Files.exists(file) ? file : Path.of("AetherionItems").resolve(path);
    }

    private static Map<String, Object[]> forgeTable() throws Exception {
        String weapons = Files.readString(file("../BossEngine/tools/bossforge/weapons.py"), StandardCharsets.UTF_8);
        int start = weapons.indexOf("WEAPONS = {");
        int end = weapons.indexOf("\n}", start);
        assertTrue(start >= 0 && end > start, "weapons.py has its WEAPONS table");
        Map<String, Object[]> rows = new LinkedHashMap<>();
        Matcher m = ROW.matcher(weapons.substring(start, end));
        while (m.find()) {
            rows.put(m.group(1), new Object[] {m.group(2), Integer.parseInt(m.group(3))});
        }
        return rows;
    }

    @Test
    void theForgeTableHoldsAllSixteenWeapons() throws Exception {
        Map<String, Object[]> table = forgeTable();
        assertEquals(16, table.size(), "six Borderlands weapons and the Exile's ten");
        assertTrue(table.keySet().containsAll(EXILE), "every Exile weapon is modelled");
        Set<Integer> codes = new HashSet<>();
        for (Object[] row : table.values()) {
            int code = (Integer) row[1];
            assertTrue(code > 9000 && code < 9100, "below the model that shows nothing (9100): " + code);
            assertTrue(codes.add(code), "every weapon its own number: " + code);
        }
        assertFalse(codes.contains(9007), "9007 is the grappling hook's");
    }

    @Test
    void thePluginGivesEachWeaponTheForgesNumber() throws Exception {
        for (Map.Entry<String, Object[]> e : forgeTable().entrySet()) {
            assertEquals((int) (Integer) e.getValue()[1], BossWeaponLook.model(e.getKey()), e.getKey());
        }
    }

    @Test
    void thePackShowsEachWeaponsModelOnItsItem() throws Exception {
        JsonObject icons = JsonParser.parseString(Files.readString(file("tools/gui_icons.json"), StandardCharsets.UTF_8))
                .getAsJsonObject();
        Path pack = file("resourcepack/assets/aetherion");
        for (Map.Entry<String, Object[]> e : forgeTable().entrySet()) {
            String id = e.getKey();
            String material = (String) e.getValue()[0];
            int code = (Integer) e.getValue()[1];
            assertTrue(row(icons, material, code).endsWith("weapon/" + id), id + " on " + material);
            assertTrue(Files.exists(pack.resolve("models/item/weapon/" + id + ".json")), id + " model");
            assertTrue(Files.exists(pack.resolve("textures/item/weapon/" + id + ".png")), id + " picture");
        }
    }

    private static String row(JsonObject icons, String material, int code) {
        JsonArray rows = icons.getAsJsonArray(material);
        if (rows == null) {
            throw new AssertionError("gui_icons.json has no rows for " + material);
        }
        for (JsonElement e : rows) {
            JsonArray row = e.getAsJsonArray();
            if (row.get(0).getAsInt() == code) {
                return row.get(1).getAsString();
            }
        }
        throw new AssertionError(material + " has no row " + code);
    }
}
