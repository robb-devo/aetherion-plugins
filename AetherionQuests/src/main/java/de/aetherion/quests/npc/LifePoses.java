package de.aetherion.quests.npc;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.ClientSeat;
import de.aetherion.core.api.SceneAccess;
import de.aetherion.core.npc.FancyNpcFacade;
import de.aetherion.quests.listener.LivingNpcInteractListener;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * How the island's people sit, sleep and ride (round islelife, 2026-12-17; the life plan's version 2 posts).
 * <ul>
 *   <li><b>Sit</b>: FancyNpcs' pose {@code sitting} seats the NPC on a text display at its data location, its feet
 *   {@link #RIDER} below; its thighs lie at that height, so the data location is the seat's top ({@link #SINK} lower,
 *   as Wendell sits the hub's bench). It stands up (at its post's spot) to walk on.</li>
 *   <li><b>Sleep</b>: FancyNpcs' pose {@code sleeping}. A 1.21.1 client lays a sleeping player without a bed block
 *   along its body's yaw, its feet at the entity's position and its head 1.9 blocks on, 0.125 over the mattress
 *   (what Minecraft does in a real bed); the body's yaw is exact only from a fresh spawn, so a sleeper is shown anew
 *   and never turns its head to players. Its hit box shrinks to 0.2 at its feet, so two click boxes (interaction
 *   entities, never saved) lie over the bed: a click wakes it, it gets up beside the bed and talks; left alone
 *   (nobody within {@link #WAKE_NEAR} blocks for {@link #WAKE_ALONE} ticks) it lies down again.
 *   {@code npc-life.sleep-pose: sit} sits a sleeper on the bed's edge, head down, instead.</li>
 *   <li><b>Ride</b>: while Core's {@link SceneAccess#seat} gives a seat, the NPC sits there and moves with it every
 *   motion step. With ProtocolLib (Core's {@link ClientSeat}) it rides an invisible item display of its own that glides
 *   on the client (teleport interpolation); without, FancyNpcs seats it anew at every step (no glide).</li>
 * </ul>
 */
final class LifePoses implements Listener {

    enum Pose { STAND, SIT, SLEEP, RIDE }

    /** A rider's feet under what it sits on (Minecraft's player-on-a-vehicle offset). */
    static final double RIDER = 0.6;
    /**
     * How far a sitter's seat (FancyNpcs' text display) goes under the seat's top: its thighs lie right at that height,
     * and a seat looks sat on when they sink into it by a pixel and a half (Pit's HubSeats, Wendell on the hub bench).
     */
    static final double SINK = 0.09;
    /** A sleeper's position over the mattress's top (Minecraft: 0.125 over a bed's 0.5625). */
    static final double LIE = 0.125;
    /** From a sleeper's feet to the middle of its bed (a player body is 1.875 long; a bed sleeper lies a bit footward). */
    static final double HALF_BODY = 1.0;
    /** The badge over a sleeper hangs this much lower than over a standing NPC's feet. */
    static final double BADGE_DROP = 1.1;
    static final double WAKE_NEAR = 6.0;
    static final long WAKE_ALONE = 400L;
    /** Tag of the click boxes over beds. */
    static final String BOX = "aetherion_life_bed";
    /** A viewer's client is told the rider's seat again this often (a client skips a rider it does not know yet). */
    private static final long MOUNT_AGAIN = 20L;

    private final LifeDirector d;
    private final boolean lieDown;
    private final Map<UUID, String> boxes = new HashMap<>();
    private boolean listening;

    LifePoses(LifeDirector d) {
        this.d = d;
        this.lieDown = !"sit".equalsIgnoreCase(d.plugin.getConfig().getString("npc-life.sleep-pose", "lie"));
    }

    void start() {
        if (!listening) {
            Bukkit.getPluginManager().registerEvents(this, d.plugin);
            listening = true;
        }
    }

    void shutdown() {
        if (listening) {
            HandlerList.unregisterAll(this);
            listening = false;
        }
        boxes.clear();
    }

    /* ------------------------------------------------------------------ where a body goes (pure) */

    /**
     * Where a sleeper's feet go on {@code bed} and the yaw of its body: {x, y, z, body yaw}. The bed's yaw points from
     * its head to its foot; the client lays the body from the feet toward (-cos yaw, sin yaw) of the body yaw.
     */
    static double[] lying(LifePlan.Spot bed) {
        double r = Math.toRadians(bed.yaw());
        double fx = -Math.sin(r);
        double fz = Math.cos(r);
        return new double[] {bed.x() + fx * HALF_BODY, bed.y() + LIE, bed.z() + fz * HALF_BODY,
                LifeDirector.wrap(-90f - bed.yaw())};
    }

    /** The way from a sleeper's feet to its head for a body yaw, as the client lays it: {dx, dz}. */
    static double[] headward(float bodyYaw) {
        double r = Math.toRadians(bodyYaw);
        return new double[] {-Math.cos(r), Math.sin(r)};
    }

    /**
     * The seat on the edge of {@code bed} (npc-life.sleep-pose: sit): its long side toward {@code stand} (the post's
     * spot to stand at; the right-hand side when that is on the bed's own line), facing out: {x, y, z, yaw}.
     */
    static double[] edge(LifePlan.Spot bed, LifePlan.Point stand) {
        double r = Math.toRadians(bed.yaw());
        double ax = -Math.sin(r);
        double az = Math.cos(r);
        double sx = -az;
        double sz = ax;
        if (stand != null && (stand.x() - bed.x()) * sx + (stand.z() - bed.z()) * sz < -0.2) {
            sx = -sx;
            sz = -sz;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-sx, sz));
        return new double[] {bed.x() + sx * 0.35, bed.y(), bed.z() + sz * 0.35, LifeDirector.wrap(yaw)};
    }

    /* ------------------------------------------------------------------ sitting and lying */

    /** Sits it on its seat (the data location is the seat's top, a pixel and a half sunk in). */
    void sit(LifeDirector.Actor a, LifePlan.Spot seat) {
        down(a, new Location(d.world, seat.x(), seat.y() - SINK, seat.z(), seat.yaw(), 0f), "sitting", Pose.SIT, false);
    }

    /** Lays it on its post's bed (or sits it on the bed's edge, head down, with npc-life.sleep-pose: sit). */
    void lie(LifeDirector.Actor a, LifePlan.Post post) {
        LifePlan.Spot bed = post.bed();
        a.bedAt = new Location(d.world, bed.x(), bed.y(), bed.z());
        if (!lieDown) {
            double[] e = edge(bed, post.at());
            down(a, new Location(d.world, e[0], e[1] - SINK, e[2], (float) e[3], 35f), "sitting", Pose.SLEEP, false);
        } else {
            double[] p = lying(bed);
            down(a, new Location(d.world, p[0], p[1], p[2], (float) p[3], 0f), "sleeping", Pose.SLEEP, true);
        }
        a.woken = false;
    }

    private void down(LifeDirector.Actor a, Location l, String pose, Pose state, boolean showAgain) {
        LivingNpcService living = d.plugin.getLivingNpcService();
        if (living == null || l.getWorld() == null) {
            return;
        }
        d.work.stop(a);
        a.way = null;
        a.arrive = null;
        a.turnSteps = 0;
        a.pose = state;
        a.pos = l.clone();
        d.turnToPlayer(a, state != Pose.SLEEP);
        living.moveTo(a.id, l);
        fancyPose(a, pose);
        if (showAgain && d.nearest(l) <= (double) living.visibilityDistance() * living.visibilityDistance()) {
            // only a fresh spawn sets the body's yaw exactly (a turn moves the head, the body lags 50 degrees behind)
            Object npc = living.fancy(a.id);
            if (npc != null) {
                try {
                    FancyNpcFacade.removeFromPlayersQuiet(npc);
                    FancyNpcFacade.spawnForAll(npc);
                } catch (ReflectiveOperationException | RuntimeException ex) {
                    d.plugin.getLogger().fine("NPC days: " + a.id + " not shown anew: " + ex.getMessage());
                }
            }
        }
        living.followName(a.id, badgeFeet(a));
    }

    /**
     * Stands it up: at its post's spot to stand at (beside the bed, before the chair), or where it is when it has no
     * post. True when it sat, lay or rode.
     */
    boolean rise(LifeDirector.Actor a) {
        if (a.pose == Pose.STAND) {
            return false;
        }
        LivingNpcService living = d.plugin.getLivingNpcService();
        Pose was = a.pose;
        clearBoxes(a);
        if (a.saddle != null) {
            if (a.saddle.isValid()) {
                a.saddle.remove();  // the client lets the rider off with its vehicle
            }
            a.saddle = null;
        }
        a.pose = Pose.STAND;
        a.woken = false;
        a.bedAt = null;
        fancyPose(a, "standing");
        Location stand = standSpot(a, was);
        if (stand != null && living != null) {
            a.pos = stand;
            living.moveTo(a.id, stand);
            living.followName(a.id, stand);
        }
        d.turnToPlayer(a, true);
        return true;
    }

    /** Back to standing without moving (an escort takes it, the director lets it go). */
    void release(LifeDirector.Actor a) {
        clearBoxes(a);
        if (a.saddle != null) {
            if (a.saddle.isValid()) {
                a.saddle.remove();
            }
            a.saddle = null;
        }
        if (a.pose != Pose.STAND || a.fancyPose == null) {
            fancyPose(a, "standing");
        }
        a.pose = Pose.STAND;
        a.woken = false;
        a.bedAt = null;
    }

    /** Where it stands up: its post's spot (a bed's or seat's own point: beside it), on the floor. */
    private Location standSpot(LifeDirector.Actor a, Pose was) {
        LifePlan.Post p = a.post();
        if (p == null) {
            Location here = a.pos == null ? null : a.pos.clone();
            if (here != null && was != Pose.STAND) {
                double fy = d.floorY(here.getX(), here.getZ(), here.getY() + 0.5);
                here.setY(Double.isNaN(fy) ? here.getY() : fy);
                here.setPitch(0f);
            }
            return here;
        }
        List<double[]> tries = new ArrayList<>();
        LifePlan.Spot own = p.sleeps() ? p.bed() : p.sits() ? p.seat() : null;
        boolean onIt = own != null && Math.hypot(p.at().x() - own.x(), p.at().z() - own.z()) < 0.8;
        if (!onIt) {
            tries.add(new double[] {p.at().x(), p.at().z()});
        } else if (p.sits()) {
            double r = Math.toRadians(own.yaw());
            tries.add(new double[] {own.x() - Math.sin(r) * 0.7, own.z() + Math.cos(r) * 0.7});
            tries.add(new double[] {own.x(), own.z()});
        } else {
            double[] e = edge(own, null);
            double sx = (e[0] - own.x()) / 0.35;
            double sz = (e[2] - own.z()) / 0.35;
            double r = Math.toRadians(own.yaw());
            tries.add(new double[] {own.x() + sx, own.z() + sz});
            tries.add(new double[] {own.x() - sx, own.z() - sz});
            tries.add(new double[] {own.x() - Math.sin(r) * 1.6, own.z() + Math.cos(r) * 1.6});
            tries.add(new double[] {own.x(), own.z()});
        }
        float yaw = p.faces();
        for (double[] t : tries) {
            double fy = d.floorY(t[0], t[1], p.at().y() + 0.5);
            if (!Double.isNaN(fy)) {
                return new Location(d.world, t[0], fy, t[1], yaw, 0f);
            }
        }
        return d.loc(p.at(), yaw);
    }

    /** The FancyNpcs pose, sent only when it changes. */
    private void fancyPose(LifeDirector.Actor a, String pose) {
        if (pose.equals(a.fancyPose)) {
            return;
        }
        if (LifeWork.attribute(a.id, "pose", pose)) {
            a.fancyPose = pose;
        }
    }

    /* ------------------------------------------------------------------ waking */

    /** A click woke it: it gets up beside its bed (its post's spot) and turns to whoever woke it. */
    void wake(LifeDirector.Actor a, Player player) {
        if (a.pose != Pose.SLEEP) {
            return;
        }
        rise(a);
        a.woken = true;
        a.lonely = d.now;
        d.face(a, player);
    }

    /** Awake beside its bed: back to bed once nobody has been within {@link #WAKE_NEAR} blocks for a while. */
    void watch(LifeDirector.Actor a, LifePlan.Post post) {
        if (!d.playersNear(a.pos, WAKE_NEAR).isEmpty()) {
            a.lonely = d.now;
            return;
        }
        if (d.now - a.lonely >= WAKE_ALONE) {
            lie(a, post);
        }
    }

    /** The click boxes over a sleeper's bed, while somebody is near enough to click. */
    void boxes(LifeDirector.Actor a, boolean watched) {
        if (a.pose != Pose.SLEEP || !watched || a.bedAt == null) {
            clearBoxes(a);
            return;
        }
        boolean fine = !a.boxes.isEmpty();
        for (Interaction box : a.boxes) {
            fine &= box.isValid();
        }
        if (fine) {
            return;
        }
        clearBoxes(a);
        LifePlan.Post p = a.post();
        if (p == null || !p.sleeps() || !d.world.isChunkLoaded(a.bedAt.getBlockX() >> 4, a.bedAt.getBlockZ() >> 4)) {
            return;
        }
        LifePlan.Spot bed = p.bed();
        double r = Math.toRadians(bed.yaw());
        double ax = -Math.sin(r);
        double az = Math.cos(r);
        for (double t : new double[] {-0.5, 0.5}) {
            Location at = new Location(d.world, bed.x() + ax * t, bed.y() - 0.35, bed.z() + az * t);
            Interaction box = d.world.spawn(at, Interaction.class, e -> {
                e.setPersistent(false);
                e.addScoreboardTag(LifeDirector.TAG);
                e.addScoreboardTag(BOX);
                e.setInteractionWidth(1.0f);
                e.setInteractionHeight(1.0f);
                e.setResponsive(true);
            });
            a.boxes.add(box);
            boxes.put(box.getUniqueId(), a.id);
        }
    }

    private void clearBoxes(LifeDirector.Actor a) {
        for (Interaction box : a.boxes) {
            boxes.remove(box.getUniqueId());
            if (box.isValid()) {
                box.remove();
            }
        }
        a.boxes.clear();
    }

    /** Our own boxes: taken first, whatever a region rule says about other entities. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBox(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        String id = boxes.get(e.getRightClicked().getUniqueId());
        if (id != null) {
            e.setCancelled(true);
            LivingNpcInteractListener.click(e.getPlayer(), id);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBoxHit(PrePlayerAttackEntityEvent e) {
        String id = boxes.get(e.getAttacked().getUniqueId());
        if (id != null) {
            e.setCancelled(true);
            LivingNpcInteractListener.click(e.getPlayer(), id);
        }
    }

    /* ------------------------------------------------------------------ riding */

    /**
     * A ride post, every motion step: in the scene's seat while it has one out (the day stands still meanwhile),
     * else on its feet at the post.
     */
    void ride(LifeDirector.Actor a, LifePlan.Post post) {
        Location feet = seat(post.ride());
        if (feet == null) {
            if (a.pose == Pose.RIDE) {
                rise(a);
            }
            return;
        }
        LivingNpcService living = d.plugin.getLivingNpcService();
        if (living == null) {
            return;
        }
        if (a.pose != Pose.RIDE) {
            d.work.stop(a);
            if (a.pose != Pose.STAND) {
                rise(a);
            }
            a.pose = Pose.RIDE;
            a.mountedAt = Long.MIN_VALUE / 2;
            d.turnToPlayer(a, false);
        }
        if (clientSeat()) {
            Location v = feet.clone().add(0, RIDER, 0);
            if (a.saddle == null || !a.saddle.isValid()) {
                a.saddle = d.world.spawn(v, ItemDisplay.class, e -> {
                    e.setPersistent(false);
                    e.addScoreboardTag(LifeDirector.TAG);
                    e.setTeleportDuration(2);
                });
                a.mountedAt = Long.MIN_VALUE / 2;
            } else {
                a.saddle.teleport(v);
            }
            a.pos = feet.clone();
            living.moveTo(a.id, feet); // the client keeps a rider on its vehicle: this only turns it
            living.followName(a.id, feet);
            if (d.now - a.mountedAt >= MOUNT_AGAIN) {
                a.mountedAt = d.now;
                int rider = entityId(living, a.id);
                if (rider >= 0) {
                    for (Player p : d.playersNear(feet, d.range())) {
                        ClientSeat.mount(p, a.saddle, rider);
                    }
                }
            }
            return;
        }
        // no ProtocolLib: FancyNpcs seats it itself, anew at every step (a hop, no glide)
        Location v = feet.clone().add(0, RIDER, 0);
        boolean moved = a.pos == null || !"sitting".equals(a.fancyPose) || a.pos.distanceSquared(v) > 0.0025
                || Math.abs(LifeDirector.wrap(a.pos.getYaw() - v.getYaw())) > 2f;
        if (!moved) {
            return;
        }
        a.pos = v;
        Object npc = living.fancy(a.id);
        try {
            Object data = npc == null ? null : FancyNpcFacade.data(npc);
            if (data == null) {
                return;
            }
            FancyNpcFacade.setLocation(data, v);
            if (!"sitting".equals(a.fancyPose)) {
                fancyPose(a, "sitting");
            } else {
                FancyNpcFacade.updateForAll(npc, false);
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            d.plugin.getLogger().fine("NPC days: " + a.id + " ride failed: " + ex.getMessage());
        }
        living.followName(a.id, feet);
    }

    private Location seat(LifePlan.Ride r) {
        if (r == null || d.world == null) {
            return null;
        }
        try {
            SceneAccess scenes = AetherServices.scenes();
            return scenes == null ? null : scenes.seat(d.world, r.scene(), r.seat());
        } catch (LinkageError | RuntimeException ex) {
            return null;  // a Core without scenes
        }
    }

    private static boolean clientSeat() {
        try {
            return ClientSeat.available();
        } catch (LinkageError olderCore) {
            return false;
        }
    }

    private static int entityId(LivingNpcService living, String id) {
        Object npc = living.fancy(id);
        if (npc == null) {
            return -1;
        }
        try {
            Object n = npc.getClass().getMethod("getEntityId").invoke(npc);
            return n instanceof Integer i ? i : -1;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return -1;
        }
    }

    /* ------------------------------------------------------------------ where it is to the eye */

    /**
     * Its feet as the eye sees them (a sitter's under its seat, a rider's in its seat, a sleeper's: the middle of its
     * bed); null while it stands.
     */
    static Location presence(LifeDirector.Actor a) {
        Location pos = a.pos;
        Pose pose = a.pose;
        if (pos == null || pose == Pose.STAND) {
            return null;
        }
        if (lying(a)) {
            Location bed = a.bedAt;
            return bed != null ? bed.clone() : pos.clone();
        }
        if (pose == Pose.RIDE && a.saddle != null) {
            return pos.clone();
        }
        return pos.clone().subtract(0, RIDER, 0);
    }

    /** Where the badge hangs over: {@link #presence}, lower over a sleeper lying in its bed. */
    static Location badgeFeet(LifeDirector.Actor a) {
        Location at = presence(a);
        if (at == null) {
            return a.pos == null ? null : a.pos.clone();
        }
        return lying(a) ? at.subtract(0, BADGE_DROP, 0) : at;
    }

    private static boolean lying(LifeDirector.Actor a) {
        return a.pose == Pose.SLEEP && "sleeping".equals(a.fancyPose);
    }
}
