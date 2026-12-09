package de.aetherion.quests.util;


import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.tutorial.CombatTeach;

import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Set;


/**
 * What is still asked about a player's start.
 *
 * <p>The mainland teaches nothing of its own. Morningbell (the tutorial isle) is the only orientation: whoever stands
 * on any other backend is through it. The old harbour orientation (Act I: Egon's welcome and his ten oak with the
 * Forager, Act II: Miss Ledger, Temper, Lark, Act III: Sergeant Vex's drill and Miss Ledger's stamp) is gone since
 * 2026-12-09 (Robb: "es gibt die quest mit egon nich. die is nicht mehr existent. Das soll raus"): no quest of Egon,
 * no stop, no gate and no line that sends anybody to the pier. Nothing here may ever make a desk on the mainland
 * wait for a lesson again; {@link de.aetherion.quests.listener.GraduateLanding} files Morningbell's lessons for
 * whoever arrives without them (staff who skipped the ferry), so every unlock that reads them is open.
 *
 * <p>Only on the isle itself the question still has two answers: there a player is "done" once the isle has filed
 * its lessons (the ferry casts off), so nothing of the mainland starts under a running lesson.
 */
public final class QuestStoryGate {


    private QuestStoryGate() {
    }

    /**
     * The lessons Morningbell stands for. The isle files them when the ferry casts off; the mainland files them for
     * anyone who arrives without (and never offers them).
     */
    private static final String[] LESSONS = {
            "lesson_manager",
            "lesson_boost",
            CombatTeach.QUEST_ID
    };

    private static final Set<String> LESSON_SET = Set.of(LESSONS);

    /**
     * True for everybody everywhere but on the tutorial isle; there, once the isle has filed its lessons (see the
     * class comment).
     */
    public static boolean tutorialDone(Player player, QuestManager questManager) {
        if (player == null || questManager == null) {
            return false;
        }
        if (!onTutorialIsle()) {
            return true;
        }
        return stamped(player) || allCompleted(player, questManager, LESSONS);
    }

    private static boolean allCompleted(Player player, QuestManager questManager, String[] questIds) {
        for (String id : questIds) {
            Quest quest = questManager.getQuest(id);
            if (quest == null || questManager.getQuestState(player, quest) != QuestState.COMPLETED) {
                return false;
            }
        }
        return true;
    }

    private static volatile long isleAskedAt;
    private static volatile boolean isle;

    /**
     * This backend runs Morningbell's lessons (the Tutorial plugin's role "isle"). Asked from the plugin itself, at
     * most every five seconds: Quests does not link against it, and it enables after Quests.
     */
    public static boolean onTutorialIsle() {
        long now = System.nanoTime();
        if (isleAskedAt != 0L && now - isleAskedAt < 5_000_000_000L) {
            return isle;
        }
        boolean answer = false;
        try {
            org.bukkit.plugin.Plugin tutorial = org.bukkit.Bukkit.getPluginManager().getPlugin("AetherionTutorial");
            if (tutorial != null && tutorial.isEnabled()) {
                answer = "isle".equals(String.valueOf(tutorial.getClass().getMethod("role").invoke(tutorial)));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            answer = false;
        }
        isle = answer;
        isleAskedAt = now == 0L ? 1L : now;
        return answer;
    }

    /** The arrival mark is down ({@code tutorial_graduation}; the landing sets it for everybody who arrives). */
    public static boolean graduated(Player player, QuestManager questManager) {
        return tutorialDone(player, questManager) && stamped(player);
    }

    /** The mark the isle and the landing set. */
    public static final String STAMP = "tutorial_graduation";

    private static boolean stamped(Player player) {
        de.aetherion.quests.AetherionQuests plugin = de.aetherion.quests.AetherionQuests.getInstance();
        return player != null && plugin != null && plugin.getPlayerQuestStorage() != null
                && plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), STAMP);
    }

    /** True when the quest is done, and also when no quest of that id exists (a retired one holds nobody up). */
    public static boolean questCompleted(Player player, QuestManager questManager, String questId) {
        if (player == null || questManager == null || questId == null) {
            return false;
        }
        Quest quest = questManager.getQuest(questId);
        if (quest == null) {
            return true;
        }
        return questManager.getQuestState(player, quest) == QuestState.COMPLETED;
    }

    /** One of Morningbell's lessons (never offered or tracked on the mainland). */
    public static boolean isTutorialQuest(String questId) {
        if (questId == null || questId.isBlank()) {
            return false;
        }
        return LESSON_SET.contains(questId.toLowerCase(Locale.ROOT));
    }

    /** Morningbell's lessons (the dev menu and the landing file exactly these). */
    public static Set<String> tutorialQuestIds() {
        return LESSON_SET;
    }

    public static String[] tutorialDoneQuestIds() {
        return LESSONS.clone();
    }

    /**
     * The quest a desk hands out right now when it differs from its everyday quest: the four skill desks' signature
     * quests. (Sergeant Vex's old drill is not offered on the mainland any more: Morningbell teaches it.)
     */
    public static Quest spineQuestFor(Player player, QuestNPC npc, QuestManager qm) {
        if (player == null || npc == null || qm == null || npc.getId() == null) {
            return null;
        }
        return signatureOffer(player, npc, qm);
    }

    /**
     * The four skill desks offer their signature quest at skill 20 (skill strands, E3, 2026-12-03): the Assayer on Ore
     * Ridge "Edge Work", the Timber Clerk "Grain of Truth", Larder "Blue Ribbon", the Dock Scaler "Wall Mount". Only
     * while the desk's own delivery is neither running nor waiting; a running signature quest is handed in here too.
     */
    public static Quest signatureOffer(Player player, QuestNPC npc, QuestManager qm) {
        String questId;
        de.aetherion.items.skill.AetherSkill.Category category;
        switch (npc.getId().toLowerCase(Locale.ROOT)) {
            case "ore_ledger" -> {
                questId = "signature_crystal";
                category = de.aetherion.items.skill.AetherSkill.Category.MINING;
            }
            case "timber_clerk" -> {
                questId = "signature_heartwood";
                category = de.aetherion.items.skill.AetherSkill.Category.FORAGING;
            }
            case "larder" -> {
                questId = "signature_prize";
                category = de.aetherion.items.skill.AetherSkill.Category.FARMING;
            }
            case "dock_scaler" -> {
                questId = "signature_trophy";
                category = de.aetherion.items.skill.AetherSkill.Category.FISHING;
            }
            default -> {
                return null;
            }
        }
        Quest signature = qm.getQuest(questId);
        if (signature == null) {
            return null;
        }
        QuestState state = qm.getQuestState(player, signature);
        if (state == QuestState.ACTIVE || state == QuestState.READY) {
            return signature;
        }
        if (state == QuestState.COMPLETED) {
            return null;
        }
        Quest own = qm.getQuestForNpc(npc);
        QuestState ownState = own == null ? null : qm.getQuestState(player, own);
        if (ownState == QuestState.ACTIVE || ownState == QuestState.READY) {
            return null;
        }
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            int level = items == null || items.getSkills() == null ? 0 : items.getSkills().skillLevel(player, category);
            return level >= 20 ? signature : null;
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
    }

    /* =========================================================
     * GUIDE (/guide, Discord)
     * ========================================================= */

    /**
     * Plain tips for /guide and Discord: the road the player follows names the next step. Empty when no road is
     * picked (the caller adds its own tips). Items strips the colours.
     */
    public static java.util.List<String> guideTips(Player player) {
        java.util.List<String> tips = new java.util.ArrayList<>();
        if (player == null) {
            return tips;
        }
        QuestManager qm = questManager();
        if (qm == null) {
            return tips;
        }
        try {
            if (de.aetherion.quests.listener.Strands.active(player, qm)
                    && de.aetherion.quests.listener.Strands.pick(player) != de.aetherion.quests.listener.Strands.Pick.NONE) {
                tips.add("§6" + de.aetherion.quests.listener.Strands.name(player, de.aetherion.quests.listener.Strands.pick(player))
                        + " §8· §7" + de.aetherion.quests.listener.Strands.statusLine(player, qm));
                tips.add(LangPack.ui(player, "guide.strand_switch", "Switch road: §fMiss Ledger§7, the Journal, or §f/aquest strand§7."));
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        int level = QuestSkillGate.accountLevel(player);
        if (level > 0 && level < AUTO_PICKUP_LEVEL) {
            tips.add(LangPack.ui(player, "guide.autopickup", "Auto pickup turns on at Level §f5§7 — you're Level §f{0}§7.")
                    .replace("{0}", String.valueOf(level)));
        }
        return tips;
    }

    /** Aetherion Level at which drops start flying to you (Items {@code AutoPickupListener.UNLOCK_LEVEL}). */
    public static final int AUTO_PICKUP_LEVEL = 5;

    /** How ready the player looks for Vex's first fight — cheap, soft check (no locks). */
    public enum CombatReadiness {
        NO_ARMOUR,
        NO_BOOSTER,
        READY
    }

    /**
     * Armour worn (2+ pieces) and a booster lesson behind them. Used only to decide whether Sergeant Vex opens his
     * Borderlands lesson with a gear check.
     */
    public static CombatReadiness combatReadiness(Player player, QuestManager questManager) {
        if (player == null) {
            return CombatReadiness.READY;
        }
        if (CombatTeach.armourPieces(player) < 2) {
            return CombatReadiness.NO_ARMOUR;
        }
        if (questManager != null && !questCompleted(player, questManager, "lesson_boost")) {
            return CombatReadiness.NO_BOOSTER;
        }
        return CombatReadiness.READY;
    }

    private static QuestManager questManager() {
        try {
            de.aetherion.quests.AetherionQuests plugin = de.aetherion.quests.AetherionQuests.getInstance();
            return plugin == null ? null : plugin.getQuestManager();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
