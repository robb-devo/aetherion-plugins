package com.lullvane.client.mixin;

import com.lullvane.client.render.LvPanorama;
import com.lullvane.client.ui.LvBackdrop;
import com.lullvane.client.ui.LvConnect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The hub behind every menu, and the Lullvane style for the connecting screens. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void lullvane$panorama(GuiGraphics g, float partial, CallbackInfo ci) {
        if (LvPanorama.enabled()) {
            LvBackdrop.hub(g, 1f);
            ci.cancel();
        }
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void lullvane$background(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        if (LvConnect.handles(self)) {
            LvConnect.render(self, g, partial);
            ci.cancel();
        }
    }
}
