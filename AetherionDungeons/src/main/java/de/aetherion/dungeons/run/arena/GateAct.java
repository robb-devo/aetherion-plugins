package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.world.Props;
import de.aetherion.dungeons.run.pool.Mark;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

/** The arena's inner portcullis: it rises out of the way or drops; its barriers follow. */
final class GateAct implements ArenaAct {

    private final boolean open;

    GateAct(boolean open) {
        this.open = open;
    }

    @Override
    public Location act(Arena arena, int index) {
        Mark gate = arena.room.room.mark("gate");
        if (gate == null) {
            return null;
        }
        Location at = arena.at(gate);
        if (arena.gateOpen == open) {
            return at;
        }
        arena.gateOpen = open;
        int mine = ++arena.gateMove;
        int ticks = Math.max(4, arena.numbers() == null ? 30 : arena.numbers().getInt("gate-ticks"));
        Mark box = arena.room.room.mark("gate_box");
        float rise = box != null && box.box() ? (float) (Math.abs(box.at()[4] - box.at()[1]) + 1.5) : 5.5f;
        if (arena.gateProp != null && arena.gateProp.isValid()) {
            Transformation now = arena.gateProp.getTransformation();
            Vector3f move = new Vector3f(now.getTranslation()).add(0f, open ? rise : -rise, 0f);
            Props.glide(arena.gateProp, new Transformation(move, now.getLeftRotation(), now.getScale(),
                    now.getRightRotation()), open ? ticks : Math.max(4, ticks / 3));
        }
        arena.sounds.at(at, "arena-gate");
        if (open) {
            Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
                if (mine == arena.gateMove && arena.gateOpen) {
                    arena.barriers(false);
                }
            }, ticks * 2L / 3L);
        } else {
            arena.barriers(true);
        }
        return at;
    }
}
