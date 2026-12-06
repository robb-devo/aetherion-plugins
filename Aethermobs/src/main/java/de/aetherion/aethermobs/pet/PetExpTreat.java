package de.aetherion.aethermobs.pet;

import de.aetherion.aethermobs.AetherMobs;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.model.Rarity;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** Farm Millstone pet EXP treats — right-click to feed active pet. */
public final class PetExpTreat implements Listener {

    public static final String ID_T1 = "pet_exp_treat_1";
    public static final String ID_T2 = "pet_exp_treat_2";
    public static final String ID_T3 = "pet_exp_treat_3";
    /**
     * 2026-12-04 (Robb: "erfinde ne art pet item, was wir aus weizen craften. pack das in die aethermobs kategorie,
     * und man soll das einmal herstellen"): the treat a player bakes himself from four ears of wheat. Hob's lesson
     * has it crafted once; it feeds like a small Treat I.
     */
    public static final String ID_BISCUIT = "pet_biscuit";
    public static final long BISCUIT_XP = 120L;
    /** The Pet Biscuit's custom model data on the cookie. */
    public static final int BISCUIT_CMD = 3210;

    private static final NamespacedKey XP_KEY = new NamespacedKey("aethermobs", "pet_exp_amount");

    public static ItemStack create(int tier) {
        int use = Math.max(1, Math.min(3, tier));
        long xp = switch (use) {
            case 2 -> 850L;
            case 3 -> 4200L;
            default -> 180L;
        };
        Rarity rarity = switch (use) {
            case 2 -> Rarity.RARE;
            case 3 -> Rarity.EPIC;
            default -> Rarity.UNCOMMON;
        };
        Material mat = switch (use) {
            case 2 -> Material.GOLDEN_CARROT;
            case 3 -> Material.ENCHANTED_GOLDEN_APPLE;
            default -> Material.APPLE;
        };
        String name = switch (use) {
            case 2 -> "§bPet EXP Treat II";
            case 3 -> "§dPet EXP Treat III";
            default -> "§aPet EXP Treat I";
        };
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(List.of(
                    "§7✦ §" + (use == 3 ? "5EPIC" : use == 2 ? "bRARE" : "aUNCOMMON"),
                    "",
                    "§7Feed your active pet §f+" + xp + " EXP§7.",
                    "§8Crafted from Farm Isle pantry stock.",
                    "",
                    "§eRight-click to use"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.item(), PersistentDataType.STRING, "pet_exp_treat_" + use);
            meta.getPersistentDataContainer().set(ItemKeys.rarity(), PersistentDataType.STRING, rarity.name());
            meta.getPersistentDataContainer().set(XP_KEY, PersistentDataType.LONG, xp);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Four ears of wheat, pressed and baked: the Pet Biscuit (AetherMobs recipes). */
    public static ItemStack biscuit() {
        ItemStack item = new ItemStack(Material.COOKIE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§aPet Biscuit");
            meta.setLore(List.of(
                    "§7✦ §aUNCOMMON",
                    "",
                    "§7Feed your active pet §f+" + BISCUIT_XP + " EXP§7.",
                    "§8Four ears of wheat, baked hard.",
                    "",
                    "§eRight-click to use"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            // its own sprite on the cookie (AetherionItems/tools/gen_pet_biscuit.py, build_served_pack.py)
            meta.setCustomModelData(BISCUIT_CMD);
            meta.getPersistentDataContainer().set(ItemKeys.item(), PersistentDataType.STRING, ID_BISCUIT);
            meta.getPersistentDataContainer().set(ItemKeys.rarity(), PersistentDataType.STRING, Rarity.UNCOMMON.name());
            meta.getPersistentDataContainer().set(XP_KEY, PersistentDataType.LONG, BISCUIT_XP);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static int tierOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(ItemKeys.item(), PersistentDataType.STRING);
        if (id == null) {
            return 0;
        }
        return switch (id.toLowerCase()) {
            case ID_T1, ID_BISCUIT -> 1;
            case ID_T2 -> 2;
            case ID_T3 -> 3;
            default -> 0;
        };
    }

    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        int tier = tierOf(hand);
        if (tier <= 0) {
            return;
        }
        event.setCancelled(true);
        AetherMobs plugin = AetherMobs.getInstance();
        if (plugin == null || plugin.getActivePetManager() == null) {
            player.sendMessage("§cNo pet system.");
            return;
        }
        PetEntity entity = plugin.getActivePetManager().getActivePet(player);
        if (entity == null || entity.getPetInstance() == null) {
            player.sendMessage(de.aetherion.core.exile.Say.t(player,
                    "§cSend a pet out first: Journal, then Pets.", "§cSchick erst ein Pet raus: Journal, dann Pets."));
            return;
        }
        PetInstance pet = entity.getPetInstance();
        Long amount = hand.getItemMeta().getPersistentDataContainer().get(XP_KEY, PersistentDataType.LONG);
        long xp = amount == null ? 180L : amount;
        int previousLevel = pet.getLevel();
        pet.addExperience(xp);
        entity.cheer();
        hand.setAmount(hand.getAmount() - 1);
        String label = pet.getDefinition() == null ? "Pet" : pet.getDefinition().getDisplayName();
        boolean levelled = pet.getLevel() > previousLevel;
        fed(player, label, xp, levelled ? pet.getLevel() : 0);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.45f, 1.5f);
        de.aetherion.core.api.QuestProgressAccess quests = de.aetherion.core.api.AetherServices.quests();
        if (quests != null) {
            try {
                quests.noteUsed(player, "PET_TREAT");
            } catch (RuntimeException ignored) {
                // a quest hook must never undo a treat
            }
        }
        if (pet.getLevel() > previousLevel) {
            entity.updateDisplayName();
            var collection = plugin.getPetCollection(player);
            if (collection != null) {
                plugin.getPetDataManager().save(collection);
            }
        } else {
            plugin.markPetsDirty(player.getUniqueId());
        }
    }

    /** A run of treats: the EXP of the last few seconds added up (player → {sum, level reached, last tick}). */
    private static final java.util.Map<java.util.UUID, long[]> FEEDING = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * What a treat did, off the chat (Robb 2026-12-05: a stack of biscuits filled the chat with "gained +120 EXP"
     * and "reached Level"): one line over the hotbar that adds a run of treats up, and one small note under the
     * compass for a new level (at most one every three seconds; the line names the level meanwhile).
     */
    /** A pet reached a level in normal play (kills, harvests): the same small note, never the chat. */
    public static void levelled(Player player, String label, int newLevel) {
        fed(player, label, 0L, newLevel);
    }

    private static void fed(Player player, String label, long xp, int newLevel) {
        long now = org.bukkit.Bukkit.getCurrentTick();
        long[] run = FEEDING.compute(player.getUniqueId(), (id, old) -> {
            boolean fresh = old == null || now - old[2] > 70L || now < old[2];
            long[] next = fresh ? new long[] {0L, 0L, now, 0L} : old;
            next[0] += xp;
            if (newLevel > 0) {
                next[1] = newLevel;
            }
            next[2] = now;
            return next;
        });
        boolean german = de.aetherion.core.exile.Say.german(player);
        String line = "§a✦ §f" + label + (run[0] > 0 ? " §a+" + run[0] + " EXP" : "")
                + (run[1] > 0 ? (run[0] > 0 ? " §8· " : " ") + "§eLevel " + run[1] : "");
        // top right, as one quiet note that counts up (Robb 2026-12-06: on mmo-r it stood where the vanilla EXP bar
        // was, on mmo-t top right: "ich fand oben rechts besser"); only a HUD that cannot draw notes gets the line
        boolean noted = false;
        try {
            noted = de.aetherion.core.api.HudNotes.tally(player, "pet-exp:" + label,
                    de.aetherion.core.api.BarChrome.Icon.PAW,
                    net.kyori.adventure.text.Component.text(label),
                    net.kyori.adventure.text.format.NamedTextColor.GREEN,
                    java.util.List.of(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                            .deserialize((run[0] > 0 ? "§a+" + run[0] + " EXP" : "")
                                    + (run[1] > 0 ? (run[0] > 0 ? " §8· " : "") + "§eLevel " + run[1] : ""))), 70);
        } catch (RuntimeException | LinkageError ignored) {
            // an older Core
        }
        if (!noted) {
            de.aetherion.core.api.ActionBarLane.show(player,
                    net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(line), 60, 3);
        }
        if (newLevel > 0 && (run[3] == 0L || now - run[3] >= 60L)) {
            run[3] = now;
            boolean shown = false;
            try {
                shown = de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.PAW,
                        net.kyori.adventure.text.Component.text(label + " · Level " + newLevel),
                        net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE,
                        java.util.List.of(net.kyori.adventure.text.Component.text(
                                german ? "Dein Pet ist stärker geworden" : "Your pet has grown stronger",
                                net.kyori.adventure.text.format.NamedTextColor.GRAY)), 70);
            } catch (RuntimeException | LinkageError ignored) {
                // an older Core: the line over the hotbar says it
            }
            if (shown) {
                player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 1.2f);
            }
        }
    }
}
