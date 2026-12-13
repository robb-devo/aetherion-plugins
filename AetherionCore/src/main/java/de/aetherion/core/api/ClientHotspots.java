package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Hot spots on a menu, for players with the Lullvane client (2026-12-13, Robb: "wenn man die Mod installiert hat, dann
 * auch mit diesem Effekt"). A spot is an area of the window, also left of it, that answers a click like one of the
 * menu's slots and glows while the mouse is on it: the mod sends the click as a normal click on that slot, so the
 * menu needs nothing new. Vanilla clients get nothing (only clients that listen on {@code lullvane:hotspots} are
 * sent to) and play the menu as before: only the slot itself is clickable, nothing glows.
 *
 * <p>The message (version 1): a version byte, a count byte, then per spot eleven shorts (big endian): the slot, the
 * hit area (x, y, width, height), the glow (x, y, width, height), two spare (0). All in GUI px from the window's top
 * left corner. Send it right after opening the window it belongs to (the mod ties it to the window open then).
 */
public final class ClientHotspots {

    public static final String CHANNEL = "lullvane:hotspots";
    private static final int VERSION = 1;
    private static final int MAX_SPOTS = 32;
    private static JavaPlugin owner;

    /** One spot: the slot a click goes to, where it answers the mouse, and where it glows. */
    public record Spot(int slot, int x, int y, int w, int h, int glowX, int glowY, int glowW, int glowH) {
    }

    private ClientHotspots() {
    }

    public static void install(JavaPlugin plugin) {
        owner = plugin;
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
    }

    /** True when this player's client takes hot spots (the Lullvane client 1.2 and later). */
    public static boolean listens(Player player) {
        return owner != null && player != null && player.getListeningPluginChannels().contains(CHANNEL);
    }

    /** Sends {@code spots} for the window the player has open now; nothing for a client without the mod. */
    public static void send(Player player, List<Spot> spots) {
        if (!listens(player) || spots == null) {
            return;
        }
        player.sendPluginMessage(owner, CHANNEL, encode(spots));
    }

    static byte[] encode(List<Spot> spots) {
        List<Spot> some = spots.size() > MAX_SPOTS ? spots.subList(0, MAX_SPOTS) : spots;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(VERSION);
            out.writeByte(some.size());
            for (Spot s : some) {
                for (int v : new int[] {s.slot(), s.x(), s.y(), s.w(), s.h(), s.glowX(), s.glowY(), s.glowW(),
                        s.glowH(), 0, 0}) {
                    out.writeShort(v);
                }
            }
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
        return bytes.toByteArray();
    }
}
