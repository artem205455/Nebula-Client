package com.nebula.client.modules.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.nebula.client.core.Dirty
import java.util.ArrayList
import java.util.Locale
import org.lwjgl.input.Keyboard

/**
 * One module option, with its own JSON form.
 *
 * Settings are read and written by hand rather than by reflection: a config
 * file that survives a rename of a field is worth the extra ten lines, and this
 * way an unknown or damaged value degrades to the default instead of throwing.
 * The file layout is documented in docs/INSTALL-LAYOUT.md.
 */
abstract class Setting protected constructor(
    val id: String,
    val label: String,
) {

    private val listeners = ArrayList<Runnable>()

    /** 0..1, driven by the screen that draws the row; survives a redraw. */
    var anim: Float = 0.0F

    /** Registers a callback for a value change; returns this, so it can be chained. */
    fun changed(listener: Runnable): Setting {
        listeners.add(listener)
        return this
    }

    protected fun fireChanged() {
        Dirty.mark()
        for (i in listeners.indices) {
            listeners[i].run()
        }
    }

    abstract fun save(): JsonElement

    abstract fun load(element: JsonElement?)

    /** One short value, for the right-hand side of a ClickGUI row. */
    abstract fun displayValue(): String

    /** Restore the value declared by this setting's constructor. */
    abstract fun reset()

    /* ------------------------------------------------------------------ */

    /** A switch. */
    class Bool(id: String, label: String, value: Boolean) : Setting(id, label) {

        private val defaultValue = value
        private var stored = value

        var value: Boolean
            get() = stored
            set(next) {
                if (stored == next) {
                    return
                }
                stored = next
                fireChanged()
            }

        fun toggle() {
            value = !stored
        }

        override fun save(): JsonElement = JsonPrimitive(stored)

        override fun load(element: JsonElement?) {
            if (element != null && element.isJsonPrimitive) {
                val primitive = element.asJsonPrimitive
                if (primitive.isBoolean) {
                    stored = primitive.asBoolean
                }
            }
        }

        override fun displayValue(): String = if (stored) "On" else "Off"

        override fun reset() {
            value = defaultValue
        }
    }

    /* ------------------------------------------------------------------ */

    /** A number on a track, quantised to a step so a slider cannot produce 0.30000000004. */
    class Num(
        id: String,
        label: String,
        value: Double,
        val min: Double,
        val max: Double,
        stepValue: Double,
    ) : Setting(id, label) {

        private val step: Double = if (stepValue <= 0.0) 0.01 else stepValue
        private val defaultValue: Double = quantise(value)
        private var stored: Double = defaultValue

        var value: Double
            get() = stored
            set(next) {
                val quantised = quantise(next)
                if (quantised == stored) {
                    return
                }
                stored = quantised
                fireChanged()
            }

        val float: Float
            get() = stored.toFloat()

        val int: Int
            get() = Math.round(stored).toInt()

        /** 0..1 position on the track. */
        fun fraction(): Float {
            val span = max - min
            return if (span <= 0.0) 0.0F else ((stored - min) / span).toFloat()
        }

        fun setFraction(fraction: Float) {
            value = min + ((max - min) * maxOf(0.0F, minOf(1.0F, fraction)))
        }

        private fun quantise(raw: Double): Double {
            val clamped = maxOf(min, minOf(max, raw))
            val steps = Math.round((clamped - min) / step)
            val snapped = min + (steps * step)
            // Kill the float noise the snapping introduces.
            return Math.round(snapped * 1000.0) / 1000.0
        }

        override fun save(): JsonElement = JsonPrimitive(stored)

        override fun load(element: JsonElement?) {
            if (element != null && element.isJsonPrimitive && element.asJsonPrimitive.isNumber) {
                stored = quantise(element.asDouble)
            }
        }

        override fun displayValue(): String {
            if (step >= 1.0) {
                return Math.round(stored).toString()
            }
            return String.format(Locale.ROOT, "%.1f", stored)
        }

        override fun reset() {
            value = defaultValue
        }
    }

    /* ------------------------------------------------------------------ */

    /** One of a fixed list of words. */
    class Option : Setting {

        private val storedValues: Array<String>
        private val defaultIndex: Int
        private var storedIndex: Int

        constructor(id: String, label: String, values: Array<String>) :
            this(id, label, values, 0)

        constructor(id: String, label: String, values: Array<String>, index: Int) :
            super(id, label) {
            storedValues = values.copyOf()
            defaultIndex = if (index < 0 || index >= storedValues.size) 0 else index
            storedIndex = defaultIndex
        }

        val value: String
            get() = storedValues[storedIndex]

        var index: Int
            get() = storedIndex
            set(next) {
                val bounded = if (next < 0 || next >= storedValues.size) 0 else next
                if (bounded == storedIndex) {
                    return
                }
                storedIndex = bounded
                fireChanged()
            }

        val values: Array<String>
            get() = storedValues.copyOf()

        fun cycle() {
            index = (storedIndex + 1) % storedValues.size
        }

        override fun save(): JsonElement = JsonPrimitive(storedValues[storedIndex])

        override fun load(element: JsonElement?) {
            if (element == null || !element.isJsonPrimitive) {
                return
            }
            val stored = element.asString
            for (i in storedValues.indices) {
                if (storedValues[i].equals(stored, ignoreCase = true)) {
                    storedIndex = i
                    return
                }
            }
        }

        override fun displayValue(): String = storedValues[storedIndex]

        override fun reset() {
            index = defaultIndex
        }
    }

    /* ------------------------------------------------------------------ */

    /** A short line of the player's own text: a watermark's extra word. */
    class Text : Setting {

        private val defaultValue: String
        private var stored: String

        constructor(id: String, label: String, value: String?) : super(id, label) {
            defaultValue = value ?: ""
            stored = defaultValue
        }

        val value: String
            get() = stored

        fun setValue(next: String?) {
            var sane = (next ?: "").trim()
            if (sane.length > MAX) {
                sane = sane.substring(0, MAX)
            }
            if (stored == sane) {
                return
            }
            stored = sane
            fireChanged()
        }

        fun isEmpty(): Boolean = stored.isEmpty()

        override fun save(): JsonElement = JsonPrimitive(stored)

        override fun load(element: JsonElement?) {
            if (element != null && element.isJsonPrimitive) {
                stored = element.asString
            }
        }

        override fun displayValue(): String = if (stored.isEmpty()) "..." else stored

        override fun reset() {
            setValue(defaultValue)
        }

        private companion object {
            private const val MAX = 24
        }
    }

    /* ------------------------------------------------------------------ */

    /**
     * A keyboard key, stored as the LWJGL key code so it survives a mapping change.
     *
     * Not final because a module's key row is a view over the module's own
     * key: one number read by the poll, the file and the row, so they cannot
     * drift apart.
     */
    open class Key(id: String, label: String, key: Int) : Setting(id, label) {

        private var defaultKey = key
        private var storedKey = key

        open fun getKey(): Int = storedKey

        /** Updates the reset target when a module declares its built-in key. */
        fun setDefaultKey(defaultKey: Int) {
            this.defaultKey = defaultKey
        }

        open fun setKey(next: Int) {
            if (storedKey == next) {
                return
            }
            storedKey = next
            fireChanged()
        }

        override fun save(): JsonElement = JsonPrimitive(storedKey)

        override fun load(element: JsonElement?) {
            if (element != null && element.isJsonPrimitive && element.asJsonPrimitive.isNumber) {
                storedKey = element.asInt
            }
        }

        override fun displayValue(): String {
            if (storedKey <= 0) {
                return "None"
            }
            val name = Keyboard.getKeyName(storedKey)
            return if (name == null || name.isEmpty()) "Key $storedKey" else name
        }

        override fun reset() {
            setKey(defaultKey)
        }
    }
}
