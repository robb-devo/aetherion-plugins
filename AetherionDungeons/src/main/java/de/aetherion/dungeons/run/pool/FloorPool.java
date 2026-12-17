package de.aetherion.dungeons.run.pool;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A floor's pool as pool.yml (version 3) writes it: what the planner draws from and what the builder pastes. The
 * hub is a pool of one room of class HUB with its {@code gates}.
 */
public final class FloorPool {

    public static final int VERSION = 3;

    public final int floor;
    public final String name;
    public final int gap;
    /** The block state that fills a door mouth nobody uses. */
    public final String seal;
    public final GateSpec door;
    public final GateSpec gate;
    public final int parSeconds;
    /** The classes each spine room is drawn from, in order. */
    public final List<List<RoomClass>> spine;
    public final int branches;
    public final List<RoomClass> branch;
    public final Map<String, RoomDef> rooms;
    /** Hub only: the gate prop of each floor's door. */
    public final Map<Integer, GateSpec> gates;
    private final Map<RoomClass, List<RoomDef>> byClass = new EnumMap<>(RoomClass.class);

    public FloorPool(int floor, String name, int gap, String seal, GateSpec door, GateSpec gate, int parSeconds,
                     List<List<RoomClass>> spine, int branches, List<RoomClass> branch, Map<String, RoomDef> rooms,
                     Map<Integer, GateSpec> gates) {
        this.floor = floor;
        this.name = name;
        this.gap = gap;
        this.seal = seal;
        this.door = door;
        this.gate = gate;
        this.parSeconds = parSeconds;
        this.spine = List.copyOf(spine);
        this.branches = branches;
        this.branch = List.copyOf(branch);
        this.rooms = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(rooms));
        this.gates = Map.copyOf(gates);
        for (RoomDef room : this.rooms.values()) {
            byClass.computeIfAbsent(room.cls, key -> new ArrayList<>()).add(room);
        }
    }

    /** The rooms of a class, sorted by id (the planner's draws depend on the order). */
    public List<RoomDef> of(RoomClass cls) {
        return byClass.getOrDefault(cls, List.of());
    }

    public RoomDef room(String id) {
        return rooms.get(id);
    }

    public int props() {
        int total = 0;
        for (RoomDef room : rooms.values()) {
            total += room.props().size();
        }
        return total;
    }

    /**
     * What stops this pool from making a run; empty when it can. A floor needs a lobby, a Warden's hall, an
     * arena, an exit, a corridor of the gap's size and rooms for every spine class and for the branches.
     */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (gap < 3 || gap % 2 == 0) {
            out.add("gap must be odd and at least 3, is " + gap);
        }
        for (RoomClass needed : List.of(RoomClass.LOBBY, RoomClass.WARDEN, RoomClass.BOSS, RoomClass.EXIT)) {
            if (of(needed).isEmpty()) {
                out.add("no room of class " + needed);
            }
        }
        for (RoomDef arena : of(RoomClass.BOSS)) {
            boolean across = false;
            for (Side side : arena.doors) {
                across |= arena.doors.contains(side.opposite());
            }
            if (!across) {
                out.add(arena.id + ": an arena needs two doors that face each other (the exit lies straight across)");
            }
        }
        for (RoomDef corridor : of(RoomClass.CORRIDOR)) {
            if (corridor.size != gap) {
                out.add(corridor.id + ": a corridor is gap x gap (" + gap + "), is " + corridor.size);
            }
            if (!corridor.doors.contains(Side.MINZ) || !corridor.doors.contains(Side.MAXZ)) {
                out.add(corridor.id + ": a corridor runs north-south (doors MINZ and MAXZ)");
            }
        }
        for (List<RoomClass> slot : spine) {
            boolean any = false;
            for (RoomClass cls : slot) {
                any |= !of(cls).isEmpty();
            }
            if (!any) {
                out.add("no room for the spine slot " + slot);
            }
        }
        if (branches > 0) {
            boolean any = false;
            for (RoomClass cls : branch) {
                any |= !of(cls).isEmpty();
            }
            if (!any) {
                out.add("no room for the branches " + branch);
            }
        }
        for (RoomDef room : rooms.values()) {
            if (room.size % 2 == 0) {
                out.add(room.id + ": a room's side is odd, is " + room.size);
            }
            if (room.cls != RoomClass.HUB && room.doors.isEmpty()) {
                out.add(room.id + ": no doors");
            }
            Template template = room.template();
            if (template != null && (template.sizeX != room.size || template.sizeZ != room.size
                    || template.sizeY != room.height)) {
                out.add(room.id + ": the template is " + template.sizeX + "x" + template.sizeY + "x" + template.sizeZ
                        + ", the pool says " + room.size + "x" + room.height + "x" + room.size);
            }
            if (room.base < 0 || room.base >= room.height) {
                out.add(room.id + ": base " + room.base + " lies outside the template");
            }
        }
        return out;
    }
}
