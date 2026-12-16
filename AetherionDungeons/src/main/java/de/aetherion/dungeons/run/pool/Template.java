package de.aetherion.dungeons.run.pool;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A room's blocks: a vanilla structure NBT read into a palette of block state strings and a flat list of cells
 * (air is not in the file: the run world is empty). The list keeps the file's order, bottom layer first, so a
 * paste can stop anywhere and go on in the next tick.
 */
public final class Template {

    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    private final String[] palette;
    private final short[] xs;
    private final short[] ys;
    private final short[] zs;
    private final int[] states;

    private Template(int sizeX, int sizeY, int sizeZ, String[] palette, short[] xs, short[] ys, short[] zs, int[] states) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.palette = palette;
        this.xs = xs;
        this.ys = ys;
        this.zs = zs;
        this.states = states;
    }

    public int blocks() {
        return states.length;
    }

    public int x(int index) {
        return xs[index];
    }

    /** The template's own y: 0 is its lowest layer, the floor block row is {@code base}. */
    public int y(int index) {
        return ys[index];
    }

    public int z(int index) {
        return zs[index];
    }

    public int state(int index) {
        return states[index];
    }

    public int paletteSize() {
        return palette.length;
    }

    public String palette(int state) {
        return palette[state];
    }

    /** The palette turned by so many quarter turns, entry for entry. */
    public String[] turnedPalette(int quarterTurns) {
        String[] out = new String[palette.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = Turn.state(palette[i], quarterTurns);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public static Template read(InputStream in) throws IOException {
        Map<String, Object> root = Nbt.read(in);
        List<Object> size = list(root, "size");
        if (size.size() != 3) {
            throw new IOException("a template needs a size of three numbers");
        }
        int sx = ((Number) size.get(0)).intValue();
        int sy = ((Number) size.get(1)).intValue();
        int sz = ((Number) size.get(2)).intValue();
        List<Object> rawPalette = list(root, "palette");
        String[] palette = new String[rawPalette.size()];
        for (int i = 0; i < palette.length; i++) {
            Map<String, Object> entry = (Map<String, Object>) rawPalette.get(i);
            StringBuilder state = new StringBuilder(String.valueOf(entry.get("Name")));
            Object properties = entry.get("Properties");
            if (properties instanceof Map<?, ?> map && !map.isEmpty()) {
                Map<String, String> sorted = new TreeMap<>();
                map.forEach((key, value) -> sorted.put(String.valueOf(key), String.valueOf(value)));
                state.append('[');
                boolean first = true;
                for (Map.Entry<String, String> property : sorted.entrySet()) {
                    if (!first) {
                        state.append(',');
                    }
                    state.append(property.getKey()).append('=').append(property.getValue());
                    first = false;
                }
                state.append(']');
            }
            palette[i] = state.toString();
        }
        List<Object> blocks = list(root, "blocks");
        int count = blocks.size();
        short[] xs = new short[count];
        short[] ys = new short[count];
        short[] zs = new short[count];
        int[] states = new int[count];
        for (int i = 0; i < count; i++) {
            Map<String, Object> block = (Map<String, Object>) blocks.get(i);
            List<Object> pos = (List<Object>) block.get("pos");
            int x = ((Number) pos.get(0)).intValue();
            int y = ((Number) pos.get(1)).intValue();
            int z = ((Number) pos.get(2)).intValue();
            int state = ((Number) block.get("state")).intValue();
            if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz || state < 0 || state >= palette.length) {
                throw new IOException("block " + i + " lies outside the template or its palette");
            }
            xs[i] = (short) x;
            ys[i] = (short) y;
            zs[i] = (short) z;
            states[i] = state;
        }
        return new Template(sx, sy, sz, palette, xs, ys, zs, states);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Map<String, Object> root, String key) throws IOException {
        Object value = root.get(key);
        if (!(value instanceof List<?>)) {
            throw new IOException("a template needs '" + key + "'");
        }
        return (List<Object>) value;
    }
}
