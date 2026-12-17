package de.aetherion.dungeons.floors;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.PartyAccess;
import de.aetherion.dungeons.bridge.RemoteServerBridge;
import de.aetherion.dungeons.config.Tune;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/**
 * The Undercroft's side of the floors that run on their own servers: whether a floor's server is up and has room,
 * the ticket of a party whose door opens, the way across, and the party formed again when they come back up.
 */
public final class FloorLinks {

    /** Whether a floor can be opened right now. */
    public enum Answer { OPEN, DOWN, FULL }

    private final RemoteServerBridge remote;
    private final DeepFolder folder;
    private Tune tune;

    public FloorLinks(RemoteServerBridge remote, DeepFolder folder, Tune tune) {
        this.remote = remote;
        this.folder = folder;
        this.tune = tune;
    }

    public void tune(Tune fresh) {
        this.tune = fresh;
    }

    public DeepFolder folder() {
        return folder;
    }

    /** The floor runs on a server of its own. */
    public boolean remote(int floor) {
        return remote.floorServer(floor) != null;
    }

    public boolean any() {
        return !remote.floorServers().isEmpty();
    }

    /** Up (it wrote its state within {@code floors.stale-seconds}) and not full (its runs and the doors still open). */
    public Answer check(int floor) {
        DeepFolder.FloorState state = folder.state(floor);
        long stale = Math.max(5, tune.i("floors.stale-seconds")) * 1000L;
        if (state == null || !state.alive(System.currentTimeMillis(), stale)) {
            return Answer.DOWN;
        }
        return state.busy(folder.openTickets(floor)) >= Math.max(1, state.max()) ? Answer.FULL : Answer.OPEN;
    }

    /** The party's ticket; the floor's server keeps the run for them while the door may stand open, and a minute more. */
    public Ticket open(int floor, UUID leader, List<UUID> members, Long seed) {
        long hold = Math.max(30, tune.i("hub.door-hold-seconds")) * 1000L + 60_000L;
        return folder.open(floor, leader, members, seed, hold);
    }

    /** The door may stay open (the run on the floor's server is not over, or nobody came yet). */
    public boolean alive(String ticket) {
        return folder.open(ticket);
    }

    /** The door fell shut before anyone went through. */
    public void drop(String ticket) {
        folder.drop(ticket);
    }

    /** Across to the floor's server; false when nothing left. */
    public boolean send(Player player, int floor) {
        return remote.transferToFloor(player, floor);
    }

    /**
     * Back up from a floor: the party of their last ticket stands again here (on the floor's server it was formed
     * from the same ticket). Nothing when they are in a party here already or came without one.
     */
    public void reform(Player player) {
        PartyAccess party = AetherServices.party();
        if (party == null || player == null || party.inParty(player)) {
            return;
        }
        Ticket ticket = folder.recentTicketOf(player.getUniqueId(), DeepFolder.ENDED_KEEP_MS);
        if (ticket != null && ticket.members().size() > 1) {
            party.form(ticket.leader(), ticket.members());
        }
    }
}
