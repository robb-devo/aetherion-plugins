package de.aetherion.mining.lullveins;

import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.StatProvider;
import de.aetherion.items.model.ItemCapability;

import org.bukkit.entity.Player;

/**
 * Items' stat hook for the Lullbohrer: the Head's Mining Power and Fortune while the drill is in the main hand.
 * The only class here that names AetherionItems types; it is touched inside a try, so a server without Items still
 * loads the rest of Lullveins.
 */
final class LullDrillStats implements StatProvider {

    private final LullDrill drill;

    private LullDrillStats(LullDrill drill) {
        this.drill = drill;
    }

    static Object hook(LullDrill drill) {
        LullDrillStats provider = new LullDrillStats(drill);
        ActiveEquipmentStats.registerProvider(provider);
        return provider;
    }

    static void unhook(Object provider) {
        if (provider instanceof LullDrillStats stats) {
            ActiveEquipmentStats.unregisterProvider(stats);
        }
    }

    @Override
    public double getStat(Player player, ItemCapability capability) {
        if (capability != ItemCapability.MINING_POWER && capability != ItemCapability.FORTUNE) {
            return 0.0;
        }
        LullItems.Drill d = drill.held(player);
        if (d == null) {
            return 0.0;
        }
        return capability == ItemCapability.MINING_POWER ? d.power() : d.fortune();
    }
}
