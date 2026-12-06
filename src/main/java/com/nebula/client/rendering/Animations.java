package com.nebula.client.rendering;

/**
 * The installer's motion, in game: short, ease-out, never in the way.
 *
 * <p>CSS gives the installer 140–220 ms transitions and a 180 ms screen fade.
 * These helpers reproduce that timing so the client's screens feel like the
 * installer's screens.</p>
 */
public final class Animations {

    /** How long a screen or panel takes to appear, in seconds. */
    public static final float FADE = 0.18F;

    private static long lastSample = System.nanoTime();
    private static float frame;

    private Animations() {
    }

    /**
     * Called once per frame by the HUD, so every element animates on the same
     * step: two screens that each asked for the delta would take it from one
     * another, and the second would see no time pass at all.
     */
    public static void frame() {
        frame = delta();
    }

    /** The step of the frame the HUD is drawing. */
    public static float frameDelta() {
        return frame;
    }

    /** Seconds since the previous call, clamped so a stall does not jump an animation. */
    public static float delta() {
        // Only the frame owner samples the clock. Screens and HUD widgets read
        // frameDelta(), so a second consumer cannot reduce this frame to a few
        // microseconds and make transitions appear to run at roughly 1 FPS.
        long now = System.nanoTime();
        float dt = secondsBetween(now, lastSample);
        lastSample = now;
        return dt;
    }

    /** Pure, bounded conversion used by the clock and its headless checks. */
    static float secondsBetween(long now, long previous) {
        long elapsed = now - previous;
        if (elapsed <= 0L) {
            return 0.0F;
        }
        return Math.min(elapsed / 1000000000.0F, 0.1F);
    }

    /** Moves a value towards a target at a fixed speed, without overshooting. */
    public static float approach(float current, float target, float speed, float dt) {
        float difference = target - current;
        float step = speed * dt;
        if (Math.abs(difference) <= step) {
            return target;
        }
        return current + (Math.signum(difference) * step);
    }

    /** Cubic ease-out on 0..1, the shape CSS {@code ease} has. */
    public static float easeOut(float t) {
        float clamped = clamp01(t);
        float inverse = 1.0F - clamped;
        return 1.0F - (inverse * inverse * inverse);
    }

    public static float clamp01(float value) {
        if (value < 0.0F) {
            return 0.0F;
        }
        return value > 1.0F ? 1.0F : value;
    }

    public static float clamp(float value, float min, float max) {
        if (value < min) {
            return min;
        }
        return value > max ? max : value;
    }
}
