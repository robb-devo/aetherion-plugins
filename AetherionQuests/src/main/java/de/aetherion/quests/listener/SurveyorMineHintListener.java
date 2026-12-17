package de.aetherion.quests.listener;

import de.aetherion.core.api.BarChrome;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.ui.QuestHint;
import de.aetherion.quests.ui.QuestNote;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.List;

/**
 * Soft tip toward the Surveyor the first time you enter the Shabby Mine
 * after tutorial + mining intro — not on unlock / quest accept.
 * Also backup-unlocks crafting if the player skipped Craftsman.
 */
public final class SurveyorMineHintListener implements Listener, Runnable {

    private static final String HINT_KEY = "surveyor_mine_hint";
    private static final String CRAFTSMAN_GIFT = "craftsman_mining_pick_gift";
    private static final String CRAFTSMAN_SPOKEN = "craftsman_spoken";
    private static final String MINE_CRAFT_BACKUP = "mine_craft_backup";

    private final AetherionQuests plugin;

    public SurveyorMineHintListener(AetherionQuests plugin) {
        this.plugin = plugin;
    }

    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this, 60L, 40L);
    }

    public static void tryHint(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null || plugin.getPlayerQuestStorage() == null) {
            return;
        }
        if (!insideShabbyMine(player)) {
            return;
        }
        tryCraftBackup(player);
        if (Strands.enabled()) {
            // the skill strand owns the arrow in the mine now (strand design 3.3); only the craft backup stays
            return;
        }
        if (hasStampedAny(player)) {
            QuestHint.clearPending(player);
            return;
        }
        if (plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), HINT_KEY)) {
            return;
        }
        // Don't point at Surveyor mid-tutorial — he says so himself.
        if (plugin.getQuestManager() == null
                || !de.aetherion.quests.util.QuestStoryGate.graduated(player, plugin.getQuestManager())) {
            return;
        }
        if (!eligible(player)) {
            return;
        }
        plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), HINT_KEY);
        QuestHint.clearPending(player);
        QuestHint.show(player, "surveyor", "Surveyor · blueprints");
        // the Surveyor stands at Miner's Leap, not down the mine (the mine got deeper in 2026-12: no one should
        // go looking for him on its third level); a note under the compass, never over the hotbar (the standing rule)
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        QuestNote.show(player, BarChrome.Icon.HINT, "§b➥ Surveyor", NamedTextColor.AQUA,
                List.of("§f" + (german ? "am Miner's Leap · Blaupausen" : "at Miner's Leap · blueprints")), 140);
    }

    /**
     * If the player never spoke to Craftsman, unlock Recipe Book + Crafting on first mine entry.
     */
    private static void tryCraftBackup(Player player) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null || plugin.getPlayerQuestStorage() == null) {
            return;
        }
        if (plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), MINE_CRAFT_BACKUP)
                || plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), CRAFTSMAN_GIFT)
                || plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), CRAFTSMAN_SPOKEN)) {
            return;
        }
        if (hasWorkbench(player)) {
            return;
        }
        de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
        if (progress == null) {
            return;
        }
        boolean unlocked = progress.unlock(player, "WORKBENCH", "Workbench + Recipes", "Journal › Workshop › Recipes");
        plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), MINE_CRAFT_BACKUP);
        if (!unlocked) {
            return;
        }
        // no chat lines, nothing over the hotbar (house rule): a note under the compass carries it
        QuestNote.show(player, BarChrome.Icon.STAR, "§6" + de.aetherion.core.api.JournalText.t("Workbench unlocked"),
                NamedTextColor.GOLD, List.of("§f" + de.aetherion.core.api.JournalText.t("Journal › Workshop › Recipes")),
                140);
    }

    private static boolean hasWorkbench(Player player) {
        de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
        return progress != null && progress.hasFlag(player, "WORKBENCH");
    }

    private static boolean eligible(Player player) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getPlayerQuestStorage() != null) {
            if (plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), CRAFTSMAN_GIFT)
                    || plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), CRAFTSMAN_SPOKEN)
                    || plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), MINE_CRAFT_BACKUP)) {
                return true;
            }
        }
        try {
            return de.aetherion.quests.dialog.DialogManager.playerHasItemId(player, "mining_pickaxe")
                    || de.aetherion.quests.dialog.DialogManager.playerHasItemId(player, "mining_pickaxe_2")
                    || de.aetherion.quests.dialog.DialogManager.playerHasItemId(player, "vein_siphon")
                    || hasWorkbench(player);
        } catch (NoClassDefFoundError ignored) {
            return false;
        }
    }

    private static boolean insideShabbyMine(Player player) {
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            if (items == null || items.getAreas() == null) {
                return false;
            }
            return items.getAreas().isType(
                    player.getLocation(),
                    de.aetherion.items.world.AreaType.SHABBY_MINE
            );
        } catch (NoClassDefFoundError ignored) {
            return false;
        }
    }

    private static boolean hasStampedAny(Player player) {
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            if (items == null || items.blueprintUnlocks() == null) {
                return false;
            }
            return items.blueprintUnlocks().hasStampedAny(player);
        } catch (NoClassDefFoundError ignored) {
            return false;
        }
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            tryHint(player);
        }
    }
}
