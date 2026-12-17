package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import org.bukkit.Color;

/** A strike along a line that shows first (the spear's thrust, the ember lance). */
final class Lines {

    private Lines() {
    }

    static Move.Action strike(Monster self, Player target, MoveSpec spec, MoveKit kit, Color color, String sound,
                              double height) {
        kit.hold(self, true);
        Location from = self.mob.getLocation().add(0, 0.15 + height, 0);
        Vector dir = MoveKit.flat(from, target.getLocation());
        self.mob.setRotation(MoveKit.yaw(dir), 0f);
        Location end = from.clone().add(dir.clone().multiply(spec.d("length")));
        Vfx.streak(from, end, color, 0.2, spec.windup());
        kit.sounds.at(from, "tell");
        return new Move.Action() {
            int t;

            @Override
            public boolean tick() {
                if (++t < spec.windup()) {
                    return true;
                }
                Vfx.beam(from, end, color, spec.d("width"), 8);
                kit.sounds.at(from, sound);
                for (Player player : kit.host.living()) {
                    Location at = player.getLocation();
                    if (Math.abs(at.getY() - self.mob.getLocation().getY()) <= 2.5
                            && MoveKit.onLine(from, dir, spec.d("length"), spec.d("width"), at)) {
                        kit.hit(player, self, spec.power());
                    }
                }
                return false;
            }
        };
    }
}
