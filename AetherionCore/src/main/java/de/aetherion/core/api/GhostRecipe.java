package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;

/**
 * The see-through recipe in a crafting grid (2026-12-04, Robb: "evt ne art seethrough hintergrund bauplan adden ?
 * für das erforderte item ... öffnet crafting table, und man sieht, wie man es platzieren muss"): the vanilla client
 * draws a ghost recipe when the server names one for the open container, the same picture the vanilla recipe book
 * shows. It goes away by itself once the player puts something into the grid. Needs ProtocolLib; without it nothing
 * happens.
 */
public final class GhostRecipe {

    private GhostRecipe() {
    }

    /** Shows {@code recipe} as a ghost in the crafting grid {@code player} has open. True when it was sent. */
    public static boolean show(Player player, NamespacedKey recipe) {
        if (player == null || recipe == null || Bukkit.getRecipe(recipe) == null
                || !Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
            return false;
        }
        try {
            return Packet.send(player, recipe);
        } catch (LinkageError | ReflectiveOperationException | RuntimeException ex) {
            return false;
        }
    }

    /** Kept apart so the class without ProtocolLib never loads its types. */
    private static final class Packet {

        static boolean send(Player player, NamespacedKey recipe) throws ReflectiveOperationException {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object menu = field(handle.getClass(), "containerMenu").get(handle);
            int window = field(menu.getClass(), "containerId").getInt(menu);
            if (window <= 0) {
                return false;
            }
            com.comphenix.protocol.events.PacketContainer packet = new com.comphenix.protocol.events.PacketContainer(
                    com.comphenix.protocol.PacketType.Play.Server.AUTO_RECIPE);
            packet.getIntegers().write(0, window);
            packet.getMinecraftKeys().write(0, new com.comphenix.protocol.wrappers.MinecraftKey(recipe.getNamespace(), recipe.getKey()));
            com.comphenix.protocol.ProtocolLibrary.getProtocolManager().sendServerPacket(player, packet);
            return true;
        }

        private static java.lang.reflect.Field field(Class<?> type, String name) throws NoSuchFieldException {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                try {
                    java.lang.reflect.Field f = c.getDeclaredField(name);
                    f.setAccessible(true);
                    return f;
                } catch (NoSuchFieldException ignored) {
                    // up the hierarchy
                }
            }
            throw new NoSuchFieldException(name);
        }
    }
}
