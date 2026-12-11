package com.lullvane.client.ui;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Shared look and units of the Lullvane screens. Everything is laid out in physical pixels and sized by {@link #unit},
 * which follows the window size and ignores the GUI scale.
 */
public final class LvUi {
    // The network's palette, the one the in-game HUD is painted in: ink plates, a brass accent, warm white text.
    // No gradients, no glow: a surface has one colour, an edge is one hairline, the accent marks one thing at a time.
    public static final int INK = 0xFF0B0C12;
    public static final int INK_SOFT = 0xFF14151D;
    /** Quiet secondary marks (list markers, the ring of a busy sign). */
    public static final int ARCANE = 0xFF9AA0B8;
    public static final int ARCANE_SOFT = 0xFFB9BED0;
    public static final int ARCANE_DEEP = 0xFF23252F;
    public static final int GOLD = 0xFFD9B36A;
    public static final int GOLD_HI = 0xFFF0D595;
    public static final int GOLD_DEEP = 0xFFA8833E;
    public static final int PARCHMENT = 0xFFEFE6D0;
    public static final int TEXT = 0xFFECEAE4;
    public static final int TEXT_DIM = 0xFFA8A6A0;
    public static final int TEXT_FAINT = 0xFF76757A;
    public static final int GREEN = 0xFF7BC98A;
    public static final int AMBER = 0xFFE0B45A;
    public static final int RED = 0xFFE0736B;
    /** A sheet over the panorama (the settings panel, a tooltip). */
    public static final int SHEET = 0xF20E0F16;
    /** Plates and plain buttons: dark, see-through, one colour. */
    public static final int GLASS = 0xB80D0E15;
    public static final int GLASS_HOVER = 0xD8181A24;
    /** What lies under the pointer or the keyboard focus. */
    public static final int HOVER = 0x14FFFFFF;
    public static final int LINE = 0x2EFFFFFF;

    private LvUi() {
    }

    public static Window window() {
        return Minecraft.getInstance().getWindow();
    }

    public static int width() {
        return window().getWidth();
    }

    public static int height() {
        return window().getHeight();
    }

    /** One design pixel at 1920x1080 (and larger on bigger windows, smaller on small ones). */
    public static float unit() {
        int w = Math.max(1, width());
        int h = Math.max(1, height());
        return clamp(Math.min(h / 1080f, w / 1700f), 0.55f, 4f);
    }

    /** A font size in pixels for a design size, never below what stays readable. */
    public static int fs(float design) {
        int min = design >= 24f ? 15 : design >= 15f ? 12 : 11;
        return Math.max(min, Math.round(design * unit()));
    }

    /** The one corner radius of every plate and button: barely there, like the HUD's plates. */
    public static float radius() {
        return Math.max(2f, Math.round(3f * unit()));
    }

    /** A hairline: one physical pixel, two on large windows. */
    public static float hair() {
        return Math.max(1f, Math.round(unit()));
    }

    /** A length in physical pixels for a design length. */
    public static float px(float design) {
        return design * unit();
    }

    /** GUI coordinates (as Minecraft passes them to screens) to physical pixels. */
    public static double physX(double guiX) {
        Window w = window();
        return guiX * w.getWidth() / Math.max(1, w.getGuiScaledWidth());
    }

    public static double physY(double guiY) {
        Window w = window();
        return guiY * w.getHeight() / Math.max(1, w.getGuiScaledHeight());
    }

    /** The mouse in physical pixels, straight from the cursor (exact at every GUI scale). */
    public static double mouseX() {
        Minecraft mc = Minecraft.getInstance();
        Window w = mc.getWindow();
        return mc.mouseHandler.xpos() * w.getWidth() / Math.max(1, w.getScreenWidth());
    }

    public static double mouseY() {
        Minecraft mc = Minecraft.getInstance();
        Window w = mc.getWindow();
        return mc.mouseHandler.ypos() * w.getHeight() / Math.max(1, w.getScreenHeight());
    }

    /** Frame-rate independent easing of {@code cur} towards {@code target}; {@code speed} is roughly 1/seconds. */
    public static float approach(float cur, float target, float dt, float speed) {
        float k = 1f - (float) Math.exp(-dt * speed);
        float v = cur + (target - cur) * k;
        return Math.abs(target - v) < 0.002f ? target : v;
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static float easeOut(float t) {
        t = clamp(t, 0f, 1f);
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    public static float easeInOut(float t) {
        t = clamp(t, 0f, 1f);
        return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    }

    public static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
