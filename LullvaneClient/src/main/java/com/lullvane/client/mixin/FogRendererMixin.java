package com.lullvane.client.mixin;

import com.lullvane.client.LvWeather;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lullvane's mist without a shader pack: the game's own terrain fog closes in to about 24 blocks at full strength. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("TAIL"), require = 0)
    private static void lullvane$mist(Camera camera, FogRenderer.FogMode fogMode, float farPlaneDistance, boolean shouldCreateFog,
                                      float partialTick, CallbackInfo ci) {
        float m = LvWeather.vanillaMist();
        if (m <= 0f || fogMode != FogRenderer.FogMode.FOG_TERRAIN) {
            return;
        }
        float end = Mth.lerp(m, RenderSystem.getShaderFogEnd(), Math.min(24f, RenderSystem.getShaderFogEnd()));
        float start = Mth.lerp(m, RenderSystem.getShaderFogStart(), 0f);
        RenderSystem.setShaderFogStart(start);
        RenderSystem.setShaderFogEnd(end);
    }
}
