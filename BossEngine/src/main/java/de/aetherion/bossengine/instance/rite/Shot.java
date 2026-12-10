package de.aetherion.bossengine.instance.rite;

import io.papermc.paper.entity.TeleportFlag;

import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Something a boss shoots or throws, as the model it is: an ash arrow, an egg, a toll coin. No vanilla projectile
 * flies under it. The shot is a modelled prop that the server moves along its own arc tick by tick; the client
 * glides it between the ticks, a ribbon runs behind it, and it hits what its path crosses: a player's body or a
 * block.
 *
 * <p>Robb: "SO ein krass animierter boss, und stumpfe vanilla riesen pfeile, passt einfach nich."
 */
final class Shot implements Stage.Anim {

    private static final Vector3f FORWARD = new Vector3f(0, 0, 1);

    private final Stage stage;
    private final World world;
    private final String prop;
    private final float size;
    private final Vector pos;
    private final Vector vel;
    private ItemDisplay display;

    /** Blocks a tick squared the shot falls by. */
    double gravity = 0.03;
    double drag = 0.99;
    /** How close the path must pass a player's middle to hit. */
    double reach = 0.75;
    /** Radians a tick the prop tumbles about its own side axis (0: it points where it flies, like an arrow). */
    float tumble;
    Color tail;
    double tailWidth = 0.22;
    int life = 70;
    /** False: the shot goes on through whoever it hits (a rolling coin). */
    boolean stopsOnHit = true;
    BiConsumer<Player, Location> onHit;
    Consumer<Location> onLand;
    /** Every tick with where the shot is (smoke, sparks). */
    Consumer<Location> onFly;
    private final java.util.Set<java.util.UUID> struck = new java.util.HashSet<>();
    private float turned;
    private boolean done;

    Shot(Stage stage, Location from, Vector velocity, String prop, float size) {
        this.stage = stage;
        this.world = from.getWorld();
        this.prop = prop;
        this.size = size;
        this.pos = from.toVector();
        this.vel = velocity.clone();
        Location at = from.clone();
        at.setYaw(0f);
        at.setPitch(0f);
        this.display = stage.prop(at, prop, frame(), 15);
        if (display != null) {
            display.setTeleportDuration(1);
        }
    }

    private org.joml.Matrix4f frame() {
        Vector3f dir = new Vector3f((float) vel.getX(), (float) vel.getY(), (float) vel.getZ());
        Quaternionf rot = new Quaternionf();
        if (dir.lengthSquared() > 1.0e-8f) {
            dir.normalize();
            rot.rotationTo(FORWARD, dir);
        }
        if (tumble != 0f) {
            rot.rotateX(turned);
        }
        return Stage.prop(prop, new Vector3f(), rot, size);
    }

    Location at() {
        return new Location(world, pos.getX(), pos.getY(), pos.getZ());
    }

    /** Where the shot is heading right now (an arrow that lands stays stuck along this line). */
    Vector heading() {
        return vel.clone();
    }

    @Override
    public boolean tick(int t) {
        if (done || world == null || !Stage.alive(display)) {
            return true;
        }
        Location from = at();
        double speed = vel.length();
        if (speed < 1.0e-4) {
            land(from);
            return true;
        }
        Vector dir = vel.clone().multiply(1.0 / speed);
        RayTraceResult wall = world.rayTraceBlocks(from, dir, speed, FluidCollisionMode.NEVER, true);
        double travel = wall != null ? wall.getHitPosition().distance(pos) : speed;
        if (onHit != null) {
            for (Player p : world.getPlayers()) {
                if (p.getGameMode() == GameMode.SPECTATOR || p.isDead() || struck.contains(p.getUniqueId())) {
                    continue;
                }
                Vector mid = p.getLocation().toVector().add(new Vector(0, p.getHeight() * 0.5, 0));
                double along = Math.max(0.0, Math.min(travel, mid.clone().subtract(pos).dot(dir)));
                Vector nearest = pos.clone().add(dir.clone().multiply(along));
                double dx = nearest.getX() - mid.getX();
                double dz = nearest.getZ() - mid.getZ();
                double dy = nearest.getY() - mid.getY();
                if (dx * dx + dz * dz <= reach * reach && Math.abs(dy) <= p.getHeight() * 0.5 + 0.35) {
                    struck.add(p.getUniqueId());
                    onHit.accept(p, new Location(world, nearest.getX(), nearest.getY(), nearest.getZ()));
                    if (stopsOnHit) {
                        finish();
                        return true;
                    }
                }
            }
        }
        if (wall != null) {
            Vector hit = wall.getHitPosition();
            land(new Location(world, hit.getX(), hit.getY(), hit.getZ()));
            return true;
        }
        pos.add(vel);
        vel.multiply(drag);
        vel.setY(vel.getY() - gravity);
        turned += tumble;
        Location to = at();
        display.teleport(to, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        Stage.push(display, frame(), 1);
        if (tail != null) {
            Fx.trail(from, to, tail, tailWidth, 7);
        }
        if (onFly != null) {
            onFly.accept(to);
        }
        if (t >= life) {
            land(to);
            return true;
        }
        return false;
    }

    private void land(Location where) {
        if (onLand != null && !done) {
            onLand.accept(where);
        }
        finish();
    }

    private void finish() {
        done = true;
        stage.remove(display);
        display = null;
    }

    @Override
    public void end() {
        if (!done) {
            finish();
        }
    }
}
