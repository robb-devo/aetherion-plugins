package de.aetherion.quests.dialog;

import de.aetherion.quests.talk.HudCards;
import de.aetherion.quests.talk.TalkText;
import de.aetherion.quests.talk.TalkUx;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one speech clock for every spoken NPC line — DialogManager intros, topic answers,
 * {@code LivingNpcProfile.say} queues, guest speakers and the talk bubble's typewriter.
 * <p>
 * Rhythm: every line types at the same speed ({@link #charsPerTick()}), then the reader gets
 * the same pause ({@link #readGapTicks()}) before the next line may start, at the start of a
 * conversation and in the middle of it alike. A line's slot is therefore
 * {@code typeTicks(line) + readGap}, not a fixed beat that cuts long lines short and drags
 * short ones.
 * <p>
 * Knobs live under {@code talk-ux:} ({@code chars-per-tick}, {@code read-gap-ticks}); code
 * defaults apply when the live config doesn't set them.
 * <p>
 * Paged talk ({@code TalkUx}, {@code paged-talk.enabled}): lines that go into a paged bubble skip this clock, because
 * the player clicks from one to the next. Callers hand them over at once, and a follow-up that must wait until the
 * player has read everything uses {@link #whenFree}.
 */
public final class DialogPace {

    /**
     * Nominal beat of one short line (~3.0s). Kept for follow-ups that don't know the text
     * they're waiting on; anything that does should use {@link #beat(String)} / {@link #untilFree(Player)}.
     */
    public static final long LINE_GAP_TICKS = 60L;

    /** Bubble wrap width — must match {@code TalkUx.line} so typing time is exact. */
    public static final int WRAP_PX = 168;

    private static final double DEFAULT_CHARS_PER_TICK = 2.2;
    private static final long DEFAULT_READ_GAP_TICKS = 28L;
    /** Even "Hm." gets a beat to land. */
    private static final long MIN_TYPE_TICKS = 6L;

    private static volatile double charsPerTick = DEFAULT_CHARS_PER_TICK;
    private static volatile long readGapTicks = DEFAULT_READ_GAP_TICKS;

    /** Reply chips land this long after the last line has typed out (the read gap is for lines). */
    public static final long REPLY_LAG_TICKS = 8L;

    /**
     * Per player: when the last booked line is fully typed, when the clock is free again, and whose lines are booked
     * ({@code null} when the booking said nothing about it).
     */
    private record Clock(long typedAt, long freeAt, String speaker) {
    }

    private static final Map<UUID, Clock> CLOCKS = new ConcurrentHashMap<>();
    /**
     * Per player: bumped whenever another NPC takes the clock over (or it is forgotten). A line booked for later
     * remembers the number it was booked under and is dropped when it changed: the player went on to someone else.
     */
    private static final Map<UUID, Integer> GENS = new ConcurrentHashMap<>();

    private DialogPace() {
    }

    /** Read the knobs (called from {@code TalkUx.reload}). */
    public static void configure(double cpt, long gap) {
        charsPerTick = Math.max(0.5, Math.min(6.0, cpt));
        readGapTicks = Math.max(10L, Math.min(200L, gap));
    }

    /** Typewriter speed — the same for every NPC and every line. */
    public static double charsPerTick() {
        return charsPerTick;
    }

    /** Pause after a line has finished typing, before the next one may start. */
    public static long readGapTicks() {
        return readGapTicks;
    }

    /** How long the bubble needs to type {@code line} (already filled, legacy colours allowed). */
    public static long typeTicks(String line) {
        if (line == null || line.isBlank()) {
            return MIN_TYPE_TICKS;
        }
        int visible = TalkText.visibleLength(TalkText.wrap("§f" + line, WRAP_PX));
        return Math.max(MIN_TYPE_TICKS, (long) Math.ceil(visible / charsPerTick));
    }

    /** Full slot of one line: type it out, then let it be read. */
    public static long beat(String line) {
        return typeTicks(line) + readGapTicks;
    }

    /** Slot for a line with no in-world text (blank chat spacer etc.). */
    public static long quietBeat() {
        return readGapTicks;
    }

    /**
     * Book the next slot on {@code player}'s clock for {@code line}. Returns the delay in ticks
     * (0 = say it now) after which the line may start; the clock then stays busy until the line
     * has typed out and been read.
     */
    public static long reserve(Player player, String line) {
        return reserve(player, null, line);
    }

    /**
     * {@link #reserve(Player, String)} for a line of {@code speaker}. A different NPC's lines never make this one wait:
     * the player clicked someone new, so the clock is theirs at once and the old NPC's booked lines are dropped (see
     * {@link #generation}). Robb 2026-12-09: "manche npcs reagieren enorm verzögert, wenn man sie anspricht. man
     * klickt also intuitiv mehrmals bis es dann irgendwann geht" (the opener waited for the last NPC's lines and
     * read gaps, and every extra click booked one more opener behind them).
     */
    public static long reserve(Player player, String speaker, String line) {
        if (player == null) {
            return 0L;
        }
        UUID id = player.getUniqueId();
        long now = now();
        Clock clock = CLOCKS.get(id);
        long start;
        if (clock == null || clock.freeAt() <= now) {
            start = now;
        } else if (takesOver(clock, speaker)) {
            start = now;
            bump(id);
        } else {
            start = clock.freeAt();
        }
        long typed = start + typeTicks(line);
        String owner = speaker != null ? speaker : clock == null ? null : clock.speaker();
        CLOCKS.put(id, new Clock(typed, typed + readGapTicks, owner));
        return start - now;
    }

    /** The player's current booking number: compare it before saying a line that was booked for later. */
    public static int generation(Player player) {
        return player == null ? 0 : GENS.getOrDefault(player.getUniqueId(), 0);
    }

    private static boolean takesOver(Clock clock, String speaker) {
        return speaker != null && clock.speaker() != null && !clock.speaker().equalsIgnoreCase(speaker);
    }

    private static void bump(UUID id) {
        GENS.merge(id, 1, Integer::sum);
    }

    /** A line is being spoken right now (outside {@link #reserve}): hold the clock for its slot. */
    public static void mark(Player player, String line) {
        if (player == null) {
            return;
        }
        mark(player, null, line);
    }

    /** {@link #mark(Player, String)} for a line of {@code speaker} (who then owns the clock). */
    public static void mark(Player player, String speaker, String line) {
        if (player == null) {
            return;
        }
        long now = now();
        long typed = now + (line == null ? 0L : typeTicks(line));
        long free = typed + readGapTicks;
        CLOCKS.merge(player.getUniqueId(), new Clock(typed, free, speaker),
                (a, b) -> {
                    Clock later = a.freeAt() >= b.freeAt() ? a : b;
                    String owner = b.speaker() != null ? b.speaker() : a.speaker();
                    return new Clock(later.typedAt(), later.freeAt(), owner);
                });
    }

    /** Ticks until {@code player} has nothing queued or being read (0 = free). */
    public static long untilFree(Player player) {
        if (player == null) {
            return 0L;
        }
        Clock clock = CLOCKS.get(player.getUniqueId());
        return clock == null ? 0L : Math.max(0L, clock.freeAt() - now());
    }

    /**
     * {@link #untilFree(Player)} for {@code speaker}, who is about to talk: another NPC's lines never hold them up
     * (the clock is cleared for them and those lines are dropped, see {@link #reserve(Player, String, String)}).
     */
    public static long untilFree(Player player, String speaker) {
        if (player == null) {
            return 0L;
        }
        UUID id = player.getUniqueId();
        Clock clock = CLOCKS.get(id);
        if (clock == null) {
            return 0L;
        }
        long left = clock.freeAt() - now();
        if (left > 0L && takesOver(clock, speaker)) {
            CLOCKS.remove(id);
            bump(id);
            return 0L;
        }
        return Math.max(0L, left);
    }

    /** Ticks until reply chips may appear: right after the last booked line has typed out. */
    public static long untilReplies(Player player) {
        if (player == null) {
            return 0L;
        }
        Clock clock = CLOCKS.get(player.getUniqueId());
        if (clock == null) {
            return 0L;
        }
        long now = now();
        return clock.freeAt() <= now ? 0L : Math.max(0L, clock.typedAt() + REPLY_LAG_TICKS - now);
    }

    /**
     * The player answered (picked a reply): they've read what's on screen, so the read gap of a
     * fully typed line is over. Lines still queued keep their slots.
     */
    public static void release(Player player) {
        if (player == null) {
            return;
        }
        long now = now();
        CLOCKS.computeIfPresent(player.getUniqueId(),
                (k, c) -> c.typedAt() <= now ? null : c);
    }

    /**
     * Run {@code action} once {@code player} has nothing left to read: the clock is free, no paged bubble still has a
     * line typing, waiting for a click or freshly typed, and no big screen card is up. Checked every few ticks, at
     * the earliest after {@code minDelay}; after three minutes it runs anyway. Nothing runs if the player left.
     */
    public static void whenFree(Plugin plugin, Player player, long minDelay, Runnable action) {
        if (plugin == null || player == null || action == null) {
            return;
        }
        long deadline = now() + 3600L;
        Runnable[] poll = new Runnable[1];
        poll[0] = () -> {
            if (!player.isOnline()) {
                return;
            }
            long busy = untilFree(player);
            TalkUx talk = TalkUx.get();
            boolean reading = (talk != null && talk.pagingBusy(player)) || HudCards.blocking(player);
            if ((busy > 0L || reading) && now() < deadline) {
                Bukkit.getScheduler().runTaskLater(plugin, poll[0], reading ? 5L : Math.max(1L, Math.min(busy, 40L)));
                return;
            }
            action.run();
        };
        Bukkit.getScheduler().runTaskLater(plugin, poll[0], Math.max(1L, Math.max(minDelay, untilFree(player))));
    }

    /** Conversation dropped (walked off, quit, new dialog took over): clear the clock. */
    public static void forget(UUID playerId) {
        if (playerId != null) {
            CLOCKS.remove(playerId);
            bump(playerId);
        }
    }

    private static long now() {
        return Bukkit.getCurrentTick();
    }
}
