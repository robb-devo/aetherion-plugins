package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import org.bukkit.attribute.Attribute;

/** The Cinderling: it runs at a player, swells with a circle round it and bursts. It does not live through it. */
final class RushBurst implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        var speed = self.mob.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(self.kind.speed() * Math.max(1.0, spec.d("speed")));
        }
        return new Action() {
            int t;
            int lit = -1;
            Location centre;

            @Override
            public boolean tick() {
                t++;
                Location at = self.mob.getLocation();
                if (lit < 0) {
                    boolean close = target.isOnline() && target.getWorld() == at.getWorld()
                            && MoveKit.flatSq(at, target.getLocation()) <= spec.d("trigger") * spec.d("trigger");
                    if (!close && t < spec.i("rush-ticks")) {
                        return true;
                    }
                    lit = t;
                    centre = at.clone().add(0, 0.1, 0);
                    kit.hold(self, true);
                    Vfx.telegraph(centre, spec.d("radius"), spec.windup(), Vfx.FIRE);
                    kit.sounds.at(at, "tell");
                    return true;
                }
                if (t - lit < spec.windup()) {
                    return true;
                }
                Vfx.burst(centre.clone().add(0, 0.6, 0), Vfx.FIRE, spec.d("radius"), 10);
                kit.sounds.at(centre, "burst");
                for (Player player : kit.near(centre, spec.d("radius"), 2.5)) {
                    kit.hit(player, self, spec.power());
                }
                kit.host.monsters().slay(self);
                return false;
            }
        };
    }
}
