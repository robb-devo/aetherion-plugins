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

/** The Chainlasher's hook: thrown along a line that shows first; whoever it catches is dragged to the thrower. */
final class HookDrag implements Move {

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
        Vfx.streak(eye, eye.clone().add(aim.clone().multiply(spec.d("max-range"))), Vfx.ASH, 0.25, spec.windup());
        kit.sounds.at(eye, "tell");
        return new Action() {
            int t;
            ItemDisplay hook;
            Player caught;
            int drag;
            double flown;

            @Override
            public boolean tick() {
                t++;
                if (t < spec.windup()) {
                    return true;
                }
                if (hook == null) {
                    hook = kit.thrown(eye, kit.shot(self, "mob_shot_hook", new ItemStack(Material.CHAIN)), 0.8f);
                    kit.sounds.at(eye, "hook-throw");
                }
                Location from = self.mob.getEyeLocation();
                if (caught != null) {
                    if (!caught.isOnline() || !kit.host.living().contains(caught) || ++drag > spec.i("drag-ticks")
                            || caught.getLocation().distanceSquared(from) < 4.0) {
                        end();
                        return false;
                    }
                    Vector pull = from.toVector().subtract(caught.getLocation().toVector());
                    caught.setVelocity(pull.normalize().multiply(spec.d("drag-speed")).setY(0.12));
                    hook.teleport(caught.getLocation().add(0, 1.0, 0));
                    Vfx.streak(from, hook.getLocation(), Vfx.ASH, 0.15, 3);
                    return true;
                }
                Location at = hook.getLocation().add(aim.clone().multiply(spec.d("speed")));
                flown += spec.d("speed");
                if (flown > spec.d("max-range") || at.getBlock().getType().isSolid()) {
                    end();
                    return false;
                }
                hook.teleport(at);
                Vfx.streak(from, at, Vfx.ASH, 0.15, 3);
                for (Player player : kit.near(at, spec.d("reach"), 1.6)) {
                    caught = player;
                    kit.hit(player, self, spec.power());
                    kit.sounds.at(at, "hook-catch");
                    kit.sounds.at(from, "hook-pull");
                    break;
                }
                return true;
            }

            @Override
            public void end() {
                if (hook != null) {
                    hook.remove();
                }
            }
        };
    }
}
