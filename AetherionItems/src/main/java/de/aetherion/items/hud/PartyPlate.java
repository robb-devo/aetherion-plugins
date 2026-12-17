package de.aetherion.items.hud;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.PartyAccess;
import de.aetherion.core.api.PartyFrames;

import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * The party under the status tile (2026-12-17, Robb's first run in the Deep: "wenn man in ner party ist, dann werden
 * dort ... kurz party member und deren leben angezeigt", so the right side can be calmer). One plate as wide as the
 * tile with a line per mate on this server: their heart, their name and a small health bar. A mate who is down (a
 * shade in the Deep, Core {@link PartyFrames}) has a grey heart, a dim name and an empty bar. Mates on another server
 * follow greyed out with where they are, offline ones with "offline" ({@link #awayRow}). The notes start under it.
 */
final class PartyPlate {

    /** Lines a plate can hold (a party is four: three mates). */
    static final int MAX_ROWS = 4;
    private static final int ICON_X = 6;
    private static final int NAME_X = 16;
    private static final int BAR_W = 46;
    /** The bar ends where a note's text does: 5 px inside the plate's right edge. */
    private static final int BAR_X = HudPen.PLATE_W - 5 - BAR_W;
    private static final int NAME_W = BAR_X - 4 - NAME_X;
    private static final int GAP = 2;

    private PartyPlate() {
    }

    /** Draws the plate from {@code top} (px under the status tile's top) and returns the first free row under it. */
    static int paint(HudPen pen, Player viewer, int top, ToDoubleFunction<Player> maxHealth) {
        List<Player> mates = mates(viewer);
        List<PartyAccess.Away> away = away(viewer);
        if (mates.isEmpty() && away.isEmpty()) {
            return top;
        }
        int n = Math.min(MAX_ROWS, mates.size() + away.size());
        int state = PanelPalette.LEFT;
        pen.at(0).card(n, HudPen.PLATE_W, PanelPalette.card(state, top, PanelPalette.WHITE));
        pen.at(2).accent(n, PanelPalette.card(state, top + 2, PanelPalette.CD_READY));
        for (int i = 0; i < n; i++) {
            int row = top + 3 + HudPen.LINE * i;
            if (i >= mates.size()) {
                awayRow(pen, away.get(i - mates.size()), row, state);
                continue;
            }
            Player mate = mates.get(i);
            boolean down = PartyFrames.down(mate.getUniqueId()) || mate.isDead();
            double max = Math.max(1.0, maxHealth.applyAsDouble(mate));
            double current = down ? 0.0 : Math.max(0.0, Math.min(max, mate.getHealth()));
            HudPen.Icon heart;
            int tint;
            int sick = down ? 0 : sick(mate);
            if (down) {
                heart = HudPen.Icon.HEART_WITHER;
                tint = PanelPalette.HP_WITHER;
            } else if (mate.getAbsorptionAmount() > 0.05) {
                heart = HudPen.Icon.HEART_GOLD;
                tint = PanelPalette.HP_FILL;
            } else if (sick == 2) {
                heart = HudPen.Icon.HEART_WITHER;
                tint = PanelPalette.HP_WITHER;
            } else if (sick == 1) {
                heart = HudPen.Icon.HEART_POISON;
                tint = PanelPalette.HP_POISON;
            } else if (mate.isFrozen()) {
                heart = HudPen.Icon.HEART_FROZEN;
                tint = PanelPalette.HP_FROZEN;
            } else {
                heart = HudPen.Icon.HEART;
                tint = PanelPalette.HP_FILL;
            }
            pen.at(ICON_X).icon(heart, 0, PanelPalette.card(state, row, PanelPalette.WHITE));
            pen.at(NAME_X).text(fit(mate.getName(), NAME_W),
                    PanelPalette.card(state, row + HudPen.TEXT_RISE, down ? PanelPalette.DIM : PanelPalette.WHITE), false);
            // the bar: a dark well its whole width, the health over it (a fill strip sits 1 px under its row)
            pen.at(BAR_X).fill(HudPen.Fill.STAMINA, BAR_W, PanelPalette.card(state, row, PanelPalette.STRIP_TRACK));
            int px = (int) Math.round(current / max * BAR_W);
            if (current > 0.0 && px < 1) {
                px = 1;
            }
            if (px > 0) {
                pen.at(BAR_X).fill(HudPen.Fill.STAMINA, px, PanelPalette.card(state, row, tint));
            }
        }
        return top + HudPen.CARD_H[n - 1] + GAP;
    }

    /** The widest a place may be drawn: the bar's width and a bit of the name's room. */
    static final int PLACE_W = BAR_W + 22;

    /**
     * A mate on another server (or offline): no heart and no bar, their name and where they are, both greyed out
     * (2026-12-17, Robb: "uuuh sicker add"). Live health from another server would help nobody: you cannot help there.
     */
    private static void awayRow(HudPen pen, PartyAccess.Away mate, int row, int state) {
        String place = mate.online() ? fit(mate.place(), PLACE_W) : "offline";
        int placeW = HudPen.textWidth(place, false);
        int right = HudPen.PLATE_W - 5;
        pen.at(NAME_X).text(fit(mate.name(), Math.max(8, right - placeW - 6 - NAME_X)),
                PanelPalette.card(state, row + HudPen.TEXT_RISE, PanelPalette.DIM), false);
        if (!place.isEmpty()) {
            pen.at(right - placeW).text(place, PanelPalette.card(state, row + HudPen.TEXT_RISE, PanelPalette.DIM), false);
        }
    }

    /** The viewer's party mates elsewhere in the network or offline; empty outside a party or with an older Core. */
    static List<PartyAccess.Away> away(Player viewer) {
        try {
            PartyAccess party = AetherServices.party();
            if (party == null || viewer == null || !party.inParty(viewer)) {
                return List.of();
            }
            List<PartyAccess.Away> out = party.awayMembers(viewer);
            return out == null ? List.of() : out;
        } catch (LinkageError | RuntimeException ignored) {
            return List.of();
        }
    }

    /**
     * 2 withering, 1 poisoned, 0 neither: read off the active effects by key (the effect types' own table is not
     * loaded for it, so the painter also runs where there is no server).
     */
    private static int sick(Player mate) {
        int worst = 0;
        for (PotionEffect effect : mate.getActivePotionEffects()) {
            String key = effect == null ? "" : effect.getType().getKey().getKey();
            if (key.equals("wither")) {
                return 2;
            }
            if (key.equals("poison")) {
                worst = 1;
            }
        }
        return worst;
    }

    /** The viewer's party mates on this server, in the party's order; empty outside a party. */
    static List<Player> mates(Player viewer) {
        PartyAccess party;
        try {
            party = AetherServices.party();
        } catch (LinkageError ignored) {
            return List.of();
        }
        if (party == null || viewer == null || !party.inParty(viewer)) {
            return List.of();
        }
        List<Player> out = new ArrayList<>();
        for (Player member : party.onlineMembers(viewer)) {
            if (member != null && !member.getUniqueId().equals(viewer.getUniqueId())) {
                out.add(member);
            }
        }
        return out;
    }

    /** The longest start of {@code name} that fits {@code px}. */
    static String fit(String name, int px) {
        if (name == null) {
            return "";
        }
        String out = name;
        while (!out.isEmpty() && HudPen.textWidth(out, false) > px) {
            out = out.substring(0, out.length() - 1);
        }
        return out;
    }
}
