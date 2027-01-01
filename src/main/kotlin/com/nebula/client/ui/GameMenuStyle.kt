package com.nebula.client.ui

import com.nebula.client.core.Client
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import dev.xavier.stein.loader.api.event.Events
import dev.xavier.stein.loader.api.event.ScreenBackground
import dev.xavier.stein.loader.api.event.ScreenDraw
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiOptionButton
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiSelectWorld
import net.minecraft.client.gui.GuiMultiplayer
import net.minecraft.client.gui.GuiIngameMenu
import net.minecraft.client.gui.GuiOptions
import net.minecraft.client.resources.I18n
import net.minecraft.client.gui.inventory.GuiContainer

/** Substitute only the drawing of plain buttons. Input and identity stay with Minecraft. */
object GameMenuStyle {
    private val skins = java.util.IdentityHashMap<GuiButton, Skin>()
    private var current: GuiScreen? = null

    private fun applies(screen: GuiScreen) = screen !is UiScreen &&
        screen !is GuiContainer && screen.javaClass.packageName == GuiScreen::class.java.packageName &&
        Client.get().config().interfaceSettings().skinMenus()

    private const val EDIT_HUD = 48193
    private const val CONTAINER_BRAND = 48194

    fun register() {
        Events.on(dev.xavier.stein.loader.api.event.ScreenInit.Post::class.java) { e ->
            val screen = e.screen()
            if (screen is GuiContainer && screen.width >= 250) {
                e.buttons().add(ContainerBrand(screen.width - 86, screen.height - 22))
            }
            if (screen is GuiIngameMenu) {
                val menu = e.buttons()
                val options = menu.firstOrNull { it.id == 0 }
                if (options != null && menu.none { it.id == EDIT_HUD }) {
                    val y = options.yPosition - 24
                    if (menu.none { it.visible && it.yPosition < y + 20 && it.yPosition + it.height > y }) {
                        menu.add(GuiButton(EDIT_HUD, screen.width / 2 - 100, y, 200, 20, "HUD Editor"))
                    }
                }
            }
        }
        Events.on(dev.xavier.stein.loader.api.event.ScreenAction.Pre::class.java) { e ->
            if (e.screen() is GuiContainer && e.button().id == CONTAINER_BRAND) {
                e.cancel()
                Minecraft.getMinecraft().displayGuiScreen(com.nebula.client.clickgui.ClickGuiScreen(e.screen()))
            }
            if (e.screen() is GuiIngameMenu && e.button().id == EDIT_HUD) {
                e.cancel()
                Minecraft.getMinecraft().displayGuiScreen(com.nebula.client.hud.HudEditorScreen())
            }
        }
        Events.on(ScreenBackground.Pre::class.java) { e ->
            val screen = e.screen()
            if (screen is GuiIngameMenu && applies(screen)) {
                e.cancel()
                return@on
            }
            if (applies(screen)) {
                ScreenBackdrop.draw(screen.width, screen.height, Minecraft.getMinecraft().theWorld != null)
                e.cancel()
            }
        }
        Events.on(ScreenDraw.Pre::class.java) { e ->
            val screen = e.screen()
            if (current !== screen) {
                skins.clear()
                current = screen
            }
            if (applies(screen)) {
                val list = screen.buttonList
                for (i in list.indices) {
                    val b = list[i]
                    if (b.javaClass == GuiButton::class.java || b.javaClass == GuiOptionButton::class.java) {
                        list[i] = skins.getOrPut(b) { Skin(b) }
                    }
                }
            }
            if (screen is GuiIngameMenu && applies(screen)) {
                val mc = Minecraft.getMinecraft()
                ScreenBackdrop.draw(screen.width, screen.height, mc.theWorld != null)
                val size = 36F * screen.width / mc.displayWidth.coerceAtLeast(1)
                com.nebula.client.rendering.BrandMark.draw((screen.width - size) / 2F,
                    screen.height * 0.14F, size)
                for (button in screen.buttonList) button.drawButton(mc, e.mouseX(), e.mouseY())
                e.cancel()
            }
        }
        Events.on(ScreenDraw.Post::class.java) { e ->
            val screen = e.screen()
            val list = screen.buttonList
            if (applies(screen)) {
                when (screen) {
                    is GuiSelectWorld -> listChrome(screen, "selectWorld.title", screen.height - 64)
                    is GuiMultiplayer -> listChrome(screen, "multiplayer.title", screen.height - 64)
                    is GuiOptions -> header(screen, "options.title", 26)
                }
            }
            for (i in list.indices) {
                val skin = list[i] as? Skin ?: continue
                list[i] = skin.original
                if (screen is GuiSelectWorld || screen is GuiMultiplayer) {
                    skin.drawButton(Minecraft.getMinecraft(), e.mouseX(), e.mouseY())
                }
            }
        }
    }

    private fun listChrome(screen: GuiScreen, title: String, bottom: Int) {
        header(screen, title, 32)
        Render2D.rect(0, bottom, screen.width, screen.height - bottom, Colors.BG)
        Render2D.hairline(0, bottom, screen.width)
    }

    private fun header(screen: GuiScreen, title: String, height: Int) {
        Render2D.rect(0, 0, screen.width, height, Colors.BG)
        Fonts.centeredScaled(I18n.format(title), screen.width / 2, (height - 18) / 2,
            Colors.TEXT, false, 1F)
        Render2D.hairline(0, height - 1, screen.width)
    }

    private class ContainerBrand(x: Int, y: Int) : GuiButton(CONTAINER_BRAND, x, y, 80, 16, "NebulaClient") {
        override fun drawButton(mc: Minecraft, mouseX: Int, mouseY: Int) {
            if (!visible) return
            val over = mouseX in xPosition until xPosition + width &&
                mouseY in yPosition until yPosition + height
            com.nebula.client.rendering.BrandMark.draw(xPosition.toFloat(), yPosition + 2F, 12F)
            Fonts.textScaled(displayString, xPosition + 16, yPosition + 3,
                if (over) Colors.accentSoft() else Colors.TEXT, true, 0.8F)
        }
    }

    private class Skin(val original: GuiButton) : GuiButton(original.id, 0, 0, "") {
        override fun drawButton(mc: Minecraft, mouseX: Int, mouseY: Int) {
            val b = original
            if (!b.visible) return
            val x = b.xPosition
            val y = b.yPosition
            val over = b.mousePressed(mc, mouseX, mouseY)
            b.hovered = over
            Render2D.panel(x, y, b.width, b.height, 4,
                if (!b.enabled) Colors.BG else if (over) Colors.SURFACE_HOVER else Colors.SURFACE,
                if (over) Colors.accentSoft() else Colors.LINE)
            val w = maxOf(1, b.width - 6)
            val text = b.displayString
            val scale = (w.toFloat() / Fonts.width(text).coerceAtLeast(1)).coerceIn(0.52F, 0.78F)
            Fonts.centeredScaled(Fonts.truncateScaled(text, w, scale), x + b.width / 2,
                y + ((b.height - Fonts.HEIGHT * scale) / 2).toInt(),
                if (b.enabled) Colors.TEXT else Colors.alpha(Colors.DIM, 145), false, scale)
        }
    }
}
