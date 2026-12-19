package de.aetherion.beta.npc;

import de.aetherion.beta.AetherionBeta;
import de.aetherion.beta.BetaLang;
import de.aetherion.beta.Texts;
import de.aetherion.beta.data.BetaPlayerData;
import de.aetherion.beta.data.BetaStore;
import de.aetherion.beta.item.BetaBook;
import de.aetherion.beta.BetaJournal;
import de.aetherion.beta.Milestone;
import de.aetherion.beta.menu.BetaMenus;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.core.npc.FancyBody;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Patch Courier: one FancyNpcs person in the painted {@code beta_courier} skin in front of Miss Ledger's house,
 * seen by everyone, named by a TextDisplay over his head. He always talks (Robb 2026-12-19: he stood there and said
 * nothing to a player who had met him before; until then every player had a courier of his own that went away once
 * met). A click: one short line, the book again if it is gone, a word that /beta opens the journal too, then the
 * journal itself.
 */
public final class BetaNpcService {

    /** FancyNpcs name of the courier; also the prefix of the per-player couriers of older builds, cleared on start. */
    public static final String FANCY_NAME = "ae_beta_courier";
    /** Painted cast skin {@code skins/cast/beta_courier.png} (slim). */
    public static final String CAST_ID = "beta_courier";
    private static final String SPEAKER_ID = "beta_courier";

    private final AetherionBeta plugin;
    private final BetaStore store;
    private final BetaBook book;
    private UUID label;
    private boolean routed;
    /** A click while his line is still being said (and the journal is about to open) does nothing. */
    private final Map<UUID, Long> busyUntil = new ConcurrentHashMap<>();

    public BetaNpcService(AetherionBeta plugin, BetaStore store, BetaBook book) {
        this.plugin = plugin;
        this.store = store;
        this.book = book;
        moveHome();
    }

    /**
     * Robb 2026-12-19: the courier stands in the corner in front of Miss Ledger's house (Robb's own spot,
     * 7.7 / 79 / -154.6; round walk2 had put him in the plaza's NW corner at 15.5 / -175.5, the wrong corner).
     * {@code npc.home-rev} keeps each move to one time, so a later /beta placement by an admin stays.
     */
    private static final int HOME_REV = 2;

    private void moveHome() {
        FileConfiguration config = plugin.getConfig();
        if (config.getInt("npc.home-rev", 0) >= HOME_REV) {
            return;
        }
        if (config.getBoolean("npc.enabled", false) && "world".equals(config.getString("npc.world"))
                && Math.hypot(config.getDouble("npc.x") - 15.5, config.getDouble("npc.z") + 175.5) < 150) {   // only the capital's courier
            config.set("npc.x", 7.7);
            config.set("npc.y", 79.0);
            config.set("npc.z", -154.6);
            config.set("npc.yaw", -160.0);                 // towards the plaza
            config.set("npc.pitch", 0.0);
            config.set("npc.home-rev", HOME_REV);
            plugin.saveConfig();
        }
    }

    public boolean hasAnchor() {
        return plugin.getConfig().getBoolean("npc.enabled", false)
                && plugin.getConfig().getString("npc.world") != null;
    }

    public Location anchor() {
        FileConfiguration config = plugin.getConfig();
        if (!config.getBoolean("npc.enabled", false)) {
            return null;
        }
        World world = Bukkit.getWorld(config.getString("npc.world", "world"));
        if (world == null) {
            return null;
        }
        Location location = new Location(
                world,
                config.getDouble("npc.x"),
                config.getDouble("npc.y"),
                config.getDouble("npc.z"),
                (float) config.getDouble("npc.yaw"),
                (float) config.getDouble("npc.pitch")
        );
        return location;
    }

    /** Sets the courier's place and puts him there. */
    public void placeAnchor(Location location, Player placer) {
        FileConfiguration config = plugin.getConfig();
        config.set("npc.enabled", true);
        config.set("npc.world", location.getWorld().getName());
        config.set("npc.x", location.getX());
        config.set("npc.y", location.getY());
        config.set("npc.z", location.getZ());
        config.set("npc.yaw", location.getYaw());
        config.set("npc.pitch", location.getPitch());
        plugin.saveConfig();
        respawnAll();
    }

    public void clearAnchor() {
        plugin.getConfig().set("npc.enabled", false);
        plugin.saveConfig();
        despawnAll();
    }

    /** Puts the courier (again) on his anchor, everything of earlier runs cleared first. */
    public void respawnAll() {
        despawnAll();
        Location anchor = anchor();
        if (anchor == null) {
            return;
        }
        if (!FancyBody.available()) {
            // no villager stand-ins: without FancyNpcs the courier is simply not placed
            plugin.getLogger().warning("FancyNpcs missing: the Patch Courier is not placed (no villager stand-ins).");
            return;
        }
        routeClicks();
        String display = plugin.getConfig().getString("npc.name-en", "§d✦ Patch Courier");
        TextDisplay text = anchor.getWorld().spawn(labelSpot(anchor), TextDisplay.class, t -> {
            t.text(LegacyComponentSerializer.legacySection().deserialize(display + "\n§7Beta Journal · §f/beta"));
            t.setBillboard(Display.Billboard.CENTER);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setShadowed(true);
            t.setSeeThrough(false);
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setPersistent(false);
            t.getPersistentDataContainer().set(plugin.npcKey(), PersistentDataType.STRING, "label");
        });
        FancyBody.Spec spec = new FancyBody.Spec(plugin, FANCY_NAME, anchor)
                .skin(CAST_ID, true)
                .hand(new ItemStack(Material.WRITTEN_BOOK))
                .turnToPlayer(true, 8)
                .visibility(48)
                .interactionCooldown(0.5f);
        if (!FancyBody.spawn(spec)) {
            text.remove();
            return;
        }
        label = text.getUniqueId();
    }

    public void despawnAll() {
        // the courier, and the per-player couriers of older builds (ae_beta_courier_<uuid>) after a reload
        FancyBody.removeAll(FANCY_NAME);
        if (label != null) {
            Entity old = Bukkit.getEntity(label);
            if (old != null) {
                old.remove();
            }
            label = null;
        }
        Location anchor = anchor();
        if (anchor != null && anchor.getWorld() != null) {
            for (Entity entity : anchor.getWorld().getEntities()) {
                if (isBetaNpc(entity)) {
                    entity.remove();
                }
            }
        }
    }

    public boolean isBetaNpc(Entity entity) {
        if (entity == null || !entity.isValid()) {
            return false;
        }
        return entity.getPersistentDataContainer().has(plugin.npcKey(), PersistentDataType.STRING);
    }

    private static Location labelSpot(Location anchor) {
        return anchor.clone().add(0, 2.3, 0);
    }

    /** Clicks on the courier come here (once FancyNpcs is up). */
    private void routeClicks() {
        if (routed || !FancyBody.available()) {
            return;
        }
        FancyBody.onClick(plugin, FANCY_NAME, (player, name, left) -> {
            if (FANCY_NAME.equalsIgnoreCase(name)) {
                interact(player);
            }
        });
        routed = true;
    }

    // ------------------------------------------------------------------------------------------------ talk

    public void interact(Player player) {
        long now = System.currentTimeMillis();
        Long busy = busyUntil.get(player.getUniqueId());
        if (busy != null && busy > now) {
            return;
        }
        busyUntil.put(player.getUniqueId(), now + 1_500L);
        Location spot = FancyBody.location(FANCY_NAME);
        if (spot == null) {
            spot = player.getLocation();
        }
        final Location at = spot;
        BetaPlayerData data = store.get(player.getUniqueId());
        data.setName(player.getName());
        BetaLang lang = plugin.langOf(player) == null ? BetaLang.EN : plugin.langOf(player);
        boolean first = !data.isDone(Milestone.MEET_GUIDE) && !data.bookGiven();
        boolean hadBook = hasBook(player);
        String line = Texts.courierLine(lang, player.getName(), first, hadBook);

        player.playSound(at, Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.NEUTRAL, 0.55f, 1.2f);
        TalkAccess talk = AetherServices.talk();
        boolean said = false;
        if (talk != null && talk.bubbles(player)) {
            String display = lang == BetaLang.DE ? "Patch-Kurier" : "Patch Courier";
            talk.registerSpeaker(new TalkAccess.Speaker(SPEAKER_ID, display, "§d", "isle_hand", () -> {
                Location live = FancyBody.location(FANCY_NAME);
                return live != null ? live : at.clone();
            }));
            said = talk.say(player, SPEAKER_ID, line);
        }
        if (!said) {
            player.sendMessage(Texts.npcSays(lang, line));
        }
        if (!hadBook) {
            giveBook(player, data, lang, false);
            player.sendMessage(Texts.bookGiven(lang));
        }
        BetaJournal.progress(plugin, player, Milestone.MEET_GUIDE);
        // one short line, then the journal itself (Robb's rule for NPCs: short sentences, then the menu)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || otherMenuOpen(player)) {
                return;
            }
            BetaMenus.open(plugin, player);
        }, first ? 40L : 25L);
    }

    public void giveBook(Player player, BetaPlayerData data, BetaLang lang) {
        giveBook(player, data, lang, true);
    }

    public void giveBook(Player player, BetaPlayerData data, BetaLang lang, boolean chat) {
        if (hasBook(player)) {
            if (!data.bookGiven()) {
                data.setBookGiven(true);
            }
            if (chat) {
                player.sendMessage(Texts.alreadyHaveBook(lang));
            }
            return;
        }
        ItemStack created = book.create(lang);
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(created);
        if (!overflow.isEmpty()) {
            player.getWorld().dropItemNaturally(player.getLocation(), created);
        }
        data.setBookGiven(true);
        if (chat) {
            player.sendMessage(Texts.bookGiven(lang));
        }
    }

    public boolean hasBook(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (book.isBook(item)) {
                return true;
            }
        }
        return book.isBook(player.getInventory().getItemInOffHand());
    }

    /** Another chest menu is open (the player went on to something else): the journal waits for /beta. */
    private static boolean otherMenuOpen(Player player) {
        org.bukkit.inventory.InventoryHolder holder = player.getOpenInventory().getTopInventory().getHolder();
        return holder != null && !(holder instanceof org.bukkit.entity.HumanEntity);
    }

    /** Forgets a player's click guard when they leave. */
    public void forget(Player player) {
        if (player != null) {
            busyUntil.remove(player.getUniqueId());
        }
    }
}
