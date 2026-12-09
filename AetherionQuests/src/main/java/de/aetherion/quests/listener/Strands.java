package de.aetherion.quests.listener;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.QuestProgressAccess;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.CompressedResource;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.ItemStats;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.world.BorderlandsRiteService;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.talk.TalkUx;
import de.aetherion.quests.ui.QuestHint;
import de.aetherion.quests.ui.SkillRoads;
import de.aetherion.quests.util.QuestStoryGate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The four skill strands on mmo-r (design: {@code audit/MMO-R_SKILL_STRAENGE.md} and the "Vorrang" part of its build
 * appendix, approved by Robb on 2026-12-02: "Minen, bissl combat, hook, dann boss"). A strand is a thread the code reads
 * from the player's state, like the first horse ({@link MountChain}); it never holds the one quest slot. After Miss
 * Ledger's closing exactly one strand has the soft arrow: the one picked at her desk (default ★ Mining), or none.
 * <p>
 * Strand 1, ★ Mining, in this order (Robb 2026-12-03, after the playtest with David: "erst shaft foreman. dann
 * blueprint bekommen. blueprint herstellen, dann mining island"; being well kitted comes first, combat is the second
 * chapter): the Shaft Foreman's first shift (M1A), the copper Mining Armour and Survey Token (M1B), the Loadouts
 * (M1L), the Mining Pickaxe 2 from his iron (M1P), an own core booster in the pick (M1C), then the ore trolls, their first page and the
 * Surveyor's stamp, which builds the first blueprint tool and opens the Mining pad (M1T), the Mining Isle with Old
 * Wick's lesson (M2) and the Diamond Mining Pickaxe (M3). The second chapter is steel: 38 iron (M1D), Vex's lesson
 * (B1), Cinder's hook (B2), the first rite boss (B3). After it the isle's long road: the Assayer's coal (M4), his
 * signature quest (M5), Mining 30 (M7). Strands 2 to 4 (Farming, Foraging, Fishing) run up to their isle lesson.
 * A stage counts as done when its own condition holds or a later stage of the same chapter is done (nobody is sent
 * back), except: the stamp (M1T) and the crossing (M2) are never skipped, and the three kit steps go one by one and
 * are not skipped by the stamp. Mining and steel never skip each other. Items a stage needs are remembered once seen.
 * <p>
 * The arrow rule: on a skill isle whose lesson runs, the strand is silent; a held quest keeps the arrow (and lends it
 * to the strand when it has no target of its own, {@code QuestCompass}); otherwise the strand points.
 */
public final class Strands {

    public enum Pick { MINE, FARM, FORAGE, FISH, NONE }

    /** Ledger's closing ran (players who saw her old two lines get it once more). */
    public static final String LEDGER_CLOSED = "strand_ledger_closed";
    static final String FIRST_SPIRIT = "strand_first_spirit";
    private static final String ALTAR_WARNED = "strand_altar_warned";
    private static final String BONES_TOLD = "strand_bones_told";
    private static final String FIRST_BOSS_CARD = "strand_first_boss_card";
    private static final String SEEN_M1P = "strand_seen_m1p";
    private static final String SEEN_M1B = "strand_seen_m1b";
    private static final String SEEN_M1C = "strand_seen_m1c";
    private static final String SEEN_M1D = "strand_seen_m1d";
    private static final String SEEN_SWORD = "strand_seen_sword";
    private static final String SEEN_SWORD2 = "strand_seen_sword2";
    private static final String SEEN_HOOK = "strand_seen_hook";
    private static final String SEEN_M3 = "strand_seen_m3";
    private static final String SEEN_HOE = "strand_seen_farm_hoe";
    private static final String LOADOUT_TOLD = "strand_loadout_told";
    private static final String LOADOUT_SEEN = "strand_loadout_seen";
    private static final String SEEN_AXE = "strand_seen_forage_axe";

    static final String ANYWHERE = QuestHint.SPOT_PREFIX + "anywhere";
    private static final String RECIPES = QuestHint.SPOT_PREFIX + "recipe_book";
    private static final String ORE = QuestHint.SPOT_PREFIX + MineWay.ORE;
    /** The ore troll that crawled out for this player (QuestHint resolves it to where the troll is). */
    public static final String TROLL = QuestHint.SPOT_PREFIX + "ore_troll";
    private static final String FIELD = QuestHint.SPOT_PREFIX + "steel_field";
    private static final String ALTAR = QuestHint.SPOT_PREFIX + "altar";
    private static final String OTTO = QuestHint.SPOT_PREFIX + "mine_isle_otto";
    private static final String CHAIN_SHAFT = QuestHint.SPOT_PREFIX + "chain_shaft";
    private static final String MINE_PAD = QuestHint.SPOT_PREFIX + "mine_pad";
    private static final String FARM_PAD = QuestHint.SPOT_PREFIX + "farm_pad";
    private static final String FORAGE_PAD = QuestHint.SPOT_PREFIX + "forage_pad";
    private static final String FISH_PAD = QuestHint.SPOT_PREFIX + "fish_pad";

    private static final int IRON_FOR_HOOK = 6;
    private static final int IRON_FOR_BLADE = 32;
    private static final int SILK = 3;
    private static final int BONES = 16;
    private static final String[] RITE_BOSSES = {"hollow_lurker", "mcnugget", "bridge_troll", "skuldugery"};

    /** Arrows each strand takes over on its way (Vex's pin on Cinder, the Warden's, the pad pins, ...). */
    private static final Set<String> COMMON = Set.of("ledger", RECIPES, ANYWHERE);
    private static final Set<String> OWNED_MINE = Set.of("surveyor", "foreman", ORE, TROLL, MINE_PAD, "vex", "ash_scout",
            "rite_keeper", FIELD, ALTAR, OTTO, CHAIN_SHAFT, "ore_ledger", "booster_tutor", "craftsman");
    private static final Set<String> OWNED_FARM = Set.of("farmer", "farm_isle_guide", FARM_PAD);
    private static final Set<String> OWNED_FORAGE = Set.of("lumberjack", "forage_pad_guide", FORAGE_PAD);
    private static final Set<String> OWNED_FISH = Set.of("fishmonger", "fisher", FISH_PAD);

    /** One reading of the state per player and half second: the bar, the compass and the Journal all ask. */
    private static final Map<UUID, Cached> CACHE = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> TICKED = new ConcurrentHashMap<>();
    /** Players Miss Ledger has just offered the roads to (server tick until which the arrow waits for the pick). */
    private static final Map<UUID, Long> CHOOSING = new ConcurrentHashMap<>();
    private static final long CHOOSE_TICKS = 20L * 45L;

    private record Cached(long tick, View view) {
    }

    /**
     * Where a strand stands: the arrow's target (an NPC id or a {@code spot:}), the hint card's short label with its
     * counters, the status line ("Next: ..."), the noun phrase Miss Ledger uses for it, the place for the Journal, and
     * the Recipe Book item when the step is a craft. {@code journalTile} names the Journal tile the step lives in.
     */
    public record View(Pick strand, String stage, String target, String label, String status, String goal,
                       String place, String journalTile, String focus) {
    }

    private Strands() {
    }

    // ------------------------------------------------------------------ switches and marks

    /** Config {@code strands.enabled} (default true): false gives the arrow back to the old desk roads. */
    public static boolean enabled() {
        AetherionQuests plugin = AetherionQuests.getInstance();
        return plugin != null && plugin.getConfig().getBoolean("strands.enabled", true);
    }

    private static boolean flag(Player player, String key) {
        return MountChain.flag(player, key);
    }

    private static void mark(Player player, String key) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (player != null && plugin != null && plugin.getPlayerQuestStorage() != null) {
            plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), key);
        }
    }

    private static void unmark(Player player, String key) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (player != null && plugin != null && plugin.getPlayerQuestStorage() != null) {
            plugin.getPlayerQuestStorage().clearStarterKit(player.getUniqueId(), key);
        }
    }

    private static String pickMark(Pick pick) {
        return "strand_pick_" + pick.name().toLowerCase(Locale.ROOT);
    }

    /** A road was picked by hand (Mining included). */
    private static boolean explicitPick(Player player) {
        for (Pick pick : Pick.values()) {
            if (flag(player, pickMark(pick))) {
                return true;
            }
        }
        return false;
    }

    /** The strand this player follows; nothing picked yet means ★ Mining. */
    public static Pick pick(Player player) {
        for (Pick pick : Pick.values()) {
            if (pick != Pick.MINE && flag(player, pickMark(pick))) {
                return pick;
            }
        }
        return Pick.MINE;
    }

    public static Pick parse(String key) {
        if (key == null) {
            return null;
        }
        return switch (key.toLowerCase(Locale.ROOT)) {
            case "mine", "mining" -> Pick.MINE;
            case "farm", "farming" -> Pick.FARM;
            case "forage", "foraging" -> Pick.FORAGE;
            case "fish", "fishing" -> Pick.FISH;
            case "none", "off" -> Pick.NONE;
            default -> null;
        };
    }

    /**
     * Miss Ledger has just handed over the choice and nothing is picked yet: the arrow waits (she names no step
     * before the player has chosen). After a while her recommendation, ★ Mining, takes over on its own.
     */
    private static boolean choosing(Player player) {
        Long until = CHOOSING.get(player.getUniqueId());
        if (until == null) {
            return false;
        }
        long now = Bukkit.getCurrentTick();
        if (now >= until || until - now > CHOOSE_TICKS) {
            CHOOSING.remove(player.getUniqueId());
            return false;
        }
        return true;
    }

    /** Stores the pick and drops the old arrow; the new strand's arrow follows on the next tick. */
    public static void choose(Player player, Pick pick) {
        if (player == null || pick == null) {
            return;
        }
        CHOOSING.remove(player.getUniqueId());
        for (Pick other : Pick.values()) {
            if (other != pick) {
                unmark(player, pickMark(other));
            }
        }
        mark(player, pickMark(pick));
        CACHE.remove(player.getUniqueId());
        QuestHint.clearPending(player);
    }

    public static void forget(UUID id) {
        CACHE.remove(id);
        CHOOSING.remove(id);
        TICKED.remove(id);
    }

    /** The strands run for this player: orientation done, the first horse out, Miss Ledger's closing seen. */
    public static boolean active(Player player, QuestManager quests) {
        return enabled() && player != null && quests != null && QuestStoryGate.tutorialDone(player, quests)
                && FirstSteps.step(player) == FirstSteps.Step.OPEN && flag(player, LEDGER_CLOSED);
    }

    /** Back from the horse, or past Ledger before her closing existed: she still has to close the intro. */
    public static boolean needsClosing(Player player, QuestManager quests) {
        return enabled() && player != null && quests != null && QuestStoryGate.tutorialDone(player, quests)
                && MountChain.flag(player, MountChain.MOUNT) && !flag(player, LEDGER_CLOSED);
    }

    // ------------------------------------------------------------------ the arrow

    /** The strand as the soft arrow (null: no strand arrow now). */
    public static MountChain.ThreadHint hint(Player player, QuestManager quests) {
        View view = view(player, quests);
        if (view == null || view.target() == null) {
            return null;
        }
        return new MountChain.ThreadHint(view.target(), view.label(), view.status(), view.place());
    }

    /** True when this arrow belongs to the strand the player follows (it may replace it). */
    public static boolean owns(Player player, String target) {
        if (target == null || player == null) {
            return false;
        }
        String id = target.toLowerCase(Locale.ROOT);
        if (COMMON.contains(id)) {
            return true;
        }
        return switch (pick(player)) {
            case MINE -> OWNED_MINE.contains(id);
            case FARM -> OWNED_FARM.contains(id);
            case FORAGE -> OWNED_FORAGE.contains(id);
            case FISH -> OWNED_FISH.contains(id);
            case NONE -> false;
        };
    }

    /** The strand points at exactly this target right now (QuestHint keeps the pin). */
    public static boolean isCurrent(Player player, QuestManager quests, String target) {
        View view = view(player, quests);
        return view != null && view.target() != null && target != null && view.target().equalsIgnoreCase(target);
    }

    /**
     * Always false since 2026-12-03: the Surveyor's first stamp opens the Mining Isle straight away, steel comes
     * after it. Kept for an older Items jar, whose SurveyorGui still asks by reflection.
     */
    public static boolean mineBeforeBoss(Player player) {
        return false;
    }

    /**
     * Ore trolls crawl out for this player (asked by Items {@code OreTrollListener}, by reflection). On the Mining
     * road they wait until the player is kitted: the Foreman's shift, the Mining Pickaxe 2, the copper set and a
     * booster in the pick are behind them (Robb 2026-12-03: full gear and a few boosters first, then the trolls).
     * Not before Miss Ledger's closing. Off the Mining road the old rule holds: from the Foreman's first shift on.
     */
    public static boolean trollsReady(Player player) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        QuestManager quests = plugin == null ? null : plugin.getQuestManager();
        if (player == null || quests == null) {
            return false;
        }
        try {
            if (!enabled() || (active(player, quests) && pick(player) != Pick.MINE)) {
                Quest shift = quests.getQuest("first_shift");
                QuestState state = shift == null ? null : quests.getQuestState(player, shift);
                return state == QuestState.ACTIVE || state == QuestState.READY || state == QuestState.COMPLETED;
            }
            if (!active(player, quests)) {
                return false;
            }
            Stage stage = currentMine(player, quests, Inv.of(player));
            return stage == null || !beforeTrolls(stage);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static boolean beforeTrolls(Stage stage) {
        return stage == Stage.M1A || kit(stage);
    }

    /** Layer 1: the player stands on a skill isle whose lesson has not reported back; the isle leads there. */
    public static boolean silentOnIsle(Player player) {
        if (player == null) {
            return false;
        }
        Location at = player.getLocation();
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            if (mining != null && mining.onMineIsle(at)) {
                return !SkillRoads.done(player, SkillRoads.Road.MINE);
            }
            de.aetherion.core.api.FarmAccess farm = AetherServices.farming();
            if (farm != null && farm.onFarmIsle(at)) {
                return !SkillRoads.done(player, SkillRoads.Road.FARM);
            }
            de.aetherion.core.api.FishAccess fish = AetherServices.fishing();
            if (fish != null && fish.onFishIsle(at)) {
                return !SkillRoads.done(player, SkillRoads.Road.FISH);
            }
            de.aetherion.core.api.ForageAccess forage = AetherServices.foraging();
            if (forage != null && forage.onForageIsle(at)) {
                return !SkillRoads.done(player, SkillRoads.Road.FORAGE);
            }
        } catch (LinkageError | RuntimeException ignored) {
            // an isle plugin missing or older: no layer 1
        }
        return false;
    }

    private static boolean onMineIsle(Player player) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining != null && mining.onMineIsle(player.getLocation());
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /**
     * The step the strand stands on, or null: no strand arrow (switched off, not picked, silent on an isle, the strand
     * is done, or the player is not that far). Before Ledger's closing this is her own step.
     */
    public static View view(Player player, QuestManager quests) {
        if (!enabled() || player == null || quests == null || !player.isOnline()) {
            return null;
        }
        long now = Bukkit.getCurrentTick();
        Cached cached = CACHE.get(player.getUniqueId());
        if (cached != null && now - cached.tick() < 10L && now >= cached.tick()) {
            return cached.view();
        }
        View view;
        try {
            view = compute(player, quests);
        } catch (LinkageError | RuntimeException ex) {
            view = null;
        }
        CACHE.put(player.getUniqueId(), new Cached(now, view));
        return view;
    }

    private static View compute(Player player, QuestManager quests) {
        if (!QuestStoryGate.tutorialDone(player, quests) || !MountChain.flag(player, MountChain.MOUNT)) {
            return null;
        }
        if (!flag(player, LEDGER_CLOSED)) {
            return new View(Pick.MINE, "LEDGER", "ledger", LangPack.ui(player, "strand.label.ledger", "Talk to Miss Ledger · the roads"),
                    LangPack.ui(player, "strand.status.ledger", "Next: Miss Ledger in the capital. Your file is ready for her stamp."),
                    LangPack.say(player, "strand.goal.ledger", "Miss Ledger"), LangPack.ui(player, "strand.place.capital", "the capital"),
                    null, null);
        }
        Pick pick = pick(player);
        if (pick == Pick.NONE || silentOnIsle(player) || choosing(player)) {
            return null;
        }
        Inv inv = Inv.of(player);
        return switch (pick) {
            case MINE -> mine(player, quests, inv);
            case FARM -> farm(player, quests, inv);
            case FORAGE -> forage(player, quests, inv);
            case FISH -> fish(player, quests, inv);
            case NONE -> null;
        };
    }

    // ------------------------------------------------------------------ strand 1: ★ Mining

    /**
     * The order is the road (Robb 2026-12-05: "wieso macht man direkt ne spitzhacke auf lvl 2-3, bevor man seine
     * rüstung hat? rüstung. loadout lernen. Pickaxe höher. booster drauf. loop."): shift, armour (M1B), the
     * loadouts (M1L), the Mining Pickaxe 2 (M1P), the booster in it (M1C), then the trolls.
     */
    private enum Stage { M1A, M1B, M1L, M1P, M1C, M1T, M2, M3, M1D, B1, B2, B3, M4, M5, M7, M8 }

    private static Stage currentMine(Player player, QuestManager quests, Inv inv) {
        Stage[] all = Stage.values();
        boolean[] got = new boolean[all.length];
        for (Stage s : all) {
            got[s.ordinal()] = achieved(player, quests, inv, s);
        }
        // the signature is reachable (Mining 20 and a Crystal Find in the bag): it overtakes the coal delivery
        boolean sigReachable = miningLevel(player) >= 20 && inv.crystal > 0;
        for (Stage s : all) {
            if (got[s.ordinal()]) {
                continue;
            }
            boolean overtaken = false;
            for (int j = s.ordinal() + 1; j < all.length && !overtaken; j++) {
                if (got[j] && overtakes(all[j], s)) {
                    overtaken = true;
                }
            }
            if (s == Stage.M4 && sigReachable) {
                overtaken = true;
            }
            if (!overtaken) {
                return s;
            }
        }
        return null;
    }

    private static boolean overtakes(Stage later, Stage earlier) {
        if (earlier == Stage.M2 || earlier == Stage.M1T) {
            return false;
        }
        if (steel(later) != steel(earlier)) {
            // the second chapter and the mining road never skip each other
            return false;
        }
        return !(kit(earlier) && (kit(later) || later == Stage.M1T));
    }

    /** The kit steps before the trolls: pick, armour, booster. */
    private static boolean kit(Stage stage) {
        return stage == Stage.M1P || stage == Stage.M1B || stage == Stage.M1L || stage == Stage.M1C;
    }

    /** The second chapter: the iron for hook and blade, Vex, Cinder, the first boss. */
    private static boolean steel(Stage stage) {
        return stage == Stage.M1D || stage == Stage.B1 || stage == Stage.B2 || stage == Stage.B3;
    }

    private static boolean achieved(Player player, QuestManager quests, Inv inv, Stage stage) {
        return switch (stage) {
            case M1A -> QuestStoryGate.questCompleted(player, quests, "first_shift");
            case M1P -> pick2Seen(player, quests, inv);
            case M1B -> remember(player, SEEN_M1B, inv.armourPieces >= 4 && inv.charm);
            // the Loadouts page was opened once with the set made (a kit finished before this step counts too)
            case M1L -> flag(player, LOADOUT_SEEN) || flag(player, SEEN_M1C);
            case M1C -> remember(player, SEEN_M1C, inv.pick2 && inv.coreBoosted);
            case M1T -> SkillRoads.mineOpen(player);
            case M2 -> SkillRoads.done(player, SkillRoads.Road.MINE) || knowsMineIsle(player);
            case M3 -> remember(player, SEEN_M3, inv.pick3);
            case M1D -> remember(player, SEEN_M1D, inv.iron >= ironNeed(player, inv));
            case B1 -> QuestStoryGate.questCompleted(player, quests, "lesson_steel") && swordSeen(player, inv);
            case B2 -> MountChain.flag(player, HookChain.DONE) || remember(player, SEEN_HOOK, inv.hook);
            case B3 -> riteBossKilled(player);
            case M4 -> QuestStoryGate.questCompleted(player, quests, "coal_audit") && quests.getQuest("coal_audit") != null;
            case M5 -> QuestStoryGate.questCompleted(player, quests, "signature_crystal")
                    && quests.getQuest("signature_crystal") != null;
            case M7 -> miningLevel(player) >= 30;
            // the way on: Kalle's Chain Shaft into the Lullveins (done once down there, or while they are closed)
            case M8 -> miningLevel(player) >= 30 && (lullKnown(player) || !lullOpen(player));
        };
    }

    /** The Mining Pickaxe 2 (or better) was seen; the first time Temper's old pay for it goes out, once. */
    private static boolean pick2Seen(Player player, QuestManager quests, Inv inv) {
        boolean before = flag(player, SEEN_M1P);
        boolean now = remember(player, SEEN_M1P, inv.pick2);
        if (now && !before) {
            MountChain.pickMade(player, quests);
        }
        return now;
    }

    private static boolean remember(Player player, String key, boolean now) {
        if (flag(player, key)) {
            return true;
        }
        if (now) {
            mark(player, key);
        }
        return now;
    }

    private static boolean swordSeen(Player player, Inv inv) {
        remember(player, SEEN_SWORD2, inv.sword2);
        return remember(player, SEEN_SWORD, inv.sword || inv.sword2);
    }

    /** Six for Cinder, and 32 more for the iron blade unless it was made already. */
    private static int ironNeed(Player player, Inv inv) {
        return IRON_FOR_HOOK + (remember(player, SEEN_SWORD2, inv.sword2) ? 0 : IRON_FOR_BLADE);
    }

    /** Robb 2026-12-04: players never learned the teleport commands; off the isle the hint names it. */
    private static String quickWay(Player player) {
        return " " + LangPack.ui(player, "strand.status.quick_mining", "Quick way there: /mining.");
    }

    private static boolean lullOpen(Player player) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining != null && mining.lullveinsOpenFor(player);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static boolean lullKnown(Player player) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining != null && mining.knowsLullveins(player);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /** Talked to this Mining Isle NPC once ({@code mine_otto} …); an older Mining jar answers true (no detour). */
    private static boolean metIsleNpc(Player player, String id) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining == null || mining.metIsleNpc(player, id) || !mining.onMineIsle(player.getLocation());
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    private static int contractsReady(Player player) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining == null ? 0 : mining.contractsReady(player);
        } catch (LinkageError | RuntimeException ex) {
            return 0;
        }
    }

    private static boolean knowsMineIsle(Player player) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining != null && mining.knowsIsle(player);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /** A rite boss (T1, the four of the powder altar) stands in this player's Codex. */
    public static boolean riteBossKilled(Player player) {
        return firstRiteBoss(player) != null;
    }

    private static String firstRiteBoss(Player player) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            if (items == null || items.getCodex() == null) {
                return null;
            }
            for (String boss : RITE_BOSSES) {
                if (items.getCodex().bossKills(player, boss) > 0L) {
                    return boss;
                }
            }
        } catch (LinkageError | RuntimeException ignored) {
        }
        return null;
    }

    private static int miningLevel(Player player) {
        return skillLevel(player, AetherSkill.Category.MINING);
    }

    private static int skillLevel(Player player, AetherSkill.Category category) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null || items.getSkills() == null ? 0 : items.getSkills().skillLevel(player, category);
        } catch (LinkageError | RuntimeException ex) {
            return 0;
        }
    }

    private static int accountLevel(Player player) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null || items.getSkills() == null ? 0 : items.getSkills().accountLevel(player);
        } catch (LinkageError | RuntimeException ex) {
            return 0;
        }
    }

    private static View mine(Player player, QuestManager quests, Inv inv) {
        Stage stage = currentMine(player, quests, inv);
        if (stage == null) {
            return null;
        }
        String mine = LangPack.ui(player, "strand.place.mine", "Shabby Mine");
        String borderlands = LangPack.ui(player, "strand.place.borderlands", "Borderlands");
        return switch (stage) {
            case M1A -> {
                if (flag(player, FOREMAN_TALENT) && !miningTalentSet(player) && miningTalentOpen(player)) {
                    // his small extra step (Robb 2026-12-05): a Mining talent in a slot before he sends you down
                    yield new View(Pick.MINE, stage.name(), ANYWHERE,
                            LangPack.ui(player, "strand.label.m1a_talent", "Set a Mining talent · Journal › Character › Skills"),
                            LangPack.ui(player, "strand.status.m1a_talent",
                                    "Next: put a Mining talent into a talent slot (Journal › Character › Skills). Then the Shaft Foreman sends you down."),
                            LangPack.say(player, "strand.goal.foreman", "the Shaft Foreman in the Shabby Mine"), null, "SKILLS", "MINING");
                }
                yield view(stage, "foreman", LangPack.ui(player, "hint_label.foreman_shift", "Talk to the Shaft Foreman · first shift"),
                        LangPack.ui(player, "strand.status.m1a_shift",
                                "Next: the Shaft Foreman in the Shabby Mine. His first shift pays 32 iron, the iron for your Mining Pickaxe 2."),
                        LangPack.say(player, "strand.goal.foreman", "the Shaft Foreman in the Shabby Mine"), mine);
            }
            case M1P -> {
                String status = LangPack.ui(player, "strand.status.m1c_pick",
                        "Next: the Mining Pickaxe 2, your pick with 32 iron and 32 coal, in the Recipe Book. Your own booster goes into it after.");
                if (inv.iron >= 32 && inv.coal >= 32) {
                    yield craft(stage, LangPack.ui(player, "hint_label.craft_pick2", "Craft: Mining Pickaxe 2 · Recipe Book"),
                            status, LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), "mining_pickaxe_2");
                }
                yield view(stage, ORE, LangPack.ui(player, "strand.label.m1c_pick", "Mine iron {i}/32 and coal {c}/32 · ore hall")
                                .replace("{i}", Integer.toString(Math.min(32, inv.iron)))
                                .replace("{c}", Integer.toString(Math.min(32, inv.coal))),
                        status, LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), mine);
            }
            case M1B -> {
                String status = LangPack.ui(player, "strand.status.m1b",
                        "Next: Mining Armour from copper and a Survey Token, both in the Recipe Book. The copper is in the ore hall.");
                String next = inv.nextMiningPiece();
                if (next != null && inv.copper >= inv.copperForSet()) {
                    yield craft(stage, LangPack.ui(player, "strand.label.m1b_craft", "Craft: Mining Armour and Token · Recipe Book"),
                            status, LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), next);
                }
                yield view(stage, ORE, LangPack.ui(player, "strand.label.m1b", "Mine copper, then craft: Mining Armour {a}/4 · Survey Token {t}/1")
                                .replace("{a}", Integer.toString(Math.min(4, inv.armourPieces)))
                                .replace("{t}", inv.charm ? "1" : "0"),
                        status, LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), mine);
            }
            case M1L -> new View(Pick.MINE, stage.name(), ANYWHERE,
                    LangPack.ui(player, "strand.label.m1l", "Open your Loadouts · Journal › Character › Loadouts"),
                    LangPack.ui(player, "strand.status.m1l",
                            "Next: your Mining set has a home in the Loadouts (Journal › Character › Loadouts). One click there swaps the whole set; your fighting set waits in the wardrobe."),
                    LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), null, "LOADOUTS", null);
            case M1C -> {
                if (!inv.pick2) {
                    String status = LangPack.ui(player, "strand.status.m1c_pick",
                            "Next: the Mining Pickaxe 2, your pick with 32 iron and 32 coal, in the Recipe Book. Your own booster goes into it after.");
                    if (inv.iron >= 32 && inv.coal >= 32) {
                        yield craft(stage, LangPack.ui(player, "hint_label.craft_pick2", "Craft: Mining Pickaxe 2 · Recipe Book"),
                                status, LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), "mining_pickaxe_2");
                    }
                    yield view(stage, ORE, LangPack.ui(player, "strand.label.m1c_pick", "Mine iron {i}/32 and coal {c}/32 · ore hall")
                                    .replace("{i}", Integer.toString(Math.min(32, inv.iron)))
                                    .replace("{c}", Integer.toString(Math.min(32, inv.coal))),
                            status, LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), mine);
                }
                String status = LangPack.ui(player, "strand.status.m1c_booster",
                        "Next: your own booster. Nine coal blocks make a Coal Booster; set it into your Mining Pickaxe 2 at the anvil. Every piece holds fourteen.");
                if (inv.boosterItem) {
                    yield new View(Pick.MINE, stage.name(), ANYWHERE,
                            LangPack.ui(player, "strand.label.m1c_socket", "Set the booster into your pick · anvil"), status,
                            // focus: the anvil's call ring marks the pickaxe alone (Robb 2026-12-06: every tool but
                            // the pick wore the ring, because it went to the first three pieces that fit)
                            LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), null, "ANVIL", "pickaxe");
                }
                if (inv.coal >= 81) {
                    if (inv.coalBlocks < 9) {
                        // the recipe takes nine coal BLOCKS: loose coal has to go through the workbench first
                        yield new View(Pick.MINE, stage.name(), ANYWHERE,
                                LangPack.ui(player, "strand.label.m1c_blocks", "Press coal into blocks {n}/9 · Crafting")
                                        .replace("{n}", Integer.toString(inv.coalBlocks)),
                                LangPack.ui(player, "strand.status.m1c_blocks",
                                        "Next: press your coal into coal blocks. Nine coal make one block in Crafting; nine blocks make the Coal Booster in the Recipe Book."),
                                LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), null, "CRAFTING", null);
                    }
                    yield craft(stage, LangPack.ui(player, "strand.label.m1c_booster_craft", "Craft: Coal Booster · Recipe Book"),
                            status, LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), "coal_booster");
                }
                yield view(stage, ORE, LangPack.ui(player, "strand.label.m1c_coal", "Mine coal {c}/81 for your booster · ore hall")
                                .replace("{c}", Integer.toString(Math.min(81, inv.coal))),
                        status, LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), mine);
            }
            case M1T -> {
                String goal = LangPack.say(player, "strand.goal.trolls", "the ore trolls in the Shabby Mine");
                if (hasPage(player)) {
                    yield view(stage, "surveyor", LangPack.ui(player, "strand.label.surveyor", "Bring your page to the Surveyor · he stamps it"),
                            LangPack.ui(player, "strand.status.m1t_page",
                                    "Next: the Surveyor, deeper in the Shabby Mine. He stamps your page into a tool of its own, and that opens the Mining Isle."),
                            LangPack.say(player, "strand.goal.surveyor", "the Surveyor, deeper in the Shabby Mine"), mine);
                }
                if (trollOut(player)) {
                    yield view(stage, TROLL, LangPack.ui(player, "strand.label.troll", "Hit the Ore Troll with your pickaxe"),
                            LangPack.ui(player, "strand.status.m1t_troll",
                                    "An ore troll is out. Strike it with your pickaxe: it carries a blueprint page."),
                            goal, mine);
                }
                yield view(stage, ORE, LangPack.ui(player, "strand.label.trolls", "Mine ore here until an Ore Troll crawls out"),
                        LangPack.ui(player, "strand.status.m1t_trolls",
                                "Next: keep mining in the Shabby Mine. Ore trolls crawl out of the veins now, and the first one carries a blueprint page for the Surveyor."),
                        goal, mine);
            }
            case M1D -> {
                int need = ironNeed(player, inv);
                String n = Math.min(need, inv.iron) + "/" + need;
                if (onMineIsle(player)) {
                    // the isle has iron too: no arrow back to the Shabby Mine
                    yield new View(Pick.MINE, stage.name(), ANYWHERE,
                            LangPack.ui(player, "strand.label.iron_any", "Mine iron {n} · anywhere").replace("{n}", n),
                            LangPack.ui(player, "strand.status.m1d_any", "Iron for hook and blade: {n}. Any iron counts, the isle's too.")
                                    .replace("{n}", n),
                            LangPack.say(player, "strand.goal.mining", "more Mining, wherever you dig"), null, null, null);
                }
                boolean inHall = nearOreHall(player);
                String status = inHall
                        ? LangPack.ui(player, "strand.status.m1d_hall", "Iron for hook and blade: {n}, here in the ore hall.")
                        .replace("{n}", n)
                        : LangPack.ui(player, "strand.status.m1d_steel",
                        "Next, the second chapter: steel. 38 iron for Cinder's hook and your iron blade, then Sergeant Vex at the Borderlands gate.");
                yield view(stage, ORE, LangPack.ui(player, "strand.label.iron", "Mine iron {n} · ore hall").replace("{n}", n), status,
                        LangPack.say(player, "strand.goal.ore_hall", "the ore hall of the Shabby Mine"), mine);
            }
            case B1 -> {
                if (QuestStoryGate.questCompleted(player, quests, "lesson_steel")) {
                    // the lesson is filed, the blade still missing (B1 counts both)
                    yield craft(stage, LangPack.ui(player, "strand.label.sword", "Craft: Combat Sword · Recipe Book"),
                            LangPack.ui(player, "strand.status.b1_sword",
                                    "Next: your Combat Sword, 2 cobblestone and a stick in the Recipe Book."),
                            LangPack.say(player, "strand.goal.vex", "Sergeant Vex at the Borderlands gate, east of Temper's forge"),
                            "combat_sword");
                }
                String status = LangPack.ui(player, "strand.status.b1",
                        "Next: Sergeant Vex at the Borderlands gate, east of Temper's forge.") + armourNote(player, inv);
                if (running(player, quests, "lesson_steel") && !swordSeen(player, inv)) {
                    status = status + " " + LangPack.ui(player, "strand.status.b1_recipe",
                            "Combat Sword: 2 cobblestone, 1 stick.")
                            + (inv.weakArmour() ? " " + LangPack.ui(player, "strand.status.b1_armour", "Combat armour: 24 cobblestone.") : "");
                    yield new View(Pick.MINE, stage.name(), FIELD, LangPack.ui(player, "strand.label.sword", "Craft: Combat Sword · Recipe Book"),
                            status, LangPack.say(player, "strand.goal.vex", "Sergeant Vex at the Borderlands gate, east of Temper's forge"),
                            borderlands, "RECIPES", "combat_sword");
                }
                yield view(stage, "vex", LangPack.ui(player, "strand.label.vex", "Talk to Sergeant Vex · Borderlands gate"), status,
                        LangPack.say(player, "strand.goal.vex", "Sergeant Vex at the Borderlands gate, east of Temper's forge"), borderlands);
            }
            case B2 -> b2(player, inv, borderlands, mine);
            case B3 -> b3(player, quests, inv, borderlands, mine);
            case M2 -> view(stage, MINE_PAD, LangPack.ui(player, "hint_label.mine_pad", "Take the jump pad to the Mining Isle"),
                    LangPack.ui(player, "strand.status.m2",
                            "Next: the Mining pad, then Old Wick on the Mining Isle, with the gold and lapis the Shabby Mine doesn't have."),
                    LangPack.say(player, "strand.goal.mine_isle", "the Mining Isle and Old Wick"), mine);
            case M3 -> {
                boolean onIsle = onMineIsle(player);
                String goal = LangPack.say(player, "strand.goal.otto", "Otto Brassbuckle on the Mining Isle");
                if (onIsle && !metIsleNpc(player, "mine_otto")) {
                    // Robb 2026-12-04: first Otto himself, then what the pickaxe needs
                    yield view(stage, OTTO, LangPack.ui(player, "strand.label.m3_otto", "Talk to Otto Brassbuckle · Contract Office"),
                            LangPack.ui(player, "strand.status.m3_otto",
                                    "Next: Otto Brassbuckle at the Contract Office. Talk to him: his contracts pay your way to the Diamond Mining Pickaxe."),
                            goal, LangPack.ui(player, "strand.place.mine_isle", "Mining Isle"));
                }
                int ready = onIsle ? contractsReady(player) : 0;
                if (ready > 0) {
                    // Robb 2026-12-04: after Otto, the card shows his contracts when there is one to hand in
                    yield view(stage, OTTO, LangPack.ui(player, ready == 1 ? "strand.label.m3_ready_one" : "strand.label.m3_ready",
                                    ready == 1 ? "Otto · a contract ready to hand in" : "Otto · {n} contracts ready to hand in")
                                    .replace("{n}", Integer.toString(ready)),
                            LangPack.ui(player, "strand.status.m3_ready",
                                    "Next: hand Otto what his contracts ask for at the Contract Office; the coins go towards the Diamond Mining Pickaxe."),
                            goal, LangPack.ui(player, "strand.place.mine_isle", "Mining Isle"));
                }
                String status = LangPack.ui(player, "strand.status.m3b",
                        "Next: the Diamond Mining Pickaxe in the Recipe Book: your Mining Pickaxe 2, 2 Compressed Copper and 2 Compressed Iron. Otto's contracts are separate jobs; they pay coins on the way.");
                if (inv.compCopper >= 2 && inv.compIron >= 2 && inv.pick2) {
                    yield craft(stage, LangPack.ui(player, "strand.label.m3_craft", "Craft: Diamond Mining Pickaxe · Recipe Book"),
                            status, goal, "mining_pickaxe_3");
                }
                String label = LangPack.ui(player, "strand.label.m3b", "For Pickaxe 3, mine and press: Comp. Copper {c}/2 · Comp. Iron {i}/2")
                        .replace("{c}", Integer.toString(Math.min(2, inv.compCopper)))
                        .replace("{i}", Integer.toString(Math.min(2, inv.compIron)));
                if (onIsle) {
                    // the Journal's Recipes tile wears the call ring here: it leads on to Pickaxe 3's page, where the
                    // Insta Craft button lists what is still missing (2026-12-09, Robb: "ist im journal recipes
                    // farblich markiert, aber wenn ich drauf gehe, wird nichts weiter angezeigt")
                    yield new View(Pick.MINE, stage.name(), ANYWHERE, label, status, goal, null, "RECIPES", "mining_pickaxe_3");
                }
                // off the isle the arrow leads to the pad: say so, not only what the pickaxe needs (Robb 2026-12-04:
                // "wieso hat es auf das portal zur insel gezeigt")
                yield view(stage, MINE_PAD, LangPack.ui(player, "strand.label.m3_pad",
                                "Jump to the Mining Isle · mine copper and iron for Pickaxe 3"), status + quickWay(player), goal,
                        LangPack.ui(player, "strand.place.mine_isle", "Mining Isle"));
            }
            case M4 -> {
                String ridge = LangPack.ui(player, "strand.place.ore_ridge", "Ore Ridge");
                int level = miningLevel(player);
                if (level < 8) {
                    yield new View(Pick.MINE, stage.name(), ANYWHERE,
                            LangPack.ui(player, "strand.label.mining", "Keep mining: Mining {n}/{goal}").replace("{n}", Integer.toString(level))
                                    .replace("{goal}", "8"),
                            LangPack.ui(player, "strand.status.m4_level",
                                    "Next: Mining 8. Then the Assayer on Ore Ridge takes Compressed Coal."),
                            LangPack.say(player, "strand.goal.mining", "more Mining, wherever you dig"), null, null, null);
                }
                String status = LangPack.ui(player, "strand.status.m4",
                        "Next: three Compressed Coal for the Assayer on Ore Ridge. 128 coal press into one in the Recipe Book.");
                if (inv.compCoal >= 3) {
                    yield view(stage, "ore_ledger", LangPack.ui(player, "strand.label.assayer", "Talk to the Assayer · Ore Ridge"), status,
                            LangPack.say(player, "strand.goal.assayer", "the Assayer on Ore Ridge"), ridge);
                }
                yield new View(Pick.MINE, stage.name(), ANYWHERE,
                        LangPack.ui(player, "strand.label.m4", "Press Compressed Coal {n}/3 · Pocket Press").replace("{n}", Integer.toString(inv.compCoal)),
                        status, LangPack.say(player, "strand.goal.assayer", "the Assayer on Ore Ridge"), null, "RECIPES",
                        inv.coal >= 128 ? CompressedResource.COAL.compressedId() : null);
            }
            case M5 -> {
                int level = miningLevel(player);
                if (level < 20) {
                    yield new View(Pick.MINE, stage.name(), ANYWHERE,
                            LangPack.ui(player, "strand.label.mining", "Keep mining: Mining {n}/{goal}").replace("{n}", Integer.toString(level))
                                    .replace("{goal}", "20"),
                            LangPack.ui(player, "strand.status.m5_level",
                                    "Next: Mining 20. Then the Assayer on Ore Ridge wants one Crystal Find, cracked by hand; keep the one from Old Wick's lesson."),
                            LangPack.say(player, "strand.goal.mining", "more Mining, wherever you dig"), null, null, null);
                }
                if (inv.crystal <= 0) {
                    yield view(stage, onMineIsle(player) ? ANYWHERE : MINE_PAD,
                            LangPack.ui(player, "strand.label.crystal", "Find a crystal: mine the geodes on the Mining Isle"),
                            LangPack.ui(player, "strand.status.m5_find",
                                    "Next: a Crystal Find for the Assayer. Geodes grow out of the Mining Isle's rock; crack one with your pick.")
                                    + (onMineIsle(player) ? "" : quickWay(player)),
                            LangPack.say(player, "strand.goal.mine_isle", "the Mining Isle and Old Wick"),
                            LangPack.ui(player, "strand.place.mine_isle", "Mining Isle"));
                }
                yield view(stage, "ore_ledger", LangPack.ui(player, "strand.label.assayer", "Talk to the Assayer · Ore Ridge"),
                        LangPack.ui(player, "strand.status.m5",
                                "Next: the Assayer on Ore Ridge. One Crystal Find, and he pays more than any buyer."),
                        LangPack.say(player, "strand.goal.assayer", "the Assayer on Ore Ridge"),
                        LangPack.ui(player, "strand.place.ore_ridge", "Ore Ridge"));
            }
            // Before the Lullveins the bag must press its own ore (Robb 2026-12-04: focus on the forge or its first
            // step, the press charm, on the Mining Isle: "andernfalls bekommt man hier in den veins nen anfall").
            case M7 -> !inv.press
                    ? new View(Pick.MINE, stage.name(), ANYWHERE,
                    LangPack.ui(player, "strand.label.m7_press", "Build a Pocket Press · it presses ore while you dig"),
                    LangPack.ui(player, "strand.status.m7_press",
                            "Next: a Pocket Press for your off hand (Recipe Book, Charms): two Compressed Cobblestone, one Compressed Coal, one Compressed Copper. It presses full stacks while you dig, so your bag holds out in the Lullveins. Mining {n}/30 goes on meanwhile.")
                            .replace("{n}", Integer.toString(miningLevel(player))),
                    LangPack.say(player, "strand.goal.mining", "more Mining, wherever you dig"), null, "RECIPES", "charm_press")
                    : new View(Pick.MINE, stage.name(), ANYWHERE,
                    LangPack.ui(player, "strand.label.mining", "Keep mining: Mining {n}/{goal}")
                            .replace("{n}", Integer.toString(miningLevel(player))).replace("{goal}", "30"),
                    LangPack.ui(player, "strand.status.m7", "Next: Mining 30, wherever you dig. It brings your first rarity seal."),
                    LangPack.say(player, "strand.goal.mining", "more Mining, wherever you dig"), null, null, null);
            case M8 -> view(stage, onMineIsle(player) ? CHAIN_SHAFT : MINE_PAD,
                    LangPack.ui(player, "strand.label.m8", "Take the lift to the Last Lamp · ride Kalle's Chain Shaft down"),
                    LangPack.ui(player, "strand.status.m8",
                            "Mining 30: the Lullveins are yours. Kalle's Chain Shaft on the floor of the mine, by the Last Lamp, takes you down; only there do diamonds grow.")
                            + (onMineIsle(player) ? "" : quickWay(player)),
                    LangPack.say(player, "strand.goal.kalle", "Kalle's Chain Shaft on the Mining Isle"),
                    LangPack.ui(player, "strand.place.mine_isle", "Mining Isle"));
        };
    }

    /** Cinder's hook: her offer, then silk, barb and bones near Vex's gate, the iron, the iron blade, then her knot. */
    private static View b2(Player player, Inv inv, String borderlands, String mine) {
        String goal = LangPack.say(player, "strand.goal.cinder", "Cinder at her camp in the Borderlands");
        if (!MountChain.flag(player, HookChain.ASKED) && !MountChain.flag(player, HookChain.PAID)) {
            return view(Stage.B2, "ash_scout", LangPack.ui(player, "hint_label.cinder", "Talk to Cinder · Borderlands"),
                    LangPack.ui(player, "strand.status.b2_cinder",
                            "Next: Cinder, the scout at her camp in the Borderlands. She ties grappling hooks."),
                    goal, borderlands);
        }
        if (MountChain.flag(player, HookChain.PAID)) {
            return view(Stage.B2, "ash_scout", LangPack.ui(player, "strand.label.cinder_tie", "Talk to Cinder · she ties your hook"),
                    LangPack.ui(player, "strand.status.b2_tie",
                            "Next: Cinder. Silk, barb and iron are in your bag; she ties the hook while you watch."),
                    goal, borderlands);
        }
        boolean blade = remember(player, SEEN_SWORD2, inv.sword2);
        boolean field = inv.silk < SILK || inv.barb < 1 || (!blade && inv.bones < BONES);
        if (field) {
            String counts = LangPack.ui(player, "strand.status.b2_counts", "Borderland Silk {silk} · Raider's Barb {barb} · Bones {bones}")
                    .replace("{silk}", Math.min(SILK, inv.silk) + "/" + SILK)
                    .replace("{barb}", Math.min(1, inv.barb) + "/1")
                    .replace("{bones}", (blade ? BONES : Math.min(BONES, inv.bones)) + "/" + BONES);
            String label = LangPack.ui(player, "strand.label.b2_field", "Hunt near Vex's gate: Silk {s} · Barb {b} · Bones {o}")
                    .replace("{s}", Math.min(SILK, inv.silk) + "/" + SILK)
                    .replace("{b}", Math.min(1, inv.barb) + "/1")
                    .replace("{o}", (blade ? BONES : Math.min(BONES, inv.bones)) + "/" + BONES);
            return view(Stage.B2, FIELD, label, counts, goal, borderlands);
        }
        int need = ironNeed(player, inv);
        if (inv.ironPlain < need) {
            String n = Math.min(need, inv.ironPlain) + "/" + need;
            return view(Stage.B2, ORE, LangPack.ui(player, "strand.label.iron", "Mine iron {n} · ore hall").replace("{n}", n),
                    LangPack.ui(player, "strand.status.m1d_hall", "Iron for hook and blade: {n}, here in the ore hall.").replace("{n}", n),
                    goal, mine);
        }
        if (!blade) {
            return craft(Stage.B2, LangPack.ui(player, "strand.label.sword2", "Craft: Iron Combat Sword · Recipe Book"),
                    LangPack.ui(player, "strand.status.b2_sword2",
                            "Next: the Iron Combat Sword in the Recipe Book: your Combat Sword, 32 iron and 16 bones. Keep six iron for Cinder."),
                    goal, "combat_sword_2");
        }
        return view(Stage.B2, "ash_scout", LangPack.ui(player, "strand.label.cinder_tie", "Talk to Cinder · she ties your hook"),
                LangPack.ui(player, "strand.status.b2_tie",
                        "Next: Cinder. Silk, barb and iron are in your bag; she ties the hook while you watch."),
                goal, borderlands);
    }

    /** The first rite boss: the iron blade if it is still open, the Warden's job, a spirit, the altar, and the boss that may still wait there. */
    private static View b3(Player player, QuestManager quests, Inv inv, String borderlands, String mine) {
        String goal = LangPack.say(player, "strand.goal.warden", "the Rite Warden in the Borderlands");
        if (callerBossAlive(player)) {
            return view(Stage.B3, ALTAR, LangPack.ui(player, "strand.label.altar", "Call your boss at the powder altar"),
                    LangPack.ui(player, "strand.status.b3_alive", "Your boss is still at the altar. It heals while you're away."),
                    goal, borderlands);
        }
        // Cinder ties the hook as soon as silk, barb and six iron are there, so the iron blade can still be open here.
        // It comes before the boss: the stone Combat Sword is no match for the altar.
        if (inv.sword && !remember(player, SEEN_SWORD2, inv.sword2)) {
            String status = LangPack.ui(player, "strand.status.b3_sword2",
                    "Next: the Iron Combat Sword before your first boss: your Combat Sword, 32 iron and 16 bones, in the Recipe Book.");
            if (inv.bones < BONES) {
                return view(Stage.B3, FIELD, LangPack.ui(player, "strand.label.b3_bones", "Hunt for bones {o} · near Vex's gate")
                        .replace("{o}", inv.bones + "/" + BONES), status, goal, borderlands);
            }
            if (inv.ironPlain < IRON_FOR_BLADE) {
                return view(Stage.B3, ORE, LangPack.ui(player, "strand.label.iron", "Mine iron {n} · ore hall")
                        .replace("{n}", inv.ironPlain + "/" + IRON_FOR_BLADE), status, goal, mine);
            }
            return craft(Stage.B3, LangPack.ui(player, "strand.label.sword2", "Craft: Iron Combat Sword · Recipe Book"),
                    status, goal, "combat_sword_2");
        }
        String extra = armourNote(player, inv);
        if (extra.isEmpty() && inv.weakArmour()) {
            extra = " " + LangPack.ui(player, "strand.status.b3_leather",
                    "Leather won't hold out here. Combat armour first: 24 cobblestone, Recipe Book.");
        }
        Quest rites = quests.getQuest("border_rites");
        QuestState state = rites == null ? null : quests.getQuestState(player, rites);
        boolean taken = state == QuestState.ACTIVE || state == QuestState.READY || state == QuestState.COMPLETED;
        if (!taken) {
            String status = LangPack.ui(player, "strand.status.b3_warden",
                    "Next: the Rite Warden. Your hook grabs any block up to 42 away.") + extra;
            if (holdsStoryStep(player, quests)) {
                status = status + " " + LangPack.ui(player, "strand.status.b3_story",
                        "You're holding a story step; the rite job would replace it.");
            }
            return view(Stage.B3, "rite_keeper", LangPack.ui(player, "strand.label.warden", "Talk to the Rite Warden · first boss"), status,
                    goal, borderlands);
        }
        if (!inv.spirit) {
            return view(Stage.B3, FIELD, LangPack.ui(player, "strand.label.spirit", "Slay a Borderlands Spirit · near Vex's gate"),
                    LangPack.ui(player, "strand.status.b3_no_spirit",
                            "No Borderlands Spirit yet: about one kill in twenty near Vex's gate drops one."),
                    goal, borderlands);
        }
        return view(Stage.B3, ALTAR, LangPack.ui(player, "strand.label.altar_go", "Call your spirit at the powder altar"),
                LangPack.ui(player, "strand.status.b3_altar",
                        "Next: the powder altar. Right-click the grey powder with your Borderlands Spirit.") + extra,
                goal, borderlands);
    }

    private static boolean callerBossAlive(Player player) {
        try {
            return BorderlandsRiteService.callerBossAlive(player.getUniqueId());
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static boolean holdsStoryStep(Player player, QuestManager quests) {
        Quest held = quests.findActiveOrReadyQuest(player);
        return held != null && held.getId() != null && held.getId().startsWith("lullaby_");
    }

    /** Mining armour still on (it takes the combat slots): put the combat set back on before the fight. */
    private static String armourNote(Player player, Inv inv) {
        return inv.miningWorn ? " " + LangPack.ui(player, "strand.status.armour_swap", "Put your combat armour back on first.") : "";
    }

    private static boolean nearOreHall(Player player) {
        Location hall = QuestHint.spotLocation(MineWay.ORE);
        return hall != null && hall.getWorld() != null && hall.getWorld().equals(player.getWorld())
                && hall.distanceSquared(player.getLocation()) < 40.0 * 40.0;
    }

    /** A living ore troll crawled out for this player (Items {@code OreTrollListener}). */
    private static boolean trollOut(Player player) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items != null && items.getOreTrollListener() != null
                    && items.getOreTrollListener().trollOf(player) != null;
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static boolean hasPage(Player player) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items != null && items.blueprintUnlocks() != null
                    && !items.blueprintUnlocks().collectedOf(player).isEmpty();
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static boolean running(Player player, QuestManager quests, String questId) {
        Quest quest = quests.getQuest(questId);
        QuestState state = quest == null ? null : quests.getQuestState(player, quest);
        return state == QuestState.ACTIVE || state == QuestState.READY;
    }

    // ------------------------------------------------------------------ strands 2 to 4, up to their isle

    private static View farm(Player player, QuestManager quests, Inv inv) {
        String place = LangPack.ui(player, "strand.place.clucksworth", "Clucksworth");
        if (!remember(player, SEEN_HOE, inv.hoe) && !SkillRoads.done(player, SkillRoads.Road.FARM)) {
            String status = LangPack.ui(player, "strand.status.fa1",
                    "Next: a Furrow Ledger on the Clucksworth fields. Cut wheat, then three wheat and two sticks in the Recipe Book; shoo the birds when they come for a Golden Hour.");
            if (inv.wheat >= 3) {
                return farmView("FA1", RECIPES, LangPack.ui(player, "strand.label.hoe_craft", "Craft: Furrow Ledger · Recipe Book"),
                        status, LangPack.say(player, "strand.goal.farmer", "the Farmer on the Clucksworth fields"), null, "RECIPES", "farming_hoe");
            }
            return farmView("FA1", "farmer", LangPack.ui(player, "strand.label.farmer", "Talk to the Farmer · Clucksworth fields"), status,
                    LangPack.say(player, "strand.goal.farmer", "the Farmer on the Clucksworth fields"), place, null, null);
        }
        if (!SkillRoads.done(player, SkillRoads.Road.FARM)) {
            return farmView("FA2", FARM_PAD, LangPack.ui(player, "hint_label.farm_pad", "Take the jump pad to the Farming Isle"),
                    LangPack.ui(player, "strand.status.fa2",
                            "Next: the Farming Isle; Harlow at the far end of the barn knows the pad. From Farming 5, Soil Sense adds +18 Fortune and +12 Harvest there, on that isle only."),
                    LangPack.say(player, "strand.goal.farm_isle", "the Farming Isle"), place, null, null);
        }
        return null;
    }

    private static View farmView(String stage, String target, String label, String status, String goal, String place,
                                 String tile, String focus) {
        return new View(Pick.FARM, stage, target, label, status, goal, place, tile, focus);
    }

    private static View forage(Player player, QuestManager quests, Inv inv) {
        String place = LangPack.ui(player, "strand.place.lumber_camp", "Lumber Camp");
        if (!remember(player, SEEN_AXE, inv.axe) && !SkillRoads.done(player, SkillRoads.Road.FORAGE)) {
            String status = LangPack.ui(player, "strand.status.fo1",
                    "Next: a Kindling Hatchet at the Lumber Camp. Fell oak here, then three oak and two sticks in the Recipe Book; the hatchet grows with every tree.");
            if (inv.oak >= 3) {
                return new View(Pick.FORAGE, "FO1", RECIPES, LangPack.ui(player, "strand.label.axe_craft", "Craft: Kindling Hatchet · Recipe Book"),
                        status, LangPack.say(player, "strand.goal.forager", "the Forager at the Lumber Camp"), null, "RECIPES", "foraging_axe");
            }
            return new View(Pick.FORAGE, "FO1", "lumberjack", LangPack.ui(player, "strand.label.forager", "Talk to the Forager · Lumber Camp"), status,
                    LangPack.say(player, "strand.goal.forager", "the Forager at the Lumber Camp"), place, null, null);
        }
        if (!SkillRoads.done(player, SkillRoads.Road.FORAGE)) {
            return new View(Pick.FORAGE, "FO2", FORAGE_PAD, LangPack.ui(player, "hint_label.forage_pad", "Take the jump pad to the Foraging Isle"),
                    LangPack.ui(player, "strand.status.fo2",
                            "Next: the Foraging Isle; Twig near the camp shows you the pad. Birch and spruce for the next axe grow only there."),
                    LangPack.say(player, "strand.goal.forage_isle", "the Foraging Isle"), place, null, null);
        }
        return null;
    }

    private static View fish(Player player, QuestManager quests, Inv inv) {
        String place = LangPack.ui(player, "strand.place.harbour", "Anker Harbour");
        if (!QuestStoryGate.questCompleted(player, quests, "a_good_catch") && !SkillRoads.done(player, SkillRoads.Road.FISH)) {
            if (!inv.rod) {
                return new View(Pick.FISH, "FI1", "fishmonger", LangPack.ui(player, "strand.label.fishmonger", "Talk to the Fishmonger · Fish Market"),
                        LangPack.ui(player, "strand.status.fi1_rod",
                                "Next: your first rod. The Fishmonger at the Fish Market sells the Nibble Rod; then Tackle wants five fish."),
                        LangPack.say(player, "strand.goal.fishmonger", "the Fishmonger at the Fish Market"), place, null, null);
            }
            return new View(Pick.FISH, "FI1", "fisher", LangPack.ui(player, "strand.label.tackle", "Tackle · Anker Harbour"),
                    LangPack.ui(player, "strand.status.fi1",
                            "Next: five fish for Tackle, from any water. Keep a blade handy: now and then something bigger bites back."),
                    LangPack.say(player, "strand.goal.tackle", "Tackle at Anker Harbour"), place, null, null);
        }
        if (!SkillRoads.done(player, SkillRoads.Road.FISH)) {
            return new View(Pick.FISH, "FI2", FISH_PAD, LangPack.ui(player, "hint_label.fish_pad", "Take the jump pad to the Fishing Isle"),
                    LangPack.ui(player, "strand.status.fi2",
                            "Next: the Fishing Isle, far out west past the Old Shrine. From Fishing 5, Lake Sense adds +20 Fish Catch there, on that isle only."),
                    LangPack.say(player, "strand.goal.fish_isle", "the Fishing Isle"), place, null, null);
        }
        return null;
    }

    /** A strand that ran to its end (or is not built further yet): what the isle and the mainland offer now. */
    private static String doneLine(Player player, Pick pick) {
        return switch (pick) {
            case MINE -> LangPack.ui(player, "strand.status.mine_done",
                    "Mining is yours. Otto's contracts and the deeper rock keep paying.");
            case FARM -> LangPack.ui(player, "strand.status.farm_done",
                    "Hattie's Harvest Orders on the isle pay for crops; Larder in the capital takes Compressed Wheat any time.");
            case FORAGE -> LangPack.ui(player, "strand.status.forage_done",
                    "The Canopy Clerk at the Landing takes Compressed oak, birch and spruce from Foraging 5.");
            case FISH -> LangPack.ui(player, "strand.status.fish_done",
                    "Odile keeps the Angler's Log on the isle; the Dock Scaler at Anker Harbour takes Compressed Cod from Fishing 10.");
            case NONE -> LangPack.ui(player, "strand.status.none",
                    "No arrow. Pick a road at Miss Ledger or in the Journal whenever you like.");
        };
    }

    // ------------------------------------------------------------------ view helpers

    private static View view(Stage stage, String target, String label, String status, String goal, String place) {
        return new View(Pick.MINE, stage.name(), target, label, status, goal, place, null, null);
    }

    private static View craft(Stage stage, String label, String status, String goal, String focus) {
        return new View(Pick.MINE, stage.name(), RECIPES, label, status, goal, null, "RECIPES", focus);
    }

    /** The strand's name as the Journal and the chips show it. */
    public static String name(Player player, Pick pick) {
        return switch (pick) {
            case MINE -> LangPack.ui(player, "strand.name_mine", "★ Mining");
            case FARM -> LangPack.ui(player, "strand.name_farm", "Farming");
            case FORAGE -> LangPack.ui(player, "strand.name_forage", "Foraging");
            case FISH -> LangPack.ui(player, "strand.name_fish", "Fishing");
            case NONE -> LangPack.ui(player, "strand.name_none", "No arrow");
        };
    }

    /** What the strand says right now (its status line, or the end line), for Ledger, /aquest strand and /guide. */
    public static String statusLine(Player player, QuestManager quests) {
        View view = view(player, quests);
        if (view != null) {
            return view.status();
        }
        return doneLine(player, pick(player));
    }

    // ------------------------------------------------------------------ the Journal

    /** The strand as one Journal line (Today): its step with counters, where that is, the status line. */
    public static QuestProgressAccess.JournalQuest journalLine(Player player, QuestManager quests, boolean tracked) {
        View view = view(player, quests);
        if (view == null) {
            return null;
        }
        Location target = view.target() == null ? null : QuestHint.locate(player, view.target());
        String title = "LEDGER".equals(view.stage())
                ? LangPack.ui(player, "strand.title_roads", "The roads")
                : name(player, view.strand());
        return new QuestProgressAccess.JournalQuest("strand", title, view.status(), false, tracked,
                de.aetherion.core.api.JournalText.t(view.label()), target == null ? null : view.place(), target);
    }

    /** The Journal tile a craft or socket step lives in (the Recipe Book, the anvil), with the status as the tip. */
    public static QuestProgressAccess.JournalCall journalCall(Player player, QuestManager quests) {
        View view = view(player, quests);
        if (view == null || view.journalTile() == null) {
            return null;
        }
        return new QuestProgressAccess.JournalCall(view.journalTile(), view.status(), view.focus());
    }

    /** The road tile on the Journal's Today page: which strand has the arrow, its step, and that a click switches. */
    public static QuestProgressAccess.StrandTile strandTile(Player player, QuestManager quests) {
        if (!active(player, quests)) {
            return null;
        }
        Pick pick = pick(player);
        boolean german = LangPack.german(player);
        List<String> lore = new ArrayList<>();
        lore.add((german ? "§7Dein Weg: §f" : "§7Your road: §f") + name(player, pick));
        View view = view(player, quests);
        if (view != null) {
            lore.add("§7" + de.aetherion.core.api.JournalText.t(view.label()));
        }
        lore.add("");
        lore.add("§8" + statusLine(player, quests));
        lore.add("");
        lore.add(german ? "§eKlicken: Weg wechseln oder Pfeil aus" : "§eClick: switch road or arrow off");
        return new QuestProgressAccess.StrandTile(name(player, pick), lore);
    }

    // ------------------------------------------------------------------ Miss Ledger

    /**
     * Ledger closes the intro (design 3.5): her stamp film, the card "THE ROADS ARE OPEN", then the four roads as
     * chips (classic chat: clickable lines).
     *
     * <p>2026-12-05 (Robb's third run: "sie wiederholt sich, und redet vom shaft foreman, obwohl man noch nix
     * ausgewählt hat"): she says ONE line, everything is open and she would start with Mining, and hands over the
     * choice. The strand's own step (the Shaft Foreman for Mining) is only named once a road is picked.
     */
    public static void ledgerClosing(Player player, QuestNPC ledger, QuestManager quests) {
        if (player == null || ledger == null) {
            return;
        }
        mark(player, FirstSteps.LEDGER_HORSE);
        mark(player, LEDGER_CLOSED);
        if (!explicitPick(player)) {
            CHOOSING.put(player.getUniqueId(), Bukkit.getCurrentTick() + CHOOSE_TICKS);
        }
        CACHE.remove(player.getUniqueId());
        QuestHint.clearPending(player);
        Runnable rest = () -> {
            if (!player.isOnline()) {
                return;
            }
            say(player, ledger, LangPack.say(player, "strand.ledger_closing_open",
                    "Stamped and filed, {player}. Every road is open to you now. I would start with Mining, but the choice is yours."));
            later(55L, player, () -> {
                roadsCard(player, null);
                later(de.aetherion.quests.dialog.DialogPace.untilReplies(player), player, () -> offerRoads(player, ledger, quests));
            });
        };
        boolean staged = false;
        try {
            staged = de.aetherion.quests.ui.GraduationStamp.play(player, rest);
        } catch (LinkageError | RuntimeException ignored) {
        }
        if (!staged) {
            rest.run();
        }
    }

    /** The Loadouts page was opened: the strand's loadout step (after the Mining Armour) is done. */
    public static void loadoutsOpened(Player player) {
        if (player == null || flag(player, LOADOUT_SEEN) || !flag(player, SEEN_M1B)) {
            return;
        }
        mark(player, LOADOUT_SEEN);
        CACHE.remove(player.getUniqueId());
        QuestHint.clearPending(player);
    }

    // ------------------------------------------------------------------ the Shaft Foreman's talent step

    static final String FOREMAN_TALENT = "strand_foreman_talent";

    /**
     * The Shaft Foreman before his first shift (Robb 2026-12-05: "soll einem sagen, das man seinen skill auf nen
     * mining skill switchen soll. als kleiner extra schritt, bevor er einen losschickt"): no Mining talent in a
     * slot yet, so he asks for one and the arrow names the Journal page. True = handled, he keeps the shift back;
     * false = his normal talk (the talent sits, or there is none to set).
     */
    public static boolean foremanTalent(Player player, QuestNPC foreman, QuestManager quests) {
        if (!enabled() || player == null || foreman == null || quests == null
                || !QuestStoryGate.tutorialDone(player, quests) || !MountChain.flag(player, MountChain.MOUNT)) {
            return false;
        }
        Quest shift = quests.getQuest("first_shift");
        if (shift == null || quests.getQuestState(player, shift) != de.aetherion.quests.model.QuestState.AVAILABLE) {
            return false;
        }
        if (miningTalentSet(player) || !miningTalentOpen(player)) {
            return false;
        }
        if (!flag(player, FOREMAN_TALENT)) {
            mark(player, FOREMAN_TALENT);
            say(player, foreman, LangPack.say(player, "foreman.talent_first",
                    "Hold on, {player}. Nobody goes down my shaft with the wrong head on. Put a Mining talent in a slot first."));
            say(player, foreman, LangPack.say(player, "foreman.talent_where",
                    "Journal, Character, Skills. Swap one in, then talk to me again and the shift is yours."));
        } else {
            say(player, foreman, LangPack.say(player, "foreman.talent_again",
                    "Mining talent first: Journal, Character, Skills. Then the shift."));
        }
        CACHE.remove(player.getUniqueId());
        QuestHint.clearPending(player);
        return true;
    }

    private static boolean miningTalentSet(Player player) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            if (items == null || items.getSkills() == null) {
                return true;
            }
            for (AetherSkill skill : items.getSkills().equipped(player)) {
                if (skill.category() == AetherSkill.Category.MINING) {
                    return true;
                }
            }
            return false;
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    private static boolean miningTalentOpen(Player player) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            if (items == null || items.getSkills() == null) {
                return false;
            }
            for (AetherSkill skill : AetherSkill.values()) {
                if (skill.category() == AetherSkill.Category.MINING && items.getSkills().talentUnlocked(player, skill)) {
                    return true;
                }
            }
        } catch (LinkageError | RuntimeException ignored) {
        }
        return false;
    }

    /** Ledger's desk chip "Where next?" once the strands run: her status line and the four roads. */
    public static boolean deskPrompt(Player player, QuestNPC ledger, QuestManager quests) {
        if (!active(player, quests)) {
            return false;
        }
        say(player, ledger, statusLine(player, quests));
        later(de.aetherion.quests.dialog.DialogPace.untilReplies(player), player, () -> offerRoads(player, ledger, quests));
        return true;
    }

    private static void roadsCard(Player player, String goal) {
        boolean german = LangPack.german(player);
        boolean shown = false;
        try {
            shown = de.aetherion.quests.api.Cards.big(player,
                    LangPack.ui(player, "roads_open_title", "THE ROADS ARE OPEN"),
                    german ? "Deine Akte ist gestempelt" : "Your file is stamped",
                    List.of(LangPack.ui(player, "isles_open_subtitle", "§aForage §8· §eFarm §8· §bFishing §8· §6Mining")),
                    List.of(new ItemStack(Material.FILLED_MAP)),
                    goal == null ? null : (german ? "Als Nächstes: " : "Next: ") + goal,
                    "§d",
                    german ? "§d✦ §fDie Straßen sind offen" : "§d✦ §fThe roads are open");
        } catch (LinkageError | RuntimeException ignored) {
        }
        if (!shown) {
            SkillRoads.doorOpens(player);
        }
    }

    /** The four roads at Ledger: chips beside her, or clickable chat lines for classic chat. */
    private static void offerRoads(Player player, QuestNPC ledger, QuestManager quests) {
        if (player == null || !player.isOnline()) {
            return;
        }
        TalkUx talk = TalkUx.get();
        if (talk != null && talk.enabledFor(player)) {
            List<TalkUx.Choice> choices = new ArrayList<>();
            choices.add(chip(player, ledger, quests, Pick.MINE, NamedTextColor.GOLD,
                    LangPack.say(player, "ledger.isles.mine.echo", "Rock. Deep rock.")));
            choices.add(chip(player, ledger, quests, Pick.FARM, NamedTextColor.YELLOW,
                    LangPack.say(player, "ledger.roads.farm.echo", "Fields for me.")));
            choices.add(chip(player, ledger, quests, Pick.FORAGE, NamedTextColor.GREEN,
                    LangPack.say(player, "ledger.roads.forage.echo", "Trees, please.")));
            choices.add(chip(player, ledger, quests, Pick.FISH, NamedTextColor.AQUA,
                    LangPack.say(player, "ledger.roads.fish.echo", "I'll fish.")));
            if (talk.choices(player, ledger.getId(), ledger.getName(), choices)) {
                return;
            }
        }
        sendChooser(player, false);
    }

    private static TalkUx.Choice chip(Player player, QuestNPC ledger, QuestManager quests, Pick pick,
                                      NamedTextColor color, String echo) {
        return new TalkUx.Choice(chipLabel(player, pick), color, () -> {
            choose(player, pick);
            say(player, ledger, statusLine(player, quests));
            String held = heldQuestNote(player, quests);
            if (held != null) {
                say(player, ledger, held);
            }
        }, false, echo);
    }

    private static String chipLabel(Player player, Pick pick) {
        return switch (pick) {
            case MINE -> name(player, Pick.MINE);
            case FARM -> LangPack.say(player, "ledger.isles.farm.label", "Farming Isle");
            case FORAGE -> LangPack.say(player, "ledger.isles.forage.label", "Foraging Isle");
            case FISH -> LangPack.say(player, "ledger.isles.fish.label", "Fishing Isle");
            case NONE -> name(player, Pick.NONE);
        };
    }

    /** A held quest keeps the arrow until it is handed in (design 3.4); Ledger says so after a switch. */
    private static String heldQuestNote(Player player, QuestManager quests) {
        Quest held = quests == null ? null : quests.findActiveOrReadyQuest(player);
        if (held == null) {
            return null;
        }
        String title = org.bukkit.ChatColor.stripColor(LangPack.questTitle(player, held.getId(), held.getTitle()));
        return LangPack.say(player, "strand.ledger_held",
                "You still hold {quest}; the arrow stays there until you hand it in.").replace("{quest}", title);
    }

    /**
     * The roads as clickable chat lines (classic chat at Ledger, the Journal's road tile, {@code /aquest strand}).
     * {@code withNone} adds "No arrow".
     */
    public static void sendChooser(Player player, boolean withNone) {
        if (player == null) {
            return;
        }
        Pick current = pick(player);
        Component line = Component.text(LangPack.ui(player, "strand.chooser", "Roads:") + " ", NamedTextColor.GRAY);
        List<Pick> picks = new ArrayList<>(List.of(Pick.MINE, Pick.FARM, Pick.FORAGE, Pick.FISH));
        if (withNone) {
            picks.add(Pick.NONE);
        }
        for (Pick pick : picks) {
            NamedTextColor color = switch (pick) {
                case MINE -> NamedTextColor.GOLD;
                case FARM -> NamedTextColor.YELLOW;
                case FORAGE -> NamedTextColor.GREEN;
                case FISH -> NamedTextColor.AQUA;
                case NONE -> NamedTextColor.GRAY;
            };
            String label = (pick == current ? "✓ " : "") + chipLabel(player, pick);
            line = line.append(Component.text("[" + label + "]", color)
                            .clickEvent(ClickEvent.runCommand("/aquest strand pick " + pick.name().toLowerCase(Locale.ROOT)))
                            .hoverEvent(HoverEvent.showText(Component.text(name(player, pick), color))))
                    .append(Component.text(" "));
        }
        player.sendMessage(line);
    }

    /** {@code /aquest strand pick <road>}: store it and say where the arrow points now. */
    public static void pickByCommand(Player player, Pick pick, QuestManager quests) {
        if (player == null || pick == null) {
            return;
        }
        if (!active(player, quests)) {
            player.sendMessage(LangPack.ui(player, "strand.not_yet", "§7Miss Ledger opens the roads first."));
            return;
        }
        choose(player, pick);
        player.sendMessage("§6" + name(player, pick) + " §8· §7" + statusLine(player, quests));
        String held = heldQuestNote(player, quests);
        if (held != null) {
            player.sendMessage("§7" + held);
        }
    }

    /** {@code /aquest strand}: the road, its step and the status line, then the chooser. */
    public static void describe(Player player, QuestManager quests) {
        if (player == null) {
            return;
        }
        if (!active(player, quests)) {
            player.sendMessage(LangPack.ui(player, "strand.not_yet", "§7Miss Ledger opens the roads first."));
            return;
        }
        Pick pick = pick(player);
        View view = view(player, quests);
        player.sendMessage("§6" + name(player, pick) + (view == null ? "" : " §8· §f"
                + de.aetherion.core.api.JournalText.t(view.label())));
        player.sendMessage("§7" + statusLine(player, quests));
        sendChooser(player, true);
    }

    // ------------------------------------------------------------------ moments on the way

    /**
     * Every second per player (QuestHint's tick): the first rite boss card, the one warning at the altar line, the one
     * note that bones stay on the ground before Level 5.
     */
    public static void tick(Player player, QuestManager quests) {
        if (player == null || quests == null) {
            return;
        }
        long now = Bukkit.getCurrentTick();
        Long last = TICKED.get(player.getUniqueId());
        if (last != null && now - last < 20L && now >= last) {
            return;
        }
        TICKED.put(player.getUniqueId(), now);
        if (!active(player, quests) || pick(player) != Pick.MINE) {
            return;
        }
        try {
            String boss = flag(player, FIRST_BOSS_CARD) ? null : firstRiteBoss(player);
            if (boss != null) {
                mark(player, FIRST_BOSS_CARD);
                CACHE.remove(player.getUniqueId());
                bossCard(player, quests, boss);
                return;
            }
            if (!flag(player, ALTAR_WARNED) && !riteBossKilled(player) && pastAltarLine(player)) {
                mark(player, ALTAR_WARNED);
                String line = running(player, quests, "border_rites")
                        ? LangPack.ui(player, "strand.altar_warn_held",
                        "Past the altar come Sturdy and Brute mobs, and they hit far harder.")
                        : LangPack.ui(player, "strand.altar_warn",
                        "Rite Warden first: the rite only counts on his quest. Past the altar come Sturdy and Brute mobs, and they hit far harder.");
                de.aetherion.core.api.ActionBarLane.show(player, Component.text(line, NamedTextColor.RED), 140, 10);
                return;
            }
            if (!flag(player, LOADOUT_TOLD) && (flag(player, SEEN_M1B) || Inv.of(player).armourPieces >= 4)) {
                // the Mining set is made (Robb 2026-12-05): one card names the loadouts, where a set has its home
                mark(player, LOADOUT_TOLD);
                boolean german = LangPack.german(player);
                boolean shown = false;
                try {
                    shown = de.aetherion.quests.api.Cards.note(player, "✦",
                            german ? "Loadouts: dein Mining-Set hat ein Zuhause" : "Loadouts: your Mining set has a home",
                            List.of(german ? "§7Ein Klick dort wechselt das ganze Set." : "§7One click there swaps the whole set.",
                                    german ? "§7Dein Kampf-Set wartet so lange in der Garderobe." : "§7Your fighting set waits in the wardrobe meanwhile."),
                            german ? "Journal › Charakter › Loadouts" : "Journal › Character › Loadouts");
                } catch (LinkageError | RuntimeException ignored) {
                }
                if (!shown) {
                    de.aetherion.core.api.ActionBarLane.show(player, Component.text(german
                            ? "Mining-Set fertig: Journal › Charakter › Loadouts wechselt ganze Sets."
                            : "Mining set made: Journal › Character › Loadouts swaps whole sets.", NamedTextColor.GOLD), 140, 5);
                }
                return;
            }
            if (!flag(player, BONES_TOLD)) {
                View view = view(player, quests);
                if (view != null && "B2".equals(view.stage()) && FIELD.equals(view.target()) && accountLevel(player) < 5) {
                    mark(player, BONES_TOLD);
                    de.aetherion.core.api.ActionBarLane.show(player, Component.text(
                            LangPack.ui(player, "strand.bones_ground", "Bones stay on the ground until Level 5."),
                            NamedTextColor.GRAY), 100, 5);
                }
            }
        } catch (LinkageError | RuntimeException ignored) {
            // the moments are extras; the arrow works without them
        }
    }

    /** Near the powder altar and off the T1 lane: the waste past it (Sturdy and Brute). */
    private static boolean pastAltarLine(Player player) {
        Location at = player.getLocation();
        if (at.getWorld() == null || !at.getWorld().getName().equalsIgnoreCase(BorderlandsRiteService.ALTAR_WORLD)) {
            return false;
        }
        double dx = at.getX() - BorderlandsRiteService.ALTAR_X;
        double dz = at.getZ() - BorderlandsRiteService.ALTAR_Z;
        if (dx * dx + dz * dz > 60.0 * 60.0 || at.getY() < BorderlandsRiteService.ALTAR_Y - 15.0) {
            return false;
        }
        return !de.aetherion.items.world.WildlifeLooks.isBorderlandsT1Surface(at);
    }

    /** The first rite boss in the Codex: one big card, and where the strand goes now. */
    private static void bossCard(Player player, QuestManager quests, String bossId) {
        boolean german = LangPack.german(player);
        String name = bossId;
        for (BorderlandsRiteService.SpiritBoss boss : BorderlandsRiteService.T1) {
            if (boss.id().equalsIgnoreCase(bossId)) {
                name = boss.display();
            }
        }
        View next = view(player, quests);
        try {
            de.aetherion.quests.api.Cards.big(player,
                    german ? "ERSTER BOSS" : "FIRST BOSS",
                    name,
                    List.of(german ? "§7Der Ritus der Borderlands gehört dir." : "§7The Borderlands rite is yours.",
                            german ? "§7Jeder neue Spirit ruft wieder einen." : "§7Every new spirit calls another."),
                    List.of(new ItemStack(Material.WITHER_SKELETON_SKULL), new ItemStack(Material.GLASS_BOTTLE)),
                    next == null ? null : (german ? "Als Nächstes: " : "Next: ") + next.goal(),
                    "§c",
                    (german ? "§c✦ §fErster Boss: " : "§c✦ §fFirst boss: ") + name);
        } catch (LinkageError | RuntimeException ignored) {
        }
    }

    /** A quest was accepted: Vex's line for players without a blade, the Warden's first spirit (V16). */
    public static void onAccepted(Player player, Quest quest) {
        if (player == null || quest == null || quest.getId() == null) {
            return;
        }
        CACHE.remove(player.getUniqueId());
        if ("lesson_steel".equalsIgnoreCase(quest.getId())) {
            Inv inv = Inv.of(player);
            if (!inv.sword && !inv.sword2 && !flag(player, SEEN_SWORD)) {
                later(40L, player, () -> say(player, QuestNPCRegistry.getNPC("vex"), LangPack.say(player, "vex.no_blade",
                        "No blade yet? Two cobblestone and a stick, Recipe Book. Stone's in the Shabby Mine, trees past the gate.")));
            }
        } else if ("border_rites".equalsIgnoreCase(quest.getId())) {
            later(40L, player, () -> firstSpirit(player, QuestNPCRegistry.getNPC("rite_keeper")));
        }
    }

    /**
     * V16: whoever takes the Warden's rite job (or comes back with it running) without a Borderlands Spirit gets one,
     * once, for one of the four rite bosses like a drop. True when he handed one over.
     */
    public static boolean firstSpirit(Player player, QuestNPC warden) {
        if (player == null || !player.isOnline() || flag(player, FIRST_SPIRIT)) {
            return false;
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        QuestManager quests = plugin == null ? null : plugin.getQuestManager();
        if (quests == null || !running(player, quests, "border_rites") || Inv.of(player).spirit) {
            return false;
        }
        ItemStack vial;
        try {
            List<BorderlandsRiteService.SpiritBoss> pool = BorderlandsRiteService.T1;
            vial = BorderlandsRiteService.createSpirit(pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
        if (vial == null) {
            return false;
        }
        mark(player, FIRST_SPIRIT);
        de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(vial).values());
        say(player, warden, LangPack.say(player, "strand.warden_spirit",
                "Your first spirit is on me. After this one, the Borderlands pay them out."));
        CACHE.remove(player.getUniqueId());
        return true;
    }

    // ------------------------------------------------------------------ plumbing

    private static void say(Player player, QuestNPC npc, String line) {
        if (player == null || line == null) {
            return;
        }
        if (npc != null) {
            LivingNpcProfile.say(player, npc, line);
        } else {
            player.sendMessage("§f" + line);
        }
    }

    private static void later(long ticks, Player player, Runnable task) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            task.run();
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                task.run();
            }
        }, Math.max(1L, ticks));
    }

    /** One pass over the inventory (armour and off hand included) for everything the stages count. */
    private static final class Inv {
        int iron;
        int ironPlain;
        int coal;
        int coalBlocks;
        int copper;
        int bones;
        int silk;
        int barb;
        int wheat;
        int oak;
        int compCopper;
        int compIron;
        int compCoal;
        int crystal;
        int armourPieces;
        boolean helmet;
        boolean chest;
        boolean legs;
        boolean boots;
        boolean charm;
        /** A Pocket Press or Pocket Forge: ore is pressed while digging. */
        boolean press;
        boolean pick2;
        boolean pick3;
        boolean coreBoosted;
        boolean boosterItem;
        boolean sword;
        boolean sword2;
        boolean hook;
        boolean hoe;
        boolean axe;
        boolean rod;
        boolean spirit;
        boolean miningWorn;
        int combatWorn;

        boolean weakArmour() {
            return !miningWorn && combatWorn < 2;
        }

        /** The first Mining Armour piece (or the token) still missing, as its Recipe Book id. */
        String nextMiningPiece() {
            if (!helmet) {
                return "mining_helmet";
            }
            if (!chest) {
                return "mining_chestplate";
            }
            if (!legs) {
                return "mining_leggings";
            }
            if (!boots) {
                return "mining_boots";
            }
            return charm ? null : "charm_mining";
        }

        /** Copper the missing pieces still cost (helmet 5, chestplate 8, leggings 7, boots 4, token 2). */
        int copperForSet() {
            return (helmet ? 0 : 5) + (chest ? 0 : 8) + (legs ? 0 : 7) + (boots ? 0 : 4) + (charm ? 0 : 2);
        }

        static Inv of(Player player) {
            Inv inv = new Inv();
            ItemManager items = null;
            try {
                AetherionItems plugin = AetherionItems.getInstance();
                items = plugin == null ? null : plugin.getItemManager();
            } catch (LinkageError ignored) {
            }
            String compCopperId = CompressedResource.RAW_COPPER.compressedId();
            String compIronId = CompressedResource.RAW_IRON.compressedId();
            String compCoalId = CompressedResource.COAL.compressedId();
            for (ItemStack item : player.getInventory().getContents()) {
                if (item == null || item.getType().isAir()) {
                    continue;
                }
                int n = item.getAmount();
                Material type = item.getType();
                String id = items == null ? null : items.getItemId(item);
                if (item.hasItemMeta()) {
                    try {
                        if (BorderlandsRiteService.isSpirit(item)) {
                            inv.spirit = true;
                        }
                        if (de.aetherion.items.economy.Signatures.CRYSTAL_FIND.equals(
                                de.aetherion.items.economy.Signatures.idOf(item))) {
                            inv.crystal += n;
                        }
                    } catch (LinkageError | RuntimeException ignored) {
                    }
                }
                if (id == null) {
                    if (!item.hasItemMeta()) {
                        switch (type) {
                            case IRON_INGOT -> {
                                inv.iron += n;
                                inv.ironPlain += n;
                            }
                            case IRON_BLOCK -> inv.iron += 9 * n;
                            case COAL -> inv.coal += n;
                            case COAL_BLOCK -> {
                                inv.coal += 9 * n;
                                inv.coalBlocks += n;
                            }
                            case COPPER_INGOT -> inv.copper += n;
                            case COPPER_BLOCK -> inv.copper += 9 * n;
                            case BONE -> inv.bones += n;
                            case WHEAT -> inv.wheat += n;
                            case OAK_LOG -> inv.oak += n;
                            case FISHING_ROD -> inv.rod = true;
                            default -> {
                            }
                        }
                    } else if (type == Material.FISHING_ROD) {
                        inv.rod = true;
                    }
                    continue;
                }
                String lower = id.toLowerCase(Locale.ROOT);
                if (lower.startsWith("mining_helmet")) {
                    inv.helmet = true;
                } else if (lower.startsWith("mining_chestplate")) {
                    inv.chest = true;
                } else if (lower.startsWith("mining_leggings")) {
                    inv.legs = true;
                } else if (lower.startsWith("mining_boots")) {
                    inv.boots = true;
                } else if (lower.startsWith("charm_mining")) {
                    inv.charm = true;
                } else if (lower.equals("charm_press") || lower.equals("charm_forge")) {
                    inv.press = true;
                } else if (lower.equals("mining_pickaxe_2")) {
                    inv.pick2 = true;
                } else if (lower.equals("mining_pickaxe_3") || lower.equals("mining_pickaxe_4")
                        || lower.equals("mining_pickaxe_5")) {
                    inv.pick2 = true;
                    inv.pick3 = true;
                } else if (lower.equals("combat_sword")) {
                    inv.sword = true;
                } else if (lower.startsWith("combat_sword_")) {
                    inv.sword = true;
                    inv.sword2 = true;
                } else if (lower.equals("grappling_hook")) {
                    inv.hook = true;
                } else if (lower.startsWith("farming_hoe")) {
                    inv.hoe = true;
                } else if (lower.startsWith("foraging_axe")) {
                    inv.axe = true;
                } else if (lower.startsWith("fishing_rod")) {
                    inv.rod = true;
                } else if (lower.equals("borderland_silk")) {
                    inv.silk += n;
                } else if (lower.equals("raider_barb")) {
                    inv.barb += n;
                } else if (lower.equals(compCopperId)) {
                    inv.compCopper += n;
                } else if (lower.equals(compIronId)) {
                    inv.compIron += n;
                } else if (lower.equals(compCoalId)) {
                    inv.compCoal += n;
                } else if (lower.equals("coal_booster") || lower.equals("iron_booster") || lower.equals("gold_booster")
                        || lower.equals("diamond_booster")) {
                    inv.boosterItem = true;
                }
                // a core booster in any piece of gear the player carries (tools, weapons, armour)
                if (!inv.coreBoosted && items != null && type.getMaxDurability() > 0) {
                    try {
                        ItemStats stats = items.getItemStats(item);
                        if (stats != null && stats.getCoalBoosters() + stats.getIronBoosters() + stats.getGoldBoosters()
                                + stats.getDiamondBoosters() > 0) {
                            inv.coreBoosted = true;
                        }
                    } catch (LinkageError | RuntimeException ignored) {
                    }
                }
            }
            inv.armourPieces = (inv.helmet ? 1 : 0) + (inv.chest ? 1 : 0) + (inv.legs ? 1 : 0) + (inv.boots ? 1 : 0);
            if (items != null) {
                for (ItemStack worn : player.getInventory().getArmorContents()) {
                    String id = worn == null ? null : items.getItemId(worn);
                    if (id == null) {
                        continue;
                    }
                    if (id.startsWith("mining_")) {
                        inv.miningWorn = true;
                    } else if (id.startsWith("combat_")) {
                        inv.combatWorn++;
                    }
                }
            }
            return inv;
        }
    }
}
