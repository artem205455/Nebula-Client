package com.nebula.client.ui;

import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import org.lwjgl.input.Keyboard;

/**
 * A one-line text input, small enough to live inside a screen instead of
 * becoming a screen of its own. Used to name a profile.
 */
public final class TextField {

    private static final int MAX_LENGTH = 32;

    private final StringBuilder value = new StringBuilder();
    private String placeholder = "";

    public TextField placeholder(String placeholder) {
        this.placeholder = placeholder == null ? "" : placeholder;
        return this;
    }

    public String getText() {
        return value.toString();
    }

    public void setText(String text) {
        value.setLength(0);
        if (text != null) {
            value.append(text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text);
        }
    }

    public void clear() {
        value.setLength(0);
    }

    public boolean isEmpty() {
        return value.length() == 0;
    }

    /** Returns true when the field consumed the keystroke. */
    public boolean keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_BACK) {
            if (value.length() > 0) {
                value.deleteCharAt(value.length() - 1);
            }
            return true;
        }
        if (typedChar >= 32 && typedChar != 127 && value.length() < MAX_LENGTH) {
            value.append(typedChar);
            return true;
        }
        return false;
    }

    public void draw(int x, int y, int width, boolean active) {
        draw(x, y, width, active, 18, 0);
    }

    /**
     * Draws the field at a caller-selected logical height and reserves room at
     * the right for an overlay action such as the ClickGUI clear-search button.
     * The displayed text is clipped before it reaches the field's border.
     */
    public void draw(int x, int y, int width, boolean active, int height, int reservedRight) {
        int fieldHeight = Math.max(8, height);
        int reserve = Math.max(0, Math.min(width - 12, reservedRight));
        int textWidth = Math.max(1, width - 12 - reserve);
        Render2D.rect(x, y, width, fieldHeight, Colors.SURFACE);
        Render2D.outline(x, y, width, fieldHeight,
                active ? Colors.alpha(Colors.accent(), 0xB0) : Colors.LINE);

        boolean empty = value.length() == 0;
        String text = empty ? placeholder : value.toString();
        // While typing, the end of the text is what matters: show the tail
        // (with a leading ellipsis) instead of pinning the start and hiding
        // every new character past the field's edge.
        String visible = active && !empty && Fonts.width(text) > textWidth
                ? tail(text, textWidth) : Fonts.truncate(text, textWidth);
        int textY = y + Math.max(0, (fieldHeight - 18) / 2);
        Fonts.text(visible, x + 6, textY, empty ? Colors.DIM : Colors.TEXT, false);

        if (active && !empty && Fonts.width(value.toString()) <= textWidth
                && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            int caretX = x + 6 + Fonts.width(value.toString());
            Render2D.rect(caretX + 1, textY + 3, 1, 10, Colors.accent());
        }
    }

    /** The suffix of {@code text} that fits {@code textWidth}, led by an ellipsis. */
    private static String tail(String text, int textWidth) {
        String ellipsis = "...";
        int from = text.length();
        while (from > 0
                && Fonts.width(ellipsis + text.substring(from - 1)) <= textWidth) {
            from--;
        }
        if (from == text.length()) {
            from = Math.max(0, text.length() - 1);
        }
        return ellipsis + text.substring(from);
    }
}
