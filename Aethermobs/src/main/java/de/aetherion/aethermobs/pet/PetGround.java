package de.aetherion.aethermobs.pet;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Where a wild pet may appear (Robb 2026-12-17 on the new main island: "keinerlei pets, die nich hier hin gehören,
 * in der stadt ... bsp, spawnen höhlen pets, teils in oder an häusern. darf nich sein."). Asked for every spawn spot
 * the spawner has found, after its habitat said yes:
 * <ul>
 *   <li><b>Towns</b> (the painted {@code village} zones of {@code pet-habitats.yml}: Lullvane, Anker Harbour,
 *       Gullrest, Clucksworth's houses, Southridge's yard) have only the town's own pets, the village kind (cat,
 *       pigeon, iron golem); {@code pet-spawns.town-pets: none} in the config makes them pet-free.</li>
 *   <li><b>Nothing we built</b> over a pet: no pet inside a house, under a roof, a porch or a bridge.</li>
 *   <li><b>Not on what we built</b>: no pet on a roof, an upper floor or a bridge (hollow under its floor), and out
 *       of town none on paving, planks or a wall top.</li>
 *   <li><b>Cave pets in rock only</b>: a floor of rock or earth, a ceiling of rock, at least {@value #MIN_ROCK} blocks
 *       of it overhead before anything else, and nothing built within {@value #HOUSE_REACH} blocks: never in a
 *       cellar, a vault or a house.</li>
 * </ul>
 * The Mining Isle (its painted {@code eldervale} zone, cave pets in the mine works by design), dungeon worlds and a
 * real Nether keep their own rules.
 */
public final class PetGround {

    /** Blocks of rock a cave pet needs over its head before the sky or anything built. */
    static final int MIN_ROCK = 3;
    /** How far up a cave's ceiling is looked for. */
    static final int CEILING_REACH = 12;
    /** How far up something built counts as a roof over a pet. */
    static final int ROOF_REACH = 32;
    /** Nothing built this near a cave pet (sideways; one below its floor to two over its head). */
    static final int HOUSE_REACH = 3;
    /** A floor with a hollow this close under it is a roof, an upper floor or a bridge. */
    static final int HOLLOW_REACH = 3;

    private static final Set<Material> ROCK = EnumSet.noneOf(Material.class);

    static {
        for (String name : new String[] {"STONE", "DEEPSLATE", "GRANITE", "DIORITE", "ANDESITE", "TUFF", "CALCITE",
                "DRIPSTONE_BLOCK", "POINTED_DRIPSTONE", "GRAVEL", "DIRT", "COARSE_DIRT", "ROOTED_DIRT", "CLAY", "MUD",
                "SAND", "RED_SAND", "SANDSTONE", "RED_SANDSTONE", "MOSS_BLOCK", "GRASS_BLOCK", "PODZOL", "MYCELIUM",
                "DIRT_PATH", "SMOOTH_BASALT", "BASALT", "BLACKSTONE", "OBSIDIAN", "CRYING_OBSIDIAN", "MAGMA_BLOCK",
                "AMETHYST_BLOCK", "BUDDING_AMETHYST", "SCULK", "ICE", "PACKED_ICE", "BLUE_ICE", "SNOW_BLOCK",
                "POWDER_SNOW", "BEDROCK", "NETHERRACK", "SOUL_SAND", "SOUL_SOIL", "INFESTED_STONE",
                "INFESTED_DEEPSLATE"}) {
            Material material = Material.matchMaterial(name);
            if (material != null) {
                ROCK.add(material);
            }
        }
    }

    private PetGround() {
    }

    /** True when this pet may appear here (see the class). */
    static boolean allows(PetDefinition definition, PetSpawnType type, Location at, boolean townPets) {
        if (definition == null || at == null || at.getWorld() == null) {
            return false;
        }
        World world = at.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL || DungeonWorlds.isDungeon(world)
                || PetHabitatZones.habitatAt(at) == PetHabitat.ELDERVALE) {
            return true;
        }
        boolean villageKind = definition.getHabitat() == PetHabitat.VILLAGE;
        boolean town = PetHabitatZones.insideAny(at, PetHabitat.VILLAGE);
        if (!townAllows(definition, at, townPets)) {
            return false;
        }
        int x = at.getBlockX();
        int z = at.getBlockZ();
        Block floor = floorUnder(world, x, at.getBlockY(), z);
        int feetY = floor == null ? at.getBlockY() : floor.getY() + 1;
        if (builtAbove(world, x, feetY, z)) {
            return false;
        }
        if (type == PetSpawnType.SKY || type == PetSpawnType.AQUATIC) {
            return true;
        }
        if (floor == null) {
            return false;
        }
        if (type == PetSpawnType.CAVE) {
            return inRock(world, floor);
        }
        if (built(floor.getType()) && !(town && villageKind)) {
            return false;
        }
        return !hollowUnder(world, floor);
    }

    /** The cheap first question, before a spot is searched for: a town takes only its own pets. */
    static boolean townAllows(PetDefinition definition, Location at, boolean townPets) {
        return definition != null && (definition.getHabitat() == PetHabitat.VILLAGE && townPets
                || !PetHabitatZones.insideAny(at, PetHabitat.VILLAGE));
    }

    /** The first block a pet could stand on, at or under {@code y} (a few blocks down at most), or null. */
    private static Block floorUnder(World world, int x, int y, int z) {
        for (int dy = 0; dy <= 4; dy++) {
            Block block = world.getBlockAt(x, y - dy, z);
            if (!block.isPassable() && !block.isLiquid()) {
                return block;
            }
        }
        return null;
    }

    private static boolean builtAbove(World world, int x, int feetY, int z) {
        int top = Math.min(world.getMaxHeight() - 1, feetY + ROOF_REACH);
        int sky = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        for (int y = feetY + 1; y <= Math.min(top, sky); y++) {
            if (built(world.getBlockAt(x, y, z).getType())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hollowUnder(World world, Block floor) {
        for (int dy = 1; dy <= HOLLOW_REACH; dy++) {
            Block below = floor.getRelative(0, -dy, 0);
            if (below.isPassable() && !below.isLiquid()) {
                return true;
            }
        }
        return false;
    }

    /** Really underground: rock under it, rock over it, no house, cellar or vault round it. */
    private static boolean inRock(World world, Block floor) {
        if (!rock(floor.getType())) {
            return false;
        }
        int x = floor.getX();
        int z = floor.getZ();
        int feetY = floor.getY() + 1;
        Block ceiling = null;
        for (int y = feetY + 2; y <= Math.min(world.getMaxHeight() - 1, feetY + CEILING_REACH); y++) {
            Block block = world.getBlockAt(x, y, z);
            if (!block.isPassable()) {
                ceiling = block;
                break;
            }
        }
        if (ceiling == null || !rock(ceiling.getType())) {
            return false;
        }
        // rock overhead before the sky, and nothing built on the way (a cellar under a house, a vault)
        int found = 0;
        int surface = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        for (int y = ceiling.getY(); y <= surface && found < MIN_ROCK; y++) {
            Material type = world.getBlockAt(x, y, z).getType();
            if (built(type)) {
                return false;
            }
            if (rock(type)) {
                found++;
            }
        }
        if (found < MIN_ROCK) {
            return false;
        }
        for (int dx = -HOUSE_REACH; dx <= HOUSE_REACH; dx++) {
            for (int dz = -HOUSE_REACH; dz <= HOUSE_REACH; dz++) {
                for (int dy = -1; dy <= 3; dy++) {
                    if (built(world.getBlockAt(x + dx, feetY + dy, z + dz).getType())) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Rock and earth a cave is made of (ores too). */
    static boolean rock(Material type) {
        if (type == null) {
            return false;
        }
        if (ROCK.contains(type)) {
            return true;
        }
        String name = type.name();
        return name.endsWith("_ORE") || name.startsWith("RAW_") && name.endsWith("_BLOCK");
    }

    /**
     * Something people made: planks, stairs, slabs, bricks, glass, wool, cut and polished stone, cobblestone, doors,
     * fences, walls, panes, lamps, beds, chests, workstations, rails, signs and the like. Trees, mushrooms, crops and
     * rock are not.
     */
    static boolean built(Material type) {
        if (type == null || rock(type)) {
            return false;
        }
        String name = type.name().toUpperCase(Locale.ROOT);
        if (name.equals("AIR") || name.endsWith("_AIR") || name.equals("MOSS_CARPET") || name.contains("BEDROCK") || name.equals("BEE_NEST")
                || name.endsWith("_LOG") || name.endsWith("_WOOD") || name.endsWith("_STEM")
                || name.endsWith("_HYPHAE") || name.contains("LEAVES")) {
            return false;
        }
        for (String part : BUILT_PARTS) {
            if (name.contains(part)) {
                return true;
            }
        }
        return name.endsWith("_BED") || BUILT.contains(name);
    }

    private static final String[] BUILT_PARTS = {"PLANKS", "STAIRS", "SLAB", "BRICK", "GLASS", "WOOL", "CARPET",
            "CONCRETE", "TERRACOTTA", "POLISHED_", "CUT_", "CHISELED_", "SMOOTH_", "DOOR", "FENCE", "_WALL", "PANE",
            "IRON_BARS", "LANTERN", "TORCH", "CAMPFIRE", "CHEST", "BARREL", "BOOKSHELF", "SIGN", "BANNER", "LADDER",
            "SCAFFOLDING", "CHAIN", "COBBLESTONE", "COBBLED_", "PURPUR", "QUARTZ_BLOCK", "QUARTZ_PILLAR", "RAIL",
            "COPPER", "LAMP", "CANDLE", "POTTED_", "SHULKER_BOX", "GLAZED", "PRESSURE_PLATE", "BUTTON", "TILES"};

    private static final Set<String> BUILT = Set.of("HAY_BLOCK", "CRAFTING_TABLE", "FURNACE", "BLAST_FURNACE",
            "SMOKER", "ANVIL", "CHIPPED_ANVIL", "DAMAGED_ANVIL", "LECTERN", "LOOM", "STONECUTTER", "GRINDSTONE",
            "CARTOGRAPHY_TABLE", "FLETCHING_TABLE", "SMITHING_TABLE", "COMPOSTER", "CAULDRON", "WATER_CAULDRON",
            "LAVA_CAULDRON", "BELL", "FLOWER_POT", "DECORATED_POT", "BEEHIVE", "IRON_BLOCK", "GOLD_BLOCK",
            "DIAMOND_BLOCK", "EMERALD_BLOCK", "LAPIS_BLOCK", "REDSTONE_BLOCK", "NETHERITE_BLOCK", "COAL_BLOCK",
            "GLOWSTONE", "SEA_LANTERN", "SHROOMLIGHT", "OCHRE_FROGLIGHT", "VERDANT_FROGLIGHT", "PEARLESCENT_FROGLIGHT",
            "JUKEBOX", "NOTE_BLOCK", "ENCHANTING_TABLE", "BREWING_STAND", "LEVER", "TARGET", "PRISMARINE",
            "DARK_PRISMARINE", "SPONGE", "TNT", "DISPENSER", "DROPPER", "HOPPER", "OBSERVER", "PISTON",
            "STICKY_PISTON", "CRAFTER", "LODESTONE", "RESPAWN_ANCHOR", "BEACON", "CONDUIT", "END_ROD", "PACKED_MUD");
}
