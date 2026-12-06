package com.nebula.client.modules.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

/**
 * What the build can check about the setting types without the game.
 *
 * <p>A setting's JSON form is the contract between the ClickGUI, a profile and
 * {@code settings.json}: a value that saves as one thing and loads as another
 * is a setting that silently resets between sessions. Each type is written,
 * read back and then read again from a value it must refuse, so a damaged or
 * foreign value is proved to degrade to the default instead of throwing.</p>
 *
 * <p>It is a main rather than a JUnit test because this project has no JUnit
 * harness; the build already compiles and runs Java.</p>
 */
public final class SettingsCheck {

    private static final int FAILED = 1;

    private static int checks;

    private SettingsCheck() {
    }

    public static void main(String[] args) {
        checkABooleanSavesAndLoads();
        checkABooleanRefusesANonBoolean();
        checkANumberIsQuantisedAndClamped();
        checkANumberRefusesANonNumber();
        checkAnOptionCyclesAndLoadsByName();
        checkAnOptionRefusesAnUnknownWord();
        checkAKeySavesItsCode();
        checkATextIsTrimmedAndBounded();
        checkATextLoadsAndSurvivesAnEmptyValue();
        checkEveryTypeShowsAValue();
        checkEveryTypeResetsToItsDeclaredDefault();

        if (checks == 0) {
            System.err.println("nebula-settings: no checks ran");
            System.exit(FAILED);
        }
        System.out.println("nebula-settings: " + checks + " checks passed");
    }

    /* ------------------------------------------------------------------ */

    private static JsonElement json(String text) {
        return new JsonParser().parse(text);
    }

    private static void check(String name, boolean condition) {
        checks++;
        if (!condition) {
            System.err.println("nebula-settings: FAILED: " + name);
            System.exit(FAILED);
        }
    }

    /* ------------------------------------------------------------------ */

    private static void checkABooleanSavesAndLoads() {
        Setting.Bool bool = new Setting.Bool("b", "B", false);
        bool.setValue(true);
        Setting.Bool loaded = new Setting.Bool("b", "B", false);
        loaded.load(bool.save());
        check("a boolean round-trips", loaded.getValue());
        check("a boolean shows its value", "On".equals(loaded.displayValue()));
    }

    private static void checkABooleanRefusesANonBoolean() {
        Setting.Bool bool = new Setting.Bool("b", "B", true);
        bool.load(json("\"yes\""));
        check("a non-boolean leaves the default in place", bool.getValue());
        bool.load(json("null"));
        check("null leaves the default in place", bool.getValue());
    }

    private static void checkANumberIsQuantisedAndClamped() {
        Setting.Num num = new Setting.Num("n", "N", 1.0D, 0.0D, 2.0D, 0.25D);
        num.setValue(0.3D);
        check("a number snaps to its step", Math.abs(num.getValue() - 0.25D) < 1.0E-6D);
        num.setValue(9.0D);
        check("a number clamps to its maximum", num.getValue() == 2.0D);
        num.setValue(-9.0D);
        check("a number clamps to its minimum", num.getValue() == 0.0D);
        Setting.Num loaded = new Setting.Num("n", "N", 1.0D, 0.0D, 2.0D, 0.25D);
        num.setValue(1.5D);
        loaded.load(num.save());
        check("a number round-trips", loaded.getValue() == 1.5D);
    }

    private static void checkANumberRefusesANonNumber() {
        Setting.Num num = new Setting.Num("n", "N", 1.0D, 0.0D, 2.0D, 0.25D);
        num.load(json("\"fast\""));
        check("a non-number leaves the default in place", num.getValue() == 1.0D);
    }

    private static void checkAnOptionCyclesAndLoadsByName() {
        Setting.Option option = new Setting.Option("o", "O", new String[]{"a", "b", "c"});
        option.cycle();
        check("an option cycles", "b".equals(option.getValue()));
        option.cycle();
        option.cycle();
        check("an option wraps round", "a".equals(option.getValue()));
        Setting.Option loaded = new Setting.Option("o", "O", new String[]{"a", "b", "c"});
        loaded.load(json("\"c\""));
        check("an option loads by its word", "c".equals(loaded.getValue()));
    }

    private static void checkAnOptionRefusesAnUnknownWord() {
        Setting.Option option = new Setting.Option("o", "O", new String[]{"a", "b"});
        option.load(json("\"gone\""));
        check("an unknown word leaves the first value", "a".equals(option.getValue()));
    }

    private static void checkAKeySavesItsCode() {
        Setting.Key key = new Setting.Key("k", "K", 0);
        key.setKey(30);
        Setting.Key loaded = new Setting.Key("k", "K", 0);
        loaded.load(key.save());
        check("a key round-trips as its code", loaded.getKey() == 30);
    }

    private static void checkATextIsTrimmedAndBounded() {
        Setting.Text text = new Setting.Text("t", "T", "");
        check("an empty text says so", text.isEmpty());
        text.setValue("   hello  ");
        check("a text is trimmed", "hello".equals(text.getValue()));
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            longText.append('x');
        }
        text.setValue(longText.toString());
        check("a text is bounded", text.getValue().length() == 24);
        text.setValue(null);
        check("null becomes empty", text.isEmpty());
    }

    private static void checkATextLoadsAndSurvivesAnEmptyValue() {
        Setting.Text text = new Setting.Text("t", "T", "");
        text.setValue("Nebula");
        Setting.Text loaded = new Setting.Text("t", "T", "");
        loaded.load(text.save());
        check("a text round-trips", "Nebula".equals(loaded.getValue()));
        loaded.load(json("42"));
        check("a number loads as its text", "42".equals(loaded.getValue()));
    }

    private static void checkEveryTypeResetsToItsDeclaredDefault() {
        Setting.Bool bool = new Setting.Bool("b", "B", true);
        bool.setValue(false);
        bool.reset();
        check("boolean reset restores its constructor value", bool.getValue());

        Setting.Num number = new Setting.Num("n", "N", 1.5D, 0.0D, 3.0D, 0.5D);
        number.setValue(2.5D);
        number.reset();
        check("number reset restores its constructor value", number.getValue() == 1.5D);

        Setting.Option option = new Setting.Option("o", "O", new String[]{"a", "b"}, 1);
        option.setIndex(0);
        option.reset();
        check("option reset restores its constructor value", "b".equals(option.getValue()));

        Setting.Text text = new Setting.Text("t", "T", "default");
        text.setValue("changed");
        text.reset();
        check("text reset restores its constructor value", "default".equals(text.getValue()));

        Setting.Key key = new Setting.Key("k", "K", 30);
        key.setKey(31);
        key.reset();
        check("key reset restores its constructor value", key.getKey() == 30);
    }

    private static void checkEveryTypeShowsAValue() {
        check("a number shows a value",
                !new Setting.Num("n", "N", 1.0D, 0.0D, 2.0D, 0.1D).displayValue().isEmpty());
        check("an empty text shows a placeholder",
                "...".equals(new Setting.Text("t", "T", "").displayValue()));
        check("an unbound key shows None",
                "None".equals(new Setting.Key("k", "K", 0).displayValue()));
        check("an option shows its word",
                "a".equals(new Setting.Option("o", "O", new String[]{"a"}).displayValue()));
    }
}