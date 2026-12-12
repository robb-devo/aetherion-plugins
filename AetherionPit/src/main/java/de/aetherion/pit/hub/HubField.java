package de.aetherion.pit.hub;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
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
 * The talk field for one reader: a dark panel with round corners that pops out of the NPC's badge
 * ({@link HubBadge}) and holds what the NPC says. The same field as AetherionQuests' {@code TalkField} (the hub has
 * no Quests, so it is repeated here): everything shares the badge's anchor and is placed by its transformation, the
 * field's bottom edge runs through the middle of the capsule, which sits on it like a name tab, the text starts right
 * over the capsule. Rim in the NPC's colour and ink body are opaque, each a few overlapping rectangles that step the
 * corners round.
 * <p>
 * It opens as a dot in the middle of the badge and pops out of it, resizes between pages, and shrinks back into the
 * badge at the end. Only its reader sees it.
 */
final class HubField {

    /** Field px: text to the side edges, top row to the top edge, rim. */
    private static final float PAD_X = 7f;
    private static final float PAD_TOP = 5f;
    private static final float RIM = 1f;
    /** A short line still leaves this much room beside the capsule (field px each side). */
    private static final float BADGE_ROOM = 10f;
    private static final int LINE_PX = 10;

    /** Round corners, as {row from the edge, inset of that row and every row after it} in field px. */
    private static final int[][] RIM_STEPS = {{0, 3}, {1, 1}, {3, 0}};
    private static final int[][] BODY_STEPS = {{0, 2}, {1, 1}, {2, 0}};

    /** Behind the capsule (z 0); local +Z faces the viewer. */
    private static final float Z_RIM = -0.028f;
    private static final float Z_BODY = -0.022f;
    private static final float Z_TEXT = -0.012f;

    private static final float CLOSED = 0.02f;
    private static final float[] POP = {0.62f, 0.9f, 1.03f, 1f};
    private static final int[] POP_TICKS = {2, 2, 2, 3};
    private static final int RESIZE = 3;

    private static final int INK_R = 30, INK_G = 22, INK_B = 16;
    static final TextColor INK = TextColor.color(INK_R, INK_G, INK_B);

    private final Plugin plugin;
    private final float scale;
    private final int badgePx;
    private final TextDisplay[] rim;
    private final TextDisplay[] body;
    private final TextDisplay text;
    private int widthPx;
    private int lines = 1;
    private boolean open;
    private int gen;

    private HubField(Plugin plugin, float scale, int badgePx, List<TextDisplay> parts) {
        this.plugin = plugin;
        this.scale = scale;
        this.badgePx = badgePx;
        int n = RIM_STEPS.length;
        int m = BODY_STEPS.length;
        this.rim = parts.subList(0, n).toArray(new TextDisplay[0]);
        this.body = parts.subList(n, n + m).toArray(new TextDisplay[0]);
        this.text = parts.get(n + m);
    }

    /** The text colour of the field's own ink: what is not typed yet is drawn in it, so the box keeps its size. */
    static TextColor inkText(TextColor accent) {
        return HubBadge.mix(TextColor.color(INK_R + 5, INK_G + 5, INK_B + 6), accent == null ? INK : accent, 0.06);
    }

    /**
     * Spawn as a dot in the middle of the badge at {@code anchor}, shown to {@code viewer} only. {@code badgePx}:
     * width of the capsule it grows out of. Null when a piece failed to spawn.
     */
    static HubField open(Plugin plugin, Player viewer, Location anchor, float scale, TextColor accent, int badgePx) {
        TextColor tint = accent == null ? TextColor.color(0xF5C451) : accent;
        TextColor edge = HubBadge.mix(tint, INK, 0.22);
        Color edgeColor = Color.fromARGB(255, edge.red(), edge.green(), edge.blue());
        Color inkColor = Color.fromARGB(255, INK_R, INK_G, INK_B);
        List<TextDisplay> parts = new ArrayList<>();
        for (int i = 0; i < RIM_STEPS.length; i++) {
            parts.add(rect(anchor, edgeColor, dot(Z_RIM)));
        }
        for (int i = 0; i < BODY_STEPS.length; i++) {
            parts.add(rect(anchor, inkColor, dot(Z_BODY)));
        }
        parts.add(spawn(anchor, d -> {
            d.setShadowed(true);
            d.setAlignment(TextDisplay.TextAlignment.LEFT);
            d.setLineWidth(1000);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setTransformation(textAt(scale, CLOSED));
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
        for (TextDisplay part : parts) {
            viewer.showEntity(plugin, part);
        }
        return new HubField(plugin, scale, Math.max(14, badgePx), parts);
    }

    private static TextDisplay spawn(Location at, Consumer<TextDisplay> setup) {
        try {
            return at.getWorld().spawn(at, TextDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.addScoreboardTag(HubPanel.TAG);
                d.setBillboard(Display.Billboard.CENTER);
                d.setSeeThrough(false);
                d.setDefaultBackground(false);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setViewRange(0.5f);
                setup.accept(d);
            });
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static TextDisplay rect(Location at, Color color, Transformation start) {
        return spawn(at, d -> {
            d.setShadowed(false);
            d.setLineWidth(400);
            d.setBackgroundColor(color);
            d.text(Component.text(" "));
            d.setTransformation(start);
        });
    }

    /* =====================================================================
     * Geometry (blocks over the anchor)
     * ===================================================================== */

    /** One badge px. */
    private static float u() {
        return HubBadge.PX * HubBadge.SCALE;
    }

    /** One field px. */
    private float f() {
        return HubBadge.PX * scale;
    }

    /** The field's bottom edge: the capsule's middle line. */
    private static float bottom() {
        return HubBadge.MID_PX * u();
    }

    /** The middle of the badge, where the field pops out of and shrinks back into. */
    private static float popX() {
        return 0.5f * u();
    }

    /** Bottom of the text box: the capsule's top edge. */
    private static float textY() {
        return HubBadge.HEIGHT_PX * u();
    }

    private float height() {
        return textY() + (LINE_PX * lines + PAD_TOP) * f() - bottom();
    }

    private float width() {
        return Math.max((widthPx - 1 + 2 * PAD_X) * f(), badgePx * u() + 2 * BADGE_ROOM * f());
    }

    /**
     * A " " display's background spans X -2..3, Y 0..11 text px about its origin: stretch it to {@code w} x {@code h}
     * blocks and shift it so its centre lands on ({@code cx}, {@code cy}).
     */
    private static Transformation rectAt(float cx, float cy, float w, float h, float z) {
        float sx = Math.max(1.0E-4f, w / (5f * HubBadge.PX));
        float sy = Math.max(1.0E-4f, h / (11f * HubBadge.PX));
        return new Transformation(
                new Vector3f(cx - 0.5f * HubBadge.PX * sx, cy - 5.5f * HubBadge.PX * sy, z),
                new AxisAngle4f(), new Vector3f(sx, sy, 1f), new AxisAngle4f());
    }

    /** Closed: a dot in the middle of the badge, behind the capsule. */
    private static Transformation dot(float z) {
        float u = u();
        return rectAt(popX(), bottom(), CLOSED * 20f * u, CLOSED * 10f * u, z);
    }

    /** The text at {@code k} of its size, drawn towards the badge's middle as it shrinks. */
    private static Transformation textAt(float scale, float k) {
        float s = Math.max(1.0E-4f, scale * k);
        float x = popX() * (1f - k);
        float y = bottom() + k * (textY() - bottom());
        return new Transformation(new Vector3f(x, y, Z_TEXT), new AxisAngle4f(),
                new Vector3f(s, s, s), new AxisAngle4f());
    }

    /** Rim and body at {@code k} of the current size, scaled about the badge's middle. */
    private void shape(float k, int ticks) {
        float f = f();
        float w = width();
        float h = height();
        float cx = popX() + k * (0.5f * f - popX());
        float cy = bottom() + k * (h / 2f);
        float ow = w + 2f * RIM * f;
        float oh = h + 2f * RIM * f;
        for (int i = 0; i < rim.length; i++) {
            animate(rim[i], rectAt(cx, cy,
                    k * (ow - 2f * RIM_STEPS[i][1] * f), k * (oh - 2f * RIM_STEPS[i][0] * f), Z_RIM), ticks);
        }
        for (int i = 0; i < body.length; i++) {
            animate(body[i], rectAt(cx, cy,
                    k * (w - 2f * BODY_STEPS[i][1] * f), k * (h - 2f * BODY_STEPS[i][0] * f), Z_BODY), ticks);
        }
    }

    /** The whole field, text included, at {@code k} of its size. */
    private void pose(float k, int ticks) {
        shape(k, ticks);
        animate(text, textAt(scale, k), ticks);
    }

    private static void animate(Display d, Transformation to, int ticks) {
        if (d == null || !d.isValid()) {
            return;
        }
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(0, ticks));
        d.setTransformation(to);
    }

    /* =====================================================================
     * Life
     * ===================================================================== */

    boolean valid() {
        return text != null && text.isValid();
    }

    /**
     * New page. {@code widthPx} / {@code lines}: the box the fully typed text makes (widest row in px, rows),
     * so the field is sized once per page and never moves while the page types out.
     */
    void content(Component page, int widthPx, int lines) {
        if (!valid()) {
            return;
        }
        this.widthPx = Math.max(1, widthPx);
        this.lines = Math.max(1, lines);
        text.text(page);
        if (open) {
            // A page turn: the text steps out, the field takes the new page's size, the text comes back in.
            final int g = ++gen;
            animate(text, textAt(scale, CLOSED), 0);
            shape(1f, RESIZE);
            later(RESIZE, () -> {
                if (g == gen) {
                    animate(text, textAt(scale, 1f), 2);
                }
            });
        }
    }

    /** Typewriter frames: the text only. */
    void body(Component page) {
        if (valid()) {
            text.text(page);
        }
    }

    /** Pop out of the badge's middle: fast at first, easing out a hair past full size, then settling. */
    void bloom() {
        if (open || !valid()) {
            return;
        }
        open = true;
        final int g = ++gen;
        long at = 1;
        for (int i = 0; i < POP.length; i++) {
            final float k = POP[i];
            final int ticks = POP_TICKS[i];
            later(at, () -> {
                if (g == gen) {
                    pose(k, ticks);
                }
            });
            at += ticks;
        }
    }

    /** Shrink back into the badge's middle (slow, then quick), then go. */
    void collapse() {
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
        later(5, this::kill);
    }

    void kill() {
        gen++;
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
