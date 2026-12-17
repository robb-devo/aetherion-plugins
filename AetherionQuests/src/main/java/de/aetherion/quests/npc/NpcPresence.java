package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Small "someone is talking to you" layer for paced NPC lines.
 * <p>
 * One cue per spoken line ({@link de.aetherion.quests.dialog.DialogPace} keeps the rhythm):
 * a per-NPC voice blip instead of one shared hat tick, and two motes in the speaker's
 * name colour just above their head. Listener only — nobody else on the pier sees it.
 * Text stays untouched; this is body language, not dialog.
 */
public final class NpcPresence {

    /** Voice plays from the NPC when the listener is this close, else at the listener. */
    private static final double VOICE_NEAR = 16.0;
    private static final double SPARKLE_RANGE = 24.0;

    private record Voice(Sound sound, float pitch, float volume) {
    }

    /** Previous shared cue — every living NPC without its own voice keeps it. */
    private static final Voice DEFAULT_VOICE = new Voice(Sound.BLOCK_NOTE_BLOCK_HAT, 1.35f, 0.35f);

    /** Every placed living NPC gets a voice you can recognise with your eyes closed. */
    private static final Map<String, Voice> VOICES = Map.ofEntries(
            Map.entry("egon", new Voice(Sound.BLOCK_NOTE_BLOCK_BIT, 0.84f, 0.26f)),
            Map.entry("lumberjack", new Voice(Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 0.92f, 0.30f)),
            Map.entry("quartermaster", new Voice(Sound.BLOCK_NOTE_BLOCK_BIT, 1.06f, 0.24f)),
            Map.entry("foreman", new Voice(Sound.BLOCK_NOTE_BLOCK_BASS, 1.30f, 0.40f)),
            Map.entry("ledger", new Voice(Sound.BLOCK_NOTE_BLOCK_CHIME, 1.62f, 0.20f)),
            Map.entry("booster_tutor", new Voice(Sound.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE, 1.18f, 0.24f)),
            Map.entry("farmer", new Voice(Sound.BLOCK_NOTE_BLOCK_BANJO, 1.10f, 0.26f)),
            Map.entry("lark", new Voice(Sound.BLOCK_NOTE_BLOCK_FLUTE, 1.45f, 0.26f)),
            Map.entry("craftsman", new Voice(Sound.BLOCK_NOTE_BLOCK_BASS, 0.95f, 0.36f)),
            Map.entry("fisher", new Voice(Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 1.05f, 0.28f)),
            Map.entry("fishmonger", new Voice(Sound.BLOCK_NOTE_BLOCK_BANJO, 1.35f, 0.26f)),
            Map.entry("vex", new Voice(Sound.BLOCK_NOTE_BLOCK_SNARE, 0.9f, 0.30f)),
            Map.entry("rite_keeper", new Voice(Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 0.6f, 0.30f)),
            Map.entry("arena_proctor", new Voice(Sound.BLOCK_NOTE_BLOCK_COW_BELL, 0.8f, 0.20f)),
            Map.entry("farm_isle_guide", new Voice(Sound.BLOCK_NOTE_BLOCK_GUITAR, 1.15f, 0.26f)),
            Map.entry("surveyor", new Voice(Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1.4f, 0.24f)),
            Map.entry("vince", new Voice(Sound.BLOCK_NOTE_BLOCK_PLING, 0.85f, 0.22f)),
            Map.entry("bar_whisper", new Voice(Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 0.16f)),
            Map.entry("eldervale_welcome", new Voice(Sound.BLOCK_NOTE_BLOCK_FLUTE, 1.2f, 0.24f)),
            Map.entry("eldervale_upgrade", new Voice(Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.40f)),
            Map.entry("merchant", new Voice(Sound.BLOCK_NOTE_BLOCK_GUITAR, 0.95f, 0.26f)),
            Map.entry("isle_clerk", new Voice(Sound.BLOCK_NOTE_BLOCK_HAT, 1.1f, 0.30f)),
            Map.entry("forage_pad_guide", new Voice(Sound.BLOCK_NOTE_BLOCK_BELL, 1.5f, 0.18f)),
            Map.entry("liquidator", new Voice(Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 0.30f)),
            Map.entry("trader", new Voice(Sound.BLOCK_NOTE_BLOCK_GUITAR, 1.10f, 0.26f)),
            Map.entry("gear_trader", new Voice(Sound.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE, 0.90f, 0.24f)),
            Map.entry("fence", new Voice(Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 0.80f, 0.26f)),
            Map.entry("bazaar", new Voice(Sound.BLOCK_NOTE_BLOCK_BANJO, 1.05f, 0.26f)),
            Map.entry("auction_house", new Voice(Sound.BLOCK_NOTE_BLOCK_COW_BELL, 1.00f, 0.20f)),
            Map.entry("canopy_clerk", new Voice(Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1.1f, 0.26f)),
            Map.entry("root_cellar", new Voice(Sound.BLOCK_NOTE_BLOCK_BANJO, 1.25f, 0.24f)),
            Map.entry("town_crier", new Voice(Sound.BLOCK_NOTE_BLOCK_BELL, 0.8f, 0.30f)),
            Map.entry("street_sweeper", new Voice(Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 0.30f)),
            Map.entry("lamp_lighter", new Voice(Sound.BLOCK_NOTE_BLOCK_CHIME, 1.1f, 0.20f)),
            // guest speakers (other plugins' NPCs on the talk bubble) borrow a voice by name
            Map.entry("isle_hand", new Voice(Sound.BLOCK_NOTE_BLOCK_BANJO, 1.22f, 0.26f))
    );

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
     * One syllable of typed speech (talk bubble typewriter). Quieter than {@link #cue},
     * always from the NPC's mouth when they're near, with a little pitch wobble.
     */
    public static void blip(Player player, String npcId, float volume) {
        if (player == null || !player.isOnline() || npcId == null) {
            return;
        }
        String id = npcId.toLowerCase(Locale.ROOT).trim();
        Voice voice = voiceFor(id);
        Location at = locate(id);
        Location from = at != null && at.getWorld() != null && at.getWorld().equals(player.getWorld())
                && at.distanceSquared(player.getLocation()) <= VOICE_NEAR * VOICE_NEAR
                ? at.clone().add(0.0, 1.6, 0.0)
                : player.getLocation();
        float wobble = (float) ThreadLocalRandom.current().nextDouble(-0.09, 0.09);
        player.playSound(from, event(voice.sound()), org.bukkit.SoundCategory.MASTER,
                Math.min(voice.volume(), volume) * 2.0f, clampPitch(recorded(voice.pitch()) + wobble));
    }

    /**
     * The recorded voice behind an NPC's note (2026-12-13, the ElevenLabs blips of sounds_lullvane.json): four
     * voices, picked by the instrument the NPC used to speak with, so deep talkers stay deep.
     */
    private static String event(Sound sound) {
        String key = sound.getKey().getKey();
        if (key.contains("cow_bell") || key.contains("chime")) {
            return "aetherion:npc.talk_old";
        }
        if (key.contains("bass") || key.contains("didgeridoo") || key.contains("snare")) {
            return "aetherion:npc.talk_gruff";
        }
        if (key.contains("flute") || key.contains("bell") || key.contains("pling") || key.contains("xylophone")) {
            return "aetherion:npc.talk_bright";
        }
        return "aetherion:npc.talk_warm";
    }

    /** The NPC's own note pitch, pulled towards 1: a recorded voice does not bear the range a note block does. */
    private static float recorded(float pitch) {
        return 1.0f + (pitch - 1.0f) * 0.35f;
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
        boolean near = at != null
                && at.getWorld() != null
                && at.getWorld().equals(player.getWorld())
                && at.distanceSquared(player.getLocation()) <= VOICE_NEAR * VOICE_NEAR;

        // Tiny pitch drift so a run of lines sounds like speech, not a metronome.
        float drift = (float) ThreadLocalRandom.current().nextDouble(-0.04, 0.04);
        Location from = near ? at.clone().add(0.0, 1.6, 0.0) : player.getLocation();
        player.playSound(from, event(voice.sound()), org.bukkit.SoundCategory.MASTER, voice.volume() * 2.0f,
                clampPitch(recorded(voice.pitch()) + drift));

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

    private static float clampPitch(float pitch) {
        return Math.max(0.5f, Math.min(2.0f, pitch));
    }
}
