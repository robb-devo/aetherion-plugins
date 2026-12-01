package com.lullvane.client.ui;

import com.lullvane.client.LvConfig;
import com.lullvane.client.mixin.TitleScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/** Decides which screen replaces Minecraft's title screen. */
public final class LvScreens {
    private LvScreens() {
    }

    public static Screen swap(Screen screen) {
        if (screen == null || screen.getClass() != TitleScreen.class) {
            return screen;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isDemo()) {
            return screen;
        }
        LvConfig c = LvConfig.get();
        boolean fading = ((TitleScreenAccessor) screen).lullvane$fading();
        if (!c.setupDone) {
            return new LvWelcomeScreen(fading);
        }
        return c.titleScreen ? new LvTitleScreen(fading) : screen;
    }
}
