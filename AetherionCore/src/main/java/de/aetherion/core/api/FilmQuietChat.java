package de.aetherion.core.api;

import io.papermc.paper.event.player.AsyncChatEvent;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * What other players type does not reach somebody who is on a film camera (see {@link FilmQuiet}). A signed chat
 * line cannot be handed over late, so it is simply not shown to them; everybody else reads it as always.
 */
public final class FilmQuietChat implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        try {
            event.viewers().removeIf(viewer -> viewer instanceof Player player
                    && !player.equals(event.getPlayer()) && HudStage.filmAge(player) >= 0);
        } catch (UnsupportedOperationException ignored) {
            // a plugin fixed the viewers: nothing to take out
        }
    }
}
