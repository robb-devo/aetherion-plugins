package de.aetherion.aethermobs.listener;

import de.aetherion.aethermobs.pet.PetEntity;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Optional timing window during a sphere catch. Miss = no penalty (1.0x).
 *
 * <p>Shown under the crosshair (Core {@link HudFocus}) as a timing track: the green window, the marker sliding
 * back and forth, the time left as a strip under it. It used to be a boss bar at the top.
 */
final class CatchTimingSession {

    static final int BAR_SIZE = 21;
    static final int ZONE_START = 8;
    static final int ZONE_SIZE = 5;
    static final int DURATION_TICKS = 36;
    static final double PERFECT_MULT = 1.35d;
    static final String OWNER = "pet-catch";

    final UUID playerId;
    final PetEntity pet;
    final double baseChance;

    int ticks;
    int marker;
    int direction = 1;
    boolean locked;
    boolean perfect;

    private boolean wasHot;
    private boolean justEntered;
    private boolean closed;

    CatchTimingSession(Player player, PetEntity pet, double baseChance) {
        this.playerId = player.getUniqueId();
        this.pet = pet;
        this.baseChance = baseChance;
        post(false);
    }

    void pulse() {
        if (!locked) {
            marker += direction;
            if (marker >= BAR_SIZE - 1) {
                marker = BAR_SIZE - 1;
                direction = -1;
            } else if (marker <= 0) {
                marker = 0;
                direction = 1;
            }
        }
        ticks++;
        boolean hot = inZone();
        justEntered = hot && !wasHot && !locked;
        wasHot = hot;
        post(hot);
    }

    /** True on the tick the marker slides into the green — the listener ticks a cue. */
    boolean justEnteredZone() {
        return justEntered;
    }

    boolean tryLock() {
        if (locked) {
            return false;
        }
        locked = true;
        perfect = inZone();
        post(perfect);
        return true;
    }

    double multiplier() {
        return perfect ? PERFECT_MULT : 1.0d;
    }

    double boostedChance() {
        return Math.max(0.0d, Math.min(100.0d, baseChance * multiplier()));
    }

    boolean done() {
        return ticks >= DURATION_TICKS;
    }

    void close() {
        if (closed) {
            return;
        }
        closed = true;
        HudFocus.clear(playerId, OWNER);
    }

    private boolean inZone() {
        return marker >= ZONE_START && marker < ZONE_START + ZONE_SIZE;
    }

    /** The track under the crosshair: window, marker, time left; the pet catch's own paw in the socket. */
    private void post(boolean hot) {
        if (closed) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }
        HudFocus.Tint tint = perfect ? HudFocus.Tint.GOOD
                : locked ? HudFocus.Tint.IDLE
                : hot ? HudFocus.Tint.HOT : HudFocus.Tint.MAGIC;
        HudFocus.show(player, HudFocus.Focus.track(OWNER, BarChrome.Icon.PAW, line(hot), BAR_SIZE, ZONE_START,
                        ZONE_SIZE, marker, tint)
                .time(1.0d - ticks / (double) DURATION_TICKS, HudFocus.Tint.MAGIC)
                .priority(20));
    }

    private String line(boolean hot) {
        if (perfect) {
            return "§a✦ Perfect";
        }
        if (locked) {
            return "§7Locked";
        }
        return hot ? "§e✦ Now" : "§dHold it";
    }
}
