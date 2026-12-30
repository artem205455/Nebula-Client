package com.nebula.client.ui

import com.nebula.client.clickgui.ClickGuiScreen
import com.nebula.client.core.Brand
import com.nebula.client.core.Client
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import dev.xavier.stein.loader.api.Panel
import net.minecraft.client.gui.GuiMultiplayer
import net.minecraft.client.gui.GuiOptions
import net.minecraft.client.gui.GuiSelectWorld

class NebulaMainMenu : UiScreen(null) {
    private var edge = 0
    private var lane = 0
    private var start = 0
    override fun build(buttons: MutableList<NebulaButton>) {
        lane = (width * 0.36F).toInt().coerceIn(152, 226)
        edge = if (Client.get().config().interfaceSettings().menuPosition.index == 0) 0 else width - lane
        val stride = ((height - 52) / 8).coerceIn(12, 32)
        start = (height - stride * 8 + 30) / 2
        fun action(label: String, col: Int, row: Int, open: () -> Unit): NebulaButton {
            val index = row * 2 + col
            return NebulaButton(label, Runnable { open() }).at(edge + 14, start + index * stride, lane - 28)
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
        drawBackdrop()
        val style = Client.get().config().interfaceSettings()
        val sceneX = if (edge == 0) lane else 0
        if (!LocalCover.draw(width, height)) {
            Fonts.centeredScaled("Minecraft", sceneX + (width - lane) / 2, height / 2 - 18,
                Colors.TEXT, false, minOf(1.7F, (width - lane - 12F) / Fonts.width("Minecraft")))
        }
        Render2D.rect(0, 0, width, height, Colors.alpha(Colors.BG, Math.round(style.menuShade.float * 2.55F)))
        Render2D.rect(edge, 0, lane, height, Colors.alpha(Colors.BG, Math.round(style.menuOpacity.float * 2.55F)))
        val size = minOf(56, start - 4).coerceAtLeast(8) * style.menuLogo.float / 100F
        com.nebula.client.rendering.BrandMark.draw(edge + (lane - size) / 2F, (start - size) / 2F, size)
        for (button in buttons) button.draw(mouseX, mouseY, dt)
        if (!style.menuProfile.value) return
        val profile = Client.get().profiles().getActiveName()
        val line = Fonts.truncateScaled("1.8.9    /    " + profile, width - lane - 26, .82F)
        Render2D.gradient(sceneX, height - 42, width - lane, 42, Colors.alpha(Colors.BG, 0), Colors.alpha(Colors.BG, 208))
        Fonts.rightScaled(line, sceneX + width - lane - 14, height - 23, Colors.TEXT, false, .82F)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        // This is the root menu.
    }
}
