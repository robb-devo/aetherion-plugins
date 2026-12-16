package de.aetherion.dungeons.run.pool;

import java.util.List;
import java.util.Map;

/**
 * One room of a floor's pool (pool.yml {@code rooms.<id>}) with what belongs to it: its props, and its template
 * once the blocks are needed. Coordinates are template-local as CONTRACTS.md writes them.
 */
public final class RoomDef {

    public final String id;
    public final String file;
    public final String title;
    public final RoomClass cls;
    public final int size;
    public final int height;
    /** Rows under the floor: the floor block row is the template's y = base. */
    public final int base;
    public final int weight;
    public final List<Side> doors;
    /** The one door a run may come in by (pool key {@code enter}); null when any door will do. */
    public final Side enter;
    /** The room casket's cell {x, z, dy}, or null. */
    public final int[] loot;
    /** Monster spots {x, z, dy}. */
    public final List<int[]> pads;
    public final String propsFile;
    public final Map<String, List<Mark>> marks;
    private List<PropRow> props = List.of();
    private Template template;

    public RoomDef(String id, String file, String title, RoomClass cls, int size, int height, int base, int weight,
                   List<Side> doors, int[] loot, List<int[]> pads, String propsFile, Map<String, List<Mark>> marks) {
        this(id, file, title, cls, size, height, base, weight, doors, null, loot, pads, propsFile, marks);
    }

    public RoomDef(String id, String file, String title, RoomClass cls, int size, int height, int base, int weight,
                   List<Side> doors, Side enter, int[] loot, List<int[]> pads, String propsFile,
                   Map<String, List<Mark>> marks) {
        this.id = id;
        this.file = file;
        this.title = title == null || title.isBlank() ? id : title;
        this.cls = cls;
        this.size = size;
        this.height = height;
        this.base = base;
        this.weight = Math.max(1, weight);
        this.doors = List.copyOf(doors);
        this.enter = enter != null && doors.contains(enter) ? enter : null;
        this.loot = loot;
        this.pads = List.copyOf(pads);
        this.propsFile = propsFile;
        this.marks = Map.copyOf(marks);
    }

    public List<Mark> marks(String name) {
        return marks.getOrDefault(name, List.of());
    }

    public Mark mark(String name) {
        List<Mark> list = marks.get(name);
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    public boolean has(String mark) {
        return !marks(mark).isEmpty();
    }

    public List<PropRow> props() {
        return props;
    }

    void props(List<PropRow> rows) {
        this.props = List.copyOf(rows);
    }

    /** The room's blocks; null while the pool was read without them (tests of the planner). */
    public Template template() {
        return template;
    }

    void template(Template template) {
        this.template = template;
    }

    /** The middle cell of a side: the door sits on it. */
    public int middle() {
        return size / 2;
    }

    /**
     * The cells of a door mouth, template-local {x, y, z} with y on the floor scale (1..4): 5 wide, 4 high, on
     * the given plane counted inward (0 = the outer cell row, 1 = the niche behind it).
     */
    public static int[][] mouth(int size, Side side, int plane) {
        int c = size / 2;
        int[][] out = new int[MOUTH_WIDTH * MOUTH_HEIGHT][];
        int n = 0;
        for (int a = c - MOUTH_WIDTH / 2; a <= c + MOUTH_WIDTH / 2; a++) {
            for (int y = 1; y <= MOUTH_HEIGHT; y++) {
                out[n++] = switch (side) {
                    case MINZ -> new int[] {a, y, plane};
                    case MAXZ -> new int[] {a, y, size - 1 - plane};
                    case MINX -> new int[] {plane, y, a};
                    case MAXX -> new int[] {size - 1 - plane, y, a};
                };
            }
        }
        return out;
    }

    public static final int MOUTH_WIDTH = 5;
    public static final int MOUTH_HEIGHT = 4;
}
