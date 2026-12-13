package com.lullvane.client.render;

import com.lullvane.client.LullvaneClient;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** The UI art (drawn by tools/art/make_art.py), loaded from the jar on first use. Render thread only. */
public final class LvAssets {
    public static final int ICON_COUNT = 12;
    private static final Map<String, ResourceLocation> LOADED = new HashMap<>();
    private static final Map<String, Boolean> FAILED = new HashMap<>();
    private static int[] wordmarkSrc;
    private static int wordmarkW;
    private static int wordmarkH;
    private static final LinkedHashMap<Integer, ResourceLocation> WORDMARKS = new LinkedHashMap<>(8, 0.75f, true);

    public enum Icon { PLAY, PERSON, PEOPLE, SLIDERS, GEAR, CUBE, POWER, GLOBE, CHAT, HOME, CHECK, BACK }

    private LvAssets() {
    }

    /** lullvane:lv/round, glow, vignette or icons; null when the file could not be loaded. */
    public static ResourceLocation get(String name) {
        ResourceLocation loc = LOADED.get(name);
        if (loc != null || FAILED.containsKey(name)) {
            return loc;
        }
        try {
            NativeImage img = LvTex.readImage("/assets/lullvane/textures/gui/" + name + ".png");
            loc = LullvaneClient.id("lv/" + name);
            LvTex.upload(loc, img, true, true);
            LOADED.put(name, loc);
        } catch (Exception e) {
            LullvaneClient.LOG.error("Could not load UI texture {}", name, e);
            FAILED.put(name, true);
        }
        return loc;
    }

    public static float wordmarkAspect() {
        loadWordmarkSource();
        return wordmarkW > 0 ? (float) wordmarkH / wordmarkW : 20f / 109f;
    }

    /**
     * The LULLVANE wordmark: hand-set pixel art (AetherionItems/tools/gen_brand.py), so it is never resampled, only
     * drawn at whole multiples of its texels with nearest filtering ({@link #wordmarkScale}). {@code width} is kept
     * for the callers; there is one texture.
     */
    public static ResourceLocation wordmark(int width) {
        ResourceLocation loc = WORDMARKS.get(0);
        if (loc != null) {
            return loc;
        }
        if (!loadWordmarkSource()) {
            return null;
        }
        loc = LullvaneClient.id("lv/wordmark");
        LvTex.upload(loc, LvTex.image(wordmarkSrc, wordmarkW, wordmarkH), false);
        WORDMARKS.put(0, loc);
        return loc;
    }

    /** The largest whole number of physical pixels per texel at which the wordmark fits {@code width} (at least 1). */
    public static int wordmarkScale(int width) {
        loadWordmarkSource();
        return wordmarkW > 0 ? Math.max(1, width / wordmarkW) : 1;
    }

    public static int wordmarkWidth() {
        loadWordmarkSource();
        return wordmarkW;
    }

    public static int wordmarkHeight() {
        loadWordmarkSource();
        return wordmarkH;
    }

    private static boolean loadWordmarkSource() {
        if (wordmarkSrc != null) {
            return true;
        }
        if (FAILED.containsKey("wordmark")) {
            return false;
        }
        try (NativeImage img = LvTex.readImage("/assets/lullvane/textures/gui/wordmark.png")) {
            wordmarkW = img.getWidth();
            wordmarkH = img.getHeight();
            wordmarkSrc = img.getPixelsRGBA();
            return true;
        } catch (Exception e) {
            LullvaneClient.LOG.error("Could not load the wordmark", e);
            FAILED.put("wordmark", true);
            return false;
        }
    }
}
