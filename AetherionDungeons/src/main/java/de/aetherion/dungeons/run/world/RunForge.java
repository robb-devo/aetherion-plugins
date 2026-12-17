package de.aetherion.dungeons.run.world;

import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.run.plan.RunPlan;
import de.aetherion.dungeons.run.plan.RunPlanner;
import de.aetherion.dungeons.run.pool.FloorPool;

import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * Builds run worlds, one job at a time within the tick's budget, and keeps worlds built ahead for each floor so
 * a party usually walks straight in. A world is played once: a finished run's world is deleted, never handed out
 * again.
 */
public final class RunForge {

    private record Order(BuildJob job, BuiltRun built, Consumer<BuiltRun> done, boolean ahead) {
    }

    private final Plugin plugin;
    private final Tune tune;
    private final Map<Integer, FloorPool> pools;
    private final Map<Integer, Deque<BuiltRun>> ready = new HashMap<>();
    private final Deque<Order> orders = new ArrayDeque<>();
    private final IntSupplier playersInRuns;

    public RunForge(Plugin plugin, Tune tune, Map<Integer, FloorPool> pools, IntSupplier playersInRuns) {
        this.plugin = plugin;
        this.tune = tune;
        this.pools = pools;
        this.playersInRuns = playersInRuns;
    }

    /** A world built ahead for this floor, or null. */
    public BuiltRun take(int floor) {
        Deque<BuiltRun> queue = ready.get(floor);
        BuiltRun built = queue == null ? null : queue.poll();
        if (built != null) {
            built.buildKind = "ahead";
        }
        return built;
    }

    public int ready(int floor) {
        Deque<BuiltRun> queue = ready.get(floor);
        return queue == null ? 0 : queue.size();
    }

    /** Builds a world for a party now (before anything that is built ahead). Returns false when it cannot. */
    public boolean order(int floor, long seed, Consumer<BuiltRun> done) {
        Order order = prepare(floor, seed, done, false);
        if (order == null) {
            return false;
        }
        orders.addFirst(order);
        return true;
    }

    private Order prepare(int floor, long seed, Consumer<BuiltRun> done, boolean ahead) {
        FloorPool pool = pools.get(floor);
        if (pool == null) {
            return null;
        }
        RunPlan plan = new RunPlanner(pool).plan(seed);
        if (plan == null) {
            plugin.getLogger().warning("Floor " + floor + ": no plan for seed " + seed + ".");
            return null;
        }
        World world = RunWorlds.create(plugin, floor);
        if (world == null) {
            return null;
        }
        BuiltRun built = new BuiltRun(world, pool, plan, tune.i("run.floor-y"));
        return new Order(RunBuilder.job(plugin, built, tune.i("run.build.props-per-tick")), built, done, ahead);
    }

    /** Every tick. */
    public void tick() {
        if (orders.isEmpty()) {
            ahead();
        }
        Order order = orders.peek();
        if (order == null) {
            return;
        }
        long budget = Math.max(1L, tune.i("run.build.millis-per-tick")) * 1_000_000L;
        if (order.job().tick(budget)) {
            orders.poll();
            order.built().buildMillis = order.job().workedMillis();
            if (order.ahead()) {
                ready.computeIfAbsent(order.built().pool.floor, key -> new ArrayDeque<>()).add(order.built());
            } else {
                order.done().accept(order.built());
            }
        }
    }

    private void ahead() {
        if (playersInRuns.getAsInt() >= tune.i("run.build.idle-below-players")) {
            return;
        }
        for (int floor : pools.keySet()) {
            if (ready(floor) < tune.main().getInt("run.prebuilt." + floor)) {
                Order order = prepare(floor, ThreadLocalRandom.current().nextLong(1L, Long.MAX_VALUE / 2000000L),
                        built -> { }, true);
                if (order != null) {
                    orders.add(order);
                }
                return;
            }
        }
    }

    /** Deletes everything built ahead or half built (shutdown, reload). */
    public void close() {
        List<BuiltRun> all = new ArrayList<>();
        ready.values().forEach(all::addAll);
        orders.forEach(order -> all.add(order.built()));
        ready.clear();
        orders.clear();
        for (BuiltRun built : all) {
            RunWorlds.delete(plugin, built.world);
        }
    }
}
