package com.nebula.client.hud;

import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.BrandMark;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** A canvas-based HUD editor with an element rail and a property inspector. */
public final class HudEditorScreen extends GuiScreen {

    private static final int RAIL_X = 14;
    private static final int RAIL_Y = 64;
    private static final int RAIL_WIDTH = 220;
    private static final int RAIL_ROW = 26;
    private static final int PANEL_WIDTH = 240;
    private static final int PANEL_HEADER = 30;
    private static final int PANEL_ROW = 36;
    private static final int HANDLE = 10;
    private static final int BUTTON_WIDTH = 88;
    private static final int BUTTON_HEIGHT = 28;
    private static final int BUTTON_GAP = 8;
    private static final String[] ROWS = {"X", "Y", "SCALE"};

    private HudModule selected;
    private HudModule dragging;
    private String draggingRow;
    private float grabX;
    private float grabY;
    private boolean resizing;
    private float fade;
    private boolean closing;

    @Override
    public void initGui() {
        fade = 0.0F;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private float hudScale() {
        return Client.get().hud().scale();
    }

    private int screenX(HudModule module) {
        return HudPlacement.toScreen(module.getX(), hudScale());
    }

    private int screenY(HudModule module) {
        return HudPlacement.toScreen(module.getY(), hudScale());
    }

    private int screenWidth(HudModule module) {
        return Math.round(module.getWidth() * module.getScale() * hudScale());
    }

    private int screenHeight(HudModule module) {
        return Math.round(module.getHeight() * module.getScale() * hudScale());
    }

    private int railWidth() {
        return Math.max(100, Math.min(RAIL_WIDTH, (width - 190) / 2));
    }

    private int panelWidth() {
        return Math.max(150, Math.min(PANEL_WIDTH, width - railWidth() - 54));
    }

    private int buttonWidth() {
        return Math.max(56, Math.min(BUTTON_WIDTH, (width - 52) / 4));
    }

    private int buttonTotal() {
        return (buttonWidth() * 4) + (BUTTON_GAP * 3);
    }

    private int propertyX() {
        return Math.max(RAIL_X + railWidth() + 12, width - panelWidth() - 14);
    }

    private int propertyY() {
        return RAIL_Y;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = Client.get().config().interfaceSettings().isAnimating()
                ? Animations.screenDelta() : 1.0F;
        fade = Animations.approach(fade, closing ? 0.0F : 1.0F,
                1.0F / Animations.FADE, dt);
        if (closing && fade <= 0.01F) {
            mc.displayGuiScreen(null);
            return;
        }

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_SCISSOR_BIT
                | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_LINE_BIT);
        try {
            Render2D.rect(0, 0, width, height, Colors.alpha(Colors.BG,
                    Math.round(0xB8 * fade)));
            drawCanvasGrid();
            Client.get().hud().drawAll();
            drawHeader();
            drawElementRail();
            drawSelection();
            drawProperties(mouseX, mouseY);
            drawFooter(mouseX, mouseY);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void drawHeader() {
        Render2D.panel(14, 14, width - 28, 40, 8, Colors.PANEL, Colors.LINE);
        BrandMark.draw(26, 22, 24);
        Fonts.textScaled("HUD EDITOR", 62, 22, Colors.TEXT, false, 1.25F);
        Fonts.textScaled(selected == null ? "Select an element to edit its layout"
                : selected.getName() + "  •  drag, resize or adjust its values",
                62, 37, Colors.DIM, false, 1.0F);
        Fonts.rightScaled("ESC  CLOSE", width - 28, 28, Colors.DIM, false, 1.0F);
    }

    private void drawCanvasGrid() {
        int left = RAIL_X + railWidth() + 18;
        int right = width - panelWidth() - 18;
        int top = 64;
        int bottom = height - 64;
        if (right <= left || bottom <= top) {
            return;
        }
        int colour = Colors.alpha(Colors.LINE, 0x66);
        for (int x = left; x < right; x += 32) {
            Render2D.rect(x, top, 1, bottom - top, colour);
        }
        for (int y = top; y < bottom; y += 32) {
            Render2D.rect(left, y, right - left, 1, colour);
        }
    }

    private void drawElementRail() {
        List<HudModule> elements = Client.get().modules().hud();
        int panelHeight = Math.min(height - 140, 50 + elements.size() * RAIL_ROW);
        Render2D.panel(RAIL_X, RAIL_Y, railWidth(), panelHeight, 8,
                Colors.PANEL, Colors.LINE);
        Fonts.textScaled("HUD ELEMENTS", RAIL_X + 14, RAIL_Y + 10,
                Colors.DIM, false, 1.0F);

        for (int i = 0; i < elements.size(); i++) {
            HudModule module = elements.get(i);
            int y = rowY(i);
            boolean active = module == selected;
            if (active) {
                Render2D.rounded(RAIL_X + 6, y, railWidth() - 12, RAIL_ROW - 2,
                        5, Colors.SURFACE_HOVER);
                Render2D.rect(RAIL_X + 6, y + 4, 2, RAIL_ROW - 10, Colors.accent());
            }
            int colour = active ? Colors.TEXT
                    : (module.isEnabled() ? Colors.DIM : Colors.alpha(Colors.DIM, 0x88));
            Fonts.textScaled(Fonts.truncateScaled(module.getName(),
                    Math.max(1, railWidth() - 60), 1.05F),
                    RAIL_X + 16, y + 6, colour, false, 1.05F);
            switchPill(RAIL_X + railWidth() - 42, y + 6,
                    module.isEnabled() ? 1.0F : 0.0F);
        }
    }

    private int rowY(int index) {
        return RAIL_Y + 38 + (index * RAIL_ROW);
    }

    private void drawSelection() {
        List<HudModule> elements = Client.get().modules().hud();
        for (int i = 0; i < elements.size(); i++) {
            HudModule module = elements.get(i);
            if (!module.isEnabled()) {
                continue;
            }
            boolean active = module == selected;
            int x = screenX(module);
            int y = screenY(module);
            int w = screenWidth(module);
            int h = screenHeight(module);
            int border = active ? Colors.accent() : Colors.alpha(Colors.LINE, 0xCC);
            int padding = Client.get().config().interfaceSettings().isHudBackground()
                    ? Math.round(HudManager.padding() * module.getScale() * hudScale()) : 0;
            Render2D.outline(x - padding - 1, y - padding - 1,
                    w + padding * 2 + 2, h + padding * 2 + 2, border);
            if (active) {
                Render2D.rounded(x + w - (HANDLE / 2), y + h - (HANDLE / 2),
                        HANDLE, HANDLE, 3, Colors.accentSoft());
            }
        }
        if (selected != null && selected.isEnabled()) {
            int x = screenX(selected);
            int y = screenY(selected);
            String label = selected.getName() + "   X " + selected.getX() + "   Y "
                    + selected.getY() + "   " + Math.round(selected.getScale() * 100.0F) + "%";
            int labelWidth = Fonts.widthScaled(label, 1.05F) + 16;
            int labelY = Math.max(60, y - 26);
            Render2D.rounded(x, labelY, labelWidth, 22, 5, Colors.PANEL);
            Render2D.outline(x, labelY, labelWidth, 22, Colors.alpha(Colors.accent(), 0x99));
            Fonts.textScaled(label, x + 8, labelY + 6, Colors.accentSoft(), false, 1.05F);
        }
    }

    private void drawProperties(int mouseX, int mouseY) {
        int x = propertyX();
        int y = propertyY();
        int panelHeight = PANEL_HEADER + (ROWS.length * PANEL_ROW) + 14;
        Render2D.panel(x, y, panelWidth(), panelHeight, 8, Colors.PANEL, Colors.LINE);
        Fonts.textScaled("POSITION & SCALE", x + 14, y + 10,
                Colors.DIM, false, 1.0F);
        if (selected == null) {
            Fonts.textScaled("Choose an element", x + 14, y + PANEL_HEADER + 18,
                    Colors.DIM, false, 1.0F);
            return;
        }
        for (int i = 0; i < ROWS.length; i++) {
            drawPropertyRow(i, x + 14, y + PANEL_HEADER + (i * PANEL_ROW),
                    panelWidth() - 28, mouseX, mouseY);
        }
    }

    private void drawPropertyRow(int index, int x, int y, int rowWidth,
            int mouseX, int mouseY) {
        float fraction = fraction(index);
        String value = valueLabel(index);
        Fonts.textScaled(ROWS[index], x, y + 4, Colors.DIM, false, 1.0F);
        int trackX = x + 62;
        int trackWidth = rowWidth - 62 - 52;
        boolean over = mouseX >= trackX && mouseX <= trackX + trackWidth
                && mouseY >= y && mouseY <= y + PANEL_ROW;
        Render2D.rounded(trackX, y + 14, trackWidth, 4, 2, Colors.LINE);
        int filled = Math.max(2, (int) (trackWidth * fraction));
        Render2D.rounded(trackX, y + 14, filled, 4, 2, Colors.accent());
        if (over || ROWS[index].equals(draggingRow)) {
            Render2D.rounded(trackX + filled - 5, y + 9, 10, 14, 5,
                    ROWS[index].equals(draggingRow) ? Colors.accentSoft() : Colors.TEXT);
        }
        Fonts.rightScaled(value, x + rowWidth, y + 4, Colors.TEXT, false, 1.0F);
    }

    private float fraction(int index) {
        if (selected == null) {
            return 0.0F;
        }
        if (index == 0) {
            return (float) selected.getX() / maxX();
        }
        if (index == 1) {
            return (float) selected.getY() / maxY();
        }
        return (selected.getScale() - HudModule.MIN_SCALE)
                / (HudModule.MAX_SCALE - HudModule.MIN_SCALE);
    }

    private String valueLabel(int index) {
        if (selected == null) {
            return "";
        }
        if (index == 0) {
            return Integer.toString(selected.getX());
        }
        if (index == 1) {
            return Integer.toString(selected.getY());
        }
        return Math.round(selected.getScale() * 100.0F) + "%";
    }

    private float maxX() {
        if (selected == null) {
            return 1.0F;
        }
        return Math.max(2.0F, (Render2D.scaledWidth() / hudScale())
                - selected.getScaledWidth() - HudManager.padding());
    }

    private float maxY() {
        if (selected == null) {
            return 1.0F;
        }
        return Math.max(2.0F, (Render2D.scaledHeight() / hudScale())
                - selected.getScaledHeight() - HudManager.padding());
    }

    private void applyRow(int index, float fraction) {
        if (selected == null || index < 0) {
            return;
        }
        float bounded = Math.max(0.0F, Math.min(1.0F, fraction));
        if (index == 0) {
            selected.setX(Math.round(bounded * maxX()));
        } else if (index == 1) {
            selected.setY(Math.round(bounded * maxY()));
        } else {
            selected.setScale(HudModule.MIN_SCALE
                    + ((HudModule.MAX_SCALE - HudModule.MIN_SCALE) * bounded));
        }
        Client.get().hud().clamp(selected);
    }

    private int propertyRow(int mouseX, int mouseY) {
        if (selected == null) {
            return -1;
        }
        int x = propertyX();
        int y = propertyY();
        if (mouseX < x || mouseX > x + panelWidth()
                || mouseY < y + PANEL_HEADER
                || mouseY > y + PANEL_HEADER + (ROWS.length * PANEL_ROW)) {
            return -1;
        }
        return (mouseY - y - PANEL_HEADER) / PANEL_ROW;
    }

    private float propertyFraction(int row, int mouseX) {
        int x = propertyX() + 14 + 62;
        int trackWidth = panelWidth() - 28 - 62 - 52;
        return trackWidth <= 0 ? 0.0F : (float) (mouseX - x) / trackWidth;
    }

    private void drawFooter(int mouseX, int mouseY) {
        if (width >= 600) {
            Fonts.textScaled("DRAG  MOVE     CORNER  RESIZE     ARROWS  PRECISE POSITION",
                    RAIL_X, height - 48, Colors.DIM, false, 1.0F);
        }
        int buttonWidth = buttonWidth();
        int total = buttonTotal();
        int x = width - total - 14;
        int y = height - BUTTON_HEIGHT - 12;
        button("RESET", x, y, mouseX, mouseY, false);
        button("SCALE", x + buttonWidth + BUTTON_GAP, y, mouseX, mouseY, false);
        button("DEFAULTS", x + ((buttonWidth + BUTTON_GAP) * 2), y, mouseX, mouseY, false);
        button("DONE", x + ((buttonWidth + BUTTON_GAP) * 3), y, mouseX, mouseY, true);
    }

    private void button(String label, int x, int y, int mouseX, int mouseY, boolean primary) {
        int buttonWidth = buttonWidth();
        boolean over = mouseX >= x && mouseX <= x + buttonWidth
                && mouseY >= y && mouseY <= y + BUTTON_HEIGHT;
        if (primary) {
            Render2D.gradient(x, y, buttonWidth, BUTTON_HEIGHT,
                    Colors.accent(), Colors.accentStrong());
        } else {
            Render2D.rounded(x, y, buttonWidth, BUTTON_HEIGHT, 6,
                    over ? Colors.SURFACE_HOVER : Colors.SURFACE);
            Render2D.outline(x, y, buttonWidth, BUTTON_HEIGHT,
                    over ? Colors.alpha(Colors.accent(), 0x88) : Colors.LINE);
        }
        Fonts.centeredScaled(label, x + (buttonWidth / 2), y + 9,
                primary ? 0xFFFFFFFF : (over ? Colors.TEXT : Colors.DIM), false, 1.0F);
    }

    private void switchPill(int x, int y, float value) {
        Render2D.rounded(x, y, 28, 14, 7,
                Colors.mix(Colors.SURFACE, Colors.accent(), value));
        Render2D.outline(x, y, 28, 14, Colors.mix(Colors.LINE, Colors.accentSoft(), value));
        Render2D.rounded(x + 2 + Math.round(value * 12.0F), y + 2, 10, 10, 5,
                Colors.mix(Colors.DIM, 0xFFFFFFFF, value));
    }

    private int railRow(int mouseX, int mouseY) {
        if (mouseX < RAIL_X || mouseX > RAIL_X + railWidth()) {
            return -1;
        }
        List<HudModule> elements = Client.get().modules().hud();
        for (int i = 0; i < elements.size(); i++) {
            int y = rowY(i);
            if (mouseY >= y && mouseY <= y + RAIL_ROW) {
                return i;
            }
        }
        return -1;
    }



    private HudModule hit(int mouseX, int mouseY) {
        List<HudModule> elements = Client.get().modules().hud();
        for (int i = elements.size() - 1; i >= 0; i--) {
            HudModule module = elements.get(i);
            if (!module.isEnabled()) {
                continue;
            }
            int x = screenX(module);
            int y = screenY(module);
            if (mouseX >= x && mouseX <= x + screenWidth(module)
                    && mouseY >= y && mouseY <= y + screenHeight(module)) {
                return module;
            }
        }
        return null;
    }

    private boolean onHandle(HudModule module, int mouseX, int mouseY) {
        int x = screenX(module) + screenWidth(module) - (HANDLE / 2);
        int y = screenY(module) + screenHeight(module) - (HANDLE / 2);
        return mouseX >= x - 2 && mouseX <= x + HANDLE + 2
                && mouseY >= y - 2 && mouseY <= y + HANDLE + 2;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            return;
        }
        if (clickButtons(mouseX, mouseY)) {
            return;
        }

        int row = propertyRow(mouseX, mouseY);
        if (row >= 0) {
            draggingRow = ROWS[row];
            applyRow(row, propertyFraction(row, mouseX));
            save();
            return;
        }

        int rail = railRow(mouseX, mouseY);
        if (rail >= 0) {
            HudModule module = Client.get().modules().hud().get(rail);
            if (mouseX >= RAIL_X + railWidth() - 48) {
                module.toggle();
                Dirty.mark();
                return;
            }
            selected = module;
            return;
        }

        HudModule under = hit(mouseX, mouseY);
        if (under == null) {
            selected = null;
            return;
        }
        selected = under;
        if (onHandle(under, mouseX, mouseY)) {
            resizing = true;
            dragging = null;
            return;
        }
        resizing = false;
        dragging = under;
        float hud = hudScale();
        grabX = HudPlacement.toHud(mouseX, hud) - under.getX();
        grabY = HudPlacement.toHud(mouseY, hud) - under.getY();
    }

    private boolean clickButtons(int mouseX, int mouseY) {
        int buttonWidth = buttonWidth();
        int total = buttonTotal();
        int x = width - total - 14;
        int y = height - BUTTON_HEIGHT - 12;
        if (mouseY < y || mouseY > y + BUTTON_HEIGHT) {
            return false;
        }
        if (mouseX >= x && mouseX <= x + buttonWidth) {
            if (selected != null) {
                selected.resetPlacement();
                Client.get().hud().clamp(selected);
            }
            save();
            return true;
        }
        int scaleX = x + buttonWidth + BUTTON_GAP;
        if (mouseX >= scaleX && mouseX <= scaleX + buttonWidth) {
            if (selected != null) {
                selected.setScale(1.0F);
                Client.get().hud().clamp(selected);
            }
            save();
            return true;
        }
        int defaultsX = x + ((buttonWidth + BUTTON_GAP) * 2);
        if (mouseX >= defaultsX && mouseX <= defaultsX + buttonWidth) {
            List<HudModule> elements = Client.get().modules().hud();
            for (int i = 0; i < elements.size(); i++) {
                HudModule element = elements.get(i);
                element.resetPlacement();
                element.resetSettings();
            }
            save();
            return true;
        }
        int doneX = x + ((buttonWidth + BUTTON_GAP) * 3);
        if (mouseX >= doneX && mouseX <= doneX + buttonWidth) {
            save();
            closing = true;
            return true;
        }
        return false;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton,
            long timeSinceLastClick) {
        if (draggingRow != null) {
            applyRow(rowIndexOf(draggingRow), propertyFraction(rowIndexOf(draggingRow), mouseX));
            return;
        }
        if (dragging == null && !resizing) {
            return;
        }
        float hud = hudScale();
        if (resizing) {
            if (selected == null) {
                resizing = false;
                return;
            }
            float elementWidth = Math.max(1.0F, selected.getWidth());
            selected.setScale((HudPlacement.toHud(mouseX, hud) - selected.getX()) / elementWidth);
            Client.get().hud().clamp(selected);
            return;
        }
        dragging.setX(Math.round(HudPlacement.toHud(mouseX, hud) - grabX));
        dragging.setY(Math.round(HudPlacement.toHud(mouseY, hud) - grabY));
        Client.get().hud().clamp(dragging);
    }

    private static int rowIndexOf(String name) {
        for (int i = 0; i < ROWS.length; i++) {
            if (ROWS[i].equals(name)) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (draggingRow != null) {
            draggingRow = null;
            save();
            return;
        }
        if (dragging == null && !resizing) {
            return;
        }
        if (dragging != null) {
            Client.get().hud().clamp(dragging);
        }
        dragging = null;
        resizing = false;
        save();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || selected == null) {
            return;
        }
        int mouseX = (Mouse.getEventX() * width) / Math.max(1, mc.displayWidth);
        int mouseY = height - ((Mouse.getEventY() * height) / Math.max(1, mc.displayHeight)) - 1;
        if (hit(mouseX, mouseY) != selected) {
            return;
        }
        selected.setScale(selected.getScale() + (wheel > 0 ? 0.05F : -0.05F));
        Client.get().hud().clamp(selected);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (selected != null && dragging == null && arrow(keyCode)) {
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            save();
            closing = true;
        }
    }

    private boolean arrow(int keyCode) {
        int step = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) ? 5 : 1;
        if (keyCode == Keyboard.KEY_LEFT) {
            selected.setX(selected.getX() - step);
        } else if (keyCode == Keyboard.KEY_RIGHT) {
            selected.setX(selected.getX() + step);
        } else if (keyCode == Keyboard.KEY_UP) {
            selected.setY(selected.getY() - step);
        } else if (keyCode == Keyboard.KEY_DOWN) {
            selected.setY(selected.getY() + step);
        } else {
            return false;
        }
        Client.get().hud().clamp(selected);
        Dirty.mark();
        return true;
    }

    private void save() {
        Dirty.mark();
        Client.get().config().flush();
    }

    @Override
    public void onGuiClosed() {
        save();
    }
}
