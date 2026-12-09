package de.aetherion.core.api;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The top of the screen, for the whole network: at most one boss bar, right under the HUD carrier.
 *
 * <p>A plugin that wants a bar up there claims it here with a {@link Tier} instead of showing it itself. Core puts
 * the best claim on screen (boss before event before progress; within a tier the higher weight, then the newest)
 * and keeps the rest: they come back the moment it goes, and meanwhile the HUD draws them as small cards under the
 * compass, top right ({@link #cards}). The tiers below {@link Tier#PROGRESS} never take the top at all: the second
 * bar of a boss (phase, enrage, dread), calm status lines and soft hints always sit under the compass.
 *
 * <p>Without the pack-drawn HUD ({@link HudCanvas#draws} false: AetherionItems off, classic HUD) there are no cards.
 * Then every tier queues for the top, so nothing is ever lost, it only waits its turn.
 *
 * <p>A bar stays its plugin's own object (Adventure or Bukkit), with its own title, colour and progress; only who
 * sees it is decided here. A claimed bar must never be shown or hidden by hand ({@code showBossBar},
 * {@code addPlayer}, {@code removePlayer}, {@code removeAll}): use {@link #show} and {@link #hide}. A Bukkit bar
 * switched invisible ({@code setVisible(false)}) simply steps aside until it is visible again.
 *
 * <p>The HUD carrier (an invisible bar whose title is the pack-drawn HUD) must be the first bar a client has. Its
 * owner registers it through {@link #carrier}; a top bar that was up before it is moved behind it.
 */
public final class HudTop {

    /** What a bar is about. The order is the order on screen. */
    public enum Tier {
        /** A boss or mini-boss fight: its HP. Rites and escorts that are fights. */
        BOSS(600, true),
        /** A boss's second bar (phase, enrage, dread): always a card under the compass, the first one. */
        DETAIL(550, false),
        /** A timed happening: isle events, scarecrow and bird raids, an encounter's clearance, a parkour run. */
        EVENT(500, true),
        /** Where you are in something: the tutorial, isle lessons, the tracked quest, a dungeon floor, the island tour. */
        PROGRESS(400, true),
        /** A calm status line (an island's production): always a card under the compass. */
        STATUS(200, false),
        /** Soft hints and way-finders: always a card under the compass. */
        HINT(100, false);

        final int rank;
        final boolean top;

        Tier(int rank, boolean top) {
            this.rank = rank;
            this.top = top;
        }

        /** False for the tiers that only ever show as a card under the compass. */
        public boolean takesTop() {
            return top;
        }
    }

    /** One claim as the HUD draws it under the compass. */
    public record Card(Tier tier, Component text, float progress, BossBar.Color color, BarChrome.Family family,
                       BarChrome.Icon icon) {
    }

    private static final class Claim {
        final Object bar;
        Tier tier;
        int weight;
        final long seq;

        Claim(Object bar, Tier tier, int weight, long seq) {
            this.bar = bar;
            this.tier = tier;
            this.weight = weight;
            this.seq = seq;
        }
    }

    private static final class Screen {
        final Map<Object, Claim> claims = new IdentityHashMap<>();
        Claim top;
        BossBar carrier;
    }

    /**
     * Whether a {@link Tier#PROGRESS} bar (the task at hand: tutorial step, tracked quest) may take the top middle.
     * False since 2026-12-06 (Robb's fourth run: too much at once, "wir brauchen ein klares System"): the top middle
     * is for a fight or an event; what to do next is a card under the compass, top right, with the other tasks.
     * {@code hud.progress-on-top: true} brings the bar back. Without the pack-drawn HUD it queues for the top as ever.
     */
    private static volatile boolean progressOnTop;

    /** What a card shows for a bar whose own progress and colour say nothing ({@link #look}). */
    private record Look(float progress, BossBar.Color color) {
    }

    private static final Map<Object, Look> LOOKS = Collections.synchronizedMap(new WeakHashMap<>());

    private static final long SWEEP_TICKS = 10L;
    private static final Map<UUID, Screen> SCREENS = new ConcurrentHashMap<>();
    private static long seq;
    private static volatile Plugin owner;
    private static BukkitTask sweep;

    private HudTop() {
    }

    /** Core's enable: quit cleanup and the sweep that catches bars switched (in)visible by their plugins. */
    public static void install(Plugin plugin) {
        owner = plugin;
        progressOnTop = plugin.getConfig().getBoolean("hud.progress-on-top", false);
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR)
            public void onQuit(PlayerQuitEvent event) {
                forget(event.getPlayer().getUniqueId());
                HudNotes.forget(event.getPlayer().getUniqueId());
            }
        }, plugin);
        if (sweep != null) {
            sweep.cancel();
        }
        sweep = Bukkit.getScheduler().runTaskTimer(plugin, HudTop::sweep, SWEEP_TICKS, SWEEP_TICKS);
    }

    public static void uninstall() {
        if (sweep != null) {
            sweep.cancel();
            sweep = null;
        }
        owner = null;
    }

    // ------------------------------------------------------------------ claims

    /** Claim the top for an Adventure bar. Idempotent; a new tier or weight re-sorts. */
    public static void show(Player player, BossBar bar, Tier tier) {
        claim(player, bar, tier, 0);
    }

    /** As {@link #show(Player, BossBar, Tier)}; a higher {@code weight} wins within the tier. */
    public static void show(Player player, BossBar bar, Tier tier, int weight) {
        claim(player, bar, tier, weight);
    }

    /** Claim the top for a Bukkit bar. Idempotent; a new tier or weight re-sorts. */
    public static void show(Player player, org.bukkit.boss.BossBar bar, Tier tier) {
        claim(player, bar, tier, 0);
    }

    public static void show(Player player, org.bukkit.boss.BossBar bar, Tier tier, int weight) {
        claim(player, bar, tier, weight);
    }

    /** Drop this player's claim on {@code bar} (no-op without one). */
    public static void hide(Player player, BossBar bar) {
        if (player != null) {
            release(player.getUniqueId(), bar);
        }
    }

    public static void hide(Player player, org.bukkit.boss.BossBar bar) {
        if (player != null) {
            release(player.getUniqueId(), bar);
        }
    }

    /** For a player who may be offline already. */
    public static void hide(UUID playerId, BossBar bar) {
        release(playerId, bar);
    }

    public static void hide(UUID playerId, org.bukkit.boss.BossBar bar) {
        release(playerId, bar);
    }

    /** Every claim on {@code bar}, for every player (the bar is done). */
    public static void hideAll(BossBar bar) {
        releaseEverywhere(bar);
    }

    public static void hideAll(org.bukkit.boss.BossBar bar) {
        releaseEverywhere(bar);
    }

    /** True while this player holds a claim on {@code bar} (on top or as a card). */
    public static boolean claimed(Player player, Object bar) {
        if (player == null || bar == null) {
            return false;
        }
        Screen screen = SCREENS.get(player.getUniqueId());
        return screen != null && screen.claims.containsKey(bar);
    }

    /** True while {@code bar} is the one on this player's top. */
    public static boolean onTop(Player player, Object bar) {
        if (player == null || bar == null) {
            return false;
        }
        Screen screen = SCREENS.get(player.getUniqueId());
        return screen != null && screen.top != null && screen.top.bar == bar;
    }

    /** True while this player has any bar on top (the slot is taken). */
    public static boolean busy(Player player) {
        Screen screen = player == null ? null : SCREENS.get(player.getUniqueId());
        return screen != null && screen.top != null;
    }

    // ------------------------------------------------------------------ the carrier

    /**
     * The HUD carrier for {@code player}: shown first, so it is the client's first bar. A top bar already up is
     * taken down and put back behind it.
     */
    public static void carrier(Player player, BossBar bar) {
        if (player == null || bar == null) {
            return;
        }
        if (!Bukkit.isPrimaryThread()) {
            later(() -> carrier(player, bar));
            return;
        }
        Screen screen = SCREENS.computeIfAbsent(player.getUniqueId(), id -> new Screen());
        if (screen.carrier == bar) {
            player.showBossBar(bar);
            return;
        }
        BossBar old = screen.carrier;
        screen.carrier = bar;
        if (old != null) {
            player.hideBossBar(old);
        }
        Claim top = screen.top;
        if (top != null) {
            withdraw(player, top);
        }
        player.showBossBar(bar);
        if (top != null) {
            present(player, top);
        }
        reconcile(player, screen);
    }

    /** The carrier is gone (classic HUD, plugin disable). */
    public static void carrierGone(Player player, BossBar bar) {
        if (player == null) {
            return;
        }
        Screen screen = SCREENS.get(player.getUniqueId());
        if (screen != null && (bar == null || screen.carrier == bar)) {
            screen.carrier = null;
            reconcile(player, screen);
        }
    }

    /**
     * For a bar that paints itself in its title on the clear bar (a boss plate, {@link BarChrome#plate}): its own
     * progress is 0 and its colour the carrier's. Should it ever wait as a card, the card shows this instead.
     */
    public static void look(Object bar, double progress, BossBar.Color color) {
        if (bar == null) {
            return;
        }
        if (color == null) {
            LOOKS.remove(bar);
            return;
        }
        float share = (float) Math.max(0.0, Math.min(1.0, Double.isNaN(progress) ? 0.0 : progress));
        Look old = LOOKS.get(bar);
        if (old == null || old.progress != share || old.color != color) {
            LOOKS.put(bar, new Look(share, color));
        }
    }

    // ------------------------------------------------------------------ cards

    /** The claims that are not on top, best first, as the HUD draws them under the compass. */
    public static List<Card> cards(Player player, int max) {
        Screen screen = player == null ? null : SCREENS.get(player.getUniqueId());
        if (screen == null || max <= 0 || screen.claims.isEmpty()) {
            return List.of();
        }
        List<Claim> rest = new ArrayList<>(screen.claims.size());
        for (Claim claim : screen.claims.values()) {
            if (claim != screen.top && !dormant(claim)) {
                rest.add(claim);
            }
        }
        rest.sort((a, b) -> better(a, b) ? -1 : better(b, a) ? 1 : 0);
        List<Card> out = new ArrayList<>(Math.min(max, rest.size()));
        for (Claim claim : rest) {
            Card card = card(claim);
            if (card != null) {
                out.add(card);
                if (out.size() >= max) {
                    break;
                }
            }
        }
        return out;
    }

    private static Card card(Claim claim) {
        Component raw;
        float progress;
        BossBar.Color color;
        if (claim.bar instanceof BossBar bar) {
            raw = bar.name();
            progress = bar.progress();
            color = bar.color();
        } else if (claim.bar instanceof org.bukkit.boss.BossBar bar) {
            raw = LegacyComponentSerializer.legacySection().deserialize(bar.getTitle() == null ? "" : bar.getTitle());
            progress = (float) bar.getProgress();
            color = color(bar.getColor());
        } else {
            return null;
        }
        Look look = LOOKS.get(claim.bar);
        if (look != null) {
            progress = look.progress();
            color = look.color();
        }
        Chrome chrome = new Chrome();
        Component text = chrome.strip(raw);
        return new Card(claim.tier, text, Math.max(0f, Math.min(1f, progress)), color, chrome.family, chrome.icon);
    }

    /** A bar title without its chrome run (frame, icon, shifts): the words only. */
    static Component clean(Component title) {
        return new Chrome().strip(title);
    }

    /** Takes the chrome run (frame, icon, shifts) out of a bar title and remembers what it showed. */
    private static final class Chrome {
        BarChrome.Family family;
        BarChrome.Icon icon;

        Component strip(Component component) {
            if (component == null) {
                return Component.empty();
            }
            Key font = component.font();
            if (font != null && !"minecraft".equals(font.namespace())) {
                return Component.empty();
            }
            Component out = component;
            if (component instanceof TextComponent text) {
                String content = text.content();
                StringBuilder kept = null;
                for (int i = 0; i < content.length(); i++) {
                    char c = content.charAt(i);
                    if (BarChrome.chromeGlyph(c)) {
                        if (kept == null) {
                            kept = new StringBuilder(content.length());
                            kept.append(content, 0, i);
                        }
                        if (BarChrome.plateGlyph(c)) {
                            // a boss plate has no family frame of its own: as a card it is a boss bar
                            if (family == null) {
                                family = BarChrome.Family.BOSS;
                            }
                            if (icon == null) {
                                icon = BarChrome.Icon.SKULL;
                            }
                        }
                        if (family == null) {
                            family = BarChrome.Family.byGlyph(c);
                        }
                        if (icon == null) {
                            icon = BarChrome.Icon.byGlyph(c);
                        }
                    } else if (kept != null) {
                        kept.append(c);
                    }
                }
                if (kept != null) {
                    out = text.content(kept.toString());
                }
            }
            if (component.children().isEmpty()) {
                return out;
            }
            List<Component> children = new ArrayList<>(component.children().size());
            for (Component child : component.children()) {
                children.add(strip(child));
            }
            return out.children(children);
        }
    }

    // ------------------------------------------------------------------ the arbiter

    private static void claim(Player player, Object bar, Tier tier, int weight) {
        if (player == null || bar == null || tier == null) {
            return;
        }
        if (!Bukkit.isPrimaryThread()) {
            later(() -> claim(player, bar, tier, weight));
            return;
        }
        if (!player.isOnline()) {
            return;
        }
        Screen screen = SCREENS.computeIfAbsent(player.getUniqueId(), id -> new Screen());
        Claim claim = screen.claims.get(bar);
        if (claim == null) {
            screen.claims.put(bar, new Claim(bar, tier, weight, ++seq));
        } else if (claim.tier == tier && claim.weight == weight) {
            if (screen.top == claim && !onScreen(player, claim)) {
                present(player, claim);
            }
            return;
        } else {
            claim.tier = tier;
            claim.weight = weight;
        }
        reconcile(player, screen);
        if (screen.top != screen.claims.get(bar)) {
            // a new or re-sorted card
            HudCanvas.repaint(player);
        }
    }

    private static void release(UUID playerId, Object bar) {
        if (playerId == null || bar == null) {
            return;
        }
        if (!Bukkit.isPrimaryThread()) {
            later(() -> release(playerId, bar));
            return;
        }
        Screen screen = SCREENS.get(playerId);
        if (screen == null) {
            return;
        }
        Claim claim = screen.claims.remove(bar);
        if (claim == null) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        boolean wasTop = screen.top == claim;
        if (wasTop) {
            screen.top = null;
            if (player != null) {
                withdraw(player, claim);
            }
        }
        if (player == null) {
            if (screen.claims.isEmpty() && screen.carrier == null) {
                SCREENS.remove(playerId, screen);
            }
            return;
        }
        reconcile(player, screen);
        if (!wasTop) {
            HudCanvas.repaint(player);
        }
    }

    private static void releaseEverywhere(Object bar) {
        if (bar == null) {
            return;
        }
        for (Map.Entry<UUID, Screen> entry : SCREENS.entrySet()) {
            if (entry.getValue().claims.containsKey(bar)) {
                release(entry.getKey(), bar);
            }
        }
    }

    /** Puts the best claim on top (and only that one). */
    private static void reconcile(Player player, Screen screen) {
        boolean cards = HudCanvas.draws(player);
        Claim best = null;
        for (Claim claim : screen.claims.values()) {
            if (dormant(claim) || (cards && (!claim.tier.top || claim.tier == Tier.PROGRESS && !progressOnTop))) {
                continue;
            }
            if (best == null || better(claim, best)) {
                best = claim;
            }
        }
        if (best == screen.top) {
            return;
        }
        Claim old = screen.top;
        screen.top = best;
        if (old != null && screen.claims.containsValue(old)) {
            withdraw(player, old);
        }
        if (best != null) {
            present(player, best);
        }
        HudCanvas.repaint(player);
    }

    private static boolean better(Claim a, Claim b) {
        if (a.tier.rank != b.tier.rank) {
            return a.tier.rank > b.tier.rank;
        }
        if (a.weight != b.weight) {
            return a.weight > b.weight;
        }
        return a.seq > b.seq;
    }

    /** A Bukkit bar its plugin switched invisible: it steps aside until it is visible again. */
    private static boolean dormant(Claim claim) {
        return claim.bar instanceof org.bukkit.boss.BossBar bar && !bar.isVisible();
    }

    private static void present(Player player, Claim claim) {
        if (claim.bar instanceof BossBar bar) {
            player.showBossBar(bar);
        } else if (claim.bar instanceof org.bukkit.boss.BossBar bar) {
            bar.addPlayer(player);
        }
    }

    private static void withdraw(Player player, Claim claim) {
        if (claim.bar instanceof BossBar bar) {
            player.hideBossBar(bar);
        } else if (claim.bar instanceof org.bukkit.boss.BossBar bar) {
            bar.removePlayer(player);
        }
    }

    /** Whether {@code claim}'s bar is on this player's screen right now. */
    private static boolean onScreen(Player player, Claim claim) {
        if (claim.bar instanceof org.bukkit.boss.BossBar bar) {
            return bar.getPlayers().contains(player);
        }
        if (claim.bar instanceof BossBar bar) {
            for (BossBar shown : player.activeBossBars()) {
                if (shown == bar) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Every few ticks: bars switched (in)visible, the HUD coming or going, bars someone hid by hand. */
    private static void sweep() {
        for (Map.Entry<UUID, Screen> entry : SCREENS.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Screen screen = entry.getValue();
            if (player == null || !player.isOnline()) {
                SCREENS.remove(entry.getKey(), screen);
                continue;
            }
            Claim top = screen.top;
            if (top != null && !dormant(top) && !onScreen(player, top)) {
                // Hidden by hand (an old code path): the owner wanted it gone.
                screen.claims.remove(top.bar);
                screen.top = null;
            }
            reconcile(player, screen);
        }
        HudFocus.sweep();
    }

    private static void forget(UUID playerId) {
        SCREENS.remove(playerId);
        HudFocus.forget(playerId);
    }

    static BossBar.Color color(BarColor color) {
        if (color == null) {
            return BossBar.Color.WHITE;
        }
        return switch (color) {
            case PINK -> BossBar.Color.PINK;
            case BLUE -> BossBar.Color.BLUE;
            case RED -> BossBar.Color.RED;
            case GREEN -> BossBar.Color.GREEN;
            case YELLOW -> BossBar.Color.YELLOW;
            case PURPLE -> BossBar.Color.PURPLE;
            case WHITE -> BossBar.Color.WHITE;
        };
    }

    private static void later(Runnable task) {
        Plugin plugin = owner;
        if (plugin != null && plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }
}
