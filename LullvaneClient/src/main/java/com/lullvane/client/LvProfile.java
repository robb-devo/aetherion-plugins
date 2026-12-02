package com.lullvane.client;

import com.mojang.blaze3d.platform.GlUtil;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The four graphics profiles of the Lullvane settings. Each sets a handful of Minecraft options and the shader (off, or
 * Complementary Reimagined in the matching quality level), nothing else; everything stays adjustable afterwards.
 */
public enum LvProfile {
    MAX_FPS("maxfps", 6, GraphicsStatus.FAST, CloudStatus.OFF, false, false, 0.75, null),
    PERFORMANCE("performance", 8, GraphicsStatus.FAST, CloudStatus.FAST, true, true, 1.0, LvShaders.Quality.LIGHT),
    BALANCED("balanced", 12, GraphicsStatus.FANCY, CloudStatus.FANCY, true, true, 1.0, LvShaders.Quality.BALANCED),
    CINEMATIC("cinematic", 16, GraphicsStatus.FANCY, CloudStatus.FANCY, true, true, 1.25, LvShaders.Quality.CINEMATIC);

    public final String id;
    public final int viewDistance;
    public final GraphicsStatus graphics;
    public final CloudStatus clouds;
    public final boolean entityShadows;
    public final boolean smoothLighting;
    public final double entityDistance;
    /** Complementary's quality level, or null for shaders off. */
    @Nullable
    public final LvShaders.Quality shader;

    LvProfile(String id, int viewDistance, GraphicsStatus graphics, CloudStatus clouds,
              boolean entityShadows, boolean smoothLighting, double entityDistance, @Nullable LvShaders.Quality shader) {
        this.id = id;
        this.viewDistance = viewDistance;
        this.graphics = graphics;
        this.clouds = clouds;
        this.entityShadows = entityShadows;
        this.smoothLighting = smoothLighting;
        this.entityDistance = entityDistance;
        this.shader = shader;
    }

    public String displayName() {
        return L.t("profile." + id + ".name");
    }

    public String description() {
        return L.t("profile." + id + ".desc");
    }

    /** What the card lists under the description. */
    public List<String> specs() {
        List<String> s = new ArrayList<>();
        s.add(L.f("profile.spec.view", viewDistance));
        if (shader == null || !LvShaders.irisLoaded()) {
            s.add(L.t("profile.spec.shader.off"));
        } else if (shaderAvailable()) {
            s.add(L.f("profile.spec.shader.cr", LvShaders.qualityName(shader)));
        } else {
            // Complementary was removed from the shaderpacks folder: apply() leaves whatever shader runs alone
            s.add(L.t("profile.spec.shader.keep"));
        }
        s.add(switch (clouds) {
            case OFF -> L.t("profile.spec.clouds.off");
            case FAST -> L.t("profile.spec.clouds.fast");
            case FANCY -> L.t("profile.spec.clouds.fancy");
        });
        s.add(L.t(entityShadows ? "profile.spec.shadows.on" : "profile.spec.shadows.off"));
        return s;
    }

    private static boolean shaderAvailable() {
        return LvShaders.irisLoaded() && LvShaders.packFile(LvShaders.Pack.COMPLEMENTARY) != null;
    }

    /**
     * Applies the profile (options are saved, shaders reloaded). Render thread. Simulation distance is left alone: it
     * does nothing on the network and in singleplayer it decides how far farms and mobs keep running, which is not a
     * graphics choice.
     */
    public void apply() {
        Minecraft mc = Minecraft.getInstance();
        Options o = mc.options;
        o.renderDistance().set(viewDistance);
        boolean graphicsChanged = o.graphicsMode().get() != graphics;
        if (graphicsChanged) {
            o.graphicsMode().set(graphics);
        }
        o.cloudStatus().set(clouds);
        o.entityShadows().set(entityShadows);
        if (o.ambientOcclusion().get() != smoothLighting) {
            // its own callback rebuilds the chunks, with the new graphics mode already set
            o.ambientOcclusion().set(smoothLighting);
        } else if (graphicsChanged && mc.levelRenderer != null) {
            // set() does not rebuild chunks for Fast/Fancy (vanilla's button does it itself), so leaves would keep the
            // old look in chunks already built
            mc.levelRenderer.allChanged();
        }
        o.entityDistanceScaling().set(entityDistance);
        o.save();
        if (LvShaders.irisLoaded()) {
            if (shader == null) {
                if (LvShaders.enabled()) {
                    LvShaders.apply(LvShaders.Pack.OFF, null);
                }
            } else if (shaderAvailable()) {
                LvShaders.apply(LvShaders.Pack.COMPLEMENTARY, shader);
            }
        }
        LvConfig c = LvConfig.get();
        c.profile = id;
        c.save();
    }

    /** True when the current options are what this profile sets. */
    public boolean isActive() {
        LvConfig c = LvConfig.get();
        if (!id.equals(c.profile)) {
            return false;
        }
        Options o = Minecraft.getInstance().options;
        if (o.renderDistance().get() != viewDistance || o.graphicsMode().get() != graphics || o.cloudStatus().get() != clouds
            || o.entityShadows().get() != entityShadows || o.ambientOcclusion().get() != smoothLighting
            || Math.abs(o.entityDistanceScaling().get() - entityDistance) > 1e-6) {
            return false;
        }
        if (LvShaders.irisLoaded()) {
            // the same rules as apply(): "shaders off" means no pack at all, not just "not Complementary", and
            // Complementary counts only in this profile's quality (not after a change in the Shaders tab)
            if (shader == null) {
                return !LvShaders.enabled();
            }
            if (shaderAvailable()) {
                return LvShaders.current() == LvShaders.Pack.COMPLEMENTARY && LvShaders.currentQuality() == shader;
            }
        }
        return true;
    }

    @Nullable
    public static LvProfile active() {
        for (LvProfile p : values()) {
            if (p.isActive()) {
                return p;
            }
        }
        return null;
    }

    public static LvProfile byId(String id) {
        for (LvProfile p : values()) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    private static LvProfile recommended;

    /**
     * A rough guess from the graphics card's name: integrated graphics get Max FPS or Performance, current gaming cards
     * Balanced. Cinematic is never the default; it is there for people who want it.
     */
    public static LvProfile recommended() {
        if (recommended == null) {
            LvProfile ci = LvAutoShots.recommendation();
            recommended = ci != null ? ci : guess(GlUtil.getRenderer());
        }
        return recommended;
    }

    static LvProfile guess(String renderer) {
        String r = renderer == null ? "" : renderer.toLowerCase(Locale.ROOT);
        if (r.isEmpty()) {
            return PERFORMANCE;
        }
        // software rendering
        if (r.contains("llvmpipe") || r.contains("softpipe") || r.contains("swiftshader") || r.contains("microsoft basic")) {
            return MAX_FPS;
        }
        // newer integrated graphics and Apple chips manage Complementary's light quality
        if (r.contains("iris") || r.contains("xe graphics") || r.contains("radeon(tm) graphics") || r.contains("radeon graphics")
            || r.contains("vega 8") || r.contains("vega 6") || r.contains("vega 3") || r.contains("apple m")) {
            return PERFORMANCE;
        }
        // older Intel HD / UHD graphics
        if (r.contains("intel(r) hd") || r.contains("intel hd") || r.contains("uhd graphics")
            || (r.contains("mesa intel") && !r.contains("arc"))) {
            return MAX_FPS;
        }
        // current gaming cards
        if (r.matches(".*\\brtx\\b.*") || r.matches(".*\\brx\\s?(6[6-9]|7[0-9]|9[0-9])\\d\\d.*") || r.matches(".*\\barc(\\(tm\\))?\\s*(a7|b5|b7)\\d\\d.*")) {
            return BALANCED;
        }
        return PERFORMANCE;
    }
}
