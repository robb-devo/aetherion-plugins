package com.lullvane.client.render;

import com.lullvane.client.mixin.NativeImageInvoker;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/**
 * Images straight from the mod jar (not through Minecraft's resource system, which is still loading while the loading
 * screen is up), JPEG included, and textures that are uploaded once.
 */
public final class LvTex {
    private LvTex() {
    }

    public static byte[] resourceBytes(String path) throws IOException {
        try (InputStream in = LvTex.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new FileNotFoundException(path);
            }
            return in.readAllBytes();
        }
    }

    /** A PNG or JPEG from the jar as an RGBA image. Safe on any thread. */
    public static NativeImage readImage(String path) throws IOException {
        return decode(resourceBytes(path), path);
    }

    /** A PNG or JPEG file's bytes as an RGBA image; {@code name} only names it in errors. Safe on any thread. */
    public static NativeImage decode(byte[] bytes, String name) throws IOException {
        String path = name;
        ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
        try {
            buf.put(bytes).flip();
            try (MemoryStack st = MemoryStack.stackPush()) {
                IntBuffer w = st.mallocInt(1);
                IntBuffer h = st.mallocInt(1);
                IntBuffer c = st.mallocInt(1);
                ByteBuffer px = STBImage.stbi_load_from_memory(buf, w, h, c, 4);
                if (px == null) {
                    throw new IOException("Could not decode " + path + ": " + STBImage.stbi_failure_reason());
                }
                // the image owns the STB buffer and frees it with stbi_image_free, like NativeImage.read does
                return NativeImageInvoker.lullvane$create(NativeImage.Format.RGBA, w.get(0), h.get(0), true, MemoryUtil.memAddress(px));
            }
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    /**
     * A texture uploaded once from an image; the image is freed after the upload. With {@code mipmap} the smaller levels
     * are generated on the GPU, so art drawn much smaller than its file (icons, the round mask, the panorama on a small
     * window) stays smooth instead of shimmering. Render thread only.
     */
    public static final class Gpu extends AbstractTexture {
        public final int width;
        public final int height;

        public Gpu(NativeImage img, boolean smooth, boolean mipmap) {
            RenderSystem.assertOnRenderThreadOrInit();
            this.width = img.getWidth();
            this.height = img.getHeight();
            int levels = mipmap ? Math.min(6, 31 - Integer.numberOfLeadingZeros(Math.max(1, Math.min(this.width, this.height)))) : 0;
            TextureUtil.prepareImage(this.getId(), levels, this.width, this.height);
            img.upload(0, 0, 0, 0, 0, this.width, this.height, smooth, true, levels > 0, true);
            if (levels > 0) {
                GlStateManager._bindTexture(this.getId());
                GL30C.glGenerateMipmap(GL11C.GL_TEXTURE_2D);
            }
            this.blur = smooth;
            this.mipmap = levels > 0;
        }

        @Override
        public void load(ResourceManager resourceManager) {
            // uploaded in the constructor; nothing to (re)load on resource reloads
        }
    }

    public static Gpu upload(ResourceLocation loc, NativeImage img, boolean smooth) {
        return upload(loc, img, smooth, false);
    }

    public static Gpu upload(ResourceLocation loc, NativeImage img, boolean smooth, boolean mipmap) {
        Gpu tex = new Gpu(img, smooth, mipmap);
        Minecraft.getInstance().getTextureManager().register(loc, tex);
        return tex;
    }

    public static void release(ResourceLocation loc) {
        Minecraft.getInstance().getTextureManager().release(loc);
    }

    /**
     * Area-average resample of ABGR pixels (as NativeImage stores them) with premultiplied alpha, for downscaling art to
     * exactly the size it is drawn at: sharp, and no dark fringes around transparent edges.
     */
    public static int[] resample(int[] src, int sw, int sh, int dw, int dh) {
        float[] tmp = new float[dw * sh * 4];
        float fx = (float) sw / dw;
        for (int y = 0; y < sh; y++) {
            int row = y * sw;
            for (int x = 0; x < dw; x++) {
                float x0 = x * fx;
                float x1 = x0 + fx;
                float a = 0, r = 0, g = 0, b = 0, wsum = 0;
                for (int sx = (int) x0; sx < Math.min(sw, (int) Math.ceil(x1)); sx++) {
                    float w = Math.min(x1, sx + 1) - Math.max(x0, sx);
                    if (w <= 0) {
                        continue;
                    }
                    int p = src[row + sx];
                    float pa = (p >>> 24) / 255f;
                    a += pa * w;
                    r += (p & 0xFF) / 255f * pa * w;
                    g += ((p >> 8) & 0xFF) / 255f * pa * w;
                    b += ((p >> 16) & 0xFF) / 255f * pa * w;
                    wsum += w;
                }
                int o = (y * dw + x) * 4;
                if (wsum > 0) {
                    tmp[o] = a / wsum;
                    tmp[o + 1] = r / wsum;
                    tmp[o + 2] = g / wsum;
                    tmp[o + 3] = b / wsum;
                }
            }
        }
        int[] out = new int[dw * dh];
        float fy = (float) sh / dh;
        for (int x = 0; x < dw; x++) {
            for (int y = 0; y < dh; y++) {
                float y0 = y * fy;
                float y1 = y0 + fy;
                float a = 0, r = 0, g = 0, b = 0, wsum = 0;
                for (int sy = (int) y0; sy < Math.min(sh, (int) Math.ceil(y1)); sy++) {
                    float w = Math.min(y1, sy + 1) - Math.max(y0, sy);
                    if (w <= 0) {
                        continue;
                    }
                    int o = (sy * dw + x) * 4;
                    a += tmp[o] * w;
                    r += tmp[o + 1] * w;
                    g += tmp[o + 2] * w;
                    b += tmp[o + 3] * w;
                    wsum += w;
                }
                if (wsum <= 0) {
                    continue;
                }
                a /= wsum;
                int ia = Math.round(a * 255f);
                int ir = 0, ig = 0, ib = 0;
                if (a > 0.0001f) {
                    ir = Math.min(255, Math.round(r / wsum / a * 255f));
                    ig = Math.min(255, Math.round(g / wsum / a * 255f));
                    ib = Math.min(255, Math.round(b / wsum / a * 255f));
                }
                out[y * dw + x] = (ia << 24) | (ib << 16) | (ig << 8) | ir;
            }
        }
        return out;
    }

    /** An RGBA image from ABGR pixels. */
    public static NativeImage image(int[] abgr, int w, int h) {
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setPixelRGBA(x, y, abgr[y * w + x]);
            }
        }
        return img;
    }
}
