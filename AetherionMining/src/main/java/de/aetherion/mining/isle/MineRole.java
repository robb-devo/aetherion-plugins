package de.aetherion.mining.isle;

import org.bukkit.Material;

import java.util.List;
import java.util.Locale;

/**
 * The Mining Eldervale cast. There are six of them, spread from the Landing down to the Last Lamp,
 * so learning the isle means walking it top to bottom. Preset spots were measured from the schematic
 * (config {@code mine-cast.presets}). Each NPC can also be moved with its DEV anchor.
 *
 * <p>None of them replace the Quests NPCs already on the isle (Surveyor, Ore Ledger, the Eldervale
 * welcome). Those keep their dialogue. This cast only runs the Mining loops. The one exception since
 * 2026-12-04: Brann took over the Forgehand's anvil up top, so the isle has one forge.
 */
public enum MineRole {

    LAMPWARDEN("Old Wick", "Lampwarden", "§e", "mine_wick", false, Material.LANTERN,
            "Mine Compass · districts · depth card",
            List.of(
                    "Every lamp on this rock is mine. Every dark bit is yours.",
                    "Seven quarries, four depths, one old man with a ladder. Ask me where.",
                    "The Undercroft's lit by nothing. Take a lantern in your off-hand or learn the walls by feel.",
                    "Heard a bell? That's the mountain. Heard two? Run.",
                    "They call it Glimmerwater because nobody could spell the old name.",
                    "Lost seven of my old lamps in the last rockfall. If you find one lying about, it's mine."
            )),
    CLERK("Otto Brassbuckle", "Contract Office", "§6", "mine_otto", false, Material.WRITABLE_BOOK,
            "Foreman Contracts · shifts · rerolls",
            List.of(
                    "Three jobs, one stamp, no refunds. Sign here.",
                    "Deep shifts pay better. Deep shifts also have fewer ceilings.",
                    "The Mint wants gold. The Mint always wants gold.",
                    "Hand it in with me. The Foreman doesn't do paperwork. The Foreman does shouting.",
                    "Your Union Card is the only thing in this office that's worth more than the desk."
            )),
    COOK("Nan Coalbright", "The Hearth", "§c", "mine_nan", true, Material.BAKED_POTATO,
            "Miner's rations · mining-only buffs",
            List.of(
                    "Eat before you go down. Nobody's ever mined well on an empty stomach and a full head.",
                    "I take payment in ore. Coins taste of pockets.",
                    "Pasty's for the long haul. Coffee's for the rhythm. The broth is for bragging.",
                    "One ration at a time, love. Your stomach's not a sack.",
                    "Bring me a specimen and I'll make you something you'll tell your grandchildren about."
            )),
    ASSAYER("Ilse Veyne", "Assay Office", "§d", "mine_ilse", true, Material.AMETHYST_SHARD,
            "Specimen Cabinet · collections · records",
            List.of(
                    "Carats don't lie. Miners do. Put it on the scale.",
                    "A Perfect grade is rarer than an honest foreman.",
                    "Heartstones only grow in the Amethyst Mine. The mountain keeps the best in the basement.",
                    "Fill a row and the whole seam starts paying you respect.",
                    "The record board's up there. Your name isn't. Yet."
            )),
    FORGEMASTER("Brann Emberlock", "The Forge", "§6", "mine_brann", false, Material.ANVIL,
            "Blueprint tools · marks · wares",
            List.of(
                    "Ore's just rock that hasn't met me yet.",
                    "Temper the head, trust the swing. Blueprint tool or plain pick, it all crosses this anvil.",
                    "Reputation here isn't bought. It's hammered.",
                    "Every Forge Mark stays with you. The steel forgets, the smith doesn't.",
                    "Heat Ward before the Emberseam. I'm not scraping you off the walls again."
            )),
    HERMIT("Hollis Underhill", "Last Lamp", "§3", "mine_hollis", false, Material.SOUL_LANTERN,
            "Depth records · deep trade · Stonejaw bounty",
            List.of(
                    "You made it down. Most turn back at the Fangs.",
                    "Down here the rock listens. Mine loud and something answers.",
                    "Stonejaw's out there. Big as a cart, twice as rude. Bring me its jaw.",
                    "Flares and canaries, fair price, paid in ore. Nobody down here takes coins seriously.",
                    "The lower you mine, the better it pays. The walls know it too."
            ));

    private final String display;
    private final String title;
    private final String color;
    private final String castId;
    private final boolean slim;
    private final Material icon;
    private final String role;
    private final List<String> barks;

    MineRole(String display, String title, String color, String castId, boolean slim,
             Material icon, String role, List<String> barks) {
        this.display = display;
        this.title = title;
        this.color = color;
        this.castId = castId;
        this.slim = slim;
        this.icon = icon;
        this.role = role;
        this.barks = barks;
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

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** First name for chat prefixes ("Otto »", "Old Wick »"). */
    public String shortName() {
        int space = display.indexOf(' ');
        return display.startsWith("Old ") || space < 0 ? display : display.substring(0, space);
    }

    public static MineRole byId(String id) {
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
