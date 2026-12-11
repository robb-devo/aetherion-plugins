package de.aetherion.items.skill.tree;

import de.aetherion.core.api.FlightLease;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.skill.SkillService;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Foraging's Air lane (plan v3, Robb: "Man hat einen Doppelsprung"): Double Jump from Foraging 10, Triple Jump from
 * 100, Higher Jump and Speed between. Everywhere except where it would skip what is built to be walked or fought:
 * Morningbell, dungeons, the Exile, boss fights and their arenas, jump pads and every other ride.
 *
 * <p>How a mid-air jump reaches the server: a 1.21.1 client tells nothing about the jump key, except as a flight
 * toggle when flight is allowed (a second press within a moment). So a player with Double Jump has flight allowed
 * while on the ground and in the air; the toggle is cancelled and becomes the jump. That flight is only a key
 * ({@link FlightLease}: never stored or carried to another server as flight).
 *
 * <p>Fall damage stays vanilla (Robb 2026-12-06): allowed flight would void it, so flight is taken away as soon as
 * the ground is near on the way down and after the last jump of a flight, and vanilla counts the fall as always; a
 * jump only adds height, it never resets the fall.
 */
public final class AirLane implements Listener {

    /** Upward speed of a mid-air jump (a ground jump is 0.42): about one and a half blocks. */
    private static final double JUMP_SPEED = 0.52d;
    /** A little carry in the look direction, so a jump also moves. */
    private static final double CARRY = 0.18d;
    /** A boss within this many blocks closes the lane. */
    private static final double BOSS_RADIUS = 40.0d;
    /** How long a place check is reused, ms. */
    private static final long CACHE_MS = 1000L;

    private static final Map<UUID, Long> CHECKED_AT = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> CHECKED = new ConcurrentHashMap<>();

    private final SkillService skills;
    private final Map<UUID, Air> air = new ConcurrentHashMap<>();

    /** One player's jumps this flight and their cooldowns. */
    private static final class Air {
        int jumpsUsed;
        long doubleReadyAt;
        long tripleReadyAt;
    }

    public AirLane(JavaPlugin plugin, SkillService skills) {
        this.skills = skills;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 10L, 5L);
    }

    // ------------------------------------------------------------------------------------------------ places

    /** The Air lane counts here (its Speed and its jumps). */
    public static boolean open(Player player) {
        if (player == null) {
            return false;
        }
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long at = CHECKED_AT.get(id);
        if (at != null && now - at < CACHE_MS) {
            Boolean cached = CHECKED.get(id);
            if (cached != null) {
                return cached;
            }
        }
        boolean open = !blocked(player);
        CHECKED.put(id, open);
        CHECKED_AT.put(id, now);
        return open;
    }

    /** Places that close the lane: Morningbell, dungeons, the Exile, boss arenas and fights, rides. */
    static boolean blocked(Player player) {
        String world = TreeHooks.world(player);
        if (blockedWorld(world)) {
            return true;
        }
        if (player.isInsideVehicle() || player.isGliding()) {
            return true;
        }
        for (Entity near : player.getNearbyEntities(BOSS_RADIUS, BOSS_RADIUS, BOSS_RADIUS)) {
            if (near instanceof org.bukkit.entity.LivingEntity living && !living.isDead()
                    && de.aetherion.core.AetherEntities.isBoss(living)) {
                return true;
            }
        }
        return false;
    }

    /** Worlds where the lane is closed. Pure, for the tests. */
    public static boolean blockedWorld(String world) {
        String w = world == null ? "" : world.toLowerCase(java.util.Locale.ROOT);
        return w.equals("morningbell") || w.equals("tutorial")
                || w.startsWith("aedun_") || w.startsWith("ae_dun") || w.startsWith("dungeon") || w.contains("_dungeon")
                || w.equals("aetherion_exile")
                || w.equals("helios_requiem") || w.equals("world_eater") || w.equals("ashen_void");
    }

    // ------------------------------------------------------------------------------------------------ jumps

    private boolean eligible(Player player) {
        GameMode mode = player.getGameMode();
        if (mode != GameMode.SURVIVAL && mode != GameMode.ADVENTURE) {
            return false;
        }
        if (skills.treeRank(player, TreeNode.FORAGING_DOUBLE_JUMP) <= 0) {
            return false;
        }
        if (player.isFlying() && !FlightLease.leased(player)) {
            return false;
        }
        if (player.isSwimming() || player.isInWater() || player.isClimbing() || player.isSleeping()) {
            return false;
        }
        return open(player);
    }

    /** Hands out or takes back the jump key (allowed flight) as the player's state changes. */
    private void tick() {
        for (Player player : org.bukkit.Bukkit.getOnlinePlayers()) {
            boolean leased = FlightLease.leased(player);
            if (!leased && player.getAllowFlight()) {
                // flight that belongs to someone else (staff, a pet, a creative player): never touch it
                continue;
            }
            boolean eligible = eligible(player);
            if (eligible && player.isOnGround()) {
                Air state = air.computeIfAbsent(player.getUniqueId(), key -> new Air());
                state.jumpsUsed = 0;
                if (!leased) {
                    grant(player);
                }
            } else if (!eligible && leased) {
                revoke(player);
            }
        }
    }

    private static void grant(Player player) {
        FlightLease.lease(player);
        player.setAllowFlight(true);
    }

    private static void revoke(Player player) {
        if (!FlightLease.leased(player)) {
            return;
        }
        FlightLease.release(player);
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggle(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!event.isFlying() || !FlightLease.leased(player)) {
            return;
        }
        event.setCancelled(true);
        if (player.isOnGround() || !eligible(player)) {
            return;
        }
        Air state = air.computeIfAbsent(player.getUniqueId(), key -> new Air());
        long now = System.currentTimeMillis();
        int triple = skills.treeRank(player, TreeNode.FORAGING_TRIPLE_JUMP);
        boolean jumped = false;
        if (state.jumpsUsed == 0 && now >= state.doubleReadyAt) {
            state.jumpsUsed = 1;
            state.doubleReadyAt = now + seconds(skills.treeValue(player, TreeNode.FORAGING_DOUBLE_JUMP));
            jumped = true;
        } else if (state.jumpsUsed >= 1 && state.jumpsUsed < 2 && triple > 0 && now >= state.tripleReadyAt) {
            state.jumpsUsed = 2;
            state.tripleReadyAt = now + seconds(skills.treeValue(player, TreeNode.FORAGING_TRIPLE_JUMP));
            jumped = true;
        }
        if (jumped) {
            jump(player);
        }
        // no jump left in this flight: take the key back so the fall below is counted as always
        boolean more = state.jumpsUsed == 0 || (state.jumpsUsed == 1 && triple > 0);
        if (!more) {
            revoke(player);
        }
    }

    private void jump(Player player) {
        double higher = 1.0d + skills.treeFraction(player, TreeNode.FORAGING_HIGHER_JUMP);
        Vector velocity = player.getVelocity();
        Vector look = player.getLocation().getDirection().setY(0);
        if (look.lengthSquared() > 1.0e-6) {
            look.normalize().multiply(CARRY);
        }
        velocity.setX(velocity.getX() * 0.6d + look.getX());
        velocity.setZ(velocity.getZ() * 0.6d + look.getZ());
        velocity.setY(JUMP_SPEED * higher);
        player.setVelocity(velocity);
        player.playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, SoundCategory.PLAYERS, 0.45f, 1.25f);
    }

    private static long seconds(double value) {
        return Math.round(Math.max(0.0d, value) * 1000.0d);
    }

    /**
     * On the way down, flight is taken away once the ground is within reach of the next moves, so vanilla counts the
     * landing (flight voids fall damage). Back on the ground, the tick hands the key back.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!FlightLease.leased(player)) {
            return;
        }
        Location to = event.getTo();
        double drop = event.getFrom().getY() - to.getY();
        if (drop <= 0.0d) {
            return;
        }
        // look as far down as the next two moves at this speed can carry the player
        double reach = Math.max(1.6d, drop * 2.5d + 0.6d);
        if (groundWithin(to, reach)) {
            revoke(player);
        }
    }

    private static boolean groundWithin(Location at, double reach) {
        int steps = (int) Math.ceil(reach);
        Block start = at.getBlock();
        for (int i = 0; i <= steps; i++) {
            Block block = start.getRelative(0, -i, 0);
            if (block.getY() < block.getWorld().getMinHeight()) {
                return false;
            }
            if (!block.isPassable() || block.isLiquid()) {
                return at.getY() - (block.getY() + 1.0d) <= reach;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        revoke(event.getPlayer());
        air.remove(event.getPlayer().getUniqueId());
        CHECKED.remove(event.getPlayer().getUniqueId());
        CHECKED_AT.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorld(PlayerChangedWorldEvent event) {
        CHECKED_AT.remove(event.getPlayer().getUniqueId());
        revoke(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        CHECKED_AT.remove(event.getPlayer().getUniqueId());
        revoke(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        // the new mode decides flight on its own (creative flies, survival does not): the key is gone either way
        FlightLease.release(event.getPlayer());
    }

    /** Takes every key back (plugin stop). */
    public void shutdown() {
        for (Player player : org.bukkit.Bukkit.getOnlinePlayers()) {
            revoke(player);
        }
    }

    /** For the stress bots and dev pages: is the lane live for this player now. */
    public static boolean live(Player player) {
        AetherionItems items = AetherionItems.getInstance();
        return items != null && items.getSkills() != null
                && items.getSkills().treeRank(player, TreeNode.FORAGING_DOUBLE_JUMP) > 0 && open(player);
    }
}
