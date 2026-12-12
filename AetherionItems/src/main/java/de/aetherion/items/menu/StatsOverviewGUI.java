package de.aetherion.items.menu;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BookPage;
import de.aetherion.core.api.InventoryVeil;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.JournalPage.Ink;
import de.aetherion.core.api.JournalText;
import de.aetherion.items.item.ItemLore;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.ItemCapability;

import de.aetherion.items.util.GuiIcons;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Character › Stats: a ledger over the whole window (2026-12-12, after Robb's live test: the values under the old
 * seals ran into each other, the spine ran under a seal, the vanilla items did not say which stat they were). Two
 * columns of seven stats, fighting on the left, gathering on the right; each stat is the pack's own ink pictogram
 * (drawn into the sheet, gen_journal_art.py {@code stats_sheet}), its name and under it its value, short: whole
 * numbers where the decimals say nothing. Zero values are written faded. The player's inventory rows are hidden
 * while the page is open ({@link InventoryVeil}); Back is the bottom-left slot of the window.
 *
 * <p>With {@code journal.enabled: false} the old Manager overlay with its seals comes back unchanged.
 */
public class StatsOverviewGUI {

    public static final String TITLE = "§8Aetherion Stats";
    /** Back: the window's bottom-left slot (the hotbar's first), as a raw slot of the six-row view. */
    public static final int BACK_SLOT = 81;
    /** Back on the old overlay ({@code journal.enabled: false}). */
    public static final int OLD_BACK_SLOT = de.aetherion.items.util.ManagerNav.SLOT;

    // gen_journal_art.py STATS_*: change both together
    private static final int SHEET = 0xE660;
    private static final int[] COLUMN_X = {-3, 95};
    private static final int[] COLUMN_MAX = {77, 68};
    private static final int TEXT_DX = 15;
    private static final int HEAD_TOP = 23;
    private static final int FIRST_TOP = 36;
    private static final int PITCH = 23;
    private static final int VALUE_DY = 10;
    private static final int FOOT_TOP = 201;
    private static final int FOOT_X = 28;
    private static final int PER_COLUMN = 7;

    /** {@code slot}/{@code icon}: the stat's tile on the old overlay. */
    record Stat(int slot, Material icon, String colour, String en, String de, ItemCapability capability,
                boolean percent) {
    }

    /**
     * Top to bottom, the left column (fighting) then the right (gathering, pets, fishing): the order of the
     * pictograms in the sheet (gen_journal_art.py STATS_ORDER).
     */
    static final List<Stat> STATS = List.of(
            new Stat(0, Material.GLISTERING_MELON_SLICE, "§c", "Health", "Leben", ItemCapability.HEALTH, false),
            new Stat(2, Material.SHIELD, "§b", "Defense", "Abwehr", ItemCapability.DEFENSE, false),
            new Stat(4, Material.DIAMOND_SWORD, "§c", "Damage", "Schaden", ItemCapability.DAMAGE, false),
            new Stat(6, Material.GHAST_TEAR, "§f", "Crit Chance", "Krit-Chance", ItemCapability.CRIT_CHANCE, true),
            new Stat(8, Material.BLAZE_POWDER, "§6", "Crit Damage", "Krit-Schaden", ItemCapability.CRIT_DAMAGE, true),
            new Stat(18, Material.SUGAR, "§e", "Speed", "Tempo", ItemCapability.SPEED, true),
            new Stat(20, Material.REDSTONE, "§c", "Attack Spread", "Kampfstreuung", ItemCapability.ATTACK_SPREAD, false),
            new Stat(22, Material.IRON_PICKAXE, "§7", "Mining Power", "Abbaukraft", ItemCapability.MINING_POWER, false),
            new Stat(24, Material.RABBIT_FOOT, "§e", "Fortune", "Glück", ItemCapability.FORTUNE, false),
            new Stat(26, Material.EMERALD, "§a", "Spread", "Streuung", ItemCapability.SPREAD, false),
            new Stat(38, Material.GOLDEN_HOE, "§6", "Harvest", "Ernte", ItemCapability.HARVEST_SPREAD, false),
            new Stat(40, Material.LEAD, "§6", "Catch Rate", "Fangrate", ItemCapability.PET_CATCH_RATE, true),
            new Stat(42, Material.FISHING_ROD, "§b", "Fish Speed", "Angeltempo", ItemCapability.FISHING_SPEED, false),
            new Stat(44, Material.COD, "§3", "Fish Catch", "Fang", ItemCapability.FISHING_CATCH, false)
    );

    static String heading(int column, boolean german) {
        return column == 0 ? (german ? "Kampf" : "Fighting") : (german ? "Sammeln" : "Gathering");
    }

    static String foot(boolean german) {
        return german ? "Ausrüstung, Pet und Skills." : "Gear, pet and skills, added up.";
    }

    /** The widest a name or value may be in {@code column} (0 left, 1 right), in pixels. */
    static int room(int column) {
        return COLUMN_MAX[column];
    }

    /**
     * A value as the page writes it: whole from ten on (37.12 % reads 37 %), one decimal under it where there is
     * one, thousands apart ("1,240"; "1.240" for a German reader).
     */
    static String amount(double value, boolean percent, boolean german) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            value = 0;
        }
        double abs = Math.abs(value);
        String text;
        if (abs >= 10 || Math.abs(abs - Math.rint(abs)) < 0.05) {
            text = String.format(german ? Locale.GERMANY : Locale.US, "%,d", Math.round(value));
        } else {
            text = String.format(german ? Locale.GERMANY : Locale.US, "%.1f", value);
        }
        return text + (percent ? "%" : "");
    }

    /** The page's title for these values, one per {@link #STATS}. */
    static Component title(double[] values, boolean german) {
        JournalPage.Sheet sheet = JournalPage.sheet(JournalPage.Chapter.CHARACTER, SHEET, "Stats");
        for (int column = 0; column < 2; column++) {
            sheet.write(COLUMN_X[column], HEAD_TOP, heading(column, german), Ink.AMBER);
        }
        for (int i = 0; i < STATS.size(); i++) {
            Stat stat = STATS.get(i);
            int x = COLUMN_X[i / PER_COLUMN] + TEXT_DX;
            int top = FIRST_TOP + PITCH * (i % PER_COLUMN);
            boolean zero = Math.abs(values[i]) < 0.005;
            sheet.write(x, top, german ? stat.de() : stat.en(), Ink.FADED);
            sheet.write(x, top + VALUE_DY, amount(values[i], stat.percent(), german), zero ? Ink.FADED : Ink.INK);
        }
        sheet.write(FOOT_X, FOOT_TOP, foot(german), Ink.FADED);
        return sheet.title();
    }

    private final ActiveEquipmentStats equipmentStats;

    public StatsOverviewGUI(ItemManager itemManager) {
        this.equipmentStats = new ActiveEquipmentStats(itemManager);
    }

    public void open(Player player) {
        if (!JournalText.enabled()) {
            openOld(player);
            return;
        }
        boolean german = AetherServices.german(player);
        double[] values = new double[STATS.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = equipmentStats.getStat(player, STATS.get(i).capability());
        }
        Inventory inventory = Bukkit.createInventory(new Holder(), 54, title(values, german));
        ItemStack spacer = GuiIcons.spacer();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, spacer.clone());
        }
        ItemStack[] lower = new ItemStack[InventoryVeil.LOWER_SLOTS];
        for (int slot = 0; slot < lower.length; slot++) {
            lower[slot] = spacer.clone();
        }
        lower[BACK_SLOT - InventoryVeil.LOWER_FROM] =
                de.aetherion.items.util.ManagerNav.button(JournalPage.Chapter.CHARACTER);
        InventoryVeil.open(player, inventory, lower);
    }

    /** The Manager's overlay: a sealed tile per stat, its value under it. */
    private void openOld(Player player) {
        boolean german = AetherServices.german(player);
        List<BookPage.Caption> captions = new ArrayList<>();
        ItemStack[] contents = new ItemStack[54];
        ItemStack spacer = GuiIcons.spacer();
        for (int slot = 0; slot < contents.length; slot++) {
            contents[slot] = spacer.clone();
        }
        for (Stat stat : STATS) {
            double value = equipmentStats.getStat(player, stat.capability());
            String amount = ItemLore.formatStat(value) + (stat.percent() ? "%" : "");
            contents[stat.slot()] = de.aetherion.items.util.GuiItems.named(stat.icon(),
                    stat.colour() + (german ? stat.de() : stat.en()) + " §f" + amount,
                    german ? "§7Ausrüstung, Pet und Skills zusammen." : "§7Gear, pet and skills, added up.");
            captions.add(new BookPage.Caption(stat.slot(), amount,
                    Math.abs(value) < 0.005 ? BookPage.State.LOCKED : BookPage.State.OPEN));
        }
        contents[OLD_BACK_SLOT] = de.aetherion.items.util.ManagerNav.button(JournalPage.Chapter.CHARACTER);
        Inventory inventory = Bukkit.createInventory(new Holder(), 54,
                de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.STATS, captions));
        inventory.setContents(contents);
        player.openInventory(inventory);
    }

    public static final class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
