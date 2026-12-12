package com.nebula.client.hud;

import com.nebula.client.config.InterfaceSettings;
import com.nebula.client.core.Client;
import com.nebula.client.events.Render2DEvent;
import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Render2D;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * Draws the HUD elements the player switched on, at the interface scale, in the
 * order they were registered.
 *
 * <p>The HUD owns nothing: positions, scale and toggles live on the modules, so
 * the editor, the ClickGUI and the config all see the same state without a copy
 * to keep in step. Each element is drawn inside its own matrix — a translation to
 * its position and its own scale — which is what lets one element be larger than
 * another without a second set of coordinates for every module.</p>
 */
public final class HudManager {

    /** The installer's 4–6 px inset, in HUD units. */
    private static final int PADDING = 2;

    private final Minecraft mc = Minecraft.getMinecraft();
    private int lastViewportWidth = -1;
    private int lastViewportHeight = -1;
    private float lastInterfaceScale = -1.0F;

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
        if (Client.get().optimizations().isHudCaching() && Client.get().optimizations().isDebugSkip()
                && mc.gameSettings.showDebugInfo) {
            return;
        }
        drawAll();
    }

    /** Every enabled element, at its position and scale. Used by the HUD and its editor. */
    public void drawAll() {
        if (Client.get().config() == null) {
            return;
        }
        InterfaceSettings settings = Client.get().config().interfaceSettings();
        float scale = scale();
        List<HudModule> elements = Client.get().modules().hud();
        clampAfterViewportChange(elements, scale);

        // Protect the overlay's fixed-function state as well as its matrices.
        // The HUD runs directly after Minecraft's overlay, so one leaked blend,
        // texture, depth or scissor flag would contaminate unrelated vanilla UI.
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_SCISSOR_BIT
                | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_LINE_BIT);
        try {
            // Every matrix scope is paired in finally. A module render exception
            // must not leave the next overlay frame translated or scaled.
            GlStateManager.pushMatrix();
            try {
                GlStateManager.scale(scale, scale, 1.0F);
                for (int i = 0; i < elements.size(); i++) {
                    HudModule module = elements.get(i);
                    if (!module.isEnabled()) {
                        continue;
                    }
                    float elementScale = module.getScale();
                    GlStateManager.pushMatrix();
                    try {
                        GlStateManager.translate(module.getX(), module.getY(), 0.0F);
                        if (elementScale != 1.0F) {
                            GlStateManager.scale(elementScale, elementScale, 1.0F);
                        }
                        if (settings.isHudBackground()) {
                            Render2D.rounded(-PADDING, -PADDING,
                                    module.getWidth() + (PADDING * 2),
                                    module.getHeight() + (PADDING * 2), 3, Colors.SURFACE);
                        }
                        module.renderHud(0, 0);
                    } finally {
                        GlStateManager.popMatrix();
                    }
                }
            } finally {
                GlStateManager.popMatrix();
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    /**
     * Re-clamps stored HUD positions only when the scaled viewport or global HUD
     * scale changes. This keeps saved elements visible after a resize without
     * doing bounds work for every element on every frame.
     */
    private void clampAfterViewportChange(List<HudModule> elements, float scale) {
        int viewportWidth = Render2D.scaledWidth();
        int viewportHeight = Render2D.scaledHeight();
        if (viewportWidth == lastViewportWidth && viewportHeight == lastViewportHeight
                && Float.compare(scale, lastInterfaceScale) == 0) {
            return;
        }
        for (int i = 0; i < elements.size(); i++) {
            clamp(elements.get(i));
        }
        lastViewportWidth = viewportWidth;
        lastViewportHeight = viewportHeight;
        lastInterfaceScale = scale;
    }

    /** Keeps an element, at its own scale, inside the screen, in HUD units. */
    public void clamp(HudModule module) {
        float scale = scale();
        int width = module.getScaledWidth();
        int height = module.getScaledHeight();
        int viewportWidth = (int) (Render2D.scaledWidth() / scale);
        int viewportHeight = (int) (Render2D.scaledHeight() / scale);
        module.setX(HudPlacement.clampOrigin(module.getX(), width, viewportWidth, PADDING));
        module.setY(HudPlacement.clampOrigin(module.getY(), height, viewportHeight, PADDING));
    }

    public float scale() {
        return Math.max(0.25F, Client.get().config().interfaceSettings().getHudScale());
    }

    /** The inset between an element's text and the surface behind it, in HUD units. */
    public static int padding() {
        return PADDING;
    }
}
