package de.aetherion.items.world;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Light;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the Hollow does by itself (round walk2, 2026-12-19, Robb: "flackerndes licht", "sounds bei dem orb", "das
 * terminal kann man drücken: ein sound, kurz aufleuchten, dann nur irgendwas kryptisches"). Nothing is explained.
 *
 * <ul>
 * <li>The tunnel's cold lamps never settle (2026-12-19, Robb: "wirklich immer flackern machen. Nich so langsam"):
 * every lamp stutters all the time, quick on-off with a weak glow between and a buzz where it catches, and now and
 * then one drops out for a second or two. Every lamp on its own count, the same for everyone ({@link #state}). The light: the light blocks of the marks file are sent the level per player
 * (client side only; a player who leaves gets the real block back). The tube: its prop shows the dead model
 * ({@code secret_beacon_off}) while it is out, and the lit one again when nobody is down there.</li>
 * <li>The figure that faces the rock turns to face you whenever you are not looking at it, and back to the rock
 * when nobody is near (2026-12-19, Robb: "die Prop kann sich bewegen ... völlig ausrasten"). The rings round the
 * seed turn by themselves (Core PropSpin, 9629).</li>
 * <li>The orb in the white room hums: a low tone now and then, for whoever stands within ten blocks. Under it, very
 * faint, a slow heartbeat that quickens as you come closer. Now and then the orb glitches: a burst of broken machine
 * noise that dies away (2026-12-19, Robb: no more of the game's monster click there, "durch iwas abgefucktes eigenes
 * ersetzen").</li>
 * <li>The terminal is a barrier block in its cell: pressed, it chirps, every lamp down there goes dark for the one who
 * pressed it, then the room's light surges once and a cold, cryptic line comes up on the HUD's note lane. Never the
 * chat.</li>
 * <li>The tunnel has a hall (2026-12-19, Robb: "krasser Hall", "abartig creepy sounds"): every sound of the Hollow
 * comes back in a few fading repeats ({@link #echo}), your own steps answer you from the rock, and every so often
 * something you cannot see is there: knocking on metal, a scrape, a slowed lullaby, a far door, a number station,
 * breath right behind you, steps that keep walking after you stopped.</li>
 * </ul>
 * All sounds are recordings of the game, pitched and layered (Robb's sound rule), never synthesized.
 * Marks: {@code hollow.marks} (written by {@code AetherionHub/tools/mainisle/hollow_cols.py}).
 */
public final class HollowLife implements Listener, Runnable {

    private static final String RESOURCE = "hollow.marks";
    private static final double HUM_REACH = 10.0;
    /** How far from the orb the heartbeat still reaches (only just). */
    private static final double HEART_REACH = 16.0;
    /** Blocks walked between two answers of the hall. */
    private static final double STEP = 2.0;
    private static final double LAMP_REACH = 24.0;
    private static final long PRESS_GAP_MS = 2500L;
    private static final TextColor COLD = TextColor.color(0xBFE9FF);
    private static final TextColor DIM_COLD = TextColor.color(0x6F8C99);
    /** The terminal's lines after the first. Short: the note lane is narrow. Nothing is ever explained. */
    private static final String[] LINES = {
            "01110111 01100001 01101011 01100101", "1 . 23 . 1 . 11 . 5", "SEED 47.55 // STILL WARM",
            "IT KNOWS YOUR STEPS", "DOOR NOT FOUND", "PLEASE STOP PRESSING", "NOT YET. NOT YOU.",
            "WHO LET YOU IN", "-393 47 -78  -393 47 -78", "SIGNAL // 0 // 0 // 0", "IT HEARD YOU COME IN",
            "DO NOT LOOK BEHIND THE FIGURE"};
    /** Counts down for the whole server, one per press. What happens at zero is not said. */
    private static int countdown = 4096;

    private record Lamp(int x, int y, int z, int level) {
    }

    /** What a tube does at a moment. */
    enum Tube { ON, DIM, OFF }

    private static final int LIT = 9638;
    private static final int DEAD = 9639;
    private static final int FIGURE = 9627;
    private static final double TUBE_REACH = 2.0;
    private static final double FIGURE_SEARCH = 48.0;
    private static final double FIGURE_REACH = 20.0;
    /** Degrees off the line of sight past which the figure counts as unseen (a little over a wide view's half). */
    private static final double UNSEEN = 62.0;
    /** One lamp's count runs in windows of this many ticks; each window is calm, stuttering or dead. */
    static final int WINDOW = 100;

    /** Each lamp's tube prop, once found, and the model it shows now. */
    private final Map<Lamp, ItemDisplay> tubes = new HashMap<>();
    private final Map<Lamp, Integer> shownCmd = new HashMap<>();
    private final Map<Lamp, Tube> lastTube = new HashMap<>();
    private ItemDisplay figure;
    private Quaternionf figureHome;
    private float figureYaw = Float.NaN;

    private final JavaPlugin plugin;
    private final List<Lamp> lamps = new ArrayList<>();
    private int[] terminal;
    private double[] core;
    private final Random random = new Random();
    /** What each player has been sent: the lamps' cells (so they can be set right again). */
    private final Map<UUID, Set<Lamp>> sent = new ConcurrentHashMap<>();
    private final Map<UUID, Long> pressed = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> heard = new ConcurrentHashMap<>();
    /** Per player: the tick until which every lamp is dark for them (the terminal's blackout). */
    private final Map<UUID, Long> blackout = new ConcurrentHashMap<>();
    /** Per player: what the hall keeps of them (steps, the next creep, the next heartbeat). */
    private final Map<UUID, Walker> walkers = new ConcurrentHashMap<>();
    private long tick;

    /** What the Hollow keeps of one player between loops. */
    private static final class Walker {
        double x = Double.NaN;
        double z;
        double walked;
        int steps;
        long lastStep;
        long nextCreep;
        long nextBeat;
        long nextGlitch;
        long nextDrone;
        long followedAt = -100000L;
    }

    public HollowLife(JavaPlugin plugin) {
        this.plugin = plugin;
        load();
        if (terminal == null && core == null && lamps.isEmpty()) {
            return;
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this, 40L, 2L);
    }

    private void load() {
        try (InputStream in = HollowLife.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] p = line.trim().split("\\s+");
                if (p.length < 4 || p[0].startsWith("#")) {
                    continue;
                }
                switch (p[0]) {
                    case "terminal" -> terminal = new int[] {Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                            Integer.parseInt(p[3])};
                    case "core" -> core = new double[] {Double.parseDouble(p[1]), Double.parseDouble(p[2]),
                            Double.parseDouble(p[3])};
                    case "flicker" -> lamps.add(new Lamp(Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]), Integer.parseInt(p[4])));
                    default -> {
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // no marks: nothing happens down there
        }
    }

    @Override
    public void run() {
        tick += 2;
        Set<UUID> here = new HashSet<>();
        List<Player> inside = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Location at = player.getLocation();
            if (!HollowPlace.contains(at)) {
                continue;
            }
            here.add(player.getUniqueId());
            inside.add(player);
            flicker(player, at);
            Walker walker = walkers.computeIfAbsent(player.getUniqueId(), id -> new Walker());
            try {
                hum(player, at, walker);
                steps(player, at, walker);
                creep(player, at, walker);
            } catch (RuntimeException ignored) {
                // a sound that could not be played this tick: the next loop tries again
            }
        }
        walkers.keySet().retainAll(here);
        try {
            tubes(inside);
            figure(inside);
        } catch (RuntimeException ignored) {
            // a prop that went away mid-tick: found again on the next search
        }
        for (UUID id : new ArrayList<>(sent.keySet())) {
            if (!here.contains(id)) {
                Player gone = Bukkit.getPlayer(id);
                Set<Lamp> set = sent.remove(id);
                if (gone != null && set != null) {
                    for (Lamp lamp : set) {
                        restore(gone, lamp);
                    }
                }
            }
        }
    }

    private void flicker(Player player, Location at) {
        Set<Lamp> set = sent.computeIfAbsent(player.getUniqueId(), id -> new HashSet<>());
        for (Lamp lamp : lamps) {
            double dx = lamp.x() + 0.5 - at.getX();
            double dz = lamp.z() + 0.5 - at.getZ();
            if (dx * dx + dz * dz > LAMP_REACH * LAMP_REACH || Math.abs(lamp.y() - at.getY()) > LAMP_REACH) {
                if (set.remove(lamp)) {
                    restore(player, lamp);
                }
                continue;
            }
            set.add(lamp);
            Long dark = blackout.get(player.getUniqueId());
            Tube tube = dark != null && dark > tick ? Tube.OFF : state(lamp.x(), lamp.z(), tick);
            player.sendBlockChange(new Location(at.getWorld(), lamp.x(), lamp.y(), lamp.z()), level(lamp.level(),
                    tube == Tube.ON ? 1.0 : tube == Tube.DIM ? 0.4 : 0.0));
        }
    }

    /**
     * A tube that never settles, the same for every player: each lamp's time runs in steps of two ticks (the loop's
     * own pace), offset per lamp. Every step is on, a weak glow or off, so a lamp is never steady for long. About one
     * window of {@link #WINDOW} ticks in seven the lamp drops out: dark for half a second to two, then it catches
     * again. Pure: {@code HollowLifeTest} holds the share of each.
     */
    static Tube state(int x, int z, long tick) {
        long offset = Math.floorMod(x * 73L + z * 151L, (long) WINDOW);
        long t = tick + offset;
        long window = Math.floorDiv(t, (long) WINDOW);
        int in = (int) Math.floorMod(t, (long) WINDOW);
        long h = mix(window * 0x9E3779B97F4A7C15L ^ (x * 0x632BE59BD9B4E019L) ^ (z * 0x85157AF5L));
        int kind = (int) ((h >>> 8) & 0xff);
        if (kind < 36) {                                             // drops out: dark for 10 to 41 ticks
            int from = (int) ((h >>> 16) & 31);
            int span = 10 + (int) ((h >>> 24) & 31);
            if (in >= from && in < from + span) {
                return in == from + span / 2 ? Tube.DIM : Tube.OFF;
            }
        }
        long step = mix(h ^ (in / 2 + 1) * 0xD6E8FEB86659FD93L);
        int r = (int) ((step >>> 12) & 0xff);
        return r < 72 ? Tube.OFF : r < 128 ? Tube.DIM : Tube.ON;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * The tubes' props follow their light: the dead model while a tube is out, a soft tick where it catches again.
     * With nobody down there every tube shows its lit model and nothing is looked for.
     */
    private void tubes(List<Player> inside) {
        if (inside.isEmpty()) {
            if (!shownCmd.isEmpty()) {
                for (Map.Entry<Lamp, ItemDisplay> e : tubes.entrySet()) {
                    show(e.getValue(), LIT);
                }
                shownCmd.clear();
                lastTube.clear();
            }
            return;
        }
        org.bukkit.World world = inside.get(0).getWorld();
        for (Lamp lamp : lamps) {
            ItemDisplay display = tubes.get(lamp);
            if ((display == null || !display.isValid()) && tick % 40 == 0) {
                display = findProp(new Location(world, lamp.x() + 0.5, lamp.y(), lamp.z() + 0.5), TUBE_REACH, LIT, DEAD);
                if (display != null) {
                    tubes.put(lamp, display);
                    shownCmd.remove(lamp);
                }
            }
            if (display == null || !display.isValid()) {
                continue;
            }
            Tube tube = state(lamp.x(), lamp.z(), tick);
            int want = tube == Tube.OFF ? DEAD : LIT;
            Integer was = shownCmd.get(lamp);
            if (was == null || was != want) {
                show(display, want);
                shownCmd.put(lamp, want);
            }
            Tube before = lastTube.put(lamp, tube);
            if (before == Tube.OFF && tube != Tube.OFF && random.nextInt(3) == 0) {
                Location at = display.getLocation();
                for (Player player : inside) {
                    double d = player.getLocation().distanceSquared(at);
                    if (d > 144.0) {
                        continue;
                    }
                    // the tube catching: a dry click and the ballast's fizz, quieter the further off
                    float near = (float) (1.0 - Math.sqrt(d) / 12.0);
                    player.playSound(at, Sound.BLOCK_COMPARATOR_CLICK, SoundCategory.BLOCKS, 0.08f + 0.17f * near,
                            1.6f + random.nextFloat() * 0.4f);
                    if (random.nextInt(4) == 0) {
                        player.playSound(at, Sound.BLOCK_REDSTONE_TORCH_BURNOUT, SoundCategory.BLOCKS,
                                0.04f + 0.08f * near, 1.7f + random.nextFloat() * 0.3f);
                    }
                }
            }
        }
    }

    private static void show(ItemDisplay display, int cmd) {
        if (display == null || !display.isValid()) {
            return;
        }
        ItemStack item = display.getItemStack();
        if (item == null) {
            return;
        }
        ItemStack next = item.clone();
        ItemMeta meta = next.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.setCustomModelData(cmd);
        next.setItemMeta(meta);
        display.setItemStack(next);
    }

    /** The world prop nearest {@code at} within {@code reach} that shows one of {@code cmds}, or null. */
    private static ItemDisplay findProp(Location at, double reach, int... cmds) {
        if (at.getWorld() == null || !at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return null;
        }
        ItemDisplay best = null;
        double bestD = Double.MAX_VALUE;
        for (ItemDisplay d : at.getWorld().getNearbyEntitiesByType(ItemDisplay.class, at, reach)) {
            ItemStack item = d.getItemStack();
            ItemMeta meta = item == null ? null : item.getItemMeta();
            if (meta == null || !meta.hasCustomModelData()) {
                continue;
            }
            int cmd = meta.getCustomModelData();
            boolean match = false;
            for (int c : cmds) {
                match |= c == cmd;
            }
            double dist = d.getLocation().distanceSquared(at);
            if (match && dist < bestD) {
                best = d;
                bestD = dist;
            }
        }
        return best;
    }

    /**
     * The figure at the far bend: whoever is near and not looking at it finds it facing them when they look back.
     * It turns in one go, never while seen. With nobody near it faces the rock again.
     */
    private void figure(List<Player> inside) {
        if (tick % 10 != 0) {
            return;
        }
        if (inside.isEmpty()) {
            if (figure != null && figure.isValid() && figureHome != null && !Float.isNaN(figureYaw)) {
                face(figure, figureHome);
                figureYaw = Float.NaN;
            }
            return;
        }
        if ((figure == null || !figure.isValid()) && tick % 40 == 0) {
            Player first = inside.get(0);
            figure = findProp(first.getLocation(), FIGURE_SEARCH, FIGURE);
            figureHome = figure == null ? null : new Quaternionf(figure.getTransformation().getLeftRotation());
            figureYaw = Float.NaN;
        }
        if (figure == null || !figure.isValid() || figureHome == null) {
            return;
        }
        Location at = figure.getLocation();
        Player nearest = null;
        double best = FIGURE_REACH * FIGURE_REACH;
        for (Player player : inside) {
            if (!player.getWorld().equals(at.getWorld())) {
                continue;
            }
            double d = player.getLocation().distanceSquared(at);
            if (d < best) {
                best = d;
                nearest = player;
            }
            if (seen(player, at)) {
                return;                                        // somebody has it in view: it stays as it is
            }
        }
        if (nearest == null) {
            return;
        }
        Location p = nearest.getLocation();
        float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - at.getX()), p.getZ() - at.getZ()));
        if (!Float.isNaN(figureYaw) && Math.abs(wrap(yaw - figureYaw)) < 20f) {
            return;
        }
        figureYaw = yaw;
        face(figure, new Quaternionf().rotateY((float) Math.toRadians(-yaw)));
    }

    private static boolean seen(Player player, Location at) {
        Location eye = player.getEyeLocation();
        Vector to = at.clone().add(0, 1.2, 0).toVector().subtract(eye.toVector());
        if (to.lengthSquared() < 1.0e-6) {
            return true;
        }
        double angle = Math.toDegrees(eye.getDirection().angle(to));
        return angle < UNSEEN;
    }

    private static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d > 180f) {
            d -= 360f;
        } else if (d < -180f) {
            d += 360f;
        }
        return d;
    }

    private static void face(ItemDisplay display, Quaternionf left) {
        Transformation now = display.getTransformation();
        display.setInterpolationDuration(0);
        display.setTransformation(new Transformation(now.getTranslation(), left, now.getScale(), now.getRightRotation()));
    }

    static BlockData level(int base, double factor) {
        Light data = (Light) Material.LIGHT.createBlockData();
        data.setLevel(Math.max(0, Math.min(15, (int) Math.round(base * factor))));
        return data;
    }

    private static void restore(Player player, Lamp lamp) {
        Block block = player.getWorld().getBlockAt(lamp.x(), lamp.y(), lamp.z());
        player.sendBlockChange(block.getLocation(), block.getBlockData());
    }

    private Location core(Location at) {
        return new Location(at.getWorld(), core[0], core[1], core[2]);
    }

    private double toCore(Location at) {
        if (core == null) {
            return Double.MAX_VALUE;
        }
        double dx = core[0] - at.getX();
        double dy = core[1] - at.getY();
        double dz = core[2] - at.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * The orb: the beacon's long hum (kept, Robb liked it), a heartbeat so faint you are not sure you hear it, quicker
     * the closer you stand, and now and then the orb glitches. The game's sculk click that sounded like a creature
     * is gone (2026-12-19, Robb).
     */
    private void hum(Player player, Location at, Walker w) {
        double d = toCore(at);
        if (d > HEART_REACH) {
            return;
        }
        Location orb = core(at);
        if (d <= HUM_REACH && tick % 80 == 0) {
            player.playSound(orb, Sound.BLOCK_BEACON_AMBIENT, SoundCategory.AMBIENT, 0.7f, 0.55f);
        }
        if (tick >= w.nextBeat) {
            // gaaanz leise: a slow beat at the edge, a little quicker and only a little louder at the orb
            float near = (float) Math.max(0.0, 1.0 - d / HEART_REACH);
            player.playSound(orb, Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, 0.05f + 0.13f * near, 0.72f);
            w.nextBeat = tick + Math.round(30 - 10 * near);
        }
        if (d <= HUM_REACH && tick >= w.nextGlitch) {
            if (w.nextGlitch != 0) {
                glitch(player, orb);
            }
            w.nextGlitch = tick + 160 + random.nextInt(260);
        }
    }

    /** Where a player faces, level, never zero (straight up or down counts as east). */
    private static Vector flat(Location at) {
        Vector v = at.getDirection().setY(0);
        return v.lengthSquared() < 1.0e-6 ? new Vector(1, 0, 0) : v.normalize();
    }

    /** The orb's own voice: broken machine noise, never a creature. One of a few shapes, each with the hall on it. */
    private void glitch(Player player, Location orb) {
        switch (random.nextInt(4)) {
            case 0 -> {                                               // data scream: a burst of wrong notes, dying
                for (int i = 0; i < 9; i++) {
                    float pitch = 0.5f + random.nextFloat() * (1.5f - i * 0.12f);
                    later(player, i, orb, Sound.BLOCK_NOTE_BLOCK_BIT, 0.35f - i * 0.025f, pitch);
                }
                later(player, 9, orb, Sound.BLOCK_BEACON_DEACTIVATE, 0.5f, 0.5f);
            }
            case 1 -> {                                               // it breathes in
                echo(player, orb, Sound.BLOCK_BEACON_POWER_SELECT, 0.45f, 0.5f, 3);
                later(player, 18, orb, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.4f, 0.5f);
            }
            case 2 -> {                                               // a stuck relay that gives up
                for (int i = 0; i < 6; i++) {
                    later(player, i * 3, orb, Sound.BLOCK_COMPARATOR_CLICK, 0.5f, 0.5f + i * 0.05f);
                }
                later(player, 20, orb, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.5f, 0.5f);
            }
            default -> {                                              // something deep turns over
                echo(player, orb, Sound.BLOCK_RESPAWN_ANCHOR_AMBIENT, 0.8f, 0.5f, 4);
                later(player, 12, orb, Sound.BLOCK_BEACON_DEACTIVATE, 0.35f, 0.62f);
            }
        }
    }

    /**
     * The hall on your own steps: every couple of blocks walked the block under you answers from the rock in a few
     * fading repeats. Sneaking stays silent. Rarely, when you stop after a walk, the steps go on behind you a little.
     */
    private void steps(Player player, Location at, Walker w) {
        if (Double.isNaN(w.x)) {
            w.x = at.getX();
            w.z = at.getZ();
            return;
        }
        double dx = at.getX() - w.x;
        double dz = at.getZ() - w.z;
        w.x = at.getX();
        w.z = at.getZ();
        double moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 4.0) {                                            // a teleport, not a walk
            return;
        }
        boolean ground = player.isOnGround() && !player.isFlying() && !player.isSneaking()
                && player.getGameMode() != org.bukkit.GameMode.SPECTATOR;
        if (ground && moved > 0.05) {
            w.walked += moved;
            if (w.walked >= STEP) {
                w.walked = 0;
                w.steps++;
                w.lastStep = tick;
                Block under = at.clone().subtract(0, 0.2, 0).getBlock();
                Sound step = under.getType().isAir() ? Sound.BLOCK_STONE_STEP
                        : under.getBlockData().getSoundGroup().getStepSound();
                Location back = at.clone().subtract(flat(at).multiply(5));
                for (int k = 1; k <= 3; k++) {
                    later(player, 3 + k * 4, back, step, 0.22f / k, 0.92f - k * 0.04f);
                }
            }
            return;
        }
        // stopped after a real walk: now and then the steps go on behind you, then stop too
        if (w.steps >= 6 && tick - w.lastStep == 8 && tick - w.followedAt > 1200 && random.nextInt(5) == 0
                && toCore(at) > 14) {
            w.followedAt = tick;
            Location behind = at.clone().subtract(flat(at).multiply(9));
            int n = 2 + random.nextInt(3);
            for (int i = 0; i < n; i++) {
                Location p = behind.clone().add(flat(at).multiply(i * 0.8));
                echoLater(player, 4 + i * 9, p, Sound.BLOCK_STONE_STEP, 0.45f, 0.8f, 2);
            }
        }
        if (tick - w.lastStep > 8) {
            w.steps = 0;
        }
    }

    /**
     * The tunnel's own life, not in the white room: a low drone under everything and, every ten to twenty-five
     * seconds, one thing you cannot see, somewhere behind or beside you, with the hall on it.
     */
    private void creep(Player player, Location at, Walker w) {
        if (toCore(at) <= 12) {
            return;
        }
        Vector ahead = flat(at);
        if (tick >= w.nextDrone) {
            player.playSound(at.clone().add(0, -3, 0), Sound.BLOCK_PORTAL_AMBIENT, SoundCategory.AMBIENT, 0.07f, 0.5f);
            w.nextDrone = tick + 100 + random.nextInt(60);
        }
        if (w.nextCreep == 0) {
            w.nextCreep = tick + 100 + random.nextInt(100);
            return;
        }
        if (tick < w.nextCreep) {
            return;
        }
        w.nextCreep = tick + 200 + random.nextInt(300);
        double side = random.nextBoolean() ? 1 : -1;
        Vector across = new Vector(-ahead.getZ() * side, 0, ahead.getX() * side);
        Location far = at.clone().subtract(ahead.clone().multiply(8 + random.nextInt(8))).add(across.multiply(3))
                .add(0, random.nextInt(5) - 2, 0);
        switch (random.nextInt(9)) {
            case 0 -> {                                               // three knocks on metal, far off
                for (int i = 0; i < 3; i++) {
                    echoLater(player, i * 9, far, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 0.22f, 0.5f, 4);
                }
            }
            case 1 -> echo(player, far, Sound.BLOCK_GRINDSTONE_USE, 0.3f, 0.5f, 4);      // a scrape
            case 2 -> echo(player, far, Sound.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, 0.22f, 0.5f, 4); // slowed lullaby
            case 3 -> echo(player, far, Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.5f, 0.55f, 5);  // a far door, shut
            case 4 -> {                                               // a number station, five tones, then nothing
                float[] tones = {0.6f, 0.6f, 0.8f, 0.53f, 0.6f};
                for (int i = 0; i < tones.length; i++) {
                    echoLater(player, i * 7, far, Sound.BLOCK_NOTE_BLOCK_BIT, 0.25f, tones[i], 2);
                }
            }
            case 5 -> {                                               // breath, right behind you; no hall
                Location neck = at.clone().subtract(ahead.clone().multiply(1.5)).add(0, 1.5, 0);
                player.playSound(neck, Sound.ENTITY_HORSE_BREATHE, SoundCategory.AMBIENT, 0.35f, 0.5f);
            }
            case 6 -> echo(player, far, Sound.BLOCK_IRON_DOOR_OPEN, 0.35f, 0.5f, 4);      // a slow creak
            case 7 -> echo(player, far, Sound.AMBIENT_SOUL_SAND_VALLEY_ADDITIONS, 0.5f, 0.7f, 3); // a whisper
            default -> {                                              // a ringing in the ears, rising then gone
                player.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 0.12f, 2.0f);
                later(player, 10, at, Sound.BLOCK_BEACON_AMBIENT, 0.12f, 2.0f);
            }
        }
    }

    /**
     * The hall: the sound now and {@code taps} repeats of it, each later, quieter, a little lower and from a little
     * further into the rock. The game has no reverb of its own, so this is the tunnel's.
     */
    private void echo(Player player, Location at, Sound sound, float volume, float pitch, int taps) {
        player.playSound(at, sound, SoundCategory.AMBIENT, volume, pitch);
        for (int k = 1; k <= taps; k++) {
            Location from = at.clone().add(random.nextGaussian() * 2 * k, 0, random.nextGaussian() * 2 * k);
            later(player, k * 5 + random.nextInt(3), from, sound, (float) (volume * Math.pow(0.5, k)),
                    Math.max(0.5f, pitch - 0.02f * k));
        }
    }

    private void echoLater(Player player, long delay, Location at, Sound sound, float volume, float pitch, int taps) {
        if (delay <= 0) {
            echo(player, at, sound, volume, pitch, taps);
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && HollowPlace.contains(player.getLocation())) {
                echo(player, at, sound, volume, pitch, taps);
            }
        }, delay);
    }

    private void later(Player player, long delay, Location at, Sound sound, float volume, float pitch) {
        if (delay <= 0) {
            player.playSound(at, sound, SoundCategory.AMBIENT, volume, pitch);
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && HollowPlace.contains(player.getLocation())) {
                player.playSound(at, sound, SoundCategory.AMBIENT, volume, pitch);
            }
        }, delay);
    }

    /** The terminal's line for one press. The first is always the same; nothing after it is ever explained. */
    private String line(Player player, int n, int inside) {
        if (n == 1) {
            return "SESSION 0 :: OBSERVER ACCEPTED";
        }
        return switch (random.nextInt(LINES.length + 3)) {
            case 0 -> "OBSERVERS: " + (inside + 1);                   // always one more than there are
            case 1 -> "HELLO " + new StringBuilder(player.getName()).reverse().toString().toUpperCase();
            case 2 -> "COUNT " + Math.max(0, --countdown);
            default -> LINES[random.nextInt(LINES.length)];
        };
    }

    @EventHandler
    public void onPress(PlayerInteractEvent event) {
        if (terminal == null || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null
                || event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block.getX() != terminal[0] || block.getY() != terminal[1] || block.getZ() != terminal[2]
                || !HollowPlace.contains(block.getLocation())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        Long last = pressed.get(player.getUniqueId());
        if (last != null && now - last < PRESS_GAP_MS) {
            return;
        }
        pressed.put(player.getUniqueId(), now);
        Location at = block.getLocation().add(0.5, 1.0, 0.5);
        player.playSound(at, Sound.BLOCK_NOTE_BLOCK_BIT, SoundCategory.BLOCKS, 0.8f, 1.9f);
        // every lamp goes dark for the one who pressed it, the power sinks, then the room's light surges once
        blackout.put(player.getUniqueId(), tick + 26);
        later(player, 4, at, Sound.BLOCK_BEACON_DEACTIVATE, 0.7f, 0.5f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                echo(player, at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.5f, 0.5f, 3);
            }
        }, 26L);
        Location lightAt = block.getLocation().add(0, 2, 0);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.sendBlockChange(lightAt, level(15, 1.0));
            }
        }, 26L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.sendBlockChange(lightAt, lightAt.getBlock().getBlockData());
            }
        }, 40L);
        int n = heard.merge(player.getUniqueId(), 1, Integer::sum);
        int inside = 0;
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (HollowPlace.contains(other.getLocation())) {
                inside++;
            }
        }
        Component title = Component.text(line(player, n, inside), COLD);
        List<Component> rows = random.nextInt(3) == 0
                ? List.of(Component.text(String.format("0x%04X", random.nextInt(0x10000)), DIM_COLD)) : List.of();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !HudNotes.whisper(player, BarChrome.Icon.SIGIL, title, COLD, rows, 90)) {
                ActionBarLane.show(player, title, 60);
            }
        }, 30L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sent.remove(event.getPlayer().getUniqueId());
        pressed.remove(event.getPlayer().getUniqueId());
        heard.remove(event.getPlayer().getUniqueId());
        blackout.remove(event.getPlayer().getUniqueId());
        walkers.remove(event.getPlayer().getUniqueId());
    }
}
