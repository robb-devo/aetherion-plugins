package de.aetherion.guilds.menu;

import de.aetherion.core.exile.Say;
import de.aetherion.guilds.island.DockService;
import de.aetherion.guilds.island.FactoryGoals;
import de.aetherion.guilds.island.HostService;
import de.aetherion.guilds.island.IslandGuide;
import de.aetherion.guilds.island.IslandHost;
import de.aetherion.guilds.logistics.LogisticsService;
import de.aetherion.guilds.structure.PlacedStructure;
import de.aetherion.guilds.structure.PlacementService;
import de.aetherion.guilds.structure.PlacementService.Part;
import de.aetherion.guilds.structure.StructureService;
import de.aetherion.guilds.structure.StructureType;

import org.bukkit.entity.Player;

/**
 * The one click the island wants now, for every island screen (2026-11-30, tester feedback: "when the tour wants you
 * to pick something, highlight it like the Journal does"). Same source as the island bar (IslandBar.goal): Corin's
 * objective while his tour runs, else the next factory goal. Each screen turns it into at most one called slot
 * (MenuKit.call): the tile itself, or the tile that leads there.
 */
public final class MenuCall {

    /** What the click does; each screen knows which of its tiles does that, or leads there. */
    public enum Kind { NONE, TALK, UNLOCK, BUILD, SHIP, LAND, UPGRADE, TIER }

    /**
     * One wanted click. {@code type}: the building it is about; {@code part}: what the Build Tool should hold;
     * {@code why}: the bar's line, in the viewer's language.
     */
    public record Want(Kind kind, StructureType type, Part part, String why) {
        /** Nothing to click: every screen keeps its own glints. */
        public static final Want NONE = new Want(Kind.NONE, null, null, null);
    }

    private final HostService hosts;
    private final StructureService structures;
    private final LogisticsService logistics;
    private final PlacementService placement;
    private final FactoryGoals goals;
    private final DockService dock;
    private final IslandGuide guide;

    public MenuCall(HostService hosts, StructureService structures, LogisticsService logistics,
                    PlacementService placement, FactoryGoals goals, DockService dock, IslandGuide guide) {
        this.hosts = hosts;
        this.structures = structures;
        this.logistics = logistics;
        this.placement = placement;
        this.goals = goals;
        this.dock = dock;
        this.guide = guide;
    }

    /** The one click {@code host} wants from {@code player} now (NONE: nothing a single tile could do). */
    public Want want(Player player, IslandHost host) {
        if (player == null || host == null || !hosts.exists(host)) {
            return Want.NONE;
        }
        // the tour is the owner's; a friend at the lectern sees the island's goals
        if (!host.isGuild() && guide != null && host.id().equals(player.getUniqueId())) {
            String objective = guide.objective(host.id(), player); // the bar's line, in the bar's language
            if (objective != null) {
                return tour(player, host, guide.step(host.id()), objective);
            }
        }
        FactoryGoals.Goal next = goals == null ? null : goals.next(host);
        return next == null ? Want.NONE
                : goal(player, host, next.id(), Say.t(player, "Next goal: ", "Nächstes Ziel: ") + next.title());
    }

    /**
     * What a "Build Tool" tile hands over (null: the tool picks, as before): the wanted part, but the Belt during a
     * {@link #toolLesson}. IslandGuide.retool does the same.
     */
    public Part handOver(Player player, IslandHost host) {
        if (toolLesson(player, host)) {
            return Part.BELT;
        }
        Want want = want(player, host);
        return want.kind() == Kind.BUILD ? want.part() : null;
    }

    /**
     * True while Corin waits for this owner to switch the Build Tool themselves (Shift + scroll, or the picker's
     * ringed tile): to the Storage Hut in his lesson, even before he explained it, and to the Mill for an owner who
     * never switched by hand. Whatever hands the tool over then gives the Belt, so the switch stays theirs.
     */
    public boolean toolLesson(Player player, IslandHost host) {
        return guide != null && player != null && host != null && host.id().equals(player.getUniqueId())
                && guide.toolLesson(host.id());
    }

    /** The building a grow goal means: the most grown one of {@code type} that can still grow. */
    public PlacedStructure growTarget(IslandHost host, StructureType type) {
        PlacedStructure best = null;
        for (PlacedStructure structure : structures.of(host)) {
            if (structure.type() != type || structure.building() || structures.nextTier(structure) == null) {
                continue;
            }
            if (best == null || structure.level() > best.level()) {
                best = structure;
            }
        }
        return best;
    }

    /** A tour step's click: what the bar says, so TALK while Corin still has the step to explain. */
    private Want tour(Player player, IslandHost host, IslandGuide.Step step, String why) {
        // the lectern has always glowed the Dock unlock from the step's first moment (IslandGuide.tourUnlock)
        if (step == IslandGuide.Step.DOCK && !structures.unlocked(host, StructureType.DOCK)) {
            // before his talk the bar says "Talk to Corin": the lectern names the unlock itself
            return new Want(Kind.UNLOCK, StructureType.DOCK, Part.DOCK, guide.waitsForTalk(host.id())
                    ? Say.t(player, "Unlock the Dock at the Hub lectern", "Schalte das Dock am Lesepult des Hubs frei")
                    : why);
        }
        if (guide.waitsForTalk(host.id())) {
            return talk(why); // the bar says "Talk to Corin": so does every screen
        }
        return switch (step) {
            case HUB -> structures.hasWorkshop(host) ? Want.NONE : build(Part.HUB, why);
            case HUT -> build(Part.STORAGE_HUT, why);
            case QUARRY -> placement.quarriesIn(player) > 0 ? build(Part.QUARRY, why) : talk(why); // he keeps a spare
            case BELT, FEED, OUTPUT -> build(Part.BELT, why);
            case MILL -> build(Part.MILL, why);
            // a Splitter beside the line: the objective says pick it up first
            case SPLIT -> build(structures.count(host, StructureType.SPLITTER) > 0 ? Part.DISMANTLE : Part.SPLITTER, why);
            case DOCK -> structures.count(host, StructureType.DOCK) == 0 ? build(Part.DOCK, why) : Want.NONE;
            case SHIP -> ship(host, why);
            case CRAFT -> placement.quarriesIn(player) > 0 ? build(Part.QUARRY, why)
                    : dock != null && dock.kitWaiting(host) ? Want.NONE : talk(why);
            case LAND -> new Want(Kind.LAND, null, null, why);
            default -> Want.NONE;
        };
    }

    /** A factory goal's click, by its id (FactoryGoals). */
    private Want goal(Player player, IslandHost host, String id, String why) {
        return switch (id) {
            case "hub" -> structures.hasWorkshop(host) ? Want.NONE : build(Part.HUB, why);
            case "first_chain" -> firstChain(player, host, why);
            case "mill_line" -> part(host, StructureType.MILL, why);
            case "dock" -> part(host, StructureType.DOCK, why);
            case "split" -> part(host, StructureType.SPLITTER, why);
            case "forge_line" -> part(host, StructureType.FORGE, why);
            case "sort" -> part(host, StructureType.SORTER, why);
            case "two_quarries" -> hosts.minions(host).size() >= 2 ? build(Part.BELT, why)
                    : placement.quarriesIn(player) > 0 ? build(Part.QUARRY, why) : Want.NONE;
            case "first_ship", "stage2", "stage3" -> ship(host, why);
            case "loft", "warehouse" -> growTarget(host, StructureType.STORAGE_HUT) == null ? Want.NONE
                    : new Want(Kind.UPGRADE, StructureType.STORAGE_HUT, null, why);
            case "hub2", "hub3" -> {
                PlacedStructure hub = structures.hub(host);
                yield hub == null || structures.nextTier(hub) == null ? Want.NONE
                        : new Want(Kind.TIER, StructureType.WORKSHOP, null, why);
            }
            case "land" -> new Want(Kind.LAND, null, null, why);
            default -> Want.NONE; // compacted, long_line, tier3: the line as a whole, no single click
        };
    }

    /**
     * The first chain in tour order, the way PlacementService.suggested goes too: hut → quarry (from the pack) →
     * belt → (personal islands) the Mill, then belts.
     */
    private Want firstChain(Player player, IslandHost host, String why) {
        if (structures.count(host, StructureType.STORAGE_HUT) == 0) {
            return build(Part.STORAGE_HUT, why);
        }
        if (hosts.minions(host).isEmpty() && placement.quarriesIn(player) > 0) {
            return build(Part.QUARRY, why);
        }
        // the belt first, then the Mill, as the tour teaches: the belt brings the stone the Mill needs
        if (!host.isGuild() && logistics.count(host) > 0 && structures.count(host, StructureType.MILL) == 0) {
            return part(host, StructureType.MILL, why);
        }
        return build(Part.BELT, why);
    }

    /** A machine goal: unlock it, build it, then belt it in. */
    private Want part(IslandHost host, StructureType type, String why) {
        Part part = Part.of(type);
        if (!structures.unlocked(host, type)) {
            return new Want(Kind.UNLOCK, type, part, why);
        }
        if (structures.count(host, type) == 0) {
            return build(part, why);
        }
        return type == StructureType.DOCK ? Want.NONE : build(Part.BELT, why);
    }

    /** The Dock's phase contract: once the Dock stands, while the contract is open and no airship run is under way. */
    private Want ship(IslandHost host, String why) {
        if (dock == null) {
            return Want.NONE;
        }
        PlacedStructure stands = dock.dock(host);
        if (stands == null) {
            return part(host, StructureType.DOCK, why); // no Dock yet: that first
        }
        return stands.building() || dock.flying(host) || dock.phase(host) == null ? Want.NONE
                : new Want(Kind.SHIP, StructureType.DOCK, null, why);
    }

    /** The Build Tool on {@code part}. */
    private static Want build(Part part, String why) {
        return new Want(Kind.BUILD, part.type(), part, why);
    }

    /** A talk with Corin (only /island has his tile). */
    private static Want talk(String why) {
        return new Want(Kind.TALK, null, null, why);
    }
}
