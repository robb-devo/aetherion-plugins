package de.aetherion.dungeons.data;

import de.aetherion.core.persist.AtomicYaml;
import de.aetherion.dungeons.run.Grade;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

/** The server's records: the fastest parties of each floor ({@code records.yml}), read by the wall in the hub. */
public final class Records {

    public static final int KEEP = 10;

    /** One party's clear. */
    public record Row(List<String> names, int seconds, Grade grade, String day) {
    }

    private final File file;
    private final Logger log;
    private final Map<Integer, List<Row>> floors = new TreeMap<>();

    public Records(File dataFolder, Logger log) {
        this.file = new File(dataFolder, "records.yml");
        this.log = log;
        AtomicYaml.recoverTemp(file, log);
        load();
    }

    public List<Row> top(int floor, int count) {
        List<Row> rows = floors.getOrDefault(floor, List.of());
        return List.copyOf(rows.subList(0, Math.min(Math.max(0, count), rows.size())));
    }

    /** Notes a clear; true when it made the list. */
    public boolean add(int floor, Row row) {
        List<Row> rows = floors.computeIfAbsent(floor, key -> new ArrayList<>());
        boolean kept = insert(rows, row, KEEP);
        if (kept) {
            save();
        }
        return kept;
    }

    /** Puts a row into a list kept fastest first and at most {@code keep} long; false when it was too slow. */
    public static boolean insert(List<Row> rows, Row row, int keep) {
        rows.add(row);
        rows.sort(Comparator.comparingInt(Row::seconds));
        while (rows.size() > keep) {
            rows.remove(rows.size() - 1);
        }
        return rows.contains(row);
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        var section = yaml.getConfigurationSection("floors");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            List<Row> rows = new ArrayList<>();
            for (Map<?, ?> raw : section.getMapList(key)) {
                List<String> names = new ArrayList<>();
                if (raw.get("names") instanceof List<?> list) {
                    list.forEach(name -> names.add(String.valueOf(name)));
                }
                int seconds = raw.get("seconds") instanceof Number n ? n.intValue() : 0;
                if (seconds > 0) {
                    rows.add(new Row(List.copyOf(names), seconds, Grade.parse(String.valueOf(raw.get("grade"))),
                            String.valueOf(raw.get("day"))));
                }
            }
            rows.sort(Comparator.comparingInt(Row::seconds));
            try {
                floors.put(Integer.parseInt(key), rows);
            } catch (NumberFormatException ignored) {
                // not a floor: dropped
            }
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<Integer, List<Row>> entry : floors.entrySet()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Row row : entry.getValue()) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("names", row.names());
                map.put("seconds", row.seconds());
                map.put("grade", row.grade() == null ? "" : row.grade().name());
                map.put("day", row.day());
                rows.add(map);
            }
            yaml.set("floors." + entry.getKey(), rows);
        }
        try {
            file.getParentFile().mkdirs();
            AtomicYaml.save(yaml, file, log);
        } catch (IOException e) {
            log.warning("Could not save records.yml: " + e.getMessage());
        }
    }
}
