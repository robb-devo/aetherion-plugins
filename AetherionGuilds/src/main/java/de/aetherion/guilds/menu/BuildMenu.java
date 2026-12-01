package de.aetherion.guilds.menu;

import de.aetherion.core.api.ChromePage;
import de.aetherion.guilds.island.HostService;
import de.aetherion.guilds.island.IslandHost;
import de.aetherion.guilds.island.LandService;
import de.aetherion.guilds.logistics.LogisticsService;
import de.aetherion.guilds.structure.BuildCosts;
import de.aetherion.guilds.structure.PlacementService;
import de.aetherion.guilds.structure.StructureService;
import de.aetherion.guilds.structure.StructureType;
import de.aetherion.guilds.util.GuildFormat;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The Build Tool's picker: one row, every part, one click. Pick a part and it goes into your hand as the Build
 * Tool; in the world, sneak + scroll walks the same row and F brings this screen back.
 * <pre>
 *   [Belt] [Storage Hut] [Hub] [Depot] [Mill] [Splitter] [Forge] [Sorter]
 *                         [Quarry]  [Take down]  [Border]
 * </pre>
 * Locked parts show where they unlock (the Hub). Nothing else lives here: upgrades, unlocks and Coin Shortcuts
 * are at the Hub.
 */
public final class BuildMenu implements MenuKit.Menu {

    private static final int HEADER = 4;
    private static final int ROW = 9;
    private static final int QUARRIES = 20;
    private static final int DISMANTLE = 22;
    private static final int BORDER = 24;
    private static final int BACK = 27;
    private static final int CLOSE = 35;

    private final HostService hosts;
    private final StructureService structures;
    private final LogisticsService logistics;
    private final PlacementService placement;
    private final LandService land;
    private StorageMenu storage;
    private MachineMenu machine;
    private ProductionMenu production;
    private MarketMenu market;

    public BuildMenu(HostService hosts, StructureService structures, LogisticsService logistics,
                     PlacementService placement, LandService land) {
        this.hosts = hosts;
        this.structures = structures;
        this.logistics = logistics;
        this.placement = placement;
        this.land = land;
        placement.attachPicker(this::open);
    }

    public void attach(StorageMenu storage, MachineMenu machine) {
        this.storage = storage;
        this.machine = machine;
    }

    public void attachProduction(ProductionMenu production) {
        this.production = production;
    }

    /** Coin Shortcuts, where a quarry is bought (what the goals want comes through MenuKit.want). */
    public void attachElevation(MarketMenu market) {
        this.market = market;
    }

    /** The parts in picker order (the Hub only while there is none). */
    private List<PlacementService.Part> row(IslandHost host) {
        List<PlacementService.Part> parts = new ArrayList<>();
        for (PlacementService.Part part : PlacementService.Part.values()) {
            if (part == PlacementService.Part.DISMANTLE || part == PlacementService.Part.QUARRY) {
                continue; // they have their own tiles below the row
            }
            if (part == PlacementService.Part.HUB && structures.hasWorkshop(host)) {
                continue;
            }
            if (!PlacementService.offered(host, part)) {
                continue;
            }
            parts.add(part);
        }
        return parts;
    }

    public void open(Player player, IslandHost host) {
        if (host == null || !hosts.exists(host)) {
            player.sendMessage("§cNo island to build on.");
            return;
        }
        if (!hosts.isMember(player, host) && !hosts.isAdminBypass(player)) {
            player.sendMessage("§cThat's not your island.");
            return;
        }
        Inventory inventory = MenuKit.framed(this, host, 36, "§8Build Tool · pick a part");
        PlacementService.Part current = placement.part(player);
        MenuCall.Want want = MenuKit.want(player, host);
        boolean quiet = want.kind() != MenuCall.Kind.NONE; // one thing glows; the page's own glints rest
        long packCobble = BuildCosts.COBBLE.carried(player);
        long packCompressed = BuildCosts.COMPRESSED.carried(player);
        inventory.setItem(HEADER, MenuKit.glow(MenuKit.named(Material.NETHERITE_PICKAXE, "§6§lBuild Tool",
                "§7In storage: §f" + GuildFormat.compact(structures.stock(host, BuildCosts.COBBLE)) + " Cobblestone"
                        + (structures.stock(host, BuildCosts.COMPRESSED) > 0
                        ? "§7, §f" + GuildFormat.compact(structures.stock(host, BuildCosts.COMPRESSED)) + " Compressed" : ""),
                packCobble + packCompressed > 0
                        ? "§7In your pack: §f" + GuildFormat.compact(packCobble) + " Cobblestone"
                        + (packCompressed > 0 ? "§7, §f" + GuildFormat.compact(packCompressed) + " Compressed" : "")
                        : "§8Builds pay from storage and your pack",
                "",
                "§fSneak + scroll §7next part",
                "§fRight-click §7build · §fLeft-click §7turn",
                "§fF §7this screen · §fQ §7put away")));
        List<PlacementService.Part> parts = row(host);
        for (int i = 0; i < parts.size() && i < 9; i++) {
            inventory.setItem(ROW + i, tile(player, host, parts.get(i), parts.get(i) == current, quiet));
        }
        int carried = placement.quarriesIn(player);
        boolean quarryInHand = current == PlacementService.Part.QUARRY;
        ItemStack quarryTile = MenuKit.named(Material.IRON_PICKAXE, (quarryInHand ? "§a§l" : "§e") + "Quarry",
                "§7Sets a quarry from your pack down.",
                "§7The hologram is the rig that rises",
                "§7round it; its belt starts at the §6orange §7mark.",
                "§7In your pack: " + (carried > 0 ? "§a" + carried : "§cnone"),
                "",
                carried > 0 ? (quarryInHand ? "§a◀ In your hand" : "§e▶ Click to pick")
                        : market != null && structures.hasWorkshop(host) ? "§7Buy more at your §6Hub§7." : "§7More come from your §6Hub§7.");
        inventory.setItem(QUARRIES, quarryInHand && !quiet ? MenuKit.glow(quarryTile) : quarryTile);
        inventory.setItem(DISMANTLE, tile(player, host, PlacementService.Part.DISMANTLE,
                current == PlacementService.Part.DISMANTLE, quiet));
        inventory.setItem(BORDER, MenuKit.named(Material.SPYGLASS, "§eShow my land",
                "§7Gold sparks trace where you", "§7may build, for a few seconds."));
        inventory.setItem(BACK, MenuKit.named(Material.ARROW, host.isGuild() ? "§eBack to the guild" : "§eBack to your island"));
        inventory.setItem(CLOSE, MenuKit.named(Material.BARRIER, "§cClose"));
        MenuKit.call(inventory, calledSlot(host, want, parts, carried), want.why());
        ChromePage.open(player, inventory, ChromePage.Theme.ISLAND);
        MenuKit.pulse(player, inventory);
    }

    /**
     * The picker's tile for the wanted part (-1: none here, or still locked). Picking it here counts as the
     * player's own switch, so Corin's Build Tool lesson is fine with a ringed Storage Hut.
     */
    private int calledSlot(IslandHost host, MenuCall.Want want, List<PlacementService.Part> parts, int carried) {
        PlacementService.Part wanted = want.kind() == MenuCall.Kind.BUILD ? want.part() : null;
        if (wanted == null) {
            return -1;
        }
        if (wanted == PlacementService.Part.QUARRY) {
            return carried > 0 ? QUARRIES : -1;
        }
        if (wanted == PlacementService.Part.DISMANTLE) {
            return DISMANTLE;
        }
        int index = parts.indexOf(wanted);
        return index >= 0 && index < 9 && placement.lockReason(host, wanted) == null ? ROW + index : -1;
    }

    public PlacementService placement() {
        return placement;
    }

    /** Kept for the Hub and other screens that used to open the Build desk: it's the picker now. */
    public void openDesk(Player player, IslandHost host) {
        open(player, host);
    }

    private ItemStack tile(Player player, IslandHost host, PlacementService.Part part, boolean selected, boolean quiet) {
        List<String> lore = new ArrayList<>();
        lore.add("§7" + part.line());
        StructureType type = part.type();
        if (type != null) {
            lore.add("§7Cost: " + placement.costLine(player, host, structures.buildCost(host, type)));
            int limit = structures.limit(host, type);
            if (limit < 99) {
                lore.add("§7Built: §f" + structures.count(host, type) + "§8/" + limit);
            }
        } else if (part == PlacementService.Part.BELT) {
            lore.add("§7Cost: §f" + BuildCosts.BELT_COBBLE + " Cobblestone §7a tile");
            lore.add("§7Laid: §f" + logistics.count(host) + "§8/" + logistics.cap(host));
        }
        String locked = placement.lockReason(host, part);
        lore.add("");
        if (locked != null) {
            BuildCosts.Unlock unlock = type == null ? null : BuildCosts.unlock(host, type);
            lore.add("§c🔒 " + locked);
            if (unlock != null) {
                lore.add("§7Unlock price: §f" + BuildCosts.describe(unlock.price()));
            }
            return MenuKit.named(part.icon(), "§7" + part.label(), lore);
        }
        lore.add(selected ? "§a◀ In your hand" : "§e▶ Click to pick");
        ItemStack item = MenuKit.named(part.icon(), (selected ? "§a§l" : "§e") + part.label(), lore);
        return selected && !quiet ? MenuKit.glow(item) : item;
    }

    @Override
    public void click(Player player, MenuKit.Holder holder, int slot, ClickType click) {
        IslandHost host = (IslandHost) holder.context();
        if (slot == CLOSE) {
            player.closeInventory();
            return;
        }
        if (slot == BACK) {
            player.closeInventory();
            player.performCommand(host.isGuild() ? "guild" : "island");
            return;
        }
        if (slot == BORDER) {
            player.closeInventory();
            land.flashBorder(player, host);
            land.sendBorderMessage(player);
            return;
        }
        if (slot == QUARRIES) {
            if (placement.quarriesIn(player) > 0) {
                placement.pick(player, host, PlacementService.Part.QUARRY);
            } else if (market != null && structures.hasWorkshop(host) && structures.atDesk(player, host)) {
                market.open(player, host);
            } else {
                player.sendMessage("§7No quarry in your pack. §fThe Market at your Hub §7sells them.");
            }
            return;
        }
        PlacementService.Part part = null;
        if (slot == DISMANTLE) {
            part = PlacementService.Part.DISMANTLE;
        } else if (slot >= ROW && slot < ROW + 9) {
            List<PlacementService.Part> parts = row(host);
            if (slot - ROW < parts.size()) {
                part = parts.get(slot - ROW);
            }
        }
        if (part == null) {
            return;
        }
        String locked = placement.lockReason(host, part);
        if (locked != null) {
            player.sendMessage("§c" + part.label() + ": " + locked);
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.8f);
            return;
        }
        placement.pick(player, host, part);
    }

    /**
     * Legacy "build at your Hub" redirect menu from older jars. Build Tool replaces that flow —
     * kept so additive jar-surface checks stay green.
     */
    @Deprecated
    @SuppressWarnings("unused")
    private final class Away implements MenuKit.Menu {
        @Override
        public void click(Player player, MenuKit.Holder holder, int slot, ClickType click) {
            player.closeInventory();
        }
    }
}
