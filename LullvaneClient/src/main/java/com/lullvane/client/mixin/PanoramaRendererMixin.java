package com.lullvane.client.mixin;

import com.lullvane.client.render.LvPanorama;
import com.lullvane.client.ui.LvBackdrop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The hub instead of Minecraft's panorama, wherever a menu draws it: behind every menu, on the vanilla title screen
 * (with its fade) and on the accessibility screen of the very first start, which draws the panorama itself. A panorama
 * another mod brings with its own renderer stays as it is.
 */
@Mixin(PanoramaRenderer.class)
public abstract class PanoramaRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void lullvane$hub(GuiGraphics g, int width, int height, float fade, float partial, CallbackInfo ci) {
        if ((Object) this == ScreenAccessor.lullvane$panorama() && LvPanorama.enabled()) {
            LvBackdrop.hub(g, fade);
            ci.cancel();
        }
    }
}
