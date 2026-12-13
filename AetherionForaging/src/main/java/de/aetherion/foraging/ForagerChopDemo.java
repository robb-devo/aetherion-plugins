package de.aetherion.foraging;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.UUID;

/**
 * Slow, readable chop tutorial next to the Forager (A-51: aim the fall, no timing bar).
 * Beats are spaced so speech, the lane and the fall never hit at once.
 * <p>
 * Watching is optional: chopping is open from the first tick (people go straight for a tree and only got
 * "watch first" errors), and a chop of the player's own ends the demo.
 */
public final class ForagerChopDemo {

    private static final java.util.Set<UUID> RUNNING = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private ForagerChopDemo() {
    }

    public static boolean isRunning(Player player) {
        return player != null && RUNNING.contains(player.getUniqueId());
    }

    /** Quit mid-demo: drop the running flag; chop stays locked until they finish a demo. */
    public static void releaseOnQuit(Player player) {
        if (player != null) {
            RUNNING.remove(player.getUniqueId());
        }
    }

    private static void cleanup(AetherionForaging plugin, Player viewer) {
        if (plugin != null && plugin.hud() != null) {
            plugin.hud().hide(viewer);
        }
        if (viewer != null) {
            RUNNING.remove(viewer.getUniqueId());
        }
    }

    private static void glowTrunk(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        de.aetherion.core.api.Vfx.puff(at, Particle.HAPPY_VILLAGER, 8, Math.max(0.25, 0.25), null);
        world.playSound(at, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.35f, 1.4f);
    }

    private static void swingFx(World world, Location from, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location origin = from != null ? from.clone().add(0, 1.2, 0) : at;
        world.playSound(origin, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.55f, 0.85f);
        de.aetherion.core.api.Vfx.puff(at, Particle.SWEEP_ATTACK, 1, Math.max(0, 0), null);
        de.aetherion.core.api.Vfx.puff(at, Particle.BLOCK, 8, Math.max(0.15, 0.15), Material.OAK_LOG.createBlockData());
        if (from != null) {
            Vector dir = at.toVector().subtract(from.toVector());
            if (dir.lengthSquared() > 0.01) {
                dir.normalize();
                Location mid = from.clone().add(0, 1.0, 0).add(dir.multiply(0.8));
                de.aetherion.core.api.Vfx.puff(mid, Particle.CRIT, 4, Math.max(0.08, 0.08), null);
            }
        }
    }
}
