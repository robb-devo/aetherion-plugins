package de.aetherion.dungeons.hub;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BarSync;
import de.aetherion.core.api.HudTop;
import de.aetherion.core.api.QuestBars;
import de.aetherion.dungeons.run.Run;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The run a member took on, at the top of the screen while its door stands open for them (Robb 2026-12-19: "ich nehm
 * dungeon run 1 an. mir werden pfeile zum tor 1 angezeigt, aber nichts oben in der quest [...] das man dann dort
 * oben als aktuellste sache, seinen dungeon sehen sollte [...] nich als quest [...] wenn man [...] dann dungeon hub
 * verlässt, dann is der run gelöscht"). One card in the run's own look: the floor, the way to its door with an arrow
 * and the metres, and the door's time draining. The tracked quest steps aside meanwhile (one thing up there). It goes
 * when the member walks through (the run's own card takes over), leaves the Undercroft, or the door falls shut.
 */
final class DoorCard {

    /** The quest bar's lease while a door stands open for someone. */
    static final String LEASE = "deep-door";

    private final Map<UUID, BossBar> bars = new HashMap<>();

    /** Puts up or updates the card; {@code left} is the share of the door's time still to go (0..1). */
    void show(Player player, String text, double left) {
        BossBar bar = bars.get(player.getUniqueId());
        if (bar == null) {
            bar = Bukkit.createBossBar("", BarColor.PURPLE, BarStyle.SOLID);
            bars.put(player.getUniqueId(), bar);
            QuestBars.suppress(player, LEASE);
            HudTop.show(player, bar, HudTop.Tier.PROGRESS, 20);
            BarSync.visible(bar, true);
        }
        BarSync.title(bar, BarChrome.legacy(BarChrome.Family.DUNGEON, BarChrome.Icon.GATE_OPEN, text));
        BarSync.progress(bar, Math.max(0.0, Math.min(1.0, left)));
    }

    void hide(UUID playerId) {
        BossBar bar = bars.remove(playerId);
        QuestBars.release(playerId, LEASE);
        if (bar == null) {
            return;
        }
        HudTop.hide(playerId, bar);
        HudTop.hideAll(bar);
        bar.removeAll();
        bar.setVisible(false);
    }

    void clear() {
        for (UUID id : new java.util.ArrayList<>(bars.keySet())) {
            hide(id);
        }
    }

    /** " · ↗ 12m" from the player to {@code to}, or nothing when they stand at it. */
    static String way(Player player, Location to) {
        if (to == null || to.getWorld() != player.getWorld()) {
            return "";
        }
        Location from = player.getLocation();
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double far = Math.sqrt(dx * dx + dz * dz);
        if (far < 2.0) {
            return "";
        }
        return " §8· §e" + Run.arrow(from.getYaw(), dx, dz) + " §7" + Math.round(far) + "m";
    }
}
