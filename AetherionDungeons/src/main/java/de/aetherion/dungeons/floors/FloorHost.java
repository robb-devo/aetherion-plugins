package de.aetherion.dungeons.floors;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.PartyAccess;
import de.aetherion.core.exile.Say;
import de.aetherion.dungeons.bridge.RemoteServerBridge;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.RunManager;
import de.aetherion.dungeons.ui.Notes;

import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.spigotmc.event.player.PlayerSpawnLocationEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A server that runs one floor of the Deep (Robb 2026-12-17: one server ticks its worlds on one core, so the three
 * floors got servers of their own). Nobody walks here: a party crosses from the Undercroft through its floor's door,
 * one member after the other, each with the party's {@link Ticket}; the first one asks for the run (a world built
 * ahead is taken at once), the others join that run as they come. Until then they stand in a small dark antechamber.
 * When the run is over, or anyone leaves it, they go back up to the Undercroft, and the party is formed again there.
 */
public final class FloorHost implements Listener {

    /** A run being built for a ticket, with the members who came before it stood. */
    private record Waiting(Ticket ticket, List<UUID> players) {
    }

    private final JavaPlugin plugin;
    private final RemoteServerBridge remote;
    private final DeepFolder folder;
    private final RunManager manager;
    private final Tune tune;
    private final int floor;
    private final Map<String, Run> runs = new LinkedHashMap<>();
    private final Map<String, Ticket> tickets = new HashMap<>();
    private final Map<String, Set<UUID>> entered = new HashMap<>();
    private final Map<String, Waiting> waiting = new LinkedHashMap<>();
    /** When a player came to stand in the antechamber (not in a run, not waiting for one). */
    private final Map<UUID, Long> idle = new HashMap<>();
    private final Map<UUID, Integer> upTries = new HashMap<>();
    private final Set<UUID> handled = new HashSet<>();
    private Location antechamber;
    private BukkitTask task;
    private boolean stopping;
    private int age;

    public FloorHost(JavaPlugin plugin, RemoteServerBridge remote, DeepFolder folder, RunManager manager, Tune tune) {
        this.plugin = plugin;
        this.remote = remote;
        this.folder = folder;
        this.manager = manager;
        this.tune = tune;
        this.floor = remote.floorNumber();
    }

    public void start() {
        antechamber = buildAntechamber();
        manager.toHub(this::up);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        writeState();
        plugin.getLogger().info("Floor " + floor + " is hosted here; the Undercroft is on " + remote.targetServer()
                + ", the shared folder " + folder.root().getName() + "/.");
    }

    public void shutdown() {
        stopping = true;
        if (task != null) {
            task.cancel();
            task = null;
        }
        // the state goes stale on its own; the Undercroft sees the floor as closed within floors.stale-seconds
    }

    public int floor() {
        return floor;
    }

    // ------------------------------------------------------------------ the antechamber

    /**
     * Seven by seven of dark stone round the main world's spawn, with barriers round it and light above: where a
     * member stands for the moment the run's world is not there yet, and where everyone lands on joining.
     */
    private Location buildAntechamber() {
        World world = Bukkit.getWorlds().getFirst();
        int x = tune.i("floor.antechamber.x");
        int y = tune.i("floor.antechamber.y");
        int z = tune.i("floor.antechamber.z");
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                boolean rim = Math.abs(dx) == 4 || Math.abs(dz) == 4;
                world.getBlockAt(x + dx, y, z + dz).setType(rim ? Material.BARRIER
                        : Math.abs(dx) == 3 || Math.abs(dz) == 3 ? Material.POLISHED_DEEPSLATE
                        : Material.DEEPSLATE_TILES, false);
                for (int h = 1; h <= 4; h++) {
                    Material cell = rim ? Material.BARRIER : h == 4 && (dx + dz) % 3 == 0 ? Material.LIGHT : Material.AIR;
                    world.getBlockAt(x + dx, y + h, z + dz).setType(cell, false);
                }
                world.getBlockAt(x + dx, y + 5, z + dz).setType(Material.BARRIER, false);
            }
        }
        world.setSpawnLocation(x, y + 1, z);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.SPAWN_RADIUS, 0);
        return new Location(world, x + 0.5, y + 1, z + 0.5, 0f, 0f);
    }

    private boolean inAntechamber(Player player) {
        return antechamber != null && player.getWorld() == antechamber.getWorld()
                && player.getLocation().distanceSquared(antechamber) < 64.0;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSpawnLocation(PlayerSpawnLocationEvent event) {
        if (antechamber != null) {
            event.setSpawnLocation(antechamber.clone());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && manager.of(player) == null && inAntechamber(player)) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ coming down

    /**
     * Joins whose character was not applied by the gate (a crash put them back here, or they hopped in without a
     * ticket) are looked at after three seconds; the gate's own arrivals come through {@link #arrive} before that.
     */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        handled.remove(player.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !handled.contains(player.getUniqueId()) && manager.of(player) == null
                    && !isWaiting(player.getUniqueId()) && !crossing(player.getUniqueId())) {
                arrive(player, 0);
            }
        }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        handled.remove(id);
        idle.remove(id);
        upTries.remove(id);
        for (Waiting wait : waiting.values()) {
            wait.players().remove(id);
        }
    }

    /**
     * A member arrived with the gate's character: into their party's run (it is asked for when they are the first),
     * or back up when there is no open ticket for them here. {@code closedFloor} &gt; 0: they had left a run of that
     * floor (a quit), and are told it closed if it did.
     */
    public void arrive(Player player, int closedFloor) {
        if (stopping || player == null || !player.isOnline()) {
            return;
        }
        UUID id = player.getUniqueId();
        handled.add(id);
        Ticket ticket = folder.openTicketOf(id, floor);
        if (ticket == null) {
            if (closedFloor > 0) {
                Notes.feed(player, BarChrome.Icon.GATE, Say.t(player, "Floor " + closedFloor + " closed behind you",
                                "Ebene " + closedFloor + " hat sich hinter dir geschlossen"), Notes.PALE,
                        List.of(Say.t(player, "§7Your gear is safe.", "§7Deine Ausrüstung ist sicher.")), 100);
            } else {
                Notes.lane(player, "§7" + Say.t(player, "This door had already fallen shut. Back up to the Undercroft.",
                        "Diese Tür war schon zugefallen. Zurück hinauf in die Unterkirche."));
            }
            up(player);
            return;
        }
        tickets.put(ticket.id(), ticket);
        form(ticket);
        Run run = runs.get(ticket.id());
        if (run != null && !run.closed()) {
            enter(ticket, run, player);
            return;
        }
        Waiting wait = waiting.get(ticket.id());
        if (wait != null) {
            if (!wait.players().contains(id)) {
                wait.players().add(id);
            }
            standBy(player);
            return;
        }
        Waiting fresh = new Waiting(ticket, new ArrayList<>(List.of(id)));
        waiting.put(ticket.id(), fresh);
        RunManager.Refusal refusal = manager.request(ticket.leader(), floor, ticket.seed(), built -> {
            waiting.remove(ticket.id());
            runs.put(ticket.id(), built);
            built.hold(true);
            for (UUID member : fresh.players()) {
                Player online = Bukkit.getPlayer(member);
                if (online != null && online.isOnline()) {
                    enter(ticket, built, online);
                }
            }
            writeState();
        });
        if (refusal != null) {
            waiting.remove(ticket.id());
            folder.end(ticket.id());
            for (UUID member : fresh.players()) {
                Player online = Bukkit.getPlayer(member);
                if (online == null) {
                    continue;
                }
                Notes.lane(online, "§7" + (refusal == RunManager.Refusal.FULL
                        ? Say.t(online, "Floor " + floor + " is full right now. Try again in a moment.",
                        "Ebene " + floor + " ist gerade voll. Versuch es gleich wieder.")
                        : Say.t(online, "Floor " + floor + " could not be opened.", "Ebene " + floor + " ließ sich nicht öffnen.")));
                up(online);
            }
        } else if (waiting.containsKey(ticket.id())) {
            standBy(player);
        }
        writeState();
    }

    private void standBy(Player player) {
        if (!inAntechamber(player)) {
            player.setFallDistance(0f);
            player.teleport(antechamber);
        }
        Notes.lane(player, "§7" + Say.t(player, "The floor is being laid out for your party…",
                "Die Ebene wird für deine Gruppe ausgelegt…"));
    }

    private void enter(Ticket ticket, Run run, Player player) {
        idle.remove(player.getUniqueId());
        upTries.remove(player.getUniqueId());
        entered.computeIfAbsent(ticket.id(), key -> new HashSet<>()).add(player.getUniqueId());
        manager.enter(run, player);
    }

    /** The party of the ticket stands on this server too (the plates under the status tile, the frames). */
    private void form(Ticket ticket) {
        PartyAccess party = AetherServices.party();
        if (party != null && ticket.members().size() > 1) {
            party.form(ticket.leader(), ticket.members());
        }
    }

    /** The character is still on its way here, or already on its way out. */
    private boolean crossing(UUID player) {
        return remote.host().isArriving(player) || remote.host().isHeld(player);
    }

    private boolean isWaiting(UUID player) {
        for (Waiting wait : waiting.values()) {
            if (wait.players().contains(player)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ going up

    /**
     * Back up to the Undercroft: out of the run first (its game mode, a shade, an oath are given back before the
     * character is packed), onto the antechamber, then across. The main world's server when the Undercroft's does not
     * answer twice.
     */
    public void up(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (manager.of(player) != null) {
            manager.leave(player, false);
        }
        if (antechamber != null && player.getWorld() != antechamber.getWorld()) {
            player.setFallDistance(0f);
            player.teleport(antechamber);
        }
        if (stopping || !plugin.isEnabled()) {
            return;
        }
        UUID id = player.getUniqueId();
        idle.put(id, System.currentTimeMillis());
        int tries = upTries.merge(id, 1, Integer::sum);
        boolean sent = tries <= 2 ? remote.transferToUndercroft(player) : remote.transferHome(player);
        if (!sent && tries > 2) {
            Notes.lane(player, "§7" + Say.t(player, "The way up is closed right now. Try /spawn in a moment.",
                    "Der Weg hinauf ist gerade zu. Versuch gleich /spawn."));
        }
    }

    // ------------------------------------------------------------------ every second

    private void tick() {
        age++;
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Run> entry : new ArrayList<>(runs.entrySet())) {
            String id = entry.getKey();
            Run run = entry.getValue();
            Ticket ticket = tickets.get(id);
            if (run.closed()) {
                runs.remove(id);
                tickets.remove(id);
                entered.remove(id);
                folder.end(id);
                continue;
            }
            // the run waits for members still on the way while their door may stand open
            boolean all = ticket == null || entered.getOrDefault(id, Set.of()).containsAll(ticket.members());
            run.hold(!all && ticket != null && now < ticket.until());
        }
        // whoever stands in the antechamber without a run or a party on the way goes up again
        int wait = Math.max(10, tune.i("floor.idle-seconds")) * 1000;
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (manager.of(player) != null || isWaiting(id) || crossing(id)) {
                idle.remove(id);
                continue;
            }
            Long since = idle.putIfAbsent(id, now);
            if (since != null && now - since > wait) {
                idle.put(id, now);
                up(player);
            }
        }
        if (age % Math.max(1, tune.i("floor.state-seconds")) == 0) {
            writeState();
        }
        if (age % 600 == 0) {
            int gone = folder.sweep();
            if (gone > 0) {
                plugin.getLogger().info("The Deep's shared folder: " + gone + " old ticket(s) deleted.");
            }
        }
    }

    private void writeState() {
        if (stopping) {
            return;
        }
        List<String> taken = new ArrayList<>(runs.keySet());
        taken.addAll(waiting.keySet());
        int open = 0;
        for (Run run : manager.all()) {
            if (!run.closed()) {
                open++;
            }
        }
        folder.state(new DeepFolder.FloorState(floor, System.currentTimeMillis(), Math.max(open, runs.size()) + waiting.size(),
                tune.i("run.max-runs"), manager.readyWorlds(floor), Bukkit.getOnlinePlayers().size(), taken));
    }
}
