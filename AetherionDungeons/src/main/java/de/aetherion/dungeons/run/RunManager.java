package de.aetherion.dungeons.run;

import de.aetherion.core.api.HudMap;
import de.aetherion.core.npc.FancyBody;
import de.aetherion.dungeons.config.Sounds;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.data.DeepRuns;
import de.aetherion.dungeons.data.Records;
import de.aetherion.dungeons.metrics.DungeonRunMetrics;
import de.aetherion.dungeons.run.world.BuildJob;
import de.aetherion.dungeons.run.world.BuiltRun;
import de.aetherion.dungeons.run.world.RunForge;
import de.aetherion.dungeons.run.world.RunWorlds;
import de.aetherion.dungeons.run.hud.RunHud;
import de.aetherion.dungeons.run.loot.LootTables;
import de.aetherion.dungeons.run.mob.FloorTable;
import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.PoolReader;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/**
 * Every run on this server: the floors that have a pool, the worlds built for them, who is in which run. Starts a
 * run for a party, takes players in and out and closes a run when it is over.
 */
public final class RunManager {

    public static final String WARDEN_PREFIX = "ae_dgn_warden_";

    /** Why a run could not be started. */
    public enum Refusal { NO_POOL, FULL, FAILED }

    public final JavaPlugin plugin;
    public final Tune tune;
    public final Sounds sounds;
    public final FloorTable table;
    public final LootTables loot;
    public final Grade.Rules gradeRules;
    public final DeepRuns runs;
    public final Records records;
    public final RunHud hud = new RunHud();
    private final Map<Integer, FloorPool> pools = new TreeMap<>();
    private final Map<String, Run> byWorld = new HashMap<>();
    private final Map<UUID, Run> byPlayer = new HashMap<>();
    private final RunForge forge;
    private final DungeonRunMetrics metrics;
    private Consumer<Player> toHub = player -> player.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
    private Runnable onRecords = () -> { };
    private BukkitTask task;
    private int ordered;
    private IntPredicate elsewhere = floor -> false;

    public RunManager(JavaPlugin plugin, Tune tune, Sounds sounds, DeepRuns runs, Records records,
                      DungeonRunMetrics metrics) {
        this(plugin, tune, sounds, runs, records, metrics, floor -> true);
    }

    /**
     * @param here the floors this server runs itself: only their rooms are read and only their worlds built (a floor
     *             on a server of its own is left out on the Undercroft's server, a floor server runs its one floor)
     */
    public RunManager(JavaPlugin plugin, Tune tune, Sounds sounds, DeepRuns runs, Records records,
                      DungeonRunMetrics metrics, IntPredicate here) {
        this.plugin = plugin;
        this.tune = tune;
        this.sounds = sounds;
        this.runs = runs;
        this.records = records;
        this.metrics = metrics;
        this.table = new FloorTable(tune.floors());
        this.loot = new LootTables(tune.loot());
        this.gradeRules = Grade.Rules.of(tune.section("grade"));
        for (String problem : table.problems()) {
            plugin.getLogger().warning("floors.yml: " + problem);
        }
        for (int floor : table.floors().keySet()) {
            if (!here.test(floor)) {
                plugin.getLogger().info("Floor " + floor + " runs on its own server, not here.");
                continue;
            }
            PoolReader.Source source = PoolReader.classpath(plugin.getClass().getClassLoader(),
                    "structures/floor" + floor);
            if (!PoolReader.exists(source)) {
                plugin.getLogger().info("Floor " + floor + " has no pool yet (structures/floor" + floor
                        + "/pool.yml): it cannot be entered.");
                continue;
            }
            try {
                FloorPool pool = PoolReader.read(source, true);
                List<String> problems = pool.problems();
                if (!problems.isEmpty()) {
                    plugin.getLogger().warning("Floor " + floor + " is not loaded: " + String.join("; ", problems));
                    continue;
                }
                pools.put(floor, pool);
                plugin.getLogger().info("Floor " + floor + ": " + pool.rooms.size() + " rooms, " + pool.props()
                        + " props.");
            } catch (java.io.IOException | RuntimeException e) {
                plugin.getLogger().warning("Floor " + floor + " is not loaded: " + e.getMessage());
            }
        }
        this.forge = new RunForge(plugin, tune, pools, byPlayer::size);
    }

    public void start() {
        try {
            FancyBody.onClick(plugin, WARDEN_PREFIX, (player, name, left) -> {
                for (Run run : byWorld.values()) {
                    if (run.wardenBody().equalsIgnoreCase(name)) {
                        run.askReady(player);
                        return;
                    }
                }
            });
        } catch (RuntimeException | LinkageError ignored) {
            // no bodies on this backend: the Gate Warden is a click box then
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        try {
            // the run's rooms in the compass (Items draws the plan; a run is laid out anew every time)
            HudMap.source(plugin.getName(), player -> {
                Run run = of(player);
                return run == null || player.getWorld() != run.built.world ? null : run.mapPlan(player);
            });
        } catch (LinkageError ignored) {
            // an older Core: the compass stays bare in the Deep
        }
    }

    public void toHub(Consumer<Player> way) {
        this.toHub = way;
    }

    public void onRecords(Runnable listener) {
        this.onRecords = listener;
    }

    /** The floor can be entered: its rooms are read here, or it runs on a server of its own. */
    public boolean hasPool(int floor) {
        return pools.containsKey(floor) || elsewhere.test(floor);
    }

    /** The floors that run on servers of their own (the Undercroft's server opens their doors all the same). */
    public void elsewhere(IntPredicate floors) {
        this.elsewhere = floors == null ? floor -> false : floors;
    }

    public FloorPool pool(int floor) {
        return pools.get(floor);
    }

    public Run of(Player player) {
        return player == null ? null : byPlayer.get(player.getUniqueId());
    }

    public Run of(World world) {
        return world == null ? null : byWorld.get(world.getName());
    }

    public List<Run> all() {
        return new ArrayList<>(byWorld.values());
    }

    public int readyWorlds(int floor) {
        return forge.ready(floor);
    }

    /**
     * Opens a run of a floor for a leader. {@code ready} is called with the run once its world stands (at once
     * when one was built ahead). Returns null when the run is on its way, else why not.
     */
    public Refusal request(UUID leader, int floor, Long seed, Consumer<Run> ready) {
        if (!pools.containsKey(floor) || table.floor(floor) == null) {
            return Refusal.NO_POOL;
        }
        if (byWorld.size() + ordered >= tune.i("run.max-runs")) {
            return Refusal.FULL;
        }
        BuiltRun ahead = seed == null ? forge.take(floor) : null;
        if (ahead != null) {
            ready.accept(open(ahead, leader));
            return null;
        }
        long planSeed = seed != null ? seed : ThreadLocalRandom.current().nextLong(1L, 1L << 40);
        boolean taken = forge.order(floor, planSeed, built -> {
            ordered--;
            ready.accept(open(built, leader));
        });
        if (!taken) {
            return Refusal.FAILED;
        }
        ordered++;
        return null;
    }

    private Run open(BuiltRun built, UUID leader) {
        Run run = new Run(this, built, leader);
        byWorld.put(built.world.getName(), run);
        if (metrics != null) {
            metrics.begin(built.world.getName(), built.pool.floor, built.buildMillis, built.buildKind, 0);
        }
        return run;
    }

    public void enter(Run run, Player player) {
        if (run == null || run.closed() || player == null || !player.isOnline()) {
            return;
        }
        Run before = byPlayer.get(player.getUniqueId());
        if (before == run) {
            return;
        }
        if (before != null) {
            leave(player, false);
        }
        byPlayer.put(player.getUniqueId(), run);
        run.add(player);
    }

    /** A run nobody went into (the Undercroft's door fell shut before anyone walked through): taken down at once. */
    public void release(Run run) {
        if (run != null && !run.closed() && !byPlayer.containsValue(run)) {
            close(run, "unused");
        }
    }

    /** Takes a player out of their run; {@code back} brings them to the hub. */
    public void leave(Player player, boolean back) {
        Run run = byPlayer.remove(player.getUniqueId());
        if (run == null) {
            return;
        }
        run.remove(player);
        if (back && player.isOnline()) {
            player.setFallDistance(0f);
            toHub.accept(player);
        }
        if (!run.closed() && !byPlayer.containsValue(run)) {
            close(run, run.state().name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    void runBegan(Run run) {
        plugin.getLogger().info("[DungeonRun] F" + run.floor() + " " + run.built.world.getName() + " begun, party "
                + run.partySize() + ", seed " + run.built.plan.seed + ".");
    }

    void runWon(Run run, boolean beaten) {
        if (beaten) {
            onRecords.run();
        }
    }

    void close(Run run, String result) {
        if (run.closed()) {
            return;
        }
        long started = System.nanoTime();
        World world = run.built.world;
        for (Player player : run.members()) {
            byPlayer.remove(player.getUniqueId());
            run.remove(player);
            player.setFallDistance(0f);
            toHub.accept(player);
        }
        byPlayer.values().removeIf(other -> other == run);
        run.shut();
        byWorld.remove(world.getName());
        Runnable wipe = () -> {
            for (Player left : new ArrayList<>(world.getPlayers())) {
                toHub.accept(left);
            }
            RunWorlds.delete(plugin, world);
        };
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskLater(plugin, wipe, 2L);
        } else {
            wipe.run();
        }
        if (metrics != null) {
            metrics.end(world.getName(), result, (System.nanoTime() - started) / 1_000_000.0);
        }
    }

    private void tick() {
        forge.tick();
        for (Run run : all()) {
            try {
                run.tick();
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "A run broke off: " + run.built.world.getName(), e);
                close(run, "error");
            }
        }
    }

    /**
     * Before the characters are packed at shutdown: nobody is saved as a shade, under an oath or in the run's game
     * mode. The runs themselves stay open until {@link #shutdown}.
     */
    public void restoreAll() {
        for (Run run : byWorld.values()) {
            for (Player player : run.members()) {
                run.restore(player);
            }
        }
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Run run : all()) {
            close(run, "shutdown");
        }
        forge.close();
        hud.clear();
        try {
            HudMap.remove(plugin.getName());
        } catch (LinkageError ignored) {
            // an older Core
        }
        BuildJob.forgetPalettes();
        try {
            FancyBody.removeAll(WARDEN_PREFIX);
        } catch (RuntimeException | LinkageError ignored) {
            // no bodies on this backend
        }
    }
}
