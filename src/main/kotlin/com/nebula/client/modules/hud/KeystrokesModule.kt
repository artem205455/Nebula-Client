package com.nebula.client.modules.hud

import com.nebula.client.core.Client
import com.nebula.client.core.KeyNames
import com.nebula.client.core.MouseClicks
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import net.minecraft.client.Minecraft
import net.minecraft.client.settings.KeyBinding

/**
 * WASD, the mouse buttons and the click rate, as one block of keys.
 *
 * Key labels share the HUD surface and ease towards their pressed colour.
 * Size, spacing and which keys appear remain configurable.
 *
 * The click rate comes from the client's one shared counter, so this element
 * and the CPS element can never disagree about how many clicks there were.
 */
class KeystrokesModule : HudModule(
    "keystrokes", "Keystrokes", "Movement keys and mouse buttons, live.", 16, 202,
) {

    private val wasd = add(Setting.Bool("wasd", "Movement keys", true))
    private val size = add(Setting.Num("size", "Key size", 24.0, 18.0, 32.0, 1.0))
    private val spacing = add(Setting.Num("spacing", "Spacing", 4.0, 2.0, 8.0, 1.0))
    private val mouse = add(Setting.Bool("mouse", "Mouse buttons", true))
    private val cps = add(Setting.Bool("cps", "Clicks per second", true))
    private val cpsMode =
        add(Setting.Option("cpsMode", "CPS display", arrayOf("Separate", "Total")))

    private val pressed = FloatArray(KEYS)

    private fun cell(): Int = size.int

    /** The spacing the player set; the gap no longer follows the key size on its own. */
    private fun gap(): Int = spacing.int

    private fun rowHeight(): Int = cell() + gap()

    /** One row for WASD and one for the mouse buttons, each switchable. */
    private fun rows(): Int = (if (wasd.value) 2 else 0) + (if (mouse.value) 1 else 0)

    override fun getWidth(): Int {
        val keysWidth = if (rows() > 0) (cell() * 3) + (gap() * 2) else 0
        // Reserve a stable two-digit CPS width. A changing counter must not
        // resize the HUD element and trigger layout movement every second.
        val measuredCps = if (cpsMode.index == 1) "CPS 99" else "LMB 99  RMB 99"
        val cpsWidth = if (cps.value) {
            maxOf(Fonts.widthScaled(measuredCps, 1.0F), Fonts.widthScaled(cpsText(), 1.0F))
        } else {
            0
        }
        return maxOf(keysWidth, cpsWidth)
    }

    override fun getHeight(): Int {
        val keyRows = rows()
        val keysHeight = if (keyRows > 0) {
            (keyRows * cell()) + ((keyRows - 1) * gap())
        } else {
            0
        }
        val cpsHeight = if (cps.value) {
            (if (keysHeight > 0) gap() else 0) + 18
        } else {
            0
        }
        return keysHeight + cpsHeight
    }

    override fun onDisable() {
        for (i in pressed.indices) {
            pressed[i] = 0.0F
        }
    }

    override fun renderHud(x: Int, y: Int) {
        val mc = Minecraft.getMinecraft()
        val cell = cell()
        val gap = gap()
        val row = rowHeight()
        val wide = ((cell * 3) + (gap * 2) - gap) / 2
        var cursorY = y

        if (wasd.value) {
            box(
                x + row, cursorY, cell,
                KeyNames.label(mc.gameSettings.keyBindForward.getKeyCode()), 0,
                isDown(mc, mc.gameSettings.keyBindForward),
            )
            box(
                x, cursorY + row, cell,
                KeyNames.label(mc.gameSettings.keyBindLeft.getKeyCode()), 1,
                isDown(mc, mc.gameSettings.keyBindLeft),
            )
            box(
                x + row, cursorY + row, cell,
                KeyNames.label(mc.gameSettings.keyBindBack.getKeyCode()), 2,
                isDown(mc, mc.gameSettings.keyBindBack),
            )
            box(
                x + (row * 2), cursorY + row, cell,
                KeyNames.label(mc.gameSettings.keyBindRight.getKeyCode()), 3,
                isDown(mc, mc.gameSettings.keyBindRight),
            )
            cursorY += row * 2
        }

        if (mouse.value) {
            box(x, cursorY, wide, "LMB", 4, isDown(mc, mc.gameSettings.keyBindAttack))
            box(
                x + wide + gap, cursorY, wide, "RMB", 5,
                isDown(mc, mc.gameSettings.keyBindUseItem),
            )
        }

        if (cps.value) {
            Fonts.textScaled(cpsText(), x, y + getHeight() - 18, Colors.DIM, shadow(), 1.0F)
        }
    }

    private fun cpsText(): String {
        if (cpsMode.index == 1) {
            return "CPS " + Client.get().clicks().total()
        }
        return "LMB " + Client.get().clicks().count(MouseClicks.LEFT) +
            "  RMB " + Client.get().clicks().count(MouseClicks.RIGHT)
    }

    private fun box(x: Int, y: Int, width: Int, label: String, index: Int, down: Boolean) {
        val cell = cell()
        val amount: Float
        if (Client.get().config().interfaceSettings().isAnimating()) {
            pressed[index] = Animations.approach(
                pressed[index], if (down) 1.0F else 0.0F,
                14.0F, Animations.frameDelta(),
            )
            amount = pressed[index]
        } else {
            pressed[index] = if (down) 1.0F else 0.0F
            amount = pressed[index]
        }
        com.nebula.client.rendering.Render2D.rounded(x, y, width, cell, minOf(Colors.radius, 6),
            Colors.mix(Colors.alpha(Colors.SURFACE, 180), Colors.accentStrong(), amount))
        Fonts.centeredScaled(
            label, x + (width / 2), y + ((cell - 16) / 2),
            Colors.mix(Colors.DIM, 0xFFFFFFFF.toInt(), amount), false, 1.0F,
        )
    }

    private fun isDown(mc: Minecraft, binding: KeyBinding): Boolean {
        // A menu owns keyboard focus. Never show a movement key as held merely
        // because it was pressed while the player opened or typed in a GUI.
        return mc.currentScreen == null && binding.isKeyDown()
    }

    private companion object {
        private const val KEYS = 6
    }
}
