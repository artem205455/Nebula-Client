package com.nebula.client.hud;

import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * The HUD editor: move an element, size it, and switch it on or off, in place.
 *
 * <p>The elements are drawn exactly as the game draws them, at the interface
 * scale and at each element's own scale; every drag is converted back into HUD
 * units, so what you see is what will be there in a match. The selected element
 * keeps a frame and a name, because an editor whose selection cannot be seen is
 * an editor in which you cannot tell what you are moving.</p>
 *
 * <p>Four things can be changed and each is saved as it is changed: a body drag
 * moves, the bottom-right handle resizes, the position panel sets X, Y and the
 * scale by number, and the arrow keys nudge a pixel at a time for a layout that
 * has to be exact. The rail switches an element on or off, RESET puts the
 * position back, SCALE the size, and DEFAULTS every element's. Positions,
 * scales and toggles are saved on release and on close.</p>
 */
public final class HudEditorScreen extends GuiScreen {

    private static final int RAIL_WIDTH = 116;
    private static final int RAIL_ROW = 13;
    private static final int RAIL_MARGIN = 8;
    private static final int HANDLE = 8;
    private static final int BUTTON_WIDTH = 66;
    private static final int BUTTON_HEIGHT = 18;
    private static final int BUTTON_GAP = 6;

    /** The position panel: three rows — X, Y and the element's own scale. */
    private static final int PANEL_WIDTH = 148;
    private static final int PANEL_ROW = 22;
    private static final int PANEL_HEADER = 14;
    private static final String[] PANEL_LABELS = {"X", "Y", "SCALE"};

    private HudModule selected;
    private HudModule dragging;

    /** Which row of the position panel is being dragged, or none. */
    private String draggingRow;

    private float grabX;
    private float grabY;
    private boolean resizing;
    private float fade;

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
        return HudPlacement.toScreen(module.getScaledWidth(), hudScale());
    }

    private int screenHeight(HudModule module) {
        return HudPlacement.toScreen(module.getScaledHeight(), hudScale());
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = Client.get().config().interfaceSettings().isAnimating()
                ? Animations.frameDelta() : 1.0F;
        fade = Animations.approach(fade, 1.0F, 1.0F / Animations.FADE, dt);

        Render2D.rect(0, 0, width, height, Colors.scaleAlpha(Colors.SCRIM, fade));
        Client.get().hud().drawAll();

        drawRail();
        drawSelection();
        drawPosition(mouseX, mouseY);
        drawHint();
        drawButtons(mouseX, mouseY);
    }

    /**
     * The rail sits on the right, opposite the HUD's own column.
     *
     * <p>Every default element is at the left edge, so a rail there covered the
     * watermark and the element the player came to move. The side of the screen
     * the HUD does not use is the side the list belongs on.</p>
     */
    private int railX() {
        return Math.max(RAIL_MARGIN, width - RAIL_WIDTH - RAIL_MARGIN);
    }

    private int railY() {
        return RAIL_MARGIN;
    }

    private void drawRail() {
        List<HudModule> elements = Client.get().modules().hud();
        int height = RAIL_ROW + (elements.size() * RAIL_ROW) + 4;
        Render2D.panel(railX(), railY(), RAIL_WIDTH, height, 4, Colors.PANEL, Colors.LINE);
        Fonts.label("HUD", railX() + 7, railY() + 4, Colors.DIM);

        for (int i = 0; i < elements.size(); i++) {
            HudModule module = elements.get(i);
            int y = rowY(i);
            boolean active = module == selected;
            if (active) {
                Render2D.rounded(railX() + 3, y, RAIL_WIDTH - 6, RAIL_ROW - 2, 3,
                        Colors.SURFACE_HOVER);
                Render2D.rect(railX() + 3, y + 2, 2, RAIL_ROW - 6, Colors.accent());
            }
            int colour = active ? Colors.TEXT
                    : (module.isEnabled() ? Colors.DIM : Colors.alpha(Colors.DIM, 0x88));
            Fonts.text(Fonts.truncate(module.getName(), RAIL_WIDTH - 40), railX() + 11, y + 2,
                    colour, false);
            switchPill(railX() + RAIL_WIDTH - 25, y + 2, module.isEnabled() ? 1.0F : 0.0F);
        }
    }

    private int rowY(int index) {
        return railY() + RAIL_ROW + 2 + (index * RAIL_ROW);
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
            Render2D.outline(x - 1, y - 1, w + 2, h + 2, border);
            if (active) {
                // The handle says what can be resized; without it the frame is
                // only a highlight and the scale is a hidden gesture.
                Render2D.rect(x + w - (HANDLE / 2), y + h - (HANDLE / 2), HANDLE, HANDLE,
                        Colors.accentSoft());
            }
        }
        if (selected != null && selected.isEnabled()) {
            int x = screenX(selected);
            int y = screenY(selected);
            String label = selected.getName() + "  X " + selected.getX() + "  Y "
                    + selected.getY() + "  " + Math.round(selected.getScale() * 100.0F) + "%";
            int labelWidth = Fonts.width(label) + 8;
            int labelY = Math.max(1, y - 13);
            Render2D.rounded(x, labelY, labelWidth, 11, 2, Colors.PANEL);
            Fonts.text(label, x + 4, labelY + 1, Colors.accentSoft(), false);
        }
    }

    private void drawHint() {
        Fonts.text("Drag to move  ·  corner to resize  ·  arrows to nudge",
                10, 10, Colors.DIM, false);
        if (selected == null) {
            Fonts.text("Choose an element in the list to move it.",
                    10, 21, Colors.DIM, false);
        }
    }

    /**
     * The position panel, bottom left above the buttons: X, Y and the scale of
     * the selected element, each a row that can be dragged or nudged with the
     * arrows, with the live value at the right.
     *
     * <p>It sits above the button row rather than beside it, so the two never
     * collide on a narrow screen; the rail holds the element list on the right,
     * where the HUD itself is not.</p>
     */
    private void drawPosition(int mouseX, int mouseY) {
        if (selected == null) {
            return;
        }
        int x = 10;
        int y = height - BUTTON_HEIGHT - 10 - (PANEL_HEADER + (PANEL_LABELS.length * PANEL_ROW)) - 8;
        int width = PANEL_WIDTH;
        int height = PANEL_HEADER + (PANEL_LABELS.length * PANEL_ROW);
        Render2D.panel(x, y, width, height, 4, Colors.PANEL, Colors.LINE);
        Fonts.label(selected.getName(), x + 7, y + 4, Colors.DIM);
        for (int i = 0; i < PANEL_LABELS.length; i++) {
            drawPositionRow(i, x + 7, y + PANEL_HEADER + (i * PANEL_ROW), width - 14,
                    mouseX, mouseY);
        }
    }

    private void drawPositionRow(int index, int x, int y, int width, int mouseX, int mouseY) {
        float fraction = fraction(index);
        String value = label(index);
        Fonts.label(PANEL_LABELS[index], x, y + 3, Colors.DIM);
        int trackX = x + 24;
        int trackWidth = width - 24 - (Fonts.width(value) + 8);
        boolean over = mouseX >= trackX && mouseX <= trackX + trackWidth
                && mouseY >= y && mouseY <= y + PANEL_ROW;
        Render2D.rect(trackX, y + 10, trackWidth, 3, Colors.LINE);
        int filled = Math.max(1, (int) (trackWidth * fraction));
        Render2D.horizontalGradient(trackX, y + 10, filled, 3,
                Colors.accentStrong(), Colors.accent());
        if (over || PANEL_LABELS[index].equals(draggingRow)) {
            Render2D.rect(trackX + filled - 1, y + 8, 3, 7,
                    PANEL_LABELS[index].equals(draggingRow) ? Colors.accent() : Colors.DIM);
        }
        Fonts.right(value, x + width, y + 3, Colors.TEXT, false);
    }

    /** 0..1 of the selected element's value on the row. */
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

    /** The row's value, as it is shown at the right of the track. */
    private String label(int index) {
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

    /** The far edge an element may be dragged to, in HUD units. */
    private float maxX() {
        return Math.max(24.0F, (Render2D.scaledWidth() / hudScale()) - 24.0F);
    }

    private float maxY() {
        return Math.max(24.0F, (Render2D.scaledHeight() / hudScale()) - 24.0F);
    }

    /** Sets the selected element's value from a row and a 0..1 fraction. */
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

    /** Which panel row the mouse is on, or -1. */
    private int positionRow(int mouseX, int mouseY) {
        if (selected == null) {
            return -1;
        }
        int x = 10;
        int y = height - BUTTON_HEIGHT - 10 - (PANEL_HEADER + (PANEL_LABELS.length * PANEL_ROW)) - 8;
        if (mouseX < x || mouseX > x + PANEL_WIDTH) {
            return -1;
        }
        if (mouseY < y + PANEL_HEADER || mouseY > y + PANEL_HEADER + (PANEL_LABELS.length * PANEL_ROW)) {
            return -1;
        }
        return (mouseY - y - PANEL_HEADER) / PANEL_ROW;
    }

    private void drawButtons(int mouseX, int mouseY) {
        int total = (BUTTON_WIDTH * 4) + (BUTTON_GAP * 3);
        int x = (width - total) / 2;
        int y = height - BUTTON_HEIGHT - 10;
        button("RESET", x, y, mouseX, mouseY, false);
        button("SCALE", x + BUTTON_WIDTH + BUTTON_GAP, y, mouseX, mouseY, false);
        button("DEFAULTS", x + ((BUTTON_WIDTH + BUTTON_GAP) * 2), y, mouseX, mouseY, false);
        button("DONE", x + ((BUTTON_WIDTH + BUTTON_GAP) * 3), y, mouseX, mouseY, true);
    }

    private void button(String label, int x, int y, int mouseX, int mouseY, boolean primary) {
        boolean over = mouseX >= x && mouseX <= x + BUTTON_WIDTH
                && mouseY >= y && mouseY <= y + BUTTON_HEIGHT;
        if (primary) {
            Render2D.gradient(x, y, BUTTON_WIDTH, BUTTON_HEIGHT,
                    Colors.accent(), Colors.accentStrong());
        } else {
            Render2D.rect(x, y, BUTTON_WIDTH, BUTTON_HEIGHT,
                    over ? Colors.SURFACE_HOVER : Colors.SURFACE);
            Render2D.outline(x, y, BUTTON_WIDTH, BUTTON_HEIGHT,
                    over ? Colors.alpha(Colors.accent(), 0x88) : Colors.LINE);
        }
        Fonts.centered(label, x + (BUTTON_WIDTH / 2), y + 5,
                primary ? 0xFFFFFFFF : (over ? Colors.TEXT : Colors.DIM), false);
    }

    private void switchPill(int x, int y, float value) {
        Render2D.rect(x, y, 20, 10, Colors.mix(Colors.SURFACE, Colors.accent(), value));
        Render2D.outline(x, y, 20, 10, Colors.mix(Colors.LINE, Colors.accentSoft(), value));
        Render2D.rect(x + 1 + Math.round(value * 10.0F), y + 1, 8, 8,
                Colors.mix(Colors.DIM, 0xFFFFFFFF, value));
    }

    /* ------------------------------------------------------------------ */
    // Hit testing and dragging, in the same space the eye sees
    /* ------------------------------------------------------------------ */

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

    private int railRow(int mouseX, int mouseY) {
        if (mouseX < railX() || mouseX > railX() + RAIL_WIDTH) {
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

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            return;
        }
        if (clickButtons(mouseX, mouseY)) {
            return;
        }
        int row = positionRow(mouseX, mouseY);
        if (row >= 0) {
            // The panel's track: a click jumps, a drag slides.
            draggingRow = PANEL_LABELS[row];
            applyRow(row, panelFraction(row, mouseX));
            save();
            return;
        }
        int rail = railRow(mouseX, mouseY);
        if (rail >= 0) {
            HudModule module = Client.get().modules().hud().get(rail);
            if (mouseX >= railX() + RAIL_WIDTH - 27) {
                // The pill is the element's own switch, so an element the
                // player does not want is switched off where it is listed.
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

    /** The 0..1 position of a click on a position panel row's track. */
    private float panelFraction(int row, int mouseX) {
        int x = 10 + 7 + 24;
        int width = PANEL_WIDTH - 14 - 24 - (Fonts.width(label(row)) + 8);
        if (width <= 0) {
            return 0.0F;
        }
        return (float) (mouseX - x) / width;
    }

    private boolean clickButtons(int mouseX, int mouseY) {
        int total = (BUTTON_WIDTH * 4) + (BUTTON_GAP * 3);
        int x = (width - total) / 2;
        int y = height - BUTTON_HEIGHT - 10;
        if (mouseY < y || mouseY > y + BUTTON_HEIGHT) {
            return false;
        }
        if (mouseX >= x && mouseX <= x + BUTTON_WIDTH) {
            // RESET: the position, and only the position.
            if (selected != null) {
                selected.setX(selected.getDefaultX());
                selected.setY(selected.getDefaultY());
                Client.get().hud().clamp(selected);
                Dirty.mark();
            }
            save();
            return true;
        }
        int scaleX = x + BUTTON_WIDTH + BUTTON_GAP;
        if (mouseX >= scaleX && mouseX <= scaleX + BUTTON_WIDTH) {
            // SCALE: back to the size the element was drawn at.
            if (selected != null) {
                selected.setScale(1.0F);
                Client.get().hud().clamp(selected);
                Dirty.mark();
            }
            save();
            return true;
        }
        int defaultsX = x + ((BUTTON_WIDTH + BUTTON_GAP) * 2);
        if (mouseX >= defaultsX && mouseX <= defaultsX + BUTTON_WIDTH) {
            List<HudModule> elements = Client.get().modules().hud();
            for (int i = 0; i < elements.size(); i++) {
                HudModule element = elements.get(i);
                element.resetPlacement();
                element.resetSettings();
            }
            save();
            return true;
        }
        int doneX = x + ((BUTTON_WIDTH + BUTTON_GAP) * 3);
        if (mouseX >= doneX && mouseX <= doneX + BUTTON_WIDTH) {
            save();
            mc.displayGuiScreen(null);
            return true;
        }
        return false;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton,
            long timeSinceLastClick) {
        if (draggingRow != null) {
            applyRow(rowIndexOf(draggingRow), panelFraction(rowIndexOf(draggingRow), mouseX));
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

    /** The index of a position panel row by its label. */
    private static int rowIndexOf(String name) {
        for (int i = 0; i < PANEL_LABELS.length; i++) {
            if (PANEL_LABELS[i].equals(name)) {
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
        // The wheel is the fine adjustment next to the handle's coarse one.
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
            mc.displayGuiScreen(null);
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
