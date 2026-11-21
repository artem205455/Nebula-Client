package com.nebula.client.events;

/** A client tick, once per 1/20 s while the game runs. */
public final class GameTickEvent extends Event {

    private final int tick;

    public GameTickEvent(int tick) {
        this.tick = tick;
    }

    /** Ticks since the client started, used for throttling and for slow animations. */
    public int getTick() {
        return tick;
    }
}
