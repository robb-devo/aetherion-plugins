package de.aetherion.guilds.menu;

import de.aetherion.core.api.ChromePage;
import de.aetherion.guilds.AetherionGuilds;
import de.aetherion.guilds.island.IslandHost;
import de.aetherion.guilds.structure.PlacedStructure;
import de.aetherion.guilds.structure.PlacementService;
import de.aetherion.guilds.structure.StructureType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.UUID;

/** Shared bits for the island-highlight menus: one holder type, one click route, the usual item helpers. */
public final class MenuKit {

    private MenuKit() {
    }

    /** A menu that handles its own clicks. */
    public interface Menu {
        void click(Player player, Holder holder, int slot, ClickType click);
    }

    /** A menu that also takes clicks on the player's own inventory below it ({@code slot}: the inventory slot). */
    public interface PackClick {
        void packClick(Player player, Holder holder, int slot, ClickType click);
    }

    public static final class Holder implements InventoryHolder {
        private final Menu menu;
        private final Object context;
        private Inventory inventory;

        public Holder(Menu menu, Object context) {
            this.menu = menu;
            this.context = context;
        }

        public Menu menu() {
            return menu;
        }

        public Object context() {
            return context;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public static Inventory create(Menu menu, Object context, int size, String title) {
        Holder holder = new Holder(menu, context);
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.inventory = inventory;
        ItemStack pane = ChromePage.spacer();
        for (int slot = 0; slot < size; slot++) {
            inventory.setItem(slot, pane.clone());
        }
        return inventory;
    }

    /**
     * The hub look: a dark frame on the top and bottom rows, open space in between (only real choices get a
     * slot). Same holder/click route as {@link #create}.
     */
    public static Inventory framed(Menu menu, Object context, int size, String title) {
        Holder holder = new Holder(menu, context);
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.inventory = inventory;
        ItemStack frame = ChromePage.spacer();
        for (int slot = 0; slot < 9 && slot < size; slot++) {
            inventory.setItem(slot, frame.clone());
            inventory.setItem(size - 9 + slot, frame.clone());
        }
        return inventory;
    }

    /**
     * The one "Pick up" tile every building, machine, belt piece and quarry screen shows: same chest, same name,
     * same rule (click twice, or shift-click once).
     */
    public static ItemStack pickUpTile(String... lines) {
        List<String> lore = new ArrayList<>(List.of(lines));
        lore.add("");
        lore.add("§eClick twice §7to pick it up §8(shift-click: at once)");
        return named(Material.CHEST, "§ePick up", lore);
    }

    private static final java.util.Map<java.util.UUID, Object[]> ARMED = new java.util.HashMap<>();

    /**
     * Pick up asks once more: the first click turns the tile red ("click again"), a second click within four
     * seconds (or any shift-click) confirms. True when this click is the confirming one.
     */
    public static boolean confirmPickUp(Player player, int slot, java.util.UUID target, ClickType click) {
        if (click != null && click.isShiftClick()) {
            ARMED.remove(player.getUniqueId());
            return true;
        }
        long now = System.currentTimeMillis();
        Object[] armed = ARMED.get(player.getUniqueId());
        if (armed != null && target.equals(armed[0]) && now <= (long) armed[1]) {
            ARMED.remove(player.getUniqueId());
            return true;
        }
        ARMED.put(player.getUniqueId(), new Object[]{target, now + 4000L});
        Inventory top = player.getOpenInventory().getTopInventory();
        if (slot >= 0 && slot < top.getSize()) {
            top.setItem(slot, glow(named(Material.CHEST, "§c§lClick again to pick it up",
                    "§7Everything it cost comes back.", "§8Or wait and it stays.")));
        }
        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.9f);
        return false;
    }

    /** A hub tile: glows (and gets a "next" marker) when it is the obvious next thing to do. */
    public static ItemStack tile(Material material, String name, List<String> lore, boolean next) {
        List<String> lines = new ArrayList<>(lore);
        ItemStack item = named(material, next ? name + " §6◆" : name, lines);
        return next ? glow(item) : item;
    }

    public static ItemStack named(Material material, String name, String... lore) {
        return named(material, name, List.of(lore));
    }

    public static ItemStack named(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (!lore.isEmpty()) {
                meta.setLore(new ArrayList<>(lore));
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack decorate(ItemStack base, String name, List<String> lore) {
        ItemStack item = base == null ? new ItemStack(Material.PAPER) : base.clone();
        item.setAmount(1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(new ArrayList<>(lore));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack glow(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    // ------------------------------------------------------------------------------------------------ the call

    private static MenuCall calls;
    /** The Journal's blink (AetherionItems JournalMenu.startPulse): the glint flips every 8 ticks. */
    private static final long PULSE_TICKS = 8L;
    private static final Map<UUID, BukkitTask> PULSES = new HashMap<>();

    /** Wired once at enable (AetherionGuilds): what the island wants clicked now. */
    public static void attachCalls(MenuCall menuCall) {
        calls = menuCall;
    }

    /** The island's one wanted click for this viewer (NONE before the wiring). */
    public static MenuCall.Want want(Player player, IslandHost host) {
        return calls == null ? MenuCall.Want.NONE : calls.want(player, host);
    }

    /** What a "Build Tool" tile hands over (null: the tool picks, as before). */
    public static PlacementService.Part wantedPart(Player player, IslandHost host) {
        return calls == null ? null : calls.handOver(player, host);
    }

    /**
     * True while Corin waits for this owner to switch the Build Tool by hand (MenuCall.toolLesson): the tool rack,
     * /island build and the Hub's Mill tile hand over the Belt then, like the Build Tool tiles.
     */
    public static boolean toolLesson(Player player, IslandHost host) {
        return calls != null && calls.toolLesson(player, host);
    }

    /** The building a grow goal means (Loft, Warehouse), or null. */
    public static PlacedStructure growTarget(IslandHost host, StructureType type) {
        return calls == null ? null : calls.growTarget(host, type);
    }

    /**
     * Marks {@code slot} the way the Journal marks a lesson's tile: Core's call ring round it, the glint, a ◆ after
     * the name and {@code why} on top of the lore (null: the tile says it already). ChromePage.open draws the ring,
     * so this runs before it. An empty slot, a filler or -1 is left alone.
     */
    public static void call(Inventory inventory, int slot, String why) {
        if (inventory == null || slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        ItemStack item = inventory.getItem(slot);
        if (item == null || item.getType().isAir() || ChromePage.isFiller(item)) {
            return;
        }
        item = item.clone();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String name = meta.hasDisplayName() ? meta.getDisplayName() : "";
            if (!name.contains("◆")) {
                meta.setDisplayName(name + " §6◆");
            }
            if (why != null && !why.isBlank()) {
                List<String> lines = wrap("§f" + why.replace("§7", "§8"), 34);
                List<String> lore = new ArrayList<>();
                lore.add("§6◆ " + lines.get(0));
                lore.addAll(lines.subList(1, lines.size()));
                lore.add("");
                if (meta.hasLore()) {
                    lore.addAll(meta.getLore());
                }
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        inventory.setItem(slot, ChromePage.call(item));
    }

    /**
     * The called tile blinks while this page stays open (call right after ChromePage.open). One blink per player:
     * a new page stops the old one, and it stops itself once the page closes or changes or the player is gone.
     */
    public static void pulse(Player player, Inventory inventory) {
        if (player == null || inventory == null) {
            return;
        }
        stopPulse(player);
        AetherionGuilds plugin = AetherionGuilds.getInstance();
        SortedSet<Integer> called = ChromePage.calls(inventory);
        if (plugin == null || called.isEmpty()) {
            return;
        }
        int slot = called.first();
        InventoryHolder holder = inventory.getHolder();
        boolean[] on = {true};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            ItemStack item = inventory.getItem(slot);
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder() != holder
                    || !ChromePage.called(item)) {
                stopPulse(player);
                return;
            }
            ItemMeta meta = item.getItemMeta(); // called() saw the meta
            on[0] = !on[0];
            meta.setEnchantmentGlintOverride(on[0]);
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
        }, PULSE_TICKS, PULSE_TICKS);
        PULSES.put(player.getUniqueId(), task);
    }

    /** Stops the player's blink (a new page, the page gone, quitting). */
    public static void stopPulse(Player player) {
        if (player == null) {
            return;
        }
        BukkitTask task = PULSES.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    /** Stops every blink (the plugin goes down). */
    public static void stopPulses() {
        PULSES.values().forEach(BukkitTask::cancel);
        PULSES.clear();
    }

    /**
     * {@code text} in lines of about {@code width} visible characters (colour codes don't count); a line goes on in
     * the colour the one before it ended in.
     */
    private static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        String colour = "";
        int visible = 0;
        for (String word : text.split(" ")) {
            int length = word.replaceAll("§.", "").length();
            if (visible > 0 && visible + 1 + length > width) {
                out.add(line.toString());
                line = new StringBuilder(colour);
                visible = 0;
            }
            if (visible > 0) {
                line.append(' ');
                visible++;
            }
            line.append(word);
            visible += length;
            int code = word.lastIndexOf('§');
            if (code >= 0 && code + 1 < word.length()) {
                colour = word.substring(code, code + 2);
            }
        }
        out.add(line.toString());
        return out;
    }
}
