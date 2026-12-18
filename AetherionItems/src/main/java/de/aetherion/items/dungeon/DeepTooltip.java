package de.aetherion.items.dungeon;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.item.ItemLore;
import de.aetherion.items.item.LoreLayout;
import de.aetherion.items.manager.EquippedGear;
import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.model.ItemStats;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * The tooltip of dungeon gear, in English, for the module's tooltip pipeline (layout and German follow there).
 *
 * <p>One stat block with the values that count where the reader stands, the story line, the calling and what its
 * rank does, then the piece's own state: trait (doubled on a marked piece), Core pips, and one line with what the
 * piece is worth in the other place ("In the Deep" read on the surface, "On the surface" read in a run). Surface
 * gear read inside a run gets one line: it counts as the entry line.
 */
public final class DeepTooltip {

    public static final String ENTRY_NOTE = "§8In the Deep this counts as the entry line.";

    private static final String INSIDE_LABEL = "§8In the Deep: §7";
    private static final String OUTSIDE_LABEL = "§8On the surface: §7";
    private static final String[] ROMAN = {"I", "II", "III", "IV"};

    /** Where the reader of the tooltips written on this thread stands: in a run or not. Null: not known. */
    private static final ThreadLocal<Boolean> PLACE = new ThreadLocal<>();

    private DeepTooltip() {
    }

    /** Sets where the reader stands and returns what was set before (give it back when done). */
    public static Boolean place(Boolean inside) {
        Boolean before = PLACE.get();
        if (inside == null) {
            PLACE.remove();
        } else {
            PLACE.set(inside);
        }
        return before;
    }

    /** Inside a run for the open view; without one, where the item was last read. */
    static boolean inside(ItemMeta meta) {
        Boolean view = PLACE.get();
        if (view != null) {
            return view;
        }
        Byte tag = meta.getPersistentDataContainer().get(viewKey(), PersistentDataType.BYTE);
        return tag != null && tag == 1;
    }

    // ------------------------------------------------------------------ dungeon gear

    /** Name, glint and the whole English lore of a piece of dungeon gear or a sigil. */
    public static void write(ItemMeta meta, String itemId) {
        DeepGear.Kind kind = DeepGear.parse(itemId);
        if (meta == null || kind == null) {
            return;
        }
        if (kind.sigil()) {
            meta.setLore(sigilLines(kind.calling(), DeepItems.sigilRank(meta)));
            return;
        }
        boolean inside = inside(meta);
        meta.getPersistentDataContainer().set(viewKey(), PersistentDataType.BYTE, (byte) (inside ? 1 : 0));
        boolean marked = DeepGear.marked(meta);
        String name = DeepNames.name(itemId);
        meta.setDisplayName(DeepGear.rarity(kind.rung()).getChatColor()
                + (marked ? DeepGear.markName(kind.rung()) + " " : "") + name);
        meta.setEnchantmentGlintOverride(marked ? Boolean.TRUE : null);
        meta.setLore(lines(itemId, kind, DeepGear.core(meta), DeepGear.trait(meta), marked, inside));
    }

    /** The English lore of a piece, before layout. */
    public static List<String> lines(String itemId, DeepGear.Kind kind, int core, DeepTrait trait, boolean marked,
                                     boolean inside) {
        DungeonLadder.Line base = DungeonLadder.base(itemId);
        List<String> lore = new ArrayList<>();
        if (marked) {
            lore.add(DeepGear.markLine(kind.rung()));
        }
        for (ItemLore.StatLine stat : ItemLore.StatLine.values()) {
            double value = DungeonLadder.counted(base, stat.capability(), kind.rung(), core, trait, marked, inside);
            if (value > 0.0) {
                lore.add(stat.line(value));
            }
        }
        lore.add("");
        String story = DeepNames.line(itemId);
        if (story != null) {
            lore.addAll(LoreLayout.wrap(LoreLayout.FLAVOR + story));
        }
        lore.add(LoreLayout.ORIGIN + "Floor " + ROMAN[kind.rung() - 1] + " · " + DeepNames.floor(kind.rung()));
        lore.add("");
        lore.add("§6✦ " + kind.calling().display() + " §8· " + DeepNames.set(kind.calling(), kind.rung()) + " Set");
        if (kind.piece() == DungeonPiece.CHESTPLATE) {
            // the chestplate decides the calling: its ability is used from here, no slot of its own (Robb 2026-12-18)
            lore.add("§6✦ " + Callings.ability(kind.calling(), false) + " §8· §eSneak + F §7in a run");
        }
        lore.addAll(Callings.tooltip(kind.calling()));
        lore.add(Callings.rankLine());
        lore.add("");
        if (trait != null) {
            lore.add(traitLine(trait, kind.rung(), marked));
        }
        lore.add(coreLine(core));
        String other = summary(base, kind.rung(), core, trait, marked, !inside);
        if (!other.isEmpty()) {
            lore.add((inside ? OUTSIDE_LABEL : INSIDE_LABEL) + other);
        }
        return lore;
    }

    /** {@code Trait: Vigor · +4 Health}; the number is what counts on this piece (doubled when marked). */
    public static String traitLine(DeepTrait trait, int rung, boolean marked) {
        String size = ItemLore.formatStat(DungeonLadder.traitSize(trait, rung, marked));
        String effect = switch (trait) {
            case VIGOR -> "+" + size + " Health";
            case GUARD -> "+" + size + " Defense";
            case EDGE -> "+" + size + " Damage";
            case KEEN -> "+" + size + "% Crit Chance";
            case CRUEL -> "+" + size + "% Crit Damage";
            case SWIFT -> "+" + size + "% Speed";
            case ECHO -> "calling ability " + size + "% faster";
            case LEECH -> size + "% of damage heals you";
        };
        return "§dTrait: §f" + trait.display() + " §8· §7" + effect;
    }

    public static String coreLine(int core) {
        if (core <= 0) {
            return "§8Core: ◇◇◇ · takes Dungeon Cores I to III";
        }
        return "§dCore: §f" + "◆".repeat(core) + "§8" + "◇".repeat(DungeonLadder.MAX_CORE - core) + " §7+"
                + ItemLore.formatStat(DungeonLadder.coreLift(core) * 100.0) + "% on every stat";
    }

    private static String summary(DungeonLadder.Line base, int rung, int core, DeepTrait trait, boolean marked,
                                  boolean inside) {
        StringBuilder out = new StringBuilder();
        ItemLore.StatLine[] shown = {ItemLore.StatLine.DAMAGE, ItemLore.StatLine.HEALTH, ItemLore.StatLine.DEFENSE};
        String[] icons = {"⚔", "❤", "🛡"};
        for (int i = 0; i < shown.length; i++) {
            double value = DungeonLadder.counted(base, shown[i].capability(), rung, core, trait, marked, inside);
            if (value <= 0.0) {
                continue;
            }
            if (out.length() > 0) {
                out.append(" · ");
            }
            // one decimal: the row is a glance at the other place, the stat block above carries the exact numbers
            out.append(icons[i]).append(' ').append(ItemLore.formatStat(Math.round(value * 10.0) / 10.0));
        }
        return out.toString();
    }

    // ------------------------------------------------------------------ sigils

    /** The sigil's lore: what a right-click casts and how strong it is at the wearer's rank. */
    public static List<String> sigilLines(DungeonCalling calling, int rank) {
        List<String> lore = new ArrayList<>();
        lore.add("§6✦ " + Callings.ability(calling, false) + " §8· §eRight-click");
        lore.addAll(Callings.tooltip(calling));
        lore.add("");
        int safe = Math.max(1, Math.min(Callings.MAX_RANK, rank));
        lore.add("§dRank " + ROMAN[safe - 1] + " §8· §7ability at " + Callings.pct(Callings.strength(safe)) + "%");
        lore.add("§8Bound to the ninth slot for the run.");
        return lore;
    }

    // ------------------------------------------------------------------ surface gear inside a run

    /**
     * Surface gear read inside a run: one line when the entry line levels it. The stat block stays the piece's own;
     * the line is dropped again on the surface.
     */
    public static void note(ItemMeta meta, String itemId, Material type, ItemStats stats) {
        if (meta == null || meta.getLore() == null) {
            return;
        }
        List<String> lore = new ArrayList<>(meta.getLore());
        boolean had = lore.removeIf(ENTRY_NOTE::equals);
        boolean wanted = false; // no entry line any more: surface gear counts as it is in the Deep
        if (wanted) {
            lore.add(ENTRY_NOTE);
        }
        if (had || wanted) {
            meta.setLore(lore);
        }
    }

    /** True when at least one stat of this surface piece is over the entry line of the slot it goes in. */
    static boolean levelled(String itemId, Material type, ItemStats stats) {
        if (stats == null || type == null || DeepGear.parse(itemId) != null || DungeonLadder.countsInFull(itemId)) {
            return false;
        }
        EquippedGear.Slot slot = slotOf(type);
        DungeonLadder.Line entry = DungeonLadder.entry(slot);
        for (ItemLore.StatLine stat : ItemLore.StatLine.values()) {
            ItemCapability capability = stat.capability();
            if (DungeonLadder.capped(capability) && stat.value(stats) > entry.get(capability) + 1.0e-9) {
                return true;
            }
        }
        return false;
    }

    private static EquippedGear.Slot slotOf(Material type) {
        EquipmentSlot slot = type.isItem() ? type.getEquipmentSlot() : EquipmentSlot.HAND;
        return switch (slot) {
            case HEAD -> EquippedGear.Slot.HELMET;
            case CHEST -> EquippedGear.Slot.CHESTPLATE;
            case LEGS -> EquippedGear.Slot.LEGGINGS;
            case FEET -> EquippedGear.Slot.BOOTS;
            default -> EquippedGear.Slot.MAIN_HAND;
        };
    }

    private static org.bukkit.NamespacedKey viewKey() {
        return ItemKeys.key("deep_view");
    }
}
