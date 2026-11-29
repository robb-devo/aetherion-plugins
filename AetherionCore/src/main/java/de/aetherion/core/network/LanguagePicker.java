package de.aetherion.core.network;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.LangAccess;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * The language question the network asks once (2026-11-29, Robb): the first time somebody arrives, on the hub,
 * before anything else. The answer goes to {@link NetworkLang} and holds on every server, so the game servers
 * never ask again. Same look as the old picker of the quests: the two flags, English left and Deutsch right, the explanation in
 * both languages in the middle; closing it without a choice brings it back once more, then the player is left
 * alone (English until they pick with {@code /language} on a game server).
 *
 * <p>On every server it also re-reads the player's choice on join (another server may have changed it). Only where
 * {@code network.language-picker} is on (default: the hub) does it ask. Where no plugin serves the language (the
 * hub has no AetherionQuests), Core reads it from here.
 */
public final class LanguagePicker implements Listener {

    public static final String TITLE = "§8Language / Sprache";
    private static final int SLOT_DE = 15;
    private static final int SLOT_EN = 11;
    private static final int SLOT_INFO = 13;
    /** the pack's own pixel flags on paper (JournalIcon FLAG_DE / FLAG_EN) */
    private static final int FLAG_DE = 7825;
    private static final int FLAG_EN = 7826;

    private final JavaPlugin plugin;
    private final boolean asks;
    private final java.util.Map<java.util.UUID, Integer> reopened = new java.util.concurrent.ConcurrentHashMap<>();

    private LanguagePicker(JavaPlugin plugin, boolean asks) {
        this.plugin = plugin;
        this.asks = asks;
    }

    /** Called by Core on enable, after {@link NetworkLang#init}. */
    public static void start(JavaPlugin core, String thisServer) {
        boolean asks = core.getConfig().getBoolean("network.language-picker", ServerNames.isHub(thisServer));
        LanguagePicker picker = new LanguagePicker(core, asks && NetworkLang.available());
        Bukkit.getPluginManager().registerEvents(picker, core);
        // where nothing else serves the language (the hub), the network's choice does; AetherionQuests replaces
        // this with its own on the game servers (it enables after Core)
        if (AetherServices.lang() == null && NetworkLang.available()) {
            AetherServices.registerLang(new LangAccess() {
                @Override
                public boolean german(Player player) {
                    return player != null && "de".equals(NetworkLang.get(player.getUniqueId()));
                }
            });
        }
        if (picker.asks) {
            core.getLogger().info("Network language: asked once on this server, kept for the whole network.");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        NetworkLang.refresh(player.getUniqueId());
        if (!asks) {
            return;
        }
        // after the join title and the welcome lines
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && NetworkLang.get(player.getUniqueId()) == null) {
                open(player);
            }
        }, 50L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        reopened.remove(event.getPlayer().getUniqueId());
    }

    public static void open(Player player) {
        Inventory inventory = Bukkit.createInventory(new Holder(), 27, TITLE);
        ItemStack pane = ChromePage.spacer();
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, pane);
        }
        inventory.setItem(SLOT_INFO, item(Material.BOOK, 0,
                "§fSprache §8· §fLanguage",
                "§7Wähle deine Sprache für das ganze Netzwerk.",
                "§7Choose your language for the whole network.",
                "",
                "§a◀ English   §8·   §6Deutsch ▶",
                "",
                "§8Später ändern: §7/sprache",
                "§8Change it later: §7/language"));
        inventory.setItem(SLOT_DE, item(Material.PAPER, FLAG_DE,
                "§6§lDeutsch",
                "§7Quests, Hinweise und Menüs auf Deutsch.",
                "§8Was noch fehlt, steht auf Englisch.",
                "",
                "§eKlicken zum Auswählen"));
        inventory.setItem(SLOT_EN, item(Material.PAPER, FLAG_EN,
                "§a§lEnglish",
                "§7Quests, hints and menus in English.",
                "",
                "§eClick to select"));
        ChromePage.open(player, inventory, ChromePage.Theme.AETHER);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.35f);
    }

    private static ItemStack item(Material material, int cmd, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(List.of(lore));
            if (cmd > 0) {
                meta.setCustomModelData(cmd);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private void pick(Player player, String code) {
        NetworkLang.set(player.getUniqueId(), code);
        reopened.remove(player.getUniqueId());
        player.closeInventory();
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.55f, 1.4f);
        if ("de".equals(code)) {
            player.sendMessage("§6✦ §eSprache: §fDeutsch §8· §7gilt im ganzen Netzwerk");
            player.sendMessage("§8Ändern: §7/sprache §8auf den Spielservern");
        } else {
            player.sendMessage("§6✦ §eLanguage: §fEnglish §8· §7for the whole network");
            player.sendMessage("§8Change it: §7/language §8on the game servers");
        }
        AetherServices.notifyLangChanged(player);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        if (event.getRawSlot() == SLOT_DE) {
            pick(player, "de");
        } else if (event.getRawSlot() == SLOT_EN) {
            pick(player, "en");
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
        if (!(event.getInventory().getHolder() instanceof Holder) || !(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (NetworkLang.get(player.getUniqueId()) != null) {
            return;
        }
        // closed without a choice: ask once more, then leave them alone
        int times = reopened.merge(player.getUniqueId(), 1, Integer::sum);
        if (times <= 1) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && NetworkLang.get(player.getUniqueId()) == null) {
                    open(player);
                }
            }, 10L);
        }
    }

    /** The picker's own holder (the hub lets this menu open; it refuses chests and other world containers). */
    public static final class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
