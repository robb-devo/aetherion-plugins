package de.aetherion.fishing;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.Vfx;
import de.aetherion.core.api.ActionBarLane;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class FishingController implements Listener {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final int HARD_WAIT_TICKS = 20 * 14;
    /** Owned wait while Fishing Burst runs: the fish bite at once. */
    private static final int BURST_WAIT_TICKS = 16;
    /** How long the focus element shows a nibble. */
    private static final int NIBBLE_SHOW_TICKS = 10;
    /** How long the bite's own words stand in the focus element before the plain hint takes over. */
    private static final int BITE_WORD_TICKS = 30;
    /** Bobber must hit water within this window or the cast is discarded. */
    private static final int WATER_SETTLE_TICKS = 36;
    private final AetherionFishing plugin;
    private final FishingStats stats;
    /** Every number of a cast (config {@code minigame.*}). */
    private final Minigame game;
    private final FishingHud hud = new FishingHud();
    private final NamespacedKey lureKey;
    private final Map<UUID, CastSession> sessions = new ConcurrentHashMap<>();
    private final CatchStreak streaks = new CatchStreak();
    private final int baseStrikeTicks;
    private final int approachTicks;
    /** Place hooks (Fishing Eldervale). Null = every cast plays like the harbour. */
    private volatile CastHooks hooks;
    private static volatile Field nibbleField;
    private static volatile Field bitingField;
    private static volatile boolean nibbleLookupDone;

    FishingController(AetherionFishing plugin) {
        this.plugin = plugin;
        this.stats = new FishingStats();
        this.game = new Minigame(plugin.getConfig());
        this.lureKey = new NamespacedKey(plugin, "lure_fish");
        this.baseStrikeTicks = Math.max(40, plugin.getConfig().getInt("strike-ticks", 70));
        this.approachTicks = Math.max(32, Math.min(56, plugin.getConfig().getInt("approach-ticks", 44)));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL) {
            return;
        }
        FishHook hook = event.getHook();
        switch (event.getState()) {
            case FISHING -> startCast(player, hook);
            case LURED, BITE -> startApproach(player, hook);
            case CAUGHT_FISH -> {
                // Resolved in HIGH. MONITOR is a safety net.
            }
            case FAILED_ATTEMPT -> {
                CastSession session = sessions.get(player.getUniqueId());
                if (session != null && !session.resolved) {
                    return;
                }
                abort(player, false);
            }
            case REEL_IN -> {
                nibbleTrap(player);
                abort(player, false);
            }
            case IN_GROUND -> abort(player, false);
            default -> abort(player, false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCatch(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL) {
            return;
        }
        CastSession session = sessions.get(player.getUniqueId());
        if (session == null || session.resolved) {
            return;
        }
        if (session.phase == CastSession.Phase.FIGHT && !game.reelEndsFight) {
            // the line holds: the reel does nothing until the fish is tired
            event.setCancelled(true);
            return;
        }
        if (session.phase != CastSession.Phase.STRIKE || !session.inZone()) {
            event.setCancelled(true);
            miss(player, session, event.getHook(), false);
            return;
        }
        land(player, session, event.getHook());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHookEntity(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_ENTITY) {
            return;
        }
        Entity caught = event.getCaught();
        if (caught instanceof Player) {
            event.setCancelled(true);
            FishHook hook = event.getHook();
            if (hook != null && hook.isValid()) {
                try {
                    hook.setHookedEntity(null);
                } catch (NoSuchMethodError ignored) {
                }
                hook.remove();
            }
            abort(event.getPlayer(), false);
            return;
        }
        if (LureSchool.marked(caught, lureKey)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (LureSchool.marked(event.getEntity(), lureKey)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (LureSchool.marked(event.getEntity(), lureKey) || LureSchool.marked(event.getTarget(), lureKey)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (LureSchool.marked(event.getRightClicked(), lureKey)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        abort(event.getPlayer(), false);
        streaks.clear(event.getPlayer().getUniqueId());
        CastHooks current = hooks;
        if (current != null) {
            current.forget(event.getPlayer().getUniqueId());
        }
    }

    void hooks(CastHooks hooks) {
        this.hooks = hooks;
    }

    /** True while the player has a live cast (bobber out). */
    public boolean casting(UUID playerId) {
        return playerId != null && sessions.containsKey(playerId);
    }

    /** Clean catches in a row right now (0 when cooled off). */
    public int streak(UUID playerId) {
        return streaks.current(playerId);
    }

    /** DEV: set a streak outright (heat testing). */
    public void setStreak(UUID playerId, int count) {
        streaks.clear(playerId);
        for (int i = 0; i < Math.max(0, count); i++) {
            streaks.bump(playerId);
        }
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        abort(event.getPlayer(), false);
    }

    void tick() {
        Iterator<Map.Entry<UUID, CastSession>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, CastSession> entry = it.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            CastSession session = entry.getValue();
            if (player == null || !player.isOnline() || session.resolved) {
                session.school.clear();
                hud.hide(entry.getKey());
                it.remove();
                continue;
            }
            FishHook hook = resolveHook(session.hookId);
            if (hook == null || !hook.isValid()) {
                session.school.clear();
                it.remove();
                hud.hide(player);
                continue;
            }
            session.ticks++;
            if (session.phase == CastSession.Phase.WAIT && session.waitingForWater) {
                if (inWater(hook)) {
                    session.waitingForWater = false;
                    session.ticks = 0;
                    settle(player, session, hook);
                    suppressVanillaWait(hook, session.waitLeft);
                } else if (session.ticks >= WATER_SETTLE_TICKS) {
                    session.school.clear();
                    it.remove();
                    hud.hide(player);
                    ActionBarLane.show(player, Component.text(Feed.t(player, "Cast into water.", "Wirf ins Wasser."),
                            NamedTextColor.GRAY));
                    if (hook.isValid()) {
                        hook.remove();
                    }
                } else {
                    // Freeze vanilla bite while the bobber is still in the air / on ground.
                    suppressVanillaWait(hook, Math.max(1, session.waitLeft));
                }
                continue;
            }
            if (!inWater(hook)) {
                session.school.clear();
                it.remove();
                hud.hide(player);
                if (hook.isValid()) {
                    hook.remove();
                }
                continue;
            }
            if (session.phase == CastSession.Phase.WAIT && session.ticks == 8) {
                spawnSchool(session, player, hook);
            }
            if (session.phase == CastSession.Phase.WAIT && session.shut != null) {
                // nothing bites in a water this angler has not opened: the float only rocks
                suppressVanillaWait(hook, HARD_WAIT_TICKS);
                hud.waiting(player, session.ticks, false, streaks.current(entry.getKey()), session.shut);
                continue;
            }
            if (session.phase == CastSession.Phase.WAIT) {
                if (session.waitLeft > 0) {
                    session.waitLeft--;
                }
                session.sinceNibble++;
                if (session.nibbleIndex < session.nibbles.length
                        && session.waitLeft <= session.nibbles[session.nibbleIndex]) {
                    session.nibbleIndex++;
                    nibble(player, session, hook);
                }
                boolean nibbling = session.sinceNibble < NIBBLE_SHOW_TICKS;
                session.school.tick(hook.getLocation(), LureSchool.Swim.WANDER);
                suppressVanillaWait(hook, session.waitLeft);
                int streakNow = streaks.current(entry.getKey());
                CastHooks place = hooks;
                if (place != null && session.ticks % 10 == 1) {
                    session.hudTag = place.waitTag(player, session, hook.getLocation(), streakNow);
                }
                hud.waiting(player, session.ticks, nibbling, streakNow, session.hudTag);
                if (session.ticks % 40 == 20) {
                    // the float rocks: one quiet ring on the water
                    Vfx.ring(hook.getLocation().add(0, 0.05, 0), Vfx.WATER, 0.3d, 10);
                }
                if (session.waitLeft <= 0 && session.ticks > 12) {
                    startApproach(player, hook);
                }
                continue;
            }
            holdBite(hook);
            if (session.phase == CastSession.Phase.APPROACH) {
                // Spawn once per cast. Empty school must not respawn every tick.
                spawnSchool(session, player, hook);
                session.school.chooseBiter(hook.getLocation());
                session.approachTicks++;
                boolean arrived = session.school.tick(hook.getLocation(), LureSchool.Swim.APPROACH);
                // Telegraph: the bar fills as the biter closes in, then reads "ready…" with a tick.
                double distance = session.school.biterDistance(hook.getLocation());
                double closeness = distance < 0.0d
                        ? session.approachTicks / (double) Math.max(1, session.approachLimit)
                        : 1.0d - Math.min(1.0d, distance / 4.5d);
                boolean ready = (distance >= 0.0d && distance < 1.3d)
                        || session.approachTicks >= session.approachLimit - 8;
                if (ready && !session.readyCued) {
                    session.readyCued = true;
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.5f, 1.4f);
                }
                if (session.approachTicks % 6 == 0) {
                    Location wake = session.school.biterLocation(hook.getLocation());
                    if (wake != null) {
                        Vfx.ring(wake.clone().add(0, 0.3, 0), Vfx.WATER, 0.22d, 6);
                    }
                }
                hud.approaching(player, session.approachTicks, closeness, ready, streaks.current(entry.getKey()));
                if (arrived || session.approachTicks >= session.approachLimit || session.school.isEmpty()) {
                    startBite(player, session, hook);
                }
                continue;
            }
            session.school.tick(hook.getLocation(), LureSchool.Swim.NIBBLE);
            if (session.phase == CastSession.Phase.FIGHT) {
                fightTick(player, session, hook, streaks.current(entry.getKey()));
                continue;
            }
            session.advanceMarker(game.markerSpeed * session.temper.marker(), game.fastFactor);
            session.strikeTicks++;
            boolean hot = session.inZone();
            if (hot && !session.enteredZone) {
                session.enteredZone = true;
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.35f, 1.85f);
            }
            if (!hot) {
                session.enteredZone = false;
            }
            boolean slipping = session.slipping();
            if (slipping && !session.slipCued) {
                // Fail telegraph: one low tick so "It let go." is never a surprise.
                session.slipCued = true;
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.45f, 0.7f);
                player.playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_SPLASH, 0.35f, 0.8f);
            }
            hud.striking(player, session.marker, session.zoneStart, session.zoneSize, session.perfectWidth(), hot,
                    slipping, streaks.current(entry.getKey()),
                    session.strikeTicks <= BITE_WORD_TICKS ? session.biteWord : null);
            if (session.strikeTicks >= session.strikeLimit) {
                miss(player, session, hook, true);
            }
        }
    }

    void shutdown() {
        hud.hideAll();
        streaks.clearAll();
        for (CastSession session : sessions.values()) {
            session.school.clear();
        }
        sessions.clear();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(lureKey, PersistentDataType.BYTE)) {
                    entity.remove();
                }
            }
        }
    }

    private void startCast(Player player, FishHook hook) {
        abort(player, false);
        if (hook == null) {
            return;
        }
        CastSession session = new CastSession(hook.getUniqueId(), new LureSchool(lureKey));
        session.waitTotal = FishingSkills.burst(player) ? BURST_WAIT_TICKS
                : game.waitTicks(stats.speed(player), FishingSkills.treeShare(player, "fishing_faster_bites"),
                        ThreadLocalRandom.current().nextDouble());
        session.waitLeft = session.waitTotal;
        sessions.put(player.getUniqueId(), session);
        suppressVanillaWait(hook, session.waitLeft);
    }

    /**
     * Bobber is in the water: the water's temper and the place scale the owned wait (shoals, runs, bait), then the
     * nibbles are set along it.
     */
    private void settle(Player player, CastSession session, FishHook hook) {
        CastHooks place = hooks;
        double factor = 1.0d;
        if (place != null && hook != null) {
            try {
                session.shut = place.closed(player, hook.getLocation());
            } catch (RuntimeException | LinkageError error) {
                plugin.getLogger().warning("Cast hook (closed) failed: " + error);
                session.shut = null;
            }
            if (session.shut != null) {
                // a shut water: the float sits, no nibble, no bite (the isle's gates)
                session.hudTag = session.shut;
                session.nibbles = new int[0];
                session.waitLeft = HARD_WAIT_TICKS;
                return;
            }
            try {
                session.temper = game.temper(place.waterId(player, hook.getLocation()));
                factor = place.settle(player, session, hook.getLocation());
                session.hudTag = place.waitTag(player, session, hook.getLocation(), streaks.current(player.getUniqueId()));
            } catch (RuntimeException | LinkageError error) {
                plugin.getLogger().warning("Cast hook (settle) failed: " + error);
            }
        }
        if (FishingSkills.burst(player)) {
            return;
        }
        if (!(factor > 0.0d)) {
            factor = 1.0d;
        }
        factor = Math.min(2.0d, factor * session.temper.waitFactor());
        if (Math.abs(factor - 1.0d) >= 0.001d) {
            int scaled = (int) Math.round(session.waitTotal * factor);
            session.waitTotal = Math.max(16, Math.min(HARD_WAIT_TICKS, scaled));
            session.waitLeft = session.waitTotal;
        }
        session.nibbles = game.nibbles(session.waitTotal, session.temper.nibbles(), ThreadLocalRandom.current());
    }

    /** The float dips and comes back: a nibble, not the bite. Reeling now is too early. */
    private void nibble(Player player, CastSession session, FishHook hook) {
        session.sinceNibble = 0;
        hook.setVelocity(new Vector(0, -0.14d, 0));
        player.playSound(hook.getLocation(), Sound.ENTITY_FISHING_BOBBER_SPLASH, 0.22f, 1.75f);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.25f, 1.1f);
        Vfx.ring(hook.getLocation().add(0, 0.05, 0), Vfx.WATER, 0.45d, 8);
    }

    /** A reel right after a nibble: the angler fell for it. The cast is over; the streak only if the config says so. */
    private void nibbleTrap(Player player) {
        CastSession session = sessions.get(player.getUniqueId());
        if (session == null || session.phase != CastSession.Phase.WAIT || session.sinceNibble > game.nibbleTrapTicks) {
            return;
        }
        if (game.nibbleBreaksStreak) {
            streaks.reset(player.getUniqueId());
        }
        ActionBarLane.show(player, LEGACY.deserialize(Feed.t(player,
                "§7Too early. §8That was only a nibble.", "§7Zu früh. §8Das war nur ein Zupfer.")));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.4f, 0.7f);
    }

    private void startApproach(Player player, FishHook hook) {
        if (!inWater(hook)) {
            return;
        }
        CastSession session = sessions.get(player.getUniqueId());
        if (session == null) {
            startCast(player, hook);
            session = sessions.get(player.getUniqueId());
        }
        if (session == null) {
            return;
        }
        if (session.waitingForWater) {
            if (!inWater(hook)) {
                return;
            }
            session.waitingForWater = false;
        }
        if (session.phase != CastSession.Phase.WAIT || session.shut != null) {
            return;
        }
        spawnSchool(session, player, hook);
        session.school.chooseBiter(hook != null ? hook.getLocation() : null);
        session.beginApproach(approachTicks);
        CastHooks place = hooks;
        if (place != null && hook != null) {
            try {
                LureLook look = place.biter(player, session, hook.getLocation(), streaks.current(player.getUniqueId()));
                if (look != null) {
                    session.look(look);
                    session.school.dressBiter(hook.getLocation(), look);
                }
            } catch (RuntimeException | LinkageError error) {
                plugin.getLogger().warning("Cast hook (biter) failed: " + error);
            }
        }
        suppressVanillaWait(hook, 0);
        holdBite(hook);
        player.playSound(player.getLocation(), Sound.ENTITY_FISH_SWIM, 0.7f, 1.2f);
    }

    /**
     * The bite: the float goes under, the track lights up under the crosshair. A plain fish is one reel on green;
     * a fish that pulls (the place says so) is fought first.
     */
    private void startBite(Player player, CastSession session, FishHook hook) {
        if (session.phase == CastSession.Phase.STRIKE || session.phase == CastSession.Phase.FIGHT) {
            return;
        }
        double speed = stats.speed(player);
        double catchStat = stats.catchBonus(player);
        int limit = Math.min(110, baseStrikeTicks + (int) Math.round(speed * 0.28d));
        int streak = streaks.current(player.getUniqueId());
        session.beginStrike(catchStat, limit, streak);
        session.yawAtBite = player.getLocation().getYaw();
        CastHooks place = hooks;
        CastHooks.BiteCue cue = null;
        if (place != null && hook != null) {
            try {
                cue = place.bite(player, session, hook.getLocation(), streak);
            } catch (RuntimeException | LinkageError error) {
                plugin.getLogger().warning("Cast hook (bite) failed: " + error);
            }
        }
        if (session.temper.zone() != 0) {
            session.resizeZone(session.temper.zone());
        }
        reelNodes(player, session);
        session.biteWord = cue == null ? null : cue.title();
        if (cue == null || cue.sound() == null) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.4f, 1.6f);
        } else {
            player.playSound(player.getLocation(), cue.sound(), 0.6f, cue.pitch());
        }
        player.playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_SPLASH, 0.7f, 1.25f);
        if (hook != null) {
            splash(hook.getLocation(), false);
        }
        if (session.pull() != CastSession.Pull.NONE && !session.whole()) {
            Minigame.FightShape shape = game.shape(session.pull());
            int extra = (int) Math.round(shape.holdCells() * FishingSkills.treeShare(player, "fishing_easier_reeling"));
            session.fight = new Fight(shape, StrikeBar.SIZE, extra, ThreadLocalRandom.current());
            session.phase = CastSession.Phase.FIGHT;
            session.enteredZone = true;
        }
    }

    /** One tick of the tug: the window follows the angler's eyes, the grip decides. */
    private void fightTick(Player player, CastSession session, FishHook hook, int streak) {
        Fight fight = session.fight;
        Fight.State state = fight.tick(Fight.view(session.yawAtBite, player.getLocation().getYaw(), game.viewDegrees));
        boolean on = fight.on();
        if (on != session.enteredZone) {
            session.enteredZone = on;
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.4f, on ? 1.6f : 0.7f);
        }
        if (fight.ticks() % 12 == 0) {
            player.playSound(hook.getLocation(), Sound.ENTITY_FISHING_BOBBER_SPLASH, 0.3f, on ? 1.3f : 0.9f);
            Vfx.ring(hook.getLocation().add(0, 0.05, 0), on ? Vfx.PALE : Vfx.WATER, 0.6d, 8);
        }
        if (state == Fight.State.LOST) {
            miss(player, session, hook, true);
            return;
        }
        if (state == Fight.State.WON) {
            session.beginReelAfterFight(game.tiredCells);
            session.biteWord = Feed.t(player, "§aIt's tired!", "§aEr ist müde!");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.5f, 1.8f);
            player.playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_SPLASH, 0.6f, 1.2f);
            splash(hook.getLocation(), false);
            return;
        }
        hud.fighting(player, fight.fishCell(), fight.holdFrom(), fight.holdSize(), fight.grip(), on,
                session.pull() == CastSession.Pull.GIANT, fight.ticks() <= BITE_WORD_TICKS ? session.biteWord : null, streak);
    }

    /**
     * Fishing tree at the bite: Easy Catch now and then makes the whole bar green; otherwise Easier Reeling widens the
     * window by its share (a part cell rounds up by chance, so on average it is exactly that much bigger).
     */
    private static void reelNodes(Player player, CastSession session) {
        if (FishingSkills.roll(player, "fishing_easy_catch")) {
            session.wholeBar();
            FishingSkills.noteNode(player, "fishing_easy_catch", "Reel in any time", "Jederzeit einholen");
            return;
        }
        double cells = session.zoneSize() * FishingSkills.treeShare(player, "fishing_easier_reeling");
        int grow = (int) Math.floor(cells);
        if (ThreadLocalRandom.current().nextDouble() < cells - grow) {
            grow++;
        }
        if (grow > 0) {
            session.resizeZone(grow);
        }
    }

    private void land(Player player, CastSession session, FishHook hook) {
        session.resolved = true;
        sessions.remove(player.getUniqueId());
        hud.hideBarOnly(player);
        boolean perfect = session.onPerfect();
        int streak = streaks.bump(player.getUniqueId());
        Location at = hook != null ? hook.getLocation() : player.getLocation();
        plugin.getServer().getScheduler().runTaskLater(plugin, session.school::clear, 50L);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.18f, 1.8f);
        player.playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 0.7f, 1.35f);
        if (perfect) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.6f, 2.0f);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.35f);
        }
        if (hook != null) {
            splash(at, perfect);
        }
        announceStreak(player, streak);
        UUID id = player.getUniqueId();
        Location hookAt = at.clone();
        // Items pays the catch + base XP at MONITOR this tick — land the reward line after it.
        plugin.getServer().getScheduler().runTask(plugin, () -> rewardBeat(id, session, hookAt, perfect, streak));
    }

    /**
     * Reward beat: bonus XP, then one note in the Feed (the left column): the fish and its weight where the place
     * knows them, how clean the reel was, the Fishing skill's bar. The same note is rewritten catch after catch.
     */
    private void rewardBeat(UUID id, CastSession session, Location hookAt, boolean perfect, int streak) {
        Player player = Bukkit.getPlayer(id);
        if (player == null || !player.isOnline()) {
            return;
        }
        int bonus = (perfect ? game.perfectXp : 0) + Math.min(game.streakXpCap, streak / 2);
        FishingSkills.bonus(player, bonus);
        String placeLine = null;
        CastHooks place = hooks;
        if (place != null) {
            try {
                placeLine = place.landed(player, session, hookAt, perfect, streak);
            } catch (RuntimeException | LinkageError error) {
                plugin.getLogger().warning("Cast hook (landed) failed: " + error);
            }
        }
        String reel = resultWord(player, perfect) + StrikeBar.streakTag(streak);
        boolean named = placeLine != null && !placeLine.isBlank();
        Feed.tally(player, "fishing.catch", BarChrome.Icon.FISH, perfect ? NamedTextColor.GOLD : NamedTextColor.AQUA,
                Feed.TICKS, named ? placeLine : reel, named ? reel : null, FishingSkills.credit(player));
    }

    private static String resultWord(Player player, boolean perfect) {
        return perfect ? Feed.t(player, "§6Perfect reel", "§6Perfekt eingeholt")
                : Feed.t(player, "§bOn the line", "§bAm Haken");
    }

    /** Streak steps are news for the Feed, not for chat. */
    private static void announceStreak(Player player, int streak) {
        if (streak == StrikeBar.HOT_STREAK) {
            Feed.note(player, BarChrome.Icon.STAR, NamedTextColor.GOLD, Feed.LONG_TICKS,
                    Feed.t(player, "§6Hot water ✦5", "§6Heißes Wasser ✦5"),
                    Feed.t(player, "§7Five clean in a row", "§7Fünf sauber in Folge"),
                    Feed.t(player, "§7The window is one cell wider", "§7Das Fenster ist ein Feld breiter"));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.5f);
        } else if (streak > StrikeBar.HOT_STREAK && streak % 10 == 0) {
            Feed.note(player, BarChrome.Icon.STAR, NamedTextColor.GOLD, Feed.LONG_TICKS,
                    Feed.t(player, "§6" + streak + " clean catches", "§6" + streak + " saubere Fänge"),
                    Feed.t(player, "§7The dock is taking bets on you", "§7Am Steg wird schon auf dich gewettet"));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.7f);
        }
    }

    private void miss(Player player, CastSession session, FishHook hook, boolean timeout) {
        session.resolved = true;
        sessions.remove(player.getUniqueId());
        hud.hideBarOnly(player);
        Location at = hook != null ? hook.getLocation() : player.getLocation();
        boolean forgiven = false;
        CastHooks place = hooks;
        if (place != null) {
            try {
                forgiven = place.missed(player, session, at, timeout, streaks.current(player.getUniqueId()));
            } catch (RuntimeException | LinkageError error) {
                plugin.getLogger().warning("Cast hook (missed) failed: " + error);
            }
        }
        if (!forgiven) {
            forgiven = streakSaver(player);
        }
        int lost = forgiven ? 0 : streaks.reset(player.getUniqueId());
        session.school.scatter(at);
        plugin.getServer().getScheduler().runTaskLater(plugin, session.school::clear, 16L);
        boolean tug = session.phase == CastSession.Phase.FIGHT;
        String line = timeout
                ? tug ? Feed.t(player, "It tore free.", "Er hat sich losgerissen.")
                        : Feed.t(player, "It let go.", "Er hat losgelassen.")
                : tooSoonOrLate(player, session);
        int kept = forgiven ? streaks.current(player.getUniqueId()) : 0;
        String lostTag = kept >= 2
                ? " §8· §7" + Feed.t(player, "streak", "Serie") + " §e✦" + kept + " §a" + Feed.t(player, "kept", "gehalten")
                : lost >= 2
                ? " §8· §7" + Feed.t(player, "streak", "Serie") + " §e✦" + lost + " §7" + Feed.t(player, "lost", "verloren")
                : "";
        ActionBarLane.show(player, LEGACY.deserialize("§7" + line + lostTag));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.55f, timeout ? 0.6f : 0.45f);
        player.playSound(player.getLocation(), Sound.ENTITY_FISH_SWIM, 0.8f, 1.1f);
        if (hook != null && hook.isValid()) {
            Vfx.ring(hook.getLocation().add(0, 0.05, 0), Vfx.ASH, 0.7d, 10);
            hook.remove();
        }
    }

    /** Streak Saver: the running streak survives this many misses. True when it kept the streak. */
    private boolean streakSaver(Player player) {
        int allowed = (int) Math.round(FishingSkills.tree(player, "fishing_streak_saver"));
        UUID id = player.getUniqueId();
        if (!streaks.spare(id, allowed)) {
            return false;
        }
        int left = streaks.spareLeft(id, allowed);
        String en = left == 0 ? "Streak kept, no spare miss left"
                : "Streak kept, " + left + (left == 1 ? " more miss spared" : " more misses spared");
        String de = left == 0 ? "Serie gehalten, kein Fehlschlag mehr frei"
                : "Serie gehalten, noch " + left + (left == 1 ? " Fehlschlag frei" : " Fehlschläge frei");
        FishingSkills.noteNode(player, "fishing_streak_saver", en, de);
        return true;
    }

    private void abort(Player player, boolean message) {
        CastSession session = sessions.remove(player.getUniqueId());
        if (session == null) {
            // Nothing live — drop bar/lease only, keep the last catch's reward line readable.
            hud.hide(player.getUniqueId());
            return;
        }
        hud.hide(player);
        session.school.clear();
        if (message) {
            ActionBarLane.clear(player);
        }
    }

    private void spawnSchool(CastSession session, Player player, FishHook hook) {
        if (session == null || hook == null || session.schoolSpawned || !session.school.isEmpty()) {
            return;
        }
        session.schoolSpawned = true;
        int count = streaks.current(player.getUniqueId()) >= StrikeBar.HOT_STREAK ? 2 : 1;
        CastHooks place = hooks;
        if (place != null) {
            count += Math.max(0, place.extraLures(player, session, hook.getLocation()));
        }
        double catchStat = stats.catchBonus(player);
        if (catchStat >= 20.0d) {
            count++;
        }
        if (catchStat >= 70.0d) {
            count++;
        }
        session.school.spawn(hook.getLocation(), count);
    }

    private static void holdBite(FishHook hook) {
        if (hook == null || !hook.isValid()) {
            return;
        }
        Vector vel = hook.getVelocity();
        if (vel.lengthSquared() > 0.0004d) {
            hook.setVelocity(new Vector(0, 0, 0));
        }
        try {
            hook.setMinLureTime(40);
            hook.setMaxLureTime(80);
        } catch (NoSuchMethodError ignored) {
        }
        keepNibble(hook);
    }

    private static void keepNibble(FishHook hook) {
        try {
            Object handle = hook.getClass().getMethod("getHandle").invoke(hook);
            resolveNibbleFields(handle.getClass());
            if (nibbleField != null) {
                int nibble = nibbleField.getInt(handle);
                if (nibble < 20) {
                    nibbleField.setInt(handle, 40);
                }
            }
            if (bitingField != null && !bitingField.getBoolean(handle)) {
                bitingField.setBoolean(handle, true);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void resolveNibbleFields(Class<?> type) {
        if (nibbleLookupDone) {
            return;
        }
        Class<?> cursor = type;
        while (cursor != null && (nibbleField == null || bitingField == null)) {
            for (Field field : cursor.getDeclaredFields()) {
                String name = field.getName();
                if (nibbleField == null && field.getType() == int.class
                        && ("nibble".equals(name) || "hookCountdown".equals(name))) {
                    field.setAccessible(true);
                    nibbleField = field;
                } else if (bitingField == null && field.getType() == boolean.class
                        && ("biting".equals(name) || "caughtFish".equals(name))) {
                    field.setAccessible(true);
                    bitingField = field;
                }
            }
            cursor = cursor.getSuperclass();
        }
        nibbleLookupDone = true;
    }

    private static String tooSoonOrLate(Player player, CastSession session) {
        boolean coin = ThreadLocalRandom.current().nextBoolean();
        if (session.phase == CastSession.Phase.FIGHT) {
            return Feed.t(player, "Too early. Tire it first.", "Zu früh. Erst müde machen.");
        }
        if (session.phase != CastSession.Phase.STRIKE) {
            return coin ? Feed.t(player, "Too early.", "Zu früh.") : Feed.t(player, "Not yet.", "Noch nicht.");
        }
        if (session.marker < session.zoneStart) {
            return coin ? Feed.t(player, "Too early.", "Zu früh.")
                    : Feed.t(player, "It spat the hook.", "Er hat den Haken ausgespuckt.");
        }
        return coin ? Feed.t(player, "Too late.", "Zu spät.") : Feed.t(player, "Gone.", "Weg.");
    }

    private static void suppressVanillaWait(FishHook hook, int ownedLeft) {
        if (hook == null || !hook.isValid()) {
            return;
        }
        hook.setSkyInfluenced(false);
        hook.setRainInfluenced(false);
        hook.setApplyLure(false);
        int cap = Math.max(1, HARD_WAIT_TICKS);
        hook.setMinWaitTime(1);
        hook.setMaxWaitTime(cap);
        try {
            hook.setWaitTime(1, cap);
        } catch (NoSuchMethodError ignored) {
        }
        int wait = Math.max(0, hook.getWaitTime());
        int target;
        if (ownedLeft > 0) {
            target = Math.max(1, Math.min(cap, ownedLeft));
        } else if (wait > 1) {
            // Do not park on 0: vanilla re-rolls 100-600 when wait is 0 before lure starts.
            target = 1;
        } else {
            target = wait;
        }
        if (wait != target && target > 0) {
            hook.setWaitTime(target);
        }
        try {
            int bite = hook.getTimeUntilBite();
            if (bite > 30) {
                hook.setTimeUntilBite(24);
            }
        } catch (RuntimeException ignored) {
        }
    }

    private static FishHook resolveHook(UUID id) {
        if (id == null) {
            return null;
        }
        Entity entity = Bukkit.getEntity(id);
        return entity instanceof FishHook hook ? hook : null;
    }

    private static boolean inWater(FishHook hook) {
        if (hook == null || !hook.isValid()) {
            return false;
        }
        try {
            if (hook.isInOpenWater() || hook.isInWater()) {
                return true;
            }
        } catch (NoSuchMethodError ignored) {
        }
        Location loc = hook.getLocation();
        if (loc.getWorld() == null) {
            return false;
        }
        Material type = loc.getBlock().getType();
        if (type == Material.WATER || type == Material.BUBBLE_COLUMN) {
            return true;
        }
        Material below = loc.clone().add(0, -0.2, 0).getBlock().getType();
        return below == Material.WATER || below == Material.BUBBLE_COLUMN;
    }

    /** The water breaks: a pale ring and a wave running out from the float; gold when the reel was perfect. */
    private static void splash(Location at, boolean perfect) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        Location surface = at.clone().add(0, 0.05, 0);
        Vfx.ring(surface, Vfx.PALE, 0.8d, 9);
        Vfx.wave(surface, perfect ? Vfx.GOLD : Vfx.WATER, 1.5d, 14);
        if (perfect) {
            Vfx.burst(at.clone().add(0, 0.5, 0), Vfx.GOLD, 0.7d, 10);
        }
    }
}
