package de.aetherion.tutorial.main;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;

/**
 * The ground a film shot shows (2026-11-30, Robb: chunks were missing in the capital camera, even on a good PC): a
 * circle of chunks about where the lens stands, no wider than what the server sends this player at all (the client's
 * own view distance and the server's send distance), so the wait can always finish. The shot waits inside the white
 * until these are on the client, then a moment more for the client to build them.
 */
final class Preload {

    private Preload() {
    }

    /** Chunk keys (Paper's {@code isChunkSent} layout: x low, z high) within {@code reach} chunks of {@code at}. */
    static Set<Long> around(Player player, Location at, int reach) {
        Set<Long> out = new HashSet<>();
        if (player == null || at == null) {
            return out;
        }
        int r = Math.max(3, Math.min(16, reach));
        try {
            r = Math.min(r, player.getClientViewDistance() - 1);
            r = Math.min(r, player.getSendViewDistance() - 1);
        } catch (Throwable ignored) {
            // an API without these: the asked reach stands
        }
        r = Math.max(2, r);
        int cx = at.getBlockX() >> 4;
        int cz = at.getBlockZ() >> 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz <= r * r) {
                    out.add(((long) (cx + dx) & 0xffffffffL) | (((long) (cz + dz) & 0xffffffffL) << 32));
                }
            }
        }
        return out;
    }

    /** Share of {@code chunks} that has reached the client (1 when nothing is asked for or the API cannot tell). */
    static double sent(Player player, Set<Long> chunks) {
        if (player == null || chunks == null || chunks.isEmpty()) {
            return 1.0;
        }
        int have = 0;
        try {
            for (long key : chunks) {
                if (player.isChunkSent(key)) {
                    have++;
                }
            }
        } catch (Throwable ex) {
            return 1.0;
        }
        return have / (double) chunks.size();
    }
}
