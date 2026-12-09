package com.lullvane.client.ui;

import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * A full-width choice in a list: a square marker, a name, a description, an optional fainter detail line and an
 * optional note on the right. Rows share hairlines; the chosen one has the filled marker.
 */
public class LvChoiceRow extends LvWidget {
    private final String title;
    private final String desc;
    private final String note;
    private String detail;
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

    /** A second, fainter line under the description (what a profile sets). */
    public LvChoiceRow detail(String text) {
        this.detail = text;
        return this;
    }

    public static float heightFor(String desc, String detail, float w) {
        float extra = 0f;
        if (detail != null && !detail.isEmpty()) {
            int dpx = LvUi.fs(14);
            extra = LvText.wrap(LvText.Face.REGULAR, dpx, detail, w - 200f * LvUi.unit()).size() * LvText.lineHeight(LvText.Face.REGULAR, dpx) * 0.96f;
        }
        return heightFor(desc, w) + extra;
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
        if (detail != null && !detail.isEmpty()) {
            s += ". " + detail;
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
        float hair = LvUi.hair();
        if (hover > 0.01f || sel > 0.01f) {
            LvDraw.rect(g, x, y, x + w, y + h, a(LvDraw.alpha(LvUi.HOVER, Math.max(hover, sel * 0.6f))));
        }
        LvDraw.rect(g, x, y + h - hair, x + w, y + h, a(LvUi.LINE));
        float mr = Math.round(8f * u);
        float mx0 = x + 20f * u + mr;
        float my0 = y + h / 2f;
        LvDraw.roundOutline(g, mx0 - mr, my0 - mr, 2f * mr, 2f * mr, 2f, hair, a(LvDraw.lerp(0x90FFFFFF, LvUi.GOLD, sel)));
        if (sel > 0.01f) {
            float in = Math.round(mr * 0.5f);
            LvDraw.rect(g, mx0 - in, my0 - in, mx0 + in, my0 + in, a(LvDraw.alpha(LvUi.GOLD, sel)));
        }
        float tx = mx0 + mr + 18f * u;
        int npx = LvUi.fs(15);
        float noteW = note == null ? 0f : LvText.width(LvText.Face.BOLD, npx, note) + 20f * u;
        float textW = x + w - 20f * u - noteW - tx;
        int tpx = LvUi.fs(19);
        int dpx = LvUi.fs(15);
        float cy = y + 11f * u;
        LvText.draw(g, LvText.Face.BOLD, tpx, LvText.fit(LvText.Face.BOLD, tpx, title, textW), tx, cy, a(LvDraw.lerp(LvUi.TEXT, 0xFFFFFFFF, sel)));
        cy += LvText.lineHeight(LvText.Face.BOLD, tpx);
        if (desc != null) {
            List<String> lines = LvText.wrap(LvText.Face.REGULAR, dpx, desc, textW);
            for (String line : lines) {
                LvText.draw(g, LvText.Face.REGULAR, dpx, line, tx, cy, a(LvUi.TEXT_DIM));
                cy += LvText.lineHeight(LvText.Face.REGULAR, dpx) * 0.94f;
            }
        }
        if (detail != null && !detail.isEmpty()) {
            int xpx = LvUi.fs(14);
            for (String line : LvText.wrap(LvText.Face.REGULAR, xpx, detail, textW)) {
                LvText.draw(g, LvText.Face.REGULAR, xpx, line, tx, cy, a(LvUi.TEXT_FAINT, 1f));
                cy += LvText.lineHeight(LvText.Face.REGULAR, xpx) * 0.96f;
            }
        }
        if (note != null) {
            float capTop = y + (h - LvText.capHeight(LvText.Face.BOLD, npx)) / 2f;
            LvText.drawRight(g, LvText.Face.BOLD, npx, note, x + w - 20f * u,
                capTop - (LvText.ascent(LvText.Face.BOLD, npx) - LvText.capHeight(LvText.Face.BOLD, npx)), a(LvUi.TEXT_FAINT, 1f));
        }
    }
}
