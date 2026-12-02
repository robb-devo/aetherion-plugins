package com.lullvane.client.ui;

import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BooleanSupplier;

/** A full-width radio row: a round marker, a name, a description and an optional note on the right. */
public class LvChoiceRow extends LvWidget {
    private final String title;
    private final String desc;
    private final String note;
    private final BooleanSupplier selected;
    private final Runnable action;
    private float sel = -1f;

    public LvChoiceRow(String title, String desc, String note, BooleanSupplier selected, Runnable action) {
        this.title = title;
        this.desc = desc;
        this.note = note;
        this.selected = selected;
        this.action = action;
    }

    public static float heightFor(String desc, float w) {
        float u = LvUi.unit();
        int dpx = LvUi.fs(15);
        int lines = desc == null ? 0 : LvText.wrap(LvText.Face.REGULAR, dpx, desc, w - 200f * u).size();
        return 22f * u + LvText.lineHeight(LvText.Face.BOLD, LvUi.fs(19)) + lines * LvText.lineHeight(LvText.Face.REGULAR, dpx) * 0.94f + 14f * u;
    }

    @Override
    public String narration() {
        String s = selected.getAsBoolean() ? Component.translatable("narrator.select", title).getString() : title;
        if (desc != null && !desc.isEmpty()) {
            s += ". " + desc;
        }
        return note == null || note.isEmpty() ? s : s + ". " + note;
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
        boolean on = selected.getAsBoolean();
        if (sel < 0f) {
            sel = on ? 1f : 0f;
        }
        sel = LvUi.approach(sel, on ? 1f : 0f, dt, 14f);
        float r = 12f * u;
        int fill = LvDraw.lerp(LvUi.GLASS, LvUi.GLASS_HOVER, Math.max(hover, sel * 0.6f));
        LvDraw.roundRect(g, x, y, w, h, r, a(fill));
        LvDraw.roundOutline(g, x, y, w, h, r, Math.max(1f, (1f + sel) * u), a(LvDraw.lerp(LvUi.LINE, LvUi.GOLD, sel)));

        float mr = 11f * u;
        float mx0 = x + 20f * u + mr;
        float my0 = y + h / 2f;
        LvDraw.ring(g, mx0, my0, mr, Math.max(1.5f, 2f * u), 0, Math.PI * 2, a(LvDraw.lerp(0x90FFFFFF, LvUi.GOLD, sel)));
        if (sel > 0.01f) {
            LvDraw.dot(g, mx0, my0, mr * 0.55f * sel, a(LvUi.GOLD_HI));
        }

        float tx = mx0 + mr + 18f * u;
        int npx = LvUi.fs(15);
        float noteW = note == null ? 0f : LvText.width(LvText.Face.BOLD, npx, note) + 20f * u;
        float textW = x + w - 20f * u - noteW - tx;
        int tpx = LvUi.fs(19);
        int dpx = LvUi.fs(15);
        float cy = y + 11f * u;
        LvText.draw(g, LvText.Face.BOLD, tpx, LvText.fit(LvText.Face.BOLD, tpx, title, textW), tx, cy, a(LvDraw.lerp(LvUi.TEXT, LvUi.GOLD_HI, sel)));
        cy += LvText.lineHeight(LvText.Face.BOLD, tpx);
        if (desc != null) {
            List<String> lines = LvText.wrap(LvText.Face.REGULAR, dpx, desc, textW);
            for (String line : lines) {
                LvText.draw(g, LvText.Face.REGULAR, dpx, line, tx, cy, a(LvUi.TEXT_DIM));
                cy += LvText.lineHeight(LvText.Face.REGULAR, dpx) * 0.94f;
            }
        }
        if (note != null) {
            float capTop = y + (h - LvText.capHeight(LvText.Face.BOLD, npx)) / 2f;
            LvText.drawRight(g, LvText.Face.BOLD, npx, note, x + w - 20f * u,
                capTop - (LvText.ascent(LvText.Face.BOLD, npx) - LvText.capHeight(LvText.Face.BOLD, npx)), a(LvUi.TEXT_FAINT, 1f));
        }
    }
}
