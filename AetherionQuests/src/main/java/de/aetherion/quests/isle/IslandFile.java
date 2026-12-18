package de.aetherion.quests.isle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The main island's {@code island.json} (round islewalk, 2026-12-18): the island generator
 * ({@code AetherionHub/tools/mainisle}) writes it into the main world's folder beside {@code scenes.json} and
 * {@code decor.json}. Quests reads two of its sections: the notice boards ({@code boards}) and the hidden exploration
 * chests ({@code chests}); the casino and the fauna belong to other plugins. A missing file or section means nothing
 * to do, unknown keys are ignored, and an entry that cannot be used is left out with a line in {@link #problems()},
 * so one bad entry never takes the others with it. Pure: no Bukkit, so the tests read the sample file directly.
 */
public final class IslandFile {

    /** The file's name in the world folder. */
    public static final String NAME = "island.json";

    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final Set<String> FACINGS = Set.of("north", "south", "east", "west");
    private static final Set<String> KINDS = Set.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");

    /**
     * A notice board: {@code at} is the middle of the board's face in world coordinates, {@code yaw} the way the face
     * looks (game yaw: 0 south/+z, 90 west, 180 north, -90 east), {@code w}/{@code h} the face's size in blocks.
     */
    public record Board(String id, String name, String pool, double x, double y, double z, float yaw, double w,
                        double h) {
    }

    /** A hidden chest: the cell it stands in (air with a floor), its rarity and the side its front faces. */
    public record Chest(String id, int x, int y, int z, String kind, String facing) {

        /** The exploration chest's scatter spot id ({@code ExploreChestService.seed}). */
        public String spot() {
            return IslandChests.SPOT_PREFIX + id;
        }
    }

    private final List<Board> boards;
    private final List<Chest> chests;
    private final List<String> problems;

    private IslandFile(List<Board> boards, List<Chest> chests, List<String> problems) {
        this.boards = List.copyOf(boards);
        this.chests = List.copyOf(chests);
        this.problems = List.copyOf(problems);
    }

    public static IslandFile empty() {
        return new IslandFile(List.of(), List.of(), List.of());
    }

    /** The world folder's island.json, or an empty one when there is none (or it cannot be read). */
    public static IslandFile read(File worldFolder) {
        if (worldFolder == null) {
            return empty();
        }
        File file = new File(worldFolder, NAME);
        if (!file.isFile()) {
            return empty();
        }
        try {
            return parse(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        } catch (IOException ex) {
            return new IslandFile(List.of(), List.of(), List.of("cannot read " + file + ": " + ex.getMessage()));
        }
    }

    /** Reads the file's text. Never throws: what cannot be used is listed in {@link #problems()}. */
    public static IslandFile parse(String json) {
        List<String> problems = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return empty();
        }
        JsonObject root;
        try {
            JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) {
                return new IslandFile(List.of(), List.of(), List.of("island.json is not an object"));
            }
            root = parsed.getAsJsonObject();
        } catch (JsonParseException | IllegalStateException ex) {
            return new IslandFile(List.of(), List.of(), List.of("island.json does not parse: " + ex.getMessage()));
        }
        List<Board> boards = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (JsonObject o : objects(root, "boards", problems)) {
            String id = id(o, "boards", problems);
            double[] at = triple(o, "at");
            if (id == null) {
                continue;
            }
            if (at == null) {
                problems.add("boards." + id + ": no \"at\" [x, y, z]");
                continue;
            }
            if (!seen.add(id)) {
                problems.add("boards." + id + ": the id is used twice, the second is left out");
                continue;
            }
            String name = text(o, "name", "Notice Board");
            String pool = text(o, "pool", id);
            double w = clamp(number(o, "w", 1.6), 0.5, 6.0);
            double h = clamp(number(o, "h", 1.8), 0.5, 6.0);
            boards.add(new Board(id, name, pool.toLowerCase(Locale.ROOT), at[0], at[1], at[2],
                    (float) number(o, "yaw", 0.0), w, h));
        }
        List<Chest> chests = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        Set<String> cells = new LinkedHashSet<>();
        for (JsonObject o : objects(root, "chests", problems)) {
            String id = id(o, "chests", problems);
            double[] cell = triple(o, "cell");
            if (id == null) {
                continue;
            }
            if (cell == null) {
                problems.add("chests." + id + ": no \"cell\" [x, y, z]");
                continue;
            }
            String kind = text(o, "kind", "COMMON").toUpperCase(Locale.ROOT);
            if (!KINDS.contains(kind)) {
                problems.add("chests." + id + ": kind \"" + kind + "\" is none of " + KINDS + ", COMMON instead");
                kind = "COMMON";
            }
            String facing = text(o, "facing", "south").toLowerCase(Locale.ROOT);
            if (!FACINGS.contains(facing)) {
                problems.add("chests." + id + ": facing \"" + facing + "\" is none of " + FACINGS + ", south instead");
                facing = "south";
            }
            int x = (int) Math.floor(cell[0]);
            int y = (int) Math.floor(cell[1]);
            int z = (int) Math.floor(cell[2]);
            if (!ids.add(id)) {
                problems.add("chests." + id + ": the id is used twice, the second is left out");
                continue;
            }
            if (!cells.add(x + "," + y + "," + z)) {
                problems.add("chests." + id + ": another chest stands in " + x + " " + y + " " + z + ", left out");
                continue;
            }
            chests.add(new Chest(id, x, y, z, kind, facing));
        }
        return new IslandFile(boards, chests, problems);
    }

    public List<Board> boards() {
        return boards;
    }

    public List<Chest> chests() {
        return chests;
    }

    /** What was left out and why (for the server log). */
    public List<String> problems() {
        return problems;
    }

    public boolean isEmpty() {
        return boards.isEmpty() && chests.isEmpty();
    }

    // ------------------------------------------------------------------ reading helpers

    private static List<JsonObject> objects(JsonObject root, String key, List<String> problems) {
        List<JsonObject> out = new ArrayList<>();
        JsonElement section = root.get(key);
        if (section == null || section.isJsonNull()) {
            return out;
        }
        if (!section.isJsonArray()) {
            problems.add(key + ": not a list");
            return out;
        }
        JsonArray array = section.getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            JsonElement e = array.get(i);
            if (e != null && e.isJsonObject()) {
                out.add(e.getAsJsonObject());
            } else {
                problems.add(key + "[" + i + "]: not an object");
            }
        }
        return out;
    }

    private static String id(JsonObject o, String section, List<String> problems) {
        String raw = text(o, "id", null);
        if (raw == null || raw.isBlank()) {
            problems.add(section + ": an entry without an id");
            return null;
        }
        String id = raw.trim().toLowerCase(Locale.ROOT);
        if (!ID.matcher(id).matches()) {
            problems.add(section + "." + raw + ": an id is lower case letters, digits and _");
            return null;
        }
        return id;
    }

    private static String text(JsonObject o, String key, String fallback) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) {
            return fallback;
        }
        String s = e.getAsString();
        return s == null || s.isBlank() ? fallback : s.trim();
    }

    private static double number(JsonObject o, String key, double fallback) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            return fallback;
        }
        double d = e.getAsDouble();
        return Double.isFinite(d) ? d : fallback;
    }

    private static double[] triple(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() != 3) {
            return null;
        }
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) {
            JsonElement v = e.getAsJsonArray().get(i);
            if (v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber()) {
                return null;
            }
            out[i] = v.getAsDouble();
            if (!Double.isFinite(out[i])) {
                return null;
            }
        }
        return out;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
