package de.aetherion.dungeons.hub;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CompassGoal;
import de.aetherion.core.api.DeepAccess;
import de.aetherion.core.api.HudStage;
import de.aetherion.core.api.TextWidth;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.core.exile.Say;
import de.aetherion.core.npc.FancyBody;
import de.aetherion.dungeons.bridge.PartyBridge;
import de.aetherion.dungeons.floors.FloorLinks;
import de.aetherion.dungeons.floors.Ticket;
import de.aetherion.dungeons.bridge.RemoteServerBridge;
import de.aetherion.dungeons.config.Sounds;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.data.DeepRuns;
import de.aetherion.dungeons.data.Records;
import de.aetherion.dungeons.run.Grade;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.RunManager;
import de.aetherion.dungeons.run.world.RunWorlds;
import de.aetherion.dungeons.run.mob.FloorSpec;
import de.aetherion.dungeons.run.pool.GateSpec;
import de.aetherion.dungeons.ui.Desk;
import de.aetherion.dungeons.ui.Notes;
import de.aetherion.dungeons.ui.Plates;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Interaction;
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
 *
 * <p>Since Robb's first run (2026-12-17: "hier erklärt niemand irgendwas, es gibt nur stille menüs. keinerlei weg
 * weiser") the three of them talk before their menus open ({@link Desk}: the menu behind a gold chip, a newcomer's
 * questions as the other chips), the Keeper welcomes a newcomer once, and the way is shown: arrows on the ground and
 * the compass's mark to the Keeper until he was heard, and to the open door once he opened it.
 *
 * <p>Since Robb's second run (2026-12-17) a floor's door stays open for the party until they walk through, leave the
 * Undercroft or let it stand for {@code hub.door-hold-seconds}; it opens for that party alone ({@link HubDoor}), the
 * arrows come back when they turn away from it, and nobody is pulled down without walking through.
 */
public final class HubService implements Listener {

    private static final String BODY_PREFIX = "ae_dgn_hub_";

    /**
     * Where an open door leads: a run on this server, or the floor's own server (Robb 2026-12-17: each floor on a
     * server of its own; the party's ticket lies in the Deep's shared folder and each member crosses on walking through).
     */
    private interface DoorWay {
        /** An empty run stays while the door stands open for its party. */
        void hold(boolean on);

        /** The run is over (or the floor's server let the ticket go): the door falls. */
        boolean closed();

        /** The door fell shut before anyone walked through. */
        void release();

        /** A member walked through. */
        void enter(Player member);
    }

    private final class LocalWay implements DoorWay {
        private final Run run;

        LocalWay(Run run) {
            this.run = run;
        }

        @Override
        public void hold(boolean on) {
            run.hold(on);
        }

        @Override
        public boolean closed() {
            return run.closed();
        }

        @Override
        public void release() {
            manager.release(run);
        }

        @Override
        public void enter(Player member) {
            manager.enter(run, member);
        }
    }

    private final class RemoteWay implements DoorWay {
        private final Ticket ticket;

        RemoteWay(Ticket ticket) {
            this.ticket = ticket;
        }

        @Override
        public void hold(boolean on) {
            // the floor's server keeps the run for the party while the ticket says so
        }

        @Override
        public boolean closed() {
            return !links.alive(ticket.id());
        }

        @Override
        public void release() {
            links.drop(ticket.id());
        }

        @Override
        public void enter(Player member) {
            if (!links.send(member, ticket.floor())) {
                refuse(member, "The way down is closed right now. Ask the Keeper again in a moment.",
                        "Der Weg hinab ist gerade zu. Frag den Hüter gleich noch einmal.");
            }
        }
    }

    /** A party whose floor door stands open. */
    private static final class DoorWait {
        DoorWay way;
        int floor;
        final Set<UUID> party = new HashSet<>();
        /** Members who came to the door's front: the arrows there are spent, and come back if they turn away. */
        final Set<UUID> near = new HashSet<>();
        int born;
        /** Someone of the party walked through: the run lives by them now, and the door waits on for the rest. */
        boolean through;
    }

    private final JavaPlugin plugin;
    private final Tune tune;
    private final Sounds sounds;
    private final RunManager manager;
    private final RemoteServerBridge remote;
    private final Plates plates;
    private final RecordsBoard board = new RecordsBoard();
    private final DoorCard cards = new DoorCard();
    private final Ledger ledger;
    private final Map<Integer, HubDoor> doors = new HashMap<>();
    private final Map<Integer, Location> doorSpots = new HashMap<>();
    private final List<DoorWait> waits = new ArrayList<>();
    private final Set<UUID> asking = new HashSet<>();
    private final Map<UUID, Long> returned = new HashMap<>();
    private HubWorld hub;
    private Desk keeper;
    private Desk scribe;
    private Desk smith;
    private Interaction bench;
    private BukkitTask task;
    private boolean standing;
    private int age;
    private Consumer<Player> home = player -> { };
    /** The floors on servers of their own; null when this server runs every floor itself. */
    private FloorLinks links;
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

    /** The floors that run on servers of their own (set before {@link #start}). */
    public void links(FloorLinks floors) {
        this.links = floors;
    }

    private boolean elsewhere(int floor) {
        return links != null && links.remote(floor);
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
        try {
            // Robb 2026-12-17: the same compass with its map everywhere on the network. The Undercroft is one room:
            // its floor, the three floor doors, the way up and the three desks, laid into the compass like a run.
            de.aetherion.core.api.HudMap.Plan plan = undercroftPlan(hub);
            de.aetherion.core.api.HudMap.source(MAP_OWNER, player -> hub != null && player.getWorld() == hub.world ? plan : null);
        } catch (RuntimeException | LinkageError ignored) {
            // an older Core: the compass stays bare in the Undercroft
        }
    }

    private static final String MAP_OWNER = "AetherionDungeons:undercroft";

    /** The Undercroft's plan for the compass (1 block a pixel: the room fills the window). */
    static de.aetherion.core.api.HudMap.Plan undercroftPlan(HubWorld hub) {
        java.util.List<de.aetherion.core.api.HudMap.Box> boxes = new java.util.ArrayList<>();
        int size = hub.room.size;
        boxes.add(new de.aetherion.core.api.HudMap.Box(hub.originX, hub.originZ, hub.originX + size, hub.originZ + size,
                de.aetherion.core.api.HudMap.Paint.CLEARED));
        for (String door : new String[] {"door_f1", "door_f2", "door_f3"}) {
            Location at = hub.at(door);
            if (at != null) {
                boxes.add(new de.aetherion.core.api.HudMap.Box(at.getX() - 2.5, at.getZ() - 2.5, at.getX() + 2.5, at.getZ() + 1.0,
                        de.aetherion.core.api.HudMap.Paint.OPEN));
            }
        }
        int[] up = hub.box("return_box");
        if (up != null) {
            boxes.add(new de.aetherion.core.api.HudMap.Box(up[0] - 1, up[2] - 2, up[3] + 2, up[5] + 1,
                    de.aetherion.core.api.HudMap.Paint.EXIT));
        }
        for (String desk : new String[] {"keeper", "scribe", "station"}) {
            Location at = hub.at(desk);
            if (at != null) {
                boxes.add(new de.aetherion.core.api.HudMap.Box(at.getX() - 1, at.getZ() - 1, at.getX() + 1, at.getZ() + 1,
                        de.aetherion.core.api.HudMap.Paint.MARK));
            }
        }
        return new de.aetherion.core.api.HudMap.Plan(1, boxes);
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
        desks();
        body("keeper", "dungeon_keeper", "Keeper of the Deep", "Hüter der Tiefe", "Descend · Questions",
                "Hinabsteigen · Fragen", keeper, Material.LANTERN, scale, view, npcLift);
        body("scribe", "dungeon_scribe", "The Scribe", "Der Schreiber", "Records · Grades", "Rekorde · Wertung",
                scribe, Material.WRITABLE_BOOK, scale, view, npcLift);
        Location station = hub.at("station");
        if (station != null) {
            String skin = tune.s("hub.smith-skin");
            boolean body = !skin.isBlank() && plugin.getResource("skins/cast/" + skin + ".png") != null
                    && spawnBody("smith", skin, station);
            if (body) {
                badge("dgn_smith_en", "The Smith", "§6", Material.ANVIL, station);
            } else {
                // no painted smith yet: the bench itself is the thing to click
                bench = station.getWorld().spawn(station, Interaction.class, i -> {
                    i.setPersistent(false);
                    i.setInteractionWidth(2.2f);
                    i.setInteractionHeight(2.0f);
                    i.setResponsive(true);
                });
            }
            plates.add(station.clone().add(0, npcLift, 0), scale, view, 200,
                    player -> badged.contains("dgn_smith_en") || smith != null && smith.talking(player) ? null
                            : "§6" + Say.t(player, "Reliquary Bench", "Reliquienbank") + "\n§7"
                            + Say.t(player, "Cores · Recast · Traits", "Kerne · Umschmieden · Eigenschaften"));
        }
        for (FloorSpec spec : manager.table.floors().values()) {
            door(spec, scale, view);
        }
        wall();
        try {
            FancyBody.onClick(plugin, BODY_PREFIX, (player, name, left) -> {
                if (name.endsWith("keeper")) {
                    talkKeeper(player);
                } else if (name.endsWith("scribe")) {
                    talk(player, scribe, ledger::scribe);
                } else if (name.endsWith("smith")) {
                    talk(player, smith, this::openStation);
                }
            });
        } catch (RuntimeException | LinkageError ignored) {
            // no bodies on this backend
        }
        standing = true;
        plates.refreshAll(hub.world.getPlayers());
        plugin.getLogger().info("The Undercroft stands in " + hub.world.getName() + ".");
    }

    private void body(String mark, String skin, String nameEn, String nameDe, String whatEn, String whatDe, Desk desk,
                      Material hand, float scale, float view, double lift) {
        Location at = hub.at(mark);
        if (at == null) {
            return;
        }
        boolean stands = spawnBody(mark, skin, at);
        // Robb 2026-12-18: "gern kleines niceres name tag hologram. so wie ja eigentlich alle npcs". The badge every
        // NPC of the network wears (Quests draws it; its talk field grows out of it), keyed to the desk's speaker.
        String id = "dgn_" + mark + "_en";
        if (stands) {
            badge(id, nameEn, "§e", hand, at);
        }
        // without Quests: the old plate, the name and what to come for; away while the bubble is up
        plates.add(at.clone().add(0, lift, 0), scale, view, 200, player -> badged.contains(id)
                || desk != null && desk.talking(player) ? null
                : "§e" + Say.t(player, nameEn, nameDe) + "\n§7" + Say.t(player, whatEn, whatDe));
    }

    /** Speaker id → the claim, for the ones Quests did not draw yet (it came up after the hub). */
    private final Map<String, Runnable> unbadged = new HashMap<>();
    private final Set<String> badged = new HashSet<>();

    private void badge(String id, String name, String color, Material hand, Location feet) {
        Location at = feet.clone();
        Runnable claim = () -> {
            if (QuestBadge.claim(id, name, color, hand, at::clone)) {
                unbadged.remove(id);
                if (badged.add(id) && hub != null) {
                    plates.refreshAll(hub.world.getPlayers());
                }
            }
        };
        unbadged.put(id, claim);
        claim.run();
    }

    private void unbadge() {
        for (String id : badged) {
            QuestBadge.release(id);
        }
        badged.clear();
        unbadged.clear();
    }

    // ------------------------------------------------------------------ the people who explain

    private void desks() {
        Location keeperAt = hub.at("keeper");
        Location scribeAt = hub.at("scribe");
        Location stationAt = hub.at("station");
        if (keeperAt != null) {
            keeper = new Desk("dgn_keeper", "Keeper of the Deep", "Hüter der Tiefe", "§e", () -> keeperAt,
                    player -> HubTalk.keeperOpener(player, manager.runs.cleared(player.getUniqueId(), 1)),
                    "Descend…", "Hinabsteigen…", ledger::keeper, HubTalk.keeper(), plates::refresh);
        }
        if (scribeAt != null) {
            scribe = new Desk("dgn_scribe", "The Scribe", "Der Schreiber", "§e", () -> scribeAt, HubTalk::scribeOpener,
                    "Records…", "Chronik…", ledger::scribe, HubTalk.scribe(), plates::refresh);
        }
        if (stationAt != null) {
            smith = new Desk("dgn_smith", "The Smith", "Der Schmied", "§6", () -> stationAt, HubTalk::smithOpener,
                    "Reliquary Bench…", "Reliquienbank…", this::openStation, HubTalk.smith(), plates::refresh);
        }
    }

    /** A click on someone with a desk: their bubble, or (no bubble for this player) their menu as before. */
    private void talk(Player player, Desk desk, Consumer<Player> menu) {
        if (desk == null || !desk.click(player)) {
            menu.accept(player);
        }
    }

    /** The Keeper: a newcomer's welcome the first time, then his desk; the ledger without a bubble. */
    private void talkKeeper(Player player) {
        UUID id = player.getUniqueId();
        boolean heard = manager.runs.heard(id, "keeper");
        if (keeper != null && keeper.open(player, heard ? List.of() : HubTalk.welcome(player))) {
            if (!heard && keeper.talking(player)) {
                manager.runs.hear(id, "keeper");
                unpoint(player);
            }
            return;
        }
        ledger.keeper(player);
    }

    /**
     * The way for a newcomer: arrows on the ground and the compass's mark to the Keeper, until he was heard. A quest's
     * own target wins the compass (Core CompassGoal), and the arrows end when the player is there.
     */
    private void guideToKeeper(Player player) {
        Location at = hub == null ? null : hub.at("keeper");
        if (at == null || manager.runs.heard(player.getUniqueId(), "keeper")) {
            return;
        }
        point(player, at, tune.i("hub.guide-seconds"));
    }

    private static final String GUIDE = "deep_hub";
    private final Set<UUID> pointed = new HashSet<>();

    private void point(Player player, Location at, int seconds) {
        try {
            CompassGoal.set(player, at);
            pointed.add(player.getUniqueId());
        } catch (LinkageError ignored) {
            // an older Core: the arrows alone
        }
        TalkAccess talk = AetherServices.talk();
        if (talk != null) {
            try {
                talk.guideTo(player, at, GUIDE, Math.max(5, seconds));
            } catch (RuntimeException | LinkageError ignored) {
                // an older Quests: the compass alone
            }
        }
    }

    /** Takes back the compass mark and the arrows the hub set (a run's own mark is the run's). */
    private void unpoint(Player player) {
        if (pointed.remove(player.getUniqueId())) {
            try {
                CompassGoal.clear(player);
            } catch (LinkageError ignored) {
                // an older Core
            }
        }
        TalkAccess talk = AetherServices.talk();
        if (talk != null) {
            try {
                talk.unguide(player, GUIDE);
            } catch (RuntimeException | LinkageError ignored) {
                // an older Quests: the arrows end on their own
            }
        }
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
            doors.put(floor, new HubDoor(plugin, at, gate));
        }
        title(floor, spec, at);
        plates.add(at.clone().add(0, tune.d("hub.plates.door-lift"), 0), scale * 1.3f, view, 240, player -> {
            boolean german = Say.german(player);
            DeepRuns.Entry entry = manager.runs.entry(player.getUniqueId(), floor);
            String state;
            if (!manager.hasPool(floor)) {
                state = german ? "§8Noch nicht freigelegt" : "§8Not dug out yet";
            } else if (!manager.runs.open(player.getUniqueId(), floor)) {
                state = "§c" + (german ? "Verschlossen · erst Ebene " : "Locked · clear Floor ") + (floor - 1);
            } else if (waitOf(player.getUniqueId(), floor) != null) {
                state = "§a" + (german ? "Für dich offen" : "Open for you") + "\n§7"
                        + (german ? "Geh hindurch" : "Walk through");
            } else if (entry != null && entry.clears() > 0) {
                state = "§6" + (german ? "Bezwungen · " : "Cleared · ") + Grade.clock(entry.bestSeconds())
                        + (entry.bestGrade() == null ? "" : " · " + entry.bestGrade().name());
            } else {
                state = "§a" + (german ? "Offen" : "Open") + "\n§7"
                        + (german ? "Der Hüter öffnet die Tür" : "The Keeper opens the door");
            }
            return state;
        });
    }

    /**
     * The gate's name over its arch ({@link GateTitle}): on the wall face {@code hub.gate-title.out} blocks out from
     * the door's mark, facing the hall, the number line over the name.
     */
    private void title(int floor, FloorSpec spec, Location door) {
        double yaw = Math.toRadians(door.getYaw());
        // the mark looks into the gate; the title looks back out at the hall
        double ox = Math.sin(yaw) * tune.d("hub.gate-title.out");
        double oz = -Math.cos(yaw) * tune.d("hub.gate-title.out");
        Location at = door.clone().add(ox, tune.d("hub.gate-title.lift"), oz);
        at.setYaw(door.getYaw() + 180f);
        at.setPitch(0f);
        float small = (float) tune.d("hub.gate-title.number-scale");
        float view = (float) tune.d("hub.gate-title.view-range");
        for (boolean german : new boolean[] {false, true}) {
            // each language its own size: as big as the room over the arch allows
            String name = GateTitle.name(floor, german ? manager.table.german(spec.name()) : spec.name());
            float big = GateTitle.scale(TextWidth.legacy(name), name.length(), tune.d("hub.gate-title.scale"),
                    tune.d("hub.gate-title.max-width"));
            plates.title(at, big, view, 600, player -> Say.german(player) == german ? name : null);
            Location over = at.clone().add(0, big * GateTitle.LINE + tune.d("hub.gate-title.gap"), 0);
            String number = GateTitle.number(floor, german);
            plates.title(over, small, view, 600, player -> Say.german(player) == german ? number : null);
        }
    }

    private void wall() {
        Location at = hub.at("records_wall");
        if (at == null) {
            return;
        }
        // Robb 2026-12-19: dark words on dark stone could not be read; now a marquee like Lucky Vince's behind them
        // and the records in their own light over it
        board.raise(at, (float) tune.d("hub.records.board-width"), (float) tune.d("hub.records.board-height"));
        int top = Math.max(1, tune.i("hub.records.top-parties"));
        plates.board(at, RecordsBoard.TEXT, (float) tune.d("hub.records.scale"), (float) tune.d("hub.records.view-range"),
                tune.i("hub.records.line-width"), player -> {
                    boolean german = Say.german(player);
                    StringBuilder out = new StringBuilder("§6§l" + (german ? "Die Schnellsten der Tiefe"
                            : "Fastest in the Deep") + "\n");
                    for (FloorSpec spec : manager.table.floors().values()) {
                        List<Records.Row> rows = manager.records.top(spec.floor(), top);
                        out.append("\n§e").append(german ? "Ebene " : "Floor ").append(spec.floor()).append(" §6· §f")
                                .append(manager.table.say(player, spec.name()));
                        if (rows.isEmpty()) {
                            out.append("\n§7§o").append(german ? "noch niemand" : "nobody yet");
                        }
                        int place = 1;
                        for (Records.Row row : rows) {
                            out.append("\n§6").append(place++).append(". §e").append(Grade.clock(row.seconds()))
                                    .append(row.grade() == null ? "" : " §f" + row.grade().name())
                                    .append(" §7").append(names(row.names()));
                        }
                        out.append('\n');
                    }
                    return out.toString().stripTrailing();
                });
    }

    /** A party's names on one line of the board: the first two and how many more. */
    static String names(List<String> names) {
        if (names.size() <= 2) {
            return String.join(", ", names);
        }
        return names.get(0) + ", " + names.get(1) + " +" + (names.size() - 2);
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

    /**
     * A player comes back up from a floor's own server: where a run ends in the Undercroft, and their party stands
     * again (parties live on one server).
     */
    public void back(Player player) {
        gather(player);
        if (links != null) {
            links.reform(player);
        }
        plates.refresh(player);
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
            boolean heard = manager.runs.heard(player.getUniqueId(), "keeper");
            HudStage.place(player, manager.table.say(player, hub.pool.name), heard
                    ? Say.t(player, "Speak to the Keeper to descend.", "Sprich mit dem Hüter, um hinabzusteigen.")
                    : Say.t(player, "Follow the arrows to the Keeper of the Deep.",
                            "Folge den Pfeilen zum Hüter der Tiefe."));
            sounds.to(player, "floor-arrive");
            // after the teleport has settled, so the arrows start from where the player stands
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && here(player.getWorld())) {
                    guideToKeeper(player);
                }
            }, 10L);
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
        DoorWait mine = waitOf(leader.getUniqueId(), 0);
        if (mine != null && mine.floor == floor) {
            // asked again: the door still stands open, the way to it is shown again
            Notes.lane(leader, "§f" + Say.t(leader, "The door of Floor " + floor + " stands open for you. Walk through.",
                    "Die Tür zu Ebene " + floor + " steht für dich offen. Geh hindurch."));
            guideToDoor(leader, mine);
            return true;
        }
        if (mine != null && !mine.through) {
            // another floor after all: the open door falls shut for the party first
            drop(mine, false);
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
        Set<UUID> ids = new HashSet<>();
        party.forEach(member -> ids.add(member.getUniqueId()));
        if (elsewhere(floor)) {
            FloorLinks.Answer answer = links.check(floor);
            if (answer == FloorLinks.Answer.DOWN) {
                return refuse(leader, "Floor " + floor + " is closed for a moment. Try again shortly.",
                        "Ebene " + floor + " ist gerade kurz zu. Versuch es gleich wieder.");
            }
            if (answer == FloorLinks.Answer.FULL) {
                return refuse(leader, "The Deep is full. Try again in a moment.", "Die Tiefe ist voll. Versuch es gleich wieder.");
            }
            List<UUID> order = new ArrayList<>();
            party.forEach(member -> order.add(member.getUniqueId()));
            Ticket ticket = links.open(floor, leader.getUniqueId(), order, null);
            open(new RemoteWay(ticket), floor, leader.getUniqueId(), ids);
            return true;
        }
        if (!asking.add(leader.getUniqueId())) {
            return refuse(leader, "The door is being opened.", "Die Tür wird schon geöffnet.");
        }
        RunManager.Refusal refusal = manager.request(leader.getUniqueId(), floor, null,
                run -> open(new LocalWay(run), floor, leader.getUniqueId(), ids));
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
        return waitOf(player.getUniqueId(), 0) != null;
    }

    /** The open door this player is waiting at ({@code floor} 0: at any floor), or null. */
    private DoorWait waitOf(UUID player, int floor) {
        for (DoorWait wait : waits) {
            if (wait.party.contains(player) && (floor == 0 || wait.floor == floor)) {
                return wait;
            }
        }
        return null;
    }

    private List<Player> inHub(Set<UUID> ids) {
        List<Player> out = new ArrayList<>();
        for (UUID id : ids) {
            Player member = Bukkit.getPlayer(id);
            if (member != null && member.getWorld() == hub.world) {
                out.add(member);
            }
        }
        return out;
    }

    private void open(DoorWay way, int floor, UUID leader, Set<UUID> party) {
        asking.remove(leader);
        DoorWait wait = new DoorWait();
        wait.way = way;
        wait.floor = floor;
        wait.party.addAll(party);
        wait.born = age;
        // an empty run would go down after ten seconds: it waits for the party as long as its door does
        way.hold(true);
        waits.add(wait);
        List<Player> here = inHub(wait.party);
        HubDoor door = doors.get(floor);
        if (door != null) {
            door.rise(wait, here);
        }
        for (Player member : here) {
            sounds.to(member, "hub-door");
            Notes.lane(member, "§f" + Say.t(member, "The door of Floor " + floor + " stands open for you. Walk through.",
                    "Die Tür zu Ebene " + floor + " steht für dich offen. Geh hindurch."));
            guideToDoor(member, wait);
            plates.refresh(member);
        }
    }

    /** Arrows and the compass's mark to the front of the party's open door, for as long as it may stand open. */
    private void guideToDoor(Player member, DoorWait wait) {
        Location at = doorFront(wait.floor);
        if (at != null) {
            wait.near.remove(member.getUniqueId());
            point(member, at, tune.i("hub.door-hold-seconds"));
        }
    }

    private Location doorFront(int floor) {
        HubDoor door = doors.get(floor);
        return door != null ? door.approach() : doorSpots.get(floor);
    }

    /**
     * The party's door falls shut: their own gate drops, the run is let go (one nobody went into goes down at once),
     * and whoever still stands in the Undercroft hears it ({@code tell}) and is shown the way no more.
     */
    private void drop(DoorWait wait, boolean tell) {
        waits.remove(wait);
        wait.way.hold(false);
        if (!wait.through) {
            wait.way.release();
        }
        List<Player> here = inHub(wait.party);
        HubDoor door = doors.get(wait.floor);
        if (door != null) {
            door.fall(wait, here);
        }
        wait.party.forEach(cards::hide);
        for (Player member : here) {
            unpoint(member);
            if (tell) {
                Notes.lane(member, "§7" + Say.t(member, "The door of Floor " + wait.floor
                                + " fell shut again. The Keeper opens it whenever you are ready.",
                        "Die Tür zu Ebene " + wait.floor + " ist wieder zugefallen. Der Hüter öffnet sie dir, "
                                + "sobald du bereit bist."));
            }
            plates.refresh(member);
        }
        wait.party.clear();
    }

    /** Staff: straight into a run of a floor, no door and no gate of progress. */
    public RunManager.Refusal staffStart(Player player, int floor, Long seed) {
        if (elsewhere(floor)) {
            // straight across with a ticket of its own, no door
            List<Player> going = new ArrayList<>();
            for (Player member : PartyBridge.onlineMembers(player)) {
                if (member.getWorld() == player.getWorld() && waitOf(member.getUniqueId(), 0) == null) {
                    going.add(member);
                }
            }
            if (!going.contains(player)) {
                going.add(player);
            }
            if (links.check(floor) == FloorLinks.Answer.DOWN) {
                return RunManager.Refusal.FAILED;
            }
            List<UUID> order = new ArrayList<>();
            going.forEach(member -> order.add(member.getUniqueId()));
            links.open(floor, player.getUniqueId(), order, seed);
            for (Player member : going) {
                links.send(member, floor);
            }
            return null;
        }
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
        for (Desk desk : new Desk[] {keeper, scribe, smith}) {
            if (desk != null) {
                desk.tick();
            }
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
        doors();
        if (age % 20 == 0 && !unbadged.isEmpty()) {
            new ArrayList<>(unbadged.values()).forEach(Runnable::run);
        }
        if (links != null && age % 40 == 0 && manager.records.refresh()) {
            // a floor's server wrote a new record
            plates.refreshAll(hub.world.getPlayers());
        }
    }

    /**
     * The open doors: a member who walks up to theirs goes down, one who turns away from it is shown the way again,
     * one who leaves the Undercroft drops out. The door falls shut when its run is gone, when nobody is left to wait
     * for, or when nobody of the party walked through for {@code hub.door-hold-seconds}.
     */
    private void doors() {
        double reach = tune.d("hub.door-reach");
        int hold = Math.max(1, tune.ticks("hub.door-hold-seconds") / 5);
        for (DoorWait wait : new ArrayList<>(waits)) {
            Location door = doorSpots.get(wait.floor);
            Location front = doorFront(wait.floor);
            HubDoor gate = doors.get(wait.floor);
            boolean gone = wait.way.closed() || (!wait.through && age - wait.born >= hold);
            for (UUID id : new ArrayList<>(wait.party)) {
                Player member = Bukkit.getPlayer(id);
                if (member == null || member.getWorld() != hub.world) {
                    // out of the Undercroft: the run is not theirs any more, nor its card (they take it on again here)
                    wait.party.remove(id);
                    cards.hide(id);
                    if (member != null && gate != null) {
                        gate.leave(wait, member);
                    }
                    continue;
                }
                if (gone) {
                    continue;
                }
                if (door != null && member.getLocation().distanceSquared(door) <= reach * reach) {
                    wait.party.remove(id);
                    wait.through = true;
                    wait.way.hold(false);
                    unpoint(member);
                    cards.hide(id);
                    if (gate != null) {
                        gate.leave(wait, member);
                    }
                    wait.way.enter(member);
                    continue;
                }
                showCard(member, wait, front, hold);
                // the arrows end where they lead (four blocks short); they come back once the player turns away
                if (front != null) {
                    double away = member.getLocation().distanceSquared(front);
                    if (away < 25.0) {
                        wait.near.add(id);
                    } else if (away > 100.0 && wait.near.contains(id)) {
                        guideToDoor(member, wait);
                    }
                }
            }
            if (gone || wait.party.isEmpty()) {
                drop(wait, gone);
            }
        }
    }

    /** The member's card at the top: the floor they took on, the way to its door, the door's time. */
    private void showCard(Player member, DoorWait wait, Location front, int hold) {
        FloorSpec spec = manager.table.floors().get(wait.floor);
        String name = spec == null ? "" : " §7· §f" + manager.table.say(member, spec.name());
        String text = "§e" + Say.t(member, "Floor ", "Ebene ") + wait.floor + name
                + DoorCard.way(member, front != null ? front : doorSpots.get(wait.floor));
        double left;
        if (wait.through) {
            text += " §8¦ §7" + Say.t(member, "your party is down", "deine Gruppe ist unten");
            left = 1.0;
        } else {
            int ticksLeft = Math.max(0, (hold - (age - wait.born)) * 5);
            text += " §8¦ §7" + Say.t(member, "door open ", "Tür offen ") + "§f" + (ticksLeft + 19) / 20 + "s";
            left = (double) Math.max(0, hold - (age - wait.born)) / hold;
        }
        cards.show(member, text, left);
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
        Player player = event.getPlayer();
        plates.forget(player);
        cards.hide(player.getUniqueId());
        asking.remove(player.getUniqueId());
        returned.remove(player.getUniqueId());
        pointed.remove(player.getUniqueId());
        for (Desk desk : new Desk[] {keeper, scribe, smith}) {
            if (desk != null) {
                desk.forget(player);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {
        if (bench != null && event.getRightClicked().getUniqueId().equals(bench.getUniqueId())
                && event.getHand() == org.bukkit.inventory.EquipmentSlot.HAND) {
            event.setCancelled(true);
            talk(event.getPlayer(), smith, this::openStation);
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
        try {
            de.aetherion.core.api.HudMap.remove(MAP_OWNER);
        } catch (LinkageError ignored) {
            // an older Core
        }
        AetherServices.removeLangListener(langListener);
        unbadge();
        for (Desk desk : new Desk[] {keeper, scribe, smith}) {
            if (desk != null) {
                desk.close();
            }
        }
        keeper = null;
        scribe = null;
        smith = null;
        plates.clear();
        board.remove();
        cards.clear();
        doors.values().forEach(HubDoor::remove);
        doors.clear();
        waits.clear();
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
