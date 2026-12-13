package com.lullvane.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lullvane.client.ui.LvConnect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The status line is drawn by {@link LvConnect} in the Lullvane style; Minecraft's own copy is skipped. */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void lullvane$status(GuiGraphics g, Font font, Component text, int x, int y, int color, Operation<Void> original) {
        if (!LvConnect.handles((Screen) (Object) this)) {
            original.call(g, font, text, x, y, color);
        }
    }
}
