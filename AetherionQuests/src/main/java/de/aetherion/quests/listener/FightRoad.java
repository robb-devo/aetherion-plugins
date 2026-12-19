package de.aetherion.quests.listener;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.world.BorderlandsRiteService;
import de.aetherion.items.world.ColosseumGateService;
import de.aetherion.items.world.SpiritCatcher;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.listener.Strands.Inv;
import de.aetherion.quests.listener.Strands.Pick;
import de.aetherion.quests.listener.Strands.View;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.util.QuestStoryGate;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * The combat road (Robb 2026-12-09: "man wird quasi von miss ledger her geschickt. dann hat vex ne kleine quest. dann
 * macht man den enter haken. dann macht man quasi phiolen farming für einen der t1 bosse"). Combat has no isle: the
 * Borderlands behind Vex's gate are its isle, and its tiers are places. The road stays inside them from the first
 * step to the Pathwarden; nothing on it points to another skill.
 *
 * <ol>
 * <li>K1, Vex: his lesson, ten monsters past his yard.</li>
 * <li>K2, the kit: Vex hands out rubble from the wall, the Combat Sword and the Combat armour are made of it.</li>
 * <li>K3, the hook: Cinder ties it from silk, a barb and old iron, all three from the waste.</li>
 * <li>K4, the first rite: the Rite Warden's spirit catcher, fifteen essence, the altar, the boss.</li>
 * <li>K5, the four rites: the other three bosses (a new vial is tuned to one not beaten yet) and Combat II.</li>
 * <li>K6, past the altar line: 25 Sturdy and Brute monsters, then the Combat III blade and chestplate.</li>
 * <li>K7, the Crypt: ten Crypt essence, the Proctor, the Colosseum, the Pathwarden.</li>
 * </ol>
 *
 * A stage counts as done when its own condition holds or a later one is done (nobody is sent back); only the kit is
 * not skipped by the hook, because the first boss in the tutorial's leather is three hundred hits; and Vex is not
 * skipped by the kit, and Cinder not by a hook in the bag, because the tutorial hands those out to everyone (see
 * {@link #pick}).
 */
final class FightRoad {

    enum Stage { K1, K2, K3, K4, K5, K6, K7 }

    /** Vex handed out the wall's rubble (the Combat Sword and the Combat armour are made of it). */
    static final String RUBBLE = "vex_rubble";
    private static final String SEEN_KIT = "strand_seen_kit1";
    private static final String SEEN_KIT2 = "strand_seen_kit2";
    private static final String SEEN_KIT3 = "strand_seen_kit3";
    private static final String SEEN_HOOK = "strand_seen_hook";

    /** Two for the blade, twenty-four for the four pieces, and a stick. */
    private static final int RUBBLE_STONE = 26;
    static final int HARD_KILLS = 25;
    /** Combat II per piece: its Combat I piece, iron and bones ({@code RecipeRegistry}; bones 16 since this round). */
    private static final int IRON_PER_PIECE = 32;
    private static final int BONES_PER_PIECE = 16;

    private FightRoad() {
    }

    static View view(Player player, QuestManager quests, Inv inv) {
        Stage stage = current(player, quests, inv);
        return stage == null ? null : step(player, quests, inv, stage);
    }

    private static Stage current(Player player, QuestManager quests, Inv inv) {
        boolean[] got = new boolean[Stage.values().length];
        for (Stage s : Stage.values()) {
            got[s.ordinal()] = achieved(player, quests, inv, s);
        }
        return pick(got, taken(player, quests));
    }

    /**
     * The first stage not done and not overtaken. Sergeant Vex comes first for everybody (Robb 2026-12-17: a new
     * player finished the tutorial, picked Combat and was sent straight to the Rite Warden): the tutorial hands out
     * the Combat armour, a blade and a hook, so those say nothing about Vex's lesson or Cinder's knot. The road runs
     * Vex, the kit, Cinder, then the Rite Warden (Robb 2026-12-18). Vex is passed only by his lesson, a taken Warden job
     * or a rite boss; the hook counts only when Cinder tied it. The hook alone does not make the kit moot either.
     */
    static Stage pick(boolean[] got, boolean riteTaken) {
        Stage[] all = Stage.values();
        for (Stage s : all) {
            if (got[s.ordinal()]) {
                continue;
            }
            if (s == Stage.K1 && riteTaken) {
                continue;
            }
            boolean overtaken = false;
            for (int j = s.ordinal() + 1; j < all.length && !overtaken; j++) {
                if (got[j] && overtakes(s, all[j])) {
                    overtaken = true;
                }
            }
            if (!overtaken) {
                return s;
            }
        }
        return null;
    }

    /** Whether a later stage already done makes this one moot. */
    private static boolean overtakes(Stage open, Stage done) {
        if (open == Stage.K1) {
            return done.ordinal() >= Stage.K4.ordinal();
        }
        return !(open == Stage.K2 && done == Stage.K3);
    }

    private static boolean achieved(Player player, QuestManager quests, Inv inv, Stage stage) {
        return switch (stage) {
            case K1 -> QuestStoryGate.questCompleted(player, quests, "lesson_steel");
            case K2 -> Strands.remember(player, SEEN_KIT, inv.swordTier >= 1 && inv.combatPieces(1) >= 4);
            case K3 -> MountChain.flag(player, HookChain.DONE) || Strands.flag(player, SEEN_HOOK);
            case K4 -> Strands.riteBossKilled(player);
            case K5 -> ritesBeaten(player) >= 4
                    && Strands.remember(player, SEEN_KIT2, inv.swordTier >= 2 && inv.combatPieces(2) >= 4);
            case K6 -> SpiritCatcher.hardKills(player) >= HARD_KILLS
                    && Strands.remember(player, SEEN_KIT3, inv.swordTier >= 3 && inv.cChest >= 3);
            case K7 -> bossKills(player, "pathwarden") > 0L;
        };
    }

    // ------------------------------------------------------------------ the steps

    private static View step(Player player, QuestManager quests, Inv inv, Stage stage) {
        String waste = LangPack.ui(player, "strand.place.borderlands", "Borderlands");
        return switch (stage) {
            case K1 -> vex(player, quests, waste);
            case K2 -> kit(player, inv);
            case K3 -> hook(player, inv, waste);
            case K4 -> firstRite(player, quests, inv, waste);
            case K5 -> fourRites(player, quests, inv, waste);
            case K6 -> pastTheLine(player, inv, waste);
            case K7 -> crypt(player, inv, waste);
        };
    }

    private static View vex(Player player, QuestManager quests, String waste) {
        String goal = LangPack.say(player, "strand.goal.vex", "Sergeant Vex at the Borderlands gate, southeast of Lullvane");
        Quest lesson = quests.getQuest("lesson_steel");
        QuestState state = lesson == null ? null : quests.getQuestState(player, lesson);
        if (state == QuestState.READY) {
            return view(Stage.K1, "vex", LangPack.ui(player, "strand.label.k1_report", "Report to Sergeant Vex · ten down"),
                    LangPack.ui(player, "strand.status.k1_report", "Next: back to Sergeant Vex at the gate. Ten are down."),
                    goal, waste);
        }
        if (state == QuestState.ACTIVE) {
            int kills = Math.min(10, quests.getProgress(player, "lesson_steel", "BORDERLANDS"));
            return view(Stage.K1, Strands.FIELD,
                    LangPack.ui(player, "strand.label.k1_kills", "Vex's lesson: monsters past his yard {n}/10").replace("{n}", String.valueOf(kills)),
                    LangPack.ui(player, "strand.status.k1_kills",
                            "Vex's yard behind the gate is safe ground: no monster comes in, and you hit none from inside. Step out into the field; any kind counts."),
                    goal, waste);
        }
        return view(Stage.K1, "vex", LangPack.ui(player, "strand.label.vex", "Talk to Sergeant Vex · Borderlands gate"),
                LangPack.ui(player, "strand.status.k1",
                        "Next: Sergeant Vex at the Borderlands gate, southeast of Lullvane. Everything this road needs lies behind his gate."),
                goal, waste);
    }

    /** The Combat Sword, then the four Combat pieces, from the rubble Vex hands out after his ten. */
    private static View kit(Player player, Inv inv) {
        String goal = LangPack.say(player, "strand.goal.kit", "your Combat kit from Vex's rubble");
        if (inv.swordTier < 1 && !Strands.flag(player, Strands.SEEN_SWORD)) {
            return craft(Stage.K2, LangPack.ui(player, "strand.label.sword", "Craft: Combat Sword · Recipe Book"),
                    LangPack.ui(player, "strand.status.k2_sword",
                            "Next: your Combat Sword from Vex's rubble, 2 cobblestone and a stick in the Recipe Book."),
                    goal, "combat_sword");
        }
        Strands.remember(player, Strands.SEEN_SWORD, inv.swordTier >= 1);
        int pieces = inv.combatPieces(1);
        String next = inv.nextCombatPiece(1);
        return craft(Stage.K2,
                LangPack.ui(player, "strand.label.k2_armour", "Craft: Combat armour {n}/4 · Recipe Book").replace("{n}", String.valueOf(pieces)),
                LangPack.ui(player, "strand.status.k2_armour",
                        "Next: Combat armour from the rest of the rubble, 24 cobblestone for all four pieces. Put it on: the waste tears leather."),
                goal, next == null ? "combat_helmet" : next);
    }

    /** Cinder's hook: her offer, then silk, a barb and old iron out of the waste, then her knot. */
    private static View hook(Player player, Inv inv, String waste) {
        String goal = LangPack.say(player, "strand.goal.cinder", "Cinder at her camp in the Borderlands");
        if (MountChain.flag(player, HookChain.PAID)) {
            return view(Stage.K3, "ash_scout", LangPack.ui(player, "strand.label.cinder_tie", "Talk to Cinder · she ties your hook"),
                    LangPack.ui(player, "strand.status.k3_tie", "Next: Cinder. She ties the hook while you watch."), goal, waste);
        }
        if (!MountChain.flag(player, HookChain.ASKED)) {
            return view(Stage.K3, "ash_scout", LangPack.ui(player, "hint_label.cinder", "Talk to Cinder · Borderlands"),
                    LangPack.ui(player, "strand.status.k3_cinder",
                            "Next: Cinder, the scout at her camp a few steps into the waste. She ties grappling hooks."),
                    goal, waste);
        }
        if (inv.silk < HookChain.SILK || inv.barb < HookChain.BARB || inv.ironPlain < HookChain.IRON) {
            String label = LangPack.ui(player, "strand.label.k3_field", "Hunt in the waste: Silk {s} · Barb {b} · Old Iron {i}")
                    .replace("{s}", Math.min(HookChain.SILK, inv.silk) + "/" + HookChain.SILK)
                    .replace("{b}", Math.min(HookChain.BARB, inv.barb) + "/" + HookChain.BARB)
                    .replace("{i}", Math.min(HookChain.IRON, inv.ironPlain) + "/" + HookChain.IRON);
            return view(Stage.K3, Strands.FIELD, label,
                    LangPack.ui(player, "strand.status.k3_field",
                            "Spiders carry the silk, raiders the barb, and husks and zombies still wear old iron. The first raider always has a barb."),
                    goal, waste);
        }
        return view(Stage.K3, "ash_scout", LangPack.ui(player, "strand.label.cinder_tie", "Talk to Cinder · she ties your hook"),
                LangPack.ui(player, "strand.status.k3_ready", "Next: Cinder. Silk, barb and iron are in your bag."), goal, waste);
    }

    /** The first rite boss: the Warden's catcher, the essence, the altar, and the boss that may still wait there. */
    private static View firstRite(Player player, QuestManager quests, Inv inv, String waste) {
        String goal = LangPack.say(player, "strand.goal.warden", "the Rite Warden in the Borderlands");
        if (bossWaits(player)) {
            return view(Stage.K4, Strands.ALTAR, LangPack.ui(player, "strand.label.altar", "Call your boss at the powder altar"),
                    LangPack.ui(player, "strand.status.b3_alive", "Your boss is still at the altar. It heals while you're away."),
                    goal, waste);
        }
        if (!taken(player, quests)) {
            return view(Stage.K4, "rite_keeper", LangPack.ui(player, "strand.label.k4_warden", "Talk to the Rite Warden · spirit catcher"),
                    LangPack.ui(player, "strand.status.k4_warden",
                            "Next: the Rite Warden at his stone circle, deeper in the waste. He ties you a spirit catcher. Your hook grabs any block up to 42 away."),
                    goal, waste);
        }
        if (!inv.spirit) {
            return view(Stage.K4, Strands.FIELD,
                    LangPack.ui(player, "strand.label.k4_essence", "Fill the spirit catcher: essence {n}/{of}")
                            .replace("{n}", String.valueOf(SpiritCatcher.essence(player)))
                            .replace("{of}", String.valueOf(SpiritCatcher.VIAL)),
                    LangPack.ui(player, "strand.status.k4_essence",
                            "Every monster out here leaves essence in your catcher, fifteen fill a vial. Stay on this side of the altar: past it they hit far harder."),
                    goal, waste);
        }
        return view(Stage.K4, Strands.ALTAR,
                LangPack.ui(player, "strand.label.k4_altar", "Call {boss} at the powder altar").replace("{boss}", bossName(inv.spiritBoss)),
                LangPack.ui(player, "strand.status.k4_altar",
                        "Next: the powder altar under the beam. Hold the vial and right-click the grey powder. Yellow ! parry, red !! roll."),
                goal, waste);
    }

    /** The other three rites, then Combat II: the iron blade first, then the four pieces. */
    private static View fourRites(Player player, QuestManager quests, Inv inv, String waste) {
        String goal = LangPack.say(player, "strand.goal.rites", "the four rites of the Borderlands");
        int beaten = ritesBeaten(player);
        if (bossWaits(player)) {
            return view(Stage.K5, Strands.ALTAR, LangPack.ui(player, "strand.label.altar", "Call your boss at the powder altar"),
                    LangPack.ui(player, "strand.status.b3_alive", "Your boss is still at the altar. It heals while you're away."),
                    goal, waste);
        }
        if (running(player, quests)) {
            // the first rite is won, the Warden's pay still waits
            return view(Stage.K5, "rite_keeper", LangPack.ui(player, "strand.label.k5_report", "Report to the Rite Warden · your pay"),
                    LangPack.ui(player, "strand.status.k5_report", "Next: the Rite Warden. Your first rite is won; he pays for it."),
                    goal, waste);
        }
        if (beaten < 4) {
            String rites = beaten + "/4";
            if (inv.spirit) {
                return view(Stage.K5, Strands.ALTAR,
                        LangPack.ui(player, "strand.label.k5_altar", "Call {boss} at the altar · rites {n}")
                                .replace("{boss}", bossName(inv.spiritBoss)).replace("{n}", rites),
                        LangPack.ui(player, "strand.status.k5_altar",
                                "Next: the powder altar. Each of the four fights its own way and pays its own loot. The Warden re-tunes a vial for 40 coins: hold it out to him."),
                        goal, waste);
            }
            return view(Stage.K5, Strands.FIELD,
                    LangPack.ui(player, "strand.label.k5_essence", "Fill the spirit catcher: essence {e}/{of} · rites {n}")
                            .replace("{e}", String.valueOf(SpiritCatcher.essence(player)))
                            .replace("{of}", String.valueOf(SpiritCatcher.VIAL)).replace("{n}", rites),
                    LangPack.ui(player, "strand.status.k5_essence",
                            "Next vial: {boss}. On the way, forge Combat II: each piece takes its Combat piece, 32 iron and 16 bones. The wrecks of the lost patrol hold old iron.")
                            .replace("{boss}", bossName(SpiritCatcher.nextBoss(player))),
                    goal, waste);
        }
        // all four are in the Codex: Combat II, the blade first
        String piece = inv.swordTier < 2 ? "combat_sword_2" : inv.nextCombatPiece(2);
        int have = (inv.swordTier >= 2 ? 1 : 0) + inv.combatPieces(2);
        if (inv.ironPlain < IRON_PER_PIECE || inv.bones < BONES_PER_PIECE) {
            return view(Stage.K5, Strands.FIELD,
                    LangPack.ui(player, "strand.label.k5_forge_field", "Combat II {n}/5: Old Iron {i} · Bones {o}")
                            .replace("{n}", String.valueOf(have))
                            .replace("{i}", Math.min(IRON_PER_PIECE, inv.ironPlain) + "/" + IRON_PER_PIECE)
                            .replace("{o}", Math.min(BONES_PER_PIECE, inv.bones) + "/" + BONES_PER_PIECE),
                    LangPack.ui(player, "strand.status.k5_forge_field",
                            "All four rites are yours. Now Combat II, piece by piece: 32 iron and 16 bones each. Skeletons drop the bones; the wrecks of the lost patrol and the dead themselves give old iron."),
                    goal, waste);
        }
        return craft(Stage.K5,
                LangPack.ui(player, "strand.label.k5_forge", "Craft: Combat II {n}/5 · Recipe Book").replace("{n}", String.valueOf(have)),
                LangPack.ui(player, "strand.status.k5_forge",
                        "Next: a Combat II piece in the Recipe Book: its Combat piece, 32 iron and 16 bones. The blade first."),
                goal, piece == null ? "combat_sword_2" : piece);
    }

    /** Past the altar line: 25 Sturdy and Brute monsters, then the Combat III blade and chestplate. */
    private static View pastTheLine(Player player, Inv inv, String waste) {
        String goal = LangPack.say(player, "strand.goal.far_waste", "the waste past the altar line");
        int hard = SpiritCatcher.hardKills(player);
        if (hard < HARD_KILLS) {
            return view(Stage.K6, Strands.FAR_FIELD,
                    LangPack.ui(player, "strand.label.k6_hunt", "Hunt past the altar line: Sturdy and Brute {n}/{of}")
                            .replace("{n}", String.valueOf(hard)).replace("{of}", String.valueOf(HARD_KILLS)),
                    LangPack.ui(player, "strand.status.k6_hunt",
                            "Past the altar the waste pays five times the bones, and Brutes drop them Compressed. They hit hard: Combat II on, parry the yellow, roll the red."),
                    goal, waste);
        }
        boolean blade = inv.swordTier >= 3;
        String piece = blade ? "combat_chestplate_3" : "combat_sword_3";
        if (inv.compBone < 2 || inv.compFlesh < 2) {
            return view(Stage.K6, Strands.FAR_FIELD,
                    LangPack.ui(player, "strand.label.k6_field", "Combat III {n}/2: Compressed Bone {o} · Compressed Rotten Flesh {f}")
                            .replace("{n}", blade ? "1" : "0")
                            .replace("{o}", Math.min(2, inv.compBone) + "/2").replace("{f}", Math.min(2, inv.compFlesh) + "/2"),
                    LangPack.ui(player, "strand.status.k6_field",
                            "Combat III, blade and chestplate: two Compressed Bone and two Compressed Rotten Flesh each. Brutes drop them ready; 128 plain ones press into one in the Recipe Book."),
                    goal, waste);
        }
        return craft(Stage.K6,
                LangPack.ui(player, "strand.label.k6_forge", "Craft: Combat III {n}/2 · Recipe Book").replace("{n}", blade ? "1" : "0"),
                LangPack.ui(player, "strand.status.k6_forge",
                        "Next: Combat III in the Recipe Book: the Combat II piece, two Compressed Bone and two Compressed Rotten Flesh."),
                goal, piece);
    }

    /** The Crypt: its essence, the Proctor, the ring, the Pathwarden. */
    private static View crypt(Player player, Inv inv, String waste) {
        String goal = LangPack.say(player, "strand.goal.pathwarden", "the Pathwarden in the Colosseum");
        String ring = LangPack.ui(player, "strand.place.colosseum", "Colosseum");
        boolean open = ringOpen(player);
        if (inv.cryptSpirit) {
            if (!open) {
                return view(Stage.K7, "arena_proctor", LangPack.ui(player, "strand.label.k7_proctor", "Bring your Crypt Spirit to the Proctor · Colosseum"),
                        LangPack.ui(player, "strand.status.k7_proctor",
                                "Next: the Proctor at the Colosseum, south of Southridge. He opens the ring for your Crypt Spirit. The Pathwarden is hard alone and easier with three."),
                        goal, ring);
            }
            return view(Stage.K7, "arena_proctor", LangPack.ui(player, "strand.label.k7_ring", "Call the Pathwarden · the mark in the ring"),
                    LangPack.ui(player, "strand.status.k7_ring",
                            "Next: the glowing mark in the Colosseum ring, with your Crypt Spirit in hand. The Pathwarden is hard alone and easier with three."),
                    goal, ring);
        }
        return view(Stage.K7, Strands.SINKHOLE,
                LangPack.ui(player, "strand.label.k7_essence", "Fill the catcher in the Crypt: Crypt essence {n}/{of}")
                        .replace("{n}", String.valueOf(SpiritCatcher.cryptEssence(player)))
                        .replace("{of}", String.valueOf(SpiritCatcher.CRYPT_VIAL)),
                LangPack.ui(player, "strand.status.k7_essence",
                        "The Crypt is everything under the waste; the Sinkhole leads down. Its dead hit hardest of all and fill your catcher with the deeper essence: ten for a Crypt Spirit."),
                goal, waste);
    }

    // ------------------------------------------------------------------ what Vex and the Warden do on this road

    /**
     * Vex's lesson was taken: whoever walks up to him and starts has started this road (Robb: "will man den skill
     * wechseln, kann man die welt erkunden und den faden quasi einfach so starten"). True when the arrow changed
     * roads.
     */
    static boolean startedAtVex(Player player, QuestManager quests) {
        if (player == null || !Strands.active(player, quests) || Strands.pick(player) == Pick.COMBAT) {
            return false;
        }
        Strands.choose(player, Pick.COMBAT);
        return true;
    }

    /**
     * After the ten: Vex hands out rubble from the wall, once, enough for the Combat Sword and the four Combat
     * pieces, to whoever does not already carry the kit. True when he did (his line is said here).
     */
    static boolean rubble(Player player, QuestNPC vex) {
        if (player == null || Strands.flag(player, RUBBLE)) {
            return false;
        }
        Strands.mark(player, RUBBLE);
        Inv inv = Inv.of(player);
        if (inv.swordTier >= 1 && inv.combatPieces(1) >= 4) {
            return false;
        }
        de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(
                new ItemStack(Material.COBBLESTONE, RUBBLE_STONE), new ItemStack(Material.STICK, 1)).values());
        Strands.say(player, vex, LangPack.say(player, "vex.rubble",
                "Rubble off the wall, and a stick. Recipe Book: a Combat Sword first, then armour. Out there leather tears."));
        return true;
    }

    /** The Warden's job was taken: he ties the spirit catcher (once) and says what it does. */
    static void catcher(Player player, QuestNPC warden) {
        if (player == null) {
            return;
        }
        boolean fresh;
        try {
            fresh = SpiritCatcher.arm(player);
        } catch (LinkageError | RuntimeException older) {
            return;
        }
        if (!fresh) {
            return;
        }
        Strands.say(player, warden, LangPack.say(player, "strand.warden_catcher",
                "Hold still. This knot is a spirit catcher: what you kill out here leaves its essence in it. Fifteen fill a vial."));
        boolean german = LangPack.german(player);
        try {
            de.aetherion.quests.api.Cards.note(player, "✦",
                    german ? "Geisterfänger" : "Spirit catcher",
                    java.util.List.of(german ? "§7Jeder Kill im Ödland füllt ihn." : "§7Every kill in the waste fills it.",
                            german ? "§715 Essenz = eine Phiole für den Altar." : "§715 essence = a vial for the altar."),
                    german ? "Der Zähler steht oben rechts" : "The count shows top right");
        } catch (LinkageError | RuntimeException ignored) {
            // the Warden's line said it
        }
    }

    /** Every second (Strands.tick): a player whose Warden job ran before the catcher existed gets it tied quietly. */
    static void tick(Player player, QuestManager quests) {
        try {
            if (!SpiritCatcher.armed(player) && taken(player, quests)) {
                SpiritCatcher.arm(player);
            }
        } catch (LinkageError | RuntimeException ignored) {
            // an older Items jar: vials stay as they were
        }
    }

    /**
     * The Warden while his job runs: where the catcher stands, in one line. True when he said it (the caller ends
     * the talk).
     */
    static boolean wardenWaits(Player player, QuestNPC warden) {
        if (player == null || warden == null) {
            return false;
        }
        Inv inv = Inv.of(player);
        String line;
        if (bossWaits(player)) {
            line = LangPack.say(player, "strand.warden_boss_waits", "Your boss stands at the altar and heals. Go and end it.");
        } else if (inv.spirit) {
            line = LangPack.say(player, "strand.warden_has_vial",
                    "You carry {boss}. The altar is a few steps east of here, under the beam: hold the vial, right-click the grey powder.")
                    .replace("{boss}", bossName(inv.spiritBoss));
        } else {
            line = LangPack.say(player, "strand.warden_essence",
                    "Your catcher holds {n} of {of}. Keep killing, on this side of the altar.")
                    .replace("{n}", String.valueOf(SpiritCatcher.essence(player)))
                    .replace("{of}", String.valueOf(SpiritCatcher.VIAL));
        }
        Strands.say(player, warden, line);
        return true;
    }

    // ------------------------------------------------------------------ helpers

    static int ritesBeaten(Player player) {
        int n = 0;
        for (String boss : Strands.RITE_BOSSES) {
            if (bossKills(player, boss) > 0L) {
                n++;
            }
        }
        return n;
    }

    private static long bossKills(Player player, String bossId) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null || items.getCodex() == null ? 0L : items.getCodex().bossKills(player, bossId);
        } catch (LinkageError | RuntimeException ex) {
            return 0L;
        }
    }

    static String bossName(String bossId) {
        if (bossId != null) {
            try {
                BorderlandsRiteService.SpiritBoss boss = BorderlandsRiteService.spiritBoss(bossId);
                if (boss != null) {
                    return boss.display();
                }
            } catch (LinkageError | RuntimeException ignored) {
                // an older Items jar
            }
        }
        return "your boss";
    }

    private static boolean bossWaits(Player player) {
        try {
            return BorderlandsRiteService.callerBossAlive(player.getUniqueId());
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /**
     * Why the Rite Warden's job cannot be taken yet, or null. Robb 2026-12-19: taking "Border Rites" in the Borderlands
     * aborted Vex's running lesson (one active quest at a time) and passed Cinder's hook, which broke a friend's whole
     * road. The road runs Vex, the kit, Cinder, then the Warden, so his job waits for Vex's lesson and Cinder's knot.
     * Whoever already beat a rite boss is past all of it.
     */
    static String riteNotYet(Player player, QuestManager quests) {
        if (player == null || quests == null || Strands.riteBossKilled(player)) {
            return null;
        }
        if (!QuestStoryGate.questCompleted(player, quests, "lesson_steel")) {
            return LangPack.ui(player, "rite_keeper.gate_vex",
                    "§7The Rite Warden waits. First finish §eSergeant Vex§7's lesson at the Borderlands gate.");
        }
        if (!MountChain.flag(player, HookChain.DONE) && !Strands.flag(player, SEEN_HOOK)) {
            return LangPack.ui(player, "rite_keeper.gate_cinder",
                    "§7The Rite Warden waits. First let §eCinder§7 tie you a grappling hook in the Borderlands.");
        }
        return null;
    }

    /** The Warden's job is taken, running or done. */
    static boolean taken(Player player, QuestManager quests) {
        Quest rites = quests.getQuest("border_rites");
        QuestState state = rites == null ? null : quests.getQuestState(player, rites);
        return state == QuestState.ACTIVE || state == QuestState.READY || state == QuestState.COMPLETED;
    }

    private static boolean running(Player player, QuestManager quests) {
        Quest rites = quests.getQuest("border_rites");
        return rites != null && quests.getQuestState(player, rites) == QuestState.READY;
    }

    private static boolean ringOpen(Player player) {
        try {
            ColosseumGateService gate = ColosseumGateService.get();
            return gate != null && gate.isUnlocked(player);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static View view(Stage stage, String target, String label, String status, String goal, String place) {
        return new View(Pick.COMBAT, stage.name(), target, label, status, goal, place, null, null);
    }

    private static View craft(Stage stage, String label, String status, String goal, String focus) {
        return new View(Pick.COMBAT, stage.name(), Strands.RECIPES, label, status, goal, null, "RECIPES", focus);
    }
}
