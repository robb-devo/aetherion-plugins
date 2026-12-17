package de.aetherion.core.tab;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.bukkit.scheduler.BukkitTask;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The tab list's header and footer for the whole network, drawn by the pack (2026-12-06, Robb: "visuell extrem
 * gepolished, nicht einfach nur Text"). Since 2026-12-13 the whole list is ONE panel in the HUD's ink and brass: the
 * pack's rendertype_gui shader draws it from the overlay's three frame fills (Robb: every row looked like a strip of
 * its own), so header and footer only carry what sits on it. Header: the LULLVANE wordmark (gen_brand.py, hand-set
 * pixels), the server's name between two brass rules, and a last line as wide as the panel's least width with the
 * gem on the groove. Footer: players online on the network and the player's own ping. Art and line grid:
 * {@code AetherionItems/tools/gen_tab_art.py}; every number here is mirrored there (it prints them).
 *
 * <p>The client centres every header and footer line on its own (9 px per line), so a picture on one line and the
 * text that sits in it on another share the middle by themselves; the fonts place each glyph's height inside the
 * picture. TAB's own header-footer must be off where this runs (they would overwrite each other); TAB keeps the
 * player rows (rank prefix, sorting, the layout).
 *
 * <p>Players online is the whole network's count (the proxy's {@code PlayerCount ALL}, asked every few seconds),
 * this server's own count until the proxy has answered. A player's lines are sent again only when they changed.
 */
public final class TabFrame implements Listener, PluginMessageListener {

    static final Key ART = Key.key("aetherion", "tab");
    static final Key NAME = Key.key("aetherion", "tab_name");
    static final Key STAT = Key.key("aetherion", "tab_stat");

    // gen_tab_art.py: CP_HEAD, CP_WORD, CP_RULE_L, CP_RULE_R, CP_PEOPLE, CP_PING (+0..3), CP_GEM
    static final char HEAD = '';
    static final char WORD = '';
    static final char RULE_LEFT = '';
    static final char RULE_RIGHT = '';
    static final char PEOPLE = '';
    static final char PING = '';
    static final char GEM = '';
    /** gen_tab_art.py head_layout() for the wordmark (it prints them), FOOT_LINES; rendertype_gui.fsh's LIST_TOP
     * is 10 + 9 * HEAD_LINES, so the header must have exactly this many lines. */
    static final int HEAD_LINES = 8;
    static final int NAME_LINE = 5;
    static final int FOOT_LINES = 2;
    /** The name between its rules stays well inside the panel; the 5x7 lettering advances 6 px a letter. */
    static final int NAME_MAX = 15;

    static final TextColor GOLD = TextColor.color(0xF2C94C);
    /** The soft light of the labels: warm paper since the UI pass (2026-12-12), once lavender (hence the name). */
    static final TextColor LAVENDER = TextColor.color(0xF6E3B4);
    static final TextColor WHITE = NamedTextColor.WHITE;
    static final TextColor PING_GOOD = TextColor.color(0x62D977);
    static final TextColor PING_FAIR = TextColor.color(0xF2C94C);
    static final TextColor PING_SLOW = TextColor.color(0xF08A2C);
    static final TextColor PING_BAD = TextColor.color(0xE0404E);

    private static final String CHANNEL = "BungeeCord";
    private static final long TICK = 20L;
    /** How often the proxy is asked for the network's count, in ticks. */
    private static final long COUNT_EVERY = 100L;
    /** A proxy answer older than this no longer counts, in ticks (the proxy went quiet). */
    private static final long COUNT_STALE = 600L;

    private final JavaPlugin plugin;
    private final Supplier<String> server;
    private final String configuredName;
    private final Map<UUID, String> sent = new ConcurrentHashMap<>();
    private volatile int networkCount = -1;
    private volatile long countAt;
    private long clock;
    private String headerFor = null;
    private Component header = Component.empty();
    private BukkitTask task;

    private TabFrame(JavaPlugin plugin, Supplier<String> server) {
        this.plugin = plugin;
        this.server = server;
        String name = plugin.getConfig().getString("tab-frame.name", "");
        this.configuredName = name == null ? "" : name.trim();
    }

    /** Core's enable: on unless {@code tab-frame.enabled: false}. Null when off. */
    public static TabFrame install(JavaPlugin plugin, Supplier<String> server) {
        if (!plugin.getConfig().getBoolean("tab-frame.enabled", true)) {
            plugin.getLogger().info("Tab frame: off (tab-frame.enabled: false), the tab list keeps whatever TAB sends.");
            return null;
        }
        TabFrame frame = new TabFrame(plugin, server);
        Bukkit.getPluginManager().registerEvents(frame, plugin);
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, frame);
        frame.task = Bukkit.getScheduler().runTaskTimer(plugin, frame::tick, TICK, TICK);
        plugin.getLogger().info("Tab frame: on, the pack draws header and footer (" + frame.name() + ").");
        return frame;
    }

    public void uninstall() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        HandlerList.unregisterAll(this);
        Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, CHANNEL, this);
        sent.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        sent.remove(player.getUniqueId());
        // after TAB and the other joins had their say; and once more when the ping has settled
        Bukkit.getScheduler().runTaskLater(plugin, () -> paint(player), 10L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                askCount(player);
            }
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sent.remove(event.getPlayer().getUniqueId());
    }

    private void tick() {
        clock += TICK;
        if (clock % COUNT_EVERY == 0) {
            for (Player any : Bukkit.getOnlinePlayers()) {
                askCount(any);
                break;
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            paint(player);
        }
    }

    private void paint(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String name = name();
        int online = online();
        int bars = bars(player.getPing());
        int ping = Math.max(0, Math.min(9999, player.getPing()));
        String key = name + '|' + online + '|' + bars + '|' + ping;
        if (key.equals(sent.get(player.getUniqueId()))) {
            return;
        }
        sent.put(player.getUniqueId(), key);
        player.sendPlayerListHeaderAndFooter(header(name), footer(online, ping, bars));
    }

    private Component header(String name) {
        if (!name.equals(headerFor)) {
            headerFor = name;
            header = buildHeader(name);
        }
        return header;
    }

    /** The header's lines: the wordmark, the name between its rules on {@link #NAME_LINE}, the width glyph last. */
    static Component buildHeader(String name) {
        TextComponent.Builder out = Component.text();
        for (int line = 0; line < HEAD_LINES; line++) {
            if (line > 0) {
                out.append(Component.newline());
            }
            if (line == 0) {
                out.append(art(String.valueOf(WORD)));
            } else if (line == NAME_LINE && !name.isEmpty()) {
                out.append(Component.text(RULE_LEFT + " ", WHITE).font(NAME))
                        .append(Component.text(name, GOLD).font(NAME))
                        .append(Component.text(" " + RULE_RIGHT, WHITE).font(NAME));
            } else if (line == HEAD_LINES - 1) {
                out.append(art(String.valueOf(HEAD)));
            } else {
                out.append(Component.text(" "));
            }
        }
        return out.build();
    }

    /** The footer's lines: players online and ping, then air for the panel's foot. */
    static Component buildFooter(int online, int ping, int bars) {
        TextComponent.Builder out = Component.text()
                .append(Component.text(PEOPLE + " ", WHITE).font(STAT))
                .append(Component.text(Integer.toString(Math.max(0, online)), GOLD).font(STAT))
                .append(Component.text(" ONLINE   ", LAVENDER).font(STAT))
                .append(Component.text(String.valueOf(GEM), WHITE).font(STAT))
                .append(Component.text("   " + (char) (PING + Math.max(0, Math.min(3, bars - 1))) + " ",
                        pingColour(bars)).font(STAT))
                .append(Component.text(Integer.toString(ping), GOLD).font(STAT))
                .append(Component.text(" MS", LAVENDER).font(STAT));
        for (int line = 1; line < FOOT_LINES; line++) {
            out.append(Component.newline()).append(Component.text(" "));
        }
        return out.build();
    }

    private static Component footer(int online, int ping, int bars) {
        return buildFooter(online, ping, bars);
    }

    private static Component art(String glyphs) {
        return Component.text(glyphs, WHITE).font(ART);
    }

    /** Lit bars of the ping icon: 4 up to 60 ms, 3 up to 120, 2 up to 250, else 1. */
    static int bars(int ping) {
        if (ping < 0) {
            return 1;
        }
        return ping <= 60 ? 4 : ping <= 120 ? 3 : ping <= 250 ? 2 : 1;
    }

    static TextColor pingColour(int bars) {
        return switch (bars) {
            case 4 -> PING_GOOD;
            case 3 -> PING_FAIR;
            case 2 -> PING_SLOW;
            default -> PING_BAD;
        };
    }

    private int online() {
        int local = Bukkit.getOnlinePlayers().size();
        if (networkCount >= 0 && clock - countAt <= COUNT_STALE) {
            return Math.max(local, networkCount);
        }
        return local;
    }

    /** The plaque's words: {@code tab-frame.name}, else the server's role. */
    String name() {
        if (!configuredName.isEmpty()) {
            return lettering(configuredName);
        }
        String alias = server == null ? "" : server.get();
        return lettering(roleName(alias));
    }

    static String roleName(String alias) {
        String a = alias == null ? "" : alias.trim().toLowerCase(Locale.ROOT);
        return switch (a) {
            case "hub" -> "HUB";
            case "mmo-r" -> "THE REALM";
            case "mmo-d", "mmo-d1", "mmo-d2", "mmo-d3" -> "DUNGEONS";
            case "mmo-c" -> "EXILE";
            case "mmo-i" -> "ISLANDS";
            case "mmo-m" -> "THE MINES";
            case "mmo-t" -> "MORNINGBELL";
            default -> a.isEmpty() ? "" : a;
        };
    }

    /** Upper case in the 5x7 alphabet (umlauts folded, anything else dropped), cut to the plaque. */
    static String lettering(String raw) {
        if (raw == null) {
            return "";
        }
        String up = raw.toUpperCase(Locale.ROOT)
                .replace("Ä", "A").replace("Ö", "O").replace("Ü", "U").replace("ß", "SS");
        StringBuilder out = new StringBuilder(up.length());
        for (int i = 0; i < up.length(); i++) {
            char c = up.charAt(i);
            if (c == ' ' || c == '_' || c == '-') {
                if (out.length() > 0 && out.charAt(out.length() - 1) != ' ') {
                    out.append(' ');
                }
            } else if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || "'.():/".indexOf(c) >= 0) {
                out.append(c);
            }
        }
        String text = out.toString().trim();
        return text.length() > NAME_MAX ? text.substring(0, NAME_MAX).trim() : text;
    }

    private void askCount(Player via) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeUTF("PlayerCount");
            out.writeUTF("ALL");
            via.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
        } catch (IOException | RuntimeException ignored) {
            // no proxy answer: the local count stands
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel)) {
            return;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(message))) {
            if (!"PlayerCount".equals(in.readUTF())) {
                return;
            }
            if (!"ALL".equals(in.readUTF())) {
                return;
            }
            networkCount = in.readInt();
            countAt = clock;
        } catch (IOException | RuntimeException ignored) {
            // another plugin's message on the same channel
        }
    }
}
