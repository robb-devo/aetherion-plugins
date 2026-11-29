package de.aetherion.pit.placeholder;

import de.aetherion.pit.AetherionPit;

import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code %aetherion_chat_prefix%} (also {@code tab_prefix}, {@code nametag_prefix}) on the hub, which runs without
 * AetherionItems: the hub's chat format asks for it, and without an answer the raw placeholder stood in every chat
 * line. The badges are the ones the game servers show: AetherionItems leaves each player's prefix in the shared
 * folder ({@code badges/<uuid>.txt}); this reads it at the join and every minute. No file: no badge.
 */
public final class HubBadges extends PlaceholderExpansion implements Listener {

    private final AetherionPit plugin;
    private final File dir;
    private final Map<UUID, String> cache = new ConcurrentHashMap<>();

    private HubBadges(AetherionPit plugin, File dir) {
        this.plugin = plugin;
        this.dir = dir;
    }

    /** Registers only where nothing else answers {@code %aetherion_...%} (on a game server AetherionItems does). */
    public static void tryRegister(AetherionPit plugin) {
        Plugin papi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
        if (papi == null || !papi.isEnabled() || Bukkit.getPluginManager().getPlugin("AetherionItems") != null) {
            return;
        }
        try {
            if (PlaceholderAPI.isRegistered("aetherion")) {
                return;
            }
            File transfer = de.aetherion.core.network.ServerNames.snapshotDir(Bukkit.getPluginManager().getPlugin("AetherionCore"));
            File shared = transfer == null ? null : transfer.getParentFile();
            if (shared == null) {
                return;
            }
            HubBadges badges = new HubBadges(plugin, new File(shared, "badges"));
            if (badges.register()) {
                Bukkit.getPluginManager().registerEvents(badges, plugin);
                Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, badges::refreshOnline, 40L, 1200L);
                plugin.getLogger().info("PlaceholderAPI: %aetherion_chat_prefix% from the shared badges.");
            }
        } catch (Throwable ex) {
            plugin.getLogger().warning("Hub badges failed: " + ex.getMessage());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> read(id));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cache.remove(event.getPlayer().getUniqueId());
    }

    private void refreshOnline() {
        for (UUID id : cache.keySet().toArray(new UUID[0])) {
            read(id);
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!cache.containsKey(player.getUniqueId())) {
                read(player.getUniqueId());
            }
        }
    }

    private void read(UUID id) {
        File file = new File(dir, id + ".txt");
        try {
            String text = file.isFile() ? Files.readString(file.toPath(), StandardCharsets.UTF_8) : "";
            // one line of legacy text, nothing that could break a chat line
            text = text.replace("\n", "").replace("\r", "").replace("%", "");
            cache.put(id, text.length() > 200 ? "" : text);
        } catch (Exception ex) {
            cache.put(id, "");
        }
    }

    @Override
    public String getIdentifier() {
        return "aetherion";
    }

    @Override
    public String getAuthor() {
        return "Aetherion";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onPlaceholderRequest(Player player, String params) {
        if (player == null || params == null) {
            return "";
        }
        return switch (params.toLowerCase(java.util.Locale.ROOT)) {
            case "chat_prefix", "tab_prefix", "nametag_prefix" -> cache.getOrDefault(player.getUniqueId(), "");
            default -> null;
        };
    }
}
