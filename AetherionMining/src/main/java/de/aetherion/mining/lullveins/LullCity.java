package de.aetherion.mining.lullveins;

/**
 * The two hanging cities of Lullveins (package 2, 2026-12-04; Robb after David's playtest: real houses instead of
 * cubes, and Hell gets a city of its own so it does not fall behind Heaven). Pure numbers like {@link LullShape}.
 *
 * <p>Both are backdrop: nobody walks there, the houses have no rooms, only light behind their windows. They are
 * built the right way up in their own frame and then hung upside down: the floor is the top row, the roof points at
 * the ground below.
 * <ul>
 *   <li><b>Heaven's city</b> hangs from the dome over Heaven.</li>
 *   <li><b>Hell's city</b> hangs from the underside of Heaven's slab, which is Hell's sky.</li>
 * </ul>
 * One generator makes both; each city has its own block of codes ({@link LullShape.Code#CITY_H},
 * {@link LullShape.Code#CITY_U}) in the order of the part numbers here, so the same house comes out in quartz, glass
 * and copper above and in blackstone, crimson and nether brick below.
 *
 * <p>Four kinds of building give the skyline its variety: a low cottage, a two-storey half-timbered house, a tower
 * with a jettied top storey and a pointed roof, and a long hall with a ridge turret. Roofs come in two colours.
 */
final class LullCity {

    // Parts of a house, in the order of a city's codes.
    static final int WALL = 0;
    static final int STONE = 1;
    static final int WINDOW = 2;
    static final int GLOW = 3;
    static final int POST = 4;
    static final int BEAM_X = 5;
    static final int BEAM_Z = 6;
    static final int DOOR = 7;
    /** First roof colour: stairs facing north, east, south, west (upside down), then the ridge block. */
    static final int ROOF_A = 8;
    /** Second roof colour, same layout. */
    static final int ROOF_B = 13;
    static final int WALL2 = 18;
    static final int PARTS = 19;

    private static final int NONE = -1;
    private static final int CHAIN = -2;
    private static final int LANTERN = -3;

    private static final int COTTAGE = 0;
    private static final int HOUSE = 1;
    private static final int TOWER = 2;
    private static final int HALL = 3;

    /** One lot per cell; a house and its eaves never leave their cell. */
    private static final int CELL = 15;

    /** Hell's city hangs from here (the first air row under Heaven's slab). */
    private static final int UNDER_CEILING = LullShape.HEAVEN_BOTTOM - 1;
    /** Nothing of Heaven's city hangs lower than this, nothing of Hell's lower than that. */
    private static final int HEAVEN_LOWEST = LullShape.HEAVEN_TOP + 16;
    private static final int UNDER_LOWEST = LullShape.CY - 9;

    private LullCity() {
    }

    /**
     * One hanging building. {@code floorY} is its floor row (the top one); it reaches {@code depth} rows down.
     * {@code h1} is the stone storey, {@code h2} the timber storey over it (0 = none).
     */
    record House(int x0, int z0, int x1, int z1, int floorY, int kind, int h1, int h2, boolean alongX, int roof,
                 long seed, int depth) {

        int lowest() {
            return floorY - depth;
        }

        /** The part at a cell at or under the floor row, or a negative marker. */
        int part(int x, int y, int z) {
            int u = floorY - y;
            if (u < 0 || u > depth) {
                return NONE;
            }
            int a = alongX ? x - x0 : z - z0;
            int c = alongX ? z - z0 : x - x0;
            int len = alongX ? x1 - x0 + 1 : z1 - z0 + 1;
            int cross = alongX ? z1 - z0 + 1 : x1 - x0 + 1;
            if (a < -1 || a > len || c < -1 || c > cross) {
                return NONE;
            }
            return kind == TOWER ? tower(a, c, u, len) : gabled(a, c, u, len, cross);
        }

        private int roofStair(int facing) {
            return (roof == 0 ? ROOF_A : ROOF_B) + facing;
        }

        private int ridge() {
            return (roof == 0 ? ROOF_A : ROOF_B) + 4;
        }

        /** Stair index (0 north, 1 east, 2 south, 3 west) of a roof slope that rises towards +cross / -cross. */
        private int towardsCross(boolean plus) {
            return alongX ? (plus ? 2 : 0) : (plus ? 1 : 3);
        }

        private int towardsAlong(boolean plus) {
            return alongX ? (plus ? 1 : 3) : (plus ? 2 : 0);
        }

        private int beamAlong() {
            return alongX ? BEAM_X : BEAM_Z;
        }

        private int beamCross() {
            return alongX ? BEAM_Z : BEAM_X;
        }

        /** Cottage, house and hall: walls, a gable roof along the long side, and what sits on the roof. */
        private int gabled(int a, int c, int u, int len, int cross) {
            int e = Math.min(c, cross - 1 - c);     // 0 on a long wall, -1 under the eaves
            int f = Math.min(a, len - 1 - a);       // 0 on an end wall, -1 under the gable's overhang
            boolean inside = e >= 0 && f >= 0;
            int walls = h1 + (h2 > 0 ? 1 + h2 : 0);
            if (u == 0) {
                return inside ? STONE : NONE;
            }
            if (u <= walls) {
                if (!inside) {
                    return NONE;
                }
                if (e > 0 && f > 0) {
                    return GLOW;
                }
                boolean corner = e == 0 && f == 0;
                boolean longWall = e == 0;
                int p = longWall ? a : c;
                int n = longWall ? len : cross;
                if (u <= h1) {
                    if (corner) {
                        return kind == HALL ? WALL2 : STONE;
                    }
                    boolean doorSide = longWall && c == (((seed >>> 52) & 1) == 0 ? 0 : cross - 1);
                    if (doorSide && a == 1 && u <= 2) {
                        return DOOR;
                    }
                    boolean row = kind == HALL ? u >= 2 && u < h1 : u == 2 || (u == 3 && h1 >= 4);
                    return row && window(p, n) ? WINDOW : STONE;
                }
                if (u == h1 + 1) {
                    return corner ? POST : longWall ? beamAlong() : beamCross();
                }
                if (corner || frame(p, n)) {
                    return POST;
                }
                return u == h1 + 3 && window(p, n) ? WINDOW : WALL;
            }

            int k = u - walls - 1;                   // 0 = the eaves row
            int mid = (cross - 1) / 2;
            boolean odd = cross % 2 == 1;
            int peak = odd ? mid + 1 : mid + 1;      // the last roof row: the ridge (odd) or the two top stairs
            if (!odd) {
                peak = cross / 2;
            }
            if (kind == HALL) {
                int t = turret(a, c, k, len, mid, peak);
                if (t != Integer.MIN_VALUE) {
                    return t;
                }
            }
            if (k > peak) {
                // Under the ridge, at both gable ends: a lantern on a chain.
                if ((a == -1 || a == len) && c == mid) {
                    return k == peak + 1 ? CHAIN : k == peak + 2 ? LANTERN : NONE;
                }
                // The chimney stands one row proud of the ridge.
                return chimney(a, c, len, cross) && k == peak + 1 ? STONE : NONE;
            }
            if (chimney(a, c, len, cross) && k >= e + 1) {
                return STONE;
            }
            int stair = k - 1;
            if (e == stair) {
                if (odd && e == mid) {
                    return ridge();
                }
                return roofStair(towardsCross(c == e));
            }
            if (e > stair && f >= 0) {
                if (f == 0) {
                    if (k == 0) {
                        return h2 > 0 ? beamCross() : kind == HALL ? WALL2 : STONE;
                    }
                    // The gable: a small window high in it.
                    if (k == 1 && cross >= 5 && e == mid && (odd || c == mid)) {
                        return WINDOW;
                    }
                    return kind == HALL ? WALL2 : h2 > 0 ? WALL : STONE;
                }
                if (e == 0 && k == 0) {
                    return h2 > 0 ? beamAlong() : kind == HALL ? WALL2 : STONE;
                }
                return GLOW;
            }
            return NONE;
        }

        private boolean chimney(int a, int c, int len, int cross) {
            if (kind == HALL || cross < 5) {
                return false;
            }
            int at = ((seed >>> 53) & 1) == 0 ? 2 : len - 3;
            int side = ((seed >>> 54) & 1) == 0 ? 1 : cross - 2;
            return a == at && c == side;
        }

        /** The hall's ridge turret: a small lantern tower in the middle of the roof. MIN_VALUE = not the turret. */
        private int turret(int a, int c, int k, int len, int mid, int peak) {
            int ta = len / 2;
            int da = Math.abs(a - ta);
            int dc = Math.abs(c - mid);
            if (da > 1 || dc > 1) {
                return Integer.MIN_VALUE;
            }
            boolean centre = da == 0 && dc == 0;
            if (k <= peak + 3) {
                if (k < 2) {
                    return Integer.MIN_VALUE;
                }
                if (centre) {
                    return GLOW;
                }
                if (da == 1 && dc == 1) {
                    return POST;
                }
                return k == peak + 2 ? WINDOW : WALL;
            }
            if (k == peak + 4) {
                if (centre) {
                    return GLOW;
                }
                if (dc == 1) {
                    return roofStair(towardsCross(c < mid));
                }
                return roofStair(towardsAlong(a < ta));
            }
            if (!centre) {
                return NONE;
            }
            return k == peak + 5 ? ridge() : k == peak + 6 ? CHAIN : k == peak + 7 ? LANTERN : NONE;
        }

        /** A square tower: stone shaft with slit windows, a jettied timber storey, a pointed roof and a spire. */
        private int tower(int a, int c, int u, int n) {
            int e = Math.min(c, n - 1 - c);
            int f = Math.min(a, n - 1 - a);
            int i = Math.min(e, f);                 // 0 on the shaft's wall, -1 on the jetty's ring
            if (u == 0) {
                return i >= 0 ? STONE : NONE;
            }
            if (u <= h1) {
                if (i < 0) {
                    return NONE;
                }
                if (i > 0) {
                    return GLOW;
                }
                if (e == 0 && f == 0) {
                    return WALL2;
                }
                int p = e == 0 ? a : c;
                if (p == n / 2 && (u % 4 == 2 || u % 4 == 3)) {
                    return WINDOW;
                }
                return u % 4 == 0 ? WALL2 : STONE;
            }
            int top = h1 + 1;
            boolean corner = e == -1 && f == -1;
            if (u == top) {
                if (i == -1) {
                    return corner ? POST : e == -1 ? BEAM_X : BEAM_Z;
                }
                return STONE;
            }
            if (u <= top + h2) {
                if (i > -1) {
                    return GLOW;
                }
                int p = (e == -1 ? a : c) + 1;
                if (corner || p % 2 == 1) {
                    return POST;
                }
                return u == top + 2 ? WINDOW : WALL;
            }
            int k = u - top - h2 - 1;
            int ring = i + 1;
            int centre = (n + 1) / 2;
            if (k < centre) {
                if (ring == k) {
                    if (e <= f) {
                        return roofStair(towardsCross(c < n - 1 - c));
                    }
                    return roofStair(towardsAlong(a < n - 1 - a));
                }
                return ring > k ? GLOW : NONE;
            }
            if (ring != centre) {
                return NONE;
            }
            int over = k - centre;
            return over == 0 ? ridge() : over <= 2 ? POST : over == 3 ? CHAIN : over == 4 ? LANTERN : NONE;
        }
    }

    /** Windows along a wall of {@code n} cells: never in or beside a corner. */
    private static boolean window(int p, int n) {
        if (p < 2 || p > n - 3) {
            return false;
        }
        return n % 2 == 1 ? p % 2 == 0 : p == 2 || p == n - 3;
    }

    /** The upright timbers of a half-timbered wall, between the windows. */
    private static boolean frame(int p, int n) {
        return n % 2 == 1 ? p % 2 == 1 : p == 1 || p == n - 2;
    }

    /** The house whose lot (body and eaves) holds this column, or null. */
    static House at(int x, int z, boolean under) {
        House h = house(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL), under);
        if (h != null && x >= h.x0 - 1 && x <= h.x1 + 1 && z >= h.z0 - 1 && z <= h.z1 + 1) {
            return h;
        }
        return null;
    }

    private static House house(int gx, int gz, boolean under) {
        long h = LullShape.Noise.hash(gx, gz, under ? 223 : 211);
        if ((h & 0xff) > (under ? 176 : 196)) {
            return null;
        }
        int pick = (int) ((h >>> 8) % 100);
        int kind = pick < 16 ? COTTAGE : pick < 60 ? HOUSE : pick < 82 ? TOWER : HALL;
        boolean alongX = ((h >>> 16) & 1) == 0;
        int len;
        int cross;
        int h1;
        int h2;
        switch (kind) {
            case COTTAGE -> {
                len = 7;
                cross = 5;
                h1 = 3;
                h2 = 0;
            }
            case HOUSE -> {
                len = 7 + 2 * (int) ((h >>> 20) % 3);
                cross = 5 + (int) ((h >>> 24) % 3);
                h1 = 3 + (int) ((h >>> 26) & 1);
                h2 = 3;
            }
            case TOWER -> {
                len = 5;
                cross = 5;
                h1 = 8 + (int) ((h >>> 20) % 7);
                h2 = 3;
                alongX = true;
            }
            default -> {
                len = 11 + 2 * (int) ((h >>> 20) & 1);
                cross = 7;
                h1 = 5;
                h2 = 0;
            }
        }
        int w = alongX ? len : cross;
        int d = alongX ? cross : len;
        int x0 = gx * CELL + 1 + (int) (((h >>> 28) & 0xff) / 256.0 * (CELL - 1 - w));
        int z0 = gz * CELL + 1 + (int) (((h >>> 36) & 0xff) / 256.0 * (CELL - 1 - d));
        int x1 = x0 + w - 1;
        int z1 = z0 + d - 1;
        int roof = (h >>> 44) % 5 < 3 ? 0 : 1;
        int depth;
        if (kind == TOWER) {
            depth = h1 + 1 + h2 + (len + 1) / 2 + 5;
        } else {
            int walls = h1 + (h2 > 0 ? 1 + h2 : 0);
            int peak = cross % 2 == 1 ? (cross - 1) / 2 + 1 : cross / 2;
            depth = walls + 1 + peak + (kind == HALL ? 7 : 2);
        }
        // The nearest and the farthest corner from the sphere's axis (with the eaves).
        double near = Double.MAX_VALUE;
        double far = 0.0;
        for (int cx : new int[]{x0 - 1, x1 + 2}) {
            for (int cz : new int[]{z0 - 1, z1 + 2}) {
                double r = Math.hypot(cx - LullShape.CX, cz - LullShape.CZ);
                near = Math.min(near, r);
                far = Math.max(far, r);
            }
        }
        double mx = (x0 + x1 + 1) / 2.0 - LullShape.CX;
        double mz = (z0 + z1 + 1) / 2.0 - LullShape.CZ;
        near = Math.min(near, Math.hypot(mx, mz) - Math.max(w, d) / 2.0);
        int drop = (int) ((h >>> 48) % (under ? 8 : 13));
        int floorY;
        int lowest;
        if (under) {
            // Clear of the hole, the lift and the Kernring; inside the shell.
            if (near < 32.0 || far > 98.0) {
                return null;
            }
            floorY = UNDER_CEILING - 1 - drop;
            lowest = UNDER_LOWEST;
        } else {
            // Clear of the spire over the hole, and of the low edge of the dome.
            if (near < 14.0 || far > 82.0) {
                return null;
            }
            double domeLow = LullShape.CY + Math.sqrt(Math.max(0.0, (double) LullShape.R_IN * LullShape.R_IN - far * far));
            floorY = (int) Math.floor(domeLow) - 2 - drop;
            lowest = HEAVEN_LOWEST;
        }
        if (floorY - depth < lowest) {
            floorY += Math.min(drop, lowest - (floorY - depth));
        }
        if (floorY - depth < lowest) {
            return null;
        }
        return new House(x0, z0, x1, z1, floorY, kind, h1, h2, alongX, roof, h, depth);
    }

    /**
     * The city's cell: the house itself at and under its floor row, and over it the rock it is built on, up to
     * whatever it hangs from (the caller stops at the dome or the slab). {@code base} is the city's first code.
     */
    static short cell(House h, int x, int y, int z, short base) {
        if (y > h.floorY) {
            int e = Math.min(Math.min(x - h.x0, h.x1 - x), Math.min(z - h.z0, h.z1 - z));
            int up = y - h.floorY;
            // A broad foot right over the floor, then a stalk that keeps one block in from the walls.
            if (e >= (up <= 2 ? 0 : 1)) {
                return LullShape.Code.DRIP;
            }
            return LullShape.Code.AIR;
        }
        int part = h.part(x, y, z);
        if (part >= 0) {
            return (short) (base + part);
        }
        return part == CHAIN ? LullShape.Code.CHAIN : part == LANTERN ? LullShape.Code.LANTERN : LullShape.Code.AIR;
    }
}
