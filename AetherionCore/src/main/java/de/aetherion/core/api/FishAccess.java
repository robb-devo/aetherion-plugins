package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * Fishing Eldervale hooks for AetherionItems (isle-only skill stats, DEV "Fishing Island" hub).
 * Implemented by AetherionFishing; every method has a quiet default so an older Fishing jar
 * never breaks a caller.
 */
public interface FishAccess {

    /** True inside the Fishing Eldervale footprint. */
    default boolean onFishIsle(Location at) {
        return false;
    }

    // ------------------------------------------------------------------ the isle's strand (Skywater, 2026-12-12)

    /**
     * A spot on the Fishing Isle for the strand's arrow: {@code gate_<water>}, {@code front_<water>},
     * {@code water_<water>}, {@code mark_<mark>}, {@code npc_<role>} (harbourmaster, bait, taxidermist, lakewatcher,
     * pier_warden, smoker); null when unknown.
     */
    default Location fishIsleSpot(String key) {
        return null;
    }

    /** The Fishing level a water of the isle opens at ({@code reedwater}, {@code mirror_reach} ...); 0 when always open. */
    default int waterLevel(String water) {
        return 0;
    }

    /** True when this player may fish that water: the level and its gate opened. */
    default boolean waterOpen(Player player, String water) {
        return true;
    }

    /** A water's name as the isle shows it ({@code reedwater} -> Reedwater). */
    default String waterName(String water) {
        return water;
    }

    /**
     * A step of the isle's strand is done for this player: {@code gate_<water>}, {@code reeds}, {@code cod_delivery},
     * {@code pier}, {@code rim}, {@code deep}, {@code trophy_delivery}, {@code eye}, {@code isle_done}. True when the
     * Fishing jar is older (the strand then skips the isle).
     */
    default boolean fishIsleStep(Player player, String step) {
        return true;
    }

    /**
     * How many a step wants: {@code reeds_fish}, {@code reeds_gold}, {@code pier_fish}, {@code pier_rare},
     * {@code deep_fish}, {@code deep_fights}, {@code cod}, {@code cod_level}, {@code trophy_level}, {@code rim},
     * {@code waters}; 0 when unknown.
     */
    default int fishIsleAmount(String key) {
        return 0;
    }

    /**
     * A running tally of this player: the step counters above, and {@code cod_carried}, {@code trophies_carried},
     * {@code rim_done}, {@code waters_caught}.
     */
    default int fishIsleCount(Player player, String key) {
        return 0;
    }

    /** The next water for an arrow: {@code rim} (a crag water without a catch), {@code waters} (any); null when none. */
    default String fishIsleNext(Player player, String what) {
        return null;
    }

    /** DEV menu: run a Fishing Island action ({@code group:verb[:arg]}); returns the chat reply. */
    default String devAction(Player player, String action) {
        return null;
    }

    /** DEV menu: give-able items of a group (id → icon), e.g. {@code npcs}, {@code trophies}. */
    default Map<String, ItemStack> devItems(String group) {
        return Map.of();
    }

    /** DEV menu: status lines for the Fishing Island hub button. */
    default List<String> devStatus() {
        return List.of();
    }

    /** DEV menu: named teleport spots on the isle (label → location). */
    default Map<String, Location> devSpots() {
        return Map.of();
    }
}
