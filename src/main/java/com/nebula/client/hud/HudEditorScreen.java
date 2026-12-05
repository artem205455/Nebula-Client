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
 * <p>Three things can be changed and three things are how they are saved: a body
 * drag moves, the bottom-right handle resizes, the rail switches an element on
 * or off, and the arrow keys move it a pixel at a time for a layout that has to
 * be exact. Positions, scales and toggles are saved on release and on close.</p>
 */
public final class HudEditorScreen extends GuiScreen {

    private static final int RAIL_WIDTH = 116;
    private static final int RAIL_ROW = 13;
    private static final int RAIL_MARGIN = 8;
    private static final int HANDLE = 8;
    private static final int BUTTON_WIDTH = 78;
    private static final int BUTTON_HEIGHT = 18;
    private static final int BUTTON_GAP = 6;

    private HudModule selected;
    private HudModule dragging;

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
        return Math.round(module.getX() * hudScale());
    }

    private int screenY(HudModule module) {
        return Math.round(module.getY() * hudScale());
    }

    private int screenWidth(HudModule module) {
        return Math.round(module.getScaledWidth() * hudScale());
    }

    private int screenHeight(HudModule module) {
        return Math.round(module.getScaledHeight() * hudScale());
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = Client.get().config().interfaceSettings().isAnimating() ? Animations.delta() : 1.0F;
        fade = Animations.approach(fade, 1.0F, 1.0F / Animations.FADE, dt);

        Render2D.rect(0, 0, width, height, Colors.scaleAlpha(Colors.SCRIM, fade));
        Client.get().hud().drawAll();

        drawRail();
        drawSelection();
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
            String label = selected.getName() + "  " + Math.round(selected.getScale() * 100.0F) + "%";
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

    private void drawButtons(int mouseX, int mouseY) {
        int total = (BUTTON_WIDTH * 3) + (BUTTON_GAP * 2);
        int x = (width - total) / 2;
        int y = height - BUTTON_HEIGHT - 10;
        button("RESET", x, y, mouseX, mouseY, false);
        button("DEFAULTS", x + BUTTON_WIDTH + BUTTON_GAP, y, mouseX, mouseY, false);
        button("DONE", x + ((BUTTON_WIDTH + BUTTON_GAP) * 2), y, mouseX, mouseY, true);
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
        int row = railRow(mouseX, mouseY);
        if (row >= 0) {
            HudModule module = Client.get().modules().hud().get(row);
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
        grabX = (mouseX / hud) - under.getX();
        grabY = (mouseY / hud) - under.getY();
    }

    private boolean clickButtons(int mouseX, int mouseY) {
        int total = (BUTTON_WIDTH * 3) + (BUTTON_GAP * 2);
        int x = (width - total) / 2;
        int y = height - BUTTON_HEIGHT - 10;
        if (mouseY < y || mouseY > y + BUTTON_HEIGHT) {
            return false;
        }
        if (mouseX >= x && mouseX <= x + BUTTON_WIDTH) {
            if (selected != null) {
                selected.resetPlacement();
                Client.get().hud().clamp(selected);
                save();
            }
            return true;
        }
        int defaultsX = x + BUTTON_WIDTH + BUTTON_GAP;
        if (mouseX >= defaultsX && mouseX <= defaultsX + BUTTON_WIDTH) {
            List<HudModule> elements = Client.get().modules().hud();
            for (int i = 0; i < elements.size(); i++) {
                elements.get(i).resetPlacement();
            }
            save();
            return true;
        }
        int doneX = x + ((BUTTON_WIDTH + BUTTON_GAP) * 2);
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
            selected.setScale(((mouseX / hud) - selected.getX()) / elementWidth);
            Client.get().hud().clamp(selected);
            return;
        }
        dragging.setX(Math.round((mouseX / hud) - grabX));
        dragging.setY(Math.round((mouseY / hud) - grabY));
        Client.get().hud().clamp(dragging);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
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
