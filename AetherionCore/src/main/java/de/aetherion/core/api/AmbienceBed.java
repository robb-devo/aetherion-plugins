package de.aetherion.core.api;

import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A place's own ambience (the amb.* recordings, half a minute each): one player, one bed per owner, started again
 * when it has run out and stopped when they leave the place. Main thread only.
 */
public final class AmbienceBed {

    private static final float VOLUME = 0.35f;
    private static final long LENGTH_MS = 29_500L;

    private record Playing(String id, UUID world, long again) {
    }

    private static final Map<String, Playing> PLAYING = new HashMap<>();

    private AmbienceBed() {
    }

    /** Call about once a second. {@code id} is the bed where the player stands now, or null for none. */
    public static void tick(String owner, Player player, String id) {
        String key = owner + ':' + player.getUniqueId();
        long now = System.currentTimeMillis();
        Playing was = PLAYING.get(key);
        UUID world = player.getWorld().getUID();
        if (was != null && (id == null || !was.id().equals(id) || !was.world().equals(world))) {
            player.stopSound("aetherion:" + was.id(), SoundCategory.NEUTRAL);
            PLAYING.remove(key);
            was = null;
        }
        if (id != null && (was == null || now >= was.again())) {
            // bound to the player, so walking does not leave it behind
            player.playSound(player, "aetherion:" + id, SoundCategory.NEUTRAL, VOLUME, 1.0f);
            PLAYING.put(key, new Playing(id, world, now + LENGTH_MS));
        }
    }
}
