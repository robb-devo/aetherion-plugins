package com.lullvane.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LullvaneClient implements ClientModInitializer {

    public static final String MOD_ID = "lullvane";
    public static final Logger LOG = LoggerFactory.getLogger("Lullvane");

    @Override
    public void onInitializeClient() {
        LOG.info("Lullvane client ready");
    }
}
