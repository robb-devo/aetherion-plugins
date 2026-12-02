package com.lullvane.client.mixin;

import com.lullvane.client.LvWeather;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While Lullvane's weather is on, every biome falls as it asks, for the client's rendering only (the render thread: rain
 * and snow drawing, rain sounds, Iris's biome_precipitation). Mist counts as dry, which is what makes Complementary draw
 * its dense fog instead of rain. A singleplayer world's server runs on its own thread and is never touched.
 */
@Mixin(Biome.class)
public abstract class BiomePrecipitationMixin {
    @Inject(method = "getPrecipitationAt", at = @At("HEAD"), cancellable = true)
    private void lullvane$weather(BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        Biome.Precipitation p = LvWeather.precipitation();
        if (p != null && RenderSystem.isOnRenderThread()) {
            cir.setReturnValue(p);
        }
    }
}
