package com.nebula.client.modules.utility

import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting
import dev.xavier.stein.loader.api.Keys
import dev.xavier.stein.loader.api.event.ClientTick
import dev.xavier.stein.loader.api.event.Events
import dev.xavier.stein.loader.api.event.KeyInput
import dev.xavier.stein.loader.api.event.WorldChanged
import net.minecraft.client.Minecraft
import net.minecraft.client.settings.KeyBinding

class SprintModule : Module(
    "sprint", "Toggle sprint", Category.UTILITY,
    "Press the vanilla sprint key to latch sprint, or use automatic mode.",
) {
    private val mode = add(Setting.Option("mode", "Sprint mode", arrayOf("Toggle", "Automatic")))
    private var latched = false
    private var injectedKey = 0

    init {
        Events.on(KeyInput.Post::class.java) { event ->
            val mc = Minecraft.getMinecraft()
            if (isEnabled() && mode.value == "Toggle" && mc.currentScreen == null &&
                mc.thePlayer != null && event.down() && !event.repeat() &&
                event.key() == mc.gameSettings.keyBindSprint.keyCode
            ) {
                latched = !latched
                if (!latched) mc.thePlayer?.isSprinting = false
            }
        }
        Events.on(ClientTick.Start::class.java) {
            release()
            val mc = Minecraft.getMinecraft()
            if (isEnabled() && (latched || mode.value == "Automatic") && mc.inGameHasFocus &&
                mc.currentScreen == null && mc.thePlayer != null
            ) {
                val key = mc.gameSettings.keyBindSprint.keyCode
                if (key in 1..255) {
                    injectedKey = key
                    KeyBinding.setKeyBindState(key, true)
                }
            }
        }
        Events.on(ClientTick.End::class.java) { release() }
        Events.on(WorldChanged::class.java) { reset() }
    }

    override fun onDisable() = reset()

    private fun reset() {
        latched = false
        release()
    }

    private fun release() {
        if (injectedKey != 0) {
            KeyBinding.setKeyBindState(injectedKey, Keys.isDown(injectedKey))
            injectedKey = 0
        }
    }
}
