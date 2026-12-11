package de.aetherion.items.skill.tree;

import de.aetherion.core.api.BlockGlow;
import de.aetherion.items.mining.HarvestRules;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillService;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ore Sight (Mining tree): with a pickaxe in hand, every 30/20/10 s the ores within 12 blocks glow for 4 s, for that
 * player alone and through rock, each in its mineral's colour. At most the 96 nearest ores glow at once.
 */
public final class OreSight implements Listener {

    public static final int RADIUS = 12;
    public static final long SHOW_MS = 4_000L;
    private static final int MAX_GLOWS = 96;
    private static final String KEY = "ore_sight";

    private final Plugin plugin;
    private final SkillService skills;
    private final Map<UUID, Long> nextPulse = new ConcurrentHashMap<>();
    private final Map<UUID, Long> shownUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Map<Block, Color>> shown = new ConcurrentHashMap<>();
    private BukkitTask task;

    public OreSight(Plugin plugin, SkillService skills) {
        this.plugin = plugin;
        this.skills = skills;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 40L, 10L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        BlockGlow.clearAll(KEY);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            Long until = shownUntil.get(id);
            if (until != null && now >= until) {
                shownUntil.remove(id);
                shown.remove(id);
                BlockGlow.clear(player, KEY);
            } else if (until != null) {
                // a mined ore stops glowing right away
                Map<Block, Color> glowing = shown.get(id);
                if (glowing != null && glowing.keySet().removeIf(block -> colour(block.getType()) == null)) {
                    BlockGlow.show(plugin, player, KEY, glowing);
                }
            }
            double every = skills.treeValue(player, TreeNode.MINING_ORE_SIGHT);
            if (every <= 0.0d || !TreeHooks.holdsTool(player, AetherSkill.Category.MINING)) {
                continue;
            }
            Long next = nextPulse.get(id);
            if (next != null && now < next) {
                continue;
            }
            nextPulse.put(id, now + Math.round(every * 1000.0d));
            Map<Block, Color> ores = scan(player);
            if (ores.isEmpty()) {
                continue;
            }
            BlockGlow.show(plugin, player, KEY, ores);
            shown.put(id, ores);
            shownUntil.put(id, now + SHOW_MS);
        }
    }

    /** The nearest ores around the player's eyes, each with its glow colour. */
    private static Map<Block, Color> scan(Player player) {
        World world = player.getWorld();
        int cx = player.getEyeLocation().getBlockX();
        int cy = player.getEyeLocation().getBlockY();
        int cz = player.getEyeLocation().getBlockZ();
        int minY = Math.max(world.getMinHeight(), cy - RADIUS);
        int maxY = Math.min(world.getMaxHeight() - 1, cy + RADIUS);
        int r2 = RADIUS * RADIUS;
        List<Block> found = new ArrayList<>();
        for (int x = cx - RADIUS; x <= cx + RADIUS; x++) {
            for (int z = cz - RADIUS; z <= cz + RADIUS; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    int dx = x - cx;
                    int dy = y - cy;
                    int dz = z - cz;
                    if (dx * dx + dy * dy + dz * dz > r2) {
                        continue;
                    }
                    Block block = world.getBlockAt(x, y, z);
                    if (colour(block.getType()) != null) {
                        found.add(block);
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(block -> {
            double dx = block.getX() - cx;
            double dy = block.getY() - cy;
            double dz = block.getZ() - cz;
            return dx * dx + dy * dy + dz * dz;
        }));
        Map<Block, Color> ores = new LinkedHashMap<>();
        for (Block block : found) {
            if (ores.size() >= MAX_GLOWS) {
                break;
            }
            ores.put(block, colour(block.getType()));
        }
        return ores;
    }

    /** The glow colour of an ore (or of the isle's ore blocks); {@code null} for anything that is not an ore. */
    static Color colour(Material type) {
        if (type == null || !(HarvestRules.ore(type) || HarvestRules.fullMineralBlock(type))) {
            return null;
        }
        String name = type.name();
        if (name.contains("COAL")) {
            return Color.fromRGB(90, 90, 100);
        }
        if (name.contains("COPPER")) {
            return Color.fromRGB(230, 130, 80);
        }
        if (name.contains("IRON")) {
            return Color.fromRGB(230, 200, 180);
        }
        if (name.contains("GOLD")) {
            return Color.fromRGB(255, 210, 40);
        }
        if (name.contains("REDSTONE")) {
            return Color.fromRGB(255, 40, 30);
        }
        if (name.contains("LAPIS")) {
            return Color.fromRGB(40, 90, 255);
        }
        if (name.contains("DIAMOND")) {
            return Color.fromRGB(80, 230, 255);
        }
        if (name.contains("EMERALD")) {
            return Color.fromRGB(40, 255, 110);
        }
        if (name.contains("QUARTZ")) {
            return Color.fromRGB(245, 240, 255);
        }
        if (name.contains("AMETHYST")) {
            return Color.fromRGB(190, 110, 255);
        }
        if (name.contains("DEBRIS") || name.contains("NETHERITE")) {
            return Color.fromRGB(170, 60, 40);
        }
        return Color.fromRGB(240, 230, 200);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        nextPulse.remove(id);
        shownUntil.remove(id);
        shown.remove(id);
        BlockGlow.clear(event.getPlayer(), KEY);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent event) {
        shownUntil.remove(event.getPlayer().getUniqueId());
        shown.remove(event.getPlayer().getUniqueId());
        BlockGlow.clear(event.getPlayer(), KEY);
    }
}
