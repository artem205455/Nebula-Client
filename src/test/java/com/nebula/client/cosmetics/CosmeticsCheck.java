package com.nebula.client.cosmetics;

import java.awt.image.BufferedImage;

/**
 * What the build can check about the cosmetics package without the game.
 *
 * <p>Nothing here loads Minecraft: the legacy skin conversion is plain
 * {@link BufferedImage} work ({@link LegacySkin}), and the batch cap is a
 * constant the compiler inlines. That is deliberate — a client that draws
 * nothing is not something CI can see, so the part that can be seen is checked
 * here, by {@code gradle nebulaCosmeticsCheck}, in the {@code test} job.</p>
 *
 * <p>It is a main rather than a JUnit test because this project has no JUnit
 * harness and no dependency it would need one for: the build already compiles
 * and runs Java, and one class with four checks is enough to keep a
 * conversion that a wrong pixel would break visibly.</p>
 */
public final class CosmeticsCheck {

    private static final int FAILED = 1;

    private static int checks;

    private CosmeticsCheck() {
    }

    public static void main(String[] args) {
        checkTheBatchCapsAtTheContractSixtyFour();
        checkOnlyALegacySkinIsWidened();
        checkTheTopHalfIsKept();
        checkTheArmAndTheLegMoveToTheBottom();
        checkTheRestOfTheWidenedSkinIsEmpty();
        System.out.println("nebula: " + checks + " cosmetics checks passed");
    }

    /** §5 of the contract: one batch carries at most 64 UUIDs. */
    private static void checkTheBatchCapsAtTheContractSixtyFour() {
        equal("CosmeticsApi.MAX_UUIDS", 64, CosmeticsApi.MAX_UUIDS);
    }

    private static void checkOnlyALegacySkinIsWidened() {
        equal("needsWidening(64, 32)", true, LegacySkin.needsWidening(64, 32));
        equal("needsWidening(64, 64)", false, LegacySkin.needsWidening(64, 64));
        equal("needsWidening(32, 64)", false, LegacySkin.needsWidening(32, 64));
        equal("needsWidening(64, 48)", false, LegacySkin.needsWidening(64, 48));
    }

    private static void checkTheTopHalfIsKept() {
        BufferedImage legacy = legacySkin();
        BufferedImage modern = LegacySkin.widen(legacy);
        equal("the widened width", 64, modern.getWidth());
        equal("the widened height", 64, modern.getHeight());
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                if (modern.getRGB(x, y) != legacy.getRGB(x, y)) {
                    fail("the top half changed at " + x + "," + y);
                }
            }
        }
        checks++;
    }

    private static void checkTheArmAndTheLegMoveToTheBottom() {
        BufferedImage legacy = legacySkin();
        BufferedImage modern = LegacySkin.widen(legacy);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int leg = legacy.getRGB(x, 16 + y);
                if (modern.getRGB(16 + x, 48 + y) != leg) {
                    fail("the leg did not move to 16,48 at " + x + "," + y);
                }
                int arm = legacy.getRGB(40 + x, 16 + y);
                if (modern.getRGB(32 + x, 48 + y) != arm) {
                    fail("the arm did not move to 32,48 at " + x + "," + y);
                }
            }
        }
        checks++;
    }

    private static void checkTheRestOfTheWidenedSkinIsEmpty() {
        BufferedImage modern = LegacySkin.widen(legacySkin());
        // Only the region the old image did not have at all: below the top
        // half, beside the leg the copy left at 16,48, and past the arm.
        int[] empty = {0, 48, 48, 48, 0, 63, 63, 63, 63, 32};
        for (int index = 0; index < empty.length; index += 2) {
            int pixel = modern.getRGB(empty[index], empty[index + 1]);
            if (pixel != 0) {
                fail("the image is not empty at " + empty[index] + "," + empty[index + 1]);
            }
        }
        checks++;
    }

    /** One 64×32 skin where every pixel is its own colour, so a copy is visible. */
    private static BufferedImage legacySkin() {
        BufferedImage legacy = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                legacy.setRGB(x, y, 0xFF000000 | (x << 8) | y);
            }
        }
        return legacy;
    }

    private static void equal(String what, int want, int actual) {
        if (want != actual) {
            fail(what + " is " + actual + ", want " + want);
        }
        checks++;
    }

    private static void equal(String what, boolean want, boolean actual) {
        if (want != actual) {
            fail(what + " is " + actual + ", want " + want);
        }
        checks++;
    }

    private static void fail(String message) {
        System.out.println("nebula: " + message);
        System.exit(FAILED);
    }
}
