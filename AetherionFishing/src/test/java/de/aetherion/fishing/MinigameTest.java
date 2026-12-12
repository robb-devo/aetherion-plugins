package de.aetherion.fishing;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The cast's rules without a server: the window, the gold spot, the tree's nodes, the wait, the nibbles, the tug. */
class MinigameTest {

    private static CastSession strike(double catchStat, int streak) {
        CastSession session = new CastSession(UUID.randomUUID(), new LureSchool(null));
        session.beginStrike(catchStat, 70, streak);
        return session;
    }

    @Test
    void windowGrowsWithFishCatchAndAHotStreak() {
        assertEquals(3, StrikeBar.zoneSize(0));
        assertEquals(4, StrikeBar.zoneSize(28));
        assertEquals(8, StrikeBar.zoneSize(500));
        assertEquals(4, StrikeBar.zoneSize(0, StrikeBar.HOT_STREAK));
        for (int i = 0; i < 200; i++) {
            CastSession session = strike(i % 150, i % 7);
            assertTrue(session.zoneStart >= 1 && session.zoneStart + session.zoneSize <= StrikeBar.SIZE - 1,
                    "the window stays inside the track");
        }
    }

    @Test
    void goldLiesInsideTheWindow() {
        for (int size = 2; size <= 9; size++) {
            for (int width = 1; width <= 3; width++) {
                int start = StrikeBar.perfectStart(5, size, width);
                int w = Math.min(width, size);
                assertTrue(start >= 5 && start + w <= 5 + size, "gold " + width + " in window " + size);
                assertTrue(StrikeBar.onPerfect(start, 5, size, width));
                assertFalse(StrikeBar.onPerfect(4, 5, size, width));
                assertFalse(StrikeBar.onPerfect(5 + size, 5, size, width));
            }
        }
    }

    @Test
    void easyCatchMakesTheWholeTrackGreenAndSkipsTheTug() {
        CastSession session = strike(0, 0);
        session.pull(CastSession.Pull.GIANT);
        session.wholeBar();
        assertTrue(session.whole());
        for (int cell = 0; cell < StrikeBar.SIZE; cell++) {
            session.marker = cell;
            assertTrue(session.inZone(), "any reel lands it, cell " + cell);
        }
        session.resizeZone(-3);
        assertEquals(StrikeBar.SIZE, session.zoneSize(), "nothing narrows an Easy Catch");
    }

    @Test
    void easierReelingGrowsTheWindowAndARareFishNarrowsIt() {
        CastSession session = strike(0, 0);
        assertEquals(3, session.zoneSize());
        session.resizeZone(2);
        assertEquals(5, session.zoneSize());
        session.resizeZone(-10);
        assertEquals(2, session.zoneSize(), "never under two cells");
        session.resizeZone(100);
        assertEquals(StrikeBar.SIZE - 3, session.zoneSize(), "never the whole track without Easy Catch");
        assertTrue(session.zoneStart + session.zoneSize() <= StrikeBar.SIZE);
        session.perfectWidth(3);
        assertEquals(3, session.perfectWidth());
    }

    @Test
    void streakSaverSparesThatManyMisses() {
        CatchStreak streaks = new CatchStreak();
        UUID id = UUID.randomUUID();
        for (int i = 0; i < 6; i++) {
            streaks.bump(id);
        }
        assertTrue(streaks.spare(id, 1), "the first miss is spared");
        assertEquals(6, streaks.current(id));
        assertFalse(streaks.spare(id, 1), "the second is not");
        assertFalse(streaks.spare(UUID.randomUUID(), 0), "no node, no spare");
    }

    @Test
    void theMarkerCarriesPartsOfACell() {
        CastSession slow = strike(0, 0);
        CastSession fast = strike(0, 0);
        fast.fastMarker(true);
        int a = 0;
        int b = 0;
        for (int tick = 0; tick < 20; tick++) {
            a += slow.advanceMarker(0.5d, 1.34d);
            b += fast.advanceMarker(0.5d, 1.34d);
        }
        assertEquals(10, a);
        assertEquals(13, b);
        CastSession bounce = strike(0, 0);
        for (int tick = 0; tick < 200; tick++) {
            bounce.advanceMarker(0.5d, 1.34d);
            assertTrue(bounce.marker >= 0 && bounce.marker < StrikeBar.SIZE);
        }
    }

    @Test
    void theWaitIsShortAndBounded() {
        Minigame game = Minigame.defaults();
        assertEquals(140, game.waitTicks(0, 0, 0.5d), "7 s with a plain rod");
        assertEquals(112, game.waitTicks(0, 0, 0.0d), "a fifth shorter at best");
        assertEquals(168, game.waitTicks(0, 0, 1.0d), "a fifth longer at worst");
        assertEquals(90, game.waitTicks(50, 0, 0.5d), "Fish Speed 50 takes 2.5 s off");
        assertEquals(70, game.waitTicks(0, 0.5d, 0.5d), "Faster Bites takes its share");
        assertEquals(30, game.waitTicks(1000, 0, 0.5d), "never under the minimum");
    }

    @Test
    void nibblesNeverSitOnTheBite() {
        Minigame game = Minigame.defaults();
        Random random = new Random(7);
        int seen = 0;
        for (int i = 0; i < 500; i++) {
            int wait = 40 + random.nextInt(140);
            int[] at = game.nibbles(wait, i % 3 - 1, random);
            seen += at.length;
            for (int k = 0; k < at.length; k++) {
                assertTrue(at[k] >= 30, "not in the last second and a half before the bite");
                assertTrue(at[k] <= wait - 20, "not in the first second after the float settled");
                if (k > 0) {
                    assertTrue(at[k - 1] - at[k] >= game.nibbleTrapTicks + 6, "latest first, well apart");
                }
            }
        }
        assertTrue(seen > 100, "nibbles do happen");
        assertEquals(0, game.nibbles(40, 0, random).length, "a short wait has none");
    }

    @Test
    void anAnglerWhoFollowsTheFishTiresIt() {
        Minigame game = Minigame.defaults();
        for (Minigame.FightShape shape : new Minigame.FightShape[] {game.heavy, game.giant}) {
            Fight fight = new Fight(shape, StrikeBar.SIZE, 0, new Random(3));
            Fight.State state = Fight.State.RUNNING;
            double view = 0.0d;
            while (state == Fight.State.RUNNING) {
                state = fight.tick(view);
                view = fight.fishCell() / ((StrikeBar.SIZE - 1) / 2.0d) - 1.0d;   // look where the fish was a tick ago
                assertTrue(fight.ticks() <= shape.maxTicks());
            }
            assertEquals(Fight.State.WON, state);
            int expected = (int) Math.ceil((1.0d - shape.gripStart()) * shape.winTicks());
            assertTrue(fight.ticks() >= expected && fight.ticks() <= expected + 12,
                    "tired after about " + expected + " ticks, took " + fight.ticks());
        }
    }

    @Test
    void anAnglerWhoLooksAwayLosesIt() {
        Minigame game = Minigame.defaults();
        Fight fight = new Fight(game.heavy, StrikeBar.SIZE, 0, new Random(5));
        Fight.State state = Fight.State.RUNNING;
        while (state == Fight.State.RUNNING) {
            // always the far end of the track from the fish
            state = fight.tick(fight.fishCell() < StrikeBar.SIZE / 2 ? 1.0d : -1.0d);
        }
        assertEquals(Fight.State.LOST, state);
        assertTrue(fight.ticks() >= 10, "the first breath is free");
        assertTrue(fight.ticks() <= game.heavy.drainTicks() + 30, "lost in " + fight.ticks());
    }

    @Test
    void aFightThatDragsOnTearsFree() {
        Minigame.FightShape even = new Minigame.FightShape(21, 0.3d, 0.5d, 1_000_000, 1_000_000, 80, 4);
        Fight fight = new Fight(even, StrikeBar.SIZE, 0, new Random(1));
        Fight.State state = Fight.State.RUNNING;
        while (state == Fight.State.RUNNING) {
            state = fight.tick(0.0d);
        }
        assertEquals(Fight.State.LOST, state);
        assertEquals(80, fight.ticks());
    }

    @Test
    void theWindowFollowsTheEyesAndEasierReelingWidensIt() {
        Minigame game = Minigame.defaults();
        Fight fight = new Fight(game.heavy, StrikeBar.SIZE, 2, new Random(1));
        assertEquals(game.heavy.holdCells() + 2, fight.holdSize());
        fight.tick(-1.0d);
        assertEquals(0, fight.holdFrom());
        fight.tick(1.0d);
        assertEquals(StrikeBar.SIZE - fight.holdSize(), fight.holdFrom());
        assertEquals(0.0d, Fight.view(170f, 170f, 44), 1e-9);
        assertEquals(1.0d, Fight.view(170f, -168f, 44), 1e-9, "a turn right across the back seam");
        assertEquals(-0.5d, Fight.view(10f, -1f, 44), 1e-9);
        assertEquals(-1.0d, Fight.view(0f, -90f, 44), 1e-9);
    }

    @Test
    void theJarsConfigHoldsEveryTemper() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
            assertNotNull(in);
            config.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        Minigame game = new Minigame(config);
        assertEquals("calm", game.temper("lantern_cove").id());
        assertEquals("nervous", game.temper("reedwater").id());
        assertEquals("heavy", game.temper("south_deep").id());
        assertEquals("wild", game.temper("sky_eye").id());
        assertEquals("plain", game.temper("mirror_reach").id());
        assertEquals("plain", game.temper(null).id());
        assertEquals(1, game.temper("lantern_cove").zone());
        assertEquals(6, game.heavy.holdCells());
        assertEquals(5, game.giant.holdCells());
        assertEquals(140, game.waitTicks(0, 0, 0.5d));
        for (String water : config.getConfigurationSection("minigame.water-tempers").getKeys(false)) {
            assertFalse("plain".equals(game.temper(water).id()), water + " names a temper that exists");
        }
    }
}
