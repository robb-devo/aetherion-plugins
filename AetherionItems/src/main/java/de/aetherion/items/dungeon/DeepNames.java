package de.aetherion.items.dungeon;

/**
 * Names and one line of story for every piece of dungeon gear, in English (the tooltip's own language; German is
 * the twin in {@code lang/de.yml}). Floor 1 is the Warden's Prison, Floor 2 the frozen garrison of the Frostbound,
 * Floor 3 the burnt court of the Throne of Ashes. Tables read [rung - 1][calling][helmet, chestplate, leggings,
 * boots, the calling's weapon].
 */
public final class DeepNames {

    private static final String[] FLOOR = {"The Warden's Prison", "The Frozen Garrison", "The Throne of Ashes"};

    private static final String[][] SET = {
            {"Turnkey", "Escapist", "Riot Warden", "Chaplain", "Whisperer"},
            {"Gatewatch", "Whiteout", "Winter Lancer", "Hearthkeeper", "Rimeseer"},
            {"Throneguard", "Cinder Knife", "Ash Marshal", "Almoner", "Pyre Augur"},
    };
    private static final String[][][] NAME = {
            {
                    {"Turnkey's Iron Visor", "Turnkey's Gaol Plate", "Turnkey's Cellblock Greaves", "Turnkey's Shackle Sabatons", "Turnkey's Cell Maul"},
                    {"Escapist's Hood", "Escapist's Ragged Vest", "Escapist's Tunnel Wraps", "Escapist's Silent Soles", "Escapist's Shortbow"},
                    {"Riot Warden's Helm", "Riot Warden's Hauberk", "Riot Warden's Tassets", "Riot Warden's Treads", "Riot Warden's Breaker"},
                    {"Chaplain's Cowl", "Chaplain's Vestment", "Chaplain's Penitent Robes", "Chaplain's Pilgrim Sandals", "Chaplain's Censer"},
                    {"Whisperer's Circlet", "Whisperer's Mantle", "Whisperer's Wraps", "Whisperer's Steps", "Whisperer's Rod"},
            },
            {
                    {"Gatewatch's Frozen Bascinet", "Gatewatch's Rime Cuirass", "Gatewatch's Icebound Greaves", "Gatewatch's Hoarfrost Sabatons", "Gatewatch's Portcullis Maul"},
                    {"Whiteout Snow Mask", "Whiteout Drift Cloak", "Whiteout Pale Wraps", "Whiteout Powder Steps", "Whiteout Icicle Bow"},
                    {"Winter Lancer's Crested Helm", "Winter Lancer's Frost Mail", "Winter Lancer's Rime Tassets", "Winter Lancer's Ice Cleats", "Winter Lancer's Sabre"},
                    {"Hearthkeeper's Wool Hood", "Hearthkeeper's Ember Coat", "Hearthkeeper's Quilted Skirts", "Hearthkeeper's Felt Boots", "Hearthkeeper's Brazier"},
                    {"Rimeseer's Frost Veil", "Rimeseer's Hoarfrost Shawl", "Rimeseer's Windbound Wraps", "Rimeseer's Snowshoes", "Rimeseer's Icicle Wand"},
            },
            {
                    {"Throneguard's Scorched Greathelm", "Throneguard's Cinder Plate", "Throneguard's Slag Greaves", "Throneguard's Ember Sabatons", "Throneguard's Brazier Maul"},
                    {"Cinder Knife's Soot Cowl", "Cinder Knife's Smoke Jerkin", "Cinder Knife's Ashfall Wraps", "Cinder Knife's Coal Steps", "Cinder Knife's Smoke Bow"},
                    {"Ash Marshal's Burnt Crest", "Ash Marshal's Court Hauberk", "Ash Marshal's Scorched Tassets", "Ash Marshal's Kiln Treads", "Ash Marshal's Court Blade"},
                    {"Almoner's Ashen Hood", "Almoner's Ember Vestment", "Almoner's Charred Robes", "Almoner's Cinder Sandals", "Almoner's Thurible"},
                    {"Pyre Augur's Smoke Crown", "Pyre Augur's Pyre Mantle", "Pyre Augur's Emberbound Wraps", "Pyre Augur's Ash Walkers", "Pyre Augur's Firebrand"},
            },
    };
    private static final String[][][] LINE = {
            {
                    {"Every door on the block answered to this face.", "Dented where the riot pushed. It did not move.", "Walked the same corridor ten thousand times.", "The chains are still attached. Somebody kept the key.", "The key ring melted into a fist."},
                    {"Stitched from a cell blanket. Smells like freedom.", "Nineteen pockets. Eighteen of them hold a spoon.", "Worn crawling through a tunnel nobody finished.", "Never squeaked once. The guards hated that.", "Strung with cell-door wire. Fires before you decide."},
                    {"Visor down, opinions off.", "Chain links from the old cell doors, reforged.", "Built for standing in a doorway and meaning it.", "Tread pattern: the floor of D Block.", "Broke up the last riot. Started the next one."},
                    {"He heard every confession. He told the Warden none.", "Candle wax, iron thread, and a stubborn prayer.", "Knees worn through on the chapel stone.", "Walked the infirmary rows every night.", "Still smokes. The chapel incense never ran out."},
                    {"It hums when the Warden is near. It is always humming.", "The walls talked. Somebody stitched down what they said.", "Quiet steps. Something below listens anyway.", "Leaves no prints. Leaves a rumour.", "A guard's lantern pole. The light went out and the voices moved in."},
            },
            {
                    {"The visor froze shut. He kept watching anyway.", "The frost found every seam and sealed it.", "Stood at the gate so long the gate grew around them.", "Each step cracks the floor a little. The floor stopped complaining.", "A gate bar with a grip. The gate was not asked."},
                    {"You see its breath. Never its face.", "White on white. The sentries never filed a report.", "Bound tight against the cold and against being heard.", "Fresh snow, no tracks. That is the whole trick.", "The string is frozen sinew. It sings one cold note."},
                    {"The crest is an icicle now. Regulation length.", "Every ring is rimed. It still turns a blade.", "Marched north on orders. The orders froze first.", "Grip on ice is half the fight. The other half is the sabre.", "Drawn once in the long winter and never quite sheathed."},
                    {"Smells of smoke and broth. The garrison followed it home.", "Lined with warm stones. They never went cold.", "Patched by every soldier who owed her a winter.", "Soft on the stair. The sick ward slept through her rounds.", "The last fire in the fort, carried on a pole."},
                    {"Reads the frost on a window like a letter.", "The wind wrote on it. Most of it is warnings.", "Tied with knots that name the four winds.", "Walks on the drift. The drift remembers who.", "It points north. Then it points at you."},
            },
            {
                    {"It looked at the fire and did not look away.", "The court burned around it. The plate only blackened.", "Molten once. It cooled in the shape of a last stand.", "The embers in the soles never went out.", "A throne-room brazier with the throne room knocked off."},
                    {"The court never saw a face. Only soot where one had been.", "Smells of someone else's chimney.", "Ash falls quietly. So did everyone it followed.", "Walks through the coals. Leaves them cold.", "The arrow arrives before the smoke clears."},
                    {"The plume burned off. The rank stayed.", "The mail of the Sovereign's last parade.", "Singed at the edge of every order given.", "Fired hard in the great blaze. They do not wear down.", "Knighted nobody. Unknighted several."},
                    {"Gave alms to the burnt court. It gave back ash.", "Warm to the touch. It remembers being a blessing.", "The hem burned first. The prayers held longer.", "Walked the coals to reach the wounded.", "Swings slow. What it smokes out stays healed."},
                    {"Reads the smoke. The smoke has only bad news.", "Woven from what the pyre would not take.", "The embers in the weave blink like eyes.", "Every step leaves a small grey answer.", "Pulled from the Sovereign's pyre still burning. It still is."},
            },
    };

    private DeepNames() {
    }

    /** The floor a rung comes from, as a place. */
    public static String floor(int rung) {
        return FLOOR[DungeonLadder.rung(rung) - 1];
    }

    /** The set a calling wears on a rung: Turnkey, Gatewatch, Throneguard... */
    public static String set(DungeonCalling calling, int rung) {
        return SET[DungeonLadder.rung(rung) - 1][calling.ordinal()];
    }

    /** The plain name of a piece; null for an id that is no dungeon gear. */
    public static String name(String itemId) {
        DeepGear.Kind kind = DeepGear.parse(itemId);
        if (kind == null) {
            return null;
        }
        if (kind.sigil()) {
            return kind.calling().display() + " Sigil";
        }
        if (kind.signature()) {
            return kind.rung() == 1 ? "The Sentinel's Key" : "Frostbound Glaive";
        }
        return NAME[kind.rung() - 1][kind.calling().ordinal()][slot(kind)];
    }

    /** The piece's line of story. */
    public static String line(String itemId) {
        DeepGear.Kind kind = DeepGear.parse(itemId);
        if (kind == null || kind.sigil()) {
            return null;
        }
        if (kind.signature()) {
            return kind.rung() == 1
                    ? "It opened every cell in the Deep. Now it opens whoever stands in the way."
                    : "The garrison's standard froze to the blade. It leads the charge alone.";
        }
        return LINE[kind.rung() - 1][kind.calling().ordinal()][slot(kind)];
    }

    private static int slot(DeepGear.Kind kind) {
        return kind.piece() == null ? DungeonPiece.values().length : kind.piece().ordinal();
    }
}
