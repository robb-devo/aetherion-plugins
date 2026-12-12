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

/**
 * The Journal's pages come in softly (2026-12-12, the visual pass; Robb: "smoothe Übergänge", "alles soll interaktiv
 * wirken"). Every page of the book kit (Journal, its sub-menus, the DEV menu) is one inventory title; on its way to
 * the client this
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
    public record Table(int[] reds, int ticks, Map<Integer, Integer> fadeIn, int pulse, Map<Integer, Integer> lift) {

        public Table(int[] reds, int ticks, Map<Integer, Integer> fadeIn, int pulse) {
            this(reds, ticks, fadeIn, pulse, Map.of());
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
            return false;
        }
    }

    /**
     * A title as it goes out: what is on the page now, whether anything on it moves, and the same page with nothing
     * moving ({@code still}, sent once the motion is over).
     */
    record Marked(Component title, Set<String> shown, boolean moved, Component still) {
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
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    /** One player's last page. */
    private static final class State {
        /** The words on the page the player looks at; empty once the player closed it. */
        Set<String> shown = Set.of();
        int serial;
    }

    private PageMotion() {
    }

    /** The shader's numbers; null switches the motion off. */
    public static void configure(Table numbers) {
        table = numbers;
    }

    /** Call once ProtocolLib is enabled. */
    public static void install(JavaPlugin plugin) {
        Net.install(plugin);
        Bukkit.getPluginManager().registerEvents(new PageMotion(), plugin);
        plugin.getLogger().info("Page motion on: book pages fade their new lines in (shallow packet clones).");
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
                state.shown = Set.of();
                state.serial++;
            }
        }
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
        Set<String> shown = before == null ? Set.of() : mark(before, Set.of(), tick, numbers).shown();
        return mark(title, shown, tick, numbers).title();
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
                    Set<String> before = state.shown;
                    if (InventoryVeil.veiled(player)) {
                        state.shown = Set.of();
                        return;     // a full-window page (the skill trees) draws and moves itself
                    }
                    com.comphenix.protocol.wrappers.WrappedChatComponent wrapped =
                            packet.getChatComponents().read(0);
                    if (wrapped == null) {
                        return;
                    }
                    Component title = GsonComponentSerializer.gson().deserialize(wrapped.getJson());
                    Marked marked = mark(title, before, player.getWorld().getGameTime(), numbers);
                    if (!marked.shown().isEmpty() || marked.moved()) {
                        // a title without a word of the kit's is a page on its way (a menu opens under a plain
                        // name and sets its page a moment later): what was shown before still counts
                        state.shown = marked.shown();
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
