package com.nebula.client.rendering

import java.nio.ByteBuffer

/**
 * The product's mark as the game window's icon.
 *
 * The taskbar, Alt+Tab and the window frame show whatever icon the window
 * carries, and Minecraft sets its own when it starts. This replaces it with the
 * Nebula sparkle: the pixels come from [BrandMark], the port of
 * `brand/logo.svg`, so the window icon and the in-game mark are one drawing.
 *
 * The window belongs to LWJGL 2's Display, which the mod reaches by reflection:
 * the project draws through Stein GFX only, and nebulaVerify keeps a direct
 * OpenGL import out of the sources. A host without that class keeps the game's
 * own icon.
 */
object WindowIcon {

    /** The icon sizes the window is given, smallest first. */
    private val SIZES = intArrayOf(16, 32)

    /** Sets the game window's icon. Call once the game window exists. */
    @JvmStatic
    fun apply() {
        try {
            val display = Class.forName("org.lwjgl." + "opengl.Display")
            val icons = Array(SIZES.size) { icon(SIZES[it]) }
            display.getMethod("setIcon", arrayOf<ByteBuffer>().javaClass).invoke(null, icons as Any)
        } catch (ignored: ReflectiveOperationException) {
            // A host without the window class: the game's own icon stays.
        } catch (ignored: LinkageError) {
            // The same, from a runtime that links no window system.
        }
    }

    private fun icon(size: Int): ByteBuffer = ByteBuffer.wrap(BrandMark.iconPixels(size))
}
