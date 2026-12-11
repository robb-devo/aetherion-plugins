package com.lullvane.client.ui;

import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import net.minecraft.client.gui.GuiGraphics;

/** An icon alone (back, a link): the pointer gives it a faint square and the brass colour. */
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
        float cx = bx + w / 2f;
        float cy = y + h / 2f;
        if (hover > 0.01f || press > 0.01f) {
            LvDraw.roundRect(g, bx, y, w, h, LvUi.radius(), a(LvDraw.alpha(LvUi.HOVER, Math.max(hover, press))));
        }
        float s = Math.min(w, h) * 0.46f;
        LvDraw.icon(g, icon, cx - s / 2f, cy - s / 2f, s, a(LvDraw.lerp(LvUi.TEXT_DIM, LvUi.GOLD_HI, hover)));
    }
}
