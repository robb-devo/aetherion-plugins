package de.aetherion.beta.npc;

import de.aetherion.beta.AetherionBeta;
import de.aetherion.beta.BetaLang;
import de.aetherion.beta.Texts;
import de.aetherion.beta.data.BetaPlayerData;
import de.aetherion.beta.data.BetaStore;
import de.aetherion.beta.item.BetaBook;
import de.aetherion.beta.menu.ChecklistMenu;
import de.aetherion.beta.menu.LanguageMenu;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.core.npc.FancyBody;
import de.aetherion.core.npc.FancyNpcFacade;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One shared anchor; each online player gets a personal Patch Courier only they can see: a FancyNpcs person in the
 * painted {@code beta_courier} skin (no villager), named by a TextDisplay above the head.
 */
public final class BetaNpcService {

    /** FancyNpcs name prefix of the couriers; the rest is the owner's short uuid. */
    public static final String FANCY_PREFIX = "ae_beta_courier_";
    /** Painted cast skin {@code skins/cast/beta_courier.png} (slim). */
    public static final String CAST_ID = "beta_courier";

    private final AetherionBeta plugin;
    private final BetaStore store;
    private final BetaBook book;
    private final Map<UUID, Courier> npcByPlayer = new ConcurrentHashMap<>();
    private boolean routed;

    /** A player's courier: FancyNpcs body name, name label entity, and the grant that lets only them see the body. */
    private record Courier(String fancyName, UUID label, PermissionAttachment sight) {
    }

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

    /**
     * Set the shared anchor. When {@code placer} is set, they always get a personal
     * courier here (even if they already finished MEET_GUIDE) so admins can see it.
     */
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
        if (placer != null && placer.isOnline()) {
            forceEnsureFor(placer);
        }
    }

    /** Spawn (or re-teleport) the personal courier ignoring book / milestone gates. */
    public void forceEnsureFor(Player player) {
        if (player == null || !hasAnchor()) {
            return;
        }
        Location anchor = anchor();
        if (anchor == null) {
            return;
        }
        despawnFor(player);
        spawnPersonal(player, anchor);
    }

    public void clearAnchor() {
        plugin.getConfig().set("npc.enabled", false);
        plugin.saveConfig();
        despawnAll();
    }

    public void ensureFor(Player player) {
        if (player == null || !hasAnchor()) {
            return;
        }
        BetaPlayerData data = store.get(player.getUniqueId());
        if (data.bookGiven() || data.isDone(de.aetherion.beta.Milestone.MEET_GUIDE)) {
            despawnFor(player);
            return;
        }
        Location anchor = anchor();
        if (anchor == null) {
            return;
        }
        Courier existing = npcByPlayer.get(player.getUniqueId());
        if (existing != null) {
            Location at = FancyBody.location(existing.fancyName());
            if (at != null) {
                if (!anchor.getWorld().equals(at.getWorld()) || at.distanceSquared(anchor) > 0.01) {
                    FancyBody.move(existing.fancyName(), anchor);
                    Entity label = Bukkit.getEntity(existing.label());
                    if (label != null) {
                        label.teleport(labelSpot(anchor));
                    }
                }
                return;
            }
            despawnFor(player);
        }
        spawnPersonal(player, anchor);
    }

    public void despawnFor(Player player) {
        if (player == null) {
            return;
        }
        remove(npcByPlayer.remove(player.getUniqueId()));
    }

    private void remove(Courier courier) {
        if (courier == null) {
            return;
        }
        FancyBody.remove(courier.fancyName());
        Entity label = Bukkit.getEntity(courier.label());
        if (label != null) {
            label.remove();
        }
        if (courier.sight() != null) {
            try {
                courier.sight().remove();
            } catch (IllegalArgumentException ignored) {
                // already gone with the player's quit
            }
        }
    }

    public void respawnAll() {
        despawnAll();
        if (!hasAnchor()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            ensureFor(player);
        }
    }

    public void despawnAll() {
        for (UUID playerId : npcByPlayer.keySet()) {
            remove(npcByPlayer.remove(playerId));
        }
        npcByPlayer.clear();
        // Bodies of an earlier run (reload) and tagged entities: name labels, villager couriers of older builds.
        FancyBody.removeAll(FANCY_PREFIX);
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

    /** Whose courier the FancyNpcs body {@code fancyName} is (null when it is none of ours). */
    public UUID ownerOf(String fancyName) {
        if (fancyName == null) {
            return null;
        }
        for (Map.Entry<UUID, Courier> entry : npcByPlayer.entrySet()) {
            if (entry.getValue().fancyName().equalsIgnoreCase(fancyName)) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static String fancyName(UUID owner) {
        return FANCY_PREFIX + owner.toString().substring(0, 8).toLowerCase(Locale.ROOT);
    }

    private static Location labelSpot(Location anchor) {
        return anchor.clone().add(0, 2.3, 0);
    }

    private static final String SPEAKER_ID = "beta_courier";

    public void interact(Player player, String fancyName) {
        UUID owner = ownerOf(fancyName);
        if (owner == null || !owner.equals(player.getUniqueId())) {
            return;
        }
        Location at = FancyBody.location(fancyName);
        if (at == null) {
            at = player.getLocation();
        }
        final Location spot = at;
        BetaPlayerData data = store.get(player.getUniqueId());
        data.setName(player.getName());
        BetaLang lang = data.langOr(BetaLang.EN);

        TalkAccess talk = AetherServices.talk();
        if (talk != null && talk.bubbles(player)) {
            String display = lang == BetaLang.DE ? "Patch-Kurier" : "Patch Courier";
            talk.registerSpeaker(new TalkAccess.Speaker(
                    SPEAKER_ID, display, "§d", "isle_hand", () -> {
                        Location live = FancyBody.location(fancyName);
                        return live != null ? live : spot.clone();
                    }));
            if (talk.recentlyPicked(player)) {
                return;
            }
            if (talk.hasReplies(player, SPEAKER_ID)) {
                talk.pulse(player);
                return;
            }
            if (talk.talkingWith(player, SPEAKER_ID)) {
                offerDoneChip(player, lang, data);
                return;
            }
            player.playSound(spot, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.55f, 1.2f);
            if (!talk.say(player, SPEAKER_ID, Texts.bubbleThanks(lang, player.getName()))) {
                chatFallback(player, spot, data, lang);
                return;
            }
            talk.say(player, SPEAKER_ID, Texts.bubbleBook(lang));
            giveBook(player, data, lang, false);
            de.aetherion.beta.BetaJournal.progress(plugin, player, de.aetherion.beta.Milestone.MEET_GUIDE);
            offerDoneChip(player, lang, data);
            return;
        }

        chatFallback(player, spot, data, lang);
    }

    private void offerDoneChip(Player player, BetaLang lang, BetaPlayerData data) {
        TalkAccess talk = AetherServices.talk();
        if (talk == null) {
            return;
        }
        String chip = Texts.bubbleChip(lang);
        talk.replies(player, SPEAKER_ID, List.of(
                new TalkAccess.Reply(chip, NamedTextColor.GREEN, () -> finishTalk(player, data), chip)
        ));
    }

    private void finishTalk(Player player, BetaPlayerData data) {
        TalkAccess talk = AetherServices.talk();
        if (talk != null) {
            talk.end(player);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                despawnFor(player);
            }
        }, 8L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (data.lang() == null) {
                LanguageMenu.open(plugin, player);
            } else {
                ChecklistMenu.open(plugin, player);
            }
        }, 12L);
    }

    private void chatFallback(Player player, Location spot, BetaPlayerData data, BetaLang lang) {
        player.sendMessage(Texts.npcGreeting(lang, player.getName()));
        player.playSound(spot, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.2f);
        giveBook(player, data, lang, true);
        de.aetherion.beta.BetaJournal.progress(plugin, player, de.aetherion.beta.Milestone.MEET_GUIDE);
        player.sendMessage(Texts.npcFarewell(lang));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                despawnFor(player);
            }
        }, 35L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (data.lang() == null) {
                LanguageMenu.open(plugin, player);
            } else {
                ChecklistMenu.open(plugin, player);
            }
        }, 55L);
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

    private void spawnPersonal(Player owner, Location anchor) {
        BetaPlayerData data = store.get(owner.getUniqueId());
        BetaLang lang = data.langOr(BetaLang.EN);
        String display = lang == BetaLang.DE
                ? plugin.getConfig().getString("npc.name-de", "§d✦ Patch-Kurier")
                : plugin.getConfig().getString("npc.name-en", "§d✦ Patch Courier");

        if (!FancyBody.available()) {
            // no villager stand-ins: without FancyNpcs the courier is simply not placed
            plugin.getLogger().warning("FancyNpcs missing: Patch Courier for " + owner.getName()
                    + " is not placed (no villager stand-ins).");
            return;
        }
        routeClicks();
        String name = fancyName(owner.getUniqueId());
        TextDisplay label = anchor.getWorld().spawn(labelSpot(anchor), TextDisplay.class, text -> {
            text.text(LegacyComponentSerializer.legacySection().deserialize(display + " §8· §f" + owner.getName()));
            text.setBillboard(Display.Billboard.CENTER);
            text.setAlignment(TextDisplay.TextAlignment.CENTER);
            text.setShadowed(true);
            text.setSeeThrough(false);
            text.setDefaultBackground(false);
            text.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            text.setPersistent(false);
            text.getPersistentDataContainer().set(
                    plugin.npcKey(),
                    PersistentDataType.STRING,
                    owner.getUniqueId().toString()
            );
        });
        FancyBody.Spec spec = new FancyBody.Spec(plugin, name, anchor)
                .skin(CAST_ID, true)
                .hand(new ItemStack(Material.WRITTEN_BOOK))
                .turnToPlayer(true, 8)
                .visibility(48)
                .interactionCooldown(0.5f);
        if (!FancyBody.spawn(spec)) {
            label.remove();
            return;
        }
        // Only the owner may see their courier: FancyNpcs shows a PERMISSION_REQUIRED body to holders of
        // fancynpcs.npc.<name>.see, and this grant lives exactly as long as the courier.
        PermissionAttachment sight = owner.addAttachment(plugin);
        sight.setPermission("fancynpcs.npc." + name + ".see", true);
        npcByPlayer.put(owner.getUniqueId(), new Courier(name, label.getUniqueId(), sight));
        keepPrivate(name, 0);

        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.getUniqueId().equals(owner.getUniqueId())) {
                other.hideEntity(plugin, label);
            }
        }
        owner.showEntity(plugin, label);
    }

    /** Clicks on courier bodies come here (once FancyNpcs is up). */
    private void routeClicks() {
        if (routed || !FancyBody.available()) {
            return;
        }
        FancyBody.onClick(plugin, FANCY_PREFIX, (player, name, left) -> interact(player, name));
        routed = true;
    }

    /**
     * Switches the body to PERMISSION_REQUIRED visibility. FancyBody may still queue the body while FancyNpcs loads,
     * so this retries for a few seconds until it stands.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void keepPrivate(String name, int attempt) {
        if (ownerOf(name) == null) {
            return;
        }
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), name);
            if (npc != null) {
                Class<?> visibility = Class.forName("de.oliver.fancynpcs.api.data.property.NpcVisibility");
                Object required = Enum.valueOf((Class<? extends Enum>) visibility.asSubclass(Enum.class), "PERMISSION_REQUIRED");
                FancyNpcFacade.invoke(FancyNpcFacade.data(npc), "setVisibility", visibility, required);
                FancyNpcFacade.invokeQuiet(npc, "checkAndUpdateVisibilityForAll");
                return;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            plugin.getLogger().fine("Patch Courier " + name + " stays visible to all: " + ex.getMessage());
            return;
        }
        if (attempt < 10) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> keepPrivate(name, attempt + 1), 20L);
        }
    }

    /** Name labels of other players' couriers stay hidden from a joiner (the bodies hide by permission). */
    public void hideNewNpcFromOthers(Player joiner) {
        for (Map.Entry<UUID, Courier> entry : npcByPlayer.entrySet()) {
            if (entry.getKey().equals(joiner.getUniqueId())) {
                continue;
            }
            Entity label = Bukkit.getEntity(entry.getValue().label());
            if (label != null) {
                joiner.hideEntity(plugin, label);
            }
        }
    }
}
