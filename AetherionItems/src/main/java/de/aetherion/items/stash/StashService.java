package de.aetherion.items.stash;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.PlayerDataPart;
import de.aetherion.core.api.Stash;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.CompressedResource;
import de.aetherion.items.economy.ValueLore;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.progress.ProgressionService;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * The Stash (Robb 2026-12-15, in place of the old sacks): every resource of every skill has a shelf here, as many
 * as the category's skill allows (the numbers: {@link StashTable}). Per category a switch says where gathered
 * resources go first: the bag ("Inventar first, dass es halt erst in den Stash geht, wenn man voll ist") or the
 * Stash ("direkt in den Stash ... und erst wenn der voll ist, ins Inventar"). The Recipe Book, quest hand-ins and
 * the red thread's counters take from it after the bag ({@link Stash#count}, {@link Stash#take}).
 *
 * <p>It also keeps the overflow: what the game hands a player with a full bag waits on the Stash's "waiting" page
 * (before 2026-12-15 the overflow stash of its own, {@code /stash}). Everything of a player lives in
 * {@code stash/<uuid>.yml} and travels with the character between backends ({@link #part()}).
 *
 * <p>Main thread only.
 */
public final class StashService implements Stash.Backend {

    /** Where gathered resources of a category go first. */
    public enum Mode { INVENTORY_FIRST, STASH_FIRST }

    /** One player's Stash: the shelves, the switches, and the overflow waiting to be taken. */
    static final class Shelf {
        final Map<String, Integer> stored = new LinkedHashMap<>();
        final Map<String, Mode> modes = new HashMap<>();
        final List<ItemStack> waiting = new ArrayList<>();

        boolean empty() {
            return stored.isEmpty() && modes.isEmpty() && waiting.isEmpty();
        }
    }

    /** Stacks the waiting page keeps; past that an item drops at the player's feet as before. */
    static final int MAX_WAITING_STACKS = 270;
    private static final long NOTE_GAP_MS = 8_000L;
    private static final long GATHER_NOTE_TICKS = 40L;
    private static final java.util.regex.Pattern OLD_SACK = java.util.regex.Pattern.compile(
            "leather_bag|resource_sack|booster_sack|(mining|farming|foraging|fishing)_sack_t[123]");

    private final AetherionItems plugin;
    private final File folder;
    private final StashTable table;
    private final Map<UUID, Shelf> shelves = new HashMap<>();
    private final Set<UUID> dirty = new HashSet<>();
    private final Map<UUID, Long> noted = new HashMap<>();
    private final Map<UUID, Integer> gathered = new HashMap<>();
    private final Map<UUID, String> full = new HashMap<>();
    private final Map<String, ItemStack> icons = new HashMap<>();

    public StashService(AetherionItems plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "stash");
        List<String> problems = new ArrayList<>();
        this.table = StashTable.load(plugin.getResource("stash.yml"), problems);
        problems.forEach(problem -> plugin.getLogger().warning("Stash table: " + problem));
    }

    public void start() {
        Stash.backend(this);
        AetherServices.registerPlayerData(part());
        clearOldSacks();
        Bukkit.getScheduler().runTaskTimer(plugin, this::flush, 200L, 200L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::gatherNotes, GATHER_NOTE_TICKS, GATHER_NOTE_TICKS);
        for (Player player : Bukkit.getOnlinePlayers()) {
            of(player.getUniqueId());
        }
        int entries = table.entries().size();
        plugin.getLogger().info("Stash on: " + table.categories().size() + " categories, " + entries
                + " resources, " + table.base() + " of each at the start.");
    }

    public void stop() {
        Stash.backend(null);
        for (UUID id : new ArrayList<>(shelves.keySet())) {
            dirty.add(id);
        }
        flush();
    }

    public StashTable table() {
        return table;
    }

    // ------------------------------------------------------------------ who has it, how much fits

    /** The Quartermaster has handed this player their Stash. */
    public boolean unlocked(Player player) {
        ProgressionService progress = plugin.progress();
        return player != null && progress != null && progress.has(player, ProgressionService.Flag.STASH);
    }

    public Mode mode(Player player, StashTable.Category category) {
        Mode mode = category == null ? null : of(player.getUniqueId()).modes.get(category.id());
        return mode == null ? Mode.INVENTORY_FIRST : mode;
    }

    public void setMode(Player player, StashTable.Category category, Mode mode) {
        Shelf shelf = of(player.getUniqueId());
        if (mode == null || mode == Mode.INVENTORY_FIRST) {
            shelf.modes.remove(category.id());
        } else {
            shelf.modes.put(category.id(), mode);
        }
        dirty.add(player.getUniqueId());
    }

    public int skillLevel(Player player, StashTable.Category category) {
        try {
            return plugin.getSkills() == null ? 0 : plugin.getSkills().skillLevel(player, category.skill());
        } catch (RuntimeException failed) {
            return 0;
        }
    }

    /** How many of each item of this category fit for this player. */
    public int capacity(Player player, StashTable.Category category) {
        return table.capacity(skillLevel(player, category));
    }

    public int stored(Player player, StashTable.Entry entry) {
        Integer amount = of(player.getUniqueId()).stored.get(entry.key());
        return amount == null ? 0 : amount;
    }

    public int room(Player player, StashTable.Entry entry) {
        return Math.max(0, capacity(player, entry.category()) - stored(player, entry));
    }

    /** Everything stored in a category, counted together. */
    public long total(Player player, StashTable.Category category) {
        long sum = 0;
        for (StashTable.Entry entry : category.entries()) {
            sum += stored(player, entry);
        }
        return sum;
    }

    /** What this player keeps, by key (only what is there). */
    public Map<String, Integer> contents(Player player) {
        return Map.copyOf(of(player.getUniqueId()).stored);
    }

    // ------------------------------------------------------------------ what belongs where

    /** The shelf a stack belongs on, or null (gear, renamed things, Nether-marked finds, anything not listed). */
    public StashTable.Entry match(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return null;
        }
        ItemManager items = plugin.getItemManager();
        String id = items == null ? null : items.getItemId(stack);
        if (id != null) {
            StashTable.Entry entry = table.entry(id);
            return entry != null && entry.custom() ? entry : null;
        }
        if (stack.hasItemMeta()) {
            ItemMeta meta = stack.getItemMeta();
            if (meta != null && (meta.hasDisplayName() || meta.hasEnchants() || meta.hasCustomModelData())) {
                return null;
            }
            if (de.aetherion.items.world.NetherRealm.isMarked(stack)) {
                return null;
            }
        }
        StashTable.Entry entry = table.entry(stack.getType().name());
        return entry != null && !entry.custom() ? entry : null;
    }

    // ------------------------------------------------------------------ in and out

    /**
     * Puts as much of {@code stack} onto its shelf as fits (the Stash must be unlocked). The stack itself is left
     * as it is. Returns how many went in.
     */
    public int deposit(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.getAmount() <= 0 || !unlocked(player)) {
            return 0;
        }
        StashTable.Entry entry = match(stack);
        if (entry == null) {
            return 0;
        }
        int room = room(player, entry);
        int put = Math.min(room, stack.getAmount());
        if (put <= 0) {
            full.put(player.getUniqueId(), entry.key());
            return 0;
        }
        add(player.getUniqueId(), entry.key(), put);
        if (put < stack.getAmount()) {
            full.put(player.getUniqueId(), entry.key());
        }
        return put;
    }

    /** Takes up to {@code amount} of a shelf out; returns how many came out. */
    public int remove(Player player, StashTable.Entry entry, int amount) {
        if (player == null || entry == null || amount <= 0) {
            return 0;
        }
        Shelf shelf = of(player.getUniqueId());
        int have = shelf.stored.getOrDefault(entry.key(), 0);
        int out = Math.min(have, amount);
        if (out <= 0) {
            return 0;
        }
        if (have - out <= 0) {
            shelf.stored.remove(entry.key());
        } else {
            shelf.stored.put(entry.key(), have - out);
        }
        dirty.add(player.getUniqueId());
        return out;
    }

    private void add(UUID id, String key, int amount) {
        Shelf shelf = of(id);
        shelf.stored.merge(key, amount, Integer::sum);
        dirty.add(id);
    }

    /**
     * Gathering, the Stash's turn first: a resource whose category is set to "Stash first" goes onto its shelf as
     * far as it fits. Returns what is left for the bag, or null when nothing is.
     */
    @Override
    public ItemStack first(Player player, ItemStack item) {
        if (player == null || item == null || item.getType().isAir()) {
            return item;
        }
        StashTable.Entry entry = match(item);
        if (entry == null || !unlocked(player) || mode(player, entry.category()) != Mode.STASH_FIRST) {
            return item;
        }
        int put = deposit(player, item);
        if (put <= 0) {
            return item;
        }
        gathered.merge(player.getUniqueId(), put, Integer::sum);
        if (put >= item.getAmount()) {
            return null;
        }
        ItemStack rest = item.clone();
        rest.setAmount(item.getAmount() - put);
        return rest;
    }

    /**
     * Gathering, after the bag: what did not fit into the bag goes onto its shelf as far as it fits (whatever the
     * switch says). Returns what is still left, or null.
     */
    public ItemStack afterBag(Player player, ItemStack leftover) {
        if (player == null || leftover == null || leftover.getType().isAir() || !unlocked(player)) {
            return leftover;
        }
        int put = deposit(player, leftover);
        if (put <= 0) {
            return leftover;
        }
        gathered.merge(player.getUniqueId(), put, Integer::sum);
        if (put >= leftover.getAmount()) {
            return null;
        }
        ItemStack rest = leftover.clone();
        rest.setAmount(leftover.getAmount() - put);
        return rest;
    }

    /**
     * Every item of the bag (hotbar included, armour and off hand left alone) that has a shelf goes onto it as far
     * as it fits; {@code only} keeps it to one category (null: all). Returns how many went in.
     */
    public int putAll(Player player, StashTable.Category only) {
        if (player == null || !unlocked(player)) {
            return 0;
        }
        org.bukkit.inventory.PlayerInventory bag = player.getInventory();
        int total = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = bag.getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            StashTable.Entry entry = match(stack);
            if (entry == null || (only != null && entry.category() != only)) {
                continue;
            }
            int put = deposit(player, stack);
            if (put <= 0) {
                continue;
            }
            total += put;
            if (put >= stack.getAmount()) {
                bag.setItem(slot, null);
            } else {
                ItemStack rest = stack.clone();
                rest.setAmount(stack.getAmount() - put);
                bag.setItem(slot, rest);
            }
        }
        return total;
    }

    /**
     * Up to {@code amount} of a shelf into the bag, as much as the bag takes; only what really went in leaves the
     * shelf. Returns how many moved.
     */
    public int takeOut(Player player, StashTable.Entry entry, int amount) {
        if (player == null || entry == null || amount <= 0) {
            return 0;
        }
        int want = Math.min(stored(player, entry), amount);
        if (want <= 0) {
            return 0;
        }
        ItemStack sample = create(entry, 1);
        if (sample == null) {
            return 0;
        }
        int max = Math.max(1, sample.getMaxStackSize());
        int moved = 0;
        while (moved < want) {
            int chunk = Math.min(max, want - moved);
            ItemStack stack = sample.clone();
            stack.setAmount(chunk);
            int missed = 0;
            for (ItemStack left : player.getInventory().addItem(stack).values()) {
                missed += left.getAmount();
            }
            moved += chunk - missed;
            if (missed > 0) {
                break;
            }
        }
        if (moved > 0) {
            remove(player, entry, moved);
        }
        return moved;
    }

    /** Said above the hotbar with the next round of notes: "+N into your Stash". */
    public void noteGathered(Player player, int amount) {
        if (player != null && amount > 0) {
            gathered.merge(player.getUniqueId(), amount, Integer::sum);
        }
    }

    /** Reads this player's Stash into memory (joining). */
    public void load(Player player) {
        if (player != null) {
            of(player.getUniqueId());
        }
    }

    /** Says the note under the compass when something waits (a few seconds after joining). */
    public void remind(Player player) {
        if (player != null && player.isOnline() && !of(player.getUniqueId()).waiting.isEmpty()) {
            noted.remove(player.getUniqueId());
            note(player, false);
        }
    }

    @Override
    public int count(Player player, String key) {
        StashTable.Entry entry = table.entry(key);
        return player == null || entry == null ? 0 : stored(player, entry);
    }

    @Override
    public int take(Player player, String key, int amount) {
        return remove(player, table.entry(key), amount);
    }

    // ------------------------------------------------------------------ the overflow

    /**
     * The bag is full and the game hands the player something: a resource goes onto its shelf, the rest waits on
     * the waiting page. Past {@link #MAX_WAITING_STACKS} it drops at the player's feet, owned by them.
     */
    @Override
    public boolean keep(Player player, ItemStack item) {
        ItemStack rest = item.clone();
        int shelved = deposit(player, rest);
        if (shelved > 0) {
            rest.setAmount(rest.getAmount() - shelved);
            gathered.merge(player.getUniqueId(), shelved, Integer::sum);
            if (rest.getAmount() <= 0) {
                return true;
            }
        }
        List<ItemStack> waiting = of(player.getUniqueId()).waiting;
        for (ItemStack held : waiting) {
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
            if (waiting.size() >= MAX_WAITING_STACKS) {
                dirty.add(player.getUniqueId());
                note(player, true);
                // the Stash is full too: only what is left falls, the rest is kept
                org.bukkit.entity.Item dropped = player.getWorld().dropItem(player.getLocation().add(0, 0.2, 0), rest);
                dropped.setOwner(player.getUniqueId());
                return true;
            }
            ItemStack stack = rest.clone();
            stack.setAmount(Math.min(rest.getAmount(), Math.max(1, rest.getMaxStackSize())));
            waiting.add(stack);
            rest.setAmount(rest.getAmount() - stack.getAmount());
        }
        dirty.add(player.getUniqueId());
        note(player, false);
        return true;
    }

    /** The stacks waiting for this player (live list: change it through this service only). */
    List<ItemStack> waiting(Player player) {
        return of(player.getUniqueId()).waiting;
    }

    /** How many items wait for this player. */
    public int waitingCount(Player player) {
        int count = 0;
        for (ItemStack item : of(player.getUniqueId()).waiting) {
            count += item.getAmount();
        }
        return count;
    }

    /** Moves one waiting stack (or the part that fits) into the bag. True when anything moved. */
    boolean takeWaiting(Player player, int index) {
        List<ItemStack> waiting = of(player.getUniqueId()).waiting;
        if (index < 0 || index >= waiting.size()) {
            return false;
        }
        ItemStack held = waiting.get(index);
        int before = held.getAmount();
        Map<Integer, ItemStack> rest = player.getInventory().addItem(held.clone());
        int left = 0;
        for (ItemStack item : rest.values()) {
            left += item.getAmount();
        }
        if (left <= 0) {
            waiting.remove(index);
        } else {
            held.setAmount(left);
        }
        if (left < before) {
            dirty.add(player.getUniqueId());
            return true;
        }
        return false;
    }

    /** Everything waiting that fits into the bag. True when anything moved. */
    boolean takeAllWaiting(Player player) {
        List<ItemStack> waiting = of(player.getUniqueId()).waiting;
        boolean any = false;
        for (int i = 0; i < waiting.size();) {
            int size = waiting.size();
            any |= takeWaiting(player, i);
            if (waiting.size() == size) {
                i++; // did not fit (or only partly): the next one may be something that stacks
            }
        }
        return any;
    }

    /** The note under the compass when something lands on the waiting page (never chat). */
    private void note(Player player, boolean overfull) {
        long now = System.currentTimeMillis();
        Long last = noted.get(player.getUniqueId());
        if (last != null && now - last < NOTE_GAP_MS) {
            return;
        }
        noted.put(player.getUniqueId(), now);
        boolean german = german(player);
        int count = waitingCount(player);
        String title = german ? "Vorrat" : "Stash";
        String first = overfull
                ? (german ? "§cDein Vorrat ist voll. Räum ihn leer!" : "§cYour Stash is full. Empty it!")
                : (german ? "§7Inventar voll: §f" + count + "§7 Items warten im Vorrat." : "§7Bag full: §f" + count + "§7 items wait in your Stash.");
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
            ActionBarLane.show(player, first + " §8· " + second, 80);
        }
        player.playSound(player.getLocation(), Sound.ITEM_BUNDLE_INSERT, SoundCategory.PLAYERS, 0.8f, 1.0f);
    }

    /** What gathering put into the Stash, said once every two seconds above the hotbar (never chat). */
    private void gatherNotes() {
        if (gathered.isEmpty() && full.isEmpty()) {
            return;
        }
        Set<UUID> ids = new HashSet<>(gathered.keySet());
        ids.addAll(full.keySet());
        for (UUID id : ids) {
            Integer amount = gathered.remove(id);
            String fullKey = full.remove(id);
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                continue;
            }
            boolean german = german(player);
            StringBuilder line = new StringBuilder();
            if (amount != null && amount > 0) {
                line.append(german ? "§7+§f" + amount + "§7 in deinen Vorrat" : "§7+§f" + amount + "§7 into your Stash");
            }
            StashTable.Entry entry = fullKey == null ? null : table.entry(fullKey);
            if (entry != null && room(player, entry) <= 0 && quietFull(player, fullKey)) {
                if (!line.isEmpty()) {
                    line.append(" §8· ");
                }
                line.append(german ? "§6Fach voll: §f" : "§6Shelf full: §f").append(name(entry, german))
                        .append(" §7(").append(String.format(Locale.US, "%,d", capacity(player, entry.category())))
                        .append(")");
            }
            if (!line.isEmpty()) {
                ActionBarLane.show(player, line.toString(), 50);
            }
        }
    }

    private final Map<UUID, Long> fullSaid = new HashMap<>();

    /** A full shelf is said at most every half minute (a long dig would say it every swing). */
    private boolean quietFull(Player player, String key) {
        long now = System.currentTimeMillis();
        Long last = fullSaid.get(player.getUniqueId());
        if (last != null && now - last < 30_000L) {
            return false;
        }
        fullSaid.put(player.getUniqueId(), now);
        return true;
    }

    // ------------------------------------------------------------------ the items themselves

    /** A fresh stack of a shelf's item, as gathering hands it out (value line included), or null. */
    public ItemStack create(StashTable.Entry entry, int amount) {
        if (entry == null || amount <= 0) {
            return null;
        }
        ItemStack stack;
        if (!entry.custom()) {
            stack = new ItemStack(entry.plain());
        } else {
            stack = CompressedResource.fromId(entry.key());
            if (stack == null && plugin.getCustomItem() != null) {
                stack = plugin.getCustomItem().createById(entry.key());
            }
        }
        if (stack == null || stack.getType().isAir()) {
            return null;
        }
        // the value line gathered items carry, so a stack taken out stacks with them
        if (plugin.getItemValues() != null) {
            ValueLore.apply(stack, plugin.getItemValues());
        }
        stack.setAmount(Math.max(1, Math.min(amount, stack.getMaxStackSize())));
        return stack;
    }

    /** The shelf's picture: the item itself, built once. */
    ItemStack icon(StashTable.Entry entry) {
        ItemStack icon = icons.get(entry.key());
        if (icon == null) {
            icon = entry.custom() ? create(entry, 1) : new ItemStack(entry.plain());
            if (icon == null) {
                icon = new ItemStack(org.bukkit.Material.BARRIER);
            }
            icons.put(entry.key(), icon);
        }
        return icon.clone();
    }

    /** The shelf's name in the player's language: the item's own name, a plain item's from its material. */
    public String name(StashTable.Entry entry, boolean german) {
        if (entry.custom()) {
            ItemStack icon = icon(entry);
            ItemMeta meta = icon.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                String english = meta.getDisplayName().replaceAll("§.", "");
                String translated = german ? de.aetherion.items.item.LoreLocale.germanName(english) : null;
                return translated == null || translated.isBlank() ? english : translated;
            }
        }
        String english = pretty(entry.custom() ? entry.key() : entry.plain().name());
        if (!german) {
            return english;
        }
        String translated = de.aetherion.items.item.LoreLocale.germanName(english);
        return translated == null || translated.isBlank() ? english : translated;
    }

    static String pretty(String raw) {
        StringBuilder out = new StringBuilder();
        for (String part : raw.toLowerCase(Locale.ROOT).split("_")) {
            if (part.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return out.toString();
    }

    /** An item from before the Stash: the old sacks and the leather bag (gone 2026-12-15). */
    public boolean oldSack(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        ItemManager items = plugin.getItemManager();
        String id = items == null ? null : items.getItemId(item);
        return id != null && OLD_SACK.matcher(id.toLowerCase(Locale.ROOT)).matches();
    }

    // ------------------------------------------------------------------ files

    Shelf of(UUID id) {
        return shelves.computeIfAbsent(id, this::load);
    }

    void markDirty(UUID id) {
        dirty.add(id);
    }

    /** Leaving: saved and forgotten. */
    public void forget(UUID id) {
        dirty.add(id);
        save(id);
        shelves.remove(id);
        noted.remove(id);
        gathered.remove(id);
        full.remove(id);
        fullSaid.remove(id);
    }

    /** Player wipe: nothing kept back, in RAM or on disk. */
    public void wipe(UUID id) {
        shelves.remove(id);
        dirty.remove(id);
        noted.remove(id);
        gathered.remove(id);
        full.remove(id);
        fullSaid.remove(id);
        File file = file(id);
        if (file.isFile() && !file.delete()) {
            plugin.getLogger().warning("Stash file of " + id + " could not be removed.");
        }
    }

    private File file(UUID id) {
        return new File(folder, id + ".yml");
    }

    private Shelf load(UUID id) {
        File file = file(id);
        if (!file.isFile()) {
            return new Shelf();
        }
        try {
            return read(YamlConfiguration.loadConfiguration(file));
        } catch (RuntimeException unreadable) {
            plugin.getLogger().warning("Stash of " + id + " could not be read: " + unreadable.getMessage());
            return new Shelf();
        }
    }

    static Shelf read(YamlConfiguration yaml) {
        Shelf shelf = new Shelf();
        for (Object entry : yaml.getList("items", List.of())) {
            if (entry instanceof ItemStack item && !item.getType().isAir()) {
                shelf.waiting.add(item);
            }
        }
        ConfigurationSection stored = yaml.getConfigurationSection("stored");
        if (stored != null) {
            for (String key : stored.getKeys(false)) {
                int amount = stored.getInt(key, 0);
                if (amount > 0) {
                    shelf.stored.put(key.toLowerCase(Locale.ROOT), amount);
                }
            }
        }
        ConfigurationSection modes = yaml.getConfigurationSection("modes");
        if (modes != null) {
            for (String key : modes.getKeys(false)) {
                if ("stash".equalsIgnoreCase(modes.getString(key))) {
                    shelf.modes.put(key.toLowerCase(Locale.ROOT), Mode.STASH_FIRST);
                }
            }
        }
        return shelf;
    }

    static YamlConfiguration write(Shelf shelf) {
        YamlConfiguration yaml = new YamlConfiguration();
        if (!shelf.waiting.isEmpty()) {
            yaml.set("items", new ArrayList<>(shelf.waiting));
        }
        shelf.stored.forEach((key, amount) -> {
            if (amount != null && amount > 0) {
                yaml.set("stored." + key, amount);
            }
        });
        shelf.modes.forEach((category, mode) -> {
            if (mode == Mode.STASH_FIRST) {
                yaml.set("modes." + category, "stash");
            }
        });
        return yaml;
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
        Shelf shelf = shelves.get(id);
        File file = file(id);
        if (shelf == null) {
            return;
        }
        if (shelf.empty()) {
            if (file.isFile() && !file.delete()) {
                plugin.getLogger().warning("Empty stash file of " + id + " could not be removed.");
            }
            return;
        }
        try {
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IOException("cannot create " + folder);
            }
            de.aetherion.core.persist.AtomicYaml.save(write(shelf), file, plugin.getLogger());
        } catch (Exception failed) {
            dirty.add(id);
            plugin.getLogger().warning("Stash of " + id + " could not be saved: " + failed.getMessage());
        }
    }

    /** The old sacks' contents (gone 2026-12-15): no migration before beta, the folder goes. */
    private void clearOldSacks() {
        File sacks = new File(plugin.getDataFolder(), "sacks");
        if (!sacks.exists()) {
            return;
        }
        int[] removed = {0};
        try (var walk = java.nio.file.Files.walk(sacks.toPath())) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    java.nio.file.Files.deleteIfExists(path);
                    removed[0]++;
                } catch (IOException failed) {
                    plugin.getLogger().warning("Old sack data " + path + " could not be removed: " + failed.getMessage());
                }
            });
        } catch (IOException failed) {
            plugin.getLogger().log(Level.WARNING, "Old sack data could not be removed", failed);
            return;
        }
        plugin.getLogger().info("Stash: the old sack data is gone (" + removed[0] + " files).");
    }

    // ------------------------------------------------------------------ between backends

    /** The whole Stash travels with the character (transfer v6): shelves, switches and what waits. */
    PlayerDataPart part() {
        return new PlayerDataPart() {
            @Override
            public String id() {
                return "stash";
            }

            @Override
            public String export(UUID player) {
                Shelf shelf = shelves.get(player);
                if (shelf == null) {
                    shelf = load(player);
                }
                // never blank, not even for an empty Stash: the other backend's copy must follow an emptied one
                YamlConfiguration out = write(shelf);
                out.set("v", 1);
                return out.saveToString();
            }

            @Override
            public void importData(UUID player, String yaml) {
                YamlConfiguration in = new YamlConfiguration();
                if (yaml != null && !yaml.isBlank()) {
                    try {
                        in.loadFromString(yaml);
                    } catch (InvalidConfigurationException unreadable) {
                        plugin.getLogger().warning("Stash of " + player + " arrived unreadable, the local one stays.");
                        return;
                    }
                }
                shelves.put(player, read(in));
                dirty.add(player);
                save(player);
            }
        };
    }

    static boolean german(Player player) {
        try {
            return AetherServices.german(player);
        } catch (LinkageError | RuntimeException ignored) {
            return false;
        }
    }
}
