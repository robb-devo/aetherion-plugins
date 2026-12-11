package de.aetherion.bossengine.combat;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Where a player is going. A boss that throws something at a player aims at where he will be, not where he stood
 * (Robb 2026-12-11: "starke Attacken dürfen schon auf den Spieler gerichtet sein"). Every player's walk is sampled
 * once a tick and smoothed, so a boss can lead a running target; the lead is a share of the path, so a player who
 * turns or stops still gets out of a ring that has stopped following him.
 */
public final class Aim {

    /** A step longer than this in one tick is a teleport, not a walk: it is not counted as speed. */
    private static final double JUMP = 2.5;
    /** How much of the newest step goes into the smoothed walk (the rest is the walk so far). */
    private static final double SMOOTH = 0.35;
    /** The fastest walk that is believed, blocks a tick (a sprint jump is about 0.36). */
    private static final double TOP = 0.5;

    private static final Map<UUID, Track> TRACKS = new HashMap<>();
    private static BukkitTask task;

    private Aim() {
    }

    /** Starts the sampling, once. */
    public static void start(Plugin plugin) {
        if (task != null) {
            return;
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, Aim::sample, 1L, 1L);
    }

    public static void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        TRACKS.clear();
    }

    private static void sample() {
        Map<UUID, Track> seen = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Location at = player.getLocation();
            Track track = TRACKS.get(player.getUniqueId());
            if (track == null || track.world != at.getWorld()) {
                track = new Track(at);
            } else {
                Vector step = new Vector(at.getX() - track.x, 0, at.getZ() - track.z);
                if (step.lengthSquared() > JUMP * JUMP) {
                    step = new Vector();
                    track.walk = new Vector();
                }
                track.walk = track.walk.multiply(1.0 - SMOOTH).add(step.multiply(SMOOTH));
                if (track.walk.lengthSquared() > TOP * TOP) {
                    track.walk.normalize().multiply(TOP);
                }
                track.x = at.getX();
                track.z = at.getZ();
            }
            seen.put(player.getUniqueId(), track);
        }
        TRACKS.clear();
        TRACKS.putAll(seen);
    }

    /** The player's smoothed walk, blocks a tick, flat. Zero when unknown. */
    public static Vector walk(Player player) {
        Track track = player == null ? null : TRACKS.get(player.getUniqueId());
        return track == null ? new Vector() : track.walk.clone();
    }

    /**
     * Where the player will stand in {@code ticks} ticks if he keeps walking, times {@code share} (0 = where he
     * stands, 1 = the whole way). Flat: the height is where he stands now.
     */
    public static Location lead(Player player, double ticks, double share) {
        Location at = player.getLocation().clone();
        if (ticks <= 0 || share <= 0) {
            return at;
        }
        return at.add(walk(player).multiply(ticks * share));
    }

    private static final class Track {
        private final World world;
        private double x;
        private double z;
        private Vector walk = new Vector();

        private Track(Location at) {
            this.world = at.getWorld();
            this.x = at.getX();
            this.z = at.getZ();
        }
    }
}
