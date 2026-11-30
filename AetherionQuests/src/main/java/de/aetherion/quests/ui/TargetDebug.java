package de.aetherion.quests.ui;

import de.aetherion.quests.AetherionQuests;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Staging aid (config {@code debug.targets: true}, off by default): one log line whenever a player's arrow target
 * (quest, soft hint or the first horse's thread) changes, so a bot run can check where the arrows point without
 * reading the HUD.
 */
public final class TargetDebug {

    private static final Map<String, String> LAST = new ConcurrentHashMap<>();

    private TargetDebug() {
    }

    public static void note(Player player, String kind, String what, Location at) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (player == null || plugin == null || !plugin.getConfig().getBoolean("debug.targets", false)) {
            return;
        }
        String where = at == null || at.getWorld() == null ? "none"
                : String.format(java.util.Locale.US, "%.1f %.1f %.1f", at.getX(), at.getY(), at.getZ());
        String line = what + " @ " + where;
        UUID id = player.getUniqueId();
        String key = id + ":" + kind;
        if (!line.equals(LAST.put(key, line))) {
            plugin.getLogger().info("[Target] " + player.getName() + " " + kind + " -> " + line);
        }
    }
}
