package com.lullvane.client.ui;

import com.lullvane.client.LullvaneClient;
import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.opengl.GL11;

/**
 * What the loading screen draws instead of the Mojang logo: the hub at night, the LULLVANE wordmark, a gold progress
 * bar and a tip. The timing is Minecraft's (see LoadingOverlayMixin); when the main menu takes over, the wordmark glides
 * to its place in the menu.
 */
public final class LvLoading {
    /** True only while the main menu is drawn under the loading screen whose wordmark is gliding into the menu. */
    public static boolean wordmarkGliding;

    private LvLoading() {
    }

    /**
     * Everything drawn after this covers the screen below: its text and items wrote depth (shadowed text and items sit
     * in front of z=0), and the loading screen's layers are depth-tested, so they would leave holes in their shape.
     */
    private static void coverScreenBelow(GuiGraphics g) {
        g.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    /**
     * @param fadeIn   a reload in a running game (the screen below shows through at first)
     * @param out      seconds since loading finished, or -1 (0-1: bar fades, 1-2: the screen below fades in)
     * @param in       half-seconds since a fade-in reload started, or -1
     * @param progress smoothed progress, 0 to 1
     */
    public static void render(GuiGraphics g, Minecraft mc, boolean fadeIn, float out, float in, float progress,
                              int mouseX, int mouseY, float partial) {
        float bg;
        float content;
        float logo;
        boolean handover = false;
        if (out >= 1f) {
            handover = mc.screen instanceof LvTitleScreen;
            if (mc.screen != null) {
                // the main menu leaves its wordmark out while this one glides into its place
                wordmarkGliding = handover;
                try {
                    mc.screen.render(g, 0, 0, partial);
                } finally {
                    wordmarkGliding = false;
                }
                coverScreenBelow(g);
            }
            float t = LvUi.clamp(out - 1f, 0f, 1f);
            bg = 1f - LvUi.easeInOut(t);
            content = 0f;
            logo = handover ? 1f : bg;
        } else if (fadeIn) {
            if (mc.screen != null && in < 1f) {
                mc.screen.render(g, mouseX, mouseY, partial);
                coverScreenBelow(g);
            }
            bg = LvUi.clamp(in, 0.15f, 1f);
            float shown = LvUi.clamp(in, 0f, 1f);
            content = shown * (out < 0f ? 1f : 1f - LvUi.clamp(out, 0f, 1f));
            logo = shown;
        } else {
            bg = 1f;
            content = out < 0f ? 1f : 1f - LvUi.clamp(out, 0f, 1f);
            logo = 1f;
        }

        LvBackdrop.loading(g, bg);

        int w = LvUi.width();
        int h = LvUi.height();
        float u = LvUi.unit();
        LvDraw.begin(g);
        int wmW = Math.round(Math.min(w * 0.5f, 640f * u));
        float wmH = wmW * LvAssets.wordmarkAspect();
        float wmX = Math.round((w - wmW) / 2f);
        float wmY = Math.round(h * 0.43f - wmH / 2f);
        if (handover) {
            LvTitleScreen.Layout l = LvTitleScreen.Layout.of(w, h);
            float t = LvUi.easeInOut(LvUi.clamp(out - 1f, 0f, 1f));
            float x = wmX + (l.wmX - wmX) * t;
            float y = wmY + (l.wmY - wmY) * t;
            float dw = wmW + (l.wmW - wmW) * t;
            if (t >= 0.999f) {
                LvDraw.wordmark(g, l.wmX, l.wmY, l.wmW, 1f);
            } else {
                LvDraw.wordmarkScaled(g, x, y, dw, Math.max(wmW, l.wmW), 1f);
            }
        } else if (logo > 0.002f) {
            LvDraw.wordmark(g, wmX, wmY, wmW, logo);
        }

        if (content > 0.002f) {
            float barW = Math.round(wmW * 0.62f);
            float barH = Math.max(3f, Math.round(4f * u));
            float barX = Math.round((w - barW) / 2f);
            float barY = Math.round(wmY + wmH + 46f * u);
            LvDraw.roundRect(g, barX, barY, barW, barH, barH / 2f, LvDraw.alpha(0x38FFFFFF, content));
            float fw = barW * LvUi.clamp(progress, 0f, 1f);
            if (fw > barH) {
                LvDraw.roundRect(g, barX, barY, fw, barH, barH / 2f, LvDraw.alpha(LvUi.GOLD_DEEP, content), LvDraw.alpha(LvUi.GOLD_HI, content));
                LvDraw.glow(g, barX + fw, barY + barH / 2f, 22f * u, LvDraw.alpha(LvUi.GOLD_HI, 0.55f * content));
            }
            int ppx = LvUi.fs(14);
            String pct = Math.round(LvUi.clamp(progress, 0f, 1f) * 100f) + "%";
            LvText.drawCentered(g, LvText.Face.BOLD, ppx, pct, w / 2f, barY + barH + 14f * u, LvDraw.alpha(LvUi.TEXT_FAINT, content));

            LvBackdrop.tip(g, content);

            int vpx = LvUi.fs(13);
            float m = Math.max(16f, 26f * u);
            LvText.draw(g, LvText.Face.REGULAR, vpx, "Lullvane Client " + LullvaneClient.version(), m, h - m - vpx * 1.2f,
                LvDraw.alpha(LvUi.TEXT_FAINT, 0.8f * content));
        }
        LvDraw.end(g);
    }
}
