package de.aetherion.guilds.island;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.guilds.logistics.LogisticsService;
import de.aetherion.guilds.logistics.Res;
import de.aetherion.guilds.model.PersonalIsland;
import de.aetherion.guilds.model.QuarryMinion;
import de.aetherion.guilds.model.QuarryType;
import de.aetherion.guilds.service.MinionService;
import de.aetherion.guilds.service.PersonalIslandService;
import de.aetherion.guilds.structure.BuildCosts;
import de.aetherion.guilds.structure.PlacedStructure;
import de.aetherion.guilds.structure.StructureService;
import de.aetherion.guilds.structure.StructureType;
import de.aetherion.guilds.util.GuildFormat;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

/**
 * The Dock and the stage ladder of a personal island (package 3 of the island plan).
 *
 * <p><b>Stages.</b> Every personal island has a stage, 0 to 3 ({@link Stages}). Stage 0 is the tour; each stage
 * after that is reached by shipping that stage's <b>phase contract</b> at the Dock. Reaching a stage raises the
 * Hub and the Island Tier for free (personal islands have no coin upgrade for either any more), lifts the quarry
 * level cap, opens the next parts on the Hub board and plays a short beat.
 *
 * <p><b>Contracts.</b> The Dock shows three kinds: the phase contract (the stage gate), two regular contracts
 * and one daily contract. Goods get in two ways: belts that end on the Dock (they go straight into the open
 * contracts, in that order, never into storage) or "Load from storage" in the Dock menu. A full contract is
 * collected by the airship (on its own while the owner is home, or from the menu). Rewards: coins, Dock Marks
 * (spent only on cosmetics: airship paint and harbour decoration), the parts of a second quarry at stage 1 (a
 * Quarry Core and eight Compressed of the island's trade good: the owner crafts the quarry themselves, once) and
 * Quarry Cores later on.
 *
 * <p><b>No ramp-up any more</b> (2026-12-01): stage 0 used to dig ten times as fast, so a new island saw 60 a
 * minute and then 6 at the Workyard. Quarries now dig at their own pace from the start (16 a minute at level 1,
 * see {@code QuarryType}); the tour doesn't wait on stone because it pays the first machines and belt tiles and
 * Corin tips the Mill's first two loads in. Quarries keep digging while the owner is away; coming home prints
 * what reached storage meanwhile. {@code stages.ramp-multiplier} is no longer read.
 *
 * <p>Saved in the island's own file, section {@code dock}.
 */
public final class DockService implements Listener, LogisticsService.Export {

    public enum Kind {
        PHASE,
        DAILY,
        REGULAR,
        GUILD
    }

    /** One line of a contract: a good and how many. */
    public record Need(Res res, long amount) {
    }

    /** A contract at the Dock. {@code extra}: "kit:OAK_LOG" (a quarry's parts), "quarry:OAK_LOG", "core:2" or null. */
    public static final class Contract {
        final Kind kind;
        final String title;
        final String client;
        final List<Need> needs;
        final long coins;
        final int marks;
        final String extra;
        final Map<Res, Long> loaded = new LinkedHashMap<>();

        Contract(Kind kind, String title, String client, List<Need> needs, long coins, int marks, String extra) {
            this.kind = kind;
            this.title = title;
            this.client = client;
            this.needs = List.copyOf(needs);
            this.coins = coins;
            this.marks = marks;
            this.extra = extra;
        }

        public Kind kind() {
            return kind;
        }

        public String title() {
            return title;
        }

        public String client() {
            return client;
        }

        public List<Need> needs() {
            return needs;
        }

        public long coins() {
            return coins;
        }

        public int marks() {
            return marks;
        }

        public String extra() {
            return extra;
        }

        public long loaded(Res res) {
            return loaded.getOrDefault(res, 0L);
        }

        public long missing(Res res) {
            long need = 0L;
            for (Need line : needs) {
                if (line.res() == res) {
                    need += line.amount();
                }
            }
            return Math.max(0L, need - loaded(res));
        }

        public boolean full() {
            for (Need line : needs) {
                if (missing(line.res()) > 0L) {
                    return false;
                }
            }
            return !needs.isEmpty();
        }

        /** 0..1 over all lines (raw-equivalent). */
        public double fill() {
            long want = 0L;
            long have = 0L;
            for (Need line : needs) {
                want += line.res().rawEquivalent(line.amount());
                have += line.res().rawEquivalent(Math.min(line.amount(), loaded(line.res())));
            }
            return want <= 0L ? 0.0 : Math.min(1.0, have / (double) want);
        }
    }

    private static final class State {
        int stage;
        int marks;
        int pressed;
        int shipped;
        /** Prizes the broker paid (Grand Hub orders). */
        int prizes;
        /** Raw-equivalent of goods no contract wanted, sold for Dock Marks every SURPLUS_PER_MARK. */
        long surplus;
        String paint = "white";
        final Set<String> paints = new HashSet<>(Set.of("white"));
        /** Raw-equivalent in storage when the owner last left (-1: nothing to report). */
        long away = -1L;
        long dailyDay;
        boolean dailyDone;
        long nextRegularAt;
        Contract phase;
        Contract daily;
        final List<Contract> regular = new ArrayList<>();
        /** The Guild Hall's order (only while the owner's guild has a Hall); coins go to the guild bank. */
        Contract guild;
        long nextGuildAt;
        /**
         * Paid rewards the owner's bag had no room for ("kit:COAL", "core:1", "quarry:COAL"): handed over as soon as
         * there is room, never dropped (a full bag on the Dock at the island's edge used to drop the second quarry's
         * parts on the ground, 2026-12-01).
         */
        final List<String> owed = new ArrayList<>();
    }

    /** What the Dock needs to know about the owner's guild (attached by the plugin; null = no guilds). */
    public interface GuildLink {
        /** The owner's guild name when its Guild Hall is built, else null. */
        String hallGuild(UUID owner);

        /** True when the owner's guild has finished its Harbour Beacon (+10 % quarry speed at home). */
        boolean beacon(UUID owner);

        /** Puts coins into the owner's guild bank. False when the owner has no guild. */
        boolean payGuild(UUID owner, long coins);

        /** True when the owner is in a guild at all. */
        boolean member(UUID owner);
    }

    /** Beacon bonus on every quarry of a member's own island, in percent. */
    public static final int BEACON_BONUS = 10;
    /** Pause before the Guild Hall posts its next order. */
    private static final long GUILD_PAUSE = 4L * 60L * 60L * 1000L;
    private GuildLink guildLink;

    public void attachGuild(GuildLink link) {
        this.guildLink = link;
    }

    private static final String AIRSHIP_TAG = "aeg_airship";
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    private final JavaPlugin plugin;
    private final HostService hosts;
    private final PersonalIslandService personal;
    private final StructureService structures;
    private final MinionService minions;
    private final IslandFiles files;
    private final Map<UUID, State> states = new HashMap<>();
    private final Set<UUID> flying = new HashSet<>();
    private final Map<UUID, Long> joinedAt = new HashMap<>();
    private final Set<Entity> airshipParts = new HashSet<>();
    private BiConsumer<Player, List<String>> say = (player, lines) -> lines.forEach(line -> player.sendMessage("§7" + line));
    private BiConsumer<Player, Integer> stageListener = (player, stage) -> {
    };
    private boolean dirty;
    private long clock;

    public DockService(JavaPlugin plugin, HostService hosts, PersonalIslandService personal, StructureService structures,
                       MinionService minions, IslandFiles files) {
        this.plugin = plugin;
        this.hosts = hosts;
        this.personal = personal;
        this.structures = structures;
        this.minions = minions;
        this.files = files;
        load();
    }

    /** The isle hand speaks the stage beats (falls back to chat). */
    public void attachVoice(BiConsumer<Player, List<String>> say) {
        if (say != null) {
            this.say = say;
        }
    }

    /** Told after a stage is reached (the tour closes its last step on it). */
    public void onStage(BiConsumer<Player, Integer> listener) {
        if (listener != null) {
            this.stageListener = listener;
        }
    }

    // ------------------------------------------------------------------------------------------------
    // the stage
    // ------------------------------------------------------------------------------------------------

    /** The island's stage (0..3); guild islands have none (-1). */
    public int stage(IslandHost host) {
        if (host == null || host.isGuild()) {
            return -1;
        }
        return state(host.id()).stage;
    }

    public boolean personalStages(IslandHost host) {
        return host != null && !host.isGuild();
    }

    public int pressed(IslandHost host) {
        return host == null || host.isGuild() ? 0 : state(host.id()).pressed;
    }

    public int marks(IslandHost host) {
        return host == null || host.isGuild() ? 0 : state(host.id()).marks;
    }

    public int shipped(IslandHost host) {
        return host == null || host.isGuild() ? 0 : state(host.id()).shipped;
    }

    /** Why a building can't grow to {@code toLevel} yet on this island (null when the stage allows it). */
    public String upgradeGate(IslandHost host, StructureType type, int toLevel) {
        if (!personalStages(host)) {
            return null;
        }
        if (type == StructureType.WORKSHOP) {
            return "Your Hub grows with your island's stage: ship the phase contract at your Dock.";
        }
        int need = Stages.upgradeStage(type, toLevel);
        int stage = stage(host);
        return stage >= need ? null : "Needs " + Stages.label(need) + " (ship the phase contract at your Dock).";
    }

    /** Why a quarry can't reach {@code toLevel} yet (null when it can). */
    public String quarryGate(PersonalIsland island, int toLevel) {
        if (island == null) {
            return null;
        }
        int stage = state(island.ownerId()).stage;
        int cap = Stages.quarryCap(stage);
        if (toLevel <= cap) {
            return null;
        }
        int next = stage;
        while (next < Stages.MAX && Stages.quarryCap(next) < toLevel) {
            next++;
        }
        return "Quarries stop at Lv" + cap + " on " + Stages.label(stage) + ". " + Stages.label(next)
                + " lifts that: ship the phase contract at your Dock.";
    }

    /** Land is bought from the Grand Hub on (null when allowed). */
    public String landGate(IslandHost host) {
        if (!personalStages(host) || Stages.landOpen(stage(host))) {
            return null;
        }
        return "Land opens on " + Stages.label(3) + ". Ship your phase contracts at the Dock to get there.";
    }

    /** Admin / testing: put an island on a stage (raises Hub and Island Tier like the real thing). */
    public void setStage(Player player, IslandHost host, int stage) {
        if (!personalStages(host)) {
            return;
        }
        State state = state(host.id());
        state.stage = Stages.clamp(stage);
        state.phase = phaseContract(host, state.stage);
        dirty = true;
        applyStage(host, state.stage);
        if (player != null) {
            player.sendMessage("§a" + hosts.title(host) + " is on " + Stages.label(state.stage) + " now.");
        }
    }

    private void applyStage(IslandHost host, int stage) {
        PersonalIsland island = hosts.island(host);
        if (island != null) {
            int tier = Stages.islandTier(stage);
            if (island.islandLevel() < tier) {
                island.setIslandLevel(tier);
                hosts.save(host);
            }
            for (QuarryMinion minion : island.minions()) {
                minion.setBoost(boostFor(stage));
            }
        }
        PlacedStructure hub = structures.hub(host);
        if (hub != null) {
            structures.raiseFree(hub, Stages.hubLevel(stage));
        }
    }

    /** 1 on every stage since 2026-12-01 (the stage-0 ramp ended in a cliff at stage 1, see the class comment). */
    private int boostFor(int stage) {
        return 1;
    }

    // ------------------------------------------------------------------------------------------------
    // the hand press (Hub lectern): 128 Cobblestone from storage into 1 Compressed Cobblestone
    // ------------------------------------------------------------------------------------------------

    public static final long PRESS_RAW = Res.UNIT;

    public boolean press(Player player, IslandHost host) {
        if (host == null) {
            return false;
        }
        if (!hosts.canPlace(player, host)) {
            player.sendMessage(hosts.rankHint(host, "use the press"));
            return false;
        }
        if (!structures.pay(player, host, List.of(new BuildCosts.Line(BuildCosts.COBBLE, PRESS_RAW)))) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.8f);
            return false;
        }
        structures.giveGoods(player, host, BuildCosts.COMPRESSED, 1L);
        if (!host.isGuild()) {
            state(host.id()).pressed++;
            dirty = true;
        }
        structures.milestone(host, "hand_press");
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.8f, 0.9f);
        player.playSound(player.getLocation(), Sound.BLOCK_STONE_BREAK, 1f, 0.7f);
        PlacedStructure hub = structures.hub(host);
        World world = hosts.world(host);
        if (hub != null && world != null) {
            Location top = new Location(world, hub.centerX(), hub.y() + 2.2, hub.centerZ());
            de.aetherion.core.api.Vfx.puff(top, Particle.BLOCK, 30, Math.max(0.6, 0.6), Material.COBBLESTONE.createBlockData());
            de.aetherion.core.api.Vfx.puff(top, Particle.CLOUD, 8, Math.max(0.4, 0.4), null);
        }
        if (IslandUi.cards(player)) {
            // a repeat action: one line in the action bar, the chat stays free
            ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .deserialize("§a✦ Pressed: §f128 Cobblestone §8→ §a1 Compressed Cobblestone §8(in storage)"));
        } else {
            player.sendMessage("§a✦ Pressed by hand: §f128 Cobblestone §8→ §a1 Compressed Cobblestone §8(in storage)");
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------
    // contracts
    // ------------------------------------------------------------------------------------------------

    /** The contracts on the Dock board right now: phase (if any), daily (if open), regular. */
    public List<Contract> contracts(IslandHost host) {
        if (!personalStages(host)) {
            return List.of();
        }
        State state = state(host.id());
        refresh(host, state);
        List<Contract> out = new ArrayList<>();
        if (state.phase != null) {
            out.add(state.phase);
        }
        if (state.daily != null && !state.dailyDone) {
            out.add(state.daily);
        }
        if (state.guild != null) {
            out.add(state.guild);
        }
        out.addAll(state.regular);
        return out;
    }

    /** The Guild Hall's order on this Dock, or null (no guild, no Hall, or between orders). */
    public Contract guildOrder(IslandHost host) {
        if (!personalStages(host)) {
            return null;
        }
        State state = state(host.id());
        refresh(host, state);
        return state.guild;
    }

    /** Why there is no guild order (for the board), or null when there is one. */
    public String guildOrderHint(IslandHost host) {
        if (!personalStages(host)) {
            return null;
        }
        State state = state(host.id());
        if (state.guild != null) {
            return null;
        }
        if (guildLink == null || guildLink.hallGuild(host.id()) == null) {
            return "Guilds with a finished Guild Hall send their members bigger orders here.";
        }
        if (state.stage < 1) {
            return "Your guild's orders start once you reach Stage 1.";
        }
        long left = state.nextGuildAt - System.currentTimeMillis();
        return "Next guild order in " + FactoryProgress.duration(Math.max(0L, left)) + ".";
    }

    public Contract phase(IslandHost host) {
        if (!personalStages(host)) {
            return null;
        }
        State state = state(host.id());
        refresh(host, state);
        return state.phase;
    }

    public Contract daily(IslandHost host) {
        if (!personalStages(host)) {
            return null;
        }
        State state = state(host.id());
        refresh(host, state);
        return state.dailyDone ? null : state.daily;
    }

    public List<Contract> regular(IslandHost host) {
        if (!personalStages(host)) {
            return List.of();
        }
        State state = state(host.id());
        refresh(host, state);
        return List.copyOf(state.regular);
    }

    public boolean flying(IslandHost host) {
        return host != null && flying.contains(host.id());
    }

    public PlacedStructure dock(IslandHost host) {
        for (PlacedStructure structure : structures.of(host)) {
            if (structure.type() == StructureType.DOCK) {
                return structure;
            }
        }
        return null;
    }

    /** New daily each day, regular contracts back after their short pause, the phase contract for the stage. */
    private void refresh(IslandHost host, State state) {
        if (state.phase == null && state.stage < Stages.MAX) {
            state.phase = phaseContract(host, state.stage);
            dirty = true;
        }
        if (dock(host) == null) {
            return; // the board fills once there is a Dock
        }
        long today = LocalDate.now(ZONE).toEpochDay();
        if (state.dailyDay != today) {
            state.dailyDay = today;
            state.dailyDone = false;
            state.daily = generate(host, state, Kind.DAILY);
            dirty = true;
        }
        long now = System.currentTimeMillis();
        while (state.regular.size() < 2 && now >= state.nextRegularAt) {
            Contract fresh = generate(host, state, Kind.REGULAR);
            if (fresh == null) {
                break;
            }
            state.regular.add(fresh);
            dirty = true;
        }
        String hall = guildLink == null ? null : guildLink.hallGuild(host.id());
        if (state.guild != null && hall == null) {
            state.guild = null; // left the guild (or no guild plugin): the order goes back to the Hall
            dirty = true;
        }
        if (state.guild == null && hall != null && state.stage >= 1 && now >= state.nextGuildAt) {
            Contract fresh = generate(host, state, Kind.GUILD);
            if (fresh != null) {
                state.guild = new Contract(Kind.GUILD, fresh.title(), "Guild Hall · " + hall, fresh.needs(),
                        fresh.coins(), fresh.marks(), fresh.extra());
                dirty = true;
            }
        }
    }

    private Contract phaseContract(IslandHost host, int stage) {
        QuarryType trade = trade(host);
        return switch (Stages.clamp(stage)) {
            // pressed stone and raw stone, because that's what the tour's Splitter shares the quarry into
            case 0 -> new Contract(Kind.PHASE, "First Shipment", "Quarry Broker, Southwood",
                    List.of(new Need(BuildCosts.COMPRESSED, 1L), new Need(Res.of(QuarryType.COBBLESTONE, Res.Form.RAW), 64L)),
                    2_000L, 5, "kit:" + trade.name());
            case 1 -> new Contract(Kind.PHASE, "Workyard Order", "Quarry Broker, Southwood",
                    List.of(new Need(BuildCosts.COMPRESSED, 32L), new Need(Res.of(trade, Res.Form.RAW), 128L)),
                    10_000L, 15, "core:1");
            case 2 -> new Contract(Kind.PHASE, "Foreman's Order", "Quarry Broker, Southwood",
                    List.of(new Need(Res.of(QuarryType.COBBLESTONE, Res.Form.COMPACTED), 4L),
                            new Need(Res.of(trade, Res.Form.COMPRESSED), 32L)),
                    30_000L, 40, "core:2");
            default -> null;
        };
    }

    /** The trade of the island's starter: its second quarry and its phase goods. */
    public QuarryType trade(IslandHost host) {
        StarterLayout starter = hosts.starter(host);
        if (starter == null) {
            return QuarryType.COAL;
        }
        return switch (starter) {
            case GROVE -> QuarryType.OAK_LOG;
            case TIDE -> QuarryType.COD;
            default -> QuarryType.COAL;
        };
    }

    private Contract generate(IslandHost host, State state, Kind kind) {
        long[] base = {192L, 768L, 3_072L, 12_288L};
        long target = base[Stages.clamp(state.stage)] * (kind == Kind.DAILY ? 3L : kind == Kind.GUILD ? 4L : 1L);
        target = Math.round(target * (0.75 + ThreadLocalRandom.current().nextDouble() * 0.75));
        List<Res> pool = new ArrayList<>();
        Set<QuarryType> types = EnumSet.of(QuarryType.COBBLESTONE);
        for (QuarryMinion minion : hosts.minions(host)) {
            types.add(minion.quarryType());
        }
        boolean mill = structures.count(host, StructureType.MILL) > 0;
        boolean forge = structures.count(host, StructureType.FORGE) > 0;
        for (QuarryType type : types) {
            pool.add(Res.of(type, Res.Form.RAW));
            if (mill && Res.UNIT <= target) {
                pool.add(Res.of(type, Res.Form.COMPRESSED));
            }
            if (forge && (long) Res.UNIT * Res.UNIT <= target) {
                pool.add(Res.of(type, Res.Form.COMPACTED));
            }
        }
        // two regular contracts never want the same good
        for (Contract other : state.regular) {
            for (Need need : other.needs()) {
                if (pool.size() > 1) {
                    pool.remove(need.res());
                }
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        Res res = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        long amount = amountFor(res, target);
        double coinRate = 2.0 + 0.5 * Stages.clamp(state.stage);
        long coins = Math.round(target * coinRate / 50.0) * 50L;
        int marks = (int) Math.max(1L, Math.min(12L, 1L + target / 512L));
        String extra = null;
        String title = client(res.type());
        List<Need> needs = new ArrayList<>(List.of(new Need(res, amount)));
        if (kind == Kind.REGULAR && state.stage >= Stages.MAX && pool.size() > 1
                && ThreadLocalRandom.current().nextDouble() < BIG_ORDER_CHANCE) {
            // the Grand Hub's big commissions: a second good on the same order, half again the pay, better prizes
            List<Res> others = new ArrayList<>(pool);
            others.remove(res);
            Res second = others.get(ThreadLocalRandom.current().nextInt(others.size()));
            needs.add(new Need(second, amountFor(second, target / 2)));
            coins = Math.round(coins * 1.5 / 50.0) * 50L;
            marks += 3;
            title = BIG_ORDER;
        }
        if (kind == Kind.DAILY) {
            coins *= 2L;
            marks = marks * 2 + 2;
            extra = state.stage >= 2 ? "core:1" : null;
            title = "Daily Order";
        } else if (kind == Kind.GUILD) {
            // the coins go to the guild bank; the member keeps double marks
            marks = marks * 2;
            title = "Guild Order";
        }
        return new Contract(kind, title, client(res.type()), needs, coins, marks, extra);
    }

    /** How many of {@code res} an order of {@code target} raw-equivalent asks for (round numbers for raw goods). */
    private static long amountFor(Res res, long target) {
        double rate = Math.max(0.2, res.type().rate());
        long amount = Math.max(1L, Math.round(target * rate / (double) res.rawEquivalent(1L)));
        if (res.form() == Res.Form.RAW && amount > 32L) {
            amount = Math.max(16L, Math.round(amount / 16.0) * 16L);
        }
        return amount;
    }

    /** At the Grand Hub about a third of the regular orders want two goods (and pay more, with better prizes). */
    private static final double BIG_ORDER_CHANCE = 0.35;
    public static final String BIG_ORDER = "Broker's Commission";

    private static String client(QuarryType type) {
        String id = type.name();
        if (type == QuarryType.COBBLESTONE) {
            return "Southwood Masons";
        }
        if (type == QuarryType.COAL || id.startsWith("RAW_")) {
            return "Harbour Smithy";
        }
        if (id.endsWith("_LOG") || id.endsWith("_STEM") || type == QuarryType.BAMBOO_BLOCK) {
            return "Timberwright's Hall";
        }
        if (type == QuarryType.COD) {
            return "Fishmonger's Row";
        }
        if (type == QuarryType.WHEAT || type == QuarryType.CARROT || type == QuarryType.POTATO) {
            return "Southwood Bakery";
        }
        return "Mainland Traders";
    }

    // ------------------------------------------------------------------------------------------------
    // filling: belts (LogisticsService.Export) and "load from storage"
    // ------------------------------------------------------------------------------------------------

    @Override
    public long accept(PlacedStructure dockStructure, Res res, long amount) {
        IslandHost host = dockStructure.host();
        if (!personalStages(host) || amount <= 0L || dockStructure.building()) {
            return 0L;
        }
        long left = amount;
        for (Contract contract : contracts(host)) {
            long take = Math.min(left, contract.missing(res));
            if (take > 0L) {
                contract.loaded.merge(res, take, Long::sum);
                left -= take;
            }
            if (left <= 0L) {
                break;
            }
        }
        State state = state(host.id());
        if (left > 0L && state.stage >= 1 && !flying(host)) {
            // what no contract wants goes on the surplus barge: Dock Marks for every full load
            state.surplus += res.rawEquivalent(left);
            left = 0L;
            if (state.surplus >= SURPLUS_PER_MARK) {
                int earned = (int) Math.min(Integer.MAX_VALUE, state.surplus / SURPLUS_PER_MARK);
                state.surplus -= (long) earned * SURPLUS_PER_MARK;
                state.marks += earned;
                Player owner = Bukkit.getPlayer(host.id());
                if (owner != null) {
                    ActionBarLane.show(owner, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                            .deserialize("§b+" + earned + " Dock Mark" + (earned == 1 ? "" : "s") + " §7for surplus"));
                }
            }
        }
        if (left < amount) {
            dirty = true;
        }
        return amount - left;
    }

    /** Surplus raw-equivalent sold for one Dock Mark. */
    public static final long SURPLUS_PER_MARK = 512L;

    public long surplus(IslandHost host) {
        return host == null || host.isGuild() ? 0L : state(host.id()).surplus;
    }

    @Override
    public String line(PlacedStructure dockStructure) {
        IslandHost host = dockStructure.host();
        if (!personalStages(host)) {
            return "§8Contracts: personal islands";
        }
        if (flying(host)) {
            return "§b✈ The airship is in";
        }
        for (Contract contract : contracts(host)) {
            if (contract.full()) {
                return "§a✔ " + contract.title() + " §7ready to ship";
            }
        }
        for (Contract contract : contracts(host)) {
            Need need = contract.needs().get(0);
            return "§7" + contract.title() + ": §f" + GuildFormat.compact(Math.min(need.amount(), contract.loaded(need.res())))
                    + "§8/§f" + GuildFormat.compact(need.amount()) + " " + need.res().color() + need.res().display();
        }
        if (stage(host) >= 1) {
            return "§7Surplus: §f" + state(host.id()).surplus + "§8/§f" + SURPLUS_PER_MARK + " §7→ §b1 Dock Mark";
        }
        return "§8No contract open";
    }

    /** Loads what a contract still misses from the island's storage. Returns how much went in. */
    public long load(Player player, IslandHost host, Contract contract) {
        if (contract == null || !hosts.canPlace(player, host)) {
            return 0L;
        }
        long moved = 0L;
        for (Need need : contract.needs()) {
            long missing = contract.missing(need.res());
            long take = Math.min(missing, structures.stock(host, need.res()));
            if (take > 0L) {
                long got = structures.takeStock(host, need.res(), take);
                contract.loaded.merge(need.res(), got, Long::sum);
                moved += got;
            }
        }
        if (moved > 0L) {
            dirty = true;
            player.playSound(player.getLocation(), Sound.BLOCK_BARREL_CLOSE, 0.8f, 1.0f);
        }
        return moved;
    }

    // ------------------------------------------------------------------------------------------------
    // shipping
    // ------------------------------------------------------------------------------------------------

    /** Sends the airship for a full contract: rewards now, the ship comes in and leaves. */
    public boolean ship(Player player, IslandHost host, Contract contract) {
        if (contract == null || !personalStages(host)) {
            return false;
        }
        if (!contract.full()) {
            player.sendMessage(t(player, "§7That contract isn't full yet.", "§7Dieser Auftrag ist noch nicht voll."));
            return false;
        }
        PlacedStructure dock = dock(host);
        if (dock == null || dock.building()) {
            player.sendMessage(t(player, "§7Build a Dock first: the airship ties up there.",
                    "§7Bau zuerst ein Dock: Dort legt das Luftschiff an."));
            return false;
        }
        if (flying.contains(host.id())) {
            player.sendMessage(t(player, "§7The airship is still out. A moment.",
                    "§7Das Luftschiff ist noch unterwegs. Einen Moment."));
            return false;
        }
        State state = state(host.id());
        switch (contract.kind()) {
            case PHASE -> {
                if (state.phase != contract) {
                    return false;
                }
                state.phase = null;
            }
            case DAILY -> {
                if (state.daily != contract) {
                    return false;
                }
                state.dailyDone = true;
            }
            case GUILD -> {
                if (state.guild != contract) {
                    return false;
                }
                state.guild = null;
                state.nextGuildAt = System.currentTimeMillis() + GUILD_PAUSE;
            }
            default -> {
                if (!state.regular.remove(contract)) {
                    return false;
                }
                state.nextRegularAt = System.currentTimeMillis() + 60_000L;
            }
        }
        state.shipped++;
        state.marks += contract.marks();
        dirty = true;
        boolean toGuild = contract.kind() == Kind.GUILD && guildLink != null
                && guildLink.payGuild(host.id(), contract.coins());
        if (!toGuild) {
            hosts.refund(player, host, contract.coins());
        }
        String extra = giveExtra(player, host, contract.extra());
        // the Grand Hub: the broker adds a prize to every order (the top stage has no phase contract left)
        Prize prize = state.stage >= Stages.MAX ? rollPrize(player, host, contract) : null;
        if (prize != null) {
            payPrize(player, host, prize);
        }
        structures.milestone(host, "first_ship");
        int stageBefore = state.stage;
        if (contract.kind() == Kind.PHASE) {
            state.stage = Stages.clamp(state.stage + 1);
            state.phase = phaseContract(host, state.stage);
            applyStage(host, state.stage);
            structures.milestone(host, "stage_" + state.stage);
        }
        List<String> rewards = new ArrayList<>();
        rewards.add("§6+" + GuildFormat.compact(contract.coins()) + (toGuild
                ? t(player, " coins to the guild bank", " Coins für die Gildenbank") : t(player, " coins", " Coins")));
        rewards.add("§b+" + contract.marks() + " Dock Marks");
        if (extra != null) {
            rewards.add(extra);
        }
        String next = prize != null ? prize.line(player) : t(player, "§8for " + contract.client() + " · the airship is on its way",
                "§8für " + contract.client() + " · das Luftschiff ist unterwegs");
        // the contract's title is a name (as on the Dock board); only the word around it is the player's language
        String shipped = contract.title() + t(player, " shipped", " verschifft");
        if (!IslandUi.toast(player, shipped, String.join("§7, ", rewards), next)) {
            player.sendMessage("§a✦ " + shipped + " §8(" + contract.client() + ")§a: " + String.join("§7, ", rewards));
            if (prize != null && prize.rarity().ordinal() < Rarity.RARE.ordinal()) {
                player.sendMessage(prize.line(player));
            }
        }
        int stageAfter = state.stage;
        flying.add(host.id());
        Airship airship = new Airship(player, host, dock, state.paint, prize == null ? null : prize.rarity(), () -> {
            flying.remove(host.id());
            if (stageAfter > stageBefore && player.isOnline()) {
                stageBeat(player, host, stageAfter);
            }
        });
        airship.start();
        return true;
    }

    /**
     * Pays a contract's extra into the owner's bag: the second quarry's parts ("kit:COAL"), the isle hand's spare set
     * of them ("spare:COAL"), a quarry ("quarry:COAL") or Quarry Cores ("core:1"). What doesn't fit waits (see
     * {@link State#owed}) and comes as soon as there is room. Returns the reward line for the toast, or null.
     */
    private String giveExtra(Player player, IslandHost host, String extra) {
        if (extra == null || extra.isBlank()) {
            return null;
        }
        Paid paid = items(player, extra);
        if (paid == null || paid.items().isEmpty()) {
            return null;
        }
        boolean spare = extra.startsWith("spare:");
        if (paid.kit() != null && !spare) {
            kitListener.accept(player, host);
        }
        if (host != null && freeSlots(player) < paid.items().size()) {
            state(host.id()).owed.add(extra);
            dirty = true;
            return paid.line() + " §8(" + t(player, "waiting for room in your bag", "wartet auf Platz in deiner Tasche")
                    + ")";
        }
        for (ItemStack item : paid.items()) {
            hand(player, item);
        }
        if (paid.kit() != null) {
            // the quarry's recipe opens once its good was "obtained": the broker's goods count
            de.aetherion.guilds.util.AetherionItemsAccess.noteObtained(player, paid.items().get(paid.items().size() - 1));
        }
        if (spare && host != null) {
            spareListener.accept(host);
        }
        return paid.line();
    }

    /** What an extra pays: the items, the reward line and, for a quarry's parts, the quarry they make. */
    private record Paid(List<ItemStack> items, String line, QuarryType kit) {
    }

    /** What {@code extra} pays, with its reward line in the player's language. */
    private Paid items(Player player, String extra) {
        int colon = extra.indexOf(':');
        String kind = colon < 0 ? extra : extra.substring(0, colon);
        String value = colon < 0 ? "" : extra.substring(colon + 1);
        switch (kind) {
            case "kit", "spare" -> {
                // the parts of a quarry, not the quarry: one Quarry Core and eight Compressed of its good, which
                // is exactly the recipe. The owner builds it once (or Corin puts it together) and knows how every
                // quarry is made.
                QuarryType type = quarryType(value);
                ItemStack core = de.aetherion.guilds.util.AetherionItemsAccess.create(QuarryType.CORE_ID);
                ItemStack goods = Res.of(type, Res.Form.COMPRESSED).stack(QUARRY_KIT_GOODS);
                if (core == null || goods == null) {
                    // no Items on this server: nothing could be crafted, so it is the quarry itself
                    return new Paid(List.of(minions.createQuarryItem(type)), "§e+1 " + type.display(), null);
                }
                goods.setAmount(QUARRY_KIT_GOODS);
                return new Paid(List.of(core, goods), "§d+1 Quarry Core§7, §a+" + QUARRY_KIT_GOODS + " Compressed "
                        + type.productName() + " §8(= " + t(player, "your ", "dein ") + type.display() + ")", type);
            }
            case "quarry" -> {
                QuarryType type = quarryType(value);
                return new Paid(List.of(minions.createQuarryItem(type)), "§e+1 " + type.display(), null);
            }
            case "core" -> {
                int amount = 1;
                try {
                    amount = Math.max(1, Integer.parseInt(value));
                } catch (NumberFormatException ignored) {
                }
                ItemStack core = de.aetherion.guilds.util.AetherionItemsAccess.create(QuarryType.CORE_ID);
                if (core == null) {
                    return null;
                }
                core.setAmount(amount);
                return new Paid(List.of(core), "§d+" + amount + " Quarry Core", null);
            }
            default -> {
                return null;
            }
        }
    }

    private static QuarryType quarryType(String value) {
        try {
            return QuarryType.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return QuarryType.COAL;
        }
    }

    private static int freeSlots(Player player) {
        int free = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType().isAir()) {
                free++;
            }
        }
        return free;
    }

    /** Hands over what a full bag had to leave waiting, once there is room (owner online on their island). */
    private void deliverOwed(Player player, IslandHost host) {
        State state = state(host.id());
        if (state.owed.isEmpty()) {
            return;
        }
        for (String extra : new ArrayList<>(state.owed)) {
            Paid paid = items(player, extra);
            if (paid == null) {
                state.owed.remove(extra);
                dirty = true;
                continue;
            }
            if (freeSlots(player) < paid.items().size()) {
                return;
            }
            for (ItemStack item : paid.items()) {
                hand(player, item);
            }
            if (paid.kit() != null) {
                de.aetherion.guilds.util.AetherionItemsAccess.noteObtained(player, paid.items().get(paid.items().size() - 1));
            }
            state.owed.remove(extra);
            dirty = true;
            if (extra.startsWith("spare:")) {
                spareListener.accept(host);
            }
            if (!IslandUi.toast(player, t(player, "From the broker", "Vom Makler"), paid.line(),
                    t(player, "§8It waited for room in your bag", "§8Es hat auf Platz in deiner Tasche gewartet"))) {
                player.sendMessage(t(player, "§7From the broker: ", "§7Vom Makler: ") + paid.line());
            }
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.7f, 1.1f);
        }
    }

    /** True while the second quarry's parts wait for room in the owner's bag. */
    public boolean kitWaiting(IslandHost host) {
        if (host == null || host.isGuild()) {
            return false;
        }
        for (String extra : state(host.id()).owed) {
            if (extra.startsWith("kit:") || extra.startsWith("spare:")) {
                return true;
            }
        }
        return false;
    }

    /**
     * The isle hand's spare: the second quarry's parts once more (lost, or spent on something else). Same way as
     * the broker's: into the bag, or waiting for room ({@link #kitWaiting}). It counts as used once it reaches the
     * bag ({@link #onSpare}), so a set a rollback dropped while it waited can be asked for again. Returns the reward
     * line, or null when there was nothing to give.
     */
    public String spareKit(Player player, IslandHost host) {
        if (player == null || host == null || host.isGuild()) {
            return null;
        }
        return giveExtra(player, host, "spare:" + trade(host).name());
    }

    private static String t(Player player, String en, String german) {
        return de.aetherion.core.exile.Say.german(player) ? german : en;
    }

    /** Compressed goods in a quarry's kit: what the recipe takes around the core. */
    public static final int QUARRY_KIT_GOODS = 8;

    private BiConsumer<Player, IslandHost> kitListener = (player, host) -> {
    };

    /**
     * Told when a contract paid a quarry's parts, with the island that shipped it (the tour then teaches how a quarry
     * is made). The shipping island, not where the player stands: the Dock screen ships from anywhere.
     */
    public void onKit(BiConsumer<Player, IslandHost> listener) {
        if (listener != null) {
            this.kitListener = listener;
        }
    }

    private java.util.function.Consumer<IslandHost> spareListener = host -> {
    };

    /** Told when the isle hand's spare set reached the owner's bag: only then is his one spare used up. */
    public void onSpare(java.util.function.Consumer<IslandHost> listener) {
        if (listener != null) {
            this.spareListener = listener;
        }
    }

    private java.util.function.Predicate<UUID> handOn = owner -> false;

    /** Whether the isle hand stands on an owner's island (only then does he offer to put a quarry together). */
    public void attachHand(java.util.function.Predicate<UUID> handOn) {
        if (handOn != null) {
            this.handOn = handOn;
        }
    }

    private static void hand(Player player, ItemStack item) {
        if (item == null) {
            return;
        }
        de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(item).values());
    }

    /** The stage-up beat: a big screen card (or title + chat) with what it opened, then the isle hand's line. */
    private void stageBeat(Player player, IslandHost host, int stage) {
        boolean german = de.aetherion.core.exile.Say.german(player);
        String hubName = de.aetherion.guilds.logistics.LogisticsService.hubName(Stages.hubLevel(stage));
        List<String> perks = Stages.perks(stage, german);
        // the Hub only changes its name from stage 2 on ("Your Hub is the Hub now" said nothing at stage 1)
        String footer = Stages.hubLevel(stage) > 1
                ? t(player, "§7Your Hub is the §f" + hubName + " §7now.", "§7Dein Hub heißt jetzt §f" + hubName + "§7.")
                : t(player, "§7Your next order hangs at the Dock.", "§7Dein nächster Auftrag hängt am Dock.");
        String header = t(player, "Island stage ", "Inselstufe ") + Stages.clamp(stage);
        boolean card = IslandUi.big(player, header, stripColor(Stages.name(stage)),
                perks, stageIcons(perks.size()), footer, "§6",
                "§6✦ §e" + Stages.label(stage, german) + " §8· §7" + stripColor(perks.isEmpty() ? "" : perks.get(0)));
        if (!card) {
            // a title is drawn four times as large: the stage's name only, its number below, the perks in the chat
            de.aetherion.core.api.HudStage.place(player, "§6✦ " + Stages.name(stage), "§7" + header);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.1f);
                player.playSound(player.getLocation(), Sound.BLOCK_BELL_USE, 0.9f, 1.2f);
            }
        }, 10L);
        if (!card) {
            player.sendMessage("§6✦ " + Stages.label(stage, german) + "§7" + (Stages.hubLevel(stage) > 1
                    ? t(player, ". Your Hub is the §f" + hubName + " §7now:", ". Dein Hub heißt jetzt §f" + hubName + "§7:")
                    : ":"));
            for (String perk : perks) {
                player.sendMessage(" §8• " + perk);
            }
        }
        PlacedStructure hub = structures.hub(host);
        World world = hosts.world(host);
        if (hub != null && world != null) {
            Location top = new Location(world, hub.centerX(), hub.y() + 3.0, hub.centerZ());
            de.aetherion.core.api.Vfx.puff(top, Particle.TOTEM_OF_UNDYING, 60, Math.max(1.0, 1.0), null);
            de.aetherion.core.api.Vfx.puff(top.clone().add(0, 1.5, 0), Particle.END_ROD, 24, Math.max(0.8, 0.8), null);
        }
        // one page of his bubble per line (three rows at most, in English and in German)
        List<String> lines = switch (stage) {
            case 1 -> List.of(t(player, "There she goes! Your quarry keeps digging while you're away.",
                            "Da fliegt es! Dein Steinbruch gräbt weiter, auch wenn du weg bist."),
                    t(player, "The broker paid in parts: a Quarry Core and eight Compressed goods.",
                            "Der Makler hat in Teilen bezahlt: ein Quarry Core und acht Compressed-Blöcke."),
                    // the parts may still wait for room; he puts the quarry together only where he stands
                    // (IslandGuide), the recipe book is the other way
                    kitWaiting(host)
                            ? t(player, "Your bag is full, so the parts wait. Free two slots and they come to you.",
                            "Deine Tasche ist voll, also warten die Teile. Mach zwei Plätze frei, dann kommen sie zu dir.")
                            : handOn.test(host.id())
                            ? t(player, "I can put your second quarry together. Or build it yourself in your recipe book.",
                            "Deinen zweiten Steinbruch kann ich dir zusammenbauen. Oder bau ihn selbst in deinem Rezeptbuch.")
                            : t(player, "Craft your second quarry in your recipe book.",
                            "Bau deinen zweiten Steinbruch in deinem Rezeptbuch."));
            case 2 -> List.of(t(player, "The Foreman's Hall!", "Die Foreman's Hall!"),
                    t(player, "The Forge presses 128 Compressed into one Compacted. Put it behind a Mill.",
                            "Die Forge presst 128 Compressed zu einem Compacted. Stell sie hinter eine Mühle."),
                    t(player, "And the Sorter: it picks one good off a belt and sends it its own way.",
                            "Und der Sorter: Er nimmt eine Ware vom Band und schickt sie auf ihren eigenen Weg."));
            case 3 -> List.of(t(player, "The Grand Hub.", "Der Grand Hub."),
                    t(player, "Every Mill and Forge runs twice as fast, and your island can grow: Hub, Land.",
                            "Jede Mühle und Forge läuft doppelt so schnell, und deine Insel kann wachsen: Hub, Land."));
            default -> List.of();
        };
        if (stage == 1 && guildLink != null && !guildLink.member(host.id())) {
            List<String> more = new ArrayList<>(lines);
            more.add(t(player, "Guilds take goods like yours too. Anyone with an island may join one: ask around.",
                    "Gilden nehmen auch Waren wie deine. Wer eine Insel hat, darf einer beitreten: Hör dich um."));
            lines = more;
        }
        if (!lines.isEmpty()) {
            say.accept(player, lines);
        }
        stageListener.accept(player, stage);
    }

    private static String stripColor(String text) {
        return text == null ? "" : text.replaceAll("§.", "");
    }

    /** One icon per stage perk row on the big card. */
    private static List<ItemStack> stageIcons(int rows) {
        Material[] pick = {Material.SMITHING_TABLE, Material.COBBLESTONE, Material.CHEST, Material.BEACON};
        List<ItemStack> icons = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            icons.add(new ItemStack(pick[Math.min(i, pick.length - 1)]));
        }
        return icons;
    }

    // ------------------------------------------------------------------------------------------------
    // the broker's prizes: at the Grand Hub every shipped order pays one more thing, common to legendary
    // ------------------------------------------------------------------------------------------------

    public enum Rarity {
        COMMON("§f", "Common", "Gewöhnliche", org.bukkit.Color.fromRGB(230, 230, 230)),
        UNCOMMON("§a", "Uncommon", "Ungewöhnliche", org.bukkit.Color.fromRGB(110, 230, 120)),
        RARE("§9", "Rare", "Seltene", org.bukkit.Color.fromRGB(90, 150, 255)),
        EPIC("§d", "Epic", "Epische", org.bukkit.Color.fromRGB(200, 110, 255)),
        LEGENDARY("§6", "Legendary", "Legendäre", org.bukkit.Color.fromRGB(255, 196, 64));

        private final String color;
        private final String label;
        private final String german;
        private final org.bukkit.Color firework;

        Rarity(String color, String label, String german, org.bukkit.Color firework) {
            this.color = color;
            this.label = label;
            this.german = german;
            this.firework = firework;
        }

        public String color() {
            return color;
        }

        public String label() {
            return label;
        }

        /** The German word in front of "Prämie" ("Seltene Prämie"): the rarity names Items uses, declined. */
        public String german() {
            return german;
        }

        public org.bukkit.Color firework() {
            return firework;
        }
    }

    /**
     * What the broker added to a shipment: items for the bag, Dock Marks, coins or a paint for the airship. Its
     * label is in the language of the player who shipped it ({@link #rollPrize}).
     */
    public record Prize(Rarity rarity, String label, List<ItemStack> items, int marks, long coins, String paint) {
        /** "✦ Rare prize: 2 Quarry Cores" / "✦ Seltene Prämie: 2 Quarry Cores". */
        String line(Player player) {
            return rarity.color() + "✦ " + t(player, rarity.label() + " prize: ", rarity.german() + " Prämie: ") + "§f" + label;
        }
    }

    /** Base odds of a prize (out of 100): common 55, uncommon 28, rare 12, epic 4, legendary 1. */
    private static final int[] ODDS = {55, 28, 12, 4, 1};
    /** Daily, guild and big orders: one step better (no commons). */
    private static final int[] ODDS_LUCKY = {0, 55, 30, 11, 4};

    private java.util.function.Function<String, ItemStack> decorItems = id -> null;

    /** The island decorations the broker gives away (IslandDecor): an item by decoration id, or null. */
    public void attachDecor(java.util.function.Function<String, ItemStack> decorItems) {
        if (decorItems != null) {
            this.decorItems = decorItems;
        }
    }

    /** Odds shown on the board (percent per rarity, common first). */
    public static int[] odds(Contract contract) {
        return lucky(contract) ? ODDS_LUCKY.clone() : ODDS.clone();
    }

    static boolean lucky(Contract contract) {
        return contract != null && (contract.kind() == Kind.DAILY || contract.kind() == Kind.GUILD
                || contract.needs().size() > 1);
    }

    /** True when shipping this contract pays a prize (the island is at the top stage). */
    public boolean paysPrize(IslandHost host) {
        return personalStages(host) && stage(host) >= Stages.MAX;
    }

    /** The prize for this shipment, labelled in the shipping player's language (item and place names stay). */
    private Prize rollPrize(Player player, IslandHost host, Contract contract) {
        int[] odds = lucky(contract) ? ODDS_LUCKY : ODDS;
        int roll = ThreadLocalRandom.current().nextInt(100);
        Rarity rarity = Rarity.COMMON;
        for (int i = 0, sum = 0; i < odds.length; i++) {
            sum += odds[i];
            if (roll < sum) {
                rarity = Rarity.values()[i];
                break;
            }
        }
        State state = state(host.id());
        int pick = ThreadLocalRandom.current().nextInt(4);
        Prize prize = switch (rarity) {
            case COMMON -> switch (pick) {
                case 0 -> {
                    String coins = GuildFormat.compact(Math.max(500L, contract.coins() / 2));
                    yield new Prize(rarity, t(player, "a purse of " + coins + " coins", "ein Beutel mit " + coins + " Coins"),
                            List.of(), 0, Math.max(500L, Math.round(contract.coins() / 2.0 / 50.0) * 50L), null);
                }
                case 1 -> new Prize(rarity, "8 Dock Marks", List.of(), 8, 0L, null);
                case 2 -> goods(rarity, host, 16);
                default -> treats(rarity, 1, 4);
            };
            case UNCOMMON -> switch (pick) {
                case 0 -> items(rarity, t(player, "a Random Booster", "ein Random Booster"), item("random_booster", 1));
                case 1 -> items(rarity, t(player, "a Quarry Core", "ein Quarry Core"), item(QuarryType.CORE_ID, 1));
                case 2 -> spheres(player, rarity, "rare", 2);
                default -> treats(rarity, 2, 2);
            };
            case RARE -> switch (pick) {
                case 0 -> items(rarity, t(player, "2 Random Boosters", "2 Random Booster"), item("random_booster", 1),
                        item("random_booster", 1));
                case 1 -> items(rarity, "2 Quarry Cores", item(QuarryType.CORE_ID, 2));
                case 2 -> spheres(player, rarity, "epic", 1);
                default -> items(rarity, t(player, "the Brass Globe §7(decoration)", "der Brass Globe §7(Deko)"),
                        decorItems.apply("globe"));
            };
            case EPIC -> switch (pick) {
                case 0 -> spheres(player, rarity, "legendary", 1);
                case 1 -> treats(rarity, 3, 1);
                case 2 -> {
                    Prize cores = items(rarity, t(player, "3 Quarry Cores and 20 Dock Marks", "3 Quarry Cores und 20 Dock Marks"),
                            item(QuarryType.CORE_ID, 3));
                    yield cores == null ? null : new Prize(rarity, cores.label(), cores.items(), 20, 0L, null);
                }
                default -> items(rarity, t(player, "the Golden Anchor §7(decoration)", "der Golden Anchor §7(Deko)"),
                        decorItems.apply("golden_anchor"));
            };
            case LEGENDARY -> !state.paints.contains("gilded") && pick < 2
                    ? new Prize(rarity, t(player, "the Gilded paint for your airship", "der Gilded-Anstrich für dein Luftschiff"),
                    List.of(), 0, 0L, "gilded")
                    : items(rarity, t(player, "the Airship Model §7(decoration)", "das Airship Model §7(Deko)"),
                    decorItems.apply("airship_model"));
        };
        if (prize == null) {
            // whatever could not be made here (no Items, no pets): Dock Marks by its weight instead
            int marks = switch (rarity) {
                case COMMON -> 8;
                case UNCOMMON -> 14;
                case RARE -> 24;
                case EPIC -> 40;
                case LEGENDARY -> 80;
            };
            prize = new Prize(rarity, marks + " Dock Marks", List.of(), marks, 0L, null);
        }
        return prize;
    }

    private static ItemStack item(String id, int amount) {
        ItemStack made = de.aetherion.guilds.util.AetherionItemsAccess.create(id);
        if (made == null) {
            return null;
        }
        made.setAmount(Math.max(1, Math.min(made.getMaxStackSize(), amount)));
        return made;
    }

    private static Prize items(Rarity rarity, String label, ItemStack... stacks) {
        List<ItemStack> list = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (stack == null) {
                return null;
            }
            list.add(stack);
        }
        return list.isEmpty() ? null : new Prize(rarity, label, list, 0, 0L, null);
    }

    /** Catch Spheres of a tier; the label in the player's language ("an Epic Catch Sphere", "eine Epic Catch Sphere"). */
    private static Prize spheres(Player player, Rarity rarity, String tier, int amount) {
        de.aetherion.core.api.PetAccess pets = de.aetherion.core.api.AetherServices.pets();
        ItemStack sphere = pets == null ? null : pets.catchSphere(tier);
        if (sphere == null || sphere.getType() == Material.SNOWBALL && !sphere.hasItemMeta()) {
            return null;
        }
        sphere.setAmount(amount);
        String name = tier.substring(0, 1).toUpperCase(Locale.ROOT) + tier.substring(1) + " Catch Sphere";
        String one = t(player, ("AEIOU".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name, "eine " + name);
        return new Prize(rarity, amount == 1 ? one : amount + " " + name + "s", List.of(sphere), 0, 0L, null);
    }

    private static Prize treats(Rarity rarity, int tier, int amount) {
        de.aetherion.core.api.PetAccess pets = de.aetherion.core.api.AetherServices.pets();
        ItemStack treat = pets == null ? null : pets.petExpTreat(tier);
        if (treat == null) {
            return null;
        }
        treat.setAmount(amount);
        String roman = tier == 3 ? "III" : tier == 2 ? "II" : "I";
        return new Prize(rarity, amount + " Pet EXP Treat" + (amount == 1 ? "" : "s") + " " + roman, List.of(treat), 0, 0L,
                null);
    }

    private Prize goods(Rarity rarity, IslandHost host, int amount) {
        List<QuarryType> types = new ArrayList<>();
        for (QuarryMinion minion : hosts.minions(host)) {
            types.add(minion.quarryType());
        }
        QuarryType type = types.isEmpty() ? trade(host) : types.get(ThreadLocalRandom.current().nextInt(types.size()));
        ItemStack stack = Res.of(type, Res.Form.COMPRESSED).stack(amount);
        if (stack == null) {
            return null;
        }
        stack.setAmount(amount);
        return new Prize(rarity, amount + " Compressed " + type.productName(), List.of(stack), 0, 0L, null);
    }

    /** Pays a prize out: into the bag (or at the feet when it is full), onto the Dock Marks, the coins, the paint. */
    private void payPrize(Player player, IslandHost host, Prize prize) {
        State state = state(host.id());
        for (ItemStack stack : prize.items()) {
            hand(player, stack);
        }
        if (prize.marks() > 0) {
            state.marks += prize.marks();
        }
        if (prize.coins() > 0L) {
            hosts.refund(player, host, prize.coins());
        }
        if (prize.paint() != null) {
            state.paints.add(prize.paint());
        }
        state.prizes++;
        dirty = true;
        if (prize.rarity().ordinal() >= Rarity.RARE.ordinal()) {
            player.sendMessage(prize.line(player) + (prize.paint() != null
                    ? t(player, " §8(pick it in the Dock Marks shop)", " §8(wähl ihn im Dock-Marks-Shop aus)") : ""));
            player.playSound(player.getLocation(), prize.rarity() == Rarity.LEGENDARY ? Sound.UI_TOAST_CHALLENGE_COMPLETE
                    : Sound.ENTITY_PLAYER_LEVELUP, 0.8f, prize.rarity() == Rarity.EPIC ? 1.3f : 1.0f);
        }
    }

    public int prizes(IslandHost host) {
        return host == null || host.isGuild() ? 0 : state(host.id()).prizes;
    }

    /** Staff test rig: Dock Marks on an island (returns the new total). */
    public int addMarks(IslandHost host, int amount) {
        if (!personalStages(host)) {
            return 0;
        }
        State state = state(host.id());
        state.marks = Math.max(0, state.marks + amount);
        dirty = true;
        return state.marks;
    }

    /** Staff test rig: the first open order of the player's island is filled as if belted in, then shipped. */
    public String puppetShip(Player player) {
        IslandHost host = IslandHost.personal(player.getUniqueId());
        if (personal.byOwner(player.getUniqueId()) == null) {
            return "no island";
        }
        if (dock(host) == null) {
            return "no dock";
        }
        List<Contract> open = contracts(host);
        if (open.isEmpty()) {
            return "no contract";
        }
        Contract contract = open.get(0);
        for (Need need : contract.needs()) {
            contract.loaded.put(need.res(), need.amount());
        }
        dirty = true;
        boolean shipped = ship(player, host, contract);
        return "ship " + contract.title() + " (" + contract.kind() + ") -> " + shipped + ", stage " + stage(host)
                + ", marks " + marks(host) + ", prizes " + prizes(host);
    }

    // ------------------------------------------------------------------------------------------------
    // Dock Marks shop (cosmetic only)
    // ------------------------------------------------------------------------------------------------

    /** Airship paints: id, wool, label. White is free; the gilded one is only ever a prize from the broker. */
    public static final List<String[]> PAINTS = List.of(
            new String[]{"white", "WHITE_WOOL", "Canvas White"},
            new String[]{"crimson", "RED_WOOL", "Harbour Crimson"},
            new String[]{"azure", "LIGHT_BLUE_WOOL", "Sky Azure"},
            new String[]{"emerald", "LIME_WOOL", "Emerald"},
            new String[]{"gold", "YELLOW_WOOL", "Broker's Gold"},
            new String[]{"night", "BLACK_WOOL", "Night Sail"},
            new String[]{"gilded", "GOLD_BLOCK", "Gilded"});

    public static final int PAINT_PRICE = 8;

    /** A paint the shop sells (the gilded one is won, never bought). */
    public static boolean paintForSale(String id) {
        return !"gilded".equals(id);
    }

    /** The colour of a paint, for its fireworks. */
    public static org.bukkit.Color paintColor(String id) {
        return switch (id == null ? "white" : id) {
            case "crimson" -> org.bukkit.Color.fromRGB(196, 48, 56);
            case "azure" -> org.bukkit.Color.fromRGB(96, 176, 236);
            case "emerald" -> org.bukkit.Color.fromRGB(70, 190, 110);
            case "gold", "gilded" -> org.bukkit.Color.fromRGB(246, 200, 80);
            case "night" -> org.bukkit.Color.fromRGB(70, 80, 160);
            default -> org.bukkit.Color.fromRGB(240, 236, 224);
        };
    }

    /** Takes Dock Marks for a purchase (false, with a line, when there are too few). */
    public boolean spendMarks(Player player, IslandHost host, int price) {
        if (!personalStages(host)) {
            return false;
        }
        State state = state(host.id());
        if (state.marks < price) {
            player.sendMessage("§cNeeds " + price + " Dock Marks (you have " + state.marks + ").");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.9f);
            return false;
        }
        state.marks -= price;
        dirty = true;
        return true;
    }

    public static final int ROCKETS_PRICE = 5;

    /** Real fireworks for the Dock Marks shop: four designs, two rockets of each (star bursts, colours, sparkle). */
    public static List<ItemStack> celebrationRockets() {
        org.bukkit.Color[] palette = {org.bukkit.Color.fromRGB(255, 214, 90), org.bukkit.Color.fromRGB(124, 232, 160),
                org.bukkit.Color.fromRGB(120, 200, 255), org.bukkit.Color.fromRGB(255, 150, 210),
                org.bukkit.Color.fromRGB(255, 110, 80), org.bukkit.Color.fromRGB(200, 130, 255), org.bukkit.Color.WHITE};
        org.bukkit.FireworkEffect.Type[] shapes = {org.bukkit.FireworkEffect.Type.BALL_LARGE, org.bukkit.FireworkEffect.Type.STAR,
                org.bukkit.FireworkEffect.Type.BURST, org.bukkit.FireworkEffect.Type.BALL};
        String[] names = {"Harbour Bloom", "Broker's Star", "Gull Burst", "Lantern Ball"};
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<ItemStack> out = new ArrayList<>();
        for (int k = 0; k < shapes.length; k++) {
            ItemStack rockets = new ItemStack(Material.FIREWORK_ROCKET, 2);
            org.bukkit.inventory.meta.FireworkMeta meta = (org.bukkit.inventory.meta.FireworkMeta) rockets.getItemMeta();
            if (meta == null) {
                continue;
            }
            meta.addEffect(org.bukkit.FireworkEffect.builder().with(shapes[k])
                    .withColor(palette[rng.nextInt(palette.length)], palette[rng.nextInt(palette.length)])
                    .withFade(palette[rng.nextInt(palette.length)]).trail(true).flicker(k % 2 == 1).build());
            meta.setPower(1 + k % 2);
            meta.setDisplayName("§6✦ " + names[k]);
            meta.setLore(List.of("§7A real firework from the harbour.", "§8Right-click the ground to launch it."));
            rockets.setItemMeta(meta);
            out.add(rockets);
        }
        return out;
    }

    /** Buys the shop's fireworks: eight real rockets in four designs. */
    public boolean buyRockets(Player player, IslandHost host) {
        if (!spendMarks(player, host, ROCKETS_PRICE)) {
            return false;
        }
        for (ItemStack stack : celebrationRockets()) {
            hand(player, stack);
        }
        player.playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.6f, 1.4f);
        player.sendMessage("§a+8 Celebration Rockets §8(" + ROCKETS_PRICE + " Dock Marks)");
        return true;
    }

    public String paint(IslandHost host) {
        return personalStages(host) ? state(host.id()).paint : "white";
    }

    public boolean ownsPaint(IslandHost host, String id) {
        return personalStages(host) && state(host.id()).paints.contains(id);
    }

    /** Buys (if needed) and picks an airship paint. */
    public boolean paint(Player player, IslandHost host, String id) {
        if (!personalStages(host)) {
            return false;
        }
        State state = state(host.id());
        if (!state.paints.contains(id) && !paintForSale(id)) {
            player.sendMessage("§7Only the broker gives this paint away: Grand Hub orders, legendary prize.");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.9f);
            return false;
        }
        if (!state.paints.contains(id)) {
            if (state.marks < PAINT_PRICE) {
                player.sendMessage("§cNeeds " + PAINT_PRICE + " Dock Marks (you have " + state.marks + ").");
                return false;
            }
            state.marks -= PAINT_PRICE;
            state.paints.add(id);
        }
        state.paint = id;
        dirty = true;
        player.playSound(player.getLocation(), Sound.ITEM_DYE_USE, 1f, 1f);
        return true;
    }

    // ------------------------------------------------------------------------------------------------
    // tick: quarry speed (no ramp, the beacon bonus), the ship comes on its own, "while you were away"
    // ------------------------------------------------------------------------------------------------

    /** Every second. */
    public void tick() {
        clock++;
        if (clock % 5 == 0) {
            for (PersonalIsland island : personal.all()) {
                int boost = boostFor(state(island.ownerId()).stage);
                int bonus = guildLink != null && guildLink.beacon(island.ownerId()) ? BEACON_BONUS : 0;
                for (QuarryMinion minion : island.minions()) {
                    if (minion.boost() != boost) {
                        minion.setBoost(boost);
                    }
                    if (minion.bonusPct() != bonus) {
                        minion.setBonusPct(bonus);
                    }
                }
            }
        }
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            IslandHost host = hosts.at(player.getLocation());
            if (host == null || host.isGuild() || !host.id().equals(player.getUniqueId())) {
                continue;
            }
            Long joined = joinedAt.get(player.getUniqueId());
            if (joined != null && now - joined > 10_000L) {
                joinedAt.remove(player.getUniqueId());
                welcomeBack(player, host);
            }
            if (clock % 5 == 2) {
                deliverOwed(player, host);
            }
            if (clock % 3 == 0 && !flying.contains(host.id())) {
                for (Contract contract : contracts(host)) {
                    if (contract.full() && dock(host) != null) {
                        ship(player, host, contract);
                        break;
                    }
                }
            }
        }
        if (clock % 60 == 0) {
            saveIfDirty();
        }
    }

    private void welcomeBack(Player player, IslandHost host) {
        State state = state(host.id());
        if (state.away < 0L) {
            return;
        }
        long before = state.away;
        state.away = -1L;
        dirty = true;
        if (state.stage < 1) {
            return;
        }
        long gained = storedRaw(host) - before;
        if (gained > 0L) {
            player.sendMessage("§7While you were away: §a+" + GuildFormat.compact(gained) + " §7goods reached your storage.");
            player.playSound(player.getLocation(), Sound.BLOCK_BARREL_OPEN, 0.6f, 1.2f);
        }
    }

    /** Everything in the island's storage, raw-equivalent. */
    private long storedRaw(IslandHost host) {
        long total = 0L;
        for (PlacedStructure structure : structures.of(host)) {
            if (structure.type().role() == StructureType.Role.SINK) {
                total += PlacedStructure.total(structure.store());
            }
        }
        return total;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        joinedAt.put(event.getPlayer().getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        joinedAt.remove(id);
        if (personal.byOwner(id) == null) {
            return;
        }
        state(id).away = storedRaw(IslandHost.personal(id));
        dirty = true;
    }

    // ------------------------------------------------------------------------------------------------
    // the airship: a modelled ship (an envelope in the island's paint, the gondola under it, a spinning propeller)
    // sweeps in over the Dock, lets a rope down, hauls the crates up and leaves with a small firework
    // ------------------------------------------------------------------------------------------------

    private final class Airship {
        /** Model scale: the envelope is 48 px long in the model (3 blocks), about 7 blocks in the sky. */
        private static final float S = 2.4f;
        /** The gondola's keel under the displays' origin (model y -13.6 against the centre 8). */
        private static final double KEEL = (8.0 + 13.6) / 16.0 * S;
        /** Where the propeller turns, in blocks from the model centre (model -11.4, -9, 8). */
        private static final Vector3f PROPELLER = new Vector3f((-11.4f - 8f) / 16f, (-9f - 8f) / 16f, 0f);
        private static final int ARRIVE = 80;
        private static final int ROPE_DOWN = 92;
        private static final int LIFTED = 128;
        private static final int LEAVE = 140;
        private static final int GONE = 236;

        private final World world;
        private final Location quay;
        private final Location hover;
        private final Location from;
        private final Location to;
        private final String paint;
        private final Rarity prize;
        private final Runnable done;
        private org.bukkit.entity.ItemDisplay envelope;
        private org.bukkit.entity.ItemDisplay gondola;
        private org.bukkit.entity.ItemDisplay propeller;
        private BlockDisplay rope;
        private final List<BlockDisplay> crates = new ArrayList<>();
        private int tick;
        private float spin;
        private float heading;

        Airship(Player player, IslandHost host, PlacedStructure dock, String paintId, Rarity prize, Runnable done) {
            this.world = hosts.world(host);
            // the compact Dock's deck stands a block up: the crates go up from the planks
            this.quay = new Location(world, dock.centerX(),
                    dock.y() + (de.aetherion.guilds.structure.Props.compact(dock.templateId()) ? 2.0 : 1.0), dock.centerZ());
            // the keel 6.5 blocks over the deck: clear of the mooring mast and its pennant (up to deck +4.9) and of
            // the Dock's status tag (from deck +5.45, about 0.7 tall), so the gondola never dips into the Dock
            this.hover = quay.clone().add(0, 6.5 + KEEL, 0);
            this.from = hover.clone().add(-44, 18, -12);
            this.to = hover.clone().add(46, 26, 14);
            this.paint = paintId;
            this.prize = prize;
            this.done = done;
            Vector3f in = new Vector3f((float) (hover.getX() - from.getX()), 0f, (float) (hover.getZ() - from.getZ()));
            this.heading = (float) Math.atan2(-in.z, in.x);
        }

        void start() {
            if (world == null) {
                done.run();
                return;
            }
            envelope = display(IsleModels.envelope(paint));
            gondola = display(IsleModels.GONDOLA);
            propeller = display(IsleModels.PROPELLER);
            place(from, 0f, 0.0);
            new org.bukkit.scheduler.BukkitRunnable() {
                @Override
                public void run() {
                    if (step()) {
                        cancel();
                    }
                }
            }.runTaskTimer(plugin, 1L, 2L);
        }

        private org.bukkit.entity.ItemDisplay display(int code) {
            org.bukkit.entity.ItemDisplay display = world.spawn(from, org.bukkit.entity.ItemDisplay.class, d -> {
                d.setItemStack(IsleModels.item(code));
                d.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.NONE);
                d.setPersistent(false);
                d.setViewRange(2.0f);
                d.setTeleportDuration(2);
                d.setInterpolationDuration(2);
                d.setShadowRadius(0f);
                d.addScoreboardTag(AIRSHIP_TAG);
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.01f, 0.01f, 0.01f),
                        IsleModels.flip()));
            });
            airshipParts.add(display);
            return display;
        }

        /** Moves the ship to {@code at} and turns it: nose up by {@code pitch}, swaying by {@code bob} blocks. */
        private void place(Location at, float pitch, double bob) {
            Location spot = at.clone().add(0, bob, 0);
            for (org.bukkit.entity.ItemDisplay d : new org.bukkit.entity.ItemDisplay[]{envelope, gondola, propeller}) {
                if (d != null && d.isValid()) {
                    d.teleport(spot);
                }
            }
            float roll = (float) (0.035 * Math.sin(tick * 0.09));
            Quaternionf ship = new Quaternionf().rotateY(heading).rotateZ(pitch).rotateX(roll);
            float grow = (float) Math.min(1.0, Math.min(tick / 16.0, Math.max(0.0, (GONE - tick) / 16.0)));
            float s = Math.max(0.01f, S * grow);
            pose(envelope, new Vector3f(), ship, s);
            pose(gondola, new Vector3f(), ship, s);
            spin += 0.9f;
            Vector3f hub = new Vector3f(PROPELLER).mul(s).rotate(ship);
            pose(propeller, hub, new Quaternionf(ship).rotateX(spin), s);
        }

        private void pose(org.bukkit.entity.ItemDisplay d, Vector3f translation, Quaternionf rotation, float s) {
            if (d == null || !d.isValid()) {
                return;
            }
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(2);
            d.setTransformation(new Transformation(translation, rotation, new Vector3f(s, s, s), IsleModels.flip()));
        }

        /** One step (every 2 ticks). True when the flight is over. */
        private boolean step() {
            tick += 2;
            if (tick <= ARRIVE) {
                // a sweeping arc in: eased, with a little swing to the side, the nose a touch down
                double u = ease(tick / (double) ARRIVE, true);
                Location at = arc(from, hover, u, 7.0);
                Location ahead = arc(from, hover, Math.min(1.0, u + 0.02), 7.0);
                turnTo(ahead.toVector().subtract(at.toVector()), 0.35f);
                place(at, -0.06f * (float) (1.0 - u), 0.0);
                if (tick % 10 == 0) {
                    puff(at);
                }
                if (tick == ARRIVE) {
                    world.playSound(hover, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 1f, 1.3f);
                    world.playSound(hover, Sound.ENTITY_ITEM_FRAME_ADD_ITEM, SoundCategory.BLOCKS, 0.8f, 0.8f);
                    lowerCrates();
                }
                return false;
            }
            if (tick <= LEAVE) {
                double bob = 0.14 * Math.sin((tick - ARRIVE) * 0.11);
                // while it waits it slowly turns its nose to where it will leave
                Vector3f out = new Vector3f((float) (to.getX() - hover.getX()), 0f, (float) (to.getZ() - hover.getZ()));
                turnTo(new org.bukkit.util.Vector(out.x, 0, out.z), 0.04f);
                place(hover, 0f, bob);
                double keel = hover.getY() + bob - KEEL;
                if (tick <= ROPE_DOWN) {
                    // the rope comes down to the crates
                    double t = (tick - ARRIVE) / (double) (ROPE_DOWN - ARRIVE);
                    rope(keel, keel - (keel - (quay.getY() + 0.5)) * t);
                    if (tick == ARRIVE + 2) {
                        world.playSound(quay, Sound.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 0.8f, 0.8f);
                    }
                } else if (tick <= LIFTED) {
                    // the crates rise on it into the gondola
                    double t = Math.min(1.0, (tick - ROPE_DOWN) / (double) (LIFTED - 6 - ROPE_DOWN));
                    double top = quay.getY() + 0.5 + (keel - quay.getY() - 0.6) * t;
                    for (int i = 0; i < crates.size(); i++) {
                        BlockDisplay crate = crates.get(i);
                        if (crate.isValid()) {
                            crate.teleport(new Location(world, quay.getX() - 0.3 + i * 0.3, top - 0.5 - i * 0.5, quay.getZ()));
                        }
                    }
                    rope(keel, top);
                    if (tick == ROPE_DOWN + 8 || tick == ROPE_DOWN + 24) {
                        world.playSound(quay, Sound.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 0.8f, 0.8f);
                    }
                    if (tick == LIFTED) {
                        world.playSound(hover, Sound.BLOCK_BARREL_CLOSE, SoundCategory.BLOCKS, 0.9f, 0.9f);
                        for (BlockDisplay crate : crates) {
                            crate.remove();
                        }
                        crates.clear();
                        if (rope != null) {
                            rope.remove();
                            rope = null;
                        }
                    }
                }
                return false;
            }
            if (tick <= GONE) {
                double u = ease((tick - LEAVE) / (double) (GONE - LEAVE), false);
                Location at = arc(hover, to, u, -6.0);
                Location ahead = arc(hover, to, Math.min(1.0, u + 0.02), -6.0);
                turnTo(ahead.toVector().subtract(at.toVector()), 0.3f);
                place(at, 0.09f * (float) Math.min(1.0, u * 4.0), 0.0);
                if (tick % 8 == 0) {
                    puff(at);
                }
                if (tick == LEAVE + 2) {
                    world.playSound(hover, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.BLOCKS, 0.7f, 0.8f);
                }
                if (tick == LEAVE + 10) {
                    // the small firework: a burst in the ship's paint over its stern
                    IslandFireworks.burst(at.clone().add(-2.5 * Math.cos(heading), 3.2, 2.5 * Math.sin(heading)),
                            org.bukkit.FireworkEffect.Type.BALL, paintColor(paint), org.bukkit.Color.WHITE);
                }
                if (tick == LEAVE + 22 && prize != null && prize.ordinal() >= Rarity.RARE.ordinal()) {
                    // a prize worth seeing: a second burst in its colour
                    IslandFireworks.burst(at.clone().add(0, 4.0, 0), prize == Rarity.LEGENDARY
                                    ? org.bukkit.FireworkEffect.Type.BALL_LARGE : org.bukkit.FireworkEffect.Type.STAR,
                            prize.firework(), org.bukkit.Color.WHITE);
                }
                return false;
            }
            for (org.bukkit.entity.ItemDisplay d : new org.bukkit.entity.ItemDisplay[]{envelope, gondola, propeller}) {
                if (d != null) {
                    d.remove();
                    airshipParts.remove(d);
                }
            }
            if (rope != null) {
                rope.remove();
            }
            done.run();
            return true;
        }

        /** Turns the nose a share of the way to {@code direction} (flat). */
        private void turnTo(org.bukkit.util.Vector direction, float share) {
            if (direction.getX() * direction.getX() + direction.getZ() * direction.getZ() < 1.0e-6) {
                return;
            }
            float want = (float) Math.atan2(-direction.getZ(), direction.getX());
            float delta = (float) Math.atan2(Math.sin(want - heading), Math.cos(want - heading));
            heading += delta * Math.max(0f, Math.min(1f, share));
        }

        /** A point between {@code a} and {@code b} that bows {@code side} blocks off the straight line. */
        private Location arc(Location a, Location b, double u, double side) {
            double dx = b.getX() - a.getX();
            double dz = b.getZ() - a.getZ();
            double len = Math.max(1.0e-6, Math.sqrt(dx * dx + dz * dz));
            double bow = Math.sin(Math.PI * u) * side;
            return new Location(world, a.getX() + dx * u + (-dz / len) * bow, a.getY() + (b.getY() - a.getY()) * u,
                    a.getZ() + dz * u + (dx / len) * bow);
        }

        /** The rope from the keel down to {@code bottom}. */
        private void rope(double keel, double bottom) {
            float length = (float) Math.max(0.05, keel - bottom);
            Location at = new Location(world, quay.getX(), keel, quay.getZ());
            if (rope == null || !rope.isValid()) {
                rope = world.spawn(at, BlockDisplay.class, d -> {
                    d.setBlock(Bukkit.createBlockData("minecraft:chain[axis=y]"));
                    d.setPersistent(false);
                    d.setTeleportDuration(2);
                    d.addScoreboardTag(AIRSHIP_TAG);
                });
                airshipParts.add(rope);
            }
            rope.teleport(at);
            rope.setInterpolationDelay(0);
            rope.setInterpolationDuration(2);
            rope.setTransformation(new Transformation(new Vector3f(-0.5f, -length, -0.5f), new Quaternionf(),
                    new Vector3f(1f, length, 1f), new Quaternionf()));
        }

        private void lowerCrates() {
            Material[] looks = {Material.BARREL, Material.SPRUCE_PLANKS, Material.STRIPPED_OAK_WOOD};
            for (int i = 0; i < 3; i++) {
                Material look = looks[i];
                BlockDisplay crate = world.spawn(quay.clone().add(-0.3 + i * 0.3, -i * 0.5, 0), BlockDisplay.class, d -> {
                    d.setBlock(look.createBlockData());
                    d.setTransformation(new Transformation(new Vector3f(-0.25f, 0f, -0.25f), new Quaternionf(),
                            new Vector3f(0.5f, 0.5f, 0.5f), new Quaternionf()));
                    d.setPersistent(false);
                    d.setTeleportDuration(2);
                    d.addScoreboardTag(AIRSHIP_TAG);
                });
                crates.add(crate);
                airshipParts.add(crate);
            }
        }

        private void puff(Location at) {
            de.aetherion.core.api.Vfx.puff(at.clone().add(-3.2 * Math.cos(heading), -1.2, 3.2 * Math.sin(heading)),
                    Particle.CLOUD, 3, 0.25, null);
        }

        private static double ease(double t, boolean out) {
            t = Math.max(0.0, Math.min(1.0, t));
            return out ? 1 - Math.pow(1 - t, 3) : t * t * t;
        }
    }

    /** Shutdown: no airship stays behind. */
    public void clearAirships() {
        for (Entity entity : airshipParts) {
            entity.remove();
        }
        airshipParts.clear();
        flying.clear();
    }

    // ------------------------------------------------------------------------------------------------
    // saving (into the island's own file, section "dock")
    // ------------------------------------------------------------------------------------------------

    private State state(UUID owner) {
        return states.computeIfAbsent(owner, id -> {
            State fresh = new State();
            IslandHost host = IslandHost.personal(id);
            // an island that already runs (no wipe): its stage from what stands, never lower than the Hub tier
            PlacedStructure hub = structures.hub(host);
            if (hub != null && hub.level() >= 2) {
                fresh.stage = Stages.clamp(hub.level());
            } else if (structures.count(host, StructureType.MILL) > 0 && structures.count(host, StructureType.DOCK) > 0) {
                fresh.stage = 1;
            }
            dirty = true;
            return fresh;
        });
    }

    private void load() {
        for (String key : files.keys()) {
            IslandHost host = IslandHost.parse(key);
            if (host == null || host.isGuild()) {
                continue;
            }
            YamlConfiguration doc = files.doc(key);
            ConfigurationSection section = doc.getConfigurationSection("dock");
            if (section == null) {
                continue;
            }
            State state = new State();
            state.stage = Stages.clamp(section.getInt("stage", 0));
            state.marks = Math.max(0, section.getInt("marks", 0));
            state.pressed = Math.max(0, section.getInt("pressed", 0));
            state.shipped = Math.max(0, section.getInt("shipped", 0));
            state.prizes = Math.max(0, section.getInt("prizes", 0));
            state.surplus = Math.max(0L, section.getLong("surplus", 0L));
            state.paint = section.getString("paint", "white");
            state.paints.addAll(section.getStringList("paints"));
            state.away = section.getLong("away", -1L);
            state.dailyDay = section.getLong("daily-day", 0L);
            state.dailyDone = section.getBoolean("daily-done", false);
            state.nextRegularAt = section.getLong("next-regular", 0L);
            state.owed.addAll(section.getStringList("owed"));
            state.phase = phaseContract(host, state.stage);
            if (state.phase != null) {
                readLoaded(section.getStringList("phase-loaded"), state.phase);
            }
            state.daily = readContract(section.getConfigurationSection("daily"), Kind.DAILY);
            state.guild = readContract(section.getConfigurationSection("guild"), Kind.GUILD);
            state.nextGuildAt = section.getLong("next-guild", 0L);
            ConfigurationSection regular = section.getConfigurationSection("regular");
            if (regular != null) {
                for (String id : regular.getKeys(false)) {
                    Contract contract = readContract(regular.getConfigurationSection(id), Kind.REGULAR);
                    if (contract != null && state.regular.size() < 2) {
                        state.regular.add(contract);
                    }
                }
            }
            states.put(host.id(), state);
        }
    }

    private static Contract readContract(ConfigurationSection section, Kind kind) {
        if (section == null) {
            return null;
        }
        List<Need> needs = new ArrayList<>();
        for (String line : section.getStringList("needs")) {
            int eq = line.lastIndexOf('=');
            Res res = eq < 0 ? null : Res.parse(line.substring(0, eq));
            if (res == null) {
                continue;
            }
            try {
                needs.add(new Need(res, Math.max(1L, Long.parseLong(line.substring(eq + 1).trim()))));
            } catch (NumberFormatException ignored) {
            }
        }
        if (needs.isEmpty()) {
            return null;
        }
        Contract contract = new Contract(kind, section.getString("title", "Order"), section.getString("client", "Mainland Traders"),
                needs, section.getLong("coins", 0L), section.getInt("marks", 1), section.getString("extra"));
        readLoaded(section.getStringList("loaded"), contract);
        return contract;
    }

    private static void readLoaded(List<String> lines, Contract contract) {
        for (String line : lines) {
            int eq = line.lastIndexOf('=');
            Res res = eq < 0 ? null : Res.parse(line.substring(0, eq));
            if (res == null) {
                continue;
            }
            try {
                long amount = Long.parseLong(line.substring(eq + 1).trim());
                if (amount > 0L) {
                    contract.loaded.put(res, amount);
                }
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private static List<String> lines(Map<Res, Long> map) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<Res, Long> entry : map.entrySet()) {
            if (entry.getValue() > 0L) {
                out.add(entry.getKey().key() + "=" + entry.getValue());
            }
        }
        return out;
    }

    private static void writeContract(ConfigurationSection section, Contract contract) {
        section.set("title", contract.title);
        section.set("client", contract.client);
        List<String> needs = new ArrayList<>();
        for (Need need : contract.needs) {
            needs.add(need.res().key() + "=" + need.amount());
        }
        section.set("needs", needs);
        section.set("coins", contract.coins);
        section.set("marks", contract.marks);
        section.set("extra", contract.extra);
        section.set("loaded", lines(contract.loaded));
    }

    public void forget(UUID owner) {
        states.remove(owner);
        flying.remove(owner);
    }

    public void saveIfDirty() {
        if (!dirty) {
            return;
        }
        for (Map.Entry<UUID, State> entry : states.entrySet()) {
            String key = IslandHost.personal(entry.getKey()).key();
            if (personal.byOwner(entry.getKey()) == null) {
                continue;
            }
            State state = entry.getValue();
            ConfigurationSection section = files.replace(key, "dock");
            section.set("stage", state.stage);
            section.set("marks", state.marks);
            section.set("pressed", state.pressed);
            section.set("shipped", state.shipped);
            section.set("prizes", state.prizes);
            section.set("surplus", state.surplus);
            section.set("paint", state.paint);
            section.set("paints", new ArrayList<>(state.paints));
            section.set("away", state.away);
            section.set("daily-day", state.dailyDay);
            section.set("daily-done", state.dailyDone);
            section.set("next-regular", state.nextRegularAt);
            section.set("owed", state.owed.isEmpty() ? null : new ArrayList<>(state.owed));
            if (state.phase != null) {
                section.set("phase-loaded", lines(state.phase.loaded));
            }
            if (state.daily != null) {
                writeContract(section.createSection("daily"), state.daily);
            }
            if (state.guild != null) {
                writeContract(section.createSection("guild"), state.guild);
            }
            section.set("next-guild", state.nextGuildAt);
            ConfigurationSection regular = section.createSection("regular");
            for (int i = 0; i < state.regular.size(); i++) {
                writeContract(regular.createSection("r" + i), state.regular.get(i));
            }
        }
        files.flush();
        dirty = false;
    }
}
