package de.aetherion.core.api;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.WrappedChatComponent;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The chat is for people (Robb 2026-12-05, said for the third time: "der chat soll mainly für spieler sein").
 *
 * <p>The network's plugins hold some three thousand places that write a line into a player's chat. The ones on a
 * newcomer's way were moved by hand (bubbles, cards, the caption plate); this gate is the net under all the others,
 * of every plugin, ours or not. A system line on its way to a player's chat is let through only when
 *
 * <ul>
 * <li>the player asked for it: it comes within a few seconds of a command they typed or clicked (help pages, lists,
 * "/msg", staff output);</li>
 * <li>it can be clicked (a line with a button is an answer somebody has to give in the chat);</li>
 * <li>it is the game's own (a death, a join, an advancement: translated lines);</li>
 * <li>it carries what somebody typed into the chat a moment ago (a chat plugin that takes a typed line and sends
 * it on as a system line: people's chat stays in the chat whichever way it travels);</li>
 * <li>or the config names it ({@code hud.chat-gate-allow}: pieces of text, for example a Discord relay's tag).</li>
 * </ul>
 *
 * <p>Every other line is taken out of the chat and told on the caption plate instead ({@link Spoken}), so nothing
 * is lost, and written to the server log once as {@code [Proof] chat>plate}: that log is the exact list of the
 * places still to be moved at their source. What players type is not a system line and is never touched.
 *
 * <p>Needs ProtocolLib; the only class that touches it for this, so Core runs without it.
 */
public final class ChatGate implements Listener {

    /** How long after a command its answers may use the chat, ticks. */
    private static final int REPLY_TICKS = 60;
    /** At most this many different lines are written to the log per server start. */
    private static final int LOG_LINES = 400;

    private static final Map<UUID, Integer> REPLY_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, String> LAST_TEXT = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_TICK = new ConcurrentHashMap<>();
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger SEEN = new AtomicInteger();
    private static volatile List<String> allow = List.of();
    /** What people typed in the last seconds (plain text, when), for chat that travels as a system line. */
    private static final Map<String, Long> TYPED = new ConcurrentHashMap<>();
    private static final long TYPED_MS = 4000L;

    private ChatGate() {
    }

    /** Call once ProtocolLib is enabled. */
    public static void install(JavaPlugin owner) {
        // people's lines that reach a player as a system line: a Discord relay, a private message
        allow = owner.getConfig().isSet("hud.chat-gate-allow")
                ? List.copyOf(owner.getConfig().getStringList("hud.chat-gate-allow"))
                : List.of("[Discord", "-> me]", "[me ->", "-> mir]", "[ich ->");
        Bukkit.getPluginManager().registerEvents(new ChatGate(), owner);
        // before FilmQuiet (HIGHEST): a line the gate takes is not held for after the film as well
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(owner, ListenerPriority.LOW,
                PacketType.Play.Server.SYSTEM_CHAT) {
            @Override
            public void onPacketSending(PacketEvent event) {
                try {
                    gate(owner, event);
                } catch (RuntimeException | LinkageError ex) {
                    // whatever goes wrong here, the line goes through as it always did
                }
            }
        });
        owner.getLogger().info("The chat is for people: other lines go to the caption plate (hud.chat-gate).");
    }

    private static void gate(JavaPlugin plugin, PacketEvent event) {
        Player player = event.getPlayer();
        if (player == null || event.isCancelled() || event.isPlayerTemporary()) {
            return;
        }
        if (SEEN.incrementAndGet() == 1) {
            plugin.getLogger().info("[Proof] chat gate: the first chat packet came through ProtocolLib (it works here).");
        }
        if (event.getPacket().getBooleans().size() > 0 && Boolean.TRUE.equals(event.getPacket().getBooleans().read(0))) {
            // over the hotbar: part of the HUD
            return;
        }
        UUID id = player.getUniqueId();
        int now = Bukkit.getCurrentTick();
        Integer until = REPLY_UNTIL.get(id);
        if (until != null && now <= until) {
            return;
        }
        WrappedChatComponent wrapped = event.getPacket().getChatComponents().readSafely(0);
        String json = wrapped == null ? null : wrapped.getJson();
        if (json == null || json.isEmpty()) {
            return;
        }
        Component line = GsonComponentSerializer.gson().deserialize(json);
        if (keeps(line)) {
            return;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(line).trim();
        for (String piece : allow) {
            if (piece != null && !piece.isEmpty() && plain.contains(piece)) {
                return;
            }
        }
        if (typed(plain)) {
            return;
        }
        event.setCancelled(true);
        if (plain.isEmpty() || rule(plain)) {
            // a spacer or a ruled line of a chat block: nothing to tell
            return;
        }
        if (plain.equals(LAST_TEXT.get(id)) && now - LAST_TICK.getOrDefault(id, -1000) < 60) {
            return;
        }
        LAST_TEXT.put(id, plain);
        LAST_TICK.put(id, now);
        String legacy = LegacyComponentSerializer.legacySection().serialize(line);
        if (LOGGED.size() < LOG_LINES && LOGGED.add(plain.length() > 60 ? plain.substring(0, 60) : plain)) {
            plugin.getLogger().info("[Proof] chat>plate " + player.getName() + ": "
                    + (plain.length() > 160 ? plain.substring(0, 160) + "…" : plain));
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                Spoken.line(player, legacy);
            }
        });
    }

    /** True for a line that stays in the chat: something to click, or the game's own translated line. */
    private static boolean keeps(Component component) {
        if (component.clickEvent() != null || component instanceof TranslatableComponent) {
            return true;
        }
        for (Component child : component.children()) {
            if (keeps(child)) {
                return true;
            }
        }
        return false;
    }

    /** A line of nothing but rule characters and spaces ("--------", "▬▬▬"). */
    private static boolean rule(String plain) {
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                return false;
            }
        }
        return true;
    }

    /** True when the line carries something a player typed into the chat within the last seconds. */
    private static boolean typed(String plain) {
        if (TYPED.isEmpty()) {
            return false;
        }
        long now = System.currentTimeMillis();
        boolean hit = false;
        for (var it = TYPED.entrySet().iterator(); it.hasNext();) {
            Map.Entry<String, Long> entry = it.next();
            if (now - entry.getValue() > TYPED_MS) {
                it.remove();
            } else if (plain.contains(entry.getKey())) {
                hit = true;
            }
        }
        return hit;
    }

    /** Also when cancelled: a chat plugin that sends the line on by itself cancels the event first. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onTyped(AsyncChatEvent event) {
        String text = PlainTextComponentSerializer.plainText().serialize(event.originalMessage()).trim();
        if (!text.isEmpty()) {
            TYPED.put(text, System.currentTimeMillis());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        REPLY_UNTIL.put(event.getPlayer().getUniqueId(), Bukkit.getCurrentTick() + REPLY_TICKS);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        REPLY_UNTIL.remove(id);
        LAST_TEXT.remove(id);
        LAST_TICK.remove(id);
        Spoken.forget(id);
    }
}
