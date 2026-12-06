package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A player alone with their own sounds (Robb 2026-12-06: "in der arena zone allein ... andere spieler weder sieht noch
 * hört"). Hiding a player ({@link Player#hidePlayer}) takes away their body and the sounds the server sends on their
 * behalf, but not the sounds that are played at a spot: a sword's sweep, a plugin's clang, a pet's chirp. While a
 * veil is up, every such sound that starts nearer to one of the veiled-off players than to the viewer and their own
 * spot (their boss) is not sent to the viewer.
 *
 * <p>The packets are read by {@link SoundVeilNet} (ProtocolLib); without ProtocolLib a veil changes nothing.
 */
public final class SoundVeil {

    /** Who a viewer does not hear, and where the viewer's own sounds come from. Positions are refreshed on the main thread. */
    static final class Veil {
        final Set<UUID> others;
        final UUID world;
        volatile double[] own = new double[0];
        volatile double[] near = new double[0];
        volatile Set<Integer> ids = Set.of();
        volatile double spotX;
        volatile double spotY;
        volatile double spotZ;

        Veil(Set<UUID> others, UUID world) {
            this.others = others;
            this.world = world;
        }
    }

    static final Map<UUID, Veil> VEILS = new ConcurrentHashMap<>();
    private static boolean ticking;

    private SoundVeil() {
    }

    /**
     * Puts up (or refreshes) a veil: {@code viewer} hears nothing that starts nearer to one of {@code others} than to
     * themselves or {@code ownSpot} (may be null). Call it again whenever the list or the spot changes.
     */
    public static void veil(Player viewer, Collection<UUID> others, Location ownSpot) {
        if (viewer == null || others == null) {
            return;
        }
        Veil veil = new Veil(new HashSet<>(others), viewer.getWorld().getUID());
        if (ownSpot != null) {
            veil.spotX = ownSpot.getX();
            veil.spotY = ownSpot.getY();
            veil.spotZ = ownSpot.getZ();
        } else {
            Location at = viewer.getLocation();
            veil.spotX = at.getX();
            veil.spotY = at.getY();
            veil.spotZ = at.getZ();
        }
        refresh(viewer, veil);
        VEILS.put(viewer.getUniqueId(), veil);
    }

    /** Takes a viewer's veil down: they hear everybody again. */
    public static void lift(Player viewer) {
        if (viewer != null) {
            VEILS.remove(viewer.getUniqueId());
        }
    }

    public static void lift(UUID viewer) {
        if (viewer != null) {
            VEILS.remove(viewer);
        }
    }

    /** Core's start: positions follow the players every two ticks. */
    static void start(JavaPlugin plugin) {
        if (ticking) {
            return;
        }
        ticking = true;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Map.Entry<UUID, Veil> entry : VEILS.entrySet()) {
                Player viewer = Bukkit.getPlayer(entry.getKey());
                if (viewer == null || !viewer.isOnline()) {
                    VEILS.remove(entry.getKey());
                    continue;
                }
                refresh(viewer, entry.getValue());
            }
        }, 2L, 2L);
    }

    private static void refresh(Player viewer, Veil veil) {
        Location at = viewer.getLocation();
        veil.own = new double[] {at.getX(), at.getY(), at.getZ()};
        double[] near = new double[veil.others.size() * 3];
        Set<Integer> ids = new HashSet<>();
        int n = 0;
        for (UUID id : veil.others) {
            Player other = Bukkit.getPlayer(id);
            if (other == null || !other.isOnline() || !other.getWorld().getUID().equals(veil.world)) {
                continue;
            }
            Location o = other.getLocation();
            near[n++] = o.getX();
            near[n++] = o.getY();
            near[n++] = o.getZ();
            ids.add(other.getEntityId());
        }
        veil.near = java.util.Arrays.copyOf(near, n);
        veil.ids = ids;
    }

    /** Packet thread: should a sound at x, y, z reach {@code viewer}? */
    static boolean hears(UUID viewer, double x, double y, double z) {
        Veil veil = VEILS.get(viewer);
        if (veil == null) {
            return true;
        }
        double[] near = veil.near;
        if (near.length == 0) {
            return true;
        }
        double[] own = veil.own;
        double mine = own.length < 3 ? Double.MAX_VALUE : d2(own[0], own[1], own[2], x, y, z);
        mine = Math.min(mine, d2(veil.spotX, veil.spotY, veil.spotZ, x, y, z));
        if (mine <= 2.25) {
            return true;
        }
        for (int i = 0; i + 2 < near.length; i += 3) {
            if (d2(near[i], near[i + 1], near[i + 2], x, y, z) < mine) {
                return false;
            }
        }
        return true;
    }

    /** Packet thread: should a sound made by entity {@code id} reach {@code viewer}? */
    static boolean hearsEntity(UUID viewer, int id) {
        Veil veil = VEILS.get(viewer);
        return veil == null || !veil.ids.contains(id);
    }

    private static double d2(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = ax - bx;
        double dy = ay - by;
        double dz = az - bz;
        return dx * dx + dy * dy + dz * dz;
    }
}
