package de.aetherion.items.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The story sites only name props that were sculpted, and every book has its German page for page. */
class StoryCatalogTest {

    private static JsonObject read(String name) throws Exception {
        try (InputStream in = StoryCatalogTest.class.getResourceAsStream("/" + name)) {
            assertNotNull(in, name);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void everythingPlacedIsSculpted() throws Exception {
        Set<String> props = read("story-props.json").getAsJsonObject("props").keySet();
        JsonObject sites = read("story-sites.json");
        JsonObject exile = sites.getAsJsonObject("exile");
        for (JsonElement lamp : exile.getAsJsonArray("lamps")) {
            assertTrue(props.contains(lamp.getAsJsonArray().get(3).getAsString()), lamp.toString());
        }
        for (JsonElement fixture : exile.getAsJsonArray("fixtures")) {
            assertTrue(props.contains(fixture.getAsJsonArray().get(3).getAsString()), fixture.toString());
        }
        for (JsonArray memories : new JsonArray[] {exile.getAsJsonArray("memories"),
                sites.getAsJsonObject("border").getAsJsonArray("memories")}) {
            Set<Integer> bits = new HashSet<>();
            for (JsonElement el : memories) {
                JsonObject memory = el.getAsJsonObject();
                assertTrue(props.contains(memory.get("main").getAsString()), memory.get("id").getAsString());
                int bit = memory.get("bit").getAsInt();
                assertTrue(bit >= 0 && bit < 31 && bits.add(bit), "bit of " + memory.get("id").getAsString());
                assertFalse(memory.get("en").getAsString().isBlank());
                assertFalse(memory.get("de").getAsString().isBlank());
                for (JsonElement prop : memory.getAsJsonArray("props")) {
                    assertTrue(props.contains(prop.getAsJsonArray().get(0).getAsString()), prop.toString());
                }
            }
        }
        for (String kind : new String[] {"cart", "shield", "tally", "skull", "camp", "banner", "forge", "blade"}) {
            assertTrue(props.contains("patrol/" + kind), kind);
        }
    }

    @Test
    void everyBookHasItsGermanPageForPage() throws Exception {
        JsonObject books = read("story-sites.json").getAsJsonObject("exile").getAsJsonObject("books");
        assertEquals(17, books.size());
        for (Map.Entry<String, JsonElement> e : books.entrySet()) {
            JsonObject en = e.getValue().getAsJsonObject().getAsJsonObject("en");
            JsonObject de = e.getValue().getAsJsonObject().getAsJsonObject("de");
            assertEquals(en.getAsJsonArray("pages").size(), de.getAsJsonArray("pages").size(), e.getKey());
            assertFalse(de.get("title").getAsString().isBlank(), e.getKey());
        }
    }

    @Test
    void theIslandIsNamedEverywhere() {
        assertEquals("The Knight's Fall", StorySites.quarter(96, 100, -112));
        assertEquals("The Sixteen Moorings", StorySites.quarter(140, 73, 0));
        assertEquals("The Court", StorySites.quarter(80, 108, 60));
        assertEquals("Eldervale Castle", StorySites.quarter(-60, 160, 0));
    }
}
