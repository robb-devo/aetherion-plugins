package com.lullvane.client.mixin;

import com.lullvane.client.LvWeather;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The client's world rains at least as much as Lullvane's weather asks (LvWeather); the server's own worlds never. */
@Mixin(Level.class)
public abstract class LevelRainMixin {
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
    private void lullvane$weather(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (((Level) (Object) this).isClientSide()) {
            float w = LvWeather.rainLevel();
            if (w > cir.getReturnValueF()) {
                cir.setReturnValue(w);
            }
        }
    }
}
