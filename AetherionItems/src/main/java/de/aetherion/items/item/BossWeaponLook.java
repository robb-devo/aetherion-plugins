package de.aetherion.items.item;

import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;
import java.util.Set;

/**
 * How a boss weapon (and the grappling hook) looks in the hand. A weapon with a model of its own (BossEngine/tools/bossforge/weapons.py
 * builds them: what a Borderlands or Exile boss drops looks like what it fought with) shows that model and no
 * enchantment shimmer over it; the others keep the vanilla item with the shimmer.
 *
 * <p>Runs when an item is made and again whenever one is polished (ItemManager), so a weapon that was dropped
 * before its model existed gets it the next time it is touched.
 */
public final class BossWeaponLook {

    /**
     * Item id to its CustomModelData. The same numbers are in weapons.py (WEAPONS) and, through it, in
     * gui_icons.json; they stay below 9100 (the model that shows nothing, which hidden bosses hold).
     */
    private static final Map<String, Integer> MODELS = Map.ofEntries(
            Map.entry("bridged_axe", 9001),
            Map.entry("warped_blade", 9002),
            Map.entry("skuldugery_shortbow", 9003),
            Map.entry("gravwell_cleaver", 9004),
            Map.entry("parity_gauntlets", 9005),
            Map.entry("judgment_staff", 9006),
            // Vex's hook is no boss weapon, but it is modelled the same way (props.py, "hook/item" on the rod)
            Map.entry("grappling_hook", 9007),
            // the Exile's ten (bossforge/exile_weapons.py): what its bosses drop
            Map.entry("meteor_mace", 9008),
            Map.entry("stormcaller_maul", 9009),
            Map.entry("seraphine_needle", 9010),
            Map.entry("vesper_bell", 9011),
            Map.entry("helios_solstice", 9012),
            Map.entry("cataclysm_rod", 9013),
            Map.entry("cyclone_rod", 9014),
            Map.entry("echo_blade", 9015),
            Map.entry("worldbite", 9016),
            Map.entry("world_splitter", 9017)
    );

    private static final Set<String> GLOWING_IDS = Set.of(
            "aetherblade",
            "aetherion_void_stick",
            "ashen_katana",
            "staff_of_technical_difficulties",
            "void_vacuum_charm",
            "thermal_core",
            "pickaxe_core_of_the_burrower",
            "insolvent_ledger"
    );

    private BossWeaponLook() {
    }

    /** The CustomModelData of a boss weapon's own model, or 0 when it has none. */
    public static int model(String itemId) {
        return itemId == null ? 0 : MODELS.getOrDefault(itemId.toLowerCase(), 0);
    }

    public static void apply(ItemMeta meta, String itemId) {
        if (meta == null || itemId == null || itemId.isBlank()) {
            return;
        }
        String id = itemId.toLowerCase();
        Integer model = MODELS.get(id);
        if (model != null) {
            meta.setCustomModelData(model);
            // a painted model under the enchantment shimmer looks like a cheap sticker
            meta.setEnchantmentGlintOverride(false);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            return;
        }
        if (!GLOWING_IDS.contains(id)) {
            return;
        }
        meta.setEnchantmentGlintOverride(true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
    }
}
