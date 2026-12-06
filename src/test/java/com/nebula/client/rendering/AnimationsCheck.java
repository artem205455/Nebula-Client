package com.nebula.client.rendering;

/** Deterministic checks for the monotonic, bounded animation clock. */
public final class AnimationsCheck {

    private static int checks;

    private AnimationsCheck() {
    }

    public static void main(String[] args) {
        check("zero elapsed time stays zero", Animations.secondsBetween(100L, 100L) == 0.0F);
        check("negative elapsed time is ignored", Animations.secondsBetween(90L, 100L) == 0.0F);
        check("normal elapsed time is converted to seconds",
                Math.abs(Animations.secondsBetween(1250000100L, 100L) - 1.25F) < 0.0001F);
        check("long stalls are capped", Animations.secondsBetween(5000000100L, 100L) == 0.1F);
        check("approach does not overshoot",
                Animations.approach(0.95F, 1.0F, 10.0F, 0.1F) == 1.0F);
        check("approach moves by elapsed time",
                Math.abs(Animations.approach(0.0F, 1.0F, 2.0F, 0.25F) - 0.5F) < 0.0001F);
        if (checks == 0) {
            throw new AssertionError("nebula-animations: no checks ran");
        }
        System.out.println("nebula-animations: " + checks + " checks passed");
    }

    private static void check(String name, boolean passed) {
        checks++;
        if (!passed) {
            throw new AssertionError("nebula-animations: " + name);
        }
    }
}
