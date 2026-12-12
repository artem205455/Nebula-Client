package com.nebula.client.hud;

/**
 * Pure HUD coordinate transforms shared by rendering, editing and bounds
 * checks. Keeping these calculations out of GuiScreen makes them testable
 * without starting Minecraft or an OpenGL context.
 */
public final class HudPlacement {

    private static final float MIN_SCALE = 0.25F;

    private HudPlacement() {
    }

    public static int toScreen(int hudCoordinate, float interfaceScale) {
        return Math.round(hudCoordinate * safeScale(interfaceScale));
    }

    public static float toHud(float screenCoordinate, float interfaceScale) {
        return screenCoordinate / safeScale(interfaceScale);
    }

    public static int clampOrigin(int coordinate, int elementExtent, int viewportExtent, int padding) {
        int inset = Math.max(0, padding);
        int maximum = Math.max(inset, viewportExtent - Math.max(0, elementExtent) - inset);
        return Math.max(inset, Math.min(maximum, coordinate));
    }

    /** Tests two HUD rectangles with an optional minimum separation. */
    public static boolean overlaps(int ax, int ay, int aw, int ah,
            int bx, int by, int bw, int bh, int gap) {
        int separation = Math.max(0, gap);
        return ax < bx + bw + separation && ax + aw + separation > bx
                && ay < by + bh + separation && ay + ah + separation > by;
    }

    private static float safeScale(float scale) {
        return Float.isNaN(scale) || Float.isInfinite(scale)
                ? 1.0F : Math.max(MIN_SCALE, scale);
    }
}
