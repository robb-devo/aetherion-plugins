package de.aetherion.items.gun;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.combat.DamageNumbers;
import de.aetherion.items.combat.ScriptedHits;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.gun.GunFx.Sight;
import de.aetherion.items.gun.GunLook.Variant;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.ItemCapability;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * The Lullbreaker in the hand (Robb 2026-12-11: "ne art revolver ... wenn man nich zielt, is es ne art pump gun.
 * wenn man zielt, ne art jagd gewehr").
 *
 * <ul>
 *   <li><b>Left click</b> fires. Not aiming it is the scatter barrel: a cone of pellets, brutal up close, a pump
 *       between two shots. </li>
 *   <li><b>Hold right click</b> aims: the gun comes to the eye, the world comes nearer, walking is slow. A left
 *       click is now the rifled barrel: one exact shot a long way. Standing still closes the sights; locked, the
 *       shot is a sure crit and goes through foes, and a kill with it gives its round back. A head takes more. </li>
 *   <li>Six chambers. An empty gun reloads itself; <b>Sneak + left click</b> (not aiming) reloads early.</li>
 * </ul>
 *
 * None of this touches F (parry), the dash or the roll. Shots are rays, not projectiles: what the crosshair is on
 * is hit. Damage goes the scripted way of the boss weapons' abilities (a share of the wielder's own damage stat,
 * one call per foe however many pellets found it), so armour, boosters and the boss rules decide as everywhere.
 * Every number is in {@link GunConfig}.
 */
public final class GunService implements Listener {

    /** What the HUD draws round the crosshair ({@code de.aetherion.items.hud.GunHud}). */
    public record View(boolean aiming, int aimFrame, boolean locked, boolean ready, int rounds, int chambers,
                       boolean reloading, int reloadEighths, int hit) {
    }

    private static GunService instance;

    private final AetherionItems plugin;
    private final ItemManager items;
    private final ActiveEquipmentStats stats;
    private final GunConfig config;
    private final Map<UUID, GunState> states = new HashMap<>();
    private final NamespacedKey slowKey = ItemKeys.key("gun_aim");

    public GunService(AetherionItems plugin, ItemManager items) {
        this.plugin = plugin;
        this.items = items;
        this.stats = new ActiveEquipmentStats(items);
        this.config = GunConfig.load(plugin);
    }

    public void start() {
        instance = this;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    /** Plugin disable: every gun back at the hip, every aim undone. */
    public static void shutdown() {
        GunService service = instance;
        instance = null;
        if (service != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                GunState state = service.states.get(player.getUniqueId());
                if (state != null && state.active) {
                    service.release(player, state, true);
                }
            }
            service.states.clear();
        }
        GunFx.shutdown();
    }

    /** One line for the start-up proof. */
    public String proof() {
        return "Lullbreaker: " + (config.enabled ? "on" : "off") + ", " + config.chambers + " chambers, scatter "
                + config.pellets + " x " + config.pelletShare + ", rifle x " + config.rifleShare + ", zoom " + config.zoom;
    }

    /** The sights of a player who holds the gun; null for everybody else. */
    public static View view(Player player) {
        GunService service = instance;
        GunState s = service == null || player == null ? null : service.states.get(player.getUniqueId());
        if (s == null || !s.active) {
            return null;
        }
        long tick = Bukkit.getCurrentTick();
        GunConfig c = service.config;
        boolean ready = tick >= s.readyAt && !s.reloading() && s.rounds > 0;
        int frame = 0;
        if (s.aiming && tick >= s.readyAt) {
            frame = s.locked ? 5 : Math.min(4, (int) Math.floor(s.steady * 5.0));
        }
        int eighths = 0;
        int rounds = s.rounds;
        if (s.reloading()) {
            double done = (tick - s.reloadStart) / (double) Math.max(1L, s.reloadEnd - s.reloadStart);
            eighths = Math.max(0, Math.min(8, (int) Math.round(done * 8.0)));
            rounds = s.loaded;
        }
        return new View(s.aiming, frame, s.locked, ready, rounds, c.chambers, s.reloading(), eighths,
                tick < s.hitUntil ? s.hitKind : 0);
    }

    /* ------------------------------------------------------------------------------------------ input */

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() == Action.PHYSICAL) {
            return;
        }
        Player player = event.getPlayer();
        GunState s = held(player);
        if (s == null) {
            return;
        }
        Action action = event.getAction();
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            s.lastRight = Bukkit.getCurrentTick();
            return;
        }
        if (action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);            // the gun digs nothing
        }
        trigger(player, s);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        GunState s = held(event.getPlayer());
        if (s != null) {
            s.lastRight = Bukkit.getCurrentTick();        // aiming with a foe in arm's reach is still aiming
        }
    }

    /** A left click on a mob in reach: no blow with the barrel, the gun fires. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPreAttack(PrePlayerAttackEntityEvent event) {
        GunState s = held(event.getPlayer());
        if (s != null) {
            event.setCancelled(true);
            trigger(event.getPlayer(), s);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockDamage(BlockDamageEvent event) {
        if (held(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (held(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    /** The arm swings when something is dropped; that swing is no shot. A dropped gun lies there at the hip. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        GunState s = states.get(event.getPlayer().getUniqueId());
        if (s != null) {
            s.lastDrop = Bukkit.getCurrentTick();
        }
        ItemStack dropped = event.getItemDrop().getItemStack();
        if (GunLook.isGun(items, dropped) && GunLook.apply(dropped, Variant.HIP, config)) {
            event.getItemDrop().setItemStack(dropped);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        GunState s = states.get(player.getUniqueId());
        if (s != null && s.active) {
            release(player, s);
        }
    }

    /** A server that stopped in the middle of an aim left the slow on the player (modifiers are saved with them). */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        AttributeInstance speed = event.getPlayer().getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(slowKey) != null) {
            speed.removeModifier(slowKey);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        GunState s = states.remove(event.getPlayer().getUniqueId());
        if (s != null && s.active) {
            release(event.getPlayer(), s, true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        GunState s = states.get(event.getEntity().getUniqueId());
        if (s != null && s.active) {
            release(event.getEntity(), s, true);
        }
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        GunState s = states.get(event.getPlayer().getUniqueId());
        if (s != null && s.active) {
            release(event.getPlayer(), s);
        }
    }

    /** The state of a player who has the gun in the main hand right now; null otherwise. */
    private GunState held(Player player) {
        if (!config.enabled || player.getGameMode() == GameMode.SPECTATOR || player.isDead()
                || !GunLook.isGun(items, player.getInventory().getItemInMainHand())) {
            return null;
        }
        return states.computeIfAbsent(player.getUniqueId(), id -> new GunState(config.chambers));
    }

    /* ------------------------------------------------------------------------------------------ the tick */

    private void tick() {
        long tick = Bukkit.getCurrentTick();
        for (Player player : Bukkit.getOnlinePlayers()) {
            GunState s = held(player);
            if (s == null) {
                s = states.get(player.getUniqueId());
                if (s != null && s.active) {
                    release(player, s);
                }
                continue;
            }
            if (!s.active) {
                take(player, s, tick);
            }
            reload(player, s, tick);
            aim(player, s, tick);
            if (s.rounds <= 0 && !s.reloading() && tick >= s.readyAt) {
                startReload(player, s, tick);
            }
            look(player, s, tick);
            haste(player, s, tick);
        }
    }

    /** The gun comes into the hand. */
    private void take(Player player, GunState s, long tick) {
        s.active = true;
        s.aiming = false;
        s.steady = 0.0;
        s.locked = false;
        s.reloadEnd = 0L;
        s.lastRight = Long.MIN_VALUE;
        s.readyAt = Math.max(s.readyAt, tick + 6);            // the draw
        s.shotAt = Long.MIN_VALUE;
        s.hasteAt = Long.MIN_VALUE;
        s.checkedAt = Long.MIN_VALUE;
        Location at = player.getLocation();
        s.x = at.getX();
        s.y = at.getY();
        s.z = at.getZ();
        GunSounds.at(player.getLocation(), GunSounds.SPIN, 0.7f, GunSounds.vary(1.0));
    }

    /** The gun leaves the hand (or its holder the world): nothing of the aim, the look or the Haste stays. */
    private void release(Player player, GunState s) {
        release(player, s, false);
    }

    /**
     * {@code leaving}: the player quits or has died. Their speeds are only set back plainly then (HealthListener
     * redoes them on the next join or respawn); it is no moment to run the whole stat refresh on them.
     */
    private void release(Player player, GunState s, boolean leaving) {
        s.active = false;
        if (s.aiming) {
            aimEnd(player, s, false, leaving);
        }
        s.reloadEnd = 0L;
        s.steady = 0.0;
        s.locked = false;
        PlayerInventory inventory = player.getInventory();
        for (ItemStack stack : inventory.getContents()) {
            if (GunLook.isGun(items, stack)) {
                GunLook.apply(stack, Variant.HIP, config);
            }
        }
        if (config.hideSwing) {
            PotionEffect haste = player.getPotionEffect(PotionEffectType.HASTE);
            if (haste != null && haste.getAmplifier() == GunLook.HASTE_AMPLIFIER && !haste.hasIcon()
                    && haste.getDuration() <= 40) {
                PotionEffect under = haste.getHiddenPotionEffect();       // a real Haste the gun's one covered
                player.removePotionEffect(PotionEffectType.HASTE);
                if (under != null) {
                    player.addPotionEffect(under);
                }
            }
        }
    }

    /** Keeps the held item's look in step with what the gun is doing. */
    private void look(Player player, GunState s, long tick) {
        Variant want = s.reloading() ? Variant.OPEN : s.aiming ? Variant.AIM : Variant.HIP;
        if (want == s.variant && tick - s.checkedAt < 20) {
            return;
        }
        s.checkedAt = tick;
        s.variant = want;
        GunLook.apply(player.getInventory().getItemInMainHand(), want, config);
    }

    private void haste(Player player, GunState s, long tick) {
        if (!config.hideSwing || tick - s.hasteAt < 10) {
            return;
        }
        s.hasteAt = tick;
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 25, GunLook.HASTE_AMPLIFIER, false, false, false));
    }

    /* ------------------------------------------------------------------------------------------ aiming */

    private void aim(Player player, GunState s, long tick) {
        boolean want = !s.reloading() && s.lastRight != Long.MIN_VALUE && tick - s.lastRight <= config.holdTicks;
        if (want && !s.aiming) {
            s.aiming = true;
            s.steady = 0.0;
            s.locked = false;
            GunSounds.self(player, GunSounds.AIM, 0.7f, 1.0f);
        } else if (!want && s.aiming) {
            aimEnd(player, s, true);
        }
        Location at = player.getLocation();
        double dx = at.getX() - s.x;
        double dy = at.getY() - s.y;
        double dz = at.getZ() - s.z;
        s.x = at.getX();
        s.y = at.getY();
        s.z = at.getZ();
        if (!s.aiming) {
            return;
        }
        AttributeInstance speed = player.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        if (speed != null) {
            if (config.slow > 0.0 && speed.getModifier(slowKey) == null) {
                speed.addModifier(new AttributeModifier(slowKey, -config.slow, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
            }
            if (config.zoom > 1.0) {
                GunZoom.set(player, GunZoom.walkingSpeed(speed.getValue(), config.zoom));
            }
        }
        boolean moved = dx * dx + dy * dy + dz * dz > config.moveTolerance * config.moveTolerance;
        if (tick < s.readyAt) {
            s.steady = 0.0;                                   // the bolt is still on its way
        } else if (moved) {
            s.steady = Math.max(0.0, s.steady - 0.2);
        } else {
            s.steady = Math.min(1.0, s.steady + 1.0 / config.steadyTicks);
        }
        boolean locked = s.steady >= 1.0;
        if (locked && !s.locked) {
            GunSounds.self(player, GunSounds.STEADY, 0.6f, 1.0f);
            GunFx.lockGlint(player, Sight.of(player));
        }
        s.locked = locked;
    }

    private void aimEnd(Player player, GunState s, boolean sound) {
        aimEnd(player, s, sound, false);
    }

    private void aimEnd(Player player, GunState s, boolean sound, boolean leaving) {
        s.aiming = false;
        s.steady = 0.0;
        s.locked = false;
        AttributeInstance speed = player.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(slowKey) != null) {
            speed.removeModifier(slowKey);
        }
        // HealthListener owns the pair of speeds that makes the field of view: let it put them back in step
        if (!leaving && plugin.getHealthListener() != null && player.isOnline() && !player.isDead()) {
            plugin.getHealthListener().refreshCombatStats(player);
        } else {
            GunZoom.set(player, 0.1f);
        }
        if (sound && player.isOnline()) {
            GunSounds.self(player, GunSounds.AIM_OFF, 0.6f, 1.0f);
        }
    }

    /* ------------------------------------------------------------------------------------------ the trigger */

    private void trigger(Player player, GunState s) {
        long tick = Bukkit.getCurrentTick();
        if (s.lastTrigger == tick || tick - s.lastDrop <= 1 || !s.active) {
            return;                              // one click reaches us twice (the swing and the blow), a drop swings too
        }
        s.lastTrigger = tick;
        if (s.reloading()) {
            return;
        }
        if (player.isSneaking() && !s.aiming && s.rounds < config.chambers) {
            if (tick >= s.readyAt) {
                startReload(player, s, tick);
            }
            return;
        }
        if (tick < s.readyAt) {
            return;
        }
        if (s.rounds <= 0) {
            GunSounds.at(player.getLocation(), GunSounds.DRY, 0.8f, 1.0f);
            GunFx.dry(Sight.of(player).breech(s.aiming));
            startReload(player, s, tick);
            return;
        }
        s.rounds--;
        s.shotAt = tick;
        if (s.aiming) {
            rifle(player, s, tick);
        } else {
            scatter(player, s, tick);
        }
    }

    private double weaponDamage(Player player) {
        double damage = stats.getStat(player, ItemCapability.DAMAGE);
        return damage > 0.0 ? damage : config.damage;
    }

    private boolean rollCrit(Player player) {
        double chance = stats.getStat(player, ItemCapability.CRIT_CHANCE);
        return chance > 0.0 && ThreadLocalRandom.current().nextDouble() * 100.0 < chance;
    }

    private double critFactor(Player player) {
        return 1.0 + Math.max(0.0, stats.getStat(player, ItemCapability.CRIT_DAMAGE)) / 100.0;
    }

    private Predicate<Entity> foes(Player shooter, Set<UUID> not) {
        return entity -> entity != shooter && GunTargets.is(entity) && (not == null || !not.contains(entity.getUniqueId()));
    }

    /* ------------------------------------------------------------------------------------------ scatter */

    private void scatter(Player player, GunState s, long tick) {
        Sight sight = Sight.of(player);
        World world = player.getWorld();
        Location muzzle = sight.muzzle(false);
        Vector eye = sight.eye().toVector();
        double base = weaponDamage(player);
        boolean crit = rollCrit(player);

        GunSounds.scatter(player.getLocation(), config.scatterVolume);
        GunFx.scatterFlash(sight, muzzle);

        Map<LivingEntity, double[]> found = new LinkedHashMap<>();      // foe -> {share of damage, pellets}
        int onBlocks = 0;
        for (int i = 0; i < config.pellets; i++) {
            Vector way = sight.spread(config.coneDegrees);
            RayTraceResult hit = world.rayTrace(sight.eye(), way, config.scatterRange, FluidCollisionMode.NEVER, true,
                    0.22, foes(player, null));
            Location end;
            if (hit == null) {
                end = sight.eye().clone().add(way.clone().multiply(config.scatterRange));
            } else {
                end = hit.getHitPosition().toLocation(world);
                if (hit.getHitEntity() instanceof LivingEntity foe) {
                    double[] sum = found.computeIfAbsent(foe, f -> new double[2]);
                    sum[0] += config.pelletShare * config.falloff(hit.getHitPosition().distance(eye));
                    sum[1] += 1;
                } else if (hit.getHitBlock() != null && onBlocks++ < 5) {
                    BlockFace face = hit.getHitBlockFace();
                    Vector normal = face == null ? way.clone().multiply(-1) : face.getDirection();
                    GunFx.pelletOnBlock(end, normal, hit.getHitBlock().getBlockData());
                }
            }
            GunFx.pellet(muzzle, end);
        }

        int kind = 0;
        for (Map.Entry<LivingEntity, double[]> e : found.entrySet()) {
            LivingEntity foe = e.getKey();
            double damage = base * e.getValue()[0] * (crit ? critFactor(player) : 1.0);
            int pellets = (int) e.getValue()[1];
            GunFx.scatterWound(foe, pellets, crit);
            strike(player, foe, damage, crit);
            if (config.knockback > 0.0 && foe.isValid() && !foe.isDead()) {
                Vector push = sight.dir().clone().setY(0);
                if (push.lengthSquared() > 1.0E-4) {
                    double force = config.knockback * pellets / (double) config.pellets;
                    foe.setVelocity(foe.getVelocity().add(push.normalize().multiply(force)).setY(
                            Math.max(foe.getVelocity().getY(), 0.12 + 0.2 * force)));
                }
            }
            kind = Math.max(kind, foe.isDead() ? 3 : crit ? 2 : 1);
        }
        if (kind > 0) {
            GunSounds.at(found.keySet().iterator().next().getLocation(), GunSounds.IMPACT, 1.0f, GunSounds.vary(1.0));
        }
        confirm(player, s, tick, kind);
        kick(player, 1.0);

        s.cooldown = config.scatterCooldown;
        s.readyAt = tick + config.scatterCooldown;
        // the pump: back, and home again just before the next shot may leave
        later(player, s, 5, () -> GunSounds.at(player.getLocation(), GunSounds.PUMP_BACK, 0.8f, GunSounds.vary(1.0)));
        later(player, s, Math.max(7, config.scatterCooldown - 4),
                () -> GunSounds.at(player.getLocation(), GunSounds.PUMP_HOME, 0.8f, GunSounds.vary(1.0)));
    }

    /* ------------------------------------------------------------------------------------------ rifle */

    private void rifle(Player player, GunState s, long tick) {
        Sight sight = Sight.of(player);
        World world = player.getWorld();
        Location muzzle = sight.muzzle(true);
        Vector eye = sight.eye().toVector();
        Vector dir = sight.dir();
        boolean steady = s.locked;
        boolean crit = steady || rollCrit(player);
        double base = weaponDamage(player) * config.rifleShare * (crit ? critFactor(player) : 1.0);

        GunSounds.rifle(player.getLocation(), config.rifleVolume);
        GunFx.rifleFlash(sight, muzzle, steady);

        RayTraceResult wall = world.rayTraceBlocks(sight.eye(), dir, config.rifleRange, FluidCollisionMode.NEVER, true);
        double reach = wall == null ? config.rifleRange : wall.getHitPosition().distance(eye);
        int most = steady ? config.pierce : 1;
        Set<UUID> through = new HashSet<>();
        List<RayTraceResult> hits = new ArrayList<>();
        for (int i = 0; i < most; i++) {
            RayTraceResult hit = world.rayTraceEntities(sight.eye(), dir, reach, 0.18, foes(player, through));
            if (hit == null || !(hit.getHitEntity() instanceof LivingEntity foe)) {
                break;
            }
            through.add(foe.getUniqueId());
            hits.add(hit);
        }

        boolean stopped = !hits.isEmpty() && hits.size() >= most;         // the last body it could go through kept it
        Vector endAt = stopped ? hits.get(hits.size() - 1).getHitPosition()
                : wall != null ? wall.getHitPosition() : eye.clone().add(dir.clone().multiply(reach));
        Location end = endAt.toLocation(world);
        GunFx.rifleTrail(plugin, muzzle, end, dir, steady);
        if (!stopped && wall != null && wall.getHitBlock() != null) {
            BlockFace face = wall.getHitBlockFace();
            GunFx.rifleOnBlock(end, face == null ? dir.clone().multiply(-1) : face.getDirection(),
                    wall.getHitBlock().getBlockData());
            GunSounds.at(end, GunSounds.IMPACT, 1.2f, GunSounds.vary(0.8));
        }

        int kind = 0;
        double damage = base;
        for (RayTraceResult hit : hits) {
            LivingEntity foe = (LivingEntity) hit.getHitEntity();
            Location at = hit.getHitPosition().toLocation(world);
            boolean head = foe.getHeight() >= 0.8
                    && hit.getHitPosition().getY() >= foe.getLocation().getY() + foe.getHeight() * config.headshotFrom;
            GunFx.rifleWound(foe, at, dir, crit, head);
            GunSounds.at(at, GunSounds.IMPACT, 1.2f, GunSounds.vary(head ? 1.25 : 1.0));
            strike(player, foe, damage * (head ? config.headshotMult : 1.0), crit);
            kind = Math.max(kind, foe.isDead() ? 3 : (crit || head) ? 2 : 1);
            damage *= config.pierceKeep;
            if (steady && foe.isDead() && config.killRefund && s.rounds < config.chambers) {
                // a locked kill: what the shot set free flies back into its chamber
                s.rounds++;
                GunFx.returned(at, () -> Sight.of(player).breech(true));
                later(player, s, 14, () -> GunSounds.self(player, GunSounds.ROUND, 0.7f, 1.4f));
            }
        }
        confirm(player, s, tick, kind);
        kick(player, 1.6);

        s.steady = 0.0;
        s.locked = false;
        s.cooldown = config.rifleCooldown;
        s.readyAt = tick + config.rifleCooldown;
        later(player, s, 6, () -> GunSounds.at(player.getLocation(), GunSounds.BOLT_OPEN, 0.8f, GunSounds.vary(1.0)));
        later(player, s, Math.max(9, config.rifleCooldown - 5),
                () -> GunSounds.at(player.getLocation(), GunSounds.BOLT_HOME, 0.8f, GunSounds.vary(1.0)));
    }

    /* ------------------------------------------------------------------------------------------ hits */

    private void strike(Player player, LivingEntity foe, double damage, boolean crit) {
        if (damage <= 0.0) {
            return;
        }
        if (crit) {
            DamageNumbers.markCrit(player);
        }
        foe.setNoDamageTicks(0);                  // the second barrel of a quick pair must not be swallowed
        ScriptedHits.run(() -> foe.damage(damage, player));
    }

    /** The shooter hears and sees that the shot found something. */
    private void confirm(Player player, GunState s, long tick, int kind) {
        if (kind <= 0) {
            return;
        }
        s.hitKind = kind;
        s.hitUntil = tick + (kind == 3 ? 7 : 5);
        GunSounds.self(player, kind == 3 ? GunSounds.HIT_KILL : kind == 2 ? GunSounds.HIT_CRIT : GunSounds.HIT, 0.7f, 1.0f);
    }

    /** The recoil: the client's own short tilt, as the combat system uses it for a blow taken (no damage). */
    private void kick(Player player, double strength) {
        if (!config.kick) {
            return;
        }
        try {
            float side = (float) ((ThreadLocalRandom.current().nextBoolean() ? 1 : -1) * (8.0 + 14.0 * strength));
            player.playHurtAnimation(side);
        } catch (Throwable ignored) {
            // an older server: no tilt, the rest still plays
        }
    }

    /** Something a shot started that only happens if the gun is still in the hand and that shot was the last. */
    private void later(Player player, GunState s, int ticks, Runnable what) {
        long shot = s.shotAt;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (s.active && s.shotAt == shot && !s.reloading() && player.isOnline()) {
                what.run();
            }
        }, ticks);
    }

    /* ------------------------------------------------------------------------------------------ reload */

    private void startReload(Player player, GunState s, long tick) {
        if (s.reloading() || s.rounds >= config.chambers) {
            return;
        }
        if (s.aiming) {
            aimEnd(player, s, false);
        }
        s.reloadStart = tick;
        s.reloadEnd = tick + config.reloadTicks;
        s.reloadFrom = s.rounds;
        s.loaded = s.rounds;
        s.shotAt = Long.MIN_VALUE;
        GunSounds.at(player.getLocation(), GunSounds.OPEN, 0.9f, GunSounds.vary(1.0));
    }

    /** The reload's beats: out with the spent casings, a round of spirit into every empty chamber, shut. */
    private void reload(Player player, GunState s, long tick) {
        if (!s.reloading()) {
            return;
        }
        long t = tick - s.reloadStart;
        int total = config.reloadTicks;
        int spent = config.chambers - s.reloadFrom;
        int loadFrom = 12;
        int loadTo = total - 10;
        if (t == 5) {
            GunFx.eject(plugin, player, spent);
        } else if (t == 9) {
            GunSounds.at(player.getLocation(), GunSounds.CASINGS, 0.8f, GunSounds.vary(1.0));
        } else if (t == loadFrom - 1) {
            GunSounds.at(player.getLocation(), GunSounds.CHARGE, 0.6f, 1.0f);
        }
        if (t >= loadFrom && t < loadTo && spent > 0) {
            int due = s.reloadFrom + (int) Math.min(spent, 1 + (t - loadFrom) * spent / Math.max(1, loadTo - loadFrom));
            while (s.loaded < due) {
                s.loaded++;
                GunSounds.at(player.getLocation(), GunSounds.ROUND, 0.7f, 0.9f + 0.07f * s.loaded);
                GunFx.round(Sight.of(player).breech(false));
            }
        }
        if (t == total - 6) {
            Sight sight = Sight.of(player);
            GunSounds.at(player.getLocation(), GunSounds.CLOSE, 0.9f, GunSounds.vary(1.0));
            GunFx.shut(sight.breech(false), sight.dir());
        }
        if (t >= total) {
            s.rounds = config.chambers;
            s.loaded = config.chambers;
            s.reloadEnd = 0L;
            s.readyAt = tick + 4;
            s.cooldown = 4;
            GunSounds.at(player.getLocation(), GunSounds.SPIN, 0.8f, GunSounds.vary(1.15));
        }
    }
}
