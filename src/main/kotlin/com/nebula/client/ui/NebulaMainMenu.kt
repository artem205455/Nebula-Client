package com.nebula.client.ui

import com.nebula.client.clickgui.ClickGuiScreen
import com.nebula.client.core.Brand
import com.nebula.client.core.Client
import com.nebula.client.rendering.BrandMark
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import dev.xavier.stein.loader.api.Panel
import dev.xavier.stein.loader.api.Render
import net.minecraft.client.gui.GuiMultiplayer
import net.minecraft.client.gui.GuiOptions
import net.minecraft.client.gui.GuiSelectWorld

class NebulaMainMenu : UiScreen(null) {
    private var left = 0
    private var top = 0
    private var deckWidth = 0
    private var deckHeight = 0
    private var artWidth = 0
    private var pad = 0

    override fun build(buttons: MutableList<NebulaButton>) {
        deckWidth = minOf(680, width - 24)
        deckHeight = minOf(278, height - 16)
        left = (width - deckWidth) / 2
        top = (height - deckHeight) / 2
        artWidth = if (deckWidth >= 462 && deckHeight >= 180) deckWidth * 39 / 100 else 0
        pad = if (deckWidth >= 340) 18 else 10
        val gap = if (deckHeight >= 190) 8 else 4
        val header = minOf(64, deckHeight / 3)
        val availableWidth = deckWidth - artWidth - pad * 2
        val cellWidth = (availableWidth - gap) / 2
        val buttonHeight = minOf(38, (deckHeight - header - pad - gap * 3) / 4)

        fun action(label: String, col: Int, row: Int, open: () -> Unit): NebulaButton {
            val x = left + artWidth + pad + col * (cellWidth + gap)
            val y = top + header + row * (buttonHeight + gap)
            val w = if (col == 0) cellWidth else availableWidth - cellWidth - gap
            return NebulaButton(label, Runnable { open() }).at(x, y, w)
                .height(buttonHeight).also(buttons::add)
        }

        action("Singleplayer", 0, 0) { mc.displayGuiScreen(GuiSelectWorld(this)) }.primary()
        action("Multiplayer", 1, 0) { mc.displayGuiScreen(GuiMultiplayer(this)) }
        action("Modules", 0, 1) { mc.displayGuiScreen(ClickGuiScreen(this)) }
        action("Profiles", 1, 1) { mc.displayGuiScreen(ProfilesScreen(this)) }
        action("Interface", 0, 2) { mc.displayGuiScreen(SettingsScreen(this)) }
        action("Options", 1, 2) { mc.displayGuiScreen(GuiOptions(this, mc.gameSettings)) }
        action("Loader mods", 0, 3) { Panel.open(this) }
        action("Quit game", 1, 3) { mc.shutdown() }
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val dt = frameDelta()
        drawBackdrop()
        Render2D.panel(left, top, deckWidth, deckHeight, 12, Colors.PANEL, Colors.LINE)
        if (artWidth > 0) drawArtwork()

        val title = if (artWidth > 0) "Play Minecraft" else "Nebula"
        val textX = left + artWidth + pad
        Fonts.textScaled(title, textX, top + 8, Colors.TEXT, false, if (deckHeight >= 190) 1.55F else 1.1F)
        if (deckHeight >= 156) {
            val info = if (artWidth > 0) "Minecraft 1.8.9  /  Stein" else "Minecraft 1.8.9  /  Nebula " + Brand.VERSION
            Fonts.textScaled(
                Fonts.truncateScaled(info, deckWidth - artWidth - pad * 2, 0.82F),
                textX, top + if (deckHeight >= 190) 37 else 28, Colors.DIM, false, 0.82F,
            )
        }
        for (button in buttons) button.draw(mouseX, mouseY, dt)
    }

    private fun drawArtwork() {
        val centerX = left + artWidth / 2F
        val centerY = top + deckHeight * 0.37F
        val radius = minOf(artWidth * 0.37F, deckHeight * 0.27F)
        Render2D.scissorStart(left + 2, top + 2, artWidth - 2, deckHeight - 4)
        try {
            Render2D.rounded(left + 3, top + 3, artWidth - 6, deckHeight - 6, Colors.radius, Colors.mix(Colors.BG, Colors.accent(), 0.09F))
            Render.circle(centerX, centerY, radius * 1.15F, Colors.alpha(Colors.accent(), 25))
            Render.ring(centerX, centerY, radius, 1F, 0x364D94CD)
            Render.ring(centerX, centerY, radius * 0.76F, 1F, 0x486BB4E3)
            Render.ring(centerX, centerY, radius * 0.52F, 1F, 0x25579DCE)
            Render.circle(centerX + radius * 0.87F, centerY - radius * 0.49F, 2F, Colors.accentSoft())
            val mark = radius * 1.15F
            BrandMark.draw(centerX - mark / 2, centerY - mark / 2, mark)
            val titleY = top + (deckHeight * 0.67F).toInt()
            Fonts.centeredScaled("NEBULA", centerX.toInt(), titleY, Colors.TEXT, false, 1.35F)
            val profile = Client.get().profiles().getActiveName()
            val summary = Fonts.truncateScaled("Profile: " + profile, artWidth - 16, 0.84F)
            Fonts.centeredScaled(summary, centerX.toInt(), titleY + 23, Colors.DIM, false, 0.84F)
            if (deckHeight >= 220) {
                Fonts.centeredScaled(Brand.VERSION, centerX.toInt(), top + deckHeight - 20, Colors.accentSoft(), false, 0.74F)
            }
        } finally {
            Render2D.scissorEnd()
        }
        Render2D.rect(left + artWidth, top + 1, 1, deckHeight - 2, Colors.LINE)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        // This is the root menu.
    }
}
