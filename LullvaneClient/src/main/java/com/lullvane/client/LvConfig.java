package com.lullvane.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** config/lullvane.json. Everything defaults to on; the welcome screen shows once until {@link #setupDone}. */
public final class LvConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static LvConfig instance;

    public int version = 1;
    /** The welcome screen (language, graphics profile) was finished once. */
    public boolean setupDone = false;
    /** Lullvane main menu instead of the vanilla title screen. */
    public boolean titleScreen = true;
    /** The hub panorama behind every menu instead of the vanilla one. */
    public boolean hubPanorama = true;
    /** Lullvane loading and connecting screens instead of the Mojang ones. */
    public boolean loadingScreen = true;
    /** Tips under the loading bar. */
    public boolean loadingTips = true;
    /** Last graphics profile applied from the Lullvane settings ("" = none yet). */
    public String profile = "";
    /**
     * Lullvane switched Complementary on once (with the network's start values, if it was never set up before). The
     * start values are never written again after that, so the player's own changes in the shader menu stay.
     */
    public boolean complementarySetUp = false;

    public static LvConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("lullvane.json");
    }

    private static LvConfig load() {
        Path f = file();
        if (Files.isRegularFile(f)) {
            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                LvConfig c = GSON.fromJson(r, LvConfig.class);
                if (c != null) {
                    return c;
                }
            } catch (Exception e) {
                LullvaneClient.LOG.warn("Could not read {}, using defaults", f, e);
            }
        }
        return new LvConfig();
    }

    public void save() {
        Path f = file();
        try {
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling("lullvane.json.tmp");
            Files.writeString(tmp, GSON.toJson(this), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailed) {
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LullvaneClient.LOG.warn("Could not save {}", f, e);
        }
    }
}
