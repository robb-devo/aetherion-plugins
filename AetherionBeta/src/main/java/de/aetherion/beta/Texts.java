package de.aetherion.beta;

import java.util.ArrayList;
import java.util.List;

public final class Texts {

    /** Chat prefix for everything the journal says. */
    public static final String JOURNAL = "§d✦ §5Journal §8» ";

    private Texts() {
    }

    public static String t(BetaLang lang, String en, String de) {
        return lang == BetaLang.DE ? de : en;
    }

    /* ------------------------------------------------------------------ courier */

    /** Chat line when the talk bubbles are off. Keep short. */
    public static String npcSays(BetaLang lang, String line) {
        return t(lang, "§d✦ Patch Courier §8» §f", "§d✦ Patch-Kurier §8» §f") + line;
    }

    /**
     * What the courier says on a click, one short line (Robb 2026-12-19: he always talks, hands the book out again
     * and says that /beta works too). {@code first}: the player meets him for the first time.
     */
    public static String courierLine(BetaLang lang, String name, boolean first, boolean hadBook) {
        if (first) {
            return t(lang,
                    "Hey " + name + "! Thanks for testing. Here's your Beta Journal. /beta opens it too.",
                    "Hey " + name + "! Danke fürs Testen. Hier ist dein Beta-Journal. /beta öffnet es auch.");
        }
        if (hadBook) {
            return t(lang,
                    "Your journal is in your bag. /beta opens it anywhere.",
                    "Dein Journal ist in deiner Tasche. /beta öffnet es überall.");
        }
        return t(lang,
                "Lost it? Here's a fresh copy. /beta opens it anywhere.",
                "Verloren? Hier ist eine neue Kopie. /beta öffnet es überall.");
    }

    public static String bookGiven(BetaLang lang) {
        return t(lang, "§8+ §dBeta Journal", "§8+ §dBeta-Journal");
    }

    public static String alreadyHaveBook(BetaLang lang) {
        return t(lang, "§7You already carry your journal.", "§7Du hast dein Journal schon dabei.");
    }

    /* ------------------------------------------------------------------ titles */

    public static String adminTitle() {
        return "§5■ §0Beta · Analysis";
    }

    /* ------------------------------------------------------------------ milestones */

    public static String milestoneName(BetaLang lang, Milestone m) {
        return switch (m) {
            case MEET_GUIDE -> t(lang, "Meet the Patch Courier", "Den Patch-Kurier treffen");
            case QUESTS -> t(lang, "Talk to a quest giver", "Mit einem Questgeber reden");
            case GATHER -> t(lang, "Gather something", "Etwas sammeln");
            case PET -> t(lang, "Meet a pet", "Ein Pet kennenlernen");
            case BOSS -> t(lang, "Bring down a world boss", "Einen Welt-Boss legen");
            case DUNGEON -> t(lang, "Step into a dungeon", "Einen Dungeon betreten");
            case ISLAND -> t(lang, "Visit an island", "Eine Insel besuchen");
        };
    }

    /** A step as one or two short words for its line on the page. */
    public static String stepShort(BetaLang lang, Milestone m) {
        return switch (m) {
            case MEET_GUIDE -> t(lang, "Courier", "Kurier");
            case QUESTS -> "Quest";
            case GATHER -> t(lang, "Gathering", "Sammeln");
            case PET -> "Pet";
            case BOSS -> t(lang, "World boss", "Welt-Boss");
            case DUNGEON -> "Dungeon";
            case ISLAND -> t(lang, "Island", "Insel");
        };
    }

    public static String coins(int amount) {
        return String.format(java.util.Locale.US, "%,d", amount);
    }

    public static String milestoneHint(BetaLang lang, Milestone m) {
        return switch (m) {
            case MEET_GUIDE -> t(lang, "§7Talk to the Patch Courier in front of Miss Ledger's house.", "§7Sprich mit dem Patch-Kurier vor Miss Ledgers Haus.");
            case QUESTS -> t(lang, "§7Right-click any quest NPC.", "§7Rechtsklick auf einen Quest-NPC.");
            case GATHER -> t(lang, "§7Mine, farm, chop or fish.", "§7Minen, farmen, holzen oder angeln.");
            case PET -> t(lang, "§7Catch, equip or pat a pet.", "§7Ein Pet fangen, ausrüsten oder streicheln.");
            case BOSS -> t(lang, "§7Be there when a boss falls.", "§7Sei dabei, wenn ein Boss fällt.");
            case DUNGEON -> t(lang, "§7Enter any dungeon run.", "§7Starte einen beliebigen Dungeon-Run.");
            case ISLAND -> t(lang, "§7Your own or your guild's island.", "§7Deine eigene oder die Gilden-Insel.");
        };
    }

    public static List<String> milestoneLore(BetaLang lang, Milestone m, boolean done, boolean tracked) {
        List<String> lore = new ArrayList<>();
        lore.add(milestoneHint(lang, m));
        lore.add("");
        if (done && tracked) {
            lore.add(t(lang, "§a✔ Done §8· tracked", "§a✔ Erledigt §8· erkannt"));
        } else if (done) {
            lore.add(t(lang, "§e✔ Ticked by you", "§e✔ Von dir abgehakt"));
            lore.add(t(lang, "§8Turns green once the game sees it.", "§8Wird grün, sobald das Spiel es erkennt."));
        } else {
            lore.add(t(lang, "§8○ Open §8· ticks itself off", "§8○ Offen §8· hakt sich selbst ab"));
            lore.add(t(lang, "§8Already did it? Click to tick.", "§8Schon gemacht? Klick zum Abhaken."));
        }
        return lore;
    }

    /* ------------------------------------------------------------------ journal */

    public static String progressHeader(BetaLang lang) {
        return t(lang, "§d§lBeta Journal", "§d§lBeta-Journal");
    }

    public static String tracked(BetaLang lang, int done, int total) {
        return t(lang, "§7Progress  ", "§7Fortschritt  ") + "§f" + done + "§8/" + total;
    }

    public static String played(BetaLang lang, String duration) {
        return t(lang, "§7Played    §f", "§7Gespielt  §f") + duration;
    }

    public static String feedbackState(BetaLang lang, boolean submitted) {
        return submitted
                ? t(lang, "§7Feedback  §a✔ sent", "§7Feedback  §a✔ gesendet")
                : t(lang, "§7Feedback  §8not yet", "§7Feedback  §8noch offen");
    }

    public static String progressToast(BetaLang lang, String milestone, int done, int total) {
        return JOURNAL + "§a✔ §f" + milestone + " §8(" + done + "/" + total + ")";
    }

    public static String rewardReadyToast(BetaLang lang, String reward) {
        return JOURNAL + t(lang, "§eReward ready: §f", "§eBelohnung bereit: §f") + reward
                + " §8— §7/beta";
    }

    public static String rewardClaimed(BetaLang lang, String reward, String what) {
        return JOURNAL + t(lang, "§aClaimed §f", "§aAbgeholt: §f") + reward + " §8· " + what;
    }

    public static String rewardsOffline(BetaLang lang) {
        return JOURNAL + t(lang, "§cRewards are offline right now — try again later.",
                "§cBelohnungen sind gerade offline — später nochmal.");
    }

    public static String bookButton(BetaLang lang) {
        return t(lang, "§dGet a new journal", "§dNeues Journal holen");
    }

    /* ------------------------------------------------------------------ feedback */

    public static String rateButtonLore(BetaLang lang) {
        return t(lang, "§7Four quick picks — about 20 seconds.", "§7Vier schnelle Klicks — etwa 20 Sekunden.");
    }

    public static String submitted(BetaLang lang) {
        return JOURNAL + t(lang,
                "§aThanks — your feedback is on the beta board.",
                "§aDanke — dein Feedback liegt auf dem Beta-Board.");
    }

    public static String choice(BetaLang lang, String key) {
        return switch (key) {
            case "great" -> t(lang, "§aGreat", "§aSuper");
            case "okay" -> t(lang, "§eOkay", "§eOkay");
            case "rough" -> t(lang, "§cRough", "§cHarzig");
            case "quests" -> t(lang, "§fQuests", "§fQuests");
            case "gather" -> t(lang, "§fGathering", "§fGathering");
            case "combat" -> t(lang, "§fCombat / bosses", "§fCombat / Bosse");
            case "pets" -> t(lang, "§fPets", "§fPets");
            case "dungeons" -> t(lang, "§fDungeons", "§fDungeons");
            case "nothing" -> t(lang, "§7Nothing really", "§7Eigentlich nichts");
            case "yes" -> t(lang, "§aYes", "§aJa");
            case "maybe" -> t(lang, "§eMaybe", "§eVielleicht");
            case "no" -> t(lang, "§cNot sure", "§cEher nicht");
            default -> key;
        };
    }

    public static String submit(BetaLang lang) {
        return t(lang, "§a§lSubmit feedback", "§a§lFeedback absenden");
    }

    public static String needAnswers(BetaLang lang) {
        return t(lang, "§cPick an answer for each question.", "§cBitte jede Frage beantworten.");
    }

    public static String back(BetaLang lang) {
        return t(lang, "§eBack", "§eZurück");
    }
}
