package com.nebula.client

import com.nebula.client.core.Client
import com.nebula.client.integrity.IntegrityChecker
import com.nebula.client.rendering.WindowIcon
import dev.xavier.stein.loader.api.SteinMod
import dev.xavier.stein.loader.api.event.Events
import dev.xavier.stein.loader.api.event.GameStarted
import dev.xavier.stein.loader.api.event.GameStarting
import dev.xavier.stein.loader.api.event.GameStopping

/**
 * The Stein Loader entry point, and the only class the Loader knows about.
 *
 * Everything else lives behind [Client]. The constructor registers three
 * lifecycle listeners and nothing else: the client is assembled before the
 * game starts, its Controls key binds are registered once the game has read
 * options.txt — the Loader requires that order, or the defaults would overwrite
 * the player's choice — and the settings file is flushed when the game stops.
 *
 * Stein Loader is client-only, so there is no server side to guard against:
 * the Loader loads this mod in the client, and it runs on any vanilla server.
 */
class Nebula : SteinMod {

    init {
        // Embedded in the runtime, the client is a built-in component: once the
        // Loader has started the mods, its state goes back to BUILTIN so the
        // player cannot switch it off. Run from the mods folder (a development
        // run), the Loader's own Boot has no such method; the embedded
        // runtime's Boot does.
        Events.on(GameStarting::class.java) { markBuiltIn() }
        Events.on(GameStarting::class.java) {
            Client.get().bootstrap()
            IntegrityChecker.refreshAsync()
        }
        Events.on(GameStarted::class.java) {
            Client.get().bootstrap()
            Client.get().keybinds().register()
            // The window exists now: its taskbar and title icon becomes the mark.
            WindowIcon.apply()
        }
        Events.on(GameStopping::class.java) {
            if (Client.get().bootstrapped()) {
                Client.get().config().flush()
            }
        }
    }

    private companion object {
        /** Marks the embedded client as built in, when the runtime's Boot provides that. */
        private fun markBuiltIn() {
            try {
                Class.forName("dev.xavier.stein.loader.Boot")
                    .getMethod("markBuiltIn")
                    .invoke(null)
            } catch (ignored: ReflectiveOperationException) {
                // Launched from mods/ (a development run): the Loader's own Boot, no built-in.
            } catch (ignored: LinkageError) {
                // The same: a runtime without the embedded Boot.
            }
        }
    }
}
