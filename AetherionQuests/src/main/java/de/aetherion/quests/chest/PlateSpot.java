package de.aetherion.quests.chest;

import java.util.ArrayList;
import java.util.List;

/**
 * Where an exploration chest's name plate hangs, so that it is always seen whole (round islewalk; Robb, 2026-12-18:
 * "nur aufpassen, das auch immer das hologramm von denen wirklich sauber sichtbar ist"). Hidden chests stand in
 * small houses, under bushes and in low caves now, where the plate's usual place over the chest can be leaves, a
 * beam or the cave's roof. The plate tries its places in order of how good they look and takes the first one whose
 * box lies wholly in open air; it never hangs inside leaves or rock.
 *
 * <p>The frame is the chest's own: {@code side} along its width (local +X), {@code up} from its floor, {@code out}
 * toward its front (local +Z). Cells are counted the same way, the chest's own cell at (0, 0, 0). Pure, so the tests
 * can try it on made-up surroundings.
 */
public final class PlateSpot {

    private PlateSpot() {
    }

    /** How open a cell is. */
    public enum Room {
        /** Nothing there (air, a light block). */
        AIR,
        /** Small, passable odds and ends (grass, a flower, a snow layer): fine at the plate's feet, not at its face. */
        THIN,
        /** Anything the plate would vanish into: rock, wood, leaves, glass, water. */
        SOLID
    }

    /** What stands in a cell of the chest's frame. */
    @FunctionalInterface
    public interface Cells {
        Room at(int side, int up, int out);
    }

    /** The plate's middle in the chest's frame and its size (0.8 is the plate's usual size). */
    public record Pose(float side, float up, float out, float scale) {

        /** The lettering's size for a plate of this size (0.46 on the usual plate). */
        public float textScale() {
            return 0.46f * scale / 0.8f;
        }
    }

    /** The usual place: over the chest, at its usual size. */
    public static final Pose OVER = new Pose(0f, 1.95f, 0f, 0.8f);

    /*
     * The plate's box at scale 1 (pack model world/chest_plate: x -8.6..24.6, y 0..14.4 px; an item display shows the
     * model's 16 px cube centred on its spot): 1.0375 to each side, 0.5 below its spot and 0.4 above, thin.
     */
    static final double HALF_WIDTH = 16.6 / 16.0;
    static final double BELOW = 0.5;
    static final double ABOVE = 0.4;
    static final double HALF_DEPTH = 0.06;
    /** A box that only touches a cell's face does not count as being in it. */
    private static final double EPS = 0.02;

    /** In order of preference: the first one with its box in open air wins. */
    static final List<Pose> PLACES = List.of(
            OVER,
            // a wall or a post beside the chest: the plate moves off it, still over the chest
            new Pose(0.34f, 1.95f, 0f, 0.8f),
            new Pose(-0.34f, 1.95f, 0f, 0.8f),
            // a narrow niche: a smaller plate that fits over the chest's own cell
            new Pose(0f, 1.95f, 0f, 0.48f),
            // a low roof (only one free cell over the chest): smaller, just under the roof
            new Pose(0f, 1.62f, 0f, 0.6f),
            new Pose(0f, 1.6f, 0f, 0.48f),
            // a bush or a roof right over the chest: in front of it, lower, where the player stands to open it
            new Pose(0f, 1.25f, 0.95f, 0.6f),
            new Pose(0f, 1.22f, 0.95f, 0.48f),
            // the last open spot: low, in front of the chest; its lid stays in sight over the plate
            new Pose(0f, 0.62f, 1.05f, 0.48f));

    /** The best place for the plate among {@link #PLACES}; with none wholly free, the one that is least in the way. */
    public static Pose choose(Cells cells) {
        if (cells == null) {
            return OVER;
        }
        Pose best = OVER;
        int bestCost = Integer.MAX_VALUE;
        for (Pose pose : PLACES) {
            int cost = cost(pose, cells);
            if (cost == 0) {
                return pose;
            }
            if (cost < bestCost) {
                bestCost = cost;
                best = pose;
            }
        }
        return best;
    }

    /**
     * How much is in the way of a plate at {@code pose}: 0 when every cell its box reaches is free. A cell over the
     * floor row must be air; in the floor row (only the places in front reach it) small passable things may stand.
     */
    static int cost(Pose pose, Cells cells) {
        int cost = 0;
        for (int[] c : cellsOf(pose)) {
            Room room = cells.at(c[0], c[1], c[2]);
            if (room == null || room == Room.AIR) {
                continue;
            }
            if (c[1] <= 0) {
                cost += room == Room.SOLID ? 4 : 0;
            } else {
                cost += room == Room.SOLID ? 4 : 1;
            }
        }
        return cost;
    }

    /** The cells a plate at {@code pose} reaches into, {side, up, out} each, never the chest's own cell. */
    static List<int[]> cellsOf(Pose pose) {
        double s = pose.scale();
        double x0 = pose.side() - HALF_WIDTH * s;
        double x1 = pose.side() + HALF_WIDTH * s;
        double y0 = pose.up() - BELOW * s;
        double y1 = pose.up() + ABOVE * s;
        double z0 = pose.out() - HALF_DEPTH;
        double z1 = pose.out() + HALF_DEPTH;
        List<int[]> out = new ArrayList<>();
        // side and out cells are centred on whole numbers (the chest stands in the middle of its cell), up cells start
        // at whole numbers (the chest's floor is 0)
        for (int cx = (int) Math.floor(x0 + 0.5 + EPS); cx <= (int) Math.floor(x1 + 0.5 - EPS); cx++) {
            for (int cy = (int) Math.floor(y0 + EPS); cy <= (int) Math.floor(y1 - EPS); cy++) {
                for (int cz = (int) Math.floor(z0 + 0.5 + EPS); cz <= (int) Math.floor(z1 + 0.5 - EPS); cz++) {
                    if (cx == 0 && cy == 0 && cz == 0) {
                        continue;
                    }
                    out.add(new int[] {cx, cy, cz});
                }
            }
        }
        return out;
    }
}
