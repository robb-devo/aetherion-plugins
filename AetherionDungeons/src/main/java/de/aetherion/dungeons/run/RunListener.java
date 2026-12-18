package de.aetherion.dungeons.run;

import de.aetherion.core.AetherKeys;
import de.aetherion.dungeons.run.world.RunWorlds;
import de.aetherion.dungeons.run.mob.MobHits;
import de.aetherion.dungeons.run.mob.Monster;

import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.Set;

/** What happens in run worlds: hits both ways, deaths that become shades, clicks, and nothing vanilla leaking in. */
public final class RunListener implements Listener {

    private static final Set<EntityDamageEvent.DamageCause> WORLD = Set.of(
            EntityDamageEvent.DamageCause.FALL, EntityDamageEvent.DamageCause.SUFFOCATION,
            EntityDamageEvent.DamageCause.FIRE, EntityDamageEvent.DamageCause.FIRE_TICK,
            EntityDamageEvent.DamageCause.LAVA, EntityDamageEvent.DamageCause.DROWNING,
            EntityDamageEvent.DamageCause.CRAMMING, EntityDamageEvent.DamageCause.HOT_FLOOR,
            EntityDamageEvent.DamageCause.CONTACT, EntityDamageEvent.DamageCause.FREEZE);

    private final RunManager manager;

    public RunListener(RunManager manager) {
        this.manager = manager;
    }

    private static Entity attacker(EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent by)) {
            return null;
        }
        if (by.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            return shooter;
        }
        return by.getDamager();
    }

    /**
     * HIGHEST, after AetherionItems had its say about the numbers (it loads first): a hit on a monster goes to the
     * monster's own pool, a monster's blow becomes the hit the floor's table gives, and a blow that would kill a
     * player makes a shade instead.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHit(EntityDamageEvent event) {
        Run run = manager.of(event.getEntity().getWorld());
        if (run == null) {
            return;
        }
        Entity attacker = attacker(event);
        if (attacker instanceof Player hitter && run.shade(hitter)) {
            event.setCancelled(true);
            return;
        }
        if (event.getEntity() instanceof Player player) {
            hitPlayer(event, run, player, attacker);
            return;
        }
        Monster monster = run.monsters.of(event.getEntity());
        if (monster == null) {
            return;
        }
        if (WORLD.contains(event.getCause()) || run.monsters.of(attacker) != null) {
            event.setCancelled(true);
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.VOID
                || event.getCause() == EntityDamageEvent.DamageCause.KILL) {
            return;
        }
        double damage = attacker instanceof Player hitter ? run.dealt(hitter, event.getDamage()) : event.getDamage();
        event.setDamage(run.monsterHurt(monster, attacker, damage));
    }

    private void hitPlayer(EntityDamageEvent event, Run run, Player player, Entity attacker) {
        if (!run.has(player.getUniqueId())) {
            return;
        }
        if (run.shade(player) || attacker instanceof Player) {
            event.setCancelled(true);
            return;
        }
        Monster monster = run.monsters.of(attacker);
        if (monster != null && !MobHits.applying(player)) {
            // the vanilla blow is only the cue: the run deals the hit the floor's table gives
            event.setCancelled(true);
            run.plainBlow(monster, player);
            return;
        }
        if (attacker != null) {
            event.setDamage(Math.max(0.0, event.getDamage() * (1.0 + run.shrine.effect(player, "damage-taken"))));
        }
        if (player.getHealth() - event.getFinalDamage() <= 0.0) {
            event.setCancelled(true);
            run.fall(player, attacker, event.getCause());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Run run = manager.of(player);
        if (run == null || player.getWorld() != run.built.world) {
            return;
        }
        // a death that slipped past the damage event: nothing is lost here either
        event.setCancelled(true);
        run.fall(player);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player) {
            return;
        }
        Run run = manager.of(entity.getWorld());
        if (run == null) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        Monster monster = run.monsters.of(entity);
        if (monster != null) {
            run.monsters.died(monster, true);
        } else if (entity.getPersistentDataContainer().has(AetherKeys.BOSS_ID, PersistentDataType.STRING)) {
            run.bossDied();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (!(event.getEntity() instanceof Player) && RunWorlds.isRun(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player player) {
            Run run = manager.of(player);
            if (run != null && run.shade(player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (!RunWorlds.isRun(event.getLocation().getWorld())) {
            return;
        }
        switch (event.getSpawnReason()) {
            case CUSTOM, COMMAND, DEFAULT, SPAWNER_EGG -> {
            }
            default -> event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (RunWorlds.isRun(event.getBlock().getWorld()) && !builder(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (RunWorlds.isRun(event.getBlock().getWorld()) && !builder(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private static boolean builder(Player player) {
        return player.getGameMode() == GameMode.CREATIVE && player.hasPermission("aetherion.dungeon.admin");
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {
        Run run = manager.of(event.getPlayer());
        if (run != null && event.getHand() == org.bukkit.inventory.EquipmentSlot.HAND
                && run.click(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        Run run = manager.of(event.getPlayer());
        if (run != null && !run.shade(event.getPlayer()) && event.getPlayer().getWorld() == run.built.world) {
            run.secrets.swing(event.getPlayer());
        }
    }

    /** A ghost of a server that went down mid-run comes back with its own game mode. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        de.aetherion.dungeons.run.feature.Shades.unghost(manager.plugin, event.getPlayer());
    }

    /** A ghost touches nothing: no riding along inside somebody else's head either. */
    @EventHandler(ignoreCancelled = true)
    public void onSpectate(com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent event) {
        Run run = manager.of(event.getPlayer());
        if (run != null && run.shade(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.leave(event.getPlayer(), false);
        manager.runs.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        Run run = manager.of(event.getPlayer());
        if (run != null && event.getPlayer().getWorld() != run.built.world) {
            manager.leave(event.getPlayer(), false);
        }
    }
}
