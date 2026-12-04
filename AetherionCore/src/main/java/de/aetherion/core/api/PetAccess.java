package de.aetherion.core.api;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * Pet save/reload for dungeon network sync and DEV catalog helpers.
 * Implemented by AetherMobs.
 */
public interface PetAccess {

    void flushPlayer(UUID playerId);

    void reloadAfterImport(UUID playerId);

    void reequip(Player player);

    List<PetCatalogItem> pets();

    boolean spawnDevPet(Player player, String petId);

    boolean giveDevPet(Player player, String petId);

    /**
     * Give (if needed) and equip a pet so it follows. Default is a no-op for
     * implementors that only expose catalog helpers.
     */
    default boolean equipDevPet(Player player, String petId) {
        return false;
    }

    int unlockAllPetsDev(Player player);

    ItemStack catchSphere(String id);

    ItemStack petExpTreat(int tier);

    /** The Pet Biscuit, baked from four ears of wheat (Hob's lesson has it crafted once). */
    default ItemStack petBiscuit() {
        return petExpTreat(1);
    }

    /** Recipe id of the Pet Biscuit in the Recipe Book. */
    default String petBiscuitRecipe() {
        return "pet_biscuit";
    }

    /*
     * Scripted wildlife: a plugin that owns a place (the tutorial isle) puts chosen pets on chosen spots instead of
     * leaving it to the random wild spawner. Defaults do nothing, so a server without AetherMobs simply has no pets.
     */

    /** No random wild pets (and no biotope discoveries) in this world; scripted ones are left alone. */
    default void quietWorld(String worldName) {
    }

    /**
     * A wild pet of species {@code petId} at {@code at} that keeps within {@code roam} blocks of that spot.
     *
     * @param rarity     rarity name ("COMMON" ...), null = rolled as usual
     * @param onlyFor    only this player may catch it (null = anybody)
     * @param guaranteed the catch cannot fail
     * @return a handle for {@link #removeWild} / {@link #wildAlive}, or null when it could not be placed
     */
    default Object spawnWild(org.bukkit.Location at, String petId, String rarity, UUID onlyFor, boolean guaranteed,
                             double roam) {
        return null;
    }

    default void removeWild(Object handle) {
    }

    /** True while the scripted pet is still out there (not caught, not removed, its chunk not dropped). */
    default boolean wildAlive(Object handle) {
        return false;
    }

    /** Where the scripted pet is right now (feet), or null when it is gone. */
    default org.bukkit.Location wildLocation(Object handle) {
        return null;
    }

    /** How many pets this player owns. */
    default int petCount(Player player) {
        return 0;
    }

    /** True when a pet walks with this player right now. */
    default boolean hasEquipped(Player player) {
        return false;
    }

    /** True for any Catch Sphere, whatever it looks like in the hand. */
    default boolean isCatchSphere(ItemStack stack) {
        return false;
    }

    /** True for a Pet Treat of any tier. */
    default boolean isPetTreat(ItemStack stack) {
        return false;
    }

    /**
     * Puts the pet that walks with this player away for a while (a camera flight: it would fly along with the
     * player's body and stand in the picture) and brings it back afterwards. Nothing in the collection changes.
     */
    default void hideEquipped(Player player, boolean hidden) {
    }

    /** In this world a Catch Sphere that catches nothing (a miss, a pet that breaks free) comes back to the thrower. */
    default void returnMisses(String worldName) {
    }
}
