package de.aetherion.items.hud;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * The minimap inside the compass: painted maps of places our own generators build, cut into 8 px tiles that are
 * glyphs of the pack font {@code aetherion:map} ({@code tools/gen_minimap.py} writes the sheets, the font and
 * {@code minimaps.json}, which this class reads).
 *
 * <p>The HUD writes the tiles round the player into the carrier title; the text shader turns them about the
 * compass's middle, so the map turns with the player's view. A place has one sheet per band of heights (the
 * town from above, a floor plan per station of the mine). A sheet names a world and a few blocks that prove the
 * place stands there: every server has a world called {@code world}, only one holds the Mining Isle.
 */
public final class MiniMap {

    /** Art px from the compass's middle to the edge of the map's window (gen_carrier.py MAP_R). */
    static final int WINDOW = 18;
    /**
     * Tiles may reach under the compass ring but not past it. The ring's texels are solid to 31.6 px from the
     * middle, so every point within 30.9 px is covered whatever the screen scale; a tile that touches the window
     * (18.7 px) ends at 30.1 px at most.
     */
    private static final double RING_OUT = 30.9;
    private static final long PROBE_RETRY_MS = 5_000L;

    private record Probe(int x, int y, int z, Material block) {
    }

    /** One painted sheet: where it lies in the world, the heights it is for, which of its tiles exist. */
    record Sheet(String id, String world, int x0, int z0, int yMin, int yMax, int cols, int rows, int glyphBase,
                 BitSet tiles, List<Probe> probes, int scale) {

        /** Sheets of one island: {@code main_nw} and {@code main_se} share the name before the last underscore. */
        boolean sameGround(Sheet other) {
            int a = id.lastIndexOf('_');
            int b = other.id.lastIndexOf('_');
            return a > 0 && b > 0 && yMin == other.yMin && yMax == other.yMax
                    && id.substring(0, a).equals(other.id.substring(0, b));
        }

        boolean covers(Location at, int tile) {
            int y = at.getBlockY();
            if (y < yMin || y >= yMax) {
                return false;
            }
            double reach = WINDOW * scale;
            return at.getX() >= x0 - reach && at.getX() < x0 + cols * tile * scale + reach
                    && at.getZ() >= z0 - reach && at.getZ() < z0 + rows * tile * scale + reach;
        }
    }

    /** A tile to draw: its glyph and where its left top lies in the compass (art px, before the turn). */
    record Tile(int glyph, int x, int y) {
    }

    /**
     * The swatches a plan is laid out of (gen_minimap.py SWATCH_BASE, slot 63 of the map font): paint {@code p} at
     * size {@code s} px (1..8) is {@code SWATCH_BASE + 8 p + s - 1}, a plain square in that paint's colour.
     */
    static final int SWATCH_BASE = 0x10FC00;
    static final int SWATCH_SIZES = 8;
    /** A mark is never smaller than this, however small its box. */
    private static final int MARK_MIN = 2;
    /** At most this many swatches go into one picture (a plan is a handful of rooms: about 40). */
    private static final int SWATCH_MAX = 220;

    /** A swatch to draw: its glyph and size, where its left top lies in the compass (art px, before the turn). */
    record Swatch(int glyph, int size, int x, int y, int layer) {
    }

    static int swatch(de.aetherion.core.api.HudMap.Paint paint, int size) {
        return SWATCH_BASE + SWATCH_SIZES * paint.ordinal() + Math.max(1, Math.min(SWATCH_SIZES, size)) - 1;
    }

    /**
     * The swatches of a plan that show in the compass's window for a player at ({@code px}, {@code pz}): paths
     * first, then the rooms, then the marks, each layer row by row (a row is one run of text). A box lies on the
     * plan's own grid of pixels, so its size never changes while the player walks; the player's own pixel lies at
     * the compass's middle, as on a painted sheet. A box wider than a swatch is laid out of overlapping squares.
     */
    static List<Swatch> plan(de.aetherion.core.api.HudMap.Plan plan, double px, double pz, int centre) {
        int s = Math.max(1, plan.blocksPerPx());
        int mx = Math.floorDiv((int) Math.floor(px), s);
        int mz = Math.floorDiv((int) Math.floor(pz), s);
        List<Swatch> out = new ArrayList<>();
        for (de.aetherion.core.api.HudMap.Box box : plan.boxes()) {
            if (box == null || box.paint() == null) {
                continue;
            }
            int left = Math.floorDiv((int) Math.floor(box.minX()), s) - mx;
            int right = Math.floorDiv((int) Math.floor(box.maxX()), s) - mx;
            int top = Math.floorDiv((int) Math.floor(box.minZ()), s) - mz;
            int bottom = Math.floorDiv((int) Math.floor(box.maxZ()), s) - mz;
            int min = box.paint() == de.aetherion.core.api.HudMap.Paint.MARK ? MARK_MIN : 1;
            if (right - left < min) {
                left = Math.floorDiv(left + right - min + 1, 2);
                right = left + min;
            }
            if (bottom - top < min) {
                top = Math.floorDiv(top + bottom - min + 1, 2);
                bottom = top + min;
            }
            double nearX = left > 0 ? left : right < 0 ? -right : 0;
            double nearY = top > 0 ? top : bottom < 0 ? -bottom : 0;
            if (Math.hypot(nearX, nearY) >= WINDOW + 0.75) {
                continue;
            }
            int q = Math.min(SWATCH_SIZES, Math.min(right - left, bottom - top));
            int glyph = swatch(box.paint(), q);
            int layer = box.paint().layer();
            for (int y = top; ; y += q) {
                int ty = Math.min(y, bottom - q);
                for (int x = left; ; x += q) {
                    int tx = Math.min(x, right - q);
                    if (shows(tx, ty, q)) {
                        out.add(new Swatch(glyph, q, centre + tx, centre + ty, layer));
                    }
                    if (tx >= right - q) {
                        break;
                    }
                }
                if (ty >= bottom - q) {
                    break;
                }
            }
        }
        out.sort(java.util.Comparator.comparingInt(Swatch::layer).thenComparingInt(Swatch::y)
                .thenComparingInt(Swatch::x));
        return out.size() > SWATCH_MAX ? out.subList(0, SWATCH_MAX) : out;
    }

    private final List<Sheet> sheets = new ArrayList<>();
    private final Map<String, Boolean> proven = new ConcurrentHashMap<>();
    private final Map<String, Long> probedAt = new ConcurrentHashMap<>();
    private int scale = 2;
    private int tile = 8;

    public MiniMap() {
    }

    /** Reads {@code minimaps.json}; a missing or broken file leaves the compass without maps. */
    public static MiniMap load(InputStream in, Logger log) {
        MiniMap map = new MiniMap();
        if (in == null) {
            return map;
        }
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject root = new Gson().fromJson(reader, JsonObject.class);
            map.scale = Math.max(1, root.get("scale").getAsInt());
            map.tile = Math.max(1, root.get("tile").getAsInt());
            int base = root.get("base").getAsInt();
            int slotSize = root.get("slotSize").getAsInt();
            for (JsonElement element : root.getAsJsonArray("maps")) {
                JsonObject m = element.getAsJsonObject();
                String bits = m.get("tiles").getAsString();
                BitSet tiles = new BitSet(bits.length());
                for (int i = 0; i < bits.length(); i++) {
                    tiles.set(i, bits.charAt(i) == '1');
                }
                List<Probe> probes = new ArrayList<>();
                JsonArray list = m.getAsJsonArray("probe");
                if (list != null) {
                    for (JsonElement p : list) {
                        JsonObject o = p.getAsJsonObject();
                        String name = o.get("block").getAsString();
                        Material block = Material.matchMaterial(name.replace("minecraft:", "").toUpperCase(Locale.ROOT));
                        if (block != null) {
                            probes.add(new Probe(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt(), block));
                        }
                    }
                }
                map.sheets.add(new Sheet(m.get("id").getAsString(), m.get("world").getAsString(),
                        m.get("x0").getAsInt(), m.get("z0").getAsInt(), m.get("yMin").getAsInt(), m.get("yMax").getAsInt(),
                        m.get("cols").getAsInt(), m.get("rows").getAsInt(), base + slotSize * m.get("slot").getAsInt(),
                        tiles, List.copyOf(probes),
                        // a sheet may have its own scale (the Undercroft: 1 block a px, a room is small)
                        m.has("scale") ? Math.max(1, m.get("scale").getAsInt()) : map.scale));
            }
        } catch (Exception e) {
            map.sheets.clear();
            if (log != null) {
                log.warning("minimaps.json could not be read, the compass shows no map: " + e);
            }
        }
        return map;
    }

    int sheetCount() {
        return sheets.size();
    }

    /** The sheet with this id, or null (tests). */
    Sheet sheet(String id) {
        for (Sheet sheet : sheets) {
            if (sheet.id().equals(id)) {
                return sheet;
            }
        }
        return null;
    }

    /**
     * The sheet for where this player stands, or null: no painted map here. A sheet with ground painted under the
     * player beats one without (the main island's main_ne reaches over the Foraging Isle's west edge, 2026-12-17).
     */
    Sheet sheetAt(Location at) {
        World world = at.getWorld();
        if (world == null || sheets.isEmpty()) {
            return null;
        }
        String name = world.getName();
        Sheet best = null;
        boolean bestPainted = false;
        for (Sheet sheet : sheets) {
            if (!sheet.world().equals(name) || !sheet.covers(at, tile) || !stands(world, sheet)) {
                continue;
            }
            boolean painted = painted(sheet, at);
            if (best == null || (painted && !bestPainted)) {
                best = sheet;
                bestPainted = painted;
            } else if (painted == bestPainted && best.sameGround(sheet) && depth(sheet, at) > depth(best, at)) {
                // a large island is several overlapping sheets: the one he stands deepest inside, so the picture
                // changes hands far from any edge and not at every seam
                best = sheet;
            }
        }
        return best;
    }

    /** True when the sheet has a tile under this spot (a tile exists where its 16 x 16 blocks hold any ground). */
    boolean painted(Sheet sheet, Location at) {
        int size = tile * sheet.scale();
        int col = (int) Math.floor((at.getX() - sheet.x0()) / size);
        int row = (int) Math.floor((at.getZ() - sheet.z0()) / size);
        return col >= 0 && row >= 0 && col < sheet.cols() && row < sheet.rows()
                && sheet.tiles().get(row * sheet.cols() + col);
    }

    /** Blocks from this spot to the sheet's nearest edge (negative outside). */
    private double depth(Sheet sheet, Location at) {
        double w = sheet.cols() * tile * sheet.scale();
        double h = sheet.rows() * tile * sheet.scale();
        double x = at.getX() - sheet.x0();
        double z = at.getZ() - sheet.z0();
        return Math.min(Math.min(x, w - x), Math.min(z, h - z));
    }

    /**
     * True once one of the sheet's proof blocks was seen in a loaded chunk; false for good once one was seen to be
     * something else. Chunks are never loaded for this: until one is in memory the answer stays open.
     */
    private boolean stands(World world, Sheet sheet) {
        if (sheet.probes().isEmpty()) {
            return true;
        }
        String key = world.getName() + '/' + sheet.id();
        Boolean known = proven.get(key);
        if (known != null) {
            return known;
        }
        long now = System.currentTimeMillis();
        Long last = probedAt.get(key);
        if (last != null && now - last < PROBE_RETRY_MS) {
            return false;
        }
        probedAt.put(key, now);
        for (Probe probe : sheet.probes()) {
            if (!world.isChunkLoaded(probe.x() >> 4, probe.z() >> 4)) {
                continue;
            }
            boolean match = world.getBlockAt(probe.x(), probe.y(), probe.z()).getType() == probe.block();
            proven.put(key, match);
            return match;
        }
        return false;
    }

    /**
     * The tiles of {@code sheet} that show in the compass's window for a player at ({@code px}, {@code pz}), row by
     * row. The player's own map pixel lies at the compass's middle.
     */
    List<Tile> tiles(Sheet sheet, double px, double pz, int centre) {
        int mx = (int) Math.floor((px - sheet.x0()) / sheet.scale());
        int mz = (int) Math.floor((pz - sheet.z0()) / sheet.scale());
        int reach = WINDOW / tile + 2;
        int col0 = Math.floorDiv(mx, tile);
        int row0 = Math.floorDiv(mz, tile);
        List<Tile> out = new ArrayList<>();
        for (int row = Math.max(0, row0 - reach); row <= Math.min(sheet.rows() - 1, row0 + reach); row++) {
            for (int col = Math.max(0, col0 - reach); col <= Math.min(sheet.cols() - 1, col0 + reach); col++) {
                int index = row * sheet.cols() + col;
                if (!sheet.tiles().get(index)) {
                    continue;
                }
                // the tile's box about the middle (0, 0)
                int left = col * tile - mx;
                int top = row * tile - mz;
                if (!shows(left, top, tile)) {
                    continue;
                }
                out.add(new Tile(sheet.glyphBase() + index, centre + left, centre + top));
            }
        }
        return out;
    }

    /** A tile shows when it reaches into the window and no corner of it leaves the ring. */
    static boolean shows(int left, int top, int size) {
        int right = left + size;
        int bottom = top + size;
        double far = Math.hypot(Math.max(Math.abs(left), Math.abs(right)), Math.max(Math.abs(top), Math.abs(bottom)));
        if (far > RING_OUT) {
            return false;
        }
        double nearX = left > 0 ? left : right < 0 ? -right : 0;
        double nearY = top > 0 ? top : bottom < 0 ? -bottom : 0;
        return Math.hypot(nearX, nearY) < WINDOW + 0.75;
    }
}
