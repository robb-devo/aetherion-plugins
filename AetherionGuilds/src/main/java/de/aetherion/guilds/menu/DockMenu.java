package de.aetherion.guilds.menu;

import de.aetherion.core.api.ChromePage;
import de.aetherion.guilds.island.DockService;
import de.aetherion.guilds.island.HostService;
import de.aetherion.guilds.island.IslandHost;
import de.aetherion.guilds.island.Stages;
import de.aetherion.guilds.structure.StructureService;
import de.aetherion.guilds.util.GuildFormat;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * The Dock: the phase contract (the stage gate), the daily order and two regular contracts, each with what it
 * wants, what is loaded and what it pays. Click loads what's missing from storage; a full contract calls the
 * airship. Dock Marks buy cosmetics only (airship paint, harbour decoration) on the second page.
 */
public final class DockMenu implements MenuKit.Menu {

    private static final int HEADER = 4;
    private static final int[] CONTRACTS = {19, 21, 23, 25, 31};
    private static final int SHOP = 39;
    private static final int LOAD_ALL = 41;
    private static final int BACK = 45;
    private static final int CLOSE = 49;

    private final HostService hosts;
    private final StructureService structures;
    private final DockService dock;
    private final Shop shop = new Shop();
    private BiConsumer<Player, IslandHost> openHub = (player, host) -> player.performCommand("island");

    public DockMenu(HostService hosts, StructureService structures, DockService dock) {
        this.hosts = hosts;
        this.structures = structures;
        this.dock = dock;
    }

    public void attachHub(BiConsumer<Player, IslandHost> openHub) {
        if (openHub != null) {
            this.openHub = openHub;
        }
    }

    public void open(Player player, IslandHost host) {
        if (host == null || host.isGuild() || !hosts.exists(host)) {
            return;
        }
        if (!hosts.isMember(player, host) && !hosts.isAdminBypass(player)) {
            player.sendMessage("§cThat's not your Dock.");
            return;
        }
        Inventory inventory = MenuKit.framed(this, host, 54, "§8✦ Dock · " + hosts.title(host));
        int stage = dock.stage(host);
        List<String> head = new ArrayList<>();
        head.add("§6" + Stages.label(stage));
        head.add("§7Ships sent §f" + dock.shipped(host) + " §8· §7Dock Marks §b" + dock.marks(host));
        head.add("");
        head.add("§7Belts that end on the Dock fill its");
        head.add("§7contracts (never your storage).");
        head.add("§7Or click a contract: it loads what's");
        head.add("§7missing straight from storage.");
        head.add("§7A full contract calls the airship.");
        if (stage >= 1) {
            head.add("§7What no contract wants is sold as");
            head.add("§7surplus: §b1 Dock Mark §7per §f" + DockService.SURPLUS_PER_MARK + " §7raw §8("
                    + dock.surplus(host) + "/" + DockService.SURPLUS_PER_MARK + ")");
        }
        if (dock.paysPrize(host)) {
            head.add("");
            head.add("§d✦ Grand Hub: §7every order you ship");
            head.add("§7pays a §dprize §7as well. Orders never");
            head.add("§7run out. Prizes won: §f" + dock.prizes(host));
        }
        if (dock.flying(host)) {
            head.add("");
            head.add("§b✈ The airship is in right now.");
        }
        inventory.setItem(HEADER, MenuKit.glow(MenuKit.named(Material.SPRUCE_BOAT, "§b§l✦ Dock", head)));
        List<DockService.Contract> contracts = slots(host);
        for (int i = 0; i < CONTRACTS.length; i++) {
            DockService.Contract contract = contracts.get(i);
            inventory.setItem(CONTRACTS[i], contract == null ? empty(host, i) : tile(player, host, contract));
        }
        inventory.setItem(LOAD_ALL, MenuKit.named(Material.HOPPER, "§eLoad every contract",
                "§7Moves what every open contract", "§7still misses from your storage.", "", "§e▶ Click"));
        inventory.setItem(SHOP, MenuKit.named(Material.EMERALD, "§bDock Marks shop",
                "§7You have §b" + dock.marks(host) + " §7Dock Marks.", "", "§7Airship paint and harbour",
                "§7decoration. Cosmetic only.", "", "§e▶ Open"));
        inventory.setItem(BACK, MenuKit.named(Material.ARROW, "§eHub"));
        inventory.setItem(CLOSE, MenuKit.named(Material.BARRIER, "§cClose"));
        MenuCall.Want want = MenuKit.want(player, host);
        if (want.kind() == MenuCall.Kind.SHIP && contracts.get(0) != null && !dock.flying(host)) {
            MenuKit.call(inventory, CONTRACTS[0], want.why()); // the phase contract: a click loads it from storage
        }
        ChromePage.open(player, inventory, ChromePage.Theme.ISLAND);
        MenuKit.pulse(player, inventory);
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, 0.7f, 0.9f);
    }

    /** Fixed slots: phase, daily, regular 1, regular 2 (null where there is none right now). */
    private List<DockService.Contract> slots(IslandHost host) {
        List<DockService.Contract> out = new ArrayList<>();
        out.add(dock.phase(host));
        out.add(dock.daily(host));
        List<DockService.Contract> regular = dock.regular(host);
        out.add(regular.size() > 0 ? regular.get(0) : null);
        out.add(regular.size() > 1 ? regular.get(1) : null);
        out.add(dock.guildOrder(host));
        return out;
    }

    private ItemStack empty(IslandHost host, int slot) {
        return switch (slot) {
            case 0 -> MenuKit.named(Material.NETHER_STAR, "§6" + Stages.label(dock.stage(host)),
                    "§7Every stage is reached.", "§7The daily order and the", "§7contracts keep coming.");
            case 1 -> MenuKit.named(Material.CLOCK, "§7Daily order", "§7Shipped for today.", "§7A new one tomorrow.");
            case 4 -> {
                String hint = dock.guildOrderHint(host);
                List<String> lore = new ArrayList<>();
                lore.add("§8Bigger orders for your guild:");
                lore.add("§8the coins go to its bank, you keep");
                lore.add("§8double Dock Marks.");
                lore.add("");
                for (String line : wrap(hint == null ? "" : hint, 32)) {
                    lore.add("§7" + line);
                }
                yield MenuKit.named(Material.WHITE_BANNER, "§7Guild Order", lore);
            }
            default -> MenuKit.named(Material.PAPER, "§7Contract", "§7The broker is writing", "§7a new one. A minute.");
        };
    }

    private ItemStack tile(Player player, IslandHost host, DockService.Contract contract) {
        List<String> lore = new ArrayList<>();
        lore.add("§8" + contract.client());
        if (contract.kind() == DockService.Kind.PHASE) {
            lore.add("§6Ships you to " + Stages.label(dock.stage(host) + 1));
        }
        if (contract.kind() == DockService.Kind.GUILD) {
            lore.add("§6Coins go to your guild's bank");
        }
        lore.add("");
        for (DockService.Need need : contract.needs()) {
            long have = Math.min(need.amount(), contract.loaded(need.res()));
            long stock = structures.stock(host, need.res());
            lore.add((have >= need.amount() ? "§a✔ " : "§8• ") + "§f" + GuildFormat.compact(have) + "§8/§f"
                    + GuildFormat.compact(need.amount()) + " " + need.res().color() + need.res().display()
                    + (have < need.amount() ? " §8(" + GuildFormat.compact(stock) + " in storage)" : ""));
        }
        lore.add("§7" + bar(contract.fill()));
        lore.add("");
        lore.add("§7Pays §6" + GuildFormat.compact(contract.coins()) + " coins §8· §b" + contract.marks() + " Dock Marks");
        String extra = extraLine(contract.extra());
        if (extra != null) {
            lore.add("§7and " + extra);
        }
        if (dock.paysPrize(host)) {
            int[] odds = DockService.odds(contract);
            lore.add("§d✦ §7plus a §dprize §7from the broker");
            lore.add(odds[0] == 0 ? "§8  uncommon or better: " + odds[2] + "% rare, " + odds[3] + "% epic, " + odds[4] + "% legendary"
                    : "§8  " + odds[2] + "% rare, " + odds[3] + "% epic, " + odds[4] + "% legendary");
        }
        lore.add("");
        boolean full = contract.full();
        if (full) {
            lore.add(dock.flying(host) ? "§7The airship is out. It takes this next." : "§a▶ Click: call the airship");
        } else {
            lore.add("§e▶ Click: load what's missing from storage");
        }
        Material icon = switch (contract.kind()) {
            case PHASE -> Material.BEACON;
            case DAILY -> Material.CLOCK;
            case GUILD -> Material.YELLOW_BANNER;
            default -> Material.WRITABLE_BOOK;
        };
        String name = (contract.kind() == DockService.Kind.PHASE ? "§6§l" : contract.kind() == DockService.Kind.DAILY
                ? "§e§l" : contract.kind() == DockService.Kind.GUILD ? "§d§l" : "§f") + contract.title() + (full ? " §a✔" : "");
        ItemStack item = MenuKit.named(full ? Material.CHEST_MINECART : icon, name, lore);
        return full || contract.kind() == DockService.Kind.PHASE ? MenuKit.glow(item) : item;
    }

    private static String extraLine(String extra) {
        if (extra == null) {
            return null;
        }
        if (extra.startsWith("kit:")) {
            try {
                return "§ethe parts of a " + de.aetherion.guilds.model.QuarryType.valueOf(extra.substring(4)).display()
                        + " §8(you build it)";
            } catch (IllegalArgumentException ignored) {
                return "§ethe parts of a second quarry";
            }
        }
        if (extra.startsWith("quarry:")) {
            try {
                return "§ea " + de.aetherion.guilds.model.QuarryType.valueOf(extra.substring(7)).display();
            } catch (IllegalArgumentException ignored) {
                return "§ea second quarry";
            }
        }
        if (extra.startsWith("core:")) {
            return "§d" + extra.substring(5) + " Quarry Core";
        }
        return null;
    }

    private static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) {
                line.append(' ');
            }
            line.append(word);
        }
        if (line.length() > 0) {
            out.add(line.toString());
        }
        return out;
    }

    private static String bar(double fill) {
        int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, fill)) * 20);
        return "§a" + "|".repeat(filled) + "§8" + "|".repeat(20 - filled) + " §7" + Math.round(fill * 100) + "%";
    }

    @Override
    public void click(Player player, MenuKit.Holder holder, int slot, ClickType click) {
        IslandHost host = (IslandHost) holder.context();
        switch (slot) {
            case CLOSE -> player.closeInventory();
            case BACK -> openHub.accept(player, host);
            case SHOP -> shop.open(player, host);
            case LOAD_ALL -> {
                long moved = 0L;
                for (DockService.Contract contract : dock.contracts(host)) {
                    moved += dock.load(player, host, contract);
                }
                player.sendMessage(moved > 0L ? "§a" + GuildFormat.compact(moved) + " goods loaded onto the quay."
                        : "§7Nothing in storage that the contracts still want.");
                open(player, host);
            }
            default -> {
                for (int i = 0; i < CONTRACTS.length; i++) {
                    if (CONTRACTS[i] != slot) {
                        continue;
                    }
                    DockService.Contract contract = slots(host).get(i);
                    if (contract == null) {
                        return;
                    }
                    if (contract.full()) {
                        if (dock.ship(player, host, contract)) {
                            player.closeInventory();
                        }
                        return;
                    }
                    long moved = dock.load(player, host, contract);
                    if (moved <= 0L) {
                        player.sendMessage("§7Nothing in storage that this contract wants yet.");
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 1.0f);
                    }
                    if (contract.full() && !dock.flying(host)) {
                        if (dock.ship(player, host, contract)) {
                            player.closeInventory();
                            return;
                        }
                    }
                    open(player, host);
                    return;
                }
            }
        }
    }

    private de.aetherion.guilds.island.IslandDecor decor;

    /** The island's decorations: what the shop sells, previews and hands out. */
    public void attachDecor(de.aetherion.guilds.island.IslandDecor decor) {
        this.decor = decor;
    }

    /**
     * Page two: Dock Marks buy airship paint, decorations for the island (props from the pack, with a preview) and
     * real fireworks. Cosmetic only.
     */
    private final class Shop implements MenuKit.Menu {

        private static final int PAINTS = 19;
        private static final int[] PROPS = {28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
        private static final int ROCKETS = 47;
        private static final int PRIZES = 51;

        void open(Player player, IslandHost host) {
            Inventory inventory = MenuKit.framed(this, host, 54, "§8✦ Dock Marks · " + dock.marks(host));
            inventory.setItem(HEADER, MenuKit.glow(MenuKit.named(Material.EMERALD, "§b§lDock Marks §f" + dock.marks(host),
                    "§7Earned with every ship.", "§7Spent only on looks: nothing", "§7here makes you stronger.", "",
                    "§eLeft-click §7a prop to buy it,", "§eright-click §7to see it first.")));
            String current = dock.paint(host);
            for (int i = 0; i < DockService.PAINTS.size() && i < 7; i++) {
                String[] paint = DockService.PAINTS.get(i);
                Material wool = Material.matchMaterial(paint[1]);
                boolean owned = dock.ownsPaint(host, paint[0]);
                boolean picked = paint[0].equals(current);
                boolean forSale = DockService.paintForSale(paint[0]);
                List<String> lore = new ArrayList<>();
                lore.add("§7Airship paint" + (forSale ? "" : " §8· §6the broker's own"));
                lore.add("");
                lore.add(picked ? "§a✔ On your airship" : owned ? "§e▶ Click to paint"
                        : forSale ? "§7Costs §b" + DockService.PAINT_PRICE + " Dock Marks §8· §e▶ Click to buy"
                        : "§8A legendary prize: Grand Hub orders.");
                ItemStack item = MenuKit.named(wool == null ? Material.WHITE_WOOL : wool,
                        (picked ? "§a" : forSale || owned ? "§f" : "§6") + paint[2], lore);
                inventory.setItem(PAINTS + i, picked ? MenuKit.glow(item) : item);
            }
            if (decor != null) {
                List<de.aetherion.guilds.island.IslandDecor.Kind> kinds = de.aetherion.guilds.island.IslandDecor.forSale();
                for (int i = 0; i < kinds.size() && i < PROPS.length; i++) {
                    de.aetherion.guilds.island.IslandDecor.Kind kind = kinds.get(i);
                    ItemStack icon = decor.item(kind, 1);
                    List<String> lore = new ArrayList<>();
                    lore.add("§7" + kind.blurb());
                    lore.add("");
                    lore.add("§7Costs " + de.aetherion.guilds.island.IslandDecor.price(kind));
                    lore.add("§e▶ Left-click: buy §8· §e▶ Right-click: preview");
                    inventory.setItem(PROPS[i], MenuKit.decorate(icon, "§f" + kind.name(), lore));
                }
            }
            inventory.setItem(ROCKETS, MenuKit.named(Material.FIREWORK_ROCKET, "§6Celebration Rockets §8×8",
                    "§7Real fireworks: four designs,", "§7two of each. Launch them from", "§7the ground or the Dock.", "",
                    "§7Costs §b" + DockService.ROCKETS_PRICE + " Dock Marks", "§e▶ Click to buy"));
            inventory.setItem(PRIZES, MenuKit.named(Material.NETHER_STAR, "§6The broker's prizes",
                    "§7At the §fGrand Hub §7every order", "§7you ship pays a prize too:", "§7boosters, Quarry Cores, Catch",
                    "§7Spheres, treats, and three props", "§7no shop sells (§fBrass Globe§7,", "§fGolden Anchor§7, "
                            + "§fAirship Model§7)", "§7and the §6Gilded §7paint.", "",
                    "§7Prizes won: §f" + dock.prizes(host)));
            inventory.setItem(BACK, MenuKit.named(Material.ARROW, "§eDock"));
            inventory.setItem(CLOSE, MenuKit.named(Material.BARRIER, "§cClose"));
            ChromePage.open(player, inventory, ChromePage.Theme.ISLAND);
        }

        @Override
        public void click(Player player, MenuKit.Holder holder, int slot, ClickType click) {
            IslandHost host = (IslandHost) holder.context();
            if (slot == CLOSE) {
                player.closeInventory();
                return;
            }
            if (slot == BACK) {
                DockMenu.this.open(player, host);
                return;
            }
            for (int i = 0; i < PROPS.length && decor != null; i++) {
                if (PROPS[i] != slot) {
                    continue;
                }
                List<de.aetherion.guilds.island.IslandDecor.Kind> kinds = de.aetherion.guilds.island.IslandDecor.forSale();
                if (i >= kinds.size()) {
                    return;
                }
                de.aetherion.guilds.island.IslandDecor.Kind kind = kinds.get(i);
                if (click.isRightClick()) {
                    player.closeInventory();
                    decor.preview(player, kind, de.aetherion.guilds.island.IslandDecor.price(kind)
                            + " §8· buy it in the Dock Marks shop");
                    return;
                }
                if (!hosts.canPlace(player, host)) {
                    player.sendMessage(hosts.rankHint(host, "spend Dock Marks"));
                    return;
                }
                if (dock.spendMarks(player, host, kind.price())) {
                    ItemStack item = decor.item(kind, 1);
                    player.getInventory().addItem(item).values()
                            .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
                    player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.1f);
                    player.sendMessage("§a+1 " + kind.name() + " §8(" + kind.price() + " Dock Marks) §7· right-click a block"
                            + " on your island to set it down");
                }
                open(player, host);
                return;
            }
            if (!hosts.canPlace(player, host)) {
                player.sendMessage(hosts.rankHint(host, "spend Dock Marks"));
                return;
            }
            if (slot >= PAINTS && slot < PAINTS + DockService.PAINTS.size()) {
                dock.paint(player, host, DockService.PAINTS.get(slot - PAINTS)[0]);
                open(player, host);
                return;
            }
            if (slot == ROCKETS) {
                dock.buyRockets(player, host);
                open(player, host);
            }
        }
    }
}
