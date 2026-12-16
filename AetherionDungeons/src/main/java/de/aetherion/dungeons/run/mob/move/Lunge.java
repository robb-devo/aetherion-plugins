package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** The Shackled's lunge: it stops, a line shows where it will go, then it throws itself along it. */
final class Lunge implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        Location from = self.mob.getLocation();
        Vector dir = MoveKit.flat(from, target.getLocation());
        kit.hold(self, true);
        self.mob.setRotation(MoveKit.yaw(dir), 0f);
        Location ground = from.clone().add(0, 0.1, 0);
        Vfx.streak(ground, ground.clone().add(dir.clone().multiply(spec.d("max-range"))), Vfx.BLOOD, 0.7, spec.windup());
        kit.sounds.at(from, "tell");
        int dash = Math.max(1, spec.i("dash-ticks"));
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
                    kit.sounds.at(self.mob.getLocation(), "lunge");
                }
                self.mob.setVelocity(dir.clone().multiply(spec.d("speed")).setY(self.mob.getVelocity().getY()));
                if (!struck) {
                    for (Player player : kit.near(self.mob.getLocation(), spec.d("reach"), 2.0)) {
                        kit.hit(player, self, spec.power());
                        struck = true;
                    }
                }
                return t < spec.windup() + dash && !struck;
            }
        };
    }
}
