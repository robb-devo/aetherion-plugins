package de.aetherion.dungeons.run.world;

import de.aetherion.dungeons.run.pool.PropRow;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;

/**
 * A model of the pack in the world: one {@link ItemDisplay} per prop, spawned exactly as Core's WorldDecor does
 * (CONTRACTS.md section 1): display transform NONE, at the point, translation (0, lift, 0), left rotation a turn
 * about y by -yaw, the scale, right rotation a half turn about y; never saved with the world.
 */
public final class Props {

    private Props() {
    }

    public static ItemStack item(String itemName, int cmd) {
        String name = itemName == null || itemName.isBlank() ? PropRow.DEFAULT_ITEM : itemName;
        Material material = Material.matchMaterial(name.toLowerCase(Locale.ROOT));
        ItemStack stack = new ItemStack(material == null ? Material.TURTLE_SCUTE : material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null && cmd > 0) {
            meta.setCustomModelData(cmd);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static ItemStack item(int cmd) {
        return item(PropRow.DEFAULT_ITEM, cmd);
    }

    /** The pose of a prop: {@code raise} blocks above where it stands (a gate lifted, a lid opened). */
    public static Transformation pose(float yaw, float scale, float lift, float raise) {
        return new Transformation(new Vector3f(0f, lift + raise, 0f),
                new Quaternionf().rotateY((float) Math.toRadians(-yaw)), new Vector3f(scale, scale, scale),
                new Quaternionf().rotateY((float) Math.PI));
    }

    public static ItemDisplay spawn(Location at, ItemStack item, float yaw, float scale, float lift, float view) {
        return spawn(at, item, yaw, scale, lift, view, true);
    }

    /** As above; {@code seen} false: nobody sees it until shown to them ({@code Player#showEntity}). */
    public static ItemDisplay spawn(Location at, ItemStack item, float yaw, float scale, float lift, float view,
                                    boolean seen) {
        World world = at.getWorld();
        Location spot = new Location(world, at.getX(), at.getY(), at.getZ(), 0f, 0f);
        return world.spawn(spot, ItemDisplay.class, d -> {
            d.setVisibleByDefault(seen);
            d.setPersistent(false);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setViewRange(view <= 0f ? PropRow.DEFAULT_VIEW : view);
            d.setShadowRadius(0f);
            d.setBillboard(Display.Billboard.FIXED);
            d.setTransformation(pose(yaw, scale, lift, 0f));
        });
    }

    /** A row of a props file, already turned with its room; (minX, minZ) is the room's corner in the world. */
    public static ItemDisplay spawn(World world, PropRow row, int minX, int floorY, int minZ) {
        Location at = new Location(world, minX + row.x(), floorY + row.y(), minZ + row.z());
        return spawn(at, item(row.item(), row.cmd()), row.yaw(), row.scale(), row.lift(), row.view());
    }

    /** Moves a prop to a new pose over {@code ticks} ticks. */
    public static void glide(ItemDisplay display, Transformation to, int ticks) {
        if (display == null || !display.isValid()) {
            return;
        }
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(Math.max(0, ticks));
        display.setTransformation(to);
    }
}
