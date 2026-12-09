package de.aetherion.guilds.island;

import de.aetherion.guilds.template.PasteService;
import de.aetherion.guilds.template.Template;
import de.aetherion.guilds.template.TemplateLibrary;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * A small model of each starter island in its own gate on the Isle Dock: about 1/24 of the island, inside the arch
 * above head height (everyone walks under it), leaning toward the dock spawn so its top reads from there, and turned
 * the way its owner first sees it after the landing (spawn edge nearest). It stands in for the gate's turning icon.
 *
 * <p>Made at runtime from the island's template with the same filter the starter paste applies (no plants, no
 * signs, water plants are water), so it shows exactly what a claim pastes, also after a template is re-authored.
 * The planner turns the blocks into 2-block voxels, calms the ground's speckle, closes the tree crowns, keeps only
 * the top of the rock under the surface and merges it all into a few hundred boxes (one block display each).
 *
 * <p>Block displays only (no particles), never saved, tagged like the gates. They stand while someone is on the
 * dock: built one gate per gate tick, every box growing in from its centre, rock first and trees last; checked and
 * healed now and then; taken down a minute after the last person left. Each island turns slowly all the way round about its own
 * vertical axis ({@code spin-seconds}; 0 = the old gentle sway of a few degrees); the client glides every leg. Config {@code starter-gates.preview.*}.
 */
final class StarterPreview {

    /** Carried by every model display, next to the gates' own tag. */
    static final String TAG = "aeg_gate_preview";
    /** Template blocks per voxel side. */
    private static final int VOXEL = 2;
    /** The window of the ground's speckle filter (in voxels). */
    private static final int MODE = 3;
    /** Blocks of rock kept under the surface (the rest of the underside is cut). */
    private static final int UNDER = 6;
    /** In the gate's frame, from the dock floor: lowest point (players are 1.8 tall), highest (the arch is 3.4). */
    private static final double FLOOR_CLEAR = 1.95;
    private static final double ARCH_TOP = 3.38;
    /** Room kept between the model's back and the gate's glass (its light wave runs 0.05..0.07 in front of it). */
    private static final double GLASS_GAP = 0.12;
    /** Widest a model may be: the opening between the posts is 2.0. */
    private static final double OPENING = 1.9;
    private static final long IDLE_MS = 60_000L;
    /** A sway leg in game ticks: the client eases each turn over the display's teleport duration (59 at most). */
    private static final int LEG = 59;
    /** Gate ticks (4 game ticks each) per sway leg. */
    private static final int SWAY_EVERY = (LEG + 1) / 4;
    /** Every this many gate ticks the shown models are checked for missing pieces. */
    private static final int HEAL = 25;
    private static final int GROW_TICKS = 12;
    /** Gate ticks (4 game ticks each) per leg of the slow turn: 10 = 2 seconds. */
    private static final int SPIN_EVERY = 10;
    /** Gate ticks a model needs to finish growing in before it may turn. */
    private static final int GROW_DONE = 12;
    /** The grow-in starts up to this many ticks later from the lowest box to the highest. */
    private static final int GROW_SPREAD = 8;
    /** Angles reach the client in 1/256 turns: the placement uses the angle the client really draws. */
    private static final float ANGLE_STEP = 360f / 256f;
    /** What a water sheet is drawn with (water itself renders nothing in a block display). */
    private static final Material WATER_LOOK = Material.BLUE_STAINED_GLASS;
    private static final byte EMPTY = 0;
    private static final byte HIDDEN = 1;
    private static final byte COVER = 2;
    private static final byte VIS = 3;
    private static final int[][] ORDERS = {{0, 1, 2}, {0, 2, 1}, {1, 0, 2}, {1, 2, 0}, {2, 0, 1}, {2, 1, 0}};

    /**
     * One box of a miniature in template blocks: turned so the island's spawn look runs along +z (its left is +x),
     * centred on its footprint, y 0 = the island's surface.
     */
    record Box(float x0, float y0, float z0, float x1, float y1, float z1, Material look) {
    }

    /** A planned miniature; {@code template} is the identity check (reloading the templates hands out new ones). */
    record Plan(Template template, List<Box> boxes) {
    }

    /** One gate: where it stands, and its shown model with the plan it was built from. */
    private static final class Gate {
        StarterLayout starter;
        Location centre;
        float yaw;
        double[] forward;
        Plan plan;
        /** Model blocks per island block this model was fitted to, and the tick it was born (the spin waits for its grow-in). */
        float scale;
        int bornTick;
        /** Where this gate's island stands in its slow turn, radians; every gate starts at its own angle. */
        double angle;
        final List<BlockDisplay> shown = new ArrayList<>();
    }

    private final JavaPlugin plugin;
    private final TemplateLibrary templates;
    private final Map<StarterLayout, Plan> plans = new EnumMap<>(StarterLayout.class);
    private final List<Gate> gates = new ArrayList<>();
    private long lastSeen;
    private int ticks;
    private int leg;

    /** {@code templates}: where the starters' block grids come from (null: no models, the icons stay). */
    StarterPreview(JavaPlugin plugin, TemplateLibrary templates) {
        this.plugin = plugin;
        this.templates = templates;
    }

    /** On unless {@code starter-gates.preview.enabled: false}. */
    boolean enabled() {
        return templates != null && plugin.getConfig().getBoolean("starter-gates.preview.enabled", true);
    }

    /** True when this starter's gate shows a model (then it needs no icon). */
    boolean covers(StarterLayout starter) {
        return enabled() && plan(starter) != null;
    }

    /**
     * The gates were (re)built: remember where each stands ({@code centres}: {x, floor y, z} per gate, in the order
     * of {@code starters}). The models follow while someone is on the dock.
     */
    void place(World world, List<double[]> centres, List<StarterLayout> starters, float yaw, double[] forward) {
        clear();
        gates.clear();
        for (int i = 0; i < centres.size() && i < starters.size(); i++) {
            double[] c = centres.get(i);
            Gate gate = new Gate();
            gate.starter = starters.get(i);
            gate.centre = new Location(world, c[0], c[1], c[2]);
            gate.yaw = yaw;
            gate.forward = forward.clone();
            gate.angle = i * 2.1;
            gates.add(gate);
        }
    }

    /**
     * Every gate tick. {@code occupied}: someone is within 30 blocks of the dock spawn. Then one missing, outdated or
     * broken model is (re)built per tick; a minute after the last person left they all go.
     */
    void tick(boolean occupied) {
        if (!enabled()) {
            clear();
            return;
        }
        long now = System.currentTimeMillis();
        if (occupied) {
            lastSeen = now;
        }
        if (now - lastSeen > IDLE_MS) {
            clear();
            return;
        }
        ticks++;
        if (occupied) {
            if (ticks % HEAL == 0) {
                for (Gate gate : gates) {
                    if (broken(gate)) {
                        take(gate); // now it counts as missing: several broken models rise on consecutive ticks
                    }
                }
            }
            for (Gate gate : gates) {
                Plan plan = plan(gate.starter);
                if (plan == null) {
                    take(gate);
                    continue;
                }
                if (!gate.shown.isEmpty() && gate.plan == plan) {
                    continue;
                }
                take(gate);
                if (show(gate, plan)) {
                    break; // one gate per tick: the islands rise one after another
                }
            }
        }
        if (spinSeconds() > 0.0) {
            if (occupied && ticks % SPIN_EVERY == 0) {
                spin();
            }
        } else if (ticks % SWAY_EVERY == 0 && sway() > 0f) {
            leg = (leg + 1) & 3;
            float turn = offset();
            float pitch = -tilt();
            for (Gate gate : gates) {
                for (BlockDisplay display : gate.shown) {
                    if (display.isValid()) {
                        display.setRotation(gate.yaw + turn, pitch);
                    }
                }
            }
        }
    }

    /**
     * One leg of the slow turn (Robb 2026-12-05: the islands should turn slowly): every box gets the pose of its
     * island turned one step further about its own vertical axis, and the client glides there over the leg. The
     * lean toward the dock spawn stays where it is (it is the entity's pitch; only the model inside it turns).
     */
    private void spin() {
        double step = Math.PI * 2.0 * (SPIN_EVERY * 4.0) / (spinSeconds() * 20.0);
        for (Gate gate : gates) {
            if (gate.plan == null || gate.shown.isEmpty() || ticks - gate.bornTick < GROW_DONE) {
                continue;
            }
            gate.angle = (gate.angle + step) % (Math.PI * 2.0);
            List<Box> boxes = gate.plan.boxes();
            for (int i = 0; i < boxes.size() && i < gate.shown.size(); i++) {
                BlockDisplay display = gate.shown.get(i);
                if (display.isValid()) {
                    display.setInterpolationDelay(0);
                    display.setInterpolationDuration(SPIN_EVERY * 4);
                    display.setTransformation(pose(boxes.get(i), gate.scale, gate.angle));
                }
            }
        }
    }

    /** A box of the island, turned by {@code angle} about the island's vertical axis (through the pivot). */
    private static Transformation pose(Box b, float s, double angle) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float lx = b.x0() * s;
        float lz = b.z0() * s;
        Vector3f lo = new Vector3f(lx * cos + lz * sin, b.y0() * s, -lx * sin + lz * cos);
        Vector3f size = new Vector3f((b.x1() - b.x0()) * s, (b.y1() - b.y0()) * s, (b.z1() - b.z0()) * s);
        return new Transformation(lo, new Quaternionf().rotateY((float) angle), size, new Quaternionf());
    }

    /** Everything down and forgotten (the gates are taken down or rebuilt). */
    void remove() {
        clear();
        gates.clear();
        lastSeen = 0L;
    }

    /** The starter's plan, made once per template instance; an unreadable template keeps the last good one. */
    private Plan plan(StarterLayout starter) {
        Plan plan = plans.get(starter);
        Template template = templates.get(starter.templateId());
        if (template != null && (plan == null || plan.template() != template)) {
            plan = plan(template, starter.yaw());
            plans.put(starter, plan);
            plugin.getLogger().info("Isle Dock preview: " + starter.templateId() + " as " + plan.boxes().size()
                    + " boxes.");
        }
        return plan == null || plan.boxes().isEmpty() ? null : plan;
    }

    /**
     * Spawns one gate's model at its fitted pivot (see {@link #fit}), every box born at its centre and grown in, the
     * lowest first. False when the pivot's chunk isn't loaded (it is never loaded for this).
     */
    private boolean show(Gate gate, Plan plan) {
        World world = gate.centre.getWorld();
        float tilt = tilt();
        double[] fit = fit(plan, scale(), tilt, sway(), spinSeconds() > 0.0);
        Location pivot = gate.centre.clone().add(gate.forward[0] * fit[2], fit[1], gate.forward[1] * fit[2]);
        if (world == null || !world.isChunkLoaded(pivot.getBlockX() >> 4, pivot.getBlockZ() >> 4)) {
            return false;
        }
        // the lean is the entity's pitch: a fixed display turns its model by (-yaw, pitch), so -tilt lifts the far side
        pivot.setYaw(gate.yaw + offset());
        pivot.setPitch(-tilt);
        float s = (float) fit[0];
        gate.scale = s;
        gate.bornTick = ticks;
        float bottom = Float.MAX_VALUE;
        float top = -Float.MAX_VALUE;
        for (Box b : plan.boxes()) {
            bottom = Math.min(bottom, b.y0());
            top = Math.max(top, b.y0());
        }
        float span = Math.max(1f, top - bottom);
        List<Transformation> grown = new ArrayList<>();
        int[] delays = new int[plan.boxes().size()];
        for (Box b : plan.boxes()) {
            Transformation pose = pose(b, s, gate.angle);
            Vector3f mid = new Vector3f(pose.getScale()).mul(0.5f).rotate(pose.getLeftRotation())
                    .add(pose.getTranslation());
            Material look = b.look() == Material.WATER ? WATER_LOOK : b.look();
            BlockDisplay display = world.spawn(pivot, BlockDisplay.class, d -> {
                d.setBlock(look.createBlockData());
                d.setTransformation(new Transformation(mid, pose.getLeftRotation(), new Vector3f(0.001f),
                        new Quaternionf()));
                d.setBrightness(new Display.Brightness(9, 15));
                d.setShadowRadius(0f);
                d.setViewRange(0.5f);
                d.setTeleportDuration(LEG);
                d.setPersistent(false);
                d.addScoreboardTag(StarterGates.TAG);
                d.addScoreboardTag(TAG);
            });
            delays[grown.size()] = Math.round(GROW_SPREAD * (b.y0() - bottom) / span);
            grown.add(pose);
            gate.shown.add(display);
        }
        gate.plan = plan;
        List<BlockDisplay> born = List.copyOf(gate.shown);
        // two ticks later, once the client has the tiny boxes: they grow to size (a change in the spawn tick would
        // arrive as the final state)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int i = 0; i < born.size(); i++) {
                BlockDisplay display = born.get(i);
                if (display.isValid()) {
                    display.setInterpolationDelay(delays[i]);
                    display.setInterpolationDuration(GROW_TICKS);
                    display.setTransformation(grown.get(i));
                }
            }
        }, 2L);
        return true;
    }

    /** Removes one gate's model. */
    private static void take(Gate gate) {
        for (BlockDisplay display : gate.shown) {
            display.remove();
        }
        gate.shown.clear();
        gate.plan = null;
    }

    /** Some piece went missing (its chunk unloaded, or somebody removed it). */
    private static boolean broken(Gate gate) {
        for (BlockDisplay display : gate.shown) {
            if (!display.isValid()) {
                return true;
            }
        }
        return false;
    }

    /** Takes every model down (the gates stay known). */
    private void clear() {
        for (Gate gate : gates) {
            take(gate);
        }
    }

    /** This sway leg's yaw offset: 0, +sway, 0, -sway. */
    private float offset() {
        float a = sway();
        return leg == 1 ? a : leg == 3 ? -a : 0f;
    }

    /** Model blocks per island block ({@code starter-gates.preview.scale}, 1/24); {@link #fit} may shrink it. */
    private double scale() {
        return Math.max(0.005, Math.min(0.1, plugin.getConfig().getDouble("starter-gates.preview.scale", 0.0417)));
    }

    /** Degrees the island leans toward the dock spawn ({@code starter-gates.preview.tilt}). */
    private float tilt() {
        return step(Math.max(0.0, Math.min(60.0, plugin.getConfig().getDouble("starter-gates.preview.tilt", 30.0))));
    }

    /** Degrees it slowly turns to each side ({@code starter-gates.preview.sway}, 0 = still). */
    private float sway() {
        return step(Math.max(0.0, Math.min(20.0, plugin.getConfig().getDouble("starter-gates.preview.sway", 6.0))));
    }

    /** Seconds one full slow turn takes ({@code starter-gates.preview.spin-seconds}, 0 = the old sway instead). */
    private double spinSeconds() {
        return Math.max(0.0, Math.min(600.0, plugin.getConfig().getDouble("starter-gates.preview.spin-seconds", 45.0)));
    }

    /** An angle on the client's 1/256-turn steps. */
    private static float step(double degrees) {
        return Math.round(degrees / ANGLE_STEP) * ANGLE_STEP;
    }

    // ------------------------------------------------------------------------------------------------
    // placement (no world access)
    // ------------------------------------------------------------------------------------------------

    /**
     * Where a plan sits in its gate: {scale, pivot height over the dock floor, pivot along the dock's forward from
     * the gate plane (negative = toward the spawn)}. The scale shrinks below {@code scale} when the leaning model
     * would not fit between FLOOR_CLEAR and ARCH_TOP or is wider than the opening; the pivot puts the lowest point
     * at FLOOR_CLEAR and keeps the back GLASS_GAP in front of the glass at every angle of the sway.
     */
    static double[] fit(Plan plan, double scale, float tilt, float sway, boolean spin) {
        if (spin) {
            return fitSpin(plan, scale, tilt);
        }
        return fit(plan, scale, tilt, sway);
    }

    /**
     * The same for an island that turns all the way round: the furthest any corner gets over a whole turn (sampled
     * every 10 degrees) sets the width the opening must hold, the depth kept free of the glass and the height.
     */
    static double[] fitSpin(Plan plan, double scale, float tilt) {
        double t = Math.toRadians(tilt);
        double cos = Math.cos(t);
        double sin = Math.sin(t);
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        double reach = -Double.MAX_VALUE;
        double wide = 0.0;
        for (Box b : plan.boxes()) {
            for (int c = 0; c < 8; c++) {
                double x = (c & 1) == 0 ? b.x0() : b.x1();
                double y = (c & 2) == 0 ? b.y0() : b.y1();
                double z = (c & 4) == 0 ? b.z0() : b.z1();
                double v = y * cos + z * sin;
                low = Math.min(low, v);
                high = Math.max(high, v);
                double radius = Math.hypot(x, z);
                wide = Math.max(wide, radius);
                // the turn takes z through +-radius: the lean's depth over the whole turn
                double deepest = -y * sin + radius * cos;
                reach = Math.max(reach, deepest);
                low = Math.min(low, y * cos - radius * sin);
                high = Math.max(high, y * cos + radius * sin);
            }
        }
        double s = Math.min(scale, Math.min((ARCH_TOP - FLOOR_CLEAR) / (high - low), OPENING / (2.0 * wide)));
        return new double[]{s, FLOOR_CLEAR - low * s, -(GLASS_GAP + reach * s)};
    }

    static double[] fit(Plan plan, double scale, float tilt, float sway) {
        double t = Math.toRadians(tilt);
        double cos = Math.cos(t);
        double sin = Math.sin(t);
        double a = Math.toRadians(sway);
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        double reach = -Double.MAX_VALUE;
        double left = Double.MAX_VALUE;
        double right = -Double.MAX_VALUE;
        for (Box b : plan.boxes()) {
            left = Math.min(left, b.x0());
            right = Math.max(right, b.x1());
            for (int c = 0; c < 8; c++) {
                double x = (c & 1) == 0 ? b.x0() : b.x1();
                double y = (c & 2) == 0 ? b.y0() : b.y1();
                double z = (c & 4) == 0 ? b.z0() : b.z1();
                // entity pitch -tilt: (y, z) -> (y cos t + z sin t, -y sin t + z cos t), the far side rises
                double v = y * cos + z * sin;
                double w = -y * sin + z * cos;
                low = Math.min(low, v);
                high = Math.max(high, v);
                // the sway turns (x, w) about the vertical by up to a either way: the furthest this corner gets
                double off = Math.max(0.0, Math.abs(Math.atan2(x, w)) - a);
                reach = Math.max(reach, Math.hypot(x, w) * Math.cos(off));
            }
        }
        double s = Math.min(scale, Math.min((ARCH_TOP - FLOOR_CLEAR) / (high - low), OPENING / (right - left)));
        return new double[]{s, FLOOR_CLEAR - low * s, -(GLASS_GAP + reach * s)};
    }

    // ------------------------------------------------------------------------------------------------
    // the planner (no world access)
    // ------------------------------------------------------------------------------------------------

    /**
     * The miniature of a template, never null (an empty template gives no boxes). The template's blocks as the
     * starter paste places them, in VOXEL-block voxels, the ground's top smoothed, crowns closed, the rock cut UNDER
     * blocks under the surface and coloured by depth band, merged into boxes (the best of the six axis orders).
     * Boxes are turned so the island's spawn look ({@code spawnYaw}, snapped to a side) runs along +z.
     */
    static Plan plan(Template t, float spawnYaw) {
        int w = t.width();
        int h = t.height();
        int l = t.length();
        int f = VOXEL;
        Material[] cell = new Material[w * h * l];
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < l; z++) {
                for (int x = 0; x < w; x++) {
                    cell[x + w * (z + l * y)] = look(t.materialAtLocal(t.minX() + x, t.minY() + y, t.minZ() + z));
                }
            }
        }
        closeCanopy(cell, w, h, l);
        // voxels: x/z from the template's min corner, y so that local 0 (the surface) is a voxel's bottom
        int vyMin = Math.max(Math.floorDiv(t.minY(), f), -(UNDER / f));
        int vyMax = Math.floorDiv(t.maxY(), f);
        int nx = (w + f - 1) / f;
        int nz = (l + f - 1) / f;
        int ny = vyMax - vyMin + 1;
        if (ny <= 0) {
            return new Plan(t, List.of());
        }
        Material[] vox = new Material[nx * ny * nz];
        for (int y = 0; y < ny; y++) {
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) {
                    vox[x + nx * (z + nz * y)] = voxel(cell, w, h, l, x * f, (y + vyMin) * f - t.minY(), z * f, f);
                }
            }
        }
        modeTop(vox, nx, ny, nz);
        bands(vox, nx, ny, nz, vyMin, f);
        byte[] kind = kinds(vox, nx, ny, nz);
        List<int[]> best = null;
        for (int[] order : ORDERS) {
            List<int[]> boxes = merge(vox, kind, nx, ny, nz, order);
            if (best == null || boxes.size() < best.size()) {
                best = boxes;
            }
        }
        // template blocks, turned so the island's spawn look is +z (its left +x), then centred on the footprint
        double r = Math.toRadians(Math.round(spawnYaw / 90f) * 90f);
        int ax = (int) Math.round(-Math.sin(r));
        int az = (int) Math.round(Math.cos(r));
        int lx = az;
        int lz = -ax;
        List<Box> turned = new ArrayList<>(best.size());
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        for (int[] b : best) {
            Material m = vox[b[6]];
            float x0 = t.minX() + b[0] * f;
            float x1 = t.minX() + b[3] * f;
            float y0 = (b[1] + vyMin) * f;
            float y1 = (b[4] + vyMin) * f;
            float z0 = t.minZ() + b[2] * f;
            float z1 = t.minZ() + b[5] * f;
            if (m == Material.WATER) {
                y1 = y0 + 0.85f * f; // the water sheet sits a little under the shore
            }
            float ma = x0 * lx + z0 * lz;
            float mb = x1 * lx + z1 * lz;
            float na = x0 * ax + z0 * az;
            float nb = x1 * ax + z1 * az;
            Box box = new Box(Math.min(ma, mb), y0, Math.min(na, nb), Math.max(ma, mb), y1, Math.max(na, nb), m);
            turned.add(box);
            minX = Math.min(minX, box.x0());
            maxX = Math.max(maxX, box.x1());
            minZ = Math.min(minZ, box.z0());
            maxZ = Math.max(maxZ, box.z1());
        }
        float cx = (minX + maxX) / 2f;
        float cz = (minZ + maxZ) / 2f;
        List<Box> out = new ArrayList<>(turned.size());
        for (Box b : turned) {
            out.add(new Box(b.x0() - cx, b.y0(), b.z0() - cz, b.x1() - cx, b.y1(), b.z1() - cz, b.look()));
        }
        return new Plan(t, List.copyOf(out));
    }

    /**
     * What the model shows for a template block, or null for nothing: the starter paste's filter (no signs, no
     * plants, water plants are water), nothing for what a block display can't draw, and one look for blocks that
     * read alike at this size. Every other block keeps its own look, so a re-authored template shows what it has.
     */
    static Material look(Material m) {
        if (m == null || m == Material.AIR || m == Material.CAVE_AIR || m == Material.VOID_AIR
                || m == Material.STRUCTURE_VOID || m == Material.BARRIER || m == Material.LIGHT) {
            return null;
        }
        if (Tag.ALL_SIGNS.isTagged(m) || PasteService.isPlant(m)) {
            return null; // the paste leaves these out
        }
        if (m == Material.WATER || m == Material.BUBBLE_COLUMN || PasteService.isWaterPlant(m)) {
            return Material.WATER;
        }
        if (noModel(m) || m == Material.SEA_PICKLE) {
            return null;
        }
        return switch (m) {
            case DIRT, COARSE_DIRT, ROOTED_DIRT, PODZOL, MUD -> Material.COARSE_DIRT;
            case GRASS_BLOCK, MOSS_BLOCK -> Material.GRASS_BLOCK;
            case STONE, ANDESITE, COBBLESTONE, MOSSY_COBBLESTONE, TUFF, DEEPSLATE, COBBLED_DEEPSLATE -> Material.STONE;
            case GRAVEL, CLAY -> Material.GRAVEL;
            case FLOWERING_AZALEA_LEAVES -> Material.AZALEA_LEAVES;
            case OAK_WOOD -> Material.OAK_LOG;
            case BIRCH_WOOD -> Material.BIRCH_LOG;
            case SPRUCE_WOOD -> Material.SPRUCE_LOG;
            case CHEST, TRAPPED_CHEST, ENDER_CHEST -> Material.BARREL; // chests render nothing in a display
            case LAVA -> Material.MAGMA_BLOCK;
            default -> m;
        };
    }

    /** Blocks the game draws with a block-entity renderer: a block display shows nothing (GhostView's list). */
    private static boolean noModel(Material m) {
        String name = m.name();
        return name.endsWith("_SIGN") || name.endsWith("_BANNER") || name.endsWith("_BED") || name.endsWith("_HEAD")
                || name.endsWith("_SKULL") || name.endsWith("SHULKER_BOX") || m == Material.BELL
                || m == Material.DECORATED_POT || m == Material.CONDUIT;
    }

    /** Any kind of leaves. */
    private static boolean leaves(Material m) {
        return Tag.LEAVES.isTagged(m);
    }

    /** Logs and ores: one cell of them wins a voxel (a trunk or an ore fleck must not vanish). */
    private static boolean logOrOre(Material m) {
        return Tag.LOGS.isTagged(m) || m.name().endsWith("_ORE");
    }

    /** Leaves, logs and ores: their look shows on every open face. */
    private static boolean feature(Material m) {
        return leaves(m) || logOrOre(m);
    }

    /** Ground and rock: anything solid that is not a feature. */
    private static boolean terrain(Material m) {
        return m != null && m != Material.WATER && !feature(m);
    }

    /** Air with at least 4 of its 6 neighbours of one leaf kind becomes that leaf: a crown reads as one. */
    static void closeCanopy(Material[] cell, int w, int h, int l) {
        Material[] src = cell.clone();
        int[][] near = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        Tally tally = new Tally();
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < l; z++) {
                for (int x = 0; x < w; x++) {
                    int i = x + w * (z + l * y);
                    if (src[i] != null) {
                        continue;
                    }
                    tally.clear();
                    for (int[] d : near) {
                        int px = x + d[0];
                        int py = y + d[1];
                        int pz = z + d[2];
                        if (px < 0 || py < 0 || pz < 0 || px >= w || py >= h || pz >= l) {
                            continue;
                        }
                        Material m = src[px + w * (pz + l * py)];
                        if (m != null && leaves(m)) {
                            tally.add(m);
                        }
                    }
                    Material leaf = tally.best(m -> true, 4);
                    if (leaf != null) {
                        cell[i] = leaf;
                    }
                }
            }
        }
    }

    /**
     * One voxel of f^3 cells starting at cell (bx, by, bz); cells outside the template are air. Mostly air: a log
     * or ore (one cell), else leaves (two cells), else water (one cell) shows, or nothing. At least half solid: the
     * most common solid look. A tie goes to the look seen first from above (grass over the dirt under it).
     */
    static Material voxel(Material[] cell, int w, int h, int l, int bx, int by, int bz, int f) {
        Tally tally = new Tally();
        int solid = 0;
        int water = 0;
        for (int y = by + f - 1; y >= by; y--) {
            for (int z = bz; z < bz + f; z++) {
                for (int x = bx; x < bx + f; x++) {
                    if (y < 0 || y >= h || z >= l || x >= w) {
                        continue;
                    }
                    Material m = cell[x + w * (z + l * y)];
                    if (m == Material.WATER) {
                        water++;
                    } else if (m != null) {
                        solid++;
                        tally.add(m);
                    }
                }
            }
        }
        if (solid <= f * f * f / 2) {
            Material logOrOre = tally.best(StarterPreview::logOrOre, 1);
            if (logOrOre != null) {
                return logOrOre;
            }
            Material leaves = tally.best(StarterPreview::leaves, 2);
            if (leaves != null) {
                return leaves;
            }
            if (water > 0) {
                return Material.WATER;
            }
        }
        return solid >= (f * f * f + 1) / 2 ? tally.best(m -> true, 1) : null;
    }

    /**
     * Calms the ground's speckle: every column whose topmost voxel is terrain takes the most common terrain top of
     * its MODE x MODE window (a water or tree top keeps a column out). On a tie the column keeps its own look.
     */
    static void modeTop(Material[] vox, int nx, int ny, int nz) {
        int[] top = new int[nx * nz];
        Material[] tops = new Material[nx * nz];
        for (int z = 0; z < nz; z++) {
            for (int x = 0; x < nx; x++) {
                int c = x + nx * z;
                top[c] = -1;
                for (int y = ny - 1; y >= 0; y--) {
                    Material m = vox[x + nx * (z + nz * y)];
                    if (m != null) {
                        if (terrain(m)) {
                            top[c] = y;
                            tops[c] = m;
                        }
                        break;
                    }
                }
            }
        }
        int r = MODE / 2;
        Tally tally = new Tally();
        for (int z = 0; z < nz; z++) {
            for (int x = 0; x < nx; x++) {
                int c = x + nx * z;
                if (top[c] < 0) {
                    continue;
                }
                tally.clear();
                for (int wz = Math.max(0, z - r); wz <= Math.min(nz - 1, z + r); wz++) {
                    for (int wx = Math.max(0, x - r); wx <= Math.min(nx - 1, x + r); wx++) {
                        Material m = tops[wx + nx * wz];
                        if (m != null) {
                            tally.add(m);
                        }
                    }
                }
                vox[x + nx * (z + nz * top[c])] = tally.mode(tops[c]);
            }
        }
    }

    /**
     * The rock under the top slab in two calm layers: every solid voxel 3..4 blocks deep takes that band's most
     * common terrain look, likewise 5 and deeper (depth = -vy * f), so a re-authored island keeps its own colours.
     */
    static void bands(Material[] vox, int nx, int ny, int nz, int vyMin, int f) {
        int[][] bands = {{3, 5}, {5, Integer.MAX_VALUE}};
        Tally tally = new Tally();
        for (int[] band : bands) {
            tally.clear();
            for (int y = 0; y < ny; y++) {
                int depth = -(y + vyMin) * f;
                if (depth < band[0] || depth >= band[1]) {
                    continue;
                }
                for (int i = nx * nz * y; i < nx * nz * (y + 1); i++) {
                    if (terrain(vox[i])) {
                        tally.add(vox[i]);
                    }
                }
            }
            Material look = tally.best(m -> true, 1);
            if (look == null) {
                continue;
            }
            for (int y = 0; y < ny; y++) {
                int depth = -(y + vyMin) * f;
                if (depth < band[0] || depth >= band[1]) {
                    continue;
                }
                for (int i = nx * nz * y; i < nx * nz * (y + 1); i++) {
                    if (vox[i] != null && vox[i] != Material.WATER) {
                        vox[i] = look;
                    }
                }
            }
        }
    }

    /**
     * What each voxel needs. VIS: its look must show (terrain with an open top, a feature with any open face, the
     * top water layer). COVER: open on a side or underneath, any look will do. HIDDEN: enclosed, any box may
     * swallow it. EMPTY: air, and water under water.
     */
    static byte[] kinds(Material[] vox, int nx, int ny, int nz) {
        byte[] kind = new byte[vox.length];
        for (int y = 0; y < ny; y++) {
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) {
                    int i = x + nx * (z + nz * y);
                    Material m = vox[i];
                    if (m == null) {
                        kind[i] = EMPTY;
                    } else if (m == Material.WATER) {
                        kind[i] = y + 1 >= ny || vox[i + nx * nz] == null ? VIS : EMPTY;
                    } else {
                        boolean up = open(vox, nx, ny, nz, x, y + 1, z);
                        boolean any = up || open(vox, nx, ny, nz, x, y - 1, z)
                                || open(vox, nx, ny, nz, x - 1, y, z) || open(vox, nx, ny, nz, x + 1, y, z)
                                || open(vox, nx, ny, nz, x, y, z - 1) || open(vox, nx, ny, nz, x, y, z + 1);
                        kind[i] = up || (feature(m) && any) ? VIS : any ? COVER : HIDDEN;
                    }
                }
            }
        }
        return kind;
    }

    /** A face shows through this voxel: outside the model (also under the cut), air or water. */
    private static boolean open(Material[] vox, int nx, int ny, int nz, int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= nx || y >= ny || z >= nz) {
            return true;
        }
        Material m = vox[x + nx * (z + nz * y)];
        return m == null || m == Material.WATER;
    }

    /**
     * Greedy boxes {x0, y0, z0, x1, y1, z1, seed index} growing along the axes in {@code order} (0 x, 1 y, 2 z):
     * first from every uncovered VIS voxel with its look, then over what is left of COVER with the voxel's own look.
     * Each VIS and COVER voxel ends in exactly one box (no two boxes share a shown face, nothing z-fights); HIDDEN
     * voxels may sit in any number of boxes. Water only ever joins water.
     */
    static List<int[]> merge(Material[] vox, byte[] kind, int nx, int ny, int nz, int[] order) {
        return new Merge(vox, kind, new int[]{nx, ny, nz}).run(order);
    }

    /** The state of one greedy merge. */
    private static final class Merge {
        private final Material[] vox;
        private final byte[] kind;
        private final int[] dim;
        private final boolean[] covered;

        Merge(Material[] vox, byte[] kind, int[] dim) {
            this.vox = vox;
            this.kind = kind;
            this.dim = dim;
            this.covered = new boolean[kind.length];
        }

        /** Both phases, seeds in y, z, x order. */
        List<int[]> run(int[] order) {
            List<int[]> out = new ArrayList<>();
            for (int phase = 1; phase <= 2; phase++) {
                byte seed = phase == 1 ? VIS : COVER;
                for (int y = 0; y < dim[1]; y++) {
                    for (int z = 0; z < dim[2]; z++) {
                        for (int x = 0; x < dim[0]; x++) {
                            int i = index(x, y, z);
                            if (covered[i] || kind[i] != seed) {
                                continue;
                            }
                            Material m = vox[i];
                            int[] lo = {x, y, z};
                            int[] hi = {x + 1, y + 1, z + 1};
                            for (int axis : order) {
                                while (hi[axis] < dim[axis] && fits(lo, hi, axis, hi[axis], m, phase == 2)) {
                                    hi[axis]++;
                                }
                                while (lo[axis] > 0 && fits(lo, hi, axis, lo[axis] - 1, m, phase == 2)) {
                                    lo[axis]--;
                                }
                            }
                            trim(lo, hi);
                            cover(lo, hi);
                            out.add(new int[]{lo[0], lo[1], lo[2], hi[0], hi[1], hi[2], i});
                        }
                    }
                }
            }
            return out;
        }

        /** May layer {@code at} of {@code axis} (spanning the box on the other two axes) join a box of look m? */
        private boolean fits(int[] lo, int[] hi, int axis, int at, Material m, boolean coverPhase) {
            int b = (axis + 1) % 3;
            int c = (axis + 2) % 3;
            int[] p = new int[3];
            p[axis] = at;
            for (p[b] = lo[b]; p[b] < hi[b]; p[b]++) {
                for (p[c] = lo[c]; p[c] < hi[c]; p[c]++) {
                    int i = index(p[0], p[1], p[2]);
                    switch (kind[i]) {
                        case VIS -> {
                            if (coverPhase || covered[i] || vox[i] != m) {
                                return false;
                            }
                        }
                        case COVER -> {
                            if (covered[i] || m == Material.WATER) {
                                return false;
                            }
                        }
                        case HIDDEN -> {
                            if (m == Material.WATER) {
                                return false; // water stays one thin sheet
                            }
                        }
                        default -> {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        /** End layers with nothing left to cover (they only swallowed hidden rock) go. */
        private void trim(int[] lo, int[] hi) {
            for (boolean changed = true; changed; ) {
                changed = false;
                for (int axis = 0; axis < 3; axis++) {
                    if (hi[axis] - lo[axis] > 1 && !needs(lo, hi, axis, lo[axis])) {
                        lo[axis]++;
                        changed = true;
                    }
                    if (hi[axis] - lo[axis] > 1 && !needs(lo, hi, axis, hi[axis] - 1)) {
                        hi[axis]--;
                        changed = true;
                    }
                }
            }
        }

        /** Some voxel of layer {@code at} of {@code axis} is VIS or COVER and not covered yet. */
        private boolean needs(int[] lo, int[] hi, int axis, int at) {
            int b = (axis + 1) % 3;
            int c = (axis + 2) % 3;
            int[] p = new int[3];
            p[axis] = at;
            for (p[b] = lo[b]; p[b] < hi[b]; p[b]++) {
                for (p[c] = lo[c]; p[c] < hi[c]; p[c]++) {
                    int i = index(p[0], p[1], p[2]);
                    if ((kind[i] == VIS || kind[i] == COVER) && !covered[i]) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** Marks the box's VIS and COVER voxels as covered. */
        private void cover(int[] lo, int[] hi) {
            for (int y = lo[1]; y < hi[1]; y++) {
                for (int z = lo[2]; z < hi[2]; z++) {
                    for (int x = lo[0]; x < hi[0]; x++) {
                        int i = index(x, y, z);
                        if (kind[i] == VIS || kind[i] == COVER) {
                            covered[i] = true;
                        }
                    }
                }
            }
        }

        /** The voxel index, laid out like the template's ({@code x + nx * (z + nz * y)}). */
        private int index(int x, int y, int z) {
            return x + dim[0] * (z + dim[2] * y);
        }
    }

    /** Counts looks in the order they are first seen (a tie goes to the first). */
    private static final class Tally {
        private Material[] looks = new Material[8];
        private int[] counts = new int[8];
        private int size;

        /** Starts a new count. */
        void clear() {
            size = 0;
        }

        /** Counts one more of {@code look}. */
        void add(Material look) {
            for (int k = 0; k < size; k++) {
                if (looks[k] == look) {
                    counts[k]++;
                    return;
                }
            }
            if (size == looks.length) {
                looks = Arrays.copyOf(looks, size * 2);
                counts = Arrays.copyOf(counts, size * 2);
            }
            looks[size] = look;
            counts[size++] = 1;
        }

        /** The most common look passing {@code test}, counted at least {@code min} times, or null. */
        Material best(Predicate<Material> test, int min) {
            Material best = null;
            int most = min - 1;
            for (int k = 0; k < size; k++) {
                if (counts[k] > most && test.test(looks[k])) {
                    best = looks[k];
                    most = counts[k];
                }
            }
            return best;
        }

        /** The most common look; {@code own} keeps its place on a tie. */
        Material mode(Material own) {
            Material best = own;
            int most = 0;
            for (int k = 0; k < size; k++) {
                if (looks[k] == own) {
                    most = counts[k];
                }
            }
            for (int k = 0; k < size; k++) {
                if (counts[k] > most) {
                    best = looks[k];
                    most = counts[k];
                }
            }
            return best;
        }
    }
}
