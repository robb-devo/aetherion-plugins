package de.aetherion.quests.story;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.HudStage;
import de.aetherion.core.exile.ExileVials;
import de.aetherion.items.world.ExileRifts;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.ui.QuestHint;
import de.aetherion.quests.util.QuestSkillGate;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

/**
 * The Exile's red thread (Robb 2026-12-10, after his run: "hier gibts keinerlei quest bzw hinweise, was zutun ist. nur
 * nen groben weg weiser ... wir brauchen hier nen roten faden"). Every boss of the island is the same four steps, and
 * the quest bar and the compass always show the one the player is on:
 *
 * <ol>
 * <li>the one who keeps the door says what is behind it (the Sentry for the Captain; Orrin, the Usher and the
 * Gardener's Boy give their own quests, so talking to them is the step);</li>
 * <li>through the door, into the boss's circle: its shades keep rising there, and now and then one leaves the
 * vial ({@link ExileRifts}); the bar shows how close the sure one is;</li>
 * <li>the vial in the bag: to the boss's site, hold it, right-click;</li>
 * <li>the boss down: a line on the caption plate, the arrow to whoever wants to hear it, and after that to the next
 * door.</li>
 * </ol>
 */
public final class ExileRoad {

    /** One boss of the island: its quest, who keeps its door, the door, the circle and the site. */
    private record Leg(String quest, String boss, String keeper, String keeperEn, String doorSpot, String doorEn,
                       String siteSpot, String siteEn, String circleEn) {
    }

    private static final Leg[] LEGS = {
            new Leg(LullabyQuests.CAPTAIN, "hollow_sun", "exile_sentry", "the Sentry", "exile_crater", "the Iron Ring",
                    "exile_sword", "Caedmon's sword", "the crater"),
            new Leg(LullabyQuests.HEART, "helios", "orrin", "Orrin", "exile_observatory", "the observatory door",
                    "exile_ring", "the Star Ring", "the observatory"),
            new Leg(LullabyQuests.DOLL, "hanging_saint", "exile_usher", "the Usher", "exile_theater", "the theatre grille",
                    "exile_music_box", "the music box", "the theatre's hall"),
            new Leg(LullabyQuests.SEED, "world_eater", "exile_gardener", "the Gardener's Boy", "exile_garden",
                    "the garden gate", "exile_maw", "the Maw", "the round garden"),
    };

    /** The keeper of the door told this player what to do (one flag per boss). */
    private static String toldFlag(String boss) {
        return "exile_told_" + boss;
    }

    private ExileRoad() {
    }

    private static Leg leg(Quest quest) {
        if (quest == null) {
            return null;
        }
        String id = quest.getId().toLowerCase(Locale.ROOT);
        for (Leg l : LEGS) {
            if (l.quest.equals(id)) {
                return l;
            }
        }
        return null;
    }

    private static Leg legOfBoss(String boss) {
        ExileVials.Vial vial = boss == null ? null : ExileVials.byBoss(boss.replace("_requiem", ""));
        String id = vial == null ? boss : vial.boss();
        for (Leg l : LEGS) {
            if (l.boss.equalsIgnoreCase(id)) {
                return l;
            }
        }
        return null;
    }

    /** What the quest bar and the compass say for an Exile boss quest that runs: target, line, fill, colour. */
    public record Step(String target, String line, double progress, BarColor color) {
    }

    /** The step of a running Exile boss quest, or null (not one of them, not running, not on the island). */
    public static Step step(Player p, QuestManager qm, Quest quest) {
        Leg l = leg(quest);
        if (l == null || p == null || qm == null || qm.getQuestState(p, quest) != QuestState.ACTIVE) {
            return null;
        }
        if (!StoryFlow.onExile(p)) {
            return null;
        }
        boolean told = StoryState.hasPlayerFlag(p, toldFlag(l.boss));
        boolean carries = carries(p, l.boss);
        boolean inside = inside(p, l.boss);
        // The keeper is a help, not a gate (Robb 2026-12-11): whoever already has the vial or stands past the door
        // goes on to the next step without having talked to him.
        if (!told && !carries && !inside && LullabyQuests.CAPTAIN.equals(l.quest)) {
            return new Step(l.keeper, LangPack.progress(p, "exile.road.talk." + l.boss,
                    "§eTalk to " + l.keeperEn + " at " + l.doorEn), 0.1, BarColor.YELLOW);
        }
        if (!inside) {
            String what = carries ? "§eThrough " + l.doorEn + " · then " + l.siteEn
                    : "§eThrough " + l.doorEn + " · right-click it";
            return new Step(QuestHint.SPOT_PREFIX + l.doorSpot,
                    LangPack.progress(p, (carries ? "exile.road.door_vial." : "exile.road.door.") + l.boss, what),
                    carries ? 0.7 : 0.25, BarColor.YELLOW);
        }
        if (carries) {
            return new Step(QuestHint.SPOT_PREFIX + l.siteSpot, LangPack.progress(p, "exile.road.site." + l.boss,
                    "§aHold the vial at " + l.siteEn + " · right-click"), 0.85, BarColor.GREEN);
        }
        int tally = ExileRifts.resonance(p, ExileVials.byBoss(l.boss).boss());
        int of = ExileRifts.pity();
        String line = LangPack.progress(p, "exile.road.circle." + l.boss,
                "§cFell the shades in " + l.circleEn + " · one leaves the vial") + " §8(" + tally + "/" + of + ")";
        return new Step(QuestHint.SPOT_PREFIX + "exile_circle_" + l.boss, line,
                0.3 + 0.35 * Math.min(1.0, tally / (double) Math.max(1, of)), BarColor.RED);
    }

    /** Where the compass points for a running Exile boss quest (null: the quest's own rules). */
    public static Location target(Player p, QuestManager qm, Quest quest) {
        Step s = step(p, qm, quest);
        return s == null ? null : QuestHint.locate(p, s.target());
    }

    // ------------------------------------------------------------------ the keepers

    /** A door's keeper said what lies behind it: the bar moves on to the circle. */
    static void told(Player p, String keeperId) {
        for (Leg l : LEGS) {
            if (l.keeper.equals(keeperId)) {
                StoryState.setPlayerFlag(p, toldFlag(l.boss));
            }
        }
    }

    /** What the keeper says when asked what to do (one topic of the desk). */
    static String[] howTo(Player p, String keeperId) {
        return switch (keeperId) {
            case "exile_sentry" -> LangPack.sayLines(p, "exile_sentry.desk.how.lines", new String[] {
                    "Through the bars, down into the crater. Put the Sun Guard down; one of them drops a vial with his ember.",
                    "Hold it at the sword and right-click. Then he wakes."});
            case "orrin" -> LangPack.sayLines(p, "orrin.desk.how.lines", new String[] {
                    "The glass-folk walk the floor round my ring. Break them; one of them carries her light in a vial.",
                    "Hold the vial at the Star Ring and right-click. The ring takes you to her."});
            case "exile_usher" -> LangPack.sayLines(p, "exile_usher.desk.how2.lines", new String[] {
                    "Through the grille, into the hall. The extras there drop a vial now and then.",
                    "Hold the vial at the music box on the stage and right-click. Then Seraphine plays."});
            case "exile_gardener" -> LangPack.sayLines(p, "exile_gardener.desk.how.lines", new String[] {
                    "Through the gate, along the path, to the round garden with the hedge. Roots crawl up there all the time.",
                    "Cut them down. One of them brings up a vial from below. Take it to the Maw, hold it, right-click."});
            default -> new String[0];
        };
    }

    /** True for the NPCs who keep a boss's door: their click opens the desk (with "What do I do?"), no speech. */
    static boolean isKeeper(String npcId) {
        for (Leg l : LEGS) {
            if (l.keeper.equals(npcId)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ the thread follows the player

    /**
     * The red thread is a help, never a gate (Robb 2026-12-11: "geht man einfach so zum Fahrstuhl, dann aktualisiert
     * sich der Pfeil"). Run every second for a player on the island:
     * <ul>
     * <li>the crossing was the errand: whoever leaves the quay (up the lift) without having talked to the Ferryman
     * has the "Across the Veil" step done, and the Captain's Fall starts, so the arrow goes on to the Iron Ring;</li>
     * <li>whoever walks into the circle of the boss whose step is next, with nothing else running, has that step
     * started for them (so the arrow, the bar and the kill credit are there without talking to the keeper first).</li>
     * </ul>
     */
    static void follow(Player p, QuestManager qm) {
        if (p == null || qm == null || !p.isOnline() || !StoryFlow.onExile(p)) {
            return;
        }
        Quest ferry = qm.getQuest(LullabyQuests.FERRY);
        if (ferry != null && !QuestHint.onCoast(p.getLocation())) {
            QuestState fs = qm.getQuestState(p, ferry);
            boolean due = fs == QuestState.ACTIVE
                    || fs == QuestState.AVAILABLE && StoryFlow.nextOpen(qm, p) != null
                    && LullabyQuests.FERRY.equals(StoryFlow.nextOpen(qm, p).id())
                    && QuestSkillGate.failReason(p, ferry) == null;
            if (due) {
                qm.completeQuest(p, ferry, false);
                start(p, qm, LullabyQuests.CAPTAIN);
                return;
            }
        }
        Quest running = qm.findActiveOrReadyQuest(p);
        if (running != null) {
            QuestState rs = qm.getQuestState(p, running);
            if (rs == QuestState.ACTIVE || rs == QuestState.READY) {
                return;
            }
        }
        // A boss felled while its quest was not running (another one was, or nobody had asked yet): the kill
        // counts now, and the step is the turn-in.
        for (Leg l : LEGS) {
            Quest q = qm.getQuest(l.quest);
            if (q != null && qm.getQuestState(p, q) == QuestState.AVAILABLE
                    && StoryState.hasPlayerFlag(p, killedFlag(l.boss))) {
                if (creditLate(p, qm, l, q)) {
                    return;
                }
            }
        }
        // Walked into a boss's circle with nothing running: that boss's step starts, in whatever order.
        if (!StoryState.completed(qm, p, LullabyQuests.FERRY)) {
            return;
        }
        for (Leg l : LEGS) {
            Quest q = qm.getQuest(l.quest);
            if (q != null && qm.getQuestState(p, q) == QuestState.AVAILABLE && inside(p, l.boss)) {
                start(p, qm, l.quest);
                return;
            }
        }
    }

    /** Seen kills of bosses whose quest was not running: kept until the quest can take them. */
    private static String killedFlag(String boss) {
        return "exile_killed_" + boss;
    }

    /** Starts the leg's quest and gives it the kill the player already made; true when the quest took it. */
    private static boolean creditLate(Player p, QuestManager qm, Leg l, Quest q) {
        if (!qm.startQuest(p, q)) {
            return false;
        }
        for (de.aetherion.quests.model.Objective o : q.getObjectives()) {
            qm.addProgress(p, q.getId(), o.getTarget(), Math.max(1, o.getAmount()));
        }
        announceKill(p, l);
        return true;
    }

    private static void start(Player p, QuestManager qm, String questId) {
        Quest quest = qm.getQuest(questId);
        if (quest != null && qm.getQuestState(p, quest) == QuestState.AVAILABLE) {
            qm.startQuest(p, quest);
        }
    }

    // ------------------------------------------------------------------ after a boss

    /** A boss of the island fell with this player in the fight: one line, and the arrow to who wants to hear it. */
    public static void onBossKill(Player p, String bossId) {
        Leg l = legOfBoss(bossId);
        if (l == null || p == null) {
            return;
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            return;
        }
        QuestManager qm = plugin.getQuestManager();
        Quest q = qm == null ? null : qm.getQuest(l.quest);
        QuestState state = q == null ? null : qm.getQuestState(p, q);
        if (state == QuestState.COMPLETED) {
            return;
        }
        if (state == QuestState.AVAILABLE) {
            // out of order (Robb 2026-12-11: free exploring): remember the kill, the quest takes it when it can
            StoryState.setPlayerFlag(p, killedFlag(l.boss));
            Bukkit.getScheduler().runTaskLater(plugin, () -> follow(p, qm), 150L);
            return;
        }
        announceKill(p, l);
    }

    /** After the death scene: the plate, then the arrow to whoever wants to hear it. */
    private static void announceKill(Player p, Leg l) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            return;
        }
        String turnIn = LullabyQuests.CAPTAIN.equals(l.quest) ? "exile_sentry"
                : LullabyQuests.HEART.equals(l.quest) || LullabyQuests.DOLL.equals(l.quest) ? "exile_usher" : "exile_gardener";
        String who = "exile_sentry".equals(turnIn) ? "the Sentry at the Iron Ring"
                : "exile_usher".equals(turnIn) ? "the Usher at the Little Theatre" : "the Gardener's Boy at the garden gate";
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) {
                return;
            }
            HudStage.caption(p, LangPack.say(p, "exile.road.after." + l.boss, "It's over here. Tell " + who + "."), 100);
            QuestHint.show(p, turnIn, LangPack.say(p, "exile.road.after_label." + l.boss, "Tell " + who));
        }, 140L);
    }

    /** An Exile boss quest was handed in: the next door, on the plate and the arrow. */
    static void afterTurnIn(Player p, QuestManager qm, String questId) {
        if (leg(qm.getQuest(questId)) == null) {
            return;
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline() || !StoryFlow.onExile(p)) {
                return;
            }
            String[] next = ExileStory.nextDoor(p, qm);
            HudStage.caption(p, next[2], 120);
            QuestHint.show(p, next[0], next[1]);
            ActionBarLane.show(p, Component.text("→ " + next[1], NamedTextColor.GOLD));
        }, 60L);
    }

    // ------------------------------------------------------------------ helpers

    private static boolean carries(Player p, String boss) {
        ExileVials.Vial vial = ExileVials.byBoss(boss);
        if (vial == null) {
            return false;
        }
        for (ItemStack item : p.getInventory().getContents()) {
            if (item != null && vial.boss().equals(ExileVials.bossOf(item))) {
                return true;
            }
        }
        return false;
    }

    /** Past the boss's door: in the crater, the observatory, the theatre's hall, the Root-Ground. */
    static boolean inside(Player p, String boss) {
        Location at = p.getLocation();
        World w = at.getWorld();
        if (w == null || !w.getName().equalsIgnoreCase(LullabyQuests.EXILE_WORLD)) {
            // the fights of Helios and the Last Seed run in worlds of their own
            return true;
        }
        double x = at.getX();
        double y = at.getY();
        double z = at.getZ();
        return switch (boss) {
            case "hollow_sun" -> y < 113 && sq(x - 96, z + 112) < 50 * 50;
            case "helios" -> x < -96.5 && sq(x + 114, z + 166) < 34 * 34;
            case "hanging_saint" -> x < 9.5 && x > -56 && z > 42 && z < 96 && y > 140;
            case "world_eater" -> x < -58.5 && y > 120 && y < 160 && z > 20 && z < 135;
            default -> false;
        };
    }

    private static double sq(double dx, double dz) {
        return dx * dx + dz * dz;
    }
}
