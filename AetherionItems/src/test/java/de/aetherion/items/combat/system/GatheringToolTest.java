package de.aetherion.items.combat.system;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.items.model.ItemProfile;

import org.junit.jupiter.api.Test;

/** Dodge, roll and parry need a weapon; a felling axe is a tool (Robb 2026-12-13: "dodgen mit ner Holzfäller-Axt"). */
class GatheringToolTest {

    @Test
    void fellingAxesAndOtherToolsAreTools() {
        assertTrue(CombatSystem.gatheringTool(ItemProfile.fromItemId("simple_axe")));
        assertTrue(CombatSystem.gatheringTool(ItemProfile.fromItemId("foraging_axe_3")));
        assertTrue(CombatSystem.gatheringTool(ItemProfile.fromItemId("compacted_timber_axe")));
        assertTrue(CombatSystem.gatheringTool(ItemProfile.fromItemId("canopy_cleaver")));
        assertTrue(CombatSystem.gatheringTool(ItemProfile.fromItemId("mining_pickaxe")));
    }

    @Test
    void axesMadeToFightStayWeapons() {
        assertFalse(CombatSystem.gatheringTool(ItemProfile.fromItemId("bridged_axe")));
        assertFalse(CombatSystem.gatheringTool(ItemProfile.fromItemId("ashen_cleaver")));
        assertFalse(CombatSystem.gatheringTool(ItemProfile.fromItemId("rotten_cleaver")));
        assertFalse(CombatSystem.gatheringTool(ItemProfile.fromItemId("god_axe")));
        assertFalse(CombatSystem.gatheringTool(ItemProfile.fromItemId("some_unknown_weapon")));
        assertFalse(CombatSystem.gatheringTool(null));
    }
}
