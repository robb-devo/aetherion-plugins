package de.aetherion.items.world;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Places drawn in-game with {@code /place} (2026-12-04, Robb: "auf allen Servern immer den Punkt wirklich anzeigen,
 * wo man ist ... bei großen Maps ... relativ akkurat"): any name, as a circle or as an outline of points (as many as
 * a big, ragged area needs), optionally held to a height band. Stored per server in {@code places.yml}. On the place
 * plate they come first, before any plugin's own names, the Area Tool disks and the built-in fallbacks; where drawn
 * places overlap, the smaller one wins, so a hall inside a district inside a region reads right.
 */
public final class PlaceMap {

    public static final double NO_LIMIT = Double.NaN;

    /** A drawn place. A circle has one point and a radius; an outline has three or more points and radius 0. */
    public record Place(String id, String name, String world, List<double[]> points, double radius, double minY,
                        double maxY) {

        boolean contains(Location at) {
            if (at.getWorld() == null || !at.getWorld().getName().equals(world)) {
                return false;
            }
            if (!Double.isNaN(minY) && at.getY() < minY || !Double.isNaN(maxY) && at.getY() > maxY) {
                return false;
            }
            double x = at.getX();
            double z = at.getZ();
            if (radius > 0) {
                double dx = x - points.get(0)[0];
                double dz = z - points.get(0)[1];
                return dx * dx + dz * dz <= radius * radius;
            }
            boolean inside = false;
            for (int i = 0, j = points.size() - 1; i < points.size(); j = i++) {
                double xi = points.get(i)[0];
                double zi = points.get(i)[1];
                double xj = points.get(j)[0];
                double zj = points.get(j)[1];
                if ((zi > z) != (zj > z) && x < (xj - xi) * (z - zi) / (zj - zi) + xi) {
                    inside = !inside;
                }
            }
            return inside;
        }

        /** Ground area in square blocks (the smaller place wins an overlap). */
        double area() {
            if (radius > 0) {
                return Math.PI * radius * radius;
            }
            double sum = 0;
            for (int i = 0, j = points.size() - 1; i < points.size(); j = i++) {
                sum += (points.get(j)[0] + points.get(i)[0]) * (points.get(j)[1] - points.get(i)[1]);
            }
            return Math.abs(sum / 2.0);
        }

        double[] middle() {
            double x = 0;
            double z = 0;
            for (double[] p : points) {
                x += p[0];
                z += p[1];
            }
            return new double[] {x / points.size(), z / points.size()};
        }

        public String shape() {
            String band = Double.isNaN(minY) && Double.isNaN(maxY) ? ""
                    : " y " + (Double.isNaN(minY) ? "…" : (int) minY) + ".." + (Double.isNaN(maxY) ? "…" : (int) maxY);
            return (radius > 0 ? "circle r " + (int) radius : "outline " + points.size() + " points") + band;
        }
    }

    private final JavaPlugin plugin;
    private final File file;
    private final List<Place> places = new CopyOnWriteArrayList<>();

    public PlaceMap(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "places.yml");
        load();
    }

    /** The smallest drawn place here, or null. */
    public Place at(Location at) {
        if (at == null || at.getWorld() == null) {
            return null;
        }
        Place best = null;
        double bestArea = Double.MAX_VALUE;
        for (Place place : places) {
            if (place.contains(at)) {
                double area = place.area();
                if (area < bestArea) {
                    bestArea = area;
                    best = place;
                }
            }
        }
        return best;
    }

    public List<Place> all() {
        return Collections.unmodifiableList(places);
    }

    /** Places in this world whose middle lies within {@code range} blocks, nearest first. */
    public List<Place> near(Location at, double range) {
        List<Place> out = new ArrayList<>();
        for (Place place : places) {
            if (!place.world().equals(at.getWorld().getName())) {
                continue;
            }
            double[] m = place.middle();
            double dx = m[0] - at.getX();
            double dz = m[1] - at.getZ();
            if (dx * dx + dz * dz <= range * range || place.contains(at)) {
                out.add(place);
            }
        }
        out.sort((a, b) -> Double.compare(dist(a, at), dist(b, at)));
        return out;
    }

    private static double dist(Place place, Location at) {
        double[] m = place.middle();
        double dx = m[0] - at.getX();
        double dz = m[1] - at.getZ();
        return dx * dx + dz * dz;
    }

    public Place add(String name, String world, List<double[]> points, double radius, double minY, double maxY) {
        String id = nextId(name);
        Place place = new Place(id, name, world, List.copyOf(points), radius, minY, maxY);
        places.add(place);
        save();
        return place;
    }

    public boolean remove(String id) {
        boolean removed = places.removeIf(place -> place.id().equalsIgnoreCase(id));
        if (removed) {
            save();
        }
        return removed;
    }

    private String nextId(String name) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (base.isEmpty()) {
            base = "place";
        }
        String id = base;
        int n = 2;
        while (byId(id) != null) {
            id = base + "_" + n++;
        }
        return id;
    }

    public Place byId(String id) {
        for (Place place : places) {
            if (place.id().equalsIgnoreCase(id)) {
                return place;
            }
        }
        return null;
    }

    private void load() {
        places.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = config.getConfigurationSection("places");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            List<double[]> points = new ArrayList<>();
            for (String raw : s.getStringList("points")) {
                String[] parts = raw.trim().split("\\s+");
                if (parts.length == 2) {
                    try {
                        points.add(new double[] {Double.parseDouble(parts[0]), Double.parseDouble(parts[1])});
                    } catch (NumberFormatException ignored) {
                        // a broken line is skipped
                    }
                }
            }
            double radius = s.getDouble("radius", 0);
            if (points.isEmpty() || radius <= 0 && points.size() < 3) {
                plugin.getLogger().warning("places.yml: " + id + " has no usable shape, skipped.");
                continue;
            }
            places.add(new Place(id, s.getString("name", id), s.getString("world", "world"), List.copyOf(points), radius,
                    s.contains("min-y") ? s.getDouble("min-y") : NO_LIMIT, s.contains("max-y") ? s.getDouble("max-y") : NO_LIMIT));
        }
    }

    private void save() {
        YamlConfiguration config = new YamlConfiguration();
        config.options().setHeader(List.of("Places drawn in-game with /place (any name; circle or outline; optional height band).",
                "The smaller place wins where two overlap. Drawn places come before every other name on the place plate."));
        for (Place place : places) {
            String base = "places." + place.id() + ".";
            config.set(base + "name", place.name());
            config.set(base + "world", place.world());
            if (place.radius() > 0) {
                config.set(base + "radius", place.radius());
            }
            List<String> points = new ArrayList<>();
            for (double[] p : place.points()) {
                points.add(String.format(Locale.ROOT, "%.1f %.1f", p[0], p[1]));
            }
            config.set(base + "points", points);
            if (!Double.isNaN(place.minY())) {
                config.set(base + "min-y", place.minY());
            }
            if (!Double.isNaN(place.maxY())) {
                config.set(base + "max-y", place.maxY());
            }
        }
        try {
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save places.yml: " + ex.getMessage());
        }
    }
}
