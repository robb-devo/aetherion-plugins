package de.aetherion.tutorial.isle;

import de.aetherion.tutorial.TutorialPlugin;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.RideableMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The quarry's cart: a mine cart that rolls along the track from the coal face to the tip and back, full one way
 * and empty the other. Scenery that moves, so the quarry reads as a place where work goes on (Robb, 2026-12-01:
 * the first track "sieht echt komisch und falsch aus ... gern als prop animieren").
 *
 * <p>It is a real cart on the real rails the island's generator laid between the marks {@code cart_a} (the coal
 * face) and {@code cart_b} (the tip): the game itself keeps it on the track and turns it through the bend. Nobody
 * can ride, push or break it, it is never saved with the world, and it only exists while somebody is near enough
 * to see it.
 */
final class QuarryCart implements Listener {

    static final String TAG = "ae_morningbell_cart";
    private static final double SPEED = 0.13;
    private static final double SEE = 56.0;
    /** How long it stands at each end: being loaded at the face, being tipped at the other. */
    private static final int LOAD_TICKS = 20 * 7;
    private static final int TIP_TICKS = 20 * 5;

    private final TutorialPlugin plugin;
    private final Isle isle;
    /** The middle of every rail of the track, from the coal face to the tip. */
    private final List<Location> track = new ArrayList<>();
    private RideableMinecart cart;
    /** The rail the cart is heading for, and which way along the track it rolls. */
    private int next = 1;
    private int step = 1;
    private int wait = LOAD_TICKS;
    private boolean full;
    private int age;

    QuarryCart(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
        sweep();
        trace();
    }

    /** Leftovers of a crash or a reload: no cart of ours stands about ownerless. */
    private void sweep() {
        for (Entity entity : isle.world().getEntities()) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
            }
        }
    }

    /** Follows the rails from the mark at the coal face to the mark at the tip. */
    private void trace() {
        World world = isle.world();
        Location a = isle.marks().block(world, "cart_a");
        Location b = isle.marks().block(world, "cart_b");
        if (a == null || b == null) {
            return;
        }
        Block at = a.getBlock();
        Block end = b.getBlock();
        Set<Block> seen = new HashSet<>();
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int i = 0; i < 96 && at != null; i++) {
            if (!Tag.RAILS.isTagged(at.getType())) {
                break;
            }
            seen.add(at);
            track.add(at.getLocation().add(0.5, 0.0625, 0.5));
            if (at.equals(end)) {
                break;
            }
            Block onward = null;
            for (int[] side : sides) {
                for (int dy = -1; dy <= 1 && onward == null; dy++) {
                    Block n = at.getRelative(side[0], dy, side[1]);
                    if (Tag.RAILS.isTagged(n.getType()) && !seen.contains(n)) {
                        onward = n;
                    }
                }
                if (onward != null) {
                    break;
                }
            }
            at = onward;
        }
        if (track.size() < 4) {
            track.clear();
            plugin.getLogger().info("The quarry has no cart track on this island (marks cart_a / cart_b): no cart.");
        }
    }

    /** Every tick. */
    void tick() {
        if (track.isEmpty() || !plugin.getConfig().getBoolean("isle.quarry-cart", true)) {
            return;
        }
        age++;
        Location middle = track.get(track.size() / 2);
        if (age % 20 == 0 || cart == null) {
            boolean watched = false;
            if (middle.isChunkLoaded()) {
                for (Player player : isle.world().getPlayers()) {
                    if (player.getLocation().distanceSquared(middle) <= SEE * SEE) {
                        watched = true;
                        break;
                    }
                }
            }
            if (!watched) {
                remove();
                return;
            }
        }
        if (cart == null || !cart.isValid()) {
            spawn();
            if (cart == null) {
                return;
            }
        }
        if (wait > 0) {
            cart.setVelocity(new Vector(0, 0, 0));
            if (--wait == 0) {
                // loaded at the face, tipped at the other end
                boolean atFace = next <= 1 && step > 0;
                load(atFace);
            } else if (wait % 22 == 0 && step > 0 && next <= 1) {
                // a shovelful at a time
                isle.world().playSound(cart.getLocation(), Sound.BLOCK_GRAVEL_PLACE, SoundCategory.BLOCKS, 0.45f, 0.7f);
            }
            return;
        }
        Location target = track.get(next);
        Location here = cart.getLocation();
        double dx = target.getX() - here.getX();
        double dz = target.getZ() - here.getZ();
        double d = Math.hypot(dx, dz);
        if (d > 6.0) {
            // something moved it off its way: back onto the rail it was heading for
            cart.teleport(target);
            return;
        }
        if (d < 0.3) {
            int after = next + step;
            if (after < 0 || after >= track.size()) {
                // the end of the line: stand, then back the other way
                step = -step;
                next = Math.max(0, Math.min(track.size() - 1, next + step));
                wait = step > 0 ? LOAD_TICKS : TIP_TICKS;
                cart.setVelocity(new Vector(0, 0, 0));
                if (step < 0) {
                    isle.world().playSound(cart.getLocation(), Sound.BLOCK_GRAVEL_BREAK, SoundCategory.BLOCKS, 0.6f, 0.6f);
                }
                return;
            }
            next = after;
            return;
        }
        cart.setVelocity(new Vector(dx / d * SPEED, 0.0, dz / d * SPEED));
    }

    private void load(boolean nowFull) {
        full = nowFull;
        if (cart == null || !cart.isValid()) {
            return;
        }
        if (full) {
            cart.setDisplayBlockData(Material.COAL_BLOCK.createBlockData());
            cart.setDisplayBlockOffset(6);
        } else {
            cart.setDisplayBlockData(Material.AIR.createBlockData());
        }
    }

    private void spawn() {
        int from = Math.max(0, Math.min(track.size() - 1, next - step));
        Location at = track.get(from).clone();
        if (!at.isChunkLoaded()) {
            return;
        }
        try {
            cart = isle.world().spawn(at, RideableMinecart.class, c -> {
                c.setPersistent(false);
                c.setInvulnerable(true);
                c.setSlowWhenEmpty(false);
                c.setMaxSpeed(0.2);
                c.addScoreboardTag(TAG);
                // Items dresses and clears what it takes for wildlife: this is furniture
                c.addScoreboardTag("NPC");
            });
        } catch (RuntimeException ex) {
            cart = null;
            return;
        }
        if (cart != null && !cart.isValid()) {
            cart = null;
            return;
        }
        load(full);
    }

    private void remove() {
        if (cart != null) {
            cart.remove();
            cart = null;
        }
    }

    void clear() {
        remove();
        sweep();
    }

    private static boolean ours(Entity entity) {
        return entity != null && entity.getScoreboardTags().contains(TAG);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEnter(VehicleEnterEvent event) {
        if (ours(event.getVehicle())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(VehicleDamageEvent event) {
        if (ours(event.getVehicle())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDestroy(VehicleDestroyEvent event) {
        if (ours(event.getVehicle())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBump(VehicleEntityCollisionEvent event) {
        if (ours(event.getVehicle())) {
            // nobody shoves the cart off its timetable, and it shoves nobody
            event.setCancelled(true);
            event.setCollisionCancelled(true);
        }
    }
}
