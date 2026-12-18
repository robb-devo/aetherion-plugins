package de.aetherion.items.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import org.bukkit.World;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.logging.Logger;

/**
 * The main island's own {@code island.json} (round islewalk). The island generator ({@code AetherionHub/tools/mainisle})
 * writes it into the world's folder next to {@code scenes.json} and {@code decor.json}: where the things stand that
 * the plugins keep in the world, such as Lucky Vince's machines ({@code casino}) and the herds ({@code fauna}). A world
 * without the file, or a file without a section, has nothing of it; keys nobody reads are passed over, so the
 * generator can add a section before its reader exists.
 */
public final class IslandFile {

    public static final String FILE = "island.json";
    /** The contract's version this plugin was written for; a newer file is still read (unknown keys are skipped). */
    public static final int VERSION = 1;

    private IslandFile() {
    }

    /** The file's top level for {@code world}, or null: no file, or one that cannot be read (the log says why). */
    public static JsonObject read(World world, Logger log) {
        if (world == null) {
            return null;
        }
        File file = new File(world.getWorldFolder(), FILE);
        if (!file.isFile()) {
            return null;
        }
        try {
            JsonObject root = parse(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            int version = root.has("version") && root.get("version").isJsonPrimitive()
                    && root.getAsJsonPrimitive("version").isNumber() ? root.get("version").getAsInt() : VERSION;
            if (version > VERSION && log != null) {
                log.info("[Proof] " + FILE + " in '" + world.getName() + "' is version " + version + " (this build reads "
                        + VERSION + "): read as far as it goes.");
            }
            return root;
        } catch (IOException | RuntimeException ex) {
            if (log != null) {
                log.warning(FILE + " in '" + world.getName() + "' cannot be read, nothing taken from it: " + ex.getMessage());
            }
            return null;
        }
    }

    /** The text as the file's top level; anything but a JSON object is refused. */
    public static JsonObject parse(String text) {
        JsonElement root = JsonParser.parseString(text == null ? "" : text);
        if (!root.isJsonObject()) {
            throw new JsonParseException("the top level is not an object");
        }
        return root.getAsJsonObject();
    }

    /** The list under {@code key}, or null when the file has none (also when it is something else than a list). */
    public static JsonArray section(JsonObject root, String key) {
        if (root == null || !root.has(key) || !root.get(key).isJsonArray()) {
            return null;
        }
        return root.getAsJsonArray(key);
    }

    /** A string field, trimmed, or null when it is missing, null or not a string. */
    public static String text(JsonObject entry, String key) {
        if (entry == null || !entry.has(key) || !entry.get(key).isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive value = entry.getAsJsonPrimitive(key);
        return value.isString() ? value.getAsString().trim() : null;
    }

    /** A number field, or {@code fallback} when it is missing or not a number. */
    public static double number(JsonObject entry, String key, double fallback) {
        if (entry == null || !entry.has(key) || !entry.get(key).isJsonPrimitive()
                || !entry.getAsJsonPrimitive(key).isNumber()) {
            return fallback;
        }
        double value = entry.get(key).getAsDouble();
        return Double.isFinite(value) ? value : fallback;
    }

    /** Three numbers {@code [x, y, z]}, or null when the field is anything else. */
    public static double[] point(JsonObject entry, String key) {
        if (entry == null || !entry.has(key) || !entry.get(key).isJsonArray()) {
            return null;
        }
        JsonArray array = entry.getAsJsonArray(key);
        if (array.size() != 3) {
            return null;
        }
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) {
            JsonElement part = array.get(i);
            if (!part.isJsonPrimitive() || !part.getAsJsonPrimitive().isNumber()) {
                return null;
            }
            out[i] = part.getAsDouble();
            if (!Double.isFinite(out[i])) {
                return null;
            }
        }
        return out;
    }
}
