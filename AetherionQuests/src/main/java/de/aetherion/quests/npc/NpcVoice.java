package de.aetherion.quests.npc;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * An NPC's voice while its line types out (round islewalk, 2026-12-18): soft key strokes in the rhythm of speech.
 * <p>
 * Robb, 2026-12-18: "der aktuelle, is voll animal crossing like. gibts irgendwo / irgendwie nich nen brutal cleanen
 * sound? als würde man eine abartig pervers hochwertige geile tastatur drücken oder sowas? ... man soll dem immer gern
 * zuhören können." So the recorded blips went, and an NPC types on a heavy, quiet keyboard. The keys are recordings of
 * the game's own wooden buttons with the knock of a plank under them (events {@code npc.key.*} in
 * sounds_lullvane.json, made by AetherionItems/tools/gen_npc_voice.py).
 * <p>
 * What keeps it from sounding like a machine gun: a stroke falls on a word or a syllable, never closer than
 * {@link #MIN_GAP} ticks to the last and two or three ticks apart by chance; before a new word it sometimes waits a
 * tick; a comma, and more so the end of a sentence, gets a rest; the last stroke of a phrase is the soft space bar,
 * quieter and lower (higher for a question); no key twice in a row; every stroke wobbles a little in pitch. Each of
 * the four voices has its own keys, pitch and pace.
 * <p>
 * Pure logic, no Bukkit: {@link NpcPresence} plays what an {@link Ear} hands it, NpcVoiceTest holds the rhythm.
 */
final class NpcVoice {

    /** Never two strokes closer than this many ticks: ten a second at most, the pace of a quick typist. */
    static final int MIN_GAP = 2;
    /** The space bar: the deep, soft key the last stroke of a phrase lands on. */
    static final String SPACE = key("space");

    /** The four voices of the cast. */
    enum Kind {
        /** Round and relaxed: the cherry keys, two or three ticks apart. */
        WARM(new String[] {key("cherry"), key("felt"), key("bamboo")}, 1.00f, 0.34f, 2, 0.45f, 0.35f, 0, 1, 0.035f),
        /** Light and quick: the brighter keys, higher, mostly two ticks apart. */
        BRIGHT(new String[] {key("cherry"), key("oak"), key("bamboo")}, 1.20f, 0.38f, 2, 0.20f, 0.20f, 0, 1, 0.045f),
        /** Deep and steady: the felt key and the space bar, low, mostly three ticks apart. */
        GRUFF(new String[] {key("felt"), SPACE, key("bamboo")}, 0.80f, 0.31f, 2, 0.65f, 0.30f, 1, 2, 0.03f),
        /** Soft and unhurried: the book and the felt key, slow, with longer rests. */
        OLD(new String[] {key("felt"), key("book"), key("cherry")}, 0.90f, 0.35f, 2, 0.75f, 0.50f, 1, 2, 0.025f);

        final String[] keys;
        /** Playback pitch of the keys before the NPC's own pitch. */
        final float pitch;
        /**
         * Volume of a plain stroke. Measured on the rendered lines three blocks from the speaker: all four voices
         * about -36 LUFS, some 8 dB over one's own footsteps on wood and a few under the old blips (-30 to -36),
         * which ran on almost without a break where the keys leave room. The keys themselves are levelled alike
         * (gen_npc_voice.py); a high voice plays its keys shorter, so it gets a little more.
         */
        final float volume;
        /** Ticks between two strokes of a phrase at the least, and the chance of one tick more. */
        final int gap;
        final float slow;
        /** The chance of a tick's rest before a new word. */
        final float pause;
        /**
         * Ticks of rest added after the last stroke of a phrase, at a comma and at the end of a sentence. Short: the
         * bubble types three times faster than one speaks, a speaker's pause would swallow the next words.
         */
        final int comma;
        final int stop;
        /** Pitch wobble of each stroke, up or down. */
        final float wobble;

        Kind(String[] keys, float pitch, float volume, int gap, float slow, float pause, int comma, int stop,
             float wobble) {
            this.keys = keys;
            this.pitch = pitch;
            this.volume = volume;
            this.gap = gap;
            this.slow = slow;
            this.pause = pause;
            this.comma = comma;
            this.stop = stop;
            this.wobble = wobble;
        }
    }

    /**
     * How a phrase ends, and how its last stroke sounds: a statement settles down and quietly, a question lifts, an
     * exclamation stays up, a comma half way.
     */
    enum End {
        COMMA(0.70f, 0.96f, false),
        STOP(0.60f, 0.93f, true),
        ASK(0.70f, 1.08f, true),
        CRY(0.80f, 0.98f, true);

        final float volume;
        final float pitch;
        /** A new sentence follows: longer rest, and its first stroke is a little stronger. */
        final boolean sentence;

        End(float volume, float pitch, boolean sentence) {
            this.volume = volume;
            this.pitch = pitch;
            this.sentence = sentence;
        }
    }

    /** One planned stroke: when the character {@code index} shows (at {@code tick} of the page), and how. */
    record Beat(int index, int tick, boolean last, float volume, float pitch) {
    }

    /** One stroke to play now. */
    record Stroke(String key, float volume, float pitch) {
    }

    private NpcVoice() {
    }

    static String key(String name) {
        return "aetherion:npc.key." + name;
    }

    /**
     * The strokes for one page of a line as the talk bubble types it: {@code legacy} is the page with its colour
     * codes and row breaks (counted like TalkText.visibleCharAt), {@code cps} the typewriter's characters per tick,
     * {@code own} the NPC's own pitch.
     */
    static List<Beat> plan(String legacy, double cps, Kind kind, float own, RandomGenerator rnd) {
        // the readable characters, and where a row break stood between two of them (wrap breaks rows at spaces)
        StringBuilder text = new StringBuilder();
        List<Boolean> rowBreak = new ArrayList<>();
        boolean broke = false;
        String page = legacy == null ? "" : legacy;
        for (int i = 0; i < page.length(); i++) {
            char c = page.charAt(i);
            if (c == '§' && i + 1 < page.length()) {
                i++;
                continue;
            }
            if (c == '\n') {
                broke = true;
                continue;
            }
            text.append(c);
            rowBreak.add(broke);
            broke = false;
        }
        int n = text.length();
        // the tick each character shows on, exactly as TalkUx's typewriter counts them
        int[] tickOf = new int[n];
        double rate = Math.max(0.05, cps);
        double acc = 0.0;
        int shown = 0;
        int tick = 0;
        while (shown < n) {
            tick++;
            acc += rate;
            while (acc >= 1.0 && shown < n) {
                tickOf[shown++] = tick;
                acc -= 1.0;
            }
        }

        // the phrases: their stroke candidates (word starts and syllables) and how each ends
        List<Phrase> phrases = new ArrayList<>();
        Phrase open = new Phrase();
        boolean vowelSeen = false;
        int i = 0;
        while (i < n) {
            char c = text.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                // a word's first letter, then every new vowel group after its first: about a syllable each
                boolean start = wordStart(text, i, rowBreak.get(i));
                boolean syllable = false;
                if (start) {
                    vowelSeen = vowel(c);
                } else if (vowel(c) && !vowel(text.charAt(i - 1))) {
                    syllable = vowelSeen;
                    vowelSeen = true;
                }
                if (start || syllable) {
                    open.candidates.add(i);
                    open.wordStarts.add(start);
                }
                i++;
                continue;
            }
            End end = end(text, i);
            if (end != null) {
                // a run of marks ("?!", "...") ends the phrase once, the strongest of them counts
                while (i + 1 < n && end(text, i + 1) != null) {
                    i++;
                    End more = end(text, i);
                    if (more == End.ASK || (more == End.CRY && end != End.ASK) || (more.sentence && !end.sentence)) {
                        end = more;
                    }
                }
                open.end = end;
                phrases.add(open);
                open = new Phrase();
            }
            i++;
        }
        // the page ends: what is left settles like a sentence
        phrases.add(open);

        List<Beat> beats = new ArrayList<>();
        int earliest = 1;
        boolean sentence = true;
        for (int p = 0; p < phrases.size(); p++) {
            Phrase phrase = phrases.get(p);
            // the rest is taken from the end of this phrase, so the next one starts on its first word, with the text
            int deadline = Integer.MAX_VALUE;
            for (int q = p + 1; q < phrases.size(); q++) {
                if (!phrases.get(q).candidates.isEmpty()) {
                    deadline = tickOf[phrases.get(q).candidates.get(0)] - kind.gap
                            - (phrase.end.sentence ? kind.stop : kind.comma);
                    break;
                }
            }
            int[] chosen = choose(phrase, tickOf, earliest, deadline, kind, rnd);
            if (chosen.length > 0) {
                emit(beats, phrase.candidates, chosen, tickOf, phrase.end, sentence, kind, own, rnd);
                int last = phrase.candidates.get(chosen[chosen.length - 1]);
                earliest = tickOf[last] + kind.gap + (phrase.end.sentence ? kind.stop : kind.comma);
            }
            sentence = phrase.end.sentence || (sentence && chosen.length == 0);
        }
        return beats;
    }

    /** A stretch of text between two marks: where strokes may fall, and how it ends. */
    private static final class Phrase {
        final List<Integer> candidates = new ArrayList<>();
        final List<Boolean> wordStarts = new ArrayList<>();
        End end = End.STOP;
    }

    /**
     * Picks the strokes of one phrase among its candidates between {@code earliest} and {@code deadline} (ticks): the
     * first one there, then one every {@code gap} (or one more) ticks, sometimes a tick later before a new word; the
     * last candidate in reach gets the closing stroke if it is far enough behind the one before, else that one
     * closes. Returns positions in the phrase's candidates.
     */
    private static int[] choose(Phrase phrase, int[] tickOf, int earliest, int deadline, Kind kind,
                                RandomGenerator rnd) {
        List<Integer> chosen = new ArrayList<>();
        int next = earliest;
        int reach = -1;
        for (int k = 0; k < phrase.candidates.size(); k++) {
            int t = tickOf[phrase.candidates.get(k)];
            if (t > deadline) {
                break;
            }
            if (t < earliest) {
                continue;
            }
            reach = k;
            int need = next + (!chosen.isEmpty() && phrase.wordStarts.get(k) && rnd.nextFloat() < kind.pause ? 1 : 0);
            if (t < need) {
                continue;
            }
            chosen.add(k);
            next = t + kind.gap + (rnd.nextFloat() < kind.slow ? 1 : 0);
        }
        if (!chosen.isEmpty() && reach > chosen.get(chosen.size() - 1)
                && tickOf[phrase.candidates.get(reach)] - tickOf[phrase.candidates.get(chosen.get(chosen.size() - 1))]
                >= kind.gap) {
            chosen.add(reach);
        }
        return chosen.stream().mapToInt(Integer::intValue).toArray();
    }

    private static void emit(List<Beat> beats, List<Integer> candidates, int[] range, int[] tickOf, End end,
                             boolean sentence, Kind kind, float own, RandomGenerator rnd) {
        for (int k = 0; k < range.length; k++) {
            int index = candidates.get(range[k]);
            boolean last = k == range.length - 1;
            float volume;
            float pitch;
            if (last) {
                // a phrase of one stroke is not all close: it keeps most of an opening stroke's weight
                volume = range.length == 1 ? Math.max(end.volume, 0.9f) : end.volume;
                pitch = end.pitch;
            } else if (k == 0) {
                volume = sentence ? 1.12f : 1.0f;
                pitch = sentence ? 1.02f : 1.0f;
            } else {
                // inside the phrase: a little softer at random, and a slow fall in pitch towards its end
                volume = 0.82f + 0.12f * rnd.nextFloat();
                pitch = 1.0f - 0.04f * k / range.length;
            }
            float wobble = 1.0f + (rnd.nextFloat() * 2.0f - 1.0f) * kind.wobble;
            beats.add(new Beat(index, tickOf[index], last, clamp(kind.volume * volume, 0.01f, 1.0f),
                    clamp(kind.pitch * own * pitch * wobble, 0.5f, 2.0f)));
        }
    }

    /**
     * The key of the next stroke: the space bar for the last of a phrase, else one of the voice's keys, never the
     * one heard just before.
     */
    static String pick(Kind kind, boolean last, String previous, RandomGenerator rnd) {
        if (last && !SPACE.equals(previous)) {
            return SPACE;
        }
        String[] keys = kind.keys;
        int skip = -1;
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(previous)) {
                skip = i;
            }
        }
        if (skip < 0) {
            return keys[rnd.nextInt(keys.length)];
        }
        int i = rnd.nextInt(keys.length - 1);
        return keys[i >= skip ? i + 1 : i];
    }

    /** The mark at {@code i} ends a phrase (and how), or null: a point inside a number or a hyphen in a word don't. */
    private static End end(CharSequence text, int i) {
        char c = text.charAt(i);
        boolean between = i > 0 && i + 1 < text.length()
                && Character.isLetterOrDigit(text.charAt(i - 1)) && Character.isLetterOrDigit(text.charAt(i + 1));
        return switch (c) {
            case '?' -> End.ASK;
            case '!' -> End.CRY;
            case '.', '…' -> between ? null : End.STOP;
            case ',', ';', ':', '—', '–' -> between && c != '—' && c != '–' ? null : End.COMMA;
            case '-' -> i > 0 && i + 1 < text.length() && text.charAt(i - 1) == ' ' && text.charAt(i + 1) == ' '
                    ? End.COMMA : null;
            default -> null;
        };
    }

    private static boolean wordStart(CharSequence text, int i, boolean rowBreak) {
        if (i == 0 || rowBreak) {
            return true;
        }
        char p = text.charAt(i - 1);
        if (Character.isLetterOrDigit(p)) {
            return false;
        }
        // an apostrophe inside a word (don't, geht's) does not start a new one
        return !((p == '\'' || p == '’') && i >= 2 && Character.isLetter(text.charAt(i - 2)));
    }

    private static boolean vowel(char c) {
        return "aeiouyäöüáàâéèêíìîóòôúùûAEIOUYÄÖÜ".indexOf(c) >= 0;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /**
     * One listener's ear: the plan of the page on show, the key heard last (never twice in a row) and when (never
     * two strokes crowded, so the opening stroke of a line and the typewriter's first don't land on each other).
     * One per player, kept by NpcPresence.
     */
    static final class Ear {
        private String page;
        private String npc;
        private List<Beat> beats = List.of();
        private int next;
        private String lastKey;
        private long lastTick = Long.MIN_VALUE / 4;

        /**
         * The typewriter showed characters {@code before} to {@code shown} of {@code page} on tick {@code now}: the
         * stroke to play, or null. A new page (another String, or typing from the start) gets a new plan; a jump over
         * several strokes at once (the player clicked the typing away) plays none.
         */
        Stroke typed(String npc, Kind kind, float own, String page, int before, int shown, double cps, long now,
                     RandomGenerator rnd) {
            // identity on purpose: a new page is a new String even when it reads the same
            if (before == 0 || page != this.page || !npc.equals(this.npc)) {
                this.page = page;
                this.npc = npc;
                beats = plan(page, cps, kind, own, rnd);
                next = 0;
            }
            Beat hit = null;
            int due = 0;
            while (next < beats.size() && beats.get(next).index() < shown) {
                if (beats.get(next).index() >= before) {
                    hit = beats.get(next);
                    due++;
                }
                next++;
            }
            if (due != 1 || now - lastTick < MIN_GAP) {
                return null;
            }
            return strike(kind, hit.last(), hit.volume(), hit.pitch(), now, rnd);
        }

        /** A line begins (the cue) or a short bark: one opening stroke, unless one was just heard. */
        Stroke opening(Kind kind, float own, long now, RandomGenerator rnd) {
            if (now - lastTick < MIN_GAP) {
                return null;
            }
            float wobble = 1.0f + (rnd.nextFloat() * 2.0f - 1.0f) * kind.wobble;
            return strike(kind, false, clamp(kind.volume * 1.12f, 0.01f, 1.0f),
                    clamp(kind.pitch * own * 1.02f * wobble, 0.5f, 2.0f), now, rnd);
        }

        private Stroke strike(Kind kind, boolean last, float volume, float pitch, long now, RandomGenerator rnd) {
            String key = pick(kind, last, lastKey, rnd);
            lastKey = key;
            lastTick = now;
            return new Stroke(key, volume, pitch);
        }
    }
}
