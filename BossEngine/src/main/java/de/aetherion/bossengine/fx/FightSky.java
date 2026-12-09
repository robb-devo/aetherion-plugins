package de.aetherion.bossengine.fx;

import de.aetherion.core.api.SkyClock;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The sky over one fight. For everyone at the fight the hour of the day glides to the boss's own (the sun races
 * down as the Bridge Troll lands, the night falls over the Hollow Lurker's pool) and glides home when it is over.
 * Only the people at the fight see it; whoever walks off, changes world or leaves has the world's own sky back at
 * once, and a player whose sky something else already holds is left alone.
 */
public final class FightSky {

    private static final double IN = 40.0;
    private static final double OUT = 56.0;
    /** Everyone any fight's sky holds right now, so a server stop can let them all go. */
    private static final Set<UUID> HELD = ConcurrentHashMap.newKeySet();

    private final Set<UUID> under = new HashSet<>();
    private double shown = -1.0;
    private double target = -1.0;
    private double rate = 60.0;
    /** Ticks the glide that was just asked for should take; the pace is worked out on its first tick. */
    private int over;
    private boolean homing;
    private boolean moved;
    private int clock;

    /** The sky glides to {@code hour} (0..24000) the short way round and takes about {@code ticks} for it. */
    public void to(long hour, int ticks) {
        this.target = norm(hour);
        this.over = Math.max(1, ticks);
        this.homing = false;
    }

    /** The sky glides back to the world's own hour in about {@code ticks}; once there everyone is let go. */
    public void home(int ticks) {
        if (target < 0.0 && !homing) {
            return;
        }
        this.over = Math.max(1, ticks);
        this.homing = true;
    }

    /** True while this fight has a sky of its own (gliding, holding or on its way home). */
    public boolean on() {
        return target >= 0.0 || homing;
    }

    /** Once a tick, with the middle of the fight. */
    public void tick(Location centre) {
        World world = centre == null ? null : centre.getWorld();
        if (world == null || (target < 0.0 && !homing)) {
            return;
        }
        if (shown < 0.0) {
            shown = world.getTime();
        }
        double goal = homing ? world.getTime() : target;
        double diff = goal - shown;
        if (diff > 12_000.0) {
            diff -= 24_000.0;
        } else if (diff < -12_000.0) {
            diff += 24_000.0;
        }
        if (over > 0) {
            rate = Math.max(6.0, Math.abs(diff) / over);
            over = 0;
        }
        if (Math.abs(diff) <= rate) {
            moved = moved || shown != goal;
            shown = goal;
            if (homing) {
                clear();
                return;
            }
        } else {
            shown = norm(shown + Math.signum(diff) * rate);
            moved = true;
        }
        clock++;
        // while it glides everyone gets every other step; while it holds only who is new
        boolean send = moved && clock % 2 == 0;
        if (send) {
            moved = false;
        }
        if (!send && clock % 10 != 0) {
            return;
        }
        long hour = (long) shown;
        for (Player p : world.getPlayers()) {
            UUID id = p.getUniqueId();
            double d2 = p.getLocation().distanceSquared(centre);
            if (under.contains(id)) {
                if (d2 > OUT * OUT) {
                    under.remove(id);
                    HELD.remove(id);
                    SkyClock.reset(p);
                } else if (send) {
                    SkyClock.show(p, hour);
                }
            } else if (d2 <= IN * IN && !HELD.contains(id) && p.isPlayerTimeRelative() && p.getPlayerTimeOffset() == 0L) {
                under.add(id);
                HELD.add(id);
                SkyClock.show(p, hour);
            }
        }
        under.removeIf(id -> {
            Player p = Bukkit.getPlayer(id);
            if (p == null) {
                HELD.remove(id);
                return true;
            }
            if (p.getWorld() != world) {
                HELD.remove(id);
                SkyClock.reset(p);
                return true;
            }
            return false;
        });
    }

    /** Everyone has the world's own sky back, now. */
    public void clear() {
        for (UUID id : under) {
            HELD.remove(id);
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                SkyClock.reset(p);
            }
        }
        under.clear();
        shown = -1.0;
        target = -1.0;
        over = 0;
        homing = false;
        moved = false;
    }

    /** Server stop or reload: nobody keeps a fight's sky. */
    public static void releaseAll() {
        for (UUID id : new HashSet<>(HELD)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                SkyClock.reset(p);
            }
        }
        HELD.clear();
    }

    private static double norm(double hour) {
        double r = hour % 24_000.0;
        return r < 0.0 ? r + 24_000.0 : r;
    }
}
