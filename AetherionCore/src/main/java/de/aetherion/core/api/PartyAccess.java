package de.aetherion.core.api;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/**
 * Cross-plugin party queries. Implemented by AetherionItems, consumed by Dungeons (etc.).
 */
public interface PartyAccess {

    boolean inParty(Player player);

    boolean isLeader(Player player);

    List<Player> onlineMembers(Player player);

    /**
     * Stands a party up again on this server after it crossed from another one (parties live on one server: a member
     * who leaves it leaves the party there). The leader leads it, the members are in it whether they are here yet or
     * still on the way; whoever was in another party here leaves that one. Since 2026-12-17 the Deep's floors run on
     * their own servers, and a party crosses there and back together.
     */
    default void form(UUID leader, List<UUID> members) {
    }

    /**
     * A party mate who is not on this server: their name and where they are ("Lullvane", "Floor 2"), or offline
     * (2026-12-17, Robb: mates elsewhere stand greyed out with their place instead of just missing).
     */
    record Away(UUID id, String name, String place, boolean online) {
    }

    /** The player's party mates on other servers or offline, in the party's order; empty outside a party. */
    default List<Away> awayMembers(Player player) {
        return List.of();
    }
}
