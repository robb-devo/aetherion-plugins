package de.aetherion.bossengine.body;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.plugin.Plugin;

import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modelled bodies for mobs that are no boss and have no director: the shades of the Exile's rifts (Items
 * {@code world/ExileRifts}) and, since 2026-12-11, every monster of the world (Items {@code world/MonsterLooks}),
 * both through Core {@code BossSpawnAccess.dress}. A boss's body is ticked and moved by whoever drives its fight;
 * these are driven here, by what the mob itself does:
 *
 * <ul>
 *   <li>it walks: the body strides (that is {@link BossBody#tick} on its own),</li>
 *   <li>its target comes within reach, or it draws a bow, charges a crossbow, lifts a potion: the arm goes up
 *       ({@code windup}),</li>
 *   <li>it lands a hit or lets something fly: the blow ({@code strike}),</li>
 *   <li>a lamp creature swells before it bursts: it grows and blinks,</li>
 *   <li>it is hit: the flinch and the blink,</li>
 *   <li>it dies: the body bursts into its parts, and the mob underneath is taken away a tick later (so the game's
 *       grey death puff never shows where the body stood).</li>
 * </ul>
 *
 * <p>There are many of them, so a body is only drawn in full near a player (Robb 2026-12-11: "performance
 * mäßig"): within {@code wardrobe.near} blocks its pose is sent every other tick, out to {@code wardrobe.far}
 * every fourth, and beyond that not at all (it still walks with its mob and keeps its last pose). Its parts are
 * seen to {@code wardrobe.view-range} times 64 blocks. {@link #stats} is the staff's view of what that costs.
 */
public final class Wardrobe implements Listener {

    private static final class Worn {
        final LivingEntity mob;
        final BossBody body;
        /** Server tick the arm went up; 0 = it is down. */
        int raised;
        /** No new windup before this tick. */
        int rest;
        /** What the body is drawn at now: 2, 4 or 0 (see {@link BossBody#detail}). */
        int detail = 2;
        /** A lamp creature's swell, eased (0 = as it stands, 1 = about to burst). */
        float swell;

        Worn(LivingEntity mob, BossBody body) {
            this.mob = mob;
            this.body = body;
        }
    }

    private static final Map<UUID, Worn> WORN = new ConcurrentHashMap<>();
    private static final double REACH = 3.2;
    private static volatile Plugin owner;
    private static volatile float viewRange = 0.75f;
    private static volatile double nearSq = 24.0 * 24.0;
    private static volatile double farSq = 40.0 * 40.0;

    /* the staff's numbers: what one tick of the wardrobe costs, eased, and its peak over the last five seconds */
    private static volatile double averageMicros;
    private static volatile long peakMicros;
    private static long peakWindow;
    private static long peakNow;
    private static int counted;
    private static volatile int near;
    private static volatile int mid;
    private static volatile int still;
    private static volatile int parts;

    private Wardrobe() {
    }

    /** Once at enable: the listener and the tick that drive every dressed mob. */
    public static void start(Plugin plugin) {
        owner = plugin;
        WORN.clear();
        viewRange = (float) Math.max(0.2, plugin.getConfig().getDouble("wardrobe.view-range", 0.75));
        double nearBlocks = Math.max(4.0, plugin.getConfig().getDouble("wardrobe.near", 24.0));
        double farBlocks = Math.max(nearBlocks, plugin.getConfig().getDouble("wardrobe.far", 40.0));
        nearSq = nearBlocks * nearBlocks;
        farSq = farBlocks * farBlocks;
        Bukkit.getPluginManager().registerEvents(new Wardrobe(), plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, Wardrobe::tick, 1L, 1L);
    }

    /** See Core {@code BossSpawnAccess.dress}. */
    public static boolean dress(Plugin plugin, LivingEntity mob, String bodyId) {
        if (plugin == null || mob == null || bodyId == null || !BossBodies.has(bodyId)) {
            return false;
        }
        Worn had = WORN.get(mob.getUniqueId());
        if (had != null) {
            if (had.mob == mob && had.body.alive() && bodyId.equals(had.body.id())) {
                return true;     // it wears this one already (a chunk came back, a tier was rolled again)
            }
            WORN.remove(mob.getUniqueId());
            had.body.remove();
        }
        BossBody body = BossBody.dress(plugin, mob, bodyId, viewRange);
        if (body == null) {
            return false;
        }
        Worn worn = new Worn(mob, body);
        worn.detail = detailFor(mob);
        body.detail(worn.detail);
        WORN.put(mob.getUniqueId(), worn);
        body.tick();
        return true;
    }

    /** True while this mob wears a body of the wardrobe. */
    public static boolean dressed(Entity mob) {
        return mob != null && WORN.containsKey(mob.getUniqueId());
    }

    /** The body bursts into its parts (a lamp creature that blew itself up); the mob stays unseen. */
    public static void burst(LivingEntity mob) {
        if (mob == null) {
            return;
        }
        Worn worn = WORN.remove(mob.getUniqueId());
        if (worn != null && worn.body.alive()) {
            worn.body.shatter(10);
        }
    }

    /** The body goes and the mob is seen as it is again (the staff's switch back to the old look). */
    public static void undress(LivingEntity mob) {
        if (mob == null) {
            return;
        }
        Worn worn = WORN.remove(mob.getUniqueId());
        if (worn != null) {
            worn.body.remove();
        }
        BossBody.forget(mob);
        if (mob.isValid()) {
            mob.setInvisible(false);
        }
    }

    /** How many mobs wear a body right now (the staff view). */
    public static int count() {
        return WORN.size();
    }

    /** One line for the staff: how many, how many parts, how near, what a tick costs. */
    public static String stats() {
        return String.format(Locale.ROOT, "%d dressed, %d parts; full %d, half %d, still %d; %.2f ms a tick (peak %.2f)",
                WORN.size(), parts, near, mid, still, averageMicros / 1000.0, peakMicros / 1000.0);
    }

    private static int detailFor(LivingEntity mob) {
        World world = mob.getWorld();
        double best = Double.MAX_VALUE;
        List<Player> players = world.getPlayers();
        if (players.isEmpty()) {
            return 0;
        }
        org.bukkit.Location at = mob.getLocation();
        for (Player p : players) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR && !p.isOp()) {
                continue;
            }
            double d = p.getLocation().distanceSquared(at);
            if (d < best) {
                best = d;
            }
        }
        return best < nearSq ? 2 : best < farSq ? 4 : 0;
    }

    private static void tick() {
        if (WORN.isEmpty()) {
            near = 0;
            mid = 0;
            still = 0;
            parts = 0;
            return;
        }
        long began = System.nanoTime();
        int now = Bukkit.getCurrentTick();
        boolean survey = now % 10 == 0;
        int n2 = 0;
        int n4 = 0;
        int n0 = 0;
        int shown = 0;
        Iterator<Worn> it = WORN.values().iterator();
        while (it.hasNext()) {
            Worn w = it.next();
            if (!w.body.alive()) {
                it.remove();
                continue;
            }
            if (!w.mob.isValid() || w.mob.isDead()) {
                w.body.remove();
                it.remove();
                continue;
            }
            if (survey) {
                int detail = detailFor(w.mob);
                if (detail != w.detail) {
                    w.detail = detail;
                    w.body.detail(detail);
                }
            }
            if (w.detail == 2) {
                n2++;
            } else if (w.detail == 4) {
                n4++;
            } else {
                n0++;
            }
            shown += w.body.partCount();
            if (w.detail != 0) {
                move(w, now);
            }
            w.body.tick();
        }
        near = n2;
        mid = n4;
        still = n0;
        parts = shown;
        long spent = (System.nanoTime() - began) / 1000L;
        averageMicros = averageMicros * 0.95 + spent * 0.05;
        peakNow = Math.max(peakNow, spent);
        if (++counted >= 100 || now - peakWindow > 100) {
            peakMicros = peakNow;
            peakNow = 0;
            counted = 0;
            peakWindow = now;
        }
    }

    /** What the mob does, said with the body: the raised arm, the swell. */
    private static void move(Worn w, int now) {
        if (w.mob instanceof Creeper creeper) {
            int max = Math.max(1, creeper.getMaxFuseTicks());
            float goal = Math.max(0f, Math.min(1f, creeper.getFuseTicks() / (float) max));
            if (goal > 0f || w.swell > 0f) {
                w.swell += (goal - w.swell) * 0.5f;
                if (w.swell < 0.01f) {
                    w.swell = 0f;
                }
                w.body.presence(1f + 0.22f * w.swell);
                if (goal > 0f && now % Math.max(2, 8 - (int) (goal * 6f)) == 0) {
                    w.body.flash(2);
                }
            }
        }
        if (w.mob.isHandRaised()) {
            // a bow drawn, a crossbow charged, a potion lifted: the arm is up for as long as that takes
            if (w.raised == 0) {
                w.body.play("windup", 7);
            }
            w.raised = now;
            return;
        }
        if (w.raised != 0 && now - w.raised > 16) {
            // the blow never came (the target stepped away): the arm comes down again
            w.body.release();
            w.raised = 0;
            w.rest = now + 10;
        } else if (w.raised == 0 && now >= w.rest && w.mob instanceof Mob mob) {
            LivingEntity target = mob.getTarget();
            if (target != null && target.isValid() && target.getWorld() == mob.getWorld()
                    && target.getLocation().distanceSquared(mob.getLocation()) < REACH * REACH) {
                w.body.play("windup", 7);
                w.raised = now;
            }
        }
    }

    private static void blow(Entity by) {
        if (by == null) {
            return;
        }
        Worn striker = WORN.get(by.getUniqueId());
        if (striker != null && striker.body.alive()) {
            striker.body.play("strike", 8);
            striker.raised = 0;
            striker.rest = Bukkit.getCurrentTick() + 12;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        Entity by = event.getDamager();
        if (by instanceof Projectile) {
            return;     // what it threw: the throw itself was the blow (onShoot, onLaunch)
        }
        blow(by);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        blow(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Entity shooter) {
            Worn worn = WORN.get(shooter.getUniqueId());
            // a bow's arrow was already a blow at the shot (onShoot): only what is thrown without a bow is one here
            if (worn != null && worn.body.alive() && !worn.body.playing("strike")) {
                blow(shooter);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        Worn hurt = WORN.get(event.getEntity().getUniqueId());
        if (hurt != null && event.getFinalDamage() > 0.0) {
            hurt.body.hurt();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(EntityDeathEvent event) {
        Worn dead = WORN.remove(event.getEntity().getUniqueId());
        if (dead != null && dead.body.alive()) {
            dead.body.shatter(12);
        }
        if (dead != null && owner != null) {
            // the body burst: the unseen mob goes before the game's grey death puff (a second from now) could show
            LivingEntity mob = event.getEntity();
            Bukkit.getScheduler().runTask(owner, () -> {
                if (mob.isDead() && !(mob instanceof Player)) {
                    mob.remove();
                }
            });
        }
    }

    /** Server stop: {@link BossBody#removeAll} takes the bodies; this forgets who wore them. */
    public static void clear() {
        WORN.clear();
    }

    static Plugin owner() {
        return owner;
    }
}
