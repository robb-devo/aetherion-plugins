package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** The Turnkey's slam: a circle fills round it, then everything inside is struck and thrown back. */
final class Slam implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        kit.hold(self, true);
        Location centre = self.mob.getLocation().add(0, 0.1, 0);
        Vfx.telegraph(centre, spec.d("radius"), spec.windup(), Vfx.BLOOD);
        kit.sounds.at(centre, "tell");
        return new Action() {
            int t;

            @Override
            public boolean tick() {
                if (++t < spec.windup()) {
                    return true;
                }
                Location now = self.mob.getLocation();
                Vfx.wave(now.clone().add(0, 0.1, 0), Vfx.PALE, spec.d("radius"), 10);
                kit.sounds.at(now, "slam");
                for (Player player : kit.near(centre, spec.d("radius"), 2.5)) {
                    kit.hit(player, self, spec.power());
                    player.setVelocity(MoveKit.flat(now, player.getLocation()).multiply(spec.d("knock")).setY(0.35));
                }
                return false;
            }
        };
    }
}
