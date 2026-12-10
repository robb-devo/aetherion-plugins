package de.aetherion.bossengine.body;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.Plugin;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modelled bodies for mobs that are no boss and have no director: the shades of the Exile's rifts (Items
 * {@code world/ExileRifts}, through Core {@code BossSpawnAccess.dress}). A boss's body is ticked and moved by
 * whoever drives its fight; these are driven here, by what the mob itself does:
 *
 * <ul>
 *   <li>it walks: the body strides (that is {@link BossBody#tick} on its own),</li>
 *   <li>its target comes within reach: the arm goes up ({@code windup}),</li>
 *   <li>it lands a hit: the blow ({@code strike}),</li>
 *   <li>it is hit: the flinch and the blink,</li>
 *   <li>it dies: the body bursts into its parts (the mob is taken away by whoever owns it).</li>
 * </ul>
 */
public final class Wardrobe implements Listener {

    private static final class Worn {
        final LivingEntity mob;
        final BossBody body;
        /** Server tick the arm went up; 0 = it is down. */
        int raised;
        /** No new windup before this tick. */
        int rest;

        Worn(LivingEntity mob, BossBody body) {
            this.mob = mob;
            this.body = body;
        }
    }

    private static final Map<UUID, Worn> WORN = new ConcurrentHashMap<>();
    private static final double REACH = 3.2;
    private static volatile Plugin owner;

    private Wardrobe() {
    }

    /** Once at enable: the listener and the tick that drive every dressed mob. */
    public static void start(Plugin plugin) {
        owner = plugin;
        WORN.clear();
        Bukkit.getPluginManager().registerEvents(new Wardrobe(), plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, Wardrobe::tick, 1L, 1L);
    }

    /** See Core {@code BossSpawnAccess.dress}. */
    public static boolean dress(Plugin plugin, LivingEntity mob, String bodyId) {
        if (plugin == null || mob == null || bodyId == null || !BossBodies.has(bodyId)) {
            return false;
        }
        BossBody body = BossBody.dress(plugin, mob, bodyId);
        if (body == null) {
            return false;
        }
        WORN.put(mob.getUniqueId(), new Worn(mob, body));
        body.tick();
        return true;
    }

    /** How many mobs wear a body right now (the staff view). */
    public static int count() {
        return WORN.size();
    }

    private static void tick() {
        if (WORN.isEmpty()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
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
            w.body.tick();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        Entity by = event.getDamager();
        if (by instanceof Projectile shot && shot.getShooter() instanceof Entity shooter) {
            by = shooter;
        }
        Worn striker = WORN.get(by.getUniqueId());
        if (striker != null && striker.body.alive()) {
            striker.body.play("strike", 8);
            striker.raised = 0;
            striker.rest = Bukkit.getCurrentTick() + 12;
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
    }

    /** Server stop: {@link BossBody#removeAll} takes the bodies; this forgets who wore them. */
    public static void clear() {
        WORN.clear();
    }

    static Plugin owner() {
        return owner;
    }
}
