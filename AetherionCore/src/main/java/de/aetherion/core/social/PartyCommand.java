package de.aetherion.core.social;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * {@code /party}: one party for the whole network (Core's {@link PartyBook}); Items registers it on the game servers,
 * Core itself on the hub (2026-12-18, Robb: "einfach netzwerk weit connected"). {@code add} is {@code invite}; the
 * names offered are friends online anywhere first, then everyone else online in the network.
 */
public final class PartyCommand implements CommandExecutor, TabCompleter {

    private final PartyService parties;

    public PartyCommand(PartyService parties) {
        this.parties = parties;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("list") || args[0].equalsIgnoreCase("info")) {
            parties.sendList(player);
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "invite", "add" -> {
                if (args.length < 2) {
                    player.sendMessage("§e/party invite <player>");
                    return true;
                }
                Player target = findPlayer(args[1]);
                if (target != null) {
                    parties.invite(player, target);
                    return true;
                }
                // somebody on another server of the network
                de.aetherion.core.social.Presence.Seen seen = de.aetherion.core.social.Presence.byName(args[1]);
                if (seen == null) {
                    player.sendMessage("§cNobody online matches that.");
                    return true;
                }
                parties.invite(player, seen.id(), seen.name());
            }
            case "accept" -> parties.accept(player);
            case "deny", "decline" -> parties.deny(player);
            case "leave" -> parties.leave(player);
            case "kick" -> {
                if (args.length < 2) {
                    player.sendMessage("§e/party kick <player>");
                    return true;
                }
                de.aetherion.core.social.PartyBook.Party party = parties.partyOf(player);
                java.util.UUID target = null;
                String targetName = args[1];
                if (party != null) {
                    for (java.util.UUID member : party.members) {
                        if (party.nameOf(member).equalsIgnoreCase(args[1])) {
                            target = member;
                            targetName = party.nameOf(member);
                        }
                    }
                }
                if (target == null) {
                    player.sendMessage("§cThey are not in your party.");
                    return true;
                }
                parties.kick(player, target, targetName);
            }
            case "disband" -> parties.disband(player);
            case "help" -> usage(player);
            default -> usage(player);
        }
        return true;
    }

    private void usage(Player player) {
        player.sendMessage("§e/party invite <player> §7- invite, max 4 §8(or /party add)");
        player.sendMessage("§e/party accept §7- take an invite");
        player.sendMessage("§e/party deny §7- skip it");
        player.sendMessage("§e/party leave §7- walk away");
        player.sendMessage("§e/party kick <player> §7- leader only");
        player.sendMessage("§e/party disband §7- leader only");
        player.sendMessage("§e/party list §7- who is in");
        player.sendMessage("§8Dungeon starts pull the whole party.");
    }

    /** Friends online anywhere first (Robb: "freunde, werden auch gern ... vorgeschlagen"), then the rest of the network. */
    static List<String> inviteNames(Player player, String prefix) {
        PartyBook.Party party = PartyBook.of(player.getUniqueId());
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        java.util.List<String> everyone = new java.util.ArrayList<>(FriendCommands.onlineFriends(player));
        everyone.addAll(Presence.onlineNames());
        for (String name : everyone) {
            if (name == null || name.equalsIgnoreCase(player.getName())
                    || !name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                continue;
            }
            if (party != null && party.members.stream().anyMatch(id -> name.equalsIgnoreCase(party.nameOf(id)))) {
                continue;
            }
            out.add(name);
        }
        return List.copyOf(out);
    }

    private Player findPlayer(String name) {
        Player exact = Bukkit.getPlayerExact(name);
        if (exact != null) {
            return exact;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        Player found = null;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.getName().toLowerCase(Locale.ROOT).startsWith(lower)) {
                continue;
            }
            if (found != null) {
                return null;
            }
            found = online;
        }
        return found;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return Stream.of("invite", "add", "accept", "deny", "leave", "kick", "disband", "list", "help")
                    .filter(option -> option.startsWith(prefix))
                    .toList();
        }
        if (args.length == 2 && sender instanceof Player player) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("kick")) {
                PartyBook.Party party = parties.partyOf(player);
                if (party == null) {
                    return List.of();
                }
                return party.members.stream().filter(id -> !id.equals(player.getUniqueId())).map(party::nameOf)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
            }
            if (sub.equals("invite") || sub.equals("add")) {
                return inviteNames(player, prefix);
            }
        }
        return List.of();
    }
}
