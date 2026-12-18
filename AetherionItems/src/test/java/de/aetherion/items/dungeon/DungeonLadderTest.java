package de.aetherion.items.dungeon;

import de.aetherion.items.item.CombatCurve;
import de.aetherion.items.manager.EquippedGear;
import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.model.ItemStats;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dungeon ladder's five rules, as numbers (docs/dungeons/DESIGN.md 2). */
class DungeonLadderTest {

    private static final String[] COMBAT = {"combat_helmet", "combat_chestplate", "combat_leggings", "combat_boots"};

    private static String tier(String base, int tier) {
        return tier <= 1 ? base : base + "_" + tier;
    }

    /** A Combat set of a tier with its sword: bare, or with the fullest load (13 Lapis + 1 Diamond, sword 14 Diamond). */
    private static DungeonLadder.Line combat(int tier, boolean full) {
        DungeonLadder.Line sum = DungeonLadder.Line.NONE;
        for (int i = 0; i <= COMBAT.length; i++) {
            boolean sword = i == COMBAT.length;
            ItemStats base = CombatCurve.exactBase(tier(sword ? "combat_sword" : COMBAT[i], tier));
            ItemStats s = new ItemStats();
            if (full && sword) {
                s.setDiamondBoosters(14);
            } else if (full) {
                s.setLapisBoosters(13);
                s.setDiamondBoosters(1);
            }
            CombatCurve.applyTo(s, base);
            sum = sum.plus(new DungeonLadder.Line(s.getDamage(), s.getDefense(), s.getHealth(), s.getAttackSpread(),
                    s.getCritChance(), s.getCritDamage(), 0));
        }
        return sum;
    }

    @Test
    void theEntryLineIsCombatOneWithAllBoosters() {
        DungeonLadder.Line entry = DungeonLadder.entryTotal();
        System.out.printf(java.util.Locale.ROOT, "entry line: toughness %.1f damage %.2f%n", entry.toughness(), entry.damage());
        // DESIGN 2.2: about 90 and about 25
        assertEquals(90.0, entry.toughness(), 9.0);
        assertEquals(25.0, entry.damage(), 2.5);
        assertEquals(combat(1, true).toughness(), entry.toughness(), 1.0e-6);
        assertEquals(combat(1, true).damage(), entry.damage(), 1.0e-6);
        assertEquals(0.0, DungeonLadder.entry(EquippedGear.Slot.OFF_HAND).damage(), 0.0, "nothing counts in the off hand");
    }

    @Test
    void everyRungIsOneCurveStepOverTheOneBefore() {
        for (DungeonCalling calling : DungeonCalling.values()) {
            for (int rung = 2; rung <= DungeonLadder.RUNGS; rung++) {
                DungeonLadder.Line low = DungeonLadder.fullSet(calling, rung - 1);
                DungeonLadder.Line high = DungeonLadder.fullSet(calling, rung);
                double toughness = high.toughness() / low.toughness();
                double damage = high.damage() / low.damage();
                assertTrue(toughness >= 1.55 && toughness <= 1.85, calling + " rung " + rung + " toughness x" + toughness);
                assertTrue(damage >= 1.5 && damage <= 1.8, calling + " rung " + rung + " damage x" + damage);
            }
        }
        // Rung 1 stands on Combat IV bare (2026-12-18, Robb's ladder: no entry line any more), the even calling and
        // the five callings together, within 15 %
        DungeonLadder.Line four = combat(4, false);
        DungeonLadder.Line vanguard = DungeonLadder.fullSet(DungeonCalling.VANGUARD, 1);
        assertEquals(1.0, vanguard.toughness() / four.toughness(), 0.15, "rung 1 toughness against Combat IV");
        assertEquals(1.0, vanguard.damage() / four.damage(), 0.15, "rung 1 damage against Combat IV");
        double meanToughness = 0;
        double meanDamage = 0;
        for (DungeonCalling calling : DungeonCalling.values()) {
            meanToughness += DungeonLadder.fullSet(calling, 1).toughness() / DungeonCalling.values().length;
            meanDamage += DungeonLadder.fullSet(calling, 1).damage() / DungeonCalling.values().length;
        }
        assertEquals(1.0, meanToughness / four.toughness(), 0.15, "mean toughness against Combat IV");
        assertEquals(1.0, meanDamage / four.damage(), 0.15, "mean damage against Combat IV");
        // rung 2 with Core III and its full boosters' worth stands past a fully boosted Combat V (Floor 3's key)
        DungeonLadder.Line cored = DungeonLadder.fullSet(DungeonCalling.VANGUARD, 2).times(1.0 + DungeonLadder.coreLift(3));
        assertTrue(cored.toughness() > combat(5, false).toughness() * 1.15, "rung 2 + Core III over Combat V");
    }

    @Test
    void callingsShiftTheSplitAsDesigned() {
        for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
            DungeonLadder.Line even = DungeonLadder.fullSet(DungeonCalling.VANGUARD, rung);
            DungeonLadder.Line bulwark = DungeonLadder.fullSet(DungeonCalling.BULWARK, rung);
            DungeonLadder.Line shade = DungeonLadder.fullSet(DungeonCalling.SHADE, rung);
            assertEquals(1.30, bulwark.toughness() / even.toughness(), 0.05, "Bulwark toughness, rung " + rung);
            assertEquals(0.75, bulwark.damage() / even.damage(), 0.05, "Bulwark damage, rung " + rung);
            assertEquals(0.75, shade.toughness() / even.toughness(), 0.05, "Shade toughness, rung " + rung);
            assertEquals(1.30, shade.damage() / even.damage(), 0.05, "Shade damage, rung " + rung);
        }
    }

    @Test
    void aFullCoreThreeSetStaysUnderTheNextRung() {
        double lift = 1.0 + DungeonLadder.coreLift(3);
        assertEquals(1.25, lift, 1.0e-9);
        assertEquals(1.08, 1.0 + DungeonLadder.coreLift(1), 1.0e-9);
        assertEquals(1.16, 1.0 + DungeonLadder.coreLift(2), 1.0e-9);
        for (DungeonCalling calling : DungeonCalling.values()) {
            for (int rung = 1; rung < DungeonLadder.RUNGS; rung++) {
                DungeonLadder.Line cored = DungeonLadder.fullSet(calling, rung).times(lift);
                DungeonLadder.Line next = DungeonLadder.fullSet(calling, rung + 1);
                assertTrue(cored.toughness() < next.toughness(), calling + " rung " + rung + " toughness with Core III");
                assertTrue(cored.damage() < next.damage(), calling + " rung " + rung + " damage with Core III");
            }
        }
    }

    @Test
    void outsideDungeonGearLandsOnTheSurfaceTierOfItsRung() {
        // Outside a run a piece counts its own stats (the tooltip's), inside the Deep buffs them (rule 3). 2026-12-18,
        // Robb's ladder: outside, rungs 1 and 2 are about Combat III, rung 3 about Combat IV (the Deep's buff is what
        // makes them strong). "About": inside the band the tier spans from bare to its fullest load, 15 % either side.
        for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
            DungeonLadder.Line outside = DungeonLadder.fullSet(DungeonCalling.VANGUARD, rung).times(DungeonLadder.OUTSIDE_SHARE);
            int tier = rung == 3 ? 4 : 3;
            DungeonLadder.Line bare = combat(tier, false);
            DungeonLadder.Line full = combat(tier, true);
            System.out.printf(java.util.Locale.ROOT,
                    "rung %d outside: toughness %.0f (Combat %d: %.0f-%.0f) damage %.1f (%.1f-%.1f)%n", rung,
                    outside.toughness(), tier, bare.toughness(), full.toughness(), outside.damage(), bare.damage(),
                    full.damage());
            assertTrue(outside.toughness() >= bare.toughness() * 0.85 && outside.toughness() <= full.toughness() * 1.15,
                    "rung " + rung + " outside toughness " + outside.toughness());
            assertTrue(outside.damage() >= bare.damage() * 0.85 && outside.damage() <= full.damage() * 1.15,
                    "rung " + rung + " outside damage " + outside.damage());
            if (tier + 1 <= 5) {
                assertTrue(outside.toughness() < combat(tier + 1, false).toughness(), "never a skip of the next tier");
            }
        }
    }

    @Test
    void surfaceGearIsLevelledToTheEntryLineAndWeakerGearIsLeftAlone() {
        EquippedGear.Slot[] slots = {EquippedGear.Slot.HELMET, EquippedGear.Slot.CHESTPLATE, EquippedGear.Slot.LEGGINGS,
                EquippedGear.Slot.BOOTS};
        String[] exile = {"hollow_sun_helmet", "hollow_sun_chestplate", "hollow_sun_leggings", "hollow_sun_boots"};
        ItemCapability[] stats = {ItemCapability.DAMAGE, ItemCapability.DEFENSE, ItemCapability.HEALTH,
                ItemCapability.ATTACK_SPREAD, ItemCapability.CRIT_CHANCE, ItemCapability.CRIT_DAMAGE};
        DungeonLadder.Line combatFive = DungeonLadder.Line.NONE;
        DungeonLadder.Line exileSet = DungeonLadder.Line.NONE;
        for (int i = 0; i < slots.length; i++) {
            DungeonLadder.Line entry = DungeonLadder.entry(slots[i]);
            for (String id : new String[]{tier(COMBAT[i], 5), exile[i]}) {
                ItemStats piece = CombatCurve.exactBase(id);
                assertNotNull(piece, id);
                DungeonLadder.Line counted = capped(slots[i], piece);
                assertEquals(entry.defense(), counted.defense(), 1.0e-9, id + " defense");
                assertEquals(entry.health(), counted.health(), 1.0e-9, id + " health");
                for (ItemCapability stat : stats) {
                    assertTrue(counted.get(stat) <= entry.get(stat) + 1.0e-9, id + " " + stat);
                }
                if (id.startsWith("combat")) {
                    combatFive = combatFive.plus(counted);
                } else {
                    exileSet = exileSet.plus(counted);
                }
            }
        }
        ItemStats sword = CombatCurve.exactBase("combat_sword_5");
        DungeonLadder.Line swordIn = capped(EquippedGear.Slot.MAIN_HAND, sword);
        assertEquals(DungeonLadder.entry(EquippedGear.Slot.MAIN_HAND), swordIn, "a Combat V sword is the entry sword");
        // a whole Combat V set inside a run is the entry line, to the number
        assertEquals(DungeonLadder.entryTotal().toughness(), combatFive.toughness(), 1.0e-6);
        assertEquals(DungeonLadder.entryTotal().damage(), combatFive.plus(swordIn).damage(), 1.0e-6);
        assertTrue(exileSet.toughness() <= DungeonLadder.entryTotal().toughness() + 1.0e-6);

        // A Simple chestplate (3 Defense) is under the line: it counts as it is.
        assertEquals(3.0, DungeonLadder.capInside(EquippedGear.Slot.CHESTPLATE, ItemCapability.DEFENSE, 3.0), 0.0);
        assertEquals(10.0, DungeonLadder.capInside(EquippedGear.Slot.MAIN_HAND, ItemCapability.DAMAGE, 10.0), 0.0);
        // Gathering stats are no business of a run.
        assertEquals(500.0, DungeonLadder.capInside(EquippedGear.Slot.MAIN_HAND, ItemCapability.FORTUNE, 500.0), 0.0);
        // The Ashen Katana is Floor 3's signature: never levelled.
        assertTrue(DungeonLadder.countsInFull("ashen_katana"));
        assertFalse(DungeonLadder.countsInFull("combat_sword_5"));
    }

    private static DungeonLadder.Line capped(EquippedGear.Slot slot, ItemStats s) {
        return new DungeonLadder.Line(
                DungeonLadder.capInside(slot, ItemCapability.DAMAGE, s.getDamage()),
                DungeonLadder.capInside(slot, ItemCapability.DEFENSE, s.getDefense()),
                DungeonLadder.capInside(slot, ItemCapability.HEALTH, s.getHealth()),
                DungeonLadder.capInside(slot, ItemCapability.ATTACK_SPREAD, s.getAttackSpread()),
                DungeonLadder.capInside(slot, ItemCapability.CRIT_CHANCE, s.getCritChance()),
                DungeonLadder.capInside(slot, ItemCapability.CRIT_DAMAGE, s.getCritDamage()),
                DungeonLadder.capInside(slot, ItemCapability.SPEED, s.getSpeed()));
    }

    @Test
    void aPieceCountsInFullInsideAndSixtyPercentOutside() {
        String id = DungeonCalling.BULWARK.itemId(DungeonPiece.CHESTPLATE, 2);
        DungeonLadder.Line base = DungeonLadder.base(id);
        double inside = DungeonLadder.counted(base, ItemCapability.DEFENSE, 2, 0, null, false, true);
        assertEquals(base.defense(), inside, 1.0e-9);
        assertEquals(inside * 0.60, DungeonLadder.counted(base, ItemCapability.DEFENSE, 2, 0, null, false, false), 1.0e-9);
        // Core II lifts the stat, the trait is added on top, a mark doubles the trait; all of it x0.6 outside.
        double guard = DungeonLadder.traitSize(DeepTrait.GUARD, 2);
        assertEquals(base.defense() * 1.16 + guard,
                DungeonLadder.counted(base, ItemCapability.DEFENSE, 2, 2, DeepTrait.GUARD, false, true), 1.0e-9);
        assertEquals(base.defense() * 1.16 + 2 * guard,
                DungeonLadder.counted(base, ItemCapability.DEFENSE, 2, 2, DeepTrait.GUARD, true, true), 1.0e-9);
        assertEquals((base.defense() * 1.16 + 2 * guard) * 0.60,
                DungeonLadder.counted(base, ItemCapability.DEFENSE, 2, 2, DeepTrait.GUARD, true, false), 1.0e-9);
        // a trait of another stat does not touch this one
        assertEquals(base.defense(),
                DungeonLadder.counted(base, ItemCapability.DEFENSE, 2, 0, DeepTrait.VIGOR, true, true), 1.0e-9);
        assertEquals(1.0 / 8.0, DungeonLadder.MARK_CHANCE, 1.0e-12);
        for (DeepTrait trait : DeepTrait.values()) {
            for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
                assertTrue(DungeonLadder.traitSize(trait, rung) > 0, trait + " has a size on rung " + rung);
                if (rung > 1) {
                    assertTrue(DungeonLadder.traitSize(trait, rung) > DungeonLadder.traitSize(trait, rung - 1));
                }
            }
        }
    }

    @Test
    void aFullSetOfMarkedTraitsStaysUnderTheNextRungToo() {
        // the chase (five marked pieces with the right trait) plus Core III is the finished set, not the next floor
        for (int rung = 1; rung < DungeonLadder.RUNGS; rung++) {
            DungeonLadder.Line set = DungeonLadder.fullSet(DungeonCalling.VANGUARD, rung).times(1.25);
            double guard = DungeonLadder.traitSize(DeepTrait.GUARD, rung, true) * 4;
            double edge = DungeonLadder.traitSize(DeepTrait.EDGE, rung, true) * 5;
            double tough = (20 + set.health()) * (100 + set.defense() + guard) / 100.0;
            assertTrue(tough < DungeonLadder.fullSet(DungeonCalling.VANGUARD, rung + 1).toughness(), "rung " + rung);
            assertTrue(set.damage() + edge < DungeonLadder.fullSet(DungeonCalling.VANGUARD, rung + 1).damage(), "rung " + rung);
        }
    }

    @Test
    void idsFollowTheContract() {
        List<String> ids = DeepGear.gearIds();
        assertEquals(60 + 15 + 2, ids.size());
        assertEquals(ids.size(), new HashSet<>(ids).size());
        for (String id : ids) {
            DeepGear.Kind kind = DeepGear.parse(id);
            assertNotNull(kind, id);
            assertFalse(kind.sigil());
            assertNotNull(DungeonLadder.base(id), id);
            assertNotNull(DeepNames.name(id), id);
            assertNotNull(DeepNames.line(id), id);
        }
        assertEquals("deep_bulwark_helmet_1", DungeonCalling.BULWARK.itemId(DungeonPiece.HELMET, 1));
        assertEquals("deep_spiritbind_boots_3", DungeonCalling.SPIRITBIND.itemId(DungeonPiece.BOOTS, 3));
        assertEquals("deep_maul_2", DungeonCalling.BULWARK.weapon().itemId(2));
        assertEquals(DungeonWeaponKind.BOW, DungeonCalling.SHADE.weapon());
        assertEquals(DungeonWeaponKind.SWORD, DungeonCalling.VANGUARD.weapon());
        assertEquals(DungeonWeaponKind.STAFF, DungeonCalling.SANCTUARY.weapon());
        assertEquals(DungeonWeaponKind.WAND, DungeonCalling.SPIRITBIND.weapon());
        for (DungeonWeaponKind kind : DungeonWeaponKind.values()) {
            assertEquals(kind, kind.calling().weapon());
        }
        assertTrue(DeepGear.parse("deep_sigil_shade").sigil());
        assertTrue(DeepGear.parse(DeepGear.SENTINEL_KEY).signature());
        assertEquals(2, DeepGear.parse(DeepGear.FROSTBOUND_GLAIVE).rung());
        // the old ids are gone, the cores are not dungeon gear
        assertNull(DeepGear.parse("dungeon_tank_helmet"));
        assertNull(DeepGear.parse("dungeon_t2_sword"));
        assertNull(DeepGear.parse("dungeon_core"));
        assertNull(DeepGear.parse("deep_bulwark_helmet_4"));
        // names: no two pieces share one
        Set<String> names = new HashSet<>();
        for (String id : ids) {
            assertTrue(names.add(DeepNames.name(id)), "name twice: " + DeepNames.name(id));
        }
        // a signature weapon is its kind's weapon with more Damage
        assertTrue(DungeonLadder.base(DeepGear.SENTINEL_KEY).damage() > DungeonLadder.weapon(DungeonWeaponKind.MAUL, 1).damage());
    }

    @Test
    void theDeepsModelsFillTheirOwnBlockAndClashWithNoOtherLook() throws Exception {
        // tools/gen_deep_items.py and bossforge/deep_weapons.py draw to these numbers
        assertEquals(10500, DungeonCalling.BULWARK.model(DungeonPiece.HELMET, 1));
        assertEquals(10504, DungeonCalling.BULWARK.model(DungeonPiece.HELMET, 2));
        assertEquals(10559, DungeonCalling.SPIRITBIND.model(DungeonPiece.BOOTS, 3));
        assertEquals(10560, DungeonWeaponKind.MAUL.model(1));
        assertEquals(10574, DungeonWeaponKind.WAND.model(3));
        assertEquals(10575, DeepItems.model(DeepGear.parse(DeepGear.SENTINEL_KEY)));
        YamlConfiguration looks = new YamlConfiguration();
        try (Reader in = new InputStreamReader(
                getClass().getClassLoader().getResourceAsStream("armor-looks.yml"), StandardCharsets.UTF_8)) {
            looks.load(in);
        }
        Set<String> taken = new HashSet<>();
        for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
            for (DungeonCalling calling : DungeonCalling.values()) {
                for (DungeonPiece piece : DungeonPiece.values()) {
                    String material = (calling.usesLeather() ? "LEATHER_" : calling == DungeonCalling.BULWARK ? "IRON_"
                            : calling == DungeonCalling.VANGUARD ? "CHAINMAIL_" : "GOLDEN_") + piece.id().toUpperCase();
                    int model = calling.model(piece, rung);
                    assertTrue(taken.add(material + ":" + model), "two pieces share " + material + " " + model);
                    assertNull(looks.get(material + "." + model),
                            calling.itemId(piece, rung) + " would wear the look of " + looks.get(material + "." + model));
                }
            }
        }
    }

    /** Without a row of its own an item would show the picture of whatever stands below it on its material. */
    @Test
    void thePackHasAPictureForEveryPieceOfTheDeep() throws Exception {
        Path tools = Files.exists(Path.of("tools/gui_icons.json")) ? Path.of("tools") : Path.of("AetherionItems/tools");
        com.google.gson.JsonObject icons = com.google.gson.JsonParser.parseString(
                Files.readString(tools.resolve("gui_icons.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Path pack = tools.resolveSibling("resourcepack/assets/aetherion");
        for (String id : DeepGear.gearIds()) {
            String material = DeepItems.materialOf(id).name().toLowerCase(java.util.Locale.ROOT);
            int model = DeepItems.model(DeepGear.parse(id));
            String shown = null;
            for (com.google.gson.JsonElement row : icons.getAsJsonArray(material)) {
                if (row.getAsJsonArray().get(0).getAsInt() == model) {
                    shown = row.getAsJsonArray().get(1).getAsString();
                }
            }
            assertNotNull(shown, id + " has no row " + model + " on " + material);
            String file = shown.substring("aetherion:".length());
            assertTrue(Files.exists(pack.resolve("models/" + file + ".json")), id + " model " + shown);
            if (DeepGear.parse(id).weapon() != null) {   // every weapon of every rung is drawn: no borrowed model
                assertEquals("aetherion:item/weapon/" + id, shown, id + " shows another weapon's model");
            }
        }
    }

    /**
     * Floor 3's signature is the Ashen Katana: its own stats, counted in full. Its stats are LOCKED (Robb, T-06): since
     * the ladder rose (2026-12-18) it no longer outdoes the plain rung 3 sword on Damage; it is worth its ability.
     */
    @Test
    void theAshenKatanaIsWorthFloorThreesSignature() {
        assertEquals(DeepGear.ASHEN_KATANA, DeepItems.signatureId(3));
        assertTrue(DungeonLadder.countsInFull(DeepGear.ASHEN_KATANA));
        assertEquals(86.0, de.aetherion.items.item.BossGearBalance.base(DeepGear.ASHEN_KATANA).getDamage(), 0.0,
                "the Katana's stats are locked");
    }

    @Test
    void theStationsPricesAreTheLaddersAndRiseWithEveryRoll() {
        for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
            assertTrue(DungeonLadder.recastPrice(rung) > DungeonLadder.rerollPrice(rung, 0));
            assertTrue(DungeonLadder.rerollPrice(rung, 1) > DungeonLadder.rerollPrice(rung, 0));
            assertTrue(DungeonLadder.rerollPrice(rung, 2) > DungeonLadder.rerollPrice(rung, 1));
            assertEquals(DungeonLadder.rerollPrice(rung, 500), DungeonLadder.rerollPrice(rung, 1000), "the rise has a ceiling");
            if (rung > 1) {
                assertTrue(DungeonLadder.recastPrice(rung) > DungeonLadder.recastPrice(rung - 1));
            }
        }
        assertEquals(10, DungeonLadder.SHARDS_PER_CORE);
        DeepGear.Kind helmet = DeepGear.parse("deep_bulwark_helmet_2");
        assertEquals("deep_shade_helmet_2", DeepStation.recastId(helmet, DungeonCalling.SHADE));
        assertEquals("deep_wand_3", DeepStation.recastId(DeepGear.parse("deep_maul_3"), DungeonCalling.SPIRITBIND));
        Random rng = new Random(7);
        for (DeepTrait trait : DeepTrait.values()) {
            for (int i = 0; i < 50; i++) {
                assertTrue(DeepStation.otherTrait(trait, rng) != trait, "a roll always changes the trait");
            }
        }
    }

    @Test
    void rankScalesTheAbilityNeverItsCooldown() {
        assertEquals(0.50, Callings.strength(1), 1.0e-9);
        assertEquals(0.70, Callings.strength(2), 1.0e-9);
        assertEquals(0.85, Callings.strength(3), 1.0e-9);
        assertEquals(1.00, Callings.strength(4), 1.0e-9);
        assertEquals(1.00, Callings.strength(9), 1.0e-9);
        assertEquals(24, Callings.cooldownSeconds(DungeonCalling.BULWARK));
        assertEquals(14, Callings.cooldownSeconds(DungeonCalling.SHADE));
        assertEquals(22, Callings.cooldownSeconds(DungeonCalling.VANGUARD));
        assertEquals(18, Callings.cooldownSeconds(DungeonCalling.SANCTUARY));
        assertEquals(26, Callings.cooldownSeconds(DungeonCalling.SPIRITBIND));
        for (DungeonCalling calling : DungeonCalling.values()) {
            List<String> lines = Callings.tooltip(calling);
            assertTrue(lines.get(0).startsWith("§7Passive: "), calling.id());
            for (String line : lines) {
                assertTrue(org.bukkit.ChatColor.stripColor(line).length() <= 46, "wraps: " + line);
            }
        }
    }

    @Test
    void talliesAndShardsTravelAsThePlayerDataPartDeep() throws Exception {
        Path folder = Files.createTempDirectory("deep-ledger");
        DeepLedger ledger = new DeepLedger(folder.toFile(), Logger.getLogger("test"));
        UUID player = UUID.randomUUID();
        assertEquals("deep", ledger.id());
        ledger.addTallies(player, 120);
        ledger.addShards(player, 2, 13);
        assertFalse(ledger.pay(player, 500));
        assertTrue(ledger.pay(player, 20));
        assertTrue(ledger.takeCoreShards(player, 2));
        assertFalse(ledger.takeCoreShards(player, 2));
        assertFalse(ledger.takeCoreShards(player, 1));
        String moved = ledger.export(player);

        DeepLedger other = new DeepLedger(Files.createTempDirectory("deep-ledger-b").toFile(), Logger.getLogger("test"));
        other.importData(player, moved);
        assertEquals(100, other.tallies(player));
        assertEquals(3, other.shards(player, 2));
        assertEquals(0, other.shards(player, 1));
        // what was written is read again after the copy in memory is gone
        ledger.forget(player);
        assertEquals(100, ledger.tallies(player));
        ledger.addTallies(player, -1000);
        assertEquals(0, ledger.tallies(player), "never below zero");
    }
}
