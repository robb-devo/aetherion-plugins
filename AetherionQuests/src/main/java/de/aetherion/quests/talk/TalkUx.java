package de.aetherion.quests.talk;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.model.Objective;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.npc.CastBook;
import de.aetherion.quests.npc.LivingNpcService;
import de.aetherion.quests.npc.LivingNpcLife;
import de.aetherion.quests.npc.NpcMemory;
import de.aetherion.quests.npc.NpcPresence;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.reward.Reward;
import de.aetherion.quests.ui.QuestMarkerManager;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * In-world talk UX for living NPCs.
 * <p>
 * The talk field ({@link TalkField}) grows out of the NPC's badge right over the head and types
 * out what the NPC says, three rows a page, with a per-NPC voice; reply chips and the quest card
 * ({@link RoundPanel}, the talk field's look) stand beside the NPC in its plane. Look at a chip and
 * click (the chip under the crosshair is worked out from the drawn box itself, see
 * {@code aimedChip}), scroll the hotbar to pick one, or use the mirrored chat buttons. Everything is visible only to the player in the
 * conversation and never saved to disk.
 * <p>
 * Presentation follows {@link TalkChrome}: one ink, the NPC's name colour as the only accent
 * (rim of the field / card / focused reply), the badge under the field doubles as the speaker
 * label, and every piece blooms out of — and tucks back into — the NPC.
 * <p>
 * This layer mirrors the existing chat pipeline — {@link de.aetherion.quests.dialog.DialogManager}
 * still owns pacing, gates and quest state. When the in-world path can't run (FancyNpcs
 * missing, NPC not found, player too far, player picked "classic"), callers fall back to
 * the chest {@link de.aetherion.quests.ui.QuestAcceptGUI}.
 * <p>
 * <b>Paged talk</b> ({@code paged-talk.enabled}, off by default): every page stays in the field until the player
 * clicks (the NPC, the field, or anywhere while looking at them); a click while it types shows it at once, a ▾
 * says more is coming, and lines that arrive meanwhile wait their turn. The chat no longer repeats the lines:
 * one grey log line per conversation (hover = the whole talk, click = a book of the recent ones).
 */
public final class TalkUx implements Listener {

    /** Same tag Core janitors honour via {@link de.aetherion.core.entity.DisplayEntities#TALK_UI_TAG}. */
    public static final String TAG = de.aetherion.core.entity.DisplayEntities.TALK_UI_TAG;
    private static final String CMD = "/aetalk";
    /** Paged talk: more is coming. */
    private static final String CUE = "▾";
    /** Rows a page of the talk field holds; a longer line goes on over more pages. */
    private static final int PAGE_ROWS = 3;
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    /** Re-lay the composition once the listener has walked ~25° around the NPC. */
    private static final double ORBIT_DOT = 0.9;
    /**
     * A reply's click boxes: a row of narrow boxes (a wide one is a wide square that reaches far toward the player
     * and catches clicks meant for its neighbours), each a little under the reply pitch so rows never overlap.
     */
    private static final double HIT_TILE = 0.45;
    private static final double HIT_HEIGHT = TalkChrome.CHIP_STEP - 0.01;
    /** Crosshair test: this much past a reply's side edges still counts (blocks). */
    private static final double AIM_SLACK = 0.02;

    private static TalkUx instance;

    private final AetherionQuests plugin;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<String, Bark> barks = new HashMap<>();
    private final Map<String, Notice> notices = new HashMap<>();
    private BukkitTask ticker;
    private long tick;
    private int tokenSeq = ThreadLocalRandom.current().nextInt(1000, 9000);

    // Config (read with code defaults; the jar never overwrites a live config.yml)
    private boolean enabled;
    private boolean voiceBlips;
    private boolean chatReplies;
    private boolean chatLog;
    private boolean frame;
    private double maxDistance;
    private int chipTimeoutTicks;
    private int lingerTicks;
    private float bubbleScale;
    /** QA / stress bots click the chest Quest Offer — keep them on the classic path. */
    private List<String> classicPrefixes = List.of();

    // Paged talk (paged-talk.*): a typed line waits for a click, the chat keeps one log line per conversation.
    private boolean paged;
    private int lastLineTicks;
    private int logMinLines;
    /** Paged: a page that has just typed out cannot be clicked away before it was up for this long (plus its length). */
    private int minReadTicks;
    /** Clicks-to-continue per player this uptime: the "click to continue" hint stops after a few. */
    private final Map<UUID, Integer> advances = new HashMap<>();
    /** Recent conversations per player (oldest first), for the log book. Memory only. */
    private final Map<UUID, ArrayDeque<TalkLog>> logs = new HashMap<>();
    /** For the FancyNpcs click bridge, which may run off the main thread: whose paged talk is up, and where. */
    private final Map<UUID, Target> clickTargets = new ConcurrentHashMap<>();
    /** Where the player's last conversation stood, for a few seconds after it ends (screen cards keep clear of it). */
    private final Map<UUID, Recent> recentNpc = new HashMap<>();

    private record Recent(Location at, long tick) {
    }

    /** The NPC of a running paged conversation (a snapshot, safe from any thread). */
    public record Target(String npcId, String world, double x, double y, double z) {
    }

    /** One line of a conversation as the log keeps it ({@code you} = the player's own reply). */
    private record LogLine(boolean you, String text) {
    }

    private record TalkLog(String npcName, TextColor accent, long at, List<LogLine> lines, int heard) {
    }

    /**
     * One reply chip. {@code chatCommand}: durable chat button for this reply (e.g. the
     * {@code /aetherionquest} handlers that keep working after the bubble is gone);
     * null = a session-bound {@code /aetalk pick} button.
     */
    public record Choice(String label, NamedTextColor color, Runnable action, boolean confirm, String echo,
                         String chatCommand) {
        public Choice(String label, NamedTextColor color, Runnable action, boolean confirm, String echo) {
            this(label, color, action, confirm, echo, null);
        }

        public static Choice of(String label, NamedTextColor color, Runnable action) {
            return new Choice(label, color, action, false, label, null);
        }
    }

    private static final class ChipView {
        Choice choice;
        int index;
        RoundPanel panel;
        final List<Interaction> hitboxes = new ArrayList<>();
        boolean armed;
    }

    private record ChipLabel(Component text, int width) {
    }

    private static final class Session {
        final UUID playerId;
        final String npcId;
        final int token;
        String npcName;
        TextColor accent = TalkChrome.QUEST;
        /** The NPC wears our badge: the field grows out of it (else the field brings a badge of its own). */
        boolean plate;
        /** The field has grown out of the badge (it waits for the first line — no empty box). */
        boolean bloomed;
        Vector facing = new Vector(0, 0, 1);
        TalkField field;
        RoundPanel card;
        int cardWidthPx;
        int cardLines;
        String current = "";
        /** Rows of the current line beyond this page (three rows a page), or null. */
        String pageRest;
        int shown;
        int total;
        double cps;
        double acc;
        long typedAt = -1;
        long lastLineAt;
        final List<ChipView> chips = new ArrayList<>();
        int chipWidthPx;
        int hover = -1;
        boolean hoverByScroll;
        long chipsAt;
        boolean questOffer;
        Runnable onTimeout;
        Location npcAt;
        /**
         * How far the whole conversation (field, replies, card) stands out from the NPC toward the listener, in
         * blocks: 0 in the open, more when a counter, wall or low ceiling would hide it (see {@link #restage}).
         */
        double push;
        long lastPick = -1000;
        long lastRefresh;
        long lastBlip;
        long timeoutTicks;
        /** Paged: lines waiting for the player's click, in order. */
        final ArrayDeque<String> queue = new ArrayDeque<>();
        /** Paged: what was said and answered so far (the log line and the book). */
        final List<LogLine> transcript = new ArrayList<>();
        boolean paged;
        /** Paged: the line on show was clicked away or answered, so the next one may replace it. */
        boolean acked = true;
        /** Reply chips (and quest card) waiting until the last queued line has typed out. */
        Runnable pending;
        /** A pending quest offer: what the chat gets if the talk ends before its chips came. */
        Runnable pendingLost;
        long lastAdvance = -100;
        long lastHint = -1000;
        boolean cueOn;
        Interaction bubbleHit;

        Session(UUID playerId, String npcId, int token) {
            this.playerId = playerId;
            this.npcId = npcId;
            this.token = token;
        }
    }

    /** The gold "!" that pops over an NPC when something happens there (see {@link #notice}). */
    private static final class Notice {
        TextDisplay mark;
        long born;
        boolean plate;
    }

    private static final int NOTICE_TICKS = 70;
    /** Beside the badge (to the viewer's left of it), so a bubble growing out of the badge never covers it. */
    private static final float NOTICE_LEFT = 0.85f;
    private static final double NOTICE_LIFT = -0.08;
    private static final float NOTICE_SIZE = 2.2f;

    private static final class Bark {
        TalkField field;
        boolean plate;
        long until;
        final Set<UUID> viewers = new HashSet<>();
    }

    private TalkUx(AetherionQuests plugin) {
        this.plugin = plugin;
        reload();
    }

    public static TalkUx start(AetherionQuests plugin) {
        if (instance != null) {
            instance.shutdown();
        }
        instance = new TalkUx(plugin);
        plugin.getServer().getPluginManager().registerEvents(instance, plugin);
        instance.purgeLeftovers();
        instance.ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, instance::tickAll, 1L, 1L);
        return instance;
    }

    public static TalkUx get() {
        return instance;
    }

    public void reload() {
        var cfg = plugin.getConfig();
        enabled = cfg.getBoolean("talk-ux.enabled", true);
        voiceBlips = cfg.getBoolean("talk-ux.voice-blips", true);
        // 2026-12-05 (Robb): nothing of a conversation goes to the chat any more. The mirror of the reply chips and
        // the grey log row are off unless a config asks for them by their new names (the old keys are ignored on
        // purpose: live configs must not bring the chat lines back).
        chatReplies = cfg.getBoolean("talk-ux.replies-in-chat", false);
        chatLog = cfg.getBoolean("paged-talk.log-in-chat", false);
        frame = cfg.getBoolean("talk-ux.bubble-frame", true);
        maxDistance = Math.max(4.0, cfg.getDouble("talk-ux.max-distance", 10.0));
        chipTimeoutTicks = Math.max(200, cfg.getInt("talk-ux.reply-timeout-seconds", 40) * 20);
        lingerTicks = Math.max(20, cfg.getInt("talk-ux.linger-ticks", 90));
        bubbleScale = (float) Math.max(0.3, Math.min(1.2, cfg.getDouble("talk-ux.bubble-scale", 0.56)));
        paged = cfg.getBoolean("paged-talk.enabled", false);
        lastLineTicks = Math.max(60, cfg.getInt("paged-talk.last-line-seconds", 8) * 20);
        logMinLines = Math.max(1, cfg.getInt("paged-talk.log-min-lines", 2));
        minReadTicks = Math.max(0, Math.min(60, cfg.getInt("paged-talk.min-read-ticks", 12)));
        plugin.getLogger().info("Talk UX: paged talk " + (paged ? "on" : "off") + ".");
        de.aetherion.quests.dialog.DialogPace.configure(
                cfg.getDouble("talk-ux.chars-per-tick", 2.2),
                cfg.getLong("talk-ux.read-gap-ticks", 28L));
        List<String> prefixes = cfg.getStringList("talk-ux.classic-name-prefixes");
        if (!cfg.isSet("talk-ux.classic-name-prefixes")) {
            prefixes = List.of("QaQuest", "QaCombat", "QaMine", "QaForage", "QaCatch", "QaRoam",
                    "QaFish", "QaTrade", "QaPad", "StressM");
        }
        classicPrefixes = List.copyOf(prefixes);
    }

    public void shutdown() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
        for (Session s : List.copyOf(sessions.values())) {
            destroy(s, false);
        }
        sessions.clear();
        clickTargets.clear();
        for (Bark b : barks.values()) {
            if (b.field != null) {
                b.field.kill();
            }
        }
        barks.clear();
        for (Notice n : notices.values()) {
            kill(n.mark);
        }
        notices.clear();
        purgeLeftovers();
        if (instance == this) {
            instance = null;
        }
    }

    /* =====================================================================
     * Public API
     * ===================================================================== */

    /** In-world talk on for this player (global switch + personal "classic" opt-out). */
    public boolean enabledFor(Player player) {
        if (!enabled || player == null) {
            return false;
        }
        String name = player.getName();
        for (String prefix : classicPrefixes) {
            if (prefix != null && !prefix.isEmpty() && name.startsWith(prefix)) {
                return false;
            }
        }
        NpcMemory memory = NpcMemory.get();
        return memory == null || !memory.prefersClassic(player.getUniqueId());
    }

    /** QA / stress bots (name prefix): always the classic chat and chest path. */
    public boolean isBot(Player player) {
        if (player == null) {
            return false;
        }
        String name = player.getName();
        for (String prefix : classicPrefixes) {
            if (prefix != null && !prefix.isEmpty() && name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** Paged talk for this player: bubble lines wait for a click and the chat only keeps a log. */
    public boolean pagedFor(Player player) {
        return paged && enabledFor(player);
    }

    /** A line from {@code npcId} would go into a paged bubble right now (living / guest NPC in reach). */
    public boolean wouldPage(Player player, String npcId) {
        if (!pagedFor(player) || npcId == null) {
            return false;
        }
        String id = npcId.toLowerCase(Locale.ROOT);
        if (!LivingNpcService.isLiving(id) && !GuestSpeakers.has(id)) {
            return false;
        }
        Session s = sessions.get(player.getUniqueId());
        if (s != null && s.npcId.equals(id)) {
            return true;
        }
        return near(player, NpcPresence.locate(id), maxDistance + 2.0);
    }

    /**
     * A paged conversation is still being read: a line typing, lines waiting, replies about to land, or the last line
     * typed out less than a read gap ago and not clicked away yet. Reply chips on show don't count (that's a choice).
     */
    public boolean pagingBusy(Player player) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        if (s == null || !s.paged || !s.chips.isEmpty()) {
            return false;
        }
        if (s.shown < s.total || !s.queue.isEmpty() || s.pageRest != null || s.pending != null) {
            return true;
        }
        return !s.acked && s.typedAt >= 0 && tick - s.typedAt < de.aetherion.quests.dialog.DialogPace.readGapTicks();
    }

    /** The NPC this player is talking to, or talked to in the last ten seconds (null = none). */
    public Location npcNear(Player player) {
        if (player == null) {
            return null;
        }
        Session s = sessions.get(player.getUniqueId());
        if (s != null && s.npcAt != null) {
            return s.npcAt;
        }
        Recent recent = recentNpc.get(player.getUniqueId());
        return recent != null && tick - recent.tick() < 200 ? recent.at() : null;
    }

    /** The FancyNpcs click bridge (any thread): the NPC of this player's paged talk, or null. */
    public Target clickTarget(UUID playerId) {
        return playerId == null ? null : clickTargets.get(playerId);
    }

    /**
     * The player clicked to go on: the typing line shows at once, else the next line comes, else the last line
     * folds away. {@code npcId} null = whoever they are talking to. False = not a paged talk (or the replies are
     * up): the click is someone else's.
     */
    public boolean advance(Player player, String npcId) {
        Session s = sessionFor(player);
        if (s == null || !s.paged || (npcId != null && !s.npcId.equalsIgnoreCase(npcId))) {
            return false;
        }
        return advance(player, s);
    }

    /** How close a listener must stand for the bubble to open and stay (blocks). */
    public double reach() {
        return maxDistance;
    }

    public boolean isTalkingWith(Player player, String npcId) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        return s != null && npcId != null && s.npcId.equalsIgnoreCase(npcId);
    }

    public boolean hasChips(Player player) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        return s != null && !s.chips.isEmpty();
    }

    public boolean hasChipsWith(Player player, String npcId) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        return s != null && !s.chips.isEmpty() && npcId != null && s.npcId.equalsIgnoreCase(npcId);
    }

    /** A reply was just picked — swallow the NPC click that rode in with the same mouse press. */
    public boolean recentlyPicked(Player player) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        return s != null && tick - s.lastPick < 12;
    }

    /** Someone is mid-conversation with this NPC (life routines pause). */
    public boolean isBusy(String npcId) {
        if (npcId == null) {
            return false;
        }
        for (Session s : sessions.values()) {
            if (s.npcId.equalsIgnoreCase(npcId)) {
                return true;
            }
        }
        return false;
    }

    /** A quest offer (not small talk) is waiting on this NPC. */
    public boolean hasOfferWith(Player player, String npcId) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        return s != null && s.questOffer && !s.chips.isEmpty()
                && npcId != null && s.npcId.equalsIgnoreCase(npcId);
    }

    /** Nudge the chips when the player clicks the NPC instead of a reply. */
    public void pulseChips(Player player) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        if (s == null || s.chips.isEmpty()) {
            return;
        }
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.MASTER, 0.35f, 1.8f);
        ActionBarLane.show(player, Component.text(ui(player, "pulse", "Pick a reply — look at it and click · or scroll + click"), TalkChrome.HINT));
        for (ChipView chip : s.chips) {
            if (chip.panel != null) {
                chip.panel.nudge(1.12f);
            }
        }
    }

    /**
     * One spoken line reached {@code player}. Starts / continues the bubble when the NPC is
     * a living host within reach; otherwise chat stays the only channel.
     */
    public boolean line(Player player, String npcId, String displayName, String legacyLine) {
        if (!enabledFor(player) || npcId == null || legacyLine == null || legacyLine.isBlank()) {
            return false;
        }
        String id = npcId.toLowerCase(Locale.ROOT);
        if (!LivingNpcService.isLiving(id) && !GuestSpeakers.has(id)) {
            return false;
        }
        Session s = sessions.get(player.getUniqueId());
        if (s == null || !s.npcId.equals(id)) {
            Location at = NpcPresence.locate(id);
            if (!near(player, at, maxDistance + 2.0)) {
                return false;
            }
            if (s != null) {
                destroy(s, true);
            }
            s = open(player, id, displayName, at);
            if (s == null) {
                return false;
            }
        }
        if (displayName != null && !displayName.isBlank()) {
            s.npcName = displayName;
        }
        String filled = TalkText.fill(player, legacyLine);
        if (s.paged) {
            // Nothing replaces a line the player hasn't clicked away yet: it waits its turn (▾ in the bubble).
            if (!s.acked || !s.queue.isEmpty() || HudCards.blocking(player)) {
                s.queue.add(filled);
                if (s.shown >= s.total && s.typedAt >= 0) {
                    renderBubble(s, false);
                }
                return true;
            }
        } else {
            clearChips(s, true);
        }
        showLine(player, s, filled);
        return true;
    }

    /** Put {@code filled} in the bubble now and start typing it. */
    private void showLine(Player player, Session s, String filled) {
        String id = s.npcId;
        if (s.paged) {
            s.acked = false;
            s.transcript.add(new LogLine(false, filled));
        }
        showPage(player, s, TalkText.wrap("§f" + filled, de.aetherion.quests.dialog.DialogPace.WRAP_PX));
        LivingNpcLife life = LivingNpcLife.get();
        if (life != null) {
            life.gesture(player, id, filled);
        }
    }

    /**
     * Type out the next page of wrapped rows: at most {@link #PAGE_ROWS}, the rest waits in {@code pageRest}
     * (wrap() starts every row with the colour that was running, so a page break keeps it).
     */
    private void showPage(Player player, Session s, String rows) {
        String[] all = rows.split("\n", -1);
        if (all.length > PAGE_ROWS) {
            String[] cut = cutPage(all);
            s.current = cut[0];
            s.pageRest = cut[1];
        } else {
            s.current = rows;
            s.pageRest = null;
        }
        s.total = TalkText.visibleLength(s.current);
        s.shown = 0;
        s.acc = 0;
        // One reading speed for every line and every NPC; DialogPace books the read gap after it.
        s.cps = de.aetherion.quests.dialog.DialogPace.charsPerTick();
        s.typedAt = -1;
        s.lastLineAt = tick;
        renderBubble(s, true);
        if (s.paged) {
            fitBubbleHit(player, s);
        }
    }

    /**
     * Where a text of more than {@link #PAGE_ROWS} rows turns its page: after as many whole sentences as fit, so a
     * page ends where a thought ends and no stray word is left over for a page of its own ("...as your skills level"
     * / "up."). A sentence that is longer than a page is cut at a clause, or else by rows without a short last row.
     *
     * @return {this page's rows, the rows that wait}
     */
    static String[] cutPage(String[] all) {
        String flat = String.join(" ", all);
        int width = de.aetherion.quests.dialog.DialogPace.WRAP_PX;
        for (String marks : new String[] {".!?\u2026", ":;", ","}) {
            String page = null;
            int cut = -1;
            for (int i = 0; i < flat.length() - 2; i++) {
                if (marks.indexOf(flat.charAt(i)) < 0 || flat.charAt(i + 1) != ' ') {
                    continue;
                }
                String head = TalkText.wrap(flat.substring(0, i + 1), width);
                if (head.split("\n", -1).length > PAGE_ROWS) {
                    break;
                }
                // a clause cut must leave a real page on both sides
                if (marks.charAt(0) != '.' && TalkText.visibleLength(head) < 40) {
                    continue;
                }
                page = head;
                cut = i + 2;
            }
            if (page != null && TalkText.visibleLength(flat.substring(cut)) > 0) {
                return new String[] {page, TalkText.wrap(runningCodes(flat.substring(0, cut)) + flat.substring(cut), width)};
            }
        }
        int take = PAGE_ROWS;
        if (all.length == PAGE_ROWS + 1 && TalkText.visibleLength(all[PAGE_ROWS]) < 14) {
            take = PAGE_ROWS - 1;
        }
        return new String[] {String.join("\n", java.util.Arrays.copyOfRange(all, 0, take)),
                String.join("\n", java.util.Arrays.copyOfRange(all, take, all.length))};
    }

    /** The colour (and the formats set after it) still running at the end of {@code legacy}. */
    private static String runningCodes(String legacy) {
        String colour = "";
        StringBuilder formats = new StringBuilder();
        for (int i = 0; i < legacy.length() - 1; i++) {
            if (legacy.charAt(i) != '\u00a7') {
                continue;
            }
            char code = Character.toLowerCase(legacy.charAt(i + 1));
            if (code == 'r') {
                colour = "";
                formats.setLength(0);
            } else if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                colour = "\u00a7" + code;
                formats.setLength(0);
            } else if (code >= 'k' && code <= 'o') {
                formats.append('\u00a7').append(code);
            }
            i++;
        }
        return colour + formats;
    }

    /** The current line goes on with its next page. */
    private void nextPage(Player player, Session s) {
        String rest = s.pageRest;
        s.pageRest = null;
        if (rest != null) {
            showPage(player, s, rest);
        }
    }

    /**
     * Quest offer as reply chips + a quest card. Returns false when the in-world path
     * can't run — the caller then opens the chest {@code QuestAcceptGUI}.
     */
    public boolean offerQuest(
            Player player,
            QuestNPC npc,
            Quest quest,
            Quest conflicting,
            String gateFail,
            Runnable accept,
            Runnable decline,
            Runnable details
    ) {
        if (!enabledFor(player) || npc == null || quest == null) {
            return false;
        }
        String id = npc.getId().toLowerCase(Locale.ROOT);
        // a guest speaker (an editor NPC) offers its quest the same way as the story cast
        if (!LivingNpcService.isLiving(id) && !GuestSpeakers.has(id)) {
            return false;
        }
        Session s = sessions.get(player.getUniqueId());
        Location at = NpcPresence.locate(id);
        if (!near(player, at, maxDistance)) {
            return false;
        }
        if (s == null || !s.npcId.equals(id)) {
            if (s != null) {
                destroy(s, true);
            }
            s = open(player, id, npc.getName(), at);
            if (s == null) {
                return false;
            }
        }
        List<Choice> choices = new ArrayList<>();
        String title = de.aetherion.quests.lang.LangPack.questTitle(player, quest.getId(), quest.getTitle());
        String acceptCmd = "/aetherionquest accept " + quest.getId();
        String declineCmd = "/aetherionquest decline " + quest.getId();
        String detailsCmd = "/aetherionquest details " + quest.getId();
        if (gateFail != null) {
            String hint = de.aetherion.quests.util.QuestSkillGate.requirementHint(quest);
            line(player, id, npc.getName(), gateFail + (hint != null ? " " + hint : ""));
            String gotIt = ui(player, "got_it", "Got it.");
            choices.add(new Choice(gotIt, NamedTextColor.GRAY, decline, false, gotIt, declineCmd));
            choices.add(new Choice(ui(player, "numbers", "Show me the numbers"), NamedTextColor.DARK_GRAY, details, false, null, detailsCmd));
        } else if (conflicting != null) {
            String current = de.aetherion.quests.lang.LangPack.questTitle(player, conflicting.getId(), conflicting.getTitle());
            // Two-step in-world; the chat path has its own CONFIRM ABORT step.
            choices.add(new Choice(ui(player, "conflict_take", "Drop \"{0}\" & take this").replace("{0}", current), NamedTextColor.GOLD, accept, true,
                    ui(player, "conflict_take_echo", "Fine. I'll drop the other job."), acceptCmd));
            choices.add(new Choice(ui(player, "conflict_keep", "Keep my current job"), NamedTextColor.RED, decline, false,
                    ui(player, "conflict_keep_echo", "I'll finish what I started."), declineCmd));
            choices.add(new Choice(ui(player, "details", "Details…"), NamedTextColor.GRAY, details, false, null, detailsCmd));
        } else {
            choices.add(new Choice(CastBook.acceptLabel(id, quest.getId(), player), NamedTextColor.GREEN, accept, false,
                    CastBook.acceptLabel(id, quest.getId(), player), acceptCmd));
            choices.add(new Choice(CastBook.declineLabel(id, player), NamedTextColor.RED, decline, false,
                    CastBook.declineLabel(id, player), declineCmd));
            choices.add(new Choice(ui(player, "details", "Details…"), NamedTextColor.GRAY, details, false, null, detailsCmd));
        }
        // an offer left open is said over the hotbar, not in the chat: the NPC keeps it, a click on them brings it back
        Runnable stands = gateFail != null ? null : () -> ActionBarLane.show(player, Component.text(
                ui(player, "offer_stands", "{0}'s offer stands. ").replace("{0}", npc.getName()).trim(), NamedTextColor.GRAY));
        final Session session = s;
        presentWhenRead(session, () -> {
            session.questOffer = true;
            session.onTimeout = stands;
            showCard(player, session, quest, conflicting);
            session.timeoutTicks = chipTimeoutTicks;
            showChips(player, session, choices);
            LivingNpcLife life = LivingNpcLife.get();
            if (life != null) {
                life.emote(player, id, "?");
            }
        }, stands);
        return true;
    }

    /** Paged: reply chips wait until the last queued line has typed out (the ticker brings them); else now. */
    private void presentWhenRead(Session s, Runnable present, Runnable lost) {
        if (s.paged && (s.shown < s.total || !s.queue.isEmpty() || s.pageRest != null)) {
            s.pending = present;
            s.pendingLost = lost;
            return;
        }
        s.pending = null;
        s.pendingLost = null;
        present.run();
    }

    private void runPending(Session s) {
        Runnable present = s.pending;
        s.pending = null;
        s.pendingLost = null;
        if (present != null) {
            present.run();
        }
    }

    /** Generic reply chips (topics, help desk, "bye"). */
    public boolean choices(Player player, String npcId, String displayName, List<Choice> choices) {
        if (!enabledFor(player) || npcId == null || choices == null || choices.isEmpty()) {
            return false;
        }
        String id = npcId.toLowerCase(Locale.ROOT);
        if (!LivingNpcService.isLiving(id) && !GuestSpeakers.has(id)) {
            return false;
        }
        Location at = NpcPresence.locate(id);
        if (!near(player, at, maxDistance)) {
            return false;
        }
        Session s = sessions.get(player.getUniqueId());
        if (s == null || !s.npcId.equals(id)) {
            if (s != null) {
                destroy(s, true);
            }
            s = open(player, id, displayName, at);
            if (s == null) {
                return false;
            }
        }
        final Session session = s;
        presentWhenRead(session, () -> {
            session.questOffer = false;
            session.onTimeout = null;
            // Small talk is optional: short-lived, and it never grabs the hotbar wheel.
            session.timeoutTicks = Math.min(chipTimeoutTicks, 20L * 18L);
            showChips(player, session, choices);
        }, null);
        return true;
    }

    /**
     * One row of a {@link #menu} card in the quest card's inks: a row starting with "• " gets the card's faint bullet,
     * an empty text is a small gap.
     */
    public record CardRow(String text, TextColor color, boolean bold) {
        public static CardRow gap() {
            return new CardRow("", null, false);
        }
    }

    /**
     * A menu beside a speaker that is not a quest offer (round islewalk: the notice board's jobs). The caller's rows
     * stand on a card in the quest card's look and place, under the speaker's name; the reply chips (1 to 5) stand on
     * the other side and keep the hotbar wheel like an offer's. The card folds away with the chips when one is picked.
     * False when the in-world talk cannot run for this player (classic talk, too far, talk off).
     */
    public boolean menu(Player player, String npcId, String displayName, List<CardRow> rows, List<Choice> choices) {
        if (!enabledFor(player) || npcId == null || choices == null || choices.isEmpty()) {
            return false;
        }
        String id = npcId.toLowerCase(Locale.ROOT);
        if (!LivingNpcService.isLiving(id) && !GuestSpeakers.has(id)) {
            return false;
        }
        Location at = NpcPresence.locate(id);
        if (!near(player, at, maxDistance)) {
            return false;
        }
        Session s = sessions.get(player.getUniqueId());
        if (s == null || !s.npcId.equals(id)) {
            if (s != null) {
                destroy(s, true);
            }
            s = open(player, id, displayName, at);
            if (s == null) {
                return false;
            }
        }
        final Session session = s;
        presentWhenRead(session, () -> {
            session.questOffer = true;
            session.onTimeout = null;
            showRowsCard(player, session, rows);
            session.timeoutTicks = chipTimeoutTicks;
            showChips(player, session, choices);
        }, null);
        return true;
    }

    /** {@link #menu}'s card: the speaker's name, then the caller's rows. */
    private void showRowsCard(Player player, Session s, List<CardRow> rows) {
        if (s.card != null) {
            s.card.kill();
            s.card = null;
        }
        Location npcAt = s.npcAt != null ? s.npcAt : NpcPresence.locate(s.npcId);
        if (npcAt == null || rows == null || rows.isEmpty()) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        int width = 0;
        s.facing = horizontal(player.getLocation().toVector().subtract(npcAt.toVector()));
        restage(player, s, npcAt);
        String who = " " + TalkChrome.smallCaps(TalkText.strip(s.npcName)) + " ";
        lines.add(Component.text(who, s.accent));
        width = Math.max(width, TalkChrome.width(who, false));
        for (CardRow row : rows) {
            if (row == null) {
                continue;
            }
            String text = row.text() == null ? "" : TalkText.strip(row.text());
            if (text.isEmpty()) {
                lines.add(Component.text(" "));
                width = Math.max(width, 4);
                continue;
            }
            TextColor color = row.color() == null ? TalkChrome.TEXT : row.color();
            Component line;
            String shown;
            if (text.startsWith("• ")) {
                shown = " • " + text.substring(2) + " ";
                line = Component.text(" • ", TalkChrome.FAINT).append(Component.text(text.substring(2) + " ", color));
            } else {
                shown = " " + text + " ";
                line = Component.text(shown, color);
            }
            if (row.bold()) {
                line = line.decorate(TextDecoration.BOLD);
            }
            lines.add(line);
            width = Math.max(width, TalkChrome.width(shown, row.bold()));
        }
        presentCard(player, s, npcAt, lines, width);
    }

    /** Drop reply chips (e.g. chat button used) but keep the bubble for the reaction line. */
    public void clearChips(Player player) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        if (s != null) {
            clearChips(s, true);
            collapseCard(s);
        }
    }

    public void end(Player player) {
        Session s = player == null ? null : sessions.get(player.getUniqueId());
        if (s != null) {
            destroy(s, true);
        }
    }

    /**
     * Ambient one-liner above an NPC (greetings, banter), visible only to {@code viewers}.
     * It grows out of the NPC's badge like the talk field (a guest without our badge brings its own),
     * and the quest coin steps aside for the length of the line. One line per NPC at a time.
     */
    public void bark(String npcId, String displayName, String legacyLine, Collection<? extends Player> viewers, int ticks) {
        if (!enabled || npcId == null || legacyLine == null || viewers == null || viewers.isEmpty()) {
            return;
        }
        String id = npcId.toLowerCase(Locale.ROOT);
        Location at = NpcPresence.locate(id);
        if (at == null || at.getWorld() == null) {
            return;
        }
        List<Player> audience = new ArrayList<>();
        for (Player p : viewers) {
            if (p != null && p.isOnline() && enabledFor(p) && !isTalkingWith(p, id)
                    && p.getWorld().equals(at.getWorld())) {
                audience.add(p);
            }
        }
        if (audience.isEmpty()) {
            return;
        }
        Bark old = barks.remove(id);
        if (old != null && old.field != null) {
            old.field.kill();
        }
        QuestMarkerManager markers = plugin.getMarkerManager();
        boolean plate = markers != null && markers.hasNameplate(id);
        TextColor accent = TalkChrome.accentOf(id);
        String name = TalkText.strip(displayName == null ? id : displayName);
        String said = audience.size() > 1
                ? legacyLine.replace("{player}", "you")
                : TalkText.fill(audience.get(0), legacyLine);
        String body = TalkText.wrap("§f" + said, 150);

        TalkField field = TalkField.open(plugin, this::spawnText, anchor(plate, at), TalkChrome.BARK_SCALE, accent,
                plate ? markers.badgeWidth(id) : 0, plate ? null : new NpcBadge.Spec(name, accent, null));
        if (field == null) {
            return;
        }
        field.content(LEGACY.deserialize(body), TalkChrome.legacyBlockWidth(body), body.split("\n", -1).length);
        Bark bark = new Bark();
        bark.field = field;
        bark.plate = plate;
        int life = Math.max(40, ticks);
        bark.until = tick + life;
        for (Player p : audience) {
            field.show(p);
            bark.viewers.add(p.getUniqueId());
            if (!GuestSpeakers.silent(id)) {
                NpcPresence.blip(p, id, 0.16f);
            }
            if (plate) {
                markers.quiet(p, id, life + 3);
            }
        }
        field.bloom();
        barks.put(id, bark);
    }

    /* =====================================================================
     * Session lifecycle
     * ===================================================================== */

    private Session open(Player player, String npcId, String displayName, Location npcAt) {
        if (npcAt == null || npcAt.getWorld() == null) {
            return null;
        }
        Session s = new Session(player.getUniqueId(), npcId, ++tokenSeq);
        s.paged = pagedFor(player);
        s.npcName = displayName == null || displayName.isBlank() ? npcId : displayName;
        QuestMarkerManager markers = plugin.getMarkerManager();
        s.accent = TalkChrome.accentOf(npcId);
        s.plate = markers != null && markers.hasNameplate(npcId);
        s.npcAt = npcAt.clone();
        s.facing = horizontal(player.getLocation().toVector().subtract(npcAt.toVector()));
        restage(player, s, npcAt);
        s.field = TalkField.open(plugin, this::spawnText, bubblePos(s, npcAt), bubbleScale, s.accent,
                s.plate ? markers.badgeWidth(npcId) : 0,
                s.plate ? null : new NpcBadge.Spec(s.npcName, s.accent, null));
        if (s.field == null) {
            return null;
        }
        // An ambient line from this NPC would sit in the same place — the conversation wins.
        Bark bark = barks.get(npcId);
        if (bark != null && bark.viewers.remove(player.getUniqueId()) && bark.field != null) {
            bark.field.hide(player);
        }
        s.field.show(player);
        sessions.put(player.getUniqueId(), s);
        if (markers != null) {
            markers.setTalking(player, npcId);
        }
        NpcMemory memory = NpcMemory.get();
        if (memory != null) {
            memory.noteTalk(player.getUniqueId(), npcId);
        }
        return s;
    }

    private void destroy(Session s, boolean animate) {
        sessions.remove(s.playerId, s);
        clickTargets.remove(s.playerId);
        if (s.npcAt != null) {
            recentNpc.put(s.playerId, new Recent(s.npcAt.clone(), tick));
        }
        kill(s.bubbleHit);
        s.bubbleHit = null;
        if (s.paged) {
            Runnable lost = s.pending != null ? s.pendingLost : null;
            s.pending = null;
            s.pendingLost = null;
            if (lost != null) {
                try {
                    lost.run();
                } catch (RuntimeException ignored) {
                    // the offer line is a courtesy
                }
            }
            logConversation(s);
        }
        clearChips(s, animate);
        if (animate) {
            if (s.field != null) {
                s.field.collapse();
            }
            collapseCard(s);
        } else {
            if (s.field != null) {
                s.field.kill();
            }
            if (s.card != null) {
                s.card.kill();
            }
        }
        s.card = null;
        Player player = Bukkit.getPlayer(s.playerId);
        QuestMarkerManager markers = plugin.getMarkerManager();
        if (player != null && markers != null && !sessions.containsKey(s.playerId)) {
            // The coin waits for the field to fold back into the badge, then pops back in.
            markers.clearTalking(player);
        }
    }

    /* =====================================================================
     * Rendering
     * ===================================================================== */

    private void renderBubble(Session s, boolean fresh) {
        if (s.field == null || !s.field.valid()) {
            return;
        }
        if (fresh) {
            // Sized once per page on the fully typed text — the field never changes while the page types out
            // (the untyped rest is drawn in the field's own ink).
            int[] box = bubbleBox(s);
            s.field.content(bubbleText(s, s.total), box[0], box[1]);
        }
        s.field.body(bubbleText(s, s.shown));
        if (fresh && !s.bloomed) {
            s.bloomed = true;
            s.field.bloom();
        }
    }

    /** The page typed up to {@code shown}: the rest in the field's own ink, then the ▾ cue (paged talk). */
    private Component bubbleText(Session s, int shown) {
        Component page = LEGACY.deserialize(TalkText.truncate(s.current, shown));
        if (shown < s.total) {
            // Untyped remainder in the field's own ink: the rows keep their final width from the first frame,
            // so nothing jumps while the page types out.
            page = page.append(Component.text(TalkText.rest(s.current, shown), TalkChrome.inkText(s.accent)));
        }
        if (s.paged) {
            // ▾ = more is coming, click; it breathes while it waits (drawn in ink otherwise, so the box never changes)
            boolean more = shown >= s.total && (!s.queue.isEmpty() || s.pageRest != null);
            TextColor cue = !more ? TalkChrome.inkText(s.accent)
                    : s.cueOn ? s.accent : TalkChrome.mix(s.accent, TalkChrome.FAINT, 0.55);
            page = page.append(Component.text(" " + CUE, cue));
        }
        return page;
    }

    /** {widest row px, row count} of the fully typed page. */
    private int[] bubbleBox(Session s) {
        int width = 0;
        String[] rows = s.current.split("\n", -1);
        for (int i = 0; i < rows.length; i++) {
            int w = TalkChrome.legacyWidth(rows[i]);
            if (s.paged && i == rows.length - 1) {
                w += TalkChrome.width(" " + CUE, false);
            }
            width = Math.max(width, w);
        }
        return new int[] {width, Math.max(1, rows.length)};
    }

    private void showChips(Player player, Session s, List<Choice> choices) {
        clearChips(s, true);
        kill(s.bubbleHit);
        s.bubbleHit = null;
        Location npcAt = s.npcAt != null ? s.npcAt : NpcPresence.locate(s.npcId);
        if (npcAt == null) {
            return;
        }
        s.facing = horizontal(player.getLocation().toVector().subtract(npcAt.toVector()));
        restage(player, s, npcAt);
        int n = Math.min(choices.size(), 5);
        // One width for the whole column (incl. the bold focus / "Sure?" states): the replies
        // read as a menu, and focusing one never changes its size.
        int widest = 0;
        String armedLabel = ui(player, "armed", "Sure? Click again");
        for (int i = 0; i < n; i++) {
            Choice c = choices.get(i);
            String key = String.valueOf(i + 1);
            widest = Math.max(widest, chipContentWidth(key, c.label(), true));
            if (c.confirm()) {
                widest = Math.max(widest, chipContentWidth(key, armedLabel, true));
            }
        }
        // The panel pads the column itself: just the leading space's worth on the right as well.
        s.chipWidthPx = widest + 4;
        Vector back = right(s.facing).multiply(-TalkChrome.DEAL);
        for (int i = 0; i < n; i++) {
            ChipView chip = new ChipView();
            chip.choice = choices.get(i);
            chip.index = i;
            Location home = chipHome(s, npcAt, i);
            chip.panel = RoundPanel.open(plugin, this::spawnText, home.clone().add(back), TalkChrome.CHIP_SCALE,
                    chipEdge(s, false, false), chipInk(s, false, false));
            if (chip.panel == null) {
                continue;
            }
            ChipLabel label = chipLabel(player, s, chip, false, false);
            chip.panel.content(label.text(), label.width(), s.chipWidthPx, 1);
            List<Location> spots = hitSpots(s, home);
            float tile = (float) hitTile(s);
            for (Location spot : spots) {
                Interaction hit = spawn(spot, Interaction.class, it -> {
                    it.setInteractionWidth(tile);
                    it.setInteractionHeight((float) HIT_HEIGHT);
                    it.setResponsive(false);
                });
                if (hit != null) {
                    chip.hitboxes.add(hit);
                    player.showEntity(plugin, hit);
                }
            }
            chip.panel.show(player);
            final Session session = s;
            // Deal out of the NPC, one after another.
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (sessions.get(session.playerId) != session || !session.chips.contains(chip) || session.npcAt == null) {
                    return;
                }
                chip.panel.teleport(chipHome(session, session.npcAt, chip.index));
                chip.panel.bloom(0);
            }, 1L + i * 2L);
            s.chips.add(chip);
        }
        s.hover = -1;
        s.chipsAt = tick;
        if (chatReplies && !s.paged) {
            sendChatReplies(player, s);
        }
        if (s.questOffer) {
            ActionBarLane.show(player, TalkGlyphs.leftClick()
                    .append(Component.text(ui(player, "hint_offer", "Look at a reply + click  ·  "), TalkChrome.HINT))
                    .append(TalkGlyphs.scroll())
                    .append(Component.text(ui(player, "hint_offer_scroll", "or scroll + click"), TalkChrome.HINT)));
        } else {
            ActionBarLane.show(player, TalkGlyphs.leftClick()
                    .append(Component.text(ui(player, "hint_topics", "Look at a reply + click — or just walk on"), TalkChrome.MUTED)));
        }
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.MASTER, 0.25f, 1.6f);
    }

    private void sendChatReplies(Player player, Session s) {
        Component line = Component.text("  » ", s.accent);
        for (int i = 0; i < s.chips.size(); i++) {
            ChipView chip = s.chips.get(i);
            String command = chip.choice.chatCommand() != null
                    ? chip.choice.chatCommand()
                    : CMD + " pick " + s.token + " " + i;
            if (i > 0) {
                line = line.append(Component.text("  ", NamedTextColor.DARK_GRAY));
            }
            line = line.append(chatButton("[" + chip.choice.label() + "]", TalkChrome.soft(chip.choice.color()), command,
                    chip.choice.label()));
        }
        player.sendMessage(line);
    }

    private static Component chatButton(String label, TextColor color, String command, String hover) {
        return Component.text(label, color)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(Component.text(hover, NamedTextColor.GRAY)));
    }

    /**
     * " 1  Label" — key column, label (the panel lays it left in the column's box). Rest: faint key,
     * label in its (softened) meaning colour. Focus: key in the NPC's accent, label lifted
     * and bold. Armed: amber "Sure? Click again".
     */
    private ChipLabel chipLabel(Player player, Session s, ChipView chip, boolean focus, boolean armed) {
        String label = armed ? ui(player, "armed", "Sure? Click again") : chip.choice.label();
        String key = String.valueOf(chip.index + 1);
        boolean strong = focus || armed;
        TextColor keyColor = armed ? TalkChrome.AMBER : focus ? s.accent : TalkChrome.FAINT;
        TextColor labelColor = armed ? TalkChrome.AMBER
                : focus ? TalkChrome.bright(chip.choice.color()) : TalkChrome.soft(chip.choice.color());
        int used = chipContentWidth(key, label, strong);
        Component text = Component.text(" ")
                .append(Component.text(key, keyColor).decoration(TextDecoration.BOLD, strong))
                .append(Component.text("  "))
                .append(Component.text(label, labelColor).decoration(TextDecoration.BOLD, strong));
        return new ChipLabel(text, used);
    }

    private static int chipContentWidth(String key, String label, boolean strong) {
        return 4 + TalkChrome.width(key, strong) + 8 + TalkChrome.width(TalkText.strip(label), strong);
    }

    private void focusChip(Player player, Session s, ChipView chip, boolean focus) {
        if (chip.panel == null || !chip.panel.valid()) {
            return;
        }
        boolean armed = focus && chip.armed;
        ChipLabel label = chipLabel(player, s, chip, focus, armed);
        chip.panel.content(label.text(), label.width(), s.chipWidthPx, 1);
        chip.panel.tone(chipEdge(s, focus, armed), chipInk(s, focus, armed), 2);
        chip.panel.zoom(focus ? TalkChrome.CHIP_FOCUS_ZOOM : 1f, 2);
    }

    /**
     * A reply's rim: the NPC's colour, quiet at rest and full under the crosshair (amber once armed). With
     * {@code talk-ux.bubble-frame} off, replies at rest have no coloured edge.
     */
    private Color chipEdge(Session s, boolean focus, boolean armed) {
        if (!focus && !armed && !frame) {
            return TalkChrome.ink(255);
        }
        TextColor tone = armed ? TalkChrome.AMBER : s.accent;
        return RoundPanel.solid(TalkChrome.mix(tone, TalkChrome.INK, focus || armed ? 0.08 : 0.55));
    }

    /** A reply's body: ink, with a breath of the rim's colour under the crosshair. */
    private static Color chipInk(Session s, boolean focus, boolean armed) {
        if (!focus && !armed) {
            return TalkChrome.ink(255);
        }
        return TalkChrome.inkTint(armed ? TalkChrome.AMBER : s.accent, 0.16, 255);
    }

    /** Click boxes per reply: as many narrow tiles as it takes to cover its width. */
    private static int hitTiles(Session s) {
        double width = RoundPanel.widthOf(s.chipWidthPx, TalkChrome.CHIP_SCALE);
        return Math.max(1, (int) Math.ceil(width / HIT_TILE - 1.0E-6));
    }

    private static double hitTile(Session s) {
        return RoundPanel.widthOf(s.chipWidthPx, TalkChrome.CHIP_SCALE) / hitTiles(s);
    }

    /** Where a reply's click tiles stand (their bottom centres), in a row across the reply at {@code home}. */
    private static List<Location> hitSpots(Session s, Location home) {
        int n = hitTiles(s);
        double tile = hitTile(s);
        double width = tile * n;
        double mid = RoundPanel.midOver(1, TalkChrome.CHIP_SCALE);
        Vector side = right(s.facing);
        List<Location> spots = new ArrayList<>(n);
        for (int j = 0; j < n; j++) {
            spots.add(home.clone()
                    .add(side.clone().multiply((j + 0.5) * tile - width / 2.0))
                    .add(0, mid - HIT_HEIGHT / 2.0, 0));
        }
        return spots;
    }

    /**
     * The quest as a small document beside the NPC: who (small caps, accent), what (gold
     * title, muted brief), then goals and pay. Left of the NPC, top-aligned with the replies.
     */
    private void showCard(Player player, Session s, Quest quest, Quest conflicting) {
        if (s.card != null) {
            s.card.kill();
            s.card = null;
        }
        Location npcAt = s.npcAt != null ? s.npcAt : NpcPresence.locate(s.npcId);
        if (npcAt == null) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        int[] width = {0};
        java.util.function.BiConsumer<Component, Integer> add = (c, w) -> {
            lines.add(c);
            width[0] = Math.max(width[0], w);
        };
        s.facing = horizontal(player.getLocation().toVector().subtract(npcAt.toVector()));
        restage(player, s, npcAt);
        String who = " " + TalkChrome.smallCaps(TalkText.strip(s.npcName)) + " ";
        add.accept(Component.text(who, s.accent), TalkChrome.width(who, false));
        String title = " " + TalkText.strip(de.aetherion.quests.lang.LangPack.questTitle(player, quest.getId(), quest.getTitle())) + " ";
        add.accept(Component.text(title, TalkChrome.QUEST, TextDecoration.BOLD), TalkChrome.width(title, true));
        String desc = de.aetherion.quests.lang.LangPack.questDescription(player, quest.getId(),
                quest.getDescription() == null ? "" : quest.getDescription());
        if (desc != null && !desc.isBlank()) {
            for (String l : TalkText.wrap(TalkText.strip(desc), 150).split("\n")) {
                String line = " " + l + " ";
                add.accept(Component.text(line, TalkChrome.MUTED), TalkChrome.width(line, false));
            }
        }
        if (!quest.getObjectives().isEmpty()) {
            add.accept(Component.text(" "), 4);
            String label = " " + TalkChrome.smallCaps(ui(player, "goals", "Goals")) + " ";
            add.accept(Component.text(label, TalkChrome.mix(TalkChrome.QUEST, TalkChrome.MUTED, 0.35)), TalkChrome.width(label, false));
            for (Objective objective : quest.getObjectives()) {
                if (objective == null) {
                    continue;
                }
                String name = TalkText.strip(objective.getDisplayName() != null ? objective.getDisplayName() : pretty(objective.getTarget()));
                String amount = " ×" + Math.max(1, objective.getAmount());
                add.accept(Component.text(" • ", TalkChrome.FAINT)
                                .append(Component.text(name, TalkChrome.TEXT))
                                .append(Component.text(amount + " ", TalkChrome.FAINT)),
                        TalkChrome.width(" • " + name + amount + " ", false));
            }
        }
        if (!quest.getRewards().isEmpty()) {
            if (quest.getObjectives().isEmpty()) {
                add.accept(Component.text(" "), 4);
            }
            String label = " " + TalkChrome.smallCaps(ui(player, "pays", "Pays")) + " ";
            add.accept(Component.text(label, TalkChrome.mix(TalkChrome.READY, TalkChrome.MUTED, 0.35)), TalkChrome.width(label, false));
            for (Reward reward : quest.getRewards()) {
                if (reward == null) {
                    continue;
                }
                String amount = String.valueOf(reward.getAmount());
                String name = TalkText.strip(reward.label());
                add.accept(Component.text(" • ", TalkChrome.FAINT)
                                .append(Component.text(amount, TalkChrome.READY))
                                .append(Component.text(" " + name + " ", TalkChrome.TEXT)),
                        TalkChrome.width(" • " + amount + " " + name + " ", false));
            }
        }
        if (conflicting != null) {
            String warn = " ⚠ " + ui(player, "replaces", "Replaces your current job") + " ";
            add.accept(Component.text(warn, TalkChrome.WARN), TalkChrome.width(warn, false));
        }
        presentCard(player, s, npcAt, lines, width[0]);
    }

    /** Stands a card of these lines left of the speaker and blooms it (the quest card and {@link #menu}'s). */
    private void presentCard(Player player, Session s, Location npcAt, List<Component> lines, int widthPx) {
        Component body = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                body = body.append(Component.newline());
            }
            body = body.append(lines.get(i));
        }
        s.cardWidthPx = widthPx;
        s.cardLines = lines.size();
        Location home = cardHome(s, npcAt);
        Location from = home.clone().add(right(s.facing).multiply(TalkChrome.DEAL));
        // The talk field's look: an ink body in a rim of the NPC's colour.
        Color edge = frame ? RoundPanel.solid(TalkChrome.mix(s.accent, TalkChrome.INK, 0.22)) : TalkChrome.ink(255);
        s.card = RoundPanel.open(plugin, this::spawnText, from, TalkChrome.CARD_SCALE, edge, TalkChrome.ink(255));
        if (s.card == null) {
            return;
        }
        s.card.content(body, s.cardWidthPx, s.cardWidthPx, s.cardLines);
        s.card.show(player);
        final RoundPanel card = s.card;
        final Session session = s;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (session.card != card || session.npcAt == null) {
                return;
            }
            card.teleport(cardHome(session, session.npcAt));
            card.bloom(0);
        }, 2L);
    }

    /** German overlay for fixed talk-UI strings ({@code ui.talk_ux.<key>}); English passes through as written. */
    private static String ui(Player player, String key, String english) {
        return de.aetherion.quests.lang.LangPack.ui(player, "talk_ux." + key, english);
    }

    private static String pretty(String raw) {
        if (raw == null) {
            return "?";
        }
        String t = raw.replace('_', ' ').toLowerCase(Locale.ROOT);
        return t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    /** Replies fold back toward the NPC (or vanish at once when {@code animate} is false). */
    private void clearChips(Session s, boolean animate) {
        Vector tuck = right(s.facing).multiply(-TalkChrome.DEAL);
        for (ChipView chip : s.chips) {
            if (chip.panel != null) {
                if (animate) {
                    Location at = chip.panel.location();
                    chip.panel.collapse(at == null ? null : at.add(tuck));
                } else {
                    chip.panel.kill();
                }
            }
            for (Interaction hit : chip.hitboxes) {
                kill(hit);
            }
            chip.hitboxes.clear();
        }
        s.chips.clear();
        s.hover = -1;
    }

    private void collapseCard(Session s) {
        if (s.card == null) {
            return;
        }
        Location at = s.card.location();
        s.card.collapse(at == null ? null : at.add(right(s.facing).multiply(TalkChrome.DEAL)));
        s.card = null;
    }

    /* =====================================================================
     * Tick
     * ===================================================================== */

    /**
     * "Something is happening at this NPC" (Robb 2026-12-05: "wenn bei npcs wie dobb was passiert, wär cool, wenn
     * das iwie dezent markiert is"): a gold "!" pops over the head for a few seconds and a soft two-note call comes
     * from where the NPC stands, so the ear finds it too. No particles, nothing in chat; the same two notes every
     * time, never a random pitch. Use it for a moment the player can act on (Dobb's tub is stuck), not for chatter.
     */
    public void notice(String npcId, Collection<? extends Player> viewers) {
        if (!enabled || npcId == null || viewers == null || viewers.isEmpty()) {
            return;
        }
        String id = npcId.toLowerCase(Locale.ROOT);
        Location at = NpcPresence.locate(id);
        if (at == null || at.getWorld() == null) {
            return;
        }
        List<Player> audience = new ArrayList<>();
        for (Player p : viewers) {
            if (p != null && p.isOnline() && p.getWorld().equals(at.getWorld())
                    && p.getLocation().distanceSquared(at) <= 40.0 * 40.0) {
                audience.add(p);
            }
        }
        if (audience.isEmpty()) {
            return;
        }
        Notice old = notices.remove(id);
        if (old != null) {
            kill(old.mark);
        }
        QuestMarkerManager markers = plugin.getMarkerManager();
        Notice notice = new Notice();
        notice.plate = markers != null && markers.hasNameplate(id);
        notice.born = tick;
        notice.mark = spawnText(noticeAt(notice.plate, at), d -> {
            TalkChrome.base(d);
            d.setShadowed(false);
            d.setBackgroundColor(TalkChrome.none());
            d.setAlignment(TextDisplay.TextAlignment.CENTER);
            d.text(NpcBadge.coin(TalkChrome.Mark.AVAILABLE));
            d.setTransformation(noticeSize(0.01f));
        });
        if (notice.mark == null) {
            return;
        }
        notices.put(id, notice);
        Location from = at.clone().add(0, 1.6, 0);
        for (Player p : audience) {
            p.showEntity(plugin, notice.mark);
            p.playSound(from, Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.NEUTRAL, 0.55f, 1.26f);
        }
        TextDisplay mark = notice.mark;
        Bukkit.getScheduler().runTaskLater(plugin, () -> TalkChrome.animate(mark, noticeSize(1.25f), 3), 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            TalkChrome.animate(mark, noticeSize(1.0f), 3);
            for (Player p : audience) {
                if (p.isOnline()) {
                    p.playSound(from, Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.NEUTRAL, 0.5f, 1.68f);
                }
            }
        }, 4L);
    }

    private static Location noticeAt(boolean plate, Location npcFeet) {
        return anchor(plate, npcFeet).add(0, NOTICE_LIFT, 0);
    }

    /** The coin glyph is 11 px wide and sits on the display's origin: centred, {@code k} times its size. */
    private static org.bukkit.util.Transformation noticeSize(float k) {
        float size = TalkChrome.BADGE_SCALE * NOTICE_SIZE * Math.max(0.01f, k);
        // the display turns to each viewer, so its own -X is that viewer's left
        return new org.bukkit.util.Transformation(new org.joml.Vector3f(-NOTICE_LEFT, 0f, 0.03f), new org.joml.AxisAngle4f(),
                new org.joml.Vector3f(size, size, size), new org.joml.AxisAngle4f());
    }

    private void tickNotices() {
        Iterator<Map.Entry<String, Notice>> it = notices.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Notice> e = it.next();
            Notice n = e.getValue();
            long age = tick - n.born;
            if (n.mark == null || !n.mark.isValid() || age >= NOTICE_TICKS) {
                kill(n.mark);
                it.remove();
                continue;
            }
            if (age == NOTICE_TICKS - 5) {
                TalkChrome.animate(n.mark, noticeSize(0.01f), 4);
            }
            if (tick % 2 == 0) {
                Location at = NpcPresence.locate(e.getKey());
                Location now = n.mark.getLocation();
                if (at != null && at.getWorld() == now.getWorld()) {
                    Location target = noticeAt(n.plate, at);
                    if (now.distanceSquared(target) > 0.0004) {
                        n.mark.teleport(target);
                    }
                }
            }
        }
    }

    private void tickAll() {
        tick++;
        if (!notices.isEmpty()) {
            tickNotices();
        }
        if (!sessions.isEmpty()) {
            for (Session s : List.copyOf(sessions.values())) {
                try {
                    tickSession(s);
                } catch (RuntimeException ex) {
                    plugin.getLogger().warning("Talk session error (" + s.npcId + "): " + ex.getMessage());
                    destroy(s, false);
                }
            }
        }
        // every second tick: a speaker who walks (Dobb behind his tub) takes the bubble along on his own beat; the
        // displays glide three ticks, so a new target every two keeps them moving instead of stop-and-go
        if (!barks.isEmpty() && tick % 2 == 0) {
            Iterator<Map.Entry<String, Bark>> it = barks.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, Bark> e = it.next();
                Bark b = e.getValue();
                if (tick >= b.until || b.field == null || !b.field.valid() || b.viewers.isEmpty()) {
                    if (b.field != null) {
                        b.field.collapse();
                    }
                    it.remove();
                    continue;
                }
                Location at = NpcPresence.locate(e.getKey());
                Location now = b.field.location();
                if (at != null && now != null && at.getWorld() == now.getWorld()) {
                    Location target = anchor(b.plate, at);
                    if (now.distanceSquared(target) > 0.0004) {
                        b.field.teleport(target);
                    }
                }
            }
        }
    }

    private void tickSession(Session s) {
        Player player = Bukkit.getPlayer(s.playerId);
        if (player == null || !player.isOnline()) {
            destroy(s, false);
            return;
        }
        if (tick - s.lastRefresh >= 5) {
            s.lastRefresh = tick;
            Location at = NpcPresence.locate(s.npcId);
            if (!near(player, at, maxDistance)) {
                if (s.questOffer && s.onTimeout != null && !s.chips.isEmpty()) {
                    s.onTimeout.run();
                }
                destroy(s, true);
                return;
            }
            Vector facing = horizontal(player.getLocation().toVector().subtract(at.toVector()));
            boolean moved = s.npcAt == null || s.npcAt.distanceSquared(at) > 0.0025;
            boolean orbited = s.facing.dot(facing) < ORBIT_DOT;
            // pushed out toward the listener, and the listener stepped closer: never into their face
            boolean crowded = s.push > 0.0 && horizontalDistance(player.getEyeLocation(), at) - PUSH_KEEP < s.push - 0.01;
            if (moved || orbited || crowded) {
                // NPC shifted or the listener walked around: the whole composition follows,
                // so bubble, replies and card always face the one who's talking.
                s.npcAt = at.clone();
                if (orbited) {
                    s.facing = facing;
                }
                restage(player, s, s.npcAt);
                layout(s);
            }
        } else if (tick % 2 == 0 && s.npcAt != null) {
            // between the refreshes: a walking speaker (Robb 2026-12-05: "dobbs dialog is immernoch abgehackt").
            // The bubble used to get a new target every five ticks and glide for three, so it moved and stood
            // in turns. Now it follows on every second tick and never comes to rest while the NPC walks.
            Location at = NpcPresence.locate(s.npcId);
            if (at != null && at.getWorld() == s.npcAt.getWorld() && s.npcAt.distanceSquared(at) > 0.0004) {
                s.npcAt = at.clone();
                layout(s);
            }
        }
        // Typewriter
        if (s.shown < s.total) {
            s.acc += s.cps;
            int before = s.shown;
            while (s.acc >= 1.0 && s.shown < s.total) {
                s.shown++;
                s.acc -= 1.0;
            }
            if (s.shown != before) {
                // a silent guest (the notice board, round islewalk) types without a voice
                if (voiceBlips && tick - s.lastBlip >= 2 && !GuestSpeakers.silent(s.npcId)) {
                    for (int i = before; i < s.shown; i++) {
                        if (Character.isLetterOrDigit(TalkText.visibleCharAt(s.current, i))) {
                            NpcPresence.blip(player, s.npcId, 0.13f);
                            s.lastBlip = tick;
                            break;
                        }
                    }
                }
                if (s.shown >= s.total) {
                    s.typedAt = tick;
                }
                renderBubble(s, false);
            }
        } else if (s.typedAt < 0) {
            s.typedAt = tick;
            renderBubble(s, false);
        }
        // Not paged: a long line turns its own pages once each has been read
        if (!s.paged && s.pageRest != null && s.typedAt >= 0
                && tick - s.typedAt >= de.aetherion.quests.dialog.DialogPace.readGapTicks() + 20) {
            nextPage(player, s);
        }
        // Chips: hover + timeout
        if (!s.chips.isEmpty()) {
            clickTargets.remove(s.playerId);
            // Every tick (a few dot products): the lit reply follows the crosshair without lag.
            updateHover(player, s);
            if (tick - s.chipsAt > (s.timeoutTicks > 0 ? s.timeoutTicks : chipTimeoutTicks)) {
                if (s.questOffer && s.onTimeout != null) {
                    s.onTimeout.run();
                }
                destroy(s, true);
            }
            return;
        }
        if (s.paged) {
            tickPaged(player, s);
            return;
        }
        // No chips: fade after the line has been on screen long enough
        if (s.pageRest == null && s.typedAt >= 0 && tick - s.typedAt > lingerTicks && tick - s.lastLineAt > lingerTicks) {
            destroy(s, true);
        }
    }

    /** Paged: hold a typed line until the click, bring the chips once all is read, fold the last line late. */
    private void tickPaged(Player player, Session s) {
        if (s.npcAt != null && s.npcAt.getWorld() != null) {
            clickTargets.put(s.playerId, new Target(s.npcId, s.npcAt.getWorld().getName(),
                    s.npcAt.getX(), s.npcAt.getY(), s.npcAt.getZ()));
        }
        // Opened while a big card was up: the first line comes once the card has gone.
        if ((s.current == null || s.current.isBlank()) && !s.queue.isEmpty()) {
            if (!HudCards.blocking(player)) {
                showLine(player, s, s.queue.poll());
            }
            return;
        }
        if (s.typedAt < 0 || s.shown < s.total) {
            return;
        }
        if (!s.queue.isEmpty() || s.pageRest != null) {
            if (tick % 10 == 0) {
                s.cueOn = !s.cueOn;
                renderBubble(s, false);
            }
            if (advances.getOrDefault(s.playerId, 0) < 3 && tick - s.typedAt >= 30 && tick - s.lastHint >= 80) {
                s.lastHint = tick;
                ActionBarLane.show(player, TalkGlyphs.leftClick()
                        .append(Component.text(ui(player, "continue_hint", "Click to continue"), TalkChrome.HINT)));
            }
            return;
        }
        if (s.pending != null) {
            if (tick - s.typedAt >= de.aetherion.quests.dialog.DialogPace.REPLY_LAG_TICKS) {
                runPending(s);
            }
            return;
        }
        if (tick - s.typedAt > lastLineTicks) {
            destroy(s, true);
        }
    }

    /** One click on: finish the typing line, show the next, bring the waiting chips, or fold the last line. */
    private boolean advance(Player player, Session s) {
        if (!s.chips.isEmpty()) {
            return false;
        }
        if (HudCards.dismiss(player) || HudCards.clickUsed(player)) {
            return true; // the card in front goes first (and this click already sent one away)
        }
        if (tick - s.lastAdvance < 4) {
            return true; // the same click arriving twice (entity + swing)
        }
        s.lastAdvance = tick;
        if (s.shown < s.total) {
            s.shown = s.total;
            s.acc = 0;
            s.typedAt = tick;
            renderBubble(s, false);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, SoundCategory.MASTER, 0.16f, 1.75f);
            return true;
        }
        // On the Exile a page stays up longer before a click turns it (Robb 2026-12-11: the talk there was clicked away).
        long hold = de.aetherion.quests.story.StoryFlow.onExile(player)
                ? Math.min(70L, 30L + s.total / 4L)
                : Math.min(34L, minReadTicks + s.total / 5L);
        if (s.paged && s.typedAt >= 0 && tick - s.typedAt < hold) {
            // the page has only just come in: a second click on the heels of the first does not turn it unread
            // (2026-12-01, a tester never saw a teacher's page: "maybe i clicked too fast?")
            return true;
        }
        if (s.pageRest != null) {
            if (HudCards.blocking(player)) {
                return true;
            }
            advances.merge(s.playerId, 1, Integer::sum);
            player.playSound(player.getLocation(), "aetherion:npc.talk.page", SoundCategory.MASTER, 0.22f, 1.35f);
            nextPage(player, s);
            return true;
        }
        if (!s.queue.isEmpty()) {
            if (HudCards.blocking(player)) {
                return true;
            }
            advances.merge(s.playerId, 1, Integer::sum);
            s.acked = true;
            player.playSound(player.getLocation(), "aetherion:npc.talk.page", SoundCategory.MASTER, 0.22f, 1.35f);
            showLine(player, s, s.queue.poll());
            return true;
        }
        if (s.pending != null) {
            runPending(s);
            return true;
        }
        advances.merge(s.playerId, 1, Integer::sum);
        destroy(s, true);
        return true;
    }

    /** Looking at the NPC or its bubble (a cone that widens up close), with no block in between. */
    private boolean lookingAt(Player player, Session s, double coneDegrees) {
        if (s.npcAt == null || s.npcAt.getWorld() == null || !s.npcAt.getWorld().equals(player.getWorld())) {
            return false;
        }
        Location eye = player.getEyeLocation();
        Vector origin = eye.toVector();
        Vector dir = eye.getDirection().normalize();
        Vector feet = s.npcAt.toVector();
        Vector[] spots = {
                feet.clone().add(new Vector(0, 0.9, 0)),
                feet.clone().add(new Vector(0, 1.6, 0)),
                bubblePos(s, s.npcAt).toVector().add(new Vector(0, s.field != null ? s.field.centerY() : 0.3, 0))
        };
        double best = Double.MAX_VALUE;
        double bestDist = 0;
        for (Vector spot : spots) {
            Vector to = spot.clone().subtract(origin);
            double dist = to.length();
            if (dist < 0.2 || dist > maxDistance + 1.5) {
                continue;
            }
            double angle = Math.toDegrees(dir.angle(to));
            double allowed = Math.max(coneDegrees, Math.toDegrees(Math.atan(0.55 / dist)));
            if (angle <= allowed && angle < best) {
                best = angle;
                bestDist = dist;
            }
        }
        if (best == Double.MAX_VALUE) {
            return false;
        }
        RayTraceResult wall = player.getWorld().rayTraceBlocks(eye, dir, Math.max(0.5, bestDist - 0.3),
                FluidCollisionMode.NEVER, true);
        return wall == null || wall.getHitBlock() == null;
    }

    /** Paged: a click box over the bubble, so right-clicking the bubble itself goes on too. */
    private void fitBubbleHit(Player player, Session s) {
        if (s.npcAt == null || !s.chips.isEmpty()) {
            return;
        }
        if (s.field == null) {
            return;
        }
        float w = (float) Math.max(0.6, Math.min(2.6, s.field.width()));
        float h = (float) Math.max(0.3, s.field.height());
        Location at = hitPos(s);
        if (s.bubbleHit == null || !s.bubbleHit.isValid()) {
            s.bubbleHit = spawn(at, Interaction.class, it -> {
                it.setInteractionWidth(w);
                it.setInteractionHeight(h);
                it.setResponsive(false);
            });
            if (s.bubbleHit != null) {
                player.showEntity(plugin, s.bubbleHit);
            }
        } else {
            s.bubbleHit.setInteractionWidth(w);
            s.bubbleHit.setInteractionHeight(h);
            teleportSmooth(s.bubbleHit, at);
        }
    }

    /** The click box stands on the field's bottom edge. */
    private Location hitPos(Session s) {
        return bubblePos(s, s.npcAt).add(0, TalkField.bottom(), 0);
    }

    /* =====================================================================
     * Paged talk: the chat log and its book
     * ===================================================================== */

    /** One grey chat line for a finished conversation: hover = all of it, click = the recent ones in a book. */
    private void logConversation(Session s) {
        Player player = Bukkit.getPlayer(s.playerId);
        if (player == null || !player.isOnline() || (s.transcript.isEmpty() && s.queue.isEmpty())) {
            return;
        }
        List<LogLine> lines = new ArrayList<>(s.transcript);
        int heard = lines.size();
        for (String waiting : s.queue) {
            lines.add(new LogLine(false, waiting));
        }
        int said = 0;
        for (LogLine line : lines) {
            if (!line.you()) {
                said++;
            }
        }
        int unheard = lines.size() - heard;
        String name = TalkText.strip(s.npcName == null ? s.npcId : s.npcName);
        ArrayDeque<TalkLog> history = logs.computeIfAbsent(s.playerId, k -> new ArrayDeque<>());
        history.addLast(new TalkLog(name, s.accent, System.currentTimeMillis(), List.copyOf(lines), heard));
        while (history.size() > 12) {
            history.removeFirst();
        }
        if (!chatLog || (said < logMinLines && unheard == 0)) {
            // the talk is kept for /aetalk log; no row in the chat
            return;
        }
        String tail = unheard > 0
                ? ui(player, "log_more", " had more to say · {0} unread").replace("{0}", String.valueOf(unheard))
                : ui(player, "log_lines", " · {0} lines").replace("{0}", String.valueOf(said));
        Component row = Component.text("  » ", TalkChrome.mix(s.accent, TalkChrome.FAINT, 0.35))
                .append(Component.text(name, TalkChrome.mix(s.accent, TalkChrome.MUTED, 0.3)))
                .append(Component.text(tail, TalkChrome.FAINT))
                .append(Component.text("  " + ui(player, "log_read", "[Read]"), TalkChrome.MUTED))
                .hoverEvent(HoverEvent.showText(transcriptHover(player, name, s.accent, lines, heard)))
                .clickEvent(ClickEvent.runCommand(CMD + " log"));
        player.sendMessage(row);
    }

    private Component transcriptHover(Player player, String name, TextColor accent, List<LogLine> lines, int heard) {
        Component out = Component.text(name, accent, TextDecoration.BOLD);
        String you = ui(player, "you", "You: ");
        for (int i = 0; i < lines.size(); i++) {
            if (i == heard) {
                out = out.append(Component.newline())
                        .append(Component.text(ui(player, "log_unheard", "Not heard yet:"), TalkChrome.FAINT, TextDecoration.ITALIC));
            }
            LogLine line = lines.get(i);
            if (line.you()) {
                String text = TalkText.wrap("§7" + you + TalkText.strip(line.text()), 220);
                out = out.append(Component.newline()).append(Component.text(TalkText.strip(text), TalkChrome.MUTED, TextDecoration.ITALIC));
            } else {
                String text = TalkText.wrap("§f" + line.text(), 220);
                out = out.append(Component.newline()).append(LEGACY.deserialize(text));
            }
        }
        return out.append(Component.newline())
                .append(Component.text(ui(player, "log_click", "Click: your recent conversations"), TalkChrome.FAINT));
    }

    /** The recent conversations, newest first, as a book (opened, never given). */
    private void openLog(Player player) {
        ArrayDeque<TalkLog> history = logs.get(player.getUniqueId());
        if (history == null || history.isEmpty()) {
            ActionBarLane.show(player, Component.text(ui(player, "log_empty", "No conversations yet."), TalkChrome.HINT));
            return;
        }
        TextColor ink = TextColor.color(0x2B2B33);
        TextColor soft = TextColor.color(0x5E6070);
        String you = ui(player, "you", "You: ");
        List<Component> rows = new ArrayList<>();
        List<TalkLog> list = new ArrayList<>(history);
        java.util.Collections.reverse(list);
        long now = System.currentTimeMillis();
        for (TalkLog log : list) {
            TextColor head = TalkChrome.mix(log.accent(), TextColor.color(0x000000), 0.5);
            rows.add(Component.text(log.npcName(), head, TextDecoration.BOLD)
                    .append(Component.text("  " + ago(player, now - log.at()), soft)));
            for (int i = 0; i < log.lines().size(); i++) {
                LogLine line = log.lines().get(i);
                boolean unheard = i >= log.heard();
                String plain = line.you() ? you + TalkText.strip(line.text()) : TalkText.strip(line.text());
                for (String part : TalkText.wrap(plain, 108).split("\n")) {
                    rows.add(Component.text(part, line.you() || unheard ? soft : ink)
                            .decoration(TextDecoration.ITALIC, line.you()));
                }
            }
            rows.add(Component.text(" "));
        }
        List<Component> pages = new ArrayList<>();
        Component page = Component.empty();
        int used = 0;
        for (Component row : rows) {
            if (used >= 13) {
                pages.add(page);
                page = Component.empty();
                used = 0;
                if (pages.size() >= 50) {
                    break;
                }
            }
            page = used == 0 ? row : page.append(Component.newline()).append(row);
            used++;
        }
        if (used > 0 && pages.size() < 50) {
            pages.add(page);
        }
        player.openBook(Book.book(Component.text(ui(player, "log_title", "Conversations")), Component.text("Aetherion"), pages));
    }

    private static String ago(Player player, long ms) {
        long min = ms / 60_000L;
        if (min < 1) {
            return ui(player, "log_now", "just now");
        }
        if (min < 60) {
            return ui(player, "log_minutes", "{0} min ago").replace("{0}", String.valueOf(min));
        }
        return ui(player, "log_hours", "{0} h ago").replace("{0}", String.valueOf(min / 60));
    }

    /** Put every piece of the conversation where it belongs for the current NPC spot / facing. */
    private void layout(Session s) {
        if (s.npcAt == null) {
            return;
        }
        if (s.field != null) {
            s.field.teleport(bubblePos(s, s.npcAt));
        }
        if (s.bubbleHit != null) {
            teleportSmooth(s.bubbleHit, hitPos(s));
        }
        for (ChipView chip : s.chips) {
            Location home = chipHome(s, s.npcAt, chip.index);
            if (chip.panel != null) {
                chip.panel.teleport(home);
            }
            List<Location> spots = hitSpots(s, home);
            for (int i = 0; i < chip.hitboxes.size() && i < spots.size(); i++) {
                teleportSmooth(chip.hitboxes.get(i), spots.get(i));
            }
        }
        if (s.card != null && s.card.valid()) {
            s.card.teleport(cardHome(s, s.npcAt));
        }
    }

    private void updateHover(Player player, Session s) {
        int best = aimedChip(player, s);
        if (best >= 0 && best != s.hover) {
            s.hoverByScroll = false;
            setHover(player, s, best);
        } else if (best < 0 && s.hover >= 0 && !s.hoverByScroll) {
            // Looked away: no silent "armed" reply waiting for a stray click.
            int old = s.hover;
            s.hover = -1;
            ChipView chip = s.chips.get(old);
            chip.armed = false;
            focusChip(player, s, chip, false);
        }
    }

    /**
     * The reply under the crosshair. Replies face the camera, so the eye's ray meets each one's plane square on, and
     * where it meets it (in the panel's own axes) is simply where the eye sits beside the panel's anchor. That is the
     * drawn box itself, not a hitbox around it; the rows of a column touch, so there is no dead band between two
     * replies. Exact in first person (in third person the camera is not where the eye is). -1 = none.
     */
    private int aimedChip(Player player, Session s) {
        Location eye = player.getEyeLocation();
        Vector d = eye.getDirection();
        Vector right = d.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1.0E-6) {
            return -1;
        }
        right.normalize();
        Vector up = right.clone().crossProduct(d).normalize();
        double halfGap = Math.max(0.0, TalkChrome.CHIP_STEP - RoundPanel.heightOf(1, TalkChrome.CHIP_SCALE)) / 2.0 + 0.002;
        Vector at = eye.toVector();
        int best = -1;
        double bestT = Double.MAX_VALUE;
        for (int i = 0; i < s.chips.size(); i++) {
            ChipView chip = s.chips.get(i);
            Location anchor = chip.panel == null ? null : chip.panel.location();
            if (anchor == null || anchor.getWorld() != eye.getWorld()) {
                continue;
            }
            Vector rel = at.clone().subtract(anchor.toVector());
            double t = -rel.dot(d);
            if (t < 0.3 || t > maxDistance + 4.0) {
                continue;
            }
            double u = rel.dot(right);
            double v = rel.dot(up);
            double[] box = chip.panel.rect();
            if (u >= box[0] - AIM_SLACK && u <= box[2] + AIM_SLACK
                    && v >= box[1] - halfGap && v <= box[3] + halfGap && t < bestT) {
                bestT = t;
                best = i;
            }
        }
        return best;
    }

    /**
     * What a click picks, worked out when the click comes (not from the last hover tick): the reply under the
     * crosshair; else the reply whose click box was hit ({@code boxIndex}, -1 = none); else the one picked by
     * scrolling.
     */
    private int clickTarget(Player player, Session s, int boxIndex) {
        int aimed = aimedChip(player, s);
        if (aimed >= 0) {
            return aimed;
        }
        if (boxIndex >= 0) {
            return boxIndex;
        }
        return s.hoverByScroll ? s.hover : -1;
    }

    private void setHover(Player player, Session s, int index) {
        int old = s.hover;
        s.hover = index;
        for (int i = 0; i < s.chips.size(); i++) {
            ChipView chip = s.chips.get(i);
            boolean on = i == index;
            if (!on) {
                chip.armed = false;
            }
            if (i == index || i == old) {
                focusChip(player, s, chip, on);
            }
        }
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_BUTTON_CLICK_ON, SoundCategory.MASTER, 0.22f, 1.9f);
    }

    private void pick(Player player, Session s, int index) {
        if (index < 0 || index >= s.chips.size()) {
            return;
        }
        if (tick - s.lastPick < 6) {
            return;
        }
        s.lastPick = tick;
        ChipView chip = s.chips.get(index);
        if (chip.choice.confirm() && !chip.armed) {
            chip.armed = true;
            if (s.hover != index) {
                setHover(player, s, index);
            } else {
                focusChip(player, s, chip, true);
            }
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.MASTER, 0.5f, 0.9f);
            return;
        }
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, SoundCategory.MASTER, 0.35f, 1.25f);
        if (chip.choice.echo() != null) {
            if (s.paged) {
                s.transcript.add(new LogLine(true, chip.choice.echo()));
            } else {
                s.transcript.add(new LogLine(true, chip.choice.echo()));
            }
        }
        clearChips(s, true);
        collapseCard(s);
        s.questOffer = false;
        s.onTimeout = null;
        s.lastLineAt = tick;
        s.typedAt = tick;
        // They answered, so they've read it: the reaction doesn't sit out the read gap.
        de.aetherion.quests.dialog.DialogPace.release(player);
        s.acked = true;
        Runnable action = chip.choice.action();
        if (action != null) {
            try {
                action.run();
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Talk reply failed: " + ex.getMessage());
            }
        }
        // A line that came in while the replies were up is next.
        if (s.paged && sessions.get(s.playerId) == s && s.chips.isEmpty() && s.acked && !s.queue.isEmpty()) {
            showLine(player, s, s.queue.poll());
        }
    }

    /* =====================================================================
     * Input
     * ===================================================================== */

    private Session sessionFor(Player player) {
        return player == null ? null : sessions.get(player.getUniqueId());
    }

    private int chipIndexOf(Session s, Entity entity) {
        if (s == null || entity == null) {
            return -1;
        }
        for (int i = 0; i < s.chips.size(); i++) {
            for (Interaction hit : s.chips.get(i).hitboxes) {
                if (hit.getUniqueId().equals(entity.getUniqueId())) {
                    return i;
                }
            }
        }
        return -1;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChipRightClick(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Interaction)) {
            return;
        }
        Session s = sessionFor(event.getPlayer());
        if (isBubbleHit(s, event.getRightClicked())) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND && !(event instanceof PlayerInteractAtEntityEvent)) {
                advance(event.getPlayer(), s);
            }
            return;
        }
        int index = chipIndexOf(s, event.getRightClicked());
        if (index < 0) {
            if (event.getRightClicked().getScoreboardTags().contains(TAG)) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND && !(event instanceof PlayerInteractAtEntityEvent)) {
            pick(event.getPlayer(), s, clickTarget(event.getPlayer(), s, index));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChipRightClickAt(PlayerInteractAtEntityEvent event) {
        if (!(event.getRightClicked() instanceof Interaction)) {
            return;
        }
        Session s = sessionFor(event.getPlayer());
        if (isBubbleHit(s, event.getRightClicked())) {
            event.setCancelled(true);
            return;
        }
        int index = chipIndexOf(s, event.getRightClicked());
        if (index >= 0 || event.getRightClicked().getScoreboardTags().contains(TAG)) {
            event.setCancelled(true);
        }
        if (index >= 0 && event.getHand() == EquipmentSlot.HAND) {
            pick(event.getPlayer(), s, clickTarget(event.getPlayer(), s, index));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChipLeftClick(PrePlayerAttackEntityEvent event) {
        Session s = sessionFor(event.getPlayer());
        if (isBubbleHit(s, event.getAttacked())) {
            event.setCancelled(true);
            if (!HudCards.clickUsed(event.getPlayer())) {
                advance(event.getPlayer(), s);
            }
            return;
        }
        int index = chipIndexOf(s, event.getAttacked());
        if (index >= 0 || event.getAttacked().getScoreboardTags().contains(TAG)) {
            event.setCancelled(true);
        }
        if (index >= 0) {
            pick(event.getPlayer(), s, clickTarget(event.getPlayer(), s, index));
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        Session s = sessionFor(event.getPlayer());
        if (s == null) {
            return;
        }
        if (!s.chips.isEmpty()) {
            int target = clickTarget(event.getPlayer(), s, -1);
            if (target >= 0) {
                pick(event.getPlayer(), s, target);
            }
            return;
        }
        // Paged: a left-click while looking at the one who talks goes on.
        if (s.paged && !HudCards.clickUsed(event.getPlayer()) && lookingAt(event.getPlayer(), s, 18.0)) {
            advance(event.getPlayer(), s);
        }
    }

    private static boolean isBubbleHit(Session s, Entity entity) {
        return s != null && s.bubbleHit != null && entity != null
                && s.bubbleHit.getUniqueId().equals(entity.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Session s = sessionFor(event.getPlayer());
        if (s == null) {
            return;
        }
        if (!s.chips.isEmpty()) {
            int target = clickTarget(event.getPlayer(), s, -1);
            if (target >= 0) {
                event.setCancelled(true);
                pick(event.getPlayer(), s, target);
            }
            return;
        }
        // Paged: right-click into the air at them (an item in hand) goes on as well.
        if (s.paged && event.getAction() == Action.RIGHT_CLICK_AIR && lookingAt(event.getPlayer(), s, 12.0)
                && advance(event.getPlayer(), s)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onScroll(PlayerItemHeldEvent event) {
        Session s = sessionFor(event.getPlayer());
        if (s == null || s.chips.isEmpty() || !s.questOffer) {
            return;
        }
        event.setCancelled(true);
        int prev = event.getPreviousSlot();
        int next = event.getNewSlot();
        int n = s.chips.size();
        int target;
        if (next == (prev + 1) % 9) {
            target = s.hover < 0 ? 0 : (s.hover + 1) % n;
        } else if (next == (prev + 8) % 9) {
            target = s.hover < 0 ? n - 1 : (s.hover + n - 1) % n;
        } else {
            target = Math.min(next, n - 1);
        }
        s.hoverByScroll = true;
        setHover(event.getPlayer(), s, target);
        ActionBarLane.show(event.getPlayer(), Component.text(ui(event.getPlayer(), "scroll", "Click to pick · scroll to change"), TalkChrome.HINT));
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String msg = event.getMessage();
        if (msg == null || !msg.toLowerCase(Locale.ROOT).startsWith(CMD + " ")) {
            return;
        }
        event.setCancelled(true);
        String[] parts = msg.substring(1).trim().split("\\s+");
        if (parts.length >= 2 && "log".equalsIgnoreCase(parts[1])) {
            openLog(event.getPlayer());
            return;
        }
        if (parts.length < 4 || !"pick".equalsIgnoreCase(parts[1])) {
            return;
        }
        Player player = event.getPlayer();
        Session s = sessionFor(player);
        int token;
        int index;
        try {
            token = Integer.parseInt(parts[2]);
            index = Integer.parseInt(parts[3]);
        } catch (NumberFormatException ex) {
            return;
        }
        if (s == null || s.token != token || s.chips.isEmpty()) {
            ActionBarLane.show(player, Component.text(ui(player, "moved_on", "That conversation moved on. Right-click them again."), NamedTextColor.GRAY));
            return;
        }
        pick(player, s, index);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Session s = sessions.get(id);
        if (s != null) {
            destroy(s, false);
        }
        logs.remove(id);
        advances.remove(id);
        clickTargets.remove(id);
        recentNpc.remove(id);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        end(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null || event.getFrom().getWorld() != event.getTo().getWorld()
                || event.getFrom().distanceSquared(event.getTo()) > 64.0) {
            Session s = sessions.get(event.getPlayer().getUniqueId());
            if (s != null) {
                destroy(s, false);
            }
        }
    }

    /* =====================================================================
     * Layout (see TalkChrome for the rhythm)
     * ===================================================================== */

    /** The talk field's anchor: the badge's origin, so the field grows right out of the badge. */
    private Location bubblePos(Session s, Location npcFeet) {
        return anchor(s.plate, staged(s, npcFeet));
    }

    /** The spot the conversation is laid out around: the NPC's feet, pushed toward the listener when hidden. */
    private static Location staged(Session s, Location npcFeet) {
        if (s.push <= 0.0 || s.facing == null) {
            return npcFeet.clone();
        }
        return npcFeet.clone().add(s.facing.clone().multiply(s.push));
    }

    /* ---------------------------------------------------------------------
     * Never hidden (Robb 2026-12-09: "isle veyne is so im haus, das dialog quasi versteckt is ... iwas mit den npc
     * einfallen lassen, das sein dialog nich versteckt is. gibt auch nen paar andere npc's, bei denen das so ist").
     * NPCs that serve through a counter or stand in a low room had their field, replies and card behind the wall or
     * in the ceiling. Before each layout the composition tries the NPC's own spot first and then steps toward the
     * listener until every piece is in open air and in plain sight of the listener's eyes.
     * --------------------------------------------------------------------- */

    private static final double PUSH_STEP = 0.5;
    private static final double PUSH_MAX = 3.0;
    /** The conversation never comes closer to the listener's eyes than this (horizontally). */
    private static final double PUSH_KEEP = 1.3;

    private static double horizontalDistance(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void restage(Player player, Session s, Location npcAt) {
        s.push = player == null || npcAt == null ? 0.0 : clearPush(player, s, npcAt);
    }

    private double clearPush(Player player, Session s, Location npcAt) {
        World world = npcAt.getWorld();
        if (world == null || !world.equals(player.getWorld()) || s.facing == null) {
            return 0.0;
        }
        Location eye = player.getEyeLocation();
        double dx = eye.getX() - npcAt.getX();
        double dz = eye.getZ() - npcAt.getZ();
        double room = Math.min(PUSH_MAX, Math.sqrt(dx * dx + dz * dz) - PUSH_KEEP);
        double best = 0.0;
        int bestScore = Integer.MAX_VALUE;
        for (double d = 0.0; d <= room + 1.0E-6 || d == 0.0; d += PUSH_STEP) {
            int score = hidden(world, eye, s, npcAt.clone().add(s.facing.clone().multiply(d)));
            if (score < bestScore) {
                bestScore = score;
                best = d;
            }
            if (score == 0 || room <= 0.0) {
                break;
            }
        }
        return best;
    }

    /**
     * How badly the composition around {@code base} would be hidden from {@code eye}: a point inside a block counts
     * one, a point behind a block (seen from the eye) two. Points: the field's bottom, middle and top, its two
     * sides, and the middles of the reply column and the quest card.
     */
    private static int hidden(World world, Location eye, Session s, Location base) {
        double y0 = s.plate ? TalkChrome.BADGE_Y : TalkChrome.BADGE_Y_FREE;
        double side = TalkChrome.SIDE_TOP - 0.35;
        Vector right = right(s.facing);
        double[][] spots = {
                {0.0, y0 + 0.15}, {0.0, y0 + 0.4}, {0.0, y0 + 0.7}, {-0.7, y0 + 0.4}, {0.7, y0 + 0.4},
                {1.0, side}, {-1.0, side}
        };
        int score = 0;
        Vector from = eye.toVector();
        for (double[] p : spots) {
            Location at = base.clone().add(right.clone().multiply(p[0])).add(0, p[1], 0);
            if (!at.getBlock().isPassable()) {
                score += 1;
            }
            Vector to = at.toVector().subtract(from);
            double len = to.length();
            if (len > 0.3) {
                RayTraceResult wall = world.rayTraceBlocks(eye, to.normalize(), len - 0.1, FluidCollisionMode.NEVER, true);
                if (wall != null && wall.getHitBlock() != null) {
                    score += 2;
                }
            }
        }
        return score;
    }

    /** Our badge's origin over the feet; a guest with its own nametag gets its badge (in the field) above that. */
    private static Location anchor(boolean plate, Location npcFeet) {
        return npcFeet.clone().add(0, plate ? TalkChrome.BADGE_Y : TalkChrome.BADGE_Y_FREE, 0);
    }

    /** A reply's anchor (its text box's bottom centre): the column hangs from SIDE_TOP, right of the NPC. */
    private static Location chipHome(Session s, Location npcAt, int index) {
        double half = RoundPanel.widthOf(s.chipWidthPx, TalkChrome.CHIP_SCALE) / 2.0;
        double y = TalkChrome.SIDE_TOP - RoundPanel.topOver(1, TalkChrome.CHIP_SCALE) - index * TalkChrome.CHIP_STEP;
        return staged(s, npcAt)
                .add(s.facing.clone().multiply(TalkChrome.SIDE_FORWARD))
                .add(right(s.facing).multiply(TalkChrome.SIDE_GAP + half))
                .add(0, y, 0);
    }

    /** The quest card's anchor: left of the NPC, its top level with the replies' top. */
    private static Location cardHome(Session s, Location npcAt) {
        double half = RoundPanel.widthOf(s.cardWidthPx, TalkChrome.CARD_SCALE) / 2.0;
        return staged(s, npcAt)
                .add(s.facing.clone().multiply(TalkChrome.SIDE_FORWARD))
                .add(right(s.facing).multiply(-(TalkChrome.SIDE_GAP + half)))
                .add(0, TalkChrome.SIDE_TOP - RoundPanel.topOver(s.cardLines, TalkChrome.CARD_SCALE), 0);
    }

    /** The listener's right-hand side, seen while facing the NPC. */
    private static Vector right(Vector toward) {
        return new Vector(toward.getZ(), 0, -toward.getX());
    }

    private static Vector horizontal(Vector v) {
        Vector h = new Vector(v.getX(), 0, v.getZ());
        if (h.lengthSquared() < 1.0E-4) {
            return new Vector(0, 0, 1);
        }
        return h.normalize();
    }

    private static boolean near(Player player, Location at, double max) {
        return player != null && at != null && at.getWorld() != null
                && at.getWorld().equals(player.getWorld())
                && at.distanceSquared(player.getLocation()) <= max * max;
    }

    /* =====================================================================
     * Entity helpers
     * ===================================================================== */

    private TextDisplay spawnText(Location at, java.util.function.Consumer<TextDisplay> setup) {
        return spawn(at, TextDisplay.class, setup);
    }

    private <T extends Entity> T spawn(Location at, Class<T> type, java.util.function.Consumer<T> setup) {
        World world = at.getWorld();
        if (world == null) {
            return null;
        }
        try {
            return world.spawn(at, type, e -> {
                e.setPersistent(false);
                e.setVisibleByDefault(false);
                e.addScoreboardTag(TAG);
                e.setSilent(true);
                if (e instanceof Display display) {
                    display.setTeleportDuration(3);
                }
                setup.accept(e);
            });
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Talk UI spawn failed: " + ex.getMessage());
            return null;
        }
    }

    private static void teleportSmooth(Entity entity, Location to) {
        if (entity != null && entity.isValid() && to != null && to.getWorld() == entity.getWorld()) {
            entity.teleport(to);
        }
    }

    private static void kill(Entity entity) {
        if (entity != null && entity.isValid()) {
            entity.remove();
        }
    }

    /** Remove UI entities left in loaded chunks by a crash / hot reload. */
    private void purgeLeftovers() {
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Entity e : world.getEntitiesByClasses(TextDisplay.class, Interaction.class, ItemDisplay.class)) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                    removed++;
                }
            }
        }
        if (removed > 0) {
            plugin.getLogger().info("Talk UI: removed " + removed + " leftover display(s).");
        }
    }
}
