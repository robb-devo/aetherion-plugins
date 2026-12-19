package de.aetherion.probe;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * CI only (ci/ui-probe/run.sh): shows pages to the one player the test client joins with, logging every page it sends
 * (with the game tick), so the screenshots and the recording can be matched against them.
 *
 * <p>Every page title in {@code plugins/UiProbe/samples.txt} - the real pages as the tests build them
 * ({@code SkillArtTest} with {@code -Dskilltree.samples} and {@code -Dskilltree.motion}; one line
 * {@code <name> <rows> <layout>\t<JSON>}) - is opened one after the other in a chest of its rows; drive.py takes the
 * client's own screenshot (F2) of each once it has settled, so the pictures show exactly what the client draws.
 *
 * <p>Pages that move ({@code move_*}, and the breathing rings of every skill page) carry the tick they were sent in
 * their glyph colours (AetherionItems/tools/tree_anim.py); the samples are built for tick 0, so the probe moves every
 * such colour to the tick it opens the page at ({@code plugins/UiProbe/art.json}, a copy of skilltree-art.json, has
 * the numbers). The recording then shows each transition from its first frame (cut_frames.py cuts them out).
 *
 * <p>Pages named {@code hud_*} are HUD scenes ({@code HudSceneSamplesTest -Dhud.scenes}): no window opens, the title
 * rides on a BLUE boss bar as the HUD carrier's does, and drive.py switches the HUD on (F1) for the screenshot.
 *
 * <p>Pages named {@code tab_*} are the tab list ({@code TabFrameTest -Dtab.samples}): the title's first child goes out
 * as the player list's header, its second as the footer; drive.py shows the HUD and holds Tab for the screenshot.
 *
 * <p>Pages named {@code tip_*} get an item with a tooltip on slot (4, 2); drive.py hovers it for the screenshot.
 *
 * <p>Pages named {@code *wire_*} are sent as their menus send them, unmarked: {@link Wire} switches Core's own
 * PageMotion on for them, with ProtocolLib as on a live server, so the recording shows what the wire does to a page
 * (and the client would be kicked here first if a rewritten packet were wrong).
 */
public final class UiProbe extends JavaPlugin implements Listener {

    /** Ticks each page stays open (drive.py takes its screenshot after about a second). */
    private static final long GALLERY_TICKS = 50L;
    /**
     * Ticks after the join before anything opens: an offline test server makes the client show its "Chat messages can't
     * be verified" toast in the top right for several seconds, over the page (run.sh also halves the toast time).
     */
    private static final long JOIN_TICKS = 300L;
    /** Ticks between "start" and the first page (drive.py hides the HUD and the hand first, F1). */
    private static final long LEAD_TICKS = 40L;

    private record Sample(String name, int rows, Component title) {
    }

    private static final class Page implements InventoryHolder {
        Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final List<Sample> samples = new ArrayList<>();
    /** Icons per page name ("slot:MATERIAL,..."), from the samples' fourth head field. */
    private final java.util.Map<String, String> icons = new java.util.HashMap<>();
    /** A table of moving colours: the reds of moving glyphs, the ticks a start counts in, the number of roles. */
    private record Table(int[] reds, int ticks, int roles) {
    }

    // tree_anim.py (art.json, the skill pages) and journal_anim.py (journal-art.json, the Journal's pages)
    private final List<Table> tables = new ArrayList<>();
    private int ticks = 24000;

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        // a still world behind the page: only the page changes between frames
        for (World world : Bukkit.getWorlds()) {
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            world.setTime(6000L);
            world.setStorm(false);
            world.setThundering(false);
        }
        loadArt(new File(getDataFolder(), "art.json"), "anim", "ring_l", 1);
        loadArt(new File(getDataFolder(), "journal-art.json"), null, "roles", 0);
        loadSamples(new File(getDataFolder(), "samples.txt"));
        getLogger().info("[probe] ready gallery of " + samples.size() + ", " + tables.size() + " tables of moving reds");
    }

    /** One art file: its table under {@code key} (null: the file itself), its role count in {@code rolesKey}. */
    private void loadArt(File file, String key, String rolesKey, int rolesPlus) {
        if (!file.isFile()) {
            return;
        }
        try {
            JsonObject anim = JsonParser.parseString(Files.readString(file.toPath(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
            if (key != null) {
                anim = anim.getAsJsonObject(key);
            }
            JsonArray list = anim.getAsJsonArray("reds");
            int[] reds = new int[list.size()];
            for (int i = 0; i < reds.length; i++) {
                reds[i] = list.get(i).getAsInt();
            }
            ticks = anim.get("ticks").getAsInt();
            tables.add(new Table(reds, ticks, anim.get(rolesKey).getAsInt() + rolesPlus));
        } catch (IOException | RuntimeException error) {
            getLogger().warning("[probe] " + file.getName() + " unreadable: " + error);
        }
    }

    private void loadSamples(File file) {
        if (!file.isFile()) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                int tab = line.indexOf('\t');
                if (tab <= 0) {
                    continue;
                }
                String[] head = line.substring(0, tab).trim().split(" ");
                int rows = head.length > 1 ? Math.max(1, Math.min(6, Integer.parseInt(head[1]))) : 6;
                samples.add(new Sample(head[0], rows, GsonComponentSerializer.gson().deserialize(line.substring(tab + 1))));
                if (head.length > 3 && head[3].startsWith("items=")) {
                    icons.put(head[0], head[3].substring(6));
                }
            }
        } catch (IOException | RuntimeException error) {
            getLogger().warning("[probe] samples unreadable: " + error);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        getLogger().info("[probe] joined " + player.getName());
        Bukkit.getScheduler().runTaskLater(this, () -> {
            getLogger().info("[probe] start");
            Bukkit.getScheduler().runTaskLater(this, () -> gallery(player, 0), LEAD_TICKS);
        }, JOIN_TICKS);
    }

    /** Opens sample {@code index}, then the next one {@link #GALLERY_TICKS} later; logs "gallery done" after the last. */
    private void gallery(Player player, int index) {
        if (!player.isOnline()) {
            return;
        }
        if (index >= samples.size()) {
            player.closeInventory();
            getLogger().info("[probe] gallery done");
            return;
        }
        Sample sample = samples.get(index);
        int tick = (int) (player.getWorld().getGameTime() % ticks);
        if (sample.name().startsWith("hud_")) {
            player.closeInventory();
            net.kyori.adventure.bossbar.BossBar bar = net.kyori.adventure.bossbar.BossBar.bossBar(sample.title(), 0f,
                    net.kyori.adventure.bossbar.BossBar.Color.BLUE, net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS);
            player.showBossBar(bar);
            getLogger().info("[probe] gallery " + index + " " + sample.name() + " tick " + tick);
            Bukkit.getScheduler().runTaskLater(this, () -> {
                player.hideBossBar(bar);
                gallery(player, index + 1);
            }, GALLERY_TICKS);
            return;
        }
        if (sample.name().startsWith("tab_")) {
            player.closeInventory();
            List<Component> parts = sample.title().children();
            player.sendPlayerListHeaderAndFooter(parts.isEmpty() ? Component.empty() : parts.get(0),
                    parts.size() < 2 ? Component.empty() : parts.get(1));
            getLogger().info("[probe] gallery " + index + " " + sample.name() + " tick " + tick);
            Bukkit.getScheduler().runTaskLater(this, () -> {
                player.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
                gallery(player, index + 1);
            }, GALLERY_TICKS);
            return;
        }
        if (sample.name().startsWith("screen_")) {
            // a vanilla screen (the pack's book screens): the server opens it; the player's own inventory and the
            // way out of the written book are the client's (drive.py: E, Escape)
            player.closeInventory();
            try {
                screen(player, sample.name().substring("screen_".length()));
            } catch (RuntimeException | LinkageError error) {
                getLogger().warning("[probe] screen " + sample.name() + ": " + error);
            }
            getLogger().info("[probe] gallery " + index + " " + sample.name() + " tick " + tick);
            Bukkit.getScheduler().runTaskLater(this, () -> gallery(player, index + 1), GALLERY_TICKS);
            return;
        }
        Page page = new Page();
        // a *wire_* page goes out as its menu sends it; Core's PageMotion marks it on the wire (Wire)
        boolean wired = sample.name().contains("wire_");
        wire(wired);
        if (sample.name().startsWith("click_wire_kit")) {
            // a real kit menu of the probe's own (Wire.kit): "_menu" opens it through ChromePage.open, "_back" leaves
            // it open while drive.py clicks the folded corner; the menu answers a click on its Back's own slot
            if (wireOn && sample.name().endsWith("_menu")) {
                try {
                    Wire.kit(this, player);
                } catch (RuntimeException | LinkageError error) {
                    getLogger().warning("[probe] kit menu: " + error);
                }
            }
            getLogger().info("[probe] gallery " + index + " " + sample.name() + " tick " + tick);
            Bukkit.getScheduler().runTaskLater(this, () -> gallery(player, index + 1), GALLERY_TICKS);
            return;
        }
        Inventory inv = Bukkit.createInventory(page, sample.rows() * 9,
                wired ? drawn(sample) : retime(sample.title(), tick));
        page.inventory = inv;
        if (sample.name().startsWith("tip_")) {
            inv.setItem(2 * 9 + 4, tooltip());
        }
        // a page's icons, when its sample names them ("items=slot:MATERIAL,..."): the Beta Journal's pages
        for (String part : icons.getOrDefault(sample.name(), "").split(",")) {
            int colon = part.indexOf(':');
            Material material = colon > 0 ? Material.matchMaterial(part.substring(colon + 1)) : null;
            if (material != null) {
                try {
                    int slot = Integer.parseInt(part.substring(0, colon));
                    if (slot >= 0 && slot < inv.getSize()) {
                        inv.setItem(slot, new ItemStack(material));
                    }
                } catch (NumberFormatException ignored) {
                    // not a slot
                }
            }
        }
        if (wired && sample.name().endsWith("book_opens")) {
            player.closeInventory();    // the book was shut: this page opens it (not one page turning into the next)
        }
        if (wired && wireOn) {
            Wire.open(player, inv, sample.name());      // the home goes out veiled, as its menu sends it
        } else {
            player.openInventory(inv);
        }
        getLogger().info("[probe] gallery " + index + " " + sample.name() + " tick " + tick);
        Bukkit.getScheduler().runTaskLater(this, () -> gallery(player, index + 1), GALLERY_TICKS);
    }

    /** Opens vanilla screen {@code kind} with a few things in it. */
    private void screen(Player player, String kind) {
        org.bukkit.inventory.ItemStack ore = new org.bukkit.inventory.ItemStack(org.bukkit.Material.RAW_IRON, 12);
        org.bukkit.inventory.ItemStack coal = new org.bukkit.inventory.ItemStack(org.bukkit.Material.COAL, 8);
        Page page = new Page();
        Inventory inv = null;
        switch (kind) {
            case "workbench" -> player.openWorkbench(null, true);
            case "enchanting" -> player.openEnchanting(null, true);
            case "stonecutter" -> player.openStonecutter(null, true);
            case "loom" -> player.openLoom(null, true);
            case "grindstone" -> player.openGrindstone(null, true);
            case "smithing" -> player.openSmithingTable(null, true);
            case "cartography" -> player.openCartographyTable(null, true);
            case "chest" -> inv = Bukkit.createInventory(page, 27, Component.text("Chest"));
            case "large_chest" -> inv = Bukkit.createInventory(page, 54, Component.text("Large Chest"));
            case "furnace" -> inv = Bukkit.createInventory(page, org.bukkit.event.inventory.InventoryType.FURNACE);
            case "brewing" -> inv = Bukkit.createInventory(page, org.bukkit.event.inventory.InventoryType.BREWING);
            case "hopper" -> inv = Bukkit.createInventory(page, org.bukkit.event.inventory.InventoryType.HOPPER);
            case "dispenser" -> inv = Bukkit.createInventory(page, org.bukkit.event.inventory.InventoryType.DISPENSER);
            case "shulker" -> inv = Bukkit.createInventory(page, org.bukkit.event.inventory.InventoryType.SHULKER_BOX);
            case "villager" -> {
                org.bukkit.inventory.Merchant merchant = Bukkit.createMerchant(Component.text("Trader"));
                org.bukkit.inventory.MerchantRecipe trade = new org.bukkit.inventory.MerchantRecipe(
                        new org.bukkit.inventory.ItemStack(org.bukkit.Material.BREAD, 3), 12);
                trade.addIngredient(new org.bukkit.inventory.ItemStack(org.bukkit.Material.EMERALD, 2));
                merchant.setRecipes(List.of(trade, trade));
                player.openMerchant(merchant, true);
            }
            case "book" -> player.openBook(net.kyori.adventure.inventory.Book.book(Component.text("Probe"),
                    Component.text("probe"), Component.text("A written book, as the client shows it.\n\n"
                            + "The page is the pack's: parchment in a leather cover, like the Journal.")));
            default -> {
                // "inventory": the player's own, opened by the client
            }
        }
        if (inv != null) {
            page.inventory = inv;
            inv.setItem(0, ore);
            inv.setItem(1, coal);
            player.openInventory(inv);
        }
    }

    /** A page of the wire walk, drawn in this server as its menu draws it (the sample's own title if that fails). */
    private Component drawn(Sample sample) {
        if (wireOn) {
            try {
                return Wire.page(sample.name(), sample.title());
            } catch (RuntimeException | LinkageError error) {
                getLogger().warning("[probe] wire page " + sample.name() + ": " + error);
            }
        }
        return sample.title();
    }

    private boolean wireOn;
    private boolean wireBroken;

    /** Switches the real page motion on for the *wire_* pages and off for the gallery (its pages are marked already). */
    private void wire(boolean on) {
        if (on == wireOn || wireBroken) {
            return;
        }
        try {
            Wire.set(this, on);
            wireOn = on;
            getLogger().info("[probe] wire " + (on ? "on" : "off"));
        } catch (RuntimeException | LinkageError error) {
            wireBroken = true;
            getLogger().warning("[probe] wire unavailable: " + error);
        }
    }

    /** {@code title} with every moving glyph's start moved by {@code now} ticks (the samples are built for tick 0). */
    private Component retime(Component title, int now) {
        Component out = title;
        TextColor colour = title.color();
        if (colour != null) {
            TextColor moved = shift(colour, now);
            if (!moved.equals(colour)) {
                out = out.color(moved);
            }
        }
        List<Component> children = new ArrayList<>();
        for (Component child : title.children()) {
            children.add(retime(child, now));
        }
        return out.children(children);
    }

    private TextColor shift(TextColor colour, int now) {
        for (Table table : tables) {
            int[] reds = table.reds();
            for (int i = 0; i < reds.length; i++) {
                if (reds[i] != colour.red()) {
                    continue;
                }
                int n = i * 65536 + colour.green() * 256 + colour.blue();
                int role = n / table.ticks();
                if (role >= table.roles()) {
                    return colour;
                }
                int moved = role * table.ticks() + (n % table.ticks() + now) % table.ticks();
                return TextColor.color(reds[moved >> 16], (moved >> 8) & 255, moved & 255);
            }
        }
        return colour;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Page) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof Page) {
            event.setCancelled(true);
        }
    }

    /** A node's tooltip as SkillPages writes it (same colours), on the pack's invisible spacer item. */
    private static ItemStack tooltip() {
        TextColor title = TextColor.color(0xF0C85A);
        TextColor body = TextColor.color(0xF2E6C8);
        TextColor soft = TextColor.color(0xA89A86);
        TextColor action = TextColor.color(0xFFD06A);
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(7700);
        meta.displayName(Component.text("Mining Burst", action).decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        lines.add(line("Speed \u00b7 Ability \u00b7 Rank 1 of 3", soft));
        lines.add(line("Every 50 ores, you mine 50% faster for 6 s.", body));
        lines.add(line("Rank 1: 6 s \u00b7 Rank 2: 9 s \u00b7 Rank 3: 12 s", soft));
        lines.add(Component.empty());
        lines.add(line("Click for rank 2 (1 point)", action));
        meta.lore(lines);
        item.setItemMeta(meta);
        return item;
    }

    private static Component line(String text, TextColor colour) {
        return Component.text(text, colour).decoration(TextDecoration.ITALIC, false);
    }
}
