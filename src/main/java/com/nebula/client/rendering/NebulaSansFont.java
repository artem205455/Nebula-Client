package com.nebula.client.rendering;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.font.GlyphVector;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Antialiased logical sans-serif face for the client UI.
 *
 * <p>Glyph metrics and the atlas are built once on the CPU. The atlas is
 * uploaded lazily on the render thread, then every string is one textured
 * OpenGL batch. The logical SansSerif family is available on the supported
 * Java runtimes and includes Latin and Cyrillic, including Ё/ё.</p>
 */
public final class NebulaSansFont {

    public static final int HEIGHT = 18;

    private static final int SUPERSAMPLE = 2;
    private static final int ATLAS_WIDTH = 2048;
    private static final int ATLAS_HEIGHT = 1024;
    private static final int CELL_WIDTH = 64;
    private static final int CELL_HEIGHT = 48;
    private static final int COLUMNS = ATLAS_WIDTH / CELL_WIDTH;
    private static final int FONT_SIZE = 28;
    private static final char[] EXTRA = {
        '\u2022', '\u2026', '\u2013', '\u2014', '\u00B0', '\u00D7',
        '\u00F7', '\u00B1', '\u2190', '\u2191', '\u2192', '\u2193'
    };

    private static final Glyph[] GLYPHS = new Glyph[95 + 256 + EXTRA.length];

    private static boolean metricsBuilt;
    private static BufferedImage atlas;
    private static FontMetrics metrics;
    private static ResourceLocation textureLocation;
    private static DynamicTexture dynamicTexture;

    private NebulaSansFont() {
    }

    public static boolean supports(char character) {
        buildMetrics();
        return index(character) >= 0;
    }

    public static int advance(char character) {
        buildMetrics();
        int index = index(character);
        return index < 0 ? -1 : GLYPHS[index].advance;
    }

    public static int width(String text) {
        return width(text, 0, text == null ? 0 : text.length());
    }

    public static int width(String text, int from, int to) {
        if (text == null || to <= from) {
            return 0;
        }
        buildMetrics();
        int width = 0;
        for (int i = from; i < to; i++) {
            int index = index(text.charAt(i));
            width += index < 0 ? 7 : GLYPHS[index].advance;
        }
        return width;
    }

    public static void draw(String text, int x, int y, int colour) {
        draw(text, 0, text == null ? 0 : text.length(), x, y, colour);
    }

    public static void draw(String text, int from, int to, int x, int y, int colour) {
        if (text == null || to <= from) {
            return;
        }
        buildMetrics();

        // Capture the caller's state BEFORE lazy texture creation. The old order
        // captured the font atlas itself, then rebound it after restoring GL,
        // leaving the atlas active for whatever Minecraft rendered next.
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
        try {
            ensureTexture();
            Minecraft.getMinecraft().getTextureManager().bindTexture(textureLocation);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

            float alpha = ((colour >>> 24) & 0xFF) / 255.0F;
            float red = ((colour >> 16) & 0xFF) / 255.0F;
            float green = ((colour >> 8) & 0xFF) / 255.0F;
            float blue = (colour & 0xFF) / 255.0F;
            GL11.glColor4f(red, green, blue, alpha);

            int cursor = x;
            GL11.glBegin(GL11.GL_QUADS);
            for (int i = from; i < to; i++) {
                char character = text.charAt(i);
                int index = index(character);
                if (index < 0) {
                    cursor += 7;
                    continue;
                }
                Glyph glyph = GLYPHS[index];
                if (glyph.width > 0 && glyph.height > 0) {
                    // Use the glyph's real raster bounds rather than stretching
                    // the whole atlas cell to one line. Half-texel insets keep
                    // linear filtering from sampling adjacent glyph cells.
                    float u0 = (glyph.x + 0.5F) / ATLAS_WIDTH;
                    float u1 = (glyph.x + glyph.atlasWidth - 0.5F) / ATLAS_WIDTH;
                    float v0 = (glyph.y + 0.5F) / (float) ATLAS_HEIGHT;
                    float v1 = (glyph.y + glyph.atlasHeight - 0.5F) / (float) ATLAS_HEIGHT;
                    float drawX = cursor;
                    float drawY = y + glyph.offsetY;
                    float drawWidth = glyph.width;
                    float drawHeight = glyph.height;

                    GL11.glTexCoord2f(u0, v0);
                    GL11.glVertex2f(drawX, drawY);
                    GL11.glTexCoord2f(u0, v1);
                    GL11.glVertex2f(drawX, drawY + drawHeight);
                    GL11.glTexCoord2f(u1, v1);
                    GL11.glVertex2f(drawX + drawWidth, drawY + drawHeight);
                    GL11.glTexCoord2f(u1, v0);
                    GL11.glVertex2f(drawX + drawWidth, drawY);
                }
                cursor += glyph.advance;
            }
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
            // glPopAttrib restores the GL binding, while Minecraft caches it.
            // Rebind through GlStateManager to keep both views in agreement.
            GlStateManager.bindTexture(previousTexture);
        }
    }

    private static void buildMetrics() {
        if (metricsBuilt) {
            return;
        }
        atlas = new BufferedImage(ATLAS_WIDTH, ATLAS_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = atlas.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        Font font = new Font(Font.SANS_SERIF, Font.PLAIN, FONT_SIZE);
        graphics.setFont(font);
        graphics.setColor(java.awt.Color.WHITE);
        metrics = graphics.getFontMetrics();
        java.awt.font.FontRenderContext context = graphics.getFontRenderContext();

        for (int i = 0; i < GLYPHS.length; i++) {
            char character = characterAt(i);
            int column = i % COLUMNS;
            int row = i / COLUMNS;
            int cellX = column * CELL_WIDTH;
            int cellY = row * CELL_HEIGHT;
            GlyphVector vector = font.createGlyphVector(context, new char[]{character});
            Rectangle bounds = vector.getPixelBounds(context, 0.0F, 0.0F);
            int baseline = cellY + metrics.getAscent();
            int atlasX = cellX + 4 + bounds.x;
            int atlasY = baseline + bounds.y;
            int atlasWidth = Math.max(0, bounds.width);
            int atlasHeight = Math.max(0, bounds.height);
            int width = Math.round(atlasWidth / (float) SUPERSAMPLE);
            int height = Math.round(atlasHeight / (float) SUPERSAMPLE);
            int offsetY = Math.round((metrics.getAscent() + bounds.y) / (float) SUPERSAMPLE);
            int advance = Math.max(3,
                    Math.round(vector.getGlyphMetrics(0).getAdvanceX() / (float) SUPERSAMPLE));
            if (!Character.isWhitespace(character) && atlasWidth > 0 && atlasHeight > 0) {
                graphics.drawGlyphVector(vector, cellX + 4, baseline);
            }
            GLYPHS[i] = new Glyph(atlasX, atlasY, width, height,
                    atlasWidth, atlasHeight, offsetY, advance);
        }
        graphics.dispose();
        metricsBuilt = true;
    }

    private static void ensureTexture() {
        if (textureLocation != null) {
            return;
        }
        dynamicTexture = new DynamicTexture(atlas);
        textureLocation = Minecraft.getMinecraft().getTextureManager()
                .getDynamicTextureLocation("nebula_sans", dynamicTexture);
        Minecraft.getMinecraft().getTextureManager().bindTexture(textureLocation);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    private static int index(char character) {
        if (character >= 32 && character <= 126) {
            return character - 32;
        }
        if (character >= 0x0400 && character <= 0x04FF) {
            return 95 + (character - 0x0400);
        }
        for (int i = 0; i < EXTRA.length; i++) {
            if (EXTRA[i] == character) {
                return 95 + 256 + i;
            }
        }
        return -1;
    }

    private static char characterAt(int index) {
        if (index < 95) {
            return (char) (index + 32);
        }
        if (index < 351) {
            return (char) (0x0400 + index - 95);
        }
        return EXTRA[index - 351];
    }

    private static final class Glyph {
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private final int atlasWidth;
        private final int atlasHeight;
        private final int offsetY;
        private final int advance;

        private Glyph(int x, int y, int width, int height,
                int atlasWidth, int atlasHeight, int offsetY, int advance) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.atlasWidth = atlasWidth;
            this.atlasHeight = atlasHeight;
            this.offsetY = offsetY;
            this.advance = advance;
        }
    }
}
