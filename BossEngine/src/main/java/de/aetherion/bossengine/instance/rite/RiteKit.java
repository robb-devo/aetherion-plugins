package de.aetherion.bossengine.instance.rite;

import de.aetherion.core.api.HudStage;

import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.combat.Openings;
import de.aetherion.bossengine.body.BossBody;
import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.bossengine.model.BossPhase;
import de.aetherion.bossengine.skill.t2.T2Mechanics;
import de.aetherion.bossengine.util.TextUtil;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;

import net.kyori.adventure.title.Title;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.MobGoals;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One kit per Borderlands rite boss. Each kit owns everything you see of its boss: how it arrives, what it wears,
 * its signature move, how its generic skills (slam, ring, shots) look, its phase change and its death. Nothing is
 * shared between kits but this lifecycle and the {@link Stage} toolkit, so no two bosses look alike.
 *
 * <p>Damage numbers of the signature moves are the old ones; this is a visual overhaul, not a rebalance.
 */
public abstract class RiteKit {

    protected static final Color WHITE = Color.fromRGB(0xFFFFFF);
    private static final Color CRACK_DARK = Color.fromRGB(0x0C0A0A);
    protected static final int FLASH = 8;
    protected static final double REACH = 28.0;
    /** Ticks a rite boss stays open (combat-system opening bonus) after its signature lands. */
    private static final int OPENING_TICKS = 30;

    private static final Map<UUID, RiteKit> LIVE = new ConcurrentHashMap<>();

    public static boolean owns(BossInstance instance) {
        return switch (idOf(instance)) {
            case "hollow_lurker", "bridge_troll", "mcnugget", "skuldugery" -> true;
            default -> false;
        };
    }

    /** The kit of this boss, created on first use; null for anyone who is not a rite boss. */
    public static RiteKit of(BossInstance instance) {
        if (!owns(instance)) {
            return null;
        }
        return LIVE.computeIfAbsent(instance.getInstanceId(), ignored -> switch (idOf(instance)) {
            case "hollow_lurker" -> new LurkerKit(instance);
            case "bridge_troll" -> new TrollKit(instance);
            case "mcnugget" -> new NuggetKit(instance);
            default -> new SkullKit(instance);
        });
    }

    /** The kit this boss already has, or null; never makes one (a dead boss must not get a new kit). */
    public static RiteKit peek(BossInstance instance) {
        return instance == null ? null : LIVE.get(instance.getInstanceId());
    }

    /**
     * A minion's vanilla bow is about to shoot. True when its boss's kit shoots for it (the archer's guard draw his
     * bow and loose his arrows): the vanilla arrow must then not fly.
     */
    public static boolean guardShoots(de.aetherion.bossengine.util.BossKeys keys, LivingEntity shooter) {
        if (keys == null || shooter == null) {
            return false;
        }
        String owner = shooter.getPersistentDataContainer().get(keys.minionKey(),
                org.bukkit.persistence.PersistentDataType.STRING);
        if (owner == null) {
            return false;
        }
        try {
            RiteKit kit = LIVE.get(UUID.fromString(owner));
            return kit != null && kit.guardFires(shooter);
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    public static void drop(BossInstance instance) {
        if (instance == null) {
            return;
        }
        RiteKit kit = LIVE.remove(instance.getInstanceId());
        if (kit != null) {
            kit.clear();
        }
    }

    private static String idOf(BossInstance instance) {
        if (instance == null || instance.getTemplate() == null || instance.getTemplate().getId() == null) {
            return "";
        }
        return instance.getTemplate().getId().toLowerCase(Locale.ROOT);
    }

    protected final BossInstance instance;
    final Stage stage;
    /** The modelled body this boss is seen in; null where the catalog has none (the old dressed mob). */
    private BossBody model;
    private boolean dressing;
    private int staggerLeft;
    private final List<Follow> follows = new ArrayList<>();
    private boolean bound;
    private boolean fresh;
    private int arrival = -1;
    private Location arrivalAt;
    private int age;
    private int cooldown = 120;
    private int windup = -1;
    private boolean dying;
    private boolean calmed;
    private Location lastSpot;
    private int stuckTicks;
    private int hopCd;
    private int contactCd;
    private final de.aetherion.bossengine.fx.FightSky sky = new de.aetherion.bossengine.fx.FightSky();
    private int skyPhase = -1;
    /** Ticks the move of a turning fight still has: nothing the engine holds the body in may cut it short. */
    private int turnLeft;

    protected RiteKit(BossInstance instance) {
        this.instance = instance;
        this.stage = new Stage(instance);
    }

    /* ================================================================== lifecycle (called by the engine) */

    /** Body bound. {@code freshSpawn} is false for a body adopted after a restart or a chunk reload. */
    public final void bind(LivingEntity body, boolean freshSpawn) {
        if (body == null) {
            return;
        }
        // the kit dresses first (what its armour protects stays, as an attribute, when the body takes it off)
        dressing = de.aetherion.bossengine.body.BossBodies.has(idOf(instance));
        dress(body);
        dressing = false;
        model = BossBody.dress(instance.getPlugin(), body, idOf(instance));
        if (freshSpawn && !bound) {
            // once per spawn (a body adopted after a restart already carries it)
            org.bukkit.attribute.Attribute speed = de.aetherion.bossengine.util.AttributeUtil.movementSpeed();
            double base = de.aetherion.bossengine.util.AttributeUtil.getBase(body, speed, -1.0);
            if (speed != null && base > 0.0) {
                de.aetherion.bossengine.util.AttributeUtil.setBase(body, speed, base * stride());
            }
        }
        if (!bound) {
            bound = true;
            fresh = freshSpawn;
        }
    }

    /** True when the boss is seen in its modelled body: a kit then leaves out the armour and props the body has. */
    protected final boolean modelled() {
        return dressing || (model != null && model.alive());
    }

    /** The modelled body bursts into its parts (the moment a death show blows the boss apart). */
    protected final void bodyBurst(int ticks) {
        if (model != null) {
            model.shatter(ticks);
        }
    }

    /** The modelled body is gone at once (something closed over it). */
    protected final void bodyGone() {
        if (model != null) {
            model.remove();
        }
    }

    /** The move the body dies in and how long it takes to get there; a kit whose death is not a kneeling names its own. */
    protected String deathMove() {
        return "death";
    }

    protected int deathMoveTicks(int duration) {
        return Math.max(20, duration * 2 / 3);
    }

    /** Plays a move of the modelled body (nothing happens for a boss without one). */
    protected final void move(String name, int ticks) {
        if (model != null) {
            model.play(name, ticks);
        }
    }

    /** Lets a held move of the modelled body go. */
    protected final void rest() {
        if (model != null) {
            model.release();
        }
    }

    /** A named point of the modelled body (a hand, the mouth), or the old guess on the vanilla body. */
    protected final Location modelPoint(LivingEntity boss, String name, double up) {
        return model != null && model.alive() ? model.point(name) : boss.getLocation().add(0, boss.getHeight() * up, 0);
    }

    /** The whole modelled body at this share of its size (it grows out of an egg, it shrinks into a hole). */
    protected final void bodyPresence(double share) {
        if (model != null) {
            model.presence((float) share);
        }
    }

    /** The modelled body this many blocks under (negative) or over where the boss stands. */
    protected final void bodySink(double blocks) {
        if (model != null) {
            model.sink((float) blocks);
        }
    }

    /** Takes a part of the modelled body away or puts it back (eyes that only light up when it has arrived). */
    protected final void bodyHide(String part, boolean hidden) {
        if (model != null) {
            model.hide(part, hidden);
        }
    }

    /** The modelled body looks this way for the tick (a draw held on a target), whatever the mob underneath does. */
    protected final void bodyFace(float yaw) {
        if (model != null) {
            model.face(yaw);
        }
    }

    /** Where a named point of the modelled body is, or null without one. */
    protected final Location bodyPointOrNull(String name) {
        return model != null && model.alive() ? model.point(name) : null;
    }

    /** A blink of full light over the modelled body. */
    protected final void bodyFlash(int ticks) {
        if (model != null) {
            model.flash(ticks);
        }
    }

    /** The modelled body lets a part fall (what it held, as it dies); false when it has no such part. */
    protected final boolean bodyShed(String part, int ticks) {
        return model != null && model.shed(part, ticks);
    }

    /** The move the body shows when the fight turns, and for how long; a kit names its own. */
    protected String turnMove() {
        return "roar";
    }

    protected int turnMoveTicks() {
        return 40;
    }

    /** The fight turns (the engine's phase change begins): the body shows it, then the kit's own show starts. */
    public final void turn(Location at) {
        if (!dying) {
            move(turnMove(), turnMoveTicks());
            turnLeft = turnMoveTicks();
            bodyFlash(4);
        }
        transitionStart(at);
    }

    /** The phase change is over: the body comes out of whatever it held, lit for a blink. */
    public final void turned(Location at) {
        turnLeft = 0;
        rest();
        bodyFlash(4);
        transitionEnd(at);
    }

    /**
     * The hour of the day over this fight, 0 to 24000, for everyone at it; -1 leaves the world's own sky.
     * {@code late} once the fight has turned.
     */
    protected long skyHour(boolean late) {
        return -1L;
    }

    /** What the body does the moment it has arrived and can be fought; a kit with its own entrance names its own. */
    protected void arrived(LivingEntity boss) {
        move("roar", 36);
    }

    /** The move the signature winds up with and the one it lands with; a kit names its own. */
    protected String windupMove() {
        return "windup";
    }

    protected String strikeMove() {
        return "strike";
    }

    public final boolean isArriving() {
        return arrival >= 0;
    }

    /** Every tick while the boss is alive (transitions included). */
    public final void tick() {
        stage.tick();
        LivingEntity boss = instance.getEntity();
        if (dying || boss == null || !boss.isValid() || !instance.isAlive()) {
            return;
        }
        skyTick(boss);
        if (turnLeft > 0) {
            turnLeft--;
        }
        if (model != null) {
            model.tick();
            if (staggerLeft > 0 && --staggerLeft == 0) {
                model.release();
            }
        }
        age++;
        if (fresh) {
            fresh = false;
            arrival = 0;
            arrivalAt = boss.getLocation().clone();
            freeze(boss);
            arrivalStart(boss, arrivalAt.clone());
        }
        if (arrival >= 0) {
            arrival++;
            arrivalTick(boss, arrivalAt.clone(), arrival);
            if (arrival >= arrivalTicks()) {
                arrival = -1;
                release(boss);
                arrivalEnd(boss, arrivalAt.clone());
                arrived(boss);
            }
            followAll(boss);
            return;
        }
        followAll(boss);
        ambient(boss, age);
        if (instance.isTransitioning()) {
            if (windup >= 0) {
                windup = -1;
                cancelMove();
                rest();
            }
            return;
        }
        if (windup >= 0) {
            charge(boss, windup, late());
            if (windup == FLASH) {
                flash(boss);
            }
            if (windup-- == 0) {
                windup = -1;
                move(strikeMove(), 14);
                strike(boss, late());
                Openings.open(boss, OPENING_TICKS);
            }
            return;
        }
        think(boss);
        if (--cooldown <= 0) {
            List<Player> near = T2Mechanics.nearby(boss, REACH);
            if (near.isEmpty() || instance.isSlamPending()) {
                cooldown = 40;
                return;
            }
            cooldown = cooldown(late());
            int length = begin(boss, near, late());
            if (length > 0) {
                windup = length;
                move(windupMove(), Math.max(4, length - 2));
                // The combat kit's language over the signature: yellow "!" if it can be parried, red "!!" if only
                // a roll escapes it. It lands with strike(), length + 1 ticks from now.
                if (parryable()) {
                    instance.guard().parryTell(length + 1);
                } else {
                    instance.guard().rollTell(length + 1);
                }
            }
        }
    }

    /** The death cinematic drives the stage once the boss stops ticking. */
    public final void death(Location core, LivingEntity body, int tick, int duration, double startScale) {
        if (!dying) {
            dying = true;
            windup = -1;
            dropFollows();
            move(deathMove(), deathMoveTicks(duration));
            sky.home(Math.max(40, duration - 20));
            deathStart(core.clone(), body);
        }
        if (model != null) {
            model.tick();
        }
        sky.tick(core);
        stage.tick();
        deathTick(core, body, tick, duration, startScale);
    }

    public void clear() {
        dropFollows();
        sky.clear();
        stage.clear();
        if (model != null) {
            model.remove();
            model = null;
        }
    }

    /** The fight's own sky: it glides in with the entrance, deepens when the fight turns and stays over the boss. */
    private void skyTick(LivingEntity boss) {
        int phase = late() ? 1 : 0;
        if (phase != skyPhase) {
            long hour = skyHour(phase == 1);
            if (hour >= 0L) {
                sky.to(hour, skyPhase < 0 ? Math.max(50, arrivalTicks() - 10) : 70);
            }
            skyPhase = phase;
        }
        sky.tick(boss.getLocation());
    }

    protected final boolean late() {
        BossPhase phase = instance.getCurrentPhase();
        return phase != null && phase.getHealthPercent() < 100;
    }

    /* ================================================================== hooks the engine routes here */

    /** SLAM_LEAP take-off. */
    public void leapOff(Location feet) {
    }

    /** Airborne slam marker, called every few ticks while the boss is in the air. */
    public void slamTell(Location centre, double radius) {
    }

    public void slam(Location centre, double radius) {
    }

    /** RING_BURST: the preview of all waves, then one call per wave. */
    public void ringPreview(Location centre, double step, int waves, int windupTicks) {
    }

    public void ringWave(Location centre, double radius, int index, boolean last) {
    }

    /** ARROW_SHOT / EGG_SHOT muzzle; {@code projectile} may carry a prop. */
    public void shot(Location from, Vector direction, org.bukkit.entity.Entity projectile) {
    }

    /**
     * ARROW_SHOT / EGG_SHOT, before anything is fired: a kit that shoots its own modelled shot (drawn, loosed and
     * flown by the kit, see {@link Shot}) takes the beat over and returns true; the skill then fires nothing.
     * {@code power} is what a hit takes ({@link BossHits#hurt}), {@code speed} in blocks a tick.
     */
    public boolean fires(LivingEntity boss, LivingEntity target, double power, double knockback, double speed) {
        return false;
    }

    public void meteor(Location ground) {
    }

    /** One of this boss's minions is about to shoot a vanilla bow; true when the kit looses a shot of its own instead. */
    protected boolean guardFires(LivingEntity shooter) {
        return false;
    }

    /**
     * The engine has just raised a minion for this boss (MINION_SPAWN), in this very tick. A kit that has a look of
     * its own for it dresses it here, so that the vanilla mob is never seen for a moment.
     */
    public void raised(LivingEntity minion) {
    }

    /** True when {@link #raised} gives every minion a modelled body: the engine hides them from their first tick. */
    public boolean dressesMinions() {
        return false;
    }

    public void transitionStart(Location at) {
    }

    public void transitionTick(Location at, int tick, int duration) {
    }

    public void transitionEnd(Location at) {
    }

    /** The explode beat at the end of a transition (damage stays in the engine). */
    public void transitionBlast(Location centre, double radius) {
    }

    /** HOVER_STORM: the run to the middle, then each strike on the hovering body. */
    public void stormWalk(Location feet, int tick) {
    }

    public void stormStrike(Location at) {
    }

    /* ================================================================== what each kit writes */

    protected abstract int arrivalTicks();

    protected abstract void arrivalStart(LivingEntity boss, Location at);

    protected abstract void arrivalTick(LivingEntity boss, Location at, int t);

    protected abstract void arrivalEnd(LivingEntity boss, Location at);

    protected void dress(LivingEntity boss) {
    }

    protected void ambient(LivingEntity boss, int age) {
    }

    protected abstract int cooldown(boolean late);

    /** Pick targets and lay the tell; returns the windup in ticks, or 0 to skip. */
    protected abstract int begin(LivingEntity boss, List<Player> near, boolean late);

    protected void charge(LivingEntity boss, int left, boolean late) {
    }

    /** White flash {@link #FLASH} ticks before the hit: "white means move". */
    protected abstract void flash(LivingEntity boss);

    protected abstract void strike(LivingEntity boss, boolean late);

    protected void cancelMove() {
    }

    /** The signature being wound up can be parried (yellow); default: roll only (red). */
    protected boolean parryable() {
        return false;
    }

    /** Guard broken ({@link de.aetherion.bossengine.combat.BossGuard}): drop the wind-up and hold off the next. */
    public final void stagger(int ticks) {
        if (windup >= 0) {
            windup = -1;
            cancelMove();
        }
        cooldown = Math.max(cooldown, ticks + 20);
        contactCd = Math.max(contactCd, ticks);
        move("stagger", Math.max(8, ticks));
        staggerLeft = Math.max(8, ticks);
    }

    /** For the engine's own beats (a leap, a slam, a shot): the modelled body plays the move of that name. */
    public final void bodyMove(String name, int ticks) {
        if (!dying) {
            move(name, ticks);
        }
    }

    /** Starts a held move unless the body is in it already (a storm walked tick by tick). */
    public final void bodyHold(String name, int ticks) {
        if (!dying && turnLeft <= 0 && model != null && !model.playing(name)) {
            model.play(name, ticks);
        }
    }

    public final void bodyRest() {
        rest();
    }

    protected abstract void deathStart(Location core, LivingEntity body);

    protected abstract void deathTick(Location core, LivingEntity body, int tick, int duration, double startScale);

    /**
     * How long this boss waits between the moves its file times, as a share of what the file says. A live boss
     * file is never overwritten, so a boss that fights too fast is slowed here (Robb on the troll: "evt teilweise
     * etwas ZU hektisch"; 2026-12-10 on all four: "teils zu hektisch"). A third more time between moves for every
     * rite boss; a kit may ask for more.
     */
    public double pace() {
        return 1.3;
    }

    /** The boss's stride as a share of its file's speed: heavier, not slower to the point of boring. */
    protected double stride() {
        return 0.85;
    }

    /**
     * The blow is still in the ground: the boss stands where it landed for {@code ticks} before it comes on again
     * (its body plays the blow instead of sliding off under it, and whoever dodged gets a breath).
     */
    protected final void recover(LivingEntity boss, int ticks) {
        if (dying || !(boss instanceof Mob mob) || !mob.hasAI() || instance.isTransitioning()) {
            return;
        }
        mob.setAI(false);
        boss.setVelocity(new Vector());
        stage.play(t -> {
            if (dying || !boss.isValid() || !instance.isAlive() || instance.isTransitioning()) {
                return true;        // a death or a turning point has taken the body over: its AI is theirs now
            }
            if (t >= ticks) {
                mob.setAI(true);
                return true;
            }
            return false;
        });
    }

    /* ================================================================== helpers */

    protected final void freeze(LivingEntity boss) {
        boss.setInvulnerable(true);
        boss.setGravity(false);
        boss.setVelocity(new Vector());
        if (boss instanceof Mob mob) {
            mob.setAI(false);
        }
    }

    protected final void release(LivingEntity boss) {
        if (!boss.isValid()) {
            return;
        }
        boss.setGravity(true);
        boss.setInvulnerable(false);
        boss.setFallDistance(0);
        if (boss instanceof Mob mob) {
            mob.setAI(true);
        }
    }

    protected final void place(LivingEntity boss, Location to) {
        instance.runInternalTeleport(() -> {
            if (boss.isValid()) {
                boss.teleport(to);
            }
        });
    }

    protected final List<Player> near(LivingEntity boss, double range) {
        return T2Mechanics.nearby(boss, range);
    }

    protected final List<Player> hitCircle(LivingEntity boss, Location centre, double radius, double power, double lift) {
        List<Player> hit = new ArrayList<>();
        for (Player p : T2Mechanics.nearby(boss, REACH + 8)) {
            Location l = p.getLocation();
            double dx = l.getX() - centre.getX();
            double dz = l.getZ() - centre.getZ();
            if (dx * dx + dz * dz > radius * radius || Math.abs(l.getY() - centre.getY()) > 3.0) {
                continue;
            }
            if (lift > 0) {
                p.setVelocity(p.getVelocity().setY(lift));
            }
            if (parryable()) {
                BossHits.hurt(p, boss, instance.scaleDamage(power));
                instance.guard().parriedBy(p);
            } else {
                BossHits.peril(p, boss, instance.scaleDamage(power));
            }
            hit.add(p);
        }
        return hit;
    }

    /**
     * The ground breaks around {@code floor}: dark cracks run out from the middle, lie there for {@code life} ticks
     * and fade (the weapon kit's crack mark, flat on the floor).
     */
    protected final void cracks(Location floor, int count, double length, int life) {
        Fx.crack(floor.clone().add(0, 0.03, 0), CRACK_DARK, length, life + 12);
        if (count > 6) {
            Fx.crack(floor.clone().add(0, 0.05, 0), CRACK_DARK, length * 0.6, life + 6);
        }
    }

    /**
     * Something heavy came down on {@code floor}: a shock runs out over the ground in {@code color}, grit flies,
     * and whoever stands close is lifted off their feet a hand's breadth (no damage, straight up).
     */
    protected final void impact(Location floor, Color color, double radius) {
        Location low = floor.clone().add(0, 0.12, 0);
        Fx.shock(low, color, radius * 0.25, radius, 10);
        Fx.shock(low.clone().add(0, 0.05, 0), WHITE, radius * 0.1, radius * 0.6, 7);
        de.aetherion.core.api.Vfx.wave(low, color, radius, 12);
        de.aetherion.core.api.Vfx.chips(floor.clone().add(0, 0.25, 0), Stage.floor(floor), 26, 0.5);
        World world = floor.getWorld();
        if (world == null) {
            return;
        }
        for (Player p : world.getPlayers()) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR || !p.isOnGround()) {
                continue;
            }
            Location l = p.getLocation();
            double dx = l.getX() - floor.getX();
            double dz = l.getZ() - floor.getZ();
            if (dx * dx + dz * dz <= (radius + 1.5) * (radius + 1.5) && Math.abs(l.getY() - floor.getY()) < 3.0) {
                p.setVelocity(p.getVelocity().setY(0.26));
            }
        }
    }

    protected final void cue(List<Player> players, String en, String de) {
        for (Player p : players) {
            ActionBarLane.show(p, TextUtil.component(AetherServices.german(p) ? de : en));
        }
    }

    protected final void titleCard(LivingEntity boss, String name, String en, String de) {
        Title.Times times = Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2600), Duration.ofMillis(900));
        for (Player p : near(boss, 44)) {
            HudStage.title(p, Title.title(TextUtil.component(name),
                    TextUtil.component("&7" + (AetherServices.german(p) ? de : en)), times));
        }
    }

    protected final double scale(LivingEntity boss) {
        return de.aetherion.bossengine.util.AttributeUtil.getValue(boss,
                de.aetherion.bossengine.util.AttributeUtil.scale(), 1.0);
    }

    protected static double yawRad(Location at) {
        return Math.toRadians(at.getYaw());
    }

    /** The feet with the yaw of the body the client draws (a mob's own yaw is where it walks, not where it faces). */
    protected static Location bodyFeet(LivingEntity boss) {
        Location feet = boss.getLocation();
        feet.setYaw((float) boss.getBodyYaw());
        return feet;
    }

    /** Body-space point: +X left, +Y up, +Z forward, measured from the feet. */
    protected static Location bodyPoint(Location feet, double left, double up, double forward) {
        double yaw = yawRad(feet);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double lx = Math.cos(yaw);
        double lz = Math.sin(yaw);
        return feet.clone().add(fx * forward + lx * left, up, fz * forward + lz * left);
    }

    /* ------------------------------------------------------------------ worn props */

    /** A display that rides along with the body: offset and rotation in body space, scaled with the mob. */
    protected final class Follow {
        final Display display;
        final Vector3f local;
        Quaternionf spin;
        float size;
        float sx = 1f;
        float sy = 1f;
        float sz = 1f;
        boolean block;
        /** A modelled prop (BossProps) instead of a block or an item sprite. */
        String prop;

        Follow(Display display, Vector3f local, Quaternionf spin, float size, boolean block) {
            this.display = display;
            this.local = local;
            this.spin = spin;
            this.size = size;
            this.block = block;
        }
    }

    protected final Follow wear(Display display, Vector3f local, Quaternionf spin, float size, boolean block) {
        if (display == null) {
            return null;
        }
        Follow f = new Follow(display, local, spin, size, block);
        follows.add(f);
        return f;
    }

    /** A modelled prop that rides along with the body. */
    protected final Follow wearProp(Location at, String key, Vector3f local, Quaternionf spin, float size, int light) {
        Follow f = wear(stage.prop(at, key, null, light), local, spin, size, false);
        if (f != null) {
            f.prop = key;
        }
        return f;
    }

    protected final void dropFollows() {
        for (Follow f : follows) {
            stage.remove(f.display);
        }
        follows.clear();
    }

    protected final boolean wearing() {
        follows.removeIf(f -> !Stage.alive(f.display));
        return !follows.isEmpty();
    }

    private void followAll(LivingEntity boss) {
        if (follows.isEmpty()) {
            return;
        }
        Location feet = bodyFeet(boss);
        float s = (float) scale(boss);
        Quaternionf body = new Quaternionf().rotateY((float) -yawRad(feet));
        Location anchor = feet.clone();
        anchor.setYaw(0f);
        anchor.setPitch(0f);
        for (Follow f : follows) {
            if (!Stage.alive(f.display)) {
                continue;
            }
            Vector3f at = new Vector3f(f.local).mul(s);
            body.transform(at);
            Quaternionf r = new Quaternionf(body).mul(f.spin);
            Matrix4f m = f.prop != null ? Stage.prop(f.prop, at, r, f.size * s)
                    : f.block ? Stage.cube(at, r, f.sx * f.size * s, f.sy * f.size * s, f.sz * f.size * s)
                    : Stage.model(at, r, f.size * s);
            Stage.move(f.display, anchor, 2);
            Stage.push(f.display, m, 2);
        }
    }

    /* ------------------------------------------------------------------ brain */

    /** 0 for a melee boss; a ranged one holds about this far from its target and circles it. */
    protected double holdRange() {
        return 0.0;
    }

    /** False for a boss that must never leave the ground on its own (the troll fights on a bridge). */
    protected boolean hops() {
        return true;
    }

    /** Reach of {@link #contact}, for a body whose vanilla AI cannot hit (0 = none). */
    protected double contactReach() {
        return 0.0;
    }

    /** A hit from the body itself, at most every 25 ticks, when the target is within {@link #contactReach}. */
    protected void contact(LivingEntity boss, Player target) {
    }

    /**
     * Between signatures: stick to one target, path to it (or circle it at {@link #holdRange}), and hop when the
     * body has not moved for 1.5 s while it should. Vanilla left them wandering: the chicken panicked, the skeleton
     * had no attack goal at all once its bow AI was taken away.
     */
    private void think(LivingEntity boss) {
        if (!(boss instanceof Mob mob) || !mob.hasAI() || age % 5 != 0 || instance.isSlamPending()) {
            return;
        }
        if (!calmed) {
            calmed = true;
            calm(mob);
        }
        List<Player> near = near(boss, REACH);
        if (near.isEmpty()) {
            return;
        }
        Location at = boss.getLocation();
        Player target = mob.getTarget() instanceof Player current && near.contains(current) ? current : null;
        if (target == null) {
            double best = Double.MAX_VALUE;
            for (Player p : near) {
                double d = p.getLocation().distanceSquared(at);
                if (d < best) {
                    best = d;
                    target = p;
                }
            }
            mob.setTarget(target);
        }
        Location to = target.getLocation();
        double dx = to.getX() - at.getX();
        double dz = to.getZ() - at.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        double hold = holdRange();
        if (hold <= 0) {
            if (d > 1.8) {
                mob.getPathfinder().moveTo(target, 1.0);
            }
        } else if (d > hold + 4) {
            mob.getPathfinder().moveTo(target, 1.0);
        } else {
            // circle at range, switching sides every 4 s; too close and he backs out to it
            double away = Math.atan2(-dz, -dx) + ((age / 80) % 2 == 0 ? 0.55 : -0.55);
            double r = Math.max(hold - 1.0, Math.min(hold + 1.0, d < hold - 3.0 ? hold : d));
            mob.getPathfinder().moveTo(to.clone().add(Math.cos(away) * r, 0, Math.sin(away) * r), 1.0);
        }
        if (contactCd > 0) {
            contactCd -= 5;
        }
        if (contactCd <= 0 && contactReach() > 0 && d <= contactReach() && Math.abs(to.getY() - at.getY()) < 2.0) {
            contactCd = 25;
            contact(boss, target);
        }
        if (hopCd > 0) {
            hopCd -= 5;
        }
        boolean wantsToMove = hold <= 0 ? d > 3.5 : d > hold + 4;
        boolean still = lastSpot != null && lastSpot.getWorld() == at.getWorld() && lastSpot.distanceSquared(at) < 0.09;
        stuckTicks = still && wantsToMove ? stuckTicks + 5 : 0;
        lastSpot = at.clone();
        if (stuckTicks >= 30 && hopCd <= 0 && hops() && boss.isOnGround() && d > 0.01) {
            stuckTicks = 0;
            hopCd = 60;
            boss.setVelocity(new Vector(dx / d * 0.55, 0.52, dz / d * 0.55));
            at.getWorld().playSound(at, Sound.ENTITY_GOAT_LONG_JUMP, 0.9f, 0.7f);
        }
    }

    /** Drops the wander, panic and livestock goals; the targeting and attack goals stay. */
    private static void calm(Mob mob) {
        try {
            MobGoals goals = Bukkit.getMobGoals();
            for (Goal<Mob> goal : new ArrayList<>(goals.getAllGoals(mob))) {
                String key = goal.getKey().getNamespacedKey().getKey();
                if (key.contains("panic") || key.contains("stroll") || key.contains("tempt") || key.contains("breed")
                        || key.contains("follow_parent") || key.contains("avoid") || key.contains("look_around")) {
                    goals.removeGoal(mob, goal);
                }
            }
        } catch (RuntimeException ignored) {
            // goal keys differ between versions; a boss that keeps its wander goal still works
        }
    }

    protected static World world(Location at) {
        return at == null ? null : at.getWorld();
    }
}
