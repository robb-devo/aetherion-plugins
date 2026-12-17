package de.aetherion.dungeons.ui;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.TalkAccess;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Someone of the Deep who explains when asked (Robb's first run, 2026-12-17: "hier erklärt niemand irgendwas, es gibt
 * nur stille menüs ... zumindest, das die npc´s evt bei bedarf was erklären"). A click opens the Quests talk bubble
 * with one line, the menu behind a gold chip, the questions a newcomer has as chips and a goodbye once there is room.
 * An answer is a line or two, then the desk comes back without that question. The NPC's plate steps aside while the
 * bubble is up (both sit over its head). No bubble (Quests off, the player's classic talk, too far away): {@link #click}
 * says false and the caller opens the menu as before; never chat.
 */
public final class Desk {

    /** One question: its key, the chip and the answer, in both languages. */
    public record Topic(String key, String en, String de, List<String> linesEn, List<String> linesDe) {

        public String label(boolean german) {
            return german ? de : en;
        }

        public List<String> lines(boolean german) {
            return german ? linesDe : linesEn;
        }
    }

    private static final int MAX_CHIPS = 5;

    private final String id;
    private final String nameEn;
    private final String nameDe;
    private final String color;
    private final Supplier<Location> anchor;
    private final Function<Player, String> opener;
    private final String menuEn;
    private final String menuDe;
    private final Consumer<Player> menu;
    private final List<Topic> topics;
    private final Consumer<Player> changed;
    private final Map<UUID, Set<String>> asked = new HashMap<>();
    private final Set<UUID> talking = new HashSet<>();

    /**
     * {@code id} names the speaker (one per language, as {@link Chips} does it), {@code opener} the first line,
     * {@code menu} what the gold chip opens, {@code changed} is told when the plate over the NPC should step aside or
     * come back for a player.
     */
    public Desk(String id, String nameEn, String nameDe, String color, Supplier<Location> anchor,
                Function<Player, String> opener, String menuEn, String menuDe, Consumer<Player> menu,
                List<Topic> topics, Consumer<Player> changed) {
        this.id = id;
        this.nameEn = nameEn;
        this.nameDe = nameDe;
        this.color = color;
        this.anchor = anchor;
        this.opener = opener;
        this.menuEn = menuEn;
        this.menuDe = menuDe;
        this.menu = menu;
        this.topics = List.copyOf(topics);
        this.changed = changed;
        Chips.speaker(id, nameEn, nameDe, color, anchor);
    }

    private String speaker(Player player) {
        return id + (AetherServices.german(player) ? "_de" : "_en");
    }

    /** The NPC was clicked: true when the bubble took it. */
    public boolean click(Player player) {
        return open(player, List.of());
    }

    /**
     * The NPC speaks first ({@code lines} before the desk; a newcomer's welcome). False when no bubble could open;
     * nothing was said then.
     */
    public boolean open(Player player, List<String> lines) {
        TalkAccess talk = AetherServices.talk();
        if (talk == null || player == null || !talk.bubbles(player)) {
            return false;
        }
        String speaker = speaker(player);
        // again on every click: a Quests that came up after the hub (or was reloaded) knows them then too
        Chips.speaker(id, nameEn, nameDe, color, anchor);
        try {
            if (talk.recentlyPicked(player)) {
                return true;
            }
            if (talk.hasReplies(player, speaker)) {
                talk.pulse(player);
                return true;
            }
            if (talk.talkingWith(player, speaker) && lines.isEmpty()) {
                // mid-answer or just done: the desk comes back instead of starting over
                offer(player);
                return true;
            }
            List<String> said = new ArrayList<>(lines);
            if (said.isEmpty()) {
                said.add(opener.apply(player));
            }
            if (!talk.say(player, speaker, said.get(0))) {
                return false;
            }
            for (int i = 1; i < said.size(); i++) {
                talk.say(player, speaker, said.get(i));
            }
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
        asked.put(player.getUniqueId(), new HashSet<>());
        if (talking.add(player.getUniqueId())) {
            changed.accept(player);
        }
        offer(player);
        return true;
    }

    /** While the bubble is up, the NPC's plate is not shown to this player. */
    public boolean talking(Player player) {
        return talking.contains(player.getUniqueId());
    }

    private void offer(Player player) {
        TalkAccess talk = AetherServices.talk();
        if (talk == null || !player.isOnline()) {
            return;
        }
        boolean german = AetherServices.german(player);
        Set<String> done = asked.computeIfAbsent(player.getUniqueId(), key -> new HashSet<>());
        List<TalkAccess.Reply> replies = new ArrayList<>();
        if (menu != null) {
            replies.add(new TalkAccess.Reply(german ? menuDe : menuEn, NamedTextColor.GOLD, () -> {
                TalkAccess now = AetherServices.talk();
                if (now != null) {
                    now.end(player);
                }
                menu.accept(player);
            }, null));
        }
        for (Topic topic : topics) {
            if (replies.size() >= MAX_CHIPS) {
                break;
            }
            if (!done.contains(topic.key())) {
                replies.add(new TalkAccess.Reply(topic.label(german), NamedTextColor.WHITE, () -> answer(player, topic),
                        topic.label(german)));
            }
        }
        if (replies.size() < MAX_CHIPS) {
            String bye = german ? "Danke." : "Thanks.";
            replies.add(new TalkAccess.Reply(bye, NamedTextColor.DARK_GRAY, () -> {
                TalkAccess now = AetherServices.talk();
                if (now != null) {
                    now.end(player);
                }
            }, null));
        }
        try {
            talk.replies(player, speaker(player), replies);
        } catch (RuntimeException | LinkageError ignored) {
            // an older Quests: the bubble closes by itself
        }
    }

    private void answer(Player player, Topic topic) {
        TalkAccess talk = AetherServices.talk();
        if (talk == null || !player.isOnline()) {
            return;
        }
        asked.computeIfAbsent(player.getUniqueId(), key -> new HashSet<>()).add(topic.key());
        String speaker = speaker(player);
        for (String line : topic.lines(AetherServices.german(player))) {
            talk.say(player, speaker, line);
        }
        offer(player);
    }

    /** From the hub's tick: the plate comes back once the bubble has gone. */
    public void tick() {
        if (talking.isEmpty()) {
            return;
        }
        TalkAccess talk = AetherServices.talk();
        for (UUID uuid : List.copyOf(talking)) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                talking.remove(uuid);
                asked.remove(uuid);
                continue;
            }
            boolean on;
            try {
                on = talk != null && talk.talkingWith(player, speaker(player));
            } catch (RuntimeException | LinkageError e) {
                on = false;
            }
            if (!on) {
                talking.remove(uuid);
                asked.remove(uuid);
                changed.accept(player);
            }
        }
    }

    public void forget(Player player) {
        talking.remove(player.getUniqueId());
        asked.remove(player.getUniqueId());
    }

    public void close() {
        talking.clear();
        asked.clear();
        Chips.drop(id);
    }
}
