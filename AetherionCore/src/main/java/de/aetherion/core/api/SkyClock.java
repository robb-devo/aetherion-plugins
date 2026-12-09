package de.aetherion.core.api;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * A player's own hour of the day, shown at once.
 *
 * <p>Bukkit's per-player time only reaches the client with the server's time packet, once a second: a sky moved
 * that way jumps. With ProtocolLib the hour is also sent the moment it is set, so a fight can glide the sun down
 * over a few seconds. Without ProtocolLib the hour is still set, it only arrives in steps.
 */
public final class SkyClock {

    private static volatile boolean broken;

    private SkyClock() {
    }

    /** {@code player} sees this hour (0..24000) from now on, until {@link #reset}. */
    public static void show(Player player, long hour) {
        if (player == null || !player.isOnline()) {
            return;
        }
        long time = ((hour % 24_000L) + 24_000L) % 24_000L;
        player.setPlayerTime(time, false);
        send(player, time);
    }

    /** {@code player} sees the world's own hour again. */
    public static void reset(Player player) {
        if (player == null) {
            return;
        }
        player.resetPlayerTime();
        if (player.isOnline()) {
            send(player, player.getWorld().getTime());
        }
    }

    private static void send(Player player, long time) {
        if (broken || !Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
            return;
        }
        try {
            Wire.send(player, time);
        } catch (RuntimeException | LinkageError failure) {
            // a packet layout this build does not know: the once-a-second packet still carries the hour
            broken = true;
        }
    }

    /** Only loaded when ProtocolLib is there. */
    private static final class Wire {
        static void send(Player player, long time) {
            PacketContainer packet = ProtocolLibrary.getProtocolManager().createPacket(PacketType.Play.Server.UPDATE_TIME);
            packet.getLongs().write(0, player.getWorld().getFullTime());
            packet.getLongs().write(1, time);
            ProtocolLibrary.getProtocolManager().sendServerPacket(player, packet);
        }
    }
}
