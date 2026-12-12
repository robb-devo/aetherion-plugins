package de.aetherion.fishing;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The fish under the float: our own little models (AetherionItems/tools/fish_props.py, world props on
 * {@code minecraft:turtle_scute}) instead of player heads. The look hints at what is coming: small plain fish, a
 * dark heavy one for a rare bite, gold or pale for a legendary, silver for the herring run.
 */
public enum LureLook {
    DACE(8504, 0.55f),
    PERCH(8505, 0.62f),
    BREAM(8506, 0.6f),
    HEAVY(8507, 0.95f),
    GOLD(8508, 1.25f),
    PALE(8509, 1.15f),
    SILVER(8510, 0.5f);

    private final int model;
    private final float scale;

    LureLook(int model, float scale) {
        this.model = model;
        this.scale = scale;
    }

    public int model() {
        return model;
    }

    public float scale() {
        return scale;
    }

    public ItemStack item() {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(model);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** One of the three plain fish. */
    public static LureLook plain() {
        return switch (ThreadLocalRandom.current().nextInt(3)) {
            case 0 -> DACE;
            case 1 -> PERCH;
            default -> BREAM;
        };
    }
}
