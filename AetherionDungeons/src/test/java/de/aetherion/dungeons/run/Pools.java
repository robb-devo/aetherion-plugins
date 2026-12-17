package de.aetherion.dungeons.run;

import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.GateSpec;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PoolReader;
import de.aetherion.dungeons.run.pool.RoomClass;
import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Side;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pools for the tests: the real ones from the jar's resources and synthetic ones in the three floors' shapes. */
final class Pools {

    private Pools() {
    }

    static FloorPool real(String folder, boolean withTemplates) {
        try {
            return PoolReader.read(PoolReader.classpath(Pools.class.getClassLoader(), "structures/" + folder),
                    withTemplates);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final Side[][] DOOR_SETS = {
            {Side.MINZ, Side.MAXX, Side.MAXZ, Side.MINX},
            {Side.MAXX, Side.MAXZ, Side.MINX},
            {Side.MINZ, Side.MAXZ},
            {Side.MINZ, Side.MAXX},
            {Side.MINZ, Side.MAXZ, Side.MINX},
    };

    private static void add(Map<String, RoomDef> rooms, String id, RoomClass cls, int size, Side[] doors,
                            boolean shrine) {
        Map<String, List<Mark>> marks = new LinkedHashMap<>();
        if (shrine) {
            marks.put("shrine", List.of(new Mark(new double[] {size / 2, 1, 4}, new boolean[] {true, true, true}, null)));
        }
        rooms.put(id, new RoomDef(id, id + ".nbt", id, cls, size, 12, 1, 3, List.of(doors), null, List.of(), null,
                marks));
    }

    /**
     * A pool in the shape DESIGN.md section 1 gives a floor: Floor 1 (7 rooms, 2 branches, 25/31/41, gap 9,
     * arena 51), Floor 2 (8, 2 branches, up to 51, gap 9, arena 71), Floor 3 (9, 3 branches, 31/41/51, gap 11,
     * arena 97).
     */
    static FloorPool synthetic(int floor) {
        Map<String, RoomDef> rooms = new LinkedHashMap<>();
        int gap = floor == 3 ? 11 : 9;
        int arena = floor == 1 ? 51 : floor == 2 ? 71 : 97;
        int[] sizes = floor == 1 ? new int[] {25, 31, 41} : floor == 2 ? new int[] {25, 31, 41, 51}
                : new int[] {31, 41, 51};
        RoomClass[] classes = floor == 3
                ? new RoomClass[] {RoomClass.SMALL, RoomClass.MEDIUM, RoomClass.LARGE}
                : new RoomClass[] {RoomClass.SMALL, RoomClass.MEDIUM, RoomClass.LARGE, RoomClass.HUGE};
        int n = 0;
        for (int c = 0; c < sizes.length; c++) {
            for (int i = 0; i < 5; i++) {
                add(rooms, "s" + floor + "_" + classes[c].name().toLowerCase() + "_" + i, classes[c], sizes[c],
                        DOOR_SETS[n++ % DOOR_SETS.length], false);
            }
        }
        add(rooms, "s" + floor + "_shrine_a", classes[0], sizes[0], DOOR_SETS[3], true);
        add(rooms, "s" + floor + "_shrine_b", classes[0], sizes[0], DOOR_SETS[1], true);
        add(rooms, "s" + floor + "_lobby", RoomClass.LOBBY, 31, new Side[] {Side.MAXX, Side.MAXZ}, false);
        add(rooms, "s" + floor + "_warden", RoomClass.WARDEN, 41, DOOR_SETS[4], false);
        add(rooms, "s" + floor + "_arena", RoomClass.BOSS, arena, DOOR_SETS[2], false);
        add(rooms, "s" + floor + "_exit", RoomClass.EXIT, 25, new Side[] {Side.MINZ}, false);
        add(rooms, "s" + floor + "_cor_a", RoomClass.CORRIDOR, gap, DOOR_SETS[2], false);
        add(rooms, "s" + floor + "_cor_b", RoomClass.CORRIDOR, gap, DOOR_SETS[2], false);
        List<List<RoomClass>> spine = new ArrayList<>();
        spine.add(List.of(classes[0], classes[1]));
        spine.add(List.of(classes[1], classes[2]));
        spine.add(List.of(classes[1], classes[2]));
        if (floor >= 2) {
            spine.add(List.of(classes[classes.length - 2], classes[classes.length - 1]));
        }
        GateSpec spec = new GateSpec(9027, 1.667f, 2.5f, 3.7f, 24);
        return new FloorPool(floor, "Synthetic " + floor, gap, "minecraft:stone", spec, spec, 600 + 120 * floor, spine,
                floor == 3 ? 3 : 2, List.of(classes[0]), rooms, Map.of());
    }
}
