package de.aetherion.fishing;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.model.ItemCapability;

import org.bukkit.entity.Player;

public final class FishingStats {

    private final ActiveEquipmentStats equipment;

    public FishingStats() {
        AetherionItems items = AetherionItems.getInstance();
        this.equipment = items == null ? null : new ActiveEquipmentStats(items.getItemManager());
    }

    public double speed(Player player) {
        return stat(player, ItemCapability.FISHING_SPEED);
    }

    public double catchBonus(Player player) {
        return stat(player, ItemCapability.FISHING_CATCH);
    }

    /** The owned wait before a bite: Fish Speed shortens it, then Faster Bites in the Fishing tree. */
    int waitTicks(Player player) {
        double seconds = 14.0d - speed(player) / 10.0d;
        seconds *= Math.max(0.0d, 1.0d - FishingSkills.treeShare(player, "fishing_faster_bites"));
        int ticks = (int) Math.round(seconds * 20.0d);
        return Math.max(20, Math.min(20 * 14, ticks));
    }

    private double stat(Player player, ItemCapability capability) {
        if (equipment == null || player == null) {
            return 0.0d;
        }
        return Math.max(0.0d, equipment.getStat(player, capability));
    }
}
