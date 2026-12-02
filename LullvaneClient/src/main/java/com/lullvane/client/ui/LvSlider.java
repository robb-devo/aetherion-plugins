package com.lullvane.client.ui;

import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/** A settings row with a label, the current value and a gold track to drag. */
public class LvSlider extends LvWidget {
    private final String label;
    private final int min;
    private final int max;
    private final int step;
    private final IntSupplier get;
    private final IntConsumer set;
    private final IntFunction<String> format;
    private boolean dragging;
    private float shown = -1f;

    public LvSlider(String label, int min, int max, int step, IntSupplier get, IntConsumer set, IntFunction<String> format) {
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = Math.max(1, step);
        this.get = get;
        this.set = set;
        this.format = format;
    }

    public static float rowHeight() {
        return Math.max(LvUi.fs(18) * 2.9f, 66f * LvUi.unit());
    }

    private float frac(int v) {
        return max == min ? 0f : LvUi.clamp((v - min) / (float) (max - min), 0f, 1f);
    }

    private float trackX0() {
        return x;
    }

    private float trackX1() {
        return x + w;
    }

    private void setFromMouse(double mx) {
        float t = LvUi.clamp((float) ((mx - trackX0()) / Math.max(1f, trackX1() - trackX0())), 0f, 1f);
        int v = min + Math.round(t * (max - min) / step) * step;
        v = Math.max(min, Math.min(max, v));
        if (v != get.getAsInt()) {
            set.accept(v);
        }
    }

    @Override
    public String narration() {
        return label + ": " + format.apply(get.getAsInt());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !active || button != 0 || !isOver(mx, my)) {
            return false;
        }
        // only the band around the track: a click on the label or the value must not move the setting
        float u = LvUi.unit();
        float th = Math.max(4f, 6f * u);
        float ty = y + h - 18f * u - th / 2f;
        float band = Math.max(10f, 14f * u);
        if (my < ty - band || my > ty + th + band) {
            return false;
        }
        dragging = true;
        setFromMouse(mx);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button) {
        if (dragging) {
            setFromMouse(mx);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging) {
            dragging = false;
            LvUi.click();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key) {
        if (!focused || !active) {
            return false;
        }
        int v = get.getAsInt();
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_DOWN) {
            set.accept(Math.max(min, v - step));
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_UP) {
            set.accept(Math.min(max, v + step));
            return true;
        }
        return false;
    }

    @Override
    protected void draw(GuiGraphics g, double mx, double my, float dt) {
        float u = LvUi.unit();
        int v = get.getAsInt();
        float target = frac(v);
        if (shown < 0f) {
            shown = target;
        }
        shown = dragging ? target : LvUi.approach(shown, target, dt, 20f);
        int lpx = LvUi.fs(18);
        int vpx = LvUi.fs(17);
        String value = format.apply(v);
        float vw = LvText.width(LvText.Face.BOLD, vpx, value);
        LvText.draw(g, LvText.Face.BOLD, lpx, LvText.fit(LvText.Face.BOLD, lpx, label, w - vw - 16f * u), x, y + 8f * u, a(LvUi.TEXT));
        LvText.drawRight(g, LvText.Face.BOLD, vpx, value, x + w, y + 8f * u + (lpx - vpx) * 0.6f, a(LvDraw.lerp(LvUi.GOLD_HI, 0xFFFFFFFF, hover * 0.3f)));

        float th = Math.max(4f, 6f * u);
        float ty = y + h - 18f * u - th / 2f;
        float x0 = trackX0();
        float x1 = trackX1();
        float kx = x0 + (x1 - x0) * shown;
        LvDraw.roundRect(g, x0, ty, x1 - x0, th, th / 2f, a(0x40FFFFFF));
        if (kx - x0 > 0.5f) {
            LvDraw.roundRect(g, x0, ty, kx - x0, th, th / 2f, a(LvUi.GOLD_DEEP), a(LvUi.GOLD_HI));
        }
        float kr = (9f + 2.5f * hover + (dragging ? 1.5f : 0f)) * u;
        float cy = ty + th / 2f;
        if (hover > 0.01f || dragging) {
            LvDraw.dot(g, kx, cy, kr * 2f, a(LvDraw.alpha(LvUi.GOLD_HI, 0.22f * Math.max(hover, dragging ? 1f : 0f))));
        }
        LvDraw.dot(g, kx, cy + u, kr, a(0x50000000));
        LvDraw.dot(g, kx, cy, kr, a(0xFFFFFFFF));
        LvDraw.dot(g, kx, cy, kr * 0.42f, a(LvUi.GOLD));
    }
}
