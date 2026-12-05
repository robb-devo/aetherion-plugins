package de.aetherion.guilds.island;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudTop;
import de.aetherion.core.api.QuestBars;
import de.aetherion.guilds.logistics.LogisticsService;
import de.aetherion.guilds.model.Guild;
import de.aetherion.guilds.project.GuildProjectService;
import de.aetherion.guilds.structure.PlacedStructure;
import de.aetherion.guilds.structure.StructureService;
import de.aetherion.guilds.structure.StructureType;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The island's line while you're on one: quest and hint bars step aside (a Core {@link QuestBars#suppressAll} lease,
 * released the moment you leave). Core's {@link HudTop} places it: the tour step and the next goal (or a line
 * problem) take the top, the calm production line and a visit sit as a card under the compass:
 * <ul>
 *   <li>on your isle during Hollis' tour: the current step, progress = steps done;</li>
 *   <li>afterwards: tier, quarries, running belts, progress = how full your storage is;</li>
 *   <li>on a guild harbour: the running guild project, else the same production line;</li>
 *   <li>visiting: whose isle this is.</li>
 * </ul>
 * One update a second, only when the text changed. No sounds, no flashing.
 */
public final class IslandBar implements Listener {

    private static final String LEASE = "island";

    private final JavaPlugin plugin;
    private final HostService hosts;
    private final StructureService structures;
    private final LogisticsService logistics;
    private GuildProjectService projects;
    private IslandGuide guide;
    private FactoryGoals goals;
    private long ticks;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, String> shown = new HashMap<>();

    public IslandBar(JavaPlugin plugin, HostService hosts, StructureService structures, LogisticsService logistics) {
        this.plugin = plugin;
        this.hosts = hosts;
        this.structures = structures;
        this.logistics = logistics;
    }

    public void attach(GuildProjectService projects, IslandGuide guide) {
        this.projects = projects;
        this.guide = guide;
    }

    public void attachGoals(FactoryGoals goals) {
        this.goals = goals;
    }

    /**
     * What the player's own island wants next, for the Aether Journal: the tour step while it runs, else the next
     * factory goal (the same lines this bar shows). Null without an island or once the ladder is climbed.
     */
    public de.aetherion.core.api.IslandAccess.IslandGoal goal(Player player) {
        if (player == null) {
            return null;
        }
        UUID owner = player.getUniqueId();
        IslandHost host = IslandHost.personal(owner);
        if (!hosts.exists(host)) {
            return null;
        }
        String objective = guide == null ? null : guide.objective(owner, player);
        if (objective != null) {
            int total = guide.total();
            return new de.aetherion.core.api.IslandAccess.IslandGoal(objective, guide.name() + "'s island tour",
                    Math.min(total, guide.progress(owner)), total);
        }
        FactoryGoals.Goal next = goals == null ? null : goals.next(host);
        if (next == null) {
            return null;
        }
        String how = "first_chain".equals(next.id()) ? firstStep(host, next.how()) : goals.howNow(host, next);
        return new de.aetherion.core.api.IslandAccess.IslandGoal(next.title(), how, goals.doneCount(host),
                goals.total(host));
    }

    /** Takes this player's bar down at once (a film just opened). */
    public void hideNow(Player player) {
        if (player != null) {
            hide(player);
        }
    }

    private boolean statusBar() {
        return plugin.getConfig().getBoolean("island-bar.enabled", true);
    }

    /** Every second. */
    public void tick() {
        ticks++;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!hosts.isIslandWorld(player.getWorld())) {
                leave(player);
                continue;
            }
            QuestBars.suppressAll(player, LEASE);
            if (de.aetherion.core.api.HudStage.filmAge(player) >= 0) {
                hide(player); // no bar over a film (Robb 2026-12-05); it comes back the moment the shot is over
                continue;
            }
            if (!statusBar()) {
                hide(player);
                continue;
            }
            IslandHost host = hosts.at(player.getLocation());
            if (host == null || !hosts.exists(host)
                    || Math.abs(player.getLocation().getBlockX() - hosts.originX(host)) > 160) {
                hide(player);
                continue;
            }
            show(player, host);
            // same ladder on guild islands (beats once per island, coins to the guild bank)
            if (goals != null && ticks % 4L == 0L && hosts.isMember(player, host)
                    && (host.isGuild() || guide == null || !guide.firstAct(host.id()))) {
                goals.check(player, host, guide != null && guide.inFactoryTour(host));
            }
        }
    }

    private void show(Player player, IslandHost host) {
        String text;
        float progress;
        BossBar.Color color;
        BarChrome.Icon icon;
        // the tour and the next goal are progress (the top, if nothing louder is up); the calm production line and
        // a visit are status: a card under the compass
        HudTop.Tier tier = HudTop.Tier.STATUS;
        int weight = 0;
        boolean member = hosts.isMember(player, host);
        String objective = !host.isGuild() && member && guide != null ? guide.objective(host.id(), player) : null;
        String[] warn;
        if (objective != null) {
            int done = guide.progress(host.id());
            int total = guide.total();
            // "Tour › Talk to Corin (he has your next step) (4/12)" / "Tour › Set your quarry down … (3/12)"
            text = "§eTour §8› §f" + objective + " §8(" + Math.min(total, done + 1) + "/" + total + ")";
            progress = Math.max(0.05f, done / (float) total);
            color = BossBar.Color.YELLOW;
            icon = BarChrome.Icon.STAR;
            tier = HudTop.Tier.PROGRESS;
            weight = 12;
        } else if (!member) {
            text = "§7Visiting §f" + hosts.title(host) + " §8· §7Tier §f" + hosts.tier(host);
            progress = 1f;
            color = BossBar.Color.WHITE;
            icon = BarChrome.Icon.EYE;
        } else if ((warn = warningOrGoal(host)) != null) {
            text = warn[0];
            progress = Float.parseFloat(warn[1]);
            color = warn[2].equals("red") ? BossBar.Color.RED : BossBar.Color.WHITE;
            icon = warn[2].equals("red") ? BarChrome.Icon.WARN : BarChrome.Icon.ARROW;
            tier = HudTop.Tier.PROGRESS;
            weight = warn[2].equals("red") ? 13 : 12;
        } else {
            String project = host.isGuild() ? projectLine(host) : null;
            long used = 0L;
            long cap = 0L;
            int huts = 0;
            for (PlacedStructure structure : structures.of(host)) {
                if (structure.type().role() == StructureType.Role.SINK) {
                    used += PlacedStructure.total(structure.store());
                    cap += structure.capacity();
                    huts++;
                }
            }
            int running = 0;
            for (LogisticsService.Route route : logistics.routes(host)) {
                if (route.to() != null) {
                    running++;
                }
            }
            StringBuilder line = new StringBuilder("§f")
                    .append(hosts.title(host)).append(" §8· §7Tier §f").append(hosts.tier(host))
                    .append(" §8· §7Quarries §f").append(hosts.minions(host).size())
                    .append(" §8· §7Belts ").append(running > 0 ? "§a" + running + " running" : "§8none yet");
            if (project != null) {
                line.append(" §8· ").append(project);
            } else if (huts > 0) {
                line.append(" §8· §7Storage §f").append(cap <= 0 ? 0 : Math.min(100, used * 100 / cap)).append('%');
            }
            text = line.toString();
            progress = cap <= 0 ? 1f : Math.max(0f, Math.min(1f, (float) used / cap));
            color = project != null ? BossBar.Color.PURPLE : host.isGuild() ? BossBar.Color.YELLOW : BossBar.Color.GREEN;
            icon = host.isGuild() ? BarChrome.Icon.FLAG : BarChrome.Icon.HOUSE;
        }
        // Island frame: one leaf rail, octagon badge; the badge icon replaces the old leading symbol.
        text = BarChrome.legacy(BarChrome.Family.ISLAND, icon, text);
        BossBar bar = bars.get(player.getUniqueId());
        if (bar == null) {
            bar = BossBar.bossBar(legacy(text), progress, color, BossBar.Overlay.PROGRESS);
            bars.put(player.getUniqueId(), bar);
            shown.put(player.getUniqueId(), text);
            HudTop.show(player, bar, tier, weight);
            return;
        }
        HudTop.show(player, bar, tier, weight);
        if (!text.equals(shown.get(player.getUniqueId()))) {
            shown.put(player.getUniqueId(), text);
            bar.name(legacy(text));
        }
        if (Math.abs(bar.progress() - progress) > 0.005f) {
            bar.progress(progress);
        }
        if (bar.color() != color) {
            bar.color(color);
        }
    }

    /**
     * After the tour the bar points at what matters: a line problem ("Storage Hut: Full", warning badge), else the
     * next factory goal. Both present: they take turns every few seconds. Null when neither applies.
     */
    private String[] warningOrGoal(IslandHost host) {
        String problem = logistics.worstProblem(host);
        // a guild with a project running keeps the project line; goals then wait their turn
        FactoryGoals.Goal next = goals == null || (host.isGuild() && projectLine(host) != null) ? null : goals.next(host);
        boolean showProblem = problem != null && (next == null || (ticks / 5L) % 2L == 0L);
        if (showProblem) {
            return new String[]{"§f" + problem + (host.isGuild() ? " §8· §7see its floating tag"
                    : " §8· §7/island → Production"), "1", "red"};
        }
        if (next != null) {
            int done = goals.doneCount(host);
            int total = goals.total(host);
            // One sentence next step — title + how, same text Hollis / /island use.
            String how = "first_chain".equals(next.id()) ? firstStep(host, next.how()) : goals.howNow(host, next);
            String line = how == null || how.isBlank() ? next.title() : next.title() + " §8— §7" + how;
            if (line.length() > 96) {
                line = next.title(); // too long for the bar: the title alone, Hollis / /island carry the how
            }
            return new String[]{"§f" + line + " §8(" + (done + 1) + "/" + total + ")",
                    String.valueOf(Math.max(0.03f, done / (float) total)), "blue"};
        }
        return null;
    }

    /**
     * Before the first chain: the one thing missing. Pieces stand a few blocks apart and belts run between them
     * (Robb 2026-11-28: never "right next to"); guild islands start with the hut and a quarry near it.
     */
    private String firstStep(IslandHost host, String fallback) {
        if (!host.isGuild()) {
            if (hosts.minions(host).isEmpty()) {
                return "set your quarry down a few blocks from the hut, then belt its chute into the hut";
            }
            if (structures.count(host, StructureType.MILL) == 0) {
                return "Build Tool → Mill, a few blocks off the belt";
            }
            if (structures.count(host, StructureType.STORAGE_HUT) == 0) {
                return "Build Tool → Storage Hut, with room around it (free)";
            }
            return fallback;
        }
        if (structures.count(host, StructureType.STORAGE_HUT) == 0) {
            return "Build Tool → Storage Hut (free)";
        }
        if (hosts.minions(host).isEmpty()) {
            return "set a quarry down a few blocks from the hut";
        }
        return fallback + " (first belt free)";
    }

    private String projectLine(IslandHost host) {
        Guild guild = hosts.guild(host);
        GuildProjectService.Active active = projects == null || guild == null ? null : projects.active(guild);
        if (active == null || active.nextStage() == null) {
            return null;
        }
        return "§d" + active.type().display() + " §7stage §f" + (active.stage() + 1) + "§7/§f"
                + active.type().stages().size();
    }

    private static Component legacy(String text) {
        return LegacyComponentSerializer.legacySection().deserialize(text);
    }

    private void hide(Player player) {
        BossBar bar = bars.remove(player.getUniqueId());
        shown.remove(player.getUniqueId());
        if (bar != null) {
            HudTop.hide(player, bar);
        }
    }

    private void leave(Player player) {
        hide(player);
        if (QuestBars.hintsHidden(player.getUniqueId())) {
            QuestBars.release(player, LEASE);
        }
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (!hosts.isIslandWorld(player.getWorld())) {
            leave(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        hide(player);
        QuestBars.release(player.getUniqueId(), LEASE);
    }

    public void shutdown() {
        for (Map.Entry<UUID, BossBar> entry : bars.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                HudTop.hide(player, entry.getValue());
            }
        }
        bars.clear();
        shown.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            QuestBars.release(player, LEASE);
        }
    }
}
