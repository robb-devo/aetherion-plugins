package com.lullvane.client.render;

import com.lullvane.client.LullvaneClient;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Text rendered with stb_truetype at the exact pixel size it is shown at, so it stays sharp at every window size and
 * GUI scale (Minecraft's own font is a pixel font that only scales in whole steps). Each string becomes a small texture
 * that is cached; colours are applied when drawing. Render thread only.
 */
public final class LvText {
    public enum Face {
        REGULAR("alegreya_sans_medium.ttf"),
        BOLD("alegreya_sans_bold.ttf"),
        DISPLAY("cinzel_bold.ttf");

        final String file;

        Face(String file) {
            this.file = file;
        }
    }

    private static final class FontData {
        final ByteBuffer data;
        final STBTTFontinfo info;
        final int ascent;
        final int descent;
        final int lineGap;

        FontData(ByteBuffer data, STBTTFontinfo info, int ascent, int descent, int lineGap) {
            this.data = data;
            this.info = info;
            this.ascent = ascent;
            this.descent = descent;
            this.lineGap = lineGap;
        }
    }

    private static final class Entry {
        ResourceLocation loc;
        int texW;
        int texH;
        int pad;
        float width;
    }

    private static final Map<Face, FontData> FONTS = new EnumMap<>(Face.class);
    private static final LinkedHashMap<String, Entry> CACHE = new LinkedHashMap<>(256, 0.75f, true);
    private static final int CACHE_MAX = 320;
    private static int serial;

    private LvText() {
    }

    private static FontData font(Face face) {
        FontData f = FONTS.get(face);
        if (f != null) {
            return f;
        }
        try {
            byte[] bytes = LvTex.resourceBytes("/assets/lullvane/font/" + face.file);
            ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
            buf.put(bytes).flip();
            STBTTFontinfo info = STBTTFontinfo.malloc();
            if (!STBTruetype.stbtt_InitFont(info, buf)) {
                throw new IllegalStateException("stbtt_InitFont failed for " + face.file);
            }
            try (MemoryStack st = MemoryStack.stackPush()) {
                IntBuffer a = st.mallocInt(1);
                IntBuffer d = st.mallocInt(1);
                IntBuffer gap = st.mallocInt(1);
                STBTruetype.stbtt_GetFontVMetrics(info, a, d, gap);
                f = new FontData(buf, info, a.get(0), d.get(0), gap.get(0));
            }
            FONTS.put(face, f);
            return f;
        } catch (Exception e) {
            throw new IllegalStateException("Could not load font " + face.file, e);
        }
    }

    private static float scale(FontData f, int px) {
        return STBTruetype.stbtt_ScaleForMappingEmToPixels(f.info, px);
    }

    /** Distance from the top of a line to the baseline, in pixels. */
    public static int ascent(Face face, int px) {
        FontData f = font(face);
        return (int) Math.ceil(f.ascent * scale(f, px));
    }

    /** Height of capital letters, for centring text on a line. */
    public static float capHeight(Face face, int px) {
        return px * (face == Face.DISPLAY ? 0.70f : 0.64f);
    }

    public static int lineHeight(Face face, int px) {
        FontData f = font(face);
        return (int) Math.ceil((f.ascent - f.descent + f.lineGap) * scale(f, px));
    }

    /** Advance width of the text in pixels. */
    public static float width(Face face, int px, String s) {
        if (s == null || s.isEmpty()) {
            return 0f;
        }
        String key = key(face, px, s, false);
        Entry e = CACHE.get(key);
        if (e != null) {
            return e.width;
        }
        return layout(font(face), px, s, null, null);
    }

    private static float layout(FontData f, int px, String s, int[] glyphsOut, float[] xsOut) {
        float scale = scale(f, px);
        int[] cps = s.codePoints().toArray();
        float pen = 0f;
        try (MemoryStack st = MemoryStack.stackPush()) {
            IntBuffer adv = st.mallocInt(1);
            IntBuffer lsb = st.mallocInt(1);
            int prev = -1;
            for (int i = 0; i < cps.length; i++) {
                int gi = STBTruetype.stbtt_FindGlyphIndex(f.info, cps[i]);
                if (prev >= 0) {
                    pen += STBTruetype.stbtt_GetGlyphKernAdvance(f.info, prev, gi) * scale;
                }
                if (glyphsOut != null) {
                    glyphsOut[i] = gi;
                    xsOut[i] = pen;
                }
                STBTruetype.stbtt_GetGlyphHMetrics(f.info, gi, adv, lsb);
                pen += adv.get(0) * scale;
                prev = gi;
            }
        }
        return pen;
    }

    private static String key(Face face, int px, String s, boolean blur) {
        return face.ordinal() + ":" + px + ":" + (blur ? "b:" : "") + s;
    }

    private static Entry entry(Face face, int px, String s, boolean blur) {
        String key = key(face, px, s, blur);
        Entry e = CACHE.get(key);
        if (e == null) {
            e = rasterize(face, px, s, blur);
            CACHE.put(key, e);
            trim();
        }
        return e;
    }

    private static void trim() {
        Iterator<Map.Entry<String, Entry>> it = CACHE.entrySet().iterator();
        while (CACHE.size() > CACHE_MAX && it.hasNext()) {
            Entry old = it.next().getValue();
            it.remove();
            if (old.loc != null) {
                LvTex.release(old.loc);
            }
        }
    }

    private static Entry rasterize(Face face, int px, String s, boolean blur) {
        FontData f = font(face);
        float scale = scale(f, px);
        int n = s.codePoints().toArray().length;
        int[] glyphs = new int[n];
        float[] xs = new float[n];
        float width = layout(f, px, s, glyphs, xs);
        int ascentPx = (int) Math.ceil(f.ascent * scale);
        int descentPx = (int) Math.ceil(-f.descent * scale);
        int radius = blur ? Math.max(2, Math.round(px * 0.18f)) : 0;
        int pad = 2 + radius * 2;
        int w = (int) Math.ceil(width) + 2 * pad + 2;
        int h = ascentPx + descentPx + 2 * pad;
        int[] cov = new int[w * h];
        try (MemoryStack st = MemoryStack.stackPush()) {
            IntBuffer x0 = st.mallocInt(1);
            IntBuffer y0 = st.mallocInt(1);
            IntBuffer x1 = st.mallocInt(1);
            IntBuffer y1 = st.mallocInt(1);
            for (int i = 0; i < n; i++) {
                int gi = glyphs[i];
                float base = (float) Math.floor(xs[i]);
                float sub = xs[i] - base;
                STBTruetype.stbtt_GetGlyphBitmapBoxSubpixel(f.info, gi, scale, scale, sub, 0f, x0, y0, x1, y1);
                int gw = x1.get(0) - x0.get(0);
                int gh = y1.get(0) - y0.get(0);
                if (gw <= 0 || gh <= 0) {
                    continue;
                }
                ByteBuffer bmp = MemoryUtil.memAlloc(gw * gh);
                try {
                    STBTruetype.stbtt_MakeGlyphBitmapSubpixel(f.info, bmp, gw, gh, gw, scale, scale, sub, 0f, gi);
                    int ox = pad + (int) base + x0.get(0);
                    int oy = pad + ascentPx + y0.get(0);
                    for (int yy = 0; yy < gh; yy++) {
                        int ty = oy + yy;
                        if (ty < 0 || ty >= h) {
                            continue;
                        }
                        for (int xx = 0; xx < gw; xx++) {
                            int tx = ox + xx;
                            if (tx < 0 || tx >= w) {
                                continue;
                            }
                            int v = bmp.get(yy * gw + xx) & 0xFF;
                            if (v != 0) {
                                int idx = ty * w + tx;
                                cov[idx] = Math.min(255, cov[idx] + v);
                            }
                        }
                    }
                } finally {
                    MemoryUtil.memFree(bmp);
                }
            }
        }
        if (blur) {
            for (int pass = 0; pass < 3; pass++) {
                cov = boxBlur(cov, w, h, radius);
            }
        }
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setPixelRGBA(x, y, (cov[y * w + x] << 24) | 0x00FFFFFF);
            }
        }
        Entry e = new Entry();
        e.loc = LullvaneClient.id("lv/text_" + (serial++));
        LvTex.upload(e.loc, img, true);
        e.texW = w;
        e.texH = h;
        e.pad = pad;
        e.width = width;
        return e;
    }

    private static int[] boxBlur(int[] src, int w, int h, int r) {
        int[] tmp = new int[w * h];
        int[] out = new int[w * h];
        int div = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int sum = 0;
            for (int x = -r; x <= r; x++) {
                sum += src[y * w + Math.max(0, Math.min(w - 1, x))];
            }
            for (int x = 0; x < w; x++) {
                tmp[y * w + x] = sum / div;
                int add = Math.min(w - 1, x + r + 1);
                int rem = Math.max(0, x - r);
                sum += src[y * w + add] - src[y * w + rem];
            }
        }
        for (int x = 0; x < w; x++) {
            int sum = 0;
            for (int y = -r; y <= r; y++) {
                sum += tmp[Math.max(0, Math.min(h - 1, y)) * w + x];
            }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = sum / div;
                int add = Math.min(h - 1, y + r + 1);
                int rem = Math.max(0, y - r);
                sum += tmp[add * w + x] - tmp[rem * w + x];
            }
        }
        return out;
    }

    /** Draws text with the top of its line at y. Returns the advance width. */
    public static float draw(GuiGraphics g, Face face, int px, String s, float x, float y, int argb) {
        if (s == null || s.isEmpty() || (argb >>> 24) == 0) {
            return s == null ? 0f : width(face, px, s);
        }
        Entry e = entry(face, px, s, false);
        float dx = Math.round(x) - e.pad;
        float dy = Math.round(y) - e.pad;
        LvDraw.tex(g, e.loc, dx, dy, dx + e.texW, dy + e.texH, 0f, 0f, 1f, 1f, argb);
        return e.width;
    }

    /** A soft shadow of the text (for text over the panorama), drawn under {@link #draw}. */
    public static void shadow(GuiGraphics g, Face face, int px, String s, float x, float y, int argb) {
        if (s == null || s.isEmpty() || (argb >>> 24) == 0) {
            return;
        }
        Entry e = entry(face, px, s, true);
        float dx = Math.round(x) - e.pad;
        float dy = Math.round(y) - e.pad;
        LvDraw.tex(g, e.loc, dx, dy, dx + e.texW, dy + e.texH, 0f, 0f, 1f, 1f, argb);
    }

    public static float drawCentered(GuiGraphics g, Face face, int px, String s, float cx, float y, int argb) {
        float w = width(face, px, s);
        draw(g, face, px, s, cx - w / 2f, y, argb);
        return w;
    }

    public static float drawRight(GuiGraphics g, Face face, int px, String s, float right, float y, int argb) {
        float w = width(face, px, s);
        draw(g, face, px, s, right - w, y, argb);
        return w;
    }

    /** Shortens the text with an ellipsis so it fits {@code max} pixels. */
    public static String fit(Face face, int px, String s, float max) {
        // half a pixel of slack: a label laid out at exactly its own width must not lose its last letters to float error
        max += 0.5f;
        if (width(face, px, s) <= max) {
            return s;
        }
        String ell = "…";
        int end = s.length();
        while (end > 0 && width(face, px, s.substring(0, end) + ell) > max) {
            end--;
        }
        return end <= 0 ? ell : s.substring(0, end).stripTrailing() + ell;
    }

    /** Word wrap to lines of at most {@code max} pixels. */
    public static List<String> wrap(Face face, int px, String s, float max) {
        List<String> lines = new ArrayList<>();
        for (String para : s.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String trial = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && width(face, px, trial) > max) {
                    lines.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(trial);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }
}
