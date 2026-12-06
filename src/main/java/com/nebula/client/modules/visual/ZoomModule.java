package com.nebula.client.modules.visual;

import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;
import com.nebula.client.modules.setting.Setting;
import net.minecraft.client.Minecraft;

/**
 * Narrow the field of view while the module key is held.
 *
 * <p>It only changes {@code fovSetting} for as long as the key is down and puts
 * the previous value back on release, including when the module is switched off
 * in the middle of a hold. Nothing is written to disk, so a crash cannot leave
 * the game at the wrong FOV — the value lives in memory until the game saves
 * options, and the module re-applies it from the config on the next launch.</p>
 */
public final class ZoomModule extends Module {

    private final Setting.Num amount =
            add(new Setting.Num("amount", "Zoom", 3.0D, 1.5D, 8.0D, 0.5D));

    private float originalFov = -1.0F;

    public ZoomModule() {
        super("zoom", "Zoom", Category.VISUAL,
                "Hold the module key to narrow the field of view.");
        // The one module whose key is the point: it acts while the key is held,
        // so its bind belongs in its settings where a player looks for it.
        addKeyBinding(0);
    }

    @Override
    public boolean usesHoldKey() {
        return true;
    }

    @Override
    public void onKeyHeld(boolean held) {
        Minecraft mc = Minecraft.getMinecraft();
        if (held) {
            if (originalFov < 0.0F) {
                originalFov = mc.gameSettings.fovSetting;
            }
            mc.gameSettings.fovSetting = originalFov / amount.getFloat();
        } else {
            release();
        }
    }

    @Override
    public void onDisable() {
        release();
    }

    private void release() {
        if (originalFov >= 0.0F) {
            Minecraft.getMinecraft().gameSettings.fovSetting = originalFov;
            originalFov = -1.0F;
        }
    }
}
