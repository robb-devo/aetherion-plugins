package de.aetherion.dungeons.run.arena;

import java.util.Map;

/** The acts of each floor's arena by name. A new act is a small class and one line here. */
public final class ArenaActs {

    private static final Map<String, ArenaAct> FLOOR_ONE = Map.of(
            "gate_open", new GateAct(true),
            "gate_shut", new GateAct(false),
            "lamp_row_off", new LampRowAct(false),
            "lamp_row_on", new LampRowAct(true),
            "cage_drop", new CageDropAct(),
            "pillar_break", new PillarBreakAct(),
            "grate_open", new GrateAct(true),
            "grate_shut", new GrateAct(false));

    private ArenaActs() {
    }

    public static Map<String, ArenaAct> of(int floor) {
        return floor == 1 ? FLOOR_ONE : Map.of();
    }
}
