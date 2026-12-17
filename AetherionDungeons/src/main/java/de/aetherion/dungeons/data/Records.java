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

/**
 * The fastest parties of each floor, read by the wall in the hub. One server alone keeps them in {@code records.yml}.
 * Since the floors run on their own servers (2026-12-17) they lie in the Deep's shared folder, one file per floor
 * ({@code records/floor<N>.yml}): each floor server writes only its own floor's file, the Undercroft reads them all and
 * looks again when a file changed ({@link #refresh}).
 */
public final class Records {

    public static final int KEEP = 10;

    /** One party's clear. */
    public record Row(List<String> names, int seconds, Grade grade, String day) {
    }

    /** The one file of a single server; null when the records are shared. */
    private final File file;
    /** The shared folder with one file per floor; null on a single server. */
    private final File dir;
    private final Logger log;
    private final Map<Integer, List<Row>> floors = new TreeMap<>();
    private final Map<Integer, Long> stamps = new TreeMap<>();

    public Records(File dataFolder, Logger log) {
        this.file = new File(dataFolder, "records.yml");
        this.dir = null;
        this.log = log;
        AtomicYaml.recoverTemp(file, log);
        floors.putAll(read(file));
    }

    private Records(File dir, File legacy, Logger log) {
        this.file = null;
        this.dir = dir;
        this.log = log;
        dir.mkdirs();
        if (floorFiles().isEmpty() && legacy != null && legacy.isFile()) {
            // the first start with shared records: this server's own list goes over once
            for (Map.Entry<Integer, List<Row>> entry : read(legacy).entrySet()) {
                floors.put(entry.getKey(), entry.getValue());
                save(entry.getKey());
            }
            log.info("Records: " + legacy.getName() + " copied into the shared folder.");
        }
        refresh();
    }

    /**
     * The records in the Deep's shared folder ({@code dir}); {@code legacy} is this server's old {@code records.yml},
     * copied over once when the folder has none yet.
     */
    public static Records shared(File dir, File legacy, Logger log) {
        return new Records(dir, legacy, log);
    }

    public List<Row> top(int floor, int count) {
        List<Row> rows = floors.getOrDefault(floor, List.of());
        return List.copyOf(rows.subList(0, Math.min(Math.max(0, count), rows.size())));
    }

    /** Notes a clear; true when it made the list. */
    public boolean add(int floor, Row row) {
        if (dir != null) {
            // another server may have written this floor's file since: its rows count
            File own = floorFile(floor);
            if (own.isFile()) {
                floors.put(floor, read(own).getOrDefault(floor, new ArrayList<>()));
            }
        }
        List<Row> rows = floors.computeIfAbsent(floor, key -> new ArrayList<>());
        boolean kept = insert(rows, row, KEEP);
        if (kept) {
            if (dir != null) {
                save(floor);
            } else {
                saveAll();
            }
        }
        return kept;
    }

    /** Shared records: reads the floor files that changed since; true when one did. */
    public boolean refresh() {
        if (dir == null) {
            return false;
        }
        boolean changed = false;
        for (Map.Entry<Integer, File> entry : floorFiles().entrySet()) {
            long stamp = entry.getValue().lastModified();
            if (!Long.valueOf(stamp).equals(stamps.get(entry.getKey()))) {
                stamps.put(entry.getKey(), stamp);
                floors.put(entry.getKey(), read(entry.getValue()).getOrDefault(entry.getKey(), new ArrayList<>()));
                changed = true;
            }
        }
        return changed;
    }

    private File floorFile(int floor) {
        return new File(dir, "floor" + floor + ".yml");
    }

    private Map<Integer, File> floorFiles() {
        Map<Integer, File> out = new TreeMap<>();
        File[] files = dir.listFiles((folder, name) -> name.matches("floor\\d+\\.yml"));
        if (files != null) {
            for (File f : files) {
                out.put(Integer.parseInt(f.getName().replaceAll("\\D", "")), f);
            }
        }
        return out;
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

    private static Map<Integer, List<Row>> read(File from) {
        Map<Integer, List<Row>> out = new TreeMap<>();
        if (!from.isFile()) {
            return out;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(from);
        var section = yaml.getConfigurationSection("floors");
        if (section == null) {
            return out;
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
                out.put(Integer.parseInt(key), rows);
            } catch (NumberFormatException ignored) {
                // not a floor: dropped
            }
        }
        return out;
    }

    private void saveAll() {
        write(file, floors);
    }

    private void save(int floor) {
        File to = floorFile(floor);
        write(to, Map.of(floor, floors.getOrDefault(floor, List.of())));
        stamps.put(floor, to.lastModified());
    }

    private void write(File to, Map<Integer, List<Row>> which) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<Integer, List<Row>> entry : which.entrySet()) {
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
            to.getParentFile().mkdirs();
            AtomicYaml.save(yaml, to, log);
        } catch (IOException e) {
            log.warning("Could not save " + to.getName() + ": " + e.getMessage());
        }
    }
}
