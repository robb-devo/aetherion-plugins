package de.aetherion.items.menu;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.BoosterLimits;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.item.DungeonCore;
import de.aetherion.items.item.DungeonCoreInfusion;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.BoosterApplier;
import de.aetherion.items.model.BoosterSockets;
import de.aetherion.items.model.BoosterType;
import de.aetherion.items.util.QuestProgressHook;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.List;

/**
 * Manager → Anvil. Place a tool, weapon, or armor and socket up to 14 boosters.
 * Boosters apply only while they sit in a slot and can be swapped out.
 */
public final class BoosterSocketMenu implements Listener {

    public static final int SIZE = 54;
    /** A book page (ManagerChrome.ANVIL): the gear on its seal, the sockets as ledger pockets below. */
    public static final int INFO_SLOT = 0;
    public static final int GEAR_SLOT = 13;
    /** Back, bottom left, to the Workshop's spread (the gear returns to its owner as on Esc). */
    public static final int BACK_SLOT = de.aetherion.items.util.ManagerNav.SLOT;
    /** Top-right of the chest. Opens the normal Minecraft anvil. */
    public static final int VANILLA_ANVIL_SLOT = 8;

    private static final int[] SOCKET_SLOTS = {
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            38, 39, 41, 42
    };
    /** Between the four Bonegraft sockets: what they are. Only on a piece that has grafts. */
    private static final int GRAFT_INFO_SLOT = 40;

    private static BoosterSocketMenu instance;

    private final ItemManager items;

    public BoosterSocketMenu(ItemManager items) {
        this.items = items;
        instance = this;
    }

    public static void open(Player player) {
        if (instance == null || player == null) {
            return;
        }
        instance.openMenu(player);
    }

    private void openMenu(Player player) {
        Holder holder = new Holder();
        holder.german = de.aetherion.core.api.AetherServices.german(player);
        java.util.SortedMap<Integer, Character> calls = calls(player, null);
        holder.calls = calls.toString();
        Inventory inventory = Bukkit.createInventory(holder, SIZE, title(calls));
        holder.inventory = inventory;
        paint(holder);
        player.openInventory(inventory);
        QuestProgressHook.noteUsed(player, "AETHER_ANVIL");
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        holder.notice = null;
        if (event.getClick() == ClickType.DOUBLE_CLICK) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        boolean inTop = event.getClickedInventory() == top;
        if (!inTop) {
            ClickType type = event.getClick();
            ItemStack held = event.getCursor();
            if (held != null && !held.getType().isAir()) {
                // 2026-12-09 (Robb: "rausnehmen geht noch nicht. das hat man quasi in der hand, kann's aber nicht
                // ablegen"): whatever is on the cursor goes down in the bag like in any inventory
                if (type == ClickType.LEFT || type == ClickType.RIGHT) {
                    event.setCancelled(false);
                    resync(player);
                }
                return;
            }
            // A plain click in the bag fills too (2026-12-06, Theo/Ben: "man muss Shift drücken um Sachen zu
            // upgraden"): every click down there is held back, so only Shift ever moved anything, and the page never
            // said so in a way anyone read. Now one click puts gear on the seal or a booster into the next free slot,
            // like the loadouts' click-to-fill (Robb 2026-12-06).
            if (event.isShiftClick() || type == ClickType.LEFT || type == ClickType.RIGHT) {
                shiftFromPlayer(player, holder, event.getCurrentItem(), event.getSlot());
                resync(player);
            }
            return;
        }
        int slot = event.getRawSlot();
        if (event.getClick() == ClickType.NUMBER_KEY) {
            if (slot == GEAR_SLOT) {
                hotbarSwap(player, holder, event.getHotbarButton());
                resync(player);
            }
            return;
        }
        if (slot == BACK_SLOT) {
            de.aetherion.items.util.ManagerNav.openManager(player, de.aetherion.core.api.JournalPage.Chapter.WORKSHOP);
            return;
        }
        if (slot == VANILLA_ANVIL_SLOT) {
            openVanillaAnvil(player);
            return;
        }
        // 2026-12-09: one click in fills (above), one click on the page takes out, straight back into the bag
        // (it used to land on the cursor, where nothing let it go down again)
        boolean emptyHand = event.getCursor() == null || event.getCursor().getType().isAir();
        if (slot == GEAR_SLOT) {
            if (emptyHand) {
                gearToInventory(player, holder);
            } else {
                clickGear(player, holder, event.getCursor());
            }
            resync(player);
            return;
        }
        int socket = socketIndex(slot);
        if (socket >= 0) {
            if (emptyHand) {
                socketToInventory(player, holder, socket);
            } else {
                clickSocket(player, holder, socket, event.getCursor());
            }
            resync(player);
        }
    }

    /**
     * 2026-11-27: putting things in has to feel like any inventory. A drag that lands on exactly one slot of the
     * page (the item seal or a socket) counts as a click there with what was on the cursor; any other drag into the
     * page is refused as before. Drags inside the player's own inventory stay normal.
     */

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        int target = -1;
        int topSlots = 0;
        for (int raw : event.getRawSlots()) {
            if (raw < SIZE) {
                topSlots++;
                target = raw;
            }
        }
        if (topSlots == 0) {
            return;
        }
        event.setCancelled(true);
        if (topSlots != 1 || !(event.getWhoClicked() instanceof Player player)
                || (target != GEAR_SLOT && socketIndex(target) < 0)) {
            return;
        }
        int slot = target;
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        // The cancelled drag hands the stack back to the cursor first; act on it one tick later.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || !(player.getOpenInventory().getTopInventory().getHolder() instanceof Holder open)
                    || open != holder) {
                return;
            }
            ItemStack cursor = player.getItemOnCursor();
            if (slot == GEAR_SLOT) {
                clickGear(player, holder, cursor);
            } else {
                clickSocket(player, holder, socketIndex(slot), cursor);
            }
            recall(player);
            player.updateInventory();
        });
    }

    /** The client guesses what a click does; after we rebuild the page, send it the truth. */
    private static void resync(Player player) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin != null) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    if (instance != null) {
                        instance.recall(player);
                    }
                    player.updateInventory();
                }
            });
        }
    }

    // ------------------------------------------------------------------ the call ring in the player's pockets

    /*
     * 2026-12-04 (Robb: "wenn man booster in ein item legen soll, das irgendwie markieren ... das geforderte item
     * markiert wird, im inventar. dann legt man das rein, dann wird der booster markiert, auf die gleiche art und
     * weise ... egal, wo der spieler es nun hat"): with a booster in the pockets, the gear that takes it wears the
     * call ring where it lies; once a piece is on the seal, the boosters that fit it wear the ring, and so does the
     * first free socket. Nothing to put in, no ring.
     */
    /*
     * 2026-12-11 (Robb: "Rüstungen werden nicht gehighlighted wenn man im Amboss is. Nur Waffen. Tools auch nich.
     * Evt jedem Art davon 1 Farbe geben? Und alle markieren?"): the ring used to stop after three pieces, hotbar
     * first, so the weapons there took every ring. Now every piece that takes one of the carried boosters wears it,
     * tinted by kind: weapons red, armour light blue, tools yellow; boosters and the free socket keep the violet ring.
     */
    /** The call ring glyphs (ChromePage.CALL: six chest rows, then the player's four rows). */
    private static final char RING_FIRST = '\uE4C0';
    private static final char RING_LAST = '\uE4C9';
    static final char TINT_WEAPON = 'c';
    static final char TINT_ARMOUR = 'b';
    static final char TINT_TOOL = 'e';
    static final char TINT_PLAIN = 'f';

    private static net.kyori.adventure.text.Component title(java.util.SortedMap<Integer, Character> calls) {
        de.aetherion.items.util.ManagerChrome.Page page = de.aetherion.items.util.ManagerChrome.Page.ANVIL;
        if (calls.isEmpty()) {
            return de.aetherion.items.util.ManagerChrome.title(page);
        }
        int[] slots = calls.keySet().stream().mapToInt(Integer::intValue).toArray();
        net.kyori.adventure.text.Component plain = de.aetherion.items.util.ManagerChrome.title(page, null, null, null, slots);
        net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer legacy =
                net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
        return legacy.deserialize(tint(legacy.serialize(plain), new java.util.ArrayList<>(calls.values())));
    }

    /**
     * The rings come in the title in slot order, one glyph each: give each its colour and go back to white after it,
     * so the plate letters that follow stay as they are.
     */
    static String tint(String title, List<Character> colours) {
        StringBuilder out = new StringBuilder(title.length() + colours.size() * 4);
        int next = 0;
        for (int i = 0; i < title.length(); i++) {
            char c = title.charAt(i);
            if (c >= RING_FIRST && c <= RING_LAST && next < colours.size()) {
                char colour = colours.get(next++);
                if (colour != TINT_PLAIN) {
                    out.append('\u00a7').append(colour).append(c).append('\u00a7').append(TINT_PLAIN);
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    /** The ring moved (gear went on or off the seal, a booster went in): the title carries it, so it is re-sent. */
    private void recall(Player player) {
        org.bukkit.inventory.InventoryView view = player.getOpenInventory();
        if (!(view.getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        java.util.SortedMap<Integer, Character> calls = calls(player, gear(holder));
        String key = calls.toString();
        if (key.equals(holder.calls)) {
            return;
        }
        holder.calls = key;
        view.setTitle(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .serialize(title(calls)));
    }

    /** View slot -> ring colour: every piece in the pockets that takes a carried booster, or, with a piece on the
     * seal, every booster that fits it plus the next free socket. */
    private java.util.SortedMap<Integer, Character> calls(Player player, ItemStack gear) {
        org.bukkit.inventory.PlayerInventory pockets = player.getInventory();
        java.util.SortedMap<Integer, Character> out = new java.util.TreeMap<>();
        java.util.Set<BoosterType> carried = java.util.EnumSet.noneOf(BoosterType.class);
        java.util.List<Integer> boosters = new java.util.ArrayList<>();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = pockets.getItem(i);
            BoosterType type = stack == null || stack.getType().isAir() ? null : items.getBoosterType(stack);
            if (type != null) {
                boosters.add(i);
                carried.add(type);
            }
        }
        if (boosters.isEmpty()) {
            return out;
        }
        if (gear == null) {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = pockets.getItem(i);
                if (stack == null || stack.getType().isAir() || stack.getAmount() != 1 || items.getBoosterType(stack) != null) {
                    continue;
                }
                for (BoosterType type : carried) {
                    if (BoosterApplier.fits(items, stack, type)) {
                        put(out, de.aetherion.core.api.ChromePage.playerSlot(SIZE / 9, i), kind(stack));
                        break;
                    }
                }
            }
            return out;
        }
        boolean any = false;
        for (int i : boosters) {
            if (BoosterApplier.fits(items, gear, items.getBoosterType(pockets.getItem(i)))) {
                put(out, de.aetherion.core.api.ChromePage.playerSlot(SIZE / 9, i), TINT_PLAIN);
                any = true;
            }
        }
        if (any) {
            int free = BoosterSockets.firstEmpty(BoosterSockets.read(items, gear));
            if (free >= 0 && free < capacity(gear) && free < SOCKET_SLOTS.length) {
                put(out, SOCKET_SLOTS[free], TINT_PLAIN);
            }
        }
        return out;
    }

    private static void put(java.util.SortedMap<Integer, Character> out, int slot, char colour) {
        if (slot >= 0) {
            out.put(slot, colour);
        }
    }

    /** Ring colour of a piece: armour light blue, tools yellow, weapons red. */
    private char kind(ItemStack stack) {
        return tintFor(stack.getType().getEquipmentSlot(), items.getItemId(stack), items.getProfile(stack));
    }

    static char tintFor(org.bukkit.inventory.EquipmentSlot slot, String itemId,
                        de.aetherion.items.model.ItemProfile profile) {
        String label = de.aetherion.items.item.ItemSlotLabel.plain(itemId);
        String word = label == null ? "" : label.toLowerCase(java.util.Locale.ROOT);
        boolean armourWord = word.contains("helmet") || word.contains("chestplate") || word.contains("leggings")
                || word.contains("boots");
        if (armourWord || slot == org.bukkit.inventory.EquipmentSlot.CHEST || slot == org.bukkit.inventory.EquipmentSlot.LEGS
                || slot == org.bukkit.inventory.EquipmentSlot.FEET) {
            return TINT_ARMOUR;
        }
        if (profile != null && (profile.hasCapability(de.aetherion.items.model.ItemCapability.MINING_POWER)
                || profile.hasCapability(de.aetherion.items.model.ItemCapability.FORTUNE)
                || profile.hasCapability(de.aetherion.items.model.ItemCapability.HARVEST_SPREAD)
                || profile.hasCapability(de.aetherion.items.model.ItemCapability.FISHING_SPEED)
                || profile.hasCapability(de.aetherion.items.model.ItemCapability.FISHING_CATCH))) {
            return TINT_TOOL;
        }
        if (word.contains("pickaxe") || word.contains("hoe") || word.contains("rod") || word.contains("gaff")
                || word.contains("traversal")) {
            return TINT_TOOL;
        }
        return TINT_WEAPON;
    }

    /** A click on the seal: the item goes back into the inventory (not onto the cursor). */
    private void gearToInventory(Player player, Holder holder) {
        ItemStack gear = gear(holder);
        if (gear == null || holder.inventory == null) {
            return;
        }
        holder.inventory.setItem(GEAR_SLOT, null);
        give(player, gear);
        paint(holder);
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, 0.6f, 0.9f);
    }

    /** A click on a socket: the booster comes out into the inventory. */
    private void socketToInventory(Player player, Holder holder, int index) {
        ItemStack gear = gear(holder);
        if (gear == null) {
            return;
        }
        BoosterType[] slots = BoosterSockets.read(items, gear);
        BoosterType sitting = index < slots.length ? slots[index] : null;
        if (sitting == null) {
            return;
        }
        if (takeOut(player, holder, gear, slots, index, sitting)) {
            give(player, boosterItem(sitting));
        }
    }

    /** Number key on the seal: swap the item with that hotbar slot, like any inventory. */
    private void hotbarSwap(Player player, Holder holder, int hotbar) {
        if (holder.inventory == null || hotbar < 0 || hotbar > 8) {
            return;
        }
        ItemStack inHand = player.getInventory().getItem(hotbar);
        ItemStack gear = gear(holder);
        if (inHand != null && !inHand.getType().isAir()) {
            if (!items.isAetherionItem(inHand) || items.getBoosterType(inHand) != null || inHand.getAmount() > 1) {
                bar(player, onlyGear(player));
                return;
            }
        }
        holder.inventory.setItem(GEAR_SLOT, inHand == null || inHand.getType().isAir() ? null : inHand.clone());
        player.getInventory().setItem(hotbar, gear);
        paint(holder);
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, 0.6f, 1.2f);
    }

    private static void bar(Player player, String legacy) {
        if (player != null && legacy != null && !legacy.isBlank()) {
            ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .deserialize(legacy));
            // The chest covers the action bar: the same words go onto the page, where they cannot be missed.
            if (instance != null && player.getOpenInventory().getTopInventory().getHolder() instanceof Holder holder) {
                holder.notice = legacy;
                instance.paint(holder);
            }
        }
    }

    private static String t(Player player, String en, String german) {
        return de.aetherion.core.exile.Say.t(player, en, german);
    }

    private static String onlyGear(Player player) {
        return t(player, "§7Only Aetherion gear takes boosters. §8Make it in the Recipe Book.",
                "§7Nur Aetherion-Ausrüstung nimmt Booster. §8Herstellen im Rezeptbuch.");
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        ItemStack gear = holder.inventory == null ? null : holder.inventory.getItem(GEAR_SLOT);
        if (isFiller(gear)) {
            gear = null;
        }
        if (holder.inventory != null) {
            holder.inventory.setItem(GEAR_SLOT, null);
        }
        give(player, gear);
    }

    private void shiftFromPlayer(Player player, Holder holder, ItemStack stack, int eventSlot) {
        if (stack == null || stack.getType().isAir()) {
            return;
        }
        ItemStack gear = gear(holder);
        if (items.getBoosterType(stack) != null) {
            if (gear == null) {
                bar(player, t(player, "§7Put a tool, weapon or armour on the seal first.",
                        "§7Leg zuerst Werkzeug, Waffe oder Rüstung auf das Siegel."));
                return;
            }
            if (insert(player, holder, gear, items.getBoosterType(stack), -1)) {
                consumeOne(player, stack, eventSlot);
            }
            return;
        }
        if (holder.inventory == null) {
            return;
        }
        if (DungeonCore.isCore(stack)) {
            bar(player, t(player, "§7Pick the core up and click the item on the seal to infuse it.",
                    "§7Nimm den Kern auf und klick damit auf das Teil auf dem Siegel."));
            return;
        }
        if (gear != null) {
            bar(player, t(player, "§7Take the item on the seal out first (click it).",
                    "§7Nimm zuerst den Gegenstand vom Siegel (anklicken)."));
            return;
        }
        if (!items.isAetherionItem(stack) || stack.getAmount() > 1) {
            bar(player, onlyGear(player));
            return;
        }
        if (items.isAetherionItem(stack) && items.getBoosterType(stack) == null) {
            ItemStack placed = stack.clone();
            placed.setAmount(1);
            holder.inventory.setItem(GEAR_SLOT, placed);
            consumeOne(player, stack, eventSlot);
            paint(holder);
            player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, 0.6f, 1.2f);
        }
    }

    private void clickGear(Player player, Holder holder, ItemStack cursor) {
        if (holder.inventory == null) {
            return;
        }
        ItemStack gear = gear(holder);
        if (cursor != null && !cursor.getType().isAir() && DungeonCore.isCore(cursor) && gear != null) {
            ItemStack infused = DungeonCoreInfusion.infuse(items, gear, cursor);
            if (infused == null) {
                bar(player, t(player, "§7That core does not fit this piece.", "§7Dieser Kern passt nicht zu dem Teil."));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.4f, 1f);
                return;
            }
            holder.inventory.setItem(GEAR_SLOT, infused);
            shrinkCursor(player, cursor);
            paint(holder);
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.5f, 1.4f);
            return;
        }
        if (cursor != null && !cursor.getType().isAir() && items.getBoosterType(cursor) != null && gear != null) {
            if (insert(player, holder, gear, items.getBoosterType(cursor), -1)) {
                shrinkCursor(player, cursor);
            }
            return;
        }
        ItemStack nextCursor = gear;
        ItemStack nextGear = null;
        if (cursor != null && !cursor.getType().isAir()) {
            if (!items.isAetherionItem(cursor) || items.getBoosterType(cursor) != null) {
                bar(player, onlyGear(player));
                return;
            }
            nextGear = cursor.clone();
            nextGear.setAmount(1);
            if (cursor.getAmount() > 1) {
                bar(player, t(player, "§7One item at a time.", "§7Immer nur ein Gegenstand."));
                return;
            }
        }
        holder.inventory.setItem(GEAR_SLOT, nextGear);
        player.setItemOnCursor(nextCursor);
        paint(holder);
    }

    private void clickSocket(Player player, Holder holder, int index, ItemStack cursor) {
        ItemStack gear = gear(holder);
        if (graftHidden(gear, BoosterSockets.read(items, gear), index)) {
            return;
        }
        if (gear == null) {
            bar(player, t(player, "§7Put a tool, weapon or armour on the seal first.",
                    "§7Leg zuerst Werkzeug, Waffe oder Rüstung auf das Siegel."));
            return;
        }
        BoosterType[] slots = BoosterSockets.read(items, gear);
        BoosterType sitting = index < slots.length ? slots[index] : null;
        BoosterType incoming = cursor == null || cursor.getType().isAir() ? null : items.getBoosterType(cursor);
        if (sitting == null && index >= capacity(gear)) {
            bar(player, t(player, "§6Bonegraft socket §7· not open on this piece.",
                    "§6Bonegraft-Platz §7· an diesem Teil nicht offen."));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.4f, 1f);
            return;
        }
        if (incoming == null && sitting == null) {
            return;
        }
        if (incoming == null) {
            if (takeOut(player, holder, gear, slots, index, sitting)) {
                player.setItemOnCursor(boosterItem(sitting));
            }
            return;
        }
        if (sitting != null) {
            if (!takeOut(player, holder, gear, slots, index, sitting)) {
                return;
            }
            ItemStack returned = boosterItem(sitting);
            if (!insert(player, holder, gear(holder), incoming, index)) {
                give(player, returned);
                return;
            }
            shrinkCursor(player, cursor);
            give(player, returned);
            return;
        }
        if (insert(player, holder, gear, incoming, index)) {
            shrinkCursor(player, cursor);
        }
    }

    private boolean insert(Player player, Holder holder, ItemStack gear, BoosterType type, int index) {
        if (holder == null || holder.inventory == null || gear == null || type == null) {
            return false;
        }
        BoosterType[] slots = BoosterSockets.read(items, gear);
        int target = index >= 0 ? index : BoosterSockets.firstEmpty(slots);
        int open = capacity(gear);
        if (target < 0 || target >= open || slots[target] != null) {
            bar(player, t(player, "§7All §f" + open + " §7booster slots are full.", "§7Alle §f" + open + " §7Booster-Plätze sind voll."));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.4f, 1f);
            return false;
        }
        BoosterApplier.Status status = BoosterApplier.apply(items, gear, type);
        if (status != BoosterApplier.Status.APPLIED) {
            bar(player, switch (status) {
                case NOT_ALLOWED -> notFitting(player, gear, type);
                case FULL -> t(player, "§7All booster slots are full.", "§7Alle Booster-Plätze sind voll.");
                case NO_RARITY -> t(player, "§7This item has no rarity to scale a booster.", "§7Das Teil hat keine Seltenheit für einen Booster.");
                default -> t(player, "§7Could not socket that booster.", "§7Der Booster ging nicht rein.");
            });
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.4f, 1f);
            return false;
        }
        slots[target] = type;
        BoosterSockets.write(gear, slots);
        holder.inventory.setItem(GEAR_SLOT, gear);
        paint(holder);
        QuestProgressHook.noteUsed(player, "APPLY_BOOSTER");
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.4f);
        return true;
    }

    /** Short and plain (Robb 2026-12-10: no explaining): that booster does not fit this piece. */
    private String notFitting(Player player, ItemStack gear, BoosterType type) {
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        String name = boosterName(type, german);
        return german ? "§c" + name + " passt nicht auf dieses Teil." : "§c" + name + " does not fit this piece.";
    }

    private static String boosterName(BoosterType type, boolean german) {
        String english = type.displayName();
        if (!german) {
            return english;
        }
        String translated = de.aetherion.items.item.LoreGlossary.booster(english);
        return translated == null || translated.isBlank() ? english : translated;
    }

    private boolean takeOut(Player player, Holder holder, ItemStack gear, BoosterType[] slots, int index, BoosterType sitting) {
        if (BoosterApplier.remove(items, gear, sitting) != BoosterApplier.Status.APPLIED) {
            slots[index] = null;
            BoosterSockets.write(gear, slots);
            holder.inventory.setItem(GEAR_SLOT, gear);
            paint(holder);
            bar(player, t(player, "§7Cleared an empty socket.", "§7Leeren Platz aufgeräumt."));
            return false;
        }
        slots[index] = null;
        BoosterSockets.write(gear, slots);
        holder.inventory.setItem(GEAR_SLOT, gear);
        paint(holder);
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5f, 1.1f);
        return true;
    }

    private void paint(Holder holder) {
        Inventory inventory = holder.inventory;
        if (inventory == null) {
            return;
        }
        ItemStack gear = gear(holder);
        BoosterType[] slots = BoosterSockets.read(items, gear);
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, pane());
        }
        boolean german = holder.german;
        inventory.setItem(INFO_SLOT, info(gear, slots, german, holder.notice));
        inventory.setItem(GEAR_SLOT, gear == null ? gearHint(german) : gear);
        int open = capacity(gear);
        for (int i = 0; i < SOCKET_SLOTS.length; i++) {
            if (graftHidden(gear, slots, i)) {
                continue;
            }
            BoosterType type = i < slots.length ? slots[i] : null;
            inventory.setItem(SOCKET_SLOTS[i], type != null ? socketIcon(type, i + 1, german)
                    : i < open ? emptySocket(i + 1, german) : graftSocket(i + 1, german));
        }
        if (open > BoosterLimits.MAX_TOTAL) {
            String grafts = (german ? "§7Dieses Teil: §f" : "§7This item: §f") + (open - BoosterLimits.MAX_TOTAL)
                    + "§8/§f" + BoosterLimits.MAX_GRAFTS + (german ? " §7Grafts." : " §7grafts.");
            inventory.setItem(GRAFT_INFO_SLOT, de.aetherion.items.util.GuiIcons.icon(german
                    ? named(Material.BONE, "§6Bonegrafts",
                            "§7Vier Plätze mehr, einer pro Graft.",
                            grafts)
                    : named(Material.BONE, "§6Bonegrafts",
                            "§7Four more sockets, one per graft.",
                            grafts), de.aetherion.items.util.GuiIcons.SPACER));
        }
        inventory.setItem(VANILLA_ANVIL_SLOT, vanillaAnvil(german));
        inventory.setItem(BACK_SLOT, de.aetherion.items.util.ManagerNav.button(
                de.aetherion.core.api.JournalPage.Chapter.WORKSHOP));
    }

    private void openVanillaAnvil(Player player) {
        player.closeInventory();
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.openAnvil(player.getLocation(), true);
            }
        });
    }

    private ItemStack gear(Holder holder) {
        if (holder.inventory == null) {
            return null;
        }
        ItemStack gear = holder.inventory.getItem(GEAR_SLOT);
        if (gear == null || gear.getType().isAir() || isFiller(gear)) {
            return null;
        }
        return gear;
    }

    private static boolean isFiller(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return false;
        }
        Byte mark = stack.getItemMeta().getPersistentDataContainer().get(ItemKeys.guiDisplay(), PersistentDataType.BYTE);
        return mark != null && mark == (byte) 1;
    }

    private ItemStack boosterItem(BoosterType type) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null || plugin.getCustomItem() == null) {
            return new ItemStack(Material.COAL);
        }
        return plugin.getCustomItem().booster(type);
    }

    private static void consumeOne(Player player, ItemStack stack, int slot) {
        if (stack == null) {
            return;
        }
        if (stack.getAmount() <= 1) {
            player.getInventory().setItem(slot, null);
        } else {
            stack.setAmount(stack.getAmount() - 1);
        }
    }

    private static void shrinkCursor(Player player, ItemStack cursor) {
        if (cursor.getAmount() <= 1) {
            player.setItemOnCursor(null);
        } else {
            cursor.setAmount(cursor.getAmount() - 1);
            player.setItemOnCursor(cursor);
        }
    }

    private static void give(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.getType().isAir()) {
            return;
        }
        HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(stack);
        de.aetherion.core.api.Stash.overflow(player, leftover.values());
    }

    private static int socketIndex(int rawSlot) {
        for (int i = 0; i < SOCKET_SLOTS.length; i++) {
            if (SOCKET_SLOTS[i] == rawSlot) {
                return i;
            }
        }
        return -1;
    }

    private ItemStack info(ItemStack gear, BoosterType[] slots, boolean german, String notice) {
        ItemStack book = info(gear, slots, german);
        if (notice == null || notice.isBlank()) {
            return book;
        }
        ItemMeta meta = book.getItemMeta();
        if (meta != null) {
            List<String> lore = new java.util.ArrayList<>();
            for (String line : wrap(notice, 34)) {
                lore.add("§c§l✖ §c" + line);
            }
            lore.add("");
            List<String> old = meta.getLore();
            if (old != null) {
                lore.addAll(old);
            }
            meta.setLore(lore);
            meta.setDisplayName(german ? "§c§lPasst nicht" : "§c§lDoes not fit");
            book.setItemMeta(meta);
        }
        return book;
    }

    /** Plain words cut into lines of about {@code width} characters (colour codes dropped). */
    private static List<String> wrap(String text, int width) {
        String plain = org.bukkit.ChatColor.stripColor(text);
        List<String> out = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : plain.split(" ")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                out.add(line.toString());
                line = new StringBuilder();
            }
            if (line.length() > 0) {
                line.append(' ');
            }
            line.append(word);
        }
        if (line.length() > 0) {
            out.add(line.toString());
        }
        return out;
    }

    private ItemStack info(ItemStack gear, BoosterType[] slots, boolean german) {
        int filled = BoosterSockets.filled(slots);
        if (german) {
            return named(Material.BOOK, "§dBooster-Plätze",
                    "§c§lNICHT im Vanilla-Amboss bearbeiten",
                    "§cUmbenennen zerstört dort Werte",
                    "§cund Plätze eigener Gegenstände.",
                    "",
                    "§eKlick §7auf Teil oder Booster im Rucksack: rein.",
                    "§eKlick §7hier oben: zurück in den Rucksack.",
                    "§7" + filled + "§8/§f" + capacity(gear) + " §7belegt, wirkt solange es drin ist.",
                    "§7Upgrades und Crafts behalten die Plätze.",
                    gear == null ? "§8Leer" : "§aTeil liegt auf dem Siegel.");
        }
        return named(Material.BOOK, "§dBooster Sockets",
                "§c§lDO NOT EDIT §c§lin a vanilla anvil",
                "§cRenaming custom items there breaks",
                "§ctheir stats and sockets.",
                "",
                "§eClick §7gear or a booster in your bag: it goes in.",
                "§eClick §7it up here: back into your bag.",
                "§7" + filled + "§8/§f" + capacity(gear) + " §7socketed, active while socketed.",
                "§7Upgrades and crafts keep these sockets.",
                gear == null ? "§8Empty" : "§aItem on the seal.");
    }

    private ItemStack gearHint(boolean german) {
        if (german) {
            return named(Material.HOPPER, "§eTeil",
                    "§7Klick Werkzeug, Waffe oder Rüstung",
                    "§7im Rucksack: es landet hier.",
                    "§7Klick es hier: zurück in den Rucksack.",
                    "§7Mit einem Dungeon-Kern in der Hand klicken: einsetzen.");
        }
        return named(Material.HOPPER, "§eItem",
                "§7Click a tool, weapon or armour",
                "§7in your bag: it lands here.",
                "§7Click it here: back into your bag.",
                "§7Hold a dungeon core and click to infuse.");
    }

    private int capacity(ItemStack gear) {
        return gear == null ? BoosterLimits.MAX_TOTAL : items.getItemStats(gear).boosterCapacity();
    }

    /**
     * The four Bonegraft sockets (and their note between them) only show on a piece that already has grafts. On any
     * other piece those slots stay the page's plain filler and a click there does nothing; a booster that still sits
     * in one is always shown, so it can come out.
     */
    private boolean graftHidden(ItemStack gear, BoosterType[] slots, int index) {
        return index >= BoosterLimits.MAX_TOTAL && capacity(gear) <= BoosterLimits.MAX_TOTAL
                && (index >= slots.length || slots[index] == null);
    }

    private ItemStack graftSocket(int number, boolean german) {
        return de.aetherion.items.util.GuiIcons.icon(german
                ? named(Material.BLACK_STAINED_GLASS_PANE, "§8Platz " + number,
                        "§6Bonegraft-Platz",
                        "§7An diesem Teil nicht offen.")
                : named(Material.BLACK_STAINED_GLASS_PANE, "§8Socket " + number,
                        "§6Bonegraft socket",
                        "§7Not open on this piece."), de.aetherion.items.util.GuiIcons.SPACER);
    }

    private ItemStack emptySocket(int number, boolean german) {
        return de.aetherion.items.util.GuiIcons.icon(german
                ? named(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "§7Platz " + number,
                        "§8Leer",
                        "§7Klick einen Booster im Rucksack:",
                        "§7er kommt in den nächsten freien Platz.")
                : named(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "§7Socket " + number,
                        "§8Empty",
                        "§7Click a booster in your bag:",
                        "§7it goes into the next free socket."), de.aetherion.items.util.GuiIcons.SPACER);
    }

    private ItemStack socketIcon(BoosterType type, int number, boolean german) {
        ItemStack icon = boosterItem(type);
        if (icon == null) {
            icon = new ItemStack(Material.AMETHYST_SHARD);
        }
        icon = icon.clone();
        icon.setAmount(1);
        ItemMeta meta = icon.getItemMeta();
        if (meta != null) {
            meta.setLore(german
                    ? List.of("§7Platz §f" + number, "§aWirkt, solange er drin ist.", "§eKlick §7→ zurück in den Rucksack")
                    : List.of("§7Socket §f" + number, "§aActive while socketed.", "§eClick §7→ back into your bag"));
            meta.getPersistentDataContainer().set(ItemKeys.guiDisplay(), PersistentDataType.BYTE, (byte) 1);
            icon.setItemMeta(meta);
        }
        return icon;
    }

    private ItemStack pane() {
        return de.aetherion.items.util.GuiIcons.spacer();
    }

    private ItemStack vanillaAnvil(boolean german) {
        if (german) {
            return named(Material.ANVIL, "§fVanilla-Amboss",
                    "§c§lNICHT BEARBEITEN",
                    "§c§lEigene Gegenstände, Werte oder",
                    "§c§lPlätze hier nicht umbenennen",
                    "§c§loder ändern: das zerstört sie.",
                    "",
                    "§7Nur für: Dungeon-Kerne, Reparatur,",
                    "§7Umbenennen einfacher Gegenstände.",
                    "§8Booster bleiben in ihren Plätzen.");
        }
        return named(Material.ANVIL, "§fVanilla Anvil",
                "§c§lDO NOT EDIT",
                "§c§lDon't rename or modify custom",
                "§c§litems, stats or sockets here —",
                "§c§lit breaks them.",
                "",
                "§7Only for: dungeon cores, repair,",
                "§7vanilla rename of plain items.",
                "§8Boosters stay in their sockets.");
    }

    private ItemStack named(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) {
                meta.setLore(List.of(lore));
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.guiDisplay(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;
        /** The call ring the title carries now (slots as text). */
        private String calls = "";
        /** The page's words in German (2026-12-09: the page only spoke English). */
        private boolean german;
        /** The last refusal, shown on the page itself (2026-12-10: the action bar line is hidden behind the chest). */
        private String notice;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
