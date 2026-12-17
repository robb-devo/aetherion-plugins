package de.aetherion.dungeons.run.pool;

/**
 * One row of a room's props file: a model of the pack at a point of the template (x, z continuous, y on the floor
 * scale: 1 = standing on the floor). {@code role} names a prop the run moves or removes instead of leaving it as
 * scenery; it is null for scenery.
 */
public record PropRow(String item, int cmd, double x, double y, double z, float yaw, float scale, float lift,
                      float view, String role) {

    public static final String DEFAULT_ITEM = "minecraft:turtle_scute";
    /**
     * The view range of a prop the code sets (gates, shut doors, caskets, the shrine; times 64 blocks). A prop of a
     * room carries its own (tools/dungeon/export.py: its room's farthest corner and its size); this was 1.5 for all of
     * them until Robb's second run (2026-12-17), so from anywhere in a Floor 1 run some 400 props were drawn at once.
     */
    public static final float DEFAULT_VIEW = 1.0f;

    /** The row as it stands after the room was turned. */
    public PropRow turned(int size, int quarterTurns) {
        double[] at = Turn.point(size, quarterTurns, x, z);
        return new PropRow(item, cmd, at[0], y, at[1], Turn.yaw(yaw, quarterTurns), scale, lift, view, role);
    }
}
