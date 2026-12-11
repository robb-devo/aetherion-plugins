package de.aetherion.items.listener;

import de.aetherion.core.AetherEntities;
import de.aetherion.core.api.Vfx;
import de.aetherion.items.hud.WeaponVfx;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.manager.ItemManager;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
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
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nihil's loot.
 *
 * <p><b>Worldbite, Devour.</b> Right-click: an F3+G chunk border (yellow posts, cyan rails) snaps
 * down five blocks ahead, everything inside is pulled to its center, then bitten and drained:
 * the World Eater's signature move in your hand. Players, pets and bosses are never touched.
 *
 * <p><b>Worldhide, full set: Last Seed.</b> Standing on living ground (grass, moss, podzol) with
 * all four pieces, the world grows back around you: Regeneration I and Absorption I, with a
 * little bloom of green at your feet.
 */
public class WorldEaterGearListener implements Listener {

    private static final long COOLDOWN_MS = 8000L;
    private static final double HALF = 4.0;
    private static final double BITE = 60.0;
    private static final Color CYAN = Color.fromRGB(70, 200, 255);
    private static final Color YELLOW = Color.fromRGB(255, 235, 60);
    private static final Color VOID = Color.fromRGB(150, 60, 255);
    private static final Color SEED = Color.fromRGB(126, 224, 122);
    private static final String[] SET = {"worldhide_helmet", "worldhide_chestplate", "worldhide_leggings", "worldhide_boots"};

    private final JavaPlugin plugin;
    private final ItemManager itemManager;
    private final Map<UUID, Long> lastDevour = new ConcurrentHashMap<>();

    public WorldEaterGearListener(JavaPlugin plugin, ItemManager itemManager) {
        this.plugin = plugin;
        this.itemManager = itemManager;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::lastSeed, 40L, 40L);
    }

    /* ================================================================== Worldbite */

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
        if (!"worldbite".equalsIgnoreCase(itemManager.getItemId(player.getInventory().getItemInMainHand()))) {
            return;
        }
        event.setCancelled(true);
        long now = System.currentTimeMillis();
        Long readyAt = lastDevour.get(player.getUniqueId());
        if (readyAt != null && now < readyAt) {
            de.aetherion.items.combat.AbilityCooldownHud.denied(player, "worldbite");
            return;
        }
        long cooldown = ProgressionEffects.cooldownMs(player, itemManager, COOLDOWN_MS);
        lastDevour.put(player.getUniqueId(), now + cooldown);
        de.aetherion.items.combat.AbilityCooldownHud.armMs(player, "worldbite", "Devour", cooldown, player.getInventory().getItemInMainHand());
        devour(player);
    }

    private void devour(Player player) {
        Vector ahead = player.getLocation().getDirection().setY(0);
        if (ahead.lengthSquared() < 1e-4) {
            ahead = new Vector(0, 0, 1);
        }
        Location center = player.getLocation().add(ahead.normalize().multiply(5.0));
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        world.playSound(center, Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1f, 0.6f);
        world.playSound(center, Sound.ENTITY_WARDEN_SNIFF, SoundCategory.PLAYERS, 0.8f, 0.7f);
        List<LivingEntity> caught = new ArrayList<>();
        for (Entity e : world.getNearbyEntities(center, HALF, 3.0, HALF)) {
            if (e instanceof LivingEntity living && !e.equals(player) && canDevour(living)) {
                caught.add(living);
            }
        }
        // The border snaps down, everything inside slides to the middle, then the bite.
        for (int k = 0; k <= 10; k++) {
            final int t = k;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                border(player, center, t);
                for (LivingEntity living : caught) {
                    if (!living.isValid()) {
                        continue;
                    }
                    Vector to = center.toVector().subtract(living.getLocation().toVector()).setY(0);
                    if (to.lengthSquared() > 0.25) {
                        living.setVelocity(living.getVelocity().multiply(0.5).add(to.multiply(0.12)));
                    }
                    if (t % 3 == 0) {
                        // the world under it is being eaten: motes of it stream off toward the middle
                        Vector drift = center.toVector().subtract(living.getLocation().toVector()).setY(0.15);
                        if (drift.lengthSquared() > 1.0E-4) {
                            drift.normalize().multiply(0.9);
                        }
                        WeaponVfx.drift(living.getLocation().add(0, 0.6, 0), WeaponVfx.Piece.MOTE, VOID, 2, 0.3, drift, 0.12, 10);
                    }
                }
                if (t == 10) {
                    bite(player, world, center, caught);
                }
            }, k);
        }
    }

    /**
     * The chunk border snapping shut: four held lines of cyan at the height the border has come down to, yellow
     * corner posts under it, and the floor's square marked as it lands. One key per edge and caster, so the lines
     * are moved, not drawn again.
     */
    private void border(Player player, Location c, int t) {
        double y = c.getY() + 0.1 + Math.max(0, 1.6 - t * 0.16);
        double[][] corners = {{-HALF, -HALF}, {HALF, -HALF}, {HALF, HALF}, {-HALF, HALF}};
        String key = "worldbite:" + player.getUniqueId() + ":";
        for (int i = 0; i < 4; i++) {
            double[] a = corners[i];
            double[] b = corners[(i + 1) % 4];
            Location from = c.clone().add(a[0], 0, a[1]);
            from.setY(y);
            Location to = c.clone().add(b[0], 0, b[1]);
            to.setY(y);
            Vfx.line(key + i, from, to, CYAN, 0.1);
            Location foot = c.clone().add(a[0], 0, a[1]);
            foot.setY(c.getY() + 0.05);
            Location top = foot.clone();
            top.setY(y + 1.8);
            Vfx.line(key + "post" + i, foot, top, YELLOW, 0.12);
        }
        if (t == 0) {
            WeaponVfx.shock(c.clone().add(0, 0.08, 0), new Vector(0, 1, 0), CYAN, HALF * 1.4, HALF * 1.15, 10);
        }
    }

    private void bite(Player player, World world, Location center, List<LivingEntity> caught) {
        world.playSound(center, Sound.ENTITY_EVOKER_FANGS_ATTACK, SoundCategory.PLAYERS, 1.2f, 0.5f);
        world.playSound(center, Sound.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 1.2f, 0.5f);
        world.playSound(center, Sound.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 0.5f, 0.6f);
        // the bite: the square falls into its middle, the world goes in after it, and the ground is left bitten
        Location floor = center.clone().add(0, 0.06, 0);
        Vector up = new Vector(0, 1, 0);
        WeaponVfx.seal(floor, up, WeaponVfx.Seal.SWIRL, VOID, HALF, 0.3, 10);
        WeaponVfx.converge(center.clone().add(0, 0.8, 0), WeaponVfx.Piece.MOTE, VOID, 10, HALF, 0.18, 8);
        Vfx.burst(center.clone().add(0, 0.8, 0), VOID, 2.6, 10);
        WeaponVfx.crack(floor, VOID, HALF * 0.6, 50);
        org.bukkit.block.Block under = center.clone().subtract(0, 0.5, 0).getBlock();
        if (under.getType().isSolid()) {
            Vfx.chips(center.clone().add(0, 0.2, 0), under.getBlockData(), 10, 0.5);
        }
        for (LivingEntity living : caught) {
            if (living.isValid()) {
                WeaponVfx.gash(living.getLocation().add(0, living.getHeight() * 0.55, 0), CYAN, 1.6, 90f, 8);
            }
        }
        double drained = 0;
        DamageSource source = DamageSource.builder(DamageType.MAGIC).withCausingEntity(player).withDirectEntity(player).build();
        for (LivingEntity living : caught) {
            if (!living.isValid() || living.getLocation().distanceSquared(center) > (HALF + 1) * (HALF + 1)) {
                continue;
            }
            living.damage(BITE, source);
            drained += BITE;
        }
        HealthListener health = AetherionItems.getInstance().getHealthListener();
        if (health != null && drained > 0) {
            health.heal(player, Math.min(drained * 0.15, 40.0));
        }
    }

    private boolean canDevour(LivingEntity target) {
        if (target instanceof Player || target instanceof ArmorStand) {
            return false;
        }
        if (target.isInvulnerable() || target.hasMetadata("NPC")) {
            return false;
        }
        if (target instanceof Tameable tameable && tameable.isTamed()) {
            return false;
        }
        return !(AetherEntities.isPet(target)
                || AetherEntities.isBoss(target)
                || AetherEntities.isBossMinion(target)
                || AetherEntities.isSetMinion(target));
    }

    /* ================================================================== Worldhide: Last Seed */

    private void lastSeed() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!wearsSet(player)) {
                continue;
            }
            Material ground = player.getLocation().clone().subtract(0, 0.2, 0).getBlock().getType();
            if (ground != Material.GRASS_BLOCK && ground != Material.MOSS_BLOCK && ground != Material.PODZOL) {
                continue;
            }
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0, true, false, true));
            player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 60, 0, true, false, true));
            WeaponVfx.drift(player.getLocation().add(0, 0.2, 0), WeaponVfx.Piece.SPORE, SEED, 2, 0.4, new Vector(0, 0.5, 0), 0.12, 18);
        }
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
}
