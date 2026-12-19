package de.aetherion.beta.menu;

import de.aetherion.beta.BetaLang;
import de.aetherion.beta.Texts;

import java.util.List;

/** The four feedback questions and their answers, in the order a click turns through them. */
public final class Feedback {

    public static final String Q_OVERALL = "overall";
    public static final String Q_FAVORITE = "favorite";
    public static final String Q_CONFUSING = "confusing";
    public static final String Q_RETURN = "return";

    public record Question(String id, List<String> choices) {

        public String shortText(BetaLang lang) {
            return switch (id) {
                case Q_OVERALL -> Texts.t(lang, "Overall", "Eindruck");
                case Q_FAVORITE -> Texts.t(lang, "Favourite", "Liebling");
                case Q_CONFUSING -> Texts.t(lang, "Confusing", "Verwirrend");
                default -> Texts.t(lang, "Come back?", "Wieder da?");
            };
        }

        /** The whole question, for the tooltip. */
        public String longText(BetaLang lang) {
            return switch (id) {
                case Q_OVERALL -> Texts.t(lang, "How does it feel overall?", "Wie fühlt es sich insgesamt an?");
                case Q_FAVORITE -> Texts.t(lang, "What did you like most?", "Was hat dir am meisten gefallen?");
                case Q_CONFUSING -> Texts.t(lang, "What was most confusing?", "Was war am verwirrendsten?");
                default -> Texts.t(lang, "Would you come back?", "Würdest du wiederkommen?");
            };
        }

        /** The answer after {@code current} ({@code step} 1 forward, -1 back); none yet: the first or the last. */
        public String turn(String current, int step) {
            int at = choices.indexOf(current);
            if (at < 0) {
                return step >= 0 ? choices.get(0) : choices.get(choices.size() - 1);
            }
            return choices.get(Math.floorMod(at + step, choices.size()));
        }
    }

    public static final List<Question> QUESTIONS = List.of(
            new Question(Q_OVERALL, List.of("great", "okay", "rough")),
            new Question(Q_FAVORITE, List.of("quests", "gather", "combat", "pets", "dungeons")),
            new Question(Q_CONFUSING, List.of("nothing", "quests", "gather", "combat", "pets", "dungeons")),
            new Question(Q_RETURN, List.of("yes", "maybe", "no")));

    private Feedback() {
    }

    /** An answer as one short word for the page. */
    public static String shortChoice(BetaLang lang, String key) {
        return switch (key) {
            case "great" -> Texts.t(lang, "Great", "Super");
            case "okay" -> "Okay";
            case "rough" -> Texts.t(lang, "Rough", "Harzig");
            case "quests" -> "Quests";
            case "gather" -> Texts.t(lang, "Gathering", "Sammeln");
            case "combat" -> Texts.t(lang, "Combat", "Kampf");
            case "pets" -> "Pets";
            case "dungeons" -> "Dungeons";
            case "nothing" -> Texts.t(lang, "Nothing", "Nichts");
            case "yes" -> Texts.t(lang, "Yes", "Ja");
            case "maybe" -> Texts.t(lang, "Maybe", "Vielleicht");
            case "no" -> Texts.t(lang, "Not sure", "Eher nicht");
            default -> key;
        };
    }

    public static boolean complete(java.util.Map<String, String> answers) {
        for (Question question : QUESTIONS) {
            if (!answers.containsKey(question.id())) {
                return false;
            }
        }
        return true;
    }
}
