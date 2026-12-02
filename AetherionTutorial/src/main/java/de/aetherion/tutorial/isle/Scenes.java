package de.aetherion.tutorial.isle;

import de.aetherion.core.api.Vfx;
import de.aetherion.core.exile.CineCam;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.Txt;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;

import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The three moments the isle takes the wheel: the flight in before sunrise, the sunrise the first bell brings, and
 * the ferry casting off. Everything else on Morningbell is the player's own to walk.
 *
 * <p>A flight is a handful of keys (where the lens is, what it looks at). The lens glides along one smooth curve
 * through them at an even pace that eases in and out, and it is timed by the clock, not by server ticks: a tick
 * that comes late does not make the picture stop and jump. Before the first flight starts the film waits inside
 * the mist until the ground it will fly over has reached the player's client; a flight over land that is still
 * arriving is what made the first seconds stutter. Sunrise is no flight at all: the player rang the bell, so the
 * player watches it happen from where they stand.
 */
final class Scenes {

    private static final Particle.DustOptions BELL_GOLD = new Particle.DustOptions(Color.fromRGB(255, 214, 120), 1.4f);
    /** Samples per stretch between two keys when the curve is measured. */
    private static final int SAMPLES = 24;

    /** One key of a flight: the lens is at {@code pos} and looks at {@code look}. */
    private record Key(Vector pos, Vector look) {
    }

    private final class Flight {
        final Player player;
        final Session session;
        final List<Key> keys = new ArrayList<>();
        final TreeMap<Integer, Runnable> cues = new TreeMap<>();
        /** Length of the film in ticks (of 50 ms). */
        int ticks = 200;
        /** Where the player stands when the flight is over (null = the caller moves them on). */
        Location feet;
        Runnable done;
        CineCam cam;
        /** Clock time of the first frame, -1 while the film waits. */
        long startMs = -1L;
        int waited;
        int ready;
        /** Ticks the lens has stood on ground that is not loaded yet. */
        int blind;
        int firedUpTo = -1;
        boolean white;
        boolean keepLens;
        /** Wait for the ground along the way before the first frame (the flight in). */
        boolean preload;
        Set<Long> chunks;
        // the curve, measured once
        double[] cumulative;
        Vector[] points;
        double[] param;
        float yaw = Float.NaN;
        float pitch;

        Flight(Player player, Session session) {
            this.player = player;
            this.session = session;
        }

        void key(double x, double y, double z, double lx, double ly, double lz) {
            keys.add(new Key(new Vector(x, y, z), new Vector(lx, ly, lz)));
        }

        void cue(int at, Runnable what) {
            cues.merge(at, what, (a, b) -> () -> {
                a.run();
                b.run();
            });
        }

        /** Measures the curve: points along it, their distance from the start, and where between the keys they lie. */
        void measure() {
            int n = keys.size();
            List<Vector> pts = new ArrayList<>();
            List<Double> par = new ArrayList<>();
            for (int i = 0; i < n - 1; i++) {
                Vector p0 = keys.get(Math.max(0, i - 1)).pos();
                Vector p1 = keys.get(i).pos();
                Vector p2 = keys.get(i + 1).pos();
                Vector p3 = keys.get(Math.min(n - 1, i + 2)).pos();
                for (int k = 0; k < SAMPLES; k++) {
                    double s = k / (double) SAMPLES;
                    pts.add(spline(p0, p1, p2, p3, s));
                    par.add(i + s);
                }
            }
            pts.add(keys.get(n - 1).pos().clone());
            par.add((double) (n - 1));
            points = pts.toArray(new Vector[0]);
            param = new double[points.length];
            cumulative = new double[points.length];
            for (int i = 0; i < points.length; i++) {
                param[i] = par.get(i);
                if (i > 0) {
                    cumulative[i] = cumulative[i - 1] + points[i].distance(points[i - 1]);
                }
            }
        }
    }

    private static final class Sunrise {
        final Session session;
        final Runnable done;
        int tick;

        Sunrise(Session session, Runnable done) {
            this.session = session;
            this.done = done;
        }
    }

    private final TutorialPlugin plugin;
    private final Isle isle;
    private final Map<UUID, Flight> flights = new HashMap<>();
    private final Map<UUID, Sunrise> sunrises = new HashMap<>();
    /** Players the ferry is carrying off: tick the hop was asked for (to notice a crossing that never happened). */
    private final Map<UUID, Long> sailing = new HashMap<>();

    Scenes(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
    }

    // ------------------------------------------------------------------ the flight in

    /** Where the flight in begins: a newcomer's very first position on the server (so nothing is loaded twice). */
    Location flightStart() {
        Location harbour = at("ferry_deck", 31, 66, 94);
        Location look = harbour.clone().add(-2, 3, -4);
        Location start = new Location(isle.world(), harbour.getX() + 22, harbour.getY() + 8.5, harbour.getZ() + 44);
        start.setDirection(look.toVector().subtract(start.toVector()));
        return start;
    }

    /**
     * Before sunrise: in over the dark water, past the harbour lanterns and the sleeping village, up to the bell
     * hill, and into the player's own eyes on the Landing.
     */
    void arrive(Player player, Session session, Runnable done) {
        Location landing = isle.marks().at(isle.world(), "arrival");
        Location bell = isle.marks().at(isle.world(), "bell");
        if (landing == null) {
            done.run();
            return;
        }
        if (bell != null) {
            landing.setYaw(yaw(landing, bell));
            landing.setPitch(-8f);
        }
        if (!plugin.getConfig().getBoolean("isle.flights", true) || player.getGameMode() == GameMode.CREATIVE) {
            player.teleport(landing);
            done.run();
            return;
        }
        Location harbour = at("ferry_deck", 31, 66, 94);
        Location village = at("village_square", 36, 67, 51);
        Location forge = at("wheel", 10, 69, 11);
        Location belfry = at("bell_big", -62, 112, -51);
        Location start = flightStart();
        Flight f = new Flight(player, session);
        f.feet = landing;
        f.done = done;
        f.white = true;
        f.preload = true;
        f.ticks = Math.max(200, plugin.getConfig().getInt("isle.flight-ticks", 310));
        double hx = harbour.getX();
        double hz = harbour.getZ();
        // over the sea, low, the harbour lights ahead
        f.key(start.getX(), start.getY(), start.getZ(), hx - 2, harbour.getY() + 3, hz - 4);
        f.key(hx + 9, harbour.getY() + 10, hz + 14, hx - 4, harbour.getY() + 5, hz - 22);
        // over the quay and the village roofs
        f.key(village.getX() - 1, village.getY() + 19, village.getZ() + 12, forge.getX() + 2, forge.getY() + 9, forge.getZ() + 2);
        // up the valley, the hill ahead
        f.key(forge.getX() - 3, forge.getY() + 28, forge.getZ() - 10, belfry.getX(), belfry.getY() - 4, belfry.getZ());
        f.key(landing.getX() + 16, landing.getY() + 10, landing.getZ() + 9, belfry.getX(), belfry.getY() - 5, belfry.getZ());
        // and down into the newcomer's own eyes
        Vector ahead = landing.getDirection().multiply(8.0);
        f.key(landing.getX(), landing.getY() + 1.62, landing.getZ(),
                landing.getX() + ahead.getX(), landing.getY() + 1.62 + ahead.getY(), landing.getZ() + ahead.getZ());
        int t = f.ticks;
        // captions are subtitles: they grow with the client's GUI scale, so each stays short enough for any of them
        f.cue(t * 6 / 100, () -> caption(player, Txt.t(player, "Nobody sails unprepared.",
                "Niemand segelt unvorbereitet."), 80));
        f.cue(t * 42 / 100, () -> caption(player, Txt.t(player, "Every newcomer wakes here.",
                "Jeder Neue wacht hier auf."), 70));
        f.cue(t * 74 / 100, () -> caption(player, Txt.t(player, "The hour before sunrise.",
                "Die Stunde vor Sonnenaufgang."), 55));
        f.cue(2, () -> player.playSound(player.getLocation(), Sound.AMBIENT_UNDERWATER_EXIT, SoundCategory.AMBIENT, 0.35f, 0.6f));
        f.cue(t * 14 / 100, () -> player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, SoundCategory.AMBIENT, 0.25f, 0.7f));
        start(f);
    }

    // ------------------------------------------------------------------ sunrise

    /** The first bell: three tolls, and the sun comes up over the island while the player looks on. */
    void sunrise(Player player, Session session, Runnable done) {
        if (sunrises.containsKey(player.getUniqueId())) {
            return;
        }
        session.scene = true;
        Guide.hide(player, session);
        sunrises.put(player.getUniqueId(), new Sunrise(session, done));
    }

    private boolean tickSunrise(Player player, Sunrise sun) {
        int t = sun.tick++;
        long dawn = plugin.getConfig().getLong("isle.dawn-time", 22900L);
        long morning = plugin.getConfig().getLong("isle.morning-time", 450L);
        long span = ((morning - dawn) % 24000L + 24000L) % 24000L;
        int rise = 150;
        double u = Math.min(1.0, t / (double) rise);
        double eased = u * u * (3.0 - 2.0 * u);
        player.setPlayerTime((dawn + Math.round(span * eased)) % 24000L, false);
        Location bell = isle.marks().at(isle.world(), "bell");
        Location big = isle.marks().at(isle.world(), "bell_big");
        Location from = bell != null ? bell : player.getLocation();
        if (t == 0 || t == 44 || t == 88) {
            float pitch = t == 0 ? 0.9f : t == 44 ? 0.8f : 0.7f;
            player.playSound(from, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 2.2f, pitch);
            player.playSound(from, Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 1.0f, pitch);
            if (big != null) {
                // the great bell in the tower answers
                player.playSound(big, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 4.0f, 0.5f);
            }
            // a ring of light runs out from the bell over the ground with every toll, and a glint where it hangs
            Location ground = from.clone().add(0.0, -1.55, 0.0);
            if (Vfx.active()) {
                Vfx.only(player, () -> {
                    Vfx.ring(ground, Guide.GOLD, 26.0, 40);
                    Vfx.ring(ground.clone().add(0.0, 0.03, 0.0), Guide.GOLD_SOFT, 9.0, 22);
                    Vfx.burst(from, Guide.GOLD_SOFT, 2.4, 12);
                });
            } else {
                for (int i = 0; i < 40; i++) {
                    double a = (Math.PI * 2.0 * i) / 40;
                    player.spawnParticle(Particle.DUST, ground.getX() + Math.cos(a) * 3.0, ground.getY() + 0.1,
                            ground.getZ() + Math.sin(a) * 3.0, 1, 0.0, 0.05, 0.0, 0.0, BELL_GOLD);
                }
            }
        }
        if (t == 50) {
            Guide.place(player, "MORNINGBELL", Txt.t(player, "§7where everyone starts", "§7wo alle anfangen"));
        }
        if (t == 96) {
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.3f, 1.3f);
        }
        if (t < rise + 10) {
            return true;
        }
        sun.session.morning = true;
        sun.session.scene = false;
        isle.rules().applyTime(player, sun.session);
        sun.done.run();
        return false;
    }

    // ------------------------------------------------------------------ the ferry

    /** Cast off: the island falls behind in the morning light, the mist takes the view, the mainland is next. */
    void depart(Player player, Session session) {
        Location deck = at("ferry_deck", 31, 65, 94);
        Location pier = at("pier_head", 24, 65, 97);
        Location village = at("village_square", 36, 67, 51);
        Location post = isle.marks().at(isle.world(), "bell_post");
        Location seaward = deck.clone();
        seaward.setYaw(0f);
        seaward.setPitch(-4f);
        Flight f = new Flight(player, session);
        f.feet = seaward;
        f.keepLens = true;
        f.ticks = 140;
        double dx = deck.getX();
        double dz = deck.getZ();
        f.key(pier.getX() - 7, pier.getY() + 4.5, pier.getZ() + 6, dx + 1, deck.getY() + 4, dz - 2);
        f.key(pier.getX() - 10, pier.getY() + 8, pier.getZ() + 24, dx, deck.getY() + 5, dz - 6);
        f.key(pier.getX() - 12, pier.getY() + 17, pier.getZ() + 58, village.getX(), village.getY() + 14, village.getZ());
        Location toll = post != null ? post : pier;
        for (int at : new int[] {4, 34, 64}) {
            f.cue(at, () -> {
                player.playSound(toll, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 4.0f, 0.75f);
                player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 0.5f, 0.75f);
            });
        }
        // the words of the farewell are captions of the film, not chat lines (Robb, 2026-12-01: less chat)
        f.cue(6, () -> caption(player, Txt.t(player, "§3Captain Wim§7: §fCast off! Next stop: Anker Harbour.",
                "§3Kapitän Wim§7: §fLeinen los! Nächster Halt: Anker Harbour."), 20));
        f.cue(12, () -> player.playSound(player.getLocation(), Sound.ENTITY_BOAT_PADDLE_WATER, SoundCategory.AMBIENT, 0.8f, 0.7f));
        f.cue(30, () -> caption(player, Txt.t(player, "Nobody sails unprepared.", "Niemand segelt unvorbereitet."), 24));
        f.cue(56, () -> caption(player, Txt.t(player, "§eOda§7: §fGo well, {player}. The bell will ring for you again.",
                "§eOda§7: §fGeh gut, {player}. Die Glocke läutet wieder für dich."), 26));
        f.cue(84, () -> caption(player, Txt.t(player, "§eYou are prepared, {player}.", "§eDu bist vorbereitet, {player}."), 50));
        // the mist closes in
        for (int i = 0; i < 5; i++) {
            int alpha = 70 + i * 22;
            f.cue(98 + i * 8, () -> {
                if (f.cam != null) {
                    f.cam.addWhite(1, alpha);
                }
            });
        }
        f.done = () -> {
            isle.director().graduate(player, session);
            sailing.put(player.getUniqueId(), (long) org.bukkit.Bukkit.getCurrentTick());
            if (!plugin.toMain(player, "")) {
                // nothing left this server: the pier it is
                sailing.put(player.getUniqueId(), (long) org.bukkit.Bukkit.getCurrentTick() - 1000L);
            }
        };
        start(f);
    }

    /** The crossing did not happen (the main world is closed): back on the pier, nothing lost. */
    private void ashore(Player player, Session session) {
        Flight f = flights.remove(player.getUniqueId());
        Location pier = at("pier_head", 24, 65, 97);
        if (f != null && f.cam != null) {
            f.cam.end(pier, GameMode.SURVIVAL);
        } else if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(GameMode.SURVIVAL);
            player.teleport(pier);
        }
        session.scene = false;
        pet(player, false);
        isle.director().stranded(player, session);
    }

    // ------------------------------------------------------------------ running flights

    private void start(Flight f) {
        Flight old = flights.put(f.player.getUniqueId(), f);
        if (old != null && old.cam != null) {
            old.cam.remove();
        }
        f.measure();
        f.session.scene = true;
        Guide.hide(f.player, f.session);
        f.player.closeInventory();
        Key first = f.keys.get(0);
        // The lens must stand on loaded ground from its first tick. The flight in starts far out at sea: when that
        // chunk was still on its way (a staff reset a second after a join), the lens counted as gone, the film was
        // dropped, and the player hung over the water as a spectator with no way on.
        int cx = first.pos().getBlockX() >> 4;
        int cz = first.pos().getBlockZ() >> 4;
        isle.world().getChunkAt(cx, cz);
        isle.world().addPluginChunkTicket(cx, cz, plugin);
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> isle.world().removePluginChunkTicket(cx, cz, plugin), 400L);
        // the pet would fly along with the player's body and stand in the picture: it waits outside the film
        pet(f.player, true);
        f.cam = CineCam.start(plugin, f.player, pose(first.pos(), first.look()), 3);
        if (f.white) {
            f.cam.addWhite(4, 235);
        }
        if (f.preload) {
            f.chunks = corridor(f);
            // one quiet line inside the mist: the wait is part of the film, not a loading screen
            caption(f.player, Txt.t(f.player, "§7Morningbell", "§7Morningbell"), 60);
        }
    }

    /**
     * The ground that has to be on the client before the first frame: everything the server will send to somebody
     * standing where the film begins (a circle of chunks about the lens, no wider than the player's own view
     * distance). What lies further along the way arrives while the lens flies, at the far edge, as on any walk.
     */
    private Set<Long> corridor(Flight f) {
        Set<Long> out = new HashSet<>();
        int reach = Math.max(3, Math.min(16, plugin.getConfig().getInt("isle.flight-preload-chunks", 10)));
        try {
            reach = Math.min(reach, f.player.getClientViewDistance() - 1);
            reach = Math.min(reach, f.player.getSendViewDistance() - 1);
        } catch (Throwable ignored) {
            // an API without these: the configured reach stands
        }
        reach = Math.max(2, reach);
        int cx = f.points[0].getBlockX() >> 4;
        int cz = f.points[0].getBlockZ() >> 4;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz <= reach * reach) {
                    out.add(chunkKey(cx + dx, cz + dz));
                }
            }
        }
        return out;
    }

    private static long chunkKey(int x, int z) {
        return ((long) x & 0xffffffffL) | (((long) z & 0xffffffffL) << 32);
    }

    /** Share of the film's ground that has reached the client (1 when nothing is asked for). */
    private static double sent(Flight f) {
        if (f.chunks == null || f.chunks.isEmpty()) {
            return 1.0;
        }
        int have = 0;
        try {
            for (long key : f.chunks) {
                if (f.player.isChunkSent(key)) {
                    have++;
                }
            }
        } catch (Throwable ex) {
            return 1.0;
        }
        return have / (double) f.chunks.size();
    }

    void tick() {
        if (!sunrises.isEmpty()) {
            Iterator<Map.Entry<UUID, Sunrise>> it = sunrises.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Sunrise> e = it.next();
                Player player = org.bukkit.Bukkit.getPlayer(e.getKey());
                if (player == null || !player.isOnline() || !tickSunrise(player, e.getValue())) {
                    it.remove();
                }
            }
        }
        if (!sailing.isEmpty()) {
            long now = org.bukkit.Bukkit.getCurrentTick();
            Iterator<Map.Entry<UUID, Long>> it = sailing.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Long> e = it.next();
                Player player = org.bukkit.Bukkit.getPlayer(e.getKey());
                if (player == null || !player.isOnline()) {
                    it.remove();
                    continue;
                }
                if (now - e.getValue() > 240L) {
                    it.remove();
                    Session session = isle.director().of(player);
                    if (session != null) {
                        ashore(player, session);
                    }
                }
            }
        }
        if (flights.isEmpty()) {
            return;
        }
        for (Flight f : new ArrayList<>(flights.values())) {
            step(f);
        }
    }

    private void step(Flight f) {
        Player player = f.player;
        if (player.isOnline() && f.cam != null && !f.cam.valid() && !f.cam.entity().isDead() && f.blind < 60) {
            // the lens is alive, only its ground is not loaded yet: the player is brought to it and the film waits
            f.blind++;
            Location lens = f.cam.entity().getLocation();
            if (player.getWorld() != lens.getWorld() || player.getLocation().distanceSquared(lens) > 0.25) {
                player.teleport(lens);
            }
            return;
        }
        if (!player.isOnline() || f.cam == null || !f.cam.valid()) {
            flights.remove(player.getUniqueId());
            if (f.cam != null) {
                f.cam.remove();
            }
            if (player.isOnline()) {
                lost(f);
            }
            return;
        }
        f.blind = 0;
        f.cam.hold();
        if (f.startMs < 0L) {
            f.waited++;
            if (!f.cam.attached() && f.waited < 100) {
                // the lens's ground is still on its way to the client: the film waits inside the mist
                return;
            }
            if (f.preload) {
                // the island has to be there before the mist lifts: the ground along the whole way, and a moment
                // more for the client to build what it was sent (2026-11-30: a friend's older PC still showed holes
                // after 97 % and 1.2 s; now all of it and 2.5 s, 14 s at most)
                int patience = Math.max(60, plugin.getConfig().getInt("isle.flight-preload-ticks", 280));
                int settle = Math.max(10, plugin.getConfig().getInt("isle.flight-preload-settle", 50));
                if (sent(f) >= 0.995) {
                    f.ready++;
                } else {
                    f.ready = 0;
                }
                if (f.ready < settle && f.waited < patience) {
                    return;
                }
                if (plugin.getConfig().getBoolean("isle.flight-debug", false)) {
                    plugin.getLogger().info("[Morningbell] flight of " + player.getName() + " starts after " + f.waited
                            + " ticks in the mist, " + Math.round(sent(f) * 100.0) + "% of " + f.chunks.size() + " chunks sent");
                }
            }
            f.startMs = System.currentTimeMillis();
            if (f.white) {
                f.cam.clearWhite(40);
            }
        }
        double elapsed = (System.currentTimeMillis() - f.startMs) / 50.0;
        // every cue up to now, in order, each once (a late tick skips none)
        int upTo = (int) Math.floor(elapsed);
        Map<Integer, Runnable> due = f.cues.subMap(f.firedUpTo, false, upTo, true);
        if (!due.isEmpty()) {
            for (Runnable cue : new ArrayList<>(due.values())) {
                cue.run();
            }
        }
        f.firedUpTo = Math.max(f.firedUpTo, upTo);
        if (elapsed >= f.ticks) {
            flights.remove(player.getUniqueId());
            f.cam.frame(poseAt(f, f.ticks));
            if (f.keepLens) {
                // the lens stays on (inside the mist) until the server lets go; the caller owns what comes next
                flights.put(player.getUniqueId(), hold(f));
            } else {
                f.cam.end(f.feet, GameMode.SURVIVAL);
                f.session.scene = false;
                pet(player, false);
            }
            if (f.done != null) {
                f.done.run();
            }
            return;
        }
        // one tick ahead: the lens glides to each frame over the next ticks, so it should aim where the film will be
        f.cam.frame(poseAt(f, Math.min(f.ticks, elapsed + 1.0)));
    }

    /**
     * The lens died under a running film (its chunk went, something removed it). The player gets their body back
     * where the film would have set them down, and the lesson goes on as if it had ended: nobody is ever left
     * hanging in a camera that is not there.
     */
    private void lost(Flight f) {
        Player player = f.player;
        plugin.getLogger().warning("[Morningbell] the camera of " + player.getName() + " was lost (step "
                + f.session.step + "): the film ends here.");
        body(player, f.feet != null ? f.feet : isle.marks().at(isle.world(), "arrival"));
        f.session.scene = false;
        pet(player, false);
        if (f.done != null) {
            f.done.run();
        }
    }

    private static void body(Player player, Location feet) {
        if (player.getGameMode() == GameMode.SPECTATOR) {
            try {
                player.setSpectatorTarget(null);
            } catch (RuntimeException ignored) {
                // no target to let go of
            }
            player.setGameMode(GameMode.SURVIVAL);
        }
        if (feet != null) {
            player.teleport(feet);
            player.setFallDistance(0f);
        }
    }

    /**
     * Twice a second for a player whose session says "in a scene": if no film, sunrise or crossing is running for
     * them (whatever the reason), the flag is a lie and they would stand there for ever without bar, hints or
     * rescue. After three seconds of that they get their body back and the lesson is told to carry on.
     */
    void watch(Player player, Session session) {
        UUID id = player.getUniqueId();
        if (flights.containsKey(id) || sunrises.containsKey(id) || sailing.containsKey(id)) {
            session.sceneIdle = 0;
            return;
        }
        if (++session.sceneIdle < 6) {
            return;
        }
        session.sceneIdle = 0;
        plugin.getLogger().warning("[Morningbell] " + player.getName() + " was in a scene without a film (step "
                + session.step + "): released.");
        Location feet = session.step == Step.ARRIVE ? isle.marks().at(isle.world(), "arrival")
                : player.getGameMode() == GameMode.SPECTATOR ? (session.ground != null ? session.ground : isle.marks().at(isle.world(), "arrival"))
                : null;
        body(player, feet);
        session.scene = false;
        isle.director().sceneLost(player, session);
    }

    /** A flight that only keeps the lens where it stopped. */
    private Flight hold(Flight from) {
        Flight still = new Flight(from.player, from.session);
        Key last = from.keys.get(from.keys.size() - 1);
        still.keys.add(new Key(last.pos(), last.look()));
        still.keys.add(new Key(last.pos(), last.look()));
        still.measure();
        still.cam = from.cam;
        still.startMs = System.currentTimeMillis();
        still.ticks = Integer.MAX_VALUE;
        still.feet = from.feet;
        return still;
    }

    /**
     * Where the lens is {@code tick} ticks into the film. The way along the curve is even in blocks per second
     * (measured by its length, not by its keys), eased in and out; what it looks at glides between the keys' look
     * points with the same hand, and the turn of the head itself is damped, so no frame ever snaps.
     */
    private Location poseAt(Flight f, double tick) {
        double u = Math.max(0.0, Math.min(1.0, tick / (double) Math.max(1, f.ticks)));
        // ease in and out, part linear so the middle never rushes: the pace peaks at 1.34 times the average
        double eased = 0.38 * u + 0.62 * (0.5 - 0.5 * Math.cos(Math.PI * u));
        double total = f.cumulative[f.cumulative.length - 1];
        if (total < 1.0e-6) {
            return pose(f.keys.get(0).pos(), f.keys.get(0).look());
        }
        double d = eased * total;
        int i = java.util.Arrays.binarySearch(f.cumulative, d);
        if (i < 0) {
            i = Math.max(0, -i - 2);
        }
        i = Math.min(i, f.cumulative.length - 2);
        double span = f.cumulative[i + 1] - f.cumulative[i];
        double k = span < 1.0e-9 ? 0.0 : (d - f.cumulative[i]) / span;
        Vector pos = f.points[i].clone().multiply(1.0 - k).add(f.points[i + 1].clone().multiply(k));
        double p = f.param[i] + (f.param[i + 1] - f.param[i]) * k;
        int n = f.keys.size();
        int seg = Math.min(n - 2, (int) Math.floor(p));
        double s = p - seg;
        Vector look = spline(f.keys.get(Math.max(0, seg - 1)).look(), f.keys.get(seg).look(),
                f.keys.get(seg + 1).look(), f.keys.get(Math.min(n - 1, seg + 2)).look(), s);
        Location at = pose(pos, look);
        // damp the turn: at most a few degrees a tick, less when the film has just begun
        if (!Float.isNaN(f.yaw)) {
            float dy = wrap(at.getYaw() - f.yaw);
            float dp = at.getPitch() - f.pitch;
            float cap = 3.2f;
            at.setYaw(f.yaw + Math.max(-cap, Math.min(cap, dy)));
            at.setPitch(f.pitch + Math.max(-cap, Math.min(cap, dp)));
        }
        if (u >= 1.0) {
            // the last frame is the exact pose the body takes over
            at = pose(pos, look);
        }
        f.yaw = at.getYaw();
        f.pitch = at.getPitch();
        return at;
    }

    private static float wrap(float degrees) {
        float a = degrees % 360f;
        if (a > 180f) {
            a -= 360f;
        }
        if (a < -180f) {
            a += 360f;
        }
        return a;
    }

    /** Catmull-Rom through {@code p1} and {@code p2}. */
    private static Vector spline(Vector p0, Vector p1, Vector p2, Vector p3, double s) {
        double s2 = s * s;
        double s3 = s2 * s;
        double x = 0.5 * ((2 * p1.getX()) + (-p0.getX() + p2.getX()) * s
                + (2 * p0.getX() - 5 * p1.getX() + 4 * p2.getX() - p3.getX()) * s2
                + (-p0.getX() + 3 * p1.getX() - 3 * p2.getX() + p3.getX()) * s3);
        double y = 0.5 * ((2 * p1.getY()) + (-p0.getY() + p2.getY()) * s
                + (2 * p0.getY() - 5 * p1.getY() + 4 * p2.getY() - p3.getY()) * s2
                + (-p0.getY() + 3 * p1.getY() - 3 * p2.getY() + p3.getY()) * s3);
        double z = 0.5 * ((2 * p1.getZ()) + (-p0.getZ() + p2.getZ()) * s
                + (2 * p0.getZ() - 5 * p1.getZ() + 4 * p2.getZ() - p3.getZ()) * s2
                + (-p0.getZ() + 3 * p1.getZ() - 3 * p2.getZ() + p3.getZ()) * s3);
        return new Vector(x, y, z);
    }

    private Location pose(Vector pos, Vector look) {
        Location at = new Location(isle.world(), pos.getX(), pos.getY(), pos.getZ());
        Vector dir = look.clone().subtract(pos);
        if (dir.lengthSquared() > 1.0e-6) {
            at.setDirection(dir);
        }
        return at;
    }

    private static float yaw(Location from, Location to) {
        return (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
    }

    private Location at(String mark, double x, double y, double z) {
        Location spot = isle.marks().at(isle.world(), mark);
        return spot != null ? spot : new Location(isle.world(), x, y, z);
    }

    /** A quiet line low on the screen (the subtitle row, no title above it). */
    private static void caption(Player player, String text, int stayTicks) {
        player.showTitle(Title.title(Component.empty(), Txt.legacy("§f" + text),
                Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(stayTicks * 50L), Duration.ofMillis(600))));
    }

    // ------------------------------------------------------------------ leaving early

    /**
     * The player is going (quit) or staff moves them on: the lens goes, the body is theirs again on solid ground.
     * Also for somebody who leaves while the ferry film runs: their body is put on the pier first, so the next
     * visit does not begin in the air over the sea where the lens last stood.
     */
    void abort(Player player, Session session) {
        UUID id = player.getUniqueId();
        sunrises.remove(id);
        boolean wasSailing = sailing.remove(id) != null;
        Flight f = flights.remove(id);
        if (f != null && f.cam != null) {
            Location feet = f.feet != null ? f.feet : isle.marks().at(isle.world(), "arrival");
            if (wasSailing || f.keepLens) {
                f.cam.remove();
                body(player, at("pier_head", 24, 65, 97));
            } else {
                f.cam.end(feet, GameMode.SURVIVAL);
            }
            pet(player, false);
        }
        session.scene = false;
    }

    /** The pet steps out of the picture for a camera flight and comes back after it. */
    private static void pet(Player player, boolean hidden) {
        de.aetherion.core.api.PetAccess pets = de.aetherion.core.api.AetherServices.pets();
        if (pets != null) {
            try {
                pets.hideEquipped(player, hidden);
            } catch (LinkageError | RuntimeException ignored) {
                // an older pet plugin: the pet simply stays
            }
        }
    }

    void shutdown() {
        for (Flight f : new ArrayList<>(flights.values())) {
            if (f.cam != null) {
                f.cam.end(f.feet, GameMode.SURVIVAL);
            }
            f.session.scene = false;
        }
        flights.clear();
        sunrises.clear();
        sailing.clear();
    }
}
