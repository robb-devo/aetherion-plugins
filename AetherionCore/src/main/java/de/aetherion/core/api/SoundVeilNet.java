package de.aetherion.core.api;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** The packet side of {@link SoundVeil}: the only class of it that touches ProtocolLib, so Core runs without it. */
public final class SoundVeilNet {

    private SoundVeilNet() {
    }

    /** Call once ProtocolLib is enabled. */
    public static void install(JavaPlugin plugin) {
        SoundVeil.start(plugin);
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(plugin, ListenerPriority.HIGH,
                PacketType.Play.Server.NAMED_SOUND_EFFECT, PacketType.Play.Server.ENTITY_SOUND) {
            @Override
            public void onPacketSending(PacketEvent event) {
                Player viewer = event.getPlayer();
                if (viewer == null || event.isCancelled() || SoundVeil.VEILS.isEmpty()
                        || !SoundVeil.VEILS.containsKey(viewer.getUniqueId())) {
                    return;
                }
                PacketContainer packet = event.getPacket();
                try {
                    if (event.getPacketType() == PacketType.Play.Server.ENTITY_SOUND) {
                        if (!SoundVeil.hearsEntity(viewer.getUniqueId(), packet.getIntegers().read(0))) {
                            event.setCancelled(true);
                        }
                        return;
                    }
                    // ClientboundSoundPacket: x, y, z as fixed point (eighths of a block)
                    double x = packet.getIntegers().read(0) / 8.0;
                    double y = packet.getIntegers().read(1) / 8.0;
                    double z = packet.getIntegers().read(2) / 8.0;
                    if (!SoundVeil.hears(viewer.getUniqueId(), x, y, z)) {
                        event.setCancelled(true);
                    }
                } catch (RuntimeException ignored) {
                    // a packet shape we do not know: let it through
                }
            }
        });
        plugin.getLogger().info("Sound veil on: a player alone in an arena hears only their own fight.");
    }
}
