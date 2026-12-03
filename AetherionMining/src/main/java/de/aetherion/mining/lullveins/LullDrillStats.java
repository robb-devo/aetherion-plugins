package de.aetherion.mining.lullveins;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.StatProvider;
import de.aetherion.items.mining.HarvestRules;
import de.aetherion.items.mining.MineIsleHook;
import de.aetherion.items.model.ItemCapability;

import org.bukkit.Material;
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

    /**
     * Items' own gate for {@code ore}: the gear's Mining Power plus the player's mastery of that ore, against what the
     * ore needs (the same sum HarvestListener checks on every break). True without Items: then nothing gates.
     */
    static boolean canMine(Player player, Material ore) {
        AetherionItems items = AetherionItems.getInstance();
        if (items == null || items.getItemManager() == null) {
            return true;
        }
        double power = new ActiveEquipmentStats(items.getItemManager()).getStat(player, ItemCapability.MINING_POWER)
                + MineIsleHook.orePower(player, ore);
        return HarvestRules.canHarvest(ore, power);
    }

    /** What {@code ore} needs, rounded up (0 when nothing gates it). */
    static int needs(Material ore) {
        return (int) Math.ceil(HarvestRules.requiredPower(ore));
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
