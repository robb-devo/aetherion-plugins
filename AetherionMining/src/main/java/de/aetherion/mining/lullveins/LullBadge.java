package de.aetherion.mining.lullveins;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

import java.util.function.Supplier;

/**
 * Soft hook to Quests' NPC badges ({@code de.aetherion.quests.api.NpcBadges}), the capsule every NPC wears over the
 * head. Without Quests every call says no. Same hook as the Mining Isle's, kept here so the packages stay apart.
 */
final class LullBadge {

    private LullBadge() {
    }

    static boolean claim(String id, String name, String color, Material hand, Supplier<Location> feet) {
        try {
            Object drawn = api().getMethod("claim", String.class, String.class, String.class, Material.class,
                    Supplier.class).invoke(null, id, name, color, hand, feet);
            return Boolean.TRUE.equals(drawn);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    static void release(String id) {
        try {
            api().getMethod("release", String.class).invoke(null, id);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // no badge to take down
        }
    }

    private static Class<?> api() throws ClassNotFoundException {
        Plugin quests = Bukkit.getPluginManager().getPlugin("AetherionQuests");
        if (quests == null || !quests.isEnabled()) {
            throw new ClassNotFoundException("AetherionQuests is not running");
        }
        return Class.forName("de.aetherion.quests.api.NpcBadges", true, quests.getClass().getClassLoader());
    }
}
