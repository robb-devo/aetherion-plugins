package com.lullvane.client.ui;

import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

/** A tab in the settings sidebar: the selected one has a brass bar on its left and the brighter text. */
public class LvTabButton extends LvWidget {
    private final String label;
    private final BooleanSupplier selected;
    private final Runnable action;
    private float sel = -1f;

    public LvTabButton(String label, BooleanSupplier selected, Runnable action) {
        this.label = label;
        this.selected = selected;
        this.action = action;
    }

    @Override
    public String narration() {
        return selected.getAsBoolean() ? Component.translatable("narrator.select", label).getString() : label;
    }

    @Override
    protected void onClick(double mx, double my) {
        if (!selected.getAsBoolean()) {
            LvUi.click();
            action.run();
        }
    }

    @Override
    protected void draw(GuiGraphics g, double mx, double my, float dt) {
        float u = LvUi.unit();
        boolean on = selected.getAsBoolean();
        if (sel < 0f) {
            sel = on ? 1f : 0f;
        }
        sel = LvUi.approach(sel, on ? 1f : 0f, dt, 16f);
        if (sel > 0.01f || hover > 0.01f) {
            LvDraw.rect(g, x, y, x + w, y + h, a(LvDraw.alpha(LvUi.HOVER, Math.max(hover, sel))));
        }
        if (sel > 0.01f) {
            float bh = Math.round(h * 0.5f * sel);
            LvDraw.rect(g, x, y + (h - bh) / 2f, x + Math.max(2f, 3f * u), y + (h + bh) / 2f, a(LvUi.GOLD));
        }
        int px = LvUi.fs(18);
        float capTop = y + (h - LvText.capHeight(LvText.Face.BOLD, px)) / 2f;
        int c = LvDraw.lerp(LvDraw.lerp(LvUi.TEXT_DIM, LvUi.TEXT, hover), 0xFFFFFFFF, sel);
        LvText.draw(g, LvText.Face.BOLD, px, LvText.fit(LvText.Face.BOLD, px, label, w - 34f * u), x + 20f * u,
            capTop - (LvText.ascent(LvText.Face.BOLD, px) - LvText.capHeight(LvText.Face.BOLD, px)), a(c));
    }
}
