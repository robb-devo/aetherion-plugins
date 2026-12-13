package com.lullvane.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** NativeImage's private constructor, so an image decoded by STB (JPEG included) can be wrapped without a copy. */
@Mixin(NativeImage.class)
public interface NativeImageInvoker {
    @Invoker("<init>")
    static NativeImage lullvane$create(NativeImage.Format format, int width, int height, boolean useStbFree, long pixels) {
        throw new AssertionError();
    }
}
