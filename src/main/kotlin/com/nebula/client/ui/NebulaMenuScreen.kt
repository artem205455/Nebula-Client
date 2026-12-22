package com.nebula.client.ui

import com.nebula.client.clickgui.ClickGuiScreen
import com.nebula.client.core.Brand
import com.nebula.client.core.Client
import com.nebula.client.core.Dirty
import com.nebula.client.hud.HudEditorScreen
import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.BrandMark
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Glyphs
import com.nebula.client.rendering.Render2D
import org.lwjgl.input.Keyboard

/**
 * The compact Nebula menu, on Right Shift.
 *
 * Two ways in and nothing else: `Mods`, which opens the ClickGUI, and the
 * pencil, which opens the HUD editor. They are two functions because they are
 * two jobs — one changes what the client does, the other moves what it shows —
 * and folding either into the other would make the HUD editor a page of the
 * module menu again.
 *
 * It is the installer's window at a size that is a menu rather than a panel:
 * 236 px, the mark and the version at the top, two tiles, one hairline. The
 * game runs behind it, dimmed by a scrim, because it is an overlay on a match.
 */
class NebulaMenuScreen : UiScreen(null) {

    private val hover = FloatArray(2)

    private var panelX = 0
    private var panelY = 0
    private var panelWidth = 0
    private var panelHeight = 0

    protected override fun build(buttons: MutableList<NebulaButton>) {
        // The panel is its own layout: two tiles, drawn and clicked from the
        // same rectangles, so a click can never land somewhere the eye did not
        // see.
    }

    private fun measure() {
        panelWidth = minOf(PANEL_WIDTH, width - 16)
        panelHeight = minOf(PANEL_HEIGHT, height - 16)
        panelX = (width - panelWidth) / 2
        panelY = (height - panelHeight) / 2
    }

    private fun tileWidth(): Int {
        return (panelWidth - (PAD * 3)) / 2
    }

    private fun tileY(): Int {
        return panelY + HEADER
    }

    private fun firstTileX(): Int {
        return panelX + PAD
    }

    private fun secondTileX(): Int {
        return firstTileX() + tileWidth() + PAD
    }

    private fun insideTile(tileX: Int, mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= tileX && mouseX <= tileX + tileWidth() &&
            mouseY >= tileY() && mouseY <= tileY() + TILE_HEIGHT
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val dt = frameDelta()
        measure()

        Render2D.rect(0, 0, width, height, Colors.scrim(0xB0))
        Render2D.panel(
            panelX, panelY, panelWidth, panelHeight, RADIUS,
            Colors.PANEL, Colors.LINE,
        )

        BrandMark.draw((panelX + PAD).toFloat(), (panelY + 8).toFloat(), 18.0F)
        Fonts.text("NEBULA", panelX + PAD + 24, panelY + 9, Colors.TEXT, false)
        Render2D.rect(panelX + PAD + 24, panelY + 20, 28, 1, Colors.accent())
        Fonts.right(
            Brand.VERSION, (panelX + panelWidth) - PAD, panelY + 10, Colors.DIM, false,
        )

        tile(0, firstTileX(), "modules", "MODS", "All modules", mouseX, mouseY, dt)
        tile(1, secondTileX(), "pencil", "HUD", "Move and scale", mouseX, mouseY, dt)

        val keybinds = Client.get().keybinds()
        Fonts.text(
            Fonts.uppercase(keybinds.clickGuiKeyName()) + " CLOSES",
            panelX + PAD, (panelY + panelHeight) - 14, Colors.DIM, false,
        )
        Fonts.right(
            "ESC", (panelX + panelWidth) - PAD, (panelY + panelHeight) - 14,
            Colors.DIM, false,
        )
    }

    private fun tile(
        index: Int,
        x: Int,
        glyph: String,
        title: String,
        about: String,
        mouseX: Int,
        mouseY: Int,
        dt: Float,
    ) {
        val over = insideTile(x, mouseX, mouseY)
        hover[index] = Animations.approach(hover[index], if (over) 1.0F else 0.0F, 10.0F, dt)
        val surface = Colors.mix(Colors.SURFACE, Colors.SURFACE_HOVER, hover[index])
        val border = Colors.mix(Colors.LINE, Colors.alpha(Colors.accent(), 0x88), hover[index])
        Render2D.panel(x, tileY(), tileWidth(), TILE_HEIGHT, 9, surface, border)
        Glyphs.draw(
            glyph, x + 8, tileY() + 9,
            Colors.mix(Colors.DIM, Colors.accentSoft(), hover[index]),
        )
        Fonts.label(
            title, x + 26, tileY() + 9,
            Colors.mix(Colors.DIM, Colors.TEXT, hover[index]),
        )
        Fonts.text(
            Fonts.truncate(about, tileWidth() - 16), x + 8, tileY() + 25,
            Colors.DIM, false,
        )
    }

    protected override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0) {
            return
        }
        measure()
        if (insideTile(firstTileX(), mouseX, mouseY)) {
            save()
            UiScreen.minecraft().displayGuiScreen(ClickGuiScreen())
            return
        }
        if (insideTile(secondTileX(), mouseX, mouseY)) {
            save()
            UiScreen.minecraft().displayGuiScreen(HudEditorScreen())
            return
        }
        if (mouseX < panelX || mouseX > panelX + panelWidth ||
            mouseY < panelY || mouseY > panelY + panelHeight
        ) {
            save()
            UiScreen.minecraft().displayGuiScreen(null)
        }
    }

    protected override fun keyTyped(typedChar: Char, keyCode: Int) {
        val keybinds = Client.get().keybinds()
        if (keyCode == Keyboard.KEY_ESCAPE || keyCode == keybinds.clickGuiKeyCode()) {
            // Esc and the menu's own key both close it, which is what makes the
            // key a toggle rather than a one-way door.
            save()
            UiScreen.minecraft().displayGuiScreen(null)
        }
    }

    private fun save() {
        Dirty.mark()
        Client.get().config().flush()
    }

    override fun onGuiClosed() {
        save()
    }

    private companion object {
        private const val PANEL_WIDTH = 310
        private const val PANEL_HEIGHT = 126
        private const val PAD = 10
        private const val HEADER = 30
        private const val TILE_HEIGHT = 50
        private const val RADIUS = 12
    }
}
