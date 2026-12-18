package de.aetherion.items.world;

import de.aetherion.core.AetherEntities;
import de.aetherion.core.AetherKeys;
import de.aetherion.items.core.ItemKeys;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/**
 * No land animal lives on a locked world unless we put it there (Robb 2026-12-17 on the new main island: "Schalte
 * auch tier spawns in der welt aus. komplett. NUR in von uns festgelegten zonen. mit von uns festgelegten tieren. Im
 * wasser kann gern erstmal normal bleiben.").
 *
 * <p>On a locked world (default: {@code world} on the main backend, mmo-r) a land animal ({@link Animals}, less the
 * {@code water-kinds}) is let in only when it is ours:
 * <ul>
 *   <li>a keeper's animal: the stock pens ({@link AnimalPens}, which say where, which kind and how many), the
 *       Farming plugin's event animals (crop pests, the bird scare, the Farm Isle's bees) and the runaway hen of
 *       Quests' island life, by the tag each one stamps on its animals ({@code keepers});</li>
 *   <li>a pet, a mount or any other pet-owned body ({@code PET_ENTITY}), a boss and its minions, a fishing encounter,
 *       a lesson mob, a tamed animal, one a player rides or leads;</li>
 *   <li>one the staff put down by command or spawn egg (marked, so it stays);</li>
 *   <li>a vanilla spawn of a kind a configured {@code zones} entry allows where it stands (none by default).</li>
 * </ul>
 * Everything else does not come: natural and chunk-generation spawns, breeding, eggs, hives, jockeys and the
 * wandering trader with its llamas are refused, an animal our own code spawned without a keeper's tag is taken away
 * the next tick (a spawner that tags after the spawn call has had its chance by then), and every wild one already
 * standing there goes when its chunk loads and at boot. Fish, squid, dolphins and the other water creatures are not
 * animals here and are left to vanilla.
 * <pre>
 * land-animals:
 *   locked-worlds: [world]            # unset: 'world' on the main backend (mmo-r), nothing on the others
 *   keepers: [aetherionitems:pen, ...] # unset: {@link #KEEPERS}
 *   anchor-zones: false               # the staff's /animalzone anchors may keep animals there too
 *   water-kinds: [AXOLOTL]            # Animals that are water creatures and stay vanilla
 *   zones:                            # places where vanilla may spawn the kinds listed (none by default)
 *     meadow: {world: world, x: 0, z: 0, radius: 30, kinds: [RABBIT]}
 * </pre>
 */
public final class LandAnimals implements Listener {

    /** The world name locked on the main backend when the config names none. */
    static final String MAIN_WORLD = "world";

    /**
     * Our own spawners whose animals may live on a locked world: the tag each one stamps on its animals. The pens are
     * the zones with the animals we chose; the Farming ones come and go with their event in their own fields.
     */
    static final List<String> KEEPERS = List.of(
            "aetherionitems:pen",
            "aetherionfarming:scarecrow_bird",
            "aetherionfarming:scare_bird",
            "aetherionfarming:farm_isle_bee",
            "aetherionfarming:isle_bloom_bee",
            "aetherionfarming:farm_island_ambient",
            "aetherionquests:life_hen");

    /** Animals by class that are water creatures: they stay vanilla like fish and squid. */
    static final Set<EntityType> WATER_KINDS = Collections.unmodifiableSet(EnumSet.of(EntityType.AXOLOTL));

    private static volatile LandAnimals instance;

    private final JavaPlugin plugin;
    private final NamespacedKey placedKey;
    private volatile Settings settings;

    private LandAnimals(JavaPlugin plugin) {
        this.plugin = plugin;
        this.placedKey = new NamespacedKey(plugin, "placed_animal");
        this.settings = Settings.read(plugin.getConfig().getConfigurationSection("land-animals"), plugin.getLogger());
    }

    /** Once at enable: the gate, the chunk-load sweep and, five seconds in, the boot sweep. */
    public static LandAnimals start(JavaPlugin plugin) {
        LandAnimals rule = new LandAnimals(plugin);
        instance = rule;
        plugin.getServer().getPluginManager().registerEvents(rule, plugin);
        plugin.getServer().getScheduler().runTaskLater(plugin, rule::bootSweep, 100L);
        return rule;
    }

    /** True when no land animal lives in this world but ours. */
    public static boolean locked(World world) {
        LandAnimals rule = instance;
        return rule != null && world != null && rule.settings.locks(world.getName(), mainBackend());
    }

    /** The staff's animal anchors ({@code AnimalZoneService}) may fill on a locked world too. */
    public static boolean anchorZones() {
        LandAnimals rule = instance;
        return rule == null || rule.settings.anchorZones();
    }

    // ================================================================================================ the gate

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        LivingEntity entity = event.getEntity();
        World world = entity.getWorld();
        Settings now = settings;
        if (!now.locks(world.getName(), mainBackend())) {
            return;
        }
        CreatureSpawnEvent.SpawnReason reason = event.getSpawnReason();
        if (Rules.vanillaVillager(entity.getType(), reason) && !AetherEntities.isSystemOwned(entity)) {
            // no vanilla villagers: the wandering trader (its llamas are refused below) or a stray village
            event.setCancelled(true);
            return;
        }
        if (!Rules.landAnimal(entity.getType(), now.waterKinds())) {
            return;
        }
        Location at = event.getLocation();
        switch (Rules.gate(reason, kept(entity, now), now.zoneAllows(world.getName(), at.getX(), at.getZ(),
                entity.getType()))) {
            case ALLOW -> {
            }
            case STAFF -> entity.getPersistentDataContainer().set(placedKey, PersistentDataType.BYTE, (byte) 1);
            case LATER -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (entity.isValid() && !kept(entity, settings)) {
                    drop(entity);
                }
            });
            case CANCEL -> event.setCancelled(true);
        }
    }

    /** A chunk's wild animals go with its load (the pens', the pets', the bosses' and the rest of ours stay). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(EntitiesLoadEvent event) {
        World world = event.getWorld();
        Settings now = settings;
        if (!now.locks(world.getName(), mainBackend())) {
            return;
        }
        for (Entity entity : event.getEntities()) {
            if (entity instanceof LivingEntity living && entity.isValid()
                    && Rules.landAnimal(entity.getType(), now.waterKinds()) && !kept(living, now)) {
                drop(living);
            }
        }
    }

    private void bootSweep() {
        Settings now = settings;
        boolean main = mainBackend();
        int removed = 0;
        List<String> locked = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            if (!now.locks(world.getName(), main)) {
                continue;
            }
            locked.add(world.getName());
            for (Animals animal : List.copyOf(world.getEntitiesByClass(Animals.class))) {
                if (animal.isValid() && Rules.landAnimal(animal.getType(), now.waterKinds()) && !kept(animal, now)) {
                    drop(animal);
                    removed++;
                }
            }
        }
        plugin.getLogger().info("[Proof] Land animals: " + (locked.isEmpty() ? "no world locked"
                : "locked " + locked + ", only ours live there (" + removed + " wild ones taken away)") + ".");
    }

    /** Ours: a keeper's, a pet's, a boss's, a player's, the staff's, or a vanilla one its zone allows. */
    private boolean kept(LivingEntity entity, Settings now) {
        PersistentDataContainer data = entity.getPersistentDataContainer();
        // the island's herds are ours whatever the keepers list says (round islewalk)
        if (data.has(AetherKeys.PET_ENTITY, PersistentDataType.BYTE)
                || IslandFauna.isHerd(entity)
                || AetherEntities.isSystemOwned(entity)
                || WildlifeLooks.isLessonMob(entity)
                || data.has(placedKey, PersistentDataType.BYTE)) {
            return true;
        }
        if (entity instanceof Tameable tame && tame.isTamed()) {
            return true;
        }
        for (Entity rider : entity.getPassengers()) {
            if (rider instanceof Player) {
                return true;
            }
        }
        if (entity.isLeashed() && entity.getLeashHolder() instanceof Player) {
            return true;
        }
        for (NamespacedKey keeper : now.keepers()) {
            if (data.has(keeper)) {
                return true;
            }
        }
        if (now.anchorZones() && data.has(ItemKeys.zoneSpawn(), PersistentDataType.STRING)) {
            return true;
        }
        Location at = entity.getLocation();
        return now.zoneAllows(entity.getWorld().getName(), at.getX(), at.getZ(), entity.getType());
    }

    private static void drop(LivingEntity entity) {
        WildlifeLooks.discard(entity);
        entity.eject();
        entity.remove();
    }

    /** This backend is the main world (mmo-r); unknown counts as not. */
    private static boolean mainBackend() {
        try {
            de.aetherion.core.AetherionCore core = de.aetherion.core.AetherionCore.get();
            return core != null && core.router() != null
                    && de.aetherion.core.network.ServerNames.isMain(core.router().here());
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    // ================================================================================================ the rules

    /** The rules without a server: which kinds count and what a spawn's reason lets through. Tested. */
    static final class Rules {

        /** What happens to a land animal's spawn on a locked world. */
        enum Gate {
            /** It is ours already (or its zone allows it): it comes. */
            ALLOW,
            /** The staff put it down: it comes and is marked so it stays. */
            STAFF,
            /** Our own code spawned it: it stays only when its spawner has tagged it by the next tick. */
            LATER,
            /** Vanilla's: it does not come. */
            CANCEL
        }

        private Rules() {
        }

        /** A land animal: an {@link Animals} that is not one of the water kinds. */
        static boolean landAnimal(EntityType type, Set<EntityType> waterKinds) {
            if (type == null || waterKinds.contains(type)) {
                return false;
            }
            Class<? extends Entity> kind = type.getEntityClass();
            return kind != null && Animals.class.isAssignableFrom(kind);
        }

        static Gate gate(CreatureSpawnEvent.SpawnReason reason, boolean kept, boolean zoneAllows) {
            if (kept) {
                return Gate.ALLOW;
            }
            if (reason == null) {
                return Gate.LATER;
            }
            return switch (reason) {
                case COMMAND, SPAWNER_EGG -> Gate.STAFF;
                case CUSTOM, DEFAULT -> Gate.LATER;
                case NATURAL, CHUNK_GEN -> zoneAllows ? Gate.ALLOW : Gate.CANCEL;
                default -> Gate.CANCEL;
            };
        }

        /** A villager or wandering trader the game itself brings (no vanilla villagers on our worlds). */
        static boolean vanillaVillager(EntityType type, CreatureSpawnEvent.SpawnReason reason) {
            if (type != EntityType.VILLAGER && type != EntityType.WANDERING_TRADER) {
                return false;
            }
            return reason == CreatureSpawnEvent.SpawnReason.NATURAL
                    || reason == CreatureSpawnEvent.SpawnReason.CHUNK_GEN
                    || reason == CreatureSpawnEvent.SpawnReason.BREEDING;
        }
    }

    /** A place where vanilla may spawn the kinds listed. */
    record Zone(String world, double x, double z, double radius, Set<EntityType> kinds) {

        boolean allows(String worldName, double atX, double atZ, EntityType type) {
            if (worldName == null || !world.equalsIgnoreCase(worldName) || !kinds.contains(type)) {
                return false;
            }
            double dx = atX - x;
            double dz = atZ - z;
            return dx * dx + dz * dz <= radius * radius;
        }
    }

    /** The {@code land-animals} block, read once at enable; every value has its default here. */
    record Settings(Set<String> lockedWorlds, List<NamespacedKey> keepers, boolean anchorZones,
                    Set<EntityType> waterKinds, List<Zone> zones) {

        /** Null {@code lockedWorlds}: the default, {@link #MAIN_WORLD} on the main backend only. */
        boolean locks(String worldName, boolean mainBackend) {
            if (worldName == null) {
                return false;
            }
            String name = worldName.toLowerCase(Locale.ROOT);
            return lockedWorlds == null ? mainBackend && MAIN_WORLD.equals(name) : lockedWorlds.contains(name);
        }

        boolean zoneAllows(String worldName, double x, double z, EntityType type) {
            for (Zone zone : zones) {
                if (zone.allows(worldName, x, z, type)) {
                    return true;
                }
            }
            return false;
        }

        static Settings read(ConfigurationSection section, Logger log) {
            Set<String> locked = null;
            if (section != null && section.isList("locked-worlds")) {
                locked = new LinkedHashSet<>();
                for (String name : section.getStringList("locked-worlds")) {
                    if (name != null && !name.isBlank()) {
                        locked.add(name.trim().toLowerCase(Locale.ROOT));
                    }
                }
            }
            List<NamespacedKey> keepers = new ArrayList<>();
            List<String> named = section != null && section.isList("keepers") ? section.getStringList("keepers") : KEEPERS;
            for (String raw : named) {
                NamespacedKey key = raw == null ? null : NamespacedKey.fromString(raw.trim().toLowerCase(Locale.ROOT));
                if (key == null) {
                    warn(log, "land-animals.keepers: '" + raw + "' is not a namespaced key (plugin:key), left out");
                } else {
                    keepers.add(key);
                }
            }
            boolean anchors = section != null && section.getBoolean("anchor-zones", false);
            Set<EntityType> water = section != null && section.isList("water-kinds")
                    ? kinds(section.getStringList("water-kinds"), "land-animals.water-kinds", log)
                    : EnumSet.copyOf(WATER_KINDS);
            List<Zone> zones = new ArrayList<>();
            ConfigurationSection zoneSection = section == null ? null : section.getConfigurationSection("zones");
            if (zoneSection != null) {
                for (String id : zoneSection.getKeys(false)) {
                    ConfigurationSection z = zoneSection.getConfigurationSection(id);
                    if (z == null || z.getDouble("radius", 0) <= 0) {
                        warn(log, "land-animals.zones." + id + ": needs world, x, z, radius > 0 and kinds; left out");
                        continue;
                    }
                    zones.add(new Zone(z.getString("world", MAIN_WORLD), z.getDouble("x"), z.getDouble("z"),
                            z.getDouble("radius"), kinds(z.getStringList("kinds"), "land-animals.zones." + id, log)));
                }
            }
            return new Settings(locked == null ? null : Collections.unmodifiableSet(locked),
                    List.copyOf(keepers), anchors, Collections.unmodifiableSet(water), List.copyOf(zones));
        }

        private static Set<EntityType> kinds(List<String> names, String where, Logger log) {
            Set<EntityType> kinds = EnumSet.noneOf(EntityType.class);
            for (String raw : names) {
                try {
                    kinds.add(EntityType.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
                } catch (RuntimeException ex) {
                    warn(log, where + ": unknown kind '" + raw + "', left out");
                }
            }
            return kinds;
        }

        private static void warn(Logger log, String message) {
            if (log != null) {
                log.warning(message);
            }
        }
    }
}
