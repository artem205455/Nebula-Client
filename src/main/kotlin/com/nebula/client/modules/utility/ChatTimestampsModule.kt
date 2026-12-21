package com.nebula.client.modules.utility

import com.nebula.client.events.ChatEvent
import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import net.minecraft.util.ChatComponentText
import net.minecraft.util.EnumChatFormatting

/**
 * Puts the local time in front of every chat line.
 *
 * The prefix is prepended as a sibling component in dim grey, so the original
 * line keeps its own formatting; nothing is rewritten or stripped.
 */
class ChatTimestampsModule : Module(
    "chattimestamps", "Chat timestamps", Category.UTILITY,
    "Prefixes every chat line with the local time.",
) {

    private val format =
        add(Setting.Option("format", "Format", arrayOf("24h", "12h")))
    private val seconds = add(Setting.Bool("seconds", "Seconds", false))

    private val clock24 = SimpleDateFormat("HH:mm", Locale.ROOT)
    private val clock24s = SimpleDateFormat("HH:mm:ss", Locale.ROOT)
    private val clock12 = SimpleDateFormat("h:mm", Locale.ROOT)
    private val clock12s = SimpleDateFormat("h:mm:ss", Locale.ROOT)
    private val sample = Date()

    init {
        events.subscribe(ChatEvent::class.java) { event -> onChat(event) }
    }

    private fun onChat(event: ChatEvent) {
        if (!isEnabled()) {
            return
        }
        val message = event.message ?: return
        sample.setTime(System.currentTimeMillis())
        val meridian = format.index == 1
        val stamp = "[" + (
            if (seconds.value) {
                if (meridian) clock12s else clock24s
            } else {
                if (meridian) clock12 else clock24
            }
            ).format(sample) + "] "
        val prefix = ChatComponentText(stamp)
        prefix.getChatStyle().setColor(EnumChatFormatting.GRAY)
        event.message = prefix.appendSibling(message)
    }
}
