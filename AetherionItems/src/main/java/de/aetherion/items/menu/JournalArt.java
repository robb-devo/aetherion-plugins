package de.aetherion.items.menu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.aetherion.core.api.PageMotion;
import de.aetherion.items.skill.tree.SkillArt;
import net.kyori.adventure.text.format.TextColor;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The numbers of the Journal's page motion ({@code journal-art.json}, written by tools/journal_anim.py: the marker
 * reds, the motions, the tints) for Core's {@link PageMotion}, which turns, unfolds and folds the book's pages on
 * the wire. The skill pages' own table ({@link SkillArt#pageMotion}) stays as it is; this adds the Journal's to it.
 */
public final class JournalArt {

    private static final JsonObject ART = load();

    private JournalArt() {
    }

    private static JsonObject load() {
        try (InputStream in = JournalArt.class.getResourceAsStream("/journal-art.json")) {
            if (in == null) {
                throw new IllegalStateException("journal-art.json is missing from the jar");
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("journal-art.json cannot be read", ex);
        }
    }

    /** Both tables in one: the skill pages' (the call ring's breath, a plain kit page's fade) and the Journal's. */
    public static PageMotion.Table pageMotion() {
        PageMotion.Table skills = SkillArt.pageMotion();
        JsonArray redList = ART.getAsJsonArray("reds");
        int[] reds = new int[redList.size()];
        for (int i = 0; i < reds.length; i++) {
            reds[i] = redList.get(i).getAsInt();
        }
        Map<Integer, Integer> tints = new HashMap<>();
        Map<Integer, Integer> lift = new HashMap<>(skills.lift());
        JsonArray names = ART.getAsJsonArray("tints");
        JsonObject inks = ART.getAsJsonObject("tint_colours");
        JsonObject pages = ART.getAsJsonObject("page_colours");
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i).getAsString();
            TextColor ink = TextColor.fromHexString(inks.get(name).getAsString());
            TextColor page = TextColor.fromHexString(pages.get(name).getAsString());
            if (ink == null || page == null) {
                throw new IllegalStateException("journal-art.json: tint " + name);
            }
            tints.put(ink.value(), i);
            lift.put(ink.value(), page.value());
        }
        Map<String, Integer> motions = new HashMap<>();
        for (Map.Entry<String, JsonElement> motion : ART.getAsJsonObject("motions").entrySet()) {
            motions.put(motion.getKey(), motion.getValue().getAsInt());
        }
        PageMotion.Journal journal = new PageMotion.Journal(reds, ART.get("ticks").getAsInt(),
                ART.get("tint_slots").getAsInt(), Map.copyOf(tints), Map.copyOf(motions),
                ART.get("sheet_f").getAsInt(), ART.get("sheet_b").getAsInt());
        return new PageMotion.Table(skills.reds(), skills.ticks(), skills.fadeIn(), skills.pulse(), Map.copyOf(lift),
                journal);
    }

    /**
     * Server ticks after a page turn was sent at which the icons of the page the sheet leaves, then of the page it
     * lands on, change ({@code forward}: a ribbon further right).
     */
    public static int[] stageTicks(boolean forward) {
        JsonArray ticks = ART.getAsJsonObject("stage_ticks").getAsJsonArray(forward ? "forward" : "backward");
        return new int[] {ticks.get(0).getAsInt(), ticks.get(1).getAsInt()};
    }

    /** The reader's words for a sub-page's plate and way ({@link PageMotion#reader}). */
    public static String german(String word) {
        return JournalDe.crumb(word);
    }
}
