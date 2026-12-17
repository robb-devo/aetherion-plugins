package de.aetherion.dungeons.run.feature;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.DeepAccess;
import de.aetherion.core.api.HudFocus;
import de.aetherion.core.api.PartyFrames;
import de.aetherion.core.exile.Say;
import de.aetherion.dungeons.bridge.PlayerStats;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.world.Props;
import de.aetherion.dungeons.run.pool.PropRow;

import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Death in a run: nothing is lost, the fallen waits as a shade by the mark where they fell. An ally who sneaks at
 * the mark raises them (a Sanctuary faster); a cleared room raises every shade at half health; when everyone is a
 * shade the run is lost.
 */
public final class Shades {

    private static final String FOCUS = "deep_raise";

    private static final class Fallen {
        Location mark;
        ItemDisplay prop;
        int fellAge;
        double raise;
    }

    private final Run run;
    private final Map<UUID, Fallen> fallen = new HashMap<>();

    public Shades(Run run) {
        this.run = run;
    }

    public boolean is(Player player) {
        return fallen.containsKey(player.getUniqueId());
    }

    public int count() {
        return fallen.size();
    }

    public void fall(Player player) {
        if (is(player)) {
            return;
        }
        Fallen shade = new Fallen();
        Location at = player.getLocation();
        if (at.getY() < run.built.floorY - 3 || !at.clone().subtract(0, 0.2, 0).getBlock().getType().isSolid()) {
            Location floor = at.clone();
            int lowest = run.built.floorY - 12;
            while (floor.getY() > lowest && !floor.clone().subtract(0, 1, 0).getBlock().getType().isSolid()) {
                floor.subtract(0, 1, 0);
            }
            at = floor.getY() > lowest ? floor : run.safeFloor(player);
        }
        shade.mark = at;
        shade.fellAge = run.age();
        float scale = (float) run.tune.d("shade.mark.scale");
        shade.prop = Props.spawn(at, Props.item(run.tune.i("shade.mark.cmd")), at.getYaw(), scale,
                (float) run.tune.d("shade.mark.lift") * scale, PropRow.DEFAULT_VIEW);
        fallen.put(player.getUniqueId(), shade);
        down(player, true);
        player.setHealth(Math.max(1.0, Math.min(player.getHealth(), 1.0)));
        player.setFireTicks(0);
        player.setFallDistance(0f);
        player.setInvisible(true);
        player.setInvulnerable(true);
        player.setCollidable(false);
        player.teleport(at);
        run.sounds.at(at, "player-fall");
    }

    /** The shade stands again at its mark with a share of its health. */
    public void rise(Player player) {
        Fallen shade = fallen.remove(player.getUniqueId());
        if (shade == null) {
            return;
        }
        restore(player, shade);
        if (player.isOnline() && player.getWorld() == run.built.world) {
            player.teleport(shade.mark);
            double max = PlayerStats.maxHealth(player);
            player.setHealth(Math.max(1.0, Math.min(max, max * run.tune.d("shade.rise-health"))));
            player.setNoDamageTicks(40);
            run.sounds.at(shade.mark, "shade-rise");
        }
    }

    public void riseAll() {
        for (UUID id : new ArrayList<>(fallen.keySet())) {
            Player player = run.plugin.getServer().getPlayer(id);
            if (player != null) {
                rise(player);
            } else {
                Fallen shade = fallen.remove(id);
                down(id, false);
                if (shade != null && shade.prop != null) {
                    shade.prop.remove();
                }
            }
        }
    }

    /** The player leaves the run: a shade is a player again. */
    public void release(Player player) {
        Fallen shade = fallen.remove(player.getUniqueId());
        if (shade != null) {
            restore(player, shade);
            player.setHealth(Math.max(1.0, PlayerStats.maxHealth(player) * run.tune.d("shade.rise-health")));
        }
    }

    private void restore(Player player, Fallen shade) {
        down(player, false);
        if (shade.prop != null) {
            shade.prop.remove();
        }
        player.setInvisible(false);
        player.setInvulnerable(false);
        player.setCollidable(true);
        HudFocus.clear(player, FOCUS);
    }

    /** The party frames of the mates show a shade as down (Core PartyFrames). */
    private static void down(Player player, boolean down) {
        down(player.getUniqueId(), down);
    }

    private static void down(UUID player, boolean down) {
        try {
            PartyFrames.down(player, down);
        } catch (LinkageError ignored) {
            // an older Core: the frames show the shade's health
        }
    }

    /** Every second tick. */
    public void tick() {
        if (fallen.isEmpty()) {
            return;
        }
        double reach = run.tune.d("shade.raise-reach");
        double tether = run.tune.d("shade.tether");
        boolean quiet = run.progress.active() < 0;
        int idle = run.tune.ticks("shade.idle-rise-seconds");
        DeepAccess deep = AetherServices.deep();
        for (Map.Entry<UUID, Fallen> entry : new ArrayList<>(fallen.entrySet())) {
            Player player = run.plugin.getServer().getPlayer(entry.getKey());
            Fallen shade = entry.getValue();
            if (player == null || player.getWorld() != run.built.world) {
                continue;
            }
            if (player.getLocation().distanceSquared(shade.mark) > tether * tether) {
                player.teleport(shade.mark);
            }
            if (quiet && run.age() - shade.fellAge >= idle) {
                rise(player);
                continue;
            }
            double gain = 0.0;
            Player raiser = null;
            for (Player ally : run.living()) {
                if (!ally.isSneaking() || ally.getLocation().distanceSquared(shade.mark) > reach * reach) {
                    continue;
                }
                boolean sanctuary = deep != null && "sanctuary".equals(deep.calling(ally));
                double seconds = run.tune.d(sanctuary ? "shade.sanctuary-seconds" : "shade.raise-seconds");
                double speed = 1.0 + run.shrine.effect(ally, "raise-speed");
                gain = Math.max(gain, 2.0 / Math.max(1.0, seconds * 20.0) * speed);
                raiser = ally;
            }
            shade.raise = gain > 0.0 ? shade.raise + gain : Math.max(0.0, shade.raise - 0.02);
            if (shade.raise >= 1.0) {
                rise(player);
                continue;
            }
            if (raiser != null) {
                HudFocus.show(raiser, HudFocus.Focus.bar(FOCUS, BarChrome.Icon.HOURGLASS,
                        Say.t(raiser, "Raising " + player.getName(), player.getName() + " aufrichten"), shade.raise,
                        HudFocus.Tint.GOOD));
                HudFocus.show(player, HudFocus.Focus.bar(FOCUS, BarChrome.Icon.HOURGLASS,
                        Say.t(player, "Being raised", "Wirst aufgerichtet"), shade.raise, HudFocus.Tint.GOOD));
            }
        }
    }
}
