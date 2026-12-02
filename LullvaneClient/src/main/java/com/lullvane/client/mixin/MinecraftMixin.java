package com.lullvane.client.mixin;

import com.lullvane.client.ui.LvScreen;
import com.lullvane.client.ui.LvScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

    /**
     * Without a world Minecraft draws every menu at 60 frames per second, which judders on a faster monitor. Our menus
     * animate by frame time, so they run at the player's own frame limit (and vsync) like the game does.
     */
    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
    private void lullvane$menuFramerate(CallbackInfoReturnable<Integer> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.level == null && mc.getOverlay() == null && mc.screen instanceof LvScreen) {
            cir.setReturnValue(mc.getWindow().getFramerateLimit());
        }
    }
}
