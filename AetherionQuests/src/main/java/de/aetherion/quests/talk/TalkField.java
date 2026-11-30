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
 * The talk field: a dark panel with round corners that pops out of the NPC's badge ({@link NpcBadge}) and holds
 * what the NPC says.
 * <p>
 * Everything shares the badge's anchor (the capsule's bottom edge) and is placed by its transformation, so the
 * pieces stay glued together as they face the viewer. The field's bottom edge runs through the middle of the
 * capsule, which sits on it like a name tab; the text starts right over the capsule. Layers, back to front: the rim
 * in the NPC's colour, the ink body, the text; the capsule (shared, z 0) is in front of all of them. Rim and body are
 * opaque, each a few overlapping rectangles that step the corners round (one colour each, so no overlap shows).
 * <p>
 * It opens as a dot in the middle of the badge and pops out of it (fast, easing out, a hair past its size, then
 * settling), resizes between pages, and shrinks back into the badge's middle at the end. A speaker without a badge
 * of ours gets a capsule of its own as part of the field.
 */
final class TalkField {

    @FunctionalInterface
    interface Spawner {
        TextDisplay spawn(Location at, Consumer<TextDisplay> setup);
    }

    /** Field px: text to the side edges, top row to the top edge, rim. */
    private static final float PAD_X = 7f;
    private static final float PAD_TOP = 5f;
    private static final float RIM = 1f;
    /** A short line still leaves this much room beside the capsule (field px each side). */
    private static final float BADGE_ROOM = 10f;

    /**
     * Round corners, as {row from the edge, inset of that row and every row after it} in field px: the rim's outer
     * corner (radius 5) and, one px further in, the body's (radius 4).
     */
    private static final int[][] RIM_STEPS = {{0, 3}, {1, 1}, {3, 0}};
    private static final int[][] BODY_STEPS = {{0, 2}, {1, 1}, {2, 0}};

    /** Behind the capsule (z 0); local +Z faces the viewer. */
    private static final float Z_RIM = -0.028f;
    private static final float Z_BODY = -0.022f;
    private static final float Z_TEXT = -0.012f;

    /** Size along the pop out of the badge's middle: a dot, then eased out a hair past full size, then settled. */
    private static final float CLOSED = 0.02f;
    private static final float[] POP = {0.62f, 0.9f, 1.03f, 1f};
    private static final int[] POP_TICKS = {2, 2, 2, 3};
    /** Ticks: resizing between pages. */
    private static final int RESIZE = 3;

    private final Plugin plugin;
    private final float scale;
    private final int badgePx;
    private final TextDisplay[] rim;
    private final TextDisplay[] body;
    private final TextDisplay text;
    private final TextDisplay tabCapsule;
    private final TextDisplay tabLabel;
    private int widthPx;
    private int lines = 1;
    private boolean open;
    private int gen;

    private TalkField(Plugin plugin, float scale, int badgePx, List<TextDisplay> parts) {
        this.plugin = plugin;
        this.scale = scale;
        this.badgePx = badgePx;
        int n = RIM_STEPS.length;
        int m = BODY_STEPS.length;
        this.rim = parts.subList(0, n).toArray(new TextDisplay[0]);
        this.body = parts.subList(n, n + m).toArray(new TextDisplay[0]);
        this.text = parts.get(n + m);
        this.tabCapsule = parts.size() > n + m + 1 ? parts.get(n + m + 1) : null;
        this.tabLabel = parts.size() > n + m + 2 ? parts.get(n + m + 2) : null;
    }

    /**
     * Spawn as a dot in the middle of the badge at {@code anchor} (invisible to everyone until {@link #show}).
     * {@code badgePx}: width of the shared capsule it grows out of; {@code tab} non-null = no shared badge, bring
     * this one along. Null when a piece failed to spawn.
     */
    static TalkField open(Plugin plugin, Spawner spawner, Location anchor, float scale, TextColor accent,
                          int badgePx, NpcBadge.Spec tab) {
        TextColor tint = accent == null ? TalkChrome.QUEST : accent;
        int width = tab != null ? tab.widthPx() : Math.max(14, badgePx);
        TextColor edge = TalkChrome.mix(tint, TalkChrome.INK, 0.22);
        Color edgeColor = Color.fromARGB(255, edge.red(), edge.green(), edge.blue());
        Color inkColor = TalkChrome.ink(255);
        List<TextDisplay> parts = new ArrayList<>();
        for (int i = 0; i < RIM_STEPS.length; i++) {
            parts.add(rect(spawner, anchor, edgeColor, dot(Z_RIM)));
        }
        for (int i = 0; i < BODY_STEPS.length; i++) {
            parts.add(rect(spawner, anchor, inkColor, dot(Z_BODY)));
        }
        parts.add(spawner.spawn(anchor, d -> {
            TalkChrome.base(d);
            d.setAlignment(TextDisplay.TextAlignment.LEFT);
            d.setLineWidth(1000);
            d.setBackgroundColor(TalkChrome.none());
            d.setTransformation(textAt(scale, CLOSED));
        }));
        if (tab != null) {
            parts.add(spawner.spawn(anchor, d -> {
                NpcBadge.styleCapsule(d);
                d.text(tab.capsule());
                d.setTransformation(NpcBadge.capsuleAt());
            }));
            parts.add(spawner.spawn(anchor, d -> {
                NpcBadge.styleLabel(d);
                d.text(tab.label());
                d.setTransformation(NpcBadge.labelAt());
            }));
        }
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
        return new TalkField(plugin, scale, width, parts);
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

    /* =====================================================================
     * Geometry (blocks over the anchor)
     * ===================================================================== */

    /** One badge px. */
    private static float u() {
        return TalkChrome.PX * TalkChrome.BADGE_SCALE;
    }

    /** One field px. */
    private float f() {
        return TalkChrome.PX * scale;
    }

    /** The field's bottom edge: the capsule's middle line. */
    static float bottom() {
        return NpcBadge.MID_PX * u();
    }

    /** The middle of the badge, where the field pops out of and shrinks back into. */
    private static float popX() {
        return 0.5f * u();
    }

    /** Bottom of the text box: the capsule's top edge (the lowest descender clears it by 2 px). */
    private static float textY() {
        return NpcBadge.HEIGHT_PX * u();
    }

    /** Field height for {@code lines} rows. */
    float height() {
        return textY() + (TalkChrome.LINE_PX * lines + PAD_TOP) * f() - bottom();
    }

    /** Field width for the widest row; never narrower than the capsule plus a little room. */
    float width() {
        return Math.max((widthPx - 1 + 2 * PAD_X) * f(), badgePx * u() + 2 * BADGE_ROOM * f());
    }

    /** The middle of the field, over the anchor (where a listener looks). */
    float centerY() {
        return bottom() + height() / 2f;
    }

    /**
     * A " " display's background spans X -2..3, Y 0..11 text px about its origin: stretch it to {@code w} x {@code h}
     * blocks and shift it so its centre lands on ({@code cx}, {@code cy}).
     */
    private static Transformation rectAt(float cx, float cy, float w, float h, float z) {
        float sx = Math.max(1.0E-4f, w / (5f * TalkChrome.PX));
        float sy = Math.max(1.0E-4f, h / (11f * TalkChrome.PX));
        return new Transformation(
                new Vector3f(cx - 0.5f * TalkChrome.PX * sx, cy - 5.5f * TalkChrome.PX * sy, z),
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

    /**
     * Rim and body at {@code k} of the current size, scaled about the badge's middle (so every step of a pop or a
     * shrink is the same field, only smaller).
     */
    private void shape(float k, int ticks) {
        float f = f();
        float w = width();
        float h = height();
        float cx = popX() + k * (0.5f * f - popX());
        float cy = bottom() + k * (h / 2f);
        float ow = w + 2f * RIM * f;
        float oh = h + 2f * RIM * f;
        for (int i = 0; i < rim.length; i++) {
            TalkChrome.animate(rim[i], rectAt(cx, cy,
                    k * (ow - 2f * RIM_STEPS[i][1] * f), k * (oh - 2f * RIM_STEPS[i][0] * f), Z_RIM), ticks);
        }
        for (int i = 0; i < body.length; i++) {
            TalkChrome.animate(body[i], rectAt(cx, cy,
                    k * (w - 2f * BODY_STEPS[i][1] * f), k * (h - 2f * BODY_STEPS[i][0] * f), Z_BODY), ticks);
        }
    }

    /** The whole field, text included, at {@code k} of its size. */
    private void pose(float k, int ticks) {
        shape(k, ticks);
        TalkChrome.animate(text, textAt(scale, k), ticks);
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

    void hide(Player player) {
        if (player == null) {
            return;
        }
        for (TextDisplay part : parts()) {
            if (part != null && part.isValid()) {
                player.hideEntity(plugin, part);
            }
        }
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
            // A page turn: the text steps out, the field takes the new page's size, the text comes back in
            // (it never pokes out of a field that is still resizing).
            final int g = ++gen;
            TalkChrome.animate(text, textAt(scale, CLOSED), 0);
            shape(1f, RESIZE);
            later(RESIZE, () -> {
                if (g == gen) {
                    TalkChrome.animate(text, textAt(scale, 1f), 2);
                }
            });
        }
    }

    /** Typewriter frames: the text only — the field keeps its size. */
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

    void teleport(Location anchor) {
        if (anchor == null) {
            return;
        }
        for (TextDisplay part : parts()) {
            if (part != null && part.isValid() && anchor.getWorld() == part.getWorld()) {
                part.teleport(anchor);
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
        all.add(tabCapsule);
        all.add(tabLabel);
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
