package de.aetherion.items.dungeon;

import de.aetherion.items.manager.EquippedGear;
import de.aetherion.items.manager.ItemManager;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

/** What a player wears of the Deep: calling, rank, rung, and whether they stand in a run. */
public final class DeepWear {

    private static final EquippedGear.Slot[] ARMOUR = {
            EquippedGear.Slot.HELMET, EquippedGear.Slot.CHESTPLATE, EquippedGear.Slot.LEGGINGS, EquippedGear.Slot.BOOTS};

    private DeepWear() {
    }

    /** A run world: the name the dungeon instances have always had. */
    public static boolean inRun(World world) {
        if (world == null) {
            return false;
        }
        String name = world.getName().toLowerCase(Locale.ROOT);
        return name.startsWith("aedun_") || name.startsWith("ae_dun");
    }

    public static boolean inRun(Player player) {
        return player != null && inRun(player.getWorld());
    }

    /** The calling the chestplate gives, or null. */
    public static DungeonCalling calling(Player player, ItemManager items) {
        if (player == null || items == null) {
            return null;
        }
        DeepGear.Kind chest = DeepGear.parse(EquippedGear.itemId(player, EquippedGear.Slot.CHESTPLATE, items));
        return chest == null || chest.piece() == null ? null : chest.calling();
    }

    /** Armour pieces of the chestplate's calling worn, 0..4. */
    public static int rank(Player player, ItemManager items) {
        DungeonCalling calling = calling(player, items);
        if (calling == null) {
            return 0;
        }
        int pieces = 0;
        for (EquippedGear.Slot slot : ARMOUR) {
            DeepGear.Kind kind = DeepGear.parse(EquippedGear.itemId(player, slot, items));
            if (kind != null && kind.piece() != null && kind.calling() == calling) {
                pieces++;
            }
        }
        return pieces;
    }

    /** The lowest rung of the worn armour (1..3); 0 when a slot is empty or holds a piece from the surface. */
    public static int rung(Player player, ItemManager items) {
        if (player == null || items == null) {
            return 0;
        }
        int lowest = DungeonLadder.RUNGS;
        for (EquippedGear.Slot slot : ARMOUR) {
            DeepGear.Kind kind = DeepGear.parse(EquippedGear.itemId(player, slot, items));
            if (kind == null || kind.piece() == null) {
                return 0;
            }
            lowest = Math.min(lowest, kind.rung());
        }
        return lowest;
    }

    /** True when the player wears or carries that calling's piece of that slot on that rung or a higher one. */
    public static boolean has(Player player, ItemManager items, DungeonCalling calling, DungeonPiece piece, int rung) {
        if (player == null || items == null) {
            return false;
        }
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            DeepGear.Kind kind = DeepGear.parse(items.getItemId(stack));
            if (kind != null && kind.piece() == piece && kind.calling() == calling && kind.rung() >= rung) {
                return true;
            }
        }
        return false;
    }
}
