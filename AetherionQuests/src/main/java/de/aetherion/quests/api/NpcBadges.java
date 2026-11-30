package de.aetherion.quests.api;

import de.aetherion.quests.AetherionQuests;

import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * NPC badges for NPCs that aren't Quests' own (the Morningbell cast, the skill isles' people, the island hand, editor
 * NPCs): the same capsule over the head that every quest NPC wears, and their talk field grows out of it. Quests
 * keeps the badge on the NPC; the claiming plugin hides its own name while the claim holds. Plain types only, so a
 * plugin can call this from a soft hook (or by reflection) and keep its old name when Quests isn't there.
 */
public final class NpcBadges {

    /**
     * What a badge shows and where its NPC stands. {@code name} / {@code feet} null: both come from the Core
     * {@code TalkAccess} speaker of the same id. {@code color}: a legacy code ("§a") or "#rrggbb", null = the
     * speaker's. {@code hand}: the emblem, null = none.
     */
    public record Claim(String name, String color, Material hand, Supplier<Location> feet) {
    }

    /** Lower-case id → claim. */
    private static final Map<String, Claim> CLAIMS = new ConcurrentHashMap<>();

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
        return put(speakerId, new Claim(null, null, hand, null));
    }

    /**
     * Badge over any NPC: {@code name}, its colour ({@code color}, see {@link Claim}), the icon of {@code hand}, and
     * {@code feet}, where it stands right now (null while it's away: the badge waits). Give a talking NPC its
     * {@code TalkAccess} speaker id, so its talk field grows out of this badge. True when the badge is drawn: hide
     * your own name then.
     */
    public static boolean claim(String id, String name, String color, Material hand, Supplier<Location> feet) {
        if (name == null || name.isBlank() || feet == null) {
            return false;
        }
        return put(id, new Claim(name, color, hand, feet));
    }

    private static boolean put(String rawId, Claim claim) {
        if (rawId == null || rawId.isBlank() || !available()) {
            return false;
        }
        String id = rawId.toLowerCase(Locale.ROOT).trim();
        CLAIMS.put(id, claim);
        AetherionQuests.getInstance().getMarkerManager().refreshGuest(id);
        return true;
    }

    /** The NPC went away (or shows its own name again). */
    public static void release(String id) {
        if (id == null) {
            return;
        }
        String key = id.toLowerCase(Locale.ROOT).trim();
        if (CLAIMS.remove(key) == null) {
            return;
        }
        AetherionQuests quests = AetherionQuests.getInstance();
        if (quests != null && quests.getMarkerManager() != null) {
            quests.getMarkerManager().refreshGuest(key);
        }
    }

    /** Every claim, by lower-case id. */
    public static Map<String, Claim> claims() {
        return Collections.unmodifiableMap(CLAIMS);
    }
}
