package com.lullvane.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lullvane.client.LullvaneClient;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Minecraft's own pixel font for the seconds before the game has loaded it: the loading screen at start-up is drawn
 * while the game's fonts are still missing, and its font then shows every letter as a box. The bitmap sheets of
 * minecraft:include/default are read straight from the game's files and laid out as the game lays them out: advance =
 * last filled column + 1 (scaled to the provider's height) + 1, glyph top at 7 - ascent, space 4, bold = the glyph again
 * one unit to the right and one unit wider. A character outside those sheets takes no room and draws nothing, never a
 * box. Once the game's font has its letters ({@link #mcReady}) {@link LvText} draws with it instead. Render thread only.
 */
public final class LvPixelFont {
    private static final class Sheet {
        ResourceLocation loc;
        final List<float[]> quads = new ArrayList<>();
    }

    private static final class Glyph {
        Sheet sheet;
        float u0;
        float v0;
        float u1;
        float v1;
        /** Drawn size and top, in font units (one unit = one texel of ascii.png). */
        float w;
        float h;
        float top;
        int advance;
    }

    private static final int SPACE_ADVANCE = 4;
    private static Map<Integer, Glyph> glyphs;
    private static final List<Sheet> SHEETS = new ArrayList<>();
    private static boolean failed;
    private static boolean ready;

    private LvPixelFont() {
    }

    /**
     * Whether Minecraft's own font has its letters yet. Before the first resource load every character is the same
     * missing box, so "i" is as wide as "W"; with the real font it is a third of it. Stays true once true.
     */
    public static boolean mcReady() {
        if (!ready) {
            Font f = Minecraft.getInstance().font;
            ready = f != null && f.width("i") < f.width("W");
        }
        return ready;
    }

    /** Advance width of the text in font units (multiply by the scale). */
    public static int width(String s, boolean bold) {
        if (!load() || s == null) {
            return 0;
        }
        int units = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            Glyph gl = glyphs.get(cp);
            if (gl != null) {
                units += gl.advance + (bold ? 1 : 0);
            }
        }
        return units;
    }

    /**
     * Draws the text with the top of Minecraft's line (7 units above the baseline) at (x, y), {@code scale} pixels per
     * unit, in the current pose. Returns the advance in pixels.
     */
    public static float draw(GuiGraphics g, String s, float x, float y, float scale, boolean bold, int argb) {
        if (!load() || s == null || s.isEmpty()) {
            return 0f;
        }
        float pen = 0f;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            Glyph gl = glyphs.get(cp);
            if (gl == null) {
                continue;
            }
            if (gl.sheet != null) {
                float gx = x + pen * scale;
                float gy = y + gl.top * scale;
                gl.sheet.quads.add(new float[]{gx, gy, gx + gl.w * scale, gy + gl.h * scale, gl.u0, gl.v0, gl.u1, gl.v1});
                if (bold) {
                    gl.sheet.quads.add(new float[]{gx + scale, gy, gx + scale + gl.w * scale, gy + gl.h * scale, gl.u0, gl.v0, gl.u1, gl.v1});
                }
            }
            pen += gl.advance + (bold ? 1 : 0);
        }
        Matrix4f m = g.pose().last().pose();
        for (Sheet sh : SHEETS) {
            if (sh.quads.isEmpty()) {
                continue;
            }
            RenderSystem.setShaderTexture(0, sh.loc);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (float[] q : sh.quads) {
                b.addVertex(m, q[0], q[1], 0f).setUv(q[4], q[5]).setColor(argb);
                b.addVertex(m, q[0], q[3], 0f).setUv(q[4], q[7]).setColor(argb);
                b.addVertex(m, q[2], q[3], 0f).setUv(q[6], q[7]).setColor(argb);
                b.addVertex(m, q[2], q[1], 0f).setUv(q[6], q[5]).setColor(argb);
            }
            sh.quads.clear();
            BufferUploader.drawWithShader(b.buildOrThrow());
            RenderSystem.disableBlend();
        }
        return pen * scale;
    }

    private static boolean load() {
        if (glyphs != null) {
            return true;
        }
        if (failed) {
            return false;
        }
        Map<Integer, Glyph> map = new HashMap<>();
        try {
            Glyph space = new Glyph();
            space.advance = SPACE_ADVANCE;
            map.put((int) ' ', space);
            String json = new String(vanilla("font/include/default.json"), StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            for (JsonElement el : root.getAsJsonArray("providers")) {
                JsonObject p = el.getAsJsonObject();
                if ("bitmap".equals(p.get("type").getAsString())) {
                    sheet(p, map);
                }
            }
            glyphs = map;
            return true;
        } catch (Exception e) {
            failed = true;
            LullvaneClient.LOG.warn("Lullvane: no early pixel font, start-up text stays hidden until the game's font loads", e);
            return false;
        }
    }

    private static void sheet(JsonObject p, Map<Integer, Glyph> map) throws IOException {
        String file = p.get("file").getAsString();
        String path = "textures/" + (file.indexOf(':') >= 0 ? file.substring(file.indexOf(':') + 1) : file);
        int height = p.has("height") ? p.get("height").getAsInt() : 8;
        int ascent = p.get("ascent").getAsInt();
        JsonArray rows = p.getAsJsonArray("chars");
        NativeImage img = LvTex.decode(vanilla(path), path);
        int texW = img.getWidth();
        int texH = img.getHeight();
        int cols = rows.get(0).getAsString().codePointCount(0, rows.get(0).getAsString().length());
        int cellW = texW / cols;
        int cellH = texH / rows.size();
        float scale = height / (float) cellH;
        Sheet sh = new Sheet();
        boolean used = false;
        for (int j = 0; j < rows.size(); j++) {
            int[] cps = rows.get(j).getAsString().codePoints().toArray();
            for (int i = 0; i < cps.length && i < cols; i++) {
                int cp = cps[i];
                if (cp == 0 || map.containsKey(cp)) {
                    continue; // an empty cell, or an earlier sheet has the letter (the game's order: first wins)
                }
                int filled = 0;
                for (int x = cellW - 1; x >= 0 && filled == 0; x--) {
                    for (int y = 0; y < cellH; y++) {
                        if ((img.getPixelRGBA(i * cellW + x, j * cellH + y) >>> 24) != 0) {
                            filled = x + 1;
                            break;
                        }
                    }
                }
                Glyph gl = new Glyph();
                gl.sheet = sh;
                gl.u0 = i * cellW / (float) texW;
                gl.v0 = j * cellH / (float) texH;
                gl.u1 = (i * cellW + filled) / (float) texW;
                gl.v1 = (j + 1) * cellH / (float) texH;
                gl.w = filled * scale;
                gl.h = height;
                gl.top = 7 - ascent;
                gl.advance = (int) (0.5f + filled * scale) + 1;
                map.put(cp, gl);
                used = true;
            }
        }
        if (!used) {
            img.close();
            return;
        }
        sh.loc = LullvaneClient.id("lv/early_font_" + SHEETS.size());
        LvTex.upload(sh.loc, img, false); // frees the image
        SHEETS.add(sh);
    }

    /** A file of the game's own assets (minecraft namespace), read before the resource manager is loaded. */
    private static byte[] vanilla(String path) throws IOException {
        IoSupplier<InputStream> res = Minecraft.getInstance().getVanillaPackResources()
            .getResource(PackType.CLIENT_RESOURCES, ResourceLocation.withDefaultNamespace(path));
        if (res != null) {
            try (InputStream in = res.get()) {
                return in.readAllBytes();
            }
        }
        return LvTex.resourceBytes("/assets/minecraft/" + path);
    }
}
