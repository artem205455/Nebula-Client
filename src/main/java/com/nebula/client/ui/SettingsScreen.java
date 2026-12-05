package com.nebula.client.ui;

import com.nebula.client.core.Brand;
import com.nebula.client.core.Client;
import com.nebula.client.integrity.InstallRecord;
import com.nebula.client.integrity.IntegrityChecker;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;

/**
 * Client settings: the interface preferences, and what this copy of the client
 * actually is.
 *
 * <p>The installation block is the honest half of the screen. It shows the
 * version and folder from the installer's own record and the result of the last
 * checksum pass. A development run, or a jar whose version is not the one the
 * installer recorded, says so instead of pretending.</p>
 */
public final class SettingsScreen extends UiScreen {

    private static final int PANEL_WIDTH = 340;
    private static final int ROW = SettingsList.ROW_HEIGHT;

    private final List<Setting> settings = new ArrayList<Setting>();

    private InstallRecord record;
    private Setting draggedSlider;
    private int draggedSliderX;
    private int draggedSliderWidth;
    private int left;
    private int top;

    public SettingsScreen(GuiScreen parent) {
        super(parent);
    }

    @Override
    protected void build(List<NebulaButton> buttons) {
        settings.clear();
        settings.addAll(Client.get().config().interfaceSettings().getSettings());
        // Read the installer's record once per screen, not once per frame.
        record = InstallRecord.discover();
        left = (width - PANEL_WIDTH) / 2;
        top = 44;

        // Re-check sits beside the block's own label, not over its lines: a
        // button drawn on top of "Files verified" hides the one thing that says
        // whether the files are intact.
        buttons.add(new NebulaButton("RE-CHECK", () -> IntegrityChecker.refreshAsync())
                .at((left + PANEL_WIDTH) - 68, installTop() - 5, 68).height(15));
        buttons.add(new NebulaButton("DONE",
                () -> minecraft().displayGuiScreen(parent))
                .at((width / 2) - 42, height - 34, 84).primary());
    }

    private int installTop() {
        return top + (settings.size() * ROW) + 18;
    }

    /** The last line the installation block may use: above the DONE button. */
    private int installLimit() {
        return height - 34 - 12;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = frameDelta();
        drawBackdrop();

        Fonts.label("CLIENT SETTINGS", left, top - 16, Colors.TEXT);
        Fonts.right(Brand.VERSION + "  ·  " + Fonts.uppercase(Brand.CHANNEL),
                left + PANEL_WIDTH, top - 16, Colors.DIM, false);
        Render2D.hairline(left, top - 6, PANEL_WIDTH);

        int y = top + 4;
        for (int i = 0; i < settings.size(); i++) {
            SettingsList.draw(settings.get(i), left, y, PANEL_WIDTH, mouseX, mouseY, dt);
            y += ROW;
        }

        drawInstallation(installTop());

        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).draw(mouseX, mouseY, dt);
        }
    }

    private void drawInstallation(int installY) {
        Render2D.hairline(left, installY - 10, PANEL_WIDTH);
        Fonts.label("INSTALLATION", left, installY, Colors.DIM);

        boolean stale = record != null && record.getVersion() != null
                && !record.getVersion().isEmpty()
                && !record.getVersion().equals(Brand.VERSION);

        // A line is drawn only where it still fits above the DONE button: a
        // short window drops the last lines instead of stacking them onto the
        // button, which is what hid "Files verified" and the folder behind it.
        int limit = installLimit();
        int y = installY + 14;
        if (y + 9 > limit) {
            return;
        }
        line("Build", buildSummary(), y, stale ? Colors.DANGER : Colors.TEXT);

        y += 12;
        if (y + 9 > limit) {
            return;
        }
        line("Folder", record == null ? "not an installed copy"
                : record.getRoot().getAbsolutePath(), y, Colors.TEXT);

        IntegrityChecker.Report report = IntegrityChecker.last();
        String integrity;
        int integrityColour = Colors.TEXT;
        if (report != null) {
            String detail = report.getDetail();
            integrity = detail == null || detail.isEmpty()
                    ? report.summary() : report.summary() + " — " + detail;
            if (report.getStatus() == IntegrityChecker.Status.MISMATCH) {
                integrityColour = Colors.DANGER;
            }
        } else if (IntegrityChecker.isRunning()) {
            integrity = "checking...";
        } else {
            integrity = "not checked yet";
        }
        y += 12;
        if (y + 9 > limit) {
            return;
        }
        line("Files", integrity, y, integrityColour);

        y += 12;
        if (y + 9 > limit) {
            return;
        }
        line("Client", Client.get().optimizations().describe(), y, Colors.TEXT);

        y += 16;
        if (y + 9 > limit) {
            return;
        }
        Fonts.text("Key binds: Options → Controls → Nebula.", left, y, Colors.DIM, false);
    }

    private String buildSummary() {
        if (record == null) {
            return Brand.VERSION + " · no installation record";
        }
        String version = record.getVersion();
        String channel = record.getChannel();
        StringBuilder text = new StringBuilder();
        text.append(version == null || version.isEmpty() ? Brand.VERSION : version);
        if (!Brand.VERSION.equals(version)) {
            text.append(" installed, running ").append(Brand.VERSION);
        }
        text.append(" · ");
        text.append(channel == null || channel.isEmpty() ? Brand.CHANNEL : channel);
        return text.toString();
    }

    private void line(String label, String value, int y, int colour) {
        Fonts.label(label, left, y, Colors.DIM);
        Fonts.text(Fonts.truncate(value, PANEL_WIDTH - 64), left + 60, y, colour, false);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            int y = top + 4;
            for (int i = 0; i < settings.size(); i++) {
                if (SettingsList.click(settings.get(i), left, y, PANEL_WIDTH, mouseX, mouseY)) {
                    if (settings.get(i) instanceof Setting.Num) {
                        draggedSlider = settings.get(i);
                        draggedSliderX = left;
                        draggedSliderWidth = PANEL_WIDTH;
                    }
                    Client.get().config().interfaceSettings().applyAccent();
                    return;
                }
                y += ROW;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggedSlider != null) {
            SettingsList.drag(draggedSlider, draggedSliderX, draggedSliderWidth, mouseX);
            Client.get().config().interfaceSettings().applyAccent();
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (draggedSlider != null) {
            draggedSlider = null;
            Client.get().config().flush();
        }
    }

    @Override
    public void onGuiClosed() {
        Client.get().config().flush();
    }
}
