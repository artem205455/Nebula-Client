package com.nebula.client.modules

import com.nebula.client.core.Client
import com.nebula.client.core.Dirty
import com.nebula.client.events.EventBus
import com.nebula.client.modules.setting.Setting
import java.util.ArrayList
import java.util.Collections

/**
 * One thing the client can do, switchable from the ClickGUI.
 *
 * A module owns its settings and its own state machine; it does not own a
 * screen, a file, or a Loader event. Everything it reacts to arrives through
 * the client's bus or through the manager's tick, which keeps a module small
 * and makes the whole set testable and loadable in any order.
 */
abstract class Module protected constructor(
    private val id: String,
    private val name: String,
    private val description: String,
    private val category: Category,
) {

    private val settings = ArrayList<Setting>()
    private val readOnlySettings = Collections.unmodifiableList(settings)

    /** The client's bus, so a module can listen without touching Stein's events. */
    @JvmField
    protected val events: EventBus = Client.get().events()

    private var enabled = false
    private var favorite = false
    private var key = 0
    private var tickPhase = 0

    /**
     * The key row, for a module whose bind belongs in its settings.
     *
     * A key is not a universal setting: most modules have no business with
     * one, and showing a Key row under every module made every settings page
     * the same page. A module that acts on a key — a held zoom — declares it
     * here; every other module keeps its bind working (the key poll does not
     * change) but shows the row only when a key is actually bound, so a player
     * who does want one is not locked out of rebinding it.
     */
    private var keySetting: Setting.Key? = null
    private var keyInSettings = false

    protected fun <T : Setting> add(setting: T): T {
        settings.add(setting)
        return setting
    }

    fun setEnabled(value: Boolean) {
        if (enabled == value) {
            return
        }
        enabled = value
        if (value) {
            onEnable()
        } else {
            onDisable()
        }
        Dirty.mark()
    }

    fun toggle(): Boolean {
        setEnabled(!enabled)
        return enabled
    }

    open fun onEnable() {
    }

    open fun onDisable() {
    }

    /** Called at the manager's tick rate, which the player can lower globally. */
    open fun onTick() {
    }

    /** True for a module that acts while its key is held instead of toggling. */
    open fun usesHoldKey(): Boolean {
        return false
    }

    open fun onKeyHeld(held: Boolean) {
    }

    /**
     * Divides the tick rate: [divisor] of 2 means this module sees every
     * second client tick. Returns whether this tick is due for this module.
     */
    fun gateTick(divisor: Int): Boolean {
        if (divisor <= 1) {
            return true
        }
        tickPhase = (tickPhase + 1) % divisor
        return tickPhase == 0
    }

    fun getId(): String = id

    /**
     * Declares this module's bind as a settings row. Call from the constructor
     * of a module that acts on a held key; the row is drawn by the ClickGUI in
     * the same list as every other setting.
     */
    protected fun addKeyBinding(defaultKey: Int): Setting.Key {
        val row = keyRow()
        keySetting = row
        keyInSettings = true
        row.setDefaultKey(defaultKey)
        row.setKey(defaultKey)
        return row
    }

    /** True when the ClickGUI should show the key row for this module. */
    fun showsKeyInSettings(): Boolean {
        return keyInSettings || key > 0
    }

    /**
     * The key row, a view over this module's key: the poll, the config and the
     * row all read and write one number, so they cannot disagree.
     */
    fun keyRow(): Setting.Key {
        val existing = keySetting
        if (existing != null) {
            return existing
        }
        val created = object : Setting.Key("key", "Key", key) {
            override fun getKey(): Int = this@Module.getKey()

            override fun setKey(next: Int) {
                this@Module.setKey(next)
            }
        }
        keySetting = created
        return created
    }

    fun getName(): String = name

    fun getDescription(): String = description

    fun getCategory(): Category = category

    fun getSettings(): List<Setting> = readOnlySettings

    fun isEnabled(): Boolean = enabled

    fun isFavorite(): Boolean = favorite

    fun setFavorite(favorite: Boolean) {
        if (this.favorite == favorite) {
            return
        }
        this.favorite = favorite
        Dirty.mark()
    }

    fun getKey(): Int = key

    fun setKey(key: Int) {
        if (this.key == key) {
            return
        }
        this.key = key
        Dirty.mark()
    }
}
