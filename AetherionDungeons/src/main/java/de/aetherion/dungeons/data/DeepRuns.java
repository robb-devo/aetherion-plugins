package de.aetherion.dungeons.data;

import de.aetherion.core.api.PlayerDataPart;
import de.aetherion.core.persist.AtomicYaml;
import de.aetherion.dungeons.run.Grade;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * A player's record in the Deep: per floor how often it was cleared, the best time and the best grade, and which of
 * the Deep's first words they have heard (the Keeper's welcome, the Gate Warden's first lesson), so a newcomer is told
 * once and nobody twice. Kept in {@code players/<uuid>.yml} of this plugin and carried between backends as the player
 * data part {@code deep_runs}.
 */
public final class DeepRuns implements PlayerDataPart {

    public static final String ID = "deep_runs";

    /** One floor of one player. {@code bestSeconds} 0 = never cleared. */
    public record Entry(int clears, int bestSeconds, Grade bestGrade) {

        public Entry with(int seconds, Grade grade) {
            int best = bestSeconds <= 0 ? seconds : Math.min(bestSeconds, seconds);
            Grade top = bestGrade == null || (grade != null && grade.atLeast(bestGrade)) ? grade : bestGrade;
            return new Entry(clears + 1, best, top);
        }
    }

    private final File folder;
    private final Logger log;
    private final Map<UUID, Map<Integer, Entry>> books = new HashMap<>();
    private final Map<UUID, Set<String>> heard = new HashMap<>();

    public DeepRuns(File dataFolder, Logger log) {
        this.folder = new File(dataFolder, "players");
        this.log = log;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String export(UUID player) {
        Map<Integer, Entry> book = book(player);
        Set<String> told = told(player);
        return book.isEmpty() && told.isEmpty() ? null : toYaml(book, told);
    }

    @Override
    public void importData(UUID player, String yaml) {
        books.put(player, fromYaml(yaml));
        heard.put(player, heardFromYaml(yaml));
        save(player);
    }

    /** Whether the player has heard this already (a word of the Deep: "keeper", "warden"). */
    public boolean heard(UUID player, String what) {
        return told(player).contains(what);
    }

    /** The player has heard it; true the first time. */
    public boolean hear(UUID player, String what) {
        if (!told(player).add(what)) {
            return false;
        }
        save(player);
        return true;
    }

    public Entry entry(UUID player, int floor) {
        return book(player).get(floor);
    }

    public boolean cleared(UUID player, int floor) {
        Entry entry = entry(player, floor);
        return entry != null && entry.clears() > 0;
    }

    /** The floor a player may enter: Floor 1 always, a deeper one when the floor above it is cleared. */
    public boolean open(UUID player, int floor) {
        return floor <= 1 || cleared(player, floor - 1);
    }

    public void record(UUID player, int floor, int seconds, Grade grade) {
        Map<Integer, Entry> book = book(player);
        Entry before = book.get(floor);
        book.put(floor, (before == null ? new Entry(0, 0, null) : before).with(seconds, grade));
        save(player);
    }

    /** Drops what is held in memory for a player who left (the file stays). */
    public void forget(UUID player) {
        books.remove(player);
        heard.remove(player);
    }

    private Map<Integer, Entry> book(UUID player) {
        load(player);
        return books.get(player);
    }

    private Set<String> told(UUID player) {
        load(player);
        return heard.get(player);
    }

    private void load(UUID player) {
        if (books.containsKey(player) && heard.containsKey(player)) {
            return;
        }
        String text = null;
        File file = new File(folder, player + ".yml");
        if (file.isFile()) {
            try {
                text = java.nio.file.Files.readString(file.toPath());
            } catch (IOException e) {
                log.warning("Could not read " + file.getName() + ": " + e.getMessage());
            }
        }
        books.putIfAbsent(player, fromYaml(text));
        heard.putIfAbsent(player, heardFromYaml(text));
    }

    private void save(UUID player) {
        try {
            folder.mkdirs();
            AtomicYaml.writeString(new File(folder, player + ".yml"), toYaml(book(player), told(player)));
        } catch (IOException e) {
            log.warning("Could not save the Deep record of " + player + ": " + e.getMessage());
        }
    }

    public static String toYaml(Map<Integer, Entry> book) {
        return toYaml(book, List.of());
    }

    public static String toYaml(Map<Integer, Entry> book, Collection<String> told) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<Integer, Entry> entry : book.entrySet()) {
            String path = "floors." + entry.getKey();
            yaml.set(path + ".clears", entry.getValue().clears());
            yaml.set(path + ".best-seconds", entry.getValue().bestSeconds());
            yaml.set(path + ".best-grade", entry.getValue().bestGrade() == null ? null
                    : entry.getValue().bestGrade().name());
        }
        if (told != null && !told.isEmpty()) {
            yaml.set("heard", List.copyOf(new TreeSet<>(told)));
        }
        return yaml.saveToString();
    }

    /** The words a player has heard, from their file (empty for none or a broken one). */
    public static Set<String> heardFromYaml(String text) {
        Set<String> told = new TreeSet<>();
        if (text == null || text.isBlank()) {
            return told;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            return told;
        }
        for (String word : yaml.getStringList("heard")) {
            if (word != null && !word.isBlank()) {
                told.add(word);
            }
        }
        return told;
    }

    public static Map<Integer, Entry> fromYaml(String text) {
        Map<Integer, Entry> book = new TreeMap<>();
        if (text == null || text.isBlank()) {
            return book;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            return book;
        }
        ConfigurationSection floors = yaml.getConfigurationSection("floors");
        if (floors == null) {
            return book;
        }
        for (String key : floors.getKeys(false)) {
            try {
                int floor = Integer.parseInt(key);
                book.put(floor, new Entry(floors.getInt(key + ".clears"), floors.getInt(key + ".best-seconds"),
                        Grade.parse(floors.getString(key + ".best-grade"))));
            } catch (NumberFormatException ignored) {
                // not a floor: dropped
            }
        }
        return book;
    }
}
