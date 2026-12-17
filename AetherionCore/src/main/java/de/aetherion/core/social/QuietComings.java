package de.aetherion.core.social;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * No "X joined / left the game" lines anywhere in the network (2026-12-17, Robb: "Was auch raus sollte, ist, dass
 * dieses Spieler hat die Welt betreten oder Spieler hat die Welt verlassen. Wir bleiben hier auf dem
 * Velocity-Netzwerk"). Every change of server was a leave on one backend and a join on the next. Friends get their
 * own note instead ({@link FriendNotices}). The lines are emptied early, so a plugin that only passes on what it
 * finds (Essentials) has nothing to send, and once more at the end for one that writes its own; the chat gate drops
 * any join or leave line that still comes through.
 */
public final class QuietComings implements Listener {

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoinEarly(PlayerJoinEvent event) {
        event.joinMessage(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        event.joinMessage(null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuitEarly(PlayerQuitEvent event) {
        event.quitMessage(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        event.quitMessage(null);
    }
}
