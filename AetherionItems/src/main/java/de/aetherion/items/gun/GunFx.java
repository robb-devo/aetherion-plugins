package de.aetherion.items.gun;

import de.aetherion.core.api.Vfx;
import de.aetherion.items.hud.WeaponVfx;
import de.aetherion.items.hud.WeaponVfx.Piece;
import de.aetherion.items.hud.WeaponVfx.Seal;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What a shot looks like. No particle anywhere (Robb's rule for weapon effects): everything is drawn with the
 * boss weapons' kit ({@link WeaponVfx} on the pack font aetherion:vfx) and Core's {@link Vfx} shapes; the spent
 * casings are small item displays with the casing's own model.
 *
 * <p>The muzzle is where the first-person gun's mouth is on the shooter's screen (low right at the hip, under the
 * crosshair at the eye), which is also about where others see the gun in the hand.
 */
final class GunFx {

    static final Color SPIRIT = Vfx.SOUL;
    static final Color FLASH = Vfx.SPARK;
    static final Color BRASS = Vfx.GOLD;
    static final Color SMOKE = Vfx.PALE;
    /** A tracer longer than this is drawn this long (the far end of a 72 block shot is a dot anyway). */
    private static final double DRAWN = 56.0;

    private static final Set<ItemDisplay> CASINGS = new HashSet<>();

    private GunFx() {
    }

    /** The shooter's eye and the three directions of their view. */
    record Sight(Location eye, Vector dir, Vector right, Vector up) {

        static Sight of(Player player) {
            Location eye = player.getEyeLocation();
            Vector dir = eye.getDirection().normalize();
            Vector right = dir.clone().crossProduct(new Vector(0, 1, 0));
            if (right.lengthSquared() < 1.0E-6) {
                double yaw = Math.toRadians(eye.getYaw());
                right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));     // looking straight up or down
            }
            right.normalize();
            Vector up = right.clone().crossProduct(dir).normalize();
            return new Sight(eye, dir, right, up);
        }

        Location at(double ahead, double side, double rise) {
            return eye.clone().add(dir.clone().multiply(ahead)).add(right.clone().multiply(side))
                    .add(up.clone().multiply(rise));
        }

        Location muzzle(boolean aiming) {
            return aiming ? at(1.25, 0.0, -0.16) : at(1.05, 0.30, -0.24);
        }

        /** Where the cylinder is: casings leave from here, the spirit is drawn in here. */
        Location breech(boolean aiming) {
            return aiming ? at(0.7, 0.0, -0.3) : at(0.65, 0.28, -0.32);
        }

        /** One direction inside a cone of {@code degrees} full angle round the view. */
        Vector spread(double degrees) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            double off = Math.toRadians(degrees / 2.0) * Math.sqrt(rng.nextDouble());
            double turn = rng.nextDouble() * Math.PI * 2.0;
            return dir.clone().multiply(Math.cos(off))
                    .add(right.clone().multiply(Math.cos(turn) * Math.sin(off)))
                    .add(up.clone().multiply(Math.sin(turn) * Math.sin(off))).normalize();
        }
    }

    /* ------------------------------------------------------------------------------------------ the scatter barrel */

    static void scatterFlash(Sight sight, Location muzzle) {
        Vector dir = sight.dir();
        WeaponVfx.seal(muzzle, dir, Seal.POP, FLASH, 0.15, 0.9, 5);
        Vfx.burst(muzzle, FLASH, 0.9, 4);
        WeaponVfx.fling(muzzle, Piece.SPARK, FLASH, 9, dir, 0.3, 0.8, 0.015, 0.2, 7);
        WeaponVfx.fling(muzzle, Piece.EMBER, BRASS, 5, dir, 0.45, 0.45, 0.03, 0.16, 10);
        WeaponVfx.shock(muzzle.clone().add(dir.clone().multiply(0.5)), dir, SPIRIT, 0.2, 1.1, 6);
        WeaponVfx.shock(muzzle.clone().add(dir.clone().multiply(1.6)), dir, SPIRIT, 0.3, 1.9, 9);
        WeaponVfx.drift(muzzle, Piece.MOTE, SMOKE, 4, 0.14, sight.up().clone().multiply(0.55), 0.3, 22);
    }

    static void pellet(Location muzzle, Location end) {
        Vfx.streak(muzzle, end, FLASH, 0.045, 3);
    }

    static void pelletOnBlock(Location hit, Vector normal, BlockData block) {
        Vfx.chips(hit, block, 2, 0.35);
        WeaponVfx.fling(hit, Piece.SPARK, FLASH, 2, normal, 0.6, 0.28, 0.03, 0.12, 6);
    }

    /** A body torn by the cone: one cut across it, wider the more pellets found it. */
    static void scatterWound(LivingEntity target, int pellets, boolean crit) {
        Location chest = target.getLocation().add(0, target.getHeight() * 0.55, 0);
        float roll = (float) ThreadLocalRandom.current().nextDouble(-60.0, 60.0);
        WeaponVfx.gash(chest, crit ? BRASS : SPIRIT, Math.max(0.9, target.getWidth() * (0.9 + 0.12 * pellets)), roll, 7);
        Vfx.spark(chest, FLASH, 0.5);
    }

    /* ------------------------------------------------------------------------------------------ the rifled barrel */

    static void rifleFlash(Sight sight, Location muzzle, boolean steady) {
        Vector dir = sight.dir();
        WeaponVfx.seal(muzzle, dir, Seal.POP, FLASH, 0.2, 1.1, 5);
        WeaponVfx.seal(muzzle, dir, Seal.RING, steady ? BRASS : SPIRIT, 0.2, 1.5, 7);
        Vfx.burst(muzzle, SMOKE, 1.1, 4);
        WeaponVfx.fling(muzzle, Piece.SPARK, FLASH, 10, dir, 0.18, 1.1, 0.01, 0.2, 7);
        WeaponVfx.drift(muzzle, Piece.MOTE, SMOKE, 3, 0.1, sight.up().clone().multiply(0.6), 0.28, 26);
    }

    /** The shot's line: a beam that stands for a moment, and rings of torn air it leaves behind, one after another. */
    static void rifleTrail(Plugin plugin, Location muzzle, Location end, Vector dir, boolean steady) {
        double length = muzzle.distance(end);
        Location drawnEnd = length <= DRAWN ? end : muzzle.clone().add(dir.clone().multiply(DRAWN));
        Vfx.beam(muzzle, drawnEnd, SPIRIT, steady ? 0.16 : 0.1, 7);
        Vfx.streak(muzzle, drawnEnd, steady ? BRASS : SMOKE, 0.045, 4);
        int rings = (int) Math.min(8, Math.min(length, DRAWN) / 4.0);
        for (int i = 1; i <= rings; i++) {
            Location at = muzzle.clone().add(dir.clone().multiply(i * 4.0));
            double reach = 0.42 + 0.035 * i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> WeaponVfx.shock(at, dir, SPIRIT, 0.12, reach, 9), (i + 1) / 2);
        }
    }

    static void rifleOnBlock(Location hit, Vector normal, BlockData block) {
        WeaponVfx.crack(hit.clone().add(normal.clone().multiply(0.02)), normal, SPIRIT, 0.7, 40);
        Vfx.chips(hit, block, 8, 0.6);
        WeaponVfx.fling(hit, Piece.SHARD, SMOKE, 5, normal, 0.5, 0.4, 0.03, 0.16, 9);
        Vfx.spark(hit, FLASH, 0.6);
    }

    static void rifleWound(LivingEntity target, Location hit, Vector dir, boolean crit, boolean head) {
        WeaponVfx.fling(hit, Piece.SHARD, SPIRIT, 6, dir, 0.35, 0.5, 0.02, 0.18, 9);
        Vfx.burst(hit, head ? BRASS : FLASH, head ? 0.9 : 0.6, 5);
        float roll = (float) ThreadLocalRandom.current().nextDouble(-25.0, 25.0);
        WeaponVfx.gash(hit, crit ? BRASS : SPIRIT, Math.max(1.0, target.getWidth() * 1.4), roll, 8);
        if (crit) {
            WeaponVfx.mark(target, target.getHeight() * 0.6, Seal.RING, head ? BRASS : SPIRIT, 0.7, 12);
        }
    }

    /** A locked kill: the spirit the shot set free spills from the foe and flies home into the gun. */
    static void returned(Location from, java.util.function.Supplier<Location> breech) {
        WeaponVfx.home(from, breech, Piece.MOTE, SPIRIT, 5, 0.2, 16);
    }

    /* ------------------------------------------------------------------------------------------ the sights */

    /** The sights lock: a glint on the front bead, for the shooter alone. */
    static void lockGlint(Player player, Sight sight) {
        Location bead = sight.muzzle(true);
        Vfx.only(player, () -> Vfx.spark(bead, SPIRIT, 0.3));
    }

    /* ------------------------------------------------------------------------------------------ the reload */

    /** The spent casings tip out of the open cylinder, one a tick. */
    static void eject(Plugin plugin, Player player, int count) {
        for (int i = 0; i < count; i++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && !player.isDead()) {
                    Sight sight = Sight.of(player);
                    casing(plugin, sight.breech(false), sight);
                }
            }, i);
        }
    }

    /** A round of spirit drawn into its chamber. */
    static void round(Location breech) {
        WeaponVfx.converge(breech, Piece.MOTE, SPIRIT, 2, 0.7, 0.14, 6);
    }

    /** The cylinder snaps home. */
    static void shut(Location breech, Vector dir) {
        WeaponVfx.seal(breech, dir, Seal.SWIRL, SPIRIT, 0.42, 0.14, 6);
        Vfx.spark(breech, SPIRIT, 0.4);
    }

    /** The dry click of an empty gun: one grey puff where the hammer fell. */
    static void dry(Location breech) {
        Vfx.spark(breech, SMOKE, 0.25);
    }

    /* ------------------------------------------------------------------------------------------ casings */

    private static void casing(Plugin plugin, Location from, Sight sight) {
        World world = from.getWorld();
        if (world == null) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        ItemStack shell = shell();
        float size = 0.42f;
        Quaternionf start = new Quaternionf().rotateY((float) (rng.nextDouble() * Math.PI * 2.0));
        ItemDisplay display = world.spawn(from, ItemDisplay.class, d -> {
            d.setItemStack(shell);
            d.setPersistent(false);
            d.setBillboard(Display.Billboard.FIXED);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(0.4f);
            d.setTransformation(new Transformation(new Vector3f(), start, new Vector3f(size, size, size), new Quaternionf()));
            d.setTeleportDuration(4);
        });
        CASINGS.add(display);
        // out and up to the right, then down past the hip: two straight legs read as a small arc
        Location top = from.clone().add(sight.right().clone().multiply(0.35 + rng.nextDouble() * 0.25))
                .add(sight.up().clone().multiply(0.22 + rng.nextDouble() * 0.15))
                .add(sight.dir().clone().multiply(rng.nextDouble() * 0.2 - 0.1));
        Location floor = top.clone().add(sight.right().clone().multiply(0.3 + rng.nextDouble() * 0.2)).add(0, -1.25, 0);
        Quaternionf mid = new Quaternionf(start).rotateX((float) (2.2 + rng.nextDouble())).rotateZ((float) rng.nextDouble());
        Quaternionf last = new Quaternionf(mid).rotateX((float) (2.6 + rng.nextDouble())).rotateY((float) rng.nextDouble());
        Bukkit.getScheduler().runTaskLater(plugin, () -> turn(display, top, mid, size, 4), 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (display.isValid()) {
                display.setTeleportDuration(7);
            }
            turn(display, floor, last, size * 0.9f, 7);
        }, 5L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            CASINGS.remove(display);
            display.remove();
        }, 13L);
    }

    private static void turn(ItemDisplay display, Location to, Quaternionf rotation, float size, int ticks) {
        if (!display.isValid()) {
            return;
        }
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(size, size, size),
                new Quaternionf()));
        display.teleport(to);
    }

    private static ItemStack shell() {
        ItemStack shell = new ItemStack(GunLook.MATERIAL);
        ItemMeta meta = shell.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(GunLook.SHELL);
            shell.setItemMeta(meta);
        }
        return shell;
    }

    /** Plugin disable: no casing stays in the air. */
    static void shutdown() {
        for (ItemDisplay display : CASINGS) {
            display.remove();
        }
        CASINGS.clear();
    }
}
