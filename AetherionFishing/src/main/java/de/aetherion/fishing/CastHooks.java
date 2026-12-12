package de.aetherion.fishing;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Where a place (Fishing Eldervale) plugs into the cast. The controller owns the minigame; the
 * hooks only reshape it — wait, lure count, the bite, the reward line, a forgiven miss. With no
 * hooks set every cast plays exactly like the harbour.
 */
public interface CastHooks {

    /** The bobber just settled in water. Returns a factor for the owned wait (1 = unchanged). */
    double settle(Player player, CastSession session, Location hook);

    /**
     * The bobber settled in a water this player has not opened yet (the isle's gates): the HUD tag to show while it
     * sits, or {@code null} when fish may bite. Nothing bites while it is shut: no nibbles, no wait running out.
     */
    default String closed(Player player, Location hook) {
        return null;
    }

    /** Extra decorative lure fish for this cast (0 = none). */
    int extraLures(Player player, CastSession session, Location hook);

    /** Short HUD suffix while waiting (water, shoal, heat) or {@code null}. Called twice a second. */
    String waitTag(Player player, CastSession session, Location hook, int streak);

    /**
     * The strike window just opened. May reshape the bar through {@code session}; returns the
     * bite title to show, or {@code null} for the default "Bite!".
     */
    BiteCue bite(Player player, CastSession session, Location hook, int streak);

    /**
     * The fish is landed. Runs one tick after AetherionItems paid the catch.
     *
     * @return an action-bar segment for the reward line, or {@code null}
     */
    String landed(Player player, CastSession session, Location hook, boolean perfect, int streak);

    /** The fish got away. Return {@code true} to keep the streak (a forgiven miss). */
    boolean missed(Player player, CastSession session, Location hook, boolean timeout, int streak);

    /**
     * A fish starts to swim in. The place may already know what it is and say how it looks; {@code null} = one of
     * the plain fish.
     */
    default LureLook biter(Player player, CastSession session, Location hook, int streak) {
        return null;
    }

    /** The id of the water the float lies in (the key of {@code minigame.water-tempers}), or {@code null}. */
    default String waterId(Player player, Location hook) {
        return null;
    }

    /** Player left or the plugin is going down. */
    default void forget(UUID playerId) {
    }

    /**
     * The bite's words (legacy colour strings) and a sting. They show in the focus element under the crosshair:
     * {@code title} for the first moments of the strike, {@code subtitle} is kept for a fight's hint.
     */
    record BiteCue(String title, String subtitle, Sound sound, float pitch) {
    }
}
