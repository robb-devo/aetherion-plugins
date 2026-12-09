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
 *
 * <p>{@code %aetherion_tab_sort%} (2026-12-01): the hub's tab list in the order of the game servers' (TAB sorts by
 * it, then by name): Owner, Co-Owner, Monkey, Citrus, MVP++, Beta, then everybody else by level, highest first, and
 * those without a badge last. The hub has no rank groups of its own, so the order is read off the badge: its rank
 * pill and the digits of its level pill (AetherionItems {@code RankGlyphs}). Five characters, e.g. {@code c9947} for a
 * Monkey of level 52 (levels go up to 5000, so four digits).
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
            case "chat_prefix", "tab_prefix", "nametag_prefix" -> withoutLevel(cache.get(player.getUniqueId()));
            case "tab_sort" -> sortKey(cache.get(player.getUniqueId()));
            default -> null;
        };
    }

    // AetherionItems RankGlyphs: a pill for the rank (admin, coowner, mvpplusplus, monkey, citrus, beta), then the
    // level pill: its left cap (one per title tier, 16 apart), digit glyphs cap + 2 + digit, its right cap + 1,
    // each joined by the -1 space. Never typed as characters here: the pack draws them.
    private static final int NEG = 0xEA00;
    private static final int RANK_PILLS = 0xEA10;
    private static final int LEVEL_PILLS = 0xEA20;
    /** the tab order of the rank pills, by their place in RankGlyphs: Owner, Co-Owner, MVP++, Monkey, Citrus, Beta */
    private static final String RANK_ORDER = "abecdf";

    /**
     * The badge without its level pill (2026-12-06, Robb: "auf dem Hub gibt's ja keine Level ... die kann da quasi
     * einfach weg"): the rank pill alone, as the game servers draw it, or nothing for a player without a rank. The
     * level still orders the tab list ({@link #sortKey}).
     */
    static String withoutLevel(String badge) {
        if (badge == null) {
            return "";
        }
        boolean glyphs = false;
        for (int i = 0; i < badge.length(); i++) {
            int c = badge.charAt(i);
            if (c >= RANK_PILLS && c < RANK_PILLS + 16) {
                return "\u00a7f" + (char) c + " \u00a7f";
            }
            glyphs |= c >= NEG && c < 0xEB00;
        }
        // pack badges without a rank: nothing; a text badge (ranks.badges off on the game servers) stays as it is
        return glyphs ? "" : badge;
    }

    /** {@code <rank letter><9999 - level>}: a to f for the special ranks, g for everybody else, g9999 without a badge. */
    static String sortKey(String badge) {
        char rank = 'g';
        int level = -1;
        if (badge != null) {
            for (int i = 0; i < badge.length(); i++) {
                int c = badge.charAt(i);
                if (c >= RANK_PILLS && c < RANK_PILLS + RANK_ORDER.length()) {
                    rank = RANK_ORDER.charAt(c - RANK_PILLS);
                } else if (level < 0 && c >= LEVEL_PILLS && c < 0xEB00 && (c - LEVEL_PILLS) % 16 == 0) {
                    level = levelAfter(badge, i + 1, c);
                }
            }
        }
        int sortLevel = Math.max(0, Math.min(9999, level < 0 ? 0 : level));
        return rank + String.format(java.util.Locale.ROOT, "%04d", 9999 - sortLevel);
    }

    /** The digits that follow a level pill's left cap {@code cap}, up to its right cap; 0 when there are none. */
    private static int levelAfter(String badge, int from, int cap) {
        int value = 0;
        int digits = 0;
        for (int i = from; i < badge.length() && digits < 4; i++) {
            int c = badge.charAt(i);
            if (c == NEG) {
                continue;
            }
            if (c >= cap + 2 && c <= cap + 11) {
                value = value * 10 + (c - cap - 2);
                digits++;
                continue;
            }
            break;
        }
        return digits == 0 ? 0 : value;
    }
}
