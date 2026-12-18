package de.aetherion.dungeons.bridge;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.exile.Say;
import de.aetherion.core.network.CharacterHost;
import de.aetherion.core.network.CharacterStore;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.floors.FloorHost;
import de.aetherion.dungeons.hub.HubService;
import de.aetherion.dungeons.ui.Notes;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The way between the main world and the Undercroft. On the main world a ball in the air is the gate
 * ({@code hub-portal}): walking into it takes the player down, across the network when the Deep runs on its own
 * server, by a plain teleport when one server holds both. Every arrival on this backend goes through here, so the
 * character is in place before anything else reads it.
 */
public final class GateBridge implements Listener {

    private final Plugin plugin;
    private Tune tune;
    private final RemoteServerBridge remote;
    private final CharacterHost host;
    private final long joinGraceMs;
    private final Map<UUID, Long> cooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Long> joinGrace = new ConcurrentHashMap<>();
    private HubService hub;
    private FloorHost floorHost;

    public GateBridge(Plugin plugin, Tune tune, RemoteServerBridge remote) {
        this.plugin = plugin;
        this.tune = tune;
        this.remote = remote;
        this.host = remote.host();
        this.joinGraceMs = Math.max(1000L, tune.main().getLong("remote-transfer.join-grace-ms"));
    }

    public void hub(HubService service) {
        this.hub = service;
    }

    /** On a floor's own server: who takes arrivals into the runs and sends them back up. */
    public void floorHost(FloorHost host) {
        this.floorHost = host;
    }

    /** The config was read again. */
    public void tune(Tune fresh) {
        this.tune = fresh;
    }

    /** Where a player stands on the main world after the stair up. */
    public Location homeArrival() {
        World world = Bukkit.getWorld(tune.s("home-arrival.world"));
        if (world == null) {
            return null;
        }
        return new Location(world, tune.d("home-arrival.x"), tune.d("home-arrival.y"), tune.d("home-arrival.z"),
                (float) tune.d("home-arrival.yaw"), (float) tune.d("home-arrival.pitch"));
    }

    /** One server holds both: the stair up is a teleport. */
    public void home(Player player) {
        Location at = homeArrival();
        player.setFallDistance(0f);
        player.teleport(at != null ? at : Bukkit.getWorlds().get(0).getSpawnLocation());
    }

    /** Takes the player to the Undercroft from anywhere: across the network, or by a teleport. */
    public boolean toHub(Player player) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        if (remote.remoteDungeonsEnabled()) {
            return remote.transferToDungeon(player, 0, false);
        }
        if (remote.isFloorRole()) {
            if (floorHost == null) {
                return remote.transferToUndercroft(player);
            }
            floorHost.up(player);
            return true;
        }
        return hub != null && hub.standing() && hub.arrive(player);
    }

    private boolean inPortal(Location at) {
        if (at == null || at.getWorld() == null || !tune.b("hub-portal.enabled")
                || !at.getWorld().getName().equalsIgnoreCase(tune.s("hub-portal.world"))) {
            return false;
        }
        double dx = at.getX() - tune.d("hub-portal.x");
        double dy = at.getY() - tune.d("hub-portal.y");
        double dz = at.getZ() - tune.d("hub-portal.z");
        double radius = Math.max(1.0, tune.d("hub-portal.radius"));
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if ((!remote.isHubRole() && remote.enabled()) || event.getTo() == null
                || !tune.b("hub-portal.enabled")) {
            return;
        }
        herald(event);
        if (!inPortal(event.getTo()) || inPortal(event.getFrom())) {
            return;
        }
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        Long grace = joinGrace.get(player.getUniqueId());
        Long last = cooldown.get(player.getUniqueId());
        if ((grace != null && now < grace) || (last != null && now - last < tune.main().getLong("hub-portal.cooldown-ms"))) {
            return;
        }
        cooldown.put(player.getUniqueId(), now);
        toHub(player);
    }

    /** When each player last heard Rook's word at the Deepgate. */
    private final Map<UUID, Long> heard = new ConcurrentHashMap<>();
    private static final long HERALD_AGAIN_MS = 15L * 60_000L;

    /**
     * Somebody walks up to the Deepgate: Rook, who keeps it, says where the stair goes (2026-12-17, Robb: "niemand
     * sagt bescheid"). On the caption plate, never the chat; once in a quarter of an hour. {@code hub-portal.herald}
     * false keeps him quiet; {@code hub-portal.herald-radius} (blocks round the gate, default 9) is how near.
     */
    private void herald(PlayerMoveEvent event) {
        Location to = event.getTo();
        Location from = event.getFrom();
        if (to == null || to.getWorld() == null || (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ())
                || !tune.main().getBoolean("hub-portal.herald", true)
                || !to.getWorld().getName().equalsIgnoreCase(tune.s("hub-portal.world"))) {
            return;
        }
        double reach = tune.main().getDouble("hub-portal.herald-radius", 9.0);
        double dx = to.getX() - tune.d("hub-portal.x");
        double dz = to.getZ() - tune.d("hub-portal.z");
        double dy = to.getY() - tune.d("hub-portal.y");
        if (dx * dx + dz * dz > reach * reach || Math.abs(dy) > 7.0 || inPortal(to)) {
            return;
        }
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        Long last = heard.get(player.getUniqueId());
        if (last != null && now - last < HERALD_AGAIN_MS) {
            return;
        }
        heard.put(player.getUniqueId(), now);
        de.aetherion.core.api.Spoken.line(player, "Rook", Say.t(player,
                "This is the Deepgate. The stair goes down to the Undercroft, the Dungeon Hub. A few steps and the dark"
                        + " takes you there.",
                "Das ist das Deepgate. Die Treppe führt hinab in die Unterkirche, zum Dungeon Hub. Ein paar Stufen, dann"
                        + " trägt dich das Dunkel hin."));
    }

    /**
     * LOWEST: the character must be in place before other plugins' join handlers read it (loadouts, quests, pets).
     * Where the player then stands is decided a few ticks later.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        joinGrace.put(player.getUniqueId(), System.currentTimeMillis() + joinGraceMs);
        arrive(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cooldown.remove(event.getPlayer().getUniqueId());
        joinGrace.remove(event.getPlayer().getUniqueId());
        heard.remove(event.getPlayer().getUniqueId());
    }

    /** Join (and plugin reload): one pipeline for every arrival. */
    public void arrive(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        host.arrive(player, result -> Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                settle(player, result);
            }
        }, 8L));
    }

    private void settle(Player player, CharacterStore.ApplyResult result) {
        if (remote.isFloorRole() && remote.enabled()) {
            // a floor's own server: into the party's run, or back up (a quit's snapshot names the floor it left)
            if (floorHost != null) {
                floorHost.arrive(player, result.dcFloor());
            } else {
                remote.transferToUndercroft(player);
            }
            return;
        }
        boolean deep = remote.isDungeonRole() || !remote.enabled();
        if (result.dcFloor() > 0) {
            // a run does not wait for someone who left: it closed, nothing was lost
            if (deep && hub != null && hub.standing()) {
                hub.arrive(player);
            } else {
                home(player);
            }
            Notes.feed(player, BarChrome.Icon.GATE, Say.t(player, "Floor " + result.dcFloor() + " closed behind you",
                    "Ebene " + result.dcFloor() + " hat sich hinter dir geschlossen"), Notes.PALE,
                    List.of(Say.t(player, "§7Your gear is safe.", "§7Deine Ausrüstung ist sicher.")), 100);
            return;
        }
        if (!remote.enabled() || result.sameServerRelog(host.serverName())) {
            return;
        }
        if (remote.isDungeonRole()) {
            if (hub != null && cameFrom(result, "floor", null) && result.pendingFloor() <= 0) {
                // back up from a floor's own server
                hub.back(player);
                return;
            }
            if ((!cameFrom(result, "hub", remote.returnServer()) && !cameFrom(result, "floor", null)) || hub == null) {
                return;
            }
            hub.arrive(player);
            if (result.pendingFloor() > 0) {
                int floor = result.pendingFloor();
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) {
                        hub.staffStart(player, floor, null);
                    }
                }, 15L);
            }
        } else if (cameFrom(result, "dungeon", remote.targetServer()) || cameFrom(result, "floor", null)) {
            home(player);
        }
    }

    /**
     * Whether the applied character came over the gate from the other side: snapshots from the gate carry its
     * role ({@code hub} / {@code dungeon}) as {@code from-server}, older ones the server name.
     */
    private static boolean cameFrom(CharacterStore.ApplyResult result, String role, String server) {
        if (!result.applied() || result.fromServer() == null) {
            return false;
        }
        String from = result.fromServer().trim();
        return role.equalsIgnoreCase(from) || (server != null && server.equalsIgnoreCase(from));
    }
}
