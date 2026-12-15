package de.aetherion.items.stash;

import de.aetherion.items.skill.AetherSkill;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the Stash holds and how much of it ({@code stash.yml} in the jar, Robb 2026-12-15): the categories, one per
 * skill, each with its rows of resources, and the one capacity rule for all of them ("am Anfang ... 250 von jedem
 * Item", "alle 20 Skill-Level ... verdoppelt"). The numbers live in that file and nowhere else.
 *
 * <p>A resource is named by its key: a plain vanilla item by its material in lower case ({@code iron_ingot}), an
 * Aetherion item by its id ({@code compressed_coal}). A key stands in one category only.
 */
public final class StashTable {

    /** Rows a category page holds: five on the left page, five on the right. */
    public static final int MAX_ROWS = 10;
    /** Items a row holds: columns 0-3 of the left page or 5-8 of the right. */
    public static final int MAX_COLUMNS = 4;

    /** One resource: its key, its category, its place on the category page, and its material when it is plain. */
    public record Entry(String key, Category category, Material plain, int row, int column) {

        /** An Aetherion item (built by its id), not a plain vanilla one. */
        public boolean custom() {
            return plain == null;
        }

        /** Its slot on the category page: rows 0-4 on the left page (columns 0-3), 5-9 on the right (5-8). */
        public int slot() {
            int line = row % 5;
            int column = row < 5 ? this.column : 5 + this.column;
            return 9 * line + column;
        }
    }

    /** A category: one skill's shelf, with its rows of resources. */
    public static final class Category {
        private final String id;
        private final int index;
        private final AetherSkill.Category skill;
        private final Material icon;
        private final String english;
        private final String german;
        private final List<List<Entry>> rows = new ArrayList<>();

        Category(String id, int index, AetherSkill.Category skill, Material icon, String english, String german) {
            this.id = id;
            this.index = index;
            this.skill = skill;
            this.icon = icon;
            this.english = english;
            this.german = german;
        }

        public String id() {
            return id;
        }

        /** Its place among the categories (0 first): the order the pages glide in. */
        public int index() {
            return index;
        }

        public AetherSkill.Category skill() {
            return skill;
        }

        public Material icon() {
            return icon;
        }

        public String name(boolean inGerman) {
            return inGerman && german != null && !german.isBlank() ? german : english;
        }

        /** The English name: the page's way under the paper ("Character › Stash › Mining"). */
        public String english() {
            return english;
        }

        public List<List<Entry>> rows() {
            return Collections.unmodifiableList(rows);
        }

        public List<Entry> entries() {
            List<Entry> out = new ArrayList<>();
            rows.forEach(out::addAll);
            return out;
        }

        /** The resource on this category page's slot, or null. */
        public Entry at(int slot) {
            for (List<Entry> row : rows) {
                for (Entry entry : row) {
                    if (entry.slot() == slot) {
                        return entry;
                    }
                }
            }
            return null;
        }
    }

    private final int base;
    private final int doubleEvery;
    private final int maxDoublings;
    private final List<Category> categories;
    private final Map<String, Entry> entries;

    private StashTable(int base, int doubleEvery, int maxDoublings, List<Category> categories,
                       Map<String, Entry> entries) {
        this.base = base;
        this.doubleEvery = doubleEvery;
        this.maxDoublings = maxDoublings;
        this.categories = List.copyOf(categories);
        this.entries = Map.copyOf(entries);
    }

    /** Reads the table from the jar's {@code stash.yml}. Problems are collected in {@code problems}. */
    public static StashTable load(InputStream in, List<String> problems) {
        if (in == null) {
            problems.add("stash.yml is missing from the jar");
            return parse(new YamlConfiguration(), problems);
        }
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return parse(YamlConfiguration.loadConfiguration(reader), problems);
        } catch (java.io.IOException failed) {
            problems.add("stash.yml could not be read: " + failed.getMessage());
            return parse(new YamlConfiguration(), problems);
        }
    }

    /** Builds the table from a parsed {@code stash.yml}; what does not fit the rules is left out and named. */
    public static StashTable parse(YamlConfiguration yaml, List<String> problems) {
        int base = Math.max(1, yaml.getInt("capacity.base", 250));
        int every = Math.max(1, yaml.getInt("capacity.double-every", 20));
        int doublings = Math.max(0, Math.min(16, yaml.getInt("capacity.max-doublings", 7)));
        List<Category> categories = new ArrayList<>();
        Map<String, Entry> entries = new LinkedHashMap<>();
        ConfigurationSection root = yaml.getConfigurationSection("categories");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(id);
                if (section == null) {
                    continue;
                }
                AetherSkill.Category skill = skill(section.getString("skill"));
                if (skill == null) {
                    problems.add("category " + id + ": unknown skill " + section.getString("skill"));
                    continue;
                }
                Material icon = Material.matchMaterial(section.getString("icon", skill.icon().name()));
                Category category = new Category(id.toLowerCase(Locale.ROOT), categories.size(), skill,
                        icon == null ? skill.icon() : icon, section.getString("name", id),
                        section.getString("name-de", null));
                List<?> rows = section.getList("rows", List.of());
                for (Object rawRow : rows) {
                    if (category.rows.size() >= MAX_ROWS) {
                        problems.add("category " + id + ": more than " + MAX_ROWS + " rows, the rest is left out");
                        break;
                    }
                    if (!(rawRow instanceof List<?> keys)) {
                        continue;
                    }
                    List<Entry> row = new ArrayList<>();
                    for (Object rawKey : keys) {
                        if (rawKey == null) {
                            continue;
                        }
                        if (row.size() >= MAX_COLUMNS) {
                            problems.add("category " + id + ": a row with more than " + MAX_COLUMNS + " items");
                            break;
                        }
                        String key = rawKey.toString().trim().toLowerCase(Locale.ROOT);
                        if (key.isEmpty()) {
                            continue;
                        }
                        if (entries.containsKey(key)) {
                            problems.add(key + " stands in " + entries.get(key).category().id() + " and " + id);
                            continue;
                        }
                        Entry entry = new Entry(key, category, plainMaterial(key), category.rows.size(), row.size());
                        row.add(entry);
                        entries.put(key, entry);
                    }
                    if (!row.isEmpty()) {
                        category.rows.add(row);
                    }
                }
                categories.add(category);
            }
        }
        return new StashTable(base, every, doublings, categories, entries);
    }

    /** A key that names a vanilla item: its material, else null (an Aetherion id). */
    static Material plainMaterial(String key) {
        Material material = Material.matchMaterial(key);
        return material != null && !material.isAir() && !material.isLegacy() ? material : null;
    }

    private static AetherSkill.Category skill(String name) {
        if (name == null) {
            return null;
        }
        try {
            return AetherSkill.Category.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    public List<Category> categories() {
        return categories;
    }

    public Category category(String id) {
        if (id == null) {
            return null;
        }
        for (Category category : categories) {
            if (category.id().equalsIgnoreCase(id)) {
                return category;
            }
        }
        return null;
    }

    /** The resource named {@code key}, or null. */
    public Entry entry(String key) {
        return key == null ? null : entries.get(key.toLowerCase(Locale.ROOT));
    }

    public Map<String, Entry> entries() {
        return entries;
    }

    /** How many of each item fit at this skill level. */
    public int capacity(int skillLevel) {
        int doubled = Math.min(maxDoublings, Math.max(0, skillLevel) / doubleEvery);
        return base << doubled;
    }

    /** The skill level of the next doubling, or -1 when the last one is behind. */
    public int nextDoubling(int skillLevel) {
        int doubled = Math.max(0, skillLevel) / doubleEvery;
        return doubled >= maxDoublings ? -1 : (doubled + 1) * doubleEvery;
    }

    public int base() {
        return base;
    }

    public int doubleEvery() {
        return doubleEvery;
    }
}
