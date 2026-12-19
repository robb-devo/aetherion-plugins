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
 * Wick's lesson (M2) and the Diamond Mining Pickaxe (M3). Then the isle's long road down: the Pocket Press and
 * Mining 30 (M7), Kalle's Chain Shaft into the Lullveins (M8) and the first loop down there, up to the drill Master
 * Gorm forges (M9). Strands 2 to 4 (Farming, Foraging, Fishing) run up to their isle lesson.
 * <p>
 * The road goes straight down and never turns to combat on the way (Robb 2026-12-09, after PGuy's test: "wir weisen
 * nicht irgendwo mittendrin auf combat hin ... will man den skill wechseln, kann man die welt erkunden ... oder man
 * geht zu miss ledger"). The old steel chapter (38 iron, Vex, Cinder's hook, the first rite boss) is no longer part
 * of it; Vex, Cinder and the Rite Warden still do their jobs for whoever walks up to them. The Assayer's coal and
 * his signature quest in Southridge left the road too (Robb: everything on the isle); the done line names them.
 * A stage counts as done when its own condition holds or a later stage is done (nobody is sent back), except: the
 * stamp (M1T) and the crossing (M2) are never skipped, and the three kit steps go one by one and are not skipped by
 * the stamp. Items a stage needs are remembered once seen.
 * <p>
 * The fifth road is combat (2026-12-09, {@link FightRoad}): Miss Ledger sends whoever picks it to Vex at the
 * Borderlands gate, and whoever walks up to Vex and takes his lesson has picked it. It stays in the Borderlands from
 * his ten kills to the Pathwarden.
 * <p>
 * The arrow rule: on a skill isle whose lesson runs, the strand is silent; a held quest keeps the arrow (and lends it
 * to the strand when it has no target of its own, {@code QuestCompass}); otherwise the strand points.
 */
public final class Strands {

    public enum Pick { MINE, FARM, FORAGE, FISH, COMBAT, NONE }

    /** Ledger's closing ran (players who saw her old two lines get it once more). */
    public static final String LEDGER_CLOSED = "strand_ledger_closed";
    private static final String ALTAR_WARNED = "strand_altar_warned";
    private static final String FIRST_BOSS_CARD = "strand_first_boss_card";
    private static final String SEEN_M1P = "strand_seen_m1p";
    private static final String SEEN_M1B = "strand_seen_m1b";
    private static final String SEEN_M1C = "strand_seen_m1c";
    static final String SEEN_SWORD = "strand_seen_sword";
    private static final String SEEN_M3 = "strand_seen_m3";
    private static final String SEEN_HOE = "strand_seen_farm_hoe";
    private static final String LOADOUT_TOLD = "strand_loadout_told";
    private static final String LOADOUT_SEEN = "strand_loadout_seen";
    private static final String SEEN_AXE = "strand_seen_forage_axe";
    private static final String SEEN_HOE2 = "strand_seen_farm_hoe2";
    private static final String SEEN_AXE2 = "strand_seen_forage_axe2";
    private static final String SEEN_AXE3 = "strand_seen_forage_axe3";
    private static final String SEEN_HOE3 = "strand_seen_farm_hoe3";
    private static final String SEEN_ROD2 = "strand_seen_fish_rod2";
    private static final String SEEN_ROD3 = "strand_seen_fish_rod3";
    /** The Stash's Journal page was opened once after the Quartermaster handed it over (2026-12-15). */
    private static final String STASH_SEEN = "strand_stash_seen";

    static final String ANYWHERE = QuestHint.SPOT_PREFIX + "anywhere";
    static final String RECIPES = QuestHint.SPOT_PREFIX + "recipe_book";
    private static final String ORE = QuestHint.SPOT_PREFIX + MineWay.ORE;
    /** The ore troll that crawled out for this player (QuestHint resolves it to where the troll is). */
    public static final String TROLL = QuestHint.SPOT_PREFIX + "ore_troll";
    static final String FIELD = QuestHint.SPOT_PREFIX + "steel_field";
    static final String ALTAR = QuestHint.SPOT_PREFIX + "altar";
    /** The waste past the altar line (Sturdy and Brute), and the Sinkhole's rim, the way down into the Crypt. */
    static final String FAR_FIELD = QuestHint.SPOT_PREFIX + "waste_far";
    static final String SINKHOLE = QuestHint.SPOT_PREFIX + "sinkhole";
    private static final String OTTO = QuestHint.SPOT_PREFIX + "mine_isle_otto";
    private static final String CHAIN_SHAFT = QuestHint.SPOT_PREFIX + "chain_shaft";
    private static final String MINE_PAD = QuestHint.SPOT_PREFIX + "mine_pad";
    private static final String FARM_PAD = QuestHint.SPOT_PREFIX + "farm_pad";
    /** Spots on the Farming Isle (Brightwater Steps): QuestHint asks Farming where its sluices and people are. */
    static final String FARM_ISLE = QuestHint.SPOT_PREFIX + "farm_isle_";
    private static final String FORAGE_PAD = QuestHint.SPOT_PREFIX + "forage_pad";
    /** Spots on the Foraging Isle (The Old Heart): QuestHint asks Foraging where its gates and people are. */
    static final String FORAGE_ISLE = QuestHint.SPOT_PREFIX + "forage_isle_";
    private static final String FISH_PAD = QuestHint.SPOT_PREFIX + "fish_pad";
    /** Spots on the Fishing Isle (Skywater): QuestHint asks Fishing where its gates, waters and people are. */
    static final String FISH_ISLE = QuestHint.SPOT_PREFIX + "fish_isle_";
    /** The lift stations' bells on the way down the Mining Isle (QuestHint asks the isle where they hang). */
    private static final String BELL_S2 = QuestHint.SPOT_PREFIX + "mine_bell_s2";
    private static final String BELL_S3 = QuestHint.SPOT_PREFIX + "mine_bell_s3";
    private static final String BELL_S4 = QuestHint.SPOT_PREFIX + "mine_bell_s4";

    static final String[] RITE_BOSSES = {"hollow_lurker", "mcnugget", "bridge_troll", "skuldugery"};

    /**
     * Arrows each strand may take over (the pad pins, ...). Mining keeps the Borderlands pins in its set although
     * combat is no part of its road any more: a pin left from a visit to Vex never outlasts the way down.
     */
    private static final Set<String> COMMON = Set.of("ledger", "quartermaster", RECIPES, ANYWHERE);
    private static final Set<String> OWNED_MINE = Set.of("surveyor", "foreman", ORE, TROLL, MINE_PAD, "vex", "ash_scout",
            "rite_keeper", FIELD, ALTAR, OTTO, CHAIN_SHAFT, "ore_ledger", "booster_tutor", "craftsman",
            BELL_S2, BELL_S3, BELL_S4);
    private static final Set<String> OWNED_FARM = Set.of("farmer", "farm_isle_guide", FARM_PAD);
    private static final Set<String> OWNED_FORAGE = Set.of("lumberjack", "forage_pad_guide", FORAGE_PAD);
    private static final Set<String> OWNED_FISH = Set.of("fishmonger", "fisher", FISH_PAD);
    private static final Set<String> OWNED_COMBAT = Set.of("vex", "ash_scout", "rite_keeper", "arena_proctor", FIELD,
            ALTAR, FAR_FIELD, SINKHOLE);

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

    static boolean flag(Player player, String key) {
        return MountChain.flag(player, key);
    }

    static void mark(Player player, String key) {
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
            case "combat", "kampf", "fight", "steel" -> Pick.COMBAT;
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
            case FARM -> OWNED_FARM.contains(id) || id.startsWith(FARM_ISLE);
            case FORAGE -> OWNED_FORAGE.contains(id) || id.startsWith(FORAGE_ISLE) || id.equals("canopy_clerk");
            case FISH -> OWNED_FISH.contains(id) || id.startsWith(FISH_ISLE);
            case COMBAT -> OWNED_COMBAT.contains(id);
            case NONE -> false;
        };
    }

    /** The strand points at exactly this target right now (QuestHint keeps the pin). */
    public static boolean isCurrent(Player player, QuestManager quests, String target) {
        View view = view(player, quests);
        return view != null && view.target() != null && target != null && view.target().equalsIgnoreCase(target);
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
            View first = StashDesk.running() ? stashStep(player, Pick.MINE) : null;
            if (first != null) {
                return first;
            }
            return new View(Pick.MINE, "LEDGER", "ledger", LangPack.ui(player, "strand.label.ledger", "Talk to Miss Ledger · the roads"),
                    LangPack.ui(player, "strand.status.ledger", "Next: Miss Ledger in the capital. Your file is ready for her stamp."),
                    LangPack.say(player, "strand.goal.ledger", "Miss Ledger"), LangPack.ui(player, "strand.place.capital", "the capital"),
                    null, null);
        }
        Pick pick = pick(player);
        if (pick == Pick.NONE || silentOnIsle(player) || choosing(player)) {
            return null;
        }
        View stash = stashStep(player, pick);
        if (stash != null) {
            return stash;
        }
        Inv inv = Inv.of(player);
        return switch (pick) {
            case MINE -> mine(player, quests, inv);
            case FARM -> farm(player, quests, inv);
            case FORAGE -> forage(player, quests, inv);
            case FISH -> fish(player, quests, inv);
            case COMBAT -> FightRoad.view(player, quests, inv);
            case NONE -> null;
        };
    }

    // ------------------------------------------------------------------ the Stash, on every road

    /**
     * The order since 2026-12-15 (Robb: "Miss Ledger, temper, quartermaster, miss ledger skill strang Wahl"): the
     * horse, then this step, then Miss Ledger's stamp with the choice of roads. Whoever has her stamp already gets it
     * on the road, as before.
     *
     * <p>The Stash (Robb 2026-12-15: "man wird irgendwie an den Stash rangeführt ... gerne noch mit roten Faden, erst
     * aber auch auf MMOR"): right after Ledger's stamp and the pick, whatever the road, the arrow goes to the
     * Quartermaster at the storehouse. He hands the Stash over ({@link StashDesk}), its Journal page is opened
     * once (like the Loadouts), and the road goes on where it stood. Down in the Lullveins the step stays in the
     * Journal without an arrow, like the Mining steps there.
     */
    /** With the horse, before Miss Ledger's stamp: the Quartermaster has not handed the Stash over yet. */
    static boolean stashFirst(Player player) {
        return enabled() && player != null && MountChain.flag(player, MountChain.MOUNT) && !flag(player, LEDGER_CLOSED)
                && !flag(player, STASH_SEEN) && StashDesk.running() && !StashDesk.unlocked(player);
    }

    private static View stashStep(Player player, Pick pick) {
        if (flag(player, STASH_SEEN)) {
            return null;
        }
        if (!StashDesk.unlocked(player)) {
            boolean down = inLullveins(player);
            return new View(pick, "STASH", down ? null : "quartermaster",
                    LangPack.ui(player, "strand.label.stash", "Talk to the Quartermaster · your Stash"),
                    LangPack.ui(player, "strand.status.stash",
                            "Next: the Quartermaster at the storehouse in Lullvane. He keeps a Stash for you: a shelf for every resource, growing with your skills."),
                    LangPack.say(player, "strand.goal.quartermaster", "the Quartermaster at the storehouse"),
                    down ? null : LangPack.ui(player, "strand.place.capital", "the capital"), null, null);
        }
        return new View(pick, "STASH_OPEN", ANYWHERE,
                LangPack.ui(player, "strand.label.stash_open", "Open your Stash · Journal › Character › Stash"),
                LangPack.ui(player, "strand.status.stash_open",
                        "Next: your Stash in the Journal (Character › Stash). Every skill has its shelves there, and a switch per skill sends what you pick up to the bag or to the Stash first."),
                LangPack.say(player, "strand.goal.stash", "your Stash in the Journal"), null, "STASH", null);
    }

    /** The Quartermaster handed the Stash over: the arrow moves on at once. */
    static void stashGiven(Player player) {
        if (player != null) {
            CACHE.remove(player.getUniqueId());
            QuestHint.clearPending(player);
        }
    }

    /** The Stash page was opened: the strand's Stash step is done (once the Quartermaster has handed it over). */
    public static void stashOpened(Player player) {
        if (player == null || flag(player, STASH_SEEN) || !StashDesk.unlocked(player)) {
            return;
        }
        mark(player, STASH_SEEN);
        CACHE.remove(player.getUniqueId());
        QuestHint.clearPending(player);
    }

    // ------------------------------------------------------------------ strand 1: ★ Mining

    /**
     * The order is the road (Robb 2026-12-05: "wieso macht man direkt ne spitzhacke auf lvl 2-3, bevor man seine
     * rüstung hat? rüstung. loadout lernen. Pickaxe höher. booster drauf. loop."): shift, armour (M1B), the
     * loadouts (M1L), the Mining Pickaxe 2 (M1P), the booster in it (M1C), then the trolls.
     */
    private enum Stage { M1A, M1B, M1L, M1P, M1C, M1T, M2, M3, D2, D3, D4, M7, M8, M9 }

    /**
     * The way down the Mining Isle (Robb 2026-12-09: "alles auf der insel quasi zeigen und nach ganz unten führen.
     * man soll ca. 1-2 stunden hier sein, bis man in die lullveins kann"): station by station, each bell rung on
     * foot, and a Mining level to reach in that station's halls before the next one. About a thousand ores from the
     * isle's first steps to Mining 30.
     */
    private static final int GALLERIES_LEVEL = 16;
    private static final int DEEP_WORKS_LEVEL = 23;
    private static final int LULL_LEVEL = 30;

    private static Stage currentMine(Player player, QuestManager quests, Inv inv) {
        Stage[] all = Stage.values();
        boolean[] got = new boolean[all.length];
        for (Stage s : all) {
            got[s.ordinal()] = achieved(player, quests, inv, s);
        }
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
            if (!overtaken) {
                return s;
            }
        }
        return null;
    }

    private static boolean overtakes(Stage later, Stage earlier) {
        // the stamp, the crossing and Pickaxe 3 are never skipped: each opens the way to what comes after it
        if (earlier == Stage.M2 || earlier == Stage.M1T || earlier == Stage.M3) {
            return false;
        }
        // the Undercroft's bell opens the lift to the floor: only having been in the Lullveins (/lullveins at
        // Mining 30) makes it moot
        if (earlier == Stage.D4) {
            return later == Stage.M8 || later == Stage.M9;
        }
        return !(kit(earlier) && (kit(later) || later == Stage.M1T));
    }

    /** The kit steps before the trolls: pick, armour, booster. */
    private static boolean kit(Stage stage) {
        return stage == Stage.M1P || stage == Stage.M1B || stage == Stage.M1L || stage == Stage.M1C;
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
            case D2 -> rangBell(player, "s2") && miningLevel(player) >= GALLERIES_LEVEL;
            case D3 -> rangBell(player, "s3") && miningLevel(player) >= DEEP_WORKS_LEVEL;
            case D4 -> rangBell(player, "s4");
            case M7 -> miningLevel(player) >= LULL_LEVEL;
            // the way on: Kalle's Chain Shaft into the Lullveins (done once down there, or while they are closed)
            case M8 -> miningLevel(player) >= LULL_LEVEL && (lullKnown(player) || !lullOpen(player));
            // the first loop down there ends at Master Gorm's anvil: the drill
            case M9 -> miningLevel(player) >= LULL_LEVEL && (lullKnown(player) || !lullOpen(player))
                    && (lullDrillMade(player) || !lullOpen(player));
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

    static boolean remember(Player player, String key, boolean now) {
        if (flag(player, key)) {
            return true;
        }
        if (now) {
            mark(player, key);
        }
        return now;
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

    /** The player rang that lift station's bell on the Mining Isle (walked down there once). */
    private static boolean rangBell(Player player, String stop) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining == null || mining.rangStationBell(player, stop);
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    /** The player stands in the Lullveins: their own guide leads down there (Kalle, Ysolde's arrows, the run). */
    private static boolean inLullveins(Player player) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining != null && mining.inLullveins(player);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static boolean lullDrillMade(Player player) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining == null || mining.lullveinsDrillMade(player);
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    private static int lullSplinters(Player player) {
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            return mining == null ? 0 : mining.lullSplinters(player);
        } catch (LinkageError | RuntimeException ex) {
            return 0;
        }
    }

    /** A rite boss (T1, the four of the powder altar) stands in this player's Codex. */
    /** Why the Rite Warden's "Border Rites" cannot be taken yet (Vex's lesson, Cinder's hook), or null. */
    public static String riteNotYet(Player player, QuestManager quests) {
        return FightRoad.riteNotYet(player, quests);
    }

    /**
     * Puts back a "Border Rites" that was taken out of order (before Vex's lesson or Cinder's hook, Robb 2026-12-19):
     * the job goes back to the Warden, so Vex's lesson can run again without the one-quest rule aborting either.
     * Returns true when it did.
     */
    public static boolean healRiteOrder(Player player, QuestManager quests) {
        if (player == null || quests == null) {
            return false;
        }
        de.aetherion.quests.model.Quest rites = quests.getQuest("border_rites");
        if (rites == null || quests.getQuestState(player, rites) != de.aetherion.quests.model.QuestState.ACTIVE
                || riteNotYet(player, quests) == null) {
            return false;
        }
        quests.abandonQuest(player, rites);
        return true;
    }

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

    static int skillLevel(Player player, AetherSkill.Category category) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null || items.getSkills() == null ? 0 : items.getSkills().skillLevel(player, category);
        } catch (LinkageError | RuntimeException ex) {
            return 0;
        }
    }

    private static View mine(Player player, QuestManager quests, Inv inv) {
        Stage stage = currentMine(player, quests, inv);
        if (stage == null) {
            return null;
        }
        View view = mineStep(player, stage, inv);
        if (view != null && inLullveins(player)) {
            // down there the Lullveins lead themselves (Kalle, the arrows to Ysolde, the run's card, the drill's
            // card): the step stays in the Journal, without an arrow of its own
            return new View(view.strand(), view.stage(), null, view.label(), view.status(), view.goal(), null,
                    view.journalTile(), view.focus());
        }
        return view;
    }

    private static View mineStep(Player player, Stage stage, Inv inv) {
        String mine = LangPack.ui(player, "strand.place.mine", "Shabby Mine");
        String isle = LangPack.ui(player, "strand.place.mine_isle", "Mining Isle");
        return switch (stage) {
            case M1A -> {
                if (flag(player, FOREMAN_TALENT) && !miningPointSpent(player) && miningPointFree(player)) {
                    // his small extra step (Robb 2026-12-05; skill trees 2026-12-11): the first Mining point spent before he sends you down
                    yield new View(Pick.MINE, stage.name(), ANYWHERE,
                            LangPack.ui(player, "strand.label.m1a_talent", "Learn Faster Mining · Journal › Character › Skills"),
                            LangPack.ui(player, "strand.status.m1a_talent",
                                    "Next: spend your first Mining point on Faster Mining (Journal › Character › Skills). Then the Shaft Foreman sends you down."),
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
                                    "Next: the Surveyor at Miner's Leap, the pad to the Mining Isle. He stamps your page into a tool of its own, and that opens the isle."),
                            LangPack.say(player, "strand.goal.surveyor", "the Surveyor at Miner's Leap"), mine);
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
                // Robb 2026-12-19: the Recipe Book only calls once there is something to craft ("das soll erst kommen,
                // wenn man den scheiss hat"). 128 ingots press into one Compressed Copper/Iron; with a press's worth in
                // the bag the ring goes to that recipe, otherwise the card just says how much ore is still missing.
                if (inv.compCopper < 2 && inv.copper >= 128) {
                    yield craft(stage, LangPack.ui(player, "strand.label.m3_press_copper", "Craft: Compressed Copper · Recipe Book"),
                            status, goal, CompressedResource.RAW_COPPER.compressedId());
                }
                if (inv.compIron < 2 && inv.iron >= 128) {
                    yield craft(stage, LangPack.ui(player, "strand.label.m3_press_iron", "Craft: Compressed Iron · Recipe Book"),
                            status, goal, CompressedResource.RAW_IRON.compressedId());
                }
                if (onIsle) {
                    String oreLabel = LangPack.ui(player, "strand.label.m3_ore", "For Pickaxe 3, mine: Copper {c}/256 · Iron {i}/256")
                            .replace("{c}", Integer.toString(Math.min(256, inv.compCopper * 128 + inv.copper)))
                            .replace("{i}", Integer.toString(Math.min(256, inv.compIron * 128 + inv.iron)));
                    yield new View(Pick.MINE, stage.name(), ANYWHERE, oreLabel, status, goal, null, null, null);
                }
                // off the isle the arrow leads to the pad: say so, not only what the pickaxe needs (Robb 2026-12-04:
                // "wieso hat es auf das portal zur insel gezeigt")
                yield view(stage, MINE_PAD, LangPack.ui(player, "strand.label.m3_pad",
                                "Jump to the Mining Isle · mine copper and iron for Pickaxe 3"), status + quickWay(player), goal,
                        LangPack.ui(player, "strand.place.mine_isle", "Mining Isle"));
            }
            case D2 -> descent(player, stage, "s2", GALLERIES_LEVEL,
                    LangPack.ui(player, "strand.label.d2_bell", "Walk down to the Galleries · ring the station bell"),
                    LangPack.ui(player, "strand.status.d2_bell",
                            "Next: down the Haul Road to the Galleries Station (y 10). Ring its bell, and the lift stops there for you. Redstone joins the ore down there."),
                    LangPack.ui(player, "strand.label.d2_mine", "Reach Mining skill level {goal} in the Galleries · now {n}/{goal}"),
                    LangPack.ui(player, "strand.status.d2_mine",
                            "Next: raise your Mining skill to level {goal} (it counts levels, not blocks) in the Galleries' halls, the Long Cut and the Needle Gallery. Then on down to the Deep Works."),
                    LangPack.say(player, "strand.goal.galleries", "the Galleries Station on the Mining Isle"), isle, inv);
            case D3 -> descent(player, stage, "s3", DEEP_WORKS_LEVEL,
                    LangPack.ui(player, "strand.label.d3_bell", "Walk down to the Deep Works · ring the station bell"),
                    LangPack.ui(player, "strand.status.d3_bell",
                            "Next: the Deep Works Station (y -35). Gold and lapis grow down there; ring the bell so the lift stops for you."),
                    LangPack.ui(player, "strand.label.d3_mine", "Reach Mining skill level {goal} in the Deep Works · now {n}/{goal}"),
                    LangPack.ui(player, "strand.status.d3_mine",
                            "Next: raise your Mining skill to level {goal} (it counts levels, not blocks) in the Great Works and the Sunder Cut. Then the Undercroft, the deepest station."),
                    LangPack.say(player, "strand.goal.deep_works", "the Deep Works on the Mining Isle"), isle, inv);
            case D4 -> descent(player, stage, "s4", 0,
                    LangPack.ui(player, "strand.label.d4_bell", "Walk down to the Undercroft · ring the station bell"),
                    LangPack.ui(player, "strand.status.d4_bell",
                            "Next: the Undercroft (y -80), the last station on foot. Its bell also opens the lift to the floor and the Last Lamp."),
                    null, null, LangPack.say(player, "strand.goal.undercroft", "the Undercroft on the Mining Isle"), isle, inv);
            // Before the Lullveins the bag must press its own ore (Robb 2026-12-04: focus on the forge or its first
            // step, the press charm, on the Mining Isle: "andernfalls bekommt man hier in den veins nen anfall").
            case M7 -> !inv.press
                    ? new View(Pick.MINE, stage.name(), onMineIsle(player) ? ANYWHERE : MINE_PAD,
                    LangPack.ui(player, "strand.label.m7_press", "Build a Pocket Press · it presses ore while you dig"),
                    LangPack.ui(player, "strand.status.m7_press",
                            "Next: a Pocket Press for your off hand (Recipe Book, Charms): two Compressed Cobblestone, one Compressed Coal, one Compressed Copper. It presses full stacks while you dig, so your bag holds out in the Lullveins. Your Mining skill level ({n}/30) keeps rising meanwhile.")
                            .replace("{n}", Integer.toString(miningLevel(player))),
                    LangPack.say(player, "strand.goal.undercroft", "the Undercroft on the Mining Isle"),
                    onMineIsle(player) ? null : isle, "RECIPES", "charm_press")
                    : descent(player, stage, "s4", LULL_LEVEL, null, null,
                    LangPack.ui(player, "strand.label.m7_mine", "Reach Mining skill level {goal} in the Undercroft · now {n}/{goal}"),
                    LangPack.ui(player, "strand.status.m7_mine",
                            "Next: raise your Mining skill to level {goal} (it counts levels, not blocks) in the Undercroft's halls, Rootdeep Grotto and the Emberseam. Then the lift down to the Last Lamp, and Kalle's Chain Shaft into the Lullveins."),
                    LangPack.say(player, "strand.goal.undercroft", "the Undercroft on the Mining Isle"), isle, inv);
            case M8 -> view(stage, onMineIsle(player) ? CHAIN_SHAFT : MINE_PAD,
                    LangPack.ui(player, "strand.label.m8", "Take the lift to the Last Lamp · ride Kalle's Chain Shaft down"),
                    LangPack.ui(player, "strand.status.m8",
                            "Mining 30: the Lullveins are yours. Kalle's Chain Shaft on the floor of the mine, by the Last Lamp, takes you down; only there do diamonds grow.")
                            + (onMineIsle(player) ? "" : quickWay(player)),
                    LangPack.say(player, "strand.goal.kalle", "Kalle's Chain Shaft on the Mining Isle"), isle);
            case M9 -> view(stage, onMineIsle(player) ? CHAIN_SHAFT : MINE_PAD,
                    LangPack.ui(player, "strand.label.m9", "Your first drill · Master Gorm in the Lullveins")
                            + " · " + LangPack.ui(player, "strand.label.m9_splinters", "Lull Splinters {s}/24")
                            .replace("{s}", Integer.toString(Math.min(24, lullSplinters(player)))),
                    LangPack.ui(player, "strand.status.m9",
                            "Next: your Lull Drill. Ysolde's runs ring the Heart for Lull Splinters (24), Heaven gives the 32 diamonds, and Master Gorm forges it. Kalle's Chain Shaft takes you down.")
                            + (onMineIsle(player) ? "" : quickWay(player)),
                    LangPack.say(player, "strand.goal.gorm", "Master Gorm's Core Forge in the Lullveins"),
                    LangPack.ui(player, "strand.place.lullveins", "Lullveins"));
        };
    }

    /**
     * One station on the way down the Mining Isle: first its bell (rung on foot, it opens the lift there), then
     * Mining {@code level} in its halls. Up on the rim or higher up the pit the arrow leads back down to the
     * station; down there the step is done wherever one digs. Off the isle the arrow leads to the pad.
     */
    private static View descent(Player player, Stage stage, String stop, int level, String bellLabel, String bellStatus,
                                String mineLabel, String mineStatus, String goal, String isle, Inv inv) {
        String bell = QuestHint.SPOT_PREFIX + "mine_bell_" + stop;
        boolean onIsle = onMineIsle(player);
        if (bellLabel != null && !rangBell(player, stop)) {
            return view(stage, onIsle ? bell : MINE_PAD, bellLabel, bellStatus + (onIsle ? "" : quickWay(player)), goal, isle);
        }
        int now = miningLevel(player);
        String label = mineLabel.replace("{n}", Integer.toString(Math.min(level, now))).replace("{goal}", Integer.toString(level));
        String status = mineStatus.replace("{goal}", Integer.toString(level));
        if (!onIsle) {
            return view(stage, MINE_PAD, label, status + quickWay(player), goal, isle);
        }
        Location station = QuestHint.spotLocation("mine_bell_" + stop);
        boolean above = station != null && station.getWorld() != null && station.getWorld().equals(player.getWorld())
                && player.getLocation().getY() > station.getY() + 25.0;
        return new View(Pick.MINE, stage.name(), above ? bell : ANYWHERE, label, status, goal, above ? isle : null, null, null);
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

    static boolean running(Player player, QuestManager quests, String questId) {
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
                            "Next: the Farming Isle; Harlow at the far end of the barn knows the pad. The Isle Harvest node in your Farming tree (Journal › Character › Skills) pays off there, on that isle only."),
                    LangPack.say(player, "strand.goal.farm_isle", "the Farming Isle"), place, null, null);
        }
        return farmIsle(player, inv);
    }

    /** The Barnstorm Rake's ladder recipe: 2 x 16 carrots and 2 x 16 wheat around the Furrow Ledger (RecipeRegistry). */
    private static final int RAKE_RAW = 32;
    /** The Haymaker's: 2 Compressed Potato and 2 Compressed Wheat around the Barnstorm Rake. */
    private static final int HAYMAKER_COMPRESSED = 2;
    /** One Compressed Wheat in the Recipe Book: two stacks of wheat. */
    private static final int WHEAT_PER_COMPRESSED = 128;

    /**
     * The Farming strand on the isle (2026-12-12, Brightwater Steps): straight up the four terraces, never off the isle
     * (Robb's straight-road rule). Each terrace opens at a Farming level (the isle's {@code farm-terraces} table) when the
     * player walks to its sluice; between the sluices: the Barnstorm Rake (FA3), three Compressed Wheat for Bram (FA4,
     * was the Larder), a Prize Crop for Gus (FA5, was the Larder), The Haymaker (FA7). A step counts as done when its
     * own condition holds or the next sluice is open, so nobody is sent back down.
     */
    private static View farmIsle(Player player, Inv inv) {
        de.aetherion.core.api.FarmAccess farm;
        try {
            farm = AetherServices.farming();
        } catch (LinkageError | RuntimeException ex) {
            farm = null;
        }
        if (farm == null) {
            return null;
        }
        boolean onIsle;
        try {
            onIsle = farm.onFarmIsle(player.getLocation());
        } catch (LinkageError | RuntimeException ex) {
            onIsle = false;
        }
        String goal = LangPack.say(player, "strand.goal.farm_isle", "the Farming Isle");
        String isle = LangPack.ui(player, "strand.place.farm_isle", "Farming Isle");
        String quick = onIsle ? "" : " " + LangPack.ui(player, "strand.status.quick_farming", "Quick way there: /farmisle.");

        View gate = sluice(player, farm, "FA3", "goldacre", "Goldacre", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        if (!remember(player, SEEN_HOE2, inv.hoeTier >= 2) && !stepDone(farm, player, "gate_rootsteps")) {
            String status = LangPack.ui(player, "strand.status.fa3",
                    "Next: the Barnstorm Rake. Your Furrow Ledger, 32 carrots and 32 wheat from Goldacre in the Recipe Book; Hattie's orders pay for the rest.");
            if (inv.carrots >= RAKE_RAW && inv.wheat >= RAKE_RAW) {
                return farmView("FA3", RECIPES, LangPack.ui(player, "strand.label.rake_craft", "Craft: Barnstorm Rake · Recipe Book"),
                        status, goal, null, "RECIPES", "farming_hoe_2");
            }
            String label = LangPack.ui(player, "strand.label.rake_crops", "Barnstorm Rake: carrots {c}/{n} · wheat {w}/{n}")
                    .replace("{c}", Integer.toString(Math.min(inv.carrots, RAKE_RAW)))
                    .replace("{w}", Integer.toString(Math.min(inv.wheat, RAKE_RAW)))
                    .replace("{n}", Integer.toString(RAKE_RAW));
            return farmView("FA3", onIsle ? ANYWHERE : FARM_PAD, label, status + quick, goal, onIsle ? null : isle, null, null);
        }

        gate = sluice(player, farm, "FA4", "rootsteps", "Rootsteps", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        if (!stepDone(farm, player, "wheat_delivery") && !stepDone(farm, player, "gate_canewater")) {
            int need = Math.max(1, amount(farm, "wheat_delivery", 3));
            String status = LangPack.ui(player, "strand.status.fa4",
                    "Next: {n} Compressed Wheat for Bram at the Oven House on Rootsteps (128 wheat each, Recipe Book). He pays coins and Farming XP.")
                    .replace("{n}", Integer.toString(need));
            if (inv.compWheat >= need) {
                return farmView("FA4", onIsle ? FARM_ISLE + "npc_baker" : FARM_PAD,
                        LangPack.ui(player, "strand.label.bram", "Bring Bram {n} Compressed Wheat · Oven House").replace("{n}", Integer.toString(need)),
                        status + quick, goal, isle, null, null);
            }
            if (inv.wheat >= WHEAT_PER_COMPRESSED) {
                return farmView("FA4", RECIPES, LangPack.ui(player, "strand.label.comp_wheat", "Craft: Compressed Wheat {n}/{goal} · Recipe Book")
                                .replace("{n}", Integer.toString(inv.compWheat)).replace("{goal}", Integer.toString(need)),
                        status, goal, null, "RECIPES", "compressed_wheat");
            }
            String label = LangPack.ui(player, "strand.label.bram_wheat", "Wheat for Bram: Compressed {n}/{goal}")
                    .replace("{n}", Integer.toString(inv.compWheat)).replace("{goal}", Integer.toString(need));
            return farmView("FA4", onIsle ? ANYWHERE : FARM_PAD, label, status + quick, goal, onIsle ? null : isle, null, null);
        }

        gate = sluice(player, farm, "FA5", "canewater", "Canewater", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        if (!stepDone(farm, player, "prize_shown") && !stepDone(farm, player, "gate_springhead")) {
            String status = LangPack.ui(player, "strand.status.fa5",
                    "Next: a Prize Crop for Gus at the Old Granary on Canewater. Now and then one rises in a ripe field on the isle; grab it before someone else does.");
            int prizes;
            try {
                prizes = farm.prizeCropsCarried(player);
            } catch (LinkageError | RuntimeException ex) {
                prizes = 0;
            }
            if (prizes > 0) {
                return farmView("FA5", onIsle ? FARM_ISLE + "npc_granary" : FARM_PAD,
                        LangPack.ui(player, "strand.label.gus", "Show Gus your Prize Crop · Old Granary"), status + quick, goal, isle, null, null);
            }
            return farmView("FA5", onIsle ? ANYWHERE : FARM_PAD, LangPack.ui(player, "strand.label.prize_find", "Find a Prize Crop · the isle's ripe fields"),
                    status + quick, goal, onIsle ? null : isle, null, null);
        }

        gate = sluice(player, farm, "FA7", "springhead", "Springhead", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        if (!remember(player, SEEN_HOE3, inv.hoeTier >= 3)) {
            String status = LangPack.ui(player, "strand.status.fa7",
                    "Next: The Haymaker. Your Barnstorm Rake, 2 Compressed Potato and 2 Compressed Wheat in the Recipe Book.");
            if (inv.compPotato >= HAYMAKER_COMPRESSED && inv.compWheat >= HAYMAKER_COMPRESSED && inv.hoeTier >= 2) {
                return farmView("FA7", RECIPES, LangPack.ui(player, "strand.label.haymaker_craft", "Craft: The Haymaker · Recipe Book"),
                        status, goal, null, "RECIPES", "farming_hoe_3");
            }
            String label = LangPack.ui(player, "strand.label.haymaker", "The Haymaker: Compressed Potato {p}/{n} · Wheat {w}/{n}")
                    .replace("{p}", Integer.toString(Math.min(inv.compPotato, HAYMAKER_COMPRESSED)))
                    .replace("{w}", Integer.toString(Math.min(inv.compWheat, HAYMAKER_COMPRESSED)))
                    .replace("{n}", Integer.toString(HAYMAKER_COMPRESSED));
            return farmView("FA7", onIsle ? ANYWHERE : FARM_PAD, label, status + quick, goal, onIsle ? null : isle, null, null);
        }
        return null;
    }

    /**
     * One terrace on the way up: first Farming {@code level} on the fields below, then a walk to its sluice (it opens
     * there). Null when the terrace is open for this player (or the isle has no such terrace).
     */
    private static View sluice(Player player, de.aetherion.core.api.FarmAccess farm, String stage, String id, String name,
                               boolean onIsle, String goal, String isle, String quick) {
        int need;
        boolean open;
        try {
            need = farm.terraceLevel(id);
            open = need <= 0 || farm.terraceOpen(player, id);
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
        if (open) {
            return null;
        }
        String terrace = name; // terrace names are proper names, the same in every language
        int now = skillLevel(player, AetherSkill.Category.FARMING);
        if (now < need) {
            String label = LangPack.ui(player, "strand.label.farm_level", "Farming {n}/{goal} · then {terrace}")
                    .replace("{n}", Integer.toString(now)).replace("{goal}", Integer.toString(need)).replace("{terrace}", terrace);
            String status = LangPack.ui(player, "strand.status.farm_level",
                            "Next: Farming {goal} on the fields you have open; then the {terrace} sluice lets you up. Glints, Hattie's orders and new plots all count.")
                    .replace("{goal}", Integer.toString(need)).replace("{terrace}", terrace);
            return farmView(stage, onIsle ? ANYWHERE : FARM_PAD, label, status + quick, goal, onIsle ? null : isle, null, null);
        }
        String label = LangPack.ui(player, "strand.label.sluice", "Open the {terrace} sluice · up the steps").replace("{terrace}", terrace);
        String status = LangPack.ui(player, "strand.status.sluice",
                "Next: walk up to the {terrace} sluice. It opens for you and its fields are yours.").replace("{terrace}", terrace);
        return farmView(stage, onIsle ? FARM_ISLE + "sluice_" + id : FARM_PAD, label, status + quick, goal, isle, null, null);
    }

    private static boolean stepDone(de.aetherion.core.api.FarmAccess farm, Player player, String step) {
        try {
            return farm.farmIsleStep(player, step);
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    private static int amount(de.aetherion.core.api.FarmAccess farm, String step, int fallback) {
        try {
            int n = farm.farmIsleAmount(step);
            return n > 0 ? n : fallback;
        } catch (LinkageError | RuntimeException ex) {
            return fallback;
        }
    }

    private static View farmView(String stage, String target, String label, String status, String goal, String place,
                                 String tile, String focus) {
        return new View(Pick.FARM, stage, target, label, status, goal, place, tile, focus);
    }

    private static View forage(Player player, QuestManager quests, Inv inv) {
        String place = LangPack.ui(player, "strand.place.lumber_camp", "Timber Yard");
        if (!remember(player, SEEN_AXE, inv.axe) && !SkillRoads.done(player, SkillRoads.Road.FORAGE)) {
            String status = LangPack.ui(player, "strand.status.fo1",
                    "Next: a Kindling Hatchet at the Timber Yard. Fell oak here, then three oak and two sticks in the Recipe Book; the hatchet grows with every tree.");
            if (inv.oak >= 3) {
                return new View(Pick.FORAGE, "FO1", RECIPES, LangPack.ui(player, "strand.label.axe_craft", "Craft: Kindling Hatchet · Recipe Book"),
                        status, LangPack.say(player, "strand.goal.forager", "the Forager at the Timber Yard"), null, "RECIPES", "foraging_axe");
            }
            return new View(Pick.FORAGE, "FO1", "lumberjack", LangPack.ui(player, "strand.label.forager", "Talk to the Forager · Timber Yard"), status,
                    LangPack.say(player, "strand.goal.forager", "the Forager at the Timber Yard"), place, null, null);
        }
        if (!SkillRoads.done(player, SkillRoads.Road.FORAGE)) {
            return new View(Pick.FORAGE, "FO2", FORAGE_PAD, LangPack.ui(player, "hint_label.forage_pad", "Take the jump pad to the Foraging Isle"),
                    LangPack.ui(player, "strand.status.fo2",
                            "Next: the Foraging Isle; Twig near the camp shows you the pad. Birch and spruce for the next axe grow only there."),
                    LangPack.say(player, "strand.goal.forage_isle", "the Foraging Isle"), place, null, null);
        }
        return forageIsle(player, quests, inv);
    }

    /** The Windfall Axe's ladder recipe: 2 x 16 birch and 2 x 16 spruce around the Kindling Hatchet (RecipeRegistry). */
    private static final int WINDFALL_RAW = 32;
    /** The Felling's: 2 Compressed Jungle and 2 Compressed Acacia around the Windfall Axe. */
    private static final int FELLING_COMPRESSED = 2;

    /**
     * The Foraging strand on the isle (2026-12-17, "The Old Heart"): one road up through the forests, never off the isle
     * (Robb's straight-road rule). Four gates open at Foraging levels (the isle's {@code isle-layout.gates}, one table)
     * when the player walks through them; between them: the Windfall Axe after the Ranger's Gate (FO3), Hollis Frost's
     * Canopy Sample at the Frostpine Lodge (FO4), The Felling after the Let-Down Bridge (FO5), an Elderbark Heartwood for
     * Juniper's Ledger after the Ember Lift (FO6), Old Hazel at the Old Heart after the Root Arch (FO7). A step counts as
     * done when its own condition holds or the next gate is open, so nobody is sent back.
     */
    private static View forageIsle(Player player, QuestManager quests, Inv inv) {
        de.aetherion.core.api.ForageAccess forage;
        try {
            forage = AetherServices.foraging();
        } catch (LinkageError | RuntimeException ex) {
            forage = null;
        }
        if (forage == null || forageStep(forage, player, "heart_visited")) {
            return null;
        }
        boolean onIsle;
        try {
            onIsle = forage.onForageIsle(player.getLocation());
        } catch (LinkageError | RuntimeException ex) {
            onIsle = false;
        }
        String goal = LangPack.say(player, "strand.goal.forage_isle", "the Foraging Isle");
        String isle = LangPack.ui(player, "strand.place.forage_isle", "Foraging Isle");
        String quick = onIsle ? "" : " " + LangPack.ui(player, "strand.status.quick_foraging", "Quick way there: /forage.");

        View gate = forageGate(player, forage, "FO3", "rangers_gate", "the Ranger's Gate", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        if (!remember(player, SEEN_AXE2, inv.axeTier >= 2) && !forageGateOpen(forage, player, "gorge_bridge")) {
            String status = LangPack.ui(player, "strand.status.fo3",
                    "Next: the Windfall Axe. Your Kindling Hatchet, 32 birch from the Vale and 32 spruce from Frostpine Ridge in the Recipe Book.");
            if (inv.birch >= WINDFALL_RAW && inv.spruce >= WINDFALL_RAW && inv.axeTier >= 1) {
                return forageView("FO3", RECIPES, LangPack.ui(player, "strand.label.windfall_craft", "Craft: Windfall Axe · Recipe Book"),
                        status, goal, null, "RECIPES", "foraging_axe_2");
            }
            String label = LangPack.ui(player, "strand.label.windfall_logs", "Windfall Axe: birch {b}/{n} · spruce {s}/{n}")
                    .replace("{b}", Integer.toString(Math.min(inv.birch, WINDFALL_RAW)))
                    .replace("{s}", Integer.toString(Math.min(inv.spruce, WINDFALL_RAW)))
                    .replace("{n}", Integer.toString(WINDFALL_RAW));
            return forageView("FO3", onIsle ? ANYWHERE : FORAGE_PAD, label, status + quick, goal, onIsle ? null : isle, null, null);
        }

        if (!QuestStoryGate.questCompleted(player, quests, "canopy_sample") && !forageGateOpen(forage, player, "gorge_bridge")) {
            String status = LangPack.ui(player, "strand.status.fo4",
                    "Next: Hollis Frost at the Frostpine Lodge wants one Compressed Oak, Birch and Spruce Log (128 logs each, Recipe Book). He pays coins and a booster.");
            return forageView("FO4", onIsle ? "canopy_clerk" : FORAGE_PAD,
                    LangPack.ui(player, "strand.label.hollis", "Hollis Frost's Canopy Sample · Frostpine Lodge"),
                    status + quick, goal, isle, null, null);
        }

        gate = forageGate(player, forage, "FO5", "gorge_bridge", "the Let-Down Bridge", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        if (!remember(player, SEEN_AXE3, inv.axeTier >= 3) && !forageGateOpen(forage, player, "ember_lift")) {
            String status = LangPack.ui(player, "strand.status.fo5",
                    "Next: The Felling. Your Windfall Axe, 2 Compressed Jungle Log from Canopy Crown and 2 Compressed Acacia Log from Sunscar Mesa in the Recipe Book.");
            if (inv.compJungle >= FELLING_COMPRESSED && inv.compAcacia >= FELLING_COMPRESSED && inv.axeTier >= 2) {
                return forageView("FO5", RECIPES, LangPack.ui(player, "strand.label.felling_craft", "Craft: The Felling · Recipe Book"),
                        status, goal, null, "RECIPES", "foraging_axe_3");
            }
            String label = LangPack.ui(player, "strand.label.felling", "The Felling: Compressed Jungle {j}/{n} · Acacia {a}/{n}")
                    .replace("{j}", Integer.toString(Math.min(inv.compJungle, FELLING_COMPRESSED)))
                    .replace("{a}", Integer.toString(Math.min(inv.compAcacia, FELLING_COMPRESSED)))
                    .replace("{n}", Integer.toString(FELLING_COMPRESSED));
            return forageView("FO5", onIsle ? ANYWHERE : FORAGE_PAD, label, status + quick, goal, onIsle ? null : isle, null, null);
        }

        gate = forageGate(player, forage, "FO6", "ember_lift", "the Ember Lift", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        if (!forageStep(forage, player, "heartwood_shown") && !forageGateOpen(forage, player, "root_arch")) {
            String status = LangPack.ui(player, "strand.status.fo6",
                    "Next: an Elderbark Heartwood for Juniper Quell's Ledger at the Ledger House in the Gloamwood. Now and then an oak on the isle has one in its grain.");
            if (inv.heartOak > 0) {
                return forageView("FO6", onIsle ? FORAGE_ISLE + "npc_archivist" : FORAGE_PAD,
                        LangPack.ui(player, "strand.label.juniper", "Bring Juniper your Elderbark Heartwood · Ledger House"),
                        status + quick, goal, isle, null, null);
            }
            return forageView("FO6", onIsle ? ANYWHERE : FORAGE_PAD,
                    LangPack.ui(player, "strand.label.heartwood_find", "Find an Elderbark Heartwood · fell oak on the isle"),
                    status + quick, goal, onIsle ? null : isle, null, null);
        }

        gate = forageGate(player, forage, "FO7", "root_arch", "the Root Arch", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        return forageView("FO7", onIsle ? FORAGE_ISLE + "npc_heart_keeper" : FORAGE_PAD,
                LangPack.ui(player, "strand.label.hazel", "Old Hazel · the Old Heart"),
                LangPack.ui(player, "strand.status.fo7",
                        "Next: the summit. Old Hazel keeps the Old Heart, the tree the whole isle grew round. Walk up and meet her.") + quick,
                goal, isle, null, null);
    }

    /**
     * One gate on the way up: first Foraging {@code level} in the forests below, then a walk through it (it opens
     * there). Null when the gate is open for this player (or the isle has no such gate). {@code english} is the
     * gate's name mid-sentence ("the Ranger's Gate"); {@code strand.gate.<id>} carries the German one with its article.
     */
    private static View forageGate(Player player, de.aetherion.core.api.ForageAccess forage, String stage, String id,
                                   String english, boolean onIsle, String goal, String isle, String quick) {
        String name = LangPack.ui(player, "strand.gate." + id, english);
        int need;
        boolean open;
        try {
            need = forage.forageGateLevel(id);
            open = need <= 0 || forage.forageGateOpen(player, id);
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
        if (open) {
            return null;
        }
        int now = skillLevel(player, AetherSkill.Category.FORAGING);
        if (now < need) {
            String label = LangPack.ui(player, "strand.label.forage_level", "Foraging {n}/{goal} · then {gate}")
                    .replace("{n}", Integer.toString(now)).replace("{goal}", Integer.toString(need)).replace("{gate}", name);
            String status = LangPack.ui(player, "strand.status.forage_level",
                            "Next: Foraging {goal} in the forests you have open; then {gate} lets you through. Every fell, Pell's orders and Crown Finds count.")
                    .replace("{goal}", Integer.toString(need)).replace("{gate}", name);
            return forageView(stage, onIsle ? ANYWHERE : FORAGE_PAD, label, status + quick, goal, onIsle ? null : isle, null, null);
        }
        String label = LangPack.ui(player, "strand.label.forage_gate", "Through {gate} · up the road").replace("{gate}", name);
        String status = LangPack.ui(player, "strand.status.forage_gate",
                "Next: up the road to {gate}. Now you get through, and the woods beyond are yours.").replace("{gate}", name);
        return forageView(stage, onIsle ? FORAGE_ISLE + "gate_" + id : FORAGE_PAD, label, status + quick, goal, isle, null, null);
    }

    private static boolean forageStep(de.aetherion.core.api.ForageAccess forage, Player player, String step) {
        try {
            return forage.forageIsleStep(player, step);
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    private static boolean forageGateOpen(de.aetherion.core.api.ForageAccess forage, Player player, String gate) {
        try {
            return forage.forageGateOpen(player, gate);
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    private static View forageView(String stage, String target, String label, String status, String goal, String place,
                                   String tile, String focus) {
        return new View(Pick.FORAGE, stage, target, label, status, goal, place, tile, focus);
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
                            "Next: the Fishing Isle, far out north-west, past Angler's Leap. The Isle Catch node in your Fishing tree (Journal › Character › Skills) pays off there, on that isle only."),
                    LangPack.say(player, "strand.goal.fish_isle", "the Fishing Isle"), place, null, null);
        }
        return fishIsle(player, inv);
    }

    /** The Ripple Rod's ladder recipe: 2 x 16 salmon and 2 x 16 cod around the Nibble Rod (RecipeRegistry). */
    private static final int RIPPLE_RAW = 32;
    /** The Keelhaul's: 1 Compressed Pufferfish and 2 Compressed Salmon around the Ripple Rod (RecipeRegistry). */
    private static final int KEELHAUL_PUFFER = 1;
    private static final int KEELHAUL_COMPRESSED = 2;
    /** One Compressed Cod in the Recipe Book: two stacks of cod. */
    private static final int COD_PER_COMPRESSED = 128;

    /**
     * The Fishing strand on the isle (2026-12-12, Skywater): out across the lake ring by ring, never off the isle
     * (Robb's straight-road rule). Every water past the harbour basin opens at a Fishing level (the isle's
     * {@code fish-waters-gates} table) when the player walks to its pier gate; nothing bites in a water that is not open.
     * Between the gates: Into the Reeds + the Ripple Rod + Compressed Cod for Hesk (FI3), the Long Pier (FI4), the Rim's
     * three crag waters (FI5), the Deep + a Trophy Fish for Hesk + The Keelhaul (FI6), a legendary from the Sky Eye and
     * a fish from every water, shown to Maren (FI7). A step counts as done when its own condition holds or the next
     * gate is open, so nobody is sent back.
     */
    private static View fishIsle(Player player, Inv inv) {
        de.aetherion.core.api.FishAccess fish;
        try {
            fish = AetherServices.fishing();
        } catch (LinkageError | RuntimeException ex) {
            fish = null;
        }
        if (fish == null || fishStep(fish, player, "isle_done")) {
            return null;
        }
        boolean onIsle;
        try {
            onIsle = fish.onFishIsle(player.getLocation());
        } catch (LinkageError | RuntimeException ex) {
            onIsle = false;
        }
        String goal = LangPack.say(player, "strand.goal.fish_isle", "the Fishing Isle");
        String isle = LangPack.ui(player, "strand.place.fish_isle", "Fishing Isle");
        String quick = onIsle ? "" : " " + LangPack.ui(player, "strand.status.quick_fishing", "Quick way there: /fishing.");
        String away = onIsle ? ANYWHERE : FISH_PAD;
        String awayPlace = onIsle ? null : isle;

        // FI3 · Into the Reeds
        View gate = pierGate(player, fish, "FI3", "reedwater", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        boolean pierOpen = fishStep(fish, player, "gate_mirror_reach");
        if (!fishStep(fish, player, "reeds") && !pierOpen) {
            int f = fishCount(fish, player, "reeds_fish");
            int g = fishCount(fish, player, "reeds_gold");
            int nf = fishAmount(fish, "reeds_fish", 8);
            int ng = fishAmount(fish, "reeds_gold", 3);
            String label = LangPack.ui(player, "strand.label.reeds", "Into the Reeds: fish {f}/{n} · gold {g}/{m}")
                    .replace("{f}", Integer.toString(Math.min(f, nf))).replace("{n}", Integer.toString(nf))
                    .replace("{g}", Integer.toString(Math.min(g, ng))).replace("{m}", Integer.toString(ng));
            String status = LangPack.ui(player, "strand.status.fi3",
                            "Next: {n} fish in Reedwater or Boathouse Reach, {m} of them on a gold strike (reel in on the gold mark).")
                    .replace("{n}", Integer.toString(nf)).replace("{m}", Integer.toString(ng));
            return fishView("FI3", onIsle ? FISH_ISLE + "water_reedwater" : FISH_PAD, label, status + quick, goal, isle, null, null);
        }
        if (!remember(player, SEEN_ROD2, inv.rodTier >= 2) && !pierOpen) {
            String status = LangPack.ui(player, "strand.status.fi3_rod",
                    "Next: the Ripple Rod. Your Nibble Rod, 32 salmon and 32 cod in the Recipe Book; the reeds and the basin give both.");
            if (inv.salmon >= RIPPLE_RAW && inv.cod >= RIPPLE_RAW && inv.rodTier >= 1) {
                return fishView("FI3", RECIPES, LangPack.ui(player, "strand.label.ripple_craft", "Craft: Ripple Rod · Recipe Book"),
                        status, goal, null, "RECIPES", "fishing_rod_2");
            }
            String label = LangPack.ui(player, "strand.label.ripple", "Ripple Rod: salmon {s}/{n} · cod {c}/{n}")
                    .replace("{s}", Integer.toString(Math.min(inv.salmon, RIPPLE_RAW)))
                    .replace("{c}", Integer.toString(Math.min(inv.cod, RIPPLE_RAW)))
                    .replace("{n}", Integer.toString(RIPPLE_RAW));
            return fishView("FI3", away, label, status + quick, goal, awayPlace, null, null);
        }
        if (!fishStep(fish, player, "cod_delivery") && !pierOpen) {
            int need = fishAmount(fish, "cod", 3);
            int level = fishAmount(fish, "cod_level", 10);
            int now = skillLevel(player, AetherSkill.Category.FISHING);
            String status = LangPack.ui(player, "strand.status.fi3_cod",
                            "Next: {n} Compressed Cod for Hesk at the Smoke House (128 cod each, Recipe Book), from Fishing {level}. He pays coins and Fishing XP.")
                    .replace("{n}", Integer.toString(need)).replace("{level}", Integer.toString(level));
            if (now < level) {
                String label = LangPack.ui(player, "strand.label.cod_level", "Fishing {n}/{goal} · then cod for Hesk")
                        .replace("{n}", Integer.toString(now)).replace("{goal}", Integer.toString(level));
                return fishView("FI3", away, label, status + quick, goal, awayPlace, null, null);
            }
            if (inv.compCod >= need) {
                return fishView("FI3", onIsle ? FISH_ISLE + "npc_smoker" : FISH_PAD,
                        LangPack.ui(player, "strand.label.hesk_cod", "Bring Hesk {n} Compressed Cod · Smoke House").replace("{n}", Integer.toString(need)),
                        status + quick, goal, isle, null, null);
            }
            if (inv.cod >= COD_PER_COMPRESSED) {
                return fishView("FI3", RECIPES, LangPack.ui(player, "strand.label.comp_cod", "Craft: Compressed Cod {n}/{goal} · Recipe Book")
                                .replace("{n}", Integer.toString(inv.compCod)).replace("{goal}", Integer.toString(need)),
                        status, goal, null, "RECIPES", "compressed_cod");
            }
            String label = LangPack.ui(player, "strand.label.cod", "Cod for Hesk: Compressed {n}/{goal}")
                    .replace("{n}", Integer.toString(inv.compCod)).replace("{goal}", Integer.toString(need));
            return fishView("FI3", away, label, status + quick, goal, awayPlace, null, null);
        }

        // FI4 · The Long Pier
        gate = pierGate(player, fish, "FI4", "mirror_reach", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        boolean deepOpen = fishStep(fish, player, "gate_south_deep");
        if (!fishStep(fish, player, "pier") && !deepOpen) {
            int f = fishCount(fish, player, "pier_fish");
            int r = fishCount(fish, player, "pier_rare");
            int nf = fishAmount(fish, "pier_fish", 12);
            int nr = fishAmount(fish, "pier_rare", 1);
            String label = LangPack.ui(player, "strand.label.pier", "The Long Pier: fish {f}/{n} · rare {r}/{m}")
                    .replace("{f}", Integer.toString(Math.min(f, nf))).replace("{n}", Integer.toString(nf))
                    .replace("{r}", Integer.toString(Math.min(r, nr))).replace("{m}", Integer.toString(nr));
            String status = LangPack.ui(player, "strand.status.fi4",
                    "Next: {n} fish in Mirror Reach or Westwater off the Long Pier, one of them rare.").replace("{n}", Integer.toString(nf));
            return fishView("FI4", onIsle ? FISH_ISLE + "water_mirror_reach" : FISH_PAD, label, status + quick, goal, isle, null, null);
        }

        // FI5 · The Rim
        if (!fishStep(fish, player, "rim") && !deepOpen) {
            String next = fishNext(fish, player, "rim");
            if (next != null) {
                gate = pierGate(player, fish, "FI5", next, onIsle, goal, isle, quick);
                if (gate != null) {
                    return gate;
                }
                int done = fishCount(fish, player, "rim_done");
                int all = fishAmount(fish, "rim", 3);
                String label = LangPack.ui(player, "strand.label.rim", "The Rim: crag waters {d}/{n} · next {water}")
                        .replace("{d}", Integer.toString(Math.min(done, all))).replace("{n}", Integer.toString(all))
                        .replace("{water}", waterName(fish, next));
                String status = LangPack.ui(player, "strand.status.fi5",
                        "Next: one fish from each crag water up on the rim: Westcliff Pools, Eastridge Tarns and the Tower Pools.");
                return fishView("FI5", onIsle ? FISH_ISLE + "water_" + next : FISH_PAD, label, status + quick, goal, isle, null, null);
            }
        }

        // FI6 · The Deep
        gate = pierGate(player, fish, "FI6", "south_deep", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        boolean eyeOpen = fishStep(fish, player, "gate_sky_eye");
        if (!fishStep(fish, player, "deep") && !eyeOpen) {
            int f = fishCount(fish, player, "deep_fish");
            int g = fishCount(fish, player, "deep_fights");
            int nf = fishAmount(fish, "deep_fish", 10);
            int ng = fishAmount(fish, "deep_fights", 3);
            String label = LangPack.ui(player, "strand.label.deep", "The Deep: fish {f}/{n} · fights {g}/{m}")
                    .replace("{f}", Integer.toString(Math.min(f, nf))).replace("{n}", Integer.toString(nf))
                    .replace("{g}", Integer.toString(Math.min(g, ng))).replace("{m}", Integer.toString(ng));
            String status = LangPack.ui(player, "strand.status.fi6",
                            "Next: {n} fish in South Deep or Bellwater Cove, {m} of them fought and held (the rare ones pull).")
                    .replace("{n}", Integer.toString(nf)).replace("{m}", Integer.toString(ng));
            return fishView("FI6", onIsle ? FISH_ISLE + "water_south_deep" : FISH_PAD, label, status + quick, goal, isle, null, null);
        }
        if (!fishStep(fish, player, "trophy_delivery") && !eyeOpen) {
            String status = LangPack.ui(player, "strand.status.fi6_trophy",
                    "Next: a Trophy Fish for Hesk's wall at the Smoke House. Heavy fish and every rare one come home as a trophy; keep one.");
            if (fishCount(fish, player, "trophies_carried") > 0) {
                return fishView("FI6", onIsle ? FISH_ISLE + "npc_smoker" : FISH_PAD,
                        LangPack.ui(player, "strand.label.hesk_trophy", "Show Hesk your Trophy Fish · Smoke House"), status + quick, goal, isle, null, null);
            }
            return fishView("FI6", away, LangPack.ui(player, "strand.label.trophy_find", "Land a Trophy Fish · heavy or rare"),
                    status + quick, goal, awayPlace, null, null);
        }
        if (!remember(player, SEEN_ROD3, inv.rodTier >= 3) && !eyeOpen) {
            String status = LangPack.ui(player, "strand.status.fi6_rod",
                    "Next: The Keelhaul. Your Ripple Rod, 1 Compressed Pufferfish and 2 Compressed Salmon in the Recipe Book.");
            if (inv.compPuffer >= KEELHAUL_PUFFER && inv.compSalmon >= KEELHAUL_COMPRESSED && inv.rodTier >= 2) {
                return fishView("FI6", RECIPES, LangPack.ui(player, "strand.label.keelhaul_craft", "Craft: The Keelhaul · Recipe Book"),
                        status, goal, null, "RECIPES", "fishing_rod_3");
            }
            String label = LangPack.ui(player, "strand.label.keelhaul", "The Keelhaul: Compressed Pufferfish {p}/{q} · Salmon {s}/{n}")
                    .replace("{p}", Integer.toString(Math.min(inv.compPuffer, KEELHAUL_PUFFER)))
                    .replace("{q}", Integer.toString(KEELHAUL_PUFFER))
                    .replace("{s}", Integer.toString(Math.min(inv.compSalmon, KEELHAUL_COMPRESSED)))
                    .replace("{n}", Integer.toString(KEELHAUL_COMPRESSED));
            return fishView("FI6", away, label, status + quick, goal, awayPlace, null, null);
        }

        // FI7 · The Sky Eye
        gate = pierGate(player, fish, "FI7", "sky_eye", onIsle, goal, isle, quick);
        if (gate != null) {
            return gate;
        }
        if (!fishStep(fish, player, "eye")) {
            return fishView("FI7", onIsle ? FISH_ISLE + "water_sky_eye" : FISH_PAD,
                    LangPack.ui(player, "strand.label.eye", "Land a legendary in the Sky Eye"),
                    LangPack.ui(player, "strand.status.fi7",
                            "Next: a legendary out of the Sky Eye, the fall in the middle of the lake. Warm water and perfect strikes bring the big ones up.") + quick,
                    goal, isle, null, null);
        }
        String next = fishNext(fish, player, "waters");
        if (next != null) {
            int done = fishCount(fish, player, "waters_caught");
            int all = fishAmount(fish, "waters", 13);
            String label = LangPack.ui(player, "strand.label.every_water", "Every water: {d}/{n} · next {water}")
                    .replace("{d}", Integer.toString(Math.min(done, all))).replace("{n}", Integer.toString(all))
                    .replace("{water}", waterName(fish, next));
            return fishView("FI7", onIsle ? FISH_ISLE + "water_" + next : FISH_PAD, label,
                    LangPack.ui(player, "strand.status.fi7_all",
                            "Next: one fish from every water on the isle, then show Maren at the Harbourmaster's Hall.") + quick,
                    goal, isle, null, null);
        }
        return fishView("FI7", onIsle ? FISH_ISLE + "npc_harbourmaster" : FISH_PAD,
                LangPack.ui(player, "strand.label.maren_done", "Show Maren · Harbourmaster's Hall"),
                LangPack.ui(player, "strand.status.fi7_all",
                        "Next: one fish from every water on the isle, then show Maren at the Harbourmaster's Hall.") + quick,
                goal, isle, null, null);
    }

    /**
     * One ring on the way out: first Fishing {@code level} in the waters already open, then a walk to its pier gate (it
     * opens there). Null when the water is open for this player (or the isle has no such water).
     */
    private static View pierGate(Player player, de.aetherion.core.api.FishAccess fish, String stage, String water,
                                 boolean onIsle, String goal, String isle, String quick) {
        int need;
        boolean open;
        try {
            need = fish.waterLevel(water);
            open = need <= 0 || fish.waterOpen(player, water);
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
        if (open) {
            return null;
        }
        String name = waterName(fish, water); // water names are proper names, the same in every language
        int now = skillLevel(player, AetherSkill.Category.FISHING);
        if (now < need) {
            String label = LangPack.ui(player, "strand.label.fish_level", "Fishing {n}/{goal} · then {water}")
                    .replace("{n}", Integer.toString(now)).replace("{goal}", Integer.toString(need)).replace("{water}", name);
            String status = LangPack.ui(player, "strand.status.fish_level",
                            "Next: Fishing {goal} in the waters you have open; then the {water} gate opens for you. Every catch counts, perfect ones more.")
                    .replace("{goal}", Integer.toString(need)).replace("{water}", name);
            return fishView(stage, onIsle ? ANYWHERE : FISH_PAD, label, status + quick, goal, onIsle ? null : isle, null, null);
        }
        String label = LangPack.ui(player, "strand.label.pier_gate", "Open the {water} gate · walk up to it").replace("{water}", name);
        String status = LangPack.ui(player, "strand.status.pier_gate",
                "Next: walk up to the {water} gate. It swings open for you, and its water bites from then on.").replace("{water}", name);
        return fishView(stage, onIsle ? FISH_ISLE + "gate_" + water : FISH_PAD, label, status + quick, goal, isle, null, null);
    }

    private static boolean fishStep(de.aetherion.core.api.FishAccess fish, Player player, String step) {
        try {
            return fish.fishIsleStep(player, step);
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    private static int fishAmount(de.aetherion.core.api.FishAccess fish, String key, int fallback) {
        try {
            int n = fish.fishIsleAmount(key);
            return n > 0 ? n : fallback;
        } catch (LinkageError | RuntimeException ex) {
            return fallback;
        }
    }

    private static int fishCount(de.aetherion.core.api.FishAccess fish, Player player, String key) {
        try {
            return Math.max(0, fish.fishIsleCount(player, key));
        } catch (LinkageError | RuntimeException ex) {
            return 0;
        }
    }

    private static String fishNext(de.aetherion.core.api.FishAccess fish, Player player, String what) {
        try {
            return fish.fishIsleNext(player, what);
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
    }

    private static String waterName(de.aetherion.core.api.FishAccess fish, String water) {
        try {
            String name = fish.waterName(water);
            return name == null || name.isBlank() ? water : name;
        } catch (LinkageError | RuntimeException ex) {
            return water;
        }
    }

    private static View fishView(String stage, String target, String label, String status, String goal, String place,
                                 String tile, String focus) {
        return new View(Pick.FISH, stage, target, label, status, goal, place, tile, focus);
    }

    /** A strand that ran to its end (or is not built further yet): what the isle and the mainland offer now. */
    private static String doneLine(Player player, Pick pick) {
        return switch (pick) {
            case MINE -> LangPack.ui(player, "strand.status.mine_done",
                    "Mining is yours. The Lullveins' daily vein and hunt, Gorm's drill parts and Otto's contracts keep paying. On the side: the Assayer in Southridge takes Compressed Coal, and from Mining 20 a Crystal Find.");
            case FARM -> LangPack.ui(player, "strand.status.farm_done",
                    "The Farming Isle is yours. Hattie's Harvest Orders, Bram's Oven House and Gus's Crop Mastery keep paying; the spring at the top waits. Next tier: the Threshlord gear wants a Trophy Fish.");
            case FORAGE -> LangPack.ui(player, "strand.status.forage_done",
                    "The Foraging Isle is yours, up to the Old Heart. Pell's Lumber Board, Juniper's Forest Ledger and the Crown Finds keep paying, and the rite table at the Wayshrine takes your heartwood.");
            case FISH -> LangPack.ui(player, "strand.status.fish_done",
                    "The Fishing Isle is yours. Odile buys your trophies, Tilly's bait and Hesk's smoke house keep paying, and now and then the Eldermaw circles the big lake.");
            case COMBAT -> LangPack.ui(player, "strand.status.combat_done",
                    "The Pathwarden is down and the waste is yours. Every win adds a little Level, but the ferry to the Exile asks for Level 75, and the way up is the islands: Foraging, Farming, Fishing, Mining.");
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
            case COMBAT -> LangPack.ui(player, "strand.name_combat", "Combat");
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
        String title = !flag(player, LEDGER_CLOSED)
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

    // ------------------------------------------------------------------ the Shaft Foreman's skill tree step

    static final String FOREMAN_TALENT = "strand_foreman_talent";

    /**
     * The Shaft Foreman before his first shift (Robb 2026-12-05: "soll einem sagen, das man seinen skill auf nen
     * mining skill switchen soll. als kleiner extra schritt, bevor er einen losschickt"). Since the skill trees
     * (2026-12-11) that is the first point in the Mining tree: while it waits unspent he asks for it and the arrow
     * names the Journal page. True = handled, he keeps the shift back; false = his normal talk (a Mining point is
     * spent, or there is none to spend).
     */
    public static boolean foremanTreeStep(Player player, QuestNPC foreman, QuestManager quests) {
        if (!enabled() || player == null || foreman == null || quests == null
                || !QuestStoryGate.tutorialDone(player, quests) || !MountChain.flag(player, MountChain.MOUNT)) {
            return false;
        }
        Quest shift = quests.getQuest("first_shift");
        if (shift == null || quests.getQuestState(player, shift) != de.aetherion.quests.model.QuestState.AVAILABLE) {
            return false;
        }
        if (miningPointSpent(player) || !miningPointFree(player)) {
            return false;
        }
        if (!flag(player, FOREMAN_TALENT)) {
            mark(player, FOREMAN_TALENT);
            say(player, foreman, LangPack.say(player, "foreman.talent_first",
                    "Hold on, {player}. Nobody goes down my shaft green. Spend your first point in the Mining tree."));
            say(player, foreman, LangPack.say(player, "foreman.talent_where",
                    "Journal, Character, Skills, then Mining. Learn Faster Mining, then talk to me again and the shift is yours."));
        } else {
            say(player, foreman, LangPack.say(player, "foreman.talent_again",
                    "Mining tree first: Journal, Character, Skills. Then the shift."));
        }
        CACHE.remove(player.getUniqueId());
        QuestHint.clearPending(player);
        return true;
    }

    /** True once a point is spent in the Mining tree (or while the skill system is offline). */
    private static boolean miningPointSpent(Player player) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            if (items == null || items.getSkills() == null) {
                return true;
            }
            return items.getSkills().treeSpent(player, AetherSkill.Category.MINING) > 0;
        } catch (LinkageError | RuntimeException ex) {
            return true;
        }
    }

    /** True while a Mining tree point waits to be spent. */
    private static boolean miningPointFree(Player player) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items != null && items.getSkills() != null
                    && items.getSkills().treeFree(player, AetherSkill.Category.MINING) > 0;
        } catch (LinkageError | RuntimeException ignored) {
            return false;
        }
    }

    // ------------------------------------------------------------------ roads without Ledger (Robb 2026-12-19)

    /**
     * After her stamp Miss Ledger is help, never a gate (Robb 2026-12-19: "Sie hilft nur. Sie erschafft keine Barrier").
     * Whoever walks off on another road starts that road: stepping onto a skill isle, or talking to a person who
     * belongs to another strand (Vex, the Shaft Foreman, the isles' first people). The road switches with one quiet
     * note; a player who turned the arrow off keeps it off.
     */
    public static void adopt(Player player, Pick pick, QuestManager quests) {
        if (player == null || pick == null || pick == Pick.NONE || !active(player, quests)) {
            return;
        }
        Pick now = pick(player);
        if (now == pick || (now == Pick.NONE && explicitPick(player))) {
            return;
        }
        choose(player, pick);
        try {
            de.aetherion.core.api.HudNotes.whisper(player, de.aetherion.core.api.BarChrome.Icon.ARROW,
                    Component.text(LangPack.ui(player, "strand.adopted_title", "Road: {road}")
                            .replace("{road}", org.bukkit.ChatColor.stripColor(name(player, pick))), NamedTextColor.WHITE),
                    NamedTextColor.GRAY,
                    List.of(Component.text(LangPack.ui(player, "strand.adopted_line",
                            "Your arrow follows this road now. Miss Ledger can switch it."), NamedTextColor.GRAY)), 120);
        } catch (LinkageError | RuntimeException ignored) {
            // no notes here: the switch is enough
        }
    }

    /**
     * Talking to a person of another road starts that road. Not when the road the player follows points at this
     * person right now (the Mining road sends you past Vex and Cinder for the hook).
     */
    public static void adoptByNpc(Player player, String npcId, QuestManager quests) {
        if (player == null || npcId == null || quests == null || !active(player, quests)
                || isCurrent(player, quests, npcId)) {
            return;
        }
        Pick pick = switch (npcId.toLowerCase(Locale.ROOT)) {
            case "vex", "ash_scout", "rite_keeper", "arena_proctor" -> Pick.COMBAT;
            case "foreman", "surveyor" -> Pick.MINE;
            case "farmer", "farm_isle_guide" -> Pick.FARM;
            case "lumberjack", "forage_pad_guide", "canopy_clerk" -> Pick.FORAGE;
            case "fishmonger", "fisher" -> Pick.FISH;
            default -> null;
        };
        if (pick != null) {
            adopt(player, pick, quests);
        }
    }

    /** The skill isle under the player's feet as a road, or null. */
    private static Pick isleUnderfoot(Player player) {
        Location at = player.getLocation();
        try {
            de.aetherion.core.api.MiningAccess mining = AetherServices.mining();
            if (mining != null && mining.onMineIsle(at)) {
                return Pick.MINE;
            }
            de.aetherion.core.api.FarmAccess farm = AetherServices.farming();
            if (farm != null && farm.onFarmIsle(at)) {
                return Pick.FARM;
            }
            de.aetherion.core.api.FishAccess fish = AetherServices.fishing();
            if (fish != null && fish.onFishIsle(at)) {
                return Pick.FISH;
            }
            de.aetherion.core.api.ForageAccess forage = AetherServices.foraging();
            if (forage != null && forage.onForageIsle(at)) {
                return Pick.FORAGE;
            }
        } catch (LinkageError | RuntimeException ignored) {
            // an isle plugin missing or older
        }
        return null;
    }

    /**
     * Miss Ledger once the roads are open (Robb 2026-12-19: "lass sie einen kurzen Satz sagen und dann direkt ein Menü"):
     * one short line, then at once the menu: help with the road one is on, change the road, other topics.
     */
    public static boolean ledgerMenu(Player player, QuestNPC ledger, QuestManager quests) {
        if (!active(player, quests) || ledger == null) {
            return false;
        }
        TalkUx talk = TalkUx.get();
        say(player, ledger, LangPack.say(player, "ledger.menu_hello", "What can I do for you, {player}?"));
        if (talk == null || !talk.enabledFor(player)) {
            player.sendMessage("§7" + statusLine(player, quests));
            sendChooser(player, false);
            return true;
        }
        List<TalkUx.Choice> choices = new ArrayList<>();
        choices.add(new TalkUx.Choice(LangPack.say(player, "ledger.menu_help.label", "Help with my road"), NamedTextColor.GOLD, () -> {
            say(player, ledger, statusLine(player, quests));
            String held = heldQuestNote(player, quests);
            if (held != null) {
                say(player, ledger, held);
            }
        }, false, LangPack.say(player, "ledger.menu_help.echo", "What's next for me?")));
        choices.add(new TalkUx.Choice(LangPack.say(player, "ledger.menu_change.label", "Change my road"), NamedTextColor.AQUA,
                () -> offerRoads(player, ledger, quests), false,
                LangPack.say(player, "ledger.menu_change.echo", "I want another road.")));
        choices.add(new TalkUx.Choice(LangPack.say(player, "ledger.desk.more", "More topics…"), NamedTextColor.GRAY,
                () -> de.aetherion.quests.ui.LedgerBriefingGUI.open(player, "Miss Ledger"), false, null));
        if (!talk.choices(player, ledger.getId(), ledger.getName(), choices)) {
            player.sendMessage("§7" + statusLine(player, quests));
            sendChooser(player, false);
        }
        return true;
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
                    List.of(LangPack.ui(player, "isles_open_subtitle", "§aForage §8· §eFarm §8· §bFishing §8· §6Mining §8· §cCombat")),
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
            // the fifth road (Robb 2026-12-09: "man wird quasi von miss ledger her geschickt"): she sends you to Vex
            choices.add(chip(player, ledger, quests, Pick.COMBAT, NamedTextColor.RED,
                    LangPack.say(player, "ledger.roads.combat.echo", "I want to fight.")));
            if (talk.choices(player, ledger.getId(), ledger.getName(), choices)) {
                return;
            }
        }
        sendChooser(player, false);
    }

    private static TalkUx.Choice chip(Player player, QuestNPC ledger, QuestManager quests, Pick pick,
                                      NamedTextColor color, String echo) {
        String label = (flag(player, LEDGER_CLOSED) && explicitPick(player) && pick(player) == pick ? "✓ " : "") + chipLabel(player, pick);
        return new TalkUx.Choice(label, color, () -> {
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
            case COMBAT -> LangPack.say(player, "ledger.roads.combat.label", "Combat · Borderlands");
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
        List<Pick> picks = new ArrayList<>(List.of(Pick.MINE, Pick.FARM, Pick.FORAGE, Pick.FISH, Pick.COMBAT));
        if (withNone) {
            picks.add(Pick.NONE);
        }
        for (Pick pick : picks) {
            NamedTextColor color = switch (pick) {
                case MINE -> NamedTextColor.GOLD;
                case FARM -> NamedTextColor.YELLOW;
                case FORAGE -> NamedTextColor.GREEN;
                case FISH -> NamedTextColor.AQUA;
                case COMBAT -> NamedTextColor.RED;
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
     * Every second per player (QuestHint's tick): the first rite boss card and the one warning at the altar line for
     * whoever walks the Borderlands (no strand leads there any more), and on the Mining road the loadouts card.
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
        FightRoad.tick(player, quests);
        if (!active(player, quests)) {
            return;
        }
        Pick isle = isleUnderfoot(player);
        if (isle != null) {
            adopt(player, isle, quests);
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
            if (pick(player) != Pick.MINE) {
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

    /**
     * A quest was accepted: Vex's lesson starts the combat road for whoever walks up to him, and the Rite Warden
     * ties his spirit catcher.
     */
    public static void onAccepted(Player player, Quest quest) {
        if (player == null || quest == null || quest.getId() == null) {
            return;
        }
        CACHE.remove(player.getUniqueId());
        if ("lesson_steel".equalsIgnoreCase(quest.getId())) {
            AetherionQuests plugin = AetherionQuests.getInstance();
            QuestManager quests = plugin == null ? null : plugin.getQuestManager();
            if (quests != null && FightRoad.startedAtVex(player, quests)) {
                // one quiet line: the arrow changed roads, and where to change it back
                de.aetherion.core.api.ActionBarLane.show(player, Component.text(LangPack.ui(player, "strand.combat_started",
                        "Your road is Combat now. Miss Ledger or the Journal switch it back."), NamedTextColor.RED), 120, 5);
            }
        } else if ("border_rites".equalsIgnoreCase(quest.getId())) {
            later(40L, player, () -> FightRoad.catcher(player, QuestNPCRegistry.getNPC("rite_keeper")));
        }
    }

    // ------------------------------------------------------------------ plumbing

    static void say(Player player, QuestNPC npc, String line) {
        if (player == null || line == null) {
            return;
        }
        if (npc != null) {
            LivingNpcProfile.say(player, npc, line);
        } else {
            player.sendMessage("§f" + line);
        }
    }

    static void later(long ticks, Player player, Runnable task) {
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
    static final class Inv {
        int iron;
        int coal;
        int coalBlocks;
        int copper;
        int wheat;
        int carrots;
        int compWheat;
        int compPotato;
        /** Best Farming hoe carried (0: none, 1: Furrow Ledger, 2: Barnstorm Rake, 3: The Haymaker, ...). */
        int hoeTier;
        /** Best Fishing rod carried (0: none or a plain rod, 1: Nibble Rod, 2: Ripple Rod, 3: The Keelhaul, ...). */
        int rodTier;
        int salmon;
        int cod;
        int compCod;
        int compSalmon;
        int compPuffer;
        int oak;
        /** The Foraging strand on its isle (2026-12-17): the Windfall Axe's logs, The Felling's, Juniper's heartwood. */
        int birch;
        int spruce;
        int compJungle;
        int compAcacia;
        int heartOak;
        int axeTier;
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
        boolean hoe;
        boolean axe;
        boolean rod;
        boolean spirit;
        /** The combat road: plain iron ingots (Cinder and the Recipe Book take no blocks), the waste's drops, the kit. */
        int ironPlain;
        int silk;
        int barb;
        int bones;
        int flesh;
        int compBone;
        int compFlesh;
        boolean hook;
        boolean cryptSpirit;
        /** The rite boss of a Borderlands Spirit in the bag (the first one found), or null. */
        String spiritBoss;
        /** Best Combat Sword carried (0: none, 1: the stone one, 2: iron, ...), and the best Combat piece per slot. */
        int swordTier;
        int cHelmet;
        int cChest;
        int cLegs;
        int cBoots;

        /** Combat armour pieces of at least this tier, 0 to 4. */
        int combatPieces(int tier) {
            return (cHelmet >= tier ? 1 : 0) + (cChest >= tier ? 1 : 0) + (cLegs >= tier ? 1 : 0) + (cBoots >= tier ? 1 : 0);
        }

        /** The first Combat piece still below this tier, as its Recipe Book id (null: the set is complete). */
        String nextCombatPiece(int tier) {
            String suffix = tier <= 1 ? "" : "_" + tier;
            if (cHelmet < tier) {
                return "combat_helmet" + suffix;
            }
            if (cChest < tier) {
                return "combat_chestplate" + suffix;
            }
            if (cLegs < tier) {
                return "combat_leggings" + suffix;
            }
            return cBoots < tier ? "combat_boots" + suffix : null;
        }

        private static int tierOf(String id, String stem) {
            if (id.equals(stem)) {
                return 1;
            }
            if (id.startsWith(stem + "_")) {
                try {
                    return Integer.parseInt(id.substring(stem.length() + 1));
                } catch (NumberFormatException ex) {
                    return 0;
                }
            }
            return 0;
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
            String compBoneId = CompressedResource.BONE.compressedId();
            String compFleshId = CompressedResource.ROTTEN_FLESH.compressedId();
            String compWheatId = CompressedResource.WHEAT.compressedId();
            String compPotatoId = CompressedResource.POTATO.compressedId();
            String compCodId = CompressedResource.COD.compressedId();
            String compSalmonId = CompressedResource.SALMON.compressedId();
            String compPufferId = CompressedResource.PUFFERFISH.compressedId();
            String compJungleId = CompressedResource.JUNGLE_LOG.compressedId();
            String compAcaciaId = CompressedResource.ACACIA_LOG.compressedId();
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
                            if (inv.spiritBoss == null) {
                                inv.spiritBoss = BorderlandsRiteService.spiritBossId(item);
                            }
                        } else if (BorderlandsRiteService.isCryptSpirit(item)) {
                            inv.cryptSpirit = true;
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
                            case BONE -> inv.bones += n;
                            case ROTTEN_FLESH -> inv.flesh += n;
                            case COAL -> inv.coal += n;
                            case COAL_BLOCK -> {
                                inv.coal += 9 * n;
                                inv.coalBlocks += n;
                            }
                            case COPPER_INGOT -> inv.copper += n;
                            case COPPER_BLOCK -> inv.copper += 9 * n;
                            case WHEAT -> inv.wheat += n;
                            case CARROT -> inv.carrots += n;
                            case OAK_LOG -> inv.oak += n;
                            case BIRCH_LOG -> inv.birch += n;
                            case SPRUCE_LOG -> inv.spruce += n;
                            case SALMON -> inv.salmon += n;
                            case COD -> inv.cod += n;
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
                    inv.swordTier = Math.max(inv.swordTier, 1);
                } else if (lower.startsWith("combat_sword_")) {
                    inv.sword = true;
                    inv.sword2 = true;
                    inv.swordTier = Math.max(inv.swordTier, tierOf(lower, "combat_sword"));
                } else if (lower.startsWith("combat_helmet")) {
                    inv.cHelmet = Math.max(inv.cHelmet, tierOf(lower, "combat_helmet"));
                } else if (lower.startsWith("combat_chestplate")) {
                    inv.cChest = Math.max(inv.cChest, tierOf(lower, "combat_chestplate"));
                } else if (lower.startsWith("combat_leggings")) {
                    inv.cLegs = Math.max(inv.cLegs, tierOf(lower, "combat_leggings"));
                } else if (lower.startsWith("combat_boots")) {
                    inv.cBoots = Math.max(inv.cBoots, tierOf(lower, "combat_boots"));
                } else if (lower.equals("borderland_silk")) {
                    inv.silk += n;
                } else if (lower.equals("raider_barb")) {
                    inv.barb += n;
                } else if (lower.equals("grappling_hook")) {
                    inv.hook = true;
                } else if (lower.equals(compBoneId)) {
                    inv.compBone += n;
                } else if (lower.equals(compFleshId)) {
                    inv.compFlesh += n;
                } else if (lower.startsWith("farming_hoe")) {
                    inv.hoe = true;
                    inv.hoeTier = Math.max(inv.hoeTier, tierOf(lower, "farming_hoe"));
                } else if (lower.equals(compWheatId)) {
                    inv.compWheat += n;
                } else if (lower.equals(compPotatoId)) {
                    inv.compPotato += n;
                } else if (lower.startsWith("foraging_axe")) {
                    inv.axe = true;
                    inv.axeTier = Math.max(inv.axeTier, tierOf(lower, "foraging_axe"));
                } else if (lower.equals("isle_heartwood_oak")) {
                    inv.heartOak += n;
                } else if (lower.equals(compJungleId)) {
                    inv.compJungle += n;
                } else if (lower.equals(compAcaciaId)) {
                    inv.compAcacia += n;
                } else if (lower.startsWith("fishing_rod")) {
                    inv.rod = true;
                    inv.rodTier = Math.max(inv.rodTier, tierOf(lower, "fishing_rod"));
                } else if (lower.equals(compCodId)) {
                    inv.compCod += n;
                } else if (lower.equals(compSalmonId)) {
                    inv.compSalmon += n;
                } else if (lower.equals(compPufferId)) {
                    inv.compPuffer += n;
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
            stash(player, inv);
            return inv;
        }

        /**
         * The Stash counts like the bag (Robb 2026-12-15: the red thread's counters see it): its resources as if they
         * were carried, plain ones by material, Aetherion ones by id.
         */
        private static void stash(Player player, Inv inv) {
            Map<String, Integer> shelves;
            try {
                AetherionItems plugin = AetherionItems.getInstance();
                de.aetherion.items.stash.StashService service = plugin == null ? null : plugin.stash();
                if (service == null) {
                    return;
                }
                shelves = service.contents(player);
            } catch (LinkageError | RuntimeException ignored) {
                return;
            }
            for (Map.Entry<String, Integer> shelf : shelves.entrySet()) {
                String key = shelf.getKey();
                int n = shelf.getValue() == null ? 0 : shelf.getValue();
                if (n <= 0) {
                    continue;
                }
                switch (key) {
                    case "iron_ingot" -> {
                        inv.iron += n;
                        inv.ironPlain += n;
                    }
                    case "iron_block" -> inv.iron += 9 * n;
                    case "bone" -> inv.bones += n;
                    case "rotten_flesh" -> inv.flesh += n;
                    case "coal" -> inv.coal += n;
                    case "coal_block" -> {
                        inv.coal += 9 * n;
                        inv.coalBlocks += n;
                    }
                    case "copper_ingot" -> inv.copper += n;
                    case "copper_block" -> inv.copper += 9 * n;
                    case "wheat" -> inv.wheat += n;
                    case "carrot" -> inv.carrots += n;
                    case "oak_log" -> inv.oak += n;
                    case "birch_log" -> inv.birch += n;
                    case "spruce_log" -> inv.spruce += n;
                    case "isle_heartwood_oak" -> inv.heartOak += n;
                    case "salmon" -> inv.salmon += n;
                    case "cod" -> inv.cod += n;
                    case "borderland_silk" -> inv.silk += n;
                    case "raider_barb" -> inv.barb += n;
                    default -> {
                        if (key.equals(CompressedResource.BONE.compressedId())) {
                            inv.compBone += n;
                        } else if (key.equals(CompressedResource.ROTTEN_FLESH.compressedId())) {
                            inv.compFlesh += n;
                        } else if (key.equals(CompressedResource.WHEAT.compressedId())) {
                            inv.compWheat += n;
                        } else if (key.equals(CompressedResource.POTATO.compressedId())) {
                            inv.compPotato += n;
                        } else if (key.equals(CompressedResource.COD.compressedId())) {
                            inv.compCod += n;
                        } else if (key.equals(CompressedResource.SALMON.compressedId())) {
                            inv.compSalmon += n;
                        } else if (key.equals(CompressedResource.PUFFERFISH.compressedId())) {
                            inv.compPuffer += n;
                        } else if (key.equals(CompressedResource.RAW_COPPER.compressedId())) {
                            inv.compCopper += n;
                        } else if (key.equals(CompressedResource.RAW_IRON.compressedId())) {
                            inv.compIron += n;
                        } else if (key.equals(CompressedResource.COAL.compressedId())) {
                            inv.compCoal += n;
                        } else if (key.equals(CompressedResource.JUNGLE_LOG.compressedId())) {
                            inv.compJungle += n;
                        } else if (key.equals(CompressedResource.ACACIA_LOG.compressedId())) {
                            inv.compAcacia += n;
                        }
                    }
                }
            }
        }
    }
}
