package de.aetherion.quests.isle;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.core.api.HudTop;
import de.aetherion.items.AetherionItems;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.dialog.DialogPace;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.NpcPresence;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.talk.TalkText;
import de.aetherion.quests.talk.TalkUx;
import de.aetherion.quests.ui.QuestNote;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * The notice board's jobs at work (round islewalk; Robb, 2026-12-18: "jeder, der sich denkt 'als ob ich hier quests
 * habe' und es dann klickt, und wirklich nen kleines quest menü sieht ... wird sicher pleasantly surprised sein").
 * A small extension of the island errands, not a new system: a held job is tracked like an errand (its card top
 * right, the ground arrows, the compass and the radar through {@link IsleErrands#leadTarget}, whichever was taken up
 * last leads), it pays coins and EXP like a quest (no chat line: the pay is said in a note under the compass), and
 * its delivery is one more reply in the NPC's small talk, beside the errand's.
 *
 * <p>Three of a board's pool are up each day ({@link BoardDay}), the same for everyone; each can be done once a day,
 * one at a time ({@link BoardLedger}). The menu itself is {@link NoticeBoards}'. Everything here lives on the server
 * whose world has the board (mmo-r): elsewhere a held job has no card, as round questplaces hides a quest of another
 * place.
 */
public final class BoardJobs implements Listener {

    /** A board as the jobs see it ({@link NoticeBoards} names them from island.json). */
    record Desk(String id, String name, String pool, String world, double x, double y, double z) {
    }

    /** The held job's id in the lead ({@link ErrandTrack.Open}): never an errand's. */
    static final String LEAD_PREFIX = "board:";
    /** Within the PROGRESS tier, as an errand's card (IsleErrands.LEAD_WEIGHT). */
    private static final int LEAD_WEIGHT = 5;
    private static final int CARD_ROW_PX = 128;
    private static final double ARRIVED = 6.0d;
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private static BoardJobs instance;

    private final AetherionQuests plugin;
    private final File file;
    /** Every job that passed its checks, by id (ids are unique over all pools). */
    private final Map<String, BoardJob> jobs = new LinkedHashMap<>();
    private final Map<String, Desk> desks = new LinkedHashMap<>();
    private final Map<UUID, BoardLedger> ledgers = new HashMap<>();
    private final Map<UUID, BossBar> cards = new HashMap<>();
    /** Where the held job sends each player now (for the lead), and where it leads when it leads. */
    private final Map<UUID, Location> goals = new HashMap<>();
    private final Map<UUID, Location> leads = new HashMap<>();
    private final Map<String, List<String>> today = new HashMap<>();
    private LocalDate day;
    private BukkitTask task;
    private long clock;
    private boolean dirty;

    private BoardJobs(AetherionQuests plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "board-jobs.yml");
        this.day = BoardDay.dayOf(Instant.now());
        load();
    }

    public static BoardJobs start(AetherionQuests plugin) {
        if (instance != null) {
            instance.stop();
        }
        instance = new BoardJobs(plugin);
        Bukkit.getPluginManager().registerEvents(instance, plugin);
        // the jobs are checked once every plugin is up (the catch spheres' recipe comes with AetherMobs)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (instance != null) {
                instance.loadJobs();
            }
        }, 100L);
        instance.task = Bukkit.getScheduler().runTaskTimer(plugin, instance::tick, 60L, 10L);
        return instance;
    }

    public static BoardJobs get() {
        return instance;
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (UUID id : List.copyOf(cards.keySet())) {
            hideCard(id);
        }
        leads.clear();
        goals.clear();
        save();
        if (instance == this) {
            instance = null;
        }
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("notice-board.enabled", true);
    }

    /** A player wipe: their day at the board is forgotten. */
    public void forget(UUID id) {
        if (id == null) {
            return;
        }
        hideCard(id);
        leads.remove(id);
        goals.remove(id);
        if (ledgers.remove(id) != null) {
            dirty = true;
            save();
        }
    }

    // ------------------------------------------------------------------ the jobs and the day

    /** Reads board/jobs.yml (a copy in the data folder wins over the jar's) and keeps the jobs that pass. */
    void loadJobs() {
        String text = null;
        File own = new File(plugin.getDataFolder(), "board/jobs.yml");
        try {
            if (own.isFile()) {
                text = Files.readString(own.toPath(), StandardCharsets.UTF_8);
            } else {
                try (InputStream in = plugin.getResource("board/jobs.yml")) {
                    text = in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("Notice board: cannot read jobs.yml: " + ex.getMessage());
        }
        jobs.clear();
        today.clear();
        if (text == null) {
            return;
        }
        BoardJob.Registry live = new LiveRegistry();
        int bad = 0;
        for (BoardJob job : BoardJob.parse(text)) {
            List<String> problems = job.problems(live);
            if (!problems.isEmpty() || jobs.containsKey(job.id())) {
                bad++;
                for (String problem : problems) {
                    plugin.getLogger().warning("Notice board job left out: " + problem);
                }
                continue;
            }
            jobs.put(job.id(), job);
        }
        plugin.getLogger().info("Notice board: " + jobs.size() + " jobs" + (bad > 0 ? " (" + bad + " left out)" : "")
                + "; today (" + day + "): " + todaysIds("lullvane"));
    }

    /** Names a board (from {@link NoticeBoards}): its pool's jobs go up there. */
    void desk(Desk desk) {
        desks.put(desk.id(), desk);
    }

    /** Forgets the boards of a world before its island.json is read again. */
    void clearDesks(String world) {
        desks.values().removeIf(d -> d.world().equals(world));
    }

    public LocalDate day() {
        return day;
    }

    /** Today's jobs of a pool, in the draw's order. */
    public List<BoardJob> today(String pool) {
        List<BoardJob> out = new ArrayList<>();
        for (String id : todaysIds(pool)) {
            BoardJob job = jobs.get(id);
            if (job != null) {
                out.add(job);
            }
        }
        return out;
    }

    private List<String> todaysIds(String pool) {
        String key = pool == null ? "" : pool.toLowerCase(Locale.ROOT);
        return today.computeIfAbsent(key, k -> BoardDay.draw(BoardJob.pool(List.copyOf(jobs.values()), k).values(),
                day, k));
    }

    public BoardJob job(String id) {
        return id == null ? null : jobs.get(id);
    }

    /** This player's day at the board (a ledger of an older day starts over). */
    public BoardLedger ledger(Player player) {
        BoardLedger ledger = ledgers.computeIfAbsent(player.getUniqueId(), k -> new BoardLedger(day));
        if (ledger.rollTo(day)) {
            dirty = true;
        }
        return ledger;
    }

    /** The job this player holds, or null. */
    public BoardJob held(Player player) {
        BoardLedger ledger = ledgers.get(player.getUniqueId());
        return ledger == null || !day.equals(ledger.day()) ? null : jobs.get(ledger.held());
    }

    private void rollover() {
        LocalDate now = BoardDay.dayOf(Instant.now());
        if (now.equals(day)) {
            return;
        }
        day = now;
        today.clear();
        for (Map.Entry<UUID, BoardLedger> entry : ledgers.entrySet()) {
            String was = entry.getValue().held();
            if (!entry.getValue().rollTo(now)) {
                continue;
            }
            Player player = Bukkit.getPlayer(entry.getKey());
            BoardJob job = was == null ? null : jobs.get(was);
            if (player != null && job != null) {
                hideCard(player.getUniqueId());
                QuestNote.show(player, BarChrome.Icon.QUEST, "New jobs on the Notice Board", NamedTextColor.GOLD,
                        List.of("§7The day turned at dawn.", "§7\"" + job.title() + "\" came down with yesterday's."),
                        160);
            }
        }
        ledgers.values().removeIf(BoardLedger::blank);
        dirty = true;
        save();
        plugin.getLogger().info("Notice board: a new day (" + day + "): " + todaysIds("lullvane"));
    }

    // ------------------------------------------------------------------ taking, dropping, handing in

    /** Takes {@code job} for this player: null when taken, else why not. */
    public BoardLedger.Refusal take(Player player, BoardJob job) {
        BoardLedger ledger = ledger(player);
        BoardLedger.Refusal refusal = ledger.take(job.id(), todaysIds(job.pool()), System.currentTimeMillis(),
                questNow(player));
        if (refusal == null) {
            dirty = true;
            refresh(player);
            player.playSound(player.getLocation(), Sound.UI_TOAST_IN, SoundCategory.PLAYERS, 0.8f, 1.2f);
        }
        return refusal;
    }

    /** Lets the held job go (open again today). The job let go, or null. */
    public BoardJob drop(Player player) {
        BoardLedger ledger = ledger(player);
        BoardJob was = jobs.get(ledger.drop());
        if (was != null) {
            dirty = true;
            hideCard(player.getUniqueId());
            refresh(player);
            player.playSound(player.getLocation(), Sound.UI_TOAST_OUT, SoundCategory.PLAYERS, 0.7f, 1.0f);
        }
        return was;
    }

    /** The held job, if it ends at the board, comes in now: null when it was done and paid, else what is missing. */
    public String handIn(Player player, BoardJob job) {
        BoardLedger ledger = ledger(player);
        if (job == null || !job.id().equals(ledger.held()) || !job.endsAtBoard()) {
            return "That job isn't yours to hand in.";
        }
        int have = job.kind() == BoardJob.Kind.KILL ? 0 : count(player, job.item());
        switch (job.kind()) {
            case GATHER -> {
                if (have < job.amount()) {
                    return "Not yet: you carry " + have + " of " + job.amount() + " " + job.what() + ".";
                }
            }
            case CRAFT -> {
                if (ledger.count() < job.amount()) {
                    return "Not yet: " + ledger.count() + " of " + job.amount() + " made since you took it.";
                }
                if (have < job.amount()) {
                    return "Bring the " + job.amount() + " " + job.what() + " you made; you carry " + have + ".";
                }
            }
            case KILL -> {
                if (ledger.count() < job.amount()) {
                    return "Not yet: " + ledger.count() + " of " + job.amount() + " " + job.what() + ".";
                }
            }
            default -> {
            }
        }
        if (job.kind() != BoardJob.Kind.KILL && !takeItems(player, job.item(), job.amount())) {
            return "Not yet: you carry fewer than " + job.amount() + " " + job.what() + ".";
        }
        finish(player, job, false);
        return null;
    }

    /** Done: off the held slot, on today's list, paid, said in a note (with its line where nobody else says it). */
    private void finish(Player player, BoardJob job, boolean withLine) {
        ledger(player).complete();
        dirty = true;
        hideCard(player.getUniqueId());
        leads.remove(player.getUniqueId());
        goals.remove(player.getUniqueId());
        int coins = pay(player, job);
        List<String> rows = new ArrayList<>();
        if (withLine) {
            for (String row : ErrandTrack.rows(job.done(), 150, 3, width())) {
                rows.add("§7" + row);
            }
        }
        rows.add((coins > 0 ? "§6+" + coins + " coins" : "") + (coins > 0 && job.exp() > 0 ? " §8· " : "")
                + (job.exp() > 0 ? "§b+" + job.exp() + " EXP" : ""));
        QuestNote.show(player, BarChrome.Icon.QUEST_READY, "✔ Job · " + job.title(), NamedTextColor.GREEN, rows,
                QuestNote.ticksFor(140, rows.size()));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.7f, 1.3f);
        save();
    }

    /** Coins through the network's purse, EXP through the skills (both as a quest pays them). The coins paid. */
    private int pay(Player player, BoardJob job) {
        int paid = 0;
        CoinAccess coins = AetherServices.coins();
        if (coins != null && job.coins() > 0) {
            try {
                coins.add(player, job.coins());
                paid = job.coins();
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Notice board: coins for " + job + " not paid: " + ex);
            }
        }
        if (job.exp() > 0) {
            try {
                AetherionItems items = AetherionItems.getInstance();
                if (items != null && items.getSkills() != null) {
                    // told beside the EXP bar by the skills themselves
                    items.getSkills().addBonusXp(player, job.exp());
                }
            } catch (LinkageError | RuntimeException ex) {
                plugin.getLogger().warning("Notice board: EXP for " + job + " not paid: " + ex);
            }
        }
        return paid;
    }

    // ------------------------------------------------------------------ progress

    /** How far the job is: carried (gather, deliver), counted since taken (kill, craft), 0 for a find. */
    public int progress(Player player, BoardJob job) {
        return switch (job.kind()) {
            case GATHER, DELIVER -> Math.min(job.amount(), count(player, job.item()));
            case KILL, CRAFT -> Math.min(job.amount(), ledger(player).count());
            case FIND -> 0;
        };
    }

    /** Ready to hand in (gather, craft, kill: at the board; deliver: at the NPC). A find never waits: it is done. */
    public boolean ready(Player player, BoardJob job) {
        return job.kind() != BoardJob.Kind.FIND && progress(player, job) >= job.amount();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        if (event.isCancelled() || ledgers.isEmpty() || !(event.getEntity() instanceof Monster)) {
            return;
        }
        LivingEntity dead = event.getEntity();
        Player killer = killer(dead);
        if (killer == null) {
            return;
        }
        BoardJob job = held(killer);
        if (job == null || job.kind() != BoardJob.Kind.KILL) {
            return;
        }
        if (!job.mobs().isEmpty() && !job.mobs().contains(dead.getType().name())) {
            return;
        }
        if (!inZone(dead.getLocation(), job.zone())) {
            return;
        }
        counted(killer, job, 1);
    }

    /** A craft through the Recipe Book or the grid (QuestProgressBridge#noteCrafted): a craft job counts it. */
    public static void noteCrafted(Player player, String target, int amount) {
        BoardJobs self = instance;
        if (self == null || player == null || target == null) {
            return;
        }
        BoardJob job = self.held(player);
        if (job != null && job.kind() == BoardJob.Kind.CRAFT && target.equalsIgnoreCase(job.recipe())) {
            self.counted(player, job, amount);
        }
    }

    private void counted(Player player, BoardJob job, int n) {
        BoardLedger ledger = ledger(player);
        int before = ledger.count();
        if (before >= job.amount()) {
            return;
        }
        int now = ledger.add(n, job.amount());
        dirty = true;
        if (now >= job.amount()) {
            QuestNote.show(player, BarChrome.Icon.QUEST_READY, "Job · " + job.title() + " " + now + "/" + job.amount(),
                    NamedTextColor.GREEN, List.of("§aBack to the Notice Board."), 100);
            player.playSound(player.getLocation(), Sound.UI_TOAST_IN, SoundCategory.PLAYERS, 0.7f, 1.4f);
        }
        refresh(player);
    }

    private static Player killer(LivingEntity dead) {
        Player killer = dead.getKiller();
        if (killer != null) {
            return killer;
        }
        org.bukkit.event.entity.EntityDamageEvent cause = dead.getLastDamageCause();
        if (cause != null) {
            Entity causing = cause.getDamageSource().getCausingEntity();
            if (causing instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    /** The Borderlands as the quests count them (QuestObjectiveListener: the mob zone's disk, or the area). */
    private static boolean inZone(Location at, String zone) {
        if (!"borderlands".equalsIgnoreCase(zone)) {
            return false;
        }
        try {
            AetherionItems items = AetherionItems.getInstance();
            if (items == null) {
                return false;
            }
            if (items.getMobZones() != null && items.getMobZones().containsBorderlands(at)) {
                return true;
            }
            return items.getAreas() != null
                    && items.getAreas().isType(at, de.aetherion.items.world.AreaType.BORDERLANDS);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private void checkFind(Player player, BoardJob job) {
        BoardJob.Place place = job.place();
        if (place == null) {
            return;
        }
        Location at = player.getLocation();
        double dx = at.getX() - place.x();
        double dz = at.getZ() - place.z();
        double dy = Math.abs(at.getY() - place.y());
        if (dx * dx + dz * dz <= place.radius() * place.radius() && dy <= Math.max(4.0, place.radius())) {
            finish(player, job, true);
        }
    }

    // ------------------------------------------------------------------ items

    /** How many of {@code item} the player carries (a vanilla item only when it is no Items item of that kind). */
    static int count(Player player, String item) {
        int n = 0;
        PlayerInventory inv = player.getInventory();
        for (ItemStack stack : inv.getStorageContents()) {
            if (matches(stack, item)) {
                n += stack.getAmount();
            }
        }
        if (matches(inv.getItemInOffHand(), item)) {
            n += inv.getItemInOffHand().getAmount();
        }
        return n;
    }

    /** Takes {@code amount} of {@code item}; nothing is taken when the player carries fewer. */
    static boolean takeItems(Player player, String item, int amount) {
        if (count(player, item) < amount) {
            return false;
        }
        int left = amount;
        PlayerInventory inv = player.getInventory();
        ItemStack[] contents = inv.getStorageContents();
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack stack = contents[i];
            if (!matches(stack, item)) {
                continue;
            }
            int take = Math.min(left, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            contents[i] = stack.getAmount() <= 0 ? null : stack;
            left -= take;
        }
        inv.setStorageContents(contents);
        if (left > 0) {
            ItemStack off = inv.getItemInOffHand();
            if (matches(off, item)) {
                int take = Math.min(left, off.getAmount());
                off.setAmount(off.getAmount() - take);
                inv.setItemInOffHand(off.getAmount() <= 0 ? null : off);
                left -= take;
            }
        }
        return left <= 0;
    }

    private static boolean matches(ItemStack stack, String item) {
        if (stack == null || stack.getType().isAir() || item == null) {
            return false;
        }
        String custom;
        try {
            custom = de.aetherion.items.economy.Signatures.idOf(stack);
        } catch (LinkageError | RuntimeException ex) {
            custom = null;
        }
        if (BoardJob.vanilla(item)) {
            return custom == null && stack.getType() == Material.getMaterial(item);
        }
        return item.equalsIgnoreCase(custom);
    }

    // ------------------------------------------------------------------ the delivery (DialogManager#offerTopics)

    /** The reply for the NPC a held delivery is for, or null. {@code reoffer} brings the small talk back. */
    public static TalkUx.Choice chip(Player player, QuestNPC npc, Runnable reoffer) {
        BoardJobs self = instance;
        if (self == null || player == null || npc == null || !self.enabled()) {
            return null;
        }
        BoardJob job = self.held(player);
        if (job == null || job.kind() != BoardJob.Kind.DELIVER || !npc.getId().equalsIgnoreCase(job.npc())) {
            return null;
        }
        String label = "From the Notice Board: " + job.amount() + " " + job.what();
        return new TalkUx.Choice(label, NamedTextColor.GOLD, () -> self.deliver(player, npc, job, reoffer), false,
                label);
    }

    private void deliver(Player player, QuestNPC npc, BoardJob job, Runnable reoffer) {
        if (held(player) != job) {
            reoffer.run();
            return;
        }
        int have = count(player, job.item());
        if (have < job.amount() || !takeItems(player, job.item(), job.amount())) {
            LivingNpcProfile.say(player, npc, TalkText.fill(player, have <= 0
                    ? "The board sent you? Then where are the " + job.what() + "? " + job.amount() + ", it said."
                    : "I count " + have + ". The board said " + job.amount() + "."));
            after(player, reoffer);
            return;
        }
        LivingNpcProfile.say(player, npc, TalkText.fill(player, job.done()));
        after(player, () -> {
            finish(player, job, false);
            reoffer.run();
        });
    }

    private void after(Player player, Runnable then) {
        long wait = Math.max(5L, DialogPace.untilReplies(player));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                then.run();
            }
        }, wait);
    }

    // ------------------------------------------------------------------ the card and the lead

    private void tick() {
        clock++;
        if (clock % 4 == 0) {
            rollover();
        }
        if (ledgers.isEmpty() && cards.isEmpty()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            BoardJob job = held(player);
            if (job == null) {
                if (cards.containsKey(id) || leads.containsKey(id) || goals.containsKey(id)) {
                    refresh(player);
                }
                continue;
            }
            if (job.kind() == BoardJob.Kind.FIND && enabled()
                    && player.getWorld().getName().equals(worldOf(job))) {
                checkFind(player, job);
                if (held(player) != job) {
                    continue;
                }
            }
            refresh(player);
        }
        if (dirty && clock % 60 == 0) {
            save();
        }
    }

    /** The id of the quest this player holds now (tracked, else the one active or ready), or null. */
    private String questNow(Player player) {
        QuestManager quests = plugin.getQuestManager();
        if (quests == null || player == null) {
            return null;
        }
        try {
            Quest quest = quests.getTrackedQuest(player);
            if (quest == null) {
                quest = quests.findActiveOrReadyQuest(player);
            }
            return quest == null ? null : quest.getId();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** The held job as one more open errand for the lead, while it has somewhere to send the player; else null. */
    static ErrandTrack.Open open(Player player) {
        BoardJobs self = instance;
        if (self == null || player == null) {
            return null;
        }
        BoardLedger ledger = self.ledgers.get(player.getUniqueId());
        Location goal = self.goals.get(player.getUniqueId());
        if (ledger == null || ledger.held() == null || goal == null || goal.getWorld() != player.getWorld()) {
            return null;
        }
        return new ErrandTrack.Open(LEAD_PREFIX + ledger.held(), ledger.leadSince(), ledger.questThen());
    }

    /** Where the held job leads this player now, when it was taken up last (else the errands or the quest lead). */
    public static Location leadTarget(Player player) {
        BoardJobs self = instance;
        if (self == null || player == null) {
            return null;
        }
        Location at = self.leads.get(player.getUniqueId());
        return at == null || at.getWorld() != player.getWorld() ? null : at;
    }

    /** The world of the board whose pool has this job (the job's card shows there only). */
    private String worldOf(BoardJob job) {
        Desk desk = deskOf(job);
        return desk == null ? null : desk.world();
    }

    private Desk deskOf(BoardJob job) {
        for (Desk desk : desks.values()) {
            if (desk.pool().equalsIgnoreCase(job.pool())) {
                return desk;
            }
        }
        return null;
    }

    /** Where a held job sends the player: its NPC, its place, or (ready) the board; null while it is out there. */
    private Location goal(Player player, BoardJob job) {
        World world = player.getWorld();
        switch (job.kind()) {
            case DELIVER -> {
                Location at = NpcPresence.locate(job.npc());
                return at == null || at.getWorld() != world ? null : at;
            }
            case FIND -> {
                BoardJob.Place place = job.place();
                return place == null ? null : new Location(world, place.x(), place.y(), place.z());
            }
            default -> {
                Desk desk = deskOf(job);
                if (desk == null || !ready(player, job)) {
                    return null;
                }
                return new Location(world, desk.x(), desk.y(), desk.z());
            }
        }
    }

    /** The player's card and lead as they are now (on the board's clock and after every change). */
    void refresh(Player player) {
        UUID id = player.getUniqueId();
        BoardJob job = held(player);
        boolean here = job != null && enabled() && player.isOnline()
                && player.getWorld().getName().equals(worldOf(job));
        if (!here) {
            // a job lives on the board's island: elsewhere its card waits and nothing leads
            hideCard(id);
            leads.remove(id);
            goals.remove(id);
            return;
        }
        Location goal = goal(player, job);
        if (goal != null) {
            goals.put(id, goal);
        } else {
            goals.remove(id);
        }
        List<ErrandTrack.Open> all = new ArrayList<>(IsleErrands.opens(player));
        ErrandTrack.Open mine = open(player);
        if (mine != null) {
            all.add(mine);
        }
        boolean leading = mine != null && mine.id().equals(ErrandTrack.leader(all, questNow(player)));
        if (leading) {
            leads.put(id, goal);
        } else {
            leads.remove(id);
        }
        card(player, job, leading, goal);
    }

    private static ToIntFunction<String> width() {
        return de.aetherion.core.api.TextWidth::legacy;
    }

    /** The job's card top right: "Job · Title 3/6", what is next (or where to hand it in), the way while it leads. */
    private void card(Player player, BoardJob job, boolean leading, Location goal) {
        int total = job.kind() == BoardJob.Kind.FIND ? 1 : job.amount();
        int n = progress(player, job);
        boolean ready = ready(player, job);
        String head = ErrandTrack.head("Job", job.title(), n, total, null, CARD_ROW_PX, width());
        List<String> hint = ready ? List.of() : ErrandTrack.rows(hint(job), CARD_ROW_PX, 2, width());
        String back = null;
        if (ready) {
            Desk desk = deskOf(job);
            back = job.kind() == BoardJob.Kind.DELIVER ? "To " + npcName(job.npc()) + "."
                    : "Back to the " + (desk == null ? "Notice Board" : desk.name()) + ".";
        }
        String way = "";
        if (leading && goal != null) {
            Location at = player.getLocation();
            double dx = goal.getX() - at.getX();
            double dz = goal.getZ() - at.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > ARRIVED) {
                way = " §8· §e" + ErrandTrack.arrow(at.getYaw(), dx, dz) + " §7" + Math.round(dist) + "m";
            }
        }
        String text = ErrandTrack.card(head, hint, ready, back, way);
        net.kyori.adventure.text.Component name = LEGACY.deserialize(BarChrome.legacy(BarChrome.Family.QUEST,
                ready ? BarChrome.Icon.QUEST_READY : BarChrome.Icon.QUEST, text));
        float progress = ErrandTrack.progress(n, total, ready);
        BossBar.Color color = ready ? BossBar.Color.GREEN : BossBar.Color.YELLOW;
        BossBar bar = cards.get(player.getUniqueId());
        if (bar == null) {
            bar = BossBar.bossBar(name, progress, color, BossBar.Overlay.PROGRESS);
            cards.put(player.getUniqueId(), bar);
        } else {
            bar.name(name);
            bar.progress(progress);
            bar.color(color);
        }
        try {
            HudTop.show(player, bar, HudTop.Tier.PROGRESS, leading ? LEAD_WEIGHT : -LEAD_WEIGHT);
        } catch (LinkageError olderCore) {
            // a Core without the HUD manager: the board's notes still carry the job
        }
    }

    /** What the card says while the job is out there. */
    static String hint(BoardJob job) {
        String where = job.where().isEmpty() ? "" : Character.toUpperCase(job.where().charAt(0))
                + job.where().substring(1) + ".";
        return switch (job.kind()) {
            case DELIVER -> "For " + npcName(job.npc()) + ". " + where;
            case FIND -> (job.place() == null ? "" : job.place().name() + ": ") + job.where() + ".";
            default -> where;
        };
    }

    static String npcName(String npcId) {
        QuestNPC npc = npcId == null ? null : QuestNPCRegistry.getNPC(npcId);
        return npc == null ? BoardJob.pretty(npcId) : TalkText.strip(npc.getName());
    }

    private void hideCard(UUID id) {
        BossBar bar = cards.remove(id);
        if (bar != null) {
            try {
                HudTop.hide(id, bar);
            } catch (LinkageError ignored) {
                // nothing was claimed
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        hideCard(id);
        leads.remove(id);
        goals.remove(id);
    }

    /** "Crawlers on the Wall 4/6 (leads)" for staff tools; null when nothing is held. */
    public String status(Player player) {
        BoardJob job = held(player);
        if (job == null) {
            return null;
        }
        return job.title() + " " + progress(player, job) + "/" + (job.kind() == BoardJob.Kind.FIND ? 1 : job.amount())
                + (leads.containsKey(player.getUniqueId()) ? " (leads)" : "");
    }

    // ------------------------------------------------------------------ the file

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = yaml.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String raw : players.getKeys(false)) {
            ConfigurationSection section = players.getConfigurationSection(raw);
            if (section == null) {
                continue;
            }
            try {
                BoardLedger ledger = BoardLedger.fromMap(section.getValues(false), day);
                if (!ledger.blank()) {
                    ledgers.put(UUID.fromString(raw), ledger);
                }
            } catch (IllegalArgumentException ignored) {
                // not a player id
            }
        }
    }

    void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("day", day.toString());
        for (Map.Entry<UUID, BoardLedger> entry : ledgers.entrySet()) {
            BoardLedger ledger = entry.getValue();
            if (!ledger.blank() && day.equals(ledger.day())) {
                yaml.createSection("players." + entry.getKey(), ledger.toMap());
            }
        }
        try {
            de.aetherion.core.persist.AtomicYaml.save(yaml, file);
            dirty = false;
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save board-jobs.yml: " + ex.getMessage());
        }
    }

    /** The checks against the running game: NPCs, recipes and monster kinds as the server knows them. */
    private static final class LiveRegistry implements BoardJob.Registry {

        @Override
        public boolean item(String id) {
            if (BoardJob.vanilla(id)) {
                Material material = Material.getMaterial(id);
                return material != null && material.isItem();
            }
            // an Items id: the tests check every one against the repository's items
            return id != null && id.matches("[a-z0-9_]+");
        }

        @Override
        public boolean npc(String id) {
            return QuestNPCRegistry.getNPC(id) != null && LivingNpcProfile.isLiving(id);
        }

        @Override
        public boolean recipe(String id) {
            try {
                AetherionItems items = AetherionItems.getInstance();
                if (items == null || items.getRecipeManager() == null) {
                    return false;
                }
                for (de.aetherion.items.recipe.RecipeDefinition recipe : items.getRecipeManager().getAllRecipes()) {
                    if (recipe != null && id.equalsIgnoreCase(recipe.getId())) {
                        return true;
                    }
                }
            } catch (LinkageError | RuntimeException ex) {
                return false;
            }
            return false;
        }

        @Override
        public boolean mob(String type) {
            try {
                EntityType entity = EntityType.valueOf(type);
                return entity.isAlive();
            } catch (IllegalArgumentException ex) {
                return false;
            }
        }
    }
}
