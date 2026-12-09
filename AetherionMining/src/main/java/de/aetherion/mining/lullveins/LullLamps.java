package de.aetherion.mining.lullveins;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every lamp down here is one of ours (Robb 2026-12-05: "alles soll custom props haben", network-wide: no vanilla
 * lantern in a build). Since shape 5 the generator sets a light block where a lantern used to hang (the Stollen's
 * lamps, the lanterns on chains under Heaven and from the dome, in the hanging cities, under the Kernring), and
 * this class hangs the miner's lamp of the world props into that cell while its chunk is loaded.
 *
 * <p>Where the lamps are is worked out once from {@link LullShape} (off the main thread, the shape is pure numbers);
 * the lamps themselves are not saved, so a chunk gets them anew every time it loads.
 *
 * <p>2026-12-09 (Robb's run: the FPS down here dropped hard since shape 5): there are 683 of them, each a model of
 * 15 boxes that the client draws as an entity every frame (twice with a shader's shadows) out to 96 blocks. Now a
 * lamp is drawn out to {@link #VIEW} (about 29 blocks; the light block keeps lighting the cave further out), and
 * only the chunks within {@link #NEAR} chunks of a player get theirs at all.
 */
final class LullLamps implements Listener {

    /** A lamp's view range (x 64 blocks at the client's default entity distance): about 29 blocks. */
    private static final float VIEW = 0.45f;
    /** Chunks within this many chunks of a player (either axis) get their lamps... */
    private static final int NEAR = 3;
    /** ...and keep them until every player is further away than this. */
    private static final int FAR = 4;

    private final Lullveins lv;
    /** Chunk key to its lamps' cells (x, y, z in a row), or null until the scan is done. */
    private volatile Map<Long, int[]> cells;
    private final Map<Long, List<Entity>> hung = new HashMap<>();
    private boolean stopped;

    LullLamps(Lullveins lv) {
        this.lv = lv;
    }

    private static long key(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL);
    }

    /** Scans the shape for its lamps, then hangs them in every chunk that is loaded by then. */
    void start() {
        Bukkit.getScheduler().runTaskAsynchronously(lv.plugin(), () -> {
            Map<Long, List<Integer>> found = new HashMap<>();
            int count = 0;
            int reach = LullShape.R_OUT + 1;
            for (int x = LullShape.CX - reach; x <= LullShape.CX + reach; x++) {
                for (int z = LullShape.CZ - reach; z <= LullShape.CZ + reach; z++) {
                    LullShape.Column c = LullShape.column(x, z);
                    if (c.outside) {
                        continue;
                    }
                    for (int y = c.yLow; y <= c.yHigh; y++) {
                        short code = LullShape.base(x, y, z, c);
                        if (code == LullShape.Code.LANTERN || code == LullShape.Code.MINE_LAMP) {
                            List<Integer> list = found.computeIfAbsent(key(x >> 4, z >> 4), k -> new ArrayList<>());
                            list.add(x);
                            list.add(y);
                            list.add(z);
                            count++;
                        }
                    }
                }
            }
            Map<Long, int[]> packed = new HashMap<>();
            for (Map.Entry<Long, List<Integer>> e : found.entrySet()) {
                packed.put(e.getKey(), e.getValue().stream().mapToInt(Integer::intValue).toArray());
            }
            int lamps = count;
            Bukkit.getScheduler().runTask(lv.plugin(), () -> {
                if (stopped) {
                    return;
                }
                cells = packed;
                World world = lv.world();
                if (world != null) {
                    for (Chunk chunk : world.getLoadedChunks()) {
                        if (near(world, chunk.getX(), chunk.getZ(), NEAR)) {
                            hang(chunk);
                        }
                    }
                }
                lv.plugin().getLogger().info("Lullveins: " + lamps + " lamps are our own props.");
            });
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(ChunkLoadEvent event) {
        if (cells == null || !lv.isLull(event.getWorld())) {
            return;
        }
        int x = event.getChunk().getX();
        int z = event.getChunk().getZ();
        if (!cells.containsKey(key(x, z))) {
            return;
        }
        // a tick later: the chunk takes entities then
        Bukkit.getScheduler().runTask(lv.plugin(), () -> {
            World world = lv.world();
            if (!stopped && world != null && world.isChunkLoaded(x, z) && near(world, x, z, NEAR)) {
                hang(world.getChunkAt(x, z));
            }
        });
    }

    /** Once a second: lamps for the chunks players came near, none for the ones everybody left. */
    void tick(long ticks) {
        if (ticks % 20 != 0 || cells == null || stopped) {
            return;
        }
        World world = lv.world();
        if (world == null) {
            return;
        }
        if (world.getPlayers().isEmpty()) {
            if (!hung.isEmpty()) {
                takeDownAll();
            }
            return;
        }
        for (java.util.Iterator<Map.Entry<Long, List<Entity>>> it = hung.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, List<Entity>> e = it.next();
            int cx = (int) (e.getKey() >> 32);
            int cz = (int) e.getKey().longValue();
            if (!near(world, cx, cz, FAR)) {
                e.getValue().forEach(Entity::remove);
                it.remove();
            }
        }
        for (Long key : cells.keySet()) {
            if (hung.containsKey(key)) {
                continue;
            }
            int cx = (int) (key >> 32);
            int cz = (int) key.longValue();
            if (world.isChunkLoaded(cx, cz) && near(world, cx, cz, NEAR)) {
                hang(world.getChunkAt(cx, cz));
            }
        }
    }

    /** True when a player in this world stands within {@code reach} chunks of the chunk (on either axis). */
    private static boolean near(World world, int cx, int cz, int reach) {
        for (org.bukkit.entity.Player player : world.getPlayers()) {
            Location at = player.getLocation();
            if (Math.abs((at.getBlockX() >> 4) - cx) <= reach && Math.abs((at.getBlockZ() >> 4) - cz) <= reach) {
                return true;
            }
        }
        return false;
    }

    private void takeDownAll() {
        for (List<Entity> lamps : hung.values()) {
            lamps.forEach(Entity::remove);
        }
        hung.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(ChunkUnloadEvent event) {
        if (!lv.isLull(event.getWorld())) {
            return;
        }
        List<Entity> lamps = hung.remove(key(event.getChunk().getX(), event.getChunk().getZ()));
        if (lamps != null) {
            lamps.forEach(Entity::remove);
        }
    }

    private void hang(Chunk chunk) {
        long key = key(chunk.getX(), chunk.getZ());
        int[] at = cells.get(key);
        if (at == null || hung.containsKey(key)) {
            return;
        }
        World world = chunk.getWorld();
        List<Entity> lamps = new ArrayList<>(at.length / 3);
        for (int i = 0; i + 2 < at.length; i += 3) {
            // the model fills its cell: the hook at the top, where the beam, the chain or the roof is
            Location spot = new Location(world, at[i] + 0.5, at[i + 1] + 0.5, at[i + 2] + 0.5);
            lamps.add(world.spawn(spot, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(Lullveins.PROP_TAG);
                d.setItemStack(LullLift.lampItem());
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setViewRange(VIEW);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1f), new Quaternionf()));
            }));
        }
        hung.put(key, lamps);
    }

    void shutdown() {
        stopped = true;
        takeDownAll();
    }
}
