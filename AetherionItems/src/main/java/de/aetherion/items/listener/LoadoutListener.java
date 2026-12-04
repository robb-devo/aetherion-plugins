package de.aetherion.items.listener;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.exile.Say;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.storage.LoadoutHolder;
import de.aetherion.items.storage.LoadoutManager;
import de.aetherion.items.util.GuiIcons;
import de.aetherion.items.util.ManagerChrome;
import de.aetherion.items.util.ManagerNav;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Wardrobe (2026-12-04, Robb: "ich will doch nur geil, clean, professionell und zuverlässig das man sets zuweisen
 * und swappen kann"). Rebuilt on the rule Hypixel's wardrobe stands on: <b>every armour piece has exactly one home</b>.
 * It is in a set's slots, on your body, or in your inventory, never two of those at once. The old loadouts kept the
 * worn set as a copy in its loadout and guessed which set was on, which is where the special cases came from.
 *
 * <ul>
 *   <li>Six sets side by side, helmet to boots, a button under each.</li>
 *   <li><b>Wear</b>: click a set's button. What you wear goes back into the set it came from (or into your inventory
 *       when it came from no set), the set's pieces go on. The set you wear is locked: change it on your body.</li>
 *   <li><b>Take off</b>: click the button of the set you wear: the pieces go back into its slots.</li>
 *   <li><b>Fill a set</b>: put armour into its slots like into a chest (click with a piece on the cursor,
 *       shift-click a piece in your inventory, or a number key). Click a stored piece to pick it up, shift-click to
 *       move it into your inventory.</li>
 *   <li><b>Make what you wear a set</b>: wearing armour that is in no set, click an empty set's button.</li>
 *   <li>The set you wear is kept through death like before; armour that is in no set follows the server's rules.</li>
 * </ul>
 *
 * <p>Stored sets live in {@code loadouts/<uuid>.yml} ({@link LoadoutManager}); {@code active} names the worn set,
 * whose slots stay empty while it is on. {@code model: 2} marks a file on this rule; an old file is moved over once
 * (its worn set's copy is dropped when it matches what is worn).
 */
public class LoadoutListener implements Listener {

    private static final int SETS = LoadoutManager.LOADOUTS_PER_PAGE;
    /** Per set: helmet, chestplate, leggings, boots, button. */
    private static final int[][] COLUMNS = {
            {10, 19, 28, 37, 46},
            {11, 20, 29, 38, 47},
            {12, 21, 30, 39, 48},
            {14, 23, 32, 41, 50},
            {15, 24, 33, 42, 51},
            {16, 25, 34, 43, 52}
    };
    /** The set's number above its column. */
    private static final int[] HEADS = {1, 2, 3, 5, 6, 7};
    private static final int INFO = 4;
    private static final Material[] COLOURS = {
            Material.BLUE_STAINED_GLASS, Material.LIME_STAINED_GLASS, Material.YELLOW_STAINED_GLASS,
            Material.RED_STAINED_GLASS, Material.PURPLE_STAINED_GLASS, Material.CYAN_STAINED_GLASS
    };
    private static final Material[] DYES = {
            Material.BLUE_DYE, Material.LIME_DYE, Material.YELLOW_DYE, Material.RED_DYE, Material.PURPLE_DYE,
            Material.CYAN_DYE
    };
    private static final String[] PIECE_EN = {"Helmet", "Chestplate", "Leggings", "Boots"};
    private static final String[] PIECE_DE = {"Helm", "Brustplatte", "Hose", "Stiefel"};
    private static final int MODEL = 3;

    private final LoadoutManager store;
    /** The set the player last put something into: where a shift-clicked piece goes first. */
    private final Map<UUID, Integer> lastSet = new HashMap<>();
    /** Died wearing a set: it goes back on after the respawn. */
    private final Map<UUID, Integer> restoreOnRespawn = new HashMap<>();
    private final Set<UUID> migrated = new HashSet<>();

    public LoadoutListener() {
        this.store = new LoadoutManager(AetherionItems.getInstance());
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin != null) {
            Bukkit.getScheduler().runTask(plugin, () -> Bukkit.getOnlinePlayers().forEach(this::migrate));
        }
    }

    // ------------------------------------------------------------------ the menu

    public void openLoadoutMenu(Player player) {
        migrate(player);
        LoadoutHolder holder = new LoadoutHolder();
        Inventory inventory = Bukkit.createInventory(holder, 54, ManagerChrome.title(ManagerChrome.Page.LOADOUTS));
        holder.bind(inventory);
        render(inventory, player);
        player.openInventory(inventory);
    }

    private void render(Inventory inventory, Player player) {
        ItemStack spacer = GuiIcons.spacer();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, spacer);
        }
        int active = active(player);
        boolean loose = active == 0 && hasAny(bodyInLoadoutOrder(player));
        inventory.setItem(INFO, info(player));
        for (int set = 1; set <= SETS; set++) {
            int[] column = COLUMNS[set - 1];
            boolean worn = set == active;
            ItemStack[] pieces = worn ? bodyInLoadoutOrder(player) : store.getLoadout(player, 1, set);
            boolean empty = !hasAny(pieces);
            inventory.setItem(HEADS[set - 1], head(player, set, worn));
            for (int i = 0; i < 4; i++) {
                ItemStack piece = pieces[i];
                inventory.setItem(column[i], present(piece)
                        ? (worn ? wornLore(player, piece.clone()) : storedLore(player, piece.clone()))
                        : placeholder(player, set, i, worn));
            }
            inventory.setItem(column[4], button(player, set, worn, empty, loose));
        }
        inventory.setItem(ManagerNav.SLOT, ManagerNav.button());
    }

    private ItemStack info(Player player) {
        return named(new ItemStack(Material.ARMOR_STAND), t(player, "§6Loadouts", "§6Loadouts"), List.of(
                t(player, "§7Six armour sets. Click a button to wear it:", "§7Sechs Rüstungs-Sets. Klick einen Knopf zum Anziehen:"),
                t(player, "§7what you wear goes back into its set.", "§7was du trägst, geht zurück in sein Set."),
                "",
                t(player, "§eFill a set §7like a chest: drop armour on a slot,", "§eSet füllen §7wie eine Kiste: Rüstung auf ein Feld legen,"),
                t(player, "§7shift-click it from your inventory, or a number key.", "§7per Shift-Klick aus dem Inventar oder mit einer Zahlentaste."),
                t(player, "§7The set you wear is locked: change it on your body.", "§7Das getragene Set ist gesperrt: ändere es am Körper."),
                "",
                t(player, "§8Every piece is in one place only: a set,", "§8Jedes Teil ist nur an einem Ort: in einem Set,"),
                t(player, "§8your body or your inventory.", "§8am Körper oder im Inventar.")));
    }

    private ItemStack head(Player player, int set, boolean worn) {
        return named(new ItemStack(DYES[set - 1]), (worn ? "§a" : "§f") + t(player, "Set ", "Set ") + set
                        + (worn ? t(player, " §8· §aworn", " §8· §agetragen") : ""),
                List.of(t(player, "§8Shift-click: every stored piece into your inventory.",
                        "§8Shift-Klick: alle Teile dieses Sets ins Inventar.")));
    }

    private ItemStack placeholder(Player player, int set, int piece, boolean worn) {
        ItemStack pane = GuiIcons.icon(new ItemStack(Material.GRAY_STAINED_GLASS_PANE), GuiIcons.SPACER);
        return named(pane, "§7" + t(player, PIECE_EN[piece], PIECE_DE[piece]) + t(player, " §8· empty", " §8· leer"),
                worn ? List.of(t(player, "§8Worn set: change it on your body.", "§8Getragenes Set: am Körper ändern."))
                        : List.of(t(player, "§7Drop a " + PIECE_EN[piece].toLowerCase() + " here.",
                        "§7Leg hier " + article(piece) + " ab.")));
    }

    private static String article(int piece) {
        return switch (piece) {
            case 0 -> "einen Helm";
            case 1 -> "eine Brustplatte";
            case 2 -> "eine Hose";
            default -> "Stiefel";
        };
    }

    private ItemStack button(Player player, int set, boolean worn, boolean empty, boolean loose) {
        if (worn) {
            return named(new ItemStack(Material.LIME_STAINED_GLASS), t(player, "§a✔ Wearing Set ", "§a✔ Set ") + set
                            + t(player, "", " getragen"),
                    List.of(t(player, "§7Click: take it off.", "§7Klick: ausziehen."),
                            t(player, "§7The pieces go back into these slots.", "§7Die Teile gehen zurück in diese Felder.")));
        }
        if (empty && loose) {
            return named(new ItemStack(Material.WHITE_STAINED_GLASS), t(player, "§eMake what you wear Set ", "§eDas Getragene wird Set ") + set,
                    List.of(t(player, "§7You wear armour that is in no set.", "§7Du trägst Rüstung, die in keinem Set ist."),
                            t(player, "§7Click: it becomes Set " + set + ".", "§7Klick: sie wird Set " + set + ".")));
        }
        if (empty) {
            return named(new ItemStack(Material.GRAY_STAINED_GLASS), t(player, "§8Set " + set + " is empty", "§8Set " + set + " ist leer"),
                    List.of(t(player, "§7Put armour into the slots above.", "§7Leg Rüstung in die Felder darüber.")));
        }
        return named(new ItemStack(COLOURS[set - 1]), t(player, "§eWear Set ", "§eSet ") + set + t(player, "", " anziehen"),
                List.of(t(player, "§7Click: these pieces go on,", "§7Klick: diese Teile kommen an,"),
                        t(player, "§7what you wear goes back into its set.", "§7was du trägst, geht zurück in sein Set.")));
    }

    private ItemStack wornLore(Player player, ItemStack piece) {
        return withLore(piece, "", t(player, "§aOn your body now", "§aGerade am Körper"),
                t(player, "§8Change it on your body, or take the set off.", "§8Am Körper ändern oder das Set ausziehen."));
    }

    private ItemStack storedLore(Player player, ItemStack piece) {
        return withLore(piece, "", t(player, "§eClick: pick up §8· §eShift-click: to inventory", "§eKlick: aufnehmen §8· §eShift-Klick: ins Inventar"));
    }

    // ------------------------------------------------------------------ clicks

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof LoadoutHolder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }
        Inventory top = event.getView().getTopInventory();
        int raw = event.getRawSlot();
        if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            // a double click would pull the menu's icons onto the cursor
            event.setCancelled(true);
            return;
        }
        if (raw >= top.getSize()) {
            if (event.isShiftClick()) {
                event.setCancelled(true);
                shiftIn(player, event.getSlot(), top);
            }
            // every other click in the own inventory works as always
            return;
        }
        event.setCancelled(true);
        if (raw == ManagerNav.SLOT) {
            ManagerNav.openManager(player);
            return;
        }
        for (int set = 1; set <= SETS; set++) {
            int[] column = COLUMNS[set - 1];
            if (raw == column[4]) {
                pressButton(player, set);
                render(top, player);
                return;
            }
            if (raw == HEADS[set - 1] && event.isShiftClick()) {
                emptySet(player, set);
                render(top, player);
                return;
            }
            for (int piece = 0; piece < 4; piece++) {
                if (raw == column[piece] && handled(event.getClick())) {
                    clickPiece(event, player, set, piece);
                    render(top, player);
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof LoadoutHolder)) {
            return;
        }
        int size = event.getView().getTopInventory().getSize();
        for (int slot : event.getRawSlots()) {
            if (slot < size) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private static boolean handled(ClickType click) {
        return click == ClickType.LEFT || click == ClickType.RIGHT || click == ClickType.SHIFT_LEFT
                || click == ClickType.SHIFT_RIGHT || click == ClickType.NUMBER_KEY;
    }

    /** A click on one of a set's four slots. */
    private void clickPiece(InventoryClickEvent event, Player player, int set, int piece) {
        if (set == active(player)) {
            bar(player, t(player, "§7Set " + set + " is on you: change it on your body, or take it off first.",
                    "§7Set " + set + " trägst du: ändere es am Körper oder zieh es erst aus."));
            return;
        }
        ItemStack[] pieces = store.getLoadout(player, 1, set);
        ItemStack stored = pieces[piece];
        PlayerInventory inv = player.getInventory();
        if (event.getClick() == ClickType.NUMBER_KEY) {
            int hotbar = event.getHotbarButton();
            ItemStack held = inv.getItem(hotbar);
            if (present(held) && slotOf(held) != piece) {
                bar(player, t(player, "§7Only a " + PIECE_EN[piece].toLowerCase() + " fits there.",
                        "§7Da passt nur " + article(piece) + "."));
                return;
            }
            pieces[piece] = present(held) ? one(held) : null;
            if (present(held) && held.getAmount() > 1) {
                held.setAmount(held.getAmount() - 1);
                inv.setItem(hotbar, held);
                if (present(stored)) {
                    give(player, stored);
                }
            } else {
                inv.setItem(hotbar, present(stored) ? stored : null);
            }
            save(player, set, pieces);
            return;
        }
        ItemStack cursor = event.getCursor();
        if (present(cursor)) {
            if (slotOf(cursor) != piece) {
                bar(player, t(player, "§7Only a " + PIECE_EN[piece].toLowerCase() + " fits there.",
                        "§7Da passt nur " + article(piece) + "."));
                return;
            }
            pieces[piece] = one(cursor);
            if (cursor.getAmount() > 1) {
                cursor.setAmount(cursor.getAmount() - 1);
                player.setItemOnCursor(cursor);
                if (present(stored)) {
                    give(player, stored);
                }
            } else {
                player.setItemOnCursor(present(stored) ? stored : null);
            }
            save(player, set, pieces);
            return;
        }
        if (!present(stored)) {
            return;
        }
        if (event.isShiftClick()) {
            if (inv.firstEmpty() < 0) {
                bar(player, t(player, "§7No room in your inventory.", "§7Kein Platz im Inventar."));
                return;
            }
            inv.addItem(stored);
        } else {
            player.setItemOnCursor(stored);
        }
        pieces[piece] = null;
        save(player, set, pieces);
    }

    /** Shift-click on armour in the own inventory: into the set last filled, else the first set with that slot free. */
    private void shiftIn(Player player, int slot, Inventory top) {
        PlayerInventory inv = player.getInventory();
        ItemStack item = inv.getItem(slot);
        int piece = slotOf(item);
        if (piece < 0) {
            return;
        }
        int active = active(player);
        List<Integer> order = new ArrayList<>();
        Integer last = lastSet.get(player.getUniqueId());
        if (last != null) {
            order.add(last);
        }
        for (int set = 1; set <= SETS; set++) {
            if (!order.contains(set)) {
                order.add(set);
            }
        }
        for (int set : order) {
            if (set == active) {
                continue;
            }
            ItemStack[] pieces = store.getLoadout(player, 1, set);
            if (present(pieces[piece])) {
                continue;
            }
            pieces[piece] = one(item);
            if (item.getAmount() > 1) {
                item.setAmount(item.getAmount() - 1);
                inv.setItem(slot, item);
            } else {
                inv.setItem(slot, null);
            }
            save(player, set, pieces);
            render(top, player);
            return;
        }
        bar(player, t(player, "§7No set has a free " + PIECE_EN[piece].toLowerCase() + " slot.",
                "§7Kein Set hat ein freies Feld dafür."));
    }

    /** Shift-click on a set's number: every stored piece into the inventory (as far as there is room). */
    private void emptySet(Player player, int set) {
        if (set == active(player)) {
            bar(player, t(player, "§7Set " + set + " is on you.", "§7Set " + set + " trägst du."));
            return;
        }
        ItemStack[] pieces = store.getLoadout(player, 1, set);
        PlayerInventory inv = player.getInventory();
        boolean full = false;
        for (int i = 0; i < 4; i++) {
            if (!present(pieces[i])) {
                continue;
            }
            if (inv.firstEmpty() < 0) {
                full = true;
                break;
            }
            inv.addItem(pieces[i]);
            pieces[i] = null;
        }
        store.saveLoadout(player, 1, set, pieces);
        if (full) {
            bar(player, t(player, "§7No more room in your inventory.", "§7Kein Platz mehr im Inventar."));
        }
    }

    /** A set's button: wear it, take it off, or make what is worn this set. */
    private void pressButton(Player player, int set) {
        int active = active(player);
        ItemStack[] body = bodyInLoadoutOrder(player);
        if (set == active) {
            // take off: the pieces go home
            ItemStack[] home = store.getLoadout(player, 1, set);
            mergeInto(player, home, body);
            store.saveLoadout(player, 1, set, home);
            setBody(player, new ItemStack[4]);
            store.setActiveLoadout(player, 0);
            sound(player, Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.8f);
            bar(player, t(player, "§7Set " + set + " is off and back in the wardrobe.", "§7Set " + set + " ist aus und zurück in der Garderobe."));
            return;
        }
        ItemStack[] target = store.getLoadout(player, 1, set);
        if (!hasAny(target)) {
            if (active == 0 && hasAny(body)) {
                store.setActiveLoadout(player, set);
                sound(player, Sound.ITEM_ARMOR_EQUIP_GENERIC, 1.2f);
                bar(player, t(player, "§aWhat you wear is Set " + set + " now.", "§aDas Getragene ist jetzt Set " + set + "."));
                return;
            }
            bar(player, t(player, "§7Set " + set + " is empty: put armour into its slots first.",
                    "§7Set " + set + " ist leer: leg erst Rüstung in seine Felder."));
            return;
        }
        if (active != 0) {
            ItemStack[] home = store.getLoadout(player, 1, active);
            mergeInto(player, home, body);
            store.saveLoadout(player, 1, active, home);
        } else if (hasAny(body)) {
            int need = 0;
            for (ItemStack piece : body) {
                if (present(piece)) {
                    need++;
                }
            }
            if (freeSlots(player) < need) {
                bar(player, t(player, "§cMake room for the " + need + " pieces you wear (they are in no set).",
                        "§cMach Platz für die " + need + " Teile, die du trägst (sie sind in keinem Set)."));
                return;
            }
            for (ItemStack piece : body) {
                if (present(piece)) {
                    player.getInventory().addItem(piece);
                }
            }
        }
        setBody(player, target);
        store.saveLoadout(player, 1, set, new ItemStack[4]);
        store.setActiveLoadout(player, set);
        sound(player, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f);
        bar(player, t(player, "§aSet " + set + " on.", "§aSet " + set + " an."));
    }

    /** Puts {@code pieces} into the free slots of {@code home}; a piece whose slot is taken goes to the inventory. */
    private void mergeInto(Player player, ItemStack[] home, ItemStack[] pieces) {
        for (int i = 0; i < 4; i++) {
            if (!present(pieces[i])) {
                continue;
            }
            if (!present(home[i])) {
                home[i] = pieces[i].clone();
            } else {
                give(player, pieces[i].clone());
            }
        }
    }

    private void save(Player player, int set, ItemStack[] pieces) {
        store.saveLoadout(player, 1, set, pieces);
        lastSet.put(player.getUniqueId(), set);
        sound(player, Sound.ITEM_ARMOR_EQUIP_GENERIC, 1.4f);
    }

    // ------------------------------------------------------------------ the old model, once

    /**
     * Moves an old file over: the old loadouts stored the worn set as a copy as well. Whatever is worn is the real set,
     * so the copy goes whenever anything is worn (2026-12-04 check: comparing the copy item for item failed as soon as
     * the worn pieces' lore had been refreshed on join, and the copy stayed beside the worn set: two sets). With
     * nothing worn, nothing counts as worn and the stored set stays.
     * <p>
     * Files already moved over by the first build (model 2) are repaired once (model 3): with no set worn, a set whose
     * pieces carry the same item ids as the worn armour, slot for slot, with at least one of them unrefreshed (lore not
     * the same), is that left-over copy: it is emptied and counts as worn again.
     * <p>
     * And every join: pieces lying in the worn set's slots (a death off keep-inventory and a restart before the
     * respawn) go back on the body, or into the pockets where the body already wears that slot.
     */
    private void migrate(Player player) {
        if (player == null || migrated.contains(player.getUniqueId())) {
            return;
        }
        migrated.add(player.getUniqueId());
        int model = store.getModel(player);
        if (model < 2) {
            int active = store.getActiveLoadout(player);
            if (active >= 1 && active <= SETS) {
                if (hasAny(bodyInLoadoutOrder(player))) {
                    store.saveLoadout(player, 1, active, new ItemStack[4]);
                } else {
                    store.setActiveLoadout(player, 0);
                }
            }
        } else if (model == 2 && active(player) == 0) {
            ItemStack[] body = bodyInLoadoutOrder(player);
            if (hasAny(body)) {
                for (int set = 1; set <= SETS; set++) {
                    ItemStack[] stored = store.getLoadout(player, 1, set);
                    if (staleCopyOf(stored, body)) {
                        store.saveLoadout(player, 1, set, new ItemStack[4]);
                        store.setActiveLoadout(player, set);
                        AetherionItems.getInstance().getLogger().info("Wardrobe: " + player.getName()
                                + "'s set " + set + " was a left-over copy of the worn armour; emptied, worn again.");
                        break;
                    }
                }
            }
        }
        if (model < MODEL) {
            store.setModel(player, MODEL);
        }
        rewearStranded(player);
    }

    /** Same item id in every slot, nothing more or less, and not the very same item in at least one slot. */
    private static boolean staleCopyOf(ItemStack[] stored, ItemStack[] body) {
        de.aetherion.items.manager.ItemManager items = AetherionItems.getInstance() == null ? null
                : AetherionItems.getInstance().getItemManager();
        if (items == null || !hasAny(stored)) {
            return false;
        }
        boolean stale = false;
        for (int i = 0; i < 4; i++) {
            boolean ps = present(stored[i]);
            boolean pb = present(body[i]);
            if (ps != pb) {
                return false;
            }
            if (!ps) {
                continue;
            }
            String a = items.getItemId(stored[i]);
            String b = items.getItemId(body[i]);
            if (a == null || !a.equals(b) || stored[i].getType() != body[i].getType()) {
                return false;
            }
            if (!stored[i].isSimilar(body[i])) {
                stale = true;
            }
        }
        return stale;
    }

    private void rewearStranded(Player player) {
        int active = active(player);
        if (active == 0) {
            return;
        }
        ItemStack[] stored = store.getLoadout(player, 1, active);
        if (!hasAny(stored)) {
            return;
        }
        ItemStack[] body = bodyInLoadoutOrder(player);
        for (int i = 0; i < 4; i++) {
            if (!present(stored[i])) {
                continue;
            }
            if (present(body[i])) {
                give(player, stored[i]);
            } else {
                body[i] = stored[i];
            }
        }
        store.saveLoadout(player, 1, active, new ItemStack[4]);
        setBody(player, body);
    }

    // ------------------------------------------------------------------ lifecycle

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin != null) {
            // after Core has put the character's inventory back
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    migrate(player);
                }
            }, 40L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        lastSet.remove(id);
        migrated.remove(id);
    }

    /** The worn set stays the player's through death (as with the old loadouts); loose armour follows the rules. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        int active = active(player);
        if (active == 0 || event.getKeepInventory()) {
            return;
        }
        ItemStack[] body = bodyInLoadoutOrder(player);
        List<ItemStack> left = new ArrayList<>();
        for (ItemStack piece : body) {
            if (present(piece)) {
                left.add(piece);
            }
        }
        event.getDrops().removeIf(drop -> {
            for (int i = 0; i < left.size(); i++) {
                if (left.get(i).isSimilar(drop) && left.get(i).getAmount() == drop.getAmount()) {
                    left.remove(i);
                    return true;
                }
            }
            return false;
        });
        ItemStack[] home = store.getLoadout(player, 1, active);
        for (int i = 0; i < 4; i++) {
            if (present(body[i]) && !present(home[i])) {
                home[i] = body[i].clone();
            }
        }
        store.saveLoadout(player, 1, active, home);
        restoreOnRespawn.put(player.getUniqueId(), active);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Integer set = restoreOnRespawn.remove(player.getUniqueId());
        if (set == null) {
            return;
        }
        ItemStack[] pieces = store.getLoadout(player, 1, set);
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            ItemStack[] body = bodyInLoadoutOrder(player);
            for (int i = 0; i < 4; i++) {
                if (present(body[i])) {
                    give(player, body[i]);
                }
            }
            setBody(player, pieces);
            store.saveLoadout(player, 1, set, new ItemStack[4]);
            store.setActiveLoadout(player, set);
        });
    }

    /** Nothing is held twice any more: the worn set is on the body only, so a transfer has nothing to write back. */
    public void flushWornLoadout(Player player) {
        // kept for Core's transfer and quit hooks
    }

    /** After a network snapshot: the inventory from the other backend wins; only the runtime maps are dropped. */
    public void resetRuntimeAfterNetworkSync(Player player) {
        if (player != null) {
            invalidateCachesAfterNetworkImport(player.getUniqueId());
        }
    }

    public void invalidateCachesAfterNetworkImport(UUID id) {
        if (id == null) {
            return;
        }
        lastSet.remove(id);
        restoreOnRespawn.remove(id);
        migrated.remove(id);
    }

    // ------------------------------------------------------------------ helpers

    private int active(Player player) {
        int active = store.getActiveLoadout(player);
        return active >= 1 && active <= SETS ? active : 0;
    }

    /** The body's armour as helmet, chestplate, leggings, boots (Bukkit keeps it boots first). */
    private static ItemStack[] bodyInLoadoutOrder(Player player) {
        ItemStack[] worn = player.getInventory().getArmorContents();
        ItemStack[] out = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            ItemStack piece = worn[3 - i];
            out[i] = present(piece) ? piece.clone() : null;
        }
        return out;
    }

    private void setBody(Player player, ItemStack[] pieces) {
        ItemStack[] armor = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            armor[3 - i] = present(pieces[i]) ? pieces[i].clone() : null;
        }
        player.getInventory().setArmorContents(armor);
        refreshStats(player);
    }

    private static void refreshStats(Player player) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && plugin.getHealthListener() != null) {
                plugin.getHealthListener().refreshHealth(player);
            }
        });
    }

    private static int slotOf(ItemStack item) {
        if (!present(item)) {
            return -1;
        }
        String name = item.getType().name();
        if (name.endsWith("_HELMET")) {
            return 0;
        }
        if (name.endsWith("_CHESTPLATE")) {
            return 1;
        }
        if (name.endsWith("_LEGGINGS")) {
            return 2;
        }
        if (name.endsWith("_BOOTS")) {
            return 3;
        }
        return -1;
    }

    private static boolean present(ItemStack item) {
        return item != null && !item.getType().isAir();
    }

    private static boolean hasAny(ItemStack[] pieces) {
        if (pieces == null) {
            return false;
        }
        for (ItemStack piece : pieces) {
            if (present(piece)) {
                return true;
            }
        }
        return false;
    }

    private static ItemStack one(ItemStack item) {
        ItemStack copy = item.clone();
        copy.setAmount(1);
        return copy;
    }

    private static int freeSlots(Player player) {
        int free = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (!present(item)) {
                free++;
            }
        }
        return free;
    }

    private static void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    private static ItemStack named(ItemStack item, String name, List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack withLore(ItemStack item, String... lines) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        List<String> lore = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        lore.addAll(List.of(lines));
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static void bar(Player player, String text) {
        ActionBarLane.show(player, text, 60);
    }

    private static void sound(Player player, Sound sound, float pitch) {
        player.playSound(player.getLocation(), sound, SoundCategory.PLAYERS, 0.7f, pitch);
    }

    private static String t(Player player, String en, String de) {
        return Say.t(player, en, de);
    }
}
