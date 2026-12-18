package de.aetherion.quests.ui;


import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BarSync;
import de.aetherion.core.api.HudTop;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Objective;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;


public class QuestProgressDisplay {


    /** The quest card: the mission, with its step and the arrow, while the quest leads here. */
    private static final Map<UUID, BossBar> bars = new HashMap<>();
    /** The card of a quest of another place, shown only while nothing here runs. */
    private static final Map<UUID, BossBar> awayBars = new HashMap<>();
    /** A row of the card is at most this wide (vanilla font px): it is the one card, the mission's text width. */
    private static final int ROW_PX = 164;
    private static final Map<UUID, BukkitTask> progressTasks = new HashMap<>();
    private static final Set<UUID> suppressed = ConcurrentHashMap.newKeySet();



    public static void suppress(Player player) {
        if (player == null) {
            return;
        }
        suppressed.add(player.getUniqueId());
        hideAllOf(player);
    }

    private static void hideAllOf(Player player) {
        for (Map<UUID, BossBar> map : List.of(bars, awayBars)) {
            BossBar bar = map.get(player.getUniqueId());
            if (bar != null) {
                HudTop.hide(player, bar);
            }
        }
    }


    public static void unsuppress(Player player) {
        if (player == null) {
            return;
        }
        if (!suppressed.remove(player.getUniqueId())) {
            return;
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getQuestManager() != null) {
            showProgress(player, plugin.getQuestManager());
        }
    }

    public static void unsuppress(UUID playerId) {
        if (playerId == null) {
            return;
        }
        if (!suppressed.remove(playerId)) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            return;
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getQuestManager() != null) {
            showProgress(player, plugin.getQuestManager());
        }
    }


    public static void showProgress(Player player, QuestManager questManager) {

        if (player == null || questManager == null) {
            return;
        }

        if (suppressed.contains(player.getUniqueId())) {
            hideAllOf(player);
            return;
        }

        // One quest on screen, that's it (2026-12-18, Robb after the live round: "einfach 1 quest und thats it. max 1
        // hint ... nicht SO überladen"). The one card is what the arrow, the compass and the ground arrows lead to:
        // the quest of this place (QuestPlace), unless an island errand was taken up after it (then the errand's
        // card is the one). Nothing else of the quest list stands top right: switching happens in the quest log
        // (Journal › Journey › Quest log). Only when nothing here runs does a quest of another place show, in full:
        // its name, whom to see, where.
        // In the Deep (Robb 2026-12-18 11:01: "faltet die sich hier im dungeon hub zusammen ... im dungeon ... komplett
        // weg"): inside a run no quest card at all, the run's card owns the corner; in the Undercroft one small line.
        Calm calm = calm(player.getWorld() == null ? "" : player.getWorld().getName());
        if (calm == Calm.HIDE) {
            drop(bars, player);
            drop(awayBars, player);
            return;
        }
        Quest quest = QuestPlace.shown(player, questManager);
        boolean errandLeads = false;
        try {
            errandLeads = de.aetherion.quests.isle.IsleErrands.leads(player);
        } catch (LinkageError | RuntimeException ignored) {
            // no errands: the quest leads
        }

        if (quest != null && !errandLeads) {
            drop(awayBars, player);
            BossBar bar = getOrCreateBar(bars, player, HudTop.Tier.PROGRESS, 0);
            BarSync.style(bar, BarStyle.SOLID);
            BarSync.visible(bar, true);
            Step step = step(player, questManager, quest);
            String title = de.aetherion.quests.lang.LangPack.questTitle(player, quest.getId(), quest.getTitle());
            String line = step.line().isEmpty() ? "§f" + title : "§f" + title + " §8• " + step.line();
            paint(player, bar, line, step.progress(), step.color());
            return;
        }
        drop(bars, player);
        List<Quest> away = errandLeads || quest != null ? List.of() : QuestPlace.away(player, questManager);
        if (away.isEmpty()) {
            drop(awayBars, player);
            return;
        }
        // folded: a calm status line (never the gilded mission card), else the one card in full
        BossBar card = getOrCreateBar(awayBars, player, calm == Calm.FOLD ? HudTop.Tier.STATUS : HudTop.Tier.HINT, 0);
        BarSync.style(card, BarStyle.SOLID);
        BarSync.visible(card, true);
        BarSync.title(card, BarChrome.legacy(BarChrome.Family.QUEST, BarChrome.Icon.HINT_AWAY,
                de.aetherion.core.api.JournalText.t(calm == Calm.FOLD ? foldedText(player, questManager, away.get(0))
                        : awayText(player, questManager, away))));
        BarSync.progress(card, 0.0);
        BarSync.color(card, BarColor.WHITE);
    }

    /**
     * The card for quests of another place: the one to name (the tracked one, else one ready to hand in, else the
     * first), whom to see (a quest ready to hand in) or its step, and where it waits. Only that one: the rest are in
     * the quest log.
     */
    static String awayText(Player player, QuestManager questManager, List<Quest> away) {
        Quest pick = away.get(0);
        boolean ready = questManager.getQuestState(player, pick) == QuestState.READY;
        String title = strip(de.aetherion.quests.lang.LangPack.questTitle(player, pick.getId(), pick.getTitle()));
        List<String> rows = new ArrayList<>();
        rows.add((ready ? "§a✔ §f" : "§f") + title);
        if (ready) {
            String who = turnInName(pick);
            String full = "§7" + de.aetherion.quests.lang.LangPack.progress(player, "hand_in", "Hand in:") + " §f" + who;
            rows.add(width(full) <= ROW_PX ? full : "§7➜ §f" + who);
        } else {
            String step = step(player, questManager, pick).line();
            if (step != null && !step.isBlank()) {
                rows.add("§7" + strip(step));
            }
        }
        String where = de.aetherion.quests.lang.LangPack.progress(player, "where", "Where:") + " §f"
                + QuestLog.area(player, pick.getId());
        rows.add("§7" + where);
        return String.join(" §8¦ ", rows);
    }

    /** How loud the quest card may be in a world. */
    enum Calm {
        NORMAL, FOLD, HIDE
    }

    /**
     * {@code quest-card.hide-worlds} (default: the Deep's run worlds, {@code aedun_*}, and the floor servers' world
     * {@code deep}) shows no quest card; {@code quest-card.fold-worlds} (default: the Undercroft) folds it to one line.
     * A name ending in {@code *} is a prefix.
     */
    static Calm calm(String world) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        List<String> hide = List.of("deep", "aedun_*");
        List<String> fold = List.of("deep_undercroft");
        if (plugin != null && plugin.getConfig() != null) {
            if (plugin.getConfig().isList("quest-card.hide-worlds")) {
                hide = plugin.getConfig().getStringList("quest-card.hide-worlds");
            }
            if (plugin.getConfig().isList("quest-card.fold-worlds")) {
                fold = plugin.getConfig().getStringList("quest-card.fold-worlds");
            }
        }
        return calm(world, hide, fold);
    }

    static Calm calm(String world, List<String> hide, List<String> fold) {
        if (matches(world, hide)) {
            return Calm.HIDE;
        }
        return matches(world, fold) ? Calm.FOLD : Calm.NORMAL;
    }

    private static boolean matches(String world, List<String> names) {
        if (world == null || names == null) {
            return false;
        }
        String w = world.toLowerCase(java.util.Locale.ROOT);
        for (String name : names) {
            if (name == null || name.isBlank()) {
                continue;
            }
            String n = name.trim().toLowerCase(java.util.Locale.ROOT);
            if (n.endsWith("*") ? w.startsWith(n.substring(0, n.length() - 1)) : w.equals(n)) {
                return true;
            }
        }
        return false;
    }

    /** The quest of another place folded to one small line: its title (a tick once it is ready), nothing else. */
    static String foldedText(Player player, QuestManager questManager, Quest quest) {
        boolean ready = questManager.getQuestState(player, quest) == QuestState.READY;
        String title = strip(de.aetherion.quests.lang.LangPack.questTitle(player, quest.getId(), quest.getTitle()));
        return (ready ? "§a✔ §7" : "§7") + title;
    }

    private static int width(String legacy) {
        try {
            int w = de.aetherion.core.api.TextWidth.legacy(legacy);
            return w < 0 ? legacy.length() * 6 : w;
        } catch (LinkageError | RuntimeException ex) {
            return legacy.length() * 6;
        }
    }

    private static String strip(String text) {
        return text == null ? "" : text.replaceAll("§.", "").trim();
    }

    private static void drop(Map<UUID, BossBar> map, Player player) {
        BossBar bar = map.remove(player.getUniqueId());
        if (bar != null) {
            HudTop.hideAll(bar);
            bar.removeAll();
        }
    }

    /** What the quest bar shows after the title, how full the bar is and its colour. */
    public record Step(String line, double progress, BarColor color) {
    }

    /**
     * The step {@code quest} is on for {@code player}, exactly as the quest bar shows it: objectives with their
     * counts, "Return to …" once it is ready, the guided specials' own steps. Also read by the Aether Journal.
     */
    public static Step step(Player player, QuestManager questManager, Quest quest) {

        QuestState state = questManager.getQuestState(player, quest);

        if (state == QuestState.READY) {
            String npcName = turnInName(quest);
            String ret = de.aetherion.quests.lang.LangPack.progress(player, "return_to", "Return to {0}");
            try {
                ret = java.text.MessageFormat.format(ret, npcName);
            } catch (IllegalArgumentException ignored) {
                ret = "Return to " + npcName;
            }
            return new Step("§a" + ret, 1.0, BarColor.GREEN);
        }

        // Pocket Zoo: show one step at a time (catch → talk to Lark → equip).
        if ("pocket_zoo".equalsIgnoreCase(quest.getId())) {
            return pocketZooStep(player, questManager, quest);
        }

        // The Exile's bosses: the step of the red thread (keeper, door, circle, site; ExileRoad).
        try {
            de.aetherion.quests.story.ExileRoad.Step exile = de.aetherion.quests.story.ExileRoad.step(player, questManager, quest);
            if (exile != null) {
                return new Step(exile.line(), exile.progress(), exile.color());
            }
        } catch (LinkageError | RuntimeException ignored) {
            // an older Items or Core jar: the plain objective
        }

        // Border Rites: vial first → altar arrow + spawn prompt.
        if ("border_rites".equalsIgnoreCase(quest.getId())) {
            return borderRitesStep(player, questManager, quest);
        }

        int totalRequired = 0;
        int totalProgress = 0;
        StringBuilder objectiveText = new StringBuilder();

        for (Objective objective : quest.getObjectives()) {

            if (objective == null) {
                continue;
            }

            int required = Math.max(0, objective.getAmount());
            int current = Math.min(
                    Math.max(0, questManager.getProgress(player, quest.getId(), objective.getTarget())),
                    required
            );

            totalRequired += required;
            totalProgress += current;

            if (objectiveText.length() > 0) {
                objectiveText.append(" §8• ");
            }

            String label = objective.getDisplayName();
            if (label != null && label.indexOf('§') >= 0) {
                objectiveText.append(label);
            } else {
                objectiveText.append("§f").append(label);
            }
            objectiveText
                    .append(" ")
                    .append(current)
                    .append("§7/")
                    .append(required);

        }

        double progress = totalRequired <= 0
                ? 1.0
                : Math.min(1.0, Math.max(0.0, (double) totalProgress / totalRequired));

        BarColor color = progress < 0.34 ? BarColor.RED : progress < 0.67 ? BarColor.YELLOW : BarColor.GREEN;
        return new Step(totalRequired <= 0 ? "" : objectiveText.toString(), progress, color);

    }

    /**
     * Quest frame: bronze rails, scroll socket. The icon follows the state the colour already tells —
     * a tick once it's time to hand in, a star on the guided specials (purple), the scroll otherwise.
     * Change-only: this runs every progress tick and with the compass line.
     */
    private static void paint(Player player, BossBar bar, String title, double progress, BarColor color) {
        BarChrome.Icon icon = progress >= 1.0 && color == BarColor.GREEN ? BarChrome.Icon.QUEST_READY
                : color == BarColor.PURPLE ? BarChrome.Icon.QUEST_SPECIAL
                : BarChrome.Icon.QUEST;
        BarSync.title(bar, BarChrome.legacy(BarChrome.Family.QUEST, icon,
                withCompass(player, de.aetherion.core.api.JournalText.t(title))));
        BarSync.progress(bar, progress);
        BarSync.color(bar, color);
    }


    private static Step borderRitesStep(
            Player player,
            QuestManager questManager,
            Quest quest
    ) {
        int riteProgress = questManager.getProgress(player, quest.getId(), "BORDERLANDS_RITE");
        if (riteProgress >= 1) {
            String ret = de.aetherion.quests.lang.LangPack.progress(player, "return_to", "Return to {0}");
            try {
                ret = java.text.MessageFormat.format(ret, turnInName(quest));
            } catch (IllegalArgumentException ignored) {
                ret = "Return to " + turnInName(quest);
            }
            return new Step("§a" + ret, 1.0, BarColor.GREEN);
        }
        if (!hasBorderlandsSpiritVial(player)) {
            return new Step("§c" + de.aetherion.quests.lang.LangPack.progress(
                    player, "obtain_vial", "Obtain a spirit vial"), 0.25, BarColor.RED);
        }
        return new Step("§e" + de.aetherion.quests.lang.LangPack.progress(
                player, "spawn_boss", "Spawn a boss"), 0.6, BarColor.YELLOW);
    }

    static boolean hasBorderlandsSpiritVial(Player player) {
        if (player == null) {
            return false;
        }
        try {
            org.bukkit.inventory.PlayerInventory inv = player.getInventory();
            if (de.aetherion.items.world.BorderlandsRiteService.isSpirit(inv.getItemInOffHand())) {
                return true;
            }
            for (org.bukkit.inventory.ItemStack stack : inv.getStorageContents()) {
                if (de.aetherion.items.world.BorderlandsRiteService.isSpirit(stack)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static Step pocketZooStep(
            Player player,
            QuestManager questManager,
            Quest quest
    ) {
        int catchProgress = questManager.getProgress(player, quest.getId(), "ANY");
        int equipProgress = questManager.getProgress(player, quest.getId(), "AETHER_PET");
        boolean equipLesson = false;
        try {
            AetherionQuests plugin = AetherionQuests.getInstance();
            equipLesson = plugin != null
                    && plugin.getPlayerQuestStorage() != null
                    && plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), "lark_equip_lesson");
        } catch (Throwable ignored) {
        }

        if (catchProgress < 1) {
            return new Step("§f" + de.aetherion.quests.lang.LangPack.progress(player, "catch_pet", "Catch a pet")
                    + " §e0§7/§f1", 0.25, BarColor.YELLOW);
        }
        if (!equipLesson || equipProgress < 1) {
            if (!equipLesson) {
                return new Step("§a" + de.aetherion.quests.lang.LangPack.progress(player, "talk_to_lark", "Talk to Lark"),
                        0.55, BarColor.GREEN);
            }
            return new Step("§d" + de.aetherion.quests.lang.LangPack.progress(player, "equip_pet", "Equip a Pet")
                    + " §e" + Math.min(1, equipProgress) + "§7/§f1", 0.75, BarColor.PURPLE);
        }
        return new Step("§a" + de.aetherion.quests.lang.LangPack.progress(player, "return_to_lark", "Return to Lark"),
                1.0, BarColor.GREEN);
    }


    private static String withCompass(Player player, String title) {

        AetherionQuests plugin = AetherionQuests.getInstance();

        if (plugin == null || plugin.getQuestCompass() == null) {
            return title;
        }

        String line = plugin.getQuestCompass().line(player);

        if (line == null || line.isBlank()) {
            return title;
        }

        return title + " §8• " + line;

    }


    /** Who takes {@code quest} back: its turn-in NPC, else the NPC that gives it. */
    public static String turnInName(Quest quest) {

        if (quest != null && quest.hasTurnInNpc()) {
            QuestNPC turnIn = QuestNPCRegistry.getNPC(quest.getTurnInNpcId());
            if (turnIn != null && turnIn.getName() != null && !turnIn.getName().isBlank()) {
                return turnIn.getName();
            }
        }

        QuestNPC npc = QuestNPCRegistry.findForQuest(quest);

        if (npc != null && npc.getName() != null && !npc.getName().isBlank()) {
            return npc.getName();
        }

        return "Quest NPC";

    }


    private static BossBar getOrCreateBar(Map<UUID, BossBar> map, Player player, HudTop.Tier tier, int weight) {

        UUID uuid = player.getUniqueId();
        BossBar bar = map.get(uuid);

        if (bar == null) {
            bar = Bukkit.createBossBar("", BarColor.YELLOW, BarStyle.SOLID);
            map.put(uuid, bar);
        }

        // Core's HUD manager decides where it goes: a card under the compass, top right.
        HudTop.show(player, bar, tier, weight);

        return bar;

    }


    private static void cancelProgressTask(Player player) {

        BukkitTask task = progressTasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }

    }


    public static void remove(Player player) {

        if (player == null) {
            return;
        }

        cancelProgressTask(player);

        drop(bars, player);
        drop(awayBars, player);
        suppressed.remove(player.getUniqueId());

    }


    public static void removeAll() {

        for (Map<UUID, BossBar> map : List.of(bars, awayBars)) {
            for (BossBar bar : map.values()) {
                if (bar != null) {
                    HudTop.hideAll(bar);
                    bar.removeAll();
                }
            }
            map.clear();
        }
        suppressed.clear();

        for (BukkitTask task : progressTasks.values()) {
            if (task != null) {
                task.cancel();
            }
        }

        progressTasks.clear();

    }

}
