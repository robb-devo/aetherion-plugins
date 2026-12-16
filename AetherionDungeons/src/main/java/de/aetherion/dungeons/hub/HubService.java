package de.aetherion.dungeons.hub;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.DeepAccess;
import de.aetherion.core.api.HudStage;
import de.aetherion.core.exile.Say;
import de.aetherion.core.npc.FancyBody;
import de.aetherion.dungeons.bridge.PartyBridge;
import de.aetherion.dungeons.bridge.RemoteServerBridge;
import de.aetherion.dungeons.config.Sounds;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.data.DeepRuns;
import de.aetherion.dungeons.data.Records;
import de.aetherion.dungeons.run.Grade;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.RunManager;
import de.aetherion.dungeons.run.world.Gate;
import de.aetherion.dungeons.run.world.Props;
import de.aetherion.dungeons.run.world.RunWorlds;
import de.aetherion.dungeons.run.mob.FloorSpec;
import de.aetherion.dungeons.run.pool.GateSpec;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.ui.Notes;
import de.aetherion.dungeons.ui.Plates;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Undercroft: where parties meet between runs. The Keeper and his ledger, the Scribe and the records wall,
 * the smith's bench, the three floor doors (each with a plate that tells every player their own state), the way
 * in from the main world and the stair back up to it.
 */
public final class HubService implements Listener {

    private static final String BODY_PREFIX = "ae_dgn_hub_";

    /** A party whose floor door stands open. */
    private static final class DoorWait {
        Run run;
        int floor;
        final Set<UUID> party = new HashSet<>();
        int until;
    }

    private final JavaPlugin plugin;
    private final Tune tune;
    private final Sounds sounds;
    private final RunManager manager;
    private final RemoteServerBridge remote;
    private final Plates plates;
    private final Ledger ledger;
    private final Map<Integer, Gate> doors = new HashMap<>();
    private final Map<Integer, Location> doorSpots = new HashMap<>();
    private final List<DoorWait> waits = new ArrayList<>();
    private final Set<UUID> asking = new HashSet<>();
    private final Map<UUID, Long> returned = new HashMap<>();
    private HubWorld hub;
    private Interaction bench;
    private BukkitTask task;
    private boolean standing;
    private int age;
    private Consumer<Player> home = player -> { };
    private final Consumer<Player> langListener = this::langChanged;

    public HubService(JavaPlugin plugin, Tune tune, Sounds sounds, RunManager manager, RemoteServerBridge remote) {
        this.plugin = plugin;
        this.tune = tune;
        this.sounds = sounds;
        this.manager = manager;
        this.remote = remote;
        this.plates = new Plates(plugin);
        this.ledger = new Ledger(manager, this::begin);
    }

    /** Where the stair up leads on a server that holds both the main world and the Deep. */
    public void home(Consumer<Player> way) {
        this.home = way;
    }

    public void start() {
        hub = HubWorld.open(plugin, tune, this::furnish);
        if (hub == null) {
            return;
        }
        manager.toHub(this::gather);
        manager.onRecords(() -> plates.refreshAll(hub.world.getPlayers()));
        AetherServices.addLangListener(langListener);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 5L, 5L);
    }

    private void langChanged(Player player) {
        if (standing && hub != null && player.getWorld() == hub.world) {
            plates.refresh(player);
        }
    }

    public boolean standing() {
        return standing && hub != null;
    }

    public World world() {
        return hub == null ? null : hub.world;
    }

    // ------------------------------------------------------------------ what stands in the hub

    private void furnish() {
        float scale = (float) tune.d("hub.plates.scale");
        float view = (float) tune.d("hub.plates.view-range");
        double npcLift = tune.d("hub.plates.npc-lift");
        body("keeper", "dungeon_keeper", "Keeper of the Deep", "Hüter der Tiefe", scale, view, npcLift);
        body("scribe", "dungeon_scribe", "The Scribe", "Der Schreiber", scale, view, npcLift);
        Location station = hub.at("station");
        if (station != null) {
            String skin = tune.s("hub.smith-skin");
            boolean body = !skin.isBlank() && plugin.getResource("skins/cast/" + skin + ".png") != null
                    && spawnBody("smith", skin, station);
            if (!body) {
                // no painted smith yet: the bench itself is the thing to click
                bench = station.getWorld().spawn(station, Interaction.class, i -> {
                    i.setPersistent(false);
                    i.setInteractionWidth(2.2f);
                    i.setInteractionHeight(2.0f);
                    i.setResponsive(true);
                });
            }
            plates.add(station.clone().add(0, npcLift, 0), scale, view, 200,
                    player -> "§6" + Say.t(player, "Reliquary Bench", "Reliquienbank"));
        }
        for (FloorSpec spec : manager.table.floors().values()) {
            door(spec, scale, view);
        }
        wall();
        try {
            FancyBody.onClick(plugin, BODY_PREFIX, (player, name, left) -> {
                if (name.endsWith("keeper")) {
                    ledger.keeper(player);
                } else if (name.endsWith("scribe")) {
                    ledger.scribe(player);
                } else if (name.endsWith("smith")) {
                    openStation(player);
                }
            });
        } catch (RuntimeException | LinkageError ignored) {
            // no bodies on this backend
        }
        standing = true;
        plates.refreshAll(hub.world.getPlayers());
        plugin.getLogger().info("The Undercroft stands in " + hub.world.getName() + ".");
    }

    private void body(String mark, String skin, String nameEn, String nameDe, float scale, float view, double lift) {
        Location at = hub.at(mark);
        if (at == null) {
            return;
        }
        spawnBody(mark, skin, at);
        plates.add(at.clone().add(0, lift, 0), scale, view, 200, player -> "§e" + Say.t(player, nameEn, nameDe));
    }

    private boolean spawnBody(String name, String skin, Location at) {
        try {
            return FancyBody.available() && FancyBody.spawn(new FancyBody.Spec(plugin, BODY_PREFIX + name, at)
                    .skin(skin, false).turnToPlayer(true, 8));
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().warning("No body for " + name + ": " + e);
            return false;
        }
    }

    private void door(FloorSpec spec, float scale, float view) {
        int floor = spec.floor();
        Location at = hub.at("door_f" + floor);
        if (at == null) {
            return;
        }
        doorSpots.put(floor, at);
        GateSpec gate = hub.pool.gates.get(floor);
        if (gate != null) {
            ItemDisplay prop = Props.spawn(at, Props.item(gate.cmd()), at.getYaw(), gate.scale(), gate.lift(),
                    PropRow.DEFAULT_VIEW);
            doors.put(floor, new Gate(hub.world, prop, gate, at.getYaw(), List.of(), at));
        }
        plates.add(at.clone().add(0, tune.d("hub.plates.door-lift"), 0), scale * 1.3f, view, 240, player -> {
            boolean german = Say.german(player);
            String head = "§f" + (german ? "Ebene " : "Floor ") + floor + " · " + manager.table.say(player, spec.name());
            DeepRuns.Entry entry = manager.runs.entry(player.getUniqueId(), floor);
            String state;
            if (!manager.hasPool(floor)) {
                state = german ? "§8Noch nicht freigelegt" : "§8Not dug out yet";
            } else if (!manager.runs.open(player.getUniqueId(), floor)) {
                state = "§c" + (german ? "Verschlossen · erst Ebene " : "Locked · clear Floor ") + (floor - 1);
            } else if (entry != null && entry.clears() > 0) {
                state = "§6" + (german ? "Bezwungen · " : "Cleared · ") + Grade.clock(entry.bestSeconds())
                        + (entry.bestGrade() == null ? "" : " · " + entry.bestGrade().name());
            } else {
                state = "§a" + (german ? "Offen" : "Open");
            }
            return head + "\n" + state;
        });
    }

    private void wall() {
        Location at = hub.at("records_wall");
        if (at == null) {
            return;
        }
        int top = Math.max(1, tune.i("hub.wall.top-parties"));
        plates.wall(at, (float) tune.d("hub.wall.scale"), (float) tune.d("hub.wall.view-range"),
                tune.i("hub.wall.line-width"), player -> {
                    boolean german = Say.german(player);
                    StringBuilder out = new StringBuilder("§6" + (german ? "Die Schnellsten der Tiefe" : "Fastest in the Deep"));
                    for (FloorSpec spec : manager.table.floors().values()) {
                        List<Records.Row> rows = manager.records.top(spec.floor(), top);
                        out.append("\n§f").append(german ? "Ebene " : "Floor ").append(spec.floor()).append(" · ")
                                .append(manager.table.say(player, spec.name()));
                        if (rows.isEmpty()) {
                            out.append("\n§8").append(german ? "noch niemand" : "nobody yet");
                        }
                        for (Records.Row row : rows) {
                            out.append("\n§e").append(Grade.clock(row.seconds())).append(" §7")
                                    .append(row.grade() == null ? "" : row.grade().name() + " ")
                                    .append(String.join(", ", row.names()));
                        }
                    }
                    return out.toString();
                });
    }

    private void openStation(Player player) {
        DeepAccess deep = AetherServices.deep();
        if (deep == null) {
            sounds.to(player, "deny");
            Notes.lane(player, Say.t(player, "§7The bench is cold.", "§7Die Bank ist kalt."));
            return;
        }
        deep.openStation(player);
    }

    // ------------------------------------------------------------------ coming and going

    /** A player comes down from the main world. */
    public boolean arrive(Player player) {
        return bring(player, "arrival", true);
    }

    /** A player comes back from a run. */
    public void gather(Player player) {
        if (!bring(player, "gather", false)) {
            player.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
        }
    }

    private boolean bring(Player player, String mark, boolean card) {
        Location at = hub == null ? null : hub.at(mark);
        if (at == null || !player.isOnline()) {
            return false;
        }
        player.setFallDistance(0f);
        player.teleport(at);
        if (card) {
            HudStage.place(player, manager.table.say(player, hub.pool.name),
                    Say.t(player, "Speak to the Keeper to descend.", "Sprich mit dem Hüter, um hinabzusteigen."));
            sounds.to(player, "floor-arrive");
        }
        plates.refresh(player);
        return true;
    }

    // ------------------------------------------------------------------ starting a run

    private boolean refuse(Player player, String en, String de) {
        sounds.to(player, "deny");
        Notes.lane(player, "§7" + Say.t(player, en, de));
        return false;
    }

    /** The ledger's start: the leader opens a floor for the party that stands in the hub. */
    public boolean begin(Player leader, int floor) {
        if (!standing() || leader.getWorld() != hub.world) {
            return false;
        }
        if (!manager.hasPool(floor)) {
            return refuse(leader, "This floor is not dug out yet.", "Diese Ebene ist noch nicht freigelegt.");
        }
        if (PartyBridge.inParty(leader) && !PartyBridge.isLeader(leader)) {
            return refuse(leader, "Only your party's leader opens a floor.", "Nur der Anführer deiner Gruppe öffnet eine Ebene.");
        }
        List<Player> party = new ArrayList<>(PartyBridge.onlineMembers(leader));
        if (!party.contains(leader)) {
            party.add(leader);
        }
        if (party.size() > tune.i("run.party-max")) {
            return refuse(leader, "A party of at most " + tune.i("run.party-max") + " goes down.",
                    "Höchstens " + tune.i("run.party-max") + " steigen gemeinsam hinab.");
        }
        for (Player member : party) {
            if (member.getWorld() != hub.world) {
                return refuse(leader, member.getName() + " is not in the Undercroft.",
                        member.getName() + " ist nicht in der Unterkirche.");
            }
            if (!manager.runs.open(member.getUniqueId(), floor)) {
                return refuse(leader, member.getName() + " has not cleared Floor " + (floor - 1) + ".",
                        member.getName() + " hat Ebene " + (floor - 1) + " noch nicht bezwungen.");
            }
            if (manager.of(member) != null || waiting(member)) {
                return refuse(leader, member.getName() + " is already on the way down.",
                        member.getName() + " ist schon auf dem Weg hinab.");
            }
        }
        if (!asking.add(leader.getUniqueId())) {
            return refuse(leader, "The door is being opened.", "Die Tür wird schon geöffnet.");
        }
        Set<UUID> ids = new HashSet<>();
        party.forEach(member -> ids.add(member.getUniqueId()));
        RunManager.Refusal refusal = manager.request(leader.getUniqueId(), floor, null,
                run -> open(run, floor, leader.getUniqueId(), ids));
        if (refusal != null) {
            asking.remove(leader.getUniqueId());
            return refusal == RunManager.Refusal.FULL
                    ? refuse(leader, "The Deep is full. Try again in a moment.", "Die Tiefe ist voll. Versuch es gleich wieder.")
                    : refuse(leader, "The floor could not be opened.", "Die Ebene ließ sich nicht öffnen.");
        }
        if (asking.contains(leader.getUniqueId())) {
            for (Player member : party) {
                Notes.lane(member, "§7" + Say.t(member, "The Keeper unlocks the door of Floor " + floor + "…",
                        "Der Hüter schließt die Tür zu Ebene " + floor + " auf…"));
            }
        }
        return true;
    }

    private boolean waiting(Player player) {
        for (DoorWait wait : waits) {
            if (wait.party.contains(player.getUniqueId())) {
                return true;
            }
        }
        return false;
    }

    private void open(Run run, int floor, UUID leader, Set<UUID> party) {
        asking.remove(leader);
        DoorWait wait = new DoorWait();
        wait.run = run;
        wait.floor = floor;
        wait.party.addAll(party);
        wait.until = age + Math.max(1, tune.ticks("hub.door-wait-seconds") / 5);
        waits.add(wait);
        Gate gate = doors.get(floor);
        Location at = doorSpots.get(floor);
        if (gate != null) {
            gate.set(plugin, true);
        }
        if (at != null) {
            sounds.at(at, "hub-door");
        }
        for (UUID id : party) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                Notes.lane(member, "§f" + Say.t(member, "The door of Floor " + floor + " stands open. Walk through.",
                        "Die Tür zu Ebene " + floor + " steht offen. Geh hindurch."));
            }
        }
    }

    /** Staff: straight into a run of a floor, no door and no gate of progress. */
    public RunManager.Refusal staffStart(Player player, int floor, Long seed) {
        List<Player> party = new ArrayList<>();
        for (Player member : PartyBridge.onlineMembers(player)) {
            if (manager.of(member) == null) {
                party.add(member);
            }
        }
        if (!party.contains(player)) {
            party.add(player);
        }
        return manager.request(player.getUniqueId(), floor, seed, run -> {
            for (Player member : party) {
                if (member.isOnline()) {
                    manager.enter(run, member);
                }
            }
        });
    }

    // ------------------------------------------------------------------ the tick (every 5 ticks)

    private void tick() {
        age++;
        if (!standing()) {
            return;
        }
        int[] stair = hub.box("return_box");
        long now = System.currentTimeMillis();
        for (Player player : hub.world.getPlayers()) {
            Location at = player.getLocation();
            if (at.getY() < hub.floorY - 20) {
                gather(player);
                continue;
            }
            if (stair != null && at.getBlockX() >= stair[0] && at.getBlockX() <= stair[3] && at.getBlockY() >= stair[1] - 1
                    && at.getBlockY() <= stair[4] + 1 && at.getBlockZ() >= stair[2] && at.getBlockZ() <= stair[5]) {
                Long last = returned.get(player.getUniqueId());
                if (last == null || now - last > tune.i("hub.return-cooldown-ms")) {
                    returned.put(player.getUniqueId(), now);
                    sounds.to(player, "stair-out");
                    if (remote != null && remote.enabled() && remote.isDungeonRole()) {
                        remote.transferHome(player);
                    } else {
                        home.accept(player);
                    }
                }
            }
        }
        double reach = tune.d("hub.door-reach");
        for (DoorWait wait : new ArrayList<>(waits)) {
            Location door = doorSpots.get(wait.floor);
            boolean over = age >= wait.until || wait.run.closed();
            for (UUID id : new ArrayList<>(wait.party)) {
                Player member = Bukkit.getPlayer(id);
                if (member == null || member.getWorld() != hub.world) {
                    wait.party.remove(id);
                    continue;
                }
                boolean through = door != null && member.getLocation().distanceSquared(door) <= reach * reach;
                if ((through || over) && !wait.run.closed()) {
                    wait.party.remove(id);
                    manager.enter(wait.run, member);
                }
            }
            if (over || wait.party.isEmpty()) {
                waits.remove(wait);
                boolean others = false;
                for (DoorWait other : waits) {
                    others |= other.floor == wait.floor;
                }
                Gate gate = doors.get(wait.floor);
                if (!others && gate != null) {
                    gate.set(plugin, false);
                }
            }
        }
    }

    // ------------------------------------------------------------------ events of the hub world

    private boolean here(World world) {
        return hub != null && world == hub.world;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (RunWorlds.isRun(player.getWorld()) && manager.of(player) == null) {
                gather(player);
            } else if (here(player.getWorld())) {
                plates.refresh(player);
            }
        }, 10L);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (here(player.getWorld()) && standing) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    plates.refresh(player);
                }
            }, 5L);
        } else if (here(event.getFrom())) {
            plates.refresh(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plates.forget(event.getPlayer());
        asking.remove(event.getPlayer().getUniqueId());
        returned.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {
        if (bench != null && event.getRightClicked().getUniqueId().equals(bench.getUniqueId())
                && event.getHand() == org.bukkit.inventory.EquipmentSlot.HAND) {
            event.setCancelled(true);
            openStation(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player && here(event.getEntity().getWorld())
                && event.getCause() != EntityDamageEvent.DamageCause.FALL
                && event.getCause() != EntityDamageEvent.DamageCause.VOID
                && event.getCause() != EntityDamageEvent.DamageCause.KILL) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (here(event.getLocation().getWorld()) && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM
                && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.COMMAND) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (here(event.getBlock().getWorld()) && !builder(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (here(event.getBlock().getWorld()) && !builder(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private static boolean builder(Player player) {
        return player.getGameMode() == GameMode.CREATIVE && player.hasPermission("aetherion.dungeon.admin");
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        AetherServices.removeLangListener(langListener);
        plates.clear();
        if (bench != null) {
            bench.remove();
        }
        try {
            FancyBody.removeAll(BODY_PREFIX);
        } catch (RuntimeException | LinkageError ignored) {
            // no bodies on this backend
        }
        standing = false;
    }
}
