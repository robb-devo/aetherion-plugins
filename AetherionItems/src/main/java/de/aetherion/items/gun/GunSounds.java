package de.aetherion.items.gun;

import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The gun's voice. Every sound is an event of our own in the pack ({@code aetherion:gun.*}, the file
 * {@code sounds_gun.json}); for now each one names a recorded sound of the game with its own pitch and volume
 * (Robb's rule: recorded sounds only, never synthesized ones), and a shot is several of them at once: the boom,
 * the crack on top, the metal of the gun, the thunder rolling off. A recorded file of our own can later take the
 * place of any event without a line of code: {@code gun.blast} is {@code sounds/gun/blast.ogg}.
 */
final class GunSounds {

    static final String BLAST = "gun.blast";
    static final String BLAST_CRACK = "gun.blast_crack";
    static final String BLAST_METAL = "gun.blast_metal";
    static final String BLAST_TAIL = "gun.blast_tail";
    static final String CRACK = "gun.crack";
    static final String CRACK_SNAP = "gun.crack_snap";
    static final String CRACK_BODY = "gun.crack_body";
    static final String CRACK_TAIL = "gun.crack_tail";
    static final String DRY = "gun.dry";
    static final String PUMP_BACK = "gun.pump_back";
    static final String PUMP_HOME = "gun.pump_home";
    static final String BOLT_OPEN = "gun.bolt_open";
    static final String BOLT_HOME = "gun.bolt_home";
    static final String OPEN = "gun.open";
    static final String CASINGS = "gun.casings";
    static final String ROUND = "gun.round";
    static final String CHARGE = "gun.charge";
    static final String CLOSE = "gun.close";
    static final String SPIN = "gun.spin";
    static final String AIM = "gun.aim";
    static final String AIM_OFF = "gun.aim_off";
    static final String STEADY = "gun.steady";
    static final String HIT = "gun.hit";
    static final String HIT_CRIT = "gun.hit_crit";
    static final String HIT_KILL = "gun.hit_kill";
    static final String IMPACT = "gun.impact";

    /** Every event the plugin plays (GunSoundsTest: each one is in sounds_gun.json). */
    static final List<String> ALL = List.of(BLAST, BLAST_CRACK, BLAST_METAL, BLAST_TAIL, CRACK, CRACK_SNAP, CRACK_BODY,
            CRACK_TAIL, DRY, PUMP_BACK, PUMP_HOME, BOLT_OPEN, BOLT_HOME, OPEN, CASINGS, ROUND, CHARGE, CLOSE, SPIN, AIM,
            AIM_OFF, STEADY, HIT, HIT_CRIT, HIT_KILL, IMPACT);

    private GunSounds() {
    }

    /** For everyone near {@code at}; a volume above 1 carries further (16 blocks each), it is no louder up close. */
    static void at(Location at, String event, float volume, float pitch) {
        if (at != null && at.getWorld() != null) {
            at.getWorld().playSound(at, "aetherion:" + event, SoundCategory.PLAYERS, volume, pitch);
        }
    }

    /** For the shooter alone (the click of the sights, the hit). */
    static void self(Player player, String event, float volume, float pitch) {
        player.playSound(player.getLocation(), "aetherion:" + event, SoundCategory.PLAYERS, volume, pitch);
    }

    /** A pitch a little off the last one, so six shots are not one sample six times. */
    static float vary(double pitch) {
        return (float) (pitch * (0.96 + ThreadLocalRandom.current().nextDouble() * 0.08));
    }

    static void scatter(Location at, float volume) {
        at(at, BLAST, volume, vary(1.0));
        at(at, BLAST_CRACK, volume, vary(1.0));
        at(at, BLAST_METAL, Math.min(1.0f, volume), vary(1.0));
        at(at, BLAST_TAIL, volume * 1.2f, vary(1.0));
    }

    static void rifle(Location at, float volume) {
        at(at, CRACK, volume, vary(1.0));
        at(at, CRACK_SNAP, volume, vary(1.0));
        at(at, CRACK_BODY, volume * 0.8f, vary(1.0));
        at(at, CRACK_TAIL, volume * 1.3f, vary(1.0));
    }
}
