package de.aetherion.items.menu;

import de.aetherion.beta.BetaJournal.Reward;
import de.aetherion.beta.BetaJournal.State;
import de.aetherion.beta.BetaLang;
import de.aetherion.beta.Milestone;
import de.aetherion.beta.data.BetaPlayerData;
import de.aetherion.beta.menu.BetaPages;
import de.aetherion.beta.menu.Feedback;
import de.aetherion.core.api.JournalText;
import de.aetherion.core.api.PageMotion;
import de.aetherion.core.api.TextWidth;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Beta Journal's pages (AetherionBeta {@link BetaPages}): every line fits its page uncut, and with
 * {@code -Dbeta.samples=<file>} the pages go to the client probe (with their icons: the fourth head field
 * {@code items=slot:MATERIAL,...}).
 */
class BetaJournalSamplesTest {

    @AfterEach
    void journalOff() {
        JournalText.setEnabled(false);
    }

    /**
     * Left page lines end at 57 px, right page lines at 52 (JournalPage.LEAF_*_MAX); row 0 has one line only.
     * English only: German gets its own pass at the very end (Robb 2026-12-19), until then a long word is cut.
     */
    @Test
    void everyLineFits() {
        for (BetaLang lang : List.of(BetaLang.EN)) {
            for (BetaPages.Model model : scenes(lang).stream().map(Scene::model).toList()) {
                for (BetaPages.Entry entry : model.entries()) {
                    if (!entry.isLine() || entry.text() == null) {
                        continue;
                    }
                    int width = TextWidth.legacy(entry.text());
                    assertNotEquals(TextWidth.UNKNOWN, width, entry.text());
                    int max = entry.right() ? 52 : 57;
                    if (entry.row() == 0 || !entry.text().contains(" ")) {
                        assertTrue(width <= max, lang + " " + model.page() + ": '" + entry.text() + "' is " + width
                                + " px, the page has " + max);
                    }
                }
            }
        }
    }

    @Test
    void stepsAndRewardsKeepTheirPlaces() {
        BetaPages.Model main = scenes(BetaLang.EN).get(0).model();
        assertEquals(Milestone.values().length + 2 + 4, main.entries().size(), "7 steps, rewards, feedback, 4 buttons");
        for (BetaPages.Entry entry : main.entries()) {
            for (BetaPages.Entry other : main.entries()) {
                if (entry != other) {
                    for (int a : entry.slots()) {
                        for (int b : other.slots()) {
                            assertNotEquals(a, b, entry.key() + " and " + other.key() + " overlap");
                        }
                    }
                }
            }
        }
    }

    @Test
    void samples() throws IOException {
        String out = System.getProperty("beta.samples");
        if (out == null) {
            return;
        }
        JournalText.setEnabled(true);
        PageMotion.Table table = JournalArt.pageMotion();
        List<String> lines = new ArrayList<>();
        for (BetaLang lang : BetaLang.values()) {
            for (Scene scene : scenes(lang)) {
                Component title = scene.model().leaf().title();
                StringBuilder items = new StringBuilder("items=");
                StringBuilder layout = new StringBuilder();
                char[] picture = ".........".repeat(6).toCharArray();
                for (BetaPages.Entry entry : scene.model().entries()) {
                    items.append(items.length() > 6 ? "," : "").append(entry.slot()).append(':').append(entry.icon().name());
                    picture[entry.slot()] = 'B';
                }
                for (int row = 0; row < 6; row++) {
                    layout.append(row > 0 ? "/" : "").append(picture, row * 9, 9);
                }
                String name = "beta_" + scene.name() + (lang == BetaLang.DE ? "_de" : "");
                lines.add(name + " 6 " + layout + " " + items + "\t"
                        + GsonComponentSerializer.gson().serialize(PageMotion.preview(title, title, 0, table)));
            }
        }
        Path file = Path.of(out);
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    private record Scene(String name, BetaPages.Model model) {
    }

    /** A tester two steps in with a reward waiting, one who is through, the rewards and the feedback half done. */
    private static List<Scene> scenes(BetaLang lang) {
        BetaPlayerData early = new BetaPlayerData(UUID.randomUUID());
        early.setLang(lang);
        early.mark(Milestone.MEET_GUIDE, true);
        early.mark(Milestone.QUESTS, true);
        early.mark(Milestone.GATHER, true);
        early.toggleManual(Milestone.PET);
        Function<Reward, State> earlyRewards = reward -> reward == Reward.FIRST_STEPS ? State.READY : State.LOCKED;

        BetaPlayerData done = new BetaPlayerData(UUID.randomUUID());
        done.setLang(lang);
        for (Milestone milestone : Milestone.values()) {
            done.mark(milestone, true);
        }
        done.setSubmitted(true);
        Function<Reward, State> doneRewards = reward -> State.CLAIMED;
        Function<Reward, State> someRewards = reward -> switch (reward) {
            case FIRST_STEPS -> State.CLAIMED;
            case HALFWAY -> State.READY;
            default -> State.LOCKED;
        };

        BetaPlayerData asked = new BetaPlayerData(UUID.randomUUID());
        asked.setLang(lang);
        asked.answer(Feedback.Q_OVERALL, "great");
        asked.answer(Feedback.Q_FAVORITE, "dungeons");

        BetaPlayerData answered = new BetaPlayerData(UUID.randomUUID());
        answered.setLang(lang);
        answered.answer(Feedback.Q_OVERALL, "okay");
        answered.answer(Feedback.Q_FAVORITE, "gather");
        answered.answer(Feedback.Q_CONFUSING, "nothing");
        answered.answer(Feedback.Q_RETURN, "maybe");

        Function<Reward, Integer> coins = reward -> switch (reward) {
            case FIRST_STEPS -> 250;
            case HALFWAY -> 750;
            case FULL_CLEAR -> 2000;
            case FEEDBACK -> 500;
        };
        return List.of(
                new Scene("main", BetaPages.main(early, earlyRewards, true, true)),
                new Scene("main_done", BetaPages.main(done, doneRewards, false, false)),
                new Scene("rewards", BetaPages.rewards(early, someRewards, coins)),
                new Scene("feedback", BetaPages.feedback(asked, true)),
                new Scene("feedback_ready", BetaPages.feedback(answered, true)));
    }
}
