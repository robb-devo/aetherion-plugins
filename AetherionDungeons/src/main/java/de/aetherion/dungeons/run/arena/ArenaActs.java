package de.aetherion.dungeons.run.arena;

import java.util.Map;

/** The acts of each floor's arena by name. A new act is a small class and one line here. */
public final class ArenaActs {

    private static final Map<String, ArenaAct> FLOOR_ONE = Map.ofEntries(
            Map.entry("gate_open", new GateAct(true)),
            Map.entry("gate_shut", new GateAct(false)),
            Map.entry("lamp_row_off", new LampRowAct(false)),
            Map.entry("lamp_row_on", new LampRowAct(true)),
            Map.entry("cage_drop", new CageDropAct()),
            Map.entry("pillar_break", new PillarBreakAct()),
            Map.entry("grate_open", new GrateAct(true)),
            Map.entry("grate_shut", new GrateAct(false)),
            Map.entry("bars_up", new BarsAct(true)),
            Map.entry("bars_down", new BarsAct(false)),
            Map.entry("roll_call", new RollCallAct()));

    private ArenaActs() {
    }

    public static Map<String, ArenaAct> of(int floor) {
        return floor == 1 ? FLOOR_ONE : Map.of();
    }
}
