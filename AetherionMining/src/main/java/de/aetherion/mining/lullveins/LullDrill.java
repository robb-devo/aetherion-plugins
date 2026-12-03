package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ActionBarLane;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Lullbohrer at work: its Head gives Mining Power and Fortune (a stat provider for Items), its Motor a break
 * speed bonus on top of the Mining Power speed, its Tank stores Resonance (charged by mining ore in Lullveins) and
 * spends it on a Vein Burst: sneak + right-click an ore and the drill rings through the connected ore around it.
 * Resonance lives on the player, so the held item never changes mid-swing.
 */
final class LullDrill implements Listener {

    private final Lullveins lv;
    private final NamespacedKey motorKey;
    private final NamespacedKey resonanceKey;
    private final Map<UUID, Long> burstCooldown = new ConcurrentHashMap<>();
    private final Set<UUID> bursting = ConcurrentHashMap.newKeySet();
    private Object stats;

    LullDrill(Lullveins lv) {
        this.lv = lv;
        this.motorKey = new NamespacedKey(lv.plugin(), "lull_drill_motor_speed");
        this.resonanceKey = new NamespacedKey(lv.plugin(), "lull_resonance");
    }

    /** Hooks the Head into Items' Mining Power and Fortune. False without (a new enough) AetherionItems. */
    boolean hookStats() {
        try {
            Stats provider = new Stats(this);
            de.aetherion.items.manager.ActiveEquipmentStats.registerProvider(provider);
            stats = provider;
            return true;
        } catch (RuntimeException | LinkageError ex) {
            lv.plugin().getLogger().warning("Lullbohrer stats off: AetherionItems missing or too old (" + ex.getClass().getSimpleName() + ").");
            return false;
        }
    }

    void shutdown() {
        if (stats != null) {
            try {
                de.aetherion.items.manager.ActiveEquipmentStats.unregisterProvider((Stats) stats);
            } catch (RuntimeException | LinkageError ignored) {
                // Items already gone
            }
            stats = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            clearMotor(player);
        }
    }

    /** The drill in the main hand, or null. */
    LullItems.Drill held(Player player) {
        if (player == null) {
            return null;
        }
        return lv.items().read(player.getInventory().getItemInMainHand());
    }

    boolean hasModule(Player player, LullItems.Module module) {
        LullItems.Drill d = held(player);
        return d != null && d.has(module);
    }

    int resonance(Player player) {
        return player.getPersistentDataContainer().getOrDefault(resonanceKey, PersistentDataType.INTEGER, 0);
    }

    private void setResonance(Player player, int value) {
        player.getPersistentDataContainer().set(resonanceKey, PersistentDataType.INTEGER, Math.max(0, value));
    }

    // ── Motor: extra break speed on top of whatever Items set ────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamageEarly(BlockDamageEvent event) {
        // Items measures the vanilla speed at HIGHEST: it must not see the motor, or it would cancel it out.
        clearMotor(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageLate(BlockDamageEvent event) {
        Player player = event.getPlayer();
        LullItems.Drill d = held(player);
        if (d == null || d.speed() <= 0.0) {
            return;
        }
        AttributeInstance attribute = player.getAttribute(Attribute.PLAYER_BLOCK_BREAK_SPEED);
        if (attribute == null) {
            return;
        }
        attribute.addModifier(new AttributeModifier(motorKey, d.speed(), AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHeld(PlayerItemHeldEvent event) {
        clearMotor(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clearMotor(event.getPlayer());
        burstCooldown.remove(event.getPlayer().getUniqueId());
        bursting.remove(event.getPlayer().getUniqueId());
    }

    void clearMotor(Player player) {
        AttributeInstance attribute = player == null ? null : player.getAttribute(Attribute.PLAYER_BLOCK_BREAK_SPEED);
        if (attribute == null) {
            return;
        }
        AttributeModifier existing = attribute.getModifier(motorKey);
        if (existing != null) {
            attribute.removeModifier(existing);
        }
    }

    // ── Tank: Resonance from ore ─────────────────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!lv.isLull(event.getBlock().getWorld()) || bursting.contains(player.getUniqueId())) {
            return;
        }
        int tier = LullRun.tier(event.getBlock().getType());
        if (tier <= 0) {
            return;
        }
        LullItems.Drill d = held(player);
        if (d == null || d.tank() <= 0) {
            return;
        }
        int gain = tier >= 4 ? 3 : 1;
        if (d.has(LullItems.Module.FUNKENFAENGER)) {
            gain *= 2;
        }
        int before = resonance(player);
        int now = Math.min(d.capacity(), before + gain);
        if (now == before) {
            return;
        }
        setResonance(player, now);
        if (before < d.burstCost() && now >= d.burstCost()) {
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 0.8f, 1.6f);
            ActionBarLane.show(player, LullText.c(LullText.t(player,
                    "§dVein Burst ready §8· §7sneak + right-click an ore",
                    "§dAderstoß bereit §8· §7schleichen + Rechtsklick auf Erz")), 60);
        } else if (now % 10 == 0 || now == d.capacity()) {
            ActionBarLane.show(player, LullText.c(LullText.t(player, "§dResonance ", "§dResonanz ") + "§f" + now + "§8/" + d.capacity()), 30);
        }
    }

    // ── Vein Burst ───────────────────────────────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        Block target = event.getClickedBlock();
        if (target == null || !player.isSneaking() || !lv.isLull(target.getWorld())) {
            return;
        }
        LullItems.Drill d = held(player);
        if (d == null || LullRun.tier(target.getType()) <= 0) {
            return;
        }
        event.setCancelled(true);
        if (d.tank() <= 0) {
            ActionBarLane.show(player, LullText.c(LullText.t(player,
                    "§7No tank, no Vein Burst §8· §7Master Gorm fits one", "§7Ohne Tank kein Aderstoß §8· §7Meister Gorm baut dir einen ein")), 50);
            return;
        }
        long now = System.currentTimeMillis();
        Long until = burstCooldown.get(player.getUniqueId());
        if (until != null && until > now || bursting.contains(player.getUniqueId())) {
            return;
        }
        int have = resonance(player);
        int cost = d.burstCost();
        if (have < cost) {
            ActionBarLane.show(player, LullText.c(LullText.t(player, "§dResonance ", "§dResonanz ") + "§f" + have + "§8/" + cost
                    + LullText.t(player, " §7· mine ore here to charge", " §7· bau hier Erz ab zum Laden")), 50);
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, SoundCategory.PLAYERS, 0.7f, 0.5f);
            return;
        }
        List<Block> vein = vein(target, d.burst());
        if (vein.isEmpty()) {
            return;
        }
        setResonance(player, have - cost);
        burstCooldown.put(player.getUniqueId(), now + 1500L);
        bursting.add(player.getUniqueId());
        player.playSound(target.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1.4f, 0.7f);
        player.playSound(target.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.6f, 1.8f);
        for (int i = 0; i < vein.size(); i++) {
            Block block = vein.get(i);
            float pitch = 0.7f + 0.08f * i;
            Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
                if (!player.isOnline() || LullRun.tier(block.getType()) <= 0 || !lv.isLull(player.getWorld())) {
                    return;
                }
                player.breakBlock(block);
                player.playSound(block.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 0.8f, Math.min(2f, pitch));
            }, 2L + 2L * i);
        }
        Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> bursting.remove(player.getUniqueId()), 3L + 2L * vein.size());
    }

    /** Connected Lullveins ore around {@code start} (start first, nearest next), at most {@code max} blocks. */
    static List<Block> vein(Block start, int max) {
        List<Block> out = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty() && out.size() < max) {
            Block b = queue.poll();
            if (LullRun.tier(b.getType()) <= 0) {
                continue;
            }
            out.add(b);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        Block n = b.getRelative(dx, dy, dz);
                        if (Math.abs(n.getX() - start.getX()) > 5 || Math.abs(n.getY() - start.getY()) > 5
                                || Math.abs(n.getZ() - start.getZ()) > 5 || !seen.add(n)) {
                            continue;
                        }
                        if (LullRun.tier(n.getType()) > 0) {
                            queue.add(n);
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Items' stat hook: the Head's power and fortune while the drill is in the main hand. */
    static final class Stats implements de.aetherion.items.manager.StatProvider {
        private final LullDrill drill;

        Stats(LullDrill drill) {
            this.drill = drill;
        }

        @Override
        public double getStat(Player player, de.aetherion.items.model.ItemCapability capability) {
            if (capability != de.aetherion.items.model.ItemCapability.MINING_POWER
                    && capability != de.aetherion.items.model.ItemCapability.FORTUNE) {
                return 0.0;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            LullItems.Drill d = drill.lv.items().read(hand);
            if (d == null) {
                return 0.0;
            }
            return capability == de.aetherion.items.model.ItemCapability.MINING_POWER ? d.power() : d.fortune();
        }
    }
}
