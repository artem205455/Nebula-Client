package com.nebula.client.rendering;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * The Nebula mark, in the game.
 *
 * <p>Provenance: this is a port of Nebula-Installer's {@code frontend/dist/logo.svg},
 * the repository's own mark, which is itself the placeholder used until the
 * exported logo.png exists. The geometry and the colours are that file's: a disc
 * on an #8B5CF6 → #6D28D9 → #3B0764 gradient, two light strokes (#EDE9FE at 90%
 * and #C4B5FD at 55%), and two dots (#F5F3FF, #C4B5FD) at (179, 96) and
 * (96, 154) in its 256 × 256 viewBox. Nothing is redrawn by eye and no new mark
 * is invented; the SVG travels with the client in {@code brand/logo.svg} so the
 * two can be compared.</p>
 *
 * <p>A vector port rather than a texture because Minecraft 1.8.9 bundles no SVG
 * rasteriser and the repository holds no PNG. When the exported logo.png is
 * added there, it can be shipped at
 * {@code assets/nebula/textures/logo.png} and drawn with the game's own
 * texture path in place of {@link #draw}.</p>
 */
public final class BrandMark {

    private static final float VB = 256.0F;
    private static final int SEGMENTS = 48;

    private BrandMark() {
    }

    /** Draws the mark in a {@code size} × {@code size} box whose top-left is (x, y). */
    public static void draw(float x, float y, float size) {
        if (size <= 0.0F) {
            return;
        }
        float unit = size / VB;
        float cx = x + (128.0F * unit);
        float cy = y + (128.0F * unit);
        float radius = 96.0F * unit;

        begin();
        disc(cx, cy, radius, unit);

        // M78 176c16-37 62-64 101-80
        stroke(x, y, unit, 78, 176, 94, 139, 140, 112, 179, 96, 8.0F, 0xFFEDE9FE, 0.90F);
        // M88 116c19 5 35 19 43 38
        stroke(x, y, unit, 88, 116, 107, 121, 123, 135, 131, 154, 5.0F, 0xFFC4B5FD, 0.55F);

        dot(x + (179.0F * unit), y + (96.0F * unit), 9.0F * unit, 0xFFF5F3FF);
        dot(x + (96.0F * unit), y + (154.0F * unit), 6.0F * unit, 0xFFC4B5FD);
        end();
    }

    private static void begin() {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(7425);
    }

    private static void end() {
        // Back to the state every vanilla screen expects: smooth shading, the
        // font texture available, blending on.
        GlStateManager.shadeModel(7425);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
    }

    /** The gradient disc: a fan whose colours follow the SVG's diagonal gradient. */
    private static void disc(float cx, float cy, float radius, float unit) {
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        colour(gradient(0.5F), 1.0F);
        GL11.glVertex2f(cx, cy);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = (Math.PI * 2.0D * i) / SEGMENTS;
            float vx = cx + ((float) Math.cos(angle) * radius);
            float vy = cy + ((float) Math.sin(angle) * radius);
            float t = ((vx - (cx - radius)) + (vy - (cy - radius))) / (4.0F * radius);
            colour(gradient(t), 1.0F);
            GL11.glVertex2f(vx, vy);
        }
        GL11.glEnd();
        // The radial highlight the SVG lays on top of the gradient.
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        colour(0xFFEDE9FE, 0.45F);
        GL11.glVertex2f(cx, cy);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = (Math.PI * 2.0D * i) / SEGMENTS;
            float vx = cx + ((float) Math.cos(angle) * radius);
            float vy = cy + ((float) Math.sin(angle) * radius);
            colour(0xFFEDE9FE, 0.0F);
            GL11.glVertex2f(vx, vy);
        }
        GL11.glEnd();
    }

    private static void dot(float cx, float cy, float radius, int argb) {
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        colour(argb, 1.0F);
        GL11.glVertex2f(cx, cy);
        for (int i = 0; i <= 24; i++) {
            double angle = (Math.PI * 2.0D * i) / 24;
            colour(argb, 1.0F);
            GL11.glVertex2f(cx + ((float) Math.cos(angle) * radius),
                    cy + ((float) Math.sin(angle) * radius));
        }
        GL11.glEnd();
    }

    /** A cubic bezier stroke, as quads between consecutive samples. */
    private static void stroke(float originX, float originY, float unit,
            float p0x, float p0y, float c1x, float c1y, float c2x, float c2y,
            float p3x, float p3y, float width, int argb, float alpha) {
        int steps = 20;
        float half = (width * unit) / 2.0F;
        float previousX = 0.0F;
        float previousY = 0.0F;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float x = bezier(p0x, c1x, c2x, p3x, t);
            float y = bezier(p0y, c1y, c2y, p3y, t);
            if (i > 0) {
                float dx = (x - previousX) * unit;
                float dy = (y - previousY) * unit;
                float length = (float) Math.sqrt((dx * dx) + (dy * dy));
                if (length > 0.0001F) {
                    float nx = (-dy / length) * half;
                    float ny = (dx / length) * half;
                    float ax = originX + (previousX * unit);
                    float ay = originY + (previousY * unit);
                    float bx = originX + (x * unit);
                    float by = originY + (y * unit);
                    colour(argb, alpha);
                    GL11.glBegin(GL11.GL_QUADS);
                    GL11.glVertex2f(ax + nx, ay + ny);
                    GL11.glVertex2f(bx + nx, by + ny);
                    GL11.glVertex2f(bx - nx, by - ny);
                    GL11.glVertex2f(ax - nx, ay - ny);
                    GL11.glEnd();
                }
            }
            previousX = x;
            previousY = y;
        }
    }

    private static float bezier(float p0, float c1, float c2, float p3, float t) {
        float u = 1.0F - t;
        return (u * u * u * p0) + (3.0F * u * u * t * c1) + (3.0F * u * t * t * c2) + (t * t * t * p3);
    }

    /** The SVG's three-stop linear gradient, at 0..1 along the diagonal. */
    private static int gradient(float t) {
        if (t <= 0.55F) {
            return Colors.mix(0xFF8B5CF6, 0xFF6D28D9, t / 0.55F);
        }
        return Colors.mix(0xFF6D28D9, 0xFF3B0764, (t - 0.55F) / 0.45F);
    }

    private static void colour(int argb, float alphaScale) {
        float a = (((argb >>> 24) & 0xFF) / 255.0F) * Math.max(0.0F, Math.min(1.0F, alphaScale));
        float r = ((argb >> 16) & 0xFF) / 255.0F;
        float g = ((argb >> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        GL11.glColor4f(r, g, b, a);
    }
}
