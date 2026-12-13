package de.aetherion.mining;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Mining NPCs whose place in the world is gone. Their FancyNpcs bodies were never saved; what a world still keeps of
 * them (a name label) is removed when it loads, and on every start whatever is loaded already, so no server keeps one
 * by accident.
 * <ul>
 *   <li>{@code veins_foreman}, the Foreman who shipped miners to the mine server: retired with the places he sent
 *       them to (Robb, 2026-12 cleanup, audit row R3). His label carries the scoreboard tag {@code veins_foreman}
 *       and the key {@code veins_npc}.</li>
 * </ul>
 */
final class RetiredNpcs implements Listener {

    private static final String FOREMAN_TAG = "veins_foreman";

    private final AetherionMining plugin;
    private final NamespacedKey foremanKey;

    RetiredNpcs(AetherionMining plugin) {
        this.plugin = plugin;
        this.foremanKey = new NamespacedKey(plugin, "veins_npc");
    }

    /** Whatever the worlds have loaded already. */
    void sweep() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : List.copyOf(world.getEntities())) {
                removeIfRetired(entity);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        List<Entity> found = new ArrayList<>();
        for (Entity entity : event.getEntities()) {
            if (retired(entity)) {
                found.add(entity);
            }
        }
        if (!found.isEmpty()) {
            Bukkit.getScheduler().runTask(plugin, () -> found.forEach(this::removeIfRetired));
        }
    }

    private boolean retired(Entity entity) {
        return entity != null && (entity.getScoreboardTags().contains(FOREMAN_TAG)
                || entity.getPersistentDataContainer().has(foremanKey, PersistentDataType.STRING));
    }

    private void removeIfRetired(Entity entity) {
        if (!retired(entity) || !entity.isValid()) {
            return;
        }
        Location at = entity.getLocation();
        entity.remove();
        plugin.getLogger().info(String.format(Locale.ROOT, "Retired NPC removed: %s %s at %s %.1f %.1f %.1f.",
                FOREMAN_TAG, entity.getType().name().toLowerCase(Locale.ROOT),
                at.getWorld() == null ? "?" : at.getWorld().getName(), at.getX(), at.getY(), at.getZ()));
    }
}
