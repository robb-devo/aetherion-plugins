package de.aetherion.dungeons.run.pool;

/**
 * A side of a square room, in the pool's order: north, east, south, west (clockwise seen from above). A quarter
 * turn of a room moves a door one step along this order (CONTRACTS.md, "Turning").
 */
public enum Side {
    MINZ(0, -1),
    MAXX(1, 0),
    MAXZ(0, 1),
    MINX(-1, 0);

    /** The step out of the room through this side. */
    public final int dx;
    public final int dz;

    Side(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public Side turned(int quarterTurns) {
        return values()[Math.floorMod(ordinal() + quarterTurns, 4)];
    }

    public Side opposite() {
        return turned(2);
    }

    /** The yaw of a wall prop whose back is on this side (the generator's WALL_YAW). */
    public float wallYaw() {
        return ordinal() * 90f;
    }

    /** The yaw of somebody who looks out of the room through this side. */
    public float lookYaw() {
        return switch (this) {
            case MINZ -> 180f;
            case MAXX -> -90f;
            case MAXZ -> 0f;
            case MINX -> 90f;
        };
    }
}
