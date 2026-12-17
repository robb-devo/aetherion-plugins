package de.aetherion.foraging.isle;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.npc.FancyNpcFacade;
import de.aetherion.foraging.ForageKeys;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.Event;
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
import org.bukkit.plugin.EventExecutor;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Grove cast — four FancyNPCs along the road of the isle ("The Old Heart", 2026-12-17), so learning the isle means
 * walking (and riding) it:
 * <ul>
 *   <li><b>Pell Ardwin</b>, Board Clerk — the Lumber Board, in the Sawyers' Clearing (Elderwood Vale).</li>
 *   <li><b>Tamsin Holt</b>, Woodwright — Grove Marks and consumables, in her yard under the Ranger's Gate.</li>
 *   <li><b>Juniper Quell</b>, Archivist — the Forest Ledger, the Cabinet and find sales, at the Ledger House in the
 *   Gloamwood (up the Ember Lift); she takes one Elderbark Heartwood for the Ledger ({@code heartwood_shown}, the
 *   strand's signature step).</li>
 *   <li><b>Old Hazel</b>, the Heartwarden — by her bower at the summit, where the road ends at the Old Heart; meeting her
 *   is the strand's last step on the isle ({@code heart_visited}). Not "Old Wren": the Farming Isle's beekeeper has
 *   that name.</li>
 * </ul>
 * Spots come from the built isle ({@code forage-isle.yml → cast}, written by {@code tools/isle/places.py}); each has a
 * DEV move-anchor. Isle-local only: FancyNPC names are {@code ae_forage_cast_*}, nothing here touches the Quests NPC
 * stack. Skins are painted ({@code docs/npc/skins/paint_skins.py}, {@code skins/cast/forage_*.png} in this jar);
 * a {@code skin} in the config overrides one.
 */
public final class ForageCast implements Listener {

    public static final String BOARD_CLERK = "board_clerk";
    public static final String WOODWRIGHT = "woodwright";
    public static final String ARCHIVIST = "archivist";
    public static final String HEART_KEEPER = "heart_keeper";
    public static final List<String> ROLES = List.of(BOARD_CLERK, WOODWRIGHT, ARCHIVIST, HEART_KEEPER);
    /** Strand steps on the profile (ForageAccess#forageIsleStep). */
    public static final String HEARTWOOD_SHOWN = "heartwood_shown";
    public static final String HEART_VISITED = "heart_visited";
    /** The Elderbark Heartwood's Items id. */
    private static final String ELDERBARK = "isle_heartwood_oak";

    /** The painted skin of each member. */
    private static final Map<String, String> SKINS = Map.of(BOARD_CLERK, "forage_pell", WOODWRIGHT, "forage_tamsin",
            ARCHIVIST, "forage_juniper", HEART_KEEPER, "forage_hazel");
    private static final java.util.Set<String> SLIM = java.util.Set.of(WOODWRIGHT, ARCHIVIST, HEART_KEEPER);

    private static final String PREFIX = "ae_forage_cast_";
    public static final String HOLO_TAG = "ae_grove_cast_holo";
    private static final String HIDE_TEAM = "ae_forage_hide_npc";

    public record Member(String role, String name, String title, Material hand, String[] lines) {
    }

    private static final Map<String, Member> MEMBERS = Map.of(
            BOARD_CLERK, new Member(BOARD_CLERK, "Pell Ardwin", "Lumber Board", Material.WRITABLE_BOOK, new String[] {
                    "Three orders, fair rates. The island pays its bills in wood.",
                    "Spruce is up this week. Everything is always up this week.",
                    "Pin it, fill it, get paid. I like simple people."}),
            WOODWRIGHT, new Member(WOODWRIGHT, "Tamsin Holt", "Woodwright", Material.IRON_AXE, new String[] {
                    "Marks don't live on the axe. They live on you. Axes break.",
                    "Bring me district wood. The bench knows the difference.",
                    "Heartwood hums near the Old Heart. Don't ask me why."}),
            ARCHIVIST, new Member(ARCHIVIST, "Juniper Quell", "Forest Ledger", Material.BOOK, new String[] {
                    "Every log you've ever cut is in here. Every single one.",
                    "The Cabinet has twenty-eight slots. Most people stop at nine.",
                    "You rode up? Good. Everyone should see the island from here once."}),
            HEART_KEEPER, new Member(HEART_KEEPER, "Old Hazel", "Heartwarden", Material.STICK, new String[] {
                    "She was here before the isle. She'll be here after it.",
                    "No axe has been made that fells her. Fell the young ones round her instead.",
                    "The roots go deeper than the falls. One day I'll show you where."})
    );

    private final ForageIsle isle;
    private final Map<String, UUID> holograms = new HashMap<>();
    private final Map<UUID, Long> talkCooldown = new ConcurrentHashMap<>();
    private NamespacedKey anchorKey;

    ForageCast(ForageIsle isle) {
        this.isle = isle;
        this.anchorKey = new NamespacedKey(isle.plugin(), "grove_cast_anchor");
        hookClicks();
    }

    public static Member member(String role) {
        return MEMBERS.get(role);
    }

    private static String fancyName(String role) {
        return PREFIX + role;
    }

    // ------------------------------------------------------------------ placing

    /**
     * Every start: each member stands at its anchor in forage-isle.yml. A missing one is created there, one that
     * stands elsewhere (an older isle's spot) is moved there, the rest are only shown again.
     */
    void ensureAll() {
        if (!FancyNpcFacade.isAvailable()) {
            isle.plugin().getLogger().warning("Grove cast: FancyNpcs missing — the keepers are not placed.");
            return;
        }
        var yaml = isle.config().yaml();
        boolean auto = yaml.getBoolean("cast.auto-place", true);
        for (String role : ROLES) {
            boolean placed = yaml.getBoolean("cast." + role + ".placed", false);
            if (!placed && !auto) {
                continue;
            }
            double[] at = isle.config().castAnchor(role);
            World world = isle.isleWorld();
            if (at == null || world == null) {
                continue;
            }
            Location loc = new Location(world, at[0], at[1], at[2], isle.config().castYaw(role), 0f);
            spawn(role, loc, false);
            if (!placed) {
                yaml.set("cast." + role + ".placed", true);
                isle.config().save();
            }
        }
        startPlates();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        World world = isle.isleWorld();
        if (world == null || !world.equals(chunk.getWorld())) {
            return;
        }
        for (String role : ROLES) {
            if (!placed(role)) {
                continue;
            }
            double[] at = isle.config().castAnchor(role);
            if (at == null) {
                continue;
            }
            if ((int) Math.floor(at[0]) >> 4 == chunk.getX() && (int) Math.floor(at[2]) >> 4 == chunk.getZ()) {
                Location want = new Location(world, at[0], at[1] + 2.15d, at[2]);
                Bukkit.getScheduler().runTask(isle.plugin(), () -> ensurePlate(role, want));
            }
        }
    }

    public void place(String role, Location at) {
        isle.config().setCastAnchor(role, at.getX(), at.getY(), at.getZ(), at.getYaw());
        isle.config().yaml().set("cast." + role + ".placed", true);
        isle.config().save();
        spawn(role, at, true);
    }

    private void spawn(String role, Location at, boolean moved) {
        Member member = MEMBERS.get(role);
        if (member == null || !FancyNpcFacade.isAvailable()) {
            return;
        }
        try {
            Object manager = FancyNpcFacade.manager();
            if (!FancyNpcFacade.isManagerLoaded(manager)) {
                Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> spawn(role, at, moved), 40L);
                return;
            }
            String name = fancyName(role);
            Object existing = FancyNpcFacade.getNpc(manager, name);
            int visibility = Math.max(16, isle.config().yaml().getInt("cast.visibility-distance", 40));
            if (existing != null) {
                Object data = FancyNpcFacade.data(existing);
                // The anchor in forage-isle.yml is where a keeper stands: one that stands elsewhere (a new isle's
                // config, an anchor edited by hand) walks over on this start instead of keeping the old spot.
                Location stood = FancyNpcFacade.locationOf(existing);
                boolean astray = stood == null || stood.getWorld() == null || !stood.getWorld().equals(at.getWorld())
                        || stood.distanceSquared(at) > 0.25d;
                if (moved || astray) {
                    FancyNpcFacade.setLocation(data, at.clone());
                }
                FancyNpcFacade.applyVisibility(data, visibility);
                applySkin(data, role);
                FancyNpcFacade.moveForAll(existing);
                FancyNpcFacade.updateForAll(existing);
                FancyNpcFacade.spawnForAll(existing);
                if (moved || astray) {
                    FancyNpcFacade.saveNpcs(manager, false);
                }
                if (astray && !moved) {
                    isle.plugin().getLogger().info("Grove cast: " + member.name() + " moved to "
                            + at.getBlockX() + "," + at.getBlockY() + "," + at.getBlockZ()
                            + (stood == null ? "" : " (stood at " + stood.getBlockX() + "," + stood.getBlockY() + ","
                            + stood.getBlockZ() + ")"));
                }
                hideNametag(existing);
                return;
            }
            UUID creator = new UUID(0L, Math.abs(name.hashCode()));
            Object data = FancyNpcFacade.createNpcData(name, creator, at.clone());
            FancyNpcFacade.invoke(data, "setDisplayName", String.class, "<empty>");
            FancyNpcFacade.invokeQuiet(data, "setType", org.bukkit.entity.EntityType.class, org.bukkit.entity.EntityType.PLAYER);
            FancyNpcFacade.invokeQuiet(data, "setShowInTab", boolean.class, false);
            FancyNpcFacade.invokeQuiet(data, "setCollidable", boolean.class, false);
            FancyNpcFacade.invokeQuiet(data, "setTurnToPlayer", boolean.class, true);
            FancyNpcFacade.applyVisibility(data, visibility);
            applySkin(data, role);
            try {
                data.getClass().getMethod("addEquipment", FancyNpcFacade.equipmentSlotClass(), ItemStack.class)
                        .invoke(data, FancyNpcFacade.equipmentSlot("MAINHAND"), new ItemStack(member.hand()));
            } catch (ReflectiveOperationException ignored) {
            }
            Object npc = FancyNpcFacade.adapt(data);
            FancyNpcFacade.invokeQuiet(npc, "setSaveToFile", boolean.class, true);
            FancyNpcFacade.create(npc);
            FancyNpcFacade.register(manager, npc);
            FancyNpcFacade.spawnForAll(npc);
            FancyNpcFacade.saveNpcs(manager, false);
            hideNametag(npc);
            isle.plugin().getLogger().info("Grove cast: " + member.name() + " placed at "
                    + at.getBlockX() + "," + at.getBlockY() + "," + at.getBlockZ());
        } catch (Throwable t) {
            isle.plugin().getLogger().warning("Grove cast: " + member.name() + " could not be placed: " + t.getMessage());
        }
    }

    private void applySkin(Object data, String role) {
        String skin = isle.config().castSkin(role);
        if (skin != null && !skin.isBlank()) {
            try {
                data.getClass().getMethod("setSkin", String.class).invoke(data, skin);
            } catch (Throwable ignored) {
            }
            return;
        }
        String cast = SKINS.get(role);
        if (cast == null) {
            return;
        }
        try {
            de.aetherion.core.npc.CastSkins.apply(isle.plugin(), data, cast, SLIM.contains(role), () -> refreshSkin(role));
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core: the default body
        }
    }

    /** A painted skin finished signing: put it on the member standing now. */
    private void refreshSkin(String role) {
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), fancyName(role));
            if (npc == null) {
                return;
            }
            de.aetherion.core.npc.CastSkins.apply(isle.plugin(), FancyNpcFacade.data(npc), SKINS.get(role),
                    SLIM.contains(role), null);
            FancyNpcFacade.updateForAll(npc);
        } catch (Throwable ignored) {
            // the next start shows it
        }
    }

    public void remove(String role) {
        removeHologram(role);
        isle.config().yaml().set("cast." + role + ".placed", false);
        isle.config().save();
        if (!FancyNpcFacade.isAvailable()) {
            return;
        }
        try {
            Object manager = FancyNpcFacade.manager();
            Object npc = FancyNpcFacade.getNpc(manager, fancyName(role));
            if (npc == null) {
                return;
            }
            FancyNpcFacade.removeFromPlayersQuiet(npc);
            try {
                FancyNpcFacade.unregister(manager, npc);
            } catch (ReflectiveOperationException ignored) {
            }
            FancyNpcFacade.saveNpcs(manager, false);
        } catch (Throwable t) {
            isle.plugin().getLogger().warning("Grove cast remove failed: " + t.getMessage());
        }
    }

    public boolean placed(String role) {
        return isle.config().yaml().getBoolean("cast." + role + ".placed", false);
    }

    private void hideNametag(Object fancyNpc) {
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            try {
                Object entity = null;
                for (String method : List.of("getEntity", "getNpcEntity", "getBukkitEntity")) {
                    try {
                        entity = fancyNpc.getClass().getMethod(method).invoke(fancyNpc);
                        if (entity != null) {
                            break;
                        }
                    } catch (NoSuchMethodException ignored) {
                    }
                }
                if (!(entity instanceof Entity bukkit) || Bukkit.getScoreboardManager() == null) {
                    return;
                }
                var board = Bukkit.getScoreboardManager().getMainScoreboard();
                var team = board.getTeam(HIDE_TEAM);
                if (team == null) {
                    team = board.registerNewTeam(HIDE_TEAM);
                    team.setOption(org.bukkit.scoreboard.Team.Option.NAME_TAG_VISIBILITY,
                            org.bukkit.scoreboard.Team.OptionStatus.NEVER);
                }
                team.addEntity(bukkit);
            } catch (Throwable ignored) {
            }
        }, 5L);
    }

    // ------------------------------------------------------------------ holograms (Farm-style: UUID + PDC, purge strays)

    /**
     * Wipe leftover cast plates (old tags / crashes), then ensure one plate per placed role.
     * Call once on isle start — mirrors {@code IsleCast.purgeStrays + ensureAll}.
     */
    void startPlates() {
        purgeStrayPlates();
        tickHolograms();
    }

    /** Remove every TextDisplay marked as a cast plate (or legacy HOLO_TAG) in the isle world. */
    void purgeStrayPlates() {
        World world = isle.isleWorld();
        if (world != null) {
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof TextDisplay)) {
                    continue;
                }
                var pdc = entity.getPersistentDataContainer();
                if (pdc.has(ForageKeys.castPlate(), PersistentDataType.STRING)
                        || entity.getScoreboardTags().contains(HOLO_TAG)) {
                    entity.remove();
                }
            }
        }
        holograms.clear();
    }

    /** Every ~5 s: at most one name plate per placed member whose chunk is loaded. */
    void tickHolograms() {
        World world = isle.isleWorld();
        if (world == null) {
            return;
        }
        for (String role : ROLES) {
            double[] at = isle.config().castAnchor(role);
            if (at == null || !placed(role)) {
                removeHologram(role);
                continue;
            }
            Location want = new Location(world, at[0], at[1] + 2.15d, at[2]);
            if (!world.isChunkLoaded(want.getBlockX() >> 4, want.getBlockZ() >> 4)) {
                continue;
            }
            ensurePlate(role, want);
        }
    }

    private void ensurePlate(String role, Location want) {
        UUID id = holograms.get(role);
        Entity existing = id == null ? null : Bukkit.getEntity(id);
        if (existing instanceof TextDisplay text && text.isValid()) {
            if (text.getLocation().distanceSquared(want) > 0.01d) {
                text.teleport(want);
            }
            return;
        }
        // Recover by PDC near the anchor (chunk reload) — never spawn a second first.
        TextDisplay recovered = findOwnedPlate(want, role);
        if (recovered != null) {
            holograms.put(role, recovered.getUniqueId());
            if (recovered.getLocation().distanceSquared(want) > 0.01d) {
                recovered.teleport(want);
            }
            cullOtherPlates(want, role, recovered);
            return;
        }
        Member member = MEMBERS.get(role);
        if (member == null || want.getWorld() == null) {
            return;
        }
        cullOtherPlates(want, role, null);
        TextDisplay holo = want.getWorld().spawn(want, TextDisplay.class, t -> {
            t.text(ForageText.legacy("§a§l" + member.name() + "\n§7" + member.title()));
            t.setBillboard(Display.Billboard.CENTER);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setShadowed(true);
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setViewRange(0.4f);
            t.setPersistent(false);
            t.setGravity(false);
            t.setInvulnerable(true);
            t.getPersistentDataContainer().set(ForageKeys.castPlate(), PersistentDataType.STRING, role);
            t.addScoreboardTag(HOLO_TAG);
        });
        holograms.put(role, holo.getUniqueId());
    }

    private static TextDisplay findOwnedPlate(Location at, String role) {
        if (at == null || at.getWorld() == null) {
            return null;
        }
        for (Entity entity : at.getWorld().getNearbyEntities(at, 4, 4, 4)) {
            if (!(entity instanceof TextDisplay text) || !text.isValid()) {
                continue;
            }
            String owned = text.getPersistentDataContainer().get(ForageKeys.castPlate(), PersistentDataType.STRING);
            if (role.equals(owned)) {
                return text;
            }
        }
        return null;
    }

    private static void cullOtherPlates(Location at, String role, TextDisplay keep) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        for (Entity entity : at.getWorld().getNearbyEntities(at, 6, 5, 6)) {
            if (!(entity instanceof TextDisplay display) || display == keep) {
                continue;
            }
            String owned = display.getPersistentDataContainer().get(ForageKeys.castPlate(), PersistentDataType.STRING);
            if (role.equals(owned) || display.getScoreboardTags().contains(HOLO_TAG)) {
                display.remove();
            }
        }
    }

    private void removeHologram(String role) {
        UUID id = holograms.remove(role);
        Entity entity = id == null ? null : Bukkit.getEntity(id);
        if (entity != null) {
            entity.remove();
        }
    }

    void removeHolograms() {
        purgeStrayPlates();
    }

    // ------------------------------------------------------------------ talking

    private void hookClicks() {
        try {
            Class<? extends Event> eventClass = FancyNpcFacade.interactEventClass();
            EventExecutor executor = (listener, event) -> {
                try {
                    FancyNpcFacade.Interact click = FancyNpcFacade.readInteract(event);
                    if (click.player() == null || click.name() == null
                            || !click.name().toLowerCase(Locale.ROOT).startsWith(PREFIX)) {
                        return;
                    }
                    FancyNpcFacade.cancel(event);
                    talk(click.player(), click.name().substring(PREFIX.length()));
                } catch (ReflectiveOperationException ex) {
                    isle.plugin().getLogger().warning("Grove cast click failed: " + ex.getMessage());
                }
            };
            Bukkit.getPluginManager().registerEvent(eventClass, new Listener() {
            }, EventPriority.NORMAL, executor, isle.plugin(), false);
        } catch (ClassNotFoundException | LinkageError ex) {
            isle.plugin().getLogger().info("Grove cast: FancyNpcs interact event not found — use /grove board|bench|ledger.");
        }
    }

    public void talk(Player player, String role) {
        Member member = MEMBERS.get(role);
        if (member == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long cool = talkCooldown.get(player.getUniqueId());
        if (cool != null && cool > now) {
            return;
        }
        talkCooldown.put(player.getUniqueId(), now + 700L);
        if (isle.lesson().deferring(player)) {
            // Isle lesson first (the lesson bar already points the way): one line, no board yet.
            String wait = GroveLesson.t(player,
                    "Miss Canopy's lesson first. The bar up top shows the way. Then my board's yours.",
                    "Erst Miss Canopys Lektion. Die Leiste oben zeigt den Weg. Dann gehört mein Brett dir.");
            if (!bubble(player, role, member, wait, false)) {
                Spoken.line(player, "§a" + member.name() + " §8» §f" + wait);
            }
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.5f, 1.2f);
            return;
        }
        String line = member.lines()[java.util.concurrent.ThreadLocalRandom.current().nextInt(member.lines().length)];
        String strand = strandLine(player, role);
        if (strand != null) {
            line = strand;
        }
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.5f, 1.2f);
        isle.compass().talked(player, role);
        if (HEART_KEEPER.equals(role)) {
            // she has no desk: her words are the visit
            if (!bubble(player, role, member, line, true)) {
                Spoken.line(player, "§a" + member.name() + " §8» §f" + line);
            }
            return;
        }
        // Robb 2026-12-04: talk in the bubble, the board one chip away. Never chat + straight into a menu.
        if (bubble(player, role, member, line, true)) {
            return;
        }
        openBoard(player, role);
    }

    /**
     * The strand's steps at the cast (2026-12-17): Juniper takes one Elderbark Heartwood for the Ledger once the
     * Gloamwood is open ({@code heartwood_shown}); meeting Old Hazel at the Old Heart is the last step on the isle
     * ({@code heart_visited}). Returns what they say instead of a random line, or null.
     */
    private String strandLine(Player player, String role) {
        ForageProfile profile = isle.profiles().get(player);
        if (HEART_KEEPER.equals(role)) {
            if (!profile.flags.add(HEART_VISITED)) {
                return null;
            }
            profile.dirty = true;
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.1f);
            ForageText.note(player, de.aetherion.core.api.BarChrome.Icon.STAR,
                    ForageText.t(player, "§6The Old Heart", "§6Das Alte Herz"), net.kyori.adventure.text.format.NamedTextColor.GOLD,
                    160, ForageText.t(player, "§fYou walked the isle to its heart.", "§fDu bist die Insel bis zu ihrem Herzen gegangen."),
                    ForageText.t(player, "§7Every forest is yours now.", "§7Jeder Wald gehört jetzt dir."));
            return ForageText.t(player,
                    "So you made it up. Not many do. Sit a while. She likes company, though she'll never say.",
                    "Du hast es also hinauf geschafft. Das schaffen nicht viele. Bleib ein wenig. Sie mag Gesellschaft, auch wenn sie es nie sagt.");
        }
        if (!ARCHIVIST.equals(role) || profile.flags.contains(HEARTWOOD_SHOWN)) {
            return null;
        }
        int slot = -1;
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] != null && ELDERBARK.equals(ForageBridge.itemId(contents[i]))) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            return ForageBridge.level(player) >= 20 ? ForageText.t(player,
                    "The Ledger has a page with no wood on it yet: Elderbark Heartwood. One in a few hundred oak logs on this isle has it. Bring me one?",
                    "Das Buch hat eine Seite ohne Holz: Elderbark-Kernholz. In ein paar hundert Eichenstämmen der Insel steckt eins. Bringst du mir eins?")
                    : null;
        }
        ItemStack stack = contents[slot];
        stack.setAmount(stack.getAmount() - 1);
        player.getInventory().setItem(slot, stack.getAmount() <= 0 ? null : stack);
        profile.flags.add(HEARTWOOD_SHOWN);
        profile.dirty = true;
        long coins = Math.max(0, isle.config().tuningInt("heartwood-ledger-coins", 1200));
        int xp = Math.max(0, isle.config().tuningInt("heartwood-ledger-xp", 500));
        if (coins > 0) {
            ForageBridge.coins(player, coins);
        }
        if (xp > 0) {
            ForageBridge.bonus(player, xp);
        }
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.3f);
        ForageText.note(player, de.aetherion.core.api.BarChrome.Icon.CRYSTAL,
                ForageText.t(player, "§dElderbark Heartwood · the Ledger", "§dElderbark-Kernholz · das Buch"),
                net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE, 160,
                "§6+" + ForageText.coins(coins) + ForageText.t(player, " coins", " Münzen") + " §8· §a+" + xp + " Foraging XP",
                ForageText.t(player, "§7Miners haft their fourth pick with it.", "§7Bergleute stielen ihre vierte Spitzhacke damit."));
        return ForageText.t(player,
                "There. That's the grain the old stories mean. Into the Ledger it goes. Thank you.",
                "Da. Das ist die Maserung aus den alten Geschichten. Ab ins Buch damit. Danke.");
    }

    private void openBoard(Player player, String role) {
        switch (role) {
            case BOARD_CLERK -> isle.menus().openBoard(player);
            case WOODWRIGHT -> isle.menus().openBench(player);
            case ARCHIVIST -> isle.menus().openLedger(player);
            default -> {
            }
        }
    }

    /** One line in the talk bubble over the member, and (with {@code chips}) their board and goodbye as chips. */
    private boolean bubble(Player player, String role, Member member, String line, boolean chips) {
        try {
            de.aetherion.core.api.TalkAccess talk = de.aetherion.core.api.AetherServices.talk();
            if (talk == null || !talk.bubbles(player)) {
                return false;
            }
            String id = "forage_cast_" + role;
            double[] at = isle.config().castAnchor(role);
            World world = isle.isleWorld();
            if (at == null || world == null) {
                return false;
            }
            Location anchor = new Location(world, at[0], at[1], at[2]);
            talk.registerSpeaker(new de.aetherion.core.api.TalkAccess.Speaker(id, member.name(), "§a", "isle_hand", () -> anchor));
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
            if (!talk.say(player, id, line)) {
                return false;
            }
            if (chips) {
                boolean german = de.aetherion.core.api.AetherServices.german(player);
                String bye = german ? "Tschüss." : "Bye.";
                de.aetherion.core.api.TalkAccess.Reply leave = new de.aetherion.core.api.TalkAccess.Reply(bye,
                        net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY,
                        () -> talk.say(player, id, german ? "Bis dann." : "See you around."), bye);
                talk.replies(player, id, HEART_KEEPER.equals(role) ? List.of(leave) : List.of(
                        new de.aetherion.core.api.TalkAccess.Reply(german ? "Brett…" : "Board…",
                                net.kyori.adventure.text.format.NamedTextColor.GOLD, () -> openBoard(player, role), null),
                        leave));
            }
            return true;
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    // ------------------------------------------------------------------ DEV move anchors

    public ItemStack anchor(String role) {
        Member member = MEMBERS.get(role);
        ItemStack item = new ItemStack(Material.VILLAGER_SPAWN_EGG);
        ItemMeta meta = item.getItemMeta();
        if (meta != null && member != null) {
            meta.setDisplayName("§2Grove Cast · §f" + member.name());
            meta.setLore(List.of("§7DEV · " + member.title(), "", "§eRight-click a block §7to (re)place here.",
                    "§eSneak + right-click §7removes them."));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(anchorKey, PersistentDataType.STRING, role);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnchor(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getItem() == null || !event.getItem().hasItemMeta()) {
            return;
        }
        String role = event.getItem().getItemMeta().getPersistentDataContainer().get(anchorKey, PersistentDataType.STRING);
        if (role == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!player.hasPermission("aetherion.forage.admin") && !player.hasPermission("aetherion.dev.content")) {
            return;
        }
        if (player.isSneaking()) {
            remove(role);
            player.sendMessage("§eRemoved §f" + MEMBERS.get(role).name() + "§e. The anchor can place them again.");
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Block clicked = event.getClickedBlock();
        Location at = clicked.getRelative(org.bukkit.block.BlockFace.UP).getLocation().add(0.5, 0, 0.5);
        at.setYaw(Math.round(player.getLocation().getYaw() + 180f) % 360);
        place(role, at);
        player.sendMessage("§a" + MEMBERS.get(role).name() + " §7placed at §f" + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ());
    }

    void forget(UUID id) {
        talkCooldown.remove(id);
    }
}
