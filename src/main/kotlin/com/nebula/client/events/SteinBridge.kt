package com.nebula.client.events

import com.nebula.client.rendering.Animations
import com.nebula.client.ui.NebulaMainMenu
import dev.xavier.stein.loader.api.Render
import dev.xavier.stein.loader.api.event.ChatReceived
import dev.xavier.stein.loader.api.event.ClientTick
import dev.xavier.stein.loader.api.event.Events
import dev.xavier.stein.loader.api.event.HudDraw
import dev.xavier.stein.loader.api.event.ScreenOpen
import net.minecraft.client.gui.GuiMainMenu

/**
 * The only class that listens to Stein Loader directly.
 *
 * It translates the four Loader events the client needs into the client's own
 * events, so nothing else in the codebase imports
 * `dev.xavier.stein.loader.api.event`. If the Loader's event contract
 * changes, this file changes alone.
 *
 * The bridge is registered from [com.nebula.client.core.Client] after the
 * client is assembled and before the game's first tick: a listener registered
 * earlier would post into a half-built client.
 */
class SteinBridge(private val bus: EventBus) {

    private var ticks = 0

    fun register() {
        com.nebula.client.ui.GameMenuStyle.register()
        Events.on(dev.xavier.stein.loader.api.event.GameStopping::class.java) {
            com.nebula.client.rendering.InterfaceFont.release()
        }
        Events.on(ClientTick.End::class.java) {
            // A null screen outside a world is resolved to the vanilla title after ScreenOpen.
            val mc = net.minecraft.client.Minecraft.getMinecraft()
            if (mc.currentScreen?.javaClass == GuiMainMenu::class.java) {
                mc.displayGuiScreen(NebulaMainMenu())
            }
            bus.post(GameTickEvent(++ticks))
        }

        // Above the game's HUD, before any screen: the same point the old
        // Forge overlay event had, so a ClickGUI still draws over the HUD.
        Events.on(HudDraw.Top::class.java) {
            // One sample per rendered HUD frame, even when F1 hides the HUD:
            // animations and the frame clock must keep moving.
            Animations.frame()
            bus.post(Render2DEvent(Render.guiWidth(), Render.guiHeight()))
        }

        Events.on(ChatReceived::class.java) { e ->
            val message = e.message()
            if (message != null) {
                val translated = bus.post(ChatEvent(message))
                if (translated != null && translated.message != message) {
                    e.message(translated.message)
                }
            }
        }

        // Replaces the vanilla main menu with the client's own. ScreenOpen is
        // cancellable in the Loader, but the screen setter is the value the game
        // goes on to display; it is ignored when it is already ours, so this
        // cannot recurse.
        Events.on(ScreenOpen::class.java) { e ->
            val target = e.screen()
            if (target != null && target.javaClass == GuiMainMenu::class.java) {
                e.screen(NebulaMainMenu())
            }
        }
    }
}
