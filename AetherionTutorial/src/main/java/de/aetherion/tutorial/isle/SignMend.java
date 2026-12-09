package de.aetherion.tutorial.isle;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.Plugin;

import java.util.HashSet;
import java.util.Set;

/**
 * Writes every sign on the island back once (2026-12-02): signs from the builders' library came into the world with
 * lines the 1.21.1 server cannot read, and it said "Failed to parse" for each of them whenever their chunk loaded
 * (about sixteen lines in mmo-t's log on every join). The server already shows such a line blank; written back, the
 * sign is saved in the current format and its chunk loads quietly from then on. Nothing a player sees changes.
 */
final class SignMend implements Listener {

    private final Plugin plugin;
    private final World world;
    private final Set<Long> done = new HashSet<>();
    private int mended;

    SignMend(Plugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
        for (Chunk chunk : world.getLoadedChunks()) {
            mend(chunk);
        }
    }

    @EventHandler
    public void onLoad(ChunkLoadEvent event) {
        if (event.getWorld() == world && !event.isNewChunk()) {
            mend(event.getChunk());
        }
    }

    private void mend(Chunk chunk) {
        if (!done.add(chunk.getChunkKey())) {
            return;
        }
        int here = 0;
        for (BlockState state : chunk.getTileEntities(block -> true, false)) {
            if (state instanceof Sign sign) {
                sign.update(true, false);
                here++;
            }
        }
        if (here > 0) {
            mended += here;
            plugin.getLogger().fine("Signs written back in chunk " + chunk.getX() + "," + chunk.getZ() + ": " + here
                    + " (" + mended + " on the island so far)");
        }
    }
}
