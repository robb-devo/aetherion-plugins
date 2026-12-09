package de.aetherion.mining.lullveins;

import java.util.ArrayList;
import java.util.List;

/**
 * The Stollen (Lullveins 1.1): built mines under both districts. Like the rest of the sphere it is <b>one</b> layout,
 * painted with Heaven's blocks above the Heart and Hell's below. Pure numbers, no Bukkit types: {@link LullShape}
 * asks it while it paints a column, so the live world and the offline previews come from the same code.
 *
 * <p>Three levels (Sohlen); every height is relative to the district's base surface:
 * <ul>
 *   <li><b>Obere Sohle</b> (floor -9): the Rundstrecke, a square loop with rails. Three ways in from the surface,
 *   each half way between two pillars (shape 5; until then three of four stood right beside a pillar): the ramp from
 *   the arrival plaza by the lift and one on each zone border in the south-east and south-west. Four dead-end drifts
 *   (Suchörter), four fields off the loop that turn corners (east with a stope at its end, south, and a block each
 *   in the west and north), and plank boardwalks where a drift runs through a ravine.</li>
 *   <li><b>Hallensohle</b> (floor -17): the same loop one level down and a round hall under each pillar, the pillar's
 *   root glowing in its middle. In Heaven each hall opens onto the hole, with the Heart right in front. The halls are
 *   joined among themselves (an arc in the north, two angled drifts to the south hall), and two blocks lie outside
 *   the loop.</li>
 *   <li><b>Tiefe Sohle</b> (floor -25): the deep U with rails, the miners' camp, two Herzblick drifts towards the
 *   hole, the vault (the drift north from the west shaft seems to end, but a crawl behind its last post goes on) and
 *   the Nordort: from the east leg a drift that turns three corners round the north of the Heart to a stope.</li>
 * </ul>
 * Ladder shafts sit in short alcoves beside the loop (three from the top level to the halls, two from the halls
 * down), so the rails run round unbroken. The three zones follow the pillars: the sector of each pillar gets its own rock
 * underground (Heaven: amethyst, ice, gold; Hell: magma, warped wart, gilded blackstone).
 */
final class LullMines {

    /** Floor row of each level, relative to the district's base surface. */
    static final int[] FLOOR = {-9, -17, -25};
    /** Air rows over a gallery floor. */
    static final int HEAD = 4;
    /** Ramp steps that stay open to the sky; the next one is the portal, the rest run under rock. */
    private static final int OPEN = 4;

    // ── Layout ─────────────────────────────────────────────────────────────────────────────────────────────────

    /** A straight gallery: centre line along x ({@code alongX}) or z at cross coordinate {@code c}, from a to b. */
    private record Gallery(int level, boolean alongX, int c, int a, int b, int half, boolean rails) {
    }

    /** A round hall under a pillar. */
    private record Hall(int level, double cx, double cz, double radius, int zone) {
    }

    /** A rectangular room. */
    private record Room(int level, int x0, int z0, int x1, int z1, int height, int kind) {
    }

    /** A 3 x 3 ladder shaft between two levels (upper = the smaller index). */
    private record Shaft(int x, int z, int upper, int lower) {
    }

    /** A stair ramp from the surface down to the top level: step k (1..steps) lies at start + dir * (k - 1). */
    private record Ramp(boolean alongX, int c, int start, int dir, int steps) {
    }

    static final int CAMP = 1;
    static final int VAULT = 2;
    static final int CRAWL = 3;
    /** A worked-out chamber at the end of a drift: bare floor, lamps under the roof. */
    static final int STOPE = 4;

    private static final List<Gallery> GALLERIES = new ArrayList<>();
    private static final List<Hall> HALLS = new ArrayList<>();
    private static final List<Room> ROOMS = new ArrayList<>();
    private static final List<Shaft> SHAFTS = new ArrayList<>();
    private static final List<Ramp> RAMPS = new ArrayList<>();

    static {
        // Obere Sohle and Hallensohle: the same loop, 48 out from the centre.
        for (int level = 0; level <= 1; level++) {
            GALLERIES.add(new Gallery(level, true, -48, -48, 48, 2, true));
            GALLERIES.add(new Gallery(level, true, 48, -48, 48, 2, true));
            GALLERIES.add(new Gallery(level, false, 48, -48, 48, 2, true));
            GALLERIES.add(new Gallery(level, false, -48, -48, 48, 2, true));
            // Alcoves of the shafts between the top level and the halls.
            GALLERIES.add(new Gallery(level, true, 24, 50, 54, 1, false));
            GALLERIES.add(new Gallery(level, true, -24, -54, -50, 1, false));
            GALLERIES.add(new Gallery(level, false, -12, -54, -50, 1, false));
        }
        // Obere Sohle: the ways in from the two ramps on the zone borders, and the four Suchörter.
        GALLERIES.add(new Gallery(0, true, 22, 37, 45, 1, false));
        GALLERIES.add(new Gallery(0, true, 19, -45, -38, 1, false));
        GALLERIES.add(new Gallery(0, true, -24, 50, 68, 1, false));
        GALLERIES.add(new Gallery(0, false, -24, 50, 66, 1, false));
        GALLERIES.add(new Gallery(0, false, 30, -66, -50, 1, false));
        GALLERIES.add(new Gallery(0, true, 30, -66, -50, 1, false));
        // Obere Sohle, the fields (shape 5): drifts that turn corners off the loop. East: out, north, out again and
        // back south to a stope. South: out, west, out again to a dead end. West and north: a block each, joined to
        // the Suchort beside it.
        GALLERIES.add(new Gallery(0, true, 4, 50, 62, 1, false));
        GALLERIES.add(new Gallery(0, false, 62, -10, 4, 1, false));
        GALLERIES.add(new Gallery(0, true, -10, 62, 74, 1, false));
        GALLERIES.add(new Gallery(0, false, 74, -10, 2, 1, false));
        GALLERIES.add(new Gallery(0, false, 14, 50, 58, 1, false));
        GALLERIES.add(new Gallery(0, true, 58, 2, 14, 1, false));
        GALLERIES.add(new Gallery(0, false, 2, 58, 68, 1, false));
        GALLERIES.add(new Gallery(0, false, -60, 30, 44, 1, false));
        GALLERIES.add(new Gallery(0, true, 44, -60, -50, 1, false));
        GALLERIES.add(new Gallery(0, true, -60, 12, 30, 1, false));
        GALLERIES.add(new Gallery(0, false, 12, -60, -50, 1, false));
        // Hallensohle: from the loop to each hall, and the alcoves of the shafts down.
        GALLERIES.add(new Gallery(1, false, 0, 39, 45, 2, false));
        GALLERIES.add(new Gallery(1, true, -16, -45, -35, 2, false));
        GALLERIES.add(new Gallery(1, true, -16, 35, 45, 2, false));
        GALLERIES.add(new Gallery(1, true, 0, 50, 54, 1, false));
        GALLERIES.add(new Gallery(1, true, 0, -54, -50, 1, false));
        // Hallensohle, hall to hall (shape 5): an arc round the north between the west and east halls, and from
        // each of them an angled drift to the south hall.
        GALLERIES.add(new Gallery(1, true, -34, -27, 27, 1, false));
        GALLERIES.add(new Gallery(1, false, -27, -34, -24, 1, false));
        GALLERIES.add(new Gallery(1, false, 27, -34, -24, 1, false));
        GALLERIES.add(new Gallery(1, true, 31, -30, -9, 1, false));
        GALLERIES.add(new Gallery(1, false, -30, -8, 31, 1, false));
        GALLERIES.add(new Gallery(1, true, 31, 9, 30, 1, false));
        GALLERIES.add(new Gallery(1, false, 30, -8, 31, 1, false));
        // Hallensohle, two blocks outside the loop (east and south).
        GALLERIES.add(new Gallery(1, true, -30, 50, 62, 1, false));
        GALLERIES.add(new Gallery(1, false, 62, -30, -10, 1, false));
        GALLERIES.add(new Gallery(1, true, -10, 50, 62, 1, false));
        GALLERIES.add(new Gallery(1, false, -30, 50, 62, 1, false));
        GALLERIES.add(new Gallery(1, true, 62, -30, -10, 1, false));
        GALLERIES.add(new Gallery(1, false, -10, 50, 62, 1, false));
        // Tiefe Sohle: Herzblick east and west, the deep U, the drift to the vault, the shaft alcoves.
        GALLERIES.add(new Gallery(2, true, 0, 22, 49, 2, false));
        GALLERIES.add(new Gallery(2, true, 0, -49, -22, 2, false));
        GALLERIES.add(new Gallery(2, false, 48, 0, 40, 2, true));
        GALLERIES.add(new Gallery(2, true, 40, -48, 48, 2, true));
        GALLERIES.add(new Gallery(2, false, -48, 0, 40, 2, true));
        GALLERIES.add(new Gallery(2, false, -48, -30, -1, 1, false));
        GALLERIES.add(new Gallery(2, true, 0, 50, 54, 1, false));
        GALLERIES.add(new Gallery(2, true, 0, -54, -50, 1, false));
        // Tiefe Sohle, the Nordort (shape 5): north off the east leg, west, north, west again to a stope.
        GALLERIES.add(new Gallery(2, false, 48, -26, -1, 1, false));
        GALLERIES.add(new Gallery(2, true, -26, 30, 48, 1, false));
        GALLERIES.add(new Gallery(2, false, 30, -38, -26, 1, false));
        GALLERIES.add(new Gallery(2, true, -38, -20, 30, 1, false));

        for (int p = 0; p < LullShape.PILLAR_ANGLES.length; p++) {
            double a = Math.toRadians(LullShape.PILLAR_ANGLES[p]);
            HALLS.add(new Hall(1, Math.cos(a) * LullShape.PILLAR_R, Math.sin(a) * LullShape.PILLAR_R, 9.0, p));
        }

        ROOMS.add(new Room(2, -6, 43, 6, 53, 5, CAMP));
        ROOMS.add(new Room(2, -52, -29, -50, -29, 2, CRAWL));
        ROOMS.add(new Room(2, -62, -36, -53, -27, 6, VAULT));
        ROOMS.add(new Room(0, 71, 3, 77, 9, 5, STOPE));
        ROOMS.add(new Room(2, -27, -41, -21, -35, 5, STOPE));

        SHAFTS.add(new Shaft(53, 24, 0, 1));
        SHAFTS.add(new Shaft(-53, -24, 0, 1));
        SHAFTS.add(new Shaft(-12, -53, 0, 1));
        SHAFTS.add(new Shaft(53, 0, 1, 2));
        SHAFTS.add(new Shaft(-53, 0, 1, 2));

        // From the plaza by the lift (north), and one on each of the other two zone borders (south-east and
        // south-west): every way in lies half way between two pillars, none beside one (Robb, second full run).
        RAMPS.add(new Ramp(false, 0, -37, -1, 9));
        RAMPS.add(new Ramp(true, 22, 28, 1, 9));
        RAMPS.add(new Ramp(true, 19, -29, -1, 9));
    }

    /**
     * The finds (Fundstücke), the same spots in both districts: x, height over the level's floor (always 1), z and
     * the level. Kept in the order the finds are numbered.
     */
    static final int[][] FINDS = {
        {67, 0, -24},   // 1 Suchort Ost (east dead end)
        {-24, 0, 65},   // 2 Suchort Süd
        {30, 0, -65},   // 3 Suchort Nord
        {-65, 0, 30},   // 4 Suchort West
        {-33, 1, -19},  // 5 the hall under the west pillar, by its back wall
        {4, 2, 51},     // 6 the miners' camp
        {-58, 2, -33},  // 7 the vault
        {-27, 2, 0},    // 8 Herzblick west, at the end
    };

    /** World y of a find's block (the block its prop stands in). */
    static int findY(int[] find, boolean heaven) {
        return (heaven ? LullShape.HEAVEN_TOP : LullShape.HELL_TOP) + FLOOR[find[1]] + 1;
    }

    /** Where a sign hangs over each ramp's gate: x, height over the base surface, z (block centres). */
    static double[][] gates() {
        double[][] out = new double[RAMPS.size()][];
        for (int i = 0; i < RAMPS.size(); i++) {
            Ramp r = RAMPS.get(i);
            // Just in front of the gate, on the side the ramp is entered from.
            double along = r.start - r.dir * 0.6 + 0.5;
            out[i] = r.alongX ? new double[]{along, 7.3, r.c + 0.5} : new double[]{r.c + 0.5, 7.3, along};
        }
        return out;
    }

    /** The shafts for their signs: x, z (block centres), upper level, lower level. */
    static int[][] shafts() {
        int[][] out = new int[SHAFTS.size()][];
        for (int i = 0; i < SHAFTS.size(); i++) {
            Shaft s = SHAFTS.get(i);
            out[i] = new int[]{s.x, s.z, s.upper, s.lower};
        }
        return out;
    }

    // ── Per column ─────────────────────────────────────────────────────────────────────────────────────────────

    /** What one level holds in one column. */
    static final class Lvl {
        /** Highest air row (relative), or MIN when nothing walkable is here. */
        int top = Integer.MIN_VALUE;
        /** Lowest air row of a shaft (the upper level's floor is open). */
        int holeFrom = Integer.MIN_VALUE;
        short floor = -1;
        short rail = -1;
        boolean railLine;
        boolean post;
        short beam = -1;
        boolean lantern;
        boolean ladder;
        boolean ladderBack;
        /** A corner of a ladder shaft: its timber frame. */
        boolean shaftPost;
        /** A brace under a station's beam, beside the wall (-1 = none). */
        short brace = -1;
        /** Rock right beside the walkway (thinner ore there). */
        boolean wall;
        /** Hall: distance from its centre (-1 = not a hall), its zone, its dome. */
        double hallDist = -1.0;
        int hallZone;
        int room;
        int roomX;
        int roomZ;
        int roomH;
    }

    /** All a column holds, or null when no mine touches it. */
    static final class Info {
        final Lvl[] lv = {new Lvl(), new Lvl(), new Lvl()};
        /** Ramp: the step here (1..steps, 0 = none), cross offset, and whether this is the ramp's own width. */
        int step;
        int rampOff;
        short stair = -1;
        /** Curb beside an open trench, one above the surface. */
        boolean curb;
        boolean portalPost;
        boolean portalBeam;
        short beamCode = LullShape.Code.MINE_BEAM_X;
        /** The column belongs to a ramp: no pools, spikes or clusters here. */
        boolean ramp;
        /** How much of the natural hills the ground keeps here (0 = flat round a ramp's top, 1 = untouched). */
        double flat = 1.0;
        /** The gate over the top of a ramp: its piers, their lit bases, and the lintel row. */
        boolean gatePost;
        boolean gateBase;
        boolean gateBeam;
        /** A lamp on the curb, half way down the open trench. */
        boolean trenchLamp;
        /** The ramp here runs along x (its gate then spans z). */
        boolean rampAlongX;
        boolean any;
    }

    /** Builds the column's info (null when nothing is here). */
    static Info column(int x, int z) {
        Info info = new Info();
        for (Hall h : HALLS) {
            double d = Math.hypot(x + 0.5 - h.cx, z + 0.5 - h.cz);
            if (d < h.radius) {
                Lvl l = info.lv[h.level];
                l.hallDist = d;
                l.hallZone = h.zone;
                l.top = Math.max(l.top, FLOOR[h.level] + dome(d, h.radius));
                l.floor = LullShape.Code.PAVE;
                info.any = true;
            }
        }
        for (Room r : ROOMS) {
            if (x >= r.x0 && x <= r.x1 && z >= r.z0 && z <= r.z1) {
                Lvl l = info.lv[r.level];
                l.room = r.kind;
                l.roomX = x - r.x0;
                l.roomZ = z - r.z0;
                l.roomH = r.height;
                l.top = Math.max(l.top, FLOOR[r.level] + r.height);
                l.floor = r.kind == CRAWL ? -1 : r.kind == VAULT ? LullShape.Code.PAVE : LullShape.Code.MINE_FLOOR;
                info.any = true;
            }
        }
        for (Gallery g : GALLERIES) {
            int along = g.alongX ? x : z;
            int off = (g.alongX ? z : x) - g.c;
            if (along < g.a || along > g.b || Math.abs(off) > g.half + 1) {
                continue;
            }
            Lvl l = info.lv[g.level];
            info.any = true;
            boolean station = Math.floorMod(along, 4) == 0;
            if (Math.abs(off) <= g.half) {
                l.top = Math.max(l.top, FLOOR[g.level] + HEAD);
                if (l.floor < 0 || l.floor == LullShape.Code.MINE_FLOOR) {
                    l.floor = LullShape.Code.MINE_FLOOR;
                }
                if (g.rails && off == 0) {
                    l.railLine = true;
                }
                if (station) {
                    l.beam = g.alongX ? LullShape.Code.MINE_BEAM_Z : LullShape.Code.MINE_BEAM_X;
                    if (off == 0 && Math.floorMod(along, 8) == 0) {
                        l.lantern = true;
                    }
                    // A brace under the beam on both sides, where the wall really is rock.
                    if (Math.abs(off) == g.half) {
                        int side = off > 0 ? 1 : -1;
                        boolean rock = g.alongX ? !open(x, z + side, g.level) : !open(x + side, z, g.level);
                        if (rock) {
                            l.brace = g.alongX ? (side > 0 ? LullShape.Code.BRACE_S : LullShape.Code.BRACE_N)
                                    : (side > 0 ? LullShape.Code.BRACE_E : LullShape.Code.BRACE_W);
                        }
                    }
                }
            } else {
                l.wall = true;
                if (station) {
                    l.post = true;
                    l.beam = g.alongX ? LullShape.Code.MINE_BEAM_Z : LullShape.Code.MINE_BEAM_X;
                }
            }
        }
        for (Shaft s : SHAFTS) {
            int dx = x - s.x;
            int dz = z - s.z;
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                Lvl up = info.lv[s.upper];
                up.holeFrom = FLOOR[s.lower] + 1;
                up.ladder = dx == 0 && dz == -1;
                up.shaftPost = dx != 0 && dz != 0;
                // A lantern over the opening marks the shaft.
                if (dx == 0 && dz == 0) {
                    up.lantern = true;
                }
                info.any = true;
            } else if (dx == 0 && dz == -2) {
                info.lv[s.upper].ladderBack = true;
                info.lv[s.lower].ladderBack = true;
                info.any = true;
            }
        }
        for (Ramp r : RAMPS) {
            int along = r.alongX ? x : z;
            int off = (r.alongX ? z : x) - r.c;
            int k = (along - r.start) * r.dir + 1;
            if (k < 1 || k > r.steps || Math.abs(off) > 3 || Math.abs(off) == 3 && k != 1) {
                continue;
            }
            info.any = true;
            info.ramp = true;
            info.step = k;
            info.rampOff = off;
            info.rampAlongX = r.alongX;
            info.beamCode = r.alongX ? LullShape.Code.MINE_BEAM_Z : LullShape.Code.MINE_BEAM_X;
            if (Math.abs(off) <= 1) {
                info.stair = stair(r);
            } else if (Math.abs(off) == 3) {
                info.gateBase = true;
            } else if (k == 1) {
                info.gatePost = true;
            } else if (k <= OPEN) {
                info.curb = true;
                info.trenchLamp = k == 3;
            } else if (k == OPEN + 1) {
                info.portalPost = true;
            }
            if (k == 1) {
                info.gateBeam = true;
            }
            if (k == OPEN + 1) {
                info.portalBeam = true;
            }
        }
        // Round a ramp the ground lies flat (so its gate stands level) and no pool or spike comes near.
        for (Ramp r : RAMPS) {
            int along = r.alongX ? x : z;
            int off = (r.alongX ? z : x) - r.c;
            int k = (along - r.start) * r.dir + 1;
            double d = Math.hypot(Math.max(0, Math.abs(off) - 2), Math.max(0, Math.max(1 - k, k - r.steps)));
            if (d <= 6.0) {
                info.ramp = true;
                info.any = true;
                info.flat = Math.min(info.flat, Math.max(0.0, (d - 1.0) / 5.0));
            }
        }
        if (!info.any) {
            return null;
        }
        for (int level = 0; level < 3; level++) {
            Lvl l = info.lv[level];
            if (l.railLine) {
                l.rail = railShape(x, z, level);
            }
            // A wall column next to another walkway is not a wall: no post standing in someone else's floor.
            if (l.top != Integer.MIN_VALUE) {
                l.post = false;
                l.wall = false;
            }
        }
        return info;
    }

    /** True when a gallery, hall or room of this level is open at (x, z). */
    private static boolean open(int x, int z, int level) {
        for (Gallery g : GALLERIES) {
            if (g.level != level) {
                continue;
            }
            int along = g.alongX ? x : z;
            int off = (g.alongX ? z : x) - g.c;
            if (along >= g.a && along <= g.b && Math.abs(off) <= g.half) {
                return true;
            }
        }
        for (Hall h : HALLS) {
            if (h.level == level && Math.hypot(x + 0.5 - h.cx, z + 0.5 - h.cz) < h.radius) {
                return true;
            }
        }
        for (Room r : ROOMS) {
            if (r.level == level && x >= r.x0 && x <= r.x1 && z >= r.z0 && z <= r.z1) {
                return true;
            }
        }
        return false;
    }

    /** True when (x, z) is within {@code margin} blocks of a ramp's footprint (pools and spikes keep away). */
    static boolean nearRamp(double x, double z, double margin) {
        for (Ramp r : RAMPS) {
            double along = r.alongX ? x : z;
            double cross = (r.alongX ? z : x) - (r.c + 0.5);
            double first = r.start + 0.5;
            double last = r.start + r.dir * (r.steps - 1) + 0.5;
            double lo = Math.min(first, last) - margin;
            double hi = Math.max(first, last) + margin;
            if (along >= lo && along <= hi && Math.abs(cross) <= 2.0 + margin) {
                return true;
            }
        }
        return false;
    }

    /** Dome of a hall: 7 high in the middle, 4 at the wall. */
    private static int dome(double d, double radius) {
        double t = d / radius;
        return 4 + (int) Math.round(3.0 * (1.0 - t * t));
    }

    /** The stair that climbs back towards the ramp's top. */
    private static short stair(Ramp r) {
        if (r.alongX) {
            return r.dir < 0 ? LullShape.Code.STAIR_E : LullShape.Code.STAIR_W;
        }
        return r.dir < 0 ? LullShape.Code.STAIR_S : LullShape.Code.STAIR_N;
    }

    /** True when (x, z) is on the centre line of a gallery with rails on this level. */
    private static boolean railAt(int x, int z, int level) {
        for (Gallery g : GALLERIES) {
            if (g.level != level || !g.rails) {
                continue;
            }
            int along = g.alongX ? x : z;
            int cross = g.alongX ? z : x;
            if (cross == g.c && along >= g.a && along <= g.b) {
                return true;
            }
        }
        return false;
    }

    private static short railShape(int x, int z, int level) {
        boolean n = railAt(x, z - 1, level);
        boolean s = railAt(x, z + 1, level);
        boolean e = railAt(x + 1, z, level);
        boolean w = railAt(x - 1, z, level);
        if ((n || s) && !(e || w)) {
            return LullShape.Code.RAIL_NS;
        }
        if ((e || w) && !(n || s)) {
            return LullShape.Code.RAIL_EW;
        }
        if (n && e && !s && !w) {
            return LullShape.Code.RAIL_NE;
        }
        if (n && w && !s && !e) {
            return LullShape.Code.RAIL_NW;
        }
        if (s && e && !n && !w) {
            return LullShape.Code.RAIL_SE;
        }
        if (s && w && !n && !e) {
            return LullShape.Code.RAIL_SW;
        }
        return n || s ? LullShape.Code.RAIL_NS : LullShape.Code.RAIL_EW;
    }

    // ── Per cell ───────────────────────────────────────────────────────────────────────────────────────────────

    /**
     * The mine's cell at {@code ly} (relative to the district's base surface), or -1 when the mine has nothing to say
     * here and the terrain decides. {@code r} is the column's distance from the sphere's axis.
     */
    static short cell(int ly, Info info, double r) {
        // The ramps first: they cut down from the surface to the top level.
        if (info.step > 0) {
            int k = info.step;
            int stairY = -k;
            if (info.stair >= 0) {
                if (ly == stairY) {
                    return info.stair;
                }
                if (ly > stairY && (ly <= stairY + HEAD || k <= OPEN)) {
                    return LullShape.Code.AIR;
                }
                if (info.portalBeam && ly == stairY + HEAD + 1) {
                    return info.beamCode;
                }
                if (info.portalBeam && info.rampOff != 0 && ly == stairY + HEAD) {
                    return corbel(info, false);
                }
            } else {
                if (info.portalPost && ly > stairY && ly <= stairY + HEAD) {
                    return LullShape.Code.MINE_POST;
                }
                if (info.portalBeam && ly == stairY + HEAD + 1) {
                    return info.beamCode;
                }
            }
        }
        for (int level = 0; level < 3; level++) {
            short m = level(ly, info.lv[level], FLOOR[level], r);
            if (m >= 0) {
                return m;
            }
        }
        return -1;
    }

    private static short level(int ly, Lvl l, int floor, double r) {
        // Shaft: open from the lower level up through this floor; the ladder on its north side.
        if (l.holeFrom != Integer.MIN_VALUE && ly >= l.holeFrom && ly <= floor) {
            if (l.shaftPost) {
                // The shaft's frame: a timber in each corner with a light let into it every fourth row.
                return Math.floorMod(ly, 4) == 0 ? LullShape.Code.GLOW : LullShape.Code.MINE_POST;
            }
            // No ladder since shape 6: LullGlide carries players up and down the open shaft.
            return LullShape.Code.AIR;
        }
        if (l.ladderBack && ly >= floor - 9 && ly <= floor + HEAD) {
            // The rock behind a ladder stays rock (caves may not eat it).
            return ly > floor && l.top != Integer.MIN_VALUE ? -1 : LullShape.Code.ROCK;
        }
        if (l.top == Integer.MIN_VALUE) {
            if (l.wall && ly > floor && ly <= floor + HEAD) {
                return l.post ? LullShape.Code.MINE_POST : -1;
            }
            if (l.post && ly == floor + HEAD + 1 && l.beam >= 0) {
                return l.beam;
            }
            return -1;
        }
        if (ly == floor) {
            return l.floor;
        }
        if (ly < floor || ly > l.top + 1) {
            return -1;
        }
        // The roof row: beams over the stations, and solid rock over rooms and halls (their lanterns hang there).
        if (ly == l.top + 1) {
            if (l.beam >= 0 && l.hallDist < 0 && l.room == 0) {
                return l.beam;
            }
            return l.room == CAMP || l.room == STOPE || l.lantern ? LullShape.Code.ROCK : -1;
        }
        // Inside the walkway.
        if (l.hallDist >= 0) {
            return hall(ly, l, floor, r);
        }
        if (l.room != 0) {
            return room(ly, l, floor);
        }
        if (ly == floor + 1 && l.rail >= 0) {
            return l.rail;
        }
        // A gallery that runs out onto Heaven's hole ends in a parapet (in Hell: against the crater's rock).
        if (ly == floor + 1 && r < LullShape.HOLE_R + 1.0) {
            return LullShape.Code.PAVE_EDGE;
        }
        if (ly == l.top && l.lantern) {
            return LullShape.Code.MINE_LAMP;
        }
        if (ly == l.top && l.brace >= 0) {
            return l.brace;
        }
        return LullShape.Code.AIR;
    }

    /**
     * The corbel beside a gate's pier or a portal's post: a stair upside down, its full side towards the wood or
     * stone it carries. A gate takes the district's roof stair, a portal the timber's.
     */
    private static short corbel(Info info, boolean gate) {
        boolean plus = info.rampOff > 0;
        int facing = info.rampAlongX ? (plus ? 2 : 0) : (plus ? 1 : 3);
        return (short) ((gate ? LullShape.Code.ROOF_N : LullShape.Code.BRACE_N) + facing);
    }

    private static short hall(int ly, Lvl l, int floor, double r) {
        double d = l.hallDist;
        int up = ly - floor;
        // The pillar's root in the middle, a glowing ring at its foot and under the dome.
        if (d < 1.2) {
            return LullShape.Code.PILLAR_CORE;
        }
        if (d < 2.1 && (up == 1 || ly == l.top)) {
            return (short) (LullShape.Code.ZONE0_GLOW + l.hallZone);
        }
        // Where the hall meets Heaven's hole: a parapet (in Hell the crater's rock is behind it).
        if (up == 1 && r < LullShape.HOLE_R + 1.0) {
            return LullShape.Code.PAVE_EDGE;
        }
        return LullShape.Code.AIR;
    }

    private static short room(int ly, Lvl l, int floor) {
        int up = ly - floor;
        int x = l.roomX;
        int z = l.roomZ;
        if (l.room == CAMP) {
            // 13 x 11, the door on the north side (z = 0). Back wall shelves, a table with benches, hay, lanterns.
            if (z == 10 && (x >= 1 && x <= 3 || x >= 9 && x <= 11) && up <= 2) {
                return LullShape.Code.SHELF;
            }
            if (z == 5 && x >= 5 && x <= 7 && up == 1) {
                return LullShape.Code.TABLE;
            }
            if (z == 4 && x >= 5 && x <= 7 && up == 1) {
                return LullShape.Code.STAIR_N;
            }
            if (z == 6 && x >= 5 && x <= 7 && up == 1) {
                return LullShape.Code.STAIR_S;
            }
            if ((x == 11 || x == 12) && (z == 1 || z == 2) && (up == 1 || up == 2 && x == 12 && z == 1)) {
                return LullShape.Code.HAY;
            }
            if (x == 0 && z == 1 && up == 1) {
                return LullShape.Code.FLETCH;
            }
            if ((x == 3 || x == 9) && (z == 3 || z == 8) && up == l.roomH) {
                return LullShape.Code.MINE_LAMP;
            }
            return LullShape.Code.AIR;
        }
        if (l.room == STOPE) {
            // 7 x 7 and bare: a lamp under the roof in each corner, one block in.
            return (x == 1 || x == 5) && (z == 1 || z == 5) && up == l.roomH ? LullShape.Code.MINE_LAMP : LullShape.Code.AIR;
        }
        if (l.room == VAULT) {
            // 10 x 10: the Kern in the middle, a prize stone on a plinth of zone glow.
            boolean mid = (x == 4 || x == 5) && (z == 4 || z == 5);
            if (mid && up == 1) {
                return LullShape.Code.CRATER;
            }
            if (mid && up == 2) {
                return LullShape.Code.ORE_PRIZE;
            }
            return LullShape.Code.AIR;
        }
        return LullShape.Code.AIR;
    }

    /** Above the ground: the curb beside an open trench and whatever of a portal rises over a low surface. */
    static short above(int ly, Info info, int surf) {
        if (info.step <= 0) {
            return -1;
        }
        // The gate (package 2: a real gateway in the district's own stone): two piers on lit bases, corbels, a
        // lintel with a keystone, and a lantern in the arch.
        if (info.gateBase) {
            return ly == surf + 1 ? LullShape.Code.CURB : ly == surf + 2 ? LullShape.Code.SPIKE_TIP : -1;
        }
        if (info.gatePost && ly > surf && ly <= surf + 4) {
            return LullShape.Code.PILLAR;
        }
        if (info.gateBeam) {
            if (ly == surf + 5) {
                return LullShape.Code.PAVE_EDGE;
            }
            if (info.stair >= 0) {
                if (info.rampOff == 0) {
                    if (ly == surf + 6) {
                        return LullShape.Code.PILLAR_CORE;
                    }
                    if (ly == surf + 4) {
                        return LullShape.Code.LANTERN;
                    }
                } else if (ly == surf + 4) {
                    return corbel(info, true);
                }
            }
        }
        if (info.curb && ly == surf + 1) {
            return LullShape.Code.CURB;
        }
        if (info.trenchLamp && ly == surf + 2) {
            return LullShape.Code.SPIKE_TIP;
        }
        int stairY = -info.step;
        if (info.portalPost && ly > stairY && ly <= stairY + HEAD) {
            return LullShape.Code.MINE_POST;
        }
        if (info.portalBeam && ly == stairY + HEAD + 1) {
            return info.beamCode;
        }
        return -1;
    }

    /** In a ravine's air: only the boardwalk (floor and rails) carries on. */
    static short inRavine(int ly, Info info) {
        for (int level = 0; level < 3; level++) {
            Lvl l = info.lv[level];
            if (l.top == Integer.MIN_VALUE || l.hallDist >= 0 || l.room != 0) {
                continue;
            }
            if (ly == FLOOR[level]) {
                return l.floor;
            }
            if (ly == FLOOR[level] + 1 && l.rail >= 0) {
                return l.rail;
            }
        }
        return -1;
    }

    /** True when the rock at this row lines a walkway (ore is thinner there, so the walls don't turn to ore). */
    static boolean lines(int ly, Info info) {
        for (int level = 0; level < 3; level++) {
            Lvl l = info.lv[level];
            int f = FLOOR[level];
            if (l.wall && ly > f && ly <= f + HEAD) {
                return true;
            }
            if (l.top != Integer.MIN_VALUE && (ly == l.top + 1 || ly == f - 1)) {
                return true;
            }
        }
        return false;
    }

    /** True inside the vault's walls (prize ore grows there). */
    static boolean vault(int x, int ly, int z) {
        Room v = ROOMS.get(2);
        int f = FLOOR[v.level];
        return x >= v.x0 - 1 && x <= v.x1 + 1 && z >= v.z0 - 1 && z <= v.z1 + 1 && ly >= f && ly <= f + v.height + 1;
    }

    // ── Zones ──────────────────────────────────────────────────────────────────────────────────────────────────

    /** The pillar whose sector (x, z) is in: 0 south, 1 west-north-west, 2 east-north-east. */
    static int zone(double angle) {
        if (angle >= 30.0 && angle < 150.0) {
            return 0;
        }
        return angle >= 150.0 && angle < 270.0 ? 1 : 2;
    }

    /** Zone rock for an underground cell, or -1 for the district's own rock. */
    static short zoneRock(int x, int ly, int z, double angle) {
        if (ly > -5) {
            return -1;
        }
        int zone = zone(angle);
        Hall h = HALLS.get(zone);
        double near = Math.hypot(x + 0.5 - h.cx, z + 0.5 - h.cz);
        double depth = (FLOOR[h.level] + 3) - ly;
        double dist = Math.sqrt(near * near + depth * depth * 2.0);
        double threshold = 0.40 - 0.55 * Math.max(0.0, 1.0 - dist / 22.0);
        double n = LullShape.Noise.n3(x / 6.0, ly / 4.0, z / 6.0, 61 + zone);
        return n > threshold ? (short) (LullShape.Code.ZONE0 + zone) : -1;
    }

    private LullMines() {
    }
}
