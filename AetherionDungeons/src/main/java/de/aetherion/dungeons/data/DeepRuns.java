package de.aetherion.dungeons.data;

import de.aetherion.core.api.PlayerDataPart;
import de.aetherion.core.persist.AtomicYaml;
import de.aetherion.dungeons.run.Grade;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * A player's record in the Deep: per floor how often it was cleared, the best time and the best grade. Kept in
 * {@code players/<uuid>.yml} of this plugin and carried between backends as the player data part {@code deep_runs}.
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
        return book.isEmpty() ? null : toYaml(book);
    }

    @Override
    public void importData(UUID player, String yaml) {
        Map<Integer, Entry> book = fromYaml(yaml);
        books.put(player, book);
        save(player, book);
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
        save(player, book);
    }

    /** Drops what is held in memory for a player who left (the file stays). */
    public void forget(UUID player) {
        books.remove(player);
    }

    private Map<Integer, Entry> book(UUID player) {
        return books.computeIfAbsent(player, id -> {
            File file = new File(folder, id + ".yml");
            if (!file.isFile()) {
                return new TreeMap<>();
            }
            try {
                return fromYaml(java.nio.file.Files.readString(file.toPath()));
            } catch (IOException e) {
                log.warning("Could not read " + file.getName() + ": " + e.getMessage());
                return new TreeMap<>();
            }
        });
    }

    private void save(UUID player, Map<Integer, Entry> book) {
        try {
            folder.mkdirs();
            AtomicYaml.writeString(new File(folder, player + ".yml"), toYaml(book));
        } catch (IOException e) {
            log.warning("Could not save the Deep record of " + player + ": " + e.getMessage());
        }
    }

    public static String toYaml(Map<Integer, Entry> book) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<Integer, Entry> entry : book.entrySet()) {
            String path = "floors." + entry.getKey();
            yaml.set(path + ".clears", entry.getValue().clears());
            yaml.set(path + ".best-seconds", entry.getValue().bestSeconds());
            yaml.set(path + ".best-grade", entry.getValue().bestGrade() == null ? null
                    : entry.getValue().bestGrade().name());
        }
        return yaml.saveToString();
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
