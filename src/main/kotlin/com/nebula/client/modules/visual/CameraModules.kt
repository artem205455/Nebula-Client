package com.nebula.client.modules.visual

import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting
import dev.xavier.stein.loader.api.event.Events
import dev.xavier.stein.loader.api.event.FovFactor
import dev.xavier.stein.loader.api.event.HandDraw
import net.minecraft.client.Minecraft

class SteadyViewModule : Module(
    "steadyview", "Steady FOV", Category.VISUAL,
    "Reduce field-of-view changes when sprinting or using items.",
) {
    private val motion = add(Setting.Num("motion", "FOV response (%)", 25.0, 0.0, 100.0, 5.0))

    init {
        Events.on(FovFactor::class.java) { event ->
            if (isEnabled()) event.factor(1F + (event.factor() - 1F) * motion.float / 100F)
        }
    }
}

class CleanViewModule : Module(
    "cleanview", "Clean view", Category.VISUAL,
    "Hide your own first-person hand for screenshots and recordings.",
) {
    private val emptyOnly = add(Setting.Bool("emptyOnly", "Only with empty hand", false))

    init {
        Events.on(HandDraw::class.java) { event ->
            val player = Minecraft.getMinecraft().thePlayer
            if (isEnabled() && player != null && (!emptyOnly.value || player.heldItem == null)) {
                event.cancel()
            }
        }
    }
}
