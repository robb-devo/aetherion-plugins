package de.aetherion.fishing.isle;

import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * The Angler's Log's own fish (AetherionItems/tools/gen_fish_icons.py): one 16 x 16 icon per species on
 * minecraft:turtle_scute, {@link #KNOWN} + the species' ordinal, and its ink silhouette at {@link #UNKNOWN} + ordinal
 * for a species not in the player's Log yet. Never reorder {@link Species}: the codes follow its order.
 */
final class FishIcons {

    static final int KNOWN = 8530;
    static final int UNKNOWN = 8550;

    private FishIcons() {
    }

    static ItemStack icon(Species species, boolean known, String name, List<String> lore) {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData((known ? KNOWN : UNKNOWN) + species.ordinal());
            meta.setDisplayName(name);
            List<String> clean = new ArrayList<>();
            if (lore != null) {
                for (String line : lore) {
                    if (line != null) {
                        clean.add(line);
                    }
                }
            }
            meta.setLore(clean);
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }
}
