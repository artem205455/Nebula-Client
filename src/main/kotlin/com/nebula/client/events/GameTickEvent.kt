package com.nebula.client.events

/** A client tick, once per 1/20 s while the game runs. */
class GameTickEvent(val tick: Int) : Event()
