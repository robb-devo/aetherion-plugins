package de.aetherion.core.api;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Random;

/**
 * The Deep's gear side, implemented by AetherionItems: callings, the dungeon ladder's items, Tallies and Core
 * shards. AetherionDungeons and BossEngine ask here; every method is safe to call with Items off (the getter in
 * {@link AetherServices#deep()} is null then). Design: docs/dungeons/DESIGN.md, contract: docs/dungeons/CONTRACTS.md.
 */
public interface DeepAccess {

    /** The calling the player's chestplate gives: bulwark, shade, vanguard, sanctuary, spiritbind; null for none. */
    String calling(Player player);

    /** Pieces of that calling worn, 0..4. */
    int rank(Player player);

    /** The lowest rung of the worn dungeon armour (1..3), 0 when a piece is from the surface. */
    int rung(Player player);

    /**
     * A finished piece of the floor's rung for this player's Reliquary: armour or the calling's weapon, mostly of
     * the calling the player wears, with its trait and (1 in 8) the floor's mark already rolled.
     */
    ItemStack rollGear(Player player, int floor, Random rng);

    /** The floor boss's own piece (the Sentinel's Key, the Frostbound Glaive, the Ashen Katana). */
    ItemStack signature(int floor);

    /** A whole Dungeon Core of the floor's tier (1..3). */
    ItemStack core(int tier);

    /** What stands for a find in the Reliquary's opening: "tally", "shard_1".."shard_3". Never given to a player. */
    ItemStack icon(String what);

    long tallies(Player player);

    void addTallies(Player player, long amount);

    int shards(Player player, int floor);

    void addShards(Player player, int floor, int amount);

    /** Opens the gear station (the Reliquary Bench) for the player. */
    void openStation(Player player);

    /** A monster's hush: the player's calling ability cannot be cast for so many ticks. */
    void hush(Player player, int ticks);

    /** Called by the run when it gives and takes the sigil slot (hotbar slot 9). */
    default void runStarted(Player player, int floor) {
    }

    default void runEnded(Player player) {
    }
}
