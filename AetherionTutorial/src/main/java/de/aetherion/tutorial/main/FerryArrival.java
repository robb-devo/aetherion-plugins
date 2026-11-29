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

/**
 * The mainland side of the ferry (2026-11-29, Robb: "the same boat you leave with, a smooth camera ride, so one gets
 * where one is"): the Morningbell cog, as block displays only the newcomer sees, sails out of the mist into Anker
 * Harbour while a film camera follows her and rises over the bay. In the white the camera goes to the capital
 * (Robb, first-fifteen-minutes round: "vom Capital in der Spirale nice runter auf den Capital Spawn"): high over the
 * town it spirals down onto the capital spawn, where the player stands when the film ends, Miss Ledger a few steps
 * ahead. Then the usual welcome card.
 * <p>
 * The ship is the generator's own cog ({@code tools/isle/export_ferry.py} writes {@code ferry_cog.json}): full cubes
 * merged into about two hundred boxes riding one anchor, which moves once a tick with a short teleport glide. The lane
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
        if (player == null || !player.isOnline() || !enabled() || running.containsKey(player.getUniqueId())) {
            then.run();
            return;
        }
        try {
            Run run = new Run(player, then);
            running.put(player.getUniqueId(), run);
            run.start();
        } catch (Throwable ex) {
            plugin.getLogger().warning("[Ferry] film failed for " + player.getName() + ": " + ex);
            Run run = running.remove(player.getUniqueId());
            if (run != null) {
                run.cleanup();
            }
            then.run();
        }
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
        final Runnable then;
        final World world;
        final GameMode mode;
        final double laneX = cfg("lane-x", 306.0);
        final double fromZ = cfg("from-z", -548.0);
        final double toZ = cfg("to-z", -452.0);
        final double seaY = cfg("sea-y", 60.0);
        /** The ship's pace: the whole lane would take this long (she only sails part of it now). */
        final int ticks = (int) cfg("ticks", 280);
        /** How long the boat is on screen before the white takes it. */
        final int boatTicks = (int) cfg("boat-ticks", 170);
        /** The spiral down onto the capital spawn. */
        final int spiralTicks = (int) cfg("spiral-ticks", 170);
        final Location feet;
        final Location harbour;
        final Quaternionf heading = new Quaternionf().rotateY((float) -Math.PI / 2f); // local +x (bow) -> world +z
        final List<Display> parts = new ArrayList<>();
        final Set<Long> tickets = new HashSet<>();
        ItemDisplay anchor;
        CineCam cam;
        BukkitTask task;
        int t;
        int film = -1;
        /** -1 while the boat sails; then the spiral's frame (after the capital is on the client). */
        int spiral = -1;
        boolean inCapital;
        int capitalWait;
        boolean done;

        Run(Player player, Runnable then) {
            this.player = player;
            this.then = then;
            this.world = player.getWorld();
            this.mode = player.getGameMode() == GameMode.SPECTATOR ? GameMode.SURVIVAL : player.getGameMode();
            this.feet = capitalFeet(world);
            this.harbour = new Location(world, cfg("harbour-x", 301.0), cfg("harbour-y", 66.0), cfg("harbour-z", -412.0));
        }

        Location ship(double progress, int f) {
            double z = fromZ + (toZ - fromZ) * progress;
            double bob = 0.12 * Math.sin(f * 0.11);
            return new Location(world, laneX, seaY + bob, z);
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
            Location at = ship(0, 0);
            anchor = world.spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.setTeleportDuration(3);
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
            cam = CineCam.start(plugin, player, camera(0), 3);
            cam.addWhite(4, 235);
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
            cam.hold();
            if (inCapital) {
                capital();
                return;
            }
            if (film < 0) {
                // inside the mist until the lens is on the client (or two seconds passed)
                if (!cam.attached() && t < 40) {
                    return;
                }
                film = 0;
                cam.clearWhite(30);
            }
            int f = film++;
            double p = ease(Math.min(1.0, f / (double) ticks));
            Location boat = ship(p, f);
            anchor.teleport(boat, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            cam.frame(camera(f));
            cues(f);
            if (f >= boatTicks) {
                toCapital();
            }
        }

        void cues(int f) {
            if (f == 6 || f == 70 || f == 140) {
                player.playSound(player.getLocation(), Sound.ENTITY_BOAT_PADDLE_WATER, SoundCategory.AMBIENT, 0.7f, 0.65f);
            }
            if (f == 30) {
                caption(Txt.t(player, "§fAnker Harbour", "§fAnker Harbour"));
            }
            if (f == 95) {
                caption(Txt.t(player, "§7the mainland of Lullvane", "§7das Festland von Lullvane"));
            }
            if (f == 120) {
                player.playSound(harbour, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 4.0f, 0.82f);
                player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 0.4f, 0.82f);
            }
            // the white takes the harbour in three breaths, then the camera is over the capital
            if (f == boatTicks - 24) {
                cam.addWhite(1, 110);
            }
            if (f == boatTicks - 14) {
                cam.addWhite(1, 170);
            }
            if (f == boatTicks - 6) {
                cam.addWhite(2, 235);
            }
        }

        /** The camera with the ship, off her starboard quarter; then up behind her for the bay and the town. */
        Location camera(int f) {
            double p = ease(Math.min(1.0, f / (double) ticks));
            Location boat = ship(p, f);
            // far enough off her starboard quarter that the whole ship, sail and bell are in the picture
            Vector follow = new Vector(boat.getX() + 13.0, boat.getY() + 11.0, boat.getZ() - 27.0);
            Vector followLook = new Vector(boat.getX() - 1.0, boat.getY() + 6.0, boat.getZ() + 18.0);
            // high behind her: the ship in the foreground, the bay, the moored ships and the town ahead
            Vector high = new Vector(laneX - 9.0, 84.0, boat.getZ() - 22.0);
            Vector highLook = harbour.toVector().add(new Vector(-6.0, 0.0, 10.0));
            double a = smooth(f, boatTicks * 0.45, boatTicks * 0.95);   // follow -> high
            Vector pos = lerp(follow, high, a);
            Vector look = lerp(followLook, highLook, a);
            return aim(pos, look);
        }

        /**
         * Inside the full white: the ship goes, and the lens (white and all) jumps high over the capital. The
         * player rides along as its spectator, so the town's chunks follow them; the client may drop the lens on so
         * long a jump, so it is sent again ({@link CineCam#rebind()}) before the white lifts.
         */
        void toCapital() {
            inCapital = true;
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

        /** The spiral: waits in the white until the capital is on the client (four seconds at most), then turns down. */
        void capital() {
            if (spiral < 0) {
                cam.frame(spiralFrame(0));
                capitalWait++;
                if (capitalWait == 10 || capitalWait == 30) {
                    cam.rebind();
                }
                if (capitalWait < 30 || (!capitalSent() && capitalWait < 80)) {
                    return;
                }
                spiral = 0;
                cam.rebind();
                cam.clearWhite(26);
            }
            int s = spiral++;
            cam.frame(spiralFrame(s));
            // no captions here: the Hub's own district card ("The Capital", first visit) comes up as the lens enters
            if (s >= spiralTicks) {
                running.remove(player.getUniqueId());
                finish(true);
            }
        }

        /**
         * High over the town, one and a quarter turns down onto the capital spawn: the circle narrows and sinks
         * together, so the last part comes almost straight down onto the square (no walls in the way), and the
         * last frame is the player's own eye, looking the way the spawn faces (at Miss Ledger).
         */
        Location spiralFrame(int s) {
            double k = 1.0 - ease(Math.min(1.0, s / (double) spiralTicks));
            double yaw = Math.toRadians(feet.getYaw());
            double fx = -Math.sin(yaw);
            double fz = Math.cos(yaw);
            double behind = Math.atan2(-fz, -fx);
            double theta = behind - 2.5 * Math.PI * k;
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

        /** The capital spawn's chunk has reached the client (the town is drawn behind the white). */
        boolean capitalSent() {
            try {
                long key = ((long) (feet.getBlockX() >> 4) & 0xffffffffL) | (((long) (feet.getBlockZ() >> 4) & 0xffffffffL) << 32);
                return player.isChunkSent(key);
            } catch (Throwable ex) {
                return true;
            }
        }

        Location aim(Vector pos, Vector look) {
            Location at = pos.toLocation(world);
            Vector dir = look.clone().subtract(pos);
            if (dir.lengthSquared() > 1.0e-6) {
                at.setDirection(dir);
            }
            return at;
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

        void caption(String text) {
            player.showTitle(Title.title(Component.empty(), Txt.legacy(text),
                    Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(2200), Duration.ofMillis(700))));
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
