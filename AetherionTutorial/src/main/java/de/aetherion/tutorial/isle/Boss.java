package de.aetherion.tutorial.isle;

import de.aetherion.core.api.HudStage;

import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.combat.BossTells;
import de.aetherion.bossengine.combat.Parries;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.core.api.Vfx;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.Txt;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.util.Ticks;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Old Clanger: the hermit crab who wears the harbour bell. The last lesson, and the first boss.
 *
 * <p>He fights in the language Hilde's golem taught a minute ago: a yellow "!" is a claw jab (parry it and he lands
 * on his back), a red "!!" is the bell coming down (roll through it and he sits there dizzy). Every hit on him rings.
 *
 * <p>The fight is the test of the drill, one lesson per third of his health (Robb, 2026-11-28: more of a test,
 * not hard). First he only jabs: the way in is a parry. Then the bell comes in, but only as one attack of three
 * (bell, claw, claw), and in the last third claw, claw, bell. Round 5 (2026-12-02, Robb: "viel zu hektisch ...
 * die meiste Zeit springt sie einfach nur hoch"; the line under the crosshair switched every second and a half):
 * he is slow and readable now. Every attack winds up for well over two seconds, the bell marks its spot early and
 * stays there, an opening lasts five seconds, and the one line under the crosshair ({@link #prompt}) changes only
 * when something happened and otherwise stays three seconds at least. No chat, no second line at the bottom.
 * While he is up the bell takes nearly all of a blow, and his health stops at the end
 * of each third until he has shut himself in and come out again, so nobody gets past a lesson without doing it
 * once. Nobody loses to him either: knock a player down and he waits, bell shut, until they are on their feet
 * again; whoever keeps missing a move gets more time for it, and after a few misses he tires and leaves an
 * opening anyway. Beaten, he gives the bell back and walks it home.
 *
 * <p>The fight is one player's own. His body is shown to that player only, other players are hidden from them
 * while it lasts, and his hits go through {@link BossHits}, so parry and roll work exactly as on any boss.
 */
final class Boss implements Listener {

    private static final double MAX_HP = 240.0;
    /** His health at the end of the first and of the second third (see {@link Fight#floor}). */
    private static final double[] FLOOR = {MAX_HP * 0.60, MAX_HP * 0.25, 0.0};
    /**
     * How much of a third one opening can take (the rest of it waits for the next opening): the claw's third and
     * the bell's third need two openings each, so each lesson is done twice; the last third can go in one.
     */
    private static final double[] OPENING_SHARE = {0.55, 0.55, 1.0};
    /** Damage taken while he is open (on his back or dizzy): a little more than the blow, any sword gets through. */
    private static final double OPEN = 1.6;
    /** Ticks a line under the crosshair stays at least before a calm change may replace it. */
    private static final int HOLD = 60;
    /** Ticks a slam follows the player before its spot is set (then the ring stays where it is). */
    private static final int SLAM_FOLLOW = 22;
    /** Misses in one third after which a failed move still leaves a short opening. */
    private static final int TIRED_AFTER = 4;
    /** While he is up, the bell takes almost all of a blow: only on his back or dizzy is he really open. */
    private static final double GUARDED = 0.10;
    private static final double WAKE_RANGE = 8.5;
    private static final double JAB_REACH = 4.5;
    private static final double SLAM_RADIUS = 4.7;
    private static final double ROAM = 7.0;
    private static final TextColor YELLOW = TextColor.color(0xFFD24A);
    private static final TextColor RED = TextColor.color(0xFF5A4A);
    private static final TextColor NOW_GREEN = TextColor.color(0x3DFF7A);
    private static final Particle.DustOptions SLAM_RED = new Particle.DustOptions(Color.fromRGB(0xFF5A4A), 1.5f);
    private static final Particle.DustOptions SLAM_WHITE = new Particle.DustOptions(Color.fromRGB(0xFFFFFF), 1.5f);
    private static final Particle.DustOptions SPARK = new Particle.DustOptions(Color.fromRGB(0xFFD86A), 1.1f);
    private static final Color C_RED = Color.fromRGB(0xFF5A4A);
    private static final Color C_WHITE = Color.fromRGB(0xFFFFFF);
    private static final Color C_GOLD = Color.fromRGB(0xFFD86A);
    private static final Color C_SAND = Color.fromRGB(0xE6D7A8);
    private static final Key COMBAT_FONT = Key.key("aetherion", "combat");

    private enum Mode { ASLEEP, EMERGE, WAKING, IDLE, JAB_WINDUP, JAB_RECOVER, SLAM_UP, SLAM_DOWN, DIZZY, REELING, GLOAT, SHIFT, BREATHER, YIELD, GONE }

    private enum Move { JAB, SLAM }

    /**
     * What he does in each third: the claw; the bell once to meet it, then claw, claw, bell; the last third claw,
     * claw, bell. The bell is never more than one attack in three.
     */
    private static final Move[][] PATTERN = {
            {Move.JAB},
            {Move.SLAM, Move.JAB, Move.JAB},
            {Move.JAB, Move.JAB, Move.SLAM}
    };

    /** The one line under the crosshair. */
    private enum Line { NEXT_JAB, NEXT_SLAM, APPROACH, PARRIED, ROLLED, DODGED, TIRED, MISS_JAB, MISS_SLAM, SHIFT, BREATHER }

    private final class Fight {
        final Player player;
        final Session session;
        final ClangerRig rig;
        final ClangerRig.Pose pose = new ClangerRig.Pose();
        final Set<UUID> hidden = new HashSet<>();
        /** The other players' pets in the arena, hidden from this player like their owners. */
        final Set<org.bukkit.entity.Entity> hiddenPets = new HashSet<>();
        IronGolem body;
        BossBar bar;
        TextDisplay tell;
        boolean tellRoll;
        boolean tellPop;
        float tellSize;
        Mode mode = Mode.ASLEEP;
        int t;
        int length;
        int rest;
        int moves;
        int kite;
        int mercy;
        int age;
        double hp;
        double slamX;
        double slamZ;
        long downedTick = -1L;
        boolean taughtParry;
        boolean taughtRoll;
        int blunted;
        /** Which third of the fight he is in (0 the claw, 1 the bell, 2 both). */
        int stage;
        /** Moves the player missed in this third. */
        int fumbles;
        int parries;
        int rolls;
        int finishers;
        /** The line under the crosshair and since when it stands there (age ticks). */
        Line line;
        int lineSince;
        /** What the current opening is called (parried, rolled through, ...). */
        Line openLine = Line.PARRIED;
        /** His health cannot fall below this during the current opening (see {@link #OPENING_SHARE}). */
        double openFloor;
        /** The jab that just landed was a miss (the recover shows how it is done). */
        boolean missed;
        /** Blows the bell took in this third (the first one says why). */
        boolean bluntedThisThird;

        Fight(Player player, Session session, Location anchor) {
            this.player = player;
            this.session = session;
            this.rig = new ClangerRig(plugin, player, anchor);
        }

        int phase() {
            return stage;
        }

        /** His health cannot fall below this in the third he is in: the next one begins there. */
        double floor() {
            return FLOOR[Math.max(0, Math.min(2, stage))];
        }

        void mode(Mode next, int ticks) {
            mode = next;
            t = 0;
            length = ticks;
        }
    }

    private final TutorialPlugin plugin;
    private final Isle isle;
    private final Map<UUID, Fight> fights = new HashMap<>();
    private final char perilGlyph;
    private final char finisherGlyph;

    Boss(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
        this.perilGlyph = glyph("PERIL");
        this.finisherGlyph = glyph("FINISHER");
        sweep();
    }

    /** The screen glyphs of the combat kit (the red peril mark, the finisher slash) as BossEngine draws them. */
    private static char glyph(String name) {
        try {
            java.lang.reflect.Field field = BossTells.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.getChar(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            return 0;
        }
    }

    /** Leftovers of a crash or a reload: nothing of him may stand around ownerless. */
    private void sweep() {
        for (Entity entity : isle.world().getEntities()) {
            if (ClangerRig.ours(entity)) {
                entity.remove();
            }
        }
    }

    // ------------------------------------------------------------------ in and out

    boolean fighting(Player player) {
        Fight fight = player == null ? null : fights.get(player.getUniqueId());
        return fight != null && fight.mode != Mode.ASLEEP && fight.mode != Mode.GONE && fight.mode != Mode.YIELD;
    }

    /** He is on the Flat for this player (asleep, fighting or giving up). */
    boolean has(Player player) {
        return player != null && fights.containsKey(player.getUniqueId());
    }

    /** The combat kit saw three full swings in a row land on him. */
    void finisher(Player player) {
        Fight f = player == null ? null : fights.get(player.getUniqueId());
        if (f == null || !fighting(player)) {
            return;
        }
        f.finishers++;
        if (open(f)) {
            Location at = spot(f).add(0, 1.6, 0);
            player.playSound(at, Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 2.2f, 1.6f);
            f.pose.ring = 1.0;
            if (Vfx.active()) {
                Vfx.only(player, () -> {
                    Vfx.burst(at, C_GOLD, 2.6, 10);
                    Vfx.ring(spot(f).add(0, 0.1, 0), C_GOLD, 3.2, 12);
                });
            }
            Txt.actionBar(player, Txt.t(player, "§6§lFULL SWINGS §7· three in a row: that is how it is done",
                    "§6§lVOLLE SCHLÄGE §7· drei am Stück: So macht man das"));
        }
    }

    /** The player stepped onto the Flat: the bell lies there, asleep, until they come close. */
    void begin(Player player, Session session) {
        if (fights.containsKey(player.getUniqueId())) {
            return;
        }
        Location centre = isle.marks().at(isle.world(), "clanger");
        if (centre == null) {
            plugin.getLogger().warning("The island has no spot 'clanger': the boss is skipped.");
            isle.director().bossDone(player, session);
            return;
        }
        Fight fight;
        try {
            fight = new Fight(player, session, centre);
            fight.pose.x = centre.getX();
            fight.pose.y = centre.getY();
            fight.pose.z = centre.getZ();
            fight.pose.yaw = yawTo(centre, player.getLocation());
            fight.pose.tuck = 1.0;
            // he lies under the sand, not on it (Robb 2026-12-06: "aktuell popt sie einfach her"): he digs out
            // when the player comes close
            fight.pose.lift = BURIED;
            fight.hp = session.bossHp > 0.0 ? Math.min(MAX_HP, session.bossHp) : MAX_HP;
            // bruises from an earlier try: he picks the fight up in the third they left him in
            fight.stage = fight.hp > FLOOR[0] ? 0 : fight.hp > FLOOR[1] ? 1 : 2;
            fight.body = hitbox(fight, centre);
        } catch (LinkageError | RuntimeException ex) {
            plugin.getLogger().warning("Old Clanger could not be put up (" + ex + "): the boss is skipped.");
            isle.director().bossDone(player, session);
            return;
        }
        if (fight.body == null) {
            fight.rig.remove();
            plugin.getLogger().warning("Old Clanger's body was refused by another plugin: the boss is skipped.");
            isle.director().bossDone(player, session);
            return;
        }
        fights.put(player.getUniqueId(), fight);
        fight.rig.pose(fight.pose, 0);
    }

    /**
     * What a sword actually hits: an unseen, unmoving iron golem scaled to the bell's width. A golem and not a
     * monster on purpose: Items clears every hostile mob that stands around outside a combat zone, and a server set
     * to peaceful removes them too.
     */
    private IronGolem hitbox(Fight fight, Location at) {
        World world = at.getWorld();
        IronGolem golem = world.spawn(at, IronGolem.class, g -> {
            g.setAI(false);
            g.setSilent(true);
            g.setInvisible(true);
            g.setPersistent(false);
            g.setRemoveWhenFarAway(false);
            g.setCollidable(false);
            g.setGravity(false);
            g.setPlayerCreated(true);
            g.setVisibleByDefault(false);
            g.setCanPickupItems(false);
            g.addScoreboardTag(ClangerRig.TAG);
            // Items dresses every wild mob (makes it visible, hangs a health label over it); "NPC" opts out
            g.addScoreboardTag("NPC");
            AttributeInstance scale = g.getAttribute(Attribute.GENERIC_SCALE);
            if (scale != null) {
                scale.setBaseValue(1.75);
            }
            AttributeInstance health = g.getAttribute(Attribute.GENERIC_MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(1000.0);
            }
            AttributeInstance knock = g.getAttribute(Attribute.GENERIC_KNOCKBACK_RESISTANCE);
            if (knock != null) {
                knock.setBaseValue(1.0);
            }
        });
        if (!golem.isValid()) {
            golem.remove();
            return null;
        }
        golem.setHealth(1000.0);
        fight.player.showEntity(plugin, golem);
        return golem;
    }

    /** Staff and test rigs: he gives up now (to look at the ending without fighting for it). */
    boolean concede(Player player) {
        Fight fight = fights.get(player.getUniqueId());
        if (fight == null || fight.mode == Mode.YIELD || fight.mode == Mode.GONE) {
            return false;
        }
        if (fight.mode == Mode.ASLEEP || fight.mode == Mode.EMERGE) {
            fight.pose.tuck = 0.0;
            fight.pose.lift = 0.0;
        }
        fight.hp = 0.0;
        giveUp(fight);
        return true;
    }

    /** The player is leaving (quit) or was moved on by staff: everything of the fight goes, his health is kept. */
    void abort(Player player) {
        Fight fight = fights.remove(player.getUniqueId());
        if (fight == null) {
            return;
        }
        if (fight.mode != Mode.YIELD && fight.mode != Mode.GONE && fight.mode != Mode.ASLEEP) {
            fight.session.bossHp = fight.hp;
        }
        end(fight);
    }

    private void end(Fight fight) {
        clearTell(fight);
        fight.rig.remove();
        if (fight.body != null && fight.body.isValid()) {
            fight.body.remove();
        }
        if (fight.bar != null) {
            de.aetherion.core.api.HudTop.hideAll(fight.bar);
            fight.bar = null;
        }
        for (UUID id : fight.hidden) {
            Player other = Bukkit.getPlayer(id);
            if (other != null && fight.player.isOnline()) {
                fight.player.showPlayer(plugin, other);
            }
        }
        fight.hidden.clear();
        for (org.bukkit.entity.Entity pet : fight.hiddenPets) {
            if (pet.isValid() && fight.player.isOnline()) {
                fight.player.showEntity(plugin, pet);
            }
        }
        fight.hiddenPets.clear();
        try {
            de.aetherion.core.api.SoundVeil.lift(fight.player.getUniqueId());
        } catch (LinkageError older) {
            // an older Core: there was no veil
        }
    }

    void shutdown() {
        for (Fight fight : new ArrayList<>(fights.values())) {
            end(fight);
        }
        fights.clear();
    }

    /**
     * It would have been the end of the player. On the Flat it is a pause: he shuts himself in the bell and waits
     * until they are on their feet again, and he is a little slower afterwards.
     */
    void breather(Player player) {
        Fight fight = fights.get(player.getUniqueId());
        IsleRules.heal(player);
        player.setFireTicks(0);
        if (fight == null) {
            return;
        }
        fight.downedTick = Bukkit.getCurrentTick();
        fight.mercy = Math.min(3, fight.mercy + 1);
        clearTell(fight);
        fight.mode(Mode.BREATHER, 90);
        de.aetherion.tutorial.TutorialStore.Entry entry = plugin.store().get(player.getUniqueId());
        entry.deaths++;
        plugin.store().save(player.getUniqueId(), entry);
        player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 0.8f, 0.6f);
        Guide.toast(player, Txt.t(player, "Catch your breath", "Atme durch"),
                Txt.t(player, "§7He waits in his bell. Nobody loses on Morningbell.", "§7Er wartet in seiner Glocke. Auf Morningbell verliert niemand."),
                Txt.plainKeys(player, Txt.t(player, "Yellow ! = {swap}   ·   Red !! = {sneak} + {jump}", "Gelbes ! = {swap}   ·   Rotes !! = {sneak} + {jump}")));
    }

    // ------------------------------------------------------------------ every tick

    void tick() {
        if (fights.isEmpty()) {
            return;
        }
        for (Fight fight : new ArrayList<>(fights.values())) {
            try {
                tick(fight);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Old Clanger tripped; the fight ends", ex);
                fights.remove(fight.player.getUniqueId());
                end(fight);
                if (fight.player.isOnline()) {
                    isle.director().bossDone(fight.player, fight.session);
                }
            }
        }
    }

    private void tick(Fight f) {
        Player p = f.player;
        Location centre = isle.marks().at(isle.world(), "clanger");
        if (!p.isOnline() || p.getWorld() != isle.world() || centre == null || !f.rig.valid()) {
            abort(p);
            return;
        }
        double arena = isle.marks().radius("arena", 13.0);
        Location at = p.getLocation();
        double fromCentre = Math.hypot(at.getX() - centre.getX(), at.getZ() - centre.getZ());
        if (fromCentre > arena + 10.0 && f.mode != Mode.YIELD && f.mode != Mode.GONE) {
            // walked off the Flat: he goes back to sleep where he stands, his bruises stay
            abort(p);
            isle.director().retreat(p, f.session);
            return;
        }
        f.age++;
        f.t++;
        if (f.age % 20 == 1) {
            hideOthers(f, centre, arena);
        }
        if (f.age % 4 == 1) {
            // what the others do there is not heard either (Robb 2026-12-06: he heard Vlad's fight beside his own)
            try {
                de.aetherion.core.api.SoundVeil.veil(p, f.hidden, spot(f));
            } catch (LinkageError older) {
                // an older Core: they are only out of sight
            }
        }
        ClangerRig.Pose pose = f.pose;
        pose.ring = Math.max(0.0, pose.ring - 0.25);
        double dx = at.getX() - pose.x;
        double dz = at.getZ() - pose.z;
        double dist = Math.hypot(dx, dz);
        float toPlayer = (float) Math.toDegrees(Math.atan2(-dx, dz));
        pose.glance = Math.max(-1.0, Math.min(1.0, -angle(toPlayer - pose.yaw) / 50.0));

        switch (f.mode) {
            case ASLEEP -> asleep(f, dist);
            case EMERGE -> emerge(f);
            case WAKING -> waking(f);
            case IDLE -> idle(f, centre, dist, toPlayer);
            case JAB_WINDUP -> jabWindup(f, dist, toPlayer);
            case JAB_RECOVER -> jabRecover(f);
            case SLAM_UP -> slamUp(f, centre);
            case SLAM_DOWN -> slamDown(f);
            case DIZZY -> dizzy(f);
            case REELING -> reeling(f);
            case GLOAT -> gloating(f);
            case SHIFT -> shifting(f);
            case BREATHER -> resting(f);
            case YIELD -> walkHome(f, centre);
            default -> {
            }
        }
        if (f.mode == Mode.GONE) {
            return;
        }
        if (f.body == null || !f.body.isValid()) {
            // something took his body away (a cleanup of another plugin): he gets a new one, the fight goes on
            f.body = hitbox(f, new Location(isle.world(), pose.x, pose.y + pose.lift, pose.z));
            if (f.body == null && f.age % 100 == 0) {
                plugin.getLogger().warning("Old Clanger has no body to hit for " + p.getName() + " (spawn refused).");
            }
        }
        if (f.body != null && f.body.isValid()) {
            Location hit = new Location(isle.world(), pose.x, pose.y + pose.lift, pose.z);
            if (f.body.getLocation().distanceSquared(hit) > 0.0004) {
                f.body.teleport(hit);
            }
            // asleep he can be knocked on (that wakes him); in the air, shut in or giving up nothing reaches him
            boolean open = f.mode == Mode.ASLEEP || f.mode == Mode.IDLE || f.mode == Mode.JAB_WINDUP
                    || f.mode == Mode.JAB_RECOVER || f.mode == Mode.DIZZY || f.mode == Mode.REELING
                    || f.mode == Mode.GLOAT;
            if (f.body.isInvulnerable() == open) {
                f.body.setInvulnerable(!open);
            }
            if (f.body.getHealth() < 900.0) {
                f.body.setHealth(1000.0);
            }
        }
        if (f.tell != null && f.tell.isValid()) {
            TellSpot spot = tellSpot(f, f.tellRoll);
            if (f.tell.getLocation().distanceSquared(spot.at()) > 0.01) {
                f.tell.teleport(spot.at());
            }
            float size = spot.scale() * (f.tellPop ? 1.24f : 1.0f);
            if (Math.abs(size - f.tellSize) > 0.04f) {
                f.tellSize = size;
                f.tell.setTransformation(scale(size));
            }
        }
        f.rig.pose(pose, 2);
        if (f.bar != null) {
            f.bar.progress((float) Math.max(0.0, Math.min(1.0, f.hp / MAX_HP)));
        }
        if (f.age % 4 == 0) {
            prompt(f, dist);
        }
    }

    /**
     * What to do right now, under the crosshair, in one line (round 5): the move the next attack asks for, from the
     * moment he gets ready until it lands (the mark turning white is shown by the bar going hot, not by new words);
     * "hit him" while he is open, with the time left as the bar; what went wrong after a miss. A line that came
     * from something happening (an opening, a miss, a new third) shows at once; any other change waits until the
     * line has stood {@link #HOLD} ticks, so nothing flickers.
     */
    private void prompt(Fight f, double dist) {
        Player p = f.player;
        Line wanted = wantedLine(f);
        if (wanted == null) {
            return;
        }
        if (wanted != f.line) {
            boolean event = f.mode != Mode.IDLE || f.line == null;
            if (event || f.age - f.lineSince >= HOLD) {
                f.line = wanted;
                f.lineSince = f.age;
            }
        }
        int left = Math.max(0, f.length - f.t);
        double fill = -1.0;
        de.aetherion.core.api.HudFocus.Tint tint = de.aetherion.core.api.HudFocus.Tint.CALM;
        Line line = f.line;
        if (line == Line.NEXT_JAB && f.mode == Mode.JAB_WINDUP) {
            fill = 1.0 - left / (double) Math.max(1, f.length);
            tint = left <= 7 ? de.aetherion.core.api.HudFocus.Tint.HOT : de.aetherion.core.api.HudFocus.Tint.READY;
        } else if (line == Line.NEXT_SLAM && (f.mode == Mode.SLAM_UP || f.mode == Mode.SLAM_DOWN)) {
            fill = f.mode == Mode.SLAM_DOWN ? 1.0 : 1.0 - left / (double) Math.max(1, f.length);
            tint = left <= 10 || f.mode == Mode.SLAM_DOWN ? de.aetherion.core.api.HudFocus.Tint.HOT
                    : de.aetherion.core.api.HudFocus.Tint.WARN;
        } else if (open(f) && (line == Line.PARRIED || line == Line.ROLLED || line == Line.DODGED || line == Line.TIRED)) {
            fill = left / (double) Math.max(1, f.length);
            tint = de.aetherion.core.api.HudFocus.Tint.GOOD;
        } else if (line == Line.NEXT_JAB || line == Line.NEXT_SLAM) {
            tint = line == Line.NEXT_SLAM ? de.aetherion.core.api.HudFocus.Tint.WARN : de.aetherion.core.api.HudFocus.Tint.READY;
        }
        try {
            de.aetherion.core.api.HudFocus.Focus focus = de.aetherion.core.api.HudFocus.Focus.bar("morningbell-boss",
                    BarChrome.Icon.WARN, Txt.plainKeys(p, text(p, f, line)), fill, tint);
            de.aetherion.core.api.HudFocus.show(p, focus, 12);
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core without the focus element: the boss bar at the top names the lesson
        }
    }

    /** The line the moment asks for, or null when nothing is to be shown. */
    private Line wantedLine(Fight f) {
        return switch (f.mode) {
            case JAB_WINDUP -> Line.NEXT_JAB;
            case SLAM_UP, SLAM_DOWN -> Line.NEXT_SLAM;
            case REELING, DIZZY -> f.openLine;
            case JAB_RECOVER -> f.missed ? Line.MISS_JAB : f.line;
            case GLOAT -> Line.MISS_SLAM;
            case SHIFT -> Line.SHIFT;
            case BREATHER -> Line.BREATHER;
            case IDLE -> {
                if (f.stage == 0 && f.kite > 40) {
                    yield Line.APPROACH;
                }
                yield nextMove(f) == Move.SLAM ? Line.NEXT_SLAM : Line.NEXT_JAB;
            }
            default -> null;
        };
    }

    private static Move nextMove(Fight f) {
        Move[] pattern = PATTERN[Math.max(0, Math.min(2, f.stage))];
        return pattern[f.moves % pattern.length];
    }

    private static String text(Player p, Fight f, Line line) {
        return switch (line) {
            case NEXT_JAB -> Txt.t(p, "§eYellow !§7: press §f{swap} §7when it turns §agreen",
                    "§eGelbes !§7: drück §f{swap}§7, wenn es §agrün §7wird");
            case NEXT_SLAM -> Txt.t(p, "§cRed !!§7: hold §f{sneak}§7, press §f{jump} §7when it turns §agreen",
                    "§cRotes !!§7: §f{sneak} §7halten, §f{jump} §7drücken, wenn es §agrün §7wird");
            case APPROACH -> Txt.t(p, "§7Step up to him and let him jab at you", "§7Geh an ihn ran und lass ihn zustoßen");
            case PARRIED -> Txt.t(p, "§6Parried! §aHe is on his back: hit him, full swings",
                    "§6Pariert! §aEr liegt auf dem Rücken: draufhauen, volle Schläge");
            case ROLLED -> Txt.t(p, "§6Rolled through! §aHe is dizzy: hit him, full swings",
                    "§6Durchgerollt! §aIhm ist schwindlig: draufhauen, volle Schläge");
            case DODGED -> Txt.t(p, "§aHe missed: hit him! §7Rolling through stuns him longer",
                    "§aDaneben: draufhauen! §7Hindurchrollen betäubt ihn länger");
            case TIRED -> Txt.t(p, "§aHe is out of breath: hit him now", "§aEr ist außer Atem: jetzt draufhauen");
            case MISS_JAB -> Txt.t(p, "§7Too early or too late: §fwait for green§7, then §f{swap}",
                    "§7Zu früh oder zu spät: §fwarte auf Grün§7, dann §f{swap}");
            case MISS_SLAM -> Txt.t(p, "§7The bell caught you. Next time: §f{sneak} §7+ §f{jump} §7on the §agreen",
                    "§7Die Glocke hat dich erwischt. Nächstes Mal: §f{sneak} §7+ §f{jump} §7bei §aGrün");
            case SHIFT -> f.stage == 1
                    ? Txt.t(p, "§7New: he jumps with the bell. §cRed !!§7 = §f{sneak} §7+ §f{jump}",
                    "§7Neu: Er springt mit der Glocke. §cRotes !!§7 = §f{sneak} §7+ §f{jump}")
                    : Txt.t(p, "§7Last part: claw and bell, just as before", "§7Letzter Teil: Schere und Glocke, wie eben");
            case BREATHER -> Txt.t(p, "§7Catch your breath. He waits in his bell", "§7Atme durch. Er wartet in seiner Glocke");
        };
    }

    private void hideOthers(Fight f, Location centre, double arena) {
        double reach = (arena + 14.0) * (arena + 14.0);
        for (Player other : isle.world().getPlayers()) {
            if (other == f.player || f.hidden.contains(other.getUniqueId())) {
                continue;
            }
            if (other.getLocation().distanceSquared(centre) <= reach) {
                f.player.hidePlayer(plugin, other);
                f.hidden.add(other.getUniqueId());
            }
        }
        if (f.hidden.isEmpty()) {
            return;
        }
        // their pets go with them (Robb 2026-12-06: alone in the arena, nobody else seen or heard). A pet is
        // theirs when it is nearer to one of them than to this player and not right at this player's side.
        Location mine = f.player.getLocation();
        for (org.bukkit.entity.Entity e : centre.getWorld().getNearbyEntities(centre, arena + 14.0, 24.0, arena + 14.0)) {
            if (e instanceof Player || f.hiddenPets.contains(e)
                    || !e.getPersistentDataContainer().has(de.aetherion.core.AetherKeys.PET_ENTITY)) {
                continue;
            }
            Location at = e.getLocation();
            double toMe = at.distanceSquared(mine);
            if (toMe < 36.0) {
                continue;
            }
            for (UUID id : f.hidden) {
                Player other = Bukkit.getPlayer(id);
                if (other != null && other.getWorld() == at.getWorld() && other.getLocation().distanceSquared(at) < toMe) {
                    f.player.hideEntity(plugin, e);
                    f.hiddenPets.add(e);
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------ the bell on the sand

    /** How deep he lies under the sand before he digs out, blocks (all of him under the surface). */
    private static final double BURIED = -2.9;
    private static final int EMERGE_TICKS = 36;
    private static final int EMERGE_UP = 26;

    private void asleep(Fight f, double dist) {
        ClangerRig.Pose pose = f.pose;
        pose.tuck = 1.0;
        if (pose.lift < 0.0) {
            // under the sand: now and then the sand stirs over him and something rings down there
            if (f.age % 50 == 25) {
                Location ground = spot(f).add(0, 0.15, 0);
                f.player.playSound(ground, Sound.BLOCK_SAND_STEP, SoundCategory.HOSTILE, 0.8f, 0.6f);
                f.player.playSound(ground, Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 0.12f, 0.5f);
                if (Vfx.active()) {
                    Vfx.only(f.player, () -> Vfx.burst(ground, C_SAND, 1.1, 8));
                }
            }
            if (dist < WAKE_RANGE + 2.0) {
                f.mode(Mode.EMERGE, EMERGE_TICKS);
            }
            return;
        }
        pose.lift = 0.0;
        // a bell does not snore. This one does.
        pose.wobble = Math.sin(f.age / 14.0) * 1.2;
        if (f.age % 60 == 30) {
            f.player.playSound(spot(f), Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 0.25f, 1.6f);
        }
        if (dist < WAKE_RANGE) {
            wake(f);
        }
    }

    /**
     * He digs out: the sand trembles and sprays, the bell rises out of it rocking, and with a clang he sits on the
     * Flat. Then he wakes as before (eyes, claws, his name).
     */
    private void emerge(Fight f) {
        ClangerRig.Pose pose = f.pose;
        Player p = f.player;
        int t = f.t;
        double rise = Math.min(1.0, t / (double) EMERGE_UP);
        double eased = 1.0 - Math.pow(1.0 - rise, 3);
        pose.tuck = 1.0;
        pose.lift = BURIED * (1.0 - eased);
        pose.wobble = t < EMERGE_UP ? Math.sin(t * 1.4) * 9.0 * (1.0 - 0.6 * rise) : pose.wobble * 0.6;
        pose.yaw = turn(pose.yaw, yawTo(spot(f), p.getLocation()), 6f);
        Location ground = new Location(isle.world(), pose.x, pose.y + 0.15, pose.z);
        if (t == 0) {
            p.playSound(ground, Sound.ENTITY_WARDEN_DIG, SoundCategory.HOSTILE, 1.0f, 1.2f);
            p.playSound(ground, Sound.BLOCK_SAND_BREAK, SoundCategory.HOSTILE, 1.2f, 0.6f);
            if (Vfx.active()) {
                Vfx.only(p, () -> Vfx.wave(ground, C_SAND, 3.6, 14));
            }
        }
        if (t < EMERGE_UP && t % 4 == 2) {
            p.playSound(ground, t % 8 == 2 ? Sound.BLOCK_SAND_BREAK : Sound.BLOCK_SUSPICIOUS_SAND_BREAK,
                    SoundCategory.HOSTILE, 1.0f, 0.7f + (float) rise * 0.3f);
            if (Vfx.active()) {
                double spray = 1.2 + 1.6 * rise;
                Vfx.only(p, () -> Vfx.burst(ground.clone().add(0, 0.3, 0), C_SAND, spray, 9));
            }
        }
        if (t == 12) {
            p.playSound(ground, Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 0.6f, 0.6f);
        }
        if (t == EMERGE_UP) {
            pose.lift = 0.0;
            pose.ring = 1.0;
            p.playSound(ground, Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 1.8f, 0.5f);
            p.playSound(ground, Sound.BLOCK_SAND_FALL, SoundCategory.HOSTILE, 1.4f, 0.7f);
            if (Vfx.active()) {
                Vfx.only(p, () -> {
                    Vfx.burst(ground.clone().add(0, 0.6, 0), C_SAND, 3.8, 12);
                    Vfx.ring(ground, C_SAND, 3.2, 12);
                });
            }
        }
        if (t >= f.length) {
            pose.lift = 0.0;
            wake(f);
        }
    }

    private void wake(Fight f) {
        f.mode(Mode.WAKING, 46);
        f.player.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 1.4f, 0.7f);
        f.player.playSound(spot(f), Sound.ENTITY_TURTLE_EGG_CRACK, SoundCategory.HOSTILE, 1.0f, 0.7f);
    }

    private void waking(Fight f) {
        ClangerRig.Pose pose = f.pose;
        Player p = f.player;
        int t = f.t;
        pose.wobble = t < 14 ? Math.sin(t * 1.9) * 7.0 : 0.0;
        pose.tuck = t < 14 ? 1.0 : Math.max(0.0, 1.0 - (t - 14) / 12.0);
        pose.eyes = t < 26 ? 0.1 : t < 36 ? 1.7 : 1.0;
        pose.yaw = turn(pose.yaw, yawTo(spot(f), p.getLocation()), 12f);
        if (t == 14 || t == 18 || t == 22) {
            p.playSound(spot(f), Sound.BLOCK_BONE_BLOCK_HIT, SoundCategory.HOSTILE, 1.0f, 0.8f + (t - 14) * 0.05f);
        }
        if (t == 27) {
            p.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 2.0f, 0.55f);
            p.playSound(spot(f), Sound.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 0.5f, 1.7f);
            pose.ring = 1.0;
            HudStage.title(p, Title.title(Component.text("OLD CLANGER", NamedTextColor.GOLD, TextDecoration.BOLD),
                    Txt.legacy(Txt.t(p, "§7wears the harbour bell", "§7trägt die Hafenglocke")),
                    Title.Times.times(Ticks.duration(6), Ticks.duration(34), Ticks.duration(10))));
        }
        if (t >= f.length) {
            f.bar = BossBar.bossBar(barTitle(p, f.stage), (float) (f.hp / MAX_HP),
                    f.stage >= 2 ? BossBar.Color.RED : BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_20);
            // the fight takes the top; Morningbell's progress waits as a card under the compass
            de.aetherion.core.api.HudTop.show(p, f.bar, de.aetherion.core.api.HudTop.Tier.BOSS);
            f.rest = 40;
            f.mode(Mode.IDLE, 0);
        }
    }

    /** His name on the bar, and what this third of the fight asks for. */
    private static Component barTitle(Player p, int stage) {
        String ask = switch (stage) {
            case 0 -> Txt.t(p, "§eparry the claw", "§epariere die Schere");
            case 1 -> Txt.t(p, "§croll through the bell", "§croll durch die Glocke");
            default -> Txt.t(p, "§feverything at once", "§falles auf einmal");
        };
        return Txt.legacy(BarChrome.legacy(BarChrome.Family.BOSS, BarChrome.Icon.CROWN, "§6Old Clanger §8· " + ask));
    }

    // ------------------------------------------------------------------ circling

    private void idle(Fight f, Location centre, double dist, float toPlayer) {
        ClangerRig.Pose pose = f.pose;
        int phase = f.phase();
        pose.tuck = Math.max(0.0, pose.tuck - 0.12);
        pose.tilt = Math.max(0.0, pose.tilt - 4.0);
        pose.wobble *= 0.6;
        pose.rear = Math.max(0.0, pose.rear - 0.15);
        pose.thrust = Math.max(0.0, pose.thrust - 0.15);
        pose.eyes = 1.0;
        pose.dizzy = false;
        pose.yaw = turn(pose.yaw, toPlayer, 8f);
        // kept at arm's length in the claw's third he comes after the player in earnest
        // a slow, heavy walk; kept at arm's length in the claw's third he comes after the player a little faster
        double speed = phase == 0 ? (f.kite > 20 ? 0.14 : 0.09) : 0.10;
        boolean walking = dist > 3.1;
        if (walking) {
            double nx = pose.x - Math.sin(Math.toRadians(pose.yaw)) * speed;
            double nz = pose.z + Math.cos(Math.toRadians(pose.yaw)) * speed;
            double out = Math.hypot(nx - centre.getX(), nz - centre.getZ());
            if (out <= ROAM) {
                pose.x = nx;
                pose.z = nz;
            } else {
                walking = false;
            }
        }
        pose.walk = pose.walk + ((walking ? 1.0 : 0.0) - pose.walk) * 0.3;
        pose.stride += 0.42 * (0.35 + pose.walk);
        // alive between his moves (Robb 2026-12-06: more from body and animation): he blinks, and standing he
        // flexes the big claw and clacks it
        int beat = f.age % 84;
        if (beat < 3) {
            pose.eyes = 0.1;
        }
        if (!walking && beat >= 40 && beat < 52) {
            pose.rear = Math.max(pose.rear, 0.28 * Math.sin((beat - 40) / 12.0 * Math.PI));
            if (beat == 44 || beat == 48) {
                f.player.playSound(spot(f), Sound.BLOCK_BAMBOO_WOOD_BUTTON_CLICK_ON, SoundCategory.HOSTILE, 0.9f, 0.7f);
            }
        }
        if (walking && f.age % 6 == 0) {
            f.player.playSound(spot(f), Sound.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 0.5f, 0.6f);
        }
        if (f.rest > 0) {
            f.rest--;
            return;
        }
        Move next = nextMove(f);
        if (next == Move.JAB && dist > 3.9) {
            f.kite++;
            if (phase == 0) {
                // the claw is this third's lesson: he never answers distance with a jump here (a red mark while the
                // bar says "parry" is two lessons at once). He waits for the player to step up to him.
                return;
            }
            // kept at arm's length: after a long while he stops chasing and jumps
            if (f.kite < 110) {
                return;
            }
            next = Move.SLAM;
        }
        f.kite = 0;
        f.moves++;
        if (next == Move.JAB) {
            startJab(f);
        } else {
            startSlam(f);
        }
    }

    // ------------------------------------------------------------------ the claw

    private void startJab(Fight f) {
        int phase = f.phase();
        // a long, readable wind-up: the claw rises, the mark hangs yellow, and turns green for the last half second
        int windup = (phase == 0 ? 56 : 50) + f.mercy * 6;
        f.mode(Mode.JAB_WINDUP, windup);
        f.missed = false;
        showTell(f, false);
        Player p = f.player;
        p.playSound(spot(f), Sound.BLOCK_NOTE_BLOCK_PLING, SoundCategory.HOSTILE, 1.4f, 1.6f);
        p.playSound(spot(f), Sound.ITEM_CROSSBOW_LOADING_MIDDLE, SoundCategory.HOSTILE, 1.2f, 1.2f);
        f.taughtParry = true;
    }

    private void jabWindup(Fight f, double dist, float toPlayer) {
        ClangerRig.Pose pose = f.pose;
        Player p = f.player;
        int left = f.length - f.t;
        pose.walk *= 0.6;
        pose.rear = Math.min(1.0, f.t / Math.max(1.0, f.length * 0.55));
        pose.eyes = left <= 10 ? 1.6 : 0.6;
        pose.yaw = turn(pose.yaw, toPlayer, left > 8 ? 3.5f : 0.8f);
        if (left > 10 && f.t % 8 == 0) {
            p.playSound(spot(f), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.HOSTILE, 0.8f, 1.0f + (1.0f - left / (float) f.length) * 0.9f);
        }
        if (left == 10) {
            whiten(f);
            p.playSound(spot(f), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.HOSTILE, 1.6f, 1.9f);
            p.playSound(spot(f), Sound.BLOCK_NOTE_BLOCK_PLING, SoundCategory.HOSTILE, 1.3f, 2.0f);
        }
        if (left <= 6 && left >= 0 && left % 2 == 0) {
            f.tellPop = left % 4 < 2;
        }
        if (left > 0) {
            return;
        }
        // the claw lands
        clearTell(f);
        pose.rear = 0.0;
        pose.thrust = 1.0;
        pose.reach = dist - 0.7;
        p.playSound(spot(f), Sound.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1.0f, 0.6f);
        boolean inReach = dist <= JAB_REACH && Math.abs(angle(toPlayer - pose.yaw)) <= 70.0
                && Math.abs(p.getLocation().getY() - pose.y) < 2.6 && alive(p);
        int recover = 26;
        if (inReach) {
            f.downedTick = -1L;
            BossHits.hurt(p, f.body, 5.0);
            boolean downed = f.downedTick == Bukkit.getCurrentTick();
            if (!downed && Parries.parried(p)) {
                parried(f);
                return;
            }
            if (downed) {
                return;
            }
            if (Parries.avoided(p)) {
                recover = 24;
            } else {
                // the claw landed: that was the moment for F
                f.missed = true;
                if (fumble(f, Move.JAB)) {
                    overreach(f);
                    return;
                }
                recover = 34;
            }
        }
        f.mode(Mode.JAB_RECOVER, recover);
    }

    /**
     * The player missed the move this attack asks for. They get a little more time for the next one, the line
     * that says how it goes, and after a few misses in the same third an opening anyway.
     *
     * @return true when he is tired enough to leave that opening now
     */
    private boolean fumble(Fight f, Move move) {
        Player p = f.player;
        f.fumbles++;
        if (f.fumbles % 2 == 0) {
            f.mercy = Math.min(3, f.mercy + 1);
        }
        // the line under the crosshair says how it goes (MISS_JAB / MISS_SLAM); nothing else is said
        return f.fumbles >= TIRED_AFTER;
    }

    /** He has jabbed so often that he trips over his own claw: a short opening for whoever could not parry. */
    private void overreach(Fight f) {
        Player p = f.player;
        f.fumbles = Math.max(0, TIRED_AFTER - 2);
        f.mode(Mode.REELING, 76 + f.mercy * 8);
        opening(f, Line.TIRED, 0.45);
        p.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 1.6f, 1.1f);
        p.playSound(spot(f), Sound.ENTITY_TURTLE_EGG_CRACK, SoundCategory.HOSTILE, 1.0f, 0.8f);
        f.pose.ring = 1.0;
    }

    /**
     * He is open now: what the line under the crosshair calls it, and how much of this third the opening may take
     * at most ({@link #OPENING_SHARE} of it, times {@code share} for a lesser opening).
     */
    private void opening(Fight f, Line line, double share) {
        int stage = Math.max(0, Math.min(2, f.stage));
        double top = stage == 0 ? MAX_HP : FLOOR[stage - 1];
        double span = top - FLOOR[stage];
        f.openLine = line;
        f.openFloor = Math.max(FLOOR[stage], f.hp - span * OPENING_SHARE[stage] * share);
    }

    private void jabRecover(Fight f) {
        ClangerRig.Pose pose = f.pose;
        pose.thrust = Math.max(0.0, 1.0 - f.t / 10.0);
        pose.eyes = 1.0;
        if (f.t >= f.length) {
            int phase = f.phase();
            f.rest = (phase == 0 ? 44 : 38) + f.mercy * 8;
            f.mode(Mode.IDLE, 0);
        }
    }

    /** The claw met a blade: he goes over backwards and lies there kicking. */
    private void parried(Fight f) {
        Player p = f.player;
        int ticks = 110 + f.mercy * 10;
        f.mode(Mode.REELING, ticks);
        opening(f, Line.PARRIED, 1.0);
        p.playSound(spot(f), Sound.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 1.0f, 0.8f);
        p.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 2.0f, 1.3f);
        p.playSound(spot(f), Sound.ITEM_SHIELD_BREAK, SoundCategory.HOSTILE, 0.9f, 0.7f);
        f.pose.ring = 1.0;
        f.parries++;
        f.fumbles = 0;
        Location claw = spot(f).add(-Math.sin(Math.toRadians(f.pose.yaw)) * 1.8, 1.5, Math.cos(Math.toRadians(f.pose.yaw)) * 1.8);
        if (Vfx.active()) {
            Vfx.only(p, () -> {
                Vfx.burst(claw, C_GOLD, 2.2, 9);
                Vfx.ring(spot(f).add(0, 0.1, 0), C_GOLD, 2.6, 10);
            });
        }
        screenGlyph(p, finisherGlyph, 0, 6, 8);
    }

    private void reeling(Fight f) {
        ClangerRig.Pose pose = f.pose;
        int left = f.length - f.t;
        pose.thrust = Math.max(0.0, pose.thrust - 0.2);
        pose.tilt = left > 8 ? Math.min(32.0, pose.tilt + 9.0) : Math.max(0.0, pose.tilt - 4.5);
        pose.dizzy = true;
        pose.dizzyAngle += 0.45;
        pose.eyes = 1.3;
        if (f.t % 16 == 8) {
            f.player.playSound(spot(f), Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 0.5f, 1.4f);
        }
        if (left <= 0) {
            pose.dizzy = false;
            f.rest = 30;
            f.mode(Mode.IDLE, 0);
        }
    }

    // ------------------------------------------------------------------ the bell

    private void startSlam(Fight f) {
        // up he goes and hangs there: the ring under him follows the player for a moment, then it stays put, so
        // there is time to read it and either roll through or simply walk out
        int windup = 66 + f.mercy * 6;
        f.mode(Mode.SLAM_UP, windup);
        f.slamX = f.pose.x;
        f.slamZ = f.pose.z;
        showTell(f, true);
        Player p = f.player;
        p.playSound(spot(f), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.HOSTILE, 1.4f, 0.7f);
        p.playSound(spot(f), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.HOSTILE, 1.8f, 0.5f);
        screenGlyph(p, perilGlyph, 0, 10, 4);
        f.taughtRoll = true;
    }

    private void slamUp(Fight f, Location centre) {
        ClangerRig.Pose pose = f.pose;
        Player p = f.player;
        int left = f.length - f.t;
        pose.walk *= 0.5;
        pose.tuck = Math.min(1.0, f.t / 8.0);
        double rise = Math.min(1.0, f.t / 15.0);
        pose.lift = 3.3 * (1.0 - (1.0 - rise) * (1.0 - rise));
        pose.spin += 10.0 + f.t * 0.9;
        pose.eyes = 0.1;
        if (f.t <= SLAM_FOLLOW) {
            // he drifts over whoever he is after for a moment; then the spot is set and the ring stays there
            Location at = p.getLocation();
            double dx = at.getX() - pose.x;
            double dz = at.getZ() - pose.z;
            double d = Math.hypot(dx, dz);
            double step = Math.min(d, 0.16);
            if (d > 0.05) {
                double nx = pose.x + dx / d * step;
                double nz = pose.z + dz / d * step;
                if (Math.hypot(nx - centre.getX(), nz - centre.getZ()) <= ROAM + 1.5) {
                    pose.x = nx;
                    pose.z = nz;
                }
            }
            f.slamX = pose.x;
            f.slamZ = pose.z;
        }
        boolean beat = left <= 10;
        if (left == 10) {
            whiten(f);
            p.playSound(spot(f), Sound.BLOCK_NOTE_BLOCK_PLING, SoundCategory.HOSTILE, 1.5f, 0.7f);
            p.playSound(spot(f), Sound.ITEM_TRIDENT_RETURN, SoundCategory.HOSTILE, 1.3f, 1.4f);
        }
        double fill = SLAM_RADIUS * Math.min(1.0, f.t / (double) f.length);
        if (Vfx.active()) {
            // one ring and one growing disc that hang under him and move with him (shown to this player only)
            Location edge = new Location(isle.world(), f.slamX, pose.y + 0.12, f.slamZ);
            Vfx.only(p, () -> {
                Vfx.mark("clanger-edge", edge, beat ? C_WHITE : C_RED, SLAM_RADIUS, false);
                Vfx.mark("clanger-fill", edge, C_RED, Math.max(0.4, fill), true);
            });
        } else if (f.t % 2 == 0) {
            ring(p, f.slamX, pose.y + 0.12, f.slamZ, SLAM_RADIUS, 40, beat ? SLAM_WHITE : SLAM_RED);
            ring(p, f.slamX, pose.y + 0.12, f.slamZ, fill, 18, SLAM_RED);
        }
        int every = left > 20 ? 8 : left > 10 ? 4 : 2;
        if (f.t % every == 0) {
            p.playSound(spot(f), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.HOSTILE, 1.0f, 0.5f + (1.0f - left / (float) f.length) * 0.5f);
        }
        if (left <= 6 && left >= 0 && left % 2 == 0) {
            f.tellPop = left % 4 < 2;
        }
        if (left <= 0) {
            clearTell(f);
            f.mode(Mode.SLAM_DOWN, 4);
        }
    }

    private void slamDown(Fight f) {
        ClangerRig.Pose pose = f.pose;
        Player p = f.player;
        pose.lift = Math.max(0.0, 3.3 * (1.0 - f.t / 4.0));
        if (f.t < f.length) {
            return;
        }
        pose.lift = 0.0;
        pose.spin = 0.0;
        pose.ring = 1.0;
        Location ground = new Location(isle.world(), f.slamX, pose.y, f.slamZ);
        p.playSound(ground, Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 3.0f, 0.5f);
        p.playSound(ground, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 0.7f, 0.7f);
        p.playSound(ground, Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 1.4f, 0.6f);
        if (Vfx.active()) {
            Vfx.only(p, () -> {
                Vfx.wave(ground.clone().add(0, 0.12, 0), C_WHITE, SLAM_RADIUS + 0.8, 12);
                Vfx.ring(ground.clone().add(0, 0.14, 0), C_RED, SLAM_RADIUS, 9);
                Vfx.burst(ground.clone().add(0, 0.7, 0), C_SAND, 3.4, 10);
                Vfx.chips(ground.clone().add(0, 0.3, 0), Material.SAND.createBlockData(), 12, 1.5);
            });
        } else {
            for (int i = 0; i < 3; i++) {
                ring(p, f.slamX, pose.y + 0.15 + i * 0.1, f.slamZ, SLAM_RADIUS - i * 1.2, 36, SLAM_WHITE);
            }
            de.aetherion.core.api.Vfx.particle(p, Particle.BLOCK, ground.clone().add(0, 0.2, 0), 60, 1.6, 0.2, 1.6, 0.0, Material.SAND.createBlockData());
        }
        Location at = p.getLocation();
        boolean under = Math.hypot(at.getX() - f.slamX, at.getZ() - f.slamZ) <= SLAM_RADIUS
                && at.getY() - pose.y < 2.4 && alive(p);
        boolean downed = false;
        if (under) {
            f.downedTick = -1L;
            BossHits.peril(p, f.body, 5.0);
            downed = f.downedTick == Bukkit.getCurrentTick();
        }
        if (downed) {
            return;
        }
        boolean rolled = under && Parries.avoided(p);
        if (rolled) {
            // through the middle of it: the bell rings in his own head, and for a good while
            f.rolls++;
            f.fumbles = 0;
            f.mode(Mode.DIZZY, 110 + f.mercy * 10);
            opening(f, Line.ROLLED, 1.0);
            return;
        }
        if (!under) {
            // out of the ring in time, on foot: he shakes it off sooner
            f.mode(Mode.DIZZY, 64 + f.mercy * 6);
            opening(f, Line.DODGED, 0.5);
            return;
        }
        // it landed on the player: that was the moment for Sneak + Jump
        if (fumble(f, Move.SLAM)) {
            f.fumbles = Math.max(0, TIRED_AFTER - 2);
            f.mode(Mode.DIZZY, 76 + f.mercy * 6);
            opening(f, Line.TIRED, 0.45);
            return;
        }
        f.mode(Mode.GLOAT, 40);
    }

    /** The bell came down on the player: he sits there a moment, pleased with himself, and is no softer for it. */
    private void gloating(Fight f) {
        ClangerRig.Pose pose = f.pose;
        pose.tuck = Math.max(0.0, pose.tuck - 0.2);
        pose.wobble = Math.sin(f.t * 0.9) * 3.0;
        pose.eyes = 1.4;
        if (f.t == 6 || f.t == 14) {
            f.player.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 1.0f, f.t == 6 ? 1.5f : 1.7f);
            pose.ring = 1.0;
        }
        if (f.t >= f.length) {
            pose.wobble = 0.0;
            f.rest = 40 + f.mercy * 8;
            f.mode(Mode.IDLE, 0);
        }
    }

    /**
     * One third is done: he shuts himself in the bell, rings with rage, and comes out with the next thing. Nothing
     * reaches him meanwhile, so the player has a breath to read what comes now.
     */
    private void shift(Fight f) {
        Player p = f.player;
        clearTell(f);
        f.stage = Math.min(2, f.stage + 1);
        f.fumbles = 0;
        f.kite = 0;
        f.moves = 0;
        f.bluntedThisThird = false;
        f.mode(Mode.SHIFT, 84);
        p.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 2.4f, 0.6f);
        p.playSound(spot(f), Sound.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 0.45f, 1.5f);
        if (f.bar != null) {
            f.bar.name(barTitle(p, f.stage));
            f.bar.color(f.stage >= 2 ? BossBar.Color.RED : BossBar.Color.YELLOW);
        }
    }

    private void shifting(Fight f) {
        ClangerRig.Pose pose = f.pose;
        Player p = f.player;
        int t = f.t;
        pose.tuck = Math.min(1.0, pose.tuck + 0.2);
        pose.lift = Math.max(0.0, pose.lift - 0.5);
        pose.tilt = Math.max(0.0, pose.tilt - 6.0);
        pose.rear = 0.0;
        pose.thrust = 0.0;
        pose.spin = 0.0;
        pose.dizzy = false;
        pose.eyes = 0.1;
        pose.wobble = t < 36 ? Math.sin(t * 1.4) * 5.5 : 0.0;
        if (t == 4 || t == 16 || t == 28) {
            pose.ring = 1.0;
            p.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 1.6f, 0.7f + t * 0.01f);
            if (Vfx.active()) {
                Location ground = spot(f).add(0, 0.1, 0);
                Vfx.only(p, () -> Vfx.wave(ground, f.stage >= 2 ? C_RED : C_GOLD, 6.0, 14));
            }
        }
        if (t == 10) {
            String sub = f.stage == 1
                    ? Txt.t(p, "§7The claw is beaten. Now the bell: §croll through it", "§7Die Schere ist geschlagen. Jetzt die Glocke: §croll hindurch")
                    : Txt.t(p, "§7Last part: §eparry §7the claw, §croll §7the bell", "§7Letzter Teil: Schere §eparieren§7, Glocke §crollen");
            HudStage.title(p, Title.title(Component.empty(), Txt.legacy(sub),
                    Title.Times.times(Ticks.duration(4), Ticks.duration(50), Ticks.duration(12))));
        }
        if (t >= f.length) {
            f.rest = 30;
            f.mode(Mode.IDLE, 0);
            p.playSound(spot(f), Sound.BLOCK_BONE_BLOCK_HIT, SoundCategory.HOSTILE, 1.0f, 0.9f);
        }
    }

    private void dizzy(Fight f) {
        ClangerRig.Pose pose = f.pose;
        int left = f.length - f.t;
        pose.tuck = Math.max(0.0, pose.tuck - 0.2);
        pose.wobble = Math.sin(f.t * 0.55) * (left > 10 ? 7.0 : 2.0);
        pose.dizzy = true;
        pose.dizzyAngle += 0.5;
        pose.eyes = 1.25;
        if (f.t % 14 == 6) {
            f.player.playSound(spot(f), Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 0.5f, 1.2f);
        }
        if (left <= 0) {
            pose.dizzy = false;
            pose.wobble = 0.0;
            f.rest = 30;
            f.mode(Mode.IDLE, 0);
        }
    }

    private void resting(Fight f) {
        ClangerRig.Pose pose = f.pose;
        pose.tuck = Math.min(1.0, pose.tuck + 0.15);
        pose.lift = Math.max(0.0, pose.lift - 0.4);
        pose.tilt = Math.max(0.0, pose.tilt - 5.0);
        pose.rear = 0.0;
        pose.thrust = 0.0;
        pose.spin = 0.0;
        pose.wobble = 0.0;
        pose.dizzy = false;
        if (f.t >= f.length) {
            f.rest = 40;
            f.mode(Mode.IDLE, 0);
            f.player.playSound(spot(f), Sound.BLOCK_BONE_BLOCK_HIT, SoundCategory.HOSTILE, 1.0f, 0.9f);
        }
    }

    // ------------------------------------------------------------------ hits on him

    @EventHandler(priority = EventPriority.LOW)
    public void onStruck(EntityDamageEvent event) {
        if (!ClangerRig.ours(event.getEntity())) {
            return;
        }
        Fight fight = owner(event.getEntity());
        Player by = event instanceof EntityDamageByEntityEvent e && e.getDamager() instanceof Player player ? player : null;
        if (fight == null || by == null || by != fight.player) {
            event.setCancelled(true);
            return;
        }
        if (fight.mode == Mode.ASLEEP) {
            // knocking on the bell is one way to say hello
            event.setCancelled(true);
            if (fight.pose.lift < 0.0) {
                fight.mode(Mode.EMERGE, EMERGE_TICKS);
            } else {
                wake(fight);
            }
        }
    }

    /** After Items has worked out the blow: the bell takes most of it unless he is on his back or dizzy. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGuard(EntityDamageByEntityEvent event) {
        if (!ClangerRig.ours(event.getEntity()) || !(event.getDamager() instanceof Player player)) {
            return;
        }
        Fight f = fights.get(player.getUniqueId());
        if (f == null || f.body == null || !event.getEntity().getUniqueId().equals(f.body.getUniqueId())) {
            return;
        }
        double factor = open(f) ? OPEN : GUARDED;
        if (f.mercy >= 2) {
            factor *= 1.3;
        }
        if (f.age > 20 * 240) {
            // four minutes in: nobody should be stuck here
            factor *= 2.0;
        }
        event.setDamage(event.getDamage() * factor);
    }

    private static boolean open(Fight f) {
        return f.mode == Mode.DIZZY || f.mode == Mode.REELING;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageByEntityEvent event) {
        if (!ClangerRig.ours(event.getEntity()) || !(event.getDamager() instanceof Player player)) {
            return;
        }
        Fight f = fights.get(player.getUniqueId());
        if (f == null || f.body == null || !event.getEntity().getUniqueId().equals(f.body.getUniqueId())) {
            return;
        }
        double dealt = event.getFinalDamage();
        if (dealt <= 0.0) {
            return;
        }
        double floor = f.floor();
        // one opening takes a part of the third at most; the next opening takes the rest
        double lowest = open(f) ? Math.max(floor, f.openFloor) : floor;
        f.hp = Math.max(Math.min(lowest, f.hp), f.hp - dealt);
        f.pose.ring = 1.0;
        Location at = spot(f).add(0, 1.6, 0);
        if (open(f)) {
            float pitch = 0.95f + ThreadLocalRandom.current().nextFloat() * 0.45f;
            player.playSound(at, Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 1.4f, pitch);
            if (Vfx.active()) {
                ThreadLocalRandom rng = ThreadLocalRandom.current();
                Location glint = at.clone().add(rng.nextDouble(-0.8, 0.8), rng.nextDouble(-0.5, 0.6), rng.nextDouble(-0.8, 0.8));
                Vfx.only(player, () -> {
                    Vfx.burst(at, C_GOLD, 1.5, 7);
                    Vfx.spark(glint, C_WHITE, 0.55);
                });
            } else {
                de.aetherion.core.api.Vfx.particle(player, Particle.DUST, at, 12, 0.9, 0.7, 0.9, 0.0, SPARK);
                de.aetherion.core.api.Vfx.particle(player, Particle.CRIT, at, 8, 0.8, 0.6, 0.8, 0.1);
            }
        } else {
            // a dull clonk: the bell took it
            player.playSound(at, Sound.BLOCK_ANVIL_PLACE, SoundCategory.HOSTILE, 0.5f, 0.6f);
            player.playSound(at, Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 0.5f, 0.5f);
            if (Vfx.active()) {
                Vfx.only(player, () -> Vfx.spark(at, Vfx.ASH, 0.5));
            }
            f.blunted++;
            if (!f.bluntedThisThird) {
                // said once a third: the line under the crosshair already says what opens him
                f.bluntedThisThird = true;
                Txt.actionBar(player, f.stage == 0
                        ? Txt.t(player, "§7The bell takes the blow. §eParry §7his claw (§f{swap}§7): §fthen §7he is open",
                        "§7Die Glocke fängt den Schlag ab. §ePariere §7die Schere (§f{swap}§7): §fdann §7ist er offen")
                        : f.stage == 1
                        ? Txt.t(player, "§7The bell takes the blow. §cRoll §7through his slam (§f{sneak} §7+ §f{jump}§7): §fthen §7he is open",
                        "§7Die Glocke fängt den Schlag ab. §cRoll §7durch seinen Hieb (§f{sneak} §7+ §f{jump}§7): §fdann §7ist er offen")
                        : Txt.t(player, "§7The bell takes the blow. §eParry §7his claw or §croll §7through the slam: §fthen §7he is open",
                        "§7Die Glocke fängt den Schlag ab. §ePariere §7die Schere oder §croll §7durch den Hieb: §fdann §7ist er offen"));
            }
        }
        if (f.hp > floor || f.mode == Mode.YIELD || f.mode == Mode.SHIFT) {
            return;
        }
        if (f.stage >= 2) {
            giveUp(f);
        } else {
            // this third is done: he shuts himself in and comes out with the next thing
            shift(f);
        }
    }

    private Fight owner(Entity entity) {
        for (Fight fight : fights.values()) {
            if (fight.body != null && fight.body.getUniqueId().equals(entity.getUniqueId())) {
                return fight;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ he gives up

    private void giveUp(Fight f) {
        Player p = f.player;
        clearTell(f);
        f.mode(Mode.YIELD, 190);
        f.session.bossHp = -1.0;
        if (f.bar != null) {
            de.aetherion.core.api.HudTop.hideAll(f.bar);
            f.bar = null;
        }
        p.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 3.0f, 0.5f);
        p.playSound(spot(f), Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 2.0f, 0.5f);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.5f, 1.1f);
        HudStage.title(p, Title.title(Component.empty(), Txt.legacy(Txt.t(p, "§6Old Clanger §7throws up his claws",
                        "§6Old Clanger §7reißt die Scheren hoch")),
                Title.Times.times(Ticks.duration(6), Ticks.duration(50), Ticks.duration(14))));
    }

    private void walkHome(Fight f, Location centre) {
        ClangerRig.Pose pose = f.pose;
        Player p = f.player;
        int t = f.t;
        pose.tuck = Math.max(0.0, pose.tuck - 0.2);
        pose.lift = Math.max(0.0, pose.lift - 0.5);
        pose.spin = 0.0;
        pose.rear = 0.0;
        pose.thrust = 0.0;
        pose.dizzy = false;
        if (t < 60) {
            // claws up, eyes wide, a little bow
            pose.tilt = Math.max(0.0, pose.tilt - 4.0);
            pose.surrender = Math.min(1.0, pose.surrender + 0.12);
            pose.eyes = 1.6;
            pose.wobble = Math.sin(t * 0.8) * 2.5;
            pose.yaw = turn(pose.yaw, yawTo(spot(f), p.getLocation()), 10f);
            pose.walk *= 0.7;
        } else {
            // off he goes, bell and all, towards the harbour
            pose.surrender = Math.max(0.0, pose.surrender - 0.1);
            pose.eyes = 1.0;
            pose.wobble = 0.0;
            Location gate = isle.marks().at(isle.world(), "arena_gate_west");
            Location to = gate != null ? gate : centre.clone().add(-14, 0, -6);
            pose.yaw = turn(pose.yaw, yawTo(spot(f), to), 9f);
            pose.x -= Math.sin(Math.toRadians(pose.yaw)) * 0.16;
            pose.z += Math.cos(Math.toRadians(pose.yaw)) * 0.16;
            pose.walk = Math.min(1.0, pose.walk + 0.2);
            pose.stride += 0.55;
            if (t % 5 == 0) {
                p.playSound(spot(f), Sound.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 0.6f, 0.7f);
            }
            if (t % 40 == 0) {
                p.playSound(spot(f), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 1.2f, 1.0f);
            }
            if (t > f.length - 24) {
                pose.scale = Math.max(0.0, (f.length - t) / 24.0);
            }
        }
        if (t == 62) {
            Txt.actionBar(p, Txt.t(p, "§7He carries the bell home, to its frame at the harbour",
                    "§7Er trägt die Glocke heim, zu ihrem Gestell am Hafen"));
        }
        if (t < f.length) {
            return;
        }
        Location last = spot(f).add(0, 1.0, 0);
        if (Vfx.active()) {
            Vfx.only(p, () -> {
                Vfx.mist(last, Vfx.PALE, 2.6, new Vector(0.0, 0.5, 0.0), 30);
                Vfx.motes(last, C_GOLD, 6, 0.6, new Vector(0.0, 0.9, 0.0), 30);
            });
        } else {
            de.aetherion.core.api.Vfx.particle(p, Particle.CLOUD, last, 24, 0.8, 0.6, 0.8, 0.02);
        }
        f.mode = Mode.GONE;
        fights.remove(p.getUniqueId());
        end(f);
        reward(p, f);
        isle.director().bossDone(p, f.session);
    }

    private void reward(Player p, Fight f) {
        boolean again = f.session.free;
        int coins = again ? 0 : Math.max(0, plugin.getConfig().getInt("isle.boss-coins", 100));
        CoinAccess purse = AetherServices.coins();
        List<String> lines = new ArrayList<>();
        List<ItemStack> icons = new ArrayList<>();
        lines.add(Txt.t(p, "§7The bell hangs in its frame at the harbour again.", "§7Die Glocke hängt wieder in ihrem Gestell am Hafen."));
        icons.add(new ItemStack(Material.BELL));
        lines.add(Txt.t(p, "§eParried §f" + f.parries + " §8· §cRolled through §f" + f.rolls + " §8· §7Full-swing rows §f" + f.finishers,
                "§ePariert §f" + f.parries + " §8· §cDurchgerollt §f" + f.rolls + " §8· §7Volle Schlagfolgen §f" + f.finishers));
        icons.add(new ItemStack(Material.IRON_SWORD));
        if (purse != null && coins > 0 && f.session.seen.add("boss-coins")) {
            purse.add(p, coins);
            lines.add("§6+" + coins + " Coins");
            icons.add(new ItemStack(Material.GOLD_NUGGET));
        }
        if (again) {
            Guide.card(p, Txt.t(p, "ONCE MORE", "NOCH EINMAL"), Txt.t(p, "Old Clanger gives up", "Old Clanger gibt auf"),
                    lines, icons, null, "§6");
            return;
        }
        Guide.card(p, Txt.t(p, "YOUR FIRST BOSS", "DEIN ERSTER BOSS"), Txt.t(p, "Old Clanger gives up", "Old Clanger gibt auf"),
                lines, icons, Txt.t(p, "Next: Captain Wim at the pier", "Als Nächstes: Kapitän Wim am Steg"), "§6");
    }

    // ------------------------------------------------------------------ the mark over the attack

    private void showTell(Fight f, boolean roll) {
        clearTell(f);
        TellSpot spot = tellSpot(f, roll);
        f.tellRoll = roll;
        f.tellPop = false;
        f.tellSize = spot.scale();
        f.tell = isle.world().spawn(spot.at(), TextDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.addScoreboardTag(ClangerRig.TAG);
            d.text(Component.text(roll ? "!!" : "!", roll ? RED : YELLOW).decorate(TextDecoration.BOLD));
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            // not "see through": that text is drawn before his block displays and they would paint over it
            d.setSeeThrough(false);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setTeleportDuration(2);
            d.setTransformation(scale(spot.scale()));
        });
        f.player.showEntity(plugin, f.tell);
    }

    /**
     * The "now" beat of a mark (Robb 2026-12-05: yellow to white was no contrast; one signal everywhere): as on the
     * straw dummy, the answer's colour means "get ready" and bright green on a dark plate means "now".
     */
    private void whiten(Fight f) {
        if (f.tell != null && f.tell.isValid()) {
            f.tell.text(f.tell.text().color(NOW_GREEN));
            f.tell.setBackgroundColor(Color.fromARGB(200, 8, 20, 10));
        }
    }

    private void clearTell(Fight f) {
        if (f.tell != null) {
            if (f.tell.isValid()) {
                f.tell.remove();
            }
            f.tell = null;
        }
    }

    /** Where the mark hangs and how big it is drawn. */
    private record TellSpot(Location at, float scale) {
    }

    /**
     * The mark hangs between him and the player, in front of his eyes and claws, at the height the player is
     * looking at. He is four blocks tall and a new player stands close and looks wherever: a mark over his head
     * (where the big bosses of the main world carry theirs) would be off the screen exactly when it matters. The
     * closer it hangs, the smaller it is drawn, so on the screen it is always about the same size.
     */
    private TellSpot tellSpot(Fight f, boolean roll) {
        ClangerRig.Pose pose = f.pose;
        Location eye = f.player.getEyeLocation();
        double dx = pose.x - eye.getX();
        double dz = pose.z - eye.getZ();
        double d = Math.hypot(dx, dz);
        // the way from the player to him; right under the flying bell: the way the player looks
        double tx;
        double tz;
        if (d >= 0.6) {
            tx = dx / d;
            tz = dz / d;
        } else {
            double yaw = Math.toRadians(eye.getYaw());
            tx = -Math.sin(yaw);
            tz = Math.cos(yaw);
        }
        // his eyes stand 1.9 blocks out, the bell's wall 1.4: the mark hangs in front of both. It keeps a distance
        // from the player's face too (the jab's mark may come close: whoever hugs the bell still has to see it)
        double out = Math.max(1.45, Math.min(2.1, d - 0.9));
        double back = Math.max(roll ? 0.9 : 0.3, d - out);
        double size = back * (roll ? 1.45 : 1.3);
        size = Math.max(roll ? 1.2 : 0.4, Math.min(roll ? 2.8 : 2.5, size));
        // a little above the crosshair; never under his chin, never over his eyes
        double pitch = Math.toRadians(Math.max(-50.0, Math.min(50.0, eye.getPitch())));
        double aim = eye.getY() - Math.tan(pitch) * back + 0.10 * back;
        double middle = Math.max(pose.y + 0.8, Math.min(pose.y + 2.6, aim));
        // the text grows upwards from the display's own spot: its middle sits 0.15 blocks (times the size) above
        double y = middle - 0.15 * size;
        return new TellSpot(new Location(isle.world(), eye.getX() + tx * back, y, eye.getZ() + tz * back), (float) size);
    }

    private static Transformation scale(float s) {
        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(s, s, s), new Quaternionf());
    }

    private void screenGlyph(Player player, char glyph, int in, int stay, int out) {
        if (glyph == 0) {
            return;
        }
        HudStage.title(player, Title.title(Component.text(String.valueOf(glyph)).font(COMBAT_FONT), Component.empty(),
                Title.Times.times(Ticks.duration(in), Ticks.duration(stay), Ticks.duration(out))));
    }

    // ------------------------------------------------------------------ small things

    private Location spot(Fight f) {
        return new Location(isle.world(), f.pose.x, f.pose.y, f.pose.z);
    }

    private static boolean alive(Player p) {
        return p.isValid() && !p.isDead() && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    private static void ring(Player p, double x, double y, double z, double radius, int points, Particle.DustOptions dust) {
        if (radius < 0.2) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double a = (Math.PI * 2.0 * i) / points;
            de.aetherion.core.api.Vfx.particle(p, Particle.DUST, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0, dust);
        }
    }

    private static float yawTo(Location from, Location to) {
        return (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
    }

    /** Signed difference of two yaws, -180..180. */
    private static double angle(double degrees) {
        double a = degrees % 360.0;
        if (a > 180.0) {
            a -= 360.0;
        }
        if (a < -180.0) {
            a += 360.0;
        }
        return a;
    }

    private static float turn(float from, float to, float max) {
        double delta = angle(to - from);
        if (Math.abs(delta) <= max) {
            return to;
        }
        return from + (float) Math.copySign(max, delta);
    }
}
