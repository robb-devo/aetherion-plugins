package de.aetherion.tutorial.main;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.aetherion.core.exile.CineCam;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.Txt;
import io.papermc.paper.entity.TeleportFlag;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/**
 * The mainland side of the ferry (2026-11-29, Robb: "the same boat you leave with, a smooth camera ride, so one gets
 * where one is"): the Morningbell cog, as block displays only the newcomer sees, sails out of the mist into Anker
 * Harbour while a film camera follows her and rises over the bay. In the white the camera goes to the capital
 * (Robb, first-fifteen-minutes round: "vom Capital in der Spirale nice runter auf den Capital Spawn"): high over the
 * town it spirals down onto the capital spawn, where the player stands when the film ends, Miss Ledger a few steps
 * ahead. Then the usual welcome card.
 * <p>
 * The ship is the isle's own cog, DieKalteHand's "Frieda" with the red bell on her sail
 * ({@code tools/isle/export_ferry.py} writes {@code ferry_cog.json}): what can be seen of her, rows of equal blocks
 * merged, some seven hundred boxes riding one anchor, which moves once a tick with a short teleport glide. The lane
 * runs north to south through the harbour mouth (checked open water from z -550). Everything here only looks: the
 * displays are hidden from everybody else, nothing is saved, any failure goes straight to the welcome.
 */
public final class FerryArrival implements Listener {

    private record Box(BlockData data, float x, float y, float z, float sx, float sy, float sz) {
    }

    private final TutorialPlugin plugin;
    private final List<Box> model = new ArrayList<>();
    private final Map<UUID, Run> running = new ConcurrentHashMap<>();

    public FerryArrival(TutorialPlugin plugin) {
        this.plugin = plugin;
        load();
    }

    private void load() {
        try (InputStream in = plugin.getResource("ferry_cog.json")) {
            if (in == null) {
                return;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray boxes = root.getAsJsonArray("boxes");
            for (JsonElement e : boxes) {
                JsonObject b = e.getAsJsonObject();
                BlockData data;
                try {
                    data = Bukkit.createBlockData("minecraft:" + b.get("b").getAsString());
                } catch (IllegalArgumentException ex) {
                    continue;
                }
                model.add(new Box(data, b.get("x").getAsFloat(), b.get("y").getAsFloat(), b.get("z").getAsFloat(),
                        b.get("sx").getAsFloat(), b.get("sy").getAsFloat(), b.get("sz").getAsFloat()));
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("[Ferry] could not read ferry_cog.json: " + ex);
            model.clear();
        }
    }

    public boolean enabled() {
        return !model.isEmpty() && plugin.getConfig().getBoolean("main.ferry.enabled", true);
    }

    /** The film, then {@code then} (straight away when the film cannot play). */
    public void play(Player player, Runnable then) {
        play(player, () -> true, then);
    }

    /**
     * The film, then {@code then}. The first white holds until {@code ready} says yes (the character still on its
     * way in from the isle) or {@code main.ferry.arrival-wait-ticks} have passed. Straight to {@code then} when the
     * film cannot play; a newcomer who was put down over the sea for it ({@link #openingShot}) lands on the capital
     * spawn first.
     */
    public void play(Player player, BooleanSupplier ready, Runnable then) {
        if (player == null || !player.isOnline() || !enabled() || running.containsKey(player.getUniqueId())) {
            then.run();
            return;
        }
        try {
            Run run = new Run(player, ready, then);
            running.put(player.getUniqueId(), run);
            run.start();
        } catch (Throwable ex) {
            plugin.getLogger().warning("[Ferry] film failed for " + player.getName() + ": " + ex);
            Run run = running.remove(player.getUniqueId());
            if (run != null) {
                run.cleanup();
            }
            try {
                if (player.getGameMode() == GameMode.SPECTATOR) {
                    player.setGameMode(run != null ? run.mode : GameMode.SURVIVAL);
                }
                player.teleport(capitalFeet(player.getWorld()));
            } catch (Throwable ignored) {
                // the welcome below still runs
            }
            then.run();
        }
    }

    /**
     * Where a graduate is put down when they join (2026-12-02, Robb: "man spawnt kurz auf der Capital, dann kommt die
     * Cutscene, dann spawnt man erneut"): the film's first lens over the sea, so the first thing the client loads and
     * shows is the white over the bay, never the capital square. The film starts on the join itself and keeps the
     * player there inside the white; its end is the one and only landing on the capital spawn.
     */
    public Location openingShot(World fallback) {
        World world = capitalWorld(fallback);
        if (world == null) {
            return null;
        }
        Location boat = new Location(world, cfg("lane-x", 310.0), cfg("sea-y", 60.0), cfg("from-z", -516.0));
        return lens(world, rig(boat), boat);
    }

    /** True while {@code player}'s arrival film runs (it owns where the player is). */
    public boolean playing(Player player) {
        Run run = player == null ? null : running.get(player.getUniqueId());
        return run != null && !run.done;
    }

    /**
     * While the film runs, nobody else moves the player: the Hub puts every joiner on their spawn one tick after the
     * join, and that hop to the capital under the white is exactly the first landing Robb saw. The lens's own moves
     * (onto the lens, or back to it) and the spectator's camera pass; the film's end puts the body down itself.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Run run = running.get(event.getPlayer().getUniqueId());
        if (run == null || run.done || run.cam == null || !run.cam.valid()
                || event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE) {
            return;
        }
        Location to = event.getTo();
        Location lens = run.cam.entity().getLocation();
        if (to != null && to.getWorld() != null && to.getWorld().equals(lens.getWorld())
                && to.distanceSquared(lens) <= 16.0 * 16.0) {
            return;
        }
        event.setCancelled(true);
    }

    /** Leaving during the film: the body goes onto the capital spawn first, so the next join does not begin over the sea. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Run run = running.remove(event.getPlayer().getUniqueId());
        if (run != null) {
            run.finish(false);
        }
    }

    public void shutdown() {
        for (Run run : new ArrayList<>(running.values())) {
            run.finish(false);
        }
        running.clear();
    }

    private double cfg(String key, double fallback) {
        return plugin.getConfig().getDouble("main.ferry." + key, fallback);
    }

    private int cfgInt(String key, int fallback) {
        return plugin.getConfig().getInt("main.ferry." + key, fallback);
    }

    /** The world of the Hub's capital spawn, else {@code fallback}. */
    private static World capitalWorld(World fallback) {
        try {
            de.aetherion.core.api.HubAccess hub = de.aetherion.core.api.AetherServices.hub();
            Location at = hub == null ? null : hub.location("capital");
            if (at != null && at.getWorld() != null) {
                return at.getWorld();
            }
        } catch (LinkageError | RuntimeException ignored) {
            // no Hub here
        }
        return fallback;
    }

    /** The first shot's lens: far enough off the cog's starboard quarter that the whole ship is in the picture. */
    private static Vector followPos(Location boat) {
        return new Vector(boat.getX() + 13.0, boat.getY() + 11.0, boat.getZ() - 27.0);
    }

    /** The boat shot's one place relative to the ship: half way between the old near and far lens. */
    private static Vector rig(Location boat) {
        return lerp(followPos(boat), highPos(boat), 0.5);
    }

    private static Vector followLook(Location boat) {
        return new Vector(boat.getX() - 1.0, boat.getY() + 6.0, boat.getZ() + 18.0);
    }

    /** Where the lens has risen to when the white takes the boat: higher and further astern, the bay over her mast. */
    private static Vector highPos(Location boat) {
        return new Vector(boat.getX() + 10.0, boat.getY() + 21.0, boat.getZ() - 40.0);
    }

    /**
     * The boat shot's one heading. 2026-12-05 (Robb, third time: "immernoch in steps, nicht smooth 1 linie die dem
     * schiff folgt"): an entity's yaw and pitch reach the client as one byte each, steps of 1.4 degrees, and this shot
     * panned some eleven degrees in five seconds, so a step arrived about twice a second and the picture turned in
     * pulses. A longer glide ({@link CineCam#GLIDE}) only softened the pulses. Positions travel at 1/4096 of a
     * block, so the lens now only MOVES: it keeps one heading from the first frame to the white (half way between
     * what the first and the last frame would aim at, on the byte grid, so the server never sends a turn at all), and
     * the ship holds still in the picture while the bay slides by.
     */
    private static float[] heading(World world, Location boat) {
        Location first = aimAt(world, followPos(boat), followLook(boat));
        Location last = aimAt(world, highPos(boat), followLook(boat));
        float turn = (last.getYaw() - first.getYaw()) % 360f;
        if (turn > 180f) {
            turn -= 360f;
        }
        if (turn < -180f) {
            turn += 360f;
        }
        float step = 360f / 256f;
        float yaw = Math.round((first.getYaw() + turn / 2f) / step) * step;
        float pitch = Math.round(((first.getPitch() + last.getPitch()) / 2f) / step) * step;
        return new float[] {yaw, pitch};
    }

    /** The lens at {@code pos} with the boat shot's fixed heading. */
    private static Location lens(World world, Vector pos, Location boat) {
        Location at = pos.toLocation(world);
        float[] heading = heading(world, boat);
        at.setYaw(heading[0]);
        at.setPitch(heading[1]);
        return at;
    }

    private static Location aimAt(World world, Vector pos, Vector look) {
        Location at = pos.toLocation(world);
        Vector dir = look.clone().subtract(pos);
        if (dir.lengthSquared() > 1.0e-6) {
            at.setDirection(dir);
        }
        return at;
    }

    /** Where the film ends: the Hub's capital spawn (main.ferry.capital-* when the Hub has none in this world). */
    private Location capitalFeet(World world) {
        try {
            de.aetherion.core.api.HubAccess hub = de.aetherion.core.api.AetherServices.hub();
            Location at = hub == null ? null : hub.location("capital");
            if (at != null && at.getWorld() != null && at.getWorld().equals(world)) {
                Location feet = at.clone();
                feet.setPitch(0f);
                return feet;
            }
        } catch (LinkageError | RuntimeException ignored) {
            // no Hub here: the configured spot
        }
        return new Location(world, cfg("capital-x", 0.5), cfg("capital-y", 59.0), cfg("capital-z", -6.4),
                (float) cfg("capital-yaw", 0.0), 0f);
    }

    // ------------------------------------------------------------------ one film

    private final class Run implements Runnable {
        final Player player;
        final BooleanSupplier ready;
        final Runnable then;
        final World world;
        /** The game mode the player gets back; follows the character arriving from the isle (it sets its own). */
        GameMode mode;
        final double laneX = cfg("lane-x", 310.0);
        /*
         * 2026-11-30 (Robb: "lass das boot erstmal etwas weiter auf dem wasser sein ... aktuell is es teils noch kurz
         * in nem teil von land drinnen"): the cog's stern reaches 13 blocks behind her anchor, and from z -548 it
         * stood in the headland on the bay's north shore (land up to z -550 at x 300-311). Now she starts four
         * blocks further east and 32 further south, the stern some twenty blocks off that shore, the whole hull on
         * open water for the whole shot (checked against the live terrain with lane_map.py and on staging), same
         * pace.
         */
        final double fromZ = cfg("from-z", -516.0);
        final double seaY = cfg("sea-y", 60.0);
        /*
         * 2026-12-02 (Robb, the film on mmo-r: "voll laggy, und man sieht das schiff auch wieder mega lange, und es
         * geht durch die station für halcyon durch"): she was on screen eight and a half seconds and sailed up to
         * z -450, through the Halcyon's mooring tower in the bay (berth 300.5 77 -464.5, the tower 7.2 beside it),
         * and the lens counted server ticks, so every late tick was a jolt. Now she is on screen five seconds, sails
         * at an even pace that stops thirty blocks short (her bow some twenty blocks off the tower), the lens rises
         * east of the lane and stays far behind her, and every frame is timed by the clock, like the isle's film.
         * New keys on purpose: live configs keep the old "ticks"/"boat-ticks".
         */
        /** How long the boat is on screen before the white has taken it. */
        final int boatTicks = cfgInt("sail-ticks", 100);
        /** How far she sails in that time (from from-z towards the harbour). */
        final double sailBlocks = cfg("sail-blocks", 30.0);
        /** The spiral down onto the capital spawn (Robb 11-30: slower, one turn less, smoother). */
        final int spiralTicks = (int) cfg("spiral-ticks", 210);
        /** Turns of the spiral (was one and a quarter). */
        final double spiralTurns = cfg("spiral-turns", 0.25);
        /** The ground each shot shows: chunks about the lens that must be on the client before the white lifts. */
        Set<Long> ground;
        int groundFrom;
        /** Ticks the shot's ground has been on the client in a row (the client still has to build what it got). */
        int settled;
        final Location feet;
        final Location harbour;
        final Quaternionf heading = new Quaternionf().rotateY((float) -Math.PI / 2f); // local +x (bow) -> world +z
        /** The lens's one heading for the whole boat shot (it only moves, it never turns). */
        float yaw;
        float pitch;
        final List<Display> parts = new ArrayList<>();
        final Set<Long> tickets = new HashSet<>();
        ItemDisplay anchor;
        CineCam cam;
        BukkitTask task;
        int t;
        int film = -1;
        long filmMs;
        /** -1 while the boat sails; then the spiral's frame (after the capital is on the client). */
        int spiral = -1;
        long spiralMs;
        boolean inCapital;
        int capitalWait;
        boolean done;

        Run(Player player, BooleanSupplier ready, Runnable then) {
            this.player = player;
            this.ready = ready;
            this.then = then;
            this.world = player.getWorld();
            this.mode = player.getGameMode() == GameMode.SPECTATOR ? GameMode.SURVIVAL : player.getGameMode();
            this.feet = capitalFeet(world);
            this.harbour = new Location(world, cfg("harbour-x", 301.0), cfg("harbour-y", 66.0), cfg("harbour-z", -412.0));
        }

        /** Where she is {@code f} ticks into the shot (an even pace; she sails on a little into the white). */
        Location ship(double f) {
            double z = fromZ + sailBlocks * Math.min(1.15, f / boatTicks);
            double bob = 0.12 * Math.sin(f * 0.11);
            return new Location(world, laneX, seaY + bob, z);
        }

        /** Film ticks since {@code since} by the clock (a late server tick skips no frame and makes no jolt). */
        double clock(long since) {
            return (System.currentTimeMillis() - since) / 50.0;
        }

        void start() {
            // the water and the quay must be on the client before the mist lifts
            int x0 = ((int) Math.floor(laneX) - 40) >> 4;
            int x1 = ((int) Math.floor(laneX) + 40) >> 4;
            int z0 = ((int) Math.floor(fromZ) - 24) >> 4;
            int z1 = ((int) Math.floor(cfg("quay-z", -400.5)) + 24) >> 4;
            ticket(x0, x1, z0, z1);
            // the capital too: the spiral starts high over it the moment the white has taken the boat
            int r = 5;
            ticket((feet.getBlockX() >> 4) - r, (feet.getBlockX() >> 4) + r, (feet.getBlockZ() >> 4) - r,
                    (feet.getBlockZ() >> 4) + r);
            Location at = ship(0);
            float[] fixed = FerryArrival.heading(world, at);
            yaw = fixed[0];
            pitch = fixed[1];
            anchor = world.spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                // the same glide and lead as the lens: ship and camera trail their frames alike
                d.setTeleportDuration(CineCam.GLIDE);
            });
            for (Box box : model) {
                Vector3f local = new Vector3f(box.x(), box.y(), box.z());
                Vector3f offset = heading.transform(local, new Vector3f());
                BlockDisplay part = world.spawn(at, BlockDisplay.class, d -> {
                    d.setPersistent(false);
                    d.setVisibleByDefault(false);
                    d.setBlock(box.data());
                    d.setViewRange(3.0f);
                    d.setTransformation(new Transformation(offset, new Quaternionf(heading),
                            new Vector3f(box.sx(), box.sy(), box.sz()), new Quaternionf()));
                });
                player.showEntity(plugin, part);
                anchor.addPassenger(part);
                parts.add(part);
            }
            player.showEntity(plugin, anchor);
            hidePet(true);
            cam = CineCam.start(plugin, player, camera(0), CineCam.GLIDE);
            cam.addWhite(4, 235);
            try {
                cam.coverUntilAttached();
            } catch (LinkageError older) {
                // an older Core: the first moment stays as it was
            }
            task = Bukkit.getScheduler().runTaskTimer(plugin, this, 1L, 1L);
        }

        @Override
        public void run() {
            t++;
            if (done) {
                return;
            }
            if (!player.isOnline() || cam == null || !cam.valid()) {
                running.remove(player.getUniqueId());
                finish(false);
                return;
            }
            if (player.getGameMode() != GameMode.SPECTATOR) {
                // the character from the isle was applied under the white (it brings its own game mode)
                mode = player.getGameMode();
            }
            cam.hold();
            if (inCapital) {
                capital();
                return;
            }
            if (film < 0) {
                // inside the mist until the lens is on the client and the bay with it (2026-11-30: before, only the
                // lens's own chunk was waited for, and the harbour streamed in while the ship already sailed)
                // 2026-12-05: 40 ticks of patience were too few for a client fresh from the crossing; a film that
                // opens on a client that is not on the lens is the hopping camera Robb saw
                if (!cam.attached() && t < 200) {
                    return;
                }
                if (!arrived() && t < cfgInt("arrival-wait-ticks", 400)) {
                    // the film started on the join: the character is still on its way in from the isle
                    return;
                }
                if (ground == null) {
                    ground = Preload.around(player, cam.entity().getLocation(), cfgInt("preload-chunks", 10));
                    settled = 0;
                    groundFrom = t;
                }
                if (!groundReady(t - groundFrom)) {
                    return;
                }
                if (plugin.getConfig().getBoolean("main.ferry.debug", false)) {
                    plugin.getLogger().info("[Ferry] bay of " + player.getName() + " after " + t + " ticks in the mist, "
                            + Math.round(Preload.sent(player, ground) * 100.0) + "% of " + ground.size() + " chunks sent");
                }
                ground = null;
                settled = 0;
                film = 0;
                filmMs = System.currentTimeMillis();
                cam.clearWhite(30);
            }
            double now = clock(filmMs);
            // ahead by the glide: the lens and the ship trail their frames by that much. Not capped at the shot's
            // end: she sails on into the white at her pace instead of coasting to a halt in the last half second.
            double ahead = now + CineCam.LEAD;
            anchor.teleport(ship(ahead), TeleportFlag.EntityState.RETAIN_PASSENGERS);
            cam.frame(camera(ahead));
            int upTo = (int) Math.floor(now);
            while (film <= upTo && film <= boatTicks) {
                cues(film++);
            }
            if (now >= boatTicks) {
                toCapital();
            }
        }

        boolean arrived() {
            try {
                return ready.getAsBoolean();
            } catch (RuntimeException ex) {
                return true;
            }
        }

        void cues(int f) {
            if (f == 6 || f == 60) {
                player.playSound(player.getLocation(), Sound.ENTITY_BOAT_PADDLE_WATER, SoundCategory.AMBIENT, 0.7f, 0.65f);
            }
            if (f == 14) {
                de.aetherion.core.api.HudStage.place(player, "Anker Harbour",
                        Txt.t(player, "the mainland of Lullvane", "das Festland von Lullvane"));
            }
            if (f == 50) {
                player.playSound(harbour, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 4.0f, 0.82f);
                player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 0.4f, 0.82f);
            }
            // the white takes the harbour in one soft fade, then the camera is over the capital
            if (f == boatTicks - 30) {
                cam.fadeWhite(26);
            }
        }

        /**
         * The camera with the ship: one fixed place off her starboard quarter, high enough for the bay ahead, from
         * the first frame to the white. 2026-12-05 (Robb, fourth time: "nicht einfach nur smooth dem schiff
         * folgend"): the lens used to climb and fall astern during the shot; now it rides with her like a second
         * mast, she stands still in the picture and only the bay moves. It never turns either
         * ({@link FerryArrival#heading}).
         */
        Location camera(double f) {
            Location at = rig(ship(f)).toLocation(world);
            at.setYaw(yaw);
            at.setPitch(pitch);
            return at;
        }

        /**
         * Inside the full white: the ship goes, and the lens (white and all) jumps high over the capital. The
         * player rides along as its spectator, so the town's chunks follow them; the client may drop the lens on so
         * long a jump, so it is sent again ({@link CineCam#rebind()}) before the white lifts.
         */
        void toCapital() {
            inCapital = true;
            // the fade runs on server ticks, the film on the clock: the jump never happens under a thin white
            cam.addWhite(2, 235);
            for (Display d : parts) {
                try {
                    d.remove();
                } catch (Throwable ignored) {
                }
            }
            parts.clear();
            if (anchor != null) {
                anchor.remove();
                anchor = null;
            }
            cam.frame(spiralFrame(0));
        }

        /**
         * The spiral: waits in the white until the town about the lens is on the client (2026-11-30, Robb: "trotz das
         * ich nen ziemlich guten pc habe ... einige chunks fehlen": before, only the spawn's own chunk was waited
         * for, four seconds at most), then turns down.
         */
        void capital() {
            if (spiral < 0) {
                cam.frame(spiralFrame(0));
                capitalWait++;
                // 2026-12-02 (Robb: "bei dem switch zum Kapital wirkt es, als wäre man kurz etwas laggy hinter wolken
                // versteckt, bevor es los geht"): the white held at least two and a half seconds here, then waited
                // for the town and let it settle almost two more. The capital's chunks are held from the film's
                // start, so a short hold is enough: under a second, then the town's ground and a short settle.
                if (capitalWait == 4 || capitalWait == 12) {
                    cam.rebind();
                }
                if (capitalWait < 12) {
                    return;
                }
                if (ground == null) {
                    ground = Preload.around(player, spiralFrame(0), cfgInt("preload-chunks", 10));
                    settled = 0;
                }
                if (!groundReady(capitalWait - 12, cfgInt("capital-settle", 12))) {
                    return;
                }
                if (plugin.getConfig().getBoolean("main.ferry.debug", false)) {
                    plugin.getLogger().info("[Ferry] capital of " + player.getName() + " after " + capitalWait
                            + " ticks in the white, " + Math.round(Preload.sent(player, ground) * 100.0) + "% of "
                            + ground.size() + " chunks sent");
                }
                ground = null;
                spiral = 0;
                spiralMs = System.currentTimeMillis();
                cam.rebind();
                cam.clearWhite(24);
            }
            double s = clock(spiralMs);
            spiral = (int) s;
            cam.frame(spiralFrame(Math.min(spiralTicks, s + CineCam.LEAD)));
            // no captions here: the Hub's own district card ("The Capital", first visit) comes up as the lens enters
            if (s >= spiralTicks) {
                running.remove(player.getUniqueId());
                finish(true);
            }
        }

        /**
         * High over the town, a quarter turn down onto the capital spawn (2026-11-30, Robb: "viel zu schnell ...
         * lieber 1 umdrehung weniger, aber dafür smoother"; it was one and a quarter in 170 ticks): the circle
         * narrows and sinks together, so the last part comes almost straight down onto the square (no walls in the
         * way), and the last frame is the player's own eye, looking the way the spawn faces (at Miss Ledger). The
         * pace is a sine ease: it starts and lands at rest and peaks at 1.57 times the mean (the old ease: twice).
         */
        Location spiralFrame(double s) {
            double u = Math.min(1.0, s / (double) spiralTicks);
            double k = 1.0 - (0.5 - 0.5 * Math.cos(Math.PI * u));
            double yaw = Math.toRadians(feet.getYaw());
            double fx = -Math.sin(yaw);
            double fz = Math.cos(yaw);
            double behind = Math.atan2(-fz, -fx);
            double theta = behind - spiralTurns * 2.0 * Math.PI * k;
            double r = cfg("spiral-radius", 58.0) * Math.pow(k, 1.4);
            double h = 1.62 + cfg("spiral-height", 72.0) * Math.pow(k, 1.15);
            Vector center = feet.toVector();
            Vector pos = center.clone().add(new Vector(r * Math.cos(theta), h, r * Math.sin(theta)));
            Vector square = center.clone().add(new Vector(fx * 4.0, 1.0, fz * 4.0));
            Vector eye = center.clone().add(new Vector(0.0, 1.62, 0.0));
            Vector eyeLook = eye.clone().add(new Vector(fx, 0.0, fz).multiply(12.0));
            double b = smooth(s, spiralTicks * 0.80, spiralTicks);   // look at the square -> look ahead
            return aim(pos, lerp(square, eyeLook, b));
        }

        /**
         * True once the shot's ground has been on the client for a moment (the client still has to build what it
         * was sent: an older PC needs that time), or when {@code waited} has run out of patience.
         */
        boolean groundReady(int waited) {
            return groundReady(waited, cfgInt("preload-settle", 36));
        }

        boolean groundReady(int waited, int settle) {
            double share = Preload.sent(player, ground);
            settled = share >= 0.99 ? settled + 1 : 0;
            return settled >= settle || waited >= cfgInt("preload-ticks", 200);
        }

        Location aim(Vector pos, Vector look) {
            return aimAt(world, pos, look);
        }

        void ticket(int x0, int x1, int z0, int z1) {
            for (int cx = x0; cx <= x1; cx++) {
                for (int cz = z0; cz <= z1; cz++) {
                    long key = ((long) cx << 32) | (cz & 0xffffffffL);
                    if (tickets.add(key)) {
                        world.addPluginChunkTicket(cx, cz, plugin);
                    }
                }
            }
        }

        /** Ends the film: the body on the quay, the displays gone; {@code welcome} runs the card. */
        void finish(boolean welcome) {
            if (done) {
                return;
            }
            done = true;
            try {
                if (cam != null) {
                    cam.end(feet, mode);
                } else if (player.isOnline()) {
                    player.teleport(feet);
                }
            } catch (Throwable ignored) {
                // the body is put down below in any case
            }
            cleanup();
            if (welcome && player.isOnline()) {
                Bukkit.getScheduler().runTaskLater(plugin, then, 6L);
            }
        }

        void cleanup() {
            if (task != null) {
                task.cancel();
            }
            for (Display d : parts) {
                try {
                    d.remove();
                } catch (Throwable ignored) {
                }
            }
            parts.clear();
            if (anchor != null) {
                anchor.remove();
                anchor = null;
            }
            for (long key : tickets) {
                world.removePluginChunkTicket((int) (key >> 32), (int) key, plugin);
            }
            tickets.clear();
            hidePet(false);
        }

        void hidePet(boolean hidden) {
            de.aetherion.core.api.PetAccess pets = de.aetherion.core.api.AetherServices.pets();
            if (pets != null) {
                try {
                    pets.hideEquipped(player, hidden);
                } catch (LinkageError | RuntimeException ignored) {
                    // an older pet plugin: the pet simply stays
                }
            }
        }
    }

    private static double ease(double x) {
        return x < 0.5 ? 2 * x * x : 1 - Math.pow(-2 * x + 2, 2) / 2;
    }

    private static double smooth(double f, double from, double to) {
        if (f <= from) {
            return 0.0;
        }
        if (f >= to) {
            return 1.0;
        }
        double x = (f - from) / (to - from);
        return x * x * (3 - 2 * x);
    }

    private static Vector lerp(Vector a, Vector b, double k) {
        return new Vector(a.getX() + (b.getX() - a.getX()) * k, a.getY() + (b.getY() - a.getY()) * k,
                a.getZ() + (b.getZ() - a.getZ()) * k);
    }
}
