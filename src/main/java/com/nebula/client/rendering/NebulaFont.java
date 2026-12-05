package com.nebula.client.rendering;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * The Nebula font: a second bitmap face, drawn by the client itself.
 *
 * <p>Minecraft 1.8.9 has no font renderer that can load a TrueType file, so a
 * second face has to be a bitmap one. This is that face: every glyph is a 5 × 7
 * grid written as text, so it is reviewable in a diff, ships as no texture file
 * and covers Latin, digits, punctuation and Cyrillic — which the game's own
 * <code>ascii.png</code> does not.</p>
 *
 * <p>It draws through one OpenGL batch per string, not one rectangle per pixel
 * per call: a HUD line of twenty characters is one batch, which is what keeps a
 * second font affordable in the frame budget. A character this face does not carry
 * is left to the game's font by {@link Fonts}, which is the fallback.</p>
 */
public final class NebulaFont {

    /** The line height, the same 9 px the game's font uses, so layouts hold. */
    public static final int HEIGHT = 9;

    /** The glyph box: 5 columns, 7 rows, the top row one pixel down the line. */
    private static final int COLUMNS = 5;
    private static final int ROWS = 7;
    private static final int TOP = 1;

    /** The advance of a character with no ink, such as a space. */
    private static final int BLANK = 3;

    /** The advance of a character this face does not carry at all. */
    private static final int MISSING = 4;

    private static final Map<Character, Glyph> GLYPHS = new HashMap<Character, Glyph>();

    private static boolean built;

    private NebulaFont() {
    }

    /** True when this face carries the character; {@link Fonts} then draws it. */
    public static boolean supports(char character) {
        build();
        return GLYPHS.containsKey(Character.valueOf(character));
    }

    /**
     * The advance of one character, or -1 when this face does not carry it.
     *
     * <p>Returned by value rather than measured from a one-character string,
     * because a HUD line asks this for every character of every frame.</p>
     */
    public static int advance(char character) {
        build();
        Glyph glyph = glyph(character);
        return glyph == null ? -1 : glyph.advance;
    }

    public static int width(String text) {
        return width(text, 0, text == null ? 0 : text.length());
    }

    /** The advance of {@code text[from, to)}, in scaled GUI pixels. */
    public static int width(String text, int from, int to) {
        if (text == null || to <= from) {
            return 0;
        }
        build();
        int total = 0;
        for (int i = from; i < to; i++) {
            Glyph glyph = glyph(text.charAt(i));
            total += glyph == null ? MISSING : glyph.advance;
        }
        return total;
    }

    /**
     * Draws a string whose every character this face carries, in one batch.
     *
     * @param x the left edge, in scaled GUI pixels
     * @param y the top of the line, the same origin {@link Fonts#text} takes
     */
    public static void draw(String text, int x, int y, int colour) {
        draw(text, 0, text == null ? 0 : text.length(), x, y, colour);
    }

    /** Draws {@code text[from, to)}; the characters must all be carried. */
    public static void draw(String text, int from, int to, int x, int y, int colour) {
        if (text == null || to <= from) {
            return;
        }
        build();
        begin();
        int cursor = x;
        for (int i = from; i < to; i++) {
            Glyph glyph = glyph(text.charAt(i));
            if (glyph == null) {
                cursor += MISSING;
                continue;
            }
            for (int p = 0; p < glyph.columns; p++) {
                quad(cursor + glyph.x[p], y + TOP + glyph.y[p], colour);
            }
            cursor += glyph.advance;
        }
        end();
    }

    private static Glyph glyph(char character) {
        return GLYPHS.get(Character.valueOf(character));
    }

    /* ------------------------------------------------------------------ */
    // Drawing: one batch, one rectangle per lit pixel
    /* ------------------------------------------------------------------ */

    private static void begin() {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glBegin(GL11.GL_QUADS);
    }

    private static void quad(int x, int y, int colour) {
        float a = (colour >>> 24) / 255.0F;
        float r = ((colour >> 16) & 0xFF) / 255.0F;
        float g = ((colour >> 8) & 0xFF) / 255.0F;
        float b = (colour & 0xFF) / 255.0F;
        GL11.glColor4f(r, g, b, a);
        GL11.glVertex2f(x, y + 1);
        GL11.glVertex2f(x + 1, y + 1);
        GL11.glVertex2f(x + 1, y);
        GL11.glVertex2f(x, y);
    }

    private static void end() {
        GL11.glEnd();
        // Back to the state every vanilla screen expects: the texture on, the
        // colour white, so the next draw is not tinted by the last glyph.
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
    }

    /* ------------------------------------------------------------------ */
    // The glyph table
    /* ------------------------------------------------------------------ */

    private static void build() {
        if (built) {
            return;
        }
        built = true;

        // Latin capitals.
        put('A', "01110/10001/10001/11111/10001/10001/10001");
        put('B', "11110/10001/10001/11110/10001/10001/11110");
        put('C', "01111/10000/10000/10000/10000/10000/01111");
        put('D', "11110/10001/10001/10001/10001/10001/11110");
        put('E', "11111/10000/10000/11110/10000/10000/11111");
        put('F', "11111/10000/10000/11110/10000/10000/10000");
        put('G', "01111/10000/10000/10011/10001/10001/01110");
        put('H', "10001/10001/10001/11111/10001/10001/10001");
        put('I', "11111/00100/00100/00100/00100/00100/11111");
        put('J', "00111/00010/00010/00010/00010/10010/01100");
        put('K', "10001/10010/10100/11000/10100/10010/10001");
        put('L', "10000/10000/10000/10000/10000/10000/11111");
        put('M', "10001/11011/10101/10101/10001/10001/10001");
        put('N', "10001/11001/10101/10011/10001/10001/10001");
        put('O', "01110/10001/10001/10001/10001/10001/01110");
        put('P', "11110/10001/10001/11110/10000/10000/10000");
        put('Q', "01110/10001/10001/10001/10101/10010/01101");
        put('R', "11110/10001/10001/11110/10100/10010/10001");
        put('S', "01111/10000/10000/01110/00001/00001/11110");
        put('T', "11111/00100/00100/00100/00100/00100/00100");
        put('U', "10001/10001/10001/10001/10001/10001/01110");
        put('V', "10001/10001/10001/10001/10001/01010/00100");
        put('W', "10001/10001/10001/10101/10101/11011/10001");
        put('X', "10001/10001/01010/00100/01010/10001/10001");
        put('Y', "10001/10001/01010/00100/00100/00100/00100");
        put('Z', "11111/00001/00010/00100/01000/10000/11111");

        // Latin lowercase, on the four rows above the baseline.
        put('a', "00000/00000/01110/00001/01111/10001/01111");
        put('b', "10000/10000/11110/10001/10001/10001/11110");
        put('c', "00000/00000/01111/10000/10000/10000/01111");
        put('d', "00001/00001/01111/10001/10001/10001/01111");
        put('e', "00000/00000/01110/10001/11111/10000/01111");
        put('f', "00110/01001/01000/11110/01000/01000/01000");
        put('g', "00000/00000/01111/10001/01111/00001/01110");
        put('h', "10000/10000/11110/10001/10001/10001/10001");
        put('i', "00100/00000/01100/00100/00100/00100/01110");
        put('j', "00010/00000/00110/00010/00010/10010/01100");
        put('k', "10000/10000/10010/10100/11000/10100/10010");
        put('l', "01100/00100/00100/00100/00100/00100/01110");
        put('m', "00000/00000/11010/10101/10101/10101/10101");
        put('n', "00000/00000/11110/10001/10001/10001/10001");
        put('o', "00000/00000/01110/10001/10001/10001/01110");
        put('p', "00000/00000/11110/10001/11110/10000/10000");
        put('q', "00000/00000/01111/10001/01111/00001/00001");
        put('r', "00000/00000/10110/11001/10000/10000/10000");
        put('s', "00000/00000/01111/10000/01110/00001/11110");
        put('t', "01000/01000/11110/01000/01000/01001/00110");
        put('u', "00000/00000/10001/10001/10001/10011/01101");
        put('v', "00000/00000/10001/10001/10001/01010/00100");
        put('w', "00000/00000/10001/10001/10101/11011/10001");
        put('x', "00000/00000/10001/01010/00100/01010/10001");
        put('y', "00000/00000/10001/10001/01111/00001/01110");
        put('z', "00000/00000/11111/00010/00100/01000/11111");

        // Digits.
        put('0', "01110/10001/10011/10101/11001/10001/01110");
        put('1', "00100/01100/00100/00100/00100/00100/01110");
        put('2', "01110/10001/00001/00010/00100/01000/11111");
        put('3', "11111/00010/00100/00010/00001/10001/01110");
        put('4', "00010/00110/01010/10010/11111/00010/00010");
        put('5', "11111/10000/11110/00001/00001/10001/01110");
        put('6', "00110/01000/10000/11110/10001/10001/01110");
        put('7', "11111/00001/00010/00100/01000/01000/01000");
        put('8', "01110/10001/10001/01110/10001/10001/01110");
        put('9', "01110/10001/10001/01111/00001/00010/01100");

        // Punctuation and the marks the interface uses.
        put(' ', "00000/00000/00000/00000/00000/00000/00000");
        put('.', "00000/00000/00000/00000/00000/01100/01100");
        put(',', "00000/00000/00000/00000/01100/01100/00100");
        put(':', "00000/01100/01100/00000/01100/01100/00000");
        put(';', "00000/01100/01100/00000/01100/00100/01000");
        put('!', "00100/00100/00100/00100/00100/00000/00100");
        put('?', "01110/10001/00001/00110/00100/00000/00100");
        put('\'', "01100/00100/00000/00000/00000/00000/00000");
        put('"', "01010/01010/00000/00000/00000/00000/00000");
        put('(', "00010/00100/01000/01000/01000/00100/00010");
        put(')', "01000/00100/00010/00010/00010/00100/01000");
        put('[', "01110/01000/01000/01000/01000/01000/01110");
        put(']', "01110/00010/00010/00010/00010/00010/01110");
        put('{', "00110/01000/01000/11000/01000/01000/00110");
        put('}', "01100/00010/00010/00011/00010/00010/01100");
        put('-', "00000/00000/00000/11111/00000/00000/00000");
        put('_', "00000/00000/00000/00000/00000/00000/11111");
        put('+', "00000/00100/00100/11111/00100/00100/00000");
        put('=', "00000/00000/11111/00000/11111/00000/00000");
        put('/', "00001/00010/00010/00100/01000/01000/10000");
        put('\\', "10000/01000/01000/00100/00010/00010/00001");
        put('<', "00010/00100/01000/10000/01000/00100/00010");
        put('>', "01000/00100/00010/00001/00010/00100/01000");
        put('*', "00000/10101/01110/11111/01110/10101/00000");
        put('#', "01010/01010/11111/01010/11111/01010/01010");
        put('@', "01110/10001/10111/10101/10111/10000/01110");
        put('&', "01100/10010/10100/01000/10101/10010/01101");
        put('%', "11001/11010/00010/00100/01000/01011/10011");
        put('$', "00100/01111/10100/01110/00101/11110/00100");
        put('|', "00100/00100/00100/00100/00100/00100/00100");
        put('~', "00000/00000/01001/10110/00000/00000/00000");
        put('^', "00100/01010/10001/00000/00000/00000/00000");
        put('\u00B7', "00000/00000/00000/00100/00000/00000/00000");
        put('\u00B0', "01100/10010/01100/00000/00000/00000/00000");

        // Cyrillic capitals; the ones Latin already carries are aliases.
        alias('\u0410', 'A');            // А
        put('\u0411', "11111/10000/10000/11110/10001/10001/11110"); // Б
        alias('\u0412', 'B');            // В
        put('\u0413', "11111/10000/10000/10000/10000/10000/10000"); // Г
        put('\u0414', "00110/01010/01010/01010/01010/11111/10001"); // Д
        alias('\u0415', 'E');            // Е
        put('\u0401', "01010/00000/11111/10000/11110/10000/11111"); // Ё
        put('\u0416', "10101/10101/11111/10101/10101/10101/10101"); // Ж
        put('\u0417', "01110/10001/00001/00110/00001/10001/01110"); // З
        put('\u0418', "10001/10011/10011/10101/11001/11001/10001"); // И
        put('\u0419', "01010/10001/10011/10101/11001/11001/10001"); // Й
        alias('\u041A', 'K');            // К
        put('\u041B', "00111/01001/01001/01001/01001/01001/10001"); // Л
        alias('\u041C', 'M');            // М
        alias('\u041D', 'H');            // Н
        alias('\u041E', 'O');            // О
        put('\u041F', "11111/10001/10001/10001/10001/10001/10001"); // П
        alias('\u0420', 'P');            // Р
        alias('\u0421', 'C');            // С
        alias('\u0422', 'T');            // Т
        put('\u0423', "10001/10001/10001/01111/00001/00001/01110"); // У
        put('\u0424', "00100/01110/10101/10101/10101/01110/00100"); // Ф
        alias('\u0425', 'X');            // Х
        put('\u0426', "10010/10010/10010/10010/10010/11111/00001"); // Ц
        put('\u0427', "10001/10001/10001/01111/00001/00001/00001"); // Ч
        put('\u0428', "10101/10101/10101/10101/10101/10101/11111"); // Ш
        put('\u0429', "10101/10101/10101/10101/10101/11111/00001"); // Щ
        put('\u042A', "11000/01000/01000/01110/01001/01001/01110"); // Ъ
        put('\u042B', "10001/10001/10001/11101/10011/10011/11101"); // Ы
        put('\u042C', "10000/10000/10000/11110/10001/10001/11110"); // Ь
        put('\u042D', "01110/10001/00001/00111/00001/10001/01110"); // Э
        put('\u042E', "10010/10101/10101/11101/10101/10101/10010"); // Ю
        put('\u042F', "01111/10001/10001/01111/00101/01001/10001"); // Я

        // Cyrillic lowercase.
        put('\u0430', "00000/00000/01110/00001/01111/10001/01111"); // а
        put('\u0431', "00110/01000/11110/10001/10001/10001/01110"); // б
        put('\u0432', "00000/00000/11110/10001/11110/10001/11110"); // в
        put('\u0433', "00000/00000/11111/10000/10000/10000/10000"); // г
        put('\u0434', "00000/00000/00111/01001/01001/11111/10001"); // д
        put('\u0435', "00000/00000/01110/10001/11111/10000/01111"); // е
        put('\u0451', "01010/00000/01110/10001/11111/10000/01111"); // ё
        put('\u0436', "00000/00000/10101/10101/11111/10101/10101"); // ж
        put('\u0437', "00000/00000/01110/10001/00110/10001/01110"); // з
        put('\u0438', "00000/00000/10001/10011/10101/11001/10001"); // и
        put('\u0439', "01010/00000/10001/10011/10101/11001/10001"); // й
        put('\u043A', "00000/00000/10001/10010/11100/10010/10001"); // к
        put('\u043B', "00000/00000/00111/01001/01001/01001/10001"); // л
        put('\u043C', "00000/00000/10001/11011/10101/10001/10001"); // м
        put('\u043D', "00000/00000/10001/10001/11111/10001/10001"); // н
        put('\u043E', "00000/00000/01110/10001/10001/10001/01110"); // о
        put('\u043F', "00000/00000/11111/10001/10001/10001/10001"); // п
        put('\u0440', "00000/00000/11110/10001/10001/11110/10000"); // р
        put('\u0441', "00000/00000/01111/10000/10000/10000/01111"); // с
        put('\u0442', "00000/00000/11111/00100/00100/00100/00100"); // т
        put('\u0443', "00000/00000/10001/10001/01111/00001/01110"); // у
        put('\u0444', "00100/00100/01110/10101/10101/01110/00100"); // ф
        put('\u0445', "00000/00000/10001/01010/00100/01010/10001"); // х
        put('\u0446', "00000/00000/10010/10010/10010/11111/00001"); // ц
        put('\u0447', "00000/00000/10001/10001/01111/00001/00001"); // ч
        put('\u0448', "00000/00000/10101/10101/10101/10101/11111"); // ш
        put('\u0449', "00000/00000/10101/10101/10101/11111/00001"); // щ
        put('\u044A', "00000/11000/01000/01110/01001/01001/01110"); // ъ
        put('\u044B', "00000/10001/10001/11101/10011/10011/11101"); // ы
        put('\u044C', "00000/10000/10000/11110/10001/10001/01111"); // ь
        put('\u044D', "00000/00000/01110/10001/00111/10001/01110"); // э
        put('\u044E', "00000/10010/10101/10101/11101/10101/10010"); // ю
        put('\u044F', "00000/00000/01111/10001/01111/00101/10001"); // я
    }

    private static void put(char character, String rows) {
        GLYPHS.put(Character.valueOf(character), parse(rows));
    }

    private static void alias(char character, char from) {
        Glyph glyph = GLYPHS.get(Character.valueOf(from));
        if (glyph != null) {
            GLYPHS.put(Character.valueOf(character), glyph);
        }
    }

    /**
     * Turns seven rows of five characters into the pixels that are lit.
     *
     * <p>The glyph is trimmed to its ink: the two empty columns a narrow letter
     * leaves at the sides must not become three pixels of spacing, which is what
     * a fixed five-column advance would produce for every "i" and "l".</p>
     */
    private static Glyph parse(String rows) {
        String[] lines = rows.split("/");
        if (lines.length != ROWS) {
            return new Glyph(BLANK, new int[0], new int[0]);
        }
        int min = COLUMNS;
        int max = -1;
        for (int row = 0; row < ROWS; row++) {
            String line = lines[row];
            for (int column = 0; column < COLUMNS && column < line.length(); column++) {
                if (line.charAt(column) == '1') {
                    if (column < min) {
                        min = column;
                    }
                    if (column > max) {
                        max = column;
                    }
                }
            }
        }
        if (max < min) {
            return new Glyph(BLANK, new int[0], new int[0]);
        }
        int[] x = new int[count(rows, min)];
        int[] y = new int[x.length];
        int index = 0;
        for (int row = 0; row < ROWS; row++) {
            String line = lines[row];
            for (int column = min; column <= max && column < line.length(); column++) {
                if (line.charAt(column) == '1') {
                    x[index] = column - min;
                    y[index] = row;
                    index++;
                }
            }
        }
        return new Glyph((max - min + 1) + 1, x, y);
    }

    private static int count(String rows, int from) {
        String[] lines = rows.split("/");
        int total = 0;
        for (int row = 0; row < lines.length; row++) {
            String line = lines[row];
            for (int column = from; column < line.length(); column++) {
                if (line.charAt(column) == '1') {
                    total++;
                }
            }
        }
        return total;
    }

    /** One glyph: its advance and the lit pixels, relative to its ink's left. */
    private static final class Glyph {

        private final int advance;
        private final int[] x;
        private final int[] y;

        private final int columns;

        Glyph(int advance, int[] x, int[] y) {
            this.advance = advance;
            this.x = x;
            this.y = y;
            this.columns = x.length;
        }
    }
}
