package de.aetherion.farming.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.farming.FarmingSkills;
import de.aetherion.items.economy.CompressedResource;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The two hand-ins of the Farming strand, on the isle itself (Robb 2026-12-09: a skill's road runs straight on its
 * own isle; they were the Larder's in the capital before): three Compressed Wheat for Bram's ovens once Rootsteps is
 * open ({@code wheat_delivery}, FA4), and one Prize Crop for Gus's ledger once Canewater is open ({@code prize_shown},
 * FA5). Clicking the NPC hands it in when the player carries it; otherwise they say what they want, then their desk
 * as always. Amounts and pay in {@code farm-strand} (one table).
 */
public final class IsleDeliveries {

    public static final String WHEAT = "wheat_delivery";
    public static final String PRIZE = "prize_shown";
    private static final long ASK_AGAIN_MS = 45_000L;

    private final FarmIsle isle;
    private final Map<String, Long> asked = new ConcurrentHashMap<>();

    IsleDeliveries(FarmIsle isle) {
        this.isle = isle;
    }

    private ConfigurationSection cfg(String key) {
        ConfigurationSection root = isle.plugin().getConfig().getConfigurationSection("farm-strand." + key);
        return root == null ? new org.bukkit.configuration.MemoryConfiguration() : root;
    }

    public int wheatWanted() {
        return Math.max(1, cfg("wheat-delivery").getInt("amount", 3));
    }

    /** Compressed Wheat in the bag. */
    public int wheatCarried(Player player) {
        return OrderItems.countById(player.getInventory(), compressedWheatId());
    }

    public int prizesCarried(Player player) {
        return OrderItems.countPrizes(player.getInventory(), isle.prizes(), null);
    }

    private static String compressedWheatId() {
        try {
            return CompressedResource.WHEAT.compressedId();
        } catch (LinkageError ex) {
            return "compressed_wheat";
        }
    }

    /** The step is waiting for this player: its terrace is open and it is not done yet. */
    public boolean pending(Player player, String step) {
        if (isle.profiles().of(player).did(step)) {
            return false;
        }
        String terrace = WHEAT.equals(step) ? cfg("wheat-delivery").getString("terrace", "rootsteps")
                : cfg("prize-shown").getString("terrace", "canewater");
        return isle.terraces().opened(player, isle.terraces().byId(terrace));
    }

    /**
     * A click on the NPC that takes this step. True when it was handled here (handed in, or the NPC asked for it);
     * false: the desk opens as always.
     */
    boolean onClick(Player player, IsleRole role) {
        String step = role == IsleRole.BAKER ? WHEAT : role == IsleRole.GRANARY ? PRIZE : null;
        if (step == null || !pending(player, step)) {
            return false;
        }
        boolean ready = WHEAT.equals(step) ? wheatCarried(player) >= wheatWanted() : prizesCarried(player) > 0;
        if (ready) {
            handIn(player, role, step);
            return true;
        }
        String key = player.getUniqueId() + ":" + step;
        long now = System.currentTimeMillis();
        Long last = asked.get(key);
        if (last != null && now - last < ASK_AGAIN_MS) {
            return false;
        }
        asked.put(key, now);
        if (WHEAT.equals(step)) {
            isle.cast().say(player, role, FieldLesson.t(player,
                    "The ovens want " + wheatWanted() + " Compressed Wheat. You've got " + wheatCarried(player)
                            + ". Press your wheat in the Recipe Book and come back.",
                    "Die Öfen wollen " + wheatWanted() + " Compressed Wheat. Du hast " + wheatCarried(player)
                            + ". Press deinen Weizen im Rezeptbuch und komm wieder."));
        } else {
            isle.cast().say(player, role, FieldLesson.t(player,
                    "One Prize Crop for my ledger, that's all I ask. They jump out of a ripe harvest by hand. Grab it quick.",
                    "Eine Preisernte für mein Buch, mehr will ich nicht. Die springt aus einer reifen Ernte von Hand. Schnapp sie dir schnell."));
        }
        return true;
    }

    private void handIn(Player player, IsleRole role, String step) {
        PlayerInventory inventory = player.getInventory();
        ConfigurationSection pay;
        if (WHEAT.equals(step)) {
            OrderItems.takeById(inventory, compressedWheatId(), wheatWanted());
            pay = cfg("wheat-delivery");
        } else {
            int slot = OrderItems.firstPrize(inventory, isle.prizes(), null);
            ItemStack prize = slot < 0 ? null : inventory.getItem(slot);
            if (prize == null) {
                return;
            }
            prize.setAmount(prize.getAmount() - 1);
            inventory.setItem(slot, prize.getAmount() <= 0 ? null : prize);
            pay = cfg("prize-shown");
        }
        long coins = Math.max(0L, pay.getLong("coins", WHEAT.equals(step) ? 400L : 1200L));
        int xp = Math.max(0, pay.getInt("xp", WHEAT.equals(step) ? 150 : 400));
        FarmingSkills.coins(player, coins);
        FarmingSkills.bonus(player, xp);
        isle.profiles().of(player).steps.add(step);
        isle.profiles().markDirty();
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 1.2f);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.5f, 1.2f);
        if (WHEAT.equals(step)) {
            isle.cast().say(player, role, FieldLesson.t(player,
                    "That's proper wheat. The ovens will sing tonight. Canewater's next, up the steps, once you're Farming "
                            + isle.terraces().levelOf("canewater") + ".",
                    "Das ist ordentlicher Weizen. Die Öfen singen heute Nacht. Als Nächstes Canewater, die Treppe hoch, ab Farming "
                            + isle.terraces().levelOf("canewater") + "."));
        } else {
            isle.cast().say(player, role, FieldLesson.t(player,
                    "A real Prize Crop. Into the ledger it goes, with your name. The Springhead's at the top; the mill's waiting.",
                    "Eine echte Preisernte. Ab ins Buch, mit deinem Namen. Ganz oben liegt Springhead; die Mühle wartet."));
        }
        IsleText.note(player, BarChrome.Icon.WHEAT,
                WHEAT.equals(step) ? FieldLesson.t(player, "§6Bram's ovens are fed", "§6Brams Öfen sind satt")
                        : FieldLesson.t(player, "§6In Gus's ledger", "§6In Gus' Buch"),
                NamedTextColor.GOLD, 140,
                "§6+" + IsleText.coins(coins) + " coins §8· §a+" + xp + " Farming EXP");
    }

    void forget(UUID id) {
        String prefix = id.toString();
        asked.keySet().removeIf(key -> key.startsWith(prefix));
    }
}
