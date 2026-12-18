package de.aetherion.items.hud;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.ForageAccess;
import de.aetherion.core.api.ForageWeatherView;
import de.aetherion.core.api.HudStage;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.combat.AbilityCooldownHud;
import de.aetherion.items.combat.HudGlyphs;
import de.aetherion.items.combat.PlayerHud;
import de.aetherion.items.combat.StaminaHud;
import de.aetherion.items.skill.AetherionLevel;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.UUID;

/**
 * The HUD: a status frame top left (level crest, HP, stamina, XP, DEF and purse, cooldowns) and the radar
 * top right with the place name and forage weather under it. Painted into {@link HudCarrier}.
 *
 * <p>Geometry is in art pixels and mirrors {@code tools/gen_carrier.py}: y comes from the colour code
 * ({@link PanelPalette#frame}: 2 px steps) plus the glyph's phase (0 or 1 px), x from the pen. Rows never
 * move: stamina shows full when idle and DEF shows 0, so nothing jumps while you play.
 */
public final class StatusPanel implements PlayerHud.PanelPainter {

    private static final int CREST_X = 4;
    private static final int CREST_Y = 4;
    private static final int BAR_X = 33;
    private static final int SOCKET = 9;
    private static final int HP_Y = 4;
    private static final int ST_Y = 16;
    private static final int XP_Y = 24;
    private static final int INFO_Y = 34;
    private static final int CD_X = 4;
    private static final int CD_Y = 46;
    private static final int CD_STEP = 12;
    private static final int MAX_CDS = 3;
    /** Fill widths: HP and cooldowns leave room for their icon socket. */
    private static final int HP_WELL = HudPen.Frame.HP.width - 2 - SOCKET;
    private static final int BAR_WELL = HudPen.Frame.STAMINA.width - 2;
    private static final int CD_WELL = HudPen.Frame.CD.width - 2 - SOCKET;
    /** Place plate: widest name it shows (wider ones are cut). */
    private static final int PLACE_MAX = 150;

    private final AetherionItems plugin;
    private final RadarHud radar;
    private final HudCarrier carrier;
    /** Players whose next-tick glide repaint is already booked (one per player, however often the HUD paints). */
    private final java.util.Set<UUID> gliding = new java.util.HashSet<>();
    /** Where each player is, for the place banner. */
    private final java.util.Map<UUID, PlaceWatch> places = new java.util.HashMap<>();

    /**
     * Which place a player is in and which they seem to be walking into. A new name must hold for
     * {@link #PLACE_SETTLE} ticks before it counts (a border walked along does not flicker), and the same place
     * raises its banner again only after {@link #PLACE_AGAIN} ticks.
     */
    private static final class PlaceWatch {
        String here = "";
        String next = "";
        long nextSince;
        final java.util.Map<String, Long> raised = new java.util.HashMap<>();
    }

    private static final int PLACE_SETTLE = 16;
    private static final int PLACE_AGAIN = 20 * 120;

    public StatusPanel(AetherionItems plugin, RadarHud radar, HudCarrier carrier) {
        this.plugin = plugin;
        this.radar = radar;
        this.carrier = carrier;
    }

    @Override
    public void paint(Player player, PlayerHud.Snapshot hud, long tick) {
        HudText.viewer(player);
        HudPen pen = new HudPen();
        int cds = Math.min(MAX_CDS, hud.cooldowns().size());
        pen.at(HudPen.PLATE_X).glyph(HudPen.PLATE + cds, HudPen.PLATE_ADVANCE, PanelPalette.frame(0, PanelPalette.WHITE));
        level(pen, player);
        health(pen, hud);
        stamina(pen, hud.stamina());
        info(pen, player, hud.defense());
        for (int i = 0; i < cds; i++) {
            cooldown(pen, CD_Y + CD_STEP * i, hud.cooldowns().get(i));
        }
        int state = RadarHud.effectRows(player);
        int below = 0;
        if (radar != null && plugin.getConfig().getBoolean("hud.radar", true)) {
            radar.draw(pen, player, tick, state, plugin.getConfig().getBoolean("hud.minimap", true));
            below = place(pen, player, state);
        }
        // Core's HUD manager: bars that are not on top as cards under the radar, the timing moment under the crosshair
        // top right is ordered (Robb 2026-12-06): the mission first and biggest, then the other cards, smaller.
        // The short notes (a step done, something new, a pet's EXP) sit on the left under the status tile, newest
        // on top (Robb 2026-12-09: infos left, missions right)
        HudSlots.cards(pen, player, state, below + 3);
        // the party right under the tile (Robb 2026-12-17: mates and their health there, the right side calmer)
        int left = PartyPlate.paint(pen, player, HudSlots.PLATE_H[cds] + 4, this::maxHealth);
        HudSlots.notes(pen, player, left, tick);
        HudSlots.swing(pen, player);
        HudSlots.focus(pen, player);
        boolean moving = HudSlots.moving || expMoving;
        // the Lullbreaker's sights round the crosshair, for whoever holds it
        if (GunHud.paint(pen, player)) {
            moving = true;
        }
        if (HudStage.filmAge(player) >= 0) {
            // the player has their body back: a film that never said it closed is over all the same
            HudStage.filmCloses(player);
        }
        // over the whole picture: the place banner, and a film's frame on its way out
        watchPlace(player, tick);
        // the scroll (a quest done, a milestone) has the banner's place: while it is up, a place's name waits
        HudStage.Scroll scroll = HudStage.scroll(player);
        if (scroll != null && ScreenArt.scroll(pen, scroll, (int) (tick - scroll.since()))) {
            moving = true;
        }
        HudStage.Banner banner = scroll != null ? null : HudStage.banner(player);
        if (banner != null && ScreenArt.banner(pen, banner.title(), banner.subtitle(),
                (int) (tick - banner.since()), banner.burst())) {
            moving = true;
        }
        int gone = HudStage.filmGone(player);
        if (gone >= 0) {
            ScreenArt.film(pen, -1, gone);
            moving = true;
        }
        HudStage.Caption caption = HudStage.caption(player);
        if (caption != null && ScreenArt.caption(pen, caption.speaker(), caption.text(),
                (int) (tick - caption.since()), caption.ticks())) {
            moving = true;
        }
        // bottom middle is ONE place: what somebody says (the caption) or, when nobody speaks, the short line
        if (caption == null && laneDrawn()) {
            net.kyori.adventure.text.Component lane = de.aetherion.core.api.ActionBarLane.line(player);
            if (lane != null && ScreenArt.line(pen, HudText.runs(lane),
                    de.aetherion.core.api.ActionBarLane.age(player), de.aetherion.core.api.ActionBarLane.left(player))) {
                moving = true;
            }
        }
        carrier.show(player, pen.build());
        if (moving && gliding.add(player.getUniqueId())) {
            // a note glides in or out: the HUD's own round is every second tick, this one fills the tick between.
            // It must wait a tick: a task booked without delay from a scheduler task runs in that same tick, the
            // note's age stands still and the paint books itself forever (froze mmo-t, 2026-12-03).
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
                gliding.remove(player.getUniqueId());
                if (player.isOnline() && plugin.getHealthListener() != null) {
                    plugin.getHealthListener().hud().repaint(player);
                }
            }, 1L);
        }
    }

    /** A party mate's full health the way the HUD counts it (vanilla 20 when Items' listener is not up). */
    private double maxHealth(Player mate) {
        de.aetherion.items.listener.HealthListener health = plugin == null ? null : plugin.getHealthListener();
        return health == null ? 20.0 : health.maxHealth(mate);
    }

    @Override
    public boolean up(Player player) {
        return carrier.up(player);
    }

    @Override
    public void clear(Player player) {
        carrier.hide(player);
    }

    @Override
    public void blank(Player player) {
        // a spectator sees no HUD (no bars, no radar); on a film camera the film's frame stands round the picture, and
        // a ghost of the Deep still gets the death scroll, the place card, what is said and the revive bar
        // (2026-12-18: the death screen never showed because this drew nothing for a spectator)
        int film = HudStage.filmAge(player);
        HudStage.Scroll scroll = HudStage.scroll(player);
        HudStage.Caption caption = HudStage.caption(player);
        HudStage.Banner banner = scroll != null ? null : HudStage.banner(player);
        boolean focus = de.aetherion.core.api.HudFocus.current(player) != null;
        if (film < 0 && scroll == null && caption == null && banner == null && !focus) {
            carrier.show(player, Component.empty());
            return;
        }
        long tick = org.bukkit.Bukkit.getCurrentTick();
        HudPen pen = new HudPen();
        boolean moving = false;
        if (film >= 0) {
            ScreenArt.film(pen, film, -1);
        }
        if (scroll != null && ScreenArt.scroll(pen, scroll, (int) (tick - scroll.since()))) {
            moving = true;
        }
        // a place named during a film (2026-12-05: the card was only drawn outside films, so "Anker Harbour" over
        // the boat and "Morningbell" over the flight in never showed as a card at all)
        if (banner != null && ScreenArt.banner(pen, banner.title(), banner.subtitle(),
                (int) (tick - banner.since()), banner.burst())) {
            moving = true;
        }
        // a film's lines: the caption over the lower shade (the HUD's own round redraws it while it writes itself)
        if (caption != null && ScreenArt.caption(pen, caption.speaker(), caption.text(),
                (int) (tick - caption.since()), caption.ticks())) {
            moving = true;
        }
        HudSlots.focus(pen, player);
        carrier.show(player, pen.build());
        if (moving && gliding.add(player.getUniqueId())) {
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
                gliding.remove(player.getUniqueId());
                if (player.isOnline() && plugin.getHealthListener() != null) {
                    plugin.getHealthListener().hud().repaint(player);
                }
            }, 1L);
        }
    }

    /**
     * Raises the place banner when the player has arrived somewhere new: the place plate's name, once it has held
     * for a moment, never for the open country, and not again for a place they were in two minutes ago.
     */
    private void watchPlace(Player player, long tick) {
        if (plugin.getAreas() == null || !plugin.getConfig().getBoolean("hud.place-banner", true)) {
            return;
        }
        String name = plugin.getAreas().nameAt(player.getLocation());
        if (name == null) {
            name = "";
        }
        PlaceWatch watch = places.computeIfAbsent(player.getUniqueId(), id -> new PlaceWatch());
        if (name.equals(watch.here)) {
            watch.next = name;
            return;
        }
        if (!name.equals(watch.next)) {
            watch.next = name;
            watch.nextSince = tick;
            return;
        }
        if (tick - watch.nextSince < PLACE_SETTLE) {
            return;
        }
        watch.here = name;
        if (name.isBlank() || name.equalsIgnoreCase("Wilderness") || HudPen.bigLabel(name).isEmpty()) {
            return;
        }
        Long last = watch.raised.get(name);
        if (last != null && tick - last < PLACE_AGAIN) {
            return;
        }
        watch.raised.put(name, tick);
        de.aetherion.core.api.Vfx.own(player, "ui.place_card", 0.7f, 1.0f);
        HudStage.banner(player, name, null);
    }

    @Override
    public void forget(UUID playerId) {
        carrier.forget(playerId);
        places.remove(playerId);
        RUNS.remove(playerId);
        GAINS.remove(playerId);
        HudStage.forget(playerId);
        PlaceChip.forget(playerId);
        if (radar != null) {
            radar.forget(playerId);
        }
    }

    /** True when the short line (ActionBarLane) is drawn by the pack in the caption's place ({@code hud.lane-drawn}). */
    @Override
    public boolean laneDrawn() {
        return plugin.getConfig().getBoolean("hud.lane-drawn", true);
    }

    /* ------------------------------------------------------------------ EXP bar */

    private record Gain(long amount, long until) {
    }

    /** What the EXP bar shows of one player: the fill as it is drawn (it runs after the true one), and when. */
    private static final class ExpRun {
        int level = -1;
        double shown;
        long tick;
        /** Ticks the bar still glows after a level was reached. */
        long glowUntil;
    }

    private static final java.util.Map<UUID, Gain> GAINS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<UUID, ExpRun> RUNS = new java.util.concurrent.ConcurrentHashMap<>();
    /** How long "+20" stands in the bar; gains inside that time are added up. */
    private static final int GAIN_TICKS = 60;
    /** True after a paint in which the EXP bar was still filling: the caller asks for the next tick's paint. */
    private boolean expMoving;

    /**
     * EXP the player just earned (a quest, a step, a skill level, a first craft): it is told in one fixed place,
     * inside the EXP bar top left. Several gains in a moment are one number.
     */
    public static void gained(Player player, long amount) {
        if (player == null || amount <= 0L) {
            return;
        }
        long now = org.bukkit.Bukkit.getCurrentTick();
        GAINS.merge(player.getUniqueId(), new Gain(amount, now + GAIN_TICKS),
                (old, add) -> new Gain(old.until() > now ? old.amount() + add.amount() : add.amount(), add.until()));
    }

    /**
     * The EXP bar (2026-12-06, Robb: "die exp anzeige, nich außerhalb der anzeige oben links platzieren ... clean mit
     * rein", "das wenn man exp bekommt, die leiste sich smooth füllt"): as tall as the stamina bar, the word EXP at
     * its left end and the numbers at its right end inside it; a gain stands there in place of the numbers for three
     * seconds. The fill does not jump: what was just earned lights up bright at once and the bar's own colour runs
     * after it; at a new level it runs to the end, glows, and starts again from the left.
     */
    private void expBar(HudPen pen, Player player, int level, double fraction) {
        long now = org.bukkit.Bukkit.getCurrentTick();
        ExpRun run = RUNS.computeIfAbsent(player.getUniqueId(), id -> new ExpRun());
        if (run.level < 0 || level < run.level || now - run.tick > 200L) {
            // first paint, a wipe, or the HUD was away: no run from an old picture
            run.level = level;
            run.shown = fraction;
        }
        long dt = Math.max(1L, Math.min(4L, now - run.tick));
        run.tick = now;
        double target = level > run.level ? 1.0 : fraction;
        if (run.shown < target) {
            // a quarter of what is left each tick, never slower than a pixel in two ticks
            for (long i = 0; i < dt; i++) {
                run.shown = Math.min(target, run.shown + Math.max(0.5 / BAR_WELL, (target - run.shown) * 0.22));
            }
        } else if (run.shown > target) {
            run.shown = target;
        }
        if (level > run.level && run.shown >= 0.999) {
            run.level = level;
            run.shown = 0.0;
            run.glowUntil = now + 14L;
            target = fraction;
        }
        boolean glow = run.glowUntil > now;
        expMoving = glow || Math.abs(target - run.shown) * BAR_WELL >= 0.5 || level > run.level;

        pen.at(BAR_X).frame(HudPen.Frame.XP, at(XP_Y, PanelPalette.WHITE));
        int shownPx = (int) Math.floor(run.shown * BAR_WELL);
        int targetPx = level > run.level ? BAR_WELL : (int) Math.floor(target * BAR_WELL);
        if (glow) {
            // the level just reached: the whole well bright for a moment, dimming
            pen.at(BAR_X + 1).fill(HudPen.Fill.STAMINA, BAR_WELL,
                    at(XP_Y, run.glowUntil - now > 7L ? PanelPalette.WHITE : PanelPalette.LEVEL));
        } else {
            if (targetPx > shownPx) {
                pen.at(BAR_X + 1).fill(HudPen.Fill.STAMINA, targetPx, at(XP_Y, PanelPalette.WHITE));
            }
            if (shownPx > 0) {
                pen.at(BAR_X + 1).fill(HudPen.Fill.STAMINA, shownPx, at(XP_Y, PanelPalette.XP_FILL));
            }
        }
        pen.at(BAR_X + 3).small("EXP", 0, at(XP_Y, PanelPalette.LABEL));

        Gain gain = GAINS.get(player.getUniqueId());
        if (gain != null && gain.until() <= now) {
            GAINS.remove(player.getUniqueId(), gain);
            gain = null;
        }
        String right;
        int tint;
        if (gain != null) {
            right = "+" + compact(gain.amount());
            // fresh: white for a moment, then gold
            tint = gain.until() - now > GAIN_TICKS - 8 ? PanelPalette.WHITE : PanelPalette.LEVEL;
        } else {
            long need = AetherionLevel.xpToNext(level);
            long xp = plugin.getSkills() == null ? 0L : AetherionLevel.intoLevel(plugin.getSkills().accountXp(player));
            right = need <= 0L ? "MAX" : compact(xp) + "/" + compact(need);
            tint = PanelPalette.LABEL;
        }
        int width = HudGlyphs.width(right);
        if (width <= BAR_WELL - 22) {
            pen.at(BAR_X + BAR_WELL - 1 - width).small(right, 0, at(XP_Y, tint));
        }
    }

    /* ------------------------------------------------------------------ rows */

    private void level(HudPen pen, Player player) {
        int level = 1;
        double fraction = 0.0;
        if (plugin.getSkills() != null) {
            level = plugin.getSkills().accountLevel(player);
            long xp = plugin.getSkills().accountXp(player);
            long need = AetherionLevel.xpToNext(level);
            fraction = need <= 0L ? 1.0 : Math.max(0.0, Math.min(1.0, AetherionLevel.intoLevel(xp) / (double) need));
        }
        pen.at(CREST_X).glyph(HudPen.CREST, HudPen.CREST_W + 1, at(CREST_Y, PanelPalette.WHITE));
        String text = Integer.toString(level);
        int big = HudPen.bigWidth(text);
        if (big <= HudPen.CREST_W - 2) {
            pen.at(CREST_X + (HudPen.CREST_W - big) / 2 + 1).big(text, 0, at(12, PanelPalette.LEVEL));
        } else {
            int small = HudPen.smallWidth(text);
            pen.at(CREST_X + (HudPen.CREST_W - small) / 2 + 1).small(text, 0, at(14, PanelPalette.LEVEL));
        }
        expBar(pen, player, level, fraction);
    }

    private static void health(HudPen pen, PlayerHud.Snapshot hud) {
        int well = BAR_X + SOCKET + 1;
        int px = fillPx(hud.current(), hud.max(), HP_WELL);
        int ghost = Math.min(HP_WELL, hud.ghostPx() * HP_WELL / HudGlyphs.WELL);
        pen.at(BAR_X).frame(HudPen.Frame.HP, at(HP_Y, PanelPalette.WHITE));
        if (ghost > px) {
            pen.at(well).fill(HudPen.Fill.HP, ghost, at(HP_Y, PanelPalette.HP_GHOST));
        }
        int tint = switch (hud.tone()) {
            case POISON -> PanelPalette.HP_POISON;
            case WITHER -> PanelPalette.HP_WITHER;
            case FROZEN -> PanelPalette.HP_FROZEN;
            case NORMAL -> PanelPalette.HP_FILL;
        };
        if (px > 0) {
            pen.at(well).fill(HudPen.Fill.HP, px, at(HP_Y, tint));
        }
        boolean absorb = hud.absorb() > 0.05;
        HudPen.Icon heart = absorb ? HudPen.Icon.HEART_GOLD : switch (hud.tone()) {
            case POISON -> HudPen.Icon.HEART_POISON;
            case WITHER -> HudPen.Icon.HEART_WITHER;
            case FROZEN -> HudPen.Icon.HEART_FROZEN;
            case NORMAL -> HudPen.Icon.HEART;
        };
        pen.at(BAR_X + 1).icon(heart, 0, at(HP_Y + 2, PanelPalette.WHITE));

        String cur = PlayerHud.number(hud.current());
        String max = PlayerHud.number(hud.max());
        String extra = absorb ? "+" + PlayerHud.number(hud.absorb()) : "";
        int textW = HudGlyphs.width(cur + "/" + max);
        int tx = well + (HP_WELL - textW) / 2;
        int ex = well + HP_WELL - 1 - HudGlyphs.width(extra);
        if (!extra.isEmpty()) {
            tx = Math.max(well + 1, Math.min(tx, ex - 3 - textW));
        }
        int y = HP_Y + 2;
        pen.at(tx).small(cur, 0, at(y, PanelPalette.WHITE)).small("/", 0, at(y, PanelPalette.HP_SLASH))
                .small(max, 0, at(y, PanelPalette.HP_MAX));
        if (!extra.isEmpty()) {
            pen.at(ex).small(extra, 0, at(y, PanelPalette.ABSORB));
        }
    }

    /** Stamina never hides: idle and full it rests in a calm gold, so the frame keeps its shape. */
    private static void stamina(HudPen pen, StaminaHud.Bar bar) {
        pen.at(BAR_X).frame(HudPen.Frame.STAMINA, at(ST_Y, PanelPalette.WHITE));
        if (bar == null) {
            pen.at(BAR_X + 1).fill(HudPen.Fill.STAMINA, BAR_WELL, at(ST_Y, PanelPalette.ST_IDLE));
            return;
        }
        int tint = switch (bar.state()) {
            case GUARD -> PanelPalette.ST_GUARD;
            case PERFECT -> PanelPalette.ST_PERFECT;
            case DENIED -> PanelPalette.DENY;
            case WINDED -> bar.flash() ? PanelPalette.DENY : PanelPalette.DENY_DIM;
            case NORMAL -> bar.flash() ? PanelPalette.WHITE : bar.fraction() < 0.25 ? PanelPalette.ST_LOW : PanelPalette.ST_FILL;
        };
        int px = (int) Math.round(bar.fraction() * BAR_WELL);
        if (bar.fraction() > 0.0 && px == 0) {
            px = 1;
        }
        if (bar.state() == StaminaHud.State.WINDED && px == 0) {
            px = BAR_WELL;
        }
        if (px > 0) {
            pen.at(BAR_X + 1).fill(HudPen.Fill.STAMINA, px, at(ST_Y, tint));
        }
        if (bar.state() != StaminaHud.State.NORMAL) {
            boolean bad = bar.state() == StaminaHud.State.DENIED || bar.state() == StaminaHud.State.WINDED;
            String label = HudGlyphs.fit(HudGlyphs.label(bar.label()), BAR_WELL - 4);
            pen.at(BAR_X + BAR_WELL - HudGlyphs.width(label)).small(label, 0,
                    at(ST_Y, bad ? PanelPalette.LABEL_DENY : PanelPalette.LABEL));
        }
    }

    private void info(HudPen pen, Player player, double defense) {
        long coins = plugin.getCoins() == null ? 0L : plugin.getCoins().get(player);
        long shards = plugin.getShards() == null ? 0L : plugin.getShards().get(player);
        // each number in its own sunk field of the plate (gen_carrier.py INFO_WELLS)
        pen.at(7).icon(HudPen.Icon.SHIELD, 0, at(INFO_Y, PanelPalette.WHITE));
        pen.at(15).small(HudGlyphs.fit(PlayerHud.number(Math.max(0.0, defense)), 24), 0, at(INFO_Y, PanelPalette.DEF));
        pen.at(45).icon(HudPen.Icon.COIN, 0, at(INFO_Y, PanelPalette.WHITE));
        pen.at(53).small(compact(coins), 0, at(INFO_Y, PanelPalette.COIN));
        pen.at(87).icon(HudPen.Icon.SHARD, 0, at(INFO_Y, PanelPalette.WHITE));
        pen.at(95).small(compact(shards), 0, at(INFO_Y, PanelPalette.SHARD));
    }

    private static void cooldown(HudPen pen, int y, AbilityCooldownHud.Row cd) {
        boolean ready = cd.state() == AbilityCooldownHud.State.READY || cd.state() == AbilityCooldownHud.State.READY_DIM;
        boolean denied = cd.state() == AbilityCooldownHud.State.DENIED;
        HudPen.Frame frame = ready ? HudPen.Frame.CD_READY : denied ? HudPen.Frame.CD_DENY : HudPen.Frame.CD;
        int tint = switch (cd.state()) {
            case COOLING -> PanelPalette.CD_FILL;
            case DENIED -> PanelPalette.DENY;
            case READY -> PanelPalette.CD_READY;
            case READY_DIM -> PanelPalette.CD_READY_DIM;
        };
        int well = CD_X + SOCKET + 1;
        int px = ready ? CD_WELL : (int) Math.floor(Math.max(0.0, Math.min(1.0, cd.progress())) * CD_WELL);
        pen.at(CD_X).frame(frame, at(y, PanelPalette.WHITE));
        if (px > 0) {
            pen.at(well).fill(HudPen.Fill.CD, px, at(y, tint));
        }
        HudPen.Icon icon = ready ? HudPen.Icon.CHECK : denied ? HudPen.Icon.CROSS
                : cd.pinned() ? HudPen.Icon.STAR : HudPen.Icon.HOURGLASS;
        pen.at(CD_X + 1).icon(icon, 1, at(y, PanelPalette.WHITE));

        String label = HudGlyphs.label(cd.label());
        int labelTint = denied ? PanelPalette.LABEL_DENY : PanelPalette.CD_LABEL;
        if (ready) {
            String withWord = label.isEmpty() ? "READY" : label + " READY";
            label = HudGlyphs.width(withWord) <= CD_WELL - 2 ? withWord : label;
            pen.at(well + 1).small(HudGlyphs.fit(label, CD_WELL - 2), 1, at(y, labelTint));
        } else {
            String left = AbilityCooldownHud.formatLeft(cd.leftTicks());
            int leftW = HudGlyphs.width(left);
            pen.at(well + 1).small(HudGlyphs.fit(label, CD_WELL - 2 - leftW - 3), 1, at(y, labelTint));
            pen.at(well + CD_WELL - 1 - leftW).small(left, 1, at(y, denied ? PanelPalette.LABEL_DENY : PanelPalette.WHITE));
        }
    }

    /**
     * Place name on a plate under the radar, forage weather on a chip under that.
     *
     * @return the first free row under what was drawn (px below the radar block's top)
     */
    private int place(HudPen pen, Player player, int state) {
        int below = HudPen.RADAR_W + 1;
        String area = area(player);
        if (!area.isEmpty()) {
            below = 82;
            String name = HudPen.bigFit(area, PLACE_MAX - 2 * HudPen.LOC_CAP - 2);
            int width = HudPen.bigWidth(name) + 2 * HudPen.LOC_CAP + 2;
            int x0 = right(width);
            pen.at(x0).plate(width, PanelPalette.radar(state, PanelPalette.PART_LABEL, PanelPalette.WHITE));
            pen.at(x0 + HudPen.LOC_CAP + 1).big(name, 0, PanelPalette.radar(state, PanelPalette.PART_LABEL + 1, PanelPalette.PLACE));
        }
        String weather = weather(player);
        if (!weather.isEmpty()) {
            int width = HudPen.CHIP_CAP + HudPen.ICON_W + 2 + HudGlyphs.width(weather) + 2 + HudPen.CHIP_CAP;
            int x0 = right(width);
            pen.at(x0).chip(width, PanelPalette.radar(state, PanelPalette.PART_LABEL + 4, PanelPalette.WHITE));
            TextColor row = PanelPalette.radar(state, PanelPalette.PART_LABEL + 5, PanelPalette.WHITE);
            pen.at(x0 + HudPen.CHIP_CAP).icon(HudPen.Icon.CLOUD, 0, row);
            pen.at(x0 + HudPen.CHIP_CAP + HudPen.ICON_W + 2).small(weather, 0,
                    PanelPalette.radar(state, PanelPalette.PART_LABEL + 5, PanelPalette.WEATHER));
            below = 96;
        } else {
            // A place's own two numbers (the Lullveins: splinters and finds) on the same chip.
            String line = PlaceChip.of(player);
            if (!line.isEmpty()) {
                int width = HudPen.CHIP_CAP + HudPen.ICON_W + 2 + HudGlyphs.width(line) + 2 + HudPen.CHIP_CAP;
                int x0 = right(width);
                pen.at(x0).chip(width, PanelPalette.radar(state, PanelPalette.PART_LABEL + 4, PanelPalette.WHITE));
                TextColor row = PanelPalette.radar(state, PanelPalette.PART_LABEL + 5, PanelPalette.WHITE);
                pen.at(x0 + HudPen.CHIP_CAP).icon(HudPen.Icon.SHARD, 0, row);
                pen.at(x0 + HudPen.CHIP_CAP + HudPen.ICON_W + 2).small(line, 0,
                        PanelPalette.radar(state, PanelPalette.PART_LABEL + 5, PanelPalette.WEATHER));
                below = 96;
            }
        }
        return below;
    }

    /** Centred under the radar, but never past the screen's right margin. */
    private static int right(int width) {
        return Math.min(HudPen.RADAR_W / 2 - width / 2, HudPen.RADAR_W - width);
    }

    private String area(Player player) {
        if (plugin.getAreas() == null) {
            return "";
        }
        return HudPen.bigLabel(plugin.getAreas().nameAt(player.getLocation()));
    }

    /** Forage-isle weather only, like the sidebar line; empty elsewhere. */
    private static String weather(Player player) {
        ForageAccess foraging = AetherServices.foraging();
        if (foraging == null) {
            return "";
        }
        ForageWeatherView state = foraging.weather(player);
        if (state == null || state.habitat() == null || "none".equals(String.valueOf(state.habitat()))) {
            return "";
        }
        String kind = state.kind() == null ? "CLEAR" : state.kind().toUpperCase(Locale.ROOT);
        boolean de = AetherServices.german(player);
        String label = switch (kind) {
            case "CLEAR" -> de ? "KLAR" : "CLEAR";
            case "FOG" -> de ? "NEBEL" : "FOG";
            case "RAIN" -> de ? "REGEN" : "RAIN";
            case "DRIZZLE" -> de ? "NIESEL" : "DRIZZLE";
            case "SNOW" -> de ? "SCHNEE" : "SNOW";
            case "WINDY" -> de ? "WIND" : "WINDY";
            default -> kind.replace('_', ' ');
        };
        if (state.source() != null && "RITUAL".equalsIgnoreCase(String.valueOf(state.source()))) {
            label += de ? " (RITUS)" : " (RITE)";
        }
        return HudGlyphs.label(label);
    }

    /* ------------------------------------------------------------------ helpers */

    /** Colour for a status-frame glyph whose top sits at {@code y} (even; odd y uses a phase-1 glyph). */
    private static TextColor at(int y, int tint) {
        return PanelPalette.frame(y / 2, tint);
    }

    /** Never full while hurt, never empty while alive. */
    private static int fillPx(double current, double max, int well) {
        if (current <= 0.0) {
            return 0;
        }
        int px = (int) Math.round(current / max * well);
        if (current < max - 0.01) {
            px = Math.min(px, well - 1);
        }
        return Math.max(1, px);
    }

    /** 950, 12.3k, 4.1m. */
    static String compact(long value) {
        if (value >= 1_000_000L) {
            String m = String.format(Locale.ROOT, "%.1f", value / 1_000_000.0);
            return (m.endsWith(".0") ? m.substring(0, m.length() - 2) : m) + "m";
        }
        if (value >= 10_000L) {
            return PlayerHud.number(value);
        }
        return Long.toString(Math.max(0L, value));
    }
}
