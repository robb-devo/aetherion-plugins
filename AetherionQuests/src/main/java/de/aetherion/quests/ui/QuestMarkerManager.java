package de.aetherion.quests.ui;


import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.api.NpcBadges;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.LivingNpcService;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.talk.GuestSpeakers;
import de.aetherion.quests.talk.NpcBadge;
import de.aetherion.quests.talk.TalkChrome;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;


/**
 * Overhead UI for NPCs: one shared badge per NPC right over the head (capsule + label, see {@link NpcBadge}), and
 * one quest coin per player pinned to the badge's left end.
 * <p>
 * Coins: gold "!" (a job on offer), green "?" (hand it in), grey "?" (in progress). Offers and hand-ins breathe
 * instead of blinking. While a player talks with the NPC, the talk field grows out of the badge and their coin
 * tucks away; it drops back in once the field has folded. Ambient lines tuck it the same way.
 * <p>
 * Guest speakers (other plugins' NPCs, such as the Morningbell cast) can ask for the same badge through
 * {@link NpcBadges}; they hide their own nametag then.
 */
public class QuestMarkerManager implements Listener {


    private enum MarkerKind {
        HIDDEN,
        AVAILABLE,
        READY,
        PENDING
    }


    private static final float VIEW_RANGE = 28.0f / 64.0f;
    private static final double MAX_VIEW_DISTANCE = 28.0;
    private static final double MAX_VIEW_DISTANCE_SQUARED = MAX_VIEW_DISTANCE * MAX_VIEW_DISTANCE;
    /** Editor NPCs (any mob): the badge floats this far over the top of the body. */
    private static final double EDITOR_BADGE_LIFT = 0.2;
    /** Coin sizes: at rest, breathing in, in progress (quieter), tucked away. */
    private static final float COIN_REST = 1.0f;
    private static final float COIN_BREATH = 1.13f;
    private static final float COIN_PENDING = 0.86f;
    private static final float COIN_TUCKED = 0.05f;


    private final AetherionQuests plugin;
    private final QuestManager questManager;
    private final NamespacedKey markerKey;
    private final NamespacedKey nameKey;

    /** Player → NPC (lower-case id) → their coin. */
    private final Map<UUID, Map<String, TextDisplay>> markers = new HashMap<>();
    private final Map<UUID, Map<String, MarkerKind>> markerKinds = new HashMap<>();
    /** Badge capsules ("the plate": the talk field grows out of it) and labels, by lower-case NPC / guest id. */
    private final Map<String, TextDisplay> nameDisplays = new HashMap<>();
    private final Map<String, TextDisplay> labelDisplays = new HashMap<>();
    /** Capsule width in px, by lower-case id: the coin's spot and the talk field's bloom. */
    private final Map<String, Integer> badgeWidths = new HashMap<>();
    /** Player → NPC they're talking to: their coin steps aside; the badge stays as the speaker label. */
    private final Map<UUID, String> talkingWith = new HashMap<>();
    /** Player → NPC → server tick until which the coin steps aside for an ambient line. */
    private final Map<UUID, Map<String, Integer>> quietUntil = new HashMap<>();
    /** Coins currently tucked away per player — they drop back in instead of snapping. */
    private final Map<UUID, Set<String>> tucked = new HashMap<>();

    private int pulse;
    private BukkitTask task;


    public QuestMarkerManager(AetherionQuests plugin, QuestManager questManager) {

        this.plugin = plugin;
        this.questManager = questManager;
        this.markerKey = new NamespacedKey(plugin, "quest_marker_npc");
        this.nameKey = new NamespacedKey(plugin, "quest_npc_name");

        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        cleanupWorldMarkers();

        this.task = Bukkit.getScheduler().runTaskTimer(
                plugin,
                this::tick,
                10L,
                10L
        );

    }


    public String getNpcId(Entity entity) {

        if (entity == null) {
            return null;
        }

        String markerNpcId = entity.getPersistentDataContainer().get(
                markerKey,
                PersistentDataType.STRING
        );

        if (markerNpcId != null && !markerNpcId.isBlank()) {
            return markerNpcId;
        }

        return entity.getPersistentDataContainer().get(
                nameKey,
                PersistentDataType.STRING
        );

    }


    public void refresh(Player player) {

        if (player == null || !player.isOnline()) {
            return;
        }

        for (QuestNPC npc : QuestNPCRegistry.getAll().values()) {
            updateMarker(player, npc, 1L);
        }

    }


    public void refreshNpc(String npcId) {

        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);

        if (npc == null) {
            return;
        }

        updateBadge(npc);

        for (Player player : Bukkit.getOnlinePlayers()) {
            updateMarker(player, npc, 1L);
        }

    }

    /** This NPC (or claimed guest) has a live badge of ours: the talk field grows out of it. */
    public boolean hasNameplate(String npcId) {
        TextDisplay plate = plateOf(npcId);
        return plate != null && plate.isValid() && !plate.isDead();
    }

    /** Width of this NPC's badge capsule in px (0 = no badge). */
    public int badgeWidth(String npcId) {
        Integer width = badgeWidths.get(key(npcId));
        return width == null ? 0 : width;
    }

    /** Talk field opened: this NPC's quest coin steps aside for {@code player}. */
    public void setTalking(Player player, String npcId) {
        if (player == null || npcId == null) {
            return;
        }
        String id = key(npcId);
        String previous = talkingWith.put(player.getUniqueId(), id);
        if (previous != null && !previous.equals(id)) {
            showFor(player, previous, 1L);
        }
        tuck(player, id);
    }

    /** Conversation over: the coin drops back in once the field has folded away. */
    public void clearTalking(Player player) {
        if (player == null) {
            return;
        }
        String id = talkingWith.remove(player.getUniqueId());
        if (id != null) {
            showFor(player, id, 3L);
        }
    }

    /**
     * The NPC says something ambient to {@code player} out of its badge: the coin steps aside for
     * {@code ticks}, then comes back on its own.
     */
    public void quiet(Player player, String npcId, int ticks) {
        if (player == null || npcId == null || ticks <= 0) {
            return;
        }
        UUID uuid = player.getUniqueId();
        String id = key(npcId);
        quietUntil.computeIfAbsent(uuid, k -> new HashMap<>())
                .merge(id, Bukkit.getCurrentTick() + ticks, Math::max);
        tuck(player, id);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !isQuiet(uuid, id)) {
                Map<String, Integer> q = quietUntil.get(uuid);
                if (q != null) {
                    q.remove(id);
                    if (q.isEmpty()) {
                        quietUntil.remove(uuid);
                    }
                }
                showFor(player, id, 1L);
            }
        }, ticks + 1L);
    }

    private boolean isQuiet(UUID uuid, String npcId) {
        String id = key(npcId);
        if (id.equals(talkingWith.get(uuid))) {
            return true;
        }
        Map<String, Integer> q = quietUntil.get(uuid);
        Integer until = q == null ? null : q.get(id);
        return until != null && until > Bukkit.getCurrentTick();
    }

    /** Coin shrinks into the badge, then hides (per player — nobody else's coin moves). */
    private void tuck(Player player, String npcId) {
        UUID uuid = player.getUniqueId();
        String id = key(npcId);
        if (!tucked.computeIfAbsent(uuid, k -> new HashSet<>()).add(id)) {
            return;
        }
        TextDisplay marker = markOf(uuid, id);
        if (marker == null || !marker.isValid() || !player.canSee(marker)) {
            return;
        }
        TalkChrome.animate(marker, NpcBadge.coinAt(badgeWidth(id), COIN_TUCKED), 3);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (marker.isValid() && player.isOnline() && isQuiet(uuid, id)) {
                player.hideEntity(plugin, marker);
            }
        }, 4L);
    }

    private void showFor(Player player, String npcId, long popDelay) {
        String id = key(npcId);
        TextDisplay capsule = nameDisplays.get(id);
        if (capsule != null && capsule.isValid()) {
            player.showEntity(plugin, capsule);
        }
        TextDisplay label = labelDisplays.get(id);
        if (label != null && label.isValid()) {
            player.showEntity(plugin, label);
        }
        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
        if (npc != null) {
            updateMarker(player, npc, popDelay);
        }
    }

    /** Smooth badge (and coin) follow while a living FancyNPC walks. */
    public void followLivingName(String npcId, Location feet) {
        if (npcId == null || feet == null || feet.getWorld() == null) {
            return;
        }
        String id = key(npcId);
        TextDisplay capsule = nameDisplays.get(id);
        if (capsule == null || !capsule.isValid() || capsule.isDead()) {
            QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
            if (npc != null) {
                updateBadge(npc);
            }
            return;
        }
        Location at = feet.clone().add(0.0, TalkChrome.BADGE_Y, 0.0);
        place(capsule, at, 0.0001);
        place(labelDisplays.get(id), at, 0.0001);
        // Coins used to lag a refresh (~2 s) behind a walking NPC — keep them on the badge.
        for (UUID uuid : markers.keySet()) {
            place(markOf(uuid, id), at, 0.0001);
        }
    }


    public void refreshAll() {

        Set<UUID> keep = new HashSet<>();
        Set<String> live = new HashSet<>();
        for (QuestNPC npc : QuestNPCRegistry.getAll().values()) {
            String id = key(npc.getId());
            live.add(id);
            updateBadge(id, badgeLocation(npc), spec(npc), keep);
        }
        for (Map.Entry<String, NpcBadges.Claim> guest : NpcBadges.claims().entrySet()) {
            String id = key(guest.getKey());
            if (live.add(id)) {
                updateBadge(id, guestLocation(id, guest.getValue()), guestSpec(id, guest.getValue()), keep);
            }
        }
        // NPCs (or guests) that went away take their badge with them.
        for (String id : List.copyOf(nameDisplays.keySet())) {
            if (!live.contains(id)) {
                removeBadge(id);
            }
        }
        purgeBadges(keep);

        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }

    }

    /** A guest's badge right now (the claim came in, or it moved). */
    public void refreshGuest(String speakerId) {
        String id = key(speakerId);
        NpcBadges.Claim claim = NpcBadges.claims().get(id);
        if (claim == null) {
            removeBadge(id);
            return;
        }
        updateBadge(id, guestLocation(id, claim), guestSpec(id, claim), new HashSet<>());
    }


    public void shutdown() {

        if (task != null) {
            task.cancel();
            task = null;
        }

        for (Map<String, TextDisplay> playerMarkers : markers.values()) {
            for (TextDisplay display : playerMarkers.values()) {
                removeDisplay(display);
            }
        }

        markers.clear();
        markerKinds.clear();
        tucked.clear();
        quietUntil.clear();

        for (TextDisplay display : nameDisplays.values()) {
            removeDisplay(display);
        }
        for (TextDisplay display : labelDisplays.values()) {
            removeDisplay(display);
        }

        nameDisplays.clear();
        labelDisplays.clear();
        badgeWidths.clear();
        cleanupWorldMarkers();

    }


    @EventHandler
    public void onQuit(PlayerQuitEvent event) {

        UUID uuid = event.getPlayer().getUniqueId();
        talkingWith.remove(uuid);
        quietUntil.remove(uuid);
        tucked.remove(uuid);
        removePlayer(event.getPlayer());

    }


    private void tick() {

        pulse++;
        // Full kind/visibility refresh every ~2s; coins breathe every second.
        if (pulse % 4 == 0) {
            refreshAll();
        }
        if (pulse % 2 == 0) {
            breathe();
        }

    }

    /**
     * Offers and hand-ins swell a touch and settle (interpolated over a full second each way) instead of
     * colour-blinking. Neighbouring NPCs breathe out of phase.
     */
    private void breathe() {
        boolean up = (pulse / 2) % 2 == 0;
        for (Map.Entry<UUID, Map<String, TextDisplay>> entry : markers.entrySet()) {
            Map<String, MarkerKind> kindsForPlayer = markerKinds.get(entry.getKey());
            if (kindsForPlayer == null || kindsForPlayer.isEmpty()) {
                continue;
            }
            Set<String> away = tucked.get(entry.getKey());
            for (Map.Entry<String, TextDisplay> marker : entry.getValue().entrySet()) {
                TextDisplay display = marker.getValue();
                if (display == null || !display.isValid() || display.isDead()) {
                    continue;
                }
                MarkerKind kind = kindsForPlayer.get(marker.getKey());
                if (kind == null || kind == MarkerKind.HIDDEN || kind == MarkerKind.PENDING) {
                    continue;
                }
                if (away != null && away.contains(marker.getKey())) {
                    continue;
                }
                boolean high = up ^ ((marker.getKey().hashCode() & 1) == 1);
                TalkChrome.animate(display, NpcBadge.coinAt(badgeWidth(marker.getKey()),
                        high ? COIN_BREATH : COIN_REST), 20);
            }
        }
    }


    private void removePlayer(Player player) {

        if (player == null) {
            return;
        }

        markerKinds.remove(player.getUniqueId());
        Map<String, TextDisplay> playerMarkers = markers.remove(player.getUniqueId());

        if (playerMarkers == null) {
            return;
        }

        for (TextDisplay display : playerMarkers.values()) {
            removeDisplay(display);
        }

    }


    private void updateMarker(Player player, QuestNPC npc, long popDelay) {

        if (player == null || npc == null) {
            return;
        }

        UUID uuid = player.getUniqueId();
        String id = key(npc.getId());
        MarkerKind kind = kindFor(player, npc);
        Location location = badgeLocation(npc);

        Map<String, TextDisplay> playerMarkers = markers.computeIfAbsent(
                uuid,
                k -> new HashMap<>()
        );
        Map<String, MarkerKind> kindsForPlayer = markerKinds.computeIfAbsent(
                uuid,
                k -> new HashMap<>()
        );

        TextDisplay display = playerMarkers.get(id);

        if (kind == MarkerKind.HIDDEN
                || location == null
                || !isInViewRange(player, location)) {
            if (display != null) {
                removeDisplay(display);
                playerMarkers.remove(id);
            }
            kindsForPlayer.remove(id);
            return;
        }

        MarkerKind before = kindsForPlayer.put(id, kind);
        boolean quiet = isQuiet(uuid, id);

        if (display == null || !display.isValid() || display.isDead()) {
            display = spawn(npc, location, kind);
            playerMarkers.put(id, display);
            if (quiet) {
                tucked.computeIfAbsent(uuid, k -> new HashSet<>()).add(id);
            } else {
                Set<String> away = tucked.get(uuid);
                if (away != null) {
                    away.remove(id);
                }
                popIn(player, display, id, kind, 1L);
            }
            return;
        }

        place(display, location, 0.0004);
        display.text(markerText(kind));

        if (quiet) {
            tucked.computeIfAbsent(uuid, k -> new HashSet<>()).add(id);
            player.hideEntity(plugin, display);
            return;
        }

        Set<String> away = tucked.get(uuid);
        if (away != null && away.remove(id)) {
            popIn(player, display, id, kind, popDelay);
            return;
        }

        if (before != null && before != kind) {
            // Offer → hand-in (or back): one soft bump so the change is noticed, not shouted.
            bump(display, id, kind);
        } else if (before == null) {
            TalkChrome.animate(display, NpcBadge.coinAt(badgeWidth(id), restSize(kind)), 0);
        }
        player.showEntity(plugin, display);

    }

    private static float restSize(MarkerKind kind) {
        return kind == MarkerKind.PENDING ? COIN_PENDING : COIN_REST;
    }

    /** Start tiny on its spot, swell a little past its size, settle. */
    private void popIn(Player player, TextDisplay display, String id, MarkerKind kind, long delay) {
        float size = restSize(kind);
        TalkChrome.animate(display, NpcBadge.coinAt(badgeWidth(id), COIN_TUCKED), 0);
        player.showEntity(plugin, display);
        UUID uuid = player.getUniqueId();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!display.isValid() || isQuiet(uuid, id)) {
                return;
            }
            TalkChrome.animate(display, NpcBadge.coinAt(badgeWidth(id), size * 1.2f), 3);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (display.isValid() && !isQuiet(uuid, id)) {
                    TalkChrome.animate(display, NpcBadge.coinAt(badgeWidth(id), size), 3);
                }
            }, 3L);
        }, Math.max(1L, delay));
    }

    private void bump(TextDisplay display, String id, MarkerKind kind) {
        float size = restSize(kind);
        TalkChrome.animate(display, NpcBadge.coinAt(badgeWidth(id), size * 1.35f), 3);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (display.isValid()) {
                TalkChrome.animate(display, NpcBadge.coinAt(badgeWidth(id), size), 4);
            }
        }, 3L);
    }


    private MarkerKind kindFor(Player player, QuestNPC npc) {

        Quest quest = questManager.getQuestForNpc(player, npc);

        if (quest == null) {
            return MarkerKind.HIDDEN;
        }

        QuestState state = questManager.getQuestState(player, quest);

        if (state == QuestState.READY) {
            return MarkerKind.READY;
        }

        if (state == QuestState.AVAILABLE) {
            // Orientation: one "!" at a time — only on the spine's next stop.
            if (!de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)
                    && !npc.getId().equalsIgnoreCase(de.aetherion.quests.util.QuestStoryGate.spineNpc(player, questManager))) {
                return MarkerKind.HIDDEN;
            }
            return MarkerKind.AVAILABLE;
        }

        // In progress: keep NPCs like Tackle marked — just quieter than an open offer.
        if (state == QuestState.ACTIVE) {
            return MarkerKind.PENDING;
        }

        return MarkerKind.HIDDEN;

    }


    /** Where a badge's origin sits: right over a living host's head, or over the top of an editor NPC's body. */
    private Location badgeLocation(QuestNPC npc) {

        if (npc == null) {
            return null;
        }

        if (LivingNpcService.isLiving(npc.getId())) {
            LivingNpcService living = plugin.getLivingNpcService();
            Location livingLoc = living == null ? null : living.locationOf(npc.getId());
            if (livingLoc == null && plugin.getNpcDataStorage() != null) {
                livingLoc = plugin.getNpcDataStorage().getSavedLocation(npc.getId());
            }
            if (livingLoc == null || livingLoc.getWorld() == null) {
                return null;
            }
            return livingLoc.clone().add(0.0, TalkChrome.BADGE_Y, 0.0);
        }

        if (npc.getEntityId() == null) {
            return null;
        }

        Entity entity = Bukkit.getEntity(npc.getEntityId());

        if (entity == null || entity.isDead() || !entity.isValid()) {
            return null;
        }

        hideVanillaNametag(entity);

        return entity.getLocation().clone().add(0.0, entity.getHeight() + EDITOR_BADGE_LIFT, 0.0);

    }

    /** Over a guest's feet: from its claim, or from its Core talk speaker. */
    private static Location guestLocation(String id, NpcBadges.Claim claim) {
        Location feet;
        if (claim.feet() == null) {
            feet = GuestSpeakers.locate(id);
        } else {
            try {
                feet = claim.feet().get();
            } catch (RuntimeException ex) {
                feet = null;
            }
        }
        return feet == null || feet.getWorld() == null ? null : feet.clone().add(0.0, TalkChrome.BADGE_Y, 0.0);
    }


    private boolean isInViewRange(Player player, Location location) {

        if (player.getWorld() == null || location.getWorld() == null) {
            return false;
        }

        if (!player.getWorld().equals(location.getWorld())) {
            return false;
        }

        return player.getLocation().distanceSquared(location) <= MAX_VIEW_DISTANCE_SQUARED;

    }


    private void hideVanillaNametag(Entity entity) {

        if (entity instanceof LivingEntity living) {
            living.setCustomNameVisible(false);
        }

    }


    private void updateBadge(QuestNPC npc) {
        updateBadge(key(npc.getId()), badgeLocation(npc), spec(npc), new HashSet<>());
    }

    /**
     * Keep one badge (capsule + label) on {@code location}; none while the spot is unknown or its chunk isn't up.
     * The ids of what stays go into {@code keep} (everything else carrying our key is an orphan).
     */
    private void updateBadge(String id, Location location, NpcBadge.Spec spec, Set<UUID> keep) {

        TextDisplay capsule = nameDisplays.get(id);
        TextDisplay label = labelDisplays.get(id);
        if (capsule != null && (!capsule.isValid() || capsule.isDead())) {
            // remove() even when invalid: a badge stranded in an unloaded chunk is still held by the world.
            capsule.remove();
            nameDisplays.remove(id);
            capsule = null;
        }
        if (label != null && (!label.isValid() || label.isDead())) {
            label.remove();
            labelDisplays.remove(id);
            label = null;
        }

        // No badge into a chunk that isn't up with its entities: it would sit there unseen and unticked,
        // never turn valid, and every refresh would add another (1.1M plates on mmo-r by 10-27).
        if (location == null || spec == null || spec.name().isEmpty() || !entitiesLoaded(location)) {
            removeBadge(id);
            return;
        }

        badgeWidths.put(id, spec.widthPx());

        if (capsule == null) {
            capsule = spawnBadgePart(id, location, spec.capsule(), true);
            if (capsule != null) {
                nameDisplays.put(id, capsule);
            }
        } else {
            place(capsule, location, 0.0004);
            capsule.text(spec.capsule());
        }
        if (label == null) {
            label = spawnBadgePart(id, location, spec.label(), false);
            if (label != null) {
                labelDisplays.put(id, label);
            }
        } else {
            place(label, location, 0.0004);
            label.text(spec.label());
        }

        if (capsule != null) {
            keep.add(capsule.getUniqueId());
        }
        if (label != null) {
            keep.add(label.getUniqueId());
        }
    }

    private void removeBadge(String id) {
        removeDisplay(nameDisplays.remove(id));
        removeDisplay(labelDisplays.remove(id));
        badgeWidths.remove(id);
    }

    private static boolean entitiesLoaded(Location at) {
        World world = at.getWorld();
        int cx = at.getBlockX() >> 4;
        int cz = at.getBlockZ() >> 4;
        return world != null && world.isChunkLoaded(cx, cz) && world.getChunkAt(cx, cz).isEntitiesLoaded();
    }

    private static void place(TextDisplay display, Location at, double slack) {
        if (display != null && display.isValid() && at != null && at.getWorld() != null
                && (display.getWorld() != at.getWorld() || display.getLocation().distanceSquared(at) > slack)) {
            display.teleport(at);
        }
    }


    /** Spawned hidden — the caller pops it in (or keeps it tucked while the NPC speaks). */
    private TextDisplay spawn(
            QuestNPC npc,
            Location location,
            MarkerKind kind
    ) {

        String id = key(npc.getId());
        return location.getWorld().spawn(location, TextDisplay.class, textDisplay -> {

            textDisplay.setPersistent(false);
            textDisplay.setVisibleByDefault(false);
            textDisplay.setGravity(false);
            textDisplay.setInvulnerable(true);
            textDisplay.text(markerText(kind));
            textDisplay.getPersistentDataContainer().set(
                    markerKey,
                    PersistentDataType.STRING,
                    npc.getId()
            );
            NpcBadge.styleCoin(textDisplay);
            textDisplay.setViewRange(VIEW_RANGE);
            textDisplay.setTeleportDuration(2);
            textDisplay.setTransformation(NpcBadge.coinAt(badgeWidth(id), COIN_TUCKED));

        });

    }


    private Component markerText(MarkerKind kind) {

        if (kind == MarkerKind.HIDDEN) {
            return Component.empty();
        }

        return NpcBadge.coin(chrome(kind));

    }

    private static TalkChrome.Mark chrome(MarkerKind kind) {
        return switch (kind) {
            case READY -> TalkChrome.Mark.READY;
            case PENDING -> TalkChrome.Mark.PENDING;
            default -> TalkChrome.Mark.AVAILABLE;
        };
    }


    /** One pass over the worlds: every display with our badge key that isn't a badge we hold goes. */
    private void purgeBadges(Set<UUID> keep) {
        for (World world : Bukkit.getWorlds()) {
            for (TextDisplay display : world.getEntitiesByClass(TextDisplay.class)) {
                if (!keep.contains(display.getUniqueId())
                        && display.getPersistentDataContainer().has(nameKey, PersistentDataType.STRING)) {
                    display.remove();
                }
            }
        }
    }

    private TextDisplay spawnBadgePart(String id, Location location, Component text, boolean capsule) {

        try {
            return location.getWorld().spawn(location, TextDisplay.class, textDisplay -> {

                textDisplay.setPersistent(false);
                textDisplay.setVisibleByDefault(true);
                textDisplay.setGravity(false);
                textDisplay.setInvulnerable(true);
                textDisplay.text(text);
                textDisplay.getPersistentDataContainer().set(
                        nameKey,
                        PersistentDataType.STRING,
                        id
                );
                if (capsule) {
                    NpcBadge.styleCapsule(textDisplay);
                    textDisplay.setTransformation(NpcBadge.capsuleAt());
                } else {
                    NpcBadge.styleLabel(textDisplay);
                    textDisplay.setTransformation(NpcBadge.labelAt());
                }
                textDisplay.setViewRange(VIEW_RANGE);
                textDisplay.setTeleportDuration(2);

            });
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("NPC badge spawn failed (" + id + "): " + ex.getMessage());
            return null;
        }

    }

    private static NpcBadge.Spec spec(QuestNPC npc) {
        LivingNpcProfile profile = LivingNpcProfile.of(npc.getId());
        if (profile != null) {
            return profile.badge(npc.getName());
        }
        return new NpcBadge.Spec(npc.getName(), TalkChrome.accent(NamedTextColor.AQUA), null);
    }

    private static NpcBadge.Spec guestSpec(String id, NpcBadges.Claim claim) {
        TextColor accent = claim.color() == null ? TalkChrome.accentOf(id) : accent(claim.color());
        if (claim.name() != null) {
            return new NpcBadge.Spec(claim.name(), accent, claim.hand());
        }
        if (!GuestSpeakers.has(id)) {
            return null;
        }
        return new NpcBadge.Spec(GuestSpeakers.displayName(id), accent, claim.hand());
    }

    /** A claim's colour: "#rrggbb" or a legacy code ("§a"). */
    private static TextColor accent(String color) {
        if (color.startsWith("#")) {
            TextColor hex = TextColor.fromHexString(color);
            if (hex != null) {
                return hex;
            }
        }
        return TalkChrome.accent(TalkChrome.legacyColor(color));
    }


    private TextDisplay plateOf(String npcId) {
        return npcId == null ? null : nameDisplays.get(key(npcId));
    }

    private TextDisplay markOf(UUID uuid, String npcId) {
        Map<String, TextDisplay> playerMarkers = markers.get(uuid);
        return playerMarkers == null || npcId == null ? null : playerMarkers.get(key(npcId));
    }

    private static String key(String npcId) {
        return npcId == null ? "" : npcId.toLowerCase(Locale.ROOT);
    }


    private void removeDisplay(TextDisplay display) {

        if (display != null && display.isValid()) {
            display.remove();
        }

    }


    private void cleanupWorldMarkers() {

        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(markerKey, PersistentDataType.STRING)
                        || entity.getPersistentDataContainer().has(nameKey, PersistentDataType.STRING)) {
                    entity.remove();
                }
            }
        }

    }

}
