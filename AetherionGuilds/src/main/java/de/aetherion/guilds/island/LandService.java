package de.aetherion.guilds.island;

import de.aetherion.guilds.util.GuildFormat;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * SkyBlock-style "buy land": islands own 16x16 parcels on a grid around the origin (parcel 0,0 covers origin
 * -8..+7). Buying a parcel next to your land extends where you may build, and (optionally) raises new ground
 * there, layer by layer, in the island's own look. The classic tier radius square stays valid on top.
 */
public final class LandService {

    public static final int SIZE = 16;
    /** Parcels reach up to 4 away from the origin parcel (edge at origin ±71; wipe clears ±80). */
    public static final int RING = 4;

    private final JavaPlugin plugin;
    private final HostService hosts;

    public LandService(JavaPlugin plugin, HostService hosts) {
        this.plugin = plugin;
        this.hosts = hosts;
    }

    // ------------------------------------------------------------------------------------------------
    // parcel math
    // ------------------------------------------------------------------------------------------------

    public static int parcelOf(int rel) {
        return Math.floorDiv(rel + 8, SIZE);
    }

    public static long key(int px, int pz) {
        return ((long) px << 32) ^ (pz & 0xFFFFFFFFL);
    }

    public static int px(long key) {
        return (int) (key >> 32);
    }

    public static int pz(long key) {
        return (int) key;
    }

    public static int minRel(int p) {
        return p * SIZE - 8;
    }

    public static int maxRel(int p) {
        return p * SIZE + 7;
    }

    public static Set<Long> initialParcels() {
        Set<Long> out = new HashSet<>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                out.add(key(x, z));
            }
        }
        return out;
    }

    /** Parcels that overlap the classic square by at least half a parcel on both axes. */
    public static void seedLegacy(Set<Long> parcels, int radius) {
        for (int x = -RING; x <= RING; x++) {
            for (int z = -RING; z <= RING; z++) {
                if (overlap(x, radius) >= 8 && overlap(z, radius) >= 8) {
                    parcels.add(key(x, z));
                }
            }
        }
    }

    private static int overlap(int p, int radius) {
        int lo = Math.max(minRel(p), -radius);
        int hi = Math.min(maxRel(p), radius);
        return Math.max(0, hi - lo + 1);
    }

    public static boolean inZone(int originX, int originZ, int radius, Set<Long> parcels, int x, int z) {
        int rx = x - originX;
        int rz = z - originZ;
        if (Math.abs(rx) <= radius && Math.abs(rz) <= radius) {
            return true;
        }
        return parcels.contains(key(parcelOf(rx), parcelOf(rz)));
    }

    public static boolean adjacentToOwned(Set<Long> parcels, int px, int pz) {
        return parcels.contains(key(px + 1, pz)) || parcels.contains(key(px - 1, pz))
                || parcels.contains(key(px, pz + 1)) || parcels.contains(key(px, pz - 1));
    }

    // ------------------------------------------------------------------------------------------------
    // buying
    // ------------------------------------------------------------------------------------------------

    /**
     * Land is always for sale (Robb, 2026-11-29: "always buyable, just pricier"), every parcel a little dearer than
     * the one before: base x (n + 1) x (1 + n / 4) for the n-th parcel bought beyond the first nine. With the
     * personal base of 2,500 that is 2.5k, 6.25k, 11.25k, 17.5k, 25k, ... 96k for the eleventh, 315k for the 21st.
     */
    public long price(IslandHost host) {
        if (gift(host)) {
            return 0L;
        }
        int bought = Math.max(0, hosts.parcels(host).size() - 9);
        long base = host != null && host.isGuild()
                ? Math.max(1L, plugin.getConfig().getLong("land.guild-parcel-base", 10_000L))
                : Math.max(1L, plugin.getConfig().getLong("land.parcel-base", 2_500L));
        return priceFor(base, bought);
    }

    static long priceFor(long base, int bought) {
        double raw = base * (bought + 1.0) * (1.0 + bought / 4.0);
        return Math.max(base, Math.round(raw / 250.0) * 250L);
    }

    public enum Status {
        OWNED,
        BUYABLE,
        OUT_OF_REACH,
        TOO_FAR
    }

    public Status status(IslandHost host, int px, int pz) {
        if (Math.abs(px) > RING || Math.abs(pz) > RING) {
            return Status.TOO_FAR;
        }
        Set<Long> parcels = hosts.parcels(host);
        if (parcels.contains(key(px, pz))) {
            return Status.OWNED;
        }
        return adjacentToOwned(parcels, px, pz) ? Status.BUYABLE : Status.OUT_OF_REACH;
    }

    private java.util.function.Function<IslandHost, String> gate = host -> null;

    /** Personal islands buy land from the Grand Hub stage on (null = allowed). */
    public void attachGate(java.util.function.Function<IslandHost, String> gate) {
        this.gate = gate == null ? host -> null : gate;
    }

    /** Why land can't be bought on this island yet (null when it can; the tour's free parcel always can). */
    public String gate(IslandHost host) {
        return gift(host) ? null : gate.apply(host);
    }

    private java.util.function.Predicate<IslandHost> gift = host -> false;
    private java.util.function.Consumer<IslandHost> giftUsed = host -> {
    };

    /** The island tour gives one parcel away (free, before land opens): the guide says when, and hears it used. */
    public void attachGift(java.util.function.Predicate<IslandHost> gift, java.util.function.Consumer<IslandHost> used) {
        this.gift = gift == null ? host -> false : gift;
        this.giftUsed = used == null ? host -> {
        } : used;
    }

    /** The next parcel on this island is the tour's gift. */
    public boolean gift(IslandHost host) {
        return host != null && gift.test(host);
    }

    public boolean buy(Player player, IslandHost host, int px, int pz, boolean raiseLand) {
        boolean free = gift(host);
        String closed = free ? null : gate.apply(host);
        if (closed != null) {
            player.sendMessage("§c" + closed);
            return false;
        }
        if (!hosts.canAdmin(player, host)) {
            player.sendMessage(hosts.rankHint(host, "buy land (Mayor+)"));
            return false;
        }
        Status status = status(host, px, pz);
        if (status == Status.OWNED) {
            player.sendMessage("§7You already own that land.");
            return false;
        }
        if (status != Status.BUYABLE) {
            player.sendMessage("§cLand must touch land you already own.");
            return false;
        }
        long cost = price(host);
        if (cost > 0L && !hosts.charge(player, host, cost)) {
            return false;
        }
        hosts.parcels(host).add(key(px, pz));
        hosts.save(host);
        player.sendMessage("§a✦ Land bought §8(" + px + ", " + pz + ")§a"
                + (free ? ", a gift from the tour" : " for §6" + GuildFormat.compact(cost) + " " + hosts.fundsLabel(host))
                + "§a." + (raiseLand ? " §7The ground is rising…" : ""));
        if (free) {
            giftUsed.accept(host);
        }
        World world = hosts.world(host);
        if (world != null) {
            world.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.3f);
        }
        if (raiseLand) {
            raise(host, px, pz, player);
        } else {
            flashParcel(player, host, px, pz, Color.fromRGB(120, 230, 120));
        }
        celebrate(player, host, px, pz, raiseLand);
        for (Player member : hosts.onlineMembers(host)) {
            if (!member.equals(player) && host.isGuild()) {
                member.sendMessage("§a" + player.getName() + " §7bought new guild land §8(" + px + ", " + pz + ")§7.");
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------
    // the moment: you feel the island got bigger
    // ------------------------------------------------------------------------------------------------

    private static final String GLOW_TAG = "aeg_land_glow";

    /**
     * A ring of light spreads from the middle of the new parcel to its edges (the land growing outward), the ground
     * rises, then small fireworks go up from its four corners and a bigger one from its middle, and a card says what
     * was won. The new border rail draws itself in on its own a moment later ({@link IslandBorder}).
     */
    private void celebrate(Player player, IslandHost host, int px, int pz, boolean raised) {
        World world = hosts.world(host);
        if (world == null) {
            return;
        }
        double x0 = hosts.originX(host) + minRel(px);
        double z0 = hosts.originZ(host) + minRel(pz);
        double y = HostService.SURFACE_Y + 1.06;
        Location middle = new Location(world, x0 + SIZE / 2.0, y, z0 + SIZE / 2.0);
        spreadRing(world, middle);
        world.playSound(middle, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.8f);
        world.playSound(middle, Sound.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.4f);
        long fireAt = raised ? 26L : 12L;
        double[][] corners = {{x0 + 0.5, z0 + 0.5}, {x0 + SIZE - 0.5, z0 + 0.5}, {x0 + SIZE - 0.5, z0 + SIZE - 0.5},
                {x0 + 0.5, z0 + SIZE - 0.5}};
        org.bukkit.Color[] colors = {org.bukkit.Color.fromRGB(255, 214, 90), org.bukkit.Color.fromRGB(124, 232, 160),
                org.bukkit.Color.fromRGB(120, 200, 255), org.bukkit.Color.fromRGB(255, 150, 210)};
        for (int i = 0; i < corners.length; i++) {
            Location at = new Location(world, corners[i][0], groundY(world, corners[i][0], corners[i][1]), corners[i][1]);
            org.bukkit.Color color = colors[i];
            Bukkit.getScheduler().runTaskLater(plugin, () -> IslandFireworks.rocket(at, 0,
                    org.bukkit.FireworkEffect.Type.BALL, color, org.bukkit.Color.WHITE), fireAt + i * 4L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Location top = new Location(world, middle.getX(), groundY(world, middle.getX(), middle.getZ()), middle.getZ());
            IslandFireworks.rocket(top, 1, org.bukkit.FireworkEffect.Type.BALL_LARGE, org.bukkit.Color.fromRGB(255, 214, 90),
                    org.bukkit.Color.fromRGB(124, 232, 160));
        }, fireAt + 20L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.2f);
            long next = price(host);
            String more = "§8Next parcel: §6" + GuildFormat.compact(next) + " " + hosts.fundsLabel(host);
            if (!IslandUi.toast(player, "New land", "§a+16 × 16 §7to build on §8· §f" + hosts.parcels(host).size()
                    + " §7parcels", more)) {
                player.sendMessage("§a✦ §fNew land: §a+16 × 16 §7to build on. " + more);
            }
        }, fireAt + 8L);
    }

    /** The top of the ground at x/z on this island (the surface when nothing stands there). */
    private static double groundY(World world, double x, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        for (int y = HostService.SURFACE_Y + 6; y >= HostService.SURFACE_Y - 12; y--) {
            if (world.getBlockAt(bx, y, bz).getType().isSolid()) {
                return y + 1.0;
            }
        }
        return HostService.SURFACE_Y + 1.0;
    }

    /** Four slim glowing bars that start as a dot in the parcel's middle and widen to its edges, then lift and go. */
    private void spreadRing(World world, Location middle) {
        float half = SIZE / 2f;
        float thick = 0.09f;
        List<org.bukkit.entity.BlockDisplay> bars = new ArrayList<>();
        for (int s = 0; s < 4; s++) {
            int side = s;
            org.bukkit.entity.BlockDisplay bar = world.spawn(middle, org.bukkit.entity.BlockDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(GLOW_TAG);
                d.setBlock(Material.SEA_LANTERN.createBlockData());
                d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
                d.setViewRange(2.0f);
                d.setShadowRadius(0f);
                d.setTransformation(ring(side, 0.05f, thick, 0f));
            });
            bars.add(bar);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int side = 0; side < bars.size(); side++) {
                org.bukkit.entity.BlockDisplay bar = bars.get(side);
                if (bar.isValid()) {
                    bar.setInterpolationDelay(0);
                    bar.setInterpolationDuration(16);
                    bar.setTransformation(ring(side, half, thick, 0f));
                }
            }
        }, 2L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int side = 0; side < bars.size(); side++) {
                org.bukkit.entity.BlockDisplay bar = bars.get(side);
                if (bar.isValid()) {
                    bar.setInterpolationDelay(0);
                    bar.setInterpolationDuration(14);
                    bar.setTransformation(ring(side, half, 0.001f, 1.2f));
                }
            }
        }, 22L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> bars.forEach(bar -> {
            if (bar.isValid()) {
                bar.remove();
            }
        }), 38L);
    }

    /** One side of a square of half-width {@code half} round the display's spot, {@code thick} wide, lifted by {@code lift}. */
    private static org.bukkit.util.Transformation ring(int side, float half, float thick, float lift) {
        float length = half * 2f + thick;
        org.joml.Vector3f translation;
        org.joml.Vector3f scale;
        switch (side) {
            case 0 -> { // north
                translation = new org.joml.Vector3f(-half - thick / 2f, lift, -half - thick / 2f);
                scale = new org.joml.Vector3f(length, thick, thick);
            }
            case 1 -> { // south
                translation = new org.joml.Vector3f(-half - thick / 2f, lift, half - thick / 2f);
                scale = new org.joml.Vector3f(length, thick, thick);
            }
            case 2 -> { // west
                translation = new org.joml.Vector3f(-half - thick / 2f, lift, -half - thick / 2f);
                scale = new org.joml.Vector3f(thick, thick, length);
            }
            default -> { // east
                translation = new org.joml.Vector3f(half - thick / 2f, lift, -half - thick / 2f);
                scale = new org.joml.Vector3f(thick, thick, length);
            }
        }
        return new org.bukkit.util.Transformation(translation, new org.joml.Quaternionf(), scale, new org.joml.Quaternionf());
    }

    // ------------------------------------------------------------------------------------------------
    // land rising
    // ------------------------------------------------------------------------------------------------

    /** Raises a lens of new ground in the parcel (air only), bottom layer first, over ~2 seconds. */
    public void raise(IslandHost host, int px, int pz, Player viewer) {
        World world = hosts.world(host);
        if (world == null) {
            return;
        }
        int ox = hosts.originX(host);
        int oz = hosts.originZ(host);
        int y0 = HostService.SURFACE_Y;
        StarterLayout.Land land = hosts.land(host);
        long seed = host.id().getLeastSignificantBits() ^ key(px, pz);
        Random rng = new Random(seed);
        int x1 = ox + minRel(px);
        int z1 = oz + minRel(pz);
        List<int[]> columns = new ArrayList<>();
        int deepest = 0;
        for (int dx = 0; dx < SIZE; dx++) {
            for (int dz = 0; dz < SIZE; dz++) {
                int x = x1 + dx;
                int z = z1 + dz;
                if (!world.getBlockAt(x, y0, z).getType().isAir()) {
                    continue;
                }
                double ex = Math.min(dx, SIZE - 1 - dx) / 7.5;
                double ez = Math.min(dz, SIZE - 1 - dz) / 7.5;
                double edge = Math.min(1.0, Math.min(ex, ez) * 1.2 + 0.15);
                boolean touching = touchesLand(world, x, y0, z);
                int depth = 2 + (int) Math.round(edge * 6) + rng.nextInt(3) + (touching ? 1 : 0);
                columns.add(new int[]{x, z, depth});
                deepest = Math.max(deepest, depth);
            }
        }
        if (columns.isEmpty()) {
            if (viewer != null) {
                flashParcel(viewer, host, px, pz, Color.fromRGB(120, 230, 120));
            }
            return;
        }
        final int maxDepth = deepest;
        new BukkitRunnable() {
            int layer = maxDepth;

            @Override
            public void run() {
                if (layer < 0) {
                    decorate(world, columns, y0, land, rng);
                    world.playSound(new Location(world, x1 + 8, y0 + 1, z1 + 8), Sound.BLOCK_ROOTED_DIRT_PLACE, 1f, 0.7f);
                    de.aetherion.core.api.Vfx.particle(world, Particle.HAPPY_VILLAGER, x1 + 8, y0 + 1.5, z1 + 8, 40, 5, 0.4, 5, 0);
                    if (viewer != null && viewer.isOnline()) {
                        flashParcel(viewer, host, px, pz, Color.fromRGB(120, 230, 120));
                    }
                    cancel();
                    return;
                }
                int y = y0 - layer;
                int placed = 0;
                for (int[] column : columns) {
                    if (column[2] < layer) {
                        continue;
                    }
                    Block block = world.getBlockAt(column[0], y, column[1]);
                    if (!block.getType().isAir()) {
                        continue;
                    }
                    block.setType(material(land, layer, rng), false);
                    placed++;
                    if (placed % 24 == 1) {
                        de.aetherion.core.api.Vfx.puff(block.getLocation().add(0.5, 0.2, 0.5), Particle.BLOCK, 3, Math.max(0.3, 0.3), block.getBlockData());
                    }
                }
                if (placed > 0) {
                    world.playSound(new Location(world, x1 + 8, y, z1 + 8),
                            layer == 0 ? Sound.BLOCK_GRASS_PLACE : Sound.BLOCK_GRAVEL_PLACE, 0.8f, 0.6f + layer * 0.05f);
                }
                layer--;
            }
        }.runTaskTimer(plugin, 1L, 2L);
    }

    private static boolean touchesLand(World world, int x, int y, int z) {
        return !world.getBlockAt(x + 1, y, z).getType().isAir() || !world.getBlockAt(x - 1, y, z).getType().isAir()
                || !world.getBlockAt(x, y, z + 1).getType().isAir() || !world.getBlockAt(x, y, z - 1).getType().isAir();
    }

    private static Material material(StarterLayout.Land land, int layer, Random rng) {
        if (layer == 0) {
            return switch (land) {
                case SANDY -> Material.SAND;
                case ROCKY -> pickOf(rng, Material.STONE, Material.ANDESITE, Material.GRAVEL, Material.COARSE_DIRT,
                        Material.GRASS_BLOCK);
                default -> rng.nextInt(7) == 0 ? Material.MOSS_BLOCK : Material.GRASS_BLOCK;
            };
        }
        if (layer <= 2) {
            return switch (land) {
                case SANDY -> Material.SANDSTONE;
                case ROCKY -> pickOf(rng, Material.STONE, Material.GRAVEL, Material.DIRT);
                default -> Material.DIRT;
            };
        }
        return pickOf(rng, Material.STONE, Material.STONE, Material.ANDESITE, Material.TUFF, Material.COBBLESTONE);
    }

    private static Material pickOf(Random rng, Material... options) {
        return options[rng.nextInt(options.length)];
    }

    private static void decorate(World world, List<int[]> columns, int y0, StarterLayout.Land land, Random rng) {
        for (int[] column : columns) {
            Block top = world.getBlockAt(column[0], y0, column[1]);
            Block above = top.getRelative(0, 1, 0);
            if (!above.getType().isAir()) {
                continue;
            }
            if (top.getType() == Material.GRASS_BLOCK || top.getType() == Material.MOSS_BLOCK) {
                int roll = rng.nextInt(100);
                if (roll < 22) {
                    above.setType(Material.SHORT_GRASS, false);
                } else if (roll < 25) {
                    above.setType(rng.nextBoolean() ? Material.DANDELION : Material.AZURE_BLUET, false);
                }
            } else if (land == StarterLayout.Land.SANDY && top.getType() == Material.SAND && rng.nextInt(40) == 0) {
                above.setType(Material.DEAD_BUSH, false);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------
    // borders
    // ------------------------------------------------------------------------------------------------

    public void flashParcel(Player viewer, IslandHost host, int px, int pz, Color color) {
        int ox = hosts.originX(host) + minRel(px);
        int oz = hosts.originZ(host) + minRel(pz);
        new BukkitRunnable() {
            int runs = 0;

            @Override
            public void run() {
                if (!viewer.isOnline() || runs++ > 12) {
                    cancel();
                    return;
                }
                Particle.DustOptions dust = new Particle.DustOptions(color, 1.4f);
                double y = HostService.SURFACE_Y + 1.2;
                for (int i = 0; i <= SIZE; i += 1) {
                    de.aetherion.core.api.Vfx.particle(viewer, Particle.DUST, ox + i, y, oz, 1, 0, 0, 0, 0, dust);
                    de.aetherion.core.api.Vfx.particle(viewer, Particle.DUST, ox + i, y, oz + SIZE, 1, 0, 0, 0, 0, dust);
                    de.aetherion.core.api.Vfx.particle(viewer, Particle.DUST, ox, y, oz + i, 1, 0, 0, 0, 0, dust);
                    de.aetherion.core.api.Vfx.particle(viewer, Particle.DUST, ox + SIZE, y, oz + i, 1, 0, 0, 0, 0, dust);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    /** Shows the whole buildable outline (tier square + parcels) for a few seconds. */
    public void flashBorder(Player viewer, IslandHost host) {
        Set<Long> parcels = hosts.parcels(host);
        int ox = hosts.originX(host);
        int oz = hosts.originZ(host);
        int radius = hosts.legacyRadius(host);
        new BukkitRunnable() {
            int runs = 0;

            @Override
            public void run() {
                if (!viewer.isOnline() || runs++ > 12) {
                    cancel();
                    return;
                }
                Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(255, 214, 90), 1.3f);
                double y = viewer.getLocation().getY() + 0.2;
                int reach = RING * SIZE + 8;
                for (int rx = -reach; rx <= reach; rx += 2) {
                    for (int rz = -reach; rz <= reach; rz += 2) {
                        boolean inside = inZone(0, 0, radius, parcels, rx, rz);
                        if (!inside) {
                            continue;
                        }
                        boolean edge = !inZone(0, 0, radius, parcels, rx + 2, rz)
                                || !inZone(0, 0, radius, parcels, rx - 2, rz)
                                || !inZone(0, 0, radius, parcels, rx, rz + 2)
                                || !inZone(0, 0, radius, parcels, rx, rz - 2);
                        if (edge) {
                            de.aetherion.core.api.Vfx.particle(viewer, Particle.DUST, ox + rx + 0.5, y, oz + rz + 0.5, 1, 0, 0, 0, 0, dust);
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    public void sendBorderMessage(Player player) {
        player.sendMessage("§eYour build border is shown in gold for a few seconds.");
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
    }
}
