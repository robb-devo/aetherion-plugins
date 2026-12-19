package de.aetherion.dungeons.run;

import de.aetherion.core.AetherKeys;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BossSpawnAccess;
import de.aetherion.core.api.DeepAccess;
import de.aetherion.core.api.HudMap;
import de.aetherion.core.api.HudStage;
import de.aetherion.core.api.QuestBars;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.core.exile.Say;
import de.aetherion.core.npc.FancyBody;
import de.aetherion.dungeons.bridge.SkillTreeBridge;
import de.aetherion.dungeons.config.Sounds;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.data.Records;
import de.aetherion.dungeons.run.arena.Arena;
import de.aetherion.dungeons.run.world.BuiltRun;
import de.aetherion.dungeons.run.world.Gate;
import de.aetherion.dungeons.run.feature.Secrets;
import de.aetherion.dungeons.run.feature.Shades;
import de.aetherion.dungeons.run.feature.Shrine;
import de.aetherion.dungeons.run.hud.RunMap;
import de.aetherion.dungeons.run.loot.Caskets;
import de.aetherion.dungeons.run.loot.LootTables;
import de.aetherion.dungeons.run.mob.FloorSpec;
import de.aetherion.dungeons.run.mob.FloorTable;
import de.aetherion.dungeons.run.mob.MobHits;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.MonsterKind;
import de.aetherion.dungeons.run.mob.Monsters;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.Role;
import de.aetherion.dungeons.run.pool.Side;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.RoomClass;
import de.aetherion.dungeons.ui.Chips;
import de.aetherion.dungeons.ui.Notes;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * One party's run through a floor (DESIGN.md section 4): the lobby and its ready check, rooms that wake and are
 * cleared, the Warden's hall, the arena and its boss, the Reliquaries behind it and the stair out.
 */
public final class Run implements MoveKit.Host {

    public enum State { LOBBY, RUNNING, WON, LOST, CLOSED }

    /** What the Goal bar says to a player. */
    public record Goal(BarChrome.Icon icon, String text, double progress) {
    }

    private static final String QUEST_LEASE = "deep_run";

    public final RunManager manager;
    public final Plugin plugin;
    public final Tune tune;
    public final Sounds sounds;
    public final FloorTable table;
    public final BuiltRun built;
    public final FloorSpec spec;
    public final RunProgress progress;
    public final Monsters monsters;
    public final Arena arena;
    public final Shades shades;
    public final Secrets secrets;
    public final Shrine shrine;
    public final Caskets caskets;
    private final MoveKit kit;
    private final Random rng = new Random();
    private final LinkedHashSet<UUID> members = new LinkedHashSet<>();
    private final Map<UUID, GameMode> modes = new HashMap<>();
    private final Map<UUID, Integer> where = new HashMap<>();
    private final Map<UUID, Integer> lastRoom = new HashMap<>();
    private final Map<UUID, Set<Integer>> seen = new HashMap<>();
    private final Map<Integer, RoomFight> fights = new HashMap<>();
    private final Set<UUID> ready = new HashSet<>();
    private final String wardenBody;
    private final String wardenSpeaker;
    private Interaction wardenBox;
    private UUID leader;
    private State state = State.LOBBY;
    private int age;
    private int emptyFor;
    private boolean held;
    private int readyBy = -1;
    private int startedAge = -1;
    private int endedAge = -1;
    private int deaths;
    private int seconds;
    private Grade grade;
    private int bossAge = -1;
    private int bossKilledAge = -1;
    private int bossRecalls;
    private boolean bossSeen;
    private boolean bossMissing;

    Run(RunManager manager, BuiltRun built, UUID leader) {
        this.manager = manager;
        this.plugin = manager.plugin;
        this.tune = manager.tune;
        this.sounds = manager.sounds;
        this.table = manager.table;
        this.built = built;
        this.spec = table.floor(built.pool.floor);
        this.progress = new RunProgress(built.plan);
        this.leader = leader;
        this.kit = new MoveKit(plugin, table, sounds, this);
        this.monsters = new Monsters(kit);
        this.monsters.onDeath(this::monsterDied);
        this.caskets = new Caskets(plugin, tune, sounds, built.pool.floor, this::tallyFactor);
        this.arena = new Arena(plugin, built, spec, sounds);
        this.arena.summoner(this::summon);
        this.shades = new Shades(this);
        this.secrets = new Secrets(this);
        this.shrine = new Shrine(this);
        String suffix = built.world.getName().substring(built.world.getName().lastIndexOf('_') + 1);
        this.wardenBody = RunManager.WARDEN_PREFIX + suffix;
        this.wardenSpeaker = "deep_warden_" + suffix;
        standWarden();
    }

    // ------------------------------------------------------------------ who is here

    public int floor() {
        return built.pool.floor;
    }

    public int age() {
        return age;
    }

    public State state() {
        return state;
    }

    public boolean closed() {
        return state == State.CLOSED;
    }

    public boolean has(UUID player) {
        return members.contains(player);
    }

    /**
     * The Undercroft holds the run while its door stands open for the party and nobody has walked through yet (Robb's
     * second run, 2026-12-17: an empty run went down after ten seconds, and the door and the arrows went with it while
     * he was still talking to the Scribe on the way). Held, an empty run stays; let go, it goes as before.
     */
    public void hold(boolean on) {
        held = on;
    }

    /** Everyone of the run, wherever they are right now. */
    public List<UUID> memberIds() {
        return new ArrayList<>(members);
    }

    public int partySize() {
        return Math.max(1, members.size());
    }

    /** Everyone of the run who is in its world, shades too. */
    public List<Player> members() {
        List<Player> out = new ArrayList<>();
        for (UUID id : members) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.getWorld() == built.world) {
                out.add(player);
            }
        }
        return out;
    }

    @Override
    public List<Player> living() {
        List<Player> out = members();
        out.removeIf(player -> shades.is(player) || player.isDead());
        return out;
    }

    @Override
    public FloorSpec floorSpec() {
        return spec;
    }

    @Override
    public Monsters monsters() {
        return monsters;
    }

    public MoveKit kit() {
        return kit;
    }

    public double tallyFactor(Player player) {
        return 1.0 + shrine.effect(player, "tallies");
    }

    // ------------------------------------------------------------------ arriving and leaving

    void add(Player player) {
        members.add(player.getUniqueId());
        modes.putIfAbsent(player.getUniqueId(), player.getGameMode());
        PlacedRoom lobby = built.plan.rooms.get(0);
        player.setFallDistance(0f);
        player.teleport(built.inside(lobby, 0));
        if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            player.setGameMode(GameMode.ADVENTURE);
        }
        QuestBars.suppress(player, QUEST_LEASE);
        DeepAccess deep = AetherServices.deep();
        if (deep != null) {
            deep.runStarted(player, floor());
        }
        HudStage.place(player, table.say(player, spec.name()), Say.t(player, spec.gearEn(), spec.gearDe()));
        sounds.to(player, "floor-arrive");
        monsters.showAll(player);
        caskets.showOwn(player);
        if (state == State.LOBBY && !manager.runs.heard(player.getUniqueId(), "warden")) {
            // a newcomer: once the place card has been read, the Warden calls them over
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (state == State.LOBBY && player.isOnline() && has(player.getUniqueId())) {
                    Chips.notice(player, wardenSpeaker);
                }
            }, 60L);
        }
    }

    /** Gives back what the run changed on a player (a shade's state, an oath, the game mode); they stay in it. */
    void restore(Player player) {
        shades.release(player);
        shrine.release(player);
        GameMode mode = modes.remove(player.getUniqueId());
        if (mode != null && player.getGameMode() == GameMode.ADVENTURE) {
            player.setGameMode(mode);
        }
    }

    /** Takes the player out of the run's books and gives back what the run changed on them. */
    void remove(Player player) {
        UUID id = player.getUniqueId();
        if (!members.remove(id)) {
            return;
        }
        restore(player);
        ready.remove(id);
        where.remove(id);
        lastRoom.remove(id);
        seen.remove(id);
        manager.hud.remove(player);
        QuestBars.release(player, QUEST_LEASE);
        DeepAccess deep = AetherServices.deep();
        if (deep != null) {
            deep.runEnded(player);
        }
        if (id.equals(leader) && !members.isEmpty()) {
            leader = members.iterator().next();
        }
    }

    // ------------------------------------------------------------------ the lobby

    private void standWarden() {
        PlacedRoom lobby = built.plan.rooms.get(0);
        Mark mark = lobby.room.mark("warden");
        if (mark == null) {
            return;
        }
        Location at = built.at(lobby, mark);
        Chips.speaker(wardenSpeaker, "Gate Warden", "Torwächter", "§e", () -> at);
        boolean body = false;
        try {
            body = FancyBody.available() && FancyBody.spawn(new FancyBody.Spec(plugin, wardenBody, at)
                    .skin("dungeon_gate_warden", false).turnToPlayer(true, 8));
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().warning("The Gate Warden has no body: " + e);
        }
        if (!body) {
            wardenBox = at.getWorld().spawn(at, Interaction.class, i -> {
                i.setPersistent(false);
                i.setInteractionWidth(1.0f);
                i.setInteractionHeight(2.0f);
                i.setResponsive(true);
            });
        }
    }

    String wardenBody() {
        return wardenBody;
    }

    /** A click on the Gate Warden's shade: "Ready?" */
    void askReady(Player player) {
        if (state != State.LOBBY || !has(player.getUniqueId())) {
            return;
        }
        if (ready.contains(player.getUniqueId())) {
            Notes.lane(player, Say.t(player, "§7You are ready. Waiting for the others.",
                    "§7Du bist bereit. Die anderen fehlen noch."));
            return;
        }
        List<TalkAccess.Reply> replies = List.of(
                TalkAccess.Reply.of(Say.t(player, "Ready", "Bereit"), NamedTextColor.GREEN, () -> ready(player)),
                TalkAccess.Reply.of(Say.t(player, "Not yet", "Noch nicht"), NamedTextColor.DARK_GRAY, () -> { }));
        // a newcomer's first descent: two lines on how a run goes before the question (once, in the player's record)
        boolean first = !manager.runs.heard(player.getUniqueId(), "warden");
        List<String> lines = new ArrayList<>(first ? wardenFirst(player) : List.of());
        lines.add(Say.t(player, "Ready?", "Bereit?"));
        if (!Chips.ask(player, wardenSpeaker, lines, replies)) {
            ready(player);
        } else if (first) {
            manager.runs.hear(player.getUniqueId(), "warden");
        }
    }

    /** The Gate Warden's first words to a newcomer (Robb's first run 2026-12-17: "keinerlei weg weiser"). */
    private static List<String> wardenFirst(Player player) {
        return List.of(
                Say.t(player, "Beyond these bars the rooms are shuffled anew on every descent. Step into one and it "
                                + "wakes; clear it and its bars lift.",
                        "Hinter diesen Gittern ordnen sich die Räume bei jedem Abstieg neu. Betretet ihr einen, "
                                + "erwacht er; räumt ihn, dann heben sich seine Gitter."),
                Say.t(player, "The arrow top right and your compass point to the next room. Whoever falls becomes a "
                                + "ghost: sneak beside their body to bring them back.",
                        "Der Pfeil oben rechts und dein Kompass zeigen den nächsten Raum. Wer fällt, wird zum "
                                + "Geist: schleicht neben seiner Leiche, um ihn zurückzuholen."));
    }

    private void ready(Player player) {
        if (state != State.LOBBY || !has(player.getUniqueId()) || !ready.add(player.getUniqueId())) {
            return;
        }
        sounds.at(player.getLocation(), "ready");
        if (player.getUniqueId().equals(leader) && readyBy < 0) {
            readyBy = age + tune.ticks("run.ready-seconds");
        }
    }

    private void lobby() {
        List<Player> here = members();
        if (here.isEmpty()) {
            return;
        }
        boolean all = true;
        for (Player player : here) {
            all &= ready.contains(player.getUniqueId());
        }
        if (all || (readyBy >= 0 && age >= readyBy)) {
            begin();
        }
    }

    private void begin() {
        state = State.RUNNING;
        startedAge = age;
        progress.begin();
        syncGates();
        PlacedRoom lobby = built.plan.rooms.get(0);
        sounds.at(new Location(built.world, lobby.cx + 0.5, built.floorY + 1, lobby.cz + 0.5), "run-start");
        dismissWarden();
        manager.runBegan(this);
    }

    private void dismissWarden() {
        try {
            FancyBody.remove(wardenBody);
        } catch (RuntimeException | LinkageError ignored) {
            // no bodies on this backend
        }
        if (wardenBox != null) {
            wardenBox.remove();
            wardenBox = null;
        }
        Chips.drop(wardenSpeaker);
    }

    /** A click on something in the run's world: true when the run took it. */
    boolean click(Player player, Entity clicked) {
        if (!has(player.getUniqueId()) || shades.is(player)) {
            return false;
        }
        if (wardenBox != null && clicked.getUniqueId().equals(wardenBox.getUniqueId())) {
            askReady(player);
            return true;
        }
        return caskets.click(player, clicked) || shrine.click(player, clicked);
    }

    // ------------------------------------------------------------------ the tick

    void tick() {
        if (state == State.CLOSED) {
            return;
        }
        age++;
        List<Player> here = members();
        emptyFor = here.isEmpty() && !held ? emptyFor + 1 : 0;
        if (emptyFor > 200) {
            manager.close(this, "empty");
            return;
        }
        monsters.tick(age);
        if (age % 2 == 0) {
            shades.tick();
        }
        if (age % 5 == 0) {
            track(here);
            if (state == State.CLOSED) {
                return;
            }
            for (RoomFight fight : new ArrayList<>(fights.values())) {
                fight.tick();
            }
        }
        if (age % 10 == 0) {
            if (state == State.LOBBY) {
                lobby();
            }
            manager.hud.update(this);
            caskets.sight(here, SkillTreeBridge::chestSight);
        }
        if (age % 20 == 0) {
            watchBoss();
            if ((state == State.RUNNING || state == State.LOBBY) && !here.isEmpty() && living().isEmpty()
                    && shades.count() > 0) {
                lose();
            }
        }
        if (state == State.WON && age - endedAge > tune.ticks("run.linger-seconds")) {
            manager.close(this, "won");
        } else if (state == State.LOST && age - endedAge > tune.i("run.lost-linger-ticks")) {
            manager.close(this, "lost");
        }
    }

    private void track(List<Player> here) {
        int inset = tune.i("run.wake-inset");
        int depth = tune.i("run.void-depth");
        Set<Integer> wake = new HashSet<>();
        PlacedRoom exit = built.plan.first(Role.EXIT);
        Mark out = exit == null ? null : exit.room.mark("exit");
        int[] stair = out != null && out.box() ? built.box(exit, out) : null;
        for (Player player : here) {
            UUID id = player.getUniqueId();
            Location at = player.getLocation();
            if (at.getY() < built.floorY - depth) {
                player.setFallDistance(0f);
                player.teleport(safeFloor(player));
                continue;
            }
            PlacedRoom room = built.roomAt(at.getX(), at.getZ());
            int index = room == null ? -1 : room.index;
            where.put(id, index);
            if (room == null) {
                continue;
            }
            lastRoom.put(id, index);
            if (seen.computeIfAbsent(id, key -> new HashSet<>()).add(index) && index != 0) {
                HudStage.caption(player, table.say(player, room.room.title), 60);
            }
            if (!shades.is(player) && progress.stage(index) == RunProgress.Stage.OPEN
                    && room.contains(at.getX(), at.getZ(), inset)) {
                wake.add(index);
            }
            if (state == State.WON && stair != null && at.getBlockX() >= stair[0] && at.getBlockX() <= stair[3]
                    && at.getBlockZ() >= stair[2] && at.getBlockZ() <= stair[5] && at.getBlockY() >= stair[1] - 1
                    && at.getBlockY() <= stair[4] + 1) {
                sounds.to(player, "stair-out");
                manager.leave(player, true);
            }
        }
        for (int index : wake) {
            wake(built.plan.rooms.get(index));
        }
    }

    // ------------------------------------------------------------------ rooms

    private void wake(PlacedRoom room) {
        if (!progress.enter(room.index)) {
            return;
        }
        syncGates();
        Location middle = new Location(built.world, room.cx + 0.5, built.floorY + 1, room.cz + 0.5);
        sounds.at(middle, "room-wake");
        // nobody is pulled in and no door falls behind the party: whoever is still outside walks in through it
        if (room.role == Role.BOSS) {
            callBoss();
        } else {
            fights.put(room.index, new RoomFight(this, room, room.role == Role.WARDEN ? RoomClass.WARDEN
                    : room.room.cls));
        }
    }

    void roomCleared(PlacedRoom room) {
        fights.remove(room.index);
        for (Monster monster : monsters.all()) {
            if (monster.room == room.index) {
                monsters.slay(monster);
            }
        }
        progress.clear(room.index);
        syncGates();
        Location middle = new Location(built.world, room.cx + 0.5, built.floorY + 1, room.cz + 0.5);
        sounds.at(middle, "room-clear");
        if (tune.b("shade.ghost.rise-on-clear")) {
            shades.riseAll();
        }
        boolean pays = room.role == Role.BRANCH || room.role == Role.WARDEN;
        if (pays && room.room.loot != null) {
            LootTables.Kind kind = room.role == Role.WARDEN ? LootTables.Kind.WARDEN : LootTables.Kind.ROOM;
            Location at = built.onFloor(room, room.room.loot);
            float yaw = (float) Math.toDegrees(Math.atan2(-(middle.getX() - at.getX()), middle.getZ() - at.getZ()));
            // one casket per member, each seen and opened by its owner alone (shades and those elsewhere included)
            caskets.placeEach(kind, at, yaw, memberIds(), player -> casketDraws(player, kind));
        }
        if (room.role == Role.WARDEN) {
            sounds.at(middle, "key");
            for (Player player : members()) {
                Notes.feed(player, BarChrome.Icon.GATE_OPEN, Say.t(player, "The Warden's key", "Der Schlüssel des Wärters"),
                        Notes.GOLD, List.of(Say.t(player, "§7The arena stands open.", "§7Die Arena steht offen.")), 90);
            }
        }
    }

    private void monsterDied(Monster monster) {
        RoomFight fight = fights.get(monster.room);
        if (fight != null && !monster.thing) {
            fight.slain++;
            fight.lastHurt = age;
        }
    }

    /** Lifts and drops the gates as the rooms' stages say. */
    private void syncGates() {
        for (int i = 0; i < built.plan.links.size(); i++) {
            Link link = built.plan.links.get(i);
            boolean open = progress.open(link);
            boolean moved = false;
            Location at = null;
            for (Gate gate : built.gates.getOrDefault(i, List.of())) {
                if (gate.set(plugin, open)) {
                    moved = true;
                    at = gate.middle();
                }
            }
            if (moved) {
                sounds.at(at, open ? "gate-open" : "gate-shut");
            }
        }
    }

    /** What a casket of a kind holds for a player (the tree's chest nodes counted). */
    public List<LootTables.Draw> casketDraws(Player player, LootTables.Kind kind) {
        List<LootTables.Draw> draws = new ArrayList<>(manager.loot.casket(floor(), kind, rng));
        if (!draws.isEmpty() && SkillTreeBridge.doubleItem(player)) {
            draws.add(draws.get(0));
        }
        if (SkillTreeBridge.extraItem(player)) {
            LootTables.Draw extra = manager.loot.extra(floor(), kind, rng);
            if (extra != null) {
                draws.add(extra);
            }
        }
        return draws;
    }

    // ------------------------------------------------------------------ hits

    /** A monster's plain blow landed on a player: the vanilla hit is dropped, ours is dealt. */
    void plainBlow(Monster monster, Player player) {
        if (shades.is(player) || monster.thing || monster.action != null) {
            return;
        }
        if (kit.hit(player, monster, 1.0) > 0.0) {
            sounds.at(player.getLocation(), "player-hurt");
            monsters.struck(monster);
        }
    }

    /** What a player's hit on a monster is worth with their oath. */
    double dealt(Player attacker, double damage) {
        double share = shrine.effect(attacker, "damage-dealt");
        var max = attacker.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
        if (max != null && attacker.getHealth() < max.getValue() / 2.0) {
            share += shrine.effect(attacker, "damage-dealt-low");
        }
        return Math.max(0.0, damage * (1.0 + share));
    }

    /** A monster was hit: its room's fight is alive. Returns what the vanilla event must carry. */
    double monsterHurt(Monster monster, Entity attacker, double damage) {
        RoomFight fight = fights.get(monster.room);
        if (fight != null) {
            fight.lastHurt = age;
        }
        double out = monsters.hurt(monster, attacker, damage);
        if (out > 0.0 && attacker instanceof Player killer) {
            double heal = shrine.effect(killer, "heal-on-kill");
            var max = killer.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
            if (heal > 0.0 && max != null && !killer.isDead()) {
                killer.setHealth(Math.min(max.getValue(), killer.getHealth() + max.getValue() * heal));
            }
        }
        return out;
    }

    /** A hit would have killed the player: they fall and wait as a shade. */
    void fall(Player player) {
        fall(player, null, null);
    }

    /**
     * The same with what struck them (Robb 2026-12-18: "wenn man im dungeon stirbt, brauchs nen todes screen"): the
     * fallen gets the death screen in our own ink, no vanilla title, no chat.
     */
    void fall(Player player, Entity attacker, org.bukkit.event.entity.EntityDamageEvent.DamageCause cause) {
        if (shades.is(player)) {
            return;
        }
        deaths++;
        shades.fall(player);
        if (cause == null && player.getLastDamageCause() != null) {
            cause = player.getLastDamageCause().getCause();
        }
        deathScreen(player, culprit(player, attacker, cause));
        for (Player other : members()) {
            Notes.feed(other, BarChrome.Icon.SKULL, Say.t(other, player.getName() + " has fallen",
                    player.getName() + " ist gefallen"), Notes.RED,
                    List.of(Say.t(other, "§7Sneak beside their body for a few seconds to revive them.",
                            "§7Schleiche ein paar Sekunden neben der Leiche, um wiederzubeleben.")),
                    70);
        }
    }

    /** What struck the player down, for the death screen: [English, German]. */
    private String[] culprit(Player player, Entity attacker, org.bukkit.event.entity.EntityDamageEvent.DamageCause cause) {
        Monster monster = attacker == null ? null : monsters.of(attacker);
        if (monster != null) {
            return new String[] {monster.kind.name(), monster.kind.name()};
        }
        if (attacker instanceof LivingEntity living && living.getCustomName() != null) {
            String name = org.bukkit.ChatColor.stripColor(living.getCustomName());
            return new String[] {name, name};
        }
        if (cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.VOID) {
            return new String[] {"the void beneath the floor", "die Leere unter dem Boden"};
        }
        if (cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.FALL) {
            return new String[] {"a long fall", "einen tiefen Sturz"};
        }
        if (cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.FIRE
                || cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.FIRE_TICK
                || cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.LAVA) {
            return new String[] {"flames", "Flammen"};
        }
        if (cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            return new String[] {"a blast", "eine Explosion"};
        }
        return new String[] {"the Deep", "die Tiefe"};
    }

    /** The death screen: what happened, what the fallen is now, what comes next. A scroll in the run's own ink. */
    private void deathScreen(Player player, String[] culprit) {
        int standing = 0;
        for (Player other : members()) {
            if (!shades.is(other) && !other.isDead()) {
                standing++;
            }
        }
        String by = Say.t(player, culprit[0], culprit[1]);
        List<String> rows = new java.util.ArrayList<>();
        rows.add(Say.t(player, "Struck down by " + by + ".", "Niedergestreckt von " + by + "."));
        if (standing > 0) {
            rows.add(Say.t(player, "You drift on as a ghost beside your body. You deal no blows and touch nothing.",
                    "Du schwebst als Geist neben deinem Körper. Du schlägst nicht zu und berührst nichts."));
            rows.add(Say.t(player, standing + (standing == 1 ? " ally still stands." : " allies still stand.")
                            + " One of them sneaks beside your body for a few seconds to raise you.",
                    (standing == 1 ? "Ein Verbündeter steht noch." : standing + " Verbündete stehen noch.")
                            + " Einer schleicht ein paar Sekunden neben deinen Körper und holt dich zurück."));
            rows.add(Say.t(player, "If the boss falls, everyone rises. If the last one falls, the run is lost.",
                    "Fällt der Boss, stehen alle wieder auf. Fällt der Letzte, ist der Lauf verloren."));
        } else {
            rows.add(Say.t(player, "No one is left to raise you. The run is lost and your Tallies are kept.",
                    "Niemand ist übrig, der dich holt. Der Lauf ist verloren, deine Kerben bleiben."));
        }
        String title = Say.t(player, "You have fallen", "Du bist gefallen");
        String hint = Say.t(player, "Nothing is lost: gear, levels and loot stay yours.",
                "Nichts geht verloren: Ausrüstung, Stufen und Beute bleiben dir.");
        sounds.to(player, "player-fall");
        if (!HudStage.scroll(player, Say.t(player, "The Deep", "Die Tiefe"), title, rows, hint, 200)) {
            HudStage.place(player, title, rows.get(0));
        }
    }

    /** Whole floor for a player who fell out of the world or into a pit: just inside the room they were in. */
    public Location safeFloor(Player player) {
        Integer index = lastRoom.get(player.getUniqueId());
        PlacedRoom room = built.plan.rooms.get(index == null ? 0 : index);
        return built.inside(room, tune.i("run.wake-inset") + 1);
    }

    // ------------------------------------------------------------------ the boss

    private PlacedRoom bossRoom() {
        return built.plan.first(Role.BOSS);
    }

    private boolean bossFight() {
        PlacedRoom room = bossRoom();
        return state == State.RUNNING && room != null && progress.stage(room.index) == RunProgress.Stage.ACTIVE;
    }

    private void callBoss() {
        PlacedRoom room = bossRoom();
        Mark mark = room.room.mark("boss");
        Location at = mark != null ? built.at(room, mark)
                : new Location(built.world, room.cx + 0.5, built.floorY + 1, room.cz + 0.5);
        bossAge = age;
        bossSeen = false;
        bossKilledAge = -1;
        sounds.at(at, "boss-wake");
        BossSpawnAccess bosses = AetherServices.bosses();
        List<Player> living = living();
        Player caller = Bukkit.getPlayer(leader);
        if (caller == null || !living.contains(caller)) {
            caller = living.isEmpty() ? null : living.get(0);
        }
        boolean called = false;
        if (bosses != null && caller != null && !spec.boss().isBlank()) {
            try {
                called = bosses.spawn(spec.boss(), at, caller);
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().warning("The boss " + spec.boss() + " could not be called: " + e);
            }
        }
        bossMissing = !called;
        if (!called) {
            plugin.getLogger().warning("Floor " + floor() + ": no boss " + spec.boss()
                    + " on this backend; the way out opens without a fight and the run is not recorded.");
        }
    }

    /** A monster the boss calls into its arena (Roll Call): not part of a room's waves, gone with the boss. */
    private boolean summon(String kindId, Location at) {
        PlacedRoom room = bossRoom();
        MonsterKind kind = spec.monsters().get(kindId);
        if (room == null || kind == null || !bossFight() || bossKilledAge >= 0) {
            return false;
        }
        ConfigurationSection numbers = spec.arena() == null ? null : spec.arena().getConfigurationSection("roll-call");
        int cap = numbers == null ? 6 : numbers.getInt("max-alive", 6);
        if (monsters.inRoom(room.index) >= cap) {
            return false;
        }
        double share = 1.0 + table.partyHealthPerExtra * Math.max(0, partySize() - 1);
        return monsters.spawn(kind, at, room.index, kind.health() * share, false) != null;
    }

    private boolean bossAlive() {
        for (LivingEntity entity : built.world.getLivingEntities()) {
            if (!entity.isDead() && entity.getPersistentDataContainer().has(AetherKeys.BOSS_ID, PersistentDataType.STRING)) {
                return true;
            }
        }
        return false;
    }

    /** A boss of BossEngine died in this world. */
    void bossDied() {
        if (bossFight()) {
            bossKilledAge = age;
        }
    }

    private void watchBoss() {
        if (!bossFight()) {
            return;
        }
        if (bossMissing) {
            if (age - bossAge > 100) {
                win(false);
            }
            return;
        }
        if (bossAlive()) {
            bossSeen = true;
            return;
        }
        if (bossKilledAge >= 0) {
            if (age - bossKilledAge >= 30) {
                win(true);
            }
            return;
        }
        if (!bossSeen && age - bossAge < 200) {
            return;
        }
        // it vanished without dying
        if (bossRecalls++ < tune.i("run.boss-recalls")) {
            callBoss();
        } else {
            win(false);
        }
    }

    // ------------------------------------------------------------------ the end

    private void win(boolean beaten) {
        PlacedRoom room = bossRoom();
        state = State.WON;
        endedAge = age;
        seconds = Math.max(1, (age - Math.max(0, startedAge)) / 20);
        progress.clear(room.index);
        for (Monster monster : new ArrayList<>(monsters.all())) {
            if (monster.room == room.index) {
                monsters.slay(monster);
            }
        }
        syncGates();
        shades.riseAll();
        int branches = 0;
        for (PlacedRoom placed : built.plan.rooms) {
            if (placed.role == Role.BRANCH) {
                branches++;
            }
        }
        grade = beaten ? Grade.of(new Grade.Tally(seconds, built.pool.parSeconds, deaths, secrets.found(),
                secrets.total(), progress.branchesCleared(), branches), manager.gradeRules) : Grade.D;
        List<Player> here = members();
        List<String> names = new ArrayList<>();
        DeepAccess deep = AetherServices.deep();
        PlacedRoom exit = built.plan.first(Role.EXIT);
        List<Mark> spots = exit == null ? List.of() : exit.room.marks("reliquary");
        int n = 0;
        for (Player player : here) {
            names.add(player.getName());
            if (beaten) {
                manager.runs.record(player.getUniqueId(), floor(), seconds, grade);
            }
            if (deep != null) {
                long tallies = Math.round(manager.loot.gradeTallies(grade) * tallyFactor(player));
                int shards = manager.loot.gradeShards(grade);
                deep.addTallies(player, tallies);
                deep.addShards(player, floor(), shards);
                Notes.feed(player, BarChrome.Icon.STAR, Say.t(player, "Grade ", "Wertung ") + grade.name(), Notes.GOLD,
                        List.of("§f" + tallies + " §7" + Say.t(player, "Tallies", "Kerben"),
                                "§f" + shards + " §7" + Say.t(player, "Core shards", "Kernsplitter")), 100);
            }
            if (exit != null) {
                Location at = spots.isEmpty()
                        ? new Location(built.world, exit.cx + 0.5 + (n - here.size() / 2.0) * 2.0, built.floorY + 1,
                        exit.cz + 0.5)
                        : built.at(exit, spots.get(n % spots.size()));
                Location middle = new Location(built.world, exit.cx + 0.5, at.getY(), exit.cz + 0.5);
                float yaw = spots.isEmpty() || !spots.get(n % spots.size()).hasYaw()
                        ? (float) Math.toDegrees(Math.atan2(-(middle.getX() - at.getX()), middle.getZ() - at.getZ()))
                        : at.getYaw();
                caskets.place(LootTables.Kind.RELIQUARY, at, yaw, player.getUniqueId(), this::reliquaryDraws);
            }
            n++;
            card(player);
            sounds.to(player, "run-won");
        }
        if (beaten && !names.isEmpty()) {
            manager.records.add(floor(), new Records.Row(List.copyOf(names), seconds, grade, LocalDate.now().toString()));
        }
        manager.runWon(this, beaten);
    }

    private List<LootTables.Draw> reliquaryDraws(Player player) {
        int rolls = manager.loot.reliquaryRolls(grade, rng) + (int) Math.round(shrine.effect(player, "extra-roll"))
                + SkillTreeBridge.bossExtra(player);
        return manager.loot.reliquary(floor(), grade, rolls, SkillTreeBridge.rareFactor(player), rng);
    }

    /** The end card: grade, time, deaths, secrets. */
    private void card(Player player) {
        List<String> rows = List.of(
                Say.t(player, "Time ", "Zeit ") + Grade.clock(seconds) + Say.t(player, "  (par ", "  (Soll ")
                        + Grade.clock(built.pool.parSeconds) + ")",
                Say.t(player, "Deaths ", "Tode ") + deaths,
                Say.t(player, "Secrets ", "Geheimnisse ") + secrets.found() + " / " + secrets.total(),
                Say.t(player, "Side rooms ", "Nebenräume ") + progress.branchesCleared());
        String title = Say.t(player, "Grade ", "Wertung ") + grade.name();
        sounds.to(player, "end-card");
        if (!HudStage.scroll(player, table.say(player, spec.name()), title, rows,
                Say.t(player, "Your Reliquary waits by the stair.", "Dein Reliquiar wartet an der Treppe."), 160)) {
            HudStage.place(player, title, rows.get(0));
        }
    }

    private void lose() {
        state = State.LOST;
        endedAge = age;
        DeepAccess deep = AetherServices.deep();
        long tallies = tune.i("run.lost-tallies");
        for (Player player : members()) {
            sounds.to(player, "run-lost");
            String lostTitle = Say.t(player, "The run is lost", "Der Lauf ist verloren");
            String everyone = Say.t(player, "Everyone has fallen.", "Alle sind gefallen.");
            List<String> lostRows = new java.util.ArrayList<>();
            lostRows.add(everyone);
            if (tallies > 0) {
                lostRows.add(Say.t(player, "The Deep keeps you. " + tallies + " Tallies are yours.",
                        "Die Tiefe behält euch. " + tallies + " Kerben gehören euch."));
            }
            lostRows.add(Say.t(player, "You are taken back to the Undercroft in a moment.",
                    "Gleich geht es zurück in die Gruft."));
            if (!HudStage.scroll(player, Say.t(player, "The Deep", "Die Tiefe"), lostTitle, lostRows,
                    Say.t(player, "Nothing is lost: gear, levels and loot stay yours.",
                            "Nichts geht verloren: Ausrüstung, Stufen und Beute bleiben dir."), 60)) {
                HudStage.place(player, lostTitle, everyone);
            }
            if (deep != null && tallies > 0) {
                deep.addTallies(player, tallies);
                Notes.feed(player, BarChrome.Icon.SKULL, Say.t(player, "The Deep keeps you", "Die Tiefe behält euch"),
                        Notes.RED, List.of("§f" + tallies + " §7" + Say.t(player, "Tallies", "Kerben")), 90);
            }
        }
    }

    /** The run is over: everything it put into the world and on the screen goes. */
    void shut() {
        state = State.CLOSED;
        monsters.clear();
        dismissWarden();
        shrine.close();
        BossSpawnAccess bosses = AetherServices.bosses();
        if (bosses != null) {
            try {
                bosses.despawnInWorld(built.world);
            } catch (RuntimeException | LinkageError ignored) {
                // nothing of BossEngine stood here
            }
        }
    }

    public int seconds() {
        return state == State.WON || state == State.LOST ? seconds
                : startedAge < 0 ? 0 : (age - startedAge) / 20;
    }

    public Grade grade() {
        return grade;
    }

    public int deaths() {
        return deaths;
    }

    // ------------------------------------------------------------------ what the HUD reads

    public Goal goal(Player player) {
        if (shades.is(player)) {
            return new Goal(BarChrome.Icon.SKULL, Say.t(player, "You are a ghost · an ally must sneak at your body",
                    "Du bist ein Geist · ein Gefährte muss an deiner Leiche schleichen"), 0.0);
        }
        switch (state) {
            case LOBBY -> {
                // the count and the wait go on the card's second row (clockLine): the first stays short enough to read
                int need = Math.max(1, members().size());
                return new Goal(BarChrome.Icon.GATE, Say.t(player, "Speak to the Gate Warden", "Sprich mit dem Torwächter"),
                        ready.size() / (double) need);
            }
            case WON -> {
                int left = Math.max(0, (tune.ticks("run.linger-seconds") - (age - endedAge)) / 20);
                return new Goal(BarChrome.Icon.GATE_OPEN, Say.t(player, "Open your Reliquary, then take the stair · ",
                        "Öffne dein Reliquiar, dann nimm die Treppe · ") + Grade.clock(left), 1.0);
            }
            case LOST -> {
                return new Goal(BarChrome.Icon.SKULL, Say.t(player, "The run is lost", "Der Lauf ist verloren"), 0.0);
            }
            default -> {
            }
        }
        if (bossFight()) {
            return new Goal(BarChrome.Icon.CROWN, Say.t(player, "Defeat ", "Besiege: ")
                    + table.say(player, spec.bossName()), 1.0);
        }
        int active = progress.active();
        RoomFight fight = active < 0 ? null : fights.get(active);
        if (fight != null) {
            String title = table.say(player, fight.room.room.title);
            double share = fight.total() <= 0 ? 0.0 : 1.0 - fight.left() / (double) fight.total();
            return new Goal(BarChrome.Icon.CHAMBER, title + " · " + Say.t(player, "foes left ", "Gegner übrig ")
                    + fight.left(), share);
        }
        int[] won = progress.fights();
        if (progress.wardenDown()) {
            return new Goal(BarChrome.Icon.GATE_OPEN, Say.t(player, "The arena stands open", "Die Arena steht offen"), 1.0);
        }
        return new Goal(BarChrome.Icon.CHAMBER, Say.t(player, "Go deeper · rooms ", "Tiefer hinab · Räume ") + won[0] + "/"
                + won[1], won[1] == 0 ? 0.0 : won[0] / (double) won[1]);
    }

    /**
     * The card's second row: the clock against the floor's par; in the lobby, before the clock runs, who is ready and
     * how long the others still have once the leader is.
     */
    public String clockLine(Player reader) {
        String par = "§7" + Say.t(reader, "par ", "Soll ") + "§f" + Grade.clock(built.pool.parSeconds);
        if (state == State.LOBBY) {
            // once the leader is ready the countdown takes the par's place (the row holds one of them)
            String then = readyBy < 0 ? par : "§7" + Say.t(reader, "starts in ", "Start in ") + "§f"
                    + Math.max(0, (readyBy - age) / 20) + "s";
            return "§7" + Say.t(reader, "Ready ", "Bereit ") + "§f" + ready.size() + "/" + Math.max(1, members().size())
                    + " §8· " + then;
        }
        return "§7" + Say.t(reader, "Time ", "Zeit ") + "§f" + Grade.clock(seconds()) + " §8· " + par;
    }

    /**
     * The way on the card: " · ↗ 42m" to {@link #next} (the HUD draws the arrow in the card's header), nothing when
     * the player stands close to it or there is nowhere to go.
     */
    public String way(Player player) {
        Location to = next(player);
        if (to == null) {
            return "";
        }
        Location from = player.getLocation();
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double far = Math.sqrt(dx * dx + dz * dz);
        if (far < tune.d("map.way-min-blocks")) {
            return "";
        }
        return " §8· §e" + arrow(from.getYaw(), dx, dz) + " §7" + Math.round(far) + "m";
    }

    private static final String ARROWS = "\u2191\u2197\u2192\u2198\u2193\u2199\u2190\u2196";

    /** The arrow (eighths clockwise from straight ahead) for a direction seen with this view. */
    public static String arrow(float yaw, double dx, double dz) {
        double toward = Math.toDegrees(Math.atan2(-dx, dz));
        double delta = ((toward - yaw) % 360.0 + 540.0) % 360.0 - 180.0;
        int index = (int) Math.round(delta / 45.0);
        return String.valueOf(ARROWS.charAt(((index % 8) + 8) % 8));
    }

    /**
     * Where this player goes next (the card's arrow and the compass's mark), or null when they stand where the work
     * is: the Gate Warden in the lobby, the room that fights (unless they are in it), else the next open room of the
     * way (the spine first, then a side room), after the boss their own Reliquary, then the stair out.
     */
    public Location next(Player player) {
        if (state == State.CLOSED || state == State.LOST || shades.is(player)) {
            return null;
        }
        if (state == State.LOBBY) {
            return ready.contains(player.getUniqueId()) ? null : wardenSpot();
        }
        if (state == State.WON) {
            for (Caskets.Casket casket : caskets.all()) {
                if (!casket.opened() && player.getUniqueId().equals(casket.owner())) {
                    return casket.at();
                }
            }
            return stairSpot();
        }
        Integer at = where.get(player.getUniqueId());
        int active = progress.active();
        if (active >= 0) {
            return at != null && at == active ? null : doorOf(built.plan.rooms.get(active));
        }
        PlacedRoom side = null;
        for (PlacedRoom room : built.plan.rooms) {
            if (progress.stage(room.index) != RunProgress.Stage.OPEN) {
                continue;
            }
            if (room.role.spine()) {
                return doorOf(room);
            }
            if (side == null) {
                side = room;
            }
        }
        return side == null ? null : doorOf(side);
    }

    private Location wardenSpot() {
        PlacedRoom lobby = built.plan.rooms.get(0);
        Mark mark = lobby.room.mark("warden");
        return mark == null ? null : built.at(lobby, mark);
    }

    private Location stairSpot() {
        PlacedRoom exit = built.plan.first(Role.EXIT);
        if (exit == null) {
            return null;
        }
        Mark out = exit.room.mark("exit");
        if (out == null || !out.box()) {
            return new Location(built.world, exit.cx + 0.5, built.floorY + 1, exit.cz + 0.5);
        }
        int[] box = built.box(exit, out);
        return new Location(built.world, (box[0] + box[3] + 1) / 2.0, box[1], (box[2] + box[5] + 1) / 2.0);
    }

    /** Just inside the door a room is entered through (its middle for the lobby). */
    private Location doorOf(PlacedRoom room) {
        Side in = room.entry();
        if (in == null) {
            return new Location(built.world, room.cx + 0.5, built.floorY + 1, room.cz + 0.5);
        }
        double[] mouth = room.mouthMiddle(in, 2);
        return new Location(built.world, mouth[0], built.floorY + 1, mouth[1]);
    }

    private HudMap.Plan plan;
    private HudMap.Plan sightPlan;
    private int planKey = Integer.MIN_VALUE;
    private int sightKey = Integer.MIN_VALUE;

    /**
     * The run in the compass (Core HudMap; Items draws it): every room and passage on the floor's grid, a room in the
     * paint of where it stands (shut, open, fighting, done; the Warden's hall, the arena and the way out in their
     * own), a passage lit once its gates are up. With the Dungeon tree's Chest Sight the rooms that still hide a secret
     * carry a mark. Laid out once per change of the run, not per picture.
     */
    public HudMap.Plan mapPlan(Player player) {
        boolean sight = SkillTreeBridge.chestSight(player) >= tune.d("map.secret-sight-value");
        int key = progress.version() * 31 + (sight ? secrets.found() + 1 : 0);
        if (sight) {
            if (sightPlan == null || sightKey != key) {
                sightPlan = layPlan(true);
                sightKey = key;
            }
            return sightPlan;
        }
        if (plan == null || planKey != key) {
            plan = layPlan(false);
            planKey = key;
        }
        return plan;
    }

    private HudMap.Plan layPlan(boolean sight) {
        return RunMap.lay(built.plan, progress, tune.i("map.blocks-per-px"), sight ? secrets.hiddenRooms() : Set.of());
    }

    public boolean shade(Player player) {
        return shades.is(player);
    }

    /** True when the hit that is being dealt to this player is one of the run's own. */
    static boolean ownHit(Player player) {
        return MobHits.applying(player);
    }
}
