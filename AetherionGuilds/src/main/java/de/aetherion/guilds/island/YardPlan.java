package de.aetherion.guilds.island;

import de.aetherion.guilds.logistics.Belt;
import de.aetherion.guilds.logistics.LogisticsService;
import de.aetherion.guilds.structure.PlacedStructure;
import de.aetherion.guilds.structure.PlacementService;
import de.aetherion.guilds.structure.Spot;
import de.aetherion.guilds.structure.StructureService;
import de.aetherion.guilds.structure.StructureType;
import de.aetherion.guilds.template.StateRotator;
import de.aetherion.guilds.template.Template;

import org.bukkit.HeightMap;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Where the parts of the first production line go, as a suggestion only: while the tour is at a part and the
 * owner holds it in the Build Tool, a faint frame on the ground shows a good spot (GhostView draws it). Nothing
 * is reserved or enforced; every part still builds wherever it fits.
 *
 * <p>The layout reads as one line. The Hub stands seven blocks ahead of the landing spot, facing it. The Storage
 * Hut stands beside it on the yard side (toward the starter's old hut pad, the open, flat part of every starter),
 * three free blocks off, on the same rows. The quarry stands nine belt tiles further out with its chute toward the
 * hut, on the row of the hut's green pad, so its belt runs straight. The Splitter goes on the fifth tile from the
 * hut, and the Mill two rows off the belt on the side of the hut's other row: its own belt takes that row into the
 * hut and never meets the first. The Dock stands on the Hub's other side, where the airship has open sky (it needs
 * no belt: it loads from the huts). The second quarry stands beside the first, away from the Mill.
 *
 * <p>Every spot is worked out from the parts that really stand, so a part built elsewhere moves everything after
 * it. A spot must pass the Build Tool's own placement test and keep its belts clean (no belt in the way, no run
 * through another part), and the belts it suggests are the runs the tool itself lays when the player clicks the
 * target. One plan per island, worked out again when a part comes or goes and every two seconds (belts don't
 * announce themselves).
 */
public final class YardPlan {

    /** A plan is worked out again after this long even without a change. */
    private static final long TTL_MS = 2000L;
    /** The Hub's lectern this many blocks ahead of the landing spot, else a little nearer or farther... */
    private static final int[] HUB_AHEAD = {7, 6, 8};
    /** ...and then shifted toward the yard or away from it. */
    private static final int[] HUB_ACROSS = {0, 1, -1, 2, -2};
    /** Free cells between the Hub and the hut (and between the Hub and the Dock). */
    private static final int[] GAPS = {3, 4, 2};
    /** The hut's rows against the Hub's: the same, else one back (away from the landing spot) or forward. */
    private static final int[] HUT_SHIFTS = {0, -1, 1};
    /** Belt tiles from the quarry's chute to the hut. */
    private static final int[] LANES = {9, 8, 10, 7, 11, 6, 12};
    /** The Splitter's tile, counted from the hut. */
    private static final int[] SPLIT_TILES = {5, 4, 6};
    /** The Dock's rows against the Hub's (negative: away from the landing spot). */
    private static final int[] DOCK_SHIFTS = {0, -1, 1, -2, 2};
    /** The second quarry's rows against the first's, counted away from the Mill. */
    private static final int[] SECOND_SHIFTS = {2, 3, -2, -3};
    /**
     * The airship always comes in along world x and its keel hovers 6.5 above the deck: nothing in this box round
     * the Dock may reach seven blocks over the ground.
     */
    private static final double SKY_X = 5.0;
    private static final double SKY_Z = 2.5;
    private static final int SKY_CLEAR = 7;
    /** A belt followed this far without reaching the hut isn't the line. */
    private static final int MAX_TRACE = 64;

    private final JavaPlugin plugin;
    private final HostService hosts;
    private final StructureService structures;
    private final LogisticsService logistics;
    private final PlacementService placement;
    private final IslandGuide guide;
    private final Map<String, Plan> plans = new HashMap<>();

    public YardPlan(JavaPlugin plugin, HostService hosts, StructureService structures, LogisticsService logistics,
                    PlacementService placement, IslandGuide guide) {
        this.plugin = plugin;
        this.hosts = hosts;
        this.structures = structures;
        this.logistics = logistics;
        this.placement = placement;
        this.guide = guide;
    }

    /**
     * The suggested spot for the part the player holds in the Build Tool, or null. Only for the owner on their own
     * island, while the tour is at that part and it isn't built yet: a frame for the Hub, the hut, the quarry (and
     * the second one), the Mill, the Splitter's tile and the Dock; with the Belt in hand, the run the belt step
     * asks for, exactly as the tool would lay it.
     */
    public Spot spot(Player player, PlacementService.Part part) {
        if (player == null || part == null || !enabled() || !guide.available()) {
            return null;
        }
        IslandHost host = hosts.at(player.getLocation());
        if (host == null || host.isGuild() || !host.id().equals(player.getUniqueId())) {
            return null;
        }
        IslandGuide.Step step = guide.step(player.getUniqueId());
        Function<Plan, Spot> slot = switch (part) {
            case HUB -> step == IslandGuide.Step.HUB && structures.hub(host) == null ? plan -> plan.hub : null;
            case STORAGE_HUT -> step == IslandGuide.Step.HUT && structures.count(host, StructureType.STORAGE_HUT) == 0
                    ? plan -> plan.hut : null;
            case QUARRY -> step == IslandGuide.Step.QUARRY && structures.count(host, StructureType.QUARRY_HOUSING) == 0
                    && hosts.minions(host).isEmpty() ? plan -> plan.quarry
                    : step == IslandGuide.Step.CRAFT && hosts.minions(host).size() < 2 ? plan -> plan.quarry2 : null;
            case MILL -> step == IslandGuide.Step.MILL && structures.count(host, StructureType.MILL) == 0
                    ? plan -> plan.mill : null;
            // a Splitter that stands beside the belt is picked up first (the tour and the board say so): no frame then
            case SPLITTER -> step == IslandGuide.Step.SPLIT && structures.count(host, StructureType.SPLITTER) == 0
                    ? plan -> plan.splitter : null;
            case DOCK -> step == IslandGuide.Step.DOCK && structures.unlocked(host, StructureType.DOCK)
                    && structures.count(host, StructureType.DOCK) == 0 ? plan -> plan.dock : null;
            case BELT -> step == IslandGuide.Step.BELT ? plan -> plan.belt
                    : step == IslandGuide.Step.FEED ? plan -> plan.feed
                    : step == IslandGuide.Step.OUTPUT ? plan -> plan.output : null;
            default -> null;
        };
        if (slot == null) {
            return null;
        }
        Plan plan = plan(host);
        return plan == null ? null : slot.apply(plan);
    }

    /** A part on this island came, went or changed: its plan is worked out again the next time it's asked. */
    public void invalidate(IslandHost host) {
        if (host != null) {
            plans.remove(host.key());
        }
    }

    /** The switch for the whole feature ({@code guide.suggest-spots}, on unless the config says otherwise). */
    private boolean enabled() {
        return plugin.getConfig().getBoolean("guide.suggest-spots", true);
    }

    /** The island's plan: the cached one while it is fresh, else worked out again from the island as it stands. */
    private Plan plan(IslandHost host) {
        long now = System.currentTimeMillis();
        Plan plan = plans.get(host.key());
        if (plan != null && now - plan.at < TTL_MS) {
            return plan;
        }
        World world = hosts.world(host);
        StarterLayout starter = hosts.starter(host);
        if (world == null || starter == null || !starter.personal()) {
            return null;
        }
        int ox = hosts.originX(host);
        int oz = hosts.originZ(host);
        plan = compute(new Live(host, world), ox + starter.spawnX(), oz + starter.spawnZ(), starter.yaw(),
                ox + starter.hutPadX(), oz + starter.hutPadZ(), HostService.SURFACE_Y, now);
        plans.values().removeIf(old -> now - old.at >= TTL_MS);
        plans.put(host.key(), plan);
        return plan;
    }

    // ------------------------------------------------------------------------------------------------
    // the layout (no Bukkit state in here: everything about the island comes through the Site)
    // ------------------------------------------------------------------------------------------------

    /**
     * Works out every suggestion for one island. {@code spawn} is the landing spot and {@code yaw} the way it
     * faces, {@code pad} the starter's old hut pad (all world coordinates), {@code ground} the yard's ground block.
     */
    static Plan compute(Site site, int spawnX, int spawnZ, float yaw, int padX, int padZ, int ground, long now) {
        Plan plan = new Plan(now);
        Template hubShape = site.shape(StructureType.WORKSHOP);
        Template hutShape = site.shape(StructureType.STORAGE_HUT);
        Template quarryShape = site.shape(StructureType.QUARRY_HOUSING);
        Template millShape = site.shape(StructureType.MILL);
        Template dockShape = site.shape(StructureType.DOCK);
        if (hubShape == null || hutShape == null || quarryShape == null || millShape == null || dockShape == null
                || StructureService.portLocal(quarryShape) == null || StructureService.portLocal(millShape) == null) {
            return plan;
        }
        Taken taken = new Taken();
        // the yard's front is the way the Hub faces: back toward the landing spot while there is none
        BlockFace facing = StateRotator.facingOfYaw(yaw);
        Built hub = site.hub();
        int[] front = hub != null ? StateRotator.rotateXZ(0, 1, hub.rot())
                : new int[]{-facing.getModX(), -facing.getModZ()};
        Yard yard = new Yard(-front[1], front[0], front[0], front[1]);
        if (yard.side(padX - spawnX, padZ - spawnZ) < 0) {
            yard = yard.mirror();
        }
        Spot.Area hubArea;
        if (hub != null) {
            hubArea = hub.area();
        } else {
            plan.hub = hubSlot(site, hubShape, yard, spawnX, spawnZ, facing, ground);
            if (plan.hub == null) {
                return plan; // nowhere for a Hub: nothing else lines up
            }
            hubArea = plan.hub.area();
            taken.add(hubArea);
        }
        Built hut = site.hut();
        Spot.Area hutArea = null;
        int hutY = ground;
        if (hut != null) {
            hutArea = hut.area();
            hutY = hut.y();
        } else {
            plan.hut = hutSlot(site, hutShape, yard, hubArea, ground, taken);
            if (plan.hut != null) {
                hutArea = plan.hut.area();
                taken.add(hutArea);
            }
        }
        if (hutArea != null && yard.side2(hutArea) < yard.side2(hubArea)) {
            yard = yard.mirror(); // the line grows away from the Hub, on whichever side the hut stands
        }

        // the first quarry and the main belt
        Built quarry = site.quarry();
        Spot.Area quarryArea = null;
        int quarryRot = 0;
        List<Tile> lane = null;
        int laneY = ground + 1;
        if (quarry != null && quarry.port() != null) {
            quarryArea = quarry.area();
            quarryRot = quarry.rot();
            laneY = quarry.port()[1];
            if (hutArea != null) {
                List<Tile> run = tiles(site.snap(quarry.port(), hutArea, hutY));
                plan.belt = runSpot(laneY - 1, run);
                lane = trace(site, quarry.port(), hutArea);
                if (lane == null) {
                    lane = run; // not laid yet: the run the tool would lay
                }
            }
        } else if (quarry == null && hutArea != null) {
            Pick pick = quarrySlot(site, quarryShape, yard, hutArea, hutY, ground, taken);
            if (pick != null) {
                plan.quarry = pick.spot();
                quarryArea = pick.spot().area();
                quarryRot = pick.spot().rot();
                lane = pick.run();
                taken.add(quarryArea);
                taken.add(lane);
            }
        }

        // the Mill and its Splitter, or the belts round the Mill that stands
        Built mill = site.mill();
        Spot.Area millArea = null;
        if (mill != null) {
            millArea = mill.area();
            if (lane != null) {
                plan.splitter = splitterSlot(site, lane, laneY, mill);
            }
            Built splitter = site.splitter();
            if (splitter != null) {
                plan.feed = feedRun(site, splitter, mill);
            }
            if (mill.port() != null && hutArea != null) {
                plan.output = runSpot(mill.port()[1] - 1, tiles(site.snap(mill.port(), hutArea, hutY)));
            }
        } else if (lane != null) {
            MillPick pick = millSlot(site, millShape, lane, laneY, hutArea, hutY, ground, taken);
            if (pick != null) {
                plan.mill = pick.mill();
                plan.splitter = pick.splitter();
                millArea = pick.mill().area();
                taken.add(millArea);
                taken.add(pick.feed());
                taken.add(pick.output());
            }
        }

        if (site.dock() == null) {
            plan.dock = dockSlot(site, dockShape, yard, hubArea, ground, taken);
            if (plan.dock != null) {
                taken.add(plan.dock.area());
            }
        }

        if (quarryArea != null && hutArea != null) {
            plan.quarry2 = secondSlot(site, quarryShape, quarryArea, quarryRot, away(yard, quarryArea, millArea, hutArea),
                    hutArea, hutY, ground, taken);
        }
        return plan;
    }

    /** The Hub: its lectern ahead of the landing spot, facing back toward it. */
    private static Spot hubSlot(Site site, Template shape, Yard yard, int spawnX, int spawnZ, BlockFace facing,
                                int ground) {
        BlockFace front = faceOf(yard.frontX(), yard.frontZ());
        int rot = LogisticsService.rotOf(front);
        // the lectern is the front row's cell at local x 0
        int[] lectern = StateRotator.rotateXZ(0, shape.maxZ(), rot);
        for (int across : HUB_ACROSS) {
            for (int ahead : HUB_AHEAD) {
                int ax = spawnX + facing.getModX() * ahead + yard.sideX() * across - lectern[0];
                int az = spawnZ + facing.getModZ() * ahead + yard.sideZ() * across - lectern[1];
                if (site.fits(shape, ax, ground, az, rot)) {
                    return new Spot(ground, area(shape, ax, az, rot), ax, az, rot, true, front, null, List.of());
                }
            }
        }
        return null;
    }

    /** The hut: on the Hub's rows, a few cells off its yard side (else its other side), with room for a belt in. */
    private static Spot hutSlot(Site site, Template shape, Yard yard, Spot.Area hub, int ground, Taken taken) {
        int rot = LogisticsService.rotOf(faceOf(yard.frontX(), yard.frontZ()));
        for (Yard side : List.of(yard, yard.mirror())) {
            int far = side.maxSide(hub);
            for (int shift : HUT_SHIFTS) {
                for (int gap : GAPS) {
                    Spot.Area area = side.area(far + gap + 1, far + gap + 2, side.minFront(hub) + shift,
                            side.maxFront(hub) + shift);
                    int[] anchor = anchor(shape, area, rot);
                    int[] pad = pad(area, side);
                    if (!taken.hits(area) && !taken.hits(pad[0], pad[1])
                            && site.fits(shape, anchor[0], ground, anchor[1], rot)
                            && site.open(pad[0], ground + 1, pad[1])) {
                        return new Spot(ground, area, anchor[0], anchor[1], rot, false, null, null, List.of());
                    }
                }
            }
        }
        return null;
    }

    /**
     * The first quarry: out in the yard with its chute toward the hut, on the row of the hut's green pad (where a
     * click on the pad lands too), so the tool's own run from the chute is one straight belt into the hut.
     */
    private static Pick quarrySlot(Site site, Template shape, Yard yard, Spot.Area hut, int hutY, int ground,
                                   Taken taken) {
        BlockFace front = faceOf(-yard.sideX(), -yard.sideZ());
        int rot = LogisticsService.rotOf(front);
        int[] local = StructureService.portLocal(shape);
        int[] port = StateRotator.rotateXZ(local[0], local[2], rot);
        int[] pad = pad(hut, yard);
        int padRow = yard.front(pad[0], pad[1]);
        int otherRow = padRow == yard.minFront(hut) ? yard.maxFront(hut) : yard.minFront(hut);
        int near = yard.maxSide(hut);
        int y = ground + local[1];
        for (int row : new int[]{padRow, otherRow}) {
            for (int length : LANES) {
                int[] at = yard.cell(near + length, row);
                int ax = at[0] - port[0];
                int az = at[1] - port[1];
                Spot.Area area = area(shape, ax, az, rot);
                if (taken.hits(area) || !site.fits(shape, ax, ground, az, rot) || turns(site, ax, ground + 1, az, rot)) {
                    continue;
                }
                List<Tile> run = tiles(site.snap(new int[]{at[0], y, at[1]}, hut, hutY));
                if (run != null && fresh(site, run, y) && !taken.hits(run)) {
                    return new Pick(new Spot(ground, area, ax, az, rot, true, front, new Spot.Cell(at[0], at[1]),
                            cells(run)), run);
                }
            }
        }
        return null;
    }

    /**
     * The Mill: two rows off the main belt beside the Splitter's tile, facing the way the goods run, on the side
     * of the hut's other row, so its own belt goes into the hut on that row. Its feed (two straight tiles from the
     * Splitter's side) and its belt to the hut must both be clean, and neither may touch another belt.
     */
    private static MillPick millSlot(Site site, Template shape, List<Tile> lane, int laneY, Spot.Area hut, int hutY,
                                     int ground, Taken taken) {
        int[] local = StructureService.portLocal(shape);
        int y = ground + local[1];
        for (int mirror = 1; mirror >= -1; mirror -= 2) {
            for (int back : SPLIT_TILES) {
                int i = lane.size() - back;
                if (i < 0) {
                    continue;
                }
                Tile tile = lane.get(i);
                int[] toward = towardHut(tile, hut);
                int dx = toward[0] * mirror;
                int dz = toward[1] * mirror;
                int rot = LogisticsService.rotOf(tile.dir());
                // the Splitter's column and the next one toward the hut, two cells off the belt
                Spot.Area area = span(tile.x() + 3 * dx, tile.z() + 3 * dz,
                        tile.x() + tile.dir().getModX() + 4 * dx, tile.z() + tile.dir().getModZ() + 4 * dz);
                int[] anchor = anchor(shape, area, rot);
                if (taken.hits(area) || !site.fits(shape, anchor[0], ground, anchor[1], rot)) {
                    continue;
                }
                BlockFace side = faceOf(dx, dz);
                List<Tile> feed = List.of(new Tile(tile.x() + dx, tile.z() + dz, side),
                        new Tile(tile.x() + 2 * dx, tile.z() + 2 * dz, side));
                if (taken.hits(feed) || !open(site, feed, laneY)) {
                    continue;
                }
                int[] p = StateRotator.rotateXZ(local[0], local[2], rot);
                int px = anchor[0] + p[0];
                int pz = anchor[1] + p[1];
                List<Tile> out = tiles(site.snap(new int[]{px, y, pz}, hut, hutY));
                Taken own = new Taken();
                own.add(area);
                own.add(feed);
                own.add(List.of(tile));
                if (out == null || !fresh(site, out, y) || taken.hits(out) || own.hits(out)) {
                    continue;
                }
                Spot millSpot = new Spot(ground, area, anchor[0], anchor[1], rot, true, tile.dir(),
                        new Spot.Cell(px, pz), List.of());
                Spot splitter = new Spot(laneY - 1, new Spot.Area(tile.x(), tile.z(), tile.x(), tile.z()), tile.x(),
                        tile.z(), rot, false, side, null, List.of());
                return new MillPick(millSpot, splitter, feed, out);
            }
        }
        return null;
    }

    /**
     * The Splitter's tile for a Mill that stands: the main belt's tile with the shortest clean run from one of its
     * sides into the Mill (nearest the quarry on a tie). The arrow points to that side.
     */
    private static Spot splitterSlot(Site site, List<Tile> lane, int laneY, Built mill) {
        Spot best = null;
        int shortest = Integer.MAX_VALUE;
        for (Tile tile : lane) {
            for (int sign = 1; sign >= -1; sign -= 2) {
                int dx = -tile.dir().getModZ() * sign;
                int dz = tile.dir().getModX() * sign;
                int sx = tile.x() + dx;
                int sz = tile.z() + dz;
                if (!site.open(sx, laneY, sz)) {
                    continue;
                }
                List<Tile> feed = tiles(site.snap(new int[]{sx, laneY, sz}, mill.area(), mill.y()));
                if (feed == null || feed.size() >= shortest || !fresh(site, feed, laneY)) {
                    continue;
                }
                shortest = feed.size();
                best = new Spot(laneY - 1, new Spot.Area(tile.x(), tile.z(), tile.x(), tile.z()), tile.x(), tile.z(),
                        LogisticsService.rotOf(tile.dir()), false, faceOf(dx, dz), null, List.of());
            }
        }
        return best;
    }

    /**
     * The feed from a Splitter in the line into the Mill: from one of its sides (the free one, or the one the
     * feed already starts on), the shortest run the tool lays, crossing no other belt.
     */
    private static Spot feedRun(Site site, Built splitter, Built mill) {
        int y = splitter.y() + 1;
        int[] front = StateRotator.rotateXZ(0, 1, splitter.rot());
        List<Tile> best = null;
        for (int sign = 1; sign >= -1; sign -= 2) {
            int dx = -front[1] * sign;
            int dz = front[0] * sign;
            int sx = splitter.area().minX() + dx;
            int sz = splitter.area().minZ() + dz;
            BlockFace laid = site.belt(sx, y, sz);
            if (laid != null ? laid != faceOf(dx, dz) : !site.open(sx, y, sz)) {
                continue;
            }
            List<Tile> run = tiles(site.snap(new int[]{sx, y, sz}, mill.area(), mill.y()));
            if (run != null && (best == null || run.size() < best.size()) && ownBelts(site, run, y)) {
                best = run;
            }
        }
        return runSpot(splitter.y(), best);
    }

    /** The Dock: on the Hub's other side, its rows near the Hub's, where nothing tall stands in the airship's way. */
    private static Spot dockSlot(Site site, Template shape, Yard yard, Spot.Area hub, int ground, Taken taken) {
        int rot = LogisticsService.rotOf(faceOf(yard.frontX(), yard.frontZ()));
        int near = yard.minSide(hub);
        for (int gap : GAPS) {
            for (int shift : DOCK_SHIFTS) {
                Spot.Area area = yard.area(near - gap - 3, near - gap - 1, yard.minFront(hub) + shift,
                        yard.maxFront(hub) + shift);
                int[] anchor = anchor(shape, area, rot);
                if (!taken.hits(area) && site.fits(shape, anchor[0], ground, anchor[1], rot)
                        && skyOpen(site, area, ground)) {
                    return new Spot(ground, area, anchor[0], anchor[1], rot, false, null, null, List.of());
                }
            }
        }
        return null;
    }

    /** The second quarry: beside the first, turned the same way, with a belt of its own into the hut. */
    private static Spot secondSlot(Site site, Template shape, Spot.Area first, int rot, int[] away, Spot.Area hut,
                                   int hutY, int ground, Taken taken) {
        int[] local = StructureService.portLocal(shape);
        int[] port = StateRotator.rotateXZ(local[0], local[2], rot);
        int[] ahead = StateRotator.rotateXZ(0, 1, rot);
        int y = ground + local[1];
        for (int rows : SECOND_SHIFTS) {
            Spot.Area area = new Spot.Area(first.minX() + away[0] * rows, first.minZ() + away[1] * rows,
                    first.maxX() + away[0] * rows, first.maxZ() + away[1] * rows);
            int[] anchor = anchor(shape, area, rot);
            if (taken.hits(area) || !site.fits(shape, anchor[0], ground, anchor[1], rot)
                    || turns(site, anchor[0], ground + 1, anchor[1], rot)) {
                continue;
            }
            int px = anchor[0] + port[0];
            int pz = anchor[1] + port[1];
            List<Tile> run = tiles(site.snap(new int[]{px, y, pz}, hut, hutY));
            if (run != null && fresh(site, run, y) && !taken.hits(run)) {
                return new Spot(ground, area, anchor[0], anchor[1], rot, true, faceOf(ahead[0], ahead[1]),
                        new Spot.Cell(px, pz), cells(run));
            }
        }
        return null;
    }

    /** Away from the Mill along the yard's front (from the hut's middle toward the quarry while there is none). */
    private static int[] away(Yard yard, Spot.Area quarry, Spot.Area mill, Spot.Area hut) {
        int from = yard.front2(mill != null ? mill : hut);
        int to = yard.front2(quarry);
        int sign = mill != null ? (from > to ? -1 : 1) : (to >= from ? 1 : -1);
        return new int[]{yard.frontX() * sign, yard.frontZ() * sign};
    }

    // ------------------------------------------------------------------------------------------------
    // small geometry
    // ------------------------------------------------------------------------------------------------

    /** Would a quarry set down here turn itself toward a belt nearby (as its housing does) instead of this way? */
    private static boolean turns(Site site, int ax, int y, int az, int rot) {
        for (int dist = 2; dist >= 1; dist--) {
            for (int k = 0; k < 4; k++) {
                int[] r = StateRotator.rotateXZ(0, dist, k);
                if (site.belt(ax + r[0], y, az + r[1]) != null) {
                    return k != (rot & 3);
                }
            }
        }
        return false;
    }

    /** Nothing in the box round the Dock reaches up into the airship's way. */
    private static boolean skyOpen(Site site, Spot.Area area, int ground) {
        double cx = (area.minX() + area.maxX() + 1) / 2.0;
        double cz = (area.minZ() + area.maxZ() + 1) / 2.0;
        for (int x = (int) Math.floor(cx - SKY_X - 1); x <= (int) Math.ceil(cx + SKY_X); x++) {
            for (int z = (int) Math.floor(cz - SKY_Z - 1); z <= (int) Math.ceil(cz + SKY_Z); z++) {
                if (Math.abs(x + 0.5 - cx) <= SKY_X && Math.abs(z + 0.5 - cz) <= SKY_Z
                        && site.top(x, z) >= ground + SKY_CLEAR) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The side of a run's tile toward the hut's middle: the side of the hut's other row when the run is on the pad's. */
    private static int[] towardHut(Tile tile, Spot.Area hut) {
        int px = -tile.dir().getModZ();
        int pz = tile.dir().getModX();
        // doubled coordinates: the hut's middle and the tile's middle stay whole numbers
        int dot = (hut.minX() + hut.maxX() + 1 - (2 * tile.x() + 1)) * px
                + (hut.minZ() + hut.maxZ() + 1 - (2 * tile.z() + 1)) * pz;
        return dot >= 0 ? new int[]{px, pz} : new int[]{-px, -pz};
    }

    /** The hut's green pad on its yard side (LogisticsService.inputSides: the lower cell of a two-wide side). */
    private static int[] pad(Spot.Area hut, Yard yard) {
        int midX = Math.floorDiv(hut.minX() + hut.maxX(), 2);
        int midZ = Math.floorDiv(hut.minZ() + hut.maxZ(), 2);
        if (yard.sideX() != 0) {
            return new int[]{yard.sideX() > 0 ? hut.maxX() + 1 : hut.minX() - 1, midZ};
        }
        return new int[]{midX, yard.sideZ() > 0 ? hut.maxZ() + 1 : hut.minZ() - 1};
    }

    /** Follows the belt from {@code start} to the hut; null when it doesn't get there. */
    private static List<Tile> trace(Site site, int[] start, Spot.Area into) {
        List<Tile> run = new ArrayList<>();
        int x = start[0];
        int z = start[2];
        while (run.size() < MAX_TRACE) {
            BlockFace dir = site.belt(x, start[1], z);
            if (dir == null) {
                return null;
            }
            run.add(new Tile(x, z, dir));
            x += dir.getModX();
            z += dir.getModZ();
            if (x >= into.minX() && x <= into.maxX() && z >= into.minZ() && z <= into.maxZ()) {
                return run;
            }
        }
        return null;
    }

    /** No tile of the run lies on a belt: it starts a line of its own and never joins another. */
    private static boolean fresh(Site site, List<Tile> run, int y) {
        for (Tile tile : run) {
            if (site.belt(tile.x(), y, tile.z()) != null) {
                return false;
            }
        }
        return true;
    }

    /** Belts on the run only where the player already laid this very run (they run the same way). */
    private static boolean ownBelts(Site site, List<Tile> run, int y) {
        for (Tile tile : run) {
            BlockFace laid = site.belt(tile.x(), y, tile.z());
            if (laid != null && laid != tile.dir()) {
                return false;
            }
        }
        return true;
    }

    /** A new belt could go on every one of these cells. */
    private static boolean open(Site site, List<Tile> cells, int y) {
        for (Tile tile : cells) {
            if (!site.open(tile.x(), y, tile.z())) {
                return false;
            }
        }
        return true;
    }

    /** A run as the tool plans it ({cell, direction} steps) as tiles; null stays null. */
    private static List<Tile> tiles(List<Object[]> plan) {
        if (plan == null) {
            return null;
        }
        List<Tile> run = new ArrayList<>(plan.size());
        for (Object[] step : plan) {
            int[] cell = (int[]) step[0];
            run.add(new Tile(cell[0], cell[2], (BlockFace) step[1]));
        }
        return run;
    }

    /**
     * A run the belt step asks for as a suggestion, or null. A single tile is only the run's start, which the Belt
     * Layer already marks orange (a chute, a Splitter's free side): there is no line to draw.
     */
    private static Spot runSpot(int y, List<Tile> run) {
        return run == null || run.size() < 2 ? null : Spot.run(y, cells(run));
    }

    /** Just the cells of a run, in the order the goods go. */
    private static List<Spot.Cell> cells(List<Tile> run) {
        List<Spot.Cell> cells = new ArrayList<>(run.size());
        for (Tile tile : run) {
            cells.add(new Spot.Cell(tile.x(), tile.z()));
        }
        return cells;
    }

    /** The footprint this shape covers with its anchor here, turned {@code rot}. */
    private static Spot.Area area(Template shape, int ax, int az, int rot) {
        int[] fp = shape.rotatedFootprint(rot);
        return new Spot.Area(ax + fp[0], az + fp[1], ax + fp[2], az + fp[3]);
    }

    /** The anchor that puts this shape, turned {@code rot}, exactly on that footprint. */
    private static int[] anchor(Template shape, Spot.Area area, int rot) {
        int[] fp = shape.rotatedFootprint(rot);
        return new int[]{area.minX() - fp[0], area.minZ() - fp[1]};
    }

    /** The footprint between two corner cells, in any order. */
    private static Spot.Area span(int x0, int z0, int x1, int z1) {
        return new Spot.Area(Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1));
    }

    /** The face a unit step along x or z points to. */
    private static BlockFace faceOf(int dx, int dz) {
        if (dx != 0) {
            return dx > 0 ? BlockFace.EAST : BlockFace.WEST;
        }
        return dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    // ------------------------------------------------------------------------------------------------
    // types
    // ------------------------------------------------------------------------------------------------

    /** The suggestions for one island at one moment; null where there's nothing to suggest. */
    static final class Plan {
        final long at;
        Spot hub;
        Spot hut;
        Spot quarry;
        Spot mill;
        Spot splitter;
        Spot dock;
        Spot quarry2;
        /**
         * The runs the belt steps ask for, from the parts that stand: quarry to hut, Splitter to Mill, Mill to hut
         * (none for a single tile).
         */
        Spot belt;
        Spot feed;
        Spot output;

        Plan(long at) {
            this.at = at;
        }
    }

    /** What the plan reads from an island. The live one asks the world and the services; nothing else changes. */
    interface Site {
        /** A part's shape (its footprint and chute). */
        Template shape(StructureType type);

        /** Would this part go down here? The Build Tool's own test: on the land, room for it, ground under it. */
        boolean fits(Template shape, int ax, int ay, int az, int rot);

        /** Could a new belt tile go on this cell? */
        boolean open(int x, int y, int z);

        /** The way the belt on this cell runs, or null when there is none. */
        BlockFace belt(int x, int y, int z);

        /** The run the Build Tool lays from {@code start} when that footprint is clicked: {cell, direction} steps. */
        List<Object[]> snap(int[] start, Spot.Area into, int groundY);

        /** The highest block over this column that an airship would hit. */
        int top(int x, int z);

        Built hub();

        Built hut();

        Built quarry();

        Built mill();

        Built splitter();

        Built dock();
    }

    /** A part that stands: its footprint, the ground under it, its turn and its belt start (null without a chute). */
    record Built(Spot.Area area, int y, int rot, int[] port) {
    }

    /** One belt tile: its cell and the way it runs. */
    private record Tile(int x, int z, BlockFace dir) {
    }

    /** A suggested quarry and the run its belt would take. */
    private record Pick(Spot spot, List<Tile> run) {
    }

    /** A suggested Mill, the Splitter's tile beside it and the two belts they need. */
    private record MillPick(Spot mill, Spot splitter, List<Tile> feed, List<Tile> output) {
    }

    /**
     * The yard's two axes: {@code side} toward the hut (the way the line grows), {@code front} the way the Hub
     * faces. Both are unit steps along x or z, so a cell is (side, front) in yard terms and back again.
     */
    private record Yard(int sideX, int sideZ, int frontX, int frontZ) {

        /** How far along the side a cell lies. */
        int side(int x, int z) {
            return x * sideX + z * sideZ;
        }

        /** How far along the front a cell lies. */
        int front(int x, int z) {
            return x * frontX + z * frontZ;
        }

        /** Twice a footprint's middle along the side (whole numbers for any footprint). */
        int side2(Spot.Area a) {
            return side(a.minX() + a.maxX() + 1, a.minZ() + a.maxZ() + 1);
        }

        /** Twice a footprint's middle along the front. */
        int front2(Spot.Area a) {
            return front(a.minX() + a.maxX() + 1, a.minZ() + a.maxZ() + 1);
        }

        /** A footprint's lowest cell along the side. */
        int minSide(Spot.Area a) {
            return Math.min(side(a.minX(), a.minZ()), side(a.maxX(), a.maxZ()));
        }

        /** A footprint's highest cell along the side. */
        int maxSide(Spot.Area a) {
            return Math.max(side(a.minX(), a.minZ()), side(a.maxX(), a.maxZ()));
        }

        /** A footprint's lowest cell along the front. */
        int minFront(Spot.Area a) {
            return Math.min(front(a.minX(), a.minZ()), front(a.maxX(), a.maxZ()));
        }

        /** A footprint's highest cell along the front. */
        int maxFront(Spot.Area a) {
            return Math.max(front(a.minX(), a.minZ()), front(a.maxX(), a.maxZ()));
        }

        /** The world cell (x, z) at these yard coordinates. */
        int[] cell(int side, int front) {
            return new int[]{side * sideX + front * frontX, side * sideZ + front * frontZ};
        }

        /** The world footprint spanned by these yard coordinates. */
        Spot.Area area(int side0, int side1, int front0, int front1) {
            int[] a = cell(side0, front0);
            int[] b = cell(side1, front1);
            return span(a[0], a[1], b[0], b[1]);
        }

        /** The same yard with the side flipped (the hut on the Hub's other side). */
        Yard mirror() {
            return new Yard(-sideX, -sideZ, frontX, frontZ);
        }
    }

    /** Cells a suggested part or belt already claims, so the next suggestion keeps clear of them. */
    private static final class Taken {
        private final Set<Long> cells = new HashSet<>();

        /** Claims every cell of a footprint. */
        void add(Spot.Area area) {
            for (int x = area.minX(); x <= area.maxX(); x++) {
                for (int z = area.minZ(); z <= area.maxZ(); z++) {
                    cells.add(key(x, z));
                }
            }
        }

        /** Claims every cell of a run. */
        void add(List<Tile> run) {
            for (Tile tile : run) {
                cells.add(key(tile.x(), tile.z()));
            }
        }

        /** Is that cell claimed already (and the same for a whole footprint or run below)? */
        boolean hits(int x, int z) {
            return cells.contains(key(x, z));
        }

        boolean hits(Spot.Area area) {
            for (int x = area.minX(); x <= area.maxX(); x++) {
                for (int z = area.minZ(); z <= area.maxZ(); z++) {
                    if (hits(x, z)) {
                        return true;
                    }
                }
            }
            return false;
        }

        boolean hits(List<Tile> run) {
            for (Tile tile : run) {
                if (hits(tile.x(), tile.z())) {
                    return true;
                }
            }
            return false;
        }

        /** One number per cell. */
        private static long key(int x, int z) {
            return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        }
    }

    /**
     * The island itself: the Build Tool's own tests, the belts and the parts that stand. It reads loaded chunks
     * only (a block read would load one on the main thread): ground in an unloaded chunk counts as blocked.
     */
    private final class Live implements Site {

        private final IslandHost host;
        private final World world;

        /** The island of {@code host} in its world. */
        Live(IslandHost host, World world) {
            this.host = host;
            this.world = world;
        }

        @Override
        public Template shape(StructureType type) {
            return structures.templates().get(type.templateId());
        }

        @Override
        public boolean fits(Template shape, int ax, int ay, int az, int rot) {
            return loaded(area(shape, ax, az, rot))
                    && structures.validate(host, shape, world, ax, ay, az, rot, logistics::isBelt).ok();
        }

        @Override
        public boolean open(int x, int y, int z) {
            return world.isChunkLoaded(x >> 4, z >> 4) && logistics.cellProblem(host, world, x, y, z, false) == null;
        }

        @Override
        public BlockFace belt(int x, int y, int z) {
            Belt belt = logistics.belt(world, x, y, z);
            return belt == null ? null : belt.dir();
        }

        @Override
        public List<Object[]> snap(int[] start, Spot.Area into, int groundY) {
            // the tool's run stays in the box from its start to the cells round the footprint
            Spot.Area box = new Spot.Area(Math.min(start[0], into.minX() - 1), Math.min(start[2], into.minZ() - 1),
                    Math.max(start[0], into.maxX() + 1), Math.max(start[2], into.maxZ() + 1));
            return loaded(box) ? placement.snapRun(host, world, start, into.minX(), into.minZ(), into.maxX(),
                    into.maxZ(), groundY) : null;
        }

        /** An unloaded column counts as blocked: the sky check never loads a chunk. */
        @Override
        public int top(int x, int z) {
            return world.isChunkLoaded(x >> 4, z >> 4) ? world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING)
                    : Integer.MAX_VALUE;
        }

        /** Is every chunk under these blocks loaded? */
        private boolean loaded(Spot.Area blocks) {
            for (int cx = blocks.minX() >> 4; cx <= blocks.maxX() >> 4; cx++) {
                for (int cz = blocks.minZ() >> 4; cz <= blocks.maxZ() >> 4; cz++) {
                    if (!world.isChunkLoaded(cx, cz)) {
                        return false;
                    }
                }
            }
            return true;
        }

        @Override
        public Built hub() {
            return built(structures.hub(host));
        }

        @Override
        public Built hut() {
            return built(first(StructureType.STORAGE_HUT, false));
        }

        @Override
        public Built quarry() {
            return built(first(StructureType.QUARRY_HOUSING, false));
        }

        @Override
        public Built mill() {
            return built(first(StructureType.MILL, true));
        }

        @Override
        public Built splitter() {
            return built(first(StructureType.SPLITTER, true));
        }

        @Override
        public Built dock() {
            return built(first(StructureType.DOCK, false));
        }

        /** The first part of that type; {@code fed}: the first one goods already reach, if any (as the tour picks). */
        private PlacedStructure first(StructureType type, boolean fed) {
            PlacedStructure first = null;
            for (PlacedStructure structure : structures.of(host)) {
                if (structure.type() != type) {
                    continue;
                }
                if (!fed || logistics.feeding(structure) > 0) {
                    return structure;
                }
                if (first == null) {
                    first = structure;
                }
            }
            return first;
        }

        /** What the plan needs to know of a part that stands. */
        private Built built(PlacedStructure structure) {
            if (structure == null) {
                return null;
            }
            return new Built(new Spot.Area(structure.minX(), structure.minZ(), structure.maxX(), structure.maxZ()),
                    structure.y(), structure.rot(), structures.outputPort(structure));
        }
    }
}
