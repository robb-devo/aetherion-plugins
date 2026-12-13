package de.aetherion.quests.ui;

import de.aetherion.core.api.Vfx;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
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
 * A short tying moment in front of an NPC, for one player (about four seconds), the counterpart of {@link ForgeScene}
 * for things that are knotted instead of forged: the head floats at hand height and turns, silk winds round it in a
 * pale spiral, three knots are pulled tight (a tug and a click each), then it is what was tied, rises and flies to
 * the player. Only that player sees the display and the particles.
 */
public final class TieScene {

    private static final Color SILK = Color.fromRGB(236, 240, 255);
    private static final Color LINE = Color.fromRGB(90, 210, 230);

    private TieScene() {
    }

    /**
     * @param at     where the piece floats (hand height, between the NPC and the player)
     * @param head   what lies there first (the barb)
     * @param result what it becomes (shown, then handed over by {@code done})
     * @param done   runs at the end (give the item, speak, point onwards); also runs if the player left
     */
    public static void play(Plugin plugin, Player player, Location at, ItemStack head, ItemStack result, Runnable done) {
        ItemDisplay piece;
        try {
            piece = at.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.setItemStack(head);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setBillboard(Display.Billboard.VERTICAL);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setGlowing(true);
                d.setGlowColorOverride(SILK);
                d.setTransformation(pose(0f, 0.45f, 0f));
                d.setInterpolationDuration(6);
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
            if (now <= 46) {
                // the silk winds round the shank: a pale helix that closes in, a few points a tick
                double radius = 0.42 - now * 0.005;
                for (int k = 0; k < 3; k++) {
                    double a = (now * 3 + k) * 0.55;
                    double y = -0.25 + ((now * 3 + k) % 24) / 24.0 * 0.5;
                    de.aetherion.core.api.Vfx.particle(player, Particle.END_ROD, at.getX() + Math.cos(a) * radius, at.getY() + y,
                            at.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
                }
                if (now % 6 == 0) {
                    piece.setInterpolationDelay(0);
                    piece.setTransformation(pose(now * 0.35f, 0.45f, 0f));
                }
            }
            if (now == 14 || now == 28 || now == 42) {
                // a knot pulled tight: a tug, a click, a little burst of silk
                player.playSound(at, Sound.BLOCK_TRIPWIRE_ATTACH, SoundCategory.BLOCKS, 0.7f, 0.8f + now / 60f);
                player.playSound(at, Sound.ENTITY_LEASH_KNOT_PLACE, SoundCategory.BLOCKS, 0.6f, 1.2f);
                Vfx.only(player, () -> Vfx.burst(at, SILK, 0.3, 6));
                piece.setInterpolationDelay(0);
                piece.setTransformation(pose(now * 0.35f, 0.52f, -0.05f));
            } else if (now == 17 || now == 31) {
                piece.setInterpolationDelay(0);
                piece.setTransformation(pose(now * 0.35f, 0.45f, 0f));
            }
            if (now == 50) {
                // the last knot holds: it is a hook now, glowing like its line, and rises
                piece.setItemStack(result);
                piece.setGlowColorOverride(LINE);
                piece.setInterpolationDelay(0);
                piece.setInterpolationDuration(14);
                piece.setTransformation(pose(0.6f, 0.75f, 0.35f));
                player.playSound(at, Sound.ITEM_CROSSBOW_LOADING_END, SoundCategory.PLAYERS, 0.8f, 1.1f);
                player.playSound(at, Sound.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 0.6f, 1.3f);
                Vfx.only(player, () -> Vfx.ring(at.clone().add(0, -0.3, 0), LINE, 0.6, 14));
            }
            if (now == 68) {
                // and flies to the player
                Location eye = player.getEyeLocation().clone().add(player.getLocation().getDirection().multiply(0.6));
                Vfx.only(player, () -> Vfx.orb(at.clone().add(0, 0.35, 0), eye, LINE, 0.16, 10));
                piece.teleport(eye.clone().add(0, -0.4, 0));
            }
            if (now >= 80) {
                piece.remove();
                task[0].cancel();
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.8f, 1.2f);
                done.run();
            }
        }, 1L, 1L);
    }

    private static Transformation pose(float turn, float scale, float lift) {
        return new Transformation(new Vector3f(0f, lift, 0f), new AxisAngle4f(turn, 0f, 1f, 0f),
                new Vector3f(scale, scale, scale), new AxisAngle4f());
    }
}
