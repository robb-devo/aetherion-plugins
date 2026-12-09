package com.lullvane.client.mixin;

import com.lullvane.client.ui.LvConnect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Minecraft's own buttons (Cancel, Disconnect) on the connecting screens and the disconnect screen, drawn as our plain button. */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void lullvane$plain(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        if (LvConnect.styles(Minecraft.getInstance().screen)) {
            LvConnect.button((AbstractWidget) (Object) this, g);
            ci.cancel();
        }
    }
}
