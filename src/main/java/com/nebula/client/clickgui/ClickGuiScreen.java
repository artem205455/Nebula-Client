package com.nebula.client.clickgui;

import com.nebula.client.core.Brand;
import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.core.Keybinds;
import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.BrandMark;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Glyphs;
import com.nebula.client.rendering.Render2D;
import com.nebula.client.ui.NebulaButton;
import com.nebula.client.ui.NebulaMenuScreen;
import com.nebula.client.ui.ProfilesScreen;
import com.nebula.client.ui.SettingsList;
import com.nebula.client.ui.SettingsScreen;
import com.nebula.client.ui.TextField;
import com.nebula.client.ui.UiScreen;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.renderer.GlStateManager;

/**
 * The module menu: one panel, centred over the game.
 *
 * <p>The panel is the installer's window at the size the game's pixel grid
 * allows: the mark and the wordmark top left, three tabs beside them, a search
 * field at the right, a rail of categories, and a grid of module cards. The game
 * keeps running behind the panel, dimmed by a scrim, because this is an overlay
 * on a match rather than a menu that replaces it.</p>
 *
 * <p>A card's switch toggles its module; its gear opens that module's real
 * settings in place of the grid; the key row in those settings binds a key.
 * Drawing and clicking read the same laid-out lists, so a click can never land
 * somewhere the eye did not see.</p>
 */
public final class ClickGuiScreen extends UiScreen {

    private static final int DESIGN_WIDTH = 1450;
    private static final int DESIGN_HEIGHT = 715;

    private int HEADER;
    private int FOOTER;
    private int PAD;
    private int RAIL_WIDTH;
    private int NAV_ROW;
    private int CARD_GAP;
    private int CARD_HEIGHT;
    private int RADIUS;
    private float uiScale = 1.0F;
    private float fontScale = 1.5F;

    private static final String[] TABS = {"MODULES", "SETTINGS", "VISUALS", "PROFILES"};
    private static final String[] TAB_ICONS = {"modules", "gear", "visual", "bookmark"};
    private static final Category[] CATEGORIES = Category.values();

    private final TextField search = new TextField().placeholder("Search modules...");
    private final List<Card> cards = new ArrayList<Card>();
    private final List<Nav> rail = new ArrayList<Nav>();
    private final List<Row> settingRows = new ArrayList<Row>();
    private final int[] tabX = new int[TABS.length];
    private final int[] tabWidth = new int[TABS.length];

    // Layout objects are reused until an actual input or geometry change.
    private int railLayoutY = Integer.MIN_VALUE;
    private int railLayoutRow = -1;
    private Module settingsLayoutModule;
    private int settingsLayoutY = Integer.MIN_VALUE;
    private int settingsLayoutCount = -1;
    private int settingsLayoutRowHeight = -1;
    private boolean settingsLayoutShowsKey;
    private List<Module> cardLayoutModules;
    private int cardLayoutX = Integer.MIN_VALUE;
    private int cardLayoutY = Integer.MIN_VALUE;
    private int cardLayoutWidth = -1;
    private int cardLayoutHeight = -1;
    private int cardLayoutColumns = -1;
    private int cardLayoutRows = -1;
    private int cardLayoutPage = -1;
    private float cardLayoutFontScale = -1.0F;
    private float cardLayoutUiScale = -1.0F;
    private float railLayoutUiScale = -1.0F;

    /**
     * The filtered module list. It is rebuilt only when search or category
     * changes, not once per render consumer.
     */
    private List<Module> visible;

    /**
     * The two description lines of each card, wrapped once per width.
     *
     * <p>A card's description used to be one line cut at the switch, which left
     * "X, Y an…" where a sentence belongs. The wrap costs a width for every
     * prefix it tries, so it is kept by module and card width instead of being
     * recomputed for every card in every frame.</p>
     */
    private final Map<String, String[]> wrapped = new HashMap<String, String[]>();

    private Category selected;
    private Module settingsFor;
    private Module captureKeyFor;
    private boolean searchActive;
    private boolean tabsIconsOnly;
    private boolean closing;
    private float openProgress;
    private int activeTab;
    private int page;
    private float settingsScroll;
    private float settingsProgress;
    private boolean settingsClosing;

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int tabY;
    private int searchX;
    private int searchY;
    private int searchW;

    /** The text setting being typed into, and the field it is typed in. */
    private Setting.Text editingText;
    private final TextField textEditor = new TextField();

    private Setting draggedSlider;
    private int draggedSliderX;
    private int draggedSliderWidth;
    private float draggedSliderScale = 1.0F;
    private int settingRowHeight = SettingsList.ROW_HEIGHT;

    public ClickGuiScreen() {
        super(null);
    }

    @Override
    protected void build(List<NebulaButton> buttons) {
        // The panel is its own layout: it has no buttons below it, because the
        // tabs and the cards are drawn and clicked from the same lists.
    }

    /* ------------------------------------------------------------------ */
    // Layout
    /* ------------------------------------------------------------------ */

    private void measure() {
        // One uniform reference transform. The panel keeps the reference's
        // 1450:715 aspect ratio; independent X/Y factors stretched cards,
        // fonts and controls differently in the game's 16:9 GUI viewport.
        float maxPanelWidth = Math.max(1.0F, width * 0.88F);
        float maxPanelHeight = Math.max(1.0F, height * 0.87F);
        uiScale = Math.max(0.01F, Math.min(maxPanelWidth / DESIGN_WIDTH,
                maxPanelHeight / DESIGN_HEIGHT));
        panelW = Math.max(1, Math.round(DESIGN_WIDTH * uiScale));
        panelH = Math.max(1, Math.round(DESIGN_HEIGHT * uiScale));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        // Keep the type proportional to the actual GUI-space viewport. A fixed
        // 1.05x minimum made the labels overpower cards at high GUI Scale.
        // All geometry is authored in reference-screen pixels and then mapped
        // into ScaledResolution coordinates. The font atlas is also measured in
        // GUI units, so it must follow that same transform instead of keeping a
        // 1x minimum. That old floor was the source of oversized, overlapping
        // labels when Minecraft GUI Scale was 2 or higher.
        fontScale = Math.max(0.25F, Math.min(1.18F, uiScale * 1.08F));

        HEADER = Math.round(100.0F * uiScale);
        FOOTER = Math.round(68.0F * uiScale);
        PAD = Math.max(2, Math.round(18.0F * uiScale));
        RAIL_WIDTH = Math.max(1, Math.min(Math.round(280.0F * uiScale), Math.round(panelW * 0.28F)));
        NAV_ROW = Math.max(8, Math.round(46.0F * uiScale));
        CARD_GAP = Math.max(2, Math.round(14.0F * uiScale));
        CARD_HEIGHT = Math.max(20, Math.round(116.0F * uiScale));
        RADIUS = Math.max(1, Math.round(9.0F * uiScale));
        settingRowHeight = Math.round(SettingsList.ROW_HEIGHT * fontScale);

        tabY = panelY + (HEADER / 2) - Math.round(8.0F * uiScale);

        int closeSize = Math.max(12, Math.round(34.0F * uiScale));
        int closeX = panelX + panelW - PAD - closeSize;
        int searchGap = Math.max(8, Math.round(14.0F * uiScale));
        searchW = Math.min(Math.round(280.0F * uiScale),
                Math.max(Math.round(104.0F * uiScale), panelW / 4));
        searchW = Math.min(searchW, Math.max(1, panelW / 3));
        searchX = closeX - searchGap - searchW;
        searchY = panelY + (HEADER / 2) - Math.round(18.0F * uiScale);

        // Header layout is measured from its real content bounds. The old
        // fixed 205-design-pixel tab offset and undersized tab widths let the
        // labels run into the next tab and the search field at common GUI sizes.
        int logoSize = Math.max(6, Math.round(52.0F * uiScale));
        int brandX = panelX + PAD + logoSize + Math.round(16.0F * uiScale);
        int brandRight = brandX + Math.max(Fonts.widthScaled("Nebula", fontScale),
                Fonts.widthScaled("CLIENT", fontScale * 0.78F));
        int tabStart = brandRight + Math.max(12, Math.round(20.0F * uiScale));
        int tabEnd = searchX - Math.max(8, Math.round(12.0F * uiScale));
        int available = Math.max(0, tabEnd - tabStart);
        int gap = Math.max(4, Math.round(7.0F * uiScale));
        int total = 0;
        for (int i = 0; i < TABS.length; i++) {
            tabWidth[i] = Fonts.widthScaled(TABS[i], fontScale) + Math.round(48.0F * uiScale);
            total += tabWidth[i];
        }
        total += gap * (TABS.length - 1);
        tabsIconsOnly = false;
        if (total > available) {
            // Keep the tab labels whenever possible; first reclaim search space.
            int compactSearch = Math.max(Math.round(84.0F * uiScale), panelW / 8);
            if (searchW > compactSearch) {
                searchW = compactSearch;
                searchX = closeX - searchGap - searchW;
                tabEnd = searchX - Math.max(8, Math.round(12.0F * uiScale));
                available = Math.max(0, tabEnd - tabStart);
            }
        }
        if (total > available) {
            tabsIconsOnly = true;
            int iconTabWidth = Math.max(14, Math.round(38.0F * uiScale));
            total = iconTabWidth * TABS.length + gap * (TABS.length - 1);
            if (total > available) {
                gap = 2;
                iconTabWidth = Math.max(11, available / TABS.length - gap);
            }
            for (int i = 0; i < TABS.length; i++) {
                tabWidth[i] = iconTabWidth;
            }
        }
        int x = tabStart;
        for (int i = 0; i < TABS.length; i++) {
            tabX[i] = x;
            x += tabWidth[i] + gap;
        }
    }

    private int contentX() {
        return panelX + PAD + RAIL_WIDTH + PAD;
    }

    private int contentY() {
        return panelY + HEADER + Math.round(14.0F * uiScale);
    }

    private int contentW() {
        return Math.max(1, panelW - RAIL_WIDTH - (PAD * 3));
    }

    private int contentH() {
        return Math.max(1, panelH - HEADER - FOOTER - Math.round(24.0F * uiScale));
    }

    private List<Module> matching() {
        if (visible != null) {
            return visible;
        }
        List<Module> out = new ArrayList<Module>();
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        for (Module module : Client.get().modules().all()) {
            if (selected != null && module.getCategory() != selected) {
                continue;
            }
            if (!query.isEmpty()) {
                String name = module.getName().toLowerCase(Locale.ROOT);
                String about = module.getDescription().toLowerCase(Locale.ROOT);
                if (!name.contains(query) && !about.contains(query)) {
                    continue;
                }
            }
            out.add(module);
        }
        visible = out;
        return visible;
    }

    private int columns() {
        // A three-column layout is still usable at the game's normal GUI Scale
        // on 1080p: the scaled viewport is about 640px wide, not 1920px. Keep
        // each card above a practical minimum, then collapse to two or one.
        if (contentW() >= Math.max(360, Math.round(850.0F * uiScale))) {
            return 3;
        }
        return contentW() >= 240 ? 2 : 1;
    }

    private int rows() {
        return Math.max(1, Math.min(4, (contentH() + CARD_GAP) / (CARD_HEIGHT + CARD_GAP)));
    }

    private int perPage() {
        return columns() * rows();
    }

    private int pageCount() {
        int total = matching().size();
        int per = perPage();
        return per <= 0 ? 1 : Math.max(1, (total + per - 1) / per);
    }

    private void layoutCards() {
        List<Module> matching = matching();
        int currentX = contentX();
        int currentY = contentY();
        int currentWidth = contentW();
        int currentHeight = contentH();
        int currentColumns = columns();
        int currentRows = rows();
        page = Math.max(0, Math.min(pageCount() - 1, page));

        if (cardLayoutModules == matching && cardLayoutX == currentX
                && cardLayoutY == currentY && cardLayoutWidth == currentWidth
                && cardLayoutHeight == currentHeight && cardLayoutColumns == currentColumns
                && cardLayoutRows == currentRows && cardLayoutPage == page
                && Math.abs(cardLayoutFontScale - fontScale) < 0.001F
                && Math.abs(cardLayoutUiScale - uiScale) < 0.001F) {
            return;
        }

        cards.clear();
        int per = currentColumns * currentRows;
        int start = page * per;
        int cardW = (currentWidth - ((currentColumns - 1) * CARD_GAP)) / currentColumns;
        int textFloor = Math.round(18.0F * fontScale);
        int reach = Math.max(textFloor, cardW - Math.round(172.0F * uiScale));
        for (int index = start; index < matching.size() && index < start + per; index++) {
            int slot = index - start;
            int column = slot % currentColumns;
            int row = slot / currentColumns;
            int x = currentX + (column * (cardW + CARD_GAP));
            int y = currentY + (row * (CARD_HEIGHT + CARD_GAP));
            String title = Fonts.truncateScaled(matching.get(index).getName(), reach, fontScale);
            cards.add(new Card(matching.get(index), title, describe(matching.get(index), reach),
                    x, y, cardW, CARD_HEIGHT, uiScale));
        }
        cardLayoutModules = matching;
        cardLayoutX = currentX;
        cardLayoutY = currentY;
        cardLayoutWidth = currentWidth;
        cardLayoutHeight = currentHeight;
        cardLayoutColumns = currentColumns;
        cardLayoutRows = currentRows;
        cardLayoutPage = page;
        cardLayoutFontScale = fontScale;
        cardLayoutUiScale = uiScale;
    }

    /** Two lines of a description, wrapped to the scaled face and card width. */
    private String[] describe(Module module, int width) {
        String key = module.getId() + '\u0000' + width + '\u0000' + fontScale;
        String[] cached = wrapped.get(key);
        if (cached != null) {
            return cached;
        }
        String[] lines = wrap(module.getDescription(), width, fontScale);
        if (wrapped.size() >= 128) {
            wrapped.clear();
        }
        wrapped.put(key, lines);
        return lines;
    }

    private static String[] wrap(String text, int width, float fontScale) {
        String[] lines = new String[]{"", ""};
        String rest = text == null ? "" : text.trim();
        for (int line = 0; line < lines.length; line++) {
            if (rest.isEmpty()) {
                break;
            }
            if (Fonts.widthScaled(rest, fontScale) <= width) {
                lines[line] = rest;
                rest = "";
                break;
            }
            int cut = rest.length();
            while (cut > 0 && Fonts.widthScaled(rest.substring(0, cut), fontScale) > width) {
                cut--;
            }
            int space = cut > 0 ? rest.lastIndexOf(' ', cut) : -1;
            if (space > 0) {
                cut = space;
            }
            if (cut <= 0) {
                break;
            }
            lines[line] = rest.substring(0, cut).trim();
            rest = rest.substring(cut).trim();
        }
        if (!rest.isEmpty()) {
            lines[1] = Fonts.truncateScaled((lines[1] + " " + rest).trim(), width, fontScale);
        }
        return lines;
    }

    private void layoutRail() {
        int y = contentY();
        if (railLayoutY == y && railLayoutRow == NAV_ROW && rail.size() == CATEGORIES.length + 1
                && Math.abs(railLayoutUiScale - uiScale) < 0.001F) {
            return;
        }
        rail.clear();
        rail.add(new Nav(null, y));
        y += NAV_ROW + Math.max(1, Math.round(4.0F * uiScale));
        for (Category category : CATEGORIES) {
            rail.add(new Nav(category, y));
            y += NAV_ROW;
        }
        railLayoutY = contentY();
        railLayoutRow = NAV_ROW;
        railLayoutUiScale = uiScale;
    }

    private void layoutSettings() {
        if (settingsFor == null) {
            if (!settingRows.isEmpty()) {
                settingRows.clear();
            }
            settingsLayoutModule = null;
            settingsLayoutY = Integer.MIN_VALUE;
            settingsLayoutCount = -1;
            settingsLayoutRowHeight = -1;
            settingsLayoutShowsKey = false;
            return;
        }
        int y = contentY() + settingsInset();
        List<Setting> settings = settingsFor.getSettings();
        boolean showsKey = settingsFor.showsKeyInSettings();
        if (settingsLayoutModule == settingsFor && settingsLayoutY == y
                && settingsLayoutCount == settings.size()
                && settingsLayoutRowHeight == settingRowHeight
                && settingsLayoutShowsKey == showsKey) {
            return;
        }
        settingRows.clear();
        for (int i = 0; i < settings.size(); i++) {
            settingRows.add(new Row(settings.get(i), y));
            y += settingRowHeight;
        }
        // The key row is not a universal setting. A module that acts on a key
        // — the held zoom — always shows it; any other module shows it only
        // once a key is actually bound to it, so a bind can be rebound but a
        // module that never needed one never carried an empty Key row.
        if (showsKey) {
            settingRows.add(new Row(settingsFor.keyRow(), y + Math.max(1, Math.round(4.0F * uiScale))));
        }
        settingsLayoutModule = settingsFor;
        settingsLayoutY = contentY() + settingsInset();
        settingsLayoutCount = settings.size();
        settingsLayoutRowHeight = settingRowHeight;
        settingsLayoutShowsKey = showsKey;
    }

    /* ------------------------------------------------------------------ */
    // Drawing
    /* ------------------------------------------------------------------ */

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = Animations.screenDelta();
        openProgress = Animations.approach(openProgress, closing ? 0.0F : 1.0F, 5.8F, dt);
        if (closing && openProgress <= 0.01F) {
            minecraft().displayGuiScreen(null);
            return;
        }

        measure();
        layoutRail();
        if (settingsFor == null) {
            layoutCards();
        } else {
            layoutSettings();
        }
        settingsProgress = Animations.approach(settingsProgress,
                settingsFor == null || settingsClosing ? 0.0F : 1.0F, 9.0F, dt);
        if (settingsClosing && settingsProgress <= 0.01F) {
            settingsFor = null;
            settingsClosing = false;
            visible = null;
            layoutCards();
        }

        // The GUI combines vanilla Gui.drawRect calls, custom textured glyphs,
        // the AWT font atlas and a vector logo. Restore the fixed-function state
        // once around the whole frame so none of those primitives can leak
        // blending, texture, depth, scissor or current-colour changes into HUD
        // and vanilla overlay rendering.
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_SCISSOR_BIT
                | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_LINE_BIT);
        try {
            Render2D.rect(0, 0, width, height,
                    Colors.alpha(Colors.BG, Math.round(0xC8 * openProgress)));
            Render2D.panel(panelX, panelY, panelW, panelH, RADIUS,
                    Colors.alpha(Colors.PANEL, Math.round(0xFA * openProgress)),
                    Colors.alpha(Colors.LINE, Math.round(0xFF * openProgress)));

            drawHeader(mouseX, mouseY);
            drawRail(mouseX, mouseY);
            if (settingsFor != null) {
                drawSettings(mouseX, mouseY, dt);
            } else {
                drawCards(mouseX, mouseY, dt);
            }
            drawScrollbar();
            drawFooter();

            if (captureKeyFor != null) {
                Render2D.rounded(panelX + PAD, panelY + HEADER, panelW - PAD * 2,
                        panelH - HEADER, RADIUS, Colors.alpha(Colors.BG, 0xE8));
                Fonts.centeredScaled("PRESS A KEY FOR " + Fonts.uppercase(captureKeyFor.getName()),
                        panelX + (panelW / 2), panelY + (panelH / 2) - 12,
                        Colors.TEXT, false, fontScale);
                Fonts.centeredScaled("Esc clears it", panelX + (panelW / 2),
                        panelY + (panelH / 2) + 12, Colors.DIM, false, fontScale);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void drawHeader(int mouseX, int mouseY) {
        int logoSize = Math.max(14, Math.round(52.0F * uiScale));
        BrandMark.draw(panelX + PAD, panelY + (HEADER - logoSize) / 2, logoSize);
        int brandX = panelX + PAD + logoSize + Math.round(16.0F * uiScale);
        Fonts.textScaled("Nebula", brandX, panelY + (HEADER / 2) - Math.round(15.0F * uiScale),
                Colors.TEXT, false, fontScale);
        Fonts.textScaled("CLIENT", brandX, panelY + (HEADER / 2) + Math.round(7.0F * uiScale),
                Colors.accentSoft(), false, fontScale * 0.78F);
        // The one accent underline under the wordmark, the installer's lockup.
        Render2D.rect(brandX, panelY + (HEADER / 2) + Math.round(26.0F * uiScale),
                Fonts.widthScaled("Nebula", fontScale), Math.max(1, Math.round(2.0F * uiScale)),
                Colors.accent());

        for (int i = 0; i < TABS.length; i++) {
            int x = tabX[i];
            boolean over = mouseX >= x && mouseX <= x + tabWidth[i]
                    && mouseY >= tabTop() && mouseY <= tabTop() + tabHeight();
            boolean active = activeTab == i;
            int tabHeightPx = tabHeight();
            int radius = Math.max(1, Math.round(9 * uiScale));
            if (active) {
                Render2D.rounded(x, tabTop(), tabWidth[i], tabHeightPx, radius,
                        Colors.alpha(Colors.accent(), 0xE8));
                Render2D.glow(x + Math.round(2.0F * uiScale),
                        tabTop() + tabHeightPx + Math.max(1, Math.round(3.0F * uiScale)),
                        Math.max(1, tabWidth[i] - Math.round(4.0F * uiScale)),
                        Math.max(1, Math.round(2.0F * uiScale)), Colors.GLOW);
            } else if (over) {
                Render2D.rounded(x, tabTop(), tabWidth[i], tabHeightPx, radius,
                        Colors.SURFACE_HOVER);
            }
            int colour = active ? 0xFFFFFFFF : (over ? Colors.accentSoft() : Colors.DIM);
            int iconSize = Math.max(7, Math.round(16.0F * uiScale));
            int iconY = tabTop() + Math.max(0, (tabHeightPx - iconSize) / 2);
            if (tabsIconsOnly) {
                int iconX = x + (tabWidth[i] - iconSize) / 2;
                Glyphs.draw(TAB_ICONS[i], iconX, iconY, iconSize, colour);
            } else {
                Glyphs.draw(TAB_ICONS[i], x + Math.round(10.0F * uiScale), iconY, iconSize, colour);
                Fonts.textScaled(TABS[i], x + Math.round(34.0F * uiScale),
                        tabTop() + Math.round(11.0F * uiScale), colour, false, fontScale);
            }
        }

        int closeSizePx = closeSize();
        int closeXPx = closeX();
        int closeYPx = closeY();
        boolean closeOver = mouseX >= closeXPx && mouseX <= closeXPx + closeSizePx
                && mouseY >= closeYPx && mouseY <= closeYPx + closeSizePx;
        Render2D.rounded(closeXPx, closeYPx, closeSizePx, closeSizePx,
                Math.max(1, Math.round(7.0F * uiScale)),
                closeOver ? Colors.SURFACE_HOVER : Colors.SURFACE);
        int cross = closeOver ? Colors.accentSoft() : Colors.DIM;
        int cx = closeXPx + (closeSizePx / 2);
        int cy = closeYPx + (closeSizePx / 2);
        int crossRadius = Math.max(2, Math.round(4.0F * uiScale));
        int crossPixel = Math.max(1, Math.round(2.0F * uiScale));
        for (int i = -crossRadius; i <= crossRadius; i++) {
            Render2D.rect(cx + i, cy + i, crossPixel, crossPixel, cross);
            Render2D.rect(cx + i, cy - i, crossPixel, crossPixel, cross);
        }

        GlStateManager.pushMatrix();
        GlStateManager.translate((float) searchX, (float) searchY, 0.0F);
        GlStateManager.scale(fontScale, fontScale, 1.0F);
        int searchLogicalWidth = Math.max(1, Math.round(searchW / fontScale));
        int searchLogicalHeight = Math.max(8, Math.round(searchHeight() / fontScale));
        int clearReserve = search.isEmpty() ? 0 : Math.round(22.0F * uiScale / fontScale);
        search.draw(0, 0, searchLogicalWidth, searchActive,
                searchLogicalHeight, clearReserve);
        GlStateManager.popMatrix();

        if (!search.isEmpty()) {
            int clearSizePx = clearSize();
            int clearXPx = clearX();
            int clearYPx = clearY();
            int clearPad = Math.max(3, Math.round(4.0F * uiScale));
            boolean clearOver = mouseX >= clearXPx - clearPad && mouseX <= clearXPx + clearSizePx + clearPad
                    && mouseY >= clearYPx - clearPad && mouseY <= clearYPx + clearSizePx + clearPad;
            int clearColour = clearOver ? Colors.accentSoft() : Colors.DIM;
            for (int i = 0; i < clearSizePx; i++) {
                Render2D.rect(clearXPx + i, clearYPx + i, 1, 1, clearColour);
                Render2D.rect(clearXPx + i, clearYPx + clearSizePx - i, 1, 1, clearColour);
            }
        }
        Render2D.hairline(panelX, panelY + HEADER - 1, panelW);
    }

    private void drawRail(int mouseX, int mouseY) {
        int x = panelX + PAD;
        int y = contentY();
        int navInset = Math.max(2, Math.round(7.0F * uiScale));
        Render2D.panel(x, y, RAIL_WIDTH, contentH(), RADIUS,
                Colors.alpha(Colors.SURFACE, 0x66), Colors.LINE);
        for (int i = 0; i < rail.size(); i++) {
            Nav nav = rail.get(i);
            boolean over = mouseX >= x && mouseX <= x + RAIL_WIDTH
                    && mouseY >= nav.y && mouseY <= nav.y + NAV_ROW - 2;
            boolean active = nav.category == selected;
            if (active) {
                Render2D.rounded(x + navInset, nav.y, Math.max(1, RAIL_WIDTH - navInset * 2),
                        Math.max(1, NAV_ROW - Math.max(1, Math.round(3.0F * uiScale))),
                        Math.round(7 * uiScale), Colors.alpha(Colors.accent(), 0xE8));
                Render2D.glow(x + navInset + Math.max(1, Math.round(2.0F * uiScale)),
                        nav.y + NAV_ROW - Math.max(2, Math.round(5.0F * uiScale)),
                        Math.max(1, RAIL_WIDTH - (navInset + Math.max(1, Math.round(2.0F * uiScale))) * 2),
                        Math.max(1, Math.round(2.0F * uiScale)), Colors.GLOW);
            } else if (over) {
                Render2D.rounded(x + navInset, nav.y, Math.max(1, RAIL_WIDTH - navInset * 2),
                        Math.max(1, NAV_ROW - Math.max(1, Math.round(3.0F * uiScale))),
                        Math.round(7 * uiScale), Colors.SURFACE_HOVER);
            }
            String label = nav.category == null ? "All Modules" : nav.category.getLabel();
            int count = nav.category == null ? Client.get().modules().size()
                    : Client.get().modules().count(nav.category);
            int colour = active ? 0xFFFFFFFF : (over ? Colors.accentSoft() : Colors.DIM);
            Glyphs.draw(nav.category == null ? "all" : glyph(nav.category),
                    x + Math.round(18 * uiScale), nav.y + Math.round(9 * uiScale),
                    Math.max(5, Math.round(20 * uiScale)), colour);
            Fonts.textScaled(label, x + Math.round(52 * uiScale), nav.y + Math.round(7 * uiScale),
                    colour, false, fontScale);
            int badgeWidth = Math.max(Math.round(30 * uiScale),
                    Fonts.widthScaled(Integer.toString(count), fontScale) + Math.round(14 * uiScale));
            int badgeX = x + RAIL_WIDTH - badgeWidth - Math.round(14 * uiScale);
            Render2D.rounded(badgeX, nav.y + Math.round(5 * uiScale), badgeWidth,
                    Math.round(26 * uiScale), Math.max(1, Math.round(7.0F * uiScale)),
                    active ? Colors.alpha(0xFFFFFFFF, 0x22) : Colors.SURFACE);
            Fonts.centeredScaled(Integer.toString(count), badgeX + badgeWidth / 2,
                    nav.y + Math.round(9 * uiScale), active ? Colors.TEXT : Colors.DIM,
                    false, fontScale);
        }
        Render2D.rect(x + RAIL_WIDTH + PAD / 2, contentY(), 1, contentH(), Colors.LINE);
        // Anchored to the rail panel's own bottom, so the lockup stays inside
        // the rail instead of spilling into the footer strip below it.
        int brandSize = Math.max(8, Math.round(54 * uiScale));
        int brandY = y + contentH() - Math.round(112 * uiScale);
        BrandMark.draw(x + Math.round(20 * uiScale), brandY, brandSize);
        Fonts.textScaled("NEBULA CLIENT", x + Math.round(20 * uiScale),
                brandY + Math.round(60 * uiScale), Colors.TEXT, false, fontScale);
        Fonts.textScaled(Brand.VERSION, x + Math.round(20 * uiScale),
                brandY + Math.round(82 * uiScale), Colors.DIM, false,
                fontScale * 0.82F);
    }

    private void drawCards(int mouseX, int mouseY, float dt) {
        if (matching().isEmpty()) {
            Fonts.centeredScaled("Nothing matches.", contentX() + (contentW() / 2),
                    contentY() + (contentH() / 2), Colors.DIM, false, fontScale);
            return;
        }
        for (int i = 0; i < cards.size(); i++) {
            drawCard(cards.get(i), mouseX, mouseY, dt);
        }
    }

    private void drawCard(Card card, int mouseX, int mouseY, float dt) {
        boolean over = card.contains(mouseX, mouseY);
        float targetEnabled = card.module.isEnabled() ? 1.0F : 0.0F;
        card.hover = Animations.approach(card.hover, over ? 1.0F : 0.0F, 8.0F, dt);
        card.enabled = Animations.approach(card.enabled, targetEnabled, 10.0F, dt);
        card.appear = Animations.approach(card.appear, 1.0F, 9.0F, dt);
        int opacity = Math.max(0, Math.min(255, Math.round(255.0F * card.appear)));

        int radius = Math.max(2, Math.round(11 * uiScale));
        int fill = Colors.alpha(Colors.mix(Colors.SURFACE, Colors.SURFACE_HOVER, card.hover), opacity);
        int border = Colors.alpha(Colors.mix(Colors.LINE, Colors.accent(),
                card.enabled * 0.9F + card.hover * 0.1F), opacity);
        Render2D.panel(card.x, card.y, card.width, card.height, radius, fill, border);
        if (card.enabled > 0.02F) {
            Render2D.rounded(card.x + 1, card.y + radius, Math.max(2, Math.round(3 * uiScale)),
                    card.height - (radius * 2), 2, Colors.alpha(Colors.accentSoft(),
                    Math.round(0xC0 * card.enabled * card.appear)));
        }

        int iconSize = Math.max(5, Math.round(34 * uiScale));
        Glyphs.draw(glyph(card.module), card.x + Math.round(20 * uiScale),
                card.y + Math.round(26 * uiScale), iconSize,
                Colors.alpha(Colors.mix(Colors.DIM, Colors.accentSoft(), card.enabled), opacity));
        int textX = card.x + Math.round(72 * uiScale);
        int titleY = card.y + Math.round(16 * fontScale);
        Fonts.textScaled(card.title, textX, titleY, Colors.alpha(Colors.TEXT, opacity), false, fontScale);
        float descriptionScale = fontScale * 0.90F;
        Fonts.textScaled(card.line1, textX,
                card.y + Math.round((card.height < Math.round(108.0F * uiScale) ? 40 : 44) * fontScale),
                Colors.alpha(Colors.DIM, opacity), false, descriptionScale);
        if (!card.line2.isEmpty() && card.height >= Math.round(78.0F * uiScale)) {
            Fonts.textScaled(card.line2, textX, card.y + Math.round(64 * fontScale),
                    Colors.alpha(Colors.DIM, opacity), false, descriptionScale);
        }

        drawSwitch(card.switchX, card.switchY, card.switchWidth, card.switchHeight,
                card.enabled, opacity);

        // Keep the settings action beside the switch, matching the reference
        // card header and leaving the description area free of controls.
        Glyphs.draw("gear", card.gearX, card.gearY, card.gearSize,
                Colors.alpha(card.gearContains(mouseX, mouseY)
                        ? Colors.accentSoft() : Colors.DIM, opacity));
    }

    private void drawSwitch(int x, int y, int width, int height, float value, int opacity) {
        Render2D.rounded(x, y, width, height, height / 2,
                Colors.alpha(Colors.mix(Colors.SURFACE_HOVER, Colors.accent(), value), opacity));
        Render2D.outline(x, y, width, height,
                Colors.alpha(Colors.mix(Colors.LINE, Colors.accentSoft(), value), opacity));
        int knob = height - 6;
        int travel = width - knob - 6;
        int knobX = x + 3 + Math.round(travel * value);
        Render2D.rounded(knobX, y + 3, knob, knob, knob / 2, Colors.alpha(0xFFF4F8FF, opacity));
    }

    private void drawScrollbar() {
        int pages = pageCount();
        if (settingsFor != null || pages <= 1) {
            return;
        }
        int x = contentX() + contentW() - Math.max(4, Math.round(5 * uiScale));
        int y = contentY();
        int trackHeight = contentH();
        int thumbHeight = Math.max(Math.round(34 * uiScale), trackHeight / pages);
        int travel = Math.max(0, trackHeight - thumbHeight);
        int thumbY = y + (pages <= 1 ? 0 : (travel * page / (pages - 1)));
        Render2D.rounded(x, y, Math.max(4, Math.round(5 * uiScale)), trackHeight,
                3, Colors.alpha(Colors.DIM, 0x30));
        Render2D.rounded(x, thumbY, Math.max(4, Math.round(5 * uiScale)), thumbHeight,
                3, Colors.accent());
    }

    private void drawSettings(int mouseX, int mouseY, float dt) {
        int slide = Math.round((1.0F - settingsProgress) * 16.0F * uiScale);
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) slide, 0.0F, 0.0F);
        drawSettingsContent(mouseX - slide, mouseY, dt);
        GlStateManager.popMatrix();
    }

    private void drawSettingsContent(int mouseX, int mouseY, float dt) {
        int backSize = Math.max(6, Math.round(12.0F * uiScale));
        boolean overBack = mouseX >= panelX + PAD && mouseX <= panelX + PAD + backSize
                && mouseY >= panelY + HEADER + Math.round(2.0F * uiScale)
                && mouseY <= panelY + HEADER + Math.round(14.0F * uiScale);
        int arrowX = panelX + PAD;
        int arrowUnit = Math.max(1, Math.round(uiScale));
        int arrowY = panelY + HEADER + Math.round(4.0F * uiScale);
        int arrow = overBack ? Colors.accentSoft() : Colors.DIM;
        Render2D.rect(arrowX + 4 * arrowUnit, arrowY, 5 * arrowUnit, arrowUnit, arrow);
        Render2D.rect(arrowX + 3 * arrowUnit, arrowY + arrowUnit, arrowUnit, arrowUnit, arrow);
        Render2D.rect(arrowX + 2 * arrowUnit, arrowY + 2 * arrowUnit, arrowUnit, arrowUnit, arrow);
        Render2D.rect(arrowX + arrowUnit, arrowY + 3 * arrowUnit, arrowUnit, arrowUnit, arrow);
        Render2D.rect(arrowX + 2 * arrowUnit, arrowY + 4 * arrowUnit, arrowUnit, arrowUnit, arrow);
        Render2D.rect(arrowX + 3 * arrowUnit, arrowY + 5 * arrowUnit, arrowUnit, arrowUnit, arrow);

        Fonts.textScaled(Fonts.truncateScaled(settingsFor.getName(),
                contentW() - Math.round(24.0F * uiScale), fontScale),
                panelX + PAD + Math.round(16.0F * uiScale),
                panelY + HEADER + Math.round(2.0F * uiScale), Colors.TEXT, false, fontScale);
        Render2D.hairline(panelX + PAD, panelY + HEADER + Math.round(13.0F * uiScale),
                panelW - (PAD * 2) - Math.round(20.0F * uiScale));

        if (settingRows.isEmpty()) {
            // A module with nothing to configure says so once, rather than
            // opening an empty panel or borrowing a universal Key row to fill
            // the space.
            Fonts.centeredScaled("This module has no settings.",
                    contentX() + (contentW() / 2), contentY() + (contentH() / 2) - 4,
                    Colors.DIM, false, fontScale);
            return;
        }

        Render2D.scissorStart(contentX(), contentY(), contentW(), contentH());
        try {
            int offset = (int) settingsScroll;
            for (int i = 0; i < settingRows.size(); i++) {
                Row row = settingRows.get(i);
                int y = row.y - offset;
                if (row.setting instanceof Setting.Text) {
                    drawTextRow((Setting.Text) row.setting, y, mouseX, mouseY, dt);
                    continue;
                }
                SettingsList.drawScaled(row.setting, contentX(), y, contentW(),
                        mouseX, mouseY, dt, fontScale);
            }
        } finally {
            Render2D.scissorEnd();
        }
    }

    /**
     * A text row: the label on the left, the value — or the field it is being
     * typed into — on the right. Clicking the row opens the field, clicking
     * anything else commits what was typed.
     */
    private void drawTextRow(Setting.Text setting, int y, int mouseX, int mouseY, float dt) {
        boolean editing = editingText == setting;
        int rowX = contentX();
        int fieldWidth = contentW() / 2;
        int fieldX = (rowX + contentW()) - fieldWidth;
        // The label stays while the field is being edited, so the player
        // still sees which setting the text belongs to.
        Fonts.textScaled(Fonts.uppercase(setting.getLabel()), rowX, y + 3,
                Colors.DIM, false, fontScale);
        if (editing) {
            GlStateManager.pushMatrix();
            GlStateManager.translate((float) fieldX, (float) (y - 1), 0.0F);
            GlStateManager.scale(fontScale, fontScale, 1.0F);
            textEditor.draw(0, 0, Math.max(1, Math.round(fieldWidth / fontScale)), true);
            GlStateManager.popMatrix();
            return;
        }
        boolean over = mouseX >= fieldX && mouseX <= fieldX + fieldWidth
                && mouseY >= y && mouseY <= y + settingRowHeight;
        Render2D.rounded(fieldX, y + 1, fieldWidth, Math.max(5, Math.round(18 * fontScale)),
                4, over ? Colors.SURFACE_HOVER : Colors.SURFACE);
        Fonts.textScaled(Fonts.truncateScaled(setting.displayValue(), fieldWidth - 12, fontScale),
                fieldX + Math.round(6.0F * uiScale), y + Math.round(5.0F * uiScale),
                setting.isEmpty() ? Colors.DIM : Colors.TEXT, false, fontScale);
    }

    /** Puts the field's text into the setting it was opened for. */
    private void commitText() {
        if (editingText == null) {
            return;
        }
        editingText.setValue(textEditor.getText());
        editingText = null;
    }

    /** Opens the field for a text setting, with its current value in it. */
    private void editText(Setting.Text setting) {
        commitText();
        editingText = setting;
        textEditor.setText(setting.getValue());
    }

    /* ------------------------------------------------------------------ */
    // Shared geometry: drawing and clicking read these same rectangles, so
    // a control is never drawn in one place and hit-tested in another.
    /* ------------------------------------------------------------------ */

    private int tabTop() {
        return tabY - Math.round(10.0F * uiScale);
    }

    private int tabHeight() {
        return Math.max(8, Math.round(42.0F * uiScale));
    }

    private int searchHeight() {
        return Math.max(8, Math.round(26.0F * uiScale));
    }

    private int closeSize() {
        return Math.max(12, Math.round(34.0F * uiScale));
    }

    private int closeX() {
        return panelX + panelW - PAD - closeSize();
    }

    private int closeY() {
        return panelY + (HEADER - closeSize()) / 2;
    }

    private int clearSize() {
        return Math.max(5, Math.round(10.0F * uiScale));
    }

    private int clearX() {
        return searchX + searchW - Math.round(17.0F * uiScale);
    }

    private int clearY() {
        return searchY + Math.round(13.0F * uiScale);
    }

    private int settingsInset() {
        return Math.max(1, Math.round(12.0F * uiScale));
    }

    private int pagerDotSize() {
        return Math.max(4, Math.round(6.0F * uiScale));
    }

    private int pagerDotsX(int visiblePages) {
        return pagerStart(visiblePages) + pagerButtonSize() + pagerGap();
    }

    private int pagerRightX(int visiblePages) {
        return pagerDotsX(visiblePages)
                + ((visiblePages - 1) * pagerDotStep()) + pagerDotSize() + pagerGap();
    }

    private int pagerButtonSize() {
        return Math.max(8, Math.round(28.0F * uiScale));
    }

    private int pagerGap() {
        return Math.max(4, Math.round(12.0F * uiScale));
    }

    private int pagerDotStep() {
        return Math.max(7, Math.round(14.0F * uiScale));
    }

    private int pagerButtonY() {
        return panelY + panelH - FOOTER + Math.round(8.0F * uiScale);
    }

    private int pagerStart(int visiblePages) {
        int button = pagerButtonSize();
        int gap = pagerGap();
        int dots = (visiblePages - 1) * pagerDotStep() + pagerDotSize();
        int total = button * 2 + gap * 2 + dots;
        return contentX() + (contentW() - total) / 2;
    }

    private void drawFooter() {
        int y = panelY + panelH - FOOTER + Math.round(12.0F * uiScale);
        int pages = pageCount();
        if (settingsFor == null && pages > 1) {
            int visiblePages = Math.min(pages, 7);
            int start = Math.max(0, Math.min(page - 3, pages - visiblePages));
            int button = pagerButtonSize();
            int step = pagerDotStep();
            int buttonY = pagerButtonY();
            int leftX = pagerStart(visiblePages);
            int dotsX = pagerDotsX(visiblePages);
            int dotSize = pagerDotSize();
            int rightX = pagerRightX(visiblePages);

            Render2D.rounded(leftX, buttonY, button, button, button / 3,
                    page <= 0 ? Colors.SURFACE : Colors.SURFACE_HOVER);
            Render2D.rounded(rightX, buttonY, button, button, button / 3,
                    page >= pages - 1 ? Colors.SURFACE : Colors.SURFACE_HOVER);
            Fonts.centeredScaled("<", leftX + button / 2, buttonY + Math.round(4 * uiScale),
                    page <= 0 ? Colors.DIM : Colors.TEXT, false, fontScale);
            Fonts.centeredScaled(">", rightX + button / 2, buttonY + Math.round(4 * uiScale),
                    page >= pages - 1 ? Colors.DIM : Colors.TEXT, false, fontScale);

            for (int i = 0; i < visiblePages; i++) {
                int pageIndex = start + i;
                int size = pageIndex == page ? Math.max(dotSize + 2, Math.round(8 * uiScale)) : dotSize;
                int dotX = dotsX + (i * step);
                int dotY = buttonY + (button - size) / 2;
                Render2D.rounded(dotX, dotY, size, size, size / 2,
                        pageIndex == page ? Colors.accent() : Colors.DIM);
            }
        }
        Keybinds keybinds = Client.get().keybinds();
        Fonts.rightScaled(keybinds == null ? "RSHIFT  OPEN MENU"
                : keybinds.clickGuiKeyName() + "  OPEN MENU",
                (panelX + panelW) - PAD, y + Math.round(10.0F * uiScale),
                Colors.DIM, false, fontScale * 0.82F);
    }

    private static String glyph(Module module) {
        return glyphId(module.getId());
    }

    private static String glyph(Category category) {
        if (category == Category.VISUAL) {
            return "visual";
        }
        if (category == Category.UTILITY) {
            return "utility";
        }
        if (category == Category.PERFORMANCE) {
            return "performance";
        }
        return "hud";
    }

    private static String glyphId(String id) {
        if ("watermark".equals(id)) {
            return "wave";
        }
        if ("fps".equals(id)) {
            return "monitor";
        }
        if ("coordinates".equals(id)) {
            return "crosshair";
        }
        if ("ping".equals(id)) {
            return "signal";
        }
        if ("server".equals(id)) {
            return "server";
        }
        if ("memory".equals(id)) {
            return "chip";
        }
        if ("keystrokes".equals(id)) {
            return "keyboard";
        }
        if ("cps".equals(id)) {
            return "mouse";
        }
        if ("zoom".equals(id)) {
            return "magnifier";
        }
        if ("tickthrottle".equals(id)) {
            return "bolt";
        }
        if ("hudoptimizer".equals(id)) {
            return "performance";
        }
        return "clock";
    }

    /* ------------------------------------------------------------------ */
    // Clicking
    /* ------------------------------------------------------------------ */

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        // A click anywhere commits the text field first: the value belongs to
        // the setting it was typed into, not to the screen that showed the
        // field.
        commitText();
        measure();
        // Re-lay-out against the just-measured geometry before hit-testing:
        // after a resize a click can arrive before the next draw, and the
        // lists must describe the panel as it is now, not as it was drawn.
        layoutRail();
        if (settingsFor == null) {
            layoutCards();
        } else {
            layoutSettings();
        }
        if (captureKeyFor != null) {
            return;
        }
        if (clickHeader(mouseX, mouseY)) {
            return;
        }
        if (clickRail(mouseX, mouseY)) {
            return;
        }
        if (settingsFor != null) {
            if (clickSettings(mouseX, mouseY)) {
                return;
            }
        } else if (clickCards(mouseX, mouseY, mouseButton)) {
            return;
        }
        if (clickFooter(mouseX, mouseY)) {
            return;
        }
        if (!inside(mouseX, mouseY)) {
            close();
        }
    }

    private boolean clickHeader(int mouseX, int mouseY) {
        if (mouseX >= closeX() && mouseX <= closeX() + closeSize()
                && mouseY >= closeY() && mouseY <= closeY() + closeSize()) {
            close();
            return true;
        }

        for (int i = 0; i < TABS.length; i++) {
            if (mouseX < tabX[i] || mouseX > tabX[i] + tabWidth[i]
                    || mouseY < tabTop() || mouseY > tabTop() + tabHeight()) {
                continue;
            }
            searchActive = false;
            if (i == 1) {
                // This screen is the Modules home; returning from Settings
                // must not leave the SETTINGS tab lit over the module grid.
                activeTab = 0;
                minecraft().displayGuiScreen(new SettingsScreen(this));
            } else if (i == 3) {
                activeTab = 0;
                minecraft().displayGuiScreen(new ProfilesScreen(this));
            } else {
                activeTab = i;
                settingsFor = null;
                settingsScroll = 0.0F;
                visible = null;
                selected = i == 2 ? Category.VISUAL : null;
                page = 0;
            }
            return true;
        }

        if (mouseX >= searchX && mouseX <= searchX + searchW
                && mouseY >= searchY && mouseY <= searchY + searchHeight()) {
            if (!search.isEmpty()) {
                int clearPad = Math.max(3, Math.round(4.0F * uiScale));
                if (mouseX >= clearX() - clearPad && mouseX <= clearX() + clearSize() + clearPad
                        && mouseY >= clearY() - clearPad
                        && mouseY <= clearY() + clearSize() + clearPad) {
                    search.clear();
                    visible = null;
                    page = 0;
                    searchActive = false;
                    return true;
                }
            }
            searchActive = true;
            return true;
        }
        searchActive = false;
        return false;
    }

    private boolean clickRail(int mouseX, int mouseY) {
        for (int i = 0; i < rail.size(); i++) {
            Nav nav = rail.get(i);
            int x = panelX + PAD;
            if (mouseX < x || mouseX > x + RAIL_WIDTH
                    || mouseY < nav.y || mouseY > nav.y + NAV_ROW - 2) {
                continue;
            }
            selected = nav.category;
            searchActive = false;
            settingsFor = null;
            visible = null;
            page = 0;
            settingsScroll = 0.0F;
            return true;
        }
        return false;
    }

    /**
     * A card's switch toggles it; the card, its gear or a right click opens its
     * settings. A right click never toggles: a module the player wants to
     * configure is not a module they asked to switch.
     */
    private boolean clickCards(int mouseX, int mouseY, int button) {
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            if (!card.contains(mouseX, mouseY)) {
                continue;
            }
            if (button == 1) {
                open(card.module);
                return true;
            }
            if (button != 0) {
                return true;
            }
            if (card.switchContains(mouseX, mouseY)) {
                card.module.toggle();
                return true;
            }
            if (card.gearContains(mouseX, mouseY)) {
                open(card.module);
                return true;
            }
            // The body of a card is its description: a click there opens the
            // module's settings and never switches it, so a card cannot be
            // switched by accident while the player is reading it.
            open(card.module);
            return true;
        }
        return false;
    }

    private void open(Module module) {
        commitText();
        settingsFor = module;
        settingsClosing = false;
        settingsProgress = 0.0F;
        settingsScroll = 0.0F;
    }

    private boolean clickSettings(int mouseX, int mouseY) {
        if (settingsClosing) {
            return true;
        }
        int slide = Math.round((1.0F - settingsProgress) * 16.0F * uiScale);
        int adjustedMouseX = mouseX - slide;
        if (adjustedMouseX >= panelX + PAD && adjustedMouseX <= panelX + PAD + Math.max(6, Math.round(12.0F * uiScale))
                && mouseY >= panelY + HEADER + Math.round(2.0F * uiScale)
                && mouseY <= panelY + HEADER + Math.round(14.0F * uiScale)) {
            settingsClosing = true;
            settingsScroll = 0.0F;
            return true;
        }
        commitText();
        int offset = (int) settingsScroll;
        // Rows are drawn through a scissor, so a click outside the viewport
        // must not land on the clipped-off part of a scrolled row.
        if (mouseY < contentY() || mouseY > contentY() + contentH()) {
            return false;
        }
        for (int i = 0; i < settingRows.size(); i++) {
            Row row = settingRows.get(i);
            int y = row.y - offset;
            if (!SettingsList.containsScaled(contentX(), y, contentW(), adjustedMouseX, mouseY, fontScale)) {
                continue;
            }
            if (row.setting instanceof Setting.Text) {
                editText((Setting.Text) row.setting);
                return true;
            }
            if (row.setting instanceof Setting.Key) {
                // The key row binds a key the way the game does: click, then
                // press. Esc clears it.
                captureKeyFor = settingsFor;
                return true;
            }
            if (SettingsList.clickScaled(row.setting, contentX(), y, contentW(), adjustedMouseX, mouseY, fontScale)) {
                if (row.setting instanceof Setting.Num) {
                    draggedSlider = row.setting;
                    draggedSliderX = contentX();
                    draggedSliderWidth = contentW();
                    draggedSliderScale = fontScale;
                }
                return true;
            }
            return true;
        }
        return false;
    }

    private boolean clickFooter(int mouseX, int mouseY) {
        int pages = pageCount();
        if (settingsFor != null || pages <= 1) {
            return false;
        }
        int visiblePages = Math.min(pages, 7);
        int start = Math.max(0, Math.min(page - 3, pages - visiblePages));
        int button = pagerButtonSize();
        int step = pagerDotStep();
        int buttonY = pagerButtonY();
        int leftX = pagerStart(visiblePages);
        int dotsX = pagerDotsX(visiblePages);
        int dotSize = pagerDotSize();
        int rightX = pagerRightX(visiblePages);
        if (mouseY < buttonY || mouseY > buttonY + button) {
            return false;
        }
        if (mouseX >= leftX && mouseX <= leftX + button) {
            page = Math.max(0, page - 1);
            return true;
        }
        if (mouseX >= rightX && mouseX <= rightX + button) {
            page = Math.min(pages - 1, page + 1);
            return true;
        }
        int dotPad = Math.max(3, Math.round(4.0F * uiScale));
        for (int i = 0; i < visiblePages; i++) {
            int dotX = dotsX + (i * step);
            if (mouseX >= dotX - dotPad && mouseX <= dotX + dotSize + dotPad) {
                page = start + i;
                return true;
            }
        }
        return false;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggedSlider != null && !settingsClosing) {
            int slide = Math.round((1.0F - settingsProgress) * 16.0F * uiScale);
            SettingsList.dragScaled(draggedSlider, draggedSliderX, draggedSliderWidth,
                    mouseX - slide, draggedSliderScale);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (draggedSlider != null) {
            draggedSlider = null;
            Dirty.mark();
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        int scaledWidth = Render2D.scaledWidth();
        int scaledHeight = Render2D.scaledHeight();
        int mouseX = (Mouse.getEventX() * scaledWidth) / Math.max(1, mc.displayWidth);
        int mouseY = scaledHeight
                - ((Mouse.getEventY() * scaledHeight) / Math.max(1, mc.displayHeight)) - 1;
        measure();
        if (!inside(mouseX, mouseY)) {
            return;
        }
        int direction = wheel > 0 ? -1 : 1;
        if (settingsFor != null) {
            int height = (settingRowHeight * settingRows.size()) + (settingsInset() * 2);
            float max = Math.max(0.0F, height - contentH());
            float step = Math.max(8.0F, settingRowHeight * 3.0F);
            settingsScroll = Math.max(0.0F, Math.min(max, settingsScroll + (direction * step)));
            return;
        }
        if (pageCount() > 1) {
            page = Math.max(0, Math.min(pageCount() - 1, page + direction));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (editingText != null) {
            // The field owns the keyboard until Return or Esc commits it.
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_ESCAPE) {
                commitText();
            } else {
                textEditor.keyTyped(typedChar, keyCode);
            }
            return;
        }
        if (captureKeyFor != null) {
            captureKeyFor.setKey(keyCode == Keyboard.KEY_ESCAPE ? 0 : keyCode);
            captureKeyFor = null;
            return;
        }
        if (searchActive) {
            if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_RETURN) {
                searchActive = false;
                return;
            }
            if (search.keyTyped(typedChar, keyCode)) {
                visible = null;
                page = 0;
                return;
            }
        }
        Keybinds keybinds = Client.get().keybinds();
        if (keyCode == Keyboard.KEY_ESCAPE && settingsFor != null) {
            settingsClosing = true;
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            // Esc closes the panel; the menu's own key steps back to the menu,
            // so Right Shift is one key that walks out through the screen that
            // opened this one instead of dropping straight to the game.
            close();
            return;
        }
        if (keybinds != null && keyCode == keybinds.clickGuiKeyCode()) {
            save();
            minecraft().displayGuiScreen(new NebulaMenuScreen());
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private boolean inside(int mouseX, int mouseY) {
        return mouseX >= panelX && mouseX <= panelX + panelW
                && mouseY >= panelY && mouseY <= panelY + panelH;
    }

    private void save() {
        searchActive = false;
        Dirty.mark();
        Client.get().config().flush();
    }

    private void close() {
        if (closing) {
            return;
        }
        save();
        closing = true;
    }

    @Override
    public void onGuiClosed() {
        Dirty.mark();
        Client.get().config().flush();
    }

    /* ------------------------------------------------------------------ */

    private static final class Card {

        private final Module module;
        private final String title;
        private final String line1;
        private final String line2;
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private float hover;
        private float enabled;
        private float appear;
        private final int switchX;
        private final int switchY;
        private final int switchWidth;
        private final int switchHeight;
        private final int gearX;
        private final int gearY;
        private final int gearSize;

        Card(Module module, String title, String[] lines, int x, int y, int width, int height,
                float uiScale) {
            this.module = module;
            this.title = title;
            this.line1 = lines[0];
            this.line2 = lines[1];
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.enabled = module.isEnabled() ? 1.0F : 0.0F;
            this.switchWidth = Math.max(12, Math.round(50.0F * uiScale));
            this.switchHeight = Math.max(8, Math.round(26.0F * uiScale));
            this.gearSize = Math.max(7, Math.round(20.0F * uiScale));
            this.gearX = x + width - Math.round(18.0F * uiScale) - gearSize;
            this.switchX = gearX - Math.round(12.0F * uiScale) - switchWidth;
            this.switchY = y + Math.round(16.0F * uiScale);
            this.gearY = switchY + (switchHeight - gearSize) / 2;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
        }

        boolean switchContains(int mouseX, int mouseY) {
            int insetX = Math.max(2, switchWidth / 10);
            int insetY = Math.max(2, switchHeight / 5);
            return mouseX >= switchX - insetX && mouseX <= switchX + switchWidth + insetX
                    && mouseY >= switchY - insetY && mouseY <= switchY + switchHeight + insetY;
        }

        boolean gearContains(int mouseX, int mouseY) {
            int inset = Math.max(2, gearSize / 5);
            return mouseX >= gearX - inset && mouseX <= gearX + gearSize + inset
                    && mouseY >= gearY - inset && mouseY <= gearY + gearSize + inset;
        }
    }

    private static final class Nav {

        private final Category category;
        private final int y;

        Nav(Category category, int y) {
            this.category = category;
            this.y = y;
        }
    }

    private static final class Row {

        private final Setting setting;
        private final int y;

        Row(Setting setting, int y) {
            this.setting = setting;
            this.y = y;
        }
    }
}
