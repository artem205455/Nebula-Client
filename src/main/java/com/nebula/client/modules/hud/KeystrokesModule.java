package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * WASD and the mouse buttons, in the installer's key row: a surface rectangle,
 * the accent gradient when pressed, nothing else.
 */
public final class KeystrokesModule extends HudModule {

    private static final int SIZE = 16;
    private static final int GAP = 2;
    private static final int WIDE = ((SIZE * 3) + (GAP * 2) - GAP) / 2;

    public KeystrokesModule() {
        super("keystrokes", "Keystrokes", "Movement keys and mouse buttons, live.", 4, 90);
    }

    @Override
    public int getWidth() {
        return (SIZE * 3) + (GAP * 2);
    }

    @Override
    public int getHeight() {
        return (SIZE * 3) + (GAP * 2);
    }

    @Override
    public void renderHud(int x, int y) {
        Minecraft mc = Minecraft.getMinecraft();
        int middle = y + SIZE + GAP;
        int bottom = y + ((SIZE + GAP) * 2);

        box(x + SIZE + GAP, y, SIZE, "W", isDown(mc.gameSettings.keyBindForward));
        box(x, middle, SIZE, "A", isDown(mc.gameSettings.keyBindLeft));
        box(x + SIZE + GAP, middle, SIZE, "S", isDown(mc.gameSettings.keyBindBack));
        box(x + ((SIZE + GAP) * 2), middle, SIZE, "D", isDown(mc.gameSettings.keyBindRight));
        box(x, bottom, WIDE, "LMB", isDown(mc.gameSettings.keyBindAttack));
        box(x + WIDE + GAP, bottom, WIDE, "RMB", isDown(mc.gameSettings.keyBindUseItem));
    }

    private void box(int x, int y, int width, String label, boolean active) {
        if (active) {
            Render2D.gradient(x, y, width, SIZE, Colors.accent(), Colors.accentStrong());
        } else {
            Render2D.rect(x, y, width, SIZE, Colors.SURFACE);
        }
        Fonts.centered(label, x + (width / 2), y + ((SIZE - 8) / 2),
                active ? 0xFFFFFFFF : Colors.DIM, false);
    }

    /** A binding may be a mouse button, which Minecraft stores as -100 + button. */
    private boolean isDown(KeyBinding binding) {
        int code = binding.getKeyCode();
        if (code < 0) {
            return Mouse.isButtonDown(code + 100);
        }
        return Keyboard.isKeyDown(code);
    }
}
