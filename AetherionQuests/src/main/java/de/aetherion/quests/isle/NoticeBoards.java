package de.aetherion.quests.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.talk.GuestSpeakers;
import de.aetherion.quests.talk.TalkChrome;
import de.aetherion.quests.talk.TalkUx;
import de.aetherion.quests.ui.QuestNote;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The notice boards in the world (round islewalk; Robb, 2026-12-18: "ein kleines quest menü, ähnlich wie bei dialogen,
 * kurze info das man auswählen kann"). Each board of the world's {@code island.json} gets a click box over its face
 * and stands in the talk as a guest speaker without a body; a click opens its menu beside it, in the quest card's
 * look ({@link TalkUx#menu}): the board's name, today's three jobs (title, one-line hook, what it asks and pays, taken
 * or done), a reply chip for each. A pick shows the slip (the job's info, where, what it pays, where it ends) with
 * Take / Back, or Hand in / Drop for the job held. The jobs themselves, the day and the pay are {@link BoardJobs}'.
 *
 * <p>The boxes are not saved with the world and are swept (by their tag) before one is put up, so a crash or a reload
 * never leaves two. A board is put up once its chunk is loaded and taken down with its world's island.json entry.
 */
public final class NoticeBoards implements Listener {

    /** Tag of every board click box. */
    static final String TAG = "aeq_notice_board";
    /** Guest speaker ids of the boards: {@code board_<id>}. */
    static final String SPEAKER_PREFIX = "board_";
    private static final long CLICK_GAP_MS = 350L;
    private static final int SLIP_PX = 180;

    /** A board as it stands: where its face is, its click box. */
    private static final class Up {
        final IslandFile.Board board;
        final String speaker;
        final String world;
        Interaction box;

        Up(IslandFile.Board board, String world) {
            this.board = board;
            this.speaker = SPEAKER_PREFIX + board.id();
            this.world = world;
        }

        Location face(World w) {
            return new Location(w, board.x(), board.y(), board.z());
        }

        /** Where the talk stands the board's "feet": a step in front, so the bubble clears the top of the board. */
        Location feet(World w) {
            double r = Math.toRadians(board.yaw());
            double fx = -Math.sin(r);
            double fz = Math.cos(r);
            Location at = new Location(w, board.x() + fx * 0.35, board.y() + board.h() / 2.0 - 1.5,
                    board.z() + fz * 0.35);
            at.setYaw(board.yaw());
            return at;
        }
    }

    private static NoticeBoards instance;

    private final AetherionQuests plugin;
    private final Map<String, Up> boards = new LinkedHashMap<>();
    private final Map<UUID, String> boxes = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private BukkitTask task;

    private NoticeBoards(AetherionQuests plugin) {
        this.plugin = plugin;
    }

    public static NoticeBoards start(AetherionQuests plugin) {
        if (instance != null) {
            instance.stop();
        }
        instance = new NoticeBoards(plugin);
        Bukkit.getPluginManager().registerEvents(instance, plugin);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (instance != null) {
                for (World world : Bukkit.getWorlds()) {
                    instance.sync(world);
                }
            }
        }, 80L);
        instance.task = Bukkit.getScheduler().runTaskTimer(plugin, instance::keepBoxes, 120L, 100L);
        return instance;
    }

    public static NoticeBoards get() {
        return instance;
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Up up : List.copyOf(boards.values())) {
            takeDown(up);
        }
        boards.clear();
        boxes.clear();
        if (instance == this) {
            instance = null;
        }
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("notice-board.enabled", true);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        World world = event.getWorld();
        Bukkit.getScheduler().runTaskLater(plugin, () -> sync(world), 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClick.remove(event.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ putting them up

    /** This world's boards as its island.json lists them (none: nothing to do). */
    void sync(World world) {
        if (world == null) {
            return;
        }
        for (Up up : List.copyOf(boards.values())) {
            if (up.world.equals(world.getName())) {
                takeDown(up);
                boards.remove(up.speaker);
            }
        }
        BoardJobs jobs = BoardJobs.get();
        if (jobs != null) {
            jobs.clearDesks(world.getName());
        }
        if (!enabled()) {
            return;
        }
        IslandFile island = IslandFile.read(world.getWorldFolder());
        for (IslandFile.Board board : island.boards()) {
            Up up = new Up(board, world.getName());
            boards.put(up.speaker, up);
            Location feet = up.feet(world);
            GuestSpeakers.register(new TalkAccess.Speaker(up.speaker, board.name(), "§6", null, feet::clone));
            if (jobs != null) {
                jobs.desk(new BoardJobs.Desk(board.id(), board.name(), board.pool(), world.getName(), board.x(),
                        board.y(), board.z()));
            }
            putBox(up, world);
        }
        if (!island.boards().isEmpty()) {
            plugin.getLogger().info("Notice boards in " + world.getName() + ": " + island.boards().size());
        }
    }

    /** Puts the box back where it went missing (its chunk unloaded, a kill command). */
    private void keepBoxes() {
        for (Up up : boards.values()) {
            if (up.box == null || !up.box.isValid()) {
                World world = Bukkit.getWorld(up.world);
                if (world != null) {
                    putBox(up, world);
                }
            }
        }
    }

    private void putBox(Up up, World world) {
        IslandFile.Board b = up.board;
        if (!world.isChunkLoaded((int) Math.floor(b.x()) >> 4, (int) Math.floor(b.z()) >> 4)) {
            return;
        }
        if (up.box != null) {
            boxes.remove(up.box.getUniqueId());
            if (up.box.isValid()) {
                up.box.remove();
            }
            up.box = null;
        }
        Location face = up.face(world);
        for (Entity old : world.getNearbyEntities(face, 3.0, 3.0, 3.0,
                e -> e instanceof Interaction && e.getScoreboardTags().contains(TAG))) {
            old.remove();
        }
        // An Interaction is square: as wide as the face, as deep; it stands on its lower edge.
        Location at = face.clone().subtract(0.0, b.h() / 2.0 + 0.05, 0.0);
        up.box = world.spawn(at, Interaction.class, e -> {
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.setInteractionWidth((float) b.w() + 0.1f);
            e.setInteractionHeight((float) b.h() + 0.1f);
            e.setResponsive(true);
        });
        boxes.put(up.box.getUniqueId(), up.speaker);
    }

    private void takeDown(Up up) {
        GuestSpeakers.unregister(up.speaker);
        if (up.box != null) {
            boxes.remove(up.box.getUniqueId());
            if (up.box.isValid()) {
                up.box.remove();
            }
            up.box = null;
        }
    }

    // ------------------------------------------------------------------ the click

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBox(PlayerInteractEntityEvent event) {
        String speaker = boxes.get(event.getRightClicked().getUniqueId());
        if (speaker == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            clicked(event.getPlayer(), speaker);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBoxHit(PrePlayerAttackEntityEvent event) {
        String speaker = boxes.get(event.getAttacked().getUniqueId());
        if (speaker != null) {
            event.setCancelled(true);
            clicked(event.getPlayer(), speaker);
        }
    }

    private void clicked(Player player, String speaker) {
        long now = System.currentTimeMillis();
        Long last = lastClick.put(player.getUniqueId(), now);
        if (last != null && now - last < CLICK_GAP_MS) {
            return;
        }
        Up up = boards.get(speaker);
        if (up != null && enabled()) {
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.8f, 1.0f);
            showBoard(player, up);
        }
    }

    // ------------------------------------------------------------------ the menu

    /** The board: its name, today's jobs, a chip for each (and the hand-in of the held one when it is ready). */
    private void showBoard(Player player, Up up) {
        BoardJobs jobs = BoardJobs.get();
        TalkUx talk = TalkUx.get();
        if (jobs == null) {
            return;
        }
        List<BoardJob> today = jobs.today(up.board.pool());
        BoardLedger ledger = jobs.ledger(player);
        BoardJob held = jobs.held(player);
        List<TalkUx.CardRow> rows = new ArrayList<>();
        List<TalkUx.Choice> choices = new ArrayList<>();
        if (held != null && today.contains(held) && held.endsAtBoard() && jobs.ready(player, held)) {
            choices.add(choice("Hand in: " + held.title(), NamedTextColor.GREEN, () -> handIn(player, up, held)));
        }
        for (BoardJob job : today) {
            BoardMenu.State state = BoardMenu.state(job, ledger);
            if (!rows.isEmpty()) {
                rows.add(TalkUx.CardRow.gap());
            }
            rows.add(new TalkUx.CardRow(BoardMenu.titleRow(job, state), color(state), true));
            rows.add(new TalkUx.CardRow(job.hook(), TalkChrome.MUTED, false));
            rows.add(new TalkUx.CardRow("• " + BoardMenu.askRow(job, state == BoardMenu.State.HELD
                    ? jobs.progress(player, job) : -1), TalkChrome.HINT, false));
            choices.add(choice(job.title(), chipColor(state), () -> showJob(player, up, job, null)));
        }
        if (today.isEmpty()) {
            rows.add(new TalkUx.CardRow("Nothing posted today.", TalkChrome.MUTED, false));
        }
        rows.add(TalkUx.CardRow.gap());
        rows.add(new TalkUx.CardRow(BoardMenu.untilNext(Duration.between(Instant.now(),
                BoardDay.nextTurn(Instant.now()))), TalkChrome.FAINT, false));
        choices.add(choice("Leave", NamedTextColor.GRAY, () -> close(player)));
        if (talk == null || !talk.menu(player, up.speaker, up.board.name(), rows, choices)) {
            fallback(player, up, today, ledger);
        }
    }

    /** One job's slip: its info, where, what it pays and where it ends; Take / Back, or Hand in / Drop / Back. */
    private void showJob(Player player, Up up, BoardJob job, String note) {
        BoardJobs jobs = BoardJobs.get();
        TalkUx talk = TalkUx.get();
        if (jobs == null || talk == null) {
            return;
        }
        BoardLedger ledger = jobs.ledger(player);
        BoardJob held = jobs.held(player);
        BoardMenu.State state = BoardMenu.state(job, ledger);
        List<TalkUx.CardRow> rows = new ArrayList<>();
        rows.add(new TalkUx.CardRow(job.title(), TalkChrome.QUEST, true));
        for (String row : ErrandTrack.rows(job.info(), SLIP_PX, 5, de.aetherion.core.api.TextWidth::legacy)) {
            rows.add(new TalkUx.CardRow(row, TalkChrome.TEXT, false));
        }
        rows.add(TalkUx.CardRow.gap());
        rows.add(new TalkUx.CardRow("• " + BoardMenu.askRow(job, state == BoardMenu.State.HELD
                ? jobs.progress(player, job) : -1), TalkChrome.HINT, false));
        if (!job.where().isEmpty()) {
            rows.add(new TalkUx.CardRow("• Where: " + job.where(), TalkChrome.MUTED, false));
        }
        rows.add(new TalkUx.CardRow("• " + BoardMenu.endsRow(job, BoardJobs.npcName(job.npc())), TalkChrome.MUTED,
                false));
        rows.add(new TalkUx.CardRow("• Pays " + BoardMenu.pays(job), TalkChrome.AMBER, false));
        List<TalkUx.Choice> choices = new ArrayList<>();
        Runnable back = () -> showBoard(player, up);
        switch (state) {
            case DONE -> rows.add(new TalkUx.CardRow("Done today. New jobs at dawn.", TalkChrome.READY, false));
            case HELD -> {
                rows.add(new TalkUx.CardRow("This one is yours.", TalkChrome.QUEST, false));
                if (job.endsAtBoard() && jobs.ready(player, job)) {
                    choices.add(choice("Hand in", NamedTextColor.GREEN, () -> handIn(player, up, job)));
                }
                choices.add(new TalkUx.Choice("Drop the job", NamedTextColor.RED, () -> drop(player, up), true,
                        null));
            }
            case OPEN -> {
                if (held != null) {
                    rows.add(new TalkUx.CardRow("You hold \"" + held.title() + "\". One job at a time.",
                            TalkChrome.WARN, false));
                } else {
                    choices.add(choice("Take the job", NamedTextColor.GREEN, () -> take(player, up, job)));
                }
            }
            default -> {
            }
        }
        if (note != null && !note.isBlank()) {
            rows.add(new TalkUx.CardRow(note, TalkChrome.WARN, false));
        }
        choices.add(choice("Back", NamedTextColor.GRAY, back));
        talk.menu(player, up.speaker, up.board.name(), rows, choices);
    }

    private void take(Player player, Up up, BoardJob job) {
        BoardJobs jobs = BoardJobs.get();
        if (jobs == null) {
            return;
        }
        BoardLedger.Refusal refusal = jobs.take(player, job);
        if (refusal != null) {
            showJob(player, up, job, BoardMenu.refusal(refusal));
            return;
        }
        close(player);
        List<String> rows = new ArrayList<>();
        rows.add("§7" + BoardMenu.askRow(job, -1));
        if (!job.where().isEmpty()) {
            rows.add("§8" + job.where());
        }
        QuestNote.show(player, BarChrome.Icon.QUEST, "Job taken · " + job.title(), NamedTextColor.GOLD, rows,
                QuestNote.ticksFor(110, rows.size()));
    }

    private void handIn(Player player, Up up, BoardJob job) {
        BoardJobs jobs = BoardJobs.get();
        if (jobs == null) {
            return;
        }
        String missing = jobs.handIn(player, job);
        if (missing != null) {
            showJob(player, up, job, missing);
            return;
        }
        close(player);
    }

    private void drop(Player player, Up up) {
        BoardJobs jobs = BoardJobs.get();
        if (jobs == null) {
            return;
        }
        BoardJob was = jobs.drop(player);
        if (was != null) {
            QuestNote.show(player, BarChrome.Icon.QUEST, "Job dropped · " + was.title(), NamedTextColor.GRAY,
                    List.of("§7It stays on the board for today."), 90);
        }
        showBoard(player, up);
    }

    private static void close(Player player) {
        TalkUx talk = TalkUx.get();
        if (talk != null) {
            talk.end(player);
        }
    }

    /** No in-world talk for this player (classic talk, talk off): today's jobs in a note, read only. */
    private void fallback(Player player, Up up, List<BoardJob> today, BoardLedger ledger) {
        List<String> rows = new ArrayList<>();
        for (BoardJob job : today) {
            BoardMenu.State state = BoardMenu.state(job, ledger);
            rows.add((state == BoardMenu.State.DONE ? "§8" : state == BoardMenu.State.HELD ? "§6" : "§f")
                    + BoardMenu.titleRow(job, state) + " §8· §7" + BoardMenu.askRow(job, -1));
        }
        if (rows.isEmpty()) {
            rows.add("§7Nothing posted today.");
        }
        QuestNote.show(player, BarChrome.Icon.QUEST, up.board.name(), NamedTextColor.GOLD, rows,
                QuestNote.ticksFor(140, rows.size()));
    }

    private static TalkUx.Choice choice(String label, NamedTextColor color, Runnable action) {
        return new TalkUx.Choice(label, color, action, false, null);
    }

    private static TextColor color(BoardMenu.State state) {
        return switch (state) {
            case DONE -> TalkChrome.PENDING;
            case HELD -> TalkChrome.QUEST;
            default -> TalkChrome.TEXT;
        };
    }

    private static NamedTextColor chipColor(BoardMenu.State state) {
        return switch (state) {
            case DONE -> NamedTextColor.DARK_GRAY;
            case HELD -> NamedTextColor.GOLD;
            default -> NamedTextColor.YELLOW;
        };
    }

    /** "3 boards" for staff tools. */
    public int count() {
        return boards.size();
    }
}
