package de.aetherion.dungeons.run.plan;

import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.RoomClass;
import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Side;
import de.aetherion.dungeons.run.pool.Turn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Lays a run out of a floor's pool. The rules are those of {@code tools/dungeon/run.py} and CONTRACTS.md:
 * lobby -> the spine classes in order -> the Warden's hall -> the arena -> the exit, each joined to the next
 * through door mouths that face each other across the fixed gap; rooms turned in quarter turns so a door meets
 * the corridor; branch rooms on spare doors of spine rooms; two cells of rock between any two templates; the exit
 * straight across the arena. On top of that at most one room with a {@code shrine} mark goes into a run, and only
 * as a branch, and a room that names {@code enter} is come into by that door alone. The same pool and seed give the same plan (it does not reproduce Python's draws).
 */
public final class RunPlanner {

    /** Cells of rock kept between two rooms. */
    public static final int MARGIN = 2;
    /** Cells kept between a room and a corridor it does not belong to. */
    public static final int CORRIDOR_MARGIN = 1;
    public static final String SHRINE = "shrine";

    private final FloorPool pool;
    private final int tries;

    public RunPlanner(FloorPool pool) {
        this(pool, 200);
    }

    public RunPlanner(FloorPool pool, int tries) {
        this.pool = pool;
        this.tries = Math.max(1, tries);
    }

    /** The plan for a seed. Throws when the pool cannot make a run at all. */
    public RunPlan plan(long seed) {
        List<String> problems = pool.problems();
        if (!problems.isEmpty()) {
            throw new IllegalStateException("the pool of floor " + pool.floor + " cannot make a run: " + problems);
        }
        for (int attempt = 0; attempt < tries; attempt++) {
            Attempt one = new Attempt(new Random(seed * 1000003L + attempt));
            RunPlan plan = one.run(seed);
            if (plan != null) {
                return plan;
            }
        }
        throw new IllegalStateException("no run for floor " + pool.floor + " and seed " + seed + " in " + tries + " tries");
    }

    private final class Attempt {
        private final Random rng;
        private final List<PlacedRoom> rooms = new ArrayList<>();
        private final List<Link> links = new ArrayList<>();
        private final Set<String> taken = new HashSet<>();
        private boolean shrine;

        Attempt(Random rng) {
            this.rng = rng;
        }

        RunPlan run(long seed) {
            RoomDef lobby = pick(List.of(RoomClass.LOBBY), 1, false);
            if (lobby == null) {
                return null;
            }
            PlacedRoom current = place(lobby, rng.nextInt(4), 0, 0, Role.LOBBY);
            List<List<RoomClass>> chain = new ArrayList<>(pool.spine);
            List<Role> roles = new ArrayList<>(Collections.nCopies(pool.spine.size(), Role.ROOM));
            chain.add(List.of(RoomClass.WARDEN));
            roles.add(Role.WARDEN);
            chain.add(List.of(RoomClass.BOSS));
            roles.add(Role.BOSS);
            chain.add(List.of(RoomClass.EXIT));
            roles.add(Role.EXIT);
            for (int step = 0; step < chain.size(); step++) {
                Role role = roles.get(step);
                RoomDef room = pick(chain.get(step), role == Role.EXIT ? 1 : 2, false);
                if (room == null) {
                    return null;
                }
                List<Side> sides = spare(current);
                Collections.shuffle(sides, rng);
                if (role == Role.EXIT) {
                    // the way out lies straight across the arena
                    Side straight = current.entry() == null ? null : current.entry().opposite();
                    if (straight == null || !sides.contains(straight)) {
                        return null;
                    }
                    sides = List.of(straight);
                }
                PlacedRoom next = null;
                for (Side side : sides) {
                    next = attach(current, side, room, role);
                    if (next != null) {
                        break;
                    }
                }
                if (next == null) {
                    return null;
                }
                current = next;
            }
            List<PlacedRoom> hosts = new ArrayList<>();
            for (PlacedRoom room : rooms) {
                if (room.role == Role.ROOM) {
                    hosts.add(room);
                }
            }
            int made = 0;
            for (int i = 0; i < pool.branches * 6 && made < pool.branches && !hosts.isEmpty(); i++) {
                PlacedRoom host = hosts.get(rng.nextInt(hosts.size()));
                List<Side> sides = spare(host);
                if (sides.isEmpty()) {
                    continue;
                }
                RoomDef room = pick(pool.branch, 1, true);
                if (room == null) {
                    break;
                }
                if (attach(host, sides.get(rng.nextInt(sides.size())), room, Role.BRANCH) != null) {
                    made++;
                }
            }
            if (made < pool.branches) {
                return null;
            }
            return new RunPlan(pool.floor, seed, rooms, links);
        }

        private List<Side> spare(PlacedRoom room) {
            List<Side> out = new ArrayList<>();
            for (Side side : room.doors()) {
                if (!room.used.containsKey(side)) {
                    out.add(side);
                }
            }
            return out;
        }

        /** A weighted draw among the rooms of these classes that are still free and have doors enough. */
        private RoomDef pick(List<RoomClass> classes, int needDoors, boolean branch) {
            List<RoomDef> candidates = new ArrayList<>();
            int total = 0;
            for (RoomClass cls : classes) {
                for (RoomDef room : pool.of(cls)) {
                    if (taken.contains(room.id) || room.doors.size() < needDoors) {
                        continue;
                    }
                    if (room.has(SHRINE) && (!branch || shrine)) {
                        continue;
                    }
                    candidates.add(room);
                    total += room.weight;
                }
            }
            if (candidates.isEmpty()) {
                return null;
            }
            int roll = rng.nextInt(total);
            for (RoomDef room : candidates) {
                roll -= room.weight;
                if (roll < 0) {
                    return room;
                }
            }
            return candidates.get(candidates.size() - 1);
        }

        private PlacedRoom place(RoomDef room, int rot, int cx, int cz, Role role) {
            PlacedRoom placed = new PlacedRoom(rooms.size(), room, rot, cx, cz, role);
            rooms.add(placed);
            taken.add(room.id);
            shrine |= room.has(SHRINE);
            return placed;
        }

        /** Puts {@code room} behind the {@code side} door of {@code prev}; null when it does not fit there. */
        private PlacedRoom attach(PlacedRoom prev, Side side, RoomDef room, Role role) {
            Side want = side.opposite();
            List<Integer> turns = new ArrayList<>();
            for (Side door : room.doors) {
                if (room.enter == null || room.enter == door) {
                    turns.add(Turn.turnsFor(door, want));
                }
            }
            Collections.shuffle(turns, rng);
            int gap = pool.gap;
            int distance = prev.half() + 1 + gap + room.size / 2;
            int cx = prev.cx + side.dx * distance;
            int cz = prev.cz + side.dz * distance;
            int reach = prev.half() + 1 + gap / 2;
            int kx = prev.cx + side.dx * reach;
            int kz = prev.cz + side.dz * reach;
            int half = room.size / 2;
            if (!free(cx - half, cz - half, cx + half, cz + half)
                    || !corridorFree(prev, kx - gap / 2, kz - gap / 2, kx + gap / 2, kz + gap / 2)) {
                return null;
            }
            int rot = turns.get(0);
            List<RoomDef> corridors = pool.of(RoomClass.CORRIDOR);
            RoomDef corridor = corridors.isEmpty() ? null : corridors.get(rng.nextInt(corridors.size()));
            PlacedRoom placed = place(room, rot, cx, cz, role);
            prev.used.put(side, role == Role.BRANCH ? PlacedRoom.Use.BRANCH : PlacedRoom.Use.OUT);
            placed.used.put(want, PlacedRoom.Use.IN);
            links.add(new Link(prev.index, side, placed.index, corridor == null ? null : corridor.id,
                    side.dx == 0 ? 0 : 1, kx, kz, gap / 2));
            return placed;
        }

        private boolean free(int minX, int minZ, int maxX, int maxZ) {
            for (PlacedRoom other : rooms) {
                if (overlap(minX, minZ, maxX, maxZ, other.minX(), other.minZ(), other.maxX(), other.maxZ(), MARGIN)) {
                    return false;
                }
            }
            for (Link link : links) {
                if (overlap(minX, minZ, maxX, maxZ, link.minX(), link.minZ(), link.maxX(), link.maxZ(),
                        CORRIDOR_MARGIN)) {
                    return false;
                }
            }
            return true;
        }

        /** The new corridor may touch the room it leaves; nothing else may lie in it. */
        private boolean corridorFree(PlacedRoom from, int minX, int minZ, int maxX, int maxZ) {
            for (PlacedRoom other : rooms) {
                if (other != from && overlap(minX, minZ, maxX, maxZ, other.minX(), other.minZ(), other.maxX(),
                        other.maxZ(), CORRIDOR_MARGIN)) {
                    return false;
                }
            }
            for (Link link : links) {
                if (overlap(minX, minZ, maxX, maxZ, link.minX(), link.minZ(), link.maxX(), link.maxZ(), 0)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** True when two boxes (inclusive cells) lie closer than {@code margin} free cells to each other. */
    public static boolean overlap(int aMinX, int aMinZ, int aMaxX, int aMaxZ, int bMinX, int bMinZ, int bMaxX,
                                  int bMaxZ, int margin) {
        return !(aMaxX + margin < bMinX || bMaxX + margin < aMinX || aMaxZ + margin < bMinZ || bMaxZ + margin < aMinZ);
    }
}
