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
 * <li>The tunnel's cold lamps flicker like a failing office tube (2026-12-19, Robb: "so ein typisches flackerndes
 * Bürolicht"): steady most of the time, then a lamp stutters for a second or two, quick on-off with a tick each time
 * it catches, and now and then one stays dead for a few seconds with only a blink. Every lamp on its own count, the
 * same for everyone ({@link #state}). The light: the light blocks of the marks file are sent the level per player
 * (client side only; a player who leaves gets the real block back). The tube: its prop shows the dead model
 * ({@code secret_beacon_off}) while it is out, and the lit one again when nobody is down there.</li>
 * <li>The figure that faces the rock turns to face you whenever you are not looking at it, and back to the rock
 * when nobody is near (2026-12-19, Robb: "die Prop kann sich bewegen ... völlig ausrasten"). The rings round the
 * seed turn by themselves (Core PropSpin, 9629).</li>
 * <li>The orb in the white room hums: a low tone now and then, a rarer click, for whoever stands within ten
 * blocks.</li>
 * <li>The terminal is a barrier block in its cell: pressed, it chirps, the room's light surges once, and a short
 * cold line comes up on the HUD's note lane. Never the chat.</li>
 * </ul>
 * Marks: {@code hollow.marks} (written by {@code AetherionHub/tools/mainisle/hollow_cols.py}).
 */
public final class HollowLife implements Listener, Runnable {

    private static final String RESOURCE = "hollow.marks";
    private static final double HUM_REACH = 10.0;
    private static final double LAMP_REACH = 24.0;
    private static final long PRESS_GAP_MS = 2500L;
    private static final TextColor COLD = TextColor.color(0xBFE9FF);
    private static final String[] LINES = {
            "It is not time yet.", "You were not expected.", "Not yet. Not you.", "Keep the door shut.",
            "It heard you come in.", "Still counting."};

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
    private long tick;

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
            hum(player, at);
        }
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
            Tube tube = state(lamp.x(), lamp.z(), tick);
            player.sendBlockChange(new Location(at.getWorld(), lamp.x(), lamp.y(), lamp.z()), level(lamp.level(),
                    tube == Tube.ON ? 1.0 : tube == Tube.DIM ? 0.4 : 0.0));
        }
    }

    /**
     * A failing fluorescent tube, the same for every player: each lamp's time runs in windows of {@link #WINDOW}
     * ticks, offset per lamp. About seven windows in ten are calm. A stuttering window starts with a second or two
     * of quick on-off (2 to 6 ticks each), sometimes a weak glow between, then holds. About one in eighteen is dead:
     * out for the window but for two short blinks. Pure: {@code HollowLifeTest} holds the share of each.
     */
    static Tube state(int x, int z, long tick) {
        long offset = Math.floorMod(x * 73L + z * 151L, (long) WINDOW);
        long t = tick + offset;
        long window = Math.floorDiv(t, (long) WINDOW);
        int in = (int) Math.floorMod(t, (long) WINDOW);
        long h = mix(window * 0x9E3779B97F4A7C15L ^ (x * 0x632BE59BD9B4E019L) ^ (z * 0x85157AF5L));
        int kind = (int) ((h >>> 8) & 0xff);
        if (kind < 14) {                                             // dead: dark but for two blinks
            int blink = 30 + (int) ((h >>> 20) & 31);
            return (in >= blink && in < blink + 3) || (in >= blink + 7 && in < blink + 9) ? Tube.DIM : Tube.OFF;
        }
        if (kind < 80) {                                             // stutters, then holds
            int span = 20 + (int) ((h >>> 24) & 31);
            if (in >= span) {
                return Tube.ON;
            }
            long step = mix(h ^ (in / 2 + 1) * 0xD6E8FEB86659FD93L);
            int r = (int) ((step >>> 12) & 0xff);
            return r < 120 ? Tube.OFF : r < 150 ? Tube.DIM : Tube.ON;
        }
        return Tube.ON;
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
            if (before == Tube.OFF && tube != Tube.OFF) {
                Location at = display.getLocation();
                for (Player player : inside) {
                    if (player.getLocation().distanceSquared(at) <= 144.0) {
                        player.playSound(at, Sound.BLOCK_COMPARATOR_CLICK, SoundCategory.BLOCKS, 0.25f,
                                1.7f + random.nextFloat() * 0.3f);
                        if (random.nextInt(6) == 0) {
                            player.playSound(at, Sound.BLOCK_REDSTONE_TORCH_BURNOUT, SoundCategory.BLOCKS, 0.08f, 1.9f);
                        }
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

    private void hum(Player player, Location at) {
        if (core == null || tick % 20 != 0) {
            return;
        }
        double dx = core[0] - at.getX();
        double dy = core[1] - at.getY();
        double dz = core[2] - at.getZ();
        if (dx * dx + dy * dy + dz * dz > HUM_REACH * HUM_REACH) {
            return;
        }
        // the beacon's hum is long: one every four seconds, never on top of itself; a click now and then
        if (tick % 80 == 0) {
            player.playSound(new Location(at.getWorld(), core[0], core[1], core[2]), Sound.BLOCK_BEACON_AMBIENT,
                    SoundCategory.AMBIENT, 0.7f, 0.55f);
        }
        if (random.nextInt(9) == 0) {
            player.playSound(new Location(at.getWorld(), core[0], core[1], core[2]),
                    Sound.BLOCK_SCULK_SENSOR_CLICKING, SoundCategory.AMBIENT, 0.6f, 0.5f + random.nextFloat() * 0.3f);
        }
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
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.BLOCKS, 0.5f, 0.5f);
            }
        }, 6L);
        // the room's light surges once: the cell above the console, client side only
        Location lightAt = block.getLocation().add(0, 2, 0);
        player.sendBlockChange(lightAt, level(15, 1.0));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.sendBlockChange(lightAt, lightAt.getBlock().getBlockData());
            }
        }, 14L);
        int n = heard.merge(player.getUniqueId(), 1, Integer::sum);
        String line = n == 1 ? LINES[0] : LINES[1 + random.nextInt(LINES.length - 1)];
        Component title = Component.text(line, COLD);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !HudNotes.show(player, BarChrome.Icon.SIGIL, title, COLD, List.of(), 90)) {
                ActionBarLane.show(player, title, 60);
            }
        }, 10L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sent.remove(event.getPlayer().getUniqueId());
        pressed.remove(event.getPlayer().getUniqueId());
        heard.remove(event.getPlayer().getUniqueId());
    }
}
