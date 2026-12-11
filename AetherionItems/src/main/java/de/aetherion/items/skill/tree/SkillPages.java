package de.aetherion.items.skill.tree;

import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.InventoryVeil;
import de.aetherion.core.exile.Say;
import de.aetherion.items.skill.AetherSkill.Category;
import de.aetherion.items.skill.SkillProgression;
import de.aetherion.items.skill.SkillService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Journal › Skills: the six skills down the left of a full-window page, a click opens that skill's tree on the same
 * page (the window stays open, the cursor stays where it is). Nodes are learned with a click, a tree is reset with two.
 *
 * <p>Everything is drawn into the title by {@link SkillArt}; the slots hold blank items that only carry the tooltips,
 * the inventory rows under the chest included ({@link InventoryVeil}). Every click is cancelled: nothing on these pages
 * is an item to take. Feedback is the page itself (the node's seal pops and a third of its ring turns gold) and a
 * sound; why something can't be done is in its tooltip.
 *
 * <p>The pages move ({@link SkillArt.Motion}): the list's lines come down the page, a click lets the skill's item
 * glide to the emblem's place and the tree grow out of it to the right, back folds it in again. A lesson that sends
 * the player here ({@code journalCall}: tile SKILLS, the skill as focus) is marked with the Journal's call: round that
 * skill's seal on the list, round the first node that can be learned in its tree.
 */
public final class SkillPages implements Listener {

    /** Where the back seal of the list returns to. */
    public enum Origin { JOURNAL, CODEX, NONE }

    /** Ticks a reset stays armed after its first click. */
    private static final long ARM_MILLIS = 6_000L;

    /**
     * Ticks after which a page that moved is drawn again, still. A moving glyph's colour holds the tick its page was
     * sent, counted in the 20 minutes the client's shader clock runs before it starts over; a page left open that long
     * would play its opening again.
     */
    private static final long SETTLE_TICKS = 6_000L;

    /** What a redraw shows happening. */
    private enum Move { STILL, OPENS, TO_TREE, TO_LIST, LEARNED }

    private static final TextColor TITLE = TextColor.color(0xF0C85A);
    private static final TextColor BODY = TextColor.color(0xF2E6C8);
    private static final TextColor SOFT = TextColor.color(0xA8, 0x9A, 0x86);
    private static final TextColor ACTION = TextColor.color(0xFF, 0xD0, 0x6A);
    private static final TextColor DENY = TextColor.color(0xE0, 0x8A, 0x6A);

    /** The open page of one player: the list ({@code skill == null}) or one tree. */
    static final class Page implements InventoryHolder {
        final UUID owner;
        final Origin origin;
        Inventory inventory;
        Category skill;
        long armedUntil;
        /** What was drawn last: the page a transition leaves. */
        SkillArt.ListView list;
        SkillArt.TreeView tree;
        /** Counts the draws, so a late redraw knows whether it is still about the same picture. */
        int drawn;

        Page(UUID owner, Origin origin) {
            this.owner = owner;
            this.origin = origin;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final JavaPlugin plugin;
    private final SkillService skills;
    private Consumer<Player> journal = player -> player.closeInventory();
    private Consumer<Player> codex = player -> player.closeInventory();

    public SkillPages(JavaPlugin plugin, SkillService skills) {
        this.plugin = plugin;
        this.skills = skills;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /** Where "back" from the list goes: the journal (Manager) and the Codex hub. */
    public void setBackTargets(Consumer<Player> journal, Consumer<Player> codex) {
        if (journal != null) {
            this.journal = journal;
        }
        if (codex != null) {
            this.codex = codex;
        }
    }

    // ------------------------------------------------------------------------------------------------ opening

    /** Opens the skills list (from the journal). */
    public void open(Player player) {
        open(player, Origin.JOURNAL);
    }

    public void open(Player player, Origin origin) {
        if (player == null) {
            return;
        }
        Page page = current(player);
        if (page == null) {
            page = new Page(player.getUniqueId(), origin == null ? Origin.NONE : origin);
        }
        page.skill = null;
        page.armedUntil = 0L;
        show(player, page, Move.OPENS, null);
    }

    /** Opens one skill's tree straight away (its back seal leads to the list). */
    public void openTree(Player player, Category skill, Origin origin) {
        if (player == null || skill == null || !SkillTrees.ORDER.contains(skill)) {
            return;
        }
        Page page = current(player);
        if (page == null) {
            page = new Page(player.getUniqueId(), origin == null ? Origin.NONE : origin);
        }
        page.skill = skill;
        page.armedUntil = 0L;
        show(player, page, Move.OPENS, null);
    }

    private static Page current(Player player) {
        Inventory top = player.getOpenInventory().getTopInventory();
        return top != null && top.getHolder() instanceof Page page && page.owner.equals(player.getUniqueId())
                ? page : null;
    }

    /**
     * Draws {@code page}: in the open window when it is already showing a skill page, else in a new one.
     *
     * @param move    what the player sees happen
     * @param learned the node that got a rank (LEARNED)
     */
    private void show(Player player, Page page, Move move, TreeNode learned) {
        boolean german = Say.german(player);
        boolean inPlace = current(player) == page && page.inventory != null && InventoryVeil.veiled(player);
        long tick = player.getWorld().getGameTime();
        int row = page.skill == null ? -1 : SkillTrees.ORDER.indexOf(page.skill);
        Category called = called(player);
        ItemStack[] top = new ItemStack[54];
        ItemStack[] lower = new ItemStack[InventoryVeil.LOWER_SLOTS];
        Component title;
        SkillArt.Motion motion;
        if (page.skill == null) {
            int from = page.tree == null ? -1 : SkillTrees.ORDER.indexOf(page.tree.skill());
            motion = move == Move.TO_LIST && inPlace && from >= 0 ? SkillArt.Motion.treeToList(from, page.tree, tick)
                    : move == Move.STILL ? SkillArt.Motion.still(tick) : SkillArt.Motion.listOpens(tick);
            SkillArt.ListView view = listPage(player, german, page, top, lower);
            title = SkillArt.list(view, motion, called == null ? -1 : SkillTrees.ORDER.indexOf(called));
            page.list = view;
            page.tree = null;
        } else {
            motion = move == Move.TO_TREE && inPlace && page.list != null && row >= 0
                    ? SkillArt.Motion.listToTree(row, page.list, tick)
                    : move == Move.LEARNED && learned != null ? SkillArt.Motion.learned(learned, tick)
                    : move == Move.STILL ? SkillArt.Motion.still(tick) : SkillArt.Motion.treeGrows(tick);
            SkillArt.TreeView view = treePage(player, german, page, top, lower);
            TreeNode wanted = null;
            if (called == page.skill) {
                for (SkillArt.NodeView node : view.nodes()) {
                    if (node.look() == SkillArt.Look.READY_0 || node.look() == SkillArt.Look.READY_1
                            || node.look() == SkillArt.Look.READY_2) {
                        wanted = node.node();
                        break;
                    }
                }
            }
            title = SkillArt.tree(view, motion, wanted);
            page.tree = view;
            page.list = null;
        }
        int stamp = ++page.drawn;
        if (motion.kind() != SkillArt.Motion.Kind.STILL) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (page.drawn == stamp && player.isOnline() && current(player) == page) {
                    show(player, page, Move.STILL, null);
                }
            }, SETTLE_TICKS);
        }
        if (inPlace) {
            page.inventory.setContents(top);
            InventoryVeil.lower(player, lower);
            InventoryVeil.retitle(player, title);
            return;
        }
        Inventory inventory = Bukkit.createInventory(page, 54, title);
        inventory.setContents(top);
        page.inventory = inventory;
        InventoryVeil.open(player, inventory, lower);
    }

    /** The skill a lesson sends the player to right now (the Journal's call: tile SKILLS, the skill as focus), or null. */
    private static Category called(Player player) {
        try {
            de.aetherion.core.api.QuestProgressAccess quests = de.aetherion.core.api.AetherServices.quests();
            de.aetherion.core.api.QuestProgressAccess.JournalCall call = quests == null ? null : quests.journalCall(player);
            if (call == null || call.focus() == null || !"SKILLS".equalsIgnoreCase(call.tile())) {
                return null;
            }
            for (Category skill : SkillTrees.ORDER) {
                if (skill.name().equalsIgnoreCase(call.focus().trim()) || skill.key().equalsIgnoreCase(call.focus().trim())) {
                    return skill;
                }
            }
        } catch (LinkageError | RuntimeException ignored) {
            // an older quest service or Core: no call on the pages
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------ the list

    private SkillArt.ListView listPage(Player player, boolean german, Page page, ItemStack[] top, ItemStack[] lower) {
        List<SkillArt.Row> rows = new ArrayList<>();
        List<Category> order = SkillTrees.ORDER;
        for (int i = 0; i < order.size(); i++) {
            Category skill = order.get(i);
            int level = skills.skillLevel(player, skill);
            boolean open = skills.treeOpen(player, skill);
            int free = open ? skills.treeFree(player, skill) : 0;
            double share = level >= SkillProgression.MAX_LEVEL ? 1.0d
                    : skills.skillXp(player, skill) / (double) Math.max(1, SkillProgression.xpToNext(level));
            rows.add(new SkillArt.Row(name(skill, german), "Lv " + level, points(free, german), share, open,
                    german ? "im Dungeon" : "in a dungeon"));
            ItemStack tip = rowTip(player, german, skill, level, open, free);
            int row = SkillArt.listRow(i);
            for (int column = 0; column < 9; column++) {
                put(top, lower, SkillArt.rawSlot(row, column), tip);
            }
        }
        put(top, lower, SkillArt.backSlot(), tip(german ? "Zurück" : "Back", List.of(line(
                page.origin == Origin.CODEX ? (german ? "Zum Codex" : "To the Codex")
                        : german ? "Zu deinem Journal" : "To your journal", SOFT))));
        return new SkillArt.ListView(german,
                List.of(german ? "Sammeln" : "Gathering", german ? "Kämpfen" : "Fighting"),
                german ? "Alle 3 Level ein Punkt" : "A point every 3 levels", rows);
    }

    private ItemStack rowTip(Player player, boolean german, Category skill, int level, boolean open, int free) {
        List<Component> lore = new ArrayList<>();
        if (!open) {
            lore.add(line(german ? "Dein erster Dungeon öffnet diesen Baum." : "Your first dungeon opens this tree.", SOFT));
            return tip(name(skill, german), lore);
        }
        if (level >= SkillProgression.MAX_LEVEL) {
            lore.add(line(german ? "Höchstes Level" : "Highest level", SOFT));
        } else {
            NumberFormat format = NumberFormat.getIntegerInstance(german ? Locale.GERMAN : Locale.ENGLISH);
            lore.add(line(format.format(skills.skillXp(player, skill)) + " / "
                    + format.format(SkillProgression.xpToNext(level)) + " XP "
                    + (german ? "bis " : "to ") + (level + 1), SOFT));
        }
        lore.add(line((german ? "Level-Bonus: " : "Level bonus: ") + SkillTrees.levelBonusLine(skill, level, german), BODY));
        if (free > 0) {
            lore.add(line(free + (german ? (free == 1 ? " Punkt zu vergeben" : " Punkte zu vergeben")
                    : (free == 1 ? " point to spend" : " points to spend")), ACTION));
        }
        if (level < SkillProgression.MAX_LEVEL) {
            lore.add(line((german ? "Nächster Punkt bei " : "Next point at ") + name(skill, german) + " "
                    + SkillTrees.nextPointLevel(level), SOFT));
        }
        lore.add(line(german ? "Klick öffnet den Baum" : "Click to open the tree", ACTION));
        return tip(name(skill, german) + " · Level " + level, lore);
    }

    // ------------------------------------------------------------------------------------------------ a tree

    private SkillArt.TreeView treePage(Player player, boolean german, Page page, ItemStack[] top, ItemStack[] lower) {
        Category skill = page.skill;
        int level = skills.skillLevel(player, skill);
        boolean open = skills.treeOpen(player, skill);
        int free = open ? skills.treeFree(player, skill) : 0;
        int spent = skills.treeSpent(player, skill);
        List<SkillArt.NodeView> nodes = new ArrayList<>();
        for (TreeNode node : TreeNode.of(skill)) {
            int rank = skills.treeRank(player, node);
            SkillTrees.Check check = skills.treeCheck(player, node);
            SkillArt.Look look = SkillArt.Look.of(rank, check);
            SkillArt.Line line = rank > 0 ? SkillArt.Line.LIT
                    : open && level >= SkillTrees.tierLevel(node.tier()) ? SkillArt.Line.OPEN : SkillArt.Line.LOCKED;
            nodes.add(new SkillArt.NodeView(node, look, line));
            put(top, lower, SkillArt.nodeSlot(node), nodeTip(player, german, node, rank, check, level));
        }
        boolean armed = page.armedUntil > System.currentTimeMillis();
        SkillArt.Reset reset = spent <= 0 ? SkillArt.Reset.OFF : armed ? SkillArt.Reset.ARMED : SkillArt.Reset.ON;
        put(top, lower, SkillArt.backSlot(), tip(german ? "Zurück" : "Back",
                List.of(line(german ? "Zu den Skills" : "To the skills", SOFT))));
        put(top, lower, SkillArt.resetSlot(), resetTip(player, german, skill, spent, reset));
        List<String> tiers = new ArrayList<>();
        List<Boolean> tiersOpen = new ArrayList<>();
        for (int tier = 2; tier <= 5; tier++) {
            tiers.add("Lv " + SkillTrees.tierLevel(tier));
            tiersOpen.add(open && level >= SkillTrees.tierLevel(tier));
        }
        boolean trunkLit = skills.treeRank(player, TreeNode.emblemOf(skill)) > 0;
        return new SkillArt.TreeView(skill, german, "Level " + level, points(free, german), free > 0,
                nodes, trunkLit, SkillTrees.lanes(skill, german), tiers, tiersOpen, reset);
    }

    private ItemStack nodeTip(Player player, boolean german, TreeNode node, int rank, SkillTrees.Check check, int level) {
        List<Component> lore = new ArrayList<>();
        String kind = node.emblem() ? "Emblem" : node.ability() ? (german ? "Fähigkeit" : "Ability")
                : (german ? "Wert" : "Value");
        String where = node.emblem() ? "" : SkillTrees.lane(node, german) + " · ";
        lore.add(line(where + kind + " · " + (german ? "Rang " : "Rank ") + rank + (german ? " von " : " of ")
                + TreeNode.RANKS, SOFT));
        lore.add(line(node.sentence(Math.max(1, rank), german), BODY));
        Component ranks = ranksLine(node, rank, german);
        if (ranks != null) {
            lore.add(ranks);
        }
        String place = whereLine(node, german);
        if (place != null) {
            lore.add(line(place, SOFT));
        }
        if (node.emblem()) {
            lore.add(line((german ? "Level-Bonus: " : "Level bonus: ")
                    + SkillTrees.levelBonusLine(node.skill(), level, german), BODY));
        }
        lore.add(Component.empty());
        lore.add(reason(node, rank, check, level, german));
        TextColor colour = switch (SkillArt.Look.of(rank, check)) {
            case MAXED -> TITLE;
            case READY_0, READY_1, READY_2 -> ACTION;
            case LOCKED -> SOFT;
            default -> BODY;
        };
        return tip(Component.text(node.title(), colour), lore);
    }

    /** "Rank 1: 6 s · Rank 2: 9 s · Rank 3: 12 s", the rank the player has in the body colour. */
    private static Component ranksLine(TreeNode node, int rank, boolean german) {
        TextComponent.Builder out = Component.text();
        int shown = 0;
        for (int r = 1; r <= TreeNode.RANKS; r++) {
            double value = node.value(r);
            if (value == 0.0d) {
                continue;
            }
            if (shown++ > 0) {
                out.append(Component.text(" · ", SOFT));
            }
            out.append(Component.text((german ? "Rang " : "Rank ") + r + ": " + node.format(value, german),
                    r == rank ? BODY : SOFT));
        }
        return shown < 2 ? null : out.build().decoration(TextDecoration.ITALIC, false);
    }

    private static String whereLine(TreeNode node, boolean german) {
        String tool = tool(node.skill(), german);
        return switch (node.where()) {
            case ANYWHERE -> null;
            case TOOL -> german ? "Zählt mit " + tool + " in der Hand." : "Counts with " + tool + " in your hand.";
            case DARK -> german ? "Mit " + tool + ", in Höhlen oder nach Einbruch der Nacht."
                    : "With " + tool + ", in caves or after dark.";
            case LULLVEINS -> german ? "Mit " + tool + ", in den Lullveins." : "With " + tool + ", in the Lullveins.";
            case FARM_ISLE -> german ? "Mit " + tool + ", auf der Farming-Insel." : "With " + tool + ", on the Farming Isle.";
            case FISH_ISLE -> german ? "Mit " + tool + ", auf der Fishing-Insel." : "With " + tool + ", on the Fishing Isle.";
            case DUNGEON -> german ? "In Dungeons." : "Inside dungeons.";
            case AIR -> german ? "Aus im Hub, in Morningbell, Dungeons, im Exil, in Bosskämpfen, auf Sprungfeldern und Ritten."
                    : "Off in the hub, Morningbell, dungeons, the Exile, boss fights, on jump pads and rides.";
        };
    }

    private static String tool(Category skill, boolean german) {
        return switch (skill) {
            case MINING -> german ? "einer Spitzhacke" : "a pickaxe";
            case FORAGING -> german ? "einer Axt" : "an axe";
            case FARMING -> german ? "einer Hacke" : "a hoe";
            case FISHING -> german ? "einer Angel" : "a rod";
            default -> german ? "der Waffe" : "your weapon";
        };
    }

    private static Component reason(TreeNode node, int rank, SkillTrees.Check check, int level, boolean german) {
        Category skill = node.skill();
        return switch (check) {
            case OK -> line((german ? "Klick für Rang " : "Click for rank ") + (rank + 1)
                    + (german ? " (1 Punkt)" : " (1 point)"), ACTION);
            case MAXED -> line(german ? "Gemeistert" : "Mastered", TITLE);
            case TREE_CLOSED -> line(german ? "Dein erster Dungeon öffnet diesen Baum." : "Your first dungeon opens this tree.", DENY);
            case TIER -> line((german ? "Öffnet bei " : "Opens at ") + name(skill, german) + " "
                    + SkillTrees.tierLevel(node.tier()), DENY);
            case PATH -> line((german ? "Braucht zuerst einen Rang in " : "Needs a rank in ")
                    + (node.parent() == null ? "" : node.parent().title()) + (german ? "" : " first"), DENY);
            case POINTS -> line(level >= SkillProgression.MAX_LEVEL
                    ? (german ? "Kein freier Punkt" : "No free point")
                    : (german ? "Kein freier Punkt · nächster bei " : "No free point · next at ") + name(skill, german)
                    + " " + SkillTrees.nextPointLevel(level), DENY);
        };
    }

    private ItemStack resetTip(Player player, boolean german, Category skill, int spent, SkillArt.Reset reset) {
        if (reset == SkillArt.Reset.OFF) {
            return tip(german ? "Nichts zurückzusetzen" : "Nothing to reset",
                    List.of(line(german ? "In diesem Baum steckt noch kein Punkt." : "No point is spent in this tree yet.", SOFT)));
        }
        long cost = skills.treeResetCost(player, skill);
        List<Component> lore = new ArrayList<>();
        lore.add(line(german ? "Alle " + spent + " Punkte kommen zurück." : "All " + spent + " points come back.", BODY));
        lore.add(line(cost <= 0 ? (german ? "Das erste Zurücksetzen ist kostenlos." : "The first reset is free.")
                : (german ? "Kostet " + cost + " Münzen." : "Costs " + cost + " coins."), SOFT));
        if (reset == SkillArt.Reset.ARMED) {
            return tip(Component.text(german ? "Noch einmal klicken zum Zurücksetzen" : "Click again to reset", ACTION), lore);
        }
        lore.add(line(german ? "Klicken, dann noch einmal klicken." : "Click, then click again.", ACTION));
        return tip(german ? "Baum zurücksetzen" : "Reset this tree", lore);
    }

    // ------------------------------------------------------------------------------------------------ clicks

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Page page)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !page.owner.equals(player.getUniqueId())) {
            return;
        }
        int slot = event.getRawSlot();
        if (page.skill == null) {
            clickList(player, page, slot);
        } else {
            clickTree(player, page, slot);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Page) {
            event.setCancelled(true);
        }
    }

    private void clickList(Player player, Page page, int slot) {
        if (slot == SkillArt.backSlot()) {
            sound(player, Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.0f);
            switch (page.origin) {
                case JOURNAL -> journal.accept(player);
                case CODEX -> codex.accept(player);
                case NONE -> player.closeInventory();
            }
            return;
        }
        int index = SkillArt.listIndexAt(slot);
        if (index < 0 || index >= SkillTrees.ORDER.size()) {
            return;
        }
        Category skill = SkillTrees.ORDER.get(index);
        if (!skills.treeOpen(player, skill)) {
            deny(player);
            return;
        }
        sound(player, Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.15f);
        page.skill = skill;
        page.armedUntil = 0L;
        show(player, page, Move.TO_TREE, null);
    }

    private void clickTree(Player player, Page page, int slot) {
        Category skill = page.skill;
        if (slot == SkillArt.backSlot()) {
            sound(player, Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 0.9f);
            page.skill = null;
            page.armedUntil = 0L;
            show(player, page, Move.TO_LIST, null);
            return;
        }
        if (slot == SkillArt.resetSlot()) {
            clickReset(player, page, skill);
            return;
        }
        TreeNode node = SkillArt.nodeAt(skill, slot);
        if (node == null) {
            return;
        }
        boolean wasArmed = page.armedUntil > 0L;
        page.armedUntil = 0L;
        SkillTrees.Check check = skills.learn(player, node);
        if (check != SkillTrees.Check.OK) {
            deny(player);
            if (wasArmed) {
                show(player, page, Move.STILL, null);
            }
            return;
        }
        int rank = skills.treeRank(player, node);
        if (rank >= TreeNode.RANKS) {
            sound(player, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.9f, 1.3f);
            sound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.35f, 1.6f);
        } else {
            sound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 0.9f + 0.15f * rank);
            sound(player, Sound.ITEM_BOOK_PAGE_TURN, 0.4f, 1.4f);
        }
        show(player, page, Move.LEARNED, node);
    }

    private void clickReset(Player player, Page page, Category skill) {
        if (skills.treeSpent(player, skill) <= 0) {
            deny(player);
            return;
        }
        long now = System.currentTimeMillis();
        if (page.armedUntil < now) {
            page.armedUntil = now + ARM_MILLIS;
            sound(player, Sound.BLOCK_CHAIN_PLACE, 0.8f, 0.9f);
            show(player, page, Move.STILL, null);
            return;
        }
        page.armedUntil = 0L;
        SkillService.ResetResult result = skills.resetTree(player, skill);
        if (result == SkillService.ResetResult.DONE) {
            sound(player, Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 0.7f);
            sound(player, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.6f, 1.2f);
            show(player, page, Move.OPENS, null);
            return;
        }
        deny(player);
        show(player, page, Move.STILL, null);
    }

    private static void deny(Player player) {
        sound(player, Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.5f, 0.8f);
    }

    private static void sound(Player player, Sound sound, float volume, float pitch) {
        player.playSound(player.getLocation(), sound, SoundCategory.MASTER, volume, pitch);
    }

    // ------------------------------------------------------------------------------------------------ helpers

    /** A skill's name, English or German. */
    public static String name(Category skill, boolean german) {
        if (!german) {
            return skill.plain();
        }
        return switch (skill) {
            case MINING -> "Bergbau";
            case FORAGING -> "Holzsammeln";
            case FARMING -> "Ackerbau";
            case FISHING -> "Angeln";
            case COMBAT -> "Kampf";
            default -> skill.plain();
        };
    }

    private static String points(int free, boolean german) {
        if (free <= 0) {
            return german ? "Keine Punkte" : "No points";
        }
        return free + (german ? (free == 1 ? " Punkt" : " Punkte") : (free == 1 ? " point" : " points"));
    }

    private static void put(ItemStack[] top, ItemStack[] lower, int raw, ItemStack item) {
        if (raw >= 0 && raw < 54) {
            top[raw] = item;
        } else if (raw >= InventoryVeil.LOWER_FROM && raw < InventoryVeil.LOWER_FROM + InventoryVeil.LOWER_SLOTS) {
            lower[raw - InventoryVeil.LOWER_FROM] = item;
        }
    }

    private static Component line(String text, TextColor colour) {
        return Component.text(text, colour).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack tip(String name, List<Component> lore) {
        return tip(Component.text(name, TITLE), lore);
    }

    /** A blank item (the pack draws nothing for it) that carries a tooltip. */
    private static ItemStack tip(Component name, List<Component> lore) {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(ChromePage.SPACER);
            meta.displayName(name.decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
}
