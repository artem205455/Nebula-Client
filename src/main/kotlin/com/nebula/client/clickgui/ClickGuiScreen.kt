package com.nebula.client.clickgui

import com.nebula.client.core.Client
import com.nebula.client.core.Dirty
import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.BrandMark
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Glyphs
import com.nebula.client.rendering.Render2D
import com.nebula.client.ui.NebulaButton
import com.nebula.client.ui.NebulaMenuScreen
import com.nebula.client.ui.ProfilesScreen
import com.nebula.client.ui.SettingsList
import com.nebula.client.ui.SettingsScreen
import com.nebula.client.ui.TextField
import com.nebula.client.ui.UiScreen
import java.util.ArrayList
import java.util.HashMap
import java.util.Locale
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

/**
 * The module menu: one panel, centred over the game.
 *
 * The panel is the installer's window at the size the game's pixel grid
 * allows: the mark and the wordmark top left, three tabs beside them, a search
 * field at the right, a rail of categories, and a grid of module cards. The
 * game keeps running behind the panel, dimmed by a scrim, because this is an
 * overlay on a match rather than a menu that replaces it.
 *
 * A card's switch toggles its module; its gear opens that module's real
 * settings in place of the grid; the key row in those settings binds a key.
 * Drawing and clicking read the same laid-out lists, so a click can never land
 * somewhere the eye did not see.
 */
class ClickGuiScreen(parent: GuiScreen? = null) : UiScreen(parent) {

    private var favoritesOnly = false
    private var HEADER = 0
    private var FOOTER = 0
    private var PAD = 0
    private var RAIL_WIDTH = 0
    private var NAV_ROW = 0
    private var CARD_GAP = 0
    private var CARD_HEIGHT = 0
    private var RADIUS = 0
    private var uiScale = 1.0F
    private var fontScale = 1.5F

    private val search = TextField().placeholder("Search modules...")
    private val cards = ArrayList<Card>()
    private val rail = ArrayList<Nav>()
    private val settingRows = ArrayList<Row>()
    private val tabX = IntArray(TABS.size)
    private val tabWidth = IntArray(TABS.size)

    // Layout objects are reused until an actual input or geometry change.
    private var railLayoutY = Int.MIN_VALUE
    private var railLayoutRow = -1
    private var settingsLayoutModule: Module? = null
    private var settingsLayoutY = Int.MIN_VALUE
    private var settingsLayoutCount = -1
    private var settingsLayoutRowHeight = -1
    private var settingsLayoutShowsKey = false
    private var cardLayoutModules: List<Module>? = null
    private var cardLayoutX = Int.MIN_VALUE
    private var cardLayoutY = Int.MIN_VALUE
    private var cardLayoutWidth = -1
    private var cardLayoutHeight = -1
    private var hintCard: Card? = null
    private var hintSince = 0L
    private var cardLayoutColumns = -1
    private var cardLayoutRows = -1
    private var cardLayoutPage = -1
    private var cardLayoutFontScale = -1.0F
    private var cardLayoutUiScale = -1.0F
    private var railLayoutUiScale = -1.0F

    /** The filtered module list. Rebuilt only when search or category changes. */
    private var visible: List<Module>? = null

    /**
     * The two description lines of each card, wrapped once per width.
     *
     * A card's description used to be one line cut at the switch, which left
     * "X, Y an…" where a sentence belongs. The wrap costs a width for every
     * prefix it tries, so it is kept by module and card width instead of being
     * recomputed for every card in every frame.
     */
    private val wrapped = HashMap<String, Array<String>>()

    private var selected: Category? = null
    private var settingsFor: Module? = null
    private var captureKeyFor: Module? = null
    private var searchActive = false
    private var tabsIconsOnly = false
    private var closing = false
    private var openProgress = 0.0F
    private var activeTab = 0
    private var page = 0
    private var settingsScroll = 0.0F
    private var settingsProgress = 0.0F
    private var settingsClosing = false

    private var panelX = 0
    private var panelY = 0
    private var panelW = 0
    private var panelH = 0
    private var tabY = 0
    private var searchX = 0
    private var searchY = 0
    private var searchW = 0

    /** The text setting being typed into, and the field it is typed in. */
    private var editingText: Setting.Text? = null
    private val textEditor = TextField()

    private var draggedSlider: Setting? = null
    private var draggedSliderX = 0
    private var draggedSliderWidth = 0
    private var draggedSliderScale = 1.0F
    private var settingRowHeight = SettingsList.ROW_HEIGHT

    override fun build(buttons: MutableList<NebulaButton>) {
        // The panel is its own layout: it has no buttons below it, because the
        // tabs and the cards are drawn and clicked from the same lists.
    }

    /* ------------------------------------------------------------------ */
    // Layout
    /* ------------------------------------------------------------------ */

    private fun measure() {
        // One uniform reference transform. The panel keeps the reference's
        // 1450:715 aspect ratio; independent X/Y factors stretched cards,
        // fonts and controls differently in the game's 16:9 GUI viewport.
        val maxPanelWidth = maxOf(1.0F, width * 0.94F)
        val maxPanelHeight = maxOf(1.0F, height * 0.93F)
        uiScale = maxOf(
            0.01F,
            minOf(maxPanelWidth / DESIGN_WIDTH, maxPanelHeight / DESIGN_HEIGHT),
        )
        panelW = maxOf(1, Math.round(DESIGN_WIDTH * uiScale))
        panelH = maxOf(1, Math.round(DESIGN_HEIGHT * uiScale))
        panelX = (width - panelW) / 2
        panelY = (height - panelH) / 2
        // Keep the type proportional to the actual GUI-space viewport. All
        // geometry is authored in reference-screen pixels and then mapped into
        // ScaledResolution coordinates; the font atlas is measured in GUI units,
        // so it must follow that same transform.
        fontScale = maxOf(0.25F, minOf(1.45F, uiScale * 1.26F))

        HEADER = Math.round(100.0F * uiScale)
        FOOTER = Math.round(68.0F * uiScale)
        PAD = maxOf(2, Math.round(18.0F * uiScale))
        RAIL_WIDTH = maxOf(1, minOf(Math.round(210.0F * uiScale), Math.round(panelW * 0.28F)))
        NAV_ROW = maxOf(8, Math.round(46.0F * uiScale))
        CARD_GAP = maxOf(2, Math.round(14.0F * uiScale))
        CARD_HEIGHT = maxOf(20, Math.round(48.0F * uiScale))
        RADIUS = maxOf(1, Math.round(4.0F * uiScale))
        settingRowHeight = Math.round(SettingsList.ROW_HEIGHT * fontScale)

        tabY = panelY + (HEADER / 2) - Math.round(8.0F * uiScale)

        val searchGap = maxOf(8, Math.round(14.0F * uiScale))
        searchW = minOf(
            Math.round(280.0F * uiScale),
            maxOf(Math.round(104.0F * uiScale), panelW / 4),
        )
        searchW = minOf(searchW, maxOf(1, panelW / 3))
        searchX = closeX() - searchGap - searchW
        searchY = panelY + (HEADER / 2) - Math.round(18.0F * uiScale)

        // Header layout is measured from its real content bounds, so labels
        // cannot run into the next tab and the search field at common GUI sizes.
        val logoSize = maxOf(6, Math.round(52.0F * uiScale))
        val brandX = panelX + PAD + logoSize + Math.round(16.0F * uiScale)
        val brandRight = brandX + maxOf(
            Fonts.widthScaled("Nebula", fontScale),
            Fonts.widthScaled("CLIENT", fontScale * 0.78F),
        )
        val tabStart = brandRight + maxOf(12, Math.round(20.0F * uiScale))
        var tabEnd = searchX - maxOf(8, Math.round(12.0F * uiScale))
        var available = maxOf(0, tabEnd - tabStart)
        var gap = maxOf(4, Math.round(7.0F * uiScale))
        var total = 0
        for (i in TABS.indices) {
            tabWidth[i] = Fonts.widthScaled(TABS[i], fontScale) + Math.round(48.0F * uiScale)
            total += tabWidth[i]
        }
        total += gap * (TABS.size - 1)
        tabsIconsOnly = false
        if (total > available) {
            // Keep the tab labels whenever possible; first reclaim search space.
            val compactSearch = maxOf(Math.round(84.0F * uiScale), panelW / 8)
            if (searchW > compactSearch) {
                searchW = compactSearch
                searchX = closeX() - searchGap - searchW
                tabEnd = searchX - maxOf(8, Math.round(12.0F * uiScale))
                available = maxOf(0, tabEnd - tabStart)
            }
        }
        if (total > available) {
            tabsIconsOnly = true
            var iconTabWidth = maxOf(14, Math.round(38.0F * uiScale))
            total = iconTabWidth * TABS.size + gap * (TABS.size - 1)
            if (total > available) {
                gap = 2
                iconTabWidth = maxOf(11, available / TABS.size - gap)
            }
            for (i in TABS.indices) {
                tabWidth[i] = iconTabWidth
            }
        }
        var x = tabStart
        for (i in TABS.indices) {
            tabX[i] = x
            x += tabWidth[i] + gap
        }
    }

    private fun contentX(): Int = panelX + PAD + RAIL_WIDTH + PAD

    private fun contentY(): Int = panelY + HEADER + Math.round(14.0F * uiScale)

    private fun contentW(): Int = maxOf(1, panelW - RAIL_WIDTH - (PAD * 3))

    private fun contentH(): Int = maxOf(1, panelH - HEADER - FOOTER - Math.round(24.0F * uiScale))

    private fun matching(): List<Module> {
        val cached = visible
        if (cached != null) {
            return cached
        }
        val out = ArrayList<Module>()
        val query = search.getText().trim().lowercase(Locale.ROOT)
        for (module in Client.get().modules().all()) {
            if (favoritesOnly && !module.isFavorite()) continue
            if (selected != null && module.getCategory() != selected) {
                continue
            }
            if (query.isNotEmpty()) {
                val name = module.getName().lowercase(Locale.ROOT)
                val about = module.getDescription().lowercase(Locale.ROOT)
                if (!name.contains(query) && !about.contains(query) &&
                    module.getSettings().none { it.label.contains(query, ignoreCase = true) }) {
                    continue
                }
            }
            out.add(module)
        }
        out.sortByDescending { it.isFavorite() }
        visible = out
        return out
    }

    private fun columns() = if (contentW() >= maxOf(250, Math.round(610F * uiScale))) 2 else 1

    private fun groupHeader() = maxOf(16, Math.round(44F * uiScale))

    private fun rows() = maxOf(1, (contentH() - groupHeader() - 3) / CARD_HEIGHT)

    private fun perPage(): Int = columns() * rows()

    private fun pageCount(): Int {
        val total = matching().size
        val per = perPage()
        return if (per <= 0) 1 else maxOf(1, (total + per - 1) / per)
    }

    private fun layoutCards() {
        val matching = matching()
        val currentX = contentX()
        val currentY = contentY()
        val currentWidth = maxOf(1, contentW() - maxOf(7, Math.round(14 * uiScale)))
        val currentHeight = contentH()
        val currentColumns = columns()
        val currentRows = rows()
        page = maxOf(0, minOf(pageCount() - 1, page))

        if (cardLayoutModules === matching && cardLayoutX == currentX &&
            cardLayoutY == currentY && cardLayoutWidth == currentWidth &&
            cardLayoutHeight == currentHeight && cardLayoutColumns == currentColumns &&
            cardLayoutRows == currentRows && cardLayoutPage == page &&
            Math.abs(cardLayoutFontScale - fontScale) < 0.001F &&
            Math.abs(cardLayoutUiScale - uiScale) < 0.001F
        ) {
            return
        }

        cards.clear()
        val per = currentColumns * currentRows
        val start = page * per
        val cardW = (currentWidth - ((currentColumns - 1) * CARD_GAP)) / currentColumns
        val textFloor = Math.round(18.0F * fontScale)
        val reach = maxOf(textFloor, cardW - maxOf(58, Math.round(174F * uiScale)))
        var index = start
        while (index < matching.size && index < start + per) {
            val slot = index - start
            val capacity = minOf(currentRows, (minOf(matching.size - start, per) + currentColumns - 1) / currentColumns)
            val column = slot / capacity
            val row = slot % capacity
            val x = currentX + (column * (cardW + CARD_GAP))
            val y = currentY + groupHeader() + row * CARD_HEIGHT
            val title = Fonts.truncateScaled(matching[index].getName(), reach, fontScale) ?: ""
            cards.add(
                Card(
                    matching[index], title,
                    describe(matching[index], maxOf(textFloor, cardW - Math.round(124F * uiScale))),
                    x, y, cardW, CARD_HEIGHT, uiScale,
                ),
            )
            index++
        }
        // Column membership is stable until layout invalidation.
        for ((offset, first) in cards.withIndex()) {
            if (first.y != currentY + groupHeader()) continue
            val category = first.module.getCategory()
            var mixed = false
            var count = 0
            for (entry in cards) {
                if (entry.x != first.x) continue
                count++
                if (entry.module.getCategory() != category) mixed = true
            }
            first.groupSize = count
            first.groupName = if (mixed) "Modules" else category.label
            first.range = if (cards.first().x == cards.last().x) "" else
                "${start + offset + 1}-${start + offset + count}"
        }
        cardLayoutModules = matching
        cardLayoutX = currentX
        cardLayoutY = currentY
        cardLayoutWidth = currentWidth
        cardLayoutHeight = currentHeight
        cardLayoutColumns = currentColumns
        cardLayoutRows = currentRows
        cardLayoutPage = page
        cardLayoutFontScale = fontScale
        cardLayoutUiScale = uiScale
    }

    /** Two lines of a description, wrapped to the scaled face and card width. */
    private fun describe(module: Module, width: Int): Array<String> {
        val key = module.getId().toString() + '\u0000' + width + '\u0000' + fontScale
        val cached = wrapped[key]
        if (cached != null) {
            return cached
        }
        val lines = wrap(module.getDescription(), width, fontScale)
        if (wrapped.size >= 128) {
            wrapped.clear()
        }
        wrapped[key] = lines
        return lines
    }

    private fun wrap(text: String?, width: Int, fontScale: Float): Array<String> {
        val lines = arrayOf("", "")
        var rest = if (text == null) "" else text.trim()
        for (line in lines.indices) {
            if (rest.isEmpty()) {
                break
            }
            if (Fonts.widthScaled(rest, fontScale) <= width) {
                lines[line] = rest
                rest = ""
                break
            }
            var cut = rest.length
            while (cut > 0 && Fonts.widthScaled(rest.substring(0, cut), fontScale) > width) {
                cut--
            }
            val space = if (cut > 0) rest.lastIndexOf(' ', cut) else -1
            if (space > 0) {
                cut = space
            }
            if (cut <= 0) {
                break
            }
            lines[line] = rest.substring(0, cut).trim()
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) {
            lines[1] = Fonts.truncateScaled((lines[1] + " " + rest).trim(), width, fontScale) ?: ""
        }
        return lines
    }

    private fun layoutRail() {
        var y = contentY()
        if (railLayoutY == y && railLayoutRow == NAV_ROW &&
            rail.size == CATEGORIES.size + 2 &&
            Math.abs(railLayoutUiScale - uiScale) < 0.001F
        ) {
            return
        }
        rail.clear()
        if (contentH() >= NAV_ROW * 8) y += NAV_ROW * 3 / 2
        rail.add(Nav(null, y))
        y += NAV_ROW
        rail.add(Nav(null, y, favorites = true))
        y += NAV_ROW + maxOf(1, Math.round(4.0F * uiScale))
        for (category in CATEGORIES) {
            rail.add(Nav(category, y))
            y += NAV_ROW
        }
        railLayoutY = contentY()
        railLayoutRow = NAV_ROW
        railLayoutUiScale = uiScale
    }

    private fun layoutSettings() {
        val current = settingsFor
        if (current == null) {
            if (settingRows.isNotEmpty()) {
                settingRows.clear()
            }
            settingsLayoutModule = null
            settingsLayoutY = Int.MIN_VALUE
            settingsLayoutCount = -1
            settingsLayoutRowHeight = -1
            settingsLayoutShowsKey = false
            return
        }
        var y = contentY() + settingsInset()
        val settings = current.getSettings()
        val showsKey = current.showsKeyInSettings()
        if (settingsLayoutModule === current && settingsLayoutY == y &&
            settingsLayoutCount == settings.size &&
            settingsLayoutRowHeight == settingRowHeight &&
            settingsLayoutShowsKey == showsKey
        ) {
            return
        }
        settingRows.clear()
        for (setting in settings) {
            settingRows.add(Row(setting, y))
            y += settingRowHeight
        }
        // The key row is not a universal setting. A module that acts on a key
        // — the held zoom — always shows it; any other module shows it only
        // once a key is actually bound to it, so a bind can be rebound and a
        // module that never needed one never carried an empty Key row.
        if (showsKey) {
            settingRows.add(
                Row(current.keyRow(), y + maxOf(1, Math.round(4.0F * uiScale))),
            )
        }
        settingsLayoutModule = current
        settingsLayoutY = contentY() + settingsInset()
        settingsLayoutCount = settings.size
        settingsLayoutRowHeight = settingRowHeight
        settingsLayoutShowsKey = showsKey
    }

    /* ------------------------------------------------------------------ */
    // Drawing
    /* ------------------------------------------------------------------ */

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val dt = Animations.screenDelta()
        openProgress = Animations.approach(
            openProgress, if (closing) 0.0F else 1.0F, 5.8F, dt,
        )
        if (closing && openProgress <= 0.01F) {
            UiScreen.minecraft().displayGuiScreen(parent)
            return
        }

        measure()
        layoutRail()
        if (settingsFor == null) {
            layoutCards()
        } else {
            layoutSettings()
        }
        settingsProgress = Animations.approach(
            settingsProgress,
            if (settingsFor == null || settingsClosing) 0.0F else 1.0F, 9.0F, dt,
        )
        if (settingsClosing && settingsProgress <= 0.01F) {
            settingsFor = null
            settingsClosing = false
            visible = null
            layoutCards()
        }

        // The panel is drawn entirely through the Stein drawing API. Each
        // transform scope is paired in finally, so a primitive cannot leak a
        // translation or scale into the next frame or the HUD.
        Render2D.push()
        try {
            Render2D.rect(
                0, 0, width, height,
                Colors.alpha(Colors.BG, Math.round(0xC8 * openProgress)),
            )
            Render2D.panel(
                panelX, panelY, panelW, panelH, RADIUS,
                Colors.alpha(Colors.PANEL, Math.round(0xFA * openProgress)),
                Colors.scaleAlpha(Colors.LINE, openProgress),
            )

            drawHeader(mouseX, mouseY)
            drawRail(mouseX, mouseY)
            if (settingsFor != null) {
                drawSettings(mouseX, mouseY, dt)
            } else {
                drawCards(mouseX, mouseY, dt)
            }
            drawScrollbar()
            drawFooter()

            val capture = captureKeyFor
            if (capture != null) {
                Render2D.rounded(
                    panelX + PAD, panelY + HEADER, panelW - PAD * 2,
                    panelH - HEADER, RADIUS, Colors.alpha(Colors.BG, 0xE8),
                )
                Fonts.centeredScaled(
                    "PRESS A KEY FOR " + Fonts.uppercase(capture.getName()),
                    panelX + (panelW / 2), panelY + (panelH / 2) - 12,
                    Colors.TEXT, false, fontScale,
                )
                Fonts.centeredScaled(
                    "Esc clears it", panelX + (panelW / 2),
                    panelY + (panelH / 2) + 12, Colors.DIM, false, fontScale,
                )
            }
        } finally {
            Render2D.pop()
        }
    }

    private fun drawHeader(mouseX: Int, mouseY: Int) {
        val logoSize = maxOf(6, Math.round(52.0F * uiScale))
        BrandMark.draw(
            (panelX + PAD).toFloat(),
            (panelY + (HEADER - logoSize) / 2).toFloat(), logoSize.toFloat(),
        )
        val brandX = panelX + PAD + logoSize + Math.round(16.0F * uiScale)
        Fonts.textScaled(
            "Nebula", brandX, panelY + (HEADER / 2) - Math.round(15.0F * uiScale),
            Colors.TEXT, false, fontScale,
        )
        Fonts.textScaled(
            "CLIENT", brandX, panelY + (HEADER / 2) + Math.round(7.0F * uiScale),
            Colors.accentSoft(), false, fontScale * 0.78F,
        )
        // The one accent underline under the wordmark, the installer's lockup.
        Render2D.rect(
            brandX, panelY + (HEADER / 2) + Math.round(26.0F * uiScale),
            Fonts.widthScaled("Nebula", fontScale),
            maxOf(1, Math.round(2.0F * uiScale)), Colors.accent(),
        )

        for (i in TABS.indices) {
            val x = tabX[i]
            val over = mouseX >= x && mouseX <= x + tabWidth[i] &&
                mouseY >= tabTop() && mouseY <= tabTop() + tabHeight()
            val active = activeTab == i
            val tabHeightPx = tabHeight()
            val radius = maxOf(1, Math.round(9 * uiScale))
            if (active) {
                Render2D.rounded(
                    x, tabTop(), tabWidth[i], tabHeightPx, radius,
                    Colors.mix(Colors.SURFACE, Colors.accent(), 0.45F),
                )
                Render2D.glow(
                    x + Math.round(2.0F * uiScale),
                    tabTop() + tabHeightPx + maxOf(1, Math.round(3.0F * uiScale)),
                    maxOf(1, tabWidth[i] - Math.round(4.0F * uiScale)),
                    maxOf(1, Math.round(2.0F * uiScale)), Colors.GLOW,
                )
            } else if (over) {
                Render2D.rounded(
                    x, tabTop(), tabWidth[i], tabHeightPx, radius, Colors.SURFACE_HOVER,
                )
            }
            val colour = if (active) {
                0xFFFFFFFF.toInt()
            } else if (over) {
                Colors.accentSoft()
            } else {
                Colors.DIM
            }
            val iconSize = maxOf(7, Math.round(16.0F * uiScale))
            val iconY = tabTop() + maxOf(0, (tabHeightPx - iconSize) / 2)
            if (tabsIconsOnly) {
                val iconX = x + (tabWidth[i] - iconSize) / 2
                Glyphs.draw(TAB_ICONS[i], iconX, iconY, iconSize, colour)
            } else {
                Glyphs.draw(TAB_ICONS[i], x + Math.round(10.0F * uiScale), iconY, iconSize, colour)
                Fonts.textScaled(
                    TABS[i], x + Math.round(34.0F * uiScale),
                    tabTop() + Math.round(11.0F * uiScale), colour, false, fontScale,
                )
            }
        }

        val closeSizePx = closeSize()
        val closeXPx = closeX()
        val closeYPx = closeY()
        val closeOver = mouseX >= closeXPx && mouseX <= closeXPx + closeSizePx &&
            mouseY >= closeYPx && mouseY <= closeYPx + closeSizePx
        Render2D.rounded(
            closeXPx, closeYPx, closeSizePx, closeSizePx,
            maxOf(1, Math.round(7.0F * uiScale)),
            if (closeOver) Colors.SURFACE_HOVER else Colors.SURFACE,
        )
        val cross = if (closeOver) Colors.accentSoft() else Colors.DIM
        val cx = closeXPx + (closeSizePx / 2)
        val cy = closeYPx + (closeSizePx / 2)
        val crossRadius = maxOf(2, Math.round(4.0F * uiScale))
        Glyphs.draw("close", cx - crossRadius * 2, cy - crossRadius * 2, crossRadius * 4, cross)

        Render2D.push()
        try {
            Render2D.translate(searchX.toFloat(), searchY.toFloat())
            Render2D.scale(fontScale)
            val searchLogicalWidth = maxOf(1, Math.round(searchW / fontScale))
            val searchLogicalHeight = maxOf(8, Math.round(searchHeight() / fontScale))
            val clearReserve = if (search.isEmpty()) 0 else Math.round(22.0F * uiScale / fontScale)
            search.draw(
                0, 0, searchLogicalWidth, searchActive, searchLogicalHeight, clearReserve,
            )
        } finally {
            Render2D.pop()
        }

        if (!search.isEmpty()) {
            val clearSizePx = clearSize()
            val clearXPx = clearX()
            val clearYPx = clearY()
            val clearPad = maxOf(3, Math.round(4.0F * uiScale))
            val clearOver = mouseX >= clearXPx - clearPad &&
                mouseX <= clearXPx + clearSizePx + clearPad &&
                mouseY >= clearYPx - clearPad &&
                mouseY <= clearYPx + clearSizePx + clearPad
            val clearColour = if (clearOver) Colors.accentSoft() else Colors.DIM
            for (i in 0 until clearSizePx) {
                Render2D.rect(clearXPx + i, clearYPx + i, 1, 1, clearColour)
                Render2D.rect(clearXPx + i, clearYPx + clearSizePx - i, 1, 1, clearColour)
            }
        }
        Render2D.hairline(panelX, panelY + HEADER - 1, panelW)
    }

    private fun drawRail(mouseX: Int, mouseY: Int) {
        val x = panelX + PAD
        val y = contentY()
        val navInset = maxOf(2, Math.round(7.0F * uiScale))
        Render2D.panel(
            x, y, RAIL_WIDTH, contentH(), RADIUS,
            Colors.alpha(Colors.SURFACE, 0x66), Colors.LINE,
        )
        if (contentH() >= NAV_ROW * 8) {
            val size = maxOf(10, Math.round(26 * uiScale))
            val profileX = x + navInset + size + 5
            Glyphs.draw("user", x + navInset, y + (NAV_ROW - size) / 2, size, Colors.accentSoft())
            Fonts.textScaled(Fonts.truncateScaled(mc.session.username, x + RAIL_WIDTH - profileX - 5, fontScale),
                profileX, y + (NAV_ROW - Math.round(Fonts.HEIGHT * fontScale)) / 2, Colors.TEXT, false, fontScale)
            Render2D.hairline(x + navInset, y + NAV_ROW, RAIL_WIDTH - navInset * 2)
        }
        for (i in rail.indices) {
            val nav = rail[i]
            val over = mouseX >= x && mouseX <= x + RAIL_WIDTH &&
                mouseY >= nav.y && mouseY <= nav.y + NAV_ROW - 2
            val active = nav.category == selected && nav.favorites == favoritesOnly
            if (active) {
                Render2D.rounded(
                    x + navInset, nav.y, maxOf(1, RAIL_WIDTH - navInset * 2),
                    maxOf(1, NAV_ROW - maxOf(1, Math.round(3.0F * uiScale))),
                    Math.round(7 * uiScale), Colors.mix(Colors.SURFACE_HOVER, Colors.accent(), 0.23F),
                )
            } else if (over) {
                Render2D.rounded(
                    x + navInset, nav.y, maxOf(1, RAIL_WIDTH - navInset * 2),
                    maxOf(1, NAV_ROW - maxOf(1, Math.round(3.0F * uiScale))),
                    Math.round(7 * uiScale), Colors.SURFACE_HOVER,
                )
            }
            val category = nav.category
            val modules = Client.get().modules()
            val label = if (nav.favorites) "Favorites" else category?.label ?: "All"
            val count = when {
                nav.favorites -> modules.all().count { it.isFavorite() }
                category != null -> modules.count(category)
                else -> modules.size()
            }
            val colour = if (active) {
                0xFFFFFFFF.toInt()
            } else if (over) {
                Colors.accentSoft()
            } else {
                Colors.DIM
            }
            Glyphs.draw(
                if (nav.favorites) "bookmark" else if (category == null) "all" else glyph(category),
                x + Math.round(18 * uiScale), nav.y + Math.round(9 * uiScale),
                maxOf(5, Math.round(20 * uiScale)), colour,
            )

            val badgeWidth = maxOf(
                Math.round(30 * uiScale),
                Fonts.widthScaled(count.toString(), fontScale) +
                    Math.round(14 * uiScale),
            )
            val badgeX = x + RAIL_WIDTH - badgeWidth - Math.round(14 * uiScale)
            val labelX = x + Math.round(46 * uiScale)
            val room = maxOf(1, badgeX - labelX - 3)
            val scale = minOf(fontScale, room.toFloat() / Fonts.width(label).coerceAtLeast(1))
            Fonts.textScaled(label, labelX, nav.y + (NAV_ROW - Math.round(Fonts.HEIGHT * scale)) / 2,
                colour, false, scale)
            Render2D.rounded(
                badgeX, nav.y + Math.round(5 * uiScale), badgeWidth,
                Math.round(26 * uiScale), maxOf(1, Math.round(7.0F * uiScale)),
                if (active) Colors.alpha(0xFFFFFFFF.toInt(), 0x22) else Colors.SURFACE,
            )
            Fonts.centeredScaled(
                count.toString(), badgeX + badgeWidth / 2,
                nav.y + Math.round(9 * uiScale),
                if (active) Colors.TEXT else Colors.DIM, false, fontScale,
            )
        }
        Render2D.rect(x + RAIL_WIDTH + PAD / 2, contentY(), 1, contentH(), Colors.LINE)
    }

    private fun drawCards(mouseX: Int, mouseY: Int, dt: Float) {
        if (matching().isEmpty()) {
            Fonts.centeredScaled(
                "Nothing matches.", contentX() + (contentW() / 2),
                contentY() + (contentH() / 2), Colors.DIM, false, fontScale,
            )
            return
        }
        var hovered: Card? = null
        for (card in cards) {
            if (card.groupSize > 0) {
                val count = card.groupSize
                val heading = when {
                    search.getText().isNotBlank() -> "Results"
                    favoritesOnly -> "Favorites"
                    else -> card.groupName
                }
                val top = contentY()
                val inset = maxOf(5, Math.round(16 * uiScale))
                Render2D.panel(card.x, top, card.width, groupHeader() + count * CARD_HEIGHT + 2,
                    RADIUS, 0xFA171D26.toInt(), 0xFF344050.toInt())
                val titleY = top + (groupHeader() - Math.round(Fonts.HEIGHT * fontScale)) / 2
                Fonts.textScaled(heading, card.x + inset, titleY, Colors.TEXT, false, fontScale)
                Fonts.rightScaled(card.range, card.x + card.width - inset, titleY, Colors.DIM, false, fontScale)
                Render2D.hairline(card.x + inset, card.y - 1, card.width - 2 * inset)
            }
            drawCard(card, mouseX, mouseY, dt)
            if (card.contains(mouseX, mouseY)) hovered = card
        }
        if (hovered !== hintCard) {
            hintCard = hovered
            hintSince = System.nanoTime()
        }
        hovered?.let { card ->
            if (card.favoriteContains(mouseX, mouseY) || card.gearContains(mouseX, mouseY) ||
                card.switchContains(mouseX, mouseY)) {
                hintSince = System.nanoTime()
                return@let
            }
            if (System.nanoTime() - hintSince < 450_000_000L) return@let
            val scale = fontScale * 0.9F
            val h = Math.round(Fonts.HEIGHT * scale) + 2
            val w = maxOf(Fonts.widthScaled(card.line1, scale), Fonts.widthScaled(card.line2, scale)) + 14
            val x = panelX + PAD
            val rows = if (card.line2.isEmpty()) 1 else 2
            val y = panelY + panelH - FOOTER + maxOf(0, (FOOTER - rows * h - 8) / 2)
            if (x + w >= pagerStart(minOf(pageCount(), 7)) && pageCount() > 1) return@let
            Render2D.panel(x, y, w, rows * h + 8, 6, Colors.BG, Colors.LINE)
            Fonts.textScaled(card.line1, x + 7, y + 4, Colors.TEXT, false, scale)
            Fonts.textScaled(card.line2, x + 7, y + 4 + h, Colors.DIM, false, scale)
        }
    }

    private fun drawCard(card: Card, mouseX: Int, mouseY: Int, dt: Float) {
        val over = card.contains(mouseX, mouseY)
        val targetEnabled = if (card.module.isEnabled()) 1.0F else 0.0F
        card.hover = Animations.approach(card.hover, if (over) 1.0F else 0.0F, 8.0F, dt)
        card.enabled = Animations.approach(card.enabled, targetEnabled, 10.0F, dt)
        card.appear = Animations.approach(card.appear, 1.0F, 9.0F, dt)
        val opacity = maxOf(0, minOf(255, Math.round(255.0F * card.appear)))

        val inset = maxOf(4, Math.round(14 * uiScale))
        if (card.hover > 0.01F) {
            Render2D.rounded(card.x + 3, card.y + 1, card.width - 6, card.height - 2,
                RADIUS, Colors.scaleAlpha(Colors.SURFACE_HOVER, card.hover))
        }
        val size = maxOf(7, Math.round(20 * uiScale))
        val center = card.y + card.height / 2
        val tone = Colors.alpha(Colors.mix(Colors.DIM, Colors.accentSoft(), card.enabled), opacity)
        val badgeX = card.x + inset - 3
        val badgeY = center - size / 2 - 3
        val badgeSize = size + 6
        Render2D.panel(badgeX, badgeY, badgeSize, badgeSize, 6,
            Colors.alpha(Colors.mix(Colors.SURFACE, Colors.accentStrong(), card.enabled * 0.46F), opacity),
            Colors.scaleAlpha(Colors.LINE, card.appear))
        Glyphs.draw(glyph(card.module), card.x + inset, center - size / 2, size, tone)
        Fonts.textScaled(card.title, card.x + inset + size + 4, center - Math.round(Fonts.HEIGHT * fontScale / 2F),
            Colors.alpha(Colors.TEXT, opacity), false, fontScale)
        Glyphs.draw("bookmark", card.favoriteX, card.favoriteY, card.gearSize,
            if (card.module.isFavorite() || card.favoriteContains(mouseX, mouseY)) Colors.accentSoft() else Colors.DIM)
        Glyphs.draw("gear", card.gearX, card.gearY, card.gearSize,
            if (card.gearContains(mouseX, mouseY)) Colors.accentSoft() else Colors.DIM)
        drawSwitch(card.switchX, card.switchY, card.switchWidth, card.switchHeight, card.enabled, opacity)
    }

    private fun drawSwitch(
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        value: Float,
        opacity: Int,
    ) {
        Render2D.panel(
            x, y, width, height, height / 2,
            Colors.alpha(Colors.mix(Colors.SURFACE_HOVER, Colors.accent(), value), opacity),
            Colors.alpha(Colors.mix(Colors.LINE, Colors.accentSoft(), value), opacity),
        )
        val inset = maxOf(1, minOf(3, height / 4))
        val knob = maxOf(1, height - inset * 2)
        val travel = maxOf(0, width - knob - inset * 2)
        val knobX = x + inset + Math.round(travel * value)
        Render2D.rounded(
            knobX, y + inset, knob, knob, knob / 2,
            Colors.alpha(0xFFF4F8FF.toInt(), opacity),
        )
    }

    private fun drawScrollbar() {
        val pages = pageCount()
        if (settingsFor != null || pages <= 1) {
            return
        }
        val x = contentX() + contentW() - maxOf(4, Math.round(5 * uiScale))
        val y = contentY()
        val trackHeight = contentH()
        val thumbHeight = maxOf(Math.round(34 * uiScale), trackHeight / pages)
        val travel = maxOf(0, trackHeight - thumbHeight)
        val thumbY = y + (if (pages <= 1) 0 else (travel * page / (pages - 1)))
        Render2D.rounded(
            x, y, maxOf(4, Math.round(5 * uiScale)), trackHeight,
            3, Colors.alpha(Colors.DIM, 0x30),
        )
        Render2D.rounded(
            x, thumbY, maxOf(4, Math.round(5 * uiScale)), thumbHeight,
            3, Colors.accent(),
        )
    }

    private fun drawSettings(mouseX: Int, mouseY: Int, dt: Float) {
        val slide = Math.round((1.0F - settingsProgress) * 16.0F * uiScale)
        Render2D.push()
        try {
            Render2D.translate(slide.toFloat(), 0.0F)
            drawSettingsContent(mouseX - slide, mouseY, dt)
        } finally {
            Render2D.pop()
        }
    }

    private fun drawSettingsContent(mouseX: Int, mouseY: Int, dt: Float) {
        val current = settingsFor ?: return
        val bar = settingsHeader()
        val back = mouseX in contentX() until contentX() + contentW() &&
            mouseY in contentY() until contentY() + bar
        Render2D.rounded(contentX(), contentY(), contentW(), bar - 3, minOf(Colors.radius, 10),
            if (back) Colors.SURFACE_HOVER else Colors.SURFACE)
        val icon = maxOf(10, bar / 2)
        Glyphs.draw("back", contentX() + 6, contentY() + (bar - icon - 3) / 2, icon, Colors.accentSoft())
        Fonts.textScaled(Fonts.truncateScaled(current.getName(), contentW() - icon - 24, fontScale),
            contentX() + 13 + icon, contentY() + (bar - Math.round(Fonts.HEIGHT * fontScale) - 3) / 2,
            Colors.TEXT, false, fontScale)

        if (settingRows.isEmpty()) {
            // A module with nothing to configure says so once, rather than
            // opening an empty panel or borrowing a universal Key row to fill
            // the space.
            Fonts.centeredScaled(
                "This module has no settings.",
                contentX() + (contentW() / 2), contentY() + (contentH() / 2) - 4,
                Colors.DIM, false, fontScale,
            )
            return
        }

        Render2D.scissorStart(contentX(), contentY() + bar, contentW(), maxOf(1, contentH() - bar))
        try {
            val offset = settingsScroll.toInt()
            for (row in settingRows) {
                val y = row.y - offset
                if (y + settingRowHeight <= contentY() + bar || y >= contentY() + contentH()) continue
                val text = row.setting as? Setting.Text
                if (text != null) {
                    drawTextRow(text, y, mouseX, mouseY, dt)
                    continue
                }
                SettingsList.drawScaled(
                    row.setting, contentX(), y, contentW(),
                    mouseX, mouseY, dt, fontScale,
                )
            }
        } finally {
            Render2D.scissorEnd()
        }
    }

    /**
     * A text row: the label on the left, the value — or the field it is being
     * typed into — on the right. Clicking the row opens the field, clicking
     * anything else commits what was typed.
     */
    private fun drawTextRow(
        setting: Setting.Text,
        y: Int,
        mouseX: Int,
        mouseY: Int,
        dt: Float,
    ) {
        val editing = editingText === setting
        val rowX = contentX()
        val fieldWidth = contentW() / 2
        val fieldX = (rowX + contentW()) - fieldWidth
        // The label stays while the field is being edited, so the player still
        // sees which setting the text belongs to.
        Fonts.textScaled(
            Fonts.uppercase(setting.label), rowX, y + 3,
            Colors.DIM, false, fontScale,
        )
        if (editing) {
            Render2D.push()
            try {
                Render2D.translate(fieldX.toFloat(), (y - 1).toFloat())
                Render2D.scale(fontScale)
                textEditor.draw(0, 0, maxOf(1, Math.round(fieldWidth / fontScale)), true)
            } finally {
                Render2D.pop()
            }
            return
        }
        val over = mouseX >= fieldX && mouseX <= fieldX + fieldWidth &&
            mouseY >= y && mouseY <= y + settingRowHeight
        Render2D.rounded(
            fieldX, y + 1, fieldWidth, maxOf(5, Math.round(18 * fontScale)),
            4, if (over) Colors.SURFACE_HOVER else Colors.SURFACE,
        )
        Fonts.textScaled(
            Fonts.truncateScaled(setting.displayValue(), fieldWidth - 12, fontScale),
            fieldX + Math.round(6.0F * uiScale), y + Math.round(5.0F * uiScale),
            if (setting.isEmpty()) Colors.DIM else Colors.TEXT, false, fontScale,
        )
    }

    /** Puts the field's text into the setting it was opened for. */
    private fun commitText() {
        val text = editingText ?: return
        text.setValue(textEditor.getText())
        editingText = null
    }

    /** Opens the field for a text setting, with its current value in it. */
    private fun editText(setting: Setting.Text) {
        commitText()
        editingText = setting
        textEditor.setText(setting.value)
    }

    /* ------------------------------------------------------------------ */
    // Shared geometry: drawing and clicking read these same rectangles, so a
    // control is never drawn in one place and hit-tested in another.
    /* ------------------------------------------------------------------ */

    private fun tabTop(): Int = tabY - Math.round(10.0F * uiScale)

    private fun tabHeight(): Int = maxOf(8, Math.round(42.0F * uiScale))

    private fun searchHeight(): Int = maxOf(8, Math.round(26.0F * uiScale))

    private fun closeSize(): Int = maxOf(12, Math.round(34.0F * uiScale))

    private fun closeX(): Int = panelX + panelW - PAD - closeSize()

    private fun closeY(): Int = panelY + (HEADER - closeSize()) / 2

    private fun clearSize(): Int = maxOf(5, Math.round(10.0F * uiScale))

    private fun clearX(): Int = searchX + searchW - Math.round(17.0F * uiScale)

    private fun clearY(): Int = searchY + Math.round(13.0F * uiScale)

    private fun settingsHeader() = maxOf(19, Math.round(36F * fontScale))

    private fun settingsInset() = settingsHeader() + 2

    private fun pagerDotSize(): Int = maxOf(4, Math.round(6.0F * uiScale))

    private fun pagerDotsX(visiblePages: Int): Int {
        return pagerStart(visiblePages) + pagerButtonSize() + pagerGap()
    }

    private fun pagerRightX(visiblePages: Int): Int {
        return pagerDotsX(visiblePages) +
            ((visiblePages - 1) * pagerDotStep()) + pagerDotSize() + pagerGap()
    }

    private fun pagerButtonSize(): Int = maxOf(8, Math.round(28.0F * uiScale))

    private fun pagerGap(): Int = maxOf(4, Math.round(12.0F * uiScale))

    private fun pagerDotStep(): Int = maxOf(7, Math.round(14.0F * uiScale))

    private fun pagerButtonY(): Int = panelY + panelH - FOOTER + Math.round(8.0F * uiScale)

    private fun pagerStart(visiblePages: Int): Int {
        val button = pagerButtonSize()
        val gap = pagerGap()
        val dots = (visiblePages - 1) * pagerDotStep() + pagerDotSize()
        val total = button * 2 + gap * 2 + dots
        return contentX() + (contentW() - total) / 2
    }

    private fun drawFooter() {
        val y = panelY + panelH - FOOTER + Math.round(12.0F * uiScale)
        val pages = pageCount()
        if (settingsFor == null && pages > 1) {
            val visiblePages = minOf(pages, 7)
            val start = maxOf(0, minOf(page - 3, pages - visiblePages))
            val button = pagerButtonSize()
            val step = pagerDotStep()
            val buttonY = pagerButtonY()
            val leftX = pagerStart(visiblePages)
            val dotsX = pagerDotsX(visiblePages)
            val dotSize = pagerDotSize()
            val rightX = pagerRightX(visiblePages)

            Render2D.rounded(
                leftX, buttonY, button, button, button / 3,
                if (page <= 0) Colors.SURFACE else Colors.SURFACE_HOVER,
            )
            Render2D.rounded(
                rightX, buttonY, button, button, button / 3,
                if (page >= pages - 1) Colors.SURFACE else Colors.SURFACE_HOVER,
            )
            Fonts.centeredScaled(
                "<", leftX + button / 2, buttonY + Math.round(4 * uiScale),
                if (page <= 0) Colors.DIM else Colors.TEXT, false, fontScale,
            )
            Fonts.centeredScaled(
                ">", rightX + button / 2, buttonY + Math.round(4 * uiScale),
                if (page >= pages - 1) Colors.DIM else Colors.TEXT, false, fontScale,
            )

            for (i in 0 until visiblePages) {
                val pageIndex = start + i
                val size = if (pageIndex == page) {
                    maxOf(dotSize + 2, Math.round(8 * uiScale))
                } else {
                    dotSize
                }
                val dotX = dotsX + (i * step)
                val dotY = buttonY + (button - size) / 2
                Render2D.rounded(
                    dotX, dotY, size, size, size / 2,
                    if (pageIndex == page) Colors.accent() else Colors.DIM,
                )
            }
        }
        val keybinds = Client.get().keybinds()
        Fonts.rightScaled(
            keybinds.clickGuiKeyName() + "  OPEN MENU",
            (panelX + panelW) - PAD, y + Math.round(10.0F * uiScale),
            Colors.DIM, false, fontScale * 0.82F,
        )
    }

    private fun glyph(module: Module): String = glyphId(module.getId())

    private fun glyph(category: Category?): String {
        if (category == Category.VISUAL) {
            return "visual"
        }
        if (category == Category.UTILITY) {
            return "utility"
        }
        if (category == Category.PERFORMANCE) {
            return "performance"
        }
        return "hud"
    }

    private fun glyphId(id: String?): String {
        if (id == "speedometer") return "performance"
        if (id == "armor") return "block"
        if (id == "durability") return "utility"
        if (id == "itemcount") return "modules"
        if (id == "direction") return "compass"
        if ("watermark" == id) {
            return "wave"
        }
        if ("fps" == id) {
            return "monitor"
        }
        if ("coordinates" == id) {
            return "crosshair"
        }
        if ("ping" == id) {
            return "signal"
        }
        if ("server" == id) {
            return "server"
        }
        if ("memory" == id) {
            return "chip"
        }
        if ("keystrokes" == id) {
            return "keyboard"
        }
        if ("cps" == id) {
            return "mouse"
        }
        if ("zoom" == id) {
            return "magnifier"
        }
        if ("tickthrottle" == id) {
            return "bolt"
        }
        if ("hudoptimizer" == id) {
            return "performance"
        }
        return "clock"
    }

    /* ------------------------------------------------------------------ */
    // Clicking
    /* ------------------------------------------------------------------ */

    protected override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        // A click anywhere commits the text field first: the value belongs to
        // the setting it was typed into, not to the screen that showed the
        // field.
        commitText()
        measure()
        // Re-lay-out against the just-measured geometry before hit-testing:
        // after a resize a click can arrive before the next draw, and the lists
        // must describe the panel as it is now, not as it was drawn.
        layoutRail()
        if (settingsFor == null) {
            layoutCards()
        } else {
            layoutSettings()
        }
        if (captureKeyFor != null) {
            return
        }
        if (clickHeader(mouseX, mouseY)) {
            return
        }
        if (clickRail(mouseX, mouseY)) {
            return
        }
        if (settingsFor != null) {
            if (clickSettings(mouseX, mouseY)) {
                return
            }
        } else if (clickCards(mouseX, mouseY, mouseButton)) {
            return
        }
        if (clickFooter(mouseX, mouseY)) {
            return
        }
        if (!inside(mouseX, mouseY)) {
            close()
        }
    }

    private fun clickHeader(mouseX: Int, mouseY: Int): Boolean {
        if (mouseX >= closeX() && mouseX <= closeX() + closeSize() &&
            mouseY >= closeY() && mouseY <= closeY() + closeSize()
        ) {
            close()
            return true
        }

        for (i in TABS.indices) {
            if (mouseX < tabX[i] || mouseX > tabX[i] + tabWidth[i] ||
                mouseY < tabTop() || mouseY > tabTop() + tabHeight()
            ) {
                continue
            }
            searchActive = false
            if (i == 1) {
                // This screen is the Modules home; returning from Settings
                // must not leave the SETTINGS tab lit over the module grid.
                activeTab = 0
                UiScreen.minecraft().displayGuiScreen(SettingsScreen(this))
            } else if (i == 3) {
                activeTab = 0
                UiScreen.minecraft().displayGuiScreen(ProfilesScreen(this))
            } else {
                activeTab = i
                settingsFor = null
                settingsScroll = 0.0F
                visible = null
                favoritesOnly = false
                selected = if (i == 2) Category.VISUAL else null
                page = 0
            }
            return true
        }

        if (mouseX >= searchX && mouseX <= searchX + searchW &&
            mouseY >= searchY && mouseY <= searchY + searchHeight()
        ) {
            if (!search.isEmpty()) {
                val clearPad = maxOf(3, Math.round(4.0F * uiScale))
                if (mouseX >= clearX() - clearPad &&
                    mouseX <= clearX() + clearSize() + clearPad &&
                    mouseY >= clearY() - clearPad &&
                    mouseY <= clearY() + clearSize() + clearPad
                ) {
                    search.clear()
                    visible = null
                    page = 0
                    searchActive = false
                    return true
                }
            }
            searchActive = true
            return true
        }
        searchActive = false
        return false
    }

    private fun clickRail(mouseX: Int, mouseY: Int): Boolean {
        for (nav in rail) {
            val x = panelX + PAD
            if (mouseX < x || mouseX > x + RAIL_WIDTH ||
                mouseY < nav.y || mouseY > nav.y + NAV_ROW - 2
            ) {
                continue
            }
            favoritesOnly = nav.favorites
            selected = nav.category
            activeTab = if (selected == Category.VISUAL) 2 else 0
            searchActive = false
            settingsFor = null
            visible = null
            page = 0
            settingsScroll = 0.0F
            return true
        }
        return false
    }

    /**
     * A card's switch toggles it; the card, its gear or a right click opens
     * its settings. A right click never toggles: a module the player wants to
     * configure is not a module they asked to switch.
     */
    private fun clickCards(mouseX: Int, mouseY: Int, button: Int): Boolean {
        for (card in cards) {
            if (!card.contains(mouseX, mouseY)) {
                continue
            }
            if (button == 1) {
                open(card.module)
                return true
            }
            if (button != 0) {
                return true
            }
            if (card.favoriteContains(mouseX, mouseY)) {
                card.module.setFavorite(!card.module.isFavorite())
                visible = null
                return true
            }
            if (card.switchContains(mouseX, mouseY)) {
                card.module.toggle()
                return true
            }
            if (card.gearContains(mouseX, mouseY)) {
                open(card.module)
                return true
            }
            // The body of a card is its description: a click there opens the
            // module's settings and never switches it, so a card cannot be
            // switched by accident while the player is reading it.
            open(card.module)
            return true
        }
        return false
    }

    private fun open(module: Module) {
        commitText()
        settingsFor = module
        settingsClosing = false
        settingsProgress = 0.0F
        settingsScroll = 0.0F
    }

    private fun clickSettings(mouseX: Int, mouseY: Int): Boolean {
        if (settingsClosing) {
            return true
        }
        val slide = Math.round((1.0F - settingsProgress) * 16.0F * uiScale)
        val adjustedMouseX = mouseX - slide
        if (adjustedMouseX in contentX() until contentX() + contentW() &&
            mouseY in contentY() until contentY() + settingsHeader()
        ) {
            settingsClosing = true
            settingsScroll = 0.0F
            return true
        }
        commitText()
        val offset = settingsScroll.toInt()
        // Rows are drawn through a scissor, so a click outside the viewport
        // must not land on the clipped-off part of a scrolled row.
        if (mouseY < contentY() + settingsHeader() || mouseY > contentY() + contentH()) {
            return false
        }
        for (row in settingRows) {
            val y = row.y - offset
            if (!SettingsList.containsScaled(
                    contentX(), y, contentW(), adjustedMouseX, mouseY, fontScale,
                )
            ) {
                continue
            }
            val text = row.setting as? Setting.Text
            if (text != null) {
                editText(text)
                return true
            }
            if (row.setting is Setting.Key) {
                // The key row binds a key the way the game does: click, then
                // press. Esc clears it.
                captureKeyFor = settingsFor
                return true
            }
            if (SettingsList.clickScaled(
                    row.setting, contentX(), y, contentW(),
                    adjustedMouseX, mouseY, fontScale,
                )
            ) {
                if (row.setting is Setting.Num) {
                    draggedSlider = row.setting
                    draggedSliderX = contentX()
                    draggedSliderWidth = contentW()
                    draggedSliderScale = fontScale
                }
                return true
            }
            return true
        }
        return false
    }

    private fun clickFooter(mouseX: Int, mouseY: Int): Boolean {
        val pages = pageCount()
        if (settingsFor != null || pages <= 1) {
            return false
        }
        val visiblePages = minOf(pages, 7)
        val start = maxOf(0, minOf(page - 3, pages - visiblePages))
        val button = pagerButtonSize()
        val step = pagerDotStep()
        val buttonY = pagerButtonY()
        val leftX = pagerStart(visiblePages)
        val dotsX = pagerDotsX(visiblePages)
        val dotSize = pagerDotSize()
        val rightX = pagerRightX(visiblePages)
        if (mouseY < buttonY || mouseY > buttonY + button) {
            return false
        }
        if (mouseX >= leftX && mouseX <= leftX + button) {
            page = maxOf(0, page - 1)
            return true
        }
        if (mouseX >= rightX && mouseX <= rightX + button) {
            page = minOf(pages - 1, page + 1)
            return true
        }
        val dotPad = maxOf(3, Math.round(4.0F * uiScale))
        for (i in 0 until visiblePages) {
            val dotX = dotsX + (i * step)
            if (mouseX >= dotX - dotPad && mouseX <= dotX + dotSize + dotPad) {
                page = start + i
                return true
            }
        }
        return false
    }

    protected override fun mouseClickMove(
        mouseX: Int,
        mouseY: Int,
        clickedMouseButton: Int,
        timeSinceLastClick: Long,
    ) {
        val slider = draggedSlider
        if (slider != null && !settingsClosing) {
            val slide = Math.round((1.0F - settingsProgress) * 16.0F * uiScale)
            SettingsList.dragScaled(
                slider, draggedSliderX, draggedSliderWidth,
                mouseX - slide, draggedSliderScale,
            )
        }
    }

    protected override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        if (draggedSlider != null) {
            draggedSlider = null
            Dirty.mark()
        }
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel == 0) {
            return
        }
        val scaledWidth = Render2D.scaledWidth()
        val scaledHeight = Render2D.scaledHeight()
        val mouseX = (Mouse.getEventX() * scaledWidth) / maxOf(1, mc.displayWidth)
        val mouseY = scaledHeight -
            ((Mouse.getEventY() * scaledHeight) / maxOf(1, mc.displayHeight)) - 1
        measure()
        if (!inside(mouseX, mouseY)) {
            return
        }
        val direction = if (wheel > 0) -1 else 1
        if (settingsFor != null) {
            val height = (settingRowHeight * settingRows.size) + settingsInset() + 3
            val max = maxOf(0.0F, (height - contentH()).toFloat())
            val step = maxOf(8.0F, settingRowHeight * 3.0F)
            settingsScroll = maxOf(0.0F, minOf(max, settingsScroll + (direction * step)))
            return
        }
        if (pageCount() > 1) {
            page = maxOf(0, minOf(pageCount() - 1, page + direction))
        }
    }

    protected override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (editingText != null) {
            // The field owns the keyboard until Return or Esc commits it.
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_ESCAPE) {
                commitText()
            } else {
                textEditor.keyTyped(typedChar, keyCode)
            }
            return
        }
        val capture = captureKeyFor
        if (capture != null) {
            capture.setKey(if (keyCode == Keyboard.KEY_ESCAPE) 0 else keyCode)
            captureKeyFor = null
            return
        }
        if (searchActive) {
            if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_RETURN) {
                searchActive = false
                return
            }
            if (search.keyTyped(typedChar, keyCode)) {
                visible = null
                page = 0
                return
            }
        }
        val keybinds = Client.get().keybinds()
        if (keyCode == Keyboard.KEY_ESCAPE && settingsFor != null) {
            settingsClosing = true
            return
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            // Esc closes the panel; the menu's own key steps back to the menu,
            // so Right Shift is one key that walks out through the screen that
            // opened this one instead of dropping straight to the game.
            close()
            return
        }
        if (keyCode == keybinds.clickGuiKeyCode()) {
            save()
            UiScreen.minecraft().displayGuiScreen(NebulaMenuScreen())
            return
        }
        super.keyTyped(typedChar, keyCode)
    }

    private fun inside(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= panelX && mouseX <= panelX + panelW &&
            mouseY >= panelY && mouseY <= panelY + panelH
    }

    private fun save() {
        searchActive = false
        Dirty.mark()
        Client.get().config().flush()
    }

    private fun close() {
        if (closing) {
            return
        }
        save()
        closing = true
    }

    override fun onGuiClosed() {
        Dirty.mark()
        Client.get().config().flush()
    }

    /* ------------------------------------------------------------------ */

    private class Card(
        val module: Module,
        val title: String,
        lines: Array<String>,
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int,
        uiScale: Float,
    ) {
        var groupSize = 0
        var groupName = ""
        var range = ""
        val line1 = lines[0]
        val line2 = lines[1]
        var hover = 0.0F
        var enabled = if (module.isEnabled()) 1.0F else 0.0F
        var appear = 0.0F
        val switchWidth = maxOf(12, Math.round(50.0F * uiScale))
        val switchHeight = maxOf(8, Math.round(26.0F * uiScale))
        val gearSize = maxOf(7, Math.round(20.0F * uiScale))
        val switchX = x + width - Math.round(14 * uiScale) - switchWidth
        private val gap = maxOf(6, Math.round(13 * uiScale))
        val gearX = switchX - gap - gearSize
        val favoriteX = gearX - gap - gearSize
        val switchY = y + (height - switchHeight) / 2
        val gearY = y + (height - gearSize) / 2
        val favoriteY = gearY

        fun favoriteContains(mouseX: Int, mouseY: Int): Boolean {
            return mouseX in (favoriteX - 3)..(favoriteX + gearSize + 3) &&
                mouseY in (favoriteY - 3)..(favoriteY + gearSize + 3)
        }

        fun contains(mouseX: Int, mouseY: Int): Boolean {
            return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height
        }

        fun switchContains(mouseX: Int, mouseY: Int): Boolean {
            val insetX = maxOf(2, switchWidth / 10)
            val insetY = maxOf(2, switchHeight / 5)
            return mouseX >= switchX - insetX && mouseX <= switchX + switchWidth + insetX &&
                mouseY >= switchY - insetY && mouseY <= switchY + switchHeight + insetY
        }

        fun gearContains(mouseX: Int, mouseY: Int): Boolean {
            val inset = maxOf(2, gearSize / 5)
            return mouseX >= gearX - inset && mouseX <= gearX + gearSize + inset &&
                mouseY >= gearY - inset && mouseY <= gearY + gearSize + inset
        }
    }

    private class Nav(val category: Category?, val y: Int, val favorites: Boolean = false)

    private class Row(val setting: Setting, val y: Int)

    private companion object {
        private const val DESIGN_WIDTH = 1160
        private const val DESIGN_HEIGHT = 590

        private val TABS = arrayOf("Modules", "Settings", "Visuals", "Profiles")
        private val TAB_ICONS = arrayOf("modules", "gear", "visual", "bookmark")
        private val CATEGORIES = Category.entries.toTypedArray()
    }
}
