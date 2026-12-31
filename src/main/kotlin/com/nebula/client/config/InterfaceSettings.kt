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

    private val preset = Setting.Option("hudStyle", "HUD preset",
        arrayOf("Custom", "Minimal", "Nebula Signature", "Competitive", "Glass", "Classic", "Clean"))
    private val opacity = Setting.Num("plateOpacity", "HUD opacity", 82.0, 10.0, 100.0, 2.0)
    private val corners = Setting.Num("corners", "Corner radius", 12.0, 0.0, 20.0, 1.0)
    private val icons = Setting.Bool("hudIcons", "HUD icons", true)
    private val menus = Setting.Bool("menuSkin", "Game menu style", true)
    private val hudBackground =
        Setting.Bool("hudBackground", "HUD background", true)
    private val textColor = Setting.Option("textColor", "HUD text", arrayOf("Snow", "Accent", "Mint", "Amber"))
    private val textAlpha = Setting.Num("textAlpha", "Text opacity %", 100.0, 20.0, 100.0, 5.0)
    private val stroke = Setting.Bool("textStroke", "Thin text outline", false)
    private val hudShadow =
        Setting.Bool("hudShadow", "Text shadow", false)
    private val accent =
        Setting.Option(
            "accent", "Accent",
            arrayOf("Nebula Violet", "Deep Violet", "Soft Violet", "Iris", "Mint", "Rose"),
        )
    val menuOpacity = Setting.Num("menuOpacity", "Menu opacity %", 85.0, 55.0, 100.0, 1.0)
    val menuShade = Setting.Num("menuShade", "Scene dimming %", 12.0, 0.0, 80.0, 2.0)
    val menuProfile = Setting.Bool("menuProfile", "Profile caption", true)
    val menuPosition = Setting.Option("menuSide", "Menu side", arrayOf("Left", "Right"))
    val menuLogo = Setting.Num("menuLogo", "Logo size %", 95.0, 55.0, 100.0, 5.0)
    val menuScale = Setting.Num("menuScale", "Nebula interface scale", 100.0, 75.0, 150.0, 5.0)
    val hudRadius = Setting.Num("hudRadius", "HUD corner radius", 8.0, 0.0, 12.0, 1.0)
    val hudRail = Setting.Bool("hudRail", "Accent edge", false)
    private val animations =
        Setting.Bool("animations", "Animations", true)
    private val font =
        Setting.Option("font", "Font", arrayOf("Nebula font", "Minecraft font"))

    private val settings = ArrayList<Setting>()

    init {
        settings.add(preset)
        settings.add(hudScale)
        settings.add(hudBackground)
        settings.add(opacity)
        settings.add(icons)
        settings.add(menuScale)
        settings.add(corners)
        settings.add(menus)
        settings.add(hudShadow)
        settings.add(textColor)
        settings.add(textAlpha)
        settings.add(stroke)
        settings.add(accent)
        settings.add(font)
        settings.addAll(listOf(hudRadius, hudRail, menuPosition, menuOpacity, menuShade, menuProfile, menuLogo))
        settings.add(animations)

        corners.changed(Runnable { applyAccent() })
        accent.changed(Runnable { applyAccent() })
        font.changed(Runnable { applyFont() })
        applyAccent()
        applyFont()
    }

    fun getSettings(): List<Setting> {
        return Collections.unmodifiableList(settings)
    }

    fun getHudScale(): Float = hudScale.float

    fun isHudBackground(): Boolean = if (preset.index == 0) hudBackground.value else preset.index != 1

    fun hudInk(base: Int) = Colors.alpha(when (textColor.index) {
        1 -> Colors.accentSoft()
        2 -> 0xFFB2F7D4.toInt()
        3 -> 0xFFFFD598.toInt()
        else -> base
    }, Math.round(textAlpha.float * 2.55F))
    fun hudStroke() = stroke.value
    fun isHudShadow(): Boolean = hudShadow.value

    fun isAnimating(): Boolean = animations.value

    fun plateRadius() = hudRadius.int

    fun plateAlpha() = when (preset.index) {
        2 -> 218
        3 -> 235
        4 -> 126
        5 -> 170
        6 -> 195
        else -> customAlpha()
    }

    private fun customAlpha() = (opacity.float * 2.55F).toInt()
    fun hudIcons() = when (preset.index) {
        0 -> icons.value
        2, 4, 6 -> true
        else -> false
    }
    fun customHud() = preset.index == 0
    fun skinMenus() = menus.value

    internal fun paletteIndex(): Int = accent.index

    internal fun useSharedPalette(index: Int) {
        accent.index = index
    }

    fun applyAccent() {
        Colors.radius = corners.float.toInt()
        Colors.useAccent(when (accent.index) {
            1 -> Colors.ACCENT_DEEP
            2 -> Colors.ACCENT_SOFT
            3 -> 0xFF987BFF.toInt()
            4 -> 0xFF23C6AA.toInt()
            5 -> 0xFFF5739A.toInt()
            else -> Colors.ACCENT_BLUE
        })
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
