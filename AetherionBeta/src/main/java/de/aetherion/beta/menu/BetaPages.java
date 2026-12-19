package de.aetherion.beta.menu;

import de.aetherion.beta.BetaJournal.Reward;
import de.aetherion.beta.BetaJournal.State;
import de.aetherion.beta.BetaLang;
import de.aetherion.beta.Milestone;
import de.aetherion.beta.Texts;
import de.aetherion.beta.data.BetaPlayerData;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.JournalPage.Ink;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The Beta Journal's three pages as plain data, drawn like the journal's own sub-pages (Robb 2026-12-19: "auf neuen
 * Standard ... brutal clean"): one thing per line, its icon on a small seal and a short name in ink beside it, small
 * buttons on the bottom row, Back on the folded corner. Ink says the state at a glance: ink = done (a gold seal under
 * it when the game saw it), amber = do this next, faded = still open.
 *
 * <p>No server needed: {@link BetaMenus} puts the items on it, the samples test draws the same pages for the client
 * probe.
 */
public final class BetaPages {

    public enum Page { MAIN, REWARDS, FEEDBACK }

    /** Bottom row. */
    public static final int BACK = 45;
    public static final int BOOK = 47;
    public static final int SUMMARY = 49;
    public static final int LANG = 51;
    public static final int BOARD = 53;
    public static final int SEND = 53;

    /** A line (icon in column 0 or 5, words beside it) or, with {@code row < 0}, a button on {@code slot}. */
    public record Entry(String key, Material icon, int row, boolean right, int slot, String text, Ink ink,
                        boolean picked, boolean called) {

        static Entry line(String key, Material icon, int row, boolean right, String text, Ink ink, boolean picked,
                          boolean called) {
            return new Entry(key, icon, row, right, JournalPage.slot(row, right), text, ink, picked, called);
        }

        static Entry button(String key, Material icon, int slot, boolean called) {
            return new Entry(key, icon, -1, false, slot, null, null, false, called);
        }

        public boolean isLine() {
            return row >= 0;
        }

        /** Every slot of the entry: a line's icon and the three slots its words cover. */
        public int[] slots() {
            return isLine() ? new int[] {slot, slot + 1, slot + 2, slot + 3} : new int[] {slot};
        }
    }

    /** One page: its way ("Beta Journal · Rewards") and what is on it. */
    public record Model(Page page, String label, List<Entry> entries) {

        /** The page as the journal draws it. */
        public JournalPage.Leaf leaf() {
            JournalPage.Leaf leaf = JournalPage.leaf(ChromePage.Theme.BETA, 6, null, label)
                    .order(page.ordinal());
            for (Entry entry : entries) {
                leaf.mark(entry.slot(), ChromePage.Mark.BUTTON);
                if (entry.isLine() && entry.text() != null && !entry.text().isBlank()) {
                    leaf.line(entry.row(), entry.right(), entry.text(), entry.ink());
                }
                if (entry.picked()) {
                    leaf.pick(entry.slot());
                }
                if (entry.called()) {
                    leaf.call(entry.slot());
                }
            }
            return leaf;
        }

        /** Marks for the kit page while the journal's look is off. */
        public Map<Integer, ChromePage.Mark> marks() {
            Map<Integer, ChromePage.Mark> marks = new HashMap<>();
            for (Entry entry : entries) {
                marks.put(entry.slot(), ChromePage.Mark.BUTTON);
            }
            return marks;
        }

        /** The page's own name (the last part of the way). */
        public String name() {
            String[] parts = label.split("·");
            return parts[parts.length - 1].trim();
        }
    }

    /** Where the seven steps stand: five on the left page, two on the right. */
    static final int[][] STEP_PLACES = {{0, 0}, {1, 0}, {2, 0}, {3, 0}, {4, 0}, {0, 1}, {1, 1}};

    private BetaPages() {
    }

    // ------------------------------------------------------------------------------------------------ main

    /**
     * The front page: the seven steps, then Rewards and Feedback on the right page; the book, a summary, the
     * language and (staff) the beta board on the bottom row.
     */
    public static Model main(BetaPlayerData data, Function<Reward, State> rewards, boolean hasBook, boolean admin) {
        BetaLang lang = data.langOr(BetaLang.EN);
        List<Entry> out = new ArrayList<>();
        Milestone next = null;
        for (Milestone milestone : Milestone.values()) {
            if (!data.isDone(milestone)) {
                next = milestone;
                break;
            }
        }
        Milestone[] steps = Milestone.values();
        for (int i = 0; i < steps.length && i < STEP_PLACES.length; i++) {
            Milestone step = steps[i];
            boolean done = data.isDone(step);
            Ink ink = done ? Ink.INK : step == next ? Ink.AMBER : Ink.FADED;
            out.add(Entry.line("step:" + step.id(), stepIcon(step), STEP_PLACES[i][0], STEP_PLACES[i][1] == 1,
                    Texts.stepShort(lang, step), ink, done && data.isAuto(step), false));
        }
        boolean ready = false;
        boolean allClaimed = true;
        for (Reward reward : Reward.values()) {
            State state = rewards.apply(reward);
            ready |= state == State.READY;
            allClaimed &= state == State.CLAIMED;
        }
        out.add(Entry.line("rewards", Material.CHEST, 3, true, Texts.t(lang, "Rewards", "Prämien"),
                ready ? Ink.AMBER : Ink.INK, allClaimed, ready));
        out.add(Entry.line("feedback", Material.AMETHYST_SHARD, 4, true, "Feedback", data.submitted() ? Ink.INK : Ink.AMBER,
                data.submitted(), false));
        out.add(Entry.button("book", hasBook ? Material.WRITTEN_BOOK : Material.WRITABLE_BOOK, BOOK, false));
        out.add(Entry.button("summary", Material.CLOCK, SUMMARY, false));
        out.add(Entry.button("lang", Material.COMPASS, LANG, false));
        if (admin) {
            out.add(Entry.button("board", Material.COMPARATOR, BOARD, false));
        }
        return new Model(Page.MAIN, Texts.t(lang, "Beta Journal", "Beta-Journal"), out);
    }

    // ------------------------------------------------------------------------------------------------ rewards

    /** Left the four rewards, right what each pays, on the same row; a ready one wears the call ring. */
    public static Model rewards(BetaPlayerData data, Function<Reward, State> rewards, Function<Reward, Integer> coins) {
        BetaLang lang = data.langOr(BetaLang.EN);
        List<Entry> out = new ArrayList<>();
        Reward[] all = Reward.values();
        for (int row = 0; row < all.length; row++) {
            Reward reward = all[row];
            State state = rewards.apply(reward);
            Ink ink = switch (state) {
                case READY -> Ink.AMBER;
                case CLAIMED -> Ink.INK;
                case LOCKED -> Ink.FADED;
            };
            boolean claimed = state == State.CLAIMED;
            boolean ready = state == State.READY;
            out.add(Entry.line("reward:" + reward.id, state == State.LOCKED ? Material.GRAY_DYE : reward.icon, row, false,
                    reward.title(lang), ink, claimed, ready));
            out.add(Entry.line("pay:" + reward.id, reward == Reward.FULL_CLEAR ? Material.NAUTILUS_SHELL
                    : Material.GOLD_NUGGET, row, true, "+" + Texts.coins(coins.apply(reward)), ink, false, false));
        }
        out.add(Entry.button("back", Material.ARROW, BACK, false));
        return new Model(Page.REWARDS, Texts.t(lang, "Beta Journal · Rewards", "Beta-Journal · Belohnungen"), out);
    }

    // ------------------------------------------------------------------------------------------------ feedback

    /** The four questions on the left, the answer to each on the right; a click on either turns the answer. */
    public static Model feedback(BetaPlayerData data, boolean unsent) {
        BetaLang lang = data.langOr(BetaLang.EN);
        List<Entry> out = new ArrayList<>();
        List<Feedback.Question> questions = Feedback.QUESTIONS;
        boolean all = true;
        for (int row = 0; row < questions.size(); row++) {
            Feedback.Question question = questions.get(row);
            String answer = data.answers().get(question.id());
            all &= answer != null;
            out.add(Entry.line("q:" + question.id(), questionIcon(question.id()), row, false, question.shortText(lang),
                    answer == null ? Ink.AMBER : Ink.INK, false, false));
            out.add(Entry.line("a:" + question.id(), answer == null ? Material.LIGHT_GRAY_DYE : choiceIcon(answer),
                    row, true,
                    answer == null ? Texts.t(lang, "Pick one", "Wählen") : Feedback.shortChoice(lang, answer),
                    answer == null ? Ink.FADED : Ink.INK, false, false));
        }
        out.add(Entry.button("back", Material.ARROW, BACK, false));
        out.add(Entry.button("send", all ? Material.NETHER_STAR : Material.GRAY_DYE, SEND, all && unsent));
        return new Model(Page.FEEDBACK, Texts.t(lang, "Beta Journal · Feedback", "Beta-Journal · Feedback"), out);
    }

    // ------------------------------------------------------------------------------------------------ icons

    static Material stepIcon(Milestone milestone) {
        return switch (milestone) {
            case MEET_GUIDE -> Material.WRITABLE_BOOK;
            case QUESTS -> Material.FILLED_MAP;
            case GATHER -> Material.IRON_PICKAXE;
            case PET -> Material.LEAD;
            case BOSS -> Material.WITHER_SKELETON_SKULL;
            case DUNGEON -> Material.IRON_BARS;
            case ISLAND -> Material.OAK_BOAT;
        };
    }

    static Material questionIcon(String question) {
        return switch (question) {
            case Feedback.Q_OVERALL -> Material.SUNFLOWER;
            case Feedback.Q_FAVORITE -> Material.POPPY;
            case Feedback.Q_CONFUSING -> Material.SPYGLASS;
            default -> Material.RECOVERY_COMPASS;
        };
    }

    static Material choiceIcon(String choice) {
        return switch (choice) {
            case "great", "yes" -> Material.LIME_DYE;
            case "okay", "maybe" -> Material.YELLOW_DYE;
            case "rough", "no" -> Material.RED_DYE;
            case "quests" -> Material.WRITABLE_BOOK;
            case "gather" -> Material.IRON_PICKAXE;
            case "combat" -> Material.IRON_SWORD;
            case "pets" -> Material.BONE;
            case "dungeons" -> Material.ENDER_EYE;
            default -> Material.GRAY_DYE;
        };
    }
}
