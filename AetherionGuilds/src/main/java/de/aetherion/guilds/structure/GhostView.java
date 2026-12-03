package de.aetherion.guilds.structure;

import de.aetherion.guilds.template.StateRotator;
import de.aetherion.guilds.template.Template;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * One player's placement preview, made of BlockDisplays only that player can see (nobody else gets the
 * packets). A structure shows as a glowing hologram of its real blocks (green outline = fits, red = blocked)
 * over a tinted footprint plate; big templates fall back to an outline box. The Belt Layer shows a cursor
 * plate, the planned run as one or two flat strips, orange markers on the chutes nearby and green pads where a
 * belt may end. Every orange mark says OUT (goods come out here) and every green one IN (goods go in here), on
 * the hologram's own chute too: the two colours mean the same thing everywhere on the island. Beside a part's
 * hologram stands its {@link PartBoard}: what it does, what goes in and out, what it costs. On the island tour a
 * faint frame on the ground can suggest where the part in hand goes ({@link #suggest}); it has displays of its own
 * that only {@link #clear()} and {@link #clearSuggest()} take down, so it stays while the hologram comes and goes.
 *
 * <p>Nothing is saved: the displays are non-persistent and die with the session.
 */
final class GhostView {

    static final String TAG = "aeg_ghost";
    private static final int MAX_CELLS = 220;
    private static final float INSET = 0.04f;
    static final Color OK = Color.fromRGB(90, 230, 120);
    static final Color BAD = Color.fromRGB(240, 70, 70);
    static final Color PORT = Color.fromRGB(255, 160, 40);

    private final Plugin plugin;
    private final Player viewer;

    // structure hologram
    private Template shown;
    /** The quarry the hologram shows (its trade picks the yard, its level the look), or null. */
    private de.aetherion.guilds.model.QuarryType quarry;
    private int quarryLevel = 1;
    private World world;
    private int ax;
    private int ay;
    private int az;
    private int rot = -1;
    private Boolean ok;
    private boolean boxMode;
    private final List<BlockDisplay> blocks = new ArrayList<>();
    private final List<int[]> cells = new ArrayList<>();
    private BlockDisplay plate;
    private BlockDisplay port;
    /** "OUT" over the hologram's chute. */
    private TextDisplay portLabel;
    private int[] portCell;
    /** Green "IN" pads beside the hologram: where a belt may end at the piece once it stands. */
    private final List<BlockDisplay> ownInputs = new ArrayList<>();
    private final List<TextDisplay> ownInputLabels = new ArrayList<>();

    // belt preview
    private final List<BlockDisplay> legs = new ArrayList<>();
    private BlockDisplay cursor;
    private final List<BlockDisplay> chutes = new ArrayList<>();
    private final List<BlockDisplay> inputs = new ArrayList<>();
    private final List<TextDisplay> chuteLabels = new ArrayList<>();
    private final List<TextDisplay> inputLabels = new ArrayList<>();

    GhostView(Plugin plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    // ------------------------------------------------------------------------------------------------
    // structures
    // ------------------------------------------------------------------------------------------------

    /** Which quarry the next hologram draws; a different one rebuilds it. */
    void quarry(de.aetherion.guilds.model.QuarryType type, int level) {
        if (type != quarry || level != quarryLevel) {
            quarry = type;
            quarryLevel = level;
            clearStructure();
        }
    }

    void structure(Template template, World in, int x, int y, int z, int rotation, boolean fits, int[] portLocal) {
        clearBelts();
        clearMark();
        if (template != shown || in != world || plate == null || !plate.isValid()) {
            clearStructure();
            build(template, in, x, y, z, rotation, fits, portLocal);
            return;
        }
        if (rotation != rot) {
            if (boxMode) {
                clearStructure();
                build(template, in, x, y, z, rotation, fits, portLocal);
                return;
            }
            reorient(rotation, portLocal);
        }
        if (x != ax || y != ay || z != az) {
            ax = x;
            ay = y;
            az = z;
            Location at = new Location(world, ax, ay, az);
            for (BlockDisplay display : blocks) {
                display.teleport(at);
            }
            plate.teleport(at);
            if (port != null) {
                port.teleport(at);
            }
            placePortLabel();
        }
        if (ok == null || ok != fits) {
            ok = fits;
            Color glow = fits ? OK : BAD;
            for (BlockDisplay display : blocks) {
                display.setGlowColorOverride(glow);
            }
            plate.setBlock(plateBlock(fits));
            plate.setGlowColorOverride(glow);
        }
    }

    private void build(Template template, World in, int x, int y, int z, int rotation, boolean fits, int[] portLocal) {
        shown = template;
        world = in;
        ax = x;
        ay = y;
        az = z;
        rot = rotation;
        ok = fits;
        Location at = new Location(world, ax, ay, az);
        Color glow = fits ? OK : BAD;
        StructureType propType = Props.typeOf(template.id());
        List<int[]> ghost = propType != null ? null : template.ghostCells(MAX_CELLS);
        boxMode = ghost == null;
        if (propType != null) {
            // the prop itself, as a hologram: what you see is what stands there after the click
            for (de.aetherion.guilds.logistics.PropBodies.Part part
                    : de.aetherion.guilds.logistics.PropBodies.body(propType,
                    propType == StructureType.QUARRY_HOUSING ? quarryLevel : 1, template.id(),
                    propType == StructureType.QUARRY_HOUSING ? quarry : null)) {
                if (part.item() != null && !part.item().getType().isBlock()) {
                    continue; // a hung tool, a clock, a paper: too small to matter in the hologram
                }
                de.aetherion.guilds.logistics.PropBodies.Part solid = part.item() == null ? part
                        : new de.aetherion.guilds.logistics.PropBodies.Part(part.role(),
                        part.item().getType().createBlockData(), null, part.pivot(), part.size(), part.own(), false);
                blocks.add(spawn(at, solid.block(),
                        de.aetherion.guilds.logistics.PropBodies.transform(solid, rotation, null, 0f, 0f), glow));
            }
        } else if (!boxMode) {
            for (int[] cell : ghost) {
                BlockData data = ghostBlock(template.stateAtLocal(cell[0], cell[1], cell[2]), rotation);
                if (data == null) {
                    continue;
                }
                blocks.add(spawn(at, data, cellTransform(cell, rotation), glow));
                cells.add(cell);
            }
        } else {
            int[] fp = template.rotatedFootprint(rotation);
            float x1 = fp[0];
            float z1 = fp[1];
            float x2 = fp[2] + 1f;
            float z2 = fp[3] + 1f;
            float h = Math.max(2, Math.min(16, template.maxY()));
            float t = 0.08f;
            BlockData edge = Material.WHITE_STAINED_GLASS.createBlockData();
            float[][] posts = {{x1, z1}, {x2 - t, z1}, {x1, z2 - t}, {x2 - t, z2 - t}};
            for (float[] p : posts) {
                blocks.add(spawn(at, edge, box(p[0], 1f, p[1], t, h, t), glow));
            }
            blocks.add(spawn(at, edge, box(x1, 1f + h, z1, x2 - x1, t, t), glow));
            blocks.add(spawn(at, edge, box(x1, 1f + h, z2 - t, x2 - x1, t, t), glow));
            blocks.add(spawn(at, edge, box(x1, 1f + h, z1, t, t, z2 - z1), glow));
            blocks.add(spawn(at, edge, box(x2 - t, 1f + h, z1, t, t, z2 - z1), glow));
        }
        plate = spawn(at, plateBlock(fits), plateTransform(template, rotation), glow);
        port = portLocal == null ? null : spawn(at, Material.ORANGE_STAINED_GLASS.createBlockData(),
                portTransform(portLocal, rotation), PORT);
        portCell = portLocal == null ? null : portLocal.clone();
        if (portCell != null) {
            portLabel = spawnText(at, OUT);
            placePortLabel();
        }
    }

    /**
     * Green pads beside the hologram where goods go IN, so a machine shows both ends before it is set
     * ({x, y, z} world cells; an empty list takes them away).
     */
    void ownInputs(World in, List<int[]> cells) {
        markers(ownInputs, in, cells, Material.LIME_STAINED_GLASS, OK, 0.36f);
        labels(ownInputLabels, in, cells, IN, 0.5);
    }

    /** The label stands over the hologram's chute, wherever the hologram is and however it is turned. */
    private void placePortLabel() {
        if (portLabel == null || !portLabel.isValid() || portCell == null || world == null) {
            return;
        }
        int[] r = StateRotator.rotateXZ(portCell[0], portCell[2], rot);
        portLabel.teleport(new Location(world, ax + r[0] + 0.5, ay + portCell[1] + 0.62, az + r[1] + 0.5));
    }

    private void reorient(int rotation, int[] portLocal) {
        rot = rotation;
        for (int i = 0; i < blocks.size() && i < cells.size(); i++) {
            int[] cell = cells.get(i);
            BlockData data = ghostBlock(shown.stateAtLocal(cell[0], cell[1], cell[2]), rotation);
            BlockDisplay display = blocks.get(i);
            if (data != null) {
                display.setBlock(data);
            }
            display.setTransformation(cellTransform(cell, rotation));
        }
        plate.setTransformation(plateTransform(shown, rotation));
        if (port != null && portLocal != null) {
            port.setTransformation(portTransform(portLocal, rotation));
            portCell = portLocal.clone();
            placePortLabel();
        }
    }

    private static Transformation cellTransform(int[] cell, int rotation) {
        int[] r = StateRotator.rotateXZ(cell[0], cell[2], rotation);
        float s = 1f - 2f * INSET;
        return box(r[0] + INSET, cell[1] + INSET, r[1] + INSET, s, s, s);
    }

    private static Transformation plateTransform(Template template, int rotation) {
        int[] fp = template.rotatedFootprint(rotation);
        return box(fp[0] + 0.02f, 1.01f, fp[1] + 0.02f, fp[2] - fp[0] + 0.96f, 0.03f, fp[3] - fp[1] + 0.96f);
    }

    private static Transformation portTransform(int[] portLocal, int rotation) {
        int[] r = StateRotator.rotateXZ(portLocal[0], portLocal[2], rotation);
        return box(r[0] + 0.2f, portLocal[1] + 0.02f, r[1] + 0.2f, 0.6f, 0.1f, 0.6f);
    }

    private static BlockData plateBlock(boolean fits) {
        return (fits ? Material.LIME_STAINED_GLASS : Material.RED_STAINED_GLASS).createBlockData();
    }

    /** Block for a hologram cell. Block-entity models (chests, signs, banners, beds, heads) don't render in a
     *  BlockDisplay, so chests show as barrels and the rest is left out. */
    private static BlockData ghostBlock(String state, int rotation) {
        String name = StateRotator.name(state);
        if (name.endsWith("_sign") || name.endsWith("_banner") || name.endsWith("_bed") || name.endsWith("_head")
                || name.endsWith("_skull") || name.endsWith("shulker_box") || name.equals("minecraft:bell")
                || name.equals("minecraft:decorated_pot") || name.equals("minecraft:conduit")) {
            return null;
        }
        if (name.endsWith("chest")) {
            return Material.BARREL.createBlockData();
        }
        try {
            return Bukkit.createBlockData(StateRotator.rotate(state, rotation));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    void clearStructure() {
        for (BlockDisplay display : blocks) {
            display.remove();
        }
        blocks.clear();
        cells.clear();
        if (plate != null) {
            plate.remove();
            plate = null;
        }
        if (port != null) {
            port.remove();
            port = null;
        }
        if (portLabel != null) {
            portLabel.remove();
            portLabel = null;
        }
        portCell = null;
        for (BlockDisplay marker : ownInputs) {
            marker.remove();
        }
        ownInputs.clear();
        for (TextDisplay label : ownInputLabels) {
            label.remove();
        }
        ownInputLabels.clear();
        shown = null;
        rot = -1;
        ok = null;
    }

    // ------------------------------------------------------------------------------------------------
    // belts
    // ------------------------------------------------------------------------------------------------

    /** A flat marker on one cell (where the belt would start). */
    void cursor(World in, int x, int y, int z, boolean fits) {
        clearStructure();
        clearMark();
        clearLegs();
        Location at = new Location(in, x, y, z);
        if (cursor == null || !cursor.isValid() || cursor.getWorld() != in) {
            if (cursor != null) {
                cursor.remove();
            }
            cursor = spawn(at, plateBlock(fits), box(0.08f, 0.01f, 0.08f, 0.84f, 0.12f, 0.84f), fits ? OK : BAD);
            return;
        }
        cursor.teleport(at);
        cursor.setBlock(plateBlock(fits));
        cursor.setGlowColorOverride(fits ? OK : BAD);
    }

    /** The planned run as straight strips (an L is two). {@code corners} are the run's turning points. */
    void run(World in, List<int[]> points, boolean fits) {
        clearStructure();
        clearMark();
        if (cursor != null) {
            cursor.remove();
            cursor = null;
        }
        List<int[][]> segments = new ArrayList<>();
        if (!points.isEmpty()) {
            int[] start = points.get(0);
            int[] prev = start;
            int dirX = 0;
            int dirZ = 0;
            for (int i = 1; i < points.size(); i++) {
                int[] p = points.get(i);
                int dx = Integer.signum(p[0] - prev[0]);
                int dz = Integer.signum(p[2] - prev[2]);
                if (i > 1 && (dx != dirX || dz != dirZ)) {
                    segments.add(new int[][]{start, prev});
                    start = prev;
                }
                dirX = dx;
                dirZ = dz;
                prev = p;
            }
            segments.add(new int[][]{start, prev});
        }
        while (legs.size() > segments.size()) {
            legs.remove(legs.size() - 1).remove();
        }
        Color glow = fits ? OK : BAD;
        for (int i = 0; i < segments.size(); i++) {
            int[] a = segments.get(i)[0];
            int[] b = segments.get(i)[1];
            int x1 = Math.min(a[0], b[0]);
            int z1 = Math.min(a[2], b[2]);
            float w = Math.abs(a[0] - b[0]) + 1f;
            float d = Math.abs(a[2] - b[2]) + 1f;
            Location at = new Location(in, x1, a[1], z1);
            Transformation t = box(0.1f, 0.01f, 0.1f, w - 0.2f, 0.14f, d - 0.2f);
            if (i < legs.size() && legs.get(i).isValid() && legs.get(i).getWorld() == in) {
                BlockDisplay leg = legs.get(i);
                leg.setTeleportDuration(0);
                leg.teleport(at);
                leg.setTransformation(t);
                leg.setBlock(plateBlock(fits));
                leg.setGlowColorOverride(glow);
            } else {
                BlockDisplay leg = spawn(at, plateBlock(fits), t, glow);
                if (i < legs.size()) {
                    legs.get(i).remove();
                    legs.set(i, leg);
                } else {
                    legs.add(leg);
                }
            }
        }
    }

    /** What the two colours say, the same words wherever they show. */
    static final String OUT = "§6§lOUT";
    static final String IN = "§a§lIN";

    /** Orange markers on the output chutes near the player (where belts start): goods come OUT here. */
    void chutes(World in, List<int[]> ports) {
        markers(chutes, in, ports, Material.ORANGE_STAINED_GLASS, PORT, 0.5f);
        labels(chuteLabels, in, ports, OUT, 0.62);
    }

    /** Green pads beside the huts and machines near the player (where a belt's end snaps in): goods go IN here. */
    void inputs(World in, List<int[]> cells) {
        markers(inputs, in, cells, Material.LIME_STAINED_GLASS, OK, 0.36f);
        labels(inputLabels, in, cells, IN, 0.5);
    }

    /** One small word over each marker (only the builder sees it, like the markers themselves). */
    private void labels(List<TextDisplay> list, World in, List<int[]> cells, String text, double lift) {
        while (list.size() > cells.size()) {
            list.remove(list.size() - 1).remove();
        }
        for (int i = 0; i < cells.size(); i++) {
            int[] p = cells.get(i);
            Location at = new Location(in, p[0] + 0.5, p[1] + lift, p[2] + 0.5);
            if (i < list.size() && list.get(i).isValid() && list.get(i).getWorld() == in) {
                list.get(i).teleport(at);
            } else {
                TextDisplay label = spawnText(at, text);
                if (i < list.size()) {
                    list.get(i).remove();
                    list.set(i, label);
                } else {
                    list.add(label);
                }
            }
        }
    }

    private void markers(List<BlockDisplay> list, World in, List<int[]> cells, Material look, Color glow, float size) {
        while (list.size() > cells.size()) {
            list.remove(list.size() - 1).remove();
        }
        float inset = (1f - size) / 2f;
        for (int i = 0; i < cells.size(); i++) {
            int[] p = cells.get(i);
            Location at = new Location(in, p[0], p[1], p[2]);
            if (i < list.size() && list.get(i).isValid() && list.get(i).getWorld() == in) {
                BlockDisplay marker = list.get(i);
                marker.setTeleportDuration(0);
                marker.teleport(at);
            } else {
                BlockDisplay marker = spawn(at, look.createBlockData(), box(inset, 0.02f, inset, size, 0.08f, size), glow);
                if (i < list.size()) {
                    list.get(i).remove();
                    list.set(i, marker);
                } else {
                    list.add(marker);
                }
            }
        }
    }

    private void clearLegs() {
        for (BlockDisplay leg : legs) {
            leg.remove();
        }
        legs.clear();
    }

    /** Hide the cursor / planned run (chute markers stay). */
    void clearRun() {
        clearLegs();
        if (cursor != null) {
            cursor.remove();
            cursor = null;
        }
    }

    void clearBelts() {
        clearLegs();
        if (cursor != null) {
            cursor.remove();
            cursor = null;
        }
        for (BlockDisplay marker : chutes) {
            marker.remove();
        }
        chutes.clear();
        for (BlockDisplay marker : inputs) {
            marker.remove();
        }
        inputs.clear();
        for (TextDisplay label : chuteLabels) {
            label.remove();
        }
        chuteLabels.clear();
        for (TextDisplay label : inputLabels) {
            label.remove();
        }
        inputLabels.clear();
    }

    // ------------------------------------------------------------------------------------------------
    // take-down marker
    // ------------------------------------------------------------------------------------------------

    private BlockDisplay mark;

    /** A red glowing box around what the Build Tool would take down (block bounds, inclusive). */
    void mark(World in, int x1, int y1, int z1, int x2, int y2, int z2) {
        clearStructure();
        clearRun();
        Location at = new Location(in, x1, y1, z1);
        Transformation t = box(-0.04f, 0.0f, -0.04f, x2 - x1 + 1.08f, y2 - y1 + 1.04f, z2 - z1 + 1.08f);
        if (mark == null || !mark.isValid() || mark.getWorld() != in) {
            if (mark != null) {
                mark.remove();
            }
            mark = spawn(at, Material.RED_STAINED_GLASS.createBlockData(), t, BAD);
            return;
        }
        mark.setTeleportDuration(0);
        mark.teleport(at);
        mark.setTransformation(t);
    }

    void clearMark() {
        if (mark != null) {
            mark.remove();
            mark = null;
        }
    }

    void clear() {
        clearStructure();
        clearBelts();
        clearMark();
        clearBoard();
        clearSuggest();
    }

    // ------------------------------------------------------------------------------------------------
    // the suggested spot: a faint frame on the ground (never glowing until the hologram sits in it)
    // ------------------------------------------------------------------------------------------------

    private static final BlockData FAINT = Material.WHITE_STAINED_GLASS.createBlockData();
    private static final BlockData GOLD = Material.YELLOW_STAINED_GLASS.createBlockData();
    private static final BlockData TURN = Material.ORANGE_STAINED_GLASS.createBlockData();

    private final List<BlockDisplay> suggestFrame = new ArrayList<>();
    private final List<BlockDisplay> suggestArrow = new ArrayList<>();
    /** The orange tick on its belt start and the line of its suggested belt: they keep their look. */
    private final List<BlockDisplay> suggestRest = new ArrayList<>();
    private Spot suggested;
    private World suggestedIn;
    private Spot.Fit suggestFit = Spot.Fit.NONE;

    /** Shows the frame for this spot; the same spot keeps its displays (they are only rebuilt when it moves). */
    void suggest(World in, Spot spot) {
        if (spot.equals(suggested) && in == suggestedIn && GroundFrame.standing(suggestFrame)
                && GroundFrame.standing(suggestArrow) && GroundFrame.standing(suggestRest)) {
            return;
        }
        clearSuggest();
        if (!loaded(in, spot)) {
            return; // a piece in an unloaded chunk is gone at once: the frame waits for its ground, no respawn loop
        }
        suggested = spot;
        suggestedIn = in;
        double floor = spot.y() + 1.0;
        Spot.Area area = spot.area();
        if (area != null) {
            suggestFrame.addAll(GroundFrame.frame(plugin, viewer, in, area.minX(), area.minZ(), area.maxX(),
                    area.maxZ(), floor, FAINT, null));
            if (spot.front() != null) {
                // the tip 0.6 out from the middle of the front side
                int dx = spot.front().getModX();
                int dz = spot.front().getModZ();
                double cx = (area.minX() + area.maxX() + 1) / 2.0;
                double cz = (area.minZ() + area.maxZ() + 1) / 2.0;
                double reach = 0.6 + (dx != 0 ? (area.maxX() - area.minX() + 1) : (area.maxZ() - area.minZ() + 1)) / 2.0;
                suggestArrow.addAll(GroundFrame.arrow(plugin, viewer, in, cx + dx * reach, cz + dz * reach, dx, dz,
                        floor, FAINT, null));
            }
        }
        Spot.Cell port = spot.port();
        if (port != null) {
            suggestRest.add(GroundFrame.tick(plugin, viewer, in, port.x(), port.z(), floor, TURN, null));
        }
        if (spot.lane().size() > 1) {
            // the line starts past the orange tick, so the two never overlap
            double skip = port != null && port.equals(spot.lane().get(0)) ? 0.5 : 0.0;
            suggestRest.addAll(GroundFrame.line(plugin, viewer, in, spot.lane(), floor, skip, FAINT, null));
        }
    }

    /** Is every chunk under the frame's pieces loaded? Each reaches at most a block past the cell it marks. */
    private static boolean loaded(World in, Spot spot) {
        List<Spot.Cell> marks = new ArrayList<>(spot.lane());
        if (spot.port() != null) {
            marks.add(spot.port());
        }
        Spot.Area area = spot.area();
        if (area != null) {
            marks.add(new Spot.Cell(area.minX(), area.minZ()));
            marks.add(new Spot.Cell(area.maxX(), area.maxZ()));
        }
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Spot.Cell mark : marks) {
            minX = Math.min(minX, mark.x());
            minZ = Math.min(minZ, mark.z());
            maxX = Math.max(maxX, mark.x());
            maxZ = Math.max(maxZ, mark.z());
        }
        for (int cx = (minX - 1) >> 4; cx <= (maxX + 1) >> 4; cx++) {
            for (int cz = (minZ - 1) >> 4; cz <= (maxZ + 1) >> 4; cz++) {
                if (!in.isChunkLoaded(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Recolours the frame for how the hologram sits in it: gold and glowing when it sits exactly in it, only the
     * arrow orange when just the turn is off, faint white otherwise. Nothing respawns.
     */
    void suggestState(Spot.Fit fit) {
        if (suggested == null || fit == suggestFit) {
            return;
        }
        suggestFit = fit;
        boolean match = fit == Spot.Fit.MATCH;
        GroundFrame.tint(suggestFrame, match ? GOLD : FAINT, match ? de.aetherion.core.api.Vfx.GOLD : null);
        GroundFrame.tint(suggestArrow, match ? GOLD : fit == Spot.Fit.TURN ? TURN : FAINT,
                match ? de.aetherion.core.api.Vfx.GOLD : fit == Spot.Fit.TURN ? PORT : null);
    }

    /** The hologram just settled into the frame: a soft chime and a gold ring, for this player only. */
    void suggestPop() {
        if (suggested == null || suggested.area() == null || suggestedIn == null) {
            return;
        }
        Spot.Area area = suggested.area();
        Location centre = new Location(suggestedIn, (area.minX() + area.maxX() + 1) / 2.0, suggested.y() + 1.05,
                (area.minZ() + area.maxZ() + 1) / 2.0);
        double radius = Math.max(area.maxX() - area.minX() + 1, area.maxZ() - area.minZ() + 1) / 2.0 + 0.4;
        viewer.playSound(centre, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.3f);
        de.aetherion.core.api.Vfx.only(viewer, () -> de.aetherion.core.api.Vfx.ring(centre,
                de.aetherion.core.api.Vfx.GOLD, radius, 12));
    }

    /** Takes the frame down (the hologram, its belts and its board stay). */
    void clearSuggest() {
        GroundFrame.clear(suggestFrame);
        GroundFrame.clear(suggestArrow);
        GroundFrame.clear(suggestRest);
        suggested = null;
        suggestedIn = null;
        suggestFit = Spot.Fit.NONE;
    }

    // ------------------------------------------------------------------------------------------------
    // the signboard beside the hologram (what the part does, in / out, cost, where it fits)
    // ------------------------------------------------------------------------------------------------

    private PartBoard board;

    /** Half the board's width at this distance, so the caller can stand it clear of the hologram. */
    double boardHalfWidth(PartBoard.Spec spec, double distance) {
        return board().halfWidth(spec, distance);
    }

    /** Shows or moves the board: {@code (x, y, z)} is the foot of its post, {@code yaw} the way it faces. */
    void board(World in, double x, double y, double z, float yaw, double distance, PartBoard.Spec spec) {
        board().show(in, x, y, z, yaw, distance, spec);
    }

    void clearBoard() {
        if (board != null) {
            board.clear();
        }
    }

    private PartBoard board() {
        if (board == null) {
            board = new PartBoard(plugin, viewer);
        }
        return board;
    }

    // ------------------------------------------------------------------------------------------------

    private BlockDisplay spawn(Location at, BlockData data, Transformation transformation, Color glow) {
        BlockDisplay display = at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setVisibleByDefault(false);
            d.setPersistent(false);
            d.setBlock(data);
            d.setTransformation(transformation);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setShadowRadius(0f);
            d.setTeleportDuration(2);
            if (glow != null) {
                d.setGlowing(true);
                d.setGlowColorOverride(glow);
            }
            d.addScoreboardTag(TAG);
        });
        viewer.showEntity(plugin, display);
        return display;
    }

    private TextDisplay spawnText(Location at, String text) {
        TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.setVisibleByDefault(false);
            d.setPersistent(false);
            d.text(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(text));
            d.setBillboard(Display.Billboard.CENTER);
            d.setAlignment(TextDisplay.TextAlignment.CENTER);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(150, 12, 10, 16));
            d.setShadowed(false);
            d.setSeeThrough(false);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(0.45f);
            d.setTeleportDuration(2);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.62f, 0.62f, 0.62f),
                    new AxisAngle4f()));
            d.addScoreboardTag(TAG);
        });
        viewer.showEntity(plugin, display);
        return display;
    }

    private static Transformation box(float x, float y, float z, float w, float h, float d) {
        return new Transformation(new Vector3f(x, y, z), new AxisAngle4f(), new Vector3f(w, h, d), new AxisAngle4f());
    }
}
