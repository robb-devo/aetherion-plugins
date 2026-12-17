package de.aetherion.mining.lullveins;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Lullveins items: Lullsplitter (what the Heart sheds at the end of a Resonance Run), the four drill modules, and the
 * Lullbohrer itself. The drill keeps its parts on the item (PDC), so it is one item that grows, never a pile of parts.
 * Public only for {@link #drillLook}: the Shabby Mine's driller on the main island holds the drill's look too.
 */
public final class LullItems {

    /** A drill module: found in the Heart's shards, fitted at the Kernschmiede. */
    enum Module {
        GLUTKERN("glutkern", Material.MAGMA_CREAM, "§6", "Ember Core", "Glutkern",
                "+40 Mining Fortune", "+40 Bergbau-Glück"),
        HIMMELSLINSE("himmelslinse", Material.ECHO_SHARD, "§b", "Sky Lens", "Himmelslinse",
                "Tuning voices drop 50% more often", "Stimmkristalle fallen 50% öfter"),
        KOMPRESSOR("kompressor", Material.HEAVY_CORE, "§7", "Compressor", "Kompressor",
                "Vein Burst costs 30 instead of 50 Resonance", "Aderstoß kostet 30 statt 50 Resonanz"),
        FUNKENFAENGER("funkenfaenger", Material.BLAZE_POWDER, "§e", "Spark Catcher", "Funkenfänger",
                "Twice the Resonance per ore", "Doppelte Resonanz pro Erz");

        final String id;
        final Material icon;
        final String color;
        final String nameEn;
        final String nameDe;
        final String effectEn;
        final String effectDe;

        Module(String id, Material icon, String color, String nameEn, String nameDe, String effectEn, String effectDe) {
            this.id = id;
            this.icon = icon;
            this.color = color;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
            this.effectEn = effectEn;
            this.effectDe = effectDe;
        }

        String name(boolean de) {
            return de ? nameDe : nameEn;
        }

        String effect(boolean de) {
            return de ? effectDe : effectEn;
        }

        static Module byId(String id) {
            if (id == null) {
                return null;
            }
            for (Module m : values()) {
                if (m.id.equalsIgnoreCase(id)) {
                    return m;
                }
            }
            return null;
        }
    }

    /** What the drill is built from. {@code mods} holds module ids ("" = empty slot). */
    record Drill(int head, int motor, int tank, String mod1, String mod2, int resonance) {
        boolean has(Module module) {
            return module.id.equals(mod1) || module.id.equals(mod2);
        }

        int slots() {
            return head >= 5 ? 2 : head >= 3 ? 1 : 0;
        }

        double power() {
            return HEAD_POWER[Math.max(1, Math.min(head, HEAD_POWER.length - 1))];
        }

        double fortune() {
            return HEAD_FORTUNE[Math.max(1, Math.min(head, HEAD_FORTUNE.length - 1))] + (has(Module.GLUTKERN) ? 40.0 : 0.0);
        }

        /** Extra break speed as a fraction (0.15 = 15% faster). */
        double speed() {
            return MOTOR_SPEED[Math.max(0, Math.min(motor, MOTOR_SPEED.length - 1))];
        }

        int capacity() {
            return TANK_CAPACITY[Math.max(0, Math.min(tank, TANK_CAPACITY.length - 1))];
        }

        /** How many ore blocks one Vein Burst takes. */
        int burst() {
            return TANK_BURST[Math.max(0, Math.min(tank, TANK_BURST.length - 1))];
        }

        int burstCost() {
            return has(Module.KOMPRESSOR) ? 30 : 50;
        }
    }

    /** Head I..V: Mining Power (index 0 unused). Heaven's prize needs 160, Hell's debris 250, netherite blocks 320. */
    static final double[] HEAD_POWER = {0, 110, 150, 200, 260, 330};
    static final double[] HEAD_FORTUNE = {0, 20, 35, 50, 70, 90};
    /** Motor 0..IV. */
    static final double[] MOTOR_SPEED = {0.0, 0.15, 0.30, 0.50, 0.75};
    /** Tank 0..III: Resonance capacity and how far a Vein Burst reaches. Tank 0 has no Vein Burst. */
    static final int[] TANK_CAPACITY = {0, 100, 200, 400};
    static final int[] TANK_BURST = {0, 6, 10, 16};

    static final String[] ROMAN = {"0", "I", "II", "III", "IV", "V"};

    /**
     * The drill's own look: CustomModelData on minecraft:netherite_pickaxe, drawn by
     * AetherionItems/tools/gen_lull_items.py. Without the pack it stays a netherite pickaxe.
     */
    static final int CMD_DRILL = 8601;

    /** Gives a menu icon (or the drill itself, or a driller's hand) the drill's look. */
    public static ItemStack drillLook(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(CMD_DRILL);
        item.setItemMeta(meta);
        return item;
    }

    private final NamespacedKey kind;
    private final NamespacedKey head;
    private final NamespacedKey motor;
    private final NamespacedKey tank;
    private final NamespacedKey mod1;
    private final NamespacedKey mod2;
    private final NamespacedKey resonance;
    /** The language an item's name and lore were written in ("de" / "en"), see {@link #inLanguage}. */
    private final NamespacedKey lang;

    LullItems(Plugin plugin) {
        this.kind = new NamespacedKey(plugin, "lull_item");
        this.head = new NamespacedKey(plugin, "lull_drill_head");
        this.motor = new NamespacedKey(plugin, "lull_drill_motor");
        this.tank = new NamespacedKey(plugin, "lull_drill_tank");
        this.mod1 = new NamespacedKey(plugin, "lull_drill_mod1");
        this.mod2 = new NamespacedKey(plugin, "lull_drill_mod2");
        this.resonance = new NamespacedKey(plugin, "lull_drill_resonance");
        this.lang = new NamespacedKey(plugin, "lull_lang");
    }

    /**
     * The mark of an item's wording: the language and the wording's version. A new version makes {@link #speak}
     * rewrite what players already carry, so old and new splinters read (and stack) the same.
     */
    private static String written(boolean de) {
        return (de ? "de" : "en") + "2";
    }

    /**
     * The same item written in the reader's language, or null when it is not a Lullveins item or already reads
     * right. Names and lore are written once, in the language of whoever earned the item; a splinter a German
     * player dropped must not read German in an English player's hand (2026-12-03, David's playtest).
     */
    ItemStack inLanguage(ItemStack item, boolean de) {
        String k = kindOf(item);
        if (k == null) {
            return null;
        }
        ItemMeta carried = item.getItemMeta();
        String has = carried.getPersistentDataContainer().get(lang, PersistentDataType.STRING);
        // a drill forged before it had its own look is redrawn too
        boolean plain = k.equals("drill") && !(carried.hasCustomModelData() && carried.getCustomModelData() == CMD_DRILL);
        if (written(de).equals(has) && !plain) {
            return null;
        }
        if (k.equals("splinter")) {
            return splinters(item.getAmount(), de);
        }
        if (k.equals("drill")) {
            ItemStack copy = item.clone();
            refresh(copy, de);
            return copy;
        }
        Module m = moduleOf(item);
        return m == null ? null : module(m, de);
    }

    /** Rewrites every Lullveins item this player carries into their language. */
    void speak(Player player) {
        boolean de = LullText.de(player);
        PlayerInventory inv = player.getInventory();
        for (int slot = 0; slot < inv.getSize(); slot++) {
            ItemStack fresh = inLanguage(inv.getItem(slot), de);
            if (fresh != null) {
                inv.setItem(slot, fresh);
            }
        }
    }

    // ── Lullsplitter ─────────────────────────────────────────────────────────────────────────────────────────

    ItemStack splinters(int amount, boolean de) {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(LullText.c(de ? "§d§lLullsplitter" : "§d§lLull Splinter").decoration(
                net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        // What it is for comes first (2026-12-03, Robb: every item says its use on the item).
        meta.lore(lore(de
                ? List.of("§8Lullveins · Währung der Kernschmiede", "",
                "§7Bezahlt jedes Teil deines §bLullbohrers§7:",
                "§7Kopf, Motor und Tank bei §6Meister Gorm",
                "§7(Kernring, Süden).", "",
                "§8Woher: das Herz läuten, Fundstücke.")
                : List.of("§8Lullveins · the Core Forge's currency", "",
                "§7Pays for every part of your §bLull Drill§7:",
                "§7head, motor and tank at §6Master Gorm's",
                "§7(Core Ring, south).", "",
                "§8From: ringing the Heart, finds.")));
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(kind, PersistentDataType.STRING, "splinter");
        meta.getPersistentDataContainer().set(lang, PersistentDataType.STRING, written(de));
        item.setItemMeta(meta);
        return item;
    }

    boolean isSplinter(ItemStack item) {
        return "splinter".equals(kindOf(item));
    }

    // ── Modules ──────────────────────────────────────────────────────────────────────────────────────────────

    ItemStack module(Module module, boolean de) {
        ItemStack item = new ItemStack(module.icon);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(LullText.c(module.color + "§l" + module.name(de)).decoration(
                net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        meta.lore(lore(de
                ? List.of("§8Lullveins · Bohrer-Modul", "",
                "§a" + module.effect(true), "",
                "§7Kommt in einen Modulplatz deines",
                "§bLullbohrers §7(frei ab Kopf III und V).",
                "§7Einbauen und wieder ausbauen:",
                "§6Meister Gorm§7, Kernring, Süden.")
                : List.of("§8Lullveins · drill module", "",
                "§a" + module.effect(false), "",
                "§7Goes into a module slot of your",
                "§bLull Drill §7(open from Head III and V).",
                "§7Fit it and take it out again:",
                "§6Master Gorm§7, Core Ring, south.")));
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(kind, PersistentDataType.STRING, "module:" + module.id);
        meta.getPersistentDataContainer().set(lang, PersistentDataType.STRING, written(de));
        item.setItemMeta(meta);
        return item;
    }

    Module moduleOf(ItemStack item) {
        String k = kindOf(item);
        return k != null && k.startsWith("module:") ? Module.byId(k.substring(7)) : null;
    }

    // ── The drill ────────────────────────────────────────────────────────────────────────────────────────────

    ItemStack newDrill(boolean de) {
        ItemStack item = new ItemStack(Material.NETHERITE_PICKAXE);
        ItemMeta meta = item.getItemMeta();
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ENCHANTS);
        meta.setMaxStackSize(1);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(kind, PersistentDataType.STRING, "drill");
        pdc.set(head, PersistentDataType.INTEGER, 1);
        pdc.set(motor, PersistentDataType.INTEGER, 0);
        pdc.set(tank, PersistentDataType.INTEGER, 0);
        pdc.set(mod1, PersistentDataType.STRING, "");
        pdc.set(mod2, PersistentDataType.STRING, "");
        pdc.set(resonance, PersistentDataType.INTEGER, 0);
        item.setItemMeta(meta);
        refresh(item, de);
        return item;
    }

    boolean isDrill(ItemStack item) {
        return "drill".equals(kindOf(item));
    }

    Drill read(ItemStack item) {
        if (!isDrill(item)) {
            return null;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        return new Drill(
                pdc.getOrDefault(head, PersistentDataType.INTEGER, 1),
                pdc.getOrDefault(motor, PersistentDataType.INTEGER, 0),
                pdc.getOrDefault(tank, PersistentDataType.INTEGER, 0),
                pdc.getOrDefault(mod1, PersistentDataType.STRING, ""),
                pdc.getOrDefault(mod2, PersistentDataType.STRING, ""),
                pdc.getOrDefault(resonance, PersistentDataType.INTEGER, 0));
    }

    /** Writes the drill's parts back and redraws its name and lore. */
    void write(ItemStack item, Drill drill, boolean de) {
        if (!isDrill(item) || drill == null) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(head, PersistentDataType.INTEGER, drill.head());
        pdc.set(motor, PersistentDataType.INTEGER, drill.motor());
        pdc.set(tank, PersistentDataType.INTEGER, drill.tank());
        pdc.set(mod1, PersistentDataType.STRING, drill.mod1() == null ? "" : drill.mod1());
        pdc.set(mod2, PersistentDataType.STRING, drill.mod2() == null ? "" : drill.mod2());
        pdc.set(resonance, PersistentDataType.INTEGER, Math.max(0, Math.min(drill.capacity(), drill.resonance())));
        item.setItemMeta(meta);
        refresh(item, de);
    }

    void refresh(ItemStack item, boolean de) {
        Drill d = read(item);
        if (d == null) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        String stage = ROMAN[Math.max(1, Math.min(5, d.head()))];
        meta.displayName(LullText.c((de ? "§b§lLullbohrer §7" : "§b§lLull Drill §7") + stage).decoration(
                net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        List<String> lines = new ArrayList<>();
        lines.add(de ? "§8Gebaut in der Kernschmiede" : "§8Built at the Core Forge");
        lines.add("");
        lines.add((de ? "§7Bergbau-Kraft: §b" : "§7Mining Power: §b") + (int) d.power());
        lines.add((de ? "§7Bergbau-Glück: §6+" : "§7Mining Fortune: §6+") + (int) d.fortune());
        if (d.motor() > 0) {
            lines.add((de ? "§7Abbau-Tempo: §a+" : "§7Break speed: §a+") + Math.round(d.speed() * 100) + "%");
        }
        lines.add("");
        lines.add((de ? "§7Kopf §f" : "§7Head §f") + ROMAN[d.head()] + (de ? "  §7Motor §f" : "  §7Motor §f")
                + (d.motor() > 0 ? ROMAN[d.motor()] : "–") + (de ? "  §7Tank §f" : "  §7Tank §f")
                + (d.tank() > 0 ? ROMAN[d.tank()] : "–"));
        if (d.tank() > 0) {
            lines.add((de ? "§7Resonanz-Tank: §d" : "§7Resonance tank: §d") + d.capacity());
            lines.add(de ? "§8Schleichen + Rechtsklick auf Erz: §dAderstoß §8(" + d.burstCost() + ", bis " + d.burst() + " Erze)"
                    : "§8Sneak + right-click ore: §dVein Burst §8(" + d.burstCost() + ", up to " + d.burst() + " ores)");
        } else {
            lines.add(de ? "§8Ohne Tank kein Aderstoß." : "§8No tank, no Vein Burst.");
        }
        if (d.slots() > 0) {
            lines.add("");
            lines.add(moduleLine(d.mod1(), de));
            if (d.slots() > 1) {
                lines.add(moduleLine(d.mod2(), de));
            }
        }
        lines.add("");
        lines.add(de ? "§8Resonanz lädt nur in Lullveins." : "§8Resonance only charges in Lullveins.");
        lines.add(de ? "§8Ausbauen: Meister Gorm, mit Lullsplittern." : "§8Upgrade: Master Gorm, with Lull Splinters.");
        meta.lore(lore(lines));
        meta.setCustomModelData(CMD_DRILL);
        meta.getPersistentDataContainer().set(lang, PersistentDataType.STRING, written(de));
        item.setItemMeta(meta);
    }

    private static String moduleLine(String id, boolean de) {
        Module m = Module.byId(id);
        if (m == null) {
            return de ? "§8◇ freier Modulplatz" : "§8◇ empty module slot";
        }
        return m.color + "◆ " + m.name(de) + " §8· §7" + m.effect(de);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────────────────────────────────────

    private String kindOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(kind, PersistentDataType.STRING);
    }

    private static List<net.kyori.adventure.text.Component> lore(List<String> lines) {
        List<net.kyori.adventure.text.Component> out = new ArrayList<>();
        for (String line : lines) {
            out.add(LullText.c(line).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        }
        return out;
    }

    static int count(Player player, Predicate<ItemStack> match) {
        int n = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && match.test(item)) {
                n += item.getAmount();
            }
        }
        return n;
    }

    /** Takes {@code amount} matching items; false (and nothing taken) when there aren't enough. */
    static boolean take(Player player, Predicate<ItemStack> match, int amount) {
        if (amount <= 0) {
            return true;
        }
        if (count(player, match) < amount) {
            return false;
        }
        PlayerInventory inv = player.getInventory();
        ItemStack[] contents = inv.getStorageContents();
        int left = amount;
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || !match.test(item)) {
                continue;
            }
            int use = Math.min(left, item.getAmount());
            item.setAmount(item.getAmount() - use);
            left -= use;
            if (item.getAmount() <= 0) {
                contents[i] = null;
            }
        }
        inv.setStorageContents(contents);
        return true;
    }

    /**
     * Tags Items puts on ordinary drops (where it was mined; the value line's English lore cache and, for German
     * players, its language): they don't make an item special.
     */
    private static final java.util.Set<String> HARMLESS = java.util.Set.of(
            "aetherion:nether_mined", "aetherion:lore_cache", "aetherion:lore_lang");

    /** A plain vanilla material (not a renamed or custom item), so forge costs can't eat a special item. */
    static Predicate<ItemStack> plain(Material material) {
        return item -> {
            if (item.getType() != material) {
                return false;
            }
            if (!item.hasItemMeta()) {
                return true;
            }
            ItemMeta meta = item.getItemMeta();
            return !meta.hasDisplayName()
                    && meta.getPersistentDataContainer().getKeys().stream().allMatch(k -> HARMLESS.contains(k.toString()));
        };
    }

    static String pretty(Material material, boolean de) {
        String en = material.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        if (!de) {
            return Character.toUpperCase(en.charAt(0)) + en.substring(1);
        }
        return switch (material) {
            case DIAMOND -> "Diamant";
            case EMERALD -> "Smaragd";
            case LAPIS_LAZULI -> "Lapislazuli";
            case QUARTZ -> "Netherquarz";
            case GOLD_INGOT -> "Goldbarren";
            case GOLD_NUGGET -> "Goldklumpen";
            case NETHERITE_SCRAP -> "Netheritplatten";
            case NETHERITE_INGOT -> "Netheritbarren";
            default -> Character.toUpperCase(en.charAt(0)) + en.substring(1);
        };
    }
}
