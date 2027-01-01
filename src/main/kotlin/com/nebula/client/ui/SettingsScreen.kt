package com.nebula.client.ui

import com.nebula.client.core.Brand
import com.nebula.client.core.Client
import com.nebula.client.integrity.InstallRecord
import com.nebula.client.integrity.IntegrityChecker
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import com.nebula.client.rendering.Glyphs
import com.nebula.client.modules.hud.HudText
import java.util.ArrayList
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Mouse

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

    private val tabs = arrayOf("HUD", "Style", "Install")
    private val symbols = arrayOf("hud", "utility", "block")
    private var section = 0
    private val hudKeys = setOf("hudStyle", "hudScale", "hudBackground", "plateOpacity", "hudIcons", "hudShadow", "hudRail", "hudRadius", "textColor", "textAlpha", "textStroke")
    private fun select(index: Int) {
        section = index
        scroll = 0
        draggedSlider = null
        settings.clear()
        if (index < 2) Client.get().config().interfaceSettings().getSettings()
            .filterTo(settings) {
                val visible = Client.get().config().interfaceSettings().customHud() ||
                    it.id !in setOf("plateOpacity", "hudIcons", "hudBackground")
                visible && (it.id in hudKeys) == (index == 0)
            }
    }

    private var record: InstallRecord? = null
    private var draggedSlider: Setting? = null
    private var draggedSliderX = 0
    private var draggedSliderWidth = 0
    private var left = 0
    private var panelWidth = 0
    private var scroll = 0
    private val recheck = NebulaButton("Re-check", Runnable { IntegrityChecker.refreshAsync() })

    protected override fun build(buttons: MutableList<NebulaButton>) {
        select(section)
        // Read the installer's record once per screen, not once per frame.
        record = InstallRecord.discover()
        panelWidth = minOf(460, width - 48)
        left = (width - panelWidth) / 2
        scroll = scroll.coerceIn(0, maxScroll())
        buttons.add(
            NebulaButton("Done", Runnable {
                done()
            }).at(left + panelWidth - 73, 19, 73).height(25).primary(),
        )
    }

    private fun installTop(): Int {
        return VIEW_TOP + settings.size * ROW + 16 - scroll
    }

    private fun viewBottom(): Int = height - 20

    private fun maxScroll(): Int =
        maxOf(0, VIEW_TOP + (if (section == 2) 133 else settings.size * ROW) - viewBottom())

    private fun placeRecheck() {
        recheck.at(left + panelWidth - 76, installTop() - 4, 76).height(22)
    }

    override fun drawNebulaScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val dt = frameDelta()
        drawBackdrop()

        Render2D.panel(left - 12, 8, panelWidth + 24, height - 16, 14, Colors.PANEL, Colors.LINE)
        Fonts.textScaled("Interface", left + 3, 20, Colors.TEXT, false, 1.16F)
        if (panelWidth >= 300) {
            val prefs = Client.get().config().interfaceSettings()
            val sample = "120 FPS"
            val sampleWidth = HudText.singleWidth(sample)
            val zoom = minOf(prefs.getHudScale(), 1.3F, (panelWidth - 198F) / sampleWidth)
            Render2D.push()
            try {
                Render2D.translate(left + 114F + (panelWidth - 196 - sampleWidth * zoom) / 2, 31F - 9 * zoom)
                Render2D.scale(zoom)
                if (prefs.isHudBackground()) Render2D.rounded(-2, -2, sampleWidth + 4, 20,
                    prefs.plateRadius(), Colors.alpha(Colors.BG, prefs.plateAlpha()))
                HudText.drawSingle(sample, 0, 0, Colors.TEXT, prefs.isHudShadow())
            } finally {
                Render2D.pop()
            }
        }
        val slot = panelWidth / 3
        for (i in tabs.indices) {
            val x = left + i * slot
            val active = section == i
            val hover = mouseX in x until x + slot && mouseY in 53..80
            val fill = if (active) Colors.mix(Colors.SURFACE, Colors.accent(), 0.30F)
                else if (hover) Colors.SURFACE_HOVER else Colors.BG
            Render2D.rounded(x, 53, slot - 3, 28, minOf(Colors.radius, 10), fill)
            val start = x + (slot - Fonts.widthScaled(tabs[i], 0.82F) - 21) / 2
            Glyphs.draw(symbols[i], start, 60, 14, if (active) Colors.accentSoft() else Colors.DIM)
            Fonts.textScaled(tabs[i], start + 20, 60, if (active) Colors.TEXT else Colors.DIM, false, 0.82F)
        }
        screenClip(left, VIEW_TOP, panelWidth, viewBottom() - VIEW_TOP)
        try {
            var y = VIEW_TOP + 2 - scroll
            for (setting in settings) {
                if (y + ROW > VIEW_TOP && y < viewBottom())
                    SettingsList.draw(setting, left, y, panelWidth, mouseX, mouseY, dt)
                y += ROW
            }
            if (section == 2) {
                drawInstallation(installTop())
                placeRecheck()
                recheck.draw(mouseX, mouseY, dt)
            }
        } finally {
            Render2D.scissorEnd()
        }
        val range = maxScroll()
        if (range > 0) {
            val track = viewBottom() - VIEW_TOP
            val thumb = maxOf(8, track * track / (track + range))
            Render2D.rounded(left + panelWidth + 3, VIEW_TOP + (track - thumb) * scroll / range,
                2, thumb, 1, Colors.accentSoft())
        }

        for (button in buttons) {
            button.draw(mouseX, mouseY, dt)
        }
    }

    private fun drawInstallation(installY: Int) {
        Render2D.hairline(left, installY - 10, panelWidth)
        Fonts.label("INSTALLATION", left, installY, Colors.DIM)

        val recordedVersion = record?.getVersion()
        val stale = !recordedVersion.isNullOrEmpty() && recordedVersion != Brand.VERSION

        var y = installY + 24
        line("Build", buildSummary(), y, if (stale) Colors.DANGER else Colors.TEXT)

        y += 16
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
        y += 16
        line("Files", integrity, y, integrityColour)

        y += 16
        line("Client", Client.get().optimizations().describe(), y, Colors.TEXT)

        y += 16
        Fonts.text(Fonts.truncate("Key binds: Options → Controls → Nebula.", panelWidth), left, y, Colors.DIM, false)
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
            Fonts.truncate(value, panelWidth - 96), left + 94, y, colour, false,
        )
    }

    protected override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton == 0 && mouseY in 53..80 && mouseX in left until left + panelWidth) {
            select(((mouseX - left) / (panelWidth / 3)).coerceAtMost(2))
            return
        }
        if (mouseButton == 0 && mouseY in VIEW_TOP until viewBottom()) {
            placeRecheck()
            if (section == 2 && recheck.click(mouseX, mouseY)) return
            var y = VIEW_TOP + 2 - scroll
            for (i in settings.indices) {
                if (SettingsList.click(settings[i], left, y, panelWidth, mouseX, mouseY)) {
                    if (settings[i] is Setting.Num) {
                        draggedSlider = settings[i]
                        draggedSliderX = left
                        draggedSliderWidth = panelWidth
                    }
                    if (settings[i].id == "hudStyle") select(0)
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
        val slider = draggedSlider
        if (slider != null) {
            draggedSlider = null
            Client.get().config().flush()
            if (slider.id == "menuScale") {
                resizePaneHost()
                select(1)
            }
        }
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel == 0) return
        val y = height - Mouse.getEventY() * height / maxOf(1, mc.displayHeight) - 1
        paneWheel(y, wheel)
    }

    override fun paneWheel(y: Int, wheel: Int) {
        if (y in VIEW_TOP until viewBottom()) {
            scroll = (scroll + if (wheel < 0) ROW else -ROW).coerceIn(0, maxScroll())
        }
    }

    override fun onGuiClosed() {
        Client.get().config().flush()
    }

    private companion object {
        private const val VIEW_TOP = 90
        private const val ROW = SettingsList.ROW_HEIGHT
    }
}
