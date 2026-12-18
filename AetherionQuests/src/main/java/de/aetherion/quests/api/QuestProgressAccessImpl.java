package de.aetherion.quests.api;

import de.aetherion.core.api.QuestNpcInfo;
import de.aetherion.core.api.QuestProgressAccess;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.bridge.QuestProgressBridge;
import de.aetherion.quests.listener.ExploreChestListener;
import de.aetherion.quests.listener.MerchantChestListener;
import de.aetherion.quests.listener.NpcAnchorListener;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.ui.QuestProgressDisplay;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Typed Quests surface. Delegates to existing bridge/display/registry methods.
 */
public final class QuestProgressAccessImpl implements QuestProgressAccess {

    private final AetherionQuests plugin;

    public QuestProgressAccessImpl(AetherionQuests plugin) {
        this.plugin = plugin;
    }

    @Override
    public void noteBroken(Player player, Material material, int amount) {
        QuestProgressBridge.noteBroken(player, material, amount);
    }

    @Override
    public void noteCollected(Player player, Material material, int amount) {
        QuestProgressBridge.noteCollected(player, material, amount);
    }

    @Override
    public void noteInventoryGain(Player player) {
        QuestProgressBridge.noteInventoryGain(player);
    }

    @Override
    public void noteUsed(Player player, String target) {
        QuestProgressBridge.noteUsed(player, target);
    }

    @Override
    public void noteCrafted(Player player, String target, int amount) {
        QuestProgressBridge.noteCrafted(player, target, amount);
    }

    @Override
    public boolean isQuestActive(Player player, String questId) {
        return QuestProgressBridge.isQuestActive(player, questId);
    }

    @Override
    public boolean isQuestCompleted(Player player, String questId) {
        if (ORIENTATION.equalsIgnoreCase(questId)) {
            return orientationFiled(player);
        }
        if (questId != null && questId.startsWith(MARK)) {
            // a milestone of the main world's threads (the horse, the hook) that is a mark, not a quest
            return de.aetherion.quests.listener.MountChain.flag(player, questId.substring(MARK.length()));
        }
        return QuestProgressBridge.isQuestCompleted(player, questId);
    }

    /**
     * Pseudo quest id {@value #ORIENTATION}: true once Miss Ledger has stamped orientation shut (or the player is
     * clearly past it — the dev skip, or Vex's post-tutorial lesson filed). Other plugins (Hub Origin) use it to
     * stay quiet while the harbour funnel owns the screen.
     */
    public static final String ORIENTATION = "orientation";

    /**
     * Prefix for a milestone mark instead of a quest id ({@code "mark:stable_first_mount"}): the threads of the
     * main world (MountChain, HookChain) stamp marks, and the Journal's path reads them through this.
     */
    public static final String MARK = "mark:";

    private boolean orientationFiled(Player player) {
        if (player == null || plugin == null) {
            return false;
        }
        if (plugin.getPlayerQuestStorage() != null
                && plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), "tutorial_graduation")) {
            return true;
        }
        return QuestProgressBridge.isQuestCompleted(player, "lesson_steel");
    }

    @Override
    public boolean shouldGuidePetsEquip(Player player) {
        return QuestProgressBridge.shouldGuidePetsEquip(player);
    }

    @Override
    public boolean canChopTrees(Player player) {
        return QuestProgressBridge.canChopTrees(player);
    }

    @Override
    public void suppress(Player player) {
        QuestProgressDisplay.suppress(player);
    }

    @Override
    public void unsuppress(Player player) {
        QuestProgressDisplay.unsuppress(player);
    }

    @Override
    public void unsuppress(UUID playerId) {
        QuestProgressDisplay.unsuppress(playerId);
    }

    @Override
    public void flushPlayer(Player player) {
        if (player == null || plugin == null || plugin.getPlayerQuestStorage() == null) {
            return;
        }
        plugin.getPlayerQuestStorage().flushPlayer(player.getUniqueId());
    }

    @Override
    public void reloadPlayer(UUID playerId) {
        if (playerId == null || plugin == null || plugin.getPlayerQuestStorage() == null) {
            return;
        }
        plugin.getPlayerQuestStorage().discard(playerId);
        if (plugin.getQuestManager() != null) {
            plugin.getQuestManager().forgetPlayer(playerId);
        }
    }

    @Override
    public List<QuestNpcInfo> npcs() {
        List<QuestNpcInfo> out = new ArrayList<>();
        Map<String, QuestNPC> all = QuestNPCRegistry.getAll();
        if (all == null || all.isEmpty()) {
            return out;
        }
        for (QuestNPC npc : all.values()) {
            if (npc == null) {
                continue;
            }
            String id = npc.getId();
            ItemStack icon = NpcAnchorListener.create(id);
            UUID entityId = npc.getEntityId();
            out.add(new QuestNpcInfo(
                    id,
                    npc.getName(),
                    npc.getQuestId(),
                    npc.getType() == null ? null : npc.getType().toString(),
                    entityId == null ? null : entityId.toString(),
                    icon
            ));
        }
        return out;
    }

    @Override
    public ItemStack merchantChest() {
        return MerchantChestListener.create();
    }

    @Override
    public ItemStack exploreChest(String kind) {
        return ExploreChestListener.create(kind);
    }

    @Override
    public String despawnNpc(Entity entity) {
        if (entity == null || plugin == null) {
            return null;
        }
        String npcId = entity.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "quest_npc"),
                PersistentDataType.STRING
        );
        if (npcId == null || npcId.isBlank()) {
            npcId = entity.getPersistentDataContainer().get(
                    new NamespacedKey(plugin, "quest_npc_name"),
                    PersistentDataType.STRING
            );
        }
        if (npcId == null || npcId.isBlank()) {
            npcId = entity.getPersistentDataContainer().get(
                    new NamespacedKey(plugin, "quest_marker_npc"),
                    PersistentDataType.STRING
            );
        }
        if (npcId == null || npcId.isBlank()) {
            QuestNPC byEntity = QuestNPCRegistry.getNPCByEntityId(entity.getUniqueId().toString());
            if (byEntity != null) {
                npcId = byEntity.getId();
            }
        }
        if (npcId == null || npcId.isBlank()) {
            return null;
        }
        String name = npcId;
        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
        if (npc != null) {
            name = npc.getName();
        }
        if (!plugin.despawnQuestNpc(npcId)) {
            return null;
        }
        return name;
    }

    @Override
    public List<JournalQuest> journalQuests(Player player) {
        de.aetherion.quests.manager.QuestManager manager = plugin == null ? null : plugin.getQuestManager();
        if (manager == null || player == null) {
            return List.of();
        }
        String trackedId = manager.getTrackedQuestId(player);
        de.aetherion.quests.ui.QuestCompass compass = plugin.getQuestCompass();
        de.aetherion.quests.model.Quest shown = compass == null ? null : compass.shownQuest(player);
        List<JournalQuest> out = new ArrayList<>();
        for (de.aetherion.quests.model.Quest quest : manager.getQuests()) {
            if (quest == null || quest.getId() == null) {
                continue;
            }
            de.aetherion.quests.model.QuestState state = manager.getQuestState(player, quest);
            if (state != de.aetherion.quests.model.QuestState.ACTIVE
                    && state != de.aetherion.quests.model.QuestState.READY) {
                continue;
            }
            boolean tracked = quest.getId().equals(trackedId);
            boolean ready = state == de.aetherion.quests.model.QuestState.READY;
            // Where it points: the compass follows the tracked quest; a finished one goes back to its turn-in NPC.
            String where = null;
            org.bukkit.Location target = null;
            if (compass != null && quest == shown) {
                target = compass.targetLocation(player);
                String name = compass.targetName(player);
                where = name == null || name.isBlank() ? null : name;
            } else if (ready) {
                QuestNPC npc = quest.hasTurnInNpc() ? QuestNPCRegistry.getNPC(quest.getTurnInNpcId()) : null;
                if (npc == null) {
                    npc = QuestNPCRegistry.findForQuest(quest);
                }
                if (npc != null) {
                    where = npc.getName();
                    target = compass == null ? null : compass.locationOf(npc);
                }
            }
            // A quest of another place says which (2026-12-18, Robb: "jemand Neues würde keine Ahnung haben"): whom
            // to see there and the area, "Sentry of the Iron Ring · the Exile".
            if (quest != shown && !de.aetherion.quests.ui.QuestPlace.here(player, quest)) {
                String area = de.aetherion.quests.ui.QuestLog.area(player, quest.getId());
                where = where == null || where.isBlank() ? area : where + " · " + area;
                target = null;
            }
            // The story ("Das Schlaflied") is optional: its quests carry a star and say so (Soll-Bild §5).
            boolean story = quest.getId().startsWith("lullaby_");
            boolean german = de.aetherion.quests.lang.LangPack.german(player);
            String title = de.aetherion.quests.lang.LangPack.questTitle(player, quest.getId(), quest.getTitle());
            String detail = de.aetherion.quests.lang.LangPack.questDescription(player, quest.getId(), quest.getDescription());
            JournalQuest line = new JournalQuest(
                    quest.getId(),
                    story ? "✦ " + title : title,
                    story ? (german ? "Story, freiwillig. " : "Story, optional. ") + detail : detail,
                    ready,
                    tracked,
                    de.aetherion.core.api.JournalText.t(QuestProgressDisplay.step(player, manager, quest).line()),
                    where,
                    target);
            if (tracked) {
                out.add(0, line);
            } else {
                out.add(line);
            }
        }
        // The first horse is a thread, not a quest (2026-11-30, Robb: Temper's tips "markieren wir dann einfach im
        // journal"): its step, where that is and Temper's advice as one more line; first while no quest is tracked.
        try {
            boolean anyTracked = !out.isEmpty() && out.get(0).tracked();
            JournalQuest thread = de.aetherion.quests.listener.MountChain.journalLine(player, manager, !anyTracked);
            if (thread == null) {
                // after the horse: the skill strand's step (2026-12-03), under a tracked quest so its tips stay seen
                thread = de.aetherion.quests.listener.Strands.journalLine(player, manager, !anyTracked);
            }
            if (thread != null) {
                if (anyTracked) {
                    out.add(1, thread);
                } else {
                    out.add(0, thread);
                }
            }
        } catch (RuntimeException ignored) {
            // the Journal shows the quests without it
        }
        return out;
    }

    @Override
    public void openQuestLog(Player player) {
        de.aetherion.quests.ui.QuestLog log = plugin == null ? null : plugin.getQuestLog();
        if (log != null && player != null) {
            log.open(player);
        }
    }

    @Override
    public JournalCall journalCall(Player player) {
        de.aetherion.quests.manager.QuestManager manager = plugin == null ? null : plugin.getQuestManager();
        if (manager == null || player == null) {
            return null;
        }
        try {
            JournalCall horse = de.aetherion.quests.listener.MountChain.journalCall(player, manager);
            return horse != null ? horse : de.aetherion.quests.listener.Strands.journalCall(player, manager);
        } catch (RuntimeException | LinkageError ex) {
            return null;
        }
    }

    @Override
    public StrandTile strandTile(Player player) {
        de.aetherion.quests.manager.QuestManager manager = plugin == null ? null : plugin.getQuestManager();
        if (manager == null || player == null) {
            return null;
        }
        try {
            return de.aetherion.quests.listener.Strands.strandTile(player, manager);
        } catch (RuntimeException | LinkageError ex) {
            return null;
        }
    }

    @Override
    public void openStrandChooser(Player player) {
        if (player != null) {
            de.aetherion.quests.listener.Strands.sendChooser(player, true);
        }
    }

    @Override
    public boolean hasMark(Player player, String key) {
        return key != null && de.aetherion.quests.listener.MountChain.flag(player, key);
    }

    /**
     * Where the active quest points this player; with no quest, where the soft hint points (2026-11-30, Robb: "Gern
     * auch den kompass nutzen ... objectives da schon gern oben auch in dem radar"): the radar draws it either way.
     */
    @Override
    public org.bukkit.Location questTarget(Player player) {
        de.aetherion.quests.ui.QuestCompass compass = plugin.getQuestCompass();
        if (compass == null || player == null) {
            return null;
        }
        // an island errand taken up after the quest leads the radar as it leads the arrows (round islelife)
        org.bukkit.Location errand = de.aetherion.quests.isle.IsleErrands.leadTarget(player);
        if (errand != null) {
            de.aetherion.quests.ui.TargetDebug.note(player, "radar", "errand", errand);
            return errand;
        }
        org.bukkit.Location quest = compass.targetLocation(player);
        if (quest != null) {
            de.aetherion.quests.ui.TargetDebug.note(player, "radar", "quest", quest);
            return quest;
        }
        try {
            org.bukkit.Location hint = de.aetherion.quests.ui.QuestHint.shownTarget(player);
            de.aetherion.quests.ui.TargetDebug.note(player, "radar", "hint", hint);
            return hint;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** Saved NPC spots, re-read every 2s: the radar asks several times a second per player. */
    private java.util.List<org.bukkit.Location> npcSpots = java.util.List.of();
    private long npcSpotsTick = Long.MIN_VALUE;

    @Override
    public java.util.List<org.bukkit.Location> npcsNear(Player player, double radius) {
        if (player == null) {
            return java.util.List.of();
        }
        long now = org.bukkit.Bukkit.getCurrentTick();
        if (now - npcSpotsTick >= 40L) {
            npcSpotsTick = now;
            de.aetherion.quests.ui.QuestCompass compass = plugin.getQuestCompass();
            java.util.List<org.bukkit.Location> spots = new java.util.ArrayList<>();
            if (compass != null) {
                for (de.aetherion.quests.npc.QuestNPC npc : de.aetherion.quests.npc.QuestNPCRegistry.getAll().values()) {
                    org.bukkit.Location at = compass.locationOf(npc);
                    if (at != null && at.getWorld() != null) {
                        spots.add(at);
                    }
                }
            }
            npcSpots = spots;
        }
        org.bukkit.Location here = player.getLocation();
        double r2 = radius * radius;
        java.util.List<org.bukkit.Location> out = new java.util.ArrayList<>();
        for (org.bukkit.Location at : npcSpots) {
            if (at.getWorld() == here.getWorld() && at.distanceSquared(here) <= r2) {
                out.add(at);
            }
        }
        return out;
    }
}
