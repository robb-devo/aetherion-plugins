package de.aetherion.tutorial.isle;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One arrow in the air over what the step is about (2026-11-30, Robb: the marks in the air are a great idea, "aber,
 * können wir das iwie in eine art pfeil verwandeln? das aktuelle, sieht teils etwas komisch aus"). It replaces the
 * flashing pillar of light and the glint over the head: a painted arrow pointing down, in the same colour as the
 * way-finder's chevrons on the ground (magenta since 2026-12-03, was yellow), turned towards the player, bobbing slowly, larger from further away. Three
 * block displays per player, only that player sees them, nothing is saved.
 */
final class SkyArrow {

    private static final BlockData PAINT = de.aetherion.core.api.GroundArrows.MARK_BLOCK.createBlockData();
    private static final float W = 0.15f;
    private static final float SHAFT = 0.78f;
    private static final float ARM = 0.5f;
    private static final float SPREAD = (float) Math.toRadians(42.0);
    /** Ticks between two updates (the caller's beat): every change glides over that long. */
    private static final int GLIDE = 10;

    private static final Map<UUID, Rig> RIGS = new HashMap<>();

    private SkyArrow() {
    }

    private static final class Rig {
        final BlockDisplay[] parts = new BlockDisplay[3];
        Location at;
        boolean up;

        boolean valid(World world) {
            for (BlockDisplay d : parts) {
                if (d == null || !d.isValid() || d.getWorld() != world) {
                    return false;
                }
            }
            return true;
        }

        void remove() {
            for (int i = 0; i < parts.length; i++) {
                if (parts[i] != null && parts[i].isValid()) {
                    parts[i].remove();
                }
                parts[i] = null;
            }
        }
    }

    /**
     * Keeps this player's arrow over {@code target}: its tip {@code lift} blocks over the target's feet plus a little
     * (more with distance, so it clears roofs and trees when seen from afar). Gone while the player stands close
     * (they found it; a talk bubble may need the room).
     */
    static void show(Plugin plugin, Player player, Location target, double lift, double hideWithin) {
        if (player == null || target == null || target.getWorld() == null || target.getWorld() != player.getWorld()) {
            clear(player);
            return;
        }
        double d = Math.hypot(target.getX() - player.getLocation().getX(), target.getZ() - player.getLocation().getZ());
        if (d < hideWithin) {
            clear(player);
            return;
        }
        float scale = (float) Math.max(0.9, Math.min(2.6, 0.75 + d / 32.0));
        double rise = lift + 0.75 + Math.min(3.0, d / 30.0);
        Location at = new Location(target.getWorld(), target.getX(), target.getY() + rise, target.getZ());
        Rig rig = RIGS.get(player.getUniqueId());
        if (rig != null && (!rig.valid(at.getWorld()) || rig.at.distanceSquared(at) > 64.0)) {
            rig.remove();
            rig = null;
        }
        float yaw = (float) Math.atan2(player.getLocation().getX() - at.getX(), player.getLocation().getZ() - at.getZ());
        if (rig == null) {
            rig = new Rig();
            rig.at = at;
            for (int i = 0; i < 3; i++) {
                final int part = i;
                rig.parts[i] = at.getWorld().spawn(at, BlockDisplay.class, b -> {
                    b.setPersistent(false);
                    b.setVisibleByDefault(false);
                    b.setBlock(PAINT);
                    b.setBrightness(new Display.Brightness(15, 15));
                    b.setShadowRadius(0f);
                    b.setViewRange(3.0f);
                    b.setTeleportDuration(GLIDE);
                    b.addScoreboardTag("ae_trail_chevron");
                    b.setTransformation(shape(part, yaw, scale, 0f));
                });
                player.showEntity(plugin, rig.parts[i]);
            }
            RIGS.put(player.getUniqueId(), rig);
            return;
        }
        if (rig.at.distanceSquared(at) > 0.0025) {
            rig.at = at;
            for (BlockDisplay b : rig.parts) {
                b.teleport(at);
            }
        }
        rig.up = !rig.up;
        float bob = rig.up ? 0.16f * scale : 0f;
        for (int i = 0; i < 3; i++) {
            BlockDisplay b = rig.parts[i];
            b.setInterpolationDelay(0);
            b.setInterpolationDuration(GLIDE);
            b.setTransformation(shape(i, yaw, scale, bob));
        }
    }

    /**
     * Part 0 the shaft, 1 and 2 the two arms of the head, which meet at the tip (the display's own spot). Built from
     * the transformation's parts directly (translation, rotation, scale), so every glide between two updates stays a
     * clean turn and never wobbles.
     */
    private static Transformation shape(int part, float yaw, float s, float bob) {
        Quaternionf turn = new Quaternionf().rotateY(yaw);
        Quaternionf rot;
        Vector3f base;
        Vector3f size;
        if (part == 0) {
            rot = new Quaternionf(turn);
            base = new Vector3f(0f, 0.14f * s, 0f);
            size = new Vector3f(W * s, SHAFT * s, W * s);
        } else {
            float side = part == 1 ? 1f : -1f;
            rot = new Quaternionf(turn).rotateZ(side * SPREAD);
            base = new Vector3f(0f, 0f, 0f);
            size = new Vector3f(W * s, ARM * s, W * s);
        }
        // the box grows from its corner: shift it so its long axis runs through `base`
        Vector3f corner = rot.transform(new Vector3f(-size.x * 0.5f, 0f, -size.z * 0.5f), new Vector3f());
        Vector3f translation = new Vector3f(base).add(corner).add(0f, bob, 0f);
        return new Transformation(translation, rot, size, new Quaternionf());
    }

    /** Takes this player's arrow away. */
    static void clear(Player player) {
        if (player == null) {
            return;
        }
        Rig rig = RIGS.remove(player.getUniqueId());
        if (rig != null) {
            rig.remove();
        }
    }

    /** Every arrow (plugin shutdown). */
    static void clearAll() {
        for (Rig rig : RIGS.values()) {
            rig.remove();
        }
        RIGS.clear();
    }
}
