package de.aetherion.pit.hub;

import de.aetherion.core.network.LanguagePicker;
import de.aetherion.core.network.NetworkLang;
import de.aetherion.pit.AetherionPit;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.bukkit.scheduler.BukkitTask;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * What happens when somebody arrives on the hub, in this order (2026-12-01): the resource pack is in, then the
 * language question (only for somebody who never answered it), then the welcome: the title, the chat card and, for
 * somebody new, the arrows to the moon gate ({@link HubWay}) and the dragon that flies in to greet them
 * ({@link HubEvents#greet}).
 *
 * <p>Before, the welcome came two seconds after the join and Core's language menu half a second later, whatever the
 * client was doing. A first-time player still had the pack's question or its loading screen in front of them: the
 * title went by unseen, and the language menu could take the place of the pack's question on the screen. The proxy
 * sends the pack, so only the proxy hears the answers; it passes them on (AetherionProxy {@code PackStatus}, plugin
 * channel {@value #CHANNEL}, one plain word: offered, accepted, downloaded, loaded, declined, failed; the last word
 * again whenever the player lands on another server).
 *
 * <p>The pack counts as in {@link #AFTER_LOADED} ticks after "loaded" (the loading screen fades out), at once after
 * "declined" or "failed", and {@link #ANSWER_MOST} ticks after "accepted" without "loaded" (a download that hangs).
 * Without such a word (an older proxy, a word that got lost) the first time the player looks round or walks counts,
 * plus {@link #AFTER_MOVE} ticks: nobody can do either with a screen in front of them. Nothing happens earlier than
 * {@link #EARLIEST} ticks after the join, and nobody waits longer than {@link #MOST} ticks; whoever may still be looking
 * at the pack's question then gets the welcome without the language menu, so the menu never covers the question.
 *
 * <p>Core asks the language by itself 50 ticks after the join ({@link LanguagePicker}); that menu is held back here
 * until the pack is in, and then opened from here. Whoever closes it without a choice is asked once more by Core, then
 * left alone and welcomed in the language of their client.
 */
public final class HubArrival implements Listener, PluginMessageListener {

    public static final String CHANNEL = "aetherion:pack";
    /** ticks after the join before anything happens (Core's own language menu comes at 50: held back, see above) */
    private static final long EARLIEST = 52;
    private static final long AFTER_LOADED = 14;
    private static final long AFTER_MOVE = 30;
    private static final long ANSWER_MOST = 20L * 90;
    private static final long MOST = 20L * 180;
    /** ticks the language menu may stay shut before the welcome comes (Core opens it once more 10 ticks after a close) */
    private static final long MENU_GONE = 16;
    /** ticks between the choice (Core's own confirmation line and sound) and the welcome */
    private static final long AFTER_CHOICE = 10;
    /** ticks between the welcome's title and the greeting's ring behind the newcomer */
    private static final long GREET_AFTER = 20;

    private enum Stage { WAIT, ASK, DONE }

    /** What {@link #ready} found: not yet, the pack is in, or time is up while the pack's question may still be up. */
    private enum Ready { NOT_YET, IN, QUESTION_MAY_BE_UP }

    private static final class Arrival {
        final long joined;
        final boolean firstJoin;
        Stage stage = Stage.WAIT;
        long movedAt = -1;
        long chosenAt = -1;
        long menuGoneSince = -1;

        Arrival(long joined, boolean firstJoin) {
            this.joined = joined;
            this.firstJoin = firstJoin;
        }
    }

    private record Word(String word, long at) {
    }

    private final AetherionPit plugin;
    private final Map<UUID, Arrival> arrivals = new HashMap<>();
    private final Map<UUID, Word> words = new HashMap<>();
    private BukkitTask task;
    /** true while this class opens the language menu itself (its own open is never held back) */
    private boolean opening;
    private boolean heardAny;

    public HubArrival(AetherionPit plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        try {
            Bukkit.getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
            plugin.getLogger().info("Arrival: the resource pack first (" + CHANNEL + "), then the language, then the welcome.");
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Arrival: could not listen on " + CHANNEL + " (" + ex.getMessage()
                    + "); the welcome waits for the first step instead.");
        }
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        arrivals.clear();
        words.clear();
    }

    // ------------------------------------------------------------------ what the proxy says

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel) || player == null || message == null || message.length == 0 || message.length > 32) {
            return;
        }
        String word = new String(message, StandardCharsets.UTF_8).trim().toLowerCase(Locale.ROOT);
        UUID id = player.getUniqueId();
        if (Bukkit.isPrimaryThread()) {
            hear(id, word);
        } else {
            Bukkit.getScheduler().runTask(plugin, () -> hear(id, word));
        }
    }

    private void hear(UUID id, String word) {
        words.put(id, new Word(word, Bukkit.getCurrentTick()));
        if (!heardAny) {
            heardAny = true;
            plugin.getLogger().info("Arrival: the proxy tells how far the resource pack is (first word: " + word + ").");
        }
    }

    // ------------------------------------------------------------------ the player

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        // a word from an earlier visit is stale: this visit's words come after the join (the proxy speaks once the
        // player is on this server)
        words.remove(id);
        arrivals.put(id, new Arrival(Bukkit.getCurrentTick(), !player.hasPlayedBefore()));
        if (task == null) {
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        arrivals.remove(id);
        words.remove(id);
    }

    /** The first look round or step: the player has the world in front of them, no screen. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (arrivals.isEmpty()) {
            return;
        }
        Arrival a = arrivals.get(event.getPlayer().getUniqueId());
        if (a != null && a.stage == Stage.WAIT && a.movedAt < 0) {
            a.movedAt = Bukkit.getCurrentTick();
        }
    }

    /**
     * Core's own language menu, 50 ticks after the join, waits until the pack is in (it is opened from here then);
     * a second one over a menu that is already open is dropped (it would close the first, and Core counts a close
     * without a choice).
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (opening || !(event.getPlayer() instanceof Player player)
                || !(event.getInventory().getHolder() instanceof LanguagePicker.Holder)) {
            return;
        }
        Arrival a = arrivals.get(player.getUniqueId());
        if ((a != null && a.stage == Stage.WAIT) || menuOpen(player)) {
            event.setCancelled(true);
        }
    }

    /** {@code /language} without a choice: the menu now. Somebody who types a command has the world in front of them. */
    public void openPicker(Player player) {
        Arrival a = arrivals.get(player.getUniqueId());
        if (a != null && a.stage == Stage.WAIT) {
            a.stage = Stage.ASK;
        }
        open(player);
    }

    /** {@code /pit welcome}: the whole welcome of somebody new, again (for testing it in game). */
    public void replay(Player player) {
        welcome(player, new Arrival(Bukkit.getCurrentTick(), true));
    }

    // ------------------------------------------------------------------ the order

    private void tick() {
        long now = Bukkit.getCurrentTick();
        Iterator<Map.Entry<UUID, Arrival>> it = arrivals.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Arrival> entry = it.next();
            Arrival a = entry.getValue();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                it.remove();
                continue;
            }
            if (a.stage == Stage.WAIT) {
                Ready ready = ready(player, a, now);
                if (ready == Ready.NOT_YET) {
                    continue;
                }
                if (ready == Ready.IN && wantsLanguage(player)) {
                    a.stage = Stage.ASK;
                    open(player);
                    continue;
                }
                a.stage = Stage.DONE;
            }
            if (a.stage == Stage.ASK) {
                if (NetworkLang.get(player.getUniqueId()) != null) {
                    if (a.chosenAt < 0) {
                        a.chosenAt = now;
                    }
                    if (now - a.chosenAt < AFTER_CHOICE) {
                        continue;
                    }
                } else if (menuOpen(player)) {
                    a.menuGoneSince = -1;
                    continue;
                } else {
                    if (a.menuGoneSince < 0) {
                        a.menuGoneSince = now;
                    }
                    if (now - a.menuGoneSince < MENU_GONE) {
                        continue;
                    }
                }
            }
            it.remove();
            welcome(player, a);
        }
        if (arrivals.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    private Ready ready(Player player, Arrival a, long now) {
        long since = now - a.joined;
        if (since < EARLIEST) {
            return Ready.NOT_YET;
        }
        Word w = words.get(player.getUniqueId());
        String word = w == null ? null : w.word();
        if ("loaded".equals(word)) {
            return now - w.at() >= AFTER_LOADED ? Ready.IN : Ready.NOT_YET;
        }
        if ("declined".equals(word) || "failed".equals(word)) {
            return Ready.IN;
        }
        if ("accepted".equals(word) || "downloaded".equals(word)) {
            // the question is answered; the pack is on its way and its loading screen is still to come
            return now - w.at() >= ANSWER_MOST ? Ready.IN : Ready.NOT_YET;
        }
        // "offered" (the question is up, or was), or no word at all
        if (a.movedAt >= 0 && now - a.movedAt >= AFTER_MOVE) {
            return Ready.IN;
        }
        if (since >= MOST) {
            return "offered".equals(word) ? Ready.QUESTION_MAY_BE_UP : Ready.IN;
        }
        return Ready.NOT_YET;
    }

    private static boolean wantsLanguage(Player player) {
        return NetworkLang.available() && NetworkLang.get(player.getUniqueId()) == null;
    }

    private static boolean menuOpen(Player player) {
        return player.getOpenInventory().getTopInventory().getHolder() instanceof LanguagePicker.Holder;
    }

    private void open(Player player) {
        opening = true;
        try {
            LanguagePicker.open(player);
        } finally {
            opening = false;
        }
    }

    private void welcome(Player player, Arrival a) {
        boolean newcomer = a.firstJoin || plugin.transfer().newcomer(player);
        plugin.guide().welcome(player, newcomer);
        if (!newcomer || plugin.portals() == null || !plugin.portals().enabled()) {
            return;
        }
        if (plugin.way() != null) {
            plugin.way().lead(player);
        }
        // the title first, then the ring opens behind them
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && plugin.events() != null) {
                plugin.events().greet();
            }
        }, GREET_AFTER);
    }
}
