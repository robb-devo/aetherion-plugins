package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Foraging chop demo, isle weather, and DEV anchors.
 * Implemented by AetherionForaging.
 */
public interface ForageAccess {

    boolean isChopDemoRunning(Player player);

    ItemStack isleGuideAnchor();

    ItemStack groveAnchor();

    ForageWeatherView weather(Player player);

    boolean forceWeather(Player player, String kind, int seconds);

    boolean clearWeather(Player player);

    boolean preferWetLoot(Player player);

    boolean preferFogLoot(Player player);

    /** True on the Foraging Isle (its footprint in the main world), for isle-only guidance. */
    default boolean onForageIsle(Location at) {
        return false;
    }

    /**
     * The Foraging level a gate of the isle opens at ({@code rangers_gate}, {@code gorge_bridge}, {@code ember_lift},
     * {@code root_arch}); 0 when unknown (2026-12-17, the new isle).
     */
    default int forageGateLevel(String gate) {
        return 0;
    }

    /** True once the player walked through that gate with the level (true when unknown: nobody is held back). */
    default boolean forageGateOpen(Player player, String gate) {
        return true;
    }

    /**
     * A step of the strand on the isle: {@code heartwood_shown} (an Elderbark Heartwood for Juniper Quell),
     * {@code heart_visited} (Old Wren at the Old Heart), {@code gate_<id>}; true when unknown.
     */
    default boolean forageIsleStep(Player player, String step) {
        return true;
    }

    /**
     * A spot on the isle for the strand's arrow: {@code gate_<id>}, {@code back_<id>}, {@code npc_<role>} (board_clerk,
     * woodwright, archivist, heart_keeper), {@code mark_landing}; null when unknown.
     */
    default Location forageIsleSpot(String key) {
        return null;
    }
}
