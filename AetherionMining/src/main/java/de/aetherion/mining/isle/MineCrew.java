package de.aetherion.mining.isle;

import de.aetherion.mining.lullveins.LullItems;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The crew at the faces: three miners who are simply at work when you come by. Bors swings slow and heavy and hums
 * his father's work song, Edda strikes in quick threes and counts, Jory (the apprentice, sent to the far wall "for
 * practice") misses now and then. Walk up and they say something; right-click and they stop for a word (a tip that is
 * true on this isle). Since 2026-12-04 three more hands up top: Pip pumps the bellows in Brann's forge house, Marta
 * keeps the chain of Kalle's shaft greased, Hanne washes ore at the basin in Lantern Row. Since 2026-12-05 Hale, the
 * banksman, stands at the gate of the lift under the Headframe and tells whoever comes how the lift works: walk down
 * once, ring a station's bell, and the cage stops there from then on (Robb: "evt platzieren wir oben an den elevator
 * auch nen npc, der einem das sagt"). They work only while somebody is near enough to see it. Spots:
 * {@code mine-scenes.crew.<id>}.
 *
 * <p>Since 2026-12-17 five more in the Shabby Mine on the main island (Southridge, the same world; Robb: "etwas mehr
 * leben rein. nich NUR props. wir hatten ja bsp diese miner"): Treve hews in the ore hall, Senara pushes her cart down
 * level II's drift to the cage and tips it there, Kitto practises on level II's north face, Jago runs the rock drill
 * at the stope's far end on level III, Bryn shovels the broken ore into the stope's cart. They work with our own
 * sounds ({@code mine.strike_*}, {@code mine.ore_break}, {@code mine.drill_loop}, {@code mine.cave_rumble}) and our
 * own chips. Their spots come from the island generator: {@code places.py} writes {@code mine-scenes.crew.<id>} and
 * {@code mine-scenes.crew-run.<id>} (the far end of Senara's run, the cart Bryn fills) into a config patch. The jar
 * ships no default for them, so nobody stands in the rock of a world that does not have the deep levels yet, and a
 * spot whose floor is not solid or whose feet and head are not free is left empty (logged once).
 *
 * <p>Since the round islelife the five look like miners (Robb: "die npc wirklich mining mäßig aussehen lassen"): each
 * painted skin wears a miner's helmet with its lamp and work clothes grey with rock dust (docs/npc/skins/paint_skins.py,
 * hat kind {@code miner}), and each holds a tool of their own: Treve an iron pick, Kitto a stone one, Bryn an iron
 * shovel, Senara a stone shovel while she loads (her hands are on the cart while it rolls), Jago the rock drill.
 */
final class MineCrew {

    private static final double ACTIVE = 40.0;
    private static final double GREET = 5.0;
    private static final long GREET_COOLDOWN_MS = 4L * 60_000L;
    /** Senara's cart: what the sweep after a crash looks for. */
    static final String TAG = "ae_mine_crew";
    /** How far the hauler walks behind her cart (or ahead of it, pulling it back). */
    private static final double CART_GAP = 1.15;
    /** Blocks the cart rolls per beat (a beat is two ticks): an easy walking pace. */
    private static final double CART_STEP = 0.11;

    enum Style { HEAVY, BURST, CLUMSY, PUMP, GREASE, WASH, TALLY, DRILL, SHOVEL, CART }

    /**
     * One crew member: who, how they work, what they say walking by and when asked. {@code tool} is the badge's icon,
     * {@code hand} what they hold (null: empty hands). {@code own}: works with our own sounds (the Shabby Mine's crew)
     * and stands only where the floor holds and the cell is free.
     */
    record Member(String id, String name, String color, String skin, boolean slim, String voice, Material tool,
                  Material hand, Style style, String[][] greets, String[][] talks, boolean own) {

        /** Holds the badge's tool, or nothing when {@code bare}. */
        Member(String id, String name, String color, String skin, boolean slim, String voice, Material tool,
               boolean bare, Style style, String[][] greets, String[][] talks) {
            this(id, name, color, skin, slim, voice, tool, bare ? null : tool, style, greets, talks, false);
        }

        Member(String id, String name, String color, String skin, boolean slim, String voice, Material tool,
               Style style, String[][] greets, String[][] talks) {
            this(id, name, color, skin, slim, voice, tool, tool, style, greets, talks, false);
        }

        /** What they hold; a driller's is the rock drill (the Lull Drill's sprite on its netherite pickaxe). */
        ItemStack held() {
            if (hand == null) {
                return null;
            }
            ItemStack item = new ItemStack(hand);
            return style == Style.DRILL ? LullItems.drillLook(item) : item;
        }
    }

    static final Member BORS = new Member("bors", "Bors", "§6", "mine_bors", false, "eldervale_upgrade",
            Material.IRON_PICKAXE, Style.HEAVY,
            new String[][] {
                    {"Mind your toes. Rock's got a temper today.", "Pass auf deine Zehen auf. Der Fels hat heute schlechte Laune."},
                    {"Hm-hm-hmm... oh. Didn't see you there.", "Hm-hm-hmm... oh. Hab dich nicht gesehen."},
                    {"Slow and steady. The rock's not going anywhere.", "Langsam und stetig. Der Fels läuft nicht weg."}
            },
            new String[][] {
                    {"Swing in time and the rock gives. Rush it and it fights you. That's the whole trick.",
                            "Schlag im Takt, dann gibt der Fels nach. Hetz ihn, und er wehrt sich. Das ist der ganze Trick."},
                    {"Kip pushes, I dig. He talks to the cart, I talk to the rock. We get on.",
                            "Kip schiebt, ich grab. Er redet mit der Lore, ich mit dem Fels. Wir verstehen uns."},
                    {"Deeper down the stone gets darker and the ore gets better. Bring a better pick.",
                            "Weiter unten wird der Stein dunkler und das Erz besser. Nimm 'ne bessere Spitzhacke mit."},
                    {"That song? My father's. He sang it to the rock, too.",
                            "Das Lied? Von meinem Vater. Der hat's dem Fels auch vorgesungen."}
            });

    static final Member EDDA = new Member("edda", "Edda", "§e", "mine_edda", true, "surveyor",
            Material.IRON_PICKAXE, Style.BURST,
            new String[][] {
                    {"Forty-one, forty-two... don't make me lose count.", "Einundvierzig, zweiundvierzig... bring mich nicht raus."},
                    {"You mining or sightseeing?", "Gräbst du oder guckst du nur?"},
                    {"Three swings, look, three swings. Easy.", "Drei Schläge, schauen, drei Schläge. Ganz einfach."}
            },
            new String[][] {
                    {"Watch the colour in the rock. Specks mean ore. Ore means coin.",
                            "Achte auf die Farbe im Fels. Sprenkel heißt Erz. Erz heißt Münzen."},
                    {"Otto's contracts pay. Take three at once and finish them on the way.",
                            "Ottos Aufträge zahlen sich aus. Nimm drei auf einmal und erledige sie nebenbei."},
                    {"Bors hums. Kip chats to the cart. Jory... Jory tries. I count. Somebody has to.",
                            "Bors summt. Kip quatscht mit der Lore. Jory... Jory gibt sich Mühe. Ich zähle. Irgendwer muss ja."},
                    {"Found a crystal once. Sold it to Ilse, bought a better pick. Best trade I ever made.",
                            "Hab mal 'nen Kristall gefunden. An Ilse verkauft, bessere Spitzhacke gekauft. Bester Handel meines Lebens."}
            });

    static final Member JORY = new Member("jory", "Jory", "§a", "mine_jory", false, "root_cellar",
            Material.WOODEN_PICKAXE, Style.CLUMSY,
            new String[][] {
                    {"I'm getting better! ...I think.", "Ich werd besser! ...Glaub ich."},
                    {"They sent me to the far wall. For practice. Definitely for practice.",
                            "Die haben mich an die hintere Wand geschickt. Zum Üben. Ganz bestimmt zum Üben."},
                    {"Is it meant to bounce off like that?", "Soll das so abprallen?"}
            },
            new String[][] {
                    {"Wick says a wooden pick is for learning. I've been learning for a while.",
                            "Wick sagt, eine Holzspitzhacke ist zum Lernen. Ich lern schon 'ne Weile."},
                    {"If the rock just laughs at you, your pick's too soft. Mine laughs a lot.",
                            "Wenn der Fels dich nur auslacht, ist deine Spitzhacke zu weich. Meiner lacht viel."},
                    {"Nan says the best miner gets the biggest bowl. I'm still on the small bowl.",
                            "Nan sagt, der beste Bergmann kriegt die größte Schüssel. Ich krieg noch die kleine."},
                    {"Don't tell Edda, but I lost count at four.", "Sag's nicht Edda, aber ich hab bei vier aufgehört zu zählen."}
            });

    static final Member PIP = new Member("pip", "Pip", "§c", "mine_pip", false, "lark",
            Material.LEATHER, true, Style.PUMP,
            new String[][] {
                    {"Brann says the fire eats air. So I feed it.", "Brann sagt, das Feuer frisst Luft. Also füttere ich es."},
                    {"Mind the sparks. They bite.", "Pass auf die Funken auf. Die beißen."},
                    {"Eight pumps, then a breather. That's the deal.", "Acht Züge, dann kurz verschnaufen. So ist es abgemacht."}
            },
            new String[][] {
                    {"Got a blueprint tool? Brann puts it on the anvil. Bring the Upgrade Stone that fits.",
                            "Hast du ein Blueprint-Werkzeug? Brann legt es auf den Amboss. Bring den passenden Upgrade Stone mit."},
                    {"A Mark stays on you, not on your pick. Brann has five kinds.",
                            "Eine Marke bleibt auf dir, nicht auf deiner Spitzhacke. Brann hat fünf Sorten."},
                    {"Upgrade Stones, flares, the canary cage: all on Brann's wares page.",
                            "Upgrade Stones, Fackeln, der Kanarienkäfig: alles auf Branns Seite mit den Schmiedewaren."},
                    {"One day I'll hold the hammer. Today I hold the bellows.",
                            "Eines Tages halte ich den Hammer. Heute halte ich den Blasebalg."}
            });

    static final Member MARTA = new Member("marta", "Marta", "§b", "mine_marta", true, "canopy_clerk",
            Material.BRUSH, Style.GREASE,
            new String[][] {
                    {"Mind the cage, it swings.", "Vorsicht am Korb, der schwingt."},
                    {"A dry chain sings. A greased one works.", "Eine trockene Kette singt. Eine geschmierte arbeitet."},
                    {"Looking down? Everybody does.", "Du schaust nach unten? Das macht jeder."}
            },
            new String[][] {
                    {"This shaft goes down to the Lullveins. Kalle runs the bottom, I keep the top.",
                            "Der Schacht führt hinunter in die Lullveins. Kalle hat unten das Sagen, ich halte oben alles in Schuss."},
                    {"Stand in the cage and hold still. The wheel does the rest.",
                            "Stell dich in den Korb und halt still. Den Rest macht das Rad."},
                    {"Kalle decides who rides. If the cage stays put, come back with more mining in your arms.",
                            "Kalle entscheidet, wer fährt. Bleibt der Korb stehen, komm wieder, wenn du mehr Bergbau in den Armen hast."},
                    {"Coming back up, you step out right here by the frame.",
                            "Wenn du wieder hochkommst, steigst du genau hier am Gerüst aus."}
            });

    static final Member HANNE = new Member("hanne", "Hanne", "§3", "mine_hanne", true, "eldervale_welcome",
            Material.BOWL, Style.WASH,
            new String[][] {
                    {"Careful, that's my clean pile.", "Vorsicht, das ist mein sauberer Haufen."},
                    {"Mud on the outside, money on the inside.", "Außen Dreck, innen Geld."},
                    {"Wet hands, good eyes.", "Nasse Hände, gute Augen."}
            },
            new String[][] {
                    {"Deeper down the ore gets better. I see it in what the crew brings up.",
                            "Weiter unten wird das Erz besser. Ich sehe es an dem, was die Leute hochbringen."},
                    {"Found a crystal? Ilse buys them.", "Einen Kristall gefunden? Ilse kauft sie."},
                    {"Otto's contracts count ore by the piece. Read the slip before you dig.",
                            "Ottos Aufträge zählen Erz nach Stück. Lies den Zettel, bevor du gräbst."},
                    {"No diamonds on this isle, whatever Jory tells you. Emerald sits deepest.",
                            "Auf dieser Insel gibt es keine Diamanten, egal was Jory erzählt. Smaragd liegt am tiefsten."}
            });

    static final Member HALE = new Member("hale", "Hale", "§e", "mine_hale", false, "eldervale_welcome",
            Material.WRITABLE_BOOK, Style.TALLY,
            new String[][] {
                    {"First time down? Then you walk. The cage only stops where you have rung the bell.",
                            "Zum ersten Mal runter? Dann läufst du. Der Korb hält nur dort, wo du die Glocke geläutet hast."},
                    {"The Haul Road starts behind the winding house, on the west side. Follow the lamps.",
                            "Die Haul Road beginnt hinter dem Maschinenhaus, auf der Westseite. Folge den Lampen."},
                    {"Name, depth, hour. I write down everyone who goes under.",
                            "Name, Tiefe, Uhrzeit. Ich schreibe jeden auf, der einfährt."}
            },
            new String[][] {
                    {"Rule of the house: you walk down once. Ring the bell at a station and the cage stops there for you from then on.",
                            "Hausregel: Einmal gehst du zu Fuß hinunter. Läute an einer Station die Glocke, dann hält der Korb dort ab sofort für dich."},
                    {"The Haul Road runs round the pit, then down inside the shaft wall, all the way to the Undercroft. Four stations, four bells.",
                            "Die Haul Road läuft um die Grube und dann in der Schachtwand hinunter, bis zur Undercroft. Vier Stationen, vier Glocken."},
                    {"The bell of the Undercroft opens the last stop too: the floor of the cavern. Nobody walks there. The cage is the only way.",
                            "Die Glocke der Undercroft öffnet auch den letzten Halt: den Boden der Höhle. Dorthin läuft niemand. Da kommt nur der Korb hin."},
                    {"Fell off the road? It hurts, but the shaft keeps nobody. Walk it off and ring the next bell.",
                            "Von der Straße gefallen? Tut weh, aber der Schacht behält keinen. Lauf weiter und läute die nächste Glocke."}
            });

    // ---- the Shabby Mine, Southridge (2026-12-17): the crew of the main island's mine, our own sounds

    static final Member TREVE = new Member("treve", "Treve", "§6", "mine_treve", false, "eldervale_upgrade",
            Material.IRON_PICKAXE, Material.IRON_PICKAXE, Style.HEAVY,
            new String[][] {
                    {"Mind your head. The hall's roof is older than me.", "Pass auf deinen Kopf auf. Das Dach der Halle ist älter als ich."},
                    {"Easy on the copper. It splits if you rush it.", "Sachte mit dem Kupfer. Es splittert, wenn du hetzt."},
                    {"Forty years in this hill, and it still surprises me.", "Vierzig Jahre in diesem Hügel, und er überrascht mich immer noch."}
            },
            new String[][] {
                    {"The hall's the easy ore. Down the incline by the south wall there's a second level, and a third under that.",
                            "In der Halle liegt das leichte Erz. Die Schräge an der Südwand hinunter kommt eine zweite Sohle, und darunter eine dritte."},
                    {"The cage is for ore, not for people. You walk: the incline, or the ladders beside the shaft.",
                            "Der Korb ist für Erz, nicht für Leute. Du läufst: die Schräge, oder die Leitern neben dem Schacht."},
                    {"Coal, iron, copper. That's all this hill gives. For better, the Surveyor at Miner's Leap sends you on.",
                            "Kohle, Eisen, Kupfer. Mehr gibt dieser Hügel nicht. Für Besseres schickt dich der Surveyor am Miner's Leap weiter."},
                    {"Take what you need. The hill grows it back, slow and steady, like everything down here.",
                            "Nimm, was du brauchst. Der Hügel lässt es nachwachsen, langsam und stetig, wie alles hier unten."}
            }, true);

    static final Member SENARA = new Member("senara", "Senara", "§d", "mine_senara", true, "canopy_clerk",
            Material.MINECART, Material.STONE_SHOVEL, Style.CART,
            new String[][] {
                    {"Rails! Mind the rails!", "Schienen! Pass auf die Schienen auf!"},
                    {"Full one coming through.", "Volle Lore, Platz da."},
                    {"Twelve runs today. Thirteen if Kitto stops dropping things.",
                            "Zwölf Fahrten heute. Dreizehn, wenn Kitto aufhört, Sachen fallen zu lassen."}
            },
            new String[][] {
                    {"Face to cage, cage up to the hall, hall out to the yard. Every lump you see up top came along this track.",
                            "Vom Ort zum Korb, mit dem Korb hoch in die Halle, aus der Halle in den Hof. Jeder Brocken da oben kam über dieses Gleis."},
                    {"The cage only takes ore. Treve says a cage is no place for people, and Treve has been here longest.",
                            "Der Korb nimmt nur Erz. Treve sagt, ein Korb ist kein Platz für Leute, und Treve ist am längsten hier."},
                    {"Bread and tea in the crib, halfway down this drift. Sit a while if your legs give out.",
                            "Brot und Tee im Pausenraum, auf halber Strecke in diesem Stollen. Setz dich, wenn dir die Beine schwer werden."},
                    {"Never leave a cart on a slope. They roll back, and they never say sorry.",
                            "Lass nie eine Lore am Hang stehen. Die rollen zurück, und entschuldigen tun sie sich nie."}
            }, true);

    static final Member KITTO = new Member("kitto", "Kitto", "§a", "mine_kitto", false, "lark",
            Material.STONE_PICKAXE, Material.STONE_PICKAXE, Style.CLUMSY,
            new String[][] {
                    {"Don't watch! I'm better when nobody watches.", "Nicht zugucken! Ich bin besser, wenn keiner zuguckt."},
                    {"Treve says listen to the rock. The rock never says anything to me.",
                            "Treve sagt, hör auf den Fels. Mir sagt der Fels nie was."},
                    {"North face. Mine to practise on.", "Der Nordort. Meiner, zum Üben."}
            },
            new String[][] {
                    {"Black specks are coal, the pale pink ones iron, the green and orange ones copper. I learned that on my first day. Mostly.",
                            "Schwarze Sprenkel sind Kohle, die blassrosa Eisen, die grün-orangen Kupfer. Hab ich am ersten Tag gelernt. Größtenteils."},
                    {"Don't go past the barricade on the third level. The drift came down there, and nobody's digging it out.",
                            "Geh auf der dritten Sohle nicht hinter die Absperrung. Da ist der Stollen eingestürzt, und das gräbt keiner mehr aus."},
                    {"The ladders by the shaft are quicker than the incline. Scarier, too.",
                            "Die Leitern am Schacht sind schneller als die Schräge. Und gruseliger."},
                    {"Senara counts her runs. I count my misses. Mine's the bigger number.",
                            "Senara zählt ihre Fahrten. Ich zähle meine Fehlschläge. Meine Zahl ist größer."}
            }, true);

    static final Member JAGO = new Member("jago", "Jago", "§9", "mine_jago", false, "root_cellar",
            Material.IRON_PICKAXE, Material.NETHERITE_PICKAXE, Style.DRILL,
            new String[][] {
                    {"Ears! The drill's running!", "Ohren zu! Der Bohrer läuft!"},
                    {"Stay back of the line, friend. Rock flies.", "Bleib hinter der Linie, Freund. Da fliegt Gestein."},
                    {"Deepest face in the hill, this. Smell the damp?", "Tiefster Ort im Hügel, das hier. Riechst du die Feuchte?"}
            },
            new String[][] {
                    {"This is the stope. We follow the vein upward and stand on the staging to reach it. Look up, it goes a long way.",
                            "Das ist der Abbau. Wir folgen dem Gang nach oben und stehen auf der Bühne, um ranzukommen. Schau hoch, das geht weit hinauf."},
                    {"Down here the rock turns dark. Same ore, harder stone. A better pick pays for itself.",
                            "Hier unten wird der Fels dunkel. Dasselbe Erz, härterer Stein. Eine bessere Spitzhacke zahlt sich aus."},
                    {"The pump by the sump runs day and night. Stop it and this level is a lake by morning.",
                            "Die Pumpe am Sumpf läuft Tag und Nacht. Steht sie still, ist diese Sohle bis morgen ein See."},
                    {"Over on the Mining Isle a crew drives a whole new heading with a drill like this one. Here we just chase the vein.",
                            "Drüben auf der Mining-Insel treibt eine Crew mit so einem Bohrer einen ganz neuen Stollen. Hier jagen wir nur dem Gang hinterher."}
            }, true);

    static final Member BRYN = new Member("bryn", "Bryn", "§b", "mine_bryn", true, "surveyor",
            Material.IRON_SHOVEL, Material.IRON_SHOVEL, Style.SHOVEL,
            new String[][] {
                    {"Heap to cart, heap to cart. Don't stand in my swing.", "Haufen in die Lore, Haufen in die Lore. Steh mir nicht im Schwung."},
                    {"Here to help? Grab a shovel. If not, grab a wall.", "Willst du helfen? Nimm 'ne Schaufel. Wenn nicht, halt dich an der Wand fest."},
                    {"Jago breaks it, I move it. Fair split.", "Jago bricht's, ich schaff's weg. Faire Teilung."}
            },
            new String[][] {
                    {"Ore from the stope goes in the cart, the cart goes to the cage, the cage goes up. You go up on foot.",
                            "Erz aus dem Abbau kommt in die Lore, die Lore zum Korb, der Korb nach oben. Du gehst zu Fuß."},
                    {"The staging over there is ours. Climb it if you want the vein over your head, but mind the edge.",
                            "Die Bühne da drüben gehört uns. Kletter hoch, wenn du an den Gang über dir willst, aber pass an der Kante auf."},
                    {"Three levels, one hill. The hall on top, the drifts in the middle, us at the bottom. The bottom's best.",
                            "Drei Sohlen, ein Hügel. Oben die Halle, in der Mitte die Stollen, ganz unten wir. Unten ist's am besten."},
                    {"The crib on level two has the only chairs in the hill. Senara guards them.",
                            "Im Pausenraum auf der zweiten Sohle stehen die einzigen Stühle im Hügel. Senara bewacht sie."}
            }, true);

    static final Member[] ALL = {BORS, EDDA, JORY, PIP, MARTA, HANNE, HALE, TREVE, SENARA, KITTO, JAGO, BRYN};

    /** What a clumsy one says after a miss (Jory unless named here). */
    private static final Map<String, String[]> MISS = Map.of(
            "kitto", new String[] {"Missed. The pick slipped. The pick's fault.", "Daneben. Die Spitzhacke ist abgerutscht. Ihre Schuld."});

    /** True for a crew member's id (the {@code scene:<id>:here} command). */
    static boolean isMember(String id) {
        for (Member member : ALL) {
            if (member.id().equalsIgnoreCase(id)) {
                return true;
            }
        }
        return false;
    }

    /** "bors|edda|...": the ids for a usage line. */
    static String ids() {
        StringBuilder out = new StringBuilder();
        for (Member member : ALL) {
            out.append(out.length() == 0 ? "" : "|").append(member.id());
        }
        return out.toString();
    }

    /** A member at work: their body, their spot and where they are in their rhythm. */
    private static final class Hand {
        final Member who;
        final SceneBody body;
        Location spot;
        int beat;
        int swings;
        int pause;
        int hum;
        int talkTurn;
        long missBark;
        final Map<UUID, Long> greeted = new HashMap<>();
        /** CART: the far end of the run; SHOVEL: where the shovel tips ({@code mine-scenes.crew-run.<id>}). */
        Location run;
        /** CART: how far the cart stands from the spot along the run. */
        double pos = CART_GAP;
        /** CART: 0 loading at the face, 1 pushing out, 2 tipping, 3 pulling back. */
        int leg;
        int timer;
        long blockedBark;
        long rumbleBark;
        boolean warned;
        ItemDisplay tub;
        ItemDisplay load;

        Hand(Member who, SceneBody body) {
            this.who = who;
            this.body = body;
        }
    }

    private final MineIsle isle;
    private final List<Hand> hands = new ArrayList<>();

    MineCrew(MineIsle isle) {
        this.isle = isle;
        for (Member member : ALL) {
            hands.add(new Hand(member, new SceneBody(isle, member.id(), member.name(), member.color(), member.skin(),
                    member.slim(), member.tool(), member.voice())));
        }
    }

    /** Re-reads the spots from {@code mine-scenes.crew}; a member without a spot stays away. */
    void load() {
        for (Hand hand : hands) {
            String raw = isle.plugin().getConfig().getString("mine-scenes.crew." + hand.who.id());
            Location spot = raw == null || raw.isBlank() ? null : MineWorld.point(isle.plugin(), raw);
            String far = isle.plugin().getConfig().getString("mine-scenes.crew-run." + hand.who.id());
            Location run = far == null || far.isBlank() ? null : MineWorld.point(isle.plugin(), far);
            boolean moved = spot == null || hand.spot != null && !sameSpot(spot, hand.spot);
            if (moved || !sameRun(run, hand.run)) {
                park(hand);
            }
            if (moved) {
                hand.body.remove();
            }
            hand.spot = spot;
            hand.run = run;
            hand.warned = false;
        }
    }

    private static boolean sameRun(Location a, Location b) {
        return a == null ? b == null : b != null && a.getWorld() == b.getWorld() && a.distanceSquared(b) < 0.01;
    }

    private static boolean sameSpot(Location a, Location b) {
        return a.getWorld() == b.getWorld() && a.distanceSquared(b) < 0.01 && Math.abs(a.getYaw() - b.getYaw()) < 0.5f;
    }

    void ensure() {
        for (Hand hand : hands) {
            if (hand.spot != null && (!hand.who.own() || open(hand))) {
                hand.body.ensure(hand.spot, holding(hand));
            }
        }
    }

    /**
     * The Shabby crew's spot proof: the chunk is loaded, the floor holds, feet and head are free. A spot written for a
     * world that does not have the deep levels (yet) stands in rock: the body stays away and the log says so once.
     */
    private boolean open(Hand hand) {
        Location spot = hand.spot;
        if (spot.getWorld() == null || !spot.getWorld().isChunkLoaded(spot.getBlockX() >> 4, spot.getBlockZ() >> 4)) {
            return false;
        }
        Block feet = spot.getBlock();
        boolean ok = feet.isPassable() && feet.getRelative(BlockFace.UP).isPassable()
                && feet.getRelative(BlockFace.DOWN).getType().isSolid();
        if (!ok) {
            hand.body.remove();
            if (!hand.warned) {
                hand.warned = true;
                isle.plugin().getLogger().warning("Mine crew: " + hand.who.name() + "'s spot " + spot.getBlockX() + " "
                        + spot.getBlockY() + " " + spot.getBlockZ() + " is not free (floor, feet, head); "
                        + hand.who.name() + " stays away. Is the world's mine the one places.py wrote the spot for?");
            }
        }
        return ok;
    }

    void shutdown() {
        for (Hand hand : hands) {
            park(hand);
            hand.body.remove();
        }
    }

    /** Every other tick. */
    void tick() {
        long now = System.currentTimeMillis();
        for (Hand hand : hands) {
            if (hand.spot == null || !hand.body.up()) {
                continue;
            }
            Player nearest = null;
            double best = Double.MAX_VALUE;
            for (Player player : hand.spot.getWorld().getPlayers()) {
                double d = player.getLocation().distanceSquared(hand.spot);
                if (d < best) {
                    best = d;
                    nearest = player;
                }
            }
            if (nearest == null || best > ACTIVE * ACTIVE) {
                if (hand.tub != null || hand.leg != 0) {
                    park(hand);
                }
                continue;
            }
            greet(hand, now);
            work(hand, now);
        }
    }

    private void greet(Hand hand, long now) {
        Location here = hand.body.at() != null ? hand.body.at() : hand.spot;
        for (Player player : hand.spot.getWorld().getPlayers()) {
            if (player.getWorld() != here.getWorld() || player.getLocation().distanceSquared(here) > GREET * GREET) {
                continue;
            }
            Long last = hand.greeted.get(player.getUniqueId());
            if (last != null && now - last < GREET_COOLDOWN_MS) {
                continue;
            }
            hand.greeted.put(player.getUniqueId(), now);
            String[] line = hand.who.greets()[ThreadLocalRandom.current().nextInt(hand.who.greets().length)];
            hand.body.bark(List.of(player), line[0], line[1]);
        }
    }

    /** The rhythm: counted in ticks of two. */
    private void work(Hand hand, long now) {
        if (hand.pause > 0) {
            hand.pause--;
            if (hand.pause == 0) {
                hand.body.move(rest(hand), false);
            }
            return;
        }
        hand.beat++;
        switch (hand.who.style()) {
            case HEAVY -> {
                if (hand.beat % 13 == 0) {
                    strike(hand, 0.7f, 0.65f, 14);
                    if (++hand.swings % 9 == 0) {
                        hand.pause = 22;
                        if (hand.who.own()) {
                            loosen(hand);
                        }
                    }
                }
                if (hand.who == BORS && ++hand.hum % 300 == 0) {
                    hum(hand);
                }
            }
            case DRILL -> drill(hand, now);
            case SHOVEL -> shovel(hand);
            case CART -> cart(hand, now);
            case BURST -> {
                int at = hand.beat % 30;
                if (at == 4 || at == 8 || at == 12) {
                    strike(hand, 0.55f, 0.95f, 8);
                }
                if (at == 20 && ThreadLocalRandom.current().nextInt(3) == 0) {
                    // a look at what came loose: a glint at the face
                    de.aetherion.core.api.Vfx.spark(face(hand), de.aetherion.core.api.Vfx.SPARK, 0.5);
                }
            }
            case CLUMSY -> {
                if (hand.beat % 9 == 0) {
                    if (++hand.swings % 5 == 0) {
                        miss(hand, now);
                    } else {
                        strike(hand, 0.5f, 0.85f, 6);
                    }
                }
            }
            case PUMP -> {
                // the bellows: a pull every second, a breather after eight
                if (hand.beat % 10 == 0) {
                    reach(hand, Sound.ENTITY_PHANTOM_FLAP, 0.45f, 0.55f);
                    if (++hand.swings % 8 == 0) {
                        hand.pause = 30;
                    }
                }
            }
            case GREASE -> {
                // the chain: two strokes with the brush, then a tug to hear whether it runs
                int at = hand.beat % 40;
                if (at == 6 || at == 12) {
                    reach(hand, Sound.BLOCK_CHAIN_HIT, 0.5f, at == 6 ? 1.1f : 1.3f);
                } else if (at == 26) {
                    reach(hand, Sound.BLOCK_CHAIN_PLACE, 0.6f, 0.8f);
                    if (++hand.swings % 5 == 0) {
                        hand.pause = 30;
                    }
                }
            }
            case TALLY -> {
                // the tally book: a tick with the pencil now and then, a longer look down the shaft after four
                if (hand.beat % 50 == 0) {
                    reach(hand, Sound.ITEM_BOOK_PAGE_TURN, 0.4f, 1.0f);
                    if (++hand.swings % 4 == 0) {
                        hand.pause = 60;
                    }
                }
            }
            case WASH -> {
                // the pan: three swirls in the water, then a look at what came clean
                int at = hand.beat % 45;
                if (at == 5 || at == 10 || at == 15) {
                    reach(hand, Sound.ENTITY_GENERIC_SWIM, 0.3f, 1.4f);
                } else if (at == 28 && ThreadLocalRandom.current().nextInt(2) == 0) {
                    de.aetherion.core.api.Vfx.spark(face(hand).add(0, -0.3, 0), de.aetherion.core.api.Vfx.SPARK, 0.5);
                }
            }
        }
    }

    /** A working reach without a rock face: the arm swings, the work makes its sound. */
    private void reach(Hand hand, Sound sound, float volume, float pitch) {
        hand.body.move(hand.spot, true);
        Location face = face(hand);
        face.getWorld().playSound(face, sound, SoundCategory.NEUTRAL, volume,
                pitch + (float) ThreadLocalRandom.current().nextDouble(-0.04, 0.04));
    }

    private Location face(Hand hand) {
        return hand.spot.clone().add(hand.spot.getDirection().setY(0).normalize().multiply(0.55)).add(0, 1.3, 0);
    }

    private void strike(Hand hand, float volume, float pitch, int chips) {
        hand.body.move(hand.spot, true);
        Location face = face(hand);
        BlockData data = faceData(face);
        float tone = pitch + (float) ThreadLocalRandom.current().nextDouble(-0.06, 0.06);
        if (hand.who.own()) {
            // deeper than a player's own good strike (0.85 and up), so nobody takes the crew's for theirs
            de.aetherion.core.api.Vfx.own(face, "mine.strike_good", volume * 0.75f, tone);
        } else {
            face.getWorld().playSound(face, Sound.BLOCK_STONE_HIT, SoundCategory.BLOCKS, volume, tone);
        }
        de.aetherion.core.api.Vfx.puff(face, Particle.BLOCK, chips, 0.2, data);
    }

    private static BlockData faceData(Location face) {
        Block block = face.getBlock();
        return block.getType().isSolid() ? block.getBlockData() : Material.STONE.createBlockData();
    }

    /** A heavy hewer's ninth swing: a lump comes away from the face. */
    private void loosen(Hand hand) {
        Location face = face(hand).add(0, -0.4, 0);
        de.aetherion.core.api.Vfx.own(face, "mine.ore_break", 0.6f, 0.85f);
        de.aetherion.core.api.Vfx.puff(face, Particle.BLOCK, 26, 0.3, faceData(face(hand)));
    }

    private void miss(Hand hand, long now) {
        hand.body.move(hand.spot, true);
        Location face = face(hand);
        if (hand.who.own()) {
            de.aetherion.core.api.Vfx.own(face, "mine.strike_miss", 0.5f, 0.8f);
        } else {
            face.getWorld().playSound(face, Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, SoundCategory.NEUTRAL, 0.6f, 0.9f);
        }
        if (now - hand.missBark > 40_000L) {
            List<Player> hear = near(face, 10.0);
            if (!hear.isEmpty()) {
                hand.missBark = now;
                String[] line = MISS.getOrDefault(hand.who.id(), new String[] {"Missed. The rock moved. I swear it moved.",
                        "Daneben. Der Fels hat sich bewegt. Ich schwör's."});
                hand.body.bark(hear, line[0], line[1]);
            }
        }
    }

    private static List<Player> near(Location at, double radius) {
        List<Player> hear = new ArrayList<>();
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= radius * radius) {
                hear.add(player);
            }
        }
        return hear;
    }

    /** Where a member stands between two pieces of work: the spot, or for a hauler where her cart has got to. */
    private Location rest(Hand hand) {
        Vector dir = runDir(hand);
        return dir == null ? hand.spot : walker(hand, dir, hand.leg != 3);
    }

    // ------------------------------------------------------------------ the rock drill (Jago)

    /**
     * Two runs of the drill at the face (four seconds of {@code mine.drill_loop} each, rock chips flying all along),
     * the dust let settle, a new bit knocked in; now and then the hill answers with a rumble and he stops to listen.
     */
    private void drill(Hand hand, long now) {
        int at = hand.beat % 170;
        Location face = face(hand);
        if (at == 1 || at == 41) {
            de.aetherion.core.api.Vfx.own(face, "mine.drill_loop", 0.8f, at == 1 ? 1.0f : 0.95f);
        }
        if (at >= 2 && at <= 80 && at % 4 == 0) {
            hand.body.move(hand.spot, at % 16 == 0);
            de.aetherion.core.api.Vfx.puff(face, Particle.BLOCK, 7, 0.18, faceData(face));
        } else if (at == 86) {
            de.aetherion.core.api.Vfx.mist(face, de.aetherion.core.api.Vfx.ASH, 0.9, new Vector(0.0, 0.015, 0.0), 40);
        } else if (at == 112) {
            hand.body.move(hand.spot, true);
            de.aetherion.core.api.Vfx.own(face, "mine.strike_good", 0.35f, 0.55f);
        } else if (at == 0 && ++hand.swings % 5 == 0) {
            de.aetherion.core.api.Vfx.own(face.clone().add(0, 1.5, 0), "mine.cave_rumble", 0.45f, 0.85f);
            hand.pause = 60;
            List<Player> hear = near(face, 14.0);
            if (!hear.isEmpty() && now - hand.rumbleBark > 60_000L) {
                hand.rumbleBark = now;
                hand.body.bark(hear, "Hear that? Just the hill settling. Probably.",
                        "Hörst du das? Nur der Hügel, der sich setzt. Wahrscheinlich.");
            }
        }
    }

    // ------------------------------------------------------------------ the shovel (Bryn)

    /** Heap to cart: dig in at the heap ahead, turn, throw into the cart, turn back; a lean on the shovel after eight. */
    private void shovel(Hand hand) {
        int at = hand.beat % 34;
        if (at == 3) {
            hand.body.move(hand.spot, true);
            Location heap = ahead(hand, 1.6, 0.3);
            de.aetherion.core.api.Vfx.puff(heap, Particle.BLOCK, 6, 0.2, Material.COBBLED_DEEPSLATE.createBlockData());
        } else if (hand.run != null && at == 10) {
            hand.body.move(toward(hand.spot, hand.run), false);
        } else if (hand.run != null && at == 14) {
            hand.body.move(toward(hand.spot, hand.run), true);
            Location into = hand.run.clone().add(0, 0.95, 0);
            de.aetherion.core.api.Vfx.own(into, "mine.ore_break", 0.45f, 1.15f);
            de.aetherion.core.api.Vfx.puff(into, Particle.BLOCK, 8, 0.2, ore(true));
        } else if (at == 22) {
            hand.body.move(hand.spot, false);
        } else if (at == 33 && ++hand.swings % 8 == 0) {
            hand.pause = 50;
        }
    }

    private static Location ahead(Hand hand, double far, double up) {
        return hand.spot.clone().add(hand.spot.getDirection().setY(0).normalize().multiply(far)).add(0, up, 0);
    }

    private static Location toward(Location from, Location to) {
        Location out = from.clone();
        out.setYaw(yawOf(to.getX() - from.getX(), to.getZ() - from.getZ()));
        return out;
    }

    private static float yawOf(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    private static BlockData ore(boolean deep) {
        Material[] kinds = deep
                ? new Material[] {Material.DEEPSLATE_COAL_ORE, Material.DEEPSLATE_IRON_ORE, Material.DEEPSLATE_COPPER_ORE}
                : new Material[] {Material.COAL_ORE, Material.IRON_ORE, Material.COPPER_ORE};
        return kinds[ThreadLocalRandom.current().nextInt(kinds.length)].createBlockData();
    }

    // ------------------------------------------------------------------ the cart (Senara)

    /**
     * Load at the face (three lumps into the tub), push it to the far end of the run, tip it there, pull it back.
     * The tub is Kip's (KipLine's models and tipping pose), a display that only exists while somebody is near.
     */
    private void cart(Hand hand, long now) {
        Vector dir = runDir(hand);
        if (dir == null) {
            if (hand.beat % 30 == 0) {
                strike(hand, 0.4f, 0.8f, 5);
            }
            return;
        }
        double length = horizontal(hand.spot, hand.run);
        if (hand.tub == null || !hand.tub.isValid()) {
            spawnCart(hand, dir);
        }
        switch (hand.leg) {
            case 0 -> {
                hand.timer++;
                if (hand.timer == 8 || hand.timer == 18 || hand.timer == 28) {
                    hand.body.move(walker(hand, dir, true), true);
                    Location top = cartAt(hand, dir).add(0, 0.95, 0);
                    de.aetherion.core.api.Vfx.own(top, "mine.ore_break", 0.4f, 1.25f);
                    de.aetherion.core.api.Vfx.puff(top, Particle.BLOCK, 6, 0.15, ore(false));
                }
                if (hand.timer >= 40) {
                    showLoad(hand, true);
                    hand.leg = 1;
                    hand.timer = 0;
                    hand.body.hand(holding(hand));
                }
            }
            case 1 -> {
                if (!blocked(hand, dir, true, now)) {
                    hand.pos = Math.min(length, hand.pos + CART_STEP);
                    moveCart(hand, dir, true);
                }
                if (hand.pos >= length) {
                    hand.leg = 2;
                    hand.timer = 0;
                    tilt(hand, KipLine.TIP_ANGLE, 8);
                    hand.body.move(walker(hand, dir, true), true);
                }
            }
            case 2 -> {
                hand.timer++;
                if (hand.timer == 5) {
                    Location lip = cartAt(hand, dir).add(dir.clone().multiply(0.8)).add(0, 0.5, 0);
                    de.aetherion.core.api.Vfx.own(lip, "mine.ore_break", 0.8f, 0.8f);
                    de.aetherion.core.api.Vfx.puff(lip, Particle.BLOCK, 24, 0.3, ore(false));
                } else if (hand.timer == 10) {
                    showLoad(hand, false);
                } else if (hand.timer == 16) {
                    tilt(hand, 0f, 8);
                } else if (hand.timer >= 26) {
                    hand.leg = 3;
                    hand.timer = 0;
                    hand.body.move(walker(hand, dir, false), false);
                }
            }
            default -> {
                if (!blocked(hand, dir, false, now)) {
                    hand.pos = Math.max(CART_GAP, hand.pos - CART_STEP);
                    moveCart(hand, dir, false);
                }
                if (hand.pos <= CART_GAP) {
                    hand.leg = 0;
                    hand.timer = 0;
                    hand.body.hand(holding(hand));
                    hand.body.move(walker(hand, dir, true), false);
                    if (++hand.swings % 3 == 0) {
                        hand.pause = 40;
                    }
                }
            }
        }
    }

    /** Along the run from the spot (flat), or null without a run worth walking. */
    private static Vector runDir(Hand hand) {
        if (hand.who.style() != Style.CART || hand.spot == null || hand.run == null
                || hand.spot.getWorld() != hand.run.getWorld()) {
            return null;
        }
        Vector dir = hand.run.toVector().subtract(hand.spot.toVector()).setY(0);
        double length = dir.length();
        return length < 3.0 ? null : dir.multiply(1.0 / length);
    }

    private static double horizontal(Location a, Location b) {
        return Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ());
    }

    private static Location cartAt(Hand hand, Vector dir) {
        Location at = hand.spot.clone().add(dir.clone().multiply(hand.pos));
        at.setYaw(yawOf(dir.getX(), dir.getZ()));
        at.setPitch(0f);
        return at;
    }

    /** The hauler: behind the cart pushing ({@code out}), or ahead of it pulling it back, facing the way she goes. */
    private static Location walker(Hand hand, Vector dir, boolean out) {
        Location at = hand.spot.clone().add(dir.clone().multiply(Math.max(0.0, hand.pos - CART_GAP)));
        at.setYaw(yawOf(dir.getX(), dir.getZ()) + (out ? 0f : 180f));
        at.setPitch(0f);
        return at;
    }

    /** Somebody standing just ahead of what leads (the cart going out, the hauler coming back): she waits. */
    private boolean blocked(Hand hand, Vector dir, boolean out, long now) {
        Location front = out ? cartAt(hand, dir).add(dir.clone().multiply(0.9))
                : walker(hand, dir, false).subtract(dir.clone().multiply(0.9));
        for (Player player : front.getWorld().getPlayers()) {
            Location at = player.getLocation();
            if (Math.abs(at.getY() - front.getY()) < 2.0 && horizontal(at, front) < 0.9) {
                if (now - hand.blockedBark > 20_000L) {
                    hand.blockedBark = now;
                    hand.body.bark(List.of(player), "Rails! Out of the way, please.", "Schienen! Bitte aus dem Weg.");
                }
                return true;
            }
        }
        return false;
    }

    private void spawnCart(Hand hand, Vector dir) {
        removeCart(hand);
        Location at = cartAt(hand, dir);
        hand.tub = at.getWorld().spawn(at, ItemDisplay.class, d -> dressCart(d, KipLine.CMD_CART));
        hand.load = at.getWorld().spawn(at, ItemDisplay.class, d -> dressCart(d, KipLine.CMD_LOAD));
        showLoad(hand, hand.leg == 1 || hand.leg == 2 && hand.timer < 10);
    }

    private static void dressCart(ItemDisplay d, int cmd) {
        d.setPersistent(false);
        d.addScoreboardTag(TAG);
        d.setItemStack(KipLine.model(cmd));
        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        d.setBillboard(Display.Billboard.FIXED);
        d.setViewRange(1.0f);
        d.setShadowRadius(0.45f);
        d.setShadowStrength(0.6f);
        d.setTeleportDuration(2);
        d.setTransformation(KipLine.pose(0f));
    }

    private static void showLoad(Hand hand, boolean full) {
        if (hand.load != null && hand.load.isValid()) {
            hand.load.setItemStack(full ? KipLine.model(KipLine.CMD_LOAD) : new ItemStack(Material.AIR));
        }
    }

    private static void moveCart(Hand hand, Vector dir, boolean out) {
        Location at = cartAt(hand, dir);
        for (ItemDisplay d : new ItemDisplay[] {hand.tub, hand.load}) {
            if (d != null && d.isValid()) {
                d.teleport(at);
            }
        }
        hand.body.move(walker(hand, dir, out), false);
        hand.body.rebadge();
    }

    private static void tilt(Hand hand, float angle, int ticks) {
        for (ItemDisplay d : new ItemDisplay[] {hand.tub, hand.load}) {
            if (d != null && d.isValid()) {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(ticks);
                d.setTransformation(KipLine.pose(angle));
            }
        }
    }

    private static void removeCart(Hand hand) {
        for (ItemDisplay d : new ItemDisplay[] {hand.tub, hand.load}) {
            if (d != null) {
                d.remove();
            }
        }
        hand.tub = null;
        hand.load = null;
    }

    /** Nobody near (or the spot moved): the cart goes, the hauler stands at the face again, ready to load. */
    private void park(Hand hand) {
        removeCart(hand);
        boolean wasOut = hand.leg != 0 || hand.pos > CART_GAP;
        hand.leg = 0;
        hand.timer = 0;
        hand.pos = CART_GAP;
        if (wasOut && hand.spot != null) {
            hand.body.hand(holding(hand));
            hand.body.move(rest(hand), false);
            hand.body.rebadge();
        }
    }

    /** What a member holds right now: a hauler's hands are on the cart while it rolls, her shovel is for loading. */
    private static ItemStack holding(Hand hand) {
        return hand.who.style() == Style.CART && hand.leg != 0 ? null : hand.who.held();
    }

    /** Bors's work song: four low notes, hummed to the rock. */
    private void hum(Hand hand) {
        float[] tune = {0.71f, 0.79f, 0.89f, 0.71f, 0.67f};
        Location mouth = hand.spot.clone().add(0, 1.6, 0);
        for (int i = 0; i < tune.length; i++) {
            float pitch = tune[i];
            org.bukkit.Bukkit.getScheduler().runTaskLater(isle.plugin(), () ->
                    mouth.getWorld().playSound(mouth, Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.NEUTRAL, 0.45f, pitch), i * 7L);
        }
    }

    /** Right-click on a crew member. True when it was one of them. */
    boolean click(Player player, String body) {
        for (Hand hand : hands) {
            if (hand.body.body().equalsIgnoreCase(body)) {
                hand.body.lookAt(player);
                hand.pause = 40;
                String[] line = hand.who.talks()[Math.floorMod(hand.talkTurn++, hand.who.talks().length)];
                hand.body.say(player, line[0], line[1]);
                return true;
            }
        }
        return false;
    }

    void forget(UUID id) {
        for (Hand hand : hands) {
            hand.greeted.remove(id);
        }
    }

    String status() {
        StringBuilder out = new StringBuilder("§7Crew:");
        for (Hand hand : hands) {
            out.append(" §f").append(hand.who.name()).append(hand.spot == null ? " §8(no spot)" : hand.body.up() ? " §a✔" : " §c✘");
        }
        return out.toString();
    }
}
