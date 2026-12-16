package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** The Wailer's hush: a circle on the ground; whoever stands in it cannot cast their calling's ability. */
final class Hush implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        kit.hold(self, true);
        Location centre = target.getLocation().add(0, 0.1, 0);
        Vfx.telegraph(centre, spec.d("radius"), spec.windup(), Vfx.VOID);
        kit.sounds.at(centre, "tell");
        return new Action() {
            int t;

            @Override
            public boolean tick() {
                if (++t < spec.windup()) {
                    return true;
                }
                if (t == spec.windup()) {
                    kit.sounds.at(centre, "hush");
                }
                if ((t - spec.windup()) % 10 == 0) {
                    Vfx.ring(centre, Vfx.VOID, spec.d("radius"), 12);
                    for (Player player : kit.near(centre, spec.d("radius"), 3.0)) {
                        kit.hush(player, spec.i("hush-ticks"));
                    }
                }
                return t < spec.windup() + spec.i("ticks");
            }
        };
    }
}
