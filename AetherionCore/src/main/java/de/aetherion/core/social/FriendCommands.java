package de.aetherion.core.social;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.LangAccess;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * {@code /friend add|accept|deny|remove} for the whole network, the same on every server (2026-12-18, Robb: "friend
 * add, soll netzwerkweit gehen ... ich, im exile, kann bsp ben im dungeon hub, ne anfrage senden. und er bekommt die"):
 * a name is found wherever its player is (online anywhere, or seen by the network before), the request lands on
 * {@link FriendBook}'s shared page, and the asked player gets a note under the compass on whatever server they stand
 * ({@link Mailbox#note}); the answer reaches the asker the same way. Core's {@code /friend} (every server but the
 * Isles, the hub too) and Guilds' (the Isles) both call this.
 */
public final class FriendCommands {

    public static final List<String> SUBS = List.of("add", "accept", "deny", "remove", "visit", "list");

    private FriendCommands() {
    }

    /** Who a name means: online here, online anywhere, seen by the network before, or seen here before. */
    record Who(UUID id, String name) {
    }

    static Who find(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        Player here = Bukkit.getPlayerExact(name);
        if (here != null) {
            return new Who(here.getUniqueId(), here.getName());
        }
        Presence.Seen seen = Presence.byName(name);
        if (seen == null) {
            seen = Presence.knownByName(name);
        }
        if (seen != null) {
            return new Who(seen.id(), seen.name());
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null) {
            return new Who(cached.getUniqueId(), cached.getName() == null ? name : cached.getName());
        }
        return null;
    }

    /** {@code /friend add <name>}. */
    public static void add(Player player, String name) {
        if (name == null || name.isBlank()) {
            player.sendMessage(t(player, "§7/friend add <name>", "§7/friend add <Name>"));
            return;
        }
        UUID me = player.getUniqueId();
        Who other = find(name);
        if (other == null || other.id().equals(me)) {
            player.sendMessage(t(player, "§7Nobody by that name has played on Lullvane yet.",
                    "§7Niemand mit diesem Namen war schon auf Lullvane."));
            return;
        }
        if (FriendBook.areFriends(me, other.id())) {
            player.sendMessage(t(player, "§f" + other.name() + " §7is already your friend.",
                    "§f" + other.name() + " §7ist schon dein Freund."));
            return;
        }
        // they asked first: this is the answer
        if (FriendBook.read(me).incoming.containsKey(other.id())) {
            accept(player, other.id(), other.name());
            return;
        }
        if (!FriendBook.ask(me, player.getName(), other.id(), other.name())) {
            player.sendMessage(t(player, "§7Your list or theirs is full.", "§7Deine oder ihre Liste ist voll."));
            return;
        }
        player.sendMessage(t(player, "§7Request sent to §f" + other.name() + "§7.",
                "§7Anfrage an §f" + other.name() + " §7geschickt."));
        // Robb 2026-12-19: in the chat, with how to take it (clickable, so the chat gate lets it through)
        Mailbox.ask(other.id(), "§e" + player.getName() + " §7wants to be your friend §8(/friend accept " + player.getName() + ")§7.",
                "§e" + player.getName() + " §7möchte dein Freund sein §8(/friend accept " + player.getName() + ")§7.",
                "/friend accept " + player.getName(), "/friend deny " + player.getName());
    }

    /**
     * {@code /friend accept|deny|remove <name>}. False when there was nothing to do (no such request or friend): the
     * caller shows the friends page then.
     */
    public static boolean answer(Player player, String sub, String name) {
        UUID me = player.getUniqueId();
        UUID other = name == null ? null : FriendBook.byName(me, name);
        if (other == null) {
            return false;
        }
        String otherName = FriendBook.read(me).nameOf(other);
        return switch (sub) {
            case "accept" -> accept(player, other, otherName);
            case "deny" -> {
                if (!FriendBook.deny(me, other)) {
                    yield false;
                }
                player.sendMessage(t(player, "§7Request declined.", "§7Anfrage abgelehnt."));
                yield true;
            }
            case "remove" -> {
                if (!FriendBook.remove(me, other)) {
                    yield false;
                }
                player.sendMessage(t(player, "§f" + otherName + " §7is off your list.",
                        "§f" + otherName + " §7ist nicht mehr auf deiner Liste."));
                yield true;
            }
            default -> false;
        };
    }

    private static boolean accept(Player player, UUID other, String otherName) {
        if (!FriendBook.accept(player.getUniqueId(), player.getName(), other)) {
            return false;
        }
        player.sendMessage(t(player, "§7You and §f" + otherName + " §7are friends now.",
                "§7Du und §f" + otherName + " §7seid jetzt befreundet."));
        String where = Presence.where(player.getUniqueId());
        Mailbox.note(other, "New friend", "Neuer Freund",
                "§f" + player.getName() + " §7accepted" + (where.isEmpty() ? "" : " · " + where),
                "§f" + player.getName() + " §7hat angenommen" + (where.isEmpty() ? "" : " · " + where));
        return true;
    }

    /** Tab completion: the subcommands, then names: everyone online in the network to add, own askers, own friends. */
    public static List<String> complete(Player player, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return SUBS.stream().filter(sub -> sub.startsWith(prefix)).toList();
        }
        if (args.length != 2 || player == null) {
            return List.of();
        }
        String prefix = args[1].toLowerCase(Locale.ROOT);
        FriendBook.Page page = FriendBook.read(player.getUniqueId());
        List<String> names = new ArrayList<>();
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "add" -> {
                List<String> mine = page.friends.stream().map(page::nameOf).toList();
                for (String name : Presence.onlineNames()) {
                    if (!name.equalsIgnoreCase(player.getName()) && mine.stream().noneMatch(name::equalsIgnoreCase)) {
                        names.add(name);
                    }
                }
            }
            case "accept", "deny" -> page.incoming.keySet().forEach(id -> names.add(page.nameOf(id)));
            case "remove", "visit" -> page.friends.forEach(id -> names.add(page.nameOf(id)));
            default -> {
                return List.of();
            }
        }
        return names.stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    /** Friends of the player online anywhere in the network, by name (the party's invite list starts with them). */
    public static List<String> onlineFriends(Player player) {
        if (player == null || !FriendBook.available()) {
            return List.of();
        }
        FriendBook.Page page = FriendBook.read(player.getUniqueId());
        long now = System.currentTimeMillis();
        List<String> out = new ArrayList<>();
        for (UUID id : page.friends) {
            Player here = Bukkit.getPlayer(id);
            if (here != null && here.isOnline()) {
                out.add(here.getName());
                continue;
            }
            Presence.Seen seen = Presence.known(id);
            if (seen != null && seen.here(now)) {
                out.add(seen.name() == null || seen.name().isBlank() ? page.nameOf(id) : seen.name());
            }
        }
        return out;
    }

    static String t(Player player, String en, String de) {
        LangAccess lang = AetherServices.lang();
        return lang != null && lang.german(player) ? de : en;
    }
}
