package com.nebula.client.modules.hud

import com.nebula.client.core.Client
import com.nebula.client.core.KeyNames
import com.nebula.client.core.MouseClicks
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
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
    private val jump = add(Setting.Bool("jump", "Jump key", false))

    private val pressed = FloatArray(7)
    private fun cell(): Int = size.int
    private fun gap(): Int = spacing.int
    private fun mouseHeight() = cell() + if (cps.value) 10 else 0

    override fun usesHudPlate() = false

    override fun getWidth(): Int {
        if (!wasd.value && !mouse.value && !jump.value) return 0
        return cell() * 3 + gap() * 2
    }

    override fun getHeight(): Int {
        val rows = (if (wasd.value) 2 else 0) + (if (mouse.value) 1 else 0) +
            (if (jump.value) 1 else 0)
        return (if (wasd.value) cell() * 2 else 0) +
            (if (mouse.value) mouseHeight() else 0) + (if (jump.value) cell() else 0) +
            maxOf(0, rows - 1) * gap()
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
        val row = cell + gap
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
            val clicks = Client.get().clicks()
            val left = if (cps.value) "CPS " + clicks.count(MouseClicks.LEFT) else null
            val right = if (cps.value) "CPS " + clicks.count(MouseClicks.RIGHT) else null
            box(x, cursorY, wide, "LMB", 4, isDown(mc, mc.gameSettings.keyBindAttack), left)
            box(x + wide + gap, cursorY, getWidth() - wide - gap, "RMB", 5,
                isDown(mc, mc.gameSettings.keyBindUseItem), right)
            cursorY += mouseHeight() + gap
        }

        if (jump.value) {
            val binding = mc.gameSettings.keyBindJump
            box(x, cursorY, getWidth(), KeyNames.label(binding.keyCode), 6, isDown(mc, binding))
        }
    }

    private fun box(
        x: Int, y: Int, width: Int, label: String, index: Int, down: Boolean, detail: String? = null,
    ) {
        val height = if (detail != null) mouseHeight() else cell()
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
        val ink = Colors.mix(Colors.TEXT, 0xFFFFFFFF.toInt(), amount)
        Render2D.panel(x, y, width, height, minOf(Colors.radius, 6),
            Colors.mix(Colors.alpha(Colors.BG, 210), Colors.accentStrong(), amount),
            Colors.mix(Colors.LINE, Colors.accentSoft(), amount))
        val center = x + width / 2
        val labelScale = 0.86F
        val detailScale = 0.68F
        val labelHeight = Math.round(Fonts.HEIGHT * labelScale)
        val detailHeight = if (detail != null) Math.round(Fonts.HEIGHT * detailScale) + 2 else 0
        val top = y + (height - labelHeight - detailHeight) / 2
        val fitted = Fonts.truncateScaled(label, width - 4, labelScale) ?: ""
        Fonts.centeredScaled(fitted, center, top, ink, false, labelScale)
        if (detail != null) {
            val scale = minOf(detailScale, (width - 4).toFloat() / maxOf(1, Fonts.widthScaled(detail, 1F)))
            Fonts.centeredScaled(detail, center, top + labelHeight + 2,
                Colors.mix(Colors.DIM, Colors.TEXT, amount), false, scale)
        }
    }

    private fun isDown(mc: Minecraft, binding: KeyBinding): Boolean {
        // A menu owns keyboard focus. Never show a movement key as held merely
        // because it was pressed while the player opened or typed in a GUI.
        return mc.currentScreen == null && binding.isKeyDown()
    }
}
