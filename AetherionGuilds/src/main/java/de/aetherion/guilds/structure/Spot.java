package de.aetherion.guilds.structure;

import org.bukkit.block.BlockFace;

import java.util.List;

/**
 * A suggested place for one part of the first production line, drawn as a faint frame on the ground while that
 * part is in the Build Tool. Only a suggestion: nothing is reserved or enforced, the part still builds anywhere it
 * fits. Plain values (no arrays), so two plans that suggest the same place are equal and the frame stays put.
 *
 * @param y          the ground block the part would stand on (the frame lies on its top face)
 * @param area       the footprint, or null for a suggested belt run (then only {@code lane} is drawn)
 * @param ax         the anchor x the Build Tool would build it at
 * @param az         the anchor z
 * @param rot        the turn it would be built with
 * @param rotMatters false when any turn covering the same footprint is as good (hut, Dock, Splitter)
 * @param front      the way the part should face (the frame's chevron), or null
 * @param port       where its first belt starts (an orange tick), or null
 * @param lane       the suggested belt cells in the order the goods run, may be empty
 */
public record Spot(int y, Area area, int ax, int az, int rot, boolean rotMatters, BlockFace front, Cell port,
                   List<Cell> lane) {

    /**
     * How a hologram sits in the frame: elsewhere, on it but turned the wrong way (or a quarter turn off, lying
     * across it), or exactly on it.
     */
    public enum Fit {
        NONE,
        TURN,
        MATCH
    }

    /** A footprint in inclusive block coordinates. */
    public record Area(int minX, int minZ, int maxX, int maxZ) {
    }

    /** One ground cell. */
    public record Cell(int x, int z) {
    }

    public Spot {
        lane = lane == null ? List.of() : List.copyOf(lane);
    }

    /** A suggested belt run: no footprint, only its cells. */
    public static Spot run(int y, List<Cell> lane) {
        return new Spot(y, null, 0, 0, 0, false, null, null, lane);
    }

    /**
     * How a part on ground {@code groundY} with this footprint (inclusive bounds), turned {@code turn}, sits here:
     * on the frame, or a quarter turn off and centred on it (then a turn lays it along the frame).
     */
    public Fit fit(int groundY, int minX, int minZ, int maxX, int maxZ, int turn) {
        if (area == null || groundY != y) {
            return Fit.NONE;
        }
        if (minX == area.minX && minZ == area.minZ && maxX == area.maxX && maxZ == area.maxZ) {
            return !rotMatters || Math.floorMod(turn, 4) == rot ? Fit.MATCH : Fit.TURN;
        }
        // a quarter turn swaps width and depth (the 3x2 Dock auto-turned toward a player beside it lies 2x3), so it
        // counts even where the turn doesn't; centred: doubled middles at most one apart (a 3x2 and a 2x3 can't match)
        boolean across = maxX - minX == area.maxZ - area.minZ && maxZ - minZ == area.maxX - area.minX
                && Math.abs(minX + maxX - area.minX - area.maxX) <= 1
                && Math.abs(minZ + maxZ - area.minZ - area.maxZ) <= 1;
        return across ? Fit.TURN : Fit.NONE;
    }
}
