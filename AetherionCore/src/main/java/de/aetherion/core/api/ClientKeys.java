package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The keys a player really uses, as the Lullvane client reports them.
 *
 * <p>Our HUD draws its text itself, so it cannot let the client fill in a key binding the way a chat line can. Until
 * now every hint named the default key ("Sneak [Shift]"), which is wrong for everybody who moved it. The Lullvane
 * client sends its bindings on the {@code lullvane:keys} channel after joining and whenever one changes; a hint then
 * asks {@link #label} and falls back to the default for players without the client.
 *
 * <p>The message (version 1): a version byte, a count, then per key three strings: the binding ({@code key.sneak}),
 * the bound key ({@code key.keyboard.left.shift}) and that key's name in the player's language ("Left Shift").
 * Everything a client sends is checked and trimmed here; a message that does not parse is dropped whole.
 */
public final class ClientKeys implements PluginMessageListener, Listener {

    public static final String CHANNEL = "lullvane:keys";
    private static final int VERSION = 1;
    private static final int MAX_KEYS = 64;
    private static final int MAX_LABEL = 14;
    private static final Map<UUID, Map<String, Key>> KEYS = new ConcurrentHashMap<>();

    /** One reported binding: the bound key's id and its name on the player's keyboard. */
    public record Key(String key, String label) {
        public boolean unbound() {
            return key.endsWith(".unknown");
        }
    }

    private ClientKeys() {
    }

    public static void install(JavaPlugin plugin) {
        ClientKeys keys = new ClientKeys();
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, keys);
        Bukkit.getPluginManager().registerEvents(keys, plugin);
    }

    /** True when this player's client told us its keys (the Lullvane client). */
    public static boolean known(Player player) {
        return player != null && KEYS.containsKey(player.getUniqueId());
    }

    /** What the player bound {@code binding} ({@code key.sneak}) to, or null when the client never said. */
    public static Key key(Player player, String binding) {
        if (player == null || binding == null) {
            return null;
        }
        Map<String, Key> keys = KEYS.get(player.getUniqueId());
        return keys == null ? null : keys.get(binding);
    }

    /**
     * The name of the key the player presses for {@code binding}, in the player's network language, or
     * {@code fallback} (the default key in words) when the client never said or the binding is unbound.
     *
     * <p>Keys without a letter on them (Shift, Space, the mouse buttons) get our own short words, the same in every
     * hint. A key with a character on it takes the name the client sent: only the client knows the keyboard layout
     * (the key Minecraft calls Z is the Y of a German keyboard).
     */
    public static String label(Player player, String binding, String fallback) {
        Key key = key(player, binding);
        if (key == null || key.unbound()) {
            return fallback;
        }
        String named = named(key.key(), german(player));
        if (named != null) {
            return named;
        }
        return key.label().isEmpty() ? fallback : key.label();
    }

    private static boolean german(Player player) {
        try {
            return AetherServices.german(player);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** Our word for a key that has no character printed on it, or null for every other key. */
    static String named(String key, boolean german) {
        return switch (key) {
            case "key.mouse.left" -> german ? "Linksklick" : "Left click";
            case "key.mouse.right" -> german ? "Rechtsklick" : "Right click";
            case "key.mouse.middle" -> german ? "Mausrad-Klick" : "Middle click";
            case "key.mouse.4" -> german ? "Maustaste 4" : "Mouse 4";
            case "key.mouse.5" -> german ? "Maustaste 5" : "Mouse 5";
            case "key.keyboard.left.shift" -> "Shift";
            case "key.keyboard.right.shift" -> german ? "Shift rechts" : "Right Shift";
            case "key.keyboard.left.control" -> german ? "Strg" : "Ctrl";
            case "key.keyboard.right.control" -> german ? "Strg rechts" : "Right Ctrl";
            case "key.keyboard.left.alt" -> "Alt";
            case "key.keyboard.right.alt" -> german ? "Alt Gr" : "Right Alt";
            case "key.keyboard.space" -> german ? "Leertaste" : "Space";
            case "key.keyboard.tab" -> "Tab";
            case "key.keyboard.caps.lock" -> german ? "Feststelltaste" : "Caps Lock";
            case "key.keyboard.enter" -> "Enter";
            case "key.keyboard.backspace" -> german ? "Rücktaste" : "Backspace";
            case "key.keyboard.up" -> german ? "Pfeil hoch" : "Up";
            case "key.keyboard.down" -> german ? "Pfeil runter" : "Down";
            case "key.keyboard.left" -> german ? "Pfeil links" : "Left";
            case "key.keyboard.right" -> german ? "Pfeil rechts" : "Right";
            default -> null;
        };
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel) || player == null || message == null) {
            return;
        }
        Map<String, Key> keys = parse(message);
        if (keys != null) {
            KEYS.put(player.getUniqueId(), keys);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        KEYS.remove(event.getPlayer().getUniqueId());
    }

    /** The bindings in {@code message}, or null when it is not a version 1 key report. */
    static Map<String, Key> parse(byte[] message) {
        try {
            Reader in = new Reader(message);
            if (in.u8() != VERSION) {
                return null;
            }
            int count = in.varInt();
            if (count < 0 || count > MAX_KEYS) {
                return null;
            }
            Map<String, Key> out = new HashMap<>();
            for (int i = 0; i < count; i++) {
                String binding = in.string(64);
                String key = in.string(64);
                String label = clean(in.string(48));
                if (binding.matches("key\\.[A-Za-z0-9_.]{1,40}") && key.matches("[a-z0-9_.]{1,60}")) {
                    out.put(binding, new Key(key, label));
                }
            }
            return in.done() ? Map.copyOf(out) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /**
     * A key name as a hint can show it: no colour codes, placeholders or control characters (a client could send
     * anything), Latin letters only, short enough for a HUD line.
     */
    static String clean(String label) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < label.length() && out.length() < MAX_LABEL; i++) {
            char c = label.charAt(i);
            if (c == '§') {
                i++; // the code letter goes with it
                continue;
            }
            if (c == '{' || c == '}' || c == '<' || c == '>' || Character.isISOControl(c)
                    || Character.isSurrogate(c) || c > 0x24F) {
                continue;
            }
            out.append(c);
        }
        return out.toString().trim();
    }

    /** Minecraft's wire format: var-ints and length-prefixed UTF-8 strings. */
    private static final class Reader {
        private final byte[] data;
        private int at;

        Reader(byte[] data) {
            this.data = data;
        }

        int u8() {
            if (at >= data.length) {
                throw new IllegalArgumentException("short");
            }
            return data[at++] & 0xFF;
        }

        int varInt() {
            int value = 0;
            for (int shift = 0; shift < 35; shift += 7) {
                int b = u8();
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return value;
                }
            }
            throw new IllegalArgumentException("var-int too long");
        }

        String string(int maxChars) {
            int bytes = varInt();
            if (bytes < 0 || bytes > maxChars * 3 || at + bytes > data.length) {
                throw new IllegalArgumentException("string");
            }
            String s = new String(data, at, bytes, StandardCharsets.UTF_8);
            at += bytes;
            if (s.length() > maxChars) {
                throw new IllegalArgumentException("string too long");
            }
            return s;
        }

        boolean done() {
            return at == data.length;
        }
    }
}
