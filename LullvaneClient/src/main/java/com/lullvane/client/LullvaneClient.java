package com.lullvane.client;

import com.lullvane.client.render.LvPanorama;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Lullvane client: the network's own main menu (hub panorama, "Join Lullvane" with the live player count), loading
 * screen, connecting screens and a quick settings screen for graphics, shaders and display. Client only; it changes
 * nothing about how the game plays. The one thing it tells a server is which keys the player uses ({@link LvKeys}), so
 * the server's hints name the right key. A server may mark hot spots on a menu it opens ({@link LvHotspots}): the
 * Journal's bookmarks then answer the mouse over their whole length and glow under it.
 */
public final class LullvaneClient implements ClientModInitializer {
    public static final String MOD_ID = "lullvane";
    public static final Logger LOG = LoggerFactory.getLogger("Lullvane");
    private static String version = "?";

    @Override
    public void onInitializeClient() {
        version = FabricLoader.getInstance().getModContainer(MOD_ID)
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
        LvConfig.get();
        // decode the hub panorama now, so the loading screen can show it as early as possible (not when it is switched
        // off: ready() loads it later if it is switched on)
        if (LvConfig.get().hubPanorama) {
            LvPanorama.preload();
        }
        LvKeys.register();
        LvHotspots.register();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            LvServer.tick();
            LvKeys.tick(mc);
            LvAutoShots.tick(mc);
        });
        LOG.info("Lullvane client {} ready", version);
    }


    public static String version() {
        return version;
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
