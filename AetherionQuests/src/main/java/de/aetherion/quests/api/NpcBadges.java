package de.aetherion.quests.api;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.ui.QuestMarkerManager;

import org.bukkit.Material;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * NPC badges for other plugins' NPCs (the Morningbell cast): the same capsule over the head that every quest NPC
 * wears, and their talk field grows out of it. A speaker registered through Core's {@code TalkAccess} claims one;
 * Quests then keeps it on the speaker's anchor (name and colour from the speaker), and the claiming plugin hides
 * its own nametag. Plain types only, so a plugin can call this from a soft hook and keep its old nametag when
 * Quests (or this class) isn't there.
 */
public final class NpcBadges {

    /** Lower-case speaker id → what the NPC holds (its emblem); {@link Material#AIR} = no emblem. */
    private static final Map<String, Material> CLAIMS = new ConcurrentHashMap<>();

    private NpcBadges() {
    }

    /** Quests draws NPC badges here: a guest may hide its own nametag and claim one. */
    public static boolean available() {
        AetherionQuests quests = AetherionQuests.getInstance();
        return quests != null && quests.isEnabled() && quests.getMarkerManager() != null;
    }

    /**
     * Badge over {@code speakerId} (registered with {@code TalkAccess}), with the icon of {@code hand} (null = none).
     * True when the badge is drawn: hide your own nametag then.
     */
    public static boolean claim(String speakerId, Material hand) {
        if (speakerId == null || speakerId.isBlank() || !available()) {
            return false;
        }
        String id = speakerId.toLowerCase(Locale.ROOT).trim();
        CLAIMS.put(id, hand == null ? Material.AIR : hand);
        QuestMarkerManager markers = AetherionQuests.getInstance().getMarkerManager();
        markers.refreshGuest(id);
        return true;
    }

    /** The guest went away (or shows its own nametag again). */
    public static void release(String speakerId) {
        if (speakerId == null) {
            return;
        }
        String id = speakerId.toLowerCase(Locale.ROOT).trim();
        CLAIMS.remove(id);
        AetherionQuests quests = AetherionQuests.getInstance();
        if (quests != null && quests.getMarkerManager() != null) {
            quests.getMarkerManager().refreshGuest(id);
        }
    }

    /** Every claim: lower-case speaker id → held item ({@link Material#AIR} = none). */
    public static Map<String, Material> claims() {
        return Collections.unmodifiableMap(CLAIMS);
    }
}
