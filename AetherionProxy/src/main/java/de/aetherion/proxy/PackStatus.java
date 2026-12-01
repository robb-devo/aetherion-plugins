package de.aetherion.proxy;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tells the backend a player stands on how far their resource pack is (2026-12-01).
 *
 * <p>The proxy sends the pack, so the answers of the client end here and no backend ever sees them. The hub needs
 * them: it greets a player when the pack is in, not while the prompt or the loading screen still covers the world.
 * One plugin message on {@code aetherion:pack}, a plain UTF-8 word:
 *
 * <pre>
 * offered      the proxy has sent the pack
 * accepted     the player said yes (or their client did)
 * downloaded   the file is there, the client loads it now
 * loaded       the pack is in
 * declined     the player said no
 * failed       no pack this time (download or reload failed, or the proxy has none to send)
 * </pre>
 *
 * <p>The last word of a session is kept and said again whenever the player lands on another backend, so a hub that
 * a player comes back to knows at once that the pack is in. Backends that do not listen simply drop the message.
 */
final class PackStatus {

    static final MinecraftChannelIdentifier CHANNEL = MinecraftChannelIdentifier.create("aetherion", "pack");
    static final String OFFERED = "offered";
    static final String FAILED = "failed";

    private final Map<UUID, String> last = new ConcurrentHashMap<>();

    /** the word for a client's answer, by the name of Velocity's status constant; null for one we do not pass on */
    static String word(String status) {
        return switch (status) {
            case "ACCEPTED" -> "accepted";
            case "DOWNLOADED" -> "downloaded";
            case "SUCCESSFUL" -> "loaded";
            case "DECLINED" -> "declined";
            case "FAILED_DOWNLOAD", "INVALID_URL", "FAILED_RELOAD", "DISCARDED" -> FAILED;
            default -> null;
        };
    }

    void say(Player player, String word) {
        last.put(player.getUniqueId(), word);
        send(player, word);
    }

    /** the player landed on another backend: it hears where the pack stands */
    void repeat(Player player) {
        String word = last.get(player.getUniqueId());
        if (word != null) {
            send(player, word);
        }
    }

    void forget(Player player) {
        last.remove(player.getUniqueId());
    }

    private static void send(Player player, String word) {
        player.getCurrentServer().ifPresent(server -> server.sendPluginMessage(CHANNEL, word.getBytes(StandardCharsets.UTF_8)));
    }
}
