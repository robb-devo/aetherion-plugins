package de.aetherion.dungeons.run.pool;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The quarter turn of CONTRACTS.md in one place: north -> east. A point (x, z) of a template of size S goes to
 * (S - z, x) per turn, a cell to (S - 1 - z, x), a yaw gains 90, a block state turns as
 * {@code StructureRotation.CLOCKWISE_90} does. Pure maths, tested without a server.
 */
public final class Turn {

    private static final List<String> HORIZONTAL = List.of("north", "east", "south", "west");

    private Turn() {
    }

    public static int norm(int quarterTurns) {
        return Math.floorMod(quarterTurns, 4);
    }

    /** The turned cell {x, z}. */
    public static int[] cell(int size, int quarterTurns, int x, int z) {
        for (int i = norm(quarterTurns); i > 0; i--) {
            int nx = size - 1 - z;
            z = x;
            x = nx;
        }
        return new int[] {x, z};
    }

    /** The turned point {x, z} (continuous: cell (0, 0) spans 0..1). */
    public static double[] point(int size, int quarterTurns, double x, double z) {
        for (int i = norm(quarterTurns); i > 0; i--) {
            double nx = size - z;
            z = x;
            x = nx;
        }
        return new double[] {x, z};
    }

    public static float yaw(float yaw, int quarterTurns) {
        float out = (yaw + 90f * norm(quarterTurns)) % 360f;
        return out < 0f ? out + 360f : out;
    }

    /** The turns that bring a door on {@code from} to {@code to}. */
    public static int turnsFor(Side from, Side to) {
        return norm(to.ordinal() - from.ordinal());
    }

    /** A direction name turned ({@code north} -> {@code east}); anything else comes back as it is. */
    public static String direction(String name, int quarterTurns) {
        int at = HORIZONTAL.indexOf(name);
        return at < 0 ? name : HORIZONTAL.get((at + norm(quarterTurns)) % 4);
    }

    /**
     * A block state string ({@code minecraft:tuff_brick_stairs[facing=north,half=bottom]}) turned: {@code facing},
     * {@code axis}, {@code rotation} (16 steps) and the four side properties of walls, bars, panes and fences.
     */
    public static String state(String state, int quarterTurns) {
        int r = norm(quarterTurns);
        int open = state.indexOf('[');
        if (r == 0 || open < 0) {
            return state;
        }
        String name = state.substring(0, open);
        Map<String, String> in = properties(state.substring(open + 1, state.length() - 1));
        Map<String, String> out = new TreeMap<>(in);
        String facing = in.get("facing");
        if (facing != null) {
            out.put("facing", direction(facing, r));
        }
        String axis = in.get("axis");
        if (axis != null && r % 2 == 1 && !axis.equals("y")) {
            out.put("axis", axis.equals("x") ? "z" : "x");
        }
        String rotation = in.get("rotation");
        if (rotation != null) {
            out.put("rotation", Integer.toString(Math.floorMod(Integer.parseInt(rotation) + 4 * r, 16)));
        }
        boolean sides = false;
        for (String side : HORIZONTAL) {
            if (in.containsKey(side)) {
                out.remove(side);
                sides = true;
            }
        }
        if (sides) {
            for (String side : HORIZONTAL) {
                String value = in.get(side);
                if (value != null) {
                    out.put(direction(side, r), value);
                }
            }
        }
        List<String> parts = new ArrayList<>(out.size());
        out.forEach((key, value) -> parts.add(key + "=" + value));
        return name + "[" + String.join(",", parts) + "]";
    }

    private static Map<String, String> properties(String inner) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String pair : inner.split(",")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                out.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
            }
        }
        return out;
    }
}
