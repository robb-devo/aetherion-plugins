package com.lullvane.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.CommonComponents;
import org.lwjgl.glfw.GLFW;

/** A control of a Lullvane screen, positioned in physical pixels. */
public abstract class LvWidget {
    public float x;
    public float y;
    public float w;
    public float h;
    public boolean visible = true;
    public boolean active = true;
    public boolean focused;
    /** Shown in a small box after the pointer rests on the widget. */
    public String tooltip;
    /** Extra alpha and sideways offset, for the title screen's intro. */
    public float alpha = 1f;
    public float offsetX;
    /** The pointer is over the widget (also when it is disabled). */
    public boolean pointer;
    protected float hover;
    protected float press;
    protected float hoverTime;

    public LvWidget bounds(float x, float y, float w, float h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        return this;
    }

    public LvWidget tooltip(String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public boolean isOver(double mx, double my) {
        return visible && mx >= x + offsetX && mx < x + offsetX + w && my >= y && my < y + h;
    }

    public final void render(GuiGraphics g, double mx, double my, float dt) {
        if (!visible || alpha <= 0.002f) {
            pointer = false;
            hoverTime = 0f;
            return;
        }
        pointer = isOver(mx, my);
        boolean over = active && pointer;
        // a disabled widget still shows its tooltip (it says why it is disabled)
        hoverTime = pointer ? hoverTime + dt : 0f;
        hover = LvUi.approach(hover, over || focused ? 1f : 0f, dt, 16f);
        press = LvUi.approach(press, 0f, dt, 7f);
        draw(g, mx, my, dt);
    }

    protected abstract void draw(GuiGraphics g, double mx, double my, float dt);

    /** True when the tooltip should show now. */
    public boolean showsTooltip() {
        return tooltip != null && !tooltip.isEmpty() && hoverTime > 0.45f;
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !active || button != 0 || !isOver(mx, my)) {
            return false;
        }
        press = 1f;
        onClick(mx, my);
        return true;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        return false;
    }

    public boolean mouseReleased(double mx, double my, int button) {
        return false;
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        return false;
    }

    public boolean keyPressed(int key) {
        if (focused && active && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE)) {
            press = 1f;
            onClick(x + w / 2f, y + h / 2f);
            return true;
        }
        return false;
    }

    protected void onClick(double mx, double my) {
    }

    public boolean focusable() {
        return visible && active;
    }

    /** What the narrator says for this widget: its label and state. */
    public String narration() {
        return tooltip == null ? "" : tooltip;
    }

    protected static String onOff(boolean on) {
        return (on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).getString();
    }

    /** Multiplies the alpha of an ARGB colour by this widget's alpha (and an extra factor). */
    protected int a(int argb, float extra) {
        float f = alpha * extra * (active ? 1f : 0.45f);
        int al = Math.round(((argb >>> 24) & 0xFF) * LvUi.clamp(f, 0f, 1f));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    protected int a(int argb) {
        return a(argb, 1f);
    }
}
