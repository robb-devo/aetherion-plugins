package de.aetherion.dungeons.instance;

import de.aetherion.core.api.BlockGlow;
import de.aetherion.dungeons.bridge.SkillTreeBridge;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;

/**
 * Chest Sight, the Dungeon tree's emblem: on a floor, the loot chests a player has not opened yet glow for that
 * player alone, through walls, within the node's reach (12/24/48 blocks). A chest stops glowing once they took
 * their share. Checked once a second; nothing is saved.
 */
public final class ChestSight implements Listener {

    private static final String KEY = "chest_sight";
    private static final Color AMBER = Color.fromRGB(255, 190, 80);

    private final Plugin plugin;
    private final InstanceManager instances;
    private BukkitTask task;

    public ChestSight(Plugin plugin, InstanceManager instances) {
        this.plugin = plugin;
        this.instances = instances;
    }

    public void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 40L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        BlockGlow.clearAll(KEY);
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            DungeonSession session = instances.sessionOf(player.getWorld());
            double reach = session == null ? 0.0d : SkillTreeBridge.chestSight(player);
            if (reach <= 0.0d) {
                if (BlockGlow.count(player, KEY) > 0) {
                    BlockGlow.clear(player, KEY);
                }
                continue;
            }
            BlockGlow.show(plugin, player, KEY, unopened(player, session, reach), AMBER);
        }
    }

    private static List<Block> unopened(Player player, DungeonSession session, double reach) {
        List<Block> chests = new ArrayList<>();
        Location at = player.getLocation();
        double reachSq = reach * reach;
        for (Entity spinner : player.getWorld().getNearbyEntities(at, reach, reach, reach,
                entity -> entity.getScoreboardTags().contains(DungeonLootFx.SPIN_TAG))) {
            Block chest = DungeonLootFx.chestUnder(spinner);
            if (chest == null || chest.getLocation().add(0.5, 0.5, 0.5).distanceSquared(at) > reachSq) {
                continue;
            }
            Integer id = DungeonLootFx.chestId(chest);
            if (id != null && !session.hasClaimedChest(id, player.getUniqueId())) {
                chests.add(chest);
            }
        }
        return chests;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        BlockGlow.clear(event.getPlayer(), KEY);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent event) {
        BlockGlow.clear(event.getPlayer(), KEY);
    }
}
