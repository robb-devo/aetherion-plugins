package com.lullvane.client.ui;

import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** A settings row with a label, an optional description and a switch on the right. */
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
            LvDraw.roundRect(g, x - 12f * u, y, w + 24f * u, h, 10f * u, a(LvDraw.alpha(0x14FFFFFF, hover)));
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
        float sx = x + w - sw;
        float sy = y + (Math.max(LvUi.fs(18) * 1.9f, 44f * u) - sh) / 2f;
        int track = LvDraw.lerp(0x50FFFFFF, LvUi.GOLD, knob);
        LvDraw.roundRect(g, sx, sy, sw, sh, sh / 2f, a(track));
        float kr = sh / 2f - 3f * u;
        float kx = sx + sh / 2f + (sw - sh) * knob;
        LvDraw.dot(g, kx, sy + sh / 2f + u, kr, a(0x40000000));
        LvDraw.dot(g, kx, sy + sh / 2f, kr, a(LvDraw.lerp(0xFFE9E4FF, 0xFFFFFFFF, knob)));
    }
}
