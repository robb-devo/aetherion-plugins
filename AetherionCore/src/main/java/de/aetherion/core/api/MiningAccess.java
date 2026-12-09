package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * The Veins world + ore seal/regen. Implemented by AetherionMining.
 * Pickaxe stats and harvest payouts stay in AetherionItems ({@link HarvestAccess}).
 *
 * <p>The Eldervale block below mirrors {@link FarmAccess}: every method has a quiet default so an
 * older Mining jar next to a newer Items jar (or the other way round) never breaks a harvest.
 */
public interface MiningAccess {

    ItemStack veinsForemanAnchor();

    /** Configured veins world name (default {@code aether_veins}). */
    String veinsWorldName();

    boolean isVeinsWorld(World world);

    /** Enter the Amethyst Mine dig world ({@code /amethyst}). Quiet no-op if Mining is offline. */
    default boolean enterAmethystMine(Player player) {
        return false;
    }

    /**
     * Seal an ore for vacuum/spread harvest without firing {@code BlockBreakEvent}.
     * Open-mine / veins callers should set AIR themselves instead of calling this.
     */
    void sealForVacuum(Player player, Block block, BlockData original);

    /** Ore/mineral regen delay in seconds. Unknown materials return the stone default (10). */
    long respawnSeconds(Material material);

    // ------------------------------------------------------------------ Mining Eldervale

    /** True inside the Mining Eldervale footprint (isle-only skills and loops). */
    /**
     * A block of banded rock (andesite, tuff, cobblestone, cobbled deepslate) that the Mining Isle lets one mine like
     * stone right here: it breaks at stone's speed, pays stone's drop and grows back like stone.
     */
    default boolean minedAsStone(org.bukkit.block.Block block) {
        return false;
    }

    default boolean onMineIsle(Location at) {
        return false;
    }

    /** The player has worked Mining Eldervale before (lesson started, a district found, a contract, the forge). */
    default boolean knowsIsle(Player player) {
        return false;
    }

    /** The player has talked to this isle NPC once (ids like {@code mine_otto}, {@code mine_wick}). */
    default boolean metIsleNpc(Player player, String npcId) {
        return false;
    }

    /** Lullveins would let this player in right now if they rode the shaft (open, or admin). */
    default boolean lullveinsOpenFor(Player player) {
        return false;
    }

    /** The player has been down in the Lullveins at least once. */
    default boolean knowsLullveins(Player player) {
        return false;
    }

    /**
     * The player rang the bell of this Mining Isle lift station ({@code s1}..{@code s4}), which means they walked down
     * there once. True when there is no such bell (an older Mining jar, no isle on this server).
     */
    default boolean rangStationBell(Player player, String stop) {
        return true;
    }

    /** The player stands in the Lullveins world right now (its own guide leads there, the strand is silent). */
    default boolean inLullveins(Player player) {
        return false;
    }

    /**
     * Master Gorm has forged this player's Lull Drill (the end of the first Lullveins loop). An older Mining jar
     * answers true, so nobody is sent down for a step that does not exist there.
     */
    default boolean lullveinsDrillMade(Player player) {
        return true;
    }

    /** Lull Splinters the player carries (0 without the Lullveins). */
    default int lullSplinters(Player player) {
        return 0;
    }

    /**
     * Ore-only Fortune from Mining loops (ore mastery, Strike Rhythm, Hearth rations, depth,
     * specimen cabinet). Added by the Items harvest listener to ore / mineral payouts only —
     * never to crops, logs or fish.
     */
    default double oreFortuneBonus(Player player, Material ore, Location at) {
        return 0.0d;
    }

    /**
     * Ore-specific Mining Power from mastery of that very ore (so it can never open a gate for an
     * ore the player has not already mined). Counts for the gate and the break speed of {@code ore}.
     */
    default double orePowerBonus(Player player, Material ore) {
        return 0.0d;
    }

    /** Extra Mining Power used for break speed only (rhythm, rations) — never for gates. */
    default double oreSpeedPower(Player player, Material ore, Location at) {
        return 0.0d;
    }

    /** Whole extra drops for one ore break (Rich Vein, …). 0 if none. */
    default int oreHarvestBonus(Player player, Material ore, Location at) {
        return 0;
    }

    /** Short action-bar tag for {@link #oreHarvestBonus}, e.g. "Rich Vein". Null when none. */
    default String oreHarvestBonusLabel(Player player, Location at) {
        return null;
    }

    /**
     * An ore paid out without a {@code BlockBreakEvent} (Vein Siphon vacuum). Mining counts it for
     * mastery and contracts; rhythm and Crystal Finds stay hand-mined only.
     */
    default void noteOreHarvest(Player player, Material ore, Location at, boolean vacuum) {
    }

    /** Items blueprint forge ritual started at the Eldervale Forgehand (props light up). */
    default void onForgeStart(Player player, int tier, Location anvil) {
    }

    /** How many of Otto's contracts this player could hand in right now (0 without an isle). */
    default int contractsReady(Player player) {
        return 0;
    }

    /**
     * Brann speaks a line of the blueprint rite: in his bubble when the player stands near, else over the hotbar
     * (chat only for classic chat). False = no Mining Isle here, the caller says it itself.
     */
    default boolean forgeSay(Player player, String line) {
        return false;
    }

    /** Items blueprint forge ritual finished (Forge Reputation, props, isle shout for Tier IV). */
    default void onForged(Player player, int tier, Location anvil) {
    }

    /** DEV menu: run a Mining Island action ({@code group:verb[:arg]}); returns the chat reply. */
    default String devAction(Player player, String action) {
        return null;
    }

    /** DEV menu: give-able items of a group (id → icon), e.g. {@code npcs}, {@code rations}, {@code specimens}. */
    default Map<String, ItemStack> devItems(String group) {
        return Map.of();
    }

    /** DEV menu: status lines for the Mining Island hub button. */
    default List<String> devStatus() {
        return List.of();
    }

    /**
     * Where something on the Mining Isle stands right now, for hints and arrows that must not carry their own
     * coordinates (the isle was rebuilt 2026-12-04 and a fixed spot in Quests still led to Otto's old desk):
     * a cast id ({@code mine_otto}, {@code mine_wick} ...) or {@code chain_shaft}. Null: not on this server.
     */
    default Location isleSpot(String key) {
        return null;
    }

    /**
     * Where a player who died at {@code died} comes back: on the Mining Isle the lift stop at or just above that
     * depth which the player has opened (the landing on the rim), null anywhere else.
     */
    default Location respawnSpot(org.bukkit.entity.Player player, Location died) {
        return null;
    }

    /** DEV menu: named teleport spots on the isle (label → location). */
    default Map<String, Location> devSpots() {
        return Map.of();
    }
}
