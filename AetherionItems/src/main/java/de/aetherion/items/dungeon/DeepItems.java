package de.aetherion.items.dungeon;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.item.ArmorAppearance;
import de.aetherion.items.item.ItemPresentation;
import de.aetherion.items.manager.EquippedGear;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.ItemStats;
import de.aetherion.items.model.Rarity;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Makes the Deep's items: the 60 armour pieces, 15 weapons, the two signature weapons, the sigils and the icons
 * that stand for Tallies and Core shards. A piece comes out finished: trait rolled, mark rolled, tooltip written.
 */
public final class DeepItems {

    /** Signature weapons stand right behind the fifteen of the kinds (the third number is the Ashen Katana's). */
    private static final int SENTINEL_KEY_MODEL = DungeonWeaponKind.MODEL_BASE + 15;
    private static final int FROSTBOUND_GLAIVE_MODEL = DungeonWeaponKind.MODEL_BASE + 16;
    /** Sigils (calling order), then the Tally and the three shards, all on a prismarine shard. */
    private static final Material TOKEN = Material.PRISMARINE_SHARD;
    private static final int SIGIL_MODEL_BASE = DungeonCalling.MODEL_BASE + 80;
    private static final int TALLY_MODEL = DungeonCalling.MODEL_BASE + 85;
    private static final int SHARD_MODEL_BASE = TALLY_MODEL;

    /** Ticks between two arrows of a dungeon bow on rung 1, 2, 3 (a weapon's own mechanic, as before). */
    private static final int[] BOW_INTERVAL = {28, 26, 22};

    private final ItemManager items;

    public DeepItems(ItemManager items) {
        this.items = items;
    }

    /** A fresh piece by id (trait and mark rolled), a sigil at rank 1, or null for an id that is none of ours. */
    public ItemStack byId(String itemId) {
        DeepGear.Kind kind = DeepGear.parse(itemId);
        if (kind == null) {
            return null;
        }
        if (kind.sigil()) {
            return sigil(kind.calling(), 1);
        }
        Random rng = ThreadLocalRandom.current();
        return piece(itemId, rollTrait(rng), rng.nextDouble() < DungeonLadder.MARK_CHANCE, 0);
    }

    public static DeepTrait rollTrait(Random rng) {
        DeepTrait[] all = DeepTrait.values();
        return all[rng.nextInt(all.length)];
    }

    /** A piece exactly as given: no roll. */
    public ItemStack piece(String itemId, DeepTrait trait, boolean marked, int core) {
        DeepGear.Kind kind = DeepGear.parse(itemId);
        if (kind == null || kind.sigil()) {
            return null;
        }
        String id = itemId.toLowerCase(Locale.ROOT);
        ItemStack item = new ItemStack(material(kind));
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(ItemKeys.item(), PersistentDataType.STRING, id);
        // The bare inside values, so anything that reads an item's stats without the ladder still sees the piece.
        items.applyItemData(meta, DeepGear.rarity(kind.rung()), stats(DungeonLadder.base(id)));
        pdc.set(ItemKeys.dungeonCoreTier(), PersistentDataType.INTEGER,
                Math.max(0, Math.min(DungeonLadder.MAX_CORE, core)));
        DeepGear.setTrait(meta, trait);
        DeepGear.setMarked(meta, marked);
        meta.setCustomModelData(model(kind));
        mechanics(pdc, kind);
        if (meta instanceof LeatherArmorMeta leather && kind.calling().leatherColor() != null) {
            leather.setColor(kind.calling().leatherColor());
        }
        dress(meta);
        DeepTooltip.write(meta, id);
        ArmorAppearance.apply(meta, id);
        ItemPresentation.polish(meta);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * A drop for this player from a floor: mostly the calling they wear, mostly a slot they lack on that rung, one
     * time in six the calling's weapon. The rule's numbers are {@link DungeonLadder}'s.
     */
    public ItemStack roll(Player player, int floor, Random rng) {
        Random random = rng == null ? ThreadLocalRandom.current() : rng;
        int rung = DungeonLadder.rungOfFloor(floor);
        DungeonCalling worn = DeepWear.calling(player, items);
        DungeonCalling[] callings = DungeonCalling.values();
        DungeonCalling calling = worn != null && random.nextDouble() < DungeonLadder.ROLL_WORN_CALLING
                ? worn
                : callings[random.nextInt(callings.length)];
        String id;
        if (random.nextDouble() < DungeonLadder.ROLL_WEAPON) {
            id = calling.weapon().itemId(rung);
        } else {
            DungeonPiece[] pieces = DungeonPiece.values();
            double[] weight = new double[pieces.length];
            double total = 0.0;
            for (DungeonPiece piece : pieces) {
                weight[piece.ordinal()] = DeepWear.has(player, items, calling, piece, rung)
                        ? 1.0
                        : DungeonLadder.ROLL_LACKING_WEIGHT;
                total += weight[piece.ordinal()];
            }
            double pick = random.nextDouble() * total;
            DungeonPiece chosen = pieces[pieces.length - 1];
            for (DungeonPiece piece : pieces) {
                pick -= weight[piece.ordinal()];
                if (pick < 0.0) {
                    chosen = piece;
                    break;
                }
            }
            id = calling.itemId(chosen, rung);
        }
        return piece(id, rollTrait(random), random.nextDouble() < DungeonLadder.MARK_CHANCE, 0);
    }

    /** The signature weapon id of a floor; the third is the Ashen Katana, which is not made here. */
    public static String signatureId(int floor) {
        return switch (DungeonLadder.rungOfFloor(floor)) {
            case 1 -> DeepGear.SENTINEL_KEY;
            case 2 -> DeepGear.FROSTBOUND_GLAIVE;
            default -> DeepGear.ASHEN_KATANA;
        };
    }

    /** The sigil of a calling at a rank: never a player's own item, it lives in the ninth slot during a run. */
    public ItemStack sigil(DungeonCalling calling, int rank) {
        ItemStack item = new ItemStack(TOKEN);
        ItemMeta meta = item.getItemMeta();
        if (meta == null || calling == null) {
            return item;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(ItemKeys.item(), PersistentDataType.STRING, calling.sigilId());
        pdc.set(rankKey(), PersistentDataType.INTEGER, Math.max(1, Math.min(Callings.MAX_RANK, rank)));
        items.applyItemData(meta, Rarity.RARE, new ItemStats());
        meta.setDisplayName(calling.color() + DeepNames.name(calling.sigilId()));
        meta.setCustomModelData(SIGIL_MODEL_BASE + calling.ordinal());
        meta.setMaxStackSize(1);
        dress(meta);
        DeepTooltip.write(meta, calling.sigilId());
        ItemPresentation.polish(meta);
        item.setItemMeta(meta);
        return item;
    }

    public static int sigilRank(ItemMeta meta) {
        Integer rank = meta == null ? null : meta.getPersistentDataContainer().get(rankKey(), PersistentDataType.INTEGER);
        return rank == null ? 1 : rank;
    }

    /**
     * What stands for a find when a Reliquary opens: {@code tally}, {@code shard_1}..{@code shard_3}. A plain item
     * with a model and no name of its own: whoever shows it writes the line beside it. Null for anything else.
     */
    public static ItemStack icon(String what) {
        if (what == null) {
            return null;
        }
        int model = switch (what.toLowerCase(Locale.ROOT)) {
            case "tally" -> TALLY_MODEL;
            case "shard_1" -> SHARD_MODEL_BASE + 1;
            case "shard_2" -> SHARD_MODEL_BASE + 2;
            case "shard_3" -> SHARD_MODEL_BASE + 3;
            default -> 0;
        };
        if (model == 0) {
            return null;
        }
        ItemStack item = new ItemStack(TOKEN);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(model);
            meta.setHideTooltip(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    // ------------------------------------------------------------------ how a piece is put together

    private static Material material(DeepGear.Kind kind) {
        if (kind.piece() != null) {
            return kind.calling().material(kind.piece());
        }
        if (kind.signature()) {
            return kind.weapon() == DungeonWeaponKind.MAUL ? Material.IRON_AXE : Material.IRON_SWORD;
        }
        return kind.weapon().material(kind.rung());
    }

    /** Custom model number of any gear id (the art list reads this too). */
    public static int model(DeepGear.Kind kind) {
        if (kind.piece() != null) {
            return kind.calling().model(kind.piece(), kind.rung());
        }
        if (kind.signature()) {
            return kind.weapon() == DungeonWeaponKind.MAUL ? SENTINEL_KEY_MODEL : FROSTBOUND_GLAIVE_MODEL;
        }
        return kind.weapon().model(kind.rung());
    }

    /** Material of any gear id. */
    public static Material materialOf(String itemId) {
        DeepGear.Kind kind = DeepGear.parse(itemId);
        return kind == null ? null : kind.sigil() ? TOKEN : material(kind);
    }

    private static ItemStats stats(DungeonLadder.Line line) {
        ItemStats stats = new ItemStats();
        if (line != null) {
            stats.setDamage(line.damage());
            stats.setDefense(line.defense());
            stats.setHealth(line.health());
            stats.setAttackSpread(line.attackSpread());
            stats.setCritChance(line.critChance());
            stats.setCritDamage(line.critDamage());
            stats.setSpeed(line.speed());
        }
        return stats;
    }

    /** Bows shoot without a draw, wands and staffs cast: the weapons' own mechanics, unchanged from before. */
    private static void mechanics(PersistentDataContainer pdc, DeepGear.Kind kind) {
        if (kind.weapon() == null || kind.signature()) {
            return;
        }
        int r = kind.rung() - 1;
        switch (kind.weapon()) {
            case BOW -> {
                pdc.set(ItemKeys.shortbow(), PersistentDataType.BYTE, (byte) 1);
                pdc.set(ItemKeys.shortbowInterval(), PersistentDataType.INTEGER, BOW_INTERVAL[r]);
                pdc.set(ItemKeys.needsAmmo(), PersistentDataType.BYTE, (byte) 1);
            }
            case WAND -> {
                if (kind.rung() >= 3) {
                    wand(pdc, "ember", 32.0, 6_000L, 2.8, 1);
                } else {
                    wand(pdc, "lightning", 30.0, 8_000L, 2.5, 0);
                }
            }
            case STAFF -> {
                if (kind.rung() >= 3) {
                    wand(pdc, "heal", 32.0, 4_000L, 2.8, 0);
                } else {
                    wand(pdc, "heal", 28.0, 5_000L, 2.4, 0);
                }
            }
            default -> {
            }
        }
    }

    private static void wand(PersistentDataContainer pdc, String type, double range, long cooldownMs, double blast,
                             int chain) {
        pdc.set(ItemKeys.wand(), PersistentDataType.BYTE, (byte) 1);
        pdc.set(ItemKeys.wandType(), PersistentDataType.STRING, type);
        pdc.set(ItemKeys.wandRange(), PersistentDataType.DOUBLE, range);
        pdc.set(ItemKeys.wandCooldown(), PersistentDataType.LONG, cooldownMs);
        pdc.set(ItemKeys.wandBlast(), PersistentDataType.DOUBLE, blast);
        pdc.set(ItemKeys.wandChain(), PersistentDataType.INTEGER, chain);
        pdc.set(ItemKeys.wandSlowTicks(), PersistentDataType.INTEGER, 0);
    }

    private static void dress(ItemMeta meta) {
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ENCHANTS,
                ItemFlag.HIDE_DYE, ItemFlag.HIDE_ARMOR_TRIM);
        try {
            meta.addAttributeModifier(Attribute.GENERIC_LUCK, new AttributeModifier(
                    ItemKeys.key("hidden_attribute"), 0, AttributeModifier.Operation.ADD_NUMBER));
        } catch (IllegalArgumentException ignored) {
            // already hidden
        }
    }

    private static org.bukkit.NamespacedKey rankKey() {
        return ItemKeys.key("deep_sigil_rank");
    }
}
