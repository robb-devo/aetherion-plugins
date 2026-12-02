package com.lullvane.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lullvane.client.LullvaneClient;
import com.lullvane.client.LvWeather;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Lullvane's own sky bodies: the ringed giant, the ember moon and the pale moon that our own shader used to paint, now as
 * textures in the overworld sky. They are drawn inside the game's sky pass, after the sunrise glow and before the sun, so
 * Iris hands them to the shader pack's textured-sky program (Complementary keeps those as "custom sky": a little darker and
 * fading toward the horizon) and without a shader they sit in the plain sky. They drift slowly around the zenith over a
 * day, glow at night, stay faint by day and fade with rain and mist.
 *
 * <p>What is drawn comes from {@code assets/lullvane/sky/bodies.json} and its textures, which the mod ships and the
 * server's resource pack may replace. The server can also hide them (LvWeather's planets value), e.g. in boss worlds.
 */
public final class LvSky {
    private static final ResourceLocation CONFIG = LullvaneClient.id("sky/bodies.json");
    private static final float DISTANCE = 100f;

    private record Body(ResourceLocation texture, float dx, float dy, float dz, float half, float day, float night) {
    }

    private static List<Body> bodies = List.of();
    private static float drift;

    private LvSky() {
    }

    public static void init() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return LullvaneClient.id("sky");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                load(manager);
            }
        });
    }

    private static void load(ResourceManager manager) {
        List<Body> list = new ArrayList<>();
        float d = 0f;
        Optional<Resource> res = manager.getResource(CONFIG);
        if (res.isPresent()) {
            try (Reader r = res.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                d = root.has("drift") ? root.get("drift").getAsFloat() : 0f;
                JsonArray arr = root.getAsJsonArray("bodies");
                for (JsonElement e : arr) {
                    JsonObject o = e.getAsJsonObject();
                    JsonArray dir = o.getAsJsonArray("dir");
                    float x = dir.get(0).getAsFloat(), y = dir.get(1).getAsFloat(), z = dir.get(2).getAsFloat();
                    float len = Mth.sqrt(x * x + y * y + z * z);
                    float radius = o.get("radius").getAsFloat();
                    float extent = o.has("extent") ? o.get("extent").getAsFloat() : 1f;
                    list.add(new Body(ResourceLocation.parse(o.get("texture").getAsString()), x / len, y / len, z / len,
                        DISTANCE * radius * extent,
                        o.has("day") ? o.get("day").getAsFloat() : 0.45f,
                        o.has("night") ? o.get("night").getAsFloat() : 1f));
                }
            } catch (Exception e) {
                LullvaneClient.LOG.warn("Lullvane sky: could not read {}", CONFIG, e);
                list.clear();
            }
        }
        bodies = List.copyOf(list);
        drift = d;
        LullvaneClient.LOG.info("Lullvane sky: {} bodies", bodies.size());
    }

    /** The turn around the zenith at this time of day (radians). */
    private static float driftAngle(ClientLevel level, float partialTick) {
        return level.getTimeOfDay(partialTick) * (float) (Math.PI * 2.0) * drift;
    }

    /**
     * Where body {@code i} is now (unit vector, x east, y up, z south), or null. For the CI screenshots, which turn the
     * camera toward it.
     */
    public static float[] direction(int i) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || i < 0 || i >= bodies.size()) {
            return null;
        }
        Body b = bodies.get(i);
        float a = driftAngle(mc.level, 1f);
        float c = Mth.cos(a), s = Mth.sin(a);
        return new float[] {c * b.dx - s * b.dz, b.dy, s * b.dx + c * b.dz};
    }

    public static int count() {
        return bodies.size();
    }

    /** Called from the sky pass (LevelRendererSkyMixin) with the camera's rotation; the camera sits at the origin. */
    public static void render(Matrix4f frustumMatrix, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        List<Body> list = bodies;
        float shown = LvWeather.planets();
        if (level == null || list.isEmpty() || shown <= 0.001f) {
            return;
        }
        float night = Mth.clamp(level.getStarBrightness(partialTick) * 2f, 0f, 1f);
        float a = driftAngle(level, partialTick);
        float c = Mth.cos(a), s = Mth.sin(a);
        Matrix4f m = new Matrix4f(frustumMatrix);

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        for (Body b : list) {
            float alpha = Mth.lerp(night, b.day, b.night) * shown;
            if (alpha <= 0.002f) {
                continue;
            }
            // centre and the two edge directions of the quad (t along the horizon, u "up" across it, as the old shader)
            float cx = c * b.dx - s * b.dz, cy = b.dy, cz = s * b.dx + c * b.dz;
            float tx = -cz, tz = cx; // cross(c, up)
            float tl = Mth.sqrt(tx * tx + tz * tz);
            if (tl < 1e-4f) {
                tx = 1f;
                tz = 0f;
                tl = 1f;
            }
            tx /= tl;
            tz /= tl;
            // u = cross(t, c)
            float ux = 0f * cz - tz * cy, uy = tz * cx - tx * cz, uz = tx * cy - 0f * cx;
            float h = b.half;
            float px = cx * DISTANCE, py = cy * DISTANCE, pz = cz * DISTANCE;
            int col = (Mth.clamp(Math.round(alpha * 255f), 0, 255) << 24) | 0xFFFFFF;
            RenderSystem.setShaderTexture(0, b.texture);
            BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buf.addVertex(m, px - tx * h + ux * h, py + uy * h, pz - tz * h + uz * h).setUv(0f, 0f).setColor(col);
            buf.addVertex(m, px - tx * h - ux * h, py - uy * h, pz - tz * h - uz * h).setUv(0f, 1f).setColor(col);
            buf.addVertex(m, px + tx * h - ux * h, py - uy * h, pz + tz * h - uz * h).setUv(1f, 1f).setColor(col);
            buf.addVertex(m, px + tx * h + ux * h, py + uy * h, pz + tz * h + uz * h).setUv(1f, 0f).setColor(col);
            BufferUploader.drawWithShader(buf.buildOrThrow());
        }
        RenderSystem.enableCull();
        // what the game set up for the sun and moon right before this
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
    }
}
