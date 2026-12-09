package de.aetherion.quests.dialog;


import de.aetherion.core.api.ActionBarLane;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.ui.QuestAcceptGUI;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.LivingNpcService;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.util.QuestSkillGate;
import de.aetherion.quests.util.QuestStoryGate;
import de.aetherion.quests.ui.QuestHint;

import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;


/*
 * =========================================================
 * AETHERION DIALOG MANAGER
 * =========================================================
 *
 * Zentrale Basis für das neue Dialogsystem.
 *
 * Verantwortlich für:
 *
 * - NPC-Dialoge
 * - zeitversetzte Dialogzeilen
 * - Quest-Annahme
 * - Quest-Ablehnung
 * - Start der Quest nach Annahme
 * - klickbare Quest-Optionen
 *
 * Der eigentliche Quest-Progress und der Quest-Tracker
 * bleiben weiterhin beim QuestManager.
 *
 * Aktuell unterstützte Dialoge:
 *
 * - Egon the Equipper
 * - Quartermaster
 *
 * =========================================================
 */

public class DialogManager implements Listener {


    private final JavaPlugin plugin;

    private final QuestManager questManager;

    private QuestAcceptGUI acceptGUI;


    /*
     * =========================================================
     * OFFENE QUEST-ENTSCHEIDUNGEN
     * =========================================================
     *
     * Speichert für jeden Spieler die Quest, deren
     * ACCEPT / DECLINE-Auswahl gerade angezeigt wird.
     *
     * Dadurch kann der Klick eindeutig einer Quest
     * zugeordnet werden.
     */

    private final Map<UUID, String> pendingQuestChoices =
            new HashMap<>();

    /** One speaking task per player — prevents stacked / repeated NPC lines. */
    private final Map<UUID, BukkitTask> activeDialogs =
            new HashMap<>();

    /** NPC id currently speaking to the player (if any). */
    private final Map<UUID, String> activeDialogNpc =
            new HashMap<>();

    /** Last quest offer per player — in-world reply chips, reactions, "Details…" chest. */
    private record OfferContext(QuestNPC npc, Quest quest, Quest conflicting, String gateFail) {
    }

    private final Map<UUID, OfferContext> lastOffer = new HashMap<>();

    /** Small-talk topics already asked this conversation (player → npc:label). */
    private final Map<UUID, java.util.Set<String>> askedTopics = new HashMap<>();



    /*
     * =========================================================
     * KONSTRUKTOR
     * =========================================================
     */

    public DialogManager(
            JavaPlugin plugin,
            QuestManager questManager
    ) {

        this.plugin = plugin;

        this.questManager = questManager;

        this.acceptGUI = new QuestAcceptGUI(plugin, this);

        /*
         * Der DialogManager verarbeitet selbst die
         * internen Klick-Aktionen (Chat-Fallback).
         */

        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        this,
                        plugin
                );

    }

    public void forget(java.util.UUID playerId) {
        if (playerId == null) {
            return;
        }
        pendingQuestChoices.remove(playerId);
        activeDialogNpc.remove(playerId);
        lastOffer.remove(playerId);
        askedTopics.remove(playerId);
        BukkitTask task = activeDialogs.remove(playerId);
        if (task != null) {
            task.cancel();
        }
        DialogPace.forget(playerId);
    }

    /**
     * Dialog / chat first, short pause, then an action (menu open, etc.).
     * Never fire dialog and GUI in the same tick.
     */
    public void afterDialog(Player player, long delayTicks, Runnable action) {
        if (player == null || action == null) {
            return;
        }
        long delay = Math.max(1L, delayTicks);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                action.run();
            }
        }, delay);
    }

    /**
     * Follow-up once whatever was just said has typed out and been read (speech clock; with paged talk, once the
     * player has clicked through the bubble).
     */
    public void afterDialog(Player player, Runnable action) {
        if (player == null || action == null) {
            return;
        }
        DialogPace.whenFree(plugin, player, Math.max(20L, DialogPace.untilFree(player) + 4L), action);
    }

    public void clearPendingChoice(Player player) {
        if (player != null) {
            pendingQuestChoices.remove(player.getUniqueId());
            if (player.getOpenInventory() != null
                    && player.getOpenInventory().getTopInventory().getHolder() instanceof QuestAcceptGUI.Holder) {
                player.closeInventory();
            }
        }
    }

    /** GUI Accept button — same path as chat clickables. */
    public void handleGuiAccept(Player player, String questId) {
        if (player == null || questId == null) {
            return;
        }
        String pending = pendingQuestChoices.get(player.getUniqueId());
        if (pending == null || !pending.equalsIgnoreCase(questId)) {
            return;
        }
        Quest quest = findQuest(pending);
        pendingQuestChoices.remove(player.getUniqueId());
        if (quest == null) {
            return;
        }
        // Conflict was already confirmed in the Accept GUI ("Accept anyway").
        acceptQuest(player, quest);
    }

    /** GUI Decline / Cancel. */
    public void handleGuiDecline(Player player, String questId) {
        if (player == null || questId == null) {
            return;
        }
        String pending = pendingQuestChoices.get(player.getUniqueId());
        if (pending == null || !pending.equalsIgnoreCase(questId)) {
            return;
        }
        pendingQuestChoices.remove(player.getUniqueId());
        Quest quest = findQuest(pending);
        if (quest != null) {
            declineQuest(player, quest);
        }
    }

    public boolean hasPendingChoice(Player player) {
        return player != null && pendingQuestChoices.containsKey(player.getUniqueId());
    }

    /** Re-print Accept/Decline without replaying speech. */
    public void reshowQuestOptions(Player player, QuestNPC npc) {
        if (player == null || npc == null) {
            return;
        }
        pendingQuestChoices.remove(player.getUniqueId());
        showQuestOptions(player, npc);
    }

    /**
     * Offer an existing quest from a moderator-created NPC.
     * Does not register a story NPC — richer quest authoring can replace this later.
     */
    public void offerQuestById(Player player, String speakerName, String questId) {
        if (player == null || questId == null || questId.isBlank()) {
            return;
        }
        String name = speakerName == null || speakerName.isBlank() ? "NPC" : speakerName;
        QuestNPC temp = new QuestNPC(
                "editor_offer",
                name,
                de.aetherion.quests.npc.NPCType.QUEST,
                questId,
                "",
                null
        );
        showQuestOptions(player, temp);
    }

    /** True while lines are still being typed out (before Accept/Decline). */
    public boolean isSpeaking(Player player) {
        return player != null && activeDialogs.containsKey(player.getUniqueId());
    }

    public boolean isSpeakingWith(Player player, QuestNPC npc) {
        if (player == null || npc == null || !isSpeaking(player)) {
            return false;
        }
        String id = activeDialogNpc.get(player.getUniqueId());
        return id != null && id.equalsIgnoreCase(npc.getId());
    }



    /*
     * =========================================================
     * DIALOG STARTEN
     * =========================================================
     *
     * Startet den Dialog des angegebenen NPCs.
     *
     * Die Dialog-ID kommt direkt aus QuestNPC.
     *
     * Nach der letzten Dialogzeile werden die
     * Quest-Optionen angezeigt.
     *
     * =========================================================
     */

    public void startDialog(
            Player player,
            QuestNPC npc
    ) {


        if (player == null
                || npc == null) {

            return;

        }


        String dialogId =
                npc.getDialogId();


        if (dialogId == null
                || dialogId.isEmpty()) {

            return;

        }


        UUID playerId = player.getUniqueId();

        // Never restart mid-speech for the same NPC.
        if (isSpeakingWith(player, npc)) {
            return;
        }

        // Switching NPCs (or re-clicking) always restarts speech — never skip to Accept/Deny.
        BukkitTask existing = activeDialogs.remove(playerId);
        if (existing != null) {
            existing.cancel();
            DialogPace.forget(playerId);
        }
        activeDialogNpc.remove(playerId);
        pendingQuestChoices.remove(playerId);

        // Fishing Tackle: wait until Egon's wood quest is done. Fishmonger shop is always open.
        if ("fisher".equalsIgnoreCase(npc.getId())
                && !QuestStoryGate.questCompleted(player, questManager, "gather_wood")) {
            String[] blocked = cleanLines(de.aetherion.quests.lang.LangPack.dialogs(
                    player,
                    "fishing_before_egon",
                    new String[] {
                            "Hold up. Finish with Egon first — then we talk fishing."
                    }
            ));
            playDialog(player, npc, blocked, false, false);
            QuestHint.show(player, "egon", "Egon");
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, "tip.egon_wood_first", "Hint · Egon · wood first"),
                    net.kyori.adventure.text.format.NamedTextColor.GREEN
            ));
            return;
        }

        // Miss Ledger: Skills only after First Shift. Early visit → redirect + Foreman hint.
        if ("ledger".equalsIgnoreCase(npc.getId())
                && !QuestStoryGate.ledgerUnlocked(player, questManager)) {
            Quest lesson = questManager.getQuest("lesson_manager");
            if (lesson == null
                    || questManager.getQuestState(player, lesson) == QuestState.AVAILABLE) {
                String[] blocked = cleanLines(de.aetherion.quests.lang.LangPack.dialogs(
                        player,
                        "ledger_blocked",
                        QuestStoryGate.ledgerBlockedLines()
                ));
                playDialog(player, npc, blocked, false, false);
                QuestStoryGate.point(player, QuestStoryGate.nextStop(player, questManager));
                return;
            }
        }

        // Rite Warden: Borderlands bosses only after full orientation (not Temper alone).
        if ("rite_keeper".equalsIgnoreCase(npc.getId())
                && !QuestStoryGate.riteKeeperUnlocked(player, questManager)) {
            String[] blocked = cleanLines(QuestStoryGate.riteKeeperBlockedLines());
            playDialog(player, npc, blocked, false, false);
            QuestStoryGate.redirectToTutorial(player, npc.getName());
            return;
        }

        // Post-tutorial NPCs wait until Miss Ledger stamps orientation shut.
        if (QuestStoryGate.blockedByTutorial(player, questManager, npc.getId())) {
            String[] blocked = cleanLines(de.aetherion.quests.lang.LangPack.dialogs(
                    player,
                    "tutorial_blocked",
                    QuestStoryGate.tutorialBlockedLines()
            ));
            playDialog(player, npc, blocked, false, false);
            QuestStoryGate.redirectToTutorial(player, npc.getName());
            return;
        }

        // Colosseum Proctor: first Crypt vial → one-time walk. After that → point at the pad.
        if ("arena_proctor".equalsIgnoreCase(npc.getId())) {
            boolean taught = isColosseumTaught(player);
            if (holdsCryptSpirit(player)) {
                if (taught) {
                    String[] lines = cleanLines(de.aetherion.quests.lang.LangPack.dialogs(
                            player,
                            "arena_proctor_self",
                            new String[] {
                                    "You've seen the spill. I don't do encore walks.",
                                    "Take the vial to the glowing mark in the ring. Right-click it yourself.",
                                    "Same thunder. Same ten seconds. Fewer of my steps."
                            }
                    ));
                    playDialog(player, npc, lines, false);
                    return;
                }
                String[] lines = cleanLines(de.aetherion.quests.lang.LangPack.dialogs(
                        player,
                        "arena_proctor_vial",
                        new String[] {
                                "There it is. Stronger than the Borderlands strain.",
                                "Come on — we look at the ring. I'll check the vial on the way.",
                                "Don't shake it. Don't sniff it. Don't breathe on me."
                        }
                ));
                playDialog(player, npc, lines, false, false);
                Bukkit.getScheduler().runTaskLater(plugin, () -> startColosseumEscort(player), 55L);
                return;
            }
            if (taught) {
                String[] lines = cleanLines(de.aetherion.quests.lang.LangPack.dialogs(
                        player,
                        "arena_proctor_done",
                        new String[] {
                                "Ring's open. Crypt vials go on the glowing mark — not in my hand.",
                                "I walked you through it once. That's the curriculum.",
                                "Bring another when you've got one. Or don't. The Pathwarden isn't picky."
                        }
                ));
                playDialog(player, npc, lines, false);
                return;
            }
        }

        // Orientation Act III: Sergeant Vex runs the combat beat before his Borderlands lesson.
        Quest spine = QuestStoryGate.spineQuestFor(player, npc, questManager);
        if (spine != null && de.aetherion.quests.tutorial.CombatTeach.QUEST_ID.equalsIgnoreCase(spine.getId())) {
            playDialog(player, npc, cleanLines(de.aetherion.quests.tutorial.CombatTeach.introLines(player)), true);
            return;
        }

        // Morningbell graduates caught their first pet with Wren: Lark sends them to a wild habitat instead.
        if ("lark_intro".equalsIgnoreCase(dialogId) && QuestStoryGate.tutorialDone(player, questManager)) {
            dialogId = "lark_intro_grad";
        }

        String[] lines = cleanLines(de.aetherion.quests.lang.LangPack.dialogs(
                player,
                dialogId,
                getDialogLines(dialogId, player)
        ));

        // Repeat visit while the offer still stands: a short, name-aware nudge instead
        // of the full speech (voice sheet; German reads cast.<npc>.returning).
        if (de.aetherion.quests.npc.CastBook.questAvailable(player, npc)) {
            String[] returning = de.aetherion.quests.npc.CastBook.returningIntro(npc.getId(), player);
            if (returning != null && returning.length > 0) {
                lines = cleanLines(returning);
            } else {
                de.aetherion.quests.npc.CastBook.markIntroHeard(player, npc.getId());
            }
        }

        if (lines.length == 0) {
            return;
        }
        lines = brief(npc, lines);

        boolean offerQuest = npc.getType() != de.aetherion.quests.npc.NPCType.FLAVOR
                && npc.getQuestId() != null
                && !npc.getQuestId().isBlank();
        playDialog(
                player,
                npc,
                lines,
                offerQuest
        );

    }


    /**
     * Short post-quest chat (no Accept/Decline).
     */
    public void startCompletedDialog(Player player, QuestNPC npc) {
        if (player == null || npc == null) {
            return;
        }

        UUID playerId = player.getUniqueId();
        BukkitTask existing = activeDialogs.remove(playerId);
        if (existing != null) {
            existing.cancel();
            DialogPace.forget(playerId);
        }
        activeDialogNpc.remove(playerId);
        pendingQuestChoices.remove(playerId);

        String[] lines = cleanLines(de.aetherion.quests.lang.LangPack.completed(
                player,
                npc.getId(),
                getCompletedLines(npc.getId(), player)
        ));
        lines = brief(npc, lines);
        if (lines.length == 0) {
            lines = new String[] {
                    de.aetherion.quests.lang.LangPack.msg(
                            player,
                            "done_fallback",
                            "We're done here. Go bother someone else's clipboard."
                    )
            };
        }

        playDialog(player, npc, lines, false, true);
    }

    /** Drop null / blank entries so empty “first lines” never burn a delay slot. */
    private static String[] cleanLines(String[] raw) {
        if (raw == null || raw.length == 0) {
            return new String[0];
        }
        List<String> out = new ArrayList<>(raw.length);
        for (String line : raw) {
            if (line == null) {
                continue;
            }
            if ("__BLANK__".equals(line) || !line.isBlank()) {
                out.add(line);
            }
        }
        return out.toArray(String[]::new);
    }

    private void unlockMerchantChests(Player player) {
        if (player == null) {
            return;
        }
        AetherionQuests quests = AetherionQuests.getInstance();
        if (quests == null || quests.getMerchantChests() == null) {
            return;
        }
        boolean first = quests.getMerchantChests().unlockFor(player);
        if (first) {
            player.sendMessage(de.aetherion.quests.lang.LangPack.msg(player, "chests_unlocked",
                    "§aChests unlocked. §7Sample beside the merchant + world crates are live."));
        }
    }



    /*
     * =========================================================
     * DIALOG ABSPIELEN
     * =========================================================
     *
     * Jede Zeile wird zeitversetzt ausgegeben.
     *
     * Abstand: {@link DialogPace} — Tippzeit der Zeile + feste Lesepause, für jeden NPC / jeden Dialog.
     *
     * Nach der letzten Zeile werden die
     * Quest-Optionen angezeigt.
     *
     * =========================================================
     */

    /**
     * Quest and story NPCs say hello and the job, then let you go (10-27, Pit: half a minute at the Forager
     * was far too long): the first line plus the one line that carries the task (a highlighted word or a number),
     * else the last line. Flavor NPCs keep their full lines.
     */
    private static String[] brief(QuestNPC npc, String[] lines) {
        if (npc == null || npc.getType() == de.aetherion.quests.npc.NPCType.FLAVOR || lines.length <= 2) {
            return lines;
        }
        String task = lines[lines.length - 1];
        for (int i = lines.length - 1; i >= 1; i--) {
            if (lines[i].matches(".*(§[0-9a-e]|[0-9]).*")) {
                task = lines[i];
                break;
            }
        }
        return new String[] {lines[0], task};
    }

    private void playDialog(
            Player player,
            QuestNPC npc,
            String[] lines
    ) {
        playDialog(player, npc, lines, true);
    }


    private void playDialog(
            Player player,
            QuestNPC npc,
            String[] lines,
            boolean offerQuest
    ) {
        playDialog(player, npc, lines, offerQuest, !offerQuest);
    }

    private void playDialog(
            Player player,
            QuestNPC npc,
            String[] lines,
            boolean offerQuest,
            boolean topicsAfter
    ) {

        new DialogRun(player, npc, lines, offerQuest, topicsAfter).start();

    }

    /**
     * One dialog, one line at a time on the player's speech clock ({@link DialogPace}): a line
     * types out at the shared speed, gets the shared read gap, then the next one starts. If
     * something else is still being said (a greeting via {@code LivingNpcProfile.say}), the
     * dialog waits for it instead of talking over it.
     */
    private final class DialogRun implements Runnable {

        private final Player player;
        private final UUID playerId;
        private final QuestNPC npc;
        private final String[] lines;
        private final boolean offerQuest;
        private final boolean topicsAfter;
        private int index;
        private BukkitTask task;

        DialogRun(Player player, QuestNPC npc, String[] lines, boolean offerQuest, boolean topicsAfter) {
            this.player = player;
            this.playerId = player.getUniqueId();
            this.npc = npc;
            this.lines = lines;
            this.offerQuest = offerQuest;
            this.topicsAfter = topicsAfter;
        }

        void start() {
            activeDialogNpc.put(playerId, npc.getId());
            schedule(DialogPace.untilFree(player, npc.getId()));
        }

        private void schedule(long delay) {
            task = plugin.getServer().getScheduler().runTaskLater(plugin, this, Math.max(0L, delay));
            activeDialogs.put(playerId, task);
        }

        private void finish() {
            if (activeDialogs.remove(playerId, task)) {
                activeDialogNpc.remove(playerId);
            }
        }

        @Override
        public void run() {
            if (!player.isOnline()) {
                finish();
                return;
            }
            if (index >= lines.length) {
                finish();
                if (offerQuest) {
                    showQuestOptions(player, npc);
                } else {
                    if (npc != null && "merchant".equalsIgnoreCase(npc.getId())) {
                        unlockMerchantChests(player);
                    }
                    if (topicsAfter) {
                        offerTopics(player, npc);
                    }
                }
                return;
            }
            de.aetherion.quests.talk.TalkUx paged = de.aetherion.quests.talk.TalkUx.get();
            if (paged != null && npc != null && paged.wouldPage(player, npc.getId())) {
                // Paged talk: the bubble keeps every line until the player clicks on, so it gets the rest now
                // (no chat copy). The offer / topics follow at once and wait in the bubble until all is read.
                while (index < lines.length) {
                    String next = de.aetherion.quests.talk.TalkText.fill(player, lines[index]);
                    if (next == null || next.isBlank() || "__BLANK__".equals(next)) {
                        index++;
                        continue;
                    }
                    if (!paged.line(player, npc.getId(), npc.getName(), next)) {
                        break; // the bubble couldn't take it: the rest goes the classic way
                    }
                    index++;
                }
                if (index >= lines.length) {
                    run();
                    return;
                }
            }
            long busy = DialogPace.untilFree(player, npc == null ? null : npc.getId());
            if (busy > 0L) {
                // The same NPC's greeting is mid-line: let it land first (another NPC's lines never hold it up).
                schedule(busy);
                return;
            }
            String line = de.aetherion.quests.talk.TalkText.fill(player, lines[index++]);
            if ("__BLANK__".equals(line)) {
                DialogPace.mark(player, null);
                schedule(DialogPace.quietBeat());
                return;
            }
            playLivingChatCue(player, npc);
            // the bubble, else the caption plate; never the chat (2026-12-05)
            de.aetherion.quests.talk.TalkUx talk = de.aetherion.quests.talk.TalkUx.get();
            if (talk == null || npc == null || !talk.line(player, npc.getId(), npc.getName(), line)) {
                de.aetherion.core.api.Spoken.line(player, npc == null ? null : npc.getName(), line);
            }
            DialogPace.mark(player, npc == null ? null : npc.getId(), line);
            // Last line: the offer / topics land as it finishes typing; otherwise the full beat.
            schedule(index >= lines.length ? DialogPace.untilReplies(player) : DialogPace.beat(line));
        }
    }

    private static String formatNpcLine(QuestNPC npc, String line) {
        LivingNpcProfile profile = LivingNpcProfile.of(npc.getId());
        if (profile != null) {
            return profile.formatChatLine(npc.getName(), line);
        }
        return "§6" + npc.getName() + " §8» §f" + line;
    }

    private static void playLivingChatCue(Player player, QuestNPC npc) {
        if (player == null || npc == null || !LivingNpcProfile.isLiving(npc.getId())) {
            return;
        }
        // Per-NPC voice + speech motes (was one shared hat tick for everyone).
        de.aetherion.quests.npc.NpcPresence.cue(player, npc.getId());
    }



    /*
     * =========================================================
     * QUEST OPTIONEN
     * =========================================================
     *
     * Nach dem Dialog erscheinen:
     *
     * [ ACCEPT ] | [ DECLINE ]
     *
     * Beide Buttons sind direkt anklickbar.
     *
     * =========================================================
     */

    private void showQuestOptions(
            Player player,
            QuestNPC npc
    ) {


        String questId =
                npc.getQuestId();


        Quest quest =
                questManager.getQuestForNpc(
                        player,
                        npc
                );


        if (quest == null) {

            // Flavor NPCs finish after the last line — no Accept/Decline.
            if (questId == null || questId.isEmpty()) {
                return;
            }

            player.sendMessage(
                    "§cQuest not found: §f" + questId
            );

            return;

        }


        QuestState state =
                questManager.getQuestState(
                        player,
                        quest
                );


        if (state != QuestState.AVAILABLE) {

            return;

        }


        String gateFail = QuestSkillGate.failReason(player, quest);
        if (gateFail == null) {
            gateFail = QuestStoryGate.spineGateFail(player, questManager, quest.getId());
            if (gateFail != null) {
                QuestStoryGate.point(player, QuestStoryGate.nextStop(player, questManager));
            }
        }
        Quest conflicting = gateFail == null ? getConflictingQuest(player, quest) : null;

        /*
         * Quest für die aktuelle Auswahl merken (auch bei Gate-Fail,
         * damit Decline/Close die pending map räumt).
         */
        pendingQuestChoices.put(
                player.getUniqueId(),
                quest.getId()
        );
        lastOffer.put(player.getUniqueId(), new OfferContext(npc, quest, conflicting, gateFail));

        // In-world reply chips + quest card at the NPC. Chest GUI stays as the fallback
        // (classic mode, FancyNpcs missing, NPC out of reach) and behind "Details…".
        de.aetherion.quests.talk.TalkUx talk = de.aetherion.quests.talk.TalkUx.get();
        final Quest offered = quest;
        final Quest conflictFinal = conflicting;
        final String gateFinal = gateFail;
        if (talk != null && talk.offerQuest(
                player,
                npc,
                quest,
                conflicting,
                gateFail,
                () -> handleGuiAccept(player, offered.getId()),
                () -> handleGuiDecline(player, offered.getId()),
                () -> {
                    if (acceptGUI != null && offered.getId().equalsIgnoreCase(
                            pendingQuestChoices.get(player.getUniqueId()))) {
                        acceptGUI.open(player, npc, offered, conflictFinal, gateFinal);
                    }
                }
        )) {
            return;
        }

        if (acceptGUI != null) {
            acceptGUI.open(player, npc, quest, conflicting, gateFail);
            return;
        }

        // Fallback: chat clickables if GUI failed to wire.
        showQuestOptionsChat(player, npc, quest, conflicting, gateFail);
    }

    /** Legacy chat Accept/Decline — kept as emergency fallback. */
    private void showQuestOptionsChat(
            Player player,
            QuestNPC npc,
            Quest quest,
            Quest conflicting,
            String gateFail
    ) {

        if (gateFail != null) {
            player.sendMessage("");
            player.sendMessage("§8§m--------------------------------");
            LivingNpcProfile profile = LivingNpcProfile.of(npc.getId());
            if (profile != null) {
                player.sendMessage(profile.chatPrefix() + npc.getName() + " §8⟫");
            } else {
                player.sendMessage("§6" + npc.getName() + " §8»");
            }
            player.sendMessage("");
            player.sendMessage(gateFail);
            String hint = QuestSkillGate.requirementHint(quest);
            if (hint != null) {
                player.sendMessage(hint);
            }
            player.sendMessage("§7Come back when the numbers agree.");
            player.sendMessage("§8§m--------------------------------");
            player.sendMessage("");
            pendingQuestChoices.remove(player.getUniqueId());
            return;
        }

        player.sendMessage("");

        player.sendMessage(
                "§8§m--------------------------------"
        );

        LivingNpcProfile profile = LivingNpcProfile.of(npc.getId());
        if (profile != null) {
            player.sendMessage(profile.chatPrefix() + npc.getName() + " §8⟫");
        } else {
            player.sendMessage(
                    "§6"
                            + npc.getName()
                            + " §8»"
            );
        }

        player.sendMessage("");

        String hint = QuestSkillGate.requirementHint(quest);
        if (hint != null) {
            player.sendMessage(hint);
            player.sendMessage("");
        }


        String acceptLabel =
                "§a§l[ ACCEPT ]";

        String acceptHover =
                "§aClick to accept this quest.";


        if (conflicting != null) {

            player.sendMessage(
                    "§c⚠ Accepting this will abort your current quest:"
            );

            player.sendMessage(
                    "§7" + conflicting.getTitle()
            );

            player.sendMessage("");

            acceptLabel =
                    "§6§l[ ACCEPT ANYWAY ]";

            acceptHover =
                    "§cThis will abort: §f"
                            + conflicting.getTitle();

        }


        /*
         * =====================================================
         * ACCEPT BUTTON
         * =====================================================
         */

        TextComponent accept =
                new TextComponent(
                        acceptLabel
                );

        accept.setClickEvent(
                new ClickEvent(
                        ClickEvent.Action.RUN_COMMAND,
                        "/aetherionquest accept "
                                + quest.getId()
                )
        );

        accept.setHoverEvent(
                new HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        new ComponentBuilder(
                                acceptHover
                        ).create()
                )
        );


        /*
         * =====================================================
         * DECLINE BUTTON
         * =====================================================
         */

        TextComponent separator =
                new TextComponent(
                        " §7| "
                );


        TextComponent decline =
                new TextComponent(
                        "§c§l[ DECLINE ]"
                );

        decline.setClickEvent(
                new ClickEvent(
                        ClickEvent.Action.RUN_COMMAND,
                        "/aetherionquest decline "
                                + quest.getId()
                )
        );

        decline.setHoverEvent(
                new HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        new ComponentBuilder(
                                "§cClick to decline this quest."
                        ).create()
                )
        );


        /*
         * Buttons gemeinsam senden.
         */

        TextComponent options =
                new TextComponent();

        options.addExtra(accept);
        options.addExtra(separator);
        options.addExtra(decline);


        player.spigot().sendMessage(
                options
        );


        player.sendMessage("");

        player.sendMessage(
                "§8§m--------------------------------"
        );

        player.sendMessage("");

    }



    /*
     * =========================================================
     * CLICK COMMAND ABFANGEN
     * =========================================================
     *
     * Die Chat-Buttons verwenden einen internen Command.
     *
     * Dieser wird hier abgefangen, bevor Bukkit versucht,
     * einen echten Command dafür zu finden.
     *
     * Dadurch benötigen wir keinen zusätzlichen Eintrag
     * in der plugin.yml.
     *
     * =========================================================
     */

    @EventHandler
    public void onDialogCommand(
            PlayerCommandPreprocessEvent event
    ) {


        String message =
                event.getMessage();


        if (message == null) {

            return;

        }


        String lower =
                message.toLowerCase();


        /*
         * Nur unsere beiden internen Aktionen behandeln.
         */

        if (!lower.startsWith("/aetherionquest accept ")
                && !lower.startsWith("/aetherionquest decline ")
                && !lower.startsWith("/aetherionquest confirm ")
                && !lower.startsWith("/aetherionquest cancel ")
                && !lower.startsWith("/aetherionquest details ")) {

            return;

        }


        event.setCancelled(true);


        Player player =
                event.getPlayer();


        String[] parts =
                message.substring(1)
                        .split("\\s+");


        if (parts.length < 3) {

            return;

        }


        String action =
                parts[1].toLowerCase();


        String questId =
                parts[2];


        String pendingQuestId =
                pendingQuestChoices.get(
                        player.getUniqueId()
                );


        /*
         * Kein gültiger Dialog offen.
         */

        if (pendingQuestId == null) {

            return;

        }


        /*
         * Der geklickte Button muss zur aktuell
         * offenen Quest gehören.
         */

        if (!pendingQuestId.equalsIgnoreCase(
                questId
        )) {

            return;

        }


        Quest quest =
                findQuest(
                        pendingQuestId
                );


        if (quest == null) {

            pendingQuestChoices.remove(
                    player.getUniqueId()
            );

            return;

        }


        if (action.equals("details")) {
            OfferContext ctx = lastOffer.get(player.getUniqueId());
            if (acceptGUI != null && ctx != null && ctx.quest().getId().equalsIgnoreCase(pendingQuestId)) {
                acceptGUI.open(player, ctx.npc(), ctx.quest(), ctx.conflicting(), ctx.gateFail());
            }
            return;
        }

        if (action.equals("accept")) {

            Quest conflicting =
                    getConflictingQuest(
                            player,
                            quest
                    );

            if (conflicting != null) {

                showOverwriteConfirm(
                        player,
                        quest,
                        conflicting
                );

                return;

            }

            pendingQuestChoices.remove(
                    player.getUniqueId()
            );

            acceptQuest(
                    player,
                    quest
            );

            return;

        }


        if (action.equals("confirm")) {

            pendingQuestChoices.remove(
                    player.getUniqueId()
            );

            acceptQuest(
                    player,
                    quest
            );

            return;

        }


        if (action.equals("decline")
                || action.equals("cancel")) {

            pendingQuestChoices.remove(
                    player.getUniqueId()
            );

            declineQuest(
                    player,
                    quest
            );

        }

    }



    /*
     * =========================================================
     * QUEST ANNEHMEN
     * =========================================================
     *
     * Startet die Quest über den bestehenden QuestManager.
     *
     * Der vorhandene Tracker wird dadurch automatisch
     * aktiviert.
     *
     * =========================================================
     */

    private Quest getConflictingQuest(
            Player player,
            Quest incoming
    ) {

        if (player == null || incoming == null) {
            return null;
        }

        // Prefer tracked, but also catch any ACTIVE/READY quest (tracked map can be empty).
        Quest current = questManager.getTrackedQuest(player);
        if (current == null) {
            current = questManager.findActiveOrReadyQuest(player);
        }

        if (current == null) {
            return null;
        }

        if (current.getId().equalsIgnoreCase(incoming.getId())) {
            return null;
        }

        return current;

    }


    private void showOverwriteConfirm(
            Player player,
            Quest incoming,
            Quest current
    ) {

        player.sendMessage("");
        player.sendMessage("§8§m--------------------------------");
        player.sendMessage("§cAccepting §f" + incoming.getTitle());
        player.sendMessage("§cwill abort §f" + current.getTitle() + "§c.");
        player.sendMessage("");

        TextComponent confirm =
                new TextComponent("§c§l[ CONFIRM ABORT ]");

        confirm.setClickEvent(
                new ClickEvent(
                        ClickEvent.Action.RUN_COMMAND,
                        "/aetherionquest confirm " + incoming.getId()
                )
        );

        confirm.setHoverEvent(
                new HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        new ComponentBuilder(
                                "§cAbort §f" + current.getTitle()
                                        + "\n§7and accept §f" + incoming.getTitle()
                        ).create()
                )
        );

        TextComponent separator =
                new TextComponent(" §7| ");

        TextComponent cancel =
                new TextComponent("§7§l[ CANCEL ]");

        cancel.setClickEvent(
                new ClickEvent(
                        ClickEvent.Action.RUN_COMMAND,
                        "/aetherionquest cancel " + incoming.getId()
                )
        );

        cancel.setHoverEvent(
                new HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        new ComponentBuilder(
                                "§7Keep §f" + current.getTitle()
                        ).create()
                )
        );

        TextComponent options = new TextComponent();
        options.addExtra(confirm);
        options.addExtra(separator);
        options.addExtra(cancel);

        player.spigot().sendMessage(options);

        player.sendMessage("");
        player.sendMessage("§8§m--------------------------------");
        player.sendMessage("");

    }


    private void acceptQuest(
            Player player,
            Quest quest
    ) {


        QuestState state =
                questManager.getQuestState(
                        player,
                        quest
                );


        if (state != QuestState.AVAILABLE) {

            return;

        }


        String gateFail = QuestSkillGate.failReason(player, quest);
        if (gateFail == null) {
            gateFail = QuestStoryGate.spineGateFail(player, questManager, quest.getId());
        }
        if (gateFail == null && "border_rites".equalsIgnoreCase(quest.getId())) {
            gateFail = QuestStoryGate.riteKeeperFailReason(player, questManager);
        }
        if (gateFail != null) {
            de.aetherion.core.api.Spoken.line(player, null, gateFail);
            if ("lesson_manager".equalsIgnoreCase(quest.getId())
                    && !QuestStoryGate.ledgerUnlocked(player, questManager)) {
                String speaking = activeDialogNpc.get(player.getUniqueId());
                QuestStoryGate.redirectBeforeLedger(player, "Miss Ledger");
            }
            if ("border_rites".equalsIgnoreCase(quest.getId())
                    && !QuestStoryGate.riteKeeperUnlocked(player, questManager)) {
                QuestStoryGate.redirectToTutorial(player, "Rite Warden");
            }
            return;
        }


        if (!questManager.startQuest(
                player,
                quest
        )) {
            return; // not started: done before, or a switch waiting for the second accept (A-15)
        }
        reactToOffer(player, quest, true);

        // Vex's drill: the training golem goes up beside the player (TalkUx or classic, chips or not).
        if (de.aetherion.quests.tutorial.CombatTeach.QUEST_ID.equalsIgnoreCase(quest.getId())
                && questManager.getQuestState(player, quest) == QuestState.ACTIVE) {
            de.aetherion.quests.tutorial.CombatTeach.started(player);
        }

        // gather_wood: axe is granted on start; chop unlock waits for ForagerChopDemo.
        if ("gather_wood".equalsIgnoreCase(quest.getId())) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                org.bukkit.Location near = null;
                try {
                    AetherionQuests aq = AetherionQuests.getInstance();
                    if (aq != null && aq.getNpcDataStorage() != null) {
                        near = aq.getNpcDataStorage().getSavedLocation("lumberjack");
                    }
                } catch (Throwable ignored) {
                }
                if (near == null) {
                    near = player.getLocation();
                }
                de.aetherion.core.api.ForageAccess foraging = de.aetherion.core.api.AetherServices.foraging();
                if (foraging != null) {
                    foraging.playChopDemo(player, near);
                } else {
                    de.aetherion.quests.bridge.QuestProgressBridge.unlockForagerChop(player);
                }
            }, 10L);
        }

        if ("lesson_manager".equalsIgnoreCase(quest.getId())) {
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, "tip.skills_blink", "Open Nether Star (slot 9) → Skills will blink"),
                    net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE
            ));
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
                if (progress != null) {
                    progress.refreshManager(player);
                }
            });
        }
        if ("pocket_zoo".equalsIgnoreCase(quest.getId())) {
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, "tip.throw_sphere", "Throw a Catch Sphere at a wild pet — then talk to Lark"),
                    net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE
            ));
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
                if (progress != null) {
                    progress.refreshManager(player);
                }
            });
        }
        if ("a_simple_craft".equalsIgnoreCase(quest.getId())) {
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, "tip.recipe_pickaxe", "Journal › Workshop › Recipes — find the Mining Pickaxe (2nd recipe)"),
                    net.kyori.adventure.text.format.NamedTextColor.YELLOW
            ));
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
                if (progress != null) {
                    progress.refreshManager(player);
                }
            });
        }

        // a small card, not a chat block (2026-12-05: the chat is for players)
        String acceptedTitle = de.aetherion.quests.lang.LangPack.questTitle(player, quest.getId(), quest.getTitle());
        String acceptedHead = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(
                net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(
                        de.aetherion.quests.lang.LangPack.ui(player, "quest_accepted_banner", "§a§lQUEST ACCEPTED")));
        if (!de.aetherion.quests.api.Cards.note(player, "✦", acceptedHead, java.util.List.of("§7" + acceptedTitle), null)) {
            ActionBarLane.show(player, "§a" + acceptedHead + " §8· §7" + acceptedTitle, 80);
        }

    }



    /*
     * =========================================================
     * QUEST ABLEHNEN
     * =========================================================
     */

    private void declineQuest(
            Player player,
            Quest quest
    ) {


        // no chat line: the NPC's own reaction below says it
        reactToOffer(player, quest, false);

    }

    /** The NPC answers your answer (in their voice), then the reply chips go away. */
    private void reactToOffer(Player player, Quest quest, boolean accepted) {
        OfferContext ctx = lastOffer.remove(player.getUniqueId());
        de.aetherion.quests.talk.TalkUx talk = de.aetherion.quests.talk.TalkUx.get();
        if (talk != null) {
            talk.clearChips(player);
        }
        if (ctx == null || ctx.npc() == null || quest == null
                || !ctx.quest().getId().equalsIgnoreCase(quest.getId())) {
            return;
        }
        if (ctx.gateFail() != null) {
            return;
        }
        // Vex's combat beat: his voice sheet's accept bark is the Borderlands "ten hostiles" one.
        boolean combatBeat = de.aetherion.quests.tutorial.CombatTeach.QUEST_ID.equalsIgnoreCase(quest.getId());
        String line = accepted
                ? (combatBeat
                        ? de.aetherion.quests.tutorial.CombatTeach.acceptLine(player)
                        : de.aetherion.quests.npc.CastBook.acceptReaction(ctx.npc().getId(), player))
                : de.aetherion.quests.npc.CastBook.declineReaction(ctx.npc().getId(), player);
        if (line != null && LivingNpcProfile.isLiving(ctx.npc().getId())) {
            LivingNpcProfile.say(player, ctx.npc(), line);
            de.aetherion.quests.npc.LivingNpcLife life = de.aetherion.quests.npc.LivingNpcLife.get();
            if (life != null) {
                life.emote(player, ctx.npc().getId(), accepted ? "!" : "…");
            }
        }
    }

    /**
     * Small talk after a conversation: up to three topics from the NPC's voice sheet
     * plus "Bye." as in-world reply chips. Nothing happens in classic mode.
     */
    public void offerTopics(Player player, QuestNPC npc) {
        de.aetherion.quests.talk.TalkUx talk = de.aetherion.quests.talk.TalkUx.get();
        if (talk == null || player == null || npc == null || !talk.enabledFor(player)
                || !LivingNpcProfile.isLiving(npc.getId())) {
            return;
        }
        java.util.List<de.aetherion.quests.npc.CastBook.Topic> topics =
                de.aetherion.quests.npc.CastBook.topics(npc.getId(), player);
        // Isle errand chip (isle.IsleErrands) — one extra reply, never a quest offer.
        de.aetherion.quests.talk.TalkUx.Choice errand =
                de.aetherion.quests.isle.IsleErrands.chip(player, npc, () -> offerTopics(player, npc));
        if (topics.isEmpty() && errand == null) {
            return;
        }
        java.util.Set<String> asked = askedTopics.computeIfAbsent(player.getUniqueId(), k -> new java.util.HashSet<>());
        java.util.List<de.aetherion.quests.talk.TalkUx.Choice> choices = new ArrayList<>();
        if (errand != null) {
            choices.add(errand);
        }
        for (de.aetherion.quests.npc.CastBook.Topic topic : topics) {
            String key = npc.getId() + ":" + topic.label();
            if (asked.contains(key) || choices.size() >= 3) {
                continue;
            }
            choices.add(new de.aetherion.quests.talk.TalkUx.Choice(
                    topic.label(),
                    net.kyori.adventure.text.format.NamedTextColor.AQUA,
                    () -> {
                        asked.add(key);
                        for (String line : topic.lines()) {
                            LivingNpcProfile.say(player, npc, line);
                        }
                        // Topics come back as soon as the answer has typed out.
                        long after = DialogPace.untilReplies(player);
                        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                            de.aetherion.quests.talk.TalkUx t = de.aetherion.quests.talk.TalkUx.get();
                            if (player.isOnline() && t != null && t.isTalkingWith(player, npc.getId())
                                    && !t.hasChips(player) && !isSpeaking(player)) {
                                offerTopics(player, npc);
                            }
                        }, after);
                    },
                    false,
                    topic.label()
            ));
        }
        if (choices.isEmpty()) {
            return;
        }
        String byeLabel = de.aetherion.quests.lang.LangPack.ui(player, "talk_ux.bye", "Bye.");
        choices.add(new de.aetherion.quests.talk.TalkUx.Choice(
                byeLabel,
                net.kyori.adventure.text.format.NamedTextColor.GRAY,
                () -> {
                    String bye = de.aetherion.quests.npc.CastBook.farewell(npc.getId(), player);
                    if (bye != null) {
                        LivingNpcProfile.say(player, npc, bye);
                    }
                },
                false,
                byeLabel
        ));
        talk.choices(player, npc.getId(), npc.getName(), choices);
    }



    /*
     * =========================================================
     * NPC QUEST LADEN
     * =========================================================
     */

    private Quest getNPCQuest(
            QuestNPC npc
    ) {


        String questId =
                npc.getQuestId();


        if (questId == null
                || questId.isEmpty()) {

            return null;

        }


        return findQuest(
                questId
        );

    }



    /*
     * =========================================================
     * QUEST SUCHEN
     * =========================================================
     */

    private Quest findQuest(
            String questId
    ) {


        for (Quest quest :
                questManager.getQuests()) {


            if (quest == null) {

                continue;

            }


            if (quest.getId()
                    .equalsIgnoreCase(
                            questId
                    )) {

                return quest;

            }

        }


        return null;

    }



    /*
     * =========================================================
     * DIALOGDATEN
     * =========================================================
     *
     * Hier liegen ausschließlich die neuen
     * Egon-/Quartermaster-Dialoge.
     *
     * Keine alten Fisherman-/Blacksmith-Dialoge.
     *
     * =========================================================
     */

    private String[] getDialogLines(
            String dialogId,
            Player player
    ) {

        // Main story beats ("Das Schlaflied") — EN in StoryLines, DE in dialogs.story_<npc>.*
        if (dialogId.startsWith("story_")) {
            String[] story = de.aetherion.quests.story.StoryLines.lines(player, dialogId);
            if (story != null) {
                return story;
            }
        }
        // Origin island cast (SAITAMA pass) — EN in isle.IsleLines, DE in dialogs.<id>_intro.
        String[] isle = de.aetherion.quests.isle.IsleLines.intro(dialogId);
        if (isle != null) {
            return isle;
        }

        /*
         * =====================================================
         * EGON
         * =====================================================
         */

        if (dialogId.equalsIgnoreCase(
                "egon_intro"
        )) {

            return new String[] {
                    "Egon. I kit out rookies, {player}. Ten oak and the kit is yours.",
                    "The §eForager§f up the hill lends you an axe."
            };

        }



        /*
         * =====================================================
         * QUARTERMASTER
         * =====================================================
         */

        if (dialogId.equalsIgnoreCase(
                "quartermaster_intro"
        )) {

            return new String[] {
                    "Quartermaster. I need §e20 coal§f from the §eOre Ridge§f, the hill past the little market.",
                    "The yellow arrow up top shows the way."
            };

        }


        if (dialogId.equalsIgnoreCase("hunter_intro")) {
            return new String[] {
                    "Farm's getting loud. Too many cows wandering around.",
                    "Take down five of them.",
                    "Come back when the place is quieter."
            };
        }

        if (dialogId.equalsIgnoreCase("lumberjack_intro")) {
            return new String[] {
                    "Egon wants ten oak logs. For that you need an axe, and I'm the Forager.",
                    "Felling is simple: hit the trunk with your axe. Every hit cuts the notch deeper.",
                    "Now and then a spot on the trunk glows gold. Hit it and that hit counts double.",
                    "When the notch is through, the tree falls away from you. Better axes need fewer hits.",
                    "Watch me do one. Then the axe is yours, and Egon gets his oak."
            };
        }

        if (dialogId.equalsIgnoreCase("farmer_intro")) {
            return farmerIntroLines(player);
        }

        if (dialogId.equalsIgnoreCase("craftsman_intro")) {
            return craftsmanIntroLines(player);
        }

        if (dialogId.equalsIgnoreCase("collector_intro")) {
            return new String[] {
                    "I like shiny things. You like rewards. Easy deal.",
                    "Mine me three diamonds."
            };
        }

        if (dialogId.equalsIgnoreCase("fisher_intro")) {
            return new String[] {
                    "Tackle. I teach fishing on this pier, {player}.",
                    "Cast your rod into the water and wait. When a fish bites, a bar appears.",
                    "Reel in as soon as it turns green: §eREEL§f. Miss the green and the fish is gone.",
                    "Catch §efive§f fish, then come back. The Fishmonger sells rods."
            };
        }

        if (dialogId.equalsIgnoreCase("fishmonger_intro")) {
            return new String[] {
                    "Fresh fish, fishing rods and starter armour. Have a look, {player}!"
            };
        }

        if (dialogId.equalsIgnoreCase("foreman_intro")) {
            return foremanIntroLines(player);
        }

        if (dialogId.equalsIgnoreCase("surveyor_intro")) {
            return new String[] {
                    "Ore trolls crawl out of the veins here. Knock one down for a blueprint page.",
                    "Bring the page, I stamp it into a tool. That opens the §6Mining pad§f."
            };
        }

        if (dialogId.equalsIgnoreCase("merchant_intro")) {
            return new String[] {
                    "World chests. Not just this crate — they spawn all over.",
                    "Rarer chest, better loot. Exploring pays.",
                    "Talking to me unlocks them. Sample's beside me anytime, {player}."
            };
        }

        if (dialogId.equalsIgnoreCase("lark_intro")) {
            return new String[] {
                    "Lark. Pets are my thing. And that one's my parrot, not yours.",
                    "Wild pets live in their own habitats around the island. Some roam right here on the fields.",
                    "Hold a §eCatch Sphere§f, look at a wild pet and §eright-click§f to throw it.",
                    "Equip your catch in Journal › Character › Pets. It follows you, fights with you and levels with you.",
                    "Catch §eone§f, then come back to me."
            };
        }

        if (dialogId.equalsIgnoreCase("miner_intro")) {
            return new String[] {
                    "WOAH!",
                    "Don't startle me like that...",
                    "I was just here, mining my own business...",
                    "But then I heard those sounds... AAAH!",
                    "Could you go and check out where they come from? I'll pay you handsomely!"
            };
        }

        if (dialogId.equalsIgnoreCase("chicken_keeper_intro")) {
            return new String[] {
                    "Hello! I keep the chickens of Clucksworth. Well, most of them.",
                    "My biggest one, McNugget, got out again. He's somewhere out on the farmlands, and he's enormous.",
                    "If you meet him, don't look him in the eye. He takes that as a challenge."
            };
        }

        if (dialogId.equalsIgnoreCase("tollkeeper_intro")) {
            return new String[] {
                    "Hello! This bridge used to have a toll, until a troll moved in under the old crossings."
            };
        }

        if (dialogId.equalsIgnoreCase("dockhand_intro")) {
            return new String[] {
                    "The water has been acting strange lately. Fishermen come home covered in ink."
            };
        }

        if (dialogId.equalsIgnoreCase("ash_scout_intro")) {
            return new String[] {
                    "Hello. I watch the wastes out here and keep an eye on the archers.",
                    "Skuldugery shoots burning arrows at anyone who comes too close. He loves an audience.",
                    "If you head out there, keep moving and stay behind cover. And count your arrows, I always do."
            };
        }

        if (dialogId.equalsIgnoreCase("colossus_scholar_intro")) {
            return new String[] {
                    "It walks. That's the whole thesis.",
                    "The Aether Colossus is not a metaphor. Sadly.",
                    "Knock it over. I'll write you down as a primary source."
            };
        }

        if (dialogId.equalsIgnoreCase("veil_priest_intro")) {
            return new String[] {
                    "Aetherion is bored. That is a weather report.",
                    "It asked for a challenger. You look... available.",
                    "Win, and I'll pay you like you meant to survive. Lose, and it gets a story."
            };
        }

        if (dialogId.equalsIgnoreCase("patch_intern_intro")) {
            return new String[] {
                    "Welcome to Support. Your estimated wait time is Sir Balthazar.",
                    "He froze the last three people who asked for a status update. Politely.",
                    "Close the ticket. Permanently. I'll pay you in diamond blocks so you stop emailing."
            };
        }

        if (dialogId.equalsIgnoreCase("void_janitor_intro")) {
            return new String[] {
                    "The lobby is a crime scene. The crime is trash.",
                    "The Lobby Cleaner vacuumed three interns and a rumor. Do not ask which was louder.",
                    "Unplug it. Two compacted diamond blocks. I found them in Lost and Found. Obviously."
            };
        }

        if (dialogId.equalsIgnoreCase("fuse_intro")) {
            return new String[] {
                    "Sparky is employee of the month. Nobody voted. The clipboard melted.",
                    "It clocks in as lightning and clocks out as a hole in the guild quarry.",
                    "Turn it off. Two compacted diamond blocks. HR already signed. In soot."
            };
        }

        if (dialogId.equalsIgnoreCase("claims_adjuster_intro")) {
            return new String[] {
                    "Baron von Wurm ate a quarry. Then billed us for the chew marks.",
                    "The form has a box for 'swallowed whole.' We checked. Twice.",
                    "Kill the worm. Compacted diamond blocks. That's the settlement. Don't appeal."
            };
        }

        if (dialogId.equalsIgnoreCase("repo_agent_intro")) {
            return new String[] {
                    "The Insolvent Wither declared bankruptcy. On other people's skulls.",
                    "Collections sent me. I sent you. This is called delegation. Also cowardice.",
                    "Foreclose the wither. Two compacted diamond blocks. If anyone asks, we never met."
            };
        }

        if (dialogId.equalsIgnoreCase("vex_intro")) {
            return new String[] {
                    "Sergeant Vex. Ten hostiles past the §cBorderlands§f gate, any kind.",
                    "Armour on, blade in hand. Move, {player}."
            };
        }

        if (dialogId.equalsIgnoreCase("booster_tutor_intro")) {
            return new String[] {
                    "Ah, a new face! I'm Temper. In my forge, good gear becomes great gear.",
                    "Boosters make an item better at one thing: more damage, more health, more wood per tree.",
                    "You socket them at the §eAnvil§f. There's one right here, and you carry one in your Journal.",
                    "Item on top, booster into a free slot below. Taking it out is one click. Nothing breaks.",
                    "For a start I'll give you one of every kind. Try what suits you!",
                    "New boosters are made in the §eRecipe Book§f. And your Journal remembers the rest."
            };
        }

        if (dialogId.equalsIgnoreCase("rite_keeper_intro")) {
            return new String[] {
                    "I'm the Rite Warden. I call up the old bosses of the Borderlands. You put them down.",
                    "I tie you a spirit catcher: what you kill out here leaves its essence in it. Fifteen fill a vial, a §cBorderlands Spirit§f, and the arrow leads you to the altar.",
                    "Hold the vial and right-click the grey powder. Ten seconds later the boss is there. Beat it once and you've passed."
            };
        }

        if (dialogId.equalsIgnoreCase("arena_proctor_intro")) {
            return new String[] {
                    "Proctor. This ring used to mean something. Then people got careful.",
                    "Borderlands vials are the starter kit. The Crypt brews a stronger strain.",
                    "Bring me a Crypt vial, {player}. I'll study it. Carefully. Probably."
            };
        }

        if (dialogId.equalsIgnoreCase("ledger_intro")) {
            return new String[] {
                    "Miss Ledger, Capital records. Let me show you how you grow here.",
                    "Everything you do trains a skill: chopping trains Foraging, digging Mining, fighting Combat.",
                    "All your skills together raise your §eLevel§f. And skills open §dtalents§f.",
                    "Open Journal › Character › §dSkills§f and put one talent into a free slot.",
                    "Talents grow with their skill. More slots open at Level 5, 10, 20 and beyond.",
                    "Then look at your §eCodex§f, top-left. It counts trees, ores and kills, and pays coins.",
                    "Do both, {player}, and you get my stamp."
            };
        }

        if (dialogId.equalsIgnoreCase("rook_intro")) {
            return new String[] {
                    "Hello, I'm Rook. I prepare adventurers for the dungeons under the island.",
                    "Before I take anyone down there, I need ten bones. Think of it as homework: if you can't handle skeletons up here, you can't handle them down there.",
                    "Bring me the bones, and I'll tell you everything I know about surviving a dungeon."
            };
        }

        if (dialogId.equalsIgnoreCase("gate_warden_intro")) {
            return new String[] {
                    "I kept the Borderlands gate for years. The road past it is closed: the Pathwarden stood on it, and nobody got past him.",
                    "He's slow, he's patient, and he's ended a lot of brave careers.",
                    "He doesn't walk the road in the open any more. Bring a Crypt Spirit from the Crypt's dead, and the Proctor here will call him into the ring.",
                    "If you think you're strong enough, go and move him. If not, there's no shame in waiting a while longer."
            };
        }

        if (dialogId.equalsIgnoreCase("bench_cynic_intro")) {
            return new String[] {
                    "Please don't sit down. This bench is mine, and I'm very particular about it.",
                    "If you want to be useful, bring me eight pieces of rotten flesh. It's for my research, and no, I won't explain.",
                    "Bring them, and then you can go back to enjoying the fountain. I'll stay here and enjoy nothing."
            };
        }

        if (dialogId.equalsIgnoreCase("dust_intro")) {
            return new String[] {
                    "Hi! I'm Dust. I build and fix the paths between the Capital and everywhere else.",
                    "Right now I need thirty cobblestone. Roads don't grow by themselves, unfortunately.",
                    "Bring me the stone and I'll put it to good use. Next time you walk somewhere nice, you might be walking on your own cobble."
            };
        }

        // Retired errands (2026-11-29): one line of who they are, and where a newcomer goes next.
        if (dialogId.equalsIgnoreCase("quartermaster_flavor")) {
            return new String[] {
                    "Quartermaster. Harbour stores. Crates in, crates out, and no list ever adds up.",
                    "Fresh off the ferry? The §eCraftsman§f at Temper's forge on the Mines road makes your next pick."
            };
        }

        if (dialogId.equalsIgnoreCase("hunter_flavor")) {
            return new String[] {
                    "The herds live in their pens now. Fewer stampedes. More paperwork.",
                    "Want a real hunt? §cSergeant Vex§f at the Borderlands gate has more than cows."
            };
        }

        if (dialogId.equalsIgnoreCase("farmer_flavor")) {
            return farmerCompletedLines(player);
        }

        if (dialogId.equalsIgnoreCase("bench_cynic_flavor")) {
            return new String[] {
                    "Please don't sit down. This bench is mine, and I'm very particular about it.",
                    "The fountain is fine. I've checked. Every day, for fifteen years."
            };
        }

        if (dialogId.equalsIgnoreCase("dust_flavor")) {
            return new String[] {
                    "Hi! I'm Dust. I build and fix the paths between the Capital and everywhere else.",
                    "One day there'll be a stone path from the harbour to the summit. I'll be the first to walk it."
            };
        }

        if (dialogId.equalsIgnoreCase("lark_intro_grad")) {
            return new String[] {
                    "Lark. Pets are my thing. And that one's my parrot, not yours.",
                    "You caught one on Morningbell? Good. Out here the wild ones live in their own corners: woods, meadows, coast.",
                    "Journal › Character › Pets says who lives where. Catch §eone§f wild one out here, then come back to me."
            };
        }

        if (dialogId.equalsIgnoreCase("fry_gossip_intro")) {
            return new String[] {
                    "Hey there! I run the fry stand by the fish market, and I hear everything that happens in this harbour."
            };
        }

        if (dialogId.equalsIgnoreCase("dock_whisper_intro")) {
            return new String[] {
                    "Hello. People call me Dock Whisper, because I talk to the water. Sometimes it talks back.",
                    "Tackle on the pier teaches you to fish. On rare days your line glows purple. That's a Mythic Water Dragon, and only you can catch it.",
                    "And if you ever fish up a strange old vial, don't shake it and don't open it. Bring it to someone who knows."
            };
        }

        if (dialogId.equalsIgnoreCase("larder_intro")) {
            return new String[] {
                    "Hello! I run the Capital's pantry, and right now it's looking very empty.",
                    "I need three Compressed Wheat. Press farm wheat together and you'll get it.",
                    "Bring me three, and I'll reward you with a booster and some coins. Hungry people will thank you too."
            };
        }

        if (dialogId.equalsIgnoreCase("pet_scout_intro")) {
            return new String[] {
                    "Hi! Lark hands out catch spheres to everyone, but I want to see who can actually use one.",
                    "Catch me a wild pig with a sphere. Just one, and alive please, not as dinner.",
                    "Come back when your pocket starts oinking."
            };
        }

        if (dialogId.equalsIgnoreCase("ore_ledger_intro")) {
            return new String[] {
                    "Hello. I don't mine myself. I keep the records of everything that comes out of this ridge.",
                    "If your Mining skill is level eight or higher, I have work for you.",
                    "Bring me three Compressed Coal, the real thing, and I'll pay you well and close this month's books."
            };
        }

        if (dialogId.equalsIgnoreCase("timber_clerk_intro")) {
            return new String[] {
                    "Hello! I keep track of every tree that gets cut in Eastwood.",
                    "If your Foraging skill is level eight or higher, I could use your help.",
                    "Bring me five Compressed Oak Logs. I'll pay you, and I'll make sure we plant new trees for every one we take."
            };
        }

        if (dialogId.equalsIgnoreCase("canopy_clerk_intro")) {
            return new String[] {
                    "I want isle wood — compressed. Not harbour leftovers.",
                    "Foraging §e5§f. Then one Compressed Oak, one Birch, one Spruce.",
                    "Three samples. Fat payout. Then go chop, {player}."
            };
        }

        if (dialogId.equalsIgnoreCase("dock_scaler_intro")) {
            return new String[] {
                    "I'm the Dock Scaler. I weigh and record every fish that comes into this harbour.",
                    "If your Fishing skill is level ten or higher, I have a job for you.",
                    "Bring me three Compressed Cod for my samples. I pay properly, and my clipboard will finally be happy."
            };
        }

        if (dialogId.equalsIgnoreCase("sphere_proctor_intro")) {
            return new String[] {
                    "Hello! Pigs are for beginners. I test the next step: cows.",
                    "You need level five, and then you catch me one cow in a sphere. Alive, please.",
                    "Do that, and you're officially a proper catcher. I'll even write it down."
            };
        }

        if (dialogId.equalsIgnoreCase("quarry_broker_intro")) {
            return new String[] {
                    "Hello. I decide who gets into the Builders' Guild, and I'm very picky.",
                    "You'll need level twenty before I even look at you.",
                    "Then bring me one Compacted Cobblestone. Not compressed, compacted. That brick proves you're serious about building."
            };
        }

        if (dialogId.equalsIgnoreCase("slag_poet_intro")) {
            return new String[] {
                    "Hello! I mine on Ore Ridge, and in my free time I write poems about it."
            };
        }

        if (dialogId.equalsIgnoreCase("bait_theory_intro")) {
            return new String[] {
                    "I've been testing bait on this pier for eleven years. Worms, bread, cheese, you name it.",
                    "Dock Whisper listens to the water, Dock Scaler weighs the fish, and I figure out what they want for dinner.",
                    "My advice: cast calmly, wait longer than you think, and never fish in a bad mood. The fish can tell."
            };
        }

        if (dialogId.equalsIgnoreCase("stall_crumb_intro")) {
            return new String[] {
                    "Fresh bread! Well, today's bread is fresh. Yesterday's is cheaper.",
                    "I bake every morning before the sun is up. The whole harbour eats my loaves, even the Quartermaster.",
                    "If you're heading out to work, take some bread with you. Hungry people make bad decisions."
            };
        }

        if (dialogId.equalsIgnoreCase("stall_tack_intro")) {
            return new String[] {
                    "Nails, rope, twine, buckles. I sell all the little things you forget until you need them.",
                    "The miners up on Ore Ridge wear out their tools fast. Most of them stop here first.",
                    "Have a look around. If I don't have it, you probably don't need it."
            };
        }

        if (dialogId.equalsIgnoreCase("stall_brine_intro")) {
            return new String[] {
                    "Salt for fish, salt for meat, salt for soup. Salt makes everything better.",
                    "Tackle sells you the rod. I sell you the reason your fish tastes like something.",
                    "One pinch on your catch tonight, and you'll be back tomorrow for a whole jar."
            };
        }

        if (dialogId.equalsIgnoreCase("farm_isle_guide_intro")) {
            return new String[] {
                    "The Farming Isle is down the road: long rows, better soil.",
                    "Pad at the bottom. §aElsie§f teaches the rest. Arrow's on it.",
                    "The Farmer next door thinks he's the real farmer. Cute."
            };
        }

        if (dialogId.equalsIgnoreCase("forage_pad_guide_intro")) {
            return new String[] {
                    "Slime pad → Foraging Isle. Jump. Don't overthink it.",
                    "Same felling as here — the isle just has bigger trees, and they keep score.",
                    "§aMiss Canopy§f teaches the isle. Follow the arrow, {player}."
            };
        }

        if (dialogId.equalsIgnoreCase("eldervale_welcome_intro")) {
            return new String[] {
                    "Welcome to Eldervale, {player}.",
                    "Mining island. Deep rock, thin air.",
                    "Mind the edge. Nobody's found the bottom yet."
            };
        }

        if (dialogId.equalsIgnoreCase("eldervale_upgrade_intro")) {
            return new String[] {
                    "Blueprint forge. Tool plus Upgrade Stone. That's the whole trick.",
                    "Tier II, III, IV — stones get nasty expensive. Fast."
            };
        }

        if (dialogId.equalsIgnoreCase("isle_clerk_intro")) {
            // After the old seal (story stage 3+) Deed admits he went looking.
            if (de.aetherion.quests.story.StoryState.stageOf(player) >= 3) {
                return de.aetherion.quests.lang.LangPack.dialogs(player, "isle_clerk_intro.after_seal", new String[] {
                        "Your island is in your Journal, {player}. Slot nine. Same as ever.",
                        "Kingdom of Eldervale. I looked it up after you left.",
                        "Then someone from the Registry told me to stop looking. So I stopped."
                });
            }
            return de.aetherion.quests.lang.LangPack.dialogs(player, "isle_clerk_intro.default", new String[] {
                    "Personal island unlocks at Level §e20§f.",
                    "Journal › Company › Island. Claim it there. I don't do paperwork.",
                    "A clerk who doesn't do paperwork. Yes. I know."
            });
        }

        if (dialogId.equalsIgnoreCase("dungeon_gate_intro")) {
            return new String[] {
                    "That portal's the Dungeon Gate. It drops you on the dungeon hub — instances, floors, keepers.",
                    "Walk through when you're geared. The other side sends you back to Capital."
            };
        }

        if (dialogId.equalsIgnoreCase("living_test_intro")) {
            return new String[] {
                    "If you can read this, the living NPC pipeline works.",
                    "Player skin, looks at you, no glow. Villagers stay as they are.",
                    "Poke the team when you're ready to migrate the rest."
            };
        }

        if (dialogId.equalsIgnoreCase("rivet_intro")) {
            return new String[] {
                    "Hello there! I'm Rivet. I keep the ships in this harbour from falling apart."
            };
        }

        if (dialogId.equalsIgnoreCase("bar_whisper_intro")) {
            return new String[] {
                    "Psst. {player}. Bottom of your screen — that bar. Your §bLevel§f.",
                    "Stats, unlocks, new places… most of this world opens through it.",
                    "Keep playing. The bar notices."
            };
        }

        if (dialogId.equalsIgnoreCase("vince_intro")) {
            return new String[] {
                    "Casino's right behind me. Pick a machine. Don't cry on the felt."
            };
        }

        if (dialogId.equalsIgnoreCase("town_crier_intro")) {
            // Story stage 5+: the Fading is back in the market; Hollis still shouts, quieter.
            if (de.aetherion.quests.story.StoryState.stageOf(player) >= 5) {
                return de.aetherion.quests.lang.LangPack.dialogs(player, "town_crier_intro.quiet_news", new String[] {
                        "Hear ye… {player}. Quieter news today.",
                        "A woman in the market forgot her own name this morning. Just stood there.",
                        "I shouted it anyway. That's the job. Didn't feel like news, though."
                });
            }
            return de.aetherion.quests.lang.LangPack.dialogs(player, "town_crier_intro.default", new String[] {
                    "Hear ye, hear ye! {player} approaches! Probably on purpose!",
                    "Hollis. Town Crier. If it's news, I shout it. If it isn't, I shout it anyway.",
                    "Today: the harbour stands, the bells rang on time, nobody fell in."
            });
        }

        if (dialogId.equalsIgnoreCase("street_sweeper_intro")) {
            return new String[] {
                    "Bram. I sweep. Mind the pile, {player}, that's a morning's work."
            };
        }

        if (dialogId.equalsIgnoreCase("lamp_lighter_intro")) {
            boolean night = player != null && player.getWorld().getTime() > 12000L && player.getWorld().getTime() < 23000L;
            // Story stage 4+ (the queen's letters): Wick remembers who wrote the lamp law.
            if (de.aetherion.quests.story.StoryState.stageOf(player) >= 4) {
                return night
                        ? de.aetherion.quests.lang.LangPack.dialogs(player, "lamp_lighter_intro.night_queen", new String[] {
                                "Evening, {player}. Lamps are lit. All of them.",
                                "Old law from a queen, my gran said. So the children wouldn't be afraid.",
                                "Nobody remembers her name. The lamps do the remembering."
                        })
                        : de.aetherion.quests.lang.LangPack.dialogs(player, "lamp_lighter_intro.day_queen", new String[] {
                                "Morning, {player}. Glass is clean. Wicks are trimmed.",
                                "My gran said the lamp law came from a queen. Never said which one.",
                                "Doesn't matter who wrote it. Dark's still dark."
                        });
            }
            return night
                    ? de.aetherion.quests.lang.LangPack.dialogs(player, "lamp_lighter_intro.night", new String[] {
                            "Evening, {player}. Wick. Lamps are my business.",
                            "Every lantern in the harbour stays lit till dawn. Old law.",
                            "Stay in the light. That's what it's for."
                    })
                    : de.aetherion.quests.lang.LangPack.dialogs(player, "lamp_lighter_intro.day", new String[] {
                            "Morning, {player}. Wick. Lamplighter.",
                            "Daytime's my off-shift. I polish glass and trim wicks.",
                            "Find me after sunset. That's when the job starts."
                    });
        }

        if (dialogId.equalsIgnoreCase("liquidator_intro")) {
            return new String[] {
                    "Crystal desk. Buy, sell, or melt mats into Aether Crystals.",
                    "Crystals come from the official shop — or as level rewards."
            };
        }

        // Items service desks: the click opens the shop (NpcListener); these only show if a dialog is asked for.
        if (dialogId.equalsIgnoreCase("trader_intro")) {
            return new String[] {"Resources in, coins out. Gear goes next door."};
        }
        if (dialogId.equalsIgnoreCase("gear_trader_intro")) {
            return new String[] {"Starter gear at an honest price. I buy old gear back."};
        }
        if (dialogId.equalsIgnoreCase("fence_intro")) {
            return new String[] {"Boss uniques. Receipts first. Then we talk markup."};
        }
        if (dialogId.equalsIgnoreCase("bazaar_intro")) {
            return new String[] {"Bazaar. List your resources, buy someone else's."};
        }
        if (dialogId.equalsIgnoreCase("auction_house_intro")) {
            return new String[] {"Auction House. Gear and tools, buyout only."};
        }

        if (dialogId.equalsIgnoreCase("amethyst_mines_guide_intro")) {
            return new String[] {
                    "Crystal Guide. The Amethyst Mine is through me — geodes, Resonance, Heartstones.",
                    "Ready? I'll drop you at the violet hub. /amethyst works the same."
            };
        }



        /*
         * =====================================================
         * UNKNOWN DIALOG
         * =====================================================
         */

        return new String[0];

    }

    private static boolean holdsCryptSpirit(Player player) {
        try {
            Class<?> rite = Class.forName("de.aetherion.items.world.BorderlandsRiteService");
            Object held = rite.getMethod("playerHoldsCryptSpirit", Player.class).invoke(null, player);
            return held instanceof Boolean bool && bool;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }

    private static boolean isColosseumTaught(Player player) {
        try {
            Class<?> gateCl = Class.forName("de.aetherion.items.world.ColosseumGateService");
            Object gate = gateCl.getMethod("get").invoke(null);
            if (gate == null) {
                return false;
            }
            Object taught = gateCl.getMethod("isTaught", Player.class).invoke(gate, player);
            return taught instanceof Boolean bool && bool;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }

    private void startColosseumEscort(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (isColosseumTaught(player)) {
            LivingNpcProfile.say(player, "arena_proctor", "Proctor", "You've already had the tour. Use the glowing mark.");
            return;
        }
        try {
            Class<?> rite = Class.forName("de.aetherion.items.world.BorderlandsRiteService");
            Object vialObj = rite.getMethod("findCryptSpirit", Player.class).invoke(null, player);
            if (!(vialObj instanceof ItemStack vial) || vial.getAmount() <= 0) {
                LivingNpcProfile.say(player, "arena_proctor", "Proctor", "Bring the Crypt vial when you're ready.");
                return;
            }
            String bossId = "pathwarden";
            try {
                Object bid = rite.getMethod("spiritBossId", ItemStack.class).invoke(null, vial);
                if (bid instanceof String s && !s.isBlank()) {
                    bossId = s;
                }
            } catch (ReflectiveOperationException ignored) {
            }
            vial.setAmount(vial.getAmount() - 1);

            // Unlock soft gate.
            try {
                Class<?> gateCl = Class.forName("de.aetherion.items.world.ColosseumGateService");
                Object gate = gateCl.getMethod("get").invoke(null);
                if (gate != null) {
                    gateCl.getMethod("unlock", Player.class).invoke(gate, player);
                }
            } catch (ReflectiveOperationException ignored) {
            }

            org.bukkit.World world = Bukkit.getWorld("world");
            if (world == null) {
                player.sendMessage("§cColosseum world offline.");
                return;
            }
            // Pad coords — same as ColosseumArena in Items.
            Location pad = new Location(world, -362.5, 66.0, -110.5);
            LivingNpcService living = de.aetherion.quests.AetherionQuests.getInstance() != null
                    ? de.aetherion.quests.AetherionQuests.getInstance().getLivingNpcService()
                    : null;
            if (living == null || !living.available()) {
                player.sendMessage("§cProctor walk offline (FancyNpcs).");
                return;
            }
            // If a prior walk left him locked, clear so the demo can run once.
            if (living.isMovementLocked("arena_proctor")) {
                living.setMovementLocked("arena_proctor", false);
            }
            final String spawnBoss = bossId;
            LivingNpcProfile.say(player, "arena_proctor", "Proctor", "Let's look at the ring. I'll check the vial on the way.");
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.1f);
            // Walk pace + stay at pad through spill + 10s summon before walking home.
            boolean ok = living.scriptWalk(
                    "arena_proctor",
                    pad,
                    0.14,
                    // Leave mid-countdown — before the boss lands.
                    20L * 5L,
                    () -> {
                        spillColosseum(player, spawnBoss);
                        Bukkit.getScheduler().runTaskLater(plugin, () -> {
                            if (player.isOnline()) {
                                LivingNpcProfile.say(player, "arena_proctor", "Proctor", "Absolutely not. Hazard pay's a myth. §fThat's a §cyou §fproblem. Bye.");
                            }
                        }, 20L * 4L);
                    }
            );
            if (!ok) {
                player.sendMessage("§cProctor could not start walking.");
                spillColosseum(player, spawnBoss);
            }
        } catch (ReflectiveOperationException | NoClassDefFoundError ex) {
            player.sendMessage("§cCould not start the Colosseum escort.");
            plugin.getLogger().warning("Colosseum escort failed: " + ex.getMessage());
        }
    }

    private void spillColosseum(Player player, String bossId) {
        try {
            Class<?> escort = Class.forName("de.aetherion.items.world.ColosseumEscortService");
            Object service = escort.getMethod("get").invoke(null);
            if (service == null) {
                player.sendMessage("§cColosseum spill offline.");
                return;
            }
            escort.getMethod("spillAtPad", Player.class, String.class).invoke(service, player, bossId);
        } catch (ReflectiveOperationException | NoClassDefFoundError ex) {
            plugin.getLogger().warning("Colosseum spill failed: " + ex.getMessage());
            player.sendMessage("§cSpill failed.");
        }
    }


    /**
     * Mini chat after the NPC's quest is done. Keep short. Egon is GUI-only.
     */
    private String[] getCompletedLines(String npcId, Player player) {
        if (npcId == null || npcId.isBlank()) {
            return new String[0];
        }

        return switch (npcId.toLowerCase()) {
            case "quartermaster" -> new String[] {
                    "Coal's filed, {player}. Mines teleport stays open — §e/mines§f.",
                    "Next: the §eShaft Foreman§f at the Mines."
            };
            case "hunter" -> new String[] {
                    "First blood's filed. Don't get sentimental about it.",
                    "Next time bring bigger problems. Or quieter footsteps."
            };
            case "lumberjack" -> new String[] {
                    "You know the notch already. Good. The big trees stand in Eastwood and Southwood.",
                    "Better axes need fewer hits. The Recipe Book has them."
            };
            case "egon" -> QuestStoryGate.questCompleted(player, questManager, "forge_coal")
                    ? de.aetherion.quests.lang.LangPack.completed(player, "egon.after_coal", new String[] {
                            "Kit holding up, {player}? Good. Don't tell me if it isn't.",
                            "Pier's quiet. §bTackle§f fishes off the end, if you fancy a rod."
                    })
                    // Mid-orientation the Quartermaster's desk is shut (side road after the stamp): point at the spine.
                    : !QuestStoryGate.tutorialDone(player, questManager)
                    ? de.aetherion.quests.lang.LangPack.completed(player, "egon.orientation", new String[] {
                            "Your next stop's on the §eyellow bar up top§f. Trust it more than me.",
                            "Lost? Journal › Atlas › §eTeleports§f › Capital. §dMiss Ledger§f sorts you out."
                    })
                    : de.aetherion.quests.lang.LangPack.completed(player, "egon.default", new String[] {
                            "Welcome ashore, {player}. Nobody sails over unprepared, and you didn't.",
                            "Next: the §eCraftsman§f at Temper's forge on the Mines road. Your pick gets better there."
                    });
            case "farmer" -> farmerCompletedLines(player);
            case "ledger" -> de.aetherion.quests.lang.LangPack.completed(player, "ledger_spine", new String[] {
                    "Your first talent is in. Next: §eTemper§f, §dLark§f, then §cSergeant Vex§f.",
                    "Come back after all three, {player}."
            });
            case "lark" -> QuestStoryGate.tutorialDone(player, questManager)
                    ? de.aetherion.quests.lang.LangPack.completed(player, "lark.graduate", new String[] {
                            "{player}! Your pet still likes you. Pistachio's jealous.",
                            "Wild ones roam the fields. Catch more when you're curious."
                    })
                    : de.aetherion.quests.lang.LangPack.completed(player, "lark.default", new String[] {
                            "Catch done. Your pet likes you. Probably.",
                            "§cSergeant Vex§f at the Borderlands gate next, then §eMiss Ledger§f's stamp."
                    });
            case "craftsman", "blacksmith" -> QuestStoryGate.questCompleted(player, questManager, "first_shift")
                    && !playerHasItemId(player, "mining_pickaxe_2")
                    && !ironPickShown(player)
                    ? de.aetherion.quests.lang.LangPack.completed(player, "craftsman.iron_recipe", new String[] {
                            "Brought the Foreman's iron? Mining Pickaxe 2: your pick in the middle, iron above and below, coal left and right.",
                            "Sixteen in each slot. Then show it to me."
                    })
                    : QuestStoryGate.questCompleted(player, questManager, "first_shift")
                    ? de.aetherion.quests.lang.LangPack.completed(player, "craftsman.after_shift", new String[] {
                            "Hm. {player}. Pick holding up? Good.",
                            "The Recipe Book grows as you do. Check it now and then."
                    })
                    : de.aetherion.quests.lang.LangPack.completed(player, "craftsman.default", new String[] {
                            "Nice pick, {player}. You're set for the Mines.",
                            "Next: §eShaft Foreman§f. Keep the Recipe Book handy — new pages show up later."
                    });
            case "collector" -> new String[] {
                    "Shiny things received. My shelf is smug. You're dismissed.",
                    "Mine deeper if you miss the sound of rock judging you."
            };
            case "fisher", "fisherman" -> new String[] {
                    "Catch counted. Line's clear. Sea's still full.",
                    "Peek at your rod sometime — certain tools level up around here."
            };
            case "fishmonger" -> new String[] {
                    "Shop's open. Talk to me anytime to browse."
            };
            case "foreman" -> QuestStoryGate.questCompleted(player, questManager, "lesson_boost")
                    ? de.aetherion.quests.lang.LangPack.completed(player, "foreman.after_boost", new String[] {
                            "Mine's still there, {player}. So's the dust.",
                            "Deeper veins pay better. Deeper veins also bite."
                    })
                    : de.aetherion.quests.lang.LangPack.completed(player, "foreman.default", new String[] {
                            "Shift's closed. Next: §eTemper§f, on the road to Capital.",
                            "One booster before talents. Trust the order."
                    });
            case "booster_tutor" -> QuestStoryGate.questCompleted(player, questManager, "lesson_manager")
                    ? de.aetherion.quests.lang.LangPack.completed(player, "booster_tutor.after_skills", new String[] {
                            "Socketed anything spicy lately, {player}?",
                            "The Anvil is always in your Journal. New boosters are in the §eRecipe Book§f."
                    })
                    : de.aetherion.quests.lang.LangPack.completed(player, "booster_tutor.default", new String[] {
                            "Booster's in. New boosters are in the §eRecipe Book§f anytime.",
                            "Next: §eMiss Ledger§f at Capital — your first talent. Then §dLark§f and §cSergeant Vex§f."
                    });
            case "surveyor" -> new String[] {
                    "Desk stays open. Collection up top, stamp a blueprint into its tool below.",
                    "Trolls crawl any vein in this mine. Dig when you're hungry for pages."
            };
            case "merchant" -> new String[] {
                    "Chests stay unlocked, {player}. Sample beside me, more out in the world.",
                    "Rarer chest, better loot. Open everything. Trust nothing."
            };
            case "rite_keeper" -> new String[] {
                    "Bring a vial and call them again, {player}. The altar is always open.",
                    "Want more? Crypt vials from the caves below, then the §6Proctor§f at the Colosseum. Better armour first."
            };
            case "miner" -> new String[] {
                    "Hollow Lurker's quiet. My nerves aren't. Thanks for that.",
                    "If the tunnels whisper again, I'm blaming your footsteps."
            };
            case "chicken_keeper" -> new String[] {
                    "McNugget's handled. The coop still files complaints.",
                    "Don't mention grease. Fry Gossip hears everything."
            };
            case "tollkeeper" -> new String[] {
                    "Toll's paid in troll. Bridge is smug. Keep walking.",
                    "Next crossing costs charm. You're overdrawn."
            };
            case "dockhand" -> new String[] {
                    "Ink contract closed. Squidward's a rumor again. Good.",
                    "Dock stays wet. So does my patience. Leave both alone."
            };
            case "ash_scout" -> new String[] {
                    "Ash filed. Arrows accounted for. Skuldugery's someone else's headache now.",
                    "Don't poke embers for fun. That's my job. Allegedly."
            };
            case "colossus_scholar" -> new String[] {
                    "Walking mountain: noted. Thesis: overdue. You: free.",
                    "If it stands up again, I was never here."
            };
            case "veil_priest" -> new String[] {
                    "The veil holds. Your curiosity does not. Restrain it.",
                    "Nyx keeps secrets. You keep walking."
            };
            case "patch_intern" -> new String[] {
                    "Ticket closed. Sir Balthazar patched. Intern still unpaid.",
                    "Please rate this interaction: one star, two sighs."
            };
            case "void_janitor" -> new String[] {
                    "Lost and found is empty. Lobby is judgmental. Mop is holy.",
                    "Don't track void on the tile. I just waxed existential dread."
            };
            case "fuse" -> new String[] {
                    "Overtime logged. Sparky's quiet. My shift isn't.",
                    "If something sparks, walk away. Dramatically."
            };
            case "claims_adjuster" -> new String[] {
                    "Claim denied. Then un-denied. Bureaucracy is an extreme sport.",
                    "Wormsworth stamps. You leave. Beautiful system."
            };
            case "repo_agent" -> new String[] {
                    "Check bounced. Then bounced back. Audit's done smirking.",
                    "Bring fewer IOUs next time. Bring more dignity."
            };
            case "vex" -> new String[] {
                    "Lesson steel: passed. Form: questionable. Acceptable.",
                    "Combat set and boosters before the harder waste. Then §cRite Warden§f if you want bosses."
            };
            case "rook" -> new String[] {
                    "Bones delivered. Curriculum chewed. Class dismissed.",
                    "Rook keeps receipts. You keep distance."
            };
            case "gate_warden" -> new String[] {
                    "Road's open. Gate's bored. Don't loiter like a tourist.",
                    "Closed roads reopen for people who finish jobs. Like you did."
            };
            case "bench_cynic" -> new String[] {
                    "Flesh researched. Standards unmet. Bench still occupied.",
                    "Don't sit. The disappointment is reserved."
            };
            case "dust" -> new String[] {
                    "Cobble stacked. Ambition briefly less dusty. Move along.",
                    "Maps can wait. Your feet shouldn't."
            };
            case "larder" -> new String[] {
                    "Pantry's less tragic. Wheat compressed. Ego inflated. Done.",
                    "Come back hungry, not nostalgic."
            };
            case "pet_scout" -> new String[] {
                    "Pig proof accepted. Pocket still squeals. Proud of you. Mildly.",
                    "Next catch: aim higher. Literally. Cows have altitude."
            };
            case "ore_ledger" -> new String[] {
                    "Coal audit closed. Numbers behaved. Miracle noted.",
                    "Don't forge receipts. The mountain already tried."
            };
            case "timber_clerk" -> new String[] {
                    "Stump census complete. Forest quieter. Clipboard happier.",
                    "Taxed wood only. Untaxed wood is a lifestyle I won't enable."
            };
            case "canopy_clerk" -> new String[] {
                    "Samples filed. Oak, birch, spruce — canopy approved.",
                    "Come back when the isle invents a fourth tree, {player}. Until then: chop."
            };
            case "dock_scaler" -> new String[] {
                    "Scale sample filed. Cod compressed. Clipboard still wet. Fine.",
                    "Next time bring fish that respect units."
            };
            case "sphere_proctor" -> new String[] {
                    "Bovine brief closed. Cow in custody. Midterm graded: pass.",
                    "No steak jokes. I've heard them all. Poorly."
            };
            case "quarry_broker" -> new String[] {
                    "Guild brick received. Club adjacent. Handshake imaginary.",
                    "Compacted means compacted. Come back when you forget that — I dare you."
            };
            default -> de.aetherion.quests.lang.LangPack.completed(player, "default", new String[] {
                    "We're squared. Clipboard says so.",
                    "Go make someone else's day slightly worse."
            });
        };
    }

    private static boolean ironPickShown(Player player) {
        de.aetherion.quests.AetherionQuests plugin = de.aetherion.quests.AetherionQuests.getInstance();
        return plugin != null && plugin.getPlayerQuestStorage() != null
                && plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), "craftsman_iron_pick_gift");
    }

    private String[] craftsmanIntroLines(Player player) {
        return new String[] {
                "Hm. Craftsman. Everything you build starts in the §aRecipe Book§f.",
                "Open Journal › Workshop › §aRecipes§f. Every blueprint is in there.",
                "A recipe always works the same: the old piece goes in the middle, the materials around it.",
                "Make a §fMining Pickaxe§f: your Simple Pickaxe in the middle, coal around it. Bring it here."
        };
    }

    private String[] farmerIntroLines(Player player) {
        boolean larkDone = player != null
                && QuestStoryGate.questCompleted(player, questManager, "pocket_zoo");
        if (larkDone) {
            return de.aetherion.quests.lang.LangPack.dialogs(player, "farmer_intro.lark_done", new String[] {
                    "Farmer. Break wheat until you have §e48§f. Birds land? §eClick§f them away."
            });
        }
        return de.aetherion.quests.lang.LangPack.dialogs(player, "farmer_intro.default", new String[] {
                "Farmer. Break wheat until you have §e48§f. Birds land? §eClick§f them away.",
                "§eLark§f does pets on the same fields, the arrow tells you when."
        });
    }

    private String[] farmerCompletedLines(Player player) {
        boolean larkDone = player != null
                && QuestStoryGate.questCompleted(player, questManager, "pocket_zoo");
        if (player != null && QuestStoryGate.tutorialDone(player, questManager)) {
            return de.aetherion.quests.lang.LangPack.completed(player, "farmer.graduate", new String[] {
                    "Birds are back. So are you. Good, {player}.",
                    "Farming Isle? §eHarlow§f, far end of the barn. He knows the way down."
            });
        }
        if (larkDone) {
            return de.aetherion.quests.lang.LangPack.completed(player, "farmer.lark_done", new String[] {
                    "Wheat's done. Birds are sulking. Nice work, {player}.",
                    "Back to §eMiss Ledger§f for the stamp — or §e/capital§f if you know the way."
            });
        }
        return de.aetherion.quests.lang.LangPack.completed(player, "farmer.default", new String[] {
                "Wheat's done. Birds are sulking. Nice work, {player}.",
                "Finish §eLark§f if you haven't, then §eMiss Ledger§f — or §e/capital§f."
        });
    }

    private String[] foremanIntroLines(Player player) {
        boolean craftsmanSpoken = false;
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getPlayerQuestStorage() != null && player != null) {
            craftsmanSpoken = plugin.getPlayerQuestStorage()
                    .hasStarterKit(player.getUniqueId(), "craftsman_spoken");
        }
        // Backup unlock if they skipped Craftsman.
        if (!craftsmanSpoken) {
            de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
            if (progress != null) {
                progress.unlock(player, "WORKBENCH", "Workbench + Recipes", "Journal › Workshop › Recipes");
            }
            if (plugin != null && plugin.getPlayerQuestStorage() != null && player != null) {
                plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), "craftsman_spoken");
            }
            return foremanStart(player);
        }
        return foremanStart(player);
    }

    /** First fifteen minutes (2026-11-29): where the ore is, which your pick breaks, and what the shift pays. */
    private static String[] foremanStart(Player player) {
        return de.aetherion.quests.lang.LangPack.dialogs(player, "foreman_intro.start", new String[] {
                "Shaft Foreman. Your pick breaks coal and copper already, iron not yet.",
                "Mine §e16 ore§f in here and I pay your shift in iron, {player}."
        });
    }

    public static boolean playerHasItemId(Player player, String itemId) {
        if (player == null || itemId == null || itemId.isBlank()) {
            return false;
        }
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            if (items == null || items.getItemManager() == null) {
                return false;
            }
            for (org.bukkit.inventory.ItemStack stack : player.getInventory().getContents()) {
                if (stack == null || stack.getType().isAir()) {
                    continue;
                }
                String id = items.getItemManager().getItemId(stack);
                if (id != null && id.equalsIgnoreCase(itemId)) {
                    return true;
                }
            }
            org.bukkit.inventory.ItemStack off = player.getInventory().getItemInOffHand();
            if (off != null && !off.getType().isAir()) {
                String id = items.getItemManager().getItemId(off);
                return id != null && id.equalsIgnoreCase(itemId);
            }
        } catch (NoClassDefFoundError ignored) {
        }
        return false;
    }

}