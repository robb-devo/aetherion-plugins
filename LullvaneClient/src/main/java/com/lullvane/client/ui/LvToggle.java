package com.lullvane.client.ui;

import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** A settings row with a label, an optional description and a check box on the right. */
public class LvToggle extends LvWidget {
    private final String label;
    private final String desc;
    private final BooleanSupplier get;
    private final Consumer<Boolean> set;
    private float knob = -1f;

    public LvToggle(String label, String desc, BooleanSupplier get, Consumer<Boolean> set) {
        this.label = label;
        this.desc = desc;
        this.get = get;
        this.set = set;
    }

    /** Height this row needs at width {@code w}. */
    public static float heightFor(String desc, float w) {
        float u = LvUi.unit();
        float base = Math.max(LvUi.fs(18) * 1.9f, 44f * u);
        if (desc == null || desc.isEmpty()) {
            return base;
        }
        int dpx = LvUi.fs(15);
        int lines = LvText.wrap(LvText.Face.REGULAR, dpx, desc, w - 90f * u).size();
        return base + lines * LvText.lineHeight(LvText.Face.REGULAR, dpx) * 0.92f;
    }

    @Override
    public String narration() {
        String s = label + ": " + onOff(get.getAsBoolean());
        return desc == null || desc.isEmpty() ? s : s + ". " + desc;
    }

    @Override
    protected void onClick(double mx, double my) {
        LvUi.click();
        set.accept(!get.getAsBoolean());
    }

    @Override
    protected void draw(GuiGraphics g, double mx, double my, float dt) {
        float u = LvUi.unit();
        boolean on = get.getAsBoolean();
        if (knob < 0f) {
            knob = on ? 1f : 0f;
        }
        knob = LvUi.approach(knob, on ? 1f : 0f, dt, 18f);
        if (hover > 0.01f) {
            LvDraw.rect(g, x - 12f * u, y, x + w + 12f * u, y + h, a(LvDraw.alpha(LvUi.HOVER, hover)));
        }
        int lpx = LvUi.fs(18);
        int dpx = LvUi.fs(15);
        float sw = 46f * u;
        float sh = 26f * u;
        float textW = w - sw - 24f * u;
        float top = y + 10f * u;
        LvText.draw(g, LvText.Face.BOLD, lpx, LvText.fit(LvText.Face.BOLD, lpx, label, textW), x, top, a(LvUi.TEXT));
        float ly = top + LvText.lineHeight(LvText.Face.BOLD, lpx) * 0.98f;
        if (desc != null && !desc.isEmpty()) {
            List<String> lines = LvText.wrap(LvText.Face.REGULAR, dpx, desc, textW);
            for (String line : lines) {
                LvText.draw(g, LvText.Face.REGULAR, dpx, line, x, ly, a(LvUi.TEXT_DIM));
                ly += LvText.lineHeight(LvText.Face.REGULAR, dpx) * 0.92f;
            }
        }
        float box = Math.round(22f * u);
        float sx = x + w - box;
        float sy = y + (Math.max(LvUi.fs(18) * 1.9f, 44f * u) - box) / 2f;
        float r = LvUi.radius();
        LvDraw.roundOutline(g, sx, sy, box, box, r, LvUi.hair(), a(LvDraw.lerp(LvDraw.lerp(0x80FFFFFF, 0xC0FFFFFF, hover), LvUi.GOLD, knob)));
        if (knob > 0.01f) {
            LvDraw.roundRect(g, sx, sy, box, box, r, a(LvDraw.alpha(LvUi.GOLD, knob)));
            float is = box * 0.72f;
            LvDraw.icon(g, com.lullvane.client.render.LvAssets.Icon.CHECK, sx + (box - is) / 2f, sy + (box - is) / 2f, is, a(LvDraw.alpha(LvUi.INK, knob)));
        }
    }
}
