package de.aetherion.core.api;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a rider's keys say while they sit on something (Robb 2026-12-05: a mount's gallop).
 *
 * <p>On 1.21.1 the server has no event for a rider's keys, and the client does not send its sprint key while it
 * sits on a horse (only a camel "can sprint"). It does send its steering every tick: forward/back and left/right.
 * This keeps the last of it per player, so a plugin can read "forward is held" and count a double tap.
 *
 * <p>Needs ProtocolLib; the only class that touches the packet, so Core runs without it ({@link #known} false).
 */
public final class RideInput {

    /** Steering older than this is no steering (the rider stepped off, or lags). */
    private static final long FRESH_MS = 400L;

    /** Per player: forward (bits of a float), sideways, time. */
    private static final Map<UUID, long[]> LAST = new ConcurrentHashMap<>();
    private static volatile boolean installed;

    private RideInput() {
    }

    /** Call once ProtocolLib is enabled. */
    public static void install(JavaPlugin plugin) {
        if (installed) {
            return;
        }
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(plugin, ListenerPriority.MONITOR,
                PacketType.Play.Client.STEER_VEHICLE) {
            @Override
            public void onPacketReceiving(PacketEvent event) {
                Player player = event.getPlayer();
                if (player == null || event.isPlayerTemporary()) {
                    return;
                }
                try {
                    float sideways = event.getPacket().getFloat().read(0);
                    float forward = event.getPacket().getFloat().read(1);
                    LAST.put(player.getUniqueId(), new long[] {Float.floatToIntBits(forward),
                            Float.floatToIntBits(sideways), System.currentTimeMillis()});
                } catch (RuntimeException ex) {
                    // another packet shape: no steering known for this player
                }
            }
        });
        installed = true;
    }

    /** True once the listener is up (steering can be known at all). */
    public static boolean known() {
        return installed;
    }

    /** True when this rider's steering arrived a moment ago. */
    public static boolean fresh(Player player) {
        long[] last = player == null ? null : LAST.get(player.getUniqueId());
        return last != null && System.currentTimeMillis() - last[2] <= FRESH_MS;
    }

    /** Forward key: about +1 held, about -1 back, 0 neither or nothing known. */
    public static float forward(Player player) {
        long[] last = player == null ? null : LAST.get(player.getUniqueId());
        if (last == null || System.currentTimeMillis() - last[2] > FRESH_MS) {
            return 0f;
        }
        return Float.intBitsToFloat((int) last[0]);
    }

    public static void forget(UUID playerId) {
        if (playerId != null) {
            LAST.remove(playerId);
        }
    }
}
