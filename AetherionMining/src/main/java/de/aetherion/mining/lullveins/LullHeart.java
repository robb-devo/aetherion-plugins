package de.aetherion.mining.lullveins;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Lullheart: a huge crystal turning in the middle of the sphere, a glass mantle turning the other way, eight
 * stones circling it (sky stones above, ember stones below) and a heartbeat. It also keeps the six floating crystals
 * over the Resonance Pillars. Everything is a display entity (no particles), spawned while players are in the world.
 */
final class LullHeart {

    static final double HX = LullShape.CX + 0.5;
    static final double HY = LullShape.CY + 0.5;
    static final double HZ = LullShape.CZ + 0.5;

    private static final int STEP = 5;
    private static final float CORE_SCALE = 7.0f;
    private static final float MANTLE_SCALE = 10.0f;
    private static final float ORBIT_R = 10.6f;
    /** Stands a cube on its corner (its long diagonal upright), so it reads as a gem from everywhere. */
    private static final Quaternionf GEM = new Quaternionf()
            .rotationTo(new Vector3f(1f, 1f, 1f).normalize(), new Vector3f(0f, 1f, 0f));
    /** The same gem turned a sixth about the upright: with the first it makes a two-cube star crystal. */
    private static final Quaternionf GEM_TWIN = new Quaternionf()
            .rotateY((float) Math.toRadians(60.0)).mul(new Quaternionf(GEM));

    private final Lullveins lv;
    private final NamespacedKey key;
    private ItemDisplay core;
    private ItemDisplay twin;
    private ItemDisplay mantle;
    private final List<ItemDisplay> orbit = new ArrayList<>();
    private final ItemDisplay[] pillars = new ItemDisplay[6];
    private final ItemDisplay[] pillarShells = new ItemDisplay[6];
    private float spin;
    private float mantleSpin;
    private float orbitSpin;
    private float pillarSpin;
    private int beat;
    /** Ticks left of a finale surge: the Heart races and glows harder. */
    private int surge;
    private long ticks;

    LullHeart(Lullveins lv) {
        this.lv = lv;
        this.key = new NamespacedKey(lv.plugin(), "lull_heart");
    }

    Location centre(World world) {
        return new Location(world, HX, HY, HZ);
    }

    void tick() {
        ticks++;
        World world = lv.world();
        if (world == null) {
            return;
        }
        if (world.getPlayers().isEmpty()) {
            if (core != null) {
                remove();
            }
            return;
        }
        if (ticks % STEP != 0) {
            return;
        }
        if (world.isChunkLoaded(0, 0) && (core == null || !core.isValid())) {
            spawnHeart(world);
        }
        for (int p = 0; p < 6; p++) {
            ensurePillar(world, p);
        }
        animate();
        if (surge > 0) {
            surge = Math.max(0, surge - STEP);
        }
    }

    /** A finale: for a few seconds the Heart races (everyone in the sphere sees it). */
    void surge(int ticks) {
        surge = Math.max(surge, ticks);
    }

    boolean surging() {
        return surge > 0;
    }

    // ── Spawning ─────────────────────────────────────────────────────────────────────────────────────────────

    private void spawnHeart(World world) {
        remove();
        Location at = centre(world);
        core = part(world, at, Material.AMETHYST_BLOCK);
        twin = part(world, at, Material.BUDDING_AMETHYST);
        mantle = part(world, at, Material.PURPLE_STAINED_GLASS);
        for (int i = 0; i < 8; i++) {
            orbit.add(part(world, at, i < 4 ? Material.SEA_LANTERN : Material.SHROOMLIGHT));
        }
        animate();
    }

    private ItemDisplay part(World world, Location at, Material material) {
        return world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(Lullveins.PROP_TAG);
            d.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            d.setItemStack(new ItemStack(material));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(6.0f);
            d.setShadowRadius(0f);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.01f), new Quaternionf()));
        });
    }

    private void ensurePillar(World world, int p) {
        if (pillars[p] != null && pillars[p].isValid()) {
            return;
        }
        boolean heaven = p < 3;
        double[] top = LullShape.pillarTop(p % 3, heaven);
        Location at = new Location(world, top[0], top[1], top[2]);
        if (!world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return;
        }
        pillars[p] = part(world, at, heaven ? Material.AMETHYST_BLOCK : Material.SHROOMLIGHT);
        pillarShells[p] = part(world, at, heaven ? Material.LIGHT_BLUE_STAINED_GLASS : Material.ORANGE_STAINED_GLASS);
    }

    /** Where pillar {@code p} (0..2 Heaven, 3..5 Hell) holds its crystal. */
    static Location pillarCrystal(World world, int p) {
        double[] top = LullShape.pillarTop(p % 3, p < 3);
        return new Location(world, top[0], top[1], top[2]);
    }

    // ── Animation ────────────────────────────────────────────────────────────────────────────────────────────

    private void animate() {
        float speed = surge > 0 ? 5.0f : 1.0f;
        spin += 2.0f * speed;
        mantleSpin -= 1.4f * speed;
        orbitSpin += 2.6f * speed;
        pillarSpin += 6.0f;
        beat += STEP;
        int period = surge > 0 ? 15 : 60;
        float pulse = 1.0f;
        if (beat >= period) {
            beat = 0;
            pulse = surge > 0 ? 1.12f : 1.06f;
            heartbeat();
        }
        if (core != null && core.isValid()) {
            turn(core, spin, CORE_SCALE * pulse, GEM);
            turn(twin, spin, CORE_SCALE * 0.94f * pulse, GEM_TWIN);
            turn(mantle, mantleSpin, MANTLE_SCALE * (surge > 0 ? 1.08f : 1.0f), GEM);
            for (int i = 0; i < orbit.size(); i++) {
                ItemDisplay stone = orbit.get(i);
                if (stone == null || !stone.isValid()) {
                    continue;
                }
                boolean upper = i < 4;
                double a = Math.toRadians(orbitSpin * (upper ? 1 : -1) + (i % 4) * 90.0 + (upper ? 0 : 45));
                float r = ORBIT_R + (surge > 0 ? 1.5f : 0f);
                Vector3f t = new Vector3f((float) (Math.cos(a) * r), upper ? 2.6f : -2.6f, (float) (Math.sin(a) * r));
                Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-spin * 2)).mul(GEM);
                set(stone, t, q, 1.3f);
            }
        }
        for (int p = 0; p < 6; p++) {
            if (pillars[p] != null && pillars[p].isValid()) {
                turn(pillars[p], pillarSpin + p * 20, 1.5f, GEM);
                turn(pillarShells[p], -pillarSpin * 0.6f + p * 20, 2.4f, GEM);
            }
        }
    }

    private static void turn(ItemDisplay d, float degrees, float scale, Quaternionf base) {
        if (d == null || !d.isValid()) {
            return;
        }
        Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(degrees)).mul(base);
        set(d, new Vector3f(), q, scale);
    }

    private static void set(ItemDisplay d, Vector3f translation, Quaternionf rotation, float scale) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(STEP + 1);
        d.setTransformation(new Transformation(translation, rotation, new Vector3f(scale), new Quaternionf()));
    }

    private void heartbeat() {
        World world = lv.world();
        if (world == null) {
            return;
        }
        Location at = centre(world);
        float pitch = surge > 0 ? 1.0f : 0.55f;
        for (Player player : world.getPlayers()) {
            Location ear = player.getEyeLocation();
            double d = ear.distance(at);
            if (d > 70) {
                continue;
            }
            // The client fades a sound out within 16 blocks of where it plays, so it plays close to the listener, a
            // few blocks towards the Heart (it still comes from there), and this falloff sets the loudness.
            float volume = (float) Math.max(0.15, Math.min(0.9, 1.0 - d / 70.0));
            Location from = d <= 3 ? at : ear.clone().add(at.toVector().subtract(ear.toVector()).multiply(3.0 / d));
            player.playSound(from, Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, volume, pitch);
            if (ThreadLocalRandom.current().nextInt(4) == 0) {
                player.playSound(from, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, volume, 0.5f + ThreadLocalRandom.current().nextFloat() * 0.3f);
            }
        }
    }

    // ── Finale shards ────────────────────────────────────────────────────────────────────────────────────────

    /**
     * Shards break off the Heart and fly to {@code to} (the player on the Kernring). Everyone sees them; they vanish
     * on arrival. Returns at once; the caller pays out on its own timer.
     */
    void shed(Location to, int count) {
        World world = lv.world();
        if (world == null || to == null || !world.equals(to.getWorld())) {
            return;
        }
        Location from = centre(world);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int n = 0; n < count; n++) {
            final int i = n;
            Vector3f dir = new Vector3f((float) rnd.nextGaussian(), (float) rnd.nextGaussian() * 0.6f, (float) rnd.nextGaussian()).normalize();
            Location start = from.clone().add(dir.x * 6.5, dir.y * 6.5, dir.z * 6.5);
            ItemDisplay shard = world.spawn(start, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(Lullveins.PROP_TAG);
                d.setItemStack(new ItemStack(i % 3 == 0 ? Material.AMETHYST_CLUSTER : Material.AMETHYST_SHARD));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setBillboard(Display.Billboard.CENTER);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setGlowing(true);
                d.setGlowColorOverride(Color.fromRGB(0xC89BFF));
                d.setViewRange(3.0f);
                d.setTeleportDuration(28);
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.1f), new Quaternionf()));
            });
            int delay = 4 + i * 2;
            Location land = to.clone().add(rnd.nextDouble(-1.6, 1.6), 0.6 + rnd.nextDouble(0, 1.0), rnd.nextDouble(-1.6, 1.6));
            lv.plugin().getServer().getScheduler().runTaskLater(lv.plugin(), () -> {
                if (shard.isValid()) {
                    shard.teleport(land);
                }
            }, delay);
            lv.plugin().getServer().getScheduler().runTaskLater(lv.plugin(), () -> {
                if (shard.isValid()) {
                    world.playSound(land, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 0.7f, 1.4f + rnd.nextFloat() * 0.4f);
                    shard.remove();
                }
            }, delay + 32L);
        }
    }

    void remove() {
        for (ItemDisplay d : new ItemDisplay[]{core, twin, mantle}) {
            if (d != null) {
                d.remove();
            }
        }
        core = null;
        twin = null;
        mantle = null;
        for (ItemDisplay d : orbit) {
            if (d != null) {
                d.remove();
            }
        }
        orbit.clear();
        for (int p = 0; p < 6; p++) {
            if (pillars[p] != null) {
                pillars[p].remove();
                pillars[p] = null;
            }
            if (pillarShells[p] != null) {
                pillarShells[p].remove();
                pillarShells[p] = null;
            }
        }
    }
}
