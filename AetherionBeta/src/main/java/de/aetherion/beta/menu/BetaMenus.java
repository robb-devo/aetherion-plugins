package de.aetherion.beta.menu;

import de.aetherion.beta.AetherionBeta;
import de.aetherion.beta.BetaJournal;
import de.aetherion.beta.BetaJournal.Reward;
import de.aetherion.beta.BetaLang;
import de.aetherion.beta.Milestone;
import de.aetherion.beta.Texts;
import de.aetherion.beta.data.BetaPlayerData;
import de.aetherion.beta.item.BetaBook;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalText;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The Beta Journal in the game: {@link BetaPages} lays the pages out, this puts the items and the clicks on them.
 * Every line answers the mouse along its whole width (the words carry the icon's tooltip). Opened by the book, the
 * Patch Courier, {@code /beta} and {@code /checklist}.
 */
public final class BetaMenus {

    /** The open page of one player; clicks are looked up per slot. */
    public static final class Holder implements InventoryHolder {
        final BetaPages.Page page;
        final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();
        Inventory inventory;

        Holder(BetaPages.Page page) {
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private BetaMenus() {
    }

    // ------------------------------------------------------------------------------------------------ opening

    /** The front page. */
    public static void open(AetherionBeta plugin, Player player) {
        open(plugin, player, BetaPages.Page.MAIN);
    }

    public static void open(AetherionBeta plugin, Player player, BetaPages.Page page) {
        if (player == null || !player.isOnline()) {
            return;
        }
        plugin.langOf(player);   // takes the network's language over once
        BetaPlayerData data = plugin.store().get(player.getUniqueId());
        data.setName(player.getName());
        Holder holder = new Holder(page);
        BetaPages.Model model;
        Map<String, Item> items = new HashMap<>();
        switch (page) {
            case REWARDS -> {
                model = BetaPages.rewards(data, reward -> BetaJournal.state(plugin, data, reward),
                        reward -> BetaJournal.coins(plugin, reward));
                rewardItems(plugin, data, items);
            }
            case FEEDBACK -> {
                model = BetaPages.feedback(data, !data.submitted());
                feedbackItems(plugin, data, items);
            }
            default -> {
                model = BetaPages.main(data, reward -> BetaJournal.state(plugin, data, reward),
                        plugin.npcs().hasBook(player), player.hasPermission("aetherion.beta.admin"));
                mainItems(plugin, player, data, items);
            }
        }
        Inventory inventory = JournalText.enabled()
                ? Bukkit.createInventory(holder, 54, model.leaf().title())
                : Bukkit.createInventory(holder, 54, model.name());
        holder.inventory = inventory;
        for (BetaPages.Entry entry : model.entries()) {
            Item item = items.get(entry.key());
            if (item == null) {
                continue;
            }
            // the page decides the icon (the samples show the same), the item its words
            ItemStack icon = retype(item.icon(), entry.icon());
            int[] slots = entry.slots();
            inventory.setItem(slots[0], icon);
            for (int i = 1; i < slots.length; i++) {
                inventory.setItem(slots[i], carrier(icon));
            }
            if (item.action() != null) {
                for (int slot : slots) {
                    holder.actions.put(slot, item.action());
                }
            }
        }
        if (JournalText.enabled()) {
            player.openInventory(inventory);
        } else {
            ChromePage.open(player, inventory, ChromePage.Theme.BETA, model.name(), model.marks());
        }
    }

    /** Draws the page again if the player is looking at it (a step ticked off, a reward that became ready). */
    public static void refresh(AetherionBeta plugin, Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof Holder holder) {
            open(plugin, player, holder.page);
        }
    }

    /** A click on one of the pages (the listener cancels it first). */
    public static void click(Player player, Holder holder, int rawSlot, ClickType type) {
        BiConsumer<Player, ClickType> action = holder.actions.get(rawSlot);
        if (action != null) {
            action.accept(player, type);
        }
    }

    // ------------------------------------------------------------------------------------------------ front page

    private static void mainItems(AetherionBeta plugin, Player player, BetaPlayerData data, Map<String, Item> items) {
        BetaLang lang = data.langOr(BetaLang.EN);
        for (Milestone step : Milestone.values()) {
            boolean done = data.isDone(step);
            boolean tracked = done && data.isAuto(step);
            items.put("step:" + step.id(), new Item(
                    tile(BetaPages.stepIcon(step), (tracked ? "§a" : done ? "§e" : "§f") + Texts.milestoneName(lang, step),
                            Texts.milestoneLore(lang, step, done, tracked)),
                    (viewer, click) -> {
                        if (tracked) {
                            tick(viewer, 1.2f);
                            return;
                        }
                        // ticked by hand (or taken back); the game's own tick can't be taken back
                        data.toggleManual(step);
                        plugin.store().save(data);
                        tick(viewer, data.isDone(step) ? 1.6f : 0.8f);
                        open(plugin, viewer, BetaPages.Page.MAIN);
                    }));
        }

        int ready = 0;
        int claimed = 0;
        for (Reward reward : Reward.values()) {
            BetaJournal.State state = BetaJournal.state(plugin, data, reward);
            ready += state == BetaJournal.State.READY ? 1 : 0;
            claimed += state == BetaJournal.State.CLAIMED ? 1 : 0;
        }
        List<String> rewardLore = new ArrayList<>();
        rewardLore.add(Texts.t(lang, "§7Small thank-yous in coins, and a", "§7Kleine Danke-Geschenke in Coins und"));
        rewardLore.add(Texts.t(lang, "§7keepsake seal for every step.", "§7ein Andenken-Siegel für alle Schritte."));
        rewardLore.add("");
        rewardLore.add(Texts.t(lang, "§7Claimed §f", "§7Abgeholt §f") + claimed + "§8/" + Reward.values().length);
        if (ready > 0) {
            rewardLore.add(Texts.t(lang, "§e" + ready + " ready to claim", "§e" + ready + " bereit zum Abholen"));
        }
        rewardLore.add("");
        rewardLore.add(Texts.t(lang, "§e▸ Click to open", "§e▸ Klick zum Öffnen"));
        items.put("rewards", new Item(tile(Material.CHEST, Texts.t(lang, "§6Rewards", "§6Belohnungen"), rewardLore),
                (viewer, click) -> {
                    turn(viewer);
                    open(plugin, viewer, BetaPages.Page.REWARDS);
                }));

        items.put("feedback", new Item(tile(Material.AMETHYST_SHARD, "§dFeedback", List.of(
                        Texts.rateButtonLore(lang),
                        data.submitted()
                                ? Texts.t(lang, "§a✔ Sent §8· you can still change it", "§a✔ Gesendet §8· du kannst es noch ändern")
                                : Texts.t(lang, "§8Unlocks the Honest Feedback reward.", "§8Schaltet die Feedback-Belohnung frei."),
                        "",
                        Texts.t(lang, "§e▸ Click to open", "§e▸ Klick zum Öffnen"))),
                (viewer, click) -> {
                    turn(viewer);
                    open(plugin, viewer, BetaPages.Page.FEEDBACK);
                }));

        boolean hasBook = plugin.npcs().hasBook(player);
        items.put("book", new Item(hasBook
                ? tile(Material.WRITTEN_BOOK, Texts.t(lang, "§7Your Beta Journal", "§7Dein Beta-Journal"), List.of(
                        Texts.t(lang, "§8It's in your bag: right-click it,", "§8Es ist in deiner Tasche: Rechtsklick"),
                        Texts.t(lang, "§8or type §f/beta§8.", "§8darauf, oder §f/beta§8.")))
                : tile(Material.WRITABLE_BOOK, Texts.bookButton(lang), List.of(
                        Texts.t(lang, "§7Lost the book? Take a fresh copy.", "§7Buch verloren? Hol dir eine neue Kopie."),
                        "",
                        Texts.t(lang, "§e▸ Click to take", "§e▸ Klick zum Nehmen"))),
                (viewer, click) -> {
                    if (plugin.npcs().hasBook(viewer)) {
                        tick(viewer, 1.2f);
                        return;
                    }
                    plugin.npcs().giveBook(viewer, data, lang);
                    viewer.playSound(viewer.getLocation(), Sound.ITEM_BOOK_PUT, SoundCategory.MASTER, 0.8f, 1.2f);
                    open(plugin, viewer, BetaPages.Page.MAIN);
                }));

        StringBuilder bar = new StringBuilder();
        for (Milestone step : Milestone.values()) {
            bar.append(data.isDone(step) ? (data.isAuto(step) ? "§a" : "§e") : "§8").append('▮');
        }
        items.put("summary", new Item(tile(Material.CLOCK, Texts.progressHeader(lang), List.of(
                bar.toString(),
                Texts.tracked(lang, data.doneCount(), data.totalMilestones()),
                Texts.played(lang, duration(data.playedMs())),
                Texts.feedbackState(lang, data.submitted()),
                "",
                Texts.t(lang, "§8Steps tick themselves off as you play.", "§8Schritte haken sich beim Spielen selbst ab."),
                Texts.t(lang, "§8Thanks for testing Lullvane.", "§8Danke, dass du Lullvane testest."))), null));

        items.put("lang", new Item(tile(Material.COMPASS, lang == BetaLang.DE ? "§bSprache: Deutsch" : "§bLanguage: English",
                        List.of(lang == BetaLang.DE ? "§8English · §fDeutsch" : "§fEnglish §8· Deutsch",
                                "",
                                Texts.t(lang, "§e▸ Click to switch", "§e▸ Klick zum Wechseln"))),
                (viewer, click) -> {
                    BetaLang next = lang == BetaLang.DE ? BetaLang.EN : BetaLang.DE;
                    data.setLang(next);
                    plugin.store().save(data);
                    refreshBooks(plugin, viewer, next);
                    tick(viewer, 1.4f);
                    open(plugin, viewer, BetaPages.Page.MAIN);
                }));

        items.put("board", new Item(tile(Material.COMPARATOR, "§dBeta board", List.of(
                        "§7Every tester's steps, time and feedback.",
                        "§8Staff only.",
                        "",
                        "§e▸ Click to open")),
                (viewer, click) -> {
                    if (viewer.hasPermission("aetherion.beta.admin")) {
                        AdminBetaMenu.openRoot(plugin, viewer);
                    }
                }));
    }

    // ------------------------------------------------------------------------------------------------ rewards

    private static void rewardItems(AetherionBeta plugin, BetaPlayerData data, Map<String, Item> items) {
        BetaLang lang = data.langOr(BetaLang.EN);
        for (Reward reward : Reward.values()) {
            BetaJournal.State state = BetaJournal.state(plugin, data, reward);
            int coins = BetaJournal.coins(plugin, reward);
            List<String> lore = new ArrayList<>();
            lore.add("§7" + reward.requirement(lang));
            lore.add("");
            lore.add("§6+" + Texts.coins(coins) + " coins");
            if (reward == Reward.FULL_CLEAR) {
                lore.add(Texts.t(lang, "§d+ Courier's Seal §8(keepsake)", "§d+ Kurier-Siegel §8(Andenken)"));
            }
            lore.add("");
            Material icon = reward.icon;
            String name;
            switch (state) {
                case CLAIMED -> {
                    lore.add(Texts.t(lang, "§a✔ Claimed", "§a✔ Abgeholt"));
                    name = "§a" + reward.title(lang);
                }
                case READY -> {
                    lore.add(Texts.t(lang, "§e▸ Click to claim", "§e▸ Klick zum Abholen"));
                    name = "§e" + reward.title(lang);
                }
                default -> {
                    if (reward.need > 0) {
                        lore.add("§8" + Math.min(data.trackedCount(), reward.need) + "/" + reward.need
                                + Texts.t(lang, " steps seen by the game", " Schritte vom Spiel erkannt"));
                    } else {
                        lore.add(Texts.t(lang, "§8Send the feedback page first.", "§8Erst die Feedback-Seite senden."));
                    }
                    name = "§7" + reward.title(lang);
                    icon = Material.GRAY_DYE;
                }
            }
            BiConsumer<Player, ClickType> claim = (viewer, click) -> {
                if (BetaJournal.claim(plugin, viewer, reward)) {
                    open(plugin, viewer, BetaPages.Page.REWARDS);
                } else {
                    tick(viewer, 0.8f);
                }
            };
            items.put("reward:" + reward.id, new Item(tile(icon, name, lore), claim));
            items.put("pay:" + reward.id, new Item(tile(
                    reward == Reward.FULL_CLEAR ? Material.NAUTILUS_SHELL : Material.GOLD_NUGGET, name, lore), claim));
        }
        items.put("back", new Item(back(lang, Texts.t(lang, "Beta Journal", "Beta-Journal")), (viewer, click) -> {
            turn(viewer);
            open(plugin, viewer, BetaPages.Page.MAIN);
        }));
    }

    // ------------------------------------------------------------------------------------------------ feedback

    private static void feedbackItems(AetherionBeta plugin, BetaPlayerData data, Map<String, Item> items) {
        BetaLang lang = data.langOr(BetaLang.EN);
        for (Feedback.Question question : Feedback.QUESTIONS) {
            String answer = data.answers().get(question.id());
            List<String> lore = new ArrayList<>();
            lore.add("§f" + question.longText(lang));
            lore.add("");
            for (String choice : question.choices()) {
                boolean on = choice.equals(answer);
                lore.add((on ? "§e▸ §f" : "§8  ") + Feedback.shortChoice(lang, choice));
            }
            lore.add("");
            lore.add(Texts.t(lang, "§e▸ Click: next answer §8· §eright-click: back",
                    "§e▸ Klick: nächste Antwort §8· §eRechtsklick: zurück"));
            BiConsumer<Player, ClickType> turnAnswer = (viewer, click) -> {
                int step = click != null && click.isRightClick() ? -1 : 1;
                data.answer(question.id(), question.turn(data.answers().get(question.id()), step));
                plugin.store().save(data);
                tick(viewer, 1.5f);
                open(plugin, viewer, BetaPages.Page.FEEDBACK);
            };
            items.put("q:" + question.id(), new Item(tile(BetaPages.questionIcon(question.id()), "§f" + question.shortText(lang), lore),
                    turnAnswer));
            items.put("a:" + question.id(), new Item(tile(answer == null ? Material.LIGHT_GRAY_DYE : BetaPages.choiceIcon(answer),
                    answer == null ? Texts.t(lang, "§7Pick one", "§7Wähle eine") : "§a" + Feedback.shortChoice(lang, answer),
                    lore), turnAnswer));
        }
        boolean complete = Feedback.complete(data.answers());
        List<String> sendLore = new ArrayList<>();
        sendLore.add(Texts.t(lang, "§7Goes to the beta board. Thank you!", "§7Geht ans Beta-Board. Danke!"));
        sendLore.add("");
        if (!complete) {
            sendLore.add(Texts.t(lang, "§8Answer all four first.", "§8Erst alle vier beantworten."));
        } else if (data.submitted()) {
            sendLore.add(Texts.t(lang, "§a✔ Sent §8· click to send your new answers",
                    "§a✔ Gesendet §8· Klick sendet deine neuen Antworten"));
        } else {
            sendLore.add(Texts.t(lang, "§e▸ Click to send", "§e▸ Klick zum Senden"));
        }
        items.put("send", new Item(tile(complete ? Material.NETHER_STAR : Material.GRAY_DYE, Texts.submit(lang), sendLore),
                (viewer, click) -> send(plugin, viewer, data)));
        items.put("back", new Item(back(lang, Texts.t(lang, "Beta Journal", "Beta-Journal")), (viewer, click) -> {
            turn(viewer);
            open(plugin, viewer, BetaPages.Page.MAIN);
        }));
    }

    private static void send(AetherionBeta plugin, Player player, BetaPlayerData data) {
        BetaLang lang = data.langOr(BetaLang.EN);
        if (!Feedback.complete(data.answers())) {
            player.sendMessage(Texts.needAnswers(lang));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.MASTER, 0.7f, 0.7f);
            return;
        }
        boolean wasReady = BetaJournal.anyReady(plugin, data);
        data.setSubmitted(true);
        plugin.store().save(data);
        player.sendMessage(Texts.submitted(lang));
        BetaJournal.announceNewRewards(plugin, player, data, wasReady);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 0.8f, 1.2f);
        plugin.getLogger().info("Beta feedback from " + player.getName()
                + " overall=" + data.answers().get(Feedback.Q_OVERALL)
                + " favorite=" + data.answers().get(Feedback.Q_FAVORITE)
                + " confusing=" + data.answers().get(Feedback.Q_CONFUSING)
                + " return=" + data.answers().get(Feedback.Q_RETURN));
        open(plugin, player, BetaPages.Page.MAIN);
    }

    // ------------------------------------------------------------------------------------------------ items

    private record Item(ItemStack icon, BiConsumer<Player, ClickType> action) {
    }

    private static ItemStack tile(Material material, String name, List<String> lore) {
        return GuiUtil.named(material, name, lore);
    }

    private static ItemStack back(BetaLang lang, String above) {
        ItemStack item = GuiUtil.named(Material.ARROW, Texts.back(lang), Texts.t(lang, "§7To: §f", "§7Zu: §f") + above);
        return ChromePage.icon(item, ChromePage.BACK);
    }

    /** {@code item} as {@code material} (its words and marks kept); the Back arrow keeps its pack icon. */
    private static ItemStack retype(ItemStack item, Material material) {
        if (material == null || item.getType() == material) {
            return item;
        }
        ItemStack out = new ItemStack(material);
        ItemMeta source = item.getItemMeta();
        ItemMeta meta = out.getItemMeta();
        if (source != null && meta != null) {
            meta.displayName(source.displayName());
            meta.lore(source.lore());
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
            out.setItemMeta(meta);
        }
        return out;
    }

    /** The invisible rest of a line: it carries the icon's tooltip, so the words answer the mouse too. */
    private static ItemStack carrier(ItemStack icon) {
        ItemStack item = ChromePage.spacer();
        ItemMeta source = icon.getItemMeta();
        ItemMeta meta = item.getItemMeta();
        if (meta != null && source != null) {
            meta.setHideTooltip(false);
            meta.displayName(source.displayName());
            meta.lore(source.lore());
            item.setItemMeta(meta);
        }
        return item;
    }

    private static void tick(Player player, float pitch) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, SoundCategory.MASTER, 0.45f, pitch);
    }

    private static void turn(Player player) {
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.MASTER, 0.7f, 1.1f);
    }

    static void refreshBooks(AetherionBeta plugin, Player player, BetaLang lang) {
        BetaBook book = plugin.book();
        for (ItemStack item : player.getInventory().getContents()) {
            if (book.isBook(item)) {
                book.refreshDisplay(item, lang);
            }
        }
        if (book.isBook(player.getInventory().getItemInOffHand())) {
            book.refreshDisplay(player.getInventory().getItemInOffHand(), lang);
        }
    }

    private static String duration(long ms) {
        long minutes = Math.max(0L, ms / 60000L);
        if (minutes < 60) {
            return minutes + "m";
        }
        return (minutes / 60) + "h " + (minutes % 60) + "m";
    }
}
