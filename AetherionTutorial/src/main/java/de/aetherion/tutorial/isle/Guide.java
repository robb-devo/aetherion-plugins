package de.aetherion.tutorial.isle;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.GroundArrows;
import de.aetherion.core.api.HudTop;
import de.aetherion.core.api.Vfx;
import de.aetherion.tutorial.Txt;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * What leads a player without a word being read: the bar at the top (what to do now, an arrow, the metres), the
 * way-finder's arrows on the ground along the lesson way, a ring of light at the spot or person the step is about,
 * and a pillar of light when that is far away. Cards mark the moments something was learnt.
 *
 * <p>Everything drawn here is the network's own look (Core {@link Vfx} shapes and {@link GroundArrows}), shown to
 * the one player it is for. Vanilla particles are only the fallback of a server without the effect renderer.
 */
final class Guide {

    static final Color GOLD = Color.fromRGB(255, 205, 96);
    static final Color GOLD_SOFT = Color.fromRGB(255, 232, 170);
    /** What marks the step's goal: the network's marker colour (Core GroundArrows), not gold any more. */
    static final Color MARK = GroundArrows.MARK_COLOR;

    private Guide() {
    }

    // ------------------------------------------------------------------ the bar

    /**
     * @param objective what to do now, eight words at most (legacy colours allowed)
     * @param progress  0..1: how far the step is, or negative to show the way instead (closer = fuller)
     */
    static void bar(Player player, Session session, BarChrome.Icon icon, String objective, float progress,
                    Location target, Location aim) {
        String text = "§e" + Txt.t(player, "Morningbell", "Morningbell") + " §8· §f" + objective;
        float fill = progress;
        BossBar.Color color = BossBar.Color.YELLOW;
        if (target != null && target.getWorld() == player.getWorld()) {
            double d = player.getLocation().distance(target);
            if (d > 5.0) {
                // the arrow follows the way (the next bend of the trail), the metres count to the goal itself
                Location towards = aim != null && aim.getWorld() == player.getWorld() ? aim : target;
                text += " §8· §e" + Txt.arrow(player, towards) + " §7" + (int) d + "m";
            }
            if (progress < 0f) {
                fill = (float) Math.max(0.05d, Math.min(1.0d, 1.0d - d / 110.0d));
            }
        } else if (progress < 0f) {
            fill = 0.1f;
        }
        if (progress >= 0f) {
            color = BossBar.Color.GREEN;
            fill = Math.max(0.02f, Math.min(1.0f, progress));
        }
        // key tokens become the action in words with its default key (the HUD draws this text itself)
        Component title = Txt.keys(player, Txt.legacy(BarChrome.legacy(BarChrome.Family.QUEST, icon == null ? BarChrome.Icon.QUEST : icon, text)));
        BossBar bar = session.bar;
        if (bar == null) {
            bar = BossBar.bossBar(title, fill, color, BossBar.Overlay.PROGRESS);
            session.bar = bar;
            // the island's progress owns the top until the boss fight (its HP takes over, this waits as a card)
            HudTop.show(player, bar, HudTop.Tier.PROGRESS, 20);
            return;
        }
        bar.name(title);
        bar.progress(fill);
        bar.color(color);
    }

    /** Takes the bar and the arrows away (a scene starts, the player leaves). */
    static void hide(Player player, Session session) {
        if (session.bar != null) {
            HudTop.hideAll(session.bar);
            session.bar = null;
        }
        GroundArrows.clear(player);
        SkyArrow.clear(player);
        Outline.clear(player);
    }

    // ------------------------------------------------------------------ light on the goal

    /**
     * Marks the spot the step is about, for this player only: a ring of light that runs out over the ground once a
     * second, and an arrow in the air above it that points down at it ({@link SkyArrow}; 2026-11-30 it replaced the
     * glint and the flashing pillar of light, Robb: "in eine art pfeil verwandeln").
     *
     * @param lift how far above the feet the arrow's tip hangs (over a person's head, or just over a block)
     */
    static void glow(Plugin plugin, Player player, Location at, double lift, long tick) {
        if (at == null || at.getWorld() != player.getWorld()) {
            SkyArrow.clear(player);
            return;
        }
        double d2 = at.distanceSquared(player.getLocation());
        boolean beat = tick % 20L < 10L;
        // close to a person the talk bubble needs the room; close to a spot the ring says enough
        SkyArrow.show(plugin, player, at, lift, lift > 2.0 ? 4.5 : 3.0);
        if (Vfx.active() && d2 < 44.0 * 44.0 && beat) {
            Vfx.only(player, () -> Vfx.ring(at.clone().add(0.0, 0.06, 0.0), MARK, lift > 2.0 ? 1.15 : 0.85, 18));
        }
    }

    // ------------------------------------------------------------------ the way

    /**
     * The way-finder's arrows on the ground, from where the player stands along the island's ways towards
     * {@code target} (only this player sees them): the same painted chevrons that lead along the mainland's
     * harbour. Nobody has to read anything to find the next teacher.
     *
     * <p>The way is the shortest one over the trail and its links ({@link Way}). It is worked out once and kept while
     * the player walks it, so the arrows keep their places; it is worked out anew for a new goal, or when the player
     * has left it.
     *
     * @return where the bar's arrow should point: the next bend of the way, or the target itself when it is close
     *         or the player has left the way
     */
    static Location lead(Plugin plugin, Player player, Session session, de.aetherion.tutorial.Marks marks, Location target,
                         long tick) {
        if (target == null || target.getWorld() != player.getWorld() || marks.trail().size() < 2) {
            dropRoute(player, session);
            return target;
        }
        Location at = player.getLocation();
        double toTarget = Math.hypot(at.getX() - target.getX(), at.getZ() - target.getZ());
        if (toTarget < 7.0) {
            dropRoute(player, session);
            return target;
        }
        Way way = Way.of(marks);
        int goal = way.nearest(target.getX(), target.getZ());
        int here = way.nearest(at.getX(), at.getZ());
        double[] near = way.point(here);
        if (Math.hypot(near[0] - at.getX(), near[1] - at.getZ()) > 24.0) {
            // far off the way: no arrows where nobody walks; the bar's arrow and the pillar bring them back
            dropRoute(player, session);
            return new Location(player.getWorld(), near[0], at.getY(), near[1]);
        }
        boolean keep = session.route != null && session.routeGoal == goal && onRoute(session.routeNodes, here);
        if (!keep) {
            int[] nodes = here == goal ? null : way.path(here, goal);
            if (nodes == null || nodes.length < 2) {
                dropRoute(player, session);
                return target;
            }
            List<double[]> route = new ArrayList<>(nodes.length);
            for (int node : nodes) {
                route.add(way.point(node));
            }
            session.route = route;
            session.routeNodes = nodes;
            session.routeGoal = goal;
            session.routeKey = "mb:" + goal + ":" + here;
            session.routeAlong = 0.0;
        }
        List<double[]> route = session.route;
        double[] cumulative = new double[route.size()];
        for (int i = 1; i < route.size(); i++) {
            cumulative[i] = cumulative[i - 1] + Math.hypot(route.get(i)[0] - route.get(i - 1)[0], route.get(i)[1] - route.get(i - 1)[1]);
        }
        // 2026-12-03 (Robb: the arrows went about three blocks before he reached them): the player's own spot is read
        // off the segments of the way, so an arrow goes only once the player stands on it. Where the way passes a
        // place twice, the pass nearest to where the player was a beat ago wins.
        double along = session.routeAlong;
        double bestD = Double.MAX_VALUE;
        double bestAlong = along;
        for (int i = 0; i < route.size() - 1; i++) {
            double[] a = route.get(i);
            double[] b = route.get(i + 1);
            double dx = b[0] - a[0];
            double dz = b[1] - a[1];
            double len2 = dx * dx + dz * dz;
            double u = len2 < 1.0e-9 ? 0.0
                    : Math.max(0.0, Math.min(1.0, ((at.getX() - a[0]) * dx + (at.getZ() - a[1]) * dz) / len2));
            double d = Math.hypot(a[0] + dx * u - at.getX(), a[1] + dz * u - at.getZ());
            double s = cumulative[i] + u * Math.sqrt(len2);
            if (d < bestD - 1.0 || (d < bestD + 1.0 && Math.abs(s - along) < Math.abs(bestAlong - along))) {
                bestD = Math.min(bestD, d);
                bestAlong = s;
            }
        }
        along = bestAlong;
        session.routeAlong = along;
        double length = cumulative[route.size() - 1];
        if (length - along < 2.0) {
            // at the end of the way: the target's own mark takes over
            dropRoute(player, session);
            return target;
        }
        GroundArrows.lead(plugin, player, session.routeKey, route, along, session.arrowPulse++);
        // the bar's arrow: a point about nine blocks further along the way
        for (int i = 1; i < route.size(); i++) {
            if (cumulative[i] >= along + 9.0) {
                return new Location(player.getWorld(), route.get(i)[0], at.getY(), route.get(i)[1]);
            }
        }
        return target;
    }

    /** True when {@code node} is one of the way's own points (the player is still on the way that is shown). */
    private static boolean onRoute(int[] nodes, int node) {
        if (nodes == null) {
            return false;
        }
        for (int n : nodes) {
            if (n == node) {
                return true;
            }
        }
        return false;
    }

    private static void dropRoute(Player player, Session session) {
        GroundArrows.clear(player);
        session.route = null;
        session.routeNodes = null;
        session.routeGoal = -1;
    }

    // ------------------------------------------------------------------ cards

    /** A big card in the middle of the screen; a title where cards are off. */
    static void card(Player player, String header, String title, List<String> lines, List<ItemStack> icons,
                     String next, String accent) {
        try {
            if (de.aetherion.quests.api.Cards.big(player, header, title, lines, icons, next, accent, null)) {
                return;
            }
        } catch (LinkageError | RuntimeException ignored) {
            // Quests is not here: say it the old way
        }
        String sub = lines == null || lines.isEmpty() ? "" : lines.get(0);
        HudStage.title(player, Title.title(
                Component.text(strip(title), NamedTextColor.GOLD, TextDecoration.BOLD),
                Txt.legacy(sub),
                Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(4), Duration.ofMillis(700))));
    }

    /** A small card at the top; an action-bar line where cards are off. */
    static void toast(Player player, String title, String detail, String next) {
        try {
            if (de.aetherion.quests.api.Cards.toast(player, title, detail, next)) {
                return;
            }
        } catch (LinkageError | RuntimeException ignored) {
            // Quests is not here
        }
        Txt.actionBar(player, "§a✔ §f" + title + (detail == null || detail.isBlank() ? "" : " §8· §7" + detail));
    }

    /** A small card at the top with a star instead of the tick: something seen, not something done. */
    static void note(Player player, String title, List<String> lines, String next) {
        try {
            if (de.aetherion.quests.api.Cards.note(player, "✦", title, lines, next)) {
                return;
            }
        } catch (LinkageError | RuntimeException ignored) {
            // Quests is not here
        }
        Txt.actionBar(player, "§e✦ §f" + title);
    }

    /** The place card: the island's name, once, as the place banner (the old big title without the pack's HUD). */
    static void place(Player player, String title, String subtitle) {
        de.aetherion.core.api.HudStage.place(player, title, subtitle);
    }

    private static String strip(String legacy) {
        return legacy == null ? "" : legacy.replaceAll("§.", "");
    }

    /** The yaw somebody standing at {@code from} has when they look at {@code to}. */
    static float yaw(Location from, Location to) {
        return (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
    }
}
