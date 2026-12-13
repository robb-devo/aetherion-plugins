package de.aetherion.tutorial.isle;

import de.aetherion.core.api.BarChrome;

/**
 * The isle, one step at a time. The order is the lesson plan: every step needs what the one before it gave, each
 * system is met when it is first needed, and the boss comes last.
 *
 * <p>2026-12-13 (Robb, after the Morningbell review: "nach 20 Minuten ... erst Farmen, danach Pets holen und danach
 * erst Combat, das ist weird"; "erst ein Pet-Treat herstellen und dann ein Pet fangen ... komisch"): the fight comes
 * right after Ansel's sword, the pet is caught before Hob's field (so the biscuit has a reason: it is hungry), and
 * Captain Wim gives the reason for the boss at the pier, so Old Clanger is the finale. The arrows find the way on
 * the trail's network ({@link Guide#lead}), whatever the order.
 *
 * <p>{@code mark} is the named spot the arrow points at ({@code isle.json}), {@code teacher} the cast member who
 * owns the step (the one who reminds, and reacts when it is done).
 *
 * <p>Names are stored in the players' tutorial files. A name that is gone (the dash drill, the sphere at the
 * workbench, the pet menu steps, all retired 2026-12-13) starts that run over: no migrations before the beta.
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
    /** Armour from what was mined; then the sword, the first booster made by hand (nine of one thing), the anvil. */
    TALK_ANSEL("ansel", Cast.ANSEL, BarChrome.Icon.COMPASS),
    CRAFT_ARMOR("forge_bench", Cast.ANSEL, BarChrome.Icon.ANVIL),
    WEAR_ARMOR(null, Cast.ANSEL, BarChrome.Icon.ANVIL),
    TALK_ANSEL_AGAIN("ansel", Cast.ANSEL, BarChrome.Icon.QUEST_READY),
    CRAFT_BOOSTER("forge_bench", Cast.ANSEL, BarChrome.Icon.ANVIL),
    SOCKET("anvil", Cast.ANSEL, BarChrome.Icon.ANVIL),
    /**
     * How a fight works here, right after the sword, one thing at a time on Hilde's straw dummy: full swings, the
     * parry, the roll. Then the first skill tree point (Combat's Longer Dodge; the step kept its old name TALENT) as
     * the reward for the roll, and the real thing in the old graveyard.
     */
    TALK_HILDE("hilde", Cast.HILDE, BarChrome.Icon.COMPASS),
    DRILL_FINISHER("drill_center", Cast.HILDE, BarChrome.Icon.FLAG),
    DRILL_PARRY("drill_center", Cast.HILDE, BarChrome.Icon.FLAG),
    DRILL_ROLL("drill_center", Cast.HILDE, BarChrome.Icon.FLAG),
    TALENT(null, Cast.HILDE, BarChrome.Icon.STAR),
    /**
     * 2026-12-04 (Robb: "das man erstmal alles grob an nem dummy durch geht. und dann sagt er, man solle bei echten
     * monstern testen"): after the straw dummy, the real thing. The dead of the old graveyard under the Old Watch.
     */
    FIGHT_RESTLESS("graveyard", Cast.HILDE, BarChrome.Icon.FLAG),
    /**
     * Pets: Wren hands over a Catch Sphere, the catch, then the player sends it out from the Journal's Pets page
     * (Robb 2026-12-13: a pet that came out by itself taught nothing about pets).
     */
    TALK_WREN("shepherd", Cast.WREN, BarChrome.Icon.COMPASS),
    CATCH_PET("pet_meadow", Cast.WREN, BarChrome.Icon.PAW),
    EQUIP_PET(null, Cast.WREN, BarChrome.Icon.PAW),
    /** The Downs: the hoe and the harvest, and what the fields give the hungry pet. */
    TALK_HOB("farmer", Cast.HOB, BarChrome.Icon.COMPASS),
    HARVEST("wheat_field", Cast.HOB, BarChrome.Icon.WHEAT),
    TRADE_HOB("farmer", Cast.HOB, BarChrome.Icon.QUEST_READY),
    /**
     * 2026-12-05 (Robb: "bei hob sollte er einem mit guidance auch erklären, wie man ein pet treat macht. inklusive
     * im rezepte buch auf die nächste seite gehen. das fehlt"): the Pet Biscuit is baked right here, with the
     * Recipe Book's call ring leading all the way in (category, page arrow, entry, Insta Craft), and fed right here.
     */
    BAKE_BISCUIT(null, Cast.HOB, BarChrome.Icon.WHEAT),
    FEED_PET(null, Cast.HOB, BarChrome.Icon.PAW),
    /** The pier: Captain Wim cannot sail, the harbour bell is gone. */
    TALK_WIM_BELL("captain", Cast.WIM, BarChrome.Icon.COMPASS),
    /** Everything at once: Old Clanger, the finale. */
    GO_FLAT("arena_gate_west", Cast.WIM, BarChrome.Icon.COMPASS),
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
                || this == TALK_HILDE || this == TALK_WIM_BELL || this == TALK_WIM;
    }

    /** One of Hilde's drills in the ring. */
    boolean drill() {
        return this == DRILL_FINISHER || this == DRILL_PARRY || this == DRILL_ROLL;
    }

    /** At or after {@code other} in the lesson order. */
    boolean atLeast(Step other) {
        return ordinal() >= other.ordinal();
    }

    /** Strictly after {@code other} in the lesson order. */
    boolean after(Step other) {
        return ordinal() > other.ordinal();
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
