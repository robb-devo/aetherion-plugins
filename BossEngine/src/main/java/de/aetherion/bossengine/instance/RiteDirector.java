package de.aetherion.bossengine.instance;

import de.aetherion.core.api.HudStage;

import de.aetherion.bossengine.api.SpawnCause;
import de.aetherion.bossengine.fx.ShapeFx;
import de.aetherion.bossengine.instance.rite.RiteKit;
import de.aetherion.bossengine.skill.t2.T2Mechanics;
import de.aetherion.bossengine.util.TextUtil;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.Vfx;

import net.kyori.adventure.title.Title;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;

/**
 * Encounter layer for the Borderlands rite bosses and the early dungeon floors.
 *
 * <p>The four rite bosses (Hollow Lurker, Bridge Troll, McNugget, Skuldugery) are run entirely by their
 * {@link RiteKit}: arrival, signature move, look. What stays here is the intro card for Pathwarden and the
 * Frostbound, whose own directors run the rest. (The Sentinel has its own script: {@code deep.SentinelScript}.)
 */
final class RiteDirector {

    private static final Color WHITE = Color.fromRGB(0xFFFFFF);

    private enum Kind {
        WARDEN("&3&lPathwarden", "Warden of the Path", "Wächter des Pfads", ShapeFx.SOUL),
        FROST("&b&lThe Frostbound", "Winter With a Grudge", "Ein Winter mit Groll", ShapeFx.ICE),
        NONE("", "", "", WHITE);

        final String name;
        final String epithetEn;
        final String epithetDe;
        final Color color;

        Kind(String name, String epithetEn, String epithetDe, Color color) {
            this.name = name;
            this.epithetEn = epithetEn;
            this.epithetDe = epithetDe;
            this.color = color;
        }

        static Kind of(String id) {
            return switch (id) {
                case "pathwarden" -> WARDEN;
                case "dungeon_frostbound" -> FROST;
                default -> NONE;
            };
        }
    }

    private final BossInstance instance;
    private Kind kind;
    private boolean introduced;

    RiteDirector(BossInstance instance) {
        this.instance = instance;
    }

    /** Body bound; a fresh spawn plays the kit's arrival, an adopted body does not. */
    void onBind(boolean fresh) {
        RiteKit kit = RiteKit.of(instance);
        if (kit != null) {
            kit.bind(instance.getEntity(), fresh && instance.getSpawnCause() != SpawnCause.UNKNOWN);
        }
    }

    boolean isArriving() {
        RiteKit kit = RiteKit.owns(instance) ? RiteKit.of(instance) : null;
        return kit != null && kit.isArriving();
    }

    void tick() {
        RiteKit kit = RiteKit.of(instance);
        if (kit != null) {
            kit.tick();
            return;
        }
        if (kind == null) {
            kind = Kind.of(de.aetherion.bossengine.fx.CombatTheatrics.id(instance));
        }
        if (kind == Kind.NONE) {
            return;
        }
        LivingEntity boss = instance.getEntity();
        if (boss == null || !boss.isValid() || !instance.isAlive()) {
            return;
        }
        // the Pathwarden's name falls when his entrance is over and he can be fought
        if (!introduced && !instance.isArriving()) {
            introduced = intro(boss);
        }
    }

    // intro ---------------------------------------------------------------------------------------------

    private boolean intro(LivingEntity boss) {
        List<Player> near = T2Mechanics.nearby(boss, 40);
        if (near.isEmpty()) {
            return false;
        }
        Location at = boss.getLocation();
        Title.Times times = Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2400), Duration.ofMillis(900));
        for (Player p : near) {
            String epithet = AetherServices.german(p) ? kind.epithetDe : kind.epithetEn;
            HudStage.title(p, Title.title(TextUtil.component(kind.name), TextUtil.component("&7" + epithet), times));
            if (kind == Kind.WARDEN) {
                p.playSound(at, Sound.BLOCK_IRON_DOOR_CLOSE, SoundCategory.HOSTILE, 1.4f, 0.5f);
                p.playSound(at, Sound.BLOCK_CHAIN_PLACE, SoundCategory.HOSTILE, 1.2f, 0.5f);
            } else {
                p.playSound(at, Sound.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 0.35f, 1.6f);
                p.playSound(at, Sound.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, 0.8f, 0.6f);
            }
        }
        if (kind != Kind.WARDEN) {
            Vfx.rune(at.clone().add(0, 0.1, 0), kind.color, 3.2, 50);
            Vfx.wave(at.clone().add(0, 0.15, 0), kind.color, 5.0, 16);
        }
        return true;
    }
}
