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
import com.nebula.client.core.KeyNames;

/**
 * WASD, the mouse buttons and the click rate, as one block of keys.
 *
 * <p>Every key is a surface rectangle with a hairline, filled by the accent as
 * it goes down — the installer's own key row rather than a debug grid. Size,
 * spacing and which keys appear are settings, so the element is the size and
 * contents the player wants; presses ease towards their state rather than
 * snapping, which is what makes six keys read as one element.</p>
 *
 * <p>The click rate comes from the client's one shared counter, so this element
 * and the CPS element can never disagree about how many clicks there were.</p>
 */
public final class KeystrokesModule extends HudModule {

    private static final int KEYS = 6;

    private final Setting.Bool wasd =
            add(new Setting.Bool("wasd", "Movement keys", true));
    private final Setting.Num size =
            add(new Setting.Num("size", "Key size", 24.0D, 18.0D, 32.0D, 1.0D));
    private final Setting.Num spacing =
            add(new Setting.Num("spacing", "Spacing", 4.0D, 2.0D, 8.0D, 1.0D));
    private final Setting.Bool mouse =
            add(new Setting.Bool("mouse", "Mouse buttons", true));
    private final Setting.Bool cps =
            add(new Setting.Bool("cps", "Clicks per second", true));
    private final Setting.Option cpsMode =
            add(new Setting.Option("cpsMode", "CPS display", new String[]{"Separate", "Total"}));

    private final float[] pressed = new float[KEYS];

    public KeystrokesModule() {
        super("keystrokes", "Keystrokes", "Movement keys and mouse buttons, live.", 16, 202);
    }

    private int cell() {
        return size.getInt();
    }

    /** The spacing the player set; the gap no longer follows the key size on its own. */
    private int gap() {
        return spacing.getInt();
    }

    private int rowHeight() {
        return cell() + gap();
    }

    /** One row for WASD and one for the mouse buttons, each switchable. */
    private int rows() {
        return (wasd.getValue() ? 2 : 0) + (mouse.getValue() ? 1 : 0);
    }

    @Override
    public int getWidth() {
        int keysWidth = rows() > 0 ? (cell() * 3) + (gap() * 2) : 0;
        // Reserve a stable two-digit CPS width. A changing counter must not
        // resize the HUD element and trigger layout movement every second.
        String measuredCps = cpsMode.getIndex() == 1 ? "CPS 99" : "LMB 99  RMB 99";
        int cpsWidth = cps.getValue() ? Fonts.widthScaled(measuredCps, 1.0F) : 0;
        return Math.max(keysWidth, cpsWidth);
    }

    @Override
    public int getHeight() {
        int keyRows = rows();
        int keysHeight = keyRows > 0
                ? (keyRows * cell()) + ((keyRows - 1) * gap()) : 0;
        int cpsHeight = cps.getValue()
                ? (keysHeight > 0 ? gap() : 0) + 18 : 0;
        return keysHeight + cpsHeight;
    }

    @Override
    public void onDisable() {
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
        int cursorY = y;

        if (wasd.getValue()) {
            box(x + row, cursorY, cell, KeyNames.label(mc.gameSettings.keyBindForward.getKeyCode()), 0,
                    isDown(mc, mc.gameSettings.keyBindForward));
            box(x, cursorY + row, cell, KeyNames.label(mc.gameSettings.keyBindLeft.getKeyCode()), 1,
                    isDown(mc, mc.gameSettings.keyBindLeft));
            box(x + row, cursorY + row, cell, KeyNames.label(mc.gameSettings.keyBindBack.getKeyCode()), 2,
                    isDown(mc, mc.gameSettings.keyBindBack));
            box(x + (row * 2), cursorY + row, cell,
                    KeyNames.label(mc.gameSettings.keyBindRight.getKeyCode()), 3,
                    isDown(mc, mc.gameSettings.keyBindRight));
            cursorY += row * 2;
        }

        if (mouse.getValue()) {
            box(x, cursorY, wide, "LMB", 4, isDown(mc, mc.gameSettings.keyBindAttack));
            box(x + wide + gap, cursorY, wide, "RMB", 5, isDown(mc, mc.gameSettings.keyBindUseItem));
        }

        if (cps.getValue()) {
            Fonts.textScaled(cpsText(), x, y + getHeight() - 18, Colors.DIM, shadow(), 1.0F);
        }
    }

    private String cpsText() {
        if (cpsMode.getIndex() == 1) {
            return "CPS " + Client.get().clicks().total();
        }
        return "LMB " + Client.get().clicks().count(com.nebula.client.core.MouseClicks.LEFT)
                + "  RMB " + Client.get().clicks().count(com.nebula.client.core.MouseClicks.RIGHT);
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
        Render2D.rounded(x, y, width, cell, 4,
                Colors.mix(Colors.SURFACE, Colors.accent(), amount));
        Render2D.outline(x, y, width, cell,
                Colors.mix(Colors.LINE, Colors.accentSoft(), amount));
        Fonts.centeredScaled(label, x + (width / 2), y + ((cell - 16) / 2),
                Colors.mix(Colors.DIM, 0xFFFFFFFF, amount), false, 1.0F);
    }

    private boolean isDown(Minecraft mc, KeyBinding binding) {
        // A menu owns keyboard focus. Never show a movement key as held merely
        // because it was pressed while the player opened or typed in a GUI.
        return mc.currentScreen == null && binding.isKeyDown();
    }
}