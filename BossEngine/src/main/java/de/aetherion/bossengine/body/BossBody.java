package de.aetherion.bossengine.body;

import de.aetherion.bossengine.util.AttributeUtil;

import io.papermc.paper.entity.TeleportFlag;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The body a boss is seen in: a bone tree of modelled parts (one item display each) that stands where the hidden
 * vanilla mob stands, turns with it, walks when it walks and plays a move when the fight asks for one.
 *
 * <p>The mob underneath stays what it was: its path finding, its hit box, its health and what it holds. It is made
 * invisible, its armour is taken off (the protection the armour gave stays as an attribute, so nothing about the
 * fight changes) and what it holds is shown as nothing ({@link BossBodies#unseen}).
 *
 * <p>The parts ride one anchor display that is moved to the mob's feet every tick (the client glides it); a part's
 * pose is a matrix sent every other tick with interpolation, so limbs move in curves and not in steps. Where the
 * body faces is not in that matrix but the yaw of every part itself: the client turns a yaw on an arc, while a
 * turn inside the matrix glides every part on a straight line, so on a quick turn the body folded in and snapped
 * back out (Robb 2026-12-13: "nicht 100% smooth"). The body's
 * size follows the mob's scale attribute, so a boss that hatches small or shrinks as it dies does so in its body.
 *
 * <p>Whoever drives the boss ticks the body ({@link #tick}) and names the moves ({@link #play}); the moves
 * themselves and the walking are {@link BodyMoves}.
 */
public final class BossBody {

    private static final Map<UUID, BossBody> LIVE = new ConcurrentHashMap<>();
    /** Every mob a body ever hid: it stays unseen (and never glows) also after its body burst at its death. */
    private static final java.util.Set<UUID> UNSEEN = ConcurrentHashMap.newKeySet();

    /** The body of this mob, or null when it has none. */
    public static BossBody of(Entity mob) {
        return mob == null ? null : LIVE.get(mob.getUniqueId());
    }

    /**
     * Gives {@code mob} the modelled body of {@code id}. Null when the catalog has none (the boss keeps its old
     * look); the body it already has when it was dressed before.
     */
    public static BossBody dress(Plugin plugin, LivingEntity mob, String id) {
        return dress(plugin, mob, id, 0f);
    }

    /**
     * As {@link #dress(Plugin, LivingEntity, String)}, with the view range of its parts (a display's view range,
     * times 64 blocks). The monsters of the world (Wardrobe) are seen nearer than a boss: there are many of them.
     * 0 or less keeps a boss's own range.
     */
    public static BossBody dress(Plugin plugin, LivingEntity mob, String id, float viewRange) {
        if (plugin == null || mob == null || !mob.isValid()) {
            return null;
        }
        BossBody have = LIVE.get(mob.getUniqueId());
        if (have != null && !have.removed) {
            if (have.mob == mob && have.mob.isValid()) {
                return have;
            }
            // the same boss came back as a new entity (its chunk was unloaded and loaded again)
            have.remove();
        }
        BossBodies.Spec spec = BossBodies.spec(id);
        if (spec == null) {
            return null;
        }
        BossBody body = new BossBody(plugin, mob, spec);
        body.viewRange = viewRange;
        LIVE.put(mob.getUniqueId(), body);
        body.hideMob();
        body.build();
        return body;
    }

    /** Server stop or reload: every body goes, the mobs stay as they are. */
    public static void removeAll() {
        for (BossBody body : new ArrayList<>(LIVE.values())) {
            body.remove();
        }
        LIVE.clear();
        UNSEEN.clear();
    }

    /** The mob is shown as itself again (its body was taken off for good, not burst): it may be seen and glow. */
    public static void forget(Entity mob) {
        if (mob != null) {
            UNSEEN.remove(mob.getUniqueId());
        }
    }

    /** True for a mob that is (or was) shown as a modelled body: nothing may make it visible or glowing again. */
    public static boolean unseen(Entity mob) {
        return mob != null && UNSEEN.contains(mob.getUniqueId());
    }

    /**
     * What {@code setGlowing} was. A boss in a modelled body is lit to full instead (see {@link #glow(boolean)}):
     * no outline on its parts, and never one on the hidden mob (a glowing unseen mob shows its vanilla shape).
     */
    public static void glow(LivingEntity mob, boolean on) {
        if (mob == null) {
            return;
        }
        if (unseen(mob)) {
            BossBody body = LIVE.get(mob.getUniqueId());
            if (body != null) {
                body.glow(on);
            }
            if (mob.isGlowing()) {
                mob.setGlowing(false);
            }
            return;
        }
        if (mob.isGlowing() != on) {
            mob.setGlowing(on);
        }
    }

    static final class Part {
        final String name;
        final int bone;
        final ItemStack item;
        final Vector3f center;
        final float scale;
        final boolean bright;
        final Matrix4f last = new Matrix4f().zero();
        ItemDisplay entity;
        boolean hidden;
        /** Let go of: it lies where it fell and no longer follows its bone. */
        boolean shed;

        Part(String name, int bone, ItemStack item, Vector3f center, float scale, boolean bright) {
            this.name = name;
            this.bone = bone;
            this.item = item;
            this.center = center;
            this.scale = scale;
            this.bright = bright;
        }
    }

    private static final Quaternionf HALF_TURN = new Quaternionf().rotateY((float) Math.PI);

    private final Plugin plugin;
    private final LivingEntity mob;
    private final BossBodies.Spec spec;
    private final BodyMoves moves;

    /* bones: index 0 is the root, catalog bone i is index i */
    final String[] boneName;
    final int[] parent;
    final Vector3f[] pivot;
    final Quaternionf[] rest;
    /** Animated every tick by {@link BodyMoves}. */
    final Quaternionf[] rot;
    final Vector3f[] off;
    private final Quaternionf[] worldRot;
    private final Vector3f[] worldPos;
    private final Map<String, Integer> boneIndex = new HashMap<>();
    private final List<Part> parts = new ArrayList<>();

    /* what the moves read and write */
    /** Heading of the body in Minecraft yaw degrees (follows the mob's body, eased). */
    float heading;
    /** Whole body up or down, in blocks at the body's own size. */
    float lift;
    /** Whole body tipped forward (negative) or back, and to a side, in degrees. */
    float lean;
    float tilt;
    /** Blocks a tick over the ground, eased. */
    float speed;
    /** Runs on with the ground covered: the phase of the walk. */
    float stride;
    /** Where the head wants to look, relative to the body, in rig degrees (left and up are positive). */
    float lookYaw;
    float lookPitch;
    int age;
    /** 1 right after a hit, 0 a few ticks later: the flinch. */
    float flinch;

    private ItemDisplay anchor;
    private boolean removed;
    private boolean shattering;
    private double lastX;
    private double lastZ;
    private boolean placed;
    private int flash;
    private boolean glowing;
    private boolean faced;
    private float presence = 1f;
    private float sink;
    private boolean dirty = true;
    /** The yaw the parts were last turned to (see {@link #turn}); NaN = not yet. */
    private float shownHeading = Float.NaN;
    private final double templateScale;
    /** The parts' view range (see {@link #dress(Plugin, LivingEntity, String, float)}); 0 = a boss's own. */
    private float viewRange;
    /**
     * Every how many ticks the pose is sent: 2 for a fight (and for a monster somebody stands next to), more for a
     * monster further off, 0 for one nobody is near (it follows its mob and keeps the pose it had).
     */
    private int every = 2;

    private BossBody(Plugin plugin, LivingEntity mob, BossBodies.Spec spec) {
        this.plugin = plugin;
        this.mob = mob;
        this.spec = spec;
        int n = spec.bones().size() + 1;
        boneName = new String[n];
        parent = new int[n];
        pivot = new Vector3f[n];
        rest = new Quaternionf[n];
        rot = new Quaternionf[n];
        off = new Vector3f[n];
        worldRot = new Quaternionf[n];
        worldPos = new Vector3f[n];
        boneName[0] = "root";
        parent[0] = -1;
        pivot[0] = new Vector3f();
        rest[0] = new Quaternionf();
        for (int i = 0; i < n; i++) {
            rot[i] = new Quaternionf();
            off[i] = new Vector3f();
            worldRot[i] = new Quaternionf();
            worldPos[i] = new Vector3f();
        }
        for (int i = 1; i < n; i++) {
            BossBodies.BoneSpec b = spec.bones().get(i - 1);
            boneName[i] = b.name();
            parent[i] = Math.max(0, Math.min(i - 1, b.parent()));
            pivot[i] = new Vector3f(b.x(), b.y(), b.z());
            rest[i] = euler(b.rx(), b.ry(), b.rz());
            boneIndex.put(b.name(), i);
        }
        for (BossBodies.PartSpec p : spec.parts()) {
            Part part = new Part(p.name(), Math.max(0, Math.min(n - 1, p.bone())), BossBodies.model(p.cmd()),
                    new Vector3f(p.ox(), p.oy(), p.oz()), p.scale(), p.bright());
            part.hidden = p.alt();      // another look of a part (a bow at full draw): unseen until the fight shows it
            parts.add(part);
        }
        this.templateScale = Math.max(0.01, spec.scaleRef());
        this.heading = mob.getBodyYaw();
        this.moves = new BodyMoves(this, spec.clips());
    }

    /** Rig angles as everywhere in the forge: yaw about y (left is positive), then pitch, then roll. */
    static Quaternionf euler(float pitchDeg, float yawDeg, float rollDeg) {
        Quaternionf q = new Quaternionf();
        if (yawDeg != 0f) {
            q.rotateY((float) Math.toRadians(yawDeg));
        }
        if (pitchDeg != 0f) {
            q.rotateX((float) Math.toRadians(-pitchDeg));
        }
        if (rollDeg != 0f) {
            q.rotateZ((float) Math.toRadians(rollDeg));
        }
        return q;
    }

    /* ================================================================== what the fight calls */

    public String id() {
        return spec.id();
    }

    public boolean alive() {
        return !removed && !shattering;
    }

    /** Index of a bone by its name, -1 when this body has none of that name. */
    int bone(String name) {
        Integer i = boneIndex.get(name);
        return i == null ? -1 : i;
    }

    /** Height of the hips over the ground at size 1, in blocks: what {@link #lift} is measured against. */
    float hipHeight() {
        int hips = bone("hips");
        return hips < 0 ? 1f : Math.max(0.2f, pivot[hips].y);
    }

    /**
     * Starts a move by name ("windup", "strike", "slam", "roar", "stagger", "draw", "loose", "reach", "snap",
     * "spread", "leap", "death"); it runs for {@code ticks}. A move that holds its last pose (a windup, a stagger,
     * death) stays until the next move or {@link #release}.
     */
    public void play(String move, int ticks) {
        if (alive()) {
            moves.play(move, Math.max(2, ticks));
            dirty = true;
        }
    }

    /** Lets a held move go: the body eases back to standing or walking. */
    public void release() {
        moves.release();
    }

    public boolean playing(String move) {
        return moves.playing(move);
    }

    /** The boss was hit: a flinch and a blink of full light over the whole body. */
    public void hurt() {
        if (!alive()) {
            return;
        }
        flinch = 1f;
        if (flash <= 0) {
            flash = 3;
            for (Part part : parts) {
                if (!part.bright && part.entity != null && part.entity.isValid()) {
                    part.entity.setBrightness(new Display.Brightness(15, 15));
                }
            }
        }
    }

    /** A blink of full light over the whole body for {@code ticks} (no flinch): something in it just lit up. */
    public void flash(int ticks) {
        if (!alive()) {
            return;
        }
        boolean lit = flash > 0;
        flash = Math.max(flash, Math.max(1, ticks));
        if (!lit) {
            for (Part part : parts) {
                if (!part.bright && part.entity != null && part.entity.isValid()) {
                    part.entity.setBrightness(new Display.Brightness(15, 15));
                }
            }
        }
    }

    /** The whole body at this share of its size (1 = as it is): it grows into a fight or shrinks out of one. */
    public void presence(float share) {
        float next = clamp(share, 0.01f, 4f);
        if (next != presence) {
            presence = next;
            dirty = true;
        }
    }

    /**
     * The whole body this many blocks under (negative) or over where its mob stands: it comes up out of the ground
     * while the mob underneath stays where the fight needs it.
     */
    public void sink(float blocks) {
        if (blocks != sink) {
            sink = blocks;
            dirty = true;
        }
    }

    /**
     * What an outline was: the whole body lit to full while it is "glowing" (charged, raging). Never the game's
     * glow outline: that is drawn through the ground and through every wall (Robb: "man sieht die immer, auch unter
     * der erde. wirkt nich so clean").
     */
    public void glow(boolean on) {
        if (glowing == on || removed) {
            return;
        }
        glowing = on;
        if (flash > 0) {
            return;     // a blink is running: its end leaves the light as this says
        }
        for (Part part : parts) {
            if (!part.bright && part.entity != null && part.entity.isValid()) {
                part.entity.setBrightness(on ? new Display.Brightness(15, 15) : null);
            }
        }
    }

    /**
     * How much of this body is drawn from now on: every how many ticks the pose is sent (2 = as a boss, the
     * least), or 0 for none at all (the body follows its mob and holds its pose). Set by whoever drives it.
     */
    public void detail(int everyTicks) {
        int next = everyTicks <= 0 ? 0 : Math.max(2, everyTicks);
        if (next != every) {
            every = next;
            dirty = true;
        }
    }

    /** How many parts this body shows (one item display each, besides the anchor they ride). */
    public int partCount() {
        return parts.size();
    }

    /**
     * Turns the body to this Minecraft yaw for the coming tick, in place of following the mob's own body (a mob
     * without path finding, moved by hand, has a body that lags far behind where it is turned).
     */
    public void face(float yaw) {
        heading = yaw;
        faced = true;
    }

    /** Takes a part away for good (a helm struck off) or puts it back. */
    public void hide(String part, boolean hidden) {
        for (Part p : parts) {
            if (p.name.equals(part) || p.name.startsWith(part + "_")) {
                p.hidden = hidden;
                dirty = true;
            }
        }
    }

    /**
     * The body lets go of a part (the axe falls out of a dying hand): it drops to the ground beside the body, tips
     * over and lies there until the body goes. True when there was such a part.
     */
    public boolean shed(String part, int ticks) {
        if (!alive()) {
            return false;
        }
        boolean any = false;
        computeBones();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (Part p : parts) {
            if (p.shed || p.hidden || !(p.name.equals(part) || p.name.startsWith(part + "_"))) {
                continue;
            }
            ItemDisplay d = p.entity;
            if (d == null || !d.isValid()) {
                continue;
            }
            Matrix4f now = partMatrix(p);
            Vector3f at = new Vector3f();
            now.getTranslation(at);
            Vector3f out = new Vector3f(at.x, 0f, at.z);
            if (out.lengthSquared() < 0.01f) {
                out.set((float) rng.nextGaussian(), 0f, (float) rng.nextGaussian());
            }
            out.normalize().mul(0.5f + rng.nextFloat() * 0.5f);
            p.shed = true;
            d.leaveVehicle();
            // lying flat on the ground a step further out, at the size it had
            Matrix4f lying = new Matrix4f()
                    .translate(at.x + out.x, 0.12f * size(), at.z + out.z)
                    .rotateY(rng.nextFloat() * 1.2f - 0.6f)
                    .rotateX((float) (Math.PI / 2))
                    .scale(p.scale * size());
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(Math.max(3, ticks));
            d.setTransformationMatrix(lying);
            p.last.set(lying);
            any = true;
        }
        return any;
    }

    /** Where a named point of the body is in the world right now (a hand, the mouth, a blade's tip). */
    public Location point(String name) {
        BossBodies.PointSpec p = spec.points().get(name);
        Location feet = mob.getLocation();
        if (p == null) {
            return feet.add(0, mob.getHeight() * 0.6, 0);
        }
        computeBones();
        int b = Math.max(0, Math.min(boneName.length - 1, p.bone()));
        Vector3f v = new Vector3f(p.x(), p.y(), p.z());
        worldRot[b].transform(v);
        v.add(worldPos[b]);
        rootMatrix().transformPosition(v);
        return feet.add(v.x, v.y, v.z);
    }

    /**
     * The body bursts: every part flies off on its own and shrinks to nothing. The body is gone afterwards; the
     * mob is left as it is (unseen), for whoever ends the fight to remove.
     */
    public void shatter(int ticks) {
        if (!alive()) {
            return;
        }
        shattering = true;
        int glide = Math.max(4, ticks);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        computeBones();
        for (Part part : parts) {
            ItemDisplay d = part.entity;
            if (d == null || !d.isValid() || part.shed) {
                continue;
            }
            d.leaveVehicle();
            Matrix4f m = partMatrix(part);
            Vector3f at = new Vector3f();
            m.getTranslation(at);
            Vector3f out = new Vector3f(at.x, 0f, at.z);
            if (out.lengthSquared() < 0.01f) {
                out.set((float) rng.nextGaussian(), 0f, (float) rng.nextGaussian());
            }
            out.normalize().mul(1.2f + rng.nextFloat() * 2.2f).mul(Math.max(1f, size() * 0.6f));
            Matrix4f to = new Matrix4f()
                    .translate(at.x + out.x, at.y + 0.6f + rng.nextFloat() * 1.6f, at.z + out.z)
                    .rotateXYZ(rng.nextFloat() * 4f, rng.nextFloat() * 4f, rng.nextFloat() * 4f)
                    .scale(0.02f);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(glide);
            d.setTransformationMatrix(to);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, this::remove, glide + 2L);
    }

    /** The body of this mob goes now (the boss left, was removed or replaced); nothing happens when it has none. */
    public static void drop(Entity mob) {
        BossBody body = of(mob);
        if (body != null) {
            body.remove();
        }
    }

    /**
     * Once a second from the engine: a body whose mob is gone goes too. A body is normally ticked by whoever drives
     * its boss and notices that itself; this is for the boss nobody drives any more.
     */
    public static void sweep() {
        for (BossBody body : new ArrayList<>(LIVE.values())) {
            if (!body.removed && !body.shattering && (!body.mob.isValid() || body.mob.isDead())) {
                body.remove();
            }
        }
    }

    /** Takes the body away. The mob stays unseen: a boss whose body goes is about to go itself. */
    public void remove() {
        if (removed) {
            return;
        }
        removed = true;
        LIVE.remove(mob.getUniqueId(), this);
        for (Part part : parts) {
            if (part.entity != null) {
                part.entity.remove();
                part.entity = null;
            }
        }
        if (anchor != null) {
            anchor.remove();
            anchor = null;
        }
    }

    /* ================================================================== every tick */

    /** Once a tick while the boss lives or dies: follows the mob, moves the bones, sends what changed. */
    public void tick() {
        if (removed || shattering) {
            return;
        }
        try {
            step();
        } catch (RuntimeException failure) {
            // A body that breaks must not take the fight with it: the boss goes on as the bare mob it is underneath.
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Boss body '" + spec.id() + "' failed and was taken off; the boss fights on as its vanilla mob.", failure);
            remove();
            UNSEEN.remove(mob.getUniqueId());
            if (mob.isValid()) {
                mob.setInvisible(false);
            }
        }
    }

    private void step() {
        if (!mob.isValid() || mob.isDead()) {
            remove();
            return;
        }
        age++;
        if (age % 20 == 1) {
            hideMob();
        }
        Location at = mob.getLocation();
        double dx = at.getX() - lastX;
        double dz = at.getZ() - lastZ;
        float moved = placed ? (float) Math.sqrt(dx * dx + dz * dz) : 0f;
        if (moved > 3f) {
            moved = 0f;     // a teleport is not a stride
        }
        lastX = at.getX();
        lastZ = at.getZ();
        placed = true;
        speed += (moved - speed) * 0.35f;
        float size = size();
        stride += moved / Math.max(0.2f, hipHeight() * size) * 2.6f;
        if (!faced) {
            heading = ease(heading, mob.getBodyYaw(), 0.5f);
        }
        faced = false;
        lookYaw = clamp(-wrap(at.getYaw() - heading), -55f, 55f);
        lookPitch = clamp(-at.getPitch(), -30f, 35f);
        if (flinch > 0f) {
            flinch = Math.max(0f, flinch - 0.17f);
        }
        if (flash > 0 && --flash == 0 && !glowing) {
            for (Part part : parts) {
                if (!part.bright && part.entity != null && part.entity.isValid()) {
                    part.entity.setBrightness(null);
                }
            }
        }
        if (anchor == null || !anchor.isValid()) {
            build();
        }
        follow(at);
        turn();
        if (every == 0) {
            // nobody near: it goes where its mob goes and holds the pose it had (nothing else is sent)
            return;
        }
        boolean started = moves.pose();
        if (started || dirty || age % every == 0) {
            // the glide runs two ticks past the next pose (was one): a pose that comes a little late over the
            // network still finds its part moving instead of stopped (Robb 2026-12-13)
            apply(started ? 2 : every + 2);
            dirty = false;
        }
    }

    private float size() {
        double scale = AttributeUtil.getValue(mob, AttributeUtil.scale(), templateScale);
        return (float) (spec.size() * scale / templateScale) * presence;
    }

    private void follow(Location feet) {
        if (anchor == null || !anchor.isValid()) {
            return;
        }
        Location to = feet.clone();
        to.setYaw(0f);
        to.setPitch(0f);
        Location now = anchor.getLocation();
        if (now.getWorld() != to.getWorld()) {
            // the boss changed worlds: the parts cannot ride along, they are built again over there
            teardown();
            build();
            return;
        }
        if (now.distanceSquared(to) < 1.0e-6) {
            return;
        }
        anchor.teleport(to, TeleportFlag.EntityState.RETAIN_PASSENGERS);
    }

    /**
     * Turns every part to where the body faces. Sent every tick it changed, also for a body nobody is near (a yaw
     * is a few bytes); the client glides it over the parts' teleport duration.
     */
    private void turn() {
        if (!Float.isNaN(shownHeading) && Math.abs(wrap(heading - shownHeading)) < 0.5f) {
            return;
        }
        float yaw = wrap(heading);
        for (Part part : parts) {
            ItemDisplay d = part.entity;
            if (d != null && d.isValid() && !part.shed) {
                d.setRotation(yaw, 0f);
            }
        }
        shownHeading = yaw;
    }

    private void teardown() {
        for (Part part : parts) {
            if (part.entity != null) {
                part.entity.remove();
                part.entity = null;
            }
        }
        if (anchor != null) {
            anchor.remove();
            anchor = null;
        }
    }

    private void build() {
        World world = mob.getWorld();
        Location at = mob.getLocation();
        at.setYaw(0f);
        at.setPitch(0f);
        teardown();
        boolean giant = spec.size() > 2f;
        anchor = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setGravity(false);
            d.setInvulnerable(true);
            d.setSilent(true);
            d.setTeleportDuration(2);
            d.setShadowRadius(Math.min(4f, 0.55f * size() * (giant ? 0.5f : 1f)));
            d.setShadowStrength(0.6f);
        });
        computeBones();
        for (Part part : parts) {
            Matrix4f m = partMatrix(part);
            ItemDisplay display = world.spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setGravity(false);
                d.setInvulnerable(true);
                d.setSilent(true);
                d.setItemStack(part.item);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setBillboard(Display.Billboard.FIXED);
                d.setRotation(wrap(heading), 0f);
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(0);
                d.setTeleportDuration(2);
                d.setViewRange(viewRange > 0f ? viewRange : giant ? 2.4f : 1.4f);
                if (part.bright || glowing) {
                    d.setBrightness(new Display.Brightness(15, 15));
                }
                d.setTransformationMatrix(m);
            });
            if (!anchor.addPassenger(display)) {
                display.remove();       // a part that cannot ride would hang in the air behind the boss
                continue;
            }
            part.entity = display;
            part.last.set(m);
        }
        shownHeading = wrap(heading);
    }

    /** The mob nobody is meant to see: invisible, bare, its hands shown empty; what its armour did stays. */
    private void hideMob() {
        conceal(mob);
    }

    /**
     * What {@link #dress} does to the mob, ahead of it: called in the spawn call's own function (before the mob is
     * sent to anybody) for a mob that is dressed in the same tick, so no client ever sees the plain mob, its armour
     * or what it holds for a moment (Robb 2026-12-11: "teilweise immernoch kurz vanilla monster").
     */
    public static void conceal(LivingEntity mob) {
        if (mob == null) {
            return;
        }
        UNSEEN.add(mob.getUniqueId());
        mob.setInvisible(true);
        if (mob.isGlowing()) {
            mob.setGlowing(false);
        }
        EntityEquipment eq = mob.getEquipment();
        if (eq == null) {
            return;
        }
        boolean armoured = worn(eq.getHelmet()) || worn(eq.getChestplate()) || worn(eq.getLeggings()) || worn(eq.getBoots());
        if (armoured) {
            Attribute[] kept = {AttributeUtil.first("GENERIC_ARMOR", "ARMOR"),
                    AttributeUtil.first("GENERIC_ARMOR_TOUGHNESS", "ARMOR_TOUGHNESS")};
            double[] before = new double[kept.length];
            for (int i = 0; i < kept.length; i++) {
                before[i] = kept[i] == null ? 0.0 : AttributeUtil.getValue(mob, kept[i], 0.0);
            }
            eq.setHelmet(null);
            eq.setChestplate(null);
            eq.setLeggings(null);
            eq.setBoots(null);
            for (int i = 0; i < kept.length; i++) {
                if (kept[i] == null) {
                    continue;
                }
                AttributeInstance inst = mob.getAttribute(kept[i]);
                if (inst != null) {
                    double lost = before[i] - inst.getValue();
                    if (lost > 0.001) {
                        inst.setBaseValue(inst.getBaseValue() + lost);
                    }
                }
            }
        }
        ItemStack main = eq.getItemInMainHand();
        if (shown(main)) {
            eq.setItemInMainHand(BossBodies.unseen(main));
            eq.setItemInMainHandDropChance(0f);
        }
        ItemStack offHand = eq.getItemInOffHand();
        if (shown(offHand)) {
            eq.setItemInOffHand(BossBodies.unseen(offHand));
            eq.setItemInOffHandDropChance(0f);
        }
    }

    private static boolean worn(ItemStack item) {
        return item != null && !item.getType().isAir();
    }

    private static boolean shown(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        return !item.hasItemMeta() || !item.getItemMeta().hasCustomModelData()
                || item.getItemMeta().getCustomModelData() != BossBodies.NOTHING;
    }

    /* ================================================================== bones to matrices */

    private void computeBones() {
        worldRot[0].set(rot[0]);
        worldPos[0].set(off[0]);
        for (int i = 1; i < boneName.length; i++) {
            int p = parent[i];
            Vector3f local = new Vector3f(pivot[i]).add(off[i]);
            worldRot[p].transform(local);
            worldPos[i].set(worldPos[p]).add(local);
            worldRot[i].set(worldRot[p]).mul(rest[i]).mul(rot[i]);
        }
    }

    /** The whole body in the world's directions: where it faces, then its pose (for points in the world). */
    private Matrix4f rootMatrix() {
        return new Matrix4f().rotateY((float) Math.toRadians(-heading)).mul(poseMatrix());
    }

    /**
     * The whole body as its parts carry it: without where it faces, which is each part's own yaw ({@link #turn}).
     * A turn about y and the lift along y commute, so the world's matrix is {@link #rootMatrix}.
     */
    private Matrix4f poseMatrix() {
        float k = size();
        return new Matrix4f()
                .translate(0f, sink, 0f)
                .rotateX((float) Math.toRadians(-lean))
                .rotateZ((float) Math.toRadians(tilt))
                .scale(k)
                .translate(0f, lift, 0f);
    }

    private Matrix4f partMatrix(Part part) {
        if (part.hidden) {
            return new Matrix4f().translate(0f, 0.5f, 0f).scale(0.0001f);
        }
        Matrix4f m = poseMatrix();
        m.translate(worldPos[part.bone]).rotate(worldRot[part.bone]);
        m.translate(part.center).rotate(HALF_TURN);
        m.scale(part.scale);
        return m;
    }

    private void apply(int interpolation) {
        computeBones();
        for (Part part : parts) {
            ItemDisplay d = part.entity;
            if (d == null || !d.isValid() || part.shed) {
                continue;
            }
            Matrix4f m = partMatrix(part);
            if (m.equals(part.last, 0.0012f)) {
                continue;
            }
            part.last.set(m);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(interpolation);
            d.setTransformationMatrix(m);
        }
    }

    /* ================================================================== angles */

    static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d > 180f) {
            d -= 360f;
        } else if (d < -180f) {
            d += 360f;
        }
        return d;
    }

    static float ease(float from, float to, float share) {
        return from + wrap(to - from) * share;
    }

    static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
