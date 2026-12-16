package de.aetherion.items.dungeon;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.DeepAccess;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.item.CustomItem;
import de.aetherion.items.item.LoreLocale;
import de.aetherion.items.manager.ItemManager;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.Random;

/**
 * The Deep's gear side as the other modules see it ({@link DeepAccess}): callings, the ladder's items, Tallies and
 * Core shards, the gear station. Starts everything the Deep's gear needs and takes it down again.
 */
public final class DeepService implements DeepAccess {

    private final ItemManager items;
    private final CustomItem customItem;
    private final DeepLedger ledger;
    private final DeepStation station;
    private final CallingAbilities abilities;

    public DeepService(AetherionItems plugin, ItemManager items, CustomItem customItem) {
        this.items = items;
        this.customItem = customItem;
        this.ledger = new DeepLedger(new File(plugin.getDataFolder(), "deep"), plugin.getLogger());
        this.station = new DeepStation(plugin, items, customItem, ledger);
        this.abilities = new CallingAbilities(plugin, items, customItem.deep());
        plugin.getServer().getPluginManager().registerEvents(new SetWeaponIdentifyMenu(items, customItem), plugin);
        AetherServices.registerPlayerData(ledger);
        AetherServices.registerDeep(this);
    }

    public void shutdown() {
        abilities.shutdown();
        AetherServices.clearDeep(this);
    }

    public DeepLedger ledger() {
        return ledger;
    }

    @Override
    public String calling(Player player) {
        DungeonCalling calling = DeepWear.calling(player, items);
        return calling == null ? null : calling.id();
    }

    @Override
    public int rank(Player player) {
        return DeepWear.rank(player, items);
    }

    @Override
    public int rung(Player player) {
        return DeepWear.rung(player, items);
    }

    @Override
    public ItemStack rollGear(Player player, int floor, Random rng) {
        // a find from a run is read where it was found: in the Deep, in the finder's language
        Boolean before = DeepTooltip.place(Boolean.TRUE);
        try (LoreLocale.Scope ignored = player == null ? LoreLocale.english() : LoreLocale.viewing(player)) {
            DeepTooltip.place(Boolean.TRUE);
            ItemStack piece = customItem.deep().roll(player, floor, rng);
            items.refreshItemLore(piece);
            return piece;
        } finally {
            DeepTooltip.place(before);
        }
    }

    @Override
    public ItemStack signature(int floor) {
        String id = DeepItems.signatureId(floor);
        return DeepGear.ASHEN_KATANA.equals(id) ? customItem.createAshenKatana() : customItem.deep().byId(id);
    }

    @Override
    public ItemStack core(int tier) {
        return switch (DungeonLadder.rung(tier)) {
            case 2 -> customItem.createDungeonCore2();
            case 3 -> customItem.createDungeonCore3();
            default -> customItem.createDungeonCore();
        };
    }

    @Override
    public ItemStack icon(String what) {
        return DeepItems.icon(what);
    }

    @Override
    public long tallies(Player player) {
        return player == null ? 0L : ledger.tallies(player.getUniqueId());
    }

    /** Tallies gained are multiplied by the Dungeon tree's node; Tallies taken (a negative amount) are not. */
    @Override
    public void addTallies(Player player, long amount) {
        if (player == null || amount == 0L) {
            return;
        }
        long counted = amount;
        de.aetherion.items.skill.SkillService skills = AetherionItems.getInstance() == null ? null
                : AetherionItems.getInstance().getSkills();
        if (amount > 0L && skills != null) {
            counted = Math.round(amount * skills.dungeonTallyFactor(player));
        }
        ledger.addTallies(player.getUniqueId(), counted);
    }

    @Override
    public int shards(Player player, int floor) {
        return player == null ? 0 : ledger.shards(player.getUniqueId(), floor);
    }

    @Override
    public void addShards(Player player, int floor, int amount) {
        if (player != null) {
            ledger.addShards(player.getUniqueId(), floor, amount);
        }
    }

    @Override
    public void openStation(Player player) {
        station.open(player);
    }

    @Override
    public void hush(Player player, int ticks) {
        abilities.hush(player, ticks);
    }

    @Override
    public void runStarted(Player player, int floor) {
        abilities.sync(player);
        if (player != null) {
            items.refreshPlayerItems(player);
        }
    }

    @Override
    public void runEnded(Player player) {
        abilities.takeSigil(player);
    }
}
