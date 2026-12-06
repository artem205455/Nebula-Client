package com.nebula.client.clickgui;

import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.core.Keybinds;
import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;
import com.nebula.client.modules.setting.Setting;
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

    private static final int PANEL_WIDTH = 700;
    private static final int PANEL_HEIGHT = 350;
    private static final int HEADER = 42;
    private static final int FOOTER = 26;
    private static final int PAD = 10;
    private static final int RAIL_WIDTH = 132;
    private static final int NAV_ROW = 25;
    private static final int CARD_GAP = 8;
    private static final int CARD_HEIGHT = 58;
    private static final int RADIUS = 5;
    private static final int SETTING_ROW = SettingsList.ROW_HEIGHT;

    private static final String[] TABS = {"MODULES", "SETTINGS", "PROFILES"};
    private static final Category[] CATEGORIES = Category.values();

    private final TextField search = new TextField().placeholder("Search modules...");
    private final List<Card> cards = new ArrayList<Card>();
    private final List<Nav> rail = new ArrayList<Nav>();
    private final List<Row> settingRows = new ArrayList<Row>();
    private final int[] tabX = new int[TABS.length];
    private final int[] tabWidth = new int[TABS.length];

    // Layout objects are reused until an actual input or geometry change.
    private int railLayoutY = Integer.MIN_VALUE;
    private Module settingsLayoutModule;
    private int settingsLayoutY = Integer.MIN_VALUE;
    private int settingsLayoutCount = -1;
    private boolean settingsLayoutShowsKey;
    private List<Module> cardLayoutModules;
    private int cardLayoutX = Integer.MIN_VALUE;
    private int cardLayoutY = Integer.MIN_VALUE;
    private int cardLayoutWidth = -1;
    private int cardLayoutHeight = -1;
    private int cardLayoutColumns = -1;
    private int cardLayoutRows = -1;
    private int cardLayoutPage = -1;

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
    private int page;
    private float settingsScroll;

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
        // The reference proportions: the panel the nav fits inside, a compact
        // header, and two card columns whose width depends on the panel, not
        // on what happened to fit on a previous machine.
        panelW = Math.min(PANEL_WIDTH, width - 16);
        panelH = Math.min(PANEL_HEIGHT, height - 16);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        tabY = panelY + 9;
        int x = panelX + 70;
        for (int i = 0; i < TABS.length; i++) {
            tabX[i] = x;
            tabWidth[i] = Fonts.width(TABS[i]) + 12;
            x += tabWidth[i] + 2;
        }
        searchW = Math.min(150, Math.max(96, panelW / 5));
        searchX = (panelX + panelW) - PAD - searchW;
        searchY = panelY + 6;
    }

    private int contentX() {
        return panelX + PAD + RAIL_WIDTH + PAD;
    }

    private int contentY() {
        return panelY + HEADER + 6;
    }

    private int contentW() {
        return panelW - (RAIL_WIDTH + (PAD * 2) + PAD);
    }

    private int contentH() {
        return panelH - HEADER - FOOTER - 6;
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
        // Three columns on a wide panel, two on a compact one, and always two
        // at the reference's 400 px: a card that cannot hold its whole name and
        // description should not be split into three slivers.
        return contentW() >= 460 ? 3 : 2;
    }

    private int rows() {
        return Math.max(1, contentH() / (CARD_HEIGHT + CARD_GAP));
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
                && cardLayoutRows == currentRows && cardLayoutPage == page) {
            return;
        }

        cards.clear();
        int per = currentColumns * currentRows;
        int start = page * per;
        int cardW = (currentWidth - ((currentColumns - 1) * CARD_GAP)) / currentColumns;
        // The description spans the card under the title row, so it wraps at
        // the card's own width, not at the switch's.
        int reach = Math.max(24, cardW - 27);
        for (int index = start; index < matching.size() && index < start + per; index++) {
            int slot = index - start;
            int column = slot % currentColumns;
            int row = slot / currentColumns;
            int x = currentX + (column * (cardW + CARD_GAP));
            int y = currentY + (row * (CARD_HEIGHT + CARD_GAP));
            cards.add(new Card(matching.get(index), describe(matching.get(index), reach),
                    x, y, cardW, CARD_HEIGHT));
        }
        cardLayoutModules = matching;
        cardLayoutX = currentX;
        cardLayoutY = currentY;
        cardLayoutWidth = currentWidth;
        cardLayoutHeight = currentHeight;
        cardLayoutColumns = currentColumns;
        cardLayoutRows = currentRows;
        cardLayoutPage = page;
    }

    /** Two lines of a description, at the width the card draws them, kept by width. */
    private String[] describe(Module module, int width) {
        String key = module.getId() + '\u0000' + width;
        String[] cached = wrapped.get(key);
        if (cached != null) {
            return cached;
        }
        String[] lines = wrap(module.getDescription(), width);
        if (wrapped.size() >= 128) {
            wrapped.clear();
        }
        wrapped.put(key, lines);
        return lines;
    }

    /**
     * A sentence broken into two lines of at most {@code width} pixels.
     *
     * <p>Broken at a space where there is one, so a card reads "Reduces
     * knockback / from attacks." rather than "Reduces knockb…".</p>
     */
    private static String[] wrap(String text, int width) {
        String[] lines = new String[]{"", ""};
        String rest = text == null ? "" : text.trim();
        for (int line = 0; line < lines.length; line++) {
            if (rest.isEmpty()) {
                break;
            }
            if (Fonts.width(rest) <= width) {
                lines[line] = rest;
                rest = "";
                break;
            }
            int cut = rest.length();
            while (cut > 0 && Fonts.width(rest.substring(0, cut)) > width) {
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
            lines[1] = Fonts.truncate((lines[1] + " " + rest).trim(), width);
        }
        return lines;
    }

    private void layoutRail() {
        int y = contentY();
        if (railLayoutY == y && rail.size() == CATEGORIES.length + 1) {
            return;
        }
        rail.clear();
        rail.add(new Nav(null, y));
        y += NAV_ROW + 4;
        for (Category category : CATEGORIES) {
            rail.add(new Nav(category, y));
            y += NAV_ROW;
        }
        railLayoutY = contentY();
    }

    private void layoutSettings() {
        if (settingsFor == null) {
            if (!settingRows.isEmpty()) {
                settingRows.clear();
            }
            settingsLayoutModule = null;
            settingsLayoutY = Integer.MIN_VALUE;
            settingsLayoutCount = -1;
            settingsLayoutShowsKey = false;
            return;
        }
        int y = contentY() + 12;
        List<Setting> settings = settingsFor.getSettings();
        boolean showsKey = settingsFor.showsKeyInSettings();
        if (settingsLayoutModule == settingsFor && settingsLayoutY == y
                && settingsLayoutCount == settings.size()
                && settingsLayoutShowsKey == showsKey) {
            return;
        }
        settingRows.clear();
        for (int i = 0; i < settings.size(); i++) {
            settingRows.add(new Row(settings.get(i), y));
            y += SETTING_ROW;
        }
        // The key row is not a universal setting. A module that acts on a key
        // — the held zoom — always shows it; any other module shows it only
        // once a key is actually bound to it, so a bind can be rebound but a
        // module that never needed one never carried an empty Key row.
        if (showsKey) {
            settingRows.add(new Row(settingsFor.keyRow(), y + 4));
        }
        settingsLayoutModule = settingsFor;
        settingsLayoutY = contentY() + 12;
        settingsLayoutCount = settings.size();
        settingsLayoutShowsKey = showsKey;
    }

    /* ------------------------------------------------------------------ */
    // Drawing
    /* ------------------------------------------------------------------ */

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = frameDelta();
        measure();
        layoutRail();
        if (settingsFor == null) {
            layoutCards();
        } else {
            layoutSettings();
        }

        Render2D.rect(0, 0, width, height, Colors.scrim(0xD0));
        Render2D.panel(panelX, panelY, panelW, panelH, RADIUS, Colors.PANEL, Colors.LINE);

        drawHeader(mouseX, mouseY);
        drawRail(mouseX, mouseY);
        if (settingsFor != null) {
            drawSettings(mouseX, mouseY, dt);
        } else {
            drawCards(mouseX, mouseY);
        }
        drawFooter();

        if (captureKeyFor != null) {
            Render2D.rect(panelX, panelY, panelW, panelH, Colors.scrim(0xC0));
            Fonts.centered("PRESS A KEY FOR " + Fonts.uppercase(captureKeyFor.getName()),
                    panelX + (panelW / 2), panelY + (panelH / 2) - 8, Colors.TEXT, false);
            Fonts.centered("Esc clears it", panelX + (panelW / 2), panelY + (panelH / 2) + 6,
                    Colors.DIM, false);
        }
    }

    private void drawHeader(int mouseX, int mouseY) {
        BrandMark.draw(panelX + PAD, panelY + 7, 16);
        Fonts.text("Nebula", panelX + PAD + 21, panelY + 9, Colors.TEXT, false);
        // The one accent underline under the wordmark, the installer's own lockup.
        Render2D.rect(panelX + PAD + 21, panelY + 20, Fonts.width("Nebula"), 1, Colors.accent());

        for (int i = 0; i < TABS.length; i++) {
            boolean over = mouseX >= tabX[i] && mouseX <= tabX[i] + tabWidth[i]
                    && mouseY >= tabY - 3 && mouseY <= tabY + 12;
            boolean active = settingsFor == null && i == 0;
            String glyph;
            if (i == 0) {
                glyph = "modules";
            } else if (i == 1) {
                glyph = "gear";
            } else {
                glyph = "bookmark";
            }
            if (active) {
                Render2D.rounded(tabX[i], tabY - 3, tabWidth[i], 14, 3, Colors.accent());
                Glyphs.draw(glyph, tabX[i] + 4, tabY, 0xFFFFFFFF);
                Fonts.text(TABS[i], tabX[i] + 14, tabY, 0xFFFFFFFF, false);
                continue;
            }
            if (over) {
                Render2D.rounded(tabX[i], tabY - 3, tabWidth[i], 14, 3, Colors.SURFACE);
            }
            int colour = over ? Colors.accentSoft() : Colors.DIM;
            Glyphs.draw(glyph, tabX[i] + 4, tabY, colour);
            Fonts.text(TABS[i], tabX[i] + 14, tabY, colour, false);
        }

        search.draw(searchX, searchY, searchW, searchActive);
        Render2D.hairline(panelX, panelY + HEADER - 1, panelW);
    }

    private void drawRail(int mouseX, int mouseY) {
        for (int i = 0; i < rail.size(); i++) {
            Nav nav = rail.get(i);
            int x = panelX + PAD;
            boolean over = mouseX >= x && mouseX <= x + RAIL_WIDTH
                    && mouseY >= nav.y && mouseY <= nav.y + NAV_ROW - 2;
            boolean active = nav.category == selected;
            if (active) {
                Render2D.rounded(x, nav.y, RAIL_WIDTH, NAV_ROW - 2, 3, Colors.accent());
            } else if (over) {
                Render2D.rounded(x, nav.y, RAIL_WIDTH, NAV_ROW - 2, 3, Colors.SURFACE);
            }
            String label = nav.category == null ? "All Modules" : nav.category.getLabel();
            int count = nav.category == null ? Client.get().modules().all().size()
                    : Client.get().modules().in(nav.category).size();
            int colour = active ? 0xFFFFFFFF : (over ? Colors.accentSoft() : Colors.DIM);
            Glyphs.draw(nav.category == null ? "all" : glyph(nav.category),
                    x + 6, nav.y + 4, colour);
            Fonts.text(Fonts.truncate(label, RAIL_WIDTH - 32), x + 18, nav.y + 3, colour, false);
            Fonts.right(Integer.toString(count), x + RAIL_WIDTH - 5, nav.y + 3,
                    active ? 0xFFFFFFFF : Colors.DIM, false);
        }
    }

    private void drawCards(int mouseX, int mouseY) {
        if (matching().isEmpty()) {
            Fonts.centered("Nothing matches.", contentX() + (contentW() / 2),
                    contentY() + (contentH() / 2), Colors.DIM, false);
            return;
        }
        for (int i = 0; i < cards.size(); i++) {
            drawCard(cards.get(i), mouseX, mouseY);
        }
    }

    private void drawCard(Card card, int mouseX, int mouseY) {
        boolean over = card.contains(mouseX, mouseY);
        boolean on = card.module.isEnabled();
        Render2D.panel(card.x, card.y, card.width, card.height, 3,
                over ? Colors.SURFACE_HOVER : Colors.SURFACE,
                on ? Colors.alpha(Colors.accent(), 0x88) : Colors.LINE);
        Glyphs.draw(glyph(card.module), card.x + 7, card.y + 7,
                on ? Colors.accentSoft() : Colors.DIM);
        int textX = card.x + 21;
        // The switch and the gear share the top row with the name, so the
        // title has to stop before them rather than being cut by them.
        int reach = Math.max(24, card.width - 21 - 46);
        Fonts.text(Fonts.truncate(card.module.getName(), reach), textX, card.y + 7,
                on ? Colors.TEXT : Colors.DIM, false);
        Fonts.text(card.line1, textX, card.y + 22, Colors.DIM, false);
        if (!card.line2.isEmpty()) {
            Fonts.text(card.line2, textX, card.y + 32, Colors.DIM, false);
        }
        SettingsList.switchPill(card.x + card.width - 40, card.y + 6, on ? 1.0F : 0.0F);
        Glyphs.draw("gear", card.x + card.width - 13, card.y + 7,
                card.gearContains(mouseX, mouseY) ? Colors.accentSoft() : Colors.DIM);
    }

    private void drawSettings(int mouseX, int mouseY, float dt) {
        boolean overBack = mouseX >= panelX + PAD && mouseX <= panelX + PAD + 12
                && mouseY >= panelY + HEADER + 2 && mouseY <= panelY + HEADER + 14;
        int arrowX = panelX + PAD;
        int arrowY = panelY + HEADER + 4;
        int arrow = overBack ? Colors.accentSoft() : Colors.DIM;
        Render2D.rect(arrowX + 4, arrowY, 5, 1, arrow);
        Render2D.rect(arrowX + 3, arrowY + 1, 1, 1, arrow);
        Render2D.rect(arrowX + 2, arrowY + 2, 1, 1, arrow);
        Render2D.rect(arrowX + 1, arrowY + 3, 1, 1, arrow);
        Render2D.rect(arrowX + 2, arrowY + 4, 1, 1, arrow);
        Render2D.rect(arrowX + 3, arrowY + 5, 1, 1, arrow);

        Fonts.text(Fonts.truncate(settingsFor.getName(), contentW() - 24),
                panelX + PAD + 16, panelY + HEADER + 2, Colors.TEXT, false);
        Render2D.hairline(panelX + PAD, panelY + HEADER + 13, panelW - (PAD * 2) - 20);

        if (settingRows.isEmpty()) {
            // A module with nothing to configure says so once, rather than
            // opening an empty panel or borrowing a universal Key row to fill
            // the space.
            Fonts.centered("This module has no settings.",
                    contentX() + (contentW() / 2), contentY() + (contentH() / 2) - 4,
                    Colors.DIM, false);
            return;
        }

        Render2D.scissorStart(contentX(), contentY(), contentW(), contentH());
        int offset = (int) settingsScroll;
        for (int i = 0; i < settingRows.size(); i++) {
            Row row = settingRows.get(i);
            int y = row.y - offset;
            if (row.setting instanceof Setting.Text) {
                drawTextRow((Setting.Text) row.setting, y, mouseX, mouseY, dt);
                continue;
            }
            SettingsList.draw(row.setting, contentX(), y, contentW(), mouseX, mouseY, dt);
        }
        Render2D.scissorEnd();
    }

    /**
     * A text row: the label on the left, the value — or the field it is being
     * typed into — on the right. Clicking the row opens the field, clicking
     * anything else commits what was typed.
     */
    private void drawTextRow(Setting.Text setting, int y, int mouseX, int mouseY, float dt) {
        boolean editing = editingText == setting;
        Fonts.label(setting.getLabel(), contentX(), y + 3, Colors.DIM);
        int fieldWidth = contentW() / 2;
        int fieldX = (contentX() + contentW()) - fieldWidth;
        if (editing) {
            textEditor.draw(fieldX, y - 1, fieldWidth, true);
            return;
        }
        boolean over = mouseX >= fieldX && mouseX <= fieldX + fieldWidth
                && mouseY >= y && mouseY <= y + SETTING_ROW;
        Render2D.rect(fieldX, y + 1, fieldWidth, 15,
                over ? Colors.SURFACE_HOVER : Colors.SURFACE);
        Fonts.text(setting.displayValue(), fieldX + 6, y + 5,
                setting.isEmpty() ? Colors.DIM : Colors.TEXT, false);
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

    private void drawFooter() {
        int y = (panelY + panelH) - FOOTER + 4;
        int pages = pageCount();
        if (settingsFor == null && pages > 1) {
            int centre = panelX + (panelW / 2);
            Fonts.text("<", centre - 36, y, Colors.DIM, false);
            Fonts.text(">", centre + 32, y, Colors.DIM, false);
            for (int i = 0; i < pages && i < 7; i++) {
                int dotX = centre - 14 + (i * 10);
                Render2D.rect(dotX, y + 3, 4, 4,
                        i == page ? Colors.accent() : Colors.alpha(Colors.DIM, 0x66));
            }
        }
        Keybinds keybinds = Client.get().keybinds();
        Fonts.right(keybinds == null ? "RSHIFT MENU"
                : keybinds.clickGuiKeyName() + " MENU",
                (panelX + panelW) - PAD, y, Colors.DIM, false);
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
        for (int i = 0; i < TABS.length; i++) {
            if (mouseX < tabX[i] || mouseX > tabX[i] + tabWidth[i]
                    || mouseY < tabY - 3 || mouseY > tabY + 12) {
                continue;
            }
            if (i == 1) {
                minecraft().displayGuiScreen(new SettingsScreen(this));
            } else if (i == 2) {
                minecraft().displayGuiScreen(new ProfilesScreen(this));
            } else {
                settingsFor = null;
                settingsScroll = 0.0F;
                visible = null;
            }
            return true;
        }
        if (mouseX >= searchX && mouseX <= searchX + searchW
                && mouseY >= searchY && mouseY <= searchY + 18) {
            searchActive = true;
            page = 0;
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
        settingsScroll = 0.0F;
    }

    private boolean clickSettings(int mouseX, int mouseY) {
        if (mouseX >= panelX + PAD && mouseX <= panelX + PAD + 12
                && mouseY >= panelY + HEADER + 2 && mouseY <= panelY + HEADER + 14) {
            settingsFor = null;
            settingsScroll = 0.0F;
            return true;
        }
        commitText();
        int offset = (int) settingsScroll;
        for (int i = 0; i < settingRows.size(); i++) {
            Row row = settingRows.get(i);
            int y = row.y - offset;
            if (!SettingsList.contains(contentX(), y, contentW(), mouseX, mouseY)) {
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
            if (SettingsList.click(row.setting, contentX(), y, contentW(), mouseX, mouseY)) {
                if (row.setting instanceof Setting.Num) {
                    draggedSlider = row.setting;
                    draggedSliderX = contentX();
                    draggedSliderWidth = contentW();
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
        int y = (panelY + panelH) - FOOTER + 4;
        int centre = panelX + (panelW / 2);
        if (mouseX >= centre - 40 && mouseX <= centre - 26 && mouseY >= y && mouseY <= y + 10) {
            page = Math.max(0, page - 1);
            return true;
        }
        if (mouseX >= centre + 26 && mouseX <= centre + 40 && mouseY >= y && mouseY <= y + 10) {
            page = Math.min(pages - 1, page + 1);
            return true;
        }
        for (int i = 0; i < pages && i < 7; i++) {
            int dotX = centre - 14 + (i * 10);
            if (mouseX >= dotX - 2 && mouseX <= dotX + 6 && mouseY >= y && mouseY <= y + 10) {
                page = i;
                return true;
            }
        }
        return false;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggedSlider != null) {
            SettingsList.drag(draggedSlider, draggedSliderX, draggedSliderWidth, mouseX);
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
        if (!inside(mouseX, mouseY)) {
            return;
        }
        int direction = wheel > 0 ? -1 : 1;
        if (settingsFor != null) {
            int height = (SETTING_ROW * settingRows.size()) + 22;
            float max = Math.max(0.0F, height - contentH());
            settingsScroll = Math.max(0.0F, Math.min(max, settingsScroll + (direction * 18.0F)));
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
        save();
        minecraft().displayGuiScreen(null);
    }

    @Override
    public void onGuiClosed() {
        Dirty.mark();
        Client.get().config().flush();
    }

    /* ------------------------------------------------------------------ */

    private static final class Card {

        private final Module module;
        private final String line1;
        private final String line2;
        private final int x;
        private final int y;
        private final int width;
        private final int height;

        Card(Module module, String[] lines, int x, int y, int width, int height) {
            this.module = module;
            this.line1 = lines[0];
            this.line2 = lines[1];
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
        }

        /** The switch, beside the gear on the top row: the only place a click toggles a module. */
        boolean switchContains(int mouseX, int mouseY) {
            return mouseX >= x + width - 44 && mouseX <= x + width - 18
                    && mouseY >= y + 3 && mouseY <= y + 17;
        }

        boolean gearContains(int mouseX, int mouseY) {
            return mouseX >= x + width - 16 && mouseX <= x + width - 4
                    && mouseY >= y + 3 && mouseY <= y + 15;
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
