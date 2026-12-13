package de.aetherion.tutorial;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Location;
import org.bukkit.World;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The named spots of the isle: where the bell hangs, where Burr stands, where the coal seam is. The world generator
 * ({@code tools/isle}) writes them to {@code isle.json} in the world folder, so the lessons never carry a coordinate
 * of their own and a rebuilt island moves its lessons with it.
 */
public final class Marks {

    private record Spot(double x, double y, double z, float yaw, double radius) {
    }

    private final Map<String, Spot> spots = new HashMap<>();
    /** Further fields of a mark as written (a wild-pet area's "kinds" and "count"). */
    private final Map<String, JsonObject> extra = new HashMap<>();
    /** The lesson trail from the Landing to the ferry: {x, z} points about two blocks apart (may be empty). */
    private final java.util.List<double[]> trail = new java.util.ArrayList<>();
    /** Ways that join the trail where it does not run ({x, z} points; their ends meet the trail). */
    private final java.util.List<java.util.List<double[]>> links = new java.util.ArrayList<>();
    /** Named lines (the quarry's cart track): {x, y, z} points a quarter block apart, in order. */
    private final Map<String, java.util.List<double[]>> lines = new HashMap<>();

    private Marks() {
    }

    public static Marks load(File file) throws IOException {
        Marks marks = new Marks();
        String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        JsonObject root = JsonParser.parseString(text).getAsJsonObject();
        if (root.has("trail") && root.get("trail").isJsonArray()) {
            for (JsonElement point : root.getAsJsonArray("trail")) {
                if (point.isJsonArray() && point.getAsJsonArray().size() >= 2) {
                    marks.trail.add(new double[] {point.getAsJsonArray().get(0).getAsDouble(),
                            point.getAsJsonArray().get(1).getAsDouble()});
                }
            }
        }
        marks.readLinks(root);
        if (root.has("lines") && root.get("lines").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("lines").entrySet()) {
                java.util.List<double[]> points = new java.util.ArrayList<>();
                if (e.getValue().isJsonArray()) {
                    for (JsonElement point : e.getValue().getAsJsonArray()) {
                        if (point.isJsonArray() && point.getAsJsonArray().size() >= 3) {
                            points.add(new double[] {point.getAsJsonArray().get(0).getAsDouble(),
                                    point.getAsJsonArray().get(1).getAsDouble(),
                                    point.getAsJsonArray().get(2).getAsDouble()});
                        }
                    }
                }
                marks.lines.put(e.getKey(), points);
            }
        }
        JsonObject all = root.getAsJsonObject("marks");
        if (all == null) {
            return marks;
        }
        for (Map.Entry<String, JsonElement> e : all.entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            double x = o.get("x").getAsDouble();
            double y = o.get("y").getAsDouble();
            double z = o.get("z").getAsDouble();
            float yaw = o.has("yaw") ? o.get("yaw").getAsFloat() : Float.NaN;
            double radius = o.has("radius") ? o.get("radius").getAsDouble() : 0.0;
            marks.spots.put(e.getKey(), new Spot(x, y, z, yaw, radius));
            marks.extra.put(e.getKey(), o);
        }
        return marks;
    }

    /**
     * Spots and a side way the plugin carries itself, for an island whose {@code isle.json} was written before the
     * place existed (the old graveyard, 2026-12-04; {@code tools/isle/graves_cells.py} writes the file): marks that
     * are missing are added, and {@code spur} (the way to the place) is walked out and back from the trail point
     * nearest to {@code after}, as the generator's own trail does. Nothing happens when {@code key} is already known.
     *
     * @return true when the place was added
     */
    public boolean adopt(String key, java.io.Reader json) {
        if (has(key)) {
            return false;
        }
        JsonObject root = JsonParser.parseReader(json).getAsJsonObject();
        JsonObject all = root.getAsJsonObject("marks");
        if (all == null || !all.has(key)) {
            return false;
        }
        for (Map.Entry<String, JsonElement> e : all.entrySet()) {
            if (spots.containsKey(e.getKey())) {
                continue;
            }
            JsonObject o = e.getValue().getAsJsonObject();
            spots.put(e.getKey(), new Spot(o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble(),
                    o.has("yaw") ? o.get("yaw").getAsFloat() : Float.NaN, o.has("radius") ? o.get("radius").getAsDouble() : 0.0));
            extra.put(e.getKey(), o);
        }
        java.util.List<double[]> spur = new java.util.ArrayList<>();
        if (root.has("spur") && root.get("spur").isJsonArray()) {
            for (JsonElement point : root.getAsJsonArray("spur")) {
                if (point.isJsonArray() && point.getAsJsonArray().size() >= 2) {
                    spur.add(new double[] {point.getAsJsonArray().get(0).getAsDouble(),
                            point.getAsJsonArray().get(1).getAsDouble()});
                }
            }
        }
        if (spur.size() < 2 || trail.size() < 2 || !root.has("after") || !root.get("after").isJsonArray()) {
            return true;
        }
        double ax = root.getAsJsonArray("after").get(0).getAsDouble();
        double az = root.getAsJsonArray("after").get(1).getAsDouble();
        int at = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < trail.size(); i++) {
            double d = Math.hypot(trail.get(i)[0] - ax, trail.get(i)[1] - az);
            if (d < best) {
                best = d;
                at = i;
            }
        }
        if (best > 8.0) {
            return true;
        }
        java.util.List<double[]> loop = new java.util.ArrayList<>(spur);
        for (int i = spur.size() - 1; i >= 0; i--) {
            loop.add(spur.get(i));
        }
        loop.add(trail.get(at));
        trail.addAll(at + 1, loop);
        return true;
    }

    private void readLinks(JsonObject root) {
        if (!root.has("links") || !root.get("links").isJsonArray()) {
            return;
        }
        for (JsonElement way : root.getAsJsonArray("links")) {
            if (!way.isJsonArray()) {
                continue;
            }
            java.util.List<double[]> points = new java.util.ArrayList<>();
            for (JsonElement point : way.getAsJsonArray()) {
                if (point.isJsonArray() && point.getAsJsonArray().size() >= 2) {
                    points.add(new double[] {point.getAsJsonArray().get(0).getAsDouble(),
                            point.getAsJsonArray().get(1).getAsDouble()});
                }
            }
            if (points.size() >= 2) {
                links.add(points);
            }
        }
    }

    /**
     * The links the plugin carries itself ({@code isle/links.json}), for an island built before its isle.json had
     * them. False (nothing changes) when the island's own file has links already.
     */
    public boolean adoptLinks(java.io.Reader json) {
        if (!links.isEmpty()) {
            return false;
        }
        readLinks(JsonParser.parseReader(json).getAsJsonObject());
        return !links.isEmpty();
    }

    /** The ways that join the trail. Not to be changed. */
    public java.util.List<java.util.List<double[]>> links() {
        return links;
    }

    /** The lesson trail, in walking order. Not to be changed. */
    public java.util.List<double[]> trail() {
        return trail;
    }

    /** A named line ({x, y, z} points in order), or an empty list. Not to be changed. */
    public java.util.List<double[]> line(String name) {
        return lines.getOrDefault(name, java.util.List.of());
    }

    public boolean has(String key) {
        return key != null && spots.containsKey(key);
    }

    public Set<String> keys() {
        return spots.keySet();
    }

    /** The middle of the marked block, feet height; yaw from the mark when it has one. Null for an unknown key. */
    public Location at(World world, String key) {
        Spot s = key == null ? null : spots.get(key);
        if (s == null || world == null) {
            return null;
        }
        return new Location(world, s.x() + 0.5, s.y(), s.z() + 0.5, Float.isNaN(s.yaw()) ? 0f : s.yaw(), 0f);
    }

    /** The marked block itself (integer coordinates as written). */
    public Location block(World world, String key) {
        Spot s = key == null ? null : spots.get(key);
        if (s == null || world == null) {
            return null;
        }
        return new Location(world, s.x(), s.y(), s.z());
    }

    /** A further field of the mark as text ({@code "kinds"} of a wild-pet area), or null. */
    public String text(String key, String field) {
        JsonObject o = key == null ? null : extra.get(key);
        if (o == null || field == null || !o.has(field) || !o.get(field).isJsonPrimitive()) {
            return null;
        }
        return o.get(field).getAsString();
    }

    /** A further whole-number field of the mark ({@code "count"} of a wild-pet area), or {@code fallback}. */
    public int number(String key, String field, int fallback) {
        String value = text(key, field);
        if (value == null) {
            return fallback;
        }
        try {
            return (int) Math.round(Double.parseDouble(value));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public double radius(String key, double fallback) {
        Spot s = key == null ? null : spots.get(key);
        return s == null || s.radius() <= 0.0 ? fallback : s.radius();
    }
}
