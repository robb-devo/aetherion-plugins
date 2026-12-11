package com.lullvane.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lullvane.client.ui.LvConnect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "Loading terrain" (joining, switching servers or worlds) in the Lullvane style; portal transitions stay vanilla. */
@Mixin(ReceivingLevelScreen.class)
public abstract class ReceivingLevelScreenMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void lullvane$background(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        if (LvConnect.handles(self)) {
            LvConnect.render(self, g, partial);
            ci.cancel();
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void lullvane$status(GuiGraphics g, Font font, Component text, int x, int y, int color, Operation<Void> original) {
        if (!LvConnect.handles((Screen) (Object) this)) {
            original.call(g, font, text, x, y, color);
        }
    }
}
