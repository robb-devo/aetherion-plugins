package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import org.bukkit.Material;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;

/** The Ice Archer's icicle: aimed along a line that shows first; it slows whoever it strikes. */
final class Icicle implements Move {

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        kit.hold(self, true);
        Location eye = self.mob.getEyeLocation();
        Vector aim = target.getLocation().add(0, 1.0, 0).toVector().subtract(eye.toVector());
        if (aim.lengthSquared() < 0.01) {
            return null;
        }
        aim.normalize();
        self.mob.setRotation(MoveKit.yaw(aim), 0f);
        Vfx.streak(eye, eye.clone().add(aim.clone().multiply(spec.d("max-range"))), Vfx.ICE, 0.15, spec.windup());
        kit.sounds.at(eye, "tell");
        return new Action() {
            int t;
            ItemDisplay shard;
            double flown;

            @Override
            public boolean tick() {
                if (++t < spec.windup()) {
                    return true;
                }
                if (shard == null) {
                    shard = kit.thrown(eye, kit.shot(self, "mob_f2_icicle", new ItemStack(Material.PACKED_ICE)), 0.35f);
                    kit.sounds.at(eye, "icicle-throw");
                }
                Location at = shard.getLocation().add(aim.clone().multiply(spec.d("speed")));
                flown += spec.d("speed");
                if (flown > spec.d("max-range") + 2.0 || at.getBlock().getType().isSolid()) {
                    end();
                    return false;
                }
                shard.teleport(at);
                for (Player player : kit.near(at, spec.d("reach"), 1.6)) {
                    kit.hit(player, self, spec.power());
                    kit.slow(player, spec.i("slow-ticks"), spec.i("slow-level"));
                    kit.sounds.at(at, "icicle-hit");
                    Vfx.burst(at, Vfx.ICE, 0.8, 8);
                    end();
                    return false;
                }
                return true;
            }

            @Override
            public void end() {
                if (shard != null) {
                    shard.remove();
                }
            }
        };
    }
}
