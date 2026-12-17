package de.aetherion.dungeons.ui;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.TalkAccess;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Supplier;

/**
 * Talk with reply chips (AetherionQuests draws it). A speaker is registered once per language, so its name is
 * never in the wrong one; with Quests off every call says false and the caller takes its own quiet way.
 */
public final class Chips {

    private Chips() {
    }

    public static void speaker(String id, String nameEn, String nameDe, String color, Supplier<Location> anchor) {
        TalkAccess talk = AetherServices.talk();
        if (talk != null) {
            talk.registerSpeaker(new TalkAccess.Speaker(id + "_en", nameEn, color, null, anchor));
            talk.registerSpeaker(new TalkAccess.Speaker(id + "_de", nameDe, color, null, anchor));
        }
    }

    public static void drop(String id) {
        TalkAccess talk = AetherServices.talk();
        if (talk != null) {
            talk.unregisterSpeaker(id + "_en");
            talk.unregisterSpeaker(id + "_de");
        }
    }

    /** A gold "!" over the speaker for this player for a few seconds (something to do there); nothing on an old Quests. */
    public static void notice(Player player, String id) {
        TalkAccess talk = AetherServices.talk();
        if (talk == null || player == null) {
            return;
        }
        try {
            talk.notice(id + (AetherServices.german(player) ? "_de" : "_en"), List.of(player));
        } catch (RuntimeException | LinkageError ignored) {
            // an older Quests: no mark
        }
    }

    /** Says the lines and offers the chips; false when no bubble could open. */
    public static boolean ask(Player player, String id, List<String> lines, List<TalkAccess.Reply> replies) {
        TalkAccess talk = AetherServices.talk();
        if (talk == null) {
            return false;
        }
        String speaker = id + (AetherServices.german(player) ? "_de" : "_en");
        try {
            if (talk.recentlyPicked(player) || talk.talkingWith(player, speaker)) {
                if (talk.hasReplies(player, speaker)) {
                    talk.pulse(player);
                }
                return true;
            }
            for (String line : lines) {
                if (!talk.say(player, speaker, line)) {
                    return false;
                }
            }
            if (!replies.isEmpty()) {
                talk.replies(player, speaker, replies);
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }
}
