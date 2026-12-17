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
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Glacier Brute's shield of ice: while it stands, a hit from the front takes only a share; a hit from behind
 * breaks it for a while.
 */
final class IceShield implements Move {

    private static final String DOWN = "shield_down";
    private static final String PANE = "shield_pane";

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        return null;
    }

    @Override
    public boolean passive() {
        return true;
    }

    @Override
    public void passive(Monster self, MoveSpec spec, MoveKit kit) {
        int down = self.notes.get(DOWN) instanceof Integer left ? left : 0;
        if (down > 0) {
            self.notes.put(DOWN, down - 1);
            return;
        }
        Location at = self.mob.getLocation();
        Vector dir = at.getDirection().setY(0);
        if (dir.lengthSquared() < 1.0e-6) {
            return;
        }
        Location spot = at.clone().add(dir.normalize().multiply(0.9 * self.kind.scale())).add(0, 0.2, 0);
        spot.setPitch(0f);
        if (self.notes.get(PANE) instanceof BlockDisplay pane && pane.isValid()) {
            pane.teleport(spot);
            return;
        }
        float s = (float) self.kind.scale();
        self.notes.put(PANE, at.getWorld().spawn(spot, BlockDisplay.class, d -> {
            d.setPersistent(false);
            d.setBlock(Material.ICE.createBlockData());
            d.setTeleportDuration(2);
            d.setTransformation(new Transformation(new Vector3f(-0.7f * s, 0f, 0f), new Quaternionf(),
                    new Vector3f(1.4f * s, 1.7f * s, 0.14f), new Quaternionf()));
        }));
    }

    @Override
    public double taken(Monster self, MoveSpec spec, MoveKit kit, Entity attacker, double damage) {
        int down = self.notes.get(DOWN) instanceof Integer left ? left : 0;
        if (down > 0 || attacker == null) {
            return damage;
        }
        Location at = self.mob.getLocation();
        Vector facing = at.getDirection().setY(0);
        Vector to = MoveKit.flat(at, attacker.getLocation());
        if (facing.lengthSquared() < 1.0e-6) {
            return damage;
        }
        double angle = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, facing.normalize().dot(to)))));
        if (angle >= 180.0 - spec.d("behind-degrees") / 2.0) {
            self.notes.put(DOWN, spec.cooldown());
            if (self.notes.remove(PANE) instanceof Entity pane) {
                pane.remove();
            }
            kit.sounds.at(at, "shield-break");
            Vfx.burst(at.clone().add(0, 1.0, 0), Vfx.ICE, 1.4, 10);
            return damage;
        }
        return damage * spec.d("front-share");
    }
}
