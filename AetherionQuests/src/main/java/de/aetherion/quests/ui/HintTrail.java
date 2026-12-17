package de.aetherion.quests.ui;

import de.aetherion.core.api.GroundArrows;
import de.aetherion.core.api.WayFinder;
import de.aetherion.quests.AetherionQuests;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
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
 * <p>The route is a walked way (Core {@link WayFinder}): round houses and fences, along the road, down the steps
 * (Robb 2026-12-04 after the second full run: "die aktuellen, sind 1 straight linie, auch durch sachen durch. wirkt
 * nich so nice"). It stays put while the player walks along it and is found anew when the target moves, the player
 * strays more than {@link #STRAY} blocks from it, or they come to the end of a way that did not reach the target yet.
 * Only where no way is found (in the air, on water) the old straight line is used. A rider on a mount gets arrows
 * too. Routes of another feature (the tutorial isle's guide, the hub's way) win: these arrows wait while those are out.
 */
public final class HintTrail {

    private static final String KEY_PREFIX = "hint:";
    private static final double MIN = 6.0;
    private static final double MAX = 220.0;
    private static final double STRAY = 5.0;

    private static final Map<UUID, Route> ROUTES = new ConcurrentHashMap<>();
    private static final Set<UUID> DRAWN = new HashSet<>();
    private static final Set<UUID> TOUCHED = new HashSet<>();
    /** What was asked for in this compass tick, per player; the last asker wins and is drawn once at the tick's end. */
    private static final Map<UUID, Ask> ASKED = new java.util.HashMap<>();

    private record Ask(Player player, Location target, String what) {
    }
    private static int pulse;

    /** One laid route: the way, what it leads to, and when it was found (server tick). */
    private record Route(String world, List<double[]> points, double x1, double z1, boolean complete, double length,
                         int serial, int foundAt, WayFinder.Way way) {
    }

    /** A new way is looked for at most this often per player (ticks), so a hard spot never searches every tick. */
    private static final int SEARCH_EVERY = 30;
    private static int serials;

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
        ASKED.clear();
        pulse++;
    }

    /** A guide's own way ("this way down"): wins over the hint's arrows until the player is there or it runs out. */
    private record Pin(Location target, String what, int until) {
    }

    private static final Map<UUID, Pin> PINS = new HashMap<>();

    /** Arrows to {@code target} for up to {@code seconds}, whatever the hint card points at. */
    public static boolean pin(Player player, Location target, String what, int seconds) {
        if (player == null || target == null || target.getWorld() == null || off(player)) {
            return false;
        }
        ROUTES.remove(player.getUniqueId());
        PINS.put(player.getUniqueId(), new Pin(target.clone(), what == null ? "guide" : what,
                org.bukkit.Bukkit.getCurrentTick() + Math.max(5, seconds) * 20));
        return true;
    }

    /** Ends a guide's own way early when it is still the one laid for {@code what}; the next tick takes its arrows. */
    public static void unpin(Player player, String what) {
        if (player == null) {
            return;
        }
        Pin pin = PINS.get(player.getUniqueId());
        if (pin != null && (what == null || what.equals(pin.what()))) {
            PINS.remove(player.getUniqueId());
            ROUTES.remove(player.getUniqueId());
        }
    }

    private static void pins() {
        if (PINS.isEmpty()) {
            return;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        for (java.util.Iterator<Map.Entry<UUID, Pin>> it = PINS.entrySet().iterator(); it.hasNext();) {
            Map.Entry<UUID, Pin> entry = it.next();
            Player player = org.bukkit.Bukkit.getPlayer(entry.getKey());
            Pin pin = entry.getValue();
            if (player == null || now > pin.until() || !pin.target().getWorld().equals(player.getWorld())
                    || player.getLocation().distanceSquared(pin.target()) < 16.0) {
                it.remove();
                continue;
            }
            ASKED.put(entry.getKey(), new Ask(player, pin.target(), "pin:" + pin.what()));
        }
    }

    /** End of one compass tick: arrows nobody asked for this tick go. */
    static void end() {
        pins();
        for (Ask ask : ASKED.values()) {
            draw(ask.player(), ask.target(), ask.what());
        }
        ASKED.clear();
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

    /** Arrows toward {@code target} for this tick (nothing when off, too near or far, in the air or in a cart). */
    static void lead(Player player, Location target, String what) {
        if (player != null && target != null) {
            ASKED.put(player.getUniqueId(), new Ask(player, target.clone(), what));
        }
    }

    private static void draw(Player player, Location target, String what) {
        if (player == null || target == null || target.getWorld() == null || !player.isOnline()
                || !target.getWorld().equals(player.getWorld()) || off(player)
                || player.isFlying() || player.isGliding()) {
            return;
        }
        // on a mount the arrows stay (Robb 2026-12-04: "auf dem pferd dürfen auch gern pfeile zu sehen sein");
        // in a cart, a lift cage or a boat they have nothing to say
        org.bukkit.entity.Entity vehicle = player.getVehicle();
        if (vehicle != null && !(vehicle instanceof org.bukkit.entity.AbstractHorse)) {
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
        Location at = vehicle != null ? vehicle.getLocation() : player.getLocation();
        double dist = Math.hypot(target.getX() - at.getX(), target.getZ() - at.getZ());
        if (dist < MIN || dist > MAX) {
            return;
        }
        UUID id = player.getUniqueId();
        int now = org.bukkit.Bukkit.getCurrentTick();
        Route route = ROUTES.get(id);
        boolean stale = route == null || !route.world().equals(at.getWorld().getName());
        if (!stale && now - route.foundAt() >= SEARCH_EVERY
                && Math.hypot(route.x1() - target.getX(), route.z1() - target.getZ()) > 1.5) {
            stale = true;
        }
        if (!stale && now - route.foundAt() >= SEARCH_EVERY) {
            double off = route.way() != null ? route.way().off(at.getX(), at.getZ()) : offLine(route, at.getX(), at.getZ());
            double along = route.way() != null ? route.way().along(at.getX(), at.getZ()) : alongLine(route, at.getX(), at.getZ());
            stale = off > STRAY || (!route.complete() && along > route.length() - 12.0);
        }
        if (stale) {
            route = lay(at, target, now);
            ROUTES.put(id, route);
        }
        double along = route.way() != null ? route.way().along(at.getX(), at.getZ()) : alongLine(route, at.getX(), at.getZ());
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            return;
        }
        String key = KEY_PREFIX + what + "#" + route.serial();
        GroundArrows.lead(plugin, player, key, route.points(), along, pulse);
        DRAWN.add(id);
        TOUCHED.add(id);
    }

    private static Route lay(Location at, Location target, int now) {
        WayFinder.Way way = null;
        try {
            way = WayFinder.find(at, target);
        } catch (LinkageError older) {
            // an older Core: the straight line below
        } catch (RuntimeException ex) {
            // a block read failed: the straight line below
        }
        if (way != null) {
            return new Route(at.getWorld().getName(), way.points(), target.getX(), target.getZ(), way.complete(),
                    way.length(), ++serials, now, way);
        }
        double len = Math.hypot(target.getX() - at.getX(), target.getZ() - at.getZ());
        return new Route(at.getWorld().getName(), List.of(new double[] {at.getX(), at.getZ()},
                new double[] {target.getX(), target.getZ()}), target.getX(), target.getZ(), true, len, ++serials, now, null);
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

    private static double alongLine(Route r, double x, double z) {
        if (r.length() <= 0.0) {
            return 0.0;
        }
        double[] a = r.points().get(0);
        double ux = (r.x1() - a[0]) / r.length();
        double uz = (r.z1() - a[1]) / r.length();
        return Math.max(0.0, (x - a[0]) * ux + (z - a[1]) * uz);
    }

    private static double offLine(Route r, double x, double z) {
        if (r.length() <= 0.0) {
            return Double.MAX_VALUE;
        }
        double[] a = r.points().get(0);
        double ux = (r.x1() - a[0]) / r.length();
        double uz = (r.z1() - a[1]) / r.length();
        double t = (x - a[0]) * ux + (z - a[1]) * uz;
        if (t < -STRAY) {
            return Double.MAX_VALUE;
        }
        return Math.abs((x - a[0]) * uz - (z - a[1]) * ux);
    }
}
