package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** The Cinder Guard's halberd: the half circle in front of it shows, then the sweep goes through all of it. */
final class HalberdSweep implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        kit.hold(self, true);
        Location at = self.mob.getLocation();
        Vector dir = MoveKit.flat(at, target.getLocation());
        self.mob.setRotation(MoveKit.yaw(dir), 0f);
        Location middle = at.clone().add(dir.clone().multiply(spec.d("radius") / 2.0)).add(0, 0.1, 0);
        Vfx.telegraph(middle, spec.d("radius") / 2.0, spec.windup(), Vfx.FIRE);
        Vfx.arc(at.clone().add(0, 0.2, 0), Vfx.FIRE, spec.d("radius"), MoveKit.yaw(dir), spec.windup());
        kit.sounds.at(at, "tell");
        return new Action() {
            int t;

            @Override
            public boolean tick() {
                if (++t < spec.windup()) {
                    return true;
                }
                Location now = self.mob.getLocation();
                Vfx.arc(now.clone().add(0, 1.0, 0), Vfx.SPARK, spec.d("radius"), MoveKit.yaw(dir), 6);
                kit.sounds.at(now, "sweep");
                for (Player player : kit.near(now, spec.d("radius"), 2.5)) {
                    if (MoveKit.inCone(now, dir, player.getLocation(), spec.d("radius"), 90.0)) {
                        kit.hit(player, self, spec.power());
                    }
                }
                return false;
            }
        };
    }
}
