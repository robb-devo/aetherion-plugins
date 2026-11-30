package de.aetherion.quests.listener;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.ui.QuestHint;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Where an arrow points while ore is the job (2026-11-30, Robb: the hint pointed at Temper "auch, wenn man eigentlich
 * recourcen minen soll"; the compass and the radar should show the objective). The ore of the Shabby Mine lies in a
 * hall under the mountain east of the mine square, reached through one tunnel: from outside the arrow points at the
 * tunnel's mouth, under the rock (or at the mouth) at the hall's floor in front of the iron on its wall.
 * <p>
 * Spots (live mmo-r, read from the region files 11-30 with lane_map / way_out / ore_spots): the mouth 34 57 200 (the
 * walking way out of the hall leaves the rock there), the hall floor 46 54 226 (exposed iron, copper and coal within
 * reach). Both can be moved in the Quests config ({@code road-spots.mine_mouth}, {@code road-spots.ore_hall}).
 */
public final class MineWay {

    /** {@code road-spots} key of the hall floor in front of the ore. */
    public static final String ORE = "ore_hall";
    /** {@code road-spots} key of the tunnel's mouth. */
    public static final String MOUTH = "mine_mouth";

    private MineWay() {
    }

    /** The mouth first, the ore once the player is at the mouth or under the rock near the hall; null off mmo-r. */
    public static Location target(Player player) {
        Location ore = QuestHint.spotLocation(ORE);
        Location mouth = QuestHint.spotLocation(MOUTH);
        if (ore == null || player == null || !mainWorld(ore)) {
            return null;
        }
        if (mouth == null || player.getWorld() != ore.getWorld()) {
            return ore;
        }
        Location at = player.getLocation();
        boolean atMouth = at.distanceSquared(mouth) < 7.0 * 7.0;
        boolean underRock = at.distanceSquared(ore) < 50.0 * 50.0
                && at.getWorld().getHighestBlockYAt(at.getBlockX(), at.getBlockZ()) > at.getBlockY() + 4;
        return atMouth || underRock ? ore : mouth;
    }

    /**
     * The spots are mmo-r's: they count only in the world where the Shaft Foreman stands next to them (every server
     * has a world named "world", the mine is only on one of them).
     */
    private static boolean mainWorld(Location ore) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null || plugin.getNpcDataStorage() == null) {
            return false;
        }
        Location foreman = plugin.getNpcDataStorage().getSavedLocation("foreman");
        return foreman != null && foreman.getWorld() != null && foreman.getWorld().equals(ore.getWorld())
                && foreman.distanceSquared(ore) < 120.0 * 120.0;
    }
}
