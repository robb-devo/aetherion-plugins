package de.aetherion.quests.ui;

import de.aetherion.core.api.GroundArrows;
import de.aetherion.quests.AetherionQuests;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The network's magenta ground arrows (Core {@link GroundArrows}) on the way to whatever the hint or the tracked quest
 * points at (Robb 2026-12-04: "von miss ledger zu temper, gern die lila pfeile. die können evt auch immer an sein ...
 * das man die auch aus schalten kann"). On by default, {@code /arrows} switches them off and on again.
 *
 * <p>The route is a straight line from where the player stood when it was laid out to the target. It stays put while
 * the player walks along it and is laid out anew when the target moves or the player strays more than
 * {@link #STRAY} blocks from it. Arrows only lie where the ground is even, so a wall on the line just skips them.
 * Routes of another feature (the tutorial isle's guide, the hub's way) win: these arrows wait while those are out.
 */
public final class HintTrail {

    private static final String KEY_PREFIX = "hint:";
    private static final double MIN = 6.0;
    private static final double MAX = 140.0;
    private static final double STRAY = 5.0;

    private static final Map<UUID, Route> ROUTES = new ConcurrentHashMap<>();
    private static final Set<UUID> DRAWN = new HashSet<>();
    private static final Set<UUID> TOUCHED = new HashSet<>();
    private static int pulse;

    private record Route(String world, double x0, double z0, double x1, double z1, double length) {
    }

    private HintTrail() {
    }

    private static NamespacedKey offKey() {
        return new NamespacedKey("aetherionquests", "hint_arrows_off");
    }

    public static boolean off(Player player) {
        return player.getPersistentDataContainer().has(offKey(), PersistentDataType.BYTE);
    }

    /** {@code /arrows}: flips the arrows for this player; true when they are on now. */
    public static boolean toggle(Player player) {
        if (off(player)) {
            player.getPersistentDataContainer().remove(offKey());
            return true;
        }
        player.getPersistentDataContainer().set(offKey(), PersistentDataType.BYTE, (byte) 1);
        clear(player);
        return false;
    }

    /** Start of one compass tick. */
    static void begin() {
        TOUCHED.clear();
        pulse++;
    }

    /** End of one compass tick: arrows nobody asked for this tick go. */
    static void end() {
        for (UUID id : new HashSet<>(DRAWN)) {
            if (!TOUCHED.contains(id)) {
                Player player = org.bukkit.Bukkit.getPlayer(id);
                DRAWN.remove(id);
                ROUTES.remove(id);
                if (player != null) {
                    clearOwn(player);
                }
            }
        }
    }

    /** Arrows toward {@code target} for this tick (nothing when off, too near or far, in the air or riding). */
    static void lead(Player player, Location target, String what) {
        if (player == null || target == null || target.getWorld() == null || !player.isOnline()
                || !target.getWorld().equals(player.getWorld()) || off(player)
                || player.isInsideVehicle() || player.isFlying() || player.isGliding()) {
            return;
        }
        String current;
        try {
            current = GroundArrows.current(player);
        } catch (LinkageError older) {
            return; // an older Core: no arrows
        }
        if (current != null && !current.startsWith(KEY_PREFIX)) {
            return;
        }
        Location at = player.getLocation();
        double dist = Math.hypot(target.getX() - at.getX(), target.getZ() - at.getZ());
        if (dist < MIN || dist > MAX) {
            return;
        }
        UUID id = player.getUniqueId();
        Route route = ROUTES.get(id);
        if (route == null || !route.world().equals(at.getWorld().getName())
                || Math.hypot(route.x1() - target.getX(), route.z1() - target.getZ()) > 1.5
                || offRoute(route, at.getX(), at.getZ()) > STRAY) {
            double len = Math.hypot(target.getX() - at.getX(), target.getZ() - at.getZ());
            route = new Route(at.getWorld().getName(), at.getX(), at.getZ(), target.getX(), target.getZ(), len);
            ROUTES.put(id, route);
        }
        double along = along(route, at.getX(), at.getZ());
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            return;
        }
        String key = KEY_PREFIX + what + "@" + Math.round(route.x0()) + "," + Math.round(route.z0());
        GroundArrows.lead(plugin, player, key, List.of(new double[] {route.x0(), route.z0()},
                new double[] {route.x1(), route.z1()}), along, pulse);
        DRAWN.add(id);
        TOUCHED.add(id);
    }

    public static void clear(Player player) {
        if (player == null) {
            return;
        }
        ROUTES.remove(player.getUniqueId());
        DRAWN.remove(player.getUniqueId());
        clearOwn(player);
    }

    private static void clearOwn(Player player) {
        try {
            String current = GroundArrows.current(player);
            if (current != null && current.startsWith(KEY_PREFIX)) {
                GroundArrows.clear(player);
            }
        } catch (LinkageError ignored) {
            // an older Core drew none
        }
    }

    private static double along(Route r, double x, double z) {
        if (r.length() <= 0.0) {
            return 0.0;
        }
        double ux = (r.x1() - r.x0()) / r.length();
        double uz = (r.z1() - r.z0()) / r.length();
        return Math.max(0.0, (x - r.x0()) * ux + (z - r.z0()) * uz);
    }

    private static double offRoute(Route r, double x, double z) {
        if (r.length() <= 0.0) {
            return Double.MAX_VALUE;
        }
        double ux = (r.x1() - r.x0()) / r.length();
        double uz = (r.z1() - r.z0()) / r.length();
        double t = (x - r.x0()) * ux + (z - r.z0()) * uz;
        if (t < -STRAY) {
            return Double.MAX_VALUE;
        }
        return Math.abs((x - r.x0()) * uz - (z - r.z0()) * ux);
    }
}
