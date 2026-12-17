package de.aetherion.quests.editor;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.Spoken;
import de.aetherion.core.api.TalkAccess;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.dialog.DialogManager;
import de.aetherion.quests.dialog.DialogPace;
import de.aetherion.quests.editor.gui.EditorItems;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.talk.GuestSpeakers;
import de.aetherion.quests.talk.TalkUx;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Plays editor-NPC dialogue and runs reply actions.
 * <p>
 * The NPC talks like the story cast (2026-12-17, Robb: "wieso hat er dialog, welcher unten in der mitte kommt?"):
 * its lines type out in the talk field over its badge, its replies stand beside it as chips, and a quest it offers
 * comes as the same chips and quest card. Only when the field can't run for this player (classic talk, out of reach,
 * no FancyNpcs) the lines go to the caption plate and the replies to the chest page, as for every other NPC. What
 * the NPC answers about a quest's state is its own line too, never the chat.
 * <p>
 * Real mode is what players get. Preview mode (from the studio) plays the same pages but only
 * <em>describes</em> commands and quest actions, so testing never gives items or starts quests.
 */
public final class DialogueRuntime implements Listener, EditorQuestHook {

    private static final Set<String> BLOCKED_COMMANDS = Set.of(
            "op", "deop", "stop", "reload", "restart", "ban", "ban-ip", "pardon",
            "kick", "whitelist", "luckperms", "lp", "pex", "execute", "function",
            "minecraft:op", "minecraft:deop", "minecraft:stop", "minecraft:reload",
            "minecraft:ban", "minecraft:kick", "plugman", "spark", "timings",
            "aetherion", "aquest", "questnpc",
            "sudo", "rl", "save-off", "npc", "aethernpc", "npceditor"
    );

    /** Replies the talk field shows beside an NPC; a page with more goes to the chest page. */
    private static final int MAX_CHIPS = 5;

    /** How a conversation is played. {@code stage} = simulated quest stage for previews. */
    public record Mode(boolean preview, QuestState stage, Consumer<Player> onEnd) {
        public static final Mode REAL = new Mode(false, null, null);
    }

    private final AetherionQuests plugin;
    private final CustomNpcStorage storage;
    private final Map<UUID, BukkitTask> speaking = new ConcurrentHashMap<>();

    public DialogueRuntime(AetherionQuests plugin, CustomNpcStorage storage) {
        this.plugin = plugin;
        this.storage = storage;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /** A player talks to the NPC for real — opens on the page for their quest stage. */
    public void talk(Player player, CustomNpc npc) {
        if (player == null || npc == null) {
            return;
        }
        play(player, npc, npc.startPageFor(stageOf(player, npc)), Mode.REAL);
    }

    /**
     * Safe preview for editors.
     *
     * @param pageId page to start on, or null for the page the stage opens on
     * @param stage  simulated stage of the main quest, or null for the editor's real stage
     */
    public void preview(Player player, CustomNpc npc, String pageId, QuestState stage, Consumer<Player> onEnd) {
        if (player == null || npc == null) {
            return;
        }
        QuestState effective = stage != null ? stage : stageOf(player, npc);
        String start = pageId != null ? pageId : npc.startPageFor(effective);
        player.sendMessage("");
        String who = stage == null ? "as you" : "as a player whose quest is §f" + NpcCheck.stageName(stage);
        player.sendMessage("§8[Preview] §7" + npc.getName() + " §8· §7" + who + " §8· §7nothing runs for real");
        play(player, npc, start, new Mode(true, effective, onEnd));
    }

    /** The player's stage for the NPC's main quest ({@link QuestState#AVAILABLE} when there is none). */
    public QuestState stageOf(Player player, CustomNpc npc) {
        if (player == null || npc == null || !npc.hasLinkedQuest()) {
            return QuestState.AVAILABLE;
        }
        QuestState state = stateOf(player, npc.getLinkedQuestId());
        return state == null ? QuestState.AVAILABLE : state;
    }

    private QuestState stateOf(Player player, String questId) {
        QuestManager quests = plugin.getQuestManager();
        Quest quest = quests == null || questId == null ? null : quests.getQuest(questId);
        if (quest == null) {
            return null;
        }
        return quests.getQuestState(player, quest);
    }

    private void play(Player player, CustomNpc npc, String pageId, Mode mode) {
        if (player == null || npc == null) {
            return;
        }
        CustomNpc.DialoguePage page = npc.page(pageId);
        if (page == null) {
            page = npc.page(npc.getStartPage());
        }
        if (page == null) {
            return;
        }
        cancel(player.getUniqueId());
        List<String> lines = page.spokenLines();
        CustomNpc.DialoguePage shown = page;
        if (inField(player, npc)) {
            playInField(player, npc, shown, lines, mode);
            return;
        }
        if (lines.isEmpty()) {
            afterLines(player, npc, shown, mode, null);
            return;
        }
        UUID playerId = player.getUniqueId();
        // Same rhythm as every other NPC: a line's slot is its typing time + the shared read gap.
        Runnable step = new Runnable() {
            private int index;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel(playerId);
                    return;
                }
                if (index >= lines.size()) {
                    cancel(playerId);
                    afterLines(player, npc, shown, mode, fill(lines.get(lines.size() - 1), player));
                    return;
                }
                String line = fill(lines.get(index++), player);
                Spoken.line(player, "§b" + npc.getName() + " §8⟫ §f" + line);
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.35f, 1.35f);
                DialogPace.mark(player, line);
                speaking.put(playerId, Bukkit.getScheduler().runTaskLater(plugin, this, DialogPace.beat(line)));
            }
        };
        speaking.put(playerId, Bukkit.getScheduler().runTaskLater(plugin, step, DialogPace.untilFree(player)));
    }

    /**
     * The talk field can carry this NPC's talk for {@code player} right now: the field is on for them, the NPC is a
     * registered guest speaker (it is spawned) and the player stands within the field's reach.
     */
    private boolean inField(Player player, CustomNpc npc) {
        TalkUx ux = TalkUx.get();
        TalkAccess talk = AetherServices.talk();
        String id = CustomNpcService.talkId(npc.getId());
        if (ux == null || talk == null || !ux.enabledFor(player) || !GuestSpeakers.has(id)) {
            return false;
        }
        Location at = GuestSpeakers.locate(id);
        double reach = ux.reach() + 2.0;
        return at != null && at.getWorld() != null && at.getWorld().equals(player.getWorld())
                && at.distanceSquared(player.getLocation()) <= reach * reach;
    }

    /**
     * The page in the talk field: the lines on the shared speech clock (paged talk: one click each), then the
     * replies as chips once the last line has typed out (a paged field holds them itself until all is read).
     */
    private void playInField(Player player, CustomNpc npc, CustomNpc.DialoguePage page, List<String> lines, Mode mode) {
        TalkAccess talk = AetherServices.talk();
        String id = CustomNpcService.talkId(npc.getId());
        // another NPC's booked lines give way, as when a story NPC is clicked
        DialogPace.untilFree(player, id);
        String last = null;
        for (String raw : lines) {
            String line = fill(raw, player);
            if (line.isBlank()) {
                continue;
            }
            if (talk == null || !talk.say(player, id, line)) {
                Spoken.line(player, npc.getName(), line);
                DialogPace.mark(player, id, line);
            }
            last = line;
        }
        TalkUx ux = TalkUx.get();
        long wait = ux != null && ux.pagedFor(player) ? 0L : DialogPace.untilReplies(player);
        UUID playerId = player.getUniqueId();
        String lastLine = last;
        speaking.put(playerId, Bukkit.getScheduler().runTaskLater(plugin, () -> {
            speaking.remove(playerId);
            if (player.isOnline()) {
                afterLines(player, npc, page, mode, lastLine);
            }
        }, Math.max(1L, wait)));
    }

    /** The page's replies as chips beside the NPC; false when the field can't take them (then the chest page). */
    private boolean repliesInField(Player player, CustomNpc npc, CustomNpc.DialoguePage page, Mode mode) {
        TalkAccess talk = AetherServices.talk();
        if (talk == null || page.choices().size() > MAX_CHIPS || !inField(player, npc)) {
            return false;
        }
        List<TalkAccess.Reply> replies = new ArrayList<>();
        String npcId = npc.getId();
        for (CustomNpc.DialogueChoice raw : page.choices()) {
            CustomNpc.DialogueChoice choice = raw.copy();
            String label = fill(choice.text(), player);
            replies.add(new TalkAccess.Reply(label, chipColor(choice.action()), () -> {
                if (!player.isOnline()) {
                    return;
                }
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.55f, 1.2f);
                CustomNpc live = storage.get(npcId);
                runChoice(player, live != null ? live : npc, choice, mode);
            }, label));
        }
        return talk.replies(player, CustomNpcService.talkId(npcId), replies);
    }

    private static NamedTextColor chipColor(DialogueAction action) {
        return switch (action) {
            case CLOSE -> NamedTextColor.GRAY;
            case OFFER_QUEST, START_QUEST -> NamedTextColor.GREEN;
            case TURN_IN_QUEST -> NamedTextColor.GOLD;
            default -> NamedTextColor.AQUA;
        };
    }

    /**
     * The NPC says {@code line} to {@code player}: in its talk field, else on the caption plate (never the chat).
     * Used for what it answers about a quest's state and for a reply that can't run.
     */
    private void say(Player player, CustomNpc npc, String line) {
        if (player == null || npc == null || line == null || line.isBlank()) {
            return;
        }
        TalkAccess talk = AetherServices.talk();
        if (talk == null || !inField(player, npc) || !talk.say(player, CustomNpcService.talkId(npc.getId()), line)) {
            Spoken.line(player, npc.getName(), line);
        }
    }

    private static String t(Player player, String english, String german) {
        return AetherServices.german(player) ? german : english;
    }

    private void afterLines(Player player, CustomNpc npc, CustomNpc.DialoguePage page, Mode mode, String lastLine) {
        if (!page.choices().isEmpty()) {
            if (!repliesInField(player, npc, page, mode)) {
                ChoiceScreen.open(player, npc, page, mode, lastLine);
            }
            return;
        }
        // Legacy behaviour: a page without replies offers the main quest (silently skipped once started).
        if (npc.hasLinkedQuest() && npc.isAutoQuest()) {
            if (mode.preview()) {
                QuestState stage = previewStage(player, npc, npc.getLinkedQuestId(), mode);
                player.sendMessage("§8[Preview] §7No replies here → " + (stage == QuestState.AVAILABLE
                        ? "offers §f" + questTitle(npc.getLinkedQuestId()) + "§7 (Accept / Decline)."
                        : "chat ends (quest already " + NpcCheck.stageName(stage).toLowerCase(Locale.ROOT) + ")."));
            } else if (stageOf(player, npc) == QuestState.AVAILABLE) {
                offer(player, npc, npc.getLinkedQuestId());
                return;
            }
        }
        end(player, mode);
    }

    private void end(Player player, Mode mode) {
        if (mode != null && mode.preview() && mode.onEnd() != null && player.isOnline()) {
            mode.onEnd().accept(player);
        }
    }

    private void runChoice(Player player, CustomNpc npc, CustomNpc.DialogueChoice choice, Mode mode) {
        if (player == null || npc == null || choice == null) {
            return;
        }
        String questId = npc.questFor(choice);
        switch (choice.action()) {
            case CLOSE -> end(player, mode);
            case PAGE -> play(player, npc, choice.target(), mode);
            case RUN_CONSOLE, RUN_PLAYER -> {
                boolean console = choice.action() == DialogueAction.RUN_CONSOLE;
                if (mode.preview()) {
                    String command = sanitize(player, choice.target());
                    player.sendMessage(command == null
                            ? "§8[Preview] §cBlocked or empty command §7— players would see an error."
                            : "§8[Preview] §7Runs §f/" + command + " §7as " + (console ? "the server" : "the player") + ".");
                    end(player, mode);
                } else {
                    runCommand(player, npc, choice.target(), console);
                }
            }
            case OFFER_QUEST -> {
                if (mode.preview()) {
                    describeQuest(player, npc, questId, DialogueAction.OFFER_QUEST, mode);
                } else {
                    offer(player, npc, questId);
                }
            }
            case START_QUEST -> {
                if (mode.preview()) {
                    describeQuest(player, npc, questId, DialogueAction.START_QUEST, mode);
                } else {
                    start(player, npc, questId);
                }
            }
            case TURN_IN_QUEST -> {
                if (mode.preview()) {
                    describeQuest(player, npc, questId, DialogueAction.TURN_IN_QUEST, mode);
                } else {
                    turnIn(player, npc, questId);
                }
            }
        }
    }

    private QuestState previewStage(Player player, CustomNpc npc, String questId, Mode mode) {
        if (questId != null && questId.equalsIgnoreCase(npc.getLinkedQuestId()) && mode.stage() != null) {
            return mode.stage();
        }
        return stateOf(player, questId);
    }

    private void describeQuest(Player player, CustomNpc npc, String questId, DialogueAction action, Mode mode) {
        String prefix = "§8[Preview] §7";
        if (questId == null || questId.isBlank()) {
            player.sendMessage(prefix + "§cNo quest picked §7— players would be told there's nothing for them.");
            end(player, mode);
            return;
        }
        QuestState stage = previewStage(player, npc, questId, mode);
        String title = "§f" + questTitle(questId) + "§7";
        if (stage == null) {
            player.sendMessage(prefix + "§cQuest '" + questId + "' doesn't exist §7— players would see an error.");
            end(player, mode);
            return;
        }
        String text = switch (action) {
            case OFFER_QUEST -> switch (stage) {
                case AVAILABLE -> "Shows " + title + " with Accept / Decline.";
                case ACTIVE -> "Player is already on " + title + " — they're told so.";
                case READY -> "Player finished " + title + " — they're told to hand it in.";
                case COMPLETED -> "Player already completed " + title + " — they're told so.";
            };
            case START_QUEST -> switch (stage) {
                case AVAILABLE -> "Starts " + title + " right away (cancels any other active quest).";
                case ACTIVE, READY -> "Player already has " + title + " — it just gets tracked.";
                case COMPLETED -> "Player already completed " + title + " — nothing happens.";
            };
            default -> switch (stage) {
                case READY -> "Completes " + title + " and pays the rewards.";
                case ACTIVE -> "Player isn't finished with " + title + " — they're told so.";
                case AVAILABLE -> "Player never started " + title + " — they're told so.";
                case COMPLETED -> "Player already turned in " + title + " — they're told so.";
            };
        };
        player.sendMessage(prefix + text);
        end(player, mode);
    }

    private String questTitle(String questId) {
        QuestManager quests = plugin.getQuestManager();
        Quest quest = quests == null ? null : quests.getQuest(questId);
        return quest == null ? questId : QuestCatalog.title(quest);
    }

    @Override
    public void offer(Player player, CustomNpc npc, String questId) {
        if (player == null || npc == null) {
            return;
        }
        if (questId == null || questId.isBlank()) {
            say(player, npc, t(player, "I've got nothing for you right now.", "Ich habe gerade nichts für dich."));
            return;
        }
        QuestManager quests = plugin.getQuestManager();
        DialogManager dialogs = plugin.getDialogManager();
        Quest quest = quests == null ? null : quests.getQuest(questId);
        if (quest == null || dialogs == null) {
            say(player, npc, t(player, "I've got nothing for you right now.", "Ich habe gerade nichts für dich."));
            plugin.getLogger().warning("Editor NPC " + npc.getId() + " offers unknown quest '" + questId + "'.");
            return;
        }
        QuestState state = quests.getQuestState(player, quest);
        String title = QuestCatalog.title(quest);
        switch (state == null ? QuestState.AVAILABLE : state) {
            // the offer as chips and the quest card beside the NPC (the chest page only where the field can't run)
            case AVAILABLE -> dialogs.offerQuestById(player, CustomNpcService.talkId(npc.getId()), npc.getName(),
                    quest.getId());
            case ACTIVE -> say(player, npc, t(player, "You're already on it: " + title + ".",
                    "Daran bist du schon dran: " + title + "."));
            case READY -> say(player, npc, t(player, "That's " + title + " done, isn't it? Hand it in.",
                    title + " ist erledigt, oder? Dann gib es ab."));
            case COMPLETED -> say(player, npc, t(player, "You've done " + title + " already. Thanks again.",
                    title + " hast du schon erledigt. Danke nochmal."));
        }
    }

    @Override
    public void start(Player player, CustomNpc npc, String questId) {
        if (player == null || npc == null) {
            return;
        }
        QuestManager quests = plugin.getQuestManager();
        if (quests == null || questId == null || questId.isBlank()) {
            say(player, npc, t(player, "I've got nothing for you right now.", "Ich habe gerade nichts für dich."));
            return;
        }
        Quest quest = quests.getQuest(questId);
        if (quest == null) {
            say(player, npc, t(player, "I've got nothing for you right now.", "Ich habe gerade nichts für dich."));
            plugin.getLogger().warning("Editor NPC " + npc.getId() + " starts unknown quest '" + questId + "'.");
            return;
        }
        if (quests.getQuestState(player, quest) == QuestState.COMPLETED) {
            say(player, npc, t(player, "You've done " + QuestCatalog.title(quest) + " already. Thanks again.",
                    QuestCatalog.title(quest) + " hast du schon erledigt. Danke nochmal."));
            return;
        }
        quests.startQuest(player, quest);
    }

    @Override
    public void turnIn(Player player, CustomNpc npc, String questId) {
        if (player == null || npc == null) {
            return;
        }
        QuestManager quests = plugin.getQuestManager();
        if (quests == null || questId == null || questId.isBlank()) {
            say(player, npc, t(player, "I'm not waiting on anything from you.", "Ich warte auf nichts von dir."));
            return;
        }
        Quest quest = quests.getQuest(questId);
        if (quest == null) {
            say(player, npc, t(player, "I'm not waiting on anything from you.", "Ich warte auf nichts von dir."));
            plugin.getLogger().warning("Editor NPC " + npc.getId() + " turns in unknown quest '" + questId + "'.");
            return;
        }
        QuestState state = quests.getQuestState(player, quest);
        String title = QuestCatalog.title(quest);
        if (state == QuestState.READY) {
            quests.completeQuest(player, quest);
            return;
        }
        if (state == QuestState.ACTIVE) {
            say(player, npc, t(player, "Not done with " + title + " yet. Come back when it is.",
                    title + " ist noch nicht fertig. Komm wieder, wenn es so weit ist."));
            return;
        }
        if (state == QuestState.COMPLETED) {
            say(player, npc, t(player, "You've handed " + title + " in already.",
                    title + " hast du schon abgegeben."));
            return;
        }
        say(player, npc, t(player, "You haven't taken " + title + " on yet.",
                title + " hast du noch gar nicht angenommen."));
    }

    private void runCommand(Player player, CustomNpc npc, String raw, boolean console) {
        String command = sanitize(player, raw);
        if (command == null) {
            // the moderator's reply asks for a blocked command: the NPC shrugs, the log says why
            say(player, npc, t(player, "Hm. Not something I can do.", "Hm. Das kann ich nicht."));
            plugin.getLogger().warning("Editor NPC " + (npc == null ? "?" : npc.getId())
                    + ": reply command refused (" + commandProblem(raw) + ")");
            return;
        }
        if (console) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
        } else {
            player.performCommand(command);
        }
    }

    /** Resolves placeholders and blocks dangerous commands; null when not allowed. */
    public static String sanitize(Player player, String raw) {
        if (commandProblem(raw) != null) {
            return null;
        }
        String command = strip(raw);
        return command
                .replace("{player}", player.getName())
                .replace("{uuid}", player.getUniqueId().toString())
                .replace("{world}", player.getWorld().getName())
                .replace("{x}", String.valueOf(player.getLocation().getBlockX()))
                .replace("{y}", String.valueOf(player.getLocation().getBlockY()))
                .replace("{z}", String.valueOf(player.getLocation().getBlockZ()));
    }

    /** Why a reply command can't run, in plain words — or null when it's allowed. */
    public static String commandProblem(String raw) {
        if (raw == null || raw.isBlank()) {
            return "no command set yet.";
        }
        String command = strip(raw);
        if (command.isEmpty()) {
            return "no command set yet.";
        }
        if (command.length() > 128) {
            return "the command is too long (max 128).";
        }
        if (command.contains("\n") || command.contains("&&") || command.contains("|")) {
            return "chaining commands (&&, |) isn't allowed.";
        }
        String root = command.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        String base = root.contains(":") ? root.substring(root.indexOf(':') + 1) : root;
        if (root.startsWith("/")
                || BLOCKED_COMMANDS.contains(root)
                || BLOCKED_COMMANDS.contains(base)
                || root.startsWith("lp:")
                || root.contains("luckperms")) {
            return "/" + root + " is blocked for safety.";
        }
        return null;
    }

    private static String strip(String raw) {
        String command = raw == null ? "" : raw.trim();
        if (command.startsWith("/")) {
            command = command.substring(1).trim();
        }
        return command;
    }

    /** Dialogue placeholders: {player}. Manager paths read as journal paths while the journal is on. */
    public static String fill(String line, Player player) {
        if (line == null) {
            return "";
        }
        line = de.aetherion.core.api.JournalText.t(line);
        return player == null ? line : line.replace("{player}", player.getName());
    }

    private void cancel(UUID playerId) {
        BukkitTask task = speaking.remove(playerId);
        if (task != null) {
            task.cancel();
        }
    }

    public void forget(UUID playerId) {
        cancel(playerId);
    }

    /** A page of this runtime is still being said to {@code player} (its lines or its replies are on their way). */
    public boolean speaking(Player player) {
        return player != null && (speaking.containsKey(player.getUniqueId()) || DialogPace.untilFree(player) > 0L);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ChoiceScreen.Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        Integer index = holder.slots().get(event.getRawSlot());
        if (index == null || index < 0 || index >= holder.choices().size() || holder.chosen) {
            return;
        }
        holder.chosen = true;
        CustomNpc.DialogueChoice choice = holder.choices().get(index);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            player.closeInventory();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.55f, 1.2f);
            CustomNpc npc = storage.get(holder.npcId());
            if (npc == null) {
                npc = holder.npc();
            }
            runChoice(player, npc, choice, holder.mode());
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof ChoiceScreen.Holder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ChoiceScreen.Holder holder) || holder.chosen) {
            return;
        }
        if (event.getReason() == InventoryCloseEvent.Reason.PLAYER && event.getPlayer() instanceof Player player) {
            holder.chosen = true;
            end(player, holder.mode());
        }
    }

    /** The reply picker players see after the NPC finishes a page. */
    static final class ChoiceScreen {

        private static final int[][] LAYOUTS = {
                {13},
                {12, 14},
                {11, 13, 15},
                {10, 12, 14, 16},
                {9, 11, 13, 15, 17},
                {10, 11, 12, 14, 15, 16},
                {10, 11, 12, 13, 14, 15, 16}
        };

        private ChoiceScreen() {
        }

        static void open(Player player, CustomNpc npc, CustomNpc.DialoguePage page, Mode mode, String lastLine) {
            List<CustomNpc.DialogueChoice> choices = new ArrayList<>();
            for (CustomNpc.DialogueChoice choice : page.choices()) {
                if (choices.size() >= LAYOUTS.length) {
                    break;
                }
                choices.add(choice.copy());
            }
            Map<Integer, Integer> slots = new HashMap<>();
            Holder holder = new Holder(npc.getId(), npc, choices, slots, mode);
            Inventory inventory = Bukkit.createInventory(holder, 27, "§8" + npc.getName());
            holder.inventory = inventory;
            EditorItems.fill(inventory);
            List<String> lore = new ArrayList<>();
            if (lastLine != null && !lastLine.isBlank()) {
                for (String part : EditorItems.wrap("\"" + lastLine + "\"", 34)) {
                    lore.add("§f" + part);
                }
            }
            lore.add("");
            lore.add("§7Pick your reply.");
            inventory.setItem(4, EditorItems.icon(Material.PLAYER_HEAD)
                    .skull(npc.getSkinUsername())
                    .name("§b§l" + npc.getName())
                    .lore(lore)
                    .build());
            int[] layout = LAYOUTS[Math.max(0, choices.size() - 1)];
            for (int i = 0; i < choices.size(); i++) {
                CustomNpc.DialogueChoice choice = choices.get(i);
                String hint = choice.action().playerHint();
                EditorItems.Builder button = EditorItems.icon(choice.action().isQuest() ? Material.WRITABLE_BOOK : Material.PAPER)
                        .name("§e" + fill(choice.text(), player));
                if (hint != null) {
                    button.lore("§8" + hint);
                }
                inventory.setItem(layout[i], button.build());
                slots.put(layout[i], i);
            }
            if (mode.preview()) {
                inventory.setItem(22, EditorItems.icon(Material.GRAY_DYE)
                        .name("§7Preview")
                        .lore("§8Replies are only described —", "§8nothing runs for real.")
                        .build());
            }
            // a page of the book in the quest frame (2026-12-12: it was a plain chest with glass)
            de.aetherion.core.api.ChromePage.open(player, inventory, de.aetherion.core.api.ChromePage.Theme.QUEST,
                    npc.getName());
        }

        static final class Holder implements InventoryHolder {
            private final String npcId;
            private final CustomNpc npc;
            private final List<CustomNpc.DialogueChoice> choices;
            private final Map<Integer, Integer> slots;
            private final Mode mode;
            private Inventory inventory;
            private boolean chosen;

            Holder(String npcId, CustomNpc npc, List<CustomNpc.DialogueChoice> choices,
                   Map<Integer, Integer> slots, Mode mode) {
                this.npcId = npcId;
                this.npc = npc;
                this.choices = choices;
                this.slots = slots;
                this.mode = mode;
            }

            String npcId() {
                return npcId;
            }

            CustomNpc npc() {
                return npc;
            }

            List<CustomNpc.DialogueChoice> choices() {
                return choices;
            }

            Map<Integer, Integer> slots() {
                return slots;
            }

            Mode mode() {
                return mode;
            }

            @Override
            public Inventory getInventory() {
                return inventory;
            }
        }
    }
}
