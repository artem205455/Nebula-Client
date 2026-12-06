package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Round-trip time reported by the server, zero in singleplayer.
 *
 * <p>Not being on a server is a state worth showing honestly: the element can
 * say "Offline" rather than an empty line where a number used to be, and the
 * format of the number itself is the player's choice.</p>
 */
public final class PingModule extends HudModule {

    private final Setting.Option format =
            add(new Setting.Option("format", "Format", new String[]{"59 ms", "Ping 59", "59"}));
    private final Setting.Bool offline =
            add(new Setting.Bool("offline", "Show when offline", true));

    private String text = "";

    public PingModule() {
        super("ping", "Ping", "Round-trip time to the server.", 8, 68);
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.thePlayer;
        NetHandlerPlayClient connection = mc.getNetHandler();
        if (player == null || connection == null) {
            text = offline.getValue() ? "Offline" : "";
            return;
        }
        NetworkPlayerInfo info = connection.getPlayerInfo(player.getUniqueID());
        int ping = info == null ? 0 : info.getResponseTime();
        if (format.getIndex() == 1) {
            text = "Ping " + ping;
        } else if (format.getIndex() == 2) {
            text = Integer.toString(ping);
        } else {
            text = ping + " ms";
        }
    }

    @Override
    public int getWidth() {
        return textWidth(text);
    }

    @Override
    public int getHeight() {
        return textHeight();
    }

    @Override
    public void renderHud(int x, int y) {
        Fonts.text(text, x, y, Colors.TEXT, shadow());
    }
}