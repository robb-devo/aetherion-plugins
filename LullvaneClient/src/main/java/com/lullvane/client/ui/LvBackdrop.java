package com.lullvane.client.ui;

import com.lullvane.client.L;
import com.lullvane.client.LvConfig;
import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvPanorama;
import com.lullvane.client.render.LvText;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** The hub panorama with the night shading used by the loading and connecting screens, and their tip line. */
public final class LvBackdrop {
    private static final long TIP_MS = 7000L;
    private static final long TIP_FADE_MS = 450L;

    private LvBackdrop() {
    }

    /**
     * The night gradient, then the hub panorama over it once loaded (or only the gradient with the hub turned off).
     * GUI coordinates; call outside {@link LvDraw#begin}.
     */
    public static void hub(GuiGraphics g, float alpha) {
        if (alpha <= 0.002f) {
            return;
        }
        boolean pano = LvPanorama.enabled() && LvPanorama.ready();
        if (!pano || LvPanorama.loadedFade() < 1f) {
            // the night sky while the hub loads (and under its first fade-in)
            LvDraw.begin(g);
            LvDraw.gradV(g, 0, 0, LvUi.width(), LvUi.height(), LvDraw.alpha(LvUi.INK_SOFT, alpha), LvDraw.alpha(LvUi.INK, alpha));
            LvDraw.end(g);
        }
        if (pano) {
            LvPanorama.render(g, alpha);
        }
    }

    /** {@link #hub} with the darker shading and vignette of the loading screens. */
    public static void loading(GuiGraphics g, float alpha) {
        hub(g, alpha);
        if (alpha <= 0.002f) {
            return;
        }
        int w = LvUi.width();
        int h = LvUi.height();
        LvDraw.begin(g);
        LvDraw.rect(g, 0, 0, w, h, LvDraw.alpha(0xA00A0E2C, alpha));
        LvDraw.tex(g, LvAssets.get("vignette"), 0, 0, w, h, 0f, 0f, 1f, 1f, LvDraw.alpha(0xFFFFFFFF, alpha));
        float r = Math.max(w, h) * 0.42f;
        LvDraw.glow(g, w / 2f, h * 0.44f, r, LvDraw.alpha(0xFF5A3FB8, 0.30f * alpha));
        LvDraw.end(g);
    }

    /** The rotating tip at the bottom (when tips are on). Physical pixels, inside {@link LvDraw#begin}. */
    public static void tip(GuiGraphics g, float alpha) {
        tip(g, alpha, 0f);
    }

    /**
     * @param minTop nothing of the tip goes above this y (physical pixels), e.g. the bottom of a screen's buttons:
     *               without room the "TIP" label row goes first, then the whole tip
     */
    public static void tip(GuiGraphics g, float alpha, float minTop) {
        if (!LvConfig.get().loadingTips || alpha <= 0.002f) {
            return;
        }
        List<String> tips = L.tips();
        if (tips.isEmpty()) {
            return;
        }
        long now = Util.getMillis();
        int idx = (int) ((now / TIP_MS) % tips.size());
        long into = now % TIP_MS;
        float f = Math.min(1f, Math.min(into, TIP_MS - into) / (float) TIP_FADE_MS);
        float a = alpha * f;
        float u = LvUi.unit();
        int w = LvUi.width();
        int h = LvUi.height();
        int lpx = LvUi.fs(13);
        int tpx = LvUi.fs(18);
        float maxW = Math.min(w - 80f * u, 980f * u);
        List<String> lines = LvText.wrap(LvText.Face.REGULAR, tpx, tips.get(idx), maxW);
        if (lines.size() > 2) {
            lines = lines.subList(0, 2);
        }
        float lh = LvText.lineHeight(LvText.Face.REGULAR, tpx);
        float margin = Math.max(48f * u, 28f);
        float labelH = lpx * 1.9f;
        float room = minTop > 0f ? minTop + 10f * u : 0f;
        float y = h - margin - labelH - lines.size() * lh;
        if (y < room) {
            // too close to the buttons: the tip without its label, or none
            float textTop = h - margin - lines.size() * lh;
            if (textTop >= room) {
                drawTipLines(g, lines, tpx, lh, w / 2f, textTop, a);
            }
            return;
        }
        String label = L.t("loading.tip").toUpperCase(java.util.Locale.ROOT);
        float lw = LvText.width(LvText.Face.BOLD, lpx, label);
        float lineW = 34f * u;
        float cx = w / 2f;
        float ly = y + LvText.ascent(LvText.Face.BOLD, lpx) - LvText.capHeight(LvText.Face.BOLD, lpx) / 2f;
        LvDraw.rect(g, cx - lw / 2f - 14f * u - lineW, ly, cx - lw / 2f - 14f * u, ly + Math.max(1f, u), LvDraw.alpha(LvUi.GOLD, 0.7f * a));
        LvDraw.rect(g, cx + lw / 2f + 14f * u, ly, cx + lw / 2f + 14f * u + lineW, ly + Math.max(1f, u), LvDraw.alpha(LvUi.GOLD, 0.7f * a));
        LvText.drawCentered(g, LvText.Face.BOLD, lpx, label, cx, y, LvDraw.alpha(LvUi.GOLD, a));
        drawTipLines(g, lines, tpx, lh, cx, y + labelH, a);
    }

    private static void drawTipLines(GuiGraphics g, List<String> lines, int tpx, float lh, float cx, float ty, float a) {
        for (String line : lines) {
            LvText.shadow(g, LvText.Face.REGULAR, tpx, line, cx - LvText.width(LvText.Face.REGULAR, tpx, line) / 2f, ty + 1f, LvDraw.alpha(0xFF000000, 0.55f * a));
            LvText.drawCentered(g, LvText.Face.REGULAR, tpx, line, cx, ty, LvDraw.alpha(LvUi.TEXT, 0.92f * a));
            ty += lh;
        }
    }
}
