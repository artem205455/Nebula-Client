package com.nebula.client.modules.utility;

import com.nebula.client.events.ChatEvent;
import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;
import com.nebula.client.modules.setting.Setting;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

/**
 * Puts the local time in front of every chat line.
 *
 * <p>The prefix is prepended as a sibling component in dim grey, so the original
 * line keeps its own formatting; nothing is rewritten or stripped.</p>
 */
public final class ChatTimestampsModule extends Module {

    private final Setting.Option format =
            add(new Setting.Option("format", "Format", new String[]{"24h", "12h"}));
    private final Setting.Bool seconds =
            add(new Setting.Bool("seconds", "Seconds", false));

    private final SimpleDateFormat clock24 = new SimpleDateFormat("HH:mm", Locale.ROOT);
    private final SimpleDateFormat clock24s = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
    private final SimpleDateFormat clock12 = new SimpleDateFormat("h:mm", Locale.ROOT);
    private final SimpleDateFormat clock12s = new SimpleDateFormat("h:mm:ss", Locale.ROOT);
    private final Date sample = new Date();

    public ChatTimestampsModule() {
        super("chattimestamps", "Chat timestamps", Category.UTILITY,
                "Prefixes every chat line with the local time.");
        events.subscribe(ChatEvent.class, this::onChat);
    }

    private void onChat(ChatEvent event) {
        if (!isEnabled() || event.getMessage() == null) {
            return;
        }
        sample.setTime(System.currentTimeMillis());
        boolean meridian = format.getIndex() == 1;
        String stamp = "[" + (seconds.getValue()
                ? (meridian ? clock12s : clock24s).format(sample)
                : (meridian ? clock12 : clock24).format(sample)) + "] ";
        ChatComponentText prefix = new ChatComponentText(stamp);
        prefix.getChatStyle().setColor(EnumChatFormatting.GRAY);
        event.setMessage(prefix.appendSibling(event.getMessage()));
    }
}
