package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** The Watchman's spear: a line ahead of it, then the thrust along the line. */
final class SpearThrust implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        return Lines.strike(self, target, spec, kit, Vfx.ICE, "thrust", 0.2);
    }
}
