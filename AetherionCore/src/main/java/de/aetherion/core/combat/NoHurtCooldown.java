package de.aetherion.core.combat;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.Plugin;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Monsters take every hit (Robb 2026-12-18, after Neko in the dungeon: "Es gibt bei Monstern bzw Animationen keinen
 * cooldown! ... wenn Monster gehittet wird, kann es in der nächsten mili sekunde von nem pet oder anderem Spieler
 * getroffen werden. Der eigene waffen und Hit cooldown bleibt dabei erhalten.").
 *
 * <p>The game gives a hurt creature half a second in which a further hit counts only by how much it beats the last
 * one, and plays no hurt animation and no knockback for it. A pet's small scratch therefore swallowed its owner's
 * swing, or left it without its animation. Here every creature but players and armour stands gets no hurt window at
 * all ({@code maximumNoDamageTicks = 0}), on every server that loads Core: each hit from a player, a pet, a
 * projectile or a spell lands in full with its animation. A player's own swing keeps its own cooldown (that lives on
 * the player, not the creature), and players keep the game's window against monsters.
 *
 * <p>Damage from the world itself (fire, lava, cactus, magma, berry bushes, crowding, suffocation, freezing) used to
 * be paced by that window; it now comes at most twice a second per cause, as before.
 */
public final class NoHurtCooldown implements Listener {

    /** Ticks between two hits of the same world cause, as the game's window paced them before. */
    private static final int WORLD_PACE = 10;

    private static final Set<EntityDamageEvent.DamageCause> PACED = Set.of(
            EntityDamageEvent.DamageCause.FIRE,
            EntityDamageEvent.DamageCause.LAVA,
            EntityDamageEvent.DamageCause.CONTACT,
            EntityDamageEvent.DamageCause.HOT_FLOOR,
            EntityDamageEvent.DamageCause.CRAMMING,
            EntityDamageEvent.DamageCause.SUFFOCATION,
            EntityDamageEvent.DamageCause.FREEZE,
            EntityDamageEvent.DamageCause.CAMPFIRE);

    private final Map<LivingEntity, EnumMap<EntityDamageEvent.DamageCause, Integer>> lastWorldHit = new WeakHashMap<>();

    private NoHurtCooldown() {
    }

    public static void install(Plugin plugin) {
        NoHurtCooldown listener = new NoHurtCooldown();
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity living : world.getLivingEntities()) {
                open(living);
            }
        }
    }

    static boolean applies(Entity entity) {
        return entity instanceof LivingEntity && !(entity instanceof Player) && !(entity instanceof ArmorStand);
    }

    private static void open(Entity entity) {
        if (applies(entity)) {
            LivingEntity living = (LivingEntity) entity;
            if (living.getMaximumNoDamageTicks() != 0) {
                living.setMaximumNoDamageTicks(0);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAdd(EntityAddToWorldEvent event) {
        open(event.getEntity());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWorldDamage(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent || !PACED.contains(event.getCause())
                || !applies(event.getEntity())) {
            return;
        }
        LivingEntity living = (LivingEntity) event.getEntity();
        if (living.getMaximumNoDamageTicks() > 0) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        EnumMap<EntityDamageEvent.DamageCause, Integer> last =
                lastWorldHit.computeIfAbsent(living, k -> new EnumMap<>(EntityDamageEvent.DamageCause.class));
        Integer before = last.get(event.getCause());
        if (before != null && now - before < WORLD_PACE) {
            event.setCancelled(true);
            return;
        }
        last.put(event.getCause(), now);
    }
}
