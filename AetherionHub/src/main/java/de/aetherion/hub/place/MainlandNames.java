package de.aetherion.hub.place;

import de.aetherion.hub.AetherionHub;

import org.bukkit.Location;

import java.util.List;

/**
 * Names for Origin's mainland on the place plate top right (2026-12-04 zone check: mmo-r had one Area Tool disk, the
 * Colosseum, so everything else read "Wilderness"). Circles of the rebuilt island's districts
 * ({@code tools/mainisle/out/config/hub-mainland-names.json}). They only fill the gaps: Items' {@code places.yml}
 * names the whole island, owner names (the isles) and every Area Tool disk come first. Only in the world the
 * island pads run in, and only while the island pads are on (the mainland server).
 */
public final class MainlandNames {

    /** {@code minY} keeps a place to a height band (the summit); {@code -1000} = any height. */
    private record Place(String name, double x, double z, double radius, double minY) {
        double reach(Location at) {
            double dx = at.getX() - x;
            double dz = at.getZ() - z;
            double d = dx * dx + dz * dz;
            return d <= radius * radius && at.getY() >= minY ? d / (radius * radius) : -1.0d;
        }
    }

    private static final double ANY = -1000.0d;

    /** Most specific first only where they overlap: the nearest centre, relative to its radius, wins. */
    private static final List<Place> PLACES = List.of(
            new Place("The High Bell", -268.5, -109.5, 26, 180),
            new Place("Lullvane", 14, -158, 90, ANY),
            new Place("Anker Harbour", 40, -282, 90, ANY),
            new Place("Gullrest", -98, -372, 45, ANY),
            new Place("Whisperwood", -246, -352, 90, ANY),
            new Place("Mount Skyreach", -262, -104, 130, ANY),
            new Place("Clucksworth", -206, 122, 80, ANY),
            new Place("Southridge", 30, 110, 70, ANY),
            new Place("The Colosseum", 89, 196, 40, ANY),
            new Place("The Borderlands", 240, 130, 130, ANY),
            new Place("King's Reach", 420, 290, 45, ANY),
            new Place("Eastwood", 240, -200, 90, ANY),
            new Place("Mirror Mere", 236, -100, 40, ANY),
            new Place("Bloomfield", 196, -340, 60, ANY),
            new Place("Seawatch Head", 104, -470, 30, ANY));

    /**
     * The island pads' own spots (Robb's second full run: the plate read "Wilderness" on the pad to the Mining
     * Isle, which lies between the Capital's and the Shabby Mine's circles). Read from the pads as they are
     * configured on this server, so a pad that moves takes its name along.
     */
    private static volatile List<Place> pads = List.of();
    private static final double PAD_RADIUS = 16.0d;

    private MainlandNames() {
    }

    /** The Leap's name for a pad id ({@code origin_to_mining} -> "Miner's Leap"). */
    public static String padName(String id) {
        String to = id.substring("origin_to_".length()).toLowerCase(java.util.Locale.ROOT);
        return switch (to) {
            case "mining" -> "Miner's Leap";
            case "forage", "foraging" -> "Forager's Leap";
            case "farming", "farm" -> "Farmer's Leap";
            case "fishing", "fish" -> "Angler's Leap";
            default -> "Isle Leap";
        };
    }

    private static List<Place> readPads(AetherionHub plugin, String world) {
        org.bukkit.configuration.ConfigurationSection section = plugin.getConfig().getConfigurationSection("island-pads.pads");
        if (section == null) {
            return List.of();
        }
        List<Place> out = new java.util.ArrayList<>();
        for (String id : section.getKeys(false)) {
            org.bukkit.configuration.ConfigurationSection pad = section.getConfigurationSection(id);
            if (pad == null || !id.startsWith("origin_to_") || !world.equals(pad.getString("world", world))
                    || !pad.isSet("min.x") || !pad.isSet("max.x")) {
                continue;
            }
            double x = (pad.getDouble("min.x") + pad.getDouble("max.x") + 1.0d) / 2.0d;
            double z = (pad.getDouble("min.z") + pad.getDouble("max.z") + 1.0d) / 2.0d;
            out.add(new Place(padName(id), x, z, PAD_RADIUS, ANY));
        }
        return List.copyOf(out);
    }

    public static void register(AetherionHub plugin) {
        if (plugin == null || !plugin.getConfig().getBoolean("island-pads.enabled", false)) {
            return;
        }
        String world = plugin.getConfig().getString("island-pads.world", "world");
        pads = readPads(plugin, world);
        java.util.function.Function<Location, String> namer = at -> at.getWorld().getName().equals(world) ? nameAt(at) : null;
        if (hand(namer)) {
            plugin.getLogger().info("Mainland place names on: " + PLACES.size() + " places and " + pads.size()
                    + " island pads in " + world + ".");
        } else {
            plugin.getLogger().info("Items has no fallback place names (yet): the plate keeps the Area Tool names.");
        }
    }

    public static void unregister() {
        hand(null);
    }

    /** Items is a soft dependency of the Hub: reached by name, so the Hub builds and runs without it. */
    private static boolean hand(java.util.function.Function<Location, String> namer) {
        try {
            Class.forName("de.aetherion.items.world.AreaService")
                    .getMethod("fallbackNamer", java.util.function.Function.class).invoke(null, namer);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            return false;
        }
    }

    static String nameAt(Location at) {
        String best = null;
        double bestReach = Double.MAX_VALUE;
        // a pad's own spot comes before the wide circle it may stand in
        for (Place pad : pads) {
            if (pad.reach(at) >= 0.0d) {
                return pad.name();
            }
        }
        for (Place place : PLACES) {
            double reach = place.reach(at);
            if (reach >= 0.0d && reach < bestReach) {
                bestReach = reach;
                best = place.name();
            }
        }
        return best;
    }
}
