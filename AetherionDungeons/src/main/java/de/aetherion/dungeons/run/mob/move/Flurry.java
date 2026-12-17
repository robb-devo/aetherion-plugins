package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** The Ash Courtier's flurry: a short crouch, then three quick cuts in front of it. */
final class Flurry implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        kit.hold(self, true);
        Vfx.telegraph(self.mob.getLocation().add(0, 0.1, 0), spec.d("reach"), spec.windup(), Vfx.FIRE);
        int gap = Math.max(1, spec.i("gap"));
        int hits = Math.max(1, spec.i("hits"));
        return new Action() {
            int t;

            @Override
            public boolean tick() {
                if (++t < spec.windup()) {
                    return true;
                }
                int since = t - spec.windup();
                if (since % gap == 0) {
                    Location at = self.mob.getLocation();
                    Vector dir = MoveKit.flat(at, target.getLocation());
                    self.mob.setRotation(MoveKit.yaw(dir), 0f);
                    Vfx.arc(at.clone().add(0, 1.0, 0), Vfx.FIRE, spec.d("reach"), MoveKit.yaw(dir), 5);
                    kit.sounds.at(at, "flurry");
                    for (Player player : kit.near(at, spec.d("reach"), 2.0)) {
                        if (MoveKit.inCone(at, dir, player.getLocation(), spec.d("reach"), spec.d("half-angle"))) {
                            kit.hit(player, self, spec.power());
                        }
                    }
                }
                return since < gap * (hits - 1);
            }
        };
    }
}
