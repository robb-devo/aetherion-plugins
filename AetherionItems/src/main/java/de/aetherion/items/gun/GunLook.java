package de.aetherion.items.gun;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.manager.ItemManager;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * How the Lullbreaker looks and swings in the hand. The gun is one item whose model number changes with what the
 * player does with it: at the hip, at the eye, open for the reload (BossEngine/tools/bossforge/gun.py builds the
 * four models and has the same numbers; GunModelTest holds the two together).
 *
 * <p>A changed number on the held item makes the game lower the item and raise it again, which is the raise to the
 * eye and the drop for the reload. Nothing else of the item may change while it is held (no counter in its data):
 * every change plays that dip.
 *
 * <p>The item also carries its own attack speed. The game lowers a held item for as long as its swing recharges
 * and draws the recharge under the crosshair: at the hip that is the pump between two shots; at the eye the speed
 * is so high that the gun never leaves the eye, and the sights show the bolt instead.
 */
public final class GunLook {

    public static final String ID = "lullbreaker";
    public static final Material MATERIAL = Material.ECHO_SHARD;
    /** One spent casing, on the same material (thrown out as an item display). */
    public static final int SHELL = 9021;
    /** The hidden Haste that takes the sword swing off the arm: amplifier 4 shortens a swing to a single tick. */
    static final int HASTE_AMPLIFIER = 4;

    public enum Variant {
        HIP(9018), AIM(9019), OPEN(9020);

        public final int model;

        Variant(int model) {
            this.model = model;
        }
    }

    private GunLook() {
    }

    private static NamespacedKey tempoKey() {
        return ItemKeys.key("gun_tempo");
    }

    /** True for a Lullbreaker (any of its looks). */
    public static boolean isGun(ItemManager items, ItemStack stack) {
        return stack != null && stack.getType() == MATERIAL && items != null && ID.equalsIgnoreCase(items.getItemId(stack));
    }

    /** True for the gun's id (the combat system leaves it alone: it has no melee swing). */
    public static boolean isGun(String itemId) {
        return ID.equalsIgnoreCase(itemId);
    }

    /**
     * The attack-speed modifier of a look: what must be added to the bare hand's 4 swings a second so that the swing
     * recharges in the pump's time at the hip and at once otherwise. The hidden Haste makes every swing half again
     * as fast, so the number allows for it.
     */
    public static double attackSpeed(Variant variant, GunConfig config) {
        double wanted = variant == Variant.HIP ? 20.0 / config.scatterCooldown : 40.0;
        double haste = config.hideSwing ? 1.0 + 0.1 * (HASTE_AMPLIFIER + 1) : 1.0;
        return wanted / haste - 4.0;
    }

    /** Writes a look into an item's data: its model and its attack speed. */
    public static void dress(ItemMeta meta, Variant variant, GunConfig config) {
        meta.setCustomModelData(variant.model);
        meta.removeAttributeModifier(Attribute.GENERIC_ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.GENERIC_ATTACK_SPEED, new AttributeModifier(tempoKey(),
                attackSpeed(variant, config), AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
    }

    /** The look an item shows now, or null when its number is none of the gun's. */
    public static Variant of(ItemStack stack) {
        ItemMeta meta = stack == null ? null : stack.getItemMeta();
        if (meta == null || !meta.hasCustomModelData()) {
            return null;
        }
        int model = meta.getCustomModelData();
        for (Variant variant : Variant.values()) {
            if (variant.model == model) {
                return variant;
            }
        }
        return null;
    }

    /** Gives a held gun another look; false when it already has it. */
    public static boolean apply(ItemStack stack, Variant variant, GunConfig config) {
        if (stack == null || of(stack) == variant) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        dress(meta, variant, config);
        stack.setItemMeta(meta);
        return true;
    }
}
