package com.nebula.client.ui

import com.nebula.client.clickgui.ClickGuiScreen
import com.nebula.client.core.Brand
import com.nebula.client.core.Client
import com.nebula.client.rendering.BrandMark
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import dev.xavier.stein.loader.api.Panel
import net.minecraft.client.gui.GuiMultiplayer
import net.minecraft.client.gui.GuiOptions
import net.minecraft.client.gui.GuiSelectWorld

class NebulaMainMenu : UiScreen(null) {
    private var lane = 0
    private var start = 0
    override fun build(buttons: MutableList<NebulaButton>) {
        lane = (width * 0.36F).toInt().coerceIn(152, 226)
        val stride = ((height - 52) / 8).coerceIn(12, 32)
        start = (height - stride * 8 + 30) / 2
        fun action(label: String, col: Int, row: Int, open: () -> Unit): NebulaButton {
            val index = row * 2 + col
            return NebulaButton(label, Runnable { open() }).at(14, start + index * stride, lane - 28)
                .height(stride - 2).also(buttons::add)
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
        val heroWidth = maxOf(width.toFloat(), height * 1672F / 941F)
        val heroHeight = heroWidth * 941F / 1672F
        dev.xavier.stein.loader.api.Render.image("nebula:textures/highlands.png",
            (width - heroWidth) / 2, (height - heroHeight) / 2, heroWidth, heroHeight)
        Render2D.rect(0, 0, lane, height, Colors.alpha(Colors.BG, 235))
        val y = (start - 28) / 2
        BrandMark.draw(15F, y.toFloat(), 24F)
        Fonts.textScaled("Nebula", 46, y + 1, Colors.TEXT, false, 1.15F)
        for (button in buttons) button.draw(mouseX, mouseY, dt)
        val profile = Client.get().profiles().getActiveName()
        val line = Fonts.truncateScaled("1.8.9    /    " + profile, width - lane - 26, .82F)
        Render2D.gradient(lane, height - 42, width - lane, 42, Colors.alpha(Colors.BG, 0), Colors.alpha(Colors.BG, 208))
        Fonts.rightScaled(line, width - 14, height - 23, Colors.TEXT, false, .82F)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        // This is the root menu.
    }
}
