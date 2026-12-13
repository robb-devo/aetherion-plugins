package de.aetherion.core.api;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The two things the pack-drawn HUD puts over the whole picture instead of into a corner (Robb 2026-12-05):
 *
 * <ul>
 * <li>the film frame: while a camera film runs, a light gilded frame round the screen with a soft letterbox shade
 * ("können wir für cutscenes auch ne art eigenen rahmen nutzen? so fantasy rpg rahmen nen leichten"). Whoever puts
 * a player on a film camera says {@link #filmOpens} and, when the player gets their body back, {@link #filmCloses};
 * {@code CineCam} does both by itself.</li>
 * <li>the place banner: a place's name drawn in under the top bar for a few seconds when the player arrives
 * ("wenn locations aufploppen ... was spezielles ... out of the box"). AetherionItems raises it for the place
 * plate's names; a world with its own places can raise one with {@link #banner}.</li>
 * <li>the caption: a spoken or told line low on the screen, in the banner's hand (Robb 2026-12-05: "kann dialog
 * während ner cutscene in dem gleichen stil sein? ... bei cutscenes steht noch dieser alte nervige text"). The
 * place stays on top, the line goes to the bottom, over the film's lower shade: the two never meet, and a spoken
 * line is looked for at the bottom. {@link #caption} is what every film uses instead of a vanilla subtitle.</li>
 * </ul>
 *
 * <p>This only keeps what each player should see; AetherionItems draws it ({@code ScreenArt}). Without the
 * pack-drawn HUD nothing is shown: a film runs without its frame and the place is named on the plate as before.
 */
public final class HudStage {

    /** How long a banner lives, ticks: drawn in, held, taken away. */
    public static final int BANNER_TICKS = 96;
    /** How long the frame takes to leave after a film. */
    public static final int FILM_OUT_TICKS = 6;
    /** A film that never said it closed stops framing the screen after this long (20 minutes). */
    private static final int FILM_MAX_TICKS = 24_000;

    /**
     * A place banner: the name, a line under it (may be empty), the tick it was raised, and whether it bursts
     * (a level up: a gold ring flares out behind the name and rays turn round it).
     */
    public record Banner(String title, String subtitle, int since, boolean burst) {
        public Banner(String title, String subtitle, int since) {
            this(title, subtitle, since, false);
        }
    }

    /** A caption: who speaks (may be empty), the line, the tick it was raised, how long it lives. */
    public record Caption(String speaker, String text, int since, int ticks) {
    }

    /** Ticks a caption takes to leave; part of its life. */
    public static final int CAPTION_OUT_TICKS = 10;
    /**
     * The widest row of the caption plate, px in the game's lettering; the plate holds two rows (the first one is
     * shorter by the speaker's name). One number for the HUD that draws it (Items ScreenArt) and for {@link Spoken},
     * which tells a longer line in pieces that fit.
     */
    public static final int CAPTION_TEXT_PX = 300;

    /**
     * A scroll (2026-12-12, the big card as pack art): a sheet of paper under the top bar that unrolls, is read and
     * rolls up again by itself. {@code header} is the small line on top ("QUEST COMPLETE"), {@code title} the big
     * one, {@code rows} the lines under the rule (any length: the HUD wraps them to {@link #SCROLL_TEXT_PX} and the
     * paper grows to {@link #SCROLL_MAX_LINES} lines), {@code hint} a faded last line (how to close it early; may
     * be empty, and goes first if the paper has no room). {@code since} the tick it was raised, {@code ticks} its whole life: {@link #SCROLL_IN_TICKS} to
     * unroll, the time to read (the countdown), {@link #SCROLL_OUT_TICKS} to roll up.
     */
    public record Scroll(String header, String title, java.util.List<String> rows, String hint, int since, int ticks) {
        /** Seconds left to read at {@code age} ticks (the countdown), 0 once it rolls up. */
        public int secondsLeft(int age) {
            return Math.max(0, (ticks - SCROLL_OUT_TICKS - age + 19) / 20);
        }

        /** The share of the reading time that is left at {@code age}, 0..1. */
        public double timeLeft(int age) {
            int read = Math.max(1, ticks - SCROLL_IN_TICKS - SCROLL_OUT_TICKS);
            return Math.max(0.0, Math.min(1.0, (ticks - SCROLL_OUT_TICKS - age) / (double) read));
        }
    }

    public static final int SCROLL_IN_TICKS = 8;
    public static final int SCROLL_OUT_TICKS = 8;
    /**
     * The widest line the scroll's paper holds, px in the game's lettering. One number for everybody: the card that
     * packs its rewards into lines (Quests HudCards) and the HUD that draws them (Items ScreenArt, art in
     * gen_carrier.py: SCROLL_W 256, the paper's margins 9) read it here.
     */
    public static final int SCROLL_TEXT_PX = 220;
    /** The most lines of words under the rule (the scroll grows with them; the hint takes the last if it is free). */
    public static final int SCROLL_MAX_LINES = 5;

    private static final Map<UUID, Integer> FILM_SINCE = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FILM_GONE = new ConcurrentHashMap<>();
    private static final Map<UUID, Banner> BANNERS = new ConcurrentHashMap<>();
    private static final Map<UUID, Caption> CAPTIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, Scroll> SCROLLS = new ConcurrentHashMap<>();
    /** The pages of a scroll still to come, each with its reading ticks (see {@link #scrollPaged}). */
    private static final Map<UUID, java.util.ArrayDeque<Scroll>> PAGES = new ConcurrentHashMap<>();
    /** Pages one scroll may turn at most (more words than that are a text to cut, not a scroll to read). */
    public static final int SCROLL_MAX_PAGES = 4;

    private HudStage() {
    }

    /** {@code player} is on a film camera from now on. */
    public static void filmOpens(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        FILM_GONE.remove(id);
        if (FILM_SINCE.putIfAbsent(id, Bukkit.getCurrentTick()) == null) {
            HudCanvas.repaint(player);
        }
    }

    /** The film is over (safe to call twice, or without a film). */
    public static void filmCloses(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        if (FILM_SINCE.remove(id) != null) {
            FILM_GONE.put(id, Bukkit.getCurrentTick());
            HudCanvas.repaint(player);
        }
    }

    /** Ticks since this player's film opened, or -1 without one. */
    public static int filmAge(Player player) {
        Integer since = player == null ? null : FILM_SINCE.get(player.getUniqueId());
        if (since == null) {
            return -1;
        }
        int age = Bukkit.getCurrentTick() - since;
        if (age < 0 || age > FILM_MAX_TICKS) {
            FILM_SINCE.remove(player.getUniqueId());
            return -1;
        }
        return age;
    }

    /** Ticks since this player's film closed while its frame is still leaving, else -1. */
    public static int filmGone(Player player) {
        Integer gone = player == null ? null : FILM_GONE.get(player.getUniqueId());
        if (gone == null) {
            return -1;
        }
        int age = Bukkit.getCurrentTick() - gone;
        if (age < 0 || age >= FILM_OUT_TICKS) {
            FILM_GONE.remove(player.getUniqueId());
            return -1;
        }
        return age;
    }

    /** Raises a place banner for {@code player}: {@code title} large, {@code subtitle} (may be null) under it. */
    public static void banner(Player player, String title, String subtitle) {
        if (player == null || title == null || title.isBlank()) {
            return;
        }
        BANNERS.put(player.getUniqueId(), new Banner(title, subtitle == null ? "" : subtitle, Bukkit.getCurrentTick()));
        HudCanvas.repaint(player);
    }

    /**
     * The banner as a moment (Robb 2026-12-06, like a level up in Assassin's Creed Origins / Odyssey): the same
     * banner, and behind its name a gold ring flares out while rays turn round it.
     */
    public static void burst(Player player, String title, String subtitle) {
        if (player == null || title == null || title.isBlank()) {
            return;
        }
        BANNERS.put(player.getUniqueId(), new Banner(title, subtitle == null ? "" : subtitle, Bukkit.getCurrentTick(), true));
        HudCanvas.repaint(player);
    }

    /**
     * A place's name, said once: the banner where the pack draws the HUD, one line over the hotbar where it does not.
     * {@code subtitle} may be null; colour codes are dropped.
     */
    public static void place(Player player, String title, String subtitle) {
        if (player == null || title == null || title.isBlank()) {
            return;
        }
        String name = plain(title);
        String sub = subtitle == null ? "" : plain(subtitle);
        if (HudCanvas.draws(player)) {
            player.clearTitle();
            banner(player, name, sub);
            return;
        }
        // no pack-drawn HUD for this player (the pack is still loading): one quiet line over the hotbar, never the
        // big vanilla title (Robb 2026-12-05: "keine scheiss hässliche große schrift aufm screen")
        ActionBarLane.show(player, "§6" + name + (sub.isEmpty() ? "" : " §8· §7" + sub), 70);
    }

    // ------------------------------------------------------------------ the one door for titles

    /**
     * Anything a plugin used to send as a vanilla title goes through here (Robb 2026-12-05, standing rule: no
     * vanilla title or subtitle anywhere, one display language). A headline becomes the place card on top (its
     * subtitle the line under it); a subtitle alone becomes the caption plate at the bottom. Colours are dropped,
     * the card and the plate have one hand each.
     *
     * <p>The one thing that still goes out as a title is picture, not text: a component in one of the pack's own
     * fonts or made of its private glyphs (a vignette, a flash). Those are drawn by the pack already.
     */
    public static void title(net.kyori.adventure.audience.Audience audience, Title title) {
        if (audience == null || title == null) {
            return;
        }
        if (art(title.title()) || art(title.subtitle())) {
            // the pack's own picture: as it was meant, with its own times
            audience.showTitle(title);
            return;
        }
        Title.Times times = title.times();
        int stay = times == null ? 60 : (int) Math.max(20L, times.stay().toMillis() / 50L);
        title(audience, title.title(), title.subtitle(), stay);
    }

    /** The same from the two parts; {@code stayTicks} is how long a caption stays (a card has its own time). */
    public static void title(net.kyori.adventure.audience.Audience audience, Component title, Component subtitle,
                             int stayTicks) {
        if (audience == null) {
            return;
        }
        if (!(audience instanceof Player player)) {
            audience.forEachAudience(one -> {
                if (one instanceof Player each) {
                    title(each, title, subtitle, stayTicks);
                }
            });
            return;
        }
        if (art(title) || art(subtitle)) {
            player.showTitle(Title.title(title == null ? Component.empty() : title,
                    subtitle == null ? Component.empty() : subtitle,
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(Math.max(1, stayTicks) * 50L), Duration.ofMillis(200))));
            return;
        }
        String head = title == null ? "" : plain(PLAIN.serialize(title));
        String sub = subtitle == null ? "" : plain(PLAIN.serialize(subtitle));
        if (!head.isEmpty()) {
            place(player, head, sub);
        } else if (!sub.isEmpty()) {
            caption(player, sub, Math.max(40, stayTicks));
        }
    }

    /** The legacy call ({@code sendTitle(title, subtitle, in, stay, out)}), section-sign colours and all. */
    public static void title(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (player == null) {
            return;
        }
        title(player, title == null ? null : LegacyComponentSerializer.legacySection().deserialize(title),
                subtitle == null ? null : LegacyComponentSerializer.legacySection().deserialize(subtitle),
                Math.max(20, stay));
    }

    private static final net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer PLAIN =
            net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
    private static final net.kyori.adventure.key.Key DEFAULT_FONT = net.kyori.adventure.key.Key.key("minecraft", "default");

    /** True for a component that is the pack's picture rather than words: another font, or private-use glyphs. */
    private static boolean art(Component component) {
        if (component == null) {
            return false;
        }
        net.kyori.adventure.key.Key font = component.style().font();
        if (font != null && !font.equals(DEFAULT_FONT)) {
            return true;
        }
        if (component instanceof net.kyori.adventure.text.TextComponent text) {
            String content = text.content();
            for (int i = 0; i < content.length(); i++) {
                char c = content.charAt(i);
                if (c >= '\uE000' && c <= '\uF8FF') {
                    return true;
                }
            }
        }
        for (Component child : component.children()) {
            if (art(child)) {
                return true;
            }
        }
        return false;
    }

    /** The banner this player should see now, or null. */
    public static Banner banner(Player player) {
        Banner banner = player == null ? null : BANNERS.get(player.getUniqueId());
        if (banner == null) {
            return null;
        }
        int age = Bukkit.getCurrentTick() - banner.since();
        if (age < 0 || age >= BANNER_TICKS) {
            BANNERS.remove(player.getUniqueId());
            return null;
        }
        return banner;
    }

    /**
     * A told line low on the screen for {@code stayTicks} (plus the time it takes to come and go). Colour codes in
     * {@code text} are dropped: the caption has one hand. Where the pack does not draw the HUD for this player the
     * line goes over the hotbar instead (never the vanilla subtitle), so nothing told is lost.
     */
    public static void caption(Player player, String text, int stayTicks) {
        caption(player, null, text, stayTicks);
    }

    /** The same with a speaker's name set in front of the line in gold. */
    public static void caption(Player player, String speaker, String text, int stayTicks) {
        if (player == null || text == null) {
            return;
        }
        String line = plain(text);
        String who = speaker == null ? "" : plain(speaker);
        if (line.isEmpty()) {
            return;
        }
        int stay = Math.max(20, stayTicks);
        if (!HudCanvas.draws(player)) {
            // no pack-drawn HUD for this player: the line over the hotbar, never a vanilla subtitle
            ActionBarLane.show(player, (who.isEmpty() ? "" : "§6" + who + " §8· ") + "§f" + line, Math.min(200, stay + 20));
            return;
        }
        // a vanilla subtitle still on screen from before would stand over it
        player.clearTitle();
        CAPTIONS.put(player.getUniqueId(), new Caption(who, line, Bukkit.getCurrentTick(), 8 + stay + CAPTION_OUT_TICKS));
        HudCanvas.repaint(player);
    }

    /** The caption this player should see now, or null. */
    public static Caption caption(Player player) {
        Caption caption = player == null ? null : CAPTIONS.get(player.getUniqueId());
        if (caption == null) {
            return null;
        }
        int age = Bukkit.getCurrentTick() - caption.since();
        if (age < 0 || age >= caption.ticks()) {
            CAPTIONS.remove(player.getUniqueId());
            return null;
        }
        return caption;
    }

    /**
     * Unrolls a scroll for {@code readTicks} of reading time. False where the pack does not draw the HUD for this
     * player (the caller shows its moment the old way). Colour codes are dropped: the scroll is written in ink.
     */
    public static boolean scroll(Player player, String header, String title, java.util.List<String> rows, String hint,
                                 int readTicks) {
        return scrollPaged(player, header, title, rows, hint, readTicks) > 0;
    }

    /**
     * The same, and nothing is ever cut: words that need more than {@link #SCROLL_MAX_LINES} lines are written on
     * pages, one scroll after the other ("1/2" beside the header), the reading time shared by their lines (Robb
     * 2026-12-13: the popups "zeigen nicht alles an"). Returns the ticks from now until the last page starts to roll
     * up (0 = not shown).
     */
    public static int scrollPaged(Player player, String header, String title, java.util.List<String> rows, String hint,
                                  int readTicks) {
        if (player == null || title == null || !HudCanvas.draws(player)) {
            return 0;
        }
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (rows != null) {
            for (String row : rows) {
                String line = row == null ? "" : plain(row);
                if (!line.isEmpty()) {
                    lines.addAll(scrollWrap(line));
                }
            }
        }
        String head = header == null ? "" : plain(header);
        String name = plain(title);
        String last = hint == null ? "" : plain(hint);
        int read = Math.max(40, readTicks);
        player.clearTitle();
        UUID id = player.getUniqueId();
        PAGES.remove(id);
        int now = Bukkit.getCurrentTick();
        if (lines.size() <= SCROLL_MAX_LINES) {
            SCROLLS.put(id, new Scroll(head, name, java.util.List.copyOf(lines), last, now,
                    SCROLL_IN_TICKS + read + SCROLL_OUT_TICKS));
            HudCanvas.repaint(player);
            return SCROLL_IN_TICKS + read;
        }
        java.util.List<java.util.List<String>> pages = new java.util.ArrayList<>();
        for (int from = 0; from < lines.size() && pages.size() < SCROLL_MAX_PAGES; from += SCROLL_MAX_LINES) {
            pages.add(java.util.List.copyOf(lines.subList(from, Math.min(lines.size(), from + SCROLL_MAX_LINES))));
        }
        int written = 0;
        for (java.util.List<String> page : pages) {
            written += page.size();
        }
        java.util.ArrayDeque<Scroll> queue = new java.util.ArrayDeque<>();
        int total = 0;
        for (int i = 0; i < pages.size(); i++) {
            java.util.List<String> page = pages.get(i);
            int pageRead = Math.max(60, read * page.size() / Math.max(1, written));
            String mark = (i + 1) + "/" + pages.size();
            queue.addLast(new Scroll(head.isEmpty() ? mark : head + "  " + mark, name, page,
                    i == pages.size() - 1 ? last : "", now, SCROLL_IN_TICKS + pageRead + SCROLL_OUT_TICKS));
            total += SCROLL_IN_TICKS + pageRead + SCROLL_OUT_TICKS;
        }
        SCROLLS.put(id, queue.pollFirst());
        if (!queue.isEmpty()) {
            PAGES.put(id, queue);
        }
        HudCanvas.repaint(player);
        return total - SCROLL_OUT_TICKS;
    }

    /**
     * {@code text} broken on spaces into lines the scroll's paper holds ({@link #SCROLL_TEXT_PX}, the game's
     * lettering, not bold), the way the HUD wraps them (Items ScreenArt#wrapLines): a "·" between two parts never
     * ends or starts a line, a word wider than the paper is broken where it must.
     */
    public static java.util.List<String> scrollWrap(String text) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String rest = text == null ? "" : text.strip();
        if (rest.isEmpty()) {
            return out;
        }
        if (inkWidth(rest) <= SCROLL_TEXT_PX) {
            out.add(rest);
            return out;
        }
        StringBuilder line = new StringBuilder();
        for (String word : rest.split("\\s+")) {
            if (word.equals("·") && line.length() > 0) {
                line.append(" ·");
                continue;
            }
            while (inkWidth(word) > SCROLL_TEXT_PX) {
                if (line.length() > 0) {
                    out.add(dropSeparator(line));
                    line.setLength(0);
                }
                int n = 1;
                while (n < word.length() && inkWidth(word.substring(0, n + 1)) <= SCROLL_TEXT_PX) {
                    n++;
                }
                out.add(word.substring(0, n));
                word = word.substring(n);
            }
            String tried = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && inkWidth(tried) > SCROLL_TEXT_PX) {
                out.add(dropSeparator(line));
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(tried);
            }
        }
        if (line.length() > 0) {
            out.add(dropSeparator(line));
        }
        return out;
    }

    private static String dropSeparator(CharSequence line) {
        String text = line.toString();
        return text.endsWith(" ·") ? text.substring(0, text.length() - 2) : text;
    }

    /** px of plain text in the game's lettering; a glyph the table does not know counts nothing (as the HUD's pen). */
    static int inkWidth(String text) {
        int px = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            int advance = TextWidth.advance(cp);
            if (advance != TextWidth.UNKNOWN && advance > 0) {
                px += advance;
            }
        }
        return px;
    }

    /** The scroll this player should see now, or null. */
    public static Scroll scroll(Player player) {
        Scroll scroll = player == null ? null : SCROLLS.get(player.getUniqueId());
        if (scroll == null) {
            return null;
        }
        int age = Bukkit.getCurrentTick() - scroll.since();
        if (age < 0 || age >= scroll.ticks()) {
            SCROLLS.remove(player.getUniqueId());
            java.util.ArrayDeque<Scroll> pages = PAGES.get(player.getUniqueId());
            Scroll next = pages == null ? null : pages.pollFirst();
            if (pages != null && pages.isEmpty()) {
                PAGES.remove(player.getUniqueId());
            }
            if (next == null) {
                return null;
            }
            // the next page unrolls now
            Scroll page = new Scroll(next.header(), next.title(), next.rows(), next.hint(), Bukkit.getCurrentTick(),
                    next.ticks());
            SCROLLS.put(player.getUniqueId(), page);
            return page;
        }
        return scroll;
    }

    /** Rolls a scroll up now (the player closed it early); its pages still to come are closed with it. */
    public static void scrollEnds(Player player) {
        if (player != null) {
            PAGES.remove(player.getUniqueId());
        }
        Scroll scroll = scroll(player);
        if (scroll == null) {
            return;
        }
        int age = Bukkit.getCurrentTick() - scroll.since();
        if (age < scroll.ticks() - SCROLL_OUT_TICKS) {
            SCROLLS.put(player.getUniqueId(), new Scroll(scroll.header(), scroll.title(), scroll.rows(), scroll.hint(),
                    scroll.since(), age + SCROLL_OUT_TICKS));
            HudCanvas.repaint(player);
        }
    }

    private static String plain(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c == '§' || c == '&') && i + 1 < raw.length() && "0123456789abcdefklmnorxABCDEFKLMNORX".indexOf(raw.charAt(i + 1)) >= 0) {
                i++;
                continue;
            }
            out.append(c);
        }
        return out.toString().replace('\n', ' ').trim();
    }

    /** The player left: nothing of theirs stays. */
    public static void forget(UUID playerId) {
        if (playerId != null) {
            FILM_SINCE.remove(playerId);
            FILM_GONE.remove(playerId);
            BANNERS.remove(playerId);
            CAPTIONS.remove(playerId);
            SCROLLS.remove(playerId);
            PAGES.remove(playerId);
        }
    }
}
