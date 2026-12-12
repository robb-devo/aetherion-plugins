package de.aetherion.fishing.isle;

import org.bukkit.Material;

import java.util.List;
import java.util.Locale;

/**
 * The Fishing Isle cast (Skywater, 2026-12-12): six people along the harbour and the piers, so a visit walks the isle;
 * the Pier Warden keeps the gates, the Smoker takes the strand's deliveries.
 * Presets are standable spots measured from the schematic (config {@code isle-cast.presets});
 * every NPC can also be placed anywhere with its DEV anchor.
 */
public enum LakeRole {

    HARBOURMASTER("Maren Hollowtide", "Harbourmaster", "§b", "lake_maren", true, Material.FISHING_ROD,
            "Angler card · waters · records",
            List.of(
                    "Welcome to Skywater. Every water on this isle has its own fish. Go meet them.",
                    "Keep your streak clean and the water warms up. Boiling water brings the big ones.",
                    "The gates open as you grow. The lake doesn't hurry, and neither should you.",
                    "When the bells ring, drop what you're doing and fish."
            ),
            List.of(
                    "Willkommen in Skywater. Jedes Gewässer hier hat seine eigenen Fische. Lern sie kennen.",
                    "Halt deine Serie sauber, dann wird das Wasser warm. Kochendes Wasser bringt die Großen.",
                    "Die Tore gehen auf, wenn du wächst. Der See hat keine Eile, und du solltest auch keine haben.",
                    "Wenn die Glocken läuten, lass alles liegen und angle."
            )),
    BAIT("Tilly Brinewater", "Bait Shack", "§e", "lake_tilly", true, Material.KELP,
            "Turns your catch into bait",
            List.of(
                    "Bait's made of fish. Circle of life, love. Mostly the fish's.",
                    "Glow Grubs after dark. Trust me. Or trust the eels.",
                    "Emperor's Feast is dear because emperors are dear.",
                    "A missed bite still eats the bait. That's not me, that's the fish."
            ),
            List.of(
                    "Köder macht man aus Fisch. Der Kreis des Lebens, Schatz. Meistens der des Fisches.",
                    "Leuchtmaden nach Einbruch der Dunkelheit. Glaub mir. Oder glaub den Aalen.",
                    "Kaiserschmaus ist teuer, weil Kaiser teuer sind.",
                    "Ein verpasster Biss frisst den Köder trotzdem. Das bin nicht ich, das ist der Fisch."
            )),
    TAXIDERMIST("Odile Marsh", "Taxidermist", "§d", "lake_odile", true, Material.TROPICAL_FISH,
            "Angler's Log · buys trophies",
            List.of(
                    "Bring me the heavy ones. I pay by weight, not by excuses.",
                    "Every species in the Log has a hint. Read it. Then go get wet.",
                    "I've mounted a Reed Pike that bit me back. Twice.",
                    "Records are for breaking. Mine included."
            ),
            List.of(
                    "Bring mir die Schweren. Ich zahle nach Gewicht, nicht nach Ausreden.",
                    "Jede Art im Buch hat einen Hinweis. Lies ihn. Dann mach dich nass.",
                    "Ich habe einen Schilfhecht ausgestopft, der zurückgebissen hat. Zweimal.",
                    "Rekorde sind zum Brechen da. Meine auch."
            )),
    LAKEWATCHER("Old Finn", "Lakewatcher", "§3", "lake_finn", false, Material.SPYGLASS,
            "Shoal · Silver Run · the Eldermaw",
            List.of(
                    "Watch the water. When it boils, that's the shoal.",
                    "The reeds come first. Pike in there, and they don't forgive a slow hand.",
                    "Rainy night up in the tarns? Something pale swims there. You didn't hear it from me.",
                    "Forty years I've watched this lake. It watches back."
            ),
            List.of(
                    "Beobachte das Wasser. Wenn es kocht, ist das der Schwarm.",
                    "Zuerst das Schilf. Da drin sind Hechte, und die verzeihen keine langsame Hand.",
                    "Regennacht oben an den Bergseen? Da schwimmt was Blasses. Von mir hast du das nicht.",
                    "Vierzig Jahre beobachte ich diesen See. Er beobachtet zurück."
            )),
    PIER_WARDEN("Brannoc Vell", "Pier Warden", "§9", "lake_warden", false, Material.LEAD,
            "The gates · who may go where",
            List.of(
                    "The Long Pier opens at Fishing twelve. Not a day sooner, not for anyone.",
                    "Gull Rock and Heron Rock. The rares come in there when the light goes.",
                    "Bell Rock's gate is mine too. The Deep is no place for a soft line.",
                    "Gates aren't walls. They're promises the lake keeps."
            ),
            List.of(
                    "Der Lange Steg öffnet bei Fishing zwölf. Keinen Tag früher, für niemanden.",
                    "Möwenfels und Reiherfels. Die Seltenen kommen da rein, wenn das Licht geht.",
                    "Das Tor zum Glockenfels gehört auch mir. Die Tiefe ist kein Ort für eine weiche Schnur.",
                    "Tore sind keine Mauern. Sie sind Versprechen, die der See hält."
            )),
    SMOKER("Hesk Tarrow", "Smoke House", "§6", "lake_smoker", false, Material.CAMPFIRE,
            "Smokes cod · takes trophies",
            List.of(
                    "Cod, salt and oak smoke. That's the whole trade.",
                    "Pressed cod keeps through winter. Loose cod keeps till Tuesday.",
                    "Every fish on my wall was somebody's best day.",
                    "Stand downwind if you like your eyes."
            ),
            List.of(
                    "Kabeljau, Salz und Eichenrauch. Das ist das ganze Handwerk.",
                    "Gepresster Kabeljau hält den Winter. Loser Kabeljau hält bis Dienstag.",
                    "Jeder Fisch an meiner Wand war der beste Tag von irgendwem.",
                    "Stell dich gegen den Wind, wenn dir deine Augen lieb sind."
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

    LakeRole(String display, String title, String color, String castId, boolean slim,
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

    public String role() {
        return role;
    }

    public List<String> barks() {
        return barks;
    }

    /** The barks in the player's language (English unless they chose German). */
    public List<String> barks(org.bukkit.entity.Player player) {
        return de.aetherion.fishing.Feed.t(player, "en", "de").equals("de") ? barksDe : barks;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** First name for chat prefixes ("Tilly »"). */
    public String shortName() {
        int space = display.indexOf(' ');
        return display.startsWith("Old ") || space < 0 ? display : display.substring(0, space);
    }

    public static LakeRole byId(String id) {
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
