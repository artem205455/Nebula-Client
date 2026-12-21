package com.nebula.client.ui

import com.nebula.client.core.Brand
import com.nebula.client.core.Client
import com.nebula.client.integrity.InstallRecord
import com.nebula.client.integrity.IntegrityChecker
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import java.util.ArrayList
import net.minecraft.client.gui.GuiScreen

/**
 * Client settings: the interface preferences, and what this copy of the client
 * actually is.
 *
 * The installation block is the honest half of the screen. It shows the
 * version and folder from the installer's own record and the result of the last
 * checksum pass. A development run, or a jar whose version is not the one the
 * installer recorded, says so instead of pretending.
 */
class SettingsScreen(parent: GuiScreen?) : UiScreen(parent) {

    private val settings = ArrayList<Setting>()

    private var record: InstallRecord? = null
    private var draggedSlider: Setting? = null
    private var draggedSliderX = 0
    private var draggedSliderWidth = 0
    private var left = 0
    private var top = 0

    protected override fun build(buttons: MutableList<NebulaButton>) {
        settings.clear()
        settings.addAll(Client.get().config().interfaceSettings().getSettings())
        // Read the installer's record once per screen, not once per frame.
        record = InstallRecord.discover()
        left = (width - PANEL_WIDTH) / 2
        top = 44

        // Re-check sits beside the block's own label, not over its lines: a
        // button drawn on top of "Files verified" hides the one thing that says
        // whether the files are intact.
        buttons.add(
            NebulaButton("RE-CHECK", Runnable { IntegrityChecker.refreshAsync() })
                .at((left + PANEL_WIDTH) - 68, installTop() - 5, 68).height(15),
        )
        buttons.add(
            NebulaButton("DONE", Runnable {
                UiScreen.minecraft().displayGuiScreen(parent)
            }).at((width / 2) - 42, height - 34, 84).primary(),
        )
    }

    private fun installTop(): Int {
        return top + (settings.size * ROW) + 18
    }

    /** The last line the installation block may use: above the DONE button. */
    private fun installLimit(): Int {
        return height - 34 - 12
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val dt = frameDelta()
        drawBackdrop()

        Fonts.label("CLIENT SETTINGS", left, top - 16, Colors.TEXT)
        Fonts.right(
            Brand.VERSION + "  ·  " + Fonts.uppercase(Brand.CHANNEL),
            left + PANEL_WIDTH, top - 16, Colors.DIM, false,
        )
        Render2D.hairline(left, top - 6, PANEL_WIDTH)

        var y = top + 4
        for (setting in settings) {
            SettingsList.draw(setting, left, y, PANEL_WIDTH, mouseX, mouseY, dt)
            y += ROW
        }

        drawInstallation(installTop())

        for (button in buttons) {
            button.draw(mouseX, mouseY, dt)
        }
    }

    private fun drawInstallation(installY: Int) {
        Render2D.hairline(left, installY - 10, PANEL_WIDTH)
        Fonts.label("INSTALLATION", left, installY, Colors.DIM)

        val recordedVersion = record?.getVersion()
        val stale = !recordedVersion.isNullOrEmpty() && recordedVersion != Brand.VERSION

        // A line is drawn only where it still fits above the DONE button: a
        // short window drops the last lines instead of stacking them onto the
        // button, which is what hid "Files verified" and the folder behind it.
        val limit = installLimit()
        var y = installY + 14
        if (y + 9 > limit) {
            return
        }
        line("Build", buildSummary(), y, if (stale) Colors.DANGER else Colors.TEXT)

        y += 12
        if (y + 9 > limit) {
            return
        }
        val folder = record?.getRoot()?.absolutePath ?: "not an installed copy"
        line("Folder", folder, y, Colors.TEXT)

        val report = IntegrityChecker.last()
        val integrity: String
        var integrityColour = Colors.TEXT
        if (report != null) {
            val detail = report.detail
            integrity = if (detail.isNullOrEmpty()) {
                report.summary()
            } else {
                report.summary() + " — " + detail
            }
            if (report.status == IntegrityChecker.Status.MISMATCH) {
                integrityColour = Colors.DANGER
            }
        } else if (IntegrityChecker.isRunning()) {
            integrity = "checking..."
        } else {
            integrity = "not checked yet"
        }
        y += 12
        if (y + 9 > limit) {
            return
        }
        line("Files", integrity, y, integrityColour)

        y += 12
        if (y + 9 > limit) {
            return
        }
        line("Client", Client.get().optimizations().describe(), y, Colors.TEXT)

        y += 16
        if (y + 9 > limit) {
            return
        }
        Fonts.text("Key binds: Options → Controls → Nebula.", left, y, Colors.DIM, false)
    }

    private fun buildSummary(): String {
        val saved = record ?: return Brand.VERSION + " · no installation record"
        val version = saved.getVersion()
        val channel = saved.getChannel()
        val text = StringBuilder()
        text.append(if (version.isNullOrEmpty()) Brand.VERSION else version)
        if (Brand.VERSION != version) {
            text.append(" installed, running ").append(Brand.VERSION)
        }
        text.append(" · ")
        text.append(if (channel.isNullOrEmpty()) Brand.CHANNEL else channel)
        return text.toString()
    }

    private fun line(label: String, value: String, y: Int, colour: Int) {
        Fonts.label(label, left, y, Colors.DIM)
        Fonts.text(
            Fonts.truncate(value, PANEL_WIDTH - 64), left + 60, y, colour, false,
        )
    }

    protected override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton == 0) {
            var y = top + 4
            for (i in settings.indices) {
                if (SettingsList.click(settings[i], left, y, PANEL_WIDTH, mouseX, mouseY)) {
                    if (settings[i] is Setting.Num) {
                        draggedSlider = settings[i]
                        draggedSliderX = left
                        draggedSliderWidth = PANEL_WIDTH
                    }
                    Client.get().config().interfaceSettings().applyAccent()
                    return
                }
                y += ROW
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    protected override fun mouseClickMove(
        mouseX: Int,
        mouseY: Int,
        clickedMouseButton: Int,
        timeSinceLastClick: Long,
    ) {
        val slider = draggedSlider
        if (slider != null) {
            SettingsList.drag(slider, draggedSliderX, draggedSliderWidth, mouseX)
            Client.get().config().interfaceSettings().applyAccent()
        }
    }

    protected override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        if (draggedSlider != null) {
            draggedSlider = null
            Client.get().config().flush()
        }
    }

    override fun onGuiClosed() {
        Client.get().config().flush()
    }

    private companion object {
        private const val PANEL_WIDTH = 340
        private const val ROW = SettingsList.ROW_HEIGHT
    }
}
