package com.lullvane.client;

import com.lullvane.client.render.LvPanorama;
import com.lullvane.client.render.LvSky;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Lullvane client: the network's own main menu (hub panorama, "Join Lullvane" with the live player count), loading
 * screen, connecting screens and a quick settings screen for graphics, shaders and display. Client only; it changes
 * nothing about how the game plays.
 */
public final class LullvaneClient implements ClientModInitializer {
    public static final String MOD_ID = "lullvane";
    public static final Logger LOG = LoggerFactory.getLogger("Lullvane");
    private static String version = "?";
    private static boolean loaded;

    @Override
    public void onInitializeClient() {
        version = FabricLoader.getInstance().getModContainer(MOD_ID)
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
        LvConfig.get();
        LvSky.init();
        LvWeather.init();
        // decode the hub panorama now, so the loading screen can show it as early as possible (not when it is switched
        // off: ready() loads it later if it is switched on)
        if (LvConfig.get().hubPanorama) {
            LvPanorama.preload();
        }
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!loaded && mc.isGameLoadFinished()) {
                loaded = true;
                afterGameLoad();
            }
            LvServer.tick();
            LvWeather.tick(mc);
            LvAutoShots.tick(mc);
        });
        LOG.info("Lullvane client {} ready", version);
    }

    /** Once per start, when the game has loaded (the CI walk-through runs it again for its modpack-update test). */
    public static void afterGameLoad() {
        LvConfig c = LvConfig.get();
        if (!c.complementarySetUp) {
            // Lullvane has not set Complementary up yet. The welcome screen does that, but it comes with the title
            // screen, which a launcher's quick play skips; and an install can lose Iris's settings. Complementary then
            // starts as the welcome screen preselects it, or as the profile picked there.
            LvProfile p = c.setupDone ? LvProfile.byId(c.profile) : LvProfile.recommended();
            LvShaders.firstStart(p == null ? null : p.shader);
        }
        // a modpack update may have brought a new Complementary (also for players who never saw the welcome screen)
        LvShaders.followUpdate();
    }

    public static String version() {
        return version;
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
