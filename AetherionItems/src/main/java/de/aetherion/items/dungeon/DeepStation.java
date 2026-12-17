package de.aetherion.items.dungeon;

import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalBook;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.Vfx;
import de.aetherion.core.exile.Say;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.item.CustomItem;
import de.aetherion.items.item.DungeonCore;
import de.aetherion.items.item.DungeonCoreInfusion;
import de.aetherion.items.item.LoreLocale;
import de.aetherion.items.manager.ItemManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

/**
 * The gear station (the Reliquary Bench of the hub), written like a page of the journal: set a Core into a piece
 * (in order: I, II, III), join ten shards of a floor into its Core, recast a piece to another calling, roll a
 * piece's trait again. Prices are {@link DungeonLadder}'s; Tallies and shards are counted by {@link DeepLedger}.
 */
public final class DeepStation implements Listener {

    private enum Work { INFUSE, RECAST, REROLL }

    private static final int PER_PAGE = JournalBook.ROWS * 2;
    private static final int NEXT_SLOT = 53;
    private static final int PREVIOUS_SLOT = 52;

    /** The page's own holder: what a click on each slot does. */
    private static final class Page implements InventoryHolder {
        private final UUID owner;
        private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();
        private Inventory inventory;

        private Page(UUID owner) {
            this.owner = owner;
        }

        private void bind(int[] slots, BiConsumer<Player, ClickType> action) {
            for (int slot : slots) {
                actions.put(slot, action);
            }
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final ItemManager items;
    private final CustomItem customItem;
    private final DeepLedger ledger;

    public DeepStation(AetherionItems plugin, ItemManager items, CustomItem customItem, DeepLedger ledger) {
        this.items = items;
        this.customItem = customItem;
        this.ledger = ledger;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    // ------------------------------------------------------------------ the bench

    public void open(Player player) {
        if (player == null) {
            return;
        }
        boolean german = Say.german(player);
        Page page = new Page(player.getUniqueId());
        JournalBook book = JournalBook.of(JournalPage.Chapter.WORKSHOP, german ? "Reliquienbank" : "Reliquary Bench");
        page.bind(book.line(0, false, tip(Material.HEART_OF_THE_SEA, german ? "§dKern einsetzen" : "§dSet a Core",
                        german ? "§7Kern I, dann II, dann III." : "§7Core I, then II, then III.",
                        german ? "§7Der Kern liegt in deinem Inventar." : "§7The Core is in your inventory."),
                german ? "Kern einsetzen" : "Set a Core", JournalPage.Ink.INK),
                (viewer, click) -> openPieces(viewer, Work.INFUSE, 0));
        page.bind(book.line(1, false, tip(Material.SMITHING_TABLE, german ? "§bUmschmieden" : "§bRecast",
                        german ? "§7Ein Teil wird zu einer anderen Berufung." : "§7A piece becomes another calling's.",
                        german ? "§7Sprosse, Kern und Zeichen bleiben." : "§7Rung, Core and mark stay.",
                        german ? "§7Die Eigenschaft wird neu gewürfelt." : "§7The trait is rolled again."),
                german ? "Umschmieden" : "Recast", JournalPage.Ink.INK),
                (viewer, click) -> openPieces(viewer, Work.RECAST, 0));
        page.bind(book.line(2, false, tip(Material.AMETHYST_SHARD, german ? "§dEigenschaft neu würfeln" : "§dRoll the trait again",
                        german ? "§7Eine neue Eigenschaft für ein Teil." : "§7A new trait for a piece.",
                        german ? "§7Jeder weitere Wurf kostet etwas mehr." : "§7Every further roll costs a little more."),
                german ? "Neu würfeln" : "Roll trait", JournalPage.Ink.INK),
                (viewer, click) -> openPieces(viewer, Work.REROLL, 0));
        long tallies = ledger.tallies(player.getUniqueId());
        book.line(4, false, named(DeepItems.icon("tally"), "§6Tallies: §f" + tallies,
                        german ? "§7Die Münze der Tiefe. Jeder Lauf zahlt sie." : "§7The Deep's coin. Every run pays it."),
                "Tallies: " + tallies, JournalPage.Ink.AMBER);
        for (int floor = 1; floor <= DungeonLadder.RUNGS; floor++) {
            int have = ledger.shards(player.getUniqueId(), floor);
            boolean enough = have >= DungeonLadder.SHARDS_PER_CORE;
            int of = floor;
            String roman = DungeonCore.roman(floor);
            page.bind(book.line(floor - 1, true, named(DeepItems.icon("shard_" + floor),
                            (german ? "§dKern " : "§dCore ") + roman,
                            (german ? "§7Splitter: §f" : "§7Shards: §f") + have + "§8/" + DungeonLadder.SHARDS_PER_CORE,
                            enough ? (german ? "§eKlick: §7zu einem Kern fügen." : "§eClick: §7join into one Core.")
                                    : (german ? "§8Etage " + floor + " zahlt sie." : "§8Floor " + floor + " pays them.")),
                    (german ? "Kern " : "Core ") + roman + " " + have + "/" + DungeonLadder.SHARDS_PER_CORE,
                    enough ? JournalPage.Ink.FRESH : JournalPage.Ink.FADED),
                    (viewer, click) -> join(viewer, of));
        }
        show(player, page, book);
    }

    private void join(Player player, int floor) {
        if (!ledger.takeCoreShards(player.getUniqueId(), floor)) {
            deny(player);
            return;
        }
        ItemStack core = switch (floor) {
            case 2 -> customItem.createDungeonCore2();
            case 3 -> customItem.createDungeonCore3();
            default -> customItem.createDungeonCore();
        };
        try (LoreLocale.Scope ignored = LoreLocale.viewing(player)) {
            items.refreshItemLore(core);
        }
        de.aetherion.core.api.Stash.give(player, core);
        Vfx.own(player, "mine.forge_done", 0.9f, 1.0f);
        open(player);
    }

    // ------------------------------------------------------------------ pick a piece

    private void openPieces(Player player, Work work, int from) {
        boolean german = Say.german(player);
        Page page = new Page(player.getUniqueId());
        String title = switch (work) {
            case INFUSE -> german ? "Kern einsetzen" : "Set a Core";
            case RECAST -> german ? "Umschmieden" : "Recast";
            case REROLL -> german ? "Neu würfeln" : "Roll trait";
        };
        JournalBook book = JournalBook.of(JournalPage.Chapter.WORKSHOP,
                (german ? "Reliquienbank" : "Reliquary Bench") + " · " + title);
        PlayerInventory inventory = player.getInventory();
        List<Integer> fitting = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (fits(work, inventory.getItem(slot))) {
                fitting.add(slot);
            }
        }
        int start = Math.max(0, Math.min(from, Math.max(0, fitting.size() - 1) / PER_PAGE * PER_PAGE));
        for (int i = 0; i < PER_PAGE && start + i < fitting.size(); i++) {
            int slot = fitting.get(start + i);
            ItemStack piece = inventory.getItem(slot);
            ItemStack shown = piece.clone();
            long price = price(work, piece);
            boolean can = can(player, work, piece, price);
            addLore(shown, priceLine(work, piece, price, can, german));
            page.bind(book.line(i % JournalBook.ROWS, i >= JournalBook.ROWS, shown, shortName(piece),
                    can ? JournalPage.Ink.INK : JournalPage.Ink.FADED), (viewer, click) -> {
                ItemStack now = viewer.getInventory().getItem(slot);
                if (now == null || !now.equals(piece)) {
                    openPieces(viewer, work, start);
                    return;
                }
                switch (work) {
                    case INFUSE -> infuse(viewer, slot, start);
                    case RECAST -> openCallings(viewer, slot, piece);
                    case REROLL -> reroll(viewer, slot, start);
                }
            });
        }
        if (fitting.isEmpty()) {
            book.write(0, false, german ? "Nichts Passendes dabei" : "Nothing here fits", JournalPage.Ink.FADED);
        }
        if (start + PER_PAGE < fitting.size()) {
            page.bind(new int[]{book.button(NEXT_SLOT, tip(Material.ARROW, german ? "§eWeiter" : "§eNext"))},
                    (viewer, click) -> openPieces(viewer, work, start + PER_PAGE));
        }
        if (start > 0) {
            page.bind(new int[]{book.button(PREVIOUS_SLOT, tip(Material.ARROW, german ? "§eZurück blättern" : "§ePrevious"))},
                    (viewer, click) -> openPieces(viewer, work, start - PER_PAGE));
        }
        page.bind(new int[]{book.back(german, german ? "Reliquienbank" : "Reliquary Bench")},
                (viewer, click) -> open(viewer));
        show(player, page, book);
    }

    private boolean fits(Work work, ItemStack item) {
        if (item == null || item.getType().isAir() || item.getAmount() != 1) {
            return false;
        }
        String id = items.getItemId(item);
        DeepGear.Kind kind = DeepGear.parse(id);
        return switch (work) {
            case INFUSE -> !DungeonCore.isCore(item) && DungeonCore.canInfuse(id)
                    && DungeonCore.tier(item) < DungeonCore.MAX_TIER;
            case RECAST -> kind != null && !kind.sigil() && !kind.signature();
            case REROLL -> kind != null && !kind.sigil();
        };
    }

    private long price(Work work, ItemStack piece) {
        DeepGear.Kind kind = DeepGear.parse(items.getItemId(piece));
        return switch (work) {
            case INFUSE -> 0L;
            case RECAST -> kind == null ? 0L : DungeonLadder.recastPrice(kind.rung());
            case REROLL -> kind == null ? 0L : DungeonLadder.rerollPrice(kind.rung(), DeepGear.rerolls(piece.getItemMeta()));
        };
    }

    private boolean can(Player player, Work work, ItemStack piece, long price) {
        if (work == Work.INFUSE) {
            return coreSlot(player, DungeonCore.tier(piece) + 1) >= 0;
        }
        return ledger.tallies(player.getUniqueId()) >= price;
    }

    private String priceLine(Work work, ItemStack piece, long price, boolean can, boolean german) {
        if (work == Work.INFUSE) {
            String roman = DungeonCore.roman(DungeonCore.tier(piece) + 1);
            return can ? (german ? "§eKlick: §7Kern " + roman + " einsetzen." : "§eClick: §7set Core " + roman + ".")
                    : (german ? "§cBraucht Kern " + roman + " im Inventar." : "§cNeeds Core " + roman + " in your inventory.");
        }
        String cost = (german ? "§7Preis: §6" : "§7Price: §6") + price + " Tallies";
        return can ? cost : cost + (german ? " §c(zu wenig)" : " §c(not enough)");
    }

    // ------------------------------------------------------------------ the three jobs

    private void infuse(Player player, int slot, int page) {
        PlayerInventory inventory = player.getInventory();
        ItemStack piece = inventory.getItem(slot);
        int coreSlot = piece == null ? -1 : coreSlot(player, DungeonCore.tier(piece) + 1);
        if (coreSlot < 0) {
            deny(player);
            return;
        }
        ItemStack core = inventory.getItem(coreSlot).clone();
        core.setAmount(1);
        ItemStack result;
        try (LoreLocale.Scope ignored = LoreLocale.viewing(player)) {
            result = DungeonCoreInfusion.infuse(items, piece, core);
        }
        if (result == null) {
            deny(player);
            return;
        }
        ItemStack stack = inventory.getItem(coreSlot);
        stack.setAmount(stack.getAmount() - 1);
        inventory.setItem(coreSlot, stack.getAmount() <= 0 ? null : stack);
        inventory.setItem(slot, result);
        Vfx.own(player, "mine.forge_done", 0.9f, 1.1f);
        openPieces(player, Work.INFUSE, page);
    }

    /** The inventory slot of a Core of that tier, or -1. */
    private int coreSlot(Player player, int tier) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && DungeonCore.isCore(item) && DungeonCore.coreGrade(item) == tier) {
                return slot;
            }
        }
        return -1;
    }

    private void reroll(Player player, int slot, int page) {
        ItemStack piece = player.getInventory().getItem(slot);
        ItemMeta meta = piece == null ? null : piece.getItemMeta();
        DeepGear.Kind kind = DeepGear.parse(items.getItemId(piece));
        if (meta == null || kind == null || kind.sigil()) {
            deny(player);
            return;
        }
        int rolls = DeepGear.rerolls(meta);
        if (!ledger.pay(player.getUniqueId(), DungeonLadder.rerollPrice(kind.rung(), rolls))) {
            deny(player);
            return;
        }
        DeepGear.setTrait(meta, otherTrait(DeepGear.trait(meta), ThreadLocalRandom.current()));
        DeepGear.setRerolls(meta, rolls + 1);
        piece.setItemMeta(meta);
        try (LoreLocale.Scope ignored = LoreLocale.viewing(player)) {
            items.refreshItemLore(piece);
        }
        player.getInventory().setItem(slot, piece);
        Vfx.own(player, "ui.skill_node", 0.9f, 1.0f);
        openPieces(player, Work.REROLL, page);
    }

    /** A trait that is not the one the piece has: a roll that changes nothing is no roll. */
    static DeepTrait otherTrait(DeepTrait current, Random rng) {
        DeepTrait[] all = DeepTrait.values();
        DeepTrait next = all[rng.nextInt(all.length)];
        while (next == current) {
            next = all[rng.nextInt(all.length)];
        }
        return next;
    }

    private void openCallings(Player player, int slot, ItemStack piece) {
        boolean german = Say.german(player);
        DeepGear.Kind kind = DeepGear.parse(items.getItemId(piece));
        if (kind == null) {
            open(player);
            return;
        }
        Page page = new Page(player.getUniqueId());
        JournalBook book = JournalBook.of(JournalPage.Chapter.WORKSHOP,
                (german ? "Reliquienbank · Umschmieden" : "Reliquary Bench · Recast"));
        long price = DungeonLadder.recastPrice(kind.rung());
        boolean can = ledger.tallies(player.getUniqueId()) >= price;
        int row = 0;
        for (DungeonCalling calling : DungeonCalling.values()) {
            if (calling == kind.calling()) {
                continue;
            }
            String targetId = recastId(kind, calling);
            ItemStack preview;
            try (LoreLocale.Scope ignored = LoreLocale.viewing(player)) {
                preview = customItem.deep().piece(targetId, DeepGear.trait(piece), DeepGear.marked(piece),
                        DeepGear.core(piece.getItemMeta()));
                items.refreshItemLore(preview);
            }
            addLore(preview, german ? "§8Die Eigenschaft wird neu gewürfelt." : "§8The trait is rolled again.",
                    priceLine(Work.RECAST, piece, price, can, german));
            page.bind(book.line(row++, false, preview, Callings.name(calling, german),
                    can ? JournalPage.Ink.INK : JournalPage.Ink.FADED), (viewer, click) -> recast(viewer, slot, piece, calling));
        }
        page.bind(new int[]{book.back(german, german ? "Umschmieden" : "Recast")},
                (viewer, click) -> openPieces(viewer, Work.RECAST, 0));
        show(player, page, book);
    }

    /** The id a piece has after a recast: the same slot (or the calling's weapon), the same rung. */
    static String recastId(DeepGear.Kind kind, DungeonCalling calling) {
        return kind.piece() != null ? calling.itemId(kind.piece(), kind.rung()) : calling.weapon().itemId(kind.rung());
    }

    private void recast(Player player, int slot, ItemStack expected, DungeonCalling calling) {
        ItemStack piece = player.getInventory().getItem(slot);
        DeepGear.Kind kind = piece == null || !piece.equals(expected) ? null : DeepGear.parse(items.getItemId(piece));
        if (kind == null || kind.sigil() || kind.signature() || kind.calling() == calling) {
            openPieces(player, Work.RECAST, 0);
            return;
        }
        if (!ledger.pay(player.getUniqueId(), DungeonLadder.recastPrice(kind.rung()))) {
            deny(player);
            return;
        }
        ItemMeta old = piece.getItemMeta();
        ItemStack made;
        try (LoreLocale.Scope ignored = LoreLocale.viewing(player)) {
            made = customItem.deep().piece(recastId(kind, calling), DeepItems.rollTrait(ThreadLocalRandom.current()),
                    DeepGear.marked(old), DeepGear.core(old));
            ItemMeta meta = made.getItemMeta();
            DeepGear.setRerolls(meta, DeepGear.rerolls(old));
            made.setItemMeta(meta);
            items.refreshItemLore(made);
        }
        player.getInventory().setItem(slot, made);
        Vfx.own(player, "mine.forge_hammer", 0.9f, 1.0f);
        openPieces(player, Work.RECAST, 0);
    }

    // ------------------------------------------------------------------ page plumbing

    private void show(Player player, Page page, JournalBook book) {
        page.inventory = book.inventory(page);
        book.open(player, page.inventory, ChromePage.Theme.STORAGE);
    }

    private static void deny(Player player) {
        Vfx.own(player, "ui.deny", 0.7f, 1.0f);
    }

    private String shortName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        String name = meta != null && meta.hasDisplayName() ? ChatColor.stripColor(meta.getDisplayName()) : "";
        if (name == null || name.isBlank()) {
            name = item.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        }
        return name.length() > 22 ? name.substring(0, 21) + "…" : name;
    }

    private static ItemStack tip(Material material, String name, String... lore) {
        return named(new ItemStack(material), name, lore);
    }

    private static ItemStack named(ItemStack item, String name, String... lore) {
        ItemStack out = item == null ? new ItemStack(Material.PAPER) : item;
        ItemMeta meta = out.getItemMeta();
        if (meta != null) {
            meta.setHideTooltip(false);
            meta.setDisplayName(name);
            meta.setLore(List.of(lore));
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
            out.setItemMeta(meta);
        }
        return out;
    }

    /** Adds the bench's own lines under a piece's tooltip, after a gap. */
    private static void addLore(ItemStack item, String... lines) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        List<String> lore = meta.getLore() == null ? new ArrayList<>() : new ArrayList<>(meta.getLore());
        lore.add("");
        lore.addAll(List.of(lines));
        meta.setLore(lore);
        item.setItemMeta(meta);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Page page)) {
            return;
        }
        // nothing moves while the bench is open: the lines are pictures, the bag is what the bench works on
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !page.owner.equals(player.getUniqueId())) {
            return;
        }
        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        BiConsumer<Player, ClickType> action = page.actions.get(event.getSlot());
        if (action != null) {
            Vfx.own(player, "ui.click", 0.5f, 1.0f);
            action.accept(player, event.getClick());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Page) {
            event.setCancelled(true);
        }
    }
}
