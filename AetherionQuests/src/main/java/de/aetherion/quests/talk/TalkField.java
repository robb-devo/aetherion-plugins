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
 * The talk field: a dark panel that grows out of the NPC's badge ({@link NpcBadge}) and holds what the NPC says.
 * <p>
 * Everything shares the badge's anchor (the capsule's bottom edge) and is placed by its transformation, so the
 * pieces stay glued together as they face the viewer. The field's bottom edge runs through the middle of the
 * capsule, which sits on it like a name tab; the text starts right over the capsule. Layers, back to front: a soft
 * shadow, the rim in the NPC's colour, the ink body, a faint sheen under the top edge, then the text. The capsule
 * (shared, z 0) is in front of all of them.
 * <p>
 * It opens collapsed behind the capsule and grows out of it once the first line is there, resizes between pages,
 * and folds back into the capsule at the end. A speaker without a badge of ours (a guest with its own nametag)
 * gets a capsule of its own as part of the field.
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
    /** Shadow offset (field px, down and to the right). */
    private static final float SHADOW = 1.5f;

    /** Behind the capsule (z 0); local +Z faces the viewer. */
    private static final float Z_SHADOW = -0.034f;
    private static final float Z_RIM = -0.028f;
    private static final float Z_BODY = -0.022f;
    private static final float Z_SHEEN = -0.018f;
    private static final float Z_TEXT = -0.012f;

    /** Ticks: growing out of the capsule, resizing between pages, folding back. */
    private static final int GROW = 4;
    private static final int RESIZE = 3;
    private static final int FOLD = 3;
    private static final float COLLAPSED = 0.01f;

    private final Plugin plugin;
    private final float scale;
    private final int badgePx;
    private final TextDisplay shadow;
    private final TextDisplay rim;
    private final TextDisplay body;
    private final TextDisplay sheen;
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
        this.shadow = parts.get(0);
        this.rim = parts.get(1);
        this.body = parts.get(2);
        this.sheen = parts.get(3);
        this.text = parts.get(4);
        this.tabCapsule = parts.size() > 5 ? parts.get(5) : null;
        this.tabLabel = parts.size() > 6 ? parts.get(6) : null;
    }

    /**
     * Spawn collapsed behind the badge at {@code anchor} (invisible to everyone until {@link #show}).
     * {@code badgePx}: width of the shared capsule it grows out of; {@code tab} non-null = no shared badge,
     * bring this one along. {@code alpha}: body strength. Null when a piece failed to spawn.
     */
    static TalkField open(Plugin plugin, Spawner spawner, Location anchor, float scale, TextColor accent,
                          int badgePx, NpcBadge.Spec tab, int alpha) {
        TextColor tint = accent == null ? TalkChrome.QUEST : accent;
        int width = tab != null ? tab.widthPx() : Math.max(14, badgePx);
        Transformation start = folded(width);
        List<TextDisplay> parts = new ArrayList<>();
        parts.add(rect(spawner, anchor, Color.fromARGB(56, 0, 0, 0), start));
        TextColor edge = TalkChrome.mix(tint, TalkChrome.INK, 0.22);
        parts.add(rect(spawner, anchor, Color.fromARGB(232, edge.red(), edge.green(), edge.blue()), start));
        parts.add(rect(spawner, anchor, TalkChrome.ink(alpha), start));
        parts.add(rect(spawner, anchor, Color.fromARGB(70, tint.red(), tint.green(), tint.blue()), start));
        parts.add(spawner.spawn(anchor, d -> {
            TalkChrome.base(d);
            d.setAlignment(TextDisplay.TextAlignment.LEFT);
            d.setLineWidth(1000);
            d.setBackgroundColor(TalkChrome.none());
            d.setTransformation(textAt(scale, COLLAPSED));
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

    /** Collapsed: a small slab hidden behind the middle of a capsule {@code capsulePx} wide. */
    private static Transformation folded(int capsulePx) {
        float u = u();
        return rectAt(0.5f * u, NpcBadge.MID_PX * u, Math.max(2f, capsulePx - 6f) * u, 7f * u, Z_BODY);
    }

    private static Transformation textAt(float scale, float k) {
        float s = Math.max(1.0E-4f, scale * k);
        return new Transformation(new Vector3f(0f, textY(), Z_TEXT), new AxisAngle4f(),
                new Vector3f(s, s, s), new AxisAngle4f());
    }

    /** Every layer at the current size. */
    private void layout(int ticks) {
        float f = f();
        float w = width();
        float h = height();
        float cx = 0.5f * f;
        float cy = bottom() + h / 2f;
        float ring = 2f * RIM * f;
        TalkChrome.animate(shadow, rectAt(cx + SHADOW * f, cy - SHADOW * f, w + ring, h + ring, Z_SHADOW), ticks);
        TalkChrome.animate(rim, rectAt(cx, cy, w + ring, h + ring, Z_RIM), ticks);
        TalkChrome.animate(body, rectAt(cx, cy, w, h, Z_BODY), ticks);
        TalkChrome.animate(sheen, rectAt(cx, bottom() + h - 1.5f * f, w - 2f * f, f, Z_SHEEN), ticks);
    }

    private void fold(int ticks) {
        Transformation start = folded(badgePx);
        for (TextDisplay layer : new TextDisplay[] {shadow, rim, body, sheen}) {
            TalkChrome.animate(layer, start, ticks);
        }
    }

    /* =====================================================================
     * Life
     * ===================================================================== */

    boolean valid() {
        return body != null && body.isValid();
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
            // (it never pokes out of a field that is still growing).
            final int g = ++gen;
            TalkChrome.animate(text, textAt(scale, COLLAPSED), 0);
            layout(RESIZE);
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

    /** Grow out of the capsule; the text follows a moment later. */
    void bloom() {
        if (open || !valid()) {
            return;
        }
        open = true;
        final int g = ++gen;
        later(1, () -> {
            if (g == gen) {
                layout(GROW);
            }
        });
        later(3, () -> {
            if (g == gen) {
                TalkChrome.animate(text, textAt(scale, 1f), 3);
            }
        });
    }

    /** Fold back into the capsule, then go. */
    void collapse() {
        gen++;
        open = false;
        if (!valid()) {
            kill();
            return;
        }
        TalkChrome.animate(text, textAt(scale, COLLAPSED), 2);
        fold(FOLD);
        later(FOLD + 1, this::kill);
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
        return valid() ? body.getLocation() : null;
    }

    void kill() {
        for (TextDisplay part : parts()) {
            if (part != null && part.isValid()) {
                part.remove();
            }
        }
    }

    private TextDisplay[] parts() {
        return new TextDisplay[] {shadow, rim, body, sheen, text, tabCapsule, tabLabel};
    }

    private void later(long ticks, Runnable task) {
        if (ticks <= 0) {
            task.run();
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, task, ticks);
    }
}
