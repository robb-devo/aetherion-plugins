package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ActionBarLane;

import org.bukkit.Bukkit;
import org.bukkit.Material;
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
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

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
    /** The burst running for a player (its token: a burst that was stopped never resumes). */
    private final Map<UUID, Object> bursting = new ConcurrentHashMap<>();
    private Object stats;

    LullDrill(Lullveins lv) {
        this.lv = lv;
        this.motorKey = new NamespacedKey(lv.plugin(), "lull_drill_motor_speed");
        this.resonanceKey = new NamespacedKey(lv.plugin(), "lull_resonance");
    }

    /** Hooks the Head into Items' Mining Power and Fortune. False without (a new enough) AetherionItems. */
    boolean hookStats() {
        try {
            // All Items types live in LullDrillStats, so this class loads (and the drill works) even without Items.
            stats = LullDrillStats.hook(this);
            return true;
        } catch (RuntimeException | LinkageError ex) {
            lv.plugin().getLogger().warning("Lullbohrer stats off: AetherionItems missing or too old (" + ex.getClass().getSimpleName() + ").");
            return false;
        }
    }

    void shutdown() {
        if (stats != null) {
            try {
                LullDrillStats.unhook(stats);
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
        clearMotor(player);
        attribute.addModifier(new AttributeModifier(motorKey, d.speed(), AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHeld(PlayerItemHeldEvent event) {
        clearMotor(event.getPlayer());
        // Another slot: a running Vein Burst stops here.
        bursting.remove(event.getPlayer().getUniqueId());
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
        if (!lv.isLull(event.getBlock().getWorld()) || bursting.containsKey(player.getUniqueId())) {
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
        if (until != null && until > now || bursting.containsKey(player.getUniqueId())) {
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
        // Items refuses ore the gear is too weak for: that ore is left out, and no Resonance goes into a vein
        // that would not break.
        Map<Material, Boolean> gate = new EnumMap<>(Material.class);
        Predicate<Block> breaks = b -> gate.computeIfAbsent(b.getType(), m -> mayMine(player, m));
        if (!breaks.test(target)) {
            int need = needs(target.getType());
            ActionBarLane.show(player, LullText.c(LullText.t(player,
                    "§7Too hard for your Mining Power" + (need > 0 ? " §8· §7needs §b" + need : ""),
                    "§7Zu hart für deine Bergbau-Kraft" + (need > 0 ? " §8· §7braucht §b" + need : ""))), 50);
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, SoundCategory.PLAYERS, 0.7f, 0.5f);
            return;
        }
        List<Block> vein = vein(target, d.burst(), breaks);
        if (vein.isEmpty()) {
            return;
        }
        UUID id = player.getUniqueId();
        Object burst = new Object();
        setResonance(player, have - cost);
        burstCooldown.put(id, now + 1500L);
        bursting.put(id, burst);
        player.playSound(target.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1.4f, 0.7f);
        player.playSound(target.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.6f, 1.8f);
        for (int i = 0; i < vein.size(); i++) {
            Block block = vein.get(i);
            float pitch = 0.7f + 0.08f * i;
            Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
                // The burst stops when the drill leaves the hand (another slot, a swap, a drop) or the player goes.
                if (bursting.get(id) != burst || !player.isConnected() || held(player) == null
                        || LullRun.tier(block.getType()) <= 0 || !lv.isLull(player.getWorld())) {
                    return;
                }
                player.breakBlock(block);
                player.playSound(block.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 0.8f, Math.min(2f, pitch));
            }, 2L + 2L * i);
        }
        Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> bursting.remove(id, burst), 3L + 2L * vein.size());
    }

    /** Items' Mining Power gate for {@code ore}; open when Items is missing or too old. */
    private static boolean mayMine(Player player, Material ore) {
        try {
            return LullDrillStats.canMine(player, ore);
        } catch (RuntimeException | LinkageError ex) {
            return true;
        }
    }

    private static int needs(Material ore) {
        try {
            return LullDrillStats.needs(ore);
        } catch (RuntimeException | LinkageError ex) {
            return 0;
        }
    }

    /**
     * Connected Lullveins ore around {@code start} (start first, nearest next) that {@code breaks} lets through, at
     * most {@code max} blocks. Ore it refuses is neither taken nor walked through.
     */
    static List<Block> vein(Block start, int max, Predicate<Block> breaks) {
        List<Block> out = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty() && out.size() < max) {
            Block b = queue.poll();
            if (LullRun.tier(b.getType()) <= 0 || !breaks.test(b)) {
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
                        if (LullRun.tier(n.getType()) > 0 && breaks.test(n)) {
                            queue.add(n);
                        }
                    }
                }
            }
        }
        return out;
    }
}
