package de.aetherion.quests.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudTop;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.dialog.DialogPace;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.NpcPresence;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.talk.TalkUx;
import de.aetherion.quests.ui.QuestNote;
import de.aetherion.quests.util.QuestStoryGate;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Isle errands: small, map-smart favours the Origin townsfolk ask — walk somewhere specific, look up
 * at the right moment, ring a bell, sit still in the woods, light a lamp after dusk.
 * <p>
 * Not in the quest log: players hold one quest at a time and an errand must never cancel
 * the tutorial or the story. Errands run beside the quest log, several at once, each once per
 * player. They surface as one extra reply chip in the NPC's normal small talk (TalkUx API only — the
 * shell is untouched), check progress on a 10-tick clock and pay coins through the quest reward path.
 * Errands open after the tutorial; before that the NPCs only chat.
 * <p>
 * For the player they are tracked quests all the same (round islelife, 2026-12-17; Robb: "nimmt man die quest an,
 * passiert nichts. quests, sollen doch oben rechts angezeigt werden ... auch mit weg weisern?"): every held errand
 * has its card top right (title, n/total, the next hint, the way back to its giver once every spot is found) until
 * it is done or given up, and the errand taken up last leads the ground arrows, the compass and the radar to its next
 * spot ({@link ErrandTrack} decides; a quest taken up after it leads instead, and gets the lead back when it is done).
 * <p>
 * English text lives here; German in {@code lang/de.yml → talk.isle_<errand>_*}.
 */
public final class IsleErrands implements Listener {

    // ------------------------------------------------------------------ model

    enum Kind { VISIT, LINGER, TOUCH, LOOK }

    /** One errand step. {@code beacon}: where the hint shimmer shows (defaults to the spot). */
    record Spot(String id, Kind kind, double x, double y, double z, double radius, int seconds, boolean night,
                double[] target, double[] beacon, String found, String hint) {
    }

    record Errand(String id, String npcId, String title, int reward, int limitSeconds, List<Spot> spots,
                  String chip, String[] pitch, String acceptLabel, String[] accepted, String declineLabel,
                  String[] declined, String activeChip, String doneChip, String[] done, String[] fail) {
    }

    private enum State { ACTIVE, READY, DONE }

    private static final class Progress {
        State state = State.ACTIVE;
        final Set<String> found = new LinkedHashSet<>();
        long started;
        /** When it took the lead last (accepted, or asked about) and the quest held then ({@link ErrandTrack}). */
        long lead;
        String quest;
        final Map<String, Integer> linger = new HashMap<>();
        Location still;
    }

    private static final class Builder {
        private final String id;
        private final String npc;
        private final String title;
        private final int reward;
        private int limit;
        private final List<Spot> spots = new ArrayList<>();
        private String chip = "Need a hand?";
        private String[] pitch = new String[0];
        private String acceptLabel = "I'll do it.";
        private String[] accepted = new String[0];
        private String declineLabel = "Not now.";
        private String[] declined = new String[0];
        private String activeChip = "About that errand…";
        private String doneChip = "It's done.";
        private String[] done = new String[0];
        private String[] fail = new String[0];

        Builder(String id, String npc, String title, int reward) {
            this.id = id;
            this.npc = npc;
            this.title = title;
            this.reward = reward;
        }

        Builder limit(int seconds) {
            this.limit = seconds;
            return this;
        }

        Builder chip(String label) {
            this.chip = label;
            return this;
        }

        Builder pitch(String... lines) {
            this.pitch = lines;
            return this;
        }

        Builder accept(String label, String... lines) {
            this.acceptLabel = label;
            this.accepted = lines;
            return this;
        }

        Builder decline(String label, String... lines) {
            this.declineLabel = label;
            this.declined = lines;
            return this;
        }

        Builder active(String label) {
            this.activeChip = label;
            return this;
        }

        Builder done(String label, String... lines) {
            this.doneChip = label;
            this.done = lines;
            return this;
        }

        Builder fail(String... lines) {
            this.fail = lines;
            return this;
        }

        Builder visit(String spot, double x, double y, double z, double r, String found, String hint) {
            spots.add(new Spot(spot, Kind.VISIT, x, y, z, r, 0, false, null, null, found, hint));
            return this;
        }

        Builder visitNight(String spot, double x, double y, double z, double r, double[] beacon, String found, String hint) {
            spots.add(new Spot(spot, Kind.VISIT, x, y, z, r, 0, true, null, beacon, found, hint));
            return this;
        }

        Builder linger(String spot, double x, double y, double z, double r, int seconds, boolean night, String found, String hint) {
            spots.add(new Spot(spot, Kind.LINGER, x, y, z, r, seconds, night, null, null, found, hint));
            return this;
        }

        Builder touch(String spot, int bx, int by, int bz, boolean night, String found, String hint) {
            spots.add(new Spot(spot, Kind.TOUCH, bx + 0.5d, by + 0.5d, bz + 0.5d, 1.6d, 0, night, null, null, found, hint));
            return this;
        }

        Builder look(String spot, double x, double y, double z, double maxDistance, double[] target, String found, String hint) {
            spots.add(new Spot(spot, Kind.LOOK, x, y, z, maxDistance, 0, false, target, target, found, hint));
            return this;
        }

        Errand build() {
            return new Errand(id, npc, title, reward, limit, List.copyOf(spots), chip, pitch, acceptLabel, accepted,
                    declineLabel, declined, activeChip, doneChip, done, fail);
        }
    }

    // ------------------------------------------------------------------ the errands (EN)

    static final Map<String, Errand> ERRANDS = new LinkedHashMap<>();

    private static void add(Builder b) {
        Errand e = b.build();
        ERRANDS.put(e.id(), e);
    }

    static {
        add(new Builder("skyward_manifest", "harbourmaster", "Skyward Manifest", 150)
                .chip("Need a hand?")
                .pitch("The Halcyon dropped her manifest in the drink. Three slips survived.",
                        "Each one belongs somewhere on my harbour. Read it where it belongs — you'll know.",
                        "Lighthouse, shipyard, wharf bell. Whatever order your feet like.")
                .accept("I'll deliver them.", "Good. Mind the ink, it runs.")
                .decline("Not now.", "The sea's patient. I'm less so.")
                .active("About those slips…")
                .visit("moll", 112.5, 75, -473.5, 4.5,
                        "Slip one: \"Lamp oil, two casks, for O. Moll.\" Moll sniffs it. \"Right oil. Wrong year.\"",
                        "First slip's for Old Moll. The light on Seawatch Head, across the bay. She'll be squinting.")
                .visit("yard", 112.5, 65, -294.5, 7,
                        "Slip two: \"Copper nails, twelve dozen.\" The shipyard counts eleven. It files the rest under 'hope'.",
                        "Second slip smells of tar. East end of the quay — follow the hammering.")
                .visit("wharf", 46.5, 66, -300.5, 5,
                        "Slip three: \"One bell clapper, slightly used.\" Somebody thinks the Wharf Bell isn't loud enough.",
                        "Third one's for the bell. Right beside the landing pier.")
                .done("All three read.", "Lamp oil, copper nails, a spare clapper. Proper harbour business.",
                        "Good feet, {player}. The Halcyon pays in coin. So do I."));

        add(new Builder("lantern_round", "lamp_lighter", "The Lantern Round", 140)
                .chip("Need a hand tonight?")
                .pitch("Four lamps on the quay won't take from my pole. Stubborn wicks.",
                        "Light them by hand after dusk — walk right up to the lamp, say something kind.",
                        "Anker Square, the landing pier, the Fish Hall, the shipyard. Before morning.")
                .accept("I'll light them.", "Mind your sleeves. The Fish Hall lamp bites.")
                .decline("Not tonight.", "The dark doesn't mind. I do.")
                .active("About the lamps…")
                .visitNight("square", 36.5, 71, -271.5, 2.6, new double[]{36.5, 71.6, -271.5},
                        "The square's lamp gutters, then holds. Somewhere behind you, Wick nods.",
                        "One's up on Anker Square, beside the road to town.")
                .visitNight("pier", 36.5, 65, -331.5, 2.6, new double[]{36.5, 65.6, -331.5},
                        "The pier lamp takes. A gull complains about the light.",
                        "One's out at the end of the landing pier, where the ships come in.")
                .visitNight("fish", -41.5, 65, -299.5, 2.6, new double[]{-41.5, 65.6, -299.5},
                        "The Fish Hall lamp spits once — it does bite — then glows.",
                        "One's at the Fish Hall, west along the quay. Follow your nose.")
                .visitNight("yard", 101.5, 65, -299.5, 2.6, new double[]{101.5, 65.6, -299.5},
                        "The shipyard lamp lights the cobbles. A cat on a barrel looks unimpressed.",
                        "And the shipyard, at the quay's east end.")
                .done("Lamps are lit.", "Four for four. The quay hasn't been this bright since the festival.",
                        "Oil money. Don't spend it on oil."));

        add(new Builder("gull_thief", "lighthouse_keeper", "The Gull Thief", 140)
                .chip("Lost something?")
                .pitch("Spectacles. Brass rims. Snatched off my nose by a gull the size of a dog.",
                        "It perches where the fish are, then where the wind is, then wherever's highest.",
                        "Follow the feathers. Bring them back unpecked, if you can.")
                .accept("I'll find them.", "Bless you. I'd go myself, but I'd walk into the sea.")
                .decline("Not today.", "Then I'll keep squinting. At you, mostly.")
                .active("About the gull…")
                .visit("fishhall", -37.5, 65, -296.5, 6,
                        "Feathers. Fish heads. A gull's idea of a picnic. No spectacles.",
                        "Start at the Fish Hall. Gulls never skip lunch.")
                .visit("pier", 40.5, 65, -334.5, 5,
                        "At the windy end of the landing pier: a feather, a button, and a very smug absence of gull.",
                        "Then the windy end of the landing pier.")
                .visit("belvedere", 46.5, 78, -254.5, 6,
                        "In a nest of rope and string on the Gate Belvedere: brass rims. Moll's spectacles. Barely pecked.",
                        "Last, the highest ground over the harbour. The Gate Belvedere, at the top of the ramp.")
                .done("Your spectacles.", "Oh! There you are. …The spectacles, I mean. You're fine too.",
                        "Now I can see how short you are. Take this, with my thanks."));

        add(new Builder("high_notes", "shanty_busker", "High Notes", 120)
                .chip("Writing a song?")
                .pitch("The Harbour Shanty's missing its key. Every good shanty steals one from a bell.",
                        "Ring the three bells on the quay — the big one, the one by the turret, the high one.",
                        "I'll be listening from here. Somehow.")
                .accept("I'll ring them.", "Ring 'em like you mean it!")
                .decline("Maybe later.", "The song can wait. Songs are good at that.")
                .active("About the bells…")
                .touch("wharf", 46, 66, -301, false,
                        "Bong. Low and round — that's the bass line.",
                        "The Wharf Bell stands by the water, beside the landing pier.")
                .touch("low", 25, 67, -294, false,
                        "A middle note, a little cracked. Perfect for a chorus.",
                        "The tower bell — at the foot of the harbourmaster's turret.")
                .touch("high", 25, 83, -293, false,
                        "A bright, high ping. Somewhere on the quay, Tobin is crying.",
                        "And the high bell, up the turret. Nobody climbs that — try an arrow.")
                .done("I rang them.", "Bass, chorus, ping! ♪ Three bells at the wharf and the tide coming in… ♪ It's finished!",
                        "First royalties. Very first. Don't tell the other buskers."));

        add(new Builder("missing_view", "painter", "The Missing View", 240)
                .chip("Can I help?")
                .pitch("I painted the perfect view and forgot where I sat. Three sketches, one painting.",
                        "A bridge over slow water. A pool under falling water. A shrine under old trees.",
                        "All west, I think. Whisperwood. Stand where I stood and you'll feel it.")
                .accept("I'll find them.", "Look for places that look like someone was painting them.")
                .decline("Not now.", "Of course. The views aren't going anywhere. Hopefully.")
                .active("About the views…")
                .visit("bridge", -200.5, 112, -220.5, 8,
                        "The Tarn Bridge — yes, the first sketch: water so slow it's thinking.",
                        "The bridge is up at the Tarn, where the water leaves the mountain.")
                .visit("veil", -174.5, 93, -245.5, 9,
                        "The Veil. The water falls so softly it looks painted. It nearly was.",
                        "The pool lies below the bridge, in a green dell at the foot of the falls.")
                .visit("shrine", -301.5, 86, -366.5, 8,
                        "The Whisper Shrine. There's a smudge of green paint on a stone. Fenna sat right here.",
                        "The shrine is north-west, deep in Whisperwood, under the oldest trees.")
                .done("I found your views.", "All three? Then I wasn't dreaming. That's a relief — sometimes I am.",
                        "When the painting's done, you're in it. Small. Very small. Waving."));

        add(new Builder("swarm_season", "beekeeper", "Swarm Season", 170)
                .chip("Lost a swarm?")
                .pitch("My queen took a swarm out at dawn. Bees follow her like gossip follows Fry.",
                        "She always stops in the tallest crown first — you can't climb up there, but you can spot the swarm.",
                        "Then she checks the hive yard, and then she goes for a drink. Find her trail.")
                .accept("I'll track her.", "Hear buzzing, walk toward it. Hear angry buzzing, walk faster.")
                .decline("Not now.", "She'll come home. Queens always do. Eventually.")
                .active("About the swarm…")
                .look("crown", 254.5, 73.0, -133.5, 40.0, new double[]{196.5, 101.5, -87.5},
                        "There — a gold-and-black haze around the tallest crown. The swarm, showing off.",
                        "The tallest tree stands south-west of the house. Look up at its crown from here.")
                .visit("yard", 234.5, 72, -163.5, 6,
                        "The hive yard hums. A few stragglers say she passed through.",
                        "The hive yard — north-west of the house, on the path.")
                .visit("mere", 246.0, 71, -118.5, 5,
                        "Bees drink in a neat little row along the jetty. The queen was here — and she's heading home.",
                        "Bees drink too. The jetty on Mirror Mere, just south of the house.")
                .done("She's coming home.", "I can hear her! That's the 'I'm home, don't make a fuss' buzz.",
                        "Take this. And a jar, when the mead's ready. Ask in a month. Ask nicely."));

        add(new Builder("summit_souvenir", "lost_tourist", "A Souvenir from the Summit", 200)
                .chip("Still lost?")
                .pitch("I'll be honest. I'm not going up there. My legs have filed a complaint.",
                        "But could you? Stand on the very top of Skyreach. There's an old cairn on its shoulder, too.",
                        "Then come tell me what it was like. Lie a little if it was boring.")
                .accept("I'll go up.", "The brochure says 'the path, then the bell'. I still think that's poetry.")
                .decline("Not today.", "That's fine. I'll sketch the market cross. Again.")
                .active("About the summit…")
                .visit("summit", -268.5, 205, -109.5, 6,
                        "The High Bell, the top of Skyreach. The whole island below you, small as a map.",
                        "The summit — out of the West Gate, then the path that winds once round the crag.")
                .visit("cairn", -216.5, 148, -86.5, 7,
                        "The shoulder cairn. Somebody left a button on the top stone. Pim would love this.",
                        "The cairn stands on the mountain's shoulder, just off the summit path.")
                .done("I made it up.", "You did? What's it like? No — don't tell me. Yes — tell me. It's windy, isn't it.",
                        "For you. I was saving it for a postcard, but you're better than a postcard."));

        add(new Builder("hermits_minute", "hermit", "The Hermit's Minute", 120)
                .chip("Can I sit with you?")
                .pitch("Sit here with me for a little while. No talking, no jumping around, no rummaging in your bag.",
                        "Give it about forty breaths. Then the forest starts to show you what it's doing.",
                        "And come back once it's dark. The night sounds completely different, I promise.")
                .accept("I'll sit with you.", "Good. Get comfortable. We start now.")
                .decline("Not right now.", "That's alright. The forest isn't going anywhere.")
                .active("About listening…")
                .linger("sit", -289.5, 70, -310.5, 3.5, 40, false,
                        "You stop fidgeting. Leaves rustle, a woodpecker knocks, and far away you can hear the sea.",
                        "Just stay near me and stand still for a while. Breathe slowly.")
                .linger("night", -289.5, 70, -310.5, 3.5, 20, true,
                        "At night the wood creaks like an old ship. Owls call to each other, and Moss smiles in the dark.",
                        "Come back after dark, same spot, and stand still again.")
                .done("I listened.", "You heard it, didn't you? Most people only ever hear themselves.",
                        "Take this. I know, coins are noisy. Spend them on something quiet."));

        add(new Builder("night_light", "mushroom_forager", "Night Light", 150)
                .chip("Glowing mushrooms?")
                .pitch("After dark, three of the giant caps around here glow. Pale blue at the gills.",
                        "Stand under all three before morning. Don't touch, don't lick, don't name them.",
                        "One just east of my patch, two behind it on the south side.")
                .accept("I'll find them.", "Bring a torch. Not for light — for courage.")
                .decline("Not tonight.", "Fair. Mushrooms are patient. That's their whole thing.")
                .active("About the caps…")
                .visitNight("east_cap", 323.5, 80, -201.5, 6, new double[]{323.5, 88.5, -201.5},
                        "The first cap glows like a lamp in fog. You feel slightly smarter. You aren't.",
                        "The first one's just east of my patch, down the slope.")
                .visitNight("tall_cap", 319.5, 84, -177.5, 6, new double[]{319.5, 95.5, -177.5},
                        "The second one hums. Mushrooms don't hum. This one does.",
                        "The second is the tall one, south-east of here.")
                .visitNight("south_cap", 294.5, 84, -176.5, 6, new double[]{294.5, 91.5, -176.5},
                        "The third throws blue light across the grass. Fireflies arrive to argue with it.",
                        "The third stands south-west, behind my patch.")
                .done("I saw all three.", "All three! You've got the eyes for it. Or the luck. Same thing out here.",
                        "And some advice: the blue ones are safe. The other blue ones aren't."));

        add(new Builder("long_shot", "bookie", "Odds Mulligan's Long Shot", 250)
                .limit(90)
                .chip("What's the wager?")
                .pitch("Ninety seconds. You run to the West Gate, slap the stone, and run back to me.",
                        "Horses allowed. Teleports — I'll know.",
                        "Win, I pay double. Lose, I tell everyone. Clock starts when you say yes.")
                .accept("You're on.", "Clock's running! Why are you still here?!")
                .decline("No bet.", "Smart. Boring, but smart.")
                .active("Still running!")
                .visit("gate", -70.5, 78, -138.5, 6,
                        "You slap the West Gate. Now back to Odds — run!",
                        "The West Gate — down the lane and west, toward the mountain.")
                .fail("Time! I've seen faster snails. Come back when you've stretched.")
                .done("Back! Pay up.", "Under ninety! I'd check your boots for springs if I weren't paying.",
                        "Double, as promised. Don't tell Vince."));
    }

    // ------------------------------------------------------------------ runtime

    private static IsleErrands instance;

    private final AetherionQuests plugin;
    private final File file;
    private final Map<UUID, Map<String, Progress>> players = new HashMap<>();
    /** Each held errand's card top right (Core {@link HudTop}, a PROGRESS claim), per player and errand. */
    private final Map<UUID, Map<String, BossBar>> cards = new HashMap<>();
    /**
     * Where the leading errand sends each player, worked out on the errands' clock: the radar asks for it several
     * times a second, the compass every half second.
     */
    private final Map<UUID, Location> leads = new HashMap<>();
    /** The errand that leads each player here (its card is the mission), worked out with the cards. */
    private final Map<UUID, String> leaders = new HashMap<>();
    private boolean dirty;
    private BukkitTask task;
    private long clock;

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    /**
     * Within the PROGRESS tier: the leading errand's card over the quest's (weight 0), the others under it; an isle's
     * own lesson (10), a dungeon floor (15) and Morningbell's guide (20) stay over it.
     */
    private static final int LEAD_WEIGHT = 5;
    /** A card's text rows are at most this wide (vanilla font px): the narrowest card under the mission. */
    private static final int CARD_ROW_PX = 128;
    /** The arrows stop this close to the spot (as the hint trail does). */
    private static final double ARRIVED = 6.0d;

    private IsleErrands(AetherionQuests plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "isle-errands.yml");
        load();
    }

    public static IsleErrands start(AetherionQuests plugin) {
        if (instance != null) {
            instance.stop();
        }
        instance = new IsleErrands(plugin);
        Bukkit.getPluginManager().registerEvents(instance, plugin);
        instance.task = Bukkit.getScheduler().runTaskTimer(plugin, instance::tick, 40L, 10L);
        return instance;
    }

    public static IsleErrands get() {
        return instance;
    }

    /** A player wipe: every errand of this player is forgotten. */
    public void forget(UUID id) {
        if (id == null) {
            return;
        }
        hideCards(id);
        leads.remove(id);
        leaders.remove(id);
        if (players.remove(id) != null) {
            dirty = true;
            save();
        }
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (UUID id : List.copyOf(cards.keySet())) {
            hideCards(id);
        }
        leads.clear();
        leaders.clear();
        save();
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("isle-errands.enabled", true);
    }

    private static Errand errandFor(String npcId) {
        if (npcId == null) {
            return null;
        }
        for (Errand e : ERRANDS.values()) {
            if (e.npcId().equalsIgnoreCase(npcId)) {
                return e;
            }
        }
        return null;
    }

    private Map<String, Progress> of(Player player) {
        return players.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
    }

    // ------------------------------------------------------------------ text (EN here, DE in talk.isle_*)

    private static String key(Errand e, String field) {
        return "isle_" + e.id() + "_" + field;
    }

    private static String text(Player p, Errand e, String field, String en) {
        return LangPack.say(p, key(e, field), en);
    }

    private static String[] lines(Player p, Errand e, String field, String[] en) {
        return LangPack.sayLines(p, key(e, field), en);
    }

    private static String spotText(Player p, Errand e, Spot s, String field, String en) {
        String k = key(e, s.id() + "_" + field);
        return LangPack.say(p, k, en);
    }

    private static String npcName(Errand e) {
        QuestNPC npc = QuestNPCRegistry.getNPC(e.npcId());
        return npc == null ? e.npcId() : npc.getName();
    }

    // ------------------------------------------------------------------ the chip (DialogManager#offerTopics)

    /**
     * The errand reply chip for this NPC right now, or null. {@code reoffer} brings the small-talk chips back
     * once the errand lines have played.
     */
    public static TalkUx.Choice chip(Player player, QuestNPC npc, Runnable reoffer) {
        IsleErrands self = instance;
        if (self == null || player == null || npc == null || !self.enabled()) {
            return null;
        }
        Errand e = errandFor(npc.getId());
        if (e == null) {
            return null;
        }
        AetherionQuests plugin = self.plugin;
        if (!QuestStoryGate.tutorialDone(player, plugin.getQuestManager())) {
            return null;
        }
        Progress p = self.of(player).get(e.id());
        if (p != null && p.state == State.DONE) {
            return null;
        }
        if (p == null) {
            String label = text(player, e, "chip", e.chip());
            return new TalkUx.Choice(label, NamedTextColor.GOLD, () -> self.pitch(player, npc, e, reoffer), false, label);
        }
        if (p.state == State.READY) {
            String label = text(player, e, "done_chip", e.doneChip());
            return new TalkUx.Choice(label, NamedTextColor.GREEN, () -> self.turnIn(player, npc, e, reoffer), false, label);
        }
        String label = text(player, e, "active_chip", e.activeChip());
        return new TalkUx.Choice(label, NamedTextColor.YELLOW, () -> self.nudge(player, npc, e, reoffer), false, label);
    }

    private void say(Player player, QuestNPC npc, String[] lines) {
        for (String line : lines) {
            LivingNpcProfile.say(player, npc, de.aetherion.quests.talk.TalkText.fill(player, line));
        }
    }

    /**
     * An errand's status or hint: a note under the compass, top right ({@link QuestNote}). Nothing when the HUD cannot
     * draw it (classic HUD, pack off): the errand-giver's own lines in the talk field still carry the errand.
     */
    private static void note(Player player, BarChrome.Icon icon, String title, TextColor accent, List<String> rows,
                             int ticks) {
        QuestNote.show(player, icon, title, accent, rows, ticks);
    }

    /** A running note (a meter, a wait) rewritten in place under one key instead of a new one each time. */
    private static void tally(Player player, String key, BarChrome.Icon icon, String title, TextColor accent,
                              List<String> rows, int ticks) {
        QuestNote.tally(player, key, icon, title, accent, rows, ticks);
    }

    private void after(Player player, Runnable then) {
        long wait = Math.max(5L, DialogPace.untilReplies(player));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                then.run();
            }
        }, wait);
    }

    private void pitch(Player player, QuestNPC npc, Errand e, Runnable reoffer) {
        say(player, npc, lines(player, e, "pitch", e.pitch()));
        after(player, () -> {
            TalkUx talk = TalkUx.get();
            if (talk == null) {
                return;
            }
            String yes = text(player, e, "accept", e.acceptLabel());
            String no = text(player, e, "decline", e.declineLabel());
            List<TalkUx.Choice> choices = new ArrayList<>();
            choices.add(new TalkUx.Choice(yes, NamedTextColor.GREEN, () -> accept(player, npc, e, reoffer), false, yes));
            choices.add(new TalkUx.Choice(no, NamedTextColor.GRAY, () -> {
                say(player, npc, lines(player, e, "declined", e.declined()));
                after(player, reoffer);
            }, false, no));
            talk.choices(player, npc.getId(), npc.getName(), choices);
        });
    }

    private void accept(Player player, QuestNPC npc, Errand e, Runnable reoffer) {
        Progress p = new Progress();
        p.started = System.currentTimeMillis();
        p.lead = p.started;
        p.quest = questNow(player);
        of(player).put(e.id(), p);
        dirty = true;
        say(player, npc, lines(player, e, "accepted", e.accepted()));
        // from here its card top right and the arrows carry it (the ten-second note that said the same is gone)
        refresh(player);
        player.playSound(player.getLocation(), Sound.UI_TOAST_IN, SoundCategory.PLAYERS, 0.8f, 1.2f);
        after(player, reoffer);
    }

    /**
     * "About that errand…": the next hint again, and the errand takes the lead back (the arrows go to its next spot).
     * Then "On my way." or let it go ({@link #giveUp}); a race runs on and cannot be let go.
     */
    private void nudge(Player player, QuestNPC npc, Errand e, Runnable reoffer) {
        Progress p = of(player).get(e.id());
        Spot next = p == null ? null : nextSpot(e, p);
        if (p != null && p.state != State.DONE) {
            p.lead = System.currentTimeMillis();
            p.quest = questNow(player);
            dirty = true;
            refresh(player);
        }
        if (next != null) {
            LivingNpcProfile.say(player, npc, de.aetherion.quests.talk.TalkText.fill(player, spotText(player, e, next, "hint", next.hint())));
        }
        if (p != null && e.limitSeconds() > 0) {
            long left = e.limitSeconds() - (System.currentTimeMillis() - p.started) / 1000L;
            tally(player, "isle_errand_time:" + e.id(), BarChrome.Icon.HOURGLASS, text(player, e, "title", e.title()),
                    NamedTextColor.RED, List.of("§c⏱ " + Math.max(0, left) + "s"), 80);
            after(player, reoffer);
            return;
        }
        after(player, () -> {
            TalkUx talk = TalkUx.get();
            Progress now = of(player).get(e.id());
            if (talk == null || now == null || now.state != State.ACTIVE) {
                reoffer.run();
                return;
            }
            String go = LangPack.say(player, "isle_onway", "On my way.");
            String drop = LangPack.say(player, "isle_drop", "I'll leave it.");
            List<TalkUx.Choice> choices = new ArrayList<>();
            choices.add(new TalkUx.Choice(go, NamedTextColor.GREEN, reoffer, false, go));
            choices.add(new TalkUx.Choice(drop, NamedTextColor.GRAY, () -> giveUp(player, npc, e, reoffer), false, drop));
            talk.choices(player, npc.getId(), npc.getName(), choices);
        });
    }

    /** Lets a held errand go: its card and its arrows go, the giver answers as to a "not now", it can be taken again. */
    private void giveUp(Player player, QuestNPC npc, Errand e, Runnable reoffer) {
        Progress p = of(player).get(e.id());
        if (p == null || p.state == State.DONE) {
            reoffer.run();
            return;
        }
        of(player).remove(e.id());
        dirty = true;
        hideCard(player.getUniqueId(), e.id());
        refresh(player);
        say(player, npc, lines(player, e, "declined", e.declined()));
        player.playSound(player.getLocation(), Sound.UI_TOAST_OUT, SoundCategory.PLAYERS, 0.7f, 1.0f);
        after(player, reoffer);
    }

    private void turnIn(Player player, QuestNPC npc, Errand e, Runnable reoffer) {
        Progress p = of(player).get(e.id());
        if (p == null || p.state != State.READY) {
            return;
        }
        if (e.limitSeconds() > 0 && expired(e, p)) {
            fail(player, e, p, npc);
            after(player, reoffer);
            return;
        }
        p.state = State.DONE;
        dirty = true;
        hideCard(player.getUniqueId(), e.id());
        refresh(player);
        say(player, npc, lines(player, e, "done", e.done()));
        after(player, () -> {
            plugin.getQuestManager().giftCoins(player, e.reward());
            String title = text(player, e, "title", e.title());
            note(player, BarChrome.Icon.QUEST_READY, "✔ " + LangPack.say(player, "isle_errand", "Errand") + " · "
                    + title, NamedTextColor.GREEN, List.of("§7" + doneCount(player) + "/" + ERRANDS.size()), 140);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.7f, 1.3f);
            reoffer.run();
        });
    }

    private int doneCount(Player player) {
        int n = 0;
        for (Progress p : of(player).values()) {
            if (p.state == State.DONE) {
                n++;
            }
        }
        return n;
    }

    private static Spot nextSpot(Errand e, Progress p) {
        for (Spot s : e.spots()) {
            if (!p.found.contains(s.id())) {
                return s;
            }
        }
        return null;
    }

    private static boolean expired(Errand e, Progress p) {
        return e.limitSeconds() > 0 && System.currentTimeMillis() - p.started > e.limitSeconds() * 1000L;
    }

    private void fail(Player player, Errand e, Progress p, QuestNPC npc) {
        of(player).remove(e.id());
        dirty = true;
        hideCard(player.getUniqueId(), e.id());
        refresh(player);
        String[] fail = lines(player, e, "fail", e.fail());
        if (npc != null) {
            say(player, npc, fail);
        } else if (fail.length > 0) {
            note(player, BarChrome.Icon.WARN, "✖ " + text(player, e, "title", e.title()), NamedTextColor.RED,
                    List.of("§7" + de.aetherion.quests.talk.TalkText.fill(player, fail[0])), 160);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.8f, 0.6f);
    }

    // ------------------------------------------------------------------ progress (every 10 ticks)

    private static boolean night(World world) {
        long t = world.getTime() % 24000L;
        return t >= 12800L && t <= 23200L;
    }

    private void tick() {
        clock++;
        if (!enabled() || players.isEmpty()) {
            if (!cards.isEmpty() || !leads.isEmpty() || !leaders.isEmpty()) {
                for (UUID id : List.copyOf(cards.keySet())) {
                    hideCards(id);
                }
                leads.clear();
                leaders.clear();
            }
            return;
        }
        String worldName = plugin.getConfig().getString("island-cast.world", "world");
        for (Player player : Bukkit.getOnlinePlayers()) {
            Map<String, Progress> mine = players.get(player.getUniqueId());
            if (mine == null || mine.isEmpty() || !player.getWorld().getName().equals(worldName)) {
                continue;
            }
            for (Map.Entry<String, Progress> entry : new ArrayList<>(mine.entrySet())) {
                Errand e = ERRANDS.get(entry.getKey());
                Progress p = entry.getValue();
                if (e == null || p.state == State.DONE) {
                    continue;
                }
                if (e.limitSeconds() > 0 && expired(e, p)) {
                    fail(player, e, p, null);
                    continue;
                }
                if (p.state != State.ACTIVE) {
                    continue;
                }
                for (Spot s : e.spots()) {
                    if (!p.found.contains(s.id())) {
                        check(player, e, p, s);
                    }
                }
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (players.containsKey(id) || cards.containsKey(id) || leads.containsKey(id)) {
                refresh(player);
            }
        }
        if (dirty && clock % 60 == 0) {
            save();
        }
    }

    // ------------------------------------------------------------------ the cards and the lead

    /**
     * The id of the quest that would lead here (the one the quest card shows: {@link
     * de.aetherion.quests.ui.QuestPlace#shown}), or null. A quest of another place never takes the lead from an
     * errand on the island (2026-12-18: a tracked Exile quest left the island with no lead at all).
     */
    private String questNow(Player player) {
        QuestManager quests = plugin.getQuestManager();
        if (quests == null || player == null) {
            return null;
        }
        try {
            Quest quest = de.aetherion.quests.ui.QuestPlace.shown(player, quests);
            return quest == null ? null : quest.getId();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** True while an errand leads this player (its card is the one quest card; the quest waits). */
    public static boolean leads(Player player) {
        IsleErrands self = instance;
        return self != null && player != null && self.leaders.containsKey(player.getUniqueId());
    }

    /** A running errand as the quest log lists it: its title, the next hint (or the way back) and how far it is. */
    public record Running(String id, String title, String next, boolean ready, int found, int total, boolean leading) {
    }

    /** The errands this player holds and has not handed in yet, the one that leads first. */
    public static List<Running> running(Player player) {
        IsleErrands self = instance;
        if (self == null || player == null) {
            return List.of();
        }
        Map<String, Progress> mine = self.players.get(player.getUniqueId());
        if (mine == null || mine.isEmpty()) {
            return List.of();
        }
        String leader = self.leaders.get(player.getUniqueId());
        List<Running> out = new ArrayList<>();
        for (Errand e : ERRANDS.values()) {
            Progress p = mine.get(e.id());
            if (p == null || p.state == State.DONE) {
                continue;
            }
            boolean ready = p.state == State.READY;
            Spot spot = ready ? null : nextSpot(e, p);
            String next = ready ? LangPack.format(player, "talk.isle_return", "Back to {0}.", npcName(e))
                    : spot == null ? "" : de.aetherion.quests.talk.TalkText.fill(player,
                    spotText(player, e, spot, "hint", spot.hint()));
            Running r = new Running(e.id(), text(player, e, "title", e.title()), next, ready, p.found.size(),
                    e.spots().size(), e.id().equals(leader));
            if (r.leading()) {
                out.add(0, r);
            } else {
                out.add(r);
            }
        }
        return out;
    }

    /** The quest log's "guide me there" on an errand: it takes the lead (as asking its giver about it does). */
    public static void takeLead(Player player, String errandId) {
        IsleErrands self = instance;
        if (self == null || player == null || errandId == null) {
            return;
        }
        Progress p = self.of(player).get(errandId);
        if (p == null || p.state == State.DONE) {
            return;
        }
        p.lead = System.currentTimeMillis();
        p.quest = self.questNow(player);
        self.dirty = true;
        self.refresh(player);
    }

    /**
     * The quest log's "guide me there" on a quest of this place: every errand steps back, so the quest leads, until
     * an errand is taken up again (its giver, or the log).
     */
    public static void yieldLead(Player player) {
        IsleErrands self = instance;
        if (self == null || player == null) {
            return;
        }
        Map<String, Progress> mine = self.players.get(player.getUniqueId());
        if (mine == null) {
            return;
        }
        for (Progress p : mine.values()) {
            if (p.state != State.DONE) {
                p.quest = "-yielded-";
            }
        }
        self.dirty = true;
        self.refresh(player);
    }

    /**
     * Where the errand this player took up last sends them now (its next spot, or its giver once every spot is
     * found), or null when no errand leads: the quest (or the hint) does. The compass, the ground arrows and the radar
     * follow it.
     */
    public static Location leadTarget(Player player) {
        // the notice board's job leads the same way when it was taken up last (round islewalk)
        Location job = BoardJobs.leadTarget(player);
        if (job != null) {
            return job;
        }
        IsleErrands self = instance;
        if (self == null || player == null) {
            return null;
        }
        Location at = self.leads.get(player.getUniqueId());
        return at == null || at.getWorld() != player.getWorld() ? null : at;
    }

    /**
     * The errands this player holds, as the lead weighs them ({@link ErrandTrack.Open}): for the notice board's job,
     * which takes part in the same "taken up last leads" (round islewalk).
     */
    static List<ErrandTrack.Open> opens(Player player) {
        IsleErrands self = instance;
        Map<String, Progress> mine = self == null || player == null ? null : self.players.get(player.getUniqueId());
        List<ErrandTrack.Open> open = new ArrayList<>();
        if (mine != null) {
            for (Map.Entry<String, Progress> entry : mine.entrySet()) {
                Progress p = entry.getValue();
                if (p.state != State.DONE && ERRANDS.containsKey(entry.getKey())) {
                    open.add(new ErrandTrack.Open(entry.getKey(), p.lead > 0 ? p.lead : p.started, p.quest));
                }
            }
        }
        return open;
    }

    /** The errands plus the notice board's job when it has somewhere to send the player: one lead for all. */
    private static List<ErrandTrack.Open> withBoard(List<ErrandTrack.Open> open, Player player) {
        ErrandTrack.Open job = BoardJobs.open(player);
        if (job == null) {
            return open;
        }
        List<ErrandTrack.Open> all = new ArrayList<>(open);
        all.add(job);
        return all;
    }

    /** The player's cards and lead as they are now (on the errands' clock and after every change). */
    private void refresh(Player player) {
        UUID id = player.getUniqueId();
        Map<String, Progress> mine = players.get(id);
        String worldName = plugin.getConfig().getString("island-cast.world", "world");
        boolean here = player.isOnline() && player.getWorld().getName().equals(worldName);
        List<ErrandTrack.Open> open = new ArrayList<>();
        if (mine != null) {
            for (Map.Entry<String, Progress> entry : mine.entrySet()) {
                Progress p = entry.getValue();
                if (p.state != State.DONE && ERRANDS.containsKey(entry.getKey())) {
                    open.add(new ErrandTrack.Open(entry.getKey(), p.lead > 0 ? p.lead : p.started, p.quest));
                }
            }
        }
        if (!here || open.isEmpty() || !enabled()) {
            // errands live on the island: elsewhere their cards wait and nothing leads
            hideCards(id);
            leads.remove(id);
            leaders.remove(id);
            return;
        }
        String leader = ErrandTrack.leader(withBoard(open, player), questNow(player));
        Location lead = null;
        Set<String> shown = new java.util.HashSet<>();
        for (ErrandTrack.Open o : open) {
            if (!o.id().equals(leader)) {
                // one quest on screen (Robb 2026-12-18): only the leading errand has a card, the others wait
                continue;
            }
            Errand e = ERRANDS.get(o.id());
            Progress p = mine.get(o.id());
            Location goal = goal(player, e, p);
            lead = goal;
            card(player, e, p, true, goal);
            shown.add(o.id());
        }
        if (leader != null) {
            leaders.put(id, leader);
        } else {
            leaders.remove(id);
        }
        Map<String, BossBar> bars = cards.get(id);
        if (bars != null) {
            for (String key : List.copyOf(bars.keySet())) {
                if (!shown.contains(key)) {
                    hideCard(id, key);
                }
            }
        }
        if (lead != null) {
            leads.put(id, lead);
        } else {
            leads.remove(id);
        }
    }

    /** Where a held errand sends the player: its next spot, or its giver (where it stands now) once all are found. */
    private static Location goal(Player player, Errand e, Progress p) {
        if (p.state == State.READY) {
            Location at = NpcPresence.locate(e.npcId());
            return at == null || at.getWorld() == null || !at.getWorld().equals(player.getWorld()) ? null : at;
        }
        Spot s = nextSpot(e, p);
        return s == null ? null : new Location(player.getWorld(), s.x(), s.y(), s.z());
    }

    /** One errand's card: title and count, the next hint (or the way back), the way while it leads. */
    private void card(Player player, Errand e, Progress p, boolean leading, Location goal) {
        int total = e.spots().size();
        boolean ready = p.state == State.READY;
        String clockText = null;
        if (e.limitSeconds() > 0) {
            clockText = ErrandTrack.clock(e.limitSeconds() - (System.currentTimeMillis() - p.started) / 1000L);
        }
        java.util.function.ToIntFunction<String> width = de.aetherion.core.api.TextWidth::legacy;
        String head = ErrandTrack.head(LangPack.say(player, "isle_errand", "Errand"), text(player, e, "title", e.title()),
                p.found.size(), total, clockText, CARD_ROW_PX, width);
        List<String> hint = List.of();
        Spot next = ready ? null : nextSpot(e, p);
        if (next != null) {
            String line = de.aetherion.quests.talk.TalkText.fill(player, spotText(player, e, next, "hint", next.hint()));
            if (next.night() && !night(player.getWorld())) {
                line = line + " (" + LangPack.say(player, "isle_after_dusk", "after dusk") + ")";
            }
            hint = ErrandTrack.rows(line, CARD_ROW_PX, 2, width);
        }
        String back = ready ? LangPack.format(player, "talk.isle_return", "Back to {0}.", npcName(e)) : null;
        String way = "";
        if (leading && goal != null) {
            Location at = player.getLocation();
            double dx = goal.getX() - at.getX();
            double dz = goal.getZ() - at.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > ARRIVED) {
                way = " §8· §e" + ErrandTrack.arrow(at.getYaw(), dx, dz) + " §7" + Math.round(dist) + "m";
            }
        }
        String text = ErrandTrack.card(head, hint, ready, back, way);
        net.kyori.adventure.text.Component name = LEGACY.deserialize(BarChrome.legacy(BarChrome.Family.QUEST,
                ready ? BarChrome.Icon.QUEST_READY : BarChrome.Icon.QUEST, text));
        float progress = ErrandTrack.progress(p.found.size(), total, ready);
        BossBar.Color color = ready ? BossBar.Color.GREEN : BossBar.Color.YELLOW;
        Map<String, BossBar> bars = cards.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
        BossBar bar = bars.get(e.id());
        if (bar == null) {
            bar = BossBar.bossBar(name, progress, color, BossBar.Overlay.PROGRESS);
            bars.put(e.id(), bar);
        } else {
            bar.name(name);
            bar.progress(progress);
            bar.color(color);
        }
        try {
            HudTop.show(player, bar, HudTop.Tier.PROGRESS, leading ? LEAD_WEIGHT : -LEAD_WEIGHT);
        } catch (LinkageError olderCore) {
            // a Core without the HUD manager: the errand's notes still carry it
        }
    }

    private void hideCard(UUID id, String errand) {
        Map<String, BossBar> bars = cards.get(id);
        BossBar bar = bars == null ? null : bars.remove(errand);
        if (bar != null) {
            try {
                HudTop.hide(id, bar);
            } catch (LinkageError ignored) {
                // nothing was claimed
            }
        }
        if (bars != null && bars.isEmpty()) {
            cards.remove(id);
        }
    }

    private void hideCards(UUID id) {
        Map<String, BossBar> bars = cards.remove(id);
        if (bars == null) {
            return;
        }
        for (BossBar bar : bars.values()) {
            try {
                HudTop.hide(id, bar);
            } catch (LinkageError ignored) {
                // nothing was claimed
            }
        }
    }

    private void check(Player player, Errand e, Progress p, Spot s) {
        Location at = player.getLocation();
        World world = player.getWorld();
        double dx = at.getX() - s.x();
        double dz = at.getZ() - s.z();
        double flat = Math.sqrt(dx * dx + dz * dz);
        boolean dark = night(world);
        // Hint shimmer within 28 blocks (not for LOOK: the target is the hint).
        if (clock % 4 == 0 && flat < 28.0d && s.kind() != Kind.LOOK && (!s.night() || dark)) {
            double[] b = s.beacon() != null ? s.beacon() : new double[]{s.x(), s.y() + (s.kind() == Kind.TOUCH ? 0.6d : 1.2d), s.z()};
            Location shimmer = new Location(world, b[0], b[1], b[2]);
            if (s.night()) {
                de.aetherion.core.api.Vfx.particle(player, Particle.DUST, shimmer, 6, 0.6, 0.4, 0.6, 0.0, new Particle.DustOptions(Color.fromRGB(120, 200, 255), 1.6f));
            } else {
                de.aetherion.core.api.Vfx.particle(player, Particle.WAX_ON, shimmer, 3, 0.3, 0.3, 0.3, 0.0);
            }
        }
        switch (s.kind()) {
            case VISIT -> {
                if (flat <= s.radius() && Math.abs(at.getY() - s.y()) <= s.radius() + 4.0d && (!s.night() || dark)) {
                    found(player, e, p, s);
                } else if (s.night() && !dark && flat <= s.radius() && clock % 20 == 0) {
                    tally(player, "isle_errand_night:" + e.id(), BarChrome.Icon.HINT, text(player, e, "title", e.title()),
                            NamedTextColor.GRAY, List.of("§7" + LangPack.say(player, "isle_needs_night",
                                    "Nothing glows yet. Come back after dusk.")), 120);
                }
            }
            case LINGER -> {
                boolean inside = flat <= s.radius() && Math.abs(at.getY() - s.y()) <= 3.0d && (!s.night() || dark);
                if (!inside) {
                    p.linger.remove(s.id());
                    p.still = null;
                    return;
                }
                boolean moved = p.still != null && p.still.getWorld() == world && p.still.distanceSquared(at) > 0.36d;
                p.still = at.clone();
                int ticks = moved ? 0 : p.linger.getOrDefault(s.id(), 0) + 10;
                p.linger.put(s.id(), ticks);
                int need = s.seconds() * 20;
                if (ticks >= need) {
                    p.linger.remove(s.id());
                    found(player, e, p, s);
                } else if (clock % 2 == 0) {
                    int pct = (int) (ticks * 10L / Math.max(1, need));
                    tally(player, "isle_errand_linger:" + e.id(), BarChrome.Icon.HOURGLASS,
                            text(player, e, "title", e.title()), NamedTextColor.DARK_GREEN,
                            List.of("§2" + "▮".repeat(pct) + "§8" + "▮".repeat(10 - pct) + " §7" + (moved
                                    ? LangPack.say(player, "isle_still", "stand still…")
                                    : LangPack.say(player, "isle_listen", "listening…"))), 40);
                }
            }
            case LOOK -> {
                if (flat > s.radius() || s.target() == null) {
                    return;
                }
                Location eye = player.getEyeLocation();
                Vector to = new Vector(s.target()[0] - eye.getX(), s.target()[1] - eye.getY(), s.target()[2] - eye.getZ());
                double dist = to.length();
                if (dist < 1.0e-3 || eye.getDirection().angle(to) > Math.toRadians(11.0d)) {
                    return;
                }
                RayTraceResult hit = world.rayTraceBlocks(eye, to.clone().normalize(), Math.max(1.0d, dist - 4.0d));
                if (hit == null || hit.getHitBlock() == null) {
                    found(player, e, p, s);
                }
            }
            case TOUCH -> {
                // handled by onTouch
            }
        }
    }

    private void found(Player player, Errand e, Progress p, Spot s) {
        if (!p.found.add(s.id())) {
            return;
        }
        dirty = true;
        int n = p.found.size();
        int total = e.spots().size();
        String title = text(player, e, "title", e.title());
        List<String> rows = new ArrayList<>();
        rows.add("§7" + de.aetherion.quests.talk.TalkText.fill(player, spotText(player, e, s, "found", s.found())));
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.8f, 1.2f + n * 0.1f);
        Location fx = s.beacon() != null ? new Location(player.getWorld(), s.beacon()[0], s.beacon()[1], s.beacon()[2])
                : player.getLocation().add(0, 1.0, 0);
        de.aetherion.core.api.Vfx.particle(player, Particle.HAPPY_VILLAGER, fx, 12, 0.6, 0.6, 0.6, 0.0);
        if (n >= total) {
            p.state = State.READY;
            String who = npcName(e);
            rows.add("§6➥ " + LangPack.format(player, "talk.isle_return", "Back to {0}.", "§e" + who + "§6"));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.5f, 1.4f);
        } else {
            Spot next = nextSpot(e, p);
            if (next != null) {
                rows.add("§8➥ §7" + spotText(player, e, next, "hint", next.hint()));
            }
        }
        note(player, n >= total ? BarChrome.Icon.QUEST_READY : BarChrome.Icon.STAR, "✧ " + title + " · " + n + "/" + total,
                NamedTextColor.YELLOW, rows, 180);
        refresh(player);
    }

    // ------------------------------------------------------------------ touch / teleport / quit

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTouch(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null) {
            return;
        }
        if (event.getClickedBlock().getType() == org.bukkit.Material.BELL) {
            return; // bells answer through BellRingEvent (clicks and arrows alike)
        }
        touched(event.getPlayer(), event.getClickedBlock());
    }

    /** Bells count when rung by hand or by the player's arrow ("nobody climbs that"). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRing(org.bukkit.event.block.BellRingEvent event) {
        org.bukkit.entity.Entity by = event.getEntity();
        Player player = null;
        if (by instanceof Player p) {
            player = p;
        } else if (by instanceof org.bukkit.entity.Projectile projectile && projectile.getShooter() instanceof Player p) {
            player = p;
        }
        if (player != null) {
            touched(player, event.getBlock());
        }
    }

    private void touched(Player player, Block block) {
        Map<String, Progress> mine = players.get(player.getUniqueId());
        if (mine == null || mine.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Progress> entry : mine.entrySet()) {
            Errand e = ERRANDS.get(entry.getKey());
            Progress p = entry.getValue();
            if (e == null || p.state != State.ACTIVE) {
                continue;
            }
            for (Spot s : e.spots()) {
                if (s.kind() != Kind.TOUCH || p.found.contains(s.id())) {
                    continue;
                }
                double dx = block.getX() + 0.5d - s.x();
                double dy = block.getY() + 0.5d - s.y();
                double dz = block.getZ() + 0.5d - s.z();
                if (dx * dx + dy * dy + dz * dz > s.radius() * s.radius()) {
                    continue;
                }
                if (s.night() && !night(block.getWorld())) {
                    tally(player, "isle_errand_night:" + e.id(), BarChrome.Icon.HINT, text(player, e, "title", e.title()),
                            NamedTextColor.GRAY, List.of("§7" + LangPack.say(player, "isle_lamp_day",
                                    "Broad daylight. The lamps wake after dusk.")), 120);
                    return;
                }
                Location fx = block.getLocation().add(0.5, 0.6, 0.5);
                de.aetherion.core.api.Vfx.particle(player, Particle.FLAME, fx, 6, 0.15, 0.15, 0.15, 0.01);
                found(player, e, p, s);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (cause != PlayerTeleportEvent.TeleportCause.COMMAND && cause != PlayerTeleportEvent.TeleportCause.PLUGIN) {
            return;
        }
        if (event.getFrom().getWorld() == event.getTo().getWorld() && event.getFrom().distanceSquared(event.getTo()) < 400.0d) {
            return; // small corrections (seat snaps, talk pulls) aren't cheating
        }
        Player player = event.getPlayer();
        Map<String, Progress> mine = players.get(player.getUniqueId());
        if (mine == null) {
            return;
        }
        for (Map.Entry<String, Progress> entry : new ArrayList<>(mine.entrySet())) {
            Errand e = ERRANDS.get(entry.getKey());
            if (e != null && e.limitSeconds() > 0 && entry.getValue().state != State.DONE) {
                fail(player, e, entry.getValue(), null);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // Core's HUD manager forgets the player's claims itself; the bars go with them
        cards.remove(event.getPlayer().getUniqueId());
        leads.remove(event.getPlayer().getUniqueId());
        leaders.remove(event.getPlayer().getUniqueId());
        Map<String, Progress> mine = players.get(event.getPlayer().getUniqueId());
        if (mine == null) {
            return;
        }
        // A race can't survive logging out; everything else waits.
        mine.entrySet().removeIf(en -> {
            Errand e = ERRANDS.get(en.getKey());
            boolean drop = e != null && e.limitSeconds() > 0 && en.getValue().state != State.DONE;
            if (drop) {
                dirty = true;
            }
            return drop;
        });
        for (Progress p : mine.values()) {
            p.linger.clear();
            p.still = null;
        }
    }

    // ------------------------------------------------------------------ DEV / status

    public String status(Player player) {
        StringBuilder out = new StringBuilder("§6Errands §8· §7" + doneCount(player) + "/" + ERRANDS.size() + " done");
        for (Errand e : ERRANDS.values()) {
            Progress p = of(player).get(e.id());
            String mark = p == null ? "§8○" : (e.id().equals(leaderId(player)) ? "§d➤ " : "") + switch (p.state) {
                case ACTIVE -> "§e◐ " + p.found.size() + "/" + e.spots().size();
                case READY -> "§a◑ → " + npcName(e);
                case DONE -> "§a●";
            };
            out.append("\n ").append(mark).append(" §f").append(text(player, e, "title", e.title())).append(" §8(").append(npcName(e)).append(")");
        }
        return out.toString();
    }

    /** The errand that leads this player's arrows now, or null (for /questnpc's status). */
    private String leaderId(Player player) {
        Map<String, Progress> mine = players.get(player.getUniqueId());
        if (mine == null) {
            return null;
        }
        List<ErrandTrack.Open> open = new ArrayList<>();
        for (Map.Entry<String, Progress> entry : mine.entrySet()) {
            Progress p = entry.getValue();
            if (p.state != State.DONE) {
                open.add(new ErrandTrack.Open(entry.getKey(), p.lead > 0 ? p.lead : p.started, p.quest));
            }
        }
        return ErrandTrack.leader(withBoard(open, player), questNow(player));
    }

    public String reset(Player player) {
        players.remove(player.getUniqueId());
        hideCards(player.getUniqueId());
        leads.remove(player.getUniqueId());
        leaders.remove(player.getUniqueId());
        dirty = true;
        save();
        return "§eErrands reset for " + player.getName() + ".";
    }

    // ------------------------------------------------------------------ persistence

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = y.getConfigurationSection("players");
        if (root == null) {
            return;
        }
        for (String uuid : root.getKeys(false)) {
            ConfigurationSection ps = root.getConfigurationSection(uuid);
            if (ps == null) {
                continue;
            }
            UUID id;
            try {
                id = UUID.fromString(uuid);
            } catch (IllegalArgumentException exception) {
                continue;
            }
            Map<String, Progress> mine = new HashMap<>();
            for (String errand : ps.getKeys(false)) {
                ConfigurationSection es = ps.getConfigurationSection(errand);
                if (es == null || !ERRANDS.containsKey(errand)) {
                    continue;
                }
                Progress p = new Progress();
                try {
                    p.state = State.valueOf(es.getString("state", "ACTIVE").toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException exception) {
                    p.state = State.ACTIVE;
                }
                p.found.addAll(es.getStringList("found"));
                p.started = es.getLong("started", System.currentTimeMillis());
                p.lead = es.getLong("lead", p.started);
                p.quest = es.getString("quest", null);
                if (ERRANDS.get(errand).limitSeconds() > 0 && p.state != State.DONE) {
                    continue; // races don't survive restarts
                }
                mine.put(errand, p);
            }
            if (!mine.isEmpty()) {
                players.put(id, mine);
            }
        }
    }

    public void save() {
        if (!dirty) {
            return;
        }
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Map<String, Progress>> entry : players.entrySet()) {
            for (Map.Entry<String, Progress> e : entry.getValue().entrySet()) {
                String base = "players." + entry.getKey() + "." + e.getKey();
                y.set(base + ".state", e.getValue().state.name());
                y.set(base + ".found", new ArrayList<>(e.getValue().found));
                y.set(base + ".started", e.getValue().started);
                y.set(base + ".lead", e.getValue().lead);
                if (e.getValue().quest != null) {
                    y.set(base + ".quest", e.getValue().quest);
                }
            }
        }
        try {
            de.aetherion.core.persist.AtomicYaml.save(y, file);
            dirty = false;
        } catch (IOException exception) {
            plugin.getLogger().warning("isle-errands.yml: " + exception.getMessage());
        }
    }
}
