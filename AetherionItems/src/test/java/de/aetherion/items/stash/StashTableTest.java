package de.aetherion.items.stash;

import de.aetherion.items.economy.CompressedResource;
import de.aetherion.items.skill.AetherSkill;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Stash's table as it ships ({@code stash.yml}): it reads clean, fits the pages, and grows as Robb said. */
class StashTableTest {

    /** Aetherion ids on the shelves that are not compressed, compacted or refined resources. */
    private static final Set<String> OTHER_IDS = Set.of("borderland_silk", "raider_barb");

    private static StashTable shipped(List<String> problems) {
        InputStream in = StashTableTest.class.getClassLoader().getResourceAsStream("stash.yml");
        assertNotNull(in, "stash.yml ships in the jar");
        return StashTable.load(in, problems);
    }

    @Test
    void readsWithoutProblems() {
        List<String> problems = new ArrayList<>();
        StashTable table = shipped(problems);
        assertTrue(problems.isEmpty(), "problems: " + problems);
        List<String> ids = table.categories().stream().map(StashTable.Category::id).toList();
        assertEquals(List.of("mining", "foraging", "farming", "fishing", "combat"), ids);
        for (int i = 0; i < table.categories().size(); i++) {
            assertEquals(i, table.categories().get(i).index());
        }
        assertSame(AetherSkill.Category.MINING, table.category("mining").skill());
        assertSame(AetherSkill.Category.COMBAT, table.category("COMBAT").skill());
        assertEquals("Bergbau", table.category("mining").name(true));
        assertEquals("Mining", table.category("mining").name(false));
    }

    @Test
    void everyShelfFitsItsPage() {
        StashTable table = shipped(new ArrayList<>());
        for (StashTable.Category category : table.categories()) {
            assertFalse(category.rows().isEmpty(), category.id() + " has shelves");
            assertTrue(category.rows().size() <= StashTable.MAX_ROWS, category.id());
            Set<Integer> slots = new HashSet<>();
            for (List<StashTable.Entry> row : category.rows()) {
                assertTrue(row.size() <= StashTable.MAX_COLUMNS, category.id());
                for (StashTable.Entry entry : row) {
                    int slot = entry.slot();
                    assertTrue(slot >= 0 && slot < 45, entry.key() + " on the two pages: " + slot);
                    assertTrue(slot % 9 != 4, entry.key() + " keeps off the spine");
                    assertTrue(slots.add(slot), entry.key() + " has its own slot");
                    assertSame(entry, category.at(slot));
                    assertSame(entry, table.entry(entry.key()));
                }
            }
        }
    }

    @Test
    void everyKeyNamesARealItem() {
        StashTable table = shipped(new ArrayList<>());
        for (StashTable.Entry entry : table.entries().values()) {
            if (!entry.custom()) {
                assertEquals(entry.key(), entry.plain().name().toLowerCase(Locale.ROOT), "a vanilla item");
                continue;
            }
            assertTrue(CompressedResource.byItemId(entry.key()) != null || OTHER_IDS.contains(entry.key()),
                    entry.key() + " is an Aetherion item");
        }
        assertFalse(table.entry("iron_ingot").custom());
        assertTrue(table.entry("compressed_coal").custom());
        assertNull(table.entry("diamond_sword"));
    }

    @Test
    void startsAt250AndDoublesEveryTwentyLevels() {
        StashTable table = shipped(new ArrayList<>());
        assertEquals(250, table.base());
        assertEquals(20, table.doubleEvery());
        assertEquals(250, table.capacity(0));
        assertEquals(250, table.capacity(19));
        assertEquals(500, table.capacity(20));
        assertEquals(1_000, table.capacity(40));
        assertEquals(16_000, table.capacity(139));
        assertEquals(32_000, table.capacity(140));
        assertEquals(32_000, table.capacity(150));
        assertEquals(20, table.nextDoubling(0));
        assertEquals(140, table.nextDoubling(120));
        assertEquals(-1, table.nextDoubling(140));
    }

    @Test
    void aKeyStandsInOneCategoryOnly() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("categories.mining.skill", "MINING");
        yaml.set("categories.mining.rows", List.of(List.of("coal", "coal")));
        yaml.set("categories.combat.skill", "COMBAT");
        yaml.set("categories.combat.rows", List.of(List.of("coal", "bone")));
        yaml.set("categories.nowhere.skill", "BAKING");
        List<String> problems = new ArrayList<>();
        StashTable table = StashTable.parse(yaml, problems);
        assertEquals(3, problems.size(), "problems: " + problems);
        assertEquals("mining", table.entry("coal").category().id());
        assertEquals("combat", table.entry("bone").category().id());
        assertEquals(2, table.categories().size());
    }
}
