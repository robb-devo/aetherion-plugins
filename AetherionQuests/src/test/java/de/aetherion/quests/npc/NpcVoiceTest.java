package de.aetherion.quests.npc;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The NPCs' typing voice (round islewalk, Robb 2026-12-18: "man soll dem immer gern zuhören können"): never a machine
 * gun, rests where a speaker rests, a soft close to every phrase, no key twice in a row, and every key in the pack.
 */
class NpcVoiceTest {

    private static final double CPS = 2.2;
    private static final String[] LINES = {
            "Weizen erledigt. Die Vögel schmollen. Gute Arbeit, Robb.",
            "Hello there, traveller! The ferry leaves at dawn, so mind the tide. Did you bring your ticket?",
            "§f§eMiss Ledger§f in der Capital — dein erster Knoten im Skill-Baum. Dann §dLark§f und §cSergeant Vex§f.",
            "§fBooster sitzt. Neue Booster findest du jederzeit im\n§f§eRezeptbuch§f. Als Nächstes: Temper, Lark.",
            "Hm... 2.5 coins? Don't you think that's a bit much?! Ausrüstungsgegenstände, extraordinarily so.",
            "Ok.",
    };

    /** The readable characters of a page, as TalkText.visibleCharAt counts them. */
    private static String visible(String legacy) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < legacy.length(); i++) {
            char c = legacy.charAt(i);
            if (c == '§' && i + 1 < legacy.length()) {
                i++;
                continue;
            }
            if (c != '\n') {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static List<NpcVoice.Beat> plan(String line, NpcVoice.Kind kind, long seed) {
        return NpcVoice.plan(line, CPS, kind, 1.0f, new Random(seed));
    }

    @Test
    void strokesNeverCrowdAndFallOnLettersAsTheyShow() {
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            for (String line : LINES) {
                String text = visible(line);
                // the tick each character shows on, counted like TalkUx's typewriter
                int[] shownAt = new int[text.length()];
                double acc = 0.0;
                int shown = 0;
                for (int tick = 1; shown < text.length(); tick++) {
                    acc += CPS;
                    while (acc >= 1.0 && shown < text.length()) {
                        shownAt[shown++] = tick;
                        acc -= 1.0;
                    }
                }
                for (long seed = 0; seed < 200; seed++) {
                    List<NpcVoice.Beat> beats = plan(line, kind, seed);
                    for (int b = 0; b < beats.size(); b++) {
                        NpcVoice.Beat beat = beats.get(b);
                        assertTrue(Character.isLetterOrDigit(text.charAt(beat.index())), line + " @" + beat.index());
                        assertEquals(shownAt[beat.index()], beat.tick(), "tick of " + beat.index() + " in " + line);
                        if (b > 0) {
                            assertTrue(beat.tick() - beats.get(b - 1).tick() >= NpcVoice.MIN_GAP,
                                    kind + " crowds at " + beat.tick() + " in " + line);
                        }
                    }
                }
            }
        }
    }

    @Test
    void everyPhraseClosesSoftlyOnItsLastStroke() {
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            for (String line : LINES) {
                for (long seed = 0; seed < 100; seed++) {
                    List<NpcVoice.Beat> beats = plan(line, kind, seed);
                    assertFalse(beats.isEmpty(), line);
                    assertTrue(beats.get(beats.size() - 1).last(), "the line closes: " + line);
                    List<NpcVoice.Beat> phrase = new ArrayList<>();
                    for (NpcVoice.Beat beat : beats) {
                        phrase.add(beat);
                        if (!beat.last()) {
                            continue;
                        }
                        for (int k = 0; k + 1 < phrase.size(); k++) {
                            assertTrue(beat.volume() < phrase.get(k).volume(),
                                    kind + ": the closing stroke is the softest of its phrase in " + line);
                        }
                        phrase.clear();
                    }
                }
            }
        }
    }

    @Test
    void aQuestionLiftsAndAStatementSettles() {
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            for (long seed = 0; seed < 100; seed++) {
                List<NpcVoice.Beat> ask = plan("Did you bring your ticket for the ferry?", kind, seed);
                List<NpcVoice.Beat> tell = plan("You did bring your ticket for the ferry.", kind, seed);
                float asked = ask.get(ask.size() - 1).pitch();
                float told = tell.get(tell.size() - 1).pitch();
                assertTrue(asked > kind.pitch && told < kind.pitch, kind + ": " + asked + " / " + told);
            }
        }
    }

    @Test
    void commasAndSentenceEndsGetTheirRest() {
        String line = "Aber das Wetter, sagt sie, wird morgen besser. Dann fahren wir los. Bis dann, Robb.";
        String text = visible(line);
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            for (long seed = 0; seed < 200; seed++) {
                List<NpcVoice.Beat> beats = plan(line, kind, seed);
                for (int b = 0; b + 1 < beats.size(); b++) {
                    if (!beats.get(b).last()) {
                        continue;
                    }
                    String between = text.substring(beats.get(b).index(), beats.get(b + 1).index());
                    boolean stop = between.contains(".") || between.contains("!") || between.contains("?");
                    int rest = kind.gap + (stop ? kind.stop : kind.comma);
                    assertTrue(beats.get(b + 1).tick() - beats.get(b).tick() >= rest,
                            kind + " rests too briefly after '" + between + "'");
                }
            }
        }
    }

    @Test
    void neverAMachineGun() {
        String line = LINES[1] + " " + LINES[4];
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            for (long seed = 0; seed < 50; seed++) {
                List<NpcVoice.Beat> beats = plan(line, kind, seed);
                Set<Integer> gaps = new HashSet<>();
                Set<Float> pitches = new HashSet<>();
                for (int b = 1; b < beats.size(); b++) {
                    gaps.add(beats.get(b).tick() - beats.get(b - 1).tick());
                    pitches.add(beats.get(b).pitch());
                }
                assertTrue(gaps.size() >= 3, kind + " ticks along evenly: " + gaps);
                assertTrue(pitches.size() > beats.size() / 2, kind + " repeats its pitches");
            }
        }
    }

    @Test
    void eachVoiceHasItsOwnPitchAndPace() {
        double[] pace = new double[NpcVoice.Kind.values().length];
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            int strokes = 0;
            for (long seed = 0; seed < 200; seed++) {
                for (String line : LINES) {
                    strokes += plan(line, kind, seed).size();
                }
            }
            pace[kind.ordinal()] = strokes;
        }
        assertTrue(pace[NpcVoice.Kind.BRIGHT.ordinal()] > pace[NpcVoice.Kind.WARM.ordinal()]);
        assertTrue(pace[NpcVoice.Kind.WARM.ordinal()] > pace[NpcVoice.Kind.GRUFF.ordinal()]);
        assertTrue(pace[NpcVoice.Kind.WARM.ordinal()] > pace[NpcVoice.Kind.OLD.ordinal()]);
        assertTrue(NpcVoice.Kind.GRUFF.pitch < NpcVoice.Kind.OLD.pitch);
        assertTrue(NpcVoice.Kind.OLD.pitch < NpcVoice.Kind.WARM.pitch);
        assertTrue(NpcVoice.Kind.WARM.pitch < NpcVoice.Kind.BRIGHT.pitch);
    }

    @Test
    void noKeyTwiceInARow() {
        Random rnd = new Random(7);
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            List<String> previous = new ArrayList<>(List.of(kind.keys));
            previous.add(NpcVoice.SPACE);
            previous.add(null);
            for (String before : previous) {
                for (int k = 0; k < 500; k++) {
                    boolean last = k % 3 == 0;
                    String key = NpcVoice.pick(kind, last, before, rnd);
                    assertNotEquals(before, key, kind + " after " + before);
                    if (last && !NpcVoice.SPACE.equals(before)) {
                        assertEquals(NpcVoice.SPACE, key, "a phrase closes on the space bar");
                    }
                }
            }
            // a whole talk through one ear: lines with their opening strokes, typed tick by tick
            NpcVoice.Ear ear = new NpcVoice.Ear();
            String heard = null;
            long now = 0;
            for (int round = 0; round < 30; round++) {
                for (String line : LINES) {
                    String page = new String(line);
                    heard = check(ear.opening(kind, 1.0f, now, rnd), heard);
                    int total = visible(page).length();
                    double acc = 0.0;
                    int shown = 0;
                    while (shown < total) {
                        now++;
                        int before = shown;
                        acc += CPS;
                        while (acc >= 1.0 && shown < total) {
                            shown++;
                            acc -= 1.0;
                        }
                        heard = check(ear.typed("npc", kind, 1.0f, page, before, shown, CPS, now, rnd), heard);
                    }
                    now += 28;
                }
            }
        }
    }

    private static String check(NpcVoice.Stroke stroke, String heard) {
        if (stroke == null) {
            return heard;
        }
        assertNotEquals(heard, stroke.key(), "the same key twice in a row");
        assertTrue(stroke.volume() > 0.0f && stroke.volume() <= 1.0f);
        assertTrue(stroke.pitch() >= 0.5f && stroke.pitch() <= 2.0f);
        return stroke.key();
    }

    @Test
    void theOpeningStrokeTakesTheTypewritersFirstAndAJumpPlaysNothing() {
        NpcVoice.Ear ear = new NpcVoice.Ear();
        Random rnd = new Random(3);
        String page = "Weizen erledigt. Die Vögel schmollen. Gute Arbeit, Robb.";
        List<NpcVoice.Beat> beats = NpcVoice.plan(page, CPS, NpcVoice.Kind.WARM, 1.0f, new Random(3));
        assertEquals(1, beats.get(0).tick(), "the first word strikes as it shows");
        assertNotNull(ear.opening(NpcVoice.Kind.WARM, 1.0f, 100, rnd));
        // the typewriter's first tick shows the first word: it gives way to the opening stroke a tick before
        assertNull(ear.typed("farmer", NpcVoice.Kind.WARM, 1.0f, page, 0, 2, CPS, 101, rnd));
        // the player clicks the typing away: everything shows at once, no burst of strokes
        assertNull(ear.typed("farmer", NpcVoice.Kind.WARM, 1.0f, page, 2, visible(page).length(), CPS, 102, rnd));
        // a new page (a new String, typing from the start) gets its own plan and strikes again
        String again = new String(page);
        assertNotNull(ear.typed("farmer", NpcVoice.Kind.WARM, 1.0f, again, 0, 2, CPS, 110, rnd));
    }

    @Test
    void aPageWithoutWordsStaysSilent() {
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            assertTrue(plan("...", kind, 1).isEmpty());
            assertTrue(plan("§f — !? ", kind, 1).isEmpty());
            assertTrue(plan("", kind, 1).isEmpty());
        }
    }

    /** Every key a voice can strike is an event of sounds_lullvane.json with its file, heard within VOICE_RANGE. */
    @Test
    void everyKeyIsInThePack() throws IOException {
        Path pack = Path.of("..", "AetherionItems", "resourcepack", "assets", "aetherion");
        assumeTrue(Files.isDirectory(pack), "the pack sits next to this module in the repo");
        JsonObject events = JsonParser.parseString(
                Files.readString(pack.resolve("sounds_lullvane.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Set<String> keys = new HashSet<>();
        keys.add(NpcVoice.SPACE);
        for (NpcVoice.Kind kind : NpcVoice.Kind.values()) {
            keys.addAll(List.of(kind.keys));
        }
        for (String key : keys) {
            String event = key.substring("aetherion:".length());
            assertTrue(events.has(event), "no event " + event + " in sounds_lullvane.json");
            JsonArray sounds = events.getAsJsonObject(event).getAsJsonArray("sounds");
            for (int i = 0; i < sounds.size(); i++) {
                JsonObject sound = sounds.get(i).getAsJsonObject();
                String file = sound.get("name").getAsString().substring("aetherion:".length()) + ".ogg";
                assertTrue(Files.isRegularFile(pack.resolve("sounds").resolve(file)), "missing " + file);
                assertEquals(NpcPresence.VOICE_RANGE, sound.get("attenuation_distance").getAsDouble(), 0.0,
                        event + " fades out where the server stops sending it");
            }
        }
    }
}
