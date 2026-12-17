package de.aetherion.items.listener;

import de.aetherion.core.AetherEntities;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.CompressedResource;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.CompactBonusSource;
import de.aetherion.items.manager.EquippedGear;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.manager.StatProvider;
import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.skill.SkillService;
import de.aetherion.items.util.WorldLight;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ProgressionEffects implements Listener, StatProvider {

    private static final Set<UUID> reflecting = new HashSet<>();

    private static CompactBonusSource compactBonusSource;

    private final ItemManager items;
    private final HealthListener health;

    public ProgressionEffects(AetherionItems plugin, ItemManager items, HealthListener health) {
        this.items = items;
        this.health = health;
        ActiveEquipmentStats.registerProvider(this);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickRings, 20L, 20L);
    }

    public static void registerCompactBonus(CompactBonusSource source) {
        compactBonusSource = source;
    }

    public static double cooldownFactor(Player player, ItemManager items) {
        double factor = wearing(player, items, "redstone_infused_boots") ? 0.85d : 1.0d;
        SkillService skills = skills();
        if (skills != null) {
            // Combat and Dungeon Recharge (skill trees), together at most 40% faster
            factor *= skills.rechargeFactor(player);
        }
        return factor;
    }

    /** The cooldown a weapon ability starts after a use (call once per use: No Cooldown rolls its chance here). */
    public static int cooldownTicks(Player player, ItemManager items, int base) {
        if (readyAtOnce(player)) {
            return 1;
        }
        return Math.max(1, (int) Math.round(base * cooldownFactor(player, items)));
    }

    /** {@link #cooldownTicks} in milliseconds. */
    public static long cooldownMs(Player player, ItemManager items, long base) {
        if (readyAtOnce(player)) {
            return 1L;
        }
        return Math.max(1L, Math.round(base * cooldownFactor(player, items)));
    }

    /** No Cooldown (Combat tree): the ability is ready again at once, with a bright chime. */
    private static boolean readyAtOnce(Player player) {
        SkillService skills = skills();
        if (player == null || skills == null || !skills.rollNoCooldown(player)) {
            return false;
        }
        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.7f);
        return true;
    }

    public static ItemStack maybeCompress(Player player, ItemManager items, ItemStack drop) {
        if (player == null || drop == null || drop.getType().isAir()) {
            return null;
        }
        CompressedResource resource = CompressedResource.fromDrop(drop.getType());
        if (resource == null) {
            return null;
        }
        String id = items.getItemId(player.getInventory().getItemInMainHand());
        double chance = compactChance(id, resource);
        double skillChance = 0.0d;
        SkillService skills = skills();
        if (skills != null) {
            skillChance = skills.compactBonus(
                    player,
                    resource.isMiningDrop(),
                    resource.isForagingDrop(),
                    resource.isFarmingDrop(),
                    resource.isFishingDrop()
            );
            chance += skillChance;
        }
        if (compactBonusSource != null) {
            chance += compactBonusSource.extraCompactChance(player, drop.getType());
        }
        if (chance <= 0 || ThreadLocalRandom.current().nextDouble() >= chance) {
            return null;
        }
        // Credit the ledger skill by its share of the roll — a Voided pick at 100% stays quiet.
        if (skills != null && skillChance > 0.0d
                && ThreadLocalRandom.current().nextDouble() < skillChance / chance) {
            skills.noteCompactProc(player);
        }
        double upgrade = 0.0d;
        if (compactBonusSource != null) {
            upgrade = Math.max(
                    upgrade,
                    compactBonusSource.extraCompactedUpgradeChance(player, drop.getType())
            );
        }
        if ("voided_455".equals(id)) {
            upgrade = Math.max(upgrade, 0.28);
        }
        if (upgrade > 0.0d && ThreadLocalRandom.current().nextDouble() < upgrade) {
            return resource.compacted();
        }
        return resource.compressed();
    }

    @Override
    public double getStat(Player player, ItemCapability capability) {
        if (capability != ItemCapability.SPEED || player == null) {
            return 0.0;
        }
        if (!holdingOrWorn(player, "compressed_coal_ring")) {
            return 0.0;
        }
        return WorldLight.isDark(player) ? 10.0 : 0.0;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (de.aetherion.items.combat.ScriptedHits.isActive()) {
            return;
        }
        Player attacker = attacker(event);
        if (attacker != null && event.getEntity() instanceof LivingEntity victim && !(victim instanceof Player)) {
            String weapon = items.getItemId(attacker.getInventory().getItemInMainHand());
            SkillService skills = skills();
            if ("compacted_midas_dagger".equals(weapon)) {
                var coins = AetherionItems.getInstance().getCoins();
                long cost = 10L;
                if (coins == null || !coins.take(attacker, cost)) {
                    event.setDamage(event.getDamage() * 0.65);
                    attacker.sendMessage("§7The dagger wants a receipt. §c" + cost + " coins.");
                }
            }
            double boss = 1.0d;
            if ("compacted_diamond_sword".equals(weapon) && isBoss(victim)) {
                boss *= 1.25d;
            }
            if (skills != null && isBoss(victim)) {
                boss *= skills.bossBonus(attacker);
            }
            if (skills != null) {
                boss *= treeStrike(event, attacker, victim, skills);
            }
            if (boss != 1.0d) {
                event.setDamage(event.getDamage() * boss);
            }
            if ("compacted_emerald_scythe".equals(weapon) && ThreadLocalRandom.current().nextDouble() < 0.05) {
                explodeCoins(attacker, victim);
            }
            // Life Absorb runs at MONITOR on final damage — see onHitLifeAbsorb.
        }
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (holdingOrWorn(victim, "lapis_pendant") && event.getDamage() > 0) {
            double converted = event.getDamage() * 0.10;
            event.setDamage(Math.max(0.0, event.getDamage() - converted));
            victim.setAbsorptionAmount(Math.min(8.0, victim.getAbsorptionAmount() + converted));
        }
        double reflect = holdingOrWorn(victim, "compacted_diamond_chestplate") ? 0.10d : 0.0d;
        SkillService skills = skills();
        if (skills != null) {
            reflect += skills.reflectPercent(victim);
        }
        if (reflect <= 0) {
            return;
        }
        Entity source = event.getDamager();
        if (source instanceof Projectile) {
            return;
        }
        if (!(source instanceof LivingEntity living) || living.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        if (!reflecting.add(victim.getUniqueId())) {
            return;
        }
        try {
            living.damage(event.getDamage() * reflect, victim);
        } finally {
            reflecting.remove(victim.getUniqueId());
        }
    }

    /**
     * Second Chance (Combat tree): a lethal hit from a foe leaves the player at 1 health, once every few minutes.
     * Only hits (a foe, an arrow, a blast), never a fall, the void or a kill command: falls stay vanilla. Runs after
     * the set saves (registered later at the same priority), so a worn set's own save goes first; places that forbid
     * saves (a boss's black hole) mark the player with {@code NO_SET_SAVE}, and this save honours that too.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethalHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player) || de.aetherion.items.combat.ScriptedHits.isActive()) {
            return;
        }
        if (player.getHealth() - event.getFinalDamage() > 0.05d) {
            return;
        }
        Byte blocked = player.getPersistentDataContainer().get(
                de.aetherion.core.AetherKeys.NO_SET_SAVE, org.bukkit.persistence.PersistentDataType.BYTE);
        if (blocked != null && blocked == (byte) 1) {
            return;
        }
        SkillService skills = skills();
        if (skills == null || !skills.useSecondChance(player)) {
            return;
        }
        event.setCancelled(true);
        event.setDamage(0.0d);
        if (health != null) {
            health.setHealthTo(player, 1.0d);
        } else {
            player.setHealth(1.0d);
        }
        player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 0.55f, 1.15f);
        boolean german = de.aetherion.core.exile.Say.german(player);
        double minutes = skills.treeValue(player, de.aetherion.items.skill.tree.TreeNode.COMBAT_SECOND_CHANCE);
        String wait = de.aetherion.items.skill.tree.TreeNode.COMBAT_SECOND_CHANCE.format(minutes, german);
        net.kyori.adventure.text.format.TextColor gold = net.kyori.adventure.text.format.TextColor.color(0xE8C15A);
        net.kyori.adventure.text.Component title = net.kyori.adventure.text.Component.text("Second Chance", gold);
        java.util.List<net.kyori.adventure.text.Component> rows = java.util.List.of(net.kyori.adventure.text.Component.text(
                german ? "Wieder bereit in " + wait : "Ready again in " + wait,
                net.kyori.adventure.text.format.NamedTextColor.GRAY));
        if (!de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.STAR, title, gold, rows,
                70)) {
            de.aetherion.core.api.ActionBarLane.show(player, title, 50);
        }
    }

    /**
     * Double Strike (Combat tree: a melee hit counts twice) and Finisher (Dungeon tree: more damage to a foe under
     * 20% health). Bosses mirror their health on the entity, so the 20% reads the same for them.
     */
    private static double treeStrike(EntityDamageByEntityEvent event, Player attacker, LivingEntity victim,
                                     SkillService skills) {
        double factor = 1.0d;
        boolean melee = event.getDamager() == attacker
                && event.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK;
        if (melee && skills.rollDoubleStrike(attacker)) {
            factor *= 2.0d;
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.9f, 1.35f);
        }
        double finisher = skills.finisherBonus(attacker);
        if (finisher > 0.0d) {
            var max = victim.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
            if (max != null && victim.getHealth() < max.getValue() * 0.2d) {
                factor *= 1.0d + finisher;
            }
        }
        return factor;
    }

    /**
     * After Aetherion damage is applied (HIGHEST). Heal from final dealt damage,
     * not the pre-override vanilla hit (which made Life Absorb feel dead).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitLifeAbsorb(EntityDamageByEntityEvent event) {
        if (de.aetherion.items.combat.ScriptedHits.isActive()) {
            return;
        }
        Player attacker = attacker(event);
        if (attacker == null || !(event.getEntity() instanceof LivingEntity victim) || victim instanceof Player) {
            return;
        }
        SkillService skills = skills();
        if (skills == null || health == null) {
            return;
        }
        // Combat and Dungeon Lifesteal (skill trees), together at most 10% of the dealt damage
        // plus the Leech traits of worn dungeon gear, under the same ceiling
        double absorb = Math.min(de.aetherion.items.skill.tree.SkillTrees.LIFESTEAL_CAP,
                skills.lifestealFraction(attacker) + de.aetherion.items.dungeon.CallingAbilities.leechFraction(attacker));
        if (absorb <= 0) {
            return;
        }
        double dealt = event.getFinalDamage();
        if (dealt <= 0) {
            return;
        }
        // Under boss pressure lifesteal heals only a share (CombatCurve), like natural regeneration.
        double share = de.aetherion.items.item.CombatCurve.sustainFactor(
                attacker.getUniqueId(), org.bukkit.Bukkit.getCurrentTick());
        health.heal(attacker, Math.max(0.5, dealt * absorb * share));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (killer == null) {
            org.bukkit.event.entity.EntityDamageEvent cause = entity.getLastDamageCause();
            if (cause != null) {
                Entity causing = cause.getDamageSource().getCausingEntity();
                if (causing instanceof Player player) {
                    killer = player;
                }
            }
        }
        if (killer == null && entity.getLastDamageCause() instanceof EntityDamageByEntityEvent damage) {
            killer = attacker(damage);
        }
        if (killer == null || entity instanceof Player) {
            return;
        }
        SkillService skills = skills();
        if (skills != null) {
            skills.grantFromKill(killer, entity, isBoss(entity));
        }
        boolean goldSword = "compressed_gold_sword".equals(items.getItemId(killer.getInventory().getItemInMainHand()));
        if (!goldSword) {
            return;
        }
        var coins = AetherionItems.getInstance().getCoins();
        if (coins == null) {
            return;
        }
        long pay = 0L;
        pay += Math.max(2L, Math.round(entity.getMaxHealth() * 0.24));
        if (pay <= 0L) {
            return;
        }
        coins.add(killer, pay);
        killer.sendMessage("§6+" + pay + " coins");
    }

    private void explodeCoins(Player player, LivingEntity center) {
        var coins = AetherionItems.getInstance().getCoins();
        if (coins != null) {
            long pay = 25L;
            coins.add(player, pay);
        }
        de.aetherion.core.api.Vfx.particle(center.getWorld(), Particle.HAPPY_VILLAGER, center.getLocation().add(0, 1, 0), 18, 0.6, 0.4, 0.6, 0.02);
        center.getWorld().playSound(center.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f);
        for (Entity nearby : center.getNearbyEntities(4, 3, 4)) {
            if (nearby instanceof LivingEntity living && !living.getUniqueId().equals(player.getUniqueId())) {
                living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 2, false, true, true));
            }
        }
        player.sendMessage("§aThe coins applaud.");
    }

    private void tickRings() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (holdingOrWorn(player, "compressed_coal_ring") && health != null) {
                health.refreshHealth(player);
            }
        }
    }

    private boolean holdingOrWorn(Player player, String itemId) {
        if (player == null || itemId == null) {
            return false;
        }
        for (EquippedGear.Slot slot : EquippedGear.ALL) {
            if (itemId.equals(EquippedGear.itemId(player, slot, items))) {
                return true;
            }
        }
        return false;
    }

    private static boolean wearing(Player player, ItemManager items, String itemId) {
        if (player == null) {
            return false;
        }
        for (EquippedGear.Slot slot : EquippedGear.ARMOR) {
            if (itemId.equals(EquippedGear.itemId(player, slot, items))) {
                return true;
            }
        }
        return false;
    }

    private static SkillService skills() {
        AetherionItems plugin = AetherionItems.getInstance();
        return plugin == null ? null : plugin.getSkills();
    }

    private static boolean isBoss(Entity entity) {
        return AetherEntities.isBoss(entity) || AetherEntities.isSetMinion(entity);
    }

    private static Player attacker(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    /**
     * Tool compact chance — domain-scoped and kept gentle (~1–4%).
     * Mythic voided pick remains a guaranteed mining compact.
     */
    private static double compactChance(String itemId, CompressedResource resource) {
        if (itemId == null || resource == null) {
            return 0;
        }
        return switch (itemId) {
            case "compressed_stone_pickaxe" -> resource == CompressedResource.COBBLESTONE ? 0.01 : 0;
            case "compacted_cobble_hammer" -> resource == CompressedResource.COBBLESTONE ? 0.035 : 0;
            case "compacted_iron_pickaxe" -> resource.isMiningDrop() ? 0.02 : 0;
            case "compacted_diamond_pickaxe" -> resource.isMiningDrop() ? 0.04 : 0;
            case "voided_455" -> resource.isMiningDrop() ? 1.0 : 0;
            case "compacted_timber_axe" -> resource.isForagingDrop() ? 0.025 : 0;
            default -> 0;
        };
    }
}
