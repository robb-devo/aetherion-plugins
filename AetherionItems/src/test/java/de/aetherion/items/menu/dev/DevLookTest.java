package de.aetherion.items.menu.dev;

import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.PageMotion;
import de.aetherion.items.skill.tree.SkillArt;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The DEV menu's look ({@link DevLook}): what sits under a slot, and that a page's written lines reach the client in
 * their row fonts. With -Ddev.samples=&lt;file&gt; the pages are written for tools/render_title.py and the client
 * probe: every hub with its real lines, and the slots the other page classes fill (shelves, the isle pages, the
 * Booster Lab, a confirm page).
 */
class DevLookTest {

    private static final int[] NAV = {DevLook.BACK, DevLook.CLOSE, DevLook.INFO, DevLook.SEARCH};

    private static List<Integer> slots(int[]... groups) {
        List<Integer> out = new ArrayList<>();
        for (int[] group : groups) {
            for (int slot : group) {
                out.add(slot);
            }
        }
        return out;
    }

    private static int[] range(int from, int to) {
        int[] out = new int[to - from + 1];
        for (int i = 0; i < out.length; i++) {
            out[i] = from + i;
        }
        return out;
    }

    /** The isle pages' block: columns 1..7 of rows 1..4, the first {@code count} of them. */
    private static int[] block(int count) {
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            out[i] = 10 + 9 * (i / 7) + i % 7;
        }
        return out;
    }

    private static DevLook.Sheet lines(String... names) {
        DevLook.Sheet sheet = new DevLook.Sheet();
        for (int i = 0; i < names.length; i++) {
            if (names[i] != null) {
                sheet.line(DevLook.LINES[i], names[i]);
            }
        }
        return sheet;
    }

    private static List<Integer> lineSlots(DevLook.Sheet sheet, int[]... more) {
        List<Integer> out = new ArrayList<>(sheet.lines.keySet());
        out.addAll(slots(more));
        return out;
    }

    @Test
    void aListSitsInPocketsAndWhatStandsAloneOnASeal() {
        DevLook.Sheet sheet = new DevLook.Sheet();
        Map<Integer, ChromePage.Mark> marks = DevLook.marks(slots(new int[]{4}, block(13), new int[]{34}, NAV), sheet);
        assertEquals(ChromePage.Mark.SEAL, marks.get(4), "the page's own seal at the head of the book");
        assertEquals(ChromePage.Mark.POCKET, marks.get(10));
        assertEquals(ChromePage.Mark.POCKET, marks.get(24));
        assertEquals(ChromePage.Mark.SEAL, marks.get(34), "a pocket alone would read as a hole in the page");
        assertEquals(ChromePage.Mark.BUTTON, marks.get(DevLook.BACK));
        assertNull(marks.get(40));
    }

    @Test
    void fewThingsSitOnSealsSmallWhereTheyTouch() {
        Map<Integer, ChromePage.Mark> marks = DevLook.marks(slots(new int[]{4, 10, 11, 12, 14, 15, 16, 29, 33}, NAV),
                new DevLook.Sheet());
        assertEquals(ChromePage.Mark.SEAL, marks.get(4));
        assertEquals(ChromePage.Mark.BUTTON, marks.get(11));
        assertEquals(ChromePage.Mark.SEAL, marks.get(29));
        assertEquals(ChromePage.Mark.SEAL, marks.get(33));
    }

    @Test
    void theBoosterLabsWellIsASealEvenEmpty() {
        DevLook.Sheet sheet = new DevLook.Sheet();
        DevBoosterLab.look(sheet);
        // the empty well holds a carrier, which is nothing to see: it is not among the filled slots
        Map<Integer, ChromePage.Mark> marks = DevLook.marks(slots(new int[]{4},
                new int[]{19, 20, 21, 23, 24, 25, 28, 29, 30, 32, 33, 34}, NAV), sheet);
        assertEquals(ChromePage.Mark.SEAL, marks.get(DevBoosterLab.WELL));
        assertEquals(ChromePage.Mark.BUTTON, marks.get(4), "small above the well: two full seals would touch");
        assertEquals(ChromePage.Mark.POCKET, marks.get(19));
        assertEquals(ChromePage.Mark.POCKET, marks.get(34));
    }

    @Test
    void writtenLinesKeepTheirRowFonts() {
        DevLook.Sheet sheet = lines("Items", "Player", null, null, null, "Skills");
        Component title = DevLook.title(ChromePage.Theme.AETHER, "DEV", DevLook.marks(lineSlots(sheet, NAV), sheet), sheet);
        String json = GsonComponentSerializer.gson().serialize(title);
        assertTrue(json.contains("aetherion:jrn_line_0") && json.contains("aetherion:jrn_line_1"), json);
        assertTrue(json.contains("\"Items\"") && json.contains("\"Skills\""));
        // what a legacy title would have made of it: the words without their fonts, all in the title row
        String legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .serialize(title);
        assertFalse(legacy.contains("jrn_line"), "a legacy string cannot carry a font: DevLook.show must not use one");
    }

    private static String sample(String name, ChromePage.Theme theme, String plate, List<Integer> filled,
                                 DevLook.Sheet sheet) {
        Component title = DevLook.title(theme, plate, DevLook.marks(filled, sheet), sheet);
        // as it goes out: PageMotion fades in what is new and puts the page into page colours (the label lift)
        title = name.startsWith("move_") ? PageMotion.preview(title, null, 0, SkillArt.pageMotion())
                : PageMotion.lifted(title, SkillArt.pageMotion());
        return name + " 6 \t" + GsonComponentSerializer.gson().serialize(title);
    }

    @Test
    void samples() throws IOException {
        String out = System.getProperty("dev.samples");
        if (out == null) {
            return;
        }
        List<String> pages = new ArrayList<>();
        int[] pins = {46, 47, 48};
        // every hub as it is: its real lines (DevHubs), so the client shows whether each name sits well on its line
        DevLook.Sheet dash = null;
        for (DevMenu.Page hub : DevHubs.HUBS) {
            DevLook.Sheet sheet = new DevLook.Sheet();
            for (DevHubs.Line line : DevHubs.lines(hub)) {
                sheet.line(DevLook.LINES[line.line()], line.label());
            }
            boolean root = hub == DevMenu.Page.ROOT;
            if (root) {
                dash = sheet;
            }
            pages.add(sample("dev_hub_" + hub.name().toLowerCase(java.util.Locale.ROOT), DevTheme.info(hub).cat().theme,
                    DevTheme.plate(hub, null), lineSlots(sheet, NAV, root ? pins : new int[0]), sheet));
        }
        DevLook.Sheet shelf = new DevLook.Sheet();
        shelf.pockets = true;
        pages.add(sample("dev_shelf_long", DevTheme.Cat.ITEMS.theme, "DEV · SWORDS",
                slots(DevLook.SHELF, NAV, new int[]{DevLook.GIVE_ALL, DevLook.NEXT}), shelf));
        int[] few = {DevLook.SHELF[0], DevLook.SHELF[1], DevLook.SHELF[2], DevLook.SHELF[3], DevLook.SHELF[4]};
        pages.add(sample("dev_shelf_short", DevTheme.Cat.DASH.theme, "DEV · KITS", slots(few, NAV),
                new DevLook.Sheet()));
        pages.add(sample("dev_mine_isle", DevTheme.Cat.WORLD.theme, "DEV · MINING ISLE",
                slots(new int[]{4}, range(10, 16), range(19, 24), range(28, 34), NAV), new DevLook.Sheet()));
        pages.add(sample("dev_mine_events", DevTheme.Cat.WORLD.theme, "DEV · MINE EVENTS",
                slots(new int[]{4}, range(10, 16), range(19, 25), range(28, 31), new int[]{34}, NAV),
                new DevLook.Sheet()));
        pages.add(sample("dev_mine_cast", DevTheme.Cat.WORLD.theme, "DEV · MINE CAST",
                slots(new int[]{4, 10, 11, 12, 14, 15, 16, 29, 33}, NAV), new DevLook.Sheet()));
        DevLook.Sheet lab = new DevLook.Sheet();
        DevBoosterLab.look(lab);
        pages.add(sample("dev_booster_lab", DevTheme.Cat.ITEMS.theme, "DEV · BOOSTER LAB",
                slots(new int[]{4}, new int[]{19, 20, 21, 23, 24, 25, 28, 29, 30, 32, 33, 34}, NAV), lab));
        DevLook.Sheet danger = lines(null, "Wipe: Robb", null, "Ranks stay", null, null, "Keep", null, "Do it");
        pages.add(sample("dev_confirm", DevTheme.Cat.DANGER.theme, "DEV · CONFIRM", lineSlots(danger, NAV), danger));
        pages.add(sample("move_dev_dashboard", DevTheme.Cat.DASH.theme, "DEV", lineSlots(dash, NAV, pins), dash));
        Files.write(Path.of(out), pages, StandardCharsets.UTF_8);
    }
}
