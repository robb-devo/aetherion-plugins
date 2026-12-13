package com.lullvane.client.compat;

import com.lullvane.client.LullvaneClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** The "Mods" button of the main menu, when Mod Menu is installed (it is in the Lullvane modpack). */
public final class ModMenuBridge {
    private static Boolean available;

    private ModMenuBridge() {
    }

    public static boolean available() {
        if (available == null) {
            available = FabricLoader.getInstance().isModLoaded("modmenu");
        }
        return available;
    }

    public static void openMods(Screen parent) {
        if (!available()) {
            return;
        }
        try {
            Minecraft.getInstance().setScreen(Direct.modsScreen(parent));
        } catch (Throwable e) {
            LullvaneClient.LOG.warn("Could not open the Mod Menu list", e);
        }
    }

    /** Only loaded when Mod Menu is present. */
    private static final class Direct {
        static Screen modsScreen(Screen parent) {
            return com.terraformersmc.modmenu.api.ModMenuApi.createModsScreen(parent);
        }
    }
}
