package com.lullvane.client.ui;

import com.lullvane.client.L;
import com.lullvane.client.LvConfig;
import com.lullvane.client.LvProfile;
import com.lullvane.client.render.LvAssets;
import com.lullvane.client.render.LvDraw;
import com.lullvane.client.render.LvText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.resources.language.LanguageManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shown once, on the first start with the mod: language and graphics profile, both preselected (the system language,
 * the profile recommended for the graphics card), then "Let's go".
 */
public class LvWelcomeScreen extends LvScreen {
    private final boolean fading;
    private String language;
    private final String languageAtStart;
    /** "More languages" is open (this screen comes back when it closes). */
    private boolean inLanguageList;
    /** "More languages" was left with Esc. */
    private boolean languageListCancelled;
    private LvProfile profile;
    private float panelX;
    private float panelY;
    private float panelW;
    private float panelH;

    public LvWelcomeScreen(boolean fading) {
        super(L.c("welcome.title"), null);
        this.fading = fading;
        String cur = Minecraft.getInstance().options.languageCode;
        this.languageAtStart = cur == null ? "en_us" : cur;
        String sys = Locale.getDefault().getLanguage();
        boolean freshEnglish = "en_us".equals(languageAtStart);
        this.language = freshEnglish && "de".equals(sys) ? "de_de" : languageAtStart;
        this.profile = LvProfile.recommended();
        L.force(this.language);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Our own texts switch at once; Minecraft's follow with the resource reload when the screen is finished. */
    private void setLanguageNow(String code) {
        language = code;
        L.force(code);
    }

    @Override
    protected void build() {
        float margin = Math.round(Math.max(14f, 40f * u));
        panelW = Math.round(Math.min(pw - 2f * margin, 1120f * u));
        float pad = Math.round(40f * u);
        float x = 0f;
        float w = panelW - 2f * pad;
        float gap = Math.round(16f * u);

        // measure first, then centre the panel vertically
        int tpx = LvUi.fs(38);
        float y = pad + LvText.lineHeight(LvText.Face.DISPLAY, tpx) * 1.05f;
        y += LvLabel.heightFor(L.t("welcome.sub"), LvText.Face.REGULAR, 17, w) + Math.round(28f * u);
        float langLabelY = y;
        float segH = Math.round(LvSegmented.rowHeight(true));
        float segW = Math.round(Math.min(w, 440f * u));
        float langY = y;
        y += segH + Math.round(30f * u);
        float profLabelY = y;
        y += LvUi.fs(18) * 1.6f + Math.round(8f * u);
        int cols = w >= 4 * 200f * u + 3 * gap ? 4 : (w >= 2 * 180f * u + gap ? 2 : 1);
        float cardW = Math.round((w - (cols - 1) * gap) / cols);
        List<LvCard> cards = new ArrayList<>();
        float cardH = 0f;
        for (LvProfile p : LvProfile.values()) {
            LvCard c = new LvCard(p.displayName(), p.description(), p.specs(), () -> profile == p, null,
                () -> p == LvProfile.recommended(), L.t("profile.recommended"), () -> profile = p);
            cards.add(c);
            cardH = Math.max(cardH, c.heightFor(cardW));
        }
        cardH = Math.round(cardH);
        float cardsY = y;
        int rows = (cards.size() + cols - 1) / cols;
        y += rows * cardH + (rows - 1) * gap + Math.round(30f * u);
        float goH = Math.round(Math.max(LvUi.fs(22) * 2.6f, 60f * u));
        float goY = y;
        y += goH + pad;
        panelH = Math.round(Math.min(y, ph - 2f * margin));
        panelX = Math.round((pw - panelW) / 2f);
        panelY = Math.round(Math.max(margin, (ph - y) / 2f));
        float ox = panelX + pad;
        float oy = panelY;

        addScrolled(new LvSegmented(L.t("welcome.language"), List.of("English", "Deutsch"),
            () -> language.toLowerCase(Locale.ROOT).startsWith("de") ? 1 : (language.toLowerCase(Locale.ROOT).startsWith("en") ? 0 : -1),
            i -> {
                setLanguageNow(i == 0 ? "en_us" : "de_de");
                rebuildWidgets();
            }).bounds(ox + x, oy + langY, segW, segH));
        String more = L.t("menu.morelangs");
        int mpx = LvUi.fs(16);
        float mw = Math.round(LvText.width(LvText.Face.REGULAR, mpx, more) + mpx * 1.6f + 30f * u);
        float mh = Math.round(mpx * 2.2f);
        float sh = Math.round(Math.max(LvUi.fs(16) * 2.3f, 40f * u));
        if (segW + Math.round(18f * u) + mw <= w) {
            LvButton moreBtn = new LvButton(LvButton.Style.GHOST, more, this::moreLanguages);
            moreBtn.icon(LvAssets.Icon.GLOBE).font(16);
            addScrolled(moreBtn.bounds(ox + segW + Math.round(18f * u), oy + langY + segH - sh + (sh - mh) / 2f, mw, mh));
        }

        for (int i = 0; i < cards.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            addScrolled(cards.get(i).bounds(ox + col * (cardW + gap), oy + cardsY + row * (cardH + gap), cardW, cardH));
        }

        float goW = Math.round(Math.max(220f, 300f * u));
        LvButton go = new LvButton(LvButton.Style.PRIMARY, L.t("welcome.go"), this::finish);
        go.icon(LvAssets.Icon.PLAY).center().font(22);
        addScrolled(go.bounds(panelX + (panelW - goW) / 2f, oy + goY, goW, goH));

        setScrollArea(panelX, panelY, panelX + panelW, panelY + panelH);
        this.profLabelY = oy + profLabelY;
        this.titleY = oy + pad;
    }

    private float profLabelY;
    private float titleY;

    private void moreLanguages() {
        L.force(null);
        inLanguageList = true;
        languageListCancelled = false;
        minecraft.setScreen(new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager()) {
            @Override
            public void onClose() {
                // Esc: nothing was picked, so the welcome screen keeps its choice. Done, Enter and a double-click go
                // through the list's own onDone(), which never calls onClose().
                languageListCancelled = true;
                super.onClose();
            }
        });
    }

    /** Picks a profile and finishes, as a click on its card and on "Let's go" would (the CI walk-through). */
    public void finishWith(LvProfile picked) {
        profile = picked;
        finish();
    }

    private void finish() {
        L.force(null);
        LvConfig c = LvConfig.get();
        c.setupDone = true;
        c.save();
        profile.apply();
        LanguageManager lm = minecraft.getLanguageManager();
        boolean reload = !language.equals(lm.getSelected());
        if (reload) {
            lm.setSelected(language);
            minecraft.options.languageCode = language;
        }
        minecraft.options.save();
        minecraft.setScreen(c.titleScreen ? new LvTitleScreen(false) : new TitleScreen());
        if (reload) {
            minecraft.reloadResourcePacks();
        }
    }

    @Override
    public void added() {
        super.added();
        if (inLanguageList) {
            // back from "More languages" with Done: the language picked there (the list applies it itself) is the
            // player's choice, also when it is the one Minecraft started with
            inLanguageList = false;
            String cur = Minecraft.getInstance().options.languageCode;
            if (cur != null && !languageListCancelled) {
                language = cur;
            }
            languageListCancelled = false;
        }
        L.force(language);
    }

    @Override
    protected void drawBackground(GuiGraphics g, float partial, float dt) {
        drawPanorama(g, partial, 1f);
        renderBlurredBackground(partial);
    }

    @Override
    protected void animate(float dt) {
        if (!fading) {
            return;
        }
        float t = LvUi.easeOut(LvUi.clamp((time - 0.2f) / 0.6f, 0f, 1f));
        for (LvWidget w : widgets) {
            w.alpha = t;
        }
    }

    @Override
    protected void drawContent(GuiGraphics g, double mx, double my, float dt) {
        float fade = fading ? LvUi.easeOut(LvUi.clamp((time - 0.1f) / 0.6f, 0f, 1f)) : 1f;
        LvDraw.rect(g, 0, 0, pw, ph, LvDraw.alpha(0x660A0E2C, fade));
        vignette(g, 0.7f * fade);
        float r = Math.round(22f * u);
        for (int i = 4; i >= 1; i--) {
            float s = i * 4f * u;
            LvDraw.roundRect(g, panelX - s, panelY - s * 0.5f, panelW + 2f * s, panelH + 2f * s, r + s, LvDraw.alpha(0x14000000, fade));
        }
        LvDraw.roundRect(g, panelX, panelY, panelW, panelH, r, LvDraw.alpha(0xE8121842, fade), LvDraw.alpha(0xEC0D1235, fade));
        LvDraw.roundOutline(g, panelX, panelY, panelW, panelH, r, Math.max(1f, u), LvDraw.alpha(0x38FFFFFF, fade));

        float pad = Math.round(40f * u);
        float x = panelX + pad;
        float w = panelW - 2f * pad;
        float dy = -scroll;
        scissor(g, panelX, panelY, panelX + panelW, panelY + panelH);
        int tpx = LvUi.fs(38);
        LvText.draw(g, LvText.Face.DISPLAY, tpx, LvText.fit(LvText.Face.DISPLAY, tpx, L.t("welcome.title"), w), x, titleY + dy,
            LvDraw.alpha(LvUi.GOLD_HI, fade));
        float sy = titleY + dy + LvText.lineHeight(LvText.Face.DISPLAY, tpx) * 1.05f;
        int spx = LvUi.fs(17);
        for (String line : LvText.wrap(LvText.Face.REGULAR, spx, L.t("welcome.sub"), w)) {
            LvText.draw(g, LvText.Face.REGULAR, spx, line, x, sy, LvDraw.alpha(LvUi.TEXT_DIM, fade));
            sy += LvText.lineHeight(LvText.Face.REGULAR, spx) * 0.96f;
        }
        int lpx = LvUi.fs(18);
        LvText.draw(g, LvText.Face.BOLD, lpx, L.t("welcome.profile"), x, profLabelY + dy, LvDraw.alpha(LvUi.TEXT, fade));
        String rec = L.t("profile.recommended.long") + ": " + LvProfile.recommended().displayName();
        int rpx = LvUi.fs(15);
        float lw = LvText.width(LvText.Face.BOLD, lpx, L.t("welcome.profile"));
        LvText.draw(g, LvText.Face.REGULAR, rpx, LvText.fit(LvText.Face.REGULAR, rpx, rec, w - lw - 20f * u), x + lw + 16f * u,
            profLabelY + dy + (lpx - rpx) * 0.75f, LvDraw.alpha(LvUi.TEXT_FAINT, fade));
        noScissor(g);
    }
}
