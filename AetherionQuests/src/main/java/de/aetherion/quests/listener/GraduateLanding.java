package de.aetherion.quests.listener;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.util.QuestStoryGate;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.List;

/**
 * The mainland side of Morningbell (mmo-r plan, step 1, 2026-11-29).
 * <ul>
 *   <li>Whoever arrives is stamped at once. Nobody walks 500 blocks for paperwork first; Miss Ledger's desk still
 *   opens the roads.</li>
 *   <li>Whoever arrives without Morningbell's lessons on file (staff who skipped the ferry, a wiped account that was
 *   set down on the mainland) gets them filed here, quietly, with the four Journal pages they open. The mainland has
 *   no orientation of its own since 2026-12-09: no desk waits for a lesson, and nobody is sent to Egon's pier.</li>
 *   <li>Errands the isle made pointless are retired ({@link #RETIRED}); one still running is quietly dropped.</li>
 *   <li>The film lands them in the capital: Miss Ledger, a few steps away, welcomes them once and the arrow points at
 *   the next step of the thread ({@link FirstSteps}: Temper for the horse, then Cinder for the hook).</li>
 * </ul>
 * Runs after {@link PlayerJoinListener} has loaded the quest file (20 ticks). On the isle itself nothing happens
 * while a lesson runs ({@link QuestStoryGate#tutorialDone}).
 */
public final class GraduateLanding implements Listener {

    /** Coal and wheat are taught on Morningbell now; cows, cobble and rotten flesh taught nothing. */
    public static final List<String> RETIRED = List.of(
            "forge_coal",
            "first_hunt",
            "farm_hand",
            "gravel_ambition",
            "sidewalk_survey"
    );

    private static final String STAMP = QuestStoryGate.STAMP;
    /** The Journal pages Morningbell opens (its Director unlocks the same four). */
    private static final String[] PAGES = {"WORKBENCH", "ANVIL", "PETS", "SKILLS"};
    private static final long SETTLE_TICKS = 60L;

    private final AetherionQuests plugin;
    private final QuestManager questManager;
    private final java.util.Map<java.util.UUID, Integer> waits = new java.util.concurrent.ConcurrentHashMap<>();

    public GraduateLanding(AetherionQuests plugin, QuestManager questManager) {
        this.plugin = plugin;
        this.questManager = questManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> settle(player), SETTLE_TICKS);
    }

    private void settle(Player player) {
        if (player == null || !player.isOnline() || questManager == null || plugin.getPlayerQuestStorage() == null) {
            if (player != null) {
                waits.remove(player.getUniqueId());
            }
            return;
        }
        // the arrival film runs (the player is the camera): the arrow waits until it is over
        if (player.getGameMode() == org.bukkit.GameMode.SPECTATOR && waits.merge(player.getUniqueId(), 1, Integer::sum) <= 20) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> settle(player), 40L);
            return;
        }
        waits.remove(player.getUniqueId());
        try {
            dropRetired(player);
            if (!QuestStoryGate.tutorialDone(player, questManager)) {
                return;
            }
            if (QuestStoryGate.onTutorialIsle()) {
                // the isle files and lands its own graduates
                return;
            }
            int filed = fileLessons(player);
            if (!plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), STAMP)) {
                plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), STAMP);
                plugin.getLogger().info("[Landing] " + player.getName() + ": stamped on arrival"
                        + (filed > 0 ? ", " + filed + " of Morningbell's lessons filed here (arrived without them)." : "."));
            } else if (filed > 0) {
                plugin.getLogger().info("[Landing] " + player.getName() + ": " + filed
                        + " of Morningbell's lessons filed here (arrived without them).");
            }
            FirstSteps.land(player, questManager);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("[Landing] " + player.getName() + ": " + ex);
        }
    }

    /**
     * Morningbell's lessons on file for a player who arrived without them, and the Journal pages they open. Quiet:
     * no reward, no fanfare, no line. Returns how many were newly filed.
     */
    private int fileLessons(Player player) {
        int filed = 0;
        for (String id : QuestStoryGate.tutorialDoneQuestIds()) {
            Quest quest = questManager.getQuest(id);
            if (quest == null || questManager.getQuestState(player, quest) == QuestState.COMPLETED) {
                continue;
            }
            plugin.getPlayerQuestStorage().saveQuest(player.getUniqueId(), id, QuestState.COMPLETED);
            filed++;
        }
        if (filed > 0) {
            // the manager reads the file again on its next question
            questManager.forgetPlayer(player.getUniqueId());
        }
        try {
            de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
            if (progress != null) {
                for (String page : PAGES) {
                    if (!progress.hasFlag(player, page)) {
                        progress.unlockSilent(player, page);
                    }
                }
            }
        } catch (RuntimeException | LinkageError ex) {
            plugin.getLogger().warning("[Landing] " + player.getName() + ": Journal pages not opened: " + ex);
        }
        return filed;
    }

    private void dropRetired(Player player) {
        for (String id : RETIRED) {
            Quest quest = questManager.getQuest(id);
            if (quest == null) {
                continue;
            }
            QuestState state = questManager.getQuestState(player, quest);
            if (state == QuestState.ACTIVE || state == QuestState.READY) {
                questManager.abandonQuest(player, quest);
                plugin.getLogger().info("[Landing] " + player.getName() + ": retired errand " + id + " dropped.");
            }
        }
    }

}
