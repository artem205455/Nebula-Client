package com.nebula.client.rendering;

/**
 * Headless checks for the text geometry the UI relies on.
 *
 * <p>Drawing needs the game and Stein GFX, but truncation, uppercase labels
 * and the two face names are pure: they are checked here against a measuring
 * function the test controls, so a regression in a long path or a narrow card
 * is caught without launching Minecraft.</p>
 */
public final class FontsCheck {

    private static int checks;

    private FontsCheck() {
    }

    public static void main(String[] args) {
        check("the two faces are still offered", Fonts.NAMES.length == 2
                && "Nebula font".equals(Fonts.NAMES[0])
                && "Minecraft font".equals(Fonts.NAMES[1]));
        check("the interface line height is 18", Fonts.HEIGHT == 18);

        // A fixed 6px-per-character measure: the rule, not the renderer.
        java.util.function.ToIntFunction<String> six = text -> text.length() * 6;
        check("text that fits is returned whole",
                "Nebula".equals(Fonts.truncate("Nebula", 36, six)));
        check("text that does not fit ends with an ellipsis",
                "Ne...".equals(Fonts.truncate("Nebula Client", 30, six)));
        check("truncation never exceeds the budget",
                six.applyAsInt(Fonts.truncate("A very long module name", 30, six)) <= 30);
        check("a zero budget returns an empty string",
                "".equals(Fonts.truncate("Nebula", 0, six)));
        check("null stays null", Fonts.truncate(null, 40, six) == null);
        check("uppercase labels are locale independent",
                "NEBULA".equals(Fonts.uppercase("nebula")));

        if (checks == 0) {
            throw new AssertionError("nebula-font: no checks ran");
        }
        System.out.println("nebula-font: " + checks + " checks passed");
    }

    private static void check(String name, boolean passed) {
        checks++;
        if (!passed) {
            throw new AssertionError("nebula-font: " + name);
        }
    }
}
