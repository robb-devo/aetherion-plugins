package de.aetherion.tutorial.isle;

import de.aetherion.core.api.BarChrome;

/**
 * The isle, one step at a time. The order is the lesson plan: every step needs what the one before it gave, each
 * system is met when it is first needed, and the boss comes last.
 *
 * <p>{@code mark} is the named spot the arrow points at ({@code isle.json}), {@code teacher} the cast member who
 * owns the step (the one who reminds, and reacts when it is done).
 *
 * <p>Names are stored in the players' tutorial files: new steps may be added anywhere, existing names stay.
 */
enum Step {
    /** The first minute: before dawn on the bell hill. */
    ARRIVE(null, Cast.TOLLY, BarChrome.Icon.COMPASS),
    RING_BELL("bell", Cast.TOLLY, BarChrome.Icon.STAR),
    /** The Journal: where everything is written down. */
    TALK_ODA("oda", Cast.ODA, BarChrome.Icon.QUEST),
    OPEN_JOURNAL(null, Cast.ODA, BarChrome.Icon.QUEST),
    /** Felling, and the first skill level. */
    TALK_BURR("burr", Cast.BURR, BarChrome.Icon.COMPASS),
    FELL_TREE("lesson_tree_1", Cast.BURR, BarChrome.Icon.AXE),
    TRADE_BURR("burr", Cast.BURR, BarChrome.Icon.QUEST_READY),
    /** The workbench: the first tool made by hand. */
    CRAFT_PICKAXE("workbench", Cast.BURR, BarChrome.Icon.PICK),
    /** Mining, and what Mining Power is. */
    TALK_GRETT("grett", Cast.GRETT, BarChrome.Icon.COMPASS),
    MINE("coal_seam", Cast.GRETT, BarChrome.Icon.PICK),
    TRY_IRON("iron_vein", Cast.GRETT, BarChrome.Icon.PICK),
    /**
     * 2026-12-03 (Robb: "wir sagen hol stein und kohle. erwähnen, man kann daraus besseres machen. gehen aber nie
     * drauf ein ... man soll hier LERNEN"): the iron refused, so the player makes the way to it themselves: the coal
     * becomes a Mining Pickaxe (Journal workbench), it takes the copper, the copper becomes a Mining Chestplate, and
     * with it on the iron gives way.
     */
    CRAFT_MINING_PICK(null, Cast.GRETT, BarChrome.Icon.PICK),
    MINE_COPPER(null, Cast.GRETT, BarChrome.Icon.PICK),
    CRAFT_MINING_CHEST(null, Cast.GRETT, BarChrome.Icon.ANVIL),
    BREAK_IRON("iron_vein", Cast.GRETT, BarChrome.Icon.PICK),
    /** Armour from what was mined; then the first booster, made by hand (nine of one thing), and the anvil. */
    TALK_ANSEL("ansel", Cast.ANSEL, BarChrome.Icon.COMPASS),
    CRAFT_ARMOR("forge_bench", Cast.ANSEL, BarChrome.Icon.ANVIL),
    WEAR_ARMOR(null, Cast.ANSEL, BarChrome.Icon.ANVIL),
    TALK_ANSEL_AGAIN("ansel", Cast.ANSEL, BarChrome.Icon.QUEST_READY),
    CRAFT_BOOSTER("forge_bench", Cast.ANSEL, BarChrome.Icon.ANVIL),
    SOCKET("anvil", Cast.ANSEL, BarChrome.Icon.ANVIL),
    /** The Downs: the hoe and the harvest (what the fields give, pets eat). */
    TALK_HOB("farmer", Cast.HOB, BarChrome.Icon.COMPASS),
    HARVEST("wheat_field", Cast.HOB, BarChrome.Icon.WHEAT),
    TRADE_HOB("farmer", Cast.HOB, BarChrome.Icon.QUEST_READY),
    /**
     * 2026-12-05 (Robb: "bei hob sollte er einem mit guidance auch erklären, wie man ein pet treat macht. inklusive
     * im rezepte buch auf die nächste seite gehen. das fehlt"): the Pet Biscuit is baked right here, with the
     * Recipe Book's call ring leading all the way in (category, page arrow, entry, Insta Craft).
     */
    BAKE_BISCUIT(null, Cast.HOB, BarChrome.Icon.WHEAT),
    /** Pets: a Catch Sphere from coal and wood (both lessons behind them), the first catch, the companion. */
    TALK_WREN("shepherd", Cast.WREN, BarChrome.Icon.COMPASS),
    CRAFT_SPHERE("pet_bench", Cast.WREN, BarChrome.Icon.PICK),
    CATCH_PET("pet_meadow", Cast.WREN, BarChrome.Icon.PAW),
    EQUIP_PET(null, Cast.WREN, BarChrome.Icon.PAW),
    FEED_PET(null, Cast.WREN, BarChrome.Icon.PAW),
    /** The Aetherlex: the book every pet the player meets is written into. */
    OPEN_LEX(null, Cast.WREN, BarChrome.Icon.PAW),
    /**
     * The first skill tree point (Combat's Longer Dodge; the step kept its old name TALENT), then how a fight works
     * here, one thing at a time on Hilde's straw dummy: full swings, the parry, the roll, the dash.
     */
    TALK_HILDE("hilde", Cast.HILDE, BarChrome.Icon.COMPASS),
    TALENT(null, Cast.HILDE, BarChrome.Icon.STAR),
    DRILL_FINISHER("drill_center", Cast.HILDE, BarChrome.Icon.FLAG),
    DRILL_PARRY("drill_center", Cast.HILDE, BarChrome.Icon.FLAG),
    DRILL_ROLL("drill_center", Cast.HILDE, BarChrome.Icon.FLAG),
    DRILL_DASH("drill_center", Cast.HILDE, BarChrome.Icon.FLAG),
    /**
     * 2026-12-04 (Robb: "das man erstmal alles grob an nem dummy durch geht. und dann sagt er, man solle bei echten
     * monstern testen"): after the straw dummy, the real thing. The dead of the old graveyard under the Old Watch.
     */
    FIGHT_RESTLESS("graveyard", Cast.HILDE, BarChrome.Icon.FLAG),
    /** Everything at once: Old Clanger. */
    GO_FLAT("arena_gate_north", Cast.HILDE, BarChrome.Icon.COMPASS),
    BOSS("clanger", null, BarChrome.Icon.WARN),
    /** The ferry. */
    TALK_WIM("captain", Cast.WIM, BarChrome.Icon.COMPASS),
    DEPART(null, Cast.WIM, BarChrome.Icon.COMPASS),
    DONE(null, null, BarChrome.Icon.STAR);

    final String mark;
    final String teacher;
    final BarChrome.Icon icon;

    Step(String mark, String teacher, BarChrome.Icon icon) {
        this.mark = mark;
        this.teacher = teacher;
        this.icon = icon;
    }

    Step next() {
        Step[] all = values();
        return this == DONE ? DONE : all[ordinal() + 1];
    }

    /** The step is "go and talk to its teacher". */
    boolean talk() {
        return this == TALK_ODA || this == TALK_BURR || this == TRADE_BURR || this == TALK_GRETT || this == TALK_ANSEL
                || this == TALK_ANSEL_AGAIN || this == TALK_HOB || this == TRADE_HOB || this == TALK_WREN
                || this == TALK_HILDE || this == TALK_WIM;
    }

    /** One of Hilde's drills in the ring. */
    boolean drill() {
        return this == DRILL_FINISHER || this == DRILL_PARRY || this == DRILL_ROLL || this == DRILL_DASH;
    }

    static Step parse(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            return valueOf(name.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
