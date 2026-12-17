package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** The pack's leap (rats, hounds): a short crouch, then a jump at the player that bites where it lands. */
final class PackLeap implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        kit.hold(self, true);
        Vfx.telegraph(target.getLocation().add(0, 0.1, 0), spec.d("reach"), spec.windup() + 6, Vfx.PALE);
        return new Action() {
            int t;
            boolean struck;

            @Override
            public boolean tick() {
                t++;
                if (t < spec.windup()) {
                    return true;
                }
                if (t == spec.windup()) {
                    Vector dir = MoveKit.flat(self.mob.getLocation(), target.getLocation());
                    self.mob.setRotation(MoveKit.yaw(dir), 0f);
                    self.mob.setVelocity(dir.multiply(spec.d("speed")).setY(spec.d("lift")));
                    kit.sounds.at(self.mob.getLocation(), "leap");
                    return true;
                }
                if (!struck) {
                    for (Player player : kit.near(self.mob.getLocation(), spec.d("reach"), 1.8)) {
                        kit.hit(player, self, spec.power());
                        struck = true;
                    }
                }
                return t < spec.windup() + spec.i("air-ticks") && !struck;
            }
        };
    }
}
