package de.aetherion.items.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The rules of the island's herds ({@link IslandFauna}, round islewalk) that need no server: what the {@code fauna}
 * section of {@code island.json} may ask for, which kinds and variants exist, where an animal may be set down, when a
 * player sees a spot and when an animal has left its circle.
 *
 * <p>Robb, 2026-12-18: "auch gern, einzeln, sinnvoll und NICHT übertrieben, ein PAAR tiere, in der welt verteilt
 * spawnen lassen. nich einfach alles überall. koordiniert und passend. ICH WILL KEIN KAMEL SEHEN XD"
 */
final class FaunaRules {

    /** One herd of the file: {@code babies} of {@code count} are young; the variants are given out in turn. */
    record Herd(String id, EntityType kind, int count, double x, double y, double z, double radius,
                List<String> variants, int babies) {

        /** The variant for the {@code turn}-th animal, or null for vanilla's own pick. */
        String variantFor(int turn) {
            return variants.isEmpty() ? null : variants.get(Math.floorMod(turn, variants.size()));
        }
    }

    /** The file's herds, in its order, and what was refused or changed (one line each). */
    record Parsed(List<Herd> herds, List<String> problems) {
    }

    /** At most this many animals in one herd: a few, not a flock (Robb: "NICHT übertrieben"). */
    static final int MAX_COUNT = 8;
    static final double MIN_RADIUS = 2.0;
    static final double MAX_RADIUS = 24.0;

    /** The kinds a herd may be: farm stock and the quiet wild ones of a green, temperate island. */
    static final Set<EntityType> KINDS = Collections.unmodifiableSet(EnumSet.of(
            EntityType.CHICKEN, EntityType.COW, EntityType.PIG, EntityType.SHEEP, EntityType.RABBIT,
            EntityType.HORSE, EntityType.DONKEY, EntityType.MULE, EntityType.GOAT, EntityType.MOOSHROOM,
            EntityType.FOX, EntityType.CAT, EntityType.OCELOT, EntityType.WOLF, EntityType.FROG,
            EntityType.PARROT, EntityType.TURTLE, EntityType.BEE));

    /**
     * Never, whatever the file says (Robb, 2026-12-18: "ICH WILL KEIN KAMEL SEHEN XD"); the llamas and the armadillo
     * belong to the same deserts and badlands, and the island has none.
     */
    static final Set<EntityType> NEVER = Collections.unmodifiableSet(EnumSet.of(
            EntityType.CAMEL, EntityType.LLAMA, EntityType.TRADER_LLAMA, EntityType.ARMADILLO));

    /** Wider than a block (horses 1.4, a turtle 1.2): the cells round their spot must be free as well. */
    static final Set<EntityType> WIDE = Collections.unmodifiableSet(EnumSet.of(
            EntityType.HORSE, EntityType.DONKEY, EntityType.MULE, EntityType.TURTLE));

    /** No young of their own in 1.21.1: a frog's young is a tadpole, a parrot never is one. */
    static final Set<EntityType> NO_BABIES = Collections.unmodifiableSet(EnumSet.of(EntityType.FROG, EntityType.PARROT));

    static final List<String> CAT_TYPES = List.of("tabby", "black", "red", "siamese", "british_shorthair", "calico",
            "persian", "ragdoll", "white", "jellie", "all_black");
    static final List<String> WOLF_VARIANTS = List.of("pale", "spotted", "snowy", "black", "ashen", "rusty", "woods",
            "chestnut", "striped");
    static final List<String> FROG_VARIANTS = List.of("temperate", "warm", "cold");
    static final List<String> FOX_TYPES = List.of("red", "snow");
    /** No killer bunny: it is a monster. */
    static final List<String> RABBIT_TYPES = List.of("brown", "white", "black", "black_and_white", "gold",
            "salt_and_pepper");
    static final List<String> PARROT_VARIANTS = List.of("red", "blue", "green", "cyan", "gray");
    static final List<String> MOOSHROOM_VARIANTS = List.of("red", "brown");
    static final List<String> HORSE_COLORS = List.of("white", "creamy", "chestnut", "brown", "black", "gray",
            "dark_brown");
    static final List<String> HORSE_STYLES = List.of("none", "white", "whitefield", "white_dots", "black_dots");

    /** A spot this close to a player is seen whichever way they look. */
    static final double CLOSE = 6.0;
    /** cos 75°: half the widest field of view players use, a little more for a turn of the head. */
    static final double COS_VIEW = Math.cos(Math.toRadians(75.0));
    /** Beyond the circle by more than this, or this far above or below home: lost, not just strayed. */
    static final double LOST_EXTRA = 12.0;
    static final double LOST_DY = 8.0;
    /** A spot's ground may lie this far above or below the herd's home (no roofs, no ravines). */
    static final double GROUND_DY = 6.0;

    private FaunaRules() {
    }

    // ── the file ────────────────────────────────────────────────────────────

    /** The {@code fauna} section of an island.json: every good herd, and a line for each refusal or change. */
    static Parsed parse(JsonObject root) {
        List<Herd> herds = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        JsonArray section = IslandFile.section(root, "fauna");
        if (section == null) {
            if (root != null && root.has("fauna") && !root.get("fauna").isJsonNull()) {
                problems.add("fauna: not a list, no herds");
            }
            return new Parsed(herds, problems);
        }
        Set<String> ids = new HashSet<>();
        int index = 0;
        for (JsonElement element : section) {
            String where = "fauna[" + index++ + "]";
            if (!element.isJsonObject()) {
                problems.add(where + ": not an object");
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            String id = IslandFile.text(entry, "id");
            if (id == null || !id.matches("[A-Za-z0-9_.-]{1,48}")) {
                problems.add(where + ": id missing or not [A-Za-z0-9_.-], at most 48");
                continue;
            }
            where = "fauna '" + id + "'";
            if (!ids.add(id)) {
                problems.add(where + ": the id is there twice, the first one counts");
                continue;
            }
            String kindName = IslandFile.text(entry, "kind");
            EntityType kind = kind(kindName);
            if (kind == null) {
                problems.add(where + ": kind '" + kindName + "' is no entity type");
                continue;
            }
            if (NEVER.contains(kind)) {
                problems.add(where + ": no " + kind.name() + " on the island, ever (Robb, 2026-12-18: no camels,"
                        + " no desert animals)");
                continue;
            }
            if (!KINDS.contains(kind)) {
                problems.add(where + ": " + kind.name() + " is not a herd animal of the island " + sorted(KINDS));
                continue;
            }
            double rawCount = IslandFile.number(entry, "count", -1);
            if (rawCount != Math.rint(rawCount) || rawCount < 1 || rawCount > MAX_COUNT) {
                problems.add(where + ": count must be a whole number 1.." + MAX_COUNT);
                continue;
            }
            int count = (int) rawCount;
            double[] at = IslandFile.point(entry, "at");
            if (at == null) {
                problems.add(where + ": at is not [x, y, z]");
                continue;
            }
            double radius = IslandFile.number(entry, "radius", -1);
            if (radius < MIN_RADIUS || radius > MAX_RADIUS) {
                problems.add(where + ": radius must lie in " + MIN_RADIUS + ".." + MAX_RADIUS);
                continue;
            }
            List<String> variants = variants(entry, kind, where, problems);
            double rawBabies = IslandFile.number(entry, "baby", 0);
            int babies = (int) Math.max(0, Math.min(count, Math.floor(rawBabies)));
            if (rawBabies != babies) {
                problems.add(where + ": baby must be a whole number 0..count, " + babies + " taken");
            }
            if (babies > 0 && NO_BABIES.contains(kind)) {
                problems.add(where + ": a " + kind.name() + " has no young of its own, all grown");
                babies = 0;
            }
            herds.add(new Herd(id, kind, count, at[0], at[1], at[2], radius, variants, babies));
        }
        return new Parsed(herds, problems);
    }

    static EntityType kind(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            return EntityType.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** null or missing: vanilla's pick; one name, or a list given out in turn (a mixed herd). Bad names drop out. */
    private static List<String> variants(JsonObject entry, EntityType kind, String where, List<String> problems) {
        if (!entry.has("variant") || entry.get("variant").isJsonNull()) {
            return List.of();
        }
        List<String> named = new ArrayList<>();
        JsonElement value = entry.get("variant");
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            named.add(value.getAsString());
        } else if (value.isJsonArray()) {
            for (JsonElement part : value.getAsJsonArray()) {
                if (part.isJsonPrimitive() && part.getAsJsonPrimitive().isString()) {
                    named.add(part.getAsString());
                } else {
                    problems.add(where + ": a variant that is not a name was left out");
                }
            }
        } else {
            problems.add(where + ": variant is neither a name nor a list of names, vanilla picks");
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String name : named) {
            String problem = variantProblem(kind, name);
            if (problem == null) {
                out.add(name.trim().toLowerCase(Locale.ROOT));
            } else {
                problems.add(where + ": " + problem);
            }
        }
        return List.copyOf(out);
    }

    /** Why {@code variant} is no variant of {@code kind}, or null when it is one. */
    static String variantProblem(EntityType kind, String variant) {
        String name = variant == null ? "" : variant.trim().toLowerCase(Locale.ROOT);
        if (kind == EntityType.HORSE) {
            String[] parts = name.split("/", -1);
            if (parts.length > 2 || !HORSE_COLORS.contains(parts[0])
                    || (parts.length == 2 && !HORSE_STYLES.contains(parts[1]))) {
                return "horse variant '" + variant + "' is not <colour> or <colour>/<markings> of " + HORSE_COLORS
                        + " / " + HORSE_STYLES;
            }
            return null;
        }
        List<String> names = variantNames(kind);
        if (names.isEmpty()) {
            return kind.name() + " has no variants in 1.21.1, '" + variant + "' left out";
        }
        return names.contains(name) ? null : "'" + variant + "' is not a " + kind.name() + " variant " + names;
    }

    /** The variant names of {@code kind} (the game's keys, lower case); none for kinds that have no variants. */
    static List<String> variantNames(EntityType kind) {
        return switch (kind) {
            case SHEEP -> Arrays.stream(DyeColor.values()).map(c -> c.name().toLowerCase(Locale.ROOT)).toList();
            case CAT -> CAT_TYPES;
            case HORSE -> HORSE_COLORS;
            case FOX -> FOX_TYPES;
            case FROG -> FROG_VARIANTS;
            case RABBIT -> RABBIT_TYPES;
            case PARROT -> PARROT_VARIANTS;
            case WOLF -> WOLF_VARIANTS;
            case MOOSHROOM -> MOOSHROOM_VARIANTS;
            default -> List.of();
        };
    }

    private static List<String> sorted(Set<EntityType> kinds) {
        return kinds.stream().map(Enum::name).sorted().toList();
    }

    // ── where an animal may be set down ─────────────────────────────────────

    /** One column of cells as the spot finder sees it. */
    interface Column {
        Material type(int y);

        /** Has a collision box an animal stands on or bumps into. */
        boolean solid(int y);

        /** Water in it: a liquid, a waterlogged block, a bubble column. */
        boolean wet(int y);
    }

    /**
     * An animal can stand with its feet at {@code feetY}: firm, dry ground under it that is no roof edge, fence or
     * leaf, and two free, dry, harmless cells for its body (never in water or in a block).
     */
    static boolean standsAt(Column column, int feetY) {
        int ground = feetY - 1;
        if (!column.solid(ground) || column.wet(ground) || !groundKind(column.type(ground))) {
            return false;
        }
        return free(column, feetY) && free(column, feetY + 1);
    }

    /**
     * A cell an animal's body may take: nothing solid, no water, nothing that hurts or holds it. A layer of snow on
     * the ground counts as free (the game calls it solid, but a goat on Skyreach stands in it).
     */
    static boolean free(Column column, int y) {
        Material type = column.type(y);
        return (!column.solid(y) || type == Material.SNOW) && !column.wet(y) && !hazard(type);
    }

    /** Ground a herd stands on. Not leaves (tree tops), fences, walls, glass or bars, nothing hot or sticky. */
    static boolean groundKind(Material type) {
        String name = type.name();
        if (name.endsWith("_LEAVES") || name.endsWith("GLASS") || name.endsWith("_GLASS_PANE")
                || name.endsWith("_FENCE") || name.endsWith("_FENCE_GATE") || name.endsWith("_WALL")
                || name.endsWith("_BARS") || name.endsWith("_BED") || name.endsWith("_SIGN")) {
            return false;
        }
        return switch (type) {
            case BARRIER, MAGMA_BLOCK, CACTUS, CAMPFIRE, SOUL_CAMPFIRE, POWDER_SNOW, SCAFFOLDING, HONEY_BLOCK,
                 SLIME_BLOCK, LIGHT, SPAWNER, HOPPER, CHEST, TRAPPED_CHEST, BARREL, LECTERN, BELL, LANTERN,
                 SOUL_LANTERN, CHAIN, END_ROD, LIGHTNING_ROD, POINTED_DRIPSTONE, ICE, PACKED_ICE, BLUE_ICE,
                 FROSTED_ICE, FARMLAND, DIRT_PATH -> false;
            default -> true;
        };
    }

    /** What may not be where an animal's body goes: fire, thorns, webs, deep snow, portals, water plants. */
    static boolean hazard(Material type) {
        return switch (type) {
            case WATER, LAVA, FIRE, SOUL_FIRE, SWEET_BERRY_BUSH, CACTUS, POWDER_SNOW, COBWEB, WITHER_ROSE,
                 BUBBLE_COLUMN, NETHER_PORTAL, END_PORTAL, END_GATEWAY, POINTED_DRIPSTONE, SEAGRASS, TALL_SEAGRASS,
                 KELP, KELP_PLANT, SCAFFOLDING, LADDER, VINE, TRIPWIRE, STONE_PRESSURE_PLATE,
                 LIGHT_WEIGHTED_PRESSURE_PLATE, HEAVY_WEIGHTED_PRESSURE_PLATE -> true;
            default -> type.name().endsWith("_PRESSURE_PLATE") || type.name().endsWith("_CARPET");
        };
    }

    /** A point in a disk of {@code radius} round the middle, evenly spread, from two numbers in [0, 1). */
    static double[] inDisk(double radius, double u, double v) {
        double r = radius * Math.sqrt(Math.max(0.0, Math.min(1.0, u)));
        double angle = 2.0 * Math.PI * v;
        return new double[]{r * Math.cos(angle), r * Math.sin(angle)};
    }

    // ── sight and the circle ────────────────────────────────────────────────

    /**
     * A player at the origin who looks along {@code look} may see a spot {@code d} away: within {@code range}, and
     * close or within their field of view. The caller adds the line of sight through blocks.
     */
    static boolean inView(double dx, double dy, double dz, double lookX, double lookY, double lookZ, double range) {
        double d2 = dx * dx + dy * dy + dz * dz;
        if (d2 > range * range) {
            return false;
        }
        if (d2 <= CLOSE * CLOSE) {
            return true;
        }
        double look = Math.sqrt(lookX * lookX + lookY * lookY + lookZ * lookZ);
        if (look < 1e-6) {
            return true;
        }
        double cos = (dx * lookX + dy * lookY + dz * lookZ) / (Math.sqrt(d2) * look);
        return cos >= COS_VIEW;
    }

    /** Where an animal is against its circle. */
    enum Leash {
        /** Inside the circle: vanilla's own wandering. */
        HOME,
        /** A little beyond: it is walked back. */
        STRAYED,
        /** Far off, or fallen or climbed away: put back where nobody sees it, or walked back while somebody does. */
        LOST
    }

    /** What a herd does this check. */
    enum Phase {
        /** Nobody near (or off, or refused): its animals go, it is filled fresh next time. */
        RELEASE,
        /** Somebody between taking hold and letting go, and it holds nothing yet: it waits. */
        WAIT,
        /** It keeps its count and its circle. */
        HOLD
    }

    /**
     * A herd takes hold when a player comes within {@code hold} of its home and lets go only beyond {@code hold}
     * plus {@code extra}, so a player at the edge does not make it come and go.
     */
    static Phase phase(boolean enabled, boolean refused, boolean held, double nearest, double hold, double extra) {
        if (!enabled || refused || nearest > hold + extra) {
            return Phase.RELEASE;
        }
        return held || nearest <= hold ? Phase.HOLD : Phase.WAIT;
    }

    static Leash leash(double dx, double dy, double dz, double radius) {
        double h2 = dx * dx + dz * dz;
        double lost = radius + LOST_EXTRA;
        if (Math.abs(dy) > LOST_DY || h2 > lost * lost) {
            return Leash.LOST;
        }
        return h2 > radius * radius ? Leash.STRAYED : Leash.HOME;
    }
}
