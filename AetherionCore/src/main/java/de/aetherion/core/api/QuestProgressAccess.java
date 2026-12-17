package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * Quest progress notes, queries, and boss-bar suppress.
 * Implemented by AetherionQuests; no-op when unregistered.
 */
public interface QuestProgressAccess {

    void noteBroken(Player player, Material material, int amount);

    void noteCollected(Player player, Material material, int amount);

    void noteInventoryGain(Player player);

    void noteUsed(Player player, String target);

    void noteCrafted(Player player, String target, int amount);

    boolean isQuestActive(Player player, String questId);

    boolean isQuestCompleted(Player player, String questId);

    boolean shouldGuidePetsEquip(Player player);

    boolean canChopTrees(Player player);

    void suppress(Player player);

    void unsuppress(Player player);

    void unsuppress(UUID playerId);

    /**
     * Persist this player's quest YAML before a network snapshot. Default no-op
     * when Quests is not loaded.
     */
    default void flushPlayer(Player player) {
    }

    /**
     * This player's quest file was just written from outside (the character arrived from another backend): drop what
     * Quests holds in RAM without saving it, the next read takes the file. Safe off the main thread.
     */
    default void reloadPlayer(UUID playerId) {
    }

    List<QuestNpcInfo> npcs();

    ItemStack merchantChest();

    ItemStack exploreChest(String kind);

    String despawnNpc(Entity entity);

    /**
     * One quest on the Aether Journal's Journey page. {@code step} is what to do now, as the quest bar says it
     * ("Copper Ore 12/20", "Return to Lark"; legacy colours, may be empty); {@code where} names the place or person
     * the quest points at and {@code target} is where that stands (both null when unknown).
     */
    record JournalQuest(String id, String title, String detail, boolean ready, boolean tracked, String step,
                        String where, Location target) {
        public JournalQuest(String id, String title, String detail, boolean ready, boolean tracked) {
            this(id, title, detail, ready, tracked, null, null, null);
        }
    }

    /**
     * What a lesson wants opened in the Aether Journal right now: {@code tile} names a Journal tile ("SKILLS",
     * "PETS", "RECIPES", "TELEPORTS"), {@code tip} is the line under QUEST TIP, already in the player's language.
     * {@code focus} is what the lesson wants clicked inside that page, so the call ring follows the player all the
     * way in (Robb, 2026-12-01: guidance must go on inside menus): an Aetherion item id for the Recipe Book
     * ("mining_pickaxe_2"), {@code "aetherlex"} for the Aetherlex tab of Pets; null when the tile is enough.
     */
    record JournalCall(String tile, String tip, String focus) {

        public JournalCall(String tile, String tip) {
            this(tile, tip, null);
        }
    }

    /**
     * The Journal tile a lesson calls for (it glows with the call ring), or null (2026-11-29: the tutorial isle's
     * teachers point at Skills and Pets with their own words, not the harbour's).
     */
    default JournalCall journalCall(Player player) {
        return null;
    }

    /**
     * The skill road on the Journal's Today page (2026-12-03, skill strands): {@code label} names the road that has the
     * arrow ("★ Mining", "No arrow"), {@code lore} its step and that a click switches. Null while no road runs yet.
     */
    record StrandTile(String label, List<String> lore) {
    }

    /** The road tile for this player, or null (no strands, or Miss Ledger has not closed the intro yet). */
    default StrandTile strandTile(Player player) {
        return null;
    }

    /** Lets the player switch roads or turn the road's arrow off (clickable lines in chat). */
    default void openStrandChooser(Player player) {
    }

    /** A one-off mark in the player's quest file (for example {@code cinder_hook_paid}); false without Quests. */
    default boolean hasMark(Player player, String key) {
        return false;
    }

    /** Active and ready-to-turn-in quests for the Aether Journal, tracked quest first (empty without Quests). */
    default List<JournalQuest> journalQuests(Player player) {
        return List.of();
    }

    /**
     * Opens the quest log (Journal › Journey › Quest log): every quest by area and strand, the running ones with
     * "guide me there", the done ones ticked, the ones not found yet only counted. No-op without Quests.
     */
    default void openQuestLog(Player player) {
    }

    /** Where the active quest points this player (HUD radar), or null. */
    default Location questTarget(Player player) {
        return null;
    }

    /** Quest NPC spots in the player's world within {@code radius} blocks (HUD radar). */
    default List<Location> npcsNear(Player player, double radius) {
        return List.of();
    }
}
