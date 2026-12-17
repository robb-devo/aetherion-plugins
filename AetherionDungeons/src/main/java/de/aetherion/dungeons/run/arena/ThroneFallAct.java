package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.run.world.BuiltRun;
import de.aetherion.dungeons.run.world.Props;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

import java.util.List;

/**
 * The throne of the Floor 3 arena falls to cinders behind the Sovereign as he rises ({@code throne_fall}): the prop
 * with the role {@code throne} sinks into its own ash and is gone, and where it stood the heap of ember and ash
 * stands ({@code arena.throne-ash-cmd}, its foot at {@code throne-ash-foot}) at the throne's place, turn and scale.
 * Answers with the {@code throne} mark.
 */
final class ThroneFallAct implements ArenaAct {

    @Override
    public Location act(Arena arena, int index) {
        Mark mark = arena.room.room.mark("throne");
        Location at = mark != null ? arena.at(mark) : null;
        List<BuiltRun.RoleProp> thrones = arena.built.roleProps(arena.room.index, "throne");
        if (thrones.isEmpty()) {
            return at;
        }
        ConfigurationSection numbers = arena.numbers();
        int ash = numbers == null ? 0 : numbers.getInt("throne-ash-cmd");
        int foot = numbers == null ? -16 : numbers.getInt("throne-ash-foot", -16);
        int ticks = numbers == null ? 14 : Math.max(2, numbers.getInt("throne-fall-ticks", 14));
        for (BuiltRun.RoleProp throne : thrones) {
            ItemDisplay display = throne.display();
            PropRow row = throne.row();
            Location spot = display != null && display.isValid() ? display.getLocation() : throne.at();
            if (ash > 0 && spot != null) {
                float lift = (8f - foot) / 16f * row.scale();
                Props.spawn(spot, Props.item(row.item(), ash), row.yaw(), row.scale(), lift, row.view());
            }
            if (display != null && display.isValid()) {
                Transformation now = display.getTransformation();
                Vector3f down = new Vector3f(now.getTranslation()).add(0f, -0.9f * row.scale(), 0f);
                Vector3f smaller = new Vector3f(now.getScale()).mul(0.8f);
                Props.glide(display, new Transformation(down, now.getLeftRotation(), smaller, now.getRightRotation()),
                        ticks);
                Bukkit.getScheduler().runTaskLater(arena.plugin, display::remove, ticks + 2L);
            }
        }
        Location sound = at != null ? at : thrones.get(0).at();
        if (sound != null) {
            arena.sounds.at(sound, "throne-fall");
        }
        return at;
    }
}
