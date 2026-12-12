package de.aetherion.core.api;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * The Journal's pages move (2026-12-12; Robb: "smoothe Übergänge", "alles soll interaktiv wirken", "einmal das ganze
 * Journal so smooth animieren"). Every page of the book kit (Journal, its sub-menus, the DEV menu) is one inventory
 * title; this rewrites it on its way to the client.
 *
 * <p><b>A page of the book</b> ({@link JournalPage} keeps it as data, {@link PageMeta}) is drawn again for the
 * window it arrives in: from the page that window showed and the page that comes, {@link Change#between} picks the
 * motion (a ribbon turns the page, a line unfolds its sub-page, Back folds it shut, a tab glides, a page drawn
 * again only fades in what is new), what is on both pages stays as it is, what leaves fades out, and a German
 * reader gets the plate and the way in German ({@link #reader}). Numbers and shader: {@code
 * AetherionItems/tools/journal_anim.py}.
 *
 * <p><b>Any other title of the kit</b> (a page without a token)
 * <ul>
 * <li>lets the lines and captions that are <b>new</b> on the page fade in (ink that was already on the page the
 * player came from stays as it is, so a page that only redraws, or opens again after a click, does not flicker;
 * after the player closed the book everything is new again), and</li>
 * <li>lets the call ring (what a lesson wants clicked) breathe, and</li>
 * <li>keeps vanilla's "Inventory" label behind the page: every colour of the title becomes its page colour (the same
 * to the eye, one bit off), which the text shader draws one unit nearer, the way the skill pages do it.</li>
 * </ul>
 * It only recolours: a glyph whose colour carries a role and the game tick is faded by the pack's text shader
 * ({@code AetherionItems/tools/tree_anim.py}, the skill pages' transitions). Advances, fonts and texts stay, so the
 * layout cannot move. A title this does not understand goes out untouched; the skill pages mark themselves and are
 * left alone. Clients without the shader's clock (newer versions) show the last frame at once.
 *
 * <p>The numbers (the marker reds, the roles) are AetherionItems' ({@code skilltree-art.json}); it hands them over
 * with {@link #configure}. Until then, and without ProtocolLib, nothing happens.
 */
public final class PageMotion implements Listener {

    /**
     * The text shader's numbers.
     *
     * @param reds   the reds that mark a moving glyph, in the shader's order
     * @param ticks  the clock's length in game ticks
     * @param fadeIn the role "fades in, drawn in this ink" by the ink's RGB as the Journal writes it
     * @param pulse  the role "breathes, in the art's own colours"
     * @param lift   the page colour of every colour a kit page is drawn in (white for its art, the inks), by RGB;
     *               empty: the label stays where vanilla draws it
     */
    public record Table(int[] reds, int ticks, Map<Integer, Integer> fadeIn, int pulse, Map<Integer, Integer> lift,
                        Journal journal) {

        public Table(int[] reds, int ticks, Map<Integer, Integer> fadeIn, int pulse) {
            this(reds, ticks, fadeIn, pulse, Map.of(), null);
        }

        public Table(int[] reds, int ticks, Map<Integer, Integer> fadeIn, int pulse, Map<Integer, Integer> lift) {
            this(reds, ticks, fadeIn, pulse, lift, null);
        }

        /** The colour of a glyph with {@code role} on a page sent at game tick {@code tick}. */
        TextColor mark(int role, long tick) {
            int n = role * ticks + (int) Math.floorMod(tick, (long) ticks);
            return TextColor.color(reds[n >> 16], (n >> 8) & 255, n & 255);
        }

        boolean marked(TextColor colour) {
            for (int red : reds) {
                if (red == colour.red()) {
                    return true;
                }
            }
            if (journal != null) {
                for (int red : journal.reds()) {
                    if (red == colour.red()) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    /**
     * The Journal's own motions ({@code journal-art.json}, tools/journal_anim.py): a role is a motion and a tint.
     *
     * @param reds      the reds that mark a glyph of the Journal's table, in the shader's order
     * @param tintSlots tints per motion
     * @param tints     a tint's index by the RGB the page is written in (white: the art's own colours)
     * @param motions   a motion's index by its name ("in", "out", "unfold", "fold", "glide_l", "glide_r",
     *                  "turn_f", "turn_b", "ghost_f", "ghost_b", "ride_f", "ride_b")
     * @param sheetF    the role of the turning sheet, forwards
     * @param sheetB    and backwards
     */
    public record Journal(int[] reds, int ticks, int tintSlots, Map<Integer, Integer> tints,
                          Map<String, Integer> motions, int sheetF, int sheetB) {

        TextColor mark(int role, long tick) {
            int n = role * ticks + (int) Math.floorMod(tick, (long) ticks);
            return TextColor.color(reds[n >> 16], (n >> 8) & 255, n & 255);
        }

        /** The colour of a glyph written in {@code rgb} that does {@code motion}; null for an ink without a tint. */
        TextColor mark(String motion, int rgb, long tick) {
            Integer index = motions.get(motion);
            Integer tint = tints.get(rgb);
            return index == null || tint == null ? null : mark(index * tintSlots + tint, tick);
        }
    }

    /** How a page of the book follows the page a window showed. */
    enum Change {
        /** The book opens: the page unfolds from the spine. */
        OPEN("unfold"),
        /** A ribbon further right: the page turns forwards. */
        TURN_F("turn_f"),
        TURN_B("turn_b"),
        /** A page deeper: it unfolds from the spine. */
        UNFOLD("unfold"),
        /** Back, one level up: the page underneath shows from the outer edges inwards. */
        FOLD("fold"),
        /** A neighbour to the right (a tab, the next page): it glides in from the right. */
        GLIDE_L("glide_l"),
        GLIDE_R("glide_r"),
        /** The same page again: only what is new on it fades in. */
        REDRAW("in");

        final String motion;

        Change(String motion) {
            this.motion = motion;
        }

        static Change between(Seen before, PageMeta.Page next) {
            if (before != null && before.deep()) {
                return FOLD;
            }
            PageMeta.Page was = before == null ? null : before.page();
            if (was == null) {
                return OPEN;
            }
            List<String> from = was.path();
            List<String> to = next.path();
            if (from.equals(to)) {
                return REDRAW;
            }
            if (was.spread() && next.spread()) {
                if (was.window() || next.window()) {
                    // one page with the bookmarks beside it: nothing to turn over, the chapter glides in
                    return next.order() >= was.order() ? GLIDE_L : GLIDE_R;
                }
                return next.order() >= was.order() ? TURN_F : TURN_B;
            }
            int common = 0;
            while (common < from.size() && common < to.size() && from.get(common).equals(to.get(common))) {
                common++;
            }
            if (common == from.size()) {
                return UNFOLD;
            }
            if (common == to.size()) {
                return FOLD;
            }
            if (from.size() == to.size() && common == from.size() - 1) {
                int a = was.order();
                int b = next.order();
                if (a < 0 || b < 0 || a == b) {
                    a = number(from.get(common));
                    b = number(to.get(common));
                }
                return b < a ? GLIDE_R : GLIDE_L;
            }
            return to.size() < from.size() ? FOLD : UNFOLD;
        }

        /** The last number in {@code word} ("page 12"), or -1. */
        private static int number(String word) {
            int end = word.length();
            while (end > 0 && !Character.isDigit(word.charAt(end - 1))) {
                end--;
            }
            int start = end;
            while (start > 0 && Character.isDigit(word.charAt(start - 1)) && end - start < 6) {
                start--;
            }
            return start == end ? -1 : Integer.parseInt(word.substring(start, end));
        }
    }

    /**
     * What a window showed last: a page of the book, a page deeper than the book knows ({@code deep}: the skill
     * trees, which draw themselves), or the words of a kit page without a token.
     */
    record Seen(PageMeta.Page page, boolean deep, Set<String> shown) {
        static final Seen NOTHING = new Seen(null, false, Set.of());
        static final Seen DEEP = new Seen(null, true, Set.of());
    }

    /**
     * How a page is drawn this time. {@link JournalPage} asks it for the colour of everything it writes; a colour
     * of the shader's table makes the glyph move, null leaves it out.
     */
    static final class Brush {
        private enum Mode { STILL, ART_ONLY, MOVING, LEAVING }

        private final Mode mode;
        private final Table numbers;
        private final Change change;
        private final PageMeta.Page before;
        /** MOVING: what the page before showed. LEAVING: what the page that comes shows. */
        private final Set<String> kept;
        private final Set<String> coming;
        private final long tick;
        private final Brush owner;
        /** Everything the page drawn with this brush shows. */
        final Set<String> keys = new HashSet<>();
        boolean moved;

        private Brush(Mode mode, Table numbers, Change change, PageMeta.Page before, Set<String> kept,
                      Set<String> coming, long tick, Brush owner) {
            this.mode = mode;
            this.numbers = numbers;
            this.change = change;
            this.before = before;
            this.kept = kept;
            this.coming = coming;
            this.tick = tick;
            this.owner = owner;
        }

        /** The page as it stands. */
        static Brush still() {
            return new Brush(Mode.STILL, null, null, null, Set.of(), Set.of(), 0, null);
        }

        /** The page's art without its words (a legacy title has no fonts). */
        static Brush artOnly() {
            return new Brush(Mode.ART_ONLY, null, null, null, Set.of(), Set.of(), 0, null);
        }

        static Brush moving(Table numbers, Change change, PageMeta.Page before, Set<String> had, Set<String> has,
                            long tick) {
            return new Brush(Mode.MOVING, numbers, change, before, had, has, tick, null);
        }

        private TextColor role(String motion, int rgb) {
            TextColor colour = numbers.journal().mark(motion, rgb, tick);
            if (colour != null) {
                (owner == null ? this : owner).moved = true;
            }
            return colour;
        }

        /** The page the window showed, while this one moves in. */
        PageMeta.Page before() {
            return mode == Mode.MOVING ? before : null;
        }

        /** 1: the page turns forwards, -1: backwards, 0: it does not turn. */
        int turn() {
            if (mode != Mode.MOVING || before == null) {
                return 0;
            }
            return change == Change.TURN_F ? 1 : change == Change.TURN_B ? -1 : 0;
        }

        /** The brush for what the page before wrote, or null when nothing of it is drawn. */
        Brush leaving() {
            if (mode != Mode.MOVING || before == null || turn() != 0) {
                return null;
            }
            return new Brush(Mode.LEAVING, numbers, change, null, coming, Set.of(), tick, this);
        }

        /** A piece of the page's own art (a mark, the plate, a ribbon). */
        TextColor art(String key) {
            return ink(JournalPage.WHITE.value(), key, true);
        }

        /** Words in {@code rgb}. */
        TextColor ink(int rgb, String key) {
            return ink(rgb, key, false);
        }

        private TextColor ink(int rgb, String key, boolean art) {
            keys.add(key);
            switch (mode) {
                case ART_ONLY:
                    return art ? JournalPage.WHITE : null;
                case MOVING: {
                    if (kept.contains(key)) {
                        break;
                    }
                    TextColor colour = role(change.motion, rgb);
                    if (colour != null) {
                        return colour;
                    }
                    break;
                }
                case LEAVING:
                    return kept.contains(key) ? null : role("out", rgb);
                default:
                    break;
            }
            return art ? JournalPage.WHITE : TextColor.color(rgb);
        }

        /**
         * The title plate. Plates differ in width, so a plate is never wiped or moved (half of one beside half of
         * another reads as a glitch): the old one fades out and the new one in, whatever the page does.
         */
        TextColor plate(String key) {
            keys.add(key);
            switch (mode) {
                case MOVING:
                    if (!kept.contains(key)) {
                        TextColor colour = role("in", JournalPage.WHITE.value());
                        if (colour != null) {
                            return colour;
                        }
                    }
                    break;
                case LEAVING:
                    return kept.contains(key) ? null : role("out", JournalPage.WHITE.value());
                default:
                    break;
            }
            return JournalPage.WHITE;
        }

        /** On a page turn: the plate of the spread that goes ({@code in} false) or comes. */
        TextColor fading(boolean in) {
            return role(in ? "in" : "out", JournalPage.WHITE.value());
        }

        /** The call ring: it breathes (the skill pages' role). */
        TextColor ring() {
            if (mode != Mode.MOVING) {
                return JournalPage.WHITE;
            }
            moved = true;
            return numbers.mark(numbers.pulse(), tick - PULSE_HEAD);
        }

        /** On a page turn: what stays where it is until the sheet lands on it. */
        TextColor ghost(int rgb) {
            return role(turn() > 0 ? "ghost_f" : "ghost_b", rgb);
        }

        /** On a page turn: what rides the sheet (the old page on its front, the new one on its back). */
        TextColor ride(int rgb) {
            return role(turn() > 0 ? "ride_f" : "ride_b", rgb);
        }

        /** On a page turn: what the sheet uncovers, written behind its edge. */
        TextColor reveal(int rgb) {
            TextColor colour = role(turn() > 0 ? "turn_f" : "turn_b", rgb);
            return colour != null ? colour : TextColor.color(rgb);
        }

        /** The turning sheet itself. */
        TextColor sheet() {
            moved = true;
            return numbers.journal().mark(turn() > 0 ? numbers.journal().sheetF() : numbers.journal().sheetB(), tick);
        }
    }

    /**
     * A title as it goes out: what is on the page now, whether anything on it moves, and the same page with nothing
     * moving ({@code still}, sent once the motion is over).
     */
    record Marked(Component title, Set<String> shown, boolean moved, Component still, PageMeta.Page page) {

        Marked(Component title, Set<String> shown, boolean moved, Component still) {
            this(title, shown, moved, still, null);
        }

        /** What the window shows from now on. */
        Seen seen() {
            return new Seen(page, false, shown);
        }
    }

    /** A page that moved is sent again after this long: the shader's clock wraps after {@link Table#ticks}. */
    static final long SETTLE_TICKS = 6_000L;
    /** A breathing glyph starts this many ticks in the past, so it is there at once. */
    static final long PULSE_HEAD = 20L;

    private static final Key SKILL_FONT = Key.key("aetherion", "skilltree");
    private static final Key DEFAULT_FONT = Key.key("minecraft", "default");
    /** The kit's call rings: six container rows, three inventory rows and the hotbar (gen_journal_art.py CALL). */
    private static final int CALL_FIRST = 0xE4C0;
    private static final int CALL_LAST = 0xE4C9;
    private static final int WHITE = 0xFFFFFF;

    private static volatile Table table;
    private static volatile UnaryOperator<String> german;
    private static volatile boolean installed;
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    /** One player's last page. */
    private static final class State {
        /** The page the player looks at; {@link Seen#NOTHING} once the player closed it. */
        Seen seen = Seen.NOTHING;
        int serial;
    }

    private PageMotion() {
    }

    /** The shader's numbers; null switches the motion off. */
    public static void configure(Table numbers) {
        table = numbers;
    }

    /**
     * The plate and the way of a sub-page in German, word by word ("Workshop" -> "Werkstatt"); the pages themselves
     * are drawn without a reader. Null: every reader gets the page's own words.
     */
    public static void reader(UnaryOperator<String> germanWords) {
        german = germanWords;
    }

    /** True when pages really move for the players: the numbers are set and the wire is listened to. */
    public static boolean active() {
        Table numbers = table;
        return installed && numbers != null && numbers.journal() != null;
    }

    /** Call once ProtocolLib is enabled. */
    public static void install(JavaPlugin plugin) {
        Net.install(plugin);
        Bukkit.getPluginManager().registerEvents(new PageMotion(), plugin);
        installed = true;
        plugin.getLogger().info("Page motion on: the book's pages turn, unfold and fold (shallow packet clones).");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        STATES.remove(event.getPlayer().getUniqueId());
    }

    /** The book shut (not one page turning into the next): the next page opens with everything new. */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getReason() == InventoryCloseEvent.Reason.OPEN_NEW) {
            return;
        }
        State state = STATES.get(event.getPlayer().getUniqueId());
        if (state != null) {
            synchronized (state) {
                state.seen = Seen.NOTHING;
                state.serial++;
            }
        }
    }

    /**
     * {@code title} as it goes out to a window that showed {@code before}: a page of the book ({@link PageMeta})
     * drawn again in the motion that leads to it, any other title as {@link #mark(Component, Set, long, Table)}
     * leaves it.
     *
     * @param words the reader's language for the plate and the way, or null
     */
    static Marked mark(Component title, Seen before, long tick, Table numbers, UnaryOperator<String> words) {
        PageMeta.Page page = numbers == null || numbers.journal() == null ? null : PageMeta.find(title);
        if (page == null) {
            return mark(title, before == null ? Set.of() : before.shown(), tick, numbers);
        }
        Brush has = Brush.still();
        page.content(new PageMeta.Run(), has, words);
        Set<String> had = Set.of();
        PageMeta.Page was = before == null ? null : before.page();
        if (was != null) {
            Brush old = Brush.still();
            was.content(new PageMeta.Run(), old, words);
            had = old.keys;
        }
        Brush brush = Brush.moving(numbers, Change.between(before, page), was, had, has.keys, tick);
        Component moving = page.draw(brush, words);
        Component still = lifted(page.draw(Brush.still(), words), numbers);
        return new Marked(brush.moved ? lifted(moving, numbers) : still, Set.of(), brush.moved, still, page);
    }

    /**
     * {@code title} with what is new on it marked to fade in and its call rings marked to breathe.
     *
     * @param shownBefore what the page before showed ({@link Marked#shown}); empty when the book was shut
     * @param tick        the game tick of the player's world
     */
    static Marked mark(Component title, Set<String> shownBefore, long tick, Table numbers) {
        if (title == null || numbers == null) {
            return new Marked(title, Set.of(), false, title);
        }
        Pass pass = new Pass(numbers, shownBefore == null ? Set.of() : shownBefore, tick);
        Component out = pass.walk(title, null, null);
        if (pass.foreign) {
            return new Marked(title, Set.of(), false, title);
        }
        Component still = lifted(title, numbers);
        if (still == title) {
            return new Marked(pass.moved ? out : title, Set.copyOf(pass.shown), pass.moved, title);
        }
        return new Marked(pass.moved ? lifted(out, numbers) : still, Set.copyOf(pass.shown), pass.moved, still);
    }

    /**
     * {@code title} in page colours, so the text shader draws it in front of vanilla's "Inventory" label; the same
     * instance when it is not a page of the kit or holds a colour without a page colour (then nothing may be lifted:
     * what stays behind would be covered by what comes forward).
     */
    public static Component lifted(Component title, Table numbers) {
        if (title == null || numbers == null || numbers.lift().isEmpty()) {
            return title;
        }
        Lift lift = new Lift(numbers);
        Component out = lift.walk(title, null, null);
        return lift.kit && !lift.foreign ? out : title;
    }

    /**
     * {@code title} as it goes out at game tick {@code tick} in a window that showed {@code before} (null: a new
     * window). For previews and the client probe; the game's own titles are marked on the wire.
     */
    public static Component preview(Component title, Component before, long tick, Table numbers) {
        return preview(title, before, tick, numbers, null);
    }

    /** {@link #preview(Component, Component, long, Table)} for a reader with {@code words} ({@link #reader}). */
    public static Component preview(Component title, Component before, long tick, Table numbers,
                                    UnaryOperator<String> words) {
        Seen seen = before == null ? Seen.NOTHING : mark(before, Seen.NOTHING, tick, numbers, words).seen();
        return mark(title, seen, tick, numbers, words).title();
    }

    private static boolean kitText(Key font) {
        return "aetherion".equals(font.namespace())
                && (font.value().startsWith("jrn_") || font.value().startsWith("mgr_caption_"));
    }

    private static boolean call(char ch) {
        return ch >= CALL_FIRST && ch <= CALL_LAST;
    }

    /** One walk of {@link #lifted}. */
    private static final class Lift {
        final Table numbers;
        /** The kit's art is on the page: a glyph of the private use area, drawn white in the default font. */
        boolean kit;
        /** Something on the page cannot come forward. */
        boolean foreign;

        Lift(Table numbers) {
            this.numbers = numbers;
        }

        Component walk(Component node, TextColor colourAbove, Key fontAbove) {
            TextColor own = node.color();
            TextColor colour = own != null ? own : colourAbove;
            Key font = node.font() != null ? node.font() : fontAbove;
            boolean moving = colour != null && numbers.marked(colour);     // the shader lifts what it moves
            Integer page = colour == null ? null : numbers.lift().get(colour.value());
            if (SKILL_FONT.equals(font)) {
                foreign = true;
                return node;
            }
            if (node instanceof TextComponent text) {
                String content = text.content();
                if (!content.isEmpty()) {
                    foreign |= !moving && page == null;
                    kit |= colour != null && colour.value() == WHITE && (font == null || DEFAULT_FONT.equals(font))
                            && content.chars().anyMatch(ch -> ch >= 0xE000 && ch <= 0xF8FF);
                }
            } else {
                foreign = true;     // a translation, a keybind, a score: not the kit's
            }
            List<Component> children = new ArrayList<>(node.children().size());
            for (Component child : node.children()) {
                children.add(walk(child, colour, font));
            }
            Component out = node.children().isEmpty() ? node : node.children(children);
            return own != null && !moving && page != null ? out.color(TextColor.color(page)) : out;
        }
    }

    private static final class Pass {
        final Table numbers;
        final Set<String> before;
        final long tick;
        final Set<String> shown = new HashSet<>();
        boolean moved;
        /** A page that marks itself (the skill pages), or colours this must not touch. */
        boolean foreign;

        Pass(Table numbers, Set<String> before, long tick) {
            this.numbers = numbers;
            this.before = before;
            this.tick = tick;
        }

        Component walk(Component node, TextColor colourAbove, Key fontAbove) {
            TextColor colour = node.color() != null ? node.color() : colourAbove;
            Key font = node.font() != null ? node.font() : fontAbove;
            if (SKILL_FONT.equals(font) || (colour != null && numbers.marked(colour))) {
                foreign = true;
                return node;
            }
            List<Component> children = new ArrayList<>(node.children().size());
            boolean childMoved = false;
            for (Component child : node.children()) {
                Component walked = walk(child, colour, font);
                childMoved |= walked != child;
                children.add(walked);
            }
            Component out = childMoved ? node.children(children) : node;
            if (!(node instanceof TextComponent text) || text.content().isEmpty() || colour == null) {
                return out;
            }
            String content = text.content();
            if (font != null && kitText(font)) {
                Integer role = numbers.fadeIn().get(colour.value());
                if (role == null) {
                    return out;
                }
                String key = font.asString() + '|' + colour.value() + '|' + content;
                shown.add(key);
                if (before.contains(key)) {
                    return out;
                }
                moved = true;
                TextColor fading = numbers.mark(role, tick);
                if (children.isEmpty()) {
                    return out.color(fading);
                }
                // its children keep the ink they inherit: only the node's own words fade
                List<Component> parts = new ArrayList<>(children.size() + 1);
                parts.add(Component.text(content, fading));
                parts.addAll(children);
                return text.content("").children(parts);
            }
            if (font == null && colour.value() == WHITE && content.chars().anyMatch(ch -> call((char) ch))) {
                moved = true;
                TextColor breathing = numbers.mark(numbers.pulse(), tick - PULSE_HEAD);
                List<Component> parts = new ArrayList<>();
                int from = 0;
                for (int i = 0; i <= content.length(); i++) {
                    boolean ring = i < content.length() && call(content.charAt(i));
                    if (i == content.length() || ring) {
                        if (i > from) {
                            parts.add(Component.text(content.substring(from, i)));
                        }
                        if (ring) {
                            parts.add(Component.text(content.substring(i, i + 1), breathing));
                        }
                        from = i + 1;
                    }
                }
                parts.addAll(children);
                return text.content("").children(parts);
            }
            return out;
        }
    }

    /** The packet side (ProtocolLib), apart so Core loads without it. */
    static final class Net {

        private Net() {
        }

        static void install(JavaPlugin plugin) {
            com.comphenix.protocol.ProtocolLibrary.getProtocolManager().addPacketListener(
                    new com.comphenix.protocol.events.PacketAdapter(plugin,
                            com.comphenix.protocol.events.ListenerPriority.NORMAL,
                            com.comphenix.protocol.PacketType.Play.Server.OPEN_WINDOW) {
                        @Override
                        public void onPacketSending(com.comphenix.protocol.events.PacketEvent event) {
                            rewrite(plugin, event);
                        }
                    });
        }

        private static void rewrite(org.bukkit.plugin.Plugin plugin, com.comphenix.protocol.events.PacketEvent event) {
            Table numbers = table;
            if (numbers == null || event.isCancelled() || event.isPlayerTemporary()) {
                return;
            }
            Player player = event.getPlayer();
            try {
                com.comphenix.protocol.events.PacketContainer packet = event.getPacket();
                State state = STATES.computeIfAbsent(player.getUniqueId(), id -> new State());
                com.comphenix.protocol.events.PacketContainer original;
                int serial;
                synchronized (state) {
                    serial = ++state.serial;
                    Seen before = state.seen;
                    com.comphenix.protocol.wrappers.WrappedChatComponent wrapped =
                            packet.getChatComponents().read(0);
                    Component title = wrapped == null ? null
                            : GsonComponentSerializer.gson().deserialize(wrapped.getJson());
                    if (InventoryVeil.veiled(player)) {
                        PageMeta.Page own = title == null ? null : PageMeta.find(title);
                        if (own == null || !own.window()) {
                            state.seen = Seen.DEEP;
                            return;     // a full-window page (the skill trees) draws and moves itself
                        }
                        // the Journal's home is a full-window page of the book: it moves like every other page
                    }
                    if (wrapped == null) {
                        return;
                    }
                    UnaryOperator<String> words = german;
                    Marked marked = mark(title, before, player.getWorld().getGameTime(), numbers,
                            words != null && AetherServices.german(player) ? words : null);
                    if (marked.page() != null || !marked.shown().isEmpty() || marked.moved()) {
                        // a title without a word of the kit's is a page on its way (a menu opens under a plain
                        // name and sets its page a moment later): what was shown before still counts
                        state.seen = marked.seen();
                    }
                    if (marked.title() == title) {
                        return;     // not a page of the kit, or nothing to do on it
                    }
                    // shallow, never deepClone: a deep clone copies the MenuType into an object that is not the
                    // registry's entry, and the encoder kicks the player ("Can't find id for MenuType", live bug
                    // 2026-12-11, see InventoryVeil)
                    com.comphenix.protocol.events.PacketContainer out = packet.shallowClone();
                    out.getChatComponents().write(0, com.comphenix.protocol.wrappers.WrappedChatComponent.fromJson(
                            GsonComponentSerializer.gson().serialize(marked.title())));
                    event.setPacket(out);
                    if (!marked.moved()) {
                        return;
                    }
                    original = packet.shallowClone();
                    original.getChatComponents().write(0, com.comphenix.protocol.wrappers.WrappedChatComponent.fromJson(
                            GsonComponentSerializer.gson().serialize(marked.still())));
                }
                // before the shader's clock comes round: the page once more, now with nothing new on it
                Bukkit.getScheduler().runTaskLater(plugin, () -> settle(player, state, serial, original),
                        SETTLE_TICKS);
            } catch (RuntimeException | LinkageError ex) {
                // a packet or a title this cannot read goes out as it is
            }
        }

        private static void settle(Player player, State state, int serial,
                                   com.comphenix.protocol.events.PacketContainer original) {
            synchronized (state) {
                if (state.serial != serial) {
                    return;     // another page, or this one drawn again, since then
                }
            }
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getType() == InventoryType.CRAFTING) {
                return;
            }
            try {
                com.comphenix.protocol.ProtocolLibrary.getProtocolManager().sendServerPacket(player, original);
                player.updateInventory();
            } catch (RuntimeException ex) {
                // the page stays as it is
            }
        }
    }
}
