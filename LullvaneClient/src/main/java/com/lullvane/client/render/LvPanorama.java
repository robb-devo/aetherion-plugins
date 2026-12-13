package com.lullvane.client.render;

import com.lullvane.client.LullvaneClient;
import com.lullvane.client.LvConfig;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.renderer.CubeMap;
import net.minecraft.client.renderer.texture.TextureManager;

import java.util.concurrent.CompletableFuture;

/**
 * The Lullvane hub as the menu panorama: six 1536 px faces rendered on a copy of the hub (tools/panorama), decoded from
 * the jar in the background and drawn with Minecraft's own cube map renderer, slightly looking up so the moon gate and
 * the sky fill the screen.
 */
public final class LvPanorama {
    private static final int FACES = 6;
    /** Degrees; negative looks up. */
    private static final float PITCH = -9f;
    /** Degrees per second at the default panorama speed (Minecraft turns 2). */
    private static final float SPIN_PER_SECOND = 1.5f;
    private static final CubeMap CUBE = new CubeMap(LullvaneClient.id("panorama/hub"));

    private static volatile CompletableFuture<NativeImage[]> decoding;
    private static boolean uploaded;
    private static boolean failed;
    private static long readyAt = -1L;
    private static float spin;
    private static long lastFrame = -1L;

    private LvPanorama() {
    }

    /** Starts decoding the faces on a background thread. Safe on any thread, cheap to call again. */
    public static void preload() {
        if (decoding != null) {
            return;
        }
        synchronized (LvPanorama.class) {
            if (decoding != null) {
                return;
            }
            CompletableFuture<NativeImage[]> f = new CompletableFuture<>();
            decoding = f;
            Thread t = new Thread(() -> {
                NativeImage[] faces = new NativeImage[FACES];
                try {
                    for (int i = 0; i < FACES; i++) {
                        faces[i] = LvTex.readImage("/assets/lullvane/panorama/hub_" + i + ".jpg");
                    }
                    f.complete(faces);
                } catch (Throwable e) {
                    for (NativeImage img : faces) {
                        if (img != null) {
                            img.close();
                        }
                    }
                    f.completeExceptionally(e);
                }
            }, "Lullvane panorama");
            t.setDaemon(true);
            t.start();
        }
    }

    /** True once the faces are on the GPU; uploads them the first time they are decoded. Render thread. */
    public static boolean ready() {
        if (uploaded) {
            return true;
        }
        if (failed) {
            return false;
        }
        preload();
        CompletableFuture<NativeImage[]> f = decoding;
        if (!f.isDone()) {
            return false;
        }
        try {
            NativeImage[] faces = f.join();
            for (int i = 0; i < FACES; i++) {
                LvTex.upload(LullvaneClient.id("panorama/hub_" + i + ".png"), faces[i], true, true);
            }
            uploaded = true;
            readyAt = Util.getMillis();
        } catch (Throwable e) {
            failed = true;
            LullvaneClient.LOG.error("Could not load the hub panorama", e);
        }
        return uploaded;
    }

    /**
     * Frees the faces, decoded or on the GPU, when the hub is switched off (about 54 MiB decoded, more on the GPU);
     * ready() loads them again if it is switched back on. Render thread.
     */
    public static void discard() {
        CompletableFuture<NativeImage[]> f;
        synchronized (LvPanorama.class) {
            f = decoding;
            decoding = null;
        }
        if (uploaded) {
            TextureManager tm = Minecraft.getInstance().getTextureManager();
            for (int i = 0; i < FACES; i++) {
                tm.release(LullvaneClient.id("panorama/hub_" + i + ".png"));
            }
            uploaded = false;
            readyAt = -1L;
        } else if (f != null) {
            // decoded but never uploaded: close them now, or as soon as the decoder is done
            f.thenAccept(faces -> {
                for (NativeImage img : faces) {
                    if (img != null) {
                        img.close();
                    }
                }
            });
        }
    }

    /** Whether menus should show the hub instead of Minecraft's panorama. */
    public static boolean enabled() {
        return LvConfig.get().hubPanorama && !failed;
    }

    /**
     * Draws the hub over the whole window. Returns false (and draws nothing) while it is still loading, so the caller
     * can draw something else.
     */
    public static boolean render(GuiGraphics g, float alpha) {
        if (!ready()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        // still on Minecraft's first-start accessibility screen, like vanilla, and on the loading screen before it: both
        // come before anyone could turn the panorama speed down. The overlay check keeps a start whose loading failed
        // twice (vanilla then opens the menu without ever finishing the load) from leaving the hub still for good.
        boolean still = mc.screen instanceof AccessibilityOnboardingScreen
            || (mc.options.onboardAccessibility && !mc.isGameLoadFinished() && mc.getOverlay() != null);
        if (lastFrame >= 0L && !still) {
            float dt = Math.min(100L, Math.max(0L, now - lastFrame)) / 1000f;
            double speed = mc.options.panoramaSpeed().get();
            spin = (float) ((spin + dt * SPIN_PER_SECOND * speed) % 360.0);
        }
        lastFrame = now;
        float fade = Math.min(1f, (now - readyAt) / 700f);
        g.flush();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        CUBE.render(mc, PITCH, -spin, Math.max(0f, Math.min(1f, alpha * fade)));
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        return true;
    }

    /** How far the panorama has faded in after loading, 0 to 1 (0 while loading). */
    public static float loadedFade() {
        return uploaded ? Math.min(1f, (Util.getMillis() - readyAt) / 700f) : 0f;
    }
}
