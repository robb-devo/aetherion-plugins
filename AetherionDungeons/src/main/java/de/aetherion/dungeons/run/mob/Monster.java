package de.aetherion.dungeons.run.mob;

import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import java.util.HashMap;
import java.util.Map;

/** One monster alive in a run: its vanilla carrier, its own pool of health, its plates and what it is doing. */
public final class Monster {

    public final Mob mob;
    public final MonsterKind kind;
    public final int room;
    public final double maxHealth;
    public double health;
    /** Its name and bar, one plate per language. */
    public TextDisplay plateEn;
    public TextDisplay plateDe;
    /** Ticks until each of the kind's moves is ready again. */
    public final int[] cooldown;
    public int next;
    public Move.Action action;
    public Player target;
    /** A thing that stands and is cut down (a banner): not counted for the room, no moves. */
    public boolean thing;
    /** Share of a hit this monster shrugs off while a banner stands near (0 = none). */
    public double hardened;
    /** What a move remembers on its monster between ticks. */
    public final Map<String, Object> notes = new HashMap<>();
    public boolean dead;

    // what Tactics keeps on a monster between its thoughts
    Player alarm;
    int alarmUntil;
    int dodgeAt;
    int rushAt;
    Tactics.Mode mode = Tactics.Mode.NONE;
    int modeUntil;
    int orbit = 1;
    int strafeFlip;
    int stuck;
    org.bukkit.Location lastSpot;
    boolean regrouped;
    Monster friend;
    final int stagger;

    public Monster(Mob mob, MonsterKind kind, int room, double health) {
        this.mob = mob;
        this.kind = kind;
        this.room = room;
        this.maxHealth = health;
        this.health = health;
        this.cooldown = new int[kind.moves().size()];
        this.stagger = Math.floorMod(mob.getUniqueId().hashCode(), 20);
    }

    public boolean alive() {
        return !dead && mob.isValid() && !mob.isDead();
    }

    public double share() {
        return maxHealth <= 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, health / maxHealth));
    }
}
