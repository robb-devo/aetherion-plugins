package de.aetherion.guilds.menu;

import de.aetherion.core.api.ChromePage;
import de.aetherion.guilds.island.HostService;
import de.aetherion.guilds.island.IslandGuide;
import de.aetherion.guilds.island.IslandHost;
import de.aetherion.guilds.island.LandService;
import de.aetherion.guilds.island.StarterLayout;
import de.aetherion.guilds.logistics.LogisticsService;
import de.aetherion.guilds.model.IslandTiers;
import de.aetherion.guilds.model.PersonalIsland;
import de.aetherion.guilds.model.QuarryMinion;
import de.aetherion.guilds.service.MinionService;
import de.aetherion.guilds.service.PersonalIslandService;
import de.aetherion.guilds.structure.PlacedStructure;
import de.aetherion.guilds.structure.StructureService;
import de.aetherion.guilds.structure.StructureType;
import de.aetherion.guilds.util.AetherionItemsAccess;
import de.aetherion.guilds.util.GuildFormat;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /island}: the one home for your island. Build, Production and Land are the three big doors; home,
 * tier, Hollis, friends, collect and the border sit below. The tile that is the obvious next thing glows.
 * {@code /island build|land|production} jump straight into the same pages.
 */
public final class IslandMenu implements MenuKit.Menu {

    /**
     * Legacy inventory-holder inner class from older Guilds jars. MenuKit owns holders now —
     * kept so additive jar-surface checks against MMO-D stay green.
     */
    @Deprecated
    @SuppressWarnings("unused")
    public static final class Holder {
        private Holder() {
        }
    }

    private static final int HEADER = 4;
    private static final int BUILD = 20;
    private static final int PRODUCTION = 22;
    private static final int LAND = 24;
    private static final int HOME = 29;
    private static final int TIER = 31;
    private static final int GUIDE = 33;
    private static final int FRIENDS = 38;
    private static final int COLLECT = 40;
    private static final int BORDER = 42;
    private static final int BACK = 45;
    private static final int CLOSE = 49;

    private enum Next {
        HUT,
        QUARRY,
        WORKSHOP_OR_BELT,
        NONE
    }

    private final PersonalIslandService islands;
    private final MinionService minions;
    private final FriendMenu friends;
    private final BiomeSelectMenu biomes;
    private StarterSelectMenu starters;
    private BuildMenu build;
    private LandMenu land;
    private ProductionMenu production;
    private HostService hosts;
    private LogisticsService logistics;
    private StructureService structures;
    private LandService landService;
    private IslandGuide guide;
    private de.aetherion.guilds.island.FactoryGoals goals;

    public void attachGoals(de.aetherion.guilds.island.FactoryGoals goals) {
        this.goals = goals;
    }

    private de.aetherion.guilds.island.DockService dock;
    private DockMenu dockMenu;

    /** The stage ladder replaces the coin Island Tier on this page. */
    public void attachDock(de.aetherion.guilds.island.DockService dock, DockMenu dockMenu) {
        this.dock = dock;
        this.dockMenu = dockMenu;
    }

    public IslandMenu(PersonalIslandService islands, MinionService minions, FriendMenu friends, BiomeSelectMenu biomes) {
        this.islands = islands;
        this.minions = minions;
        this.friends = friends;
        this.biomes = biomes;
    }

    /** Island highlight: starters, blueprints, land, production, guide. */
    public void attachHighlight(StarterSelectMenu starters, BuildMenu build, LandMenu land, HostService hosts,
                                LogisticsService logistics) {
        this.starters = starters;
        this.build = build;
        this.land = land;
        this.hosts = hosts;
        this.logistics = logistics;
    }

    public void attachHub(ProductionMenu production, StructureService structures, LandService landService,
                          IslandGuide guide) {
        this.production = production;
        this.structures = structures;
        this.landService = landService;
        this.guide = guide;
    }

    public void open(Player player) {
        if (!AetherionItemsAccess.islandUnlocked(player)) {
            if (starters != null) {
                starters.open(player);
            } else {
                player.sendMessage(AetherionItemsAccess.islandHint());
            }
            return;
        }
        PersonalIsland island = islands.byOwner(player.getUniqueId());
        if (island == null) {
            if (starters != null) {
                starters.open(player);
            } else {
                biomes.open(player);
            }
            return;
        }
        IslandHost host = IslandHost.personal(island.ownerId());
        StarterLayout starter = StarterLayout.byId(island.starter());
        Inventory inventory = MenuKit.framed(this, host, 54, "§8✦ " + (hosts != null ? hosts.title(host) : "Your Island"));
        Next next = next(host, island);
        MenuCall.Want want = MenuKit.want(player, host);
        int called = switch (want.kind()) {
            case TALK -> guide != null && guide.available(host.id()) ? GUIDE : -1;
            case BUILD -> build != null ? BUILD : -1;
            case SHIP -> dock != null && dockMenu != null ? TIER : -1; // the stage tile opens the Dock
            case LAND -> land != null ? LAND : -1;
            case UPGRADE -> production != null ? PRODUCTION : -1;
            // unlocks are the lectern's; the Dock's alone comes before Corin's talk, and then the bar points at him
            case UNLOCK -> guide != null && guide.waitsForTalk(host.id()) ? GUIDE : -1;
            default -> -1; // TIER: only the Hub's lectern has that; the Build tile's ◆ line names it
        };
        boolean quiet = want.kind() != MenuCall.Kind.NONE; // one thing glows; the page's own "next" glints rest

        inventory.setItem(HEADER, header(island, host, starter));

        if (build != null) {
            boolean hasHub = structures != null && structures.hasWorkshop(host);
            List<String> lore = new ArrayList<>(hasHub
                    ? List.of("§7The §fBuild Tool§7: belts, huts and",
                    "§7machines, right where you stand.",
                    "§7New parts unlock at your §6Hub§7.",
                    "")
                    : List.of("§7The §fBuild Tool§7: pick a part, see",
                    "§7it, right-click to build. Start with",
                    "§7a Storage Hut, a belt, then your §6Hub§7.",
                    ""));
            // one "next" everywhere: Hollis' objective while he tours, else the same steps the bar shows
            String tour = guide == null ? null : guide.objective(island.ownerId());
            de.aetherion.guilds.island.FactoryGoals.Goal goal = null;
            if (tour != null) {
                lore.add("§6◆ Next: §f" + tour.replace("§7", "§8"));
            } else {
                switch (next) {
                    case HUT -> lore.add("§6◆ Next: §fStorage Hut §7(first one free)");
                    case QUARRY -> lore.add("§6◆ Next: §fplace a quarry near the hut");
                    case WORKSHOP_OR_BELT -> lore.add("§6◆ Next: §fa belt from the quarry chute");
                    default -> {
                    }
                }
                goal = next == Next.NONE && goals != null ? goals.next(host) : null;
                if (goal != null) {
                    lore.add("§b➤ Next goal: §f" + goal.title());
                }
            }
            boolean here = hosts != null && host.equals(hosts.at(player.getLocation()));
            lore.add(here ? "§e▶ Build Tool in hand §8(F: all parts)" : "§e▶ Pick a part");
            inventory.setItem(BUILD, MenuKit.tile(Material.CRAFTING_TABLE, "§6§lBuild", lore,
                    !quiet && tour == null && (next == Next.HUT || next == Next.WORKSHOP_OR_BELT || goal != null)));
        }
        if (production != null) {
            inventory.setItem(PRODUCTION, MenuKit.tile(Material.BLAST_FURNACE, "§a§lProduction",
                    productionLore(host, island, next), (!quiet && next == Next.QUARRY) || upgradeReady(player, host)));
        }
        if (land != null) {
            List<String> lore = new ArrayList<>();
            lore.add("§7Owned: §f" + hosts.parcels(host).size() + " §7parcels §8(16×16)");
            boolean gift = landService != null && landService.gift(host);
            if (landService != null) {
                lore.add(gift ? "§7Next parcel: §afree §8(a gift from the tour)"
                        : "§7Next parcel: §6" + GuildFormat.compact(landService.price(host)) + " §7coins");
            }
            lore.add("");
            lore.add("§7Buy land touching yours; new");
            lore.add("§7ground rises there in your");
            lore.add("§7island's look.");
            String closed = landService == null ? null : landService.gate(host);
            if (closed != null) {
                lore.add("");
                lore.add("§c🔒 Opens on " + de.aetherion.guilds.island.Stages.label(3));
            }
            lore.add("");
            lore.add("§e▶ Open the land map");
            inventory.setItem(LAND, MenuKit.tile(Material.FILLED_MAP, "§b§lLand", lore, gift && !quiet));
        }

        inventory.setItem(HOME, MenuKit.named(Material.OAK_DOOR, "§aGo Home", "§7Teleport to your island.", "",
                "§e▶ Click"));
        inventory.setItem(TIER, dock != null ? stageTile(island) : tierTile(island));
        inventory.setItem(GUIDE, guideTile(island, !quiet));
        inventory.setItem(FRIENDS, MenuKit.named(Material.PLAYER_HEAD, "§bFriends & Visits",
                "§7Friends can visit your island", "§7while the server is online.", "", "§e▶ Open friends"));
        inventory.setItem(COLLECT, collectTile(island));
        inventory.setItem(BORDER, MenuKit.named(Material.SPYGLASS, "§eShow build border",
                "§7A rail of light always runs", "§7along your land. This traces it", "§7in gold too, for a few seconds."));

        inventory.setItem(BACK, MenuKit.named(Material.ARROW, de.aetherion.core.api.JournalText.t("§7Aetherion Manager")));
        inventory.setItem(CLOSE, MenuKit.named(Material.BARRIER, "§cClose"));
        // Build and Corin's tile carry the ◆ objective already: no second line on them
        MenuKit.call(inventory, called, called == BUILD || called == GUIDE ? null : want.why());
        ChromePage.open(player, inventory, ChromePage.Theme.ISLAND);
        MenuKit.pulse(player, inventory);
    }

    // ------------------------------------------------------------------------------------------------
    // tiles
    // ------------------------------------------------------------------------------------------------

    private ItemStack header(PersonalIsland island, IslandHost host, StarterLayout starter) {
        List<String> lore = new ArrayList<>();
        lore.add(starter != null ? "§7" + starter.display() : "§7" + island.biome().display() + " pad");
        lore.add("");
        lore.add("§7Island Tier  §f" + island.islandLevel() + "§8/" + IslandTiers.MAX_LEVEL);
        lore.add("§7Build radius §f" + islands.buildRadius(island) + " §8+ §f" + hosts.parcels(host).size() + " §7parcels");
        lore.add("§7Quarries     §f" + island.minions().size());
        if (structures != null) {
            int buildings = 0;
            long used = 0L;
            long cap = 0L;
            for (PlacedStructure structure : structures.of(host)) {
                if (structure.type() == StructureType.QUARRY_HOUSING || structure.type() == StructureType.PROJECT) {
                    continue;
                }
                buildings++;
                if (structure.type().role() == StructureType.Role.SINK) {
                    used += PlacedStructure.total(structure.store());
                    cap += structure.capacity();
                }
            }
            lore.add("§7Buildings    §f" + buildings);
            if (cap > 0) {
                lore.add("§7Storage      " + de.aetherion.guilds.project.GuildProjectService.bar(used, cap));
            }
        }
        if (logistics != null) {
            int running = 0;
            for (LogisticsService.Route route : logistics.routes(host)) {
                if (route.to() != null) {
                    running++;
                }
            }
            lore.add("§7Belts        §f" + logistics.count(host) + "§8/" + logistics.cap(host)
                    + (running > 0 ? " §8· §a" + running + " running" : ""));
        }
        return MenuKit.glow(MenuKit.named(starter != null ? starter.icon() : island.biome().icon(),
                "§6§l" + hosts.title(host), lore));
    }

    private List<String> productionLore(IslandHost host, PersonalIsland island, Next next) {
        List<String> lore = new ArrayList<>();
        int shown = 0;
        if (logistics != null) {
            for (LogisticsService.Route route : logistics.routes(host)) {
                if (shown >= 4) {
                    break;
                }
                lore.add("§7" + route.from().label() + " §8→ "
                        + (route.deadEnd() ? "§c✖ nowhere" : "§f" + route.to().label()));
                shown++;
            }
        }
        if (shown == 0) {
            lore.add("§8No chains yet: quarry → belt → hut.");
        }
        lore.add("");
        lore.add("§7Buildings, quarries, upgrades,");
        lore.add("§7storage and every chain.");
        if (next == Next.QUARRY) {
            lore.add("");
            lore.add("§6◆ Next: §fplace a quarry near the hut");
        }
        lore.add("");
        lore.add("§e▶ Open production");
        return lore;
    }

    private ItemStack stageTile(PersonalIsland island) {
        IslandHost host = IslandHost.personal(island.ownerId());
        int stage = dock.stage(host);
        List<String> lore = new ArrayList<>();
        lore.add("§7Island Tier §f" + island.islandLevel() + " §8· §7quarries up to §fLv"
                + de.aetherion.guilds.island.Stages.quarryCap(stage));
        lore.add("");
        if (stage >= de.aetherion.guilds.island.Stages.MAX) {
            lore.add("§aEvery stage reached.");
            lore.add("§7Contracts keep coming at the Dock.");
        } else {
            lore.add("§7Next: §f" + de.aetherion.guilds.island.Stages.label(stage + 1));
            lore.addAll(de.aetherion.guilds.island.Stages.perks(stage + 1));
            lore.add("");
            lore.add("§7Ship the phase contract at");
            lore.add("§7your §fDock §7to get there.");
        }
        lore.add("");
        lore.add(dock.dock(host) != null ? "§e▶ Open the Dock" : "§8No Dock yet: unlock it at the Hub.");
        return MenuKit.named(stage >= de.aetherion.guilds.island.Stages.MAX ? Material.NETHER_STAR : Material.BEACON,
                "§6" + de.aetherion.guilds.island.Stages.label(stage), lore);
    }

    private ItemStack tierTile(PersonalIsland island) {
        if (!island.canUpgradeIsland()) {
            return MenuKit.named(Material.NETHER_STAR, "§6Island Tier " + island.islandLevel() + " §8(max)",
                    "§7Fully grown. Land parcels still", "§7add room to build.");
        }
        IslandTiers.UpgradeCost cost = IslandTiers.upgradeCost(island.islandLevel());
        List<String> lore = new ArrayList<>();
        lore.add("§7Now §fTier " + island.islandLevel() + " §8→ §fTier " + (island.islandLevel() + 1));
        lore.add(IslandTiers.perkLine(island.islandLevel() + 1));
        lore.add("");
        if (cost.compactedCobble() > 0) {
            lore.add("§f" + cost.compactedCobble() + " Compacted Cobble");
        }
        if (cost.cores() > 0) {
            lore.add("§d" + cost.cores() + " Quarry Core");
        }
        if (cost.coins() > 0) {
            lore.add("§6" + GuildFormat.compact(cost.coins()) + " coins");
        }
        lore.add("");
        lore.add("§e▶ Raise the tier");
        return MenuKit.named(Material.BEACON, "§eIsland Tier §f" + island.islandLevel(), lore);
    }

    private ItemStack guideTile(PersonalIsland island, boolean glow) {
        // no isle hand on this server, or a classic biome pad (he only stands on starter islands): the first steps
        if (guide == null || !guide.available(island.ownerId())) {
            return MenuKit.named(Material.BOOK, "§eFirst steps",
                    "§71. Storage Hut on the marked pad", "§72. A quarry a few steps away",
                    "§73. A belt from its chute into the hut");
        }
        IslandGuide.Step step = guide.step(island.ownerId());
        String objective = guide.objective(island.ownerId());
        List<String> lore = new ArrayList<>();
        lore.add("§7The isle hand. He walks you");
        lore.add("§7through Hub → hut → quarry →");
        lore.add("§7Mill and Splitter → Dock, your");
        lore.add("§7first ship and your first land.");
        lore.add("");
        if (objective != null) {
            lore.add("§6◆ " + "§f" + objective.replace("§7", "§8"));
            lore.add("§7Tour: §f" + guide.progress(island.ownerId()) + "§8/§f" + guide.total() + " §7done");
            lore.add("");
            lore.add("§e▶ Carry on with " + guide.name());
        } else if (step == IslandGuide.Step.SKIPPED) {
            lore.add("§8Tour skipped.");
            lore.add("");
            lore.add("§e▶ Take the tour after all");
        } else {
            lore.add("§a✔ Tour done. He's in the yard");
            lore.add("§afor tips.");
            lore.add("");
            lore.add("§e▶ Talk to " + guide.name());
        }
        return MenuKit.tile(Material.WRITABLE_BOOK, "§e" + guide.name() + " §7· Isle Hand", lore,
                objective != null && glow);
    }

    private ItemStack collectTile(PersonalIsland island) {
        List<String> lore = new ArrayList<>();
        if (island.minions().isEmpty()) {
            lore.add("§8No quarries placed yet.");
        } else {
            int shown = 0;
            for (QuarryMinion minion : island.minions()) {
                if (shown++ >= 5) {
                    lore.add("§8…and " + (island.minions().size() - 5) + " more");
                    break;
                }
                QuarryMinion.StorageView view = minions.preview(minion);
                lore.add("§7" + minion.quarryType().display() + " §8Lv." + minion.level()
                        + " §7· §e" + GuildFormat.compact(view.rawEquivalent()) + "§8/" + GuildFormat.compact(minion.cap()));
            }
        }
        lore.add("");
        lore.add("§8Belted quarries fill your huts");
        lore.add("§8on their own.");
        lore.add("");
        lore.add("§e▶ Empty every quarry into your pack");
        return MenuKit.named(Material.CHEST, "§eCollect all quarries", lore);
    }

    // ------------------------------------------------------------------------------------------------
    // what's next
    // ------------------------------------------------------------------------------------------------

    private Next next(IslandHost host, PersonalIsland island) {
        if (structures == null) {
            return Next.NONE;
        }
        if (structures.count(host, StructureType.STORAGE_HUT) == 0) {
            return Next.HUT;
        }
        if (island.minions().isEmpty()) {
            return Next.QUARRY;
        }
        if (logistics != null) {
            for (LogisticsService.Route route : logistics.routes(host)) {
                if (route.to() != null) {
                    return Next.NONE;
                }
            }
        }
        return Next.WORKSHOP_OR_BELT;
    }

    private boolean upgradeReady(Player player, IslandHost host) {
        if (structures == null) {
            return false;
        }
        for (PlacedStructure structure : structures.of(host)) {
            if (structures.nextTier(structure) != null && structures.upgradeBlocked(player, structure) == null) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------
    // clicks
    // ------------------------------------------------------------------------------------------------

    @Override
    public void click(Player player, MenuKit.Holder holder, int slot, ClickType click) {
        PersonalIsland island = islands.byOwner(player.getUniqueId());
        if (island == null) {
            player.closeInventory();
            open(player);
            return;
        }
        IslandHost host = IslandHost.personal(island.ownerId());
        switch (slot) {
            case BUILD -> {
                if (build != null) {
                    if (hosts != null && host.equals(hosts.at(player.getLocation()))) {
                        // on the island: no second menu, the tool goes straight into the hand
                        player.closeInventory();
                        build.placement().openTool(player, host, MenuKit.wantedPart(player, host));
                    } else {
                        build.open(player, host);
                    }
                }
            }
            case PRODUCTION -> {
                if (production != null) {
                    production.open(player, host);
                }
            }
            case LAND -> {
                if (land != null) {
                    land.open(player, host);
                }
            }
            case HOME -> {
                player.closeInventory();
                islands.goHome(player);
            }
            case TIER -> {
                if (dock != null) {
                    IslandHost own = IslandHost.personal(player.getUniqueId());
                    if (dock.dock(own) != null && dockMenu != null) {
                        dockMenu.open(player, own);
                    } else {
                        player.sendMessage("§7Your island grows stage by stage: unlock and build a §fDock §7at the Hub,"
                                + " then ship its phase contract.");
                    }
                    return;
                }
                islands.upgradeIsland(player);
                open(player);
            }
            case GUIDE -> {
                player.closeInventory();
                if (guide != null && guide.available()) {
                    guide.resume(player);
                } else {
                    player.sendMessage("§6First steps: §7Storage Hut on the marked pad → a quarry a few steps away"
                            + " → a belt from its chute into the hut.");
                }
            }
            case FRIENDS -> friends.open(player);
            case COLLECT -> {
                minions.collectAll(player, island);
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.1f);
                open(player);
            }
            case BORDER -> {
                player.closeInventory();
                if (landService != null) {
                    landService.flashBorder(player, host);
                    landService.sendBorderMessage(player);
                }
            }
            case BACK -> {
                player.closeInventory();
                player.performCommand("aethermanager");
            }
            case CLOSE -> player.closeInventory();
            default -> {
            }
        }
    }
}
