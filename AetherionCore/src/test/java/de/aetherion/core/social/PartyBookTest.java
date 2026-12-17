package de.aetherion.core.social;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One party for the whole network, on disk (Robb 2026-12-17: the party fell apart on every change of server). */
class PartyBookTest {

    @TempDir
    File folder;

    private final UUID robb = UUID.randomUUID();
    private final UUID nicki = UUID.randomUUID();
    private final UUID ben = UUID.randomUUID();

    @BeforeEach
    void use() {
        PartyBook.use(folder);
    }

    @AfterEach
    void forget() {
        PartyBook.use(null);
    }

    @Test
    void aJoinedPartyIsReadBackByEveryone() {
        PartyBook.Party party = PartyBook.join(robb, "Robb", nicki, "Nicki");
        assertNotNull(party);
        PartyBook.use(folder); // another backend, same folder
        PartyBook.Party seen = PartyBook.of(nicki);
        assertNotNull(seen);
        assertEquals(robb, seen.leader);
        assertEquals(party.id, PartyBook.of(robb).id);
        assertEquals("Nicki", seen.nameOf(nicki));
    }

    @Test
    void theLeaderLeavingHandsOverAndTheLastOneEndsIt() {
        PartyBook.join(robb, "Robb", nicki, "Nicki");
        PartyBook.join(robb, "Robb", ben, "Ben");
        PartyBook.Party after = PartyBook.leave(robb);
        assertNotNull(after);
        assertEquals(nicki, after.leader);
        assertNull(PartyBook.of(robb));
        PartyBook.leave(ben);
        assertNull(PartyBook.of(nicki), "a party of one is no party");
    }

    @Test
    void fullPartiesTakeNoOneMore() {
        PartyBook.join(robb, "Robb", nicki, "Nicki");
        PartyBook.join(robb, "Robb", ben, "Ben");
        PartyBook.join(robb, "Robb", UUID.randomUUID(), "Four");
        assertNull(PartyBook.join(robb, "Robb", UUID.randomUUID(), "Five"));
        assertEquals(PartyBook.MAX_SIZE, PartyBook.of(robb).members.size());
    }

    @Test
    void formingAgainKeepsTheSamePartyAndMovesOthersOver() {
        PartyBook.join(robb, "Robb", nicki, "Nicki");
        String id = PartyBook.of(robb).id;
        Map<UUID, String> same = new LinkedHashMap<>();
        same.put(robb, "Robb");
        same.put(nicki, "Nicki");
        assertEquals(id, PartyBook.form(robb, same).id, "a floor crossing keeps the party");

        PartyBook.join(ben, "Ben", UUID.randomUUID(), "Other");
        Map<UUID, String> three = new LinkedHashMap<>(same);
        three.put(ben, "Ben");
        PartyBook.Party formed = PartyBook.form(robb, three);
        assertTrue(formed.members.contains(ben));
        assertEquals(formed.id, PartyBook.of(ben).id);
    }

    @Test
    void anInviteIsTakenOnce() {
        PartyBook.invite(nicki, robb, "Robb");
        PartyBook.Invite invite = PartyBook.takeInvite(nicki);
        assertNotNull(invite);
        assertEquals(robb, invite.leader());
        assertNull(PartyBook.takeInvite(nicki));
    }
}
