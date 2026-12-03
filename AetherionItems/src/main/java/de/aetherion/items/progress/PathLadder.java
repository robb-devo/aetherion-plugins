package de.aetherion.items.progress;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.QuestProgressAccess;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.codex.CodexService;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillService;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * The player's path (GRUNDLAGEN §7, 2026-11-27; reworked 2026-12-02 to the way the game really runs now, Robb:
 * "Path is outdated, the booster is already done in Morningbell"): nine milestones, each one only a gate the game
 * already has (the isle's graduation, the horse, the hook, boss kills, Aetherion Level, skill level). The Handbook
 * shows it; Today points at it. Nothing here unlocks anything: it reads what is there and says what comes next.
 * The Aetherion Level only appears where it is the real gate (the island at 20, the Exile at 75).
 */
public final class PathLadder {

    public enum State { DONE, NOW, LATER }

    /** One milestone as the reader sees it. */
    public record Step(int number, String name, String todo, String reward, State state) {
    }

    /** The four Borderlands rite bosses (BorderlandsRiteService.T1). */
    private static final String[] RITE_BOSSES = {"hollow_lurker", "mcnugget", "bridge_troll", "skuldugery"};

    /** Marks the main world's threads stamp (Quests: GraduateLanding, MountChain, HookChain), read as "mark:<key>". */
    private static final String GRADUATED = "mark:tutorial_graduation";
    private static final String MOUNTED = "mark:stable_first_mount";
    private static final String HOOKED = "mark:cinder_hook";

    private PathLadder() {
    }

    /** What the gates read today. */
    private record Facts(QuestProgressAccess.JournalQuest lesson, boolean arrived, boolean mounted, boolean hooked, boolean rite, boolean floorOne,
                         boolean pathwarden, boolean finale, int level, int bestSkill, String bestSkillName) {
    }

    private static Facts facts(Player player) {
        QuestProgressAccess quests = AetherServices.quests();
        AetherionItems plugin = AetherionItems.getInstance();
        SkillService skills = plugin == null ? null : plugin.getSkills();
        CodexService codex = plugin == null ? null : plugin.getCodex();
        int level = skills == null ? 0 : skills.accountLevel(player);
        int best = 0;
        String bestName = null;
        if (skills != null) {
            for (AetherSkill.Category category : AetherSkill.Category.LEVELED) {
                int at = skills.skillLevel(player, category);
                if (at > best) {
                    best = at;
                    bestName = category.plain();
                }
            }
        }
        boolean rite = false;
        if (codex != null) {
            for (String boss : RITE_BOSSES) {
                rite |= codex.bossKills(player, boss) > 0L;
            }
        }
        boolean hooked = done(quests, player, HOOKED);
        boolean mounted = hooked || done(quests, player, MOUNTED);
        // whoever is past the harbour (orientation filed, or the horse) has arrived, also from before the isle
        boolean arrived = mounted || done(quests, player, GRADUATED) || done(quests, player, "orientation");
        QuestProgressAccess.JournalQuest lesson = lesson(quests, player);
        return new Facts(lesson, arrived && lesson == null, mounted, hooked, rite,
                codex != null && codex.bossKills(player, "dungeon_sentinel") > 0L,
                codex != null && codex.bossKills(player, "pathwarden") > 0L,
                codex != null && (codex.bossKills(player, "dungeon_aetherion") > 0L
                        || codex.bossKills(player, "aetherion") > 0L), // the Codex stores dungeon_aetherion (V2)
                level, best, bestName);
    }

    /**
     * The Morningbell lesson this player is in right now (the tutorial's Journal entry, id "morningbell"), or null.
     * 2026-12-02 (Robb: "ich spawne, schaue rein, und nächster schritt is direkt temper"): while it runs, the path
     * stands on "Arrived" and its goals are the island's, whatever an older run of this character stamped.
     */
    private static QuestProgressAccess.JournalQuest lesson(QuestProgressAccess quests, Player player) {
        if (quests == null) {
            return null;
        }
        try {
            for (QuestProgressAccess.JournalQuest quest : quests.journalQuests(player)) {
                if (quest != null && "morningbell".equals(quest.id())) {
                    return quest;
                }
            }
        } catch (RuntimeException ignored) {
            // no lesson to read
        }
        return null;
    }

    /** The Mining pad is open for this player: a blueprint tool was stamped, or the Mining Isle is known. */
    private static boolean mineRoadOpen(Player player) {
        try {
            AetherionItems plugin = AetherionItems.getInstance();
            if (plugin != null && plugin.blueprintUnlocks() != null && plugin.blueprintUnlocks().hasStampedAny(player)) {
                return true;
            }
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining != null && mining.knowsIsle(player);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static boolean done(QuestProgressAccess quests, Player player, String quest) {
        try {
            return quests != null && quests.isQuestCompleted(player, quest);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /** The nine milestones, the first one not done marked NOW. */
    public static List<Step> steps(Player player, boolean de) {
        Facts f = facts(player);
        boolean[] reached = {
                f.arrived(),
                f.mounted(),
                f.hooked(),
                f.rite(),
                f.level() >= ProgressionService.ISLAND_LEVEL,
                f.floorOne(),
                f.bestSkill() >= 50,
                f.level() >= 75 && f.pathwarden(),
                f.finale()
        };
        String[][] text = de ? DE : EN;
        List<Step> out = new ArrayList<>();
        boolean nowGiven = false;
        for (int i = 0; i < reached.length; i++) {
            State state;
            if (reached[i]) {
                state = State.DONE;
            } else if (!nowGiven) {
                state = State.NOW;
                nowGiven = true;
            } else {
                state = State.LATER;
            }
            out.add(new Step(i + 1, text[i][0], text[i][1], text[i][2], state));
        }
        return out;
    }

    public static int doneCount(List<Step> steps) {
        int n = 0;
        for (Step step : steps) {
            if (step.state() == State.DONE) {
                n++;
            }
        }
        return n;
    }

    /** Up to three concrete things to do next, in the order the path asks for them. */
    public static List<String> nextGoals(Player player, boolean de) {
        Facts f = facts(player);
        List<String> out = new ArrayList<>();
        if (f.lesson() != null) {
            String now = f.lesson().step() == null ? "" : org.bukkit.ChatColor.stripColor(f.lesson().step()).trim();
            String who = f.lesson().where() == null || f.lesson().where().isBlank() ? null : f.lesson().where();
            if (!now.isEmpty()) {
                out.add((de ? "Jetzt: " : "Now: ") + now + (who == null ? "" : " (" + who + ")"));
            }
            out.add(de ? "Lern auf Morningbell alles, was du brauchst: Die Leiste oben zeigt immer den nächsten Schritt."
                    : "Learn everything you need on Morningbell: the bar at the top always shows the next step.");
            out.add(de ? "Danach bringt dich die Fähre nach Anker Harbour."
                    : "Then the ferry takes you to Anker Harbour.");
            return out;
        }
        if (!f.arrived()) {
            out.add(de ? "Schließ Morningbell ab: Die Leiste oben zeigt deinen nächsten Schritt."
                    : "Finish Morningbell: the bar at the top shows your next step.");
        }
        if (!f.mounted()) {
            out.add(de ? "Temper in der Schmiede will sechs Eisenbarren für Hufeisen. Dann gehört das Pferd dir."
                    : "Temper at the forge wants six iron ingots for horseshoes. Then the horse is yours.");
        }
        if (f.mounted() && !f.hooked() && !mineRoadOpen(player)) {
            // 2026-12-03 (Robb): Mining comes first, steel (hook and boss) is the second chapter
            out.add(de ? "Erst Mining: der Shaft Foreman in der Shabby Mine. Ausrüstung, dein erstes Blaupausen-Werkzeug, dann die Mining-Insel."
                    : "Mining first: the Shaft Foreman in the Shabby Mine. Your kit, your first blueprint tool, then the Mining Isle.");
        }
        if (!f.hooked()) {
            out.add(de ? "Hol dir bei Cinder in den Borderlands deinen Enterhaken."
                    : "Get your grappling hook from Cinder in the Borderlands.");
        }
        if (!f.rite()) {
            out.add(de ? "Besiege einen Boss am Ritus-Kreis (Borderlands)."
                    : "Beat a boss at the Rite Circle (Borderlands).");
        }
        if (f.level() < ProgressionService.ISLAND_LEVEL) {
            out.add(de ? "Aetherion-Level " + ProgressionService.ISLAND_LEVEL + " bringt deine eigene Insel (jetzt "
                    + f.level() + "). Jedes Skill-Level zählt mit."
                    : "Aetherion Level " + ProgressionService.ISLAND_LEVEL + " brings your own island (now "
                    + f.level() + "). Every skill level counts.");
        }
        if (!f.floorOne()) {
            out.add(de ? "Schaff Dungeon-Ebene 1 (/dhub)." : "Clear Dungeon Floor 1 (/dhub).");
        }
        if (f.bestSkill() < 50) {
            String best = f.bestSkillName() == null ? "" : (de ? " (bester: " : " (best: ") + f.bestSkillName() + " " + f.bestSkill() + ")";
            out.add(de ? "Bring einen Skill auf Level 50" + best + "." : "Get one skill to level 50" + best + ".");
        }
        if (f.level() < 75) {
            out.add(de ? "Erreiche Aetherion-Level 75 (jetzt " + f.level() + ")." : "Reach Aetherion Level 75 (now " + f.level() + ").");
        }
        if (!f.pathwarden()) {
            out.add(de ? "Besiege den Pathwarden (Kolosseum)." : "Beat the Pathwarden (Colosseum).");
        }
        if (!f.finale()) {
            out.add(de ? "Besiege Aetherion mit den Aetherion Summons am Veil."
                    : "Beat Aetherion with the Aetherion Summons at the Veil.");
        }
        return out.size() > 3 ? out.subList(0, 3) : out;
    }

    private static final String[][] EN = {
            {"Arrived", "Finish Morningbell and take the ferry to Anker Harbour.", "Your first gear, a booster in your sword, the Journal."},
            {"Mounted", "Bring Temper six iron ingots for horseshoes.", "Your own horse."},
            {"Hooked", "Get the grappling hook from Cinder in the Borderlands.", "The grappling hook: the high ground opens."},
            {"Rite Victor", "Beat a Borderlands boss at the Rite Circle.", "Your first boss and its loot."},
            {"Islander", "Reach Aetherion Level 20 (all your skill levels together).", "Your own island, guilds, Compacted recipes."},
            {"Delver", "Clear Dungeon Floor 1 (T2 gear recommended).", "Dungeon Cores."},
            {"Master", "Get one skill to level 50.", "Mastery of one craft."},
            {"Exile", "Reach Aetherion Level 75 and beat the Pathwarden.", "The Exile, founding a guild."},
            {"Bellbearer", "Craft the Aetherion Summons and beat Aetherion.", "The finale."},
    };

    private static final String[][] DE = {
            {"Angekommen", "Schließ Morningbell ab und nimm die Fähre nach Anker Harbour.", "Erste Ausrüstung, ein Booster im Schwert, das Journal."},
            {"Beritten", "Bring Temper sechs Eisenbarren für Hufeisen.", "Dein eigenes Pferd."},
            {"Am Haken", "Hol dir bei Cinder in den Borderlands den Enterhaken.", "Der Enterhaken: Die Höhen stehen dir offen."},
            {"Ritus-Sieger", "Besiege einen Borderlands-Boss am Ritus-Kreis.", "Dein erster Boss und seine Beute."},
            {"Inselbesitzer", "Erreiche Aetherion-Level 20 (alle Skill-Level zusammen).", "Eigene Insel, Gilden, verdichtete Rezepte."},
            {"Tiefgänger", "Schaff Dungeon-Ebene 1 (T2-Ausrüstung empfohlen).", "Dungeon-Cores."},
            {"Meister", "Bring einen Skill auf Level 50.", "Meisterschaft in einem Handwerk."},
            {"Exilant", "Erreiche Aetherion-Level 75 und besiege den Pathwarden.", "Das Exil, eine Gilde gründen."},
            {"Glockenträger", "Stell die Aetherion Summons her und besiege Aetherion.", "Das Finale."},
    };
}
