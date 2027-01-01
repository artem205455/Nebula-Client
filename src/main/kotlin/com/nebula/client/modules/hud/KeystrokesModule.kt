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
 * Key labels use individual surfaces and ease towards their pressed colour.
 * Size, spacing and which keys appear remain configurable.
 *
 * The click rate comes from the client's one shared counter, so this element
 * and the CPS element can never disagree about how many clicks there were.
 */
class KeystrokesModule : HudModule(
    "keystrokes", "Keystrokes", "Movement keys and mouse buttons, live.", 12, 89,
) {

    private val wasd = add(Setting.Bool("wasd", "Movement keys", true))
    private val size = add(Setting.Num("size", "Key size", 21.0, 18.0, 32.0, 1.0))
    private val spacing = add(Setting.Num("spacing", "Spacing", 3.0, 2.0, 8.0, 1.0))
    private val mouse = add(Setting.Bool("mouse", "Mouse buttons", true))
    private val spaceBar = add(Setting.Bool("spaceBar", "Spacebar line", true))
    private val barLength = add(Setting.Num("barLength", "Spacebar width %", 46.0, 20.0, 80.0, 2.0))
    private val jump = add(Setting.Bool("jump", "Space", true))
    private val sneak = add(Setting.Bool("sneak", "Sneak key", false))
    private val radius = add(Setting.Num("radius", "Corner radius", 7.0, 0.0, 10.0, 1.0))
    private val opacity = add(Setting.Num("alpha", "Key opacity %", 64.0, 0.0, 100.0, 1.0))
    private val speed = add(Setting.Num("speed", "Response", 16.0, 4.0, 36.0, 1.0))
    private val outline = add(Setting.Bool("outline", "Outline", false))
    private val normal = tint("rest", "Key fill", 0)
    private val rainbowPressed = add(Setting.Bool("rainbowPressed", "RGB pressed fill", false))
    private val active = tint("pressed", "Pressed fill", 1)
    private val ink = tint("ink", "Key text", 2)
    val display = add(Setting.Option("display", "CPS display",
        arrayOf("Disabled", "Integrated", "Separate", "Both"), 1))
    private val suffix = add(Setting.Bool("suffix", "CPS suffix", true))
    private val digits = add(Setting.Num("digits", "CPS size %", 66.0, 50.0, 110.0, 2.0))
    private val offset = add(Setting.Num("offset", "CPS gap", 1.0, 0.0, 6.0, 1.0))
    private val label = add(Setting.Bool("label", "Mouse labels", true))
    val leftCps = add(Setting.Bool("leftCps", "LMB counter", true))
    val rightCps = add(Setting.Bool("rightCps", "RMB counter", true))
    private val leftInk = tint("leftInk", "LMB digits", 3)
    private val rightInk = tint("rightInk", "RMB digits", 3)
    private fun tint(id: String, name: String, default: Int): Pair<Setting.Option, HudColor> {
        val option = add(Setting.Option(id, name,
            arrayOf("Night", "Accent", "Snow", "Ice", "Mint", "Amber", "Rose", "Custom"), default))
        val custom = HudColor("${id}Hex", name, "#A684FF")
        add(custom.setting)
        return option to custom
    }
    private fun color(palette: Pair<Setting.Option, HudColor>) = when (palette.first.index) {
        0 -> Colors.BG
        1 -> Colors.accentStrong()
        2 -> Colors.TEXT
        3 -> 0xFFBEE6FF.toInt()
        4 -> 0xFFA0E7CA.toInt()
        5 -> 0xFFFFD598.toInt()
        7 -> palette.second.argb(Colors.accentStrong())
        else -> 0xFFFFABBD.toInt()
    }

    private val pressed = FloatArray(8)
    private val numbers = Array(101) { it.toString() }
    private val rates = Array(101) { "$it CPS" }
    private fun counter(n: Int) = if (suffix.value) rates.getOrNull(n) ?: "$n CPS" else numbers.getOrNull(n) ?: n.toString()
    private val integrated get() = display.index and 1 != 0
    fun applyMode(mode: Int) {
        display.index = mode
        if (integrated) {
            setEnabled(true)
            mouse.value = true
            if (!leftCps.value && !rightCps.value) {
                leftCps.value = true
                rightCps.value = true
            }
        }
        Client.get().modules().byId("cps")?.setEnabled(mode >= 2)
    }

    init {
        display.changed { if (!syncing) applyMode(display.index) }
    }

    private var syncing = false
    fun syncSeparate(on: Boolean) {
        syncing = true
        try { display.index = (display.index and 1) + if (on) 2 else 0 }
        finally { syncing = false }
    }

    private fun cell(): Int = size.int
    private fun gap(): Int = spacing.int
    fun mouseTop() = if (wasd.value) 2 * (cell() + gap()) else 0
    fun mouseHeight(): Int {
        if (!mouse.value) return 0
        val lines = integrated && label.value && (leftCps.value || rightCps.value)
        return if (lines) maxOf(cell(), 19 + offset.int + Math.round(Fonts.HEIGHT * digits.float / 100F)) else cell()
    }
    fun split() = (getWidth() - gap()) / 2
    fun buttonAt(x: Int, y: Int): Int {
        if (x !in 0 until getWidth() || y !in mouseTop() until mouseTop() + mouseHeight()) return -1
        return when {
            x < split() -> 0
            x >= split() + gap() -> 1
            else -> -1
        }
    }

    fun hit(x: Int, y: Int): Boolean {
        if (x !in 0 until getWidth() || y !in 0 until getHeight()) return false
        val row = cell() + gap()
        if (y < mouseTop()) return y % row < cell() && x % row < cell() && (y >= row || x / row == 1)
        if (buttonAt(x, y) >= 0) return true
        val after = y - mouseTop() - if (mouse.value) mouseHeight() + gap() else 0
        return after >= 0 && after % row < cell()
    }

    override fun usesHudPlate() = false
    override fun getWidth() = if (getHeight() == 0) 0 else 3 * cell() + 2 * gap()
    override fun getHeight(): Int {
        val row = cell() + gap()
        return maxOf(0, mouseTop() + (if (mouse.value) mouseHeight() + gap() else 0) +
            (if (jump.value) row else 0) + (if (sneak.value) row else 0) - gap())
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
            val left = if (integrated && leftCps.value) counter(clicks.count(MouseClicks.LEFT)) else null
            val right = if (integrated && rightCps.value) counter(clicks.count(MouseClicks.RIGHT)) else null
            box(x, cursorY, wide, "LMB", 4, isDown(mc, mc.gameSettings.keyBindAttack), left)
            box(x + wide + gap, cursorY, getWidth() - wide - gap, "RMB", 5,
                isDown(mc, mc.gameSettings.keyBindUseItem), right)
            cursorY += mouseHeight() + gap
        }

        if (jump.value) {
            val binding = mc.gameSettings.keyBindJump
            box(x, cursorY, getWidth(), if (binding.keyCode == 57) "SPACE" else KeyNames.label(binding.keyCode), 6, isDown(mc, binding))
            cursorY += row
        }
        if (sneak.value) {
            val binding = mc.gameSettings.keyBindSneak
            box(x, cursorY, getWidth(), KeyNames.label(binding.keyCode), 7, isDown(mc, binding))
        }
    }

    private fun box(
        x: Int, y: Int, width: Int, label: String, index: Int, down: Boolean, detail: String? = null,
    ) {
        val height = if (index == 4 || index == 5) mouseHeight() else cell()
        val amount: Float
        if (Client.get().config().interfaceSettings().isAnimating()) {
            pressed[index] = Animations.approach(
                pressed[index], if (down) 1.0F else 0.0F,
                speed.float, Animations.frameDelta(),
            )
            amount = pressed[index]
        } else {
            pressed[index] = if (down) 1.0F else 0.0F
            amount = pressed[index]
        }
        val fill = Colors.alpha(Colors.mix(color(normal), if (rainbowPressed.value && amount > 0F) cpsRainbow() else color(active), amount), Math.round(opacity.float * 2.55F))
        val r = minOf(radius.int, width / 2, height / 2)
        if (outline.value) Render2D.panel(x, y, width, height, r, fill, Colors.alpha(color(ink), 105))
        else Render2D.rounded(x, y, width, height, r, fill)

        val center = x + width / 2
        if (index == 6 && spaceBar.value) {
            val length = Math.round(width * barLength.float / 200F)
            Render2D.rounded(center - length, y + (height - 2) / 2, length * 2, 2, 1, color(ink))
            return
        }
        val showLabel = detail == null || this.label.value
        val nameScale = minOf(0.86F, (height - 2) / Fonts.HEIGHT.toFloat())
        val digitScale = if (detail == null) 0F else minOf(digits.float / 100F,
            (width - 4).toFloat() / maxOf(1, Fonts.width(detail)), (height - 2F) / Fonts.HEIGHT)
        val nameH = if (showLabel) Math.round(Fonts.HEIGHT * nameScale) else 0
        val gap = if (showLabel && detail != null) offset.int else 0
        val top = y + (height - nameH - gap - Math.round(Fonts.HEIGHT * digitScale)) / 2
        if (showLabel) {
            val fitted = Fonts.truncateScaled(label, width - 3, nameScale) ?: ""
            Fonts.centeredScaled(fitted, center, top, color(ink), shadow(), nameScale)
        }
        if (detail != null) Fonts.centeredScaled(detail, center, top + nameH + gap,
            color(if (index == 4) leftInk else rightInk), shadow(), digitScale)
    }

    private fun isDown(mc: Minecraft, binding: KeyBinding): Boolean {
        // A menu owns keyboard focus. Never show a movement key as held merely
        // because it was pressed while the player opened or typed in a GUI.
        return mc.currentScreen == null && binding.isKeyDown()
    }
}
