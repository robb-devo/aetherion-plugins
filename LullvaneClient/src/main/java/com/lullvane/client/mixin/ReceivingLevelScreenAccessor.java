package com.lullvane.client.mixin;

import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ReceivingLevelScreen.class)
public interface ReceivingLevelScreenAccessor {
    @Accessor("reason")
    ReceivingLevelScreen.Reason lullvane$reason();
}
