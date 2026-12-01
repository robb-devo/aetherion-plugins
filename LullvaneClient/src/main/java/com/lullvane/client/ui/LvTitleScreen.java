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
import net.minecraft.client.gui.screens.LoadingOverlay;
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
 * count above Singleplayer, and the rest of the menu in a column on the left.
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

        private Layout(int w, int h) {
            u = LvUi.unit();
            colW = Math.round(Math.max(250f, 420f * u));
            colX = Math.round(Math.max(28f, Math.min(w * 0.075f, 150f * u)));
            wmW = Math.round(Math.min(colW * 1.12f, w - colX * 2f));
            wmH = Math.round(wmW * LvAssets.wordmarkAspect());
            joinH = Math.round(Math.max(84f * u, LvUi.fs(26) * 2.9f));
            btnH = Math.round(Math.max(54f * u, LvUi.fs(20) * 2.2f));
            gap = Math.round(Math.max(6f, 10f * u));
            float afterWm = Math.round(44f * u);
            float afterJoin = Math.round(22f * u);
            float total = wmH + afterWm + joinH + afterJoin + 5f * btnH + 4f * gap;
            float top = Math.round(Math.max(h * 0.06f, (h - total) * 0.47f));
            wmX = colX;
            wmY = top;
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
        join.icon(LvAssets.Icon.PLAY).font(27).subline(LvServer::statusLine, LvTitleScreen::statusDot);
        join.bounds(l.colX, l.joinY, l.colW, l.joinH);
        if (mpReason != null) {
            join.active = false;
            join.tooltip = mpReason.getString();
        }
        introOrder.add(join);

        float y = l.btnY;
        LvButton sp = add(new LvButton(LvButton.Style.SECONDARY, L.mc("menu.singleplayer"),
            () -> minecraft.setScreen(new SelectWorldScreen(this))));
        sp.icon(LvAssets.Icon.PERSON).bounds(l.colX, y, l.colW, l.btnH);
        introOrder.add(sp);
        y += l.btnH + l.gap;

        LvButton mp = add(new LvButton(LvButton.Style.SECONDARY, L.mc("menu.multiplayer"), () -> minecraft.setScreen(
            minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this))));
        mp.icon(LvAssets.Icon.PEOPLE).bounds(l.colX, y, l.colW, l.btnH);
        if (mpReason != null) {
            mp.active = false;
            mp.tooltip = mpReason.getString();
        }
        introOrder.add(mp);
        y += l.btnH + l.gap;

        LvButton settings = add(new LvButton(LvButton.Style.SECONDARY, L.t("title.settings"),
            () -> minecraft.setScreen(new LvSettingsScreen(this))));
        settings.icon(LvAssets.Icon.SLIDERS).bounds(l.colX, y, l.colW, l.btnH);
        introOrder.add(settings);
        y += l.btnH + l.gap;

        if (ModMenuBridge.available()) {
            float half = Math.round((l.colW - l.gap) / 2f);
            LvButton mods = add(new LvButton(LvButton.Style.SECONDARY, L.t("title.mods"), () -> ModMenuBridge.openMods(this)));
            mods.icon(LvAssets.Icon.CUBE).bounds(l.colX, y, half, l.btnH);
            LvButton options = add(new LvButton(LvButton.Style.SECONDARY, stripDots(L.mc("menu.options")),
                () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));
            options.icon(LvAssets.Icon.GEAR).bounds(l.colX + l.colW - half, y, half, l.btnH);
            introOrder.add(mods);
            introOrder.add(options);
        } else {
            LvButton options = add(new LvButton(LvButton.Style.SECONDARY, stripDots(L.mc("menu.options")),
                () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));
            options.icon(LvAssets.Icon.GEAR).bounds(l.colX, y, l.colW, l.btnH);
            introOrder.add(options);
        }
        y += l.btnH + l.gap;

        LvButton quit = add(new LvButton(LvButton.Style.GHOST, L.mc("menu.quit"), () -> minecraft.stop()));
        quit.icon(LvAssets.Icon.POWER).bounds(l.colX, y, l.colW, l.btnH);
        introOrder.add(quit);

        // top right: Discord, website, language
        float ib = Math.round(Math.max(34f, 46f * u));
        float m = Math.round(Math.max(16f, 28f * u));
        float ix = pw - m - ib;
        LvIconButton lang = add(new LvIconButton(LvAssets.Icon.GLOBE, L.t("title.language"),
            () -> minecraft.setScreen(new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager()))));
        lang.bounds(ix, m, ib, ib);
        ix -= ib + 12f * u;
        LvIconButton web = add(new LvIconButton(LvAssets.Icon.HOME, L.t("title.website"), () -> Util.getPlatform().openUri(LvServer.WEBSITE)));
        web.bounds(ix, m, ib, ib);
        ix -= ib + 12f * u;
        LvIconButton discord = add(new LvIconButton(LvAssets.Icon.CHAT, L.t("title.discord"), () -> Util.getPlatform().openUri(LvServer.DISCORD)));
        discord.bounds(ix, m, ib, ib);
        introOrder.add(discord);
        introOrder.add(web);
        introOrder.add(lang);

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

    /** While the loading screen glides its wordmark into place, this screen leaves its own out. */
    private boolean wordmarkHandedOver() {
        return minecraft.getOverlay() instanceof LoadingOverlay;
    }

    @Override
    protected void drawContent(GuiGraphics g, double mx, double my, float dt) {
        Layout l = Layout.of(pw, ph);
        float shadeW = l.colX + l.colW + 380f * u;
        LvDraw.gradH(g, 0, 0, shadeW, ph, 0xC40A0E2C, 0x000A0E2C);
        LvDraw.gradV(g, 0, ph - 200f * u, pw, ph, 0x000A0E2C, 0x900A0E2C);
        LvDraw.gradV(g, 0, 0, pw, 150f * u, 0x600A0E2C, 0x000A0E2C);
        vignette(g, 0.85f);

        if (!wordmarkHandedOver()) {
            float wa = intro ? LvUi.easeOut(LvUi.clamp(time / 0.6f, 0f, 1f)) : 1f;
            LvDraw.wordmark(g, l.wmX, l.wmY, l.wmW, wa);
        }

        float m = Math.round(Math.max(16f, 28f * u));
        int vpx = LvUi.fs(14);
        String version = L.f("title.version", LullvaneClient.version(), SharedConstants.getCurrentVersion().getName());
        float fa = intro ? LvUi.clamp((time - 0.6f) / 0.6f, 0f, 1f) : 1f;
        LvText.draw(g, LvText.Face.REGULAR, vpx, version, l.colX, ph - m * 0.7f - vpx * 1.5f, LvDraw.alpha(LvUi.TEXT_FAINT, fa));
    }
}
