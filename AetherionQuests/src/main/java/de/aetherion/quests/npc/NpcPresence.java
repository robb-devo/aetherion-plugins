package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

import static de.aetherion.quests.npc.NpcVoice.Kind.BRIGHT;
import static de.aetherion.quests.npc.NpcVoice.Kind.GRUFF;
import static de.aetherion.quests.npc.NpcVoice.Kind.OLD;
import static de.aetherion.quests.npc.NpcVoice.Kind.WARM;

/**
 * Small "someone is talking to you" layer for paced NPC lines.
 * <p>
 * The NPC's voice ({@link NpcVoice}, round islewalk 2026-12-18): soft key strokes while its line types out
 * ({@link #typed}), one opening stroke when a line begins ({@link #cue}) or a short bark shows ({@link #blip}), and two
 * motes in the speaker's name colour just above their head with each line. Listener only: nobody else on the pier
 * hears or sees it. The voice comes from the speaker's mouth and only within {@link #VOICE_RANGE}; from farther away
 * an NPC is not heard at all (Robb, 2026-12-18: the voice should be one "man soll dem immer gern zuhören können").
 * Text stays untouched; this is body language, not dialog.
 */
public final class NpcPresence {

    /**
     * Blocks: no stroke is sent to a listener farther from the speaker. The pack's keys fade out at the same distance
     * (attenuation_distance in gen_npc_voice.py), so the voice gets softer step by step as one walks away.
     */
    static final double VOICE_RANGE = 10.0;
    private static final double SPARKLE_RANGE = 24.0;

    /** An NPC's voice: one of the four kinds, at its own pitch (1 = the kind's). */
    private record Voice(NpcVoice.Kind kind, float pitch) {
    }

    /** Every living NPC without its own voice speaks with this one. */
    private static final Voice DEFAULT_VOICE = new Voice(WARM, 1.0f);

    /**
     * Every placed living NPC gets a voice you can recognise with your eyes closed: its kind (keys, pitch and pace,
     * see {@link NpcVoice.Kind}) and its own pitch. The kinds are the ones the note-block voices gave them before
     * (bass, didgeridoo and snare talkers are gruff, flutes, bells and xylophones bright, chimes and cow bells old,
     * the rest warm); the own pitch is the old note pitch brought close to 1, a key does not bear a note's range.
     */
    private static final Map<String, Voice> VOICES = Map.ofEntries(
            Map.entry("egon", new Voice(WARM, 0.95f)),
            Map.entry("lumberjack", new Voice(BRIGHT, 0.98f)),
            Map.entry("quartermaster", new Voice(WARM, 1.02f)),
            Map.entry("foreman", new Voice(GRUFF, 1.09f)),
            Map.entry("ledger", new Voice(OLD, 1.19f)),
            Map.entry("booster_tutor", new Voice(BRIGHT, 1.05f)),
            Map.entry("farmer", new Voice(WARM, 1.03f)),
            Map.entry("lark", new Voice(BRIGHT, 1.14f)),
            Map.entry("craftsman", new Voice(GRUFF, 0.99f)),
            Map.entry("fisher", new Voice(GRUFF, 1.02f)),
            Map.entry("fishmonger", new Voice(WARM, 1.10f)),
            Map.entry("vex", new Voice(GRUFF, 0.97f)),
            Map.entry("rite_keeper", new Voice(GRUFF, 0.88f)),
            Map.entry("arena_proctor", new Voice(OLD, 0.94f)),
            Map.entry("farm_isle_guide", new Voice(WARM, 1.05f)),
            Map.entry("surveyor", new Voice(BRIGHT, 1.12f)),
            Map.entry("vince", new Voice(BRIGHT, 0.96f)),
            Map.entry("bar_whisper", new Voice(OLD, 0.91f)),
            Map.entry("eldervale_welcome", new Voice(BRIGHT, 1.06f)),
            Map.entry("eldervale_upgrade", new Voice(GRUFF, 0.91f)),
            Map.entry("merchant", new Voice(WARM, 0.99f)),
            Map.entry("isle_clerk", new Voice(WARM, 1.03f)),
            Map.entry("forage_pad_guide", new Voice(BRIGHT, 1.15f)),
            Map.entry("liquidator", new Voice(OLD, 1.06f)),
            Map.entry("trader", new Voice(WARM, 1.03f)),
            Map.entry("gear_trader", new Voice(BRIGHT, 0.97f)),
            Map.entry("fence", new Voice(GRUFF, 0.94f)),
            Map.entry("bazaar", new Voice(WARM, 1.02f)),
            Map.entry("auction_house", new Voice(OLD, 1.00f)),
            Map.entry("canopy_clerk", new Voice(BRIGHT, 1.03f)),
            Map.entry("root_cellar", new Voice(WARM, 1.08f)),
            Map.entry("town_crier", new Voice(BRIGHT, 0.94f)),
            Map.entry("street_sweeper", new Voice(WARM, 0.94f)),
            Map.entry("lamp_lighter", new Voice(OLD, 1.03f)),
            // guest speakers (other plugins' NPCs on the talk bubble) borrow a voice by name
            Map.entry("isle_hand", new Voice(WARM, 1.07f))
    );

    /** Each listener's ear (the key heard last, the page being typed); goes with the Player object when they leave. */
    private static final Map<Player, NpcVoice.Ear> EARS = Collections.synchronizedMap(new WeakHashMap<>());

    /** NPC id to the placed NPC whose voice it borrows (the ambient cast of LifeCast). */
    private static final Map<String, String> BORROWED = new java.util.concurrent.ConcurrentHashMap<>();

    /** {@code npcId} speaks with the voice of {@code voiceOf} (null: its own again). */
    public static void voiceAlias(String npcId, String voiceOf) {
        if (npcId == null) {
            return;
        }
        String key = npcId.toLowerCase(Locale.ROOT).trim();
        if (voiceOf == null) {
            BORROWED.remove(key);
        } else {
            BORROWED.put(key, voiceOf.toLowerCase(Locale.ROOT));
        }
    }

    private static Voice voiceFor(String id) {
        Voice own = VOICES.get(de.aetherion.quests.talk.GuestSpeakers.voiceOf(id));
        if (own != null) {
            return own;
        }
        String borrowed = BORROWED.get(id);
        return borrowed == null ? DEFAULT_VOICE : VOICES.getOrDefault(borrowed, DEFAULT_VOICE);
    }

    /**
     * The talk bubble's typewriter showed characters {@code before} to {@code shown} of {@code page} (the page with its
     * colour codes, typing {@code cps} characters a tick): the NPC strikes a key when its rhythm says so. Called on
     * every typewriter tick, also when the listener is out of earshot, so the rhythm stays with the text.
     * {@code at} is where the speaker stands (feet).
     */
    public static void typed(Player player, String npcId, Location at, String page, int before, int shown, double cps) {
        if (player == null || !player.isOnline() || npcId == null || page == null) {
            return;
        }
        String id = npcId.toLowerCase(Locale.ROOT).trim();
        Voice voice = voiceFor(id);
        play(player, at, ear(player).typed(id, voice.kind(), voice.pitch(), page, before, shown, cps,
                Bukkit.getCurrentTick(), ThreadLocalRandom.current()));
    }

    /** A short bark shows at once (no typing): one opening stroke from the NPC. */
    public static void blip(Player player, String npcId) {
        if (player == null || !player.isOnline() || npcId == null) {
            return;
        }
        String id = npcId.toLowerCase(Locale.ROOT).trim();
        Voice voice = voiceFor(id);
        play(player, locate(id), ear(player).opening(voice.kind(), voice.pitch(), Bukkit.getCurrentTick(),
                ThreadLocalRandom.current()));
    }

    private static NpcVoice.Ear ear(Player player) {
        return EARS.computeIfAbsent(player, p -> new NpcVoice.Ear());
    }

    /**
     * One stroke from the speaker's mouth, to this listener only, on the master volume (a Voice/Speech slider at 0 % silenced it). Out of earshot (another
     * world, farther than {@link #VOICE_RANGE}, nowhere to be found) it is not sent at all.
     */
    private static void play(Player player, Location at, NpcVoice.Stroke stroke) {
        if (stroke == null || at == null || at.getWorld() == null || !at.getWorld().equals(player.getWorld())
                || at.distanceSquared(player.getLocation()) > VOICE_RANGE * VOICE_RANGE) {
            return;
        }
        player.playSound(at.clone().add(0.0, 1.6, 0.0), stroke.key(), SoundCategory.MASTER, stroke.volume(),
                stroke.pitch());
    }

    private NpcPresence() {
    }

    /** One spoken line from {@code npcId} reached {@code player}. */
    public static void cue(Player player, String npcId) {
        if (player == null || !player.isOnline() || npcId == null) {
            return;
        }
        String id = npcId.toLowerCase(Locale.ROOT).trim();
        Voice voice = voiceFor(id);
        Location at = locate(id);
        // the line's opening stroke; the typewriter's first one, a tick later, gives way to it (NpcVoice.Ear)
        play(player, at, ear(player).opening(voice.kind(), voice.pitch(), Bukkit.getCurrentTick(),
                ThreadLocalRandom.current()));

        if (at == null
                || at.getWorld() == null
                || !at.getWorld().equals(player.getWorld())
                || at.distanceSquared(player.getLocation()) > SPARKLE_RANGE * SPARKLE_RANGE) {
            return;
        }
        LivingNpcProfile profile = LivingNpcProfile.of(id);
        NamedTextColor tone = profile != null ? profile.nameColor() : NamedTextColor.GOLD;
        Particle.DustOptions mote = new Particle.DustOptions(
                Color.fromRGB(tone.red(), tone.green(), tone.blue()),
                0.6f
        );
        de.aetherion.core.api.Vfx.particle(player, Particle.DUST, at.clone().add(0.0, 2.05, 0.0), 2, 0.14, 0.05, 0.14, 0.0, mote);
    }

    /**
     * Best known position of an NPC: a guest speaker's own anchor, else the live FancyNPC host, then the
     * spawned entity, then {@code npcs.yml}. Feet level. May be null.
     */
    public static Location locate(String npcId) {
        if (npcId == null) {
            return null;
        }
        String id = npcId.toLowerCase(Locale.ROOT).trim();
        if (de.aetherion.quests.talk.GuestSpeakers.has(id)) {
            return de.aetherion.quests.talk.GuestSpeakers.locate(id);
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            return null;
        }
        LivingNpcService living = plugin.getLivingNpcService();
        if (living != null && LivingNpcService.isLiving(id) && living.available()) {
            // sitting, asleep in its bed or in a boat: where it is to the eye (the arrows lead to its bed)
            Location posed = LifeDirector.presence(id);
            if (posed != null && posed.getWorld() != null) {
                return posed;
            }
            Location live = living.locationOf(id);
            if (live != null && live.getWorld() != null) {
                return live;
            }
        }
        QuestNPC npc = QuestNPCRegistry.getNPC(id);
        if (npc != null && npc.getEntityId() != null) {
            Entity entity = Bukkit.getEntity(npc.getEntityId());
            if (entity != null && entity.isValid() && !entity.isDead()) {
                return entity.getLocation();
            }
        }
        if (plugin.getNpcDataStorage() != null) {
            return plugin.getNpcDataStorage().getSavedLocation(id);
        }
        return null;
    }
}
