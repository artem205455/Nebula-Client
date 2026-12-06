package com.nebula.client.core;

/**
 * What the build can check about the click counter without the game.
 *
 * <p>The counter is the client's one source of clicks per second, and its two
 * failure modes are both invisible in a screenshot: a press that arrives while
 * nobody is sampling, and a press that is counted twice or not at all because
 * the window's bookkeeping slipped. Both are checked here against a clock and
 * a mouse the test drives by hand, in nanoseconds, so the cases are exact
 * rather than approximate.</p>
 *
 * <p>It is a main rather than a JUnit test because this project has no JUnit
 * harness and the counter needs none: the class takes its clock and its button
 * state from outside, which is the whole test.</p>
 */
public final class MouseClicksCheck {

    private static final long MS = 1000000L;
    private static final int FAILED = 1;

    private static int checks;

    private MouseClicksCheck() {
    }

    public static void main(String[] args) {
        checkASinglePressIsCounted();
        checkAButtonHeldForASecondIsOneClick();
        checkTheWindowForgetsASecondOldPress();
        checkFastSequentialClicksAreAllCounted();
        checkTheButtonsAreCountedApart();
        checkAScreenClearsTheWindowAndResynchronises();
        checkSamplingTwiceCountsOnce();
        checkTheRingHoldsAMadClicker();
        checkClearForgetsEverything();
        checkTheDefaultsAreTheRealMouseAndClock();

        if (checks == 0) {
            System.err.println("nebula-clicks: no checks ran");
            System.exit(FAILED);
        }
        System.out.println("nebula-clicks: " + checks + " checks passed");
    }

    /* ------------------------------------------------------------------ */

    /** A clock the test moves by hand, in nanoseconds. */
    private static final class TestClock implements java.util.function.LongSupplier {

        private long now;

        @Override
        public long getAsLong() {
            return now;
        }

        void advance(long nanos) {
            now += nanos;
        }
    }

    /** Two buttons the test presses and releases by hand. */
    private static final class TestButtons implements MouseClicks.Buttons {

        private boolean left;
        private boolean right;

        @Override
        public boolean isDown(int button) {
            return button == MouseClicks.LEFT ? left : right;
        }

        void press(int button) {
            set(button, true);
        }

        void release(int button) {
            set(button, false);
        }

        private void set(int button, boolean down) {
            if (button == MouseClicks.LEFT) {
                left = down;
            } else {
                right = down;
            }
        }
    }

    private static MouseClicks counter(TestClock clock, TestButtons buttons) {
        return new MouseClicks(clock, buttons);
    }

    private static void check(String name, boolean condition) {
        checks++;
        if (!condition) {
            System.err.println("nebula-clicks: FAILED: " + name);
            System.exit(FAILED);
        }
    }

    /* ------------------------------------------------------------------ */

    private static void checkASinglePressIsCounted() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        buttons.press(MouseClicks.LEFT);
        clicks.sample(false);
        check("one press is one click", clicks.count(MouseClicks.LEFT) == 1
                && clicks.total() == 1);
    }

    private static void checkAButtonHeldForASecondIsOneClick() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        buttons.press(MouseClicks.LEFT);
        for (int frame = 0; frame < 100; frame++) {
            // A second of holding, sampled every frame: still one press.
            clock.advance(10 * MS);
            clicks.sample(false);
        }
        check("a held button is one click, not a hundred", clicks.total() == 1);
    }

    private static void checkTheWindowForgetsASecondOldPress() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        buttons.press(MouseClicks.LEFT);
        clicks.sample(false);
        buttons.release(MouseClicks.LEFT);
        clock.advance(600 * MS);
        clicks.sample(false);
        check("a press half a second old is still counted", clicks.total() == 1);
        clock.advance(500 * MS);
        clicks.sample(false);
        check("a press a second old is gone", clicks.total() == 0);
    }

    private static void checkFastSequentialClicksAreAllCounted() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        // Ten presses inside the window, each one a real edge: up, down, up,
        // down — the fastest a hand moves.
        for (int press = 0; press < 10; press++) {
            buttons.press(MouseClicks.LEFT);
            clicks.sample(false);
            buttons.release(MouseClicks.LEFT);
            clicks.sample(false);
            clock.advance(50 * MS);
        }
        check("ten fast presses are ten clicks", clicks.total() == 10);
    }

    private static void checkTheButtonsAreCountedApart() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        buttons.press(MouseClicks.LEFT);
        clicks.sample(false);
        buttons.release(MouseClicks.LEFT);
        clicks.sample(false);
        buttons.press(MouseClicks.RIGHT);
        clicks.sample(false);
        buttons.release(MouseClicks.RIGHT);
        clicks.sample(false);
        check("the left and the right are counted apart",
                clicks.count(MouseClicks.LEFT) == 1 && clicks.count(MouseClicks.RIGHT) == 1);
        check("the total is their sum", clicks.total() == 2);
    }

    private static void checkAScreenClearsTheWindowAndResynchronises() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        buttons.press(MouseClicks.LEFT);
        clicks.sample(false);
        // A screen opens while the button is down: the window is cleared, and
        // the state follows the mouse without counting.
        clicks.sample(true);
        check("a screen clears the window", clicks.total() == 0);
        buttons.release(MouseClicks.LEFT);
        clicks.sample(true);
        buttons.press(MouseClicks.LEFT);
        // The screen is still open, so this is a click on a screen: not counted.
        clicks.sample(true);
        check("a click on a screen is not a game click", clicks.total() == 0);
        buttons.release(MouseClicks.LEFT);
        // The screen closes with the button released, so the next real press is
        // a real edge and nothing is invented on the way out.
        clicks.sample(false);
        buttons.press(MouseClicks.LEFT);
        clicks.sample(false);
        check("a press after the screen closes is counted once", clicks.total() == 1);
    }

    private static void checkSamplingTwiceCountsOnce() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        buttons.press(MouseClicks.LEFT);
        // The client samples on the frame and on the tick: seeing the same
        // edge twice counts it once.
        clicks.sample(false);
        clicks.sample(false);
        check("two samples of one edge count one press", clicks.total() == 1);
    }

    private static void checkTheRingHoldsAMadClicker() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        // Beyond any hand: the ring keeps the last second, bounded, without
        // losing the count that matters.
        for (int press = 0; press < 100; press++) {
            buttons.press(MouseClicks.LEFT);
            clicks.sample(false);
            buttons.release(MouseClicks.LEFT);
            clicks.sample(false);
            clock.advance(5 * MS);
        }
        int count = clicks.total();
        check("a hundred presses in half a second are counted (" + count + ")",
                count > 0 && count <= 100);
        clock.advance(2 * 1000 * MS);
        clicks.sample(false);
        check("the ring empties after the clicking stops", clicks.total() == 0);
    }

    private static void checkClearForgetsEverything() {
        TestClock clock = new TestClock();
        TestButtons buttons = new TestButtons();
        MouseClicks clicks = counter(clock, buttons);
        buttons.press(MouseClicks.LEFT);
        clicks.sample(false);
        clicks.clear();
        buttons.release(MouseClicks.LEFT);
        clicks.sample(false);
        buttons.press(MouseClicks.LEFT);
        clicks.sample(false);
        check("clear forgets the window and the held state", clicks.total() == 1);
    }

    private static void checkTheDefaultsAreTheRealMouseAndClock() {
        // The live constructor reads the system clock and the real mouse: it
        // must not touch either until asked, which is what lets the client
        // build one on a machine with no display at all.
        MouseClicks clicks = new MouseClicks();
        check("the live counter starts empty", clicks.total() == 0);
    }
}