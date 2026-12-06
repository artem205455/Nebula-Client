package com.nebula.client.rendering;

import org.lwjgl.opengl.GL11;

/**
 * The Nebula mark, in the game.
 *
 * <p>Provenance: this is a port of {@code brand/logo.svg}, itself a vector of
 * the product's mark, {@code Nebula-Launcher/cpp/design/logo.png}. The geometry
 * is that file's, in its 1024 × 1024 view box: a lit right face
 * (512,56) (952,968) (676,968) (512,616), a shaded left face
 * (512,56) (512,616) (348,968) (72,968) and the crossbar
 * (348,968) (512,616) (676,968) (512,928). Nothing is redrawn by eye and no
 * new mark is invented; the SVG travels with the client so the two can be
 * compared.</p>
 *
 * <p>A vector port rather than a texture because Minecraft 1.8.9 bundles no SVG
 * rasteriser. If the PNG is ever shipped at
 * {@code assets/nebula/textures/logo.png}, it can be drawn with the game's own
 * texture path in place of {@link #draw}.</p>
 */
public final class BrandMark {

    private static final float VB = 1024.0F;

    private BrandMark() {
    }

    /** Draws the mark in a {@code size} × {@code size} box whose top-left is (x, y). */
    public static void draw(float x, float y, float size) {
        if (size <= 0.0F) {
            return;
        }
        float unit = size / VB;
        begin();

        // The lit right face, cyan at the apex and the accent at the base.
        quad(x, y, unit,
                512, 56, 0xFF6FE3FF,
                952, 968, 0xFF168CFF,
                676, 968, 0xFF168CFF,
                512, 616, 0xFF35B8FF);
        // The shaded left face.
        quad(x, y, unit,
                512, 56, 0xFF35B8FF,
                512, 616, 0xFF168CFF,
                348, 968, 0xFF0B3E86,
                72, 968, 0xFF0B3E86);
        // The crossbar, the one lit stroke across the mark.
        quad(x, y, unit,
                348, 968, 0xFF168CFF,
                512, 616, 0xFF35B8FF,
                676, 968, 0xFF168CFF,
                512, 928, 0xFF6FE3FF);

        end();
    }

    private static void begin() {
        // BrandMark is also used by the main menu and HUD editor. Preserve the
        // caller's exact fixed-function state instead of assuming texture and
        // blending were enabled before we entered.
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_LIGHTING_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glShadeModel(GL11.GL_SMOOTH);
    }

    private static void end() {
        GL11.glPopAttrib();
    }

    private static void quad(float originX, float originY, float unit,
            float ax, float ay, int aColour,
            float bx, float by, int bColour,
            float cx, float cy, int cColour,
            float dx, float dy, int dColour) {
        GL11.glBegin(GL11.GL_QUADS);
        colour(aColour);
        GL11.glVertex2f(originX + (ax * unit), originY + (ay * unit));
        colour(bColour);
        GL11.glVertex2f(originX + (bx * unit), originY + (by * unit));
        colour(cColour);
        GL11.glVertex2f(originX + (cx * unit), originY + (cy * unit));
        colour(dColour);
        GL11.glVertex2f(originX + (dx * unit), originY + (dy * unit));
        GL11.glEnd();
    }

    private static void colour(int argb) {
        float a = (argb >>> 24) / 255.0F;
        float r = ((argb >> 16) & 0xFF) / 255.0F;
        float g = ((argb >> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        GL11.glColor4f(r, g, b, a);
    }
}
