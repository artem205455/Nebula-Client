package com.nebula.client.clickgui;

import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.hud.HudEditorScreen;
import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import com.nebula.client.ui.NebulaButton;
import com.nebula.client.ui.UiScreen;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * The module menu.
 *
 * <p>One column per category, laid out side by side and draggable. A left click
 * on a module switches it; a right click opens its settings; opening a module's
 * key row and pressing a key binds that key to it.</p>
 */
public final class ClickGuiScreen extends UiScreen {

    private final Map<Category, CategoryPanel> panels = new LinkedHashMap<Category, CategoryPanel>();
    private Module captureKeyFor;

    public ClickGuiScreen() {
        super(null);
    }

    @Override
    protected void build(List<NebulaButton> buttons) {
        panels.clear();

        int spacing = 8;
        int count = Category.values().length;
        int columns = width >= 760 ? count : (width >= 380 ? 2 : 1);
        int rows = (count + columns - 1) / columns;
        int totalWidth = (columns * CategoryPanel.WIDTH) + ((columns - 1) * spacing);
        int startX = Math.max(8, (width - totalWidth) / 2);
        int top = 28;
        int availableHeight = Math.max(160, height - top - 54);
        int rowSlot = Math.max(82, (availableHeight - ((rows - 1) * spacing)) / rows);
        int panelView = Math.max(64, rowSlot - 32);
        int index = 0;
        for (Category category : Category.values()) {
            int column = index % columns;
            int row = index / columns;
            int x = startX + (column * (CategoryPanel.WIDTH + spacing));
            int y = top + (row * (rowSlot + spacing));
            panels.put(category, new CategoryPanel(category, x, y, panelView));
            index++;
        }

        buttons.add(new NebulaButton("HUD",
                () -> minecraft().displayGuiScreen(new HudEditorScreen()))
                .at(16, height - 34, 68));
        buttons.add(new NebulaButton("DONE",
                () -> minecraft().displayGuiScreen(null))
                .at((width / 2) - 42, height - 34, 84).primary());
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = frameDelta();
        drawBackdrop();

        Fonts.label("CLICKGUI", 16, 10, Colors.DIM);
        Fonts.right("RIGHT CLICK A MODULE FOR ITS SETTINGS", width - 16, 10, Colors.DIM, false);

        for (CategoryPanel panel : panels.values()) {
            panel.draw(mouseX, mouseY, dt);
        }
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).draw(mouseX, mouseY, dt);
        }

        if (captureKeyFor != null) {
            Render2D.rect(0, 0, width, height, Colors.scrim(0xD0));
            Fonts.centered("PRESS A KEY FOR " + Fonts.uppercase(captureKeyFor.getName()),
                    width / 2, (height / 2) - 8, Colors.TEXT, false);
            Fonts.centered("Esc clears it", width / 2, (height / 2) + 6, Colors.DIM, false);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (captureKeyFor != null) {
            return;
        }
        // Buttons first: a panel dragged over DONE must never make the screen
        // impossible to leave with the mouse.
        for (int i = 0; i < buttons.size(); i++) {
            if (buttons.get(i).click(mouseX, mouseY)) {
                return;
            }
        }
        for (CategoryPanel panel : panels.values()) {
            if (panel.click(mouseX, mouseY, mouseButton)) {
                Module request = panel.consumeKeyRequest();
                if (request != null) {
                    captureKeyFor = request;
                }
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        for (CategoryPanel panel : panels.values()) {
            panel.drag(mouseX, mouseY);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        for (CategoryPanel panel : panels.values()) {
            panel.release();
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        int scaledWidth = Render2D.scaledWidth();
        int scaledHeight = Render2D.scaledHeight();
        int mouseX = (Mouse.getEventX() * scaledWidth) / Math.max(1, mc.displayWidth);
        int mouseY = scaledHeight - ((Mouse.getEventY() * scaledHeight) / Math.max(1, mc.displayHeight)) - 1;
        int direction = wheel > 0 ? -1 : 1;
        for (CategoryPanel panel : panels.values()) {
            if (panel.contains(mouseX, mouseY)) {
                panel.scroll(direction);
                return;
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (captureKeyFor != null) {
            captureKeyFor.setKey(keyCode == Keyboard.KEY_ESCAPE ? 0 : keyCode);
            captureKeyFor = null;
            Dirty.mark();
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            Dirty.mark();
            Client.get().config().flush();
            minecraft().displayGuiScreen(null);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        Dirty.mark();
    }
}
