package de.aetherion.bossengine.combat;

import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.bossengine.model.BossPhase;

import java.util.List;

/**
 * A boss's later phases hit harder (Robb 2026-12-11 about the Exile: "mit jeder Phase deutlich aggressiver, T3-Bosse
 * sollen scheppern"). The first phase hits as tuned, the last two fifths harder, the ones between in even steps
 * (three phases: 1.0, 1.2, 1.4; two phases: 1.0, 1.4). Gear still decides how many blows you live through: this only
 * raises the strength a blow is dealt with ({@link BossHits#fiercer}).
 */
public final class Fury {

    /** How much harder the last phase hits than the first. */
    static final double LAST = 1.4;

    private Fury() {
    }

    /** The multiplier for the boss's current phase, 1 when it has only one or none. */
    public static double of(BossInstance instance) {
        if (instance == null || instance.getTemplate() == null) {
            return 1.0;
        }
        BossPhase current = instance.getCurrentPhase();
        List<BossPhase> phases = instance.getTemplate().getPhases();
        if (current == null || phases == null || phases.size() < 2) {
            return 1.0;
        }
        int above = 0;
        for (BossPhase phase : phases) {
            if (phase.getHealthPercent() > current.getHealthPercent()) {
                above++;
            }
        }
        return step(above, phases.size());
    }

    /** The multiplier of phase {@code index} (0 = first) of {@code count}. */
    static double step(int index, int count) {
        if (count < 2) {
            return 1.0;
        }
        int i = Math.max(0, Math.min(count - 1, index));
        return 1.0 + (LAST - 1.0) * i / (count - 1);
    }

    /** {@code power} as the boss's current phase deals it. */
    public static double power(BossInstance instance, double power) {
        double times = of(instance);
        return times == 1.0 ? power : BossHits.fiercer(power, times);
    }
}
