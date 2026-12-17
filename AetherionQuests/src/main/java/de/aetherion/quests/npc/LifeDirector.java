package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Objective;
import de.aetherion.quests.model.ObjectiveType;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.talk.TalkUx;
import de.aetherion.quests.ui.QuestHint;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Door;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The island people's days (2026-12-17, Robb: "nich alle auf einem haufen ... sie sollen wirklich in ihr leben. Eigene
 * wirkliche kleine routinen. plätze und orte, sind passend belebt oder leer").
 * <p>
 * Drives every NPC of {@link LifePlan} ({@code quests-life.json}, written by {@code AetherionHub/tools/mainisle/life.py}
 * off the built island): at each hour of the Minecraft day it is at one of its posts (its own main post, a second place
 * of work, a break on a bench or at the fountain, the tavern or the inn in the evening, home behind its door at night),
 * walks between them on the walks the plan computed on the real floor (doors opened on the way and closed behind), and
 * works at each post with its own gear ({@link LifeWork}). Only near players: an NPC with nobody within
 * {@code npc-life.routine-range} blocks is simply where its day puts it, it never walks for nobody.
 * <p>
 * Findable: a quest NPC goes back to its main post and stays there while a player within 96 blocks has business with it
 * (a quest it offers or waits on, the hint pointing at it, a talk or delivery for it in the tracked quest). Talked to
 * at a post without the talk field's room, it says so and walks back to its main post first ({@link #beforeTalk}).
 * <p>
 * Quest NPCs moved by hand ({@code /questnpc}, an anchor) keep their place: the plan is only followed by an NPC whose
 * saved place is still its plan's main post. A plan made for another build of the island is not followed at all (a few
 * blocks of the island are checked first).
 */
public final class LifeDirector {

    /** Scoreboard tag of everything the island's people set down for a while (never saved with the world). */
    public static final String TAG = "aetherion_life";
    static final long PERIOD = 2L;
    private static final int BRAIN = 10;
    /** Calm walking pace (blocks per tick); routine-pace scales it. */
    private static final double WALK = 0.075;
    private static final double HURRY = 1.7;
    /** A player this close: the NPC stops its work and looks at them (FancyNpcs turns its head). */
    static final double CLOSE = 4.0;
    private static final double BUSINESS = 96.0;
    /** A quest NPC whose saved place is farther than this from its plan's main post was placed by hand. */
    private static final double MOVED = 2.5;
    /** How long a player may take to walk along with an NPC that steps back to its main post to talk. */
    private static final long TALK_WAIT = 1200L;

    private static LifeDirector instance;

    final AetherionQuests plugin;
    final LifePlan plan;
    final double pace;
    private final double range;
    private final int walkers;
    final LifeWork work;
    final LifeCast cast;
    final LifeEvents events;
    private final boolean eventsOn;
    private BukkitTask task;
    long now;
    World world;
    private Boolean proofOk;
    final Map<String, Actor> actors = new LinkedHashMap<>();
    /** Plan NPCs checked and left alone (moved by hand), so they are not checked every pass. */
    private final Set<String> leftAlone = new HashSet<>();

    /** One NPC of the plan as it lives right now. */
    static final class Actor {
        final String id;
        final LifePlan.Npc npc;
        final boolean ambient;
        /** The post it stands at; null while it walks between posts or an event holds it. */
        String at;
        /** The post it walks to. */
        String going;
        /** Where it is now (yaw: where it faces). */
        Location pos;
        // a walk: between posts, or a work's own walk (a crate to the stack)
        List<Location> way;
        int leg;
        double speed;
        Runnable arrive;
        List<int[]> doors = List.of();
        final Map<Long, Integer> doorState = new HashMap<>();
        // an eased turn while standing
        float fromYaw;
        float toYaw;
        float fromPitch;
        float toPitch;
        int turnStep;
        int turnSteps;
        // the day
        LifePlan.Hour hour;
        int cycle;
        int worksHere;
        long nextWork;
        int act;
        LifeWork.Job job;
        /** What a carrying work left at its stack (picked up again by the next one). */
        Entity setDown;
        boolean business;
        long businessAt;
        boolean frozen;
        boolean turning = true;
        String handKey = "";
        // a talk that waits until it is back at its main post
        UUID talkFor;
        Runnable talkThen;
        long talkUntil;
        /** An event drives it (LifeEvents); the routine waits. */
        String event;
        Location eventHome;
        /** A scripted walk of a quest (an escort) holds it: hands off until it is back. */
        boolean locked;
        long swungAt = -100;

        Actor(String id, LifePlan.Npc npc, boolean ambient) {
            this.id = id;
            this.npc = npc;
            this.ambient = ambient;
        }

        LifePlan.Post post() {
            return at == null ? null : npc.post(at);
        }

        boolean walking() {
            return way != null;
        }
    }

    private LifeDirector(AetherionQuests plugin, LifePlan plan) {
        this.plugin = plugin;
        this.plan = plan;
        this.pace = Math.max(0.5, Math.min(2.0, plugin.getConfig().getDouble("npc-life.routine-pace", 1.0)));
        this.range = Math.max(16.0, Math.min(96.0, plugin.getConfig().getDouble("npc-life.routine-range", 48.0)));
        this.walkers = Math.max(1, Math.min(32, plugin.getConfig().getInt("npc-life.routine-walkers", 8)));
        this.eventsOn = plugin.getConfig().getBoolean("npc-life.events", true);
        this.work = new LifeWork(this);
        this.cast = new LifeCast(this);
        this.events = new LifeEvents(this);
    }

    /**
     * Reads the plan and starts the days ({@code npc-life.routines}, on by default). The ambient cast is registered
     * here, before the saved NPCs come back, so badges and clicks know them; they are placed once the plan proved to be
     * for this island.
     */
    public static LifeDirector start(AetherionQuests plugin) {
        if (instance != null) {
            instance.shutdown();
        }
        LifePlan plan = load(plugin);
        if (plan == null) {
            return null;
        }
        LifeDirector d = new LifeDirector(plugin, plan);
        instance = d;
        if (!plugin.getConfig().getBoolean("npc-life.routines", true)) {
            plugin.getLogger().info("NPC days: off (npc-life.routines: false); the plan only lends the gear.");
            return d;
        }
        if (plugin.getConfig().getBoolean("npc-life.ambient-cast", true)) {
            d.cast.register();
        }
        d.task = Bukkit.getScheduler().runTaskTimer(plugin, d::tick, 60L, PERIOD);
        plugin.getLogger().info("NPC days: " + plan.npcs().size() + " NPCs, " + d.cast.size() + " of them the ambient cast, "
                + plan.events().size() + " events (pace " + d.pace + ", range " + d.range + ", " + d.walkers + " walkers).");
        return d;
    }

    public static LifeDirector get() {
        return instance;
    }

    /** True while the director drives this NPC (LivingNpcLife leaves it alone then). */
    public static boolean owns(String npcId) {
        LifeDirector d = instance;
        return d != null && npcId != null && d.task != null && d.actors.containsKey(npcId.toLowerCase(Locale.ROOT));
    }

    /** One of the island's work props (life_props.py), e.g. "hammer"; null when the plan has no such prop. */
    public static ItemStack gear(String name) {
        LifeDirector d = instance;
        LifePlan plan = d == null ? null : d.plan;
        Integer cmd = plan == null || name == null ? null : plan.props().get(name);
        return cmd == null ? null : prop(cmd);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        LivingNpcService living = plugin.getLivingNpcService();
        events.shutdown();
        for (Actor a : List.copyOf(actors.values())) {
            try {
                work.stop(a);
                closeDoors(a);
                if (a.setDown != null) {
                    a.setDown.remove();
                    a.setDown = null;
                }
                if (living != null && !a.ambient && a.npc.main() != null) {
                    // back on its saved place: the next start (or LivingNpcLife) finds it at home
                    Location home = loc(a.npc.main().at(), a.npc.main().yaw());
                    living.moveTo(a.id, home);
                    living.followName(a.id, home);
                    living.setTurnToPlayer(a.id, true);
                    LivingNpcProfile profile = LivingNpcProfile.of(a.id);
                    living.setMainHand(a.id, profile == null ? null : profile.handItem());
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().fine("NPC days: stop failed for " + a.id + ": " + ex.getMessage());
            }
        }
        actors.clear();
        if (living != null) {
            cast.despawn(living);
        }
        if (instance == this) {
            instance = null;
        }
    }

    /* ------------------------------------------------------------------ the plan */

    private static LifePlan load(AetherionQuests plugin) {
        File own = new File(plugin.getDataFolder(), "quests-life.json");
        try {
            if (own.isFile()) {
                try (Reader in = Files.newBufferedReader(own.toPath(), StandardCharsets.UTF_8)) {
                    plugin.getLogger().info("NPC days: plan from " + own.getName() + " in the plugin folder.");
                    return LifePlan.parse(in);
                }
            }
            try (InputStream raw = plugin.getResource("life/quests-life.json")) {
                if (raw == null) {
                    plugin.getLogger().warning("NPC days: no plan (life/quests-life.json missing from the jar).");
                    return null;
                }
                try (Reader in = new InputStreamReader(raw, StandardCharsets.UTF_8)) {
                    return LifePlan.parse(in);
                }
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("NPC days: the plan could not be read: " + ex.getMessage());
            return null;
        }
    }

    /** The plan is for this island: the blocks it names are there (a few may have changed by hand). */
    private boolean proof() {
        int seen = 0;
        int same = 0;
        for (Object[] p : plan.proof()) {
            Block b = world.getBlockAt((int) p[0], (int) p[1], (int) p[2]);
            seen++;
            if (b.getType().getKey().getKey().equals(p[3])) {
                same++;
            }
        }
        return seen == 0 || same * 10 >= seen * 7;
    }

    /* ------------------------------------------------------------------ the loop */

    private void tick() {
        now += PERIOD;
        LivingNpcService living = plugin.getLivingNpcService();
        if (living == null || !living.available()) {
            return;
        }
        if (world == null) {
            world = Bukkit.getWorld(plan.world());
            if (world == null) {
                return;
            }
        }
        if (proofOk == null) {
            if (now < 100) {
                return;
            }
            proofOk = proof();
            if (!proofOk) {
                plugin.getLogger().warning("NPC days: quests-life.json is for another build of the island (its proof blocks"
                        + " differ); nobody follows it. Build the plan of this island (life.py) and ship it.");
                task.cancel();
                task = null;
                cast.unregister();
                return;
            }
            sweepLeftovers();
            int day = LifePlan.dayTick(world.getFullTime());
            cast.spawn(living, id -> {
                LifePlan.Npc npc = plan.npc(id);
                String key = npc == null ? null : wantedAsleep(npc, day);
                LifePlan.Post p = npc == null ? null : npc.post(key);
                return p == null ? null : loc(p.at(), p.yaw());
            });
        }
        if (now % 100 == 0) {
            adopt(living);
        }
        boolean brain = now % BRAIN == 0;
        int day = LifePlan.dayTick(world.getFullTime());
        for (Actor a : List.copyOf(actors.values())) {
            try {
                if (brain) {
                    think(living, a, day);
                }
                move(living, a);
                if (a.job != null && !a.frozen && !a.locked) {
                    work.tick(a);
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().fine("NPC days: " + a.id + " failed: " + ex.getMessage());
            }
        }
        if (brain && eventsOn) {
            events.tick(day);
        }
    }

    /** Takes on every plan NPC that stands: ambient ones always, quest NPCs only where their saved place is the plan's. */
    private void adopt(LivingNpcService living) {
        for (LifePlan.Npc npc : plan.npcs().values()) {
            String id = npc.id();
            if (actors.containsKey(id) || leftAlone.contains(id) || !LivingNpcProfile.isLiving(id) || !living.isSpawned(id)) {
                continue;
            }
            boolean ambient = cast.has(id);
            if (!ambient && !savedAtMain(npc)) {
                leftAlone.add(id);
                plugin.getLogger().info("NPC days: " + id + " was placed by hand away from its plan's post; it keeps its place.");
                continue;
            }
            Location here = living.locationOf(id);
            if (here == null || here.getWorld() == null || !here.getWorld().equals(world)) {
                continue;
            }
            Actor a = new Actor(id, npc, ambient);
            a.pos = here.clone();
            a.at = postNear(npc, here);
            a.nextWork = now + 40 + ThreadLocalRandom.current().nextInt(200);
            actors.put(id, a);
            hand(a, rest(a), "rest");
        }
    }

    private boolean savedAtMain(LifePlan.Npc npc) {
        if (plugin.getNpcDataStorage() == null) {
            return false;
        }
        Location saved = plugin.getNpcDataStorage().getSavedLocation(npc.id());
        LifePlan.Point main = npc.main().at();
        if (saved == null || saved.getWorld() == null || !saved.getWorld().getName().equals(plan.world())) {
            return false;
        }
        double dx = saved.getX() - main.x();
        double dz = saved.getZ() - main.z();
        return dx * dx + dz * dz <= MOVED * MOVED && Math.abs(saved.getY() - main.y()) <= 2.0;
    }

    private static String postNear(LifePlan.Npc npc, Location at) {
        String best = null;
        double bestD = 2.0 * 2.0;
        for (LifePlan.Post p : npc.posts().values()) {
            double dx = p.at().x() - at.getX();
            double dz = p.at().z() - at.getZ();
            double d = dx * dx + dz * dz;
            if (d < bestD && Math.abs(p.at().y() - at.getY()) < 2.0) {
                bestD = d;
                best = p.key();
            }
        }
        return best;
    }

    /** Somebody (or something) placed the NPC anew: it is looked at again on the next pass. */
    static void onSpawned(String npcId, Location at) {
        LifeDirector d = instance;
        if (d == null || npcId == null || at == null) {
            return;
        }
        Actor a = d.actors.get(npcId.toLowerCase(Locale.ROOT));
        if (a == null || a.pos == null || !at.getWorld().equals(a.pos.getWorld()) || at.distanceSquared(a.pos) > 2.25) {
            d.drop(a);
            d.leftAlone.remove(npcId.toLowerCase(Locale.ROOT));
        }
    }

    static void onRemoved(String npcId) {
        LifeDirector d = instance;
        if (d != null && npcId != null) {
            d.drop(d.actors.get(npcId.toLowerCase(Locale.ROOT)));
        }
    }

    private void drop(Actor a) {
        if (a == null) {
            return;
        }
        work.stop(a);
        closeDoors(a);
        events.release(a);
        if (a.setDown != null) {
            a.setDown.remove();
            a.setDown = null;
        }
        actors.remove(a.id);
    }

    /* ------------------------------------------------------------------ the day */

    private void think(LivingNpcService living, Actor a, int day) {
        if (a.pos == null) {
            return;
        }
        if (living.isMovementLocked(a.id)) {
            if (!a.locked) {
                a.locked = true;
                work.stop(a);
                closeDoors(a);
                a.way = null;
                a.arrive = null;
                a.going = null;
            }
            return;
        }
        if (a.locked) {
            // the escort brought it back: where is it now?
            a.locked = false;
            Location here = living.locationOf(a.id);
            if (here != null && here.getWorld() != null) {
                a.pos = here.clone();
                a.at = postNear(a.npc, here);
            }
            a.handKey = "";
            hand(a, rest(a), "rest");
        }
        double near = nearest(a.pos);
        boolean awake = near <= range * range;
        TalkUx talk = TalkUx.get();
        if (talk != null && talk.isBusy(a.id)) {
            if (!a.frozen) {
                a.frozen = true;
                if (a.job != null && !a.walking()) {
                    work.stop(a);
                }
                turnToPlayer(a, true);
            }
            return;
        }
        if (a.frozen) {
            a.frozen = false;
            if (a.walking()) {
                turnToPlayer(a, false);
            }
        }
        if (a.event != null) {
            return;
        }
        if (a.talkFor != null && now > a.talkUntil) {
            a.talkFor = null;
            a.talkThen = null;
        }
        if (!a.ambient && !a.npc.stay() && now >= a.businessAt) {
            a.business = business(a);
            a.businessAt = now + 40;
        }
        String want = a.talkFor != null || a.business ? "main" : wanted(a, day, awake);
        if (a.walking()) {
            return;
        }
        if (a.talkFor != null && "main".equals(a.at) && a.job == null) {
            talkNow(a);
            return;
        }
        if (want.equals(a.at)) {
            if (!awake) {
                if (a.job != null) {
                    work.stop(a);
                }
                return;
            }
            if (near <= CLOSE * CLOSE) {
                if (a.job != null && a.job.calm()) {
                    work.stop(a);
                }
                turnToPlayer(a, true);
                return;
            }
            if (a.job == null && now >= a.nextWork) {
                LifePlan.Post post = a.post();
                if (post != null) {
                    work.start(a, post);
                }
            }
            return;
        }
        if (a.job != null) {
            if (!a.job.leaveable()) {
                return;
            }
            work.stop(a);
        }
        LifePlan.Post target = a.npc.post(want);
        if (target == null) {
            return;
        }
        Location there = loc(target.at(), target.yaw());
        boolean watched = awake || nearest(there) <= range * range;
        if (!watched || a.at == null) {
            if (!watched || nearest(a.pos) > 24 * 24 && nearest(there) > 24 * 24) {
                place(living, a, want);
            }
            return;
        }
        boolean urgent = a.talkFor != null || a.business;
        if (!urgent && walkingNow() >= walkers) {
            return;
        }
        if (!walkPost(a, want, urgent) && nearest(a.pos) > 24 * 24 && nearest(there) > 24 * 24) {
            place(living, a, want);
        }
    }

    /** The post the hour puts it at (several posts in an hour are walked in turn: lamps, a watch, two streets). */
    String wanted(Actor a, int day, boolean awake) {
        int t = Math.floorMod(day - LifePlan.lateness(a.id, 400), LifePlan.DAY);
        LifePlan.Hour h = a.npc.hourAt(t);
        List<String> posts = h == null || h.posts().isEmpty() ? List.of("main") : h.posts();
        if (posts.size() == 1) {
            a.hour = h;
            return posts.get(0);
        }
        boolean loop = !"lamps".equals(a.npc.day());
        if (h != a.hour) {
            a.hour = h;
            a.cycle = 0;
            a.worksHere = 0;
        }
        if (!awake) {
            a.cycle = LifePlan.cycleAt(t, h, posts.size(), loop);
        } else if (posts.get(Math.min(a.cycle, posts.size() - 1)).equals(a.at)
                && a.worksHere >= (loop ? 2 : 1) && a.job == null) {
            a.cycle = loop ? (a.cycle + 1) % posts.size() : Math.min(posts.size() - 1, a.cycle + 1);
            a.worksHere = 0;
        }
        return posts.get(Math.min(a.cycle, posts.size() - 1));
    }

    /** Where the day puts an NPC nobody watches (the first of an hour's posts, by the time). */
    private static String wantedAsleep(LifePlan.Npc npc, int day) {
        int t = Math.floorMod(day - LifePlan.lateness(npc.id(), 400), LifePlan.DAY);
        List<String> posts = npc.postsAt(t);
        return posts.isEmpty() ? "main" : posts.get(0);
    }

    /** A player near has business with this quest NPC: it waits at its main post. */
    private boolean business(Actor a) {
        QuestManager quests = plugin.getQuestManager();
        QuestNPC npc = QuestNPCRegistry.getNPC(a.id);
        if (quests == null || npc == null) {
            return false;
        }
        LifePlan.Point main = a.npc.main().at();
        double r2 = BUSINESS * BUSINESS;
        for (Player p : world.getPlayers()) {
            Location l = p.getLocation();
            double dx = l.getX() - main.x();
            double dz = l.getZ() - main.z();
            if (dx * dx + dz * dz > r2) {
                continue;
            }
            try {
                if (a.id.equalsIgnoreCase(QuestHint.pendingNpc(p))) {
                    return true;
                }
                Quest quest = quests.getQuestForNpc(p, npc);
                if (quest != null) {
                    QuestState state = quests.getQuestState(p, quest);
                    if (state == QuestState.READY || state == QuestState.AVAILABLE || state == QuestState.ACTIVE) {
                        return true;
                    }
                }
                Quest tracked = quests.getTrackedQuest(p);
                if (tracked != null && tracked.getObjectives() != null
                        && quests.getQuestState(p, tracked) == QuestState.ACTIVE) {
                    for (Objective o : tracked.getObjectives()) {
                        if (o != null && (o.getType() == ObjectiveType.TALK || o.getType() == ObjectiveType.DELIVER)
                                && a.id.equalsIgnoreCase(o.getTarget())
                                && quests.getProgress(p, tracked.getId(), o.getTarget()) < o.getAmount()) {
                            return true;
                        }
                    }
                }
            } catch (RuntimeException ex) {
                // a quest lookup that fails must not stop the island
            }
        }
        return false;
    }

    /* ------------------------------------------------------------------ talking */

    /**
     * A player clicked a living NPC (main thread). Returns true when the director took the click: an ambient keeper
     * answers with a line of its own, a quest NPC at a post without the talk field's room walks back to its main post
     * first and {@code talk} runs there. False: the normal talk goes on (the NPC stops its work for it).
     */
    public static boolean beforeTalk(Player player, String npcId, Runnable talk) {
        LifeDirector d = instance;
        if (d == null || player == null || npcId == null || d.task == null) {
            return false;
        }
        Actor a = d.actors.get(npcId.toLowerCase(Locale.ROOT));
        if (a == null) {
            return false;
        }
        try {
            if (d.events.click(player, a)) {
                return true;
            }
            if (a.ambient) {
                d.work.stop(a);
                d.cast.talk(player, a);
                return true;
            }
            LifePlan.Post here = a.walking() || a.event != null ? null : a.post();
            if (here != null && here.talk()) {
                d.work.stop(a);
                return false;
            }
            if (a.event != null) {
                return false;
            }
            a.talkFor = player.getUniqueId();
            a.talkThen = talk;
            a.talkUntil = d.now + TALK_WAIT;
            d.cast.stepBack(player, a);
            if (a.walking() && "main".equals(a.going)) {
                a.speed = d.speed(true);
            } else if (a.walking() && a.job != null) {
                // a work's own walk (a crate) ends first; then the routine sends it home
            } else {
                d.work.stop(a);
                if (!d.walkPost(a, "main", true)) {
                    LivingNpcService living = d.plugin.getLivingNpcService();
                    if (living != null) {
                        d.place(living, a, "main");
                    }
                    a.talkFor = null;
                    a.talkThen = null;
                    return false;
                }
            }
            return true;
        } catch (RuntimeException ex) {
            d.plugin.getLogger().fine("NPC days: click on " + a.id + " failed: " + ex.getMessage());
            return false;
        }
    }

    /* ------------------------------------------------------------------ walking */

    double speed(boolean hurry) {
        return WALK * pace * (hurry ? HURRY : 1.0);
    }

    private int walkingNow() {
        int n = 0;
        for (Actor a : actors.values()) {
            if (a.walking() && a.going != null) {
                n++;
            }
        }
        return n;
    }

    /** Sets off along the plan's walk from its post to another; false when the plan has no way. */
    boolean walkPost(Actor a, String key, boolean hurry) {
        LifePlan.Post target = a.npc.post(key);
        List<LifePlan.Point> pts = a.at == null ? null : a.npc.way(a.at, key);
        if (target == null || pts == null || pts.size() < 2) {
            return false;
        }
        List<Location> way = new ArrayList<>();
        for (int i = 1; i < pts.size(); i++) {
            way.add(loc(pts.get(i), 0f));
        }
        List<int[]> doors = a.npc.doors(a.at, key);
        a.going = key;
        a.at = null;
        walk(a, way, doors, speed(hurry), () -> arrived(a, key));
        return true;
    }

    /** Any walk (a post walk, a work's walk to its stack, an event's few steps). */
    void walk(Actor a, List<Location> way, List<int[]> doors, double speed, Runnable arrive) {
        a.way = way;
        a.leg = 0;
        a.speed = speed;
        a.arrive = arrive;
        a.doors = doors == null ? List.of() : doors;
        a.doorState.clear();
        a.turnSteps = 0;
        turnToPlayer(a, false);
    }

    private void arrived(Actor a, String key) {
        LifePlan.Post p = a.npc.post(key);
        a.at = key;
        a.going = null;
        a.worksHere = 0;
        a.nextWork = now + 20 + ThreadLocalRandom.current().nextInt(60);
        if (p != null) {
            turn(a, p.yaw(), 0f, 5);
        }
        turnToPlayer(a, true);
        if (a.talkFor != null && "main".equals(key)) {
            talkNow(a);
        }
    }

    /** Back at its main post: the talk that waited for it starts (if the player came along). */
    private void talkNow(Actor a) {
        Player player = a.talkFor == null ? null : Bukkit.getPlayer(a.talkFor);
        Runnable then = a.talkThen;
        a.talkFor = null;
        a.talkThen = null;
        if (player != null && player.isOnline() && player.getWorld().equals(world) && then != null
                && player.getLocation().distanceSquared(a.pos) <= 16 * 16) {
            then.run();
        }
    }

    /** Puts it on a post at once (nobody sees it go). */
    void place(LivingNpcService living, Actor a, String key) {
        LifePlan.Post p = a.npc.post(key);
        if (p == null) {
            return;
        }
        closeDoors(a);
        a.way = null;
        a.arrive = null;
        a.going = null;
        a.at = key;
        a.worksHere = 0;
        a.turnSteps = 0;
        a.pos = loc(p.at(), p.yaw());
        living.moveTo(a.id, a.pos);
        living.followName(a.id, a.pos);
    }

    private void move(LivingNpcService living, Actor a) {
        if (a.frozen || a.locked || a.pos == null) {
            return;
        }
        if (a.way != null) {
            step(living, a);
        } else if (a.turnSteps > 0) {
            a.turnStep++;
            double t = Math.min(1.0, a.turnStep / (double) a.turnSteps);
            t = t * t * (3 - 2 * t);
            Location look = a.pos.clone();
            look.setYaw(a.fromYaw + (float) (wrap(a.toYaw - a.fromYaw) * t));
            look.setPitch(a.fromPitch + (float) ((a.toPitch - a.fromPitch) * t));
            a.pos = look;
            living.moveTo(a.id, look);
            if (a.turnStep >= a.turnSteps) {
                a.turnSteps = 0;
            }
        }
    }

    private void step(LivingNpcService living, Actor a) {
        if (a.leg >= a.way.size()) {
            finish(a);
            return;
        }
        Location goal = a.way.get(a.leg);
        double dx = goal.getX() - a.pos.getX();
        double dz = goal.getZ() - a.pos.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double v = a.speed * PERIOD;
        Location next;
        if (dist <= v) {
            next = goal.clone();
            a.leg++;
        } else {
            next = a.pos.clone().add(dx / dist * v, 0.0, dz / dist * v);
        }
        double fy = floorY(next.getX(), next.getZ(), a.pos.getY());
        next.setY(Double.isNaN(fy) ? goal.getY() : fy);
        if (dist > 0.05) {
            float heading = (float) Math.toDegrees(Math.atan2(-dx, dz));
            next.setYaw(approach(a.pos.getYaw(), heading, 30f));
        } else {
            next.setYaw(a.pos.getYaw());
        }
        next.setPitch(0f);
        a.pos = next;
        living.moveTo(a.id, next);
        living.followName(a.id, next);
        doors(a);
        if (a.leg >= a.way.size()) {
            finish(a);
        }
    }

    private void finish(Actor a) {
        Runnable then = a.arrive;
        a.way = null;
        a.arrive = null;
        closeDoors(a);
        if (then != null) {
            then.run();
        }
    }

    /**
     * Feet height at a point: the top of what one stands on there (slabs, stairs, carpet: their real top), at most a
     * step up from {@code fromY} and with room for a body above; NaN when unknown (an unloaded chunk, nothing found).
     */
    double floorY(double x, double z, double fromY) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
            return Double.NaN;
        }
        double lx = x - bx;
        double lz = z - bz;
        int top = (int) Math.floor(fromY + 1.0);
        for (int y = top; y >= top - 3; y--) {
            double s = surface(world.getBlockAt(bx, y, bz), lx, lz);
            if (Double.isNaN(s)) {
                continue;
            }
            double feet = y + s;
            if (feet > fromY + 1.05) {
                return Double.NaN;
            }
            if (fromY - feet > 2.05) {
                return Double.NaN;
            }
            if (headroom(bx, bz, lx, lz, feet)) {
                return feet;
            }
        }
        return Double.NaN;
    }

    /** The top of a block's collision under (lx, lz) of its cell, 0..1.5; NaN where nothing is under it. */
    private static double surface(Block b, double lx, double lz) {
        if (b.isPassable() && !(b.getBlockData() instanceof Door)) {
            return Double.NaN;
        }
        double top = Double.NaN;
        for (BoundingBox box : b.getCollisionShape().getBoundingBoxes()) {
            if (lx >= box.getMinX() - 0.05 && lx <= box.getMaxX() + 0.05
                    && lz >= box.getMinZ() - 0.05 && lz <= box.getMaxZ() + 0.05) {
                top = Double.isNaN(top) ? box.getMaxY() : Math.max(top, box.getMaxY());
            }
        }
        return top;
    }

    private boolean headroom(int bx, int bz, double lx, double lz, double feet) {
        for (int y = (int) Math.floor(feet + 0.01); y <= (int) Math.floor(feet + 1.75); y++) {
            Block b = world.getBlockAt(bx, y, bz);
            if (b.isPassable()) {
                continue;
            }
            for (BoundingBox box : b.getCollisionShape().getBoundingBoxes()) {
                double lo = y + box.getMinY();
                double hi = y + box.getMaxY();
                if (hi > feet + 0.02 && lo < feet + 1.75
                        && lx >= box.getMinX() && lx <= box.getMaxX() && lz >= box.getMinZ() && lz <= box.getMaxZ()) {
                    return false;
                }
            }
        }
        return true;
    }

    /* ------------------------------------------------------------------ doors */

    private void doors(Actor a) {
        for (int[] d : a.doors) {
            long key = (((long) d[0]) & 0x3FFFFFFL) << 38 | (((long) d[1]) & 0xFFFL) << 26 | (((long) d[2]) & 0x3FFFFFFL);
            int state = a.doorState.getOrDefault(key, 0);
            double dx = d[0] + 0.5 - a.pos.getX();
            double dz = d[2] + 0.5 - a.pos.getZ();
            double dd = dx * dx + dz * dz;
            if (state == 0 && dd < 2.4 * 2.4 && Math.abs(d[1] - a.pos.getY()) < 2.5) {
                a.doorState.put(key, setDoor(d, true) ? 1 : 3);
            } else if (state == 1 && dd < 0.9 * 0.9) {
                a.doorState.put(key, 2);
            } else if (state == 2 && dd > 1.7 * 1.7) {
                setDoor(d, false);
                a.doorState.put(key, 4);
            }
        }
    }

    /** Shuts what it opened (and only that). */
    void closeDoors(Actor a) {
        for (int[] d : a.doors) {
            long key = (((long) d[0]) & 0x3FFFFFFL) << 38 | (((long) d[1]) & 0xFFFL) << 26 | (((long) d[2]) & 0x3FFFFFFL);
            int state = a.doorState.getOrDefault(key, 0);
            if (state == 1 || state == 2) {
                setDoor(d, false);
                a.doorState.put(key, 4);
            }
        }
    }

    private boolean setDoor(int[] d, boolean open) {
        if (world == null || !world.isChunkLoaded(d[0] >> 4, d[2] >> 4)) {
            return false;
        }
        Block lower = world.getBlockAt(d[0], d[1], d[2]);
        if (!(lower.getBlockData() instanceof Door door)) {
            return false;
        }
        if (door.getHalf() == Bisected.Half.TOP) {
            lower = lower.getRelative(BlockFace.DOWN);
            if (!(lower.getBlockData() instanceof Door below)) {
                return false;
            }
            door = below;
        }
        if (door.isOpen() == open) {
            return false;
        }
        door.setOpen(open);
        lower.setBlockData(door, false);
        Block upper = lower.getRelative(BlockFace.UP);
        if (upper.getBlockData() instanceof Door top) {
            top.setOpen(open);
            upper.setBlockData(top, false);
        }
        boolean iron = lower.getType() == Material.IRON_DOOR;
        Sound sound = iron ? (open ? Sound.BLOCK_IRON_DOOR_OPEN : Sound.BLOCK_IRON_DOOR_CLOSE)
                : (open ? Sound.BLOCK_WOODEN_DOOR_OPEN : Sound.BLOCK_WOODEN_DOOR_CLOSE);
        world.playSound(lower.getLocation().add(0.5, 0.5, 0.5), sound, SoundCategory.BLOCKS, 0.5f, 1.0f);
        return true;
    }

    /* ------------------------------------------------------------------ small things */

    /** An eased turn on the spot (head and body), over {@code steps} motion steps. */
    void turn(Actor a, float yaw, float pitch, int steps) {
        if (a.pos == null) {
            return;
        }
        a.fromYaw = a.pos.getYaw();
        a.fromPitch = a.pos.getPitch();
        a.toYaw = yaw;
        a.toPitch = Math.max(-60f, Math.min(60f, pitch));
        a.turnStep = 0;
        a.turnSteps = Math.max(1, steps);
    }

    void turnToPlayer(Actor a, boolean on) {
        if (a.turning == on) {
            return;
        }
        a.turning = on;
        LivingNpcService living = plugin.getLivingNpcService();
        if (living != null) {
            living.setTurnToPlayer(a.id, on);
        }
    }

    /** What it holds; {@code key} names it, so the same thing is never sent twice. */
    void hand(Actor a, ItemStack item, String key) {
        String k = key == null ? "" : key;
        if (k.equals(a.handKey)) {
            return;
        }
        a.handKey = k;
        LivingNpcService living = plugin.getLivingNpcService();
        if (living != null) {
            living.setMainHand(a.id, item);
        }
    }

    /** What it holds between works: an ambient keeper its trade's goods, a quest NPC its badge's item. */
    ItemStack rest(Actor a) {
        if (a.ambient) {
            LifePlan.Cast c = plan.cast().get(a.id);
            ItemStack held = c == null ? null : item(c.hand());
            if (held != null) {
                return held;
            }
        }
        LivingNpcProfile profile = LivingNpcProfile.of(a.id);
        return profile == null ? null : profile.handItem();
    }

    /** {@code prop:<name>} (life_props.py), {@code item:<MATERIAL>}; null for anything else. */
    ItemStack item(String spec) {
        if (spec == null) {
            return null;
        }
        if (spec.startsWith("prop:")) {
            Integer cmd = plan.props().get(spec.substring(5));
            return cmd == null ? null : prop(cmd);
        }
        if (spec.startsWith("item:")) {
            Material m = Material.matchMaterial(spec.substring(5));
            return m == null || !m.isItem() ? null : new ItemStack(m);
        }
        return null;
    }

    static ItemStack prop(int cmd) {
        ItemStack stack = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    Location loc(LifePlan.Point p, float yaw) {
        World w = world != null ? world : Bukkit.getWorld(plan.world());
        return new Location(w, p.x(), p.y(), p.z(), yaw, 0f);
    }

    /** Squared distance to the nearest player in the plan's world (infinity when nobody is there). */
    double nearest(Location at) {
        double best = Double.MAX_VALUE;
        if (at == null || world == null) {
            return best;
        }
        for (Player p : world.getPlayers()) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR) {
                continue;
            }
            double d = p.getLocation().distanceSquared(at);
            if (d < best) {
                best = d;
            }
        }
        return best;
    }

    List<Player> playersNear(Location at, double radius) {
        List<Player> out = new ArrayList<>(2);
        if (at == null || world == null) {
            return out;
        }
        double r2 = radius * radius;
        for (Player p : world.getPlayers()) {
            if (p.getGameMode() != org.bukkit.GameMode.SPECTATOR && p.getLocation().distanceSquared(at) <= r2) {
                out.add(p);
            }
        }
        return out;
    }

    /** Leftovers of a crash (displays, a hen) are never saved, but a reload could leave some: gone. */
    private void sweepLeftovers() {
        for (Entity e : world.getEntities()) {
            if (e.getScoreboardTags().contains(TAG)) {
                e.remove();
            }
        }
    }

    static float yawTo(Location from, double x, double z) {
        return (float) Math.toDegrees(Math.atan2(-(x - from.getX()), z - from.getZ()));
    }

    static float wrap(float deg) {
        float d = deg % 360f;
        if (d > 180f) {
            d -= 360f;
        } else if (d < -180f) {
            d += 360f;
        }
        return d;
    }

    private static float approach(float from, float to, float most) {
        float d = wrap(to - from);
        return from + Math.max(-most, Math.min(most, d));
    }

    /** "12 walking, 3 at work" for /questnpc and the log. */
    public String status() {
        int walking = 0;
        int working = 0;
        for (Actor a : actors.values()) {
            if (a.walking()) {
                walking++;
            } else if (a.job != null) {
                working++;
            }
        }
        if (task == null) {
            return "off (npc-life.routines: false)";
        }
        return actors.size() + " NPCs on their day, " + walking + " walking, " + working + " at work"
                + (leftAlone.isEmpty() ? "" : "; placed by hand, left alone: " + String.join(", ", new java.util.TreeSet<>(leftAlone)))
                + (proofOk == null ? " (waiting for the world)" : proofOk ? "" : " (plan not for this island)");
    }
}
