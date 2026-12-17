package de.aetherion.core.social;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.AetherServices;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * A friend came into the network or left it (2026-12-17, Robb, in place of the "joined / left the game" lines he had
 * removed: "man kann ja auch Freunde machen ... Freund joint, dass man sieht, yo, Friend joint, vielleicht auch, wo
 * die gerade sind"). Each backend tells its own players, from {@link Presence}: a note under the compass with the
 * friend's name and where they are. A change of server is no news. Where the pack HUD does not draw (the lobby) it
 * is one short line in the chat, the way the chat gate keeps news about people.
 */
public final class FriendNotices {

    /** The chat line's mark, kept by the chat gate. */
    public static final String MARK_EN = "Friend > ";
    public static final String MARK_DE = "Freund > ";

    private FriendNotices() {
    }

    public static void install() {
        Presence.watch(FriendNotices::tell);
    }

    private static void tell(Presence.Seen seen, boolean arrived) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getUniqueId().equals(seen.id())) {
                continue;
            }
            if (!FriendBook.areFriends(player.getUniqueId(), seen.id())) {
                continue;
            }
            boolean de = german(player);
            String name = seen.name() == null || seen.name().isEmpty() ? "?" : seen.name();
            String place = Presence.place(seen);
            Component title = Component.text(arrived ? (de ? "Freund online" : "Friend online")
                    : (de ? "Freund offline" : "Friend offline"), NamedTextColor.WHITE);
            TextColor accent = arrived ? NamedTextColor.GREEN : NamedTextColor.GRAY;
            List<Component> rows = arrived
                    ? List.of(Component.text(name, NamedTextColor.WHITE)
                            .append(Component.text(" · " + place, NamedTextColor.GRAY)))
                    : List.of(Component.text(name, NamedTextColor.GRAY));
            if (!HudNotes.show(player, arrived ? BarChrome.Icon.STAR : BarChrome.Icon.ARROW, title, accent, rows, 100)) {
                player.sendMessage((de ? "§a" + MARK_DE : "§a" + MARK_EN) + "§f" + name + (arrived
                        ? (de ? " §7ist online §8· §7" : " §7is online §8· §7") + place
                        : (de ? " §7ist offline" : " §7went offline")));
            }
        }
    }

    private static boolean german(Player player) {
        try {
            return AetherServices.german(player);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }
}
