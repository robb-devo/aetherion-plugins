package com.lullvane.client.ui;

import com.lullvane.client.LvConfig;
import com.lullvane.client.mixin.ConnectScreenAccessor;
import com.lullvane.client.mixin.ReceivingLevelScreenAccessor;
import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The screens between clicking "Join" and standing in the world (connecting, the server switching, loading terrain)
 * in the loading screen's style: the hub at night, the wordmark, a spinner and Minecraft's status text. Their buttons
 * (Cancel, Disconnect) keep their place and their job and are drawn as our plain button. The screen after a lost
 * connection belongs here too: the same night, the wordmark, what happened in our type, Minecraft's button underneath.
 */
public final class LvConnect {
    private LvConnect() {
    }

    public static boolean handles(Screen s) {
        if (s == null || !LvConfig.get().loadingScreen) {
            return false;
        }
        if (s instanceof ConnectScreen || s instanceof ServerReconfigScreen) {
            return true;
        }
        return s instanceof ReceivingLevelScreen r
            && ((ReceivingLevelScreenAccessor) r).lullvane$reason() == ReceivingLevelScreen.Reason.OTHER;
    }

    /** "Connection lost", "Failed to connect": the screen that says why one is not on the server (any more). */
    public static boolean disconnected(Screen s) {
        return s instanceof DisconnectedScreen && LvConfig.get().loadingScreen;
    }

    /** One of the screens whose Minecraft buttons are drawn our way. */
    public static boolean styles(Screen s) {
        return handles(s) || disconnected(s);
    }

    private static String plain(Component c) {
        String text = c == null ? "" : ChatFormatting.stripFormatting(c.getString());
        return text == null ? "" : text.trim();
    }

    /**
     * The disconnect screen: Minecraft lays out a title, the reason and its buttons; the two texts are hidden and
     * drawn here in our type above the buttons, which stay where Minecraft put them.
     */
    public static void renderDisconnected(Screen s, GuiGraphics g) {
        LvBackdrop.loading(g, 1f);
        String title = plain(s.getTitle());
        String reason = "";
        for (GuiEventListener l : s.children()) {
            if (l instanceof AbstractStringWidget t) {
                t.visible = false;
                if (t instanceof MultiLineTextWidget) {
                    reason = plain(t.getMessage());
                }
            }
        }
        int w = LvUi.width();
        int h = LvUi.height();
        float u = LvUi.unit();
        int tpx = LvUi.fs(24);
        int rpx = LvUi.fs(17);
        float step = Math.round(rpx * 1.5f);
        List<String> lines = new ArrayList<>();
        float max = Math.min(w - 60f * u, 760f * u);
        for (String paragraph : reason.split("\n")) {
            if (paragraph.isBlank()) {
                continue;
            }
            lines.addAll(LvText.wrap(LvText.Face.REGULAR, rpx, paragraph.trim(), max));
        }
        if (lines.size() > 8) {
            lines = new ArrayList<>(lines.subList(0, 8));
        }
        float titleH = LvText.capHeight(LvText.Face.BOLD, tpx);
        float text = titleH + (lines.isEmpty() ? 0f : 20f * u + lines.size() * step);
        int wmW = Math.round(Math.min(w * 0.36f, 440f * u));
        float wmH = wmW * LvAssets.wordmarkAspect();
        float gap = 44f * u;
        float toButtons = 36f * u;
        float buttons = stackHeight(s);
        float all = wmH + gap + text + toButtons + buttons;
        boolean mark = all <= h - 48f * u;
        if (!mark) {
            all -= wmH + gap;
        }
        float blockTop = Math.max(24f * u, h * 0.47f - all / 2f);
        float top = blockTop + (mark ? wmH + gap : 0f);
        place(s, Math.round(top + text + toButtons));
        LvDraw.begin(g);
        if (mark) {
            LvDraw.wordmark(g, Math.round((w - wmW) / 2f), Math.round(blockTop), wmW, 1f);
        }
        float cx = w / 2f;
        float y = Math.round(top) - (LvText.ascent(LvText.Face.BOLD, tpx) - titleH);
        LvText.drawCentered(g, LvText.Face.BOLD, tpx, LvText.fit(LvText.Face.BOLD, tpx, title, max), cx, y, LvUi.TEXT);
        y = Math.round(top) + titleH + 20f * u;
        float lift = LvText.ascent(LvText.Face.REGULAR, rpx) - LvText.capHeight(LvText.Face.REGULAR, rpx);
        for (String line : lines) {
            LvText.drawCentered(g, LvText.Face.REGULAR, rpx, line, cx, y - lift + (step - LvText.capHeight(LvText.Face.REGULAR, rpx)) / 2f, LvUi.TEXT_DIM);
            y += step;
        }
        LvDraw.end(g);
    }

    private static String status(Screen s) {
        Component c;
        if (s instanceof ConnectScreen cs) {
            c = ((ConnectScreenAccessor) cs).lullvane$status();
        } else if (s instanceof ReceivingLevelScreen) {
            c = Component.translatable("multiplayer.downloadingTerrain");
        } else {
            c = s.getTitle();
        }
        String text = c == null ? "" : c.getString().trim();
        while (text.endsWith(".") || text.endsWith("…")) {
            text = text.substring(0, text.length() - 1).trim();
        }
        return text;
    }

    private static float buttonHeight() {
        return Math.round(Math.max(LvUi.fs(18) * 2.3f, 44f * LvUi.unit()));
    }

    private static List<AbstractWidget> buttons(Screen s) {
        List<AbstractWidget> out = new ArrayList<>();
        for (GuiEventListener l : s.children()) {
            if (l instanceof AbstractWidget w && w.visible && !(w instanceof AbstractStringWidget)) {
                out.add(w);
            }
        }
        out.sort((a, b) -> Integer.compare(a.getY(), b.getY()));
        return out;
    }

    /** Height of the screen's buttons as our stack, in physical pixels. */
    private static float stackHeight(Screen s) {
        int n = buttons(s).size();
        return n == 0 ? 0f : n * buttonHeight() + (n - 1) * Math.round(10f * LvUi.unit());
    }

    /**
     * Minecraft sizes and places its buttons in GUI units, so they grow with the GUI scale (a 800 px slab at scale 4).
     * This puts them where and how big our design wants them, whatever the scale: one centred stack from
     * {@code top} (physical pixels) down. The widgets themselves are moved, so the click area is the drawn button.
     * Called every frame before the widgets draw; Minecraft only lays them out again on a resize.
     */
    private static void place(Screen s, float top) {
        double k = LvUi.height() / (double) Math.max(1, s.height);
        float u = LvUi.unit();
        float bw = Math.round(Math.max(220f, 300f * u));
        float bh = buttonHeight();
        float gap = Math.round(10f * u);
        float y = top;
        for (AbstractWidget b : buttons(s)) {
            int gw = Math.max(1, (int) Math.round(bw / k));
            int gh = Math.max(1, (int) Math.round(bh / k));
            b.setRectangle(gw, gh, (int) Math.round((LvUi.width() - bw) / 2.0 / k), (int) Math.round(y / k));
            y += bh + gap;
        }
    }

    /** Top of the highest visible button, in physical pixels (so nothing is drawn under it), or the window height. */
    private static float widgetsTop(Screen s) {
        float top = LvUi.height();
        double k = LvUi.height() / (double) Math.max(1, s.height);
        for (GuiEventListener l : s.children()) {
            if (l instanceof AbstractWidget w && w.visible && !(w instanceof AbstractStringWidget)) {
                top = (float) Math.min(top, w.getY() * k);
            }
        }
        return top;
    }

    /** Bottom of the lowest visible button, in physical pixels, or 0 without buttons (the tip stays below it). */
    private static float widgetsBottom(Screen s) {
        float bottom = 0f;
        double k = LvUi.height() / (double) Math.max(1, s.height);
        for (GuiEventListener l : s.children()) {
            if (l instanceof AbstractWidget w && w.visible && !(w instanceof AbstractStringWidget)) {
                bottom = (float) Math.max(bottom, (w.getY() + w.getHeight()) * k);
            }
        }
        return bottom;
    }

    /** Draws the whole background with wordmark, spinner and status. GUI coordinates in, physical pixels inside. */
    public static void render(Screen s, GuiGraphics g, float partial) {
        LvBackdrop.loading(g, 1f);
        int w = LvUi.width();
        int h = LvUi.height();
        float u = LvUi.unit();
        LvDraw.begin(g);
        String text = status(s);
        int tpx = LvUi.fs(22);
        float spin = Math.max(12f, 14f * u);
        int wmW = Math.round(Math.min(w * 0.42f, 520f * u));
        float wmH = wmW * LvAssets.wordmarkAspect();
        float gap1 = 40f * u;
        float gap2 = 26f * u;
        float textH = LvText.capHeight(LvText.Face.BOLD, tpx);
        float block = wmH + gap1 + spin * 2f + gap2 + textH;
        place(s, Math.round(h * 0.76f));
        float limit = widgetsTop(s) - 36f * u;
        float bottom = Math.min(h * 0.43f + block / 2f, limit);
        float top = bottom - block;
        if (top < 24f * u) {
            // little room above the buttons: a smaller wordmark
            float scale = Math.max(0.4f, (bottom - 24f * u - (block - wmH)) / wmH);
            wmW = Math.round(wmW * scale);
            wmH = wmW * LvAssets.wordmarkAspect();
            top = bottom - (wmH + gap1 + spin * 2f + gap2 + textH);
        }
        float y = Math.round(top);
        LvDraw.wordmark(g, Math.round((w - wmW) / 2f), y, wmW, 1f);
        y += wmH + gap1;
        float cx = w / 2f;
        float cy = y + spin;
        double a = (Util.getMillis() % 1100L) / 1100.0 * Math.PI * 2;
        float t = Math.max(2f, 2f * u);
        LvDraw.ring(g, cx, cy, spin, t, 0, Math.PI * 2, LvUi.LINE);
        LvDraw.ring(g, cx, cy, spin, t, a, Math.PI * 0.5, LvUi.GOLD);
        y += spin * 2f + gap2;
        String shown = LvText.fit(LvText.Face.BOLD, tpx, text, w - 60f * u);
        float lineTop = y - (LvText.ascent(LvText.Face.BOLD, tpx) - textH);
        LvText.shadow(g, LvText.Face.BOLD, tpx, shown, cx - LvText.width(LvText.Face.BOLD, tpx, shown) / 2f, lineTop + 1f, 0x8C000000);
        LvText.drawCentered(g, LvText.Face.BOLD, tpx, shown, cx, lineTop, LvUi.TEXT);
        LvBackdrop.tip(g, 1f, widgetsBottom(s));
        LvDraw.end(g);
    }

    /**
     * One of Minecraft's buttons on these screens as our plain button: one flat plate, one hairline that turns brass
     * under the pointer, drawn in physical pixels on the widget's bounds ({@link #place} gave it ours).
     */
    public static void button(AbstractWidget b, GuiGraphics g) {
        Screen s = net.minecraft.client.Minecraft.getInstance().screen;
        if (s == null) {
            return;
        }
        double k = LvUi.height() / (double) Math.max(1, s.height);
        float x = Math.round(b.getX() * k);
        float y = Math.round(b.getY() * k);
        float w = Math.round(b.getWidth() * k);
        float h = Math.round(b.getHeight() * k);
        boolean hot = b.isActive() && b.isHoveredOrFocused();
        float fade = b.isActive() ? 1f : 0.45f;
        LvDraw.begin(g);
        float r = LvUi.radius();
        LvDraw.roundRect(g, x, y, w, h, r, hot ? LvUi.GLASS_HOVER : LvUi.GLASS);
        LvDraw.roundOutline(g, x, y, w, h, r, LvUi.hair(), hot ? LvUi.GOLD : LvUi.LINE);
        LvText.Face face = LvText.Face.BOLD;
        int px = Math.max(8, Math.min(LvUi.fs(18), Math.round(h * 0.5f)));
        String label = LvText.fit(face, px, b.getMessage().getString(), w - 2f * Math.max(8f, 14f * LvUi.unit()));
        float cap = LvText.capHeight(face, px);
        float lineTop = y + (h - cap) / 2f - (LvText.ascent(face, px) - cap);
        LvText.drawCentered(g, face, px, label, x + w / 2f, lineTop, LvDraw.alpha(hot ? 0xFFFFFFFF : LvUi.TEXT, fade));
        LvDraw.end(g);
    }
}
