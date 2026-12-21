package com.nebula.client.core

import org.lwjgl.input.Keyboard

/**
 * Compact labels for the key codes stored by Minecraft's KeyBinding objects.
 * LWJGL uses positive codes for keyboard keys and negative codes for mouse
 * buttons (button 0 is -100). Keeping this conversion in one place means HUD
 * labels always follow the configured binding instead of assuming WASD.
 */
object KeyNames {

    @JvmStatic
    fun label(code: Int): String {
        if (code == 0) {
            return "-"
        }
        if (code < 0) {
            val button = code + 100
            return if (button >= 0) "M" + (button + 1) else "?"
        }
        if (code == Keyboard.KEY_LSHIFT || code == Keyboard.KEY_RSHIFT) {
            return "SHF"
        }
        if (code == Keyboard.KEY_LCONTROL || code == Keyboard.KEY_RCONTROL) {
            return "CTL"
        }
        if (code == Keyboard.KEY_LMENU || code == Keyboard.KEY_RMENU) {
            return "ALT"
        }
        if (code == Keyboard.KEY_SPACE) {
            return "SPC"
        }
        if (code == Keyboard.KEY_UP) {
            return "UP"
        }
        if (code == Keyboard.KEY_DOWN) {
            return "DN"
        }
        if (code == Keyboard.KEY_LEFT) {
            return "LT"
        }
        if (code == Keyboard.KEY_RIGHT) {
            return "RT"
        }
        val name = Keyboard.getKeyName(code)
        if (name == null || name.isEmpty()) {
            return "?"
        }
        return if (name.length > 4) name.substring(0, 3) else name
    }
}
