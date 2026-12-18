package de.aetherion.pit.hub;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.npc.FancyNpcFacade;
import de.aetherion.pit.AetherionPit;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Wendell, Official Greeter of the island (self-appointed), sits on the bench in front of the spawn (2026-11-29,
 * Robb: "one absurdly funny, ironic NPC on a bench who greets you; dialog as a bubble, right-click to continue").
 * Looking his way only shows a hint (his badge has his name); a right-click on him opens his talk field and goes on
 * to his next line, and one of those lines is about exactly that (the network's people all talk that way, so the hub teaches it in
 * passing). Once he has said it all, every click gets one of his one-liners.
 *
 * <p>His body is a FancyNpcs player in the "sitting" pose on a reserved half of the bench ({@link HubSeats}); the
 * skin is an original painting ({@code tools/skins/paint_greeter.py}) that FancyNpcs signs once (the signature is
 * kept in {@code greeter-skin.yml}, a signed copy ships with the jar). Over his head hangs the badge every NPC on the
 * network wears ({@link HubBadge}: capsule, bell, name); the talk field ({@link HubField}) grows out of it for the one
 * who talks with him, three rows a page, typed out like the talk fields elsewhere.
 *
 * <pre>
 * greeter:
 *   enabled: true
 *   seat: [16.5, 65.0, -3.5]      # near this spot: the bench half he takes
 *   badge-height: 1.6            # blocks over the seat: the badge's bottom edge (over the seated head)
 * </pre>
 */
public final class HubGreeter implements Listener {

    public static final String FANCY_NAME = "ae_hub_greeter";
    private static final String SKIN_ID = "greeter";
    private static final String SKIN_FILE = "aetherion/" + SKIN_ID + ".png";
    private static final TextColor NAME = TextColor.color(0xF5C451);
    private static final TextColor TEXT = HubPanel.TEXT;
    private static final TextColor FAINT = HubPanel.FAINT;
    /** The network's talk field: 168 px rows, three to a page, the same size as everywhere else. */
    private static final int WRAP_PX = 168;
    private static final int PAGE_ROWS = 3;
    private static final float FIELD_SCALE = 0.56f;
    private static final String CUE = "\u25BE";
    private static final String BADGE_NAME = "Wendell";
    private static final double GREET_REACH = 11.0;
    private static final double TALK_REACH = 14.0;
    private static final long IDLE_TICKS = 20L * 25;

    /** One line: English and German. */
    private record Line(String en, String de) {
    }

    private static final List<Line> SCRIPT = List.of(
            new Line("Oh! A visitor! Welcome, welcome. I'm the Official Greeter of this island. Nobody appointed me."
                    + " That's what makes it official.",
                    "Oh! Besuch! Willkommen, willkommen. Ich bin der offizielle Begrüßer dieser Insel. Ernannt hat"
                            + " mich niemand. Das macht es ja so offiziell."),
            new Line("I've been sitting on this bench since the server opened. Nobody said I could leave. Nobody said I"
                    + " couldn't, either. It's a delicate situation.",
                    "Ich sitze auf dieser Bank, seit der Server offen ist. Keiner hat gesagt, dass ich gehen darf. Keiner"
                            + " hat gesagt, dass ich nicht darf. Eine heikle Lage."),
            new Line("That big round gate over there? Adventure, glory, certain death. Probably. I wouldn't know. I have"
                    + " a bench.",
                    "Das große runde Tor da drüben? Abenteuer, Ruhm, sicherer Tod. Vermutlich. Ich weiß es nicht. Ich"
                            + " habe eine Bank."),
            new Line("A tip from a professional: right-click people and they keep talking. You've done it three times"
                    + " now. Natural talent. It goes in my report.",
                    "Ein Profi-Tipp: Wer Leute rechtsklickt, bringt sie zum Weiterreden. Du hast es jetzt dreimal"
                            + " gemacht. Naturtalent. Kommt in meinen Bericht."),
            new Line("Mind the duck in the pond. It bites. Emotionally.",
                    "Pass auf die Ente im Teich auf. Sie beißt. Emotional."),
            new Line("Off you go, then. The world won't save itself. Well. It might. I've never checked.",
                    "Na dann, los. Die Welt rettet sich nicht von selbst. Na ja. Vielleicht doch. Ich hab nie"
                            + " nachgesehen."));

    private static final List<Line> QUIPS = List.of(
            new Line("Still here. Still official.", "Noch da. Noch offiziell."),
            new Line("The bench and I have an understanding.", "Die Bank und ich, wir verstehen uns."),
            new Line("I greeted four thousand people today. Well. You. Four thousand times. In my head.",
                    "Ich habe heute viertausend Leute begrüßt. Na ja. Dich. Viertausendmal. Im Kopf."),
            new Line("If anyone asks, I was very busy.", "Falls wer fragt: Ich war sehr beschäftigt."),
            new Line("The duck has more visitors than me. I'm not jealous. I'm keeping a list.",
                    "Die Ente hat mehr Besuch als ich. Ich bin nicht neidisch. Ich führe eine Liste."),
            new Line("The crown? Made it myself. Paper. Very official paper.",
                    "Die Krone? Selbst gemacht. Papier. Sehr offizielles Papier."),
            new Line("The gate doesn't bite. That's the duck's job.", "Das Tor beißt nicht. Das ist der Job der Ente."),
            new Line("Report for today: you came, you clicked, you were wonderful. Filed.",
                    "Bericht für heute: Du kamst, du klicktest, du warst wunderbar. Abgelegt."));

    /** One conversation: which line, which page of it, how much of it is typed, its talk field. */
    private static final class Talk {
        int line;
        boolean quip;
        Line current;
        /** the line's wrapped rows, three to a page; {@code page} is the one on show */
        List<String> rows = List.of();
        int page;
        int typed;
        int length;
        boolean cueOn;
        HubField field;
        long lastTouch;
        /** his voice: the key heard last (never twice in a row) and when */
        String lastKey;
        long lastStroke = -100L;
    }

    private final AetherionPit plugin;
    private final File cacheFile;
    private final YamlConfiguration cache;
    private final Map<UUID, Talk> talks = new HashMap<>();
    /** where they got to in the script (kept for the session; the end means quips from then on) */
    private final Map<UUID, Integer> progress = new HashMap<>();
    /** who has clicked him (no hint for them any more) */
    private final Set<UUID> greeted = new HashSet<>();
    /** when each player was last told to click him */
    private final Map<UUID, Long> hinted = new HashMap<>();
    /** who sees the gold "!" on his badge now (everyone who has not clicked him yet, once their welcome is through) */
    private final Set<UUID> coinFor = new HashSet<>();
    private Location seat;
    private Object npc;
    /** the badge over his head (capsule, bell, name): Quests draws it on the other servers, the hub does it itself */
    private HubBadge.Badge badge;
    private long ticks;
    private boolean hooked;

    public HubGreeter(AetherionPit plugin) {
        this.plugin = plugin;
        this.cacheFile = new File(plugin.getDataFolder(), "greeter-skin.yml");
        YamlConfiguration loaded = cacheFile.isFile() ? YamlConfiguration.loadConfiguration(cacheFile) : new YamlConfiguration();
        try (InputStream in = plugin.getResource("greeter-skin.yml")) {
            if (in != null && !loaded.isString("value")) {
                YamlConfiguration shipped = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
                if (shipped.isString("value") && shipped.isString("signature")) {
                    loaded.set("value", shipped.getString("value"));
                    loaded.set("signature", shipped.getString("signature"));
                    // the pixels it was signed for: a repainted skin drops the shipped signature (extractSkin)
                    loaded.set("png", shipped.getString("png"));
                }
            }
        } catch (IOException ignored) {
            // nothing shipped: FancyNpcs signs the painting on this server
        }
        this.cache = loaded;
    }

    public void start() {
        if (!plugin.getConfig().getBoolean("greeter.enabled", true)) {
            return;
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        // FancyNpcs loads its own NPCs late; the bench props stand after the first seat tick
        Bukkit.getScheduler().runTaskLater(plugin, this::sitDown, 120L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 140L, 2L);
    }

    // ------------------------------------------------------------------ the body

    private void sitDown() {
        World world = Bukkit.getWorld(plugin.getConfig().getString("safe-zone.world", "world"));
        if (world == null || !FancyNpcFacade.isAvailable()) {
            return;
        }
        List<Double> c = plugin.getConfig().getDoubleList("greeter.seat");
        Location near = c.size() >= 3 ? new Location(world, c.get(0), c.get(1), c.get(2)) : new Location(world, 16.5, 65.0, -3.5);
        Location where = plugin.seats() == null ? null : plugin.seats().reserve(near);
        if (where == null) {
            plugin.getLogger().warning("Greeter: no bench near " + near.toVector() + ", he stays home.");
            return;
        }
        seat = where;
        extractSkin();
        try {
            Object manager = FancyNpcFacade.manager();
            Object old = FancyNpcFacade.getNpc(manager, FANCY_NAME);
            if (old != null) {
                FancyNpcFacade.removeFromPlayersQuiet(old);
                try {
                    FancyNpcFacade.unregister(manager, old);
                } catch (ReflectiveOperationException ignored) {
                    // never registered
                }
            }
            UUID creator = new UUID(0L, Math.abs((long) FANCY_NAME.hashCode()));
            Object data = FancyNpcFacade.createNpcData(FANCY_NAME, creator, seat.clone());
            // the badge over his head says his name (the same one every quest NPC wears), so FancyNpcs shows none
            FancyNpcFacade.invoke(data, "setDisplayName", String.class, "<empty>");
            FancyNpcFacade.invokeQuiet(data, "setType", EntityType.class, EntityType.PLAYER);
            FancyNpcFacade.invokeQuiet(data, "setShowInTab", boolean.class, false);
            FancyNpcFacade.invokeQuiet(data, "setCollidable", boolean.class, false);
            FancyNpcFacade.invokeQuiet(data, "setTurnToPlayer", boolean.class, false);
            FancyNpcFacade.applyVisibility(data, 48);
            skin(data);
            sitting(data);
            npc = FancyNpcFacade.adapt(data);
            FancyNpcFacade.invokeQuiet(npc, "setSaveToFile", boolean.class, false);
            FancyNpcFacade.create(npc);
            FancyNpcFacade.register(manager, npc);
            FancyNpcFacade.spawnForAll(npc);
            HubBadge.purge(seat.getWorld());
            placeBadge();
            hookClicks();
            plugin.getLogger().info("Greeter: Wendell sits at " + seat.getBlockX() + " " + seat.getBlockY() + " " + seat.getBlockZ() + ".");
        } catch (Throwable t) {
            plugin.getLogger().warning("Greeter could not sit down: " + t);
        }
    }

    /** The FancyNpcs "pose" attribute: a player body sits (it rides an invisible display). */
    private static void sitting(Object data) {
        try {
            Object api = FancyNpcFacade.plugin();
            Object attributes = api.getClass().getMethod("getAttributeManager").invoke(api);
            Object pose = attributes.getClass().getMethod("getAttributeByName", EntityType.class, String.class)
                    .invoke(attributes, EntityType.PLAYER, "pose");
            if (pose != null) {
                data.getClass().getMethod("addAttribute", pose.getClass(), String.class).invoke(data, pose, "sitting");
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // an older FancyNpcs: he stands beside his bench
        }
    }

    public void remove() {
        for (Talk talk : talks.values()) {
            if (talk.field != null) {
                talk.field.kill();
            }
        }
        talks.clear();
        if (badge != null) {
            badge.remove();
            badge = null;
        }
        if (npc == null || !FancyNpcFacade.isAvailable()) {
            return;
        }
        try {
            FancyNpcFacade.removeFromPlayersQuiet(npc);
            FancyNpcFacade.unregister(FancyNpcFacade.manager(), npc);
        } catch (Throwable ignored) {
            // FancyNpcs went down first
        }
        npc = null;
    }

    // ------------------------------------------------------------------ his face

    private void extractSkin() {
        Plugin fancy = Bukkit.getPluginManager().getPlugin(FancyNpcFacade.PLUGIN_NAME);
        if (fancy == null) {
            return;
        }
        File out = new File(new File(fancy.getDataFolder(), "skins"), SKIN_FILE);
        try (InputStream in = plugin.getResource("skins/" + SKIN_ID + ".png")) {
            if (in == null) {
                return;
            }
            byte[] bytes = in.readAllBytes();
            if (!out.getParentFile().isDirectory() && !out.getParentFile().mkdirs()) {
                return;
            }
            if (!out.isFile() || !java.util.Arrays.equals(Files.readAllBytes(out.toPath()), bytes)) {
                Files.write(out.toPath(), bytes);
            }
            String hash = Integer.toHexString(java.util.Arrays.hashCode(bytes));
            if (cache.isString("value") && !hash.equals(cache.getString("png", hash))) {
                // repainted: the old signature belongs to the old pixels
                cache.set("value", null);
                cache.set("signature", null);
            }
            cache.set("png", hash);
        } catch (IOException ex) {
            plugin.getLogger().warning("Greeter skin: " + ex.getMessage());
        }
    }

    private void skin(Object data) {
        try {
            Class<?> variantClass = Class.forName("de.oliver.fancynpcs.api.skins.SkinData$SkinVariant");
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object variant = Enum.valueOf((Class) variantClass.asSubclass(Enum.class), "AUTO");
            Class<?> skinDataClass = Class.forName("de.oliver.fancynpcs.api.skins.SkinData");
            Object skin;
            String value = cache.getString("value");
            String signature = cache.getString("signature");
            if (value != null && signature != null) {
                skin = skinDataClass.getConstructor(String.class, variantClass, String.class, String.class)
                        .newInstance(SKIN_FILE, variant, value, signature);
            } else {
                Object api = FancyNpcFacade.plugin();
                Object manager = api.getClass().getMethod("getSkinManager").invoke(api);
                skin = manager.getClass().getMethod("getByFile", String.class, variantClass).invoke(manager, SKIN_FILE, variant);
                if (skin == null) {
                    listenForSkin();
                    return;
                }
                remember(skin);
            }
            data.getClass().getMethod("setSkinData", skinDataClass).invoke(data, skin);
            if (!Boolean.TRUE.equals(skin.getClass().getMethod("hasTexture").invoke(skin))) {
                listenForSkin();
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            plugin.getLogger().fine("Greeter skin not applied: " + ex);
        }
    }

    private void remember(Object skin) {
        try {
            Object value = skin.getClass().getMethod("getTextureValue").invoke(skin);
            Object signature = skin.getClass().getMethod("getTextureSignature").invoke(skin);
            if (value instanceof String v && signature instanceof String s && !v.isBlank() && !s.isBlank()) {
                cache.set("value", v);
                cache.set("signature", s);
                String text = cache.saveToString();
                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                    try {
                        Files.writeString(cacheFile.toPath(), text, StandardCharsets.UTF_8);
                    } catch (IOException ex) {
                        plugin.getLogger().warning("Could not save greeter-skin.yml: " + ex.getMessage());
                    }
                });
            }
        } catch (ReflectiveOperationException ignored) {
            // not signed yet
        }
    }

    private boolean listening;

    /** FancyNpcs tells when the upload came back signed: then he gets his face (and keeps it). */
    private void listenForSkin() {
        if (listening) {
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
                    Object id = event.getClass().getMethod("getId").invoke(event);
                    if (id == null || !String.valueOf(id).contains(SKIN_ID)) {
                        return;
                    }
                    Object skin = event.getClass().getMethod("getSkin").invoke(event);
                    if (skin != null) {
                        remember(skin);
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            remove();
                            sitDown();
                        });
                    }
                } catch (ReflectiveOperationException ignored) {
                    // a different FancyNpcs: the face comes with the next restart
                }
            };
            Bukkit.getPluginManager().registerEvent(eventClass, new Listener() {
            }, EventPriority.MONITOR, executor, plugin, false);
        } catch (ClassNotFoundException ignored) {
            // no skin events in this FancyNpcs
        }
    }

    // ------------------------------------------------------------------ clicks

    private void hookClicks() {
        if (hooked) {
            return;
        }
        try {
            Class<? extends Event> eventClass = FancyNpcFacade.interactEventClass();
            EventExecutor executor = (listener, event) -> {
                try {
                    FancyNpcFacade.Interact click = FancyNpcFacade.readInteract(event);
                    if (click.player() == null || !FANCY_NAME.equals(click.name())) {
                        return;
                    }
                    FancyNpcFacade.cancel(event);
                    Player player = click.player();
                    if (Bukkit.isPrimaryThread()) {
                        clicked(player);
                    } else {
                        Bukkit.getScheduler().runTask(plugin, () -> clicked(player));
                    }
                } catch (ReflectiveOperationException ignored) {
                    // a click we cannot read
                }
            };
            Bukkit.getPluginManager().registerEvent(eventClass, new Listener() {
            }, EventPriority.NORMAL, executor, plugin, false);
            hooked = true;
        } catch (ClassNotFoundException ex) {
            plugin.getLogger().warning("FancyNpcs has no interact event: Wendell cannot be clicked.");
        }
    }

    /** A click on Wendell (FancyNpcs, or the test rig's {@code /pit hubtest <player> greeter}). */
    public void clicked(Player player) {
        if (!player.isOnline() || seat == null) {
            return;
        }
        greeted.add(player.getUniqueId());
        Talk talk = talks.get(player.getUniqueId());
        if (talk != null && talk.typed < talk.length) {
            // a click while he types: the whole page at once
            talk.typed = talk.length;
            render(player, talk);
            return;
        }
        if (talk != null && talk.field != null && talk.field.valid() && morePages(talk)) {
            // the rest of the same line on the next page
            talk.page++;
            startPage(player, talk);
            opening(player, talk);
            return;
        }
        int at = progress.getOrDefault(player.getUniqueId(), -1);
        if (talk != null && !talk.quip) {
            at = talk.line + 1;
        }
        if (at < 0) {
            at = 0;
        }
        if (at >= SCRIPT.size()) {
            say(player, QUIPS.get(ThreadLocalRandom.current().nextInt(QUIPS.size())), -1, true);
            return;
        }
        say(player, SCRIPT.get(at), at, false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Talk talk = talks.remove(id);
        if (talk != null && talk.field != null) {
            talk.field.kill();
        }
        greeted.remove(id);
        hinted.remove(id);
    }

    // ------------------------------------------------------------------ talking

    private void say(Player player, Line line, int index, boolean quip) {
        Talk talk = talks.computeIfAbsent(player.getUniqueId(), id -> new Talk());
        talk.current = line;
        talk.line = index;
        talk.quip = quip;
        talk.rows = wrap(HubHolograms.german(player) ? line.de() : line.en());
        talk.page = 0;
        if (!quip) {
            progress.put(player.getUniqueId(), index);
        }
        boolean fresh = talk.field == null || !talk.field.valid();
        if (fresh) {
            talk.field = openField(player);
        }
        if (talk.field == null) {
            talks.remove(player.getUniqueId());
            return;
        }
        startPage(player, talk);
        if (fresh) {
            talk.field.bloom();
        }
        opening(player, talk);
    }

    /** The field grows out of his badge, for this reader only. Null when there is no badge or no room for it. */
    private HubField openField(Player player) {
        if (badge == null || !badge.valid()) {
            placeBadge();
        }
        if (badge == null) {
            return null;
        }
        return HubField.open(plugin, player, badgeAnchor(), FIELD_SCALE, NAME, badge.widthPx());
    }

    /** A new page: sized once on the fully typed text, then typed out. */
    private void startPage(Player player, Talk talk) {
        List<String> rows = pageRows(talk);
        talk.typed = 0;
        talk.length = 0;
        int widest = 0;
        for (int i = 0; i < rows.size(); i++) {
            String row = rows.get(i);
            talk.length += row.length();
            // the last row carries the cue (drawn in the ink when it isn't needed), so the box never changes
            widest = Math.max(widest, HubBadge.width(i == rows.size() - 1 ? row + " " + CUE : row));
        }
        talk.lastTouch = ticks;
        talk.field.content(pageText(talk), widest, Math.max(1, rows.size()));
    }

    private List<String> pageRows(Talk talk) {
        int from = Math.min(talk.rows.size(), talk.page * PAGE_ROWS);
        return talk.rows.subList(from, Math.min(talk.rows.size(), from + PAGE_ROWS));
    }

    private boolean morePages(Talk talk) {
        return (talk.page + 1) * PAGE_ROWS < talk.rows.size();
    }

    private boolean moreToCome(Talk talk) {
        return morePages(talk) || !talk.quip && talk.line >= 0 && talk.line < SCRIPT.size() - 1;
    }

    /** The page typed so far (the rest in the field's own ink), then the cue when there is more. */
    private Component pageText(Talk talk) {
        TextColor ink = HubField.inkText(NAME);
        List<String> rows = pageRows(talk);
        int left = talk.typed;
        Component out = Component.empty();
        for (int i = 0; i < rows.size(); i++) {
            String part = rows.get(i);
            int shown = Math.max(0, Math.min(part.length(), left));
            left -= part.length();
            Component row = Component.text(part.substring(0, shown), TEXT);
            if (shown < part.length()) {
                row = row.append(Component.text(part.substring(shown), ink));
            }
            if (i == rows.size() - 1) {
                boolean cue = talk.typed >= talk.length && moreToCome(talk);
                row = row.append(Component.text(" " + CUE,
                        !cue ? ink : talk.cueOn ? NAME : HubBadge.mix(NAME, FAINT, 0.55)));
            }
            out = i == 0 ? row : out.append(Component.newline()).append(row);
        }
        return out;
    }

    /*
     * Wendell's voice (round islewalk). Robb, 2026-12-18, on the NPCs' old voice: "voll animal crossing like" - he
     * wanted something like pressing a very high-end keyboard that one always likes to listen to. So Wendell types like
     * the NPCs on the islands, with the pack's soft key strokes (aetherion:npc.key.*, AetherionItems/tools/
     * gen_npc_voice.py) instead of note-block ticks and bips: a stroke on a new word, a loop's rest after each, never
     * the same key twice in a row, a little pitch wobble; a sentence closes on the soft space bar, quieter and lower
     * (higher for a question). From his seat to this player only, on the master volume (a Voice/Speech slider at 0 % silenced it); the keys fade out ten
     * blocks away. The islands' fuller rhythm is Quests' NpcVoice (these are its warm keys and volume); Pit does not
     * depend on Quests.
     */
    private static final String[] KEYS = {
            "aetherion:npc.key.cherry", "aetherion:npc.key.felt", "aetherion:npc.key.bamboo"};
    private static final String SPACE_KEY = "aetherion:npc.key.space";
    private static final float VOICE_VOLUME = 0.34f;

    /** A line or a page of it begins: one opening stroke. */
    private void opening(Player player, Talk talk) {
        stroke(player, talk, false, VOICE_VOLUME * 1.12f, 1.02f);
    }

    /** The typing showed characters {@code before} to {@code talk.typed} of the page: a stroke if the rhythm wants one. */
    private void voice(Player player, Talk talk, int before) {
        boolean word = false;
        char close = 0;
        int at = 0;
        for (String row : pageRows(talk)) {
            for (int i = 0; i < row.length(); i++, at++) {
                if (at < before || at >= talk.typed) {
                    continue;
                }
                char c = row.charAt(i);
                if (Character.isLetterOrDigit(c) && (i == 0 || row.charAt(i - 1) == ' ')) {
                    word = true;
                } else if (c == '.' || c == '!' || c == '?') {
                    close = c;
                }
            }
        }
        boolean end = close != 0 || talk.typed >= talk.length;
        // a loop is two ticks: a word's stroke waits a loop after the one before, a closing stroke does not
        if (!end && (!word || ticks - talk.lastStroke <= 2)) {
            return;
        }
        if (end) {
            stroke(player, talk, true, VOICE_VOLUME * 0.62f, close == '?' ? 1.08f : 0.93f);
        } else {
            stroke(player, talk, false, VOICE_VOLUME * (0.85f + 0.12f * ThreadLocalRandom.current().nextFloat()), 1.0f);
        }
    }

    private void stroke(Player player, Talk talk, boolean close, float volume, float pitch) {
        String key = close && !SPACE_KEY.equals(talk.lastKey) ? SPACE_KEY : null;
        while (key == null || key.equals(talk.lastKey)) {
            key = KEYS[ThreadLocalRandom.current().nextInt(KEYS.length)];
        }
        talk.lastKey = key;
        talk.lastStroke = ticks;
        float wobble = 1.0f + (ThreadLocalRandom.current().nextFloat() * 2.0f - 1.0f) * 0.035f;
        player.playSound(seat, key, SoundCategory.MASTER, volume, pitch * wobble);
    }

    private void render(Player player, Talk talk) {
        if (talk.field != null && talk.field.valid()) {
            talk.field.body(pageText(talk));
        }
    }

    /** Word wrap to the field's width (default font widths from Core). */
    private static List<String> wrap(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String trial = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && HubBadge.width(trial) > WRAP_PX) {
                out.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(trial);
            }
        }
        if (line.length() > 0) {
            out.add(line.toString());
        }
        return out;
    }

    // ------------------------------------------------------------------ his badge

    /** The badge's origin: right over the head of the seated body (config {@code greeter.badge-height}). */
    private Location badgeAnchor() {
        return seat.clone().add(0, plugin.getConfig().getDouble("greeter.badge-height", 1.6), 0);
    }

    private void placeBadge() {
        if (seat == null) {
            return;
        }
        if (badge != null) {
            badge.remove();
        }
        coinFor.clear();
        try {
            badge = HubBadge.spawn(badgeAnchor(), BADGE_NAME, NAME, HubBadge.EMBLEM_BELL);
        } catch (RuntimeException ex) {
            badge = null;
            plugin.getLogger().warning("Greeter: his badge could not be drawn: " + ex.getMessage());
        }
    }

    /**
     * The gold "!" on his badge, the network's sign for "this one has something for you" (Robb 2026-12-02: Wendell
     * needs a sign that he can be talked to): for everyone who has not clicked him yet, not during their welcome and
     * not while his field is open for them. It breathes slowly.
     */
    private void coins(World world) {
        if (badge == null || !badge.valid()) {
            return;
        }
        Set<UUID> still = new HashSet<>();
        for (Player player : world.getPlayers()) {
            UUID id = player.getUniqueId();
            boolean want = !greeted.contains(id) && !talks.containsKey(id)
                    && (plugin.arrival() == null || plugin.arrival().settled(player));
            if (want) {
                still.add(id);
                if (!coinFor.contains(id)) {
                    badge.showCoin(plugin, player);
                }
            } else if (coinFor.contains(id)) {
                badge.hideCoin(plugin, player);
            }
        }
        coinFor.clear();
        coinFor.addAll(still);
        if (!still.isEmpty() && ticks % 20 == 0) {
            badge.breathe();
        }
    }

    // ------------------------------------------------------------------ every two ticks

    private void tick() {
        ticks += 2;
        if (seat == null) {
            return;
        }
        World world = seat.getWorld();
        // typing: about thirty letters a second, a little babble now and then
        for (Map.Entry<UUID, Talk> entry : new ArrayList<>(talks.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Talk talk = entry.getValue();
            if (player == null || !player.isOnline() || player.getWorld() != world
                    || player.getLocation().distanceSquared(seat) > TALK_REACH * TALK_REACH
                    || ticks - talk.lastTouch > IDLE_TICKS && talk.typed >= talk.length) {
                if (talk.field != null) {
                    talk.field.collapse();
                }
                talks.remove(entry.getKey());
                continue;
            }
            boolean cueOn = (ticks / 10) % 2 == 0;
            if (cueOn != talk.cueOn) {
                // the cue breathes while there is more to come
                talk.cueOn = cueOn;
                if (talk.typed >= talk.length && moreToCome(talk)) {
                    render(player, talk);
                }
            }
            if (talk.typed < talk.length) {
                int before = talk.typed;
                talk.typed = Math.min(talk.length, talk.typed + 3);
                talk.lastTouch = ticks;
                render(player, talk);
                voice(player, talk, before);
            } else if (talk.quip && ticks - talk.lastTouch > 20L * 7) {
                if (morePages(talk)) {
                    talk.page++;
                    startPage(player, talk);
                } else {
                    talk.field.collapse();
                    talks.remove(entry.getKey());
                }
            }
        }
        if (ticks % 40 == 0 && (badge == null || !badge.valid())) {
            placeBadge();
        }
        // a hint, not a speech: whoever looks his way (and hasn't clicked him yet) is told to click him
        if (ticks % 10 != 0) {
            return;
        }
        coins(world);
        for (Player player : world.getPlayers()) {
            UUID id = player.getUniqueId();
            if (greeted.contains(id) || talks.containsKey(id) || ticks - hinted.getOrDefault(id, -1000L) < 80) {
                continue;
            }
            // not over the pack's question, the language menu or the welcome (whose bar points to the moon gate)
            if (plugin.arrival() != null && !plugin.arrival().settled(player)) {
                continue;
            }
            Location eye = player.getEyeLocation();
            if (eye.distanceSquared(seat) > GREET_REACH * GREET_REACH) {
                continue;
            }
            Vector to = seat.toVector().add(new Vector(0, 1.0, 0)).subtract(eye.toVector());
            if (to.lengthSquared() < 1.0e-4 || eye.getDirection().dot(to.normalize()) < 0.82) {
                continue;
            }
            hinted.put(id, ticks);
            boolean de = HubHolograms.german(player);
            ActionBarLane.show(player, Component.text(de ? "Rechtsklick: sprich mit Wendell" : "Right-click Wendell to talk",
                    NAME));
        }
    }
}
