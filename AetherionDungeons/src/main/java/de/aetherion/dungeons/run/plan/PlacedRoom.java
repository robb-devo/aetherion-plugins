package de.aetherion.dungeons.run.plan;

import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Side;
import de.aetherion.dungeons.run.pool.Turn;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A room of the pool put into a run: turned by {@code rot} quarter turns, its middle cell at (cx, cz) of the run's
 * own flat grid (the lobby's middle is the origin). {@code used} says what lies behind each door in use.
 */
public final class PlacedRoom {

    /** What a used door leads to. */
    public enum Use { IN, OUT, BRANCH }

    public final int index;
    public final RoomDef room;
    public final int rot;
    public final int cx;
    public final int cz;
    public final Role role;
    public final Map<Side, Use> used = new EnumMap<>(Side.class);

    PlacedRoom(int index, RoomDef room, int rot, int cx, int cz, Role role) {
        this.index = index;
        this.room = room;
        this.rot = Turn.norm(rot);
        this.cx = cx;
        this.cz = cz;
        this.role = role;
    }

    public int half() {
        return room.size / 2;
    }

    public int minX() {
        return cx - half();
    }

    public int minZ() {
        return cz - half();
    }

    public int maxX() {
        return cx + half();
    }

    public int maxZ() {
        return cz + half();
    }

    /** The sides the room's doors are on after its turn. */
    public List<Side> doors() {
        List<Side> out = new ArrayList<>(room.doors.size());
        for (Side side : room.doors) {
            out.add(side.turned(rot));
        }
        return out;
    }

    /** The template's side that lies on this side of the placed room. */
    public Side local(Side worldSide) {
        return worldSide.turned(-rot);
    }

    /** The side the party comes in through; null for the lobby. */
    public Side entry() {
        for (Map.Entry<Side, Use> entry : used.entrySet()) {
            if (entry.getValue() == Use.IN) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** A template cell on the run's grid: {x, z}. */
    public int[] cell(int x, int z) {
        int[] turned = Turn.cell(room.size, rot, x, z);
        return new int[] {minX() + turned[0], minZ() + turned[1]};
    }

    /** A template point on the run's grid: {x, z}. */
    public double[] point(double x, double z) {
        double[] turned = Turn.point(room.size, rot, x, z);
        return new double[] {minX() + turned[0], minZ() + turned[1]};
    }

    /** A mark on the run's grid: {x, y, z, yaw}, y still on the floor scale. */
    public double[] spot(Mark mark) {
        double[] turned = mark.turned(room.size, rot);
        return new double[] {minX() + turned[0], turned[1], minZ() + turned[2], turned[3]};
    }

    /** A box mark on the run's grid: {minX, minY, minZ, maxX, maxY, maxZ}, inclusive cells. */
    public int[] box(Mark mark) {
        int[] turned = mark.turnedBox(room.size, rot);
        return new int[] {minX() + turned[0], turned[1], minZ() + turned[2],
                minX() + turned[3], turned[4], minZ() + turned[5]};
    }

    /** True for a cell of the run's grid inside the room, {@code inset} cells away from its rim at least. */
    public boolean contains(double x, double z, int inset) {
        return x >= minX() + inset && x < maxX() + 1 - inset && z >= minZ() + inset && z < maxZ() + 1 - inset;
    }

    /** The middle of a door mouth on the run's grid, on the given plane counted inward: {x, z} (a point). */
    public double[] mouthMiddle(Side worldSide, double plane) {
        double h = half() - plane;
        return new double[] {cx + 0.5 + worldSide.dx * h, cz + 0.5 + worldSide.dz * h};
    }

    @Override
    public String toString() {
        return index + " " + role + " " + room.id + " turn " + rot + " at (" + cx + ", " + cz + ")";
    }
}
