package com.lullvane.client.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Screen.class)
public interface ScreenAccessor {
    /** Minecraft's one shared panorama, which every vanilla menu draws behind itself. */
    @Accessor("PANORAMA")
    static PanoramaRenderer lullvane$panorama() {
        throw new AssertionError();
    }
}
