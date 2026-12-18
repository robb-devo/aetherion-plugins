package de.aetherion.items.world;

import de.aetherion.items.core.ItemKeys;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class MobZoneService implements Runnable {

    public static final int RADIUS = 40;
    public static final int TARGET = 14;
    public static final int BORDERLANDS_DEFAULT_RADIUS = 80;
    public static final int[] BORDERLANDS_RADII = {40, 60, 80, 110, 150};
    /** Y ≤ this inside Borderlands = Crypt (T4 only). */
    public static final int CRYPT_CEILING_Y = WildlifeLooks.CRYPT_CEILING_Y;
    /** Surface hostiles never spawn / linger above this Y in Borderlands. */
    public static final int SURFACE_MAX_Y = 75;
    /** Eldervale deep hostiles only at/below this Y. */
    public static final int ELDERVALE_CEILING_Y = 24;
    public static final int ELDERVALE_DEFAULT_RADIUS = 200;

    /**
     * Surface hostiles across the Borderlands disk.
     * Keep this lean — each mob also carries a TextDisplay HP label.
     */
    private static final double SURFACE_DENSITY = 0.00028;
    /**
     * Borderlands surface budget (was 16 to 36). A-43 (R-40): room for the full Vex band (14) plus a few more out in
     * the waste than before, so both feel alive. Fixed caps; every mob is non-persistent.
     */
    private static final int SURFACE_MIN = 24;
    private static final int SURFACE_MAX = 52;
    /** Crypt hostiles — own budget, never counted toward surface. */
    private static final double CRYPT_DENSITY = 0.00028;
    private static final int CRYPT_MIN = 8;
    private static final int CRYPT_MAX = 22;
    /** Eldervale deep pack — active when players are on the island. */
    private static final double ELDERVALE_DENSITY = 0.0012;
    private static final int ELDERVALE_MIN = 3;
    /**
     * 2026-12-06 (was 40, most of them put 4 to 22 blocks from a lone miner): company in the halls, not a horde.
     * 2026-12-09 (12, Robb: "in den minen sind definitiv ZU viele mobs. es ist ne mining area, keine 2ten
     * borderlands. teils mobs, ja. aber nicht so"): five on the whole isle, one at a time near a miner.
     */
    private static final int ELDERVALE_MAX = 5;
    /** No new miner where this many hostiles already stand within {@link #ELDERVALE_NEAR} blocks of a player. */
    private static final int ELDERVALE_NEAR_CAP = 1;
    private static final double ELDERVALE_NEAR = 32.0;
    /**
     * T1 mobs at most in the band around Vex (no-mob bubble out to {@link WildlifeLooks#VEX_BAND_RADIUS}). A-43,
     * R-40: before, 6 in a 32-block ring and only 12 % of rolls could land there, so the gate felt dead.
     */
    private static final int VEX_BAND_CAP = 14;
    /** Share of surface spawn rolls aimed straight into the Vex band while it is under its cap. */
    private static final double VEX_BAND_SHARE = 0.45;
    /**
     * Absolute no-mob bubble at Vex — spawn + walk-in forbidden. Vex's yard since 2026-12-09 (Robb: no monsters
     * where players arrive): {@link BorderlandsGround#YARD_RADIUS}, was 15.
     */
    private static final double VEX_TABOO_RADIUS = BorderlandsGround.YARD_RADIUS;
    private static final double VEX_TABOO_RADIUS_SQ = VEX_TABOO_RADIUS * VEX_TABOO_RADIUS;
    /** Edge grace: keep hostiles while a player is still on the Borderlands rim. */
    private static final double BORDERLANDS_PRESENCE_GRACE = 12.0;
    /**
     * A monster this close to a player (or hunting one) is in sight: the tidy rules (caps, height, dark spots, the
     * gate band, the disk's edge) leave it alone and only take monsters nobody sees. Robb 2026-12-15: "warum
     * despawnen einfach manchmal monster vor mir großflächig in den borderlands". Bodies are seen to 48 blocks.
     */
    private static final double IN_SIGHT = 64.0;
    private static final double IN_SIGHT_SQ = IN_SIGHT * IN_SIGHT;

    private static final Map<EntityType, Integer> MIX = new EnumMap<>(EntityType.class);
    private static final Map<EntityType, Integer> BORDERLANDS_MIX = new EnumMap<>(EntityType.class);
    private static final Map<EntityType, Integer> ELDERVALE_MIX = new EnumMap<>(EntityType.class);

    static {
        MIX.put(EntityType.ZOMBIE, 5);
        MIX.put(EntityType.SKELETON, 4);
        MIX.put(EntityType.SPIDER, 3);
        MIX.put(EntityType.CREEPER, 2);
        MIX.put(EntityType.ENDERMAN, 1);
        MIX.put(EntityType.HUSK, 3);
        MIX.put(EntityType.STRAY, 3);
        MIX.put(EntityType.DROWNED, 2);

        BORDERLANDS_MIX.put(EntityType.HUSK, 6);
        BORDERLANDS_MIX.put(EntityType.STRAY, 5);
        BORDERLANDS_MIX.put(EntityType.SKELETON, 4);
        BORDERLANDS_MIX.put(EntityType.ZOMBIE, 3);
        // Robb 2026-12-15: "kaum spinnen/krabben. mehr." (was 3; the Wall Crawler is the spider's body)
        BORDERLANDS_MIX.put(EntityType.SPIDER, 7);
        BORDERLANDS_MIX.put(EntityType.CREEPER, 2);
        BORDERLANDS_MIX.put(EntityType.WITCH, 2);
        BORDERLANDS_MIX.put(EntityType.PILLAGER, 2);
        BORDERLANDS_MIX.put(EntityType.VINDICATOR, 1);

        ELDERVALE_MIX.put(EntityType.ZOMBIE, 5);
        ELDERVALE_MIX.put(EntityType.SKELETON, 4);
        ELDERVALE_MIX.put(EntityType.HUSK, 3);
    }

    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, AnimalZone> zones = new ConcurrentHashMap<>();
    /** Same-tick cache so enforce/seed/countNearVex don't re-scan the whole disk. */
    private AnimalZone taggedCacheZone;
    private int taggedCacheTick = -1;
    private List<LivingEntity> taggedCache = List.of();

    public MobZoneService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "mob-zones.yml");
        load();
        ensureBorderlandsZone();
        ensureEldervaleZone();
        // Zone hostiles are disposable combat trash — never survive restarts as persistent entities.
        plugin.getServer().getScheduler().runTaskLater(plugin, this::purgeAllZoneHostiles, 40L);
        // AreaService boots after us — snap the combat disk to the marked Borderlands area.
        plugin.getServer().getScheduler().runTaskLater(plugin, this::syncBorderlandsToArea, 60L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this, 40L, 60L);
        // Between the big passes: a Borderlands monster lets go of a player on safe ground and never stays there.
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::leashBorderlands, 45L, 10L);
    }

    /**
     * Every half second, over the Borderlands monsters near players only: whoever hunts a player that reached Vex's
     * yard or the far side of the wall lets go, and a monster that stands there itself is walked back out of the
     * yard or, beyond the wall, removed (Robb 2026-12-09: "ausserhalb der mauer sollen keine monster sein oder
     * kommen").
     */
    private void leashBorderlands() {
        for (AnimalZone zone : zones.values()) {
            if (!isBorderlands(zone)) {
                continue;
            }
            World world = Bukkit.getWorld(zone.getWorldName());
            if (world == null || !BorderlandsGround.active(world)) {
                continue;
            }
            for (Player player : world.getPlayers()) {
                Location at = player.getLocation();
                double dx = at.getX() - zone.getX();
                double dz = at.getZ() - zone.getZ();
                double reach = zone.getRadius() + 48.0;
                if (dx * dx + dz * dz > reach * reach) {
                    continue;
                }
                for (Entity entity : world.getNearbyEntities(at, 40, 24, 40)) {
                    if (!(entity instanceof Mob mob) || !belongs(entity, zone.getId()) || !isManaged(entity)) {
                        continue;
                    }
                    boolean mustGo = BorderlandsGround.leash(mob);
                    // the NPCs' safe ground hurts: it walks out, never vanishes (Robb 2026-12-17)
                    if (SafeGroundWard.walkOut(mob)) {
                        continue;
                    }
                    SafeGroundWard.forget(mob.getUniqueId());
                    if (mustGo && BorderlandsGround.outside(mob.getLocation())) {
                        removeHostile(mob);   // beyond the wall: no monster there (Robb 2026-12-09)
                    }
                }
            }
        }
    }

    /** Borderlands combat disk must match the marked Area (TAB / map), not an old offset stub. */
    private void ensureBorderlandsZone() {
        consolidateBorderlandsZones();
        syncBorderlandsToArea();
    }

    /**
     * Pull the single Borderlands mob disk onto the live {@link AreaType#BORDERLANDS} marker
     * so hostiles exist everywhere the area is marked.
     */
    private void syncBorderlandsToArea() {
        if (!(plugin instanceof de.aetherion.items.AetherionItems items)) {
            return;
        }
        AreaService areas = items.getAreas();
        if (areas == null) {
            return;
        }
        List<AreaZone> marked = areas.zonesOf(AreaType.BORDERLANDS);
        if (marked.isEmpty()) {
            return;
        }
        AreaZone area = marked.get(0);
        int radius = Math.max(40, Math.min(320, area.getRadius()));
        AnimalZone current = null;
        for (AnimalZone zone : zones.values()) {
            if (isBorderlands(zone)) {
                current = zone;
                break;
            }
        }
        if (current != null
                && current.getWorldName().equalsIgnoreCase(area.getWorldName())
                && Math.abs(current.getX() - area.getX()) < 0.6
                && Math.abs(current.getZ() - area.getZ()) < 0.6
                && current.getRadius() == radius) {
            return;
        }
        UUID keepId = current != null
                ? current.getId()
                : UUID.fromString("a1b2c3d4-e5f6-4789-a012-3456789abcde");
        if (current != null) {
            removeMarker(current);
            despawnTagged(current);
            zones.remove(current.getId());
        }
        AnimalZone synced = new AnimalZone(
                keepId,
                area.getWorldName(),
                area.getX(),
                area.getY(),
                area.getZ(),
                radius,
                "borderlands"
        );
        zones.put(synced.getId(), synced);
        save();
        plugin.getLogger().info("Synced Borderlands mob zone to area marker ("
                + radius + "m @ " + String.format(Locale.ROOT, "%.1f,%.1f", area.getX(), area.getZ()) + ").");
    }

    /** Always keep one Eldervale deep disk (invalid YAML UUIDs used to drop it silently). */
    private void ensureEldervaleZone() {
        for (AnimalZone zone : zones.values()) {
            if (isEldervale(zone)) {
                return;
            }
        }
        AnimalZone zone = new AnimalZone(
                UUID.fromString("e1d3e7a1-e1de-4a1e-8e55-e1de00000002"),
                "world",
                47.5,
                89.5,
                563.5,
                ELDERVALE_DEFAULT_RADIUS,
                "eldervale"
        );
        zones.put(zone.getId(), zone);
        save();
        plugin.getLogger().info("Created default Eldervale deep mob zone (r="
                + ELDERVALE_DEFAULT_RADIUS + ", Y≤" + ELDERVALE_CEILING_Y + ").");
        World world = Bukkit.getWorld(zone.getWorldName());
        if (world != null) {
            seed(zone, 12, true);
        }
    }

    /** Keep a single Borderlands disk covering every placed marker. */
    private void consolidateBorderlandsZones() {
        List<AnimalZone> borderlands = new ArrayList<>();
        for (AnimalZone zone : zones.values()) {
            if (isBorderlands(zone)) {
                borderlands.add(zone);
            }
        }
        if (borderlands.size() <= 1) {
            return;
        }
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        double ySum = 0;
        String worldName = borderlands.get(0).getWorldName();
        for (AnimalZone zone : borderlands) {
            minX = Math.min(minX, zone.getX() - zone.getRadius());
            maxX = Math.max(maxX, zone.getX() + zone.getRadius());
            minZ = Math.min(minZ, zone.getZ() - zone.getRadius());
            maxZ = Math.max(maxZ, zone.getZ() + zone.getRadius());
            ySum += zone.getY();
            removeMarker(zone);
            despawnTagged(zone);
            zones.remove(zone.getId());
        }
        double cx = (minX + maxX) * 0.5;
        double cz = (minZ + maxZ) * 0.5;
        double cy = ySum / borderlands.size();
        double need = 0;
        for (AnimalZone zone : borderlands) {
            double dx = zone.getX() - cx;
            double dz = zone.getZ() - cz;
            need = Math.max(need, Math.sqrt(dx * dx + dz * dz) + zone.getRadius());
        }
        int radius = (int) Math.ceil(need);
        radius = Math.max(40, Math.min(320, radius));
        AnimalZone merged = new AnimalZone(
                UUID.fromString("a1b2c3d4-e5f6-4789-a012-3456789abcde"),
                worldName,
                cx,
                cy,
                cz,
                radius,
                "borderlands"
        );
        zones.put(merged.getId(), merged);
        save();
        plugin.getLogger().info("Consolidated " + borderlands.size()
                + " Borderlands zones into one (" + radius + "m @ "
                + String.format(Locale.ROOT, "%.1f,%.1f,%.1f", cx, cy, cz) + ").");
    }

    public ItemStack createAnchor() {
        ItemStack item = new ItemStack(Material.ROTTEN_FLESH);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§c§lMob Anchor");
            meta.setLore(List.of(
                    "§7DEV · populate a region with hostiles.",
                    "§7Radius §f" + RADIUS + " §7blocks.",
                    "§8Zombies, skeletons, spiders,",
                    "§8creepers and the occasional enderman.",
                    "",
                    "§eRight-click a block §7to place.",
                    "§eSneak + right-click §7to remove nearby."
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.mobAnchor(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createBorderlandsAnchor() {
        return createBorderlandsAnchor(BORDERLANDS_DEFAULT_RADIUS);
    }

    public ItemStack createBorderlandsAnchor(int radius) {
        int use = normalizeBorderlandsRadius(radius);
        ItemStack item = new ItemStack(Material.COARSE_DIRT);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6§lBorderlands Marker");
            meta.setLore(borderlandsLore(use));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.borderlandsAnchor(), PersistentDataType.BYTE, (byte) 1);
            meta.getPersistentDataContainer().set(ItemKeys.borderlandsRadius(), PersistentDataType.INTEGER, use);
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createEldervaleAnchor() {
        return createEldervaleAnchor(ELDERVALE_DEFAULT_RADIUS);
    }

    public ItemStack createEldervaleAnchor(int radius) {
        int use = Math.max(40, Math.min(250, radius));
        ItemStack item = new ItemStack(Material.DEEPSLATE_IRON_ORE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§b§lEldervale Deep Marker");
            meta.setLore(List.of(
                    "§7DEV · Eldervale deep hostiles.",
                    "§7Radius §f" + use + " §7blocks.",
                    "§8Spawns only at/below Y §f" + ELDERVALE_CEILING_Y + "§8.",
                    "§8Rotten Miner / Cave Scrapper / Dust Digger.",
                    "",
                    "§eRight-click a block §7to place.",
                    "§eSneak + right-click §7to remove nearby."
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.eldervaleMobAnchor(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isAnchor(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(ItemKeys.mobAnchor(), PersistentDataType.BYTE);
    }

    public boolean isBorderlandsAnchor(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(ItemKeys.borderlandsAnchor(), PersistentDataType.BYTE);
    }

    public boolean isEldervaleAnchor(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(ItemKeys.eldervaleMobAnchor(), PersistentDataType.BYTE);
    }

    public int borderlandsRadiusOf(ItemStack item) {
        if (!isBorderlandsAnchor(item)) {
            return BORDERLANDS_DEFAULT_RADIUS;
        }
        Integer stored = item.getItemMeta().getPersistentDataContainer().get(
                ItemKeys.borderlandsRadius(),
                PersistentDataType.INTEGER
        );
        return normalizeBorderlandsRadius(stored == null ? BORDERLANDS_DEFAULT_RADIUS : stored);
    }

    public int cycleBorderlandsRadius(ItemStack item) {
        if (!isBorderlandsAnchor(item) || !item.hasItemMeta()) {
            return BORDERLANDS_DEFAULT_RADIUS;
        }
        int current = borderlandsRadiusOf(item);
        int next = BORDERLANDS_RADII[0];
        for (int i = 0; i < BORDERLANDS_RADII.length; i++) {
            if (BORDERLANDS_RADII[i] == current) {
                next = BORDERLANDS_RADII[(i + 1) % BORDERLANDS_RADII.length];
                break;
            }
        }
        ItemMeta meta = item.getItemMeta();
        meta.setLore(borderlandsLore(next));
        meta.getPersistentDataContainer().set(ItemKeys.borderlandsRadius(), PersistentDataType.INTEGER, next);
        item.setItemMeta(meta);
        return next;
    }

    private static List<String> borderlandsLore(int radius) {
        return List.of(
                "§7DEV · Borderlands combat waste.",
                "§7Radius §f" + radius + " §7blocks.",
                "§8Husk / Stray / Skeleton mix + TAB name.",
                "",
                "§eRight-click a block §7to place.",
                "§eLeft-click §7to cycle radius.",
                "§eSneak + right-click §7to remove nearby."
        );
    }

    private static int normalizeBorderlandsRadius(int radius) {
        for (int option : BORDERLANDS_RADII) {
            if (option == radius) {
                return option;
            }
        }
        return BORDERLANDS_DEFAULT_RADIUS;
    }

    public AnimalZone place(Location location, Player player) {
        return place(location, player, RADIUS, null);
    }

    public AnimalZone placeBorderlands(Location location, Player player, int radius) {
        clearBorderlands();
        return place(location, player, normalizeBorderlandsRadius(radius), "borderlands");
    }

    public AnimalZone placeEldervale(Location location, Player player, int radius) {
        clearEldervale();
        return place(location, player, Math.max(40, Math.min(250, radius)), "eldervale");
    }

    /** Drop every Borderlands combat disk (markers + tagged mobs). */
    public void clearBorderlands() {
        List<AnimalZone> remove = new ArrayList<>();
        for (AnimalZone zone : zones.values()) {
            if (isBorderlands(zone)) {
                remove.add(zone);
            }
        }
        for (AnimalZone zone : remove) {
            removeMarker(zone);
            despawnTagged(zone);
            zones.remove(zone.getId());
        }
        if (!remove.isEmpty()) {
            save();
        }
    }

    public void clearEldervale() {
        List<AnimalZone> remove = new ArrayList<>();
        for (AnimalZone zone : zones.values()) {
            if (isEldervale(zone)) {
                remove.add(zone);
            }
        }
        for (AnimalZone zone : remove) {
            removeMarker(zone);
            despawnTagged(zone);
            zones.remove(zone.getId());
        }
        if (!remove.isEmpty()) {
            save();
        }
    }

    /**
     * True when a Borderlands zone of this world covers this column on this server. A zone of that profile that
     * lies somewhere else in a world of the same name does not count: mmo-i and mmo-m carry one, and round
     * bosscomplete took it for the land (the quiet place for vanilla particles was named there too).
     */
    public boolean borderlandsCovers(String worldName, double x, double z) {
        if (worldName == null) {
            return false;
        }
        for (AnimalZone zone : zones.values()) {
            if (!isBorderlands(zone) || !zone.getWorldName().equalsIgnoreCase(worldName)) {
                continue;
            }
            double dx = zone.getX() - x;
            double dz = zone.getZ() - z;
            double r = zone.getRadius();
            if (dx * dx + dz * dz <= r * r) {
                return true;
            }
        }
        return false;
    }

    /**
     * The Borderlands: the zone's disk, and inside it only the land of the ground table (the wall, the yard, the
     * field, the Crypt below). A disk cannot follow the wall: it reaches over the Colosseum and Southridge, where
     * nothing of the Borderlands may hold (its light, its sounds, its spawn rules, the name of the Crypt).
     */
    public boolean containsBorderlands(Location location) {
        if (location == null || location.getWorld() == null || BorderlandsGround.outside(location)) {
            return false;
        }
        for (AnimalZone zone : zones.values()) {
            if (!isBorderlands(zone)) {
                continue;
            }
            if (!zone.getWorldName().equals(location.getWorld().getName())) {
                continue;
            }
            // Horizontal disk — Crypt below the marker still counts as Borderlands.
            double dx = zone.getX() - location.getX();
            double dz = zone.getZ() - location.getZ();
            double r = zone.getRadius();
            if (dx * dx + dz * dz <= r * r) {
                return true;
            }
        }
        return false;
    }

    public boolean containsEldervale(Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        for (AnimalZone zone : zones.values()) {
            if (!isEldervale(zone)) {
                continue;
            }
            if (!zone.getWorldName().equals(location.getWorld().getName())) {
                continue;
            }
            double dx = zone.getX() - location.getX();
            double dz = zone.getZ() - location.getZ();
            double r = zone.getRadius();
            if (dx * dx + dz * dz <= r * r) {
                return true;
            }
        }
        return false;
    }

    /**
     * Profile of the zone this mob was spawned / claimed by ({@code borderlands}, {@code eldervale},
     * {@code ""} for a plain zone), or null when it isn't a zone mob (or the zone is gone).
     */
    public String zoneProfileOf(Entity entity) {
        if (entity == null) {
            return null;
        }
        String tagged = entity.getPersistentDataContainer().get(ItemKeys.zoneSpawn(), PersistentDataType.STRING);
        if (tagged == null) {
            return null;
        }
        try {
            AnimalZone zone = zones.get(UUID.fromString(tagged));
            if (zone == null) {
                return null;
            }
            return zone.getProfile() == null ? "" : zone.getProfile().toLowerCase(java.util.Locale.ROOT);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public boolean inCrypt(Location location) {
        return location != null
                && containsBorderlands(location)
                && location.getY() <= CRYPT_CEILING_Y;
    }

    public AnimalZone place(Location location, Player player, int radius, String profile) {
        if (location.getWorld() == null) {
            return null;
        }
        if (isDungeonWorld(location.getWorld())) {
            if (player != null) {
                player.sendMessage("§cMob zones stay out of dungeon worlds.");
            }
            return null;
        }
        boolean borderlands = profile != null && profile.equalsIgnoreCase("borderlands");
        boolean eldervale = profile != null && profile.equalsIgnoreCase("eldervale");
        if (!borderlands && !eldervale) {
            AnimalZone existing = nearest(location, 24);
            if (existing != null) {
                if (player != null) {
                    player.sendMessage("§cToo close to another mob zone. §7Sneak-click to remove first.");
                }
                return null;
            }
        }
        AnimalZone zone = new AnimalZone(
                UUID.randomUUID(),
                location.getWorld().getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                Math.max(8, radius),
                profile
        );
        spawnMarker(zone);
        zones.put(zone.getId(), zone);
        save();
        if (borderlands) {
            seed(zone, 12, false);
            seed(zone, 6, true);
        } else if (eldervale) {
            seed(zone, 10, true);
        } else {
            seed(zone, 8, false);
        }
        if (player != null) {
            player.playSound(location, Sound.ENTITY_ZOMBIE_AMBIENT, 0.6f, 0.8f);
            if (borderlands) {
                player.sendMessage("§6Borderlands set. §7One zone only · hostiles + TAB · §f" + zone.getRadius() + "m§7.");
            } else if (eldervale) {
                player.sendMessage("§bEldervale deep set. §7Y≤" + ELDERVALE_CEILING_Y
                        + " miners · §f" + zone.getRadius() + "m§7.");
            } else {
                player.sendMessage("§cMob zone set. §7Hostiles will keep this area lively.");
            }
        }
        return zone;
    }

    public boolean removeNearest(Location location, Player player) {
        AnimalZone zone = nearest(location, 100);
        if (zone == null) {
            if (player != null) {
                player.sendMessage("§cNo mob zone nearby.");
            }
            return false;
        }
        removeMarker(zone);
        despawnTagged(zone);
        zones.remove(zone.getId());
        save();
        if (player != null) {
            player.playSound(location, Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.8f, 0.7f);
            player.sendMessage("§eRemoved mob zone.");
        }
        return true;
    }

    @Override
    public void run() {
        syncBorderlandsToArea();
        for (AnimalZone zone : zones.values()) {
            World world = Bukkit.getWorld(zone.getWorldName());
            if (world == null || isDungeonWorld(world)) {
                continue;
            }
            if (!playersNearZone(zone, world)) {
                // Nobody in the Borderlands / Eldervale disk → no hostiles. Not a "few blocks away" purge.
                if (isBorderlands(zone) || isEldervale(zone)) {
                    despawnTagged(zone);
                }
                continue;
            }
            ensureMarker(zone);
            enforce(zone, world);
            Location center = zone.center(world);
            if (ShabbyMineGuard.inShabbyMine(center)) {
                continue;
            }
            if (isBorderlands(zone)) {
                int surfaceHave = countSurface(zone, world);
                int surfaceWant = surfaceTargetFor(zone);
                if (surfaceHave < surfaceWant) {
                    seed(zone, Math.min(6, surfaceWant - surfaceHave), false);
                }
                int cryptHave = countCrypt(zone, world);
                int cryptWant = cryptTargetFor(zone);
                if (cryptHave < cryptWant) {
                    seed(zone, Math.min(3, cryptWant - cryptHave), true);
                }
                continue;
            }
            if (isEldervale(zone)) {
                int have = countEldervaleDeep(zone, world);
                int want = eldervaleTargetFor(zone);
                if (have < want) {
                    seed(zone, Math.min(12, want - have), true);
                }
                continue;
            }
            int living = count(zone, world);
            int target = targetFor(zone);
            if (living >= target) {
                continue;
            }
            int need = Math.min(3, target - living);
            seed(zone, need, false);
        }
    }

    /** Despawn only when nobody is inside the combat disk (tiny rim grace, not +40). */
    private boolean playersNearZone(AnimalZone zone, World world) {
        Location center = zone.center(world);
        boolean horizontal = isBorderlands(zone) || isEldervale(zone);
        double reach = zone.getRadius() + (horizontal ? BORDERLANDS_PRESENCE_GRACE : 40);
        double reachSq = reach * reach;
        for (Player player : world.getPlayers()) {
            Location at = player.getLocation();
            double dx = at.getX() - center.getX();
            double dz = at.getZ() - center.getZ();
            double distSq = horizontal
                    ? dx * dx + dz * dz
                    : at.distanceSquared(center);
            if (distSq <= reachSq) {
                return true;
            }
            // Standing on the Borderlands land counts too, wherever the disk's rim lies: the whole zone was wiped
            // when a player stepped over the rim while the land went on.
            if (isBorderlands(zone) && BorderlandsGround.onLand(at) && BorderlandsGround.landHere(this)) {
                return true;
            }
        }
        return false;
    }

    /** See {@link #IN_SIGHT}: a player sees it, or it hunts one. */
    private static boolean inSight(LivingEntity living) {
        if (living instanceof Mob mob && mob.getTarget() instanceof Player) {
            return true;
        }
        Location at = living.getLocation();
        World world = at.getWorld();
        if (world == null) {
            return false;
        }
        for (Player player : world.getPlayers()) {
            if (player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (player.getLocation().distanceSquared(at) <= IN_SIGHT_SQ) {
                return true;
            }
        }
        return false;
    }

    private int targetFor(AnimalZone zone) {
        if (isBorderlands(zone)) {
            // Combined only for legacy callers — live tick uses surface/crypt separately.
            return surfaceTargetFor(zone) + cryptTargetFor(zone);
        }
        if (isEldervale(zone)) {
            return eldervaleTargetFor(zone);
        }
        int radius = Math.max(RADIUS, zone.getRadius());
        return Math.max(TARGET, radius / 3);
    }

    private int eldervaleTargetFor(AnimalZone zone) {
        int radius = Math.max(RADIUS, zone.getRadius());
        double area = Math.PI * (double) radius * (double) radius;
        int raw = (int) Math.round(area * ELDERVALE_DENSITY);
        return Math.min(ELDERVALE_MAX, Math.max(ELDERVALE_MIN, raw));
    }

    private int countEldervaleDeep(AnimalZone zone, World world) {
        int count = 0;
        for (LivingEntity entity : tagged(zone, world)) {
            if (entity.getLocation().getY() <= ELDERVALE_CEILING_Y) {
                count++;
            }
        }
        return count;
    }

    private boolean canClaimIntoBand(AnimalZone zone, LivingEntity living) {
        Location at = living.getLocation();
        World world = at.getWorld();
        if (world == null) {
            return false;
        }
        if (!isBorderlands(zone)) {
            return tagged(zone, world).size() < targetFor(zone);
        }
        boolean crypt = at.getY() <= CRYPT_CEILING_Y;
        int have = crypt ? countCrypt(zone, world) : countSurface(zone, world);
        int cap = crypt ? cryptTargetFor(zone) : surfaceTargetFor(zone);
        return have < cap;
    }

    /** Surface (Y > 55) budget from disk area — crypt never eats into this. */
    private int surfaceTargetFor(AnimalZone zone) {
        int radius = Math.max(RADIUS, zone.getRadius());
        double area = Math.PI * (double) radius * (double) radius;
        int raw = (int) Math.round(area * SURFACE_DENSITY);
        return Math.min(SURFACE_MAX, Math.max(SURFACE_MIN, raw));
    }

    /** Crypt (Y ≤ 55) own budget. */
    private int cryptTargetFor(AnimalZone zone) {
        int radius = Math.max(RADIUS, zone.getRadius());
        double area = Math.PI * (double) radius * (double) radius;
        int raw = (int) Math.round(area * CRYPT_DENSITY);
        return Math.min(CRYPT_MAX, Math.max(CRYPT_MIN, raw));
    }

    private boolean isBorderlands(AnimalZone zone) {
        String profile = zone.getProfile();
        return profile != null && profile.equalsIgnoreCase("borderlands");
    }

    private boolean isEldervale(AnimalZone zone) {
        String profile = zone.getProfile();
        return profile != null && profile.equalsIgnoreCase("eldervale");
    }

    private Map<EntityType, Integer> mixFor(AnimalZone zone) {
        if (isBorderlands(zone)) {
            return BORDERLANDS_MIX;
        }
        if (isEldervale(zone)) {
            return ELDERVALE_MIX;
        }
        return MIX;
    }

    private void seed(AnimalZone zone, int amount, boolean preferCrypt) {
        World world = Bukkit.getWorld(zone.getWorldName());
        if (world == null || isDungeonWorld(world) || amount <= 0) {
            return;
        }
        int spawned = 0;
        int attempts = 0;
        boolean borderlands = isBorderlands(zone);
        boolean eldervale = isEldervale(zone);
        int attemptBudget = amount * (borderlands || eldervale ? 22 : 14);
        while (spawned < amount && attempts < attemptBudget) {
            attempts++;
            Location spot = findSpot(zone, world, (borderlands && preferCrypt) || eldervale);
            if (spot == null) {
                continue;
            }
            if (ShabbyMineGuard.inShabbyMine(spot)) {
                continue;
            }
            if (BorderlandsRiteService.isMobSafeZone(spot)) {
                continue;
            }
            if (!borderlands && !eldervale && NaturalSpawnGuard.inTownArea(spot)) {
                // Towns and roads stay hostile-free, whatever zone someone dropped there.
                continue;
            }
            // Refuse wrong band so surface seed never fills crypt slots and vice versa.
            if (borderlands) {
                boolean cryptSpot = spot.getY() <= CRYPT_CEILING_Y;
                if (preferCrypt != cryptSpot) {
                    continue;
                }
            }
            if (eldervale && spot.getY() > ELDERVALE_CEILING_Y) {
                continue;
            }
            if (eldervale && eldervaleCrowded(world, spot)) {
                continue;
            }
            // the isle's own mix only: once its wishes were met, the wildlife pool put Sturdy endermen and creepers
            // into the mine (2026-12-06, Theo died to both)
            EntityType type = eldervale ? pickEldervale() : pickType(zone, world, preferCrypt);
            if (type == null) {
                type = WildlifeLooks.pickMob(world, spot);
            }
            if (type == null) {
                continue;
            }
            // A monster that wears a body of its own is unseen from its first tick (made so inside the spawn call,
            // before it is sent to anybody) and gets its body once its tier is rolled: the plain mob never shows.
            boolean bodied = MonsterLooks.wouldDress(type);
            Class<? extends org.bukkit.entity.Entity> kind = type.getEntityClass();
            org.bukkit.entity.Entity made = bodied && kind != null
                    ? world.spawn(spot, kind, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, e -> {
                        if (e instanceof LivingEntity hidden) {
                            MonsterLooks.prepare(hidden);
                        }
                    })
                    : world.spawnEntity(spot, type);
            if (!(made instanceof LivingEntity entity) || !made.isValid()) {
                continue;
            }
            decorate(entity, zone);
            if (borderlands) {
                WildlifeLooks.disableSunBurn(entity);
                WildlifeLooks.applyBorderlandsTier(entity, spot);
            } else if (eldervale) {
                WildlifeLooks.disableSunBurn(entity);
                WildlifeLooks.applyEldervaleMiner(entity);
            }
            if (bodied) {
                MonsterLooks.dressZone(entity, borderlands, eldervale);
            }
            spawned++;
        }
    }

    /** Zombie, skeleton or husk by the isle's weights. */
    private static EntityType pickEldervale() {
        int total = 0;
        for (int weight : ELDERVALE_MIX.values()) {
            total += weight;
        }
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (Map.Entry<EntityType, Integer> entry : ELDERVALE_MIX.entrySet()) {
            roll -= entry.getValue();
            if (roll < 0) {
                return entry.getKey();
            }
        }
        return EntityType.ZOMBIE;
    }

    /** True when a player near {@code spot} already has {@link #ELDERVALE_NEAR_CAP} hostiles around. */
    private static boolean eldervaleCrowded(World world, Location spot) {
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(spot) > ELDERVALE_NEAR * ELDERVALE_NEAR) {
                continue;
            }
            int near = 0;
            for (Entity entity : player.getNearbyEntities(ELDERVALE_NEAR, 12, ELDERVALE_NEAR)) {
                if (entity instanceof Monster && entity.isValid() && ++near >= ELDERVALE_NEAR_CAP) {
                    return true;
                }
            }
        }
        return false;
    }

    private int countSurface(AnimalZone zone, World world) {
        int count = 0;
        for (LivingEntity entity : tagged(zone, world)) {
            if (entity.getLocation().getY() > CRYPT_CEILING_Y) {
                count++;
            }
        }
        return count;
    }

    private int countCrypt(AnimalZone zone, World world) {
        int count = 0;
        for (LivingEntity entity : tagged(zone, world)) {
            if (entity.getLocation().getY() <= CRYPT_CEILING_Y) {
                count++;
            }
        }
        return count;
    }

    private EntityType pickType(AnimalZone zone, World world, boolean cryptBand) {
        Map<EntityType, Integer> mix = mixFor(zone);
        int mixTotal = 0;
        for (int weight : mix.values()) {
            mixTotal += Math.max(0, weight);
        }
        if (mixTotal <= 0) {
            return null;
        }
        int target = isBorderlands(zone)
                ? (cryptBand ? cryptTargetFor(zone) : surfaceTargetFor(zone))
                : targetFor(zone);
        List<LivingEntity> members = tagged(zone, world);
        List<EntityType> open = new ArrayList<>();
        for (Map.Entry<EntityType, Integer> entry : mix.entrySet()) {
            int want = isBorderlands(zone)
                    ? Math.max(1, (entry.getValue() * target) / mixTotal)
                    : entry.getValue();
            int have = 0;
            for (LivingEntity entity : members) {
                if (entity.getType() != entry.getKey()) {
                    continue;
                }
                if (isBorderlands(zone)) {
                    boolean inCrypt = entity.getLocation().getY() <= CRYPT_CEILING_Y;
                    if (inCrypt != cryptBand) {
                        continue;
                    }
                }
                have++;
            }
            if (have < want) {
                open.add(entry.getKey());
            }
        }
        if (open.isEmpty()) {
            return null;
        }
        return open.get(ThreadLocalRandom.current().nextInt(open.size()));
    }

    private int count(AnimalZone zone, World world) {
        return tagged(zone, world).size();
    }

    private void decorate(LivingEntity entity, AnimalZone zone) {
        // Monsters, not pets: despawn when far / unload / restart. Never write into world saves.
        entity.setRemoveWhenFarAway(true);
        entity.setPersistent(false);
        entity.setGlowing(false);
        tag(entity, zone.getId());
    }

    /** Wipe every zone-tagged hostile in loaded worlds (startup + empty-zone cleanup). */
    private void purgeAllZoneHostiles() {
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            if (isDungeonWorld(world)) {
                continue;
            }
            for (LivingEntity living : world.getLivingEntities()) {
                if (!(living instanceof Monster) || living instanceof Player) {
                    continue;
                }
                if (de.aetherion.core.AetherEntities.isSystemOwned(living)) {
                    continue;
                }
                String tagged = living.getPersistentDataContainer().get(
                        ItemKeys.zoneSpawn(), PersistentDataType.STRING);
                if (tagged == null || tagged.isBlank()) {
                    continue;
                }
                living.setPersistent(false);
                removeHostile(living);
                removed++;
            }
        }
        if (removed > 0) {
            plugin.getLogger().info("Purged " + removed + " leftover zone hostiles (non-persistent).");
        }
    }

    private void tag(LivingEntity entity, UUID zoneId) {
        entity.getPersistentDataContainer().set(
                ItemKeys.zoneSpawn(),
                PersistentDataType.STRING,
                zoneId.toString()
        );
    }

    private boolean belongs(Entity entity, UUID zoneId) {
        if (entity == null || !entity.isValid()) {
            return false;
        }
        String tagged = entity.getPersistentDataContainer().get(ItemKeys.zoneSpawn(), PersistentDataType.STRING);
        return zoneId.toString().equals(tagged);
    }

    private boolean isManaged(Entity entity) {
        if (!(entity instanceof Monster) || !entity.isValid()) {
            return false;
        }
        EntityType type = entity.getType();
        if (!MIX.containsKey(type) && !BORDERLANDS_MIX.containsKey(type) && !ELDERVALE_MIX.containsKey(type)) {
            return false;
        }
        // Never claim or cull BossEngine / pets / dungeon mobs / ore trolls / a lesson's own mobs.
        if (de.aetherion.core.AetherEntities.isSystemOwned(entity) || WildlifeLooks.isLessonMob(entity)) {
            return false;
        }
        if (de.aetherion.items.mining.OreTrollListener.isOreTroll(entity)) {
            return false;
        }
        return true;
    }

    private List<LivingEntity> tagged(AnimalZone zone, World world) {
        int tick = Bukkit.getCurrentTick();
        if (taggedCacheZone == zone && taggedCacheTick == tick && taggedCache != null) {
            return taggedCache;
        }
        List<LivingEntity> found = new ArrayList<>();
        Location center = zone.center(world);
        if (center == null) {
            taggedCacheZone = zone;
            taggedCacheTick = tick;
            taggedCache = found;
            return found;
        }
        double scan = zone.getRadius() + 8;
        // Eldervale deep miners sit far below the surface marker — need full column scan.
        // Borderlands: surface band only for the fat scan (crypt counted separately where needed).
        double scanY = isEldervale(zone) ? 320.0 : (isBorderlands(zone) ? 96.0 : 24.0);
        for (Entity entity : world.getNearbyEntities(center, scan, scanY, scan)) {
            if (entity instanceof LivingEntity living
                    && isManaged(living)
                    && belongs(living, zone.getId())) {
                found.add(living);
            }
        }
        taggedCacheZone = zone;
        taggedCacheTick = tick;
        taggedCache = found;
        return found;
    }

    private void enforce(AnimalZone zone, World world) {
        Location center = zone.center(world);
        List<LivingEntity> members = tagged(zone, world);
        // Borderlands: never vacuum the whole disk — seeded tags only. Claim scans of r=250×Y320 murdered TPS.
        boolean borderlands = isBorderlands(zone);
        if (!borderlands) {
            double claimRadius = zone.getRadius() + 8;
            double claimY = isEldervale(zone) ? 48.0 : 24.0;
            for (Entity entity : world.getNearbyEntities(center, claimRadius, claimY, claimRadius)) {
                if (!isManaged(entity) || belongs(entity, zone.getId())) {
                    continue;
                }
                LivingEntity living = (LivingEntity) entity;
                if (de.aetherion.core.AetherEntities.isSystemOwned(living)) {
                    continue;
                }
                Location claimAt = living.getLocation();
                if (canClaimIntoBand(zone, living) && !BorderlandsRiteService.isMobSafeZone(claimAt)) {
                    tag(living, zone.getId());
                    living.setRemoveWhenFarAway(true);
                    living.setPersistent(false);
                    living.setGlowing(false);
                    members.add(living);
                } else if (!BorderlandsRiteService.isMobSafeZone(claimAt)) {
                    removeHostile(living);
                } else {
                    removeHostile(living);
                }
            }
        } else {
            // Kill untagged hostiles near players only (cheap), so the disk doesn't double-fill from vanilla.
            for (Player player : world.getPlayers()) {
                Location at = player.getLocation();
                double dx = at.getX() - center.getX();
                double dz = at.getZ() - center.getZ();
                double reach = zone.getRadius() + BORDERLANDS_PRESENCE_GRACE;
                if (dx * dx + dz * dz > reach * reach) {
                    continue;
                }
                for (Entity entity : world.getNearbyEntities(at, 28, 20, 28)) {
                    if (!isManaged(entity) || belongs(entity, zone.getId())) {
                        continue;
                    }
                    if (de.aetherion.core.AetherEntities.isSystemOwned(entity)) {
                        continue;
                    }
                    if (BorderlandsRiteService.isMobSafeZone(entity.getLocation())) {
                        continue;
                    }
                    removeHostile((LivingEntity) entity);
                }
            }
        }
        members.removeIf(de.aetherion.core.AetherEntities::isSystemOwned);
        // Keep the Rite Warden bubble clear — despawn tagged hostiles that wander in.
        members.removeIf(living -> {
            if (!BorderlandsRiteService.isMobSafeZone(living.getLocation())) {
                return false;
            }
            if (living instanceof Mob mob && SafeGroundWard.walkOut(mob)) {
                return false;   // the ring hurts: it walks out of it
            }
            if (!de.aetherion.core.AetherEntities.isSystemOwned(living)) {
                removeHostile(living);
            }
            return true;
        });
        boolean eldervale = isEldervale(zone);
        if (borderlands) {
            // Outside the wall no monster stays, whatever brought it there.
            members.removeIf(living -> {
                if (!living.isValid() || !BorderlandsGround.outside(living.getLocation())) {
                    return false;
                }
                removeHostile(living);
                return true;
            });
            for (LivingEntity living : members) {
                if (living.isValid() && living.isGlowing()) {
                    living.setGlowing(false);
                }
            }
            trimBand(members, zone, world, false, surfaceTargetFor(zone));
            trimBand(members, zone, world, true, cryptTargetFor(zone));
            clearVexTaboo(members, zone, world);
            trimVexRing(members, zone, world);
            // Heavy reshuffles only every other enforce (~6s) — not every tick.
            if ((System.currentTimeMillis() / 1000L) % 2L == 0L) {
                spreadSurfaceAcrossDisk(members, zone, world);
                unclumpDarkSurface(members, zone, world);
            }
            cullAboveSurfaceMax(members);
        } else if (eldervale) {
            trimEldervale(members, zone, world);
        } else {
            members.sort((a, b) -> Double.compare(
                    b.getLocation().distanceSquared(zone.center(world)),
                    a.getLocation().distanceSquared(zone.center(world))
            ));
            int target = targetFor(zone);
            while (members.size() > target) {
                LivingEntity extra = members.remove(0);
                if (de.aetherion.core.AetherEntities.isSystemOwned(extra)) {
                    continue;
                }
                removeHostile(extra);
            }
        }
        double maxDistSq = (zone.getRadius() + 6) * (zone.getRadius() + 6);
        for (LivingEntity living : members) {
            if (!living.isValid()) {
                continue;
            }
            Location at = living.getLocation();
            double dx = at.getX() - center.getX();
            double dz = at.getZ() - center.getZ();
            double distSq = borderlands || eldervale ? dx * dx + dz * dz : at.distanceSquared(center);
            if (distSq <= maxDistSq) {
                // Wrong lane tier → retag in place (T1 to altar, T2/T3 past it). Don't delete.
                if (borderlands && mismatchedTier(living, at)) {
                    WildlifeLooks.applyBorderlandsTier(living, at);
                    if (MonsterLooks.worn(living) != null) {
                        MonsterLooks.dressZone(living, true, false);    // its new tier may wear another body
                    }
                }
                if (eldervale && at.getY() > ELDERVALE_CEILING_Y) {
                    removeHostile(living);
                }
                continue;
            }
            if (borderlands && inSight(living)) {
                continue;     // past the disk's rim but in a fight: the wall rule and the leash still hold it
            }
            Location spot = findSpot(zone, world, eldervale || at.getY() <= CRYPT_CEILING_Y);
            living.teleport(spot == null ? center.clone().add(0.5, 1, 0.5) : spot);
        }
    }

    private void trimEldervale(List<LivingEntity> members, AnimalZone zone, World world) {
        Location center = zone.center(world);
        List<LivingEntity> deep = new ArrayList<>();
        for (LivingEntity living : List.copyOf(members)) {
            if (!living.isValid()) {
                members.remove(living);
                continue;
            }
            if (living.getLocation().getY() > ELDERVALE_CEILING_Y) {
                if (!de.aetherion.core.AetherEntities.isSystemOwned(living)) {
                    removeHostile(living);
                }
                members.remove(living);
                continue;
            }
            deep.add(living);
        }
        deep.sort((a, b) -> Double.compare(
                horizontalDistSq(b.getLocation(), center),
                horizontalDistSq(a.getLocation(), center)
        ));
        int cap = eldervaleTargetFor(zone);
        while (deep.size() > cap) {
            LivingEntity extra = deep.remove(0);
            members.remove(extra);
            if (!de.aetherion.core.AetherEntities.isSystemOwned(extra)) {
                removeHostile(extra);
            }
        }
    }

    private static double horizontalDistSq(Location at, Location center) {
        double dx = at.getX() - center.getX();
        double dz = at.getZ() - center.getZ();
        return dx * dx + dz * dz;
    }

    /** Cap one height band without letting crypt steal surface slots (or reverse). */
    private void trimBand(
            List<LivingEntity> members,
            AnimalZone zone,
            World world,
            boolean crypt,
            int cap
    ) {
        Location center = zone.center(world);
        List<LivingEntity> band = new ArrayList<>();
        for (LivingEntity living : members) {
            if (!living.isValid()) {
                continue;
            }
            boolean inCrypt = living.getLocation().getY() <= CRYPT_CEILING_Y;
            if (inCrypt == crypt) {
                band.add(living);
            }
        }
        band.sort((a, b) -> Double.compare(
                b.getLocation().distanceSquared(center),
                a.getLocation().distanceSquared(center)
        ));
        // Over the cap: only monsters nobody sees go; in sight the cap waits until they are out of sight.
        int over = band.size() - cap;
        for (LivingEntity extra : List.copyOf(band)) {
            if (over <= 0) {
                break;
            }
            if (de.aetherion.core.AetherEntities.isSystemOwned(extra) || inSight(extra)) {
                continue;
            }
            band.remove(extra);
            members.remove(extra);
            removeHostile(extra);
            over--;
        }
    }

    /**
     * T1 band around Vex (bubble to 75 blocks): spawn rules stay T1 + cap.
     * Wander-in T2/T3 and extras past the cap are pushed out past the band.
     */
    private void trimVexRing(List<LivingEntity> members, AnimalZone zone, World world) {
        List<LivingEntity> ringT1 = new ArrayList<>();
        for (LivingEntity living : List.copyOf(members)) {
            if (!living.isValid()) {
                continue;
            }
            Location at = living.getLocation();
            if (at.getY() <= CRYPT_CEILING_Y) {
                continue;
            }
            if (WildlifeLooks.nearVex(at, VEX_TABOO_RADIUS_SQ)) {
                continue;
            }
            if (!WildlifeLooks.nearVexBand(at)) {
                continue;
            }
            byte tier = WildlifeLooks.tierOf(living);
            if (tier != WildlifeLooks.TIER_NORMAL) {
                if (inSight(living)) {
                    continue;     // it followed a player in: it goes once nobody sees it
                }
                members.remove(living);
                if (!de.aetherion.core.AetherEntities.isSystemOwned(living)) {
                    if (!WildlifeLooks.ejectFromVexRadius(living, WildlifeLooks.VEX_BAND_RADIUS)) {
                        removeHostile(living);
                    }
                }
                continue;
            }
            ringT1.add(living);
        }
        // the ones in sight stay where they are; only unseen extras are pushed out
        int over = ringT1.size() - VEX_BAND_CAP;
        ringT1.removeIf(MobZoneService::inSight);
        while (over > 0 && !ringT1.isEmpty()) {
            over--;
            LivingEntity extra = ringT1.remove(ringT1.size() - 1);
            members.remove(extra);
            if (!de.aetherion.core.AetherEntities.isSystemOwned(extra)) {
                // Excess T1: push outward past the ring instead of deleting.
                if (!WildlifeLooks.ejectFromVexRadius(extra, WildlifeLooks.VEX_BAND_RADIUS)) {
                    removeHostile(extra);
                }
            }
        }
    }

    private static boolean mismatchedTier(LivingEntity living, Location at) {
        byte tier = WildlifeLooks.tierOf(living);
        double y = at.getY();
        if (y <= CRYPT_CEILING_Y) {
            return tier != WildlifeLooks.TIER_CRYPT;
        }
        // Crypt trash on surface is always wrong.
        if (tier == WildlifeLooks.TIER_CRYPT) {
            return true;
        }
        // Vex → vial altar: T1 only. Altar → Seraphine: T2/T3 only.
        if (WildlifeLooks.isBorderlandsT1Surface(at)) {
            return tier != WildlifeLooks.TIER_NORMAL;
        }
        return tier != WildlifeLooks.TIER_STURDY && tier != WildlifeLooks.TIER_BRUTE;
    }

    /** Absolute no-mob bubble at Vex — push out tagged members only (no full-world scan). */
    private void clearVexTaboo(List<LivingEntity> members, AnimalZone zone, World world) {
        for (LivingEntity living : List.copyOf(members)) {
            if (!living.isValid() || de.aetherion.core.AetherEntities.isSystemOwned(living)) {
                continue;
            }
            Location at = living.getLocation();
            if (at.getY() <= CRYPT_CEILING_Y) {
                continue;
            }
            if (!WildlifeLooks.nearVex(at, VEX_TABOO_RADIUS_SQ)) {
                continue;
            }
            // the yard hurts: it walks out (no teleport, no vanishing; Robb 2026-12-17)
            if (living instanceof Mob mob) {
                SafeGroundWard.walkOut(mob);
            }
        }
    }

    private static void removeHostile(LivingEntity living) {
        if (living == null) {
            return;
        }
        WildlifeLooks.discard(living);
        living.remove();
    }

    /** Pull surface packs out of dark pockets onto open sky. */
    private void unclumpDarkSurface(List<LivingEntity> members, AnimalZone zone, World world) {
        int moved = 0;
        for (LivingEntity living : List.copyOf(members)) {
            if (moved >= 8 || !living.isValid() || de.aetherion.core.AetherEntities.isSystemOwned(living)
                    || inSight(living)) {
                continue;
            }
            Location at = living.getLocation();
            if (at.getY() <= CRYPT_CEILING_Y) {
                continue;
            }
            if (at.getBlock().getLightFromSky() >= 12) {
                continue;
            }
            Location spot = findSpot(zone, world, false);
            if (spot == null) {
                continue;
            }
            living.teleport(spot);
            if (living instanceof Mob mob) {
                mob.setTarget(null);
            }
            moved++;
        }
    }

    /** Despawn surface hostiles parked above the Borderlands height cap. */
    private void cullAboveSurfaceMax(List<LivingEntity> members) {
        for (LivingEntity living : List.copyOf(members)) {
            if (!living.isValid() || de.aetherion.core.AetherEntities.isSystemOwned(living) || inSight(living)) {
                continue;     // a spider up a rock next to a player is part of the fight, not a parked mob
            }
            double y = living.getLocation().getY();
            if (y > SURFACE_MAX_Y) {
                removeHostile(living);
                members.remove(living);
            }
        }
    }

    private void despawnTagged(AnimalZone zone) {
        World world = Bukkit.getWorld(zone.getWorldName());
        if (world == null) {
            return;
        }
        for (LivingEntity entity : tagged(zone, world)) {
            removeHostile(entity);
        }
        // Stray HP labels that detached during teleports / culls.
        WildlifeLooks.purgeOrphanLabels(world);
    }

    public void revealToLater(Player player) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> revealTo(player), 15L);
    }

    public void revealTo(Player player) {
        if (player == null) {
            return;
        }
        for (AnimalZone zone : zones.values()) {
            if (zone.getMarkerId() == null) {
                continue;
            }
            Entity entity = Bukkit.getEntity(zone.getMarkerId());
            if (entity != null && entity.isValid()) {
                StaffVisibility.apply(plugin, player, entity);
            }
        }
    }

    private Location findSpot(AnimalZone zone, World world, boolean preferCrypt) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location center = zone.center(world);
        boolean borderlands = isBorderlands(zone);
        boolean eldervale = isEldervale(zone);
        double reach = zone.getRadius();
        double reachSq = reach * reach;
        int vexHave = borderlands && !preferCrypt ? countNearVex(zone, world) : 0;
        int tries = borderlands || eldervale ? 40 : 24;
        double playerClearSq = eldervale ? 100.0 : borderlands ? 9.0 : 36.0; // 10m on the isle, 3m, 6m
        double crowdRadius = borderlands || eldervale ? 4.5 : 4.0;
        for (int i = 0; i < tries; i++) {
            Location anchor;
            double dist;
            if (eldervale) {
                // Prefer columns near players who are already deep-mining.
                List<Player> deep = new ArrayList<>();
                for (Player player : world.getPlayers()) {
                    if (player.getWorld() != world) {
                        continue;
                    }
                    Location at = player.getLocation();
                    double pdx = at.getX() - center.getX();
                    double pdz = at.getZ() - center.getZ();
                    if (pdx * pdx + pdz * pdz > reachSq) {
                        continue;
                    }
                    if (at.getY() <= ELDERVALE_CEILING_Y + 8) {
                        deep.add(player);
                    }
                }
                if (!deep.isEmpty() && random.nextDouble() < 0.7) {
                    anchor = deep.get(random.nextInt(deep.size())).getLocation();
                    dist = 11 + random.nextDouble() * 15;
                } else {
                    anchor = center;
                    dist = 8 + random.nextDouble() * Math.max(10, zone.getRadius() - 8);
                }
            } else if (borderlands && !preferCrypt) {
                // A share goes straight into the T1 band around Vex while it has room (A-43); the rest is
                // area-uniform across the whole disk (sqrt), never player-anchored.
                Location band = vexHave < VEX_BAND_CAP && random.nextDouble() < VEX_BAND_SHARE
                        ? WildlifeLooks.vexBandPoint(world, VEX_TABOO_RADIUS + 1.0, WildlifeLooks.VEX_BAND_RADIUS)
                        : null;
                if (band != null) {
                    anchor = band;
                    dist = 0.0;
                } else {
                    anchor = center;
                    dist = Math.max(12.0, reach * Math.sqrt(random.nextDouble()));
                }
            } else if (borderlands && preferCrypt) {
                // Crypt: random disk samples, search downward — not player-anchored.
                anchor = center;
                dist = 8 + random.nextDouble() * Math.max(10, zone.getRadius() - 8);
            } else {
                List<Player> nearby = new ArrayList<>();
                for (Player player : world.getPlayers()) {
                    if (player.getWorld() != world) {
                        continue;
                    }
                    Location at = player.getLocation();
                    double pdx = at.getX() - center.getX();
                    double pdz = at.getZ() - center.getZ();
                    if (pdx * pdx + pdz * pdz <= reachSq) {
                        nearby.add(player);
                    }
                }
                if (!nearby.isEmpty()) {
                    anchor = nearby.get(random.nextInt(nearby.size())).getLocation();
                    dist = 8 + random.nextDouble() * 28;
                } else {
                    anchor = center;
                    dist = 6 + random.nextDouble() * Math.max(8, zone.getRadius() - 8);
                }
            }
            double angle = random.nextDouble() * Math.PI * 2;
            int x = anchor.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            int z = anchor.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
            double dx = x + 0.5 - center.getX();
            double dz = z + 0.5 - center.getZ();
            if (dx * dx + dz * dz > reachSq) {
                continue;
            }
            // only inside the wall, a few blocks off it (the disk also covers meadows, the shore and the road)
            if (borderlands && !BorderlandsGround.spawnable(world, x, z, preferCrypt)) {
                continue;
            }
            world.getChunkAt(x >> 4, z >> 4);
            Location ground;
            if (eldervale) {
                int originY = Math.min(center.getBlockY(), ELDERVALE_CEILING_Y - 2);
                ground = standOnEldervaleDeep(world, x, originY, z);
            } else if (preferCrypt && borderlands) {
                int originY = Math.min(center.getBlockY(), CRYPT_CEILING_Y - 2);
                ground = standOnCrypt(world, x, originY, z);
            } else if (borderlands) {
                // Top of world column only — never drop into dark caves / tree shade pockets.
                ground = standOnSurface(world, x, z, true);
            } else {
                ground = standOn(world, x, anchor.getBlockY(), z);
            }
            if (ground == null) {
                continue;
            }
            if (eldervale) {
                if (ground.getY() > ELDERVALE_CEILING_Y) {
                    continue;
                }
            } else if (borderlands) {
                if (preferCrypt && ground.getY() > CRYPT_CEILING_Y) {
                    continue;
                }
                if (!preferCrypt && ground.getY() <= CRYPT_CEILING_Y) {
                    continue;
                }
                if (!preferCrypt && ground.getY() > SURFACE_MAX_Y) {
                    continue;
                }
                // Absolute taboo at Vex — never spawn in the 15m bubble.
                if (!preferCrypt && WildlifeLooks.nearVex(ground, VEX_TABOO_RADIUS_SQ)) {
                    continue;
                }
                // T1 band beyond the bubble: capped, and never on the Capital side of the gate.
                if (!preferCrypt && WildlifeLooks.nearVexBand(ground)) {
                    if (vexHave >= VEX_BAND_CAP || WildlifeLooks.behindVexGate(ground)) {
                        continue;
                    }
                }
            }
            if (playerTooClose(world, ground, playerClearSq)) {
                continue;
            }
            if (BorderlandsRiteService.isMobSafeZone(ground)) {
                continue;
            }
            boolean crowded = false;
            for (Entity nearbyEntity : world.getNearbyEntities(ground, crowdRadius, 3, crowdRadius)) {
                if (nearbyEntity instanceof Monster) {
                    crowded = true;
                    break;
                }
            }
            if (!crowded) {
                return ground;
            }
        }
        return null;
    }

    private int countNearVex(AnimalZone zone, World world) {
        int count = 0;
        for (LivingEntity entity : tagged(zone, world)) {
            Location at = entity.getLocation();
            if (at.getY() <= CRYPT_CEILING_Y) {
                continue;
            }
            if (WildlifeLooks.nearVex(at, VEX_TABOO_RADIUS_SQ)) {
                continue;
            }
            if (WildlifeLooks.nearVexBand(at)) {
                count++;
            }
        }
        return count;
    }

    private Location standOnSurface(World world, int x, int z, boolean requireBrightSky) {
        int top = world.getHighestBlockYAt(x, z, org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (top <= CRYPT_CEILING_Y || top > SURFACE_MAX_Y) {
            return null;
        }
        Location ground = standAt(world, x, top, z);
        if (ground == null || ground.getY() <= CRYPT_CEILING_Y || ground.getY() > SURFACE_MAX_Y) {
            return null;
        }
        // Always demand open sky for Borderlands surface — dark priority is banned.
        int minSky = requireBrightSky ? 13 : 12;
        int sky = Math.max(
                ground.getBlock().getLightFromSky(),
                ground.clone().add(0, 1, 0).getBlock().getLightFromSky());
        if (sky < minSky) {
            return null;
        }
        return ground;
    }

    /**
     * Push excess gate packs into the outer Borderlands disk so the entrance stays thin
     * and the rest of the waste actually has fights.
     */
    private void spreadSurfaceAcrossDisk(List<LivingEntity> members, AnimalZone zone, World world) {
        List<LivingEntity> atGate = new ArrayList<>();
        List<LivingEntity> outer = new ArrayList<>();
        for (LivingEntity living : members) {
            if (!living.isValid()) {
                continue;
            }
            Location at = living.getLocation();
            if (at.getY() <= CRYPT_CEILING_Y) {
                continue;
            }
            if (WildlifeLooks.nearVex(at, VEX_TABOO_RADIUS_SQ)) {
                continue;
            }
            if (WildlifeLooks.nearVexBand(at)) {
                atGate.add(living);
            } else {
                outer.add(living);
            }
        }
        // Bleed the gate down to the soft cap with the monsters nobody sees; one in sight is never moved away.
        int over = atGate.size() - VEX_BAND_CAP;
        atGate.removeIf(MobZoneService::inSight);
        int moved = 0;
        while (over > 0 && !atGate.isEmpty() && moved < 48) {
            LivingEntity living = atGate.remove(atGate.size() - 1);
            Location spot = findOuterSurfaceSpot(zone, world);
            if (spot == null) {
                break;
            }
            living.teleport(spot);
            if (living instanceof Mob mob) {
                mob.setTarget(null);
            }
            over--;
            moved++;
        }
    }

    /** Spawn/teleport helper that must land outside the Vex starter ring. */
    private Location findOuterSurfaceSpot(AnimalZone zone, World world) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location center = zone.center(world);
        double reach = zone.getRadius();
        double reachSq = reach * reach;
        for (int i = 0; i < 48; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            // Area-uniform from zone center; reject near Vex below filters the gate.
            double dist = Math.max(16.0, reach * Math.sqrt(random.nextDouble()));
            if (dist > reach) {
                dist = reach - 2.0;
            }
            int x = center.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            int z = center.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
            double dx = x + 0.5 - center.getX();
            double dz = z + 0.5 - center.getZ();
            if (dx * dx + dz * dz > reachSq) {
                continue;
            }
            // only inside the wall, a few blocks off it (the disk also covers meadows, the shore and the road)
            if (!BorderlandsGround.spawnable(world, x, z, false)) {
                continue;
            }
            world.getChunkAt(x >> 4, z >> 4);
            // Outer waste also demands open sky — no dark cave camping.
            Location ground = standOnSurface(world, x, z, true);
            if (ground == null) {
                continue;
            }
            if (ground.getY() <= CRYPT_CEILING_Y || ground.getY() > SURFACE_MAX_Y) {
                continue;
            }
            if (WildlifeLooks.nearVexBand(ground) || WildlifeLooks.nearVex(ground, VEX_TABOO_RADIUS_SQ)) {
                continue;
            }
            if (BorderlandsRiteService.isMobSafeZone(ground)) {
                continue;
            }
            if (playerTooClose(world, ground, 9.0)) {
                continue;
            }
            boolean crowded = false;
            for (Entity nearbyEntity : world.getNearbyEntities(ground, 5.0, 3, 5.0)) {
                if (nearbyEntity instanceof Monster) {
                    crowded = true;
                    break;
                }
            }
            if (!crowded) {
                return ground;
            }
        }
        return null;
    }

    private boolean playerTooClose(World world, Location ground, double clearSq) {
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(ground) <= clearSq) {
                return true;
            }
        }
        return false;
    }

    private Location standOn(World world, int x, int originY, int z) {
        for (int y = originY + 4; y >= originY - 8; y--) {
            Location ground = standAt(world, x, y, z);
            if (ground != null) {
                return ground;
            }
        }
        return null;
    }

    /** Search deeper for Eldervale miners (Y ≤ 24). */
    private Location standOnEldervaleDeep(World world, int x, int originY, int z) {
        int start = Math.min(Math.max(originY + 4, ELDERVALE_CEILING_Y), ELDERVALE_CEILING_Y);
        int minY = Math.max(world.getMinHeight() + 2, ELDERVALE_CEILING_Y - 64);
        for (int y = start; y >= minY; y--) {
            Location ground = standAt(world, x, y, z);
            if (ground != null && ground.getY() <= ELDERVALE_CEILING_Y) {
                return ground;
            }
        }
        return null;
    }

    /** Search deeper for Crypt floor (Y ≤ 55). */
    private Location standOnCrypt(World world, int x, int originY, int z) {
        int start = Math.min(originY + 2, CRYPT_CEILING_Y);
        int minY = Math.max(world.getMinHeight() + 2, CRYPT_CEILING_Y - 40);
        for (int y = start; y >= minY; y--) {
            Location ground = standAt(world, x, y, z);
            if (ground != null && ground.getY() <= CRYPT_CEILING_Y) {
                return ground;
            }
        }
        return null;
    }

    private Location standAt(World world, int x, int y, int z) {
        Block block = world.getBlockAt(x, y, z);
        Block above = block.getRelative(0, 1, 0);
        Block head = block.getRelative(0, 2, 0);
        if (!block.getType().isSolid() || block.isLiquid()) {
            return null;
        }
        if (block.getType() == Material.OAK_LEAVES
                || block.getType().name().endsWith("_LEAVES")
                || block.getType() == Material.BARRIER) {
            return null;
        }
        if (!above.getType().isAir() || !head.getType().isAir()) {
            return null;
        }
        if (above.isLiquid() || head.isLiquid()) {
            return null;
        }
        return new Location(world, x + 0.5, y + 1.0, z + 0.5);
    }

    private boolean isDungeonWorld(World world) {
        String name = world.getName().toLowerCase(Locale.ROOT);
        return name.startsWith("aedun_")
                || name.startsWith("ae_dun")
                || name.equals("aether_test")
                || name.startsWith("aether_test_");
    }

    private AnimalZone nearest(Location location, double max) {
        AnimalZone best = null;
        double bestDist = max * max;
        for (AnimalZone zone : zones.values()) {
            if (!zone.getWorldName().equals(location.getWorld().getName())) {
                continue;
            }
            double dx = zone.getX() - location.getX();
            double dy = zone.getY() - location.getY();
            double dz = zone.getZ() - location.getZ();
            double dist = dx * dx + dy * dy + dz * dz;
            if (dist <= bestDist) {
                bestDist = dist;
                best = zone;
            }
        }
        return best;
    }

    private void spawnMarker(AnimalZone zone) {
        World world = Bukkit.getWorld(zone.getWorldName());
        if (world == null) {
            return;
        }
        Location at = zone.center(world).add(0, 0.2, 0);
        ArmorStand stand = world.spawn(at, ArmorStand.class, spawned -> {
            spawned.setInvisible(true);
            spawned.setMarker(true);
            spawned.setGravity(false);
            spawned.setInvulnerable(true);
            spawned.setSmall(true);
            String label = isBorderlands(zone)
                    ? "§6Borderlands §8(" + zone.getRadius() + "m)"
                    : isEldervale(zone)
                    ? "§bEldervale Deep §8(" + zone.getRadius() + "m · Y≤" + ELDERVALE_CEILING_Y + ")"
                    : "§cMob Zone §8(" + zone.getRadius() + "m)";
            spawned.setCustomName(label);
            spawned.setCustomNameVisible(true);
            spawned.setPersistent(true);
            spawned.setRemoveWhenFarAway(false);
            spawned.setVisibleByDefault(false);
            spawned.getPersistentDataContainer().set(
                    ItemKeys.mobZone(),
                    PersistentDataType.STRING,
                    zone.getId().toString()
            );
        });
        zone.setMarkerId(stand.getUniqueId());
        StaffVisibility.apply(plugin, stand);
    }

    private void ensureMarker(AnimalZone zone) {
        World world = Bukkit.getWorld(zone.getWorldName());
        if (world == null) {
            return;
        }
        Location centre = zone.center(world);
        if (!ZoneMarkers.ready(centre)) {
            return;
        }
        ArmorStand stand = ZoneMarkers.keepOne(centre, ItemKeys.mobZone(), zone.getId().toString(), zone.getMarkerId());
        if (stand != null) {
            StaffVisibility.apply(plugin, stand);
            if (!stand.getUniqueId().equals(zone.getMarkerId())) {
                zone.setMarkerId(stand.getUniqueId());
                save();
            }
            return;
        }
        spawnMarker(zone);
        save();
    }

    private void removeMarker(AnimalZone zone) {
        if (zone.getMarkerId() == null) {
            return;
        }
        Entity entity = Bukkit.getEntity(zone.getMarkerId());
        if (entity != null) {
            entity.remove();
        }
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("zones");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            try {
                UUID id = UUID.fromString(key);
                AnimalZone zone = new AnimalZone(
                        id,
                        section.getString("world", "world"),
                        section.getDouble("x"),
                        section.getDouble("y"),
                        section.getDouble("z"),
                        section.getInt("radius", RADIUS),
                        section.getString("profile")
                );
                String marker = section.getString("marker");
                if (marker != null && !marker.isBlank()) {
                    zone.setMarkerId(UUID.fromString(marker));
                }
                zones.put(id, zone);
            } catch (IllegalArgumentException ignored) {
            }
        }
        plugin.getLogger().info("Loaded " + zones.size() + " mob zone(s).");
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (AnimalZone zone : zones.values()) {
            String path = "zones." + zone.getId();
            yaml.set(path + ".world", zone.getWorldName());
            yaml.set(path + ".x", zone.getX());
            yaml.set(path + ".y", zone.getY());
            yaml.set(path + ".z", zone.getZ());
            yaml.set(path + ".radius", zone.getRadius());
            if (zone.getProfile() != null && !zone.getProfile().isBlank()) {
                yaml.set(path + ".profile", zone.getProfile());
            }
            if (zone.getMarkerId() != null) {
                yaml.set(path + ".marker", zone.getMarkerId().toString());
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            de.aetherion.core.persist.AtomicYaml.save(yaml, file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save mob zones: " + exception.getMessage());
        }
    }
}
