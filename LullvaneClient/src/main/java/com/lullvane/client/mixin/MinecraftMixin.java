package com.lullvane.client.mixin;

import com.lullvane.client.ui.LvScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every vanilla title screen that is about to be shown becomes the Lullvane main menu (or the welcome screen). */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen lullvane$swapTitle(Screen screen) {
        return LvScreens.swap(screen);
    }

    /** setScreen(null) without a world creates its own title screen. */
    @ModifyVariable(method = "setScreen", at = @At("STORE"), argsOnly = true)
    private Screen lullvane$swapCreatedTitle(Screen screen) {
        return LvScreens.swap(screen);
    }
}
