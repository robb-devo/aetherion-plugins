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

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Death in a run: nothing is lost, but dead is dead (Robb and Nicki's run, 2026-12-17: "Wenn man tot ist man tot.
 * Quasi wie Hypixel ... so eine Art kleiner Geist ... es muss wirklich einer hinkommen und kurz so 4-5 Sekunden
 * sneaken neben einer Leiche"). The fallen leaves their body at the mark where they fell and drifts on as a small
 * ghost: a spectator who flies through the run near their body, deals no damage and touches nothing; the others see a
 * little floating head with their face. A living ally who sneaks beside the body for {@code shade.revive-seconds}
 * raises them there (a Sanctuary faster). Nothing else raises a ghost during the fight; the boss's fall raises all.
 * When everyone is a ghost the run is lost.
 *
 * <p>Until then a shade stood invisible at its mark, tethered within six blocks, could still hit the boss, and rose
 * by itself when the room was cleared.
 */
public final class Shades {

    private static final String FOCUS = "deep_raise";

    private static final class Fallen {
        Location mark;
        ItemDisplay prop;
        ItemDisplay ghost;
        int fellAge;
        double raise;
    }

    /** The game mode a ghost had before; set while they are one, so a crash never leaves anyone a spectator. */
    public static NamespacedKey ghostKey(Plugin plugin) {
        return new NamespacedKey(plugin, "deep_ghost_mode");
    }

    /** On join: a player who is still marked a ghost (the server went down mid-run) gets their game mode back. */
    public static void unghost(Plugin plugin, Player player) {
        NamespacedKey key = ghostKey(plugin);
        String mode = player.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (mode == null) {
            return;
        }
        player.getPersistentDataContainer().remove(key);
        if (player.getGameMode() == GameMode.SPECTATOR) {
            GameMode back;
            try {
                back = GameMode.valueOf(mode);
            } catch (IllegalArgumentException e) {
                back = GameMode.ADVENTURE;
            }
            player.setGameMode(back == GameMode.SPECTATOR ? GameMode.ADVENTURE : back);
        }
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
        GameMode before = player.getGameMode();
        player.getPersistentDataContainer().set(ghostKey(run.plugin), PersistentDataType.STRING,
                (before == GameMode.SPECTATOR ? GameMode.ADVENTURE : before).name());
        // a spectator deals no blow, fires no gun, opens nothing and is no target; it flies through the run
        player.setGameMode(GameMode.SPECTATOR);
        player.setInvulnerable(true);
        player.teleport(at.clone().add(0, 1.2, 0));
        shade.ghost = ghost(player, at.clone().add(0, 1.4, 0));
        run.sounds.at(at, "player-fall");
    }

    /** The little ghost the others see: a small floating head with the fallen's face; the fallen does not see it. */
    private ItemDisplay ghost(Player player, Location at) {
        try {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            if (head.getItemMeta() instanceof SkullMeta meta) {
                meta.setOwningPlayer(player);
                head.setItemMeta(meta);
            }
            float scale = (float) run.tune.d("shade.ghost.scale");
            ItemDisplay display = at.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setItemStack(head);
                d.setBillboard(Display.Billboard.FIXED);
                d.setShadowRadius(0f);
                d.setViewRange(1.0f);
                d.setBrightness(new Display.Brightness(12, 12));
                d.setTeleportDuration(3);
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                        new Vector3f(scale, scale, scale), new Quaternionf()));
            });
            player.hideEntity(run.plugin, display);
            return display;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The shade stands again at its mark with a share of its health. */
    public void rise(Player player) {
        Fallen shade = fallen.remove(player.getUniqueId());
        if (shade == null) {
            return;
        }
        restore(player, shade);
        if (player.isOnline() && player.getWorld() == run.built.world) {
            player.setFallDistance(0f);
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
                if (shade != null && shade.ghost != null) {
                    shade.ghost.remove();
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
        if (shade.ghost != null) {
            shade.ghost.remove();
        }
        unghost(run.plugin, player);
        if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(GameMode.ADVENTURE);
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
        double roam = run.tune.d("shade.ghost.reach");
        boolean idleRise = run.tune.b("shade.ghost.idle-rise");
        boolean quiet = run.progress.active() < 0;
        int idle = run.tune.ticks("shade.idle-rise-seconds");
        DeepAccess deep = AetherServices.deep();
        for (Map.Entry<UUID, Fallen> entry : new ArrayList<>(fallen.entrySet())) {
            Player player = run.plugin.getServer().getPlayer(entry.getKey());
            Fallen shade = entry.getValue();
            if (player == null || player.getWorld() != run.built.world) {
                continue;
            }
            if (player.getGameMode() != GameMode.SPECTATOR) {
                // something gave the ghost a body again (a command, another plugin): it stays a ghost
                player.setGameMode(GameMode.SPECTATOR);
            }
            Location now = player.getLocation();
            if (now.distanceSquared(shade.mark) > roam * roam) {
                // a ghost stays near its body: drawn back a little inside the reach
                Location back = shade.mark.clone().add(now.toVector().subtract(shade.mark.toVector())
                        .normalize().multiply(roam - 1.0));
                back.setYaw(now.getYaw());
                back.setPitch(now.getPitch());
                player.teleport(back);
                now = back;
            }
            if (shade.ghost != null && shade.ghost.isValid()) {
                Location head = now.clone().add(0, 0.35 + Math.sin(run.age() / 6.0) * 0.08, 0);
                head.setPitch(0f);
                shade.ghost.teleport(head);
            }
            if (idleRise && quiet && run.age() - shade.fellAge >= idle) {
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
                double seconds = run.tune.d(sanctuary ? "shade.sanctuary-seconds" : "shade.revive-seconds");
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
                        Say.t(raiser, "Reviving " + player.getName(), player.getName() + " wiederbeleben"), shade.raise,
                        HudFocus.Tint.GOOD));
                HudFocus.show(player, HudFocus.Focus.bar(FOCUS, BarChrome.Icon.HOURGLASS,
                        Say.t(player, "Being revived", "Wirst wiederbelebt"), shade.raise, HudFocus.Tint.GOOD));
            }
        }
    }
}
