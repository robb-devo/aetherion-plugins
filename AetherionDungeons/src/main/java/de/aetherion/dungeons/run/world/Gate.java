package de.aetherion.dungeons.run.world;

import de.aetherion.dungeons.run.pool.GateSpec;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * A gate in a used door mouth: its prop, which rises to open, and the barrier cells behind it that hold the
 * mouth shut. Built shut.
 */
public final class Gate {

    private final World world;
    private final ItemDisplay prop;
    private final GateSpec spec;
    private final float yaw;
    private final List<int[]> cells;
    private final Location middle;
    private boolean open;
    private int move;

    public Gate(World world, ItemDisplay prop, GateSpec spec, float yaw, List<int[]> cells, Location middle) {
        this.world = world;
        this.prop = prop;
        this.spec = spec;
        this.yaw = yaw;
        this.cells = cells;
        this.middle = middle;
        barriers(true);
    }

    public boolean open() {
        return open;
    }

    public Location middle() {
        return middle.clone();
    }

    /** Lifts or drops the gate. Returns true when it moved. */
    public boolean set(Plugin plugin, boolean up) {
        if (up == open) {
            return false;
        }
        open = up;
        int mine = ++move;
        if (up) {
            Props.glide(prop, Props.pose(yaw, spec.scale(), spec.lift(), spec.rise()), spec.ticks());
            // the way is free once the gate is most of the way up
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (mine == move && open && Bukkit.getWorld(world.getUID()) != null) {
                    barriers(false);
                }
            }, Math.max(1L, spec.ticks() * 2L / 3L));
        } else {
            barriers(true);
            Props.glide(prop, Props.pose(yaw, spec.scale(), spec.lift(), 0f), Math.max(4, spec.ticks() / 3));
        }
        return true;
    }

    private void barriers(boolean on) {
        for (int[] cell : cells) {
            world.getBlockAt(cell[0], cell[1], cell[2]).setType(on ? Material.BARRIER : Material.AIR, false);
        }
    }
}
