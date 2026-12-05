package de.aetherion.mining.isle;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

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
 */
final class MineCrew {

    private static final double ACTIVE = 40.0;
    private static final double GREET = 5.0;
    private static final long GREET_COOLDOWN_MS = 4L * 60_000L;

    enum Style { HEAVY, BURST, CLUMSY, PUMP, GREASE, WASH, TALLY }

    /**
     * One crew member: who, how they work, what they say walking by and when asked. {@code tool} is the badge's icon
     * and what they hold, unless {@code bare} (empty hands).
     */
    record Member(String id, String name, String color, String skin, boolean slim, String voice, Material tool,
                  boolean bare, Style style, String[][] greets, String[][] talks) {

        Member(String id, String name, String color, String skin, boolean slim, String voice, Material tool,
               Style style, String[][] greets, String[][] talks) {
            this(id, name, color, skin, slim, voice, tool, false, style, greets, talks);
        }

        ItemStack held() {
            return bare ? null : new ItemStack(tool);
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

    static final Member[] ALL = {BORS, EDDA, JORY, PIP, MARTA, HANNE, HALE};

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
            if (spot == null || hand.spot != null && !sameSpot(spot, hand.spot)) {
                hand.body.remove();
            }
            hand.spot = spot;
        }
    }

    private static boolean sameSpot(Location a, Location b) {
        return a.getWorld() == b.getWorld() && a.distanceSquared(b) < 0.01 && Math.abs(a.getYaw() - b.getYaw()) < 0.5f;
    }

    List<SceneBody> bodies() {
        List<SceneBody> out = new ArrayList<>();
        for (Hand hand : hands) {
            out.add(hand.body);
        }
        return out;
    }

    void ensure() {
        for (Hand hand : hands) {
            if (hand.spot != null) {
                hand.body.ensure(hand.spot, hand.who.held());
            }
        }
    }

    void shutdown() {
        for (Hand hand : hands) {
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
                continue;
            }
            greet(hand, now);
            work(hand, now);
        }
    }

    private void greet(Hand hand, long now) {
        for (Player player : hand.spot.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(hand.spot) > GREET * GREET) {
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
                hand.body.move(hand.spot, false);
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
                    }
                }
                if (++hand.hum % 300 == 0) {
                    hum(hand);
                }
            }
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
        Block block = face.getBlock();
        BlockData data = block.getType().isSolid() ? block.getBlockData() : Material.STONE.createBlockData();
        face.getWorld().playSound(face, Sound.BLOCK_STONE_HIT, SoundCategory.BLOCKS, volume,
                pitch + (float) ThreadLocalRandom.current().nextDouble(-0.06, 0.06));
        de.aetherion.core.api.Vfx.puff(face, Particle.BLOCK, chips, 0.2, data);
    }

    private void miss(Hand hand, long now) {
        hand.body.move(hand.spot, true);
        Location face = face(hand);
        face.getWorld().playSound(face, Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, SoundCategory.NEUTRAL, 0.6f, 0.9f);
        if (now - hand.missBark > 40_000L) {
            List<Player> hear = new ArrayList<>();
            for (Player player : face.getWorld().getPlayers()) {
                if (player.getLocation().distanceSquared(face) <= 10 * 10) {
                    hear.add(player);
                }
            }
            if (!hear.isEmpty()) {
                hand.missBark = now;
                hand.body.bark(hear, "Missed. The rock moved. I swear it moved.",
                        "Daneben. Der Fels hat sich bewegt. Ich schwör's.");
            }
        }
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
