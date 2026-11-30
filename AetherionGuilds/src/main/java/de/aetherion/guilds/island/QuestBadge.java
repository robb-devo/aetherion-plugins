package de.aetherion.guilds.island;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

import java.util.function.Supplier;

/**
 * Soft hook to Quests' NPC badges ({@code de.aetherion.quests.api.NpcBadges}): the badge every quest NPC wears right
 * over the head (capsule, icon, name), and the talk field grows out of it. Without Quests (or with an older one)
 * every call says no and the NPC keeps its own name.
 */
final class QuestBadge {

    private QuestBadge() {
    }

    /** True when Quests draws the badge: hide the NPC's own name then. */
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
