package com.lullvane.client.render;

import com.lullvane.client.LullvaneClient;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
 * The screens' text. Since 2026-12-13 ({@link #PIXEL}, Robb: the menus looked AI-made) every face is Minecraft's own
 * pixel font at a whole number of pixels per texel, as the game's HUD and menus are: REGULAR plain, BOLD and DISPLAY
 * bold. The stb_truetype path (Alegreya Sans, Cinzel) stays for PIXEL = false: text rendered at the exact pixel size
 * it is shown at, each string a small cached texture, colours applied when drawing. Render thread only.
 */
public final class LvText {
    /** Minecraft's pixel font for every face, in whole steps (true), or the TTF faces (false). */
    public static final boolean PIXEL = true;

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
    /** Enough for every string of every menu tab plus the loading percentages, so switching never rasterizes again. */
    private static final int CACHE_MAX = 1024;
    /** Measured widths of texts that are only measured (wrapping and shortening try many), so a frame only looks them up. */
    private static final LinkedHashMap<String, Float> WIDTHS = new LinkedHashMap<>(512, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Float> eldest) {
            return size() > 4096;
        }
    };
    private static final LinkedHashMap<String, Boolean> COVERED = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > 1024;
        }
    };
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
        if (PIXEL) {
            return Math.round(7f * mcScale(px));
        }
        FontData f = font(face);
        return (int) Math.ceil(f.ascent * scale(f, px));
    }

    /** Height of capital letters, for centring text on a line. */
    public static float capHeight(Face face, int px) {
        if (PIXEL) {
            return 7f * mcScale(px);
        }
        return px * (face == Face.DISPLAY ? 0.70f : 0.64f);
    }

    public static int lineHeight(Face face, int px) {
        if (PIXEL) {
            return Math.round(10f * mcScale(px));
        }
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
        if (!covered(face, s)) {
            return mcWidth(face, px, s);
        }
        Float known = WIDTHS.get(key);
        if (known != null) {
            return known;
        }
        float w = layout(font(face), px, s, null, null);
        WIDTHS.put(key, w);
        return w;
    }

    /** Characters that take no room and draw nothing (soft hyphen, joiners, direction marks, control characters). */
    private static boolean invisible(int cp) {
        return Character.getType(cp) == Character.FORMAT || Character.isISOControl(cp);
    }

    private static boolean space(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp);
    }

    /**
     * Whether the face has a glyph for every visible character of the text. Our fonts cover Latin, Greek and (Alegreya)
     * Cyrillic; a text in another script (a vanilla label in Chinese, Arabic, Hindi, ...) is drawn with Minecraft's own
     * font instead, which has them all, so no language ends up with blank buttons. The answer is cached, so measuring
     * and drawing always agree.
     */
    private static boolean covered(Face face, String s) {
        if (PIXEL) {
            return false;
        }
        String key = face.ordinal() + ":" + s;
        Boolean known = COVERED.get(key);
        if (known != null) {
            return known;
        }
        FontData f = font(face);
        boolean ok = true;
        for (int i = 0; i < s.length() && ok; ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (!space(cp) && !invisible(cp)) {
                ok = STBTruetype.stbtt_FindGlyphIndex(f.info, cp) != 0;
            }
        }
        COVERED.put(key, ok);
        return ok;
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
                if (gi == 0 && invisible(cps[i])) {
                    // no room, no glyph (and no box for a missing one)
                    if (glyphsOut != null) {
                        glyphsOut[i] = -1;
                        xsOut[i] = pen;
                    }
                    continue;
                }
                if (gi == 0 && space(cps[i])) {
                    // a space the font lacks (the narrow no-break space of French numbers): a normal space
                    gi = STBTruetype.stbtt_FindGlyphIndex(f.info, ' ');
                }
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

    // ------------------------------------------------------------------ Minecraft's font, for scripts ours lack

    /**
     * Minecraft's font is 9 units per line; this makes its line as tall as ours. With {@link #PIXEL} a whole number
     * (a pixel font scaled by a fraction smears), so a size is the nearest whole step.
     */
    private static float mcScale(int px) {
        return PIXEL ? Math.max(1, Math.round(px / 9f)) : px / 9f;
    }

    private static boolean bold(Face face) {
        return PIXEL && face != Face.REGULAR;
    }

    private static Component mcText(Face face, String s) {
        MutableComponent c = Component.literal(s);
        return bold(face) ? c.withStyle(ChatFormatting.BOLD) : c;
    }

    private static float mcWidth(Face face, int px, String s) {
        if (!LvPixelFont.mcReady()) {
            return LvPixelFont.width(s, bold(face)) * mcScale(px); // start-up: the game's font is not loaded yet
        }
        // measured as drawn: in Arabic and Persian drawString shapes the text first, which changes the letters' widths
        Font font = Minecraft.getInstance().font;
        if (bold(face)) {
            return font.width(mcText(face, s)) * mcScale(px);
        }
        return font.width(font.isBidirectional() ? font.bidirectionalShaping(s) : s) * mcScale(px);
    }

    /** Draws with Minecraft's font, its baseline (7 units below its top) on our baseline. */
    private static void mcDraw(GuiGraphics g, Face face, int px, String s, float x, float y, int argb) {
        if ((argb >>> 24) < 4) {
            return; // Minecraft's font draws an alpha below 4 as fully opaque
        }
        float sc = mcScale(px);
        if (!LvPixelFont.mcReady()) {
            // start-up: the game's font would draw every letter as a box until it is loaded
            LvPixelFont.draw(g, s, Math.round(x), Math.round(y + ascent(face, px) - 7f * sc), sc, bold(face), argb);
            return;
        }
        Font font = Minecraft.getInstance().font;
        g.flush();
        g.pose().pushPose();
        g.pose().translate(Math.round(x), Math.round(y + ascent(face, px) - 7f * sc), 0f);
        g.pose().scale(sc, sc, 1f);
        if (bold(face)) {
            g.drawString(font, mcText(face, s), 0, 0, argb, false);
        } else {
            g.drawString(font, s, 0, 0, argb, false);
        }
        g.flush();
        g.pose().popPose();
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
                if (gi < 0) {
                    continue;
                }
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
        if (!covered(face, s)) {
            mcDraw(g, face, px, s, x, y, argb);
            return mcWidth(face, px, s);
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
        if (!covered(face, s)) {
            // Minecraft's font: a plain drop shadow instead of the soft one
            float off = Math.max(1f, Math.round(mcScale(px)));
            mcDraw(g, face, px, s, x + off, y + off, argb);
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
            end = s.offsetByCodePoints(end, -1); // never split a surrogate pair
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
                if (line.length() == word.length()) {
                    breakLongWord(face, px, line, max, lines);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    /**
     * A word wider than a whole line (text without spaces: Chinese, Japanese, Thai, a long link) breaks between
     * characters; the rest stays in {@code line}.
     */
    private static void breakLongWord(Face face, int px, StringBuilder line, float max, List<String> lines) {
        String cur = line.toString();
        while (cur.codePointCount(0, cur.length()) > 1 && width(face, px, cur) > max) {
            int end = cur.length();
            while (end > 0 && width(face, px, cur.substring(0, end)) > max) {
                end = cur.offsetByCodePoints(end, -1);
            }
            if (end <= 0) {
                end = cur.offsetByCodePoints(0, 1); // not even one character fits: one per line
            }
            lines.add(cur.substring(0, end));
            cur = cur.substring(end);
        }
        line.setLength(0);
        line.append(cur);
    }
}
