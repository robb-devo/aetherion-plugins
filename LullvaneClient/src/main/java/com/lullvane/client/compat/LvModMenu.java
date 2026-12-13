package com.lullvane.client.compat;

import com.lullvane.client.ui.LvSettingsScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Mod Menu entry point: the gear next to "Lullvane" in the mod list opens the Lullvane settings. */
public final class LvModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return LvSettingsScreen::new;
    }
}
