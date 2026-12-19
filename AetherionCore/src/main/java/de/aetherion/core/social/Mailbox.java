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
            hand(here, line);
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

    /** Marks a note (a card under the compass, in the reader's language) instead of a chat line. */
    static final String NOTE = "\u0001note\n";

    /**
     * A note under the compass for a player, here or on another server (a friend request, its answer): a title and a
     * line, each in both languages; the reader's server picks theirs.
     */
    public static void note(UUID to, String titleEn, String titleDe, String lineEn, String lineDe) {
        if (to == null) {
            return;
        }
        String body = NOTE + clean(titleEn) + "\n" + clean(titleDe) + "\n" + clean(lineEn) + "\n" + clean(lineDe);
        Player here = Bukkit.getPlayer(to);
        if (here != null && here.isOnline()) {
            hand(here, body);
            return;
        }
        send(to, body);
    }

    /** Marks a question with two buttons, one chat line (clickable lines pass the chat gate). */
    static final String ASK = "\u0001ask\n";

    /**
     * A short chat line with [Accept] [Decline] buttons for a player, here or on another server (Robb 2026-12-19: a
     * party invite or a friend request may show in the chat, with how to take it). Line and labels in both languages;
     * the commands run as the reader clicks.
     */
    public static void ask(UUID to, String lineEn, String lineDe, String acceptCommand, String declineCommand) {
        if (to == null) {
            return;
        }
        String body = ASK + clean(lineEn) + "\n" + clean(lineDe) + "\n" + clean(acceptCommand) + "\n" + clean(declineCommand);
        Player here = Bukkit.getPlayer(to);
        if (here != null && here.isOnline()) {
            hand(here, body);
            return;
        }
        send(to, body);
    }

    private static void handAsk(Player player, String[] parts) {
        boolean german = false;
        de.aetherion.core.api.LangAccess lang = de.aetherion.core.api.AetherServices.lang();
        try {
            german = lang != null && lang.german(player);
        } catch (RuntimeException ignored) {
            // English then
        }
        String line = parts.length > (german ? 1 : 0) ? parts[german ? 1 : 0] : "";
        String yes = parts.length > 2 ? parts[2] : "";
        String no = parts.length > 3 ? parts[3] : "";
        var legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
        net.kyori.adventure.text.Component out = legacy.deserialize(line);
        if (!yes.isEmpty()) {
            out = out.append(net.kyori.adventure.text.Component.text("  "))
                    .append(net.kyori.adventure.text.Component.text(german ? "[Annehmen]" : "[Accept]",
                                    net.kyori.adventure.text.format.NamedTextColor.GREEN)
                            .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand(yes))
                            .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                                    net.kyori.adventure.text.Component.text(yes, net.kyori.adventure.text.format.NamedTextColor.GRAY))));
        }
        if (!no.isEmpty()) {
            out = out.append(net.kyori.adventure.text.Component.text(" "))
                    .append(net.kyori.adventure.text.Component.text(german ? "[Ablehnen]" : "[Decline]",
                                    net.kyori.adventure.text.format.NamedTextColor.RED)
                            .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand(no))
                            .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                                    net.kyori.adventure.text.Component.text(no, net.kyori.adventure.text.format.NamedTextColor.GRAY))));
        }
        player.sendMessage(out);
        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING,
                org.bukkit.SoundCategory.PLAYERS, 0.5f, 1.4f);
    }

    private static String clean(String text) {
        return text == null ? "" : text.replace('\n', ' ');
    }

    /** One line or note handed to a player on this server. */
    static void hand(Player player, String text) {
        if (text.startsWith(ASK)) {
            handAsk(player, text.substring(ASK.length()).split("\n", -1));
            return;
        }
        if (!text.startsWith(NOTE)) {
            player.sendMessage(text);
            return;
        }
        String[] parts = text.substring(NOTE.length()).split("\n", -1);
        boolean german = false;
        de.aetherion.core.api.LangAccess lang = de.aetherion.core.api.AetherServices.lang();
        try {
            german = lang != null && lang.german(player);
        } catch (RuntimeException ignored) {
            // English then
        }
        String title = parts.length > (german ? 1 : 0) ? parts[german ? 1 : 0] : "";
        String line = parts.length > (german ? 3 : 2) ? parts[german ? 3 : 2] : "";
        boolean shown = false;
        try {
            shown = de.aetherion.core.api.HudNotes.whisper(player, de.aetherion.core.api.BarChrome.Icon.ARROW,
                    net.kyori.adventure.text.Component.text(title, net.kyori.adventure.text.format.NamedTextColor.WHITE),
                    net.kyori.adventure.text.format.NamedTextColor.GRAY,
                    line.isEmpty() ? List.of() : List.of(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                            .legacySection().deserialize(line)), 160);
        } catch (RuntimeException | LinkageError ignored) {
            // no notes here: the line below
        }
        if (!shown) {
            player.sendMessage("§7" + title + (line.isEmpty() ? "" : " §8· §7" + line));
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
                        lines.forEach(line -> hand(who, line));
                    }
                });
            }
        }
    }
}
