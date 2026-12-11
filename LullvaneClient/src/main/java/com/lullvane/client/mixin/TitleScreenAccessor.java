package com.lullvane.client.mixin;

import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TitleScreen.class)
public interface TitleScreenAccessor {
    /** True for the title screen shown right after the game loaded (it fades in). */
    @Accessor("fading")
    boolean lullvane$fading();
}
