package de.aetherion.core.wipe;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.network.ServerNames;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The shared folder is asked from two sides: the snapshot store asks the wipe layout, and the wipe layout asks
 * where the snapshots travel. Round thirdrun3 (2026-12-05) stopped at the first server because the two asked each
 * other for ever on a server without {@code network.shared-dir}. These tests run that question with a Core that
 * is really registered, the way it is at start.
 */
class SharedFolderNoLoopTest {

    @TempDir
    Path tmp;

    private AetherionCore core;
    private YamlConfiguration config;

    @BeforeEach
    void registerCore() throws Exception {
        Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        core = (AetherionCore) unsafe.allocateInstance(AetherionCore.class);
        config = new YamlConfiguration();
        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(), new Class<?>[] {Server.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getWorldContainer")) {
                        return new File("."); // what Paper hands out: relative, without a parent
                    }
                    return null;
                });
        set(JavaPlugin.class, core, "server", server);
        set(JavaPlugin.class, core, "newConfig", config);
        set(JavaPlugin.class, core, "dataFolder", new File("plugins/AetherionCore"));
        set(AetherionCore.class, null, "instance", core);
    }

    @AfterEach
    void unregisterCore() throws Exception {
        set(AetherionCore.class, null, "instance", null);
    }

    @Test
    void snapshotFolderWithoutConfigIsTheOldOne() {
        // no network.shared-dir, relative world folder: the snapshots must keep travelling where they always did
        assertEquals(new File("/var/opt/minecraft/crafty/shared/transfer"), ServerNames.snapshotDir(core));
    }

    @Test
    void wipeLayoutWithoutConfigFallsBackToItsOwnGuess() throws Exception {
        File serverRoot = Files.createDirectories(tmp.resolve("servers/mmot")).toFile();
        File shared = new WipeLayout(core, serverRoot).sharedRootCandidate();
        File live = new File("/var/opt/minecraft/crafty/shared");
        assertEquals(live.isDirectory() ? live : new File(tmp.toFile(), "shared"), shared);
    }

    @Test
    void wipeLayoutFollowsTheConfiguredSnapshotFolder() throws Exception {
        File transfer = Files.createDirectories(tmp.resolve("common/transfer")).toFile();
        config.set("network.shared-dir", transfer.getAbsolutePath());
        File serverRoot = Files.createDirectories(tmp.resolve("servers/mmot")).toFile();
        assertEquals(transfer, ServerNames.snapshotDir(core));
        assertEquals(transfer.getParentFile(), new WipeLayout(core, serverRoot).sharedRootCandidate());
    }

    @Test
    void ownSharedRootWinsAndReachesTheSnapshots() throws Exception {
        config.set("wipe.shared-root", tmp.resolve("own").toString());
        File serverRoot = Files.createDirectories(tmp.resolve("servers/mmot")).toFile();
        assertEquals(tmp.resolve("own").toFile(), new WipeLayout(core, serverRoot).sharedRootCandidate());
        assertEquals(tmp.resolve("own/transfer").toFile(), ServerNames.snapshotDir(core));
    }

    private static void set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
