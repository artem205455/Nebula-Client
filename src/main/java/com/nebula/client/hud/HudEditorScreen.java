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

/**
 * Drag the HUD where you want it.
 *
 * <p>The elements are drawn exactly as the game draws them, at the interface
 * scale; the drag is converted back into HUD units, so what you see is what will
 * be there in a match. Positions are saved on release.</p>
 */
public final class HudEditorScreen extends GuiScreen {

    private HudModule dragging;
    private int grabX;
    private int grabY;
    private float fade;

    @Override
    public void initGui() {
        fade = 0.0F;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = Client.get().config().interfaceSettings().isAnimating() ? Animations.delta() : 1.0F;
        fade = Animations.approach(fade, 1.0F, 1.0F / Animations.FADE, dt);

        Render2D.rect(0, 0, width, height, Colors.scaleAlpha(Colors.SCRIM, fade));
        Client.get().hud().drawAll();

        HudModule under = hit(mouseX, mouseY);
        if (under != null) {
            float scale = Client.get().hud().scale();
            int x = Math.round(under.getX() * scale) - 3;
            int y = Math.round(under.getY() * scale) - 3;
            int w = Math.round(under.getWidth() * scale) + 6;
            int h = Math.round(under.getHeight() * scale) + 6;
            Render2D.outline(x, y, w, h, Colors.alpha(Colors.accent(), 0xA0));
            Fonts.text(under.getName(), x, y - 11, Colors.accentSoft(), false);
        }

        Fonts.label("HUD EDITOR", 14, 12, Colors.TEXT);
        Fonts.text("Drag an element to move it. Esc finishes and saves.", 14, 24, Colors.DIM, false);
    }

    private HudModule hit(int mouseX, int mouseY) {
        float scale = Client.get().hud().scale();
        float x = mouseX / scale;
        float y = mouseY / scale;
        List<HudModule> elements = Client.get().modules().hud();
        for (int i = elements.size() - 1; i >= 0; i--) {
            HudModule module = elements.get(i);
            if (!module.isEnabled()) {
                continue;
            }
            boolean insideX = x >= module.getX() && x <= module.getX() + module.getWidth();
            boolean insideY = y >= module.getY() && y <= module.getY() + module.getHeight();
            if (insideX && insideY) {
                return module;
            }
        }
        return null;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            return;
        }
        HudModule module = hit(mouseX, mouseY);
        if (module == null) {
            return;
        }
        float scale = Client.get().hud().scale();
        dragging = module;
        grabX = Math.round((mouseX / scale) - module.getX());
        grabY = Math.round((mouseY / scale) - module.getY());
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (dragging == null) {
            return;
        }
        float scale = Client.get().hud().scale();
        dragging.setX(Math.round((mouseX / scale) - grabX));
        dragging.setY(Math.round((mouseY / scale) - grabY));
        Client.get().hud().clamp(dragging);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (dragging == null) {
            return;
        }
        Client.get().hud().clamp(dragging);
        dragging = null;
        Dirty.mark();
        Client.get().config().flush();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            Dirty.mark();
            Client.get().config().flush();
            mc.displayGuiScreen(null);
        }
    }
}
