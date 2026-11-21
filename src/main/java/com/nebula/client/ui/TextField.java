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
        int height = 18;
        Render2D.rect(x, y, width, height, Colors.SURFACE);
        Render2D.outline(x, y, width, height,
                active ? Colors.alpha(Colors.accent(), 0xB0) : Colors.LINE);

        boolean empty = value.length() == 0;
        String text = empty ? placeholder : value.toString();
        Fonts.text(text, x + 6, y + 5, empty ? Colors.DIM : Colors.TEXT, false);

        if (active && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            int caretX = x + 6 + Fonts.width(empty ? "" : value.toString());
            Render2D.rect(caretX + 1, y + 5, 1, 8, Colors.accent());
        }
    }
}
