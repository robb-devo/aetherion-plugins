package de.aetherion.dungeons.run.pool;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reads a pool folder ({@code structures/floor<N>/} or {@code structures/hub/}): pool.yml version 3, each room's
 * props file and, when asked, its template. The files come through a {@link Source}, so the plugin reads its jar
 * and a test reads the same files from the class path.
 */
public final class PoolReader {

    /** Opens a file of the pool folder by its name; null when there is none. */
    @FunctionalInterface
    public interface Source {
        InputStream open(String name) throws IOException;
    }

    private PoolReader() {
    }

    /** A source for a folder on the class path ({@code structures/floor1}). */
    public static Source classpath(ClassLoader loader, String folder) {
        return name -> loader.getResourceAsStream(folder + "/" + name);
    }

    /** True when the folder has a pool.yml. */
    public static boolean exists(Source source) {
        try (InputStream in = source.open("pool.yml")) {
            return in != null;
        } catch (IOException e) {
            return false;
        }
    }

    public static FloorPool read(Source source, boolean withTemplates) throws IOException {
        String text;
        try (InputStream in = source.open("pool.yml")) {
            if (in == null) {
                throw new IOException("no pool.yml");
            }
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            throw new IOException("pool.yml does not parse: " + e.getMessage(), e);
        }
        int version = yaml.getInt("version", 0);
        if (version != FloorPool.VERSION) {
            throw new IOException("pool.yml is version " + version + ", this reader reads version " + FloorPool.VERSION);
        }
        List<List<RoomClass>> spine = new ArrayList<>();
        for (Object slot : yaml.getList("spine", List.of())) {
            List<RoomClass> classes = new ArrayList<>();
            if (slot instanceof List<?> list) {
                for (Object cls : list) {
                    classes.add(roomClass(String.valueOf(cls)));
                }
            } else {
                classes.add(roomClass(String.valueOf(slot)));
            }
            spine.add(classes);
        }
        List<RoomClass> branch = new ArrayList<>();
        for (String cls : yaml.getStringList("branch")) {
            branch.add(roomClass(cls));
        }
        Map<Integer, GateSpec> gates = new HashMap<>();
        ConfigurationSection gateSection = yaml.getConfigurationSection("gates");
        if (gateSection != null) {
            for (String key : gateSection.getKeys(false)) {
                GateSpec spec = gate(gateSection.getConfigurationSection(key));
                if (spec != null) {
                    gates.put(Integer.parseInt(key.trim()), spec);
                }
            }
        }
        Map<String, RoomDef> rooms = new LinkedHashMap<>();
        ConfigurationSection roomSection = yaml.getConfigurationSection("rooms");
        if (roomSection != null) {
            for (String id : roomSection.getKeys(false)) {
                ConfigurationSection row = roomSection.getConfigurationSection(id);
                if (row == null || row.getBoolean("disabled", false)) {
                    continue;
                }
                RoomDef room = room(id, row);
                if (room.propsFile != null) {
                    room.props(props(source, room.propsFile));
                }
                if (withTemplates) {
                    try (InputStream in = source.open(room.file)) {
                        if (in == null) {
                            throw new IOException(id + ": the template " + room.file + " is missing");
                        }
                        room.template(Template.read(in));
                    }
                }
                rooms.put(id, room);
            }
        }
        return new FloorPool(yaml.getInt("floor", 0), yaml.getString("name", "?"), yaml.getInt("gap", 9),
                yaml.getString("seal", "minecraft:deepslate_bricks"), gate(yaml.getConfigurationSection("door")),
                gate(yaml.getConfigurationSection("gate")), yaml.getInt("par-seconds", 720), spine,
                yaml.getInt("branches", 0), branch, rooms, gates);
    }

    private static RoomClass roomClass(String name) throws IOException {
        try {
            return RoomClass.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IOException("unknown room class '" + name + "'");
        }
    }

    private static GateSpec gate(ConfigurationSection section) {
        if (section == null || !section.contains("cmd")) {
            return null;
        }
        return new GateSpec(section.getInt("cmd"), (float) section.getDouble("scale", 1.0),
                (float) section.getDouble("lift", 0.5), (float) section.getDouble("rise", 3.7),
                Math.max(1, section.getInt("ticks", 24)));
    }

    private static RoomDef room(String id, ConfigurationSection row) throws IOException {
        List<Side> doors = new ArrayList<>();
        for (String side : row.getStringList("doors")) {
            try {
                doors.add(Side.valueOf(side.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                throw new IOException(id + ": unknown door side '" + side + "'");
            }
        }
        int[] loot = null;
        List<?> rawLoot = row.getList("loot");
        if (rawLoot != null && rawLoot.size() >= 2) {
            loot = spot(rawLoot);
        }
        List<int[]> pads = new ArrayList<>();
        for (Object pad : row.getList("pads", List.of())) {
            if (pad instanceof List<?> list && list.size() >= 2) {
                pads.add(spot(list));
            }
        }
        Map<String, List<Mark>> marks = new LinkedHashMap<>();
        Object rawMarks = row.get("marks");
        Map<String, Object> markMap = new LinkedHashMap<>();
        if (rawMarks instanceof ConfigurationSection section) {
            markMap.putAll(section.getValues(false));
        } else if (rawMarks instanceof Map<?, ?> map) {
            map.forEach((key, value) -> markMap.put(String.valueOf(key), value));
        }
        for (Map.Entry<String, Object> entry : markMap.entrySet()) {
            List<Mark> list = new ArrayList<>();
            if (entry.getValue() instanceof List<?> entries) {
                for (Object one : entries) {
                    Mark mark = mark(one);
                    if (mark == null) {
                        throw new IOException(id + ": mark '" + entry.getKey() + "' has an entry that is no place");
                    }
                    list.add(mark);
                }
            }
            marks.put(entry.getKey(), List.copyOf(list));
        }
        RoomClass cls = roomClass(row.getString("class", "SMALL"));
        Side enter = null;
        String rawEnter = row.getString("enter");
        if (rawEnter != null && !rawEnter.isBlank()) {
            try {
                enter = Side.valueOf(rawEnter.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new IOException(id + ": unknown side '" + rawEnter + "' for enter");
            }
            if (!doors.contains(enter)) {
                throw new IOException(id + ": enter names " + enter + ", which is no door of the room");
            }
        }
        return new RoomDef(id, row.getString("file", id + ".nbt"), row.getString("title", id), cls,
                row.getInt("size", 0), row.getInt("height", 0), row.getInt("base", 0), row.getInt("weight", 3),
                doors, enter, loot, pads, row.getString("props"), marks);
    }

    /** {x, z} or {x, z, dy} as {x, z, dy}. */
    private static int[] spot(List<?> raw) {
        int[] out = new int[3];
        for (int i = 0; i < 3 && i < raw.size(); i++) {
            out[i] = raw.get(i) instanceof Number number ? number.intValue() : 0;
        }
        return out;
    }

    private static Mark mark(Object raw) {
        if (raw instanceof List<?> list) {
            int n = list.size();
            if (n != 2 && n != 3 && n != 4 && n != 6) {
                return null;
            }
            double[] at = new double[n];
            boolean[] whole = new boolean[n];
            for (int i = 0; i < n; i++) {
                if (!(list.get(i) instanceof Number number)) {
                    return null;
                }
                at[i] = number.doubleValue();
                whole[i] = number instanceof Integer || number instanceof Long;
            }
            return new Mark(at, whole, null);
        }
        Map<String, Object> fields = new LinkedHashMap<>();
        if (raw instanceof ConfigurationSection section) {
            fields.putAll(section.getValues(false));
        } else if (raw instanceof Map<?, ?> map) {
            map.forEach((key, value) -> fields.put(String.valueOf(key), value));
        } else {
            return null;
        }
        Mark at = mark(fields.get("at"));
        if (at == null) {
            return null;
        }
        Map<String, Mark> more = new LinkedHashMap<>();
        for (Map.Entry<String, Object> field : fields.entrySet()) {
            if (field.getKey().equals("at")) {
                continue;
            }
            Mark other = mark(field.getValue());
            if (other != null) {
                more.put(field.getKey(), other);
            }
        }
        return new Mark(at.at(), at.whole(), Map.copyOf(more));
    }

    private static List<PropRow> props(Source source, String file) throws IOException {
        try (InputStream in = source.open(file)) {
            if (in == null) {
                throw new IOException("the props file " + file + " is missing");
            }
            JsonObject root = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
            JsonArray list = root.has("props") ? root.getAsJsonArray("props") : new JsonArray();
            List<PropRow> out = new ArrayList<>(list.size());
            for (JsonElement element : list) {
                JsonObject row = element.getAsJsonObject();
                if (!row.has("cmd")) {
                    continue;
                }
                out.add(new PropRow(
                        row.has("item") ? row.get("item").getAsString() : PropRow.DEFAULT_ITEM,
                        row.get("cmd").getAsInt(),
                        number(row, "x", 0), number(row, "y", 1), number(row, "z", 0),
                        (float) number(row, "yaw", 0), (float) number(row, "scale", 1), (float) number(row, "lift", 0.5),
                        (float) number(row, "view", PropRow.DEFAULT_VIEW),
                        row.has("role") ? row.get("role").getAsString() : null));
            }
            return out;
        } catch (RuntimeException e) {
            throw new IOException("the props file " + file + " does not parse: " + e.getMessage(), e);
        }
    }

    private static double number(JsonObject row, String key, double fallback) {
        return row.has(key) ? row.get(key).getAsDouble() : fallback;
    }
}
