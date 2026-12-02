package de.aetherion.core.npc;

import de.aetherion.core.AetherionCore;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Villager;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The network has no villagers (Robb 2026-12-02, said many times): every NPC is a person-shaped FancyNpcs body.
 *
 * <p>This is the backstop on every server that loads Core:
 * <ul>
 *   <li>no villager or wandering trader comes into a world any more: natural spawns, breeding, eggs, spawners, a cured
 *       zombie villager and plugin spawns are all refused;</li>
 *   <li>a villager or wandering trader that a chunk brings along (the map, older builds) is removed a few seconds after
 *       it loads. The plugins that own tagged ones (the Items traders) turn them into NPCs on the same load, at the
 *       same spot; whatever is still a villager after that goes. Every removal is logged with name and spot;</li>
 *   <li>a FancyNpcs NPC drawn as a villager or wandering trader (made by hand with /npc) keeps its name, spot and
 *       actions but becomes a person in the painted townsfolk skin.</li>
 * </ul>
 * Config: {@code no-villagers.enabled} (default true).
 */
public final class NoVillagers implements Listener {

    private static final Set<EntityType> VILLAGER_BODIES = Set.of(EntityType.VILLAGER, EntityType.WANDERING_TRADER);
    /** Painted townsfolk skin (Core bundles {@code skins/cast/core_townsfolk.png}). */
    private static final String TOWNSFOLK_SKIN = "core_townsfolk";
    /** Owners convert their tagged villagers on load; this is how long they get before the guard removes the rest. */
    private static final long GRACE_TICKS = 100L;

    private final AetherionCore core;
    private int removed;

    private NoVillagers(AetherionCore core) {
        this.core = core;
    }

    public static void install(AetherionCore core) {
        if (core == null || !core.getConfig().getBoolean("no-villagers.enabled", true)) {
            return;
        }
        NoVillagers guard = new NoVillagers(core);
        Bukkit.getPluginManager().registerEvents(guard, core);
        // whatever the worlds held before this listener existed
        Bukkit.getScheduler().runTaskLater(core, guard::sweepLoaded, 200L);
        // FancyNpcs loads its NPCs a little after the server is up
        Bukkit.getScheduler().runTaskLater(core, guard::convertFancyVillagers, 200L);
        Bukkit.getScheduler().runTaskLater(core, guard::convertFancyVillagers, 1200L);
        Bukkit.getScheduler().runTaskLater(core, guard::report, 1300L);
    }

    private static boolean isVillagerBody(Entity entity) {
        return entity instanceof Villager || entity instanceof WanderingTrader;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSpawn(CreatureSpawnEvent event) {
        if (VILLAGER_BODIES.contains(event.getEntityType())) {
            event.setCancelled(true);
        }
    }

    /** A cured zombie villager would become a villager: it stays a zombie villager. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        for (Entity entity : event.getTransformedEntities()) {
            if (isVillagerBody(entity)) {
                event.setCancelled(true);
                return;
            }
        }
        if (isVillagerBody(event.getTransformedEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        List<Entity> found = new ArrayList<>();
        for (Entity entity : event.getEntities()) {
            if (isVillagerBody(entity)) {
                found.add(entity);
            }
        }
        if (found.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(core, () -> {
            for (Entity entity : found) {
                removeIfStill(entity);
            }
        }, GRACE_TICKS);
    }

    private void sweepLoaded() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (isVillagerBody(entity)) {
                    removeIfStill(entity);
                }
            }
        }
    }

    private void removeIfStill(Entity entity) {
        if (entity == null || !entity.isValid() || !isVillagerBody(entity)) {
            return;
        }
        Location at = entity.getLocation();
        String name = entity.getCustomName() == null ? "(no name)" : entity.getCustomName().replaceAll("§.", "");
        core.getLogger().info(String.format(Locale.ROOT, "No villagers: removed %s \"%s\" at %s %.1f %.1f %.1f%s",
                entity.getType().name().toLowerCase(Locale.ROOT), name, at.getWorld().getName(),
                at.getX(), at.getY(), at.getZ(), tags(entity.getPersistentDataContainer())));
        entity.remove();
        removed++;
    }

    private static String tags(PersistentDataContainer pdc) {
        if (pdc == null || pdc.getKeys().isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(" [");
        pdc.getKeys().forEach(key -> out.append(out.length() > 2 ? ", " : "").append(key));
        return out.append(']').toString();
    }

    /** FancyNpcs NPCs with a villager body become people (same name, spot, actions). */
    private void convertFancyVillagers() {
        if (!FancyNpcFacade.isAvailable()) {
            return;
        }
        try {
            Object manager = FancyNpcFacade.manager();
            if (!FancyNpcFacade.isManagerLoaded(manager)) {
                return;
            }
            for (Object npc : FancyNpcFacade.allNpcs(manager)) {
                Object data = FancyNpcFacade.data(npc);
                Object type = data == null ? null : data.getClass().getMethod("getType").invoke(data);
                if (!(type instanceof EntityType entityType) || !VILLAGER_BODIES.contains(entityType)) {
                    continue;
                }
                String name = FancyNpcFacade.nameOf(npc);
                boolean saved = false;
                try {
                    saved = Boolean.TRUE.equals(npc.getClass().getMethod("isSaveToFile").invoke(npc));
                } catch (ReflectiveOperationException ignored) {
                }
                FancyNpcFacade.removeFromPlayersQuiet(npc);
                FancyNpcFacade.unregister(manager, npc);
                data.getClass().getMethod("setType", EntityType.class).invoke(data, EntityType.PLAYER);
                clearAttributes(data);
                CastSkins.apply(core, data, TOWNSFOLK_SKIN, true, () -> respawn(name));
                Object person = FancyNpcFacade.adapt(data);
                FancyNpcFacade.setSaveToFile(person, saved);
                FancyNpcFacade.create(person);
                FancyNpcFacade.register(manager, person);
                FancyNpcFacade.spawnForAll(person);
                if (saved) {
                    FancyNpcFacade.saveNpcs(manager, true);
                }
                Location at = FancyNpcFacade.locationOf(person);
                core.getLogger().info("No villagers: FancyNpcs NPC " + name + " had a villager body, now a person"
                        + (at == null || at.getWorld() == null ? "" : String.format(Locale.ROOT, " at %s %.1f %.1f %.1f",
                        at.getWorld().getName(), at.getX(), at.getY(), at.getZ())));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            core.getLogger().warning("No villagers: FancyNpcs check failed: " + ex.getMessage());
        }
    }

    /** Villager attributes (profession, biome type) mean nothing on a person and fail on spawn. */
    private static void clearAttributes(Object data) {
        try {
            Object attributes = data.getClass().getMethod("getAttributes").invoke(data);
            if (attributes instanceof java.util.Map<?, ?> map) {
                map.clear();
            } else if (attributes instanceof java.util.Collection<?> list) {
                list.clear();
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private void respawn(String name) {
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), name);
            if (npc == null) {
                return;
            }
            CastSkins.apply(core, FancyNpcFacade.data(npc), TOWNSFOLK_SKIN, true, null);
            FancyNpcFacade.removeFromPlayersQuiet(npc);
            FancyNpcFacade.spawnForAll(npc);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
    }

    private void report() {
        int left = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (isVillagerBody(entity)) {
                    left++;
                }
            }
        }
        core.getLogger().info("No villagers: " + removed + " removed since start, " + left + " in loaded chunks now.");
    }
}
