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
        // A monotonic clock, not the wall clock: a system time adjustment
        // during a session would otherwise run every animation backwards or
        // freeze it for the length of the jump, which reads as 1 FPS motion.
        long now = System.nanoTime();
        float dt = (now - lastSample) / 1000000000.0F;
        lastSample = now;
        if (dt < 0.0F) {
            return 0.0F;
        }
        return Math.min(dt, 0.1F);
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
