package de.aetherion.dungeons.run.plan;

import java.util.ArrayList;
import java.util.List;

/**
 * A planned run: the rooms in the order lobby, spine, Warden's hall, arena, exit, then the branches, and the links
 * between them. Deterministic for a pool and a seed.
 */
public final class RunPlan {

    public final int floor;
    public final long seed;
    public final List<PlacedRoom> rooms;
    public final List<Link> links;

    RunPlan(int floor, long seed, List<PlacedRoom> rooms, List<Link> links) {
        this.floor = floor;
        this.seed = seed;
        this.rooms = List.copyOf(rooms);
        this.links = List.copyOf(links);
    }

    public PlacedRoom first(Role role) {
        for (PlacedRoom room : rooms) {
            if (room.role == role) {
                return room;
            }
        }
        return null;
    }

    /** The links that leave a room. */
    public List<Link> from(int room) {
        List<Link> out = new ArrayList<>();
        for (Link link : links) {
            if (link.from() == room) {
                out.add(link);
            }
        }
        return out;
    }

    /** The link a room is entered through; null for the lobby. */
    public Link into(int room) {
        for (Link link : links) {
            if (link.to() == room) {
                return link;
            }
        }
        return null;
    }

    /** {minX, minZ, maxX, maxZ} of everything that is pasted. */
    public int[] bounds() {
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (PlacedRoom room : rooms) {
            box[0] = Math.min(box[0], room.minX());
            box[1] = Math.min(box[1], room.minZ());
            box[2] = Math.max(box[2], room.maxX());
            box[3] = Math.max(box[3], room.maxZ());
        }
        return box;
    }

    public String describe() {
        StringBuilder out = new StringBuilder("floor " + floor + " seed " + seed);
        for (PlacedRoom room : rooms) {
            out.append('\n').append(room).append(" doors ");
            for (var side : room.doors()) {
                PlacedRoom.Use use = room.used.get(side);
                out.append(side).append(':').append(use == null ? "shut" : use.name().toLowerCase()).append(' ');
            }
        }
        return out.toString();
    }
}
