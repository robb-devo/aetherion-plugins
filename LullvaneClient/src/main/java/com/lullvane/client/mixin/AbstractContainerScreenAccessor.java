package com.lullvane.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a container window stands on the screen (GUI px), for {@link com.lullvane.client.LvHotspots}. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int lullvane$leftPos();

    @Accessor("topPos")
    int lullvane$topPos();
}
