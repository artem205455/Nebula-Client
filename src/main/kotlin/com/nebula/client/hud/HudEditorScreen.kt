package com.nebula.client.hud

import com.nebula.client.core.Client
import com.nebula.client.core.Dirty
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.hud.KeystrokesModule
import com.nebula.client.modules.hud.CpsModule
import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.Glyphs
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

/** A canvas-based HUD editor with an element rail and a property inspector. */
class HudEditorScreen : GuiScreen() {

    private var selected: HudModule? = null
    private var firstElement = 0
    private var dragging: HudModule? = null
    private var draggingRow: String? = null
    private var grabX = 0.0F
    private var grabY = 0.0F
    private var resizing = false
    private var fade = 0.0F
    private var closing = false

    override fun initGui() {
        fade = 0.0F
        firstElement = firstElement.coerceIn(0, maxFirstElement())
    }

    override fun doesGuiPauseGame(): Boolean {
        return false
    }

    private fun hudScale(): Float {
        return Client.get().hud().scale()
    }

    private fun screenX(module: HudModule): Int {
        return HudPlacement.toScreen(module.getX(), hudScale())
    }

    private fun screenY(module: HudModule): Int {
        return HudPlacement.toScreen(module.getY(), hudScale())
    }

    private fun screenWidth(module: HudModule): Int {
        return Math.round(module.getWidth() * module.getScale() * hudScale())
    }

    private fun screenHeight(module: HudModule): Int {
        return Math.round(module.getHeight() * module.getScale() * hudScale())
    }

    private fun railWidth(): Int {
        return maxOf(100, minOf(RAIL_WIDTH, (width - 190) / 2))
    }

    private fun panelWidth(): Int {
        return maxOf(150, minOf(PANEL_WIDTH, width - railWidth() - 54))
    }

    private fun buttonWidth(): Int {
        return maxOf(56, minOf(BUTTON_WIDTH, (width - 52) / 4))
    }

    private fun buttonTotal(): Int {
        return (buttonWidth() * 4) + (BUTTON_GAP * 3)
    }

    private fun propertyX(): Int {
        return maxOf(RAIL_X + railWidth() + 12, width - panelWidth() - 14)
    }

    private fun propertyY(): Int {
        return RAIL_Y
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val dt = if (Client.get().config().interfaceSettings().isAnimating()) {
            Animations.screenDelta()
        } else {
            1.0F
        }
        fade = Animations.approach(
            fade, if (closing) 0.0F else 1.0F,
            1.0F / Animations.FADE, dt,
        )
        if (closing && fade <= 0.01F) {
            mc.displayGuiScreen(null)
            return
        }

        Render2D.push()
        try {
            Render2D.rect(
                0, 0, width, height,
                Colors.alpha(Colors.BG, Math.round(0xB8 * fade)),
            )
            drawCanvasGrid()
            Client.get().hud().drawAll()
            if (canvasOnly) drawSelection()
            if (guideX >= 0) Render2D.rect(guideX, 0, 1, height, Colors.accentSoft())
            if (guideY >= 0) Render2D.rect(0, guideY, width, 1, Colors.accentSoft())
            if (dragging is CpsModule) {
                val keys = keys()
                val target = dropTarget(mouseX, mouseY)
                if (target >= 0) {
                    val k = keys.getScale() * hudScale()
                    val w = Math.round(keys.split() * k)
                    val x = screenX(keys) + if (target == 0) 0 else screenWidth(keys) - w
                    val y = screenY(keys) + Math.round(keys.mouseTop() * k)
                    Render2D.outline(x, y, w, Math.round(keys.mouseHeight() * k), Colors.accentSoft())
                    Fonts.centeredScaled(if (target == 0) "Attach to LMB" else "Attach to RMB",
                        width / 2, 14, Colors.TEXT, true, 0.92F)
                }
            } else if (selected is KeystrokesModule && keys().display.index and 1 != 0 && canvasOnly) {
                Fonts.centeredScaled("D   Detach CPS", width / 2, 14, Colors.TEXT, true, 0.9F)
            }
            if (canvasOnly) {
                if (undo.isNotEmpty() || redo.isNotEmpty()) {
                    historyButton(width - 121, "Undo", undo.isNotEmpty(), mouseX, mouseY)
                    historyButton(width - 63, "Redo", redo.isNotEmpty(), mouseX, mouseY)
                }
                val x = width / 2 - 94
                val y = height - 58
                val over = mouseX in x..(x + 188) && mouseY in y..(y + 40)
                Render2D.panel(x, y, 188, 40, 3, if (over) Colors.SURFACE_HOVER else Colors.PANEL, Colors.LINE)
                Fonts.centeredScaled("Edit layout    [Tab]", width / 2, y + 5, Colors.TEXT, false, 0.88F)
                val current = selected
                val hint = if (current != null && current.isEnabled()) {
                    "X " + current.getX() + "    Y " + current.getY() + "    " +
                        Math.round(current.getScale() * 100F) + "%"
                } else "Drag to move  ·  Scroll to resize"
                Fonts.centeredScaled(hint, width / 2, y + 21, Colors.DIM, false, 0.71F)
                return
            }
            drawHeader()
            drawElementRail()
            if (selected != null) drawProperties(mouseX, mouseY)
            drawFooter(mouseX, mouseY)
        } finally {
            Render2D.pop()
        }
    }

    private var canvasOnly = true

    private fun historyButton(x: Int, label: String, enabled: Boolean, mx: Int, my: Int) {
        val hover = enabled && mx in x until x + 53 && my in 10 until 34
        Render2D.panel(x, 10, 53, 24, 6, if (hover) Colors.SURFACE_HOVER else Colors.PANEL, Colors.LINE)
        Fonts.centeredScaled(label, x + 26, 15, if (enabled) Colors.TEXT else Colors.DIM, false, 0.85F)
    }

    private fun drawHeader() {
        Render2D.panel(14, 14, width - 28, 40, 8, Colors.PANEL, Colors.LINE)
        Glyphs.draw("hud", 26, 24, 20, Colors.accentSoft())
        Fonts.textScaled("HUD EDITOR", 62, 22, Colors.TEXT, false, 1.25F)
        val current = selected
        Fonts.textScaled(
            if (current == null) {
                "Tab  ·  Full canvas"
            } else {
                current.getName() + "  ·  Tab for canvas"
            },
            62, 37, Colors.DIM, false, 0.78F,
        )
        Fonts.rightScaled("Esc", width - 28, 28, Colors.DIM, false, 0.86F)
    }

    private fun drawCanvasGrid() {
        val left = if (canvasOnly) 0 else RAIL_X + railWidth() + 18
        val right = if (canvasOnly || selected == null) width else width - panelWidth() - 18
        val top = if (canvasOnly) 0 else 64
        val bottom = if (canvasOnly) height else height - 64
        if (right <= left || bottom <= top) {
            return
        }
        val colour = Colors.alpha(Colors.LINE, 0x16)
        Render2D.rect(width / 2, top, 1, bottom - top, Colors.alpha(Colors.accentSoft(), 65))
        Render2D.rect(left, height / 2, right - left, 1, Colors.alpha(Colors.accentSoft(), 65))
        var x = left
        while (x < right) {
            Render2D.rect(x, top, 1, bottom - top, colour)
            x += 32
        }
        var y = top
        while (y < bottom) {
            Render2D.rect(left, y, right - left, 1, colour)
            y += 32
        }
    }

    private fun drawElementRail() {
        val elements = Client.get().modules().hud()
        val panelHeight = 42 + elementRows() * RAIL_ROW
        Render2D.panel(
            RAIL_X, RAIL_Y, railWidth(), panelHeight, 8,
            Colors.PANEL, Colors.LINE,
        )
        Fonts.textScaled(
            "HUD ELEMENTS", RAIL_X + 14, RAIL_Y + 10,
            Colors.DIM, false, 1.0F,
        )

        val end = minOf(elements.size, firstElement + elementRows())
        for (i in firstElement until end) {
            val module = elements[i]
            val y = rowY(i - firstElement)
            val active = module == selected
            if (active) {
                Render2D.rounded(
                    RAIL_X + 6, y, railWidth() - 12, RAIL_ROW - 2,
                    5, Colors.SURFACE_HOVER,
                )
                Render2D.rect(RAIL_X + 6, y + 4, 2, RAIL_ROW - 10, Colors.accent())
            }
            val colour = if (active) {
                Colors.TEXT
            } else {
                if (module.isEnabled()) Colors.DIM else Colors.alpha(Colors.DIM, 0x88)
            }
            Fonts.textScaled(
                Fonts.truncateScaled(
                    module.getName(), maxOf(1, railWidth() - 60), 1.05F,
                ),
                RAIL_X + 16, y + 6, colour, false, 1.05F,
            )
            switchPill(
                RAIL_X + railWidth() - 42, y + 6,
                if (module.isEnabled()) 1.0F else 0.0F,
            )
        }
    }

    private fun elementRows(): Int = maxOf(1, (height - RAIL_Y - 96) / RAIL_ROW)

    private fun maxFirstElement(): Int = maxOf(0, Client.get().modules().hud().size - elementRows())

    private fun rowY(index: Int): Int {
        return RAIL_Y + 38 + (index * RAIL_ROW)
    }

    private fun drawSelection() {
        val elements = Client.get().modules().hud()
        for (module in elements) {
            if (!module.isEnabled()) {
                continue
            }
            val active = module == selected
            val x = screenX(module)
            val y = screenY(module)
            val w = screenWidth(module)
            val h = screenHeight(module)
            val border = if (active) Colors.accent() else Colors.alpha(Colors.LINE, 0xCC)
            val padding = if (module.usesHudPlate() && Client.get().config().interfaceSettings().isHudBackground()) {
                Math.round(HudManager.padding() * module.getScale() * hudScale())
            } else {
                0
            }
            Render2D.outline(
                x - padding - 1, y - padding - 1,
                w + padding * 2 + 2, h + padding * 2 + 2, border,
            )
            if (active) {
                Render2D.rounded(
                    x + w - (HANDLE / 2), y + h - (HANDLE / 2),
                    HANDLE, HANDLE, 3, Colors.accentSoft(),
                )
            }
        }
    }

    private fun drawProperties(mouseX: Int, mouseY: Int) {
        val x = propertyX()
        val y = propertyY()
        val panelHeight = PANEL_HEADER + (ROWS.size * PANEL_ROW) + 14
        Render2D.panel(x, y, panelWidth(), panelHeight, 8, Colors.PANEL, Colors.LINE)
        Fonts.textScaled(
            "POSITION & SCALE", x + 14, y + 10,
            Colors.DIM, false, 1.0F,
        )
        for (i in ROWS.indices) {
            drawPropertyRow(
                i, x + 14, y + PANEL_HEADER + (i * PANEL_ROW),
                panelWidth() - 28, mouseX, mouseY,
            )
        }
    }

    private fun drawPropertyRow(
        index: Int,
        x: Int,
        y: Int,
        rowWidth: Int,
        mouseX: Int,
        mouseY: Int,
    ) {
        val fraction = fraction(index)
        val value = valueLabel(index)
        Fonts.textScaled(ROWS[index], x, y + 4, Colors.DIM, false, 1.0F)
        val trackX = x + 62
        val trackWidth = rowWidth - 62 - 52
        val over = mouseX >= trackX && mouseX <= trackX + trackWidth &&
            mouseY >= y && mouseY <= y + PANEL_ROW
        Render2D.rounded(trackX, y + 14, trackWidth, 4, 2, Colors.LINE)
        val filled = maxOf(2, (trackWidth * fraction).toInt())
        Render2D.rounded(trackX, y + 14, filled, 4, 2, Colors.accent())
        if (over || ROWS[index] == draggingRow) {
            Render2D.rounded(
                trackX + filled - 5, y + 9, 10, 14, 5,
                if (ROWS[index] == draggingRow) Colors.accentSoft() else Colors.TEXT,
            )
        }
        Fonts.rightScaled(value, x + rowWidth, y + 4, Colors.TEXT, false, 1.0F)
    }

    private fun fraction(index: Int): Float {
        val current = selected ?: return 0.0F
        if (index == 0) {
            return current.getX().toFloat() / maxX()
        }
        if (index == 1) {
            return current.getY().toFloat() / maxY()
        }
        return (current.getScale() - HudModule.MIN_SCALE) /
            (HudModule.MAX_SCALE - HudModule.MIN_SCALE)
    }

    private fun valueLabel(index: Int): String {
        val current = selected ?: return ""
        if (index == 0) {
            return current.getX().toString()
        }
        if (index == 1) {
            return current.getY().toString()
        }
        return Math.round(current.getScale() * 100.0F).toString() + "%"
    }

    private fun maxX(): Float {
        val current = selected ?: return 1.0F
        return maxOf(
            2.0F,
            (Render2D.scaledWidth() / hudScale()) -
                current.getScaledWidth() - HudManager.padding(),
        )
    }

    private fun maxY(): Float {
        val current = selected ?: return 1.0F
        return maxOf(
            2.0F,
            (Render2D.scaledHeight() / hudScale()) -
                current.getScaledHeight() - HudManager.padding(),
        )
    }

    private fun applyRow(index: Int, fraction: Float) {
        val current = selected ?: return
        if (index < 0) {
            return
        }
        val bounded = maxOf(0.0F, minOf(1.0F, fraction))
        if (index == 0) {
            current.setX(Math.round(bounded * maxX()))
        } else if (index == 1) {
            current.setY(Math.round(bounded * maxY()))
        } else {
            current.setScale(
                HudModule.MIN_SCALE +
                    ((HudModule.MAX_SCALE - HudModule.MIN_SCALE) * bounded),
            )
        }
        Client.get().hud().clamp(current)
    }

    private fun propertyRow(mouseX: Int, mouseY: Int): Int {
        if (selected == null) {
            return -1
        }
        val x = propertyX()
        val y = propertyY()
        if (mouseX < x || mouseX > x + panelWidth() ||
            mouseY < y + PANEL_HEADER ||
            mouseY > y + PANEL_HEADER + (ROWS.size * PANEL_ROW)
        ) {
            return -1
        }
        return (mouseY - y - PANEL_HEADER) / PANEL_ROW
    }

    private fun propertyFraction(row: Int, mouseX: Int): Float {
        val x = propertyX() + 14 + 62
        val trackWidth = panelWidth() - 28 - 62 - 52
        return if (trackWidth <= 0) 0.0F else (mouseX - x).toFloat() / trackWidth
    }

    private fun drawFooter(mouseX: Int, mouseY: Int) {
        if (width >= 600) {
            Fonts.textScaled(
                "DRAG  MOVE     CORNER  RESIZE     ARROWS  PRECISE POSITION",
                RAIL_X, height - 48, Colors.DIM, false, 1.0F,
            )
        }
        val buttonWidth = buttonWidth()
        val total = buttonTotal()
        val x = width - total - 14
        val y = height - BUTTON_HEIGHT - 12
        button("RESET", x, y, mouseX, mouseY, false)
        button("SCALE", x + buttonWidth + BUTTON_GAP, y, mouseX, mouseY, false)
        button("DEFAULTS", x + ((buttonWidth + BUTTON_GAP) * 2), y, mouseX, mouseY, false)
        button("DONE", x + ((buttonWidth + BUTTON_GAP) * 3), y, mouseX, mouseY, true)
    }

    private fun button(
        label: String,
        x: Int,
        y: Int,
        mouseX: Int,
        mouseY: Int,
        primary: Boolean,
    ) {
        val buttonWidth = buttonWidth()
        val over = mouseX >= x && mouseX <= x + buttonWidth &&
            mouseY >= y && mouseY <= y + BUTTON_HEIGHT
        if (primary) {
            Render2D.panel(
                x, y, buttonWidth, BUTTON_HEIGHT, 6,
                if (over) Colors.accent() else Colors.accentStrong(), Colors.accentSoft(),
            )
        } else {
            Render2D.panel(
                x, y, buttonWidth, BUTTON_HEIGHT, 6,
                if (over) Colors.SURFACE_HOVER else Colors.SURFACE,
                if (over) Colors.alpha(Colors.accent(), 0x88) else Colors.LINE,
            )
        }
        Fonts.centeredScaled(
            label, x + (buttonWidth / 2), y + 6,
            if (primary) 0xFFFFFFFF.toInt() else (if (over) Colors.TEXT else Colors.DIM),
            false, 1.0F,
        )
    }

    private fun switchPill(x: Int, y: Int, value: Float) {
        Render2D.panel(
            x, y, 28, 14, 7,
            Colors.mix(Colors.SURFACE, Colors.accent(), value),
            Colors.mix(Colors.LINE, Colors.accentSoft(), value),
        )
        Render2D.rounded(
            x + 2 + Math.round(value * 12.0F), y + 2, 10, 10, 5,
            Colors.mix(Colors.DIM, 0xFFFFFFFF.toInt(), value),
        )
    }

    private fun railRow(mouseX: Int, mouseY: Int): Int {
        if (mouseX < RAIL_X || mouseX > RAIL_X + railWidth()) {
            return -1
        }
        val elements = Client.get().modules().hud()
        for (i in firstElement until minOf(elements.size, firstElement + elementRows())) {
            val y = rowY(i - firstElement)
            if (mouseY >= y && mouseY <= y + RAIL_ROW) {
                return i
            }
        }
        return -1
    }

    private fun hit(mouseX: Int, mouseY: Int): HudModule? {
        val elements = Client.get().modules().hud()
        for (i in elements.size - 1 downTo 0) {
            val module = elements[i]
            if (!module.isEnabled()) {
                continue
            }
            val x = screenX(module)
            val y = screenY(module)
            val scale = module.getScale() * hudScale()
            if (module == selected && onHandle(module, mouseX, mouseY)) return module
            val pad = if (module.usesHudPlate() && Client.get().config().interfaceSettings().isHudBackground())
                Math.round(HudManager.padding() * scale) else 0
            if (mouseX in x - pad until x + screenWidth(module) + pad &&
                mouseY in y - pad until y + screenHeight(module) + pad) {
                if (module is KeystrokesModule && !module.hit(((mouseX-x)/scale).toInt(), ((mouseY-y)/scale).toInt())) continue
                return module
            }
        }
        return null
    }

    private fun onHandle(module: HudModule, mouseX: Int, mouseY: Int): Boolean {
        val x = screenX(module) + screenWidth(module) - (HANDLE / 2)
        val y = screenY(module) + screenHeight(module) - (HANDLE / 2)
        return mouseX >= x - 2 && mouseX <= x + HANDLE + 2 &&
            mouseY >= y - 2 && mouseY <= y + HANDLE + 2
    }

    private fun keys() = Client.get().modules().byId("keystrokes") as KeystrokesModule
    private fun dropTarget(x: Int, y: Int): Int {
        val k = keys()
        if (!k.isEnabled()) return -1
        val factor = hudScale() * k.getScale()
        return k.buttonAt(kotlin.math.floor((x - screenX(k)) / factor).toInt(),
            kotlin.math.floor((y - screenY(k)) / factor).toInt())
    }

    private var guideX = -1
    private var guideY = -1
    private fun align(active: HudModule) {
        val x = screenX(active)
        val y = screenY(active)
        val w = screenWidth(active)
        val h = screenHeight(active)
        val scale = hudScale()
        var dx = 4
        var dy = 4
        fun matchX(origin: Int, target: Int) {
            if (kotlin.math.abs(target - origin) < kotlin.math.abs(dx)) {
                dx = target - origin
                guideX = target
            }
        }
        fun matchY(origin: Int, target: Int) {
            if (kotlin.math.abs(target - origin) < kotlin.math.abs(dy)) {
                dy = target - origin
                guideY = target
            }
        }
        matchX(x + w / 2, width / 2)
        matchY(y + h / 2, height / 2)
        for (other in Client.get().modules().hud()) {
            if (other == active || !other.isEnabled()) continue
            matchX(x, screenX(other))
            matchX(x + w, screenX(other) + screenWidth(other))
            matchY(y, screenY(other))
            matchY(y + h, screenY(other) + screenHeight(other))
        }
        if (guideX >= 0) active.setX(Math.round((x + dx) / scale))
        if (guideY >= 0) active.setY(Math.round((y + dy) / scale))
    }

    private data class Placement(val element: HudModule, val x: Int, val y: Int, val scale: Float,
        val display: Int, val left: Boolean, val right: Boolean)
    private val undo = ArrayDeque<List<Placement>>()
    private val redo = ArrayDeque<List<Placement>>()
    private var beforeDrag: List<Placement>? = null

    private fun snapshot() = Client.get().modules().hud().map {
        Placement(it, it.getX(), it.getY(), it.getScale(),
            if (it is KeystrokesModule) it.display.index else -1,
            it is KeystrokesModule && it.leftCps.value, it is KeystrokesModule && it.rightCps.value)
    }

    private fun remember(previous: List<Placement>) {
        if (previous == snapshot()) return
        if (undo.size >= 48) undo.removeFirst()
        undo.addLast(previous)
        redo.clear()
    }

    private fun restore(from: ArrayDeque<List<Placement>>, to: ArrayDeque<List<Placement>>) {
        val positions = from.removeLastOrNull() ?: return
        to.addLast(snapshot())
        for (p in positions) {
            if (p.element is KeystrokesModule && p.element.display.index != p.display) {
                p.element.applyMode(p.display)
                p.element.leftCps.value = p.left
                p.element.rightCps.value = p.right
            }
            p.element.setX(p.x)
            p.element.setY(p.y)
            p.element.setScale(p.scale)
            Client.get().hud().clamp(p.element)
        }
        save()
    }

    protected override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0) return
        if (canvasOnly && mouseY in 10 until 34 && (undo.isNotEmpty() || redo.isNotEmpty())) {
            if (mouseX in width - 121 until width - 68) return restore(undo, redo)
            if (mouseX in width - 63 until width - 10) return restore(redo, undo)
        }
        if (canvasOnly && mouseX in (width / 2 - 94)..(width / 2 + 94) &&
            mouseY in (height - 58)..(height - 18)) {
            canvasOnly = false
            return
        }
        beforeDrag = snapshot()
        if (!canvasOnly && clickButtons(mouseX, mouseY)) {
            return
        }

        val row = if (canvasOnly) -1 else propertyRow(mouseX, mouseY)
        if (row >= 0) {
            draggingRow = ROWS[row]
            applyRow(row, propertyFraction(row, mouseX))
            save()
            return
        }

        val rail = if (canvasOnly) -1 else railRow(mouseX, mouseY)
        if (rail >= 0) {
            val module = Client.get().modules().hud()[rail]
            if (mouseX >= RAIL_X + railWidth() - 48) {
                module.toggle()
                Dirty.mark()
                return
            }
            selected = module
            return
        }

        val under = hit(mouseX, mouseY)
        if (under == null) {
            selected = null
            return
        }
        selected = under
        if (onHandle(under, mouseX, mouseY)) {
            resizing = true
            dragging = null
            return
        }
        resizing = false
        dragging = under
        val hud = hudScale()
        grabX = HudPlacement.toHud(mouseX.toFloat(), hud) - under.getX()
        grabY = HudPlacement.toHud(mouseY.toFloat(), hud) - under.getY()
    }

    private fun clickButtons(mouseX: Int, mouseY: Int): Boolean {
        val buttonWidth = buttonWidth()
        val total = buttonTotal()
        val x = width - total - 14
        val y = height - BUTTON_HEIGHT - 12
        if (mouseY < y || mouseY > y + BUTTON_HEIGHT) {
            return false
        }
        if (mouseX >= x && mouseX <= x + buttonWidth) {
            val current = selected
            if (current != null) {
                current.resetPlacement()
                Client.get().hud().clamp(current)
            }
            save()
            return true
        }
        val scaleX = x + buttonWidth + BUTTON_GAP
        if (mouseX >= scaleX && mouseX <= scaleX + buttonWidth) {
            val current = selected
            if (current != null) {
                current.setScale(1.0F)
                Client.get().hud().clamp(current)
            }
            save()
            return true
        }
        val defaultsX = x + ((buttonWidth + BUTTON_GAP) * 2)
        if (mouseX >= defaultsX && mouseX <= defaultsX + buttonWidth) {
            val elements = Client.get().modules().hud()
            for (element in elements) {
                element.resetPlacement()
                element.resetSettings()
            }
            save()
            return true
        }
        val doneX = x + ((buttonWidth + BUTTON_GAP) * 3)
        if (mouseX >= doneX && mouseX <= doneX + buttonWidth) {
            save()
            closing = true
            return true
        }
        return false
    }

    protected override fun mouseClickMove(
        mouseX: Int,
        mouseY: Int,
        clickedMouseButton: Int,
        timeSinceLastClick: Long,
    ) {
        if (draggingRow != null) {
            val row = rowIndexOf(draggingRow)
            applyRow(row, propertyFraction(row, mouseX))
            return
        }
        if (dragging == null && !resizing) {
            return
        }
        val hud = hudScale()
        if (resizing) {
            val current = selected
            if (current == null) {
                resizing = false
                return
            }
            val elementWidth = maxOf(1.0F, current.getWidth().toFloat())
            current.setScale(
                (HudPlacement.toHud(mouseX.toFloat(), hud) - current.getX()) / elementWidth,
            )
            Client.get().hud().clamp(current)
            return
        }
        val active = dragging ?: return
        guideX = -1
        guideY = -1
        active.setX(Math.round(HudPlacement.toHud(mouseX.toFloat(), hud) - grabX))
        active.setY(Math.round(HudPlacement.toHud(mouseY.toFloat(), hud) - grabY))
        if (Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)) {
            active.setX(Math.round(active.getX() / 4F) * 4)
            active.setY(Math.round(active.getY() / 4F) * 4)
        } else if (!Keyboard.isKeyDown(Keyboard.KEY_LMENU)) align(active)
        Client.get().hud().clamp(active)
    }

    protected override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        guideX = -1
        guideY = -1
        if (dragging is CpsModule && dropTarget(mouseX, mouseY) >= 0) {
            val target = dropTarget(mouseX, mouseY)
            val k = keys()
            beforeDrag?.firstOrNull { it.element === dragging }?.let {
                it.element.setX(it.x)
                it.element.setY(it.y)
            }
            k.leftCps.value = target == 0
            k.rightCps.value = target == 1
            k.applyMode(1)
            selected = k
        }
        beforeDrag?.let { remember(it) }
        beforeDrag = null
        if (draggingRow != null) {
            draggingRow = null
            save()
            return
        }
        val active = dragging
        if (active == null && !resizing) {
            return
        }
        if (active != null) {
            Client.get().hud().clamp(active)
        }
        dragging = null
        resizing = false
        save()
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel == 0) return
        val mouseX = (Mouse.getEventX() * width) / maxOf(1, mc.displayWidth)
        val mouseY = height - ((Mouse.getEventY() * height) / maxOf(1, mc.displayHeight)) - 1
        if (!canvasOnly && mouseX in RAIL_X..(RAIL_X + railWidth()) &&
            mouseY in RAIL_Y until rowY(elementRows())) {
            firstElement = (firstElement + if (wheel < 0) 1 else -1).coerceIn(0, maxFirstElement())
            return
        }
        val current = hit(mouseX, mouseY) ?: return
        selected = current
        val previous = snapshot()
        current.setScale(current.getScale() + if (wheel > 0) 0.05F else -0.05F)
        Client.get().hud().clamp(current)
        remember(previous)
        save()
    }

    protected override fun keyTyped(typedChar: Char, keyCode: Int) {
        val current = selected
        if (keyCode == Keyboard.KEY_TAB && beforeDrag == null) {
            canvasOnly = !canvasOnly
            return
        }
        if (beforeDrag == null && (Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL))) {
            if (keyCode == Keyboard.KEY_Z) return restore(undo, redo)
            if (keyCode == Keyboard.KEY_Y) return restore(redo, undo)
        }
        val previous = snapshot()
        if (current is KeystrokesModule && dragging == null && keyCode == Keyboard.KEY_D &&
            current.display.index and 1 != 0) {
            current.applyMode(2)
            selected = Client.get().modules().byId("cps") as CpsModule
            remember(previous)
            save()
            return
        }
        if (current != null && dragging == null && arrow(current, keyCode)) {
            remember(previous)
            return
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            save()
            closing = true
        }
    }

    private fun arrow(module: HudModule, keyCode: Int): Boolean {
        val step = if (Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)) 5 else 1
        if (keyCode == Keyboard.KEY_LEFT) {
            module.setX(module.getX() - step)
        } else if (keyCode == Keyboard.KEY_RIGHT) {
            module.setX(module.getX() + step)
        } else if (keyCode == Keyboard.KEY_UP) {
            module.setY(module.getY() - step)
        } else if (keyCode == Keyboard.KEY_DOWN) {
            module.setY(module.getY() + step)
        } else {
            return false
        }
        Client.get().hud().clamp(module)
        Dirty.mark()
        return true
    }

    private fun save() {
        Dirty.mark()
        Client.get().config().flush()
    }

    override fun onGuiClosed() {
        save()
    }

    private fun rowIndexOf(name: String?): Int {
        for (i in ROWS.indices) {
            if (ROWS[i] == name) {
                return i
            }
        }
        return -1
    }

    private companion object {
        private const val RAIL_X = 14
        private const val RAIL_Y = 64
        private const val RAIL_WIDTH = 220
        private const val RAIL_ROW = 26
        private const val PANEL_WIDTH = 240
        private const val PANEL_HEADER = 30
        private const val PANEL_ROW = 36
        private const val HANDLE = 10
        private const val BUTTON_WIDTH = 88
        private const val BUTTON_HEIGHT = 28
        private const val BUTTON_GAP = 8
        private val ROWS = arrayOf("X", "Y", "SCALE")
    }
}
