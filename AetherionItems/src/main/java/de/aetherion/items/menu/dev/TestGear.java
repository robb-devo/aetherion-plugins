package de.aetherion.items.menu.dev;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.item.CustomItem;

import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** Test Arena prototypes and flagships: real Aetherion items, stamped {@code aetherion:test_gear} with their id. */
public final class TestGear {

    private TestGear() {
    }

    public static List<ItemStack> all() {
        CustomItem custom = AetherionItems.getInstance() == null
                ? null
                : AetherionItems.getInstance().getCustomItem();
        List<ItemStack> items = new ArrayList<>();
        if (custom == null) {
            return items;
        }
        items.add(custom.createEchoBlade());
        items.add(custom.createParityGauntlets());
        items.add(custom.createRulebreakerCharm());
        items.add(custom.createMetronomeBow());
        items.add(custom.createSoftlockPlate());
        items.add(custom.createNullstepBoots());
        items.add(custom.createBrokerContract());
        items.add(custom.createStormcallerMaul());
        items.add(custom.createMeteorMace());
        items.add(custom.createResonanceScythe());
        items.add(custom.createJudgmentStaff());
        items.add(custom.createDashDagger());
        items.add(custom.createCycloneRod());
        items.add(custom.createPrismStaff());
        items.add(custom.createCascadeShortbow());
        items.add(custom.createCataclysmRod());
        items.add(custom.createRuneSigil());
        items.add(custom.createWorldSplitter());
        items.add(custom.createVesperBell());
        items.add(custom.createDeepsongConch());
        items.add(custom.createPortalGun());
        return items;
    }

    /** Flagship showcases, shown on their own row above the regular test gear. */
    public static List<ItemStack> flagships() {
        CustomItem custom = AetherionItems.getInstance() == null
                ? null
                : AetherionItems.getInstance().getCustomItem();
        List<ItemStack> items = new ArrayList<>();
        if (custom == null) {
            return items;
        }
        items.add(custom.createTerminus());
        return items;
    }

    /** The prototype id stamped on a piece of test gear, or null. */
    public static String idOf(ItemStack gear) {
        if (gear == null || !gear.hasItemMeta()) {
            return null;
        }
        return gear.getItemMeta().getPersistentDataContainer().get(
                de.aetherion.core.AetherKeys.namespaced("aetherion", "test_gear"), PersistentDataType.STRING);
    }
}
