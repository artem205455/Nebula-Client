package com.nebula.client.ui;

import com.nebula.client.clickgui.ClickGuiScreen;
import com.nebula.client.core.Brand;
import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.core.Keybinds;
import com.nebula.client.hud.HudEditorScreen;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.BrandMark;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Glyphs;
import com.nebula.client.rendering.Render2D;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * The compact Nebula menu, on Right Shift.
 *
 * <p>Two ways in and nothing else: {@code Mods}, which opens the ClickGUI, and the
 * pencil, which opens the HUD editor. They are two functions because they are two
 * jobs — one changes what the client does, the other moves what it shows — and
 * folding either into the other would make the HUD editor a page of the module
 * menu again.</p>
 *
 * <p>It is the installer's window at a size that is a menu rather than a panel:
 * 236 px, the mark and the version at the top, two tiles, one hairline. The game
 * runs behind it, dimmed by a scrim, because it is an overlay on a match.</p>
 */
public final class NebulaMenuScreen extends UiScreen {

    private static final int PANEL_WIDTH = 236;
    private static final int PANEL_HEIGHT = 116;
    private static final int PAD = 10;
    private static final int HEADER = 30;
    private static final int TILE_HEIGHT = 44;
    private static final int RADIUS = 4;

    private final float[] hover = new float[2];

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;

    public NebulaMenuScreen() {
        super(null);
    }

    @Override
    protected void build(List<NebulaButton> buttons) {
        // The panel is its own layout: two tiles, drawn and clicked from the
        // same rectangles, so a click can never land somewhere the eye did not
        // see.
    }

    private void measure() {
        panelWidth = Math.min(PANEL_WIDTH, width - 16);
        panelHeight = Math.min(PANEL_HEIGHT, height - 16);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
    }

    private int tileWidth() {
        return (panelWidth - (PAD * 3)) / 2;
    }

    private int tileY() {
        return panelY + HEADER;
    }

    private int firstTileX() {
        return panelX + PAD;
    }

    private int secondTileX() {
        return firstTileX() + tileWidth() + PAD;
    }

    private boolean insideTile(int tileX, int mouseX, int mouseY) {
        return mouseX >= tileX && mouseX <= tileX + tileWidth()
                && mouseY >= tileY() && mouseY <= tileY() + TILE_HEIGHT;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = frameDelta();
        measure();

        Render2D.rect(0, 0, width, height, Colors.scrim(0xB0));
        Render2D.panel(panelX, panelY, panelWidth, panelHeight, RADIUS,
                Colors.PANEL, Colors.LINE);

        BrandMark.draw(panelX + PAD, panelY + 8, 18.0F);
        Fonts.text("NEBULA", panelX + PAD + 24, panelY + 9, Colors.TEXT, false);
        Render2D.rect(panelX + PAD + 24, panelY + 20, 28, 1, Colors.accent());
        Fonts.right(Brand.VERSION, (panelX + panelWidth) - PAD, panelY + 10, Colors.DIM, false);

        tile(0, firstTileX(), "modules", "MODS", "Modules and settings", mouseX, mouseY, dt);
        tile(1, secondTileX(), "pencil", "HUD", "Move and scale the HUD", mouseX, mouseY, dt);

        Keybinds keybinds = Client.get().keybinds();
        Fonts.text(keybinds == null ? "RSHIFT CLOSES"
                : Fonts.uppercase(keybinds.clickGuiKeyName()) + " CLOSES",
                panelX + PAD, (panelY + panelHeight) - 14, Colors.DIM, false);
        Fonts.right("ESC", (panelX + panelWidth) - PAD, (panelY + panelHeight) - 14,
                Colors.DIM, false);
    }

    private void tile(int index, int x, String glyph, String title, String about,
            int mouseX, int mouseY, float dt) {
        boolean over = insideTile(x, mouseX, mouseY);
        hover[index] = Animations.approach(hover[index], over ? 1.0F : 0.0F, 10.0F, dt);
        int surface = Colors.mix(Colors.SURFACE, Colors.SURFACE_HOVER, hover[index]);
        int border = Colors.mix(Colors.LINE, Colors.alpha(Colors.accent(), 0x88), hover[index]);
        Render2D.panel(x, tileY(), tileWidth(), TILE_HEIGHT, 3, surface, border);
        Glyphs.draw(glyph, x + 8, tileY() + 9, Colors.mix(Colors.DIM, Colors.accentSoft(), hover[index]));
        Fonts.label(title, x + 22, tileY() + 9, Colors.mix(Colors.DIM, Colors.TEXT, hover[index]));
        Fonts.text(Fonts.truncate(about, tileWidth() - 16), x + 8, tileY() + 25, Colors.DIM, false);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            return;
        }
        measure();
        if (insideTile(firstTileX(), mouseX, mouseY)) {
            save();
            minecraft().displayGuiScreen(new ClickGuiScreen());
            return;
        }
        if (insideTile(secondTileX(), mouseX, mouseY)) {
            save();
            minecraft().displayGuiScreen(new HudEditorScreen());
            return;
        }
        if (mouseX < panelX || mouseX > panelX + panelWidth
                || mouseY < panelY || mouseY > panelY + panelHeight) {
            save();
            minecraft().displayGuiScreen(null);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        Keybinds keybinds = Client.get().keybinds();
        if (keyCode == Keyboard.KEY_ESCAPE
                || (keybinds != null && keyCode == keybinds.clickGuiKeyCode())) {
            // Esc and the menu's own key both close it, which is what makes the
            // key a toggle rather than a one-way door.
            save();
            minecraft().displayGuiScreen(null);
        }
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
