package com.nebula.client.modules.hud;

import java.util.ArrayList;
import java.util.List;
import org.lwjgl.input.Mouse;

/**
 * Left clicks in the last second, sampled from the mouse's actual button state.
 *
 * <p>A press is the moment the button goes from up to down; a release between two
 * samples cannot invent one, and a press held for a second is one click, not
 * twenty — which is what every other client means by CPS. Counting is a list of
 * timestamps rather than a counter, because a counter cannot forget a press that
 * is a second old.</p>
 */
final class Clicks {

    private static final long WINDOW_MS = 1000L;

    private final List<Long> presses = new ArrayList<Long>();

    private boolean wasDown;

    void sample() {
        boolean down = Mouse.isButtonDown(0);
        if (down && !wasDown) {
            presses.add(Long.valueOf(System.currentTimeMillis()));
        }
        wasDown = down;
        long now = System.currentTimeMillis();
        while (!presses.isEmpty() && now - presses.get(0).longValue() > WINDOW_MS) {
            presses.remove(0);
        }
    }

    int count() {
        return presses.size();
    }

    void clear() {
        presses.clear();
        wasDown = false;
    }
}
