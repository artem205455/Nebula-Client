package com.nebula.client.rendering;

/** Headless coverage checks for the built-in font's required character sets. */
public final class NebulaFontCheck {

    private static int checks;

    private NebulaFontCheck() {
    }

    public static void main(String[] args) {
        checkText("Latin alphabet", "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz");
        checkText("Russian alphabet",
                "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ"
                + "абвгдеёжзийклмнопрстуфхцчшщъыьэюя");
        checkText("digits", "0123456789");
        checkText("common UI punctuation", ".,:;!?+-_/\\\\()[]{}%#@");
        check("legacy bitmap face retains space", NebulaFont.advance(' ') > 0);
        check("sans face retains space", NebulaSansFont.advance(' ') > 0);
        check("sans face supports bullet", NebulaSansFont.advance('\u2022') > 0);
        System.out.println("nebula-font: " + checks + " checks passed");
    }

    private static void checkText(String name, String text) {
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            check("legacy " + name + " contains " + character, NebulaFont.advance(character) > 0);
            check("sans " + name + " contains " + character, NebulaSansFont.advance(character) > 0);
        }
    }

    private static void check(String name, boolean passed) {
        checks++;
        if (!passed) {
            throw new AssertionError("nebula-font: " + name);
        }
    }
}
