package com.nebula.client.cosmetics;

import java.awt.image.BufferedImage;

/**
 * A legacy 64×32 skin, widened to the 64×64 shape the game draws.
 *
 * <p>Minecraft 1.8 draws a skin from a 64×64 image. A file uploaded as 64×32
 * is the older shape: the same top half, while the arm and the leg the modern
 * layout keeps at the bottom were mirrored by the old renderer from the right
 * side. The widening copies the top half unchanged, puts the right leg at
 * (0,16) → (16,48) and the right arm at (40,16) → (32,48), and leaves the
 * rest of the new image transparent — which is exactly what the game does with
 * such a file, so a legacy skin looks the same before and after.</p>
 *
 * <p>This file knows nothing about Minecraft on purpose: it is the one part of
 * the cosmetics package the build can run and check without the game
 * ({@code gradle nebulaCosmeticsCheck}).</p>
 */
public final class LegacySkin {

    /** The width of every skin, and the two heights (§4 of the contract). */
    public static final int SIDE = 64;
    public static final int LEGACY_HEIGHT = 32;
    public static final int MODERN_HEIGHT = 64;

    private LegacySkin() {
    }

    /** True when a skin of this shape is the older 64×32 one. */
    public static boolean needsWidening(int width, int height) {
        return width == SIDE && height == LEGACY_HEIGHT;
    }

    /** The 64×64 image of a legacy skin, and its own pixels where they exist. */
    public static BufferedImage widen(BufferedImage legacy) {
        BufferedImage modern = new BufferedImage(SIDE, MODERN_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        copy(legacy, modern, 0, 0, SIDE, LEGACY_HEIGHT, 0, 0);
        copy(legacy, modern, 0, 16, 16, 16, 16, 48);
        copy(legacy, modern, 40, 16, 16, 16, 32, 48);
        return modern;
    }

    private static void copy(BufferedImage from, BufferedImage to, int x, int y, int width,
            int height, int toX, int toY) {
        int[] pixels = from.getRGB(x, y, width, height, null, 0, width);
        to.setRGB(toX, toY, width, height, pixels, 0, width);
    }
}
