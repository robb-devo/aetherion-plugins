package com.lullvane.client.ui;

import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * A settings row with a label and a row of choices (Fast / Fancy, English / Deutsch, ...): words on one hairline, the
 * chosen one brighter with a brass line under it that slides to a new choice.
 */
public class LvSegmented extends LvWidget {
    private final String label;
    private final List<String> options;
    private final IntSupplier get;
    private final IntConsumer set;
    private float pill = -1f;
    private int hoverIndex = -1;

    public LvSegmented(String label, List<String> options, IntSupplier get, IntConsumer set) {
        this.label = label;
        this.options = options;
        this.get = get;
        this.set = set;
    }

    @Override
    public String narration() {
        int sel = get.getAsInt();
        String value = sel >= 0 && sel < options.size() ? options.get(sel) : "";
        return label == null ? value : label + ": " + value;
    }

    public static float rowHeight(boolean withLabel) {
        float u = LvUi.unit();
        float seg = Math.max(LvUi.fs(16) * 2.3f, 40f * u);
        return withLabel ? seg + LvUi.fs(18) * 1.6f + 6f * u : seg;
    }

    private float segTop() {
        return label == null ? y : y + LvUi.fs(18) * 1.6f + 6f * LvUi.unit();
    }

    private float segH() {
        return Math.max(LvUi.fs(16) * 2.3f, 40f * LvUi.unit());
    }

    private int indexAt(double mx, double my) {
        float top = segTop();
        if (my < top || my >= top + segH() || mx < x || mx >= x + w || options.isEmpty()) {
            return -1;
        }
        int i = (int) ((mx - x) / (w / options.size()));
        return Math.max(0, Math.min(options.size() - 1, i));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !active || button != 0) {
            return false;
        }
        int i = indexAt(mx, my);
        if (i < 0) {
            return false;
        }
        press = 1f;
        LvUi.click();
        if (i != get.getAsInt()) {
            set.accept(i);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key) {
        if (!focused || !active || options.isEmpty()) {
            return false;
        }
        int cur = get.getAsInt();
        if (key == GLFW.GLFW_KEY_LEFT && cur > 0) {
            set.accept(cur - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT && cur < options.size() - 1) {
            set.accept(cur + 1);
            return true;
        }
        return false;
    }

    @Override
    protected void draw(GuiGraphics g, double mx, double my, float dt) {
        float u = LvUi.unit();
        if (label != null) {
            int lpx = LvUi.fs(18);
            LvText.draw(g, LvText.Face.BOLD, lpx, LvText.fit(LvText.Face.BOLD, lpx, label, w), x, y + 4f * u, a(LvUi.TEXT));
        }
        int n = options.size();
        if (n == 0) {
            return;
        }
        float top = segTop();
        float sh = segH();
        float segW = w / n;
        int sel = get.getAsInt();
        if (pill < 0f) {
            pill = sel;
        }
        pill = LvUi.approach(pill, sel, dt, 16f);
        hoverIndex = active ? indexAt(mx, my) : -1;
        float hair = LvUi.hair();
        LvDraw.rect(g, x, top + sh - hair, x + w, top + sh, a(LvUi.LINE));
        if (hoverIndex >= 0 && hoverIndex != sel) {
            LvDraw.rect(g, x + segW * hoverIndex, top, x + segW * (hoverIndex + 1), top + sh - hair, a(LvUi.HOVER));
        }
        if (sel >= 0 && sel < n) {
            float lh = Math.max(2f, Math.round(2f * u));
            LvDraw.rect(g, x + segW * pill, top + sh - lh, x + segW * (pill + 1f), top + sh, a(LvUi.GOLD));
        }
        int tpx = LvUi.fs(16);
        for (int i = 0; i < n; i++) {
            String s = LvText.fit(LvText.Face.BOLD, tpx, options.get(i), segW - 14f * u);
            float near = 1f - Math.min(1f, Math.abs(pill - i));
            int c = LvDraw.lerp(i == hoverIndex ? LvUi.TEXT : LvUi.TEXT_DIM, 0xFFFFFFFF, near);
            float capTop = top + (sh - LvText.capHeight(LvText.Face.BOLD, tpx)) / 2f;
            float lineTop = capTop - (LvText.ascent(LvText.Face.BOLD, tpx) - LvText.capHeight(LvText.Face.BOLD, tpx));
            LvText.drawCentered(g, LvText.Face.BOLD, tpx, s, x + segW * i + segW / 2f, lineTop, a(c));
        }
        if (focused) {
            LvDraw.roundOutline(g, x - 3f * u, top - 3f * u, w + 6f * u, sh + 6f * u, LvUi.radius(), LvUi.hair(), a(LvDraw.alpha(LvUi.GOLD, 0.6f)));
        }
    }
}
