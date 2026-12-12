package de.aetherion.core.api;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The focus element: one short-lived bar right under the crosshair, where the eyes already are while a quick-time
 * moment runs (the cast and the strike, aiming a fell, the catch window, the strike rhythm, a crafting rite).
 *
 * <p>These used to be boss bars at the top of the screen, stacked on top of whatever was already up there. Now a
 * plugin posts what its moment looks like ({@link Focus}: a filling bar, or a timing track with a window, a sweet
 * spot and a moving marker) and refreshes it while it runs; a post lives {@link #DEFAULT_TICKS} unless refreshed,
 * so nothing gets stuck if its owner forgets to {@link #clear}. One element shows at a time: the highest
 * {@link Focus#priority()}, then the newest.
 *
 * <p>The pack draws it at the HUD's own size (it does not grow with a large GUI scale). Where the pack-drawn HUD
 * is not up ({@link HudCanvas#draws} false) the same moment shows as a boss bar through {@link HudTop}, with the
 * track drawn in text, exactly as these moments looked before.
 */
public final class HudFocus {

    /** How long a post lives without a refresh. */
    public static final int DEFAULT_TICKS = 40;

    /** The mood of the element; the HUD picks the colour from it. */
    public enum Tint {
        /** Waiting, nothing to do yet. */
        IDLE,
        /** Steady progress. */
        CALM,
        /** Get ready, almost there. */
        READY,
        /** Now: in the window. */
        HOT,
        /** On target, done well. */
        GOOD,
        /** Careful, about to slip. */
        WARN,
        /** Missed, blocked, cooling down. */
        BAD,
        /** Pets, rites, anything arcane. */
        MAGIC;

        /** The tint a boss bar of this colour meant (for meters that used to be one). */
        public static Tint of(BossBar.Color color) {
            if (color == null) {
                return CALM;
            }
            return switch (color) {
                case WHITE -> IDLE;
                case BLUE -> CALM;
                case YELLOW -> READY;
                case GREEN -> GOOD;
                case RED -> BAD;
                case PURPLE, PINK -> MAGIC;
            };
        }
    }

    /**
     * One focus element.
     *
     * @param owner    stable id of the poster ({@code "fishing"}, {@code "fell"}, {@code "catch"} ...)
     * @param label    what to do now, legacy {@code §} colours allowed; shown under the bar at its full length
     * @param fill     0..1 for a filling bar; negative for none (a track shows its window instead)
     * @param notches  tick marks across a filling bar (like a notched boss bar), 0 for none
     * @param cells    a timing track of this many cells (0 = a plain bar)
     * @param marker   the moving marker's cell on a track, negative for none
     * @param time     0..1 time left, drawn as a thin strip under the bar; negative for none
     * @param markerIcon a small icon drawn as the marker (null = the lit tick)
     */
    public record Focus(String owner, int priority, BarChrome.Icon icon, String label, float fill, Tint tint,
                        int notches, int cells, int zoneFrom, int zoneSize, int bestFrom, int bestSize, int marker,
                        Tint markerTint, float time, Tint timeTint, BarChrome.Icon markerIcon) {

        /** A filling bar ({@code fill} 0..1). */
        public static Focus bar(String owner, BarChrome.Icon icon, String label, double fill, Tint tint) {
            return new Focus(owner, 0, icon, label, clamp(fill), tint == null ? Tint.CALM : tint, 0, 0, 0, 0, 0, 0,
                    -1, null, -1f, null, null);
        }

        /** A timing track: {@code cells} cells, a window of {@code zoneSize} from {@code zoneFrom}, a marker. */
        public static Focus track(String owner, BarChrome.Icon icon, String label, int cells, int zoneFrom, int zoneSize,
                                  int marker, Tint tint) {
            int n = Math.max(1, cells);
            return new Focus(owner, 0, icon, label, -1f, tint == null ? Tint.CALM : tint, 0, n,
                    Math.max(0, Math.min(n, zoneFrom)), Math.max(0, zoneSize), 0, 0, marker, null, -1f, null, null);
        }

        /** The sweet spot inside the window (brighter). */
        public Focus best(int from, int size) {
            return new Focus(owner, priority, icon, label, fill, tint, notches, cells, zoneFrom, zoneSize,
                    Math.max(0, from), Math.max(0, size), marker, markerTint, time, timeTint, markerIcon);
        }

        /** Time left, 0..1, as a thin strip under the bar. */
        public Focus time(double left, Tint tint) {
            return new Focus(owner, priority, icon, label, fill, this.tint, notches, cells, zoneFrom, zoneSize, bestFrom,
                    bestSize, marker, markerTint, clamp(left), tint == null ? this.tint : tint, markerIcon);
        }

        public Focus notches(int count) {
            return new Focus(owner, priority, icon, label, fill, tint, Math.max(0, Math.min(40, count)), cells, zoneFrom,
                    zoneSize, bestFrom, bestSize, marker, markerTint, time, timeTint, markerIcon);
        }

        /** The marker's own colour (default: white, or the tint while it is in the window). */
        public Focus marker(Tint tint) {
            return new Focus(owner, priority, icon, label, fill, this.tint, notches, cells, zoneFrom, zoneSize, bestFrom,
                    bestSize, marker, tint, time, timeTint, markerIcon);
        }

        /** Draw the marker as this small icon riding the track (the fish on the line) instead of the lit tick. */
        public Focus markerIcon(BarChrome.Icon icon) {
            return new Focus(owner, priority, this.icon, label, fill, tint, notches, cells,
                    zoneFrom, zoneSize, bestFrom, bestSize, marker, markerTint, time, timeTint, icon);
        }

        public Focus priority(int value) {
            return new Focus(owner, value, icon, label, fill, tint, notches, cells, zoneFrom, zoneSize, bestFrom,
                    bestSize, marker, markerTint, time, timeTint, markerIcon);
        }

        public boolean track() {
            return cells > 0;
        }

        private static float clamp(double value) {
            if (Double.isNaN(value)) {
                return 0f;
            }
            return value < 0.0 ? -1f : (float) Math.min(1.0, value);
        }
    }

    private record Entry(Focus focus, long until, long seq) {
    }

    private static final Map<UUID, Map<String, Entry>> ENTRIES = new ConcurrentHashMap<>();
    /** Owners whose element is drawn slim: a thin short strip and one short line, no frame. */
    private static final java.util.Set<String> SLIM = ConcurrentHashMap.newKeySet();
    /** Boss bars standing in for the element where the pack HUD is not up. */
    private static final Map<UUID, BossBar> FALLBACK = new ConcurrentHashMap<>();
    private static long seq;

    private HudFocus() {
    }

    public static void show(Player player, Focus focus) {
        show(player, focus, DEFAULT_TICKS);
    }

    /** Post (or refresh) {@code focus} for {@code ticks}; the same owner replaces its last post. */
    public static void show(Player player, Focus focus, int ticks) {
        if (player == null || focus == null || focus.owner() == null) {
            return;
        }
        if (!Bukkit.isPrimaryThread()) {
            org.bukkit.plugin.Plugin core = Bukkit.getPluginManager().getPlugin("AetherionCore");
            if (core != null && core.isEnabled()) {
                Bukkit.getScheduler().runTask(core, () -> show(player, focus, ticks));
            }
            return;
        }
        long now = Bukkit.getCurrentTick();
        Map<String, Entry> mine = ENTRIES.computeIfAbsent(player.getUniqueId(), id -> new ConcurrentHashMap<>());
        Entry old = mine.get(focus.owner());
        if (old != null && old.focus().equals(focus) && old.until() - now > ticks / 2) {
            return;
        }
        mine.put(focus.owner(), new Entry(focus, now + Math.max(1, ticks), old == null ? ++seq : old.seq()));
        refresh(player);
    }

    /**
     * A timed moment that keeps its state in an Adventure boss bar (a crafting rite's timer): its title, fill and
     * colour go under the crosshair instead of the bar itself. Call again whenever the bar changed.
     */
    public static void show(Player player, String owner, BarChrome.Icon icon, BossBar bar, int ticks) {
        if (player == null || bar == null) {
            return;
        }
        String label = LegacyComponentSerializer.legacySection().serialize(HudTop.clean(bar.name()));
        int notches = switch (bar.overlay()) {
            case NOTCHED_6 -> 6;
            case NOTCHED_10 -> 10;
            case NOTCHED_12 -> 12;
            case NOTCHED_20 -> 20;
            case PROGRESS -> 0;
        };
        show(player, Focus.bar(owner, icon, label, bar.progress(), Tint.of(bar.color())).notches(notches), ticks);
    }

    /** Take {@code owner}'s element down (no-op without one). */
    public static void clear(Player player, String owner) {
        if (player == null || owner == null) {
            return;
        }
        Map<String, Entry> mine = ENTRIES.get(player.getUniqueId());
        if (mine != null && mine.remove(owner) != null) {
            refresh(player);
        }
    }

    public static void clear(UUID playerId, String owner) {
        if (playerId == null || owner == null) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            clear(player, owner);
            return;
        }
        Map<String, Entry> mine = ENTRIES.get(playerId);
        if (mine != null) {
            mine.remove(owner);
        }
    }

    /** True while {@code owner} has a live element for this player (shown or waiting behind another). */
    public static boolean showing(Player player, String owner) {
        if (player == null || owner == null) {
            return false;
        }
        Map<String, Entry> mine = ENTRIES.get(player.getUniqueId());
        Entry entry = mine == null ? null : mine.get(owner);
        return entry != null && entry.until() > Bukkit.getCurrentTick();
    }

    /**
     * From now on {@code owner}'s element is drawn slim (Robb 2026-12-04 on the Strike Rhythm: "mach es kleiner,
     * nicht löschen"): a thin strip half as wide, one short line under it, no frame and no icon. For meters that run
     * the whole time something is done, where the full element is too much in the middle of the screen.
     */
    public static void slim(String owner) {
        if (owner != null) {
            SLIM.add(owner);
        }
    }

    public static boolean slim(Focus focus) {
        return focus != null && focus.owner() != null && SLIM.contains(focus.owner());
    }

    /** The element to draw for {@code player} right now, or null. */
    public static Focus current(Player player) {
        if (player == null) {
            return null;
        }
        Map<String, Entry> mine = ENTRIES.get(player.getUniqueId());
        if (mine == null || mine.isEmpty()) {
            return null;
        }
        long now = Bukkit.getCurrentTick();
        Entry best = null;
        for (Iterator<Entry> it = mine.values().iterator(); it.hasNext(); ) {
            Entry entry = it.next();
            if (entry.until() <= now) {
                it.remove();
                continue;
            }
            if (best == null || entry.focus().priority() > best.focus().priority()
                    || (entry.focus().priority() == best.focus().priority() && entry.seq() > best.seq())) {
                best = entry;
            }
        }
        return best == null ? null : best.focus();
    }

    /** Called by {@link HudTop}'s sweep: posts that ran out, the HUD coming or going. */
    static void sweep() {
        for (UUID id : ENTRIES.keySet()) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                forget(id);
                continue;
            }
            Map<String, Entry> mine = ENTRIES.get(id);
            boolean expired = false;
            if (mine != null) {
                long now = Bukkit.getCurrentTick();
                expired = mine.values().removeIf(entry -> entry.until() <= now);
                if (mine.isEmpty()) {
                    ENTRIES.remove(id, mine);
                }
            }
            if (expired || FALLBACK.containsKey(id)) {
                refresh(player);
            }
        }
        for (UUID id : FALLBACK.keySet()) {
            if (!ENTRIES.containsKey(id)) {
                Player player = Bukkit.getPlayer(id);
                BossBar bar = FALLBACK.remove(id);
                if (bar != null) {
                    HudTop.hide(id, bar);
                }
                if (player != null) {
                    HudCanvas.repaint(player);
                }
            }
        }
    }

    static void forget(UUID playerId) {
        ENTRIES.remove(playerId);
        BossBar bar = FALLBACK.remove(playerId);
        if (bar != null) {
            HudTop.hide(playerId, bar);
        }
    }

    private static void refresh(Player player) {
        Focus focus = current(player);
        if (focus == null || HudCanvas.draws(player)) {
            BossBar bar = FALLBACK.remove(player.getUniqueId());
            if (bar != null) {
                HudTop.hide(player, bar);
            }
            HudCanvas.repaint(player);
            return;
        }
        fallback(player, focus);
    }

    // ------------------------------------------------------------------ boss bar stand-in

    private static void fallback(Player player, Focus focus) {
        BarChrome.Family family = focus.icon() == BarChrome.Icon.MILL || focus.icon() == BarChrome.Icon.ANVIL
                ? BarChrome.Family.RITUAL : BarChrome.Family.GATHER;
        StringBuilder title = new StringBuilder(focus.label() == null ? "" : focus.label());
        if (focus.track()) {
            title.append("  ");
            int bestTo = focus.bestFrom() + focus.bestSize();
            int zoneTo = focus.zoneFrom() + focus.zoneSize();
            for (int i = 0; i < focus.cells(); i++) {
                if (i == focus.marker()) {
                    title.append(focus.tint() == Tint.GOOD ? "§a┃" : focus.tint() == Tint.HOT ? "§e┃" : "§f┃");
                } else if (focus.bestSize() > 0 && i >= focus.bestFrom() && i < bestTo) {
                    title.append("§a▌");
                } else if (i >= focus.zoneFrom() && i < zoneTo) {
                    title.append("§2▌");
                } else {
                    title.append("§8▌");
                }
            }
        }
        float progress = focus.time() >= 0f ? focus.time() : Math.max(0f, focus.fill());
        BossBar.Color color = switch (focus.tint()) {
            case IDLE -> BossBar.Color.WHITE;
            case CALM -> BossBar.Color.WHITE; // BLUE is the HUD carrier's: its background is clear in the pack
            case READY, HOT -> BossBar.Color.YELLOW;
            case GOOD -> BossBar.Color.GREEN;
            case WARN, BAD -> BossBar.Color.RED;
            case MAGIC -> BossBar.Color.PURPLE;
        };
        BossBar.Overlay overlay = focus.notches() >= 20 ? BossBar.Overlay.NOTCHED_20
                : focus.notches() >= 12 ? BossBar.Overlay.NOTCHED_12
                : focus.notches() >= 10 ? BossBar.Overlay.NOTCHED_10
                : focus.notches() >= 6 ? BossBar.Overlay.NOTCHED_6 : BossBar.Overlay.PROGRESS;
        var name = LegacyComponentSerializer.legacySection()
                .deserialize(BarChrome.legacy(family, focus.icon(), title.toString()));
        BossBar bar = FALLBACK.computeIfAbsent(player.getUniqueId(),
                id -> BossBar.bossBar(name, progress, color, overlay));
        bar.name(name);
        bar.progress(progress);
        bar.color(color);
        bar.overlay(overlay);
        HudTop.show(player, bar, HudTop.Tier.EVENT, 1);
    }
}
