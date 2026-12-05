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

    /** A place banner: the name, a line under it (may be empty), the tick it was raised. */
    public record Banner(String title, String subtitle, int since) {
    }

    /** A caption: who speaks (may be empty), the line, the tick it was raised, how long it lives. */
    public record Caption(String speaker, String text, int since, int ticks) {
    }

    /** Ticks a caption takes to leave; part of its life. */
    public static final int CAPTION_OUT_TICKS = 10;

    private static final Map<UUID, Integer> FILM_SINCE = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FILM_GONE = new ConcurrentHashMap<>();
    private static final Map<UUID, Banner> BANNERS = new ConcurrentHashMap<>();
    private static final Map<UUID, Caption> CAPTIONS = new ConcurrentHashMap<>();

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
     * A place's name, said once: the banner where the pack draws the HUD, the old big title where it does not.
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
        player.showTitle(Title.title(
                Component.text(name, net.kyori.adventure.text.format.NamedTextColor.GOLD,
                        net.kyori.adventure.text.format.TextDecoration.BOLD),
                Component.text(sub, net.kyori.adventure.text.format.NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(700), Duration.ofMillis(3000), Duration.ofMillis(800))));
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
     * line falls back to the old subtitle, so nothing told is ever lost.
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
            String legacy = (who.isEmpty() ? "" : "§6" + who + " §8· ") + "§f" + line;
            player.showTitle(Title.title(Component.empty(), LegacyComponentSerializer.legacySection().deserialize(legacy),
                    Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(stay * 50L), Duration.ofMillis(600))));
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

    /** Takes a running caption away now (it fades out). */
    public static void captionEnds(Player player) {
        Caption caption = caption(player);
        if (caption == null) {
            return;
        }
        int age = Bukkit.getCurrentTick() - caption.since();
        if (age < caption.ticks() - CAPTION_OUT_TICKS) {
            CAPTIONS.put(player.getUniqueId(), new Caption(caption.speaker(), caption.text(), caption.since(),
                    age + CAPTION_OUT_TICKS));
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
        }
    }
}
