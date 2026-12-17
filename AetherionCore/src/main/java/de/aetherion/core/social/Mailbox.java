package de.aetherion.core.social;

import de.aetherion.core.network.ServerNames;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A line for a player on whatever server they are (2026-12-17, the network-wide party: "X joined the party" has to
 * reach a member who stands somewhere else). One small file per line in {@code <shared>/mail/<uuid>/}; every backend
 * looks into the folders of its own players once a second, hands the lines over and deletes them. A line for a
 * player on this server is handed over at once.
 */
public final class Mailbox {

    private static final long KEEP_MS = 120_000L;
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static volatile File dir;

    private Mailbox() {
    }

    /** Core on enable. */
    public static void init(JavaPlugin core) {
        File transfer = ServerNames.snapshotDir(core);
        File shared = transfer == null ? null : transfer.getParentFile();
        if (shared == null || !shared.isDirectory()) {
            return;
        }
        File folder = new File(shared, "mail");
        if (!folder.isDirectory() && !folder.mkdirs()) {
            return;
        }
        dir = folder;
        Bukkit.getScheduler().runTaskTimerAsynchronously(core, () -> look(core), 40L, 20L);
    }

    /** Sends a line (legacy colours) to a player, here or on another server. */
    public static void send(UUID to, String line) {
        if (to == null || line == null) {
            return;
        }
        Player here = Bukkit.getPlayer(to);
        if (here != null && here.isOnline()) {
            here.sendMessage(line);
            return;
        }
        File folder = dir;
        if (folder == null) {
            return;
        }
        File box = new File(folder, to.toString());
        box.mkdirs();
        String name = System.currentTimeMillis() + "-" + SEQ.incrementAndGet() + "-" + Math.abs(System.nanoTime() % 100000);
        File tmp = new File(box, name + ".tmp");
        try {
            Files.writeString(tmp.toPath(), line, StandardCharsets.UTF_8);
            Files.move(tmp.toPath(), new File(box, name + ".txt").toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException ignored) {
            tmp.delete();
        }
    }

    private static void look(JavaPlugin core) {
        File folder = dir;
        if (folder == null || !core.isEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Player player : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            File box = new File(folder, player.getUniqueId().toString());
            File[] files = box.listFiles((d, n) -> n.endsWith(".txt"));
            if (files == null || files.length == 0) {
                continue;
            }
            Arrays.sort(files);
            List<String> lines = new ArrayList<>();
            for (File file : files) {
                try {
                    String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                    long sent = Long.parseLong(file.getName().substring(0, file.getName().indexOf('-')));
                    if (file.delete() && now - sent <= KEEP_MS) {
                        lines.add(text);
                    }
                } catch (IOException | RuntimeException ignored) {
                    file.delete();
                }
            }
            if (!lines.isEmpty()) {
                UUID id = player.getUniqueId();
                Bukkit.getScheduler().runTask(core, () -> {
                    Player who = Bukkit.getPlayer(id);
                    if (who != null) {
                        lines.forEach(who::sendMessage);
                    }
                });
            }
        }
    }
}
