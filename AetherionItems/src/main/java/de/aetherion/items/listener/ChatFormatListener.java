package de.aetherion.items.listener;

import de.aetherion.items.AetherionItems;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/**
 * One chat line: the rank badges, the plain name, the message.
 *
 * <p>The name is never the display name ({@code %1$s}): a player with a cosmetic rank carries the badges in the
 * display name as well (RankBadgeService paints it for the scoreboard), and on servers without Essentials the
 * line then showed the badges twice (Robb on the islands, 2026-11-29).
 */
public final class ChatFormatListener implements Listener {

    private final AetherionItems plugin;

    public ChatFormatListener(AetherionItems plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String name = plugin.ranks() == null ? "§f" + player.getName() : plugin.ranks().nametag(player);
        event.setFormat(escape(name) + "§7: §f%2$s");
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("%", "%%");
    }
}
