package de.aetherion.core.api;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * No chat over a film (Robb 2026-12-05: "wenn möglich, in cutscenes chat sichtbarkeit deaktivieren").
 *
 * <p>While a player is on a film camera ({@link HudStage#filmAge}), every system chat line any plugin sends them is
 * held back and handed over when the film is over, in order: nothing is lost, it just does not run through the
 * picture. Lines over the hotbar (the ActionBar) pass, they are part of the HUD. What other players type is not
 * shown to somebody in a film at all ({@link FilmQuietChat}); signed chat cannot be delivered late.
 *
 * <p>The keys (opening the chat, the inventory, F5) are the client's own: a server cannot lock them.
 *
 * <p>Needs ProtocolLib; the only class that touches it for this, so Core runs without it.
 */
public final class FilmQuiet {

    /** At most this many lines wait for the end of a film (the oldest go first when there are more). */
    private static final int HOLD = 40;

    private static final Map<UUID, List<PacketContainer>> HELD = new ConcurrentHashMap<>();

    private FilmQuiet() {
    }

    /** Call once ProtocolLib is enabled. */
    public static void install(JavaPlugin plugin) {
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(plugin, ListenerPriority.HIGHEST,
                PacketType.Play.Server.SYSTEM_CHAT) {
            @Override
            public void onPacketSending(PacketEvent event) {
                hold(event);
            }
        });
        Bukkit.getScheduler().runTaskTimer(plugin, FilmQuiet::release, 20L, 10L);
        plugin.getLogger().info("Films are quiet: chat lines wait until the film is over.");
    }

    private static void hold(PacketEvent event) {
        Player player = event.getPlayer();
        if (player == null || event.isCancelled() || HudStage.filmAge(player) < 0) {
            return;
        }
        PacketContainer packet = event.getPacket();
        try {
            if (packet.getBooleans().size() > 0 && Boolean.TRUE.equals(packet.getBooleans().read(0))) {
                // over the hotbar: part of the HUD
                return;
            }
        } catch (RuntimeException ex) {
            return;
        }
        List<PacketContainer> held = HELD.computeIfAbsent(player.getUniqueId(), id -> new ArrayList<>());
        synchronized (held) {
            if (held.size() >= HOLD) {
                held.remove(0);
            }
            held.add(packet);
        }
        event.setCancelled(true);
    }

    /** Main thread, twice a second: films that are over hand their lines over. */
    private static void release() {
        if (HELD.isEmpty()) {
            return;
        }
        for (UUID id : new ArrayList<>(HELD.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                HELD.remove(id);
                continue;
            }
            if (HudStage.filmAge(player) >= 0) {
                continue;
            }
            List<PacketContainer> held = HELD.remove(id);
            if (held == null) {
                continue;
            }
            List<PacketContainer> lines;
            synchronized (held) {
                lines = new ArrayList<>(held);
            }
            for (PacketContainer line : lines) {
                try {
                    ProtocolLibrary.getProtocolManager().sendServerPacket(player, line, false);
                } catch (RuntimeException ex) {
                    // a line that cannot be sent late is dropped; the film stayed clean
                }
            }
        }
    }
}
