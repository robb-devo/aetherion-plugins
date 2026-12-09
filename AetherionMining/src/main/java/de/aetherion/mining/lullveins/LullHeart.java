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

    // ── The finale ───────────────────────────────────────────────────────────────────────────────────────────

    /**
     * The Heart flashes (package 2): for half a second its crystal turns to light, a shell of white swells out of it
     * and is gone, and a flat wave runs out over the Kernring. Display entities only; everyone in the sphere sees it.
     */
    void flash() {
        World world = lv.world();
        if (world == null || core == null || !core.isValid()) {
            return;
        }
        Location at = centre(world);
        ItemDisplay shell = part(world, at, Material.WHITE_STAINED_GLASS);
        ItemDisplay wave = part(world, at, Material.WHITE_STAINED_GLASS);
        core.setItemStack(new ItemStack(Material.SEA_LANTERN));
        twin.setItemStack(new ItemStack(Material.PEARLESCENT_FROGLIGHT));
        var scheduler = lv.plugin().getServer().getScheduler();
        scheduler.runTaskLater(lv.plugin(), () -> {
            grow(shell, new Vector3f(17f), GEM, 7);
            grow(wave, new Vector3f(64f, 0.3f, 64f), new Quaternionf(), 16);
        }, 1L);
        scheduler.runTaskLater(lv.plugin(), () -> grow(shell, new Vector3f(0.01f), GEM, 5), 9L);
        scheduler.runTaskLater(lv.plugin(), () -> grow(wave, new Vector3f(70f, 0.01f, 70f), new Quaternionf(), 4), 17L);
        scheduler.runTaskLater(lv.plugin(), () -> {
            shell.remove();
            wave.remove();
            if (core != null && core.isValid()) {
                core.setItemStack(new ItemStack(Material.AMETHYST_BLOCK));
            }
            if (twin != null && twin.isValid()) {
                twin.setItemStack(new ItemStack(Material.BUDDING_AMETHYST));
            }
        }, 22L);
    }

    private static void grow(ItemDisplay d, Vector3f scale, Quaternionf rotation, int over) {
        if (d == null || !d.isValid()) {
            return;
        }
        // The flat wave runs just over the Kernring's floor, not through the eyes of whoever stands on it.
        float y = scale.y < 1f && scale.x > 1f ? (float) (LullShape.RING_Y + 1.15 - HY) : 0f;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(over);
        d.setTransformation(new Transformation(new Vector3f(0f, y, 0f), new Quaternionf(rotation), scale, new Quaternionf()));
    }

    /** The first shard leaves for the player this long after it broke off; the next ones this much later each. */
    static final int SHED_FIRST = 16;
    static final int SHED_STEP = 3;
    /** A shard's flight from the Heart to the player. */
    static final int SHED_FLIGHT = 22;

    /**
     * Shards break off the Heart: they burst out of the crystal, hang round it for a moment, and then fly one by one
     * to {@code to} (wherever the player stands by then). Everyone sees them; each vanishes on arrival and
     * {@code landed} hears its number (1 = the first). Returns at once; the caller pays out on its own timer.
     */
    void shed(Player to, int count, java.util.function.IntConsumer landed) {
        World world = lv.world();
        if (world == null || to == null || !world.equals(to.getWorld())) {
            return;
        }
        Location from = centre(world);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        var scheduler = lv.plugin().getServer().getScheduler();
        // They break off on the player's side of the Heart, so the player sees every one of them.
        Vector3f toward = new Vector3f((float) (to.getX() - from.getX()), 0f, (float) (to.getZ() - from.getZ()));
        if (toward.lengthSquared() < 0.01f) {
            toward.set(0f, 0f, -1f);
        }
        toward.normalize();
        for (int n = 0; n < count; n++) {
            final int i = n;
            Vector3f dir = new Vector3f((float) rnd.nextGaussian(), (float) rnd.nextGaussian() * 0.7f, (float) rnd.nextGaussian())
                    .normalize().add(new Vector3f(toward).mul(0.9f)).normalize();
            Location start = from.clone().add(dir.x * 5.0, dir.y * 5.0, dir.z * 5.0);
            Location hang = from.clone().add(dir.x * (9.0 + rnd.nextDouble(2.5)), dir.y * 8.0, dir.z * (9.0 + rnd.nextDouble(2.5)));
            Quaternionf tumble = new Quaternionf().rotateXYZ(rnd.nextFloat() * 6.28f, rnd.nextFloat() * 6.28f, rnd.nextFloat() * 6.28f);
            ItemDisplay shard = world.spawn(start, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(Lullveins.PROP_TAG);
                d.setItemStack(new ItemStack(i % 3 == 0 ? Material.AMETHYST_CLUSTER : Material.AMETHYST_SHARD));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setGlowing(true);
                d.setGlowColorOverride(Color.fromRGB(0xC89BFF));
                d.setViewRange(3.0f);
                d.setTeleportDuration(7);
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.4f), new Quaternionf()));
            });
            // Out of the crystal, growing and tumbling as it goes.
            scheduler.runTaskLater(lv.plugin(), () -> {
                if (shard.isValid()) {
                    shard.teleport(hang);
                    shard.setInterpolationDelay(0);
                    shard.setInterpolationDuration(SHED_FIRST + i * SHED_STEP);
                    shard.setTransformation(new Transformation(new Vector3f(), tumble, new Vector3f(1.8f), new Quaternionf()));
                }
            }, 2L);
            if (i % 4 == 0) {
                scheduler.runTaskLater(lv.plugin(), () -> world.playSound(start, Sound.BLOCK_AMETHYST_CLUSTER_BREAK,
                        SoundCategory.PLAYERS, 1.6f, 0.6f + rnd.nextFloat() * 0.3f), 2L);
            }
            // Then to the player, one after the other.
            int leave = SHED_FIRST + i * SHED_STEP;
            scheduler.runTaskLater(lv.plugin(), () -> {
                if (shard.isValid() && to.isConnected() && world.equals(to.getWorld())) {
                    shard.setTeleportDuration(SHED_FLIGHT);
                    shard.teleport(to.getLocation().add(0, 1.0, 0));
                    shard.setInterpolationDelay(0);
                    shard.setInterpolationDuration(SHED_FLIGHT);
                    shard.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.7f), new Quaternionf()));
                }
            }, leave);
            scheduler.runTaskLater(lv.plugin(), () -> {
                if (shard.isValid()) {
                    shard.remove();
                    landed.accept(i + 1);
                }
            }, leave + SHED_FLIGHT);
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
