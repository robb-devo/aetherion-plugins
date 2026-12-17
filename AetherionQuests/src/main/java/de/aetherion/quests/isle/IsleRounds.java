package de.aetherion.quests.isle;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Walking rounds for the Origin island cast: absolute waypoints, walked out and back (ping-pong)
 * by {@code LivingNpcLife}. Every leg was measured on the rebuilt island's blocks ({@code AetherionHub/tools/mainisle},
 * {@code out/config/quests-rounds.json}): standable the whole way, a body's width clear, off props and other NPCs.
 * <p>
 * The first point is the NPC's seat. A round is only used while the NPC still stands within
 * 3 blocks of it — move an NPC with an anchor and it simply goes back to standing work.
 * <p>
 * Harbour framing (harbour elevate): the arrival harbour should read as a composed scene, not a
 * crowd on the move. Harbour rounds start {@link #HARBOUR_PACE}× less often and never while another
 * walker is out within {@link #SPACING} blocks, so any one glance holds at most one figure walking;
 * the lamplighter walks from dusk to dawn only. Quill and Haul have no round: they work the crane.
 */
public final class IsleRounds {

    private IsleRounds() {
    }

    private static final Map<String, double[][]> ROUTES = Map.ofEntries(
            Map.entry("lamp_lighter", new double[][] {{22.5, 65, -275.5}, {13.5, 65, -275.5}, {13.5, 65, -279.5}, {17.5, 65, -279.5}}),
            Map.entry("fry_gossip", new double[][] {{-47.5, 65, -289.5}, {-47.5, 65, -298.5}, {-51.5, 65, -298.5}, {-51.5, 65, -289.5}}),
            Map.entry("painter", new double[][] {{46.5, 78, -256.5}, {50.5, 78, -256.5}, {50.5, 78, -252.5}, {46.5, 78, -252.5}}),
            Map.entry("mushroom_forager", new double[][] {{305.5, 84, -195.5}, {305.5, 84, -204.5}}),
            Map.entry("tollkeeper", new double[][] {{-208.5, 110, -224.5}, {-199.5, 110, -224.5}, {-199.5, 110, -228.5}}),
            Map.entry("timber_clerk", new double[][] {{209.5, 71, -190.5}, {200.5, 71, -190.5}, {200.5, 71, -194.5}, {204.5, 71, -194.5}}),
            Map.entry("street_sweeper", new double[][] {{70.5, 65, -297.5}, {61.5, 65, -297.5}, {61.5, 65, -301.5}, {65.5, 65, -301.5}}),
            Map.entry("lighthouse_keeper", new double[][] {{112.5, 75, -473.5}, {108.5, 75, -473.5}, {103.5, 75, -480.5}}),
            Map.entry("rivet", new double[][] {{112.5, 65, -294.5}, {103.5, 65, -294.5}, {103.5, 65, -298.5}}),
            Map.entry("dockhand", new double[][] {{10.5, 65, -297.5}, {1.5, 65, -297.5}, {1.5, 65, -301.5}, {10.5, 65, -301.5}}),
            Map.entry("lost_tourist", new double[][] {{55.5, 78, -217.5}, {46.5, 78, -217.5}, {46.5, 78, -221.5}, {55.5, 78, -221.5}}),
            Map.entry("dust", new double[][] {{27.5, 72, -57.5}, {31.5, 72, -57.5}}),
            Map.entry("bookie", new double[][] {{30.5, 78, -120.5}, {34.5, 78, -120.5}, {34.5, 78, -116.5}, {38.5, 78, -116.5}}),
            Map.entry("chicken_keeper", new double[][] {{-174.5, 71, 110.5}, {-165.5, 71, 110.5}, {-165.5, 71, 106.5}, {-174.5, 71, 106.5}}),
            Map.entry("town_crier", new double[][] {{42.5, 65, -283.5}, {33.5, 65, -283.5}, {33.5, 65, -279.5}, {42.5, 65, -279.5}}),
            Map.entry("dock_scaler", new double[][] {{-24.5, 65, -297.5}, {-15.5, 65, -297.5}, {-15.5, 65, -293.5}, {-20.5, 65, -296.5}}),
            Map.entry("shanty_busker", new double[][] {{50.5, 65, -295.5}, {41.5, 65, -295.5}, {41.5, 65, -299.5}, {45.5, 65, -299.5}}),
            Map.entry("beekeeper", new double[][] {{254.5, 73, -133.5}, {254.5, 73, -137.5}, {250.5, 73, -137.5}, {250.5, 73, -133.5}})
    );

    /** Gap between two harbour rounds, relative to everyone else's. */
    private static final double HARBOUR_PACE = 1.6;
    /** No harbour round starts while another walker is out this close (blocks). */
    private static final double SPACING = 36.0;
    /** Rounds that only make sense after dark: the lamplighter lights the quay, he doesn't stroll it at noon. */
    private static final Set<String> NIGHT_ONLY = Set.of("lamp_lighter");
    private static final Set<String> HARBOUR = harbourCast();

    private static Set<String> harbourCast() {
        Set<String> out = new HashSet<>();
        for (IsleCast.Seat seat : IsleCast.SEATS) {
            if ("harbour".equals(seat.group())) {
                out.add(seat.npcId());
            }
        }
        return Set.copyOf(out);
    }

    /** Multiplier for the wait between two rounds of this NPC (1 = unchanged). */
    public static double pace(String npcId) {
        return npcId != null && HARBOUR.contains(npcId.toLowerCase(Locale.ROOT)) ? HARBOUR_PACE : 1.0d;
    }

    /**
     * May this NPC set off on its round right now? Harbour framing only; everyone else always may.
     *
     * @param worldTime the world's time of day (0 = sunrise, 12000 = sunset)
     * @param walking   where the other NPCs out on a round are heading
     */
    public static boolean mayStart(String npcId, Location home, long worldTime, List<Location> walking) {
        if (npcId == null || home == null) {
            return true;
        }
        String id = npcId.toLowerCase(Locale.ROOT);
        long time = Math.floorMod(worldTime, 24000L);
        if (NIGHT_ONLY.contains(id) && time > 1000L && time < 11800L) {
            return false;
        }
        if (!HARBOUR.contains(id)) {
            return true;
        }
        for (Location other : walking) {
            if (other != null && other.getWorld() != null && other.getWorld().equals(home.getWorld())
                    && other.distanceSquared(home) <= SPACING * SPACING) {
                return false;
            }
        }
        return true;
    }

    /** The round for this NPC at this home, or null (no round, other world, or moved away from its seat). */
    public static List<Location> routeFor(String npcId, Location home) {
        if (npcId == null || home == null || home.getWorld() == null) {
            return null;
        }
        double[][] pts = ROUTES.get(npcId.toLowerCase(Locale.ROOT));
        if (pts == null || pts.length < 2) {
            return null;
        }
        double dx = home.getX() - pts[0][0];
        double dz = home.getZ() - pts[0][2];
        if (dx * dx + dz * dz > 9.0d || Math.abs(home.getY() - pts[0][1]) > 2.0d) {
            return null;
        }
        List<Location> out = new ArrayList<>(pts.length);
        out.add(home.clone());
        for (int i = 1; i < pts.length; i++) {
            out.add(new Location(home.getWorld(), pts[i][0], pts[i][1], pts[i][2]));
        }
        return out;
    }
}
