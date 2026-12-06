package com.nebula.client.core;

import org.lwjgl.input.Keyboard;

/** Headless checks for the labels used by the live Keystrokes HUD. */
public final class KeyNamesCheck {

    private static int checks;

    private KeyNamesCheck() {
    }

    public static void main(String[] args) {
        check("Q binding displays Q", "Q".equals(KeyNames.label(Keyboard.KEY_Q)));
        check("W binding displays W", "W".equals(KeyNames.label(Keyboard.KEY_W)));
        check("S binding displays S", "S".equals(KeyNames.label(Keyboard.KEY_S)));
        check("D binding displays D", "D".equals(KeyNames.label(Keyboard.KEY_D)));
        check("A remains A when actually assigned", "A".equals(KeyNames.label(Keyboard.KEY_A)));
        check("unbound key has a neutral label", "-".equals(KeyNames.label(0)));
        check("left mouse binding has a mouse label", "M1".equals(KeyNames.label(-100)));
        check("right mouse binding has a mouse label", "M2".equals(KeyNames.label(-99)));
        check("space has a compact label", "SPC".equals(KeyNames.label(Keyboard.KEY_SPACE)));
        System.out.println("nebula-key-names: " + checks + " checks passed");
    }

    private static void check(String name, boolean passed) {
        checks++;
        if (!passed) {
            throw new AssertionError("nebula-key-names: " + name);
        }
    }
}
