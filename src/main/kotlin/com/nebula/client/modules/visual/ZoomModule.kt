package com.nebula.client.modules.visual

import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting
import dev.xavier.stein.loader.api.event.Events
import dev.xavier.stein.loader.api.event.FovCompute

class ZoomModule : Module(
    "zoom", "Zoom", Category.VISUAL,
    "Magnify the world view with the assigned key.",
) {
    private val amount = add(Setting.Num("amount", "Magnification", 3.0, 1.5, 8.0, 0.5))
    private val behavior = add(Setting.Option("behavior", "Key behavior", arrayOf("Hold", "Toggle")))
    private var active = false

    init {
        addKeyBinding(0)
        behavior.changed(Runnable { active = false })
        Events.on(FovCompute::class.java) { event ->
            if (isEnabled() && active && event.useFovSetting()) {
                event.fov((event.fov() / amount.float).coerceAtLeast(1F))
            }
        }
    }

    override fun usesHoldKey() = true

    override fun onKeyHeld(held: Boolean) {
        if (behavior.index == 0) active = held else if (held) active = !active
    }

    override fun onDisable() { active = false }
}
