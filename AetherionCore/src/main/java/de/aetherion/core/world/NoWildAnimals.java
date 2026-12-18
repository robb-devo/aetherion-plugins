package de.aetherion.core.world;

import de.aetherion.core.AetherEntities;
import de.aetherion.core.AetherKeys;
import de.aetherion.core.AetherionCore;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * No animal comes on its own, on any server (Robb 2026-12-18: "auf allen servern, sollen keine random tiere spawnen.
 * das nervt total. die sterben einfach manchmal, und man wird zugemüllt mit irgend nem scheiss tier loot.").
 *
 * <p>On every server that loads Core, in every world: a land animal ({@link Animals}, less the water kinds) that the
 * game spawns by itself (natural spawning, chunk generation) is refused, and one of those that a chunk still brings
 * along (Paper keeps the reason an entity came by) goes when its chunk loads, unless someone made it theirs (tamed,
 * named, ridden, leashed, a pet). Everything we place stays: our plugins spawn as CUSTOM (the island's herds, the
 * pens, pets, quest and event animals, bosses), the staff by command or egg, players by egg or breeding. Fish,
 * squid, dolphins and axolotls stay vanilla ("Im wasser kann gern erstmal normal bleiben", Robb 2026-12-17).
 * Items' {@code LandAnimals} still locks the main world on mmo-r further (breeding, eggs, our own untagged ones).
 * Config: {@code no-wild-animals.enabled} (default true).
 */
public final class NoWildAnimals implements Listener {

    /** Animals by class that live in the water: they stay vanilla like fish and squid. */
    static final Set<EntityType> WATER_KINDS = EnumSet.of(EntityType.AXOLOTL);

    private final AetherionCore core;
    private int refused;
    private int removed;

    private NoWildAnimals(AetherionCore core) {
        this.core = core;
    }

    public static void install(AetherionCore core) {
        if (core == null || !core.getConfig().getBoolean("no-wild-animals.enabled", true)) {
            return;
        }
        NoWildAnimals rule = new NoWildAnimals(core);
        Bukkit.getPluginManager().registerEvents(rule, core);
        Bukkit.getScheduler().runTaskLater(core, rule::bootSweep, 200L);
    }

    /** True for a spawn the game makes by itself, not one a plugin, a player or the staff asked for. */
    static boolean wildReason(CreatureSpawnEvent.SpawnReason reason) {
        return reason == CreatureSpawnEvent.SpawnReason.NATURAL || reason == CreatureSpawnEvent.SpawnReason.CHUNK_GEN;
    }

    static boolean landAnimal(Entity entity) {
        return entity instanceof Animals && !WATER_KINDS.contains(entity.getType());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (wildReason(event.getSpawnReason()) && landAnimal(event.getEntity())) {
            event.setCancelled(true);
            refused++;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (wildLeftover(entity)) {
                entity.remove();
                removed++;
            }
        }
    }

    /** A wild animal the game put there by itself that nobody made theirs. */
    private static boolean wildLeftover(Entity entity) {
        if (!landAnimal(entity) || !entity.isValid()) {
            return false;
        }
        CreatureSpawnEvent.SpawnReason reason;
        try {
            reason = entity.getEntitySpawnReason();
        } catch (NoSuchMethodError | Exception e) {
            return false;
        }
        if (!wildReason(reason) || entity.customName() != null || !entity.getPassengers().isEmpty()
                || (entity instanceof Tameable tame && tame.isTamed())
                || (entity instanceof LivingEntity living && living.isLeashed())) {
            return false;
        }
        try {
            if (entity.getPersistentDataContainer().has(AetherKeys.PET_ENTITY, PersistentDataType.BYTE)
                    || AetherEntities.isSystemOwned(entity) || AetherEntities.isBoss(entity)) {
                return false;
            }
        } catch (NoClassDefFoundError | Exception ignored) {
            return false;
        }
        return true;
    }

    private void bootSweep() {
        for (World world : Bukkit.getWorlds()) {
            for (Animals animal : List.copyOf(world.getEntitiesByClass(Animals.class))) {
                if (wildLeftover(animal)) {
                    animal.remove();
                    removed++;
                }
            }
        }
        core.getLogger().info("[Proof] No wild animals: natural animal spawns refused in every world ("
                + refused + " so far), " + removed + " wild ones taken away.");
    }
}
