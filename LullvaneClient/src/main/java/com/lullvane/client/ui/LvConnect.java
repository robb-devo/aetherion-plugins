package com.lullvane.client.ui;

import com.lullvane.client.LvConfig;
import com.lullvane.client.mixin.ConnectScreenAccessor;
import com.lullvane.client.mixin.ReceivingLevelScreenAccessor;
import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.network.chat.Component;

/**
 * The screens between clicking "Join" and standing in the world (connecting, the server switching, loading terrain)
 * in the loading screen's style: the hub at night, the wordmark, a spinner and Minecraft's status text. Their buttons
 * (Cancel, Disconnect) stay as they are.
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

    /** Top of the highest visible button, in physical pixels (so nothing is drawn under it), or the window height. */
    private static float widgetsTop(Screen s) {
        float top = LvUi.height();
        double k = LvUi.height() / (double) Math.max(1, s.height);
        for (GuiEventListener l : s.children()) {
            if (l instanceof AbstractWidget w && w.visible && !(w instanceof StringWidget)) {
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
            if (l instanceof AbstractWidget w && w.visible && !(w instanceof StringWidget)) {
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
        float spin = Math.max(14f, 18f * u);
        int wmW = Math.round(Math.min(w * 0.42f, 520f * u));
        float wmH = wmW * LvAssets.wordmarkAspect();
        float gap1 = 40f * u;
        float gap2 = 26f * u;
        float textH = LvText.capHeight(LvText.Face.BOLD, tpx);
        float block = wmH + gap1 + spin * 2f + gap2 + textH;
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
        float t = Math.max(2f, 3f * u);
        LvDraw.ring(g, cx, cy, spin, t, 0, Math.PI * 2, 0x30FFFFFF);
        LvDraw.ring(g, cx, cy, spin, t, a, Math.PI * 0.55, LvUi.GOLD);
        LvDraw.ring(g, cx, cy, spin, t, a + Math.PI, Math.PI * 0.25, LvDraw.alpha(LvUi.ARCANE_SOFT, 0.9f));
        y += spin * 2f + gap2;
        String shown = LvText.fit(LvText.Face.BOLD, tpx, text, w - 60f * u);
        float lineTop = y - (LvText.ascent(LvText.Face.BOLD, tpx) - textH);
        LvText.shadow(g, LvText.Face.BOLD, tpx, shown, cx - LvText.width(LvText.Face.BOLD, tpx, shown) / 2f, lineTop + 1f, 0x8C000000);
        LvText.drawCentered(g, LvText.Face.BOLD, tpx, shown, cx, lineTop, LvUi.TEXT);
        LvBackdrop.tip(g, 1f, widgetsBottom(s));
        LvDraw.end(g);
    }
}
