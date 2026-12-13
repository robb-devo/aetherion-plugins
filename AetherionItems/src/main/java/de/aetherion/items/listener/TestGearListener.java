package de.aetherion.items.listener;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.items.combat.AbilityCooldownHud;

import de.aetherion.core.AetherKeys;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.ItemCapability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unique abilities for Test Arena sandbox gear.
 */
public final class TestGearListener implements Listener {

    private final JavaPlugin plugin;
    private final ItemManager itemManager;
    private final ActiveEquipmentStats equipmentStats;
    private final TestPrototypeAbilities prototypes;

    private final Map<UUID, Long> echoReady = new ConcurrentHashMap<>();
    private final Map<UUID, SyncHit> paritySync = new ConcurrentHashMap<>();
    private final Map<UUID, Long> charmCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> contractCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> nullstepCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> plateReflectCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> metroNext = new ConcurrentHashMap<>();
    private final Map<UUID, Long> stormCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> sonicCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> judgmentCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> dashCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cycloneCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> prismCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cascadeCd = new ConcurrentHashMap<>();

    private final Map<UUID, Long> meteorCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cataclysmCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> runeSigilCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> worldSplitterCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> vesperCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> deepsongCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> terminusCd = new ConcurrentHashMap<>();

    public TestGearListener(JavaPlugin plugin, ItemManager itemManager) {
        this.plugin = plugin;
        this.itemManager = itemManager;
        this.equipmentStats = new ActiveEquipmentStats(itemManager);
        this.prototypes = new TestPrototypeAbilities(plugin);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        ItemStack item = event.getItem();
        if (resolveId(item) != null) {
            event.setCancelled(true);
            return;
        }
        if (item != null && item.hasItemMeta() && item.getItemMeta().isUnbreakable()
                && itemManager.isAetherionItem(item)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        String id = resolveId(player.getInventory().getItemInMainHand());
        if (id == null) {
            return;
        }

        if ("parity_gauntlets".equalsIgnoreCase(id)) {
            applyParity(player, victim, event);
        }
    }

    /**
     * A-13: the Echo reads the hit after the combat kit's light-swing (spam-click) cut and combo bonus, which also run
     * at HIGH. Within one priority Bukkit calls listeners in the order they were registered, and the combat kit
     * registers last, so this part is its own listener that {@code AetherionItems} registers after the kit (before,
     * the Echo took 40 % of the uncut number). The Echo's own delayed strike is a scripted hit and never echoes again.
     */
    public org.bukkit.event.Listener echoAfterCombatKit() {
        return new EchoTrigger();
    }

    /** See {@link #echoAfterCombatKit()}. */
    public final class EchoTrigger implements org.bukkit.event.Listener {

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onEchoHit(EntityDamageByEntityEvent event) {
            if (!(event.getDamager() instanceof Player player)) {
                return;
            }
            if (!(event.getEntity() instanceof LivingEntity victim)) {
                return;
            }
            if (de.aetherion.items.combat.ScriptedHits.isActive()
                    || !"echo_blade".equalsIgnoreCase(resolveId(player.getInventory().getItemInMainHand()))) {
                return;
            }
            double damage = event.getFinalDamage();
            if (damage > 0.0) {
                scheduleEcho(player, victim, damage);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHurt(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!"softlock_plate".equalsIgnoreCase(resolveId(player.getInventory().getChestplate()))) {
            return;
        }
        long tick = Bukkit.getCurrentTick();
        Long next = plateReflectCd.get(player.getUniqueId());
        if (next != null && tick < next) {
            return;
        }
        if (Math.random() > 0.10) {
            return;
        }
        if (!(event.getDamager() instanceof LivingEntity attacker)) {
            return;
        }
        plateReflectCd.put(player.getUniqueId(), tick + 30L);
        de.aetherion.items.combat.ScriptedHits.run(() -> attacker.damage(8.0, player));
        de.aetherion.core.api.Vfx.particle(player.getWorld(), Particle.DAMAGE_INDICATOR, attacker.getLocation().add(0, 1, 0), 6, 0.3, 0.4, 0.3, 0);
        player.playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 0.7f, 1.4f);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onVanillaBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        if (!"metronome_bow".equalsIgnoreCase(resolveId(event.getBow()))) {
            return;
        }
        event.setCancelled(true);
        event.setConsumeItem(false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        EquipmentSlot hand = event.getHand() == null ? EquipmentSlot.HAND : event.getHand();
        Player player = event.getPlayer();
        ItemStack stack = hand == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();
        String id = resolveId(stack);
        if (id == null) {
            return;
        }

        if ("metronome_bow".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            fireMetronome(player);
            return;
        }

        if ("rulebreaker_charm".equalsIgnoreCase(id)) {
            event.setCancelled(true);
            long tick = Bukkit.getCurrentTick();
            Long next = charmCd.get(player.getUniqueId());
            if (next != null && tick < next) {
                AbilityCooldownHud.denied(player, id);
                return;
            }
            charmCd.put(player.getUniqueId(), tick + 240L);
            AbilityCooldownHud.armPinned(player, id, "Writ", tick + 240L);
            player.removePotionEffect(PotionEffectType.SLOWNESS);
            player.removePotionEffect(PotionEffectType.MINING_FATIGUE);
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0, true, true, true));
            ActionBarLane.show(player, "§6Writ of Exception §7cleared hindrances.");
            player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.9f, 1.3f);
            return;
        }

        if ("broker_contract".equalsIgnoreCase(id)) {
            event.setCancelled(true);
            long tick = Bukkit.getCurrentTick();
            Long next = contractCd.get(player.getUniqueId());
            if (next != null && tick < next) {
                AbilityCooldownHud.denied(player, id);
                return;
            }
            contractCd.put(player.getUniqueId(), tick + 280L);
            AbilityCooldownHud.armPinned(player, id, "Contract", tick + 280L);
            double hp = player.getHealth();
            player.setHealth(Math.max(1.0, hp * 0.90));
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 160, 1, true, true, true));
            ActionBarLane.show(player, "§eBargain sealed. §7−10% HP · Strength II 8s.");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.9f, 1.1f);
            de.aetherion.core.api.Vfx.particle(player.getWorld(), Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1, 0), 12, 0.4, 0.5, 0.4, 0);
            return;
        }

        if ("stormcaller_maul".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            long tick = Bukkit.getCurrentTick();
            if (prototypes.isStormBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§eStorm §7still raging…"));
                return;
            }
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = stormCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                stormCd.put(player.getUniqueId(), tick + 480L);
                AbilityCooldownHud.arm(player, id, "Storm", tick + 480L, stack);
            }
            double dmg = Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE));
            prototypes.castStorm(player, dmg);
            return;
        }

        if ("resonance_scythe".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = sonicCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                int tier = de.aetherion.items.blueprint.BlueprintUpgrade.tier(stack);
                long sonicReady = tick
                        + de.aetherion.items.blueprint.BlueprintUpgrade.resonanceCooldownTicks(tier);
                sonicCd.put(player.getUniqueId(), sonicReady);
                AbilityCooldownHud.arm(player, id, "Resonance", sonicReady, stack);
            }
            double dmg = Math.max(28.0, equipmentStats.getStat(player, ItemCapability.DAMAGE));
            prototypes.castSonic(player, dmg);
            return;
        }

        if ("judgment_staff".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isBeamBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§aBeam §7still locking…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = judgmentCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                judgmentCd.put(player.getUniqueId(), tick + 500L);
                AbilityCooldownHud.arm(player, id, "Judgment", tick + 500L, stack);
            }
            prototypes.castJudgmentBeam(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }

        if ("dash_dagger".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isDashBusy(player.getUniqueId())) {
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = dashCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                dashCd.put(player.getUniqueId(), tick + 80L);
                AbilityCooldownHud.arm(player, id, "Dash", tick + 80L, stack);
            }
            prototypes.castDash(player);
            return;
        }

        if ("cyclone_rod".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isTornadoBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§fCyclone §7already spinning…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = cycloneCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                cycloneCd.put(player.getUniqueId(), tick + 400L);
                AbilityCooldownHud.arm(player, id, "Cyclone", tick + 400L, stack);
            }
            prototypes.castTornado(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }

        if ("prism_staff".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isPrismBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§dPrisms §7already orbiting…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = prismCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                prismCd.put(player.getUniqueId(), tick + 450L);
                AbilityCooldownHud.arm(player, id, "Prism", tick + 450L, stack);
            }
            prototypes.castPrismBang(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }

        if ("cascade_shortbow".equalsIgnoreCase(id) && player.isSneaking()) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isCascadeBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§6Cascade §7in flight…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = cascadeCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                cascadeCd.put(player.getUniqueId(), tick + 200L);
                AbilityCooldownHud.arm(player, id, "Cascade", tick + 200L, stack);
            }
            prototypes.castCascadeBolt(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
        }


        if ("meteor_mace".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isMeteorBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§cMeteor §7still falling…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = meteorCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                meteorCd.put(player.getUniqueId(), tick + 400L);
                AbilityCooldownHud.arm(player, "meteor_mace", "Meteor", tick + 400L, stack);
            }
            prototypes.castMeteor(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }


        if ("cataclysm_rod".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isCataclysmBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§cNova §7still unfolding…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = cataclysmCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                cataclysmCd.put(player.getUniqueId(), tick + 600L);
                AbilityCooldownHud.arm(player, "cataclysm_rod", "Cataclysm", tick + 600L, stack);
            }
            prototypes.castCataclysm(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }


        if ("rune_sigil".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isRuneSigilBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§bSigil §7still unfolding…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = runeSigilCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                runeSigilCd.put(player.getUniqueId(), tick + 500L);
                AbilityCooldownHud.arm(player, "rune_sigil", "Rune Sigil", tick + 500L, stack);
            }
            prototypes.castRuneSigil(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }


        if ("world_splitter".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isWorldSplitterBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§5Rift §7still open…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = worldSplitterCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                worldSplitterCd.put(player.getUniqueId(), tick + 700L);
                AbilityCooldownHud.arm(player, "world_splitter", "World Split", tick + 700L, stack);
            }
            prototypes.castWorldSplitter(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }


        if ("vesper_bell".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isVesperBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§6Hymn §7still sounding…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = vesperCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                vesperCd.put(player.getUniqueId(), tick + 600L);
                AbilityCooldownHud.arm(player, "vesper_bell", "Vesper", tick + 600L, stack);
            }
            prototypes.castVesperBell(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }


        if ("deepsong_conch".equalsIgnoreCase(id)) {
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (prototypes.isDeepsongBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§3The sea §7is still moving…"));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = deepsongCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                deepsongCd.put(player.getUniqueId(), tick + 900L);
                AbilityCooldownHud.arm(player, "deepsong_conch", "Deepsong", tick + 900L, stack);
            }
            prototypes.castDeepsong(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
            return;
        }


        if ("terminus".equalsIgnoreCase(id)) {
            // A lightning rod underneath: never let either hand place it.
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (hand != EquipmentSlot.HAND) {
                return;
            }
            if (prototypes.isTerminusBusy(player.getUniqueId())) {
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§7The world already has an edge."));
                return;
            }
            long tick = Bukkit.getCurrentTick();
            if (!TestPrototypeAbilities.freeCd(player)) {
                Long next = terminusCd.get(player.getUniqueId());
                if (next != null && tick < next) {
                    AbilityCooldownHud.denied(player, id);
                    return;
                }
                terminusCd.put(player.getUniqueId(), tick + 1200L);
                AbilityCooldownHud.arm(player, "terminus", "Terminus", tick + 1200L, stack);
            }
            prototypes.castTerminus(player, Math.max(40.0, equipmentStats.getStat(player, ItemCapability.DAMAGE)));
        }
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) {
            return;
        }
        Player player = event.getPlayer();
        if (!"nullstep_boots".equalsIgnoreCase(resolveId(player.getInventory().getBoots()))) {
            return;
        }
        if (player.isOnGround()) {
            return;
        }
        long tick = Bukkit.getCurrentTick();
        Long next = nullstepCd.get(player.getUniqueId());
        if (next != null && tick < next) {
            return;
        }
        nullstepCd.put(player.getUniqueId(), tick + 120L);
        player.setVelocity(player.getVelocity().multiply(0.2).setY(0.08));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 45, 0, true, false, true));
        de.aetherion.core.api.Vfx.particle(player.getWorld(), Particle.REVERSE_PORTAL, player.getLocation(), 16, 0.3, 0.2, 0.3, 0.02);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 1.6f);
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§3Void Tread"));
    }

    private void fireMetronome(Player player) {
        long tick = Bukkit.getCurrentTick();
        Long next = metroNext.get(player.getUniqueId());
        if (next != null && tick < next) {
            return;
        }
        metroNext.put(player.getUniqueId(), tick + 12L);

        boolean onBeat = (tick % 40L) >= 28L;
        double damage = Math.max(8.0, equipmentStats.getStat(player, ItemCapability.DAMAGE));
        double critChance = equipmentStats.getStat(player, ItemCapability.CRIT_CHANCE);
        double critDamage = equipmentStats.getStat(player, ItemCapability.CRIT_DAMAGE);
        damage *= onBeat ? 1.40 : 0.55;
        boolean crit = onBeat && critChance > 0.0 && Math.random() * 100.0 < critChance;
        if (crit) {
            damage *= 1.0 + Math.max(0.0, critDamage) / 100.0;
        }

        Vector velocity = player.getEyeLocation().getDirection().normalize().multiply(onBeat ? 3.2 : 2.4);
        Arrow arrow = player.launchProjectile(Arrow.class, velocity);
        arrow.setShooter(player);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arrow.setCritical(onBeat || crit);
        arrow.setDamage(1.0);
        arrow.getPersistentDataContainer().set(ItemKeys.shortbow(), PersistentDataType.BYTE, (byte) 1);
        arrow.getPersistentDataContainer().set(ItemKeys.damage(), PersistentDataType.DOUBLE, damage);
        if (crit) {
            de.aetherion.items.combat.DamageNumbers.tagCrit(arrow);
        }

        player.getWorld().playSound(player.getLocation(),
                onBeat ? Sound.BLOCK_NOTE_BLOCK_PLING : Sound.BLOCK_NOTE_BLOCK_BASS,
                0.8f, onBeat ? 1.6f : 0.6f);
        if (onBeat) {
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§c§lON BEAT"));
            de.aetherion.core.api.Vfx.particle(player.getWorld(), Particle.NOTE, player.getEyeLocation(), 4, 0.2, 0.2, 0.2, 0);
        } else {
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§8off-beat"));
        }
    }

    private void scheduleEcho(Player player, LivingEntity victim, double damage) {
        long tick = Bukkit.getCurrentTick();
        Long gate = echoReady.get(player.getUniqueId());
        if (gate != null && tick < gate) {
            return;
        }
        echoReady.put(player.getUniqueId(), tick + 8L);
        EchoBladeAfterimage.cast(plugin, player, victim, Math.max(2.0, damage * 0.40));
    }

    private void applyParity(Player player, LivingEntity victim, EntityDamageByEntityEvent event) {
        long now = System.currentTimeMillis();
        SyncHit prev = paritySync.get(player.getUniqueId());
        Location chest = victim.getLocation().add(0, victim.getHeight() * 0.6, 0);
        if (prev != null && now - prev.timeMs <= 900L && !prev.target.equals(victim.getUniqueId())) {
            event.setDamage(event.getDamage() * 1.55);
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§b§lTWIN SYNC"));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.5f);
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.5f, 1.8f);
            // The show: a bolt snaps from the first mark to the second, both marks flare.
            org.bukkit.entity.Entity first = Bukkit.getEntity(prev.target);
            de.aetherion.core.api.Vfx.burst(chest, PARITY_CYAN, 1.1, 8);
            de.aetherion.items.hud.WeaponVfx.stamp(chest, de.aetherion.items.hud.WeaponVfx.Seal.PARITY, PARITY_WHITE, 0.62, 10);
            if (first instanceof LivingEntity other && other.isValid() && other.getWorld() == victim.getWorld()) {
                Location from = other.getLocation().add(0, other.getHeight() * 0.6, 0);
                org.bukkit.util.Vector link = chest.toVector().subtract(from.toVector());
                de.aetherion.core.api.Vfx.bolt(from, chest, PARITY_WHITE, 6);
                de.aetherion.core.api.Vfx.beam(from, chest, PARITY_CYAN, 0.16, 6);
                // both halves of the mark close: the first target's half flares too, and a ring leaves each along the link
                de.aetherion.items.hud.WeaponVfx.stamp(from, de.aetherion.items.hud.WeaponVfx.Seal.PARITY, PARITY_WHITE, 0.62, 10);
                de.aetherion.items.hud.WeaponVfx.shock(from, link, PARITY_CYAN, 0.2, 1.0, 7);
                de.aetherion.items.hud.WeaponVfx.shock(chest, link, PARITY_CYAN, 0.2, 1.0, 7);
                de.aetherion.core.api.Vfx.rune(other.getLocation().add(0, 0.05, 0), PARITY_CYAN, 0.9, 10);
            }
            de.aetherion.items.hud.WeaponVfx.fling(chest, de.aetherion.items.hud.WeaponVfx.Piece.SHARD, PARITY_CYAN, 6,
                    new org.bukkit.util.Vector(0, 1, 0), 0.85, 0.3, 0.04, 0.15, 10);
            de.aetherion.core.api.Vfx.rune(victim.getLocation().add(0, 0.05, 0), PARITY_CYAN, 0.9, 10);
            paritySync.remove(player.getUniqueId());
            return;
        }
        paritySync.put(player.getUniqueId(), new SyncHit(victim.getUniqueId(), now));
        // First tag: the twin mark hangs over the foe and runs down with the 0.9 s the second hit has.
        de.aetherion.core.api.Vfx.spark(chest, PARITY_CYAN, 0.6);
        de.aetherion.items.hud.WeaponVfx.mark(victim, victim.getHeight() + 0.55, de.aetherion.items.hud.WeaponVfx.Seal.PARITY,
                PARITY_CYAN, 0.36, 18);
        de.aetherion.core.api.Vfx.ring(victim.getLocation().add(0, 0.05, 0), PARITY_CYAN, 0.7, 18);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.6f, 1.6f);
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text("§7Tag another target within §f0.9s"));
    }

    private String resolveId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String stamped = item.getItemMeta().getPersistentDataContainer().get(
                AetherKeys.namespaced("aetherion", "test_gear"),
                PersistentDataType.STRING
        );
        if (stamped != null && !stamped.isBlank()) {
            return stamped;
        }
        return itemManager.getItemId(item);
    }

    private static final org.bukkit.Color PARITY_CYAN = org.bukkit.Color.fromRGB(0x6FE7FF);
    private static final org.bukkit.Color PARITY_WHITE = org.bukkit.Color.fromRGB(0xF2FDFF);

    private record SyncHit(UUID target, long timeMs) {
    }
}
