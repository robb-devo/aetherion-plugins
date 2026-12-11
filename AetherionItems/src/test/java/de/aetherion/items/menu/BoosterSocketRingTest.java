package de.aetherion.items.menu;

import de.aetherion.items.model.ItemProfile;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The anvil's rings: one colour per kind of piece, each ring glyph tinted in slot order, the plate left white. */
class BoosterSocketRingTest {

    private static char tint(String id) {
        return BoosterSocketMenu.tintFor(null, id, ItemProfile.fromItemId(id));
    }

    @Test
    void kinds() {
        for (String id : List.of("combat_helmet", "combat_chestplate_3", "mining_leggings_2", "farming_boots",
                "hollow_sun_boots", "helios_crown", "fishing_helmet_4", "ironhide_chestplate")) {
            assertEquals(BoosterSocketMenu.TINT_ARMOUR, tint(id), id);
        }
        for (String id : List.of("mining_pickaxe_3", "beginner_pickaxe", "farming_hoe_2", "foraging_axe", "fishing_rod_2",
                "vein_siphon")) {
            assertEquals(BoosterSocketMenu.TINT_TOOL, tint(id), id);
        }
        for (String id : List.of("combat_sword_3", "simple_sword", "bridged_axe", "skuldugery_shortbow", "venom_dagger",
                "helios_solstice")) {
            assertEquals(BoosterSocketMenu.TINT_WEAPON, tint(id), id);
        }
    }

    @Test
    void ringsTintedInOrderPlateStaysWhite() {
        String title = "§fABCPLATE";
        String out = BoosterSocketMenu.tint(title, List.of('b', 'f', 'c'));
        assertEquals("§fA§b§fBC§c§fPLATE", out);
    }
}
