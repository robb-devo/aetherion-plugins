package de.aetherion.quests.ui;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Objective;
import de.aetherion.quests.model.ObjectiveType;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/**
 * Where a quest belongs, so the HUD shows only quests of the place the player is in (Robb, 2026-12-17: "ne quest,
 * aus nem server oder bereich, der da so nichts mit zutun hat, wird ausgeblendet" — in the Deep, the Lullveins and
 * on every other server).
 *
 * <p>A quest belongs to the player's world when one of its anchors stands in that world: the NPC that gives it, the
 * NPC it goes back to, a TALK objective's NPC, its waypoint, the Exile road's step, or a world named for it in
 * {@code quest-places.<quest id>} (config, a list of world names). Quest NPCs are registered in code on every
 * backend, but only placed (npcs.yml, a living body) where they stand, so an anchor that is not placed here counts
 * as elsewhere. A quest with no anchor at all (a quest from the editor without an NPC) is everywhere.
 *
 * <p>The world, not the server: the Lullveins, the Undercroft, the Deep's floors, the Exile and Morningbell are all
 * worlds of their own, while the main island's isles lie in its one world (their quests stay visible on the whole
 * island). The soft hint ({@link QuestHint}) has hidden itself in another world since 2026-12-03.
 */
public final class QuestPlace {

    private QuestPlace() {
    }

    /** True when {@code quest} belongs where {@code player} stands now. */
    public static boolean here(Player player, Quest quest) {
        if (player == null || quest == null) {
            return false;
        }
        World world = player.getWorld();
        String worldName = world == null ? "" : world.getName();
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null) {
            List<String> extra = plugin.getConfig().getStringList("quest-places." + quest.getId().toLowerCase(Locale.ROOT));
            for (String name : extra) {
                if (name != null && name.equalsIgnoreCase(worldName)) {
                    return true;
                }
            }
        }
        QuestCompass compass = plugin == null ? null : plugin.getQuestCompass();
        boolean anchored = false;

        QuestNPC giver = QuestNPCRegistry.findForQuest(quest);
        if (giver != null) {
            anchored = true;
            if (in(world, at(compass, giver))) {
                return true;
            }
        }
        if (quest.hasTurnInNpc()) {
            QuestNPC turnIn = QuestNPCRegistry.getNPC(quest.getTurnInNpcId());
            if (turnIn != null) {
                anchored = true;
                if (in(world, at(compass, turnIn))) {
                    return true;
                }
            }
        }
        for (Objective objective : quest.getObjectives()) {
            if (objective == null || objective.getType() != ObjectiveType.TALK || objective.getTarget() == null) {
                continue;
            }
            QuestNPC target = QuestNPCRegistry.getNPC(objective.getTarget());
            if (target != null) {
                anchored = true;
                if (in(world, at(compass, target))) {
                    return true;
                }
            }
        }
        if (quest.hasWaypoint()) {
            anchored = true;
            if (quest.getTargetWorld() != null && quest.getTargetWorld().equalsIgnoreCase(worldName)) {
                return true;
            }
        }
        QuestManager manager = plugin == null ? null : plugin.getQuestManager();
        if (manager != null) {
            try {
                Location exile = de.aetherion.quests.story.ExileRoad.target(player, manager, quest);
                if (exile != null) {
                    anchored = true;
                    if (in(world, exile)) {
                        return true;
                    }
                }
            } catch (LinkageError | RuntimeException ignored) {
                // an older Items or Core jar: the anchors above decide
            }
        }
        return !anchored;
    }

    /**
     * The quest the HUD shows here: the tracked one when it belongs here, else the first active or finished-but-not-
     * handed-in quest that does; null when none does. The compass, the radar and the card all follow this one.
     */
    public static Quest shown(Player player, QuestManager manager) {
        if (player == null || manager == null) {
            return null;
        }
        Quest tracked = manager.getTrackedQuest(player);
        if (tracked != null && here(player, tracked)) {
            return tracked;
        }
        Quest ready = null;
        for (Quest quest : manager.getQuests()) {
            if (quest == null || quest == tracked) {
                continue;
            }
            QuestState state = manager.getQuestState(player, quest);
            if ((state == QuestState.ACTIVE || state == QuestState.READY) && here(player, quest)) {
                if (state == QuestState.ACTIVE) {
                    return quest;
                }
                if (ready == null) {
                    ready = quest;
                }
            }
        }
        return ready;
    }

    /** Active or ready quests that do not belong where the player stands. */
    public static int elsewhere(Player player, QuestManager manager) {
        if (player == null || manager == null) {
            return 0;
        }
        int out = 0;
        for (Quest quest : manager.getQuests()) {
            if (quest == null) {
                continue;
            }
            QuestState state = manager.getQuestState(player, quest);
            if ((state == QuestState.ACTIVE || state == QuestState.READY) && !here(player, quest)) {
                out++;
            }
        }
        return out;
    }

    /**
     * The active or ready quests of other places, the one to name first: the tracked one, then those ready to hand
     * in, then the rest in the catalog's order.
     */
    public static List<Quest> away(Player player, QuestManager manager) {
        if (player == null || manager == null) {
            return List.of();
        }
        Quest tracked = manager.getTrackedQuest(player);
        List<Quest> first = new java.util.ArrayList<>();
        List<Quest> ready = new java.util.ArrayList<>();
        List<Quest> rest = new java.util.ArrayList<>();
        for (Quest quest : manager.getQuests()) {
            if (quest == null) {
                continue;
            }
            QuestState state = manager.getQuestState(player, quest);
            if ((state != QuestState.ACTIVE && state != QuestState.READY) || here(player, quest)) {
                continue;
            }
            if (quest == tracked) {
                first.add(quest);
            } else if (state == QuestState.READY) {
                ready.add(quest);
            } else {
                rest.add(quest);
            }
        }
        first.addAll(ready);
        first.addAll(rest);
        return first;
    }

    private static Location at(QuestCompass compass, QuestNPC npc) {
        if (npc == null) {
            return null;
        }
        if (compass != null) {
            return compass.locationOf(npc);
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        return plugin == null || plugin.getNpcDataStorage() == null ? null
                : plugin.getNpcDataStorage().getSavedLocation(npc.getId());
    }

    private static boolean in(World world, Location at) {
        return world != null && at != null && at.getWorld() != null && at.getWorld().getName().equals(world.getName());
    }
}
