package de.aetherion.dungeons.run.mob;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.DeepAccess;
import de.aetherion.dungeons.config.Sounds;

import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** What the moves share: who can be hit, how a hit lands, a few shapes and the things they throw. */
public final class MoveKit {

    /** The run the monsters live in. */
    public interface Host {
        /** Members of the run who stand and can be hit. */
        List<Player> living();

        FloorSpec floorSpec();

        Monsters monsters();
    }

    public final Plugin plugin;
    public final FloorTable table;
    public final Sounds sounds;
    public final Host host;

    public MoveKit(Plugin plugin, FloorTable table, Sounds sounds, Host host) {
        this.plugin = plugin;
        this.table = table;
        this.sounds = sounds;
        this.host = host;
    }

    /** Living players within {@code radius} of a spot (flat distance, at most {@code height} above or below). */
    public List<Player> near(Location at, double radius, double height) {
        List<Player> out = new ArrayList<>();
        for (Player player : host.living()) {
            Location p = player.getLocation();
            if (p.getWorld() == at.getWorld() && Math.abs(p.getY() - at.getY()) <= height
                    && flatSq(p, at) <= radius * radius) {
                out.add(player);
            }
        }
        return out;
    }

    public double hit(Player player, Monster self, double power) {
        return MobHits.hit(player, self.mob, host.floorSpec(), self.kind, power, table);
    }

    /** Slowness without the vanilla swirl or icon. */
    public void slow(Player player, int ticks, int level) {
        if (ticks > 0) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, Math.max(0, level), false,
                    false, false));
        }
    }

    public void hush(Player player, int ticks) {
        DeepAccess deep = AetherServices.deep();
        if (deep != null && ticks > 0) {
            deep.hush(player, ticks);
        }
    }

    /** The monster stands still for a move (its body still falls) or walks again. */
    public void hold(Monster self, boolean still) {
        if (self.mob.isValid()) {
            self.mob.setAware(!still);
            if (still) {
                self.mob.setVelocity(new Vector(0, Math.min(0, self.mob.getVelocity().getY()), 0));
            }
        }
    }

    public static double flatSq(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    /** The flat direction from one spot to another (length 1); the monster's facing when they are the same. */
    public static Vector flat(Location from, Location to) {
        Vector dir = new Vector(to.getX() - from.getX(), 0, to.getZ() - from.getZ());
        if (dir.lengthSquared() < 1.0e-6) {
            dir = from.getDirection().setY(0);
        }
        return dir.lengthSquared() < 1.0e-6 ? new Vector(0, 0, 1) : dir.normalize();
    }

    public static float yaw(Vector dir) {
        return (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
    }

    /** True when {@code target} lies within {@code reach} of {@code origin} and inside the cone round {@code dir}. */
    public static boolean inCone(Location origin, Vector dir, Location target, double reach, double halfAngle) {
        Vector to = new Vector(target.getX() - origin.getX(), 0, target.getZ() - origin.getZ());
        double length = to.length();
        if (length > reach) {
            return false;
        }
        if (length < 0.4) {
            return true;
        }
        double cos = to.multiply(1.0 / length).dot(dir);
        return cos >= Math.cos(Math.toRadians(halfAngle));
    }

    /** True when {@code target} lies within half the {@code width} of the line from {@code from} along {@code dir}. */
    public static boolean onLine(Location from, Vector dir, double length, double width, Location target) {
        Vector to = new Vector(target.getX() - from.getX(), 0, target.getZ() - from.getZ());
        double along = to.dot(dir);
        if (along < -0.3 || along > length) {
            return false;
        }
        double side = to.clone().subtract(dir.clone().multiply(along)).length();
        return side <= width / 2.0 + 0.3;
    }

    /** A thing a monster throws: an item display that is moved by its move and removed when the move ends. */
    public ItemDisplay thrown(Location at, ItemStack item, float scale) {
        return at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(item);
            d.setBillboard(Display.Billboard.FIXED);
            d.setTeleportDuration(2);
            d.setShadowRadius(0f);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale),
                    new Quaternionf()));
        });
    }

    /** The modelled part of a monster's body (what it plants), or the given stand-in. */
    public ItemStack part(Monster self, String part, ItemStack standIn) {
        var bosses = AetherServices.bosses();
        ItemStack item = bosses == null ? null : bosses.bodyPart(self.kind.body(), part);
        return item == null ? standIn : item;
    }

    /**
     * What a monster throws: the part {@code shot} of the shot's own body ({@code mob_shot_hook}, {@code mob_f2_icicle},
     * docs/dungeons/BODIES.md), else a {@code shot} part of the thrower's own body, else the stand-in.
     */
    public ItemStack shot(Monster self, String shotBody, ItemStack standIn) {
        var bosses = AetherServices.bosses();
        if (bosses == null) {
            return standIn;
        }
        ItemStack item = bosses.bodyPart(shotBody, "shot");
        if (item == null) {
            item = bosses.bodyPart(self.kind.body(), "shot");
        }
        return item == null ? standIn : item;
    }
}
