package de.aetherion.mining.isle;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudTop;
import de.aetherion.core.api.QuestProgressAccess;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.item.CustomItem;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Act VII · the Mining Eldervale lesson. A first visit is a short spine, not a desk:
 * <pre>
 *   land   ─ card + lesson bar (arrow, metres) to Old Wick by the landing lamp
 *   hook   ─ his bubble reads YOUR pick: ⛏ Mining Power vs coal 8 / copper 14 / iron 24 (a spare ⛏14 if you're short)
 *   do     ─ Strike Rhythm to Steady Pick — the lesson bar mirrors the meter, so idling visibly drains it
 *   find   ─ stop striking: when the series ends a geode grows out of the rock (the real Crystal Find rule); crack it
 *   close  ─ back to Wick: the skill in one sentence, coins + XP, Otto's contracts / way home → his plain desk
 * </pre>
 * The stage lives on the mine profile ({@code lesson}). Miners who already worked the isle skip it. Done sends
 * {@code ISLE_LESSON_MINE} to Quests (the road picker ticks the road off).
 */
public final class MineLesson {

    static final int NEW = 0;
    static final int MEET = 1;
    static final int STRIKE = 2;
    static final int FIND = 3;
    static final int RETURN = 4;
    static final int DONE = 5;

    /** The spare pick's power: enough for coal (8) and copper (14). */
    private static final double SPARE_POWER = 14.0d;
    private static final long REWARD_COINS = 400L;
    private static final int REWARD_XP = 120;
    private static final int STEADY_XP = 60;
    private static final String DONE_NOTE = "ISLE_LESSON_MINE";
    /** The way after the lesson: to Otto, with his orders into the open pit, after the first paid one to the lift. */
    private static final String WAY_OTTO = "way_otto";
    private static final String WAY_PIT = "way_pit";
    private static final String WAY_LIFT = "way_lift";
    private static final String WAY_ILSE = "way_ilse";
    private static final String WAY_FORGE = "way_forge";
    /** Robb's town sits at y 84 and up; the lift stations below are halls too. */
    private static final double TOWN_Y = 84.0d;

    private final MineIsle isle;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    /** Finished lessons already reported this server session (veterans and earlier finishers too). */
    private final Set<UUID> reported = new HashSet<>();
    private final Set<UUID> armed = new HashSet<>();
    private BukkitTask task;

    MineLesson(MineIsle isle) {
        this.isle = isle;
    }

    void start() {
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 25L, 10L);
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (UUID id : List.copyOf(bars.keySet())) {
            hide(id);
        }
    }

    /**
     * The strand's crossing step waits for this note. Veterans skip the lesson and players who finished it before
     * the strands never sent it, so a finished profile on the isle reports once per server session.
     */
    private void reportDone(Player player) {
        if (!reported.add(player.getUniqueId())) {
            return;
        }
        QuestProgressAccess quests = AetherServices.quests();
        if (quests != null) {
            quests.noteUsed(player, DONE_NOTE);
        }
    }

    // ------------------------------------------------------------------ heartbeat (every 10 ticks)

    private void tick() {
        Set<UUID> here = new HashSet<>();
        for (Player player : MineWorld.visitors(isle.plugin())) {
            if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
                continue;
            }
            here.add(player.getUniqueId());
            MineProfiles.Profile profile = isle.profiles().of(player);
            if (profile.lesson == NEW) {
                begin(player, profile);
            }
            if (profile.lesson >= DONE) {
                reportDone(player);
            }
            if (profile.lesson == FIND && !isle.crystals().hasGeode(player.getUniqueId())) {
                // After a relog / restart (or a lost geode): the next strike grows one.
                armed.add(player.getUniqueId());
            }
            paint(player, profile);
            wayIlse(player, profile);
        }
        for (UUID id : List.copyOf(bars.keySet())) {
            if (!here.contains(id)) {
                hide(id);
            }
        }
    }

    /** Miners who already worked the isle before the lesson existed. */
    private static boolean veteran(MineProfiles.Profile profile) {
        return profile.districts.size() >= 4 || profile.contractsDone > 0 || profile.forgeRep > 0 || profile.crystals > 0;
    }

    private void begin(Player player, MineProfiles.Profile profile) {
        if (veteran(profile)) {
            profile.lesson = DONE;
            isle.profiles().markDirty();
            return;
        }
        land(player, profile);
    }

    private void land(Player player, MineProfiles.Profile profile) {
        profile.lesson = MEET;
        isle.profiles().markDirty();
        // After the isle's own first-discovery card, not over it.
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            if (!player.isOnline()) {
                return;
            }
            // Robb 2026-12-04: arriving was a wall of chat. Now: the area card on landing, then Old Wick calls you
            // over in a bubble over his head, and the lesson bar up top points at him. No chat.
            player.playSound(player.getLocation(), Sound.UI_TOAST_IN, SoundCategory.PLAYERS, 0.8f, 1.0f);
            isle.cast().call(player, MineRole.LAMPWARDEN, t(player,
                    "Over here, {player}! By the lamp. New on the rock?",
                    "Hier rüber, {player}! An der Lampe. Neu auf dem Fels?"));
        }, 50L);
        if (teacher() == null) {
            Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
                if (player.isOnline()) {
                    hookInChat(player);
                }
            }, 70L);
        }
    }

    // ------------------------------------------------------------------ the teacher

    /** Old Wick was clicked. True when the lesson took the click (his desk stays out of it). */
    boolean onTeacher(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        if (profile.lesson == NEW && MineWorld.onIsle(isle.plugin(), player)) {
            begin(player, profile);
        }
        if (profile.lesson < MEET || profile.lesson >= DONE) {
            return false;
        }
        if (isle.cast().teacherBusy(player)) {
            return true;
        }
        switch (profile.lesson) {
            case MEET -> hook(player);
            case STRIKE -> {
                remind(player, t(player,
                        "Hit rock until the bar under your crosshair reads Steady Pick, {player}. No pause longer than two seconds.",
                        "Schlag auf Fels, bis der Balken unter deinem Fadenkreuz Steady Pick zeigt, {player}. Keine Pause über zwei Sekunden."));
                pointQuarry(player);
            }
            case FIND -> remind(player, t(player,
                    "Finds: stop hitting and let the bar run out. A geode grows where you dug. Break it open and bring me what is inside.",
                    "Funde: Hör auf zu schlagen und lass den Balken leerlaufen. Wo du gegraben hast, wächst eine Geode. Schlag sie auf und bring mir, was drin ist."));
            case RETURN -> close(player);
            default -> {
            }
        }
        return true;
    }

    /**
     * Old Wick's first talk. Robb 2026-12-05: "sagt man soll steine kloppen. man sagt show me how. er sagt geh los
     * und mach. 0 erklärung" and "mining wird auf der mining island gefühlt 0 erklärt". So he teaches in three
     * short steps, each said when it is needed and each naming what to look at: the pick's power (here), the
     * rhythm and its bar under the crosshair ({@link #teachRhythm}), the find when a series ends ({@link #steady}).
     */
    private void hook(Player player) {
        List<String> lines = powerLines(player);
        List<TalkAccess.Reply> chips = List.of(
                new TalkAccess.Reply(t(player, "Show me how.", "Zeig mir, wie."), NamedTextColor.GOLD,
                        () -> teachRhythm(player), t(player, "Show me how.", "Zeig mir, wie.")),
                new TalkAccess.Reply(t(player, "What does it pay?", "Was bringt das?"), NamedTextColor.GRAY,
                        () -> stakes(player), t(player, "What does the rhythm pay?", "Was bringt der Rhythmus?")));
        if (!speak(player, lines, chips)) {
            hookInChat(player);
        }
    }

    /** The hook reads the player's own pick: the number on the tooltip stops being mysticism. */
    private List<String> powerLines(Player player) {
        double power = bestPickPower(player);
        String reads = power <= 0.0d
                ? t(player, "You carry no pick at all.", "Du hast gar keine Spitzhacke dabei.")
                : t(player, "Yours reads ⛏ " + (int) Math.round(power) + ".", "Deine zeigt ⛏ " + (int) Math.round(power) + ".");
        String verdict = power < SPARE_POWER
                ? t(player, "Too weak for copper. Take my spare, it reads ⛏ 14.",
                        "Zu schwach für Kupfer. Nimm meine Ersatzhacke, die zeigt ⛏ 14.")
                : t(player, "That opens coal and copper. Iron comes with your next pick.",
                        "Das öffnet Kohle und Kupfer. Eisen kommt mit deiner nächsten Hacke.");
        // Robb 2026-12-06: "etwas genauer und weniger wirr". One thought a line, numbers only where they are needed.
        return List.of(
                t(player, "Three things make a miner here, {player}: power, rhythm, finds. I show you each one at the rock.",
                        "Drei Dinge machen hier einen Bergmann, {player}: Kraft, Rhythmus, Funde. Ich zeig dir jedes am Fels."),
                t(player, "Power is the ⛏ number on your pick. Coal needs 8, copper 14, iron 24. Too low, and the pick bounces off.",
                        "Kraft ist die ⛏-Zahl auf deiner Hacke. Kohle braucht 8, Kupfer 14, Eisen 24. Ist sie zu klein, prallt die Hacke ab."),
                reads + " " + verdict);
    }

    /** "Show me how.": the rhythm, said plainly, with where to look and what to do right now. */
    private void teachRhythm(Player player) {
        List<String> lines = List.of(
                t(player, "Rhythm: hit rock and keep hitting. Every hit fills the small bar under your crosshair.",
                        "Rhythmus: Schlag auf Fels und hör nicht auf. Jeder Schlag füllt den kleinen Balken unter deinem Fadenkreuz."),
                t(player, "Pause longer than two seconds and it drains. When it is full it reads Steady Pick: more ore, faster swing.",
                        "Bei mehr als zwei Sekunden Pause läuft er leer. Ist er voll, steht dort Steady Pick: mehr Erz, schnellerer Schlag."),
                t(player, "Your task: follow the arrow to the rock face and hit until it says Steady Pick. Any rock counts.",
                        "Deine Aufgabe: Folg dem Pfeil zur Abbauwand und schlag, bis dort Steady Pick steht. Jeder Fels zählt."));
        List<TalkAccess.Reply> chips = List.of(new TalkAccess.Reply(t(player, "I'll try it.", "Ich probier's."),
                NamedTextColor.GOLD, () -> startStrike(player), t(player, "I'll try it.", "Ich probier's.")));
        if (!speak(player, lines, chips)) {
            for (String line : lines) {
                chat(player, line);
            }
        }
        // the lesson goes on whether or not the chip is clicked: walking off to the wall is the answer too
        startStrike(player);
    }

    private void stakes(Player player) {
        List<String> lines = List.of(
                t(player, "Rhythm is more ore and more speed. Steady Pick gives +10 Fortune, In the Seam +25, Anvil Chorus +50. Stop and it drains.",
                        "Rhythmus ist mehr Erz und mehr Tempo. Steady Pick gibt +10 Erz-Glück, In the Seam +25, Anvil Chorus +50. Bei Pause läuft er leer."),
                t(player, "And the same ore eight times in a row bursts the seam: a whole pocket at once.",
                        "Und achtmal dasselbe Erz hintereinander lässt die Ader platzen: eine ganze Tasche auf einmal."));
        List<TalkAccess.Reply> chips = List.of(new TalkAccess.Reply(t(player, "Show me how.", "Zeig mir, wie."),
                NamedTextColor.GOLD, () -> teachRhythm(player), t(player, "Show me how.", "Zeig mir, wie.")));
        if (!speak(player, lines, chips)) {
            teachRhythm(player);
        }
    }

    private void hookInChat(Player player) {
        for (String line : powerLines(player)) {
            chat(player, line);
        }
        teachRhythm(player);
    }

    private void startStrike(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        if (profile.lesson != MEET) {
            return;
        }
        if (bestPickPower(player) < SPARE_POWER) {
            ItemStack spare = sparePick();
            if (spare != null) {
                MineSkills.give(player, spare);
                de.aetherion.core.api.ActionBarLane.show(player, t(player, "§eOld Wick §7handed you a §aMining Pickaxe §8(⛏ 14)§7. Hold it to dig.",
                        "§eOld Wick §7gibt dir eine §aBergbau-Spitzhacke §8(⛏ 14)§7. Halt sie zum Graben."), 100);
            }
        }
        profile.lesson = STRIKE;
        isle.profiles().markDirty();
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.5f, 1.4f);
        pointQuarry(player);
        paint(player, profile);
    }

    /** The compass on the nearest quarry at roughly this height (any rock counts, a quarry just has ore). */
    private void pointQuarry(Player player) {
        MineDistricts.District best = null;
        double bestD = Double.MAX_VALUE;
        for (MineDistricts.District district : isle.districts().all()) {
            if (district.kind() != MineDistricts.Kind.QUARRY) {
                continue;
            }
            Location center = district.center(player.getWorld());
            if (center == null) {
                continue;
            }
            double d = center.distanceSquared(player.getLocation())
                    + 4.0d * Math.pow(center.getY() - player.getLocation().getY(), 2);
            if (d < bestD) {
                bestD = d;
                best = district;
            }
        }
        if (best != null) {
            isle.compass().guide(player, best);
        }
    }

    private void remind(Player player, String line) {
        if (!speak(player, List.of(line), List.of())) {
            chat(player, line);
        }
    }

    private void close(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        profile.lesson = DONE;
        isle.profiles().markDirty();
        forget(player.getUniqueId());
        MineSkills.coins(player, REWARD_COINS);
        MineSkills.bonus(player, REWARD_XP);
        HudStage.title(player, Title.title(MineText.legacy("§6§l" + t(player, "LESSON DONE", "LEKTION GESCHAFFT")),
                MineText.legacy(t(player, "§7Mining §8· §6+" + MineText.coins(REWARD_COINS) + " coins §8· §a+" + REWARD_XP + " XP",
                        "§7Bergbau §8· §6+" + MineText.coins(REWARD_COINS) + " Münzen §8· §a+" + REWARD_XP + " XP")),
                Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(3000), Duration.ofMillis(800))));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.8f, 1.2f);
        QuestProgressAccess quests = AetherServices.quests();
        if (quests != null) {
            quests.noteUsed(player, DONE_NOTE);
        }
        reported.add(player.getUniqueId());
        // Robb 2026-12-06: the close was four lines with five names in them. Now: what was learned, then ONE next
        // step (Otto), and that the lift comes after him. The arrow goes to Otto by itself; nobody has to ask.
        List<String> lines = List.of(
                t(player, "That is all three, {player}. Power opens the rock, rhythm gets more out of it, and a series that ends leaves a find.",
                        "Das sind alle drei, {player}. Kraft öffnet den Fels, Rhythmus holt mehr heraus, und eine Serie, die endet, lässt einen Fund zurück."),
                t(player, "Keep this first find. The Assayer asks for exactly this one when you reach Mining 20.",
                        "Behalt diesen ersten Fund. Der Assayer will genau den, wenn du Mining 20 hast."),
                t(player, "Now go to Otto, the arrow leads you. He pays coins for ore. After him the lift takes you down: deeper rock, better ore.",
                        "Geh jetzt zu Otto, der Pfeil führt dich. Er zahlt Münzen für Erz. Danach bringt dich der Lift nach unten: tieferer Fels, besseres Erz."));
        List<TalkAccess.Reply> chips = new ArrayList<>();
        chips.add(new TalkAccess.Reply(t(player, "On my way.", "Bin unterwegs."), NamedTextColor.GOLD,
                () -> say(player, t(player, "Mind your lamp.", "Pass auf deine Lampe auf.")), t(player, "On my way.", "Bin unterwegs.")));
        chips.add(new TalkAccess.Reply(t(player, "Brann's forge", "Branns Schmiede"), NamedTextColor.YELLOW,
                () -> pointRole(player, MineRole.FORGEMASTER), t(player, "Where's the forge?", "Wo ist die Schmiede?")));
        chips.add(new TalkAccess.Reply(t(player, "Way home?", "Weg nach Hause?"), NamedTextColor.AQUA,
                () -> pointHome(player), t(player, "How do I get home?", "Wie komm ich heim?")));
        if (!speak(player, lines, chips)) {
            if (bubbles(player)) {
                // the bubble is busy or out of reach: one line on the plate, the arrow does the rest
                chat(player, lines.get(2));
            } else {
                for (String line : lines) {
                    chat(player, line);
                }
            }
        }
        isle.compass().guide(player, MineRole.CLERK);
        isle.profiles().of(player).claimMark(WAY_OTTO);
        forgeNote(player);
    }

    /**
     * Once, for a miner who carries a blueprint tool (Robb 2026-12-03: whoever gets such a tool must be pointed to the
     * smith who raises it): a small note under the compass that Brann's forge does that.
     */
    void forgeNote(Player player) {
        if (isle.forge().blueprints(player).isEmpty() || !isle.cast().isPlaced(MineRole.FORGEMASTER)) {
            return;
        }
        MineProfiles.Profile profile = isle.profiles().of(player);
        if (!profile.claimMark("note_forge_tools")) {
            return;
        }
        isle.profiles().markDirty();
        try {
            de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.ANVIL,
                    MineText.legacy(t(player, "§6Brann's forge", "§6Branns Schmiede")), NamedTextColor.GOLD,
                    List.of(MineText.legacy(t(player, "§7He raises your blueprint tool,", "§7Er hebt dein Bauplan-Werkzeug,")),
                            MineText.legacy(t(player, "§7Tier I to IV. Boosters stay on it.", "§7Stufe I bis IV. Booster bleiben drauf."))),
                    240);
        } catch (LinkageError | RuntimeException older) {
            chat(player, t(player, "Brann's forge raises your blueprint tool, Tier I to IV.",
                    "Branns Schmiede hebt dein Bauplan-Werkzeug, Stufe I bis IV."));
        }
    }

    /**
     * Otto's board was opened. For a miner the lesson sent here (once): the arrow moves on to the Terraces, the open
     * pit below the rim, where coal, copper and iron stand in the walls and nothing bites. (Until 2026-12-06 it went
     * straight to the lift, which had no stop open for a newcomer.) The lift follows with the first paid order.
     */
    void onOtto(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        if (profile.lesson != DONE || profile.mark(WAY_OTTO) <= 0 || !profile.claimMark(WAY_PIT)) {
            return;
        }
        isle.profiles().markDirty();
        next(player, pit(), t(player, "§eThe Terraces §7(open pit)", "§eDie Terraces §7(offene Grube)"),
                t(player, "§6Ore for Otto", "§6Erz für Otto"),
                t(player, "§7The open pit below the rim: coal,", "§7Die offene Grube unterm Rand: Kohle,"),
                t(player, "§7copper and iron are in its walls.", "§7Kupfer und Eisen sind in den Wänden."));
    }

    /** An order was paid. The first time, the lift is the next thing to know (Robb 2026-12-06: "dann runter"). */
    void onPaid(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        if (profile.lesson != DONE || profile.mark(WAY_OTTO) <= 0 || !profile.claimMark(WAY_LIFT)) {
            return;
        }
        isle.profiles().markDirty();
        next(player, isle.lift().topGate(), t(player, "§eThe lift §7(way down)", "§eDer Lift §7(Weg nach unten)"),
                t(player, "§6The way down", "§6Der Weg nach unten"),
                t(player, "§7Deeper rock, better ore. Ring a station's", "§7Tieferer Fels, besseres Erz. Läute unten die"),
                t(player, "§7bell and the lift stops there for you.", "§7Glocke einer Station, dann hält der Lift dort."));
    }

    /**
     * Robb 2026-12-09: "man wird iwie nie an Ilse Veyne ran geführt" and the Satchel's invisible storage is "smart"
     * but never shown. Once, for a miner who finished the lesson, has been sent to Otto and carries a crystal find in
     * the Satchel: back up in town with no other arrow running, the compass turns to Ilse's Assay Office and a card
     * says where the finds wait and what Ilse does with them.
     */
    private void wayIlse(Player player, MineProfiles.Profile profile) {
        if (profile.lesson != DONE || profile.mark(WAY_OTTO) <= 0 || profile.mark(WAY_ILSE) > 0
                || profile.met.contains(MineRole.ASSAYER.id()) || !isle.cast().isPlaced(MineRole.ASSAYER)
                || player.getLocation().getY() < TOWN_Y || isle.compass().guiding(player)) {
            return;
        }
        MineDistricts.District here = isle.districts().at(player.getLocation());
        if (here == null || here.kind() != MineDistricts.Kind.HALL || isle.satchel().size(player) <= 0
                || !profile.claimMark(WAY_ILSE)) {
            return;
        }
        isle.profiles().markDirty();
        int finds = isle.satchel().size(player);
        next(player, isle.cast().whereabouts(MineRole.ASSAYER),
                t(player, "§dIlse Veyne §7(Assay Office)", "§dIlse Veyne §7(Assay Office)"),
                t(player, "§d" + finds + (finds == 1 ? " find" : " finds") + " in your Satchel",
                        "§d" + finds + (finds == 1 ? " Fund" : " Funde") + " in deiner Fundtasche"),
                t(player, "§7Crystal finds wait there §8· §f/satchel", "§7Kristallfunde warten dort §8· §f/satchel"),
                t(player, "§7Ilse grades, buys and records them.", "§7Ilse bewertet, kauft und verbucht sie."));
    }

    /**
     * A crew member was met for the first time. After Ilse, the forge is the stop nobody explained (Robb 2026-12-09:
     * "genau wie die forge, hinten bei pip. das wird gar nich gezeigt oder erklärt"): a little later, once the talk
     * is done, the compass turns to Brann and a card says what his forge does.
     */
    void onMet(Player player, MineRole role) {
        if (role != MineRole.ASSAYER) {
            return;
        }
        MineProfiles.Profile profile = isle.profiles().of(player);
        if (profile.lesson != DONE || profile.met.contains(MineRole.FORGEMASTER.id())
                || !isle.cast().isPlaced(MineRole.FORGEMASTER) || !profile.claimMark(WAY_FORGE)) {
            return;
        }
        isle.profiles().markDirty();
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            if (!player.isOnline() || isle.profiles().of(player).met.contains(MineRole.FORGEMASTER.id())) {
                return;
            }
            next(player, isle.cast().whereabouts(MineRole.FORGEMASTER),
                    t(player, "§6Brann Emberlock §7(The Forge)", "§6Brann Emberlock §7(Die Schmiede)"),
                    t(player, "§6Brann's forge §7· where Pip pumps", "§6Branns Schmiede §7· wo Pip pumpt"),
                    t(player, "§7Raises blueprint tools, Tier I to IV.", "§7Hebt Bauplan-Werkzeuge, Stufe I bis IV."),
                    t(player, "§7Marks for you, forge wares to buy.", "§7Marken für dich, Schmiedewaren zum Kaufen."));
        }, 260L);
    }

    /** Where a new miner's ore stands: the Terraces, or null on a server without the isle. */
    Location pit() {
        MineDistricts.District terraces = isle.districts().byId("terraces");
        return terraces == null || isle.world() == null ? null : terraces.center(isle.world());
    }

    private void next(Player player, Location at, String label, String title, String one, String two) {
        if (at == null) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            if (!player.isOnline() || !MineWorld.onIsle(isle.plugin(), player)) {
                return;
            }
            isle.compass().guide(player, label, at);
            try {
                de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.ARROW,
                        MineText.legacy(title), NamedTextColor.GOLD,
                        List.of(MineText.legacy(one), MineText.legacy(two)), 200);
            } catch (LinkageError | RuntimeException older) {
                // an older Core: the arrow stands alone
            }
        }, 40L);
    }

    private void pointRole(Player player, MineRole role) {
        isle.compass().guide(player, role);
        say(player, t(player, "Arrow's on " + role.shortName() + ".", "Der Pfeil zeigt auf " + role.shortName() + "."));
    }

    private void pointHome(Player player) {
        Location at = MineWorld.landing(isle.plugin());
        if (at != null) {
            isle.compass().guide(player, t(player, "§bSlime pad · home", "§bSprungpad · heim"), at);
        }
        say(player, t(player, "Same pad you landed on. Or §e/capital§f from anywhere.",
                "Dasselbe Pad, auf dem du gelandet bist. Oder §e/capital§f von überall."));
    }

    // ------------------------------------------------------------------ the loop (hooks)

    /** One hand strike on the isle, after the rhythm took it. */
    void onStrike(Player player, IsleOre ore, Location at) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        if (profile.lesson == STRIKE && isle.rhythm().tier(player).ordinal() >= StrikeRhythm.Tier.STEADY.ordinal()) {
            steady(player, profile);
        }
    }

    /** The lesson's crystal is due: the next series end grows it (CrystalFinds.seriesEnd). */
    boolean wantsCrystal(Player player) {
        UUID id = player.getUniqueId();
        if (isle.profiles().of(player).lesson != FIND || !armed.contains(id)) {
            return false;
        }
        armed.remove(id);
        return true;
    }

    private void steady(Player player, MineProfiles.Profile profile) {
        profile.lesson = FIND;
        isle.profiles().markDirty();
        MineSkills.bonus(player, STEADY_XP);
        armed.add(player.getUniqueId());
        HudStage.title(player, Title.title(MineText.legacy("§a§l" + t(player, "STEADY PICK", "STEADY PICK")),
                MineText.legacy(t(player, "§e+10 Fortune §7in rhythm §8· §fstop: a crystal",
                        "§e+10 Erz-Glück §7im Takt §8· §fStopp: ein Kristall")),
                Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2200), Duration.ofMillis(600))));
        paint(player, profile);
        // the third thing, said the moment it is needed; he may be out of sight, so the line comes on the plate
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            if (player.isOnline() && isle.profiles().of(player).lesson == FIND) {
                tell(player, t(player,
                        "That is Steady Pick. Now the finds: stop hitting and let the bar run out. A geode grows where you dug. Bring me what is inside.",
                        "Das ist Steady Pick. Jetzt die Funde: Hör auf zu schlagen und lass den Balken leerlaufen. Wo du gegraben hast, wächst eine Geode. Bring mir, was drin ist."));
            }
        }, 50L);
    }

    /** Old Wick from afar: his line on the caption plate (never in chat), else over the hotbar. */
    private void tell(Player player, String line) {
        try {
            de.aetherion.core.api.Spoken.line(player, "Old Wick", line.replace("{player}", player.getName()));
        } catch (LinkageError older) {
            chat(player, line);
        }
    }

    /** A geode was cracked open. */
    void onGeode(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        if (profile.lesson != FIND) {
            return;
        }
        armed.remove(player.getUniqueId());
        profile.lesson = RETURN;
        isle.profiles().markDirty();
        HudStage.title(player, Title.title(MineText.legacy("§d§l✦ " + t(player, "CRYSTAL FIND", "KRISTALLFUND")),
                MineText.legacy(t(player, "§7Ilse buys specimens §8· §fback to Old Wick",
                        "§7Ilse kauft Fundstücke §8· §fzurück zu Old Wick")),
                Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2400), Duration.ofMillis(600))));
        paint(player, profile);
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            if (player.isOnline() && isle.profiles().of(player).lesson == RETURN) {
                tell(player, t(player,
                        "A Crystal Find. The longer and better the series, the finer the find. Bring it here, {player}.",
                        "Ein Kristallfund. Je länger und besser die Serie, desto feiner der Fund. Bring ihn her, {player}."));
            }
        }, 50L);
    }

    /** The finder's geode sank or got cracked by someone else: the next strike grows another. */
    void onLost(UUID finder) {
        Player player = finder == null ? null : Bukkit.getPlayer(finder);
        if (player == null || isle.profiles().of(player).lesson != FIND) {
            return;
        }
        armed.add(finder);
        de.aetherion.core.api.ActionBarLane.show(player, t(player, "§7Gone. §fStrike a new series and stop — another one grows. Crack it this time.",
                "§7Weg. §fSchlag eine neue Serie und hör auf — dann wächst noch einer. Diesmal knacken."), 120);
    }

    /** The rest of the cast send lesson players back to Wick first. */
    boolean deferring(Player player) {
        int stage = isle.profiles().of(player).lesson;
        return stage >= MEET && stage < DONE;
    }

    // ------------------------------------------------------------------ the bar

    private void paint(Player player, MineProfiles.Profile profile) {
        if (profile.lesson < MEET || profile.lesson >= DONE) {
            hide(player.getUniqueId());
            return;
        }
        String head = t(player, "§6Isle lesson §8· ", "§6Insel-Lektion §8· ");
        String text;
        float progress;
        BossBar.Color color = BossBar.Color.YELLOW;
        switch (profile.lesson) {
            case MEET, RETURN -> {
                Location at = teacher();
                String verb = profile.lesson == MEET ? t(player, "Meet", "Triff") : t(player, "Back to", "Zurück zu");
                if (at == null || at.getWorld() != player.getWorld()) {
                    text = head + "§f" + verb + " §eOld Wick";
                    progress = 0.1f;
                } else {
                    double d = player.getLocation().distance(at);
                    text = head + "§f" + verb + " §eOld Wick §8· §e" + MineText.arrow(player, at) + " §7" + (int) d + "m"
                            + MineText.vertical(player, at);
                    progress = (float) Math.max(0.05d, Math.min(1.0d, 1.0d - d / 120.0d));
                }
            }
            case STRIKE -> {
                double stacks = Math.min(StrikeRhythm.Tier.STEADY.from, isle.rhythm().stacks(player));
                text = head + t(player, "§fStrike without stopping §8· §aSteady Pick §7", "§fSchlag ohne Pause §8· §aSteady Pick §7")
                        + (int) stacks + "§8/§7" + StrikeRhythm.Tier.STEADY.from;
                progress = (float) Math.max(0.02d, stacks / StrikeRhythm.Tier.STEADY.from);
                color = BossBar.Color.GREEN;
            }
            case FIND -> {
                boolean up = isle.crystals().hasGeode(player.getUniqueId());
                text = head + (up ? t(player, "§dA geode! §fStrike it open", "§dEine Geode! §fSchlag sie auf")
                        : t(player, "§fStop striking §8· §dwhen the series ends, a crystal forms",
                        "§fHör auf zu schlagen §8· §dwenn die Serie endet, entsteht ein Kristall"));
                progress = up ? 0.9f : 0.7f;
                color = BossBar.Color.PURPLE;
            }
            default -> {
                hide(player.getUniqueId());
                return;
            }
        }
        String title = BarChrome.legacy(BarChrome.Family.QUEST, BarChrome.Icon.PICK, text);
        BossBar bar = bars.get(player.getUniqueId());
        if (bar == null) {
            bar = BossBar.bossBar(MineText.legacy(title), progress, color, BossBar.Overlay.PROGRESS);
            bars.put(player.getUniqueId(), bar);
            HudTop.show(player, bar, HudTop.Tier.PROGRESS, 10);
            return;
        }
        bar.name(MineText.legacy(title));
        bar.progress(progress);
        bar.color(color);
    }

    /**
     * The lesson bar is up. Strike Rhythm keeps its own bar down meanwhile, so the first mining
     * lesson shows one bar on top, not two that say the same thing (R-28).
     */
    boolean barShown(UUID id) {
        return bars.containsKey(id);
    }

    private void hide(UUID id) {
        BossBar bar = bars.remove(id);
        Player player = Bukkit.getPlayer(id);
        if (bar != null && player != null) {
            HudTop.hide(player, bar);
        }
    }

    void forget(UUID id) {
        hide(id);
        armed.remove(id);
    }

    /** DEV: run the lesson again from the landing beat (no veteran skip). */
    public void replay(Player player) {
        forget(player.getUniqueId());
        land(player, isle.profiles().of(player));
    }

    /** DEV: mark it done without the walk. */
    public void skip(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        profile.lesson = DONE;
        isle.profiles().markDirty();
        forget(player.getUniqueId());
    }

    // ------------------------------------------------------------------ plumbing

    private Location teacher() {
        return isle.cast().isPlaced(MineRole.LAMPWARDEN) ? isle.cast().whereabouts(MineRole.LAMPWARDEN) : null;
    }

    private boolean speak(Player player, List<String> lines, List<TalkAccess.Reply> chips) {
        return isle.cast().teacherScript(player, lines, chips);
    }

    private void say(Player player, String line) {
        if (!speak(player, List.of(line), List.of())) {
            chat(player, line);
        }
    }

    private static boolean bubbles(Player player) {
        try {
            TalkAccess talk = AetherServices.talk();
            return talk != null && talk.bubbles(player);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private void chat(Player player, String line) {
        // Robb 2026-12-04: Wick never talks in chat for bubble players (the bar over the hotbar carries it)
        isle.cast().far(player, MineRole.LAMPWARDEN, line);
    }

    /** The best ⛏ Mining Power printed on any pickaxe this player carries (what the tooltip shows). */
    private static double bestPickPower(Player player) {
        AetherionItems items = AetherionItems.getInstance();
        double best = 0.0d;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack == null || !stack.getType().name().endsWith("_PICKAXE")) {
                continue;
            }
            double power = 0.0d;
            try {
                power = items == null || items.getItemManager() == null ? 0.0d
                        : items.getItemManager().getItemStats(stack).getMiningPower();
            } catch (LinkageError | RuntimeException ignored) {
            }
            best = Math.max(best, power);
        }
        return best;
    }

    private static ItemStack sparePick() {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null || items.getItemManager() == null ? null
                    : new CustomItem(items.getItemManager()).createMiningPickaxe();
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
    }

    static String t(Player player, String en, String de) {
        return AetherServices.german(player) ? de : en;
    }
}
