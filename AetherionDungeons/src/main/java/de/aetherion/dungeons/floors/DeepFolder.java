package de.aetherion.dungeons.floors;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

/**
 * The Deep's folder that the Undercroft's server and the floor servers share (all of them run on one host, beside the
 * folder the characters travel through): {@code tickets/} (a party's way down, {@link Ticket}), {@code floors/} (each
 * floor server's state, written every few seconds) and {@code records/} (the records wall). Every file is written to a
 * temporary name first and moved into place, so nobody reads half a file.
 */
public final class DeepFolder {

    /**
     * A floor server's state as it wrote it last: its runs (those being built too), how many it may hold, the worlds
     * it built ahead, its players, and the tickets it has taken in (a door the Undercroft opened that nobody has walked
     * through yet is not among them, but still takes a place).
     */
    public record FloorState(int floor, long at, int runs, int max, int ready, int players, List<String> taken) {

        public FloorState {
            taken = taken == null ? List.of() : List.copyOf(taken);
        }

        /** It wrote within {@code staleMs}: the server is up. */
        public boolean alive(long now, long staleMs) {
            return now - at <= staleMs;
        }

        /** The places taken: its runs, and the open tickets it has not taken in yet. */
        public int busy(List<Ticket> open) {
            int waiting = 0;
            for (Ticket ticket : open) {
                if (!taken.contains(ticket.id())) {
                    waiting++;
                }
            }
            return runs + waiting;
        }
    }

    /** Ended tickets stay this long (the Undercroft forms the party again from them), open ones at most a day. */
    public static final long ENDED_KEEP_MS = 2L * 60L * 60L * 1000L;
    public static final long OPEN_KEEP_MS = 24L * 60L * 60L * 1000L;

    private final File root;
    private final File tickets;
    private final File floors;
    private final Logger log;

    public DeepFolder(File root, Logger log) {
        this.root = root;
        this.tickets = new File(root, "tickets");
        this.floors = new File(root, "floors");
        this.log = log;
        tickets.mkdirs();
        floors.mkdirs();
    }

    public File root() {
        return root;
    }

    public File records() {
        return new File(root, "records");
    }

    // ------------------------------------------------------------------ tickets

    /** Writes a new ticket and returns it. */
    public Ticket open(int floor, UUID leader, List<UUID> members, Long seed, long holdMs) {
        long now = System.currentTimeMillis();
        String id = "f" + floor + "-" + Long.toString(now, 36) + "-"
                + Integer.toString(ThreadLocalRandom.current().nextInt(1 << 20, 1 << 24), 36);
        List<UUID> party = new ArrayList<>();
        party.add(leader);
        for (UUID member : members) {
            if (!party.contains(member)) {
                party.add(member);
            }
        }
        Ticket ticket = new Ticket(id, floor, leader, party, seed, now, now + holdMs);
        write(new File(tickets, id + ".yml"), ticket.toYaml());
        return ticket;
    }

    /** The door may stay open: the ticket lies under its plain name. */
    public boolean open(String id) {
        return id != null && new File(tickets, id + ".yml").isFile();
    }

    /** The door fell shut before anyone went through: the ticket goes. */
    public void drop(String id) {
        if (id != null) {
            delete(new File(tickets, id + ".yml"));
        }
    }

    /** The run is over: the ticket is kept a while as ended. */
    public void end(String id) {
        File from = new File(tickets, id + ".yml");
        if (!from.isFile()) {
            return;
        }
        try {
            Files.move(from.toPath(), new File(tickets, id + ".ended.yml").toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            delete(from);
        }
    }

    /** Every open ticket of a floor (old ones are deleted on the way). */
    public List<Ticket> openTickets(int floor) {
        List<Ticket> out = new ArrayList<>();
        for (File file : list(tickets, ".yml")) {
            if (file.getName().endsWith(".ended.yml")) {
                continue;
            }
            Ticket ticket = read(file, file.getName().substring(0, file.getName().length() - 4));
            if (ticket != null && (floor <= 0 || ticket.floor() == floor)) {
                out.add(ticket);
            }
        }
        return out;
    }

    /** The newest open ticket of a floor that names the player; null when none does. */
    public Ticket openTicketOf(UUID player, int floor) {
        Ticket best = null;
        for (Ticket ticket : openTickets(floor)) {
            if (ticket.has(player) && (best == null || ticket.created() > best.created())) {
                best = ticket;
            }
        }
        return best;
    }

    /** The newest ticket, open or ended, that names the player and is younger than {@code maxAgeMs}. */
    public Ticket recentTicketOf(UUID player, long maxAgeMs) {
        long now = System.currentTimeMillis();
        Ticket best = null;
        for (File file : list(tickets, ".yml")) {
            String name = file.getName();
            String id = name.endsWith(".ended.yml") ? name.substring(0, name.length() - 10)
                    : name.substring(0, name.length() - 4);
            Ticket ticket = read(file, id);
            if (ticket != null && ticket.has(player) && now - ticket.created() <= maxAgeMs
                    && (best == null || ticket.created() > best.created())) {
                best = ticket;
            }
        }
        return best;
    }

    /** Deletes ended tickets after {@link #ENDED_KEEP_MS} and open ones after {@link #OPEN_KEEP_MS}. */
    public int sweep() {
        long now = System.currentTimeMillis();
        int gone = 0;
        for (File file : list(tickets, ".yml")) {
            long keep = file.getName().endsWith(".ended.yml") ? ENDED_KEEP_MS : OPEN_KEEP_MS;
            if (now - file.lastModified() > keep && delete(file)) {
                gone++;
            }
        }
        return gone;
    }

    private Ticket read(File file, String id) {
        try {
            return Ticket.parse(id, Files.readString(file.toPath(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ the floors' state

    public void state(FloorState state) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("floor", state.floor());
        yaml.set("at", state.at());
        yaml.set("runs", state.runs());
        yaml.set("max", state.max());
        yaml.set("ready", state.ready());
        yaml.set("players", state.players());
        yaml.set("taken", state.taken());
        write(new File(floors, "floor" + state.floor() + ".yml"), yaml.saveToString());
    }

    /** What the floor's server wrote last; null when it never did. */
    public FloorState state(int floor) {
        File file = new File(floors, "floor" + floor + ".yml");
        if (!file.isFile()) {
            return null;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        return new FloorState(floor, yaml.getLong("at", 0L), yaml.getInt("runs", 0), yaml.getInt("max", 0),
                yaml.getInt("ready", 0), yaml.getInt("players", 0), yaml.getStringList("taken"));
    }

    // ------------------------------------------------------------------ files

    private void write(File to, String text) {
        File tmp = new File(to.getParentFile(), "." + to.getName() + "." + Thread.currentThread().getId() + ".tmp");
        try {
            to.getParentFile().mkdirs();
            Files.writeString(tmp.toPath(), text, StandardCharsets.UTF_8);
            try {
                Files.move(tmp.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            delete(tmp);
            log.warning("The Deep's shared folder: could not write " + to.getName() + ": " + e.getMessage());
        }
    }

    private static List<File> list(File dir, String suffix) {
        File[] files = dir.listFiles((folder, name) -> name.endsWith(suffix) && !name.startsWith("."));
        return files == null ? List.of() : List.of(files);
    }

    private static boolean delete(File file) {
        try {
            return Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            return false;
        }
    }
}
