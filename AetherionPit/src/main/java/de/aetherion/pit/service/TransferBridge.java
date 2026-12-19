package de.aetherion.pit.service;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One Velocity Connect to the MMO backend. No MainWorldLink handoff, no pending-warp —
 * players land on mmo-r's normal join (harbour). FancyNPC often fires twice; debounce stops that.
 *
 * <p>Since the tutorial isle: a player without a character is sent to Morningbell first ({@link TutorialGate}
 * decides), and {@code /tutorial} takes anybody there for a visit.
 */
public final class TransferBridge implements PluginMessageListener {

    public static final String CHANNEL = "BungeeCord";
    private static final long CONNECT_COOLDOWN_MS = 2500L;
    /** Still in the lobby this long after a connect to the isle: it did not take them. */
    private static final long ISLE_WAIT_TICKS = 140L;

    private final JavaPlugin plugin;
    private final String target;
    private final String displayName;
    private final TutorialGate gate;
    private final Map<UUID, Long> connectingUntil = new ConcurrentHashMap<>();

    public TransferBridge(JavaPlugin plugin) {
        this.plugin = plugin;
        String server = plugin.getConfig().getString("aetherion-server", "mmo-r");
        this.target = server == null || server.isBlank() ? "mmo-r" : server.trim().toLowerCase(Locale.ROOT);
        String label = plugin.getConfig().getString("aetherion-display-name", "Lullvane");
        this.displayName = label == null || label.isBlank() ? "Lullvane" : label.trim();
        this.gate = new TutorialGate(plugin);
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
    }

    public void toAetherion(Player player) {
        if (player == null || !player.isOnline() || debounced(player)) {
            return;
        }
        boolean isle = false;
        // read before toIsle, which writes a first morning's ticket
        boolean back = gate.midLesson(player.getUniqueId());
        try {
            isle = gate.toIsle(player);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Tutorial gate failed for " + player.getName() + ": " + ex);
        }
        if (isle) {
            note(player, back
                    ? (german(player) ? "§e✦ §7Zurück nach §fMorningbell§7, wo du aufgehört hast…"
                            : "§e✦ §7Back to §fMorningbell§7, where you left off…")
                    : (german(player) ? "§e✦ §7Erster Halt: §fMorningbell§7, die Insel, auf der alle anfangen…"
                            : "§e✦ §7First stop: §fMorningbell§7, the island where everyone starts…"));
            if (connect(player, gate.isleServer())) {
                watchIsle(player);
            }
            return;
        }
        note(player, german(player) ? "§5✦ §7Auf nach §f" + displayName + "§7…" : "§5✦ §7Crossing to §f" + displayName + "§7…");
        connect(player, target);
    }

    /** Left the lessons on Morningbell half-way: the moon gate takes them back to where they stopped. */
    public boolean midLesson(Player player) {
        return player != null && gate.midLesson(player.getUniqueId());
    }

    /** No character yet: "play" will lead to the tutorial isle. */
    public boolean newcomer(Player player) {
        return player != null && gate.newcomer(player.getUniqueId());
    }

    /**
     * {@code /tutorial} in the lobby: to the isle. A newcomer gets the lessons, anybody else a plain visit with
     * their character; {@code replay} asks for the lessons once more, with empty pockets.
     */
    public void toTutorial(Player player, boolean replay) {
        if (player == null || !player.isOnline()) {
            return;
        }
        boolean de = german(player);
        if (!gate.enabled()) {
            note(player, de ? "§7Morningbell ist gerade geschlossen." : "§7Morningbell is closed right now.");
            return;
        }
        if (debounced(player)) {
            return;
        }
        TutorialGate.Way way;
        try {
            way = gate.enter(player, replay);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Tutorial visit failed for " + player.getName() + ": " + ex);
            way = null;
        }
        if (way == null) {
            note(player, de ? "§7Morningbell ist gerade geschlossen." : "§7Morningbell is closed right now.");
            return;
        }
        switch (way) {
            case LESSON -> note(player, de
                    ? "§e✦ §7Erster Halt: §fMorningbell§7, die Insel, auf der alle anfangen…"
                    : "§e✦ §7First stop: §fMorningbell§7, the island where everyone starts…");
            case VISIT -> {
                // one line over the hotbar: a second would replace the first
                note(player, de ? "§e✦ §7Die Fähre nach §fMorningbell§7… §8Lektionen noch mal: §7/tutorial replay"
                        : "§e✦ §7The ferry to §fMorningbell§7… §8Lessons once more: §7/tutorial replay");
            }
            case REPLAY -> note(player, de
                    ? "§e✦ §7Die Lektionen von §fMorningbell§7, noch einmal. Dein Charakter bleibt unangetastet, wo er ist: Auf der Insel startest du mit leeren Taschen."
                    : "§e✦ §7The lessons of §fMorningbell§7, once more. Your character stays where it is, untouched: on the island you start with empty pockets.");
        }
        if (connect(player, gate.isleServer())) {
            watchIsle(player);
        }
    }

    /** The isle did not take them: say so. Newcomers wait in the lobby and try again (Morningbell is mandatory). */
    private void watchIsle(Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            boolean de = german(player);
            boolean toMain;
            try {
                toMain = gate.missed(player);
            } catch (RuntimeException ex) {
                toMain = false;
            }
            if (toMain) {
                note(player, de
                        ? "§7Die Fähre nach Morningbell fährt gerade nicht. Es geht direkt nach §f" + displayName + "§7…"
                        : "§7The ferry to Morningbell is not sailing right now. Taking you straight to §f" + displayName + "§7…");
                connectingUntil.remove(player.getUniqueId());
                connect(player, target);
            } else {
                note(player, de
                        ? "§7Die Fähre nach Morningbell antwortet gerade nicht. Versuch es gleich noch mal."
                        : "§7The ferry to Morningbell is not answering right now. Try again in a moment.");
            }
        }, ISLE_WAIT_TICKS);
    }

    /**
     * Over the hotbar, never in the chat (Robb 2026-12-09: the "First stop: Morningbell" line rode along into the
     * isle's chat; chat is for people): a line about the trip is gone once the player arrives.
     */
    private static void note(Player player, String legacy) {
        try {
            de.aetherion.core.api.ActionBarLane.show(player, legacy, 80);
        } catch (LinkageError ex) {
            player.sendActionBar(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .deserialize(legacy));
        }
    }

    private boolean debounced(Player player) {
        long now = System.currentTimeMillis();
        Long until = connectingUntil.get(player.getUniqueId());
        if (until != null && until > now) {
            return true;
        }
        connectingUntil.put(player.getUniqueId(), now + CONNECT_COOLDOWN_MS);
        return false;
    }

    private boolean connect(Player player, String server) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeUTF("Connect");
            out.writeUTF(server);
            player.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
            return true;
        } catch (Exception ex) {
            connectingUntil.remove(player.getUniqueId());
            note(player, german(player) ? "§cDer Wechsel nach " + displayName + " hat nicht geklappt."
                    : "§cCould not transfer to " + displayName + ".");
            plugin.getLogger().warning("Transfer failed: " + ex.getMessage());
            return false;
        }
    }

    private static boolean german(Player player) {
        return de.aetherion.pit.hub.HubHolograms.german(player);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
    }
}
