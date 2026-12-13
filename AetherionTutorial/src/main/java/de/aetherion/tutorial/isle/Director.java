package de.aetherion.tutorial.isle;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.core.api.ItemFactoryAccess;
import de.aetherion.core.api.PetAccess;
import de.aetherion.core.api.ProgressAccess;
import de.aetherion.core.api.QuestBars;
import de.aetherion.core.api.QuestProgressAccess;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.TutorialStore;
import de.aetherion.tutorial.Txt;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs the lessons. One {@link Session} per player, one {@link Step} at a time.
 *
 * <p>Two rules shape every step (Robb, 2026-11-28):
 * <ul>
 *     <li>a conversation only moves on when the player talks to the person, and the person reacts when the task is
 *     done; nothing is said into the back of somebody walking away;</li>
 *     <li>what a step hands out (the axe, the coal, the booster) is handed out the moment the player talks to the
 *     teacher, never after a line was read: whoever clicks every bubble away still holds what the next step needs,
 *     and the bar at the top says what to do with it.</li>
 * </ul>
 *
 * <p>Somebody who comes back with a character of their own has no lesson: for them the island is simply open
 * (a free visit, {@link Session#free}). The people still talk to them, the wood, the pit and the field are theirs
 * to use, Hilde's ring and Old Clanger wait for whoever asks.
 */
public final class Director {

    private static final String LEASE = "morningbell";
    private static final int LOGS_GOAL = 4;
    /** Every stone of Ansel's armour is mined by the player (helmet 5, chestplate 8, leggings 7, boots 4). */
    private static final int STONE_GOAL = 24;
    /** Eight coal round the first pickaxe make the Mining Pickaxe. */
    private static final int COAL_GOAL = 8;
    /** Eight copper make the Mining Chestplate (copper ore drops its ingot, the furnaces are off). */
    private static final int COPPER_GOAL = 8;
    /** One stack (Robb 2026-12-05: "10 hat man innerhalb von 1 sekunde. mach 1 stack"). */
    private static final int WHEAT_GOAL = 64;
    /**
     * 2026-12-04 (Robb: an apple for wheat was confusing; "erfinde ne art pet item, was wir aus weizen craften ...
     * man soll das einmal herstellen"): Hob keeps the stack but four ears, the player keeps those four and bakes
     * the Pet Biscuit from them, four in a square.
     */
    private static final int BISCUIT_WHEAT = 4;
    private static final int COBBLE_FOR_ARMOUR = 24;
    /** Nine of one thing make a booster: the first one is pressed from the oak logs of Burr's bundle. */
    private static final int BOOSTER_LOGS = 9;
    private static final String FIRST_BOOSTER = "oak_booster";
    /** Clean parries and clean rolls Hilde wants to see before she moves on. */
    private static final int PARRY_GOAL = 2;
    private static final int ROLL_GOAL = 2;
    /** The species of the catching lesson: it hops about on the meadow by the fold. */
    private static final String LESSON_PET = "rabbit";
    private static final String[] ARMOUR = {"combat_helmet", "combat_chestplate", "combat_leggings", "combat_boots"};
    /** Facts of a run that outlive a relog (the booster is handed over once, a card is shown once). */
    private static final java.util.Set<String> PERSISTENT = java.util.Set.of("boosters", "overlook", "skills-card", "sphere-gift",
            "treat", "sphere-kit", "bundle", "stamina", "first-pet", "boss-coins", "walked-level");

    private final TutorialPlugin plugin;
    private final Isle isle;
    private final Map<UUID, Session> sessions = new HashMap<>();
    /** Where the copper seam is (found once, see copperSpot). */
    private Location copper;

    Director(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
    }

    // ------------------------------------------------------------------ sessions

    Session of(Player player) {
        return player == null ? null : sessions.get(player.getUniqueId());
    }

    private static long now() {
        return Bukkit.getCurrentTick();
    }

    /** A player set foot on the isle for a lesson (join). Picks it up where the store says it stopped. */
    void join(Player player) {
        UUID id = player.getUniqueId();
        TutorialStore.Entry entry = plugin.store().load(id);
        Session session = new Session(id);
        session.joinedAtMs = System.currentTimeMillis();
        session.guest = entry.guest;
        session.returning = entry.completedOnce || entry.guest;
        Step resume = entry.state == TutorialStore.State.IN_PROGRESS ? Step.parse(entry.step) : null;
        if (entry.state == TutorialStore.State.GRADUATING) {
            // the ferry cast off but the crossing never happened: Wim is still waiting
            resume = Step.TALK_WIM;
        }
        if (resume == null || resume == Step.DONE) {
            resume = Step.ARRIVE;
        } else if (resume == Step.BOSS) {
            resume = Step.GO_FLAT;
        } else if (resume == Step.DEPART) {
            resume = Step.TALK_WIM;
        }
        session.step = resume;
        session.morning = resume.ordinal() > Step.RING_BELL.ordinal();
        session.stepStarted = now();
        session.lastProgress = now();
        sessions.put(id, session);

        entry.name = player.getName();
        boolean fresh = resume == Step.ARRIVE;
        if (entry.state != TutorialStore.State.IN_PROGRESS || fresh) {
            // a new run (first morning, or a visit starting over)
            entry.state = TutorialStore.State.IN_PROGRESS;
            entry.started = System.currentTimeMillis();
            entry.seconds = 0L;
            entry.deaths = 0;
            entry.skipped = false;
            if (fresh) {
                entry.flags.clear();
            }
        }
        session.seen.addAll(entry.flags);
        entry.step = resume.name();
        plugin.store().save(id, entry);

        QuestBars.suppressAll(player, LEASE);
        isle.rules().applyTime(player, session);
        if (fresh) {
            // the house rules have put a newcomer where the flight begins (so that ground is the first to load)
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && of(player) == session) {
                    arrive(player, session);
                }
            }, 2L);
        } else {
            restore(player, session);
        }
    }

    /**
     * Somebody with a character of their own steps onto the island: no lesson, nothing is handed out and nothing
     * is written down. The island is simply open to them.
     */
    void visit(Player player) {
        UUID id = player.getUniqueId();
        Session session = new Session(id);
        session.joinedAtMs = System.currentTimeMillis();
        session.free = true;
        session.returning = true;
        session.morning = true;
        session.step = Step.DONE;
        session.stepStarted = now();
        session.lastProgress = now();
        sessions.put(id, session);
        QuestBars.suppressAll(player, LEASE);
        isle.rules().applyTime(player, session);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || of(player) != session) {
                return;
            }
            Guide.place(player, "MORNINGBELL", Txt.t(player, "§7where everyone starts", "§7wo alle anfangen"));
            Location post = isle.marks().at(isle.world(), "bell_post");
            player.playSound(post != null ? post : player.getLocation(), Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 2.5f, 0.8f);
            Spoken.line(player, Txt.t(player,
                    "§e✦ §fWelcome back to Morningbell. §7The island is open to you: its people, its wood, its pit, its field, Hilde's ring. "
                            + "§fCaptain Wim §7at the pier (or §f/tutorial leave§7) takes you back to the mainland.",
                    "§e✦ §fWillkommen zurück auf Morningbell. §7Die Insel steht dir offen: ihre Leute, ihr Wald, ihre Grube, ihr Feld, Hildes Ring. "
                            + "§fKapitän Wim §7am Steg (oder §f/tutorial verlassen§7) bringt dich zurück aufs Festland."));
        }, 30L);
    }

    void quit(Player player) {
        Session session = sessions.remove(player.getUniqueId());
        if (session == null) {
            return;
        }
        Guide.hide(player, session);
        QuestBars.release(player, LEASE);
        clearGolem(player);
        dropLessonPet(session);
        if (session.petBenched) {
            session.petBenched = false;
            PetAccess pets = AetherServices.pets();
            if (pets != null) {
                try {
                    pets.hideEquipped(player, false);
                } catch (RuntimeException ignored) {
                    // nothing to bring back
                }
            }
        }
        if (session.free) {
            // a visit leaves no trace in the tutorial files
            return;
        }
        TutorialStore.Entry entry = plugin.store().get(player.getUniqueId());
        entry.seconds += Math.max(0L, (System.currentTimeMillis() - session.joinedAtMs) / 1000L);
        remember(entry, session);
        plugin.store().save(player.getUniqueId(), entry);
        plugin.store().forget(player.getUniqueId());
    }

    /** Writes the once-per-run facts of the session into the store entry (the caller saves). */
    private static void remember(TutorialStore.Entry entry, Session session) {
        for (String fact : session.seen) {
            if (PERSISTENT.contains(fact)) {
                entry.flags.add(fact);
            }
        }
    }

    void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (of(player) != null) {
                quit(player);
            }
        }
    }

    // ------------------------------------------------------------------ answers for Notes

    /**
     * True while the combat kit should report clean moves (a parry, a roll, a finisher): during Hilde's drill,
     * among the graveyard's dead, in front of Old Clanger (he counts them), and for a visitor who asked for a round in the ring.
     */
    boolean drilling(Player player) {
        Session s = of(player);
        if (s == null) {
            return false;
        }
        return s.step.drill() || s.step == Step.FIGHT_RESTLESS || s.sparring || isle.boss().fighting(player);
    }

    boolean mayChop(Player player) {
        Session s = of(player);
        return s != null && s.step.ordinal() >= Step.FELL_TREE.ordinal();
    }

    Location target(Player player) {
        Session s = of(player);
        return s == null || s.scene || s.free ? null : targetOf(s);
    }

    QuestProgressAccess.JournalQuest journalEntry(Player player) {
        Session s = of(player);
        if (s == null || s.free || s.step == Step.DONE) {
            return null;
        }
        String step = "§f" + Txt.plainKeys(player, objective(player, s));
        String detail = Txt.t(player, "Nobody sails to the mainland unprepared: the island teaches you first.",
                "Niemand segelt unvorbereitet zum Festland: Die Insel bringt dir erst alles bei.");
        Cast.Member teacher = s.step.teacher == null ? null : Cast.ALL.get(s.step.teacher);
        return new QuestProgressAccess.JournalQuest("morningbell", "Morningbell", detail, false, true, step,
                teacher == null ? null : teacher.name(), targetOf(s));
    }

    /** The Journal's Pets page should call for attention: the lesson asks to send the first pet out. */
    boolean guidePets(Player player) {
        Session s = of(player);
        return s != null && s.step == Step.EQUIP_PET;
    }

    /**
     * The Journal tile the current lesson wants (2026-11-29, Robb: at Hilde, Skills must really stand out in the
     * Journal): it wears the call ring and the teacher's own tip, not the harbour's.
     */
    QuestProgressAccess.JournalCall journalCall(Player player) {
        Session s = of(player);
        if (s == null || s.free) {
            return null;
        }
        return switch (s.step) {
            // Oda's step (Robb 2026-12-05: no arrow over the hotbar, "wir haben doch bereits ne journal highlight"):
            // the book itself wears its call look; the name is no tile, so nothing inside the book is ringed
            case OPEN_JOURNAL -> new QuestProgressAccess.JournalCall("JOURNAL", Txt.t(player,
                    "Oda: this is your Journal. Everything you learn is written here.",
                    "Oda: Das ist dein Journal. Alles, was du lernst, steht hier."));
            case CRAFT_PICKAXE -> new QuestProgressAccess.JournalCall("RECIPES", Txt.t(player,
                    "Burr: the Recipe Book knows the pickaxe. Click it there and it is built from your pockets.",
                    "Burr: Das Rezeptbuch kennt die Spitzhacke. Klick sie dort an, und sie wird aus deinen Taschen gebaut."),
                    "simple_pickaxe");
            case CRAFT_MINING_PICK -> new QuestProgressAccess.JournalCall("RECIPES", Txt.t(player,
                    "Grett: the Mining Pickaxe is in the Recipe Book. Eight coal and your pickaxe, one click.",
                    "Grett: Die Bergbau-Spitzhacke steht im Rezeptbuch. Acht Kohle und deine Spitzhacke, ein Klick."),
                    "mining_pickaxe");
            case CRAFT_MINING_CHEST -> new QuestProgressAccess.JournalCall("RECIPES", Txt.t(player,
                    "Grett: the Mining Chestplate is in the Recipe Book. Eight copper, one click.",
                    "Grett: Die Bergbau-Brustplatte steht im Rezeptbuch. Acht Kupfer, ein Klick."),
                    "mining_chestplate");
            case CRAFT_ARMOR -> new QuestProgressAccess.JournalCall("RECIPES", Txt.t(player,
                    "Ansel: the Recipe Book shows all four pieces. Click one and it is built from your stone.",
                    "Ansel: Das Rezeptbuch zeigt alle vier Teile. Klick eins an, und es wird aus deinem Stein gebaut."),
                    missingArmour(s));
            case CRAFT_BOOSTER -> new QuestProgressAccess.JournalCall("RECIPES", Txt.t(player,
                    "Ansel: the Oak Booster is in the Recipe Book too. Nine oak logs, one click.",
                    "Ansel: Der Oak Booster steht auch im Rezeptbuch. Neun Eichenstämme, ein Klick."),
                    FIRST_BOOSTER);
            case CRAFT_SPHERE -> new QuestProgressAccess.JournalCall("RECIPES", Txt.t(player,
                    "Wren: the Recipe Book knows the Catch Sphere. Coal and planks, one click.",
                    "Wren: Das Rezeptbuch kennt die Catch Sphere. Kohle und Bretter, ein Klick."),
                    "catch_sphere_common");
            case TALENT -> new QuestProgressAccess.JournalCall("SKILLS", Txt.t(player,
                    "Hilde: open Skills, click Combat and learn the glowing node on the left.",
                    "Hilde: Öffne Skills, klick Combat an und lerne den leuchtenden Knoten links."), "COMBAT");
            case BAKE_BISCUIT -> new QuestProgressAccess.JournalCall("RECIPES", Txt.t(player,
                    "Hob: the Pet Biscuit is in the Recipe Book, under AetherMobs. Follow the gold ring: the shelf, the arrow to the next page, the biscuit, then Insta Craft.",
                    "Hob: Der Pet Biscuit steht im Rezeptbuch, unter AetherMobs. Folge dem goldenen Ring: das Regal, der Pfeil zur nächsten Seite, der Biscuit, dann Insta Craft."),
                    biscuitRecipe());
            case FEED_PET -> hasTreat(player) ? null : new QuestProgressAccess.JournalCall("RECIPES", Txt.t(player,
                    "Hob: the Pet Biscuit is in the Recipe Book, under AetherMobs. Four ears of wheat, one click.",
                    "Hob: Der Pet Biscuit steht im Rezeptbuch, unter AetherMobs. Vier Ähren Weizen, ein Klick."),
                    biscuitRecipe());
            case EQUIP_PET -> new QuestProgressAccess.JournalCall("PETS", Txt.t(player,
                    "Wren: open Pets, click your rabbit, then Equip Pet.",
                    "Wren: Öffne Pets, klick dein Kaninchen an, dann Equip Pet."));
            case OPEN_LEX -> new QuestProgressAccess.JournalCall("PETS", Txt.t(player,
                    "Wren: open Pets, then the Aetherlex in the bottom row. Your rabbit is its first entry.",
                    "Wren: Öffne Pets, dann das Aetherlex in der untersten Reihe. Dein Kaninchen ist der erste Eintrag."),
                    "aetherlex");
            default -> null;
        };
    }

    /** The armour pieces still to be made, as recipe ids for the Recipe Book's call ring ("a,b"). */
    private static String missingArmour(Session s) {
        java.util.StringJoiner out = new java.util.StringJoiner(",");
        for (int i = 0; i < ARMOUR.length; i++) {
            if ((s.a & (1 << i)) == 0) {
                out.add(ARMOUR[i]);
            }
        }
        return out.length() == 0 ? null : out.toString();
    }

    // ------------------------------------------------------------------ where a step points

    private Location targetOf(Session s) {
        Step step = s.step;
        if (step == Step.TRY_IRON && s.a > 0) {
            return isle.cast().spot(Cast.GRETT);
        }
        if (step == Step.MINE_COPPER) {
            return copperSpot();
        }
        if (step == Step.CATCH_PET && s.lessonPet != null) {
            PetAccess pets = AetherServices.pets();
            Location at = pets == null ? null : pets.wildLocation(s.lessonPet);
            if (at != null) {
                return at;
            }
        }
        if (step.talk() && step.teacher != null) {
            Location at = isle.cast().spot(step.teacher);
            if (at != null) {
                return at;
            }
        }
        return step.mark == null ? null : isle.marks().at(isle.world(), step.mark);
    }

    /**
     * Where a player is put for this step (a rescue from the sea, a staff jump): the step's own spot, except in the
     * ring, where that spot is the golem's. There it is the ring's edge on the gate side, looking at the middle.
     */
    private Location standSpot(Session s) {
        Location target = targetOf(s);
        if (target == null || !s.step.drill()) {
            return target;
        }
        Location gate = isle.marks().at(isle.world(), "yard_gate");
        double dx = gate == null ? -1.0 : gate.getX() - target.getX();
        double dz = gate == null ? 0.0 : gate.getZ() - target.getZ();
        double len = Math.max(0.001, Math.hypot(dx, dz));
        double out = Math.max(3.0, isle.marks().radius("drill_center", 5.6) - 1.4);
        Location spot = target.clone().add(dx / len * out, 0.0, dz / len * out);
        spot.setYaw(Guide.yaw(spot, target));
        return spot;
    }

    /**
     * In the ring and on the Flat the pet sits the fight out: it would stand between the player and the golem, and
     * its name hangs right in the view (seen on the test client, 2026-12-01). It comes back when the fighting is over.
     */
    private void benchPet(Player p, boolean away) {
        PetAccess pets = AetherServices.pets();
        if (pets == null) {
            return;
        }
        Session s = of(p);
        if (s == null || s.petBenched == away) {
            return;
        }
        s.petBenched = away;
        try {
            pets.hideEquipped(p, away);
        } catch (RuntimeException ignored) {
            // a pet plugin without that call: the pet simply stays
        }
    }

    /** What the bar says: eight words at most, a verb first. */
    String objective(Player p, Session s) {
        return switch (s.step) {
            case ARRIVE -> Txt.t(p, "Look around", "Sieh dich um");
            case RING_BELL -> Txt.t(p, "Ring the bell §7(right-click it)", "Läute die Glocke §7(Rechtsklick drauf)");
            case TALK_ODA -> Txt.t(p, "Talk to §eOda", "Sprich mit §eOda");
            case OPEN_JOURNAL -> Txt.t(p, "Open your §eJournal §7(right-click the book)", "Öffne dein §eJournal §7(Rechtsklick aufs Buch)");
            case TALK_BURR -> Txt.t(p, "Follow the arrows down to §6Burr", "Folge den Pfeilen hinab zu §6Burr");
            case FELL_TREE -> Txt.t(p, "Fell an oak with the axe §7", "Fälle eine Eiche mit der Axt §7")
                    + Math.min(s.a, LOGS_GOAL) + "§8/§7" + LOGS_GOAL;
            case TRADE_BURR -> Txt.t(p, "Bring §6Burr §fthe wood", "Bring §6Burr §fdas Holz");
            case CRAFT_PICKAXE -> Txt.t(p, "Craft a §ePickaxe §fat the workbench", "Bau an der Werkbank eine §eSpitzhacke");
            case TALK_GRETT -> Txt.t(p, "Take the path to §7Grett's §fquarry", "Nimm den Weg zu §7Gretts §fSteinbruch");
            case MINE -> Txt.t(p, "Mine stone §7", "Brich Stein §7") + Math.min(s.a, STONE_GOAL) + "§8/§7" + STONE_GOAL
                    + Txt.t(p, " §fand coal §7", " §fund Kohle §7") + Math.min(s.b, COAL_GOAL) + "§8/§7" + COAL_GOAL;
            case TRY_IRON -> s.a > 0
                    ? Txt.t(p, "Talk to §7Grett", "Sprich mit §7Grett")
                    : Txt.t(p, "Try the iron vein", "Versuch dich an der Eisenader");
            case CRAFT_MINING_PICK -> Txt.t(p, "Journal: craft a §eMining Pickaxe §7(8 coal)", "Journal: Bau eine §eBergbau-Spitzhacke §7(8 Kohle)");
            case MINE_COPPER -> Txt.t(p, "Mine copper under the crane §7", "Bau Kupfer unterm Kran ab §7")
                    + Math.min(s.a, COPPER_GOAL) + "§8/§7" + COPPER_GOAL;
            case CRAFT_MINING_CHEST -> Txt.t(p, "Journal: craft a §eMining Chestplate §7(8 copper)", "Journal: Bau eine §eBergbau-Brustplatte §7(8 Kupfer)");
            case BREAK_IRON -> wearsMiningChest(p)
                    ? Txt.t(p, "Now break the iron", "Jetzt brich das Eisen")
                    : Txt.t(p, "Put the §eMining Chestplate §fon §7(E)", "Zieh die §eBergbau-Brustplatte §fan §7(E)");
            case TALK_ANSEL -> Txt.t(p, "Carry the stone to §cAnsel's §fforge", "Bring den Stein zu §cAnsels §fSchmiede");
            case CRAFT_ARMOR -> Txt.t(p, "Craft the stone armour §7", "Bau die Steinrüstung §7")
                    + Integer.bitCount(s.a) + "§8/§74";
            case WEAR_ARMOR -> Txt.t(p, "Put the armour on", "Zieh die Rüstung an");
            case TALK_ANSEL_AGAIN -> Txt.t(p, "Talk to §cAnsel", "Sprich mit §cAnsel");
            case CRAFT_BOOSTER -> Txt.t(p, "Craft an §eOak Booster §7(nine oak logs)", "Bau einen §eOak Booster §7(neun Eichenstämme)");
            case SOCKET -> Txt.t(p, "Set the booster into your sword §7(anvil)", "Setz den Booster in dein Schwert §7(Amboss)");
            case TALK_HOB -> Txt.t(p, "Take the lane west to §2Hob §fon the Downs", "Nimm den Weg nach Westen zu §2Hob §fauf den Downs");
            case HARVEST -> Txt.t(p, "Cut ripe wheat with the hoe §7", "Schneide reifen Weizen mit der Hacke §7")
                    + Math.min(s.a, WHEAT_GOAL) + "§8/§7" + WHEAT_GOAL;
            case TRADE_HOB -> Txt.t(p, "Bring §2Hob §fthe wheat", "Bring §2Hob §fden Weizen");
            case BAKE_BISCUIT -> Txt.t(p, "Bake a §ePet Biscuit §7(Journal, Recipe Book)", "Back einen §ePet Biscuit §7(Journal, Rezeptbuch)");
            case TALK_WREN -> Txt.t(p, "Find §dWren §fat her fold above the village", "Geh zu §dWren §fan ihrem Pferch über dem Dorf");
            case CRAFT_SPHERE -> Txt.t(p, "Craft a §eCatch Sphere §fat Wren's workbench", "Bau an Wrens Werkbank eine §eCatch Sphere");
            case CATCH_PET -> Txt.t(p, "Throw the sphere at the rabbit §7(right-click)", "Wirf die Sphere auf das Kaninchen §7(Rechtsklick)");
            case EQUIP_PET -> Txt.t(p, "Journal, then §ePets§f: send your rabbit out", "Journal, dann §ePets§f: Schick dein Kaninchen raus");
            case FEED_PET -> hasTreat(p)
                    ? Txt.t(p, "Feed it the §ePet Biscuit §7(right-click)", "Gib ihm den §ePet Biscuit §7(Rechtsklick)")
                    : Txt.t(p, "Bake a §ePet Biscuit §7(4 wheat, Recipe Book)", "Back einen §ePet Biscuit §7(4 Weizen, Rezeptbuch)");
            case OPEN_LEX -> Txt.t(p, "Journal, then §ePets§f: open the §eAetherlex", "Journal, dann §ePets§f: Öffne das §eAetherlex");
            case TALK_HILDE -> Txt.t(p, "Climb to §aHilde §fat the Old Watch", "Steig zu §aHilde §fan der Alten Wacht");
            case TALENT -> Txt.t(p, "Journal, §eSkills§f, Combat: learn a node", "Journal, §eSkills§f, Combat: Lerne einen Knoten");
            case DRILL_FINISHER -> !armed(p) ? swordInHand(p)
                    : Txt.t(p, "Hit the dummy: three §efull swings §fin a row", "Triff die Puppe: drei §evolle Schläge §fhintereinander");
            case DRILL_PARRY -> !armed(p) ? swordInHand(p)
                    : Txt.t(p, "Parry the §eyellow §fjab: press §e{swap} §7", "Pariere den §egelben §fStoß: drück §e{swap} §7")
                    + Math.min(s.a, PARRY_GOAL) + "§8/§7" + PARRY_GOAL;
            case DRILL_ROLL -> !armed(p) ? swordInHand(p)
                    : Txt.t(p, "Roll through the §cred §fslam: §e{sneak} + {jump} §7", "Rolle durch den §croten §fHieb: §e{sneak} + {jump} §7")
                    + Math.min(s.a, ROLL_GOAL) + "§8/§7" + ROLL_GOAL;
            case DRILL_DASH -> !armed(p) ? swordInHand(p)
                    : Txt.t(p, "Dash: sprint §7({sprint})§f, then tap §e{sneak}", "Dash: sprinte §7({sprint})§f, dann tipp §e{sneak}");
            case FIGHT_RESTLESS -> Txt.t(p, "Old graveyard: put the restless dead to rest §7", "Alter Friedhof: Bring die Ruhelosen zur Ruhe §7")
                    + Math.min(s.a, Graveyard.GOAL) + "§8/§7" + Graveyard.GOAL;
            case GO_FLAT -> Txt.t(p, "Go down to the Flat", "Geh hinunter aufs Watt");
            case BOSS -> Txt.t(p, "Get the harbour bell back", "Hol die Hafenglocke zurück");
            case TALK_WIM -> Txt.t(p, "Board the ferry: talk to §3Captain Wim", "An Bord: Sprich mit §3Kapitän Wim");
            case DEPART -> Txt.t(p, "Set sail", "Leinen los");
            case DONE -> "";
        };
    }

    /** 0..1 for steps that count, negative for steps that are about getting somewhere. */
    private float progress(Session s) {
        return switch (s.step) {
            case FELL_TREE -> Math.min(1f, s.a / (float) LOGS_GOAL);
            case MINE -> Math.min(1f, (Math.min(s.a, STONE_GOAL) + Math.min(s.b, COAL_GOAL)) / (float) (STONE_GOAL + COAL_GOAL));
            case MINE_COPPER -> Math.min(1f, s.a / (float) COPPER_GOAL);
            case CRAFT_ARMOR -> Integer.bitCount(s.a) / 4f;
            case HARVEST -> Math.min(1f, s.a / (float) WHEAT_GOAL);
            case DRILL_FINISHER -> 0.05f;
            case DRILL_PARRY -> 0.25f + 0.1f * Math.min(s.a, PARRY_GOAL);
            case DRILL_ROLL -> 0.5f + 0.1f * Math.min(s.a, ROLL_GOAL);
            case DRILL_DASH -> 0.8f;
            case FIGHT_RESTLESS -> Math.min(1f, s.a / (float) Graveyard.GOAL);
            default -> -1f;
        };
    }

    // ------------------------------------------------------------------ heartbeat (every 10 ticks)

    void heartbeat() {
        long tick = now();
        for (Player player : isle.world().getPlayers()) {
            Session s = of(player);
            if (s == null) {
                continue;
            }
            GameMode mode = player.getGameMode();
            if (s.scene) {
                // a scene with nothing behind it gives the player back (see Scenes.watch)
                isle.scenes().watch(player, s);
            }
            if (s.scene) {
                continue;
            }
            if (s.free) {
                if (mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR) {
                    isle.rules().patrol(player, s);
                    if (tick % 60L < 10L) {
                        hangBell(player);
                    }
                    visitWatch(player, s);
                }
                continue;
            }
            if (s.step == Step.DONE) {
                continue;
            }
            if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
                Guide.hide(player, s);
                continue;
            }
            isle.rules().patrol(player, s);
            if (s.step.ordinal() >= Step.TALK_WIM.ordinal() && tick % 60L < 10L) {
                hangBell(player);
            }
            watch(player, s, tick);
            if (s.scene || s.step == Step.DONE) {
                continue;
            }
            Location target = targetOf(s);
            Location aim = Guide.lead(plugin, player, s, isle.marks(), target, tick);
            Guide.bar(player, s, s.step.icon, objective(player, s), progress(s), target, aim);
            if (target != null) {
                // over a person's head, over the golem's, just over a small animal, just over a block
                double lift = s.step.talk() || (s.step == Step.TRY_IRON && s.a > 0) ? 2.35
                        : s.step.drill() && s.step != Step.DRILL_DASH ? 3.25
                        : s.step == Step.CATCH_PET ? 0.9
                        // the bell's arrow clears its little roof (the bell hangs at eye height under it)
                        : s.step == Step.RING_BELL ? 1.8 : 1.3;
                Guide.glow(plugin, player, target, lift, tick);
            } else {
                SkyArrow.clear(player);
            }
            Outline.show(plugin, player, outlined(s, target));
            // no instruction bar under the crosshair while a drill runs (Robb 2026-12-05: "wieso hat man hier so nen
            // mega balken im screen? Wir haben doch bereits den mc vanilla cooldown. unseren eigenen auch noch"):
            // the mark over the dummy names the keys on its "now" beat, the objective on top says the rest
            if (s.step.drill() || s.step == Step.FIGHT_RESTLESS) {
                swingRing(player);
            }
            hint(player, s, tick);
        }
    }

    /** Things a step notices by looking, not by being told. */
    private void watch(Player p, Session s, long tick) {
        switch (s.step) {
            case RING_BELL -> strayedFromBell(p, s, tick);
            case TALK_GRETT -> {
                Location overlook = isle.marks().at(isle.world(), "overlook");
                if (overlook != null && !s.seen.contains("overlook") && near(p, overlook, 4.5)) {
                    s.seen.add("overlook");
                    s.progress(tick);
                    p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 0.7f, 1.2f);
                    // a small card at the top: the view is the reward here, nothing may stand in front of it
                    Guide.note(p, Txt.t(p, "The Overlook", "Der Ausblick"),
                            List.of(Txt.t(p, "§7All of Morningbell: the forge with its wheel, the village, the harbour.",
                                            "§7Ganz Morningbell: die Schmiede mit dem Rad, das Dorf, der Hafen."),
                                    Txt.t(p, "§7The sail with the red bell is §fyour ferry§7.",
                                            "§7Das Segel mit der roten Glocke ist §fdeine Fähre§7.")),
                            Txt.t(p, "The stair beside you leads down to the quarry", "Die Treppe neben dir führt hinab zum Steinbruch"));
                }
            }
            case WEAR_ARMOR -> {
                if (armourWorn(p) >= 4) {
                    react(p, Cast.ANSEL, Txt.t(p, "Fits like it was made for you. It was. Come here, one more thing.",
                            "Sitzt wie für dich gemacht. Ist sie ja auch. Komm her, eins noch."));
                    taskDone(p, s, Step.TALK_ANSEL_AGAIN);
                }
            }
            case CRAFT_BOOSTER -> {
                if (hasBooster(p)) {
                    // the booster is in the pocket whatever the workbench reported
                    boosterMade(p, s);
                }
            }
            case MINE -> pockets(p, s);
            case MINE_COPPER -> pockets(p, s);
            case BAKE_BISCUIT -> {
                if (hasTreat(p)) {
                    biscuitBaked(p, s);
                }
            }
            case HARVEST -> {
                pockets(p, s);
                if (s.step != Step.HARVEST) {
                    return;
                }
                Location field = isle.marks().at(isle.world(), "wheat_field");
                if (field != null && near(p, field, 24.0) && !holdsHoe(p) && tick - s.lastCall > 20L * 12L) {
                    s.lastCall = tick;
                    Txt.actionBar(p, Txt.t(p, "§7Take §fHob's hoe §7in your hand, then swing at the tall golden wheat",
                            "§7Nimm §fHobs Hacke §7in die Hand, dann schlag auf den hohen goldenen Weizen"));
                }
            }
            case CRAFT_SPHERE -> {
                if (hasSphere(p)) {
                    // the sphere is in the pocket whatever the workbench reported
                    sphereMade(p, s);
                }
            }
            case CATCH_PET -> watchCatch(p, s, tick);
            case EQUIP_PET -> {
                PetAccess pets = AetherServices.pets();
                if (pets != null && pets.hasEquipped(p)) {
                    petOut(p, s);
                }
            }
            case FEED_PET -> {
                PetAccess pets = AetherServices.pets();
                if (pets != null && !pets.hasEquipped(p) && tick - s.lastCall > 20L * 15L) {
                    s.lastCall = tick;
                    Txt.actionBar(p, Txt.t(p, "§7Your rabbit has to be out: §fJournal§7, then §fPets",
                            "§7Dein Kaninchen muss draußen sein: §fJournal§7, dann §fPets"));
                }
            }
            case DRILL_PARRY, DRILL_ROLL, DRILL_FINISHER, DRILL_DASH -> {
                Location ring = isle.marks().at(isle.world(), "drill_center");
                if (ring != null && near(p, ring, 16.0) && !hasGolem(p) && tick - s.lastCall > 60L) {
                    s.lastCall = tick;
                    if (!golem(p, s.step)) {
                        Txt.actionBar(p, Txt.t(p, "§7Step into the ring: the dummy needs open ground",
                                "§7Tritt in den Ring: Die Puppe braucht freien Boden"));
                    }
                }
            }
            case FIGHT_RESTLESS -> isle.graveyard().tend(p, s.a, tick);
            case GO_FLAT -> {
                Location arena = isle.marks().at(isle.world(), "arena");
                if (arena != null && near(p, arena, isle.marks().radius("arena", 13.0) + 1.0)) {
                    taskDone(p, s, Step.BOSS);
                }
            }
            default -> {
            }
        }
    }

    /**
     * The first step of all is the one nobody may miss. Whoever walks off the hill before ringing is called back
     * (the arrows on the ground already lead there); whoever keeps going is brought back to the Landing. After
     * the bell the whole island is theirs to wander.
     */
    private void strayedFromBell(Player p, Session s, long tick) {
        Location bell = isle.marks().at(isle.world(), "bell");
        if (bell == null || bell.getWorld() != p.getWorld()) {
            return;
        }
        Location at = p.getLocation();
        double away = Math.hypot(at.getX() - bell.getX(), at.getZ() - bell.getZ());
        if (away > 46.0) {
            Location landing = isle.marks().at(isle.world(), "arrival");
            if (landing != null) {
                landing.setYaw(Guide.yaw(landing, bell));
                landing.setPitch(-6f);
                p.teleport(landing);
                p.setFallDistance(0f);
            }
            s.lastCall = tick;
            react(p, Cast.TOLLY, Txt.t(p, "Easy, {player}! Nobody leaves the hill before the bell. Island custom. Ring it, and off you go.",
                    "Langsam, {player}! Vor der Glocke verlässt niemand den Hügel. Inselbrauch. Läute sie, dann geht's los."));
            return;
        }
        if (away > 13.0 && tick - s.lastCall > 20L * 9L) {
            s.lastCall = tick;
            if (s.seen.add("called-back")) {
                // said once; after that the action bar below and the arrows do the calling
                react(p, Cast.TOLLY, Txt.t(p, "{player}! Not that way yet. The bell first: back up here!",
                        "{player}! Da lang noch nicht. Erst die Glocke: zurück hier hoch!"));
            }
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.6f, 1.2f);
            Txt.actionBar(p, Txt.t(p, "§eRing the bell first §7· follow the arrows back", "§eErst die Glocke läuten §7· folg den Pfeilen zurück"));
        }
    }

    /**
     * The step said once more when the player seems stuck: after {@code isle.hint-after} seconds without progress,
     * and a second (last) time three minutes later. Close to the teacher it is said over their head, otherwise in
     * the chat. Never more: the bar at the top and the arrows keep pointing (Robb, 2026-12-01: Captain Wim's pier
     * line came every 45 s, also after the boss).
     */
    private void hint(Player p, Session s, long tick) {
        if (s.hints >= 2) {
            return;
        }
        long wait = 20L * Math.max(15, plugin.getConfig().getInt("isle.hint-after", 45));
        if (s.hints == 1) {
            wait = Math.max(wait, 20L * 180L);
        }
        if (tick - s.lastProgress < wait || tick - s.lastHint < wait) {
            return;
        }
        s.lastHint = tick;
        String line = hintLine(p, s);
        if (line == null) {
            return;
        }
        s.hints++;
        String teacher = s.step.teacher == null ? Cast.TOLLY : s.step.teacher;
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.5f, 1.4f);
        if (bark(p, teacher, Txt.plainKeys(p, line))) {
            return;
        }
        Cast.Member who = Cast.ALL.get(teacher);
        String name = who == null ? "§bTolly" : who.color() + who.name();
        Spoken.line(p, Txt.keys(p, Txt.legacy(name + "§8: §f" + line)));
    }

    /** The step said once more, by the person who owns it, in plain words. */
    private String hintLine(Player p, Session s) {
        return switch (s.step) {
            case RING_BELL -> Txt.t(p, "The bell hangs right there, {player}. Right-click it.",
                    "Die Glocke hängt gleich da, {player}. Rechtsklick drauf.");
            case TALK_ODA -> Txt.t(p, "I'm by the bell tower. Come and talk to me (right-click).",
                    "Ich stehe am Glockenturm. Komm und sprich mich an (Rechtsklick).");
            case OPEN_JOURNAL -> Txt.t(p, "The book in your last slot: take it in your hand and right-click.",
                    "Das Buch in deinem letzten Platz: Nimm es in die Hand und mach Rechtsklick.");
            case TALK_BURR -> Txt.t(p, "Down the stone steps. The arrows on the ground lead you to me.",
                    "Die Steintreppe hinunter. Die Pfeile am Boden führen dich zu mir.");
            case FELL_TREE -> Txt.t(p, "Axe in your hand, then hit a trunk until it falls. The gold spot is a double hit.",
                    "Axt in die Hand, dann auf einen Stamm schlagen, bis er fällt. Die goldene Stelle zählt doppelt.");
            case TRADE_BURR -> Txt.t(p, "Bring me the wood. Just talk to me.", "Bring mir das Holz. Sprich mich einfach an.");
            case CRAFT_PICKAXE -> Txt.t(p, "Right-click my workbench. Three coal in the top row, two sticks below the middle one.",
                    "Rechtsklick auf meine Werkbank. Drei Kohle in die obere Reihe, zwei Stöcke unter die mittlere.");
            case TALK_GRETT -> Txt.t(p, "Over the bridge by the waterfall, then down the stone stair. The arrows know the way.",
                    "Über die Brücke am Wasserfall, dann die Steintreppe hinab. Die Pfeile kennen den Weg.");
            case MINE -> Txt.t(p, "Pickaxe in hand. Grey stone anywhere in the pit, coal has black spots (north wall).",
                    "Spitzhacke in die Hand. Grauer Stein überall in der Grube, Kohle hat schwarze Flecken (Nordwand).");
            case TRY_IRON -> s.a > 1
                    ? Txt.t(p, "Come over here, I'll tell you how that worked.", "Komm her, ich sag dir, warum das geklappt hat.")
                    : s.a > 0
                    ? Txt.t(p, "Come over here, I'll tell you why it didn't break.", "Komm her, ich sag dir, warum es nicht gebrochen ist.")
                    : Txt.t(p, "The brown-spotted stone on the west wall. Just hit it once.",
                    "Der Stein mit den braunen Flecken an der Westwand. Schlag einfach einmal drauf.");
            case CRAFT_MINING_PICK -> Txt.t(p, "Journal, then the Crafting Table or the Recipe Book. Eight coal round your pickaxe.",
                    "Journal, dann die Werkbank oder das Rezeptbuch. Acht Kohle um deine Spitzhacke.");
            case MINE_COPPER -> Txt.t(p, "The orange-green stone on the north wall, right under the crane. Your Mining Pickaxe takes it.",
                    "Der orange-grüne Stein an der Nordwand, direkt unterm Kran. Deine Bergbau-Spitzhacke schafft ihn.");
            case CRAFT_MINING_CHEST -> Txt.t(p, "Journal again: the Mining Chestplate, eight copper. The Recipe Book builds it.",
                    "Noch mal das Journal: die Bergbau-Brustplatte, acht Kupfer. Das Rezeptbuch baut sie.");
            case BREAK_IRON -> wearsMiningChest(p)
                    ? Txt.t(p, "Chestplate on, Mining Pickaxe in hand. Now the iron on the west wall.",
                    "Brustplatte an, Bergbau-Spitzhacke in der Hand. Jetzt das Eisen an der Westwand.")
                    : Txt.t(p, "Put the chestplate on first (E). Fourteen and ten make twenty-four.",
                    "Zieh erst die Brustplatte an (E). Vierzehn und zehn macht vierundzwanzig.");
            case TALK_ANSEL -> Txt.t(p, "The house with the big water wheel. You can see it from the quarry.",
                    "Das Haus mit dem großen Wasserrad. Du siehst es vom Steinbruch aus.");
            case CRAFT_ARMOR -> Txt.t(p, "My workbench, right-click. Not sure about a shape? Journal, Recipe Book.",
                    "Meine Werkbank, Rechtsklick. Bei einer Form unsicher? Journal, Rezeptbuch.");
            case WEAR_ARMOR -> Txt.t(p, "Open your inventory (E) and put all four pieces on.",
                    "Öffne dein Inventar (E) und zieh alle vier Teile an.");
            case TALK_ANSEL_AGAIN -> Txt.t(p, "Come here, I have a blade for you.", "Komm her, ich hab eine Klinge für dich.");
            case CRAFT_BOOSTER -> Txt.t(p, "My workbench, right-click. Oak logs into all nine fields. Or the Recipe Book in your Journal.",
                    "Meine Werkbank, Rechtsklick. Eichenstämme in alle neun Felder. Oder das Rezeptbuch in deinem Journal.");
            case SOCKET -> Txt.t(p, "Right-click the anvil. Your sword on the seal, the booster into a slot below it.",
                    "Rechtsklick auf den Amboss. Dein Schwert aufs Siegel, den Booster in einen Platz darunter.");
            case TALK_HOB -> Txt.t(p, "Through the village and out the west lane, over the little bridge. I'm at the wheat field.",
                    "Durchs Dorf und den Weg nach Westen raus, über die kleine Brücke. Ich stehe am Weizenfeld.");
            case HARVEST -> Txt.t(p, "Hoe in your hand, then swing at the tall golden wheat. It grows back while you watch.",
                    "Hacke in die Hand, dann auf den hohen goldenen Weizen schlagen. Er wächst nach, während du zusiehst.");
            case TRADE_HOB -> Txt.t(p, "Bring the ears over here. Just talk to me.", "Bring die Ähren rüber. Sprich mich einfach an.");
            case BAKE_BISCUIT -> Txt.t(p, "Journal (right-click the book), Recipe Book, the AetherMobs shelf. The gold ring shows the way, also the arrow to the next page. Then Insta Craft.",
                    "Journal (Rechtsklick aufs Buch), Rezeptbuch, das Regal AetherMobs. Der goldene Ring zeigt den Weg, auch den Pfeil zur nächsten Seite. Dann Insta Craft.");
            case TALK_WREN -> Txt.t(p, "I'm at the sheep fold on the hillside above the village, under the old tower. Back along the lane and through the village: the arrows know the way.",
                    "Ich bin am Schafpferch auf dem Hang über dem Dorf, unter dem alten Turm. Den Weg zurück und durchs Dorf: Die Pfeile kennen ihn.");
            case CRAFT_SPHERE -> Txt.t(p, "My workbench, right beside me. Coal in the four corners, planks on the four sides, the middle stays empty.",
                    "Meine Werkbank, gleich neben mir. Kohle in die vier Ecken, Bretter an die vier Seiten, die Mitte bleibt leer.");
            case CATCH_PET -> Txt.t(p, "Sphere in your hand, look at the rabbit, right-click. When the bar under your crosshair says Now, click once more.",
                    "Sphere in die Hand, schau das Kaninchen an, Rechtsklick. Wenn die Leiste unter deinem Fadenkreuz Now sagt, klick noch einmal.");
            case EQUIP_PET -> Txt.t(p, "Journal (right-click the book), then Pets. Click your rabbit, then Equip Pet.",
                    "Journal (Rechtsklick aufs Buch), dann Pets. Klick dein Kaninchen an, dann Equip Pet.");
            case FEED_PET -> hasTreat(p)
                    ? Txt.t(p, "The Pet Biscuit: take it in your hand and right-click.",
                    "Der Pet Biscuit: Nimm ihn in die Hand und mach Rechtsklick.")
                    : Txt.t(p, "Hob's four ears, in a square: Journal, Recipe Book, AetherMobs. One click bakes the Pet Biscuit.",
                    "Hobs vier Ähren, im Quadrat: Journal, Rezeptbuch, AetherMobs. Ein Klick backt den Pet Biscuit.");
            case OPEN_LEX -> Txt.t(p, "Journal (right-click the book), then Pets. The Aetherlex is in the bottom row.",
                    "Journal (Rechtsklick aufs Buch), dann Pets. Das Aetherlex ist in der untersten Reihe.");
            case TALK_HILDE -> Txt.t(p, "The broken tower right above Wren's fold. Back down to the trail, then up the hill.",
                    "Der zerbrochene Turm gleich über Wrens Pferch. Zurück hinunter auf den Weg, dann den Hügel hinauf.");
            case TALENT -> Txt.t(p, "Journal (right-click the book), then Character › Skills, then Combat. The node on the far left glows: click it, the point is spent.",
                    "Journal (Rechtsklick aufs Buch), dann Charakter › Skills, dann Combat. Ganz links leuchtet ein Knoten: Klick ihn an, dann ist der Punkt ausgegeben.");
            case DRILL_FINISHER -> Txt.t(p, "Sword in your hand, not the pickaxe. Don't hammer the button: hit, wait until the ring around your crosshair has closed, hit again. Three times.",
                    "Schwert in die Hand, nicht die Spitzhacke. Nicht auf die Taste hämmern: Schlag, warte, bis sich der Ring um dein Fadenkreuz geschlossen hat, schlag wieder. Dreimal.");
            case DRILL_PARRY -> Txt.t(p, "Sword in your hand: parry, roll and dash only work with a weapon. Stand close to the dummy. Yellow means get ready. When the mark turns green and says NOW, press {swap}.",
                    "Schwert in die Hand: Parade, Rolle und Dash gehen nur mit einer Waffe. Stell dich nah an die Puppe. Gelb heißt: mach dich bereit. Wird das Zeichen grün und sagt JETZT, drück {swap}.");
            case DRILL_ROLL -> Txt.t(p, "Sword in your hand, close to the dummy. Red means get ready, don't roll yet. When the mark turns green and says NOW, hold {sneak} and press {jump}.",
                    "Schwert in die Hand, nah an die Puppe. Rot heißt: mach dich bereit, noch nicht rollen. Wird das Zeichen grün und sagt JETZT, {sneak} halten und {jump} drücken.");
            case DRILL_DASH -> Txt.t(p, "Sword in your hand. Run with {sprint} held, then tap {sneak} once. Your stamina (the gold bar top left) must not be empty.",
                    "Schwert in die Hand. Lauf mit gehaltenem {sprint}, dann tipp einmal {sneak}. Deine Ausdauer (die goldene Leiste oben links) darf nicht leer sein.");
            case FIGHT_RESTLESS -> Txt.t(p, "Out my yard gate, then right, down the lane to the lighthouse. The walled graveyard with the wooden gate lies right beside it.",
                    "Durchs Hoftor raus, dann rechts den Weg zum Leuchtturm hinab. Der ummauerte Friedhof mit dem Holztor liegt direkt daneben.");
            case GO_FLAT -> Txt.t(p, "Down the path behind the tower, to the sand by the sea.",
                    "Den Pfad hinter dem Turm hinab, zum Sand am Meer.");
            case TALK_WIM -> Txt.t(p, "The pier, where the ship with the red bell lies. I'm waiting by the gangway.",
                    "Der Steg, wo das Schiff mit der roten Glocke liegt. Ich warte an der Planke.");
            default -> null;
        };
    }

    // ------------------------------------------------------------------ step changes

    /**
     * The player did what the step asked (not by talking). An old conversation that still has pages open is put
     * away first: the next click on that person must start what they say now, not turn a page of what they said
     * before the task.
     */
    private void taskDone(Player p, Session s, Step next) {
        TalkAccess talk = AetherServices.talk();
        if (talk != null) {
            try {
                talk.end(p);
            } catch (RuntimeException ignored) {
                // no bubble was open
            }
        }
        enter(p, s, next);
    }

    private static boolean petStep(Step step) {
        return step.ordinal() >= Step.TALK_WREN.ordinal() && step.ordinal() <= Step.OPEN_LEX.ordinal();
    }

    /**
     * Every lesson step done pays Aetherion EXP, once (2026-12-05, Robb: "man sollte auch schon in mmo-t für die
     * einzelnen quests und abschnitte exp erhalten. man is aktuell bei ainsel, und hat praktisch gar nichts"). A
     * talk with a teacher closes a part of the island and pays more. The whole island comes to about nine levels.
     */
    private void stepExp(Player p, Session s, Step done) {
        if (s.seen.contains("walked-level") || !s.seen.add("exp-" + done.name())) {
            return;
        }
        // 40 / 20 until 2026-12-06: Robb's fourth run came out of a Morningbell speedrun at Level 14 and was Level 2
        // before Burr. At 20 / 10 the steps are 510 EXP of the island; with skill levels, first crafts and the first
        // pet a speedrun ends near Level 9, and 10 to 15 is for those who do everything here.
        int amount = done.name().startsWith("TALK_") ? 20 : 10;
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            if (items != null && items.getSkills() != null) {
                // the gain is told beside the EXP bar top left (StatusPanel.gained), no line of its own
                items.getSkills().addBonusXp(p, amount);
            }
        } catch (LinkageError | RuntimeException ignored) {
            // no skills here: nothing to pay into
        }
        saveFacts(p, s);
    }

    /** Moves the player on to {@code step}: counters fresh, the store knows, the bar follows on the next beat. */
    void enter(Player p, Session s, Step wanted) {
        Step step = wanted;
        if (petStep(step) && AetherServices.pets() == null) {
            // no pets on this server: Wren has nothing to teach, the way goes on to the Old Watch
            step = Step.TALK_HILDE;
        }
        if (step == Step.FIGHT_RESTLESS && !isle.graveyard().open()) {
            // an island without its graveyard: after the dummy the way goes straight down to the Flat
            step = Step.GO_FLAT;
        }
        Step before = s.step;
        if (before != step && !s.free && before != Step.DONE) {
            // one line per step and how long it took: where a newcomer's minutes go is read from the log
            plugin.getLogger().info("[Morningbell] " + p.getName() + ": " + before.name() + " "
                    + Math.max(0L, (now() - s.stepStarted) / 20L) + " s, next " + step.name());
            stepExp(p, s, before);
        }
        if (before == Step.CATCH_PET && step != Step.CATCH_PET) {
            dropLessonPet(s);
        }
        s.step = step;
        s.a = 0;
        s.b = 0;
        s.stepStarted = now();
        s.lastProgress = now();
        s.lastHint = now();
        s.hints = 0;
        s.lastCall = now();
        Location rescue = standSpot(s);
        if (rescue != null) {
            s.rescue = rescue;
        }
        benchPet(p, step.drill() || step == Step.FIGHT_RESTLESS || step == Step.BOSS);
        TutorialStore.Entry entry = plugin.store().get(p.getUniqueId());
        entry.step = step.name();
        entry.state = TutorialStore.State.IN_PROGRESS;
        remember(entry, s);
        plugin.store().save(p.getUniqueId(), entry);
        if (before != step) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, SoundCategory.PLAYERS, 0.45f, 1.6f);
        }
        switch (step) {
            case CRAFT_ARMOR -> s.a = armourOwned(p);
            case CATCH_PET -> spawnLessonPet(p, s);
            case DRILL_FINISHER, DRILL_PARRY, DRILL_ROLL, DRILL_DASH -> golem(p, step);
            case FIGHT_RESTLESS -> clearGolem(p);
            case GO_FLAT -> {
                if (before.drill() || before == Step.FIGHT_RESTLESS) {
                    clearGolem(p);
                }
            }
            case BOSS -> {
                // nothing may hang in front of the fight: a card that was never clicked away goes now
                try {
                    de.aetherion.quests.talk.HudCards.dismiss(p);
                } catch (LinkageError | RuntimeException ignored) {
                    // no cards on this server
                }
                isle.boss().begin(p, s);
            }
            case DEPART -> isle.scenes().depart(p, s);
            default -> {
            }
        }
    }

    /** Back on the isle in the middle of the lessons: nothing is replayed, missing tools are put back. */
    private void restore(Player p, Session s) {
        kit(p, s);
        Location rescue = standSpot(s);
        if (rescue != null) {
            s.rescue = rescue;
        }
        if (s.step == Step.CATCH_PET) {
            spawnLessonPet(p, s);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && of(p) == s) {
                Spoken.line(p, Txt.t(p, "§e✦ §fBack on Morningbell. §7The bar at the top shows where you stopped.",
                        "§e✦ §fZurück auf Morningbell. §7Die Leiste oben zeigt, wo du aufgehört hast."));
            }
        }, 40L);
    }

    /**
     * What a player at this step must hold, put back when it is missing (a visitor's pockets are emptied at the
     * door; staff may have jumped here). Whoever still has their things gets nothing twice.
     */
    private void kit(Player p, Session s) {
        Step step = s.step;
        if (step.ordinal() >= Step.FELL_TREE.ordinal()) {
            ensure(p, "simple_axe");
        }
        if (step == Step.TRADE_BURR) {
            topUp(p, Material.OAK_LOG, LOGS_GOAL);
        }
        if (step == Step.CRAFT_PICKAXE) {
            topUp(p, Material.STICK, 2);
            topUp(p, Material.COAL, 3);
        }
        if (step.ordinal() > Step.CRAFT_MINING_PICK.ordinal()) {
            // the Mining Pickaxe was made from the first one (it went into the recipe)
            ensure(p, "mining_pickaxe");
        } else if (step.ordinal() > Step.CRAFT_PICKAXE.ordinal()) {
            ensure(p, "simple_pickaxe");
        }
        if (step == Step.CRAFT_MINING_PICK) {
            topUp(p, Material.COAL, COAL_GOAL);
        }
        if (step == Step.CRAFT_MINING_CHEST) {
            topUp(p, Material.COPPER_INGOT, COPPER_GOAL);
        }
        if (step == Step.BREAK_IRON) {
            ensure(p, "mining_chestplate");
        }
        if (step == Step.TALK_ANSEL || step == Step.CRAFT_ARMOR) {
            topUp(p, Material.COBBLESTONE, cobbleStillNeeded(p));
        }
        if (step.ordinal() > Step.CRAFT_ARMOR.ordinal()) {
            wearStone(p, step.ordinal() > Step.WEAR_ARMOR.ordinal());
        }
        if (step.ordinal() > Step.TALK_ANSEL_AGAIN.ordinal()) {
            ensure(p, "simple_sword");
        }
        if (step == Step.CRAFT_BOOSTER && !hasBooster(p)) {
            topUp(p, Material.OAK_LOG, BOOSTER_LOGS);
        }
        if (step == Step.SOCKET && !hasBooster(p)) {
            giveFirstBooster(p);
        }
        if (step.ordinal() > Step.SOCKET.ordinal()) {
            giveBoosterQuietly(p, s);
        }
        if (step.ordinal() > Step.TALK_HOB.ordinal()) {
            ensure(p, "simple_hoe");
        }
        if (step == Step.TRADE_HOB) {
            topUp(p, Material.WHEAT, WHEAT_GOAL);
        }
        PetAccess pets = AetherServices.pets();
        if (pets != null) {
            if (step == Step.CRAFT_SPHERE && !hasSphere(p)) {
                topUp(p, Material.COAL, 4);
                topUp(p, Material.OAK_PLANKS, 4);
            }
            if (step == Step.CATCH_PET && pets.petCount(p) == 0 && !hasSphere(p)) {
                giveSphere(p);
            }
            if ((step == Step.EQUIP_PET || step == Step.FEED_PET || step == Step.OPEN_LEX) && pets.petCount(p) == 0) {
                // staff jumped here: the lesson needs a pet to send out
                try {
                    pets.giveDevPet(p, LESSON_PET);
                } catch (RuntimeException ex) {
                    plugin.getLogger().warning("Could not hand " + p.getName() + " a pet for the lesson: " + ex);
                }
            }
            if (step.ordinal() > Step.TRADE_HOB.ordinal() && step.ordinal() <= Step.FEED_PET.ordinal()) {
                biscuitMakings(p);
            }
        }
        if (step == Step.CRAFT_ARMOR) {
            s.a = armourOwned(p);
        }
        ProgressAccess progress = AetherServices.progress();
        if (progress != null) {
            boolean changed = false;
            if (step.ordinal() > Step.TRADE_BURR.ordinal()) {
                changed |= progress.unlockSilent(p, "WORKBENCH");
            }
            if (step.ordinal() > Step.TALK_ANSEL_AGAIN.ordinal()) {
                changed |= progress.unlockSilent(p, "ANVIL");
            }
            if (step.ordinal() > Step.TALK_WREN.ordinal() && pets != null) {
                changed |= progress.unlockSilent(p, "PETS");
            }
            if (step.ordinal() > Step.TALK_HILDE.ordinal()) {
                changed |= progress.unlockSilent(p, "SKILLS");
            }
            if (changed) {
                progress.refreshManager(p);
            }
        }
    }

    // ------------------------------------------------------------------ staff and visitors

    /** This player is on a visit: a replay with empty pockets, or a free visit with their own character. */
    public boolean visiting(Player p) {
        Session s = of(p);
        return s != null && (s.guest || s.free);
    }

    /** This player walks the island with their own character and no lesson. */
    public boolean free(Player p) {
        Session s = of(p);
        return s != null && s.free;
    }

    /** A visitor has seen enough: back to the main world. A replay takes nothing along. */
    public void leave(Player p) {
        Session s = of(p);
        if (s == null || s.scene || !(s.guest || s.free)) {
            return;
        }
        isle.boss().abort(p);
        clearGolem(p);
        s.sparring = false;
        s.rematch = false;
        if (s.free) {
            if (!plugin.toMain(p, Txt.t(p, "§e✦ §7Back to the mainland…", "§e✦ §7Zurück aufs Festland…"))) {
                Spoken.line(p, Txt.t(p, "§3Captain Wim§8: §fFog on the crossing. Try again in a moment.",
                        "§3Kapitän Wim§8: §fNebel auf der Überfahrt. Versuch es gleich noch mal."));
            }
            return;
        }
        graduate(p, s);
        if (!plugin.toMain(p, Txt.t(p, "§e✦ §7Back to the mainland…", "§e✦ §7Zurück aufs Festland…"))) {
            stranded(p, s);
        }
    }

    /**
     * Staff and test rigs: do for the player what their own click or deed would have done ("bell", "iron",
     * "wheat", "sphere", "catch", "equip", "feed", "restless" for one of the graveyard's dead, or the id of a cast member: "oda", "burr", ...). False for an
     * unknown name.
     */
    public boolean poke(Player p, String what) {
        Session s = of(p);
        if (s == null || what == null) {
            return false;
        }
        String key = what.toLowerCase(java.util.Locale.ROOT);
        PetAccess pets = AetherServices.pets();
        switch (key) {
            case "bell" -> onBell(p);
            case "iron" -> onIron(p, false);
            case "boosters", "booster" -> {
                if (!hasBooster(p)) {
                    giveFirstBooster(p);
                }
                onCrafted(p, FIRST_BOOSTER, 1);
            }
            case "lex" -> onLex(p);
            case "finisher" -> onUsed(p, "COMBAT_FINISHER");
            case "parry" -> onUsed(p, "COMBAT_PARRY");
            case "roll" -> onUsed(p, "COMBAT_DODGE");
            case "dash" -> onUsed(p, "COMBAT_DASH");
            case "restless" -> restlessFell(p);
            case "wheat" -> topUp(p, Material.WHEAT, WHEAT_GOAL);
            case "sphere" -> {
                if (!hasSphere(p)) {
                    giveSphere(p);
                }
                onCrafted(p, "catch_sphere_common", 1);
            }
            case "catch" -> {
                if (pets != null && pets.petCount(p) == 0) {
                    pets.giveDevPet(p, LESSON_PET);
                }
                onUsed(p, "PET_CATCH");
            }
            case "equip" -> {
                if (pets != null && !pets.hasEquipped(p)) {
                    pets.equipDevPet(p, LESSON_PET);
                }
                onUsed(p, "AETHER_PET");
            }
            case "feed" -> onUsed(p, "PET_TREAT");
            case "clanger" -> {
                return isle.boss().concede(p);
            }
            case "castoff" -> {
                if (s.step == Step.TALK_WIM && !s.scene) {
                    enter(p, s, Step.DEPART);
                }
            }
            default -> {
                if (!Cast.ALL.containsKey(key)) {
                    return false;
                }
                onNpc(p, key);
            }
        }
        return true;
    }

    /**
     * Staff: walk the island as a visitor does (no lesson, the house rules hold). A lesson that was running stays
     * in the files and is picked up again on the next join.
     */
    public void toVisit(Player p) {
        Session s = of(p);
        if (s != null && s.free) {
            return;
        }
        if (s != null) {
            isle.scenes().abort(p, s);
            isle.boss().abort(p);
            quit(p);
        }
        if (p.getGameMode() == GameMode.SPECTATOR) {
            p.setGameMode(GameMode.SURVIVAL);
        }
        visit(p);
    }

    /** One line for the staff status. Null when no session runs for this player. */
    public String describe(Player p) {
        Session s = of(p);
        if (s == null) {
            return null;
        }
        if (s.free) {
            return "§ffree visit §7(own character)" + (s.sparring ? ", sparring" : "") + (s.rematch ? ", Old Clanger asked for" : "");
        }
        long seconds = (now() - s.stepStarted) / 20L;
        return "§f" + s.step.name() + " §7(" + s.a + "/" + s.b + "), " + seconds + " s in this step"
                + (s.guest ? ", visit" : "") + (s.scene ? ", in a scene" : "");
    }

    public List<String> stepNames() {
        List<String> names = new ArrayList<>();
        for (Step step : Step.values()) {
            if (step != Step.DONE && step != Step.DEPART && step != Step.BOSS) {
                names.add(step.name());
            }
        }
        return names;
    }

    /** Staff: put the player at {@code wanted} ("+" = the next step), with everything that step needs. */
    public String steer(Player p, String wanted) {
        Session s = of(p);
        if (s == null) {
            return "no lesson is running for this player";
        }
        if (s.free) {
            return "this player is on a free visit (own character): no lesson to steer";
        }
        Step step = "+".equals(wanted) ? s.step.next() : Step.parse(wanted);
        if (step == Step.BOSS) {
            step = Step.GO_FLAT;
        }
        if (step == Step.DEPART || step == Step.DONE) {
            step = Step.TALK_WIM;
        }
        if (step == null) {
            return "unknown step '" + wanted + "'";
        }
        jump(p, s, step);
        return "now at " + s.step.name();
    }

    private void jump(Player p, Session s, Step step) {
        isle.scenes().abort(p, s);
        isle.boss().abort(p);
        clearGolem(p);
        if (p.getGameMode() == GameMode.SPECTATOR) {
            p.setGameMode(GameMode.SURVIVAL);
        }
        s.morning = step.ordinal() > Step.RING_BELL.ordinal();
        isle.rules().applyTime(p, s);
        if (step == Step.ARRIVE) {
            dropLessonPet(s);
            s.step = Step.ARRIVE;
            s.seen.clear();
            TutorialStore.Entry entry = plugin.store().get(p.getUniqueId());
            entry.step = Step.ARRIVE.name();
            entry.flags.clear();
            plugin.store().save(p.getUniqueId(), entry);
            arrive(p, s);
            return;
        }
        enter(p, s, step);
        kit(p, s);
        Location target = standSpot(s);
        if (target != null) {
            Location spot = target.clone();
            if (s.step.drill()) {
                // already at the ring's edge, looking at the golem
                spot.setPitch(-4f);
            } else if (s.step.talk()) {
                // three steps in front of whoever waits there, looking at them (and at the bubble over their head)
                spot.add(target.getDirection().setY(0).normalize().multiply(3.2));
                spot.setYaw(target.getYaw() + 180f);
                spot.setPitch(-10f);
            } else {
                spot.setPitch(0f);
            }
            p.teleport(spot);
        }
    }

    // ------------------------------------------------------------------ the first minute

    private void arrive(Player p, Session s) {
        isle.scenes().arrive(p, s, () -> {
            if (!p.isOnline() || of(p) != s) {
                return;
            }
            landed(p, s);
        });
    }

    /** The flight is over, the newcomer stands on the Landing: one goal, said three ways (bar, light, Tolly). */
    private void landed(Player p, Session s) {
        enter(p, s, Step.RING_BELL);
        react(p, Cast.TOLLY, Txt.t(p, "Psst, {player}! Over here. First morning? Then you ring the bell. Everybody does.",
                "Psst, {player}! Hier drüben. Erster Morgen? Dann läutest du die Glocke. Das macht jeder."));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && of(p) == s && s.step == Step.RING_BELL) {
                Guide.note(p, Txt.t(p, "Your first morning", "Dein erster Morgen"),
                        List.of(Txt.t(p, "§fRing the bell §7in front of you: right-click it.",
                                        "§fLäute die Glocke §7vor dir: Rechtsklick drauf."),
                                Txt.t(p, "§7The bar at the top always shows your next step.",
                                        "§7Die Leiste oben zeigt immer deinen nächsten Schritt.")), null);
            }
        }, 36L);
    }

    /** A scene ended without its own ending (its camera was lost): what the ending would have done. */
    void sceneLost(Player p, Session s) {
        if (!p.isOnline() || of(p) != s) {
            return;
        }
        if (s.step == Step.ARRIVE) {
            landed(p, s);
        } else if (s.step == Step.DEPART) {
            stranded(p, s);
        }
    }

    /** True while this player still has to ring the bell (the bell wears its mark for them). */
    boolean waitsForBell(Player p) {
        Session s = of(p);
        return s != null && !s.scene && s.step == Step.RING_BELL;
    }

    /** The bell on the Landing was rung. */
    void onBell(Player p) {
        Session s = of(p);
        if (s == null || s.scene) {
            return;
        }
        if (s.step != Step.RING_BELL) {
            return;
        }
        s.progress(now());
        isle.scenes().sunrise(p, s, () -> {
            if (!p.isOnline() || of(p) != s) {
                return;
            }
            enter(p, s, Step.TALK_ODA);
        });
    }

    // ------------------------------------------------------------------ the cast is clicked

    void onNpc(Player p, String id) {
        Session s = of(p);
        if (s == null || s.scene) {
            return;
        }
        TalkAccess talk = AetherServices.talk();
        Cast.Member member = Cast.ALL.get(id);
        try {
            // a card still up would hold the answer back: talking to somebody puts it away
            de.aetherion.quests.talk.HudCards.dismiss(p);
        } catch (LinkageError | RuntimeException ignored) {
            // no cards on this server
        }
        if (member != null && talk != null) {
            try {
                if (talk.recentlyPicked(p)) {
                    return;
                }
                // paged talk: a click on the speaker turns the page
                if (de.aetherion.quests.api.Cards.advance(p, member.speaker())) {
                    return;
                }
                if (talk.hasReplies(p, member.speaker())) {
                    talk.pulse(p);
                    return;
                }
            } catch (LinkageError | RuntimeException ignored) {
                // an older Quests build: every click simply starts the beat
            }
        }
        s.progress(now());
        if (s.free) {
            visitorTalk(p, s, id, member);
            return;
        }
        switch (id) {
            case Cast.TOLLY -> tolly(p, s);
            case Cast.ODA -> oda(p, s);
            case Cast.BURR -> burr(p, s);
            case Cast.GRETT -> grett(p, s);
            case Cast.ANSEL -> ansel(p, s);
            case Cast.HOB -> hob(p, s);
            case Cast.WREN -> wren(p, s);
            case Cast.HILDE -> hilde(p, s);
            case Cast.WIM -> wim(p, s);
            default -> {
                if (member != null && !member.teacher()) {
                    smallTalk(p, s, member);
                }
            }
        }
    }

    /** An islander without a lesson: one thought at a time, the next one on the next click. */
    private void smallTalk(Player p, Session s, Cast.Member member) {
        thoughts(p, s, member.id(), member.talk());
    }

    private void thoughts(Player p, Session s, String castId, String[][] talk) {
        if (talk == null || talk.length == 0) {
            return;
        }
        int turn = s.chats.merge(castId, 1, Integer::sum) - 1;
        String[] pair = talk[turn % talk.length];
        say(p, castId, List.of(Txt.t(p, pair[0], pair.length > 1 ? pair[1] : pair[0])), List.of());
    }

    private void tolly(Player p, Session s) {
        if (s.step == Step.RING_BELL) {
            say(p, Cast.TOLLY, List.of(Txt.t(p, "Go on, {player}. The bell, right there. Give the rope a pull.",
                    "Na los, {player}. Die Glocke, gleich da. Zieh am Seil.")), List.of());
            return;
        }
        say(p, Cast.TOLLY, List.of(Txt.t(p, "You rang it! Now the island wakes for you. The bar at the top says what is next, the arrows on the ground show the way.",
                "Du hast geläutet! Jetzt wacht die Insel für dich auf. Die Leiste oben sagt, was kommt, die Pfeile am Boden zeigen den Weg.")), List.of());
    }

    private void oda(Player p, Session s) {
        if (s.step == Step.RING_BELL || s.step == Step.ARRIVE) {
            say(p, Cast.ODA, List.of(Txt.t(p, "The bell first, child. Then we talk.", "Erst die Glocke, Kind. Dann reden wir.")), List.of());
            return;
        }
        if (s.step == Step.TALK_ODA) {
            enter(p, s, Step.OPEN_JOURNAL);
            List<TalkAccess.Reply> chips = new ArrayList<>();
            if (s.returning) {
                String label = Txt.t(p, "I've been here before.", "Ich war schon mal hier.");
                chips.add(new TalkAccess.Reply(label, NamedTextColor.GRAY, () -> offerSkip(p, s), label));
            }
            say(p, Cast.ODA, List.of(
                    Txt.t(p, "There she rings. Good morning, {player}. I'm Oda, I keep the bell.",
                            "Da läutet sie. Guten Morgen, {player}. Ich bin Oda, ich hüte die Glocke."),
                    Txt.t(p, "Nobody sails to the mainland unprepared. So the island teaches you first, one thing at a time.",
                            "Niemand segelt unvorbereitet zum Festland. Darum bringt dir die Insel erst alles bei, eins nach dem anderen."),
                    Txt.t(p, "Take your time with it. Nothing here runs away.",
                            "Lass dir Zeit dabei. Hier läuft nichts weg."),
                    Txt.t(p, "All you learn is written in your Journal. It is the book in your last slot.",
                            "Alles, was du lernst, steht in deinem Journal. Das ist das Buch in deinem letzten Platz."),
                    Txt.t(p, "What comes next, every recipe, your skills: it is all in there. Lost? Look in the book.",
                            "Was als Nächstes kommt, jedes Rezept, deine Skills: Es steht alles drin. Weißt du nicht weiter? Schau ins Buch."),
                    Txt.t(p, "Open it once: take the book in your hand and right-click.",
                            "Schlag es einmal auf: Nimm das Buch in die Hand und mach Rechtsklick.")), chips);
            return;
        }
        if (s.step == Step.OPEN_JOURNAL) {
            say(p, Cast.ODA, List.of(Txt.t(p, "The book in your last slot, {player}. In your hand, then right-click.",
                    "Das Buch in deinem letzten Platz, {player}. In die Hand, dann Rechtsklick.")), List.of());
            return;
        }
        say(p, Cast.ODA, List.of(Txt.t(p, "The arrows lead you, the bar at the top tells you what is next. Go well.",
                "Die Pfeile führen dich, die Leiste oben sagt dir, was als Nächstes kommt. Geh gut.")), List.of());
    }

    private void burr(Player p, Session s) {
        switch (s.step) {
            case TALK_BURR -> {
                handOver(p, "simple_axe", Cast.BURR, Txt.t(p, "✔ Burr's axe · yours now", "✔ Burrs Axt · gehört jetzt dir"));
                enter(p, s, Step.FELL_TREE);
                say(p, Cast.BURR, List.of(
                        Txt.t(p, "So you're the new one. Burr. I burn charcoal, and for that I need wood.",
                                "Du bist also neu hier. Burr. Ich brenne Holzkohle, und dafür brauche ich Holz."),
                        Txt.t(p, "Take my axe. Hold it in your hand and hit a trunk.",
                                "Nimm meine Axt. Nimm sie in die Hand und schlag auf einen Stamm."),
                        Txt.t(p, "Keep hitting. Every stroke bites deeper, and then the tree falls away from you.",
                                "Schlag weiter. Jeder Hieb geht tiefer, und dann fällt der Baum von dir weg."),
                        Txt.t(p, "When a gold spot shows on the trunk, hit that: it counts double.",
                                "Zeigt sich am Stamm eine goldene Stelle, triff die: Sie zählt doppelt."),
                        Txt.t(p, "Fell one of the oaks behind me. Then bring me the wood.",
                                "Fäll eine der Eichen hinter mir. Dann bring mir das Holz.")), List.of());
            }
            case FELL_TREE -> {
                ensure(p, "simple_axe");
                say(p, Cast.BURR, List.of(Txt.t(p, "Axe in your hand, hit the trunk, keep hitting. The oaks behind me.",
                        "Axt in die Hand, auf den Stamm schlagen, weiterschlagen. Die Eichen hinter mir.")), List.of());
            }
            case TRADE_BURR -> {
                take(p, Material.OAK_LOG, LOGS_GOAL);
                List<ItemStack> pay = new ArrayList<>(List.of(new ItemStack(Material.STICK, 2), new ItemStack(Material.COAL, 3)));
                int bundle = BOOSTER_LOGS - count(p, Material.OAK_LOG);
                if (bundle > 0 && s.seen.add("bundle")) {
                    // the logs Ansel's booster lesson needs travel with the player from here (nine of one thing)
                    pay.add(new ItemStack(Material.OAK_LOG, bundle));
                }
                present(p, Cast.BURR, pay, Txt.t(p, "✔ Sticks, coal and a bundle of logs", "✔ Stöcke, Kohle und ein Bündel Stämme"));
                unlock(p, "WORKBENCH", Txt.t(p, "Workbench", "Werkbank"), Txt.t(p, "You can craft now", "Du kannst jetzt bauen"));
                enter(p, s, Step.CRAFT_PICKAXE);
                say(p, Cast.BURR, List.of(
                        Txt.t(p, "Good wood. Four logs go into the kiln.",
                                "Gutes Holz. Vier Stämme kommen in den Meiler."),
                        Txt.t(p, "You get something better for them: two sticks and three lumps of coal. Together that is a pickaxe.",
                                "Du bekommst was Besseres dafür: zwei Stöcke und drei Stück Kohle. Zusammen ist das eine Spitzhacke."),
                        Txt.t(p, "My workbench stands under the roof there. Right-click it.",
                                "Meine Werkbank steht dort unterm Dach. Rechtsklick drauf."),
                        Txt.t(p, "Coal across the top row, the sticks below the middle one.",
                                "Kohle oben quer in die Reihe, die Stöcke unter die mittlere."),
                        Txt.t(p, "Or let the Recipe Book in your Journal build it. One click, and it is done.",
                                "Oder lass das Rezeptbuch in deinem Journal sie bauen. Ein Klick, und sie ist fertig."),
                        Txt.t(p, "And keep the bundle of logs. Ansel at the forge will show you what nine of one thing become.",
                                "Und heb das Bündel Stämme auf. Ansel in der Schmiede zeigt dir, was aus neun von einer Sache wird.")), List.of());
            }
            case CRAFT_PICKAXE -> {
                topUp(p, Material.STICK, 2);
                topUp(p, Material.COAL, 3);
                say(p, Cast.BURR, List.of(Txt.t(p, "The workbench under the roof. Three coal in the top row, two sticks below the middle one.",
                        "Die Werkbank unterm Dach. Drei Kohle in die obere Reihe, zwei Stöcke unter die mittlere.")), List.of());
            }
            default -> say(p, Cast.BURR, List.of(Txt.t(p, "The kiln wants watching. Off you go, {player}.",
                    "Der Meiler will bewacht werden. Ab mit dir, {player}.")), List.of());
        }
    }

    private void grett(Player p, Session s) {
        switch (s.step) {
            case TALK_GRETT -> {
                ensure(p, "simple_pickaxe");
                enter(p, s, Step.MINE);
                say(p, Cast.GRETT, List.of(
                        Txt.t(p, "A brand-new pickaxe! I'm Grett. Let's put it to work.",
                                "Eine nagelneue Spitzhacke! Ich bin Grett. Dann geben wir ihr mal Arbeit."),
                        Txt.t(p, "Grey stone breaks anywhere and grows back. The stone with black spots is coal.",
                                "Grauer Stein bricht überall und wächst nach. Der Stein mit den schwarzen Flecken ist Kohle."),
                        Txt.t(p, "Twenty-four stone, that is Ansel's armour. And eight coal: I'll show you what for.",
                                "Vierundzwanzig Stein, daraus wird Ansels Rüstung. Und acht Kohle: Wofür, zeig ich dir.")), List.of());
            }
            case MINE -> {
                ensure(p, "simple_pickaxe");
                say(p, Cast.GRETT, List.of(Txt.t(p, "Twenty-four stone, eight coal. Coal is the black-spotted stone on the north wall.",
                        "Vierundzwanzig Stein, acht Kohle. Kohle ist der Stein mit den schwarzen Flecken an der Nordwand.")), List.of());
            }
            case TRY_IRON -> {
                if (s.a == 0) {
                    say(p, Cast.GRETT, List.of(Txt.t(p, "The brown-spotted stone on the west wall. Give it a go.",
                            "Der Stein mit den braunen Flecken an der Westwand. Versuch es.")), List.of());
                    return;
                }
                if (s.a > 1) {
                    // it gave way at once: this player brought the Mining Power along, nothing left to make here
                    enter(p, s, Step.TALK_ANSEL);
                    say(p, Cast.GRETT, List.of(
                            Txt.t(p, "It gave way? Then you know it already: every ore needs Mining Power, and yours is enough for iron.",
                                    "Es hat nachgegeben? Dann weißt du's schon: Jedes Erz braucht Abbaukraft, und deine reicht für Eisen."),
                            Txt.t(p, "Carry your stone to Ansel at the forge. He makes armour of it.",
                                    "Bring deinen Stein zu Ansel in die Schmiede. Der macht Rüstung daraus.")), List.of());
                    return;
                }
                enter(p, s, Step.CRAFT_MINING_PICK);
                say(p, Cast.GRETT, List.of(
                        Txt.t(p, "Didn't budge. Every ore needs Mining Power: coal 8, copper 14, iron 24. Your pickaxe has 10, it says so on it.",
                                "Hat sich nicht gerührt. Jedes Erz braucht Abbaukraft: Kohle 8, Kupfer 14, Eisen 24. Deine Spitzhacke hat 10, das steht drauf."),
                        Txt.t(p, "So we make it stronger. Your eight coal round the pickaxe: a Mining Pickaxe with 14.",
                                "Also machen wir sie stärker. Deine acht Kohle um die Spitzhacke: eine Bergbau-Spitzhacke mit 14."),
                        Txt.t(p, "No workbench down here? Your Journal has one. Or the Recipe Book builds it with one click.",
                                "Keine Werkbank hier unten? Dein Journal hat eine. Oder das Rezeptbuch baut sie mit einem Klick.")), List.of());
            }
            case CRAFT_MINING_PICK -> say(p, Cast.GRETT, List.of(Txt.t(p, "Journal, then the Crafting Table or the Recipe Book. Eight coal round your pickaxe.",
                    "Journal, dann die Werkbank oder das Rezeptbuch. Acht Kohle um deine Spitzhacke.")), List.of());
            case MINE_COPPER -> {
                ensure(p, "mining_pickaxe");
                say(p, Cast.GRETT, List.of(Txt.t(p, "The orange-green stone under the crane is copper. Eight of it.",
                        "Der orange-grüne Stein unterm Kran ist Kupfer. Acht Stück davon.")), List.of());
            }
            case CRAFT_MINING_CHEST -> say(p, Cast.GRETT, List.of(Txt.t(p, "Copper makes Mining Armour. Journal: the Mining Chestplate, eight copper.",
                    "Aus Kupfer wird Bergbau-Rüstung. Journal: die Bergbau-Brustplatte, acht Kupfer.")), List.of());
            case BREAK_IRON -> say(p, Cast.GRETT, List.of(wearsMiningChest(p)
                    ? Txt.t(p, "Pickaxe 14, chestplate 10: that is 24. Go on, the iron.",
                    "Spitzhacke 14, Brustplatte 10: Das macht 24. Na los, das Eisen.")
                    : Txt.t(p, "Mining Power adds up, but only what you wear. Chestplate on, then the iron.",
                    "Abbaukraft zählt zusammen, aber nur, was du trägst. Brustplatte an, dann das Eisen.")), List.of());
            default -> say(p, Cast.GRETT, List.of(Txt.t(p, "The pit is yours whenever you like. Stone grows back.",
                    "Die Grube gehört dir, wann immer du willst. Stein wächst nach.")), List.of());
        }
    }

    private void ansel(Player p, Session s) {
        switch (s.step) {
            case TALK_ANSEL -> {
                topUp(p, Material.COBBLESTONE, COBBLE_FOR_ARMOUR);
                unlock(p, "WORKBENCH", Txt.t(p, "Workbench", "Werkbank"), Txt.t(p, "You can craft now", "Du kannst jetzt bauen"));
                enter(p, s, Step.CRAFT_ARMOR);
                say(p, Cast.ANSEL, List.of(
                        Txt.t(p, "Grett's stone? Good. I'm Ansel. Stone makes the first real armour.",
                                "Gretts Stein? Gut. Ich bin Ansel. Aus Stein wird die erste richtige Rüstung."),
                        Txt.t(p, "Helmet, chestplate, leggings, boots. Every piece adds Defense.",
                                "Helm, Brustplatte, Hose, Stiefel. Jedes Teil bringt Verteidigung."),
                        Txt.t(p, "My workbench is yours. The shapes are the old ones you may know.",
                                "Meine Werkbank gehört dir. Die Formen sind die alten, die du vielleicht kennst."),
                        Txt.t(p, "Forgot a shape? Open your Journal, then the Recipe Book. Click a piece and it is built.",
                                "Form vergessen? Öffne dein Journal, dann das Rezeptbuch. Klick ein Teil an, und es wird gebaut.")), List.of());
            }
            case CRAFT_ARMOR -> {
                int missing = 4 - Integer.bitCount(armourOwned(p));
                if (missing > 0) {
                    topUp(p, Material.COBBLESTONE, cobbleStillNeeded(p));
                }
                say(p, Cast.ANSEL, List.of(Txt.t(p, "Four pieces at my workbench. The Recipe Book in your Journal shows each shape.",
                        "Vier Teile an meiner Werkbank. Das Rezeptbuch in deinem Journal zeigt jede Form.")), List.of());
            }
            case WEAR_ARMOR -> say(p, Cast.ANSEL, List.of(Txt.t(p, "Don't carry it, wear it! Inventory, then all four pieces on.",
                    "Nicht tragen, anziehen! Inventar, dann alle vier Teile an.")), List.of());
            case TALK_ANSEL_AGAIN -> {
                handOver(p, "simple_sword", Cast.ANSEL, Txt.t(p, "✔ Simple Sword · from Ansel", "✔ Einfaches Schwert · von Ansel"));
                unlock(p, "ANVIL", Txt.t(p, "Anvil", "Amboss"), Txt.t(p, "Boosters go into gear here", "Hier kommen Booster in die Ausrüstung"));
                topUp(p, Material.OAK_LOG, BOOSTER_LOGS);
                enter(p, s, Step.CRAFT_BOOSTER);
                say(p, Cast.ANSEL, List.of(
                        Txt.t(p, "Armour on. Now a blade: here, a Simple Sword.",
                                "Rüstung sitzt. Jetzt eine Klinge: hier, ein Einfaches Schwert."),
                        Txt.t(p, "And now my best trick: boosters. A booster makes a piece of gear better at what it does.",
                                "Und jetzt mein bester Kniff: Booster. Ein Booster macht ein Ausrüstungsteil besser in dem, was es kann."),
                        Txt.t(p, "You press one from nine of the same thing. Nine oak logs make an Oak Booster.",
                                "Man presst ihn aus neun Stück derselben Sache. Neun Eichenstämme ergeben einen Oak Booster."),
                        Txt.t(p, "It makes your critical hits hit harder. Burr's bundle is just enough.",
                                "Mit ihm treffen deine kritischen Treffer härter. Burrs Bündel reicht genau."),
                        Txt.t(p, "My workbench again: an oak log into every one of the nine fields.",
                                "Noch mal meine Werkbank: in jedes der neun Felder ein Eichenstamm.")),
                        List.of(shelfChip(p, s)));
            }
            case CRAFT_BOOSTER -> {
                if (!hasBooster(p)) {
                    topUp(p, Material.OAK_LOG, BOOSTER_LOGS);
                }
                say(p, Cast.ANSEL, List.of(Txt.t(p, "My workbench: an oak log into every one of the nine fields. Or let the Recipe Book build it.",
                        "Meine Werkbank: in jedes der neun Felder ein Eichenstamm. Oder lass das Rezeptbuch ihn bauen.")),
                        List.of(shelfChip(p, s)));
            }
            case SOCKET -> {
                ensure(p, "simple_sword");
                if (!hasBooster(p)) {
                    giveFirstBooster(p);
                }
                say(p, Cast.ANSEL, List.of(
                        Txt.t(p, "The anvil behind me: right-click it. Your sword goes on the seal, the booster into a slot below it.",
                                "Der Amboss hinter mir: Rechtsklick drauf. Dein Schwert kommt aufs Siegel, der Booster in einen Platz darunter."),
                        Txt.t(p, "Changed your mind later? Boosters come out again with one click. Nothing is lost.",
                                "Später anders überlegt? Booster kommen mit einem Klick wieder raus. Nichts geht verloren.")),
                        List.of(shelfChip(p, s)));
            }
            default -> say(p, Cast.ANSEL, List.of(Txt.t(p, "The anvil is always here. Boosters come out again with one click.",
                    "Der Amboss ist immer hier. Booster kommen mit einem Klick wieder raus.")),
                    s.step.ordinal() > Step.SOCKET.ordinal() ? List.of(shelfChip(p, s)) : List.of());
        }
    }

    /** "What other boosters are there?": Ansel's shelf, to look at (every kind and what it does). */
    private TalkAccess.Reply shelfChip(Player p, Session s) {
        String label = Txt.t(p, "What other boosters are there?", "Welche Booster gibt es noch?");
        return new TalkAccess.Reply(label, NamedTextColor.GOLD, () -> openBoosters(p, s), label);
    }

    private void hob(Player p, Session s) {
        switch (s.step) {
            case TALK_HOB -> {
                handOver(p, "simple_hoe", Cast.HOB, Txt.t(p, "✔ Hob's hoe · yours now", "✔ Hobs Hacke · gehört jetzt dir"));
                enter(p, s, Step.HARVEST);
                say(p, Cast.HOB, List.of(
                        Txt.t(p, "Morning! Hob. The Downs feed the whole island, and you look like you can hold a hoe.",
                                "Morgen! Hob. Die Downs ernähren die ganze Insel, und du siehst aus, als könntest du eine Hacke halten."),
                        Txt.t(p, "Here, take mine. Ripe wheat stands tall and golden: one swing and it is cut.",
                                "Hier, nimm meine. Reifer Weizen steht hoch und golden: ein Schlag, und er ist geschnitten."),
                        Txt.t(p, "It grows back while you watch. The mainland has whole farms that work like this.",
                                "Er wächst nach, während du zusiehst. Auf dem Festland arbeiten ganze Farmen so."),
                        Txt.t(p, "Cut me a full stack from the field behind me: sixty-four ears. Pick them up, they count once they are in your pockets.",
                                "Schneid mir einen ganzen Stack vom Feld hinter mir: vierundsechzig Ähren. Heb sie auf, sie zählen, sobald sie in deinen Taschen sind.")), List.of());
            }
            case HARVEST -> {
                ensure(p, "simple_hoe");
                say(p, Cast.HOB, List.of(Txt.t(p, "Hoe in your hand, then swing at the tall golden wheat behind me. A full stack, sixty-four ears in your pockets.",
                        "Hacke in die Hand, dann auf den hohen goldenen Weizen hinter mir schlagen. Ein ganzer Stack, vierundsechzig Ähren in deinen Taschen.")), List.of());
            }
            case TRADE_HOB -> {
                boolean petsHere = AetherServices.pets() != null;
                if (count(p, Material.WHEAT) < WHEAT_GOAL) {
                    // the ears went missing on the way over (dropped, traded): back to the field for the rest
                    enter(p, s, Step.HARVEST);
                    say(p, Cast.HOB, List.of(Txt.t(p, "That is not the full stack yet. The field is right behind me.",
                            "Das ist noch nicht der ganze Stack. Das Feld ist gleich hinter mir.")), List.of());
                    return;
                }
                take(p, Material.WHEAT, petsHere ? WHEAT_GOAL - BISCUIT_WHEAT : WHEAT_GOAL);
                enter(p, s, petsHere ? Step.BAKE_BISCUIT : Step.TALK_WREN);
                boolean pets = s.step == Step.BAKE_BISCUIT;
                if (pets) {
                    say(p, Cast.HOB, List.of(
                            Txt.t(p, "Fine ears. Sixty for Marla's oven, four stay with you.",
                                    "Schöne Ähren. Sechzig für Marlas Ofen, vier bleiben bei dir."),
                            Txt.t(p, "Pets eat what the fields give. Bake a Pet Biscuit from your four, right here, I talk you through it.",
                                    "Pets fressen, was die Felder geben. Back aus deinen vier einen Pet Biscuit, gleich hier, ich sag dir wie."),
                            Txt.t(p, "Open your Journal, then the Recipe Book. A gold ring marks the way: first the shelf AetherMobs.",
                                    "Öffne dein Journal, dann das Rezeptbuch. Ein goldener Ring zeigt den Weg: zuerst das Regal AetherMobs."),
                            Txt.t(p, "If the biscuit is not on the first page, the ring sits on the arrow to the next one. Click the biscuit, then Insta Craft.",
                                    "Steht der Biscuit nicht auf der ersten Seite, sitzt der Ring auf dem Pfeil zur nächsten. Klick den Biscuit an, dann Insta Craft.")),
                            List.of());
                } else {
                    say(p, Cast.HOB, List.of(
                            Txt.t(p, "Fine ears. Marla bakes with these tonight.", "Schöne Ähren. Daraus backt Marla heute Abend."),
                            Txt.t(p, "Keep the hoe. The mainland has whole farms waiting for it.",
                                    "Behalt die Hacke. Auf dem Festland warten ganze Farmen auf sie."),
                            Txt.t(p, "Hilde at the Old Watch is next: back through the village and up the hill.",
                                    "Als Nächstes Hilde an der Alten Wacht: zurück durchs Dorf und den Hügel hinauf.")), List.of());
                }
            }
            case BAKE_BISCUIT -> {
                biscuitMakings(p);
                say(p, Cast.HOB, List.of(Txt.t(p, "Journal, Recipe Book, the shelf AetherMobs. Follow the gold ring, also onto the next page. Then Insta Craft.",
                        "Journal, Rezeptbuch, das Regal AetherMobs. Folge dem goldenen Ring, auch auf die nächste Seite. Dann Insta Craft.")), List.of());
            }
            default -> {
                if (s.step.ordinal() < Step.TALK_HOB.ordinal()) {
                    say(p, Cast.HOB, List.of(Txt.t(p, "Morning! Finish what the others asked of you first. The wheat will wait for you.",
                            "Morgen! Mach erst fertig, worum die anderen dich gebeten haben. Der Weizen wartet auf dich.")), List.of());
                } else {
                    say(p, Cast.HOB, List.of(Txt.t(p, "The field is yours whenever you like. Wheat grows back.",
                            "Das Feld gehört dir, wann immer du willst. Weizen wächst nach.")), List.of());
                }
            }
        }
    }

    private void wren(Player p, Session s) {
        switch (s.step) {
            case TALK_WREN -> {
                if (s.seen.add("sphere-kit")) {
                    present(p, Cast.WREN, List.of(new ItemStack(Material.COAL, 4), new ItemStack(Material.OAK_PLANKS, 4)),
                            Txt.t(p, "✔ Coal and planks · for a Catch Sphere", "✔ Kohle und Bretter · für eine Catch Sphere"));
                } else {
                    topUp(p, Material.COAL, 4);
                    topUp(p, Material.OAK_PLANKS, 4);
                }
                unlock(p, "WORKBENCH", Txt.t(p, "Workbench", "Werkbank"), Txt.t(p, "You can craft now", "Du kannst jetzt bauen"));
                unlock(p, "PETS", Txt.t(p, "Pets", "Pets"), Txt.t(p, "A page in your Journal", "Eine Seite in deinem Journal"));
                enter(p, s, Step.CRAFT_SPHERE);
                say(p, Cast.WREN, List.of(
                        Txt.t(p, "Oh, hello! I'm Wren. See the rabbits out in the meadow? They are wild pets.",
                                "Oh, hallo! Ich bin Wren. Siehst du die Kaninchen draußen auf der Wiese? Das sind wilde Pets."),
                        Txt.t(p, "Catch one and it walks with you. It helps you, and it levels up with you.",
                                "Fang eins, und es läuft mit dir. Es hilft dir, und es steigt mit dir im Level."),
                        Txt.t(p, "You catch them with a Catch Sphere. I have put coal and planks in your pockets.",
                                "Man fängt sie mit einer Catch Sphere. Ich hab dir Kohle und Bretter eingesteckt."),
                        Txt.t(p, "At my workbench: coal in the four corners, planks on the four sides, the middle stays empty.",
                                "An meiner Werkbank: Kohle in die vier Ecken, Bretter an die vier Seiten, die Mitte bleibt leer."),
                        Txt.t(p, "The Recipe Book in your Journal knows the shape too.",
                                "Das Rezeptbuch in deinem Journal kennt die Form auch.")), List.of());
            }
            case CRAFT_SPHERE -> {
                if (!hasSphere(p)) {
                    topUp(p, Material.COAL, 4);
                    topUp(p, Material.OAK_PLANKS, 4);
                }
                say(p, Cast.WREN, List.of(Txt.t(p, "My workbench, right here. Coal in the four corners, planks on the four sides, the middle empty.",
                        "Meine Werkbank, gleich hier. Kohle in die vier Ecken, Bretter an die vier Seiten, die Mitte leer.")), List.of());
            }
            case CATCH_PET -> {
                if (!hasSphere(p)) {
                    giveSphere(p);
                }
                say(p, Cast.WREN, catchLines(p), List.of());
            }
            case EQUIP_PET -> say(p, Cast.WREN, List.of(Txt.t(p, "Open your Journal, then Pets. Click your rabbit, then Equip Pet: it comes out and walks with you.",
                    "Öffne dein Journal, dann Pets. Klick dein Kaninchen an, dann Equip Pet: Es kommt raus und läuft mit dir.")), List.of());
            case FEED_PET -> {
                biscuitMakings(p);
                say(p, Cast.WREN, List.of(hasTreat(p)
                        ? Txt.t(p, "The Pet Biscuit: take it in your hand and right-click. Your rabbit has to be out for it.",
                        "Der Pet Biscuit: Nimm ihn in die Hand und mach Rechtsklick. Dein Kaninchen muss dafür draußen sein.")
                        : Txt.t(p, "Bake Hob's Pet Biscuit first: four ears in a square, Recipe Book, AetherMobs. Then in your hand, right-click.",
                        "Back erst Hobs Pet Biscuit: vier Ähren im Quadrat, Rezeptbuch, AetherMobs. Dann in die Hand, Rechtsklick.")), List.of());
            }
            case OPEN_LEX -> say(p, Cast.WREN, lexLines(p), List.of());
            default -> {
                if (s.step.ordinal() < Step.TALK_WREN.ordinal()) {
                    say(p, Cast.WREN, List.of(Txt.t(p, "Hello! Finish with the others first, then come and meet the rabbits.",
                            "Hallo! Mach erst bei den anderen fertig, dann komm die Kaninchen kennenlernen.")), List.of());
                } else {
                    say(p, Cast.WREN, List.of(Txt.t(p, "It suits you, {player}. Wild ones live all over the island, thirteen kinds. Every third new kind in your Aetherlex pays you spheres.",
                            "Es steht dir, {player}. Wilde leben auf der ganzen Insel, dreizehn Arten. Jede dritte neue Art in deinem Aetherlex schenkt dir Spheres."),
                            Txt.t(p, "Coal and planks make a new sphere at any workbench.",
                                    "Aus Kohle und Brettern wird an jeder Werkbank eine neue Sphere.")), List.of());
                }
            }
        }
    }

    private static List<String> catchLines(Player p) {
        return List.of(
                Txt.t(p, "Take the sphere in your hand, look at the rabbit and right-click: you throw it.",
                        "Nimm die Sphere in die Hand, schau das Kaninchen an und mach Rechtsklick: Du wirfst sie."),
                Txt.t(p, "Then a bar shows under your crosshair. When it says Now, click once more.",
                        "Dann erscheint eine Leiste unter deinem Fadenkreuz. Wenn sie Now sagt, klick noch einmal."),
                Txt.t(p, "Your first one cannot get away. It never does.",
                        "Dein erstes kann nicht entwischen. Das tut es nie."));
    }

    private static List<String> lexLines(Player p) {
        return List.of(
                Txt.t(p, "The Aetherlex is your book of pets: every kind you have seen, every kind you have caught, and where it lives.",
                        "Das Aetherlex ist dein Buch der Pets: jede Art, die du gesehen hast, jede, die du gefangen hast, und wo sie lebt."),
                Txt.t(p, "Filling it pays. Every new kind gives EXP, and every third new kind gives you Catch Spheres.",
                        "Es zu füllen lohnt sich. Jede neue Art bringt EXP, und jede dritte neue Art schenkt dir Catch Spheres."),
                Txt.t(p, "Thirteen kinds live on this island alone. Squirrels in Burr's wood, a fox at the north wood, an owl on the Old Watch, a turtle on the beach.",
                        "Allein auf dieser Insel leben dreizehn Arten. Eichhörnchen in Burrs Wald, ein Fuchs am Nordwald, eine Eule auf dem Alten Wachturm, eine Schildkröte am Strand."),
                Txt.t(p, "Open your Journal, then Pets. The Aetherlex is in the bottom row.",
                        "Öffne dein Journal, dann Pets. Das Aetherlex ist in der untersten Reihe."));
    }

    private void hilde(Player p, Session s) {
        switch (s.step) {
            case TALK_HILDE -> {
                unlock(p, "SKILLS", Txt.t(p, "Skills and skill trees", "Skills und Skill-Bäume"), Txt.t(p, "A page in your Journal", "Eine Seite in deinem Journal"));
                enter(p, s, Step.TALENT);
                say(p, Cast.HILDE, List.of(
                        Txt.t(p, "Recruit {player}. Armour on, blade at hand. Good. I'm Hilde.",
                                "Rekrut {player}. Rüstung an, Klinge zur Hand. Gut. Ich bin Hilde."),
                        Txt.t(p, "Before we fight: your skill trees. Every skill has one, and levels give you points for it.",
                                "Bevor wir kämpfen: deine Skill-Bäume. Jeder Skill hat einen, und Level bringen dir Punkte dafür."),
                        Txt.t(p, "You have one point in Combat already.",
                                "Einen Punkt in Combat hast du schon."),
                        Txt.t(p, "Open your Journal and click Skills, it glows. Then Combat.",
                                "Öffne dein Journal und klick auf Skills, es leuchtet. Dann Combat."),
                        Txt.t(p, "The node on the far left glows: Longer Dodge. Click it, and it is yours.",
                                "Ganz links leuchtet ein Knoten: Longer Dodge. Klick ihn an, dann gehört er dir.")), List.of());
            }
            case TALENT -> say(p, Cast.HILDE, List.of(Txt.t(p, "Journal, Skills, Combat, then the glowing node on the far left.",
                    "Journal, Skills, Combat, dann der leuchtende Knoten ganz links.")), List.of());
            case DRILL_FINISHER, DRILL_PARRY, DRILL_ROLL, DRILL_DASH -> {
                if (!hasGolem(p)) {
                    golem(p, s.step);
                }
                say(p, Cast.HILDE, drillLines(p, s.step, false), List.of());
            }
            case FIGHT_RESTLESS -> say(p, Cast.HILDE, List.of(
                    Txt.t(p, "The old graveyard, recruit: out my gate, then down the lane towards the lighthouse.",
                            "Der alte Friedhof, Rekrut: durchs Tor raus, dann den Weg Richtung Leuchtturm hinab."),
                    Txt.t(p, "Four of the dead back into the ground. Full swings, parry, roll: all of it works on them too.",
                            "Vier Tote zurück in die Erde. Volle Schläge, parieren, rollen: Alles davon wirkt auch bei ihnen.")), List.of());
            case GO_FLAT, BOSS -> say(p, Cast.HILDE, List.of(
                    Txt.t(p, "The Flat, recruit. Down the path behind my tower.",
                            "Das Watt, Rekrut. Den Pfad hinter meinem Turm hinab."),
                    Txt.t(p, "He fights the way you trained. His claw: parry it. When he jumps: roll. And hit him while he lies there.",
                            "Er kämpft so, wie du es geübt hast. Seine Schere: parieren. Wenn er springt: rollen. Und schlag zu, solange er daliegt."),
                    Txt.t(p, "Bring that bell home.", "Bring die Glocke heim.")), List.of());
            default -> {
                if (s.step.ordinal() > Step.BOSS.ordinal()) {
                    say(p, Cast.HILDE, List.of(Txt.t(p, "You brought the bell home, recruit. Dismissed. The ferry is waiting.",
                            "Du hast die Glocke heimgebracht, Rekrut. Wegtreten. Die Fähre wartet.")), List.of());
                } else {
                    say(p, Cast.HILDE, List.of(Txt.t(p, "Not yet, {player}. Come back with armour and a blade.",
                            "Noch nicht, {player}. Komm mit Rüstung und Klinge wieder.")), List.of());
                }
            }
        }
    }

    /**
     * What Hilde says about one drill: the whole explanation when the drill begins ({@code intro}), the heart of it
     * when she is asked again.
     */
    private static List<String> drillLines(Player p, Step step, boolean intro) {
        List<String> lines = new ArrayList<>();
        switch (step) {
            case DRILL_FINISHER -> {
                if (intro) {
                    lines.add(Txt.t(p, "Good pick. Now into the ring: the straw dummy in the middle stands still for now.",
                            "Gute Wahl. Jetzt in den Ring: Die Strohpuppe in der Mitte hält erst mal still."));
                    lines.add(Txt.t(p, "First, how you hit. Hammering the button hits weak.",
                            "Zuerst, wie du zuschlägst. Auf die Taste hämmern trifft schwach."));
                }
                lines.add(Txt.t(p, "Strike, then wait until the ring around your crosshair has closed again. Then strike again.",
                        "Schlag zu, dann warte, bis sich der Ring um dein Fadenkreuz wieder geschlossen hat. Dann schlag wieder."));
                lines.add(Txt.t(p, "A gold ring and a bright ping: that swing counted in full. Red means too early.",
                        "Goldener Ring und ein heller Ton: Der Schlag hat voll gezählt. Rot heißt zu früh."));
                lines.add(Txt.t(p, "Three full swings in a row, and the third is a finisher.",
                        "Drei volle Schläge hintereinander, und der dritte ist ein Finisher."));
            }
            case DRILL_PARRY -> {
                if (intro) {
                    lines.add(Txt.t(p, "That is how you hit here. Now it hits back, so stay close to it.",
                            "So schlägt man hier zu. Jetzt schlägt sie zurück, also bleib nah an ihr dran."));
                }
                lines.add(Txt.t(p, "Yellow over the dummy means a jab is coming: get ready. When the mark turns green and says NOW, press {swap}.",
                        "Gelb über der Puppe heißt: Ein Stoß kommt, mach dich bereit. Wird das Zeichen grün und sagt JETZT, drück {swap}."));
                lines.add(Txt.t(p, "It is the key that swaps your hands, the mark over the dummy shows yours. A parry turns the blow aside, and your next hit lands harder.",
                        "Das ist die Taste zum Händetauschen, das Zeichen über der Puppe zeigt deine. Eine Parade lenkt den Schlag ab, und dein nächster Treffer sitzt härter."));
                lines.add(Txt.t(p, "Parry two jabs.", "Pariere zwei Stöße."));
            }
            case DRILL_ROLL -> {
                if (intro) {
                    lines.add(Txt.t(p, "Clean! Now the red '!!'. No parrying that one.",
                            "Sauber! Jetzt das rote '!!'. Das parierst du nicht."));
                }
                lines.add(Txt.t(p, "The red ring on the ground shows where it lands.",
                        "Der rote Ring am Boden zeigt, wo es einschlägt."));
                lines.add(Txt.t(p, "When the mark turns green and says NOW: hold {sneak} and press {jump}. You roll.",
                        "Wird das Zeichen grün und sagt JETZT: {sneak} halten und {jump} drücken. Du rollst."));
                lines.add(Txt.t(p, "Nothing hits you while you roll. Roll through two of them.",
                        "Beim Rollen trifft dich nichts. Rolle durch zwei davon."));
            }
            case DRILL_DASH -> {
                if (intro) {
                    lines.add(Txt.t(p, "Through! One more move: the dash.", "Durch! Noch eine Bewegung: der Dash."));
                }
                lines.add(Txt.t(p, "{sprint}, then tap {sneak}. It carries you a few steps in a blink.",
                        "{sprint}, dann kurz {sneak}. Er trägt dich im Nu ein paar Schritte weit."));
                lines.add(Txt.t(p, "Parry, roll and dash all cost stamina. That is the gold bar under your health, top left.",
                        "Parieren, Rollen und Dash kosten Ausdauer. Das ist die goldene Leiste unter deinem Leben, oben links."));
                lines.add(Txt.t(p, "It fills again by itself. Run it empty and you stand there winded for a moment.",
                        "Sie füllt sich von selbst wieder. Ist sie leer, stehst du einen Moment außer Atem da."));
                lines.add(Txt.t(p, "Dash once across the ring.", "Mach einen Dash quer durch den Ring."));
            }
            default -> {
            }
        }
        lines.replaceAll(line -> Txt.plainKeys(p, line));
        return lines;
    }

    private void wim(Player p, Session s) {
        if (s.step != Step.TALK_WIM) {
            say(p, Cast.WIM, List.of(Txt.t(p, "We sail when you're ready, and not a lesson sooner. Nobody sails to the mainland unprepared.",
                    "Wir segeln, wenn du so weit bist, und keine Lektion früher. Niemand segelt unvorbereitet zum Festland.")), List.of());
            return;
        }
        ensure(p, "simple_hoe");
        PetAccess pets = AetherServices.pets();
        boolean pet = pets != null && pets.petCount(p) > 0;
        String go = Txt.t(p, "Cast off!", "Leinen los!");
        String stay = Txt.t(p, "One more look around.", "Ich schau mich noch um.");
        say(p, Cast.WIM, List.of(
                Txt.t(p, "So you're the one who got my bell back! Captain Wim.",
                        "Du hast also meine Glocke zurückgeholt! Kapitän Wim."),
                pet ? Txt.t(p, "Journal, axe, pickaxe, hoe, armour, a booster you made yourself, your first tree node, a pet at your heel, and you can fight.",
                        "Journal, Axt, Spitzhacke, Hacke, Rüstung, ein selbst gebauter Booster, dein erster Baum-Knoten, ein Pet an deiner Seite, und kämpfen kannst du auch.")
                        : Txt.t(p, "Journal, axe, pickaxe, hoe, armour, a booster you made yourself, your first tree node, and you can fight.",
                        "Journal, Axt, Spitzhacke, Hacke, Rüstung, ein selbst gebauter Booster, dein erster Baum-Knoten, und kämpfen kannst du auch."),
                Txt.t(p, "That is what I call prepared.", "Das nenne ich vorbereitet."),
                Txt.t(p, "The mainland has work for every bit of it. And the island stays where it is: you are welcome back any day.",
                        "Auf dem Festland gibt es für alles davon Arbeit. Und die Insel bleibt, wo sie ist: Du bist jeden Tag wieder willkommen."),
                Txt.t(p, "Ready? Once we cast off, the next stop is Anker Harbour.",
                        "Bereit? Wenn wir ablegen, ist der nächste Halt Anker Harbour.")),
                List.of(new TalkAccess.Reply(go, NamedTextColor.GREEN, () -> {
                    if (of(p) == s && s.step == Step.TALK_WIM) {
                        enter(p, s, Step.DEPART);
                    }
                }, go), new TalkAccess.Reply(stay, NamedTextColor.GRAY, () -> say(p, Cast.WIM, List.of(Txt.t(p,
                        "Take your time. I'm not going anywhere without you.", "Lass dir Zeit. Ohne dich fahre ich nirgendwohin.")), List.of()), stay)));
    }

    // ------------------------------------------------------------------ a free visit: the island is simply open

    /** What the teachers say to somebody who has been through all of it: {EN, DE} thoughts, one per click. */
    private static final Map<String, String[][]> VISITOR = Map.of(
            Cast.TOLLY, new String[][] {
                    {"Back again, {player}? The bell still remembers you.", "Wieder da, {player}? Die Glocke erinnert sich noch an dich."},
                    {"Every morning somebody new wakes up here. I get to say psst to all of them.",
                            "Jeden Morgen wacht hier jemand Neues auf. Ich darf zu allen psst sagen."}},
            Cast.ODA, new String[][] {
                    {"Welcome back to Morningbell, {player}. Walk where you like: the island is yours for the day.",
                            "Willkommen zurück auf Morningbell, {player}. Geh, wohin du magst: Die Insel gehört dir für den Tag."},
                    {"The lessons, once more, from the first bell? On the mainland, /tutorial replay starts them with empty pockets.",
                            "Die Lektionen noch einmal, von der ersten Glocke an? Auf dem Festland startet /tutorial replay sie mit leeren Taschen."}},
            Cast.BURR, new String[][] {
                    {"My workbench is yours. And the oaks grow back, so help yourself.",
                            "Meine Werkbank gehört dir. Und die Eichen wachsen nach, also bedien dich."}},
            Cast.GRETT, new String[][] {
                    {"The pit is open. Stone and coal, as much as you can carry.",
                            "Die Grube ist offen. Stein und Kohle, so viel du tragen kannst."}},
            Cast.ANSEL, new String[][] {
                    {"The anvil is always here. Boosters go in, boosters come out.",
                            "Der Amboss ist immer hier. Booster rein, Booster raus."}},
            Cast.HOB, new String[][] {
                    {"The wheat field by the lane is yours to cut. Bring a hoe: it grows back while you watch.",
                            "Das Weizenfeld am Weg gehört dir. Bring eine Hacke mit: Es wächst nach, während du zusiehst."}},
            Cast.WREN, new String[][] {
                    {"The wild ones are all over the island: rabbits in my meadow, squirrels in Burr's wood, a fox if you are quiet.",
                            "Die Wilden sind auf der ganzen Insel: Kaninchen auf meiner Wiese, Eichhörnchen in Burrs Wald, ein Fuchs, wenn du leise bist."},
                    {"Out of spheres? Coal and planks at any workbench.",
                            "Keine Spheren mehr? Kohle und Bretter an jeder Werkbank."}});

    private void visitorTalk(Player p, Session s, String id, Cast.Member member) {
        switch (id) {
            case Cast.HILDE -> {
                boolean running = s.sparring && hasGolem(p);
                String golem = running ? Txt.t(p, "Enough for today.", "Genug für heute.")
                        : Txt.t(p, "A round with the dummy.", "Eine Runde mit der Puppe.");
                String clanger = Txt.t(p, "Old Clanger again.", "Noch mal Old Clanger.");
                say(p, Cast.HILDE, List.of(Txt.t(p, "Back for more, {player}? The ring is yours.",
                                "Zurück für mehr, {player}? Der Ring gehört dir.")),
                        List.of(new TalkAccess.Reply(golem, NamedTextColor.GREEN, () -> spar(p, s), golem),
                                new TalkAccess.Reply(clanger, NamedTextColor.GOLD, () -> askForClanger(p, s), clanger)));
            }
            case Cast.WIM -> {
                String go = Txt.t(p, "Take me back.", "Bring mich zurück.");
                String stay = Txt.t(p, "Not yet.", "Noch nicht.");
                say(p, Cast.WIM, List.of(Txt.t(p, "Back to the mainland, {player}? The ferry is ready when you are.",
                                "Zurück aufs Festland, {player}? Die Fähre ist bereit, wenn du es bist.")),
                        List.of(new TalkAccess.Reply(go, NamedTextColor.GREEN, () -> {
                            if (of(p) == s) {
                                leave(p);
                            }
                        }, go), new TalkAccess.Reply(stay, NamedTextColor.GRAY, () -> say(p, Cast.WIM, List.of(Txt.t(p,
                                "Take your time. The island is in no hurry.", "Lass dir Zeit. Die Insel hat es nicht eilig.")), List.of()), stay)));
            }
            default -> {
                String[][] lines = VISITOR.get(id);
                if (lines != null) {
                    thoughts(p, s, id, lines);
                } else if (member != null && !member.teacher()) {
                    smallTalk(p, s, member);
                }
            }
        }
    }

    /** A visitor asks Hilde for the golem (or sends it home again). */
    private void spar(Player p, Session s) {
        if (of(p) != s || !s.free) {
            return;
        }
        if (s.sparring && hasGolem(p)) {
            clearGolem(p);
            s.sparring = false;
            react(p, Cast.HILDE, Txt.t(p, "Good work. The ring is here whenever you like.",
                    "Gute Arbeit. Der Ring ist da, wann immer du willst."));
            return;
        }
        Location ring = isle.marks().at(isle.world(), "drill_center");
        if (ring != null && !near(p, ring, 14.0)) {
            react(p, Cast.HILDE, Txt.t(p, "Into the ring first, {player}. Then talk to me again.",
                    "Erst in den Ring, {player}. Dann sprich mich noch mal an."));
            return;
        }
        if (p.getGameMode() == GameMode.CREATIVE) {
            p.sendMessage(Txt.t(p, "§e✦ §7In creative mode the combat kit (parry, roll) is switched off. §f/gamemode survival §7first.",
                    "§e✦ §7Im Kreativmodus ist das Kampf-Kit (Parieren, Rollen) aus. Erst §f/gamemode survival§7."));
            return;
        }
        // the same straw dummy as in the lesson, in the middle of the ring, with the whole pattern (Robb 2026-12-04:
        // a plain iron golem beside the player stood inside the straw dummy)
        if (!sparDummy(p, ring)) {
            Txt.actionBar(p, Txt.t(p, "§7Step into the ring: the dummy needs open ground",
                    "§7Tritt in den Ring: Die Puppe braucht freien Boden"));
            return;
        }
        s.sparring = true;
        react(p, Cast.HILDE, Txt.plainKeys(p, Txt.t(p, "Yellow '!' is a jab: {swap}. Red '!!' is a slam: {sneak} and {jump}. Show me.",
                "Gelbes '!' ist ein Stoß: {swap}. Rotes '!!' ist ein Hieb: {sneak} und {jump}. Zeig's mir.")));
    }

    /** A visitor wants Old Clanger again: he lies on the Flat until they come down. */
    private void askForClanger(Player p, Session s) {
        if (of(p) != s || !s.free) {
            return;
        }
        s.rematch = true;
        s.bossHp = -1.0;
        react(p, Cast.HILDE, Txt.t(p, "He is back on the Flat, sulking in his bell. Down the path behind my tower.",
                "Er liegt wieder im Watt und schmollt in seiner Glocke. Den Pfad hinter meinem Turm hinab."));
    }

    private void visitWatch(Player p, Session s) {
        if (s.rematch && !isle.boss().has(p)) {
            Location arena = isle.marks().at(isle.world(), "arena");
            if (arena != null && near(p, arena, isle.marks().radius("arena", 13.0) + 1.0)) {
                isle.boss().begin(p, s);
            }
        }
        if (s.sparring && !hasGolem(p)) {
            // walked off: the golem goes home
            clearGolem(p);
            s.sparring = false;
        }
    }

    /**
     * The isle stands in for the harbour's first quests, so the Journal's path must not send a newcomer to people
     * who are not here ("Bring Egon ten oak logs"): while a lesson runs, those count as done as far as the isle
     * has taught them. The real files are written when the ferry casts off ({@link #graduate}).
     */
    boolean stoodIn(Player p, String questId) {
        Session s = of(p);
        if (s == null || s.free || questId == null) {
            return false;
        }
        return switch (questId.toLowerCase(java.util.Locale.ROOT)) {
            // "Arrived": the first tools and the Journal are the isle's own
            case "gather_wood" -> true;
            case "lesson_boost" -> s.step.ordinal() > Step.SOCKET.ordinal();
            default -> false;
        };
    }

    // ------------------------------------------------------------------ the short way for those who know it

    private void offerSkip(Player p, Session s) {
        String yes = Txt.t(p, "Straight to the ferry.", "Direkt zur Fähre.");
        String no = Txt.t(p, "I'll walk it again.", "Ich laufe es noch mal.");
        say(p, Cast.ODA, List.of(Txt.t(p, "So you have rung this bell before. Then the island need not hold you: the ferry takes you as you are. Or walk it once more.",
                        "Du hast diese Glocke also schon einmal geläutet. Dann muss die Insel dich nicht aufhalten: Die Fähre nimmt dich, wie du bist. Oder lauf den Weg noch einmal.")),
                List.of(new TalkAccess.Reply(yes, NamedTextColor.GOLD, () -> skip(p, s), yes),
                        new TalkAccess.Reply(no, NamedTextColor.GRAY, () -> say(p, Cast.ODA, List.of(Txt.t(p,
                                "Then open your Journal, and follow the arrows.", "Dann schlag dein Journal auf und folge den Pfeilen.")), List.of()), no)));
    }

    /** A returning player takes the short way: everything the lessons hand out, then the pier. */
    void skip(Player p, Session s) {
        if (of(p) != s) {
            return;
        }
        s.skipping = true;
        packKit(plugin, p, s.seen, !s.guest);
        TutorialStore.Entry entry = plugin.store().get(p.getUniqueId());
        remember(entry, s);
        entry.skipped = true;
        plugin.store().save(p.getUniqueId(), entry);
        enter(p, s, Step.TALK_WIM);
        Location pier = isle.marks().at(isle.world(), "pier_head");
        if (pier != null) {
            p.teleport(pier);
        }
        Guide.toast(p, Txt.t(p, "The short way", "Der kurze Weg"),
                Txt.t(p, "§7Your kit is packed. Captain Wim is waiting.", "§7Deine Ausrüstung ist gepackt. Kapitän Wim wartet."), null);
    }

    // ------------------------------------------------------------------ what other plugins report

    void onUsed(Player p, String target) {
        Session s = of(p);
        if (s == null || target == null) {
            return;
        }
        switch (target.toUpperCase(java.util.Locale.ROOT)) {
            case "AETHERION_MANAGER" -> {
                if (s.step == Step.OPEN_JOURNAL) {
                    s.progress(now());
                    s.seen.add("journal");
                    taskDone(p, s, Step.TALK_BURR);
                    Guide.toast(p, Txt.t(p, "Journal", "Journal"),
                            Txt.t(p, "§7Everything you learn is in here.", "§7Hier steht alles, was du lernst."),
                            Txt.t(p, "Close it and follow the arrows down to Burr", "Schließ es und folge den Pfeilen hinab zu Burr"));
                }
            }
            case "APPLY_BOOSTER" -> {
                if (s.step == Step.SOCKET) {
                    s.progress(now());
                    s.seen.add("boosters");
                    taskDone(p, s, Step.TALK_HOB);
                    react(p, Cast.ANSEL, Txt.t(p, "Now that has a bite. Next the Downs: through the village and out the west lane. Hob has a hoe for you.",
                            "Jetzt hat das Biss. Als Nächstes die Downs: durchs Dorf und den Weg nach Westen raus. Hob hat eine Hacke für dich."));
                    Guide.card(p, Txt.t(p, "LEARNT", "GELERNT"), Txt.t(p, "Boosters", "Booster"),
                            List.of(Txt.t(p, "§7Nine of one material, pressed at a workbench: a booster.", "§7Neun Stück eines Materials, an der Werkbank gepresst: ein Booster."),
                                    Txt.t(p, "§7At an anvil: gear on the seal, booster into a slot.", "§7Am Amboss: Teil aufs Siegel, Booster in einen Platz."),
                                    Txt.t(p, "§7They come out again with one click.", "§7Mit einem Klick kommen sie wieder raus.")),
                            null, Txt.t(p, "Next: Hob on the Downs", "Als Nächstes: Hob auf den Downs"), "§c");
                }
            }
            case "PET_CATCH" -> {
                if (s.step == Step.CATCH_PET || s.step == Step.CRAFT_SPHERE) {
                    caught(p, s);
                }
            }
            case "AETHER_PET" -> {
                if (s.step == Step.EQUIP_PET) {
                    petOut(p, s);
                }
            }
            case "PET_TREAT" -> {
                if (s.step == Step.FEED_PET || s.step == Step.EQUIP_PET) {
                    fed(p, s);
                }
            }
            case "AETHER_SKILL" -> {
                if (s.step == Step.TALENT) {
                    s.progress(now());
                    taskDone(p, s, Step.DRILL_FINISHER);
                    drillBegins(p, s);
                }
            }
            case "COMBAT_PARRY" -> {
                if (s.step == Step.DRILL_PARRY) {
                    s.progress(now());
                    if (++s.a < PARRY_GOAL) {
                        react(p, Cast.HILDE, Txt.t(p, "Turned aside! Once more.", "Abgelenkt! Noch einmal."));
                    } else {
                        taskDone(p, s, Step.DRILL_ROLL);
                        drillBegins(p, s);
                    }
                } else if (s.sparring || s.step == Step.FIGHT_RESTLESS) {
                    Txt.actionBar(p, Txt.t(p, "§a✔ Parried", "§a✔ Pariert"));
                }
            }
            case "COMBAT_DODGE" -> {
                if (s.step == Step.DRILL_ROLL) {
                    s.progress(now());
                    if (++s.a < ROLL_GOAL) {
                        react(p, Cast.HILDE, Txt.t(p, "That is the roll! Once more.", "Das ist die Rolle! Noch einmal."));
                    } else {
                        taskDone(p, s, Step.DRILL_DASH);
                        drillBegins(p, s);
                    }
                } else if (s.sparring || s.step == Step.FIGHT_RESTLESS) {
                    Txt.actionBar(p, Txt.t(p, "§a✔ Rolled through", "§a✔ Durchgerollt"));
                }
            }
            case "COMBAT_FINISHER" -> {
                isle.boss().finisher(p);
                if (s.step == Step.DRILL_FINISHER) {
                    s.progress(now());
                    taskDone(p, s, Step.DRILL_PARRY);
                    drillBegins(p, s);
                } else if (s.sparring || s.step == Step.FIGHT_RESTLESS) {
                    Txt.actionBar(p, Txt.t(p, "§a✔ Three full swings", "§a✔ Drei volle Schläge"));
                }
            }
            case "COMBAT_DASH" -> {
                if (s.step == Step.DRILL_DASH) {
                    s.progress(now());
                    clearGolem(p);
                    if (isle.graveyard().open()) {
                        taskDone(p, s, Step.FIGHT_RESTLESS);
                        react(p, Cast.HILDE, Txt.t(p, "Good. But straw forgives. The old graveyard, down the lane to the lighthouse: the dead there don't rest. Put four of them back, recruit.",
                                "Gut. Aber Stroh verzeiht alles. Der alte Friedhof, den Weg zum Leuchtturm hinab: Die Toten dort ruhen nicht. Bring vier von ihnen zur Ruhe, Rekrut."));
                        Guide.note(p, Txt.t(p, "Real monsters", "Echte Monster"),
                                List.of(Txt.t(p, "§7Everything the dummy taught works on them too.", "§7Alles von der Puppe wirkt auch bei ihnen."),
                                        Txt.t(p, "§7They give no sign: §fparry §7just before the blow lands.", "§7Sie zeigen kein Zeichen: §fparier§7, kurz bevor der Schlag sitzt.")),
                                Txt.t(p, "Next: the old graveyard", "Als Nächstes: der alte Friedhof"));
                    } else {
                        taskDone(p, s, Step.GO_FLAT);
                        trained(p, Txt.t(p, "That is how you fight here. One thing left, recruit: the harbour bell is gone. Something on the Flat is wearing it.",
                                "So kämpft man hier. Eins noch, Rekrut: Die Hafenglocke ist weg. Unten im Watt trägt sie jemand spazieren."));
                    }
                }
            }
            default -> {
            }
        }
    }

    /** One of the graveyard's dead fell to this player (see {@link Graveyard}). */
    void restlessFell(Player p) {
        Session s = of(p);
        if (s == null || s.step != Step.FIGHT_RESTLESS) {
            return;
        }
        s.progress(now());
        if (++s.a < Graveyard.GOAL) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, SoundCategory.PLAYERS, 0.4f, 1.2f);
            return;
        }
        isle.graveyard().clear(p);
        taskDone(p, s, Step.GO_FLAT);
        trained(p, Txt.t(p, "Now you are ready. One thing left, recruit: the harbour bell is gone. Something on the Flat is wearing it.",
                "Jetzt bist du so weit. Eins noch, Rekrut: Die Hafenglocke ist weg. Unten im Watt trägt sie jemand spazieren."));
    }

    /** The fighting lessons are over: what Hilde says about the bell, and the card that sums up how one fights here. */
    private void trained(Player p, String line) {
        react(p, Cast.HILDE, line);
        Guide.card(p, Txt.t(p, "LEARNT", "GELERNT"), Txt.t(p, "How you fight here", "So kämpfst du hier"),
                List.of(Txt.t(p, "§fFull swings §7hit hard. Three in a row: a finisher.", "§fVolle Schläge §7treffen hart. Drei hintereinander: ein Finisher."),
                        Txt.plainKeys(p, Txt.t(p, "§eYellow !§7: parry with §f{swap}", "§eGelbes !§7: parieren mit §f{swap}")),
                        Txt.plainKeys(p, Txt.t(p, "§cRed !!§7: roll with §f{sneak} §7+ §f{jump}", "§cRotes !!§7: rollen mit §f{sneak} §7+ §f{jump}")),
                        Txt.plainKeys(p, Txt.t(p, "§7Dash: §f{sprint}§7, then §f{sneak}§7. All of it costs §6stamina§7.", "§7Dash: §f{sprint}§7, dann §f{sneak}§7. Alles kostet §6Ausdauer§7."))),
                null, Txt.t(p, "Next: down to the Flat", "Als Nächstes: hinunter aufs Watt"), "§a");
    }

    void onCrafted(Player p, String target, int amount) {
        Session s = of(p);
        if (s == null || target == null) {
            return;
        }
        String id = target.toLowerCase(java.util.Locale.ROOT);
        if (s.step == Step.CRAFT_PICKAXE && id.equals("simple_pickaxe")) {
            s.progress(now());
            taskDone(p, s, Step.TALK_GRETT);
            react(p, Cast.BURR, Txt.t(p, "Not bad for a first one! Grett at the quarry will put it to work: over the bridge by the waterfall, down the stair.",
                    "Nicht schlecht fürs erste Mal! Grett im Steinbruch gibt ihr Arbeit: über die Brücke am Wasserfall, die Treppe hinab."));
            Guide.card(p, Txt.t(p, "LEARNT", "GELERNT"), Txt.t(p, "Crafting", "Bauen"),
                    List.of(Txt.t(p, "§7Any workbench opens the crafting grid.", "§7Jede Werkbank öffnet das Baufeld."),
                            Txt.t(p, "§7The Recipe Book in your Journal knows every shape.", "§7Das Rezeptbuch im Journal kennt jede Form.")),
                    null, Txt.t(p, "Next: Grett at the quarry", "Als Nächstes: Grett im Steinbruch"), "§6");
            return;
        }
        if (s.step == Step.CRAFT_MINING_PICK && id.equals("mining_pickaxe")) {
            s.progress(now());
            taskDone(p, s, Step.MINE_COPPER);
            react(p, Cast.GRETT, Txt.t(p, "Fourteen! That takes copper: the orange-green stone under the crane.",
                    "Vierzehn! Die schafft Kupfer: der orange-grüne Stein unterm Kran."));
            Guide.card(p, Txt.t(p, "LEARNT", "GELERNT"), Txt.t(p, "Mining Power", "Abbaukraft"),
                    List.of(Txt.t(p, "§7Every ore needs it: coal §f8§7, copper §f14§7, iron §f24§7.", "§7Jedes Erz braucht sie: Kohle §f8§7, Kupfer §f14§7, Eisen §f24§7."),
                            Txt.t(p, "§7Your pickaxe and your Mining Armour add up.", "§7Spitzhacke und Bergbau-Rüstung zählen zusammen."),
                            Txt.t(p, "§7The Journal has a workbench of its own.", "§7Das Journal hat eine eigene Werkbank.")),
                    null, Txt.t(p, "Next: copper under the crane", "Als Nächstes: Kupfer unterm Kran"), "§7");
            return;
        }
        if (s.step == Step.CRAFT_MINING_CHEST && id.equals("mining_chestplate")) {
            s.progress(now());
            taskDone(p, s, Step.BREAK_IRON);
            react(p, Cast.GRETT, Txt.t(p, "Put it on, then back to the iron. Fourteen and ten make twenty-four.",
                    "Zieh sie an, dann zurück ans Eisen. Vierzehn und zehn macht vierundzwanzig."));
            return;
        }
        if (s.step == Step.CRAFT_SPHERE && id.startsWith("catch_sphere")) {
            sphereMade(p, s);
            return;
        }
        if (s.step == Step.BAKE_BISCUIT && id.equalsIgnoreCase(biscuitRecipe())) {
            biscuitBaked(p, s);
            return;
        }
        if (s.step == Step.CRAFT_BOOSTER && id.endsWith("_booster")) {
            boosterMade(p, s);
            return;
        }
        if (s.step == Step.CRAFT_ARMOR) {
            for (int i = 0; i < ARMOUR.length; i++) {
                if (ARMOUR[i].equals(id)) {
                    s.a |= 1 << i;
                    s.progress(now());
                    p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.35f, 1.5f);
                }
            }
            if (Integer.bitCount(s.a) >= 4) {
                taskDone(p, s, Step.WEAR_ARMOR);
                react(p, Cast.ANSEL, Txt.t(p, "A full set! Put it on, the stone chestplate instead of the copper one: Mining Armour is for the pit.",
                        "Ein ganzer Satz! Zieh ihn an, die Steinbrustplatte statt der aus Kupfer: Bergbau-Rüstung ist für die Grube."));
            }
        }
    }

    void onBroken(Player p, Material material, int amount) {
        Session s = of(p);
        if (s == null || s.free || material == null) {
            return;
        }
        String name = material.name();
        if (name.endsWith("_LOG") || name.endsWith("_WOOD")) {
            if (s.seen.add("skills-card")) {
                // the first skill XP of this character: say what just happened
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (p.isOnline() && of(p) == s) {
                        Guide.card(p, Txt.t(p, "LEARNT", "GELERNT"), Txt.t(p, "Skills", "Skills"),
                                List.of(Txt.t(p, "§7Everything you do trains its own skill:", "§7Alles, was du tust, trainiert seinen eigenen Skill:"),
                                        Txt.t(p, "§fwood §7→ Foraging, §fstone §7→ Mining, §ffights §7→ Combat.", "§fHolz §7→ Holzsammeln, §fStein §7→ Bergbau, §fKämpfe §7→ Kampf."),
                                        Txt.t(p, "§7Levels make you stronger and give points for your skill trees.", "§7Level machen dich stärker und bringen Punkte für deine Skill-Bäume."),
                                        Txt.t(p, "§7Your Journal's Skills page shows them all.", "§7Die Skills-Seite im Journal zeigt sie alle.")),
                                null, null, "§2");
                    }
                }, 50L);
            }
            if (s.step == Step.FELL_TREE && material != Material.OAK_LOG && material != Material.OAK_WOOD) {
                // a tree gives its own wood now: Burr's lesson is the oak, another tree does not count for it
                if (s.seen.add("not-oak")) {
                    react(p, Cast.BURR, Txt.t(p, "Good wood, but not oak. The oaks are the dark, rough trunks behind me.",
                            "Gutes Holz, aber keine Eiche. Die Eichen sind die dunklen, rauen Stämme hinter mir."));
                }
                return;
            }
            if (s.step == Step.FELL_TREE) {
                s.a += Math.max(1, amount);
                s.progress(now());
                if (s.a >= LOGS_GOAL) {
                    taskDone(p, s, Step.TRADE_BURR);
                    react(p, Cast.BURR, Txt.t(p, "That's a tree down! Bring the wood over here.", "Der liegt! Bring das Holz zu mir rüber."));
                }
            }
            return;
        }
        boolean iron = material == Material.IRON_ORE || material == Material.DEEPSLATE_IRON_ORE;
        if (s.step == Step.TRY_IRON && iron) {
            // the iron gave way at once: this player already has the Mining Power
            onIron(p, true);
            return;
        }
        if (s.step == Step.BREAK_IRON && iron) {
            s.progress(now());
            taskDone(p, s, Step.TALK_ANSEL);
            react(p, Cast.GRETT, Txt.t(p, "There it goes! Better ore, better gear: that is mining, here and on the mainland. Now your stone to Ansel.",
                    "Da bricht es! Besseres Erz, bessere Ausrüstung: So geht Bergbau, hier und auf dem Festland. Jetzt deinen Stein zu Ansel."));
            Guide.card(p, Txt.t(p, "LEARNT", "GELERNT"), Txt.t(p, "Mining", "Bergbau"),
                    List.of(Txt.t(p, "§7Coal → Mining Pickaxe → copper → Mining Armour → iron.", "§7Kohle → Bergbau-Spitzhacke → Kupfer → Bergbau-Rüstung → Eisen."),
                            Txt.t(p, "§7Every better ore makes the gear for the next one.", "§7Jedes bessere Erz macht die Ausrüstung fürs nächste.")),
                    null, Txt.t(p, "Next: Ansel at the forge", "Als Nächstes: Ansel in der Schmiede"), "§7");
            return;
        }
        if (s.step == Step.MINE_COPPER || s.step == Step.MINE) {
            // counted by what is in the pockets, not by the break (see pockets): the next beat picks it up
            s.progress(now());
        }
    }

    /**
     * Stone, coal, copper and wheat count by what the player has picked up (Robb 2026-12-05: "der zähler geht hoch
     * beim abbauen, nicht beim aufsammeln, und multiple drops werden nicht gezählt"). The number on the bar is what
     * is in the pockets right now, so a double drop counts double and an ear left on the ground does not count.
     * Called on the heartbeat (every ten ticks).
     */
    private void pockets(Player p, Session s) {
        switch (s.step) {
            case MINE -> {
                int stone = count(p, Material.COBBLESTONE) + count(p, Material.STONE);
                int coal = count(p, Material.COAL);
                if (stone > s.a || coal > s.b) {
                    s.progress(now());
                }
                s.a = stone;
                s.b = coal;
                if (s.a >= STONE_GOAL && s.b >= COAL_GOAL) {
                    taskDone(p, s, Step.TRY_IRON);
                    react(p, Cast.GRETT, Txt.t(p, "A good haul! Now hit the brown-spotted stone on the west wall. That's iron.",
                            "Ordentliche Ausbeute! Jetzt schlag auf den Stein mit den braunen Flecken an der Westwand. Das ist Eisen."));
                }
            }
            case MINE_COPPER -> {
                int copper = count(p, Material.COPPER_INGOT) + count(p, Material.RAW_COPPER);
                if (copper > s.a) {
                    s.progress(now());
                }
                s.a = copper;
                if (s.a >= COPPER_GOAL) {
                    taskDone(p, s, Step.CRAFT_MINING_CHEST);
                    react(p, Cast.GRETT, Txt.t(p, "Eight copper! Journal again: a Mining Chestplate.",
                            "Acht Kupfer! Noch mal ins Journal: eine Bergbau-Brustplatte."));
                }
            }
            case HARVEST -> {
                int wheat = count(p, Material.WHEAT);
                if (wheat > s.a) {
                    s.progress(now());
                }
                s.a = wheat;
                if (s.a >= WHEAT_GOAL) {
                    harvestDone(p, s);
                }
            }
            default -> {
            }
        }
    }

    /** Ripe wheat was cut on the lesson field ({@code ears} plants in one swing). */
    void onHarvested(Player p, int ears) {
        Session s = of(p);
        if (s == null || s.free || s.step != Step.HARVEST) {
            return;
        }
        // counted by the ears in the pockets (see pockets); a cut only shows the player is at it
        s.progress(now());
    }

    private void harvestDone(Player p, Session s) {
        taskDone(p, s, Step.TRADE_HOB);
        react(p, Cast.HOB, Txt.t(p, "That will do! Bring them over.", "Das reicht! Bring sie rüber."));
        Guide.card(p, Txt.t(p, "LEARNT", "GELERNT"), Txt.t(p, "Farming", "Ackerbau"),
                List.of(Txt.t(p, "§7Ripe crops are cut with a hoe, and they grow back.", "§7Reife Pflanzen schneidest du mit der Hacke, und sie wachsen nach."),
                        Txt.t(p, "§7The mainland has whole farms: wheat, carrots, potatoes and more.",
                                "§7Auf dem Festland gibt es ganze Farmen: Weizen, Karotten, Kartoffeln und mehr.")),
                null, Txt.t(p, "Next: bring Hob the wheat", "Als Nächstes: Bring Hob den Weizen"), "§2");
    }

    /** May this player cut the lesson field right now? (The house rules ask.) */
    boolean mayHarvest(Player p) {
        Session s = of(p);
        return s != null && (s.free || s.step.ordinal() >= Step.HARVEST.ordinal());
    }

    /**
     * The player tried the iron. The first pickaxe is too weak for it: that is the lesson ({@code bites} false, a
     * refused swing, {@code s.a} 1). Whoever already has the Mining Power (the Mining Pickaxe and copper armour, made
     * on the island before this step) breaks it ({@code bites} true, from {@link #onBroken}, {@code s.a} 2), and
     * Grett says how that worked.
     */
    void onIron(Player p, boolean bites) {
        Session s = of(p);
        if (s != null && s.step == Step.BREAK_IRON && !bites && now() - s.lastCall > 20L * 4L) {
            s.lastCall = now();
            Txt.actionBar(p, wearsMiningChest(p)
                    ? Txt.t(p, "§7Not enough yet: §fMining Pickaxe §7in hand, §fMining Chestplate §7on", "§7Noch zu wenig: §fBergbau-Spitzhacke §7in die Hand, §fBergbau-Brustplatte §7an")
                    : Txt.t(p, "§7Put the §fMining Chestplate §7on first: 14 + 10 = 24", "§7Zieh erst die §fBergbau-Brustplatte §7an: 14 + 10 = 24"));
            return;
        }
        if (s == null || s.step != Step.TRY_IRON || s.a > 0) {
            return;
        }
        s.a = bites ? 2 : 1;
        s.progress(now());
        if (bites) {
            react(p, Cast.GRETT, Txt.t(p, "Well, look at that! It gave way. Come here a moment.",
                    "Na sieh mal an! Es hat nachgegeben. Komm mal kurz her."));
            return;
        }
        p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.4f, 0.7f);
        react(p, Cast.GRETT, Txt.t(p, "Ha! Didn't budge, did it? Come here, I'll tell you why.",
                "Ha! Hat sich nicht gerührt, was? Komm her, ich sag dir, warum."));
    }

    /** The boss is beaten (or was stood in for): on to the ferry. A visitor simply had their rematch. */
    void bossDone(Player p, Session s) {
        if (of(p) != s) {
            return;
        }
        if (s.free) {
            s.rematch = false;
            return;
        }
        taskDone(p, s, Step.TALK_WIM);
    }

    /** The player walked off the Flat in the middle of it: the bell waits there for them. */
    void retreat(Player p, Session s) {
        if (of(p) == s && s.step == Step.BOSS) {
            enter(p, s, Step.GO_FLAT);
        }
    }

    /**
     * Once Old Clanger has carried it home, the harbour bell hangs in its frame again. For this player only (the
     * next newcomer still finds the frame empty), so it is shown again whenever they come near.
     */
    private void hangBell(Player p) {
        Location post = isle.marks().block(isle.world(), "bell_post");
        if (post == null || post.getWorld() != p.getWorld() || post.distanceSquared(p.getLocation()) > 80.0 * 80.0) {
            return;
        }
        try {
            p.sendBlockChange(post, Bukkit.createBlockData("minecraft:bell[attachment=ceiling,facing=north]"));
        } catch (IllegalArgumentException ignored) {
            // a server that names the bell's states differently: the frame stays as built
        }
    }

    // ------------------------------------------------------------------ the booster

    /** Ansel's shelf: every kind of booster and what it does, to look at (nothing is handed out there). */
    private void openBoosters(Player p, Session s) {
        try {
            isle.boosters().open(p);
        } catch (LinkageError | RuntimeException ex) {
            plugin.getLogger().warning("Booster shelf could not open: " + ex);
        }
    }

    private void saveFacts(Player p, Session s) {
        TutorialStore.Entry entry = plugin.store().get(p.getUniqueId());
        remember(entry, s);
        plugin.store().save(p.getUniqueId(), entry);
    }

    /** A booster lies in the player's pockets (any kind: a crafted one, or one staff handed over). */
    private static boolean hasBooster(Player p) {
        ItemFactoryAccess items = AetherServices.items();
        if (items == null) {
            return false;
        }
        for (ItemStack stack : p.getInventory().getContents()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            String id = items.itemId(stack);
            if (id != null && id.endsWith("_booster")) {
                return true;
            }
        }
        return false;
    }

    /** The lesson's booster without the workbench (staff jumps, a booster that went missing before the anvil). */
    private static void giveFirstBooster(Player p) {
        ItemFactoryAccess items = AetherServices.items();
        ItemStack made = items == null ? null : items.create(FIRST_BOOSTER);
        if (made != null) {
            give(p, made);
        }
    }

    /** The first booster is pressed: now it goes into the sword at the anvil. */
    private void boosterMade(Player p, Session s) {
        if (s.step != Step.CRAFT_BOOSTER) {
            return;
        }
        s.progress(now());
        s.seen.add("boosters");
        saveFacts(p, s);
        taskDone(p, s, Step.SOCKET);
        react(p, Cast.ANSEL, Txt.t(p, "That is a booster! Now it goes into your sword. The anvil behind me: right-click it.",
                "Das ist ein Booster! Jetzt kommt er in dein Schwert. Der Amboss hinter mir: Rechtsklick drauf."));
        Guide.toast(p, Txt.t(p, "Oak Booster", "Oak Booster"),
                Txt.t(p, "§7Nine of one thing make a booster.", "§7Neun von einer Sache ergeben einen Booster."),
                Txt.t(p, "The anvil: sword on the seal, booster below", "Der Amboss: Schwert aufs Siegel, Booster darunter"));
    }

    /**
     * A menu was closed. After the first look into the Journal, once: how to make menus smaller. A chest menu is as
     * big as the client's GUI scale makes it, and "Auto" makes a six-row page fill the screen top to bottom; the
     * server can neither see nor change that setting, so the island says where it is.
     */
    void menuClosed(Player p) {
        Session s = of(p);
        if (s == null || s.free || !s.seen.contains("journal") || !s.seen.add("gui-tip")) {
            return;
        }
        saveFacts(p, s);
        Spoken.line(p, Txt.t(p,
                "§8Tip: §7Does the book fill your whole screen? §fOptions §7› §fVideo Settings §7› §fGUI Scale§7: 2 or 3 makes every menu smaller.",
                "§8Tipp: §7Füllt das Buch deinen ganzen Bildschirm? §fOptionen §7› §fGrafikeinstellungen §7› §fGUI-Größe§7: 2 oder 3 macht alle Menüs kleiner."));
    }

    /** The short way and staff jumps: one booster without the page. */
    private void giveBoosterQuietly(Player p, Session s) {
        if (!s.seen.add("boosters")) {
            return;
        }
        saveFacts(p, s);
        try {
            isle.boosters().give(p);
        } catch (LinkageError | RuntimeException ignored) {
            // without Items there is no booster to hand out
        }
    }

    // ------------------------------------------------------------------ the first pet

    /** The Catch Sphere is made: a rabbit comes out on the meadow, and it is this player's to catch. */
    /** The Pet Biscuit is in the pockets: Hob sends the player on to Wren. */
    private void biscuitBaked(Player p, Session s) {
        if (s.step != Step.BAKE_BISCUIT) {
            return;
        }
        s.progress(now());
        taskDone(p, s, Step.TALK_WREN);
        react(p, Cast.HOB, Txt.t(p, "There, a Pet Biscuit! Keep it for your first pet. Wren has the sheep on the hillside above the village: back along the lane, the arrows lead you.",
                "Da, ein Pet Biscuit! Heb ihn für dein erstes Pet auf. Wren hütet die Schafe auf dem Hang über dem Dorf: den Weg zurück, die Pfeile führen dich."));
    }

    private void sphereMade(Player p, Session s) {
        if (s.step != Step.CRAFT_SPHERE) {
            return;
        }
        s.progress(now());
        taskDone(p, s, Step.CATCH_PET);
        if (s.step != Step.CATCH_PET) {
            return;
        }
        react(p, Cast.WREN, Txt.t(p, "That is a sphere! Now look: a rabbit, over there in the meadow west of my fold.",
                "Das ist eine Sphere! Jetzt schau: ein Kaninchen, da drüben auf der Wiese westlich von meinem Pferch."));
        say(p, Cast.WREN, catchLines(p), List.of());
    }

    private void spawnLessonPet(Player p, Session s) {
        PetAccess pets = AetherServices.pets();
        if (pets == null) {
            return;
        }
        if (s.lessonPet != null && pets.wildAlive(s.lessonPet)) {
            return;
        }
        Location meadow = isle.marks().at(isle.world(), "pet_meadow");
        if (meadow == null) {
            // an island built before the meadow had a name: a few steps beside Wren
            Location wren = isle.cast().spot(Cast.WREN);
            meadow = wren == null ? p.getLocation() : wren.clone().add(wren.getDirection().setY(0).normalize().multiply(6.0));
        }
        try {
            s.lessonPet = pets.spawnWild(meadow, LESSON_PET, "COMMON", p.getUniqueId(), true,
                    Math.max(2.0, isle.marks().radius("pet_meadow", 3.5)));
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("The lesson's rabbit could not be put out for " + p.getName() + ": " + ex);
            s.lessonPet = null;
        }
    }

    private void dropLessonPet(Session s) {
        if (s.lessonPet == null) {
            return;
        }
        PetAccess pets = AetherServices.pets();
        if (pets != null) {
            try {
                pets.removeWild(s.lessonPet);
            } catch (RuntimeException ignored) {
                // it was caught or is gone already
            }
        }
        s.lessonPet = null;
    }

    /** Twice a second during the catch: the rabbit is out there, the player has a sphere, a catch is noticed. */
    private void watchCatch(Player p, Session s, long tick) {
        PetAccess pets = AetherServices.pets();
        if (pets == null) {
            return;
        }
        if (pets.petCount(p) > 0) {
            caught(p, s);
            return;
        }
        if (s.lessonPet == null || !pets.wildAlive(s.lessonPet)) {
            // gone without a catch (its chunk dropped, something removed it): a new one comes out
            if (++s.b >= 4) {
                s.b = 0;
                s.lessonPet = null;
                spawnLessonPet(p, s);
            }
            return;
        }
        if (hasSphere(p)) {
            s.a = 0;
            return;
        }
        // no sphere in the pocket: thrown and on its way, in the middle of the catch, or thrown past the rabbit
        if (++s.a >= 20) {
            s.a = 0;
            giveSphere(p);
            react(p, Cast.WREN, Txt.t(p, "Missed? Here is another. Look straight at it, then right-click.",
                    "Daneben? Hier ist noch eine. Schau es genau an, dann Rechtsklick."));
        }
    }

    /** The first pet is caught: now it has to come out of the Journal. */
    private void caught(Player p, Session s) {
        if (s.step != Step.CATCH_PET && s.step != Step.CRAFT_SPHERE) {
            return;
        }
        s.progress(now());
        s.seen.add("first-pet");
        saveFacts(p, s);
        taskDone(p, s, Step.EQUIP_PET);
        react(p, Cast.WREN, Txt.t(p, "Caught! It is yours now. Open your Journal, then Pets: click it, then Equip Pet, and it walks with you.",
                "Gefangen! Jetzt gehört es dir. Öffne dein Journal, dann Pets: Klick es an, dann Equip Pet, und es läuft mit dir."));
    }

    /** The pet walks beside the player: one treat, and the lesson is done. */
    private void petOut(Player p, Session s) {
        if (s.step != Step.EQUIP_PET) {
            return;
        }
        s.progress(now());
        biscuitMakings(p);
        taskDone(p, s, Step.FEED_PET);
        react(p, Cast.WREN, hasTreat(p)
                ? Txt.t(p, "There it is! Now give it the Pet Biscuit: take it in your hand and right-click.",
                "Da ist es! Jetzt gib ihm den Pet Biscuit: Nimm ihn in die Hand und mach Rechtsklick.")
                : Txt.t(p, "There it is! Now bake it a Pet Biscuit from Hob's four ears: Recipe Book, AetherMobs.",
                "Da ist es! Jetzt back ihm einen Pet Biscuit aus Hobs vier Ähren: Rezeptbuch, AetherMobs."));
    }

    private void fed(Player p, Session s) {
        if (s.step != Step.FEED_PET && s.step != Step.EQUIP_PET) {
            return;
        }
        s.progress(now());
        taskDone(p, s, Step.OPEN_LEX);
        react(p, Cast.WREN, Txt.t(p, "Look at that, it likes you! One last thing: your Aetherlex.",
                "Sieh mal an, es mag dich! Eins noch: dein Aetherlex."));
        say(p, Cast.WREN, lexLines(p), List.of());
    }

    /** The player opened the Aetherlex (the house rules saw the page open). */
    void onLex(Player p) {
        Session s = of(p);
        if (s == null || s.step != Step.OPEN_LEX) {
            return;
        }
        s.progress(now());
        taskDone(p, s, Step.TALK_HILDE);
        react(p, Cast.WREN, Txt.t(p, "There: your rabbit, the first entry. The mainland has dozens more. Hilde at the Old Watch is next, your friend comes along.",
                "Da: dein Kaninchen, der erste Eintrag. Auf dem Festland gibt es Dutzende mehr. Als Nächstes Hilde an der Alten Wacht, dein Freund kommt mit."));
        giftSpheres(p, s);
        Guide.card(p, Txt.t(p, "LEARNT", "GELERNT"), Txt.t(p, "Pets", "Pets"),
                List.of(Txt.t(p, "§7Wild pets are caught with a Catch Sphere.", "§7Wilde Pets fängst du mit einer Catch Sphere."),
                        Txt.t(p, "§7Your pet walks with you, helps you and levels up. Treats speed that up.",
                                "§7Dein Pet läuft mit dir, hilft dir und steigt im Level. Leckerlis beschleunigen das."),
                        Txt.t(p, "§7The Aetherlex lists every kind and where it lives.", "§7Das Aetherlex führt jede Art auf und wo sie lebt."),
                        Txt.t(p, "§7More spheres: coal and planks at any workbench.", "§7Mehr Spheren: Kohle und Bretter an jeder Werkbank.")),
                null, Txt.t(p, "Next: Hilde at the Old Watch", "Als Nächstes: Hilde an der Alten Wacht"), "§d");
    }

    private static boolean hasSphere(Player p) {
        PetAccess pets = AetherServices.pets();
        for (ItemStack stack : p.getInventory().getContents()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            if (pets != null ? pets.isCatchSphere(stack) : stack.getType() == Material.SNOWBALL) {
                return true;
            }
        }
        return false;
    }

    private static void giveSphere(Player p) {
        PetAccess pets = AetherServices.pets();
        if (pets == null) {
            return;
        }
        try {
            ItemStack sphere = pets.catchSphere("common");
            if (sphere != null && !sphere.getType().isAir()) {
                sphere.setAmount(1);
                give(p, sphere);
            }
        } catch (RuntimeException ignored) {
            // no spheres on this server
        }
    }

    /** Any pet treat in the pockets (the baked Pet Biscuit counts). */
    private static boolean hasTreat(Player p) {
        PetAccess pets = AetherServices.pets();
        if (pets == null) {
            return false;
        }
        for (ItemStack stack : p.getInventory().getContents()) {
            if (stack != null && !stack.getType().isAir() && pets.isPetTreat(stack)) {
                return true;
            }
        }
        return false;
    }

    private static String biscuitRecipe() {
        PetAccess pets = AetherServices.pets();
        return pets == null ? "pet_biscuit" : pets.petBiscuitRecipe();
    }

    /** Hob's four ears stay in the pockets until the Pet Biscuit is baked (topped up when they went missing). */
    private void biscuitMakings(Player p) {
        if (AetherServices.pets() == null || hasTreat(p)) {
            return;
        }
        topUp(p, Material.WHEAT, BISCUIT_WHEAT);
    }

    private static boolean holdsHoe(Player p) {
        Material hand = p.getInventory().getItemInMainHand().getType();
        return org.bukkit.Tag.ITEMS_HOES.isTagged(hand);
    }

    // ------------------------------------------------------------------ the ferry leaves

    private static final String[] SPINE = {"welcome_aboard", "gather_wood", "lesson_manager", "lesson_boost", Notes.DRILL_QUEST};

    /**
     * The ferry has cast off. For a newcomer the island now stands for the harbour's old orientation: its lessons
     * are filed as done, and the stamp that kept the harbour's welcome quiet here is lifted, so Miss Ledger's own
     * stamp is the first thing the mainland gives them. A visitor leaves nothing behind.
     *
     * <p>Lark's pet quest on the mainland is left open on purpose: it is not on the way any more (the orientation
     * counts as done without it), but whoever looks him up gets a first catch on the mainland and his reward.
     */
    void graduate(Player p, Session s) {
        UUID id = p.getUniqueId();
        TutorialStore.Entry entry = plugin.store().get(id);
        entry.finished = System.currentTimeMillis();
        entry.seconds += Math.max(0L, (entry.finished - s.joinedAtMs) / 1000L);
        s.joinedAtMs = entry.finished;
        entry.step = Step.DONE.name();
        if (s.guest) {
            entry.state = TutorialStore.State.DONE;
            entry.guest = false;
            plugin.store().save(id, entry);
            return;
        }
        entry.state = TutorialStore.State.GRADUATING;
        entry.completedOnce = true;
        plugin.store().save(id, entry);
        fileLessons(plugin, id, p.getName());
        plugin.getLogger().info("[Morningbell] " + p.getName() + " sails after " + (entry.seconds / 60L) + " min "
                + (entry.seconds % 60L) + " s" + (entry.skipped ? " (the short way)" : "") + ", stumbles: " + entry.deaths);
    }

    /** The island's lessons filed as done in Quests (the harbour's old orientation spine), for a graduate. */
    public static void fileLessons(TutorialPlugin plugin, UUID id, String name) {
        try {
            de.aetherion.quests.AetherionQuests quests = de.aetherion.quests.AetherionQuests.getInstance();
            if (quests != null && quests.getPlayerQuestStorage() != null) {
                for (String quest : SPINE) {
                    quests.getPlayerQuestStorage().saveQuest(id, quest, de.aetherion.quests.model.QuestState.COMPLETED);
                }
                // The stamp stays (2026-11-29): the mainland no longer sends graduates to Miss Ledger for paperwork.
                quests.getPlayerQuestStorage().markStarterKit(id, "tutorial_graduation");
                if (quests.getQuestManager() != null) {
                    quests.getQuestManager().forgetPlayer(id);
                }
            }
        } catch (LinkageError | RuntimeException ex) {
            plugin.getLogger().warning("Could not file the island as done for " + name + ": " + ex);
        }
    }

    /**
     * Staff (the dev menu's "Tutorial Done", {@code /morningbell done}): this player's Morningbell is over now. The
     * short way's kit and unlocks, filed as done, and the ferry to the main world (which plays the arrival as for
     * any graduate). Null when no lesson runs for them here (the caller then files the store entry itself).
     */
    public String finishNow(Player p) {
        Session s = of(p);
        if (s == null || s.free) {
            return null;
        }
        isle.scenes().abort(p, s);
        isle.boss().abort(p);
        clearGolem(p);
        skip(p, s);
        graduate(p, s);
        if (!plugin.toMain(p, Txt.t(p, "§e✦ §7Morningbell done. To the mainland…", "§e✦ §7Morningbell erledigt. Aufs Festland…"))) {
            stranded(p, s);
            return "filed as done, but the main world did not take them: they wait on the pier";
        }
        return "finished: kit packed, lessons filed, on the ferry to the main world";
    }

    /** The crossing never happened (the main world is closed): the player is back on the pier, Wim waits. */
    void stranded(Player p, Session s) {
        UUID id = p.getUniqueId();
        TutorialStore.Entry entry = plugin.store().get(id);
        entry.state = TutorialStore.State.IN_PROGRESS;
        if (s.guest) {
            entry.guest = true;
        } else {
            try {
                de.aetherion.quests.AetherionQuests quests = de.aetherion.quests.AetherionQuests.getInstance();
                if (quests != null && quests.getPlayerQuestStorage() != null) {
                    quests.getPlayerQuestStorage().markStarterKit(id, "tutorial_graduation");
                }
            } catch (LinkageError | RuntimeException ignored) {
                // Quests is not here: nothing to keep quiet
            }
        }
        plugin.store().save(id, entry);
        s.step = Step.TALK_WIM;
        enter(p, s, Step.TALK_WIM);
        Spoken.line(p, Txt.t(p, "§3Captain Wim§8: §fFog on the crossing. We wait a moment, then try again: talk to me when you are ready.",
                "§3Kapitän Wim§8: §fNebel auf der Überfahrt. Wir warten kurz und versuchen es dann noch mal: Sprich mich an, wenn du so weit bist."));
    }

    // ------------------------------------------------------------------ the golem

    /** A weapon in the main hand (the kit's dash, roll and parry ask for one); true when Items is too old to say. */
    private static boolean armed(Player p) {
        try {
            return de.aetherion.items.combat.system.CombatSystem.holdsWeapon(p);
        } catch (LinkageError | RuntimeException older) {
            return true;
        }
    }

    /** The objective while the drill waits for a weapon in the hand (2026-12-06: Ben at the roll, Theo at the dash). */
    private static String swordInHand(Player p) {
        return Txt.t(p, "Take your §esword §fin your hand §7(not the pickaxe)", "Nimm dein §eSchwert §fin die Hand §7(nicht die Spitzhacke)");
    }

    private boolean sparDummy(Player p, Location ring) {
        if (ring == null) {
            return spawnGolem(p);
        }
        try {
            return de.aetherion.items.combat.system.CombatSystem.drillGolem(p, ring, "pattern", true);
        } catch (LinkageError | RuntimeException older) {
            return spawnGolem(p);
        }
    }

    private boolean spawnGolem(Player p) {
        try {
            return de.aetherion.items.combat.system.CombatSystem.drillGolem(p);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /** What the golem does in a drill: it stands still for the swings and the dash, jabs for the parry, slams for the roll. */
    private static String golemMode(Step step) {
        return switch (step) {
            case DRILL_PARRY -> "jab";
            case DRILL_ROLL -> "slam";
            default -> "idle";
        };
    }

    /**
     * Hilde's golem for this drill: in the middle of the ring (the arrow hangs over it), doing the one thing the
     * drill is about. A golem that already stands there only changes what it does.
     */
    private boolean golem(Player p, Step step) {
        String mode = golemMode(step);
        try {
            if (hasGolem(p) && de.aetherion.items.combat.system.CombatSystem.drillMode(p, mode)) {
                return true;
            }
            Location centre = isle.marks().at(isle.world(), "drill_center");
            try {
                // the straw dummy on its post (2026-12-04): the same drill, in a body that reads as training
                return de.aetherion.items.combat.system.CombatSystem.drillGolem(p, centre, mode, true);
            } catch (LinkageError older) {
                return de.aetherion.items.combat.system.CombatSystem.drillGolem(p, centre, mode);
            }
        } catch (LinkageError | RuntimeException ex) {
            // an older combat kit: its golem beside the player, with its own pattern
            return spawnGolem(p);
        }
    }

    /** While a lesson is about hitting, the ring at the crosshair is up even before the first blow. */
    private static void swingRing(Player p) {
        try {
            de.aetherion.items.combat.system.CombatSystem.showSwingRing(p, 40);
        } catch (LinkageError | RuntimeException ignored) {
            // a combat kit without the ring: the attack bar under the crosshair says it
        }
    }

    /** A drill has just begun: the golem is set to it, and Hilde explains it in full if the player stands with her. */
    private void drillBegins(Player p, Session s) {
        if (!s.step.drill()) {
            return;
        }
        say(p, Cast.HILDE, drillLines(p, s.step, true), List.of());
    }

    private boolean hasGolem(Player p) {
        try {
            return de.aetherion.items.combat.system.CombatSystem.hasGolem(p, 16.0);
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    /** Whatever stands against this player in a lesson goes: the dummy in the ring, the graveyard's dead. */
    private void clearGolem(Player p) {
        isle.graveyard().clear(p);
        try {
            de.aetherion.items.combat.system.CombatSystem.clearGolem(p);
        } catch (LinkageError | RuntimeException ignored) {
            // no combat kit here
        }
    }

    // ------------------------------------------------------------------ talking

    /**
     * A beat in the speaker's bubble (the lines queue, the chips come after the last one). In classic chat mode,
     * or when the player stands too far away, the same lines go to the chat; a single chip then simply happens,
     * several become lines to click ({@link #offerInChat}).
     */
    boolean say(Player p, String castId, List<String> lines, List<TalkAccess.Reply> chips) {
        Cast.Member member = Cast.ALL.get(castId);
        if (member == null || lines.isEmpty()) {
            return false;
        }
        TalkAccess talk = AetherServices.talk();
        if (talk != null) {
            try {
                if (talk.bubbles(p) && talk.say(p, member.speaker(), lines.get(0))) {
                    for (int i = 1; i < lines.size(); i++) {
                        talk.say(p, member.speaker(), lines.get(i));
                    }
                    if (!chips.isEmpty()) {
                        talk.replies(p, member.speaker(), chips);
                    }
                    return true;
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Talk bubble failed for " + member.name() + ": " + ex);
            }
        }
        for (String line : lines) {
            Spoken.line(p, member.color() + member.name() + "§8: §f" + line);
        }
        if (chips.size() == 1 && chips.get(0).action() != null) {
            Bukkit.getScheduler().runTaskLater(plugin, chips.get(0).action(), 30L);
        } else if (chips.size() > 1) {
            offerInChat(p, chips);
        }
        return false;
    }

    /**
     * Classic chat talk has no reply chips: the answers go to the chat as lines to click. Without this, nobody
     * who switched the bubbles off could ever tell Captain Wim to cast off.
     */
    private void offerInChat(Player p, List<TalkAccess.Reply> chips) {
        Session s = of(p);
        if (s == null) {
            return;
        }
        s.choices = List.copyOf(chips);
        s.choicesUntil = System.currentTimeMillis() + 120_000L;
        Component hover = Component.text(Txt.t(p, "Click to answer", "Klicken zum Antworten"), NamedTextColor.GRAY);
        for (int i = 0; i < chips.size(); i++) {
            TalkAccess.Reply chip = chips.get(i);
            p.sendMessage(Component.text("  ➤ ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(chip.label(), chip.color() == null ? NamedTextColor.YELLOW : chip.color()))
                    .clickEvent(ClickEvent.runCommand("/tutorial pick " + (i + 1)))
                    .hoverEvent(HoverEvent.showText(hover)));
        }
    }

    /** {@code /tutorial pick n}: the click on an answer offered in the chat. False when nothing is on offer. */
    public boolean pick(Player p, int number) {
        Session s = of(p);
        if (s == null || s.choices == null || System.currentTimeMillis() > s.choicesUntil
                || number < 1 || number > s.choices.size()) {
            return false;
        }
        TalkAccess.Reply chip = s.choices.get(number - 1);
        s.choices = null;
        if (chip.echo() != null && !chip.echo().isBlank()) {
            Spoken.line(p, "§8» §7" + chip.echo());
        }
        if (chip.action() != null) {
            chip.action().run();
        }
        return true;
    }

    /** A short reaction: one line over the head when the player stands close, in the chat otherwise. */
    void react(Player p, String castId, String line) {
        Cast.Member member = Cast.ALL.get(castId);
        if (member == null || line == null || bark(p, castId, line)) {
            return;
        }
        Spoken.line(p, member.color() + member.name() + "§8: §f" + line);
    }

    /** {@code line} over the head of {@code castId}, for this player only, when they stand close. False otherwise. */
    private boolean bark(Player p, String castId, String line) {
        Cast.Member member = Cast.ALL.get(castId);
        Location spot = isle.cast().spot(castId);
        TalkAccess talk = AetherServices.talk();
        if (member == null || talk == null || spot == null || spot.getWorld() != p.getWorld()
                || spot.distanceSquared(p.getLocation()) >= 24.0 * 24.0) {
            return false;
        }
        try {
            talk.bark(member.speaker(), line, List.of(p), 110);
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    // ------------------------------------------------------------------ pockets

    private static boolean near(Player p, Location at, double radius) {
        return at.getWorld() == p.getWorld() && at.distanceSquared(p.getLocation()) <= radius * radius;
    }

    /** Makes sure the player owns the Aetherion item {@code id}; hands one over when it is missing. */
    /** Aetherion Level a walked island ends near (stepExp: "a speedrun ends near Level 9"). */
    private static final int WALKED_LEVEL = 9;

    /**
     * What a walked island leaves a player with, for whoever did not walk it: the short way on the isle and
     * {@code /morningbell done} anywhere. Robb 2026-12-09, after "done" on a wiped account: "ich hatte keine Level
     * bekommen, keine Items, die du ja eigentlich bekommst ... keine Sphären ... einfach irgendeinen Simple Gear".
     * Until then this was four simple tools and four unlocks; it was not what the lessons hand out.
     *
     * <p>Now it is the lessons' own end state, piece by piece, each only if it is missing:
     * Burr's axe, the Mining Pickaxe (the simple one went into its recipe), Ansel's sword, Hob's hoe; the four
     * pieces of stone armour, worn where a slot is free; the Mining Chestplate; the Oak Booster; Wren's Catch
     * Spheres; the rabbit, walking beside the player; Old Clanger's coins; the four unlocks; and the Aetherion Level
     * a walked island ends near (the steps' EXP then counts as paid).
     *
     * @param facts the run's once-only facts (a session's on the isle, the store entry's flags elsewhere): what is
     *              counted there is not handed out again, and what this hands out is counted there
     * @param full  false for a visitor, who leaves nothing behind: tools and unlocks only
     */
    public static void packKit(TutorialPlugin plugin, Player p, java.util.Set<String> facts, boolean full) {
        for (String id : new String[] {"simple_axe", "mining_pickaxe", "simple_sword", "simple_hoe"}) {
            ensure(p, id);
        }
        ProgressAccess progress = AetherServices.progress();
        if (progress != null) {
            for (String flag : new String[] {"WORKBENCH", "ANVIL", "SKILLS", "PETS"}) {
                progress.unlockSilent(p, flag);
            }
            progress.refreshManager(p);
        }
        if (!full) {
            return;
        }
        stoneArmour(p, true);
        ensure(p, "mining_chestplate");
        if (facts.add("boosters") && !hasBooster(p)) {
            giveFirstBooster(p);
        }
        PetAccess pets = AetherServices.pets();
        int spheres = Math.max(0, Math.min(64, plugin.getConfig().getInt("isle.sphere-gift", 15)));
        if (pets != null && spheres > 0 && facts.add("sphere-gift")) {
            try {
                ItemStack stack = pets.catchSphere("common");
                if (stack != null && !stack.getType().isAir()) {
                    stack.setAmount(spheres);
                    give(p, stack);
                }
            } catch (RuntimeException ignored) {
                // no spheres on this server
            }
        }
        if (pets != null && facts.add("first-pet")) {
            try {
                pets.equipDevPet(p, LESSON_PET);
            } catch (RuntimeException ignored) {
                // no pets on this server
            }
        }
        int coins = Math.max(0, plugin.getConfig().getInt("isle.boss-coins", 100));
        CoinAccess purse = AetherServices.coins();
        if (purse != null && coins > 0 && facts.add("boss-coins")) {
            try {
                purse.add(p, coins);
            } catch (RuntimeException ignored) {
                // no coins on this server
            }
        }
        // "walked-level" also tells stepExp that this run's steps are paid
        if (facts.add("walked-level")) {
            try {
                de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
                if (items != null && items.getSkills() != null) {
                    long missing = de.aetherion.items.skill.AetherionLevel.xpForLevel(WALKED_LEVEL)
                            - items.getSkills().accountXp(p);
                    if (missing > 0L) {
                        items.getSkills().addBonusXp(p, missing);
                    }
                }
            } catch (LinkageError | RuntimeException ignored) {
                // no skills here: nothing to pay into
            }
        }
    }

    private static void ensure(Player p, String id) {
        ItemFactoryAccess items = AetherServices.items();
        if (items == null) {
            return;
        }
        for (ItemStack stack : p.getInventory().getContents()) {
            if (stack != null && id.equals(items.itemId(stack))) {
                return;
            }
        }
        ItemStack made = items.create(id);
        if (made != null) {
            give(p, made);
        }
    }

    /**
     * Wren's present after the pet lesson (Robb, 2026-11-29): spheres to try the island's wild pets with. Once a run,
     * not on a free visit. Out here a sphere that catches nothing rolls back (AetherMobs, returnMisses).
     */
    private void giftSpheres(Player p, Session s) {
        PetAccess pets = AetherServices.pets();
        if (pets == null || s.free || !s.seen.add("sphere-gift")) {
            return;
        }
        saveFacts(p, s);
        int count = Math.max(0, Math.min(64, plugin.getConfig().getInt("isle.sphere-gift", 15)));
        if (count == 0) {
            return;
        }
        try {
            ItemStack spheres = pets.catchSphere("common");
            if (spheres == null || spheres.getType().isAir()) {
                return;
            }
            spheres.setAmount(count);
            present(p, Cast.WREN, List.of(spheres), Txt.t(p, "✔ " + count + " Catch Spheres · from Wren",
                    "✔ " + count + " Catch Spheres · von Wren"));
            react(p, Cast.WREN, Txt.t(p, "Take these for the Downs, there are more pets out there. A sphere that catches nothing rolls back to you.",
                    "Nimm die für die Downs mit, da draußen gibt es noch mehr Pets. Eine Sphere, die nichts fängt, rollt zu dir zurück."));
        } catch (RuntimeException ignored) {
            // no spheres on this server
        }
    }

    /**
     * A teacher hands something over the way the main world does it (Robb, 2026-11-29: one language for all of
     * it): out of their hands, laid out in front of the player, into the bag. Without that scene (an older
     * AetherionQuests) straight into the bag.
     */
    private void present(Player p, String castId, List<ItemStack> items, String line) {
        List<ItemStack> real = new ArrayList<>();
        for (ItemStack item : items) {
            if (item != null && !item.getType().isAir()) {
                real.add(item);
            }
        }
        if (real.isEmpty()) {
            return;
        }
        boolean shown = false;
        try {
            Location from = castId == null ? null : isle.cast().spot(castId);
            shown = de.aetherion.quests.reward.StarterKitCeremony.handOver(p, from, real, line);
        } catch (LinkageError | RuntimeException ignored) {
            // no scene: the bag it is
        }
        if (!shown) {
            for (ItemStack item : real) {
                give(p, item);
            }
        }
    }

    /** The Aetherion item {@code id} out of a teacher's hands, unless the player has one already. */
    private void handOver(Player p, String id, String castId, String line) {
        ItemFactoryAccess items = AetherServices.items();
        if (items == null) {
            return;
        }
        for (ItemStack stack : p.getInventory().getContents()) {
            if (stack != null && id.equals(items.itemId(stack))) {
                return;
            }
        }
        ItemStack made = items.create(id);
        if (made != null) {
            present(p, castId, List.of(made), line);
        }
    }

    private static void give(Player p, ItemStack stack) {
        Map<Integer, ItemStack> rest = p.getInventory().addItem(stack);
        de.aetherion.core.api.Stash.overflow(p, rest.values());
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.5f, 1.2f);
    }

    /**
     * A plain material: what a block drops or a teacher hands over. Gathered drops carry a line of lore (their
     * value), which does not make them anything else; a name, a model or stored data does (a Coal Booster is not
     * coal).
     */
    private static boolean plain(ItemStack stack) {
        if (!stack.hasItemMeta()) {
            return true;
        }
        ItemMeta meta = stack.getItemMeta();
        return meta != null && !meta.hasDisplayName() && !meta.hasCustomModelData() && !meta.hasEnchants()
                && meta.getPersistentDataContainer().isEmpty();
    }

    private static int count(Player p, Material material) {
        int n = 0;
        for (ItemStack stack : p.getInventory().getContents()) {
            if (stack != null && stack.getType() == material && plain(stack)) {
                n += stack.getAmount();
            }
        }
        return n;
    }

    /** Fills the player's plain {@code material} up to {@code amount}. */
    private static void topUp(Player p, Material material, int amount) {
        int missing = amount - count(p, material);
        if (missing > 0) {
            give(p, new ItemStack(material, missing));
        }
    }

    private static void take(Player p, Material material, int amount) {
        int left = amount;
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack stack = contents[i];
            if (stack == null || stack.getType() != material || !plain(stack)) {
                continue;
            }
            int n = Math.min(left, stack.getAmount());
            left -= n;
            if (n == stack.getAmount()) {
                p.getInventory().setItem(i, null);
            } else {
                stack.setAmount(stack.getAmount() - n);
            }
        }
    }

    private static void unlock(Player p, String flag, String title, String subtitle) {
        ProgressAccess progress = AetherServices.progress();
        if (progress != null) {
            progress.unlock(p, flag, title, subtitle);
        }
    }

    /** The player wears the Mining Chestplate (copper): with the Mining Pickaxe that is the 24 iron needs. */
    private static boolean wearsMiningChest(Player p) {
        ItemFactoryAccess items = AetherServices.items();
        ItemStack chest = p.getInventory().getChestplate();
        return items != null && chest != null && !chest.getType().isAir() && "mining_chestplate".equals(items.itemId(chest));
    }

    /**
     * The copper seam under the crane. The island file has no mark of its own for it (it came in 2026-12-02 without a
     * world swap), so the quarry floor is searched once for copper ore; the crane's foot when none is found.
     */
    private Location copperSpot() {
        if (copper != null) {
            return copper.clone();
        }
        Location floor = isle.marks().at(isle.world(), "quarry_floor");
        if (floor == null || !floor.isChunkLoaded()) {
            return null;
        }
        World world = floor.getWorld();
        int fx = floor.getBlockX();
        int fy = floor.getBlockY();
        int fz = floor.getBlockZ();
        double sx = 0;
        double sz = 0;
        int lowest = Integer.MAX_VALUE;
        int n = 0;
        for (int x = fx - 28; x <= fx + 28; x++) {
            for (int z = fz - 28; z <= fz + 28; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    continue;
                }
                for (int y = fy - 3; y <= fy + 4; y++) {
                    Material type = world.getBlockAt(x, y, z).getType();
                    if (type == Material.COPPER_ORE || type == Material.DEEPSLATE_COPPER_ORE) {
                        sx += x + 0.5;
                        sz += z + 0.5;
                        lowest = Math.min(lowest, y);
                        n++;
                    }
                }
            }
        }
        if (n > 0) {
            copper = new Location(world, sx / n, lowest, sz / n);
            return copper.clone();
        }
        Location crane = isle.marks().at(isle.world(), "crane");
        return crane == null ? null : new Location(world, crane.getX(), fy, crane.getZ());
    }

    /**
     * The blocks the running step is about, outlined for the player (see {@link Outline}): the workbench or anvil to
     * use, the copper seam, the iron vein. Empty when the step is about a person or a place.
     */
    private List<org.bukkit.block.Block> outlined(Session s, Location target) {
        if (target == null) {
            return List.of();
        }
        return switch (s.step) {
            case CRAFT_PICKAXE, CRAFT_ARMOR, CRAFT_BOOSTER, CRAFT_SPHERE ->
                    blocksNear(target, 1, 1, java.util.EnumSet.of(Material.CRAFTING_TABLE), 1);
            case SOCKET -> blocksNear(target, 1, 1,
                    java.util.EnumSet.of(Material.ANVIL, Material.CHIPPED_ANVIL, Material.DAMAGED_ANVIL), 1);
            case TRY_IRON, BREAK_IRON -> s.step == Step.TRY_IRON && s.a > 0 ? List.of()
                    : blocksNear(target, 3, 3, java.util.EnumSet.of(Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE), 16);
            case MINE_COPPER -> blocksNear(target, 5, 3,
                    java.util.EnumSet.of(Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE), 16);
            default -> List.of();
        };
    }

    private static List<org.bukkit.block.Block> blocksNear(Location at, int reach, int up, java.util.Set<Material> kinds,
                                                           int max) {
        List<org.bukkit.block.Block> out = new ArrayList<>();
        World world = at.getWorld();
        int bx = at.getBlockX();
        int by = at.getBlockY();
        int bz = at.getBlockZ();
        for (int y = by - 1; y <= by + up && out.size() < max; y++) {
            for (int x = bx - reach; x <= bx + reach && out.size() < max; x++) {
                for (int z = bz - reach; z <= bz + reach && out.size() < max; z++) {
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                        continue;
                    }
                    org.bukkit.block.Block block = world.getBlockAt(x, y, z);
                    if (kinds.contains(block.getType())) {
                        out.add(block);
                    }
                }
            }
        }
        return out;
    }

    private void wearStone(Player p, boolean wear) {
        stoneArmour(p, wear);
    }

    /** Makes sure the four stone pieces exist; puts them on (free slots only) when {@code wear}. */
    private static void stoneArmour(Player p, boolean wear) {
        ItemFactoryAccess items = AetherServices.items();
        if (items == null) {
            return;
        }
        int owned = armourOwned(p);
        org.bukkit.inventory.PlayerInventory inv = p.getInventory();
        for (int i = 0; i < ARMOUR.length; i++) {
            if ((owned & (1 << i)) != 0) {
                continue;
            }
            ItemStack piece = items.create(ARMOUR[i]);
            if (piece == null) {
                continue;
            }
            boolean worn = false;
            if (wear) {
                switch (i) {
                    case 0 -> {
                        if (empty(inv.getHelmet())) {
                            inv.setHelmet(piece);
                            worn = true;
                        }
                    }
                    case 1 -> {
                        if (empty(inv.getChestplate())) {
                            inv.setChestplate(piece);
                            worn = true;
                        }
                    }
                    case 2 -> {
                        if (empty(inv.getLeggings())) {
                            inv.setLeggings(piece);
                            worn = true;
                        }
                    }
                    default -> {
                        if (empty(inv.getBoots())) {
                            inv.setBoots(piece);
                            worn = true;
                        }
                    }
                }
            }
            if (!worn) {
                give(p, piece);
            }
        }
    }

    private static boolean empty(ItemStack stack) {
        return stack == null || stack.getType().isAir();
    }

    private static int armourWorn(Player p) {
        int worn = 0;
        for (ItemStack piece : p.getInventory().getArmorContents()) {
            if (piece != null && !piece.getType().isAir()) {
                worn++;
            }
        }
        return worn;
    }

    /** Bit per stone armour piece the player owns (worn or carried). */
    private static int armourOwned(Player p) {
        ItemFactoryAccess items = AetherServices.items();
        if (items == null) {
            return 0;
        }
        int bits = 0;
        for (ItemStack stack : p.getInventory().getContents()) {
            if (stack == null) {
                continue;
            }
            String id = items.itemId(stack);
            for (int i = 0; i < ARMOUR.length; i++) {
                if (ARMOUR[i].equals(id)) {
                    bits |= 1 << i;
                }
            }
        }
        return bits;
    }

    /** Cobblestone the pieces still to be made need (helmet 5, chestplate 8, leggings 7, boots 4). */
    private static int cobbleStillNeeded(Player p) {
        int owned = armourOwned(p);
        int[] cost = {5, 8, 7, 4};
        int need = 0;
        for (int i = 0; i < cost.length; i++) {
            if ((owned & (1 << i)) == 0) {
                need += cost[i];
            }
        }
        return need;
    }
}
