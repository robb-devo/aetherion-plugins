package de.aetherion.items.dungeon;

import de.aetherion.items.item.ItemSlotLabel;
import de.aetherion.items.item.LoreGlossary;
import de.aetherion.items.item.LoreLayout;
import de.aetherion.items.item.LoreLocale;
import org.bukkit.ChatColor;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Every line a piece of dungeon gear or a sigil can show has a German twin in {@code lang/de.yml}, and the German
 * reads back to the same English (the language layer stores English and shows German).
 */
class DeepTooltipTest {

    private static final Pattern LETTER = Pattern.compile("\\p{L}{3,}");

    @BeforeAll
    static void german() {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getResource(anyString())).thenAnswer(inv ->
                DeepTooltipTest.class.getClassLoader().getResourceAsStream(inv.getArgument(0)));
        when(plugin.getLogger()).thenReturn(Logger.getLogger("deep-tooltip"));
        LoreLocale.load(plugin);
        assertTrue(LoreLocale.ready(), "lang/de.yml loads");
    }

    @Test
    void everyGearLineHasAGermanTwin() {
        List<String> gaps = new ArrayList<>();
        int checked = 0;
        for (String id : DeepGear.gearIds()) {
            DeepGear.Kind kind = DeepGear.parse(id);
            for (DeepTrait trait : DeepTrait.values()) {
                for (int core = 0; core <= DungeonLadder.MAX_CORE; core++) {
                    boolean marked = (trait.ordinal() + core) % 2 == 0;
                    boolean inside = core % 2 == 0;
                    List<String> written = DeepTooltip.lines(id, kind, core, trait, marked, inside);
                    for (String line : written) {
                        assertTrue(ChatColor.stripColor(line).length() <= LoreLayout.WRAP,
                                id + ": English row fits the line: " + line);
                    }
                    List<String> english = LoreLayout.normalize(written, id, DeepGear.rarity(kind.rung()));
                    List<String> german = LoreLocale.toGerman(english, id);
                    collectGaps(id, english, german, gaps);
                    assertEquals(rows(english), rows(german), id + ": no German row runs over the line\n"
                            + String.join("\n", plain(german)));
                    checked++;
                }
            }
        }
        assertTrue(checked > 2000, "every piece, trait and core state was looked at");
        assertTrue(gaps.isEmpty(), "lines without German:\n" + String.join("\n", gaps));
    }

    @Test
    void everySigilLineHasAGermanTwin() {
        List<String> gaps = new ArrayList<>();
        for (DungeonCalling calling : DungeonCalling.values()) {
            for (int rank = 1; rank <= Callings.MAX_RANK; rank++) {
                List<String> english = LoreLayout.normalize(DeepTooltip.sigilLines(calling, rank), calling.sigilId(), null);
                collectGaps(calling.sigilId(), english, LoreLocale.toGerman(english, calling.sigilId()), gaps);
            }
        }
        assertTrue(gaps.isEmpty(), "lines without German:\n" + String.join("\n", gaps));
    }

    @Test
    void everyNameAndSlotLabelHasAGermanTwin() {
        List<String> ids = new ArrayList<>(DeepGear.gearIds());
        for (DungeonCalling calling : DungeonCalling.values()) {
            ids.add(calling.sigilId());
        }
        for (String id : ids) {
            String name = DeepNames.name(id);
            assertNotNull(name, id + " has a name");
            String german = LoreLocale.germanName(name);
            assertNotNull(german, "German name for " + name);
            assertEquals(name, LoreLocale.englishName(german), "name reads back: " + name);
            String label = ItemSlotLabel.plain(id);
            assertNotNull(label, id + " has a type line");
            assertNotNull(LoreGlossary.slot(label), "German type line for " + label);
        }
        for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
            String marked = DeepGear.markName(rung) + " " + DeepNames.name(DungeonCalling.VANGUARD.itemId(DungeonPiece.HELMET, rung));
            String german = LoreLocale.germanName(marked);
            assertNotNull(german, "German name for " + marked);
            assertEquals(marked, LoreLocale.englishName(german));
        }
    }

    @Test
    void theEntryNoteAndCoreHintsAreGermanToo() {
        for (String line : List.of(DeepTooltip.ENTRY_NOTE, de.aetherion.items.item.DungeonCore.BOSS_CORE_HINT,
                de.aetherion.items.item.DungeonCore.AETHERION_CORE_HINT)) {
            List<String> german = LoreLocale.toGerman(List.of(line), "iron_sword");
            assertFalse(german.isEmpty());
            assertFalse(plain(german).equals(plain(List.of(line))), "German for: " + line);
        }
    }

    private static void collectGaps(String id, List<String> english, List<String> german, List<String> gaps) {
        java.util.Set<String> germanLines = new java.util.HashSet<>(plain(german));
        for (String line : plain(english)) {
            if (LETTER.matcher(line).find() && germanLines.contains(line) && !sameInBoth(line)) {
                String gap = id + ": " + line;
                if (!gaps.contains(gap) && gaps.size() < 40) {
                    gaps.add(gap);
                }
            }
        }
    }

    /** A line that is right in both languages (none so far; the hook keeps the reason in one place). */
    private static boolean sameInBoth(String line) {
        return false;
    }

    /** Rows that are not story text: German must not need more of them than English. */
    private static long rows(List<String> lore) {
        return lore.stream().filter(line -> line != null && !line.isBlank() && !line.startsWith(LoreLayout.FLAVOR)).count();
    }

    private static List<String> plain(List<String> lore) {
        List<String> out = new ArrayList<>();
        for (String line : lore) {
            String stripped = line == null ? "" : ChatColor.stripColor(line).trim();
            if (!stripped.isEmpty()) {
                out.add(stripped);
            }
        }
        return out;
    }
}
