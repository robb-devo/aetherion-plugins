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

    /**
     * The row height for these texts: the name, the wrapped description and detail with the same room as {@link #draw}
     * gives them (beside the marker and the note), and the same air above and below.
     */
    public static float heightFor(String desc, String detail, String note, float w) {
        return block(desc, detail, textW(w, note)) + 2f * PAD * LvUi.unit();
    }

    public static float heightFor(String desc, float w) {
        return heightFor(desc, null, null, w);
    }

    private static final float PAD = 16f;

    /** Room for the name, description and detail: right of the marker, left of the note. */
    private static float textW(float w, String note) {
        float u = LvUi.unit();
        float mr = Math.round(8f * u);
        float noteW = note == null ? 0f : LvText.width(LvText.Face.BOLD, LvUi.fs(15), note) + 20f * u;
        return w - (20f * u + 2f * mr + 18f * u) - 20f * u - noteW;
    }

    /** Height of the text block: name, description lines, detail lines, each a whole line (no squeezed pixel rows). */
    private static float block(String desc, String detail, float textW) {
        float h = LvText.lineHeight(LvText.Face.BOLD, LvUi.fs(19));
        if (desc != null && !desc.isEmpty()) {
            int dpx = LvUi.fs(15);
            h += LvText.wrap(LvText.Face.REGULAR, dpx, desc, textW).size() * LvText.lineHeight(LvText.Face.REGULAR, dpx);
        }
        if (detail != null && !detail.isEmpty()) {
            int xpx = LvUi.fs(14);
            h += LvText.wrap(LvText.Face.REGULAR, xpx, detail, textW).size() * LvText.lineHeight(LvText.Face.REGULAR, xpx);
        }
        return h;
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
        float textW = textW(w, note);
        int tpx = LvUi.fs(19);
        int dpx = LvUi.fs(15);
        float cy = Math.round(y + (h - block(desc, detail, textW)) / 2f);
        LvText.draw(g, LvText.Face.BOLD, tpx, LvText.fit(LvText.Face.BOLD, tpx, title, textW), tx, cy, a(LvDraw.lerp(LvUi.TEXT, 0xFFFFFFFF, sel)));
        cy += LvText.lineHeight(LvText.Face.BOLD, tpx);
        if (desc != null && !desc.isEmpty()) {
            for (String line : LvText.wrap(LvText.Face.REGULAR, dpx, desc, textW)) {
                LvText.draw(g, LvText.Face.REGULAR, dpx, line, tx, cy, a(LvUi.TEXT_DIM));
                cy += LvText.lineHeight(LvText.Face.REGULAR, dpx);
            }
        }
        if (detail != null && !detail.isEmpty()) {
            int xpx = LvUi.fs(14);
            for (String line : LvText.wrap(LvText.Face.REGULAR, xpx, detail, textW)) {
                LvText.draw(g, LvText.Face.REGULAR, xpx, line, tx, cy, a(LvUi.TEXT_FAINT, 1f));
                cy += LvText.lineHeight(LvText.Face.REGULAR, xpx);
            }
        }
        if (note != null) {
            int npx = LvUi.fs(15);
            float capTop = y + (h - LvText.capHeight(LvText.Face.BOLD, npx)) / 2f;
            LvText.drawRight(g, LvText.Face.BOLD, npx, note, x + w - 20f * u,
                capTop - (LvText.ascent(LvText.Face.BOLD, npx) - LvText.capHeight(LvText.Face.BOLD, npx)), a(LvUi.TEXT_FAINT, 1f));
        }
    }
}
