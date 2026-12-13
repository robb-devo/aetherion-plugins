package com.lullvane.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Drawing in physical pixels. Between {@link #begin} and {@link #end} one unit is one screen pixel whatever the GUI
 * scale is, so the Lullvane screens look the same at every GUI scale (a network rule for custom UI).
 */
public final class LvDraw {
    private LvDraw() {
    }

    public static double guiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    public static int width() {
        return Minecraft.getInstance().getWindow().getWidth();
    }

    public static int height() {
        return Minecraft.getInstance().getWindow().getHeight();
    }

    public static void begin(GuiGraphics g) {
        g.flush();
        g.pose().pushPose();
        float s = (float) (1.0 / guiScale());
        g.pose().scale(s, s, 1f);
    }

    public static void end(GuiGraphics g) {
        g.flush();
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ colours

    public static int alpha(int argb, float a) {
        int al = Math.round(((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, a)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static int withAlpha(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }

    public static int lerp(int c0, int c1, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((c0 >>> 24) & 0xFF) + (((c1 >>> 24) & 0xFF) - ((c0 >>> 24) & 0xFF)) * t);
        int r = Math.round(((c0 >> 16) & 0xFF) + (((c1 >> 16) & 0xFF) - ((c0 >> 16) & 0xFF)) * t);
        int g = Math.round(((c0 >> 8) & 0xFF) + (((c1 >> 8) & 0xFF) - ((c0 >> 8) & 0xFF)) * t);
        int b = Math.round((c0 & 0xFF) + ((c1 & 0xFF) - (c0 & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    // ------------------------------------------------------------------ shapes

    public static void rect(GuiGraphics g, float x0, float y0, float x1, float y1, int c) {
        quad(g, x0, y0, x1, y1, c, c, c, c);
    }

    public static void gradV(GuiGraphics g, float x0, float y0, float x1, float y1, int top, int bottom) {
        quad(g, x0, y0, x1, y1, top, bottom, bottom, top);
    }

    public static void gradH(GuiGraphics g, float x0, float y0, float x1, float y1, int left, int right) {
        quad(g, x0, y0, x1, y1, left, left, right, right);
    }

    /** Corner colours: top-left, bottom-left, bottom-right, top-right. */
    public static void quad(GuiGraphics g, float x0, float y0, float x1, float y1, int tl, int bl, int br, int tr) {
        if (((tl | bl | br | tr) >>> 24) == 0) {
            return;
        }
        Matrix4f m = g.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        b.addVertex(m, x0, y0, 0f).setColor(tl);
        b.addVertex(m, x0, y1, 0f).setColor(bl);
        b.addVertex(m, x1, y1, 0f).setColor(br);
        b.addVertex(m, x1, y0, 0f).setColor(tr);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();
    }

    /** A textured quad tinted with {@code c} (white keeps the texture's colours). */
    public static void tex(GuiGraphics g, ResourceLocation loc, float x0, float y0, float x1, float y1,
                           float u0, float v0, float u1, float v1, int c) {
        if (loc == null || (c >>> 24) == 0) {
            return;
        }
        Matrix4f m = g.pose().last().pose();
        RenderSystem.setShaderTexture(0, loc);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        b.addVertex(m, x0, y0, 0f).setUv(u0, v0).setColor(c);
        b.addVertex(m, x0, y1, 0f).setUv(u0, v1).setColor(c);
        b.addVertex(m, x1, y1, 0f).setUv(u1, v1).setColor(c);
        b.addVertex(m, x1, y0, 0f).setUv(u1, v0).setColor(c);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();
    }

    public static void tex(GuiGraphics g, ResourceLocation loc, float x, float y, float w, float h, int c) {
        tex(g, loc, x, y, x + w, y + h, 0f, 0f, 1f, 1f, c);
    }

    /**
     * A rounded rectangle, filled with a horizontal gradient from {@code left} to {@code right}. One mesh: the corners
     * are quarters of the anti-aliased disc in round.png, the rest samples its solid middle.
     */
    public static void roundRect(GuiGraphics g, float x, float y, float w, float h, float r, int left, int right) {
        if (w <= 0 || h <= 0 || ((left | right) >>> 24) == 0) {
            return;
        }
        ResourceLocation round = LvAssets.get("round");
        r = Math.max(0f, Math.min(r, Math.min(w, h) / 2f));
        if (round == null || r < 0.5f) {
            gradH(g, x, y, x + w, y + h, left, right);
            return;
        }
        Matrix4f m = g.pose().last().pose();
        RenderSystem.setShaderTexture(0, round);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float[] xs = {x, x + r, x + w - r, x + w};
        float[] ys = {y, y + r, y + h - r, y + h};
        float[] us = {0f, 0.5f, 0.5f, 1f};
        for (int iy = 0; iy < 3; iy++) {
            for (int ix = 0; ix < 3; ix++) {
                float qx0 = xs[ix], qx1 = xs[ix + 1], qy0 = ys[iy], qy1 = ys[iy + 1];
                if (qx1 - qx0 <= 0f || qy1 - qy0 <= 0f) {
                    continue;
                }
                int c0 = lerp(left, right, (qx0 - x) / w);
                int c1 = lerp(left, right, (qx1 - x) / w);
                float u0 = us[ix], u1 = us[ix + 1], v0 = us[iy], v1 = us[iy + 1];
                b.addVertex(m, qx0, qy0, 0f).setUv(u0, v0).setColor(c0);
                b.addVertex(m, qx0, qy1, 0f).setUv(u0, v1).setColor(c0);
                b.addVertex(m, qx1, qy1, 0f).setUv(u1, v1).setColor(c1);
                b.addVertex(m, qx1, qy0, 0f).setUv(u1, v0).setColor(c1);
            }
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();
    }

    public static void roundRect(GuiGraphics g, float x, float y, float w, float h, float r, int c) {
        roundRect(g, x, y, w, h, r, c, c);
    }

    /**
     * An outline of {@code t} pixels around a rounded rectangle: four edges and four corner arcs, the arcs feathered by
     * half a pixel on both sides so they stay smooth.
     */
    public static void roundOutline(GuiGraphics g, float x, float y, float w, float h, float r, float t, int c) {
        if ((c >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        if (r < 0.5f) {
            // square, as every plate is since the radius went to 0: four crisp edges, no arcs
            rect(g, x, y, x + w, y + t, c);
            rect(g, x, y + h - t, x + w, y + h, c);
            rect(g, x, y + t, x + t, y + h - t, c);
            rect(g, x + w - t, y + t, x + w, y + h - t, c);
            return;
        }
        r = Math.max(t, Math.min(r, Math.min(w, h) / 2f));
        rect(g, x + r, y, x + w - r, y + t, c);
        rect(g, x + r, y + h - t, x + w - r, y + h, c);
        rect(g, x, y + r, x + t, y + h - r, c);
        rect(g, x + w - t, y + r, x + w, y + h - r, c);
        Matrix4f m = g.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float ri = r - t;
        float[] rad = {Math.max(0f, ri - 0.5f), ri + 0.5f, Math.max(ri + 0.5f, r - 0.5f), r + 0.5f};
        int clear = c & 0xFFFFFF;
        int[] col = {clear, c, c, clear};
        int segs = Math.max(6, Math.round(r * 0.9f));
        for (int corner = 0; corner < 4; corner++) {
            float cx = corner == 0 || corner == 3 ? x + r : x + w - r;
            float cy = corner < 2 ? y + r : y + h - r;
            double start = switch (corner) {
                case 0 -> Math.PI;
                case 1 -> Math.PI * 1.5;
                case 2 -> 0.0;
                default -> Math.PI * 0.5;
            };
            for (int i = 0; i < segs; i++) {
                double a0 = start + Math.PI / 2 * i / segs;
                double a1 = start + Math.PI / 2 * (i + 1) / segs;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                for (int k = 0; k < 3; k++) {
                    float r0 = rad[k], r1 = rad[k + 1];
                    if (r1 - r0 <= 0.0001f) {
                        continue;
                    }
                    b.addVertex(m, cx + c0 * r1, cy + s0 * r1, 0f).setColor(col[k + 1]);
                    b.addVertex(m, cx + c0 * r0, cy + s0 * r0, 0f).setColor(col[k]);
                    b.addVertex(m, cx + c1 * r0, cy + s1 * r0, 0f).setColor(col[k]);
                    b.addVertex(m, cx + c1 * r1, cy + s1 * r1, 0f).setColor(col[k + 1]);
                }
            }
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();
    }

    /** A ring (or part of one) of {@code t} pixels, feathered like {@link #roundOutline}; angles in radians, 0 = right. */
    public static void ring(GuiGraphics g, float cx, float cy, float r, float t, double start, double sweep, int c) {
        if ((c >>> 24) == 0 || sweep == 0) {
            return;
        }
        Matrix4f m = g.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float ri = r - t;
        float[] rad = {Math.max(0f, ri - 0.5f), ri + 0.5f, Math.max(ri + 0.5f, r - 0.5f), r + 0.5f};
        int clear = c & 0xFFFFFF;
        int[] col = {clear, c, c, clear};
        int segs = Math.max(8, (int) Math.ceil(Math.abs(sweep) * r / 3.0));
        for (int i = 0; i < segs; i++) {
            double a0 = start + sweep * i / segs;
            double a1 = start + sweep * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            for (int k = 0; k < 3; k++) {
                float r0 = rad[k], r1 = rad[k + 1];
                if (r1 - r0 <= 0.0001f) {
                    continue;
                }
                b.addVertex(m, cx + c0 * r1, cy + s0 * r1, 0f).setColor(col[k + 1]);
                b.addVertex(m, cx + c0 * r0, cy + s0 * r0, 0f).setColor(col[k]);
                b.addVertex(m, cx + c1 * r0, cy + s1 * r0, 0f).setColor(col[k]);
                b.addVertex(m, cx + c1 * r1, cy + s1 * r1, 0f).setColor(col[k + 1]);
            }
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();
    }

    public static void icon(GuiGraphics g, LvAssets.Icon icon, float x, float y, float size, int c) {
        ResourceLocation strip = LvAssets.get("icons");
        float u0 = (float) icon.ordinal() / LvAssets.ICON_COUNT;
        float u1 = (float) (icon.ordinal() + 1) / LvAssets.ICON_COUNT;
        tex(g, strip, x, y, x + size, y + size, u0, 0f, u1, 1f, c);
    }

    public static void glow(GuiGraphics g, float cx, float cy, float radius, int c) {
        tex(g, LvAssets.get("glow"), cx - radius, cy - radius, cx + radius, cy + radius, 0f, 0f, 1f, 1f, c);
    }

    public static void dot(GuiGraphics g, float cx, float cy, float radius, int c) {
        tex(g, LvAssets.get("round"), cx - radius, cy - radius, cx + radius, cy + radius, 0f, 0f, 1f, 1f, c);
    }

    /**
     * The wordmark drawn at any width (for movement only: in between whole steps the pixels are uneven for a moment).
     * {@code texW} is unused since the wordmark became pixel art.
     */
    public static void wordmarkScaled(GuiGraphics g, float x, float y, float drawW, int texW, float alpha) {
        ResourceLocation loc = LvAssets.wordmark(texW);
        float h = drawW * LvAssets.wordmarkAspect();
        tex(g, loc, x, y, x + drawW, y + h, 0f, 0f, 1f, 1f, alpha(0xFFFFFFFF, alpha));
    }

    /**
     * The LULLVANE wordmark inside a box {@code w} pixels wide (and {@code w} times its aspect high), its top-left at
     * (x, y): drawn at the largest whole number of pixels per texel that fits, centred in the box. Returns the box's
     * height, so layouts made for the box keep their places.
     */
    public static float wordmark(GuiGraphics g, float x, float y, int w, float alpha) {
        return wordmark(g, x, y, w, alpha, true);
    }

    /** As {@link #wordmark(GuiGraphics, float, float, int, float)}, flush left in its box unless {@code centre}. */
    public static float wordmark(GuiGraphics g, float x, float y, int w, float alpha, boolean centre) {
        ResourceLocation loc = LvAssets.wordmark(w);
        float boxH = Math.round(w * LvAssets.wordmarkAspect());
        int k = LvAssets.wordmarkScale(w);
        int dw = LvAssets.wordmarkWidth() * k;
        int dh = LvAssets.wordmarkHeight() * k;
        float dx = Math.round(centre ? x + (w - dw) / 2f : x);
        float dy = Math.round(y + (boxH - dh) / 2f);
        tex(g, loc, dx, dy, dx + dw, dy + dh, 0f, 0f, 1f, 1f, alpha(0xFFFFFFFF, alpha));
        return boxH;
    }
}
