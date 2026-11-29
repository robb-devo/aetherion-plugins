package de.aetherion.guilds.island;

import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.meta.FireworkMeta;

/**
 * Real fireworks for island moments: the airship leaving with a shipment, a new parcel of land, a prize from the
 * broker. Rockets the plugin fires never hurt anybody (a firework with stars damages what stands within five
 * blocks of its burst), and on the island worlds no firework hurts a player at all: the Dock Marks shop sells
 * real rockets now, and a burst over a friend's head should be a party, not a fight.
 */
public final class IslandFireworks implements Listener {

    public static final String TAG = "aeg_firework";

    private final HostService hosts;

    public IslandFireworks(HostService hosts) {
        this.hosts = hosts;
    }

    /**
     * A rocket that goes up from {@code at} and bursts on its own (power 0: about eight blocks up, power 1: about
     * fifteen). Colours: the first is the burst, the rest fade into it.
     */
    public static Firework rocket(Location at, int power, FireworkEffect.Type type, Color color, Color... fade) {
        World world = at == null ? null : at.getWorld();
        if (world == null) {
            return null;
        }
        return world.spawn(at, Firework.class, firework -> {
            firework.addScoreboardTag(TAG);
            firework.setPersistent(false);
            FireworkMeta meta = firework.getFireworkMeta();
            FireworkEffect.Builder effect = FireworkEffect.builder().with(type).withColor(color).trail(true);
            if (fade != null && fade.length > 0) {
                effect.withFade(fade);
            }
            meta.addEffect(effect.build());
            meta.setPower(Math.max(0, Math.min(2, power)));
            firework.setFireworkMeta(meta);
        });
    }

    /** A burst right where {@code at} is, without the flight (for a moment in the air, like the airship). */
    public static void burst(Location at, FireworkEffect.Type type, Color color, Color... fade) {
        Firework firework = rocket(at, 0, type, color, fade);
        if (firework != null) {
            firework.detonate();
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlast(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (!(damager instanceof Firework firework)) {
            return;
        }
        if (firework.getScoreboardTags().contains(TAG)
                || (event.getEntity() instanceof org.bukkit.entity.Player && hosts.at(event.getEntity().getLocation()) != null)) {
            event.setCancelled(true);
        }
    }
}
