package de.aetherion.hub.origin;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.StoryAccess;
import de.aetherion.core.npc.FancyBody;
import de.aetherion.core.npc.FancyNpcFacade;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Runs the Origin cast (see {@link OriginRole}). Placements live in {@code plugins/AetherionHub/origin-cast.yml}.
 * Every townsperson is a FancyNpcs person ({@link FancyBody}) in a painted cast skin; no villagers anywhere (without
 * FancyNpcs nobody is placed). Non-persistent — rebuilt on chunk load so restarts never stack duplicates. Boards stay
 * Hub GUIs (not Quests TalkUx).
 */
public final class OriginCast implements Listener {

    private static final double BARK_RANGE = 4.5d;
    private static final long BARK_COOLDOWN_MS = 5L * 60_000L;
    private static final String FANCY_PREFIX = "ae_origin_";
    /** FancyNpcs names of older builds (removed on start). */
    private static final String LEGACY_PREFIX = "aetherion_origin_";
    private static final long BARK_BUBBLE_TICKS = 90L;

    /** The nameplate hologram and the FancyNpcs body of one townsperson. */
    private record Spawned(UUID hologram, String fancyName) {
    }

    private final OriginIsle isle;
    private final NamespacedKey npcKey;
    private final NamespacedKey anchorKey;
    private final File file;
    private final Map<OriginRole, Location> placed = new EnumMap<>(OriginRole.class);
    private final Map<OriginRole, ConfigurationSection> pending = new EnumMap<>(OriginRole.class);
    private final Map<OriginRole, Spawned> live = new EnumMap<>(OriginRole.class);
    private final Map<String, Long> barked = new ConcurrentHashMap<>();
    private final Map<UUID, Long> clickCool = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> barkBubble = new ConcurrentHashMap<>();
    private boolean seeded;
    private int ensureTick;
    private boolean warnedNoFancy;
    private boolean routed;

    OriginCast(OriginIsle isle) {
        this.isle = isle;
        this.npcKey = new NamespacedKey(isle.plugin(), "origin_npc");
        this.anchorKey = new NamespacedKey(isle.plugin(), "origin_npc_anchor");
        this.file = new File(isle.plugin().getDataFolder(), "origin-cast.yml");
        load();
    }

    void start() {
        purgeStrays();
        routeClicks();
        for (OriginRole role : List.copyOf(pending.keySet())) {
            Location at = fromSection(pending.get(role));
            if (at != null) {
                placed.put(role, at);
                pending.remove(role);
            }
        }
        if (!seeded && isle.config().castAutoPlace()) {
            for (OriginRole role : OriginRole.values()) {
                if (!placed.containsKey(role) && !pending.containsKey(role) && preset(role) != null) {
                    placed.put(role, preset(role));
                }
            }
            seeded = true;
            save();
        }
        for (OriginRole role : placed.keySet()) {
            ensure(role);
        }
    }

    void shutdown() {
        for (OriginRole role : OriginRole.values()) {
            despawn(role);
        }
        for (UUID id : barkBubble.values()) {
            Entity entity = Bukkit.getEntity(id);
            if (entity != null) {
                entity.remove();
            }
        }
        barkBubble.clear();
    }

    // ------------------------------------------------------------------ placement

    public boolean isPlaced(OriginRole role) {
        return placed.containsKey(role);
    }

    public int placedCount() {
        return placed.size();
    }

    public Location location(OriginRole role) {
        Location at = placed.get(role);
        return at == null ? null : at.clone();
    }

    public Location preset(OriginRole role) {
        double[] p = isle.config().castPresets().get(role.id());
        return p == null ? null : isle.config().location(p);
    }

    /** Placed spot, else preset: where the compass points. */
    public Location whereabouts(OriginRole role) {
        Location at = location(role);
        return at != null ? at : preset(role);
    }

    public String place(OriginRole role, Location at) {
        if (at == null || at.getWorld() == null) {
            return "§cNo location for " + role.display() + ".";
        }
        pending.remove(role);
        despawn(role);
        placed.put(role, at.clone());
        save();
        ensure(role);
        return "§a" + role.display() + " §7placed at §f" + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + "§7.";
    }

    public String placePreset(OriginRole role) {
        Location preset = preset(role);
        if (preset == null) {
            return "§cNo preset for " + role.display() + " (origin.yml cast.presets." + role.id() + ").";
        }
        return place(role, preset);
    }

    public String placeAllPresets() {
        int count = 0;
        for (OriginRole role : OriginRole.values()) {
            if (preset(role) != null) {
                placePreset(role);
                count++;
            }
        }
        return "§aPlaced §f" + count + "§a Origin townsfolk on their presets.";
    }

    public String remove(OriginRole role) {
        pending.remove(role);
        despawn(role);
        boolean had = placed.remove(role) != null;
        save();
        return had ? "§e" + role.display() + " §7removed." : "§7" + role.display() + " was not placed.";
    }

    public String removeAll() {
        for (OriginRole role : OriginRole.values()) {
            despawn(role);
        }
        int count = placed.size();
        placed.clear();
        pending.clear();
        save();
        return "§eRemoved §f" + count + "§e Origin townsfolk.";
    }

    // ------------------------------------------------------------------ DEV anchors

    public ItemStack anchor(OriginRole role) {
        ItemStack item = new ItemStack(role.icon());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(role.color() + role.display() + " §8(" + role.title() + ")");
            meta.setLore(List.of(
                    "§7DEV · Origin townsfolk anchor.",
                    "§7" + role.role(),
                    "",
                    "§eRight-click a block §7to place here.",
                    "§eSneak + right-click §7removes them.",
                    "§8/origin dev → Cast"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(anchorKey, PersistentDataType.STRING, role.id());
            item.setItemMeta(meta);
        }
        return item;
    }

    private OriginRole anchorRole(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return OriginRole.byId(item.getItemMeta().getPersistentDataContainer().get(anchorKey, PersistentDataType.STRING));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnchor(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        OriginRole role = anchorRole(player.getInventory().getItemInMainHand());
        if (role == null || event.getClickedBlock() == null) {
            return;
        }
        event.setCancelled(true);
        if (!OriginCommand.dev(player)) {
            return;
        }
        if (player.isSneaking()) {
            player.sendMessage(remove(role));
            return;
        }
        Block clicked = event.getClickedBlock();
        Location at = clicked.getRelative(BlockFace.UP).getLocation().add(0.5, 0.0, 0.5);
        at.setYaw(player.getLocation().getYaw() + 180.0f);
        player.sendMessage(place(role, at));
        player.playSound(at, Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 1.1f);
    }

    // ------------------------------------------------------------------ entities

    private static String fancyName(OriginRole role) {
        return FANCY_PREFIX + role.id();
    }

    private boolean alive(OriginRole role) {
        Spawned spawned = live.get(role);
        if (spawned == null || spawned.fancyName() == null) {
            return false;
        }
        if (FancyBody.exists(spawned.fancyName())) {
            return true;
        }
        // FancyBody queues the body while FancyNpcs is still loading its NPCs: that counts as standing
        try {
            Object manager = FancyNpcFacade.manager();
            return manager == null || !FancyNpcFacade.isManagerLoaded(manager);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    private void ensure(OriginRole role) {
        Location at = placed.get(role);
        if (at == null || at.getWorld() == null || alive(role)) {
            return;
        }
        if (!at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return;
        }
        despawn(role);
        if (!FancyBody.available()) {
            // no villager stand-ins: without FancyNpcs the townsfolk are simply not placed
            if (!warnedNoFancy) {
                warnedNoFancy = true;
                isle.plugin().getLogger().warning("FancyNpcs missing: the Origin townsfolk are not placed (no villager stand-ins).");
            }
            return;
        }
        routeClicks();
        TextDisplay hologram = spawnHologram(role, at);
        String name = fancyName(role);
        FancyBody.Spec spec = new FancyBody.Spec(isle.plugin(), name, at)
                .skin(role.castId(), role.slim())
                .hand(new ItemStack(role.icon()))
                .turnToPlayer(true, 8)
                .visibility(48)
                .interactionCooldown(0.5f);
        if (!FancyBody.spawn(spec)) {
            hologram.remove();
            return;
        }
        live.put(role, new Spawned(hologram.getUniqueId(), name));
    }

    private TextDisplay spawnHologram(OriginRole role, Location at) {
        return at.getWorld().spawn(at.clone().add(0, 2.35, 0), TextDisplay.class, text -> {
            text.text(OriginText.legacy(role.color() + "§l" + role.display() + "\n§7" + role.title() + "\n§e▸ §7" + role.role()));
            text.setBillboard(Display.Billboard.CENTER);
            text.setAlignment(TextDisplay.TextAlignment.CENTER);
            text.setShadowed(true);
            text.setSeeThrough(false);
            text.setDefaultBackground(false);
            text.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            text.setViewRange(0.35f);
            text.setPersistent(false);
            text.getPersistentDataContainer().set(npcKey, PersistentDataType.STRING, role.id());
        });
    }

    private void despawn(OriginRole role) {
        Spawned spawned = live.remove(role);
        if (spawned == null) {
            return;
        }
        if (spawned.hologram() != null) {
            Entity hologram = Bukkit.getEntity(spawned.hologram());
            if (hologram != null) {
                hologram.remove();
            }
        }
        if (spawned.fancyName() != null) {
            FancyBody.remove(spawned.fancyName());
        }
    }

    /** Tagged entities of an earlier run (nameplates; villager bodies of older builds) and leftover FancyNpcs bodies. */
    private void purgeStrays() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(npcKey, PersistentDataType.STRING)) {
                    entity.remove();
                }
            }
        }
        FancyBody.removeAll(LEGACY_PREFIX);
        FancyBody.removeAll(FANCY_PREFIX);
        live.clear();
    }

    /** Clicks on the townsfolk's bodies come here (once FancyNpcs is up; it may enable after the Hub). */
    private void routeClicks() {
        if (routed || !FancyBody.available()) {
            return;
        }
        FancyBody.onClick(isle.plugin(), FANCY_PREFIX, (player, name, left) -> handleClick(player, roleFromFancy(name)));
        routed = true;
    }

    private static OriginRole roleFromFancy(String fancyName) {
        if (fancyName == null || !fancyName.startsWith(FANCY_PREFIX)) {
            return null;
        }
        return OriginRole.byId(fancyName.substring(FANCY_PREFIX.length()));
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!isle.running()) {
            return;
        }
        Chunk chunk = event.getChunk();
        for (Map.Entry<OriginRole, Location> entry : placed.entrySet()) {
            Location at = entry.getValue();
            if (at.getWorld() != null && at.getWorld().equals(chunk.getWorld())
                    && (at.getBlockX() >> 4) == chunk.getX() && (at.getBlockZ() >> 4) == chunk.getZ()) {
                OriginRole role = entry.getKey();
                Bukkit.getScheduler().runTask(isle.plugin(), () -> ensure(role));
            }
        }
    }

    private void handleClick(Player player, OriginRole role) {
        if (player == null || role == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long cool = clickCool.get(player.getUniqueId());
        if (cool != null && cool > now) {
            return;
        }
        clickCool.put(player.getUniqueId(), now + 400L);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.NEUTRAL, 0.7f, 1.1f);
        boolean first = !isle.profiles().get(player).met.contains(role.id());
        // Main story (AetherionQuests): a running step can end here — Sister Aurel's bell count.
        List<String> story = storyTalk(player, role);
        if (!story.isEmpty()) {
            sayInTurn(player, role, story);
            isle.compass().talked(player, role);
            return;
        }
        isle.compass().talked(player, role);
        // Robb 2026-12-04: everyone talks in the bubble first, the board one chip away (no chat, no straight menu).
        String opener = first ? role.barks().get(0) : role.barks().get(ThreadLocalRandom.current().nextInt(role.barks().size()));
        if (desk(player, role, opener)) {
            return;
        }
        isle.menus().openBoard(player, role);
    }

    private de.aetherion.core.api.TalkAccess talk(Player player) {
        try {
            de.aetherion.core.api.TalkAccess talk = AetherServices.talk();
            return talk != null && player != null && talk.bubbles(player) ? talk : null;
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
    }

    private String speaker(de.aetherion.core.api.TalkAccess talk, OriginRole role) {
        String id = "origin_cast_" + role.id();
        talk.registerSpeaker(new de.aetherion.core.api.TalkAccess.Speaker(id, role.display(), role.color(), "isle_hand",
                () -> location(role)));
        return id;
    }

    /** Opener in the talk bubble, then "Board…" and "Bye." as chips. False without a bubble. */
    private boolean desk(Player player, OriginRole role, String opener) {
        de.aetherion.core.api.TalkAccess talk = talk(player);
        if (talk == null) {
            return false;
        }
        try {
            String id = speaker(talk, role);
            if (talk.recentlyPicked(player)) {
                return true;
            }
            if (talk.hasReplies(player, id)) {
                talk.pulse(player);
                return true;
            }
            if (talk.talkingWith(player, id)) {
                return true;
            }
            if (!talk.say(player, id, opener)) {
                return false;
            }
            boolean german = AetherServices.german(player);
            String bye = german ? "Tschüss." : "Bye.";
            talk.replies(player, id, List.of(
                    new de.aetherion.core.api.TalkAccess.Reply(german ? "Brett…" : "Board…",
                            net.kyori.adventure.text.format.NamedTextColor.GOLD, () -> isle.menus().openBoard(player, role), null),
                    new de.aetherion.core.api.TalkAccess.Reply(bye, net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY,
                            () -> talk.say(player, id, german ? "Bis dann." : "See you around."), bye)));
            return true;
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /** Story lines for this click (reader's language), empty when no story step ends here. */
    private static List<String> storyTalk(Player player, OriginRole role) {
        StoryAccess story = AetherServices.story();
        if (story == null) {
            return List.of();
        }
        try {
            List<String> lines = story.talk(player, role.id());
            return lines == null ? List.of() : lines;
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    /** Ambient line from the story layer (stage-aware, German-aware), or null for the Hub's own barks. */
    private static String storyBark(Player player, OriginRole role) {
        StoryAccess story = AetherServices.story();
        if (story == null) {
            return null;
        }
        try {
            return story.bark(player, role.id());
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** One bubble per beat, read-paced, so a short story scene doesn't land as one wall of chat. */
    private void sayInTurn(Player player, OriginRole role, List<String> lines) {
        long delay = 0L;
        for (String line : lines) {
            if (delay == 0L) {
                say(player, role, line);
            } else {
                Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
                    if (player.isOnline()) {
                        say(player, role, line);
                    }
                }, delay);
            }
            delay += 50L;
        }
    }

    public void say(Player player, OriginRole role, String line) {
        if (player == null || role == null || line == null || line.isBlank()) {
            return;
        }
        de.aetherion.core.api.TalkAccess talk = talk(player);
        Location at = location(role);
        boolean near = at != null && at.getWorld() != null && at.getWorld().equals(player.getWorld())
                && at.distanceSquared(player.getLocation()) < 8.0d * 8.0d;
        try {
            if (talk != null && near && talk.say(player, speaker(talk, role), line)) {
                return;
            }
        } catch (LinkageError | RuntimeException ignored) {
            // the Hub's own bubble then
        }
        if (!near) {
            Spoken.line(player, role.color() + role.shortName() + " §8» §f" + line);
        }
        if (at != null) {
            showBarkBubble(player, at, role, line);
        }
    }

    /** Ambient line: only the Hub's bubble over the NPC, never chat. */
    private void bark(Player player, OriginRole role, String line) {
        Location at = location(role);
        if (player != null && at != null && line != null && !line.isBlank()) {
            showBarkBubble(player, at, role, line);
        }
    }

    /**
     * Player-only bark bubble above the townsfolk (Hub-owned — not Quests TalkUx). While it shows, it takes the
     * nameplate's place for that player: both sat above the head and stacked into two boxes (playtest 3, R-58).
     */
    private void showBarkBubble(Player player, Location at, OriginRole role, String line) {
        if (at.getWorld() == null || !player.getWorld().equals(at.getWorld())) {
            return;
        }
        UUID old = barkBubble.remove(player.getUniqueId());
        if (old != null) {
            Entity previous = Bukkit.getEntity(old);
            if (previous != null) {
                previous.remove();
            }
        }
        Spawned spawned = live.get(role);
        Entity plate = spawned == null || spawned.hologram() == null ? null : Bukkit.getEntity(spawned.hologram());
        if (plate != null) {
            player.hideEntity(isle.plugin(), plate);
        }
        Location bubbleAt = at.clone().add(0, 2.35, 0);
        String wrapped = wrapBark(role.color() + role.shortName() + "\n§f" + line, 42);
        TextDisplay display = at.getWorld().spawn(bubbleAt, TextDisplay.class, text -> {
            text.setPersistent(false);
            text.setVisibleByDefault(false);
            text.setBillboard(Display.Billboard.CENTER);
            text.setAlignment(TextDisplay.TextAlignment.CENTER);
            text.setShadowed(true);
            text.setSeeThrough(false);
            text.setDefaultBackground(false);
            text.setBackgroundColor(Color.fromARGB(160, 12, 14, 22));
            text.setBrightness(new Display.Brightness(15, 15));
            text.setViewRange(0.4f);
            text.text(OriginText.legacy(wrapped));
            text.setTransformation(new Transformation(
                    new Vector3f(), new AxisAngle4f(), new Vector3f(0.85f, 0.85f, 0.85f), new AxisAngle4f()));
        });
        player.showEntity(isle.plugin(), display);
        barkBubble.put(player.getUniqueId(), display.getUniqueId());
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            UUID id = barkBubble.get(player.getUniqueId());
            if (id != null && id.equals(display.getUniqueId())) {
                barkBubble.remove(player.getUniqueId());
            }
            if (display.isValid()) {
                display.remove();
            }
            // the nameplate comes back unless a newer bubble of the same townsperson still covers it
            UUID current = barkBubble.get(player.getUniqueId());
            Entity covering = current == null ? null : Bukkit.getEntity(current);
            if (plate != null && plate.isValid() && player.isOnline()
                    && (covering == null || !covering.getWorld().equals(bubbleAt.getWorld())
                    || covering.getLocation().distanceSquared(bubbleAt) > 0.01)) {
                player.showEntity(isle.plugin(), plate);
            }
        }, BARK_BUBBLE_TICKS);
    }

    private static String wrapBark(String text, int width) {
        if (text == null || text.length() <= width) {
            return text;
        }
        StringBuilder out = new StringBuilder();
        String[] paragraphs = text.split("\n", -1);
        for (int p = 0; p < paragraphs.length; p++) {
            if (p > 0) {
                out.append('\n');
            }
            String[] words = paragraphs[p].split(" ");
            int lineLen = 0;
            for (String word : words) {
                int visible = word.replaceAll("§.", "").length();
                if (lineLen > 0 && lineLen + 1 + visible > width) {
                    out.append('\n');
                    lineLen = 0;
                } else if (lineLen > 0) {
                    out.append(' ');
                    lineLen++;
                }
                out.append(word);
                lineLen += visible;
            }
        }
        return out.toString();
    }

    /** A little flourish at an NPC for menu moments. */
    void flourish(OriginRole role, Particle particle, int count) {
        Location at = location(role);
        if (at == null || at.getWorld() == null) {
            return;
        }
        de.aetherion.core.api.Vfx.puff(at.clone().add(0, 1.2, 0), particle, count, Math.max(0.3, 0.3), null);
    }

    /** Every 20 ticks from the Origin loop. */
    void tick(List<Player> onIsle) {
        if (++ensureTick % 5 == 0) {
            for (OriginRole role : placed.keySet()) {
                ensure(role);
            }
        }
        if (onIsle.isEmpty() || live.isEmpty()) {
            return;
        }
        // FancyNpcs turns each townsperson to nearby players itself (turnToPlayer)
        Map<OriginRole, Location> spots = new EnumMap<>(OriginRole.class);
        for (Map.Entry<OriginRole, Spawned> entry : live.entrySet()) {
            Location at = placed.get(entry.getKey());
            if (at != null) {
                spots.put(entry.getKey(), at);
            }
        }
        long now = System.currentTimeMillis();
        for (Player player : onIsle) {
            boolean quiet = isle.quiet(player);
            for (Map.Entry<OriginRole, Location> entry : spots.entrySet()) {
                Location at = entry.getValue();
                if (at.getWorld() == null || !at.getWorld().equals(player.getWorld())) {
                    continue;
                }
                double distance = at.distance(player.getLocation());
                if (!quiet && distance <= BARK_RANGE) {
                    String key = player.getUniqueId() + ":" + entry.getKey().id();
                    Long last = barked.get(key);
                    if (last == null || now - last > BARK_COOLDOWN_MS) {
                        barked.put(key, now);
                        String line = storyBark(player, entry.getKey());
                        if (line == null) {
                            List<String> barks = entry.getKey().barks();
                            line = barks.get(ThreadLocalRandom.current().nextInt(barks.size()));
                        }
                        bark(player, entry.getKey(), line);
                    }
                }
            }
        }
        // The Stargazer's scope glints at night; the Tender's glowberries shimmer.
        if (isle.night()) {
            Location stellan = spots.get(OriginRole.STARGAZER);
            if (stellan != null && stellan.getWorld() != null) {
                de.aetherion.core.api.Vfx.puff(stellan.clone().add(0, 2.1, 0), Particle.END_ROD, 1, Math.max(0.15, 0.15), null);
            }
            Location fen = spots.get(OriginRole.TENDER);
            if (fen != null && fen.getWorld() != null) {
                de.aetherion.core.api.Vfx.puff(fen.clone().add(0, 1.0, 0), Particle.GLOW, 2, Math.max(0.4, 0.4), null);
            }
        }
    }

    void forget(UUID id) {
        clickCool.remove(id);
        String prefix = id + ":";
        barked.keySet().removeIf(key -> key.startsWith(prefix));
        UUID bubble = barkBubble.remove(id);
        if (bubble != null) {
            Entity entity = Bukkit.getEntity(bubble);
            if (entity != null) {
                entity.remove();
            }
        }
    }

    // ------------------------------------------------------------------ persistence

    private static Location fromSection(ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        World world = Bukkit.getWorld(section.getString("world", "world"));
        if (world == null) {
            return null;
        }
        Location at = new Location(world, section.getDouble("x"), section.getDouble("y"), section.getDouble("z"));
        at.setYaw((float) section.getDouble("yaw", 0.0d));
        return at;
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        seeded = config.getBoolean("seeded", false);
        ConfigurationSection roles = config.getConfigurationSection("roles");
        if (roles == null) {
            return;
        }
        for (String key : roles.getKeys(false)) {
            OriginRole role = OriginRole.byId(key);
            ConfigurationSection section = roles.getConfigurationSection(key);
            if (role == null || section == null) {
                continue;
            }
            Location at = fromSection(section);
            if (at != null) {
                placed.put(role, at);
            } else {
                pending.put(role, section);
            }
        }
    }

    private void save() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("seeded", seeded);
        pending.forEach((role, section) -> {
            if (!placed.containsKey(role)) {
                config.createSection("roles." + role.id(), section.getValues(false));
            }
        });
        placed.forEach((role, at) -> {
            String path = "roles." + role.id();
            config.set(path + ".world", at.getWorld() == null ? "world" : at.getWorld().getName());
            config.set(path + ".x", at.getX());
            config.set(path + ".y", at.getY());
            config.set(path + ".z", at.getZ());
            config.set(path + ".yaw", at.getYaw());
        });
        try {
            if (!isle.plugin().getDataFolder().exists()) {
                isle.plugin().getDataFolder().mkdirs();
            }
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException exception) {
            isle.plugin().getLogger().warning("Could not save origin-cast.yml: " + exception.getMessage());
        }
    }
}
