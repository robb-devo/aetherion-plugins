package de.aetherion.mining.isle;

import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Powerable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Kip's ore line below the Landing cliff (Robb, 2026-12-03: "auch gern mit dingen, wie bob? der minen schieber ausm
 * tutorial. SOWAS, is insane cool und added richtig character"). Kip Rattlecart hacks at the cliff foot, heaps what he
 * dug into Grumble (his tub, he talks to her), and pushes her out along the track. Past the switch the line forks:
 * straight on to the ore bin, round the bend to the spoil heap. Kip calls what's in the load ("Ore — points to the
 * bin!", "Just rubble — heap!") and whoever stands by the points lever can throw it before Grumble gets there. Right
 * and Kip thanks you (a few coins the first time, a little more for five in a row); wrong and good ore lands on the
 * heap, or rubble in Otto's bin, and Kip groans. Nobody about and the points wrong: he walks over and throws them
 * himself. Stand on the rails in front of her and she stops ("Oi! Mind the rails!").
 *
 * <p>The line is a ride as well (playtest plan, 2026-12-04): right-click Grumble while she stands empty at the face
 * and you sit in her instead of a load. Kip pushes you out, the points decide whether you are tipped out at the ore
 * bin or on the spoil heap, and sneaking climbs out anywhere on the way.
 *
 * <p>Rails, buffers, bin, heap, tub and lever are display entities (world props of the pack: minecraft:turtle_scute
 * 8410/8411/8412/8413/8414/8415/8417, the lever a block display), spawned only while somebody is near enough to see
 * them, never saved with the world, and nothing here changes a block. The track and every spot sit in
 * {@code mine-scenes.kip} (config), so the scene can be moved without a build.
 */
final class KipLine {

    static final String TAG = "ae_mine_kipline";
    private static final String TAG_LEVER = "ae_mine_kipline_lever";
    private static final String TAG_CART = "ae_mine_kipline_cart";
    /** The rider sits a little behind the tub's middle, sunk into the box, so the legs stay inside the planks. */
    private static final double SEAT_BACK = 0.22;
    private static final double SEAT_UP = 0.56;
    private static final int BOARD_TICKS = 30;
    private static final int CMD_RAIL = 8410;
    private static final int CMD_BUFFER = 8411;
    private static final int CMD_CART = 8412;
    private static final int CMD_LOAD = 8413;
    private static final int CMD_BIN = 8414;
    private static final int CMD_RACK = 8415;
    private static final int CMD_BARROW = 8417;
    private static final double SEE = 72.0;
    private static final double PUSH = 0.075;
    private static final double PULL = 0.1;
    private static final double WALK = 0.12;
    private static final double GAP = 1.05;
    private static final double LOAD_AT = 1.6;
    private static final int DIG_TICKS = 20 * 6;
    private static final int LOAD_TICKS = 20 * 3;
    private static final int TIP_TICKS = 36;
    private static final double LEVER_NEAR = 16.0;
    private static final Vector3f PIVOT = new Vector3f(0f, (5.8f - 8f) / 16f, (12.4f - 8f) / 16f);
    private static final float TIP_ANGLE = (float) Math.toRadians(38.0);
    private static final String MARK_POINTS = "scene_kip_points";
    private static final String MARK_JOB = "scene_kip_job";

    private enum Phase { DIG, WALK_UP, LOAD, POINTS_GO, POINTS_BACK, PUSH, TIP, PULL, WALK_DOWN }

    /** A polyline along the floor and the distance run at each of its points. */
    private static final class Track {
        final List<double[]> pts;
        final double[] along;
        final double length;

        Track(List<double[]> pts) {
            this.pts = pts;
            along = new double[pts.size()];
            double run = 0.0;
            for (int i = 1; i < pts.size(); i++) {
                run += Math.hypot(pts.get(i)[0] - pts.get(i - 1)[0], pts.get(i)[2] - pts.get(i - 1)[2]);
                along[i] = run;
            }
            length = run;
        }

        /** {x, y, z, dx, dz}: the point {@code s} blocks along and the way the track runs there. */
        double[] point(double s) {
            double t = Math.max(0.0, Math.min(length, s));
            int lo = 0;
            int hi = pts.size() - 1;
            while (hi - lo > 1) {
                int mid = (lo + hi) >>> 1;
                if (along[mid] <= t) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            double[] a = pts.get(lo);
            double[] b = pts.get(hi);
            double seg = Math.max(1e-6, along[hi] - along[lo]);
            double k = (t - along[lo]) / seg;
            return new double[] {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k,
                    (b[0] - a[0]) / seg, (b[2] - a[2]) / seg};
        }
    }

    private final MineIsle isle;
    private final SceneBody kip;
    private Track ore;
    private Track spoil;
    private double switchAt;
    private Location digSpot;
    private Location leverCell;
    private Location heapAt;
    private Location rackAt;
    private Location barrowAt;
    private boolean ready;

    private final List<Entity> props = new ArrayList<>();
    private final List<BlockDisplay> rubble = new ArrayList<>();
    private ItemDisplay tub;
    private ItemDisplay load;
    private Interaction handle;
    private BlockDisplay lever;
    private ItemDisplay sign;
    private Interaction leverHandle;
    private ArmorStand seat;
    private UUID rider;
    /** This trip carries (or carried) a rider instead of a load: no cargo call, no thanks, no spill. */
    private boolean fare;
    private int cartTurn;

    private Phase phase = Phase.DIG;
    private int timer = DIG_TICKS;
    private double at = LOAD_AT;
    private Track route;
    private boolean oreCargo = true;
    private boolean toBin = true;
    private boolean loaded;
    private boolean groaned;
    private boolean chatted;
    private UUID helper;
    private Location walkFrom;
    private Location walkTo;
    private int walkTicks;
    private int walkTotal;
    private int age;
    private final Map<UUID, Integer> streak = new HashMap<>();
    private final Set<UUID> told = new HashSet<>();
    private final Map<UUID, Long> railsBark = new HashMap<>();
    private final Map<UUID, Long> clickCool = new HashMap<>();
    private int talkTurn;

    KipLine(MineIsle isle, SceneBody kip) {
        this.isle = isle;
        this.kip = kip;
    }

    // ------------------------------------------------------------------ set-up

    /** Reads the track and the spots from {@code mine-scenes.kip}; false (scene off) when anything is missing. */
    boolean load() {
        ready = false;
        ConfigurationSection section = isle.plugin().getConfig().getConfigurationSection("mine-scenes.kip");
        if (section == null || !section.getBoolean("enabled", true)) {
            return false;
        }
        List<double[]> main = points(section.getStringList("main"));
        List<double[]> toOre = points(section.getStringList("ore"));
        List<double[]> toSpoil = points(section.getStringList("spoil"));
        digSpot = MineWorld.point(isle.plugin(), section.getString("dig"));
        leverCell = MineWorld.point(isle.plugin(), section.getString("lever"));
        heapAt = MineWorld.point(isle.plugin(), section.getString("heap"));
        rackAt = MineWorld.point(isle.plugin(), section.getString("rack"));
        barrowAt = MineWorld.point(isle.plugin(), section.getString("barrow"));
        if (main.size() < 2 || toOre.isEmpty() || toSpoil.isEmpty() || digSpot == null || leverCell == null) {
            return false;
        }
        List<double[]> a = new ArrayList<>(main);
        a.addAll(toOre);
        List<double[]> b = new ArrayList<>(main);
        b.addAll(toSpoil);
        ore = new Track(a);
        spoil = new Track(b);
        switchAt = new Track(main).length;
        phase = Phase.DIG;
        timer = DIG_TICKS;
        at = LOAD_AT;
        route = null;
        helper = null;
        ready = ore.length > LOAD_AT + 4 && spoil.length > LOAD_AT + 4 && switchAt > LOAD_AT + 1;
        return ready;
    }

    private static List<double[]> points(List<String> raw) {
        List<double[]> out = new ArrayList<>();
        for (String line : raw) {
            double[] v = MineText.numbers(line, 3);
            if (v != null) {
                out.add(v);
            }
        }
        return out;
    }

    /** Kip's spot at the face, or null while the line is off (then he isn't put up at all). */
    Location home() {
        return !ready || digSpot == null ? null : digSpot.clone();
    }

    /** Where to look from far away (compass, "is anybody near"). */
    Location middle() {
        if (!ready) {
            return null;
        }
        double[] p = ore.point(switchAt);
        return new Location(digSpot.getWorld(), p[0], p[1], p[2]);
    }

    private Track track() {
        return route != null ? route : (toBin ? ore : spoil);
    }

    private double end() {
        return track().length - 0.5;
    }

    private Location place(double s, boolean facingOn) {
        double[] p = track().point(s);
        float yaw = (float) Math.toDegrees(Math.atan2(-p[3], p[4]));
        if (!facingOn) {
            yaw += 180f;
        }
        return new Location(digSpot.getWorld(), p[0], p[1], p[2], yaw, 0f);
    }

    // ------------------------------------------------------------------ every tick

    void tick() {
        if (!ready) {
            return;
        }
        age++;
        if (age % 20 == 1 || tub == null) {
            if (!watched(tub == null ? SEE : SEE + 8.0)) {
                if (tub != null) {
                    removeAll();
                    reset();
                }
                return;
            }
        }
        if (tub == null || !tub.isValid()) {
            if (!spawnAll()) {
                return;
            }
        }
        if (age % 20 == 7) {
            teach();
        }
        if (rider != null && (seat == null || !seat.isValid() || seat.getPassengers().isEmpty())) {
            dropRider();
        }
        switch (phase) {
            case DIG -> dig();
            case WALK_UP, WALK_DOWN, POINTS_GO, POINTS_BACK -> walk();
            case LOAD -> loadUp();
            case PUSH -> roll(PUSH, true);
            case TIP -> tip();
            case PULL -> roll(-PULL, false);
        }
    }

    private boolean watched(double see) {
        Location middle = middle();
        if (middle == null || !middle.isChunkLoaded()) {
            return false;
        }
        for (Player player : middle.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(middle) <= see * see) {
                return true;
            }
        }
        return false;
    }

    private void reset() {
        phase = Phase.DIG;
        timer = DIG_TICKS;
        at = LOAD_AT;
        route = null;
        loaded = false;
        helper = null;
        fare = false;
        kip.move(digSpot, false);
    }

    private List<Player> near(Location spot, double reach) {
        List<Player> out = new ArrayList<>();
        if (spot == null || spot.getWorld() == null) {
            return out;
        }
        for (Player player : spot.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(spot) <= reach * reach) {
                out.add(player);
            }
        }
        return out;
    }

    private void dig() {
        if (timer == DIG_TICKS) {
            kip.hand(new ItemStack(Material.IRON_PICKAXE));
            kip.move(digSpot, false);
            kip.rebadge();
        }
        boolean swing = timer % 16 == 0;
        if (swing) {
            kip.swing();
            World world = digSpot.getWorld();
            Location face = digSpot.clone().add(digSpot.getDirection().multiply(0.55)).add(0, 1.3, 0);
            world.playSound(face, Sound.BLOCK_STONE_HIT, SoundCategory.BLOCKS, 0.7f, 0.75f + (timer % 3) * 0.1f);
            de.aetherion.core.api.Vfx.puff(face, Particle.BLOCK, 12, 0.2, Material.STONE.createBlockData());
        }
        if (--timer <= 0) {
            kip.hand(new ItemStack(Material.AIR));
            Location up = place(LOAD_AT - GAP, true);
            startWalk(Phase.WALK_UP, digSpot, up);
        }
    }

    private void startWalk(Phase next, Location from, Location to) {
        phase = next;
        walkFrom = from.clone();
        walkTo = to.clone();
        walkTotal = Math.max(6, (int) Math.ceil(from.distance(to) / WALK));
        walkTicks = 0;
        float yaw = (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
        walkFrom.setYaw(yaw);
    }

    /** Kip on foot between the face, the tub and the lever: a straight walk, stepping onto the higher floor. */
    private void walk() {
        walkTicks++;
        double k = Math.min(1.0, walkTicks / (double) walkTotal);
        double x = walkFrom.getX() + (walkTo.getX() - walkFrom.getX()) * k;
        double z = walkFrom.getZ() + (walkTo.getZ() - walkFrom.getZ()) * k;
        // on the higher floor wherever there is one underfoot (the trench at the face is a step down)
        double hi = Math.max(walkFrom.getY(), walkTo.getY());
        double lo = Math.min(walkFrom.getY(), walkTo.getY());
        double y = hi == lo || digSpot.getWorld().getBlockAt((int) Math.floor(x), (int) Math.floor(hi) - 1,
                (int) Math.floor(z)).getType().isSolid() ? hi : lo;
        if (age % 2 == 0 || k >= 1.0) {
            Location step = new Location(digSpot.getWorld(), x, y, z, walkFrom.getYaw(), 0f);
            kip.move(step, false);
            kip.rebadge();
        }
        if (k < 1.0) {
            return;
        }
        switch (phase) {
            case WALK_UP -> {
                phase = Phase.LOAD;
                timer = rider != null ? BOARD_TICKS : LOAD_TICKS;
                kip.move(place(at - GAP, true), false);
            }
            case POINTS_GO -> {
                // a heave on the lever, and back
                Location facing = walkTo.clone();
                facing.setYaw((float) Math.toDegrees(Math.atan2(-(leverCell.getX() + 0.5 - walkTo.getX()),
                        leverCell.getZ() + 0.5 - walkTo.getZ())));
                kip.move(facing, true);
                if (toBin != oreCargo) {
                    // somebody may have put them right while he walked over
                    throwPoints(null);
                }
                startWalk(Phase.POINTS_BACK, facing, place(at - GAP, true));
            }
            case POINTS_BACK -> {
                kip.move(place(at - GAP, true), false);
                phase = Phase.PUSH;
            }
            case WALK_DOWN -> {
                phase = Phase.DIG;
                timer = DIG_TICKS;
            }
            default -> {
            }
        }
    }

    private void loadUp() {
        if (rider != null) {
            // a rider instead of a load: a breath to settle, then off
            if (--timer <= 0) {
                phase = Phase.PUSH;
            }
            return;
        }
        if (timer % 20 == 0) {
            kip.move(place(at - GAP, true), true);
            Location in = tub.getLocation().add(0, 0.9, 0);
            tub.getWorld().playSound(in, Sound.BLOCK_GRAVEL_PLACE, SoundCategory.BLOCKS, 0.6f, 0.7f);
            de.aetherion.core.api.Vfx.puff(in, Particle.BLOCK, 8, 0.25,
                    (oreCargo ? Material.COAL_ORE : Material.COBBLESTONE).createBlockData());
        }
        if (timer == LOAD_TICKS - 30) {
            oreCargo = ThreadLocalRandom.current().nextDouble() < 0.6;
            showLoad(true);
            helper = null;
            groaned = false;
            chatted = false;
            List<Player> hear = near(tub.getLocation(), 18.0);
            if (oreCargo) {
                de.aetherion.core.api.Vfx.spark(tub.getLocation().add(0, 1.15, 0), de.aetherion.core.api.Vfx.GOLD, 0.7);
                if (ThreadLocalRandom.current().nextBoolean()) {
                    kip.bark(hear, "Ore in this one! Points to the bin!", "Da ist Erz drin! Weiche auf den Bunker!");
                } else {
                    kip.bark(hear, "Iron's winking at me — bin, please!", "Da blitzt Eisen — Bunker, bitte!");
                }
            } else if (ThreadLocalRandom.current().nextBoolean()) {
                kip.bark(hear, "Just rubble. Points to the heap!", "Nur Schutt. Weiche auf die Halde!");
            } else {
                kip.bark(hear, "Rock and more rock. Heap!", "Stein und noch mehr Stein. Halde!");
            }
        }
        if (--timer <= 0) {
            boolean right = toBin == oreCargo;
            Location leverMid = leverCell.clone().add(0.5, 0, 0.5);
            if (!right && near(leverMid, LEVER_NEAR).isEmpty()) {
                // nobody on the points and they're wrong: he goes and throws them himself
                kip.bark(near(tub.getLocation(), 24.0), "Nobody on the points? Fine, I'll do it.",
                        "Keiner an der Weiche? Gut, mach ich's selbst.");
                Location beside = besideLever();
                startWalk(Phase.POINTS_GO, place(at - GAP, true), beside);
                return;
            }
            phase = Phase.PUSH;
        }
    }

    /** The spot on the track side of the lever where Kip stands to throw it. */
    private Location besideLever() {
        double[] p = ore.point(switchAt - 1.0);
        double lx = leverCell.getX() + 0.5;
        double lz = leverCell.getZ() + 0.5;
        double dx = p[0] - lx;
        double dz = p[2] - lz;
        double d = Math.max(0.01, Math.hypot(dx, dz));
        return new Location(digSpot.getWorld(), lx + dx / d * 0.95, leverCell.getY(), lz + dz / d * 0.95, 0f, 0f);
    }

    /** Moves the tub {@code speed} blocks along the track (back when negative), Kip behind it or ahead pulling. */
    private void roll(double speed, boolean out) {
        double before = at;
        if (blocked(out)) {
            return;
        }
        double next = Math.max(LOAD_AT, Math.min(end(), at + speed));
        if (out && route == null && before < switchAt && next >= switchAt) {
            passSwitch();
        }
        at = next;
        if (age % 2 == 0) {
            moveTub();
            kip.move(place(at - GAP, out), false);
            kip.rebadge();
        }
        if ((int) before != (int) at) {
            tub.getWorld().playSound(tub.getLocation(), Sound.BLOCK_CHAIN_STEP, SoundCategory.BLOCKS, 0.35f,
                    out ? 0.7f : 0.9f);
        }
        if (out && !chatted && at > LOAD_AT + 2.0 && at < switchAt) {
            chatted = true;
            if (ThreadLocalRandom.current().nextInt(3) == 0) {
                List<Player> hear = near(tub.getLocation(), 10.0);
                if (ThreadLocalRandom.current().nextBoolean()) {
                    kip.bark(hear, "Come on, Grumble. Nearly there.", "Komm schon, Grumble. Gleich geschafft.");
                } else {
                    kip.bark(hear, "Who's a good cart? You are.", "Wer ist eine brave Lore? Du.");
                }
            }
        }
        if (out && at >= end()) {
            phase = Phase.TIP;
            timer = TIP_TICKS;
            moveTub();
            kip.move(place(at - GAP, true), true);
            tub.getWorld().playSound(tub.getLocation(), Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 0.8f, 0.6f);
        } else if (!out && at <= LOAD_AT) {
            route = null;
            moveTub();
            startWalk(Phase.WALK_DOWN, place(at - GAP, false), digSpot);
        }
    }

    /** Somebody standing on the rails just ahead: she stops (and Kip says so, now and then). */
    private boolean blocked(boolean out) {
        Location ahead = place(at + (out ? 0.95 : -0.95), true);
        long now = System.currentTimeMillis();
        for (Player player : near(ahead, 0.75)) {
            if (player.getUniqueId().equals(rider) || Math.abs(player.getLocation().getY() - ahead.getY()) > 1.2) {
                continue;
            }
            Long last = railsBark.get(player.getUniqueId());
            if (last == null || now - last > 20_000L) {
                railsBark.put(player.getUniqueId(), now);
                kip.bark(List.of(player), "Oi! Mind the rails — Grumble doesn't brake!",
                        "Hey! Pass auf die Schienen auf — Grumble hat keine Bremse!");
            }
            return true;
        }
        return false;
    }

    /** Grumble rolls over the points: the lever decides where she goes; Kip says what he thinks of it. */
    private void passSwitch() {
        route = toBin ? ore : spoil;
        boolean right = toBin == oreCargo;
        tub.getWorld().playSound(tub.getLocation(), Sound.BLOCK_CHAIN_HIT, SoundCategory.BLOCKS, 0.7f, 0.8f);
        if (fare) {
            Player riding = rider == null ? null : Bukkit.getPlayer(rider);
            if (riding != null) {
                if (toBin) {
                    kip.bark(List.of(riding), "The bin it is. Hold on, {player}!", "Also in den Bunker. Festhalten, {player}!");
                } else {
                    kip.bark(List.of(riding), "The heap? Somebody on the points doesn't like you.",
                            "Auf die Halde? An der Weiche mag dich wohl einer nicht.");
                }
            }
            return;
        }
        if (right) {
            return;
        }
        Player who = helper == null ? null : Bukkit.getPlayer(helper);
        groaned = true;
        List<Player> hear = near(tub.getLocation(), 18.0);
        if (oreCargo) {
            kip.bark(hear, "Nooo — good ore on the heap! I'll fish it out later...",
                    "Neiiin — gutes Erz auf der Halde! Das fisch ich später raus...");
        } else {
            kip.bark(hear, "Rubble in the ore bin. Otto's going to love that.",
                    "Schutt im Erzbunker. Otto wird begeistert sein.");
        }
        if (who != null) {
            streak.put(who.getUniqueId(), 0);
        }
    }

    private void tip() {
        if (fare) {
            if (timer == TIP_TICKS) {
                tilt(TIP_ANGLE, 10);
            } else if (timer == TIP_TICKS - 6) {
                tipOut();
            } else if (timer == TIP_TICKS - 22) {
                tilt(0f, 10);
            }
            if (--timer <= 0) {
                fare = false;
                helper = null;
                phase = Phase.PULL;
            }
            return;
        }
        if (timer == TIP_TICKS) {
            tilt(TIP_ANGLE, 10);
        } else if (timer == TIP_TICKS - 12) {
            showLoad(false);
            Location spill = tub.getLocation().add(tub.getLocation().getDirection().multiply(0.9)).add(0, 0.6, 0);
            World world = tub.getWorld();
            BlockData crumbs = (oreCargo ? Material.COAL_ORE : Material.GRAVEL).createBlockData();
            world.playSound(spill, oreCargo ? Sound.BLOCK_STONE_BREAK : Sound.BLOCK_GRAVEL_BREAK, SoundCategory.BLOCKS, 0.9f, 0.6f);
            world.playSound(spill, Sound.BLOCK_GRAVEL_FALL, SoundCategory.BLOCKS, 0.7f, 0.7f);
            de.aetherion.core.api.Vfx.puff(spill, Particle.BLOCK, 40, 0.35, crumbs);
            de.aetherion.core.api.Vfx.mist(spill.clone().add(0, -0.3, 0), de.aetherion.core.api.Vfx.ASH, 1.1,
                    new org.bukkit.util.Vector(0, 0.4, 0), 24);
        } else if (timer == TIP_TICKS - 22) {
            tilt(0f, 10);
        }
        if (--timer <= 0) {
            if (!groaned) {
                thank();
            }
            helper = null;
            phase = Phase.PULL;
        }
    }

    // ------------------------------------------------------------------ the points

    /** The lever flips; a player who threw it is the one Kip thanks if Grumble ends up where she should. */
    void throwPoints(Player player) {
        toBin = !toBin;
        if (player != null) {
            helper = player.getUniqueId();
        }
        if (lever != null && lever.isValid()) {
            lever.setBlock(leverData());
        }
        if (sign != null && sign.isValid()) {
            sign.setItemStack(new ItemStack(toBin ? Material.RAW_IRON : Material.GRAVEL));
        }
        Location click = leverCell.clone().add(0.5, 0.5, 0.5);
        click.getWorld().playSound(click, Sound.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 0.9f, toBin ? 0.6f : 0.5f);
        click.getWorld().playSound(click, Sound.BLOCK_PISTON_CONTRACT, SoundCategory.BLOCKS, 0.35f, 1.4f);
        if (player != null) {
            MineText.bar(player, toBin
                    ? MineLesson.t(player, "§7Points: §6ore bin §8(straight on)", "§7Weiche: §6Erzbunker §8(geradeaus)")
                    : MineLesson.t(player, "§7Points: §7spoil heap §8(round the bend)", "§7Weiche: §7Halde §8(in die Kurve)"));
        }
    }

    private BlockData leverData() {
        BlockData data = Bukkit.createBlockData("minecraft:lever[face=floor,facing=east]");
        if (data instanceof Powerable power) {
            power.setPowered(!toBin);
        }
        return data;
    }

    private void thank() {
        Player who = helper == null ? null : Bukkit.getPlayer(helper);
        if (who == null || !who.isOnline() || !who.getWorld().equals(tub.getWorld())
                || who.getLocation().distanceSquared(tub.getLocation()) > 30 * 30) {
            return;
        }
        int run = streak.merge(who.getUniqueId(), 1, Integer::sum);
        MineProfiles.Profile profile = isle.profiles().of(who);
        if (profile.claimMark(MARK_POINTS)) {
            isle.profiles().markDirty();
            long pay = Math.max(0, isle.plugin().getConfig().getLong("mine-scenes.kip.thanks-coins", 25L));
            kip.say(who, "Spot on! Thanks, {player}. Here, for your trouble.",
                    "Genau richtig! Danke, {player}. Hier, für die Mühe.");
            pay(who, pay, "from Kip, for the points", "von Kip, für die Weiche");
            return;
        }
        if (run == 5 && profile.claimMark(MARK_JOB)) {
            isle.profiles().markDirty();
            long pay = Math.max(0, isle.plugin().getConfig().getLong("mine-scenes.kip.job-coins", 40L));
            kip.say(who, "Five in a row! You want a job? I can't pay you. ...Fine, here.",
                    "Fünf in Folge! Willst du 'nen Job? Bezahlen kann ich dich nicht. ...Na gut, hier.");
            pay(who, pay, "from Kip, five in a row", "von Kip, fünf in Folge");
            return;
        }
        if (run == 3) {
            kip.bark(List.of(who), "Three in a row — you've got an eye for it.", "Dreimal in Folge — du hast ein Auge dafür.");
        } else if (ThreadLocalRandom.current().nextInt(2) == 0) {
            kip.bark(List.of(who), "Spot on!", "Genau richtig!");
        } else {
            kip.bark(List.of(who), "That's the way, {player}.", "So geht das, {player}.");
        }
    }

    private void pay(Player player, long coins, String en, String de) {
        if (coins <= 0) {
            return;
        }
        MineSkills.coins(player, coins);
        MineText.bar(player, MineLesson.t(player, "§6+" + coins + " coins §7" + en, "§6+" + coins + " Münzen §7" + de));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.1f);
    }

    /** First time somebody comes near while a load is on the way: Kip tells them about the lever. */
    private void teach() {
        if (phase != Phase.LOAD && phase != Phase.PUSH || route != null) {
            return;
        }
        for (Player player : near(tub.getLocation(), 12.0)) {
            if (told.add(player.getUniqueId()) && isle.profiles().of(player).mark(MARK_POINTS) == 0) {
                kip.bark(List.of(player), "Lend a hand? Throw the points — right-click the lever by the switch.",
                        "Hilfst du mit? Stell die Weiche — Rechtsklick auf den Hebel am Gleis.");
                kip.notice(List.of(player));
                return;
            }
        }
    }

    // ------------------------------------------------------------------ the ride

    /** Grumble stands empty at the face and Kip has not started heaping her full. */
    private boolean boardable() {
        if (rider != null || loaded || route != null || at > LOAD_AT + 0.01 || tub == null || !tub.isValid()) {
            return false;
        }
        return phase == Phase.DIG || phase == Phase.WALK_UP || phase == Phase.WALK_DOWN
                || phase == Phase.LOAD && timer > LOAD_TICKS - 30;
    }

    private Location seatSpot(Location tubAt) {
        Vector back = tubAt.getDirection().setY(0);
        if (back.lengthSquared() > 1e-6) {
            back.normalize().multiply(-SEAT_BACK);
        }
        return tubAt.clone().add(back).add(0, SEAT_UP, 0);
    }

    /** The player sits in the tub; Kip leaves the face (or turns round on his way back to it) and pushes. */
    private void board(Player player) {
        Location at0 = seatSpot(place(at, true));
        ArmorStand s = at0.getWorld().spawn(at0, ArmorStand.class, e -> {
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.setInvisible(true);
            e.setMarker(true);
            e.setSmall(true);
            e.setGravity(false);
            e.setInvulnerable(true);
            e.setSilent(true);
        });
        if (!s.addPassenger(player)) {
            s.remove();
            return;
        }
        seat = s;
        rider = player.getUniqueId();
        grip(false);
        fare = true;
        helper = null;
        groaned = false;
        chatted = false;
        player.playSound(at0, Sound.BLOCK_WOOD_STEP, 0.6f, 0.8f);
        kip.bark(List.of(player), "Oi, you're not ore! ...Fine. Sit still, {player}. The points decide where you land.",
                "Hey, du bist kein Erz! ...Na gut. Sitz still, {player}. Die Weiche entscheidet, wo du landest.");
        MineText.bar(player, MineLesson.t(player, "§7Sneak to climb out", "§7Schleichen zum Aussteigen"));
        Location behind = place(LOAD_AT - GAP, true);
        switch (phase) {
            case DIG -> {
                kip.hand(new ItemStack(Material.AIR));
                startWalk(Phase.WALK_UP, digSpot, behind);
            }
            case WALK_DOWN -> {
                Location from = kip.at();
                startWalk(Phase.WALK_UP, from != null && from.getWorld() == behind.getWorld() ? from : digSpot, behind);
            }
            case LOAD -> timer = BOARD_TICKS;
            default -> {
            }
        }
    }

    /** The tub's click box: gone while somebody sits in her, so the rider's own clicks reach the points lever. */
    private void grip(boolean on) {
        if (handle != null && handle.isValid()) {
            handle.setInteractionWidth(on ? 1.1f : 0f);
            handle.setInteractionHeight(on ? 1.0f : 0f);
        }
    }

    /** The tub tips and the rider goes where a load would: a short hop forward, out of the seat. */
    private void tipOut() {
        Player who = rider == null ? null : Bukkit.getPlayer(rider);
        rider = null;
        grip(true);
        Location tubAt = tub.getLocation();
        if (seat != null) {
            seat.remove();
            seat = null;
        }
        tubAt.getWorld().playSound(tubAt, Sound.BLOCK_GRAVEL_FALL, SoundCategory.BLOCKS, 0.7f, 0.7f);
        if (who == null || !who.isOnline()) {
            return;
        }
        Vector fling = tubAt.getDirection().setY(0);
        if (fling.lengthSquared() > 1e-6) {
            fling.normalize().multiply(0.26);
        }
        fling.setY(0.3);
        Bukkit.getScheduler().runTask(isle.plugin(), () -> {
            if (who.isOnline() && !who.isInsideVehicle()) {
                who.setVelocity(fling);
            }
        });
        if (route == ore) {
            kip.bark(List.of(who), "Finest ore I've carted all week. Mind the bin!",
                    "Das feinste Erz der ganzen Woche. Pass auf den Bunker auf!");
        } else {
            kip.bark(List.of(who), "Rubble goes on the heap. Nothing personal, {player}.",
                    "Schutt kommt auf die Halde. Nichts Persönliches, {player}.");
        }
    }

    /** The rider climbed out (sneak), logged off or was taken away: Grumble goes home empty. */
    private void dropRider() {
        rider = null;
        grip(true);
        ArmorStand s = seat;
        seat = null;
        if (s != null) {
            Bukkit.getScheduler().runTask(isle.plugin(), s::remove);
        }
        switch (phase) {
            case PUSH -> {
                fare = false;
                phase = Phase.PULL;
            }
            case TIP -> {
                fare = false;
                tilt(0f, 6);
                phase = Phase.PULL;
            }
            case LOAD -> {
                fare = false;
                timer = LOAD_TICKS;
            }
            default -> fare = false;
        }
    }

    /** A player left a seat of the line (from the dismount event). */
    void leftSeat(Player player) {
        if (rider == null || !rider.equals(player.getUniqueId())) {
            return;
        }
        dropRider();
        kip.bark(List.of(player), "Had enough? She does that to people.", "Schon genug? Das macht sie mit Leuten.");
    }

    // ------------------------------------------------------------------ clicks

    /** Right-click on one of the line's interaction boxes. True when it was ours. */
    boolean click(Player player, Interaction clicked) {
        if (clicked.getScoreboardTags().contains(TAG_LEVER)) {
            long now = System.currentTimeMillis();
            Long cool = clickCool.get(player.getUniqueId());
            if (cool != null && now - cool < 350L) {
                return true;
            }
            clickCool.put(player.getUniqueId(), now);
            throwPoints(player);
            return true;
        }
        if (clicked.getScoreboardTags().contains(TAG_CART)) {
            long now = System.currentTimeMillis();
            Long cool = clickCool.get(player.getUniqueId());
            if (cool != null && now - cool < 350L) {
                return true;
            }
            clickCool.put(player.getUniqueId(), now);
            if (rider != null) {
                return true;
            }
            if (boardable() && !player.isInsideVehicle() && !player.isSneaking()
                    && player.getGameMode() != GameMode.SPECTATOR) {
                board(player);
                return true;
            }
            if (cartTurn++ % 2 == 0) {
                kip.bark(List.of(player), "That's Grumble. She's older than me and twice as stubborn.",
                        "Das ist Grumble. Älter als ich und doppelt so stur.");
            } else {
                kip.bark(List.of(player), "Want a ride? Catch her empty at the face and hop in.",
                        "Willst du mitfahren? Erwisch sie leer am Stoß und steig ein.");
            }
            return true;
        }
        return false;
    }

    /** Right-click on Kip himself. */
    void talk(Player player) {
        kip.lookAt(player);
        if (isle.profiles().of(player).mark(MARK_POINTS) == 0) {
            kip.say(player, "Lever by the switch. You throw it, I push. Ore to the bin, rubble to the heap. Deal?",
                    "Hebel an der Weiche. Du stellst, ich schieb. Erz in den Bunker, Schutt auf die Halde. Abgemacht?");
            return;
        }
        String[][] lines = {
                {"Grumble's been on this line longer than me. She knows the way. Mostly.",
                        "Grumble fährt die Strecke länger als ich. Sie kennt den Weg. Meistens."},
                {"Ore to the bin, rubble to the heap. Otto only pays for one of them.",
                        "Erz in den Bunker, Schutt auf die Halde. Otto zahlt nur für eins davon."},
                {"Hear the rock creak? Don't stand there admiring it. Run.",
                        "Hörst du den Fels knarzen? Nicht bewundern. Rennen."},
                {"Bors says I talk to the cart too much. The cart's never complained.",
                        "Bors sagt, ich red zu viel mit der Lore. Die Lore hat sich noch nie beschwert."},
                {"Deeper rock, better ore. That's what Wick says. Wick's been down there. I've been here.",
                        "Tieferer Fels, besseres Erz. Sagt Wick. Wick war da unten. Ich war hier."},
                {"Fancy a ride? Hop into Grumble while she's empty at the face. Whoever's on the points picks where you land.",
                        "Lust auf eine Fahrt? Steig in Grumble, solange sie leer am Stoß steht. Wer an der Weiche steht, bestimmt, wo du landest."}
        };
        String[] line = lines[Math.floorMod(talkTurn++, lines.length)];
        kip.say(player, line[0], line[1]);
    }

    // ------------------------------------------------------------------ the props

    private static ItemStack model(int cmd) {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static final Quaternionf FLIP = new Quaternionf().rotateY((float) Math.PI);

    /** A world prop standing on the floor at {@code (x, y, z)}, its front (+z) turned to {@code yaw}. */
    private ItemDisplay prop(int cmd, double x, double y, double z, float yaw, float scale, float lift) {
        World world = digSpot.getWorld();
        ItemDisplay d = world.spawn(new Location(world, x, y, z, yaw, 0f), ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.setItemStack(model(cmd));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setViewRange(1.3f);
            e.setShadowRadius(0f);
            e.setTransformation(new Transformation(new Vector3f(0f, lift, 0f), new Quaternionf(),
                    new Vector3f(scale, scale, scale), new Quaternionf(FLIP)));
        });
        props.add(d);
        return d;
    }

    private static float yawOf(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    private void lay(Track track, double from, double to) {
        for (double s = from; s < to; s += 1.0) {
            double[] p = track.point(s);
            prop(CMD_RAIL, p[0], p[1], p[2], yawOf(p[3], p[4]), 1f, 0.5f);
        }
    }

    private boolean spawnAll() {
        Location first = place(at, true);
        if (!first.isChunkLoaded()) {
            return false;
        }
        removeAll();
        try {
            // the track: the shared run to the switch, then each branch, a buffer at each end
            lay(ore, 0.5, switchAt);
            lay(ore, switchAt, ore.length - 0.6);
            lay(spoil, switchAt + 1.0, spoil.length - 0.6);
            for (Track t : new Track[] {ore, spoil}) {
                double[] e = t.point(t.length);
                prop(CMD_BUFFER, e[0], e[1], e[2], yawOf(e[3], e[4]), 1f, 0.5f);
            }
            double[] oe = ore.point(ore.length);
            prop(CMD_BIN, oe[0] + oe[3] * 0.55, oe[1], oe[2] + oe[4] * 0.55, yawOf(oe[3], oe[4]), 1f, 0.5f);
            if (rackAt != null) {
                prop(CMD_RACK, rackAt.getX(), rackAt.getY(), rackAt.getZ(), rackAt.getYaw(), 1f, 0.5f);
            }
            if (barrowAt != null) {
                prop(CMD_BARROW, barrowAt.getX(), barrowAt.getY(), barrowAt.getZ(), barrowAt.getYaw(), 1f, 0.5f);
            }
            heap();
            spawnLever();
            World world = digSpot.getWorld();
            tub = world.spawn(first, ItemDisplay.class, d -> dressTub(d, CMD_CART));
            load = world.spawn(first, ItemDisplay.class, d -> dressTub(d, CMD_LOAD));
            handle = world.spawn(first.clone().add(0, 0.05, 0), Interaction.class, i -> {
                i.setPersistent(false);
                i.addScoreboardTag(TAG);
                i.addScoreboardTag(TAG_CART);
                i.addScoreboardTag("NPC");
                i.setInteractionWidth(1.1f);
                i.setInteractionHeight(1.0f);
                i.setResponsive(true);
            });
        } catch (RuntimeException ex) {
            removeAll();
            return false;
        }
        boolean full = phase == Phase.PUSH || phase == Phase.POINTS_GO || phase == Phase.POINTS_BACK
                || phase == Phase.LOAD && timer <= LOAD_TICKS - 30 || phase == Phase.TIP && timer > TIP_TICKS - 12;
        showLoad(full);
        kip.turnToPlayers(false);
        return true;
    }

    /** The spoil heap past the second buffer: a mound of rubble blocks, sunk into the floor a little. */
    private void heap() {
        if (heapAt == null) {
            return;
        }
        double[][] stones = {
                {0.0, -0.35, 0.0, 1.0, 20}, {0.6, -0.45, 0.3, 0.8, 35}, {-0.55, -0.5, 0.25, 0.75, 10},
                {0.25, -0.5, -0.6, 0.8, 55}, {-0.3, -0.55, -0.45, 0.7, 70}, {0.05, 0.1, 0.05, 0.55, 15},
                {0.9, -0.6, -0.35, 0.6, 40}, {-0.9, -0.62, -0.2, 0.55, 5}
        };
        Material[] kinds = {Material.GRAVEL, Material.COBBLESTONE, Material.ANDESITE, Material.GRAVEL,
                Material.TUFF, Material.COBBLESTONE, Material.GRAVEL, Material.ANDESITE};
        World world = heapAt.getWorld();
        for (int i = 0; i < stones.length; i++) {
            double[] s = stones[i];
            float size = (float) s[3];
            Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(s[4])).rotateX((float) Math.toRadians(s[4] * 0.3));
            Vector3f half = new Vector3f(size / 2f, size / 2f, size / 2f);
            Vector3f shift = new Vector3f(half).sub(turn.transform(new Vector3f(half)))
                    .add((float) s[0] - size / 2f, (float) s[1] + 0.2f, (float) s[2] - size / 2f);
            Material kind = kinds[i];
            BlockDisplay d = world.spawn(heapAt.clone(), BlockDisplay.class, e -> {
                e.setPersistent(false);
                e.addScoreboardTag(TAG);
                e.setBlock(kind.createBlockData());
                e.setViewRange(1.0f);
                e.setTransformation(new Transformation(shift, turn, new Vector3f(size, size, size), new Quaternionf()));
            });
            props.add(d);
        }
    }

    private void spawnLever() {
        World world = leverCell.getWorld();
        Location corner = new Location(world, leverCell.getBlockX(), leverCell.getY(), leverCell.getBlockZ());
        lever = world.spawn(corner, BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.setBlock(leverData());
            e.setViewRange(0.8f);
        });
        props.add(lever);
        Location mid = corner.clone().add(0.5, 0, 0.5);
        sign = world.spawn(mid.clone().add(0, 1.05, 0), ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.setItemStack(new ItemStack(toBin ? Material.RAW_IRON : Material.GRAVEL));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(Display.Billboard.VERTICAL);
            e.setViewRange(0.5f);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.42f, 0.42f, 0.42f),
                    new Quaternionf()));
        });
        props.add(sign);
        leverHandle = world.spawn(mid, Interaction.class, i -> {
            i.setPersistent(false);
            i.addScoreboardTag(TAG);
            i.addScoreboardTag(TAG_LEVER);
            i.setInteractionWidth(0.8f);
            i.setInteractionHeight(0.9f);
            i.setResponsive(true);
        });
        props.add(leverHandle);
    }

    private Transformation pose(float angle) {
        Quaternionf tipQ = new Quaternionf().rotateX(angle);
        Vector3f moved = tipQ.transform(new Vector3f(PIVOT));
        Vector3f shift = new Vector3f(PIVOT).sub(moved).add(0f, 0.5f, 0f);
        return new Transformation(shift, tipQ, new Vector3f(1f, 1f, 1f), new Quaternionf(FLIP));
    }

    private void dressTub(ItemDisplay d, int cmd) {
        d.setPersistent(false);
        d.addScoreboardTag(TAG);
        d.setItemStack(model(cmd));
        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        d.setBillboard(Display.Billboard.FIXED);
        d.setViewRange(1.3f);
        d.setShadowRadius(0.45f);
        d.setShadowStrength(0.6f);
        d.setTeleportDuration(2);
        d.setTransformation(pose(0f));
    }

    /** Rubble in the tub: three stones, in the tub's own frame so they ride and tip with it. */
    private static final double[][] RUBBLE = {
            {-0.18, 0.78, -0.12, 0.36, 20}, {0.16, 0.8, 0.14, 0.34, 50}, {0.02, 0.95, 0.0, 0.3, 75}
    };

    private Transformation rubblePose(int i, float angle) {
        double[] r = RUBBLE[i];
        float size = (float) r[3];
        Quaternionf tipQ = new Quaternionf().rotateX(angle);
        Quaternionf own = new Quaternionf().rotateY((float) Math.toRadians(r[4]));
        Vector3f half = new Vector3f(size / 2f, size / 2f, size / 2f);
        // the stone's corner in the tub's frame, turned about its own middle
        Vector3f corner = new Vector3f(half).sub(own.transform(new Vector3f(half)))
                .add((float) r[0] - size / 2f, (float) r[1] - 0.5f - size / 2f, (float) r[2] - size / 2f);
        Vector3f moved = tipQ.transform(new Vector3f(PIVOT));
        Vector3f shift = new Vector3f(PIVOT).sub(moved).add(0f, 0.5f, 0f).add(tipQ.transform(corner));
        return new Transformation(shift, new Quaternionf(tipQ).mul(own), new Vector3f(size, size, size), new Quaternionf());
    }

    private void showLoad(boolean full) {
        loaded = full;
        if (load != null && load.isValid()) {
            load.setItemStack(full && oreCargo ? model(CMD_LOAD) : new ItemStack(Material.AIR));
        }
        rubble.forEach(Entity::remove);
        rubble.clear();
        if (full && !oreCargo && tub != null) {
            Material[] kinds = {Material.COBBLESTONE, Material.GRAVEL, Material.ANDESITE};
            for (int i = 0; i < RUBBLE.length; i++) {
                int n = i;
                rubble.add(tub.getWorld().spawn(tub.getLocation(), BlockDisplay.class, e -> {
                    e.setPersistent(false);
                    e.addScoreboardTag(TAG);
                    e.setBlock(kinds[n].createBlockData());
                    e.setViewRange(1.0f);
                    e.setTeleportDuration(2);
                    e.setTransformation(rubblePose(n, 0f));
                }));
            }
        }
    }

    private void moveTub() {
        Location to = place(at, true);
        for (Entity d : new Entity[] {tub, load}) {
            if (d != null && d.isValid()) {
                d.teleport(to);
            }
        }
        for (BlockDisplay d : rubble) {
            if (d.isValid()) {
                d.teleport(to);
            }
        }
        if (handle != null && handle.isValid()) {
            handle.teleport(to.clone().add(0, 0.05, 0));
        }
        if (seat != null && seat.isValid()) {
            seat.teleport(seatSpot(to), TeleportFlag.EntityState.RETAIN_PASSENGERS);
        }
    }

    private void tilt(float angle, int ticks) {
        for (ItemDisplay d : new ItemDisplay[] {tub, load}) {
            if (d != null && d.isValid()) {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(ticks);
                d.setTransformation(pose(angle));
            }
        }
        for (int i = 0; i < rubble.size(); i++) {
            BlockDisplay d = rubble.get(i);
            if (d.isValid()) {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(ticks);
                d.setTransformation(rubblePose(i, angle));
            }
        }
    }

    void removeAll() {
        for (Entity e : props) {
            e.remove();
        }
        props.clear();
        rubble.forEach(Entity::remove);
        rubble.clear();
        rider = null;
        fare = false;
        for (Entity e : new Entity[] {tub, load, handle, seat}) {
            if (e != null) {
                e.remove();
            }
        }
        seat = null;
        tub = null;
        load = null;
        handle = null;
        lever = null;
        sign = null;
        leverHandle = null;
    }

    /** Leftovers of a crash or a reload. */
    static void sweep(World world) {
        if (world == null) {
            return;
        }
        for (Entity entity : world.getEntities()) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
            }
        }
    }

    void forget(UUID id) {
        if (id.equals(rider)) {
            dropRider();
        }
        streak.remove(id);
        told.remove(id);
        railsBark.remove(id);
        clickCool.remove(id);
    }

    String status() {
        return "§7Kip: §f" + (ready ? phase.name().toLowerCase() + " §8s=" + MineText.num(at) + " points="
                + (toBin ? "bin" : "heap") + " props=" + props.size() + (rider != null ? " rider" : "") : "§coff (mine-scenes.kip incomplete)");
    }
}
