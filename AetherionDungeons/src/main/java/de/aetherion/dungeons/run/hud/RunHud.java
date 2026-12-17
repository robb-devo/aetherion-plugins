package de.aetherion.dungeons.run.hud;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BarSync;
import de.aetherion.core.api.CompassGoal;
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
 * A run on the HUD: ONE card, top right (2026-12-17, Robb's first run: the goal, the party, the clock and the map were
 * four cards and "wirkt etwas wirr"). The card says the one thing to do now, with an arrow and the metres to where it
 * is, and the clock against par on its second row. The party went to the left under the status tile (Items
 * PartyPlate), the run's rooms into the compass (Core HudMap, {@link Run#mapPlan}); the compass's mark points where
 * the arrow does ({@link CompassGoal}).
 */
public final class RunHud {

    private static final class Bars {
        final BossBar goal = Bukkit.createBossBar("", BarColor.PURPLE, BarStyle.SOLID);
        boolean shown;
    }

    private final Map<UUID, Bars> bars = new HashMap<>();

    /** Every half second. */
    public void update(Run run) {
        for (Player player : run.members()) {
            Bars mine = bars.computeIfAbsent(player.getUniqueId(), id -> new Bars());
            if (!mine.shown) {
                mine.shown = true;
                HudTop.show(player, mine.goal, HudTop.Tier.PROGRESS, 15);
                BarSync.visible(mine.goal, true);
            }
            Run.Goal goal = run.goal(player);
            String text = goal.text() + run.way(player) + " §8¦ " + run.clockLine(player);
            BarSync.title(mine.goal, BarChrome.legacy(BarChrome.Family.DUNGEON, goal.icon(), text));
            BarSync.progress(mine.goal, Math.max(0.0, Math.min(1.0, goal.progress())));
            try {
                CompassGoal.set(player, run.next(player));
            } catch (LinkageError ignored) {
                // an older Core: the card's arrow alone
            }
        }
    }

    public void remove(Player player) {
        Bars mine = bars.remove(player.getUniqueId());
        try {
            CompassGoal.clear(player);
        } catch (LinkageError ignored) {
            // an older Core
        }
        if (mine == null) {
            return;
        }
        HudTop.hide(player, mine.goal);
        HudTop.hideAll(mine.goal);
        mine.goal.removeAll();
        mine.goal.setVisible(false);
    }

    public void clear() {
        for (Map.Entry<UUID, Bars> entry : bars.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                try {
                    CompassGoal.clear(player);
                } catch (LinkageError ignored) {
                    // an older Core
                }
            }
            BossBar bar = entry.getValue().goal;
            HudTop.hideAll(bar);
            bar.removeAll();
            bar.setVisible(false);
        }
        bars.clear();
    }
}
