package com.nebula.client;

import com.nebula.client.core.Client;
import com.nebula.client.integrity.IntegrityChecker;
import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.GameStarted;
import dev.xavier.stein.loader.api.event.GameStarting;
import dev.xavier.stein.loader.api.event.GameStopping;

/**
 * The Stein Loader entry point, and the only class the Loader knows about.
 *
 * <p>Everything else lives behind {@link Client}. The constructor registers
 * three lifecycle listeners and nothing else: the client is assembled before the
 * game starts, its Controls key binds are registered once the game has read
 * options.txt — the Loader requires that order, or the defaults would overwrite
 * the player's choice — and the settings file is flushed when the game stops.</p>
 *
 * <p>Stein Loader is client-only, so there is no server side to guard against:
 * the Loader loads this mod in the client, and it runs on any vanilla server.</p>
 */
public final class Nebula implements SteinMod {

    public Nebula() {
        Events.on(
                GameStarting.class,
                e -> {
                    Client.get().bootstrap();
                    IntegrityChecker.refreshAsync();
                });
        Events.on(
                GameStarted.class,
                e -> {
                    Client.get().bootstrap();
                    Client.get().keybinds().register();
                });
        Events.on(
                GameStopping.class,
                e -> {
                    if (Client.get().bootstrapped()) {
                        Client.get().config().flush();
                    }
                });
    }
}
