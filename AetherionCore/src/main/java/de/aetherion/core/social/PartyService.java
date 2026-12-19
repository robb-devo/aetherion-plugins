package de.aetherion.core.social;

import de.aetherion.core.api.PartyAccess;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The party commands and messages on top of Core's {@link PartyBook}: one party for the whole network (2026-12-17,
 * Robb and Nicki: the party fell apart on the way from the Capital to the Dungeon Hub). A change of server is no
 * leaving any more; a member who is out of the network for five minutes leaves ({@link #sweep}). Lines for members on
 * another server travel through Core's {@link Mailbox}.
 */
public final class PartyService implements PartyAccess {

    public static final int MAX_SIZE = PartyBook.MAX_SIZE;

    public boolean inParty(Player player) {
        return player != null && PartyBook.of(player.getUniqueId()) != null;
    }

    public boolean isLeader(Player player) {
        if (player == null) {
            return false;
        }
        PartyBook.Party party = PartyBook.of(player.getUniqueId());
        return party != null && party.leader.equals(player.getUniqueId());
    }

    public PartyBook.Party partyOf(Player player) {
        return player == null ? null : PartyBook.of(player.getUniqueId());
    }

    /** The members on this server (the player too); everyone in the network is {@link #members}. */
    public List<Player> onlineMembers(Player player) {
        PartyBook.Party party = partyOf(player);
        if (party == null) {
            return player == null || !player.isOnline() ? List.of() : List.of(player);
        }
        List<Player> online = new ArrayList<>();
        for (UUID id : party.members) {
            Player member = Bukkit.getPlayer(id);
            if (member != null && member.isOnline()) {
                online.add(member);
            }
        }
        return online;
    }

    @Override
    public List<Away> awayMembers(Player player) {
        PartyBook.Party party = partyOf(player);
        if (party == null) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        List<Away> out = new ArrayList<>();
        for (UUID id : party.members) {
            if (player.getUniqueId().equals(id)) {
                continue;
            }
            Player here = Bukkit.getPlayer(id);
            if (here != null && here.isOnline()) {
                continue;
            }
            Presence.Seen seen = Presence.known(id);
            boolean online = seen != null && seen.here(now);
            String name = party.nameOf(id);
            if ((name == null || name.isBlank()) && seen != null) {
                name = seen.name();
            }
            out.add(new Away(id, name == null ? "" : name, online ? Presence.place(seen) : "", online));
        }
        return out;
    }

    /** Everyone of the player's party, wherever they are. */
    public List<UUID> members(Player player) {
        PartyBook.Party party = partyOf(player);
        return party == null ? List.of() : List.copyOf(party.members);
    }

    @Override
    public void form(UUID leader, List<UUID> members) {
        if (leader == null) {
            return;
        }
        Map<UUID, String> named = new LinkedHashMap<>();
        named.put(leader, name(leader));
        if (members != null) {
            for (UUID id : members) {
                if (id != null) {
                    named.put(id, name(id));
                }
            }
        }
        PartyBook.form(leader, named);
    }

    private static String name(UUID id) {
        Player here = Bukkit.getPlayer(id);
        if (here != null) {
            return here.getName();
        }
        Presence.Seen seen = Presence.read(id);
        if (seen != null && seen.name() != null && !seen.name().isEmpty()) {
            return seen.name();
        }
        String offline = Bukkit.getOfflinePlayer(id).getName();
        return offline == null ? "" : offline;
    }

    /** Invites somebody online anywhere in the network ({@code target} on this server, else by name). */
    public boolean invite(Player leader, Player target) {
        return target != null && invite(leader, target.getUniqueId(), target.getName());
    }

    public boolean invite(Player leader, UUID target, String targetName) {
        if (leader == null || target == null || leader.getUniqueId().equals(target)) {
            return false;
        }
        PartyBook.Party party = partyOf(leader);
        if (party != null && !party.leader.equals(leader.getUniqueId())) {
            leader.sendMessage("§cOnly the party leader can invite.");
            return false;
        }
        if (party != null && party.members.size() >= MAX_SIZE) {
            leader.sendMessage("§cParty is full. §8(" + MAX_SIZE + ")");
            return false;
        }
        if (PartyBook.of(target) != null) {
            leader.sendMessage("§c" + targetName + " is already in a party.");
            return false;
        }
        PartyBook.invite(target, leader.getUniqueId(), leader.getName());
        leader.sendMessage("§aInvited §f" + targetName + "§a. They have 60 seconds.");
        // Robb 2026-12-19: a short chat line with how to take it (clickable, so the chat gate lets it through)
        Mailbox.ask(target, "§e" + leader.getName() + " §7invited you to a party §8(60s, /party accept)§7.",
                "§e" + leader.getName() + " §7lädt dich in eine Party ein §8(60s, /party accept)§7.",
                "/party accept", "/party deny");
        return true;
    }

    public boolean accept(Player player) {
        if (player == null) {
            return false;
        }
        PartyBook.Invite invite = PartyBook.takeInvite(player.getUniqueId());
        if (invite == null) {
            player.sendMessage("§cNo party invite waiting.");
            return false;
        }
        if (PartyBook.of(player.getUniqueId()) != null) {
            player.sendMessage("§cYou are already in a party. §7/party leave first.");
            return false;
        }
        if (!Presence.online(invite.leader())) {
            player.sendMessage("§cThat party leader went offline.");
            return false;
        }
        PartyBook.Party before = PartyBook.of(invite.leader());
        if (before != null && !before.leader.equals(invite.leader())) {
            player.sendMessage("§cThat invite is stale.");
            return false;
        }
        PartyBook.Party party = PartyBook.join(invite.leader(), invite.leaderName(), player.getUniqueId(), player.getName());
        if (party == null) {
            player.sendMessage("§cThat party filled up.");
            return false;
        }
        broadcast(party, "§a" + player.getName() + " §7joined the party. §f" + party.members.size() + "/" + MAX_SIZE);
        return true;
    }

    public boolean deny(Player player) {
        PartyBook.Invite invite = PartyBook.takeInvite(player.getUniqueId());
        if (invite == null) {
            player.sendMessage("§cNo party invite waiting.");
            return false;
        }
        player.sendMessage("§7Invite declined.");
        Mailbox.send(invite.leader(), "§e" + player.getName() + " §7declined the invite.");
        return true;
    }

    public boolean leave(Player player) {
        if (player == null) {
            return false;
        }
        PartyBook.Party party = partyOf(player);
        if (party == null) {
            player.sendMessage("§cYou are not in a party.");
            return false;
        }
        boolean wasLeader = party.leader.equals(player.getUniqueId());
        PartyBook.Party after = PartyBook.leave(player.getUniqueId());
        player.sendMessage("§7You left the party.");
        if (after == null || after.members.size() < 2) {
            if (after != null) {
                broadcast(after, "§7Party disbanded.");
            }
            return true;
        }
        broadcast(after, wasLeader
                ? "§e" + player.getName() + " §7left. §f" + after.nameOf(after.leader) + " §7is the new leader."
                : "§e" + player.getName() + " §7left the party. §f" + after.members.size() + "/" + MAX_SIZE);
        return true;
    }

    public boolean kick(Player leader, Player target) {
        return target != null && kick(leader, target.getUniqueId(), target.getName());
    }

    public boolean kick(Player leader, UUID target, String targetName) {
        PartyBook.Party party = partyOf(leader);
        if (party == null || !party.leader.equals(leader.getUniqueId())) {
            leader.sendMessage("§cOnly the party leader can kick.");
            return false;
        }
        if (target == null || !party.members.contains(target) || target.equals(leader.getUniqueId())) {
            leader.sendMessage("§cThey are not in your party.");
            return false;
        }
        PartyBook.Party after = PartyBook.leave(target);
        Mailbox.send(target, "§cYou were kicked from the party.");
        if (after != null) {
            broadcast(after, after.members.size() < 2 ? "§7Party disbanded."
                    : "§e" + targetName + " §7was kicked. §f" + after.members.size() + "/" + MAX_SIZE);
        }
        return true;
    }

    public boolean disband(Player leader) {
        PartyBook.Party party = partyOf(leader);
        if (party == null || !party.leader.equals(leader.getUniqueId())) {
            leader.sendMessage("§cOnly the party leader can disband.");
            return false;
        }
        broadcast(party, "§7Party disbanded by " + leader.getName() + ".");
        PartyBook.disband(party);
        return true;
    }

    /** A quit is no leaving any more (it may be a change of server); {@link #sweep} takes who stays away. */
    public void onQuit(Player player) {
    }

    /** Every half minute, on any server: members out of the network for five minutes leave, the others are told. */
    public void sweep() {
        for (Map.Entry<PartyBook.Party, UUID> change : PartyBook.sweep(System.currentTimeMillis())) {
            PartyBook.Party party = change.getKey();
            String gone = name(change.getValue());
            broadcast(party, party.members.size() < 2 ? "§7Party disbanded: §f" + gone + " §7is gone."
                    : "§e" + gone + " §7was away too long and left the party.");
        }
    }

    public void sendList(Player player) {
        PartyBook.Party party = partyOf(player);
        if (party == null) {
            player.sendMessage("§7You are not in a party. §e/party invite <player>");
            return;
        }
        player.sendMessage("§eParty §8(§f" + party.members.size() + "§8/§f" + MAX_SIZE + "§8)");
        for (UUID id : party.members) {
            String where = Presence.where(id);
            boolean online = Bukkit.getPlayer(id) != null || !where.isEmpty();
            String tag = party.leader.equals(id) ? "§6Leader" : "§7Member";
            player.sendMessage(" §8- " + tag + " §f" + party.nameOf(id) + (online ? " §a● §7" + where : " §8offline"));
        }
    }

    private static void broadcast(PartyBook.Party party, String message) {
        for (UUID id : party.members) {
            Mailbox.send(id, message);
        }
    }
}
