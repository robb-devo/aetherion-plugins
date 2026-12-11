package de.aetherion.items.menu.dev;

import de.aetherion.core.api.TextWidth;
import de.aetherion.items.menu.dev.DevMenu.Page;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * The DEV menu's map (2026-12-11, Robb: "gucken, dass nichts doppelt ist ... in ein logisches Dev-Menü packen"):
 * every page has a home and a way back, every hub lists all of its pages, no hub lists a thing a second time, and
 * every written name fits its journal line.
 */
class DevMenuStructureTest {

    /** Journal line widths ({@code JournalPage.LEAF_LEFT_MAX}, {@code LEAF_RIGHT_MAX}). */
    private static final int LEFT_MAX = 63;
    private static final int RIGHT_MAX = 56;

    @Test
    void everyPageLeadsBackToTheDashboard() {
        for (Page page : Page.values()) {
            DevTheme.Info info = DevTheme.info(page);
            assertNotNull(info, page + " has no place in the map");
            Page cursor = page;
            int steps = 0;
            while (cursor != Page.ROOT) {
                Page parent = DevTheme.info(cursor).parent();
                assertNotNull(parent, cursor + " has no parent");
                assertTrue(parent != cursor, cursor + " is its own parent");
                cursor = parent;
                assertTrue(++steps <= 6, page + " is more than six steps from the dashboard");
            }
            if (page != Page.ROOT) {
                assertFalse(DevTheme.pageName(page).isBlank(), page + " has no name");
            }
        }
    }

    @Test
    void everyHubLineHasItsOwnPlaceAndFitsTheJournal() {
        List<String> tooWide = new ArrayList<>();
        for (Page hub : DevHubs.HUBS) {
            List<DevHubs.Line> lines = DevHubs.lines(hub);
            assertFalse(lines.isEmpty(), hub + " lists nothing");
            assertTrue(lines.size() > 1, hub + " lists a single thing: that is not a page of its own");
            Set<Integer> used = new HashSet<>();
            for (DevHubs.Line line : lines) {
                assertTrue(line.line() >= 0 && line.line() < DevLook.LINES.length, hub + ": line " + line.line());
                assertTrue(used.add(line.line()), hub + ": two things on line " + line.line());
                int width = TextWidth.legacy(line.label());
                int max = line.line() < 5 ? LEFT_MAX : RIGHT_MAX;
                assertTrue(width != TextWidth.UNKNOWN, hub + ": '" + line.label() + "' has a letter the font lacks");
                if (width > max) {
                    tooWide.add(hub + " '" + line.label() + "' " + width + "/" + max + " px");
                }
            }
        }
        assertTrue(tooWide.isEmpty(), "names wider than their journal line: " + tooWide);
    }

    @Test
    void hubLinksOpenRealPagesWhoseBackComesHere() {
        for (Page hub : DevHubs.HUBS) {
            for (DevHubs.Line line : DevHubs.lines(hub)) {
                if (!line.action().startsWith("page:")) {
                    continue;
                }
                Page target;
                try {
                    target = Page.valueOf(line.action().substring("page:".length()));
                } catch (IllegalArgumentException missing) {
                    fail(hub + " links to a page that is gone: " + line.action());
                    return;
                }
                // The dashboard's right page and the Content Kit point into other categories on purpose.
                if (hub == Page.ROOT && line.line() >= 5 || hub == Page.CONTENT_KIT) {
                    continue;
                }
                assertEquals(hub, DevTheme.info(target).parent(),
                        hub + " opens " + target + ", but Back there leads to " + DevTheme.info(target).parent());
            }
        }
    }

    @Test
    void everyHubListsAllOfItsPages() {
        Set<Page> hubs = new HashSet<>(DevHubs.HUBS);
        for (Page page : Page.values()) {
            Page parent = DevTheme.info(page).parent();
            if (parent == null || !hubs.contains(parent) || page == Page.SEARCH || page == Page.CONFIRM) {
                continue;
            }
            boolean listed = DevHubs.lines(parent).stream().anyMatch(line -> line.action().equals("page:" + page.name()));
            assertTrue(listed, page + " lives under " + parent + ", but " + parent + " does not list it");
        }
    }

    @Test
    void nothingIsListedTwice() {
        Map<String, Page> seen = new HashMap<>();
        List<String> twice = new ArrayList<>();
        for (Page hub : DevHubs.HUBS) {
            if (hub == Page.CONTENT_KIT) {
                continue; // the Monkey / Homie view of things that live elsewhere
            }
            for (DevHubs.Line line : DevHubs.lines(hub)) {
                if (hub == Page.ROOT && line.line() >= 5) {
                    continue; // dashboard shortcuts
                }
                Page first = seen.putIfAbsent(line.action(), hub);
                if (first != null) {
                    twice.add(line.action() + " on " + first + " and " + hub);
                }
            }
        }
        assertTrue(twice.isEmpty(), "listed twice: " + twice);
    }

    @Test
    void everyResetAsksFirst() {
        for (DevHubs.Line line : DevHubs.lines(Page.CAT_DANGER)) {
            if (!line.action().startsWith("page:")) {
                assertTrue(DevMenu.requiresConfirm(line.action()), line.action() + " runs without asking");
                assertFalse(DevHubs.confirmLabel(line.action()).equals(line.action()),
                        line.action() + " has no confirm label");
            }
        }
        for (String action : List.of("skills:wipe", "tutorial:reset", "quests:reset-all", "island:wipe",
                "boss:kill-all", "lull:reset", "testbot:stopall", "mineisle:profile:reset", "mineisle:npcall:remove",
                "farmisle:profile:reset", "farmisle:npcall:remove", "fishisle:profile:reset", "fishisle:npcall:remove")) {
            assertTrue(DevMenu.requiresConfirm(action), action + " runs without asking");
            assertFalse(DevHubs.confirmDetails(action).isEmpty(), action + " does not say what it does");
            String subject = DevHubs.confirmSubject(action);
            assertFalse(subject.equals("This"), action + " has no name on the Confirm page");
            assertTrue(TextWidth.legacy(subject) <= LEFT_MAX, "'" + subject + "' is wider than its line");
        }
    }

    @Test
    void skillMilestonesStepBothWays() {
        assertEquals(10, DevPlayerPages.nextMilestone(1));
        assertEquals(25, DevPlayerPages.nextMilestone(10));
        assertEquals(25, DevPlayerPages.nextMilestone(17));
        assertEquals(150, DevPlayerPages.nextMilestone(100));
        assertEquals(150, DevPlayerPages.nextMilestone(150));
        assertEquals(1, DevPlayerPages.previousMilestone(1));
        assertEquals(1, DevPlayerPages.previousMilestone(10));
        assertEquals(10, DevPlayerPages.previousMilestone(17));
        assertEquals(100, DevPlayerPages.previousMilestone(150));
    }
}
