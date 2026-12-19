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
import org.bukkit.entity.Player;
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
 * <li>The tunnel's cold lamps flicker: for every player inside the Hollow the light blocks of the marks file are sent
 * a changing level (a client-side block change only; the world's block keeps its steady level, so nobody else sees
 * it, and a player who leaves gets the real block back).</li>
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
        for (Player player : Bukkit.getOnlinePlayers()) {
            Location at = player.getLocation();
            if (!HollowPlace.contains(at)) {
                continue;
            }
            here.add(player.getUniqueId());
            flicker(player, at);
            hum(player, at);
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
            player.sendBlockChange(new Location(at.getWorld(), lamp.x(), lamp.y(), lamp.z()), level(lamp.level()
                    , pattern(lamp)));
        }
    }

    /** 0..1: mostly steady, now and then a stutter or a short blackout, each lamp on its own count. */
    private double pattern(Lamp lamp) {
        long t = tick / 2 + (lamp.x() * 31L + lamp.z() * 17L);
        long slot = t / 3;
        long h = slot * 2654435761L ^ (lamp.x() * 40503L) ^ (lamp.z() * 9973L);
        int r = (int) ((h >>> 7) & 0xff);
        if (r < 9) {
            return 0.0;                                            // out
        }
        if (r < 34) {
            return 0.35 + ((r & 3) * 0.1);                         // sagging
        }
        return 1.0;
    }

    private static BlockData level(int base, double factor) {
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
