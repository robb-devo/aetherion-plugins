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
 * AetherionLight with the matching profile of its own), nothing else; everything stays adjustable afterwards.
 */
public enum LvProfile {
    MAX_FPS("maxfps", 6, 5, GraphicsStatus.FAST, CloudStatus.OFF, false, false, 0.75, null),
    PERFORMANCE("performance", 8, 6, GraphicsStatus.FAST, CloudStatus.FAST, true, true, 1.0, LvShaders.AlProfile.PERF),
    BALANCED("balanced", 12, 8, GraphicsStatus.FANCY, CloudStatus.FANCY, true, true, 1.0, LvShaders.AlProfile.BALANCED),
    CINEMATIC("cinematic", 16, 10, GraphicsStatus.FANCY, CloudStatus.FANCY, true, true, 1.25, LvShaders.AlProfile.CINEMATIC);

    public final String id;
    public final int viewDistance;
    public final int simulationDistance;
    public final GraphicsStatus graphics;
    public final CloudStatus clouds;
    public final boolean entityShadows;
    public final boolean smoothLighting;
    public final double entityDistance;
    /** AetherionLight's profile, or null for shaders off. */
    @Nullable
    public final LvShaders.AlProfile shader;

    LvProfile(String id, int viewDistance, int simulationDistance, GraphicsStatus graphics, CloudStatus clouds,
              boolean entityShadows, boolean smoothLighting, double entityDistance, @Nullable LvShaders.AlProfile shader) {
        this.id = id;
        this.viewDistance = viewDistance;
        this.simulationDistance = simulationDistance;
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
        s.add(shader == null || !shaderAvailable() ? L.t("profile.spec.shader.off") : L.f("profile.spec.shader.al", LvShaders.alProfileName(shader)));
        s.add(switch (clouds) {
            case OFF -> L.t("profile.spec.clouds.off");
            case FAST -> L.t("profile.spec.clouds.fast");
            case FANCY -> L.t("profile.spec.clouds.fancy");
        });
        s.add(L.t(entityShadows ? "profile.spec.shadows.on" : "profile.spec.shadows.off"));
        return s;
    }

    private static boolean shaderAvailable() {
        return LvShaders.irisLoaded() && LvShaders.packFile(LvShaders.Pack.AETHERION) != null;
    }

    /** Applies the profile (options are saved, shaders reloaded). Render thread. */
    public void apply() {
        Minecraft mc = Minecraft.getInstance();
        Options o = mc.options;
        o.renderDistance().set(viewDistance);
        o.simulationDistance().set(simulationDistance);
        if (o.graphicsMode().get() != graphics) {
            o.graphicsMode().set(graphics);
        }
        o.cloudStatus().set(clouds);
        o.entityShadows().set(entityShadows);
        if (o.ambientOcclusion().get() != smoothLighting) {
            o.ambientOcclusion().set(smoothLighting);
            if (mc.levelRenderer != null) {
                mc.levelRenderer.allChanged();
            }
        }
        o.entityDistanceScaling().set(entityDistance);
        o.save();
        if (LvShaders.irisLoaded()) {
            if (shader == null) {
                if (LvShaders.enabled()) {
                    LvShaders.apply(LvShaders.Pack.OFF, null);
                }
            } else if (shaderAvailable()) {
                LvShaders.apply(LvShaders.Pack.AETHERION, shader);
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
            || o.entityShadows().get() != entityShadows) {
            return false;
        }
        if (LvShaders.irisLoaded() && shaderAvailable()) {
            boolean shaderOn = LvShaders.current() == LvShaders.Pack.AETHERION;
            return shaderOn == (shader != null);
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
            recommended = guess(GlUtil.getRenderer());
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
        // newer integrated graphics and Apple chips manage AetherionLight's light profile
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
        if (r.matches(".*\\brtx\\b.*") || r.matches(".*\\brx\\s?(6[6-9]|7[0-9]|9[0-9])\\d\\d.*") || r.matches(".*\\barc\\s?(a7|b5|b7).*")) {
            return BALANCED;
        }
        return PERFORMANCE;
    }
}
