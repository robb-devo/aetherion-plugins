package de.aetherion.pit.hub;

import de.aetherion.core.network.LanguagePicker;
import de.aetherion.core.network.NetworkLang;
import de.aetherion.pit.AetherionPit;

import org.bukkit.Bukkit;
import org.bukkit.Location;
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
 * <p>The pack counts as in {@link #AFTER_LOADED} ticks after "loaded" (the loading screen has faded out), at once
 * after "declined" or "failed", and {@link #ANSWER_MOST} ticks after "accepted" without "loaded" (a download that
 * hangs). After "offered" only an answer counts: the question is on the screen until the player answers it, and a
 * language menu opened now would take its place for good. Without any word (an older proxy, a word that got lost) the
 * first time the player turns their head counts, plus {@link #AFTER_LOOK} ticks: nobody can look round with a screen
 * in front of them. Walking does not count, because another player can push somebody who sits behind the question.
 * Nothing happens earlier than {@link #EARLIEST} ticks after the join, and nobody waits longer than {@link #MOST}
 * ticks; whoever may still be looking at the pack's question then gets the welcome without the language menu, so the
 * menu never covers the question.
 *
 * <p>The language menu is opened from here. On the hub Core does not ask by itself ({@code network.language-picker:
 * false}, tools/skyisle/patch_hub_config.py); where it still does, its menu is held back until the pack is in.
 * Whoever closes the menu without a choice is asked once more by Core, then left alone and welcomed in English
 * (never by the client's locale, Robb 2026-12-10).
 */
public final class HubArrival implements Listener, PluginMessageListener {

    public static final String CHANNEL = "aetherion:pack";
    /** ticks after the join before anything happens (where Core still asks by itself, its menu comes at 50) */
    private static final long EARLIEST = 52;
    /** the client says "loaded" as its loading screen starts to go: opaque one more second, faded the next */
    private static final long AFTER_LOADED = 40;
    private static final long AFTER_LOOK = 30;
    /**
     * ticks after "offered" from which a turned head means the question is gone: with the pack's question on the
     * screen nobody can look round, so whoever does has answered it, even when that answer never reached the hub
     * (playtest 2026-12-19: back from Morningbell, compass and arrows stayed away for the full {@link #MOST})
     */
    private static final long AFTER_OFFER_LOOK = 20;
    private static final long ANSWER_MOST = 20L * 90;
    private static final long MOST = 20L * 180;
    /** ticks the language menu may stay shut before the welcome comes (Core opens it once more 10 ticks after a close) */
    private static final long MENU_GONE = 16;
    /** ticks between the choice (Core's own confirmation line and sound) and the welcome */
    private static final long AFTER_CHOICE = 10;
    /** ticks between the welcome's title and the greeting's ring behind the newcomer */
    private static final long GREET_AFTER = 20;
    /** ticks after the welcome in which nothing else on the hub asks for attention (its title, the greeting's start) */
    private static final long SETTLE = 20L * 8;

    private enum Stage { WAIT, ASK, DONE }

    /** What {@link #ready} found: not yet, the pack is in, or time is up while the pack's question may still be up. */
    private enum Ready { NOT_YET, IN, QUESTION_MAY_BE_UP }

    private static final class Arrival {
        final long joined;
        final boolean firstJoin;
        Stage stage = Stage.WAIT;
        long lookedAt = -1;
        long lastLook = -1;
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
    /** when each player on the hub was welcomed */
    private final Map<UUID, Long> welcomedAt = new HashMap<>();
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
        welcomedAt.clear();
    }

    /** True once the pack is in and the language asked: nothing of the pack's own may be drawn for them before. */
    public boolean arrived(Player player) {
        return player != null && !arrivals.containsKey(player.getUniqueId());
    }

    /**
     * False until the player has been welcomed and for {@link #SETTLE} ticks after it: hints that are not about the way
     * (Wendell's) keep quiet while the pack, the language and the welcome are on screen.
     */
    public boolean settled(Player player) {
        UUID id = player.getUniqueId();
        if (arrivals.containsKey(id)) {
            return false;
        }
        Long at = welcomedAt.get(id);
        return at == null || Bukkit.getCurrentTick() - at >= SETTLE;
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
        welcomedAt.remove(id);
    }

    /**
     * The first look round: the player has the world in front of them, no screen. Only the head counts: a push from
     * another player, knockback or a fall moves somebody who sits behind the pack's question, but none turns a head.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (arrivals.isEmpty()) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getYaw() == to.getYaw() && from.getPitch() == to.getPitch()) {
            return;
        }
        Arrival a = arrivals.get(event.getPlayer().getUniqueId());
        if (a != null && a.stage == Stage.WAIT) {
            long now = Bukkit.getCurrentTick();
            if (a.lookedAt < 0) {
                a.lookedAt = now;
            }
            a.lastLook = now;
        }
    }

    /**
     * Where Core still asks the language by itself (50 ticks after the join), its menu waits until the pack is in;
     * it is opened from here then. On the hub Core leaves the question to this class, so this only guards against a
     * Core config that was not patched.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (opening || !(event.getPlayer() instanceof Player player)
                || !(event.getInventory().getHolder() instanceof LanguagePicker.Holder)) {
            return;
        }
        Arrival a = arrivals.get(player.getUniqueId());
        if (a != null && a.stage == Stage.WAIT) {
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
        if ("offered".equals(word)) {
            // the question is up until an answer comes; a menu now would take its place on the screen for good.
            // A head turned well after the offer says it is answered, even if the answer got lost on the way.
            if (a.lastLook >= w.at() + AFTER_OFFER_LOOK) {
                return Ready.IN;
            }
            return since >= MOST ? Ready.QUESTION_MAY_BE_UP : Ready.NOT_YET;
        }
        // no word for this player: an older proxy (it never spoke) or a word that got lost
        if (a.lookedAt >= 0 && now - a.lookedAt >= AFTER_LOOK) {
            return Ready.IN;
        }
        if (since >= MOST) {
            return heardAny ? Ready.QUESTION_MAY_BE_UP : Ready.IN;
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
        welcomedAt.put(player.getUniqueId(), (long) Bukkit.getCurrentTick());
        boolean newcomer = a.firstJoin || plugin.transfer().newcomer(player);
        plugin.guide().welcome(player, newcomer, plugin.transfer().midLesson(player));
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
