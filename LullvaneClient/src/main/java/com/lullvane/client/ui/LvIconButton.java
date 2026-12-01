package com.lullvane.client.ui;

import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import net.minecraft.client.gui.GuiGraphics;

/** A round glass button with an icon (Discord, website, language, back). */
public class LvIconButton extends LvWidget {
    private final LvAssets.Icon icon;
    private final Runnable action;

    public LvIconButton(LvAssets.Icon icon, String tooltip, Runnable action) {
        this.icon = icon;
        this.tooltip = tooltip;
        this.action = action;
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
        float r = Math.min(w, h) / 2f;
        float cx = bx + w / 2f;
        float cy = y + h / 2f;
        LvDraw.dot(g, cx, cy, r, a(LvDraw.lerp(LvUi.GLASS, LvUi.GLASS_HOVER, hover)));
        LvDraw.ring(g, cx, cy, r, Math.max(1f, u), 0, Math.PI * 2, a(LvDraw.lerp(LvUi.LINE, 0x90FFDC85, hover)));
        if (press > 0.01f) {
            LvDraw.dot(g, cx, cy, r, a(LvDraw.alpha(0xFFFFFFFF, press * 0.2f)));
        }
        float s = Math.min(w, h) * 0.46f;
        LvDraw.icon(g, icon, cx - s / 2f, cy - s / 2f, s, a(LvDraw.lerp(LvUi.TEXT_DIM, LvUi.GOLD_HI, hover)));
    }
}
