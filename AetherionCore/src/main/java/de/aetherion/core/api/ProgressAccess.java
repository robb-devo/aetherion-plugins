package de.aetherion.core.api;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;

/**
 * Items progression + network flush/reload used by Dungeons transfer.
 * Unlock/flag methods match {@code ProgressionUnlock} / {@code ProgressionService}.
 */
public interface ProgressAccess {

    void flushPlayer(Player player);

    void applyImportedCoins(UUID playerId, Map<String, Object> coinsYaml);

    void reloadAfterImport(Player player);

    void resetLoadoutRuntime(Player player);

    boolean island(Player player);

    String islandHint();

    boolean guild(Player player);

    String guildHint();

    boolean hasFlag(Player player, String flagName);

    boolean unlock(Player player, String flagName, String title, String subtitle);

    boolean unlockSilent(Player player, String flagName);

    void refreshManager(Player player);

    void openManager(Player player);

    /**
     * Opens the journal on {@code home}'s spread: one level up from a page that hangs under that chapter (an Atlas
     * book's Back). Default: the journal as it was.
     */
    default void openManager(Player player, JournalPage.Chapter home) {
        openManager(player);
    }

    /**
     * After a snapshot import that included skills YAML, re-apply the Aetherion
     * account level bar from Skills. Default no-op if Skills is offline.
     */
    default void syncAccountLevel(Player player) {
    }

    /**
     * A skill tree node's value for this player: its whole effect at the learned rank (e.g. 20 for "20%"), 0 when not
     * learned or when Items is offline. Nodes by id ({@code de.aetherion.items.skill.tree.TreeNode#id()}, e.g.
     * {@code dungeon_extra_loot}).
     */
    default double treeValue(Player player, String nodeId) {
        return 0.0d;
    }
}
