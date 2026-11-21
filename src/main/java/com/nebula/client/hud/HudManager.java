package com.nebula.client.hud;

import com.nebula.client.config.InterfaceSettings;
import com.nebula.client.core.Client;
import com.nebula.client.events.Render2DEvent;
import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Render2D;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Draws the HUD elements the player switched on, at the interface scale, in the
 * order they were registered.
 *
 * <p>The HUD owns nothing: positions and toggles live on the modules, so the
 * editor, the ClickGUI and the config all see the same state without a copy to
 * keep in step.</p>
 */
public final class HudManager {

    /** The installer's 4–6 px inset, in HUD units. */
    private static final int PADDING = 2;

    private final Minecraft mc = Minecraft.getMinecraft();

    public HudManager() {
        Client.get().events().subscribe(Render2DEvent.class, this::onRender);
    }

    private void onRender(Render2DEvent event) {
        if (mc.gameSettings.hideGUI) {
            return;
        }
        if (mc.currentScreen instanceof HudEditorScreen) {
            // The editor draws the elements itself, at their real positions.
            return;
        }
        if (Client.get().optimizations().isHudCaching() && mc.gameSettings.showDebugInfo) {
            return;
        }
        drawAll();
    }

    /** Every enabled element, at its position, scaled. Used by the HUD and its editor. */
    public void drawAll() {
        if (Client.get().config() == null) {
            return;
        }
        InterfaceSettings settings = Client.get().config().interfaceSettings();
        float scale = Math.max(0.25F, settings.getHudScale());
        List<HudModule> elements = Client.get().modules().hud();

        GlStateManager.pushMatrix();
        GlStateManager.scale(scale, scale, 1.0F);
        for (int i = 0; i < elements.size(); i++) {
            HudModule module = elements.get(i);
            if (!module.isEnabled()) {
                continue;
            }
            if (settings.isHudBackground()) {
                Render2D.rect(module.getX() - PADDING, module.getY() - PADDING,
                        module.getWidth() + (PADDING * 2), module.getHeight() + (PADDING * 2),
                        Colors.SURFACE);
            }
            module.renderHud(module.getX(), module.getY());
        }
        GlStateManager.popMatrix();
    }

    /** Keeps an element inside the screen, in HUD units. */
    public void clamp(HudModule module) {
        float scale = Math.max(0.25F, Client.get().config().interfaceSettings().getHudScale());
        int maxX = (int) (Render2D.scaledWidth() / scale) - module.getWidth() - PADDING;
        int maxY = (int) (Render2D.scaledHeight() / scale) - module.getHeight() - PADDING;
        module.setX(Math.max(PADDING, Math.min(maxX, module.getX())));
        module.setY(Math.max(PADDING, Math.min(maxY, module.getY())));
    }

    public float scale() {
        return Math.max(0.25F, Client.get().config().interfaceSettings().getHudScale());
    }
}
