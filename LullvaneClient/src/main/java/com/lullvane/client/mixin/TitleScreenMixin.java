package com.lullvane.client.mixin;

import com.lullvane.client.render.LvPanorama;
import com.lullvane.client.ui.LvBackdrop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The vanilla title screen (when the Lullvane menu is turned off) still shows the hub, with its own fade. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Shadow
    private float panoramaFade;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void lullvane$panorama(GuiGraphics g, float partial, CallbackInfo ci) {
        if (LvPanorama.enabled()) {
            LvBackdrop.hub(g, this.panoramaFade);
            ci.cancel();
        }
    }
}
