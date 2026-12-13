package com.lullvane.client.ui;

import com.lullvane.client.L;
import com.lullvane.client.LullvaneClient;
import com.lullvane.client.LvServer;
import com.lullvane.client.compat.ModMenuBridge;
import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The Lullvane main menu: the hub turning slowly behind the LULLVANE wordmark, "Join Lullvane" with the live player
 * count as the one filled button, and the rest of the menu as a plain list of words under it. Discord, website and
 * language are text links top right.
 */
public class LvTitleScreen extends LvScreen {
    private boolean intro;
    private final List<LvWidget> introOrder = new ArrayList<>();

    public LvTitleScreen(boolean fading) {
        super(Component.translatable("narrator.screen.title"), null);
        this.intro = fading;
    }

    /** Where the wordmark sits, so the loading screen can glide its own wordmark there. */
    public static final class Layout {
        public final float u;
        public final float colX;
        public final float colW;
        public final float wmX;
        public final float wmY;
        public final int wmW;
        public final float wmH;
        public final float joinY;
        public final float joinH;
        public final float btnY;
        public final float btnH;
        public final float gap;
        public final float ruleY;

        private Layout(int w, int h) {
            u = LvUi.unit();
            colW = Math.round(Math.max(250f, 420f * u));
            colX = Math.round(Math.max(28f, Math.min(w * 0.075f, 150f * u)));
            wmW = Math.round(Math.min(colW * 1.12f, w - colX * 2f));
            wmH = Math.round(wmW * LvAssets.wordmarkAspect());
            joinH = Math.round(Math.max(76f * u, LvUi.fs(24) * 2.9f));
            btnH = Math.round(Math.max(46f * u, LvUi.fs(20) * 1.9f));
            gap = 0f;
            float afterWm = Math.round(56f * u);
            float afterJoin = Math.round(20f * u);
            int rows = ModMenuBridge.available() ? 6 : 5;
            float total = wmH + afterWm + joinH + afterJoin + rows * btnH;
            float top = Math.round(Math.max(h * 0.06f, (h - total) * 0.45f));
            wmX = colX;
            wmY = top;
            ruleY = Math.round(top + wmH + afterWm / 2f);
            joinY = top + wmH + afterWm;
            btnY = joinY + joinH + afterJoin;
        }

        public static Layout of(int w, int h) {
            return new Layout(w, h);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        // the main menu has nothing to go back to
    }

    @Override
    public void tick() {
        LvServer.refresh(false);
    }

    @Override
    protected void build() {
        LvServer.refresh(false);
        Layout l = Layout.of(pw, ph);
        introOrder.clear();

        Component mpReason = multiplayerDisabledReason();
        LvButton join = add(new LvButton(LvButton.Style.PRIMARY, L.t("title.join"), () -> LvServer.join(this)));
        join.font(24).subline(LvServer::statusLine, LvTitleScreen::statusDot);
        join.bounds(l.colX, l.joinY, l.colW, l.joinH);
        if (mpReason != null) {
            join.active = false;
            join.tooltip = mpReason.getString();
        }
        introOrder.add(join);

        float y = l.btnY;
        y = row(l, y, L.mc("menu.singleplayer"), null, () -> minecraft.setScreen(new SelectWorldScreen(this)));
        y = row(l, y, L.mc("menu.multiplayer"), mpReason, () -> minecraft.setScreen(
            minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this)));
        y = row(l, y, L.t("title.settings"), null, () -> minecraft.setScreen(new LvSettingsScreen(this)));
        if (ModMenuBridge.available()) {
            y = row(l, y, L.t("title.mods"), null, () -> ModMenuBridge.openMods(this));
        }
        y = row(l, y, stripDots(L.mc("menu.options")), null, () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)));
        row(l, y, L.mc("menu.quit"), null, () -> minecraft.stop());

        // top right: Discord, website, language, as words
        float m = Math.round(Math.max(16f, 28f * u));
        int lpx = LvUi.fs(15);
        float lh = Math.round(lpx * 2.2f);
        float lx = pw - m + 10f * u;
        lx = link(L.t("title.language"), lx, m, lh,
            () -> minecraft.setScreen(new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager())));
        lx = link(L.t("title.website"), lx, m, lh, () -> Util.getPlatform().openUri(LvServer.WEBSITE));
        link(L.t("title.discord"), lx, m, lh, () -> Util.getPlatform().openUri(LvServer.DISCORD));

        // bottom right: Mojang's copyright line, which opens the credits like the vanilla menu
        int cpx = LvUi.fs(14);
        String credits = I18n.get("title.credits");
        float cw = LvText.width(LvText.Face.REGULAR, cpx, credits) + 20f * u + 2f;
        float ch = cpx * 2f;
        LvButton copy = add(new LvButton(LvButton.Style.GHOST, credits, () -> minecraft.setScreen(new CreditsAndAttributionScreen(this))));
        copy.font(14).center().bounds(pw - m - cw + 10f * u, ph - m * 0.7f - ch, cw, ch);

        if (intro) {
            for (LvWidget w : widgets) {
                w.alpha = 0f;
            }
        }
    }

    /** One line of the menu list; returns the y of the next. */
    private float row(Layout l, float y, String label, Component disabled, Runnable action) {
        LvButton b = add(new LvButton(LvButton.Style.ROW, label, action));
        b.font(20).bounds(l.colX, y, l.colW, l.btnH);
        if (disabled != null) {
            b.active = false;
            b.tooltip = disabled.getString();
        }
        introOrder.add(b);
        return y + l.btnH + l.gap;
    }

    /** A text link whose right edge is {@code right}; returns the right edge of the next one to its left. */
    private float link(String label, float right, float y, float h, Runnable action) {
        float w = Math.round(LvText.width(LvText.Face.REGULAR, LvUi.fs(15), label) + 20f * u + 2f);
        LvButton b = add(new LvButton(LvButton.Style.GHOST, label, action));
        b.font(15).center().bounds(right - w, y, w, h);
        introOrder.add(b);
        return right - w - Math.round(6f * u);
    }

    private static String stripDots(String s) {
        return s.endsWith("...") ? s.substring(0, s.length() - 3) : (s.endsWith("…") ? s.substring(0, s.length() - 1) : s);
    }

    private static Integer statusDot() {
        return switch (LvServer.status()) {
            case ONLINE -> LvUi.GREEN;
            case OFFLINE -> LvUi.RED;
            default -> LvDraw.alpha(LvUi.AMBER, 0.55f + 0.45f * (float) Math.sin(Util.getMillis() / 180.0));
        };
    }

    private Component multiplayerDisabledReason() {
        if (minecraft.allowsMultiplayer()) {
            return null;
        }
        if (minecraft.isNameBanned()) {
            return Component.translatable("title.multiplayer.disabled.banned.name");
        }
        var ban = minecraft.multiplayerBan();
        if (ban != null) {
            return ban.expires() != null
                ? Component.translatable("title.multiplayer.disabled.banned.temporary")
                : Component.translatable("title.multiplayer.disabled.banned.permanent");
        }
        return Component.translatable("title.multiplayer.disabled");
    }

    @Override
    protected void animate(float dt) {
        if (!intro) {
            return;
        }
        boolean done = true;
        for (int i = 0; i < introOrder.size(); i++) {
            LvWidget w = introOrder.get(i);
            float t = LvUi.clamp((time - 0.15f - i * 0.055f) / 0.55f, 0f, 1f);
            float e = LvUi.easeOut(t);
            w.alpha = e;
            w.offsetX = -34f * u * (1f - e);
            done &= t >= 1f;
        }
        float rest = LvUi.easeOut(LvUi.clamp((time - 0.5f) / 0.6f, 0f, 1f));
        for (LvWidget w : widgets) {
            if (!introOrder.contains(w)) {
                w.alpha = rest;
            }
        }
        if (done && rest >= 1f) {
            intro = false;
            for (LvWidget w : widgets) {
                w.alpha = 1f;
                w.offsetX = 0f;
            }
        }
    }

    /** While the Lullvane loading screen glides its wordmark into place, this screen leaves its own out. */
    private boolean wordmarkHandedOver() {
        return LvLoading.wordmarkGliding;
    }

    @Override
    protected void drawContent(GuiGraphics g, double mx, double my, float dt) {
        Layout l = Layout.of(pw, ph);
        float shadeW = l.colX + l.colW + 380f * u;
        int ink = LvUi.INK & 0x00FFFFFF;
        LvDraw.gradH(g, 0, 0, shadeW, ph, 0xD0000000 | ink, ink);
        LvDraw.gradV(g, 0, ph - 200f * u, pw, ph, ink, 0x90000000 | ink);
        LvDraw.gradV(g, 0, 0, pw, 150f * u, 0x60000000 | ink, ink);
        vignette(g, 0.85f);

        if (!wordmarkHandedOver()) {
            float wa = intro ? LvUi.easeOut(LvUi.clamp(time / 0.6f, 0f, 1f)) : 1f;
            LvDraw.wordmark(g, l.wmX, l.wmY, l.wmW, wa, false);
        }
        // one hairline between the name and the menu
        float ra = intro ? LvUi.easeOut(LvUi.clamp((time - 0.2f) / 0.6f, 0f, 1f)) : 1f;
        LvDraw.rect(g, l.colX, l.ruleY, l.colX + l.colW * ra, l.ruleY + LvUi.hair(), LvDraw.alpha(LvUi.LINE, ra));

        float m = Math.round(Math.max(16f, 28f * u));
        int vpx = LvUi.fs(14);
        String version = L.f("title.version", LullvaneClient.version(), SharedConstants.getCurrentVersion().getName());
        float fa = intro ? LvUi.clamp((time - 0.6f) / 0.6f, 0f, 1f) : 1f;
        LvText.draw(g, LvText.Face.REGULAR, vpx, version, l.colX, ph - m * 0.7f - vpx * 1.5f, LvDraw.alpha(LvUi.TEXT_FAINT, fa));
    }
}
