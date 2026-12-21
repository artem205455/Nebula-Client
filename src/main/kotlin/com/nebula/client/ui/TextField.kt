package com.nebula.client.ui

import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import org.lwjgl.input.Keyboard

/**
 * A one-line text input, small enough to live inside a screen instead of
 * becoming a screen of its own. Used to name a profile.
 */
class TextField {

    private val value = StringBuilder()
    private var placeholder = ""

    fun placeholder(placeholder: String?): TextField {
        this.placeholder = placeholder ?: ""
        return this
    }

    fun getText(): String {
        return value.toString()
    }

    fun setText(text: String?) {
        value.setLength(0)
        if (text != null) {
            value.append(if (text.length > MAX_LENGTH) text.substring(0, MAX_LENGTH) else text)
        }
    }

    fun clear() {
        value.setLength(0)
    }

    fun isEmpty(): Boolean {
        return value.length == 0
    }

    /** Returns true when the field consumed the keystroke. */
    fun keyTyped(typedChar: Char, keyCode: Int): Boolean {
        if (keyCode == Keyboard.KEY_BACK) {
            if (value.length > 0) {
                value.deleteCharAt(value.length - 1)
            }
            return true
        }
        if (typedChar.code >= 32 && typedChar.code != 127 && value.length < MAX_LENGTH) {
            value.append(typedChar)
            return true
        }
        return false
    }

    fun draw(x: Int, y: Int, width: Int, active: Boolean) {
        draw(x, y, width, active, 18, 0)
    }

    /**
     * Draws the field at a caller-selected logical height and reserves room at
     * the right for an overlay action such as the ClickGUI clear-search button.
     * The displayed text is clipped before it reaches the field's border.
     */
    fun draw(
        x: Int,
        y: Int,
        width: Int,
        active: Boolean,
        height: Int,
        reservedRight: Int,
    ) {
        val fieldHeight = maxOf(8, height)
        val reserve = maxOf(0, minOf(width - 12, reservedRight))
        val textWidth = maxOf(1, width - 12 - reserve)
        Render2D.rect(x, y, width, fieldHeight, Colors.SURFACE)
        Render2D.outline(
            x, y, width, fieldHeight,
            if (active) Colors.alpha(Colors.accent(), 0xB0) else Colors.LINE,
        )

        val empty = value.length == 0
        val text = if (empty) placeholder else value.toString()
        // While typing, the end of the text is what matters: show the tail
        // (with a leading ellipsis) instead of pinning the start and hiding
        // every new character past the field's edge.
        val visible = if (active && !empty && Fonts.width(text) > textWidth) {
            tail(text, textWidth)
        } else {
            Fonts.truncate(text, textWidth)
        }
        val textY = y + maxOf(0, (fieldHeight - 18) / 2)
        Fonts.text(visible, x + 6, textY, if (empty) Colors.DIM else Colors.TEXT, false)

        if (active && !empty && Fonts.width(value.toString()) <= textWidth &&
            (System.currentTimeMillis() / 500L) % 2L == 0L
        ) {
            val caretX = x + 6 + Fonts.width(value.toString())
            Render2D.rect(caretX + 1, textY + 3, 1, 10, Colors.accent())
        }
    }

    /** The suffix of `text` that fits `textWidth`, led by an ellipsis. */
    private fun tail(text: String, textWidth: Int): String {
        val ellipsis = "..."
        var from = text.length
        while (from > 0 && Fonts.width(ellipsis + text.substring(from - 1)) <= textWidth) {
            from--
        }
        if (from == text.length) {
            from = maxOf(0, text.length - 1)
        }
        return ellipsis + text.substring(from)
    }

    private companion object {
        private const val MAX_LENGTH = 32
    }
}
