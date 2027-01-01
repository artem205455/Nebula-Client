package com.nebula.client.ui

import com.nebula.client.core.Client
import com.nebula.client.core.Dirty
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import java.util.ArrayList
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

/**
 * Saved setups: everything the ClickGUI can change, under a name.
 *
 * Clicking a profile loads it; clicking DELETE removes it; the field at the
 * bottom saves the live setup under a new name. A profile only holds module
 * state and HUD positions — interface preferences stay with the client, so
 * switching a profile never changes how the client looks while doing it.
 */
class ProfilesScreen(parent: GuiScreen?) : UiScreen(parent) {

    private val names = ArrayList<String>()
    private val nameField = TextField().placeholder("Name for the current setup")

    private val notice = StringBuilder()
    private var noticeAt = 0L
    private var editing = false

    private var left = 0
    private var top = 0
    private var listTop = 0
    private var panelWidth = 0
    private var first = 0

    protected override fun build(buttons: MutableList<NebulaButton>) {
        refresh()
        panelWidth = minOf(420, width - 28)
        left = (width - panelWidth) / 2
        top = 32
        listTop = top + 14
        first = first.coerceIn(0, maxOf(0, names.size - visibleRows()))

        buttons.add(
            NebulaButton("SAVE", Runnable { saveCurrent() })
                .at((left + panelWidth) - 64, fieldTop(), 64).height(18),
        )
        buttons.add(
            NebulaButton("DONE", Runnable {
                done()
            }).at((width / 2) - 42, height - 34, 84).primary(),
        )
    }

    private fun fieldTop(): Int {
        return height - 64
    }

    private fun refresh() {
        names.clear()
        names.addAll(Client.get().profiles().list())
        first = first.coerceIn(0, maxOf(0, names.size - visibleRows()))
    }

    private fun saveCurrent() {
        val name = nameField.getText().trim()
        if (Client.get().profiles().save(name)) {
            show("Saved \"$name\"")
            nameField.clear()
            refresh()
            Client.get().config().flush()
        } else {
            show("Letters, digits, spaces, - and _ only")
        }
    }

    private fun show(message: String) {
        notice.setLength(0)
        notice.append(message)
        noticeAt = System.currentTimeMillis()
    }

    /** Rows that fit between the header and the field, so nothing overlaps. */
    private fun visibleRows(): Int {
        val available = maxOf(0, fieldTop() - 46 - listTop)
        return minOf(names.size, maxOf(1, available / ROW_HEIGHT))
    }

    override fun drawNebulaScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val dt = frameDelta()
        drawBackdrop()

        Render2D.panel(left - 8, top - 23, panelWidth + 16, height - top + 15, 9, Colors.PANEL, Colors.LINE)
        Fonts.text("Profiles", left, top - 19, Colors.TEXT)
        Fonts.right(
            Fonts.truncate(Client.get().profiles().getActiveName(), panelWidth / 2),
            left + panelWidth, top - 19, Colors.accentSoft(), false,
        )
        Render2D.hairline(left, top + 2, panelWidth)

        if (names.isEmpty()) {
            Fonts.text("Nothing saved yet.", left, listTop + 4, Colors.DIM, false)
        }

        val visible = visibleRows()
        for (i in 0 until visible) {
            val name = names[first + i]
            val rowY = listTop + (i * ROW_HEIGHT)
            val active = name == Client.get().profiles().getActiveName()
            val over = mouseX >= left && mouseX <= left + panelWidth &&
                mouseY >= rowY && mouseY <= rowY + ROW_HEIGHT - 2
            if (over) {
                Render2D.rounded(left, rowY, panelWidth, ROW_HEIGHT - 2, minOf(Colors.radius, 8), Colors.SURFACE)
            }
            Fonts.text(
                Fonts.truncate(name, panelWidth - 80), left + 8, rowY + 2,
                if (active) Colors.TEXT else Colors.DIM, false,
            )
            if (active) {
                Fonts.right(
                    "ACTIVE", left + panelWidth - 10, rowY + 5,
                    Colors.accentSoft(), false,
                )
            } else {
                Fonts.right(
                    "DELETE", left + panelWidth - 10, rowY + 5,
                    if (over) Colors.DANGER else Colors.DIM, false,
                )
            }
        }

        Fonts.label("SAVE CURRENT SETUP AS", left, fieldTop() - 17, Colors.DIM)
        nameField.draw(left, fieldTop(), panelWidth - 72, editing)

        if (notice.length > 0 && System.currentTimeMillis() - noticeAt < NOTICE_MS) {
            Fonts.text(
                Fonts.truncate(notice.toString(), panelWidth), left, fieldTop() - 26,
                Colors.DIM, false,
            )
        }

        for (button in buttons) {
            button.draw(mouseX, mouseY, dt)
        }
    }

    protected override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton == 0) {
            val fieldY = fieldTop()
            if (mouseX >= left && mouseX <= left + panelWidth - 72 &&
                mouseY >= fieldY && mouseY <= fieldY + 18
            ) {
                editing = true
                return
            }
            editing = false

            if (mouseX >= left && mouseX <= left + panelWidth) {
                val visible = visibleRows()
                for (i in 0 until visible) {
                    val rowY = listTop + (i * ROW_HEIGHT)
                    if (mouseY < rowY || mouseY > rowY + ROW_HEIGHT - 2) {
                        continue
                    }
                    val name = names[first + i]
                    val active = name == Client.get().profiles().getActiveName()
                    if (!active && mouseX >= left + panelWidth - 48) {
                        Client.get().profiles().delete(name)
                        show("Deleted \"$name\"")
                    } else if (Client.get().profiles().load(name)) {
                        show("Loaded \"$name\"")
                    } else {
                        show("Could not load \"$name\"")
                    }
                    refresh()
                    Client.get().config().flush()
                    return
                }
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel == 0) return
        val y = height - Mouse.getEventY() * height / maxOf(1, mc.displayHeight) - 1
        paneWheel(y, wheel)
    }

    override fun paneWheel(y: Int, wheel: Int) {
        if (y !in listTop until (fieldTop() - 30)) return
        first = (first + if (wheel < 0) 1 else -1).coerceIn(0, maxOf(0, names.size - visibleRows()))
    }

    protected override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (editing) {
            if (keyCode == Keyboard.KEY_RETURN) {
                saveCurrent()
                return
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                editing = false
                return
            }
            nameField.keyTyped(typedChar, keyCode)
            return
        }
        super.keyTyped(typedChar, keyCode)
    }

    override fun onGuiClosed() {
        Dirty.mark()
    }

    private companion object {
        private const val ROW_HEIGHT = 20
        private const val NOTICE_MS = 4000L
    }
}
