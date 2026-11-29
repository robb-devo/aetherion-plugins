package de.aetherion.core.network;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The language a player chose, for the whole network (2026-11-29, Robb: the language should be asked the first time
 * somebody enters the network and then hold everywhere). One tiny file per player in the shared folder,
 * {@code lang/<uuid>.txt}, holding {@code de} or {@code en}. The hub asks ({@link LanguagePicker}); every backend
 * reads it. AetherionQuests keeps its own copy in step with it and writes here when somebody switches with
 * {@code /language}, so the latest choice wins everywhere.
 */
public final class NetworkLang {

    private static final String NONE = "";
    private static final Map<UUID, String> CACHE = new ConcurrentHashMap<>();
    private static volatile File dir;

    private NetworkLang() {
    }

    /** Finds the shared folder (next to Core's transfer folder). Without one every server keeps its own choice. */
    public static void init(JavaPlugin core) {
        File transfer = ServerNames.snapshotDir(core);
        File shared = transfer == null ? null : transfer.getParentFile();
        if (shared == null || !shared.isDirectory()) {
            core.getLogger().info("Network language: no shared folder, each server keeps its own.");
            return;
        }
        File folder = new File(shared, "lang");
        if (!folder.isDirectory() && !folder.mkdirs()) {
            core.getLogger().warning("Network language: could not create " + folder);
            return;
        }
        dir = folder;
    }

    public static boolean available() {
        return dir != null;
    }

    /** {@code "de"}, {@code "en"}, or null while this player has not chosen (or there is no shared folder). */
    public static String get(UUID id) {
        if (dir == null || id == null) {
            return null;
        }
        String value = CACHE.computeIfAbsent(id, NetworkLang::read);
        return value.isEmpty() ? null : value;
    }

    public static void set(UUID id, String code) {
        if (dir == null || id == null || code == null) {
            return;
        }
        String value = code.trim().toLowerCase(Locale.ROOT).startsWith("de") ? "de" : "en";
        if (value.equals(CACHE.get(id))) {
            return;
        }
        CACHE.put(id, value);
        try {
            Files.writeString(new File(dir, id + ".txt").toPath(), value + "\n", StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // the choice still holds on this server; the next switch writes it again
        }
    }

    /** Reads the file again next time (on join: another server may have written it meanwhile). */
    public static void refresh(UUID id) {
        if (id != null) {
            CACHE.remove(id);
        }
    }

    private static String read(UUID id) {
        File file = new File(dir, id + ".txt");
        if (!file.isFile()) {
            return NONE;
        }
        try {
            String raw = Files.readString(file.toPath(), StandardCharsets.UTF_8).trim().toLowerCase(Locale.ROOT);
            return raw.startsWith("de") ? "de" : raw.startsWith("en") ? "en" : NONE;
        } catch (IOException ex) {
            return NONE;
        }
    }
}
