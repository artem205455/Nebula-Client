package com.nebula.client.hud;

/** Headless checks for HUD scaling, inverse transforms and edge clamping. */
public final class HudPlacementCheck {

    private static int checks;

    private HudPlacementCheck() {
    }

    public static void main(String[] args) {
        check("unit scale preserves coordinates", HudPlacement.toScreen(120, 1.0F) == 120);
        check("2x scale doubles screen coordinates", HudPlacement.toScreen(120, 2.0F) == 240);
        check("screen coordinates convert back to HUD units",
                Math.abs(HudPlacement.toHud(240.0F, 2.0F) - 120.0F) < 0.001F);
        check("scale is bounded away from zero", HudPlacement.toScreen(100, 0.0F) == 25);
        check("negative coordinates clamp to the inset",
                HudPlacement.clampOrigin(-20, 40, 200, 2) == 2);
        check("right edge clamps using element width",
                HudPlacement.clampOrigin(190, 40, 200, 2) == 158);
        check("bottom edge clamps using element height",
                HudPlacement.clampOrigin(190, 30, 200, 2) == 168);
        check("an oversized element stays anchored at the inset",
                HudPlacement.clampOrigin(100, 300, 200, 2) == 2);
        check("rectangles intersect when their areas overlap",
                HudPlacement.overlaps(0, 0, 20, 20, 10, 10, 20, 20, 0));
        check("the configured gap is enforced",
                HudPlacement.overlaps(0, 0, 20, 20, 23, 0, 20, 20, 4));
        check("rectangles at the exact gap do not collide",
                !HudPlacement.overlaps(0, 0, 20, 20, 24, 0, 20, 20, 4));
        check("separated rectangles remain independent",
                !HudPlacement.overlaps(0, 0, 20, 20, 30, 30, 20, 20, 4));
        System.out.println("nebula-hud-placement: " + checks + " checks passed");
    }

    private static void check(String name, boolean passed) {
        checks++;
        if (!passed) {
            throw new AssertionError("nebula-hud-placement: " + name);
        }
    }
}
