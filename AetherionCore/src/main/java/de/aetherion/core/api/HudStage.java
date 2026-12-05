package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The two things the pack-drawn HUD puts over the whole picture instead of into a corner (Robb 2026-12-05):
 *
 * <ul>
 * <li>the film frame: while a camera film runs, a light gilded frame round the screen with a soft letterbox shade
 * ("können wir für cutscenes auch ne art eigenen rahmen nutzen? so fantasy rpg rahmen nen leichten"). Whoever puts
 * a player on a film camera says {@link #filmOpens} and, when the player gets their body back, {@link #filmCloses};
 * {@code CineCam} does both by itself.</li>
 * <li>the place banner: a place's name drawn in under the top bar for a few seconds when the player arrives
 * ("wenn locations aufploppen ... was spezielles ... out of the box"). AetherionItems raises it for the place
 * plate's names; a world with its own places can raise one with {@link #banner}.</li>
 * </ul>
 *
 * <p>This only keeps what each player should see; AetherionItems draws it ({@code ScreenArt}). Without the
 * pack-drawn HUD nothing is shown: a film runs without its frame and the place is named on the plate as before.
 */
public final class HudStage {

    /** How long a banner lives, ticks: drawn in, held, taken away. */
    public static final int BANNER_TICKS = 96;
    /** How long the frame takes to leave after a film. */
    public static final int FILM_OUT_TICKS = 6;
    /** A film that never said it closed stops framing the screen after this long (20 minutes). */
    private static final int FILM_MAX_TICKS = 24_000;

    /** A place banner: the name, a line under it (may be empty), the tick it was raised. */
    public record Banner(String title, String subtitle, int since) {
    }

    private static final Map<UUID, Integer> FILM_SINCE = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FILM_GONE = new ConcurrentHashMap<>();
    private static final Map<UUID, Banner> BANNERS = new ConcurrentHashMap<>();

    private HudStage() {
    }

    /** {@code player} is on a film camera from now on. */
    public static void filmOpens(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        FILM_GONE.remove(id);
        if (FILM_SINCE.putIfAbsent(id, Bukkit.getCurrentTick()) == null) {
            HudCanvas.repaint(player);
        }
    }

    /** The film is over (safe to call twice, or without a film). */
    public static void filmCloses(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        if (FILM_SINCE.remove(id) != null) {
            FILM_GONE.put(id, Bukkit.getCurrentTick());
            HudCanvas.repaint(player);
        }
    }

    /** Ticks since this player's film opened, or -1 without one. */
    public static int filmAge(Player player) {
        Integer since = player == null ? null : FILM_SINCE.get(player.getUniqueId());
        if (since == null) {
            return -1;
        }
        int age = Bukkit.getCurrentTick() - since;
        if (age < 0 || age > FILM_MAX_TICKS) {
            FILM_SINCE.remove(player.getUniqueId());
            return -1;
        }
        return age;
    }

    /** Ticks since this player's film closed while its frame is still leaving, else -1. */
    public static int filmGone(Player player) {
        Integer gone = player == null ? null : FILM_GONE.get(player.getUniqueId());
        if (gone == null) {
            return -1;
        }
        int age = Bukkit.getCurrentTick() - gone;
        if (age < 0 || age >= FILM_OUT_TICKS) {
            FILM_GONE.remove(player.getUniqueId());
            return -1;
        }
        return age;
    }

    /** Raises a place banner for {@code player}: {@code title} large, {@code subtitle} (may be null) under it. */
    public static void banner(Player player, String title, String subtitle) {
        if (player == null || title == null || title.isBlank()) {
            return;
        }
        BANNERS.put(player.getUniqueId(), new Banner(title, subtitle == null ? "" : subtitle, Bukkit.getCurrentTick()));
        HudCanvas.repaint(player);
    }

    /** The banner this player should see now, or null. */
    public static Banner banner(Player player) {
        Banner banner = player == null ? null : BANNERS.get(player.getUniqueId());
        if (banner == null) {
            return null;
        }
        int age = Bukkit.getCurrentTick() - banner.since();
        if (age < 0 || age >= BANNER_TICKS) {
            BANNERS.remove(player.getUniqueId());
            return null;
        }
        return banner;
    }

    /** The player left: nothing of theirs stays. */
    public static void forget(UUID playerId) {
        if (playerId != null) {
            FILM_SINCE.remove(playerId);
            FILM_GONE.remove(playerId);
            BANNERS.remove(playerId);
        }
    }
}
