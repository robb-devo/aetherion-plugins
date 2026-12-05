package de.aetherion.core.wipe;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.network.ServerNames;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * One player's wipe, network-wide (Robb 2026-12-05: "full wipe. dann is der nich sauber").
 *
 * <p>The DEV wipe runs on one backend. What it could not reach before: the rows other running backends hold in
 * RAM (a Mining profile on the Morningbell server, coins on the isles server) and, because the sibling folders
 * were never found, their per-player files. Morningbell then packed that old state into the new character and
 * the ferry carried it home.
 *
 * <p>Now the wiping backend leaves a <em>mark</em> for the player in the shared folder
 * ({@code shared/wipe/players/<uuid>}). Every backend checks it before it lets that player in
 * ({@link AsyncPlayerPreLoginEvent}, first of all listeners): if it has not honoured this mark yet, every plugin
 * forgets the player ({@link #register hooks}, main thread, player offline) and the files named after them in
 * this server's own folders go. Only then does the login go on, so the character host lays out whatever the
 * new character brings on a clean table.
 *
 * <p>Before beta there are no migrations: a wipe keeps nothing but the rank.
 */
public final class PlayerWipes implements Listener {

    /** Per-player folders inside each backend (files named {@code <uuid>…}). */
    public static final List<String> SERVER_AREAS = List.of(
            "plugins/AetherionItems/storage", "plugins/AetherionItems/loadouts",
            "plugins/AetherionItems/sacks", "plugins/AetherionItems/stash",
            "plugins/AetherionQuests/players", "plugins/AetherionQuests/data",
            "plugins/AetherMobs/pets",
            "plugins/AetherionHub/players", "plugins/AetherionHub/origin-players",
            "plugins/AetherionBeta/players",
            "plugins/AetherionCore/carry",
            "plugins/AetherionDungeons/transfer-snapshots",
            "plugins/Essentials/userdata");
    /** Vanilla per-player folders inside every world folder. */
    public static final List<String> WORLD_AREAS = List.of("playerdata", "stats", "advancements");

    private static final Map<String, Consumer<UUID>> HOOKS = Collections.synchronizedMap(new LinkedHashMap<>());

    private final AetherionCore core;

    public PlayerWipes(AetherionCore core) {
        this.core = core;
    }

    // ------------------------------------------------------------------ hooks

    /**
     * A plugin's "forget this player": RAM and its own multi-player files, callable with the player offline, on
     * the main thread. Registering again under the same name replaces the hook.
     */
    public static void register(String name, Consumer<UUID> hook) {
        if (name != null && hook != null) {
            HOOKS.put(name, hook);
        }
    }

    public static void unregister(String name) {
        if (name != null) {
            HOOKS.remove(name);
        }
    }

    public static boolean registered(String name) {
        return HOOKS.containsKey(name);
    }

    /** Main thread. Runs every hook; the names of the ones that ran. */
    public static List<String> runHooks(UUID id) {
        return runHooks(id, null);
    }

    /** As {@link #runHooks(UUID)}, without the hook of that name (its owner has just done the work itself). */
    public static List<String> runHooks(UUID id, String except) {
        List<Map.Entry<String, Consumer<UUID>>> hooks;
        synchronized (HOOKS) {
            hooks = new ArrayList<>(HOOKS.entrySet());
        }
        List<String> ran = new ArrayList<>();
        for (Map.Entry<String, Consumer<UUID>> hook : hooks) {
            if (hook.getKey().equals(except)) {
                continue;
            }
            try {
                hook.getValue().accept(id);
                ran.add(hook.getKey());
            } catch (RuntimeException | LinkageError ex) {
                log().log(Level.WARNING, "Player wipe: '" + hook.getKey() + "' failed for " + id, ex);
            }
        }
        return ran;
    }

    // ------------------------------------------------------------------ the mark

    /** The wiping backend: every other backend has to forget this player before their next login there. */
    public static void mark(UUID id) {
        File marker = marker(id);
        if (marker == null) {
            log().warning("Player wipe: no shared folder, the other backends were not told about " + id);
            return;
        }
        String stamp = Long.toString(System.currentTimeMillis());
        write(marker, stamp);
        write(honoured(id), stamp);
    }

    /** A mark this backend has not honoured yet. */
    public static boolean pending(UUID id) {
        String mark = read(marker(id));
        return mark != null && !mark.equals(read(honoured(id)));
    }

    /**
     * Main thread, the player is not on this server: hooks, then this server's own files, then the mark counts as
     * honoured. Returns the number of files that went.
     */
    public static int honour(UUID id) {
        String mark = read(marker(id));
        List<String> ran = runHooks(id);
        int files = sweepServer(serverRoot(), id, false);
        if (mark != null) {
            write(honoured(id), mark);
        }
        log().info("Player wipe honoured for " + id + ": " + String.join(", ", ran) + " (" + files + " files).");
        return files;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        UUID id = event.getUniqueId();
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED || !pending(id)) {
            return;
        }
        try {
            Bukkit.getScheduler().callSyncMethod(core, () -> {
                if (Bukkit.getPlayer(id) == null) {
                    honour(id);
                }
                return Boolean.TRUE;
            }).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException ex) {
            // never play on half a wipe: the old state would be packed into the new character
            core.getLogger().log(Level.WARNING, "Player wipe not honoured in time for " + event.getName(), ex);
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    "§eYour wipe is still being finished here.\n§7Join again in a moment.");
        }
    }

    // ------------------------------------------------------------------ files

    /** This backend and its siblings (every folder beside it that runs AetherionCore), canonical. */
    public static List<File> backends() {
        Set<File> out = new LinkedHashSet<>();
        File own = serverRoot();
        out.add(own);
        File parent = own.getParentFile();
        File[] siblings = parent == null ? null : parent.listFiles(File::isDirectory);
        if (siblings != null) {
            for (File sibling : siblings) {
                if (new File(sibling, "plugins/AetherionCore").isDirectory()) {
                    out.add(canonical(sibling));
                }
            }
        }
        return new ArrayList<>(out);
    }

    /** This server's folder, canonical (Paper hands out relative paths, whose parent is null). */
    public static File serverRoot() {
        return canonical(new File("."));
    }

    /**
     * Deletes the files named after the player in one backend's per-player folders and in every world folder.
     * {@code throughLinks}: also inside folders that are links into the shared folder (right at the moment of the
     * wipe; never later, when the new character may already live there).
     */
    public static int sweepServer(File server, UUID id, boolean throughLinks) {
        if (server == null || id == null || !new File(server, "plugins").isDirectory()) {
            return 0;
        }
        String prefix = id.toString();
        Path root = real(server.toPath());
        int removed = 0;
        for (String area : SERVER_AREAS) {
            Path folder = new File(server, area).toPath();
            if (throughLinks || inside(root, folder)) {
                removed += deleteNamed(folder, prefix, 1);
            }
        }
        File[] worlds = server.listFiles(File::isDirectory);
        if (worlds != null) {
            for (File world : worlds) {
                if (!new File(world, "playerdata").isDirectory()) {
                    continue;
                }
                for (String area : WORLD_AREAS) {
                    Path folder = new File(world, area).toPath();
                    if (throughLinks || inside(root, folder)) {
                        removed += deleteNamed(folder, prefix, 1);
                    }
                }
            }
        }
        return removed;
    }

    /** Regular files below {@code root} (links are never followed) whose name starts with {@code prefix}. */
    public static int deleteNamed(Path root, String prefix, int depth) {
        if (root == null || !Files.isDirectory(root)) {
            return 0;
        }
        List<Path> hits;
        try (Stream<Path> walk = Files.walk(root, depth)) {
            hits = walk.filter(p -> p.getFileName().toString().startsWith(prefix)
                    && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).toList();
        } catch (IOException | RuntimeException ex) {
            log().warning("Player wipe: could not read " + root + ": " + ex.getMessage());
            return 0;
        }
        int removed = 0;
        for (Path hit : hits) {
            try {
                if (Files.deleteIfExists(hit)) {
                    removed++;
                }
            } catch (IOException ex) {
                log().warning("Player wipe: could not delete " + hit + ": " + ex.getMessage());
            }
        }
        return removed;
    }

    /**
     * True when this folder really lives inside this server's own folder (or does not exist yet). False for a
     * link into the shared folder, which other backends read and write too.
     */
    public static boolean own(File folder) {
        if (folder == null || !folder.exists()) {
            return true;
        }
        Path root = real(serverRoot().toPath());
        Path real = real(folder.toPath());
        return root != null && real != null && real.startsWith(root);
    }

    private static boolean inside(Path realRoot, Path folder) {
        if (!Files.isDirectory(folder)) {
            return false;
        }
        Path real = real(folder);
        return real != null && realRoot != null && real.startsWith(realRoot);
    }

    private static Path real(Path path) {
        try {
            return path.toRealPath();
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    private static File canonical(File file) {
        try {
            return file.getCanonicalFile();
        } catch (IOException ex) {
            return file.getAbsoluteFile();
        }
    }

    private static File marker(UUID id) {
        AetherionCore core = AetherionCore.get();
        if (core == null || id == null) {
            return null;
        }
        try {
            File transfer = ServerNames.snapshotDir(core);
            File shared = transfer == null ? null : transfer.getParentFile();
            return shared == null ? null : new File(shared, "wipe/players/" + id);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static File honoured(UUID id) {
        AetherionCore core = AetherionCore.get();
        return core == null || id == null ? null : new File(core.getDataFolder(), "wiped/" + id);
    }

    private static String read(File file) {
        if (file == null || !file.isFile()) {
            return null;
        }
        try {
            String text = Files.readString(file.toPath(), StandardCharsets.UTF_8).trim();
            return text.isEmpty() ? null : text;
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    private static void write(File file, String text) {
        if (file == null) {
            return;
        }
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
                throw new IOException("cannot create " + parent);
            }
            Files.writeString(file.toPath(), text, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException ex) {
            log().warning("Player wipe: could not write " + file + ": " + ex.getMessage());
        }
    }

    private static Logger log() {
        AetherionCore core = AetherionCore.get();
        return core != null ? core.getLogger() : Logger.getLogger("AetherionCore");
    }
}
