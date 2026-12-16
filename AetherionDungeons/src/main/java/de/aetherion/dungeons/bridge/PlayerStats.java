package de.aetherion.dungeons.bridge;

import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/**
 * A player's Defense and max health as the bosses read them. Defense lives in AetherionItems, which this plugin
 * does not compile against and Core has no door for: read by reflection the way BossEngine's BossHits does, 0
 * while Items is off.
 */
public final class PlayerStats {

    private static Object stats;
    private static Method getStat;
    private static Object defenseKey;
    private static Object itemsPlugin;
    private static boolean failed;

    private PlayerStats() {
    }

    public static double maxHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        return attribute == null ? Math.max(20.0, player.getHealth()) : Math.max(1.0, attribute.getValue());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static double defense(Player player) {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("AetherionItems");
        if (plugin == null || !plugin.isEnabled() || failed) {
            return 0.0;
        }
        try {
            if (stats == null || itemsPlugin != plugin) {
                Object items = Class.forName("de.aetherion.items.AetherionItems").getMethod("getInstance").invoke(null);
                Object manager = items.getClass().getMethod("getItemManager").invoke(items);
                Class<?> statsClass = Class.forName("de.aetherion.items.manager.ActiveEquipmentStats");
                Class<?> managerClass = Class.forName("de.aetherion.items.manager.ItemManager");
                Class<?> capability = Class.forName("de.aetherion.items.model.ItemCapability");
                stats = statsClass.getConstructor(managerClass).newInstance(manager);
                getStat = statsClass.getMethod("getStat", Player.class, capability);
                defenseKey = Enum.valueOf((Class) capability, "DEFENSE");
                itemsPlugin = plugin;
            }
            Object value = getStat.invoke(stats, player, defenseKey);
            return value instanceof Number number ? Math.max(0.0, number.doubleValue()) : 0.0;
        } catch (Throwable error) {
            failed = true;
            Bukkit.getLogger().warning("[AetherionDungeons] Defense cannot be read from AetherionItems ("
                    + error.getClass().getSimpleName() + "): monsters hit as if nobody wore armour.");
            return 0.0;
        }
    }

    /** Forgets the cached door (plugin reload). */
    public static void reset() {
        stats = null;
        getStat = null;
        defenseKey = null;
        itemsPlugin = null;
        failed = false;
    }
}
