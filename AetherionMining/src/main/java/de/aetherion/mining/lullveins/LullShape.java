package de.aetherion.mining.lullveins;

/**
 * The shape of Lullveins, as plain numbers: no Bukkit types, so the same code paints the live world
 * ({@link LullGenerator}) and the offline preview renders.
 *
 * <p>One hollow sphere ("die Kugel") in a void world. Its centre holds the Heart (display entities, not blocks, so
 * it can turn). Above and below the Heart lie the two districts, built from <b>one</b> layout and painted twice:
 * <ul>
 *   <li><b>Hölle</b> (Hell) fills the lower bowl: its surface sits {@link #DISTRICT_DROP} under the centre, with a
 *   crater under the Heart.</li>
 *   <li><b>Himmel</b> (Heaven) is the same layout lifted by {@link #SHIFT}: a floating slab whose centre is a hole,
 *   so from the Heart you look up through Heaven and from Heaven down onto the Heart.</li>
 * </ul>
 * Over Heaven an upside-down city hangs from the dome (backdrop only). Around the Heart floats the Kernring, the
 * hub: lift, forge and the Heart's console. Every cell of the layout is a {@link Code}; the district palette turns
 * it into a block ({@link #HEAVEN} / {@link #HELL}).
 *
 * <p>Thread-safe and allocation-light: chunk generation calls it from worker threads.
 */
public final class LullShape {

    // ── Frame ──────────────────────────────────────────────────────────────────────────────────────────────────

    /**
     * Bumped whenever the generated blocks change, so an existing world is generated anew (1 = 1.0, 2 = the Stollen,
     * 3 = ore gathered into bigger veins, 4 = the look: two hanging cities of houses, rune bands, the Kernring's ribs,
     * gateways and braced galleries, the wider lift shaft, 5 = Robb's second full run: the beams' ways are open, the
     * Stollen are bigger and their ways in stand between the pillars, and the lift is a paternoster with open rails,
     * a pit under Hell's stop and a winding house over Heaven's, 6 = timber posts run down to the ground and the
     * shafts lose their ladders, LullGlide carries players).
     */
    public static final int VERSION = 6;

    /** Centre of the sphere and of the Heart. */
    public static final int CX = 0;
    public static final int CY = 128;
    public static final int CZ = 0;
    /** Air inside, shell from here to {@link #R_OUT}. */
    public static final int R_IN = 112;
    public static final int R_OUT = 121;

    /** Hell's base surface, this far under the centre. */
    public static final int DISTRICT_DROP = 52;
    public static final int HELL_TOP = CY - DISTRICT_DROP;          // 76
    /** Heaven = Hell's layout lifted by this many blocks. */
    public static final int SHIFT = 2 * DISTRICT_DROP;               // 104
    public static final int HEAVEN_TOP = HELL_TOP + SHIFT;          // 180
    /** Heaven's slab is this thick under its base surface (three mine levels fit); under it the core space opens. */
    public static final int SLAB = 30;
    public static final int HEAVEN_BOTTOM = HEAVEN_TOP - SLAB;      // 150

    /** Radius of Heaven's hole and of Hell's crater. */
    public static final double HOLE_R = 24.0;

    /** The Kernring around the Heart: floor top at RING_Y, walk at RING_Y + 1. */
    public static final int RING_Y = 126;
    public static final double RING_IN = 13.0;
    public static final double RING_OUT = 19.5;

    /** The lift runs on chains at x = 0, z = LIFT_Z (north of the Heart). Stops at both districts and the ring. */
    public static final int LIFT_Z = -22;
    public static final int LIFT_HALF = 1;
    /**
     * The shaft is this wide to each side of x = 0 (package 2: two cages side by side, a chain between them and one
     * outside each), and so are the jetties and the bridge that lead to it.
     */
    public static final int LIFT_WIDE = 2;
    /** The rails between the stops and the open shaft: the last bridge row (Kernring) and the first jetty row. */
    public static final int GATE_Z_RING = LIFT_Z + LIFT_HALF + 1;          // -20
    public static final int GATE_Z_DISTRICT = LIFT_Z - LIFT_HALF - 1;      // -24

    /** Angles (degrees, 0 = +x/east, 90 = +z/south, 270 = -z/north) of the three resonance pillars per district. */
    public static final double[] PILLAR_ANGLES = {90.0, 210.0, 330.0};
    public static final double PILLAR_R = 31.0;
    public static final int PILLAR_HEIGHT = 11;

    /** The arrival plaza of each district, by the lift. */
    public static final double PLAZA_ANGLE = 270.0;
    public static final double PLAZA_HALF_DEG = 17.0;
    public static final double PLAZA_R_OUT = 40.0;

    // ── Codes ──────────────────────────────────────────────────────────────────────────────────────────────────

    /** What a cell is, before a district paints it. */
    public static final class Code {
        public static final short AIR = 0;
        public static final short SHELL = 1;
        public static final short SHELL_VEIN = 2;
        public static final short ROCK = 3;
        public static final short ROCK2 = 4;
        public static final short TOPSOIL = 5;
        public static final short SPIKE = 6;
        public static final short SPIKE_TIP = 7;
        public static final short ORE_COMMON = 8;
        public static final short ORE_MID = 9;
        public static final short ORE_RARE = 10;
        public static final short ORE_PRIZE = 11;
        public static final short GLOW = 12;
        public static final short LIGHT15 = 13;
        public static final short LIGHT11 = 14;
        public static final short PAVE = 15;
        public static final short PAVE_EDGE = 16;
        public static final short PILLAR = 17;
        public static final short PILLAR_CORE = 18;
        public static final short CURB = 19;
        public static final short RING_FLOOR = 20;
        public static final short RING_INLAY = 21;
        public static final short RING_UNDER = 22;
        public static final short CITY_WALL = 23;
        public static final short CITY_WINDOW = 24;
        public static final short ROOF_N = 25;
        public static final short ROOF_E = 26;
        public static final short ROOF_S = 27;
        public static final short ROOF_W = 28;
        public static final short CITY_TRIM = 29;
        public static final short CHAIN = 30;
        public static final short LANTERN = 31;
        public static final short DRIP = 32;
        public static final short DRIP_TIP = 33;
        public static final short POOL = 34;
        public static final short POOL_GLOW = 35;
        public static final short JETTY = 36;
        public static final short CLUSTER = 37;
        public static final short ACCENT = 38;
        public static final short CITY_GLOW = 39;
        public static final short RING_GLOW = 40;
        public static final short RING_PARAPET = 41;
        public static final short CRATER = 42;
        public static final short LIGHT13 = 43;
        // The Stollen (1.1).
        public static final short MINE_FLOOR = 44;
        public static final short MINE_POST = 45;
        public static final short MINE_BEAM_X = 46;
        public static final short MINE_BEAM_Z = 47;
        public static final short RAIL_NS = 48;
        public static final short RAIL_EW = 49;
        public static final short RAIL_NE = 50;
        public static final short RAIL_NW = 51;
        public static final short RAIL_SE = 52;
        public static final short RAIL_SW = 53;
        public static final short LADDER_S = 54;
        public static final short STAIR_N = 55;
        public static final short STAIR_E = 56;
        public static final short STAIR_S = 57;
        public static final short STAIR_W = 58;
        public static final short ZONE0 = 59;
        public static final short ZONE1 = 60;
        public static final short ZONE2 = 61;
        public static final short ZONE0_GLOW = 62;
        public static final short ZONE1_GLOW = 63;
        public static final short ZONE2_GLOW = 64;
        public static final short SHELF = 65;
        public static final short TABLE = 66;
        public static final short HAY = 67;
        public static final short FLETCH = 68;
        // The look (package 2). Each hanging city has its own block of house parts, in LullCity's part order.
        public static final short CITY_H = 69;
        public static final short CITY_U = CITY_H + LullCity.PARTS;          // 88
        /** The rune bands round the shell: their frame, their ground and the runes themselves. */
        public static final short BAND_FRAME = CITY_U + LullCity.PARTS;      // 107
        public static final short BAND_BACK = 108;
        public static final short RUNE = 109;
        /** Braces under the beams of the Stollen (stairs upside down, the full side towards the wall). */
        public static final short BRACE_N = 110;
        public static final short BRACE_E = 111;
        public static final short BRACE_S = 112;
        public static final short BRACE_W = 113;
        /** The Stollen's own lamp: dimmer in Heaven, bright in Hell (a light block; the lamp is a prop). */
        public static final short MINE_LAMP = 114;
        /** The lift's own timber and copper (the same in both districts): the winding house and the pit. */
        public static final short LIFT_WALL = 115;
        public static final short LIFT_POST = 116;
        public static final short LIFT_TRIM = 117;
        public static final short LIFT_EAVE = 118;
        public static final short LIFT_RIDGE = 119;
        public static final short LIFT_GRATE = 120;
        /** Where a cage goes out of sight: the dark inside the winding house and at the bottom of the pit. */
        public static final short LIFT_DARK = 121;
        public static final int COUNT = 122;

        private Code() {
        }
    }

    /** Heaven's palette (index = code). */
    public static final String[] HEAVEN = new String[Code.COUNT];
    /** Hell's palette (index = code). */
    public static final String[] HELL = new String[Code.COUNT];

    static {
        // Shared by both: air, light, the Kernring, the lift.
        for (String[] p : new String[][]{HEAVEN, HELL}) {
            p[Code.AIR] = "minecraft:air";
            p[Code.LIGHT15] = "minecraft:light[level=15]";
            p[Code.LIGHT13] = "minecraft:light[level=13]";
            p[Code.LIGHT11] = "minecraft:light[level=11]";
            p[Code.RING_FLOOR] = "minecraft:polished_tuff";
            p[Code.RING_INLAY] = "minecraft:chiseled_tuff_bricks";
            p[Code.RING_UNDER] = "minecraft:tuff_bricks";
            p[Code.RING_GLOW] = "minecraft:pearlescent_froglight";
            p[Code.RING_PARAPET] = "minecraft:tuff_bricks";
            p[Code.CHAIN] = "minecraft:chain[axis=y]";
            p[Code.LIFT_WALL] = "minecraft:dark_oak_planks";
            p[Code.LIFT_POST] = "minecraft:stripped_dark_oak_log[axis=y]";
            p[Code.LIFT_TRIM] = "minecraft:waxed_cut_copper";
            p[Code.LIFT_EAVE] = "minecraft:waxed_cut_copper_slab[type=bottom]";
            p[Code.LIFT_RIDGE] = "minecraft:waxed_copper_block";
            p[Code.LIFT_GRATE] = "minecraft:waxed_copper_grate";
            p[Code.LIFT_DARK] = "minecraft:black_concrete";
            // a light where a lantern hangs: the lamp itself is one of our props (LullLamps)
            p[Code.LANTERN] = "minecraft:light[level=15]";
            p[Code.JETTY] = "minecraft:polished_tuff";
            p[Code.RAIL_NS] = "minecraft:rail[shape=north_south]";
            p[Code.RAIL_EW] = "minecraft:rail[shape=east_west]";
            p[Code.RAIL_NE] = "minecraft:rail[shape=north_east]";
            p[Code.RAIL_NW] = "minecraft:rail[shape=north_west]";
            p[Code.RAIL_SE] = "minecraft:rail[shape=south_east]";
            p[Code.RAIL_SW] = "minecraft:rail[shape=south_west]";
            p[Code.LADDER_S] = "minecraft:ladder[facing=south]";
            p[Code.SHELF] = "minecraft:bookshelf";
            p[Code.HAY] = "minecraft:hay_block[axis=y]";
            p[Code.FLETCH] = "minecraft:fletching_table";
            // Hell's city hangs from Heaven's slab, across the line where the palettes change: the same in both.
            city(p, Code.CITY_U, "minecraft:smooth_basalt", "minecraft:polished_blackstone_bricks",
                    "minecraft:orange_stained_glass", "minecraft:shroomlight", "minecraft:stripped_crimson_stem",
                    "minecraft:crimson_planks", "minecraft:nether_brick_stairs", "minecraft:nether_bricks",
                    "minecraft:red_nether_brick_stairs", "minecraft:red_nether_bricks", "minecraft:chiseled_polished_blackstone");
        }
        city(HEAVEN, Code.CITY_H, "minecraft:smooth_quartz", "minecraft:polished_diorite",
                "minecraft:light_blue_stained_glass", "minecraft:sea_lantern", "minecraft:stripped_birch_log",
                "minecraft:birch_planks", "minecraft:waxed_oxidized_cut_copper_stairs", "minecraft:waxed_oxidized_cut_copper",
                "minecraft:purpur_stairs", "minecraft:purpur_block", "minecraft:quartz_bricks");
        city(HELL, Code.CITY_H, "minecraft:smooth_quartz", "minecraft:polished_diorite",
                "minecraft:light_blue_stained_glass", "minecraft:sea_lantern", "minecraft:stripped_birch_log",
                "minecraft:birch_planks", "minecraft:waxed_oxidized_cut_copper_stairs", "minecraft:waxed_oxidized_cut_copper",
                "minecraft:purpur_stairs", "minecraft:purpur_block", "minecraft:quartz_bricks");
        // The Stollen: birch timber under Heaven, crimson under Hell; each pillar's sector has its own rock.
        HEAVEN[Code.MINE_FLOOR] = "minecraft:birch_planks";
        HEAVEN[Code.MINE_POST] = "minecraft:stripped_birch_log[axis=y]";
        HEAVEN[Code.MINE_BEAM_X] = "minecraft:stripped_birch_log[axis=x]";
        HEAVEN[Code.MINE_BEAM_Z] = "minecraft:stripped_birch_log[axis=z]";
        HEAVEN[Code.STAIR_N] = "minecraft:birch_stairs[facing=north]";
        HEAVEN[Code.STAIR_E] = "minecraft:birch_stairs[facing=east]";
        HEAVEN[Code.STAIR_S] = "minecraft:birch_stairs[facing=south]";
        HEAVEN[Code.STAIR_W] = "minecraft:birch_stairs[facing=west]";
        HEAVEN[Code.TABLE] = "minecraft:birch_slab[type=top]";
        HEAVEN[Code.ZONE0] = "minecraft:amethyst_block";
        HEAVEN[Code.ZONE1] = "minecraft:packed_ice";
        HEAVEN[Code.ZONE2] = "minecraft:raw_gold_block";
        HEAVEN[Code.ZONE0_GLOW] = "minecraft:pearlescent_froglight";
        HEAVEN[Code.ZONE1_GLOW] = "minecraft:sea_lantern";
        HEAVEN[Code.ZONE2_GLOW] = "minecraft:ochre_froglight";
        HELL[Code.MINE_FLOOR] = "minecraft:crimson_planks";
        HELL[Code.MINE_POST] = "minecraft:stripped_crimson_stem[axis=y]";
        HELL[Code.MINE_BEAM_X] = "minecraft:stripped_crimson_stem[axis=x]";
        HELL[Code.MINE_BEAM_Z] = "minecraft:stripped_crimson_stem[axis=z]";
        HELL[Code.STAIR_N] = "minecraft:crimson_stairs[facing=north]";
        HELL[Code.STAIR_E] = "minecraft:crimson_stairs[facing=east]";
        HELL[Code.STAIR_S] = "minecraft:crimson_stairs[facing=south]";
        HELL[Code.STAIR_W] = "minecraft:crimson_stairs[facing=west]";
        HELL[Code.TABLE] = "minecraft:crimson_slab[type=top]";
        HELL[Code.ZONE0] = "minecraft:magma_block";
        HELL[Code.ZONE1] = "minecraft:warped_wart_block";
        HELL[Code.ZONE2] = "minecraft:gilded_blackstone";
        HELL[Code.ZONE0_GLOW] = "minecraft:shroomlight";
        HELL[Code.ZONE1_GLOW] = "minecraft:verdant_froglight";
        HELL[Code.ZONE2_GLOW] = "minecraft:ochre_froglight";
        String[] facing = {"north", "east", "south", "west"};
        for (int i = 0; i < 4; i++) {
            HEAVEN[Code.BRACE_N + i] = "minecraft:birch_stairs[facing=" + facing[i] + ",half=top]";
            HELL[Code.BRACE_N + i] = "minecraft:crimson_stairs[facing=" + facing[i] + ",half=top]";
        }
        HEAVEN[Code.MINE_LAMP] = "minecraft:light[level=11]";
        HELL[Code.MINE_LAMP] = "minecraft:light[level=15]";
        HEAVEN[Code.BAND_FRAME] = "minecraft:quartz_bricks";
        HEAVEN[Code.BAND_BACK] = "minecraft:amethyst_block";
        HEAVEN[Code.RUNE] = "minecraft:pearlescent_froglight";
        HELL[Code.BAND_FRAME] = "minecraft:chiseled_polished_blackstone";
        HELL[Code.BAND_BACK] = "minecraft:polished_blackstone";
        HELL[Code.RUNE] = "minecraft:shroomlight";
        HEAVEN[Code.SHELL] = "minecraft:calcite";
        HEAVEN[Code.SHELL_VEIN] = "minecraft:amethyst_block";
        HEAVEN[Code.ROCK] = "minecraft:calcite";
        HEAVEN[Code.ROCK2] = "minecraft:diorite";
        HEAVEN[Code.TOPSOIL] = "minecraft:snow_block";
        HEAVEN[Code.SPIKE] = "minecraft:amethyst_block";
        HEAVEN[Code.SPIKE_TIP] = "minecraft:pearlescent_froglight";
        HEAVEN[Code.ORE_COMMON] = "minecraft:lapis_ore";
        HEAVEN[Code.ORE_MID] = "minecraft:diamond_ore";
        HEAVEN[Code.ORE_RARE] = "minecraft:emerald_ore";
        HEAVEN[Code.ORE_PRIZE] = "minecraft:diamond_block";
        HEAVEN[Code.GLOW] = "minecraft:sea_lantern";
        HEAVEN[Code.PAVE] = "minecraft:polished_diorite";
        HEAVEN[Code.PAVE_EDGE] = "minecraft:quartz_bricks";
        HEAVEN[Code.PILLAR] = "minecraft:quartz_pillar[axis=y]";
        HEAVEN[Code.PILLAR_CORE] = "minecraft:chiseled_quartz_block";
        HEAVEN[Code.CURB] = "minecraft:quartz_bricks";
        HEAVEN[Code.CITY_WALL] = "minecraft:smooth_quartz";
        HEAVEN[Code.CITY_WINDOW] = "minecraft:light_blue_stained_glass";
        HEAVEN[Code.ROOF_N] = "minecraft:waxed_oxidized_cut_copper_stairs[facing=north,half=top]";
        HEAVEN[Code.ROOF_E] = "minecraft:waxed_oxidized_cut_copper_stairs[facing=east,half=top]";
        HEAVEN[Code.ROOF_S] = "minecraft:waxed_oxidized_cut_copper_stairs[facing=south,half=top]";
        HEAVEN[Code.ROOF_W] = "minecraft:waxed_oxidized_cut_copper_stairs[facing=west,half=top]";
        HEAVEN[Code.CITY_TRIM] = "minecraft:waxed_oxidized_cut_copper";
        HEAVEN[Code.CITY_GLOW] = "minecraft:sea_lantern";
        HEAVEN[Code.DRIP] = "minecraft:calcite";
        HEAVEN[Code.DRIP_TIP] = "minecraft:pearlescent_froglight";
        HEAVEN[Code.POOL] = "minecraft:water";
        HEAVEN[Code.POOL_GLOW] = "minecraft:sea_lantern";
        // A bud, not a cluster: clusters are on the shared mining allowlist (and the Vein Siphon takes them).
        HEAVEN[Code.CLUSTER] = "minecraft:large_amethyst_bud[facing=up]";
        HEAVEN[Code.ACCENT] = "minecraft:amethyst_block";
        HEAVEN[Code.CRATER] = "minecraft:calcite";

        HELL[Code.SHELL] = "minecraft:blackstone";
        HELL[Code.SHELL_VEIN] = "minecraft:shroomlight";
        HELL[Code.ROCK] = "minecraft:blackstone";
        HELL[Code.ROCK2] = "minecraft:basalt[axis=y]";
        HELL[Code.TOPSOIL] = "minecraft:crimson_nylium";
        HELL[Code.SPIKE] = "minecraft:basalt[axis=y]";
        HELL[Code.SPIKE_TIP] = "minecraft:shroomlight";
        HELL[Code.ORE_COMMON] = "minecraft:nether_gold_ore";
        HELL[Code.ORE_MID] = "minecraft:nether_quartz_ore";
        HELL[Code.ORE_RARE] = "minecraft:ancient_debris";
        HELL[Code.ORE_PRIZE] = "minecraft:netherite_block";
        HELL[Code.GLOW] = "minecraft:shroomlight";
        HELL[Code.PAVE] = "minecraft:polished_blackstone_bricks";
        HELL[Code.PAVE_EDGE] = "minecraft:chiseled_polished_blackstone";
        HELL[Code.PILLAR] = "minecraft:polished_basalt[axis=y]";
        HELL[Code.PILLAR_CORE] = "minecraft:gilded_blackstone";
        HELL[Code.CURB] = "minecraft:polished_blackstone";
        HELL[Code.CITY_WALL] = "minecraft:blackstone";
        HELL[Code.CITY_WINDOW] = "minecraft:orange_stained_glass";
        HELL[Code.ROOF_N] = "minecraft:blackstone_stairs[facing=north,half=top]";
        HELL[Code.ROOF_E] = "minecraft:blackstone_stairs[facing=east,half=top]";
        HELL[Code.ROOF_S] = "minecraft:blackstone_stairs[facing=south,half=top]";
        HELL[Code.ROOF_W] = "minecraft:blackstone_stairs[facing=west,half=top]";
        HELL[Code.CITY_TRIM] = "minecraft:polished_blackstone";
        HELL[Code.CITY_GLOW] = "minecraft:shroomlight";
        HELL[Code.DRIP] = "minecraft:blackstone";
        HELL[Code.DRIP_TIP] = "minecraft:shroomlight";
        HELL[Code.POOL] = "minecraft:orange_stained_glass";
        HELL[Code.POOL_GLOW] = "minecraft:shroomlight";
        HELL[Code.CLUSTER] = "minecraft:crimson_fungus";
        HELL[Code.ACCENT] = "minecraft:netherrack";
        HELL[Code.CRATER] = "minecraft:polished_blackstone_bricks";
    }

    /** Fills one city's block of codes: walls, stone, glass, light, timber, door, the two roofs, the second stone. */
    private static void city(String[] p, int base, String wall, String stone, String window, String glow, String log,
                             String door, String roofA, String ridgeA, String roofB, String ridgeB, String wall2) {
        p[base + LullCity.WALL] = wall;
        p[base + LullCity.STONE] = stone;
        p[base + LullCity.WINDOW] = window;
        p[base + LullCity.GLOW] = glow;
        p[base + LullCity.POST] = log + "[axis=y]";
        p[base + LullCity.BEAM_X] = log + "[axis=x]";
        p[base + LullCity.BEAM_Z] = log + "[axis=z]";
        p[base + LullCity.DOOR] = door;
        String[] facing = {"north", "east", "south", "west"};
        for (int i = 0; i < 4; i++) {
            p[base + LullCity.ROOF_A + i] = roofA + "[facing=" + facing[i] + ",half=top]";
            p[base + LullCity.ROOF_B + i] = roofB + "[facing=" + facing[i] + ",half=top]";
        }
        p[base + LullCity.ROOF_A + 4] = ridgeA;
        p[base + LullCity.ROOF_B + 4] = ridgeB;
        p[base + LullCity.WALL2] = wall2;
    }

    /** The palette for cells at world height {@code y}: Heaven above the centre, Hell below. */
    public static String[] paletteAt(int y) {
        return y >= CY ? HEAVEN : HELL;
    }

    /** Lowest and highest y that can hold anything. */
    public static int minY() {
        return CY - R_OUT;
    }

    public static int maxY() {
        return CY + R_OUT;
    }

    private LullShape() {
    }

    // ── Chunk painting ─────────────────────────────────────────────────────────────────────────────────────────

    /** Receives the cells of one chunk. {@code lx}/{@code lz} are 0..15. */
    public interface Sink {
        void set(int lx, int y, int lz, short code);
    }

    /** True when a chunk touches the sphere at all. */
    public static boolean chunkInside(int chunkX, int chunkZ) {
        int x0 = chunkX << 4;
        int z0 = chunkZ << 4;
        double nx = clamp(CX, x0, x0 + 15) - CX;
        double nz = clamp(CZ, z0, z0 + 15) - CZ;
        return nx * nx + nz * nz <= (double) R_OUT * R_OUT;
    }

    /**
     * Paints one chunk: terrain and structures first (with a one-block border, so ore can see its neighbours),
     * then ore on exposed rock, then light in the air.
     */
    public static void paintChunk(int chunkX, int chunkZ, Sink sink) {
        paint(chunkX, chunkZ, 0L, false, sink);
    }

    /**
     * The ore layer of one chunk as it lies on vein day {@code day} (the daily refill, 2026-12-09): every cell of
     * rock a player can reach (exposed rock, the only cells that ever carry ore), with what it is that day: one
     * of the ores, or the rock itself. Nothing else of the chunk is reported. Day 0 is the layer the generator
     * paints. The glowing stones in the rock are scenery and lie where day 0 put them on every day.
     */
    public static void paintVeins(int chunkX, int chunkZ, long day, Sink sink) {
        paint(chunkX, chunkZ, day, true, sink);
    }

    /** The rock a cell is made of before any ore (ROCK, ROCK2, TOPSOIL or a zone's rock); -1 where it is no rock. */
    public static short rockAt(int x, int y, int z) {
        Column c = column(x, z);
        if (c.outside || y < c.yLow || y > c.yHigh) {
            return -1;
        }
        short code = base(x, y, z, c);
        return rocky(code) ? code : -1;
    }

    private static boolean rocky(short code) {
        return code == Code.ROCK || code == Code.ROCK2 || code == Code.TOPSOIL
                || code == Code.ZONE0 || code == Code.ZONE1 || code == Code.ZONE2;
    }

    private static void paint(int chunkX, int chunkZ, long day, boolean veinsOnly, Sink sink) {
        if (!chunkInside(chunkX, chunkZ)) {
            return;
        }
        int x0 = chunkX << 4;
        int z0 = chunkZ << 4;
        int yMin = minY();
        int yMax = maxY();
        int h = yMax - yMin + 1;
        // 18 x 18 columns (one-block border).
        short[][] grid = new short[18 * 18][];
        Column[] cols = new Column[18 * 18];
        for (int dx = -1; dx <= 16; dx++) {
            for (int dz = -1; dz <= 16; dz++) {
                int idx = (dx + 1) * 18 + (dz + 1);
                Column c = column(x0 + dx, z0 + dz);
                cols[idx] = c;
                short[] cells = new short[h];
                if (c.outside) {
                    grid[idx] = cells;
                    continue;
                }
                for (int y = c.yLow; y <= c.yHigh; y++) {
                    cells[y - yMin] = base(x0 + dx, y, z0 + dz, c);
                }
                grid[idx] = cells;
            }
        }
        for (int dx = -1; dx <= 16; dx++) {
            for (int dz = -1; dz <= 16; dz++) {
                groundPosts(grid[(dx + 1) * 18 + (dz + 1)]);
            }
        }
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int idx = (dx + 1) * 18 + (dz + 1);
                Column c = cols[idx];
                if (c.outside) {
                    continue;
                }
                short[] cells = grid[idx];
                int wx = x0 + dx;
                int wz = z0 + dz;
                for (int y = c.yLow; y <= c.yHigh; y++) {
                    int i = y - yMin;
                    short code = cells[i];
                    if (code == Code.AIR) {
                        if (veinsOnly) {
                            continue;
                        }
                        short light = light(wx, y, wz, c, cells, yMin);
                        if (light != Code.AIR) {
                            sink.set(dx, y, dz, light);
                        }
                        continue;
                    }
                    boolean exposed = false;
                    if (rocky(code)) {
                        exposed = isAir(cells, i + 1) || isAir(cells, i - 1)
                                || isAir(grid[idx + 18], i) || isAir(grid[idx - 18], i)
                                || isAir(grid[idx + 1], i) || isAir(grid[idx - 1], i);
                        if (exposed) {
                            code = ore(wx, y, wz, c, code, day);
                        }
                    }
                    if (!veinsOnly || exposed) {
                        sink.set(dx, y, dz, code);
                    }
                }
            }
        }
    }

    /** A post never stops short of the ground by more than this; beyond it the gap is a hall or a void, not a floor. */
    private static final int POST_REACH = 6;

    /**
     * Timber stands on the ground (Robb 2026-12-09, photo of posts hanging over a gap in the Stollen: "das diese wood
     * stämme, clean wirklich durch gehen, bis sie auf boden stoßen"). Where a cave, a hall or another level ate the
     * rock under a post, the post runs on down to the next floor or the cap beam of the gallery below, as long as that
     * is close (POST_REACH); over rails, stairs or a deep hall it is left as it was.
     */
    static void groundPosts(short[] cells) {
        if (cells == null) {
            return;
        }
        for (int i = 1; i < cells.length; i++) {
            if (cells[i] != Code.MINE_POST || cells[i - 1] != Code.AIR) {
                continue;
            }
            int j = i - 1;
            while (j >= 0 && cells[j] == Code.AIR && i - j <= POST_REACH) {
                j--;
            }
            if (j < 0 || cells[j] == Code.AIR || !ground(cells[j])) {
                continue;
            }
            for (int k = j + 1; k < i; k++) {
                cells[k] = Code.MINE_POST;
            }
        }
    }

    private static boolean ground(short code) {
        return code == Code.ROCK || code == Code.ROCK2 || code == Code.TOPSOIL || code == Code.SHELL
                || code == Code.SHELL_VEIN || code == Code.ZONE0 || code == Code.ZONE1 || code == Code.ZONE2
                || code == Code.MINE_FLOOR || code == Code.PAVE || code == Code.CRATER || code == Code.MINE_POST
                // the cap beam of the gallery underneath: the post stands on it (Robb's photo was exactly this)
                || code == Code.MINE_BEAM_X || code == Code.MINE_BEAM_Z || code == Code.ACCENT;
    }

    private static boolean isAir(short[] cells, int i) {
        return i < 0 || i >= cells.length || cells[i] == Code.AIR || cells[i] == Code.POOL;
    }

    // ── Columns ────────────────────────────────────────────────────────────────────────────────────────────────

    /** Everything about one x/z column that does not depend on y. */
    static final class Column {
        boolean outside;
        int yLow;
        int yHigh;
        double r;
        double angle;
        /** District surface offset (relative to HELL_TOP / HEAVEN_TOP). */
        int surf;
        /** Ravine floor offset, or Integer.MIN_VALUE when not in a ravine. */
        int ravine = Integer.MIN_VALUE;
        boolean plaza;
        boolean pad;
        int pillar = -1;
        double pillarDist;
        /** Pool depth here (0 = none). */
        int pool;
        /** Spike: height and its radius at the base (0 = none). */
        int spikeH;
        double spikeDist;
        double spikeR;
        /** Heaven's underside stalactite: length (0 = none). */
        int dripL;
        double dripDist;
        double dripR;
        /** Crater floor offset under the Heart (Hell). */
        int crater;
        /** The hanging house over this column: Heaven's city (from the dome) and Hell's (from Heaven's slab). */
        LullCity.House house;
        LullCity.House under;
        /** Chain from the dome (or Heaven's underside) with a lantern at its end: length, 0 = none. */
        int domeChain;
        int underChain;
        boolean liftChain;
        boolean jetty;
        /** The Stollen in this column (null = none). */
        LullMines.Info mine;
        /**
         * World y from which this column's district cells are open: the way of a pillar's beam to the Heart
         * (Integer.MAX_VALUE = no beam passes here).
         */
        int notchHeaven = Integer.MAX_VALUE;
        int notchHell = Integer.MAX_VALUE;
    }

    static Column column(int x, int z) {
        Column c = new Column();
        double dx = x + 0.5 - CX;
        double dz = z + 0.5 - CZ;
        double r = Math.sqrt(dx * dx + dz * dz);
        c.r = r;
        if (r > R_OUT + 0.5) {
            c.outside = true;
            return c;
        }
        double half = Math.sqrt(Math.max(0.0, (double) R_OUT * R_OUT - r * r));
        c.yLow = (int) Math.floor(CY - half);
        c.yHigh = (int) Math.ceil(CY + half);
        double angle = Math.toDegrees(Math.atan2(dz, dx));
        if (angle < 0) {
            angle += 360.0;
        }
        c.angle = angle;
        c.mine = LullMines.column(x, z);
        boolean ramp = c.mine != null && c.mine.ramp;

        // Plaza by the lift.
        c.plaza = r >= HOLE_R - 0.5 && r <= PLAZA_R_OUT && angleDiff(angle, PLAZA_ANGLE) <= PLAZA_HALF_DEG;
        // Pillar pads.
        for (int p = 0; p < PILLAR_ANGLES.length; p++) {
            double a = Math.toRadians(PILLAR_ANGLES[p]);
            // the middle of the block its crystal stands over (shape 5: the pillar is built round its crystal)
            double px = Math.floor(Math.cos(a) * PILLAR_R) + 0.5;
            double pz = Math.floor(Math.sin(a) * PILLAR_R) + 0.5;
            double d = Math.hypot(dx - px, dz - pz);
            if (d <= 6.0) {
                c.pillar = p;
                c.pillarDist = d;
                c.pad = true;
            }
        }

        // Surface: gentle hills, a lip round the hole, the bowl rising into the shell.
        double s = 2.2 * Noise.n2(x / 37.0, z / 37.0, 11) + 1.2 * Noise.n2(x / 13.0, z / 13.0, 12);
        if (r > 78.0) {
            double t = (r - 78.0) / 21.0;
            s += t * t * 7.0;
        }
        if (r >= HOLE_R && r < HOLE_R + 5.0) {
            s = Math.max(s, 0.0) + 1.0;
        }
        if (c.plaza || c.pad) {
            double flat = c.pad ? Math.max(0.0, (c.pillarDist - 4.0) / 2.0) : 0.0;
            s = s * flat;
        }
        if (c.mine != null && c.mine.flat < 1.0) {
            s = s * c.mine.flat;
        }
        c.surf = (int) Math.round(s);

        // Ravines: five radial cuts through the outer district.
        if (!c.plaza && !c.pad && r >= 36.0 && r <= 94.0) {
            for (int k = 0; k < RAVINES.length; k++) {
                double wiggle = 9.0 * Noise.n1(r / 23.0, 40 + k);
                double ra = Math.toRadians(RAVINES[k] + wiggle * 18.0 / Math.max(20.0, r) * 6.0);
                // Distance of the point to the ravine's centre line (a ray from the centre).
                double ux = Math.cos(ra);
                double uz = Math.sin(ra);
                double along = dx * ux + dz * uz;
                if (along <= 0) {
                    continue;
                }
                double perp = Math.abs(-dx * uz + dz * ux);
                double width = 2.6 + 1.6 * Noise.n1(r / 11.0, 50 + k) + Math.min(1.5, (r - 36.0) / 30.0);
                double ends = Math.min(1.0, Math.min((r - 36.0) / 6.0, (94.0 - r) / 6.0));
                width *= Math.max(0.0, ends);
                if (perp < width) {
                    double depth = 8.0 + 2.0 * Noise.n1(r / 9.0, 60 + k);
                    // Terraced walls: shallower towards the rim of the cut.
                    double edge = perp / Math.max(0.5, width);
                    int floor = (int) Math.round(-depth * (1.0 - 0.55 * edge * edge));
                    c.ravine = c.ravine == Integer.MIN_VALUE ? floor : Math.min(c.ravine, floor);
                }
            }
        }

        // Pools (water in Heaven, molten glass in Hell): one per 22-block cell, not everywhere. None by a ramp.
        if (!c.plaza && !c.pad && !ramp && c.ravine == Integer.MIN_VALUE && r > HOLE_R + 7 && r < 84) {
            int cell = 22;
            int gx = Math.floorDiv(x, cell);
            int gz = Math.floorDiv(z, cell);
            for (int ox = -1; ox <= 1 && c.pool == 0; ox++) {
                for (int oz = -1; oz <= 1 && c.pool == 0; oz++) {
                    long hsh = Noise.hash(gx + ox, gz + oz, 71);
                    if ((hsh & 0xff) > 90) {
                        continue;
                    }
                    double px = (gx + ox) * cell + 4 + ((hsh >>> 8) & 0xff) / 255.0 * (cell - 8);
                    double pz = (gz + oz) * cell + 4 + ((hsh >>> 16) & 0xff) / 255.0 * (cell - 8);
                    if (LullMines.nearRamp(px, pz, 14.0)) {
                        continue;
                    }
                    double pr = 3.0 + ((hsh >>> 24) & 0xff) / 255.0 * 2.5;
                    double d = Math.hypot(x + 0.5 - px, (z + 0.5 - pz) * 1.25);
                    if (d < pr) {
                        c.pool = d < pr * 0.55 ? 2 : 1;
                        c.surf = 0;
                    } else if (d < pr + 2.5) {
                        // Rim: never lower than the water, so nothing spills.
                        c.surf = Math.max(c.surf, 0);
                    }
                }
            }
        }

        // Spikes on the surface (none by a ramp).
        if (!c.plaza && !c.pad && !ramp && c.pool == 0 && c.ravine == Integer.MIN_VALUE && r > HOLE_R + 5 && r < 92) {
            int cell = 11;
            int gx = Math.floorDiv(x, cell);
            int gz = Math.floorDiv(z, cell);
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    long hsh = Noise.hash(gx + ox, gz + oz, 81);
                    if ((hsh & 0xff) > 105) {
                        continue;
                    }
                    double px = (gx + ox) * cell + 2 + ((hsh >>> 8) & 0xff) / 255.0 * (cell - 4);
                    double pz = (gz + oz) * cell + 2 + ((hsh >>> 16) & 0xff) / 255.0 * (cell - 4);
                    if (LullMines.nearRamp(px, pz, 6.0)) {
                        continue;
                    }
                    double pr = 1.3 + ((hsh >>> 24) & 0xff) / 255.0 * 1.4;
                    int ph = 4 + (int) (((hsh >>> 32) & 0xff) / 255.0 * 8.0);
                    double d = Math.hypot(x + 0.5 - px, z + 0.5 - pz);
                    if (d < pr && (c.spikeH == 0 || d < c.spikeDist)) {
                        c.spikeH = ph;
                        c.spikeDist = d;
                        c.spikeR = pr;
                    }
                }
            }
        }

        // Hell's city hangs from the underside of Heaven's slab.
        c.under = LullCity.at(x, z, true);

        // Stalactites under Heaven's slab, all over the underside (none where a house hangs).
        if (r > HOLE_R + 1.5 && c.under == null) {
            int cell = 9;
            int gx = Math.floorDiv(x, cell);
            int gz = Math.floorDiv(z, cell);
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    long hsh = Noise.hash(gx + ox, gz + oz, 91);
                    if ((hsh & 0xff) > 150) {
                        continue;
                    }
                    double px = (gx + ox) * cell + 1.5 + ((hsh >>> 8) & 0xff) / 255.0 * (cell - 3);
                    double pz = (gz + oz) * cell + 1.5 + ((hsh >>> 16) & 0xff) / 255.0 * (cell - 3);
                    double pr = 1.2 + ((hsh >>> 24) & 0xff) / 255.0 * 1.9;
                    int pl = 3 + (int) (((hsh >>> 32) & 0xff) / 255.0 * 10.0);
                    double d = Math.hypot(x + 0.5 - px, z + 0.5 - pz);
                    if (d < pr && (c.dripL == 0 || d < c.dripDist)) {
                        c.dripL = pl;
                        c.dripDist = d;
                        c.dripR = pr;
                    }
                }
            }
            // A few chains with lanterns, hanging from the underside into the core space.
            long ch = Noise.hash(x, z, 97);
            if ((ch & 0x3ff) == 0 && r < 70) {
                c.underChain = 4 + (int) ((ch >>> 10) & 0xf);
            }
        }

        // Hell's crater under the Heart: a bowl, 7 deep in the middle, rising in steps to the rim.
        if (r < HOLE_R) {
            double t = Math.max(0.0, (r - 9.0) / (HOLE_R - 9.0));
            c.crater = (int) Math.round(-7.0 * (1.0 - t));
        }

        // The lift: two chains beside the cage path; a jetty from the rim to the cage at each district.
        c.liftChain = (Math.abs(x) == LIFT_WIDE + 1 || x == 0) && z == LIFT_Z;
        // The cage runs at z LIFT_Z-1..LIFT_Z+1; the jetty ends right beside it on the rim side.
        c.jetty = Math.abs(x) <= LIFT_WIDE && z <= LIFT_Z - LIFT_HALF - 1 && z >= -(int) HOLE_R - 3;

        // The beams' ways: from each pillar's crystal to the Heart nothing of the district stands in the light.
        if (r < PILLAR_R + 4.0) {
            c.notchHeaven = notch(x, z, true);
            c.notchHell = notch(x, z, false);
        }

        // The upside-down city over Heaven.
        c.house = LullCity.at(x, z, false);
        long dc = Noise.hash(x, z, 131);
        if (c.house == null && (dc & 0x3ff) == 0 && r < 80) {
            c.domeChain = 6 + (int) ((dc >>> 9) & 0x1f);
        }
        return c;
    }

    /** A beam's clear way: cells whose middle is nearer than this to its axis are open, and all above them. */
    private static final double BEAM_CLEAR = 1.15;

    /**
     * The lowest world y in this column that lies in a beam's way (a pillar's crystal to the Heart), or
     * Integer.MAX_VALUE. Until shape 5 Heaven's beams ran down through their own pillar's crown and through the lip
     * of the hole; now the crown carries a notch towards the Heart and the lip a groove under each beam. Hell's
     * beams rise through open air, so nothing changes there.
     */
    private static int notch(int x, int z, boolean heaven) {
        int low = Integer.MAX_VALUE;
        double hx = CX + 0.5;
        double hy = CY + 0.5;
        double hz = CZ + 0.5;
        for (int p = 0; p < PILLAR_ANGLES.length; p++) {
            double[] from = pillarTop(p, heaven);
            double ux = hx - from[0];
            double uy = hy - from[1];
            double uz = hz - from[2];
            double len = Math.sqrt(ux * ux + uy * uy + uz * uz);
            ux /= len;
            uy /= len;
            uz /= len;
            // Horizontal distance of the column to the beam's track first: most columns are nowhere near.
            double hl = Math.hypot(ux, uz);
            double tx = ux / hl;
            double tz = uz / hl;
            double px = x + 0.5 - from[0];
            double pz = z + 0.5 - from[2];
            double alongGround = px * tx + pz * tz;
            double off = Math.abs(-px * tz + pz * tx);
            if (off > BEAM_CLEAR || alongGround < -BEAM_CLEAR || alongGround > hl * len + BEAM_CLEAR) {
                continue;
            }
            int top = (heaven ? HEAVEN_TOP : HELL_TOP) + PILLAR_HEIGHT + 4;
            int bottom = (heaven ? HEAVEN_TOP : HELL_TOP) - 4;
            for (int y = bottom; y <= top && y < low; y++) {
                double py = y + 0.5 - from[1];
                // Nearest point of the axis, never nearer to the crystal than 0.6 (the crystal's own seat stays).
                double t = Math.max(0.6, Math.min(len, px * ux + py * uy + pz * uz));
                double dx = px - ux * t;
                double dy = py - uy * t;
                double dz = pz - uz * t;
                if (dx * dx + dy * dy + dz * dz < BEAM_CLEAR * BEAM_CLEAR) {
                    low = y;
                }
            }
        }
        return low;
    }

    /** Centre-line angles of the five ravines (clear of the plaza and the pillars). */
    private static final double[] RAVINES = {20.0, 60.0, 130.0, 175.0, 245.0};

    // ── Cells ──────────────────────────────────────────────────────────────────────────────────────────────────

    /** Terrain and structures (no ore, no light). */
    static short base(int x, int y, int z, Column c) {
        double dx = x + 0.5 - CX;
        double dy = y + 0.5 - CY;
        double dz = z + 0.5 - CZ;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d >= R_OUT) {
            return Code.AIR;
        }
        if (d >= R_IN) {
            return shell(x, y, z, d);
        }

        // Kernring and lift (core space, shared palette).
        short ring = ring(x, y, z, c);
        if (ring != Code.AIR) {
            return ring;
        }

        if (y >= HEAVEN_BOTTOM - 34 && y < HEAVEN_TOP + 40) {
            short heaven = district(x, y - HEAVEN_TOP, z, c, true);
            if (heaven != Code.AIR) {
                return heaven;
            }
        }
        if (y < HELL_TOP + 30) {
            short hell = district(x, y - HELL_TOP, z, c, false);
            if (hell != Code.AIR) {
                return hell;
            }
        }
        if (y > HEAVEN_TOP) {
            short city = city(x, y, z, c, d);
            if (city != Code.AIR) {
                return city;
            }
        }
        // The chains: the outer two from the pit's collar to the winding house's rim, the middle one from the pit's
        // bottom into the house.
        if (c.liftChain && y > (x == 0 ? HELL_TOP - PIT_DEEP : HELL_TOP)
                && y < HEAVEN_TOP + (x == 0 ? HOUSE_UP + 1 : HOUSE_UP)) {
            return Code.CHAIN;
        }
        return Code.AIR;
    }

    /** The winding house's rim is this far over Heaven's surface (the cage at the stop, its yoke and a hand of air). */
    static final int HOUSE_UP = 5;
    /** Rows of dark inside the house (a cage and its yoke are 3.3 high). */
    static final int HOUSE_HIGH = 4;
    /** The pit under Hell's stop: this many open rows under the stop's floor, then the dark. */
    static final int PIT_DEEP = 3;

    /**
     * The lift's two ends (shape 5; Robb: "wirklich bis nach ganz unten machen. die schwebt minimal unten" and
     * "bevor er oben oder unten durch die decke geht"). In Hell the frame stands on a collar of the jetty's stone
     * round an open pit, on a plinth down to the crater; the cages sink into the pit and into the dark at its
     * bottom. Over Heaven's stop the frame carries a winding house: an open rim, then a closed box of timber with
     * the dark inside, a stepped copper roof. Returns -1 where the lift builds nothing.
     */
    private static short liftEnd(int x, int ly, int z, Column c, boolean heaven) {
        if (Math.abs(x) > LIFT_WIDE + 3 || z < LIFT_Z - 3 || z > LIFT_Z + 3) {
            return -1;
        }
        int ax = Math.abs(x);
        int dz = Math.abs(z - LIFT_Z);
        boolean inside = ax <= LIFT_WIDE && dz <= LIFT_HALF;
        boolean wall = !inside && ax <= LIFT_WIDE + 1 && dz <= LIFT_HALF + 1;
        if (heaven) {
            int up = ly - HOUSE_UP;
            if (up < 0) {
                return -1;
            }
            if (up == 0) {
                // the rim: a copper frame, open where the cages go in (the chain in the middle goes on up)
                return wall ? Code.LIFT_TRIM : -1;
            }
            if (up <= HOUSE_HIGH) {
                if (inside) {
                    return Code.LIFT_DARK;
                }
                if (!wall) {
                    return -1;
                }
                if (ax == LIFT_WIDE + 1 && dz == LIFT_HALF + 1) {
                    return Code.LIFT_POST;
                }
                // a grate in the middle of each long side, two rows high: the winding gear breathes
                boolean mid = up >= 2 && up <= 3 && dz == LIFT_HALF + 1 && ax <= 1;
                return mid ? Code.LIFT_GRATE : Code.LIFT_WALL;
            }
            // the roof: eaves one past the walls, a step of copper, the ridge
            if (up == HOUSE_HIGH + 1) {
                return inside || wall ? Code.LIFT_TRIM : ax <= LIFT_WIDE + 2 && dz <= LIFT_HALF + 2 ? Code.LIFT_EAVE : -1;
            }
            if (up == HOUSE_HIGH + 2) {
                return inside ? Code.LIFT_TRIM : wall ? Code.LIFT_EAVE : -1;
            }
            if (up == HOUSE_HIGH + 3) {
                return ax <= LIFT_WIDE - 1 && dz == 0 ? Code.LIFT_RIDGE : -1;
            }
            return -1;
        }
        if (ly > 0) {
            return -1;
        }
        // Hell: the collar is as wide as the frame (its posts stand a block outside the chains).
        boolean collar = !inside && ax <= LIFT_WIDE + 2 && dz <= LIFT_HALF + 1;
        if (inside) {
            return ly >= -PIT_DEEP + 1 ? Code.AIR : ly == -PIT_DEEP ? Code.LIFT_DARK : -1;
        }
        if (!collar) {
            return -1;
        }
        if (ly == 0) {
            return Code.JETTY;
        }
        // The pit's lining and the plinth under the collar: down to the crater's floor, no further.
        return ly >= -PIT_DEEP || ly > c.crater ? Code.RING_UNDER : -1;
    }

    /**
     * The rune bands (package 2; Robb: the glowing sides of the sphere become rune bands): three belts round the
     * inside of the shell, each a framed strip with a row of runes in light. One on Hell's wall, one on Heaven's dome,
     * and the widest at the equator, where the upper half of every rune is Heaven's and the lower half Hell's.
     */
    private static final int[] BAND_Y = {CY - 28, CY, CY + 69};
    /** Rows from a band's middle to its frame. */
    private static final int BAND_HALF = 5;
    /** One rune every this many blocks along the belt (five for the rune, three between). */
    private static final int RUNE_PITCH = 8;
    /** Fourteen runes, seven rows of five bits each (top row first, the high bit on the left). */
    private static final int[][] RUNES = runes(
            "#..#.|#.#..|##..#|#..#.|#.#..|##...|#....",
            "#....|##...|#.#..|#..#.|#...#|#...#|#...#",
            ".#...|.#...|.##..|.#.#.|.##..|.#...|.#...",
            "###..|#..#.|#..#.|###..|#.#..|#..#.|#...#",
            "...#.|..#..|.#...|#....|.#...|..#..|...#.",
            "#...#|#...#|.#.#.|..#..|.#.#.|#...#|#...#",
            "#...#|#...#|##..#|#.#.#|#..##|#...#|#...#",
            "..#..|.###.|#.#.#|..#..|..#..|..#..|..#..",
            "..#..|.#.#.|#...#|.#.#.|..#..|.#.#.|#...#",
            "#...#|##.##|#.#.#|#...#|#...#|#...#|#...#",
            "...#.|..#..|.#...|..#..|...#.|..#..|.#...",
            ".....|..#..|.#.#.|#...#|.#.#.|..#..|.....",
            "#.#.#|#.#.#|.###.|..#..|..#..|..#..|..#..",
            "##...|#.#..|#..#.|###..|#..#.|#.#..|##...");

    private static int[][] runes(String... drawn) {
        int[][] out = new int[drawn.length][7];
        for (int i = 0; i < drawn.length; i++) {
            String[] rows = drawn[i].split("\\|");
            for (int r = 0; r < 7; r++) {
                int bits = 0;
                for (int c = 0; c < 5; c++) {
                    bits = bits << 1 | (rows[r].charAt(c) == '#' ? 1 : 0);
                }
                out[i][r] = bits;
            }
        }
        return out;
    }

    private static short shell(int x, int y, int z, double d) {
        // The rune bands, on the inner face of the shell.
        if (d < R_IN + 2.0) {
            for (int band = 0; band < BAND_Y.length; band++) {
                int o = y - BAND_Y[band];
                if (Math.abs(o) > BAND_HALF) {
                    continue;
                }
                if (Math.abs(o) == BAND_HALF) {
                    return Code.BAND_FRAME;
                }
                if (Math.abs(o) > 3) {
                    return Code.BAND_BACK;
                }
                // A whole number of runes round the belt, so there is no seam.
                int up = BAND_Y[band] - CY;
                double belt = 2.0 * Math.PI * Math.sqrt((double) R_IN * R_IN - (double) up * up);
                int count = Math.max(1, (int) (belt / RUNE_PITCH));
                double angle = Math.atan2(z + 0.5 - CZ, x + 0.5 - CX);
                if (angle < 0) {
                    angle += 2.0 * Math.PI;
                }
                double along = angle / (2.0 * Math.PI) * count * RUNE_PITCH;
                int col = (int) Math.floor(along);
                int rune = Math.floorMod(col / RUNE_PITCH, count);
                int cx = col % RUNE_PITCH;
                if (cx < 5) {
                    int[] rows = RUNES[(int) (Noise.hash(rune, band, 181) % RUNES.length)];
                    if ((rows[3 - o] >> (4 - cx) & 1) != 0) {
                        return Code.RUNE;
                    }
                }
                return Code.BAND_BACK;
            }
        }
        // Glowing veins in the shell: thin bands where a 3D noise crosses zero.
        double v = Noise.n3(x / 17.0, y / 17.0, z / 17.0, 21);
        if (Math.abs(v) < 0.045 && d < R_IN + 2.0) {
            return Code.SHELL_VEIN;
        }
        return Code.SHELL;
    }

    /** One district's cell. {@code ly} is y relative to the district's base surface. */
    private static short district(int x, int ly, int z, Column c, boolean heaven) {
        double r = c.r;
        short lift = liftEnd(x, ly, z, c, heaven);
        if (lift >= 0) {
            return lift;
        }
        // Heaven's underside: everything under the slab is open, but stalactites and chains hang into it.
        if (heaven && ly < -SLAB) {
            int below = -SLAB - ly; // 1 = first air row under the slab
            if (c.under != null) {
                return LullCity.cell(c.under, x, ly + HEAVEN_TOP, z, Code.CITY_U);
            }
            if (r >= HOLE_R + 1.5 && c.dripL > 0) {
                double reach = c.dripL * (1.0 - c.dripDist / c.dripR);
                if (below <= reach) {
                    return below >= reach - 1.0 ? Code.DRIP_TIP : Code.DRIP;
                }
            }
            if (c.underChain > 0 && r >= HOLE_R + 1.5) {
                if (below < c.underChain) {
                    return Code.CHAIN;
                }
                if (below == c.underChain) {
                    return Code.LANTERN;
                }
            }
            return Code.AIR;
        }
        // Heaven's hole: open all the way through.
        if (heaven && r < HOLE_R) {
            if (c.jetty && ly == 0 && r >= HOLE_R - 4.5) {
                return Code.JETTY;
            }
            if (c.jetty && ly == 1 && z == GATE_Z_DISTRICT && x == 0) {
                // One post between the two lanes of the lift; the rail is open in front of each (shape 5).
                return Code.RING_PARAPET;
            }
            return Code.AIR;
        }
        // Hell's crater floor under the Heart.
        if (!heaven && r < HOLE_R) {
            int floor = c.crater;
            if (c.jetty && ly == 0 && r >= HOLE_R - 4.5) {
                return Code.JETTY;
            }
            if (c.jetty && ly == 1 && z == GATE_Z_DISTRICT && x == 0) {
                // One post between the two lanes of the lift; the rail is open in front of each (shape 5).
                return Code.RING_PARAPET;
            }
            if (ly <= floor) {
                if (ly == floor) {
                    // Rings of glow in the crater floor.
                    if (Math.abs(r - 6.0) < 0.6 || Math.abs(r - 14.0) < 0.5) {
                        return Code.POOL_GLOW;
                    }
                    return Code.CRATER;
                }
                return ly < floor - 2 ? Code.ROCK : Code.CRATER;
            }
            return Code.AIR;
        }

        // A beam's way stays open: the notch in its pillar's crown, the groove through the lip of the hole.
        if (ly + (heaven ? HEAVEN_TOP : HELL_TOP) >= (heaven ? c.notchHeaven : c.notchHell)) {
            return Code.AIR;
        }

        int surf = c.surf;
        // Pillars on their pads.
        if (c.pillar >= 0 && c.pillarDist < 3.7 && ly > surf && ly <= surf + PILLAR_HEIGHT + 3) {
            short pillar = pillar(ly - surf, c.pillarDist);
            if (pillar != Code.AIR) {
                return pillar;
            }
        }

        // Spikes rise from the surface.
        if (c.spikeH > 0 && ly > surf) {
            double reach = c.spikeH * (1.0 - c.spikeDist / c.spikeR);
            int up = ly - surf;
            if (up <= reach) {
                return up >= reach - 1.0 && c.spikeDist < 0.8 ? Code.SPIKE_TIP : Code.SPIKE;
            }
        }

        if (ly > surf) {
            // A ramp's curb and the top of its portal stand on the ground.
            if (c.mine != null) {
                short m = LullMines.above(ly, c.mine, surf);
                if (m >= 0) {
                    return m;
                }
            }
            // Amethyst clusters / fungi on open ground, sparse.
            if (ly == surf + 1 && !c.plaza && !c.pad && c.pool == 0 && c.ravine == Integer.MIN_VALUE
                    && (c.mine == null || !c.mine.ramp)) {
                long hsh = Noise.hash(x, z, 151);
                if ((hsh & 0x7f) == 0) {
                    return Code.CLUSTER;
                }
            }
            return Code.AIR;
        }

        // Below the surface.
        if (c.ravine != Integer.MIN_VALUE && ly > c.ravine) {
            // Where a gallery runs through a ravine, its planks and rails carry on as a boardwalk.
            if (c.mine != null) {
                short m = LullMines.inRavine(ly, c.mine);
                if (m >= 0) {
                    return m;
                }
            }
            return Code.AIR;
        }
        if (c.pool > 0) {
            // Water (Heaven) / molten glass (Hell) from one under the rim down to the pool's depth.
            if (ly == 0) {
                return Code.AIR;
            }
            if (ly >= -c.pool) {
                return Code.POOL;
            }
            if (ly == -c.pool - 1) {
                return (Noise.hash(x, z, 161) & 3) == 0 ? Code.POOL_GLOW : Code.TOPSOIL;
            }
        }

        // The Stollen: galleries, halls, rooms, shafts and ramps.
        if (c.mine != null) {
            short m = LullMines.cell(ly, c.mine, c.r);
            if (m >= 0) {
                return m;
            }
        }
        // Caves inside the slab (and in the same band of Hell), never right under a pool.
        if (c.pool == 0 && ly <= -4 && ly >= -SLAB + 3) {
            if (cave(x, ly, z)) {
                return Code.AIR;
            }
        }
        // Heaven's slab stops at its underside; Hell continues down to the shell.
        if (c.plaza) {
            if (ly == surf) {
                double edge = HOLE_R + 1.0;
                return c.r < edge || angleDiff(c.angle, PLAZA_ANGLE) > PLAZA_HALF_DEG - 1.2 || c.r > PLAZA_R_OUT - 1.2
                        ? Code.PAVE_EDGE : Code.PAVE;
            }
        }
        if (c.pad && ly == surf) {
            return c.pillarDist < 4.5 ? Code.PAVE : Code.PAVE_EDGE;
        }
        if (ly == surf && c.ravine == Integer.MIN_VALUE) {
            return Code.TOPSOIL;
        }
        // Each pillar's sector has its own rock underground, thickest round its hall.
        short zone = LullMines.zoneRock(x, ly, z, c.angle);
        if (zone >= 0) {
            return zone;
        }
        double strata = Noise.n3(x / 9.0, (ly + (heaven ? 0 : 7)) / 3.5, z / 9.0, 31);
        if (strata > 0.52) {
            return Code.ACCENT;
        }
        return strata > 0.12 ? Code.ROCK2 : Code.ROCK;
    }

    /** Tunnels where two noise surfaces cross, plus a few chambers. */
    private static boolean cave(int x, int ly, int z) {
        double a = Noise.n3(x / 21.0, ly / 7.0, z / 21.0, 41);
        double b = Noise.n3(x / 21.0, ly / 7.0, z / 21.0, 42);
        if (Math.abs(a) < 0.075 && Math.abs(b) < 0.11) {
            return true;
        }
        // Chambers: warped and in two octaves, so they come out round instead of following the noise lattice.
        double wx = x + 9.0 * Noise.n3(x / 17.0, ly / 9.0, z / 17.0, 45);
        double wz = z + 9.0 * Noise.n3(x / 17.0, ly / 9.0, z / 17.0, 46);
        double chamber = 0.72 * Noise.n3(wx / 26.0, ly / 8.0, wz / 26.0, 43) + 0.28 * Noise.n3(wx / 9.0, ly / 4.0, wz / 9.0, 44);
        return chamber > 0.44;
    }

    /** The ribs of the Kernring stand every 30 degrees, between the balconies; the two beside the lift are left out. */
    private static final double RIB_STEP = 30.0;
    private static final double RIB_FIRST = 15.0;

    /** True when this column lies on one of the Kernring's ribs (a line one block wide from rim to rim). */
    private static boolean rib(Column c) {
        double off = ((c.angle - RIB_FIRST) % RIB_STEP + RIB_STEP) % RIB_STEP;
        off = Math.min(off, RIB_STEP - off);
        if (Math.toRadians(off) * c.r >= 0.5) {
            return false;
        }
        return angleDiff(c.angle, 270.0) > 20.0;
    }

    /** Kernring, its balconies, its ribs (arches over the walk, fins under it), and the bridge to the lift. */
    private static short ring(int x, int y, int z, Column c) {
        if (y < RING_Y - 9 || y > RING_Y + 5) {
            return Code.AIR;
        }
        double r = c.r;
        boolean balcony = balcony(c);
        double out = balcony ? RING_OUT + 7.0 : RING_OUT;
        boolean bridge = Math.abs(x) <= LIFT_WIDE && z >= LIFT_Z + LIFT_HALF + 1 && z < 0 && r >= RING_OUT - 1.0;
        boolean onRing = r >= RING_IN && r <= out;
        double mid = (RING_IN + out) / 2.0;
        double half = (out - RING_IN) / 2.0;
        double t = Math.abs(r - mid) / half;
        boolean rib = onRing && !balcony && !bridge && rib(c);
        if (y > RING_Y + 1) {
            // An arch over the walk: a post on each parapet with a light on top, haunches, a lintel, a lantern.
            if (!rib) {
                return Code.AIR;
            }
            boolean post = r < RING_IN + 0.9 || r > out - 0.9;
            if (post) {
                return y == RING_Y + 5 ? Code.RING_GLOW : Code.RING_PARAPET;
            }
            if (y == RING_Y + 5) {
                return Code.RING_UNDER;
            }
            if (y == RING_Y + 4) {
                if (r < RING_IN + 1.9 || r > out - 1.9) {
                    return Code.RING_UNDER;
                }
                return t < 0.16 ? Code.LANTERN : Code.AIR;
            }
            return Code.AIR;
        }
        if (y < RING_Y - 3) {
            // A fin under the walk: deepest under the middle, a light at its tip.
            if (!rib) {
                return Code.AIR;
            }
            int depth = (int) Math.round(5.0 * (1.0 - t * t));
            int below = RING_Y - 3 - y;
            if (below > depth) {
                return Code.AIR;
            }
            return below == depth && t < 0.3 ? Code.RING_GLOW : Code.RING_UNDER;
        }
        // Side rails along the short bridge to the lift (on a floor block where the ring has none).
        boolean bridgeSide = Math.abs(x) == LIFT_WIDE + 1 && z >= GATE_Z_RING && z <= GATE_Z_RING + 1;
        if (bridgeSide && y == RING_Y + 1) {
            return Code.RING_PARAPET;
        }
        if (bridgeSide && y == RING_Y && !onRing) {
            return Code.JETTY;
        }
        if (!onRing && !bridge) {
            return Code.AIR;
        }
        if (y == RING_Y) {
            if (bridge) {
                return Code.JETTY;
            }
            if (Math.abs(r - (RING_IN + 0.6)) < 0.55 || Math.abs(r - (out - 0.6)) < 0.55) {
                return Code.RING_INLAY;
            }
            // Glow seams every 30 degrees.
            if (Math.abs(((c.angle + 15.0) % 30.0) - 15.0) < Math.toDegrees(0.5 / Math.max(10.0, r)) && !balcony) {
                return Code.RING_GLOW;
            }
            return Code.RING_FLOOR;
        }
        if (y == RING_Y + 1) {
            // Parapet on both edges; open at the lift bridge.
            boolean inner = r < RING_IN + 0.9;
            boolean outer = r > out - 0.9;
            if (bridge && z == GATE_Z_RING && x == 0) {
                // One post between the two lanes of the lift; the rail is open in front of each (shape 5: the
                // cages run round and are stepped onto, LullLift).
                return Code.RING_PARAPET;
            }
            if (bridge || (Math.abs(x) <= LIFT_WIDE + 1 && z < 0 && outer && !balcony)) {
                return Code.AIR;
            }
            if (inner) {
                return Code.RING_PARAPET;
            }
            if (balcony && r > RING_OUT && balconySide(c)) {
                return Code.RING_PARAPET;
            }
            return outer ? Code.RING_PARAPET : Code.AIR;
        }
        if (bridge) {
            return y == RING_Y - 1 ? Code.RING_UNDER : Code.AIR;
        }
        // Underside: thick near the middle of the ring, a keel hanging lower.
        int depth = (int) Math.round(3.0 * (1.0 - t * t));
        if (y >= RING_Y - depth || rib) {
            return y == RING_Y - 3 && t < 0.16 && !rib ? Code.RING_GLOW : Code.RING_UNDER;
        }
        return Code.AIR;
    }

    /** Balconies widen the ring at the forge (south), the Heart's console (east) and the shard vault (west). */
    static boolean balcony(Column c) {
        return angleDiff(c.angle, 90.0) < 11.0 || angleDiff(c.angle, 0.0) < 11.0 || angleDiff(c.angle, 180.0) < 11.0;
    }

    /** The side edges of a balcony (where it meets open air beside the ring). */
    private static boolean balconySide(Column c) {
        double edge = Math.toDegrees(0.9 / Math.max(10.0, c.r));
        for (double centre : new double[]{90.0, 0.0, 180.0}) {
            double d = angleDiff(c.angle, centre);
            if (d < 11.0 && d > 11.0 - edge) {
                return true;
            }
        }
        return false;
    }

    /** The hanging city, its chains, and the great inverted spire over the hole. */
    private static short city(int x, int y, int z, Column c, double d) {
        // Dome height above this column (inner surface of the shell).
        double dome = CY + Math.sqrt(Math.max(0.0, (double) R_IN * R_IN - c.r * c.r));
        // The spire: hangs from the top of the dome, pointing down at the Heart.
        double spireTop = dome + 2;
        int spireTip = HEAVEN_TOP + 22;
        if (y >= spireTip && c.r < 11.0) {
            double t = (y - spireTip) / (spireTop - spireTip); // 0 at the tip, 1 at the dome
            double radius = 1.0 + 10.0 * Math.pow(t, 0.85);
            if (c.r < radius) {
                double ring = radius - c.r;
                if (ring < 1.0) {
                    // Outer skin: windows in bands.
                    if (((y - spireTip) % 6) == 2 && (Noise.hash(x, z, y) & 1) == 0) {
                        return Code.CITY_WINDOW;
                    }
                    return ((y - spireTip) % 6) == 0 ? Code.CITY_TRIM : Code.CITY_WALL;
                }
                return Code.CITY_GLOW;
            }
        }
        if (y >= spireTip - 3 && y < spireTip && c.r < 0.8) {
            return y == spireTip - 3 ? Code.LANTERN : Code.CHAIN;
        }
        if (c.house != null) {
            short s = LullCity.cell(c.house, x, y, z, Code.CITY_H);
            if (s != Code.AIR) {
                return s;
            }
        }
        if (c.domeChain > 0) {
            int from = (int) Math.floor(dome) - 1;
            int below = from - y;
            if (below >= 0 && below < c.domeChain) {
                return Code.CHAIN;
            }
            if (below == c.domeChain) {
                return Code.LANTERN;
            }
        }
        return Code.AIR;
    }

    // ── Ore and light ──────────────────────────────────────────────────────────────────────────────────────────

    /**
     * How ore gathers into veins: the cluster noise's grain, the share of ore left between veins, how steeply it
     * rises inside one, and the ceiling. Measured over the whole sphere against shape 2 (grain 4.5, 1.0 + 2.2 x):
     * the same amount of ore (56,312 against 55,949 blocks), 63% of it in veins of four or more (before 36%), the
     * average vein 3.0 blocks (before 1.9).
     */
    private static final double VEIN_SCALE = 6.0;
    private static final double VEIN_BASE = 0.3;
    private static final double VEIN_GAIN = 9.0;
    private static final double VEIN_CAP = 3.4;

    /** Ore on exposed rock: richer in ravines and caves, prize ore only deep. Clustered by noise. */
    private static short ore(int x, int y, int z, Column c, short rock, long day) {
        if (day == 0L) {
            return ore(x, y, z, c, rock, 0, 0);
        }
        // the glowing stones stay where the world was built with them; only the ore moves from day to day
        short first = ore(x, y, z, c, rock, 0, 0);
        if (first == Code.GLOW || first >= Code.ZONE0_GLOW && first <= Code.ZONE2_GLOW) {
            return first;
        }
        int d = (int) Math.floorMod(day, 100_003L);
        short today = ore(x, y, z, c, rock, 2 * d, d);
        return today >= Code.ORE_COMMON && today <= Code.ORE_PRIZE ? today : rock;
    }

    private static short ore(int x, int y, int z, Column c, short rock, int veinSeed, int salt) {
        boolean heaven = y >= CY;
        int ly = y - (heaven ? HEAVEN_TOP : HELL_TOP);
        if (ly > c.surf + 1 || (c.plaza || c.pad) && ly > -5) {
            return rock;
        }
        if (ly < -SLAB) {
            return rock;
        }
        boolean deep = ly < c.surf - 1;
        // Veins: ore gathers where the cluster noise runs high and thins out between (2026-12-03, Robb's playtest
        // plan: "Adern etwas größer", a run should be more mining and less searching). Before, most ore stood alone.
        double cluster = Noise.n3(x / VEIN_SCALE, y / VEIN_SCALE, z / VEIN_SCALE, (heaven ? 51 : 52) + veinSeed);
        double boost = Math.min(VEIN_CAP, VEIN_BASE + VEIN_GAIN * Math.max(0.0, cluster));
        // Along the Stollen the walls stay rock with veins in them, not a wall of ore.
        if (c.mine != null && LullMines.lines(ly, c.mine)) {
            boost *= 0.5;
        }
        double roll = (Noise.hash(x + 7919L * salt, y * 31 + 7, z - 104729L * salt) & 0xffff) / 65536.0;
        double common = (deep ? 0.15 : 0.045) * boost;
        double mid = (deep ? 0.07 : 0.016) * boost;
        double rare = (deep ? 0.016 : 0.003) * boost;
        double prize = ly < -6 ? 0.0035 * boost * (ly < -20 ? 1.6 : 1.0) : 0.0;
        if (LullMines.vault(x, ly, z)) {
            prize = 0.09;
        }
        if (roll < prize) {
            return Code.ORE_PRIZE;
        }
        roll -= prize;
        if (roll < rare) {
            return Code.ORE_RARE;
        }
        roll -= rare;
        if (roll < mid) {
            return Code.ORE_MID;
        }
        roll -= mid;
        if (roll < common) {
            return Code.ORE_COMMON;
        }
        roll -= common;
        if (deep && roll < 0.006) {
            return Code.GLOW;
        }
        roll -= 0.006;
        if (rock >= Code.ZONE0 && rock <= Code.ZONE2 && roll < 0.03) {
            return (short) (Code.ZONE0_GLOW + (rock - Code.ZONE0));
        }
        return rock;
    }

    /** Invisible light: over the ground of both districts, in caves, round the Heart and over the ring. */
    private static short light(int x, int y, int z, Column c, short[] cells, int yMin) {
        int i = y - yMin;
        boolean solidBelow = i > 0 && cells[i - 1] != Code.AIR && cells[i - 1] != Code.LIGHT15;
        // Inside the Heart: it is display entities, so its glow is light blocks.
        double dx = x + 0.5 - CX;
        double dy = y + 0.5 - CY;
        double dz = z + 0.5 - CZ;
        double heart = Math.sqrt(dx * dx + dz * dz + (dy * 0.45) * (dy * 0.45));
        if (heart < 6.0 && ((x + y + z) & 1) == 0) {
            return Code.LIGHT15;
        }
        if (y == RING_Y + 2 && c.r >= RING_IN && c.r <= RING_OUT + 7.0 && ((x * 3 + z * 5) % 7 == 0)) {
            return Code.LIGHT15;
        }
        // Soft light along the inside of the shell: the dome over Heaven and the walls round the core space.
        double shell = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (shell >= R_IN - 2.0 && shell < R_IN && y > HELL_TOP + 4) {
            long hs = Noise.hash(x, y, z);
            int every = y > HEAVEN_TOP ? 13 : 23;
            if (hs % every == 0) {
                return y > HEAVEN_TOP ? Code.LIGHT15 : Code.LIGHT13;
            }
        }
        if (!solidBelow) {
            return Code.AIR;
        }
        boolean heaven = y >= CY;
        int ly = y - (heaven ? HEAVEN_TOP : HELL_TOP);
        // Ground light on a loose grid (every block of open ground within ~4 blocks of a light).
        if (ly >= -SLAB && ly <= 16) {
            long hsh = Noise.hash(x, z, heaven ? 171 : 172);
            if (Math.floorMod(x, 5) == (int) (hsh & 1) && Math.floorMod(z, 5) == (int) ((hsh >>> 1) & 1)) {
                return ly <= c.surf - 3 ? Code.LIGHT11 : (heaven ? Code.LIGHT15 : Code.LIGHT13);
            }
        }
        return Code.AIR;
    }

    // ── Helpers ────────────────────────────────────────────────────────────────────────────────────────────────

    static double angleDiff(double a, double b) {
        double d = Math.abs(a - b) % 360.0;
        return d > 180.0 ? 360.0 - d : d;
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    /**
     * One cell of a resonance pillar, {@code h} blocks over its pad and {@code d} from its axis (shape 5; Robb:
     * "die einzelnen pillars in den veins etwas polishen"). Until then it was a bare round shaft with a knob. Now:
     * built round the block its crystal stands over, five wide: a plinth of two steps, the shaft with a band in
     * its middle and a light over and under the band on each of its four faces, a capital that steps out again,
     * and on it a crown of four prongs that hold the crystal between them. The prong and the edge of the capital that would stand in the beam's way to the Heart
     * are open (the notch, see {@link #notch}), so every crown opens towards the Heart.
     */
    private static short pillar(int h, double d) {
        int top = PILLAR_HEIGHT;
        if (h == 1) {
            return Code.CURB;
        }
        if (h == 2) {
            return d < 2.9 ? Code.PILLAR_CORE : Code.AIR;
        }
        if (h <= top - 2) {
            if (d >= 2.3) {
                return Code.AIR;
            }
            int mid = (top + 1) / 2;
            if (h == mid) {
                return Code.PILLAR_CORE;
            }
            // the middle cell of each of the four faces: light over and under the band
            return (h == mid - 1 || h == mid + 1) && d > 1.9 && d < 2.1 ? Code.RUNE : Code.PILLAR;
        }
        if (h == top - 1) {
            return d < 2.3 ? Code.PILLAR_CORE : Code.AIR;
        }
        if (h == top) {
            return d < 2.9 ? Code.CURB : Code.AIR;
        }
        // The crown: a seat under the crystal, a prong on each corner of the capital, as high as the crystal.
        if (d < 0.5) {
            return h <= top + 2 ? Code.PILLAR_CORE : Code.AIR;
        }
        if (d < 1.5 && h == top + 1) {
            return Code.PILLAR;
        }
        if (d > 2.7 && d < 2.9) {
            return h == top + 3 ? Code.PILLAR_CORE : Code.PILLAR;
        }
        return Code.AIR;
    }

    /** Where a pillar's top crystal sits (world coordinates, block centre). */
    public static double[] pillarTop(int pillar, boolean heaven) {
        double a = Math.toRadians(PILLAR_ANGLES[pillar]);
        int px = (int) Math.floor(Math.cos(a) * PILLAR_R);
        int pz = (int) Math.floor(Math.sin(a) * PILLAR_R);
        int top = (heaven ? HEAVEN_TOP : HELL_TOP) + PILLAR_HEIGHT + 3;
        return new double[]{px + 0.5, top + 0.5, pz + 0.5};
    }

    /** Where a pillar's foot is (block above the pad, world coordinates). */
    public static double[] pillarFoot(int pillar, boolean heaven) {
        double a = Math.toRadians(PILLAR_ANGLES[pillar]);
        double px = Math.floor(Math.cos(a) * PILLAR_R) + 0.5;
        double pz = Math.floor(Math.sin(a) * PILLAR_R) + 0.5;
        int y = (heaven ? HEAVEN_TOP : HELL_TOP) + 1;
        return new double[]{px, y, pz};
    }

    /** Small deterministic value noise. Values in [-1, 1]. */
    static final class Noise {
        private Noise() {
        }

        static long hash(long x, long y, long z) {
            long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ 0x5DEECE66DL;
            h ^= h >>> 33;
            h *= 0xff51afd7ed558ccdL;
            h ^= h >>> 33;
            h *= 0xc4ceb9fe1a85ec53L;
            h ^= h >>> 33;
            return h & Long.MAX_VALUE;
        }

        private static double lat(long x, long y, long z, long seed) {
            return (hash(x + seed * 1013L, y - seed * 7919L, z + seed * 104729L) & 0xffffff) / (double) 0x7fffff - 1.0;
        }

        private static double fade(double t) {
            return t * t * t * (t * (t * 6 - 15) + 10);
        }

        static double n1(double x, long seed) {
            return n2(x, 0.37, seed);
        }

        static double n2(double x, double z, long seed) {
            long x0 = (long) Math.floor(x);
            long z0 = (long) Math.floor(z);
            double fx = fade(x - x0);
            double fz = fade(z - z0);
            double a = lat(x0, 0, z0, seed);
            double b = lat(x0 + 1, 0, z0, seed);
            double c = lat(x0, 0, z0 + 1, seed);
            double d = lat(x0 + 1, 0, z0 + 1, seed);
            double ab = a + (b - a) * fx;
            double cd = c + (d - c) * fx;
            return ab + (cd - ab) * fz;
        }

        static double n3(double x, double y, double z, long seed) {
            long x0 = (long) Math.floor(x);
            long y0 = (long) Math.floor(y);
            long z0 = (long) Math.floor(z);
            double fx = fade(x - x0);
            double fy = fade(y - y0);
            double fz = fade(z - z0);
            double c000 = lat(x0, y0, z0, seed);
            double c100 = lat(x0 + 1, y0, z0, seed);
            double c010 = lat(x0, y0 + 1, z0, seed);
            double c110 = lat(x0 + 1, y0 + 1, z0, seed);
            double c001 = lat(x0, y0, z0 + 1, seed);
            double c101 = lat(x0 + 1, y0, z0 + 1, seed);
            double c011 = lat(x0, y0 + 1, z0 + 1, seed);
            double c111 = lat(x0 + 1, y0 + 1, z0 + 1, seed);
            double x00 = c000 + (c100 - c000) * fx;
            double x10 = c010 + (c110 - c010) * fx;
            double x01 = c001 + (c101 - c001) * fx;
            double x11 = c011 + (c111 - c011) * fx;
            double y0v = x00 + (x10 - x00) * fy;
            double y1v = x01 + (x11 - x01) * fy;
            return y0v + (y1v - y0v) * fz;
        }
    }
}
