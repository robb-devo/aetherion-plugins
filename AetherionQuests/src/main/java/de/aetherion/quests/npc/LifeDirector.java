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
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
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
 * (a quest it offers or waits on, the hint pointing at it, a talk or delivery for it in the tracked quest), but never
 * out of its bed: a sleeper stays in bed and the arrows lead there.
 * <p>
 * Talked to, it talks where it stands ({@link #beforeTalk}; round islelife, Robb: Temper "rennt zum Anvil"): it stops
 * its work or its walk and turns to the player, and the talk opens at once where the talk field has its room
 * (check.py stage_room, {@link StageRoom}); where not, it takes the nearest spot within {@link #TALK_REACH} blocks that
 * has it and talks there. It never walks back to its main post for a talk; after the talk it goes on with its day.
 * <p>
 * Version 2 posts sit, sleep (a click wakes the sleeper) and ride a scene's boat ({@link LifePoses}); a lamp post's
 * work lights or puts out its lamp through Core's SceneAccess ({@link LifeWork}).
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
    /**
     * Calm walking pace (blocks per tick); routine-pace scales it. Round islewalk: 0.1 (two blocks a second, a
     * villager's stroll) instead of 0.075: the client swings a remote player's limbs by its speed (four times the
     * blocks a tick, at most 1), so at 0.075 the legs hardly moved and the walkers seemed to glide.
     */
    static final double WALK = 0.1;
    private static final double HURRY = 1.7;
    /** A player this close: the NPC stops its work and looks at them (FancyNpcs turns its head). */
    static final double CLOSE = 4.0;
    private static final double BUSINESS = 96.0;
    /** A quest NPC whose saved place is farther than this from its plan's main post was placed by hand. */
    private static final double MOVED = 2.5;
    /** A clicked NPC finds a spot with the talk field's room within this many blocks. */
    static final int TALK_REACH = 4;
    /** How long its few steps to that spot may take before the talk is let go. */
    private static final long TALK_WAIT = 200L;
    /**
     * A sleeper woken where nothing within {@link #TALK_REACH} has the room (a cottage, an office) walks this far along
     * its way to its main post (out of its door, to its desk) to talk (life.py WAKE_WALK).
     */
    static final double WAKE_WALK = 24.0;

    private static LifeDirector instance;

    final AetherionQuests plugin;
    final LifePlan plan;
    final double pace;
    private final double range;
    private final int walkers;
    final LifeWork work;
    final LifeCast cast;
    final LifeEvents events;
    final LifePoses poses;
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
        /** The walk's even steps (Gait): pace, corners, the head into the turn. */
        Gait gait;
        /** Degrees its head turns off its way toward a player it passes (0: it looks where it goes). */
        float glance;
        /** A wide turn on the spot made with a pivot (half a step back and in): the spot it stands on meanwhile. */
        Location anchor;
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
        // a talk that waits for its few steps to a spot with the talk field's room
        UUID talkFor;
        Runnable talkThen;
        long talkUntil;
        /** Where it was going when a talk stopped it (a post), and the way on from where it stopped. */
        String resumeTo;
        List<Location> resumeWay;
        List<int[]> resumeDoors = List.of();
        Map<Long, Integer> resumeDoorState = Map.of();
        // sitting, lying, riding (LifePoses)
        LifePoses.Pose pose = LifePoses.Pose.STAND;
        /** The FancyNpcs pose it was given ("standing", "sitting", "sleeping"); null: not told yet. */
        String fancyPose;
        /** Woken in its bed by a click: it stands beside the bed until it is left alone. */
        boolean woken;
        long lonely;
        Location bedAt;
        final List<Interaction> boxes = new ArrayList<>();
        ItemDisplay saddle;
        long mountedAt;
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

        boolean asleep() {
            return pose == LifePoses.Pose.SLEEP;
        }

        boolean riding() {
            return pose == LifePoses.Pose.RIDE;
        }
    }

    private LifeDirector(AetherionQuests plugin, LifePlan plan) {
        this.plugin = plugin;
        this.plan = plan;
        this.pace = Math.max(0.5, Math.min(2.0, plugin.getConfig().getDouble("npc-life.routine-pace", 1.0)));
        this.range = rangeOf(plugin.getConfig());
        this.walkers = walkersOf(plugin.getConfig());
        this.eventsOn = plugin.getConfig().getBoolean("npc-life.events", true);
        this.work = new LifeWork(this);
        this.cast = new LifeCast(this);
        this.events = new LifeEvents(this);
        this.poses = new LifePoses(this);
    }

    /** {@code npc-life.routine-range}: 96 blocks (the NPCs' view distance), 16 to 128. */
    static double rangeOf(ConfigurationSection config) {
        return Math.max(16.0, Math.min(128.0, config.getDouble("npc-life.routine-range", 96.0)));
    }

    /** {@code npc-life.routine-walkers}: 12 at once, 1 to 32. */
    static int walkersOf(ConfigurationSection config) {
        return Math.max(1, Math.min(32, config.getInt("npc-life.routine-walkers", 12)));
    }

    double range() {
        return range;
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
        d.poses.start();
        plugin.getLogger().info("NPC days: " + plan.npcs().size() + " NPCs, " + d.cast.size() + " of them the ambient cast, "
                + plan.events().size() + " events (plan version " + plan.version() + ", pace " + d.pace + ", range "
                + d.range + ", " + d.walkers + " walkers).");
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

    /**
     * True when the plan has a day for this NPC, whether the director drives it now or left it where it was placed by
     * hand (LivingNpcLife then keeps it at its place: no strolls of its own with a beat at the far end, round islewalk).
     */
    public static boolean planned(String npcId) {
        LifeDirector d = instance;
        return d != null && npcId != null && d.plan.npc(npcId.toLowerCase(Locale.ROOT)) != null;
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
                closeStoppedDoors(a);
                poses.release(a);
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
        poses.shutdown();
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
            poses.release(a); // on its feet, whatever pose an earlier run left it in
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
        closeStoppedDoors(a);
        events.release(a);
        poses.release(a);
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
                poses.release(a); // an escort walks it: on its feet
                closeStoppedDoors(a);
                a.resumeTo = null;
                a.resumeWay = null;
                a.talkFor = null;
                a.talkThen = null;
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
                if (!a.asleep()) {
                    turnToPlayer(a, true);
                }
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
        if (a.talkFor != null) {
            if (now <= a.talkUntil) {
                return; // on its few steps to a spot with room: the talk starts there
            }
            a.talkFor = null;
            a.talkThen = null;
        }
        if (!a.ambient && !a.npc.stay() && now >= a.businessAt) {
            a.business = business(a);
            a.businessAt = now + 40;
        }
        String want;
        if (a.business) {
            // business keeps a quest NPC at its main post, but never gets it out of bed: the arrows lead there
            LifePlan.Post bed = a.npc.post(wantedAsleep(a.npc, day));
            want = bed != null && bed.sleeps() ? wanted(a, day, awake) : "main";
        } else {
            want = wanted(a, day, awake);
        }
        if (a.walking()) {
            a.glance = awake ? glanceAt(a) : 0f;
            return;
        }
        if (a.resumeTo != null && a.at == null) {
            resume(a);
            return;
        }
        if (want.equals(a.at)) {
            LifePlan.Post here = a.post();
            if (here != null && here.sleeps()) {
                // a sleeper does no work; woken, it waits beside its bed until it is left alone
                if (a.woken) {
                    poses.watch(a, here);
                } else {
                    settle(a);
                }
                poses.boxes(a, awake);
                return;
            }
            if (a.riding()) {
                return; // the scene's seat carries it (move)
            }
            settle(a);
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
        boolean urgent = a.business;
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
     * answers with a line of its own, a quest NPC where the talk field has no room takes a few steps to the nearest spot
     * that has it and {@code talk} runs there. False: the talk opens at once, where it stands. A sleeper wakes first.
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
            if (a.asleep()) {
                d.poses.wake(a, player);
            }
            if (a.ambient) {
                d.work.stop(a);
                d.cast.talk(player, a);
                return true;
            }
            if (a.event != null) {
                return false;
            }
            if (a.talkFor != null) {
                return true; // on its few steps to a spot with room: the talk opens there
            }
            TalkUx open = TalkUx.get();
            if (open != null && open.isBusy(a.id)) {
                return false; // a talk is open: it stays where the talk is
            }
            return d.talkHere(player, a, talk);
        } catch (RuntimeException ex) {
            d.plugin.getLogger().fine("NPC days: click on " + a.id + " failed: " + ex.getMessage());
            return false;
        }
    }

    /**
     * Stops its work and its walk and turns to the player. False: the talk opens here (the plan's post has the talk
     * field's room, or the blocks around it have, or there is no better spot); true: it steps to the nearest spot
     * within {@link #TALK_REACH} blocks that has the room and the talk opens there.
     */
    private boolean talkHere(Player player, Actor a, Runnable talk) {
        work.stop(a);
        if (a.riding() || a.pos == null) {
            face(a, player);
            return false; // in a boat: where it sits
        }
        LifePlan.Post post = a.walking() ? null : a.post();
        pause(a);
        if (post != null && post.talk() && onSpot(a, post)) {
            face(a, player);
            return false; // the plan gave this post's spot its room (check.py); a sitter talks from its seat
        }
        if (a.pose != LifePoses.Pose.STAND) {
            poses.rise(a); // up from its seat: the room is looked for on its feet
        }
        face(a, player);
        int cx = a.pos.getBlockX();
        int cz = a.pos.getBlockZ();
        int cy = feetCell(a.pos);
        Location ear = player.getLocation();
        int[] f = StageRoom.facing(ear.getX() - a.pos.getX(), ear.getZ() - a.pos.getZ());
        if (StageRoom.fits(this::free, cx, cy, cz, f[0], f[1])) {
            return false;
        }
        StageRoom.Found<List<Location>> spot = StageRoom.nearest(this::free, cx, cy, cz, ear.getX(), ear.getZ(),
                TALK_REACH, (x, y, z) -> straight(a, x, y, z));
        if (spot == null || (spot.x() == cx && spot.z() == cz)) {
            return wakeWalk(player, a, talk); // a woken sleeper: out of its door or to its desk; else here
        }
        if (a.at != null && a.resumeTo == null) {
            LifePlan.Post p = a.post();
            if (p != null) {
                // off its post for the talk: back to its spot afterwards
                a.resumeTo = a.at;
                a.resumeWay = new ArrayList<>(List.of(loc(p.at(), p.faces())));
                a.resumeDoors = List.of();
                a.at = null;
            }
        }
        a.talkFor = player.getUniqueId();
        a.talkThen = talk;
        a.talkUntil = now + TALK_WAIT;
        walk(a, new ArrayList<>(spot.way()), List.of(), speed(true), () -> talkNow(a));
        return true;
    }

    /**
     * A sleeper woken where nothing within reach has the talk field's room (round islelife: the keepers of the small
     * offices and cottages sleep there): it walks along its way to its main post, at most {@link #WAKE_WALK} blocks,
     * to the first spot that has the room (out of its door) or to the main post itself when the plan gave that its
     * room (its desk), and the talk opens there; after it, back to bed. False: it talks where it stands.
     */
    private boolean wakeWalk(Player player, Actor a, Runnable talk) {
        if (a.at == null || "main".equals(a.at)) {
            return false;
        }
        String bed = a.at;
        LifePlan.Post here = a.npc.post(bed);
        LifePlan.Post main = a.npc.main();
        List<LifePlan.Point> pts = a.npc.way(bed, "main");
        if (here == null || !here.sleeps() || main == null || pts == null || pts.size() < 2) {
            return false;
        }
        List<Location> way = new ArrayList<>();
        double walked = 0.0;
        boolean room = false;
        search:
        for (int i = 1; i < pts.size(); i++) {
            LifePlan.Point p0 = pts.get(i - 1);
            LifePlan.Point p1 = pts.get(i);
            double seg = Math.hypot(p1.x() - p0.x(), p1.z() - p0.z());
            int n = Math.max(1, (int) Math.ceil(seg));
            for (int k = 1; k <= n; k++) {
                walked += seg / n;
                if (walked > WAKE_WALK) {
                    break search;
                }
                double t = k / (double) n;
                double x = p0.x() + (p1.x() - p0.x()) * t;
                double z = p0.z() + (p1.z() - p0.z()) * t;
                double y = k == n ? p1.y() : p0.y();
                int bx = (int) Math.floor(x);
                int bz = (int) Math.floor(z);
                int by = (int) Math.round(y + 0.49);
                if (roomAt(bx, by, bz)) {
                    way.add(new Location(world, bx + 0.5, y, bz + 0.5, a.pos.getYaw(), 0f));
                    room = true;
                    break search;
                }
            }
            way.add(loc(p1, 0f));
        }
        boolean toMain = !room && main.talk() && walked <= WAKE_WALK && way.size() == pts.size() - 1;
        if (!room && !toMain) {
            return false;
        }
        a.talkFor = player.getUniqueId();
        a.talkThen = talk;
        a.talkUntil = now + 3 * TALK_WAIT;
        a.at = null;
        List<int[]> doors = a.npc.doors(bed, "main");
        if (toMain) {
            a.going = "main";
            walk(a, way, doors, speed(true), () -> {
                arrived(a, "main");
                talkNow(a);
            });
            return true;
        }
        List<Location> back = new ArrayList<>();
        for (int i = way.size() - 2; i >= 0; i--) {
            back.add(way.get(i));
        }
        back.add(loc(here.at(), here.faces()));
        a.resumeTo = bed; // after the talk, back along the way to its bed
        a.resumeWay = back;
        a.resumeDoors = doors;
        walk(a, way, doors, speed(true), () -> talkNow(a));
        return true;
    }

    /** The talk field's room for one of the four facings at the cell (check.py stage_room, StageRoom). */
    private boolean roomAt(int x, int y, int z) {
        for (int[] f : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            if (StageRoom.fits(this::free, x, y, z, f[0], f[1])) {
                return true;
            }
        }
        return false;
    }

    /** On its post's own spot (a sitter: on its seat), not off it on a work's errand or beside a bed with no spot. */
    private static boolean onSpot(Actor a, LifePlan.Post p) {
        if (p.sleeps() && Math.hypot(p.at().x() - p.bed().x(), p.at().z() - p.bed().z()) < 0.8) {
            return false; // the plan has no spot of its own beside this bed: the blocks decide
        }
        LifePlan.Point at = p.sits() ? p.seat().point() : p.at();
        double dx = a.pos.getX() - at.x();
        double dz = a.pos.getZ() - at.z();
        return dx * dx + dz * dz <= 1.0 && Math.abs(a.pos.getY() - at.y()) <= 1.5;
    }

    /** Stops a walk where it is; a walk between posts goes on after the talk (from here, along the rest of its way). */
    private void pause(Actor a) {
        if (a.way == null) {
            return;
        }
        if (a.going != null && a.resumeTo == null) {
            List<Location> rest = new ArrayList<>();
            rest.add(a.pos.clone());
            rest.addAll(a.way.subList(Math.min(a.leg, a.way.size()), a.way.size()));
            a.resumeTo = a.going;
            a.resumeWay = rest;
            a.resumeDoors = a.doors;
            a.resumeDoorState = new HashMap<>(a.doorState);
        }
        a.way = null;
        a.arrive = null;
        a.going = null;
        a.gait = null;
        a.turnSteps = 0;
    }

    /** After a talk that stopped it: on along the way it was going (doors as it left them), or back to its post. */
    private void resume(Actor a) {
        String key = a.resumeTo;
        List<Location> way = a.resumeWay;
        List<int[]> doors = a.resumeDoors;
        Map<Long, Integer> left = a.resumeDoorState;
        a.resumeTo = null;
        a.resumeWay = null;
        a.resumeDoors = List.of();
        a.resumeDoorState = Map.of();
        if (key == null || way == null || way.isEmpty() || a.npc.post(key) == null) {
            return;
        }
        a.going = key;
        a.at = null;
        List<Location> rest = new ArrayList<>(way);
        squareOnto(a, rest, a.npc.post(key));
        walk(a, rest, doors, speed(false), () -> arrived(a, key));
        a.doorState.putAll(left); // the doors it opened before the talk it still shuts behind it
    }

    /** Turns to the player at once (body and head); a sleeper never turns in its bed. */
    void face(Actor a, Player player) {
        LivingNpcService living = plugin.getLivingNpcService();
        if (a.pos == null || player == null || living == null || a.asleep()) {
            return;
        }
        Location l = a.pos.clone();
        l.setYaw(yawTo(a.pos, player.getLocation().getX(), player.getLocation().getZ()));
        l.setPitch(0f);
        a.pos = l;
        a.turnSteps = 0;
        living.moveTo(a.id, l);
        turnToPlayer(a, true);
    }

    /** check.py's {@code free} on the live blocks (an unloaded chunk is never free). */
    boolean free(int x, int y, int z) {
        if (world == null || !world.isChunkLoaded(x >> 4, z >> 4)) {
            return false;
        }
        return StageRoom.open(world.getBlockAt(x, y, z).getType().getKey().getKey());
    }

    /** The cell its feet are in: one up where it stands on a slab or a stair (its feet inside that block's cell). */
    int feetCell(Location at) {
        int y = (int) Math.floor(at.getY() + 1.0E-3);
        return free(at.getBlockX(), y, at.getBlockZ()) ? y : y + 1;
    }

    /** A straight walk to the middle of cell (x, y, z) on the floor all the way (no wall, no drop): the way, or null. */
    private List<Location> straight(Actor a, int x, int y, int z) {
        Location from = a.pos;
        double tx = x + 0.5;
        double tz = z + 0.5;
        double dx = tx - from.getX();
        double dz = tz - from.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        double fy = from.getY();
        int n = Math.max(1, (int) Math.ceil(len / 0.4));
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            double ny = floorY(from.getX() + dx * t, from.getZ() + dz * t, fy);
            if (Double.isNaN(ny) || Math.abs(ny - fy) > 1.05) {
                return null;
            }
            fy = ny;
        }
        if (Math.abs(fy - y) > 1.0) {
            return null;
        }
        return List.of(new Location(world, tx, fy, tz, from.getYaw(), 0f));
    }

    /** At its post: it sits down or lies down when the post says so (again after a work, a talk, a wake). */
    void settle(Actor a) {
        LifePlan.Post p = a.post();
        if (p == null || a.walking() || a.event != null || a.locked || a.job != null) {
            return;
        }
        if (p.sleeps()) {
            if (!a.woken && !a.asleep()) {
                poses.lie(a, p);
            }
        } else if (p.sits() && a.pose != LifePoses.Pose.SIT) {
            poses.sit(a, p.seat());
        }
    }

    /**
     * Where a sitting, lying or riding NPC of the days is to the eye: its feet (a sleeper: the middle of its bed); null
     * while it stands (FancyNpcs' location is right then) or off the main thread.
     */
    public static Location presence(String npcId) {
        Actor a = actorOf(npcId);
        return a == null ? null : LifePoses.presence(a);
    }

    /** What its badge hangs over while it sits, lies or rides (lower over a sleeper's bed); null while it stands. */
    public static Location badgeFeet(String npcId) {
        Actor a = actorOf(npcId);
        return a == null || a.pose == LifePoses.Pose.STAND ? null : LifePoses.badgeFeet(a);
    }

    private static Actor actorOf(String npcId) {
        LifeDirector d = instance;
        if (d == null || npcId == null || !Bukkit.isPrimaryThread()) {
            return null;
        }
        return d.actors.get(npcId.toLowerCase(Locale.ROOT));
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
        List<Location> way = new ArrayList<>(backToPost(a, a.post()));
        for (int i = 1; i < pts.size(); i++) {
            way.add(loc(pts.get(i), 0f));
        }
        squareOnto(a, way, target);
        if (a.pose != LifePoses.Pose.STAND) {
            poses.rise(a); // up from its seat or its bed at the post's spot, then off
        }
        List<int[]> doors = a.npc.doors(a.at, key);
        a.going = key;
        a.at = null;
        a.woken = false;
        walk(a, way, doors, speed(hurry), () -> arrived(a, key));
        return true;
    }

    /** Any walk (a post walk, a work's walk to its stack, an event's few steps): a sitter or sleeper stands up first. */
    void walk(Actor a, List<Location> way, List<int[]> doors, double speed, Runnable arrive) {
        if (a.pose != LifePoses.Pose.STAND) {
            poses.rise(a);
        }
        a.way = way;
        a.leg = 0;
        a.speed = speed;
        a.arrive = arrive;
        a.doors = doors == null ? List.of() : doors;
        a.doorState.clear();
        a.turnSteps = 0;
        endPivot(a);
        double[][] pts = new double[way.size() + 1][];
        pts[0] = new double[] {a.pos.getX(), a.pos.getY(), a.pos.getZ()};
        for (int i = 0; i < way.size(); i++) {
            Location w = way.get(i);
            pts[i + 1] = new double[] {w.getX(), w.getY(), w.getZ()};
        }
        a.gait = new Gait(pts, speed, a.pos.getYaw());
        a.glance = 0f;
        turnToPlayer(a, false);
    }

    /**
     * The last step onto a post comes along the way the post faces (round islewalk): a walk that ends across it gets
     * a point a step behind the post, where the floor allows, so the walker steps onto its post facing its work with
     * its body square to it, as a person steps up to a bench. A sitter's or sleeper's post is left as it is.
     */
    private void squareOnto(Actor a, List<Location> way, LifePlan.Post target) {
        if (target == null || target.sits() || target.sleeps() || target.rides()) {
            return;
        }
        squareOnto(a, way, target.faces());
    }

    /** The last step of {@code way} comes along {@code facing} where the floor allows (a post, a work spot). */
    void squareOnto(Actor a, List<Location> way, float facing) {
        if (way.isEmpty()) {
            return;
        }
        Location end = way.get(way.size() - 1);
        Location before = way.size() >= 2 ? way.get(way.size() - 2) : a.pos;
        for (double back : new double[] {0.9, 0.6}) {
            double[] p = Gait.approach(new double[] {before.getX(), before.getY(), before.getZ()},
                    new double[] {end.getX(), end.getY(), end.getZ()}, facing, back, 35f);
            if (p == null) {
                return;
            }
            Location step = new Location(world, p[0], end.getY(), p[2], 0f, 0f);
            if (level(step, end) && level(before, step)) {
                way.add(way.size() - 1, step);
                return;
            }
        }
    }

    /**
     * The steps from where it stands back onto its post's spot when a work took it a few steps off (round islewalk:
     * the post's work way, walked back from its point nearest to the NPC; a talk or a restart stopped it there): empty
     * when it stands on its spot or its post has no work way (it never left the spot then).
     */
    List<Location> backToPost(Actor a, LifePlan.Post here) {
        if (here == null || a.pos == null || here.workWay().size() < 2) {
            return List.of();
        }
        List<LifePlan.Point> way = here.workWay();
        if (flat(a.pos, way.get(0)) < 0.36) {
            return List.of();
        }
        int near = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < way.size(); i++) {
            double dd = flat(a.pos, way.get(i));
            if (dd < best) {
                best = dd;
                near = i;
            }
        }
        if (best > 2.5 * 2.5) {
            return List.of(); // somewhere else altogether (a talk's few steps): the post walk takes it from there
        }
        List<Location> out = new ArrayList<>();
        for (int i = near; i >= 0; i--) {
            if (i == near && best < 0.04) {
                continue;
            }
            out.add(loc(way.get(i), 0f));
        }
        return out;
    }

    private static double flat(Location at, LifePlan.Point p) {
        double dx = at.getX() - p.x();
        double dz = at.getZ() - p.z();
        return dx * dx + dz * dz;
    }

    /** A straight line on the floor at one height from a to b (a body's footing all the way, no step up or down). */
    private boolean level(Location a, Location b) {
        if (world == null || a.getWorld() == null) {
            return false;
        }
        double dx = b.getX() - a.getX();
        double dz = b.getZ() - a.getZ();
        int n = Math.max(1, (int) Math.ceil(Math.hypot(dx, dz) / 0.3));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double fy = floorY(a.getX() + dx * t, a.getZ() + dz * t, b.getY());
            if (Double.isNaN(fy) || Math.abs(fy - b.getY()) > 0.55) {
                return false;
            }
        }
        return true;
    }

    /** Degrees off its way toward the nearest player in front of a walker within a few blocks (0: none). */
    private float glanceAt(Actor a) {
        Player best = null;
        double bestD = 7.0 * 7.0;
        for (Player p : a.pos.getWorld().getPlayers()) {
            double dd = p.getLocation().distanceSquared(a.pos);
            if (dd < bestD && dd > 0.5) {
                bestD = dd;
                best = p;
            }
        }
        if (best == null) {
            return 0f;
        }
        float off = wrap(yawTo(a.pos, best.getLocation().getX(), best.getLocation().getZ()) - a.pos.getYaw());
        return Math.abs(off) > 100f ? 0f : Math.max(-Gait.GLANCE_MAX, Math.min(Gait.GLANCE_MAX, off));
    }

    private void arrived(Actor a, String key) {
        LifePlan.Post p = a.npc.post(key);
        a.at = key;
        a.going = null;
        a.worksHere = 0;
        a.nextWork = now + 20 + ThreadLocalRandom.current().nextInt(60);
        if (p != null) {
            turn(a, p.faces(), 0f, 5);
        }
        turnToPlayer(a, true);
        settle(a);
    }

    /** At the spot with room: it turns to the player and the talk that waited for it opens (if the player is near). */
    private void talkNow(Actor a) {
        Player player = a.talkFor == null ? null : Bukkit.getPlayer(a.talkFor);
        Runnable then = a.talkThen;
        a.talkFor = null;
        a.talkThen = null;
        if (player != null && player.isOnline() && player.getWorld().equals(world) && then != null
                && player.getLocation().distanceSquared(a.pos) <= 16 * 16) {
            face(a, player);
            then.run();
        }
    }

    /** Puts it on a post at once (nobody sees it go). */
    void place(LivingNpcService living, Actor a, String key) {
        LifePlan.Post p = a.npc.post(key);
        if (p == null) {
            return;
        }
        poses.release(a);
        closeDoors(a);
        closeStoppedDoors(a);
        a.way = null;
        a.arrive = null;
        a.going = null;
        a.resumeTo = null;
        a.resumeWay = null;
        a.resumeDoorState = Map.of();
        a.at = key;
        a.worksHere = 0;
        a.turnSteps = 0;
        a.pos = loc(p.at(), p.faces());
        living.moveTo(a.id, a.pos);
        living.followName(a.id, a.pos);
        settle(a);
    }

    private void move(LivingNpcService living, Actor a) {
        if (a.locked || a.pos == null) {
            return;
        }
        if (a.way == null && a.at != null && a.event == null && (a.riding() || !a.frozen)) {
            LifePlan.Post p = a.post();
            if (p != null && p.rides()) {
                poses.ride(a, p); // in the scene's seat while it is out (a talk does not stop the boat)
                if (a.riding()) {
                    return;
                }
            }
        }
        if (a.frozen) {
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
            Location shown = look;
            if (a.anchor != null) {
                // the pivot: the feet half a step back along the new facing and in again (the client turns the body)
                double share = Gait.PIVOT * Gait.pivot(a.turnStep / (double) a.turnSteps);
                double r = Math.toRadians(a.toYaw);
                shown = look.clone().add(-Math.sin(r) * share, 0.0, Math.cos(r) * share);
            }
            living.moveTo(a.id, shown);
            if (a.turnStep >= a.turnSteps) {
                a.turnSteps = 0;
                endPivot(a);
            }
        }
    }

    private void step(LivingNpcService living, Actor a) {
        if (a.gait == null || a.leg >= a.way.size()) {
            finish(a);
            return;
        }
        // round islewalk: even steps (Gait): a steady pace over the corners, eased at the start and the stop, the head
        // into the turn and toward a player it passes; the client swings the limbs by it
        double[] g = a.gait.step((int) PERIOD, a.glance);
        a.leg = Math.min(a.way.size() - 1, a.gait.leg());
        Location next = new Location(world, g[0], a.pos.getY(), g[2], (float) g[3], 0f);
        double fy = floorY(next.getX(), next.getZ(), a.pos.getY());
        next.setY(Double.isNaN(fy) ? g[1] : fy);
        a.pos = next;
        living.moveTo(a.id, next);
        living.followName(a.id, next);
        doors(a);
        if (a.gait.done()) {
            a.leg = a.way.size();
            finish(a);
        }
    }

    private void finish(Actor a) {
        Runnable then = a.arrive;
        a.way = null;
        a.arrive = null;
        a.gait = null;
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

    /**
     * Shuts what it opened on a walk a talk stopped (it goes elsewhere, or it is let go): the walk on after the talk
     * shuts them itself otherwise.
     */
    void closeStoppedDoors(Actor a) {
        if (a.resumeDoors.isEmpty() || a.resumeDoorState.isEmpty()) {
            return;
        }
        List<int[]> doors = a.doors;
        Map<Long, Integer> state = new HashMap<>(a.doorState);
        a.doors = a.resumeDoors;
        a.doorState.clear();
        a.doorState.putAll(a.resumeDoorState);
        closeDoors(a);
        a.resumeDoorState = Map.of();
        a.doors = doors;
        a.doorState.clear();
        a.doorState.putAll(state);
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
        endPivot(a);
        a.fromYaw = a.pos.getYaw();
        a.fromPitch = a.pos.getPitch();
        a.toYaw = yaw;
        a.toPitch = Math.max(-60f, Math.min(60f, pitch));
        a.turnStep = 0;
        a.turnSteps = Math.max(1, steps);
        if (Math.abs(wrap(yaw - a.fromYaw)) > Gait.PIVOT_ABOVE && a.way == null && a.pose == LifePoses.Pose.STAND) {
            // round islewalk: a wide turn on the spot is made as people make it, with a little shuffle of the feet;
            // a head alone turned that far leaves the body fifty degrees behind it on the client
            a.anchor = a.pos.clone();
            a.turnSteps = Gait.pivotSteps(a.turnSteps);
        }
    }

    /** The pivot is over: the NPC stands on its spot again. */
    private void endPivot(Actor a) {
        if (a.anchor == null) {
            return;
        }
        a.anchor = null;
        LivingNpcService living = plugin.getLivingNpcService();
        if (living != null && a.pos != null) {
            living.moveTo(a.id, a.pos);
        }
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
        // round islewalk (Robb, 2026-12-18: "geb denen passende tools. keine pickaxe oder so."): the plan may name what
        // a quest NPC holds between works (life.py REST_HAND) where its profile's item is no tool of its trade
        ItemStack own = a.npc.hand() == null ? null : item(a.npc.hand());
        if (own != null) {
            return own;
        }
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

    /** "12 walking, 3 at work, 2 sitting, 1 asleep" for /questnpc and the log. */
    public String status() {
        int walking = 0;
        int working = 0;
        int sitting = 0;
        int asleep = 0;
        int riding = 0;
        for (Actor a : actors.values()) {
            if (a.walking()) {
                walking++;
            } else if (a.job != null) {
                working++;
            }
            sitting += a.pose == LifePoses.Pose.SIT ? 1 : 0;
            asleep += a.asleep() ? 1 : 0;
            riding += a.riding() ? 1 : 0;
        }
        if (task == null) {
            return "off (npc-life.routines: false)";
        }
        return actors.size() + " NPCs on their day, " + walking + " walking, " + working + " at work, " + sitting
                + " sitting, " + asleep + " asleep, " + riding + " riding"
                + (leftAlone.isEmpty() ? "" : "; placed by hand, left alone: " + String.join(", ", new java.util.TreeSet<>(leftAlone)))
                + (proofOk == null ? " (waiting for the world)" : proofOk ? "" : " (plan not for this island)");
    }
}
