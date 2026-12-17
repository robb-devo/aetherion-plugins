package de.aetherion.dungeons.run.hud;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BarSync;
import de.aetherion.core.api.HudTop;
import de.aetherion.dungeons.run.Run;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A run on the HUD: the Goal bar (the one thing to do now) and the three Side cards under it (the party, the
 * clock against par, the run map). Everything is claimed through Core's HudTop; nothing is a vanilla boss bar look.
 */
public final class RunHud {

    private static final class Bars {
        final BossBar goal = Bukkit.createBossBar("", BarColor.PURPLE, BarStyle.SOLID);
        final BossBar party = Bukkit.createBossBar("", BarColor.WHITE, BarStyle.SOLID);
        final BossBar clock = Bukkit.createBossBar("", BarColor.YELLOW, BarStyle.SOLID);
        final BossBar map = Bukkit.createBossBar("", BarColor.WHITE, BarStyle.SOLID);
        boolean shown;

        BossBar[] all() {
            return new BossBar[] {goal, party, clock, map};
        }
    }

    private final Map<UUID, Bars> bars = new HashMap<>();

    /** Every half second. */
    public void update(Run run) {
        for (Player player : run.members()) {
            Bars mine = bars.computeIfAbsent(player.getUniqueId(), id -> new Bars());
            if (!mine.shown) {
                mine.shown = true;
                HudTop.show(player, mine.goal, HudTop.Tier.PROGRESS, 15);
                HudTop.show(player, mine.party, HudTop.Tier.STATUS, 3);
                HudTop.show(player, mine.clock, HudTop.Tier.STATUS, 2);
                HudTop.show(player, mine.map, HudTop.Tier.STATUS, 1);
                for (BossBar bar : mine.all()) {
                    BarSync.visible(bar, true);
                }
            }
            Run.Goal goal = run.goal(player);
            BarSync.title(mine.goal, BarChrome.legacy(BarChrome.Family.DUNGEON, goal.icon(), goal.text()));
            BarSync.progress(mine.goal, Math.max(0.0, Math.min(1.0, goal.progress())));
            BarSync.title(mine.party, BarChrome.legacy(BarChrome.Family.DUNGEON, BarChrome.Icon.FLAG,
                    run.partyLine(player)));
            BarSync.progress(mine.party, run.livingShare());
            BarSync.title(mine.clock, BarChrome.legacy(BarChrome.Family.DUNGEON, BarChrome.Icon.HOURGLASS,
                    run.clockLine(player)));
            BarSync.progress(mine.clock, run.parShare());
            BarSync.title(mine.map, BarChrome.legacy(BarChrome.Family.DUNGEON, BarChrome.Icon.COMPASS,
                    run.mapLine(player)));
            BarSync.progress(mine.map, run.fightShare());
        }
    }

    public void remove(Player player) {
        Bars mine = bars.remove(player.getUniqueId());
        if (mine == null) {
            return;
        }
        for (BossBar bar : mine.all()) {
            HudTop.hide(player, bar);
            HudTop.hideAll(bar);
            bar.removeAll();
            bar.setVisible(false);
        }
    }

    public void clear() {
        for (Bars mine : bars.values()) {
            for (BossBar bar : mine.all()) {
                HudTop.hideAll(bar);
                bar.removeAll();
                bar.setVisible(false);
            }
        }
        bars.clear();
    }
}
