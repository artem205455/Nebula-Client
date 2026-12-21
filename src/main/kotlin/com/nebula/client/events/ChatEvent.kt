package com.nebula.client.events

import net.minecraft.util.IChatComponent

/**
 * A chat line, before the game has drawn it. A listener may replace the
 * message; the bridge writes the replacement back, which is how a utility
 * module can add something to chat without touching anything else.
 */
class ChatEvent(var message: IChatComponent?) : Event()
