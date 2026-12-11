package de.aetherion.items.listener;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.AetherEntities;
import de.aetherion.core.api.Vfx;
import de.aetherion.items.hud.WeaponVfx;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.manager.ItemManager;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Helios's loot.
 *
 * <p><b>Solstice, Constellation.</b> Right-click: a cyan portal opens at your hand and its magenta twin
 * above the point you aim at (up to 24 blocks). A thread of light links them; on the beat your light
 * goes in one and falls out of the other as a lance of sunlight, burning everything under it. Players,
 * pets and bosses' minions are never touched; bosses take the hit like any sword swing would.
 * Drawn in our own display language (WeaponVfx, Vfx): no particle, no block display.
 *
 * <p><b>Dawnbearer, full set: Second Dawn.</b> Dropping below 30 % health with all four pieces, you go
 * supernova: heal 30 %, Absorption II, a ring of light that throws nearby enemies back and burns them.
 * Once every two minutes.
 */
public class HeliosGearListener implements Listener {

    private static final long SOLSTICE_CD_MS = 10_000L;
    private static final long DAWN_CD_MS = 120_000L;
    private static final double LANCE_DAMAGE = 70.0;
    private static final double LANCE_RADIUS = 2.8;
    private static final double NOVA_DAMAGE = 45.0;
    private static final double NOVA_RADIUS = 6.0;
    private static final Color CYAN = Color.fromRGB(80, 220, 255);
    private static final Color MAGENTA = Color.fromRGB(255, 90, 220);
    private static final Color GOLD = Color.fromRGB(255, 205, 90);
    private static final Color SUN_CORE = Color.fromRGB(255, 246, 215);
    private static final Color SCORCH = Color.fromRGB(255, 140, 60);
    private static final Vector UP = new Vector(0, 1, 0);
    private static final String[] SET = {"helios_crown", "helios_heartplate", "helios_orbit_greaves", "helios_dawn_treads"};

    private final JavaPlugin plugin;
    private final ItemManager itemManager;
    private final Map<UUID, Long> lastLance = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastDawn = new ConcurrentHashMap<>();

    public HeliosGearListener(JavaPlugin plugin, ItemManager itemManager) {
        this.plugin = plugin;
        this.itemManager = itemManager;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /* ================================================================== Solstice */

    @EventHandler(priority = EventPriority.HIGH)
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (!"helios_solstice".equalsIgnoreCase(itemManager.getItemId(player.getInventory().getItemInMainHand()))) {
            return;
        }
        event.setCancelled(true);
        long now = System.currentTimeMillis();
        Long readyAt = lastLance.get(player.getUniqueId());
        if (readyAt != null && now < readyAt) {
            de.aetherion.items.combat.AbilityCooldownHud.denied(player, "helios_solstice");
            return;
        }
        long cooldown = ProgressionEffects.cooldownMs(player, itemManager, SOLSTICE_CD_MS);
        lastLance.put(player.getUniqueId(), now + cooldown);
        de.aetherion.items.combat.AbilityCooldownHud.armMs(player, "helios_solstice", "Constellation", cooldown,
                player.getInventory().getItemInMainHand());
        constellation(player);
    }

    private void constellation(Player player) {
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        RayTraceResult hit = world.rayTrace(eye, eye.getDirection(), 24.0, FluidCollisionMode.NEVER, true, 0.4,
                e -> e instanceof LivingEntity && !e.equals(player));
        Location target = hit == null ? eye.clone().add(eye.getDirection().multiply(24.0))
                : hit.getHitPosition().toLocation(world);
        // Drop the aim point onto the ground below it.
        RayTraceResult ground = world.rayTraceBlocks(target.clone().add(0, 0.5, 0), new Vector(0, -1, 0), 12.0, FluidCollisionMode.NEVER, true);
        if (ground != null) {
            target = ground.getHitPosition().toLocation(world);
        }
        Vector look = eye.getDirection();
        Location hand = eye.clone().add(look.clone().multiply(1.2)).add(0, -0.3, 0);
        Location above = target.clone().add(0, 6.0, 0);
        // the two doors: a cyan ring at the hand facing the way it looks, its magenta twin over the target facing down
        WeaponVfx.Disc near = WeaponVfx.disc(hand, look, WeaponVfx.Seal.RING, CYAN, 0.1);
        WeaponVfx.Disc far = WeaponVfx.disc(above, new Vector(0, -1, 0), WeaponVfx.Seal.RING, MAGENTA, 0.1);
        WeaponVfx.Disc farSwirl = WeaponVfx.disc(above, new Vector(0, -1, 0), WeaponVfx.Seal.SWIRL, MAGENTA, 0.1, 0.03);
        world.playSound(hand, Sound.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.PLAYERS, 1f, 1.2f);
        world.playSound(above, Sound.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.PLAYERS, 1f, 0.9f);
        final Location fTarget = target;
        String key = "solstice:" + player.getUniqueId();
        for (int k = 0; k <= 14; k++) {
            final int t = k;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    near.end();
                    far.end();
                    farSwirl.end();
                    return;
                }
                double open = Math.min(1.0, (t + 1) / 4.0);
                near.pose(0.6 * open, t * 0.35, 255, 1);
                far.pose(1.2 * open, -t * 0.3, 255, 1);
                farSwirl.pose(0.9 * open, t * 0.45, 230, 1);
                if (t < 8) {
                    // the thread: a line of light between the doors, the light running up it in beads
                    Vfx.line(key, hand, above, Color.WHITE, 0.07);
                    if (t % 2 == 0) {
                        Vfx.orb(hand, above, GOLD, 0.28, 8);
                    }
                }
                if (t == 8) {
                    world.playSound(fTarget, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1f, 1.8f);
                    world.playSound(fTarget, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 0.5f, 1.6f);
                    // the lance: sunlight falls out of the twin onto the ground
                    Vfx.beam(above, fTarget, GOLD, 0.9, 7);
                    Vfx.beam(above, fTarget, SUN_CORE, 0.35, 7);
                    Vfx.pillar(fTarget, GOLD, LANCE_RADIUS * 0.45, 6.0, 10);
                    strike(player, world, fTarget);
                }
                if (t == 14) {
                    near.end();
                    far.end();
                    farSwirl.end();
                }
            }, k);
        }
    }

    private void strike(Player player, World world, Location at) {
        Location floor = at.clone().add(0, 0.05, 0);
        Vfx.burst(at.clone().add(0, 0.4, 0), SUN_CORE, 2.4, 10);
        WeaponVfx.shock(floor, UP, GOLD, 0.3, LANCE_RADIUS + 0.6, 10);
        WeaponVfx.crack(floor, SCORCH, 1.5, 40);
        WeaponVfx.fling(at.clone().add(0, 0.3, 0), WeaponVfx.Piece.EMBER, GOLD, 8, UP, 0.8, 0.26, 0.04, 0.16, 14);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 0.7f, 1.4f);
        DamageSource source = DamageSource.builder(DamageType.MAGIC).withCausingEntity(player).withDirectEntity(player).build();
        for (Entity e : world.getNearbyEntities(at, LANCE_RADIUS, 4.0, LANCE_RADIUS)) {
            if (e instanceof LivingEntity living && !e.equals(player) && canHit(living)) {
                living.damage(LANCE_DAMAGE, source);
                living.setFireTicks(Math.max(living.getFireTicks(), 60));
                WeaponVfx.stamp(living.getLocation().add(0, living.getHeight() * 0.6, 0), WeaponVfx.Seal.RING, GOLD, 0.45, 9);
            }
        }
    }

    /* ================================================================== Dawnbearer: Second Dawn */

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !wearsSet(player)) {
            return;
        }
        // Check on the next tick, after every damage handler has settled the health.
        plugin.getServer().getScheduler().runTask(plugin, () -> secondDawn(player));
    }

    @SuppressWarnings("deprecation")
    private void secondDawn(Player player) {
        if (!player.isOnline() || player.isDead()) {
            return;
        }
        double max = Math.max(1.0, player.getMaxHealth());
        if (player.getHealth() / max >= 0.30) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = lastDawn.get(player.getUniqueId());
        if (last != null && now - last < DAWN_CD_MS) {
            return;
        }
        lastDawn.put(player.getUniqueId(), now);
        World world = player.getWorld();
        Location at = player.getLocation();
        HealthListener health = AetherionItems.getInstance().getHealthListener();
        if (health != null) {
            health.heal(player, max * 0.30);
        } else {
            player.setHealth(Math.min(max, player.getHealth() + max * 0.30));
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 1, true, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 30, 0, false, false, false));
        world.playSound(at, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1f, 1.4f);
        world.playSound(at, Sound.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 0.8f, 1.3f);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 0.6f, 1.6f);
        // a second sunrise: a flare at the heart, two rings of light running out over the ground, embers rising
        Vfx.burst(at.clone().add(0, 1.0, 0), SUN_CORE, 2.0, 12);
        WeaponVfx.shock(at.clone().add(0, 0.08, 0), UP, GOLD, 0.6, NOVA_RADIUS, 9);
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> WeaponVfx.shock(at.clone().add(0, 0.12, 0), UP, SUN_CORE, 0.4, NOVA_RADIUS * 0.8, 8), 3L);
        WeaponVfx.drift(at.clone().add(0, 0.6, 0), WeaponVfx.Piece.EMBER, GOLD, 6, 0.9, new Vector(0, 0.9, 0), 0.14, 22);
        DamageSource source = DamageSource.builder(DamageType.MAGIC).withCausingEntity(player).withDirectEntity(player).build();
        for (Entity e : world.getNearbyEntities(at, NOVA_RADIUS, 3.0, NOVA_RADIUS)) {
            if (e instanceof LivingEntity living && !e.equals(player) && canHit(living)) {
                living.damage(NOVA_DAMAGE, source);
                living.setFireTicks(Math.max(living.getFireTicks(), 40));
                Vector push = living.getLocation().toVector().subtract(at.toVector()).setY(0);
                if (push.lengthSquared() > 1e-4) {
                    living.setVelocity(push.normalize().multiply(0.9).setY(0.35));
                }
            }
        }
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text("Second Dawn", net.kyori.adventure.text.format.NamedTextColor.GOLD));
    }

    private boolean wearsSet(Player player) {
        ItemStack[] armor = player.getInventory().getArmorContents();
        if (armor == null || armor.length < 4) {
            return false;
        }
        // Armor contents run boots -> helmet.
        for (int i = 0; i < 4; i++) {
            if (!SET[3 - i].equalsIgnoreCase(itemManager.getItemId(armor[i]))) {
                return false;
            }
        }
        return true;
    }

    private static boolean canHit(LivingEntity target) {
        if (target instanceof Player || target instanceof ArmorStand) {
            return false;
        }
        if (target.isInvulnerable() || target.hasMetadata("NPC")) {
            return false;
        }
        if (target instanceof Tameable tameable && tameable.isTamed()) {
            return false;
        }
        return !(AetherEntities.isPet(target) || AetherEntities.isBossMinion(target) || AetherEntities.isSetMinion(target));
    }
}
