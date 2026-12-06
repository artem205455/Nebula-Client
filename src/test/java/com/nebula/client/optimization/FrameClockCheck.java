package com.nebula.client.optimization;

/** Deterministic checks for monotonic FPS sampling without a game display. */
public final class FrameClockCheck {

    private static int checks;

    private FrameClockCheck() {
    }

    public static void main(String[] args) {
        TestClock clock = new TestClock();
        FrameClock frames = new FrameClock(clock);
        for (int i = 0; i < 60; i++) {
            clock.advance(16666667L);
            frames.frame();
        }
        check("sixty frames in one second report 60 FPS", frames.fps() == 60);

        for (int i = 0; i < 30; i++) {
            clock.advance(33333334L);
            frames.frame();
        }
        check("thirty frames in one second report 30 FPS", frames.fps() == 30);

        clock.advance(5000000000L);
        frames.frame();
        check("a long stall does not produce a negative FPS", frames.fps() >= 0);

        if (checks == 0) {
            throw new AssertionError("nebula-frame-clock: no checks ran");
        }
        System.out.println("nebula-frame-clock: " + checks + " checks passed");
    }

    private static void check(String name, boolean passed) {
        checks++;
        if (!passed) {
            throw new AssertionError("nebula-frame-clock: " + name);
        }
    }

    private static final class TestClock implements java.util.function.LongSupplier {
        private long now;

        @Override
        public long getAsLong() {
            return now;
        }

        private void advance(long nanos) {
            now += nanos;
        }
    }
}
