package com.lullvane.client.mixin;

import com.lullvane.client.render.LvSky;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lullvane's sky bodies, drawn in the overworld sky pass right before the sun: after the sky and the sunrise glow (so
 * they sit on the sky), before the sun, moon and stars. Iris is in its sunset phase there, so a shader pack gets them in
 * its textured-sky program as custom sky, not as the sun or the moon.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererSkyMixin {
    @Inject(method = "renderSky", at = @At(value = "FIELD", target = "Lcom/mojang/math/Axis;YP:Lcom/mojang/math/Axis;", ordinal = 0))
    private void lullvane$skyBodies(Matrix4f frustumMatrix, Matrix4f projectionMatrix, float partialTick, Camera camera,
                                    boolean isFoggy, Runnable skyFogSetup, CallbackInfo ci) {
        LvSky.render(frustumMatrix, partialTick);
    }
}
