package com.nebula.client.config

import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import java.util.ArrayList
import java.util.Collections

/**
 * Interface preferences: HUD scale, whether HUD elements sit on a surface, text
 * shadows, the accent, the font, and whether screens animate.
 *
 * These belong to the client, not to a profile: switching a profile changes
 * what the client does, not how it looks while doing it. They are edited on the
 * client settings screen and stored in `settings.json` under `interface`.
 */
class InterfaceSettings {

    private val hudScale =
        Setting.Num("hudScale", "HUD scale", 1.0, 0.75, 2.0, 0.25)

    /**
     * Off by default: a HUD of plain text is the reference, and a plate behind
     * every element turned the HUD into a stack of boxes. The switch stays, so a
     * player who wants surfaces gets all of them from one place.
     */
    private val hudBackground =
        Setting.Bool("hudBackground", "HUD background", false)
    private val hudShadow =
        Setting.Bool("hudShadow", "Text shadow", true)
    private val accent =
        Setting.Option(
            "accent", "Accent",
            arrayOf("Nebula blue", "Deep blue", "Soft blue"),
        )
    private val animations =
        Setting.Bool("animations", "Animations", true)
    private val font =
        Setting.Option("font", "Font", arrayOf("Nebula font", "Minecraft font"))

    private val settings = ArrayList<Setting>()

    init {
        settings.add(hudScale)
        settings.add(hudBackground)
        settings.add(hudShadow)
        settings.add(accent)
        settings.add(font)
        settings.add(animations)

        accent.changed(Runnable { applyAccent() })
        font.changed(Runnable { applyFont() })
        applyAccent()
        applyFont()
    }

    fun getSettings(): List<Setting> {
        return Collections.unmodifiableList(settings)
    }

    fun getHudScale(): Float = hudScale.float

    fun isHudBackground(): Boolean = hudBackground.value

    fun isHudShadow(): Boolean = hudShadow.value

    fun isAnimating(): Boolean = animations.value

    /** Maps the three accent blues the installer defines onto the palette. */
    fun applyAccent() {
        val index = accent.index
        if (index == 1) {
            Colors.useAccent(Colors.ACCENT_DEEP)
        } else if (index == 2) {
            Colors.useAccent(Colors.ACCENT_SOFT)
        } else {
            Colors.useAccent(Colors.ACCENT_BLUE)
        }
    }

    /**
     * Selects the chosen face for every screen and the HUD.
     *
     * Applied on start from the file and again on every change, so the face a
     * player picks is the face the next frame draws — not one that needs a
     * restart.
     */
    fun applyFont() {
        Fonts.useNebula(font.index == 0)
    }
}
