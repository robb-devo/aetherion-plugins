package de.aetherion.dungeons.run.world;

import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.RunPlan;
import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PropRow;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A run's world as it stands after the build: the plan, where its grid lies in the world (grid x and z are world
 * x and z, the floor block row is {@code floorY}), the gates of every link and the props that carry a role.
 */
public final class BuiltRun {

    /** A prop the run moves or removes by name. */
    public record RoleProp(String role, ItemDisplay display, PropRow row, Location at) {
    }

    public final World world;
    public final FloorPool pool;
    public final RunPlan plan;
    public final int floorY;
    /** Link index (in the plan's list) to its two gates. */
    public final Map<Integer, List<Gate>> gates = new HashMap<>();
    /** Room index to its props with a role. */
    public final Map<Integer, List<RoleProp>> roleProps = new HashMap<>();
    public double buildMillis;
    public String buildKind = "fresh";

    public BuiltRun(World world, FloorPool pool, RunPlan plan, int floorY) {
        this.world = world;
        this.pool = pool;
        this.plan = plan;
        this.floorY = floorY;
    }

    /** A mark of a placed room in the world (a point; y 1 on the floor scale = standing on the floor). */
    public Location at(PlacedRoom room, Mark mark) {
        double[] spot = room.spot(mark);
        return new Location(world, spot[0], floorY + spot[1], spot[2], (float) spot[3], 0f);
    }

    /** The world cell a mark names: {x, y, z}. */
    public int[] cell(PlacedRoom room, Mark mark) {
        double[] spot = room.spot(mark);
        return new int[] {(int) Math.floor(spot[0]), floorY + (int) Math.floor(spot[1]), (int) Math.floor(spot[2])};
    }

    /** A box mark in the world: {minX, minY, minZ, maxX, maxY, maxZ}, inclusive cells. */
    public int[] box(PlacedRoom room, Mark mark) {
        int[] box = room.box(mark);
        return new int[] {box[0], floorY + box[1], box[2], box[3], floorY + box[4], box[5]};
    }

    /** A pad or loot cell {x, z, dy} of the room's template: the middle of the cell, feet on its floor. */
    public Location onFloor(PlacedRoom room, int[] spot) {
        int[] cell = room.cell(spot[0], spot[1]);
        return new Location(world, cell[0] + 0.5, floorY + 1 + (spot.length > 2 ? spot[2] : 0), cell[1] + 0.5);
    }

    /** The room whose square this point lies in, or null in a corridor. */
    public PlacedRoom roomAt(double x, double z) {
        for (PlacedRoom room : plan.rooms) {
            if (room.contains(x, z, 0)) {
                return room;
            }
        }
        return null;
    }

    /** Just inside a room behind the door it is entered through (the lobby: its spawn mark). */
    public Location inside(PlacedRoom room, int cells) {
        if (room.entry() == null) {
            Mark spawn = room.room.mark("spawn");
            if (spawn != null) {
                return at(room, spawn);
            }
            return new Location(world, room.cx + 0.5, floorY + 1, room.cz + 0.5);
        }
        double[] spot = room.mouthMiddle(room.entry(), cells);
        Location at = new Location(world, spot[0], floorY + 1, spot[1]);
        at.setYaw(room.entry().opposite().lookYaw());
        return at;
    }

    public List<RoleProp> roleProps(int room, String role) {
        List<RoleProp> out = new ArrayList<>();
        for (RoleProp prop : roleProps.getOrDefault(room, List.of())) {
            if (role.equals(prop.role())) {
                out.add(prop);
            }
        }
        return out;
    }

    /** The prop of a room that stands nearest to a spot (for props the files give no role yet). */
    public ItemDisplay nearestProp(Location spot, double reach, int cmd) {
        ItemDisplay best = null;
        double bestSq = reach * reach;
        for (ItemDisplay display : world.getNearbyEntitiesByType(ItemDisplay.class, spot, reach)) {
            var meta = display.getItemStack().getItemMeta();
            if (cmd > 0 && (meta == null || !meta.hasCustomModelData() || meta.getCustomModelData() != cmd)) {
                continue;
            }
            double sq = display.getLocation().distanceSquared(spot);
            if (sq <= bestSq) {
                bestSq = sq;
                best = display;
            }
        }
        return best;
    }
}
