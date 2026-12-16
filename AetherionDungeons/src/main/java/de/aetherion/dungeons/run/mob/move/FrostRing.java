package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** The Chill Wisp's frost ring: it grows outward along the floor; jump it or be struck and slowed. */
final class FrostRing implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        kit.hold(self, true);
        Location centre = self.mob.getLocation().add(0, 0.1, 0);
        Vfx.telegraph(centre, 1.5, spec.windup(), Vfx.ICE);
        kit.sounds.at(centre, "tell");
        int grow = Math.max(1, spec.i("grow-ticks"));
        return new Action() {
            int t;
            final Set<UUID> struck = new HashSet<>();

            @Override
            public boolean tick() {
                if (++t < spec.windup()) {
                    return true;
                }
                if (t == spec.windup()) {
                    kit.sounds.at(centre, "frost-ring");
                }
                double radius = spec.d("radius") * (t - spec.windup()) / grow;
                if ((t - spec.windup()) % 3 == 0) {
                    Vfx.ring(centre, Vfx.ICE, Math.max(0.3, radius), 5);
                }
                for (Player player : kit.host.living()) {
                    Location at = player.getLocation();
                    if (struck.contains(player.getUniqueId()) || at.getY() - centre.getY() > 0.55
                            || at.getY() - centre.getY() < -1.5) {
                        continue;
                    }
                    if (Math.abs(Math.sqrt(MoveKit.flatSq(at, centre)) - radius) <= spec.d("band")) {
                        struck.add(player.getUniqueId());
                        kit.hit(player, self, spec.power());
                        kit.slow(player, spec.i("slow-ticks"), spec.i("slow-level"));
                    }
                }
                return t < spec.windup() + grow;
            }
        };
    }
}
