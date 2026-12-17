package de.aetherion.quests.npc;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The NPC days' plan (quests-life.json of life.py) as LifeDirector reads it, and the plan the jar bundles. */
class LifePlanTest {

    private static final String SMALL = """
            {"version": 1, "world": "world",
             "props": {"broom": 8970, "hammer": 8971},
             "hands": {"sweep": "prop:broom", "look": null},
             "proof": [[1, 64, 2, "stone"]],
             "npcs": {
               "Sweeper": {"trade": "sweeper", "day": "sweeper", "stay": false,
                 "posts": {
                   "main": {"at": [0.5, 65.0, 0.5], "yaw": 180.0, "kind": "main", "acts": ["sweep"], "talk": true},
                   "break": {"at": [10.5, 65.0, 0.5], "yaw": 90.0, "kind": "break", "acts": ["eat"], "talk": false},
                   "home": {"at": [0.5, 65.0, 10.5], "yaw": 0.0, "kind": "home", "acts": [], "talk": false, "inside": true},
                   "stack": {"at": [3.5, 65.0, 3.5], "yaw": 0.0, "kind": "work", "acts": ["carry"],
                             "aux": {"at": [5.5, 65.0, 3.5], "yaw": -90.0, "way": [[3.5, 65.0, 3.5], [5.5, 65.0, 3.5]]}}
                 },
                 "hours": [[22500, 1000, ["home"]], [1000, 6000, ["main", "nowhere"]], [6000, 7200, ["break"]],
                           [7200, 22500, ["main"]]],
                 "walks": {
                   "main>break": {"way": [[0.5, 65.0, 0.5], [5.5, 65.0, 0.5], [10.5, 65.0, 0.5]], "doors": []},
                   "home>main": {"way": [[0.5, 65.0, 10.5], [0.5, 65.0, 6.5], [0.5, 65.0, 0.5]], "doors": [[0, 65, 7]]},
                   "bad>walk": {"way": [[0.5, 65.0, 0.5]], "doors": []}
                 }},
               "nobody": {"posts": {"home": {"at": [0, 0, 0], "yaw": 0}}, "hours": []}
             },
             "cast": {"stall_bread": {"name": "Tam Loaf", "title": "Baker", "skin": "life_baker",
                                      "hand": "prop:bread_tray", "icon": "BREAD", "colour": "GOLD", "voice": "warm",
                                      "slim": true, "lines": {"en": ["Still warm."], "de": ["Noch warm."]}}},
             "events": [{"id": "catch_in", "actor": "Stall_Fish", "post": "main", "hours": [22500, 2500],
                         "at": [52.5, 65.0, -288.5], "every": 24000, "gift": "COOKED_COD",
                         "crowd": [[48.5, 65.0, -288.5, -90.0], [49.5, 65.0, -290.5]], "tables": []}]
            }
            """;

    @Test
    void readsPostsHoursWalks() {
        LifePlan plan = LifePlan.parse(new StringReader(SMALL));
        assertEquals("world", plan.world());
        assertEquals(8971, plan.props().get("hammer"));
        assertEquals("prop:broom", plan.hand("sweep"));
        assertNull(plan.hand("look"));
        assertEquals(1, plan.proof().size());

        LifePlan.Npc n = plan.npc("SWEEPER");
        assertNotNull(n, "ids are read lower case");
        assertNull(plan.npc("nobody"), "an NPC without a main post is dropped");
        assertEquals("main", n.main().key());
        assertTrue(n.main().talk());
        assertFalse(n.post("home").talk());
        assertTrue(n.post("home").inside());
        assertEquals(180f, n.main().yaw());
        assertNotNull(n.post("stack").aux());
        assertEquals(2, n.post("stack").aux().way().size());

        // hours: unknown posts are left out, an hour wraps past the day's end
        assertEquals(List.of("main"), n.postsAt(3000));
        assertEquals(List.of("home"), n.postsAt(23000));
        assertEquals(List.of("home"), n.postsAt(500));
        assertEquals(List.of("break"), n.postsAt(6500));

        // walks: a one-point walk is no walk
        assertEquals(2, n.walks().size());
    }

    @Test
    void waysGoBothWaysAndByMain() {
        LifePlan.Npc n = LifePlan.parse(new StringReader(SMALL)).npc("sweeper");
        List<LifePlan.Point> there = n.way("main", "break");
        assertEquals(3, there.size());
        assertEquals(10.5, there.get(2).x());

        List<LifePlan.Point> back = n.way("break", "main");
        assertEquals(3, back.size());
        assertEquals(10.5, back.get(0).x(), "walked back the other way");
        assertEquals(0.5, back.get(2).x());

        // break -> home has no walk of its own: by way of main, the meeting point once
        List<LifePlan.Point> via = n.way("break", "home");
        assertNotNull(via);
        assertEquals(5, via.size());
        assertEquals(10.5, via.get(4).z());
        assertEquals(1, n.doors("break", "home").size());
        assertEquals(0, n.doors("main", "break").size());
        assertEquals(List.of(), n.way("main", "main"));
        assertNull(n.way("main", "stack"), "no walk to a post the plan has no way to");
    }

    @Test
    void castAndEvents() {
        LifePlan plan = LifePlan.parse(new StringReader(SMALL));
        LifePlan.Cast c = plan.cast().get("stall_bread");
        assertEquals("Tam Loaf", c.name());
        assertEquals("life_baker", c.skin());
        assertTrue(c.slim());
        assertEquals(List.of("Noch warm."), c.de());

        LifePlan.Event e = plan.events().get(0);
        assertEquals("stall_fish", e.actor(), "actor ids lower case");
        assertTrue(e.open(23000));
        assertTrue(e.open(2000));
        assertFalse(e.open(3000));
        assertEquals(2, e.crowd().size());
        assertEquals(-90f, e.crowdYaw().get(0));
        assertEquals(0f, e.crowdYaw().get(1), "a crowd spot without a yaw faces south");
        assertEquals(24000, e.every());
    }

    @Test
    void theClock() {
        assertEquals(7, LifePlan.dayTick(24000L * 5 + 7));
        assertEquals(23999, LifePlan.dayTick(-1));
        assertTrue(LifePlan.within(23000, 22500, 1000));
        assertTrue(LifePlan.within(0, 22500, 1000));
        assertFalse(LifePlan.within(1000, 22500, 1000));
        assertTrue(LifePlan.within(5999, 1000, 6000));
        assertFalse(LifePlan.within(6000, 1000, 6000));
        assertTrue(LifePlan.within(12345, 0, 0), "from == to is the whole day");
        assertTrue(LifePlan.within(24500, 0, 1000), "ticks past a day wrap");
        for (String id : List.of("harbourmaster", "a", "stall_bread", "")) {
            int late = LifePlan.lateness(id, 400);
            assertTrue(late >= 0 && late <= 400);
            assertEquals(late, LifePlan.lateness(id, 400), "the same every day");
        }
        assertEquals(0, LifePlan.lateness(null, 400));
        assertEquals(0, LifePlan.lateness("x", 0));
    }

    /** A round goes post after post again and again; a once-through (the lamps) stays at its last post. */
    @Test
    void roundsAndOnceThrough() {
        LifePlan.Hour evening = new LifePlan.Hour(11500, 15500, List.of("lamp1", "lamp2", "lamp3"));
        assertEquals(0, LifePlan.cycleAt(11500, evening, 3, false));
        assertEquals(1, LifePlan.cycleAt(11800, evening, 3, false));
        assertEquals(2, LifePlan.cycleAt(12100, evening, 3, false));
        assertEquals(2, LifePlan.cycleAt(15000, evening, 3, false), "the lamplighter stays at the last lamp");
        LifePlan.Hour night = new LifePlan.Hour(15500, 22500, List.of("watch1", "watch2", "watch3"));
        assertEquals(0, LifePlan.cycleAt(15500, night, 3, true));
        assertEquals(1, LifePlan.cycleAt(16400, night, 3, true));
        assertEquals(2, LifePlan.cycleAt(17300, night, 3, true));
        assertEquals(0, LifePlan.cycleAt(18200, night, 3, true), "the watch goes round again");
        LifePlan.Hour dawn = new LifePlan.Hour(22500, 1000, List.of("lamp1", "lamp2", "lamp3", "lamp4"));
        assertEquals(1, LifePlan.cycleAt(22800, dawn, 4, false));
        assertEquals(3, LifePlan.cycleAt(500, dawn, 4, false), "an hour across the day's end counts on");
        assertEquals(0, LifePlan.cycleAt(500, dawn, 1, false));
        assertEquals(0, LifePlan.cycleAt(500, null, 4, true));
    }

    /** The plan the jar ships: whole days, real walks, events and cast that fit together. */
    @Test
    void theBundledPlan() throws Exception {
        LifePlan plan;
        try (InputStream raw = getClass().getResourceAsStream("/life/quests-life.json")) {
            assertNotNull(raw, "life/quests-life.json is bundled");
            plan = LifePlan.parse(new InputStreamReader(raw, StandardCharsets.UTF_8));
        }
        assertTrue(plan.npcs().size() >= 40, "the island's people: " + plan.npcs().size());
        assertFalse(plan.proof().isEmpty(), "a few blocks to check the island by");
        for (Map.Entry<String, Integer> p : plan.props().entrySet()) {
            assertTrue(p.getValue() >= 8970 && p.getValue() <= 8999, "life_props code of " + p.getKey());
        }
        for (String hand : plan.npcs().values().stream().flatMap(n -> n.posts().values().stream())
                .flatMap(p -> p.acts().stream()).map(plan::hand).filter(h -> h != null && h.startsWith("prop:")).toList()) {
            assertTrue(plan.props().containsKey(hand.substring(5)), "a prop for " + hand);
        }
        List<String> problems = new ArrayList<>();
        for (LifePlan.Npc n : plan.npcs().values()) {
            assertNotNull(n.main(), n.id() + " has a main post");
            for (int t = 0; t < LifePlan.DAY; t += 250) {
                LifePlan.Hour h = n.hourAt(t);
                if (h == null || h.posts().isEmpty()) {
                    problems.add(n.id() + ": no hour at " + t);
                    break;
                }
            }
            for (LifePlan.Walk w : n.walks().values()) {
                assertTrue(w.way().size() >= 2);
                assertNotNull(n.post(w.from()), n.id() + " walk from " + w.from());
                assertNotNull(n.post(w.to()), n.id() + " walk to " + w.to());
            }
            if (n.stay()) {
                assertEquals(1, n.posts().size(), n.id() + " stays at its main post");
                continue;
            }
            // every post can be walked to from main and back (a quest NPC goes home to its main post for a talk)
            for (String key : n.posts().keySet()) {
                if (n.way("main", key) == null || n.way(key, "main") == null) {
                    problems.add(n.id() + ": no way between main and " + key);
                }
            }
            // the posts of the day follow each other on walks
            List<LifePlan.Hour> hours = n.hours();
            for (int i = 0; i < hours.size(); i++) {
                List<String> here = hours.get(i).posts();
                List<String> next = hours.get((i + 1) % hours.size()).posts();
                if (here.isEmpty() || next.isEmpty()) {
                    continue;
                }
                for (int k = 0; k + 1 < here.size(); k++) {
                    if (n.way(here.get(k), here.get(k + 1)) == null) {
                        problems.add(n.id() + ": no way " + here.get(k) + " > " + here.get(k + 1));
                    }
                }
                String last = here.get(here.size() - 1);
                if (n.way(last, next.get(0)) == null) {
                    problems.add(n.id() + ": no way " + last + " > " + next.get(0));
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
        for (LifePlan.Cast c : plan.cast().values()) {
            assertNotNull(plan.npc(c.id()), "an ambient keeper has a day: " + c.id());
            assertFalse(c.en().isEmpty(), c.id() + " says something");
            assertFalse(c.de().isEmpty(), c.id() + " says something in German");
            assertTrue(c.skin() == null || c.skin().startsWith("life_"), c.id() + " wears a cast skin");
            if (c.skin() != null) {
                try (InputStream png = getClass().getResourceAsStream("/skins/cast/" + c.skin() + ".png")) {
                    assertNotNull(png, c.id() + "'s skin " + c.skin() + " is bundled");
                }
            }
        }
        for (LifePlan.Event e : plan.events()) {
            LifePlan.Npc host = plan.npc(e.actor());
            assertNotNull(host, "event " + e.id() + " has its NPC");
            assertNotNull(host.post(e.post()), "event " + e.id() + " has its post");
            boolean meets = false;
            for (int t = 0; t < LifePlan.DAY && !meets; t += 100) {
                meets = e.open(t) && host.postsAt(t).contains(e.post());
            }
            assertTrue(meets, "event " + e.id() + " can happen: its NPC is at its post in its hours");
        }
    }
}
