package de.aetherion.foraging.isle;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Getting around a 500-block island that is also 170 blocks tall.
 * <ul>
 *   <li><b>Updrafts</b> — measured shafts where the air is clear from a valley floor to the shelf above
 *   ({@code forage-isle.yml → updrafts}). Step onto one: the wind carries you up the column, then glides
 *   you onto the ledge. A puff of cloud marks each vent when someone is near.</li>
 *   <li><b>Levels</b> — each vent carries from a Foraging level ({@code level}, the gate of the forest it rises
 *   into): below it the wind does nothing; a quiet line on the action bar says why (no chat, no title).</li>
 *   <li><b>Falls</b> — vanilla, and deadly when they are long (2026-12-06). Only the lift grace after an updraft
 *   helps; no skill perk softens a fall (Robb 2026-12-13). Nobody is caught at the edge any more (2026-12-17, the
 *   new isle): whoever goes over it falls, as everywhere else.</li>
 * </ul>
 */
public final class Traversal implements Listener {

    private static final long LIFT_GRACE_MS = 8_000L;
    private static final int RIDE_TIMEOUT_TICKS = 20 * 16;

    private final ForageIsle isle;
    private final Map<UUID, Ride> rides = new HashMap<>();
    private final Map<UUID, Long> graceUntil = new HashMap<>();
    private final Map<UUID, Long> cooldownUntil = new HashMap<>();
    /** When each player was last told that a vent is above their level (a quiet line, at most every 8 s). */
    private final Map<UUID, Long> toldLevel = new HashMap<>();
    private int tick;

    private static final class Ride {
        ForageConfig.Updraft draft;
        int age;
        boolean gliding;
    }

    Traversal(ForageIsle isle) {
        this.isle = isle;
    }

    /** Every tick. Cheap: a handful of distance checks per forager on the isle. */
    void tick(List<Player> onIsle) {
        tick++;
        if (!rides.isEmpty()) {
            for (Map.Entry<UUID, Ride> e : new HashMap<>(rides).entrySet()) {
                Player player = org.bukkit.Bukkit.getPlayer(e.getKey());
                if (player == null || !player.isOnline()) {
                    rides.remove(e.getKey());
                    continue;
                }
                ride(player, e.getValue());
            }
        }
        if (tick % 4 != 0) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Player player : onIsle) {
            if (rides.containsKey(player.getUniqueId()) || player.isSneaking() || player.isFlying() || player.isInsideVehicle()
                    || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            Long cool = cooldownUntil.get(player.getUniqueId());
            if (cool != null && now < cool) {
                continue;
            }
            Location feet = player.getLocation();
            for (ForageConfig.Updraft draft : isle.config().updrafts().values()) {
                double dx = feet.getX() - draft.fx();
                double dz = feet.getZ() - draft.fz();
                double dy = feet.getY() - draft.fy();
                if (dx * dx + dz * dz <= 1.3d * 1.3d && dy > -1.0d && dy < 2.0d) {
                    if (carries(player, draft)) {
                        begin(player, draft);
                    } else {
                        tooLow(player, draft, now);
                    }
                    break;
                }
            }
        }
        if (tick % 20 == 0) {
            puffVents(onIsle);
        }
    }

    /** The vent carries this player: staff always, everyone else from its level on. */
    boolean carries(Player player, ForageConfig.Updraft draft) {
        if (draft.level() <= 0 || player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }
        return ForageBridge.level(player) >= draft.level();
    }

    private void tooLow(Player player, ForageConfig.Updraft draft, long now) {
        Long last = toldLevel.get(player.getUniqueId());
        if (last != null && now - last < 8_000L) {
            return;
        }
        toldLevel.put(player.getUniqueId(), now);
        ForageText.bar(player, "§f≋ " + draft.display() + " §8· §7" + ForageText.t(player,
                "the wind carries foragers of level " + draft.level() + " §8(you: " + ForageBridge.level(player) + ")",
                "der Wind trägt Holzfäller ab Stufe " + draft.level() + " §8(du: " + ForageBridge.level(player) + ")"));
    }

    // ------------------------------------------------------------------ updrafts

    public void begin(Player player, ForageConfig.Updraft draft) {
        Ride ride = new Ride();
        ride.draft = draft;
        rides.put(player.getUniqueId(), ride);
        graceUntil.put(player.getUniqueId(), System.currentTimeMillis() + LIFT_GRACE_MS + 12_000L);
        player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, SoundCategory.PLAYERS, 0.8f, 1.2f);
        ForageText.bar(player, "§f≋ " + draft.display() + " §8· §7hold on… §8(sneak to let go)");
    }

    private void ride(Player player, Ride ride) {
        ride.age++;
        ForageConfig.Updraft d = ride.draft;
        Location at = player.getLocation();
        if (ride.age > RIDE_TIMEOUT_TICKS || player.isSneaking() || player.getWorld() != isle.isleWorld()) {
            finish(player, false);
            return;
        }
        double speed = Math.max(0.5d, isle.config().tuning("updraft-speed", 1.05d));
        if (!ride.gliding) {
            double toTop = d.ty() + 1.5d - at.getY();
            if (toTop <= 0) {
                ride.gliding = true;
            } else {
                // Keep the rider centred on the shaft while it rises.
                Vector center = new Vector(d.fx() - at.getX(), 0, d.fz() - at.getZ()).multiply(0.25d);
                player.setVelocity(new Vector(center.getX(), Math.min(speed, 0.25d + toTop * 0.2d), center.getZ()));
                player.setFallDistance(0f);
                if (ride.age % 2 == 0) {
                    de.aetherion.core.api.Vfx.puff(at.clone().add(0, -0.3, 0), Particle.CLOUD, 2, Math.max(0.25, 0.25), null);
                }
                return;
            }
        }
        Vector flat = new Vector(d.tx() - at.getX(), 0, d.tz() - at.getZ());
        double dist = flat.length();
        if (dist < 0.9d) {
            finish(player, true);
            return;
        }
        Vector v = flat.normalize().multiply(Math.min(0.5d, 0.12d + dist * 0.12d));
        v.setY(at.getY() < d.ty() + 0.8d ? 0.25d : 0.02d);
        player.setVelocity(v);
        player.setFallDistance(0f);
    }

    private void finish(Player player, boolean arrived) {
        Ride ride = rides.remove(player.getUniqueId());
        cooldownUntil.put(player.getUniqueId(), System.currentTimeMillis() + 3_000L);
        graceUntil.put(player.getUniqueId(), System.currentTimeMillis() + LIFT_GRACE_MS);
        player.setFallDistance(0f);
        ForageProfile profile = isle.profiles().get(player);
        int slowTicks = Woodwright.slowFallAfterLift(profile) ? 120 : 40;
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, slowTicks, 0, false, false, true));
        if (arrived && ride != null) {
            player.setVelocity(new Vector(0, 0.1, 0));
            player.playSound(player.getLocation(), Sound.BLOCK_AZALEA_LEAVES_PLACE, SoundCategory.PLAYERS, 0.9f, 0.9f);
        }
    }

    private void puffVents(List<Player> onIsle) {
        World world = isle.isleWorld();
        if (world == null || onIsle.isEmpty()) {
            return;
        }
        for (ForageConfig.Updraft d : isle.config().updrafts().values()) {
            Location vent = new Location(world, d.fx(), d.fy(), d.fz());
            boolean near = false;
            for (Player player : onIsle) {
                if (player.getLocation().distanceSquared(vent) < 24 * 24) {
                    near = true;
                    break;
                }
            }
            if (near) {
                de.aetherion.core.api.Vfx.puff(vent.clone().add(0, 0.2, 0), Particle.CLOUD, 4, Math.max(0.35, 0.35), null);
                de.aetherion.core.api.Vfx.puff(vent.clone().add(0, 1.6, 0), Particle.CLOUD, 2, Math.max(0.2, 0.2), null);
            }
        }
    }

    // ------------------------------------------------------------------ falling

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL || !(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!isle.onIsle(player.getLocation())) {
            return;
        }
        Long grace = graceUntil.get(player.getUniqueId());
        if (grace != null && grace > System.currentTimeMillis()) {
            event.setCancelled(true);
            return;
        }
        // a deadly fall is deadly, as in vanilla (Robb 2026-12-06); no perk softens it (2026-12-13)
    }

    public int riding() {
        return rides.size();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        rides.remove(id);
        graceUntil.remove(id);
        cooldownUntil.remove(id);
        toldLevel.remove(id);
    }

    void clear() {
        rides.clear();
        graceUntil.clear();
        cooldownUntil.clear();
    }
}
