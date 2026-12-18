package de.aetherion.items.world;

import com.google.gson.JsonObject;

import de.aetherion.items.AetherionItems;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;

import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Breedable;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Frog;
import org.bukkit.entity.Horse;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.MushroomCow;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Rabbit;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityEnterLoveModeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

/**
 * A few animals in the main island's world, where the island's {@code island.json} puts them (round islewalk).
 * Robb, 2026-12-18: "auch gern, einzeln, sinnvoll und NICHT übertrieben, ein PAAR tiere, in der welt verteilt
 * spawnen lassen. nich einfach alles überall. koordiniert und passend. ICH WILL KEIN KAMEL SEHEN XD"
 * <pre>
 * "fauna": [ {"id": "clucksworth_hens", "kind": "CHICKEN", "count": 4, "at": [x, y, z], "radius": 7.0,
 *             "variant": null, "baby": 0}, ... ]
 * </pre>
 * The rules the file must keep are {@link FaunaRules}'s (kinds, variants, sizes; never a camel or a llama).
 *
 * <p>A herd is kept only while a player is near its home (about the view distance) and the home's chunk is loaded:
 * missing animals are set down on firm, dry, open ground inside the circle where no player looks if that can be
 * helped, strays are walked back, and one that got far off is put back only where nobody sees it. When no player is
 * near, on disable and on start every herd animal is taken away. They are never saved (not persistent), so the world
 * keeps none of them, and they are only ours: {@link LandAnimals}, the culls, the zones and the wildlife labels pass
 * over them ({@link #isHerd}).
 *
 * <p>Players cannot hurt them, and they hurt nobody. A hub island is where everybody passes: animals that die
 * would leave empty meadows at busy hours, meat, leather and orbs on the town's streets and a farm for kill counts.
 * Something that kills one anyway (the void, /kill) is answered after a few minutes, out of sight. No breeding, no
 * taming, riding, shearing, leads or name tags, no eggs or horns on the ground, no trampled fields, no eaten grass,
 * no hunting. One check every four seconds; nothing runs per tick.
 */
public final class IslandFauna implements Listener {

    /** The herd's id on each of its animals; {@link LandAnimals} lets every animal with it live on a locked world. */
    public static final NamespacedKey HERD = new NamespacedKey("aetherionitems", "herd");

    /** Every four seconds: plenty for animals that graze. */
    private static final long CHECK_TICKS = 80L;
    /** A herd lets go this much farther out than it takes hold, so a player at the edge does not make it flicker. */
    private static final double RELEASE_EXTRA = 24.0;
    /** Spots tried for one animal per check. */
    private static final int TRIES = 10;
    /** After this long without an unseen spot the herd is filled anyway (it can no longer be helped), ticks. */
    private static final int FORCE_TICKS = 60 * 20;
    private static final double WALK_SPEED = 1.0;

    private static volatile IslandFauna instance;

    private final JavaPlugin plugin;
    private final Logger log;
    /** Per world name: its herds. */
    private final Map<String, List<Herding>> worlds = new ConcurrentHashMap<>();
    private final Set<String> said = ConcurrentHashMap.newKeySet();
    private volatile Settings settings;

    /** A herd and what it holds now. */
    private static final class Herding {
        final FaunaRules.Herd herd;
        final List<UUID> members = new ArrayList<>();
        int turn;
        int comebackAt;
        int wantSince = -1;
        boolean held;
        boolean placeChecked;
        boolean refused;

        Herding(FaunaRules.Herd herd) {
            this.herd = herd;
        }
    }

    /**
     * {@code island-fauna} in config.yml; every key optional, none needed:
     * <pre>
     * island-fauna:
     *   enabled: true           # false: no herds (the file is still read and logged)
     *   hold-range: 0           # blocks from a player to a herd's home; 0 = the world's view distance, 48..128
     *   sight-range: 48         # a spot nearer a player who looks its way counts as seen (animals' tracking range)
     *   comeback-minutes: 3     # one that died anyway (the void, /kill) is replaced after this
     * </pre>
     */
    record Settings(boolean enabled, double holdRange, double sightRange, int comebackTicks) {
        static Settings read(ConfigurationSection section) {
            if (section == null) {
                return new Settings(true, 0, 48, 3 * 60 * 20);
            }
            return new Settings(
                    section.getBoolean("enabled", true),
                    Math.max(0, section.getDouble("hold-range", 0)),
                    Math.max(8, section.getDouble("sight-range", 48)),
                    (int) Math.max(20, section.getDouble("comeback-minutes", 3) * 60 * 20));
        }
    }

    private IslandFauna(JavaPlugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.settings = Settings.read(plugin.getConfig().getConfigurationSection("island-fauna"));
    }

    /** Once at enable: the herds of every loaded world, leftovers swept, the check started. */
    public static IslandFauna start(JavaPlugin plugin) {
        IslandFauna fauna = new IslandFauna(plugin);
        instance = fauna;
        plugin.getServer().getPluginManager().registerEvents(fauna, plugin);
        for (World world : Bukkit.getWorlds()) {
            fauna.load(world);
            fauna.sweep(world);
        }
        plugin.getServer().getScheduler().runTaskTimer(plugin, fauna::tick, 100L, CHECK_TICKS);
        return fauna;
    }

    /** On disable: every herd animal goes, so nothing of them stays in the world. */
    public static void stop() {
        IslandFauna fauna = instance;
        instance = null;
        if (fauna == null) {
            return;
        }
        for (List<Herding> herds : fauna.worlds.values()) {
            herds.forEach(IslandFauna::release);
        }
        for (World world : Bukkit.getWorlds()) {
            fauna.sweep(world);
        }
    }

    /** One of the island's herd animals (never a pet, a pen's, a zone's or wildlife). */
    public static boolean isHerd(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(HERD, PersistentDataType.STRING);
    }

    // ── the file ────────────────────────────────────────────────────────────

    private void load(World world) {
        JsonObject root = IslandFile.read(world, log);
        List<Herding> old = worlds.remove(world.getName());
        if (old != null) {
            old.forEach(IslandFauna::release);
        }
        if (root == null) {
            return;
        }
        FaunaRules.Parsed parsed = FaunaRules.parse(root);
        if (parsed.herds().isEmpty() && parsed.problems().isEmpty()) {
            return;
        }
        List<Herding> herds = new ArrayList<>();
        int animals = 0;
        for (FaunaRules.Herd herd : parsed.herds()) {
            herds.add(new Herding(herd));
            animals += herd.count();
        }
        worlds.put(world.getName(), herds);
        log.info("[Proof] Island fauna: " + herds.size() + " herds, " + animals + " animals in '" + world.getName()
                + "'" + (settings.enabled() ? "" : " (switched off: island-fauna.enabled false)")
                + (parsed.problems().isEmpty() ? "." : "; refused or changed: " + String.join("; ", parsed.problems())));
    }

    /** Herd animals that are not in a herd's list now (an older build's, a /reload's): gone. */
    private void sweep(World world) {
        int removed = 0;
        for (Animals animal : List.copyOf(world.getEntitiesByClass(Animals.class))) {
            if (isHerd(animal) && !member(animal.getUniqueId())) {
                animal.remove();
                removed++;
            }
        }
        if (removed > 0) {
            log.info("[Proof] Island fauna: " + removed + " leftover herd animals taken away in '" + world.getName() + "'.");
        }
    }

    private boolean member(UUID id) {
        for (List<Herding> herds : worlds.values()) {
            for (Herding herding : herds) {
                if (herding.members.contains(id)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ── the check ───────────────────────────────────────────────────────────

    private void tick() {
        Settings now = settings;
        int tick = Bukkit.getCurrentTick();
        for (Map.Entry<String, List<Herding>> entry : worlds.entrySet()) {
            World world = Bukkit.getWorld(entry.getKey());
            if (world == null) {
                continue;
            }
            List<Player> players = world.getPlayers();
            double hold = holdRange(world, now);
            for (Herding herding : entry.getValue()) {
                prune(herding);
                FaunaRules.Phase phase = FaunaRules.phase(now.enabled(), herding.refused, herding.held,
                        nearest(players, herding.herd), hold, RELEASE_EXTRA);
                if (phase == FaunaRules.Phase.RELEASE) {
                    if (herding.held || !herding.members.isEmpty()) {
                        release(herding);
                    }
                    continue;
                }
                if (phase == FaunaRules.Phase.WAIT) {
                    continue;
                }
                // never load a chunk for a herd: its home's chunk is loaded because a player is near, or it waits
                if (!loaded(world, floor(herding.herd.x()), floor(herding.herd.z()))) {
                    continue;
                }
                if (!herding.placeChecked) {
                    herding.placeChecked = true;
                    String why = forbidden(new Location(world, herding.herd.x(), herding.herd.y(), herding.herd.z()));
                    if (why != null) {
                        herding.refused = true;
                        log.warning("Island fauna: herd '" + herding.herd.id() + "' has its home " + why
                                + "; it is not kept.");
                        continue;
                    }
                }
                herding.held = true;
                keepHome(world, herding, players);
                fill(world, herding, players, tick);
            }
        }
    }

    private static void prune(Herding herding) {
        herding.members.removeIf(id -> {
            Entity entity = Bukkit.getEntity(id);
            return entity == null || !entity.isValid() || entity.isDead();
        });
    }

    /** Every animal of the herd goes; it is filled fresh when a player comes back. */
    private static void release(Herding herding) {
        for (UUID id : herding.members) {
            Entity entity = Bukkit.getEntity(id);
            if (entity != null) {
                entity.remove();
            }
        }
        herding.members.clear();
        herding.held = false;
        herding.comebackAt = 0;
        herding.wantSince = -1;
    }

    private static double nearest(List<Player> players, FaunaRules.Herd herd) {
        double best = Double.MAX_VALUE;
        for (Player player : players) {
            Location at = player.getLocation();
            double dx = at.getX() - herd.x();
            double dz = at.getZ() - herd.z();
            best = Math.min(best, dx * dx + dz * dz);
        }
        return best == Double.MAX_VALUE ? best : Math.sqrt(best);
    }

    /** About the world's view distance, at most 128 blocks; the config can set it. */
    private static double holdRange(World world, Settings settings) {
        if (settings.holdRange() > 0) {
            return settings.holdRange();
        }
        return Math.max(48.0, Math.min(128.0, world.getViewDistance() * 16.0));
    }

    /** Where a herd must not live: the Borderlands, the Mining Isle's Eldervale, a boss's ground. */
    private static String forbidden(Location home) {
        try {
            if (de.aetherion.core.api.BossGrounds.contains(home)) {
                return "on a boss's ground";
            }
        } catch (RuntimeException | LinkageError ignored) {
            // an older Core without boss grounds: nothing to keep clear
        }
        AetherionItems items = AetherionItems.getInstance();
        if (items == null) {
            return null;
        }
        MobZoneService zones = items.getMobZones();
        AreaService areas = items.getAreas();
        if ((zones != null && zones.containsBorderlands(home)) || (areas != null && areas.isType(home, AreaType.BORDERLANDS))) {
            return "in the Borderlands";
        }
        if ((zones != null && zones.containsEldervale(home)) || (areas != null && areas.isType(home, AreaType.ELDERVALE))) {
            return "in Eldervale";
        }
        return null;
    }

    // ── staying home ────────────────────────────────────────────────────────

    private void keepHome(World world, Herding herding, List<Player> players) {
        FaunaRules.Herd herd = herding.herd;
        for (UUID id : herding.members) {
            if (!(Bukkit.getEntity(id) instanceof Mob mob)) {
                continue;
            }
            Location at = mob.getLocation();
            FaunaRules.Leash leash = FaunaRules.leash(at.getX() - herd.x(), at.getY() - herd.y(), at.getZ() - herd.z(),
                    herd.radius());
            if (leash == FaunaRules.Leash.HOME) {
                continue;
            }
            if (leash == FaunaRules.Leash.LOST && !seen(at, players)) {
                // far off and nobody looks: put back inside, where nobody looks either
                Location back = spot(world, herd, players, false);
                if (back != null) {
                    mob.teleport(back);
                    continue;
                }
            }
            Location target = spot(world, herd, players, true, 0.5);
            if (target == null) {
                target = new Location(world, herd.x(), herd.y(), herd.z());
            }
            mob.getPathfinder().moveTo(target, WALK_SPEED);
        }
    }

    // ── filling ─────────────────────────────────────────────────────────────

    private void fill(World world, Herding herding, List<Player> players, int tick) {
        FaunaRules.Herd herd = herding.herd;
        int missing = herd.count() - herding.members.size();
        if (missing <= 0) {
            herding.wantSince = -1;
            return;
        }
        if (tick < herding.comebackAt) {
            return;
        }
        if (herding.wantSince < 0) {
            herding.wantSince = tick;
        }
        boolean force = tick - herding.wantSince >= FORCE_TICKS;
        int babies = 0;
        for (UUID id : herding.members) {
            if (Bukkit.getEntity(id) instanceof Ageable ageable && !ageable.isAdult()) {
                babies++;
            }
        }
        for (int i = 0; i < missing; i++) {
            Location at = spot(world, herd, players, force);
            if (at == null) {
                return;
            }
            boolean baby = babies < herd.babies();
            if (spawn(world, herding, at, baby) && baby) {
                babies++;
            }
        }
        if (herding.members.size() >= herd.count()) {
            herding.wantSince = -1;
        }
    }

    private boolean spawn(World world, Herding herding, Location at, boolean baby) {
        FaunaRules.Herd herd = herding.herd;
        String variant = herd.variantFor(herding.turn++);
        Entity entity = world.spawnEntity(at, herd.kind(), CreatureSpawnEvent.SpawnReason.CUSTOM,
                spawned -> settle(spawned, herd, variant, baby));
        if (entity == null || !entity.isValid()) {
            if (said.add("refused/" + herd.id())) {
                log.warning("Island fauna: herd '" + herd.id() + "' could not be set down at " + at.getBlockX() + " "
                        + at.getBlockY() + " " + at.getBlockZ() + ": another plugin refused the spawn"
                        + " (a WorldGuard region with mob-spawning deny?).");
            }
            return false;
        }
        herding.members.add(entity.getUniqueId());
        return true;
    }

    /** Before the animal joins the world: ours, never saved, unhurt, never older or younger, the file's look. */
    private void settle(Entity entity, FaunaRules.Herd herd, String variant, boolean baby) {
        entity.getPersistentDataContainer().set(HERD, PersistentDataType.STRING, herd.id());
        // never written into the world: a restart, a crash or an unloaded chunk leaves no herd behind
        entity.setPersistent(false);
        entity.setInvulnerable(true);
        if (entity instanceof LivingEntity living) {
            living.setRemoveWhenFarAway(false);
            living.setCanPickupItems(false);
            if (living.getEquipment() != null) {
                living.getEquipment().clear();
            }
        }
        if (entity instanceof Breedable breedable) {
            if (baby) {
                breedable.setBaby();
            } else {
                breedable.setAdult();
            }
            breedable.setAgeLock(true);
            breedable.setBreed(false);
        }
        try {
            look(entity, variant);
        } catch (RuntimeException ex) {
            if (said.add("variant/" + herd.id())) {
                log.warning("Island fauna: herd '" + herd.id() + "' variant '" + variant + "' did not take: " + ex);
            }
        }
        entity.setRotation(ThreadLocalRandom.current().nextFloat() * 360f, 0f);
    }

    /** The file's variant on a fresh animal; null leaves vanilla's pick. {@link FaunaRules} checked the names. */
    static void look(Entity entity, String variant) {
        if (variant == null) {
            return;
        }
        String key = variant.trim().toLowerCase(Locale.ROOT);
        String upper = key.toUpperCase(Locale.ROOT);
        switch (entity) {
            case Sheep sheep -> sheep.setColor(DyeColor.valueOf(upper));
            case Cat cat -> {
                Cat.Type type = Registry.CAT_VARIANT.get(NamespacedKey.minecraft(key));
                if (type != null) {
                    cat.setCatType(type);
                }
            }
            case Horse horse -> {
                String[] parts = upper.split("/");
                horse.setColor(Horse.Color.valueOf(parts[0]));
                if (parts.length > 1) {
                    horse.setStyle(Horse.Style.valueOf(parts[1]));
                }
            }
            case Fox fox -> fox.setFoxType(Fox.Type.valueOf(upper));
            case Frog frog -> {
                Frog.Variant type = Registry.FROG_VARIANT.get(NamespacedKey.minecraft(key));
                if (type != null) {
                    frog.setVariant(type);
                }
            }
            case Rabbit rabbit -> rabbit.setRabbitType(Rabbit.Type.valueOf(upper));
            case Parrot parrot -> parrot.setVariant(Parrot.Variant.valueOf(upper));
            case Wolf wolf -> {
                Wolf.Variant type = Registry.WOLF_VARIANT.get(NamespacedKey.minecraft(key));
                if (type != null) {
                    wolf.setVariant(type);
                }
            }
            case MushroomCow cow -> cow.setVariant(MushroomCow.Variant.valueOf(upper));
            default -> {
            }
        }
    }

    // ── spots ───────────────────────────────────────────────────────────────

    private Location spot(World world, FaunaRules.Herd herd, List<Player> players, boolean seenAllowed) {
        return spot(world, herd, players, seenAllowed, 0.85);
    }

    /**
     * Firm, dry, open ground inside {@code share} of the circle, in a loaded chunk, near the home's height; unseen
     * unless {@code seenAllowed}. Null when no try found one.
     */
    private Location spot(World world, FaunaRules.Herd herd, List<Player> players, boolean seenAllowed, double share) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        boolean wide = FaunaRules.WIDE.contains(herd.kind());
        for (int i = 0; i < TRIES; i++) {
            double[] d = FaunaRules.inDisk(herd.radius() * share, random.nextDouble(), random.nextDouble());
            int x = floor(herd.x() + d[0]);
            int z = floor(herd.z() + d[1]);
            if (!loaded(world, x, z)) {
                continue;
            }
            // the top under open sky (tree crowns do not count): never inside a house, under a roof or in a cave
            int feet = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
            if (Math.abs(feet - herd.y()) > FaunaRules.GROUND_DY || !FaunaRules.standsAt(column(world, x, z), feet)) {
                continue;
            }
            if (wide && !roomAround(world, x, feet, z)) {
                continue;
            }
            Location at = new Location(world, x + 0.5, feet, z + 0.5);
            if (seenAllowed || !seen(at, players)) {
                return at;
            }
        }
        return null;
    }

    private static boolean roomAround(World world, int x, int feet, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && !loaded(world, x + dx, z + dz)) {
                    return false;
                }
                FaunaRules.Column side = column(world, x + dx, z + dz);
                if (!FaunaRules.free(side, feet) || !FaunaRules.free(side, feet + 1)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static FaunaRules.Column column(World world, int x, int z) {
        return new FaunaRules.Column() {
            @Override
            public Material type(int y) {
                return world.getBlockAt(x, y, z).getType();
            }

            @Override
            public boolean solid(int y) {
                return world.getBlockAt(x, y, z).getType().isSolid();
            }

            @Override
            public boolean wet(int y) {
                Block block = world.getBlockAt(x, y, z);
                Material type = block.getType();
                return type == Material.WATER || type == Material.BUBBLE_COLUMN
                        || (block.getBlockData() instanceof Waterlogged water && water.isWaterlogged());
            }
        };
    }

    /** Some player could see {@code at} now: near enough, in their field of view and not behind blocks. */
    private boolean seen(Location at, List<Player> players) {
        double range = settings.sightRange();
        Location body = at.clone().add(0, 0.6, 0);
        for (Player player : players) {
            Location eye = player.getEyeLocation();
            Vector look = eye.getDirection();
            if (!FaunaRules.inView(body.getX() - eye.getX(), body.getY() - eye.getY(), body.getZ() - eye.getZ(),
                    look.getX(), look.getY(), look.getZ(), range)) {
                continue;
            }
            if (player.hasLineOfSight(body)) {
                return true;
            }
        }
        return false;
    }

    /** The block's chunk is loaded with its entities (an animal is never set into a chunk still reading them). */
    private static boolean loaded(World world, int x, int z) {
        return world.isChunkLoaded(x >> 4, z >> 4) && world.getChunkAt(x >> 4, z >> 4).isEntitiesLoaded();
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    // ── what a herd animal may not do, and what may not be done to it ───────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldLoad(WorldLoadEvent event) {
        load(event.getWorld());
        sweep(event.getWorld());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldUnload(WorldUnloadEvent event) {
        List<Herding> herds = worlds.remove(event.getWorld().getName());
        if (herds != null) {
            herds.forEach(IslandFauna::release);
        }
    }

    /** A herd animal read from a chunk was saved by an older build: it goes, the herd sets down its own. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (isHerd(entity) && !member(entity.getUniqueId())) {
                entity.remove();
            }
        }
    }

    /** Players cannot hurt them (only the void and /kill reach one). */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (isHerd(event.getEntity()) && event.getCause() != EntityDamageEvent.DamageCause.VOID
                && event.getCause() != EntityDamageEvent.DamageCause.KILL) {
            event.setCancelled(true);
        }
    }

    /** And they hurt nobody: a goat's ram, a wolf's bite, a bee's sting. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHurtOther(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (isHerd(damager) || (damager instanceof Projectile shot && shot.getShooter() instanceof Entity shooter
                && isHerd(shooter))) {
            event.setCancelled(true);
        }
    }

    /** A goat's ram still pushes when its hit is refused: not this one's. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPush(EntityKnockbackEvent event) {
        if (event instanceof EntityPushedByEntityAttackEvent pushed && isHerd(pushed.getPushedBy())) {
            event.setCancelled(true);
        }
    }

    /** No hunting (a fox after the hens, a wolf after the sheep) and no anger. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (isHerd(event.getEntity()) && event.getTarget() != null) {
            event.setCancelled(true);
        }
    }

    /** No taming, riding, shearing, milking, dyeing, feeding or name tags. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUse(PlayerInteractEntityEvent event) {
        if (isHerd(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUseAt(PlayerInteractAtEntityEvent event) {
        if (isHerd(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onLeash(PlayerLeashEntityEvent event) {
        if (isHerd(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTame(EntityTameEvent event) {
        if (isHerd(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreed(EntityBreedEvent event) {
        if (isHerd(event.getMother()) || isHerd(event.getFather())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onLove(EntityEnterLoveModeEvent event) {
        if (isHerd(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** No eggs, horns or scutes on the ground, nothing a fox carried. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDrop(EntityDropItemEvent event) {
        if (isHerd(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** A fox never takes what a player dropped. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (isHerd(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** The island stays as built: no grass eaten to dirt, no carrots or berries taken, no crops grown by bees. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlock(EntityChangeBlockEvent event) {
        if (isHerd(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** No trampled fields, no pressure plates. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onStep(EntityInteractEvent event) {
        if (isHerd(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** A pig in a thunderstorm stays a pig. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (isHerd(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBoard(VehicleEnterEvent event) {
        if (isHerd(event.getEntered())) {
            event.setCancelled(true);
        }
    }

    /** One died anyway (the void, /kill): nothing on the ground, and it comes back after a few minutes. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        String id = entity.getPersistentDataContainer().get(HERD, PersistentDataType.STRING);
        if (id == null) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        List<Herding> herds = worlds.get(entity.getWorld().getName());
        if (herds == null) {
            return;
        }
        int comeback = Bukkit.getCurrentTick() + settings.comebackTicks();
        for (Herding herding : herds) {
            if (herding.herd.id().equals(id)) {
                herding.members.remove(entity.getUniqueId());
                herding.comebackAt = Math.max(herding.comebackAt, comeback);
            }
        }
    }
}
