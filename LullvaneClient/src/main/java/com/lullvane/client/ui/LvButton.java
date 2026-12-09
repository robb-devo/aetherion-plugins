package com.lullvane.client.ui;

import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;

import java.util.function.Supplier;

/**
 * A button. PRIMARY is the one filled button of a screen, SECONDARY a plain button with a hairline edge, ROW a line of a
 * menu list (text only; the pointer brings a brass marker to its left), GHOST a text link. One flat colour each: no
 * gradient, no shadow, nothing that lifts.
 */
public class LvButton extends LvWidget {
    public enum Style { PRIMARY, SECONDARY, ROW, GHOST }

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
        float r = LvUi.radius();
        float by = y;

        int textColor;
        int iconColor;
        int subColor;
        switch (style) {
            case PRIMARY -> {
                int fill = LvDraw.lerp(LvDraw.lerp(LvUi.GOLD, LvUi.GOLD_HI, hover), LvUi.GOLD_DEEP, press * 0.6f);
                LvDraw.roundRect(g, bx, by, w, h, r, a(fill));
                textColor = a(LvUi.INK);
                iconColor = a(LvUi.INK);
                subColor = a(LvDraw.alpha(LvUi.INK, 0.72f));
            }
            case SECONDARY -> {
                LvDraw.roundRect(g, bx, by, w, h, r, a(LvDraw.lerp(LvUi.GLASS, LvUi.GLASS_HOVER, Math.max(hover, press))));
                LvDraw.roundOutline(g, bx, by, w, h, r, LvUi.hair(), a(LvDraw.lerp(LvUi.LINE, LvUi.GOLD, hover)));
                textColor = a(LvDraw.lerp(LvUi.TEXT, 0xFFFFFFFF, hover));
                iconColor = a(LvDraw.lerp(LvUi.TEXT_DIM, LvUi.GOLD_HI, hover));
                subColor = a(LvUi.TEXT_DIM);
            }
            case ROW -> {
                if (hover > 0.01f) {
                    LvDraw.rect(g, bx, by, bx + w, by + h, a(LvDraw.alpha(LvUi.HOVER, hover)));
                    float barH = Math.round(h * 0.5f * hover);
                    LvDraw.rect(g, bx, by + (h - barH) / 2f, bx + Math.max(2f, 3f * u), by + (h + barH) / 2f, a(LvUi.GOLD));
                }
                textColor = a(LvDraw.lerp(LvUi.TEXT, 0xFFFFFFFF, hover));
                iconColor = a(LvDraw.lerp(LvUi.TEXT_DIM, LvUi.GOLD_HI, hover));
                subColor = a(LvUi.TEXT_DIM);
            }
            default -> {
                textColor = a(LvDraw.lerp(LvUi.TEXT_DIM, LvUi.TEXT, hover));
                iconColor = textColor;
                subColor = a(LvUi.TEXT_FAINT);
            }
        }

        int fpx = LvUi.fs(fontSize);
        LvText.Face face = style == Style.GHOST ? LvText.Face.REGULAR : LvText.Face.BOLD;
        if (style == Style.GHOST && hover > 0.01f && focused) {
            LvDraw.rect(g, bx, by, bx + w, by + h, a(LvDraw.alpha(LvUi.HOVER, hover)));
        }
        String sub = subline != null ? subline.get() : null;
        int subPx = LvUi.fs(fontSize * 0.68f);
        float iconSize = Math.min(h * 0.46f, fpx * 1.05f);
        float pad = style == Style.GHOST ? 10f * u : (style == Style.SECONDARY ? 18f * u : 22f * u);
        float slide = style == Style.ROW ? hover * 4f * u : 0f;

        float textBlockH = LvText.capHeight(face, fpx) + (sub != null ? subPx * 1.45f : 0f);
        float contentW = LvText.width(face, fpx, label) + (icon != null ? iconSize + 14f * u : 0f);
        float cx = align == Align.CENTER ? bx + (w - contentW) / 2f : bx + pad + slide;
        float midY = by + h / 2f;

        if (icon != null) {
            LvDraw.icon(g, icon, cx, midY - iconSize / 2f, iconSize, iconColor);
            cx += iconSize + 14f * u;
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
                LvDraw.dot(g, sx + dr, dy, dr, a(dot));
                sx += dr * 2f + 8f * u;
            }
            LvText.draw(g, LvText.Face.REGULAR, subPx, LvText.fit(LvText.Face.REGULAR, subPx, sub, bx + w - pad - sx), sx, subLineTop, subColor);
        }
    }
}
