package de.aetherion.dungeons.hub;

import de.aetherion.core.exile.Say;
import de.aetherion.dungeons.ui.Desk;

import org.bukkit.entity.Player;

import java.util.List;

/**
 * What the people of the Undercroft say (2026-12-17, Robb's first run: "keine atleast super kurze introduction ...
 * das die npc´s evt bei bedarf was erklären"): the Keeper's welcome for a newcomer and the questions the Keeper, the
 * Scribe and the smith answer. Short on purpose, a line or two an answer; every fact is the one the code holds
 * (party of four, six seconds to raise a shade, the grade's four parts, ten shards a Core).
 */
final class HubTalk {

    private HubTalk() {
    }

    /** The Keeper's first words to someone who has never spoken to him. */
    static List<String> welcome(Player player) {
        return List.of(
                Say.t(player, "Welcome to the Undercroft. Below us lies the Deep: three floors, each harder than the one before.",
                        "Willkommen in der Unterkirche. Unter uns liegt die Tiefe: drei Ebenen, jede härter als die davor."),
                Say.t(player, "Go down alone or with up to three companions. At the bottom of every floor waits its master, "
                                + "and a Reliquary for each of you who brings it down.",
                        "Steig allein oder mit bis zu drei Gefährten hinab. Am Grund jeder Ebene wartet ihr Herr, und für "
                                + "jeden, der ihn bezwingt, ein Reliquiar."),
                Say.t(player, "Tell me when you are ready, or ask what you want to know.",
                        "Sag mir, wenn du bereit bist, oder frag, was du wissen willst."));
    }

    static String keeperOpener(Player player, boolean veteran) {
        return veteran ? Say.t(player, "Down again?", "Wieder hinab?")
                : Say.t(player, "Ready for the Deep?", "Bereit für die Tiefe?");
    }

    static List<Desk.Topic> keeper() {
        return List.of(
                new Desk.Topic("run", "How does a descent go?", "Wie läuft ein Abstieg?",
                        List.of("I open the door to your floor. Below, the Gate Warden waits: tell him you are ready.",
                                "A room wakes when you step in; clear it and its bars lift. The arrow top right and "
                                        + "your compass show the way.",
                                "Last, a warden holds the key to the arena. When the floor's master falls, a Reliquary "
                                        + "rises for each of you."),
                        List.of("Ich öffne dir die Tür zu deiner Ebene. Unten wartet der Torwächter: sag ihm, dass "
                                        + "ihr bereit seid.",
                                "Ein Raum erwacht, wenn ihr ihn betretet; räumt ihn, dann heben sich seine Gitter. Der "
                                        + "Pfeil oben rechts und dein Kompass zeigen den Weg.",
                                "Zuletzt hält ein Wächter den Schlüssel zur Arena. Fällt der Herr der Ebene, steigt "
                                        + "für jeden von euch ein Reliquiar aus dem Boden.")),
                new Desk.Topic("fall", "And if I fall?", "Und wenn ich falle?",
                        List.of("Nobody loses anything down here. Whoever falls becomes a shade and waits where they fell.",
                                "A companion who crouches beside them for six seconds raises them, and every cleared "
                                        + "room does too. If all of you fall, the run is lost."),
                        List.of("Hier unten verliert niemand etwas. Wer fällt, wird zum Schatten und wartet, wo er fiel.",
                                "Duckt sich ein Gefährte sechs Sekunden neben ihn, steht er wieder auf, und mit jedem "
                                        + "geräumten Raum ohnehin. Fallen alle, ist der Lauf verloren.")),
                new Desk.Topic("party", "With companions?", "Mit Gefährten?",
                        List.of("Up to four go together: invite them with /party invite and their name. When all of "
                                        + "you stand down here, your leader speaks to me.",
                                "Every extra one makes the foes tougher, but each of you gets their own Reliquary."),
                        List.of("Bis zu vier gehen gemeinsam: lade sie mit /party invite und ihrem Namen ein. Stehen "
                                        + "alle hier unten, spricht euer Anführer mit mir.",
                                "Mit jedem mehr halten die Gegner mehr aus, aber jeder von euch bekommt sein eigenes "
                                        + "Reliquiar.")),
                new Desk.Topic("gear", "What do I need?", "Was brauche ich?",
                        List.of("Your gear from above counts in full down here. For the first floor bring at least a "
                                        + "Combat II or III set with boosters, a T1 boss weapon and a decent pet; the "
                                        + "second asks for Combat IV or V.",
                                "The third you only get through with the Deep's own gear from the second floor, Cores "
                                        + "and boosters in it, and a high Dungeon level. The smith at the Reliquary "
                                        + "Bench tells you more."),
                        List.of("Deine Ausrüstung von oben zählt hier unten voll. Für die erste Ebene brauchst du "
                                        + "mindestens ein Kampf-II- oder -III-Set mit Boostern, eine T1-Bosswaffe und ein "
                                        + "ordentliches Pet; die zweite verlangt Kampf IV oder V.",
                                "Durch die dritte kommst du nur mit der Ausrüstung der Tiefe aus der zweiten Ebene, "
                                        + "mit Kernen und Boostern, und einem hohen Dungeon-Level. Mehr erzählt dir der "
                                        + "Schmied an der Reliquienbank.")));
    }

    static String scribeOpener(Player player) {
        return Say.t(player, "Every descent goes into my book.", "Jeder Abstieg steht in meinem Buch.");
    }

    static List<Desk.Topic> scribe() {
        return List.of(
                new Desk.Topic("grade", "How are runs graded?", "Wie wird gewertet?",
                        List.of("Four things count: your time against par, how often you fall, the secrets you find "
                                        + "and the side rooms you clear.",
                                "Grades run from S to D. The better yours, the more your Reliquary gives."),
                        List.of("Vier Dinge zählen: eure Zeit gegen das Soll, wie oft ihr fallt, gefundene "
                                        + "Geheimnisse und geräumte Seitenräume.",
                                "Die Wertung reicht von S bis D. Je besser sie ist, desto mehr gibt euer Reliquiar her.")),
                new Desk.Topic("secrets", "Secrets?", "Geheimnisse?",
                        List.of("Every floor hides one or two: a cracked wall, a loose grate, a dead end that is none.",
                                "Learn Chest Sight in the Dungeon tree and Reliquaries near you glow. From its third "
                                        + "rank on, your compass shows which rooms still hide a secret."),
                        List.of("Jede Ebene verbirgt ein, zwei Geheimnisse: eine rissige Wand, ein loses Gitter, "
                                        + "eine Sackgasse, die keine ist.",
                                "Lernst du im Dungeon-Baum Chest Sight, leuchten Reliquiare in deiner Nähe. Ab dem "
                                        + "dritten Rang zeigt dein Kompass, welche Räume noch ein Geheimnis bergen.")),
                new Desk.Topic("tallies", "What are Tallies?", "Was sind Tallies?",
                        List.of("The Deep's own coin. Every run pays them, the better the grade the more.",
                                "The smith at the Reliquary Bench takes them for his work."),
                        List.of("Die Münze der Tiefe. Jeder Lauf zahlt sie, je besser die Wertung, desto mehr.",
                                "Der Schmied an der Reliquienbank nimmt sie für seine Arbeit.")));
    }

    static String smithOpener(Player player) {
        return Say.t(player, "Let's see what you brought up from the Deep.", "Zeig her, was du aus der Tiefe mitbringst.");
    }

    static List<Desk.Topic> smith() {
        return List.of(
                new Desk.Topic("callings", "Callings?", "Berufungen?",
                        List.of("A chestplate of the Deep decides your calling: Bulwark, Shade, Vanguard, Sanctuary or "
                                        + "Spiritbind. Every further piece of the same calling makes it stronger.",
                                "In a run, Sneak and F call on its power. The chestplate tells you what it does."),
                        List.of("Ein Brustpanzer der Tiefe bestimmt deine Berufung: Bollwerk, Schatten, Vorhut, "
                                        + "Zuflucht oder Geistbund. Jedes weitere Teil derselben Berufung macht sie stärker.",
                                "Im Lauf rufst du ihre Kraft mit Schleichen und F. Der Brustpanzer sagt dir, was sie "
                                        + "tut.")),
                new Desk.Topic("cores", "Cores?", "Kerne?",
                        List.of("A Dungeon Core makes a piece of the Deep stronger in every stat, up to Core III. I set "
                                        + "it for you.",
                                "Ten Core Shards of a floor I join into one Core. Every cleared floor pays shards, the "
                                        + "better the grade the more."),
                        List.of("Ein Dungeon-Kern macht ein Teil der Tiefe in jedem Wert stärker, bis Kern III. Ich "
                                        + "setze ihn dir ein.",
                                "Zehn Kernsplitter einer Ebene füge ich dir zu einem Kern. Jede bezwungene Ebene "
                                        + "zahlt Splitter, je besser die Wertung, desto mehr.")),
                new Desk.Topic("recast", "Recast?", "Umschmieden?",
                        List.of("A piece that does not fit your calling I recast into another. Rung, Core and mark "
                                        + "stay; only its trait is rolled again.",
                                "If it is just the trait you dislike, I roll that again. Both cost Tallies."),
                        List.of("Passt ein Teil nicht zu deiner Berufung, schmiede ich es um. Sprosse, Kern und "
                                        + "Zeichen bleiben, nur die Eigenschaft wird neu gewürfelt.",
                                "Gefällt dir nur die Eigenschaft nicht, würfle ich sie neu. Beides kostet Tallies.")));
    }
}
