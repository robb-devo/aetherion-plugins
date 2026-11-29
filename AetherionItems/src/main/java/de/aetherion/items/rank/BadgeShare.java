package de.aetherion.items.rank;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Leaves each player's chat prefix (rank and level badges) in the network's shared folder, {@code badges/<uuid>.txt},
 * so the hub, which runs without this plugin, shows the same badges in its chat (AetherionPit {@code HubBadges}).
 * Written when it changes: shortly after a join and on a slow timer. A tiny text file per player, off the main thread.
 */
public final class BadgeShare implements Listener {

    private final JavaPlugin plugin;
    private final RankBadgeService ranks;
    private final File dir;
    private final Map<UUID, String> written = new ConcurrentHashMap<>();

    private BadgeShare(JavaPlugin plugin, RankBadgeService ranks, File dir) {
        this.plugin = plugin;
        this.ranks = ranks;
        this.dir = dir;
    }

    /** Starts it when the shared folder can be found (Core's transfer folder sits in it). */
    public static void start(JavaPlugin plugin, RankBadgeService ranks) {
        if (ranks == null) {
            return;
        }
        Plugin core = Bukkit.getPluginManager().getPlugin("AetherionCore");
        File transfer;
        try {
            transfer = de.aetherion.core.network.ServerNames.snapshotDir(core);
        } catch (Throwable ex) {
            return;
        }
        File shared = transfer == null ? null : transfer.getParentFile();
        if (shared == null || !shared.isDirectory()) {
            plugin.getLogger().info("Badge share off: no shared folder.");
            return;
        }
        BadgeShare share = new BadgeShare(plugin, ranks, new File(shared, "badges"));
        Bukkit.getPluginManager().registerEvents(share, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, share::sweep, 200L, 600L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // the rank service paints a moment after the join; read it after that
        Bukkit.getScheduler().runTaskLater(plugin, () -> check(player), 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        written.remove(event.getPlayer().getUniqueId());
    }

    private void sweep() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            check(player);
        }
    }

    private void check(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String prefix;
        try {
            prefix = ranks.tabPrefix(player);
        } catch (RuntimeException ex) {
            return;
        }
        if (prefix == null || prefix.equals(written.get(player.getUniqueId()))) {
            return;
        }
        written.put(player.getUniqueId(), prefix);
        UUID id = player.getUniqueId();
        String text = prefix;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> write(id, text));
    }

    private void write(UUID id, String prefix) {
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) {
                return;
            }
            File target = new File(dir, id + ".txt");
            File temp = new File(dir, id + ".tmp");
            Files.writeString(temp.toPath(), prefix, StandardCharsets.UTF_8);
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException ignored) {
            // the hub then shows no badge for this player; nothing else depends on it
        }
    }
}
