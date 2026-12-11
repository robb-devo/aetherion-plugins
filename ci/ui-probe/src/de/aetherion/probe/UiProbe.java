package de.aetherion.probe;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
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

import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * CI only (ci/ui-probe/run.sh): shows pages to the one player the test client joins with, logging every page it sends
 * (with the game tick), so the recording can be matched against them.
 *
 * <p>Two modes. <b>Gallery</b> (default): every page title in {@code plugins/UiProbe/samples.txt} - the real skill
 * pages as {@code SkillArtTest} builds them ({@code -Dskilltree.samples=...}; one line {@code <name> <rows> <layout>\t<JSON>})
 * - opened one after the other in a 6-row chest; drive.py takes the client's own screenshot (F2) of each, so the
 * pictures show exactly what the client draws. <b>Transitions</b>
 * ({@code -Duiprobe.anim=true}, run.sh sets it with {@code UI_ANIM=1}): the first harness test, a page from the journal
 * kit's glyphs coloured with the transition roles of AetherionItems/tools/tree_anim.py and answered clicks, to check
 * the open transition in a real client once gen_carrier.WITH_ANIM is on.
 */
public final class UiProbe extends JavaPlugin implements Listener {

    // tree_anim.py: R_VALUES, TICKS, ROLES
    private static final int[] REDS = {65, 66, 67, 68, 71, 72, 73, 83, 84, 86, 87, 89, 92};
    private static final int TICKS = 24000;
    private static final int OUT = 0;
    private static final int GLIDE_IN = 1;
    private static final int GLIDE_OUT = 7;
    private static final int IN_PLATE = 13;
    private static final int WIPE_RIGHT = 14;
    private static final int IN_LATE = 15;
    private static final int WIPE_LEFT = 16;
    private static final int WIPE_DOWN = 17;
    private static final int LAND = 18;

    // kit glyphs (ChromePage / JournalPage / gen_journal_art.py)
    private static final char FRAME_AETHER_6 = (char) (0xE100 + 6);
    private static final char LEAF_6 = (char) (0xE450 + 6);
    private static final int MARK = 0xE200;
    private static final int SEAL = 16;
    private static final int CALL = 0xE4C0;
    private static final Key[] LINE = {
            Key.key("aetherion", "jrn_line_0"), Key.key("aetherion", "jrn_line_1"), Key.key("aetherion", "jrn_line_2"),
            Key.key("aetherion", "jrn_line_3"), Key.key("aetherion", "jrn_line_4"),
    };
    private static final String[] SKILLS = {"Mining", "Combat", "Foraging", "Farming", "Fishing"};

    /** Gallery: ticks each page stays open (drive.py takes its screenshot after about a second). */
    private static final long GALLERY_TICKS = 50L;
    /**
     * Ticks after the join before anything opens: an offline test server makes the client show its "Chat messages can't
     * be verified" toast in the top right for several seconds, over the page (run.sh also halves the toast time).
     */
    private static final long JOIN_TICKS = 300L;
    /** Gallery: ticks between "start" and the first page (drive.py hides the HUD and the hand first, F1). */
    private static final long LEAD_TICKS = 40L;

    private record Sample(String name, int rows, Component title) {
    }

    private final List<Sample> samples = new ArrayList<>();
    private final boolean anim = Boolean.getBoolean("uiprobe.anim");

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        // a still world behind the page: only the page changes between frames (cut_frames.py keeps changed frames)
        for (World world : Bukkit.getWorlds()) {
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            world.setTime(6000L);
            world.setStorm(false);
            world.setThundering(false);
        }
        loadSamples(new File(getDataFolder(), "samples.txt"));
        getLogger().info("[probe] ready " + (anim ? "transitions" : "gallery of " + samples.size()));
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
            }
        } catch (IOException | RuntimeException error) {
            getLogger().warning("[probe] samples unreadable: " + error);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        getLogger().info("[probe] joined " + player.getName());
        if (anim || samples.isEmpty()) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
                getLogger().info("[probe] start");
                openList(player, -1);
            }, JOIN_TICKS);
        } else {
            Bukkit.getScheduler().runTaskLater(this, () -> {
                getLogger().info("[probe] start");
                Bukkit.getScheduler().runTaskLater(this, () -> gallery(player, 0), LEAD_TICKS);
            }, JOIN_TICKS);
        }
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
        Page page = new Page("gallery", index);
        Inventory inv = Bukkit.createInventory(page, sample.rows() * 9, sample.title());
        page.inventory = inv;
        player.openInventory(inv);
        getLogger().info("[probe] gallery " + index + " " + sample.name() + " tick " + tick(player));
        Bukkit.getScheduler().runTaskLater(this, () -> gallery(player, index + 1), GALLERY_TICKS);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Page) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Page page) || !(event.getWhoClicked() instanceof Player p)) {
            return;
        }
        event.setCancelled(true);
        int slot = event.getRawSlot();
        getLogger().info("[probe] click " + page.kind + " slot " + slot + " tick " + tick(p));
        if (page.kind.equals("list") && slot < 45 && slot % 9 >= 1) {
            int row = slot / 9;
            if (row < SKILLS.length) {
                Bukkit.getScheduler().runTask(this, () -> openTree(p, row));
            }
        } else if (page.kind.equals("tree") && slot == 45) {
            Bukkit.getScheduler().runTask(this, () -> openList(p, page.row));
        }
    }

    // ------------------------------------------------------------------------------------------------ pages

    private static final class Page implements InventoryHolder {
        final String kind;
        final int row;
        Inventory inventory;

        Page(String kind, int row) {
            this.kind = kind;
            this.row = row;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static int tick(Player p) {
        return (int) (p.getWorld().getGameTime() % TICKS);
    }

    /** The colour of a glyph with {@code role}, its page sent at {@code tick} (tree_anim.encode). */
    private static TextColor mark(int role, int tick) {
        int n = role * TICKS + tick;
        return TextColor.color(REDS[n >> 16], (n >> 8) & 255, n & 255);
    }

    /** Pack space glyphs (BookPage.space): U+E980 + bit = -2^bit px, U+E990 + bit = +2^bit px. */
    private static String space(int px) {
        StringBuilder out = new StringBuilder();
        char base = px < 0 ? '' : '';
        int left = Math.abs(px);
        for (int bit = 8; bit >= 0; bit--) {
            while (left >= (1 << bit)) {
                out.append((char) (base + bit));
                left -= 1 << bit;
            }
        }
        return out.toString();
    }

    /** Title builder that keeps the pen's x (title x 8 = GUI x 8). */
    private static final class Title {
        final TextComponent.Builder out = Component.text();
        int x = 8;

        Title glyph(int at, char c, int advance, TextColor colour) {
            out.append(Component.text(space(at - x) + c, colour));
            x = at + advance;
            return this;
        }

        Title text(int at, String s, Key font, TextColor colour, int width) {
            out.append(Component.text(space(at - x), NamedTextColor.WHITE));
            out.append(Component.text(s, colour).font(font));
            x = at + width;
            return this;
        }
    }

    private static int width(String s) {
        int w = 0;
        for (char c : s.toCharArray()) {
            w += switch (c) {
                case 'i', '.', ',', ':', ';', '!', '|', '\'' -> 2;
                case 'l', '`' -> 3;
                case 't', 'I', '[', ']', ' ' -> 4;
                case 'f', 'k', '<', '>', '"', '(', ')', '{', '}', '*' -> 5;
                case '@', '~' -> 7;
                default -> 6;
            };
        }
        return w;
    }

    private void listContent(Title t, TextColor colour) {
        for (int r = 0; r < SKILLS.length; r++) {
            t.glyph(6 + 18, (char) (MARK + 32 * r + SEAL), 21, colour);
            String s = SKILLS[r] + "  Lv " + (55 - 9 * r);
            t.text(46, s, LINE[r], colour, width(s));
        }
    }

    private void treeContent(Title t, TextColor colour) {
        for (int c = 2; c <= 8; c += 2) {
            t.glyph(6 + 18 * c, (char) (MARK + 32 + SEAL), 21, colour);
            t.glyph(6 + 18 * c, (char) (MARK + 32 * 4 + SEAL), 21, colour);
        }
    }

    private void openList(Player p, int fromRow) {
        int tick = tick(p);
        Title t = new Title();
        t.glyph(-40, FRAME_AETHER_6, 257, NamedTextColor.WHITE);
        t.glyph(-40, LEAF_6, 257, NamedTextColor.WHITE);
        if (fromRow < 0) {
            listContent(t, NamedTextColor.WHITE);
        } else {
            treeContent(t, mark(WIPE_LEFT, tick));
            listContent(t, mark(WIPE_DOWN, tick));
            t.glyph(2, (char) (CALL + 2), 29, mark(GLIDE_OUT + fromRow, tick));
            t.glyph(6 + 18, (char) (MARK + 32 * fromRow + SEAL), 21, mark(LAND, tick));
        }
        Page page = new Page("list", -1);
        Inventory inv = Bukkit.createInventory(page, 54, t.out.build());
        page.inventory = inv;
        for (int r = 0; r < SKILLS.length; r++) {
            for (int c = 1; c < 9; c++) {
                inv.setItem(9 * r + c, spacer(SKILLS[r], List.of("Level " + (55 - 9 * r), "Click to open the tree")));
            }
        }
        p.openInventory(inv);
        getLogger().info("[probe] open list from " + fromRow + " tick " + tick + " title " + t.out.build().toString().length());
    }

    private void openTree(Player p, int row) {
        int tick = tick(p);
        Title t = new Title();
        t.glyph(-40, FRAME_AETHER_6, 257, NamedTextColor.WHITE);
        t.glyph(-40, LEAF_6, 257, NamedTextColor.WHITE);
        listContent(t, mark(OUT, tick));
        treeContent(t, mark(WIPE_RIGHT, tick));
        t.glyph(2, (char) (CALL + 2), 29, mark(GLIDE_IN + row, tick));
        String head = SKILLS[row] + " tree";
        t.text(46, head, LINE[0], mark(IN_PLATE, tick), width(head));
        String pts = "3 points to spend";
        t.text(60, pts, LINE[4], mark(IN_LATE, tick), width(pts));
        Page page = new Page("tree", row);
        Inventory inv = Bukkit.createInventory(page, 54, t.out.build());
        page.inventory = inv;
        inv.setItem(45, spacer("Back", List.of("Back to the skills")));
        for (int c = 2; c <= 8; c += 2) {
            inv.setItem(9 + c, spacer("Value node", List.of("Rank 0 of 3")));
            inv.setItem(36 + c, spacer("Ability node", List.of("Rank 0 of 3")));
        }
        p.openInventory(inv);
        getLogger().info("[probe] open tree " + row + " tick " + tick);
    }

    private static ItemStack spacer(String name, List<String> lore) {
        ItemStack item = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(7700);
        meta.displayName(Component.text(name, TextColor.color(0xF0C85A)).decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        for (String l : lore) {
            lines.add(Component.text(l, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lines);
        item.setItemMeta(meta);
        return item;
    }
}
