package de.aetherion.pit.hub;

import de.aetherion.core.api.HudTop;
import de.aetherion.pit.AetherionPit;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The network's compass on the hub, with one target: the moon gate (2026-12-06, Robb: "die Bossbar kann im Hub weg,
 * evt Kompass einbauen, nur mit dem Ziel Portal"). The same round radar as on every game server, top right, drawn
 * by the pack (font {@code aetherion:carrier}, the text shader moves it into place), turning with the view; the moon
 * gate is a gate mark in it (on the rim while it is further than the radar reaches), north on the rim, and under it
 * a plate with the gate's name and the metres.
 *
 * <p>The hub has no AetherionItems, so this is the hub's own HUD carrier: one invisible BLUE boss bar per player
 * whose title is the radar (registered with Core's {@link HudTop#carrier}, so a real bar such as the Sky Path's
 * timer stands under it). Codepoints and the colour code are AetherionItems' ({@code HudPen}, {@code PanelPalette},
 * {@code tools/gen_carrier.py}); they are mirrored here.
 */
public final class HubCompass implements Listener {

    private static final Key FONT = Key.key("aetherion", "carrier");
    private static final int RADAR = 0xE740;
    private static final int NORTH = 0xE747;
    private static final int GATE = 0xE9B3;
    private static final int GATE_OPEN = 0xE9B4;
    private static final int LOC = 0xE750;
    private static final int BIG = 0xE880;
    /** The mission card's way arrow (gen_carrier.py CP_ARROW, + 0..7 eighths clockwise from ahead), 7 px and a gap. */
    private static final int WAY = 0xE748;
    private static final int WAY_W = 8;
    private static final char NEG = '';
    private static final char POS = '';
    private static final int RADAR_W = 64;
    private static final int CENTRE = RADAR_W / 2;
    private static final int MARK = 7;
    private static final int LOC_CAP = 8;
    private static final int BIG_SPACE = 4;
    /** Marker ring radius in px, and the blocks it stands for (as on the game servers). */
    private static final int R = 23;
    private static final double RANGE = 48.0;
    /** Within this many blocks of the gate's middle the mark shows the gate open. */
    private static final double HERE = 6.0;
    /** PanelPalette: MARK red, radar codes 40 + 8 * state + part, parts disc / mark / label rows, palette WHITE, PLACE. */
    private static final int CARRIER_RED = 76;
    private static final int PART_DISC = 0;
    private static final int PART_MARK = 1;
    private static final int PART_LABEL = 2;
    private static final int WHITE = 0;
    private static final int PLACE = 23;
    private static final long EVERY = 2L;

    private final AetherionPit plugin;
    private final Map<UUID, Shown> screens = new HashMap<>();
    private World world;
    private Location gate;
    private BukkitTask task;

    private static final class Shown {
        final BossBar bar = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
        Component title;
    }

    public HubCompass(AetherionPit plugin) {
        this.plugin = plugin;
        HubPortals.Gate moon = plugin.portals() == null ? null : plugin.portals().gate("aetherion");
        if (moon == null || !plugin.getConfig().getBoolean("compass.enabled", true)) {
            plugin.getLogger().info("Hub compass: off (no moon gate, or compass.enabled: false).");
            return;
        }
        world = moon.world();
        gate = moon.center();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, EVERY);
        plugin.getLogger().info(String.format(java.util.Locale.ROOT,
                "Hub compass: on, top right, one target: the moon gate at %.0f %.0f.", gate.getX(), gate.getZ()));
    }

    public void stopAll() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Map.Entry<UUID, Shown> e : screens.entrySet()) {
            Player player = Bukkit.getPlayer(e.getKey());
            if (player != null) {
                hide(player, e.getValue());
            }
        }
        screens.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        screens.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        Shown shown = screens.remove(event.getPlayer().getUniqueId());
        if (shown != null) {
            hide(event.getPlayer(), shown);
        }
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getWorld() != world || !arrived(player)) {
                continue;
            }
            Shown shown = screens.get(player.getUniqueId());
            Component title = title(player);
            if (shown == null) {
                shown = new Shown();
                shown.title = title;
                shown.bar.name(title);
                screens.put(player.getUniqueId(), shown);
                HudTop.carrier(player, shown.bar);
            } else if (!Objects.equals(title, shown.title)) {
                shown.title = title;
                shown.bar.name(title);
            }
        }
        Iterator<Map.Entry<UUID, Shown>> it = screens.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Shown> e = it.next();
            Player player = Bukkit.getPlayer(e.getKey());
            if (player == null || player.getWorld() != world) {
                if (player != null) {
                    hide(player, e.getValue());
                }
                it.remove();
            }
        }
    }

    /** Not before the pack is in: without it the radar would be a row of empty boxes at the top. */
    private boolean arrived(Player player) {
        HubArrival arrival = plugin.arrival();
        return arrival == null || arrival.arrived(player);
    }

    private static void hide(Player player, Shown shown) {
        player.hideBossBar(shown.bar);
        HudTop.carrierGone(player, shown.bar);
    }

    /** The radar, the gate mark, north, and the gate's plate under it. */
    private Component title(Player player) {
        Pen pen = new Pen();
        int state = effectRows(player);
        pen.at(0).glyph(RADAR, RADAR_W + 1, radar(state, PART_DISC, WHITE));
        Location here = player.getLocation();
        double yaw = Math.toRadians(here.getYaw());
        double dist = Math.hypot(gate.getX() - here.getX(), gate.getZ() - here.getZ());
        mark(pen, state, here, yaw, gate.getX(), gate.getZ(), dist < HERE ? GATE_OPEN : GATE);
        mark(pen, state, here, yaw, here.getX(), here.getZ() - RANGE * 4, NORTH);
        String label = (HubHolograms.german(player) ? "MONDTOR " : "MOON GATE ") + Math.round(dist) + "M";
        // 2026-12-09 (Robb: "im hub-hub, gern auch oben rechts beim kompass, eine art pfeil auch nochmal zum portal
        // zeigen lassen"): the mission card's drawn way arrow in front of the gate's name, turning with the view
        int arrow = dist < HERE ? -1 : eighth(here, yaw, gate.getX(), gate.getZ());
        int arrowW = arrow < 0 ? 0 : WAY_W + 2;
        int width = arrowW + bigWidth(label) + 2 * LOC_CAP + 2;
        int x0 = Math.min(RADAR_W / 2 - width / 2, RADAR_W - width);
        pen.at(x0).plate(width, radar(state, PART_LABEL, WHITE));
        if (arrow >= 0) {
            pen.at(x0 + LOC_CAP + 1).glyph(WAY + arrow, WAY_W, radar(state, PART_LABEL + 1, WHITE));
        }
        pen.at(x0 + LOC_CAP + 1 + arrowW).big(label, radar(state, PART_LABEL + 1, PLACE));
        return pen.build();
    }

    /** Where (x, z) lies from the player's view: eighths clockwise from straight ahead (0 ahead, 2 right). */
    private static int eighth(Location here, double yaw, double x, double z) {
        double dx = x - here.getX();
        double dz = z - here.getZ();
        double sx = -dx * Math.cos(yaw) - dz * Math.sin(yaw);
        double sy = dx * Math.sin(yaw) - dz * Math.cos(yaw);
        double angle = Math.atan2(sx, -sy);
        return Math.floorMod((int) Math.round(angle / (Math.PI / 4.0)), 8);
    }

    /** Projects (x, z) into the disc (forward is up) and draws {@code glyph} centred on it, on the rim when far. */
    private static void mark(Pen pen, int state, Location here, double yaw, double x, double z, int glyph) {
        double dx = x - here.getX();
        double dz = z - here.getZ();
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double sx = -dx * cos - dz * sin;
        double sy = dx * sin - dz * cos;
        double px = sx * R / RANGE;
        double py = sy * R / RANGE;
        double len = Math.hypot(px, py);
        if (len > R) {
            px *= R / len;
            py *= R / len;
        }
        int gx = CENTRE + (int) Math.round(px) - MARK / 2;
        int gy = CENTRE + (int) Math.round(py) - MARK / 2;
        pen.at(gx).glyph(glyph, MARK + 1, radar(state, PART_MARK, gy + 64));
    }

    /** Vanilla effect icon rows the radar steps under: 0 none, 1 beneficial row, 2 the second row too. */
    private static int effectRows(Player player) {
        int rows = 0;
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (!effect.hasIcon()) {
                continue;
            }
            if (effect.getType().getEffectCategory() != PotionEffectType.Category.BENEFICIAL) {
                return 2;
            }
            rows = 1;
        }
        return rows;
    }

    /** PanelPalette.radar: (76, 4 * code, b), code 40 + 8 * state + part. */
    static TextColor radar(int state, int part, int b) {
        int code = 40 + 8 * Math.max(0, Math.min(2, state)) + Math.max(0, Math.min(7, part));
        return TextColor.color(CARRIER_RED, 4 * code, Math.max(0, Math.min(255, b)));
    }

    static int bigCore(char c) {
        return switch (c) {
            case '\'', '.' -> 1;
            case '(', ')' -> 2;
            case 'I', '-', '1' -> 3;
            default -> 5;
        };
    }

    static int bigWidth(String text) {
        if (text.isEmpty()) {
            return 0;
        }
        int px = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            px += c == ' ' ? BIG_SPACE : bigCore(c) + 1;
        }
        return px + 1;
    }

    /** The carrier pen (AetherionItems' HudPen, the parts the radar needs): x in art px, back to 0 at the end. */
    static final class Pen {
        private final TextComponent.Builder out = Component.text();
        private final StringBuilder run = new StringBuilder();
        private TextColor runColor = TextColor.color(0xFFFFFF);
        private int x;

        Pen at(int target) {
            if (target != x) {
                run.append(space(target - x));
                x = target;
            }
            return this;
        }

        Pen glyph(int codepoint, int advance, TextColor place) {
            if (!place.equals(runColor) && run.length() > 0) {
                flush();
            }
            runColor = place;
            run.append((char) codepoint);
            x += advance;
            return this;
        }

        /** Location plate {@code width} px wide (caps included). */
        Pen plate(int width, TextColor place) {
            int x0 = x;
            glyph(LOC, LOC_CAP + 1, place);
            at(x0 + LOC_CAP);
            int mid = Math.max(0, width - 2 * LOC_CAP);
            for (int bit = 6; bit >= 0 && mid > 0; bit--) {
                int step = 1 << bit;
                while (mid >= step) {
                    int from = x;
                    glyph(LOC + 2 + bit, step + 1, place);
                    at(from + step);
                    mid -= step;
                }
            }
            at(x0 + Math.max(width, 2 * LOC_CAP) - LOC_CAP);
            return glyph(LOC + 1, LOC_CAP + 1, place);
        }

        /** 5x7 caps and digits, the menu-title lettering. */
        Pen big(String text, TextColor place) {
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == ' ') {
                    at(x + BIG_SPACE);
                } else if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) {
                    glyph(BIG + (c - 0x20), bigCore(c) + 3, place);
                    at(x - 2);
                }
            }
            return this;
        }

        Component build() {
            at(0);
            flush();
            return out.build();
        }

        private void flush() {
            if (run.length() == 0) {
                return;
            }
            out.append(Component.text(run.toString(), runColor).font(FONT));
            run.setLength(0);
        }

        /** Space-provider chars of the carrier font totalling {@code px} (powers of two, either sign). */
        static String space(int px) {
            if (px == 0) {
                return "";
            }
            char base = px < 0 ? NEG : POS;
            int left = Math.abs(px);
            StringBuilder s = new StringBuilder();
            for (int bit = 7; bit >= 0; bit--) {
                int step = 1 << bit;
                while (left >= step) {
                    s.append((char) (base + bit));
                    left -= step;
                }
            }
            return s.toString();
        }
    }
}
