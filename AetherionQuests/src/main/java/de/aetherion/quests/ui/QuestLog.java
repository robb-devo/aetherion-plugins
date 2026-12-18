package de.aetherion.quests.ui;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalBook;
import de.aetherion.core.api.JournalPage;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The quest log (Journal › Journey › Quest log; Robb's idea of 2026-12-17, refined with him the same night): every
 * quest of the game, sorted by area and strand instead of numbers.
 *
 * <ul>
 *   <li>The front page: the quest the HUD follows on its first line, then one line per area/strand. A line's ink says
 *       how it stands (amber: something is running there; ink: you know quests there; faded: none found yet), its
 *       tooltip lists what you know of it.</li>
 *   <li>A section's page: every quest found there in the order the game hands them out. Running ones in amber with
 *       their step; a click tracks the quest and the arrows lead there ("guide me there"); quests elsewhere say where
 *       they wait. Done ones carry the green tick. Quests not found yet are only counted ("3 still to find"), never
 *       listed: finding them stays the player's.</li>
 *   <li>No restart of a quest: a second reward run is not a thing.</li>
 * </ul>
 */
public final class QuestLog implements Listener {

    /** A part of the log: an area or a strand, its quests in the order they are handed out. */
    public record Section(String id, String en, String de, Material icon, boolean exile, String placeEn,
                          String placeDe, List<String> quests) {
    }

    /**
     * The log's sections. A quest lives in exactly one (QuestLogTest). Quests the catalog does not name (made in the
     * NPC editor) show under Lullvane once they are started.
     */
    public static final List<Section> SECTIONS = List.of(
            new Section("lullvane", "Lullvane", "Lullvane", Material.BELL, false,
                    "in Lullvane, the capital", "in Lullvane, der Hauptstadt",
                    List.of("lesson_manager", "forge_coal", "lesson_boost", "a_simple_craft", "open_up",
                            "sidewalk_survey", "gravel_ambition")),
            new Section("borderlands", "Borderlands", "Grenzlande", Material.IRON_SWORD, false,
                    "in the Borderlands", "in den Grenzlanden",
                    List.of("lesson_combat", "lesson_steel", "border_rites", "closed_road", "lesson_bones")),
            new Section("mining", "Mining", "Bergbau", Material.IRON_PICKAXE, false,
                    "on the main island and the Mining Isle", "auf der Hauptinsel und der Bergbauinsel",
                    List.of("first_shift", "shiny_things", "coal_audit", "signature_crystal", "guild_brick")),
            new Section("farming", "Farming", "Landwirtschaft", Material.WHEAT, false,
                    "on the main island and the Farming Isle", "auf der Hauptinsel und der Farminsel",
                    List.of("farm_hand", "first_hunt", "pantry_run", "signature_prize")),
            new Section("fishing", "Fishing", "Angeln", Material.FISHING_ROD, false,
                    "at Anker Harbour and on the Fishing Isle", "im Ankerhafen und auf der Angelinsel",
                    List.of("a_good_catch", "dock_pass", "scale_sample", "signature_trophy")),
            new Section("foraging", "Foraging", "Holzfällen", Material.IRON_AXE, false,
                    "in the woods and on the Foraging Isle", "in den Wäldern und auf der Holzfällerinsel",
                    List.of("stump_census", "canopy_sample", "signature_heartwood")),
            new Section("pets", "Pets", "Pets", Material.LEAD, false,
                    "on the main island", "auf der Hauptinsel",
                    List.of("pocket_zoo", "pig_in_a_poke", "bovine_brief")),
            new Section("lullaby", "The Lullaby", "Das Schlaflied", Material.WRITABLE_BOOK, false,
                    "on the main island", "auf der Hauptinsel",
                    List.of("lullaby_old_tale", "lullaby_gear", "lullaby_insignia", "lullaby_short_toll",
                            "lullaby_old_seal", "lullaby_letters", "lullaby_third_anchor", "lullaby_forgotten",
                            "lullaby_silent_road")),
            new Section("exile", "The Exile", "Das Exil", Material.ECHO_SHARD, true,
                    "in the Exile", "im Exil",
                    List.of("lullaby_ferry", "lullaby_captain", "lullaby_heart", "lullaby_doll", "lullaby_seed")));

    /** The Journal's own quest pictures (Items JournalIcon: paper 7800 + ordinal). */
    private static final int ICON_QUEST = 7800;
    private static final int ICON_DONE = 7801;
    private static final int ICON_NONE = 7802;
    /** Lines on one spread: five rows on each page. */
    private static final int PER_PAGE = JournalBook.ROWS * 2;
    private static final int PREV_SLOT = 52;
    private static final int NEXT_SLOT = 53;
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private final Plugin plugin;

    public QuestLog(Plugin plugin) {
        this.plugin = plugin;
    }

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;
        /** Null on the front page. */
        private final Section section;
        private final Map<Integer, Runnable> actions = new HashMap<>();

        Holder(Section section) {
            this.section = section;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    /** The section a quest is listed under; Lullvane for quests the catalog does not name. */
    public static Section sectionOf(String questId) {
        if (questId != null) {
            for (Section section : SECTIONS) {
                if (section.quests().contains(questId)) {
                    return section;
                }
            }
        }
        return SECTIONS.get(0);
    }

    /** Where a quest waits, in the player's language ("in the Exile"). */
    public static String place(Player player, String questId) {
        Section section = sectionOf(questId);
        return LangPack.german(player) ? section.placeDe() : section.placeEn();
    }

    /**
     * The area a quest waits in, as a bare name for one short line ("the Exile", "the main island"): the HUD's card
     * for quests elsewhere and the Journal's "Where:" (2026-12-18, Robb: "1 quest elsewhere, ja schön, wo denn?").
     * The isles lie in the main island's world, so their quests wait "on the main island".
     */
    public static String area(Player player, String questId) {
        boolean german = LangPack.german(player);
        return switch (sectionOf(questId).id()) {
            case "lullvane" -> "Lullvane";
            case "borderlands" -> german ? "die Grenzlande" : "the Borderlands";
            case "exile" -> german ? "das Exil" : "the Exile";
            default -> german ? "die Hauptinsel" : "the main island";
        };
    }

    // ------------------------------------------------------------------ pages

    /** The front page. */
    public void open(Player player) {
        QuestManager manager = manager();
        if (player == null || manager == null) {
            return;
        }
        boolean german = LangPack.german(player);
        Holder holder = new Holder(null);
        JournalBook book = JournalBook.of(JournalPage.Chapter.JOURNEY,
                "Journey · " + (german ? "Questbuch" : "Quest log"));

        // the first line: what the HUD card follows here (an island errand when one leads), else the first quest
        // running anywhere
        de.aetherion.quests.isle.IsleErrands.Running errand = leadingErrand(player);
        Quest now = QuestPlace.shown(player, manager);
        if (now == null) {
            now = manager.findActiveOrReadyQuest(player);
        }
        if (errand != null) {
            de.aetherion.quests.isle.IsleErrands.Running current = errand;
            int[] slots = book.line(0, false, errandIcon(player, current),
                    (german ? "Jetzt: " : "Now: ") + shortTitle(current.title()), JournalPage.Ink.AMBER);
            bind(holder, slots, () -> guideErrand(player, current));
        } else if (now != null) {
            Quest current = now;
            int[] slots = book.line(0, false, questIcon(player, manager, current, true),
                    (german ? "Jetzt: " : "Now: ") + shortTitle(title(player, current)), JournalPage.Ink.AMBER);
            bind(holder, slots, () -> guide(player, current));
        } else {
            book.line(0, false, icon(Material.PAPER, ICON_NONE, german ? "§7Gerade keine Quest" : "§7No quest right now",
                    german ? List.of("§7Sprich mit den Leuten um dich herum.", "§7Manche haben Arbeit.")
                            : List.of("§7Talk to the people around you.", "§7Some of them have work."), false),
                    german ? "Keine Quest" : "No quest", JournalPage.Ink.FADED);
        }

        // one line per section: left page rows 1..4, then the right page
        int index = 0;
        for (Section section : SECTIONS) {
            int row = index < 4 ? index + 1 : index - 4;
            boolean right = index >= 4;
            index++;
            if (row >= JournalBook.ROWS) {
                break;
            }
            Tally tally = tally(player, manager, section);
            JournalPage.Ink ink = tally.running > 0 ? JournalPage.Ink.AMBER
                    : tally.known() > 0 ? JournalPage.Ink.INK : JournalPage.Ink.FADED;
            int[] slots = book.line(row, right, sectionIcon(player, manager, section, tally),
                    german ? section.de() : section.en(), ink);
            bind(holder, slots, () -> openSection(player, section, 0));
        }

        int back = book.back(german, "Journey");
        holder.actions.put(back, () -> JournalBook.up(player, JournalPage.Chapter.JOURNEY));
        show(player, holder, book);
    }

    /** A section's page {@code page} (0 first). */
    public void openSection(Player player, Section section, int page) {
        QuestManager manager = manager();
        if (player == null || manager == null || section == null) {
            return;
        }
        boolean german = LangPack.german(player);
        Holder holder = new Holder(section);
        String name = german ? section.de() : section.en();
        JournalBook book = JournalBook.of(JournalPage.Chapter.JOURNEY,
                "Journey · " + (german ? "Questbuch" : "Quest log") + " · " + name);

        // running ones first (amber), then the done ones (ticked), each in the order the game hands them out
        List<Quest> running = new ArrayList<>();
        List<Quest> done = new ArrayList<>();
        for (String id : ids(player, manager, section)) {
            Quest quest = manager.getQuest(id);
            if (quest == null) {
                continue;
            }
            QuestState state = manager.getQuestState(player, quest);
            if (state == QuestState.ACTIVE || state == QuestState.READY) {
                running.add(quest);
            } else if (state == QuestState.COMPLETED) {
                done.add(quest);
            }
        }
        List<Runnable> lines = new ArrayList<>();
        List<Object[]> drawn = new ArrayList<>();
        for (Quest quest : running) {
            drawn.add(new Object[] {questIcon(player, manager, quest, false), shortTitle(title(player, quest)),
                    JournalPage.Ink.AMBER});
            lines.add(() -> guide(player, quest));
        }
        if (section == SECTIONS.get(0)) {
            // the island errands (Hettie's bees, the Hermit's minute ...) run like quests: listed here, a click leads
            for (de.aetherion.quests.isle.IsleErrands.Running errand : errands(player)) {
                drawn.add(new Object[] {errandIcon(player, errand), shortTitle(errand.title()), JournalPage.Ink.AMBER});
                lines.add(() -> guideErrand(player, errand));
            }
        }
        for (Quest quest : done) {
            drawn.add(new Object[] {doneIcon(player, quest), shortTitle(title(player, quest)), JournalPage.Ink.FADED});
            lines.add(null);
        }
        int unknown = tally(player, manager, section).unknown;
        if (unknown > 0) {
            String text = german ? unknown + " noch zu finden" : unknown + " still to find";
            List<String> lore = german
                    ? List.of("§7Hier gibt es noch §f" + unknown + (unknown == 1 ? " Quest" : " Quests") + "§7, die du",
                    "§7nicht gefunden hast. Sprich mit den Leuten",
                    "§7" + section.placeDe() + ".")
                    : List.of("§7There " + (unknown == 1 ? "is §f1 quest" : "are §f" + unknown + " quests")
                            + " §7here you", "§7have not found yet. Talk to the people",
                    "§7" + section.placeEn() + ".");
            drawn.add(new Object[] {icon(Material.PAPER, ICON_NONE, "§7? §8· §7" + text, lore, false), text,
                    JournalPage.Ink.FADED});
            lines.add(null);
        }
        if (drawn.isEmpty()) {
            drawn.add(new Object[] {icon(Material.PAPER, ICON_NONE, german ? "§7Nichts hier" : "§7Nothing here",
                    List.of(german ? "§7Hier gibt es keine Quests." : "§7There are no quests here."), false),
                    german ? "Nichts hier" : "Nothing here", JournalPage.Ink.FADED});
            lines.add(null);
        }

        int pages = Math.max(1, (drawn.size() + PER_PAGE - 1) / PER_PAGE);
        int at = Math.max(0, Math.min(page, pages - 1));
        for (int i = at * PER_PAGE; i < Math.min(drawn.size(), (at + 1) * PER_PAGE); i++) {
            int k = i - at * PER_PAGE;
            Object[] line = drawn.get(i);
            int[] slots = book.line(k % JournalBook.ROWS, k >= JournalBook.ROWS, (ItemStack) line[0],
                    (String) line[1], (JournalPage.Ink) line[2]);
            if (lines.get(i) != null) {
                bind(holder, slots, lines.get(i));
            }
        }
        if (pages > 1) {
            if (at > 0) {
                int slot = book.button(PREV_SLOT, nav(ChromePage.PREV, german ? "§eVorige Seite" : "§ePrevious page"));
                holder.actions.put(slot, () -> openSection(player, section, at - 1));
            }
            if (at < pages - 1) {
                int slot = book.button(NEXT_SLOT, nav(ChromePage.NEXT, german ? "§eNächste Seite" : "§eNext page"));
                holder.actions.put(slot, () -> openSection(player, section, at + 1));
            }
            book.order(at);
        }
        int back = book.back(german, german ? "Questbuch" : "Quest log");
        holder.actions.put(back, () -> open(player));
        show(player, holder, book);
    }

    private void show(Player player, Holder holder, JournalBook book) {
        holder.inventory = book.inventory(holder);
        book.open(player, holder.inventory, ChromePage.Theme.QUEST);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.7f, 1.0f);
    }

    private static void bind(Holder holder, int[] slots, Runnable action) {
        for (int slot : slots) {
            holder.actions.put(slot, action);
        }
    }

    // ------------------------------------------------------------------ guide me there

    /**
     * Tracks {@code quest} so the HUD card, the compass and the ground arrows lead to it. A quest of another place
     * is tracked too (it leads once the player is there) and says where it waits.
     */
    private void guide(Player player, Quest quest) {
        QuestManager manager = manager();
        if (manager == null) {
            return;
        }
        player.closeInventory();
        manager.trackQuest(player, quest);
        if (QuestPlace.here(player, quest)) {
            try {
                de.aetherion.quests.isle.IsleErrands.yieldLead(player);
            } catch (LinkageError | RuntimeException ignored) {
                // no errands
            }
        }
        QuestProgressDisplay.showProgress(player, manager);
        boolean german = LangPack.german(player);
        String title = title(player, quest);
        String line;
        if (QuestPlace.here(player, quest)) {
            AetherionQuests quests = AetherionQuests.getInstance();
            QuestCompass compass = quests == null ? null : quests.getQuestCompass();
            String where = compass == null ? null : compass.targetName(player);
            line = "➜ " + title + (where == null || where.isBlank() ? "" : " · " + strip(where))
                    + (german ? " · folge den Pfeilen" : " · follow the arrows");
        } else {
            line = title + " · " + (german ? "wartet " : "waits ") + place(player, quest.getId());
        }
        ActionBarLane.show(player, Component.text(line, NamedTextColor.GOLD));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.6f, 1.4f);
    }

    /** An island errand takes the lead: its card is the one top right, the arrows go to its next spot. */
    private void guideErrand(Player player, de.aetherion.quests.isle.IsleErrands.Running errand) {
        player.closeInventory();
        try {
            de.aetherion.quests.isle.IsleErrands.takeLead(player, errand.id());
        } catch (LinkageError | RuntimeException ignored) {
            return;
        }
        QuestManager manager = manager();
        if (manager != null) {
            QuestProgressDisplay.showProgress(player, manager);
        }
        boolean german = LangPack.german(player);
        ActionBarLane.show(player, Component.text("➜ " + strip(errand.title())
                + (german ? " · folge den Pfeilen" : " · follow the arrows"), NamedTextColor.GOLD));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.6f, 1.4f);
    }

    private ItemStack errandIcon(Player player, de.aetherion.quests.isle.IsleErrands.Running errand) {
        boolean german = LangPack.german(player);
        List<String> lore = new ArrayList<>();
        lore.add(errand.ready() ? (german ? "§a§l✔ BEREIT ZUM ABGEBEN" : "§a§l✔ READY TO TURN IN")
                : (german ? "§6§lINSEL-AUFTRAG" : "§6§lISLAND ERRAND") + " §8· §7" + errand.found() + "/" + errand.total());
        if (errand.next() != null && !errand.next().isBlank()) {
            lore.addAll(wrap((german ? "§7Jetzt: " : "§7Now: ") + "§f" + strip(errand.next())));
        }
        lore.add("");
        lore.add(errand.leading() ? (german ? "§7Oben rechts, die Pfeile führen hin" : "§7Top right, the arrows lead there")
                : (german ? "§eKlicken: §7führ mich hin" : "§eClick: §7guide me there"));
        String name = (errand.ready() ? "§a" : "§6") + strip(errand.title());
        return icon(Material.PAPER, errand.ready() ? ICON_DONE : ICON_QUEST, name, lore, errand.leading());
    }

    // ------------------------------------------------------------------ what a section holds

    /** Counts of one section for one player. */
    record Tally(int running, int done, int unknown) {
        int known() {
            return running + done;
        }
    }

    static Tally tally(Player player, QuestManager manager, Section section) {
        int running = 0;
        int done = 0;
        int unknown = 0;
        for (String id : ids(player, manager, section)) {
            Quest quest = manager.getQuest(id);
            if (quest == null) {
                continue;
            }
            QuestState state = manager.getQuestState(player, quest);
            switch (state) {
                case ACTIVE, READY -> running++;
                case COMPLETED -> done++;
                default -> unknown++;
            }
        }
        if (section == SECTIONS.get(0)) {
            running += errands(player).size();
        }
        return new Tally(running, done, unknown);
    }

    private static List<de.aetherion.quests.isle.IsleErrands.Running> errands(Player player) {
        try {
            return de.aetherion.quests.isle.IsleErrands.running(player);
        } catch (LinkageError | RuntimeException ex) {
            return List.of();
        }
    }

    private static de.aetherion.quests.isle.IsleErrands.Running leadingErrand(Player player) {
        for (de.aetherion.quests.isle.IsleErrands.Running errand : errands(player)) {
            if (errand.leading()) {
                return errand;
            }
        }
        return null;
    }

    /** The section's quests; Lullvane also takes the editor's quests nobody listed (only once started). */
    private static List<String> ids(Player player, QuestManager manager, Section section) {
        if (section != SECTIONS.get(0)) {
            return section.quests();
        }
        Set<String> out = new LinkedHashSet<>(section.quests());
        Set<String> listed = new java.util.HashSet<>();
        for (Section each : SECTIONS) {
            listed.addAll(each.quests());
        }
        for (Quest quest : manager.getQuests()) {
            if (quest != null && quest.getId() != null && !listed.contains(quest.getId())
                    && !HIDDEN.contains(quest.getId())
                    && manager.getQuestState(player, quest) != QuestState.AVAILABLE) {
                out.add(quest.getId());
            }
        }
        return new ArrayList<>(out);
    }

    /** Ids that are threads of the game, not quests of the log. */
    private static final Set<String> HIDDEN = Set.of("orientation");

    // ------------------------------------------------------------------ icons

    private ItemStack sectionIcon(Player player, QuestManager manager, Section section, Tally tally) {
        boolean german = LangPack.german(player);
        List<String> lore = new ArrayList<>();
        for (String id : ids(player, manager, section)) {
            Quest quest = manager.getQuest(id);
            if (quest == null) {
                continue;
            }
            QuestState state = manager.getQuestState(player, quest);
            if (state == QuestState.ACTIVE || state == QuestState.READY) {
                lore.add((state == QuestState.READY ? "§a✔ §f" : "§6➜ §f") + title(player, quest));
            }
        }
        if (section == SECTIONS.get(0)) {
            for (de.aetherion.quests.isle.IsleErrands.Running errand : errands(player)) {
                lore.add((errand.ready() ? "§a✔ §f" : "§6➜ §f") + errand.title());
            }
        }
        for (String id : ids(player, manager, section)) {
            Quest quest = manager.getQuest(id);
            if (quest != null && manager.getQuestState(player, quest) == QuestState.COMPLETED) {
                lore.add("§a✔ §7" + title(player, quest));
            }
        }
        if (tally.unknown > 0) {
            lore.add("§8? §7" + tally.unknown + (german ? " noch zu finden" : " still to find"));
        }
        if (lore.isEmpty()) {
            lore.add(german ? "§7Hier gibt es keine Quests." : "§7There are no quests here.");
        }
        lore.add("");
        lore.add(german ? "§eKlicken §7öffnet die Seite" : "§eClick §7to open the page");
        String name = (tally.running > 0 ? "§6" : tally.known() > 0 ? "§f" : "§7") + (german ? section.de() : section.en());
        ItemStack item = icon(section.icon(), 0, name, lore, tally.running > 0);
        return item;
    }

    private ItemStack questIcon(Player player, QuestManager manager, Quest quest, boolean now) {
        boolean german = LangPack.german(player);
        QuestState state = manager.getQuestState(player, quest);
        boolean ready = state == QuestState.READY;
        List<String> lore = new ArrayList<>();
        lore.add(ready ? (german ? "§a§l✔ BEREIT ZUM ABGEBEN" : "§a§l✔ READY TO TURN IN")
                : (german ? "§6§lLÄUFT" : "§6§lRUNNING"));
        String step = QuestProgressDisplay.step(player, manager, quest).line();
        if (step != null && !step.isBlank()) {
            lore.addAll(wrap((german ? "§7Jetzt: " : "§7Now: ") + step));
        }
        String detail = LangPack.questDescription(player, quest.getId(), quest.getDescription());
        if (detail != null && !detail.isBlank()) {
            lore.add("");
            lore.addAll(wrap("§8" + detail));
        }
        lore.add("");
        boolean here = QuestPlace.here(player, quest);
        if (!here) {
            lore.add((german ? "§7Wartet " : "§7Waits ") + place(player, quest.getId()));
        }
        lore.add(here ? (german ? "§eKlicken: §7führ mich hin" : "§eClick: §7guide me there")
                : (german ? "§eKlicken: §7verfolgen, führt dich dort hin" : "§eClick: §7track it, it leads you there"));
        String name = (ready ? "§a" : "§6") + title(player, quest);
        return icon(Material.PAPER, ready ? ICON_DONE : ICON_QUEST, name, lore, now || ready);
    }

    private ItemStack doneIcon(Player player, Quest quest) {
        boolean german = LangPack.german(player);
        List<String> lore = new ArrayList<>();
        lore.add(german ? "§a§l✔ ERLEDIGT" : "§a§l✔ DONE");
        String detail = LangPack.questDescription(player, quest.getId(), quest.getDescription());
        if (detail != null && !detail.isBlank()) {
            lore.addAll(wrap("§8" + detail));
        }
        return icon(Material.PAPER, ICON_DONE, "§a✔ §f" + title(player, quest), lore, false);
    }

    private static ItemStack nav(int cmd, String name) {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return ChromePage.icon(item, cmd);
    }

    private static ItemStack icon(Material material, int cmd, String name, List<String> lore, boolean glow) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(LEGACY.deserialize(name).decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(LEGACY.deserialize(line).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lines);
        meta.addItemFlags(ItemFlag.values());
        if (cmd > 0) {
            meta.setCustomModelData(cmd);
        }
        if (glow) {
            meta.setEnchantmentGlintOverride(true);
        }
        item.setItemMeta(meta);
        return item;
    }

    // ------------------------------------------------------------------ words

    private static String title(Player player, Quest quest) {
        String title = LangPack.questTitle(player, quest.getId(), quest.getTitle());
        return title == null ? quest.getId() : strip(title);
    }

    private static String strip(String text) {
        return text == null ? "" : text.replaceAll("§.", "").trim();
    }

    /** A title as one line of the page: "Lesson: Steel" reads "Steel", a long one keeps its last words. */
    static String shortTitle(String title) {
        String t = title == null ? "" : title.trim();
        int colon = t.indexOf(": ");
        if (colon > 0 && colon < t.length() - 2) {
            t = t.substring(colon + 2);
        }
        return t;
    }

    /** Tooltip lines of at most 36 characters, each keeping the colour it started in. */
    static List<String> wrap(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return out;
        }
        String colour = text.length() > 1 && text.charAt(0) == '§' ? text.substring(0, 2) : "§7";
        StringBuilder line = new StringBuilder();
        int visible = 0;
        for (String word : text.split(" ")) {
            int length = word.replaceAll("§.", "").length();
            if (visible > 0 && visible + 1 + length > 36) {
                out.add(line.toString());
                String last = lastColour(line.toString(), colour);
                line = new StringBuilder(last);
                visible = 0;
            }
            if (visible > 0) {
                line.append(' ');
                visible++;
            }
            line.append(word);
            visible += length;
        }
        if (visible > 0) {
            out.add(line.toString());
        }
        return out;
    }

    private static String lastColour(String text, String fallback) {
        int at = text.lastIndexOf('§');
        return at >= 0 && at + 1 < text.length() ? text.substring(at, at + 2) : fallback;
    }

    private static QuestManager manager() {
        AetherionQuests quests = AetherionQuests.getInstance();
        return quests == null ? null : quests.getQuestManager();
    }

    // ------------------------------------------------------------------ clicks

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player) || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        Runnable action = holder.actions.get(event.getRawSlot());
        if (action != null) {
            Bukkit.getScheduler().runTask(plugin, action);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    /** Closes every open log page (disable). */
    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Holder) {
                player.closeInventory();
            }
        }
    }
}
