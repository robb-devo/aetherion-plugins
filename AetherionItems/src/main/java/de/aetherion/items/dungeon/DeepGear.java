package de.aetherion.items.dungeon;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.model.Rarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a piece of dungeon gear is: its id ({@code deep_<calling>_<slot>_<rung>}, {@code deep_<kind>_<rung>}, the
 * two signature weapons, the sigils) and what it carries (Core 0-3, one trait, marked or not). Numbers are in
 * {@link DungeonLadder}, names in {@link DeepNames}.
 */
public final class DeepGear {

    public static final String SENTINEL_KEY = "deep_sentinel_key";
    public static final String FROSTBOUND_GLAIVE = "deep_frostbound_glaive";
    /** Floor 3's signature keeps the id it always had; it is not a {@code deep_} item. */
    public static final String ASHEN_KATANA = "ashen_katana";

    private static final Pattern ARMOUR = Pattern.compile("^deep_([a-z]+)_(helmet|chestplate|leggings|boots)_([1-3])$");
    private static final Pattern WEAPON = Pattern.compile("^deep_(maul|bow|sword|staff|wand)_([1-3])$");
    private static final String SIGIL = "deep_sigil_";

    /** The floors' marks, rung 1 to 3. */
    private static final String[] MARK = {"Warden-Marked", "Rime-Marked", "Ash-Marked"};
    private static final String[] MARK_COLOR = {"§3", "§b", "§6"};

    /**
     * One id, read. Armour has a piece, weapons a weapon kind; a sigil has only its calling. A weapon's calling is
     * the one its kind is made for.
     */
    public record Kind(DungeonCalling calling, DungeonPiece piece, DungeonWeaponKind weapon, int rung,
                       boolean signature, boolean sigil) {
    }

    private DeepGear() {
    }

    public static Kind parse(String itemId) {
        if (itemId == null || !itemId.regionMatches(true, 0, "deep_", 0, 5)) {
            return null;
        }
        String id = itemId.toLowerCase(Locale.ROOT);
        if (id.equals(SENTINEL_KEY)) {
            return new Kind(DungeonCalling.BULWARK, null, DungeonWeaponKind.MAUL, 1, true, false);
        }
        if (id.equals(FROSTBOUND_GLAIVE)) {
            return new Kind(DungeonCalling.VANGUARD, null, DungeonWeaponKind.SWORD, 2, true, false);
        }
        if (id.startsWith(SIGIL)) {
            DungeonCalling calling = DungeonCalling.fromId(id.substring(SIGIL.length()));
            return calling == null ? null : new Kind(calling, null, null, 0, false, true);
        }
        Matcher weapon = WEAPON.matcher(id);
        if (weapon.matches()) {
            DungeonWeaponKind kind = DungeonWeaponKind.fromId(weapon.group(1));
            return new Kind(kind.calling(), null, kind, Integer.parseInt(weapon.group(2)), false, false);
        }
        Matcher armour = ARMOUR.matcher(id);
        if (armour.matches()) {
            DungeonCalling calling = DungeonCalling.fromId(armour.group(1));
            DungeonPiece piece = DungeonPiece.fromItemId("_" + armour.group(2));
            if (calling != null && piece != null) {
                return new Kind(calling, piece, null, Integer.parseInt(armour.group(3)), false, false);
            }
        }
        return null;
    }

    /** A piece of dungeon gear: armour, weapon or signature weapon. Not a sigil. */
    public static boolean isGear(String itemId) {
        Kind kind = parse(itemId);
        return kind != null && !kind.sigil();
    }

    public static boolean isSigil(String itemId) {
        Kind kind = parse(itemId);
        return kind != null && kind.sigil();
    }

    /** Armour counts in its own slot, a weapon in the main hand; nowhere else. */
    public static boolean fits(Kind kind, de.aetherion.items.manager.EquippedGear.Slot slot) {
        if (kind == null || kind.sigil() || slot == null) {
            return false;
        }
        if (kind.piece() == null) {
            return slot == de.aetherion.items.manager.EquippedGear.Slot.MAIN_HAND;
        }
        return switch (kind.piece()) {
            case HELMET -> slot == de.aetherion.items.manager.EquippedGear.Slot.HELMET;
            case CHESTPLATE -> slot == de.aetherion.items.manager.EquippedGear.Slot.CHESTPLATE;
            case LEGGINGS -> slot == de.aetherion.items.manager.EquippedGear.Slot.LEGGINGS;
            case BOOTS -> slot == de.aetherion.items.manager.EquippedGear.Slot.BOOTS;
        };
    }

    /** Every gear id there is: 60 armour, 15 weapons, the two signature weapons. */
    public static List<String> gearIds() {
        List<String> ids = new ArrayList<>();
        for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
            for (DungeonCalling calling : DungeonCalling.values()) {
                for (DungeonPiece piece : DungeonPiece.values()) {
                    ids.add(calling.itemId(piece, rung));
                }
            }
            for (DungeonWeaponKind kind : DungeonWeaponKind.values()) {
                ids.add(kind.itemId(rung));
            }
        }
        ids.add(SENTINEL_KEY);
        ids.add(FROSTBOUND_GLAIVE);
        return ids;
    }

    public static Rarity rarity(int rung) {
        return switch (DungeonLadder.rung(rung)) {
            case 1 -> Rarity.RARE;
            case 2 -> Rarity.EPIC;
            default -> Rarity.LEGENDARY;
        };
    }

    // ------------------------------------------------------------------ what a piece carries

    public static int core(ItemMeta meta) {
        Integer tier = meta == null ? null
                : meta.getPersistentDataContainer().get(ItemKeys.dungeonCoreTier(), PersistentDataType.INTEGER);
        return tier == null ? 0 : Math.max(0, Math.min(DungeonLadder.MAX_CORE, tier));
    }

    public static DeepTrait trait(ItemMeta meta) {
        return meta == null ? null
                : DeepTrait.fromId(meta.getPersistentDataContainer().get(traitKey(), PersistentDataType.STRING));
    }

    public static void setTrait(ItemMeta meta, DeepTrait trait) {
        if (meta == null || trait == null) {
            return;
        }
        meta.getPersistentDataContainer().set(traitKey(), PersistentDataType.STRING, trait.id());
    }

    public static boolean marked(ItemMeta meta) {
        Byte flag = meta == null ? null : meta.getPersistentDataContainer().get(markKey(), PersistentDataType.BYTE);
        return flag != null && flag == 1;
    }

    public static void setMarked(ItemMeta meta, boolean marked) {
        if (meta != null) {
            meta.getPersistentDataContainer().set(markKey(), PersistentDataType.BYTE, (byte) (marked ? 1 : 0));
        }
    }

    /** How often this piece's trait was rolled again at the gear station. */
    public static int rerolls(ItemMeta meta) {
        Integer rolls = meta == null ? null
                : meta.getPersistentDataContainer().get(rerollKey(), PersistentDataType.INTEGER);
        return rolls == null ? 0 : Math.max(0, rolls);
    }

    public static void setRerolls(ItemMeta meta, int rolls) {
        if (meta != null) {
            meta.getPersistentDataContainer().set(rerollKey(), PersistentDataType.INTEGER, Math.max(0, rolls));
        }
    }

    public static DeepTrait trait(ItemStack item) {
        return item == null || !item.hasItemMeta() ? null : trait(item.getItemMeta());
    }

    public static boolean marked(ItemStack item) {
        return item != null && item.hasItemMeta() && marked(item.getItemMeta());
    }

    /** Carries everything a piece holds over to another piece (recast): Core, mark, reroll count. Not the trait. */
    public static void copyState(ItemMeta from, ItemMeta to) {
        if (from == null || to == null) {
            return;
        }
        PersistentDataContainer pdc = to.getPersistentDataContainer();
        pdc.set(ItemKeys.dungeonCoreTier(), PersistentDataType.INTEGER, core(from));
        setMarked(to, marked(from));
        setRerolls(to, rerolls(from));
    }

    // ------------------------------------------------------------------ marks and looks

    /** The floor's mark, plain: Warden-Marked, Rime-Marked, Ash-Marked. */
    public static String markName(int rung) {
        return MARK[DungeonLadder.rung(rung) - 1];
    }

    public static String markColor(int rung) {
        return MARK_COLOR[DungeonLadder.rung(rung) - 1];
    }

    /** The mark's own tooltip line. */
    public static String markLine(int rung) {
        return markColor(rung) + "✦ " + markName(rung) + " §8· its trait counts double";
    }

    public static boolean isMarkLine(String line) {
        if (line == null) {
            return false;
        }
        for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
            if (line.equals(markLine(rung))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The trim a piece of dungeon armour wears: the calling's pattern in the floor's metal; a marked piece wears
     * Silence. Null for anything that is not dungeon armour.
     */
    public static ArmorTrim trimFor(String itemId, ItemMeta meta) {
        Kind kind = parse(itemId);
        if (kind == null || kind.piece() == null) {
            return null;
        }
        TrimMaterial material = switch (kind.rung()) {
            case 1 -> switch (kind.calling()) {
                case BULWARK -> TrimMaterial.NETHERITE;
                case SHADE -> TrimMaterial.AMETHYST;
                case VANGUARD -> TrimMaterial.REDSTONE;
                case SANCTUARY -> TrimMaterial.QUARTZ;
                case SPIRITBIND -> TrimMaterial.DIAMOND;
            };
            case 2 -> TrimMaterial.DIAMOND;
            default -> TrimMaterial.COPPER;
        };
        if (marked(meta)) {
            return new ArmorTrim(material, TrimPattern.SILENCE);
        }
        return new ArmorTrim(material, switch (kind.calling()) {
            case BULWARK -> TrimPattern.WARD;
            case SHADE -> TrimPattern.EYE;
            case VANGUARD -> TrimPattern.BOLT;
            case SANCTUARY -> TrimPattern.FLOW;
            case SPIRITBIND -> TrimPattern.WAYFINDER;
        });
    }

    private static org.bukkit.NamespacedKey traitKey() {
        return ItemKeys.key("deep_trait");
    }

    private static org.bukkit.NamespacedKey markKey() {
        return ItemKeys.key("deep_mark");
    }

    private static org.bukkit.NamespacedKey rerollKey() {
        return ItemKeys.key("deep_rerolls");
    }
}
