package de.aetherion.items.hud;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;
import de.aetherion.core.api.HudTop;

import org.bukkit.entity.Player;

import java.util.List;

/**
 * The two places the HUD manager (Core {@link HudTop} / {@link HudFocus}) fills besides the one bar at the top.
 *
 * <ul>
 *   <li>Cards under the radar: every bar that is not on top right now (a quest while a boss fight owns the top,
 *       a boss's phase, an island's status, a soft hint), as a quiet plate with the bar family's accent, its icon,
 *       its title at full length (wrapped, never cut short below two lines) and a thin strip for its progress.</li>
 *   <li>The focus element under the crosshair: one timing moment (cast and strike, a fell, the catch window, a
 *       strike rhythm, a crafting rite) as a framed bar or a timing track with its window, sweet spot and marker,
 *       the time left as a thin strip and what to do now under it.</li>
 * </ul>
 *
 * Both are drawn at the HUD's own size (gen_carrier.py's shader: it does not grow with a large GUI scale).
 */
final class HudSlots {

    /** At most this many cards. */
    static final int MAX_CARDS = 3;
    /**
     * Cards end above this row (px below the radar block's top): the scoreboard sidebar (title + 3 lines since
     * 2026-11-29) starts below it from 720p at GUI 2 up to 1440p at GUI 4. A card that would cross it waits.
     */
    static final int CARD_FLOOR = 140;
    /** Text width of a card before it wraps (vanilla font px); wrapped lines are evened out, up to three. */
    static final int CARD_TEXT = 168;
    private static final int CARD_LINES = 3;
    private static final int CARD_GAP = 2;
    /** Focus frame top, px under the middle of the screen (clear of the crosshair). */
    static final int FOCUS_Y = 20;
    /** The focus element's well: x 12..118 of the frame. */
    private static final int WELL_X = 12;
    private static final int WELL_W = 107;
    private static final int LABEL_W = 230;

    private HudSlots() {
    }

    // ------------------------------------------------------------------ cards

    /** Draws the cards from {@code top} (px below the radar block's top) down. */
    static void cards(HudPen pen, Player player, int state, int top) {
        List<HudTop.Card> cards = HudTop.cards(player, MAX_CARDS);
        int y = top;
        for (HudTop.Card card : cards) {
            List<HudText.Run> runs = HudText.runs(card.text());
            BarChrome.Icon icon = card.icon();
            if (HudText.blank(runs) && icon == null) {
                continue;
            }
            List<List<HudText.Run>> lines = HudText.balanced(runs, CARD_TEXT, CARD_LINES);
            int n = Math.max(1, Math.min(CARD_LINES, lines.size()));
            int textW = 0;
            for (List<HudText.Run> line : lines) {
                textW = Math.max(textW, HudText.width(line));
            }
            int iconW = icon == null ? 0 : icon.size() + 3;
            int width = 6 + iconW + textW + 5;
            int h = HudPen.CARD_H[n - 1];
            if (y + h > CARD_FLOOR) {
                break;
            }
            int x0 = HudPen.RADAR_W - width;

            pen.at(x0).card(n, width, PanelPalette.card(state, y, PanelPalette.WHITE));
            pen.at(x0 + 2).accent(n, PanelPalette.card(state, y + 2, accent(card)));
            if (icon != null) {
                int iy = y + 3 + (7 - icon.size()) / 2;
                pen.at(x0 + 6).tiny(icon, PanelPalette.card(state, iy, PanelPalette.WHITE));
            }
            int tx = x0 + 6 + iconW;
            for (int i = 0; i < lines.size() && i < CARD_LINES; i++) {
                pen.at(tx);
                int row = y + 3 + HudPen.LINE * i + HudPen.TEXT_RISE;
                for (HudText.Run run : lines.get(i)) {
                    pen.text(run.text(), PanelPalette.card(state, row, run.tint()), run.bold());
                }
            }
            if (strip(card)) {
                int stripW = width - 4;
                int px = (int) Math.round(Math.max(0f, Math.min(1f, card.progress())) * stripW);
                if (px > 0) {
                    // the 2 px strips sit one pixel under their row: the well is rows h-3, h-2
                    pen.at(x0 + 2).fill(HudPen.Fill.XP, px,
                            PanelPalette.card(state, y + h - 4, HudText.bar(card.color())));
                }
            }
            y += h + CARD_GAP;
        }
    }

    /** A card's accent: the colour of the frame its bar wears at the top. */
    private static int accent(HudTop.Card card) {
        BarChrome.Family family = card.family();
        if (family != null) {
            return switch (family) {
                case BOSS, PHASE -> PanelPalette.FAM_BOSS;
                case QUEST -> PanelPalette.FAM_QUEST;
                case HINT -> PanelPalette.BAR_PINK;
                case EVENT -> PanelPalette.FAM_EVENT;
                case GATHER -> PanelPalette.FAM_GATHER;
                case ISLAND -> PanelPalette.FAM_ISLAND;
                case DUNGEON -> PanelPalette.FOCUS_IDLE;
                case RITUAL -> PanelPalette.FAM_RITUAL;
            };
        }
        return switch (card.tier()) {
            case BOSS, DETAIL -> PanelPalette.FAM_BOSS;
            case EVENT -> PanelPalette.FAM_EVENT;
            case PROGRESS -> PanelPalette.FAM_QUEST;
            case STATUS -> PanelPalette.FAM_ISLAND;
            case HINT -> PanelPalette.BAR_PINK;
        };
    }

    /** Hints are a line, not a bar: no strip. */
    private static boolean strip(HudTop.Card card) {
        return card.tier() != HudTop.Tier.HINT && card.color() != net.kyori.adventure.bossbar.BossBar.Color.PINK
                && card.family() != BarChrome.Family.HINT;
    }

    // ------------------------------------------------------------------ focus

    /** Draws this player's focus element, if one is up. */
    static void focus(HudPen pen, Player player) {
        HudFocus.Focus focus = HudFocus.current(player);
        if (focus == null) {
            return;
        }
        int x0 = -HudPen.FOCUS_W / 2;
        int y = FOCUS_Y;
        int tint = tint(focus.tint());
        pen.at(x0).focusFrame(PanelPalette.focus(y, PanelPalette.WHITE));
        if (focus.icon() != null) {
            int s = focus.icon().size();
            pen.at(x0 + 1 + (10 - s) / 2).tiny(focus.icon(), PanelPalette.focus(y + 1 + (9 - s) / 2, PanelPalette.WHITE));
        }
        int wx = x0 + WELL_X;
        // the 7 px fill strips sit one pixel under their row: the well is rows 2..8
        int fillRow = y + 1;
        if (focus.track()) {
            track(pen, focus, wx, fillRow, y);
        } else if (focus.fill() >= 0f) {
            int px = (int) Math.round(focus.fill() * WELL_W);
            if (focus.fill() > 0f && px == 0) {
                px = 1;
            }
            if (px > 0) {
                pen.at(wx).fill(HudPen.Fill.CD, px, PanelPalette.focus(fillRow, tint));
            }
            int n = focus.notches();
            for (int k = 1; k < n; k++) {
                pen.at(wx + (int) Math.round(k * WELL_W / (double) n)).fill(HudPen.Fill.CD, 1,
                        PanelPalette.focus(fillRow, PanelPalette.NOTCH));
            }
        }
        int below = y + HudPen.FOCUS_H + 1;
        if (focus.time() >= 0f) {
            int timeTint = tint(focus.timeTint() == null ? focus.tint() : focus.timeTint());
            pen.at(wx).fill(HudPen.Fill.XP, WELL_W, PanelPalette.focus(below - 1, PanelPalette.STRIP_TRACK));
            int px = (int) Math.round(focus.time() * WELL_W);
            if (px > 0) {
                pen.at(wx).fill(HudPen.Fill.XP, px, PanelPalette.focus(below - 1, timeTint));
            }
            below += 3;
        }
        label(pen, focus.label(), below + 2);
    }

    private static void track(HudPen pen, HudFocus.Focus focus, int wx, int fillRow, int y) {
        int cells = focus.cells();
        boolean lit = focus.tint() == HudFocus.Tint.HOT || focus.tint() == HudFocus.Tint.GOOD;
        int zoneFrom = cellX(wx, cells, focus.zoneFrom());
        int zoneTo = cellX(wx, cells, focus.zoneFrom() + focus.zoneSize());
        if (focus.zoneSize() > 0 && zoneTo > zoneFrom) {
            pen.at(zoneFrom).fill(HudPen.Fill.CD, zoneTo - zoneFrom,
                    PanelPalette.focus(fillRow, lit ? PanelPalette.CD_READY : PanelPalette.FOCUS_ZONE));
        }
        if (focus.bestSize() > 0) {
            int bestFrom = cellX(wx, cells, focus.bestFrom());
            int bestTo = cellX(wx, cells, focus.bestFrom() + focus.bestSize());
            if (bestTo > bestFrom) {
                pen.at(bestFrom).fill(HudPen.Fill.CD, bestTo - bestFrom,
                        PanelPalette.focus(fillRow, lit ? PanelPalette.FOCUS_HOT : PanelPalette.FAM_BOSS));
            }
        }
        if (focus.marker() >= 0 && focus.marker() < cells) {
            int left = cellX(wx, cells, focus.marker());
            int right = cellX(wx, cells, focus.marker() + 1);
            int mx = (left + right) / 2 - 1;
            int markerTint = focus.markerTint() != null ? tint(focus.markerTint())
                    : focus.tint() == HudFocus.Tint.HOT ? PanelPalette.FOCUS_HOT
                    : focus.tint() == HudFocus.Tint.GOOD ? PanelPalette.CD_READY : PanelPalette.WHITE;
            pen.at(mx).marker(PanelPalette.focus(y - 1, markerTint));
        }
    }

    /** Left edge of track cell {@code i} (cell {@code cells} = the well's right edge). */
    private static int cellX(int wx, int cells, int i) {
        int c = Math.max(0, Math.min(cells, i));
        return wx + (int) Math.round(c * WELL_W / (double) Math.max(1, cells));
    }

    /** What to do now, centred under the element, with a hard ink shadow so it reads over sky and snow. */
    private static void label(HudPen pen, String text, int top) {
        if (text == null || text.isBlank()) {
            return;
        }
        List<List<HudText.Run>> lines = HudText.balanced(HudText.legacy(text, PanelPalette.WHITE), LABEL_W, 2);
        for (int i = 0; i < lines.size(); i++) {
            List<HudText.Run> line = lines.get(i);
            int w = HudText.width(line);
            int x = -w / 2;
            int row = top + HudPen.LINE * i + HudPen.TEXT_RISE;
            pen.at(x + 1);
            for (HudText.Run run : line) {
                pen.text(run.text(), PanelPalette.focus(row + 1, PanelPalette.NOTCH), run.bold());
            }
            pen.at(x);
            for (HudText.Run run : line) {
                pen.text(run.text(), PanelPalette.focus(row, run.tint()), run.bold());
            }
        }
    }

    private static int tint(HudFocus.Tint tint) {
        if (tint == null) {
            return PanelPalette.WHITE;
        }
        return switch (tint) {
            case IDLE -> PanelPalette.FOCUS_IDLE;
            case CALM -> PanelPalette.FAM_GATHER;
            case READY -> PanelPalette.FAM_BOSS;
            case HOT -> PanelPalette.FOCUS_HOT;
            case GOOD -> PanelPalette.CD_READY;
            case WARN -> PanelPalette.FAM_EVENT;
            case BAD -> PanelPalette.DENY;
            case MAGIC -> PanelPalette.FAM_RITUAL;
        };
    }
}
