package com.lullvane.client.ui;

import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * A selectable plate: a graphics profile with its description and what it sets. Flat, one hairline; the chosen one
 * has a brass edge and a brass marker. "Active" and "Recommended" are small words over the title, not badges.
 */
public class LvCard extends LvWidget {
    private final String title;
    private final String desc;
    private final List<String> specs;
    private final BooleanSupplier selected;
    private final BooleanSupplier recommended;
    private final String selectedBadge;
    private final String recommendedBadge;
    private final Runnable action;
    private float sel = -1f;

    public LvCard(String title, String desc, List<String> specs, BooleanSupplier selected, String selectedBadge,
                  BooleanSupplier recommended, String recommendedBadge, Runnable action) {
        this.title = title;
        this.desc = desc;
        this.specs = specs;
        this.selected = selected;
        this.selectedBadge = selectedBadge;
        this.recommended = recommended;
        this.recommendedBadge = recommendedBadge;
        this.action = action;
    }

    @Override
    public String narration() {
        boolean chosen = selected.getAsBoolean();
        // without a badge (the welcome screen's cards) the narrator says "Selected: ..." like on other choices
        StringBuilder s = new StringBuilder(chosen && selectedBadge == null
            ? Component.translatable("narrator.select", title).getString() : title);
        if (chosen && selectedBadge != null) {
            s.append(", ").append(selectedBadge);
        }
        if (recommended.getAsBoolean() && recommendedBadge != null) {
            s.append(", ").append(recommendedBadge);
        }
        if (desc != null && !desc.isEmpty()) {
            s.append(". ").append(desc);
        }
        if (!specs.isEmpty()) {
            s.append(". ").append(String.join(", ", specs));
        }
        return s.toString();
    }

    private static float pad() {
        return 18f * LvUi.unit();
    }

    /** Height the card needs at width {@code w}. */
    public float heightFor(float w) {
        float u = LvUi.unit();
        float inner = w - 2f * pad();
        int tpx = LvUi.fs(22);
        int dpx = LvUi.fs(15);
        int spx = LvUi.fs(14);
        float hgt = pad() + LvUi.fs(13) * 1.9f + 6f * u;
        hgt += LvText.lineHeight(LvText.Face.BOLD, tpx) * 1.02f;
        hgt += LvText.wrap(LvText.Face.REGULAR, dpx, desc, inner).size() * LvText.lineHeight(LvText.Face.REGULAR, dpx) * 0.94f;
        hgt += 12f * u;
        int specLines = 0;
        for (String s : specs) {
            specLines += LvText.wrap(LvText.Face.REGULAR, spx, s, inner - 14f * u).size();
        }
        hgt += specLines * LvText.lineHeight(LvText.Face.REGULAR, spx) * 0.96f;
        return hgt + pad();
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
        float bx = x + offsetX;
        float by = y;
        float r = LvUi.radius();
        LvDraw.roundRect(g, bx, by, w, h, r, a(LvDraw.lerp(LvUi.GLASS, LvUi.GLASS_HOVER, Math.max(hover, press))));
        LvDraw.roundOutline(g, bx, by, w, h, r, LvUi.hair(), a(LvDraw.lerp(LvDraw.lerp(LvUi.LINE, 0x66FFFFFF, hover), LvUi.GOLD, sel)));
        if (sel > 0.01f) {
            float barH = Math.round((h - 2f * pad()) * sel);
            LvDraw.rect(g, bx, by + (h - barH) / 2f, bx + Math.max(2f, 3f * u), by + (h + barH) / 2f, a(LvUi.GOLD));
        }

        float px = bx + pad();
        float inner = w - 2f * pad();
        float cy = by + pad();
        // badges
        int bpx = LvUi.fs(13);
        float bh = bpx * 1.9f;
        float bxCursor = px;
        List<String[]> badges = new ArrayList<>();
        if (on && selectedBadge != null) {
            badges.add(new String[]{selectedBadge, "gold"});
        }
        if (recommended.getAsBoolean() && recommendedBadge != null) {
            badges.add(new String[]{recommendedBadge, "violet"});
        }
        for (String[] b : badges) {
            String text = b[0].toUpperCase(java.util.Locale.ROOT);
            float tw = LvText.width(LvText.Face.BOLD, bpx, text);
            if (bxCursor + tw > px + inner) {
                break;
            }
            float capTop = cy + (bh - LvText.capHeight(LvText.Face.BOLD, bpx)) / 2f;
            LvText.draw(g, LvText.Face.BOLD, bpx, text, bxCursor,
                capTop - (LvText.ascent(LvText.Face.BOLD, bpx) - LvText.capHeight(LvText.Face.BOLD, bpx)),
                a(b[1].equals("gold") ? LvUi.GOLD : LvUi.TEXT_FAINT));
            bxCursor += tw + 14f * u;
        }
        cy += bh + 6f * u;

        int tpx = LvUi.fs(22);
        LvText.draw(g, LvText.Face.BOLD, tpx, LvText.fit(LvText.Face.BOLD, tpx, title, inner), px, cy,
            a(LvUi.TEXT));
        cy += LvText.lineHeight(LvText.Face.BOLD, tpx) * 1.02f;
        int dpx = LvUi.fs(15);
        for (String line : LvText.wrap(LvText.Face.REGULAR, dpx, desc, inner)) {
            LvText.draw(g, LvText.Face.REGULAR, dpx, line, px, cy, a(LvUi.TEXT_DIM));
            cy += LvText.lineHeight(LvText.Face.REGULAR, dpx) * 0.94f;
        }
        cy += 12f * u;
        int spx = LvUi.fs(14);
        for (String s : specs) {
            boolean firstLine = true;
            for (String line : LvText.wrap(LvText.Face.REGULAR, spx, s, inner - 14f * u)) {
                firstLine = false;
                LvText.draw(g, LvText.Face.REGULAR, spx, line, px, cy, a(LvUi.TEXT_FAINT, 1f));
                cy += LvText.lineHeight(LvText.Face.REGULAR, spx) * 0.96f;
            }
        }
    }
}
