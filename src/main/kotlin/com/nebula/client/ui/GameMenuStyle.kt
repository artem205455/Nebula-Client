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

    fun register() {
        Events.on(ScreenBackground.Pre::class.java) { e ->
            val screen = e.screen()
            if (applies(screen)) {
                val inWorld = Minecraft.getMinecraft().theWorld != null
                val tint = Colors.mix(Colors.BG, Colors.accent(), 0.15F)
                Render2D.gradient(0, 0, screen.width, screen.height,
                    Colors.alpha(tint, if (inWorld) 145 else 255),
                    Colors.alpha(Colors.BG, if (inWorld) 214 else 255))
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
        }
        Events.on(ScreenDraw.Post::class.java) { e ->
            val screen = e.screen()
            val list = screen.buttonList
            if (applies(screen)) {
                when (screen) {
                    is GuiSelectWorld -> listChrome(screen, "selectWorld.title", screen.height - 64)
                    is GuiMultiplayer -> listChrome(screen, "multiplayer.title", screen.height - 64)
                    is GuiOptions -> header(screen, "options.title", 26)
                    is GuiIngameMenu -> header(screen, "menu.game", 40)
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

    private class Skin(val original: GuiButton) : GuiButton(original.id, 0, 0, "") {
        override fun drawButton(mc: Minecraft, mouseX: Int, mouseY: Int) {
            val b = original
            if (!b.visible) return
            val x = b.xPosition
            val y = b.yPosition
            val over = b.mousePressed(mc, mouseX, mouseY)
            b.hovered = over
            Render2D.panel(x, y, b.width, b.height, 7,
                if (over) Colors.SURFACE_HOVER else Colors.SURFACE,
                if (over) Colors.accentSoft() else Colors.LINE)
            val w = maxOf(1, b.width - 6)
            val text = b.displayString
            val scale = (w.toFloat() / Fonts.width(text).coerceAtLeast(1)).coerceIn(0.52F, 0.78F)
            Fonts.centeredScaled(Fonts.truncateScaled(text, w, scale), x + b.width / 2,
                y + ((b.height - Fonts.HEIGHT * scale) / 2).toInt() + 1,
                if (b.enabled) Colors.TEXT else Colors.alpha(Colors.DIM, 145), false, scale)
        }
    }
}
