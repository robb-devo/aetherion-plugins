package com.lullvane.client.mixin;

import com.lullvane.client.ui.LvConnect;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the network moves the player between servers: the message is drawn by {@link LvConnect} instead. */
@Mixin(ServerReconfigScreen.class)
public abstract class ServerReconfigScreenMixin {
    @Inject(method = "init", at = @At("TAIL"))
    private void lullvane$hideMessage(CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        if (LvConnect.handles(self)) {
            for (GuiEventListener l : self.children()) {
                if (l instanceof StringWidget w) {
                    w.visible = false;
                }
            }
        }
    }
}
