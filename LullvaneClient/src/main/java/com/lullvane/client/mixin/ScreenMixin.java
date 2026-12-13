package com.lullvane.client.mixin;

import com.lullvane.client.ui.LvConnect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Lullvane style for the connecting screens and the disconnect screen (the hub behind every menu comes from PanoramaRendererMixin). */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void lullvane$background(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        if (LvConnect.handles(self)) {
            LvConnect.render(self, g, partial);
            ci.cancel();
        } else if (LvConnect.disconnected(self)) {
            LvConnect.renderDisconnected(self, g);
            ci.cancel();
        }
    }
}
