package de.aetherion.farming.isle;

import org.bukkit.Material;

import java.util.List;
import java.util.Locale;

/**
 * The Farming Isle's cast (Brightwater Steps since 2026-12-12: the eight of Eldervale on their new places, plus the
 * miller at the top and the keeper of the wart cellar). Presets come from the isle's marks ({@code isle-cast.presets},
 * written by the generator's {@code places.py}); every NPC can also be placed anywhere with its DEV anchor.
 */
public enum IsleRole {

    WARDEN("Elsie Thatch", "Field Warden", "§a", "farm_elsie", true, Material.WHEAT,
            "Your isle board, tours and tips",
            List.of(
                    "Welcome to Brightwater Steps! Ask me anything, or just start pulling wheat.",
                    "Watch the rows. When a crop shines gold, harvest that one first.",
                    "Every corner of this valley has a name. Go find them all.",
                    "The steps by the stream climb with you. Farming 5 opens Goldacre."
            ),
            List.of(
                    "Willkommen auf Brightwater Steps! Frag mich alles, oder fang einfach mit dem Weizen an.",
                    "Achte auf die Reihen. Glänzt eine Pflanze golden, ernte die zuerst.",
                    "Jede Ecke dieses Tals hat einen Namen. Finde sie alle.",
                    "Die Stufen am Bach wachsen mit dir. Farming 5 öffnet Goldacre."
            )),
    CLERK("Hattie Sowerby", "Harvest Orders", "§6", "farm_hattie", true, Material.PAPER,
            "Orders board · sells prize crops",
            List.of(
                    "Fresh orders on the board, love. Coin's better than the trader's.",
                    "Got a prize crop? I'll pay for the weight.",
                    "The Oven House keeps ordering wheat. Bless them.",
                    "Deliver three and I'll pin up three more."
            ),
            List.of(
                    "Frische Aufträge am Brett, Schätzchen. Zahlt besser als der Händler.",
                    "Eine Preisernte dabei? Ich zahl nach Gewicht.",
                    "Das Ofenhaus bestellt ständig Weizen. Gott segne sie.",
                    "Liefer drei, und ich häng drei neue auf."
            )),
    BAKER("Bram Loafwright", "Oven House Baker", "§e", "farm_bram", false, Material.BREAD,
            "Bakes crops into farming food",
            List.of(
                    "Bring me crops, I'll bring you a reason to keep harvesting.",
                    "A Farmhand's Loaf before the rows. Doctor's orders. I'm not a doctor.",
                    "Golden Harvest Pie needs a prize crop. No, you can't use a normal carrot.",
                    "The wheel turns, the ovens burn. Best spot on the stream."
            ),
            List.of(
                    "Bring mir Ernte, ich geb dir einen Grund, weiterzuernten.",
                    "Ein Farmhand's Loaf vor der Arbeit. Ärztliche Anordnung. Ich bin kein Arzt.",
                    "Golden Harvest Pie braucht eine Preisernte. Nein, eine normale Karotte geht nicht.",
                    "Das Rad dreht sich, die Öfen glühen. Bester Platz am Bach."
            )),
    GRANARY("Gus Tallybarrel", "Granary Keeper", "§b", "farm_gus", false, Material.BOOK,
            "Crop Mastery ledger",
            List.of(
                    "Every carrot you pull goes in my ledger. Every single one.",
                    "Mastery pays forever. Crop Fortune doesn't wear off.",
                    "Harvests on this isle count double in my book.",
                    "Pumpkins and melons grow out back now. I count those too."
            ),
            List.of(
                    "Jede Karotte, die du ziehst, kommt in mein Buch. Jede einzelne.",
                    "Meisterschaft zahlt für immer. Ernte-Fortune nutzt sich nicht ab.",
                    "Ernten auf dieser Insel zählen in meinem Buch doppelt.",
                    "Kürbisse und Melonen wachsen jetzt hinterm Haus. Die zähl ich auch."
            )),
    BEEKEEPER("Old Wren", "Beekeeper", "§e", "farm_wren", true, Material.HONEYCOMB,
            "Isle events · Bee Bloom · Harvest Moon",
            List.of(
                    "The hives get restless every twenty minutes or so. Watch the fields.",
                    "When the bees bloom a field, harvest there. Double the fun.",
                    "Harvest Moon nights, the ground gives up its prizes.",
                    "The meadow's mine and the bees'. Mostly the bees'."
            ),
            List.of(
                    "Die Stöcke werden etwa alle zwanzig Minuten unruhig. Behalt die Felder im Blick.",
                    "Wenn die Bienen ein Feld zum Blühen bringen, ernte dort. Doppelter Spaß.",
                    "In Erntemond-Nächten gibt der Boden seine Preise her.",
                    "Die Wiese gehört mir und den Bienen. Meistens den Bienen."
            )),
    PIP("Pip", "Farmhand", "§a", "farm_pip", false, Material.WOODEN_HOE,
            "Tips from the rows",
            List.of(
                    "Harvest spread breaks the neighbours too. Wide rows, wide smile.",
                    "The crows bully the new folk. Click them twice if they're bold.",
                    "I found a prize potato once. Sold it. Regret it.",
                    "The higher steps get the morning sun first. Lucky them."
            ),
            List.of(
                    "Harvest Spread erntet die Nachbarn mit. Breite Reihen, breites Grinsen.",
                    "Die Krähen ärgern die Neuen. Klick sie zweimal, wenn sie frech sind.",
                    "Ich hab mal eine Preiskartoffel gefunden. Verkauft. Bereut.",
                    "Die oberen Stufen kriegen die Morgensonne zuerst. Glückspilze."
            )),
    MARTA("Marta", "Farmhand", "§a", "farm_marta", true, Material.HAY_BLOCK,
            "Tips from the rows",
            List.of(
                    "The well's sweet. The stream's sweeter. Don't tell the well.",
                    "A shining crop won't wait. Grab it before the gold fades.",
                    "The Harvest Hall has the Warden. She knows everything.",
                    "Hattie pays more than the trader. Always check the board first."
            ),
            List.of(
                    "Der Brunnen ist süß. Der Bach ist süßer. Sag's nicht dem Brunnen.",
                    "Eine glänzende Pflanze wartet nicht. Schnapp sie, bevor das Gold verblasst.",
                    "In der Harvest Hall sitzt die Hüterin. Die weiß alles.",
                    "Hattie zahlt mehr als der Händler. Schau immer zuerst aufs Brett."
            )),
    TOBIAS("Tobias", "Scarecrow Tinker", "§7", "farm_tobias", false, Material.CARVED_PUMPKIN,
            "Birds, scarecrows, Golden Hour",
            List.of(
                    "Scarecrows draw the flocks. Clear the wave and you get Golden Hour.",
                    "Longer Golden Hour in your Farming tree makes every wave pay off longer.",
                    "Golden Hour stacks with your gear. Plan your harvest around it.",
                    "I built every scarecrow on this isle. Some of them look like me."
            ),
            List.of(
                    "Vogelscheuchen locken die Schwärme. Räum die Welle ab, dann gibt's Golden Hour.",
                    "Longer Golden Hour in deinem Farming-Baum lässt jede Welle länger zahlen.",
                    "Golden Hour addiert sich zu deiner Ausrüstung. Plan deine Ernte danach.",
                    "Jede Vogelscheuche auf dieser Insel hab ich gebaut. Manche sehen aus wie ich."
            )),
    MILLER("Ansel Grist", "Miller", "§f", "farm_miller", false, Material.SUGAR,
            "The mill at the top of the valley",
            List.of(
                    "Up here the water's still young. It runs down every step you climbed.",
                    "The sails never stop. Neither does the grain, if you keep it coming.",
                    "The Haymaker's the tool for these heights. Compressed potato, compressed wheat, your Barnstorm Rake.",
                    "That walled plot by the spring? Kept for something. Don't ask me what yet."
            ),
            List.of(
                    "Hier oben ist das Wasser noch jung. Es läuft jede Stufe hinab, die du geklettert bist.",
                    "Die Flügel stehen nie still. Das Korn auch nicht, wenn du nachlieferst.",
                    "The Haymaker ist das Werkzeug für diese Höhen. Compressed Potato, Compressed Wheat, deine Barnstorm Rake.",
                    "Das ummauerte Stück an der Quelle? Ist für etwas reserviert. Frag mich noch nicht, wofür."
            )),
    CELLAR_KEEPER("Morwen Cask", "Cellar Keeper", "§4", "farm_cellar", true, Material.NETHER_WART,
            "Nether Wart in the Granary's cellar",
            List.of(
                    "Down the stair, under the Granary. Wart likes the dark and the soul sand.",
                    "Nobody else grows Nether Wart. Every T5 piece wants it. Think on that.",
                    "Mind your head on the vault. Everyone forgets the vault.",
                    "Wart doesn't care for sun or water. Just patience. Like me."
            ),
            List.of(
                    "Die Treppe runter, unter der Kornkammer. Warzen mögen Dunkel und Seelensand.",
                    "Sonst baut niemand Netherwarzen an. Jedes T5-Teil will sie. Denk mal drüber nach.",
                    "Pass auf deinen Kopf am Gewölbe auf. Jeder vergisst das Gewölbe.",
                    "Warzen brauchen weder Sonne noch Wasser. Nur Geduld. Wie ich."
            ));

    private final String display;
    private final String title;
    private final String color;
    private final String castId;
    private final boolean slim;
    private final Material icon;
    private final String role;
    private final List<String> barks;
    private final List<String> barksDe;

    IsleRole(String display, String title, String color, String castId, boolean slim,
             Material icon, String role, List<String> barks, List<String> barksDe) {
        this.display = display;
        this.title = title;
        this.color = color;
        this.castId = castId;
        this.slim = slim;
        this.icon = icon;
        this.role = role;
        this.barks = barks;
        this.barksDe = barksDe;
    }

    public String display() {
        return display;
    }

    public String title() {
        return title;
    }

    public String color() {
        return color;
    }

    /** Painted skin of the FancyNpcs body: {@code skins/cast/<castId>.png} in this plugin's jar. */
    public String castId() {
        return castId;
    }

    /** True when the skin uses the slim (3 px) arm model. */
    public boolean slim() {
        return slim;
    }

    public Material icon() {
        return icon;
    }

    /** What the NPC does, for DEV lore and hologram hints. */
    public String role() {
        return role;
    }

    public List<String> barks() {
        return barks;
    }

    /** The lines in the player's language (German only for whoever chose it). */
    public List<String> barks(org.bukkit.entity.Player player) {
        return de.aetherion.core.api.AetherServices.german(player) && barksDe != null ? barksDe : barks;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Short first name for chat prefixes ("Hattie »"). */
    public String shortName() {
        int space = display.indexOf(' ');
        return display.startsWith("Old ") || space < 0 ? display : display.substring(0, space);
    }

    public boolean flavorOnly() {
        return this == PIP || this == MARTA || this == TOBIAS || this == MILLER || this == CELLAR_KEEPER;
    }

    public static IsleRole byId(String id) {
        if (id == null) {
            return null;
        }
        try {
            return valueOf(id.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
