package com.nebula.client.core

import com.nebula.client.hud.HudEditorScreen
import com.nebula.client.ui.NebulaMenuScreen
import dev.xavier.stein.loader.api.Keys
import net.minecraft.client.Minecraft
import org.lwjgl.input.Keyboard

/**
 * The two global key binds.
 *
 * They are real controls on the game's Controls screen, registered through
 * Stein's [Keys.bind] with the names and category from
 * `assets/nebula/lang/en_US.lang`. The Loader adds them to options.txt after
 * the game has read it and saves the player's choice there, so rebinding them
 * works the way every other key in the game does. The Loader requires the
 * registration after `GameStarted`; registering earlier would let the next
 * save overwrite the player's choice with the default.
 *
 * The key state is polled rather than read from a click counter: polling gives
 * an exact press/release edge, which is what "hold to edit the HUD" needs. A
 * screen owns the keyboard while it is open: no bind fires, but every key
 * still down is remembered as held. Without that, closing the menu with the
 * key that opened it would leave the key counted as a fresh press on the next
 * tick, and the menu would reopen behind itself.
 */
class Keybinds {

    private val held = HashSet<Int>()

    private var openClickGui: Keys.Binding? = null
    private var openHudEditor: Keys.Binding? = null

    fun register() {
        if (openClickGui != null) {
            return
        }
        openClickGui = Keys.bind(OPEN_MENU_NAME, Keys.KEY_RSHIFT, CATEGORY)
        openHudEditor = Keys.bind(OPEN_HUD_NAME, Keys.KEY_RCONTROL, CATEGORY)
    }

    fun poll() {
        val mc = Minecraft.getMinecraft()
        val gui = openClickGui ?: return
        val hud = openHudEditor ?: return
        if (mc.currentScreen != null) {
            synchronise(gui)
            synchronise(hud)
            return
        }
        if (pressed(gui)) {
            // Right Shift opens the compact menu, not the module list: the menu
            // is the one place with both ways in.
            mc.displayGuiScreen(NebulaMenuScreen())
        }
        if (pressed(hud)) {
            mc.displayGuiScreen(HudEditorScreen())
        }
    }

    /** Records the key's real state while a screen owns the keyboard. */
    private fun synchronise(binding: Keys.Binding) {
        val code = binding.key()
        if (code <= 0) {
            return
        }
        if (binding.isDown()) {
            held.add(code)
        } else {
            held.remove(code)
        }
    }

    private fun pressed(binding: Keys.Binding): Boolean {
        val code = binding.key()
        if (code <= 0) {
            return false
        }
        val down = binding.isDown()
        if (down && held.add(code)) {
            return true
        }
        if (!down) {
            held.remove(code)
        }
        return false
    }

    fun clickGuiKeyName(): String {
        val binding = openClickGui ?: return ""
        return nameOf(binding.key())
    }

    /** The code the player bound to the menu; RSHIFT until it is rebound. */
    fun clickGuiKeyCode(): Int {
        val binding = openClickGui ?: return Keys.KEY_RSHIFT
        return binding.key()
    }

    fun hudEditorKeyName(): String {
        val binding = openHudEditor ?: return ""
        return nameOf(binding.key())
    }

    fun hudEditorKeyCode(): Int {
        val binding = openHudEditor ?: return Keys.KEY_RCONTROL
        return binding.key()
    }

    companion object {
        const val CATEGORY = "key.categories.nebula"

        private const val OPEN_MENU_NAME = "key.nebula.menu"
        private const val OPEN_HUD_NAME = "key.nebula.hud"

        private fun nameOf(code: Int): String {
            if (code <= 0) {
                return ""
            }
            val name = Keyboard.getKeyName(code)
            return name ?: ""
        }
    }
}
