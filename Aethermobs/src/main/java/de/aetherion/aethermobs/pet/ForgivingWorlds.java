package de.aetherion.aethermobs.pet;

import de.aetherion.core.api.ActionBarLane;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Worlds where a Catch Sphere that catches nothing comes back (2026-11-29, Robb: "what if you have one and miss?"):
 * the tutorial isle asks for it through {@code PetAccess.returnMisses}. A throw that hits nothing, or a pet that
 * breaks free, hands the thrower the same kind of sphere again a moment later. Spheres that never run out are never
 * spent, so they are never returned either.
 */
public final class ForgivingWorlds {

    private static final Set<String> WORLDS = ConcurrentHashMap.newKeySet();
    /** returns waiting per player, so a burst of throws cannot hand back more than was thrown */
    private static final Map<java.util.UUID, Integer> PENDING = new ConcurrentHashMap<>();

    private ForgivingWorlds() {
    }

    public static void add(String worldName) {
        if (worldName != null && !worldName.isBlank()) {
            WORLDS.add(worldName);
        }
    }

    public static boolean forgives(World world) {
        return world != null && WORLDS.contains(world.getName());
    }

    /** The sphere {@code sphereId} goes back into the thrower's bag in {@code delayTicks}. */
    public static void giveBack(Plugin plugin, BetaSphereManager spheres, Player player, String sphereId, long delayTicks) {
        if (plugin == null || spheres == null || player == null || sphereId == null || !forgives(player.getWorld())) {
            return;
        }
        PENDING.merge(player.getUniqueId(), 1, Integer::sum);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Integer left = PENDING.computeIfPresent(player.getUniqueId(), (k, v) -> v > 1 ? v - 1 : null);
            if (!player.isOnline() || !forgives(player.getWorld())) {
                return;
            }
            ItemStack sphere = spheres.createCatchSphere(sphereId);
            if (sphere == null || sphere.getType().isAir()) {
                return;
            }
            sphere.setAmount(1);
            player.getInventory().addItem(sphere).values()
                    .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.55f, 1.35f);
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.core.exile.Say.t(player, "The sphere rolls back to you.", "Die Sphere rollt zu dir zurück."),
                    net.kyori.adventure.text.format.NamedTextColor.GRAY));
            if (left == null) {
                PENDING.remove(player.getUniqueId());
            }
        }, delayTicks);
    }
}
