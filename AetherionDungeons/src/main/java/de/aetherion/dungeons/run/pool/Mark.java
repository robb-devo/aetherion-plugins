package de.aetherion.dungeons.run.pool;

import java.util.Map;

/**
 * A named spot of a template (pool.yml {@code marks}). The numbers are kept as written: a whole number names a
 * cell (its middle is the spot), a number with a fraction a point. Forms: {@code [x, z]}, {@code [x, y, z]},
 * {@code [x, y, z, yaw]} and the box {@code [x1, y1, z1, x2, y2, z2]}; y on the floor scale (1 = on the floor).
 * {@code more} carries what an entry of the form {@code {at: [...], cache: [...]}} names beside its place.
 */
public record Mark(double[] at, boolean[] whole, Map<String, Mark> more) {

    public int length() {
        return at.length;
    }

    public boolean box() {
        return at.length == 6;
    }

    private double mid(int index) {
        return whole[index] ? at[index] + 0.5 : at[index];
    }

    /** x of the spot, continuous. */
    public double x() {
        return mid(0);
    }

    /** y on the floor scale; a two-number mark stands on the floor. */
    public double y() {
        return at.length == 2 ? 1.0 : at[1];
    }

    public double z() {
        return at.length == 2 ? mid(1) : mid(2);
    }

    public boolean hasYaw() {
        return at.length == 4;
    }

    public float yaw() {
        return at.length == 4 ? (float) at[3] : 0f;
    }

    public Mark more(String key) {
        return more == null ? null : more.get(key);
    }

    /** The spot after the room was turned: {x, y, z, yaw}. */
    public double[] turned(int size, int quarterTurns) {
        double[] xz = Turn.point(size, quarterTurns, x(), z());
        return new double[] {xz[0], y(), xz[1], Turn.yaw(yaw(), quarterTurns)};
    }

    /** A box mark's cells after the turn: {minX, minY, minZ, maxX, maxY, maxZ}, all inclusive. */
    public int[] turnedBox(int size, int quarterTurns) {
        if (!box()) {
            throw new IllegalStateException("not a box mark");
        }
        int[] a = Turn.cell(size, quarterTurns, (int) Math.floor(at[0]), (int) Math.floor(at[2]));
        int[] b = Turn.cell(size, quarterTurns, (int) Math.floor(at[3]), (int) Math.floor(at[5]));
        return new int[] {
                Math.min(a[0], b[0]), (int) Math.floor(Math.min(at[1], at[4])), Math.min(a[1], b[1]),
                Math.max(a[0], b[0]), (int) Math.floor(Math.max(at[1], at[4])), Math.max(a[1], b[1])};
    }

    /** The cell of the spot after the turn: {x, y, z}. */
    public int[] turnedCell(int size, int quarterTurns) {
        double[] spot = turned(size, quarterTurns);
        return new int[] {(int) Math.floor(spot[0]), (int) Math.floor(spot[1]), (int) Math.floor(spot[2])};
    }
}
