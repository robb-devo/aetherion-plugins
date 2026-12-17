package de.aetherion.pit.hub;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.logging.Logger;

/**
 * The hub's painted map for the compass (2026-12-17, Robb: the compass's look "darf gerne das gleiche im Hub sein und
 * darf auch da gerne quasi die Map haben"). The hub has no AetherionItems, so this is the hub's copy of its
 * {@code MiniMap}, cut down to one world and its sheets: {@code tools/gen_minimap.py --hub} paints the island from a
 * survey of the live world into the pack font {@code aetherion:map} and writes the sheet's entry into
 * {@code hubmap.json} here (the same fields as in AetherionItems' {@code minimaps.json}, where the sheet stands
 * under a world name no game server has).
 */
final class HubMap {

    /** Art px from the compass's middle to the edge of the map's window (AetherionItems MiniMap.WINDOW). */
    static final int WINDOW = 18;
    /** Tiles may reach under the ring, never past it (AetherionItems MiniMap.RING_OUT). */
    private static final double RING_OUT = 30.9;

    record Sheet(String id, int x0, int z0, int yMin, int yMax, int cols, int rows, int glyphBase, BitSet tiles) {
    }

    /** A tile to draw: its glyph and where its left top lies in the compass (art px, before the turn). */
    record Tile(int glyph, int x, int y) {
    }

    private final List<Sheet> sheets = new ArrayList<>();
    private int scale = 2;
    private int tile = 8;

    /** Reads {@code hubmap.json}; a missing or broken file leaves the compass without a map. */
    static HubMap load(InputStream in, Logger log) {
        HubMap map = new HubMap();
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
                map.sheets.add(new Sheet(m.get("id").getAsString(), m.get("x0").getAsInt(), m.get("z0").getAsInt(),
                        m.get("yMin").getAsInt(), m.get("yMax").getAsInt(), m.get("cols").getAsInt(),
                        m.get("rows").getAsInt(), base + slotSize * m.get("slot").getAsInt(), tiles));
            }
        } catch (Exception e) {
            map.sheets.clear();
            if (log != null) {
                log.warning("hubmap.json could not be read, the hub compass shows no map: " + e);
            }
        }
        return map;
    }

    int sheetCount() {
        return sheets.size();
    }

    /** The sheet under (x, y, z), or null: no map here. */
    Sheet sheetAt(double x, double y, double z) {
        for (Sheet sheet : sheets) {
            if (y < sheet.yMin() || y >= sheet.yMax()) {
                continue;
            }
            double reach = WINDOW * scale;
            if (x >= sheet.x0() - reach && x < sheet.x0() + sheet.cols() * tile * scale + reach
                    && z >= sheet.z0() - reach && z < sheet.z0() + sheet.rows() * tile * scale + reach) {
                return sheet;
            }
        }
        return null;
    }

    /** The tiles of {@code sheet} in the window round (px, pz), row by row; the player's own pixel at the middle. */
    List<Tile> tiles(Sheet sheet, double px, double pz, int centre) {
        int mx = (int) Math.floor((px - sheet.x0()) / scale);
        int mz = (int) Math.floor((pz - sheet.z0()) / scale);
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
                int left = col * tile - mx;
                int top = row * tile - mz;
                if (shows(left, top, tile)) {
                    out.add(new Tile(sheet.glyphBase() + index, centre + left, centre + top));
                }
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
