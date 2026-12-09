package de.aetherion.items.stash;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.Stash;
import de.aetherion.items.AetherionItems;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The overflow stash behind {@link Stash}: what the game hands a player with a full bag waits here, per player, in
 * {@code stash/<uuid>.yml}, until {@code /stash} takes it out. A note under the compass says so (never chat), again
 * a few seconds after joining while something waits.
 *
 * <p>The menu is one book page: up to 45 stacks, click one to take it, the hopper takes all that fits. A stash holds
 * {@link #MAX_STACKS} stacks; past that an item drops as before (nothing is ever deleted).
 */
public final class OverflowStash implements Stash.Backend, Listener, CommandExecutor {

    private static final int MAX_STACKS = 270;
    private static final int PAGE = 45;
    private static final int TAKE_ALL = 49;
    private static final int PREV = 45;
    private static final int NEXT = 53;
    private static final long NOTE_GAP_MS = 8_000L;

    private final AetherionItems plugin;
    private final File folder;
    private final Map<UUID, List<ItemStack>> stashes = new ConcurrentHashMap<>();
    private final Set<UUID> dirty = new HashSet<>();
    private final Map<UUID, Long> noted = new ConcurrentHashMap<>();

    private static final class Page implements InventoryHolder {
        final int page;
        Inventory inventory;

        Page(int page) {
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public OverflowStash(AetherionItems plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "stash");
    }

    public void start() {
        Stash.backend(this);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::flush, 200L, 200L);
        for (Player player : Bukkit.getOnlinePlayers()) {
            of(player.getUniqueId());
        }
    }

    public void stop() {
        Stash.backend(null);
        flush();
    }

    // ------------------------------------------------------------------ keeping

    @Override
    public boolean keep(Player player, ItemStack item) {
        List<ItemStack> stash = of(player.getUniqueId());
        ItemStack rest = item.clone();
        for (ItemStack held : stash) {
            if (rest.getAmount() <= 0) {
                break;
            }
            if (held.isSimilar(rest) && held.getAmount() < held.getMaxStackSize()) {
                int move = Math.min(rest.getAmount(), held.getMaxStackSize() - held.getAmount());
                held.setAmount(held.getAmount() + move);
                rest.setAmount(rest.getAmount() - move);
            }
        }
        while (rest.getAmount() > 0) {
            if (stash.size() >= MAX_STACKS) {
                dirty.add(player.getUniqueId());
                note(player, true);
                // the stash is full too: only what is left falls, the rest is kept
                org.bukkit.entity.Item dropped = player.getWorld().dropItem(player.getLocation().add(0, 0.2, 0), rest);
                dropped.setOwner(player.getUniqueId());
                return true;
            }
            ItemStack stack = rest.clone();
            stack.setAmount(Math.min(rest.getAmount(), Math.max(1, rest.getMaxStackSize())));
            stash.add(stack);
            rest.setAmount(rest.getAmount() - stack.getAmount());
        }
        dirty.add(player.getUniqueId());
        note(player, false);
        return true;
    }

    /** How many items wait for this player. */
    public int waiting(Player player) {
        int count = 0;
        for (ItemStack item : of(player.getUniqueId())) {
            count += item.getAmount();
        }
        return count;
    }

    private void note(Player player, boolean overfull) {
        long now = System.currentTimeMillis();
        Long last = noted.get(player.getUniqueId());
        if (last != null && now - last < NOTE_GAP_MS) {
            return;
        }
        noted.put(player.getUniqueId(), now);
        boolean german = german(player);
        int count = waiting(player);
        String title = german ? "Ablage" : "Stash";
        String first = overfull
                ? (german ? "§cDie Ablage ist voll. Räum sie leer!" : "§cThe stash is full. Empty it!")
                : (german ? "§7Inventar voll: §f" + count + "§7 Items warten." : "§7Bag full: §f" + count + "§7 items wait.");
        String second = german ? "§e/stash §7holt sie ab." : "§e/stash §7hands them over.";
        boolean shown = false;
        try {
            var legacy = LegacyComponentSerializer.legacySection();
            shown = HudNotes.show(player, BarChrome.Icon.WARN, legacy.deserialize(title), NamedTextColor.GOLD,
                    List.of(legacy.deserialize(first), legacy.deserialize(second)), 160);
        } catch (LinkageError | RuntimeException ignored) {
            // the action bar below says it
        }
        if (!shown) {
            de.aetherion.core.api.ActionBarLane.show(player, first + " §8· " + second, 80);
        }
        player.playSound(player.getLocation(), Sound.ITEM_BUNDLE_INSERT, SoundCategory.PLAYERS, 0.8f, 1.0f);
    }

    // ------------------------------------------------------------------ the menu

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (of(player.getUniqueId()).isEmpty()) {
            de.aetherion.core.api.ActionBarLane.show(player, german(player)
                    ? "§7Deine Ablage ist leer." : "§7Your stash is empty.", 60);
            return true;
        }
        if (args.length > 0 && (args[0].equalsIgnoreCase("all") || args[0].equalsIgnoreCase("alles"))) {
            takeAll(player);
            return true;
        }
        open(player, 0);
        return true;
    }

    private void open(Player player, int page) {
        List<ItemStack> stash = of(player.getUniqueId());
        int pages = Math.max(1, (stash.size() + PAGE - 1) / PAGE);
        int at = Math.max(0, Math.min(page, pages - 1));
        boolean german = german(player);
        Page holder = new Page(at);
        Inventory inventory = Bukkit.createInventory(holder, 54, german ? "Ablage" : "Stash");
        holder.inventory = inventory;
        for (int i = 0; i < PAGE && at * PAGE + i < stash.size(); i++) {
            inventory.setItem(i, stash.get(at * PAGE + i).clone());
        }
        for (int slot = PAGE; slot < 54; slot++) {
            inventory.setItem(slot, ChromePage.spacer());
        }
        inventory.setItem(TAKE_ALL, button(Material.HOPPER, german ? "§aAlles nehmen" : "§aTake all",
                german ? "§7Nimmt, was ins Inventar passt." : "§7Takes what fits into your bag.",
                german ? "§8Klick auf ein Item nimmt nur das." : "§8A click on an item takes just that."));
        if (at > 0) {
            inventory.setItem(PREV, ChromePage.icon(button(Material.ARROW, german ? "§7Zurück" : "§7Back"), ChromePage.PREV));
        }
        if (at < pages - 1) {
            inventory.setItem(NEXT, ChromePage.icon(button(Material.ARROW, german ? "§7Weiter" : "§7Next"), ChromePage.NEXT));
        }
        Map<Integer, ChromePage.Mark> marks = new java.util.HashMap<>();
        ChromePage.block(marks, 0, PAGE - 1, ChromePage.Mark.POCKET);
        marks.put(TAKE_ALL, ChromePage.Mark.SEAL);
        if (at > 0) {
            marks.put(PREV, ChromePage.Mark.BUTTON);
        }
        if (at < pages - 1) {
            marks.put(NEXT, ChromePage.Mark.BUTTON);
        }
        ChromePage.open(player, inventory, ChromePage.Theme.STORAGE, german ? "ABLAGE" : "STASH", marks);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Page holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != event.getInventory()) {
            return;
        }
        int slot = event.getSlot();
        if (slot == TAKE_ALL) {
            takeAll(player);
            reopen(player, holder.page);
            return;
        }
        if (slot == PREV || slot == NEXT) {
            ItemStack clicked = event.getCurrentItem();
            if (clicked != null && clicked.getType() == Material.ARROW) {
                open(player, holder.page + (slot == NEXT ? 1 : -1));
            }
            return;
        }
        if (slot < 0 || slot >= PAGE) {
            return;
        }
        List<ItemStack> stash = of(player.getUniqueId());
        int index = holder.page * PAGE + slot;
        if (index >= stash.size()) {
            return;
        }
        if (take(player, stash, index)) {
            player.playSound(player.getLocation(), Sound.ITEM_BUNDLE_REMOVE_ONE, SoundCategory.PLAYERS, 0.8f, 1.1f);
        } else {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.6f, 0.7f);
        }
        reopen(player, holder.page);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Page) {
            event.setCancelled(true);
        }
    }

    private void reopen(Player player, int page) {
        if (of(player.getUniqueId()).isEmpty()) {
            player.closeInventory();
            return;
        }
        open(player, page);
    }

    /** Moves one stack (or the part that fits) into the bag. True when anything moved. */
    private boolean take(Player player, List<ItemStack> stash, int index) {
        ItemStack held = stash.get(index);
        int before = held.getAmount();
        Map<Integer, ItemStack> rest = player.getInventory().addItem(held.clone());
        int left = 0;
        for (ItemStack item : rest.values()) {
            left += item.getAmount();
        }
        if (left <= 0) {
            stash.remove(index);
        } else {
            held.setAmount(left);
        }
        if (left < before) {
            dirty.add(player.getUniqueId());
            return true;
        }
        return false;
    }

    private void takeAll(Player player) {
        List<ItemStack> stash = of(player.getUniqueId());
        boolean any = false;
        for (int i = 0; i < stash.size();) {
            int size = stash.size();
            any |= take(player, stash, i);
            if (stash.size() == size) {
                i++; // did not fit (or only partly): the next one may be something that stacks
            }
        }
        boolean german = german(player);
        int waiting = waiting(player);
        de.aetherion.core.api.ActionBarLane.show(player, waiting == 0
                ? (german ? "§aAblage geleert." : "§aStash emptied.")
                : any ? (german ? "§7Noch §f" + waiting + "§7 Items in der Ablage." : "§f" + waiting + "§7 items still in the stash.")
                : (german ? "§cKein Platz im Inventar." : "§cNo room in your bag."), 60);
        player.playSound(player.getLocation(), any ? Sound.ITEM_BUNDLE_DROP_CONTENTS : Sound.BLOCK_NOTE_BLOCK_BASS,
                SoundCategory.PLAYERS, 0.8f, 1.0f);
    }

    private static ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) {
                meta.setLore(List.of(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    // ------------------------------------------------------------------ joining, leaving, files

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        of(player.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !of(player.getUniqueId()).isEmpty()) {
                noted.remove(player.getUniqueId());
                note(player, false);
            }
        }, 160L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        save(id);
        stashes.remove(id);
        noted.remove(id);
    }

    /** Player wipe: nothing kept back, in RAM or on disk. */
    public void wipe(UUID id) {
        stashes.remove(id);
        dirty.remove(id);
        noted.remove(id);
        File file = new File(folder, id + ".yml");
        if (file.isFile() && !file.delete()) {
            plugin.getLogger().warning("Stash file of " + id + " could not be removed.");
        }
    }

    private List<ItemStack> of(UUID id) {
        return stashes.computeIfAbsent(id, this::load);
    }

    private List<ItemStack> load(UUID id) {
        List<ItemStack> out = new ArrayList<>();
        File file = new File(folder, id + ".yml");
        if (!file.isFile()) {
            return out;
        }
        try {
            for (Object entry : YamlConfiguration.loadConfiguration(file).getList("items", List.of())) {
                if (entry instanceof ItemStack item && !item.getType().isAir()) {
                    out.add(item);
                }
            }
        } catch (RuntimeException unreadable) {
            plugin.getLogger().warning("Stash of " + id + " could not be read: " + unreadable.getMessage());
        }
        return out;
    }

    private void flush() {
        for (UUID id : new ArrayList<>(dirty)) {
            save(id);
        }
    }

    private void save(UUID id) {
        if (!dirty.remove(id)) {
            return;
        }
        List<ItemStack> stash = stashes.get(id);
        File file = new File(folder, id + ".yml");
        if (stash == null || stash.isEmpty()) {
            if (file.isFile() && !file.delete()) {
                plugin.getLogger().warning("Empty stash file of " + id + " could not be removed.");
            }
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("items", new ArrayList<>(stash));
        try {
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IOException("cannot create " + folder);
            }
            yaml.save(file);
        } catch (IOException failed) {
            dirty.add(id);
            plugin.getLogger().warning("Stash of " + id + " could not be saved: " + failed.getMessage());
        }
    }

    private static boolean german(Player player) {
        try {
            return AetherServices.german(player);
        } catch (LinkageError | RuntimeException ignored) {
            return false;
        }
    }
}
