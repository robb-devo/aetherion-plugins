package com.lullvane.client.ui;

import com.lullvane.client.L;
import com.lullvane.client.LvConfig;
import com.lullvane.client.LvProfile;
import com.lullvane.client.LvShaders;
import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvPanorama;
import com.lullvane.client.render.LvText;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.language.LanguageManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lullvane Settings: graphics profiles, shaders, the most used display options, and the menu and language. Everything
 * applies at once; the Minecraft options stay one click away for the rest.
 */
public class LvSettingsScreen extends LvScreen {
    public enum Tab { PROFILE, SHADER, DISPLAY, MENU }

    private static Tab lastTab = Tab.PROFILE;
    private Tab tab;
    private float panelX;
    private float panelY;
    private float panelW;
    private float panelH;
    private float sideW;
    private float headerH;
    private float footerH;
    @Nullable
    private String notice;
    private float noticeTime;

    public LvSettingsScreen(@Nullable Screen parent) {
        this(parent, lastTab);
    }

    public LvSettingsScreen(@Nullable Screen parent, Tab tab) {
        super(L.c("settings.title"), parent);
        this.tab = tab;
    }

    private void switchTab(Tab t) {
        tab = t;
        lastTab = t;
        scrollTarget = scroll = 0f;
        rebuildWidgets();
    }

    @Override
    protected void build() {
        float margin = Math.round(Math.max(14f, 40f * u));
        panelW = Math.round(Math.min(pw - 2f * margin, 1240f * u));
        panelH = Math.round(Math.min(ph - 2f * margin, 820f * u));
        panelX = Math.round((pw - panelW) / 2f);
        panelY = Math.round((ph - panelH) / 2f);
        headerH = Math.round(Math.max(LvUi.fs(34) * 1.7f + LvUi.fs(16) * 1.5f, 116f * u));
        footerH = Math.round(Math.max(LvUi.fs(20) * 3.2f, 88f * u));
        sideW = Math.round(LvUi.clamp(panelW * 0.24f, 160f, 290f * u));

        float ib = Math.round(Math.max(30f, 44f * u));
        LvIconButton back = add(new LvIconButton(LvAssets.Icon.BACK, L.t("settings.done"), this::onClose));
        back.bounds(panelX + Math.round(28f * u), panelY + Math.round((headerH - ib) / 2f), ib, ib);

        // tabs
        float ty = panelY + headerH + Math.round(14f * u);
        float th = Math.round(Math.max(LvUi.fs(18) * 2.6f, 50f * u));
        String[] names = {L.t("settings.tab.profile"), L.t("settings.tab.shader"), L.t("settings.tab.display"), L.t("settings.tab.menu")};
        for (Tab t : Tab.values()) {
            add(new LvTabButton(names[t.ordinal()], () -> tab == t, () -> switchTab(t)))
                .bounds(panelX + Math.round(16f * u), ty, sideW - Math.round(30f * u), th);
            ty += th + Math.round(6f * u);
        }

        // footer
        float bh = Math.round(Math.max(LvUi.fs(20) * 2.3f, 50f * u));
        float by = panelY + panelH - footerH + Math.round((footerH - bh) / 2f);
        float doneW = Math.round(Math.max(150f, 200f * u));
        LvButton done = add(new LvButton(LvButton.Style.PRIMARY, L.t("settings.done"), this::onClose));
        done.icon(LvAssets.Icon.CHECK).center().font(20).bounds(panelX + panelW - Math.round(28f * u) - doneW, by, doneW, bh);
        String mcLabel = L.t("settings.mcoptions");
        float mcW = Math.round(LvText.width(LvText.Face.BOLD, LvUi.fs(18), mcLabel) + LvUi.fs(18) * 1.2f + 70f * u);
        LvButton mcOptions = add(new LvButton(LvButton.Style.SECONDARY, mcLabel,
            () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));
        mcOptions.icon(LvAssets.Icon.GEAR).font(18).bounds(panelX + sideW + Math.round(20f * u), by, mcW, bh);

        float cx = panelX + sideW + Math.round(32f * u);
        float cw = panelX + panelW - Math.round(36f * u) - cx;
        float top = panelY + headerH + Math.round(14f * u);
        setScrollArea(cx - Math.round(14f * u), top, panelX + panelW - Math.round(10f * u), panelY + panelH - footerH);
        float y = top + Math.round(8f * u);
        switch (tab) {
            case PROFILE -> buildProfile(cx, y, cw);
            case SHADER -> buildShader(cx, y, cw);
            case DISPLAY -> buildDisplay(cx, y, cw);
            case MENU -> buildMenu(cx, y, cw);
        }
    }

    private float label(String text, LvText.Face face, float size, int color, float x, float y, float w) {
        float h = LvLabel.heightFor(text, face, size, w);
        addScrolled(new LvLabel(() -> text, face, size, color).bounds(x, y, w, h));
        return y + h;
    }

    // ------------------------------------------------------------------ tabs

    private void buildProfile(float x, float y, float w) {
        y = label(L.t("profile.note"), LvText.Face.REGULAR, 16, LvUi.TEXT_DIM, x, y, w) + Math.round(20f * u);
        float gap = Math.round(16f * u);
        int cols = w >= 4 * 215f * u + 3 * gap ? 4 : (w >= 2 * 190f * u + gap ? 2 : 1);
        float cardW = Math.round((w - (cols - 1) * gap) / cols);
        List<LvCard> cards = new ArrayList<>();
        float cardH = 0f;
        for (LvProfile p : LvProfile.values()) {
            LvCard c = new LvCard(p.displayName(), p.description(), p.specs(), p::isActive, L.t("profile.active"),
                () -> p == LvProfile.recommended(), L.t("profile.recommended"), () -> applyProfile(p));
            cards.add(c);
            cardH = Math.max(cardH, c.heightFor(cardW));
        }
        cardH = Math.round(cardH);
        for (int i = 0; i < cards.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            addScrolled(cards.get(i).bounds(x + col * (cardW + gap), y + row * (cardH + gap), cardW, cardH));
        }
        int rows = (cards.size() + cols - 1) / cols;
        y += rows * cardH + (rows - 1) * gap + Math.round(18f * u);
        String custom = L.t("profile.custom");
        float ch = LvLabel.heightFor(custom, LvText.Face.REGULAR, 16, w);
        addScrolled(new LvLabel(() -> LvProfile.active() == null ? custom : "", LvText.Face.REGULAR, 16, LvUi.GOLD_HI).bounds(x, y, w, ch));
        y += ch + Math.round(8f * u);
        String rec = L.t("profile.recommended.long") + ": " + LvProfile.recommended().displayName();
        label(rec, LvText.Face.REGULAR, 15, LvUi.TEXT_FAINT, x, y, w);
    }

    private void applyProfile(LvProfile p) {
        p.apply();
        LvShaders.invalidate();
        if (p.shader != null && LvShaders.irisLoaded() && LvShaders.packFile(LvShaders.Pack.AETHERION) != null
            && LvShaders.current() != LvShaders.Pack.AETHERION) {
            showNotice(L.t("shader.failed"));
        }
    }

    private void buildShader(float x, float y, float w) {
        boolean iris = LvShaders.irisLoaded();
        if (!iris) {
            y = label(L.t("shader.noiris"), LvText.Face.REGULAR, 16, LvUi.GOLD_HI, x, y, w) + Math.round(16f * u);
        }
        String alFile = LvShaders.packFile(LvShaders.Pack.AETHERION);
        String complFile = LvShaders.packFile(LvShaders.Pack.COMPLEMENTARY);
        float gap = Math.round(12f * u);

        float h = Math.round(LvChoiceRow.heightFor(L.t("shader.off.desc"), w));
        LvChoiceRow off = new LvChoiceRow(L.t("shader.off.name"), L.t("shader.off.desc"), null,
            () -> LvShaders.current() == LvShaders.Pack.OFF, () -> setPack(LvShaders.Pack.OFF));
        off.active = iris;
        addScrolled(off.bounds(x, y, w, h));
        y += h + gap;

        h = Math.round(LvChoiceRow.heightFor(L.t("shader.al.desc"), w));
        LvChoiceRow al = new LvChoiceRow(L.t("shader.al.name"), L.t("shader.al.desc"), alFile == null ? L.t("shader.missing") : null,
            () -> LvShaders.current() == LvShaders.Pack.AETHERION, () -> setPack(LvShaders.Pack.AETHERION));
        al.active = iris && alFile != null;
        addScrolled(al.bounds(x, y, w, h));
        y += h + gap;

        if (iris && alFile != null && LvShaders.current() == LvShaders.Pack.AETHERION) {
            List<String> names = new ArrayList<>();
            for (LvShaders.AlProfile p : LvShaders.AlProfile.values()) {
                names.add(LvShaders.alProfileName(p));
            }
            float sh = Math.round(LvSegmented.rowHeight(true));
            float inset = Math.round(40f * u);
            addScrolled(new LvSegmented(L.t("shader.alprofile"), names, () -> {
                LvShaders.AlProfile cur = LvShaders.currentAlProfile();
                return cur == null ? -1 : cur.ordinal();
            }, i -> {
                LvShaders.AlProfile p = LvShaders.AlProfile.values()[i];
                if (!LvShaders.apply(LvShaders.Pack.AETHERION, p)) {
                    showNotice(L.t("shader.failed"));
                }
                LvShaders.invalidate();
            }).bounds(x + inset, y, w - inset, sh));
            y += sh + gap * 1.5f;
        }

        h = Math.round(LvChoiceRow.heightFor(L.t("shader.compl.desc"), w));
        LvChoiceRow compl = new LvChoiceRow(L.t("shader.compl.name"), L.t("shader.compl.desc"), complFile == null ? L.t("shader.missing") : null,
            () -> LvShaders.current() == LvShaders.Pack.COMPLEMENTARY, () -> setPack(LvShaders.Pack.COMPLEMENTARY));
        compl.active = iris && complFile != null;
        addScrolled(compl.bounds(x, y, w, h));
        y += h + Math.round(22f * u);

        if (iris) {
            float bh = Math.round(Math.max(LvUi.fs(18) * 2.3f, 48f * u));
            String label = L.t("shader.openmenu");
            float bw = Math.round(LvText.width(LvText.Face.BOLD, LvUi.fs(18), label) + LvUi.fs(18) * 1.2f + 70f * u);
            LvButton menu = new LvButton(LvButton.Style.SECONDARY, label, () -> {
                Screen s = LvShaders.irisScreen(this);
                if (s != null) {
                    minecraft.setScreen(s);
                }
            });
            menu.icon(LvAssets.Icon.SLIDERS).font(18);
            addScrolled(menu.bounds(x, y, bw, bh));
            y += bh + Math.round(14f * u);
            label(L.t("shader.keys"), LvText.Face.REGULAR, 15, LvUi.TEXT_FAINT, x, y, w);
        }
    }

    private void setPack(LvShaders.Pack pack) {
        if (LvShaders.current() == pack) {
            return;
        }
        // no profile is written: Iris keeps the pack's options while shaders are off, so the quality the player had
        // (and their own changes in the shader menu) come back
        if (!LvShaders.apply(pack, null)) {
            showNotice(L.t("shader.failed"));
        }
        LvShaders.invalidate();
        rebuildWidgets();
    }

    private void buildDisplay(float x, float y, float w) {
        Options o = minecraft.options;
        float gap = Math.round(10f * u);
        float colGap = Math.round(36f * u);
        boolean two = w >= 2 * 300f * u + colGap;
        float colW = two ? Math.round((w - colGap) / 2f) : w;
        float sh = Math.round(LvSlider.rowHeight());

        int maxRd = o.renderDistance().values() instanceof OptionInstance.IntRange r ? r.maxInclusive() : 32;
        List<LvWidget> sliders = new ArrayList<>();
        sliders.add(new LvSlider(L.t("display.view"), 2, maxRd, 1, () -> o.renderDistance().get(), v -> o.renderDistance().set(v),
            v -> L.f("display.view.value", v)));
        sliders.add(new LvSlider(L.t("display.fov"), 30, 110, 1, () -> o.fov().get(), v -> o.fov().set(v), String::valueOf));
        sliders.add(new LvSlider(L.t("display.brightness"), 0, 100, 1, () -> (int) Math.round(o.gamma().get() * 100.0),
            v -> o.gamma().set(v / 100.0), v -> v == 0 ? I18n.get("options.gamma.min") : v == 50 ? I18n.get("options.gamma.default")
                : v == 100 ? I18n.get("options.gamma.max") : v + "%"));
        sliders.add(new LvSlider(L.t("display.fps"), 10, 260, 10, () -> o.framerateLimit().get(), v -> o.framerateLimit().set(v),
            v -> v >= 260 ? L.t("display.fps.unlimited") : String.valueOf(v)));
        for (int i = 0; i < sliders.size(); i++) {
            int col = two ? i % 2 : 0;
            int row = two ? i / 2 : i;
            addScrolled(sliders.get(i).bounds(x + col * (colW + colGap), y + row * (sh + gap), colW, sh));
        }
        int sliderRows = two ? (sliders.size() + 1) / 2 : sliders.size();
        y += sliderRows * (sh + gap) + Math.round(10f * u);

        float segH = Math.round(LvSegmented.rowHeight(true));
        LvSegmented graphics = new LvSegmented(L.t("display.graphics"), List.of(L.t("display.graphics.fast"), L.t("display.graphics.fancy")),
            () -> switch (o.graphicsMode().get()) {
                case FAST -> 0;
                case FANCY -> 1;
                default -> -1;
            }, i -> {
                GraphicsStatus v = i == 0 ? GraphicsStatus.FAST : GraphicsStatus.FANCY;
                if (o.graphicsMode().get() != v) {
                    o.graphicsMode().set(v);
                    // what Minecraft's own button does: chunks already built keep the old leaves otherwise
                    minecraft.levelRenderer.allChanged();
                }
            });
        LvSegmented clouds = new LvSegmented(L.t("display.clouds"),
            List.of(L.t("display.clouds.off"), L.t("display.clouds.fast"), L.t("display.clouds.fancy")),
            () -> o.cloudStatus().get().ordinal(), i -> o.cloudStatus().set(CloudStatus.values()[i]));
        if (two) {
            addScrolled(graphics.bounds(x, y, colW, segH));
            addScrolled(clouds.bounds(x + colW + colGap, y, colW, segH));
            y += segH + gap * 2f;
        } else {
            addScrolled(graphics.bounds(x, y, w, segH));
            y += segH + gap * 2f;
            addScrolled(clouds.bounds(x, y, w, segH));
            y += segH + gap * 2f;
        }

        int maxScale = Math.max(1, minecraft.getWindow().calculateScale(0, minecraft.isEnforceUnicode()));
        List<String> scales = new ArrayList<>();
        scales.add(L.t("display.guiscale.auto"));
        int shownMax = Math.min(maxScale, 6);
        for (int i = 1; i <= shownMax; i++) {
            scales.add(String.valueOf(i));
        }
        addScrolled(new LvSegmented(L.t("display.guiscale"), scales, () -> {
            int v = o.guiScale().get();
            return v <= shownMax ? v : -1;
        }, i -> {
            o.guiScale().set(i);
            o.save();
        }).bounds(x, y, two ? colW : w, segH));
        y += segH + gap * 2f;

        float tH = Math.round(LvToggle.heightFor(null, colW));
        LvToggle full = new LvToggle(L.t("display.fullscreen"), null, () -> o.fullscreen().get(), v -> o.fullscreen().set(v));
        LvToggle vsync = new LvToggle(L.t("display.vsync"), null, () -> o.enableVsync().get(), v -> o.enableVsync().set(v));
        if (two) {
            addScrolled(full.bounds(x, y, colW, tH));
            addScrolled(vsync.bounds(x + colW + colGap, y, colW, tH));
        } else {
            addScrolled(full.bounds(x, y, w, tH));
            y += tH + gap;
            addScrolled(vsync.bounds(x, y, w, tH));
        }
    }

    private void buildMenu(float x, float y, float w) {
        Options o = minecraft.options;
        LvConfig c = LvConfig.get();
        float gap = Math.round(12f * u);
        float segH = Math.round(LvSegmented.rowHeight(true));
        float segW = Math.round(Math.min(w, 460f * u));
        addScrolled(new LvSegmented(L.t("menu.language"), List.of("English", "Deutsch"), () -> {
            String code = o.languageCode == null ? "" : o.languageCode.toLowerCase(Locale.ROOT);
            return code.startsWith("de") ? 1 : (code.startsWith("en") ? 0 : -1);
        }, i -> setLanguage(i == 0 ? "en_us" : "de_de")).bounds(x, y, segW, segH));
        String more = L.t("menu.morelangs");
        int mpx = LvUi.fs(16);
        float mw = Math.round(LvText.width(LvText.Face.REGULAR, mpx, more) + 24f * u);
        float mh = Math.round(mpx * 2.2f);
        float segTop = y + segH - Math.round(Math.max(LvUi.fs(16) * 2.3f, 40f * u));
        float sh = Math.round(Math.max(LvUi.fs(16) * 2.3f, 40f * u));
        float mx = segW + Math.round(18f * u) + mw <= w ? x + segW + Math.round(18f * u) : x;
        float my = mx == x ? y + segH + Math.round(6f * u) : segTop + (sh - mh) / 2f;
        LvButton moreBtn = new LvButton(LvButton.Style.GHOST, more,
            () -> minecraft.setScreen(new LanguageSelectScreen(this, o, minecraft.getLanguageManager())));
        moreBtn.icon(LvAssets.Icon.GLOBE).font(16);
        addScrolled(moreBtn.bounds(mx, my, mw + mpx * 1.6f, mh));
        y = Math.max(y + segH, my + mh) + gap * 2.2f;

        String[][] rows = {
            {"menu.title", "menu.title.desc"},
            {"menu.panorama", "menu.panorama.desc"},
            {"menu.loading", "menu.loading.desc"},
            {"menu.tips", null},
        };
        for (String[] row : rows) {
            String desc = row[1] == null ? null : L.t(row[1]);
            float th = Math.round(LvToggle.heightFor(desc, w));
            LvToggle t = switch (row[0]) {
                case "menu.title" -> new LvToggle(L.t(row[0]), desc, () -> c.titleScreen, v -> {
                    c.titleScreen = v;
                    c.save();
                });
                case "menu.panorama" -> new LvToggle(L.t(row[0]), desc, () -> c.hubPanorama, v -> {
                    c.hubPanorama = v;
                    if (!v) {
                        LvPanorama.discard();
                    }
                    c.save();
                });
                case "menu.loading" -> new LvToggle(L.t(row[0]), desc, () -> c.loadingScreen, v -> {
                    c.loadingScreen = v;
                    c.save();
                });
                default -> new LvToggle(L.t(row[0]), desc, () -> c.loadingTips, v -> {
                    c.loadingTips = v;
                    c.save();
                });
            };
            addScrolled(t.bounds(x, y, w, th));
            y += th + gap;
        }
        y += gap;
        float sh2 = Math.round(LvSlider.rowHeight());
        addScrolled(new LvSlider(L.t("menu.spin"), 0, 100, 5, () -> (int) Math.round(o.panoramaSpeed().get() * 100.0),
            v -> o.panoramaSpeed().set(v / 100.0), v -> v + "%").bounds(x, y, segW, sh2));
    }

    private void setLanguage(String code) {
        LanguageManager lm = minecraft.getLanguageManager();
        if (code.equals(lm.getSelected())) {
            return;
        }
        lm.setSelected(code);
        minecraft.options.languageCode = code;
        minecraft.options.save();
        minecraft.reloadResourcePacks();
        rebuildWidgets();
    }

    private void showNotice(String text) {
        notice = text;
        noticeTime = 4f;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void drawBackground(GuiGraphics g, float partial, float dt) {
        drawPanorama(g, partial, 1f);
        renderBlurredBackground(partial);
    }

    @Override
    protected void animate(float dt) {
        if (noticeTime > 0f) {
            noticeTime -= dt;
        }
    }

    @Override
    protected void drawContent(GuiGraphics g, double mx, double my, float dt) {
        LvDraw.rect(g, 0, 0, pw, ph, 0x660A0E2C);
        vignette(g, 0.7f);
        float r = Math.round(22f * u);
        for (int i = 4; i >= 1; i--) {
            float s = i * 4f * u;
            LvDraw.roundRect(g, panelX - s, panelY - s * 0.5f, panelW + 2f * s, panelH + 2f * s, r + s, 0x14000000);
        }
        LvDraw.roundRect(g, panelX, panelY, panelW, panelH, r, 0xE8121842, 0xEC0D1235);
        LvDraw.roundOutline(g, panelX, panelY, panelW, panelH, r, Math.max(1f, u), 0x38FFFFFF);
        LvDraw.rect(g, panelX + r, panelY + 1f, panelX + panelW - r, panelY + 1f + Math.max(1f, u), 0x22FFFFFF);

        // header
        float ib = Math.round(Math.max(30f, 44f * u));
        float tx = panelX + Math.round(28f * u) + ib + Math.round(22f * u);
        int tpx = LvUi.fs(34);
        int spx = LvUi.fs(16);
        float blockH = LvText.capHeight(LvText.Face.DISPLAY, tpx) + spx * 1.55f;
        float capTop = panelY + (headerH - blockH) / 2f;
        LvText.draw(g, LvText.Face.DISPLAY, tpx, L.t("settings.title"), tx,
            capTop - (LvText.ascent(LvText.Face.DISPLAY, tpx) - LvText.capHeight(LvText.Face.DISPLAY, tpx)), LvUi.GOLD_HI);
        float subTop = capTop + LvText.capHeight(LvText.Face.DISPLAY, tpx) + spx * 0.6f;
        LvText.draw(g, LvText.Face.REGULAR, spx, LvText.fit(LvText.Face.REGULAR, spx, L.t("settings.sub"), panelX + panelW - 40f * u - tx), tx,
            subTop - (LvText.ascent(LvText.Face.REGULAR, spx) - LvText.capHeight(LvText.Face.REGULAR, spx)), LvUi.TEXT_DIM);
        // small wordmark top right when there is room
        int wmW = Math.round(170f * u);
        if (panelW > 900f * u) {
            float wmH = wmW * LvAssets.wordmarkAspect();
            LvDraw.wordmark(g, panelX + panelW - 32f * u - wmW, panelY + (headerH - wmH) / 2f, wmW, 0.85f);
        }

        float line = Math.max(1f, u);
        LvDraw.rect(g, panelX + 18f * u, panelY + headerH, panelX + panelW - 18f * u, panelY + headerH + line, 0x22FFFFFF);
        LvDraw.rect(g, panelX + 18f * u, panelY + panelH - footerH, panelX + panelW - 18f * u, panelY + panelH - footerH + line, 0x22FFFFFF);
        LvDraw.rect(g, panelX + sideW, panelY + headerH + 14f * u, panelX + sideW + line, panelY + panelH - footerH - 14f * u, 0x22FFFFFF);
    }

    @Override
    protected void drawOverlay(GuiGraphics g, double mx, double my, float dt) {
        if (notice == null || noticeTime <= 0f) {
            return;
        }
        float a = LvUi.clamp(Math.min(noticeTime, 4f - noticeTime) * 4f, 0f, 1f);
        int px = LvUi.fs(16);
        float tw = LvText.width(LvText.Face.BOLD, px, notice);
        float bw = tw + 40f * u;
        float bh = px * 2.4f;
        float bx = panelX + (panelW - bw) / 2f;
        float by = panelY + panelH - footerH - bh - 16f * u;
        LvDraw.roundRect(g, bx, by, bw, bh, bh / 2f, LvDraw.alpha(0xF0201A50, a));
        LvDraw.roundOutline(g, bx, by, bw, bh, bh / 2f, Math.max(1f, u), LvDraw.alpha(0xC0FFDC85, a));
        float capTop = by + (bh - LvText.capHeight(LvText.Face.BOLD, px)) / 2f;
        LvText.drawCentered(g, LvText.Face.BOLD, px, notice, bx + bw / 2f,
            capTop - (LvText.ascent(LvText.Face.BOLD, px) - LvText.capHeight(LvText.Face.BOLD, px)), LvDraw.alpha(LvUi.TEXT, a));
    }

    // ------------------------------------------------------------------ closing

    @Override
    public void removed() {
        minecraft.options.save();
        LvConfig.get().save();
    }

    @Override
    public void onClose() {
        // LvScreens.swap turns a Lullvane menu back into Minecraft's when the menu was switched off, on every way back
        minecraft.setScreen(parent);
    }
}
