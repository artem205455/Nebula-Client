package com.nebula.client.ui;

import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Render2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * The common frame of every client screen: the graphite field, one accent
 * hairline at the top left, a short fade in, a list of buttons and a way back.
 *
 * <p>Screens do not paint the game behind them: the installer has no blurred
 * backdrop either, only its own surface. What changes between screens is the
 * content, not the frame.</p>
 */
public abstract class UiScreen extends GuiScreen {

    protected final GuiScreen parent;
    protected final List<NebulaButton> buttons = new ArrayList<NebulaButton>();
    protected float fade;

    protected UiScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        buttons.clear();
        build(buttons);
        fade = 0.0F;
    }

    /** Adds this screen's buttons; called from {@link #initGui()} so a resize rebuilds them. */
    protected abstract void build(List<NebulaButton> buttons);

    protected static Minecraft minecraft() {
        return Minecraft.getMinecraft();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    protected void drawBackdrop() {
        Render2D.rect(0, 0, width, height, Colors.BG);
        int accentWidth = Math.max(120, width / 3);
        Render2D.horizontalGradient(0, 0, accentWidth, 1,
                Colors.alpha(Colors.accent(), 0xFF), Colors.alpha(Colors.accent(), 0x00));
    }

    /** Advances the screen fade and returns the frame delta to pass down. */
    protected float frameDelta() {
        float dt = Animations.screenDelta();
        float speed = 1.0F / Animations.FADE;
        fade = Animations.approach(fade, 1.0F, speed, dt);
        return dt;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            return;
        }
        for (int i = 0; i < buttons.size(); i++) {
            if (buttons.get(i).click(mouseX, mouseY)) {
                return;
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            minecraft().displayGuiScreen(parent);
        }
    }
}
