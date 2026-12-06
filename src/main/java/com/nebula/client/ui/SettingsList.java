package com.nebula.client.ui;

import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import net.minecraft.client.renderer.GlStateManager;

/**
 * One setting, drawn the same way in the ClickGUI and on the client settings
 * screen: a micro-label on the left, the control on the right.
 *
 * <p>Clicking a row acts on it (toggle, cycle, or jump the slider); dragging a
 * number row follows the mouse. That is the whole interaction model — there is
 * no widget hierarchy underneath, which is why a setting looks identical
 * wherever it appears.</p>
 */
public final class SettingsList {

    public static final int ROW_HEIGHT = 22;

    private SettingsList() {
    }

    public static void draw(Setting setting, int x, int y, int width, int mouseX, int mouseY,
            float dt) {
        boolean over = contains(x, y, width, mouseX, mouseY);

        if (setting instanceof Setting.Bool) {
            Setting.Bool bool = (Setting.Bool) setting;
            bool.setAnim(Animations.approach(bool.getAnim(), bool.getValue() ? 1.0F : 0.0F, 12.0F, dt));
            label(setting.getLabel(), x, y);
            switchPill(x + width - 20, y + 6, bool.getAnim());
            return;
        }

        if (setting instanceof Setting.Num) {
            Setting.Num num = (Setting.Num) setting;
            label(setting.getLabel(), x, y);
            Fonts.right(num.displayValue(), x + width, y + 2, over ? Colors.TEXT : Colors.DIM, false);
            Render2D.rect(x, y + 16, width, 3, Colors.LINE);
            int filled = Math.max(1, (int) (width * num.fraction()));
            Render2D.horizontalGradient(x, y + 16, filled, 3, Colors.accentStrong(), Colors.accent());
            return;
        }

        label(setting.getLabel(), x, y);
        String value = setting.displayValue();
        int chipWidth = Fonts.width(value) + 10;
        int chipX = (x + width) - chipWidth;
        Render2D.rect(chipX, y + 2, chipWidth, 12, over ? Colors.SURFACE_HOVER : Colors.SURFACE);
        Fonts.centered(value, chipX + (chipWidth / 2), y + 4, over ? Colors.TEXT : Colors.DIM, false);
    }

    private static void label(String text, int x, int y) {
        Fonts.label(text, x, y + 3, Colors.DIM);
    }

    /** A switch, at an arbitrary position; shared by every screen that shows one. */
    public static void switchPill(int x, int y, float value) {
        Render2D.rect(x, y, 20, 10, Colors.mix(Colors.SURFACE, Colors.accent(), value));
        Render2D.outline(x, y, 20, 10, Colors.mix(Colors.LINE, Colors.accentSoft(), value));
        int knobX = x + 1 + Math.round(value * 10.0F);
        Render2D.rect(knobX, y + 1, 8, 8, Colors.mix(Colors.DIM, 0xFFFFFFFF, value));
    }


    /** Draws the shared setting row at the ClickGUI's responsive text scale. */
    public static void drawScaled(Setting setting, int x, int y, int width,
            int mouseX, int mouseY, float dt, float scale) {
        float factor = safeScale(scale);
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y, 0.0F);
        GlStateManager.scale(factor, factor, 1.0F);
        draw(setting, 0, 0, Math.max(1, Math.round(width / factor)),
                Math.round((mouseX - x) / factor), Math.round((mouseY - y) / factor), dt);
        GlStateManager.popMatrix();
    }

    public static boolean containsScaled(int x, int y, int width,
            int mouseX, int mouseY, float scale) {
        float factor = safeScale(scale);
        return contains(0, 0, Math.max(1, Math.round(width / factor)),
                Math.round((mouseX - x) / factor), Math.round((mouseY - y) / factor));
    }

    public static boolean clickScaled(Setting setting, int x, int y, int width,
            int mouseX, int mouseY, float scale) {
        float factor = safeScale(scale);
        return click(setting, 0, 0, Math.max(1, Math.round(width / factor)),
                Math.round((mouseX - x) / factor), Math.round((mouseY - y) / factor));
    }

    public static void dragScaled(Setting setting, int x, int width, int mouseX, float scale) {
        float factor = safeScale(scale);
        drag(setting, 0, Math.max(1, Math.round(width / factor)),
                Math.round((mouseX - x) / factor));
    }

    private static float safeScale(float scale) {
        if (Float.isNaN(scale) || Float.isInfinite(scale)) {
            return 1.0F;
        }
        return Math.max(0.25F, Math.min(2.25F, scale));
    }

    public static boolean click(Setting setting, int x, int y, int width, int mouseX, int mouseY) {
        if (!contains(x, y, width, mouseX, mouseY)) {
            return false;
        }
        if (setting instanceof Setting.Bool) {
            ((Setting.Bool) setting).toggle();
            return true;
        }
        if (setting instanceof Setting.Option) {
            ((Setting.Option) setting).cycle();
            return true;
        }
        if (setting instanceof Setting.Num) {
            drag(setting, x, width, mouseX);
            return true;
        }
        return false;
    }

    public static void drag(Setting setting, int x, int width, int mouseX) {
        if (!(setting instanceof Setting.Num) || width <= 0) {
            return;
        }
        float fraction = (float) (mouseX - x) / width;
        ((Setting.Num) setting).setFraction(Animations.clamp01(fraction));
    }

    public static boolean contains(int x, int y, int width, int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + ROW_HEIGHT;
    }
}
