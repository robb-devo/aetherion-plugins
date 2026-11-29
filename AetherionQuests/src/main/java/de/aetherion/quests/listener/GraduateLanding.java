package de.aetherion.quests.listener;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.NpcPresence;
import de.aetherion.quests.ui.QuestHint;
import de.aetherion.quests.util.QuestStoryGate;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.List;

/**
 * The mainland side of Morningbell (mmo-r plan, step 1, 2026-11-29).
 * <ul>
 *   <li>Whoever arrives with the orientation filed (the isle files it when the ferry casts off) is stamped at
 *   once. Nobody walks 500 blocks for paperwork first; Miss Ledger's desk still opens the roads.</li>
 *   <li>Errands the isle made pointless are retired ({@link #RETIRED}); one still running is quietly dropped.</li>
 *   <li>The first mainland goal gets the arrow: the Craftsman at Temper's forge looks at your Mining Pickaxe.</li>
 * </ul>
 * Runs after {@link PlayerJoinListener} has loaded the quest file (20 ticks) and before its trail resume (90 ticks),
 * so a fresh graduate is never pointed at Miss Ledger.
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

    private static final String STAMP = "tutorial_graduation";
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
            if (!plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), STAMP)) {
                plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), STAMP);
                plugin.getLogger().info("[Landing] " + player.getName()
                        + ": orientation filed, stamped on arrival (no paperwork visit to Miss Ledger).");
            }
            pointAtFirstGoal(player);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("[Landing] " + player.getName() + ": " + ex);
        }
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

    /** Until the Craftsman has seen a Mining Pickaxe, the arrow points at him (only where he stands). */
    private void pointAtFirstGoal(Player player) {
        if (QuestStoryGate.questCompleted(player, questManager, "a_simple_craft")
                || questManager.findActiveOrReadyQuest(player) != null
                || QuestHint.pendingNpc(player) != null) {
            return;
        }
        Location craftsman = NpcPresence.locate("craftsman");
        if (craftsman == null || craftsman.getWorld() == null || !craftsman.getWorld().equals(player.getWorld())) {
            return;
        }
        QuestHint.show(player, "craftsman", LangPack.ui(player, "tip.to_craftsman", "Craftsman · Temper's forge"));
    }
}
