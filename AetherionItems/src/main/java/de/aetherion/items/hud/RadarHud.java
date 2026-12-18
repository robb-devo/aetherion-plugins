package de.aetherion.items.hud;

import de.aetherion.core.AetherKeys;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.HudMap;
import de.aetherion.core.api.PartyAccess;
import de.aetherion.core.api.QuestProgressAccess;
import de.aetherion.core.api.Vfx;

import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The compass top right: quest target, quest NPCs, party, bosses, north, and inside it the minimap where a place
 * has one ({@link MiniMap}). Everything turns with the player's view (forward is always up). What lies outside
 * the window travels on the ring's dark band, so it still points the way; NPCs only show inside the window. The
 * quest marker becomes an up or down arrow when the target is well above or below the player. The compass
 * drops under the vanilla effect icons while they show.
 *
 * <p>Drawn in this order: the dark face, the map's tiles, the ring (it hides the tiles' corners and carries the
 * player's arrow), the markers.
 */
public final class RadarHud {

    private static final int CENTRE = HudPen.RADAR_W / 2;
    /** Art px per block: the minimap's scale (gen_minimap.py SCALE = 2 blocks a px), with or without a map. */
    private static final double PX_PER_BLOCK = 0.5;
    /** A marker inside the window stays this far (px) from the middle at most; farther ones go on the band. */
    private static final int INSIDE = MiniMap.WINDOW - 3;
    /** The middle of the ring's dark band, px from the middle. */
    private static final int BAND = 23;
    /** Blocks the scan looks for NPCs in (bosses: twice that); the window shows the nearest 30 of them. */
    private static final double RANGE = 48.0;
    private static final long SCAN_TICKS = 10L;
    /** Height difference (blocks) at which the quest marker shows an up or down arrow. */
    private static final double LEVEL_GAP = 4.0;

    private record Scan(long tick, List<Entity> bosses, List<Location> npcs, Location quest) {
    }

    private final Map<UUID, Scan> scans = new ConcurrentHashMap<>();
    private final Map<UUID, Location> lastQuest = new ConcurrentHashMap<>();
    private final MiniMap map;

    public RadarHud() {
        this(null);
    }

    /** {@code map}: the painted maps the compass may show, or null for the bare compass. */
    public RadarHud(MiniMap map) {
        this.map = map;
    }

    /** Vanilla effect icon rows the radar has to clear: 0 none, 1 beneficial row, 2 the second row too. */
    static int effectRows(Player player) {
        int rows = 0;
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (!effect.hasIcon()) {
                continue;
            }
            if (effect.getType().getEffectCategory() != PotionEffectType.Category.BENEFICIAL) {
                return 2;
            }
            rows = 1;
        }
        return rows;
    }

    /** {@code withMap} false keeps the bare compass even where a place has a map (config {@code hud.minimap}). */
    void draw(HudPen pen, Player player, long tick, int state, boolean withMap) {
        UUID id = player.getUniqueId();
        Scan scan = scans.get(id);
        if (scan == null || tick - scan.tick() >= SCAN_TICKS || tick < scan.tick()) {
            scan = scan(player, tick);
            scans.put(id, scan);
        }
        TextColor disc = PanelPalette.radar(state, PanelPalette.PART_DISC, PanelPalette.WHITE);
        pen.at(0).glyph(HudPen.RADAR, HudPen.RADAR_W + 1, disc);

        Location here = player.getLocation();
        // the view in the map's steps: map and markers turn together, and a title only changes a step at a time
        int turn = turn(here.getYaw());
        double yaw = Math.PI - turn * (2 * Math.PI / PanelPalette.MAP_TURNS);
        MiniMap.Sheet sheet = withMap && map != null ? map.sheetAt(here) : null;
        // the markers lie on the map's own scale: a plan (the Deep's rooms) spans more blocks a pixel than a sheet
        double pxPerBlock = PX_PER_BLOCK;
        if (sheet != null) {
            pxPerBlock = 1.0 / sheet.scale();
            for (MiniMap.Tile tile : map.tiles(sheet, here.getX(), here.getZ(), CENTRE)) {
                pen.at(tile.x()).tile(tile.glyph(), PanelPalette.map(state, turn, tile.y()));
            }
        } else if (withMap) {
            HudMap.Plan plan = plan(player);
            if (plan != null) {
                pxPerBlock = 1.0 / plan.blocksPerPx();
                for (MiniMap.Swatch swatch : MiniMap.plan(plan, here.getX(), here.getZ(), CENTRE)) {
                    pen.at(swatch.x()).swatch(swatch.glyph(), swatch.size(), PanelPalette.map(state, turn, swatch.y()));
                }
            }
        }
        pen.at(0).glyph(HudPen.RING, HudPen.RADAR_W + 1, disc);
        for (Location npc : scan.npcs()) {
            mark(pen, state, here, yaw, npc, HudPen.Mark.NPC, false, pxPerBlock);
        }
        PartyAccess party = AetherServices.party();
        if (party != null && party.inParty(player)) {
            for (Player mate : party.onlineMembers(player)) {
                if (!mate.equals(player) && mate.getWorld().equals(player.getWorld())) {
                    mark(pen, state, here, yaw, mate.getLocation(), HudPen.Mark.PARTY, true, pxPerBlock);
                }
            }
        }
        if (scan.quest() != null) {
            double rise = scan.quest().getY() - here.getY();
            HudPen.Mark glyph = rise > LEVEL_GAP ? HudPen.Mark.QUEST_UP : rise < -LEVEL_GAP ? HudPen.Mark.QUEST_DOWN : HudPen.Mark.QUEST;
            mark(pen, state, here, yaw, scan.quest(), glyph, true, pxPerBlock);
        }
        for (Entity boss : scan.bosses()) {
            if (boss.isValid()) {
                mark(pen, state, here, yaw, boss.getLocation(), HudPen.Mark.BOSS, true, pxPerBlock);
            }
        }
        // North on the band: direction (0, -1) in world x/z.
        Location north = here.clone().add(0, 0, -RANGE * 4);
        mark(pen, state, here, yaw, north, HudPen.Mark.NORTH, true, pxPerBlock);
    }

    /** A plugin's plan for this player's compass (Core HudMap), or null; an older Core has none. */
    private static HudMap.Plan plan(Player player) {
        try {
            return HudMap.of(player);
        } catch (LinkageError ignored) {
            return null;
        }
    }

    void forget(UUID playerId) {
        scans.remove(playerId);
        lastQuest.remove(playerId);
    }

    private Scan scan(Player player, long tick) {
        List<Entity> bosses = new ArrayList<>();
        for (Entity e : player.getNearbyEntities(RANGE * 2, 48, RANGE * 2)) {
            if (e instanceof LivingEntity && e.getPersistentDataContainer().has(AetherKeys.BOSS_ID, PersistentDataType.STRING)) {
                bosses.add(e);
            }
        }
        List<Location> npcs = List.of();
        Location quest = null;
        QuestProgressAccess quests = AetherServices.quests();
        if (quests != null) {
            try {
                npcs = quests.npcsNear(player, RANGE);
                Location target = quests.questTarget(player);
                if (target != null && target.getWorld() != null && target.getWorld().equals(player.getWorld())) {
                    quest = target;
                }
            } catch (RuntimeException | AbstractMethodError ignored) {
                // An older Quests jar: radar keeps party + bosses.
            }
        }
        if (quest == null) {
            // no quest leads anywhere in this world: a plugin's own goal takes the mark (the Lullveins' daily hunt)
            try {
                quest = de.aetherion.core.api.CompassGoal.of(player);
            } catch (LinkageError ignored) {
                // an older Core jar: no goals
            }
        }
        pingOnNewTarget(player, quest);
        return new Scan(tick, bosses, npcs, quest);
    }

    /** A soft ping when the quest marker jumps to a new spot. */
    private void pingOnNewTarget(Player player, Location quest) {
        UUID id = player.getUniqueId();
        Location before = quest == null ? lastQuest.remove(id) : lastQuest.put(id, quest.clone());
        if (quest != null && before != null && (before.getWorld() != quest.getWorld() || before.distanceSquared(quest) > 9.0)) {
            Vfx.sound(player, Vfx.UI_QUEST_PING, 0.6f, 1.0f);
        }
    }

    /**
     * The map's turn for a view: steps of a full turn, clockwise on screen, that bring the view's forward to the
     * top (yaw 0 looks south, which is down on a north-up map: half a turn).
     */
    static int turn(float yawDegrees) {
        double turns = (Math.PI - Math.toRadians(yawDegrees)) / (2 * Math.PI);
        return Math.floorMod((int) Math.round(turns * PanelPalette.MAP_TURNS), PanelPalette.MAP_TURNS);
    }

    /** Projects {@code at} into the compass and draws {@code glyph} centred on it. */
    private static void mark(HudPen pen, int state, Location here, double yaw, Location at, HudPen.Mark glyph, boolean clamp,
                             double pxPerBlock) {
        int size = glyph.size;
        double dx = at.getX() - here.getX();
        double dz = at.getZ() - here.getZ();
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        // forward = (-sin, cos), right = (-cos, -sin); screen y grows downward.
        double sx = -dx * cos - dz * sin;
        double sy = dx * sin - dz * cos;
        double px = sx * pxPerBlock;
        double py = sy * pxPerBlock;
        double len = Math.hypot(px, py);
        if (len > INSIDE) {
            if (!clamp) {
                return;
            }
            px *= BAND / len;
            py *= BAND / len;
        }
        int x = CENTRE + (int) Math.round(px) - size / 2;
        int y = CENTRE + (int) Math.round(py) - size / 2;
        pen.at(x).mark(glyph, PanelPalette.radar(state, PanelPalette.PART_MARK, y + 64));
    }
}
