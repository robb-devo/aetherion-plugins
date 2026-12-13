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
        return wordmarkW > 0 ? (float) wordmarkH / wordmarkW : 371f / 2048f;
    }

    /** The LULLVANE wordmark resampled to exactly {@code width} pixels, so it is drawn 1:1. */
    public static ResourceLocation wordmark(int width) {
        width = Math.max(16, Math.min(width, 2048));
        ResourceLocation loc = WORDMARKS.get(width);
        if (loc != null) {
            return loc;
        }
        if (!loadWordmarkSource()) {
            return null;
        }
        int h = Math.max(1, Math.round(width * (float) wordmarkH / wordmarkW));
        int[] px = width >= wordmarkW ? wordmarkSrc : LvTex.resample(wordmarkSrc, wordmarkW, wordmarkH, width, h);
        int w = width >= wordmarkW ? wordmarkW : width;
        h = width >= wordmarkW ? wordmarkH : h;
        loc = LullvaneClient.id("lv/wordmark_" + width);
        LvTex.upload(loc, LvTex.image(px, w, h), true);
        WORDMARKS.put(width, loc);
        while (WORDMARKS.size() > 4) {
            Map.Entry<Integer, ResourceLocation> eldest = WORDMARKS.entrySet().iterator().next();
            WORDMARKS.remove(eldest.getKey());
            LvTex.release(eldest.getValue());
        }
        return loc;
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
