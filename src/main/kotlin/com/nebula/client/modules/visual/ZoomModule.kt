package com.nebula.client.modules.visual

import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting
import net.minecraft.client.Minecraft

/**
 * Narrow the field of view while the module key is held.
 *
 * It only changes `fovSetting` for as long as the key is down and puts the
 * previous value back on release, including when the module is switched off in
 * the middle of a hold. Nothing is written to disk, so a crash cannot leave the
 * game at the wrong FOV — the value lives in memory until the game saves
 * options, and the module re-applies it from the config on the next launch.
 */
class ZoomModule : Module(
    "zoom", "Zoom", Category.VISUAL,
    "Hold the module key to narrow the field of view.",
) {

    private val amount = add(Setting.Num("amount", "Zoom", 3.0, 1.5, 8.0, 0.5))

    private var originalFov = -1.0F

    init {
        // The one module whose key is the point: it acts while the key is held,
        // so its bind belongs in its settings where a player looks for it.
        addKeyBinding(0)
    }

    override fun usesHoldKey(): Boolean {
        return true
    }

    override fun onKeyHeld(held: Boolean) {
        val mc = Minecraft.getMinecraft()
        if (held) {
            if (originalFov < 0.0F) {
                originalFov = mc.gameSettings.fovSetting
            }
            mc.gameSettings.fovSetting = originalFov / amount.float
        } else {
            release()
        }
    }

    override fun onDisable() {
        release()
    }

    private fun release() {
        if (originalFov >= 0.0F) {
            Minecraft.getMinecraft().gameSettings.fovSetting = originalFov
            originalFov = -1.0F
        }
    }
}
