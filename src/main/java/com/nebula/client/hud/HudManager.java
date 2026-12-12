package com.nebula.client.hud;

import com.nebula.client.config.InterfaceSettings;
import com.nebula.client.core.Client;
import com.nebula.client.events.Render2DEvent;
import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Render2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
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
    private static final int COLLISION_GAP = 4;

    private final Minecraft mc = Minecraft.getMinecraft();
    private int lastViewportWidth = -1;
    private int lastViewportHeight = -1;
    private float lastInterfaceScale = -1.0F;
    private long lastLayoutSignature = Long.MIN_VALUE;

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
        int screenWidth = Render2D.scaledWidth();
        int screenHeight = Render2D.scaledHeight();
        boolean viewportChanged = screenWidth != lastViewportWidth
                || screenHeight != lastViewportHeight
                || Float.compare(scale, lastInterfaceScale) != 0;
        if (viewportChanged) {
            for (int i = 0; i < elements.size(); i++) {
                clamp(elements.get(i));
            }
            lastLayoutSignature = Long.MIN_VALUE;
            lastViewportWidth = screenWidth;
            lastViewportHeight = screenHeight;
            lastInterfaceScale = scale;
        }
        // The editor deliberately permits temporary overlap while the player
        // drags elements. The live HUD resolves it after the editor closes.
        if (!(mc.currentScreen instanceof HudEditorScreen)) {
            resolveOverlapsIfNeeded(elements,
                    (int) (screenWidth / scale), (int) (screenHeight / scale));
        }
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

    private void resolveOverlapsIfNeeded(List<HudModule> elements,
            int viewportWidth, int viewportHeight) {
        long signature = layoutSignature(elements, viewportWidth, viewportHeight);
        if (signature == lastLayoutSignature) {
            return;
        }
        List<HudModule> placed = new ArrayList<HudModule>();
        for (int i = 0; i < elements.size(); i++) {
            HudModule module = elements.get(i);
            if (!module.isEnabled()) {
                continue;
            }
            clamp(module);
            if (overlapsAny(module, placed)) {
                int[] position = nearestFreePosition(module, placed, viewportWidth, viewportHeight);
                if (position != null) {
                    module.setX(position[0]);
                    module.setY(position[1]);
                }
            }
            placed.add(module);
        }
        lastLayoutSignature = layoutSignature(elements, viewportWidth, viewportHeight);
    }

    private long layoutSignature(List<HudModule> elements, int viewportWidth, int viewportHeight) {
        long hash = 1469598103934665603L;
        hash = (hash ^ viewportWidth) * 1099511628211L;
        hash = (hash ^ viewportHeight) * 1099511628211L;
        hash = (hash ^ (Client.get().config().interfaceSettings().isHudBackground() ? 1 : 0))
                * 1099511628211L;
        for (int i = 0; i < elements.size(); i++) {
            HudModule module = elements.get(i);
            hash = (hash ^ System.identityHashCode(module)) * 1099511628211L;
            hash = (hash ^ (module.isEnabled() ? 1 : 0)) * 1099511628211L;
            hash = (hash ^ module.getX()) * 1099511628211L;
            hash = (hash ^ module.getY()) * 1099511628211L;
            hash = (hash ^ module.getScaledWidth()) * 1099511628211L;
            hash = (hash ^ module.getScaledHeight()) * 1099511628211L;
        }
        return hash;
    }

    private boolean overlapsAny(HudModule module, List<HudModule> placed) {
        for (int i = 0; i < placed.size(); i++) {
            HudModule other = placed.get(i);
            if (rectanglesOverlap(module.getX(), module.getY(),
                    module.getScaledWidth(), module.getScaledHeight(),
                    other.getX(), other.getY(),
                    other.getScaledWidth(), other.getScaledHeight())) {
                return true;
            }
        }
        return false;
    }

    private int collisionPadding() {
        return Client.get().config().interfaceSettings().isHudBackground() ? PADDING : 0;
    }

    private boolean rectanglesOverlap(int ax, int ay, int aw, int ah,
            int bx, int by, int bw, int bh) {
        int inset = collisionPadding();
        return HudPlacement.overlaps(ax - inset, ay - inset,
                aw + (inset * 2), ah + (inset * 2),
                bx - inset, by - inset,
                bw + (inset * 2), bh + (inset * 2), COLLISION_GAP);
    }

    private int[] nearestFreePosition(HudModule module, List<HudModule> placed,
            int viewportWidth, int viewportHeight) {
        int elementWidth = module.getScaledWidth();
        int elementHeight = module.getScaledHeight();
        int inset = collisionPadding();
        int maxX = Math.max(PADDING, viewportWidth - elementWidth - PADDING);
        int maxY = Math.max(PADDING, viewportHeight - elementHeight - PADDING);
        Set<Integer> xs = new TreeSet<Integer>();
        Set<Integer> ys = new TreeSet<Integer>();
        xs.add(HudPlacement.clampOrigin(module.getX(), elementWidth, viewportWidth, PADDING));
        ys.add(HudPlacement.clampOrigin(module.getY(), elementHeight, viewportHeight, PADDING));
        xs.add(PADDING);
        xs.add(maxX);
        ys.add(PADDING);
        ys.add(maxY);

        for (int i = 0; i < placed.size(); i++) {
            HudModule other = placed.get(i);
            xs.add(HudPlacement.clampOrigin(other.getX() + other.getScaledWidth()
                    + (inset * 2) + COLLISION_GAP,
                    elementWidth, viewportWidth, PADDING));
            xs.add(HudPlacement.clampOrigin(other.getX() - elementWidth
                    - (inset * 2) - COLLISION_GAP,
                    elementWidth, viewportWidth, PADDING));
            ys.add(HudPlacement.clampOrigin(other.getY() + other.getScaledHeight()
                    + (inset * 2) + COLLISION_GAP,
                    elementHeight, viewportHeight, PADDING));
            ys.add(HudPlacement.clampOrigin(other.getY() - elementHeight
                    - (inset * 2) - COLLISION_GAP,
                    elementHeight, viewportHeight, PADDING));
        }

        int bestX = -1;
        int bestY = -1;
        long bestDistance = Long.MAX_VALUE;
        for (Integer candidateX : xs) {
            for (Integer candidateY : ys) {
                int x = candidateX.intValue();
                int y = candidateY.intValue();
                boolean collision = false;
                for (int i = 0; i < placed.size(); i++) {
                    HudModule other = placed.get(i);
                    if (rectanglesOverlap(x, y, elementWidth, elementHeight,
                            other.getX(), other.getY(),
                            other.getScaledWidth(), other.getScaledHeight())) {
                        collision = true;
                        break;
                    }
                }
                if (collision) {
                    continue;
                }
                long dx = x - module.getX();
                long dy = y - module.getY();
                long distance = (dx * dx) + (dy * dy);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestX = x;
                    bestY = y;
                }
            }
        }
        return bestX < 0 ? null : new int[]{bestX, bestY};
    }

    public float scale() {
        return Math.max(0.25F, Client.get().config().interfaceSettings().getHudScale());
    }

    /** The inset between an element's text and the surface behind it, in HUD units. */
    public static int padding() {
        return PADDING;
    }
}
