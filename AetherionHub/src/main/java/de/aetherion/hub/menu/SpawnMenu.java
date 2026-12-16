package de.aetherion.hub.menu;

import de.aetherion.hub.model.HubSpawn;
import de.aetherion.hub.service.HubService;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class SpawnMenu {

    public static final String TITLE = "§8Aetherion Spawns";
    /** Same slot as every Manager page's Back (ManagerNav.SLOT). */
    public static final int BACK_SLOT = 45;
    public static final int INFO_SLOT = 49;
    private static final int MENU_SIZE = 54;

    /**
     * 2026-12-04 (Robb: "foto nr 4 der teleport sektion im journal. das sieht, absolut unübersichtlich aus. bitte mal
     * wirklich clean machen"): a list like the journal's own pages, one place per line, its icon in column 0 or 5 and
     * its name beside it. The left page is Origin's mainland, the right page the town, the arena and the islands.
     * The old Manager page (journal off) keeps the captions under the same icons.
     */
    private static int displaySlot(HubSpawn spawn) {
        return switch (spawn.id()) {
            case "harbour" -> 0;
            case "timber_yard" -> 9;
            case "mines" -> 18;
            case "farm" -> 27;
            case "borderlands" -> 36;
            case "capital" -> 5;
            case "colosseum" -> 14;
            case "forage_isle" -> 23;
            case "farm_isle" -> 32;
            case "eldervale" -> 41;
            default -> -1;
        };
    }

    /** The chat command that goes straight there (plugin.yml), or null. */
    public static String command(String id) {
        return switch (id == null ? "" : id) {
            case "harbour" -> "/harbour";
            case "timber_yard" -> "/timberyard";
            case "mines" -> "/mines";
            case "farm" -> "/farm";
            case "capital" -> "/capital";
            case "forage_isle" -> "/forage";
            case "farm_isle" -> "/farmisle";
            case "colosseum" -> "/colosseum";
            case "eldervale" -> "/mining";
            case "fishing_eldervale" -> "/fishing";
            case "borderlands" -> "/borderlands";
            default -> null;
        };
    }

    /** The name on the list line: short enough for half a page (the full name is in the icon's tooltip). */
    private static String lineName(HubSpawn spawn, boolean german) {
        return switch (spawn.id()) {
            case "harbour" -> german ? "Hafen" : "Harbour";
            case "forage_isle" -> "Foraging";
            case "farm_isle" -> "Farming";
            case "eldervale" -> german ? "Mining" : "Mining Isle";
            default -> caption(spawn, german);
        };
    }

    private static String caption(HubSpawn spawn, boolean german) {
        return switch (spawn.id()) {
            // Place names follow the place table (GRUNDLAGEN §4): proper names stay, generic words are translated.
            case "harbour" -> "Anker Harbour";
            case "timber_yard" -> german ? "Sägewerk" : "Timber Yard";
            case "mines" -> "Southridge";
            case "farm" -> "Clucksworth";
            case "capital" -> "Lullvane";
            case "forage_isle" -> german ? "Foraging-Insel" : "Foraging Isle";
            case "farm_isle" -> german ? "Farming-Insel" : "Farming Isle";
            case "colosseum" -> german ? "Kolosseum" : "Colosseum";
            case "eldervale" -> german ? "Mining-Insel" : "Mining Isle";
            case "fishing_eldervale" -> german ? "Fishing-Insel" : "Fishing Isle";
            case "borderlands" -> "Borderlands";
            default -> spawn.displayName();
        };
    }

    private final HubService hub;

    public SpawnMenu(HubService hub) {
        this.hub = hub;
    }

    /** Marks of the Teleports page: a small seal under each place's icon, Back and the info on the bottom row. */
    private static final String LAYOUT = "B....B... B....B... B....B... B....B... B....B... B...S....";

    /** A page of the Aether Journal (Atlas › Teleports) while the journal is on, else the old Manager page. */
    private static net.kyori.adventure.text.Component title(List<de.aetherion.core.api.BookPage.Caption> captions,
                                                             List<de.aetherion.core.api.BookPage.Caption> lines,
                                                             int selectedSlot) {
        if (!de.aetherion.core.api.JournalText.enabled()) {
            return de.aetherion.core.api.BookPage.title('', captions);
        }
        de.aetherion.core.api.JournalPage.Leaf leaf = de.aetherion.core.api.JournalPage.leaf(
                        de.aetherion.core.api.JournalPage.Chapter.ATLAS, MENU_SIZE / 9, "Atlas · Teleports")
                .layout(LAYOUT)
                .pick(selectedSlot);
        for (de.aetherion.core.api.BookPage.Caption line : lines) {
            de.aetherion.core.api.JournalPage.Ink ink = switch (line.state()) {
                case LOCKED -> de.aetherion.core.api.JournalPage.Ink.FADED;
                case NEXT -> de.aetherion.core.api.JournalPage.Ink.AMBER;
                default -> de.aetherion.core.api.JournalPage.Ink.INK;
            };
            leaf.line(line.slot() / 9, line.slot() % 9 >= 5, line.text(), ink);
        }
        return leaf.title();
    }

    public void open(Player player) {
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        Inventory inventory = Bukkit.createInventory(new Holder(), MENU_SIZE);
        inventory.setItem(INFO_SLOT, item(
                Material.COMPASS,
                german ? "§6Deine Spawns" : "§6Your Spawns",
                german
                        ? List.of("§7Orte schaltest du beim Erkunden frei.", "§8Blass = gesperrt, Gold = dein /spawn.", "",
                                "§eKlick §7→ sofort hin", "§eShift-Klick §7→ als /spawn setzen", "",
                                "§7Schneller: §f/spawn§7, §f/mining§7, §f/capital")
                        : List.of("§7Places unlock as you explore.", "§8Faded = locked, gold = your /spawn.", "",
                                "§eClick §7→ go there now", "§eShift-click §7→ set as /spawn", "",
                                "§7Quicker: §f/spawn§7, §f/mining§7, §f/capital")
        ));
        List<de.aetherion.core.api.BookPage.Caption> captions = new ArrayList<>();
        List<de.aetherion.core.api.BookPage.Caption> lines = new ArrayList<>();
        HubSpawn selected = hub.selected(player);
        int selectedSlot = -1;

        for (HubSpawn spawn : hub.spawns()) {
            if (!HubService.isOriginSpawn(spawn.id())) {
                continue;
            }
            int slot = displaySlot(spawn);
            if (slot < 0 || slot >= inventory.getSize() || slot == INFO_SLOT || slot == BACK_SLOT) {
                continue;
            }
            inventory.setItem(slot, spawnItem(player, spawn, selected));
            de.aetherion.core.api.BookPage.State state = !hub.isUnlocked(player, spawn.id())
                    ? de.aetherion.core.api.BookPage.State.LOCKED
                    : selected != null && selected.id().equals(spawn.id())
                    ? de.aetherion.core.api.BookPage.State.NEXT
                    : de.aetherion.core.api.BookPage.State.OPEN;
            captions.add(new de.aetherion.core.api.BookPage.Caption(slot, caption(spawn, german), state));
            lines.add(new de.aetherion.core.api.BookPage.Caption(slot, lineName(spawn, german), state));
            if (selected != null && selected.id().equals(spawn.id())) {
                selectedSlot = slot;
            }
        }
        // The round back hook on its seal, like every other Manager page (pack icon, gen_gui_icons.py).
        inventory.setItem(BACK_SLOT, de.aetherion.core.api.ChromePage.icon(item(Material.ARROW,
                german ? "§eZurück" : "§eBack",
                List.of(de.aetherion.core.api.JournalText.t(german ? "§7Zum Aetherion Manager." : "§7Return to the Aetherion Manager."))),
                de.aetherion.core.api.ChromePage.BACK));
        Inventory page = Bukkit.createInventory(new Holder(), MENU_SIZE, title(captions, lines, selectedSlot));
        page.setContents(inventory.getContents());
        player.openInventory(page);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
    }

    /**
     * 2026-12-09 (Ben's run, Robb's list: left-click set the spawn and right-click travelled, so a plain click never
     * took anybody anywhere): a click goes there, a shift-click makes it the /spawn.
     */
    public void handleClick(Player player, int slot, boolean shiftClick) {
        if (slot == BACK_SLOT) {
            openManager(player);
            return;
        }

        HubSpawn clicked = null;
        for (HubSpawn spawn : hub.spawns()) {
            if (!HubService.isOriginSpawn(spawn.id())) {
                continue;
            }
            if (displaySlot(spawn) == slot) {
                clicked = spawn;
                break;
            }
        }

        if (clicked == null) {
            return;
        }

        boolean german = de.aetherion.core.api.AetherServices.german(player);
        if (!hub.isUnlocked(player, clicked.id())) {
            HubService.note(player, HubService.placeName(clicked, german), german ? "Noch nicht entdeckt" : "Not discovered yet");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 1f);
            return;
        }

        if (!shiftClick) {
            player.closeInventory();
            hub.teleport(player, clicked);
            return;
        }

        if (hub.select(player, clicked.id())) {
            HubService.note(player, HubService.placeName(clicked, german), german ? "Ist jetzt dein /spawn" : "Is your /spawn now");
            player.playSound(player.getLocation(), Sound.UI_TOAST_IN, 1f, 1.4f);
            open(player);
        }
    }

    /** A place's line in the player's language (the live config holds the English one). */
    private static String description(HubSpawn spawn, boolean german) {
        if (!german) {
            return spawn.description();
        }
        return switch (spawn.id()) {
            case "harbour" -> "Anker Harbour: der Markt und die Docks.";
            case "timber_yard" -> "Das Sägewerk im Eastwood.";
            case "mines" -> "Der Grubenhof unter dem Förderturm, gleich bei der Shabby Mine.";
            case "capital" -> "Die Hauptstadt: Miss Ledger, der Markt und der Weg weiter.";
            case "forage_isle" -> "Wald zum Holzfällen, der Holzfäller wartet.";
            case "farm" -> "Felder und Clucksworth.";
            case "borderlands" -> "Hinter Vex' Tor: raues Land.";
            case "colosseum" -> "Der Ring des Proctors: Bosse und Krypta.";
            case "eldervale" -> "Steinbrüche, Schächte und die Lullveins.";
            case "fishing_eldervale" -> "Die Seeinsel: Schwärme und das Anglerbuch.";
            default -> spawn.description();
        };
    }

    private ItemStack spawnItem(Player player, HubSpawn spawn, HubSpawn selected) {
        boolean unlocked = hub.isUnlocked(player, spawn.id());
        boolean isSelected = selected != null && selected.id().equals(spawn.id());

        List<String> lore = new ArrayList<>();
        String about = description(spawn, de.aetherion.core.api.AetherServices.german(player));
        if (about != null && !about.isBlank()) {
            lore.add("§7" + about);
            lore.add("");
        }

        boolean german = de.aetherion.core.api.AetherServices.german(player);
        String name = HubService.placeName(spawn, german);
        if (!unlocked) {
            lore.add(german ? "§cGesperrt" : "§cLocked");
            if ("farm".equalsIgnoreCase(spawn.id()) || "capital".equalsIgnoreCase(spawn.id())
                    || "borderlands".equalsIgnoreCase(spawn.id()) || "timber_yard".equalsIgnoreCase(spawn.id())) {
                lore.add(german ? "§7Geh einmal hin, dann ist er frei." : "§7Walk there to unlock.");
            } else {
                lore.add(german ? "§7Kommt mit der Geschichte" : "§7Unlock through the story,");
                lore.add(german ? "§7oder beim Erkunden." : "§7or discover it in the world.");
            }
            return item(spawn.icon(), "§c" + name, lore);
        }

        String quick = command(spawn.id());
        if (quick != null) {
            lore.add((german ? "§7Kurzbefehl: §f" : "§7Shortcut: §f") + quick);
            lore.add("");
        }
        if (isSelected) {
            lore.add(german ? "§6Dein /spawn" : "§6Your /spawn");
            lore.add(german ? "§eKlick §7→ sofort hin" : "§eClick §7→ go there now");
        } else {
            lore.add(german ? "§eKlick §7→ sofort hin" : "§eClick §7→ go there now");
            lore.add(german ? "§eShift-Klick §7→ als /spawn setzen" : "§eShift-click §7→ set as /spawn");
        }

        ItemStack item = item(spawn.icon(), (isSelected ? "§6" : "§f") + name, lore);
        if (isSelected) {
            item.addUnsafeEnchantment(Enchantment.UNBREAKING, 1);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                item.setItemMeta(meta);
            }
        }
        return item;
    }

    private static void openManager(Player player) {
        de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
        if (progress == null) {
            player.closeInventory();
            return;
        }
        progress.openManager(player);
    }

    private ItemStack item(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (!lore.isEmpty()) {
                meta.setLore(lore);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static final class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
