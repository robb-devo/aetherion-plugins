package de.aetherion.quests.ui;

import de.aetherion.core.api.Vfx;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * A short forging moment at a real anvil, for one player (about four seconds): the iron lies glowing on the anvil,
 * four hammer strikes throw sparks, the piece turns into what was forged, rises and flies to the player. Only that
 * player sees the display and the sparks. A caller may let the smith swing his arm on every blow ({@code strike}).
 */
public final class ForgeScene {

    private static final Color HOT = Color.fromRGB(255, 140, 40);
    private static final Color GOLD = Color.fromRGB(255, 214, 92);

    private ForgeScene() {
    }

    /**
     * @param anvil  the anvil block's location (block corner)
     * @param result what the iron turns into (shown on the anvil, then handed over by {@code done})
     * @param done   runs at the end (give the item, speak, point onwards); also runs if the player left
     */
    public static void play(Plugin plugin, Player player, Location anvil, ItemStack result, Runnable done) {
        play(plugin, player, anvil, result, null, done);
    }

    /** {@link #play(Plugin, Player, Location, ItemStack, Runnable)} with {@code strike} run on each of the four blows. */
    public static void play(Plugin plugin, Player player, Location anvil, ItemStack result, Runnable strike,
                            Runnable done) {
        Location top = anvil.clone().add(0.5, 1.02, 0.5);
        ItemDisplay piece;
        try {
            piece = top.getWorld().spawn(top, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.setItemStack(new ItemStack(Material.IRON_INGOT));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setBillboard(Display.Billboard.FIXED);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setGlowing(true);
                d.setGlowColorOverride(HOT);
                d.setTransformation(new Transformation(new Vector3f(0f, 0.04f, 0f),
                        new AxisAngle4f((float) Math.toRadians(90), 1f, 0f, 0f),
                        new Vector3f(0.55f, 0.55f, 0.55f), new AxisAngle4f()));
                d.setInterpolationDuration(5);
                d.setTeleportDuration(10);
            });
            player.showEntity(plugin, piece);
        } catch (RuntimeException ex) {
            done.run();
            return;
        }
        final int[] t = {0};
        final org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            t[0]++;
            int now = t[0];
            if (!player.isOnline() || !piece.isValid()) {
                piece.remove();
                task[0].cancel();
                done.run();
                return;
            }
            if (now == 8 || now == 22 || now == 36 || now == 50) {
                // a strike: the anvil rings, sparks fly, the iron jumps a little
                if (strike != null) {
                    strike.run();
                }
                player.playSound(top, Sound.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.65f, 0.9f + now / 100f);
                Vfx.only(player, () -> {
                    Vfx.spark(top.clone().add(0, 0.12, 0), HOT, 0.45);
                    Vfx.burst(top.clone().add(0, 0.1, 0), HOT, 0.35, 6);
                });
                piece.setInterpolationDelay(0);
                piece.setTransformation(new Transformation(new Vector3f(0f, 0.12f, 0f),
                        new AxisAngle4f((float) Math.toRadians(90), 1f, 0f, 0f),
                        new Vector3f(0.55f, 0.55f, 0.55f), new AxisAngle4f()));
            } else if (now == 11 || now == 25 || now == 39) {
                piece.setInterpolationDelay(0);
                piece.setTransformation(new Transformation(new Vector3f(0f, 0.04f, 0f),
                        new AxisAngle4f((float) Math.toRadians(90), 1f, 0f, 0f),
                        new Vector3f(0.55f, 0.55f, 0.55f), new AxisAngle4f()));
            }
            if (now == 53) {
                // the last strike made it: the result rises, cooling from orange to gold
                piece.setItemStack(result);
                piece.setGlowColorOverride(GOLD);
                piece.setInterpolationDelay(0);
                piece.setInterpolationDuration(14);
                piece.setTransformation(new Transformation(new Vector3f(0f, 0.55f, 0f),
                        new AxisAngle4f((float) Math.toRadians(20), 0f, 1f, 0f),
                        new Vector3f(0.7f, 0.7f, 0.7f), new AxisAngle4f()));
                player.playSound(top, Sound.BLOCK_SMITHING_TABLE_USE, SoundCategory.BLOCKS, 0.8f, 1.1f);
                Vfx.only(player, () -> Vfx.ring(top.clone().add(0, 0.05, 0), GOLD, 0.7, 14));
            }
            if (now == 72) {
                // and flies to the player
                Location eye = player.getEyeLocation().clone().add(player.getLocation().getDirection().multiply(0.6));
                Vfx.only(player, () -> Vfx.orb(top.clone().add(0, 0.55, 0), eye, GOLD, 0.18, 10));
                piece.teleport(eye.clone().add(0, -0.4, 0));
            }
            if (now >= 84) {
                piece.remove();
                task[0].cancel();
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.8f, 1.2f);
                done.run();
            }
        }, 1L, 1L);
    }
}
