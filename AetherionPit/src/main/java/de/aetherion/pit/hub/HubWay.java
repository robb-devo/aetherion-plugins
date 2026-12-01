package de.aetherion.pit.hub;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.GroundArrows;
import de.aetherion.core.api.HudTop;
import de.aetherion.pit.AetherionPit;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The way to the moon gate for somebody new (2026-12-01, Robb: "so that you are really well guided"). The network's
 * own way-finding, the same as on Morningbell: painted arrows on the ground a few steps ahead of the player, along
 * the plaza, up the steps through the great arch and over the shrine bridge (Core {@link GroundArrows}, only this
 * player sees them), and the bar at the top with what to do, an arrow and the metres (Core {@link HudTop} with the
 * quest frame of {@link BarChrome}). The wisp of light that ran ahead before is gone: one way of leading people on
 * the whole network.
 *
 * <p>The arrows stop {@link #ARROWS_END} blocks before the gate (it fills the view by then) and wait while the
 * player is more than {@link #ASTRAY} blocks off the way (no arrows where nobody walks; the bar still points). The
 * bar steps aside in the gate itself and goes when the player leaves the hub. The way is the config's
 * {@code guide-path} ({@code [[x, y, z], ...]} from the spawn to the gate; only x and z count, the arrows lie on
 * the ground), with the middle of the moon gate added at its end when the path stops short of it.
 */
public final class HubWay implements Listener {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    private static final double ARROWS_END = 6.0;
    private static final double ASTRAY = 24.0;
    /** blocks from the gate's middle (flat) inside which the bar steps aside: the player is walking into it */
    private static final double AT_GATE = 3.0;
    /** the bar's arrow points at the way this far ahead, so it leads round the bends and not over the edge */
    private static final double AIM_AHEAD = 9.0;

    private final AetherionPit plugin;
    private final List<double[]> route = new ArrayList<>();
    private final double[] cumulative;
    private final Map<UUID, Lead> leads = new HashMap<>();
    private World world;
    private double gateX;
    private double gateZ;
    private BukkitTask task;
    private int clock;

    private static final class Lead {
        BossBar bar;
        String title = "";
        float fill = -1f;
        int pulse;
        double start = -1;
        boolean shown;
    }

    public HubWay(AetherionPit plugin) {
        this.plugin = plugin;
        HubPortals.Gate gate = plugin.portals() == null ? null : plugin.portals().gate("aetherion");
        if (gate != null) {
            world = gate.world();
            Location c = gate.center();
            gateX = c.getX();
            gateZ = c.getZ();
            for (Object o : plugin.getConfig().getList("guide-path", List.of())) {
                if (o instanceof List<?> p && p.size() >= 3 && p.get(0) instanceof Number x && p.get(2) instanceof Number z) {
                    route.add(new double[]{x.doubleValue(), z.doubleValue()});
                }
            }
            if (!route.isEmpty()) {
                double[] last = route.get(route.size() - 1);
                if (Math.hypot(last[0] - gateX, last[1] - gateZ) > 1.5) {
                    route.add(new double[]{gateX, gateZ});
                }
            }
        }
        cumulative = new double[route.size()];
        for (int i = 1; i < route.size(); i++) {
            cumulative[i] = cumulative[i - 1] + Math.hypot(route.get(i)[0] - route.get(i - 1)[0],
                    route.get(i)[1] - route.get(i - 1)[1]);
        }
        if (route.size() >= 2) {
            Bukkit.getPluginManager().registerEvents(this, plugin);
            plugin.getLogger().info(String.format(java.util.Locale.ROOT,
                    "Way to the moon gate: %d points, %.0f blocks; newcomers get the arrows and the bar.",
                    route.size(), cumulative[route.size() - 1]));
        } else {
            plugin.getLogger().info("Way to the moon gate: no moon gate or no guide-path, newcomers get no arrows.");
        }
    }

    /** Leads {@code player} to the moon gate (a newcomer's welcome). Again for somebody already led: no change. */
    public void lead(Player player) {
        if (player == null || route.size() < 2 || world == null || player.getWorld() != world) {
            return;
        }
        leads.computeIfAbsent(player.getUniqueId(), id -> new Lead());
        if (task == null) {
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 5L);
        }
    }

    public void stop(Player player) {
        Lead lead = player == null ? null : leads.remove(player.getUniqueId());
        if (lead != null) {
            hide(player, lead);
        }
    }

    public void stopAll() {
        for (Map.Entry<UUID, Lead> e : leads.entrySet()) {
            Lead lead = e.getValue();
            if (lead.bar != null) {
                HudTop.hideAll(lead.bar);
            }
            Player player = Bukkit.getPlayer(e.getKey());
            if (player != null) {
                GroundArrows.clear(player);
            }
        }
        leads.clear();
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stop(event.getPlayer());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        stop(event.getPlayer());
    }

    private void tick() {
        clock++;
        Iterator<Map.Entry<UUID, Lead>> it = leads.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Lead> e = it.next();
            Player player = Bukkit.getPlayer(e.getKey());
            Lead lead = e.getValue();
            if (player == null || !player.isOnline() || player.getWorld() != world) {
                if (player != null) {
                    hide(player, lead);
                } else if (lead.bar != null) {
                    HudTop.hide(e.getKey(), lead.bar);
                }
                it.remove();
                continue;
            }
            step(player, lead);
        }
        if (leads.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    private void step(Player player, Lead lead) {
        Location at = player.getLocation();
        double toGate = Math.hypot(at.getX() - gateX, at.getZ() - gateZ);
        if (toGate < AT_GATE) {
            // walking into the gate: its own light and title take over (if Lullvane does not answer, the push back
            // out brings bar and arrows back)
            hide(player, lead);
            return;
        }
        // where on the way the player is: the nearest point of the way (of two about as near, the one further on)
        double best = Double.MAX_VALUE;
        double along = 0;
        double nearX = route.get(0)[0];
        double nearZ = route.get(0)[1];
        for (int i = 0; i < route.size() - 1; i++) {
            double[] a = route.get(i);
            double[] b = route.get(i + 1);
            double dx = b[0] - a[0];
            double dz = b[1] - a[1];
            double len2 = dx * dx + dz * dz;
            double u = len2 < 1.0e-9 ? 0 : Math.max(0, Math.min(1, ((at.getX() - a[0]) * dx + (at.getZ() - a[1]) * dz) / len2));
            double px = a[0] + dx * u;
            double pz = a[1] + dz * u;
            double d = Math.hypot(px - at.getX(), pz - at.getZ());
            double s = cumulative[i] + u * Math.sqrt(len2);
            if (d < best - 0.5 || (d <= best + 0.5 && s > along)) {
                best = Math.min(best, d);
                along = s;
                nearX = px;
                nearZ = pz;
            }
        }
        double length = cumulative[route.size() - 1];
        // the arrows on the ground, every other step (the pulse rolls on as on Morningbell)
        if (clock % 2 == 0) {
            if (toGate < ARROWS_END || best > ASTRAY) {
                GroundArrows.clear(player);
            } else {
                GroundArrows.lead(plugin, player, "hub:moongate", route, along, lead.pulse++);
            }
        }
        // the bar: what to do, where to look (back to the way when far off it), how far
        boolean de = HubHolograms.german(player);
        Location aim = best > ASTRAY
                ? new Location(world, nearX, at.getY(), nearZ)
                : point(Math.min(length, along + AIM_AHEAD), at.getY());
        if (Math.hypot(aim.getX() - at.getX(), aim.getZ() - at.getZ()) < 2.0) {
            aim = new Location(world, gateX, at.getY(), gateZ);
        }
        int metres = (int) Math.round(toGate);
        String text = "§eLullvane §8· §f" + (de ? "Geh durch das Mondtor" : "Walk into the moon gate")
                + " §8· §e" + arrow(at, aim) + " §7" + metres + "m";
        if (lead.start < 0) {
            lead.start = Math.max(10.0, toGate);
        }
        float fill = (float) Math.max(0.05, Math.min(1.0, 1.0 - toGate / lead.start));
        fill = Math.round(fill * 50f) / 50f;
        if (lead.bar == null) {
            lead.title = text;
            lead.fill = fill;
            lead.bar = BossBar.bossBar(LEGACY.deserialize(BarChrome.legacy(BarChrome.Family.QUEST, BarChrome.Icon.GATE, text)),
                    fill, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
        } else {
            if (!text.equals(lead.title)) {
                lead.title = text;
                lead.bar.name(LEGACY.deserialize(BarChrome.legacy(BarChrome.Family.QUEST, BarChrome.Icon.GATE, text)));
            }
            if (fill != lead.fill) {
                lead.fill = fill;
                lead.bar.progress(fill);
            }
        }
        if (!lead.shown) {
            // the island's way owns the top like a lesson on Morningbell; the Sky Path's timer goes before it
            HudTop.show(player, lead.bar, HudTop.Tier.PROGRESS, 20);
            lead.shown = true;
        }
    }

    private void hide(Player player, Lead lead) {
        GroundArrows.clear(player);
        if (lead.bar != null && lead.shown) {
            HudTop.hide(player, lead.bar);
        }
        lead.shown = false;
    }

    /** The point of the way {@code dist} blocks from its start, at height {@code y}. */
    private Location point(double dist, double y) {
        for (int i = 0; i < route.size() - 1; i++) {
            if (dist <= cumulative[i + 1] || i == route.size() - 2) {
                double span = cumulative[i + 1] - cumulative[i];
                double f = span < 1.0e-6 ? 0 : Math.max(0, Math.min(1, (dist - cumulative[i]) / span));
                double[] a = route.get(i);
                double[] b = route.get(i + 1);
                return new Location(world, a[0] + (b[0] - a[0]) * f, y, a[1] + (b[1] - a[1]) * f);
            }
        }
        double[] last = route.get(route.size() - 1);
        return new Location(world, last[0], y, last[1]);
    }

    /** One of eight arrows: where {@code target} lies seen from where the player looks (as on Morningbell). */
    private static String arrow(Location from, Location target) {
        double dx = target.getX() - from.getX();
        double dz = target.getZ() - from.getZ();
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double delta = ((targetYaw - from.getYaw()) % 360.0 + 540.0) % 360.0 - 180.0;
        int index = (int) Math.round(delta / 45.0);
        return ARROWS[((index % 8) + 8) % 8];
    }
}
