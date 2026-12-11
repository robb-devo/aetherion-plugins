package de.aetherion.quests.listener;

import de.aetherion.bossengine.event.BossDeathEvent;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Boss hunts complete from BossEngine's death event: some bosses (Pathwarden among them) end without a vanilla death
 * the quest listener could see, so Closed Road never finished. Everyone who hit the boss and its killer get the
 * kill, once (see {@link QuestObjectiveListener#creditBossKill}).
 * <p>
 * Registered only when BossEngine is loaded (soft dependency).
 */
public final class BossKillCredit implements Listener {

    private final QuestObjectiveListener objectives;

    public BossKillCredit(QuestObjectiveListener objectives) {
        this.objectives = objectives;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBossDeath(BossDeathEvent event) {
        if (event.getInstance() == null || event.getInstance().getTemplate() == null) {
            return;
        }
        String bossId = event.getInstance().getTemplate().getId();
        if (bossId == null) {
            return;
        }
        // A-54: the finale's spoils read "first win" before the loop below sets the story flag.
        Location spawn = event.getInstance().getSpawnLocation();
        de.aetherion.quests.story.FinaleSpoils.onBossDeath(bossId, spawn == null ? null : spawn.getWorld(),
                event.getKiller(), event.getDamageMap().keySet());
        // Credit goes to those who fought (2026-12-09, combat plan: "Gutschrift nur aus der Schadensliste"): the
        // killer and everyone in the damage list. Standing within 128 blocks no longer counts; a bystander took the
        // Exile's ticket off a Pathwarden he never touched.
        Set<Player> credited = new LinkedHashSet<>();
        if (event.getKiller() != null) {
            credited.add(event.getKiller());
        }
        for (UUID id : event.getDamageMap().keySet()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                credited.add(player);
            }
        }
        boolean rite = isRiteBoss(bossId);
        for (Player player : credited) {
            objectives.creditBossKill(player, bossId);
            de.aetherion.quests.story.StoryState.onBossKill(player, bossId);
            de.aetherion.quests.story.ExileRoad.onBossKill(player, bossId);
            if (rite) {
                // "Border Rites" is paid on the win, not on lighting the altar (the Warden: "beat it once")
                de.aetherion.quests.bridge.QuestProgressBridge.noteUsed(player, "BORDERLANDS_RITE");
            }
        }
        // A-53: the four exile bosses leave an Echo with everyone who fought (not with bystanders).
        de.aetherion.quests.story.ExileBrewer.onBossDeath(bossId, event.getKiller(), event.getDamageMap().keySet());
    }

    private static boolean isRiteBoss(String bossId) {
        for (String id : Strands.RITE_BOSSES) {
            if (id.equalsIgnoreCase(bossId)) {
                return true;
            }
        }
        return false;
    }
}
