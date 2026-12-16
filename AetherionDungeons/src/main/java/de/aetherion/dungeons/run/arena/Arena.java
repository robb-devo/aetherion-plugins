package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.config.Sounds;
import de.aetherion.dungeons.run.world.BuiltRun;
import de.aetherion.dungeons.run.world.Props;
import de.aetherion.dungeons.run.mob.FloorSpec;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.Role;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PropRow;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The boss arena of a run: its marks in the world and what its acts have changed. The run owns the arena's
 * blocks, props, light blocks and barriers; the boss's director asks for changes by name.
 */
public final class Arena {

    public final Plugin plugin;
    public final BuiltRun built;
    public final PlacedRoom room;
    public final FloorSpec spec;
    public final Sounds sounds;
    private final Map<String, ArenaAct> acts;
    /** The cages hung at the cage marks, in the marks' order (null once one could not be hung). */
    final List<ItemDisplay> cages = new ArrayList<>();
    final Map<Integer, Location> cageRest = new HashMap<>();
    final Map<Integer, List<Object[]>> darkened = new HashMap<>();
    /** The rows of bars standing along the hall's lines (Lockdown), by line. */
    final Map<Integer, List<ItemDisplay>> bars = new HashMap<>();
    final Map<Integer, Float> barYaw = new HashMap<>();
    final Map<Integer, List<org.bukkit.block.Block>> barBlocks = new HashMap<>();
    /** Puts a monster of a kind of this floor into the arena (the run sets it); false when it may not. */
    java.util.function.BiFunction<String, Location, Boolean> summoner;
    ItemDisplay gateProp;
    boolean gateOpen;
    int gateMove;

    public Arena(Plugin plugin, BuiltRun built, FloorSpec spec, Sounds sounds) {
        this.plugin = plugin;
        this.built = built;
        this.spec = spec;
        this.sounds = sounds;
        this.room = built.plan.first(Role.BOSS);
        this.acts = ArenaActs.of(built.pool.floor);
        if (room != null) {
            dress();
        }
    }

    public void summoner(java.util.function.BiFunction<String, Location, Boolean> summoner) {
        this.summoner = summoner;
    }

    public ConfigurationSection numbers() {
        return spec.arena();
    }

    public List<Mark> marks(String name) {
        return room == null ? List.of() : room.room.marks(name);
    }

    /** A mark in the world; a box mark gives its middle. */
    public Location at(Mark mark) {
        if (mark.box()) {
            int[] box = built.box(room, mark);
            return new Location(built.world, (box[0] + box[3] + 1) / 2.0, box[1], (box[2] + box[5] + 1) / 2.0);
        }
        return built.at(room, mark);
    }

    /** Every mark of the arena in the world, lists in the template's order. */
    public Map<String, List<Location>> marksInWorld() {
        Map<String, List<Location>> out = new LinkedHashMap<>();
        if (room == null) {
            return out;
        }
        for (Map.Entry<String, List<Mark>> entry : room.room.marks.entrySet()) {
            List<Location> list = new ArrayList<>();
            for (Mark mark : entry.getValue()) {
                list.add(at(mark));
            }
            out.put(entry.getKey(), List.copyOf(list));
        }
        return out;
    }

    public Location act(String name, int index) {
        ArenaAct act = acts.get(name);
        if (act == null || room == null) {
            return null;
        }
        try {
            return act.act(this, index);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Arena act " + name + " " + index + " broke off: " + e);
            return null;
        }
    }

    /** What the arena needs before a fight: the inner gate shut, the cages hung. */
    private void dress() {
        Mark gate = room.room.mark("gate");
        if (gate != null) {
            List<BuiltRun.RoleProp> named = built.roleProps(room.index, "arena_gate");
            gateProp = !named.isEmpty() ? named.get(0).display()
                    : built.nearestProp(at(gate), 4.0, numbers() == null ? 0 : numbers().getInt("gate-cmd"));
            barriers(true);
        }
        ConfigurationSection cage = numbers() == null ? null : numbers().getConfigurationSection("cage");
        if (cage != null) {
            float scale = (float) cage.getDouble("scale");
            for (Mark mark : room.room.marks("cage")) {
                Location hook = at(mark);
                Location hang = hook.clone().subtract(0, cage.getDouble("hang") * scale, 0);
                cages.add(Props.spawn(hang, Props.item(cage.getInt("cmd")), hook.getYaw(), scale,
                        (float) cage.getDouble("lift"), PropRow.DEFAULT_VIEW));
            }
        }
    }

    void barriers(boolean on) {
        Mark box = room.room.mark("gate_box");
        if (box == null || !box.box()) {
            return;
        }
        int[] b = built.box(room, box);
        for (int x = b[0]; x <= b[3]; x++) {
            for (int y = b[1]; y <= b[4]; y++) {
                for (int z = b[2]; z <= b[5]; z++) {
                    var block = built.world.getBlockAt(x, y, z);
                    if (on ? block.getType().isAir() : block.getType() == Material.BARRIER) {
                        block.setType(on ? Material.BARRIER : Material.AIR, false);
                    }
                }
            }
        }
    }

    /** Remembers a block and clears it; {@link #restore} puts it back. */
    void darken(int row, org.bukkit.block.Block block) {
        darkened.computeIfAbsent(row, key -> new ArrayList<>()).add(new Object[] {block, block.getBlockData()});
        block.setType(Material.AIR, false);
    }

    void restore(int row) {
        List<Object[]> blocks = darkened.remove(row);
        if (blocks != null) {
            for (Object[] entry : blocks) {
                ((org.bukkit.block.Block) entry[0]).setBlockData((BlockData) entry[1], false);
            }
        }
    }
}
