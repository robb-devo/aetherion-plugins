package de.aetherion.quests.talk;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A reply or the quest card beside the NPC, in the talk field's look ({@link TalkField}): an opaque ink body with
 * round corners inside a rim in the NPC's colour, the text on top. Rim and body are a few overlapping rectangles
 * that step the corners round (one colour each, so no overlap shows).
 * <p>
 * Everything hangs off one anchor (the entity location) and is placed by its transformation, so the pieces stay
 * glued together as they face the viewer. The text box's bottom edge sits on the anchor; the panel wraps the text
 * with even padding. Text is left-aligned in a box of a given width, so a column of replies shares one left edge.
 * <p>
 * It pops in like the talk field (a dot, eased out a hair past its size, settled), zooms a little and takes a
 * brighter tone under focus, and shrinks away at the end. {@link #rect()} is the drawn box, for an exact
 * crosshair test.
 */
final class RoundPanel {

    @FunctionalInterface
    interface Spawner {
        TextDisplay spawn(Location at, Consumer<TextDisplay> setup);
    }

    /** Panel px (the content brings a leading space of its own, so the text sits 7 px in, like the talk field). */
    private static final float PAD_X = 3f;
    /** Over the top row's capitals / under the last row's baseline. */
    private static final float PAD_TOP = 4f;
    private static final float PAD_BOTTOM = 4f;
    private static final float RIM = 1f;
    /** A row's baseline over the bottom of its 10 px line (capitals run 3..10, descenders down to 2). */
    private static final float BASELINE = 3f;

    /** Same corners as the talk field: rim radius 5, body radius 4 ({row from the edge, inset} in px). */
    private static final int[][] RIM_STEPS = {{0, 3}, {1, 1}, {3, 0}};
    private static final int[][] BODY_STEPS = {{0, 2}, {1, 1}, {2, 0}};

    /** Local +Z faces the viewer. */
    private static final float Z_RIM = -0.016f;
    private static final float Z_BODY = -0.010f;
    private static final float Z_TEXT = 0f;

    private static final float CLOSED = 0.02f;
    private static final float[] POP = {0.62f, 0.9f, 1.03f, 1f};
    private static final int[] POP_TICKS = {2, 2, 2, 3};

    private final Plugin plugin;
    private final float scale;
    private final TextDisplay[] rim;
    private final TextDisplay[] body;
    private final TextDisplay text;
    private int textPx = 1;
    private int boxPx = 1;
    private int lines = 1;
    /** Size now (1 = at rest) and the focus zoom on top of it. */
    private float k = CLOSED;
    private float zoom = 1f;
    private boolean open;
    private int gen;

    private RoundPanel(Plugin plugin, float scale, List<TextDisplay> parts) {
        this.plugin = plugin;
        this.scale = scale;
        int n = RIM_STEPS.length;
        int m = BODY_STEPS.length;
        this.rim = parts.subList(0, n).toArray(new TextDisplay[0]);
        this.body = parts.subList(n, n + m).toArray(new TextDisplay[0]);
        this.text = parts.get(n + m);
    }

    /** Spawn as a dot (invisible to everyone until {@link #show}). Null when a piece failed to spawn. */
    static RoundPanel open(Plugin plugin, Spawner spawner, Location at, float scale, Color edge, Color ink) {
        List<TextDisplay> parts = new ArrayList<>();
        Transformation dot = new Transformation(new Vector3f(), new AxisAngle4f(),
                new Vector3f(1.0E-4f, 1.0E-4f, 1f), new AxisAngle4f());
        for (int i = 0; i < RIM_STEPS.length; i++) {
            parts.add(rect(spawner, at, edge, dot));
        }
        for (int i = 0; i < BODY_STEPS.length; i++) {
            parts.add(rect(spawner, at, ink, dot));
        }
        parts.add(spawner.spawn(at, d -> {
            TalkChrome.base(d);
            d.setAlignment(TextDisplay.TextAlignment.LEFT);
            d.setLineWidth(1000);
            d.setBackgroundColor(TalkChrome.none());
            d.setTransformation(TalkChrome.scaled(1.0E-4f));
        }));
        for (TextDisplay part : parts) {
            if (part == null) {
                for (TextDisplay other : parts) {
                    if (other != null && other.isValid()) {
                        other.remove();
                    }
                }
                return null;
            }
        }
        return new RoundPanel(plugin, scale, parts);
    }

    private static TextDisplay rect(Spawner spawner, Location at, Color color, Transformation start) {
        return spawner.spawn(at, d -> {
            TalkChrome.base(d);
            d.setShadowed(false);
            d.setLineWidth(400);
            d.setBackgroundColor(color);
            d.text(Component.text(" "));
            d.setTransformation(start);
        });
    }

    /** Opaque colour of {@code c}. */
    static Color solid(TextColor c) {
        return Color.fromARGB(255, c.red(), c.green(), c.blue());
    }

    /* =====================================================================
     * Geometry (blocks about the anchor, local axes; 1 px = PX * scale)
     * ===================================================================== */

    /** Top of the panel (rim included) over the anchor, for {@code lines} rows at {@code scale}. */
    static float topOver(int lines, float scale) {
        return (TalkChrome.LINE_PX * Math.max(1, lines) + PAD_TOP + RIM) * TalkChrome.PX * scale;
    }

    /** Whole height (rim included) for {@code lines} rows at {@code scale}. */
    static float heightOf(int lines, float scale) {
        return topOver(lines, scale) + (PAD_BOTTOM + RIM - BASELINE) * TalkChrome.PX * scale;
    }

    /** Middle of the panel over the anchor, for {@code lines} rows at {@code scale}. */
    static float midOver(int lines, float scale) {
        return topOver(lines, scale) - heightOf(lines, scale) / 2f;
    }

    /** Whole width (rim included) for a text box {@code boxPx} wide at {@code scale}. */
    static float widthOf(int boxPx, float scale) {
        return (Math.max(1, boxPx) - 1 + 2 * PAD_X + 2 * RIM) * TalkChrome.PX * scale;
    }

    private float f() {
        return TalkChrome.PX * scale;
    }

    /** Body (inside the rim). */
    private float w() {
        return (boxPx - 1 + 2 * PAD_X) * f();
    }

    private float h() {
        return (TalkChrome.LINE_PX * lines - BASELINE + PAD_TOP + PAD_BOTTOM) * f();
    }

    /** Centre of the panel about the anchor: the text's ink is centred half a px right of the box centre. */
    private float cx() {
        return 0.5f * f();
    }

    private float cy() {
        return (BASELINE - PAD_BOTTOM) * f() + h() / 2f;
    }

    /** The drawn box at rest (rim included), about the anchor in local blocks: {x0, y0, x1, y1}. */
    double[] rect() {
        float ow = w() + 2 * RIM * f();
        float oh = h() + 2 * RIM * f();
        return new double[] {cx() - ow / 2f, cy() - oh / 2f, cx() + ow / 2f, cy() + oh / 2f};
    }

    /**
     * A " " display's background spans X -2..3, Y 0..11 text px about its origin: stretch it to {@code w} x {@code h}
     * blocks and shift it so its centre lands on ({@code x}, {@code y}).
     */
    private static Transformation rectAt(float x, float y, float w, float h, float z) {
        float sx = Math.max(1.0E-4f, w / (5f * TalkChrome.PX));
        float sy = Math.max(1.0E-4f, h / (11f * TalkChrome.PX));
        return new Transformation(
                new Vector3f(x - 0.5f * TalkChrome.PX * sx, y - 5.5f * TalkChrome.PX * sy, z),
                new AxisAngle4f(), new Vector3f(sx, sy, 1f), new AxisAngle4f());
    }

    /** The whole panel at {@code size} of its rest size, scaled about its centre. */
    private void pose(float size, int ticks) {
        k = size;
        float s = Math.max(1.0E-4f, size * zoom);
        float f = f();
        float x = cx();
        float y = cy();
        float w = w();
        float h = h();
        float ow = w + 2f * RIM * f;
        float oh = h + 2f * RIM * f;
        for (int i = 0; i < rim.length; i++) {
            TalkChrome.animate(rim[i], rectAt(x, y,
                    s * (ow - 2f * RIM_STEPS[i][1] * f), s * (oh - 2f * RIM_STEPS[i][0] * f), Z_RIM), ticks);
        }
        for (int i = 0; i < body.length; i++) {
            TalkChrome.animate(body[i], rectAt(x, y,
                    s * (w - 2f * BODY_STEPS[i][1] * f), s * (h - 2f * BODY_STEPS[i][0] * f), Z_BODY), ticks);
        }
        // Left-aligned in the box: the text box is centred on the anchor, so shift it by the width it lacks.
        float tx = 0.5f * (textPx - boxPx) * f;
        float sc = Math.max(1.0E-4f, scale * s);
        TalkChrome.animate(text, new Transformation(
                new Vector3f(x + s * (tx - x), y + s * (0f - y), Z_TEXT), new AxisAngle4f(),
                new Vector3f(sc, sc, sc), new AxisAngle4f()), ticks);
    }

    /* =====================================================================
     * Life
     * ===================================================================== */

    boolean valid() {
        return text != null && text.isValid();
    }

    void show(Player player) {
        if (player == null) {
            return;
        }
        for (TextDisplay part : parts()) {
            if (part != null && part.isValid()) {
                player.showEntity(plugin, part);
            }
        }
    }

    /**
     * New content: {@code textPx} wide (widest row), left-aligned in a box {@code boxPx} wide, {@code lines} rows.
     * An open panel takes the new size at once (focus states keep the size; the box is fixed per column).
     */
    void content(Component page, int textPx, int boxPx, int lines) {
        if (!valid()) {
            return;
        }
        this.textPx = Math.max(1, textPx);
        this.boxPx = Math.max(this.textPx, Math.max(1, boxPx));
        this.lines = Math.max(1, lines);
        text.text(page);
        if (open) {
            pose(k, 0);
        }
    }

    /** Rim and body colours (focus, armed), faded over {@code ticks}. */
    void tone(Color edge, Color ink, int ticks) {
        for (TextDisplay part : rim) {
            fade(part, edge, ticks);
        }
        for (TextDisplay part : body) {
            fade(part, ink, ticks);
        }
    }

    private static void fade(TextDisplay d, Color color, int ticks) {
        if (d == null || !d.isValid() || color.equals(d.getBackgroundColor())) {
            return;
        }
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(0, ticks));
        d.setBackgroundColor(color);
    }

    /** Focus zoom on top of the rest size (1 = none). */
    void zoom(float factor, int ticks) {
        if (Math.abs(factor - zoom) < 1.0E-4f) {
            return;
        }
        gen++;
        zoom = factor;
        if (open) {
            pose(1f, ticks);
        }
    }

    /** Pop in after {@code delay} ticks: a dot, eased out a hair past full size, then settled. */
    void bloom(int delay) {
        if (open || !valid()) {
            return;
        }
        open = true;
        final int g = ++gen;
        long at = Math.max(0, delay);
        for (int i = 0; i < POP.length; i++) {
            final float size = POP[i];
            final int ticks = POP_TICKS[i];
            later(at, () -> {
                if (g == gen) {
                    pose(size, ticks);
                }
            });
            at += ticks;
        }
    }

    /** Quick bump and settle (the player clicked the NPC instead of a reply). */
    void nudge(float factor) {
        if (!open || !valid()) {
            return;
        }
        final int g = ++gen;
        pose(factor, 2);
        later(3, () -> {
            if (g == gen) {
                pose(1f, 3);
            }
        });
    }

    /** Shrink away (optionally sliding toward {@code tuck}) and remove. */
    void collapse(Location tuck) {
        final int g = ++gen;
        open = false;
        if (!valid()) {
            kill();
            return;
        }
        pose(0.82f, 2);
        later(2, () -> {
            if (g == gen) {
                pose(CLOSED, 2);
            }
        });
        if (tuck != null) {
            teleport(tuck);
        }
        later(5, this::kill);
    }

    void teleport(Location to) {
        if (to == null) {
            return;
        }
        for (TextDisplay part : parts()) {
            if (part != null && part.isValid() && to.getWorld() == part.getWorld()) {
                part.teleport(to);
            }
        }
    }

    Location location() {
        return valid() ? text.getLocation() : null;
    }

    void kill() {
        for (TextDisplay part : parts()) {
            if (part != null && part.isValid()) {
                part.remove();
            }
        }
    }

    private List<TextDisplay> parts() {
        List<TextDisplay> all = new ArrayList<>(List.of(rim));
        all.addAll(List.of(body));
        all.add(text);
        return all;
    }

    private void later(long ticks, Runnable task) {
        if (ticks <= 0) {
            task.run();
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, task, ticks);
    }
}
