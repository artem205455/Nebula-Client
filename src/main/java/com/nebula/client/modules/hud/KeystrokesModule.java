package com.nebula.client.modules.hud;

import com.nebula.client.core.Client;
import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * WASD, the mouse buttons and the click rate, as one row of keys.
 *
 * <p>Every key is a surface rectangle with a hairline, filled by the accent as it
 * goes down — the installer's own key row rather than a debug grid. Size and
 * contents are settings, so the element is the size the player wants instead of
 * one fixed 16 px cell; presses ease towards their state rather than snapping,
 * which is what makes six keys read as one element.</p>
 */
public final class KeystrokesModule extends HudModule {

    private static final int KEYS = 6;

    private final Setting.Num size =
            add(new Setting.Num("size", "Key size", 16.0D, 12.0D, 22.0D, 1.0D));
    private final Setting.Bool mouse =
            add(new Setting.Bool("mouse", "Mouse buttons", true));
    private final Setting.Bool cps =
            add(new Setting.Bool("cps", "Clicks per second", true));

    private final Clicks clicks = new Clicks();
    private final float[] pressed = new float[KEYS];

    public KeystrokesModule() {
        super("keystrokes", "Keystrokes", "Movement keys and mouse buttons, live.", 8, 126);
    }

    /** The gap keeps its 2 : 16 proportion, so a larger key has a larger gap. */
    private int cell() {
        return size.getInt();
    }

    private int gap() {
        return Math.max(1, Math.round(cell() / 8.0F));
    }

    private int rowHeight() {
        return cell() + gap();
    }

    private int rows() {
        return mouse.getValue() ? 3 : 2;
    }

    @Override
    public int getWidth() {
        return (cell() * 3) + (gap() * 2);
    }

    @Override
    public int getHeight() {
        return ((rows() * rowHeight()) - gap()) + (cps.getValue() ? gap() + 9 : 0);
    }

    @Override
    public void onTick() {
        clicks.sample();
    }

    @Override
    public void onDisable() {
        clicks.clear();
        for (int i = 0; i < pressed.length; i++) {
            pressed[i] = 0.0F;
        }
    }

    @Override
    public void renderHud(int x, int y) {
        Minecraft mc = Minecraft.getMinecraft();
        int cell = cell();
        int gap = gap();
        int row = rowHeight();
        int wide = ((cell * 3) + (gap * 2) - gap) / 2;

        box(x + row, y, cell, "W", 0, isDown(mc.gameSettings.keyBindForward));
        box(x, y + row, cell, "A", 1, isDown(mc.gameSettings.keyBindLeft));
        box(x + row, y + row, cell, "S", 2, isDown(mc.gameSettings.keyBindBack));
        box(x + (row * 2), y + row, cell, "D", 3, isDown(mc.gameSettings.keyBindRight));

        if (mouse.getValue()) {
            int bottom = y + (row * 2);
            box(x, bottom, wide, "LMB", 4, isDown(mc.gameSettings.keyBindAttack));
            box(x + wide + gap, bottom, wide, "RMB", 5, isDown(mc.gameSettings.keyBindUseItem));
        }

        if (cps.getValue()) {
            Fonts.text("CPS " + clicks.count(), x, y + getHeight() - 9, Colors.DIM, shadow());
        }
    }

    private void box(int x, int y, int width, String label, int index, boolean down) {
        int cell = cell();
        float amount;
        if (Client.get().config().interfaceSettings().isAnimating()) {
            pressed[index] = Animations.approach(pressed[index], down ? 1.0F : 0.0F,
                    14.0F, Animations.frameDelta());
            amount = pressed[index];
        } else {
            pressed[index] = down ? 1.0F : 0.0F;
            amount = pressed[index];
        }
        Render2D.rect(x, y, width, cell, Colors.mix(Colors.SURFACE, Colors.accent(), amount));
        Render2D.outline(x, y, width, cell,
                Colors.mix(Colors.LINE, Colors.accentSoft(), amount));
        Fonts.centered(label, x + (width / 2), y + ((cell - 8) / 2),
                Colors.mix(Colors.DIM, 0xFFFFFFFF, amount), false);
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
