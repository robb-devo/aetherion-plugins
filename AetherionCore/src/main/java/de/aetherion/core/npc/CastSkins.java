package de.aetherion.core.npc;

import de.aetherion.core.AetherionCore;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Painted cast skins for FancyNpcs bodies of any plugin (the network has no villagers, every NPC is a person).
 *
 * <p>A plugin bundles {@code skins/cast/<castId>.png} (painted by {@code docs/npc/skins/paint_skins.py}: original pixel
 * art, no player accounts) and calls {@link #apply}. The PNG is copied to {@code plugins/FancyNpcs/skins/lullvane/} and
 * signed through FancyNpcs' own MineSkin upload ({@code SkinManager#getByFile}); the signed texture is cached in Core's
 * {@code cast-skins-signed.yml} together with the PNG's hash, so a restart never uploads again and a repainted PNG is
 * signed anew. Until a skin is signed the body keeps whatever it wears on a default body; {@link FancyBody} puts the
 * skin on the moment it is signed.
 *
 * <p>Cast ids are network-wide: one id is one picture, whichever plugin bundles it. Quests keeps its own
 * {@code LivingNpcSkins} for the quest cast (folder {@code aetherion/}).
 */
public final class CastSkins {

    /** Sub-folder under {@code plugins/FancyNpcs/skins/}. */
    public static final String FOLDER = "lullvane";

    private static final Map<String, List<Runnable>> WAITING = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> EXTRACTED = new ConcurrentHashMap<>();
    private static YamlConfiguration cache;
    private static File cacheFile;
    private static boolean listening;

    private CastSkins() {
    }

    /**
     * Put the painted skin {@code skins/cast/<castId>.png} from {@code owner}'s jar on {@code npcData}.
     *
     * @param whenSigned run once (main thread) when a skin that was not signed yet finishes signing; may be null
     * @return true when a signed texture is on the data right now
     */
    public static boolean apply(Plugin owner, Object npcData, String castId, boolean slim, Runnable whenSigned) {
        if (owner == null || npcData == null || castId == null || castId.isBlank() || !FancyNpcFacade.isAvailable()) {
            return false;
        }
        String id = castId.toLowerCase(Locale.ROOT);
        try {
            String hash = extract(owner, id);
            if (hash == null) {
                return false;
            }
            listen();
            YamlConfiguration signed = cache();
            Class<?> variantClass = Class.forName("de.oliver.fancynpcs.api.skins.SkinData$SkinVariant");
            Object variant = variant(variantClass, slim);
            Class<?> skinDataClass = Class.forName("de.oliver.fancynpcs.api.skins.SkinData");
            String value = signed.getString("skins." + id + ".value");
            String signature = signed.getString("skins." + id + ".signature");
            boolean fresh = hash.equals(signed.getString("skins." + id + ".png"));
            Object skin;
            if (fresh && value != null && signature != null) {
                skin = skinDataClass.getConstructor(String.class, variantClass, String.class, String.class)
                        .newInstance(identifier(id), variant, value, signature);
            } else {
                Object api = FancyNpcFacade.plugin();
                Object manager = api.getClass().getMethod("getSkinManager").invoke(api);
                // cached texture straight away, or a queued MineSkin upload (filled on SkinGeneratedEvent)
                skin = manager.getClass().getMethod("getByFile", String.class, variantClass)
                        .invoke(manager, identifier(id), variant);
                if (skin == null) {
                    return false;
                }
                if (!remember(id, hash, skin) && whenSigned != null) {
                    WAITING.computeIfAbsent(id, key -> new ArrayList<>()).add(whenSigned);
                }
            }
            npcData.getClass().getMethod("setSkinData", skinDataClass).invoke(npcData, skin);
            Object has = skin.getClass().getMethod("hasTexture").invoke(skin);
            return Boolean.TRUE.equals(has);
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError ex) {
            Throwable root = ex;
            while (root.getCause() != null && root.getCause() != root) {
                root = root.getCause();
            }
            owner.getLogger().fine("Cast skin " + id + " not applied: " + root.getMessage());
            return false;
        }
    }

    /** True when the plugin's jar bundles {@code skins/cast/<castId>.png}. */
    public static boolean bundled(Plugin owner, String castId) {
        if (owner == null || castId == null) {
            return false;
        }
        try (InputStream in = owner.getResource("skins/cast/" + castId.toLowerCase(Locale.ROOT) + ".png")) {
            return in != null;
        } catch (IOException ex) {
            return false;
        }
    }

    public static boolean isSigned(String castId) {
        return castId != null && cache().isString("skins." + castId.toLowerCase(Locale.ROOT) + ".value");
    }

    private static String identifier(String castId) {
        return FOLDER + "/" + castId + ".png";
    }

    private static Object variant(Class<?> variantClass, boolean slim) {
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object v = Enum.valueOf((Class) variantClass.asSubclass(Enum.class), slim ? "SLIM" : "AUTO");
        return v;
    }

    /** Copies the PNG next to FancyNpcs (once per run, again when the bytes changed). Returns its hash or null. */
    private static String extract(Plugin owner, String castId) throws IOException {
        byte[] bytes;
        try (InputStream in = owner.getResource("skins/cast/" + castId + ".png")) {
            if (in == null) {
                owner.getLogger().warning("Cast skin " + castId + ": skins/cast/" + castId + ".png is not in the jar.");
                return null;
            }
            bytes = in.readAllBytes();
        }
        String hash = sha1(bytes);
        if (EXTRACTED.containsKey(castId + "|" + hash)) {
            return hash;
        }
        Plugin fancy = Bukkit.getPluginManager().getPlugin(FancyNpcFacade.PLUGIN_NAME);
        File base = fancy != null ? new File(fancy.getDataFolder(), "skins") : new File("plugins/FancyNpcs/skins");
        File dir = new File(base, FOLDER);
        if (!dir.exists() && !dir.mkdirs()) {
            owner.getLogger().warning("Could not create " + dir.getPath());
            return null;
        }
        File out = new File(dir, castId + ".png");
        if (!out.exists() || !java.util.Arrays.equals(Files.readAllBytes(out.toPath()), bytes)) {
            Files.write(out.toPath(), bytes);
        }
        EXTRACTED.put(castId + "|" + hash, Boolean.TRUE);
        return hash;
    }

    private static boolean remember(String castId, String hash, Object skin) {
        try {
            Object value = skin.getClass().getMethod("getTextureValue").invoke(skin);
            Object signature = skin.getClass().getMethod("getTextureSignature").invoke(skin);
            if (value instanceof String v && signature instanceof String s && !v.isBlank() && !s.isBlank()) {
                YamlConfiguration signed = cache();
                signed.set("skins." + castId + ".value", v);
                signed.set("skins." + castId + ".signature", s);
                signed.set("skins." + castId + ".png", hash);
                signed.set("skins." + castId + ".source",
                        "painted for Lullvane (docs/npc/skins/paint_skins.py), signed via MineSkin");
                save();
                return true;
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return false;
    }

    private static synchronized YamlConfiguration cache() {
        if (cache == null) {
            AetherionCore core = AetherionCore.get();
            File folder = core != null ? core.getDataFolder() : new File("plugins/AetherionCore");
            cacheFile = new File(folder, "cast-skins-signed.yml");
            cache = cacheFile.exists() ? YamlConfiguration.loadConfiguration(cacheFile) : new YamlConfiguration();
        }
        return cache;
    }

    private static void save() {
        String data = cache().saveToString();
        File target = cacheFile;
        Runnable write = () -> {
            try {
                File parent = target.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                Files.writeString(target.toPath(), data);
            } catch (IOException ex) {
                Bukkit.getLogger().warning("[AetherionCore] Could not save cast-skins-signed.yml: " + ex.getMessage());
            }
        };
        AetherionCore core = AetherionCore.get();
        if (core != null && core.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(core, write);
        } else {
            write.run();
        }
    }

    /** Listens for FancyNpcs' SkinGeneratedEvent (reflection, no compile link to FancyNpcs). */
    private static synchronized void listen() {
        AetherionCore core = AetherionCore.get();
        if (listening || core == null || !core.isEnabled()) {
            return;
        }
        listening = true;
        try {
            @SuppressWarnings("unchecked")
            Class<? extends Event> eventClass = (Class<? extends Event>)
                    Class.forName("de.oliver.fancynpcs.api.skins.SkinGeneratedEvent");
            EventExecutor executor = (listener, event) -> {
                if (!eventClass.isInstance(event)) {
                    return;
                }
                try {
                    Object ident = event.getClass().getMethod("getId").invoke(event);
                    Object skin = event.getClass().getMethod("getSkin").invoke(event);
                    if (!(ident instanceof String raw) || skin == null) {
                        return;
                    }
                    String norm = raw.replace('\\', '/').toLowerCase(Locale.ROOT);
                    int at = norm.lastIndexOf(FOLDER + "/");
                    if (at < 0 || !norm.endsWith(".png")) {
                        return;
                    }
                    String castId = norm.substring(at + FOLDER.length() + 1, norm.length() - 4);
                    Bukkit.getScheduler().runTask(core, () -> {
                        String hash = hashOf(castId);
                        if (hash != null) {
                            remember(castId, hash, skin);
                        }
                        core.getLogger().info("Cast skin signed: " + castId);
                        List<Runnable> waiting = WAITING.remove(castId);
                        if (waiting != null) {
                            for (Runnable run : waiting) {
                                try {
                                    run.run();
                                } catch (RuntimeException ex) {
                                    core.getLogger().warning("Cast skin " + castId + " refresh failed: " + ex.getMessage());
                                }
                            }
                        }
                    });
                } catch (ReflectiveOperationException ignored) {
                }
            };
            Bukkit.getPluginManager().registerEvent(eventClass, new Listener() {
            }, EventPriority.MONITOR, executor, core, true);
        } catch (ClassNotFoundException | LinkageError ex) {
            core.getLogger().warning("FancyNpcs SkinGeneratedEvent missing: cast skins sign on the next restart only.");
        }
    }

    private static String hashOf(String castId) {
        for (Map.Entry<String, Boolean> entry : EXTRACTED.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith(castId + "|")) {
                return key.substring(castId.length() + 1);
            }
        }
        return null;
    }

    private static String sha1(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            return Integer.toHexString(java.util.Arrays.hashCode(bytes));
        }
    }
}
