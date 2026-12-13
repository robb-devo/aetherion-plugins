package com.lullvane.client.ui;

import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;

import java.util.function.Supplier;

/** Wrapped text inside a screen's layout (and its scrolling area); not focusable. */
public class LvLabel extends LvWidget {
    private final Supplier<String> text;
    private final LvText.Face face;
    private final float size;
    private final int color;

    public LvLabel(Supplier<String> text, LvText.Face face, float designSize, int color) {
        this.text = text;
        this.face = face;
        this.size = designSize;
        this.color = color;
        this.active = true;
    }

    public static float heightFor(String text, LvText.Face face, float designSize, float w) {
        if (text == null || text.isEmpty()) {
            return 0f;
        }
        int px = LvUi.fs(designSize);
        return LvText.wrap(face, px, text, w).size() * LvText.lineHeight(face, px) * 0.96f;
    }

    @Override
    public boolean focusable() {
        return false;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return false;
    }

    @Override
    protected void draw(GuiGraphics g, double mx, double my, float dt) {
        String s = text.get();
        if (s == null || s.isEmpty()) {
            return;
        }
        int px = LvUi.fs(size);
        float ly = y;
        for (String line : LvText.wrap(face, px, s, w)) {
            LvText.draw(g, face, px, line, x + offsetX, ly, a(color));
            ly += LvText.lineHeight(face, px) * 0.96f;
        }
    }
}
