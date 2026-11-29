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
 * Harbour while a film camera follows her, rises to show the bay and the town, and comes down onto the quay where the
 * player stands when the film ends. Then the usual welcome card.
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

    /** Leaving during the film: the body goes onto the quay first, so the next join does not begin over the sea. */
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
        final int ticks = (int) cfg("ticks", 280);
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
        boolean done;

        Run(Player player, Runnable then) {
            this.player = player;
            this.then = then;
            this.world = player.getWorld();
            this.mode = player.getGameMode() == GameMode.SPECTATOR ? GameMode.SURVIVAL : player.getGameMode();
            this.feet = new Location(world, cfg("feet-x", 298.5), cfg("feet-y", 63.0), cfg("feet-z", -400.5),
                    (float) cfg("feet-yaw", 0.0), 0f);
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
            int z1 = ((int) Math.floor(feet.getZ()) + 24) >> 4;
            for (int cx = x0; cx <= x1; cx++) {
                for (int cz = z0; cz <= z1; cz++) {
                    world.addPluginChunkTicket(cx, cz, plugin);
                    tickets.add(((long) cx << 32) | (cz & 0xffffffffL));
                }
            }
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
            if (f >= ticks) {
                running.remove(player.getUniqueId());
                finish(true);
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
            if (f == 150 || f == 172 || f == 194) {
                player.playSound(harbour, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 4.0f, 0.82f);
                player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 0.4f, 0.82f);
            }
            if (f == ticks - 10) {
                cam.addWhite(2, 110);
            }
        }

        /**
         * The camera: first with the ship, off her starboard quarter, looking past the bow at the harbour; then up for
         * the bay and the town; then down onto the quay, ending where the player will stand.
         */
        Location camera(int f) {
            double p = ease(Math.min(1.0, f / (double) ticks));
            Location boat = ship(p, f);
            // far enough off her starboard quarter that the whole ship, sail and bell are in the picture
            Vector follow = new Vector(boat.getX() + 13.0, boat.getY() + 11.0, boat.getZ() - 27.0);
            Vector followLook = new Vector(boat.getX() - 1.0, boat.getY() + 6.0, boat.getZ() + 18.0);
            // high behind her: the ship in the foreground, the bay, the moored ships and the town ahead
            Vector high = new Vector(laneX - 9.0, 84.0, boat.getZ() - 22.0);
            Vector highLook = harbour.toVector().add(new Vector(-6.0, 0.0, 10.0));
            Vector eye = feet.toVector().add(new Vector(0.0, 1.62, 0.0));
            Vector eyeLook = eye.clone().add(new Vector(-Math.sin(Math.toRadians(feet.getYaw())), 0.0,
                    Math.cos(Math.toRadians(feet.getYaw()))).multiply(12.0));
            double a = smooth(f, ticks * 0.50, ticks * 0.78);   // follow -> high
            double b = smooth(f, ticks * 0.80, ticks * 1.00);   // high -> quay
            Vector pos = lerp(lerp(follow, high, a), eye, b);
            Vector look = lerp(lerp(followLook, highLook, a), eyeLook, b);
            Location at = pos.toLocation(world);
            Vector dir = look.clone().subtract(pos);
            if (dir.lengthSquared() > 1.0e-6) {
                at.setDirection(dir);
            }
            return at;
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
