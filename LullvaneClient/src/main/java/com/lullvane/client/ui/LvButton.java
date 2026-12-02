package com.lullvane.client.ui;

import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;

import java.util.function.Supplier;

/** A button: gold (primary), dark glass (secondary) or text only (ghost), with an optional icon and second line. */
public class LvButton extends LvWidget {
    public enum Style { PRIMARY, SECONDARY, GHOST }

    public enum Align { LEFT, CENTER }

    private final Style style;
    private final Runnable action;
    public String label;
    public LvAssets.Icon icon;
    public Align align = Align.LEFT;
    /** Design font size of the label. */
    public float fontSize = 20f;
    /** A second, smaller line under the label (for "Join Lullvane": the live status). */
    public Supplier<String> subline;
    /** Colour of the dot before the second line; 0 for no dot. */
    public Supplier<Integer> sublineDot;

    public LvButton(Style style, String label, Runnable action) {
        this.style = style;
        this.label = label;
        this.action = action;
    }

    public LvButton icon(LvAssets.Icon icon) {
        this.icon = icon;
        return this;
    }

    public LvButton center() {
        this.align = Align.CENTER;
        return this;
    }

    public LvButton font(float designSize) {
        this.fontSize = designSize;
        return this;
    }

    public LvButton subline(Supplier<String> text, Supplier<Integer> dot) {
        this.subline = text;
        this.sublineDot = dot;
        return this;
    }

    @Override
    public String narration() {
        String sub = subline != null ? subline.get() : null;
        return sub == null || sub.isEmpty() ? label : label + ", " + sub;
    }

    @Override
    protected void onClick(double mx, double my) {
        LvUi.click();
        if (action != null) {
            action.run();
        }
    }

    @Override
    protected void draw(GuiGraphics g, double mx, double my, float dt) {
        float u = LvUi.unit();
        float bx = x + offsetX;
        float r = Math.min(h / 2f, 12f * u);
        float lift = style == Style.PRIMARY ? hover * 2f * u : 0f;
        float by = y - lift;

        int textColor;
        int iconColor;
        int subColor;
        switch (style) {
            case PRIMARY -> {
                // soft shadow, then the gold body
                for (int i = 3; i >= 1; i--) {
                    float s = i * 2.2f * u;
                    LvDraw.roundRect(g, bx - s * 0.5f, by + s * 0.9f, w + s, h + s * 0.4f, r + s, a(0x22000000, 1f));
                }
                if (hover > 0.01f) {
                    LvDraw.roundRect(g, bx - 3f * u, by - 3f * u, w + 6f * u, h + 6f * u, r + 3f * u, a(LvDraw.alpha(LvUi.GOLD_HI, 0.35f * hover)));
                }
                int left = LvDraw.lerp(LvUi.GOLD_HI, 0xFFFFF0C8, hover * 0.6f);
                int right = LvDraw.lerp(LvUi.GOLD, LvUi.GOLD_HI, hover * 0.5f);
                LvDraw.roundRect(g, bx, by, w, h, r, a(left), a(right));
                // a thin highlight along the top edge
                LvDraw.rect(g, bx + r, by + 1f * u, bx + w - r, by + 2f * u, a(0x66FFFFFF));
                if (press > 0.01f) {
                    LvDraw.roundRect(g, bx, by, w, h, r, a(LvDraw.alpha(0xFFFFFFFF, press * 0.35f)));
                }
                textColor = a(LvUi.INK);
                iconColor = a(LvUi.INK);
                subColor = a(LvDraw.alpha(LvUi.INK, 0.78f));
            }
            case SECONDARY -> {
                LvDraw.roundRect(g, bx, by, w, h, r, a(LvDraw.lerp(LvUi.GLASS, LvUi.GLASS_HOVER, hover)));
                LvDraw.roundOutline(g, bx, by, w, h, r, Math.max(1f, u), a(LvDraw.lerp(LvUi.LINE, 0x80FFDC85, hover)));
                if (hover > 0.01f) {
                    float barH = (h - 2f * r * 0.6f) * hover;
                    LvDraw.roundRect(g, bx + 5f * u, by + (h - barH) / 2f, 3f * u, barH, 1.5f * u, a(LvUi.GOLD, hover));
                }
                if (press > 0.01f) {
                    LvDraw.roundRect(g, bx, by, w, h, r, a(LvDraw.alpha(0xFFFFFFFF, press * 0.18f)));
                }
                textColor = a(LvDraw.lerp(LvUi.TEXT, 0xFFFFFFFF, hover));
                iconColor = a(LvDraw.lerp(LvUi.TEXT_DIM, LvUi.GOLD_HI, hover));
                subColor = a(LvUi.TEXT_DIM);
            }
            default -> {
                if (hover > 0.01f) {
                    LvDraw.roundRect(g, bx, by, w, h, r, a(LvDraw.alpha(0x30FFFFFF, hover)));
                }
                textColor = a(LvDraw.lerp(LvUi.TEXT_DIM, LvUi.TEXT, hover));
                iconColor = textColor;
                subColor = a(LvUi.TEXT_FAINT);
            }
        }

        int fpx = LvUi.fs(fontSize);
        LvText.Face face = style == Style.GHOST ? LvText.Face.REGULAR : LvText.Face.BOLD;
        String sub = subline != null ? subline.get() : null;
        int subPx = LvUi.fs(fontSize * 0.68f);
        float iconSize = style == Style.PRIMARY && sub != null ? Math.min(h * 0.46f, 34f * u) : Math.min(h * 0.46f, fpx * 1.15f);
        float pad = style == Style.GHOST ? 10f * u : (style == Style.PRIMARY ? 22f * u : 20f * u);
        float slide = style == Style.SECONDARY ? hover * 4f * u : 0f;

        float textBlockH = LvText.capHeight(face, fpx) + (sub != null ? subPx * 1.45f : 0f);
        float contentW = LvText.width(face, fpx, label) + (icon != null ? iconSize + 14f * u : 0f);
        float cx = align == Align.CENTER ? bx + (w - contentW) / 2f : bx + pad + slide;
        float midY = by + h / 2f;

        if (icon != null) {
            if (style == Style.PRIMARY && sub != null) {
                // the play icon sits in a darker disc
                float d = iconSize * 1.55f;
                LvDraw.dot(g, cx + d / 2f, midY, d / 2f, a(LvDraw.alpha(LvUi.INK, 0.14f)));
                LvDraw.icon(g, icon, cx + (d - iconSize) / 2f + iconSize * 0.06f, midY - iconSize / 2f, iconSize, iconColor);
                cx += d + 16f * u;
            } else {
                LvDraw.icon(g, icon, cx, midY - iconSize / 2f, iconSize, iconColor);
                cx += iconSize + 14f * u;
            }
        }
        float maxText = bx + w - pad - cx;
        String shown = LvText.fit(face, fpx, label, maxText);
        float capTop = midY - textBlockH / 2f;
        float lineTop = capTop - (LvText.ascent(face, fpx) - LvText.capHeight(face, fpx));
        LvText.draw(g, face, fpx, shown, cx, lineTop, textColor);
        if (sub != null) {
            float subTop = capTop + LvText.capHeight(face, fpx) + subPx * 0.45f;
            float subLineTop = subTop - (LvText.ascent(LvText.Face.REGULAR, subPx) - LvText.capHeight(LvText.Face.REGULAR, subPx));
            float sx = cx;
            Integer dot = sublineDot != null ? sublineDot.get() : null;
            if (dot != null && dot != 0) {
                float dr = Math.max(3f, subPx * 0.28f);
                float dy = subTop + LvText.capHeight(LvText.Face.REGULAR, subPx) / 2f;
                LvDraw.dot(g, sx + dr, dy, dr * 2.2f, a(LvDraw.alpha(dot, 0.25f)));
                LvDraw.dot(g, sx + dr, dy, dr, a(dot));
                sx += dr * 2f + 8f * u;
            }
            LvText.draw(g, LvText.Face.REGULAR, subPx, LvText.fit(LvText.Face.REGULAR, subPx, sub, bx + w - pad - sx), sx, subLineTop, subColor);
        }
    }
}
