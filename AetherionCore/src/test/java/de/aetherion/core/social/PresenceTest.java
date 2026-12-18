package de.aetherion.core.social;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who arrives in and leaves the network: a change of server is neither (Robb 2026-12-17, friends like Hypixel). */
class PresenceTest {

    private static final UUID NICKI = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    @BeforeEach
    void clean() {
        Presence.reset();
    }

    private static Presence.Seen online(String server, long at, long since) {
        return new Presence.Seen(NICKI, "Nicki", server, "", true, at, since, 0L);
    }

    private static Presence.Seen offline(String server, long at, long since) {
        return new Presence.Seen(NICKI, "Nicki", server, "", false, at, since, at);
    }

    @Test
    void aShortGapBetweenServersIsNoArrival() {
        long now = 1_000_000L;
        assertTrue(Presence.arrival(null, now));
        assertFalse(Presence.arrival(offline("mmo-r", now - 3_000L, 5L), now), "a server change is no arrival");
        assertFalse(Presence.arrival(online("mmo-r", now - 1_000L, 5L), now), "the next server wrote first");
        assertTrue(Presence.arrival(offline("mmo-r", now - Presence.SWITCH_MS - 1L, 5L), now));
        assertTrue(Presence.arrival(online("mmo-r", now - Presence.STALE_MS - 1L, 5L), now), "a dead server's file");
    }

    @Test
    void anArrivalIsToldOnceAndAServerChangeNever() {
        long t = 10_000_000L;
        Presence.know(offline("hub", t - 600_000L, t - 900_000L));
        assertTrue(Presence.changes(t, true).isEmpty(), "the first look only learns");

        Presence.know(online("hub", t, t));
        List<Object[]> news = Presence.changes(t, false);
        assertEquals(1, news.size());
        assertEquals(Boolean.TRUE, news.get(0)[1]);
        assertTrue(Presence.changes(t + 2_000L, false).isEmpty(), "told once");

        // off the hub, onto the Undercroft: the same network session
        Presence.know(offline("hub", t + 5_000L, t));
        assertTrue(Presence.changes(t + 6_000L, false).isEmpty(), "a change of server is no leaving");
        Presence.know(online("mmo-d", t + 7_000L, t));
        assertTrue(Presence.changes(t + 8_000L, false).isEmpty(), "and no arrival");

        // really gone
        Presence.know(offline("mmo-d", t + 20_000L, t));
        news = Presence.changes(t + 20_000L + Presence.SWITCH_MS, false);
        assertEquals(1, news.size());
        assertEquals(Boolean.FALSE, news.get(0)[1]);
        assertTrue(Presence.changes(t + 60_000L, false).isEmpty(), "told once");
    }

    @Test
    void someoneWhoWasAlreadyThereAtTheStartIsNotToldAsGone() {
        long t = 20_000_000L;
        Presence.know(online("mmo-r", t, t - 50_000L));
        Presence.changes(t, true);
        Presence.know(offline("mmo-r", t + 1_000L, t - 50_000L));
        List<Object[]> news = Presence.changes(t + 1_000L + Presence.SWITCH_MS, false);
        assertEquals(1, news.size(), "they were known online, so their leaving is news");
        assertEquals(Boolean.FALSE, news.get(0)[1]);
    }

    @Test
    void aFriendRequestFindsSomebodyTheNetworkHasSeenWhereverTheyAre() {
        UUID ben = UUID.fromString("00000000-0000-0000-0000-00000000000b");
        long now = System.currentTimeMillis();
        // Ben in the Undercroft, never on this server; Nicki long offline
        Presence.know(new Presence.Seen(ben, "bbenecraft", "mmo-d", "The Undercroft", true, now, now - 60_000L, 0L));
        Presence.know(offline("mmo-r", now - 3_600_000L, now - 7_200_000L));
        assertEquals(ben, Presence.knownByName("BBeneCraft").id(), "online anywhere, case ignored");
        assertEquals(NICKI, Presence.knownByName("nicki").id(), "offline, but seen before");
        assertEquals(null, Presence.knownByName("nobody"));
        assertEquals(null, Presence.knownByName("nic"), "offline players only by their whole name");
    }
}
