package de.aetherion.mining.lullveins;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Kernschmiede (Core Forge), Master Gorm's anvil on the Kernring: the one place the Lullbohrer is built and
 * grown. Head I..V (Mining Power, Fortune), Motor I..IV (break speed), Tank I..III (Resonance, Vein Burst), and two
 * module slots (Head III and Head V). Costs: Lull Splinters plus what Heaven and Hell give.
 */
final class LullForge implements Listener {

    record Cost(int splinters, Material m1, int n1, Material m2, int n2) {
    }

    /** Index = the level you buy. Head 1 builds the drill. */
    static final Cost[] HEAD = {
            null,
            new Cost(24, Material.DIAMOND, 32, null, 0),
            new Cost(32, Material.LAPIS_LAZULI, 128, Material.DIAMOND, 32),
            new Cost(48, Material.EMERALD, 32, Material.DIAMOND, 48),
            new Cost(64, Material.EMERALD, 64, Material.DIAMOND, 96),
            new Cost(96, Material.NETHERITE_INGOT, 8, Material.DIAMOND, 128),
    };
    static final Cost[] MOTOR = {
            null,
            new Cost(16, Material.QUARTZ, 64, null, 0),
            new Cost(32, Material.QUARTZ, 128, Material.GOLD_NUGGET, 64),
            new Cost(48, Material.NETHERITE_INGOT, 4, Material.QUARTZ, 128),
            new Cost(64, Material.NETHERITE_INGOT, 12, null, 0),
    };
    static final Cost[] TANK = {
            null,
            new Cost(16, Material.LAPIS_LAZULI, 64, Material.QUARTZ, 64),
            new Cost(32, Material.GOLD_NUGGET, 128, Material.EMERALD, 32),
            new Cost(48, Material.NETHERITE_INGOT, 8, Material.EMERALD, 64),
    };

    private static final int SLOT_DRILL = 13;
    private static final int SLOT_HEAD = 29;
    private static final int SLOT_MOTOR = 31;
    private static final int SLOT_TANK = 33;
    private static final int SLOT_MOD1 = 39;
    private static final int SLOT_MOD2 = 41;
    private static final int SLOT_CLOSE = 49;

    private final Lullveins lv;
    /** Last forge click per player: one double-click must not buy two stages. */
    private final Map<UUID, Long> lastClick = new HashMap<>();

    LullForge(Lullveins lv) {
        this.lv = lv;
    }

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    void open(Player player) {
        boolean de = LullText.de(player);
        Holder holder = new Holder();
        Inventory inv = Bukkit.createInventory(holder, 54, LullText.c(de ? "§8Kernschmiede §7· Meister Gorm" : "§8Core Forge §7· Master Gorm"));
        holder.inventory = inv;
        draw(player, inv);
        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, SoundCategory.PLAYERS, 0.6f, 0.8f);
    }

    private void draw(Player player, Inventory inv) {
        boolean de = LullText.de(player);
        ItemStack pane = icon(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        ItemStack trim = icon(Material.PURPLE_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, i < 9 || i >= 45 ? trim : pane);
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        LullItems.Drill d = lv.items().read(hand);
        int splinters = LullItems.count(player, lv.items()::isSplinter);
        inv.setItem(4, icon(Material.AMETHYST_SHARD, (de ? "§dLullsplitter: §f" : "§dLull Splinters: §f") + splinters,
                List.of(de ? "§7Aus dem Finale eines Resonanzlaufs." : "§7From the finale of a Resonance Run.")));
        inv.setItem(SLOT_CLOSE, icon(Material.BARRIER, de ? "§cSchließen" : "§cClose", List.of()));
        if (d == null) {
            boolean hasOne = false;
            for (ItemStack item : player.getInventory().getStorageContents()) {
                if (lv.items().isDrill(item)) {
                    hasOne = true;
                    break;
                }
            }
            if (hasOne) {
                inv.setItem(SLOT_DRILL, icon(Material.NETHERITE_PICKAXE, de ? "§bNimm deinen Lullbohrer in die Hand" : "§bHold your Lull Drill",
                        List.of(de ? "§7Gorm arbeitet an dem Bohrer in deiner Hand." : "§7Gorm works on the drill in your hand.")));
                return;
            }
            List<String> lore = new ArrayList<>();
            lore.add(de ? "§7Ein Bohrer, der mit dir wächst." : "§7One drill that grows with you.");
            lore.add(de ? "§7Kopf I: §b110 §7Kraft, §6+20 §7Glück" : "§7Head I: §b110 §7power, §6+20 §7fortune");
            lore.add("");
            costLines(player, HEAD[1], lore, de);
            lore.add("");
            lore.add(de ? "§eKlick: schmieden" : "§eClick: forge it");
            inv.setItem(SLOT_DRILL, icon(Material.NETHERITE_PICKAXE, de ? "§b§lLullbohrer schmieden" : "§b§lForge a Lull Drill", lore));
            return;
        }
        inv.setItem(SLOT_DRILL, hand.clone());
        inv.setItem(SLOT_HEAD, part(player, de ? "Kopf" : "Head", Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, d.head(), 5, HEAD,
                level -> (de ? "§7Kraft §b" : "§7Power §b") + (int) LullItems.HEAD_POWER[level] + (de ? " §7· Glück §6+" : " §7· Fortune §6+")
                        + (int) LullItems.HEAD_FORTUNE[level]
                        + (level == 3 ? (de ? " §7· 1. Modulplatz" : " §7· 1st module slot") : "")
                        + (level == 5 ? (de ? " §7· 2. Modulplatz" : " §7· 2nd module slot") : "")));
        inv.setItem(SLOT_MOTOR, part(player, "Motor", Material.PISTON, d.motor(), 4, MOTOR,
                level -> (de ? "§7Abbau-Tempo §a+" : "§7Break speed §a+") + Math.round(LullItems.MOTOR_SPEED[level] * 100) + "%"));
        inv.setItem(SLOT_TANK, part(player, "Tank", Material.RESPAWN_ANCHOR, d.tank(), 3, TANK,
                level -> (de ? "§7Resonanz §d" : "§7Resonance §d") + LullItems.TANK_CAPACITY[level]
                        + (de ? " §7· Aderstoß bis §f" : " §7· Vein Burst up to §f") + LullItems.TANK_BURST[level] + (de ? " §7Erze" : " §7ores")));
        inv.setItem(SLOT_MOD1, moduleSlot(player, d, 1));
        inv.setItem(SLOT_MOD2, moduleSlot(player, d, 2));
    }

    private ItemStack part(Player player, String name, Material material, int level, int max, Cost[] costs,
                           java.util.function.IntFunction<String> effect) {
        boolean de = LullText.de(player);
        List<String> lore = new ArrayList<>();
        lore.add((de ? "§7Stufe: §f" : "§7Stage: §f") + (level > 0 ? LullItems.ROMAN[level] : "–") + "§8/" + LullItems.ROMAN[max]);
        if (level > 0) {
            lore.add(effect.apply(level));
        }
        lore.add("");
        if (level >= max) {
            lore.add(de ? "§aFertig ausgebaut." : "§aFully built.");
        } else {
            lore.add((de ? "§7Nächste Stufe §f" : "§7Next stage §f") + LullItems.ROMAN[level + 1] + "§7:");
            lore.add(effect.apply(level + 1));
            lore.add("");
            costLines(player, costs[level + 1], lore, de);
            lore.add("");
            lore.add(de ? "§eKlick: ausbauen" : "§eClick: upgrade");
        }
        return icon(material, "§b§l" + name + (level > 0 ? " " + LullItems.ROMAN[level] : ""), lore);
    }

    private ItemStack moduleSlot(Player player, LullItems.Drill d, int slot) {
        boolean de = LullText.de(player);
        int unlock = slot == 1 ? 3 : 5;
        if (d.head() < unlock) {
            return icon(Material.BLACK_STAINED_GLASS_PANE, de ? "§8Modulplatz " + slot + " (gesperrt)" : "§8Module slot " + slot + " (locked)",
                    List.of(de ? "§7Öffnet mit Kopf " + LullItems.ROMAN[unlock] + "." : "§7Opens with Head " + LullItems.ROMAN[unlock] + "."));
        }
        LullItems.Module m = LullItems.Module.byId(slot == 1 ? d.mod1() : d.mod2());
        if (m == null) {
            List<String> lore = new ArrayList<>();
            lore.add(de ? "§7Module fallen manchmal aus dem Herz." : "§7Modules sometimes fall from the Heart.");
            lore.add("");
            lore.add(de ? "§eKlick: erstes Modul aus deinem Inventar einbauen" : "§eClick: fit the first module from your inventory");
            return icon(Material.LIGHT_GRAY_STAINED_GLASS_PANE, de ? "§7Freier Modulplatz " + slot : "§7Empty module slot " + slot, lore);
        }
        return icon(m.icon, m.color + "§l" + m.name(de), List.of("§a" + m.effect(de), "",
                de ? "§eKlick: ausbauen (zurück ins Inventar)" : "§eClick: take it out (back to your inventory)"));
    }

    private void costLines(Player player, Cost cost, List<String> lore, boolean de) {
        lore.add(de ? "§7Kosten:" : "§7Cost:");
        int splinters = LullItems.count(player, lv.items()::isSplinter);
        lore.add(mark(splinters >= cost.splinters()) + "§d" + cost.splinters() + (de ? " Lullsplitter" : " Lull Splinters"));
        if (cost.m1() != null) {
            int have = LullItems.count(player, LullItems.plain(cost.m1()));
            lore.add(mark(have >= cost.n1()) + "§f" + cost.n1() + " " + LullItems.pretty(cost.m1(), de));
        }
        if (cost.m2() != null) {
            int have = LullItems.count(player, LullItems.plain(cost.m2()));
            lore.add(mark(have >= cost.n2()) + "§f" + cost.n2() + " " + LullItems.pretty(cost.m2(), de));
        }
    }

    private static String mark(boolean ok) {
        return ok ? "§a✔ " : "§c✘ ";
    }

    private boolean affords(Player player, Cost cost) {
        return LullItems.count(player, lv.items()::isSplinter) >= cost.splinters()
                && (cost.m1() == null || LullItems.count(player, LullItems.plain(cost.m1())) >= cost.n1())
                && (cost.m2() == null || LullItems.count(player, LullItems.plain(cost.m2())) >= cost.n2());
    }

    private void pay(Player player, Cost cost) {
        LullItems.take(player, lv.items()::isSplinter, cost.splinters());
        if (cost.m1() != null) {
            LullItems.take(player, LullItems.plain(cost.m1()), cost.n1());
        }
        if (cost.m2() != null) {
            LullItems.take(player, LullItems.plain(cost.m2()), cost.n2());
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder) || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getInventory()) {
            return;
        }
        // Plain left or right clicks only: shift, number keys, drop and the double-click's extra event buy nothing.
        ClickType click = event.getClick();
        if (click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == SLOT_CLOSE) {
            player.closeInventory();
            return;
        }
        // The second press of a double-click also arrives as a LEFT: 300 ms between two forge clicks.
        long now = System.currentTimeMillis();
        Long before = lastClick.put(player.getUniqueId(), now);
        if (before != null && now - before < 300L) {
            return;
        }
        boolean de = LullText.de(player);
        ItemStack hand = player.getInventory().getItemInMainHand();
        LullItems.Drill d = lv.items().read(hand);
        if (slot == SLOT_DRILL && d == null) {
            for (ItemStack item : player.getInventory().getStorageContents()) {
                if (lv.items().isDrill(item)) {
                    return;
                }
            }
            if (!affords(player, HEAD[1])) {
                deny(player);
                return;
            }
            pay(player, HEAD[1]);
            ItemStack drill = lv.items().newDrill(de);
            Map<Integer, ItemStack> left = player.getInventory().addItem(drill);
            left.values().forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
            forged(player, de ? "§bDein Lullbohrer ist fertig." : "§bYour Lull Drill is ready.");
            lv.cast().gormBark(player, de ? "Da. Halt ihn fest, er zieht nach links." : "There. Hold it tight, it pulls to the left.");
            redraw(player, event.getInventory());
            return;
        }
        if (d == null) {
            return;
        }
        LullItems.Drill next = null;
        if (slot == SLOT_HEAD && d.head() < 5) {
            Cost cost = HEAD[d.head() + 1];
            if (!affords(player, cost)) {
                deny(player);
                return;
            }
            pay(player, cost);
            next = new LullItems.Drill(d.head() + 1, d.motor(), d.tank(), d.mod1(), d.mod2(), 0);
        } else if (slot == SLOT_MOTOR && d.motor() < 4) {
            Cost cost = MOTOR[d.motor() + 1];
            if (!affords(player, cost)) {
                deny(player);
                return;
            }
            pay(player, cost);
            next = new LullItems.Drill(d.head(), d.motor() + 1, d.tank(), d.mod1(), d.mod2(), 0);
        } else if (slot == SLOT_TANK && d.tank() < 3) {
            Cost cost = TANK[d.tank() + 1];
            if (!affords(player, cost)) {
                deny(player);
                return;
            }
            pay(player, cost);
            next = new LullItems.Drill(d.head(), d.motor(), d.tank() + 1, d.mod1(), d.mod2(), 0);
        } else if ((slot == SLOT_MOD1 || slot == SLOT_MOD2) && d.slots() >= (slot == SLOT_MOD1 ? 1 : 2)) {
            next = swapModule(player, d, slot == SLOT_MOD1 ? 1 : 2, de);
            if (next == null) {
                return;
            }
        }
        if (next == null) {
            return;
        }
        // The hand may have changed since the click began: write onto the item that is there now.
        ItemStack inHand = player.getInventory().getItemInMainHand();
        if (!lv.items().isDrill(inHand)) {
            return;
        }
        lv.items().write(inHand, next, de);
        player.getInventory().setItemInMainHand(inHand);
        forged(player, de ? "§bGorm hämmert. §7Der Bohrer summt tiefer." : "§bGorm hammers. §7The drill hums lower.");
        redraw(player, event.getInventory());
    }

    private LullItems.Drill swapModule(Player player, LullItems.Drill d, int slot, boolean de) {
        String current = slot == 1 ? d.mod1() : d.mod2();
        LullItems.Module fitted = LullItems.Module.byId(current);
        if (fitted != null) {
            Map<Integer, ItemStack> left = player.getInventory().addItem(lv.items().module(fitted, de));
            left.values().forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
            return slot == 1
                    ? new LullItems.Drill(d.head(), d.motor(), d.tank(), "", d.mod2(), 0)
                    : new LullItems.Drill(d.head(), d.motor(), d.tank(), d.mod1(), "", 0);
        }
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            LullItems.Module m = lv.items().moduleOf(contents[i]);
            if (m == null || d.has(m)) {
                continue;
            }
            contents[i].setAmount(contents[i].getAmount() - 1);
            if (contents[i].getAmount() <= 0) {
                contents[i] = null;
            }
            player.getInventory().setStorageContents(contents);
            return slot == 1
                    ? new LullItems.Drill(d.head(), d.motor(), d.tank(), m.id, d.mod2(), 0)
                    : new LullItems.Drill(d.head(), d.motor(), d.tank(), d.mod1(), m.id, 0);
        }
        LullText.say(player, "§7No module in your inventory (or it's already fitted).", "§7Kein Modul im Inventar (oder es steckt schon drin).");
        deny(player);
        return null;
    }

    private void forged(Player player, String line) {
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.7f, 0.9f);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 0.8f, 1.3f);
        player.sendMessage(LullText.c(line));
    }

    private void deny(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.7f, 0.6f);
    }

    private void redraw(Player player, Inventory inv) {
        Bukkit.getScheduler().runTask(lv.plugin(), () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory() == inv) {
                draw(player, inv);
            }
        });
    }

    /** Closes every open forge window (on shutdown the click guard goes away with the listener). */
    void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Holder) {
                player.closeInventory();
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            lastClick.remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClick.remove(event.getPlayer().getUniqueId());
    }

    private static ItemStack icon(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(LullText.c(name).decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(LullText.c(line).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lines);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }
}
