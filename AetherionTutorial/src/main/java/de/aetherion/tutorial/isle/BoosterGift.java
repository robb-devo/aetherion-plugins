package de.aetherion.tutorial.isle;

import de.aetherion.core.api.ChromePage;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.Txt;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Ansel's shelf: all twelve kinds of booster, each with a line on what it does, what it is pressed from and which
 * piece of the newcomer's gear would take it. It is there to look at. The newcomer's own first booster is the one
 * they press themselves at Ansel's workbench (nine oak logs: Robb, 2026-12-01, "evt stellt man auf mmo-t sogar
 * seinen ersten booster her, damit man das besser checkt"); this page answers "and what else is there?".
 *
 * <p>(Until 2026-12-01 this page handed out one booster of the newcomer's choice.)
 */
final class BoosterGift implements Listener {

    /** Twelve kinds in three rows of four about the middle column: the core four on top, the eight specials below. */
    private static final int[] SLOTS = {11, 12, 14, 15, 20, 21, 23, 24, 29, 30, 32, 33};

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final TutorialPlugin plugin;
    private final Isle isle;

    BoosterGift(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
    }

    /** Opens the shelf. False when there is nothing to show (no Items on this server). */
    boolean open(Player player) {
        List<ItemStack> boosters = all();
        if (boosters.isEmpty()) {
            return false;
        }
        Holder holder = new Holder();
        Inventory inventory = Bukkit.createInventory(holder, 45, Component.text(
                Txt.t(player, "Ansel's boosters", "Ansels Booster")));
        holder.inventory = inventory;
        de.aetherion.items.model.BoosterType[] types = de.aetherion.items.model.BoosterType.values();
        for (int i = 0; i < types.length && i < SLOTS.length && i < boosters.size(); i++) {
            List<String> fits = fits(player, types[i]);
            ItemStack shown = boosters.get(i).clone();
            ItemMeta meta = shown.getItemMeta();
            if (meta != null) {
                List<Component> lore = new ArrayList<>();
                lore.add(Txt.legacy(what(player, types[i])));
                lore.add(Component.empty());
                lore.add(Txt.legacy(Txt.t(player, "§7Pressed from: §fnine ", "§7Gepresst aus: §fneun ") + from(player, types[i])));
                if (fits.isEmpty()) {
                    lore.add(Txt.legacy(Txt.t(player, "§8Nothing you carry takes this one yet.",
                            "§8Noch passt er in nichts, was du dabeihast.")));
                } else {
                    lore.add(Txt.legacy(Txt.t(player, "§7Fits: §f", "§7Passt in: §f") + String.join("§7, §f", fits)));
                }
                lore.add(Component.empty());
                lore.add(Txt.legacy(Txt.t(player, "§8Any workbench presses it: all nine fields.",
                        "§8Jede Werkbank presst ihn: alle neun Felder.")));
                meta.lore(lore);
                shown.setItemMeta(meta);
            }
            inventory.setItem(SLOTS[i], shown);
        }
        try {
            ChromePage.open(player, inventory, ChromePage.Theme.FORGE);
        } catch (LinkageError | RuntimeException ex) {
            player.openInventory(inventory);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.35f, 1.6f);
        return true;
    }

    /** The short way (a returning player) and staff jumps: one plain booster. */
    void give(Player player) {
        List<ItemStack> boosters = all();
        if (!boosters.isEmpty()) {
            deliver(player, boosters.get(Math.min(1, boosters.size() - 1)));
        }
    }

    private static void deliver(Player player, ItemStack booster) {
        try {
            de.aetherion.items.storage.BoosterDelivery.giveQuestReward(player, booster);
        } catch (LinkageError | RuntimeException ex) {
            player.getInventory().addItem(booster).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
    }

    /** The names of the gear this player carries (or wears) that takes a booster of this kind. */
    private static List<String> fits(Player player, de.aetherion.items.model.BoosterType type) {
        Set<String> names = new LinkedHashSet<>();
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            de.aetherion.items.manager.ItemManager manager = items == null ? null : items.getItemManager();
            if (manager == null) {
                return new ArrayList<>();
            }
            for (ItemStack stack : player.getInventory().getContents()) {
                if (stack == null || stack.getType().isAir() || !manager.isAetherionItem(stack)
                        || manager.getBoosterType(stack) != null) {
                    continue;
                }
                de.aetherion.items.model.ItemProfile profile = manager.getProfile(stack);
                if (profile == null) {
                    continue;
                }
                boolean takes = type.isCore() ? profile.allowsCoreBoosters() : profile.allowsSpecialBooster(type);
                if (!takes) {
                    continue;
                }
                names.add(name(stack));
                if (names.size() >= 3) {
                    break;
                }
            }
        } catch (LinkageError | RuntimeException ex) {
            return new ArrayList<>();
        }
        return new ArrayList<>(names);
    }

    private static String name(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta != null && meta.hasDisplayName() && meta.displayName() != null) {
            return LegacyComponentSerializer.legacySection().serialize(meta.displayName()).replaceAll("§.", "").trim();
        }
        String raw = stack.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    /** One line on what each kind does, in words a newcomer knows. */
    private static String what(Player player, de.aetherion.items.model.BoosterType type) {
        return switch (type) {
            case COAL, IRON, GOLD, DIAMOND -> Txt.t(player,
                    "§fMore of what the piece does §7(Damage on a sword, Defense on armour, Mining Power on a pickaxe). "
                            + "§8Coal < Iron < Gold < Diamond.",
                    "§fMehr von dem, was das Teil kann §7(Schaden am Schwert, Verteidigung an Rüstung, Mining Power an der "
                            + "Spitzhacke). §8Kohle < Eisen < Gold < Diamant.");
            case EMERALD -> Txt.t(player, "§fSpread: §7mining or chopping also breaks the blocks next to it.",
                    "§fSpread: §7Abbauen oder Hacken bricht auch die Blöcke daneben.");
            case REDSTONE -> Txt.t(player, "§fSweep: §7your hits reach more enemies at once.",
                    "§fSweep: §7deine Schläge treffen mehrere Gegner auf einmal.");
            case LAPIS -> Txt.t(player, "§f+Health §7on whatever you put it in.", "§f+Leben §7auf dem Teil, in das du ihn steckst.");
            case GLOWSTONE -> Txt.t(player, "§f+Speed §7(boots and gear).", "§f+Tempo §7(Stiefel und Ausrüstung).");
            case WHEAT -> Txt.t(player, "§fPet catching: §7wild pets are easier to catch.",
                    "§fPets fangen: §7wilde Pets lassen sich leichter fangen.");
            case CARROT -> Txt.t(player, "§fHarvest: §7a swing on a field takes more ripe crops.",
                    "§fErnte: §7ein Schlag aufs Feld erntet mehr reife Pflanzen.");
            case OAK -> Txt.t(player, "§fCrit Damage: §7critical hits hit harder.", "§fKrit-Schaden: §7kritische Treffer treffen härter.");
            case BIRCH -> Txt.t(player, "§fCrit Chance: §7more of your hits are critical.", "§fKrit-Chance: §7mehr Treffer werden kritisch.");
        };
    }

    /** What nine of make this kind (the plural, as it follows "nine"). */
    private static String from(Player player, de.aetherion.items.model.BoosterType type) {
        return switch (type) {
            case COAL -> Txt.t(player, "blocks of coal", "Kohleblöcken");
            case IRON -> Txt.t(player, "blocks of iron", "Eisenblöcken");
            case GOLD -> Txt.t(player, "blocks of gold", "Goldblöcken");
            case DIAMOND -> Txt.t(player, "blocks of diamond", "Diamantblöcken");
            case EMERALD -> Txt.t(player, "blocks of emerald", "Smaragdblöcken");
            case REDSTONE -> Txt.t(player, "blocks of redstone", "Redstoneblöcken");
            case LAPIS -> Txt.t(player, "blocks of lapis", "Lapisblöcken");
            case GLOWSTONE -> Txt.t(player, "glowstone", "Glowstone");
            case WHEAT -> Txt.t(player, "hay bales", "Heuballen");
            case CARROT -> Txt.t(player, "carrots (see the Recipe Book)", "Karotten (siehe Rezeptbuch)");
            case OAK -> Txt.t(player, "oak logs", "Eichenstämmen");
            case BIRCH -> Txt.t(player, "birch logs", "Birkenstämmen");
        };
    }

    private static List<ItemStack> all() {
        List<ItemStack> out = new ArrayList<>();
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            if (items == null || items.getCustomItem() == null) {
                return out;
            }
            for (de.aetherion.items.model.BoosterType type : de.aetherion.items.model.BoosterType.values()) {
                ItemStack booster = items.getCustomItem().booster(type);
                if (booster != null) {
                    ItemStack one = booster.clone();
                    one.setAmount(1);
                    out.add(one);
                }
            }
        } catch (LinkageError ex) {
            return new ArrayList<>();
        }
        return out;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Holder)) {
            return;
        }
        // a shelf to look at: nothing leaves it
        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player player && event.getClickedInventory() == event.getView().getTopInventory()
                && event.getCurrentItem() != null && !event.getCurrentItem().getType().isAir()) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.3f, 1.3f);
            Txt.actionBar(player, Txt.t(player, "§7You press boosters yourself: nine of the material at any workbench.",
                    "§7Booster presst du selbst: neun Stück vom Material an jeder Werkbank."));
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Holder) {
            event.setCancelled(true);
        }
    }
}
