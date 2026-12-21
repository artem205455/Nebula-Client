package com.nebula.client.ui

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

/**
 * Nebula's main menu. The left side is the product overview; the right side
 * keeps the familiar Minecraft actions in one compact, predictable column.
 * Every button opens a real screen: Singleplayer, Multiplayer, Options and
 * Quit Game are the game's own, Profiles and Client are the client's, and Mods
 * opens the Stein Loader panel where it lists the loaded mods.
 */
class NebulaMainMenu : UiScreen(null) {

    protected override fun build(buttons: MutableList<NebulaButton>) {
        val actualWidth = minOf(BUTTON_WIDTH, maxOf(120, width - (MARGIN * 2)))
        val buttonHeight = if (height < 360) 19 else if (height < 460) 21 else BUTTON_HEIGHT
        val gap = if (height < 360) 4 else if (height < 460) 5 else GAP
        val x = maxOf(MARGIN, width - actualWidth - MARGIN)
        val count = 7
        val totalHeight = (count * buttonHeight) + ((count - 1) * gap)
        var y = maxOf(66, height - 12 - totalHeight)
        if (y + totalHeight > height - 12) {
            y = maxOf(42, height - 12 - totalHeight)
        }

        buttons.add(
            NebulaButton("SINGLEPLAYER", Runnable {
                UiScreen.minecraft().displayGuiScreen(GuiSelectWorld(this))
            }).at(x, y, actualWidth).height(buttonHeight).primary(),
        )
        y += buttonHeight + gap
        buttons.add(
            NebulaButton("MULTIPLAYER", Runnable {
                UiScreen.minecraft().displayGuiScreen(GuiMultiplayer(this))
            }).at(x, y, actualWidth).height(buttonHeight),
        )
        y += buttonHeight + gap
        buttons.add(
            NebulaButton("PROFILES", Runnable {
                UiScreen.minecraft().displayGuiScreen(ProfilesScreen(this))
            }).at(x, y, actualWidth).height(buttonHeight),
        )
        y += buttonHeight + gap
        buttons.add(
            NebulaButton("CLIENT", Runnable {
                UiScreen.minecraft().displayGuiScreen(SettingsScreen(this))
            }).at(x, y, actualWidth).height(buttonHeight),
        )
        y += buttonHeight + gap
        buttons.add(
            NebulaButton("OPTIONS", Runnable {
                UiScreen.minecraft().displayGuiScreen(
                    GuiOptions(this, UiScreen.minecraft().gameSettings),
                )
            }).at(x, y, actualWidth).height(buttonHeight),
        )
        y += buttonHeight + gap
        buttons.add(
            NebulaButton("MODS", Runnable { Panel.open(this) })
                .at(x, y, actualWidth).height(buttonHeight),
        )
        y += buttonHeight + gap
        buttons.add(
            NebulaButton("QUIT GAME", Runnable { UiScreen.minecraft().shutdown() })
                .at(x, y, actualWidth).height(buttonHeight),
        )
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val dt = frameDelta()
        drawBackdrop()

        val brandX = MARGIN
        val brandY = 22
        BrandMark.draw(brandX.toFloat(), brandY.toFloat(), 42.0F)
        Fonts.text("NEBULA", brandX + 54, brandY + 5, Colors.TEXT, false)
        Render2D.gradient(
            brandX + 54, brandY + 19, 48, 2, Colors.accent(), Colors.accentStrong(),
        )
        Fonts.label("MINECRAFT 1.8.9  /  STEIN", brandX + 54, brandY + 29, Colors.DIM)

        if (width >= 620 && height >= 360) {
            drawOverview()
        } else {
            Fonts.label("NEBULA CLIENT", MARGIN, height - 24, Colors.DIM)
        }

        for (button in buttons) {
            button.draw(mouseX, mouseY, dt)
        }
    }

    private fun drawOverview() {
        val rightEdge = maxOf(190, width - BUTTON_WIDTH - MARGIN - 18)
        val panelX = MARGIN
        val panelY = 96
        val panelWidth = maxOf(120, rightEdge - panelX)
        val panelHeight = maxOf(150, height - panelY - 24)

        Render2D.panel(panelX, panelY, panelWidth, panelHeight, 6, Colors.PANEL, Colors.LINE)

        val innerX = panelX + 18
        var y = panelY + 20
        Fonts.label("WELCOME BACK", innerX, y, Colors.DIM)
        y += 19
        Fonts.text("Your Minecraft.", innerX, y, Colors.TEXT, false)
        y += 15
        Fonts.text("Your Nebula.", innerX, y, Colors.accentSoft(), false)

        y += 30
        Render2D.rect(innerX, y, maxOf(70, panelWidth - 36), 1, Colors.LINE)
        y += 16

        val client = Client.get()
        val profile = client.profiles().getActiveName()
        Fonts.label("ACTIVE PROFILE", innerX, y, Colors.DIM)
        y += 13
        Fonts.text(
            Fonts.truncate(profile, maxOf(70, panelWidth - 42)),
            innerX, y, Colors.TEXT, false,
        )

        y += 25
        Fonts.label("CLIENT MODULES", innerX, y, Colors.DIM)
        y += 13
        val moduleCount = client.modules().all().size
        var enabledCount = 0
        for (module in client.modules().all()) {
            if (module.isEnabled()) {
                enabledCount++
            }
        }
        Fonts.text("$enabledCount / $moduleCount enabled", innerX, y, Colors.TEXT, false)

        y += 25
        Fonts.label("CONTROLS", innerX, y, Colors.DIM)
        y += 13
        val keys = client.keybinds()
        val clickGui = keys.clickGuiKeyName()
        val hudEditor = keys.hudEditorKeyName()
        Fonts.text("Menu  $clickGui", innerX, y, Colors.TEXT, false)
        y += 12
        Fonts.text("HUD editor  $hudEditor", innerX, y, Colors.DIM, false)

        Fonts.label(
            "NEBULA CLIENT  ·  " + Brand.VERSION, innerX,
            panelY + panelHeight - 18, Colors.DIM,
        )
    }

    protected override fun keyTyped(typedChar: Char, keyCode: Int) {
        // The main menu is the root screen and has no parent to return to.
    }

    private companion object {
        private const val BUTTON_WIDTH = 172
        private const val BUTTON_HEIGHT = 24
        private const val GAP = 6
        private const val MARGIN = 26
    }
}
