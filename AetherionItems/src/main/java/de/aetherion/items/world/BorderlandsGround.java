package de.aetherion.items.world;

import de.aetherion.items.core.ItemKeys;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * The ground inside the Borderlands wall (Robb 2026-12-09: "ausserhalb der mauer sollen keine monster sein oder
 * kommen. da is der spawn. also, der is ja bei vex"). The mob zone is a disk, the land behind Vex's gate is not: the
 * disk also reaches over the wall to the Colosseum and the east of Southridge. This table
 * says for every column whether it lies inside the wall, and how far from its edge
 * ({@code AetherionHub/tools/mainisle/places.py} writes it from the built island).
 *
 * <p>Three rules hang on it. Monsters of the Borderlands spawn only inside, a few blocks off the wall, and never in
 * Vex's yard, the clear ground behind the gate where players arrive. A monster that leaves the land or walks into
 * the yard is sent back or removed ({@code MobZoneService}). Cinder's camp is a yard too (smaller). And no Borderlands monster takes aim at a player who
 * stands in the yard or outside the wall, so a chase ends at the line.
 */
public final class BorderlandsGround implements Listener {

    /** Clear ground around Vex inside the gate: no monster spawns here, none stays, none hunts a player in it. */
    public static final double YARD_RADIUS = 28.0;
    /**
     * Cinder's camp (the scout who ties the grappling hook), about 52 blocks from Vex, under a rock in the field. Robb
     * 2026-12-09: monsters attacked the player all through her dialogue. Same rules as Vex's yard, a smaller disk.
     */
    public static final double CAMP_X = 141.5;
    public static final double CAMP_Z = 66.5;
    public static final double CAMP_RADIUS = 16.0;
    /** A surface monster spawns at least this far from the wall, the closing hills and the cliff. */
    public static final int SPAWN_MARGIN = 6;
    /** Blocks around the land (the wall's outer face, the gate) that are as quiet as the land itself. */
    static final int QUIET_MARGIN = 4;
    /** The first patrol wreck (the broken cart on the gate road): where {@link #landHere} asks for the zone. */
    static final int LAND_PROBE_X = 190;
    static final int LAND_PROBE_Z = 99;

    private static volatile BorderlandsGround instance;
    private static volatile MobZoneService zones;

    private final String worldName;
    private final int x0;
    private final int z0;
    private final int width;
    private final int height;
    private final byte[] table;

    private BorderlandsGround(String worldName, int x0, int z0, int width, int height, byte[] table) {
        this.worldName = worldName;
        this.x0 = x0;
        this.z0 = z0;
        this.width = width;
        this.height = height;
        this.table = table;
    }

    /**
     * Reads the table from the jar and switches the rules on. Config {@code borderlands.ground-table} (default
     * true): false leaves the old disk-only rules, for a world whose wall no longer matches the table.
     */
    public static void start(JavaPlugin plugin, MobZoneService mobZones) {
        instance = null;
        zones = mobZones;
        if (plugin == null || !plugin.getConfig().getBoolean("borderlands.ground-table", true)) {
            return;
        }
        try (InputStream raw = plugin.getResource("borderlands-ground.bin")) {
            if (raw == null) {
                plugin.getLogger().warning("Borderlands ground: the table is missing from the jar, the disk decides alone.");
                return;
            }
            BorderlandsGround ground = read(raw, plugin.getConfig().getString("borderlands.ground-world",
                    BorderlandsRiteService.ALTAR_WORLD));
            instance = ground;
            plugin.getServer().getPluginManager().registerEvents(ground, plugin);
            plugin.getServer().getPluginManager().registerEvents(new SafeGroundWard(), plugin);
            int inside = 0;
            for (byte b : ground.table) {
                if ((b & 0xFF) >= 2) {
                    inside++;
                }
            }
            plugin.getLogger().info("[Proof] Borderlands ground: " + inside + " columns inside the wall ("
                    + ground.width + " x " + ground.height + " from " + ground.x0 + " " + ground.z0
                    + "), Vex's yard " + (int) YARD_RADIUS + " blocks, spawn margin " + SPAWN_MARGIN + ".");
            // Robb 2026-12-09: no vanilla particles in the Borderlands. Only where the land really is: the table
            // is in every jar, the land only on the servers whose zone covers it. And only the land itself
            // (inside the wall, the wall, the hills that close it, a few blocks around): the table's rectangle
            // also holds ground that is not Borderlands (the Forager's grove east of the wall).
            // Not now: at enable the mob zone is still the stub from mob-zones.yml; the area service moves it onto the
            // marked Borderlands a few ticks later (MobZoneService.syncBorderlandsToArea, tick 60). Asked at enable,
            // mmo-i and mmo-m (whose file carries a stub that covers the probe) named a quiet place for a land they
            // do not have. So the question is asked after the zone has settled, at the time the wrecks ask it too.
            ground.nameQuietPlaceWhenKnown(plugin, mobZones);
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().warning("Borderlands ground: the table could not be read (" + ex.getMessage()
                    + "), the disk decides alone.");
        }
    }

    static BorderlandsGround read(InputStream raw, String worldName) throws IOException {
        DataInputStream in = new DataInputStream(raw);
        byte[] magic = new byte[4];
        in.readFully(magic);
        if (magic[0] != 'B' || magic[1] != 'L' || magic[2] != 'G' || magic[3] != '1') {
            throw new IOException("not a ground table");
        }
        int x0 = in.readInt();
        int z0 = in.readInt();
        int width = in.readInt();
        int height = in.readInt();
        if (width <= 0 || height <= 0 || (long) width * height > 4_000_000L) {
            throw new IOException("bad size " + width + " x " + height);
        }
        byte[] table = new byte[width * height];
        in.readFully(table);
        return new BorderlandsGround(worldName, x0, z0, width, height, table);
    }

    /** The table is loaded and speaks for this world. */
    public static boolean active(World world) {
        BorderlandsGround ground = instance;
        return ground != null && world != null && world.getName().equalsIgnoreCase(ground.worldName);
    }

    /**
     * The Borderlands of the table are on this server: a Borderlands zone covers the land. Asked at the first patrol
     * wreck by the gate road, the one question for the wrecks and for the quiet place. A zone of that profile
     * somewhere else in a world of the same name is not the land.
     */
    public static boolean landHere(MobZoneService mobZones) {
        BorderlandsGround ground = instance;
        return ground != null && mobZones != null && ground.code(LAND_PROBE_X, LAND_PROBE_Z) >= 2
                && mobZones.borderlandsCovers(ground.worldName, LAND_PROBE_X + 0.5, LAND_PROBE_Z + 0.5);
    }

    /** Ticks after enable at which the zone has settled (tick 60 syncs it) and the question is asked; once more later. */
    static final long QUIET_ASK_TICKS = 100L;
    static final long QUIET_ASK_AGAIN_TICKS = 600L;

    private void nameQuietPlaceWhenKnown(JavaPlugin plugin, MobZoneService mobZones) {
        Runnable ask = () -> {
            if (instance != this) {
                return;
            }
            if (landHere(mobZones)) {
                nameQuietPlace();
            }
        };
        plugin.getServer().getScheduler().runTaskLater(plugin, ask, QUIET_ASK_TICKS);
        plugin.getServer().getScheduler().runTaskLater(plugin, ask, QUIET_ASK_AGAIN_TICKS);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (instance == this) {
                plugin.getLogger().info("[Proof] Borderlands quiet place: "
                        + (landHere(mobZones) ? "named, the zone covers the land."
                        : "none, no Borderlands on this server."));
            }
        }, QUIET_ASK_TICKS + 20L);
    }

    /** Names the land to Core's particle filter: no server-sent particle shows in its columns. */
    void nameQuietPlace() {
        de.aetherion.core.api.ParticleDiet.quiet("the Borderlands", worldName, x0 - QUIET_MARGIN, z0 - QUIET_MARGIN,
                width + 2 * QUIET_MARGIN, quietColumns());
    }

    /**
     * The columns in which no vanilla particle shows: every column that is not open ground outside the wall (inside,
     * the wall, the closing hills) and every column within {@link #QUIET_MARGIN} blocks of one. Row by row along x,
     * the table's rectangle widened by the margin on every side.
     */
    boolean[] quietColumns() {
        int m = QUIET_MARGIN;
        int w = width + 2 * m;
        int h = height + 2 * m;
        boolean[] land = new boolean[w * h];
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                land[(j + m) * w + i + m] = (table[j * width + i] & 0xFF) != 0;
            }
        }
        // widen by the margin: along x, then along z (a square around every column of the land)
        boolean[] rows = new boolean[w * h];
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                for (int k = Math.max(0, i - m); k <= Math.min(w - 1, i + m) && !rows[j * w + i]; k++) {
                    rows[j * w + i] = land[j * w + k];
                }
            }
        }
        boolean[] out = new boolean[w * h];
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                for (int k = Math.max(0, j - m); k <= Math.min(h - 1, j + m) && !out[j * w + i]; k++) {
                    out[j * w + i] = rows[k * w + i];
                }
            }
        }
        return out;
    }

    int code(int x, int z) {
        int i = x - x0;
        int j = z - z0;
        if (i < 0 || j < 0 || i >= width || j >= height) {
            return 0;
        }
        return table[j * width + i] & 0xFF;
    }

    /** Blocks from this column to the wall line (0 when the column is not inside). */
    int edgeDistance(int x, int z) {
        int code = code(x, z);
        return code < 2 ? 0 : code - 1;
    }

    /**
     * Open ground outside the wall: the Capital's side of the gate, the meadows, the shore. False where the table
     * does not speak (another world, switched off), so the old rules stay in charge there.
     */
    public static boolean outside(Location at) {
        BorderlandsGround ground = instance;
        if (ground == null || at == null || !active(at.getWorld())) {
            return false;
        }
        return ground.code(at.getBlockX(), at.getBlockZ()) == 0;
    }

    /** Inside the wall (the wall itself and the hills that close the land are neither inside nor outside). */
    public static boolean inside(Location at) {
        BorderlandsGround ground = instance;
        if (ground == null || at == null || !active(at.getWorld())) {
            return false;
        }
        return ground.code(at.getBlockX(), at.getBlockZ()) >= 2;
    }

    /** On the land: inside the wall or on the wall and the hills that close it. */
    public static boolean onLand(Location at) {
        BorderlandsGround ground = instance;
        if (ground == null || at == null || !active(at.getWorld())) {
            return false;
        }
        return ground.code(at.getBlockX(), at.getBlockZ()) >= 1;
    }

    /** Vex's yard (the clear ground around him) and Cinder's camp: clear ground on the surface. */
    public static boolean inYard(Location at) {
        if (at == null || at.getY() <= WildlifeLooks.CRYPT_CEILING_Y) {
            return false;
        }
        return WildlifeLooks.nearVex(at, YARD_RADIUS * YARD_RADIUS) || inCinderCamp(at);
    }

    /** The clear ground round Cinder's camp, on the surface, in the Borderlands world. */
    public static boolean inCinderCamp(Location at) {
        if (at == null || at.getWorld() == null || !active(at.getWorld())
                || at.getY() <= WildlifeLooks.CRYPT_CEILING_Y) {
            return false;
        }
        return campColumn(at.getX(), at.getZ());
    }

    private static boolean campColumn(double x, double z) {
        double dx = x - CAMP_X;
        double dz = z - CAMP_Z;
        return dx * dx + dz * dz <= CAMP_RADIUS * CAMP_RADIUS;
    }

    /**
     * A Borderlands monster may spawn in this column. Surface: inside, {@link #SPAWN_MARGIN} blocks off the edge.
     * Crypt (the caves under the land): anywhere but under open outside ground.
     */
    public static boolean spawnable(World world, int x, int z, boolean crypt) {
        BorderlandsGround ground = instance;
        if (ground == null || !active(world)) {
            return true;
        }
        int code = ground.code(x, z);
        if (crypt) {
            return code != 0;
        }
        return code >= 2 && code - 1 >= SPAWN_MARGIN && !campColumn(x + 0.5, z + 0.5);
    }

    /**
     * Ground where no Borderlands monster may be or hunt: outside the wall, or in Vex's yard. The wall's own top
     * and the heights that close the land (the giant's bones of the Ribcage stand on one) are not safe, a fight
     * that climbs them goes on. The Crypt lies under the land and has no yard.
     */
    public static boolean safe(Location at) {
        BorderlandsGround ground = instance;
        if (ground == null || at == null || !active(at.getWorld())) {
            return false;
        }
        if (at.getY() <= WildlifeLooks.CRYPT_CEILING_Y) {
            return ground.code(at.getBlockX(), at.getBlockZ()) == 0;
        }
        return ground.code(at.getBlockX(), at.getBlockZ()) == 0 || inYard(at);
    }

    /** A monster of the Borderlands zone (the zone's own mobs: no boss, no lesson mob, nothing of another zone). */
    static boolean zoneMonster(Entity entity) {
        MobZoneService service = zones;
        if (service == null || !(entity instanceof Mob)
                || !entity.getPersistentDataContainer().has(ItemKeys.zoneSpawn(), PersistentDataType.STRING)) {
            return false;
        }
        return "borderlands".equals(service.zoneProfileOf(entity))
                && !de.aetherion.core.AetherEntities.isSystemOwned(entity)
                && !WildlifeLooks.isLessonMob(entity);
    }

    /** No Borderlands monster takes aim at a player on safe ground: the chase ends at the yard and at the wall. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        LivingEntity target = event.getTarget();
        if (!(target instanceof Player) || !active(target.getWorld())) {
            return;
        }
        if (zoneMonster(event.getEntity()) && safe(target.getLocation())) {
            event.setCancelled(true);
        }
    }

    private final java.util.Map<java.util.UUID, Long> told = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The line holds both ways: from the yard or from behind the wall a player cannot wear down the monsters that
     * may not answer (no farming over the wall with a bow). One quiet line under the crosshair says why.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHitFromSafeGround(org.bukkit.event.entity.EntityDamageByEntityEvent event) {
        Entity victim = event.getEntity();
        if (!active(victim.getWorld()) || !zoneMonster(victim)) {
            return;
        }
        Player player = null;
        if (event.getDamager() instanceof Player direct) {
            player = direct;
        } else if (event.getDamager() instanceof org.bukkit.entity.Projectile shot
                && shot.getShooter() instanceof Player shooter) {
            player = shooter;
        }
        if (player == null || !safe(player.getLocation())) {
            return;
        }
        event.setCancelled(true);
        long now = System.currentTimeMillis();
        Long last = told.get(player.getUniqueId());
        if (last == null || now - last > 6000L) {
            told.put(player.getUniqueId(), now);
            boolean german = de.aetherion.core.api.AetherServices.german(player);
            boolean camp = inCinderCamp(player.getLocation());
            de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.Component.text(german
                    ? (camp ? "Cinders Lager ist sicherer Boden: von hier triffst du keine Monster. Geh hinaus ins Feld."
                    : "Vex' Hof ist sicherer Boden: von hier triffst du keine Monster. Geh hinaus ins Feld.")
                    : (camp ? "Cinder's camp is safe ground: you can't hurt monsters from here. Step out into the field."
                    : "Vex's yard is safe ground: you can't hurt monsters from here. Step out into the field."),
                    net.kyori.adventure.text.format.NamedTextColor.GRAY), 80, 5);
        }
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        told.remove(event.getPlayer().getUniqueId());
    }

    /**
     * Lets go of a player who reached safe ground, and reports whether the monster itself stands where it must not
     * (the caller sends it back or removes it).
     */
    static boolean leash(Mob mob) {
        if (mob == null || !mob.isValid() || !active(mob.getWorld())) {
            return false;
        }
        LivingEntity target = mob.getTarget();
        if (target instanceof Player && safe(target.getLocation())) {
            mob.setTarget(null);
            try {
                mob.getPathfinder().stopPathfinding();
            } catch (RuntimeException ignored) {
                // a mob without a pathfinder just keeps its place
            }
        }
        // on the wall or a closing hill it only loses its prey; outside the land or in the yard it must go
        Location at = mob.getLocation();
        return outside(at) || inYard(at);
    }

    /** For tests. */
    static void install(BorderlandsGround ground) {
        instance = ground;
    }

    /** For tests: the table as shipped in the jar. */
    static BorderlandsGround shipped(String worldName) throws IOException {
        try (InputStream raw = BorderlandsGround.class.getResourceAsStream("/borderlands-ground.bin")) {
            if (raw == null) {
                throw new IOException("borderlands-ground.bin is not on the class path");
            }
            return read(raw, worldName);
        }
    }
}
