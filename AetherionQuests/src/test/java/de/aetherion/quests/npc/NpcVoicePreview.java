package de.aetherion.quests.npc;

import de.aetherion.quests.dialog.DialogPace;
import de.aetherion.quests.talk.TalkText;

import java.util.Locale;
import java.util.Random;

/**
 * Prints the strokes an NPC plays for a few lines, as the game paces them (the opening stroke of each line, the
 * typewriter at DialogPace's speed, the read gap between lines), one row per stroke: tick, key, volume, pitch.
 * AetherionItems/tools/voice_preview.py mixes the rows into a listening file; nothing in the game uses this.
 * <pre>
 * java -cp target/classes:target/test-classes:&lt;test classpath&gt; de.aetherion.quests.npc.NpcVoicePreview \
 *     WARM 1.03 7 "First line." "Second line."
 * </pre>
 */
final class NpcVoicePreview {

    private NpcVoicePreview() {
    }

    public static void main(String[] args) {
        NpcVoice.Kind kind = NpcVoice.Kind.valueOf(args[0].toUpperCase(Locale.ROOT));
        float own = Float.parseFloat(args[1]);
        Random rnd = new Random(Long.parseLong(args[2]));
        NpcVoice.Ear ear = new NpcVoice.Ear();
        long start = 0;
        for (int a = 3; a < args.length; a++) {
            String line = args[a];
            print(start, ear.opening(kind, own, start, rnd));
            // TalkUx.showLine: the line wrapped into rows, typed at DialogPace's speed from the next tick on
            String page = TalkText.wrap("§f" + line, DialogPace.WRAP_PX);
            int total = TalkText.visibleLength(page);
            double cps = DialogPace.charsPerTick();
            double acc = 0.0;
            int shown = 0;
            for (long t = start + 1; shown < total; t++) {
                int before = shown;
                acc += cps;
                while (acc >= 1.0 && shown < total) {
                    shown++;
                    acc -= 1.0;
                }
                if (shown != before) {
                    print(t, ear.typed("preview", kind, own, page, before, shown, cps, t, rnd));
                }
            }
            start += DialogPace.beat(line);
        }
    }

    private static void print(long tick, NpcVoice.Stroke stroke) {
        if (stroke != null) {
            System.out.printf(Locale.ROOT, "%d\t%s\t%.4f\t%.4f%n", tick, stroke.key(), stroke.volume(), stroke.pitch());
        }
    }
}
