package de.aetherion.foraging;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The woodcutter's rhythm: the miner's Strike Rhythm in the forest's own voice (Robb 2026-12-06, fourth run: "die
 * neue rythm anzeige is insane ... DAS bitte auch bei foraging nutzen ... minimal individuell, ohne es größer zu
 * machen").
 *
 * <p>Every counted hit on a trunk adds to it (a hit on the gold spot twice as much), a tree that comes down adds a
 * good piece more, and standing still lets it run out. The walk to the next tree is part of the work, so it holds
 * longer than the miner's. Three tiers pay bonus Foraging EXP on every fell while they last; nothing else changes,
 * so no yield or cap moves with it.
 *
 * <p>It shows where the miner's does: the slim strip under the crosshair. While a tree is being cut the strip is the
 * notch (one mark per hit the trunk needs) and the tier's name rides on its line; between trees the strip is the
 * rhythm itself. Its song is a wooden one: a thump on the one, a banjo walking a major scale on the rest.
 */
final class AxeRhythm {

    /** HudFocus owner of the strip between trees. */
    static final String FOCUS = "axe-rhythm";
    private static final double MAX = 100.0d;
    /** Ticks without a hit before it starts to run out: long enough to walk to the next trunk. */
    private static final int HOLD_TICKS = 130;
    private static final double DRAIN_PER_STEP = 5.0d;
    private static final int STEP_TICKS = 5;
    private static final int HIDE_AFTER_TICKS = 40;
    /** Major pentatonic, two octaves: brighter than the mine's minor one. */
    private static final int[] SCALE = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24};

    enum Tier {
        NONE(0, "", "", 0, HudFocus.Tint.IDLE, "§7"),
        STEADY(20, "Steady Axe", "Ruhige Axt", 3, HudFocus.Tint.GOOD, "§a"),
        GRAIN(50, "With the Grain", "Mit der Faser", 6, HudFocus.Tint.READY, "§e"),
        SONG(100, "Woodsong", "Waldlied", 12, HudFocus.Tint.HOT, "§6");

        final int from;
        final String label;
        final String german;
        /** Bonus Foraging EXP on a fell while this tier lasts. */
        final int bonusXp;
        final HudFocus.Tint tint;
        final String chat;

        Tier(int from, String label, String german, int bonusXp, HudFocus.Tint tint, String chat) {
            this.from = from;
            this.label = label;
            this.german = german;
            this.bonusXp = bonusXp;
            this.tint = tint;
            this.chat = chat;
        }

        static Tier of(double stacks) {
            Tier best = NONE;
            for (Tier tier : values()) {
                if (stacks >= tier.from) {
                    best = tier;
                }
            }
            return best;
        }

        String name(boolean de) {
            return de ? german : label;
        }
    }

    private static final class State {
        double stacks;
        int lastTick;
        int beat;
        int noteStep;
        int direction = 1;
        Tier tier = Tier.NONE;
        boolean shown;
        int hideAt;
    }

    private final Map<UUID, State> states = new ConcurrentHashMap<>();

    /** A counted hit on a trunk ({@code sweet}: on the gold spot). */
    void onHit(Player player, boolean sweet, Location at) {
        add(player, sweet ? 8.0d : 4.0d, at);
    }

    /** A tree came down ({@code clean}: not hung up). */
    void onFell(Player player, boolean clean, Location at) {
        add(player, clean ? 12.0d : 5.0d, at);
    }

    private void add(Player player, double gain, Location at) {
        if (player == null) {
            return;
        }
        State state = states.computeIfAbsent(player.getUniqueId(), ignored -> new State());
        Tier before = state.tier;
        state.stacks = Math.min(MAX, state.stacks + gain);
        state.lastTick = Bukkit.getCurrentTick();
        state.hideAt = 0;
        state.tier = Tier.of(state.stacks);
        beat(player, state, at);
        if (state.tier.ordinal() > before.ordinal()) {
            Location ear = player.getLocation();
            player.playSound(ear, Sound.BLOCK_NOTE_BLOCK_BANJO, SoundCategory.PLAYERS, 0.5f, 0.84f);
            player.playSound(ear, Sound.BLOCK_NOTE_BLOCK_BANJO, SoundCategory.PLAYERS, 0.45f, 1.06f);
            player.playSound(ear, Sound.BLOCK_NOTE_BLOCK_BANJO, SoundCategory.PLAYERS, 0.4f, 1.26f);
        }
    }

    Tier tier(Player player) {
        State state = player == null ? null : states.get(player.getUniqueId());
        return state == null ? Tier.NONE : state.tier;
    }

    /** Bonus Foraging EXP a fell pays right now. */
    int bonusXp(Player player) {
        return tier(player).bonusXp;
    }

    /** What the fell's own line carries of the rhythm: nothing below the first tier, then the tier's name. */
    String tag(Player player, boolean de) {
        Tier tier = tier(player);
        return tier == Tier.NONE ? "" : " §8· " + tier.chat + "♪ " + tier.name(de);
    }

    /** The tint of the fell's strip: the tier's while one lasts. */
    HudFocus.Tint tint(Player player, HudFocus.Tint plain) {
        Tier tier = tier(player);
        return tier == Tier.NONE ? plain : tier.tint;
    }

    /** Every tick: runs out when nothing is cut, and draws the strip between trees ({@code felling}: who is cutting). */
    void tick(java.util.Set<UUID> felling) {
        int now = Bukkit.getCurrentTick();
        if (now % STEP_TICKS != 0 || states.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, State> entry : Map.copyOf(states).entrySet()) {
            UUID id = entry.getKey();
            State state = entry.getValue();
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                clear(id);
                continue;
            }
            if (state.stacks > 0.0d && now - state.lastTick > HOLD_TICKS) {
                Tier before = state.tier;
                state.stacks = Math.max(0.0d, state.stacks - DRAIN_PER_STEP);
                state.tier = Tier.of(state.stacks);
                if (state.stacks <= 0.0d) {
                    state.hideAt = now + HIDE_AFTER_TICKS;
                    if (before != Tier.NONE) {
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.3f, 0.6f);
                    }
                }
            }
            if (state.stacks <= 0.0d && (state.hideAt <= 0 || now >= state.hideAt)) {
                clear(id);
                continue;
            }
            if (felling.contains(id)) {
                // the fell's own strip is up; this one stays out of its way
                if (state.shown) {
                    HudFocus.clear(id, FOCUS);
                    state.shown = false;
                }
                continue;
            }
            paint(player, state);
        }
    }

    void clear(UUID id) {
        State state = states.remove(id);
        if (state != null && state.shown) {
            HudFocus.clear(id, FOCUS);
        }
    }

    void clearAll() {
        for (UUID id : Map.copyOf(states).keySet()) {
            clear(id);
        }
    }

    private void paint(Player player, State state) {
        boolean german = AetherServices.german(player);
        String text = state.tier == Tier.NONE
                ? "§7♪ " + (german ? "Rhythmus" : "Rhythm") + " §f" + (int) state.stacks
                : state.tier.chat + "♪ " + state.tier.name(german) + " §7+" + state.tier.bonusXp + " EXP";
        try {
            HudFocus.slim(FOCUS);
        } catch (LinkageError older) {
            // an older Core draws the full element
        }
        HudFocus.show(player, HudFocus.Focus.bar(FOCUS, BarChrome.Icon.AXE, text,
                Math.max(0.0d, Math.min(1.0d, state.stacks / MAX)), state.tier.tint).notches(5), 60);
        state.shown = true;
    }

    /** Four-count: a wooden thump on the one, the banjo up and down the scale on the rest. */
    private void beat(Player player, State state, Location at) {
        state.beat++;
        if (state.stacks < 8.0d) {
            return;
        }
        Location ear = at == null ? player.getLocation() : at;
        if (state.beat % 4 == 1) {
            player.playSound(ear, Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.4f, 0.8f);
            return;
        }
        state.noteStep += state.direction;
        if (state.noteStep >= SCALE.length - 1 || state.noteStep <= 0) {
            state.direction = -state.direction;
            state.noteStep = Math.max(0, Math.min(SCALE.length - 1, state.noteStep));
        }
        float pitch = (float) Math.pow(2.0d, (SCALE[state.noteStep] - 12) / 12.0d);
        player.playSound(ear, state.tier == Tier.SONG ? Sound.BLOCK_NOTE_BLOCK_GUITAR : Sound.BLOCK_NOTE_BLOCK_BANJO,
                SoundCategory.PLAYERS, 0.26f, pitch);
    }
}
