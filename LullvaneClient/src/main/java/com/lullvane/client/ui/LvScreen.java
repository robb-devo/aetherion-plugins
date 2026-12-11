package com.lullvane.client.ui;

import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvPanorama;
import com.lullvane.client.render.LvText;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Base of the Lullvane screens: the hub behind everything, widgets in physical pixels (independent of the GUI scale),
 * mouse and keyboard handling, tooltips, and an optional scrolling area.
 */
public abstract class LvScreen extends Screen {
    @Nullable
    protected final Screen parent;
    protected final List<LvWidget> widgets = new ArrayList<>();
    /** Widgets inside the scrolling area, with their unscrolled y. */
    private final Map<LvWidget, Float> scrolled = new IdentityHashMap<>();
    protected int pw;
    protected int ph;
    protected float u;
    protected float time;
    private long lastNanos = -1L;
    private int focus = -1;
    /** A mouse click is being handled: a rebuild it starts does not bring back the keyboard focus. */
    private boolean mouseAction;
    @Nullable
    private LvWidget pressed;
    // scrolling area, physical pixels
    protected float clipX0;
    protected float clipY0;
    protected float clipX1;
    protected float clipY1;
    protected float contentBottom;
    protected float scroll;
    protected float scrollTarget;

    protected LvScreen(Component title, @Nullable Screen parent) {
        super(title);
        this.parent = parent;
    }

    @Override
    protected final void init() {
        // Keyboard focus survives a rebuild (a tab, a shader row or the language switch used with the keyboard, a resize,
        // the reload after a language change), so the next key goes on from there and the narrator speaks the new
        // state. The control is found again by its type and its place among the focusable widgets of that type:
        // build() creates the widgets in the same order. A click clears the focus, so it does not come back then.
        Class<?> keepType = null;
        int keepNth = 0;
        if (focus >= 0 && !mouseAction) {
            List<LvWidget> before = focusables();
            if (focus < before.size()) {
                keepType = before.get(focus).getClass();
                for (int i = 0; i < focus; i++) {
                    if (before.get(i).getClass() == keepType) {
                        keepNth++;
                    }
                }
            }
        }
        pw = LvUi.width();
        ph = LvUi.height();
        u = LvUi.unit();
        widgets.clear();
        scrolled.clear();
        clipX0 = clipY0 = clipX1 = clipY1 = 0f;
        contentBottom = 0f;
        focus = -1;
        pressed = null;
        build();
        scrollTarget = scroll = Math.max(0f, Math.min(scrollTarget, maxScroll()));
        if (keepType != null) {
            List<LvWidget> after = focusables();
            for (int i = 0, nth = 0; i < after.size(); i++) {
                if (after.get(i).getClass() == keepType && nth++ == keepNth) {
                    setFocusTo(i);
                    break;
                }
            }
        }
    }

    /** Creates the widgets for the current window size. */
    protected abstract void build();

    protected <T extends LvWidget> T add(T w) {
        widgets.add(w);
        return w;
    }

    /** Adds a widget to the scrolling area; its y is relative to the unscrolled content. */
    protected <T extends LvWidget> T addScrolled(T w) {
        widgets.add(w);
        scrolled.put(w, w.y);
        contentBottom = Math.max(contentBottom, w.y + w.h);
        return w;
    }

    protected void setScrollArea(float x0, float y0, float x1, float y1) {
        clipX0 = x0;
        clipY0 = y0;
        clipX1 = x1;
        clipY1 = y1;
    }

    protected float maxScroll() {
        return Math.max(0f, contentBottom + 24f * u - clipY1);
    }

    private boolean inClip(double mx, double my) {
        return mx >= clipX0 && mx < clipX1 && my >= clipY0 && my < clipY1;
    }

    // ------------------------------------------------------------------ drawing

    /**
     * The hub panorama (or Minecraft's, when the hub is turned off). Nothing in a world: there the world stays behind
     * the screen, like behind every vanilla menu (and settings changes can be seen).
     */
    protected void drawPanorama(GuiGraphics g, float partial, float alpha) {
        if (this.minecraft != null && this.minecraft.level != null) {
            return;
        }
        if (LvPanorama.enabled()) {
            LvBackdrop.hub(g, alpha);
        } else {
            PANORAMA.render(g, this.width, this.height, alpha, partial);
        }
    }

    protected void drawBackground(GuiGraphics g, float partial, float dt) {
        drawPanorama(g, partial, 1f);
    }

    /** Everything that is not a widget, under the widgets. Physical pixels. */
    protected void drawContent(GuiGraphics g, double mx, double my, float dt) {
    }

    /** Over the widgets, before the tooltip. Physical pixels. */
    protected void drawOverlay(GuiGraphics g, double mx, double my, float dt) {
    }

    /** Called every frame before drawing, for animations. */
    protected void animate(float dt) {
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        long now = System.nanoTime();
        float dt = lastNanos < 0L ? 0f : Math.min(0.1f, (now - lastNanos) / 1.0e9f);
        lastNanos = now;
        time += dt;
        if (LvUi.width() != pw || LvUi.height() != ph) {
            init();
        }
        animate(dt);
        float max = maxScroll();
        scrollTarget = Math.max(0f, Math.min(scrollTarget, max));
        scroll = LvUi.approach(scroll, scrollTarget, dt, 18f);
        for (Map.Entry<LvWidget, Float> e : scrolled.entrySet()) {
            e.getKey().y = Math.round(e.getValue() - scroll);
        }

        drawBackground(g, partial, dt);
        LvDraw.begin(g);
        double mx = LvUi.mouseX();
        double my = LvUi.mouseY();
        drawContent(g, mx, my, dt);
        boolean clipMouse = scrolled.isEmpty() || inClip(mx, my);
        for (LvWidget w : widgets) {
            if (!scrolled.containsKey(w)) {
                w.render(g, mx, my, dt);
            }
        }
        if (!scrolled.isEmpty()) {
            scissor(g, clipX0, clipY0, clipX1, clipY1);
            double smx = clipMouse ? mx : -1e6;
            for (LvWidget w : widgets) {
                if (!scrolled.containsKey(w)) {
                    continue;
                }
                if (w.y + w.h > clipY0 - 40f * u && w.y < clipY1 + 40f * u) {
                    w.render(g, smx, my, dt);
                } else {
                    // not drawn, so not under the pointer (the narrator and the tooltip go by these)
                    w.pointer = false;
                    w.hoverTime = 0f;
                }
            }
            noScissor(g);
            drawScrollFades(g);
        }
        drawOverlay(g, mx, my, dt);
        for (LvWidget w : widgets) {
            if (w.showsTooltip() && (!scrolled.containsKey(w) || clipMouse)) {
                drawTooltip(g, w.tooltip, mx, my);
                break;
            }
        }
        LvDraw.end(g);
    }

    private void drawScrollFades(GuiGraphics g) {
        float max = maxScroll();
        if (max <= 0f) {
            return;
        }
        float fh = 26f * u;
        if (scroll > 1f) {
            float k = Math.min(1f, scroll / fh);
            LvDraw.gradV(g, clipX0, clipY0, clipX1, clipY0 + fh, LvDraw.alpha(LvUi.SHEET | 0xFF000000, 0.85f * k), LvUi.SHEET & 0x00FFFFFF);
        }
        if (scroll < max - 1f) {
            float k = Math.min(1f, (max - scroll) / fh);
            LvDraw.gradV(g, clipX0, clipY1 - fh, clipX1, clipY1, LvUi.SHEET & 0x00FFFFFF, LvDraw.alpha(LvUi.SHEET | 0xFF000000, 0.85f * k));
        }
        // scroll bar
        float trackH = clipY1 - clipY0 - 16f * u;
        float barH = Math.max(30f * u, trackH * (clipY1 - clipY0) / (clipY1 - clipY0 + max));
        float bx = clipX1 - 5f * u;
        float by = clipY0 + 8f * u + (trackH - barH) * (scroll / max);
        LvDraw.rect(g, bx, by, bx + Math.max(2f, 3f * u), by + barH, 0x55FFFFFF);
    }

    protected void scissor(GuiGraphics g, float x0, float y0, float x1, float y1) {
        g.flush();
        int ix0 = (int) Math.floor(x0);
        int iy1 = (int) Math.ceil(y1);
        RenderSystem.enableScissor(ix0, ph - iy1, Math.max(0, (int) Math.ceil(x1) - ix0), Math.max(0, iy1 - (int) Math.floor(y0)));
    }

    protected void noScissor(GuiGraphics g) {
        g.flush();
        RenderSystem.disableScissor();
    }

    protected void drawTooltip(GuiGraphics g, String text, double mx, double my) {
        int tpx = LvUi.fs(15);
        float maxW = 420f * u;
        List<String> lines = LvText.wrap(LvText.Face.REGULAR, tpx, text, maxW);
        float lw = 0f;
        for (String l : lines) {
            lw = Math.max(lw, LvText.width(LvText.Face.REGULAR, tpx, l));
        }
        float lh = LvText.lineHeight(LvText.Face.REGULAR, tpx);
        float padX = 12f * u;
        float padY = 8f * u;
        float bw = lw + 2f * padX;
        float bh = lines.size() * lh + 2f * padY;
        float bx = (float) mx + 16f * u;
        float by = (float) my - bh - 10f * u;
        if (bx + bw > pw - 8f * u) {
            bx = (float) mx - bw - 12f * u;
        }
        if (by < 8f * u) {
            by = (float) my + 22f * u;
        }
        LvDraw.roundRect(g, bx, by, bw, bh, LvUi.radius(), LvUi.SHEET | 0xFF000000);
        LvDraw.roundOutline(g, bx, by, bw, bh, LvUi.radius(), LvUi.hair(), LvUi.LINE);
        float ty = by + padY;
        for (String l : lines) {
            LvText.draw(g, LvText.Face.REGULAR, tpx, l, bx + padX, ty, LvUi.TEXT);
            ty += lh;
        }
    }

    /** A soft vignette over the whole window (the art darkens the corners towards the night ink). */
    protected void vignette(GuiGraphics g, float alpha) {
        LvDraw.tex(g, LvAssets.get("vignette"), 0, 0, pw, ph, 0f, 0f, 1f, 1f, LvDraw.alpha(0xFFFFFFFF, alpha));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double gx, double gy, int button) {
        double mx = LvUi.physX(gx);
        double my = LvUi.physY(gy);
        for (int i = widgets.size() - 1; i >= 0; i--) {
            LvWidget w = widgets.get(i);
            if (scrolled.containsKey(w) && !inClip(mx, my)) {
                continue;
            }
            boolean hit;
            mouseAction = true;
            try {
                hit = w.mouseClicked(mx, my, button);
            } finally {
                mouseAction = false;
            }
            if (hit) {
                pressed = w;
                setFocusTo(-1);
                return true;
            }
        }
        return super.mouseClicked(gx, gy, button);
    }

    @Override
    public boolean mouseDragged(double gx, double gy, int button, double dx, double dy) {
        if (pressed != null && pressed.mouseDragged(LvUi.physX(gx), LvUi.physY(gy), button)) {
            return true;
        }
        return super.mouseDragged(gx, gy, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double gx, double gy, int button) {
        LvWidget p = pressed;
        pressed = null;
        if (p != null && p.mouseReleased(LvUi.physX(gx), LvUi.physY(gy), button)) {
            return true;
        }
        return super.mouseReleased(gx, gy, button);
    }

    @Override
    public boolean mouseScrolled(double gx, double gy, double sx, double sy) {
        double mx = LvUi.physX(gx);
        double my = LvUi.physY(gy);
        if (!scrolled.isEmpty() && inClip(mx, my) && maxScroll() > 0f) {
            scrollTarget = Math.max(0f, Math.min(maxScroll(), scrollTarget - (float) sy * 70f * u));
            return true;
        }
        return super.mouseScrolled(gx, gy, sx, sy);
    }

    private List<LvWidget> focusables() {
        List<LvWidget> list = new ArrayList<>();
        for (LvWidget w : widgets) {
            if (w.focusable()) {
                list.add(w);
            }
        }
        return list;
    }

    private void setFocusTo(int index) {
        List<LvWidget> list = focusables();
        for (LvWidget w : widgets) {
            w.focused = false;
        }
        focus = list.isEmpty() ? -1 : index;
        if (focus >= 0) {
            focus = Math.floorMod(focus, list.size());
            LvWidget w = list.get(focus);
            w.focused = true;
            Float base = scrolled.get(w);
            if (base != null) {
                float top = base - scroll;
                if (top < clipY0) {
                    scrollTarget -= clipY0 - top + 12f * u;
                } else if (top + w.h > clipY1) {
                    scrollTarget += top + w.h - clipY1 + 12f * u;
                }
            }
        }
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (key == GLFW.GLFW_KEY_TAB) {
            boolean back = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
            int n = focusables().size();
            if (n > 0) {
                // wraps both ways; Shift+Tab with nothing focused starts at the last widget
                setFocusTo(focus < 0 ? (back ? n - 1 : 0) : Math.floorMod(focus + (back ? -1 : 1), n));
            }
            return true;
        }
        if (focus >= 0) {
            List<LvWidget> list = focusables();
            if (focus < list.size() && list.get(focus).keyPressed(key)) {
                return true;
            }
            int n = focusables().size(); // the key may have rebuilt the screen
            if (n > 0 && key == GLFW.GLFW_KEY_DOWN) {
                setFocusTo(Math.floorMod(focus + 1, n));
                return true;
            }
            if (n > 0 && key == GLFW.GLFW_KEY_UP) {
                setFocusTo(Math.floorMod(focus - 1, n));
                return true;
            }
        }
        return super.keyPressed(key, scancode, modifiers);
    }

    // ------------------------------------------------------------------ narrator

    /** The focused widget, else the one under the pointer (disabled ones too: their tooltip says why). */
    @Nullable
    private LvWidget narrated() {
        List<LvWidget> list = focusables();
        if (focus >= 0 && focus < list.size()) {
            return list.get(focus);
        }
        for (int i = widgets.size() - 1; i >= 0; i--) {
            LvWidget w = widgets.get(i);
            if (w.visible && w.pointer && (w.focusable() || w.tooltip != null)) {
                return w;
            }
        }
        return null;
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput out) {
        super.updateNarrationState(out);
        LvWidget w = narrated();
        if (w == null) {
            return;
        }
        String text = w.narration();
        if (text == null || text.isEmpty()) {
            return;
        }
        List<LvWidget> list = focusables();
        int index = list.indexOf(w);
        if (index >= 0 && list.size() > 1) {
            out.add(NarratedElementType.POSITION, Component.translatable("narrator.position.screen", index + 1, list.size()));
        }
        NarrationElementOutput nested = out.nest();
        nested.add(NarratedElementType.TITLE, Component.literal(text));
        if (w.tooltip != null && !w.tooltip.isEmpty() && !text.contains(w.tooltip)) {
            nested.add(NarratedElementType.HINT, Component.literal(w.tooltip));
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // drawn in render()
    }
}
