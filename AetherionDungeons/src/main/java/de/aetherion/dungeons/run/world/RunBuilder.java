package de.aetherion.dungeons.run.world;

import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.RunPlan;
import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.GateSpec;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Side;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns a plan into a world, slice by slice: pins the chunks, pastes every room and corridor turned as planned,
 * seals the door mouths nothing lies behind (the pool's seal block and its shut door), hangs a gate with its
 * barriers in every mouth in use and spawns the rooms' props.
 */
public final class RunBuilder {

    private RunBuilder() {
    }

    public static BuildJob job(Plugin plugin, BuiltRun built, int propsPerTick) {
        World world = built.world;
        RunPlan plan = built.plan;
        FloorPool pool = built.pool;
        int floorY = built.floorY;
        BuildJob job = new BuildJob();
        int[] bounds = plan.bounds();
        job.then(BuildJob.pin(plugin, world, bounds[0] - 2, bounds[1] - 2, bounds[2] + 2, bounds[3] + 2));
        for (PlacedRoom room : plan.rooms) {
            job.then(BuildJob.paste(world, room.room, room.rot, room.minX(), floorY, room.minZ(), false));
        }
        for (Link link : plan.links) {
            RoomDef corridor = link.corridor() == null ? null : pool.room(link.corridor());
            if (corridor != null) {
                job.then(BuildJob.paste(world, corridor, link.corridorRot(), link.minX(), floorY, link.minZ(), false));
                job.then(props(world, corridor, link.corridorRot(), link.minX(), floorY, link.minZ(), null, -1,
                        propsPerTick));
            }
        }
        for (PlacedRoom room : plan.rooms) {
            job.then(() -> mouths(built, room));
            job.then(props(world, room.room, room.rot, room.minX(), floorY, room.minZ(), built, room.index,
                    propsPerTick));
        }
        return job;
    }

    /** Spawns a room's props, so many a slice; props with a role are noted on the run. */
    public static BuildJob.Step props(World world, RoomDef room, int rot, int minX, int floorY, int minZ,
                                      BuiltRun built, int roomIndex, int perTick) {
        int[] index = {0};
        return deadline -> {
            List<PropRow> rows = room.props();
            int spawned = 0;
            while (index[0] < rows.size()) {
                PropRow row = rows.get(index[0]++).turned(room.size, rot);
                ItemDisplay display = Props.spawn(world, row, minX, floorY, minZ);
                if (built != null && row.role() != null && !row.role().isBlank()) {
                    built.roleProps.computeIfAbsent(roomIndex, key -> new ArrayList<>()).add(new BuiltRun.RoleProp(
                            row.role(), display, row, display.getLocation()));
                }
                if (++spawned >= Math.max(8, perTick) || System.nanoTime() >= deadline) {
                    return index[0] >= rows.size();
                }
            }
            return true;
        };
    }

    private static void mouths(BuiltRun built, PlacedRoom room) {
        World world = built.world;
        FloorPool pool = built.pool;
        BlockData seal = sealBlock(pool.seal);
        for (Side side : room.doors()) {
            Side local = room.local(side);
            PlacedRoom.Use use = room.used.get(side);
            double[] middle = room.mouthMiddle(side, 1);
            Location at = new Location(world, middle[0], built.floorY + 1, middle[1]);
            if (use == null) {
                for (int[] cell : RoomDef.mouth(room.room.size, local, 0)) {
                    int[] xz = room.cell(cell[0], cell[2]);
                    world.getBlockAt(xz[0], built.floorY + cell[1], xz[1]).setBlockData(seal, false);
                }
                GateSpec door = pool.door;
                if (door != null && door.cmd() > 0) {
                    Props.spawn(at, Props.item(door.cmd()), side.wallYaw(), door.scale(), door.lift(),
                            PropRow.DEFAULT_VIEW);
                }
                continue;
            }
            int linkIndex = linkOf(built.plan, room, side, use);
            GateSpec gate = pool.gate;
            if (linkIndex < 0 || gate == null) {
                continue;
            }
            List<int[]> cells = new ArrayList<>();
            for (int[] cell : RoomDef.mouth(room.room.size, local, 1)) {
                int[] xz = room.cell(cell[0], cell[2]);
                cells.add(new int[] {xz[0], built.floorY + cell[1], xz[1]});
            }
            ItemDisplay prop = Props.spawn(at, Props.item(gate.cmd()), side.wallYaw(), gate.scale(), gate.lift(),
                    PropRow.DEFAULT_VIEW);
            built.gates.computeIfAbsent(linkIndex, key -> new ArrayList<>())
                    .add(new Gate(world, prop, gate, side.wallYaw(), cells, at));
        }
    }

    private static int linkOf(RunPlan plan, PlacedRoom room, Side side, PlacedRoom.Use use) {
        for (int i = 0; i < plan.links.size(); i++) {
            Link link = plan.links.get(i);
            if (use == PlacedRoom.Use.IN ? link.to() == room.index : link.from() == room.index && link.side() == side) {
                return i;
            }
        }
        return -1;
    }

    private static BlockData sealBlock(String name) {
        try {
            return Bukkit.createBlockData(name == null || name.isBlank() ? "minecraft:deepslate_bricks"
                    : name.contains(":") ? name : "minecraft:" + name);
        } catch (IllegalArgumentException e) {
            return Bukkit.createBlockData("minecraft:deepslate_bricks");
        }
    }
}
