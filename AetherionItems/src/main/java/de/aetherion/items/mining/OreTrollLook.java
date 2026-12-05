package de.aetherion.items.mining;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Tiny Ore Troll's own body and voice (Robb 2026-12-05: "ore troll, auch evt custom machen. also, eigenes
 * model / evt sounds?"). The troll stays the baby zombie it was: its walking, its hits and its hit box are the
 * zombie's. The zombie is unseen and silent, and six item displays ride it: trunk, head, two arms, two legs, the
 * models of {@code AetherionItems/tools/gen_mob_models.py}. Every tick they are posed from what the zombie does:
 * it waddles as fast as it moves, looks at whom it hunts, throws its fists up when it lands a hit, flinches when
 * it is struck, climbs out of the ground when it appears and falls to rubble when it dies (no vanilla death puff:
 * the zombie is taken away before it would come).
 *
 * <p>Troll space as in the generator: 16 px = 1 block, the origin on the ground between its feet, +z its front,
 * +x its left. Each part's model has its joint at the display's origin.
 */
final class OreTrollLook {

    static final String TAG = "ae_ore_troll_part";

    private static final Material BASE = Material.POPPED_CHORUS_FRUIT;
    private static final int CMD_BODY = 8701;
    private static final int CMD_HEAD = 8702;
    private static final int CMD_ARM_L = 8703;
    private static final int CMD_ARM_R = 8704;
    private static final int CMD_LEG_L = 8705;
    private static final int CMD_LEG_R = 8706;
    private static final int CMD_CHUNK = 8707;

    private static final int BODY = 0;
    private static final int HEAD = 1;
    private static final int ARM_L = 2;
    private static final int ARM_R = 3;
    private static final int LEG_L = 4;
    private static final int LEG_R = 5;
    private static final int[] CODES = {CMD_BODY, CMD_HEAD, CMD_ARM_L, CMD_ARM_R, CMD_LEG_L, CMD_LEG_R};
    /** The joints in px, as PIVOTS in gen_mob_models.py. */
    private static final float[][] PIVOT = {
            {0f, 3.6f, 0f}, {0f, 9.8f, 1f}, {5.2f, 9.2f, 0f}, {-5.2f, 9.2f, 0f}, {2.6f, 3.6f, 0f}, {-2.6f, 3.6f, 0f}
    };

    private static final float PX = 1f / 16f;
    /** The model is a block tall with its copper hair; the troll is a little smaller. */
    private static final float SIZE = 0.8f;
    /** Where a baby zombie's passengers sit, above its feet. */
    private static final float RIDE = 1.00625f;
    private static final float HALF_TURN = (float) Math.PI;

    private static final int RISE_TICKS = 12;
    private static final int PUNCH_TICKS = 9;
    private static final int FLINCH_TICKS = 6;
    private static final int RUBBLE_TICKS = 18;

    private static final String SOUND_SPAWN = "aetherion:mob.troll.spawn";
    private static final String SOUND_IDLE = "aetherion:mob.troll.idle";
    private static final String SOUND_ATTACK = "aetherion:mob.troll.attack";
    private static final String SOUND_HURT = "aetherion:mob.troll.hurt";
    private static final String SOUND_DEATH = "aetherion:mob.troll.death";

    private final JavaPlugin plugin;
    private final Map<UUID, Rig> rigs = new ConcurrentHashMap<>();
    private final List<Rubble> rubble = new ArrayList<>();

    private static final class Rig {
        final LivingEntity troll;
        final ItemDisplay[] parts = new ItemDisplay[CODES.length];
        double lastX;
        double lastZ;
        int age;
        /** Walk cycle (radians) and how much of it shows, 0 standing to 1 running. */
        float stride;
        float walk;
        int punch;
        int flinch;
        int nextVoice;
        /** Not before this age are lost parts put on again (so a troll that cannot carry them is not tried every tick). */
        int mendAt;

        Rig(LivingEntity troll) {
            this.troll = troll;
            Location at = troll.getLocation();
            this.lastX = at.getX();
            this.lastZ = at.getZ();
            this.nextVoice = 70 + ThreadLocalRandom.current().nextInt(80);
        }
    }

    /** What is left of a troll: its parts and a few lumps of rock, falling apart, then gone. */
    private static final class Rubble {
        final List<ItemDisplay> pieces = new ArrayList<>();
        final List<Matrix4f> landed = new ArrayList<>();
        int age;
    }

    OreTrollLook(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    /** Hides the zombie and puts the troll on it; it climbs out of the ground with a crack and a chuckle. */
    void dress(LivingEntity troll) {
        if (troll == null || !troll.isValid() || rigs.containsKey(troll.getUniqueId())) {
            return;
        }
        troll.setInvisible(true);
        troll.setSilent(true);
        Rig rig = new Rig(troll);
        build(rig);
        rigs.put(troll.getUniqueId(), rig);
        sound(troll.getLocation(), SOUND_SPAWN, 1.0f, 1.0f);
    }

    /** It landed a hit: fists up, fists down. */
    void punch(Entity troll) {
        Rig rig = troll == null ? null : rigs.get(troll.getUniqueId());
        if (rig != null && rig.punch <= 0) {
            rig.punch = PUNCH_TICKS;
            sound(troll.getLocation(), SOUND_ATTACK, 0.9f, pitch());
        }
    }

    /** It was struck (and lives): it flinches and yelps. */
    void flinch(Entity troll) {
        Rig rig = troll == null ? null : rigs.get(troll.getUniqueId());
        if (rig != null) {
            rig.flinch = FLINCH_TICKS;
            sound(troll.getLocation(), SOUND_HURT, 0.9f, pitch());
        }
    }

    /**
     * It died: its parts fall apart where it stood with a few lumps of rock among them, and the zombie under it is
     * gone on the next tick, before its death puff.
     */
    void crumble(LivingEntity troll) {
        if (troll == null) {
            return;
        }
        Rig rig = rigs.remove(troll.getUniqueId());
        if (rig == null) {
            return;
        }
        Location feet = troll.getLocation();
        float yaw = troll.getBodyYaw();
        sound(feet, SOUND_DEATH, 1.0f, 1.0f);
        Rubble heap = new Rubble();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < rig.parts.length; i++) {
            ItemDisplay part = rig.parts[i];
            if (part == null || !part.isValid()) {
                continue;
            }
            // a passenger that gets off stays where it rode: the same matrices still fit
            part.leaveVehicle();
            float[] p = PIVOT[i];
            Matrix4f lie = new Matrix4f()
                    .translate(0f, -RIDE, 0f)
                    .rotateY((float) Math.toRadians(-yaw))
                    .translate(p[0] * PX * SIZE * 1.7f + (float) random.nextDouble(-0.12, 0.12), 0.1f + i * 0.015f,
                            p[2] * PX * SIZE + (float) random.nextDouble(-0.25, 0.25))
                    .rotateY((float) random.nextDouble(-1.6, 1.6))
                    .rotateX((float) (Math.PI / 2 * (random.nextBoolean() ? 1 : -1)))
                    .scale(SIZE * 0.9f)
                    .rotateY(HALF_TURN);
            heap.pieces.add(part);
            heap.landed.add(lie);
        }
        World world = feet.getWorld();
        Location middle = feet.clone().add(0, RIDE, 0);
        middle.setYaw(0f);
        middle.setPitch(0f);
        for (int i = 0; i < 6; i++) {
            double turn = Math.PI * 2 * i / 6 + random.nextDouble(-0.4, 0.4);
            float far = (float) random.nextDouble(0.45, 0.95);
            Matrix4f from = new Matrix4f().translate(0f, -RIDE + 0.4f, 0f).scale(0.5f);
            ItemDisplay lump = world.spawn(middle, ItemDisplay.class, d -> {
                prepare(d, CMD_CHUNK);
                d.setTransformationMatrix(from);
            });
            heap.pieces.add(lump);
            heap.landed.add(new Matrix4f()
                    .translate((float) Math.cos(turn) * far, -RIDE + 0.09f, (float) Math.sin(turn) * far)
                    .rotateY((float) random.nextDouble(-3.0, 3.0))
                    .rotateX((float) random.nextDouble(-2.0, 2.0))
                    .scale((float) random.nextDouble(0.55, 0.9)));
        }
        rubble.add(heap);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            troll.remove();
        });
    }

    /** Everything this drew, gone (plugin stop). */
    void shutdown() {
        for (Rig rig : rigs.values()) {
            strip(rig);
        }
        rigs.clear();
        for (Rubble heap : rubble) {
            for (ItemDisplay piece : heap.pieces) {
                piece.remove();
            }
        }
        rubble.clear();
    }

    private void tick() {
        if (!rigs.isEmpty()) {
            Iterator<Rig> it = rigs.values().iterator();
            while (it.hasNext()) {
                Rig rig = it.next();
                if (!rig.troll.isValid() || rig.troll.isDead()) {
                    strip(rig);
                    it.remove();
                    continue;
                }
                pose(rig);
            }
        }
        if (!rubble.isEmpty()) {
            Iterator<Rubble> it = rubble.iterator();
            while (it.hasNext()) {
                Rubble heap = it.next();
                heap.age++;
                if (heap.age == 2) {
                    // one glide to where each piece comes to lie
                    for (int i = 0; i < heap.pieces.size(); i++) {
                        glide(heap.pieces.get(i), heap.landed.get(i), 7);
                    }
                } else if (heap.age == RUBBLE_TICKS - 6) {
                    for (int i = 0; i < heap.pieces.size(); i++) {
                        glide(heap.pieces.get(i), new Matrix4f(heap.landed.get(i)).scale(0.01f), 5);
                    }
                } else if (heap.age >= RUBBLE_TICKS) {
                    for (ItemDisplay piece : heap.pieces) {
                        piece.remove();
                    }
                    it.remove();
                }
            }
        }
    }

    private void build(Rig rig) {
        Location at = rig.troll.getLocation();
        at.setYaw(0f);
        at.setPitch(0f);
        Matrix4f hidden = new Matrix4f().translate(0f, -RIDE, 0f).scale(0.01f);
        for (int i = 0; i < CODES.length; i++) {
            int code = CODES[i];
            boolean trunk = i == BODY;
            ItemDisplay part = at.getWorld().spawn(at, ItemDisplay.class, d -> {
                prepare(d, code);
                d.setTransformationMatrix(hidden);
                if (trunk) {
                    d.setShadowRadius(0.32f);
                    d.setShadowStrength(0.6f);
                }
            });
            if (!rig.troll.addPassenger(part)) {
                part.remove();
                continue;
            }
            rig.parts[i] = part;
        }
    }

    private static void prepare(ItemDisplay d, int code) {
        ItemStack item = new ItemStack(BASE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(code);
            item.setItemMeta(meta);
        }
        d.setItemStack(item);
        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        d.setBillboard(Display.Billboard.FIXED);
        d.setPersistent(false);
        d.setGravity(false);
        d.setInvulnerable(true);
        d.setSilent(true);
        d.setRotation(0f, 0f);
        d.setViewRange(1.0f);
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(0);
        d.setTeleportDuration(2);
        d.addScoreboardTag(TAG);
    }

    private static void strip(Rig rig) {
        for (ItemDisplay part : rig.parts) {
            if (part != null) {
                part.remove();
            }
        }
        java.util.Arrays.fill(rig.parts, null);
    }

    private void pose(Rig rig) {
        LivingEntity troll = rig.troll;
        // a part that was lost (a chunk came back without it) is put on again
        rig.age++;
        if (rig.age >= rig.mendAt) {
            for (ItemDisplay part : rig.parts) {
                if (part == null || !part.isValid() || !troll.equals(part.getVehicle())) {
                    rig.mendAt = rig.age + 20;
                    strip(rig);
                    build(rig);
                    break;
                }
            }
        }
        Location at = troll.getLocation();
        double dx = at.getX() - rig.lastX;
        double dz = at.getZ() - rig.lastZ;
        rig.lastX = at.getX();
        rig.lastZ = at.getZ();
        float speed = (float) Math.min(1.0, Math.sqrt(dx * dx + dz * dz));
        float want = Math.min(1f, speed / 0.07f);
        rig.walk += (want - rig.walk) * 0.45f;
        rig.stride += Math.min(1.15f, speed * 13f);
        if (rig.punch > 0) {
            rig.punch--;
        }
        if (rig.flinch > 0) {
            rig.flinch--;
        }
        if (--rig.nextVoice <= 0) {
            rig.nextVoice = 90 + ThreadLocalRandom.current().nextInt(120);
            sound(at, SOUND_IDLE, 0.7f, pitch());
        }

        float yaw = troll.getBodyYaw();
        float step = (float) Math.sin(rig.stride);
        float walk = rig.walk;
        // climbing out of the ground: from small and sunk to full size, with a little overshoot
        float rise = Math.min(1f, rig.age / (float) RISE_TICKS);
        float grown = rise >= 1f ? 1f : (float) (1.0 - Math.pow(1.0 - rise, 3)) * (1f + 0.18f * (float) Math.sin(rise * Math.PI));
        float sunk = (1f - rise) * (1f - rise) * 0.55f;
        // struck: squashed for a blink, leaning back
        float hit = rig.flinch / (float) FLINCH_TICKS;
        float wide = 1f + 0.16f * hit;
        float tall = 1f - 0.2f * hit;
        float bob = Math.abs(step) * 0.6f * PX * walk;
        float lean = 0.14f * walk - 0.32f * hit;
        // the fists: up over the head, then down hard, then back
        float swing = 0f;
        if (rig.punch > 0) {
            float t = 1f - rig.punch / (float) PUNCH_TICKS;
            swing = t < 0.35f ? -2.5f * (t / 0.35f) : t < 0.6f ? -2.5f + 1.7f * ((t - 0.35f) / 0.25f) : -0.8f * (1f - (t - 0.6f) / 0.4f);
            lean += t < 0.35f ? -0.15f * (t / 0.35f) : 0.3f * (1f - t);
        }
        float stretch = -2.4f * (1f - rise);

        Matrix4f root = new Matrix4f()
                .translate(0f, -RIDE - sunk + bob, 0f)
                .rotateY((float) Math.toRadians(-yaw))
                .rotateZ(step * 0.09f * walk)
                .scale(SIZE * grown * wide, SIZE * grown * tall, SIZE * grown * wide);
        Matrix4f trunk = joint(new Matrix4f(root), BODY).rotateX(lean);

        float[] look = lookAt(troll, yaw);
        float tilt = (float) Math.sin(rig.age * 0.07) * 0.07f * (1f - walk);
        Matrix4f head = from(new Matrix4f(trunk), BODY, HEAD)
                .rotateY(look[0]).rotateX(look[1] + 0.1f * walk - 0.25f * hit).rotateZ(tilt);
        float sway = (float) Math.sin(rig.age * 0.11) * 0.05f;
        Matrix4f armL = from(new Matrix4f(trunk), BODY, ARM_L)
                .rotateZ(0.1f + 0.35f * hit).rotateX(-step * 0.55f * walk + sway + swing + stretch);
        Matrix4f armR = from(new Matrix4f(trunk), BODY, ARM_R)
                .rotateZ(-0.1f - 0.35f * hit).rotateX(step * 0.55f * walk - sway + swing + stretch);
        Matrix4f legL = joint(new Matrix4f(root), LEG_L).rotateX(step * 0.6f * walk);
        Matrix4f legR = joint(new Matrix4f(root), LEG_R).rotateX(-step * 0.6f * walk);

        show(rig.parts[BODY], trunk);
        show(rig.parts[HEAD], head);
        show(rig.parts[ARM_L], armL);
        show(rig.parts[ARM_R], armR);
        show(rig.parts[LEG_L], legL);
        show(rig.parts[LEG_R], legR);
    }

    /** Moves to a joint that hangs on the root. */
    private static Matrix4f joint(Matrix4f m, int part) {
        float[] p = PIVOT[part];
        return m.translate(p[0] * PX, p[1] * PX, p[2] * PX);
    }

    /** Moves from one joint to a joint that hangs on it. */
    private static Matrix4f from(Matrix4f m, int parent, int part) {
        float[] a = PIVOT[parent];
        float[] b = PIVOT[part];
        return m.translate((b[0] - a[0]) * PX, (b[1] - a[1]) * PX, (b[2] - a[2]) * PX);
    }

    /** How far the head turns and nods to look at whom the troll hunts (radians: to its left, down). */
    private static float[] lookAt(LivingEntity troll, float bodyYaw) {
        if (!(troll instanceof Mob mob) || mob.getTarget() == null || !mob.getTarget().isValid()
                || !mob.getTarget().getWorld().equals(troll.getWorld())) {
            return new float[] {0f, 0f};
        }
        Location eye = mob.getTarget().getEyeLocation();
        Location own = troll.getLocation();
        double dx = eye.getX() - own.getX();
        double dy = eye.getY() - (own.getY() + 0.65);
        double dz = eye.getZ() - own.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat < 0.05) {
            return new float[] {0f, 0f};
        }
        // Minecraft's yaw: 0 looks along +z, 90 along -x
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float turn = yaw - bodyYaw;
        while (turn > 180f) {
            turn -= 360f;
        }
        while (turn < -180f) {
            turn += 360f;
        }
        turn = Math.max(-50f, Math.min(50f, turn));
        float nod = (float) Math.toDegrees(-Math.atan2(dy, flat));
        nod = Math.max(-40f, Math.min(25f, nod));
        return new float[] {(float) Math.toRadians(-turn), (float) Math.toRadians(nod)};
    }

    /** An item display draws its item turned half round: turn it back, then glide there within the tick. */
    private static void show(ItemDisplay part, Matrix4f pose) {
        if (part == null || !part.isValid()) {
            return;
        }
        glide(part, pose.rotateY(HALF_TURN), 1);
    }

    private static void glide(ItemDisplay part, Matrix4f to, int ticks) {
        if (part == null || !part.isValid()) {
            return;
        }
        part.setInterpolationDelay(0);
        part.setInterpolationDuration(ticks);
        part.setTransformationMatrix(to);
    }

    private static float pitch() {
        return 0.94f + ThreadLocalRandom.current().nextFloat() * 0.14f;
    }

    private static void sound(Location at, String key, float volume, float pitch) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        at.getWorld().playSound(at, key, SoundCategory.HOSTILE, volume, pitch);
    }
}
